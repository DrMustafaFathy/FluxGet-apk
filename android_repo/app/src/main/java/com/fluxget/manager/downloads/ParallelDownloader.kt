package com.fluxget.manager.downloads

import android.content.Context
import com.fluxget.manager.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal class PartRange(val start: Long, end: Long, done: Long) {
    @Volatile var end: Long = end
    val done = AtomicLong(done)
    @Volatile var active = false
    @Volatile var primaryRunning = false
    @Volatile var failures = 0
    @Volatile var retryAt = 0L
    @Volatile var call: Call? = null
    @Volatile var hedgeCall: Call? = null
    val hedgeActive = AtomicBoolean(false)
    @Volatile var lastDataAt = 0L
    @Volatile var activeSince = 0L
    @Volatile var lastHedgeAt = 0L
    @Volatile var lastRateAt = 0L
    @Volatile var lastRateDone = done
    @Volatile var currentRateBps = 0L
    @Volatile var primaryCanceledByHedge = false
    @Volatile var stalled = false
    val position: Long get() = start + done.get()
    val remaining: Long get() = (end - position + 1).coerceAtLeast(0L)
    val length: Long get() = (end - start + 1).coerceAtLeast(1L)
    val complete: Boolean get() = remaining == 0L
}

internal class ContentRangeInfo(val start: Long, val end: Long, val total: Long?) {
    companion object {
        private val SATISFIED = Regex("""bytes\s+(\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)
        private val UNSATISFIED = Regex("""bytes\s+\*/(\d+)""", RegexOption.IGNORE_CASE)

        fun parse(header: String?): ContentRangeInfo? {
            val match = SATISFIED.find(header ?: return null) ?: return null
            val start = match.groupValues[1].toLongOrNull() ?: return null
            val end = match.groupValues[2].toLongOrNull() ?: return null
            return ContentRangeInfo(start, end, match.groupValues[3].toLongOrNull())
        }

        fun parseUnsatisfiedTotal(header: String?): Long? =
            UNSATISFIED.find(header ?: return null)?.groupValues?.get(1)?.toLongOrNull()
    }
}

internal fun parseRetryAfterSeconds(value: String?): Long? {
    val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    raw.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
    return runCatching {
        val at = ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
        ((at - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
    }.getOrNull()
}

internal object PartMap {

    fun encode(ranges: List<PartRange>): String =
        ranges.joinToString(";") { "${it.start}-${it.end}:${it.done.get().coerceAtMost(it.end - it.start + 1)}" }

    fun decode(encoded: String, totalBytes: Long): MutableList<PartRange>? {
        if (encoded.isBlank() || totalBytes <= 0L) return null
        val ranges = encoded.split(";").mapNotNull { entry ->
            val span = entry.substringBefore(":")
            val start = span.substringBefore("-").toLongOrNull()
            val end = span.substringAfter("-", "").toLongOrNull()
            val done = entry.substringAfter(":", "").toLongOrNull()
            if (start == null || end == null || done == null || end < start) null
            else PartRange(start, end, done.coerceIn(0L, end - start + 1))
        }.sortedBy { it.start }
        if (ranges.isEmpty() || ranges.first().start != 0L || ranges.last().end != totalBytes - 1) return null
        for (i in 1 until ranges.size) {
            if (ranges[i].start != ranges[i - 1].end + 1) return null
        }
        return ranges.toMutableList()
    }

    fun equal(totalBytes: Long, parts: Int, completedMask: Long, offsets: String): MutableList<PartRange> {
        val count = parts.coerceAtLeast(1)
        val size = totalBytes / count
        val partial = offsets.split(",").mapNotNull { pair ->
            val index = pair.substringBefore(":").toIntOrNull()
            val bytes = pair.substringAfter(":", "").toLongOrNull()
            if (index != null && bytes != null) index to bytes else null
        }.toMap()
        return MutableList(count) { i ->
            val start = i * size
            val end = if (i == count - 1) totalBytes - 1 else start + size - 1
            val length = end - start + 1
            val done = when {
                i < 64 && (completedMask shr i) and 1L == 1L -> length
                else -> (partial[i] ?: 0L).coerceIn(0L, length)
            }
            PartRange(start, end, done)
        }
    }

    fun fractions(encoded: String, totalBytes: Long): List<Float>? =
        decode(encoded, totalBytes)?.map { (it.done.get().toFloat() / it.length).coerceIn(0f, 1f) }
}

internal sealed interface ParallelOutcome {
    val item: DownloadItem
    class Completed(override val item: DownloadItem) : ParallelOutcome
    class Paused(override val item: DownloadItem) : ParallelOutcome
    class FallbackSingle(override val item: DownloadItem, val waitMs: Long) : ParallelOutcome
    class Restart(override val item: DownloadItem, val reason: String) : ParallelOutcome
    class Failed(override val item: DownloadItem, val failure: DownloadFailure) : ParallelOutcome
}

internal object ParallelDownloader {

    private const val MIN_SPLIT_BYTES = 512L * 1024L
    private const val TAIL_SPLIT_BYTES = 64L * 1024L
    private const val TAIL_HEDGE_MAX_BYTES = 2L * 1024L * 1024L
    private const val TAIL_HEDGE_MIN_BYTES = 16L * 1024L
    private const val TAIL_HEDGE_MIN_AGE_MS = 1000L
    private const val TAIL_HEDGE_COOLDOWN_MS = 1500L
    private const val TAIL_HEDGE_MIN_ETA_MS = 1500L
    private const val TAIL_HEDGE_SLOW_SHARE = 0.25
    private const val HEDGE_MAX_LAG_BYTES = 512L * 1024L
    private const val BUFFER_BYTES = 256 * 1024
    private const val MONITOR_TICK_MS = 200L
    private const val CHECKPOINT_INTERVAL_MS = 6000L
    private const val RAMP_UP_INTERVAL_MS = 3000L
    private const val NO_PROGRESS_LIMIT_MS = 180_000L
    private const val MAX_BACKOFF_MS = 30_000L
    private const val BASE_BACKOFF_MS = 1000L
    private const val SPEED_WINDOW_MS = 1000L
    private const val GIVE_UP_FAILURES = 8
    private const val RANGE_STALL_MS = 12_000L
    private const val TAIL_STALL_MS = 2_500L
    private const val STALL_RETRY_MS = 500L
    private const val MAX_WHOLE_FILE_ANSWERS = 3

    private sealed interface RangeResult {
        data object Done : RangeResult
        data object Ended : RangeResult
        data object Stopped : RangeResult
        data object Hedged : RangeResult
        data object NoRangeSupport : RangeResult
        data object Stalled : RangeResult
        class RateLimited(val retryAfterSeconds: Long?, val code: Int = 429) : RangeResult
        class Restart(val reason: String) : RangeResult
        class Fatal(val failure: DownloadFailure) : RangeResult
        class Failed(val message: String) : RangeResult
    }

    suspend fun download(
        context: Context,
        initialItem: DownloadItem,
        target: DownloadTarget,
        plannedParts: Int,
        maxConnections: Int,
        speedLimiter: SpeedLimiter
    ): ParallelOutcome {
        var item = initialItem
        val id = item.id
        val totalBytes = item.totalBytes
        val ranges: MutableList<PartRange> = PartMap.decode(item.partMap, totalBytes)
            ?: PartMap.equal(totalBytes, plannedParts, item.completedPartsMask, item.partOffsets)
        val lock = Any()
        val source = DownloadSource.of(item)
        val meter = TransferMeter(id, speedLimiter)
        val host = item.url.toHttpUrlOrNull()?.host.orEmpty()
        val autoConnections = DownloadAutoTuner.isAuto(maxConnections)
        val autoSplit = DownloadAutoTuner.isAuto(item.splitParts)
        val connectionCap = if (autoConnections) DownloadAutoTuner.connectionCeiling(context) else maxConnections.coerceAtLeast(1)
        val startConnections = if (autoConnections) DownloadAutoTuner.startingConnections(context, host, connectionCap) else connectionCap
        val minSplitBytes = if (autoSplit) DownloadAutoTuner.MIN_AUTO_PART_BYTES else MIN_SPLIT_BYTES
        val ceiling = AtomicInteger(startConnections)
        val maxSafe = AtomicInteger(if (autoConnections) connectionCap else startConnections)
        val refused = AtomicInteger(0)
        val wholeFileAnswers = AtomicInteger(0)
        val rateLimitUntil = AtomicLong(0L)
        val fatal = AtomicReference<DownloadFailure?>(null)
        val restart = AtomicReference<String?>(null)
        val fallback = AtomicBoolean(false)
        val lastError = AtomicReference<DownloadFailure?>(null)
        val activeWorkers = AtomicInteger(0)
        val stopped = AtomicBoolean(false)
        val pauseSeen = AtomicBoolean(false)
        val autoController = if (autoConnections) {
            AutoConcurrencyController(ceiling, { maxSafe.get() }) { meter.effectiveLimit() }
        } else null

        val networkPool = MultiNetworkPool.createIfEnabled(context, id, FluxGetDownloadManager.rangedHttpClient)
        try {
        networkPool?.awaitReady()
        DownloadLog.i(id, "PARTS") {
            val finished = ranges.count { it.complete }
            val netSuffix = if (networkPool != null) {
                " · multi-network routes: ${networkPool.activeRouteLabels()} (${networkPool.activeRouteCount()})"
            } else ""
            "Parallel download · ${ranges.size} ranges · " +
                (if (autoConnections) "auto connections, starting at ${ceiling.get()} of up to $connectionCap" else "up to ${ceiling.get()} connections") +
                " over dedicated HTTP/1.1 connections$netSuffix" +
                (if (finished > 0) " · $finished ranges already finished" else "")
        }

        val writer = DownloadFileWriter(target.openChannel(context), BUFFER_BYTES)
        var lastSavedMap = PartMap.encode(ranges)
        var lastSavedBytes = ranges.sumOf { it.done.get() }

        fun allowedWorkers(): Int {
            val base = (ceiling.get() - refused.get()).coerceAtLeast(1)
            val routeBoost = if (autoConnections && (networkPool?.activeRouteCount() ?: 0) >= 2) 2 else 1
            return maxOf(base, routeBoost)
        }
        fun streamingConnections(): Int = synchronized(lock) { ranges.count { it.call != null && it.lastDataAt > 0L } }
        fun writeFailure(e: IOException): DownloadFailure {
            val message = e.message ?: context.getString(R.string.download_error_unknown)
            return DownloadFailure(message, DownloadRetryPolicy.kindOfMessage(message))
        }

        fun stopRequested(): Boolean {
            if (stopped.get()) return true
            val paused = DownloadLifecycle.isStopping(id)
            if (!paused && fatal.get() == null && restart.get() == null && !fallback.get() && !FluxGetDownloadManager.isRemoved(id)) return false
            if (paused) pauseSeen.set(true)
            stopped.set(true)
            return true
        }

        fun canSplitMore(): Boolean = !autoSplit || ranges.size < DownloadAutoTuner.MAX_AUTO_PARTS
        fun inTailPhase(now: Long): Boolean =
            rateLimitUntil.get() <= now &&
                refused.get() == 0 &&
                ranges.none { !it.active && !it.complete } &&
                ranges.count { !it.complete } < allowedWorkers()
        fun effectiveMinSplitBytes(now: Long): Long =
            if (inTailPhase(now)) minOf(minSplitBytes, TAIL_SPLIT_BYTES) else minSplitBytes

        fun splitRange(victim: PartRange, splitThreshold: Long, now: Long): PartRange? = synchronized(victim) {
            if (victim.hedgeActive.get()) return null
            val position = victim.position
            val remaining = victim.end - position + 1
            if (remaining < splitThreshold * 2 || !canSplitMore()) null else {
                val middle = position + remaining / 2
                val piece = PartRange(middle, victim.end, 0L).also {
                    it.active = true
                    it.primaryRunning = true
                    it.activeSince = now
                    it.lastRateAt = now
                }
                victim.end = middle - 1
                ranges.add(ranges.indexOf(victim) + 1, piece)
                DownloadLog.d(id, "SPLIT") { "Split range at $middle · ${victim.start}-${victim.end} keeps ${victim.remaining} B, new ${piece.start}-${piece.end}" }
                piece
            }
        }

        fun claim(): PartRange? = synchronized(lock) {
            val now = System.currentTimeMillis()
            val free = ranges.firstOrNull { !it.active && !it.complete && !it.hedgeActive.get() && it.retryAt <= now }
            if (free != null) {
                free.active = true
                free.primaryRunning = true
                free.activeSince = now
                free.lastRateAt = now
                free.lastRateDone = free.done.get()
                free.currentRateBps = 0L
                free.primaryCanceledByHedge = false
                free
            } else {
                val threshold = effectiveMinSplitBytes(now)
                val victim = if (canSplitMore()) {
                    ranges.filter { it.active && !it.hedgeActive.get() && it.remaining >= threshold * 2 }.maxByOrNull { it.remaining }
                } else null
                if (victim == null) null else splitRange(victim, threshold, now)
            }
        }

        fun hasWaitingRanges(): Boolean = synchronized(lock) { ranges.any { !it.active && !it.complete } }
        fun hasWork(): Boolean = synchronized(lock) {
            val now = System.currentTimeMillis()
            val splittable = canSplitMore()
            val threshold = effectiveMinSplitBytes(now)
            ranges.any { !it.complete && (!it.active || (splittable && !it.hedgeActive.get() && it.remaining >= threshold * 2)) }
        }
        fun allComplete(): Boolean = synchronized(lock) { ranges.all { it.complete } }
        fun snapshot(): List<PartRange> = synchronized(lock) { ranges.toList() }
        fun cancelLiveCalls() = snapshot().forEach {
            it.call?.cancel()
            it.hedgeCall?.cancel()
        }
        fun finishPrimary(range: PartRange) = synchronized(range) {
            range.primaryRunning = false
            range.lastDataAt = 0L
            range.call = null
            if (!range.hedgeActive.get()) range.active = false
        }
        fun finishHedge(range: PartRange) = synchronized(range) {
            range.hedgeActive.set(false)
            range.hedgeCall = null
            if (!range.primaryRunning) range.active = false
        }

        fun servesPlaceholder(response: Response): Boolean =
            DownloadFilenameResolver.looksLikePlaceholder(
                item.filename,
                response.header("Content-Type"),
                runCatching { DownloadFilenameResolver.readHead(response.body.byteStream()) }.getOrNull()
            )

        fun receive(
            range: PartRange,
            call: Call,
            route: MultiNetworkPool.Route?,
            startPosition: Long,
            isHedge: Boolean
        ): RangeResult {
            val startDone = range.done.get()
            var overtook = false
            call.execute().use { response ->
                val retryAfter = parseRetryAfterSeconds(response.header("Retry-After"))
                when {
                    response.code == 429 -> return RangeResult.RateLimited(retryAfter)
                    response.code == 403 && retryAfter != null && streamingConnections() > 0 -> return RangeResult.RateLimited(retryAfter, 403)
                }
                source.limitFailure(context, response.code)?.let { return RangeResult.Fatal(it) }
                val answer = source.rangeAnswer(response, startPosition, totalBytes)
                val wholeFromStart = answer == RangeAnswer.WHOLE && startPosition == 0L &&
                    response.header("Content-Length")?.toLongOrNull() == totalBytes
                when {
                    answer == RangeAnswer.PARTIAL -> wholeFileAnswers.set(0)
                    wholeFromStart -> Unit
                    answer == RangeAnswer.WHOLE -> when {
                        isHedge -> return RangeResult.Hedged
                        route != null && networkPool != null && networkPool.otherActiveRouteCount(route) > 0 && streamingConnections() > 0 -> {
                            networkPool.disableRoute(route, "proxy/server ignored Range header or returned non-file response")
                            return RangeResult.Failed("Range ignored on ${route.label}")
                        }
                        !source.keepsFilename && servesPlaceholder(response) -> {
                            DownloadLog.e(id, "RANGE") {
                                "Server answered a range request with ${response.header("Content-Type") ?: "an unknown type"} instead of the file; the link has probably expired"
                            }
                            return RangeResult.Fatal(DownloadFailure(context.getString(R.string.download_error_link_expired), FailureKind.TRANSIENT))
                        }
                        wholeFileAnswers.incrementAndGet() >= MAX_WHOLE_FILE_ANSWERS -> return RangeResult.NoRangeSupport
                        else -> return RangeResult.Failed("server sent the whole file instead of bytes $startPosition-")
                    }
                    else -> return when (response.code) {
                        404 -> RangeResult.Fatal(source.failure(404))
                        401, 403, 410 -> {
                            if (isHedge) {
                                RangeResult.Hedged
                            } else if (route != null && networkPool != null && networkPool.otherActiveRouteCount(route) > 0) {
                                networkPool.disableRoute(route, "HTTP ${response.code}")
                                RangeResult.Failed("HTTP ${response.code} on ${route.label}")
                            } else if (response.code == 403 && streamingConnections() > 0) {
                                RangeResult.Failed("HTTP 403")
                            } else {
                                RangeResult.Fatal(source.failure(response.code))
                            }
                        }
                        else -> RangeResult.Failed("HTTP ${response.code}")
                    }
                }
                val contentRange = ContentRangeInfo.parse(response.header("Content-Range"))
                if (contentRange != null) {
                    val remoteTotal = contentRange.total
                    if (remoteTotal != null && remoteTotal != totalBytes) {
                        return RangeResult.Restart("the file size changed on the server ($remoteTotal instead of $totalBytes bytes)")
                    }
                    if (contentRange.start != startPosition) {
                        return if (isHedge) RangeResult.Hedged
                        else RangeResult.Failed("server sent bytes ${contentRange.start}- instead of $startPosition-")
                    }
                }
                val cipher = source.cipher()
                val reader = BatchedReader(response.body.byteStream(), ByteArray(BUFFER_BYTES))
                var localPos = startPosition
                if (!isHedge) range.lastDataAt = System.currentTimeMillis()
                while (true) {
                    if (stopRequested() || Thread.currentThread().isInterrupted) return RangeResult.Stopped
                    val currentPos = range.position
                    val currentEnd = range.end
                    if (currentPos > currentEnd) break
                    if (currentPos - localPos > HEDGE_MAX_LAG_BYTES) {
                        overtook = true
                        break
                    }
                    val wanted = minOf((currentEnd - localPos + 1).coerceAtLeast(0L), BUFFER_BYTES.toLong()).toInt()
                    if (wanted <= 0) break
                    val read = reader.fill(minOf(wanted, meter.batch(BUFFER_BYTES, route?.key)))
                    if (read == -1) break
                    var behind = false
                    var finishedRange = false
                    val written = synchronized(range) {
                        val neededStart = range.position
                        val allowed = range.end - neededStart + 1
                        when {
                            allowed <= 0L -> {
                                finishedRange = true
                                0
                            }
                            localPos + read <= neededStart -> {
                                behind = true
                                0
                            }
                            localPos > neededStart -> 0
                            else -> {
                                val skip = (neededStart - localPos).toInt()
                                val count = minOf((read - skip).toLong(), allowed).toInt()
                                cipher?.process(neededStart, reader.buffer, skip, count)
                                writer.write(neededStart, reader.buffer, skip, count)
                                range.done.addAndGet(count.toLong())
                                if (range.remaining == 0L) finishedRange = true
                                count
                            }
                        }
                    }
                    localPos += read
                    if (written > 0) {
                        range.lastDataAt = System.currentTimeMillis()
                        route?.liveBytes?.addAndGet(written.toLong())
                        meter.record(written, route?.key)
                    }
                    if (finishedRange) {
                        if (isHedge) {
                            range.primaryCanceledByHedge = true
                            range.call?.cancel()
                        } else {
                            range.hedgeCall?.cancel()
                        }
                        break
                    }
                    if (behind) {
                        overtook = true
                        break
                    }
                    if (written > 0 && isHedge) {
                        // Backup racer just overtook the slow primary; cancel primary to avoid duplicate traffic.
                        range.primaryCanceledByHedge = true
                        range.call?.cancel()
                    }
                    if (localPos > range.end) break
                }
            }
            return when {
                range.complete -> RangeResult.Done
                overtook -> RangeResult.Hedged
                range.done.get() > startDone -> RangeResult.Ended
                else -> RangeResult.Failed("connection closed at byte ${range.position} before ${range.end}")
            }
        }

        fun transfer(
            range: PartRange,
            call: Call,
            route: MultiNetworkPool.Route?,
            startPosition: Long,
            isHedge: Boolean
        ): RangeResult {
            if (isHedge) range.hedgeCall = call else range.call = call
            try {
                if (stopRequested() || Thread.currentThread().isInterrupted) return RangeResult.Stopped
                return receive(range, call, route, startPosition, isHedge)
            } finally {
                if (isHedge) {
                    range.hedgeCall = null
                } else {
                    range.lastDataAt = 0L
                    range.call = null
                }
            }
        }

        suspend fun fetch(range: PartRange, isHedge: Boolean = false): Pair<RangeResult, MultiNetworkPool.Route?> {
            val startPosition = range.position
            val endPosition = range.end
            if (startPosition > endPosition) return RangeResult.Done to null
            val route = networkPool?.pickAndReserveRoute()
            val result = try {
                val request = Request.Builder()
                    .tag(FluxGetDownloadManager.CallTag::class.java, FluxGetDownloadManager.CallTag(id))
                    .header("User-Agent", item.userAgent)
                    .header("Accept", "*/*")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Accept-Encoding", "identity")
                    .apply {
                        source.applyRange(this, item.url, startPosition, endPosition, totalBytes)
                        if (item.referer.isNotEmpty()) header("Referer", item.referer)
                        if (item.cookies.isNotEmpty()) header("Cookie", item.cookies)
                    }
                    .build()
                val routeTag = if (route != null) " via ${route.label}" else ""
                val kindTag = if (isHedge) " [TAIL-HEDGE]" else ""
                DownloadLog.d(id, "RANGE") { "GET bytes=$startPosition-$endPosition$routeTag$kindTag (attempt ${range.failures + 1})" }
                val client = route?.client ?: FluxGetDownloadManager.rangedHttpClient
                HostConnectionLimiter.withPermit(host) {
                    val call = client.newCall(request)
                    withContext(DownloadDispatchers.network) {
                        runInterruptible { transfer(range, call, route, startPosition, isHedge) }
                    }
                }
            } finally {
                networkPool?.releaseRoute(route)
            }
            return result to route
        }

        fun handle(range: PartRange, result: RangeResult, startedAt: Long, startDone: Long, route: MultiNetworkPool.Route?) {
            val now = System.currentTimeMillis()
            val delivered = (range.done.get() - startDone).coerceAtLeast(0L)
            if (route != null && delivered > 0L) route.recordSuccess(delivered, now - startedAt)
            when (result) {
                is RangeResult.Done -> {
                    range.failures = 0
                    DownloadLog.i(id, "RANGE") {
                        "Range ${range.start}-${range.end} finished · ${DownloadLog.formatBytes(range.done.get() - startDone)} in ${now - startedAt} ms"
                    }
                }
                is RangeResult.Ended -> {
                    range.failures = 0
                    DownloadLog.d(id, "RANGE") { "Server ended the response at byte ${range.position}; continuing range ${range.start}-${range.end} on a new request" }
                }
                is RangeResult.Hedged -> {
                    DownloadLog.d(id, "RANGE") { "Tail race handed off range ${range.start}-${range.end} to faster connection" }
                }
                is RangeResult.Stopped -> Unit
                is RangeResult.Stalled -> {
                    val zeroDelivered = range.done.get() == startDone
                    val routeHasFallback = route != null && networkPool != null && networkPool.otherActiveRouteCount(route) > 0
                    if (route != null && zeroDelivered && route.disabled.get() && routeHasFallback) {
                        range.retryAt = now
                    } else if (route != null && zeroDelivered && routeHasFallback &&
                        route.recordFailure() >= MultiNetworkPool.MAX_ROUTE_FAILURES
                    ) {
                        networkPool.disableRoute(route, "repeated stalls with no data")
                        range.retryAt = now
                    } else {
                        range.failures++
                        lastError.set(DownloadFailure("Connection stalled at byte ${range.position}", FailureKind.TRANSIENT))
                        range.retryAt = now + STALL_RETRY_MS
                    }
                }
                is RangeResult.NoRangeSupport -> {
                    DownloadLog.w(id, "RANGE") { "Server answered $MAX_WHOLE_FILE_ANSWERS range requests in a row with the whole file; switching to a single connection" }
                    fallback.set(true)
                }
                is RangeResult.Restart -> restart.compareAndSet(null, result.reason)
                is RangeResult.Fatal -> {
                    DownloadLog.e(id, "RANGE") { "Range ${range.start}-${range.end}: ${result.failure.message}" }
                    fatal.compareAndSet(null, result.failure)
                }
                is RangeResult.RateLimited -> {
                    val backoffSeconds = DownloadRetryPolicy.rateLimitWaitSeconds(result.retryAfterSeconds, range.failures)
                    rateLimitUntil.updateAndGet { maxOf(it, now + backoffSeconds * 1000L) }
                    range.failures++
                    range.retryAt = now + backoffSeconds * 1000L
                    lastError.set(source.failure(result.code))
                    if (ceiling.get() > 1) {
                        val shrunk = ceiling.updateAndGet { (it - 1).coerceAtLeast(1) }
                        maxSafe.updateAndGet { minOf(it, shrunk) }
                        DownloadLog.w(id, "RANGE") { "Rate limited (HTTP ${result.code}) · waiting ${backoffSeconds}s · connections reduced to $shrunk" }
                    } else {
                        DownloadLog.w(id, "RANGE") { "Rate limited with one connection · waiting ${backoffSeconds}s and keeping the finished ranges" }
                    }
                }
                is RangeResult.Failed -> {
                    val routeHasFallback = route != null && networkPool != null && networkPool.otherActiveRouteCount(route) > 0
                    val zeroDelivered = range.done.get() == startDone
                    if (route != null && zeroDelivered && route.disabled.get() && routeHasFallback) {
                        range.retryAt = now
                        DownloadLog.d(id, "NET") { "Re-queuing ${range.start}-${range.end} immediately on healthy route" }
                    } else if (route != null && zeroDelivered && routeHasFallback &&
                        route.recordFailure() >= MultiNetworkPool.MAX_ROUTE_FAILURES
                    ) {
                        networkPool.disableRoute(route, result.message)
                        range.retryAt = now
                    } else {
                        range.failures++
                        lastError.set(DownloadFailure(result.message, FailureKind.TRANSIENT))
                        val backoff = DownloadRetryPolicy.backoffMillis(BASE_BACKOFF_MS, range.failures, MAX_BACKOFF_MS)
                        range.retryAt = now + backoff
                        val turnedAway = zeroDelivered && streamingConnections() > 0 && !routeHasFallback
                        if (turnedAway) {
                            val limit = refused.updateAndGet { minOf(it + 1, ceiling.get() - 1).coerceAtLeast(0) }
                            DownloadLog.w(id, "RANGE") {
                                "New connection for ${range.start}-${range.end} was turned away: ${result.message} · " +
                                    "using ${(ceiling.get() - limit).coerceAtLeast(1)} connections for now, the neighbouring range can take over its bytes"
                            }
                        } else {
                            DownloadLog.w(id, "RANGE") {
                                "Range ${range.start}-${range.end} failed: ${result.message} · failure ${range.failures} · back in the pool in ${backoff} ms"
                            }
                        }
                    }
                }
            }
        }

        val previousTotal = AtomicLong(ranges.sumOf { it.done.get() })
        val lastProgressAt = AtomicLong(System.currentTimeMillis())

        var writeError: IOException? = null
        try {
            coroutineScope {
                val jobs = mutableListOf<Job>()

                fun spawnWorker() {
                    activeWorkers.incrementAndGet()
                    jobs += launch(DownloadDispatchers.network) {
                        try {
                            while (isActive && !stopRequested()) {
                                if (activeWorkers.get() > allowedWorkers()) break
                                val wait = rateLimitUntil.get() - System.currentTimeMillis()
                                if (wait > 0L) {
                                    delay(wait)
                                    continue
                                }
                                val range = claim()
                                if (range == null) {
                                    if (hasWaitingRanges()) {
                                        delay(250L)
                                        continue
                                    }
                                    break
                                }
                                val startedAt = System.currentTimeMillis()
                                val startDone = range.done.get()
                                val fetchedPair = try {
                                    fetch(range, isHedge = false)
                                } catch (e: CancellationException) {
                                    range.stalled = false
                                    finishPrimary(range)
                                    throw e
                                } catch (e: Throwable) {
                                    val failedWrite = writer.failure
                                    val errResult = when {
                                        failedWrite != null -> RangeResult.Fatal(writeFailure(failedWrite))
                                        stopRequested() || !isActive -> RangeResult.Stopped
                                        range.primaryCanceledByHedge || range.complete -> RangeResult.Hedged
                                        else -> RangeResult.Failed("${e.javaClass.simpleName}: ${e.message}")
                                    }
                                    errResult to null
                                }
                                val fetched = fetchedPair.first
                                val route = fetchedPair.second
                                val result = when {
                                    range.primaryCanceledByHedge && fetched !is RangeResult.Done && fetched !is RangeResult.Stopped -> RangeResult.Hedged
                                    range.stalled && fetched !is RangeResult.Done && fetched !is RangeResult.Stopped && fetched !is RangeResult.Hedged -> RangeResult.Stalled
                                    else -> fetched
                                }
                                range.primaryCanceledByHedge = false
                                range.stalled = false
                                handle(range, result, startedAt, startDone, route)
                                finishPrimary(range)
                            }
                        } finally {
                            activeWorkers.decrementAndGet()
                        }
                    }
                }

                fun spawnHedge(range: PartRange) {
                    val canStart = synchronized(range) {
                        if (!range.active || range.complete || !range.primaryRunning || range.hedgeActive.get()) false
                        else {
                            range.hedgeActive.set(true)
                            range.lastHedgeAt = System.currentTimeMillis()
                            true
                        }
                    }
                    if (!canStart) return
                    jobs += launch(DownloadDispatchers.network) {
                        try {
                            val startedAt = System.currentTimeMillis()
                            val startDone = range.done.get()
                            DownloadLog.i(id, "RANGE") {
                                "Tail hedge started for ${range.position}-${range.end} (${DownloadLog.formatBytes(range.remaining)} left)"
                            }
                            val fetchedPair = try {
                                fetch(range, isHedge = true)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Throwable) {
                                null
                            }
                            if (fetchedPair != null) {
                                val (result, route) = fetchedPair
                                if (result is RangeResult.Done || result is RangeResult.Ended || result is RangeResult.Hedged) {
                                    handle(range, result, startedAt, startDone, route)
                                } else if (result is RangeResult.Restart || result is RangeResult.Fatal) {
                                    handle(range, result, startedAt, startDone, route)
                                }
                            }
                        } finally {
                            finishHedge(range)
                        }
                    }
                }

                repeat(allowedWorkers()) { spawnWorker() }

                var lastNotifyBytes = previousTotal.get()
                var lastPublishedSpeed = item.speedBytesPerSec
                val sampler = SpeedSampler(SPEED_WINDOW_MS, previousTotal.get(), item.speedBytesPerSec)
                var peakSpeedBps = item.speedBytesPerSec
                var lastCheckpoint = System.currentTimeMillis()
                var lastRampUp = System.currentTimeMillis()
                var lastRefusalRetry = System.currentTimeMillis()

                try {
                    while (true) {
                        delay(MONITOR_TICK_MS)
                        if (FluxGetDownloadManager.isRemoved(id)) {
                            jobs.forEach { it.cancel() }
                            throw CancellationException("removed")
                        }
                        val current = snapshot()
                        val total = current.sumOf { it.done.get() }
                        val now = System.currentTimeMillis()
                        if (total != previousTotal.get()) {
                            previousTotal.set(total)
                            lastProgressAt.set(now)
                        }
                        val sampledSpeed = sampler.sample(total, now)
                        if (sampledSpeed > peakSpeedBps) peakSpeedBps = sampledSpeed
                        networkPool?.sampleSpeeds(now)
                        current.forEach { range ->
                            if (range.active && !range.complete) {
                                val elapsed = now - range.lastRateAt
                                if (elapsed >= 500L) {
                                    val doneNow = range.done.get()
                                    range.currentRateBps = ((doneNow - range.lastRateDone).coerceAtLeast(0L) * 1000L) / elapsed
                                    range.lastRateDone = doneNow
                                    range.lastRateAt = now
                                }
                            }
                        }
                        val shouldPublish = total - lastNotifyBytes >= 65536L || sampledSpeed != lastPublishedSpeed
                        val shouldCheckpoint = now - lastCheckpoint >= CHECKPOINT_INTERVAL_MS
                        if (shouldPublish || shouldCheckpoint) {
                            val encoded = PartMap.encode(current)
                            if (shouldPublish) {
                                lastNotifyBytes = total
                                lastPublishedSpeed = sampledSpeed
                                item = item.copy(
                                    bytesDownloaded = total,
                                    partMap = encoded,
                                    partProgress = current.map { (it.done.get().toFloat() / it.length).coerceIn(0f, 1f) },
                                    activeConnections = activeWorkers.get(),
                                    speedBytesPerSec = sampledSpeed
                                )
                                DownloadNotificationHelper.showProgressNotificationThrottled(context, item)
                                FluxGetDownloadManager.publish(item)
                            }
                            if (shouldCheckpoint) {
                                lastCheckpoint = now
                                try {
                                    withContext(Dispatchers.IO) { runInterruptible { writer.flush() } }
                                    lastSavedMap = encoded
                                    lastSavedBytes = total
                                    FluxGetDownloadManager.checkpointProgress(id, total, 0L, "", encoded, item.generation)
                                } catch (e: IOException) {
                                    fatal.compareAndSet(null, writeFailure(e))
                                }
                            }
                        }
                        val tailPhase = inTailPhase(now)
                        val stallLimitMs = if (tailPhase) TAIL_STALL_MS else RANGE_STALL_MS
                        if (!meter.isLimited() && rateLimitUntil.get() <= now) {
                            current.forEach { range ->
                                val last = range.lastDataAt
                                val call = range.call
                                if (last > 0L && call != null && now - last >= stallLimitMs) {
                                    range.lastDataAt = 0L
                                    range.stalled = true
                                    DownloadLog.w(id, "RANGE") {
                                        "Range ${range.start}-${range.end} received no data for ${stallLimitMs / 1000.0}s at byte ${range.position}; reconnecting"
                                    }
                                    call.cancel()
                                    range.hedgeCall?.cancel()
                                }
                            }
                            if (tailPhase && source !is DownloadSource.Mega && refused.get() == 0 && (autoConnections || maxConnections > 1)) {
                                current.forEach { range ->
                                    val rem = range.remaining
                                    val age = now - range.activeSince
                                    val hedgeCooldownOk = now - range.lastHedgeAt >= TAIL_HEDGE_COOLDOWN_MS
                                    val rate = range.currentRateBps
                                    val etaMs = if (rate > 0L) (rem * 1000L) / rate else Long.MAX_VALUE
                                    val slowRelativeToPeak = peakSpeedBps > 0L && rate < (peakSpeedBps * TAIL_HEDGE_SLOW_SHARE)
                                    val slowAbsolute = rate < 256L * 1024L
                                    if (range.active && range.primaryRunning && !range.complete && !range.hedgeActive.get() &&
                                        rem in TAIL_HEDGE_MIN_BYTES..TAIL_HEDGE_MAX_BYTES &&
                                        age >= TAIL_HEDGE_MIN_AGE_MS && hedgeCooldownOk &&
                                        etaMs >= TAIL_HEDGE_MIN_ETA_MS && (slowRelativeToPeak || slowAbsolute)
                                    ) {
                                        spawnHedge(range)
                                    }
                                }
                            }
                        }
                        if (autoController != null) {
                            autoController.onTick(now, total, canGrow = hasWork(), blocked = rateLimitUntil.get() > now)
                        } else if (now - lastRampUp >= RAMP_UP_INTERVAL_MS) {
                            lastRampUp = now
                            if (ceiling.get() < maxSafe.get() && rateLimitUntil.get() <= now) ceiling.incrementAndGet()
                        }
                        if (refused.get() > 0 && now - lastRefusalRetry >= RAMP_UP_INTERVAL_MS && rateLimitUntil.get() <= now) {
                            lastRefusalRetry = now
                            refused.updateAndGet { (it - 1).coerceAtLeast(0) }
                        }
                        val error = lastError.get()
                        if (error != null && now - lastProgressAt.get() >= NO_PROGRESS_LIMIT_MS &&
                            current.any { !it.complete && it.failures >= GIVE_UP_FAILURES }
                        ) {
                            DownloadLog.e(id, "PARTS") { "No progress for ${NO_PROGRESS_LIMIT_MS / 1000}s and ranges keep failing; giving up with \"${error.message}\"" }
                            fatal.compareAndSet(null, error)
                        }
                        if (stopRequested()) {
                            cancelLiveCalls()
                            jobs.forEach { it.cancel() }
                            break
                        }
                        if (allComplete()) break
                        val needed = allowedWorkers() - activeWorkers.get()
                        if (needed > 0 && hasWork()) repeat(needed) { spawnWorker() }
                    }
                } finally {
                    stopped.set(true)
                    cancelLiveCalls()
                }
            }
        } finally {
            writeError = withContext(NonCancellable + Dispatchers.IO) { writer.finish() }
        }
        writeError?.let { DownloadLog.e(id, "FILE") { "Writing the file failed: ${it.message}; keeping the progress saved before the error" } }

        if (autoConnections) DownloadAutoTuner.rememberConnections(context, host, ceiling.get())
        val finalRanges = snapshot()
        val total = if (writeError != null) lastSavedBytes else finalRanges.sumOf { it.done.get() }
        item = item.copy(
            bytesDownloaded = total,
            partMap = if (writeError != null) lastSavedMap else PartMap.encode(finalRanges),
            completedPartsMask = 0L,
            partOffsets = "",
            partProgress = finalRanges.map { (it.done.get().toFloat() / it.length).coerceIn(0f, 1f) },
            activeConnections = 0
        )
        if (FluxGetDownloadManager.isRemoved(id)) throw CancellationException("removed")
        writeError?.let { return ParallelOutcome.Failed(item, writeFailure(it)) }
        if (DownloadLifecycle.isStopping(id) || pauseSeen.get()) return ParallelOutcome.Paused(item)
        restart.get()?.let { return ParallelOutcome.Restart(item, it) }
        if (fallback.get()) {
            var prefix = 0L
            for (range in finalRanges) {
                prefix += range.done.get()
                if (!range.complete) break
            }
            DownloadLog.i(id, "PARTS") { "Continuing with one connection from byte $prefix (the contiguous downloaded prefix)" }
            return ParallelOutcome.FallbackSingle(
                item.copy(bytesDownloaded = prefix, partMap = "", partProgress = emptyList()),
                (rateLimitUntil.get() - System.currentTimeMillis()).coerceAtLeast(0L)
            )
        }
        fatal.get()?.let { return ParallelOutcome.Failed(item, it) }
        if (total != totalBytes || finalRanges.any { !it.complete }) {
            return ParallelOutcome.Failed(
                item,
                DownloadFailure(context.getString(R.string.download_error_size_mismatch, DownloadLog.formatBytes(total), DownloadLog.formatBytes(totalBytes)), FailureKind.TRANSIENT)
            )
        }
        return ParallelOutcome.Completed(item.copy(partMap = ""))
        } finally {
            if (networkPool != null) {
                DownloadLog.i(id, "NET") { "Multi-network summary: ${networkPool.summary()}" }
                networkPool.close()
            }
        }
    }
}
