package com.fluxget.manager.settings.main

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.downloads.DEFAULT_DOWNLOAD_PATH
import com.fluxget.manager.downloads.SPEED_LIMIT_UNIT_MB
import com.fluxget.manager.downloads.uriToDisplayPath
import com.fluxget.manager.settings.SettingsDestination
import com.fluxget.manager.settings.common.RowDivider
import com.fluxget.manager.settings.common.SettingsInfoIcon
import com.fluxget.manager.settings.common.SettingsScreenScaffold
import com.fluxget.manager.settings.common.SettingsSection
import com.fluxget.manager.settings.common.SettingsSectionLabel
import com.fluxget.manager.settings.common.SettingsValueBadge
import com.fluxget.manager.settings.downloads.DownloadSettingsKeys
import com.fluxget.manager.settings.downloads.DownloadSettingsUiState
import com.fluxget.manager.settings.downloads.MultiNetworkWarningDialog
import com.fluxget.manager.settings.downloads.SpeedLimitDialog
import com.fluxget.manager.settings.lookandfeel.LanguageSelectorDialog
import com.fluxget.manager.settings.lookandfeel.ThemeSelectorDialog
import com.fluxget.manager.settings.lookandfeel.languageSummaryText
import com.fluxget.manager.ui.CheckSlot
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.FluxGetRadioButton
import com.fluxget.manager.ui.FluxGetSlider
import com.fluxget.manager.ui.FluxGetSwitch
import com.fluxget.manager.ui.SelectableCard
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.tabular

private enum class QuickDialog {
    LOCATION,
    TOTAL_SPEED_LIMIT,
    CONCURRENT,
    THEME,
    LANGUAGE,
    MULTI_NETWORK_WARNING
}

