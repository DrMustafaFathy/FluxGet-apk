package com.fluxget.manager.settings.privacy

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class PrivacySettingsUiState(
    initialBlockThirdPartyCookies: Boolean,
    initialHttpsOnly: Boolean,
    initialClearOnExit: Boolean,
    initialClearHistory: Boolean,
    initialClearCookies: Boolean,
    initialClearCache: Boolean,
    initialClearTabs: Boolean,
    initialAppLock: Boolean
) {
    var blockThirdPartyCookies by mutableStateOf(initialBlockThirdPartyCookies)
    var httpsOnly by mutableStateOf(initialHttpsOnly)
    var clearOnExit by mutableStateOf(initialClearOnExit)
    var clearHistory by mutableStateOf(initialClearHistory)
    var clearCookies by mutableStateOf(initialClearCookies)
    var clearCache by mutableStateOf(initialClearCache)
    var clearTabs by mutableStateOf(initialClearTabs)
    var appLock by mutableStateOf(initialAppLock)
    var clearOnExitDialogOpen by mutableStateOf(false)
}
