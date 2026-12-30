package com.fluxget.manager.settings.lookandfeel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.customtheme.CustomThemeRepository
import com.fluxget.manager.customtheme.ThemeSlot
import com.fluxget.manager.customtheme.customAccentFor
import com.fluxget.manager.settings.common.SettingsPickerOptionBottomSpacing
import com.fluxget.manager.settings.common.SettingsPickerOptionContentPadding
import com.fluxget.manager.setup.AccentSwatch
import com.fluxget.manager.setup.AddressBarPreview
import com.fluxget.manager.setup.ScrollHidePreview
import com.fluxget.manager.setup.navBarSlotDescRes
import com.fluxget.manager.setup.navBarSlotTitleRes
import com.fluxget.manager.setup.scrollCardVisible
import com.fluxget.manager.ui.CheckSlot
import com.fluxget.manager.ui.DefaultChip
import com.fluxget.manager.ui.DrawableImage
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.FluxGetRadioButton
import com.fluxget.manager.ui.SelectableCard
import com.fluxget.manager.ui.ThemeSwatchUtils
import com.fluxget.manager.ui.scrollToSelection
import com.fluxget.manager.ui.theme.ACCENT_OPTIONS
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.rememberIsLightTheme
import com.fluxget.manager.util.LocaleHelper
import androidx.compose.material3.MaterialTheme

private val OptionContentPadding = SettingsPickerOptionContentPadding
private val OptionBottomSpacing = SettingsPickerOptionBottomSpacing

@Composable
private fun rememberBgSurface(theme: String, accent: String): Pair<Color, Color> {
    val context = LocalContext.current
    val isLight = rememberIsLightTheme(theme)
    return remember(theme, accent, isLight) {
        val swatch = ThemeSwatchUtils.resolveSwatchColors(context, theme, accent)
        Color(swatch.bg) to Color(swatch.surface)
    }
}

