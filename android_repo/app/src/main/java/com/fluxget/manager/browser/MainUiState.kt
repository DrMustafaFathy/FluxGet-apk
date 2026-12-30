package com.fluxget.manager.browser

import com.fluxget.manager.shortcuts.ShortcutLinkScope
import com.fluxget.manager.shortcuts.ShortcutOverrides
import com.fluxget.manager.shortcuts.WebAppShortcut
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import com.fluxget.manager.blocker.blockedpage.WebsiteBlockedRequest
import com.fluxget.manager.bookmarks.FolderTreeEntry
import com.fluxget.manager.browser.dialogs.ColorPickerRequest
import com.fluxget.manager.browser.dialogs.CookiesControlExportRequest
import com.fluxget.manager.browser.dialogs.CookiesControlImportRequest
import com.fluxget.manager.browser.dialogs.CookiesControlRequest
import com.fluxget.manager.browser.dialogs.CreateShortcutRequest
import com.fluxget.manager.browser.dialogs.DateTimePickerRequest
import com.fluxget.manager.browser.dialogs.HttpAuthRequest
import com.fluxget.manager.browser.dialogs.HttpsOnlyRequest
import com.fluxget.manager.browser.dialogs.JsDialogRequest
import com.fluxget.manager.browser.dialogs.PopupAlertRequest
import com.fluxget.manager.browser.dialogs.RefreshLinkDialogRequest
import com.fluxget.manager.browser.dialogs.SelectPickerRequest
import com.fluxget.manager.browser.dialogs.SslWarningRequest
import com.fluxget.manager.browser.find.FindUiState
import com.fluxget.manager.browser.home.HomeEditRequest
import com.fluxget.manager.browser.sheets.ContentPreviewRequest
import com.fluxget.manager.browser.sheets.ImageLongPressRequest
import com.fluxget.manager.browser.sheets.LinkLongPressRequest
import com.fluxget.manager.browser.siteinfo.SiteInfoRequest
import com.fluxget.manager.browser.toolbar.ToolbarLayout
import com.fluxget.manager.browser.video.VideoUiState
import com.fluxget.manager.browser.webview.OpenInAppRequest
import com.fluxget.manager.browser.webview.PageState
import com.fluxget.manager.browser.desktop.DesktopMode
import com.fluxget.manager.downloads.DownloadConflictDialogRequest
import com.fluxget.manager.downloads.mega.MegaLink
import com.fluxget.manager.parental.ParentalGateRequest
import com.fluxget.manager.tabs.TabBarPlacement
import com.fluxget.manager.tabs.TabGroupBarState
import com.fluxget.manager.tabs.TabStripState
import com.fluxget.manager.translation.TranslateBarRequest
import com.fluxget.manager.ui.WebPermissionDialogRequest
import com.fluxget.manager.ui.listscreen.ConfirmDialogConfig
import com.fluxget.manager.userscripts.UserScriptInstallPromptRequest

internal data class MegaOffer(val link: MegaLink, val userAgent: String)

internal enum class AddressBarPosition { FLOATING, TOP, BOTTOM, SPLIT }

internal enum class SuggestionType { FIND_IN_PAGE, TAB, BOOKMARK, HISTORY, SUGGESTION }

internal data class SuggestionItem(
    val query: String,
    val displayText: String,
    val type: SuggestionType,
    val tabId: String? = null
)

internal class MainUiState(private val desktopMode: DesktopMode) {

    var addressBarPosition by mutableStateOf(AddressBarPosition.FLOATING)

    var addressBarTextTop by mutableStateOf("")
    var addressBarTextBottom by mutableStateOf("")
    var addressBarSecureTop by mutableStateOf(true)
    var addressBarSecureBottom by mutableStateOf(true)

    var searchOverlayOpen by mutableStateOf(false)
    var searchOverlayIsBottom by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var suggestions by mutableStateOf<List<SuggestionItem>>(emptyList())


    var activePage by mutableStateOf(PageState.NONE)
    val pageLoadProgress: Int get() = activePage.progress
    val isPageLoading: Boolean get() = activePage.isLoading

    val canGoBack: Boolean get() = activePage.canGoBack
    val canGoForward: Boolean get() = activePage.canGoForward
    var isBookmarked by mutableStateOf(false)
    var hasActiveUrl by mutableStateOf(false)
    var isHomePage by mutableStateOf(false)
    val isDesktopMode: Boolean get() = desktopMode.enabled
    var homepageRefresh by mutableIntStateOf(0)

    var bookmarkFolderDialogOpen by mutableStateOf(false)
    var bookmarkFolderTree by mutableStateOf<List<FolderTreeEntry>>(emptyList())
    var pendingBookmarkUrl by mutableStateOf("")
    var pendingBookmarkTitle by mutableStateOf("")

