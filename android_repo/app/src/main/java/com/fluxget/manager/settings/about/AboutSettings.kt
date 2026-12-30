package com.fluxget.manager.settings.about

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SystemUpdate
import com.fluxget.manager.R
import com.fluxget.manager.settings.common.SettingSpec
import com.fluxget.manager.settings.common.SettingsGroupSpec

object AboutSettings {
    val CHECK_APP_UPDATES = SettingSpec(R.string.about_check_app_updates_title, Icons.Rounded.SystemUpdate, R.string.about_check_app_updates_summary)
    val CHECK_YTDLP_UPDATES = SettingSpec(R.string.about_check_ytdlp_updates_title, Icons.Rounded.SystemUpdate, R.string.about_check_ytdlp_updates_summary)
    val VERSION = SettingSpec(R.string.about_section_version, Icons.Rounded.Info)
    val LICENSE = SettingSpec(R.string.about_section_license, Icons.Rounded.Info)

    val UPDATES = SettingsGroupSpec(R.string.about_section_updates, CHECK_APP_UPDATES, CHECK_YTDLP_UPDATES)
    val PROJECT = SettingsGroupSpec(null, VERSION, LICENSE)

    val groups = listOf(UPDATES, PROJECT)
}
