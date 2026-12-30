package com.fluxget.manager.browser.delegates

import android.os.Handler
import android.os.Looper
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.browser.webview.loadJsAsset
import com.fluxget.manager.grabber.GrabberActivity
import com.fluxget.manager.grabber.GrabberLinkParser
import org.json.JSONTokener
import java.util.concurrent.atomic.AtomicBoolean

private const val GRABBER_SNAPSHOT_TIMEOUT_MS = 5000L

internal fun MainActivity.openGrabber() {
    val tab = tabManager.activeTab ?: return
    val webView = tab.webView
    val pageUrl = webView.url.orEmpty()
    val title = tab.title
    val isIncognito = tab.isIncognito
    val profileId = tab.profileId
    val userAgent = webView.settings.userAgentString
    val launched = AtomicBoolean(false)
    val handler = Handler(Looper.getMainLooper())

    fun launch(raw: String?) {
        if (!launched.compareAndSet(false, true)) return
        handler.removeCallbacksAndMessages(null)
        GrabberActivity.launch(
            context = this,
            url = pageUrl,
            title = title,
            isIncognito = isIncognito,
            userAgent = userAgent,
            profileId = profileId,
            snapshot = GrabberLinkParser.parseSnapshot(raw)
        )
    }

    handler.postDelayed({ launch(null) }, GRABBER_SNAPSHOT_TIMEOUT_MS)
    webView.evaluateJavascript(loadJsAsset("grabber_scan.js")) { result ->
        val raw = runCatching { JSONTokener(result.orEmpty()).nextValue() as? String }.getOrNull()
        launch(raw)
    }
}
