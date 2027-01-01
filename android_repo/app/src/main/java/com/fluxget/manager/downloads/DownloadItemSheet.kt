package com.fluxget.manager.downloads

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.FluxGetDialogStatusBarEffect
import com.fluxget.manager.ui.fluxGlassSurface
import com.fluxget.manager.ui.rememberFluxGetSheetState
import com.fluxget.manager.ui.rememberSheetFlingConnection
import com.fluxget.manager.ui.theme.FluxGetGlassPalette
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetMonoStyle
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.TABULAR_NUMS_FEATURE
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.util.formatFileSize
import com.fluxget.manager.util.formatRelativeTimestamp
import androidx.compose.material3.MaterialTheme

private class SheetAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val tint: Color? = null,
    val containerTint: Color? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadItemSheet(
    item: DownloadItem,
    itemActions: DownloadItemActions,
    onPause: (Int) -> Unit,
    onResume: (Int) -> Unit,
    onRetry: (Int) -> Unit,
    onViewLog: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    val sheetState = rememberFluxGetSheetState()
    val isComplete = item.status == DownloadStatus.COMPLETE
    val kind = downloadFileKind(item.filename)
    val requestPx = rememberPx(360.dp)
    val thumbnail = rememberDownloadThumbnail(item, requestPx)
    val info = downloadStatusInfo(item, onPause, onResume, onRetry)
    val tabularStyle = remember { TextStyle(fontFeatureSettings = TABULAR_NUMS_FEATURE) }
    var moreExpanded by remember(item.id) { mutableStateOf(false) }

    fun dismissThen(action: () -> Unit): () -> Unit = { onDismiss(); action() }

    val available = buildMap<SheetActionId, SheetAction> {
        if (isComplete) {
            put(SheetActionId.FOLDER, SheetAction(stringResource(SheetActionId.FOLDER.label), SheetActionId.FOLDER.icon, dismissThen { itemActions.onOpenFolder(item) }))
            put(SheetActionId.RENAME, SheetAction(stringResource(SheetActionId.RENAME.label), SheetActionId.RENAME.icon, dismissThen { itemActions.onRename(item) }))
            if (DownloadZipExtractor.isZipItem(item)) {
                put(SheetActionId.EXTRACT_ZIP, SheetAction(stringResource(SheetActionId.EXTRACT_ZIP.label), SheetActionId.EXTRACT_ZIP.icon, dismissThen { itemActions.onExtractZip(item) }))
            }
        } else {
            if (item.status == DownloadStatus.QUEUED) {
                put(SheetActionId.DOWNLOAD_NEXT, SheetAction(stringResource(SheetActionId.DOWNLOAD_NEXT.label), SheetActionId.DOWNLOAD_NEXT.icon, dismissThen { FluxGetDownloadManager.moveToFrontOfQueue(item.id) }))
            }
            put(SheetActionId.SETTINGS, SheetAction(stringResource(SheetActionId.SETTINGS.label), SheetActionId.SETTINGS.icon, dismissThen { itemActions.onChangeSettings(item) }))
            if (item.isTorrent) {
                put(SheetActionId.TORRENT_FILES, SheetAction(stringResource(SheetActionId.TORRENT_FILES.label), SheetActionId.TORRENT_FILES.icon, dismissThen { itemActions.onSelectTorrentFiles(item) }))
            }
            if (item.mega == null && !item.isTorrent) {
                put(SheetActionId.UPDATE_LINK, SheetAction(stringResource(SheetActionId.UPDATE_LINK.label), SheetActionId.UPDATE_LINK.icon, dismissThen { itemActions.onUpdateLink(item) }))
                put(SheetActionId.UPDATE_LINK_BROWSER, SheetAction(stringResource(SheetActionId.UPDATE_LINK_BROWSER.label), SheetActionId.UPDATE_LINK_BROWSER.icon, dismissThen { itemActions.onUpdateLinkInBrowser(item) }))
            }
        }
        put(SheetActionId.REDOWNLOAD, SheetAction(stringResource(SheetActionId.REDOWNLOAD.label), SheetActionId.REDOWNLOAD.icon, dismissThen { itemActions.onRedownload(item) }))
        put(SheetActionId.REDOWNLOAD_CUSTOM, SheetAction(stringResource(SheetActionId.REDOWNLOAD_CUSTOM.label), SheetActionId.REDOWNLOAD_CUSTOM.icon, dismissThen { itemActions.onRedownloadOptions(item) }))
        put(SheetActionId.COPY_LINK, SheetAction(stringResource(SheetActionId.COPY_LINK.label), SheetActionId.COPY_LINK.icon, dismissThen { itemActions.onCopyLink(item) }))
        put(SheetActionId.COPY_NAME, SheetAction(stringResource(SheetActionId.COPY_NAME.label), SheetActionId.COPY_NAME.icon, dismissThen { itemActions.onCopyFilename(item) }))
        put(SheetActionId.COPY_PATH, SheetAction(stringResource(SheetActionId.COPY_PATH.label), SheetActionId.COPY_PATH.icon, dismissThen { itemActions.onCopyPath(item) }))
        put(SheetActionId.PROPERTIES, SheetAction(stringResource(SheetActionId.PROPERTIES.label), SheetActionId.PROPERTIES.icon, dismissThen { itemActions.onProperties(item) }))
        if (DownloadLog.enabled || DownloadLog.hasLog(context, item.id)) {
            put(SheetActionId.LOG, SheetAction(stringResource(SheetActionId.LOG.label), SheetActionId.LOG.icon, dismissThen(onViewLog)))
        }
    }

    val configuredOrder = LocalDownloadAppearance.current.sheetActions
    val pinnedIds = if (isComplete) {
        setOf(SheetActionId.COPY_LINK, SheetActionId.FOLDER, SheetActionId.RENAME)
    } else {
        setOf(SheetActionId.COPY_LINK, SheetActionId.FOLDER)
    }
    val overflowActions = buildList {
        configuredOrder.forEach { id ->
            if (id !in pinnedIds) available[id]?.let(::add)
        }
        if (item.isTorrent && !isComplete && SheetActionId.TORRENT_FILES !in configuredOrder) {
            available[SheetActionId.TORRENT_FILES]?.let { add(0, it) }
        }
        if (DownloadZipExtractor.isZipItem(item) && SheetActionId.EXTRACT_ZIP !in configuredOrder) {
            available[SheetActionId.EXTRACT_ZIP]?.let { add(0, it) }
        }
    }

    val statusLabel = when (item.status) {
        DownloadStatus.COMPLETE -> stringResource(R.string.download_status_complete_label)
        DownloadStatus.PAUSED -> stringResource(R.string.downloads_sheet_status_paused)
        DownloadStatus.QUEUED -> stringResource(R.string.download_status_queued)
        DownloadStatus.FAILED -> stringResource(R.string.download_status_failed_label)
        else -> stringResource(R.string.download_status_downloading_label)
    }
    val statusColor = when {
        info.isError -> colors.colorError
        isComplete -> colors.liveEmerald
        else -> colors.accentStroke
    }
    val statusBg = when {
        info.isError -> colors.colorError.copy(alpha = 0.14f)
        isComplete -> colors.liveEmerald.copy(alpha = 0.14f)
        else -> colors.primary.copy(alpha = 0.14f)
    }
    val qualityBadge = remember(item.filename, item.streamVideoHeight) {
        val height = item.streamVideoHeight
        when {
            height != null && height >= 2000 -> "4K"
            height != null && height >= 1350 -> "1440p"
            height != null && height >= 1000 -> "1080p"
            height != null && height >= 680 -> "720p"
            height != null && height > 0 -> "${height}p"
            else -> item.filename.substringAfterLast('.', "").takeIf { it.isNotBlank() && it.length <= 6 }?.uppercase()
        }
    }
    val host = remember(item.url, item.pageUrl, item.streamPageUrl) { sourceHost(item) }
    val dash = stringResource(R.string.download_props_dash)
    val sizeSpecValue = when {
        item.totalBytes > 0L -> formatFileSize(item.totalBytes)
        item.bytesDownloaded > 0L -> formatFileSize(item.bytesDownloaded)
        else -> dash
    }
    val speedSpecValue = when {
        item.status in DownloadStatus.ACTIVELY_WORKING && item.speedBytesPerSec > 0L ->
            stringResource(R.string.download_speed_only, formatFileSize(item.speedBytesPerSec))
        isComplete && item.activeElapsedMs >= 1000L && item.bytesDownloaded > 0L ->
            stringResource(R.string.download_speed_only, formatFileSize(item.averageSpeedBytesPerSec()))
        else -> dash
    }
    val remainingSpecValue = when {
        isComplete && item.activeElapsedMs >= 1000L -> formatElapsed(item.activeElapsedMs / 1000L)
        !isComplete && item.status in DownloadStatus.ACTIVELY_WORKING && item.speedBytesPerSec > 0L && item.totalBytes > item.bytesDownloaded ->
            formatElapsed(((item.totalBytes - item.bytesDownloaded) / item.speedBytesPerSec).coerceAtLeast(1L))
        else -> dash
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardBackground,
        shape = RoundedCornerShape(topStart = FluxGetRadius.Sheet, topEnd = FluxGetRadius.Sheet),
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.divider) }
    ) {
        FluxGetDialogStatusBarEffect()
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                // Circular top actions row (Back / Share / More)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SheetCircleIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        onClick = onDismiss
                    )
                    Spacer(Modifier.weight(1f))
                    SheetCircleIconButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.download_menu_share),
                        onClick = dismissThen { itemActions.onShare(item) }
                    )
                    if (overflowActions.isNotEmpty()) {
                        Spacer(Modifier.width(4.dp))
                        SheetCircleIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = stringResource(R.string.downloads_more_options),
                            onClick = { moreExpanded = !moreExpanded }
                        )
                    }
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .nestedScroll(rememberSheetFlingConnection(sheetState, consumeFling = false))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Clean 16:9 preview with quality badge
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(FluxGetRadius.Large))
                            .background(colors.surfaceVariant)
                            .border(1.dp, colors.divider, RoundedCornerShape(FluxGetRadius.Large))
                            .let { mod ->
                                if (isComplete) mod.clickable(onClick = dismissThen { itemActions.onOpen(item) })
                                else mod
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumbnail?.bitmap != null) {
                            DownloadThumb(
                                item = item,
                                modifier = Modifier.fillMaxSize(),
                                requestPx = requestPx,
                                corner = FluxGetRadius.Large,
                                iconSize = 48.dp,
                                showPreview = true,
                                thumbnail = thumbnail
                            )
                        } else {
                            ExtensionBadge(
                                extension = extractFileExtension(item.filename),
                                size = 72.dp
                            )
                        }
                        if (isComplete && kind == DownloadFileKind.VIDEO) {
                            Box(
                                Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.action_open),
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp).absoluteOffset(x = (-0.7).dp)
                                )
                            }
                        }
                        if (qualityBadge != null) {
                            Text(
                                text = qualityBadge,
                                color = FluxGetGlassPalette.CardStackInkLight,
                                style = FluxGetMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Status badge + host domain + filename
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                color = statusColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(statusBg)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                            val provenance = listOfNotNull(
                                host,
                                (item.completedAt.takeIf { it > 0L } ?: item.startedAt)
                                    .takeIf { it > 0L }?.let { formatRelativeTimestamp(it) }
                            )
                            if (provenance.isNotEmpty()) {
                                Text(
                                    text = provenance.joinToString(" · "),
                                    color = colors.secondaryText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = tabularStyle,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                        Text(
                            text = item.filename,
                            color = colors.onSurface,
                            fontSize = 17.sp,
                            lineHeight = 23.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // 3-column spec strip with 1.dp vertical hairlines: Size | Speed | Remaining
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FluxGetRadius.Large))
                            .background(colors.surfaceVariant.copy(alpha = 0.55f))
                            .border(1.dp, colors.divider, RoundedCornerShape(FluxGetRadius.Large))
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SheetSpecCell(
                            label = stringResource(R.string.downloads_sheet_spec_size),
                            value = sizeSpecValue,
                            modifier = Modifier.weight(1f)
                        )
                        Box(Modifier.width(1.dp).height(28.dp).background(colors.divider))
                        SheetSpecCell(
                            label = stringResource(R.string.downloads_sheet_spec_speed),
                            value = speedSpecValue,
                            modifier = Modifier.weight(1f)
                        )
                        Box(Modifier.width(1.dp).height(28.dp).background(colors.divider))
                        SheetSpecCell(
                            label = stringResource(R.string.downloads_sheet_spec_remaining),
                            value = remainingSpecValue,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Live progress card with accentStroke progress bar and terminal dot
                    if (!isComplete) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FluxGetRadius.Large))
                                .background(colors.surfaceVariant.copy(alpha = 0.45f))
                                .border(1.dp, colors.divider, RoundedCornerShape(FluxGetRadius.Large))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.downloads_sheet_live_progress),
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = info.percent?.let { "$it%" } ?: info.headline,
                                    color = if (info.isError) colors.colorError else colors.accentStroke,
                                    style = FluxGetMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            DownloadProgressBar(
                                progress = info.progress,
                                color = if (info.isError) colors.colorError else colors.accentStroke
                            )
                            Text(
                                text = info.detail ?: info.headline,
                                color = if (info.isError) colors.colorError else colors.secondaryText,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                style = tabularStyle
                            )
                        }
                    }

                    // 4 quick-action buttons row: Pause/Rename | Copy link (neutral) | Open folder (neutral) | Delete (error)
                    val firstQuickAction = if (!isComplete && info.action != null) {
                        SheetAction(
                            label = info.actionLabel,
                            icon = info.actionIcon ?: Icons.Rounded.Refresh,
                            onClick = { info.action?.invoke() },
                            tint = colors.accentStroke,
                            containerTint = colors.primary.copy(alpha = 0.14f)
                        )
                    } else {
                        SheetAction(
                            label = stringResource(SheetActionId.RENAME.label),
                            icon = SheetActionId.RENAME.icon,
                            onClick = dismissThen { itemActions.onRename(item) },
                            tint = colors.onSurface,
                            containerTint = colors.surfaceVariant
                        )
                    }
                    val quickActions = listOf(
                        firstQuickAction,
                        SheetAction(
                            label = stringResource(R.string.downloads_sheet_copy_link),
                            icon = Icons.Rounded.Link,
                            onClick = dismissThen { itemActions.onCopyLink(item) },
                            tint = colors.onSurface,
                            containerTint = colors.surfaceVariant
                        ),
                        SheetAction(
                            label = stringResource(R.string.downloads_sheet_folder),
                            icon = Icons.Rounded.FolderOpen,
                            onClick = dismissThen { itemActions.onOpenFolder(item) },
                            tint = colors.onSurface,
                            containerTint = colors.surfaceVariant
                        ),
                        SheetAction(
                            label = stringResource(R.string.action_delete),
                            icon = Icons.Rounded.Delete,
                            onClick = dismissThen { itemActions.onRemove(item) },
                            tint = colors.colorError,
                            containerTint = colors.colorErrorContainer.copy(alpha = 0.65f)
                        )
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickActions.forEach { action ->
                            SheetActionTile(action, Modifier.weight(1f))
                        }
                    }

                    // Collapsible More options section
                    if (overflowActions.isNotEmpty()) {
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (moreExpanded) 180f else 0f,
                            animationSpec = FluxGetMotion.layoutSpring(),
                            label = "sheetMoreChevron"
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FluxGetRadius.Large))
                                .background(colors.surfaceVariant.copy(alpha = 0.45f))
                                .border(1.dp, colors.divider, RoundedCornerShape(FluxGetRadius.Large))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(FluxGetMinTouchTarget)
                                    .clickable { moreExpanded = !moreExpanded }
                                    .padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    stringResource(R.string.downloads_more_options),
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    overflowActions.size.toString(),
                                    color = colors.secondaryText,
                                    fontSize = 12.sp,
                                    style = tabularStyle,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                                Icon(
                                    Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.secondaryText,
                                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronRotation }
                                )
                            }
                            AnimatedVisibility(
                                visible = moreExpanded,
                                enter = fadeIn(FluxGetMotion.fastEaseOut(160)) + expandVertically(FluxGetMotion.layoutSpring()),
                                exit = fadeOut(FluxGetMotion.fastEaseOut(120)) + shrinkVertically(FluxGetMotion.layoutSpring())
                            ) {
                                Column {
                                    overflowActions.forEach { action ->
                                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                                        SheetActionRow(action)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // Fixed bottom action bar: Share (1.dp border) + Open / Primary (primary fill, onPrimaryFixed text)
                HorizontalDivider(color = colors.divider)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = dismissThen { itemActions.onShare(item) },
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier.weight(1f).height(FluxGetMinTouchTarget)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = null,
                                tint = colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.download_menu_share),
                                color = colors.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    if (isComplete) {
                        PillButton(
                            label = stringResource(R.string.action_open),
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            filled = true,
                            onClick = dismissThen { itemActions.onOpen(item) },
                            modifier = Modifier.weight(1.25f)
                        )
                    } else if (info.action != null) {
                        PillButton(
                            label = info.actionLabel,
                            icon = info.actionIcon,
                            filled = true,
                            onClick = { info.action?.invoke() },
                            modifier = Modifier.weight(1.25f)
                        )
                    } else {
                        PillButton(
                            label = stringResource(R.string.download_menu_open_folder),
                            icon = Icons.Rounded.FolderOpen,
                            filled = true,
                            onClick = dismissThen { itemActions.onOpenFolder(item) },
                            modifier = Modifier.weight(1.25f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadsSelectionSheet(
    count: Int,
    onRedownload: () -> Unit,
    onCopyLink: () -> Unit,
    onCopyName: () -> Unit,
    onCopyPath: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val sheetState = rememberFluxGetSheetState()
    fun dismissThen(action: () -> Unit): () -> Unit = { onDismiss(); action() }
    val actions = listOf(
        SheetAction(stringResource(R.string.downloads_sheet_redownload), Icons.Rounded.Refresh, dismissThen(onRedownload), tint = colors.onSurface, containerTint = colors.surfaceVariant),
        SheetAction(stringResource(R.string.downloads_sheet_copy_link), Icons.Rounded.Link, dismissThen(onCopyLink), tint = colors.onSurface, containerTint = colors.surfaceVariant),
        SheetAction(stringResource(R.string.downloads_sheet_copy_name), Icons.Rounded.ContentCopy, dismissThen(onCopyName), tint = colors.onSurface, containerTint = colors.surfaceVariant),
        SheetAction(stringResource(R.string.downloads_sheet_copy_path), Icons.Rounded.ContentCopy, dismissThen(onCopyPath), tint = colors.onSurface, containerTint = colors.surfaceVariant)
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardBackground,
        shape = RoundedCornerShape(topStart = FluxGetRadius.Sheet, topEnd = FluxGetRadius.Sheet),
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.divider) }
    ) {
        FluxGetDialogStatusBarEffect()
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .nestedScroll(rememberSheetFlingConnection(sheetState, consumeFling = false))
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    stringResource(R.string.downloads_selected_count, count),
                    color = colors.onSurface, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.ExtraBold
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { action -> SheetActionTile(action, Modifier.weight(1f)) }
                }
                PillButton(
                    label = stringResource(R.string.action_delete),
                    icon = Icons.Rounded.Delete,
                    filled = false,
                    danger = true,
                    onClick = dismissThen(onDelete),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SheetCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(FluxGetMinTouchTarget)
            .fluxGetPressScale(interactionSource)
            .clip(CircleShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant)
                .border(1.dp, colors.divider, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SheetSpecCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = colors.secondaryText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = FluxGetMonoStyle.copy(fontSize = 13.sp)
        )
    }
}

@Composable
private fun SheetActionTile(action: SheetAction, modifier: Modifier) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val resolvedTint = action.tint ?: colors.onSurface
    val resolvedBg = action.containerTint ?: colors.surfaceVariant
    Column(
        modifier
            .fluxGetPressScale(interactionSource)
            .clip(RoundedCornerShape(FluxGetRadius.Medium))
            .clickable(interactionSource = interactionSource, indication = null, onClick = action.onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(FluxGetRadius.Medium))
                .background(resolvedBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(action.icon, contentDescription = null, tint = resolvedTint, modifier = Modifier.size(20.dp))
        }
        Text(
            action.label,
            color = if (action.tint == colors.colorError) colors.colorError else colors.onSurface,
            style = MaterialTheme.typography.labelSmall,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun SheetActionRow(action: SheetAction) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(FluxGetMinTouchTarget)
            .fluxGetPressScale(interactionSource, pressedScale = 0.985f)
            .clickable(interactionSource = interactionSource, indication = null, onClick = action.onClick)
            .padding(horizontal = 16.dp)
    ) {
        Icon(action.icon, contentDescription = null, tint = action.tint ?: colors.onSurface, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            action.label,
            color = colors.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}
