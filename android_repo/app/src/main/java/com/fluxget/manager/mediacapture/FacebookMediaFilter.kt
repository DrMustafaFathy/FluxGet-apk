package com.fluxget.manager.mediacapture

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Snapshot of the currently active/playing HTML5 `<video>` element on Facebook,
 * reported by lightweight read-only JS in `media_scanner.js`.
 */
data class ActiveVideoContext(
    val pageUrl: String = "",
    val sourceKey: String = "",
    val activeSrcs: Set<String> = emptySet(),
    val poster: String = "",
    val title: String = "",
    val width: Int? = null,
    val height: Int? = null,
    val switchedAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val activeVideoId: String? = null,
    val durationSeconds: Double? = null
)

/**
 * Pure-Kotlin helper that:
 * 1. Validates genuine subtitle URLs/MIMEs/payloads and rejects fake `.srt` / stub entries.
 * 2. Deduplicates Facebook byte-range/chunk URLs (`bytestart`, `byteend`, `range`).
 * 3. Isolates only the active/playing Facebook video or Reel (plus its paired audio track)
 *    while leaving non-Facebook multi-video sites completely untouched.
 */
object FacebookMediaFilter {

    const val MIN_SUBTITLE_BYTES = 128L

    val SUBTITLE_EXTENSIONS = setOf("srt", "vtt", "ass", "ssa", "ttml")

    private val GENUINE_SUBTITLE_MIMES = setOf(
        "application/x-subrip",
        "text/vtt",
        "application/ttml+xml",
        "text/ttml+xml",
        "text/x-ssa",
        "text/ssa"
    )

    private val REJECTED_SUBTITLE_MIME_EXACT = setOf(
        "text/html",
        "application/json",
        "text/javascript",
        "application/javascript",
        "application/x-javascript",
        "text/css"
    )

    private val RANGE_PARAMS = setOf("bytestart", "byteend", "range")

    private val FACEBOOK_SUBTITLE_STUB_MARKERS = listOf(
        "/captions/empty",
        "/subtitles/empty",
        "/api/graphql",
        "/ajax/",
        "/logging",
        "placeholder",
        "auto_caption_stub",
        "dummy"
    )

