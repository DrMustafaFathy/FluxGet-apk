package com.fluxget.manager.downloads.ytdlp

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToLong

sealed class YtDlpParseResult {
    data class Success(val info: YtDlpMediaInfo) : YtDlpParseResult()
    data class Failure(val error: YtDlpError) : YtDlpParseResult()
}

/**
 * Clean YouTube-only format builder.
 * Prefers reliable MP4 (H.264/AVC) + M4A (AAC) pairs for fast Android playback/merging
 * and computes accurate combined sizes (`filesize` > `filesize_approx` > bitrate × duration).
 */
object FormatBuilder {

    private val STANDARD_HEIGHTS = listOf(2160, 1440, 1080, 720, 480, 360)

    private data class RawFormat(
        val formatId: String,
        val ext: String,
        val vcodec: String,
        val acodec: String,
        val protocol: String,
        val height: Int?,
        val tbr: Double?,
        val abr: Double?,
        val vbr: Double?,
        val filesize: Long?,
        val filesizeApprox: Long?,
        val hasDrm: Boolean
    ) {
        val hasVideo: Boolean get() = vcodec.isNotBlank() && vcodec != "none"
        val hasAudio: Boolean get() = acodec.isNotBlank() && acodec != "none"
        val isVideoOnly: Boolean get() = hasVideo && !hasAudio
        val isAudioOnly: Boolean get() = hasAudio && !hasVideo
        val isMuxed: Boolean get() = hasVideo && hasAudio
        val isAvc: Boolean get() = vcodec.startsWith("avc")
        val isM4a: Boolean get() = ext == "m4a" || acodec.startsWith("mp4a")
        val isStoryboard: Boolean get() = ext == "mhtml" || formatId.startsWith("sb", true)
    }

