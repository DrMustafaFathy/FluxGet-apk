package com.fluxget.manager.settings.lookandfeel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fluxget.manager.R
import com.fluxget.manager.appicon.AppIcon
import com.fluxget.manager.customtheme.customAccentLabel
import com.fluxget.manager.customtheme.isCustomAccent
import com.fluxget.manager.settings.common.RowDivider
import com.fluxget.manager.settings.common.SettingsGroup
import com.fluxget.manager.settings.common.SettingsRow
import com.fluxget.manager.settings.common.SettingsScreenScaffold
import com.fluxget.manager.ui.FluxGetSwitch
import com.fluxget.manager.ui.ThemeSwatchUtils
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.accentTitleRes

@Composable
fun LookAndFeelScreen(
    state: LookAndFeelUiState,
    onThemeSelected: (String) -> Unit,
    onAccentSelected: (String) -> Unit,
    onLanguageSelected: (String) -> Unit,
    onAppIconSelected: (AppIcon) -> Unit,
    onAddressBarPositionSelected: (String) -> Unit,
    onScrollHideModeSelected: (String) -> Unit,
    onShowHomeButtonRowClicked: () -> Unit,
    onExitConfirmationConfirmed: (String) -> Unit
) {
    val colors = LocalFluxGetColors.current

    SettingsScreenScaffold(
        overlay = {
            when (state.openDialog) {
                LookAndFeelDialog.THEME -> ThemeSelectorDialog(
                    current = state.theme, onSelect = onThemeSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.ACCENT -> AccentColorDialog(
                    current = state.accent, theme = state.theme, onSelect = onAccentSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.APP_ICON -> AppIconDialog(
                    current = state.appIcon, onSelect = onAppIconSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.ADDRESS_BAR_POSITION -> AddressBarPositionDialog(
                    current = state.addressBarPosition, theme = state.theme, accent = state.accent, onSelect = onAddressBarPositionSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.SCROLL_HIDE_MODE -> ScrollHideModeDialog(
                    current = state.scrollHideMode, addressBarPosition = state.addressBarPosition, theme = state.theme, accent = state.accent,
                    onSelect = onScrollHideModeSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.EXIT_CONFIRMATION -> ExitConfirmationDialog(
                    current = state.exitConfirmation, onConfirm = onExitConfirmationConfirmed, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.LANGUAGE -> LanguageSelectorDialog(
                    current = state.language, onSelect = onLanguageSelected, onDismiss = { state.openDialog = null }
                )
                null -> {}
            }
        }
    ) {
        SettingsGroup(LookAndFeelSettings.LANGUAGE) {
            SettingsRow(
                LookAndFeelSettings.APP_LANGUAGE,
                onClick = { state.openDialog = LookAndFeelDialog.LANGUAGE },
                valueLabel = languageSummaryText(state.language)
            )
        }

        SettingsGroup(LookAndFeelSettings.APPEARANCE) {
            SettingsRow(
                LookAndFeelSettings.THEME,
                onClick = { state.openDialog = LookAndFeelDialog.THEME },
                valueLabel = stringResource(themeSummaryRes(state.theme))
            )
            RowDivider(colors.divider)
            val context = LocalContext.current
            val accentSwatch = ThemeSwatchUtils.resolveSwatchColors(context, state.theme, state.accent)
            SettingsRow(
                LookAndFeelSettings.ACCENT,
                onClick = { state.openDialog = LookAndFeelDialog.ACCENT },
                valueLabel = if (isCustomAccent(state.accent)) {
                    customAccentLabel(context, state.accent)
                } else {
                    stringResource(accentTitleRes(state.accent))
                },
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(accentSwatch.accent))
                            .border(BorderStroke(1.dp, colors.divider), CircleShape)
                    )
                }
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.APP_ICON,
                onClick = { state.openDialog = LookAndFeelDialog.APP_ICON },
                valueLabel = stringResource(state.appIcon.titleRes),
                trailing = { AppIconPreview(state.appIcon, 28.dp) }
            )
        }

        SettingsGroup(LookAndFeelSettings.ADDRESS_BAR) {
            SettingsRow(
                LookAndFeelSettings.ADDRESS_BAR_POSITION,
                onClick = { state.openDialog = LookAndFeelDialog.ADDRESS_BAR_POSITION },
                valueLabel = stringResource(addressBarPositionSummaryRes(state.addressBarPosition))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.SCROLL_HIDE_MODE,
                onClick = { state.openDialog = LookAndFeelDialog.SCROLL_HIDE_MODE },
                valueLabel = stringResource(nestedScrollSummaryRes(state.scrollHideMode))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.SHOW_HOME_BUTTON,
                onClick = onShowHomeButtonRowClicked,
                trailing = { FluxGetSwitch(checked = state.showHomeButton) }
            )
        }

        SettingsGroup(LookAndFeelSettings.NAVIGATION) {
            SettingsRow(
                LookAndFeelSettings.EXIT_CONFIRMATION,
                onClick = { state.openDialog = LookAndFeelDialog.EXIT_CONFIRMATION },
                valueLabel = stringResource(exitConfirmationSummaryRes(state.exitConfirmation))
            )
        }
    }
}

private fun themeSummaryRes(theme: String): Int = when (theme) {
    "light" -> R.string.theme_light
    "dark" -> R.string.theme_dark
    else -> R.string.theme_system
}

private fun nestedScrollSummaryRes(mode: String): Int = when (mode) {
    "off" -> R.string.nested_scroll_off
    "navigation_bar" -> R.string.nested_scroll_nav_bar
    "both" -> R.string.nested_scroll_both
    else -> R.string.nested_scroll_search_bar
}

private fun addressBarPositionSummaryRes(position: String): Int = when (position) {
    "floating" -> R.string.address_bar_position_floating
    "split" -> R.string.address_bar_position_split
    "bottom" -> R.string.address_bar_position_bottom
    else -> R.string.address_bar_position_top
}

private fun exitConfirmationSummaryRes(value: String): Int = when (value) {
    "off" -> R.string.exit_confirmation_off
    "dialog" -> R.string.exit_confirmation_dialog
    else -> R.string.exit_confirmation_toast
}

@Composable
fun languageSummaryText(language: String): String {
    val option = languageOptions.firstOrNull { it.tag == language }
    return stringResource(option?.nameRes ?: R.string.language_system)
}
