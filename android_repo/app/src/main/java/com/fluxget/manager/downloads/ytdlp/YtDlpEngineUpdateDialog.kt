package com.fluxget.manager.downloads.ytdlp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import kotlinx.coroutines.launch

@Composable
fun YtDlpEngineUpdateDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalFluxGetColors.current
    val scope = rememberCoroutineScope()

    var version by remember { mutableStateOf<String?>(null) }
    var loadingVersion by remember { mutableStateOf(true) }
    var updating by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val installed = YtDlpEngine.getInstalledVersion(context)
        version = installed
        if (installed.isNullOrBlank()) {
            val err = YtDlpEngine.getLastInitError()?.takeIf { it.isNotBlank() }
            if (err != null) {
                isError = true
                statusMessage = err
            }
        }
        loadingVersion = false
    }

    FluxGetDialog(
        title = stringResource(R.string.ytdlp_engine_dialog_title),
        onDismiss = { if (!updating) onDismiss() },
        cancelable = !updating,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(
                    label = stringResource(R.string.action_cancel),
                    enabled = !updating,
                    onClick = onDismiss
                )
                FluxGetDialogButton(
                    label = stringResource(R.string.ytdlp_engine_update_action),
                    enabled = !updating,
                    onClick = {
                        updating = true
                        statusMessage = null
                        isError = false
                        scope.launch {
                            when (val result = YtDlpEngine.updateEngine(context)) {
                                is YtDlpUpdateResult.Updated -> {
                                    version = result.version
                                    statusMessage = context.getString(R.string.ytdlp_engine_update_done, result.version)
                                }
                                is YtDlpUpdateResult.UpToDate -> {
                                    version = result.version
                                    statusMessage = context.getString(R.string.ytdlp_engine_update_up_to_date, result.version)
                                }
                                is YtDlpUpdateResult.Failure -> {
                                    isError = true
                                    statusMessage = context.getString(R.string.ytdlp_engine_update_failed, result.message)
                                }
                            }
                            updating = false
                        }
                    }
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.ytdlp_engine_version_label),
                color = colors.secondaryText,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    loadingVersion -> stringResource(R.string.ytdlp_status_preparing)
                    !version.isNullOrBlank() -> version.orEmpty()
                    else -> stringResource(R.string.ytdlp_engine_version_unknown)
                },
                color = colors.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.ytdlp_engine_update_summary),
                color = colors.secondaryText,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            if (updating) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = colors.primary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.ytdlp_engine_updating),
                        color = colors.onSurface,
                        fontSize = 13.sp
                    )
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = statusMessage.orEmpty(),
                    color = if (isError) colors.colorError else colors.primary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
