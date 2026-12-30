package com.fluxget.manager.downloads.ytdlp

import android.content.Context
import android.util.Log
import com.fluxget.manager.R
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

sealed class YtDlpInfoResult {
    data class Success(val info: YtDlpMediaInfo) : YtDlpInfoResult()
    data class Failure(val error: YtDlpError) : YtDlpInfoResult()
}

sealed class YtDlpDownloadResult {
    data class Success(val outputFile: File) : YtDlpDownloadResult()
    data object Cancelled : YtDlpDownloadResult()
    data class Failure(val error: YtDlpError) : YtDlpDownloadResult()
}

sealed class YtDlpUpdateResult {
    data class Updated(val version: String) : YtDlpUpdateResult()
    data class UpToDate(val version: String) : YtDlpUpdateResult()
    data class Failure(val message: String) : YtDlpUpdateResult()
}

/**
 * Clean YouTube-only `yt-dlp` engine mirroring MediaGrab's direct `youtubedl-android` + `ffmpeg` setup:
 * - Single native `yt-dlp` execution with `--newline` live progress callbacks.
 * - Optional QuickJS runtime attached only when `libqjs.so` exists and is executable.
 * - Zero `aria2c`, zero custom HTTP range downloader, zero multi-attempt retry matrix.
 */
object YtDlpEngine {

    private const val TAG = "YtDlpEngine"
    private const val PROCESS_PREFIX = "fluxget_yt_"

    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private val updateMutex = Mutex()
    private val cancelledIds = ConcurrentHashMap.newKeySet<Int>()

    @Volatile
    private var initialized = false

    @Volatile
    private var lastInitError: String? = null

    fun initAsync(context: Context) {
        val appContext = context.applicationContext
        initScope.launch { ensureInitialized(appContext) }
    }

    suspend fun ensureInitialized(context: Context): Boolean {
        if (initialized) return true
        val appContext = context.applicationContext
        return initMutex.withLock {
            if (initialized) return@withLock true
            try {
                YoutubeDL.getInstance().init(appContext)
                FFmpeg.getInstance().init(appContext)
                lastInitError = null
                initialized = true
                true
            } catch (e: Throwable) {
                lastInitError = e.message ?: "Failed to initialize yt-dlp engine."
                Log.e(TAG, "YoutubeDL/FFmpeg init failed", e)
                false
            }
        }
    }

    fun getLastInitError(): String? = lastInitError

    suspend fun getInstalledVersion(context: Context): String? = withContext(Dispatchers.IO) {
        if (!ensureInitialized(context)) return@withContext null
        runCatching { YoutubeDL.getInstance().version(context.applicationContext) }
            .getOrNull()?.takeIf { it.isNotBlank() }
    }

    suspend fun updateEngine(context: Context): YtDlpUpdateResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (!ensureInitialized(appContext)) {
            return@withContext YtDlpUpdateResult.Failure(
                lastInitError ?: appContext.getString(R.string.ytdlp_error_engine_init)
            )
        }
        updateMutex.withLock {
            try {
                val status = YoutubeDL.getInstance().updateYoutubeDL(appContext, YoutubeDL.UpdateChannel.STABLE)
                val version = runCatching { YoutubeDL.getInstance().version(appContext) }.getOrNull().orEmpty()
                when (status) {
                    YoutubeDL.UpdateStatus.DONE -> YtDlpUpdateResult.Updated(version.ifBlank { "latest" })
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> YtDlpUpdateResult.UpToDate(version.ifBlank { "latest" })
                    else -> YtDlpUpdateResult.UpToDate(version.ifBlank { "latest" })
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to update yt-dlp", e)
                YtDlpUpdateResult.Failure(e.message ?: "Unable to update yt-dlp.")
            }
        }
    }

    fun cancelProcess(downloadId: Int) {
        cancelledIds.add(downloadId)
        cancelProcessById("$PROCESS_PREFIX$downloadId")
    }

