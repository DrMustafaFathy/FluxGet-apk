package com.fluxget.manager.browser.adblock

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import com.fluxget.manager.util.registeredDomain

data class AdBlockProvider(
    val id: String,
    val name: String,
    val url: String,
    val isPreset: Boolean,
    var isEnabled: Boolean,
    var ruleCount: Int = 0,
    var lastUpdated: Long = 0L
)

data class ParsedFilterList(
    val domains: List<String>,
    val domainPathRules: Map<String, List<String>>,
    val cosmeticSelectors: List<String>
)

/**
 * Multi-layer WebView Ad & Popup Blocker:
 * 1. Offline seed domains + auto-synced EasyList / AdGuard / Popups / HaGeZi Pro Mini / Liste AR
 * 2. O(1) domain + host-scoped URL path rules + first-party ad/popunder path blocking
 * 3. Popup & click-hijack navigation blocking (`shouldBlockPopup` / `shouldBlockNavigation`)
 * 4. Accurate MIME responses (JS / CSS / 1x1 transparent GIF / HTML) to reduce breakage & detection
 * 5. Document-start stealth anti-adblock defuser + invisible click-trap killer + cosmetic CSS
 */
object AdBlockManager {

    private const val TAG = "AdBlockManager"
    private const val PREF_NAME = "adblock_prefs"
    private const val KEY_MASTER_ENABLED = "master_enabled"
    private const val KEY_TOTAL_BLOCKED = "total_blocked"
    private const val KEY_PROVIDERS_JSON = "providers_json"
    private const val KEY_NATIVE_FINGERPRINT = "native_engine_fingerprint"
    private const val ENGINE_BIN_NAME = "adblock_engine.bin"
    private const val POPUP_BURST_WINDOW_MS = 1_200L
    private const val RESOURCES_JSON_NAME = "adblock_resources.json"
    private const val SEED_ABP_NAME = "adblock_seed_abp.txt"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val BLOCKED_PERSIST_INTERVAL = 25L
    private const val STALE_CACHE_MS = 24L * 60L * 60L * 1000L
    private const val MAX_PATH_RULES_PER_LIST = 6_000
    private const val MAX_COSMETIC_SELECTORS_PER_LIST = 1_500
    private const val MAX_TOTAL_COSMETIC_SELECTORS = 2_500

