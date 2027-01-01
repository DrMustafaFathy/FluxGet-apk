package com.fluxget.manager.downloads

import android.content.Context
import com.fluxget.manager.R
import com.fluxget.manager.downloads.mega.MegaCtrDecryptor
import com.fluxget.manager.downloads.mega.MegaRanges
import com.fluxget.manager.downloads.mega.MegaSource
import okhttp3.Request
import okhttp3.Response

internal class TransferMeter(private val id: Int, private val limiter: SpeedLimiter?) {

    private val global get() = FluxGetDownloadManager.globalSpeedLimiter

    private fun networkLimiter(routeKey: String?): SpeedLimiter? =
        FluxGetDownloadManager.networkSpeedLimiter(routeKey ?: DownloadNetworkMonitor.activeRouteKey)

    fun batch(capacity: Int, routeKey: String? = null): Int =
        minOf(
            limiter?.batchBytes(capacity) ?: capacity,
            global.batchBytes(capacity),
            networkLimiter(routeKey)?.batchBytes(capacity) ?: capacity
        )

    fun record(bytes: Int, routeKey: String? = null) {
        if (bytes <= 0) return
        if (id != DownloadLog.GLOBAL_ID) FluxGetDownloadManager.noteActivity(id)
        limiter?.acquire(bytes)
        networkLimiter(routeKey)?.acquire(bytes)
        global.acquire(bytes)
    }

    fun effectiveLimit(routeKey: String? = null): Long =
        listOfNotNull(
            limiter?.currentLimit(),
            networkLimiter(routeKey)?.currentLimit(),
            global.currentLimit()
        ).filter { it > 0L }.minOrNull() ?: 0L

    fun isLimited(routeKey: String? = null): Boolean = effectiveLimit(routeKey) > 0L
}

internal class SpeedSampler(private val windowMs: Long, initialBytes: Long = 0L, initialSpeed: Long = 0L) {

    private val estimator = SpeedEtaEstimator(windowMs = maxOf(windowMs, SpeedEtaEstimator.DEFAULT_WINDOW_MS))
    private var lastSampleAt = 0L

    var speed: Long = initialSpeed
        private set

    init {
        estimator.reset(initialBytes, System.currentTimeMillis())
    }

    fun sample(totalBytes: Long, now: Long = System.currentTimeMillis()): Long {
        if (lastSampleAt == 0L || now - lastSampleAt >= MIN_SAMPLE_INTERVAL_MS) {
            lastSampleAt = now
            speed = estimator.sample(totalBytes, -1L, now).speedBytesPerSec
        }
        return speed
    }

    fun reset(totalBytes: Long, now: Long = System.currentTimeMillis()) {
        lastSampleAt = now
        speed = 0L
        estimator.reset(totalBytes, now)
    }

    private companion object {
        const val MIN_SAMPLE_INTERVAL_MS = 200L
    }
}

internal fun interface ChunkCipher {
    fun process(position: Long, buffer: ByteArray, offset: Int, count: Int)
}

internal enum class RangeAnswer { PARTIAL, WHOLE, OTHER }

internal sealed class DownloadSource {

    abstract val alwaysResumable: Boolean
    abstract val keepsFilename: Boolean

    abstract fun applyRange(builder: Request.Builder, url: String, start: Long, endInclusive: Long?, totalBytes: Long)

    abstract fun acceptedResume(response: Response, start: Long, totalBytes: Long): Boolean

    abstract fun rangeAnswer(response: Response, start: Long, totalBytes: Long): RangeAnswer

    abstract fun limitFailure(context: Context, code: Int): DownloadFailure?

    abstract fun cipher(): ChunkCipher?

    fun failure(code: Int): DownloadFailure = DownloadRetryPolicy.httpFailure(code, mega = this is Mega)

    data object Http : DownloadSource() {
        override val alwaysResumable = false
        override val keepsFilename = false

        override fun applyRange(builder: Request.Builder, url: String, start: Long, endInclusive: Long?, totalBytes: Long) {
            builder.url(url).header("Range", if (endInclusive != null) "bytes=$start-$endInclusive" else "bytes=$start-")
        }

        override fun acceptedResume(response: Response, start: Long, totalBytes: Long): Boolean = response.code == 206

        override fun rangeAnswer(response: Response, start: Long, totalBytes: Long): RangeAnswer = when (response.code) {
            206 -> RangeAnswer.PARTIAL
            200 -> RangeAnswer.WHOLE
            else -> RangeAnswer.OTHER
        }

        override fun limitFailure(context: Context, code: Int): DownloadFailure? = null

        override fun cipher(): ChunkCipher? = null
    }

    class Mega(private val source: MegaSource) : DownloadSource() {
        override val alwaysResumable = true
        override val keepsFilename = true

        override fun applyRange(builder: Request.Builder, url: String, start: Long, endInclusive: Long?, totalBytes: Long) {
            val end = endInclusive ?: (totalBytes - 1)
            builder.url(if (end >= start) MegaRanges.url(url, start, end) else url)
        }

        override fun acceptedResume(response: Response, start: Long, totalBytes: Long): Boolean =
            response.code == 200 && totalBytes > start &&
                response.header("Content-Length")?.toLongOrNull().let { it == null || it == totalBytes - start }

        override fun rangeAnswer(response: Response, start: Long, totalBytes: Long): RangeAnswer = when {
            response.code != 200 -> RangeAnswer.OTHER
            start > 0L && response.header("Content-Length")?.toLongOrNull() == totalBytes -> RangeAnswer.WHOLE
            else -> RangeAnswer.PARTIAL
        }

        override fun limitFailure(context: Context, code: Int): DownloadFailure? =
            if (code == QUOTA_HTTP_CODE) DownloadFailure(context.getString(R.string.mega_error_quota), FailureKind.TRANSIENT) else null

        override fun cipher(): ChunkCipher {
            val decryptor = MegaCtrDecryptor(source)
            return ChunkCipher { position, buffer, offset, count -> decryptor.process(position, buffer, offset, count) }
        }

        private companion object {
            const val QUOTA_HTTP_CODE = 509
        }
    }

    companion object {
        fun of(item: DownloadItem): DownloadSource = item.mega?.let(::Mega) ?: Http
    }
}
