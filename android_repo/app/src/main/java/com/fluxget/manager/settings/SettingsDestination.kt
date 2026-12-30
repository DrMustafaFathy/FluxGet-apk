package com.fluxget.manager.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WebAsset
import androidx.compose.ui.graphics.vector.ImageVector
import com.fluxget.manager.R

enum class SettingsDestination(
    @StringRes val title: Int,
    @StringRes val summary: Int?,
    val icon: ImageVector,
    val parent: SettingsDestination? = null,
    val summaryShowsVersion: Boolean = false
) {
    BROWSER(R.string.browser_settings, R.string.browser_settings_summary, Icons.Rounded.Explore),
    LOOK_AND_FEEL(R.string.look_and_feel, R.string.look_and_feel_summary, Icons.Rounded.Palette),
    PRIVACY(R.string.privacy_settings, R.string.privacy_settings_summary, Icons.Rounded.Lock),
    DOWNLOADS(R.string.download_settings_title, R.string.download_settings_summary, Icons.Rounded.Download),
    ADDITIONAL_SETTINGS(R.string.additional_settings_title, R.string.additional_settings_summary, Icons.Rounded.Tune),
    ABOUT(R.string.about, R.string.about_summary, Icons.Outlined.Info, summaryShowsVersion = true),
    SITE_SETTINGS(R.string.site_settings, R.string.site_settings_summary, Icons.Rounded.WebAsset, parent = ADDITIONAL_SETTINGS),
    DOWNLOAD_APPEARANCE(R.string.download_appearance_title, R.string.download_appearance_summary, Icons.Rounded.Palette, parent = ADDITIONAL_SETTINGS),
    TRANSLATIONS(R.string.translation_settings_title, R.string.translation_settings_summary, Icons.Rounded.Translate, parent = ADDITIONAL_SETTINGS),
    FIND_IN_PAGE(R.string.find_settings_title, R.string.find_settings_summary, Icons.Rounded.FindInPage, parent = ADDITIONAL_SETTINGS),
    VIDEO_PLAYER(R.string.video_player_title, R.string.video_player_summary, Icons.Rounded.SmartDisplay, parent = ADDITIONAL_SETTINGS);

    val root: SettingsDestination get() = parent?.root ?: this
}
