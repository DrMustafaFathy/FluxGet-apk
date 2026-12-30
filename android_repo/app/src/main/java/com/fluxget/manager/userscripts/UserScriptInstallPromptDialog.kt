package com.fluxget.manager.userscripts

import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.theme.LocalFluxGetColors

data class UserScriptInstallPromptRequest(
    val url: String,
    val scriptName: String? = null,
    val isInstalling: Boolean = false,
    val onConfirm: () -> Unit,
    val onCancel: () -> Unit
)

@Composable
internal fun UserScriptInstallPromptDialog(
    request: UserScriptInstallPromptRequest,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current

    FluxGetDialog(
        title = stringResource(R.string.user_script_install_prompt_title),
        cancelable = !request.isInstalling,
        onDismiss = { if (!request.isInstalling) { onDismiss(); request.onCancel() } },
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.user_script_install_prompt_cancel), enabled = !request.isInstalling) { onDismiss(); request.onCancel() }
                if (request.isInstalling) {
                    CircularProgressIndicator(modifier = Modifier.padding(horizontal = 16.dp).size(18.dp), color = colors.primary, strokeWidth = 2.dp)
                } else {
                    FluxGetDialogButton(stringResource(R.string.user_script_install_prompt_install)) { request.onConfirm() }
                }
            }
        }
    ) {
        Text(
            stringResource(R.string.user_script_install_prompt_message, request.scriptName ?: request.url),
            color = colors.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
