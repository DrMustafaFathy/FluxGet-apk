package com.fluxget.manager.mediacapture

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.preference.PreferenceManager
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.fluxget.manager.R
import com.fluxget.manager.browser.adblock.AdBlockManager
import com.fluxget.manager.browser.webview.PageScriptGuard
import com.fluxget.manager.browser.webview.loadJsAsset
import com.fluxget.manager.downloads.DownloadDestinationGate
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.settings.downloads.DownloadSettingsKeys
import com.fluxget.manager.mediacapture.download.StreamContainerFormat
import com.fluxget.manager.mediacapture.download.StreamDownloadRequest
import com.fluxget.manager.mediacapture.download.StreamOutputNaming
import com.fluxget.manager.profiles.ActiveProfile
import com.fluxget.manager.profiles.WebProfiles
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.util.get
import com.fluxget.manager.util.ignoreErrors
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.fluxget.manager.ui.theme.FluxGetRadius

/**
 * Runs a strictly sandboxed, muted, 1x1 hidden WebView capture session for Facebook and TikTok
 * links so Media Capture can collect all available qualities without opening a visible browser tab.
 *
 * Security & reliability guardrails:
 * - Strict host allowlist: only Facebook / TikTok hosts may load in the main frame.
 * - No popups, no downloads, no file/content access, no permissions, no JS dialogs, no extra JS bridges.
 * - Audio muted and AdBlock request filtering enabled.
 * - Hard timeout + immediate cleanup/destroy on completion, cancel, failure, or Activity destroy.
 * - Automatic fallback to opening the visible browser tab on login/CAPTCHA walls or timeout.
 */