@Composable
fun ThemeSelectorDialog(current: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val scrollState = rememberScrollState()
    FluxGetDialog(title = stringResource(R.string.pref_app_theme_title), onDismiss = onDismiss, scrollState = scrollState) {
        data class ThemeOption(val key: String, val titleRes: Int, val descRes: Int, val drawableRes: Int)
        listOf(
            ThemeOption("system", R.string.theme_system, R.string.theme_system_desc, R.drawable.theme_swatch_system),
            ThemeOption("dark", R.string.theme_dark, R.string.theme_dark_desc, R.drawable.theme_swatch_dark),
            ThemeOption("light", R.string.theme_light, R.string.theme_light_desc, R.drawable.theme_swatch_light)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, current == option.key)
            ) {
                DrawableImage(option.drawableRes, modifier = Modifier.size(44.dp))
                Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
private fun AccentSectionLabel(text: String) {
    Text(
        text,
        color = LocalFluxGetColors.current.primary,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, top = 4.dp, bottom = 8.dp)
    )
}

@Composable
fun AccentColorDialog(current: String, theme: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    FluxGetDialog(title = stringResource(R.string.pref_accent_color_title), onDismiss = onDismiss, scrollState = scrollState) {
        val customThemes = remember { CustomThemeRepository.all(context) }
        if (customThemes.isNotEmpty()) {
            AccentSectionLabel(stringResource(R.string.custom_themes_title))
            customThemes.forEach { theme ->
                val key = customAccentFor(theme.id)
                val palette = theme.palette(colors.isLight)
                SelectableCard(
                    selected = current == key, onClick = { onSelect(key) },
                    cardBackground = colors.surfaceVariant, primary = colors.primary,
                    contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                    modifier = Modifier.scrollToSelection(scrollState, current == key)
                ) {
                    AccentSwatch(palette.color(ThemeSlot.BACKGROUND), palette.color(ThemeSlot.SURFACE), palette.color(ThemeSlot.PRIMARY))
                    Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                        Text(theme.name, color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            theme.description.ifBlank { stringResource(R.string.custom_theme_tap_to_apply) },
                            color = colors.secondaryText, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    CheckSlot(current == key, colors.primary)
                }
            }
            AccentSectionLabel(stringResource(R.string.accent_section_presets))
        }
        ACCENT_OPTIONS.forEach { option ->
            val swatch = remember(theme, option.key, colors.isLight) {
                ThemeSwatchUtils.resolveSwatchColors(context, theme, option.key)
            }
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, current == option.key)
            ) {
                AccentSwatch(Color(swatch.bg), Color(swatch.surface), Color(swatch.accent))
                Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
fun AddressBarPositionDialog(
    current: String,
    theme: String,
    accent: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val (bg, surface) = rememberBgSurface(theme, accent)
    val onSurface = colors.onSurface
    val scrollState = rememberScrollState()

    FluxGetDialog(title = stringResource(R.string.pref_address_bar_position_title), onDismiss = onDismiss, scrollState = scrollState) {
        data class AddrOption(val key: String, val titleRes: Int, val descRes: Int)
        listOf(
            AddrOption("floating", R.string.address_bar_position_floating, R.string.address_bar_position_floating_desc),
            AddrOption("top", R.string.address_bar_position_top, R.string.address_bar_position_top_desc),
            AddrOption("bottom", R.string.address_bar_position_bottom, R.string.address_bar_position_bottom_desc),
            AddrOption("split", R.string.address_bar_position_split, R.string.address_bar_position_split_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, current == option.key)
            ) {
                AddressBarPreview(option.key, bg, surface, onSurface)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
fun ScrollHideModeDialog(
    current: String,
    addressBarPosition: String,
    theme: String,
    accent: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val (bg, surface) = rememberBgSurface(theme, accent)
    val onSurface = colors.onSurface
    val scrollState = rememberScrollState()

    FluxGetDialog(title = stringResource(R.string.pref_nested_scroll_title), onDismiss = onDismiss, scrollState = scrollState) {
        listOf("off", "search_bar", "navigation_bar", "both").forEach { kind ->
            if (scrollCardVisible(kind, addressBarPosition)) {
                val (titleRes, descRes) = when (kind) {
                    "off" -> R.string.nested_scroll_off to R.string.nested_scroll_off_desc
                    "search_bar" -> R.string.nested_scroll_search_bar to R.string.nested_scroll_search_bar_desc
                    "navigation_bar" -> navBarSlotTitleRes(addressBarPosition) to navBarSlotDescRes(addressBarPosition)
                    else -> R.string.nested_scroll_both to R.string.nested_scroll_both_desc
                }
                val selected = when (kind) {
                    "search_bar" -> current == "search_bar" && addressBarPosition != "bottom"
                    "navigation_bar" -> (current == "search_bar" && addressBarPosition == "bottom") ||
                        (current == "navigation_bar" && (addressBarPosition == "split" || addressBarPosition == "floating"))
                    else -> current == kind
                }
                SelectableCard(
                    selected = selected, onClick = { onSelect(kind) },
                    cardBackground = colors.surfaceVariant, primary = colors.primary,
                    contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                    modifier = Modifier.scrollToSelection(scrollState, selected)
                ) {
                    ScrollHidePreview(kind, addressBarPosition, bg, surface, onSurface, animate = kind != "off")
                    Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                        Text(stringResource(titleRes), color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(stringResource(descRes), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    CheckSlot(selected, colors.primary)
                }
            }
        }
    }
}

@Composable
fun ExitConfirmationDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var selected by remember(current) { mutableStateOf(current) }
    val scrollState = rememberScrollState()

    FluxGetDialog(
        title = stringResource(R.string.exit_confirmation_title),
        onDismiss = onDismiss,
        scrollState = scrollState,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                FluxGetDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        data class ExitOption(val key: String, val titleRes: Int, val descRes: Int, val showDefault: Boolean)
        listOf(
            ExitOption("off", R.string.exit_confirmation_off, R.string.exit_confirmation_off_desc, false),
            ExitOption("toast", R.string.exit_confirmation_toast, R.string.exit_confirmation_toast_desc, true),
            ExitOption("dialog", R.string.exit_confirmation_dialog, R.string.exit_confirmation_dialog_desc, false)
        ).forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel, onClick = { selected = option.key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, sel)
            ) {
                FluxGetRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.showDefault) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}

@Composable
fun LanguageSelectorDialog(current: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val scrollState = rememberScrollState()

    FluxGetDialog(title = stringResource(R.string.pref_language_title), onDismiss = onDismiss, scrollState = scrollState) {
        val systemSelected = current == LocaleHelper.LANGUAGE_SYSTEM
        SelectableCard(
            selected = systemSelected, onClick = { onSelect(LocaleHelper.LANGUAGE_SYSTEM) },
            cardBackground = colors.surfaceVariant, primary = colors.primary,
            contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
            modifier = Modifier.scrollToSelection(scrollState, systemSelected)
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(stringResource(R.string.language_system), color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.language_system_desc), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            CheckSlot(systemSelected, colors.primary)
        }
        languageOptions.forEach { option ->
            val selected = current == option.tag
            SelectableCard(
                selected = selected, onClick = { onSelect(option.tag) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(stringResource(option.nameRes), color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    if (option.tag == LocaleHelper.BASE_LANGUAGE_TAG) {
                        Text(
                            stringResource(R.string.language_base_desc),
                            color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                CheckSlot(selected, colors.primary)
            }
        }
    }
}
