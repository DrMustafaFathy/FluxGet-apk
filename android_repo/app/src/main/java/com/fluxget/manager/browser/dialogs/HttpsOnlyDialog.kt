package com.fluxget.manager.browser.dialogs

import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.theme.LocalFluxGetColors

class HttpsOnlyRequest(
    val host: String,
    private val onProceed: () -> Unit,
    private val onCancel: () -> Unit
) {
    private var completed = false

    fun proceed() {
        if (completed) return
        completed = true
        onProceed()
    }

    fun cancel() {
        if (completed) return
        completed = true
        onCancel()
    }
}

@Composable
internal fun HttpsOnlyDialog(request: HttpsOnlyRequest, onDismiss: () -> Unit) {
    val colors = LocalFluxGetColors.current

    DisposableEffect(request) { onDispose { request.cancel() } }

    FluxGetDialog(
        title = stringResource(R.string.https_only_blocked_title),
        onDismiss = { request.cancel(); onDismiss() },
        footer = {
            FluxGetDialogFooter {
                TextButton(
                    onClick = { request.proceed(); onDismiss() },
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        stringResource(R.string.https_only_blocked_proceed),
                        color = colors.colorError,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End
                    )
                }
                FluxGetDialogButton(stringResource(R.string.action_cancel)) { request.cancel(); onDismiss() }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.https_only_blocked_message, request.host),
                color = colors.onSurface,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
