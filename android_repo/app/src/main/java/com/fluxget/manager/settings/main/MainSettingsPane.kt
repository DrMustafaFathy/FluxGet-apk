package com.fluxget.manager.settings.main

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import com.fluxget.manager.downloads.DownloadAppearanceKeys
import com.fluxget.manager.downloads.DownloadNotificationHelper
import com.fluxget.manager.settings.OnResume
import com.fluxget.manager.settings.SettingsActivity
import com.fluxget.manager.settings.SettingsDestination
import com.fluxget.manager.settings.downloads.DownloadSettingsUiState
import com.fluxget.manager.ui.LiveUpdatesGuideSheet
import com.fluxget.manager.ui.theme.AppearancePrefs
import com.fluxget.manager.util.LocaleHelper
import com.fluxget.manager.util.get
import com.fluxget.manager.util.ignoreErrors

@Composable
fun MainSettingsPane(
    activity: SettingsActivity,
    versionName: String,
    selected: SettingsDestination?,
    onSearchClick: () -> Unit,
    onDestinationClick: (SettingsDestination) -> Unit
) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var downloadState by remember { mutableStateOf(DownloadSettingsUiState(activity)) }
    var theme by remember { mutableStateOf(prefs[AppearancePrefs.THEME]) }
    var language by remember {
        mutableStateOf(
            prefs.getString(LocaleHelper.PREF_APP_LANGUAGE, LocaleHelper.LANGUAGE_SYSTEM)
                ?: LocaleHelper.LANGUAGE_SYSTEM
        )
    }
    var notifLiveUpdate by remember {
        mutableStateOf(prefs.getBoolean(DownloadAppearanceKeys.NOTIF_LIVE_UPDATE, true))
    }
    var canPostLiveUpdates by remember {
        mutableStateOf(DownloadNotificationHelper.canPostLiveUpdates(activity))
    }
    var showLiveUpdatesGuide by remember { mutableStateOf(false) }

    fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && DownloadNotificationHelper.supportsLiveUpdates() && !DownloadNotificationHelper.canPostLiveUpdates(activity)) {
            showLiveUpdatesGuide = true
        }
        canPostLiveUpdates = DownloadNotificationHelper.canPostLiveUpdates(activity)
    }

    fun requestLiveUpdatesGuidance() {
        if (!notificationsGranted() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ignoreErrors { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        } else if (DownloadNotificationHelper.supportsLiveUpdates() && !DownloadNotificationHelper.canPostLiveUpdates(activity)) {
            showLiveUpdatesGuide = true
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            ignoreErrors {
                activity.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            downloadState.addSavedLocation(uri)
        }
    }

    fun openFolderPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        folderPickerLauncher.launch(intent)
    }

    OnResume {
        downloadState = DownloadSettingsUiState(activity)
        theme = prefs[AppearancePrefs.THEME]
        language = prefs.getString(LocaleHelper.PREF_APP_LANGUAGE, LocaleHelper.LANGUAGE_SYSTEM)
            ?: LocaleHelper.LANGUAGE_SYSTEM
        notifLiveUpdate = prefs.getBoolean(DownloadAppearanceKeys.NOTIF_LIVE_UPDATE, true)
        canPostLiveUpdates = DownloadNotificationHelper.canPostLiveUpdates(activity)
    }

    MainSettingsScreen(
        versionName = versionName,
        selected = selected,
        downloadState = downloadState,
        theme = theme,
        language = language,
        supportsLiveUpdates = DownloadNotificationHelper.supportsLiveUpdates(),
        notifLiveUpdate = notifLiveUpdate,
        canPostLiveUpdates = canPostLiveUpdates,
        onSearchClick = onSearchClick,
        onDestinationClick = onDestinationClick,
        onPickDownloadFolder = ::openFolderPicker,
        onToggleLiveUpdates = {
            val next = !notifLiveUpdate
            prefs.edit().putBoolean(DownloadAppearanceKeys.NOTIF_LIVE_UPDATE, next).apply()
            notifLiveUpdate = next
            if (next) requestLiveUpdatesGuidance()
        },
        onOpenLiveUpdatesSettings = {
            requestLiveUpdatesGuidance()
        },
        onThemeSelected = { newTheme ->
            activity.captureAndRecreate(newTheme)
        },
        onLanguageSelected = { newLanguage ->
            activity.captureAndApplyLanguage(newLanguage)
        }
    )

    if (showLiveUpdatesGuide) {
        LiveUpdatesGuideSheet(
            onOpenSettings = { DownloadNotificationHelper.openLiveUpdatesSettings(activity) },
            onDismiss = { showLiveUpdatesGuide = false }
        )
    }
}
