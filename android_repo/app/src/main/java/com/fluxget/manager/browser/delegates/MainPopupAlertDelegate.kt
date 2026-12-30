package com.fluxget.manager.browser.delegates

import com.fluxget.manager.R
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.browser.adblock.AdBlockManager
import com.fluxget.manager.browser.dialogs.PopupAlertRequest
import com.fluxget.manager.browser.webview.FluxGetWebViewClient
import com.fluxget.manager.ui.showFluxGetDestinationSnackbar
import android.net.Uri

private const val DOUBLE_FIRE_POPUP_DROP_MS = 1_500L
private const val POPUP_BURST_GUARD_WINDOW_MS = 1_500L
private const val FOLLOWUP_POPUP_GUARD_WINDOW_MS = 90_000L

internal fun MainActivity.showPopupAlertDialog(
    newUrl: String,
    isIncognito: Boolean,
    sourceTabId: String? = null,
    isUserGesture: Boolean = false,
    anchorHitUrl: String? = null
) {
    if (uiState.isFullscreen && !isUserGesture) return
    val sourceTab = tabManager.find(sourceTabId) ?: tabManager.activeTab
    val sourceUrl = sourceTab?.webView?.url

    // Block known ad/popunder targets via adblock-rust $popup rules (with fallback when native is absent)
    if (AdBlockManager.shouldBlockPopup(applicationContext, sourceUrl, newUrl)) {
        return
    }

    val sameOrigin = isSameOrigin(sourceUrl, newUrl)
    val sameBaseAsSource = AdBlockManager.isSameBaseSite(sourceUrl, newUrl)
    val matchesAnchorHit = isUserGesture && AdBlockManager.isSameBaseSite(anchorHitUrl, newUrl)

    val sourceHost = sourceUrl
        ?.let { Uri.parse(it).host?.takeIf { h -> h.isNotEmpty() } ?: it }
        ?: getString(R.string.popup_alert_source_unknown)

    val onAllow: () -> Unit = {
        val uri = Uri.parse(newUrl)
        val scheme = uri.scheme?.lowercase()
        val activeWebView = tabManager.activeTab?.webView
        val client = activeWebView?.webViewClient as? FluxGetWebViewClient
        if ((scheme == "http" || scheme == "https") && !isUserGesture && !sameOrigin) {
            if (client == null || !client.tryOpenInApp(activeWebView, uri)) {
                openNewTab(isIncognito = isIncognito, url = newUrl, openerTabId = sourceTabId)
            }
        } else {
            openNewTab(isIncognito = isIncognito, url = newUrl, openerTabId = sourceTabId)
        }
    }

    // Immune/auth destinations (OAuth, payment, captcha) always open immediately.
    if (isUserGesture && AdBlockManager.isImmuneOrAuthHost(newUrl)) {
        onAllow()
        return
    }

    // Multi-layer popunder protection (100% native, invisible to JS anti-adblock probes):
    // If this page recently triggered a blocked popup/redirect OR fired a concurrent burst of
    // multiple windows, guard cross-origin follow-up popups — including transparent <a target="_blank">
    // click-trap overlays that pass hitTestResult.
    // - Same-tap non-anchor JS double-fire (< 1.5s after block): drop silently.
    // - Cross-origin overlay / later follow-up / concurrent burst: hold behind a compact snackbar
    //   so legitimate download links (e.g. file hosts) remain one tap away without hijacking the screen.
    if (isUserGesture) {
        val msSinceBlocked = AdBlockManager.msSinceLastBlockedPopup(sourceUrl)
        val msSinceBurst = AdBlockManager.msSinceLastPopupBurst(sourceUrl)
        val inBlockedFollowupWindow = msSinceBlocked != null && msSinceBlocked <= FOLLOWUP_POPUP_GUARD_WINDOW_MS
        val inBurstWindow = msSinceBurst != null && msSinceBurst <= POPUP_BURST_GUARD_WINDOW_MS

        if (!sameBaseAsSource && (inBlockedFollowupWindow || inBurstWindow)) {
            if (!matchesAnchorHit && msSinceBlocked != null && msSinceBlocked < DOUBLE_FIRE_POPUP_DROP_MS) {
                return
            }
            uiState.popupAlertRequest = null
            showFluxGetDestinationSnackbar(
                message = getString(R.string.popup_alert_snackbar_message, sourceHost),
                destination = newUrl,
                actionLabel = getString(R.string.popup_alert_snackbar_action),
                onAction = onAllow
            )
            return
        }
        onAllow()
        return
    }

    if (prefs.getString("popup_alert_style", "dialog") == "snackbar") {
        uiState.popupAlertRequest = null
        showFluxGetDestinationSnackbar(
            message = getString(R.string.popup_alert_snackbar_message, sourceHost),
            destination = newUrl,
            actionLabel = getString(R.string.popup_alert_snackbar_action),
            onAction = onAllow
        )
        return
    }

    uiState.popupAlertRequest = PopupAlertRequest(
        sourceHost = sourceHost,
        newUrl = newUrl,
        onAllow = onAllow
    )
}

private fun isSameOrigin(sourceUrl: String?, targetUrl: String): Boolean {
    val source = sourceUrl?.let { Uri.parse(it) } ?: return false
    val target = Uri.parse(targetUrl)
    val sourceScheme = source.scheme?.lowercase() ?: return false
    val targetScheme = target.scheme?.lowercase() ?: return false
    if (sourceScheme != targetScheme || (sourceScheme != "http" && sourceScheme != "https")) return false
    val sourceHost = source.host?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
    val targetHost = target.host?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
    return sourceHost == targetHost && effectivePort(source, sourceScheme) == effectivePort(target, targetScheme)
}

private fun effectivePort(uri: Uri, scheme: String): Int =
    uri.port.takeIf { it != -1 } ?: if (scheme == "https") 443 else 80