    fun parse(
        jsonString: String,
        sourceUrl: String,
        matched: MatchedMediaUrl
    ): YtDlpParseResult {
        val root = try {
            JSONObject(jsonString.trim())
        } catch (e: Exception) {
            return YtDlpParseResult.Failure(
                YtDlpError(YtDlpErrorKind.UNKNOWN, e.message ?: "Invalid metadata response")
            )
        }

        val isLive = root.optBoolean("is_live", false)
        val liveStatus = root.optString("live_status", "")
        if (isLive || liveStatus.equals("is_live", true)) {
            return YtDlpParseResult.Failure(
                YtDlpError(YtDlpErrorKind.LIVE_UNSUPPORTED, "Active live streams are not supported yet")
            )
        }

        val durationSeconds = root.optDouble("duration", Double.NaN)
            .takeIf { !it.isNaN() && it > 0.0 }
            ?.roundToLong()

        val videoId = root.optString("id").trim().ifBlank { matched.videoId }
        val title = pickBestTitle(root, videoId)
        val uploader = root.optString("uploader").trim()
            .ifBlank { root.optString("channel").trim() }
            .takeIf { it.isNotBlank() }
        val thumbnailUrl = pickThumbnail(root)

        val formatsJson = root.optJSONArray("formats") ?: JSONArray()
        val usableFormats = ArrayList<RawFormat>(formatsJson.length())
        var sawDrm = false

        for (i in 0 until formatsJson.length()) {
            val f = formatsJson.optJSONObject(i) ?: continue
            val hasDrm = parseHasDrm(f)
            if (hasDrm) {
                sawDrm = true
                continue
            }
            val raw = RawFormat(
                formatId = f.optString("format_id", ""),
                ext = f.optString("ext", "").lowercase(),
                vcodec = f.optString("vcodec", "none").lowercase(),
                acodec = f.optString("acodec", "none").lowercase(),
                protocol = f.optString("protocol", "").lowercase(),
                height = f.optIntOrNull("height"),
                tbr = f.optDoubleOrNull("tbr"),
                abr = f.optDoubleOrNull("abr"),
                vbr = f.optDoubleOrNull("vbr"),
                filesize = f.optLongOrNull("filesize"),
                filesizeApprox = f.optLongOrNull("filesize_approx"),
                hasDrm = false
            )
            if (!raw.isStoryboard && (raw.hasVideo || raw.hasAudio)) {
                usableFormats.add(raw)
            }
        }

        if (usableFormats.isEmpty()) {
            return if (sawDrm) {
                YtDlpParseResult.Failure(YtDlpError(YtDlpErrorKind.DRM_PROTECTED, "DRM-protected media"))
            } else {
                YtDlpParseResult.Failure(YtDlpError(YtDlpErrorKind.UNAVAILABLE, "No downloadable formats found"))
            }
        }

        val bestAudio = pickBestAudio(usableFormats, durationSeconds)
        val bestAudioBytes = bestAudio?.let { estimateBytes(it, durationSeconds) }

        val videoFormats = usableFormats.filter { it.hasVideo && (it.height ?: 0) > 0 }
        val options = mutableListOf<YtDlpFormatOption>()

        if (videoFormats.isNotEmpty() || usableFormats.any { it.hasVideo }) {
            val pool = videoFormats.ifEmpty { usableFormats.filter { it.hasVideo } }
            val bestHeight = pool.mapNotNull { it.height }.maxOrNull()
            val bestPool = if (bestHeight != null) pool.filter { it.height == bestHeight } else pool
            val bestVideo = pickBestVideo(bestPool, durationSeconds)
            val bestEstBytes = bestVideo?.let { v ->
                val vBytes = estimateBytes(v, durationSeconds)
                if (v.isMuxed) vBytes else combineBytes(vBytes, bestAudioBytes)
            }

            options.add(
                YtDlpFormatOption(
                    id = "best",
                    label = if (bestHeight != null) "Best (${bestHeight}p)" else "Best",
                    height = bestHeight,
                    extension = "mp4",
                    formatSelector = buildVideoSelector(height = null),
                    isAudioOnly = false,
                    estimatedBytes = bestEstBytes
                )
            )

            for (target in STANDARD_HEIGHTS) {
                if (target == bestHeight) continue
                val matching = videoFormats.filter { it.height == target }
                if (matching.isEmpty()) continue
                val chosen = pickBestVideo(matching, durationSeconds) ?: continue
                val vBytes = estimateBytes(chosen, durationSeconds)
                val combined = if (chosen.isMuxed) vBytes else combineBytes(vBytes, bestAudioBytes)
                options.add(
                    YtDlpFormatOption(
                        id = "${target}p",
                        label = "${target}p",
                        height = target,
                        extension = "mp4",
                        formatSelector = buildVideoSelector(height = target),
                        isAudioOnly = false,
                        estimatedBytes = combined
                    )
                )
            }
        }

        if (bestAudio != null || usableFormats.any { it.hasAudio }) {
            val m4aAudio = usableFormats.filter { it.isAudioOnly && it.isM4a }
                .maxWithOrNull(compareBy<RawFormat> { it.abr ?: it.tbr ?: 0.0 }.thenBy { estimateBytes(it, durationSeconds) ?: 0L })
                ?: bestAudio
            options.add(
                YtDlpFormatOption(
                    id = "audio_m4a",
                    label = "Audio (M4A)",
                    height = null,
                    extension = "m4a",
                    formatSelector = "bestaudio[ext=m4a]/bestaudio[acodec^=mp4a]/bestaudio/best",
                    isAudioOnly = true,
                    estimatedBytes = m4aAudio?.let { estimateBytes(it, durationSeconds) },
                    extractAudioFormat = null
                )
            )
            options.add(
                YtDlpFormatOption(
                    id = "audio_mp3",
                    label = "Audio (MP3)",
                    height = null,
                    extension = "mp3",
                    formatSelector = "bestaudio/best",
                    isAudioOnly = true,
                    estimatedBytes = bestAudioBytes,
                    extractAudioFormat = "mp3"
                )
            )
        }

        if (options.isEmpty()) {
            return YtDlpParseResult.Failure(
                YtDlpError(YtDlpErrorKind.UNAVAILABLE, "No playable video or audio streams available")
            )
        }

        return YtDlpParseResult.Success(
            YtDlpMediaInfo(
                sourceUrl = sourceUrl,
                canonicalUrl = matched.url,
                platform = MediaPlatform.YOUTUBE,
                videoId = videoId,
                title = title,
                uploader = uploader,
                durationSeconds = durationSeconds,
                thumbnailUrl = thumbnailUrl,
                options = options,
                isLive = false
            )
        )
    }

    private fun buildVideoSelector(height: Int?): String = if (height == null) {
        "bestvideo[ext=mp4][vcodec^=avc]+bestaudio[ext=m4a]/" +
            "bestvideo[ext=mp4]+bestaudio[ext=m4a]/" +
            "bestvideo+bestaudio/" +
            "best[ext=mp4]/best"
    } else {
        "bestvideo[height=$height][ext=mp4][vcodec^=avc]+bestaudio[ext=m4a]/" +
            "bestvideo[height=$height][ext=mp4]+bestaudio[ext=m4a]/" +
            "bestvideo[height<=$height][ext=mp4]+bestaudio[ext=m4a]/" +
            "bestvideo[height<=$height]+bestaudio/" +
            "best[height<=$height][ext=mp4]/best[height<=$height]/best"
    }