@Composable
fun MainSettingsScreen(
    versionName: String,
    selected: SettingsDestination?,
    downloadState: DownloadSettingsUiState,
    theme: String,
    language: String,
    supportsLiveUpdates: Boolean,
    notifLiveUpdate: Boolean,
    canPostLiveUpdates: Boolean,
    onSearchClick: () -> Unit,
    onDestinationClick: (SettingsDestination) -> Unit,
    onPickDownloadFolder: () -> Unit,
    onToggleLiveUpdates: () -> Unit,
    onOpenLiveUpdatesSettings: () -> Unit,
    onThemeSelected: (String) -> Unit,
    onLanguageSelected: (String) -> Unit
) {
    val colors = LocalFluxGetColors.current
    var openDialog by remember { mutableStateOf<QuickDialog?>(null) }

    val generalDestinations = listOf(
        SettingsDestination.DOWNLOADS,
        SettingsDestination.LOOK_AND_FEEL
    )
    val secondaryDestinations = listOf(
        SettingsDestination.BROWSER,
        SettingsDestination.PRIVACY
    )
    val moreDestinations = listOf(
        SettingsDestination.ADDITIONAL_SETTINGS,
        SettingsDestination.ABOUT
    )

    val locationSummary = if (downloadState.locationMode == DownloadSettingsKeys.MODE_CUSTOM && downloadState.customUri != null) {
        uriToDisplayPath(downloadState.customUri!!)
    } else {
        DEFAULT_DOWNLOAD_PATH
    }
    val totalUnitLabel = stringResource(
        if (downloadState.totalSpeedLimitUnit == SPEED_LIMIT_UNIT_MB) {
            R.string.speed_limit_unit_mb
        } else {
            R.string.speed_limit_unit_kb
        }
    )
    val totalSpeedSummary = if (downloadState.totalSpeedLimitAmount <= 0) {
        stringResource(R.string.download_speed_limit_unlimited)
    } else {
        stringResource(R.string.download_speed_limit_value, downloadState.totalSpeedLimitAmount, totalUnitLabel)
    }
    val concurrentSummary = downloadState.concurrentDownloads.toString()
    val themeSummary = stringResource(
        when (theme) {
            "dark" -> R.string.theme_dark
            "light" -> R.string.theme_light
            else -> R.string.theme_system
        }
    )

    SettingsScreenScaffold(
        overlay = {
            when (openDialog) {
                QuickDialog.LOCATION -> QuickDownloadLocationDialog(
                    state = downloadState,
                    onPickFolder = onPickDownloadFolder,
                    onDismiss = { openDialog = null }
                )
                QuickDialog.TOTAL_SPEED_LIMIT -> SpeedLimitDialog(
                    currentAmount = downloadState.totalSpeedLimitAmount,
                    currentUnit = downloadState.totalSpeedLimitUnit,
                    onConfirm = { amount, unit ->
                        downloadState.totalSpeedLimitAmount = amount
                        downloadState.totalSpeedLimitUnit = unit
                        openDialog = null
                    },
                    onDismiss = { openDialog = null }
                )
                QuickDialog.CONCURRENT -> ConcurrentDownloadsDialog(
                    current = downloadState.concurrentDownloads,
                    onConfirm = { value ->
                        downloadState.concurrentDownloads = value
                        openDialog = null
                    },
                    onDismiss = { openDialog = null }
                )
                QuickDialog.THEME -> ThemeSelectorDialog(
                    current = theme,
                    onSelect = { selectedTheme ->
                        openDialog = null
                        onThemeSelected(selectedTheme)
                    },
                    onDismiss = { openDialog = null }
                )
                QuickDialog.LANGUAGE -> LanguageSelectorDialog(
                    current = language,
                    onSelect = { selectedLanguage ->
                        openDialog = null
                        onLanguageSelected(selectedLanguage)
                    },
                    onDismiss = { openDialog = null }
                )
                QuickDialog.MULTI_NETWORK_WARNING -> MultiNetworkWarningDialog(
                    onConfirm = {
                        downloadState.multiNetwork = true
                        openDialog = null
                    },
                    onDismiss = { openDialog = null }
                )
                null -> {}
            }
        }
    ) {
        SettingsSearchPill(onClick = onSearchClick)

        SettingsSectionLabel(stringResource(R.string.pref_category_appearance))
        SettingsSection(colors.cardBackground) {
            MainSettingsRow(
                icon = Icons.Rounded.Palette,
                title = stringResource(R.string.pref_app_theme_title),
                valueLabel = themeSummary,
                onClick = { openDialog = QuickDialog.THEME }
            )
            RowDivider(colors.divider)
            MainSettingsRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.pref_language_title),
                valueLabel = languageSummaryText(language),
                onClick = { openDialog = QuickDialog.LANGUAGE }
            )
        }

        SettingsSectionLabel(stringResource(R.string.settings_section_quick))
        SettingsSection(colors.cardBackground) {
            MainSettingsRow(
                icon = Icons.Rounded.Folder,
                title = stringResource(R.string.download_location_label),
                summary = locationSummary,
                onClick = { openDialog = QuickDialog.LOCATION }
            )
            RowDivider(colors.divider)
            MainSettingsRow(
                icon = Icons.Rounded.Speed,
                title = stringResource(R.string.download_total_speed_limit_title),
                valueLabel = totalSpeedSummary,
                onClick = { openDialog = QuickDialog.TOTAL_SPEED_LIMIT }
            )
            RowDivider(colors.divider)
            MainSettingsRow(
                icon = Icons.Rounded.HourglassBottom,
                title = stringResource(R.string.download_concurrent_title),
                valueLabel = concurrentSummary,
                infoDescription = stringResource(R.string.download_concurrent_desc),
                onClick = { openDialog = QuickDialog.CONCURRENT }
            )
            RowDivider(colors.divider)
            MainSettingsRow(
                icon = Icons.Rounded.Wifi,
                title = stringResource(R.string.download_unmetered_only_title),
                infoDescription = stringResource(R.string.download_unmetered_only_summary),
                onClick = { downloadState.unmeteredOnly = !downloadState.unmeteredOnly },
                trailing = { FluxGetSwitch(checked = downloadState.unmeteredOnly) }
            )
            RowDivider(colors.divider)
            MainSettingsRow(
                icon = Icons.Rounded.SwapHoriz,
                title = stringResource(R.string.download_multi_network_title),
                infoDescription = stringResource(R.string.download_multi_network_summary),
                enabled = !downloadState.unmeteredOnly,
                onClick = {
                    if (!downloadState.unmeteredOnly) {
                        if (downloadState.multiNetwork) downloadState.multiNetwork = false
                        else openDialog = QuickDialog.MULTI_NETWORK_WARNING
                    }
                },
                trailing = { FluxGetSwitch(checked = downloadState.multiNetwork && !downloadState.unmeteredOnly) }
            )
            if (supportsLiveUpdates) {
                RowDivider(colors.divider)
                MainSettingsRow(
                    icon = Icons.Rounded.Bolt,
                    title = stringResource(R.string.download_appearance_notif_live_title),
                    infoDescription = stringResource(R.string.download_appearance_notif_live_summary),
                    onClick = onToggleLiveUpdates,
                    trailing = { FluxGetSwitch(checked = notifLiveUpdate) }
                )
                if (notifLiveUpdate && !canPostLiveUpdates) {
                    RowDivider(colors.divider)
                    MainSettingsRow(
                        icon = Icons.Rounded.Notifications,
                        title = stringResource(R.string.download_appearance_notif_live_blocked_title),
                        infoDescription = stringResource(R.string.download_appearance_notif_live_blocked_summary),
                        onClick = onOpenLiveUpdatesSettings,
                        showChevron = true
                    )
                }
            }
        }

        SettingsSectionLabel(stringResource(R.string.settings_section_general))
        MainSettingsGroup(
            destinations = generalDestinations,
            versionName = versionName,
            selected = selected,
            onDestinationClick = onDestinationClick
        )

        SettingsSectionLabel(stringResource(R.string.settings_section_browser_privacy))
        MainSettingsGroup(
            destinations = secondaryDestinations,
            versionName = versionName,
            selected = selected,
            onDestinationClick = onDestinationClick
        )

        SettingsSectionLabel(stringResource(R.string.settings_section_more))
        MainSettingsGroup(
            destinations = moreDestinations,
            versionName = versionName,
            selected = selected,
            onDestinationClick = onDestinationClick
        )
    }
}

