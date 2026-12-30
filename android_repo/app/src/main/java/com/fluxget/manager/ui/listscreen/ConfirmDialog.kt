package com.fluxget.manager.ui.listscreen

import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.theme.LocalFluxGetColors

data class ConfirmDialogConfig(
    val title: String,
    val message: String,
    val positiveLabel: String,
    val onPositive: () -> Unit = {},
    val negativeLabel: String? = null,
    val onNegative: () -> Unit = {},
    val neutralLabel: String? = null,
    val onNeutral: () -> Unit = {},
    val cancelable: Boolean = true,
    val onCancel: (() -> Unit)? = null
)

@Composable
fun ConfirmDialogHost(config: ConfirmDialogConfig?, onDismiss: () -> Unit) {
    if (config == null) return
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = config.title,
        onDismiss = { onDismiss(); config.onCancel?.invoke() },
        cancelable = config.cancelable,
        footer = {
            FluxGetDialogFooter {
                config.neutralLabel?.let { label ->
                    FluxGetDialogButton(label) { onDismiss(); config.onNeutral() }
                }
                config.negativeLabel?.let { label ->
                    FluxGetDialogButton(label) { onDismiss(); config.onNegative() }
                }
                FluxGetDialogButton(config.positiveLabel) { onDismiss(); config.onPositive() }
            }
        }
    ) {
        Text(config.message, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}
