package com.fluxget.manager.blocker
import com.fluxget.manager.ui.FluxGetDropdownMenu
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Update

import com.fluxget.manager.R

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fluxget.manager.ui.listscreen.ListMenuItem
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import androidx.compose.material.icons.Icons

@Composable
fun WebsiteBlockerActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCheckUpdateActive: () -> Unit,
    onCheckUpdateAll: () -> Unit,
    onForceUpdateActive: () -> Unit,
    onForceUpdateAll: () -> Unit,
    onRecompile: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Rounded.Update, stringResource(R.string.filter_list_check_update_active), false) { onDismiss(); onCheckUpdateActive() }
        ListMenuItem(Icons.Rounded.Update, stringResource(R.string.filter_list_check_update_all), false) { onDismiss(); onCheckUpdateAll() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Rounded.RestartAlt, stringResource(R.string.filter_list_force_update_active), false) { onDismiss(); onForceUpdateActive() }
        ListMenuItem(Icons.Rounded.RestartAlt, stringResource(R.string.filter_list_force_update_all), false) { onDismiss(); onForceUpdateAll() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Rounded.Cached, stringResource(R.string.website_blocker_menu_recompile), false) { onDismiss(); onRecompile() }
    }
}
