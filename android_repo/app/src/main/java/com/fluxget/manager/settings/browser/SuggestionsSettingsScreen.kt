package com.fluxget.manager.settings.browser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.preference.PreferenceManager
import com.fluxget.manager.settings.SettingsActivity
import com.fluxget.manager.settings.common.SettingsScreenScaffold

@Composable
fun SuggestionsSettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    SettingsScreenScaffold {
        SuggestionSettingsSection()
    }
}