    private val CUE_MARKER_REGEX = Regex(
        """(?:\d{1,2}:)?\d{1,2}:\d{2}[.,]\d{1,3}\s*-->\s*(?:\d{1,2}:)?\d{1,2}:\d{2}[.,]\d{1,3}|^WEBVTT\b|^Dialogue:|<tt[\s>]""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
    )

    /** Returns the lowercased file extension from the URL **path** only (never query params). */
    fun pathExtension(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        val path = runCatching { URI(rawUrl.trim()).rawPath }.getOrNull().orEmpty()
        val lastSeg = path.substringAfterLast('/')
        val dot = lastSeg.lastIndexOf('.')
        return if (dot >= 0 && dot < lastSeg.length - 1) {
            lastSeg.substring(dot + 1).lowercase()
        } else {
            ""
        }
    }

    fun isGenuineSubtitleExtension(ext: String?): Boolean =
        !ext.isNullOrBlank() && ext.lowercase() in SUBTITLE_EXTENSIONS

    fun isHttpUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val scheme = runCatching { URI(rawUrl.trim()).scheme?.lowercase() }.getOrNull() ?: return false
        return scheme == "http" || scheme == "https"
    }

    fun isRejectedSubtitleMime(contentType: String?): Boolean {
        val ct = normalizeMime(contentType) ?: return false
        if (ct in REJECTED_SUBTITLE_MIME_EXACT) return true
        if (ct.contains("javascript") || ct.contains("json")) return true
        return ct.startsWith("image/") || ct.startsWith("video/") || ct.startsWith("audio/")
    }

    fun isGenuineSubtitleMime(contentType: String?): Boolean {
        val ct = normalizeMime(contentType) ?: return false
        if (isRejectedSubtitleMime(ct)) return false
        return ct in GENUINE_SUBTITLE_MIMES
    }

    fun isFacebookPlaceholderSubtitleUrl(rawUrl: String?): Boolean {
        if (!isHttpUrl(rawUrl)) return true
        val lower = rawUrl!!.trim().lowercase()
        return FACEBOOK_SUBTITLE_STUB_MARKERS.any { lower.contains(it) }
    }

    /**
     * Strict validation of a fetched subtitle response payload.
     * Rejects known `<128B` responses, rejected MIMEs, HTML/JSON bodies, and bodies without cue markers.
     */
    fun isValidSubtitlePayload(
        bodyText: String?,
        contentLength: Long? = null,
        contentType: String? = null
    ): Boolean {
        if (isRejectedSubtitleMime(contentType)) return false
        if (contentLength != null && contentLength < MIN_SUBTITLE_BYTES) return false
        if (bodyText == null) return true
        val trimmed = bodyText.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return false
        if (bodyText.toByteArray(Charsets.UTF_8).size < MIN_SUBTITLE_BYTES && !CUE_MARKER_REGEX.containsMatchIn(trimmed)) {
            return false
        }
        val lowerHead = trimmed.take(64).lowercase()
        if (lowerHead.startsWith("<!doctype") || lowerHead.startsWith("<html") ||
            lowerHead.startsWith("{") || lowerHead.startsWith("[")
        ) {
            return false
        }
        return CUE_MARKER_REGEX.containsMatchIn(trimmed)
    }

    fun shouldAcceptSubtitleCandidate(
        url: String?,
        pageUrl: String?,
        contentType: String?,
        contentLength: Long?,
        fromTrackTag: Boolean,
        confirmedValidPayload: Boolean
    ): Boolean {
        if (!isHttpUrl(url)) return false
        if (isRejectedSubtitleMime(contentType)) return false
        if (contentLength != null && contentLength < MIN_SUBTITLE_BYTES) return false
        val hasGenuineExt = isGenuineSubtitleExtension(pathExtension(url))
        val hasGenuineMime = isGenuineSubtitleMime(contentType)
        if (!hasGenuineExt && !hasGenuineMime) return false
        if (PageMediaIdentity.isFacebookHost(pageUrl) || PageMediaIdentity.isFacebookHost(url)) {
            if (isFacebookPlaceholderSubtitleUrl(url)) return false
            return confirmedValidPayload || (fromTrackTag && (hasGenuineMime || contentLength == null || contentLength >= MIN_SUBTITLE_BYTES))
        }
        return true
    }

    fun shouldKeepSubtitleInFacebookList(media: DetectedMedia): Boolean {
        if (media.kind != MediaKind.SUBTITLE) return true
        return shouldAcceptSubtitleCandidate(
            url = media.url,
            pageUrl = media.pageUrl,
            contentType = media.mimeType,
            contentLength = media.sizeBytes,
            fromTrackTag = media.fromTrackTag,
            confirmedValidPayload = media.subtitleVerified || (media.cueCount ?: 0) > 0
        )
    }

    /** Normalized subtitle dedupe key: lowercased URL path + language/label (ignoring query tokens). */
    fun normalizeSubtitleKey(media: DetectedMedia): String {
        val uri = runCatching { URI(media.url) }.getOrNull()
        val host = uri?.host?.lowercase().orEmpty()
        val path = uri?.rawPath?.lowercase().orEmpty().ifBlank { media.url.substringBefore('?').lowercase() }
        val lang = media.language?.trim()?.lowercase().orEmpty()
        val label = media.label?.trim()?.lowercase().orEmpty()
        return "sub:$host$path#$lang#$label"
    }

    /** Returns true if the URL carries byte-range chunk query params (`bytestart`, `byteend`, `range`). */
    fun hasRangeParams(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val query = runCatching { URI(rawUrl.trim()).rawQuery }.getOrNull() ?: return false
        return parseQueryParams(query).keys.any { it.lowercase() in RANGE_PARAMS }
    }

    /** Strips byte-range chunk query params (`bytestart`, `byteend`, `range`) so chunks collapse to one URL. */
    fun stripRangeParams(rawUrl: String): String {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return rawUrl.trim()
        val query = uri.rawQuery ?: return rawUrl.substringBefore('#')
        val kept = parseQueryParams(query).filterKeys { it.lowercase() !in RANGE_PARAMS }
        return try {
            val newQuery = if (kept.isEmpty()) null else kept.entries.joinToString("&") { (k, v) ->
                if (v.isEmpty()) encode(k) else "${encode(k)}=${encode(v)}"
            }
            URI(uri.scheme, uri.authority, uri.path, newQuery, null).toString()
        } catch (_: Exception) {
            rawUrl.substringBefore('#')
        }
    }

    fun facebookDedupeKey(media: DetectedMedia): String {
        if (media.kind == MediaKind.SUBTITLE) return normalizeSubtitleKey(media)
        val cleanUrl = stripRangeParams(media.url)
        return if (media.groupUrl != null && media.url == media.groupUrl) {
            "$cleanUrl#${media.width}x${media.height}#${media.bandwidthBitsPerSec}#${media.mimeType}#${media.representationId}#${media.language}"
        } else {
            cleanUrl
        }
    }

    /**
     * Filters and deduplicates captured items strictly for Facebook hosts.
     * For all non-Facebook hosts, returns [items] unchanged.
     */
    fun filter(
        items: List<DetectedMedia>,
        pageUrl: String?,
        activeContext: ActiveVideoContext?
    ): List<DetectedMedia> {
        if (items.isEmpty()) return items
        if (!PageMediaIdentity.isFacebookHost(pageUrl)) {
            return items.filterNot { PageMediaIdentity.isFacebookHost(it.pageUrl) }
        }

        // 1. Exclude fake/unconfirmed subtitles before counting or listing.
        val withoutFakeSubs = items.filter { it.kind != MediaKind.SUBTITLE || shouldKeepSubtitleInFacebookList(it) }

        // 2. Scope by canonical Reel/video sourceKey so stale previous-Reel captures drop immediately.
        val currentKey = PageMediaIdentity.canonicalKey(pageUrl)
        val keyScoped = if (currentKey != null) {
            val matching = withoutFakeSubs.filter {
                val itemKey = PageMediaIdentity.canonicalKey(it.pageUrl)
                itemKey == null || itemKey == currentKey
            }
            matching.ifEmpty { withoutFakeSubs }
        } else {
            withoutFakeSubs
        }

        // 3. Collapse byte-range / chunk duplicates, keeping the entry with the richest metadata.
        val deduped = dedupePreferringBest(keyScoped)

        // 4. Separate genuine subtitles from video/audio streams.
        val mediaOnly = deduped.filter { it.kind != MediaKind.SUBTITLE }
        val validSubs = deduped.filter { it.kind == MediaKind.SUBTITLE }
        if (mediaOnly.isEmpty()) return validSubs

        val pageVideoId = PageMediaIdentity.videoId(pageUrl)
        val targetVideoId = activeContext?.activeVideoId?.takeIf { it.isNotBlank() } ?: pageVideoId
        val filteredMedia = if (currentKey != null) {
            keepAllQualitiesForSingleVideo(mediaOnly, targetVideoId, activeContext)
        } else {
            isolateActiveStreams(mediaOnly, targetVideoId, activeContext)
        }

        // 5. Safe fallback: never return an empty list if non-subtitle captures exist for this page.
        val efgById = mediaOnly.mapNotNull { item -> parseEfg(item.url)?.let { item.id to it } }.toMap()
        val selectedMedia = filteredMedia.ifEmpty { fallbackLatestMedia(mediaOnly) }
        val finalMedia = dropUnresolvedRawTracks(selectedMedia, efgById)
        return finalMedia + validSubs
    }

    private fun isResolvedVideo(media: DetectedMedia): Boolean =
        !media.groupUrl.isNullOrBlank() ||
            media.width != null ||
            media.height != null ||
            media.durationSeconds != null ||
            media.label.equals("HD", ignoreCase = true) ||
            media.label.equals("SD", ignoreCase = true)

    /**
     * Drops raw unresolved fMP4/DASH track files intercepted from player requests (no manifest group,
     * no resolution, no duration, no HD/SD label, or audio-only `efg` tags disguised as MP4 video)
     * whenever at least one clean resolved video quality exists for the same Facebook video.
     */
    private fun dropUnresolvedRawTracks(
        items: List<DetectedMedia>,
        efgById: Map<String, EfgInfo>
    ): List<DetectedMedia> {
        val videos = items.filter { it.kind == MediaKind.VIDEO }
        val audios = items.filter { it.kind == MediaKind.AUDIO }
        if (videos.isEmpty()) return items

        val nonAudioVideos = videos.filter { efgById[it.id]?.isAudioTag != true }.ifEmpty { videos }
        val resolvedVideos = nonAudioVideos.filter(::isResolvedVideo)
        if (resolvedVideos.isEmpty()) return nonAudioVideos + audios

        val nonRangeResolved = resolvedVideos.filter { !it.groupUrl.isNullOrBlank() || !hasRangeParams(it.url) }
        val finalVideos = nonRangeResolved.ifEmpty { resolvedVideos }
        return finalVideos + audios
    }

    private data class EfgInfo(
        val videoId: String?,
        val xpvAssetId: String?,
        val durationSeconds: Double?,
        val isAudioTag: Boolean
    ) {
        val primaryAssetKey: String? get() = videoId ?: xpvAssetId
    }

    private fun parseEfg(rawUrl: String?): EfgInfo? {
        if (rawUrl.isNullOrBlank() || !rawUrl.contains("efg=")) return null
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val efgRaw = parseQueryParams(uri.rawQuery)["efg"]?.takeIf { it.isNotBlank() } ?: return null
        val normalized = efgRaw.replace('-', '+').replace('_', '/')
        val padded = when (normalized.length % 4) {
            2 -> "$normalized=="
            3 -> "$normalized="
            else -> normalized
        }
        val decoded = runCatching {
            String(java.util.Base64.getDecoder().decode(padded), StandardCharsets.UTF_8)
        }.getOrNull()?.takeIf { it.startsWith("{") } ?: return null
        return runCatching {
            val json = org.json.JSONObject(decoded)
            val videoId = json.opt("video_id")?.toString()?.takeIf { it.isNotBlank() && it != "0" && it != "null" }
            val xpvAssetId = json.opt("xpv_asset_id")?.toString()?.takeIf { it.isNotBlank() && it != "0" && it != "null" }
            val dur = json.optDouble("duration_s", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
            val tag = json.optString("vencode_tag").lowercase()
            val isAudio = tag.contains("audio") || tag.contains("heaac") || tag.contains("_aac")
            EfgInfo(videoId = videoId, xpvAssetId = xpvAssetId, durationSeconds = dur, isAudioTag = isAudio)
        }.getOrNull()
    }

    private fun effectiveDuration(media: DetectedMedia, efg: EfgInfo?): Double? =
        media.durationSeconds?.takeIf { it > 0.0 } ?: efg?.durationSeconds

    private fun assetMatchesSet(media: DetectedMedia, efg: EfgInfo?, ids: Set<String>): Boolean {
        if (ids.isEmpty()) return false
        if (media.sourceVideoId != null && media.sourceVideoId in ids) return true
        if (efg?.videoId != null && efg.videoId in ids) return true
        if (efg?.xpvAssetId != null && efg.xpvAssetId in ids) return true
        return false
    }

    private fun collectAssetIds(items: List<DetectedMedia>, efgById: Map<String, EfgInfo>): Set<String> =
        buildSet {
            for (item in items) {
                item.sourceVideoId?.takeIf { it.isNotBlank() }?.let(::add)
                val efg = efgById[item.id]
                efg?.videoId?.let(::add)
                efg?.xpvAssetId?.let(::add)
            }
        }

    /**
     * On a dedicated single-video/Reel page (`canonicalKey != null`), deterministically isolate
     * the requested video (by `sourceVideoId`, `efg` `video_id`/`xpv_asset_id`, active `<video>` src,
     * or duration) while keeping ALL of its captured qualities (DASH + progressive 360p/720p/etc.)
     * and excluding suggested/preloaded videos from the same page.
     */
    private fun keepAllQualitiesForSingleVideo(
        mediaOnly: List<DetectedMedia>,
        pageVideoId: String?,
        activeContext: ActiveVideoContext?
    ): List<DetectedMedia> {
        val videos = mediaOnly.filter { it.kind == MediaKind.VIDEO }
        val audios = mediaOnly.filter { it.kind == MediaKind.AUDIO }
        if (videos.isEmpty()) return audios

        val efgById = mediaOnly.mapNotNull { item -> parseEfg(item.url)?.let { item.id to it } }.toMap()
        val activeCleanSrcs = activeContext?.activeSrcs
            .orEmpty()
            .filter { isHttpUrl(it) }
            .map { stripRangeParams(it) }
            .toSet()

        // Priority 0: If the user swiped to a different active `<video>` whose URL is already captured
        // (even if the URL bar stayed on the first Reel), lock immediately onto that active Reel.
        if (activeCleanSrcs.isNotEmpty()) {
            val activeMatched = videos.filter {
                stripRangeParams(it.url) in activeCleanSrcs ||
                    (it.groupUrl != null && stripRangeParams(it.groupUrl) in activeCleanSrcs)
            }
            if (activeMatched.any(::isResolvedVideo)) {
                return expandCompanionQualities(activeMatched, videos, audios, efgById, pageVideoId)
            }
        }

        // Priority 1: Exact match against the target videoId (active Reel's videoId when available, else page URL's videoId).
        if (!pageVideoId.isNullOrBlank()) {
            val exactVideos = videos.filter {
                it.sourceVideoId == pageVideoId || efgById[it.id]?.videoId == pageVideoId
            }
            if (exactVideos.isNotEmpty()) {
                return expandCompanionQualities(exactVideos, videos, audios, efgById, pageVideoId)
            }
        }

        // Priority 2: Best DASH/HLS manifest group (preferring active `<video>` src / `sourceVideoId`,
        // then richest quality count, then earliest capture so preloaded next Reels don't win).
        val manifestVideos = videos.filter { !it.groupUrl.isNullOrBlank() }
        if (manifestVideos.isNotEmpty()) {
            val bestGroup = manifestVideos
                .groupBy { stripRangeParams(it.groupUrl!!) }
                .entries
                .maxWithOrNull(
                    compareBy<Map.Entry<String, List<DetectedMedia>>> { entry ->
                        if (entry.key in activeCleanSrcs || entry.value.any { stripRangeParams(it.url) in activeCleanSrcs }) 1 else 0
                    }
                        .thenBy { entry -> if (entry.value.any { !it.sourceVideoId.isNullOrBlank() }) 1 else 0 }
                        .thenBy { it.value.size }
                        .thenByDescending { entry -> entry.value.minOf { it.detectedAtMillis } }
                )?.key
            val groupVideos = if (bestGroup != null) {
                manifestVideos.filter { stripRangeParams(it.groupUrl!!) == bestGroup }
            } else {
                manifestVideos
            }
            val groupAssets = collectAssetIds(groupVideos, efgById)
            val groupDurations = groupVideos.mapNotNull { effectiveDuration(it, efgById[it.id]) }
            val matchingStandalone = videos.filter { v ->
                if (!v.groupUrl.isNullOrBlank()) return@filter false
                val efg = efgById[v.id]
                val vDur = effectiveDuration(v, efg)
                when {
                    assetMatchesSet(v, efg, groupAssets) -> true
                    v.sourceVideoId != null && groupAssets.isNotEmpty() -> v.sourceVideoId in groupAssets
                    groupDurations.isNotEmpty() && vDur != null -> groupDurations.any { kotlin.math.abs(it - vDur) <= 2.5 }
                    v.label == "HD" || v.label == "SD" -> true
                    else -> false
                }
            }
            val groupAudios = if (bestGroup != null) {
                audios.filter { it.groupUrl != null && stripRangeParams(it.groupUrl) == bestGroup }
            } else {
                audios
            }
            val fallbackAudios = if (groupAudios.isEmpty()) {
                audios.filter { assetMatchesSet(it, efgById[it.id], groupAssets) }.ifEmpty { emptyList() }
            } else {
                groupAudios
            }
            return groupVideos + matchingStandalone + fallbackAudios
        }

        // Priority 3: Only standalone progressive videos — cluster by efg `xpv_asset_id`/`video_id`
        // (or duration bucket when efg is absent) so two unrelated Reels (e.g. 24s vs 53s) never mix.
        return selectBestProgressiveCluster(
            videos = videos,
            audios = audios,
            efgById = efgById,
            pageVideoId = pageVideoId,
            activeCleanSrcs = activeCleanSrcs,
            preferLatest = false
        )
    }

    private fun selectBestProgressiveCluster(
        videos: List<DetectedMedia>,
        audios: List<DetectedMedia>,
        efgById: Map<String, EfgInfo>,
        pageVideoId: String?,
        activeCleanSrcs: Set<String>,
        preferLatest: Boolean
    ): List<DetectedMedia> {
        val clustered = videos.groupBy { v ->
            val efg = efgById[v.id]
            when {
                !v.sourceVideoId.isNullOrBlank() -> "vid:${v.sourceVideoId}"
                efg?.videoId != null -> "vid:${efg.videoId}"
                efg?.xpvAssetId != null -> "xpv:${efg.xpvAssetId}"
                else -> {
                    val dur = effectiveDuration(v, efg)
                    if (dur != null) "dur:${(dur / 3.0).toInt()}" else "url:${stripRangeParams(v.url)}"
                }
            }
        }
        if (clustered.size <= 1) return videos + audios

        val bestEntry = clustered.entries.maxWithOrNull(
            compareBy<Map.Entry<String, List<DetectedMedia>>> { entry ->
                if (activeCleanSrcs.isNotEmpty() && entry.value.any { stripRangeParams(it.url) in activeCleanSrcs }) 1 else 0
            }
                .thenBy { entry ->
                    if (!pageVideoId.isNullOrBlank() && entry.value.any {
                            it.sourceVideoId == pageVideoId || efgById[it.id]?.videoId == pageVideoId
                        }
                    ) 1 else 0
                }
                .thenBy { entry -> if (entry.value.any { !it.sourceVideoId.isNullOrBlank() }) 1 else 0 }
                .thenBy { entry -> if (entry.value.any { it.width != null || it.height != null }) 1 else 0 }
                .thenBy { it.value.size }
                .thenBy { entry ->
                    if (preferLatest) entry.value.maxOf { it.detectedAtMillis }
                    else -entry.value.minOf { it.detectedAtMillis }
                }
        ) ?: return videos + audios

        val keptVideos = bestEntry.value
        val keptAssets = collectAssetIds(keptVideos, efgById)
        val keptDurations = keptVideos.filter(::isResolvedVideo).mapNotNull { effectiveDuration(it, efgById[it.id]) }
        val winningVideoId = keptVideos.firstNotNullOfOrNull { it.sourceVideoId ?: efgById[it.id]?.videoId } ?: pageVideoId
        val withCompanions = if (keptDurations.isEmpty()) {
            keptVideos
        } else {
            val companions = videos.filter { v ->
                if (v in keptVideos || !isResolvedVideo(v)) return@filter false
                val efg = efgById[v.id]
                val vVid = v.sourceVideoId ?: efg?.videoId
                if (vVid != null && winningVideoId != null && vVid != winningVideoId) return@filter false
                val d = effectiveDuration(v, efg) ?: return@filter false
                keptDurations.any { kotlin.math.abs(it - d) <= 1.0 }
            }
            (keptVideos + companions).distinctBy { it.id }
        }
        val finalAssets = keptAssets + collectAssetIds(withCompanions, efgById)
        val matchedAudios = audios.filter { a ->
            val efg = efgById[a.id]
            assetMatchesSet(a, efg, finalAssets)
        }.ifEmpty {
            audios.filter { a ->
                withCompanions.any { v -> kotlin.math.abs(a.detectedAtMillis - v.detectedAtMillis) <= 4_000L }
            }
        }
        return withCompanions + matchedAudios
    }

    private fun expandCompanionQualities(
        seedVideos: List<DetectedMedia>,
        allVideos: List<DetectedMedia>,
        allAudios: List<DetectedMedia>,
        efgById: Map<String, EfgInfo>,
        targetVideoId: String?
    ): List<DetectedMedia> {
        val exactGroups = seedVideos.mapNotNull { it.groupUrl?.let(::stripRangeParams) }.toSet()
        val exactAssets = collectAssetIds(seedVideos, efgById) + listOfNotNull(targetVideoId)
        val exactDurations = seedVideos.mapNotNull { effectiveDuration(it, efgById[it.id]) }
        val seedVideoIds = seedVideos.mapNotNull { it.sourceVideoId ?: efgById[it.id]?.videoId }.toSet() +
            listOfNotNull(targetVideoId)
        val matchedVideos = allVideos.filter { v ->
            val efg = efgById[v.id]
            val grp = v.groupUrl?.let(::stripRangeParams)
            val vVid = v.sourceVideoId ?: efg?.videoId
            val hasConflictingVideoId = vVid != null && seedVideoIds.isNotEmpty() && vVid !in seedVideoIds
            val vDur = effectiveDuration(v, efg)
            when {
                v in seedVideos -> true
                grp != null && grp in exactGroups -> true
                assetMatchesSet(v, efg, exactAssets) -> true
                !hasConflictingVideoId && isResolvedVideo(v) && exactDurations.isNotEmpty() && vDur != null ->
                    exactDurations.any { kotlin.math.abs(it - vDur) <= 1.5 }
                !hasConflictingVideoId && v.sourceVideoId == null && efg?.primaryAssetKey == null &&
                    exactDurations.isNotEmpty() && vDur != null ->
                    exactDurations.any { kotlin.math.abs(it - vDur) <= 2.5 }
                else -> false
            }
        }
        val matchedAudios = allAudios.filter { a ->
            val efg = efgById[a.id]
            val grp = a.groupUrl?.let(::stripRangeParams)
            (grp != null && grp in exactGroups) || assetMatchesSet(a, efg, exactAssets)
        }.ifEmpty {
            if (exactGroups.isNotEmpty()) emptyList() else allAudios
        }
        return matchedVideos + matchedAudios
    }

    private fun isolateActiveStreams(
        mediaOnly: List<DetectedMedia>,
        pageVideoId: String?,
        activeContext: ActiveVideoContext?
    ): List<DetectedMedia> {
        if (activeContext == null) {
            return collapseUnrelatedStreams(mediaOnly, pageVideoId, emptySet())
        }

        val efgById = mediaOnly.mapNotNull { item -> parseEfg(item.url)?.let { item.id to it } }.toMap()

        // Priority 1: Direct URL match against the active <video>.currentSrc / <source> URLs.
        val activeCleanSrcs = activeContext.activeSrcs
            .filter { isHttpUrl(it) }
            .map { stripRangeParams(it) }
            .toSet()

        if (activeCleanSrcs.isNotEmpty()) {
            val directMatchedVideos = mediaOnly.filter {
                it.kind == MediaKind.VIDEO && (
                    stripRangeParams(it.url) in activeCleanSrcs ||
                        (it.groupUrl != null && stripRangeParams(it.groupUrl) in activeCleanSrcs)
                    )
            }
            if (directMatchedVideos.isNotEmpty()) {
                val directGroups = directMatchedVideos.mapNotNull { it.groupUrl?.let(::stripRangeParams) }.toSet()
                val directAssets = collectAssetIds(directMatchedVideos, efgById)
                val windowStart = if (activeContext.switchedAtMillis > 0L) activeContext.switchedAtMillis - 1_500L else 0L
                val dashGroups = mediaOnly
                    .asSequence()
                    .filter {
                        it.kind == MediaKind.VIDEO &&
                            it.format.equals("DASH", ignoreCase = true) &&
                            it.groupUrl != null &&
                            (assetMatchesSet(it, efgById[it.id], directAssets) ||
                                (directAssets.isEmpty() && (windowStart <= 0L || it.detectedAtMillis >= windowStart)))
                    }
                    .mapNotNull { it.groupUrl?.let(::stripRangeParams) }
                    .toSet()
                val matchedGroups = directGroups + dashGroups
                val matchedVideos = mediaOnly.filter {
                    it.kind == MediaKind.VIDEO && (
                        it in directMatchedVideos ||
                            (it.groupUrl != null && stripRangeParams(it.groupUrl) in matchedGroups) ||
                            assetMatchesSet(it, efgById[it.id], directAssets)
                        )
                }
                val pairedAudio = mediaOnly.filter { audio ->
                    audio.kind == MediaKind.AUDIO && (
                        (audio.groupUrl != null && stripRangeParams(audio.groupUrl) in matchedGroups) ||
                            assetMatchesSet(audio, efgById[audio.id], directAssets) ||
                            directMatchedVideos.any { v -> kotlin.math.abs(audio.detectedAtMillis - v.detectedAtMillis) <= 4_000L }
                        )
                }
                return matchedVideos + pairedAudio
            }
        }

        // Priority 2: Pure MSE/DASH streams (where <video>.currentSrc is blob:).
        // First try matching activeVideoId / active duration (catches preloaded Reels scrolled into view).
        if (!pageVideoId.isNullOrBlank()) {
            val idMatched = mediaOnly.filter {
                it.kind == MediaKind.VIDEO && (it.sourceVideoId == pageVideoId || efgById[it.id]?.videoId == pageVideoId)
            }
            if (idMatched.isNotEmpty()) {
                return expandCompanionQualities(
                    seedVideos = idMatched,
                    allVideos = mediaOnly.filter { it.kind == MediaKind.VIDEO },
                    allAudios = mediaOnly.filter { it.kind == MediaKind.AUDIO },
                    efgById = efgById,
                    targetVideoId = pageVideoId
                )
            }
        }
        val activeDur = activeContext.durationSeconds
        val windowStart = if (activeContext.switchedAtMillis > 0L) activeContext.switchedAtMillis - 1_500L else 0L
        val windowed = if (windowStart > 0L) {
            mediaOnly.filter { it.detectedAtMillis >= windowStart }
        } else {
            mediaOnly
        }
        if (windowed.isEmpty()) {
            if (activeDur != null && activeDur > 0.0) {
                val durMatched = mediaOnly.filter {
                    it.kind == MediaKind.VIDEO &&
                        effectiveDuration(it, efgById[it.id])?.let { d -> kotlin.math.abs(d - activeDur) <= 2.5 } == true
                }
                if (durMatched.isNotEmpty()) {
                    return expandCompanionQualities(
                        seedVideos = durMatched,
                        allVideos = mediaOnly.filter { it.kind == MediaKind.VIDEO },
                        allAudios = mediaOnly.filter { it.kind == MediaKind.AUDIO },
                        efgById = efgById,
                        targetVideoId = pageVideoId
                    )
                }
            }
            return emptyList()
        }
        return collapseUnrelatedStreams(windowed, pageVideoId, activeCleanSrcs)
    }

    /**
     * When multiple unrelated progressive/DASH videos were preloaded for the Facebook feed,
     * prefer the richest/most recent manifest group (all quality/audio variants). If only
     * progressive videos exist, cluster by `efg` `xpv_asset_id`/`video_id` (or duration)
     * so qualities of the active video stay together without pulling in another Reel.
     */
    private fun collapseUnrelatedStreams(
        mediaOnly: List<DetectedMedia>,
        pageVideoId: String?,
        activeCleanSrcs: Set<String>
    ): List<DetectedMedia> {
        val videos = mediaOnly.filter { it.kind == MediaKind.VIDEO }
        val audios = mediaOnly.filter { it.kind == MediaKind.AUDIO }
        if (videos.isEmpty()) {
            return audios.maxByOrNull { it.detectedAtMillis }?.let(::listOf).orEmpty()
        }

        val manifestVideos = videos.filter { !it.groupUrl.isNullOrBlank() }
        if (manifestVideos.isNotEmpty()) {
            val activeGroup = manifestVideos
                .groupBy { stripRangeParams(it.groupUrl!!) }
                .entries
                .maxWithOrNull(
                    compareBy<Map.Entry<String, List<DetectedMedia>>> { it.value.size }
                        .thenBy { entry -> entry.value.maxOf { it.detectedAtMillis } }
                )?.key
            if (activeGroup != null) {
                val groupVideos = manifestVideos.filter { stripRangeParams(it.groupUrl!!) == activeGroup }
                val groupAudios = audios.filter { it.groupUrl != null && stripRangeParams(it.groupUrl) == activeGroup }
                return groupVideos + groupAudios
            }
        }

        val efgById = mediaOnly.mapNotNull { item -> parseEfg(item.url)?.let { item.id to it } }.toMap()
        return selectBestProgressiveCluster(
            videos = videos,
            audios = audios,
            efgById = efgById,
            pageVideoId = pageVideoId,
            activeCleanSrcs = activeCleanSrcs,
            preferLatest = true
        )
    }

    private fun fallbackLatestMedia(mediaOnly: List<DetectedMedia>): List<DetectedMedia> {
        val latestVideo = mediaOnly.filter { it.kind == MediaKind.VIDEO }.maxByOrNull { it.detectedAtMillis }
        val latestAudio = mediaOnly.filter { it.kind == MediaKind.AUDIO }.maxByOrNull { it.detectedAtMillis }
        return listOfNotNull(latestVideo, latestAudio)
    }

    private fun dedupePreferringBest(items: List<DetectedMedia>): List<DetectedMedia> {
        val map = LinkedHashMap<String, DetectedMedia>()
        for (item in items) {
            val key = facebookDedupeKey(item)
            val existing = map[key]
            if (existing == null) {
                map[key] = item
            } else {
                val winner = if (metadataScore(item) >= metadataScore(existing)) item else existing
                val loser = if (winner === item) existing else item
                map[key] = if (winner.sourceVideoId == null && loser.sourceVideoId != null) {
                    winner.copy(sourceVideoId = loser.sourceVideoId)
                } else {
                    winner
                }
            }
        }
        return map.values.toList()
    }

    private fun metadataScore(media: DetectedMedia): Int {
        var score = 0
        if (media.width != null && media.height != null) score += 4
        if (media.sizeBytes != null && media.sizeBytes > 0L) score += 3
        if (media.durationSeconds != null && media.durationSeconds > 0.0) score += 2
        if (media.bandwidthBitsPerSec != null && media.bandwidthBitsPerSec > 0L) score += 1
        if (media.subtitleVerified || (media.cueCount ?: 0) > 0) score += 4
        if (media.fromTrackTag) score += 2
        return score
    }

    private fun normalizeMime(contentType: String?): String? =
        contentType?.substringBefore(';')?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val key = if (eq >= 0) decode(pair.substring(0, eq)) else decode(pair)
            val value = if (eq >= 0) decode(pair.substring(eq + 1)) else ""
            if (key.isNotEmpty()) result[key] = value
        }
        return result
    }

    private fun decode(s: String): String = try {
        URLDecoder.decode(s, StandardCharsets.UTF_8.name())
    } catch (_: Exception) {
        s
    }

    private fun encode(s: String): String = try {
        URLEncoder.encode(s, StandardCharsets.UTF_8.name())
    } catch (_: Exception) {
        s
    }
}
