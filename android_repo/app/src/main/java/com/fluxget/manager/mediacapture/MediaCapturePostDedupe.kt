package com.fluxget.manager.mediacapture

import java.net.URI
import kotlin.math.roundToInt

/**
 * Pure post-capture deduplication filter for detected media items.
 * Runs strictly at display/count time without altering capture logic in
 * [MediaCaptureDetector] or [MediaCaptureStore].
 */
object MediaCapturePostDedupe {

    private const val DURATION_BUCKET_SECONDS = 5.0

    /**
     * Collapses duplicate videos/audio/subtitles captured from redundant requests,
     * mirror CDNs, or slightly rounded DASH/HLS manifests while preserving:
     * - Distinct resolutions (e.g. 1080p vs 720p)
     * - Distinct container/streaming formats (e.g. HLS vs DASH vs MP4)
     * - Distinct audio tracks and subtitle languages
     * - All audio tracks belonging to a surviving video's manifest group so
     *   video+audio pairing in [buildVideoOptions] always succeeds.
     */
    fun dedupe(items: List<DetectedMedia>): List<DetectedMedia> {
        if (items.size < 2) return items

        val audioGroups = items
            .asSequence()
            .filter { it.kind == MediaKind.AUDIO && !it.groupUrl.isNullOrBlank() }
            .mapNotNull { it.groupUrl }
            .toSet()

        val videos = items.filter { it.kind == MediaKind.VIDEO }
        val audios = items.filter { it.kind == MediaKind.AUDIO }
        val subtitles = items.filter { it.kind == MediaKind.SUBTITLE }

        val dedupedVideos = dedupeVideos(videos, audioGroups)
        val survivingVideoGroups = dedupedVideos.mapNotNull { it.groupUrl }.toSet()
        val dedupedAudios = dedupeAudios(audios, survivingVideoGroups)
        val dedupedSubtitles = dedupeSubtitles(subtitles)

        val keptIds = buildSet(dedupedVideos.size + dedupedAudios.size + dedupedSubtitles.size) {
            dedupedVideos.forEach { add(it.id) }
            dedupedAudios.forEach { add(it.id) }
            dedupedSubtitles.forEach { add(it.id) }
        }
        return items.filter { it.id in keptIds }
    }

    private fun dedupeVideos(
        videos: List<DetectedMedia>,
        audioGroups: Set<String>
    ): List<DetectedMedia> {
        if (videos.size < 2) return videos
        val bestByKey = LinkedHashMap<String, DetectedMedia>()
        for (video in videos) {
            val key = videoDedupeKey(video)
            val existing = bestByKey[key]
            if (existing == null || videoScore(video, audioGroups) > videoScore(existing, audioGroups)) {
                bestByKey[key] = video
            }
        }
        return bestByKey.values.toList()
    }

    private fun dedupeAudios(
        audios: List<DetectedMedia>,
        survivingVideoGroups: Set<String>
    ): List<DetectedMedia> {
        if (audios.size < 2) return audios
        val bestByKey = LinkedHashMap<String, DetectedMedia>()
        for (audio in audios) {
            val group = audio.groupUrl
            // Keep audio tracks scoped per surviving video manifest group so pairing never breaks.
            val key = if (group != null && group in survivingVideoGroups) {
                "grp:$group|${audioSignature(audio)}"
            } else {
                "any:${audioSignature(audio)}"
            }
            val existing = bestByKey[key]
            if (existing == null || metadataScore(audio) > metadataScore(existing)) {
                bestByKey[key] = audio
            }
        }
        return bestByKey.values.toList()
    }

    private fun dedupeSubtitles(subtitles: List<DetectedMedia>): List<DetectedMedia> {
        if (subtitles.size < 2) return subtitles
        val bestByKey = LinkedHashMap<String, DetectedMedia>()
        for (sub in subtitles) {
            val key = subtitleDedupeKey(sub)
            val existing = bestByKey[key]
            if (existing == null || metadataScore(sub) > metadataScore(existing)) {
                bestByKey[key] = sub
            }
        }
        return bestByKey.values.toList()
    }

