package com.fluxget.manager.settings

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.preference.PreferenceManager
import com.fluxget.manager.settings.datasaver.DataSaverExceptionActivity
import com.fluxget.manager.settings.desktopmode.DesktopModeActivity
import com.fluxget.manager.settings.site.SiteSettingsScreen
import com.fluxget.manager.settings.site.SiteSettingsUiState
import com.fluxget.manager.settings.sitepermissions.SitePermissionActivity
import com.fluxget.manager.settings.sitepermissions.SitePermissionDatabase
import com.fluxget.manager.settings.sitepermissions.SitePermissionManager
import com.fluxget.manager.settings.webtheme.WebThemeActivity

@Composable
fun SiteSettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }

    fun behaviorFor(type: String): String = SitePermissionManager.defaultBehavior(activity, type)

    fun desktopModeSaveState(): String =
        prefs.getString(DesktopModeActivity.PREF_DESKTOP_MODE_SAVE_STATE, DesktopModeActivity.VALUE_SAVE_STATE) ?: DesktopModeActivity.VALUE_SAVE_STATE

    fun webThemeSaveState(): String =
        prefs.getString(WebThemeActivity.PREF_WEB_THEME_SAVE_STATE, WebThemeActivity.VALUE_DO_NOT_SAVE) ?: WebThemeActivity.VALUE_DO_NOT_SAVE

    val uiState = remember {
        SiteSettingsUiState(
            initialCameraBehavior = behaviorFor(SitePermissionDatabase.TYPE_CAMERA),
            initialMicBehavior = behaviorFor(SitePermissionDatabase.TYPE_MIC),
            initialLocationBehavior = behaviorFor(SitePermissionDatabase.TYPE_LOCATION),
            initialNotificationsBehavior = behaviorFor(SitePermissionDatabase.TYPE_NOTIFICATION),
            initialClipboardBehavior = behaviorFor(SitePermissionDatabase.TYPE_CLIPBOARD),
            initialDesktopModeSaveState = desktopModeSaveState(),
            initialWebThemeSaveState = webThemeSaveState(),
            initialOpenInAppBehavior = behaviorFor(SitePermissionDatabase.TYPE_OPEN_IN_APP)
        )
    }

    fun openPermission(type: String) {
        activity.startActivity(Intent(activity, SitePermissionActivity::class.java).putExtra(SitePermissionActivity.EXTRA_TYPE, type))
    }

    OnResume {
        uiState.cameraBehavior = behaviorFor(SitePermissionDatabase.TYPE_CAMERA)
        uiState.micBehavior = behaviorFor(SitePermissionDatabase.TYPE_MIC)
        uiState.locationBehavior = behaviorFor(SitePermissionDatabase.TYPE_LOCATION)
        uiState.notificationsBehavior = behaviorFor(SitePermissionDatabase.TYPE_NOTIFICATION)
        uiState.clipboardBehavior = behaviorFor(SitePermissionDatabase.TYPE_CLIPBOARD)
        uiState.desktopModeSaveState = desktopModeSaveState()
        uiState.webThemeSaveState = webThemeSaveState()
        uiState.openInAppBehavior = behaviorFor(SitePermissionDatabase.TYPE_OPEN_IN_APP)
    }

    SiteSettingsScreen(
        state = uiState,
        onCameraClick = { openPermission(SitePermissionDatabase.TYPE_CAMERA) },
        onMicClick = { openPermission(SitePermissionDatabase.TYPE_MIC) },
        onLocationClick = { openPermission(SitePermissionDatabase.TYPE_LOCATION) },
        onNotificationsClick = { openPermission(SitePermissionDatabase.TYPE_NOTIFICATION) },
        onClipboardClick = { openPermission(SitePermissionDatabase.TYPE_CLIPBOARD) },
        onOpenInAppClick = { openPermission(SitePermissionDatabase.TYPE_OPEN_IN_APP) },
        onDesktopModeClick = { activity.startActivity(Intent(activity, DesktopModeActivity::class.java)) },
        onWebThemeClick = { activity.startActivity(Intent(activity, WebThemeActivity::class.java)) },
        onDataSaverClick = { activity.startActivity(Intent(activity, DataSaverExceptionActivity::class.java)) }
    )
}
