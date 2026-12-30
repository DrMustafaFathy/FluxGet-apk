package com.fluxget.manager.mediacapture

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin canonical page/video identity helper used across all websites
 * (YouTube, Facebook Reels/videos, TikTok, Instagram, and general sites)
 * to decide when navigation genuinely switched to a different video/page.
 *
 * Self-contained inside `mediacapture` so Facebook, TikTok, and other sites
 * stay completely independent from the YouTube-only `yt-dlp` engine.
 */
object PageMediaIdentity {

    private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val NUMERIC_ID_REGEX = Regex("^\\d{5,}$")
    private val SHARE_TOKEN_REGEX = Regex("^[A-Za-z0-9_-]{4,}$")
    private val URL_REGEX = Regex("https?://[^\\s<>\"'\\u200E\\u200F\\u061C\\u202A-\\u202E\\u2066-\\u2069]+", RegexOption.IGNORE_CASE)
    private val TRAILING_PUNCTUATION = setOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '،', '؛', '؟', '»', '«', '”', '’', '"', '\'')

    private val YOUTUBE_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "gaming.youtube.com",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )
    private val YOUTU_BE_HOSTS = setOf("youtu.be", "www.youtu.be")

    private val FACEBOOK_HOSTS = setOf(
        "facebook.com",
        "www.facebook.com",
        "m.facebook.com",
        "mbasic.facebook.com",
        "web.facebook.com",
        "touch.facebook.com",
        "fb.com",
        "www.fb.com",
        "fb.watch",
        "www.fb.watch"
    )
    private val FB_WATCH_HOSTS = setOf("fb.watch", "www.fb.watch")

    private val TIKTOK_HOSTS = setOf("tiktok.com", "www.tiktok.com", "m.tiktok.com")
    private val TIKTOK_SHORT_HOSTS = setOf("vm.tiktok.com", "vt.tiktok.com")

    private val NOISE_PARAMS = setOf(
        "fbclid",
        "gclid",
        "dclid",
        "msclkid",
        "mc_cid",
        "mc_eid",
        "si",
        "feature",
        "t",
        "start",
        "ref",
        "ref_src",
        "ref_url",
        "refid",
        "mibextid",
        "sfnsn",
        "rdid",
        "share_url",
        "__tn__",
        "notif_id",
        "notif_t",
        "ab_channel",
        "pp",
        "playnext",
        "continue",
        "shuffle",
        "list",
        "index",
        "start_radio",
        "igsh",
        "igshid"
    )

    fun isFacebookHost(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val host = parseUri(url)?.host?.lowercase()?.trimEnd('.') ?: return false
        return host in FACEBOOK_HOSTS || host.endsWith(".facebook.com")
    }

    fun isTikTokHost(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val host = parseUri(url)?.host?.lowercase()?.trimEnd('.') ?: return false
        return host in TIKTOK_HOSTS || host in TIKTOK_SHORT_HOSTS || host.endsWith(".tiktok.com")
    }

    fun isFacebookOrTikTokHost(url: String?): Boolean =
        isFacebookHost(url) || isTikTokHost(url)

    /**
     * Returns the single YouTube video ID if [url] points to an individual video/Short/live page.
     */
    fun youtubeVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val uri = parseUri(url.trim()) ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
        val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        val params = parseQueryParams(uri.rawQuery)
        return when {
            host in YOUTU_BE_HOSTS -> segments.firstOrNull()?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            host in YOUTUBE_HOSTS || host.endsWith(".youtube.com") -> parseYouTubeId(segments, params)
            else -> null
        }
    }

    /**
     * Extracts a canonical Facebook or TikTok video URL from free-form share text so those
     * links open in the Browser for Media Capture instead of `yt-dlp`.
     */
    fun extractFacebookOrTikTokUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val cleaned = stripBidiControls(rawText)
        for (match in URL_REGEX.findAll(cleaned)) {
            val candidate = trimTrailingPunctuation(match.value)
            val uri = parseUri(candidate) ?: continue
            val scheme = uri.scheme?.lowercase() ?: continue
            if (scheme != "http" && scheme != "https") continue
            val host = uri.host?.lowercase()?.trimEnd('.') ?: continue
            val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
            val params = parseQueryParams(uri.rawQuery)
            val fb = when {
                host in FB_WATCH_HOSTS -> parseFbWatch(segments)?.second
                host in FACEBOOK_HOSTS || host.endsWith(".facebook.com") -> parseFacebook(segments, params)?.second
                else -> null
            }
            if (fb != null) return fb
            val tt = when {
                host in TIKTOK_SHORT_HOSTS -> parseTikTokShort(host, segments)?.second
                host in TIKTOK_HOSTS || host.endsWith(".tiktok.com") -> parseTikTok(segments)?.second
                else -> null
            }
            if (tt != null) return tt
        }
        return null
    }

    /**
     * Returns a site-specific video ID for YouTube, Facebook, or TikTok when present.
     */
    fun videoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val uri = parseUri(url.trim()) ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
        val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        val params = parseQueryParams(uri.rawQuery)
        return when {
            host in YOUTU_BE_HOSTS -> segments.firstOrNull()?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            host in YOUTUBE_HOSTS || host.endsWith(".youtube.com") -> parseYouTubeId(segments, params)
            host in FB_WATCH_HOSTS -> parseFbWatch(segments)?.first
            host in FACEBOOK_HOSTS || host.endsWith(".facebook.com") -> parseFacebook(segments, params)?.first
            host in TIKTOK_SHORT_HOSTS -> parseTikTokShort(host, segments)?.first
            host in TIKTOK_HOSTS || host.endsWith(".tiktok.com") -> parseTikTok(segments)?.first
            else -> null
        }
    }

    /**
     * Derives a canonical identity key for [url], ignoring `#fragment` and tracking/playback
     * noise parameters (`utm_*`, `fbclid`, `gclid`, `si`, `feature`, `t`, `start`, `ref`, etc.).
     */
    fun canonicalKey(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()
        val uri = parseUri(trimmed) ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
        val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        val params = parseQueryParams(uri.rawQuery)

        when {
            host in YOUTU_BE_HOSTS -> segments.firstOrNull()?.takeIf { YOUTUBE_ID_REGEX.matches(it) }?.let { return "yt:$it" }
            host in YOUTUBE_HOSTS || host.endsWith(".youtube.com") -> parseYouTubeId(segments, params)?.let { return "yt:$it" }
            host in FB_WATCH_HOSTS -> parseFbWatch(segments)?.first?.let { return "fb:$it" }
            host in FACEBOOK_HOSTS || host.endsWith(".facebook.com") -> parseFacebook(segments, params)?.first?.let { return "fb:$it" }
            host in TIKTOK_SHORT_HOSTS -> parseTikTokShort(host, segments)?.first?.let { return "tt:$it" }
            host in TIKTOK_HOSTS || host.endsWith(".tiktok.com") -> parseTikTok(segments)?.first?.let { return "tt:$it" }
        }

        val rawPath = uri.rawPath.orEmpty().ifEmpty { "/" }
        val normalizedPath = if (rawPath.length > 1) rawPath.trimEnd('/') else rawPath
        val keptParams = params
            .filterKeys { key ->
                val lower = key.lowercase()
                !lower.startsWith("utm_") && lower !in NOISE_PARAMS
            }
            .toSortedMap()
        return if (keptParams.isEmpty()) {
            "$scheme://$host$normalizedPath"
        } else {
            val query = keptParams.entries.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" }
            "$scheme://$host$normalizedPath?$query"
        }
    }

    fun isSameIdentity(previousUrl: String?, nextUrl: String?): Boolean {
        val prev = canonicalKey(previousUrl) ?: return false
        val next = canonicalKey(nextUrl) ?: return false
        return prev == next
    }

    fun shouldReset(previousUrl: String?, nextUrl: String?): Boolean {
        val prev = canonicalKey(previousUrl)
        val next = canonicalKey(nextUrl)
        if (prev == null && next == null) return false
        return prev != next
    }

    private fun parseYouTubeId(segments: List<String>, params: Map<String, String>): String? {
        if (segments.isEmpty()) return null
        return when (segments[0].lowercase()) {
            "watch" -> params["v"]?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            "shorts", "live", "embed", "v" -> segments.getOrNull(1)?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            else -> null
        }
    }

    private fun parseFbWatch(segments: List<String>): Pair<String, String>? {
        val token = segments.firstOrNull()?.takeIf { SHARE_TOKEN_REGEX.matches(it) } ?: return null
        return token to "https://fb.watch/$token/"
    }

    private fun parseFacebook(segments: List<String>, params: Map<String, String>): Pair<String, String>? {
        if (segments.isEmpty()) return null
        val lower = segments.map { it.lowercase() }
        val first = lower[0]
        if (first == "watch" || first == "video.php") {
            val v = params["v"]?.takeIf { NUMERIC_ID_REGEX.matches(it) } ?: return null
            return v to "https://www.facebook.com/watch/?v=$v"
        }
        if ((first == "reel" || first == "reels") && segments.size >= 2) {
            val id = segments[1].takeIf { NUMERIC_ID_REGEX.matches(it) || SHARE_TOKEN_REGEX.matches(it) } ?: return null
            return id to "https://www.facebook.com/reel/$id"
        }
        if (first == "share") {
            if (segments.size >= 3 && (lower[1] == "v" || lower[1] == "r")) {
                val token = segments[2].takeIf { SHARE_TOKEN_REGEX.matches(it) } ?: return null
                return token to "https://www.facebook.com/share/${lower[1]}/$token/"
            }
            if (segments.size == 2) {
                val token = segments[1].takeIf { SHARE_TOKEN_REGEX.matches(it) } ?: return null
                return token to "https://www.facebook.com/share/$token/"
            }
            return null
        }
        val videosIdx = lower.indexOf("videos")
        if (videosIdx >= 0 && videosIdx + 1 < segments.size) {
            val numericId = segments.subList(videosIdx + 1, segments.size)
                .lastOrNull { NUMERIC_ID_REGEX.matches(it) } ?: return null
            return numericId to "https://www.facebook.com/${segments.joinToString("/")}"
        }
        if (first == "story.php" || first == "permalink.php") {
            val storyId = params["story_fbid"]?.takeIf { it.isNotBlank() } ?: return null
            val filtered = params.filterKeys { it.lowercase() !in NOISE_PARAMS }
            val query = filtered.entries.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" }
            return storyId to "https://www.facebook.com/$first?$query"
        }
        return null
    }

    private fun parseTikTokShort(host: String, segments: List<String>): Pair<String, String>? {
        val code = segments.firstOrNull()?.takeIf { SHARE_TOKEN_REGEX.matches(it) } ?: return null
        return code to "https://$host/$code/"
    }

    private fun parseTikTok(segments: List<String>): Pair<String, String>? {
        if (segments.isEmpty()) return null
        val lower = segments.map { it.lowercase() }
        if (lower[0] == "t" && segments.size >= 2) {
            val code = segments[1].takeIf { SHARE_TOKEN_REGEX.matches(it) } ?: return null
            return code to "https://www.tiktok.com/t/$code/"
        }
        val videoIdx = lower.indexOf("video")
        if (videoIdx >= 0 && videoIdx + 1 < segments.size) {
            val id = segments[videoIdx + 1].takeIf { NUMERIC_ID_REGEX.matches(it) } ?: return null
            val handle = if (videoIdx >= 1 && segments[videoIdx - 1].startsWith("@")) segments[videoIdx - 1] else "@_"
            return id to "https://www.tiktok.com/$handle/video/$id"
        }
        if (lower[0] == "v" && segments.size >= 2) {
            val id = segments[1].removeSuffix(".html").takeIf { NUMERIC_ID_REGEX.matches(it) } ?: return null
            return id to "https://www.tiktok.com/@_/video/$id"
        }
        return null
    }

    private fun trimTrailingPunctuation(raw: String): String {
        var end = raw.length
        while (end > 0 && raw[end - 1] in TRAILING_PUNCTUATION) end--
        return raw.substring(0, end)
    }

    private fun stripBidiControls(text: String): String = buildString(text.length) {
        for (ch in text) {
            val code = ch.code
            val isBidi = code == 0x200E || code == 0x200F || code == 0x061C ||
                code in 0x202A..0x202E || code in 0x2066..0x2069
            if (!isBidi) append(ch)
        }
    }

    private fun parseUri(raw: String): URI? = try {
        URI(raw)
    } catch (_: Exception) {
        null
    }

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
