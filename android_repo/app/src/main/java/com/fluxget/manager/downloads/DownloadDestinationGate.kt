package com.fluxget.manager.downloads

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.base.FluxGetActivity
import com.fluxget.manager.settings.SettingsActivity
import com.fluxget.manager.settings.downloads.DownloadSettingsKeys
import com.fluxget.manager.ui.ConfirmDialogHostActivity
import com.fluxget.manager.ui.listscreen.ConfirmDialogConfig

internal object DownloadDestinationGate {

    fun isNetworkMetered(context: Context): Boolean =
        context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == true

    fun confirmMeteredIfNeeded(
        context: Context,
        unmeteredOnly: Boolean,
        startPaused: Boolean = false,
        scheduledStartAtMillis: Long = 0L,
        onCancel: () -> Unit = {},
        onProceed: (effectiveUnmeteredOnly: Boolean) -> Unit
    ): Boolean {
        if (startPaused || scheduledStartAtMillis > 0L || !unmeteredOnly || !isNetworkMetered(context)) {
            return false
        }
        val dialogHost = context as? ConfirmDialogHostActivity ?: return false
        dialogHost.confirmDialogConfig = ConfirmDialogConfig(
            title = context.getString(R.string.download_metered_warning_title),
            message = context.getString(R.string.download_metered_warning_message),
            positiveLabel = context.getString(R.string.download_metered_download_now),
            onPositive = { onProceed(false) },
            negativeLabel = context.getString(R.string.download_metered_wait_unmetered),
            onNegative = { onProceed(true) },
            neutralLabel = context.getString(R.string.action_cancel),
            onNeutral = onCancel,
            onCancel = onCancel
        )
        return true
    }

    fun blocks(
        context: Context,
        locationMode: String,
        customLocationUri: String?,
        retry: (locationMode: String, customLocationUri: String?) -> Unit
    ): Boolean {
        val dialogHost = context as? ConfirmDialogHostActivity
        if (!DownloadFileHelper.isCustomLocationAccessible(context, locationMode, customLocationUri)) {
            if (dialogHost != null) {
                dialogHost.confirmDialogConfig = invalidLocationDialog(context) { retry(DownloadSettingsKeys.MODE_DEFAULT, null) }
            } else {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context.applicationContext, R.string.download_location_fallback, Toast.LENGTH_LONG).show()
                }
                retry(DownloadSettingsKeys.MODE_DEFAULT, null)
            }
            return true
        }
        if (locationMode == DownloadSettingsKeys.MODE_CUSTOM) return false
        if (!DownloadFileHelper.needsLegacyStoragePermission(context)) return false
        val activity = context as? FluxGetActivity ?: return false
        dialogHost ?: return false
        dialogHost.confirmDialogConfig = ConfirmDialogConfig(
            title = context.getString(R.string.download_storage_permission_title),
            message = context.getString(R.string.download_storage_permission_message),
            positiveLabel = context.getString(R.string.action_allow),
            onPositive = {
                activity.requestLegacyStoragePermission { granted ->
                    if (granted) retry(locationMode, customLocationUri) else dialogHost.confirmDialogConfig = permissionDeniedDialog(activity)
                }
            },
            negativeLabel = context.getString(R.string.action_cancel)
        )
        return true
    }

    private fun permissionDeniedDialog(context: Context) = ConfirmDialogConfig(
        title = context.getString(R.string.download_storage_permission_title),
        message = context.getString(R.string.download_storage_permission_denied_message),
        positiveLabel = context.getString(R.string.action_open_settings),
        onPositive = {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
        },
        negativeLabel = context.getString(R.string.action_cancel)
    )

    private fun invalidLocationDialog(context: Context, onUseDefault: () -> Unit) = ConfirmDialogConfig(
        title = context.getString(R.string.download_location_invalid_title),
        message = context.getString(R.string.download_location_invalid_message),
        positiveLabel = context.getString(R.string.action_open_settings),
        onPositive = {
            context.startActivity(
                Intent(context, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, "download_settings")
            )
        },
        negativeLabel = context.getString(R.string.download_location_use_default_action),
        onNegative = {
            PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE.key, DownloadSettingsKeys.MODE_DEFAULT)
                .apply()
            onUseDefault()
        },
        neutralLabel = context.getString(R.string.action_cancel)
    )
}
