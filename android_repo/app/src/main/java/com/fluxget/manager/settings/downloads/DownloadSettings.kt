package com.fluxget.manager.settings.downloads

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import com.fluxget.manager.BuildConfig
import com.fluxget.manager.R
import com.fluxget.manager.settings.common.SettingSpec
import com.fluxget.manager.settings.common.SettingsGroupSpec

object DownloadSettings {
    val APPEARANCE = SettingSpec(R.string.download_appearance_title, Icons.Rounded.Palette, R.string.download_appearance_summary)
    val SAVED_LOCATIONS = SettingSpec(R.string.download_saved_locations_title, Icons.Rounded.Folder, R.string.download_saved_locations_summary)
    val CATEGORIZE = SettingSpec(R.string.download_categorize_title, Icons.Rounded.Category, R.string.download_categorize_summary)
    val DUPLICATE_HANDLING = SettingSpec(R.string.download_duplicate_handling_title, Icons.Rounded.FileCopy)
    val QUICK_DOWNLOAD = SettingSpec(R.string.download_quick_download_title, Icons.Rounded.FlashOn, R.string.download_quick_download_summary)
    val QUICK_DOWNLOAD_IMAGES = SettingSpec(R.string.download_quick_download_images_title, Icons.Rounded.Image, R.string.download_quick_download_images_summary)
    val DETECT_MEGA = SettingSpec(R.string.download_detect_mega_title, Icons.Rounded.CloudDownload, R.string.download_detect_mega_summary)
    val KEEP_SCREEN_ON = SettingSpec(R.string.download_keep_screen_on_title, Icons.Rounded.Visibility, R.string.download_keep_screen_on_summary)
    val HISTORY_NORMAL = SettingSpec(R.string.download_history_normal_title, Icons.Rounded.History, R.string.download_history_normal_summary)
    val HISTORY_INCOGNITO = SettingSpec(R.string.download_history_incognito_title, Icons.Rounded.VisibilityOff, R.string.download_history_incognito_summary)
    val UNMETERED_ONLY = SettingSpec(R.string.download_unmetered_only_title, Icons.Rounded.Wifi, R.string.download_unmetered_only_summary)
    val MULTI_NETWORK = SettingSpec(R.string.download_multi_network_title, Icons.Rounded.SwapHoriz, R.string.download_multi_network_summary)
    val SCHEDULE_ENABLED = SettingSpec(R.string.download_schedule_enabled_title, Icons.Rounded.DateRange)
    val SCHEDULE_START = SettingSpec(R.string.download_schedule_start_title, Icons.Rounded.HourglassEmpty)
    val SCHEDULE_END = SettingSpec(R.string.download_schedule_end_title, Icons.Rounded.HourglassEmpty)
    val SCHEDULE_PAUSE_LOW_BATTERY = SettingSpec(R.string.download_schedule_pause_low_battery_title, Icons.Rounded.BatteryAlert, R.string.download_schedule_pause_low_battery_summary)
    val CONCURRENT = SettingSpec(R.string.download_concurrent_title, Icons.Rounded.HourglassBottom, R.string.download_concurrent_desc)
    val SPEED_LIMIT = SettingSpec(R.string.download_speed_limit_title, Icons.Rounded.Speed)
    val TOTAL_SPEED_LIMIT = SettingSpec(R.string.download_total_speed_limit_title, Icons.Rounded.Speed)
    val WIFI_SPEED_LIMIT = SettingSpec(R.string.download_wifi_speed_limit_title, Icons.Rounded.Wifi)
    val CELLULAR_SPEED_LIMIT = SettingSpec(R.string.download_cellular_speed_limit_title, Icons.Rounded.SignalCellularAlt)
    val RETRY_ENABLED = SettingSpec(R.string.download_retry_enabled_title, Icons.Rounded.RestartAlt, R.string.download_retry_enabled_summary)
    val RETRY_UNRECOVERABLE = SettingSpec(R.string.download_retry_unrecoverable_title, Icons.Rounded.Storage, R.string.download_retry_unrecoverable_summary)
    val RETRY_COUNT = SettingSpec(R.string.download_retry_count_title, Icons.Rounded.Numbers)
    val RETRY_INTERVAL = SettingSpec(R.string.download_retry_interval_title, Icons.Rounded.HourglassEmpty)
    val IGNORE_BATTERY_OPT = SettingSpec(R.string.download_ignore_battery_opt_title, Icons.Rounded.BatterySaver, R.string.download_ignore_battery_opt_summary)
    val GRANT_ALL_FILES_ACCESS = SettingSpec(
        R.string.download_grant_all_files_access_title, Icons.Rounded.Folder, R.string.download_grant_all_files_access_summary,
        isAvailable = { !BuildConfig.IS_FOSS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R }
    )

    val APPEARANCE_SECTION = SettingsGroupSpec(R.string.download_appearance_section, APPEARANCE)
    val LOCATION = SettingsGroupSpec(R.string.download_section_location, SAVED_LOCATIONS, CATEGORIZE)
    val GENERAL = SettingsGroupSpec(R.string.download_section_general, DUPLICATE_HANDLING, QUICK_DOWNLOAD, QUICK_DOWNLOAD_IMAGES, DETECT_MEGA, KEEP_SCREEN_ON)
    val HISTORY = SettingsGroupSpec(R.string.download_section_history, HISTORY_NORMAL, HISTORY_INCOGNITO)
    val NETWORK = SettingsGroupSpec(R.string.download_section_network, UNMETERED_ONLY, MULTI_NETWORK)
    val SCHEDULING = SettingsGroupSpec(R.string.download_section_scheduling, SCHEDULE_ENABLED, SCHEDULE_START, SCHEDULE_END, SCHEDULE_PAUSE_LOW_BATTERY)
    val CONCURRENT_SECTION = SettingsGroupSpec(R.string.download_section_concurrent, CONCURRENT)
    val SPEED_LIMIT_SECTION = SettingsGroupSpec(R.string.download_section_speed_limit, SPEED_LIMIT, TOTAL_SPEED_LIMIT, WIFI_SPEED_LIMIT, CELLULAR_SPEED_LIMIT)
    val RETRY = SettingsGroupSpec(R.string.download_section_retry, RETRY_ENABLED, RETRY_UNRECOVERABLE, RETRY_COUNT, RETRY_INTERVAL)
    val PERMISSIONS = SettingsGroupSpec(R.string.download_section_permissions, IGNORE_BATTERY_OPT, GRANT_ALL_FILES_ACCESS)

    val groups = listOf(
        LOCATION, GENERAL, HISTORY, NETWORK, SCHEDULING, CONCURRENT_SECTION,
        SPEED_LIMIT_SECTION, RETRY, PERMISSIONS
    )
}