    private val DOMAIN_REGEX = Regex("^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}$")
    private val IPV4_REGEX = Regex("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val SEARCH_SHOPPING_REGIONAL_REGEX =
        Regex("^(?:www\\.)?(google|amazon|yahoo|yandex)\\.[a-z]{2,3}(?:\\.[a-z]{2})?$")

    // 1x1 transparent GIF so blocked ad images never show broken icons or trip image error probes
    private val TRANSPARENT_GIF: ByteArray = byteArrayOf(
        0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00, 0x01, 0x00,
        0x80.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        0x21, 0xF9.toByte(), 0x04, 0x01, 0x00, 0x00, 0x00, 0x00,
        0x2C, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00,
        0x00, 0x02, 0x02, 0x44, 0x01, 0x00, 0x3B
    )
    private val EMPTY_JS_BYTES: ByteArray = "/* */".toByteArray(Charsets.UTF_8)
    private val EMPTY_HTML_BYTES: ByteArray = "<!doctype html><html><head></head><body></body></html>".toByteArray(Charsets.UTF_8)

    private val IMMUNE_ROOT_DOMAINS = setOf(
        // Search engines
        "google.com", "bing.com", "duckduckgo.com", "yahoo.com", "baidu.com", "yandex.com", "yandex.ru",
        "ecosia.org", "startpage.com", "brave.com", "kagi.com", "qwant.com",
        // Knowledge & archives
        "wikipedia.org", "wikimedia.org", "archive.org",
        // Essential platforms
        "youtube.com", "youtu.be", "spotify.com", "amazon.com", "apple.com", "icloud.com",
        "microsoft.com", "live.com", "office.com", "outlook.com", "github.com", "gitlab.com",
        // Payment / Auth / Captcha / Infrastructure
        "cloudflare.com", "mozilla.org", "android.com", "paypal.com", "stripe.com",
        "hcaptcha.com", "recaptcha.net", "arkoselabs.com", "funcaptcha.com", "geetest.com"
    )

    private val ESSENTIAL_AUTH_HOSTS = setOf(
        "accounts.google.com",
        "apis.google.com",
        "ssl.gstatic.com",
        "accounts.youtube.com",
        "appleid.apple.com",
        "login.microsoftonline.com",
        "login.live.com",
        "github.com",
        "challenges.cloudflare.com"
    )

    // High-confidence ad/popunder/anti-adblock sub-resource paths (applied safely on non-immune hosts)
    private val FIRST_PARTY_AD_PATH_HINTS = listOf(
        "/pagead/",
        "/popunder",
        "/clickunder",
        "/adsbygoogle.js",
        "/adserver/",
        "/ads/banner",
        "/banner_ads/",
        "/prebid.js",
        "/pop.js",
        "/popads.",
        "/ad-script",
        "/admanager/",
        "/vast.xml",
        "/vast/",
        "/afu.php",
        "/apu.php",
        "/interstitial.js",
        "/directlink",
        "/_ac/",
        "/antiadblock",
        "/anti-adblock",
        "/anti_adblock",
        "/adblock-detect",
        "/adblock_detect",
        "/detect-adblock",
        "/ad-detect",
        "/abdetect",
        "/fuckadblock",
        "/blockadblock"
    )

    // High-confidence popup/redirect URL hints when triggered cross-origin
    private val CROSS_ORIGIN_POPUP_PATH_HINTS = listOf(
        "/popunder",
        "/clickunder",
        "/afu.php",
        "/apu.php",
        "/aclick",
        "/adclick",
        "/click.php?",
        "/pop.php",
        "/redirect.php?url=",
        "/smartlink",
        "/directlink"
    )

    private val CROSS_ORIGIN_POPUP_QUERY_HINTS = listOf(
        "zoneid=",
        "popunder=",
        "clickunder=",
        "adzone=",
        "bng_id=",
        "subid1="
    )

    // IMPORTANT (stealth): Do NOT include generic bait class names like .adsbox, .ad-box,
    // .ad-banner, .ad-slot, .adsbygoogle here — anti-adblock scripts append those invisible
    // divs and read getComputedStyle(el).display === 'none' to detect ad blockers!
    private val BASE_COSMETIC_SELECTORS = listOf(
        "[id^=\"div-gpt-ad\"]",
        "[id*=\"taboola\"]",
        "[id*=\"outbrain\"]",
        "[class*=\"google-auto-placed\"]",
        "[class*=\"sponsored-post\"]",
        "[class*=\"sticky-ad\"]",
        "[class*=\"floating-ad\"]",
        "[class*=\"interstitial-ad\"]",
        "[class*=\"popup-ad\"]",
        "[id*=\"popup-ad\"]",
        "[src*=\"doubleclick.net\"]",
        "[src*=\"googlesyndication.com\"]",
        "iframe[src*=\"doubleclick\"]",
        "iframe[src*=\"googlesyndication\"]",
        "iframe[src*=\"exoclick\"]",
        "iframe[src*=\"trafficjunky\"]",
        "iframe[src*=\"juicyads\"]",
        "iframe[src*=\"adsterra\"]",
        ".outbrain_widget",
        ".taboola-container",
        ".mgbox",
        ".mgline"
    )

    // Generic bait selectors that reveal ad-blocker presence when hidden globally
    private val BAIT_SELECTOR_TOKENS = listOf(
        "adsbox", "adbox", "ad-box", "ad_box", "adsbygoogle", "ad-banner", "ad_banner",
        "ad-slot", "ad_slot", "ad-unit", "ad_unit", "ad-container", "ad_container",
        "ad-wrapper", "ad_wrapper", "pub_300x250", "pub_728x90", "textad", "text-ad", "text_ad"
    )

    private val JS_EXTS = listOf(".js", ".mjs", ".cjs")
    private val CSS_EXTS = listOf(".css")
    private val IMG_EXTS = listOf(".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg", ".ico", ".avif")

    val PRESET_PROVIDERS = listOf(
        AdBlockProvider(
            id = "hagezi_pro_mini",
            name = "HaGeZi Multi PRO Mini (Ads, Trackers & Popups)",
            url = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/pro.mini.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "ublock_quick_fixes",
            name = "uBlock Origin Quick Fixes",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/quick-fixes.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "ublock_filters",
            name = "uBlock Origin Filters",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/filters.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "ublock_unbreak",
            name = "uBlock Origin Unbreak (Anti-Adblock Fixes)",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/unbreak.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "ublock_badware",
            name = "uBlock Origin Badware Risks",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/badware.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "ublock_privacy",
            name = "uBlock Origin Privacy",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/privacy.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "adguard_popups",
            name = "AdGuard Popups Filter",
            url = "https://filters.adtidy.org/extension/chromium/filters/19.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "easylist_base",
            name = "EasyList Base (Ads & Banners)",
            url = "https://easylist.to/easylist/easylist.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "adguard_base",
            name = "AdGuard Base Filter",
            url = "https://filters.adtidy.org/extension/ublock/filters/2.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "adguard_annoyances",
            name = "AdGuard Annoyances & Overlays",
            url = "https://filters.adtidy.org/extension/ublock/filters/14.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "liste_ar",
            name = "Liste AR (Arabic Ads)",
            url = "https://raw.githubusercontent.com/easylist/listear/master/Liste_AR.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "peter_lowe",
            name = "Peter Lowe's Ad & Tracker List",
            url = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "fanboy_social",
            name = "Fanboy Social Tracking Blocker",
            url = "https://easylist.to/easylist/fanboy-social.txt",
            isPreset = true,
            isEnabled = true
        ),
        AdBlockProvider(
            id = "steven_black",
            name = "Steven Black Unified Hosts",
            url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
            isPreset = true,
            isEnabled = false
        )
    )

    @Volatile private var appContext: Context? = null
    @Volatile private var prefs: SharedPreferences? = null
    private val initialized = AtomicBoolean(false)
    private val syncingFlag = AtomicBoolean(false)
    private val blockedCounter = AtomicLong(0L)
    private val blockedDomains: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val domainPathRules: ConcurrentHashMap<String, List<String>> = ConcurrentHashMap()
    private val lastBlockedPopupByHost: ConcurrentHashMap<String, Long> = ConcurrentHashMap()
    private val lastPopupWindowAtByHost: ConcurrentHashMap<String, Long> = ConcurrentHashMap()
    private val lastPopupBurstByHost: ConcurrentHashMap<String, Long> = ConcurrentHashMap()
    @Volatile private var cachedCosmeticSelectors: List<String> = BASE_COSMETIC_SELECTORS
    @Volatile private var cachedCosmeticCss: String = buildCosmeticCss(BASE_COSMETIC_SELECTORS)
    @Volatile private var cachedDocumentStartJs: String = ""
    @Volatile private var nativeHandle: Long = 0L
    private val nativeLock = Any()

    val isNativeEngineActive: Boolean
        get() = AdBlockNative.isAvailable && nativeHandle != 0L

    @Volatile private var scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _masterEnabled = MutableStateFlow(true)
    val masterEnabledFlow: StateFlow<Boolean> = _masterEnabled.asStateFlow()

    private val _providers = MutableStateFlow<List<AdBlockProvider>>(emptyList())
    val providers: StateFlow<List<AdBlockProvider>> = _providers.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    val isMasterEnabled: Boolean
        get() = prefs?.getBoolean(KEY_MASTER_ENABLED, true) ?: _masterEnabled.value

    val totalBlockedCount: Long
        get() = blockedCounter.get()

    fun init(context: Context) {
        val ctx = context.applicationContext
        if (initialized.compareAndSet(false, true)) {
            appContext = ctx
            val sp = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs = sp
            _masterEnabled.value = sp.getBoolean(KEY_MASTER_ENABLED, true)
            blockedCounter.set(sp.getLong(KEY_TOTAL_BLOCKED, 0L))
            loadProviders(sp)
            scope.launch {
                reloadRulesFromCache(ctx)
            }
        } else if (appContext == null) {
            appContext = ctx
        }
    }

    private fun ensureInitialized(context: Context): Context {
        val ctx = context.applicationContext
        if (!initialized.get()) {
            init(ctx)
        }
        return ctx
    }

    fun isMasterEnabled(context: Context): Boolean {
        ensureInitialized(context)
        return isMasterEnabled
    }

    fun setMasterEnabled(context: Context, enabled: Boolean) {
        val ctx = ensureInitialized(context)
        _masterEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_MASTER_ENABLED, enabled)?.apply()
        if (enabled && blockedDomains.isEmpty()) {
            scope.launch { reloadRulesFromCache(ctx) }
        }
    }

    fun toggleMasterEnabled(context: Context): Boolean {
        val next = !isMasterEnabled(context)
        setMasterEnabled(context, next)
        return next
    }

    fun incrementBlockedCount(amount: Int = 1) {
        if (amount <= 0) return
        val total = blockedCounter.addAndGet(amount.toLong())
        if (total % BLOCKED_PERSIST_INTERVAL == 0L || amount > 1) {
            prefs?.edit()?.putLong(KEY_TOTAL_BLOCKED, total)?.apply()
        }
    }

    fun clearBlockedStats() {
        blockedCounter.set(0L)
        prefs?.edit()?.putLong(KEY_TOTAL_BLOCKED, 0L)?.apply()
    }

    fun reload() {
        val ctx = appContext ?: return
        val sp = prefs ?: return
        _masterEnabled.value = sp.getBoolean(KEY_MASTER_ENABLED, true)
        blockedCounter.set(sp.getLong(KEY_TOTAL_BLOCKED, 0L))
        loadProviders(sp)
        scope.launch { reloadRulesFromCache(ctx) }
    }

