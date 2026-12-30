package com.fluxget.manager.browser.menu

import android.content.Intent
import android.widget.Toast
import com.fluxget.manager.R
import com.fluxget.manager.bookmarks.BookmarkManager
import com.fluxget.manager.bookmarks.BookmarksActivity
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.browser.adblock.AdBlockManager
import com.fluxget.manager.browser.delegates.applyAdBlockSettings
import com.fluxget.manager.browser.delegates.exitFluxGet
import com.fluxget.manager.browser.delegates.navGoBack
import com.fluxget.manager.browser.delegates.navGoForward
import com.fluxget.manager.browser.delegates.navGoHome
import com.fluxget.manager.browser.delegates.navRefreshOrStop
import com.fluxget.manager.browser.delegates.navToggleBookmark
import com.fluxget.manager.browser.delegates.openCreateFavorite
import com.fluxget.manager.browser.delegates.openGrabber
import com.fluxget.manager.browser.delegates.openNewTab
import com.fluxget.manager.browser.delegates.openTranslatePage
import com.fluxget.manager.browser.delegates.openTranslationSettings
import com.fluxget.manager.browser.delegates.reloadActiveTabWithHeaders
import com.fluxget.manager.browser.delegates.toggleDesktopMode
import com.fluxget.manager.browser.delegates.toggleTabMute
import com.fluxget.manager.browser.find.openFind
import com.fluxget.manager.browser.home.isFluxGetHomeUrl
import com.fluxget.manager.browser.toolbar.ToolbarPrefs
import com.fluxget.manager.downloads.DownloadStatus
import com.fluxget.manager.downloads.DownloadsActivity
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.history.HistoryActivity
import com.fluxget.manager.profiles.ProfilesActivity
import com.fluxget.manager.settings.SettingsActivity
import com.fluxget.manager.settings.desktopmode.DesktopModeActivity
import com.fluxget.manager.util.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class BrowserMenuPageState(
    val isBookmarked: Boolean
)

internal data class BrowserMenuSnapshot(
    val url: String,
    val isWebPage: Boolean,
    val showNavRow: Boolean,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val page: BrowserMenuPageState,
    val isLoading: Boolean,
    val isDesktopMode: Boolean,
    val pendingDownloadCount: Long,
    val isAdBlockerEnabled: Boolean = true,
    val canToggleTabMute: Boolean,
    val isTabMuted: Boolean,
    val canTranslatePage: Boolean,
    val isPageTranslated: Boolean,
    val layout: BrowserMenuLayout
)

internal class BrowserMenuActions(
    val onGoBack: () -> Unit = {},
    val onGoForward: () -> Unit = {},
    val onHome: () -> Unit = {},
    val onRefreshOrStop: () -> Unit = {},
    val onToggleBookmark: () -> Unit = {},
    val onNewTab: () -> Unit = {},
    val onIncognito: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onDownloads: () -> Unit = {},
    val onOpenDownloadSettings: () -> Unit = {},
    val onGrabber: () -> Unit = {},
    val onBookmarks: () -> Unit = {},
    val onHistory: () -> Unit = {},
    val onDesktopMode: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onFindInPage: () -> Unit = {},
    val onOpenDesktopModeSettings: () -> Unit = {},
    val onToggleTabMute: () -> Unit = {},
    val onAdBlocker: () -> Unit = {},
    val onTranslate: () -> Unit = {},
    val onOpenTranslationSettings: () -> Unit = {},
    val onCreateFavorite: () -> Unit = {},
    val onAppTheme: () -> Unit = {},
    val onExit: () -> Unit = {}
)

internal fun MainActivity.buildMenuSnapshot(): BrowserMenuSnapshot {
    val tab = tabManager.activeTab
    val wv = tab?.webView
    val currentUrl = wv?.url ?: ""
    val isHttp = currentUrl.startsWith("http://") || currentUrl.startsWith("https://")

    return BrowserMenuSnapshot(
        url = currentUrl,
        isWebPage = isHttp && !isFluxGetHomeUrl(currentUrl),
        showNavRow = true,
        canGoBack = wv?.canGoBack() == true || tab?.restoredBackStack?.isNotEmpty() == true,
        canGoForward = wv?.canGoForward() == true || tab?.restoredForwardStack?.isNotEmpty() == true,
        page = BrowserMenuPageState(
            isBookmarked = currentUrl.isNotEmpty() && uiState.hasActiveUrl && uiState.isBookmarked
        ),
        isLoading = uiState.isPageLoading,
        isDesktopMode = desktopMode.enabled,
        pendingDownloadCount = FluxGetDownloadManager.downloadsFlow.value
            .count { it.status in DownloadStatus.RUNNING_OR_QUEUED }.toLong(),
        isAdBlockerEnabled = AdBlockManager.isMasterEnabled(this),
        canToggleTabMute = wv?.audioState?.let { it.audible || it.muted } == true,
        isTabMuted = wv?.audioState?.muted == true,
        canTranslatePage = isHttp,
        isPageTranslated = wv?.translator?.state?.value?.isRequested == true,
        layout = BrowserMenuCustomizationStore.readLayout(prefs)
    )
}

