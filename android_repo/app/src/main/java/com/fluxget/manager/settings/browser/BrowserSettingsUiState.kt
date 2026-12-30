package com.fluxget.manager.settings.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class BrowserSettingsUiState(
    initialDeleteInactiveTabs: String,
    initialSearchEngine: String,
    initialSearchSuggestionsApi: String,
    initialJavascriptEnabled: Boolean,
    initialBackgroundPlayback: Boolean,
    initialRememberBrowsingMode: Boolean
) {
    var deleteInactiveTabs by mutableStateOf(initialDeleteInactiveTabs)
    var searchEngine by mutableStateOf(initialSearchEngine)
    var searchSuggestionsApi by mutableStateOf(initialSearchSuggestionsApi)
    var javascriptEnabled by mutableStateOf(initialJavascriptEnabled)
    var backgroundPlayback by mutableStateOf(initialBackgroundPlayback)
    var rememberBrowsingMode by mutableStateOf(initialRememberBrowsingMode)
    var deleteInactiveTabsDialogOpen by mutableStateOf(false)
    var searchEngineDialogOpen by mutableStateOf(false)
    var searchSuggestionsApiDialogOpen by mutableStateOf(false)
}