class BackgroundSocialCaptureSession(
    private val activity: Activity,
    val url: String,
    private val onReady: (tabId: String, pageUrl: String, pageTitle: String) -> Unit,
    private val onFallbackToBrowser: (url: String, reason: FallbackReason) -> Unit,
    private val onCancelled: () -> Unit
) {
    enum class FallbackReason { LOGIN_OR_CAPTCHA, TIMEOUT, DISALLOWED_NAVIGATION, ERROR }

    val tabId: String = "bg_capture_${UUID.randomUUID()}"

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var webView: WebView? = null
    private var hostContainer: ViewGroup? = null
    private var observeJob: Job? = null
    private var finished = false
    private var readyDelivered = false
    private var captureGraceScheduled = false
    private var graceTargetMs = CAPTURE_GRACE_MS
    @Volatile private var pageFinished = false
    private var pageTitle: String = ""
    @Volatile private var currentUrl: String = url

    private val timeoutRunnable = Runnable {
        if (finished) return@Runnable
        val items = MediaCaptureStore.observe(tabId).value
        if (items.isNotEmpty()) {
            deliverReady()
        } else {
            finishWithFallback(FallbackReason.TIMEOUT)
        }
    }

    private val graceRunnable = Runnable {
        if (!finished && MediaCaptureStore.observe(tabId).value.isNotEmpty()) {
            deliverReady()
        }
    }

    private val loginCheckRunnable = Runnable {
        if (finished) return@Runnable
        val wv = webView ?: return@Runnable
        wv.evaluateJavascript(LOGIN_OR_CAPTCHA_CHECK_JS) { raw ->
            if (finished) return@evaluateJavascript
            if (raw != null && raw.contains("blocked")) {
                finishWithFallback(FallbackReason.LOGIN_OR_CAPTCHA)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun start() {
        if (!PageMediaIdentity.isFacebookOrTikTokHost(url)) {
            finishWithFallback(FallbackReason.DISALLOWED_NAVIGATION)
            return
        }
        val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
        val profileId = ActiveProfile.id(activity)
        WebProfiles.registerTab(tabId, profileId)
        MediaCaptureStore.clearForTab(tabId)
        MediaCaptureStore.updatePageUrl(tabId, url)

        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val wv = try {
            WebView(activity)
        } catch (_: Exception) {
            finishWithFallback(FallbackReason.ERROR)
            return
        }
        webView = wv
        hostContainer = root

        WebProfiles.bind(wv, profileId)
        val cookieManager = WebProfiles.cookieManagerFor(wv)
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(wv, !prefs.getBoolean("block_third_party_cookies", false))

        if (WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)) {
            ignoreErrors { WebViewCompat.setAudioMuted(wv, true) }
        }

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = WebSettings.getDefaultUserAgent(activity)
        }

        wv.setDownloadListener { _, _, _, _, _ -> /* Block automatic downloads in hidden capture */ }

        wv.addJavascriptInterface(
            MediaScanBridge(
                prefs = prefs,
                tabIdProvider = { if (finished) null else tabId },
                onNavigationChanged = { _, navUrl ->
                    handler.post {
                        if (!finished && PageMediaIdentity.isFacebookOrTikTokHost(navUrl)) {
                            currentUrl = navUrl
                            MediaCaptureStore.updatePageUrl(tabId, navUrl)
                        }
                    }
                }
            ),
            MediaScanBridge.NAME
        )

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            ignoreErrors { PageScriptGuard.add(wv, activity.loadJsAsset(MediaScanBridge.ASSET), setOf("*")) }
            ignoreErrors { PageScriptGuard.add(wv, MUTE_MEDIA_JS, setOf("*")) }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) pageTitle = title
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }

            override fun onJsAlert(view: WebView?, url: String?, message: String?, result: android.webkit.JsResult?): Boolean {
                result?.cancel()
                return true
            }

            override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: android.webkit.JsResult?): Boolean {
                result?.cancel()
                return true
            }

            override fun onJsPrompt(
                view: WebView?, url: String?, message: String?, defaultValue: String?,
                result: android.webkit.JsPromptResult?
            ): Boolean {
                result?.cancel()
                return true
            }

            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean =
                false
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val target = request?.url?.toString() ?: return true
                val scheme = request.url?.scheme?.lowercase() ?: return true
                if (scheme != "http" && scheme != "https") return true
                if (!PageMediaIdentity.isFacebookOrTikTokHost(target)) {
                    if (request.isForMainFrame) {
                        handler.post { finishWithFallback(FallbackReason.DISALLOWED_NAVIGATION) }
                    }
                    return true
                }
                if (request.isForMainFrame && looksLikeLoginOrCaptchaUrl(target)) {
                    handler.post { finishWithFallback(FallbackReason.LOGIN_OR_CAPTCHA) }
                    return true
                }
                return false
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                if (finished || request == null) return null
                val blocked = AdBlockManager.interceptRequest(activity.applicationContext, request, currentUrl)
                if (blocked != null) return blocked
                MediaCaptureDetector.onRequestObserved(tabId, currentUrl, request)
                return null
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (finished || url.isNullOrBlank()) return
                if (!PageMediaIdentity.isFacebookOrTikTokHost(url)) {
                    finishWithFallback(FallbackReason.DISALLOWED_NAVIGATION)
                    return
                }
                if (looksLikeLoginOrCaptchaUrl(url)) {
                    finishWithFallback(FallbackReason.LOGIN_OR_CAPTCHA)
                    return
                }
                currentUrl = url
                MediaCaptureStore.updatePageUrl(tabId, url)
                view?.evaluateJavascript(MUTE_MEDIA_JS, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (finished || view == null) return
                if (!url.isNullOrBlank()) {
                    currentUrl = url
                    MediaCaptureStore.updatePageUrl(tabId, url)
                }
                view.evaluateJavascript(MUTE_MEDIA_JS, null)
                val scanScript = runCatching {
                    "if(!window.__fluxgetMediaScan){${activity.loadJsAsset(MediaScanBridge.ASSET)}}${MediaScanBridge.RESCAN_SCRIPT}"
                }.getOrNull()
                if (scanScript != null) view.evaluateJavascript(scanScript, null)
                pageFinished = true
                evaluateReadiness(MediaCaptureStore.observe(tabId).value)
                handler.postDelayed(loginCheckRunnable, 1_500L)
                handler.postDelayed({
                    if (!finished) webView?.evaluateJavascript(MediaScanBridge.RESCAN_SCRIPT, null)
                }, 1_500L)
                handler.postDelayed({
                    if (!finished) webView?.evaluateJavascript(MediaScanBridge.RESCAN_SCRIPT, null)
                }, 3_000L)
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                if (request?.isForMainFrame == true && !finished) {
                    if (MediaCaptureStore.observe(tabId).value.isEmpty()) {
                        finishWithFallback(FallbackReason.ERROR)
                    }
                }
            }
        }

        // Attach as 1x1 invisible, non-interactive view so Chromium runs JS & media without throttling.
        wv.alpha = 0f
        wv.isClickable = false
        wv.isFocusable = false
        wv.isFocusableInTouchMode = false
        wv.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        root.addView(wv, FrameLayout.LayoutParams(1, 1))

        observeJob = scope.launch {
            MediaCaptureStore.observe(tabId).collectLatest { items ->
                if (!finished && items.any { it.kind == MediaKind.VIDEO }) {
                    evaluateReadiness(items)
                }
            }
        }

        handler.postDelayed(timeoutRunnable, CAPTURE_TIMEOUT_MS)
        wv.loadUrl(url)
    }

    private fun evaluateReadiness(rawItems: List<DetectedMedia>) {
        if (finished || !pageFinished) return
        val activeCtx = MediaCaptureStore.activeContextFor(tabId)
        val filtered = FacebookMediaFilter.filter(rawItems, currentUrl, activeCtx)
        val videos = filtered.filter { it.kind == MediaKind.VIDEO }
        if (videos.isEmpty()) return

        val pageVideoId = PageMediaIdentity.videoId(currentUrl)
        val hasTargetDash = if (pageVideoId != null) {
            videos.any { it.format.equals("DASH", ignoreCase = true) && it.sourceVideoId == pageVideoId }
        } else {
            videos.any { it.format.equals("DASH", ignoreCase = true) }
        }
        val resolvedCount = videos.count {
            !it.groupUrl.isNullOrBlank() ||
                it.width != null ||
                it.height != null ||
                it.durationSeconds != null ||
                it.label.equals("HD", ignoreCase = true) ||
                it.label.equals("SD", ignoreCase = true)
        }
        if (resolvedCount == 0) return

        val desiredGrace = if (hasTargetDash || resolvedCount >= 2) CAPTURE_GRACE_DASH_MS else CAPTURE_GRACE_MS
        if (!captureGraceScheduled || desiredGrace < graceTargetMs) {
            handler.removeCallbacks(graceRunnable)
            captureGraceScheduled = true
            graceTargetMs = desiredGrace
            handler.postDelayed(graceRunnable, desiredGrace)
        }
    }

    fun cancel() {
        if (finished) return
        finished = true
        destroyWebViewAndCallbacks()
        releaseTabData(tabId)
        onCancelled()
    }

    fun openInBrowserNow() {
        if (finished) return
        finishWithFallback(FallbackReason.TIMEOUT)
    }

    private fun deliverReady() {
        if (finished || readyDelivered) return
        readyDelivered = true
        finished = true
        val finalUrl = currentUrl
        val finalTitle = pageTitle.ifBlank { finalUrl }
        destroyWebViewAndCallbacks()
        onReady(tabId, finalUrl, finalTitle)
    }

    private fun finishWithFallback(reason: FallbackReason) {
        if (finished) return
        finished = true
        val target = currentUrl.takeIf { PageMediaIdentity.isFacebookOrTikTokHost(it) } ?: url
        destroyWebViewAndCallbacks()
        releaseTabData(tabId)
        onFallbackToBrowser(target, reason)
    }

    private fun destroyWebViewAndCallbacks() {
        handler.removeCallbacksAndMessages(null)
        observeJob?.cancel()
        observeJob = null
        scope.cancel()
        val wv = webView ?: return
        webView = null
        ignoreErrors { wv.stopLoading() }
        ignoreErrors { wv.removeJavascriptInterface(MediaScanBridge.NAME) }
        ignoreErrors { hostContainer?.removeView(wv) }
        hostContainer = null
        ignoreErrors { wv.destroy() }
    }

    companion object {
        private const val CAPTURE_TIMEOUT_MS = 15_000L
        private const val CAPTURE_GRACE_MS = 4_500L
        private const val CAPTURE_GRACE_DASH_MS = 1_500L

        private val BLOCKED_PATH_MARKERS = listOf(
            "/login",
            "/checkpoint",
            "/two_step_verification",
            "/recover/",
            "/captcha",
            "/verify"
        )

        private const val MUTE_MEDIA_JS = """
            (function(){
              function muteAll(){
                try{
                  var els=document.querySelectorAll('video,audio');
                  for(var i=0;i<els.length;i++){els[i].muted=true;els[i].volume=0;}
                }catch(e){}
              }
              muteAll();
              if(!window.__fgBgMuteHook){
                window.__fgBgMuteHook=true;
                document.addEventListener('play',muteAll,true);
                document.addEventListener('loadstart',muteAll,true);
              }
            })();
        """

        private const val LOGIN_OR_CAPTCHA_CHECK_JS = """
            (function(){
              try{
                if(document.querySelector('input[type="password"]')) return 'blocked';
                var txt=(document.title||'').toLowerCase();
                if(txt.indexOf('captcha')>=0||txt.indexOf('verify to continue')>=0||txt.indexOf('log in to facebook')>=0) return 'blocked';
              }catch(e){}
              return 'ok';
            })();
        """

        fun releaseTabData(tabId: String) {
            MediaCaptureStore.removeTab(tabId)
            WebProfiles.unregisterTab(tabId)
        }

        private fun looksLikeLoginOrCaptchaUrl(url: String): Boolean {
            val path = runCatching { Uri.parse(url).path?.lowercase() }.getOrNull().orEmpty()
            return BLOCKED_PATH_MARKERS.any { path.contains(it) }
        }
    }
}