internal suspend fun MainActivity.loadMenuPageState(url: String): BrowserMenuPageState {
    val appContext = applicationContext
    return withContext(Dispatchers.IO) {
        BrowserMenuPageState(
            isBookmarked = url.isNotEmpty() && runCatching { BookmarkManager.isBookmarked(appContext, url) }.getOrDefault(false)
        )
    }
}

internal fun MainActivity.buildMenuActions(dismiss: () -> Unit): BrowserMenuActions = BrowserMenuActions(
    onGoBack = { dismiss(); navGoBack() },
    onGoForward = { dismiss(); navGoForward() },
    onHome = { dismiss(); navGoHome() },
    onRefreshOrStop = { dismiss(); navRefreshOrStop() },
    onToggleBookmark = { dismiss(); navToggleBookmark() },
    onNewTab = { dismiss(); openNewTab(false) },
    onIncognito = { dismiss(); openNewTab(true) },
    onShare = { dismiss(); onMenuShare() },
    onDownloads = { dismiss(); onMenuDownloads() },
    onOpenDownloadSettings = { dismiss(); openSettingsPage("download_settings") },
    onGrabber = { dismiss(); openGrabber() },
    onBookmarks = { dismiss(); onMenuBookmarks() },
    onHistory = { dismiss(); onMenuHistory() },
    onDesktopMode = { dismiss(); toggleDesktopMode() },
    onSettings = { dismiss(); onMenuSettings() },
    onFindInPage = { dismiss(); openFind() },
    onOpenDesktopModeSettings = { dismiss(); startActivity(Intent(this, DesktopModeActivity::class.java)) },
    onToggleTabMute = { dismiss(); tabManager.activeTab?.let { toggleTabMute(it.id) } },
    onAdBlocker = { dismiss(); toggleAdBlocker() },
    onTranslate = { dismiss(); openTranslatePage() },
    onOpenTranslationSettings = { dismiss(); openTranslationSettings() },
    onCreateFavorite = { dismiss(); openCreateFavorite() },
    onAppTheme = { dismiss(); uiState.themeDialogOpen = true },
    onExit = { dismiss(); exitFluxGet() }
)

internal fun MainActivity.onMenuOpenProfiles() { startActivity(Intent(this, ProfilesActivity::class.java)) }

internal fun MainActivity.onMenuDownloads() {
    startActivity(
        Intent(this, DownloadsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
    )
}

internal fun MainActivity.onMenuBookmarks() { startActivity(Intent(this, BookmarksActivity::class.java)) }
internal fun MainActivity.onMenuHistory() { startActivity(Intent(this, HistoryActivity::class.java)) }
internal fun MainActivity.onMenuSettings() { startActivity(Intent(this, SettingsActivity::class.java)) }

internal fun MainActivity.onMenuShare() {
    val shareUrl = tabManager.activeTab?.webView?.url
    if (isFluxGetHomeUrl(shareUrl)) return
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareUrl)
    }
    startActivity(Intent.createChooser(i, getString(R.string.share_url)))
}

private fun MainActivity.openSettingsPage(page: String) {
    startActivity(Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, page))
}

private fun MainActivity.toggleAdBlocker() {
    val enabled = AdBlockManager.toggleMasterEnabled(this)
    applyAdBlockSettings()
    Toast.makeText(
        this,
        if (enabled) R.string.ad_blocker_enabled_toast else R.string.ad_blocker_disabled_toast,
        Toast.LENGTH_SHORT
    ).show()
    val currentUrl = tabManager.activeTab?.webView?.url
    if (!currentUrl.isNullOrEmpty() && !isFluxGetHomeUrl(currentUrl) &&
        (currentUrl.startsWith("http://") || currentUrl.startsWith("https://"))
    ) {
        reloadActiveTabWithHeaders()
    }
}
