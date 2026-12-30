package com.fluxget.manager.mediacapture

import android.content.SharedPreferences
import android.webkit.JavascriptInterface
import org.json.JSONObject
import com.fluxget.manager.util.get

class MediaScanBridge(
    private val prefs: SharedPreferences,
    private val tabIdProvider: () -> String?,
    private val onNavigationChanged: ((String, String) -> Unit)? = null
) {

    @JavascriptInterface
    fun isEnabled(): Boolean = prefs[MediaCapturePrefs.ENABLED]

    @JavascriptInterface
    fun report(payload: String?) {
        if (payload.isNullOrEmpty() || payload.length > MAX_PAYLOAD_CHARS || !isEnabled()) return
        val tabId = tabIdProvider() ?: return
        val message = runCatching { JSONObject(payload) }.getOrNull() ?: return
        val items = message.optJSONArray("items") ?: return
        val candidates = (0 until minOf(items.length(), MAX_CANDIDATES)).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val url = item.optString("u").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val kind = when (item.optString("t")) {
                "a" -> MediaKind.AUDIO
                "v" -> MediaKind.VIDEO
                "s" -> MediaKind.SUBTITLE
                else -> null
            }
            PageMediaCandidate(
                url = url,
                label = item.optString("l").takeIf { it.isNotBlank() },
                language = item.optString("g").takeIf { it.isNotBlank() },
                isTrack = item.optBoolean("tr", false),
                kind = kind,
                width = item.optInt("w", 0).takeIf { it in 1..16384 },
                height = item.optInt("h", 0).takeIf { it in 1..16384 },
                bandwidthBitsPerSec = item.optLong("bw", 0L).takeIf { it > 0L },
                sizeBytes = item.optLong("sz", 0L).takeIf { it > 0L },
                codecs = item.optString("c").takeIf { it.isNotBlank() }?.take(64),
                mimeType = item.optString("m").takeIf { it.isNotBlank() }?.take(64),
                groupUrl = item.optString("grp").takeIf { it.isNotBlank() }?.take(2048),
                hasAudio = if (item.has("ha")) item.optBoolean("ha") else null,
                format = item.optString("fmt").takeIf { it.isNotBlank() }?.take(16),
                sourceVideoId = item.optString("vid").takeIf { it.isNotBlank() }?.take(64)
            )
        }
        if (candidates.isEmpty()) return
        MediaCaptureDetector.onPageMediaFound(
            tabId,
            MediaCaptureStore.pageUrlFor(tabId),
            message.optString("f").takeIf { it.isNotBlank() },
            message.optString("ua").takeIf { it.isNotBlank() },
            candidates
        )
    }

    @JavascriptInterface
    fun reportInlineDash(payload: String?) {
        if (payload.isNullOrEmpty() || payload.length > MAX_INLINE_DASH_CHARS || !isEnabled()) return
        val tabId = tabIdProvider() ?: return
        val message = runCatching { JSONObject(payload) }.getOrNull() ?: return
        val xml = message.optString("xml").takeIf { it.isNotBlank() && it.contains("<MPD") && it.contains("<Representation") }
            ?: return
        val frameUrl = message.optString("f").takeIf { it.isNotBlank() }
        val userAgent = message.optString("ua").takeIf { it.isNotBlank() }
        val pageUrl = MediaCaptureStore.pageUrlFor(tabId) ?: frameUrl ?: return
        if (!PageMediaIdentity.isFacebookHost(pageUrl) && !PageMediaIdentity.isFacebookHost(frameUrl)) return
        MediaCaptureDetector.onInlineDashManifestFound(
            tabId = tabId,
            pageUrl = pageUrl,
            frameUrl = frameUrl,
            userAgent = userAgent,
            xml = xml,
            sourceVideoId = message.optString("vid").takeIf { it.isNotBlank() }?.take(64)
        )
    }

    @JavascriptInterface
    fun reportActiveVideo(payload: String?) {
        if (payload.isNullOrEmpty() || payload.length > 32_768 || !isEnabled()) return
        val tabId = tabIdProvider() ?: return
        val json = runCatching { JSONObject(payload) }.getOrNull() ?: return
        val storePageUrl = MediaCaptureStore.pageUrlFor(tabId).orEmpty()
        val pageUrl = json.optString("f").takeIf { it.isNotBlank() } ?: storePageUrl
        if (storePageUrl.isNotBlank() && pageUrl.isNotBlank() &&
            PageMediaIdentity.isFacebookHost(storePageUrl) != PageMediaIdentity.isFacebookHost(pageUrl)
        ) {
            return
        }
        val srcsArray = json.optJSONArray("srcs")
        val srcs = buildSet {
            if (srcsArray != null) {
                for (i in 0 until minOf(srcsArray.length(), 16)) {
                    srcsArray.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }
        val poster = json.optString("poster").takeIf { it.isNotBlank() }.orEmpty()
        val rawTitle = json.optString("title").trim().take(240)
        val width = json.optInt("w", 0).takeIf { it > 0 }
        val height = json.optInt("h", 0).takeIf { it > 0 }
        val activeVideoId = json.optString("vid").takeIf { it.isNotBlank() }?.take(64)
            ?: PageMediaIdentity.videoId(pageUrl)
        val durationSeconds = json.optDouble("dur", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
        val sourceKey = activeVideoId?.let { "vid:$it" }
            ?: PageMediaIdentity.canonicalKey(pageUrl)
            ?: srcs.firstOrNull { FacebookMediaFilter.isHttpUrl(it) }?.let { FacebookMediaFilter.stripRangeParams(it) }
            ?: poster.takeIf { it.isNotBlank() }
            ?: "${width ?: 0}x${height ?: 0}:${durationSeconds?.toInt() ?: 0}:$rawTitle"
        val now = System.currentTimeMillis()
        val previous = MediaCaptureStore.activeContextFor(tabId)
        val title = if (rawTitle.isNotBlank()) {
            rawTitle
        } else if (previous != null && previous.sourceKey == sourceKey) {
            previous.title
        } else {
            ""
        }
        val switchedAt = if (previous == null || previous.sourceKey != sourceKey) now else previous.switchedAtMillis
        MediaCaptureStore.updateActiveContext(
            tabId,
            ActiveVideoContext(
                pageUrl = pageUrl,
                sourceKey = sourceKey,
                activeSrcs = srcs,
                poster = poster,
                title = title,
                width = width,
                height = height,
                switchedAtMillis = switchedAt,
                updatedAtMillis = now,
                activeVideoId = activeVideoId,
                durationSeconds = durationSeconds
            )
        )
    }

    @JavascriptInterface
    fun onSpaNavigation(url: String?) {
        if (url.isNullOrBlank()) return
        val tabId = tabIdProvider() ?: return
        onNavigationChanged?.invoke(tabId, url)
    }

    companion object {
        const val NAME = "FluxGetMediaBridge"
        const val ASSET = "media_scanner.js"
        const val RESCAN_SCRIPT = "window.__fluxgetMediaScan&&window.__fluxgetMediaScan({full:true});"
        private const val MAX_PAYLOAD_CHARS = 1_000_000
        private const val MAX_INLINE_DASH_CHARS = 3 * 1024 * 1024
        private const val MAX_CANDIDATES = 200
    }
}