    fun isCancelled(downloadId: Int): Boolean = downloadId in cancelledIds

    fun cancelProcessById(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }

    fun newInfoProcessId(): String = "${PROCESS_PREFIX}info_${UUID.randomUUID()}"

    fun clearCancelled(downloadId: Int) {
        cancelledIds.remove(downloadId)
    }

    suspend fun fetchInfo(
        context: Context,
        rawUrl: String,
        cookies: String? = null,
        userAgent: String = "",
        referer: String = "",
        useBrowserCookies: Boolean = false,
        processId: String = newInfoProcessId()
    ): YtDlpInfoResult = withContext(Dispatchers.IO) {
        val matched = YtFbUrlMatcher.extractYouTube(rawUrl)
            ?: return@withContext YtDlpInfoResult.Failure(
                YtDlpError(YtDlpErrorKind.PARSE_OR_UNSUPPORTED, "Only YouTube URLs are handled by yt-dlp")
            )
        val appContext = context.applicationContext
        if (!ensureInitialized(appContext)) {
            return@withContext YtDlpInfoResult.Failure(
                YtDlpError(YtDlpErrorKind.ENGINE_INIT, lastInitError.orEmpty())
            )
        }
        try {
            val request = YoutubeDLRequest(matched.url).apply {
                applyCommonOptions(appContext, this)
                addOption("--dump-json")
                addOption("--no-warnings")
                addOption("--no-download")
                addOption("--no-playlist")
            }
            val response = YoutubeDL.getInstance().execute(request, processId)
            val output = response.out.orEmpty().trim()
            if (output.isBlank()) {
                val errLine = response.err.orEmpty().ifBlank { "No metadata returned by yt-dlp." }
                return@withContext YtDlpInfoResult.Failure(YtDlpOutputParser.classifyError(errLine))
            }
            when (val parsed = FormatBuilder.parse(output, rawUrl, matched)) {
                is YtDlpParseResult.Success -> YtDlpInfoResult.Success(parsed.info)
                is YtDlpParseResult.Failure -> YtDlpInfoResult.Failure(parsed.error)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: YoutubeDL.CanceledException) {
            throw CancellationException(e.message, e)
        } catch (e: Throwable) {
            val msg = e.message.orEmpty()
            if (msg.contains("canceled", ignoreCase = true) || msg.contains("destroyed", ignoreCase = true)) {
                throw CancellationException(msg, e)
            }
            YtDlpInfoResult.Failure(YtDlpOutputParser.classifyError(msg.ifBlank { "Failed to fetch metadata." }))
        }
    }

    suspend fun download(
        context: Context,
        downloadId: Int,
        sourceUrl: String,
        formatSelector: String,
        outputDir: File,
        baseNameWithoutExt: String,
        targetExtension: String,
        isAudioOnly: Boolean = false,
        extractAudioFormat: String? = null,
        onProgress: (YtDlpProgress) -> Unit
    ): YtDlpDownloadResult = withContext(Dispatchers.IO) {
        cancelledIds.remove(downloadId)
        val appContext = context.applicationContext
        if (!ensureInitialized(appContext)) {
            return@withContext YtDlpDownloadResult.Failure(
                YtDlpError(YtDlpErrorKind.ENGINE_INIT, lastInitError.orEmpty())
            )
        }
        val matched = YtFbUrlMatcher.extractYouTube(sourceUrl)
            ?: return@withContext YtDlpDownloadResult.Failure(
                YtDlpError(YtDlpErrorKind.PARSE_OR_UNSUPPORTED, "Only YouTube URLs are handled by yt-dlp")
            )
        if (!outputDir.exists() && !outputDir.mkdirs()) {
            return@withContext YtDlpDownloadResult.Failure(
                YtDlpError(YtDlpErrorKind.UNKNOWN, "Unable to create staging directory")
            )
        }

        val isAudio = isAudioOnly || extractAudioFormat != null
        val audioExt = (extractAudioFormat ?: targetExtension).ifBlank { "m4a" }.lowercase()
        val safeBase = "yt_$downloadId"
        val outputTemplate = File(outputDir, "$safeBase.%(ext)s").absolutePath
        val processId = "$PROCESS_PREFIX$downloadId"

        val request = YoutubeDLRequest(matched.url).apply {
            applyCommonOptions(appContext, this)
            addOption("-f", formatSelector)
            addOption("-o", outputTemplate)
            addOption("--continue")
            addOption("--newline")
            addOption("--no-mtime")
            addOption("--no-colors")
            addOption("--retries", "3")
            addOption("--fragment-retries", "3")
            addOption("--restrict-filenames")
            addOption("--no-playlist")

            if (isAudio) {
                addOption("--extract-audio")
                addOption("--audio-format", audioExt)
                addOption("--audio-quality", "0")
            } else {
                addOption("--merge-output-format", "mp4")
            }
        }

        var lastErrorLine: String? = null
        val wasCancelledAfterRun: Boolean
        try {
            onProgress(YtDlpProgress.Preparing)
            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                if (!line.isNullOrBlank() && line.trimStart().startsWith("ERROR:", ignoreCase = true)) {
                    lastErrorLine = line.trim()
                }
                try {
                    val parsed = YtDlpOutputParser.parseLine(line)
                    when {
                        parsed is YtDlpProgress.Downloading -> {
                            val mergedEta = parsed.etaSeconds ?: etaInSeconds.takeIf { it > 0L }
                            onProgress(parsed.copy(etaSeconds = mergedEta))
                        }
                        parsed != null -> onProgress(parsed)
                        progress >= 0f -> onProgress(
                            YtDlpProgress.Downloading(
                                percent = progress.coerceIn(0f, 100f),
                                downloadedBytes = null,
                                totalBytes = null,
                                speedBytesPerSec = null,
                                etaSeconds = etaInSeconds.takeIf { it > 0L }
                            )
                        )
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (cbErr: Throwable) {
                    Log.w(TAG, "Ignoring progress callback error", cbErr)
                }
            }
            wasCancelledAfterRun = downloadId in cancelledIds
        } catch (_: YoutubeDL.CanceledException) {
            return@withContext YtDlpDownloadResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: YoutubeDLException) {
            if (downloadId in cancelledIds ||
                e.message?.contains("canceled", ignoreCase = true) == true ||
                e.message?.contains("destroyed", ignoreCase = true) == true
            ) {
                return@withContext YtDlpDownloadResult.Cancelled
            }
            val rawErr = lastErrorLine ?: e.message.orEmpty().ifBlank { "Download failed." }
            return@withContext YtDlpDownloadResult.Failure(YtDlpOutputParser.classifyError(rawErr))
        } catch (e: Throwable) {
            if (downloadId in cancelledIds ||
                e.message?.contains("canceled", ignoreCase = true) == true ||
                e.message?.contains("destroyed", ignoreCase = true) == true
            ) {
                return@withContext YtDlpDownloadResult.Cancelled
            }
            val rawErr = lastErrorLine ?: e.message.orEmpty().ifBlank { "Download failed." }
            return@withContext YtDlpDownloadResult.Failure(YtDlpOutputParser.classifyError(rawErr))
        } finally {
            cancelledIds.remove(downloadId)
        }

        if (wasCancelledAfterRun) {
            return@withContext YtDlpDownloadResult.Cancelled
        }

        val finalFile = findOutputMediaFile(outputDir, isAudio)
            ?: return@withContext YtDlpDownloadResult.Failure(
                YtDlpError(
                    YtDlpErrorKind.INVALID_OUTPUT,
                    lastErrorLine ?: "Download finished, but no playable media file was produced."
                )
            )

        // Guard against silently saving HTML error pages or empty files
        if (finalFile.length() < 512L) {
            return@withContext YtDlpDownloadResult.Failure(
                YtDlpError(YtDlpErrorKind.INVALID_OUTPUT, "Downloaded file is empty or invalid.")
            )
        }
        val header = runCatching {
            finalFile.inputStream().use { stream ->
                val buf = ByteArray(64)
                val read = stream.read(buf)
                if (read > 0) String(buf, 0, read, Charsets.UTF_8).trim().lowercase() else ""
            }
        }.getOrDefault("")
        if (header.startsWith("<!doctype html") || header.startsWith("<html")) {
            runCatching { finalFile.delete() }
            return@withContext YtDlpDownloadResult.Failure(
                YtDlpError(
                    YtDlpErrorKind.INVALID_OUTPUT,
                    "The server returned an HTML page instead of media (possible login or bot check)."
                )
            )
        }

        YtDlpDownloadResult.Success(finalFile)
    }

    fun localizeError(context: Context, error: YtDlpError): String {
        val detail = error.detail.trim()
        return when (error.kind) {
            YtDlpErrorKind.PRIVATE_OR_LOGIN -> context.getString(R.string.ytdlp_error_private_login)
            YtDlpErrorKind.AGE_RESTRICTED -> context.getString(R.string.ytdlp_error_age_restricted)
            YtDlpErrorKind.REGION_BLOCKED -> context.getString(R.string.ytdlp_error_region_blocked)
            YtDlpErrorKind.UNAVAILABLE -> context.getString(R.string.ytdlp_error_unavailable)
            YtDlpErrorKind.PARSE_OR_UNSUPPORTED -> {
                val base = context.getString(R.string.ytdlp_error_parse_or_browser)
                if (detail.isNotEmpty() && !base.contains(detail, ignoreCase = true)) "$base ($detail)" else base
            }
            YtDlpErrorKind.DRM_PROTECTED -> context.getString(R.string.ytdlp_error_drm)
            YtDlpErrorKind.NETWORK -> context.getString(R.string.ytdlp_error_network)
            YtDlpErrorKind.LIVE_UNSUPPORTED -> context.getString(R.string.ytdlp_error_live)
            YtDlpErrorKind.ENGINE_INIT -> {
                val base = context.getString(R.string.ytdlp_error_engine_init)
                if (detail.isNotEmpty()) "$base ($detail)" else base
            }
            YtDlpErrorKind.INVALID_OUTPUT -> {
                val base = context.getString(R.string.ytdlp_error_invalid_output)
                if (detail.isNotEmpty()) "$base ($detail)" else base
            }
            YtDlpErrorKind.UNKNOWN -> context.getString(R.string.ytdlp_error_unknown, detail).trim()
        }
    }

    private fun applyCommonOptions(context: Context, request: YoutubeDLRequest) {
        // Attach QuickJS runtime explicitly only if bundled and executable in nativeLibraryDir
        val qjsBinary = File(context.applicationInfo.nativeLibraryDir, "libqjs.so")
        if (qjsBinary.exists() && qjsBinary.canExecute()) {
            request.addOption("--js-runtimes", "quickjs:${qjsBinary.absolutePath}")
        }
        request.addOption("--socket-timeout", "20")
    }

    private fun findOutputMediaFile(dir: File, isAudio: Boolean): File? {
        val preferredExts = if (isAudio) {
            setOf("m4a", "mp3", "opus", "ogg", "wav", "flac")
        } else {
            setOf("mp4", "mkv", "webm", "mov")
        }
        val candidates = dir.listFiles().orEmpty().filter { file ->
            file.isFile &&
                !file.name.endsWith(".part") &&
                !file.name.endsWith(".ytdl") &&
                !file.name.endsWith(".temp") &&
                file.extension.lowercase() in preferredExts
        }
        return candidates.maxByOrNull { it.length() }
    }
}
