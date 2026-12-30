package com.fluxget.manager.settings.downloads

import com.fluxget.manager.settings.common.SettingsGroup
import android.Manifest
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.fluxget.manager.ui.LiveUpdatesGuideSheet
import com.fluxget.manager.util.ignoreErrors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.downloads.DownloadAppearance
import com.fluxget.manager.downloads.DownloadAppearanceKeys
import com.fluxget.manager.downloads.DownloadCard
import com.fluxget.manager.downloads.DownloadDensity
import com.fluxget.manager.downloads.DownloadItem
import com.fluxget.manager.downloads.DownloadNotificationHelper
import com.fluxget.manager.downloads.DownloadProgressStyle
import com.fluxget.manager.downloads.DownloadSortKey
import com.fluxget.manager.downloads.DownloadTapAction
import com.fluxget.manager.downloads.FilterChipPill
import com.fluxget.manager.downloads.LibraryViewModeDialog
import com.fluxget.manager.downloads.LibraryViewModeStore
import com.fluxget.manager.downloads.LocalDownloadAppearance
import com.fluxget.manager.downloads.SheetActionId
import com.fluxget.manager.downloads.defaultSortOrder
import com.fluxget.manager.settings.OnResume
import com.fluxget.manager.settings.SettingsActivity
import com.fluxget.manager.settings.common.RowDivider
import com.fluxget.manager.settings.common.SettingsPickerOptionBottomSpacing
import com.fluxget.manager.settings.common.SettingsPickerOptionContentPadding
import com.fluxget.manager.settings.common.SettingsRow
import com.fluxget.manager.settings.common.SettingsScreenScaffold
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.FluxGetRadioButton
import com.fluxget.manager.ui.FluxGetSwitch
import com.fluxget.manager.ui.SelectableCard
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.util.formatFileSize
import com.fluxget.manager.util.get
import com.fluxget.manager.ui.theme.FluxGetRadius

private const val DIALOG_PROGRESS = "progress"
private const val DIALOG_DENSITY = "density"
private const val DIALOG_VIEW_MODE = "view_mode"
private const val DIALOG_SORT = "sort"
private const val DIALOG_TAP = "tap"
private const val DIALOG_SHEET = "sheet"

private const val PREVIEW_TOTAL_BYTES = 512L * 1024 * 1024
private const val PREVIEW_DONE_BYTES = 187L * 1024 * 1024
private const val PREVIEW_SPEED_BYTES = 4_400_000L

@Composable
private fun previewItem(): DownloadItem = DownloadItem(
    id = -1,
    url = "https://example.com/video.mp4",
    filename = stringResource(R.string.download_appearance_sample_name),
    userAgent = "",
    bytesDownloaded = PREVIEW_DONE_BYTES,
    totalBytes = PREVIEW_TOTAL_BYTES,
    speedBytesPerSec = PREVIEW_SPEED_BYTES,
    resumable = true,
    activeElapsedMs = 48_000L,
    multithreadingParts = 8,
    partProgress = listOf(1f, 1f, 0.8f, 0.55f, 0.3f, 0.1f, 0f, 0f)
)

