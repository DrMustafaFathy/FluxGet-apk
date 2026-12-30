package com.fluxget.manager.browser.adblock

import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import java.lang.ref.WeakReference
import java.util.UUID

/**
 * Bridge injected for `assets/JavaScript/quiver_guard_cosmetic.js`.
 *
 * Supplies Brave `adblock-rust` outputs per page:
 * - Site-specific CSS hiding selectors (`site.com##...`)
 * - Procedural actions (`:has()`, `:has-text()`, `:style()`, `:remove()`, `:upward()`, `:xpath()`)
 * - Scriptlet injection (`##+js(...)`) with CSP-safe `evaluateJavascript` fallback
 * - Generic class/ID hiding (`hiddenClassIdSelectors`) respecting `$generichide` and `#@#` exceptions
 * - WebSocket request blocking
 *
 * Each WebView receives a randomized interface name that is moved into a closure variable
 * and deleted from `window` at document start to prevent anti-adblock fingerprinting.
 */
class AdBlockCosmeticBridge(
    context: Context,
    webView: WebView
) {
    private val appContext: Context = context.applicationContext
    private val webViewRef: WeakReference<WebView> = WeakReference(webView)

    val interfaceName: String = "_fgq${UUID.randomUUID().toString().replace("-", "").take(12)}"
    private val runKey: String = "__fgk${UUID.randomUUID().toString().replace("-", "").take(10)}"

    @JavascriptInterface
    fun cosmetic(pageUrl: String?, topUrl: String?): String {
        if (!AdBlockManager.isMasterEnabled(appContext)) return ""
        val target = pageUrl?.takeIf { it.isNotBlank() } ?: return ""
        return AdBlockManager.getUrlCosmeticResourcesJson(appContext, target, topUrl)
    }

    @JavascriptInterface
    fun hiddenClassIdSelectors(
        classesJson: String?,
        idsJson: String?,
        exceptionsJson: String?
    ): String {
        if (!AdBlockManager.isMasterEnabled(appContext)) return "[]"
        return AdBlockManager.getHiddenClassIdSelectorsJson(
            appContext,
            classesJson ?: "[]",
            idsJson ?: "[]",
            exceptionsJson ?: "[]"
        )
    }

    @JavascriptInterface
    fun blockWebSocket(wsUrl: String?, sourceUrl: String?): Boolean {
        if (!AdBlockManager.isMasterEnabled(appContext)) return false
        val target = wsUrl?.takeIf { it.isNotBlank() } ?: return false
        return AdBlockManager.shouldBlockWebSocket(appContext, target, sourceUrl.orEmpty())
    }

    @JavascriptInterface
    fun scriptletFallback(pageUrl: String?) {
        if (!AdBlockManager.isMasterEnabled(appContext)) return
        val target = pageUrl?.takeIf { it.isNotBlank() } ?: return
        val script = AdBlockManager.getInjectedScriptForFallback(appContext, target)
        if (script.isEmpty()) return
        val wv = webViewRef.get() ?: return
        wv.post {
            try {
                wv.evaluateJavascript(script, null)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Wraps `quiver_guard_cosmetic.js` inside an isolated IIFE that pulls the randomized
     * bridge off `window`, deletes the global property for stealth, and runs the script.
     */
    fun buildDocumentStartScript(assetJs: String): String {
        return """
            (function(){
                var __qgKey='$runKey';
                var __b=window['$interfaceName'];
                if(!__b)return;
                try{delete window['$interfaceName'];}catch(e){}
                window.__qgBridge=__b;
                $assetJs
            })();
        """.trimIndent()
    }
}
