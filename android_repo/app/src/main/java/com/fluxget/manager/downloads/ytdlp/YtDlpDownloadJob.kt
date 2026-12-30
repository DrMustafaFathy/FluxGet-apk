package com.fluxget.manager.downloads.ytdlp

import android.content.Context
import android.os.SystemClock
import com.fluxget.manager.downloads.DownloadFileHelper
import com.fluxget.manager.downloads.DownloadItem
import com.fluxget.manager.downloads.DownloadLifecycle
import com.fluxget.manager.downloads.DownloadLog
import com.fluxget.manager.downloads.DownloadNotificationHelper
import com.fluxget.manager.downloads.DownloadPlacement
import com.fluxget.manager.downloads.DownloadStatus
import com.fluxget.manager.downloads.DownloadWorker
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.downloads.StreamStage
import com.fluxget.manager.downloads.withClockStarted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Clean YouTube-only download job mirroring MediaGrab's live `yt-dlp --newline` progress flow.
 * Progress updates immediately on phase changes and is throttled to ~350ms for numeric progress ticks.
 */
internal object YtDlpDownloadJob {

    private const val PROGRESS_PUBLISH_INTERVAL_MS = 350L

    fun stagingDirFor(context: Context, id: Int): File =
        File(context.filesDir, "ytdlp_staging/ytdlp_$id")

    private class StreamTracker(private val expectedTotalBytes: Long) {
        private var completedBytes = 0L
        private var activePath: String? = null
        private var activeDownloaded = 0L
        private var activeTotal = 0L
        private var maxPublishedDownloaded = 0L
        private var maxPublishedTotal = expectedTotalBytes.coerceAtLeast(0L)
        private var activeIsAudio = false

        @Synchronized
        fun onStreamStarted(path: String, isAudioOnlyJob: Boolean) {
            if (activePath != null && activePath != path) {
                finalizeCurrentStream()
            }
            activePath = path
            activeDownloaded = 0L
            activeTotal = 0L
            activeIsAudio = isAudioOnlyJob || YtDlpOutputParser.isAudioStreamPath(path)
        }

        @Synchronized
        fun onStreamAlreadyDownloaded(path: String) {
            val fileSize = runCatching { File(path).length() }.getOrDefault(0L)
            if (activePath == path) {
                activeDownloaded = maxOf(activeDownloaded, fileSize)
                activeTotal = maxOf(activeTotal, fileSize)
                finalizeCurrentStream()
            } else if (fileSize > 0L) {
                completedBytes += fileSize
            }
        }

        @Synchronized
        fun onProgress(progress: YtDlpProgress.Downloading): Triple<Long, Long, Boolean> {
            val reportedTotal = progress.totalBytes?.takeIf { it > 0L } ?: 0L
            val reportedDownloaded = progress.downloadedBytes?.takeIf { it >= 0L } ?: 0L

            if (reportedTotal > activeTotal) {
                activeTotal = reportedTotal
            }
            if (reportedDownloaded > activeDownloaded) {
                activeDownloaded = reportedDownloaded
            } else if (reportedDownloaded == 0L && progress.percent > 0f) {
                if (activeTotal > 0L) {
                    val est = ((activeTotal * progress.percent) / 100f).toLong()
                    if (est > activeDownloaded) activeDownloaded = est
                } else if (expectedTotalBytes > 0L) {
                    val est = ((expectedTotalBytes * progress.percent) / 100f).toLong()
                    if (est > maxPublishedDownloaded) maxPublishedDownloaded = est
                }
            }

            val totalDownloaded = completedBytes + activeDownloaded
            if (totalDownloaded > maxPublishedDownloaded) {
                maxPublishedDownloaded = totalDownloaded
            }

            val knownSum = completedBytes + activeTotal
            val expected = expectedTotalBytes.coerceAtLeast(0L)
            if (expected > 0L || knownSum > 0L || maxPublishedTotal > 0L) {
                val bestTotal = maxOf(expected, knownSum, maxPublishedDownloaded)
                if (bestTotal > maxPublishedTotal) {
                    maxPublishedTotal = bestTotal
                }
            }
            val finalTotal = if (maxPublishedTotal > 0L) maxPublishedTotal else -1L
            return Triple(maxPublishedDownloaded, finalTotal, activeIsAudio)
        }

        private fun finalizeCurrentStream() {
            val diskSize = activePath?.let { path ->
                runCatching { File(path).length() }.getOrDefault(0L)
            } ?: 0L
            completedBytes += maxOf(diskSize, activeTotal, activeDownloaded)
            activePath = null
            activeDownloaded = 0L
            activeTotal = 0L
        }
    }

