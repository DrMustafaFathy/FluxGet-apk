package com.fluxget.manager.settings.downloads
import com.fluxget.manager.ui.FluxGetDropdownTextItem
import com.fluxget.manager.ui.FluxGetDropdownMenu
import com.fluxget.manager.settings.common.SettingsGroup
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.fluxget.manager.ui.FluxGetRadioButton
import com.fluxget.manager.ui.FluxGetOutlinedTextField
import com.fluxget.manager.ui.FluxGetSlider
import com.fluxget.manager.ui.FluxGetSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.downloads.DEFAULT_DOWNLOAD_PATH
import com.fluxget.manager.downloads.SPEED_LIMIT_UNIT_MB
import com.fluxget.manager.downloads.resolveStorageInfoText
import com.fluxget.manager.downloads.uriToDisplayPath
import com.fluxget.manager.settings.common.RowDivider
import com.fluxget.manager.settings.common.SettingsInfoIcon
import com.fluxget.manager.settings.common.SettingsRow
import com.fluxget.manager.settings.common.SettingsScreenScaffold
import com.fluxget.manager.settings.common.SettingsValueBadge
import com.fluxget.manager.settings.common.settingsSearchHighlight
import com.fluxget.manager.ui.theme.FluxGetColors
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import android.content.Context
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.material.icons.Icons
import com.fluxget.manager.settings.common.SettingSpec
import java.util.Calendar
import com.fluxget.manager.ui.theme.FluxGetRadius

