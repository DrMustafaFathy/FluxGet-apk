package com.fluxget.manager.settings.downloads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.downloads.SPEED_LIMIT_UNIT_KB
import com.fluxget.manager.downloads.SPEED_LIMIT_UNIT_MB
import com.fluxget.manager.settings.common.SettingsPickerOptionBottomSpacing
import com.fluxget.manager.settings.common.SettingsPickerOptionContentPadding
import com.fluxget.manager.settings.common.SettingsSection
import com.fluxget.manager.settings.common.dialogSectionBackground
import com.fluxget.manager.ui.CheckSlot
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogActionFooter
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.FluxGetDropdownMenu
import com.fluxget.manager.ui.FluxGetDropdownTextItem
import com.fluxget.manager.ui.FluxGetOutlinedTextField
import com.fluxget.manager.ui.SelectableCard
import com.fluxget.manager.ui.theme.LocalFluxGetColors

private val OptionContentPadding = SettingsPickerOptionContentPadding
private val OptionBottomSpacing = SettingsPickerOptionBottomSpacing

@Composable
fun DuplicateHandlingDialog(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(title = stringResource(R.string.download_duplicate_handling_title), onDismiss = onDismiss) {
        data class Option(val key: String, val titleRes: Int, val descRes: Int)
        listOf(
            Option(DownloadSettingsKeys.DUPLICATE_ASK, R.string.download_duplicate_handling_ask, R.string.download_duplicate_handling_ask_desc),
            Option(DownloadSettingsKeys.DUPLICATE_ADD, R.string.download_duplicate_handling_add, R.string.download_duplicate_handling_add_desc),
            Option(DownloadSettingsKeys.DUPLICATE_OVERWRITE, R.string.download_duplicate_handling_overwrite, R.string.download_duplicate_handling_overwrite_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

internal fun duplicateHandlingLabelRes(value: String): Int = when (value) {
    DownloadSettingsKeys.DUPLICATE_ADD -> R.string.download_duplicate_handling_add
    DownloadSettingsKeys.DUPLICATE_OVERWRITE -> R.string.download_duplicate_handling_overwrite
    else -> R.string.download_duplicate_handling_ask
}

@Composable
private fun NumberEntryDialog(
    title: String,
    message: String,
    hint: String,
    initialValue: Int,
    minValue: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var text by remember { mutableStateOf(initialValue.toString()) }

    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                FluxGetDialogButton(stringResource(R.string.action_ok)) { onConfirm(text.toIntOrNull()?.coerceAtLeast(minValue) ?: initialValue) }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(message, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
            SettingsSection(colors.dialogSectionBackground) {
                Column(Modifier.padding(16.dp)) {
                    FluxGetOutlinedTextField(
                        value = text,
                        onValueChange = { new -> if (new.all { it.isDigit() }) text = new },
                        label = { Text(hint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
fun RetryCountDialog(current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    NumberEntryDialog(
        title = stringResource(R.string.download_retry_count_dialog_title),
        message = stringResource(R.string.download_retry_count_dialog_message),
        hint = stringResource(R.string.download_retry_count_dialog_hint),
        initialValue = current,
        minValue = 0,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
fun RetryIntervalDialog(current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    NumberEntryDialog(
        title = stringResource(R.string.download_retry_interval_dialog_title),
        message = stringResource(R.string.download_retry_interval_dialog_message),
        hint = stringResource(R.string.download_retry_interval_dialog_hint),
        initialValue = current,
        minValue = 1,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
fun SpeedLimitDialog(
    currentAmount: Int,
    currentUnit: String,
    onConfirm: (amount: Int, unit: String) -> Unit,
    onDismiss: () -> Unit,
    titleRes: Int = R.string.download_speed_limit_dialog_title
) {
    val colors = LocalFluxGetColors.current
    var amountText by remember { mutableStateOf(if (currentAmount > 0) currentAmount.toString() else "") }
    var unit by remember { mutableStateOf(currentUnit) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    FluxGetDialog(
        title = stringResource(titleRes),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                FluxGetDialogButton(stringResource(R.string.action_ok)) { onConfirm(amountText.toIntOrNull()?.coerceAtLeast(0) ?: 0, unit) }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(
                stringResource(R.string.download_speed_limit_dialog_message),
                color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)
            )
            SettingsSection(colors.dialogSectionBackground) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    FluxGetOutlinedTextField(
                        value = amountText,
                        onValueChange = { new -> if (new.all { it.isDigit() }) amountText = new },
                        label = { Text(stringResource(R.string.download_speed_limit_dialog_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.padding(start = 8.dp)) {
                        val unitLabel = stringResource(if (unit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { unitMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(unitLabel, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Icon(
                                Icons.Rounded.ArrowDownward, contentDescription = null,
                                tint = colors.iconTint, modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        FluxGetDropdownMenu(
                            expanded = unitMenuExpanded,
                            onDismissRequest = { unitMenuExpanded = false }
                        ) {
                            FluxGetDropdownTextItem(stringResource(R.string.speed_limit_unit_kb)) { unit = SPEED_LIMIT_UNIT_KB; unitMenuExpanded = false }
                            FluxGetDropdownTextItem(stringResource(R.string.speed_limit_unit_mb)) { unit = SPEED_LIMIT_UNIT_MB; unitMenuExpanded = false }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MultiNetworkWarningDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = stringResource(R.string.download_multi_network_warning_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.download_multi_network_warning_enable),
                onPositive = onConfirm
            )
        }
    ) {
        Text(
            text = stringResource(R.string.download_multi_network_warning_message),
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
    }
}
