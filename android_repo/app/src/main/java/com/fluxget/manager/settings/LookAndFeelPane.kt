package com.fluxget.manager.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.appicon.AppIcon
import com.fluxget.manager.browser.toolbar.ToolbarPrefs
import com.fluxget.manager.settings.lookandfeel.LookAndFeelScreen
import com.fluxget.manager.settings.lookandfeel.LookAndFeelUiState
import com.fluxget.manager.shortcuts.ShortcutSurfaces
import com.fluxget.manager.ui.listscreen.ConfirmDialogConfig
import com.fluxget.manager.ui.listscreen.ConfirmDialogHost
import com.fluxget.manager.ui.theme.AppearancePrefs
import com.fluxget.manager.util.LocaleHelper
import com.fluxget.manager.util.get

@Composable
fun LookAndFeelPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    fun LookAndFeelUiState.reload() {
        theme = prefs[AppearancePrefs.THEME]
        accent = prefs[AppearancePrefs.ACCENT]
        appIcon = AppIcon.current(activity)
        language = prefs.getString(LocaleHelper.PREF_APP_LANGUAGE, LocaleHelper.LANGUAGE_SYSTEM) ?: LocaleHelper.LANGUAGE_SYSTEM
        scrollHideMode = prefs[ToolbarPrefs.SCROLL_HIDE_MODE]
        addressBarPosition = prefs[ToolbarPrefs.ADDRESS_BAR_POSITION].let { if (it == "floating") "top" else it }
        showHomeButton = prefs.getBoolean("show_home_button", true)
        exitConfirmation = prefs.getString("exit_confirmation", "toast") ?: "toast"
    }

    val uiState = remember { LookAndFeelUiState().apply { reload() } }
    var confirmDialog by remember { mutableStateOf<ConfirmDialogConfig?>(null) }

    OnResume { uiState.reload() }

    fun applyScrollHideMode(mode: String) {
        prefs.edit()
            .putString(ToolbarPrefs.SCROLL_HIDE_MODE.key, mode)
            .putString("scroll_hide_mode_${uiState.addressBarPosition}", mode)
            .apply()
        uiState.scrollHideMode = mode
    }

    fun selectScrollHideMode(slotKind: String) {
        val position = uiState.addressBarPosition
        val mode = if (slotKind == "navigation_bar" && position == "bottom") "search_bar" else slotKind
        applyScrollHideMode(mode)
        uiState.openDialog = null
    }

    fun selectAddressBarPosition(newPosition: String) {
        val current = uiState.addressBarPosition
        if (newPosition == current) {
            uiState.openDialog = null
            return
        }
        val currentMode = prefs[ToolbarPrefs.SCROLL_HIDE_MODE]
        val defaultForNew = ToolbarPrefs.fullScrollHideMode(newPosition)
        val savedModeForNew = prefs.getString("scroll_hide_mode_$newPosition", defaultForNew) ?: defaultForNew
        val validModeForNew = ToolbarPrefs.scrollHideModeFor(savedModeForNew, newPosition)
        prefs.edit()
            .putString("scroll_hide_mode_$current", currentMode)
            .putString(ToolbarPrefs.ADDRESS_BAR_POSITION.key, newPosition)
            .putString(ToolbarPrefs.SCROLL_HIDE_MODE.key, validModeForNew)
            .apply()
        uiState.addressBarPosition = newPosition
        uiState.scrollHideMode = validModeForNew
        uiState.openDialog = null

        confirmDialog = ConfirmDialogConfig(
            title = activity.getString(R.string.restart_required_title),
            message = activity.getString(R.string.restart_required_message),
            cancelable = false,
            positiveLabel = activity.getString(R.string.action_later),
            onPositive = { activity.scheduleRestartIfChanged() },
            negativeLabel = activity.getString(R.string.action_cancel),
            onNegative = {
                prefs.edit()
                    .putString(ToolbarPrefs.ADDRESS_BAR_POSITION.key, current)
                    .putString(ToolbarPrefs.SCROLL_HIDE_MODE.key, currentMode)
                    .apply()
                uiState.addressBarPosition = current
                uiState.scrollHideMode = currentMode
                activity.scheduleRestartIfChanged()
            },
            neutralLabel = activity.getString(R.string.restart_required_confirm),
            onNeutral = { activity.restartApp() }
        )
    }

    fun onShowHomeButtonRowClicked() {
        val newValue = !uiState.showHomeButton
        prefs.edit().putBoolean("show_home_button", newValue).apply()
        uiState.showHomeButton = newValue
    }

    LookAndFeelScreen(
        state = uiState,
        onThemeSelected = { newTheme -> uiState.openDialog = null; activity.captureAndRecreate(newTheme) },
        onAccentSelected = { newAccent -> uiState.openDialog = null; activity.captureAndApplyAccentColor(newAccent) },
        onLanguageSelected = { newLanguage -> uiState.openDialog = null; activity.captureAndApplyLanguage(newLanguage) },
        onAppIconSelected = { icon ->
            uiState.openDialog = null
            AppIcon.apply(activity, icon)
            ShortcutSurfaces.refresh(activity)
            uiState.appIcon = icon
        },
        onAddressBarPositionSelected = ::selectAddressBarPosition,
        onScrollHideModeSelected = ::selectScrollHideMode,
        onShowHomeButtonRowClicked = ::onShowHomeButtonRowClicked,
        onExitConfirmationConfirmed = { value ->
            prefs.edit().putString("exit_confirmation", value).apply()
            uiState.exitConfirmation = value
            uiState.openDialog = null
        }
    )
    ConfirmDialogHost(confirmDialog) { confirmDialog = null }
}
