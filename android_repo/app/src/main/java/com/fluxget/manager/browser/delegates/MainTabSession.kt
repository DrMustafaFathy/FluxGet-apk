package com.fluxget.manager.browser.delegates

import com.fluxget.manager.browser.BrowserHosts
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.downloads.ytdlp.YtDlpPrefetchManager
import com.fluxget.manager.mediacapture.MediaCaptureStore
import com.fluxget.manager.profiles.ProfileRepository
import com.fluxget.manager.profiles.ProfileWiper
import com.fluxget.manager.profiles.WebProfiles
import com.fluxget.manager.tabs.BrowserTab
import com.fluxget.manager.tabs.TabThumbnailCache
import com.fluxget.manager.ui.FaviconCache

internal fun MainActivity.activateTab(index: Int): Boolean {
    if (index !in tabManager.tabs.indices) return false
    tabManager.switchTo(index)
    attachActiveWebView()
    tabManager.activeTab?.let { active ->
        YtDlpPrefetchManager.onActiveTabChanged(this, active.id, active.url, buildUserAgent())
    }
    return true
}

internal fun MainActivity.activateTab(tabId: String): Boolean = activateTab(tabManager.indexOf(tabId))

internal fun MainActivity.discardTab(tab: BrowserTab) = discardTabs(listOf(tab))

internal fun MainActivity.discardTabs(tabs: List<BrowserTab>) {
    val releasedProfiles = LinkedHashSet<String>()
    var hadIncognito = false
    tabs.forEach { tab ->
        val index = tabManager.indexOf(tab.id)
        if (index == -1) return@forEach
        if (tab.isIncognito) hadIncognito = true
        removeDesktopScript(tab)
        uiState.megaOffers.remove(tab.id)
        MediaCaptureStore.removeTab(tab.id)
        YtDlpPrefetchManager.removeTab(tab.id)
        TabThumbnailCache.evict(this, tab.id)
        if (!tab.isIncognito) {
            FaviconCache.evict(this, tab.url)
            releasedProfiles.add(tab.profileId)
        }
        tabManager.closeTab(index)
    }
    releasedProfiles.forEach { wipeTemporaryIfUnused(it) }
    if (hadIncognito && tabManager.tabs.none { it.isIncognito }) {
        WebProfiles.clearIncognito()
    }
}

private fun MainActivity.wipeTemporaryIfUnused(profileId: String) {
    if (profileId == WebProfiles.DEFAULT_ID) return
    if (BrowserHosts.usesProfile(profileId)) return
    if (ProfileRepository.get(this, profileId)?.temporary != true) return
    ProfileWiper.eraseData(this, profileId, keepDownloads = false)
}
