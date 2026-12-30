package com.fluxget.manager.ui.status

import com.fluxget.manager.ui.FluxGetDropdownMenu
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.listscreen.ListMenuItem
import com.fluxget.manager.ui.theme.LocalFluxGetColors

data class UpdateProgressUi(
    val title: String,
    val totalCount: Int,
    val processedCount: Int = 0,
    val statusText: String = "",
    val currentListName: String = ""
)

data class UpdateResultUi(
    val title: String,
    val message: String,
    val onCompile: (() -> Unit)? = null
)

fun formatElapsedSeconds(totalSeconds: Long): String {
    val m = totalSeconds / 60L
    val s = totalSeconds % 60L
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> "${count / 1_000_000L}M"
    count >= 1_000L -> "${count / 1_000L}k"
    else -> count.toString()
}

@Composable
fun UpdateProgressDialog(progress: UpdateProgressUi?, onCancel: () -> Unit) {
    if (progress == null) return
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = progress.title,
        onDismiss = {},
        cancelable = false,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onCancel)
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            LinearProgressIndicator(
                progress = { progress.processedCount.toFloat() / progress.totalCount.toFloat().coerceAtLeast(1f) },
                modifier = Modifier.fillMaxWidth(),
                color = colors.primary,
                trackColor = colors.surfaceVariant
            )
            Text(
                stringResource(R.string.filter_list_update_progress_counter, progress.processedCount, progress.totalCount),
                color = colors.onSurface, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)
            )
            Text(progress.statusText, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            if (progress.currentListName.isNotEmpty()) {
                Text(progress.currentListName, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
fun UpdateResultDialog(result: UpdateResultUi?, onDismiss: () -> Unit) {
    if (result == null) return
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = result.title,
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                if (result.onCompile != null) {
                    FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                    FluxGetDialogButton(stringResource(R.string.shared_back_dialog_compile)) { onDismiss(); result.onCompile.invoke() }
                } else {
                    FluxGetDialogButton(stringResource(R.string.action_ok), onClick = onDismiss)
                }
            }
        }
    ) {
        Text(result.message, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
fun FilterListItemOptionsMenu(
    expanded: Boolean,
    isLocal: Boolean,
    onDismiss: () -> Unit,
    onCheckUpdate: () -> Unit,
    onForceUpdate: () -> Unit,
    onRemove: () -> Unit,
    onCopyName: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        if (!isLocal) {
            ListMenuItem(Icons.Rounded.Update, stringResource(R.string.filter_list_menu_check_update), false) { onDismiss(); onCheckUpdate() }
            ListMenuItem(Icons.Rounded.RestartAlt, stringResource(R.string.filter_list_menu_force_update), false) { onDismiss(); onForceUpdate() }
            HorizontalDivider(color = colors.divider)
        }
        ListMenuItem(Icons.Rounded.Delete, stringResource(R.string.filter_list_menu_remove), false) { onDismiss(); onRemove() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.filter_list_menu_copy_name), false) { onDismiss(); onCopyName() }
        if (!isLocal) {
            ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.filter_list_menu_copy_link), false) { onDismiss(); onCopyLink() }
            ListMenuItem(Icons.Rounded.Share, stringResource(R.string.filter_list_menu_share_link), false) { onDismiss(); onShareLink() }
        }
    }
}
