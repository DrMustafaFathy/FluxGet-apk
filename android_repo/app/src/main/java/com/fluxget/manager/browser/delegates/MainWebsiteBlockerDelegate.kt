package com.fluxget.manager.browser.delegates

import com.fluxget.manager.blocker.blockedpage.WebsiteBlockedRequest
import com.fluxget.manager.blocker.WebsiteBlocker
import com.fluxget.manager.blocker.takeWebsiteBlockerListsChangedNotice
import com.fluxget.manager.browser.MainActivity

internal fun MainActivity.initializeWebsiteBlockerEngine() {
    WebsiteBlocker(this).upgradeStorage()
    WebsiteBlocker.activate(this)
    if (!isWebApp && uiState.confirmDialogConfig == null) {
        uiState.confirmDialogConfig = takeWebsiteBlockerListsChangedNotice()
    }
}

internal fun MainActivity.onWebsiteBlocked(blockedUrl: String, previousUrl: String, tabId: String) {
    if (tabManager.activeTab?.id != tabId) return
    uiState.websiteBlockedRequest = WebsiteBlockedRequest(
        blockedUrl = blockedUrl,
        previousUrl = previousUrl,
        tabId = tabId
    )
}

internal fun MainActivity.dismissWebsiteBlockedOverlay() {
    val request = uiState.websiteBlockedRequest ?: return
    uiState.websiteBlockedRequest = null
    val tab = tabManager.tabs.find { it.id == request.tabId } ?: return
    if (tab.webView.canGoBack()) {
        tab.webView.goBack()
    } else {
        tab.webView.loadUrl(getHomepageUrl(tab.isIncognito))
    }
}