    suspend fun run(context: Context, initialItem: DownloadItem) {
        val source = initialItem.ytdlp ?: run {
            DownloadLifecycle.fail(context, initialItem, "Missing YouTube download metadata", scheduleRetry = false)
            return
        }

        val stagingDir = stagingDirFor(context, initialItem.id)
        val placement = DownloadPlacement.of(context, initialItem)
        val baseName = initialItem.filename.substringBeforeLast('.').ifBlank { "video_${initialItem.id}" }
        val ext = source.extension.ifBlank { "mp4" }
        val initialExpectedTotal = source.estimatedBytes?.takeIf { it > 0L } ?: -1L
        val tracker = StreamTracker(initialExpectedTotal)
        val stateLock = Any()

        var item = initialItem.withClockStarted().copy(
            status = DownloadStatus.CONNECTING,
            resumable = true,
            totalBytes = initialExpectedTotal,
            streamStage = StreamStage.NONE,
            muxProgress = 0,
            errorMessage = null,
            speedBytesPerSec = 0L
        )
        YtDlpEngine.clearCancelled(item.id)
        FluxGetDownloadManager.publish(item)
        FluxGetDownloadManager.persistDownload(item)
        DownloadNotificationHelper.showProgressNotification(context, item)

        var lastPublishMs = 0L
        var postProcessing = false
        var keepStagingForResume = false

        try {
            val result = YtDlpEngine.download(
                context = context,
                downloadId = item.id,
                sourceUrl = source.sourceUrl,
                formatSelector = source.formatSelector,
                outputDir = stagingDir,
                baseNameWithoutExt = baseName,
                targetExtension = ext,
                isAudioOnly = source.isAudioOnly,
                extractAudioFormat = source.extractAudioFormat,
                onProgress = { progress ->
                    val now = SystemClock.elapsedRealtime()
                    when (progress) {
                        is YtDlpProgress.Preparing -> {
                            val prepItem = synchronized(stateLock) {
                                if (postProcessing || item.bytesDownloaded > 0L || item.status == DownloadStatus.DOWNLOADING) {
                                    return@synchronized null
                                }
                                item = item.copy(status = DownloadStatus.CONNECTING, streamStage = StreamStage.NONE)
                                item
                            }
                            if (prepItem != null) {
                                FluxGetDownloadManager.publish(prepItem)
                            }
                        }
                        is YtDlpProgress.StreamStarted -> {
                            tracker.onStreamStarted(progress.destinationPath, source.isAudioOnly)
                            val isAudioStream = source.isAudioOnly || YtDlpOutputParser.isAudioStreamPath(progress.destinationPath)
                            val startedItem = synchronized(stateLock) {
                                if (postProcessing) return@synchronized null
                                lastPublishMs = now
                                item = item.copy(
                                    status = DownloadStatus.DOWNLOADING,
                                    streamStage = if (isAudioStream) StreamStage.AUDIO else StreamStage.VIDEO
                                )
                                item
                            }
                            if (startedItem != null) {
                                FluxGetDownloadManager.publish(startedItem)
                                DownloadNotificationHelper.showProgressNotificationThrottled(context, startedItem)
                            }
                        }
                        is YtDlpProgress.StreamAlreadyDownloaded -> {
                            tracker.onStreamAlreadyDownloaded(progress.destinationPath)
                        }
                        is YtDlpProgress.Downloading -> {
                            val toPublish = synchronized(stateLock) {
                                if (postProcessing) return@synchronized null
                                val (downloaded, total, isAudioStream) = tracker.onProgress(progress)
                                val wasConnecting = item.status == DownloadStatus.CONNECTING
                                if (!wasConnecting && now - lastPublishMs < PROGRESS_PUBLISH_INTERVAL_MS && progress.percent < 100f) {
                                    return@synchronized null
                                }
                                lastPublishMs = now
                                val stage = if (source.isAudioOnly || isAudioStream) StreamStage.AUDIO else StreamStage.VIDEO
                                item = item.copy(
                                    status = DownloadStatus.DOWNLOADING,
                                    bytesDownloaded = downloaded,
                                    totalBytes = total,
                                    speedBytesPerSec = progress.speedBytesPerSec ?: item.speedBytesPerSec,
                                    streamStage = stage
                                )
                                item
                            }
                            if (toPublish != null) {
                                FluxGetDownloadManager.publish(toPublish)
                                DownloadNotificationHelper.showProgressNotificationThrottled(context, toPublish)
                            }
                        }
                        is YtDlpProgress.Merging -> {
                            val mergingItem = synchronized(stateLock) {
                                postProcessing = true
                                item = item.copy(
                                    status = DownloadStatus.MUXING,
                                    streamStage = StreamStage.MERGING,
                                    speedBytesPerSec = 0L
                                )
                                item
                            }
                            FluxGetDownloadManager.publish(mergingItem)
                            DownloadNotificationHelper.showProgressNotificationThrottled(context, mergingItem)
                        }
                        is YtDlpProgress.ExtractingAudio -> {
                            val extractingItem = synchronized(stateLock) {
                                postProcessing = true
                                item = item.copy(
                                    status = DownloadStatus.CONVERTING,
                                    streamStage = StreamStage.AUDIO,
                                    speedBytesPerSec = 0L
                                )
                                item
                            }
                            FluxGetDownloadManager.publish(extractingItem)
                            DownloadNotificationHelper.showProgressNotificationThrottled(context, extractingItem)
                        }
                    }
                }
            )

            if (DownloadLifecycle.isStopping(item.id)) {
                keepStagingForResume = true
                DownloadLifecycle.settleStopped(context, item)
                return
            }

            when (result) {
                is YtDlpDownloadResult.Cancelled -> {
                    keepStagingForResume = true
                    if (!FluxGetDownloadManager.isRemoved(item.id)) {
                        DownloadLifecycle.settleStopped(context, item)
                    }
                }
                is YtDlpDownloadResult.Failure -> {
                    val msg = YtDlpEngine.localizeError(context, result.error)
                    val retryable = result.error.kind == YtDlpErrorKind.NETWORK
                    keepStagingForResume = retryable
                    DownloadLog.w(item.id, "YTDLP") { "YouTube download failed (${result.error.kind}): ${result.error.detail}" }
                    DownloadLifecycle.fail(context, item, msg, scheduleRetry = retryable)
                }
                is YtDlpDownloadResult.Success -> {
                    finalizeOutput(context, item, result.outputFile, stagingDir, placement)
                }
            }
        } catch (_: CancellationException) {
            keepStagingForResume = true
            if (!FluxGetDownloadManager.isRemoved(item.id)) {
                YtDlpEngine.cancelProcess(item.id)
                DownloadLifecycle.settleStopped(context, item)
            }
        } catch (e: Throwable) {
            if (DownloadLifecycle.isStopping(item.id)) {
                keepStagingForResume = true
                DownloadLifecycle.settleStopped(context, item)
            } else {
                DownloadLog.w(item.id, "YTDLP") { "Unexpected error: ${e.javaClass.simpleName}: ${e.message}" }
                DownloadLifecycle.fail(context, item, e.message ?: "yt-dlp error", scheduleRetry = false)
            }
        } finally {
            if (!keepStagingForResume) {
                runCatching { stagingDir.deleteRecursively() }
            }
        }
    }