    private fun pickBestAudio(formats: List<RawFormat>, durationSeconds: Long?): RawFormat? {
        val pool = formats.filter { it.isAudioOnly }.ifEmpty { formats.filter { it.hasAudio } }
        return pool.maxWithOrNull(
            compareBy<RawFormat> { if (it.isM4a) 1 else 0 }
                .thenBy { if (it.filesize != null) 1 else 0 }
                .thenBy { it.abr ?: it.tbr ?: 0.0 }
                .thenBy { estimateBytes(it, durationSeconds) ?: 0L }
        )
    }

    private fun pickBestVideo(formats: List<RawFormat>, durationSeconds: Long?): RawFormat? =
        formats.maxWithOrNull(
            compareBy<RawFormat> { if (it.ext == "mp4" && it.isAvc) 2 else if (it.ext == "mp4") 1 else 0 }
                .thenBy { if (it.filesize != null) 1 else 0 }
                .thenBy { if (it.isVideoOnly) 1 else 0 }
                .thenBy { it.vbr ?: it.tbr ?: 0.0 }
                .thenBy { estimateBytes(it, durationSeconds) ?: 0L }
        )

    private fun estimateBytes(format: RawFormat, durationSeconds: Long?): Long? {
        format.filesize?.takeIf { it > 0L }?.let { return it }
        format.filesizeApprox?.takeIf { it > 0L }?.let { return it }
        if (durationSeconds != null && durationSeconds > 0L) {
            val kbps = when {
                format.isVideoOnly -> format.vbr ?: format.tbr
                format.isAudioOnly -> format.abr ?: format.tbr
                else -> format.tbr ?: ((format.vbr ?: 0.0) + (format.abr ?: 0.0)).takeIf { it > 0.0 }
            }
            if (kbps != null && kbps > 0.0) {
                return ((kbps * 1000.0 / 8.0) * durationSeconds).roundToLong().takeIf { it > 0L }
            }
        }
        return null
    }

    private fun combineBytes(videoBytes: Long?, audioBytes: Long?): Long? = when {
        videoBytes != null && audioBytes != null -> videoBytes + audioBytes
        videoBytes != null -> videoBytes
        else -> null
    }

    private fun pickThumbnail(root: JSONObject): String? {
        val direct = root.optString("thumbnail").trim()
        if (direct.startsWith("http://") || direct.startsWith("https://")) return direct
        val thumbs = root.optJSONArray("thumbnails") ?: return null
        var bestUrl: String? = null
        var bestScore = -1
        for (i in 0 until thumbs.length()) {
            val t = thumbs.optJSONObject(i) ?: continue
            val url = t.optString("url").trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) continue
            val score = t.optInt("width", 0) * t.optInt("height", 0) + t.optInt("preference", 0)
            if (score >= bestScore) {
                bestScore = score
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun pickBestTitle(root: JSONObject, videoId: String?): String {
        val candidates = listOf(root.optString("title"), root.optString("fulltitle"), root.optString("alt_title"))
        for (raw in candidates) {
            cleanCandidateTitle(raw, videoId)?.let { return it }
        }
        return videoId?.takeIf { it.isNotBlank() } ?: "YouTube Video"
    }

    private fun cleanCandidateTitle(raw: String?, videoId: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.replace(Regex("\\s+"), " ").trim()
        if (cleaned.length < 2) return null
        if (videoId != null && cleaned.equals(videoId, ignoreCase = true)) return null
        if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) return null
        val lower = cleaned.lowercase()
        if (lower in setOf("youtube", "shorts", "video", "untitled")) return null
        return if (cleaned.length > 120) cleaned.take(120).trim() else cleaned
    }

    private fun parseHasDrm(obj: JSONObject): Boolean {
        if (!obj.has("has_drm") || obj.isNull("has_drm")) return false
        return when (val v = obj.opt("has_drm")) {
            is Boolean -> v
            is String -> v.equals("true", true) || v.equals("maybe", true)
            else -> false
        }
    }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key).takeIf { it > 0 } else null

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key).takeIf { it > 0L } else null

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeIf { !it.isNaN() && it > 0.0 } else null
}