@Composable
private fun MainSettingsGroup(
    destinations: List<SettingsDestination>,
    versionName: String,
    selected: SettingsDestination?,
    onDestinationClick: (SettingsDestination) -> Unit
) {
    val colors = LocalFluxGetColors.current
    SettingsSection(colors.cardBackground) {
        destinations.forEachIndexed { index, destination ->
            if (index > 0) RowDivider(colors.divider)
            val infoText = if (destination.summaryShowsVersion) null else destination.summary?.let { stringResource(it) }
            MainSettingsRow(
                icon = destination.icon,
                title = stringResource(destination.title),
                valueLabel = if (destination.summaryShowsVersion) versionName else null,
                infoDescription = infoText,
                selected = destination == selected,
                showChevron = true,
                onClick = { onDestinationClick(destination) }
            )
        }
    }
}

@Composable
private fun MainSettingsRow(
    icon: ImageVector,
    title: String,
    summary: String = "",
    valueLabel: String? = null,
    infoDescription: String? = null,
    onClick: () -> Unit,
    selected: Boolean = false,
    enabled: Boolean = true,
    showChevron: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalFluxGetColors.current
    val hasSubtitle = summary.isNotEmpty()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(colors.primary.copy(alpha = 0.12f)) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = if (hasSubtitle) 64.dp else 58.dp)
            .padding(horizontal = 16.dp, vertical = if (hasSubtitle) 12.dp else 10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, end = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!infoDescription.isNullOrBlank()) {
                    SettingsInfoIcon(
                        title = title,
                        description = infoDescription,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
            if (hasSubtitle) {
                Text(
                    text = summary,
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (!valueLabel.isNullOrEmpty()) {
            SettingsValueBadge(
                text = valueLabel,
                modifier = Modifier.padding(end = if (trailing != null || showChevron) 8.dp else 0.dp)
            )
        }
        if (trailing != null) {
            trailing()
        } else if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.secondaryText.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun QuickDownloadLocationDialog(
    state: DownloadSettingsUiState,
    onPickFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val isDefault = state.locationMode != DownloadSettingsKeys.MODE_CUSTOM
    FluxGetDialog(
        title = stringResource(R.string.download_location_label),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_ok), onClick = onDismiss)
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            SelectableCard(
                selected = isDefault,
                onClick = { state.selectLocationMode(DownloadSettingsKeys.MODE_DEFAULT) },
                cardBackground = colors.surfaceVariant,
                primary = colors.primary,
                bottomSpacing = 8.dp
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(
                        stringResource(R.string.download_location_option_default),
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        DEFAULT_DOWNLOAD_PATH,
                        color = colors.secondaryText,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis
                    )
                }
                CheckSlot(isDefault, colors.primary)
            }

            SelectableCard(
                selected = !isDefault,
                onClick = {
                    if (state.selectLocationMode(DownloadSettingsKeys.MODE_CUSTOM)) onPickFolder()
                },
                cardBackground = colors.surfaceVariant,
                primary = colors.primary,
                bottomSpacing = 8.dp
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(
                        stringResource(R.string.download_location_option_custom),
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        state.customUri?.let { uriToDisplayPath(it) } ?: stringResource(R.string.download_location_tap_to_choose),
                        color = colors.secondaryText,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis
                    )
                }
                CheckSlot(!isDefault, colors.primary)
            }

            if (state.savedLocations.isNotEmpty()) {
                state.savedLocations.forEach { uri: Uri ->
                    val selected = !isDefault && uri == state.customUri
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FluxGetRadius.Tile))
                            .clickable {
                                state.selectLocationMode(DownloadSettingsKeys.MODE_CUSTOM)
                                state.selectSavedLocation(uri)
                            }
                            .padding(start = 4.dp)
                    ) {
                        FluxGetRadioButton(selected = selected)
                        Text(
                            text = uriToDisplayPath(uri),
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                            modifier = Modifier.weight(1f).padding(start = 8.dp)
                        )
                        IconButton(onClick = { state.removeSavedLocation(uri) }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.download_location_remove),
                                tint = colors.iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(FluxGetRadius.Tile))
                    .clickable(onClick = onPickFolder)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(R.string.download_location_add_new),
                    color = colors.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun ConcurrentDownloadsDialog(
    current: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var value by remember(current) { mutableIntStateOf(current.coerceIn(1, 24)) }
    val summary = if (value == 24) {
        stringResource(R.string.download_concurrent_value_easter_egg)
    } else {
        pluralStringResource(R.plurals.download_concurrent_value, value, value)
    }

    FluxGetDialog(
        title = stringResource(R.string.download_concurrent_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                FluxGetDialogButton(stringResource(R.string.action_ok)) { onConfirm(value) }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.download_concurrent_desc),
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodySmall
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            ) {
                FluxGetSlider(
                    value = value.toFloat(),
                    onValueChange = { value = it.toInt().coerceIn(1, 24) },
                    valueRange = 1f..24f,
                    steps = 0,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(FluxGetRadius.Small),
                    color = colors.primary.copy(alpha = 0.14f),
                    modifier = Modifier.padding(start = 12.dp)
                ) {
                    Text(
                        text = summary,
                        color = colors.primary,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchPill(onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(FluxGetRadius.Sheet))
            .background(colors.capsuleBackground)
            .border(BorderStroke(1.dp, colors.capsuleBorder), RoundedCornerShape(FluxGetRadius.Sheet))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp)
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.iconTint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            stringResource(R.string.settings_search),
            color = colors.secondaryText,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}
