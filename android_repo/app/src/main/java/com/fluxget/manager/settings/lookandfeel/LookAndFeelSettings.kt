package com.fluxget.manager.settings.lookandfeel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.WebAsset
import com.fluxget.manager.R
import com.fluxget.manager.appicon.AppIcon
import com.fluxget.manager.settings.common.SettingSpec
import com.fluxget.manager.settings.common.SettingsGroupSpec
import com.fluxget.manager.ui.theme.ACCENT_OPTIONS

object LookAndFeelSettings {
    private val TAB_BAR_POSITIONS = listOf(R.string.tab_bar_position_follow, R.string.address_bar_position_top, R.string.address_bar_position_bottom)

    val APP_LANGUAGE = SettingSpec(R.string.pref_language_title, Icons.Rounded.Translate, keywords = listOf(R.string.language_system))
    val THEME = SettingSpec(
        R.string.pref_app_theme_title, Icons.Rounded.Palette, R.string.pref_app_theme_summary,
        listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark)
    )
    val ACCENT = SettingSpec(R.string.pref_accent_color_title, Icons.Rounded.Brush, keywords = ACCENT_OPTIONS.map { it.titleRes })
    val APP_ICON = SettingSpec(
        R.string.pref_app_icon_title, Icons.Rounded.Apps, R.string.pref_app_icon_summary,
        AppIcon.entries.map { it.titleRes }
    )
    val ADDRESS_BAR_POSITION = SettingSpec(
        R.string.pref_address_bar_position_title, Icons.Rounded.WebAsset,
        keywords = listOf(
            R.string.address_bar_position_floating,
            R.string.address_bar_position_top,
            R.string.address_bar_position_bottom,
            R.string.address_bar_position_split
        )
    )
    val SCROLL_HIDE_MODE = SettingSpec(
        R.string.pref_nested_scroll_title, Icons.Rounded.SwapVert,
        keywords = listOf(R.string.nested_scroll_off, R.string.nested_scroll_search_bar, R.string.nested_scroll_nav_bar, R.string.nested_scroll_both)
    )
    val SHOW_HOME_BUTTON = SettingSpec(R.string.pref_show_home_button_title, Icons.Rounded.Home, R.string.pref_show_home_button_summary)
    val TAB_STRIP_POSITION = SettingSpec(R.string.pref_tab_strip_position_title, Icons.Rounded.VerticalAlignTop, keywords = TAB_BAR_POSITIONS)
    val TAB_GROUP_BAR_POSITION = SettingSpec(R.string.pref_tab_group_bar_position_title, Icons.Rounded.Layers, keywords = TAB_BAR_POSITIONS)
    val EXIT_CONFIRMATION = SettingSpec(
        R.string.exit_confirmation_title, Icons.Rounded.Close,
        keywords = listOf(R.string.exit_confirmation_off, R.string.exit_confirmation_toast, R.string.exit_confirmation_dialog)
    )

    val LANGUAGE = SettingsGroupSpec(R.string.pref_category_language, APP_LANGUAGE)
    val APPEARANCE = SettingsGroupSpec(R.string.pref_category_appearance, THEME, ACCENT, APP_ICON)
    val ADDRESS_BAR = SettingsGroupSpec(
        R.string.pref_category_address_bar,
        ADDRESS_BAR_POSITION, SCROLL_HIDE_MODE, SHOW_HOME_BUTTON
    )
    val NAVIGATION = SettingsGroupSpec(
        R.string.pref_category_navigation,
        EXIT_CONFIRMATION
    )

    val groups = listOf(LANGUAGE, APPEARANCE, ADDRESS_BAR, NAVIGATION)
}
