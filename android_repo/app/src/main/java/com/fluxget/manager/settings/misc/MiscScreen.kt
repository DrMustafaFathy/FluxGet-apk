package com.fluxget.manager.settings.misc
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.settings.common.SettingsGroup

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.settings.common.SettingsRow
import com.fluxget.manager.settings.common.SettingsScreenScaffold
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetSwitch
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
private fun RerunSetupConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = stringResource(R.string.rerun_setup_confirm_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), color = colors.secondaryText, onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                FluxGetDialogButton(stringResource(R.string.action_rerun), onClick = onConfirm)
            }
        }
    ) {
        Text(
            stringResource(R.string.rerun_setup_confirm_message),
            color = colors.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun RestartEngineConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = stringResource(R.string.network_restart_confirm_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), color = colors.secondaryText, onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                FluxGetDialogButton(stringResource(R.string.restart_required_confirm), onClick = onConfirm)
            }
        }
    ) {
        Text(
            stringResource(R.string.network_restart_confirm_message),
            color = colors.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun MiscScreen(
    state: MiscUiState,
    onDefaultBrowserClick: () -> Unit,
    onNetworkAutoRecoveryClick: () -> Unit,
    onRestartEngineClick: () -> Unit,
    onRestartEngineConfirm: () -> Unit,
    onRerunSetupClick: () -> Unit,
    onRerunSetupConfirm: () -> Unit
) {
    SettingsScreenScaffold(
        overlay = {
            if (state.rerunSetupConfirmDialogOpen) {
                RerunSetupConfirmDialog(
                    onConfirm = onRerunSetupConfirm,
                    onDismiss = { state.rerunSetupConfirmDialogOpen = false }
                )
            }
            if (state.restartEngineConfirmDialogOpen) {
                RestartEngineConfirmDialog(
                    onConfirm = onRestartEngineConfirm,
                    onDismiss = { state.restartEngineConfirmDialogOpen = false }
                )
            }
        }
    ) {
        SettingsGroup(MiscSettings.APP) {
            SettingsRow(
                MiscSettings.DEFAULT_BROWSER,
                onClick = onDefaultBrowserClick,
                summary = state.defaultBrowserSummary
            )
        }

        SettingsGroup(MiscSettings.NETWORK) {
            SettingsRow(
                MiscSettings.AUTO_RECOVERY,
                onClick = onNetworkAutoRecoveryClick,
                trailing = { FluxGetSwitch(checked = state.networkAutoRecovery) }
            )
            SettingsRow(MiscSettings.RESTART_ENGINE, onClick = onRestartEngineClick)
        }

        SettingsGroup(MiscSettings.SETUP) {
            SettingsRow(MiscSettings.RERUN_SETUP, onClick = onRerunSetupClick)
        }
    }
}
