package com.fluxget.manager.downloads

import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Safely extracts completed ZIP downloads on an IO dispatcher with Zip-Slip
 * canonical path validation and strict entry-count / total-byte bounds.
 */
internal object DownloadZipExtractor {

    private const val MAX_ENTRIES = 10_000
    private const val MAX_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L
    private const val BUFFER_SIZE = 8 * 1024

    sealed class ExtractResult {
        data class Success(val folderName: String, val fileCount: Int, val targetFolder: File) : ExtractResult()
        data class Failure(val reason: String) : ExtractResult()
    }

    fun isZipItem(item: DownloadItem): Boolean =
        item.status == DownloadStatus.COMPLETE &&
            item.filename.endsWith(".zip", ignoreCase = true) &&
            (item.file != null || !item.contentUri.isNullOrBlank())

    suspend fun extract(context: Context, item: DownloadItem): ExtractResult = withContext(Dispatchers.IO) {
        val inputStream = openSourceStream(context, item)
            ?: return@withContext ExtractResult.Failure("Source archive is unavailable")

        val baseName = item.filename.removeSuffix(".zip").removeSuffix(".ZIP").ifBlank { "extracted" }
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim('.', ' ')
            .ifBlank { "extracted" }

        val parentDir = resolveParentDir(context, item)
            ?: return@withContext ExtractResult.Failure("No writable destination folder available")

        val destDir = createUniqueDir(parentDir, baseName)
            ?: return@withContext ExtractResult.Failure("Could not create destination folder")

        val canonicalRoot = runCatching { destDir.canonicalPath + File.separator }.getOrNull()
            ?: run {
                runCatching { destDir.deleteRecursively() }
                return@withContext ExtractResult.Failure("Invalid destination path")
            }

        var entryCount = 0
        var fileCount = 0
        var totalBytes = 0L
        val buffer = ByteArray(BUFFER_SIZE)

        try {
            inputStream.use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        entryCount++
                        if (entryCount > MAX_ENTRIES) {
                            throw SecurityException("Archive contains too many entries (limit $MAX_ENTRIES)")
                        }
                        val outFile = File(destDir, entry.name)
                        val canonicalOut = outFile.canonicalPath
                        if (canonicalOut != destDir.canonicalPath && !canonicalOut.startsWith(canonicalRoot)) {
                            throw SecurityException("Blocked unsafe path in archive: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            if (!outFile.exists() && !outFile.mkdirs()) {
                                throw IllegalStateException("Could not create folder ${entry.name}")
                            }
                        } else {
                            val parent = outFile.parentFile
                            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                                throw IllegalStateException("Could not create parent folder for ${entry.name}")
                            }
                            FileOutputStream(outFile).use { fos ->
                                var read = zis.read(buffer)
                                while (read != -1) {
                                    totalBytes += read
                                    if (totalBytes > MAX_TOTAL_BYTES) {
                                        throw SecurityException("Archive exceeds safe extraction limit (2 GB)")
                                    }
                                    fos.write(buffer, 0, read)
                                    read = zis.read(buffer)
                                }
                            }
                            fileCount++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            if (fileCount == 0 && entryCount == 0) {
                runCatching { destDir.deleteRecursively() }
                return@withContext ExtractResult.Failure("Archive is empty or not a valid ZIP")
            }
            ExtractResult.Success(destDir.name, fileCount, destDir)
        } catch (e: Throwable) {
            runCatching { destDir.deleteRecursively() }
            ExtractResult.Failure(e.message?.takeIf { it.isNotBlank() } ?: "Extraction failed")
        }
    }

    private fun openSourceStream(context: Context, item: DownloadItem): InputStream? = runCatching {
        when {
            item.file != null && item.file.isFile -> FileInputStream(item.file)
            !item.contentUri.isNullOrBlank() -> context.contentResolver.openInputStream(Uri.parse(item.contentUri))
            else -> null
        }
    }.getOrNull()

    private fun resolveParentDir(context: Context, item: DownloadItem): File? {
        val candidates = listOfNotNull(
            item.file?.parentFile,
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        )
        return candidates.firstOrNull { dir ->
            (dir.exists() || dir.mkdirs()) && dir.isDirectory && dir.canWrite()
        }
    }

    private fun createUniqueDir(parent: File, baseName: String): File? {
        var candidate = File(parent, baseName)
        var counter = 1
        while (candidate.exists() && counter <= 1000) {
            candidate = File(parent, "$baseName ($counter)")
            counter++
        }
        return if (!candidate.exists() && candidate.mkdirs()) candidate else null
    }
}
