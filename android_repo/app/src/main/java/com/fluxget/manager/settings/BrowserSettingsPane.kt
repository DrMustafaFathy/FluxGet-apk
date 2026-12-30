package com.fluxget.manager.settings

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.blocker.WebsiteBlockerActivity
import com.fluxget.manager.bookmarks.BookmarksActivity
import com.fluxget.manager.browser.SearchEngineKey
import com.fluxget.manager.browser.SearchSuggestionsApiKey
import com.fluxget.manager.browser.delegates.PREF_REMEMBER_BROWSING_MODE
import com.fluxget.manager.browser.media.BackgroundPlayback
import com.fluxget.manager.browser.migrateLegacyCustomEngines
import com.fluxget.manager.browser.searchEngineSetting
import com.fluxget.manager.browser.searchSuggestionsApiSetting
import com.fluxget.manager.settings.browser.BrowserSettingsScreen
import com.fluxget.manager.settings.browser.BrowserSettingsUiState
import com.fluxget.manager.tabs.InactiveTabsPolicy
import com.fluxget.manager.ui.listscreen.ConfirmDialogConfig
import com.fluxget.manager.ui.listscreen.ConfirmDialogHost

@Composable
fun BrowserSettingsPane(
    activity: SettingsActivity,
    onTranslationsClick: () -> Unit,
    onFindInPageClick: () -> Unit,
    onVideoPlayerClick: () -> Unit
) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity).also { migrateLegacyCustomEngines(it) } }
    val uiState = remember {
        BrowserSettingsUiState(
            initialDeleteInactiveTabs = InactiveTabsPolicy.normalize(prefs.getString(InactiveTabsPolicy.PREF_DELETE_INACTIVE_TABS, null)),
            initialSearchEngine = searchEngineSetting(prefs),
            initialSearchSuggestionsApi = searchSuggestionsApiSetting(prefs),
            initialJavascriptEnabled = prefs.getBoolean("javascript_enabled", true),
            initialBackgroundPlayback = BackgroundPlayback.isEnabled(prefs),
            initialRememberBrowsingMode = prefs.getBoolean(PREF_REMEMBER_BROWSING_MODE, false)
        )
    }
    var confirmDialog by remember { mutableStateOf<ConfirmDialogConfig?>(null) }

    OnResume {
        uiState.searchEngine = searchEngineSetting(prefs)
        uiState.searchSuggestionsApi = searchSuggestionsApiSetting(prefs)
        uiState.javascriptEnabled = prefs.getBoolean("javascript_enabled", true)
        uiState.backgroundPlayback = BackgroundPlayback.isEnabled(prefs)
        uiState.rememberBrowsingMode = prefs.getBoolean(PREF_REMEMBER_BROWSING_MODE, false)
    }

    fun onDeleteInactiveTabsConfirmed(selected: String) {
        prefs.edit().putString(InactiveTabsPolicy.PREF_DELETE_INACTIVE_TABS, selected).apply()
        uiState.deleteInactiveTabs = selected
        uiState.deleteInactiveTabsDialogOpen = false
    }

    fun onSearchEngineConfirmed(selected: String) {
        uiState.searchEngineDialogOpen = false
        prefs.edit().putString(SearchEngineKey, selected).apply()
        uiState.searchEngine = selected
    }

    fun onSearchSuggestionsApiConfirmed(selected: String) {
        uiState.searchSuggestionsApiDialogOpen = false
        prefs.edit().putString(SearchSuggestionsApiKey, selected).apply()
        uiState.searchSuggestionsApi = selected
    }

    fun onJavascriptRowClicked() {
        val current = prefs.getBoolean("javascript_enabled", true)
        if (current) {
            confirmDialog = ConfirmDialogConfig(
                title = activity.getString(R.string.js_warning_title),
                message = activity.getString(R.string.js_warning_message),
                positiveLabel = activity.getString(R.string.action_turn_off_anyway),
                onPositive = {
                    prefs.edit().putBoolean("javascript_enabled", false).apply()
                    uiState.javascriptEnabled = false
                },
                negativeLabel = activity.getString(R.string.action_cancel)
            )
        } else {
            prefs.edit().putBoolean("javascript_enabled", true).apply()
            uiState.javascriptEnabled = true
        }
    }

    fun onBackgroundPlaybackRowClicked() {
        val newValue = !uiState.backgroundPlayback
        prefs.edit().putBoolean(BackgroundPlayback.PREF_ENABLED, newValue).apply()
        uiState.backgroundPlayback = newValue
    }

    fun onRememberBrowsingModeRowClicked() {
        val newValue = !uiState.rememberBrowsingMode
        prefs.edit().putBoolean(PREF_REMEMBER_BROWSING_MODE, newValue).apply()
        uiState.rememberBrowsingMode = newValue
    }

    BrowserSettingsScreen(
        state = uiState,
        onDeleteInactiveTabsConfirmed = ::onDeleteInactiveTabsConfirmed,
        onSearchEngineConfirmed = ::onSearchEngineConfirmed,
        onSearchSuggestionsApiConfirmed = ::onSearchSuggestionsApiConfirmed,
        onJavascriptRowClicked = ::onJavascriptRowClicked,
        onBackgroundPlaybackRowClicked = ::onBackgroundPlaybackRowClicked,
        onVideoPlayerRowClicked = onVideoPlayerClick,
        onWebsiteBlockerRowClicked = {
            activity.startActivity(Intent(activity, WebsiteBlockerActivity::class.java))
        },
        onRememberBrowsingModeRowClicked = ::onRememberBrowsingModeRowClicked,
        onTranslationsRowClicked = onTranslationsClick,
        onFindInPageRowClicked = onFindInPageClick,
        onBookmarksRowClicked = {
            activity.startActivity(Intent(activity, BookmarksActivity::class.java))
        }
    )
    ConfirmDialogHost(confirmDialog) { confirmDialog = null }
}