@Composable
private fun NotificationPreview(appearance: DownloadAppearance) {
    val colors = LocalFluxGetColors.current
    val speedText = "${formatFileSize(PREVIEW_SPEED_BYTES)}/s"
    val statusText = stringResource(
        R.string.download_status_progress, 36, formatFileSize(PREVIEW_DONE_BYTES), formatFileSize(PREVIEW_TOTAL_BYTES)
    )
    val contentText = if (appearance.notifSpeed) "$statusText  •  $speedText" else statusText
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceVariant)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(12.dp))
            }
            Text(
                stringResource(R.string.app_name),
                color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp)
            )
        }
        Text(
            stringResource(R.string.download_appearance_sample_name),
            color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(contentText, color = colors.secondaryText, fontSize = 13.sp, lineHeight = 18.sp)
        if (appearance.notifProgress) {
            LinearProgressIndicator(
                progress = { 0.36f },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(4.dp).clip(CircleShape),
                color = colors.primary,
                trackColor = colors.primary.copy(alpha = 0.18f)
            )
        }
        if (appearance.notifActions) {
            Text(
                stringResource(R.string.action_pause),
                color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun DownloadPreviewCard(appearance: DownloadAppearance) {
    val colors = LocalFluxGetColors.current
    var showNotification by rememberSaveable { mutableStateOf(false) }
    val tallScreen = LocalConfiguration.current.screenHeightDp >= 700
    var manualVisible by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val visible = manualVisible ?: tallScreen
    Surface(color = colors.cardBackground, shape = RoundedCornerShape(FluxGetRadius.Sheet), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.download_appearance_preview_title),
                        color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        stringResource(R.string.download_appearance_preview_hint),
                        color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)
                    )
                }
                IconButton(onClick = { manualVisible = !visible }) {
                    Icon(
                        if (visible) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(R.string.download_appearance_preview_toggle),
                        tint = colors.primary
                    )
                }
            }
            if (visible) {
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill(stringResource(R.string.download_appearance_preview_card), null, Icons.Rounded.ViewAgenda, !showNotification) { showNotification = false }
                    FilterChipPill(stringResource(R.string.download_appearance_preview_notification), null, Icons.Rounded.Notifications, showNotification) { showNotification = true }
                }
                CompositionLocalProvider(LocalDownloadAppearance provides appearance) {
                    if (showNotification) {
                        NotificationPreview(appearance)
                    } else {
                        DownloadCard(
                            item = previewItem(),
                            tick = 0L,
                            expanded = false,
                            isSelected = false,
                            isInSelectionMode = true,
                            history = emptyList(),
                            onClick = {},
                            onLongClick = {},
                            onToggleSelect = {},
                            onToggleExpand = {},
                            onPause = {},
                            onResume = {},
                            onRetry = {},
                            onMore = {},
                            onChangeSettings = {},
                            onRemove = {},
                            etaSeconds = (PREVIEW_TOTAL_BYTES - PREVIEW_DONE_BYTES) / PREVIEW_SPEED_BYTES
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadAppearancePane(activity: SettingsActivity) {
    val colors = LocalFluxGetColors.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var version by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val appearance = remember(version) { DownloadAppearance.read(prefs) }
    val libraryViewMode = remember(version) { LibraryViewModeStore.load(prefs) }
    val pushEnabled = remember(version) {
        prefs[DownloadSettingsKeys.PUSH_NOTIFICATIONS]
    }
    var canPostLiveUpdates by remember { mutableStateOf(DownloadNotificationHelper.canPostLiveUpdates(activity)) }
    var showLiveUpdatesGuide by remember { mutableStateOf(false) }

    fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && DownloadNotificationHelper.supportsLiveUpdates() && !DownloadNotificationHelper.canPostLiveUpdates(activity)) {
            showLiveUpdatesGuide = true
        }
        canPostLiveUpdates = DownloadNotificationHelper.canPostLiveUpdates(activity)
    }

    fun requestLiveUpdatesGuidance() {
        if (!notificationsGranted() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ignoreErrors { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        } else if (DownloadNotificationHelper.supportsLiveUpdates() && !DownloadNotificationHelper.canPostLiveUpdates(activity)) {
            showLiveUpdatesGuide = true
        }
    }

    OnResume {
        canPostLiveUpdates = DownloadNotificationHelper.canPostLiveUpdates(activity)
    }

    fun save(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        version++
        dialog = null
    }

    fun flip(key: String, current: Boolean) = save { putBoolean(key, !current) }

    val progressOptions = listOf(
        DownloadProgressStyle.RING.name to stringResource(R.string.download_appearance_progress_ring),
        DownloadProgressStyle.BAR.name to stringResource(R.string.download_appearance_progress_bar)
    )
    val densityOptions = listOf(
        DownloadDensity.COMPACT.name to stringResource(R.string.download_appearance_density_compact),
        DownloadDensity.COMFORTABLE.name to stringResource(R.string.download_appearance_density_comfortable),
        DownloadDensity.SPACIOUS.name to stringResource(R.string.download_appearance_density_spacious)
    )
    val sortOptions = listOf(
        DownloadSortKey.DATE.name to stringResource(R.string.downloads_sort_by_date),
        DownloadSortKey.NAME.name to stringResource(R.string.downloads_sort_by_name),
        DownloadSortKey.SIZE.name to stringResource(R.string.downloads_sort_by_size),
        DownloadSortKey.STATUS.name to stringResource(R.string.downloads_sort_by_status)
    )
    val tapOptions = listOf(
        DownloadTapAction.OPEN.name to stringResource(R.string.download_appearance_tap_open),
        DownloadTapAction.SHEET.name to stringResource(R.string.download_appearance_tap_details),
        DownloadTapAction.SHARE.name to stringResource(R.string.download_appearance_tap_share)
    )

    fun label(options: List<Pair<String, String>>, key: String) = options.firstOrNull { it.first == key }?.second.orEmpty()

    SettingsScreenScaffold(
        header = { DownloadPreviewCard(appearance) },
        overlay = {
            when (dialog) {
                DIALOG_PROGRESS -> DownloadAppearanceChoiceDialog(
                    title = stringResource(R.string.download_appearance_progress_title), options = progressOptions, current = appearance.progressStyle.name,
                    onConfirm = { picked -> save { putString(DownloadAppearanceKeys.PROGRESS_STYLE, picked) } },
                    onDismiss = { dialog = null }
                )
                DIALOG_DENSITY -> DownloadAppearanceChoiceDialog(
                    title = stringResource(R.string.download_appearance_density_title), options = densityOptions, current = appearance.density.name,
                    onConfirm = { picked -> save { putString(DownloadAppearanceKeys.DENSITY, picked) } },
                    onDismiss = { dialog = null }
                )
                DIALOG_VIEW_MODE -> LibraryViewModeDialog(
                    current = libraryViewMode,
                    onDismiss = { dialog = null },
                    onSelect = { mode ->
                        LibraryViewModeStore.save(prefs, mode)
                        version++
                        dialog = null
                    }
                )
                DIALOG_SORT -> DownloadAppearanceChoiceDialog(
                    title = stringResource(R.string.download_appearance_sort_title), options = sortOptions, current = appearance.sortKey.name,
                    onConfirm = { picked ->
                        save {
                            putString(DownloadAppearanceKeys.SORT_KEY, picked)
                            putString(DownloadAppearanceKeys.SORT_ORDER, defaultSortOrder(DownloadSortKey.valueOf(picked)).name)
                        }
                    },
                    onDismiss = { dialog = null }
                )
                DIALOG_TAP -> DownloadAppearanceChoiceDialog(
                    title = stringResource(R.string.download_appearance_tap_title), options = tapOptions, current = appearance.tapAction.name,
                    onConfirm = { picked -> save { putString(DownloadAppearanceKeys.TAP_ACTION, picked) } },
                    onDismiss = { dialog = null }
                )
                DIALOG_SHEET -> {
                    val shown = appearance.sheetActions.map { it.name }
                    DownloadAppearanceOrderDialog(
                        title = stringResource(R.string.download_appearance_sheet_title),
                        keys = shown + SheetActionId.entries.map { it.name }.filter { it !in shown },
                        enabled = shown.toSet(),
                        label = { stringResource(SheetActionId.valueOf(it).label) },
                        icon = { SheetActionId.valueOf(it).icon },
                        onConfirm = { order, checked ->
                            save { putString(DownloadAppearanceKeys.SHEET_ACTIONS, order.filter { it in checked }.joinToString(",")) }
                        },
                        onDismiss = { dialog = null }
                    )
                }
            }
        }
    ) {
        SettingsGroup(DownloadAppearanceSettings.LAYOUT) {
            SettingsRow(
                DownloadAppearanceSettings.PROGRESS,
                onClick = { dialog = DIALOG_PROGRESS },
                valueLabel = label(progressOptions, appearance.progressStyle.name)
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.DENSITY,
                onClick = { dialog = DIALOG_DENSITY },
                valueLabel = label(densityOptions, appearance.density.name)
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.THUMBNAIL,
                onClick = { flip(DownloadAppearanceKeys.SHOW_THUMBNAIL, appearance.showThumbnail) },
                trailing = { FluxGetSwitch(checked = appearance.showThumbnail) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.SPEED,
                onClick = { flip(DownloadAppearanceKeys.SHOW_SPEED, appearance.showSpeed) },
                trailing = { FluxGetSwitch(checked = appearance.showSpeed) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.ETA,
                onClick = { flip(DownloadAppearanceKeys.SHOW_ETA, appearance.showEta) },
                trailing = { FluxGetSwitch(checked = appearance.showEta) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.SOURCE,
                onClick = { flip(DownloadAppearanceKeys.SHOW_SOURCE, appearance.showSource) },
                trailing = { FluxGetSwitch(checked = appearance.showSource) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.PARTS,
                onClick = { flip(DownloadAppearanceKeys.SHOW_PARTS, appearance.showParts) },
                trailing = { FluxGetSwitch(checked = appearance.showParts) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.LIVE_STATS,
                onClick = { flip(DownloadAppearanceKeys.SHOW_LIVE_STATS, appearance.showLiveStats) },
                trailing = { FluxGetSwitch(checked = appearance.showLiveStats) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.ITEM_GRAPH,
                onClick = { flip(DownloadAppearanceKeys.SHOW_ITEM_GRAPH, appearance.showItemGraph) },
                trailing = { FluxGetSwitch(checked = appearance.showItemGraph) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.TOTAL_GRAPH,
                onClick = { flip(DownloadAppearanceKeys.SHOW_TOTAL_GRAPH, appearance.showTotalGraph) },
                trailing = { FluxGetSwitch(checked = appearance.showTotalGraph) }
            )
        }

        SettingsGroup(DownloadAppearanceSettings.LIBRARY) {
            SettingsRow(
                DownloadAppearanceSettings.VIEW_MODE,
                onClick = { dialog = DIALOG_VIEW_MODE },
                valueLabel = stringResource(libraryViewMode.label)
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.SORT,
                onClick = { dialog = DIALOG_SORT },
                valueLabel = label(sortOptions, appearance.sortKey.name)
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.TAP,
                onClick = { dialog = DIALOG_TAP },
                valueLabel = label(tapOptions, appearance.tapAction.name)
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.SHEET,
                onClick = { dialog = DIALOG_SHEET },
                valueLabel = "${appearance.sheetActions.size}/${SheetActionId.entries.size}"
            )
        }

        SettingsGroup(DownloadAppearanceSettings.NOTIFICATIONS) {
            SettingsRow(
                DownloadAppearanceSettings.PUSH_NOTIFICATIONS,
                onClick = { flip(DownloadSettingsKeys.PUSH_NOTIFICATIONS.key, pushEnabled) },
                trailing = { FluxGetSwitch(checked = pushEnabled) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.NOTIF_ACTIONS,
                onClick = { flip(DownloadAppearanceKeys.NOTIF_ACTIONS, appearance.notifActions) },
                trailing = { FluxGetSwitch(checked = appearance.notifActions) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.NOTIF_SPEED,
                onClick = { flip(DownloadAppearanceKeys.NOTIF_SPEED, appearance.notifSpeed) },
                trailing = { FluxGetSwitch(checked = appearance.notifSpeed) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.NOTIF_PROGRESS,
                onClick = { flip(DownloadAppearanceKeys.NOTIF_PROGRESS, appearance.notifProgress) },
                trailing = { FluxGetSwitch(checked = appearance.notifProgress) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DownloadAppearanceSettings.NOTIF_QUIET,
                onClick = { flip(DownloadAppearanceKeys.NOTIF_QUIET_COMPLETE, appearance.notifQuietComplete) },
                trailing = { FluxGetSwitch(checked = appearance.notifQuietComplete) }
            )
            if (DownloadNotificationHelper.supportsLiveUpdates()) {
                RowDivider(colors.divider)
                SettingsRow(
                    DownloadAppearanceSettings.NOTIF_LIVE,
                    onClick = {
                        val next = !appearance.notifLiveUpdate
                        flip(DownloadAppearanceKeys.NOTIF_LIVE_UPDATE, appearance.notifLiveUpdate)
                        if (next) requestLiveUpdatesGuidance()
                    },
                    trailing = { FluxGetSwitch(checked = appearance.notifLiveUpdate) }
                )
                if (appearance.notifLiveUpdate && !canPostLiveUpdates) {
                    RowDivider(colors.divider)
                    SettingsRow(
                        DownloadAppearanceSettings.NOTIF_LIVE_BLOCKED,
                        onClick = { requestLiveUpdatesGuidance() }
                    )
                }
            }
        }
    }

    if (showLiveUpdatesGuide) {
        LiveUpdatesGuideSheet(
            onOpenSettings = { DownloadNotificationHelper.openLiveUpdatesSettings(activity) },
            onDismiss = { showLiveUpdatesGuide = false }
        )
    }
}

@Composable
private fun DownloadAppearanceDialogFooter(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    FluxGetDialogFooter {
        FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
        FluxGetDialogButton(stringResource(R.string.action_ok), onClick = onConfirm)
    }
}

@Composable
private fun DownloadAppearanceChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var selected by remember(current) { mutableStateOf(current) }

    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { DownloadAppearanceDialogFooter(onDismiss) { onConfirm(selected) } }
    ) {
        options.forEach { (key, label) ->
            val sel = selected == key
            SelectableCard(
                selected = sel, onClick = { selected = key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                FluxGetRadioButton(selected = sel)
                Text(
                    label, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun DownloadAppearanceOrderDialog(
    title: String,
    keys: List<String>,
    enabled: Set<String>?,
    label: @Composable (String) -> String,
    icon: (String) -> ImageVector?,
    onConfirm: (List<String>, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var order by remember(keys) { mutableStateOf(keys) }
    var checked by remember(enabled) { mutableStateOf(enabled ?: keys.toSet()) }

    fun move(index: Int, delta: Int) {
        val target = index + delta
        if (target !in order.indices) return
        order = order.toMutableList().apply { add(target, removeAt(index)) }
    }

    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { DownloadAppearanceDialogFooter(onDismiss) { onConfirm(order, checked) } }
    ) {
        order.forEachIndexed { index, key ->
            val isChecked = key in checked
            SelectableCard(
                selected = enabled != null && isChecked,
                onClick = { if (enabled != null) checked = if (isChecked) checked - key else checked + key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                if (enabled != null) {
                    FluxGetCheckbox(
                        checked = isChecked,
                        onCheckedChange = { checked = if (isChecked) checked - key else checked + key }
                    )
                }
                icon(key)?.let {
                    Icon(imageVector = it, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                }
                Text(
                    label(key), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)
                )
                IconButton(
                    onClick = { move(index, -1) },
                    enabled = index > 0,
                    modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.downloads_move_up),
                        tint = colors.iconTint
                    )
                }
                IconButton(
                    onClick = { move(index, 1) },
                    enabled = index < order.lastIndex,
                    modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.downloads_move_down),
                        tint = colors.iconTint
                    )
                }
            }
        }
    }
}