@Composable
fun DownloadSettingsScreen(
    state: DownloadSettingsUiState,
    onPickFolder: () -> Unit,
    onScheduleTimeClick: (isStart: Boolean) -> Unit,
    onIgnoreBatteryOptClick: () -> Unit,
    onGrantAllFilesAccessClick: () -> Unit,
    onCustomizeClick: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current

    val storageInfoText = remember(state.locationMode, state.customUri) {
        resolveStorageInfoText(context, state.locationMode, state.customUri)
    }
    val scheduleStartText = remember(state.scheduleStartMinutes) { formatMinutesOfDay(context, state.scheduleStartMinutes) }
    val scheduleEndText = remember(state.scheduleEndMinutes) { formatMinutesOfDay(context, state.scheduleEndMinutes) }

    SettingsScreenScaffold(
        overlay = {
            when (state.openDialog) {
                DownloadSettingsDialog.RETRY_COUNT -> RetryCountDialog(
                    current = state.retryCount, onConfirm = { state.retryCount = it; state.openDialog = null }, onDismiss = { state.openDialog = null }
                )
                DownloadSettingsDialog.RETRY_INTERVAL -> RetryIntervalDialog(
                    current = state.retryInterval, onConfirm = { state.retryInterval = it; state.openDialog = null }, onDismiss = { state.openDialog = null }
                )
                DownloadSettingsDialog.SPEED_LIMIT -> SpeedLimitDialog(
                    currentAmount = state.speedLimitAmount, currentUnit = state.speedLimitUnit,
                    onConfirm = { amount, unit ->
                        state.speedLimitAmount = amount
                        state.speedLimitUnit = unit
                        state.openDialog = null
                    }, onDismiss = { state.openDialog = null }
                )
                DownloadSettingsDialog.TOTAL_SPEED_LIMIT -> SpeedLimitDialog(
                    currentAmount = state.totalSpeedLimitAmount, currentUnit = state.totalSpeedLimitUnit,
                    onConfirm = { amount, unit ->
                        state.totalSpeedLimitAmount = amount
                        state.totalSpeedLimitUnit = unit
                        state.openDialog = null
                    }, onDismiss = { state.openDialog = null }
                )
                DownloadSettingsDialog.WIFI_SPEED_LIMIT -> SpeedLimitDialog(
                    titleRes = R.string.download_wifi_speed_limit_title,
                    currentAmount = state.wifiSpeedLimitAmount, currentUnit = state.wifiSpeedLimitUnit,
                    onConfirm = { amount, unit ->
                        state.wifiSpeedLimitAmount = amount
                        state.wifiSpeedLimitUnit = unit
                        state.openDialog = null
                    }, onDismiss = { state.openDialog = null }
                )
                DownloadSettingsDialog.CELLULAR_SPEED_LIMIT -> SpeedLimitDialog(
                    titleRes = R.string.download_cellular_speed_limit_title,
                    currentAmount = state.cellularSpeedLimitAmount, currentUnit = state.cellularSpeedLimitUnit,
                    onConfirm = { amount, unit ->
                        state.cellularSpeedLimitAmount = amount
                        state.cellularSpeedLimitUnit = unit
                        state.openDialog = null
                    }, onDismiss = { state.openDialog = null }
                )
                DownloadSettingsDialog.DUPLICATE_HANDLING -> DuplicateHandlingDialog(
                    current = state.duplicateHandling, onSelect = { state.duplicateHandling = it; state.openDialog = null }, onDismiss = { state.openDialog = null }
                )
                DownloadSettingsDialog.MULTI_NETWORK_WARNING -> MultiNetworkWarningDialog(
                    onConfirm = { state.multiNetwork = true; state.openDialog = null },
                    onDismiss = { state.openDialog = null }
                )
                null -> {}
            }
        }
    ) {
        SettingsGroup(DownloadSettings.LOCATION) {
            val savedLocationsTitle = stringResource(DownloadSettings.SAVED_LOCATIONS.title)
            Column(Modifier.settingsSearchHighlight(savedLocationsTitle, colors.primary).padding(16.dp)) {
                DownloadLocationDropdown(mode = state.locationMode, colors = colors, onModeSelected = { if (state.selectLocationMode(it)) onPickFolder() })
                if (state.locationMode == DownloadSettingsKeys.MODE_CUSTOM) {
                    SavedLocationsList(
                        title = savedLocationsTitle,
                        locations = state.savedLocations,
                        selected = state.customUri,
                        colors = colors,
                        onSelect = { state.selectSavedLocation(it) },
                        onRemove = { state.removeSavedLocation(it) },
                        onAdd = onPickFolder
                    )
                } else {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .alpha(0.4f)
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(20.dp))
                        Text(
                            DEFAULT_DOWNLOAD_PATH, color = colors.onSurface, fontSize = 14.sp, fontFamily = FontFamily.Monospace,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
                Text(storageInfoText, color = colors.secondaryText, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.CATEGORIZE,
                onClick = { state.categorizeDownloads = !state.categorizeDownloads },
                trailing = { FluxGetSwitch(checked = state.categorizeDownloads) }
            )
        }

        SettingsGroup(DownloadSettings.GENERAL) {
            SettingsRow(
                DownloadSettings.DUPLICATE_HANDLING,
                onClick = { state.openDialog = DownloadSettingsDialog.DUPLICATE_HANDLING },
                valueLabel = stringResource(duplicateHandlingLabelRes(state.duplicateHandling))
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.QUICK_DOWNLOAD,
                onClick = { state.quickDownload = !state.quickDownload },
                trailing = { FluxGetSwitch(checked = state.quickDownload) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.QUICK_DOWNLOAD_IMAGES,
                onClick = { if (!state.quickDownload) state.quickDownloadImages = !state.quickDownloadImages },
                enabled = !state.quickDownload,
                trailing = { FluxGetSwitch(checked = state.quickDownloadImages && !state.quickDownload) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.DETECT_MEGA,
                onClick = { state.detectMegaLinks = !state.detectMegaLinks },
                trailing = { FluxGetSwitch(checked = state.detectMegaLinks) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.KEEP_SCREEN_ON,
                onClick = { state.keepScreenOn = !state.keepScreenOn },
                trailing = { FluxGetSwitch(checked = state.keepScreenOn) }
            )
        }

        SettingsGroup(DownloadSettings.HISTORY) {
            SettingsRow(
                DownloadSettings.HISTORY_NORMAL,
                onClick = { state.historyNormal = !state.historyNormal },
                trailing = { FluxGetSwitch(checked = state.historyNormal) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.HISTORY_INCOGNITO,
                onClick = { state.historyIncognito = !state.historyIncognito },
                trailing = { FluxGetSwitch(checked = state.historyIncognito) }
            )
        }

        SettingsGroup(DownloadSettings.NETWORK) {
            SettingsRow(
                DownloadSettings.UNMETERED_ONLY,
                onClick = { state.unmeteredOnly = !state.unmeteredOnly },
                trailing = { FluxGetSwitch(checked = state.unmeteredOnly) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.MULTI_NETWORK,
                onClick = {
                    if (!state.unmeteredOnly) {
                        if (state.multiNetwork) state.multiNetwork = false
                        else state.openDialog = DownloadSettingsDialog.MULTI_NETWORK_WARNING
                    }
                },
                enabled = !state.unmeteredOnly,
                trailing = { FluxGetSwitch(checked = state.multiNetwork && !state.unmeteredOnly) }
            )
        }

        SettingsGroup(DownloadSettings.SCHEDULING) {
            SettingsRow(
                DownloadSettings.SCHEDULE_ENABLED,
                onClick = { state.scheduleEnabled = !state.scheduleEnabled },
                infoDescription = stringResource(R.string.download_schedule_enabled_summary, scheduleStartText, scheduleEndText),
                trailing = { FluxGetSwitch(checked = state.scheduleEnabled) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.SCHEDULE_START,
                onClick = { if (state.scheduleEnabled) onScheduleTimeClick(true) },
                valueLabel = scheduleStartText,
                enabled = state.scheduleEnabled
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.SCHEDULE_END,
                onClick = { if (state.scheduleEnabled) onScheduleTimeClick(false) },
                valueLabel = scheduleEndText,
                enabled = state.scheduleEnabled
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.SCHEDULE_PAUSE_LOW_BATTERY,
                onClick = { state.schedulePauseLowBattery = !state.schedulePauseLowBattery },
                trailing = { FluxGetSwitch(checked = state.schedulePauseLowBattery) }
            )
        }

        SettingsGroup(DownloadSettings.CONCURRENT_SECTION) {
            SliderSettingsCard(
                DownloadSettings.CONCURRENT,
                value = state.concurrentDownloads,
                valueRange = 1..24,
                summary = state.concurrentDownloads.toString(),
                colors = colors,
                onValueChange = { state.concurrentDownloads = it }
            )
        }

        SettingsGroup(DownloadSettings.SPEED_LIMIT_SECTION) {
            val unitLabel = stringResource(if (state.speedLimitUnit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
            SettingsRow(
                DownloadSettings.SPEED_LIMIT,
                onClick = { state.openDialog = DownloadSettingsDialog.SPEED_LIMIT },
                valueLabel = if (state.speedLimitAmount <= 0) {
                    stringResource(R.string.download_speed_limit_unlimited)
                } else {
                    stringResource(R.string.download_speed_limit_value, state.speedLimitAmount, unitLabel)
                }
            )
            RowDivider(colors.divider)
            val totalUnitLabel = stringResource(if (state.totalSpeedLimitUnit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
            SettingsRow(
                DownloadSettings.TOTAL_SPEED_LIMIT,
                onClick = { state.openDialog = DownloadSettingsDialog.TOTAL_SPEED_LIMIT },
                valueLabel = if (state.totalSpeedLimitAmount <= 0) {
                    stringResource(R.string.download_speed_limit_unlimited)
                } else {
                    stringResource(R.string.download_speed_limit_value, state.totalSpeedLimitAmount, totalUnitLabel)
                }
            )
            RowDivider(colors.divider)
            val wifiUnitLabel = stringResource(if (state.wifiSpeedLimitUnit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
            SettingsRow(
                DownloadSettings.WIFI_SPEED_LIMIT,
                onClick = { state.openDialog = DownloadSettingsDialog.WIFI_SPEED_LIMIT },
                valueLabel = if (state.wifiSpeedLimitAmount <= 0) {
                    stringResource(R.string.download_speed_limit_unlimited)
                } else {
                    stringResource(R.string.download_speed_limit_value, state.wifiSpeedLimitAmount, wifiUnitLabel)
                }
            )
            RowDivider(colors.divider)
            val cellUnitLabel = stringResource(if (state.cellularSpeedLimitUnit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
            SettingsRow(
                DownloadSettings.CELLULAR_SPEED_LIMIT,
                onClick = { state.openDialog = DownloadSettingsDialog.CELLULAR_SPEED_LIMIT },
                valueLabel = if (state.cellularSpeedLimitAmount <= 0) {
                    stringResource(R.string.download_speed_limit_unlimited)
                } else {
                    stringResource(R.string.download_speed_limit_value, state.cellularSpeedLimitAmount, cellUnitLabel)
                }
            )
        }

        SettingsGroup(DownloadSettings.RETRY) {
            SettingsRow(
                DownloadSettings.RETRY_ENABLED,
                onClick = { state.retryEnabled = !state.retryEnabled },
                trailing = { FluxGetSwitch(checked = state.retryEnabled) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.RETRY_UNRECOVERABLE,
                onClick = { if (state.retryEnabled) state.retryUnrecoverable = !state.retryUnrecoverable },
                enabled = state.retryEnabled,
                trailing = { FluxGetSwitch(checked = state.retryUnrecoverable) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.RETRY_COUNT,
                onClick = { if (state.retryEnabled) state.openDialog = DownloadSettingsDialog.RETRY_COUNT },
                valueLabel = if (state.retryCount == 0) {
                    stringResource(R.string.download_retry_count_unlimited)
                } else {
                    stringResource(R.string.download_retry_count_value, state.retryCount)
                },
                enabled = state.retryEnabled
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadSettings.RETRY_INTERVAL,
                onClick = { if (state.retryEnabled) state.openDialog = DownloadSettingsDialog.RETRY_INTERVAL },
                valueLabel = stringResource(R.string.download_retry_interval_value, state.retryInterval),
                enabled = state.retryEnabled
            )
        }

        SettingsGroup(DownloadSettings.PERMISSIONS) {
            SettingsRow(
                DownloadSettings.IGNORE_BATTERY_OPT,
                onClick = { if (!state.ignoringBatteryOptimizations) onIgnoreBatteryOptClick() },
                valueLabel = if (state.ignoringBatteryOptimizations) stringResource(R.string.shortcut_override_on) else null,
                infoDescription = stringResource(if (state.ignoringBatteryOptimizations) R.string.download_ignore_battery_opt_granted else R.string.download_ignore_battery_opt_summary),
                enabled = !state.ignoringBatteryOptimizations
            )
            if (state.showGrantAllFilesAccessRow) {
                RowDivider(colors.divider)
                SettingsRow(
                    DownloadSettings.GRANT_ALL_FILES_ACCESS,
                    onClick = { if (!state.allFilesAccessGranted) onGrantAllFilesAccessClick() },
                    valueLabel = if (state.allFilesAccessGranted) stringResource(R.string.shortcut_override_on) else null,
                    infoDescription = stringResource(if (state.allFilesAccessGranted) R.string.download_grant_all_files_access_granted else R.string.download_grant_all_files_access_summary),
                    enabled = !state.allFilesAccessGranted
                )
            }
        }
    }
}

@Composable
private fun SavedLocationsList(
    title: String,
    locations: List<Uri>,
    selected: Uri?,
    colors: FluxGetColors,
    onSelect: (Uri) -> Unit,
    onRemove: (Uri) -> Unit,
    onAdd: () -> Unit
) {
    Text(
        title, color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp, start = 4.dp)
    )
    locations.forEach { uri ->
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FluxGetRadius.Tile))
                .clickable { onSelect(uri) }
                .padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FluxGetRadioButton(selected = uri == selected)
            Text(
                uriToDisplayPath(uri), color = colors.onSurface, fontSize = 14.sp, fontFamily = FontFamily.Monospace,
                maxLines = 1, overflow = TextOverflow.MiddleEllipsis, modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            IconButton(onClick = { onRemove(uri) }) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.download_location_remove),
                    tint = colors.iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(FluxGetRadius.Tile))
            .clickable(onClick = onAdd)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        Text(
            stringResource(R.string.download_location_add_new), color = colors.primary, fontSize = 14.sp,
            fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun DownloadLocationDropdown(mode: String, colors: FluxGetColors, onModeSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val options = listOf(
        DownloadSettingsKeys.MODE_DEFAULT to stringResource(R.string.download_location_option_default),
        DownloadSettingsKeys.MODE_CUSTOM to stringResource(R.string.download_location_option_custom)
    )
    val selectedLabel = options.firstOrNull { it.first == mode }?.second ?: options[0].second

    Box(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates -> anchorWidthPx = coordinates.size.width }
    ) {
        FluxGetOutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(stringResource(R.string.download_location_label)) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = colors.iconTint) },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(4.dp))
                .clickable { expanded = true }
        )
        FluxGetDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(with(density) { anchorWidthPx.toDp() })
        ) {
            options.forEach { (key, label) ->
                FluxGetDropdownTextItem(label) { expanded = false; onModeSelected(key) }
            }
        }
    }
}

@Composable
private fun SliderSettingsCard(
    spec: SettingSpec,
    value: Int,
    valueRange: IntRange,
    summary: String,
    colors: FluxGetColors,
    onValueChange: (Int) -> Unit,
    autoHint: Boolean = false
) {
    val title = stringResource(spec.title)
    val description = spec.summary?.let { stringResource(it) }.orEmpty() +
        if (autoHint) "\n" + stringResource(R.string.download_setting_auto_hint) else ""
    Column(Modifier.fillMaxWidth().settingsSearchHighlight(title, colors.primary).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(spec.icon, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp))
            Row(
                Modifier.weight(1f).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (description.isNotBlank()) {
                    SettingsInfoIcon(
                        title = title,
                        description = description,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
            SettingsValueBadge(text = summary)
        }
        SliderSettingsCardContent(
            value = value,
            valueRange = valueRange,
            colors = colors,
            onValueChange = onValueChange
        )
    }
}

@Composable
private fun SliderSettingsCardContent(
    value: Int,
    valueRange: IntRange,
    colors: FluxGetColors,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FluxGetSlider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
            steps = 0,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun formatMinutesOfDay(context: Context, minutes: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minutes / 60)
        set(Calendar.MINUTE, minutes % 60)
    }
    return DateFormat.getTimeFormat(context).format(cal.time)
}
