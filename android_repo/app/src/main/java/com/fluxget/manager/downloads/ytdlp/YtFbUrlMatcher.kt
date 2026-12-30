package com.fluxget.manager.downloads.ytdlp

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

enum class MediaPlatform {
    YOUTUBE
}

data class MatchedMediaUrl(
    val url: String,
    val platform: MediaPlatform = MediaPlatform.YOUTUBE,
    val videoId: String? = null
)

/**
 * YouTube-only URL matcher and canonicalizer for the `yt-dlp` engine.
 * Strips playlist and tracking parameters so downloads always target the single video.
 * Facebook, TikTok, and all other websites are handled strictly by browser Media Capture.
 */
object YtFbUrlMatcher {

    private val URL_REGEX = Regex(
        "https?://[^\\s<>\"'\\u200E\\u200F\\u061C\\u202A-\\u202E\\u2066-\\u2069]+",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_PUNCTUATION = setOf(
        '.', ',', ';', ':', '!', '?', ')', ']', '}', '،', '؛', '؟', '»', '«', '”', '’', '"', '\''
    )
    private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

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

    fun isSupported(rawText: String?): Boolean = extractYouTube(rawText) != null

    fun extract(rawText: String?): MatchedMediaUrl? = extractYouTube(rawText)

    fun extractYouTube(rawText: String?): MatchedMediaUrl? {
        if (rawText.isNullOrBlank()) return null
        val cleaned = stripBidiControls(rawText)
        for (match in URL_REGEX.findAll(cleaned)) {
            val candidate = trimTrailingPunctuation(match.value)
            parseYouTubeCandidate(candidate)?.let { return it }
        }
        return null
    }

    private fun parseYouTubeCandidate(candidate: String): MatchedMediaUrl? {
        val uri = try {
            URI(candidate)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
        val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        val params = parseQueryParams(uri.rawQuery)

        if (host in YOUTU_BE_HOSTS) {
            val id = segments.firstOrNull()?.takeIf { YOUTUBE_ID_REGEX.matches(it) } ?: return null
            return MatchedMediaUrl(url = "https://www.youtube.com/watch?v=$id", videoId = id)
        }

        if (host !in YOUTUBE_HOSTS && !host.endsWith(".youtube.com")) return null
        if (segments.isEmpty()) return null

        return when (segments[0].lowercase()) {
            "watch" -> {
                val id = params["v"]?.takeIf { YOUTUBE_ID_REGEX.matches(it) } ?: return null
                val baseHost = if (host == "music.youtube.com") "https://music.youtube.com" else "https://www.youtube.com"
                MatchedMediaUrl(url = "$baseHost/watch?v=$id", videoId = id)
            }
            "shorts", "live", "embed", "v" -> {
                val id = segments.getOrNull(1)?.takeIf { YOUTUBE_ID_REGEX.matches(it) } ?: return null
                val canonical = when (segments[0].lowercase()) {
                    "shorts" -> "https://www.youtube.com/shorts/$id"
                    "live" -> "https://www.youtube.com/live/$id"
                    else -> "https://www.youtube.com/watch?v=$id"
                }
                MatchedMediaUrl(url = canonical, videoId = id)
            }
            else -> null
        }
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

    private fun decode(s: String): String = try {
        URLDecoder.decode(s, StandardCharsets.UTF_8.name())
    } catch (_: Exception) {
        s
    }
}
