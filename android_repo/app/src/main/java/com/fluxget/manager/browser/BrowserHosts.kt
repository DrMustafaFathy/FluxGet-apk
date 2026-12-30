package com.fluxget.manager.browser

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.Lifecycle
import com.fluxget.manager.browser.delegates.applyDataSaverSettings
import com.fluxget.manager.browser.delegates.onBackgroundPlaybackCommand
import com.fluxget.manager.browser.delegates.onNetworkChanged
import com.fluxget.manager.browser.delegates.onTranslationOffered
import com.fluxget.manager.browser.media.BackgroundPlayback
import com.fluxget.manager.browser.network.NetworkSwitchMonitor
import com.fluxget.manager.browser.webview.FluxGetWebView
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.settings.datasaver.DataSaverMode
import com.fluxget.manager.translation.FluxGetTranslations
import java.util.concurrent.CopyOnWriteArrayList

internal object BrowserHosts {

    private const val BROWSER_IDLE_FINISH_MS = 5L * 60L * 1000L

    private val hosts = CopyOnWriteArrayList<MainActivity>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var idleFinishRunnable: Runnable? = null

    fun register(host: MainActivity) {
        hosts.remove(host)
        hosts.add(host)
        if (hosts.size == 1) attachHooks()
    }

    fun bringToFront(host: MainActivity) {
        if (hosts.remove(host)) hosts.add(host)
    }

    fun unregister(host: MainActivity) {
        if (hosts.remove(host) && hosts.isEmpty()) detachHooks()
    }

    fun scheduleIdleRelease() {
        cancelIdleRelease()
        val runnable = Runnable {
            idleFinishRunnable = null
            hosts.filter { !it.isWebApp && !it.isFinishing && !it.isDestroyed }
                .forEach { host ->
                    val isVisible = host.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    if (!isVisible && !host.isInPictureInPictureMode && !host.shouldStayAliveInBackground()) {
                        host.releaseAfterIdle()
                    }
                }
        }
        idleFinishRunnable = runnable
        mainHandler.postDelayed(runnable, BROWSER_IDLE_FINISH_MS)
    }

    fun cancelIdleRelease() {
        idleFinishRunnable?.let(mainHandler::removeCallbacks)
        idleFinishRunnable = null
    }

    fun usesProfile(profileId: String): Boolean =
        hosts.any { host -> host.tabManager.tabs.any { !it.isIncognito && it.profileId == profileId } }

    fun hasWebApps(): Boolean = hosts.any { it.isWebApp }

    private fun hostOfTab(tabId: String): MainActivity? =
        hosts.firstOrNull { host -> host.tabManager.find(tabId) != null }

    private fun hostOf(view: FluxGetWebView): MainActivity? =
        hosts.firstOrNull { host -> host.tabManager.tabs.any { it.webView === view } }

    private fun attachHooks() {
        DataSaverMode.onActiveChanged = { hosts.forEach { it.applyDataSaverSettings() } }
        FluxGetDownloadManager.incognitoSource = {
            hosts.any { it.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && it.tabManager.activeTab?.isIncognito == true }
        }
        FluxGetTranslations.offerHandler = { view ->
            hostOf(view)?.let { host -> host.runOnUiThread { host.onTranslationOffered(view) } }
        }
        NetworkSwitchMonitor.listener = { change -> hosts.forEach { it.onNetworkChanged(change) } }
        BackgroundPlayback.commandHandler = { command ->
            val host = BackgroundPlayback.session.value?.tabId?.let(::hostOfTab)
            if (host == null) BackgroundPlayback.clear() else host.runOnUiThread { host.onBackgroundPlaybackCommand(command) }
        }
        BackgroundPlayback.contentIntentResolver = { tabId -> hostOfTab(tabId)?.tabIntent(tabId) }
    }

    private fun detachHooks() {
        cancelIdleRelease()
        DataSaverMode.onActiveChanged = null
        FluxGetDownloadManager.incognitoSource = null
        FluxGetTranslations.offerHandler = null
        NetworkSwitchMonitor.listener = null
        BackgroundPlayback.commandHandler = null
        BackgroundPlayback.contentIntentResolver = null
    }
}
