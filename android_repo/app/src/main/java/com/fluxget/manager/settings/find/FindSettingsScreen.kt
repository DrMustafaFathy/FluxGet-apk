package com.fluxget.manager.settings.find

import com.fluxget.manager.settings.common.SettingsGroup
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import androidx.compose.ui.res.stringResource
import com.fluxget.manager.R
import com.fluxget.manager.browser.find.PREF_FIND_BAR_TOP
import com.fluxget.manager.browser.find.PREF_FIND_RECENT
import com.fluxget.manager.browser.find.PREF_FIND_REMEMBER_OPTIONS
import com.fluxget.manager.browser.find.PREF_FIND_SAVE_RECENT
import com.fluxget.manager.browser.find.PREF_FIND_SCROLL_MARKERS
import com.fluxget.manager.settings.SettingsActivity
import com.fluxget.manager.settings.common.RowDivider
import com.fluxget.manager.settings.common.SettingsRow
import com.fluxget.manager.settings.common.SettingsScreenScaffold
import com.fluxget.manager.ui.FluxGetSwitch
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
fun FindSettingsPane(activity: SettingsActivity) {
    val colors = LocalFluxGetColors.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var barTop by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_BAR_TOP, false)) }
    var scrollMarkers by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_SCROLL_MARKERS, true)) }
    var rememberOptions by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_REMEMBER_OPTIONS, true)) }
    var saveRecent by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_SAVE_RECENT, true)) }
    val clearedMessage = stringResource(R.string.find_recent_cleared)

    SettingsScreenScaffold {
        SettingsGroup(FindSettings.BAR) {
            SettingsRow(
                FindSettings.BAR_TOP,
                onClick = {
                    barTop = !barTop
                    prefs.edit().putBoolean(PREF_FIND_BAR_TOP, barTop).apply()
                },
                trailing = { FluxGetSwitch(checked = barTop) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                FindSettings.SCROLL_MARKERS,
                onClick = {
                    scrollMarkers = !scrollMarkers
                    prefs.edit().putBoolean(PREF_FIND_SCROLL_MARKERS, scrollMarkers).apply()
                },
                trailing = { FluxGetSwitch(checked = scrollMarkers) }
            )
        }

        SettingsGroup(FindSettings.SEARCH) {
            SettingsRow(
                FindSettings.REMEMBER_OPTIONS,
                onClick = {
                    rememberOptions = !rememberOptions
                    prefs.edit().putBoolean(PREF_FIND_REMEMBER_OPTIONS, rememberOptions).apply()
                },
                trailing = { FluxGetSwitch(checked = rememberOptions) }
            )
        }

        SettingsGroup(FindSettings.HISTORY) {
            SettingsRow(
                FindSettings.SAVE_RECENT,
                onClick = {
                    saveRecent = !saveRecent
                    prefs.edit().putBoolean(PREF_FIND_SAVE_RECENT, saveRecent).apply()
                },
                trailing = { FluxGetSwitch(checked = saveRecent) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                FindSettings.CLEAR_RECENT,
                onClick = {
                    prefs.edit().remove(PREF_FIND_RECENT).apply()
                    Toast.makeText(activity, clearedMessage, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}