class BackgroundCaptureUiState {
    var activeUrl by mutableStateOf<String?>(null)
    var readyTabId by mutableStateOf<String?>(null)
    var readyPageUrl by mutableStateOf("")
    var readyPageTitle by mutableStateOf("")
}

@Composable
fun BackgroundCaptureProgressDialog(
    url: String,
    onOpenInBrowser: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val host = runCatching { Uri.parse(url).host?.removePrefix("www.") }.getOrNull().orEmpty()
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
    ) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(FluxGetRadius.Sheet),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = colors.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.bg_capture_title),
                            color = colors.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (host.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = host,
                                color = colors.secondaryText,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.bg_capture_message),
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onCancel) {
                        Text(stringResource(R.string.action_cancel), color = colors.secondaryText)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = onOpenInBrowser) {
                        Text(stringResource(R.string.ytdlp_picker_open_in_browser), color = colors.primary)
                    }
                }
            }
        }
    }
}

/**
 * Enqueues a single captured item directly from [DownloadsActivity] without launching the browser.
 */
fun enqueueCapturedMediaFromDownloads(
    activity: Activity,
    media: DetectedMedia,
    audio: DetectedMedia?,
    allItems: List<DetectedMedia>,
    pageUrl: String,
    pageTitle: String,
    estimatedBytes: Long?,
    containerExtension: String?,
    activeTitle: String?,
    onStarted: (filename: String) -> Unit
) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
    val userAgent = runCatching { WebSettings.getDefaultUserAgent(activity) }.getOrNull().orEmpty()
    val convertTsToMp4 = prefs[MediaCapturePrefs.CONVERT_TS_TO_MP4]
    val isManifestBased = isMediaCaptureManifestBased(media)
    val isAudioPrimary = media.kind == MediaKind.AUDIO
    val pairedAudio = if (isManifestBased && !isAudioPrimary) audio else null
    val realExtension = if (isManifestBased) {
        StreamOutputNaming.suggestedExtension(
            containerExtension,
            media.format.equals("DASH", true),
            pairedAudio != null,
            isAudioPrimary,
            convertTsToMp4
        )
    } else null
    val baseFilename = suggestMediaCaptureFilename(media, pageTitle, realExtension, activeTitle = activeTitle, pageUrl = pageUrl)
    val filename = if (pairedAudio != null && compatibleAudioTracks(media, allItems).size > 1) {
        val suffix = audioTrackName(pairedAudio)?.replace(Regex("[/\\\\:*?\"<>|]"), "_")?.trim()
        if (suffix.isNullOrBlank()) baseFilename else {
            val dot = baseFilename.lastIndexOf('.')
            if (dot > 0) "${baseFilename.substring(0, dot)} ($suffix)${baseFilename.substring(dot)}" else "$baseFilename ($suffix)"
        }
    } else baseFilename

    val unmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY]
    val retryEnabled = prefs[DownloadSettingsKeys.RETRY_ENABLED]
    val locationMode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE]
    val customUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)
    val categorize = prefs[DownloadSettingsKeys.CATEGORIZE_DOWNLOADS]

    val proceed: (Boolean) -> Unit = { effectiveUnmetered ->
        if (isManifestBased) {
            val isDash = media.format.equals("DASH", true)
            val subtitle = pickSoleSubtitle(media, allItems)
            val headers = media.requestHeaders.ifEmpty { pairedAudio?.requestHeaders ?: emptyMap() }
            val request = StreamDownloadRequest(
                format = if (isDash) StreamContainerFormat.DASH else StreamContainerFormat.HLS,
                videoUrl = if (!isAudioPrimary) media.url else null,
                audioUrl = pairedAudio?.url ?: (if (isAudioPrimary) media.url else null),
                subtitleUrl = subtitle?.url,
                pageUrl = pageUrl,
                referer = pageUrl,
                cookies = "",
                userAgent = media.requestHeaders.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value ?: userAgent,
                filename = filename,
                headers = headers,
                estimatedTotalBytes = media.sizeBytes?.takeIf { it > 0L } ?: estimatedBytes ?: 0L,
                speedLimitBytesPerSec = 0L,
                concurrentSegments = prefs[DownloadSettingsKeys.STREAM_CONCURRENT_SEGMENTS],
                isLive = media.isLive,
                convertTsToMp4 = convertTsToMp4
            )
            FluxGetDownloadManager.enqueueStream(
                context = activity,
                request = request,
                videoWidth = if (!isAudioPrimary) media.width else null,
                videoHeight = if (!isAudioPrimary) media.height else null,
                videoBandwidth = media.bandwidthBitsPerSec,
                audioBandwidth = pairedAudio?.bandwidthBitsPerSec ?: (if (isAudioPrimary) media.bandwidthBitsPerSec else null),
                primaryIsAudio = isAudioPrimary,
                locationMode = locationMode,
                customLocationUri = customUri,
                categorizeEnabled = categorize,
                videoRepresentationId = media.representationId,
                audioRepresentationId = pairedAudio?.representationId ?: (if (isAudioPrimary) media.representationId else null),
                audioLanguage = (pairedAudio ?: media.takeIf { isAudioPrimary })?.language,
                audioLabel = pairedAudio?.let { audioTrackName(it) },
                retryEnabled = retryEnabled,
                unmeteredOnly = effectiveUnmetered
            )
        } else {
            val reqUa = media.requestHeaders.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value ?: userAgent
            val reqReferer = media.requestHeaders.entries.firstOrNull { it.key.equals("Referer", true) }?.value ?: pageUrl
            val cookies = WebProfiles.cookieForHeaders(media.requestHeaders, media.url)
            FluxGetDownloadManager.enqueue(
                context = activity,
                url = media.url,
                filename = filename,
                userAgent = reqUa,
                referer = reqReferer,
                cookies = cookies,
                retryEnabled = retryEnabled,
                unmeteredOnly = effectiveUnmetered,
                locationMode = locationMode,
                customLocationUri = customUri,
                categorizeEnabled = categorize,
                pageUrl = pageUrl
            )
        }
        onStarted(filename)
    }

    if (!DownloadDestinationGate.confirmMeteredIfNeeded(
            context = activity,
            unmeteredOnly = unmeteredOnly,
            onProceed = proceed
        )
    ) {
        proceed(unmeteredOnly)
    }
}