    var tabCountText by mutableStateOf("1")
    var isIncognito by mutableStateOf(false)
    var isMediaCaptureEnabled by mutableStateOf(true)
    var showHomeButton by mutableStateOf(true)
    var homeButtonOnRight by mutableStateOf(false)
    var stripUrlScheme by mutableStateOf(true)
    var toolbarLayout by mutableStateOf(ToolbarLayout.DEFAULT)
    var activeTabId by mutableStateOf<String?>(null)
    val megaOffers = mutableStateMapOf<String, MegaOffer>()

    var topBarFraction by mutableFloatStateOf(0f)
    var bottomBarFraction by mutableFloatStateOf(0f)
    var floatingPillScrollDocked by mutableStateOf(false)
    var floatingPillDismissTick by mutableIntStateOf(0)
    val floatingPillBounds = android.graphics.RectF()

    var topBarAnimating: Boolean = false
    var bottomBarAnimating: Boolean = false
    var barsTargetHidden: Boolean = false

    var topBarFullHeightPx by mutableIntStateOf(0)
    var bottomBarFullHeightPx by mutableIntStateOf(0)
    var statusBarInsetPx by mutableIntStateOf(0)
    var cachedStatusBarInsetPx by mutableIntStateOf(0)
    var navBarInsetPx by mutableIntStateOf(0)
    var systemNavInsetPx by mutableIntStateOf(0)
    var hideStatusBar by mutableStateOf(false)
    var hideSystemNavigation by mutableStateOf(false)

    var contentPaddingTopPx by mutableIntStateOf(0)
    var contentPaddingBottomPx by mutableIntStateOf(0)
    var imeInsetPx by mutableIntStateOf(0)

    var isFullscreen by mutableStateOf(false)
    val video = VideoUiState()
    val find = FindUiState()
    var isShortcutFrameless by mutableStateOf(false)
    var framelessThemeColor by mutableStateOf<Int?>(null)
    var framelessLinkScope: ShortcutLinkScope? = null
    var activeShortcut: WebAppShortcut? = null
    val shortcutOverrides: ShortcutOverrides? get() = activeShortcut?.overrides
    var shortcutSplash by mutableStateOf<ShortcutSplash?>(null)

    var imageLongPressRequest by mutableStateOf<ImageLongPressRequest?>(null)
    var linkLongPressRequest by mutableStateOf<LinkLongPressRequest?>(null)
    var contentPreviewRequest by mutableStateOf<ContentPreviewRequest?>(null)
    var selectPickerRequest by mutableStateOf<SelectPickerRequest?>(null)
    var jsDialogRequest by mutableStateOf<JsDialogRequest?>(null)
    var dateTimePickerRequest by mutableStateOf<DateTimePickerRequest?>(null)
    var colorPickerRequest by mutableStateOf<ColorPickerRequest?>(null)
    var httpAuthRequest by mutableStateOf<HttpAuthRequest?>(null)
    var sslWarningRequest by mutableStateOf<SslWarningRequest?>(null)
    var httpsOnlyRequest by mutableStateOf<HttpsOnlyRequest?>(null)

    var confirmDialogConfig by mutableStateOf<ConfirmDialogConfig?>(null)
    var conflictDialogRequest by mutableStateOf<DownloadConflictDialogRequest?>(null)
    var webPermissionDialogRequest by mutableStateOf<WebPermissionDialogRequest?>(null)
    var popupAlertRequest by mutableStateOf<PopupAlertRequest?>(null)
    var refreshLinkDialogRequest by mutableStateOf<RefreshLinkDialogRequest?>(null)
    var profilePickerOpen by mutableStateOf(false)
    var profileRevision by mutableIntStateOf(0)
    var tabGroupBar by mutableStateOf<TabGroupBarState?>(null)
    var tabMenuFocusGroupId by mutableStateOf<String?>(null)
    var tabsRevision by mutableIntStateOf(0)
    var tabStrip by mutableStateOf<TabStripState?>(null)
    var tabStripNewGroupTabId by mutableStateOf<String?>(null)
    var tabStripPosition by mutableStateOf(TabBarPlacement.FOLLOW)
    var tabGroupBarPosition by mutableStateOf(TabBarPlacement.FOLLOW)
    var cookiesControlRequest by mutableStateOf<CookiesControlRequest?>(null)
    var siteInfoRequest by mutableStateOf<SiteInfoRequest?>(null)
    var cookiesControlExportRequest by mutableStateOf<CookiesControlExportRequest?>(null)
    var cookiesControlImportRequest by mutableStateOf<CookiesControlImportRequest?>(null)
    var createShortcutRequest by mutableStateOf<CreateShortcutRequest?>(null)
    var favoriteRequest by mutableStateOf<HomeEditRequest?>(null)
    var themeDialogOpen by mutableStateOf(false)
    var openInAppRequest by mutableStateOf<OpenInAppRequest?>(null)
    var userScriptInstallPromptRequest by mutableStateOf<UserScriptInstallPromptRequest?>(null)
    var websiteBlockedRequest by mutableStateOf<WebsiteBlockedRequest?>(null)
    var parentalGate by mutableStateOf<ParentalGateRequest?>(null)
    var translateBarRequest by mutableStateOf<TranslateBarRequest?>(null)
    var showTranslateButton by mutableStateOf(false)
}
