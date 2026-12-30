package com.fluxget.manager.userscripts
import com.fluxget.manager.ui.FluxGetDropdownMenu
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Update

import com.fluxget.manager.R

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fluxget.manager.ui.listscreen.ListMenuItem
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import androidx.compose.material.icons.Icons

@Composable
fun UserScriptActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCheckUpdateActive: () -> Unit,
    onCheckUpdateAll: () -> Unit,
    onForceUpdateActive: () -> Unit,
    onForceUpdateAll: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Rounded.Update, stringResource(R.string.user_scripts_check_update_active), false) { onDismiss(); onCheckUpdateActive() }
        ListMenuItem(Icons.Rounded.Update, stringResource(R.string.user_scripts_check_update_all), false) { onDismiss(); onCheckUpdateAll() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Rounded.RestartAlt, stringResource(R.string.user_scripts_force_update_active), false) { onDismiss(); onForceUpdateActive() }
        ListMenuItem(Icons.Rounded.RestartAlt, stringResource(R.string.user_scripts_force_update_all), false) { onDismiss(); onForceUpdateAll() }
    }
}

@Composable
fun UserScriptItemOptionsMenu(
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
            ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.user_scripts_menu_copy_link), false) { onDismiss(); onCopyLink() }
            ListMenuItem(Icons.Rounded.Share, stringResource(R.string.user_scripts_menu_share_link), false) { onDismiss(); onShareLink() }
        }
    }
}
