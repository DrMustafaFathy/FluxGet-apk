package com.fluxget.manager.downloads
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Link

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.browser.sheets.ActionSheetRow
import com.fluxget.manager.settings.downloads.DownloadSettingsKeys
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogCancelFooter
import androidx.compose.material.icons.Icons
import com.fluxget.manager.util.get

data class DownloadConflictDialogRequest(
    val onAddDuplicate: () -> Unit,
    val onOverride: () -> Unit,
    val onRename: () -> Unit,
    val onUpdateLink: (() -> Unit)? = null
)

internal fun hasUnfinishedDownloadNamed(filename: String): Boolean =
    FluxGetDownloadManager.downloadsFlow.value.any { it.status in DownloadStatus.NOT_FINISHED && it.filename == filename }

internal fun resolveDownloadConflict(
    context: Context,
    existingFinished: Boolean,
    request: DownloadConflictDialogRequest
): DownloadConflictDialogRequest? {
    if (!existingFinished) return request
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    return when (prefs[DownloadSettingsKeys.DUPLICATE_HANDLING]) {
        DownloadSettingsKeys.DUPLICATE_ADD -> {
            request.onAddDuplicate()
            null
        }
        DownloadSettingsKeys.DUPLICATE_OVERWRITE -> {
            request.onOverride()
            null
        }
        else -> request
    }
}

@Composable
internal fun DownloadConflictDialog(request: DownloadConflictDialogRequest, onDismiss: () -> Unit) {
    FluxGetDialog(
        title = stringResource(R.string.download_conflict_title),
        onDismiss = onDismiss,
        footer = { FluxGetDialogCancelFooter(onDismiss) }
    ) {
        request.onUpdateLink?.let { onUpdateLink ->
            ActionSheetRow(Icons.Rounded.Link, stringResource(R.string.download_conflict_update_link)) { onDismiss(); onUpdateLink() }
        }
        ActionSheetRow(Icons.Rounded.Download, stringResource(R.string.download_conflict_add_duplicate)) { onDismiss(); request.onAddDuplicate() }
        ActionSheetRow(Icons.Outlined.Save, stringResource(R.string.download_conflict_override)) { onDismiss(); request.onOverride() }
        ActionSheetRow(Icons.Rounded.FormatSize, stringResource(R.string.download_conflict_rename)) { onDismiss(); request.onRename() }
    }
}
