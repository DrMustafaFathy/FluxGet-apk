package com.fluxget.manager.downloads

import kotlin.math.abs
import kotlin.math.ceil

data class SpeedEtaSnapshot(
    val speedBytesPerSec: Long,
    val etaSeconds: Long?
)

/**
 * Unified speed and ETA estimator combining a short sliding-window throughput
 * ring buffer with asymmetric EMA smoothing and stall decay.
 *
 * Sample on a steady timer tick (e.g. 200ms-500ms) so speed stays smooth
 * without wild per-second spikes.
 */
class SpeedEtaEstimator(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
    private val warmupMs: Long = DEFAULT_WARMUP_MS,
    private val stallZeroSnapMs: Long = DEFAULT_STALL_SNAP_MS,
    private val maxSamples: Int = DEFAULT_MAX_SAMPLES
) {
    private data class Point(val timeMs: Long, val bytes: Long)

    private val ring = ArrayDeque<Point>(maxSamples)
    private var startTimeMs: Long = -1L
    private var lastTimeMs: Long = -1L
    private var lastBytes: Long = -1L
    private var lastProgressTimeMs: Long = -1L
    private var smoothedSpeed: Double = 0.0
    private var smoothedEta: Double = -1.0

    fun reset(initialBytes: Long = 0L, nowMs: Long = -1L) {
        ring.clear()
        startTimeMs = nowMs
        lastTimeMs = nowMs
        lastBytes = initialBytes.coerceAtLeast(0L)
        lastProgressTimeMs = nowMs
        smoothedSpeed = 0.0
        smoothedEta = -1.0
        if (nowMs >= 0L) {
            ring.addLast(Point(nowMs, lastBytes))
        }
    }

    fun sample(downloadedBytes: Long, totalBytes: Long, nowMs: Long): SpeedEtaSnapshot {
        val safeBytes = downloadedBytes.coerceAtLeast(0L)

        if (startTimeMs < 0L || safeBytes < lastBytes || nowMs < lastTimeMs) {
            reset(safeBytes, nowMs)
            val doneEta = if (totalBytes > 0L && safeBytes >= totalBytes) 0L else null
            return SpeedEtaSnapshot(speedBytesPerSec = 0L, etaSeconds = doneEta)
        }

        val tickDeltaBytes = safeBytes - lastBytes
        val tickDeltaMs = nowMs - lastTimeMs

        if (tickDeltaBytes > 0L) {
            lastProgressTimeMs = nowMs
        }

        if (tickDeltaMs > 0L || ring.isEmpty()) {
            ring.addLast(Point(nowMs, safeBytes))
            while (ring.size > maxSamples) {
                ring.removeFirst()
            }
            while (ring.size > 2 && (nowMs - ring.first().timeMs) > windowMs) {
                ring.removeFirst()
            }
            lastTimeMs = nowMs
            lastBytes = safeBytes
        }

        val oldest = ring.first()
        val spanMs = (nowMs - oldest.timeMs).coerceAtLeast(0L)
        val spanBytes = (safeBytes - oldest.bytes).coerceAtLeast(0L)
        val windowRate = if (spanMs > 0L) {
            (spanBytes.toDouble() * 1000.0) / spanMs.toDouble()
        } else {
            0.0
        }

        val idleMs = (nowMs - lastProgressTimeMs).coerceAtLeast(0L)
        smoothedSpeed = when {
            idleMs >= stallZeroSnapMs -> 0.0
            tickDeltaBytes == 0L && tickDeltaMs > 0L -> {
                val decayed = smoothedSpeed * (1.0 - IDLE_DECAY_ALPHA) + windowRate * IDLE_DECAY_ALPHA
                if (decayed < MIN_DISPLAY_SPEED_BPS) 0.0 else decayed
            }
            smoothedSpeed <= 0.0 -> windowRate
            else -> {
                val relativeChange = abs(windowRate - smoothedSpeed) / smoothedSpeed.coerceAtLeast(1.0)
                val alpha = if (relativeChange > TREND_CHANGE_THRESHOLD) TREND_ALPHA else STEADY_ALPHA
                smoothedSpeed * (1.0 - alpha) + windowRate * alpha
            }
        }

        val displaySpeed = smoothedSpeed.toLong().coerceAtLeast(0L)
        val etaSeconds = computeEtaSeconds(
            downloadedBytes = safeBytes,
            totalBytes = totalBytes,
            speedBps = displaySpeed,
            elapsedMs = nowMs - startTimeMs
        )

        return SpeedEtaSnapshot(
            speedBytesPerSec = displaySpeed,
            etaSeconds = etaSeconds
        )
    }

    private fun computeEtaSeconds(
        downloadedBytes: Long,
        totalBytes: Long,
        speedBps: Long,
        elapsedMs: Long
    ): Long? {
        if (totalBytes <= 0L) return null
        if (downloadedBytes >= totalBytes) {
            smoothedEta = 0.0
            return 0L
        }
        if (elapsedMs < warmupMs || speedBps <= 0L) {
            return null
        }

        val remainingBytes = (totalBytes - downloadedBytes).toDouble()
        val rawEta = remainingBytes / speedBps.toDouble()
        if (!rawEta.isFinite() || rawEta < 0.0) return null

        smoothedEta = if (smoothedEta <= 0.0) {
            rawEta
        } else {
            val ratio = abs(rawEta - smoothedEta) / smoothedEta.coerceAtLeast(1.0)
            val etaAlpha = if (ratio > ETA_BIG_SHIFT_THRESHOLD) ETA_SHIFT_ALPHA else ETA_STEADY_ALPHA
            smoothedEta * (1.0 - etaAlpha) + rawEta * etaAlpha
        }

        return ceil(smoothedEta).toLong().coerceAtLeast(1L)
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 4_000L
        const val DEFAULT_WARMUP_MS = 2_000L
        const val DEFAULT_STALL_SNAP_MS = 3_500L
        const val DEFAULT_MAX_SAMPLES = 32

        private const val STEADY_ALPHA = 0.20
        private const val TREND_ALPHA = 0.42
        private const val IDLE_DECAY_ALPHA = 0.30
        private const val TREND_CHANGE_THRESHOLD = 0.35
        private const val MIN_DISPLAY_SPEED_BPS = 64.0

        private const val ETA_STEADY_ALPHA = 0.22
        private const val ETA_SHIFT_ALPHA = 0.45
        private const val ETA_BIG_SHIFT_THRESHOLD = 0.40
    }
}