    fun toggleProvider(id: String, enabled: Boolean) {
        val updated = _providers.value.map {
            if (it.id == id) it.copy(isEnabled = enabled) else it
        }
        _providers.value = updated
        saveProviders()
        val ctx = appContext ?: return
        scope.launch { reloadRulesFromCache(ctx) }
    }

    fun addCustomProvider(name: String, url: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) return
        val newProvider = AdBlockProvider(
            id = "custom_${UUID.randomUUID()}",
            name = name.ifBlank { "Custom Filter" },
            url = trimmedUrl,
            isPreset = false,
            isEnabled = true
        )
        _providers.value = _providers.value + newProvider
        saveProviders()
        syncProvider(newProvider)
    }

    fun removeProvider(id: String) {
        val ctx = appContext ?: return
        val provider = _providers.value.find { it.id == id } ?: return
        if (provider.isPreset) return

        File(ctx.cacheDir, "adblock_${provider.id}.txt").delete()
        File(ctx.cacheDir, "adblock_raw_${provider.id}.txt").delete()
        File(ctx.cacheDir, "adblock_paths_${provider.id}.txt").delete()
        File(ctx.cacheDir, "adblock_css_${provider.id}.txt").delete()

        _providers.value = _providers.value.filter { it.id != id }
        saveProviders()
        scope.launch { reloadRulesFromCache(ctx) }
    }

    fun syncAllProviders(onlyStale: Boolean = false) {
        val ctx = appContext ?: return
        if (!syncingFlag.compareAndSet(false, true)) return
        scope.launch {
            _isSyncing.value = true
            try {
                val now = System.currentTimeMillis()
                val targets = _providers.value.filter { p ->
                    p.isEnabled && (
                        !onlyStale ||
                            !File(ctx.cacheDir, "adblock_raw_${p.id}.txt").exists() ||
                            (now - p.lastUpdated > STALE_CACHE_MS)
                        )
                }
                for (p in targets) {
                    val synced = syncProviderInternal(ctx, p)
                    // Apply each list immediately as soon as it finishes downloading
                    if (synced) reloadRulesFromCache(ctx, allowAutoSync = false)
                }
            } finally {
                _isSyncing.value = false
                syncingFlag.set(false)
            }
        }
    }

    fun syncProvider(provider: AdBlockProvider) {
        val ctx = appContext ?: return
        scope.launch {
            _isSyncing.value = true
            try {
                syncProviderInternal(ctx, provider)
                reloadRulesFromCache(ctx, allowAutoSync = false)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    /**
     * WebView sub-resource interception hook.
     * Supports both `WebViewClient.shouldInterceptRequest` and `ServiceWorkerClientCompat`.
     * Uses Brave's `adblock-rust` engine natively when available (full `$domain=`, `$third-party`,
     * `@@` exceptions, `$redirect=` surrogates).
     */
    fun interceptRequest(
        context: Context,
        request: WebResourceRequest,
        pageUrl: String? = null
    ): WebResourceResponse? {
        if (request.isForMainFrame) return null
        val ctx = ensureInitialized(context)
        if (!isMasterEnabled) return null
        val url = request.url ?: return null
        val scheme = url.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        val host = url.host?.lowercase() ?: return null
        val path = url.encodedPath?.lowercase().orEmpty()

        val handle = nativeHandle
        if (AdBlockNative.isAvailable && handle != 0L) {
            val urlStr = url.toString()
            val referer = request.requestHeaders?.entries
                ?.firstOrNull { it.key.equals("Referer", ignoreCase = true) }
                ?.value
            val sourceUrl = referer?.takeIf { it.isNotBlank() } ?: pageUrl.orEmpty()
            val reqType = requestTypeFor(request, path)
            val method = request.method?.uppercase() ?: "GET"
            val verdict = AdBlockNative.nativeCheckRequest(handle, urlStr, sourceUrl, reqType, method)
            if (verdict.isEmpty()) return null
            if (verdict.startsWith("R|")) {
                incrementBlockedCount()
                return decodeRedirectDataUri(verdict.substring(2), request) ?: buildEmptyResponse(request, path)
            }
            if (verdict == "B") {
                incrementBlockedCount()
                return buildEmptyResponse(request, path)
            }
            return null
        }

        if (blockedDomains.isEmpty()) {
            loadSeedDomainsFromAssets(ctx, blockedDomains)
        }

        val query = url.encodedQuery?.lowercase().orEmpty()
        val pathWithQuery = if (query.isEmpty()) path else "$path?$query"

        val blocked = isHostBlocked(host) || shouldBlockSubresourcePath(host, pathWithQuery)
        if (!blocked) return null

        incrementBlockedCount()
        return buildEmptyResponse(request, path)
    }

    /**
     * Checks whether a popup / new-window URL (`window.open` or `target="_blank"`) should be dropped.
     *
     * When `adblock-rust` is active, relies on real `$popup`, `$third-party`, `$domain=`, and `@@`
     * rules so ad popunders are dropped while legitimate user popups open normally.
     */
    fun shouldBlockPopup(context: Context, sourceUrl: String?, targetUrl: String?): Boolean {
        val ctx = ensureInitialized(context)
        if (!isMasterEnabled || targetUrl.isNullOrBlank()) return false
        if (isImmuneOrAuthHost(targetUrl)) return false

        val handle = nativeHandle
        if (AdBlockNative.isAvailable && handle != 0L) {
            val verdict = AdBlockNative.nativeCheckRequest(
                handle,
                targetUrl,
                sourceUrl.orEmpty(),
                "popup",
                "GET"
            )
            val blocked = verdict == "B" || verdict.startsWith("R|")
            if (blocked) {
                incrementBlockedCount()
                recordPopupBlocked(sourceUrl)
            }
            return blocked
        }

        if (blockedDomains.isEmpty()) {
            loadSeedDomainsFromAssets(ctx, blockedDomains)
        }
        val blocked = shouldBlockPopupInternal(sourceUrl, targetUrl, isMasterEnabled, blockedDomains, domainPathRules)
        if (blocked) {
            incrementBlockedCount()
            recordPopupBlocked(sourceUrl)
        }
        return blocked
    }

    internal fun recordPopupBlocked(sourceUrl: String?, nowMs: Long = System.currentTimeMillis()) {
        val host = sourceUrl?.let { parseHttpHostPath(it)?.first } ?: return
        lastBlockedPopupByHost[baseDomain(host)] = nowMs
    }

    internal fun msSinceLastBlockedPopup(sourceUrl: String?, nowMs: Long = System.currentTimeMillis()): Long? {
        val host = sourceUrl?.let { parseHttpHostPath(it)?.first } ?: return null
        val last = lastBlockedPopupByHost[baseDomain(host)] ?: return null
        val delta = nowMs - last
        return if (delta < 0L) 0L else delta
    }

    internal fun recordPopupWindowCreated(
        sourceUrl: String?,
        burstWindowMs: Long = POPUP_BURST_WINDOW_MS,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val host = sourceUrl?.let { parseHttpHostPath(it)?.first } ?: return
        val key = baseDomain(host)
        val previous = lastPopupWindowAtByHost.put(key, nowMs)
        if (previous != null && nowMs - previous in 0L until burstWindowMs) {
            lastPopupBurstByHost[key] = nowMs
        }
    }

    internal fun msSinceLastPopupBurst(sourceUrl: String?, nowMs: Long = System.currentTimeMillis()): Long? {
        val host = sourceUrl?.let { parseHttpHostPath(it)?.first } ?: return null
        val last = lastPopupBurstByHost[baseDomain(host)] ?: return null
        val delta = nowMs - last
        return if (delta < 0L) 0L else delta
    }

    internal fun isSameBaseSite(firstUrl: String?, secondUrl: String?): Boolean {
        if (firstUrl.isNullOrBlank() || secondUrl.isNullOrBlank()) return false
        val firstHost = parseHttpHostPath(firstUrl)?.first ?: return false
        val secondHost = parseHttpHostPath(secondUrl)?.first ?: return false
        return baseDomain(firstHost) == baseDomain(secondHost)
    }

    /**
     * Checks whether a top-level navigation redirect points to a blocked document rule/host.
     */
    fun shouldBlockNavigation(context: Context, sourceUrl: String?, targetUrl: String?): Boolean {
        val ctx = ensureInitialized(context)
        if (!isMasterEnabled || targetUrl.isNullOrBlank()) return false
        if (isImmuneOrAuthHost(targetUrl)) return false

        val handle = nativeHandle
        if (AdBlockNative.isAvailable && handle != 0L) {
            val verdict = AdBlockNative.nativeCheckRequest(
                handle,
                targetUrl,
                sourceUrl.orEmpty(),
                "document",
                "GET"
            )
            val blocked = verdict == "B" || verdict.startsWith("R|")
            if (blocked) {
                incrementBlockedCount()
                if (!sourceUrl.isNullOrBlank() && !isSameBaseSite(sourceUrl, targetUrl)) {
                    recordPopupBlocked(sourceUrl)
                }
            }
            return blocked
        }

        if (blockedDomains.isEmpty()) {
            loadSeedDomainsFromAssets(ctx, blockedDomains)
        }
        val blocked = shouldBlockNavigationInternal(sourceUrl, targetUrl, isMasterEnabled, blockedDomains, domainPathRules)
        if (blocked) {
            incrementBlockedCount()
            if (!sourceUrl.isNullOrBlank() && !isSameBaseSite(sourceUrl, targetUrl)) {
                recordPopupBlocked(sourceUrl)
            }
        }
        return blocked
    }

    fun shouldBlockWebSocket(context: Context, wsUrl: String, sourceUrl: String): Boolean {
        ensureInitialized(context)
        if (!isMasterEnabled) return false
        val handle = nativeHandle
        if (AdBlockNative.isAvailable && handle != 0L) {
            val verdict = AdBlockNative.nativeCheckRequest(handle, wsUrl, sourceUrl, "websocket", "GET")
            val blocked = verdict == "B" || verdict.startsWith("R|")
            if (blocked) incrementBlockedCount()
            return blocked
        }
        val host = runCatching { URL(wsUrl.replaceFirst(Regex("^ws", RegexOption.IGNORE_CASE), "http")).host }
            .getOrNull()
        val blocked = isHostBlocked(host)
        if (blocked) incrementBlockedCount()
        return blocked
    }

    fun getUrlCosmeticResourcesJson(context: Context, pageUrl: String, topUrl: String? = null): String {
        ensureInitialized(context)
        if (!isMasterEnabled) return ""
        val handle = nativeHandle
        if (!AdBlockNative.isAvailable || handle == 0L) return ""
        if (isImmuneOrAuthHost(pageUrl)) return ""
        return AdBlockNative.nativeUrlCosmeticResources(handle, pageUrl)
    }

    fun getHiddenClassIdSelectorsJson(
        context: Context,
        classesJson: String,
        idsJson: String,
        exceptionsJson: String
    ): String {
        ensureInitialized(context)
        if (!isMasterEnabled) return "[]"
        val handle = nativeHandle
        if (!AdBlockNative.isAvailable || handle == 0L) return "[]"
        return AdBlockNative.nativeHiddenClassIdSelectors(handle, classesJson, idsJson, exceptionsJson)
    }

    fun getInjectedScriptForFallback(context: Context, pageUrl: String): String {
        val raw = getUrlCosmeticResourcesJson(context, pageUrl)
        if (raw.isEmpty()) return ""
        return runCatching { JSONObject(raw).optString("injectedScript", "") }.getOrDefault("")
    }

    private fun requestTypeFor(request: WebResourceRequest, path: String): String {
        if (request.isForMainFrame) return "document"
        val headers = request.requestHeaders
        val dest = headers?.entries?.firstOrNull { it.key.equals("Sec-Fetch-Dest", ignoreCase = true) }?.value?.lowercase().orEmpty()
        return when (dest) {
            "script", "worker", "sharedworker" -> "script"
            "style" -> "stylesheet"
            "image" -> "image"
            "iframe", "frame", "object", "embed" -> "sub_frame"
            "video", "audio" -> "media"
            "font" -> "font"
            "empty" -> "xmlhttprequest"
            else -> {
                val accept = headers?.entries?.firstOrNull { it.key.equals("Accept", ignoreCase = true) }?.value?.lowercase().orEmpty()
                when {
                    JS_EXTS.any { path.endsWith(it) } -> "script"
                    accept.startsWith("text/css") || CSS_EXTS.any { path.endsWith(it) } -> "stylesheet"
                    accept.startsWith("image/") || IMG_EXTS.any { path.endsWith(it) } -> "image"
                    else -> "other"
                }
            }
        }
    }

    private fun buildCorsHeaders(request: WebResourceRequest): Map<String, String> {
        val origin = request.requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Origin", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
        return if (origin != null && origin != "null") {
            mapOf(
                "Access-Control-Allow-Origin" to origin,
                "Access-Control-Allow-Credentials" to "true",
                "Cache-Control" to "no-store"
            )
        } else {
            mapOf(
                "Access-Control-Allow-Origin" to "*",
                "Cache-Control" to "no-store"
            )
        }
    }

    private fun decodeRedirectDataUri(dataUri: String, request: WebResourceRequest): WebResourceResponse? {
        if (!dataUri.startsWith("data:", ignoreCase = true)) return null
        return runCatching {
            val comma = dataUri.indexOf(',')
            if (comma <= 5) return null
            val meta = dataUri.substring(5, comma)
            val payload = dataUri.substring(comma + 1)
            val isBase64 = meta.endsWith(";base64", ignoreCase = true)
            val mimePart = meta.substringBefore(';').ifBlank { "text/plain" }
            val bytes = if (isBase64) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                java.net.URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
            }
            val encoding = if (mimePart.startsWith("image/") || mimePart.startsWith("audio/") || mimePart.startsWith("video/")) {
                null
            } else {
                "utf-8"
            }
            WebResourceResponse(mimePart, encoding, 200, "OK", buildCorsHeaders(request), ByteArrayInputStream(bytes))
        }.getOrNull()
    }

    internal fun shouldBlockPopupInternal(
        sourceUrl: String?,
        targetUrl: String?,
        masterEnabled: Boolean,
        domains: Set<String>,
        pathRules: Map<String, List<String>>
    ): Boolean {
        if (!masterEnabled || targetUrl.isNullOrBlank()) return false
        val targetUri = parseHttpHostPath(targetUrl) ?: return false
        val targetHost = targetUri.first
        val targetPathQuery = targetUri.second

        if (isImmuneOrAuth(targetHost)) return false
        if (isHostBlockedInternal(targetHost, true, domains)) return true
        if (matchesDomainPathRules(targetHost, targetPathQuery, pathRules)) return true

        val sourceHost = sourceUrl?.let { parseHttpHostPath(it)?.first }
        val isCrossOrigin = sourceHost != null && baseDomain(sourceHost) != baseDomain(targetHost)
        if (isCrossOrigin) {
            if (CROSS_ORIGIN_POPUP_PATH_HINTS.any { targetPathQuery.contains(it) }) return true
            if (CROSS_ORIGIN_POPUP_QUERY_HINTS.any { targetPathQuery.contains(it) }) return true
        }
        return false
    }

    internal fun shouldBlockNavigationInternal(
        sourceUrl: String?,
        targetUrl: String?,
        masterEnabled: Boolean,
        domains: Set<String>,
        pathRules: Map<String, List<String>>
    ): Boolean {
        if (!masterEnabled || targetUrl.isNullOrBlank()) return false
        val targetUri = parseHttpHostPath(targetUrl) ?: return false
        val targetHost = targetUri.first
        val targetPathQuery = targetUri.second

        if (isImmuneOrAuth(targetHost)) return false
        if (isHostBlockedInternal(targetHost, true, domains)) return true

        val sourceHost = sourceUrl?.let { parseHttpHostPath(it)?.first }
        if (sourceHost != null && baseDomain(sourceHost) != baseDomain(targetHost)) {
            if (matchesDomainPathRules(targetHost, targetPathQuery, pathRules)) return true
            if (CROSS_ORIGIN_POPUP_PATH_HINTS.any { targetPathQuery.contains(it) }) return true
        }
        return false
    }

    fun shouldBlockSubresourcePath(host: String, pathWithQuery: String): Boolean {
        if (!isMasterEnabled || isImmuneOrAuth(host)) return false
        if (matchesDomainPathRules(host, pathWithQuery, domainPathRules)) return true
        return FIRST_PARTY_AD_PATH_HINTS.any { pathWithQuery.contains(it) }
    }

    private fun matchesDomainPathRules(
        host: String,
        pathWithQuery: String,
        pathRules: Map<String, List<String>>
    ): Boolean {
        if (pathRules.isEmpty() || pathWithQuery.isEmpty()) return false
        var current: String? = host.lowercase().trim().removePrefix("www.")
        while (!current.isNullOrEmpty() && current.contains('.')) {
            val patterns = pathRules[current]
            if (patterns != null && patterns.any { pathWithQuery.contains(it) }) {
                return true
            }
            val dotIdx = current.indexOf('.')
            current = if (dotIdx != -1 && dotIdx + 1 < current.length) {
                current.substring(dotIdx + 1)
            } else {
                null
            }
        }
        return false
    }

    private fun parseHttpHostPath(rawUrl: String): Pair<String, String>? {
        val trimmed = rawUrl.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        return runCatching {
            val withoutScheme = trimmed.substringAfter("://")
            val hostPart = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
                .substringBefore(':').lowercase().removePrefix("www.")
            if (hostPart.isEmpty()) return null
            val rest = withoutScheme.substringAfter('/', missingDelimiterValue = "")
            val pathQuery = if (rest.isEmpty()) "/" else "/${rest.substringBefore('#')}".lowercase()
            hostPart to pathQuery
        }.getOrNull()
    }

    private fun baseDomain(host: String): String {
        val clean = host.trimEnd('.').removePrefix("www.").lowercase()
        return registeredDomain(clean)
    }

    private fun buildEmptyResponse(request: WebResourceRequest, path: String): WebResourceResponse {
        val headers = request.requestHeaders
        val corsHeaders = buildCorsHeaders(request)
        val dest = headers?.entries?.firstOrNull { it.key.equals("Sec-Fetch-Dest", true) }?.value?.lowercase().orEmpty()
        val accept = headers?.entries?.firstOrNull { it.key.equals("Accept", true) }?.value?.lowercase().orEmpty()
        return when {
            dest == "script" || dest == "worker" || dest == "sharedworker" ||
                JS_EXTS.any { path.endsWith(it) } || path.contains("/_ac/") ->
                WebResourceResponse("application/javascript", "utf-8", 200, "OK", corsHeaders, ByteArrayInputStream(EMPTY_JS_BYTES))
            dest == "style" || accept.startsWith("text/css") || CSS_EXTS.any { path.endsWith(it) } ->
                WebResourceResponse("text/css", "utf-8", 200, "OK", corsHeaders, ByteArrayInputStream(ByteArray(0)))
            dest == "image" || accept.startsWith("image/") || IMG_EXTS.any { path.endsWith(it) } ->
                WebResourceResponse("image/gif", null, 200, "OK", corsHeaders, ByteArrayInputStream(TRANSPARENT_GIF))
            dest == "iframe" || dest == "frame" ->
                WebResourceResponse("text/html", "utf-8", 200, "OK", corsHeaders, ByteArrayInputStream(EMPTY_HTML_BYTES))
            else ->
                WebResourceResponse("text/plain", "utf-8", 200, "OK", corsHeaders, ByteArrayInputStream(ByteArray(0)))
        }
    }

    fun isHostBlocked(host: String?): Boolean =
        isHostBlockedInternal(host, isMasterEnabled, blockedDomains)

    internal fun isHostBlockedInternal(
        host: String?,
        masterEnabled: Boolean,
        domains: Set<String>
    ): Boolean {
        if (!masterEnabled || host.isNullOrBlank()) return false
        val cleanHost = host.lowercase().trim().removePrefix("www.")
        if (cleanHost.isEmpty()) return false
        if (isImmuneOrAuth(cleanHost)) return false

        var current: String? = cleanHost
        while (!current.isNullOrEmpty() && current.contains('.')) {
            if (isImmuneDomain(current)) break
            if (domains.contains(current)) return true
            val dotIdx = current.indexOf('.')
            current = if (dotIdx != -1 && dotIdx + 1 < current.length) {
                current.substring(dotIdx + 1)
            } else {
                null
            }
        }
        return false
    }

    private fun isImmuneOrAuth(cleanHost: String): Boolean {
        val h = cleanHost.lowercase().trim().removePrefix("www.")
        return isImmuneDomain(h) || h in ESSENTIAL_AUTH_HOSTS
    }

    fun isImmuneOrAuthHost(rawUrlOrHost: String?): Boolean {
        if (rawUrlOrHost.isNullOrBlank()) return false
        val host = parseHttpHostPath(rawUrlOrHost)?.first
            ?: rawUrlOrHost.lowercase().trim().removePrefix("www.")
        return host.isNotEmpty() && isImmuneOrAuth(host)
    }

    fun isImmuneDomain(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val clean = host.lowercase().trim().removePrefix("www.")
        if (IMMUNE_ROOT_DOMAINS.contains(clean)) return true
        if (SEARCH_SHOPPING_REGIONAL_REGEX.matches(clean)) return true
        return false
    }

    fun isValidDomainCandidate(candidate: String): Boolean {
        if (candidate.length !in 4..253) return false
        if (DOMAIN_REGEX.matches(candidate)) return true
        return IPV4_REGEX.matches(candidate) && candidate != "0.0.0.0" && candidate != "127.0.0.1"
    }

    internal fun parseFilterRules(text: String): List<String> =
        parseFilterList(text).domains

    internal fun parseFilterList(text: String): ParsedFilterList {
        val domains = ArrayList<String>()
        val pathRules = LinkedHashMap<String, MutableList<String>>()
        val cosmetic = LinkedHashSet<String>()
        var pathCount = 0

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isBlank() ||
                line.startsWith("!") ||
                line.startsWith("#") ||
                line.startsWith("[") ||
                line.startsWith("@@") ||
                line.startsWith("$") ||
                line.contains("#?#") ||
                line.contains("#@#") ||
                line.contains("#$#") ||
                line.contains("\$badfilter")
            ) {
                continue
            }

            // Generic cosmetic element-hiding rule: ##.ad-selector
            if (line.startsWith("##")) {
                if (cosmetic.size < MAX_COSMETIC_SELECTORS_PER_LIST) {
                    val selector = line.removePrefix("##").trim()
                    if (isSafeCosmeticSelector(selector)) {
                        cosmetic.add(selector)
                    }
                }
                continue
            }

            // Skip site-specific cosmetic rules in global CSS list to avoid false positives
            if (line.contains("##")) continue

            // Hosts file format: 127.0.0.1 domain or 0.0.0.0 domain
            if (line.startsWith("127.0.0.1") || line.startsWith("0.0.0.0")) {
                val parts = line.split(WHITESPACE_REGEX)
                if (parts.size >= 2) {
                    val candidate = parts[1].trim().lowercase().removePrefix("www.")
                    if (candidate != "localhost" &&
                        candidate != "broadcasthost" &&
                        candidate != "local" &&
                        isValidDomainCandidate(candidate) &&
                        !isImmuneDomain(candidate)
                    ) {
                        domains.add(candidate)
                    }
                }
                continue
            }

            // Adblock Plus format: ||domain.com^ or ||domain.com/path$options
            if (line.startsWith("||")) {
                val after = line.removePrefix("||")
                val caret = after.indexOf('^')
                val slash = after.indexOf('/')
                val dollar = after.indexOf('$')

                val hostEnd = listOf(caret, slash, dollar).filter { it >= 0 }.minOrNull() ?: after.length
                val candidate = after.substring(0, hostEnd).trim().lowercase().removePrefix("www.")
                if (!isValidDomainCandidate(candidate) || isImmuneDomain(candidate)) continue

                val afterHost = after.substring(hostEnd)
                val optPart = if (dollar >= 0) after.substring(dollar + 1).lowercase() else ""
                if (optPart.isNotEmpty() && isExcludedModifier(optPart)) continue

                // Whole-domain rule: ||domain.com^ or ||domain.com^$third-party
                val isWholeDomain = (caret == hostEnd && (afterHost == "^" || afterHost.startsWith("^$"))) ||
                    (afterHost.isEmpty())
                if (isWholeDomain) {
                    domains.add(candidate)
                    continue
                }

                // Domain + path rule: ||domain.com/ads/banner.js
                if (slash == hostEnd && pathCount < MAX_PATH_RULES_PER_LIST) {
                    val rawPath = after.substring(slash, if (dollar >= 0) dollar else after.length)
                        .trim().lowercase().trimEnd('^')
                    // Skip wildcard-heavy or overly short paths to prevent overblocking
                    if (rawPath.length >= 5 && !rawPath.contains('*') && !rawPath.contains('?') && rawPath != "/") {
                        val list = pathRules.getOrPut(candidate) { ArrayList() }
                        if (list.size < 40 && rawPath !in list) {
                            list.add(rawPath)
                            pathCount++
                        }
                    }
                }
                continue
            }

            // Plain domain entry
            val candidate = line.lowercase().removePrefix("www.")
            if (isValidDomainCandidate(candidate) && !isImmuneDomain(candidate)) {
                domains.add(candidate)
            }
        }
        return ParsedFilterList(
            domains = domains.distinct(),
            domainPathRules = pathRules,
            cosmeticSelectors = cosmetic.toList()
        )
    }

    private fun isExcludedModifier(optString: String): Boolean {
        val options = optString.split(",")
        return options.any { opt ->
            opt.startsWith("domain=") ||
                opt.startsWith("from=") ||
                opt.startsWith("removeparam") ||
                opt.startsWith("csp") ||
                opt.startsWith("redirect") ||
                opt.startsWith("replace") ||
                opt.startsWith("header") ||
                opt == "badfilter" ||
                opt == "generichide" ||
                opt == "ghide" ||
                opt == "document" ||
                opt == "doc"
        }
    }

    private fun isSafeCosmeticSelector(selector: String): Boolean {
        if (selector.length !in 4..120) return false
        if (selector.contains(":has(") || selector.contains(":xpath(") || selector.contains("+js(")) return false
        if (selector.contains('{') || selector.contains('}') || selector.contains('<')) return false
        val lower = selector.lowercase()
        // Never globally hide common anti-adblock bait class/id names
        if (BAIT_SELECTOR_TOKENS.any { lower.contains(it) }) return false
        return true
    }

    private fun buildCosmeticCss(selectors: List<String>): String {
        val merged = selectors.ifEmpty { BASE_COSMETIC_SELECTORS }
        return merged.chunked(80).joinToString("\n") { chunk ->
            chunk.joinToString(",") +
                "{display:none!important;visibility:hidden!important;opacity:0!important;height:0!important;max-height:0!important;min-height:0!important;overflow:hidden!important;pointer-events:none!important;}"
        }
    }

    fun getCosmeticAdBlockCss(): String =
        if (!isMasterEnabled) "" else cachedCosmeticCss

    /**
     * Document-start fallback script used ONLY when `libfluxget_adblock.so` (`adblock-rust`)
     * is not loaded yet. When `adblock-rust` is active, `quiver_guard_cosmetic.js` handles
     * site-specific CSS, procedural filters (`:has`, `:has-text`, `:style`), scriptlets, and
     * WebSocket blocking cleanly without monkey-patching `window.open` or DOM prototypes.
     */
    fun getDocumentStartJs(): String {
        if (isNativeEngineActive) return ""
        val existing = cachedDocumentStartJs
        if (existing.isNotEmpty()) return existing
        val built = buildDocumentStartJs(cachedCosmeticCss)
        cachedDocumentStartJs = built
        return built
    }

    fun getStealthDefuserJs(): String = getDocumentStartJs()

    fun getPageInjectionJs(): String = if (!isMasterEnabled) "" else getDocumentStartJs()

    private fun buildDocumentStartJs(cssText: String): String {
        val cssJson = JSONObject.quote(cssText)
        return """
            (function() {
                if (window.__fgFallbackCosmetic) return;
                window.__fgFallbackCosmetic = true;
                var cssText = $cssJson;
                function injectCss() {
                    try {
                        if (!cssText || document.getElementById('__fg_adblock_css')) return;
                        var root = document.head || document.documentElement;
                        if (!root) return;
                        var st = document.createElement('style');
                        st.id = '__fg_adblock_css';
                        st.textContent = cssText;
                        root.appendChild(st);
                    } catch (e) {}
                }
                injectCss();
                if (document.readyState === 'loading') {
                    document.addEventListener('DOMContentLoaded', injectCss, { once: true });
                }
            })();
        """.trimIndent()
    }

    fun trimBlockedDomains() {
        blockedDomains.clear()
        domainPathRules.clear()
        Log.i(TAG, "trimBlockedDomains: in-memory sets cleared")
    }

    fun shutdown() {
        val current = prefs
        if (current != null) {
            current.edit().putLong(KEY_TOTAL_BLOCKED, blockedCounter.get()).apply()
        }
        synchronized(nativeLock) {
            val h = nativeHandle
            nativeHandle = 0L
            if (h != 0L && AdBlockNative.isAvailable) {
                AdBlockNative.nativeDestroy(h)
            }
        }
        scope.cancel()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    }

    private fun loadProviders(sp: SharedPreferences) {
        val savedJson = sp.getString(KEY_PROVIDERS_JSON, null)
        val list = mutableListOf<AdBlockProvider>()

        if (savedJson.isNullOrEmpty()) {
            list.addAll(PRESET_PROVIDERS)
        } else {
            try {
                val array = JSONArray(savedJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.getString("id")
                    // Migrate old Omni label for filter 14 seamlessly
                    val mappedId = if (id == "adguard_anti_adblock") "adguard_annoyances" else id
                    val preset = PRESET_PROVIDERS.find { it.id == mappedId }
                    list.add(
                        AdBlockProvider(
                            id = mappedId,
                            name = preset?.name ?: obj.getString("name"),
                            url = preset?.url ?: obj.getString("url"),
                            isPreset = obj.optBoolean("isPreset", false),
                            isEnabled = obj.optBoolean("isEnabled", true),
                            ruleCount = obj.optInt("ruleCount", 0),
                            lastUpdated = obj.optLong("lastUpdated", 0L)
                        )
                    )
                }
                for (preset in PRESET_PROVIDERS) {
                    if (list.none { it.id == preset.id }) {
                        list.add(preset)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error parsing saved providers, falling back to presets", e)
                list.addAll(PRESET_PROVIDERS)
            }
        }
        _providers.value = list.distinctBy { it.id }
        saveProviders()
    }

    private fun saveProviders() {
        val sp = prefs ?: return
        try {
            val array = JSONArray()
            for (p in _providers.value) {
                array.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("url", p.url)
                        put("isPreset", p.isPreset)
                        put("isEnabled", p.isEnabled)
                        put("ruleCount", p.ruleCount)
                        put("lastUpdated", p.lastUpdated)
                    }
                )
            }
            sp.edit().putString(KEY_PROVIDERS_JSON, array.toString()).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving providers", e)
        }
    }

    private fun syncProviderInternal(ctx: Context, p: AdBlockProvider): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            Log.i(TAG, "Fetching filter list for ${p.name}: ${p.url}")
            connection = (URL(p.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 FluxGetAdBlock")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "HTTP $code while syncing ${p.name}")
                return false
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            if (text.isBlank()) {
                return false
            }

            // Persist the complete unstripped filter list for Brave's adblock-rust engine
            // (retains $domain=, $third-party, $popup, @@ exceptions, site-specific ##, :has(), +js()).
            val rawFile = File(ctx.cacheDir, "adblock_raw_${p.id}.txt")
            val rawTmp = File(ctx.cacheDir, "adblock_raw_${p.id}.txt.tmp")
            rawTmp.writeText(text)
            if (!rawTmp.renameTo(rawFile)) {
                rawFile.writeText(text)
                rawTmp.delete()
            }

            val parsed = parseFilterList(text)
            val totalRules = if (AdBlockNative.isAvailable) {
                text.lineSequence().count { line ->
                    val t = line.trim()
                    t.isNotEmpty() && !t.startsWith("!") && !t.startsWith("[")
                }
            } else {
                parsed.domains.size + parsed.domainPathRules.values.sumOf { it.size } + parsed.cosmeticSelectors.size
            }

            File(ctx.cacheDir, "adblock_${p.id}.txt").writeText(parsed.domains.joinToString("\n"))

            val pathLines = buildList {
                parsed.domainPathRules.forEach { (host, paths) ->
                    paths.forEach { add("$host|$it") }
                }
            }
            File(ctx.cacheDir, "adblock_paths_${p.id}.txt").writeText(pathLines.joinToString("\n"))

            File(ctx.cacheDir, "adblock_css_${p.id}.txt").writeText(parsed.cosmeticSelectors.joinToString("\n"))
            _providers.value = _providers.value.map {
                if (it.id == p.id) {
                    it.copy(ruleCount = totalRules, lastUpdated = System.currentTimeMillis())
                } else {
                    it
                }
            }
            saveProviders()
            Log.i(TAG, "Synced ${p.name}: ${parsed.domains.size} domains, ${pathLines.size} path rules, ${parsed.cosmeticSelectors.size} cosmetic")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync provider ${p.name}", e)
            false
        } finally {
            connection?.disconnect()
        }
    }

    private fun reloadRulesFromCache(ctx: Context, allowAutoSync: Boolean = true) {
        val newDomains = mutableSetOf<String>()
        val newPaths = HashMap<String, MutableList<String>>()
        val newCosmetic = LinkedHashSet<String>(BASE_COSMETIC_SELECTORS)

        for (p in _providers.value) {
            if (!p.isEnabled) continue
            val domainFile = File(ctx.cacheDir, "adblock_${p.id}.txt")
            if (domainFile.exists()) {
                runCatching {
                    domainFile.forEachLine { line ->
                        val trimmed = line.trim().lowercase()
                        if (trimmed.isNotEmpty() && !isImmuneDomain(trimmed)) newDomains.add(trimmed)
                    }
                }
            }
            val pathFile = File(ctx.cacheDir, "adblock_paths_${p.id}.txt")
            if (pathFile.exists()) {
                runCatching {
                    pathFile.forEachLine { line ->
                        val sep = line.indexOf('|')
                        if (sep <= 0 || sep >= line.length - 1) return@forEachLine
                        val host = line.substring(0, sep).trim().lowercase()
                        val path = line.substring(sep + 1).trim().lowercase()
                        if (host.isNotEmpty() && path.isNotEmpty() && !isImmuneDomain(host)) {
                            val list = newPaths.getOrPut(host) { ArrayList() }
                            if (path !in list) list.add(path)
                        }
                    }
                }
            }
            val cssFile = File(ctx.cacheDir, "adblock_css_${p.id}.txt")
            if (cssFile.exists() && newCosmetic.size < MAX_TOTAL_COSMETIC_SELECTORS) {
                runCatching {
                    cssFile.forEachLine { line ->
                        if (newCosmetic.size >= MAX_TOTAL_COSMETIC_SELECTORS) return@forEachLine
                        val sel = line.trim()
                        if (isSafeCosmeticSelector(sel)) newCosmetic.add(sel)
                    }
                }
            }
        }

        // Always keep offline seed domains active alongside synced lists
        loadSeedDomainsFromAssets(ctx, newDomains)

        blockedDomains.clear()
        blockedDomains.addAll(newDomains)

        domainPathRules.clear()
        newPaths.forEach { (host, list) -> domainPathRules[host] = list }

        val mergedCss = newCosmetic.toList()
        cachedCosmeticSelectors = mergedCss
        cachedCosmeticCss = buildCosmeticCss(mergedCss)

        reloadNativeEngine(ctx)

        cachedDocumentStartJs = if (isNativeEngineActive) "" else buildDocumentStartJs(cachedCosmeticCss)

        Log.i(
            TAG,
            "Active rules (native=${isNativeEngineActive}): ${blockedDomains.size} fallback domains, ${mergedCss.size} fallback cosmetic selectors"
        )

        if (allowAutoSync && isMasterEnabled) {
            syncAllProviders(onlyStale = true)
        }
    }

    private fun ensureBundledResourcesCopied(ctx: Context): String {
        val outFile = File(ctx.cacheDir, RESOURCES_JSON_NAME)
        val assetLength = runCatching {
            ctx.assets.openFd(RESOURCES_JSON_NAME).use { it.length }
        }.getOrDefault(-1L)
        val needsCopy = !outFile.exists() ||
            outFile.length() == 0L ||
            (assetLength > 0L && outFile.length() != assetLength)
        if (needsCopy) {
            runCatching {
                val tmpFile = File(ctx.cacheDir, "$RESOURCES_JSON_NAME.tmp")
                ctx.assets.open(RESOURCES_JSON_NAME).use { input ->
                    tmpFile.outputStream().use { output -> input.copyTo(output) }
                }
                if (tmpFile.length() > 0L) {
                    tmpFile.renameTo(outFile)
                } else {
                    tmpFile.delete()
                }
            }
        }
        return if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else ""
    }

    private fun prepareSeedAbpFile(ctx: Context): File? {
        val outFile = File(ctx.cacheDir, SEED_ABP_NAME)
        val seedDomains = LinkedHashSet<String>()
        loadSeedDomainsFromAssets(ctx, seedDomains)
        if (seedDomains.isEmpty()) return null
        val content = seedDomains.joinToString("\n") { "||$it^" }
        return runCatching {
            if (!outFile.exists() || outFile.readText() != content) {
                outFile.writeText(content)
            }
            outFile
        }.getOrNull()
    }

    private fun reloadNativeEngine(ctx: Context) {
        if (!AdBlockNative.isAvailable) return
        val resourcesPath = ensureBundledResourcesCopied(ctx)
        val binFile = File(ctx.cacheDir, ENGINE_BIN_NAME)
        val listFiles = ArrayList<File>()

        prepareSeedAbpFile(ctx)?.let { listFiles.add(it) }
        for (p in _providers.value) {
            if (!p.isEnabled) continue
            val rawFile = File(ctx.cacheDir, "adblock_raw_${p.id}.txt")
            if (rawFile.exists() && rawFile.length() > 0L) {
                listFiles.add(rawFile)
            }
        }

        val fingerprint = buildString {
            append("res:").append(File(resourcesPath).takeIf { resourcesPath.isNotEmpty() && it.exists() }?.length() ?: 0L)
            for (f in listFiles) {
                append('|').append(f.name).append(':').append(f.length()).append(':').append(f.lastModified())
            }
        }
        val listPaths = listFiles.map { it.absolutePath }.toTypedArray()

        synchronized(nativeLock) {
            val savedFingerprint = prefs?.getString(KEY_NATIVE_FINGERPRINT, null)
            if (nativeHandle == 0L && binFile.exists() && binFile.length() > 0L && savedFingerprint == fingerprint) {
                val loaded = AdBlockNative.nativeLoadSerialized(binFile.absolutePath, resourcesPath)
                if (loaded != 0L) {
                    nativeHandle = loaded
                    Log.i(TAG, "Loaded cached adblock-rust engine (${binFile.length()} bytes)")
                    return
                }
            }
            if (nativeHandle != 0L && savedFingerprint == fingerprint) {
                return
            }

            if (nativeHandle == 0L) {
                val created = AdBlockNative.nativeBuildAndSave(listPaths, resourcesPath, binFile.absolutePath)
                if (created != 0L) {
                    nativeHandle = created
                    prefs?.edit()?.putString(KEY_NATIVE_FINGERPRINT, fingerprint)?.apply()
                    Log.i(TAG, "Built adblock-rust engine from ${listPaths.size} filter lists")
                }
            } else {
                val ok = AdBlockNative.nativeReplaceFromFiles(nativeHandle, listPaths, resourcesPath, binFile.absolutePath)
                if (ok) {
                    prefs?.edit()?.putString(KEY_NATIVE_FINGERPRINT, fingerprint)?.apply()
                    Log.i(TAG, "Swapped adblock-rust engine from ${listPaths.size} filter lists")
                }
            }
        }
    }

    private fun loadSeedDomainsFromAssets(ctx: Context, outSet: MutableSet<String>) {
        try {
            ctx.assets.open("adblock_seed.txt").bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val trimmed = line.trim().lowercase()
                    if (trimmed.isNotEmpty() &&
                        !trimmed.startsWith("#") &&
                        !trimmed.startsWith("!") &&
                        !isImmuneDomain(trimmed)
                    ) {
                        outSet.add(trimmed)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load seed domains from assets", e)
        }
    }
}