    private fun videoDedupeKey(media: DetectedMedia): String {
        val fmt = media.format.trim().uppercase()
        val res = resolutionKey(media)
        val durBucket = durationBucket(media.durationSeconds)
        val lang = media.language?.trim()?.lowercase().orEmpty()
        val audioFlag = if (media.hasAudio == false) "vonly" else "av"

        // Only merge across different URLs when we have both resolution and duration
        // so genuinely distinct short/unknown-duration clips are never collapsed.
        if (res != null && durBucket != null) {
            return "v|$fmt|$res|$durBucket|$audioFlag|$lang"
        }
        return "vurl|$fmt|${normalizedUrl(media.url)}|${res.orEmpty()}|${media.bandwidthBitsPerSec ?: 0L}|$lang"
    }

    private fun audioSignature(media: DetectedMedia): String {
        val fmt = media.format.trim().uppercase()
        val durBucket = durationBucket(media.durationSeconds)
        val lang = media.language?.trim()?.lowercase().orEmpty()
        val label = media.label?.trim()?.lowercase().orEmpty()
        val groupRef = media.mediaGroupId?.trim().orEmpty()
        val def = if (media.isDefaultTrack) "def" else "alt"
        if (durBucket != null && (lang.isNotEmpty() || label.isNotEmpty() || !media.groupUrl.isNullOrBlank())) {
            return "a|$fmt|$durBucket|$lang|$label|$groupRef|$def"
        }
        return "aurl|$fmt|${normalizedUrl(media.url)}|$lang|$label"
    }

    private fun subtitleDedupeKey(media: DetectedMedia): String {
        val fmt = media.format.trim().uppercase()
        val lang = media.language?.trim()?.lowercase().orEmpty()
        val label = media.label?.trim()?.lowercase().orEmpty()
        if (lang.isNotEmpty() || label.isNotEmpty()) {
            return "s|$fmt|$lang|$label"
        }
        return "surl|$fmt|${normalizedUrl(media.url)}"
    }

    private fun resolutionKey(media: DetectedMedia): String? {
        val w = media.width?.takeIf { it > 0 }
        val h = media.height?.takeIf { it > 0 }
        return when {
            w != null && h != null -> "${w}x${h}"
            h != null -> "${h}p"
            else -> null
        }
    }

    private fun durationBucket(durationSeconds: Double?): Int? {
        if (durationSeconds == null || durationSeconds <= 0.0) return null
        return (durationSeconds / DURATION_BUCKET_SECONDS).roundToInt()
    }

    private fun videoScore(media: DetectedMedia, audioGroups: Set<String>): Int {
        var score = metadataScore(media)
        if (media.groupUrl != null && media.groupUrl in audioGroups) score += 20
        if (media.hasAudio == true) score += 10
        return score
    }

    private fun metadataScore(media: DetectedMedia): Int {
        var score = 0
        if (media.width != null && media.height != null) score += 6
        else if (media.height != null) score += 3
        if (media.sizeBytes != null && media.sizeBytes > 0L) score += 4
        if (media.estimate?.estimatedBytes?.let { it > 0L } == true) score += 3
        if (media.durationSeconds != null && media.durationSeconds > 0.0) score += 2
        if (media.bandwidthBitsPerSec != null && media.bandwidthBitsPerSec > 0L) score += 1
        if (media.subtitleVerified || (media.cueCount ?: 0) > 0) score += 4
        if (media.fromTrackTag) score += 2
        return score
    }

    private fun normalizedUrl(raw: String): String {
        val stripped = FacebookMediaFilter.stripRangeParams(raw)
        val uri = runCatching { URI(stripped) }.getOrNull() ?: return stripped
        val scheme = uri.scheme?.lowercase() ?: return stripped
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return stripped
        val path = uri.rawPath.orEmpty()
        return "$scheme://$host$path"
    }
}