    private suspend fun finalizeOutput(
        context: Context,
        currentItem: DownloadItem,
        stagedFile: File,
        stagingDir: File,
        placement: DownloadPlacement
    ) {
        val actualExt = stagedFile.extension.lowercase().ifBlank { currentItem.ytdlp?.extension ?: "mp4" }
        val base = currentItem.filename.substringBeforeLast('.').ifBlank { "video_${currentItem.id}" }
        val finalFilename = DownloadFileHelper.sanitizeFileName("$base.$actualExt")
        val fileSize = stagedFile.length()

        if (placement.viaTemp) {
            val ready = currentItem.copy(
                file = stagedFile,
                filename = finalFilename,
                bytesDownloaded = fileSize,
                totalBytes = fileSize,
                speedBytesPerSec = 0L,
                streamStage = StreamStage.NONE
            )
            DownloadWorker.moveTempToSaf(context, ready)
            return
        }

        val targetFile = withContext(Dispatchers.IO) {
            val dir = placement.directoryFor(finalFilename)
            dir.mkdirs()
            val dest = DownloadFileHelper.uniqueFile(dir, finalFilename)
            if (!stagedFile.renameTo(dest)) {
                stagedFile.inputStream().use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                stagedFile.delete()
            }
            dest
        }

        runCatching { stagingDir.deleteRecursively() }
        val finalSize = targetFile.length()
        val done = currentItem.copy(
            file = targetFile,
            filename = targetFile.name,
            bytesDownloaded = finalSize,
            totalBytes = finalSize,
            speedBytesPerSec = 0L,
            streamStage = StreamStage.NONE
        )
        DownloadLifecycle.complete(context, done)
    }
}
