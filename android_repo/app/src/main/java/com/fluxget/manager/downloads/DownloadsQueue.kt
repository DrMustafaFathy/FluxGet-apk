package com.fluxget.manager.downloads

import android.content.SharedPreferences
import android.os.Environment
import android.os.StatFs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.settings.downloads.DownloadSettingsKeys
import com.fluxget.manager.settings.downloads.SpeedLimitDialog
import com.fluxget.manager.ui.AdaptiveWidthContainer
import com.fluxget.manager.ui.FluxGlassBadge
import com.fluxget.manager.ui.FluxGlassLiveDot
import com.fluxget.manager.ui.fluxGlassSurface
import com.fluxget.manager.ui.listscreen.ListSortOrder
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetMonoStyle
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.TABULAR_NUMS_FEATURE
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.ui.theme.tabular
import com.fluxget.manager.util.formatFileSize
import com.fluxget.manager.util.formatRelativeTimestamp
import com.fluxget.manager.util.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class ChipSpec(val text: String, val icon: ImageVector?, val emphasized: Boolean = false)

internal class StatusInfo(
    val headline: String,
    val detail: String?,
    val hint: String?,
    val chips: List<ChipSpec>,
    val progress: DownloadRowProgress,
    val percent: Int?,
    val muted: Boolean,
    val isError: Boolean,
    val actionIcon: ImageVector?,
    val actionLabel: String,
    val action: (() -> Unit)?,
    val subHeadline: String? = null
)

private const val DOT = " · "

@Composable
internal fun downloadStatusInfo(
    item: DownloadItem,
    onPause: (Int) -> Unit,
    onResume: (Int) -> Unit,
    onRetry: (Int) -> Unit,
    etaSeconds: Long? = DownloadEta.secondsLeft(item)
): StatusInfo {
    val context = LocalContext.current
    val appearance = LocalDownloadAppearance.current
    val pauseLabel = stringResource(R.string.downloads_action_pause)
    val resumeLabel = stringResource(R.string.downloads_action_resume)
    val retryLabel = stringResource(R.string.downloads_action_retry)
    val sizeText = if (item.totalBytes > 0) formatFileSize(item.totalBytes) else null
    val bytesText = if (item.totalBytes > 0) {
        context.getString(R.string.downloads_bytes_of, formatFileSize(item.bytesDownloaded), formatFileSize(item.totalBytes))
    } else formatFileSize(item.bytesDownloaded)
    val elapsedMs = item.activeElapsedMs + if (item.activeStartedAt > 0L) System.currentTimeMillis() - item.activeStartedAt else 0L
    val elapsedChip = if (elapsedMs >= 1000L) ChipSpec(formatElapsed(elapsedMs / 1000L), Icons.Rounded.Timer) else null
    val resumableChip = if (item.resumable) ChipSpec(context.getString(R.string.downloads_chip_resumable), Icons.Rounded.Autorenew)
    else ChipSpec(context.getString(R.string.downloads_chip_not_resumable), Icons.Rounded.Block)
    val pause = { onPause(item.id) }

    fun info(
        headline: String,
        progress: DownloadRowProgress = DownloadRowProgress.None,
        chips: List<ChipSpec> = emptyList(),
        detail: String? = null,
        hint: String? = null,
        percent: Int? = null,
        muted: Boolean = false,
        isError: Boolean = false,
        actionIcon: ImageVector? = null,
        actionLabel: String = "",
        action: (() -> Unit)? = null,
        subHeadline: String? = null
    ) = StatusInfo(headline, detail, hint, chips, progress, percent, muted, isError, actionIcon, actionLabel, action, subHeadline)

    fun fraction(pct: Int): DownloadRowProgress = if (pct > 0) DownloadRowProgress.Determinate(pct / 100f) else DownloadRowProgress.Indeterminate

    return when (item.status) {
        DownloadStatus.QUEUED -> {
            val started = item.bytesDownloaded > 0L
            val pct = item.progressPercent
            val queuePosition = FluxGetDownloadManager.downloadsFlow.value
                .filter { it.status == DownloadStatus.QUEUED }
                .sortedWith(compareBy<DownloadItem>({ it.queueOrder }, { it.id }))
                .indexOfFirst { it.id == item.id } + 1
            info(
                headline = context.getString(R.string.download_status_queued),
                progress = if (started && pct >= 0) DownloadRowProgress.Determinate(pct / 100f) else DownloadRowProgress.None,
                chips = listOfNotNull(
                    if (queuePosition > 0) ChipSpec(context.getString(R.string.downloads_queue_position, queuePosition), Icons.Rounded.FormatListNumbered) else null,
                    if (started) ChipSpec(bytesText, Icons.Rounded.Download) else sizeText?.let { ChipSpec(it, Icons.Rounded.Download) },
                    elapsedChip,
                    if (started) resumableChip else null
                ),
                percent = pct.takeIf { started && it >= 0 },
                muted = true,
                actionIcon = Icons.Rounded.Pause, actionLabel = pauseLabel, action = pause
            )
        }
        DownloadStatus.CONNECTING -> info(
            headline = context.getString(R.string.download_status_connecting),
            progress = DownloadRowProgress.Indeterminate,
            chips = listOfNotNull(sizeText?.let { ChipSpec(it, Icons.Rounded.Download) }),
            actionIcon = Icons.Rounded.Pause, actionLabel = pauseLabel, action = pause
        )
        DownloadStatus.ALLOCATING -> info(
            headline = context.getString(R.string.download_status_allocating, item.allocationProgress),
            progress = fraction(item.allocationProgress),
            chips = listOfNotNull(sizeText?.let { ChipSpec(it, Icons.Rounded.Download) })
        )
        DownloadStatus.RETRYING -> info(
            headline = if (item.retryDelaySec > 0) context.getString(R.string.download_status_retrying_in, item.retryDelaySec)
            else context.getString(R.string.download_status_retrying),
            progress = DownloadRowProgress.Indeterminate,
            chips = listOfNotNull(if (item.bytesDownloaded > 0) ChipSpec(bytesText, Icons.Rounded.Download) else null, elapsedChip),
            detail = item.errorMessage?.takeIf { it.isNotBlank() },
            hint = if (item.retryAttempt >= 5 || item.lastErrorWasServerError) context.getString(R.string.download_retry_hint) else null,
            muted = true,
            actionIcon = Icons.Rounded.Pause, actionLabel = pauseLabel, action = pause
        )
        DownloadStatus.DOWNLOADING -> {
            val isSegmented = item.segmentsTotal > 0
            val pct = if (isSegmented) item.segmentsCompleted * 100 / item.segmentsTotal else item.progressPercent
            val speed = item.speedBytesPerSec
            val speedText = if (appearance.showSpeed && speed > 0L) context.getString(R.string.download_speed_only, formatFileSize(speed)) else null
            val etaText = if (appearance.showEta && etaSeconds != null) context.getString(R.string.downloads_eta_left, formatEta(context, etaSeconds)) else null
            val subHeadline = listOfNotNull(speedText, etaText).joinToString(DOT).takeIf { it.isNotBlank() }
            val chips = listOfNotNull(
                if (speedText != null) ChipSpec(speedText, Icons.Rounded.Bolt, emphasized = true) else null,
                if (etaText != null) ChipSpec(etaText, Icons.Rounded.Schedule, emphasized = true) else null,
                streamStageLabel(context, item)?.let { ChipSpec(it, Icons.Rounded.Layers) },
                if (item.isTorrent) ChipSpec(context.getString(R.string.torrent_chip_peers, item.torrentSeeds, item.torrentPeers), Icons.Rounded.Layers) else null,
                elapsedChip,
                resumableChip
            )
            info(
                headline = bytesText,
                progress = if (pct >= 0) DownloadRowProgress.Determinate(pct / 100f) else DownloadRowProgress.Indeterminate,
                chips = chips,
                percent = pct.takeIf { it >= 0 },
                actionIcon = if (item.resumable) Icons.Rounded.Pause else null, actionLabel = pauseLabel,
                action = if (item.resumable) pause else null,
                subHeadline = subHeadline
            )
        }
        DownloadStatus.DECRYPTING -> {
            val total = item.segmentsTotal.coerceAtLeast(1)
            info(
                headline = context.getString(R.string.download_status_decrypting),
                progress = DownloadRowProgress.Determinate(item.segmentsCompleted.toFloat() / total),
                chips = listOf(ChipSpec(context.getString(R.string.download_status_segment_progress, item.segmentsCompleted, item.segmentsTotal), Icons.Rounded.Layers))
            )
        }
        DownloadStatus.MUXING -> info(
            headline = muxStatusLabel(context, item),
            progress = muxProgressFraction(item)?.let { DownloadRowProgress.Determinate(it) } ?: DownloadRowProgress.Indeterminate,
            chips = listOfNotNull(sizeText?.let { ChipSpec(it, Icons.Rounded.Download) })
        )
        DownloadStatus.CONVERTING -> info(
            headline = context.getString(R.string.download_status_converting, item.muxProgress),
            progress = fraction(item.muxProgress),
            chips = listOfNotNull(sizeText?.let { ChipSpec(it, Icons.Rounded.Download) })
        )
        DownloadStatus.COPYING_TEMP -> info(
            headline = context.getString(R.string.download_status_copying_temp, item.copyProgress),
            progress = DownloadRowProgress.Determinate(item.copyProgress / 100f),
            chips = listOfNotNull(sizeText?.let { ChipSpec(it, Icons.Rounded.Download) })
        )
        DownloadStatus.DELETING_TEMP -> info(
            headline = context.getString(R.string.download_status_deleting_temp),
            progress = DownloadRowProgress.Indeterminate
        )
        DownloadStatus.PAUSED -> {
            val pct = item.progressPercent
            val waiting = item.isWaiting
            val label = when (item.wait) {
                DownloadWait.NETWORK -> context.getString(R.string.download_paused_waiting_network)
                DownloadWait.UNMETERED -> context.getString(R.string.download_paused_waiting_unmetered)
                DownloadWait.SCHEDULE -> context.getString(R.string.download_paused_waiting_schedule)
                DownloadWait.CUSTOM_SCHEDULE -> context.getString(R.string.download_paused_waiting_custom_schedule, formatScheduledDateTime(context, item.scheduledStartAtMillis))
                DownloadWait.NONE, DownloadWait.SYSTEM -> context.getString(R.string.download_paused)
            }
            info(
                headline = listOfNotNull(label, bytesText).joinToString(DOT),
                progress = if (pct >= 0) DownloadRowProgress.Determinate(pct / 100f) else DownloadRowProgress.None,
                chips = listOfNotNull(ChipSpec(bytesText, Icons.Rounded.Download), elapsedChip, resumableChip),
                percent = pct.takeIf { it >= 0 },
                muted = true,
                actionIcon = if (waiting) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                actionLabel = if (waiting) pauseLabel else resumeLabel,
                action = if (waiting) pause else { { onResume(item.id) } }
            )
        }
        DownloadStatus.COMPLETE -> {
            val sizeStr = formatFileSize(item.bytesDownloaded)
            info(
                headline = if (item.startedAt > 0L) context.getString(R.string.download_info_with_time, sizeStr, formatRelativeTimestamp(item.startedAt)) else sizeStr,
                progress = DownloadRowProgress.Determinate(1f)
            )
        }
        DownloadStatus.FAILED -> {
            val failed = context.getString(R.string.download_status_failed_label)
            info(
                headline = if (item.startedAt > 0L) context.getString(R.string.download_info_with_time, failed, formatRelativeTimestamp(item.startedAt)) else failed,
                detail = item.errorMessage ?: context.getString(R.string.download_error_unknown),
                hint = if (item.lastErrorWasServerError) context.getString(R.string.download_retry_hint) else null,
                chips = listOfNotNull(if (item.bytesDownloaded > 0) ChipSpec(bytesText, Icons.Rounded.Download) else null),
                isError = true,
                actionIcon = Icons.Rounded.Refresh, actionLabel = retryLabel, action = { onRetry(item.id) }
            )
        }
    }
}

@Composable
internal fun DownloadsQueueContent(
    state: DownloadsUiState,
    items: List<DownloadItem>,
    allItems: List<DownloadItem>,
    hasAnyQueueItems: Boolean,
    tick: Long,
    gridState: LazyGridState,
    maxContentWidth: Dp?,
    showPulse: Boolean,
    pulseCollapsed: Boolean,
    onTogglePulseCollapsed: () -> Unit,
    totalHistory: List<Long>,
    perItemHistory: Map<Int, List<Long>>,
    onPause: (Int) -> Unit,
    onResume: (Int) -> Unit,
    onRetry: (Int) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onOpenLibrary: () -> Unit,
    onItemClick: (DownloadItem) -> Unit,
    onItemLongClick: (DownloadItem) -> Unit,
    onItemIconClick: (DownloadItem) -> Unit,
    onShowSheet: (DownloadItem) -> Unit,
    onChangeSettings: (DownloadItem) -> Unit,
    onRemove: (DownloadItem) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val working = items.filter { it.status in DownloadStatus.ACTIVELY_WORKING }
    val queued = FluxGetDownloadManager.queuedInOrder(items)
    val paused = items.filter { it.status == DownloadStatus.PAUSED }
    val failed = items.filter { it.status == DownloadStatus.FAILED }

    if (!hasAnyQueueItems && state.searchQuery.isBlank() && !showPulse) {
        DownloadsEmptyState(
            title = stringResource(R.string.downloads_queue_empty_title),
            hint = stringResource(R.string.downloads_queue_empty_hint),
            actionLabel = stringResource(R.string.downloads_open_library),
            onAction = onOpenLibrary
        )
        return
    }

    val cardAction: @Composable (DownloadItem) -> Unit = { item ->
        DownloadCard(
            item = item,
            tick = tick,
            expanded = item.id in state.expandedIds,
            isSelected = item.id in state.selectedKeys,
            isInSelectionMode = state.isInSelectionMode,
            history = perItemHistory[item.id].orEmpty(),
            onClick = { onItemClick(item) },
            onLongClick = { onItemLongClick(item) },
            onToggleSelect = { onItemIconClick(item) },
            onToggleExpand = { state.toggleExpanded(item.id) },
            onPause = onPause, onResume = onResume, onRetry = onRetry,
            onMore = { onShowSheet(item) },
            onChangeSettings = { onChangeSettings(item) },
            onRemove = { onRemove(item) }
        )
    }

    val colors = LocalFluxGetColors.current
    val density = LocalDensity.current
    val showSearchBar = hasAnyQueueItems || state.searchQuery.isNotBlank()
    val defaultSearchHeightPx = with(density) { 64.dp.roundToPx() }
    var searchBarHeightPx by remember { mutableIntStateOf(defaultSearchHeightPx) }
    val searchBarState by remember(showPulse, showSearchBar) {
        derivedStateOf {
            if (!showSearchBar) return@derivedStateOf 0 to false
            if (!showPulse) return@derivedStateOf 0 to true
            val visible = gridState.layoutInfo.visibleItemsInfo
            val spacer = visible.firstOrNull { it.key == "search_sort_spacer" }
            if (spacer != null) {
                val y = spacer.offset.y
                y.coerceAtLeast(0) to (y <= 0)
            } else {
                val pulse = visible.firstOrNull { it.key == "pulse" }
                when {
                    pulse != null -> (pulse.offset.y + pulse.size.height).coerceAtLeast(0) to false
                    visible.isEmpty() -> 0 to false
                    else -> 0 to true
                }
            }
        }
    }
    val searchBarOffsetY = searchBarState.first
    val searchBarPinned = searchBarState.second

    AdaptiveWidthContainer(maxContentWidth) {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 340.dp),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 128.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
            ) {
                if (showPulse) {
                    item(key = "pulse", span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            PulseCard(
                                allItems = allItems,
                                tick = tick,
                                history = totalHistory,
                                collapsed = pulseCollapsed,
                                onToggleCollapse = onTogglePulseCollapsed,
                                onPauseAll = onPauseAll,
                                onResumeAll = onResumeAll
                            )
                        }
                    }
                }
                if (showSearchBar) {
                    item(key = "search_sort_spacer", span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .height(with(density) { searchBarHeightPx.toDp() })
                        )
                    }
                }
                if (items.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.downloads_empty_filtered),
                        color = LocalFluxGetColors.current.secondaryText, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                }
            }
            if (working.isNotEmpty()) {
                item(key = "h_working", span = { GridItemSpan(maxLineSpan) }) { GroupHeader(stringResource(R.string.downloads_group_downloading), working.size) }
                items(working, key = { it.id }) { cardAction(it) }
            }
            if (queued.isNotEmpty()) {
                item(key = "h_queued", span = { GridItemSpan(maxLineSpan) }) {
                    GroupHeader(stringResource(R.string.downloads_group_up_next), queued.size, stringResource(R.string.downloads_up_next_hint))
                }
                itemsIndexed(queued, key = { _, item -> item.id }) { idx, item ->
                    UpNextRow(
                        item = item,
                        position = idx + 1,
                        isFirst = idx == 0,
                        isLast = idx == queued.lastIndex,
                        isSelected = item.id in state.selectedKeys,
                        isInSelectionMode = state.isInSelectionMode,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        onToggleSelect = { onItemIconClick(item) },
                        onMoveUp = { FluxGetDownloadManager.moveInQueue(item.id, -1) },
                        onMoveDown = { FluxGetDownloadManager.moveInQueue(item.id, 1) },
                        onPause = { onPause(item.id) },
                        onRemove = { onRemove(item) },
                        onMore = { onShowSheet(item) }
                    )
                }
            }
            if (paused.isNotEmpty()) {
                item(key = "h_paused", span = { GridItemSpan(maxLineSpan) }) { GroupHeader(stringResource(R.string.downloads_group_paused), paused.size) }
                items(paused, key = { it.id }) { cardAction(it) }
            }
            if (failed.isNotEmpty()) {
                item(key = "h_failed", span = { GridItemSpan(maxLineSpan) }) { GroupHeader(stringResource(R.string.downloads_group_failed), failed.size) }
                items(failed, key = { it.id }) { cardAction(it) }
            }
            }
            if (showSearchBar) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .offset { IntOffset(0, searchBarOffsetY) }
                        .onSizeChanged { if (it.height > 0) searchBarHeightPx = it.height }
                        .background(colors.background)
                ) {
                    DownloadsSearchSortRow(
                        query = state.searchQuery,
                        onQueryChange = { state.searchQuery = it },
                        hint = stringResource(R.string.downloads_search_queue_hint),
                        state = state,
                        prefs = prefs
                    )
                    if (searchBarPinned) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
                    }
                }
            }
        }
    }
}

@Composable
internal fun GroupHeader(title: String, count: Int?, trailing: String? = null) {
    val colors = LocalFluxGetColors.current
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleSmall)
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                count.toString(),
                color = colors.primary,
                style = FluxGetMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .clip(RoundedCornerShape(FluxGetRadius.Small))
                    .background(colors.primary.copy(alpha = 0.14f))
                    .padding(horizontal = 7.dp, vertical = 1.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, color = colors.secondaryText, style = MaterialTheme.typography.labelMedium.tabular(), textAlign = TextAlign.End, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
internal fun DownloadsSearchSortRow(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    state: DownloadsUiState,
    prefs: SharedPreferences,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val sortInteraction = remember { MutableInteractionSource() }
    fun applySort(key: DownloadSortKey, order: ListSortOrder) {
        state.sortKey = key
        state.sortOrder = order
        DownloadAppearance.saveSort(prefs, key, order)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(FluxGetMinTouchTarget)
                .fluxGlassSurface(shape = CircleShape, strong = true)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        hint,
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        keyboardController?.hide()
                        focusManager.clearFocus(force = true)
                    }),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(FluxGetMinTouchTarget)
                        .clip(CircleShape)
                        .semantics { role = Role.Button }
                        .clickable {
                            onQueryChange("")
                            keyboardController?.hide()
                            focusManager.clearFocus(force = true)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_clear_search),
                        tint = colors.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Box {
            Box(
                modifier = Modifier
                    .size(FluxGetMinTouchTarget)
                    .fluxGetPressScale(sortInteraction)
                    .fluxGlassSurface(shape = CircleShape, strong = true)
                    .semantics { role = Role.Button }
                    .clickable(interactionSource = sortInteraction, indication = null) { state.sortMenuOpen = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.SwapVert,
                    contentDescription = stringResource(R.string.downloads_sort),
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            DownloadsSortMenu(
                expanded = state.sortMenuOpen,
                onDismiss = { state.sortMenuOpen = false },
                sortKey = state.sortKey,
                sortOrder = state.sortOrder,
                onSortByName = { applySort(DownloadSortKey.NAME, defaultSortOrder(DownloadSortKey.NAME)) },
                onSortByDate = { applySort(DownloadSortKey.DATE, defaultSortOrder(DownloadSortKey.DATE)) },
                onSortBySize = { applySort(DownloadSortKey.SIZE, defaultSortOrder(DownloadSortKey.SIZE)) },
                onSortByStatus = { applySort(DownloadSortKey.STATUS, defaultSortOrder(DownloadSortKey.STATUS)) },
                onSortAscending = { applySort(state.sortKey, ListSortOrder.ASCENDING) },
                onSortDescending = { applySort(state.sortKey, ListSortOrder.DESCENDING) }
            )
        }
    }
}

@Composable
private fun PulseCard(
    allItems: List<DownloadItem>,
    tick: Long,
    history: List<Long>,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    val workingCount = allItems.count { it.status in DownloadStatus.ACTIVELY_WORKING }
    val transferring = allItems.any { it.status in DownloadStatus.ON_NETWORK }
    val queuedCount = allItems.count { it.status == DownloadStatus.QUEUED }
    val pausedCount = allItems.count { it.status == DownloadStatus.PAUSED }
    val speed = allItems.sumOf { if (it.status == DownloadStatus.DOWNLOADING) it.speedBytesPerSec else 0L }
    val networkSpeeds by MultiNetworkPool.speedsFlow.collectAsState()
    val remaining = allItems.filter { it.status in DownloadStatus.RUNNING_OR_QUEUED && it.totalBytes > 0L }
        .sumOf { (it.totalBytes - it.bytesDownloaded).coerceAtLeast(0L) }
    val etaSeconds = DownloadEta.overallSecondsLeft(allItems)
    val peak = history.maxOrNull() ?: 0L
    val freeBytes by produceState(initialValue = -1L, tick / 15L) {
        value = withContext(Dispatchers.IO) {
            runCatching { StatFs(Environment.getExternalStorageDirectory().path).availableBytes }.getOrDefault(-1L)
        }
    }
    val speedText = formatFileSize(speed)
    val speedNumber = speedText.substringBeforeLast(' ', speedText)
    val speedUnit = context.getString(R.string.download_speed_only, speedText.substringAfterLast(' ', "")).trim()
    val hasActiveOrQueued = workingCount + queuedCount > 0
    val canToggleAll = hasActiveOrQueued || pausedCount > 0
    val pulseShape = RoundedCornerShape(FluxGetRadius.CardHero)
    val chevronRotation by animateFloatAsState(
        targetValue = if (collapsed) 0f else 180f,
        animationSpec = FluxGetMotion.liquidSpring(),
        label = "pulseChevronRotation"
    )
    val tabularStyle = remember { TextStyle(fontFeatureSettings = TABULAR_NUMS_FEATURE) }
    val heroFillModifier = Modifier.fluxGlassSurface(shape = pulseShape, strong = true)
    val heroInk = colors.onSurface
    val heroMuted = colors.secondaryText
    val heroGraphColor = colors.accentStroke

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .then(heroFillModifier)
            .clickable(onClick = onToggleCollapse)
            .padding(horizontal = 18.dp, vertical = if (collapsed) 12.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (collapsed) 0.dp else 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FluxGlassLiveDot(
                color = if (transferring) colors.liveEmerald else colors.secondaryText,
                active = transferring,
                size = 8.dp
            )
            Spacer(Modifier.width(6.dp))
            if (collapsed) {
                Text(
                    "$speedNumber $speedUnit",
                    color = heroInk,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    pluralStringResource(R.plurals.downloads_pulse_active, workingCount, workingCount),
                    color = heroMuted,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (canToggleAll) {
                    PulseAllActionButton(
                        pausing = hasActiveOrQueued,
                        onHero = transferring,
                        onClick = if (hasActiveOrQueued) onPauseAll else onResumeAll
                    )
                }
            } else {
                Text(
                    stringResource(if (transferring) R.string.downloads_pulse_live else R.string.downloads_pulse_idle),
                    color = if (transferring) heroInk else heroMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (freeBytes >= 0L) {
                    FluxGlassBadge(
                        text = stringResource(R.string.downloads_pulse_free_space, formatFileSize(freeBytes)),
                        containerColor = colors.surfaceVariant,
                        contentColor = colors.secondaryText
                    )
                    Spacer(Modifier.width(6.dp))
                }
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = stringResource(if (collapsed) R.string.downloads_expand else R.string.downloads_collapse),
                tint = heroMuted,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRotation }
            )
        }
        AnimatedVisibility(
            visible = !collapsed,
            enter = fadeIn(FluxGetMotion.fastEaseOut(180)) + expandVertically(FluxGetMotion.liquidSpring()),
            exit = fadeOut(FluxGetMotion.fastEaseOut(140)) + shrinkVertically(FluxGetMotion.liquidSpring())
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.weight(1f)) {
                        Text(
                            speedNumber,
                            color = heroInk,
                            style = MaterialTheme.typography.displayMedium.tabular()
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            speedUnit,
                            color = heroMuted,
                            style = FluxGetMonoStyle.copy(fontSize = 13.sp),
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (peak > 0L) {
                            Text(
                                stringResource(R.string.downloads_pulse_peak, formatFileSize(peak)),
                                color = heroMuted,
                                style = FluxGetMonoStyle.copy(fontSize = 12.sp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (canToggleAll) {
                            PulseAllActionButton(
                                pausing = hasActiveOrQueued,
                                onHero = transferring,
                                onClick = if (hasActiveOrQueued) onPauseAll else onResumeAll
                            )
                        }
                    }
                }
                if (LocalDownloadAppearance.current.showTotalGraph) {
                    SpeedGraph(
                        samples = history,
                        color = heroGraphColor,
                        fillColor = colors.buttonBackground,
                        fillAlpha = if (transferring) 0.22f else 0.14f,
                        endpointColor = if (transferring) colors.liveEmerald else heroGraphColor,
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    )
                }
                if (networkSpeeds.active) {
                    PulseNetworkSpeedsRow(networkSpeeds)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PulseStat(
                        value = pluralStringResource(R.plurals.downloads_pulse_active, workingCount, workingCount),
                        label = pluralStringResource(R.plurals.downloads_pulse_queued, queuedCount, queuedCount),
                        valueColor = heroInk,
                        labelColor = heroMuted,
                        modifier = Modifier.weight(1f)
                    )
                    PulseStatDivider(colors.divider)
                    PulseStat(
                        value = if (remaining > 0L) formatFileSize(remaining) else "--",
                        label = stringResource(R.string.downloads_pulse_left),
                        valueColor = heroInk,
                        labelColor = heroMuted,
                        modifier = Modifier.weight(1f).padding(start = 12.dp)
                    )
                    PulseStatDivider(colors.divider)
                    PulseStat(
                        value = etaSeconds?.let { formatEta(context, it) } ?: "--",
                        label = stringResource(R.string.downloads_pulse_eta),
                        valueColor = heroInk,
                        labelColor = heroMuted,
                        modifier = Modifier.weight(1f).padding(start = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PulseAllActionButton(pausing: Boolean, onHero: Boolean = false, onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val interaction = remember { MutableInteractionSource() }
    val bg = when {
        pausing -> colors.surfaceVariant
        else -> colors.buttonBackground
    }
    val border = when {
        pausing -> colors.divider
        else -> colors.buttonBackground
    }
    val tint = when {
        pausing -> colors.onSurface
        else -> colors.buttonTextColor
    }
    Box(
        Modifier
            .size(FluxGetMinTouchTarget)
            .fluxGetPressScale(interaction)
            .clip(CircleShape)
            .semantics { role = Role.Button }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(targetState = pausing, label = "pulseAllIcon") { isPausing ->
                if (isPausing) {
                    Icon(
                        Icons.Rounded.Pause,
                        contentDescription = stringResource(R.string.downloads_pause_all),
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.downloads_resume_all),
                        tint = tint,
                        modifier = Modifier.size(20.dp).absoluteOffset(x = (-0.5).dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PulseNetworkSpeedsRow(snapshot: MultiNetworkSnapshot) {
    val context = LocalContext.current
    val prefs = remember(context) { PreferenceManager.getDefaultSharedPreferences(context) }
    var editingRoute by remember { mutableStateOf<String?>(null) }
    var wifiLimitAmount by remember { mutableIntStateOf(prefs[DownloadSettingsKeys.WIFI_SPEED_LIMIT_AMOUNT]) }
    var wifiLimitUnit by remember { mutableStateOf(prefs[DownloadSettingsKeys.WIFI_SPEED_LIMIT_UNIT]) }
    var cellLimitAmount by remember { mutableIntStateOf(prefs[DownloadSettingsKeys.CELLULAR_SPEED_LIMIT_AMOUNT]) }
    var cellLimitUnit by remember { mutableStateOf(prefs[DownloadSettingsKeys.CELLULAR_SPEED_LIMIT_UNIT]) }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                DownloadSettingsKeys.WIFI_SPEED_LIMIT_AMOUNT.key -> wifiLimitAmount = prefs[DownloadSettingsKeys.WIFI_SPEED_LIMIT_AMOUNT]
                DownloadSettingsKeys.WIFI_SPEED_LIMIT_UNIT.key -> wifiLimitUnit = prefs[DownloadSettingsKeys.WIFI_SPEED_LIMIT_UNIT]
                DownloadSettingsKeys.CELLULAR_SPEED_LIMIT_AMOUNT.key -> cellLimitAmount = prefs[DownloadSettingsKeys.CELLULAR_SPEED_LIMIT_AMOUNT]
                DownloadSettingsKeys.CELLULAR_SPEED_LIMIT_UNIT.key -> cellLimitUnit = prefs[DownloadSettingsKeys.CELLULAR_SPEED_LIMIT_UNIT]
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val wifiLimitLabel = if (wifiLimitAmount > 0) {
        val unitLabel = stringResource(if (wifiLimitUnit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
        stringResource(R.string.downloads_pulse_net_limit, stringResource(R.string.download_speed_limit_value, wifiLimitAmount, unitLabel))
    } else null
    val cellLimitLabel = if (cellLimitAmount > 0) {
        val unitLabel = stringResource(if (cellLimitUnit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
        stringResource(R.string.downloads_pulse_net_limit, stringResource(R.string.download_speed_limit_value, cellLimitAmount, unitLabel))
    } else null

    editingRoute?.let { routeKey ->
        val isWifi = routeKey == "wifi"
        SpeedLimitDialog(
            titleRes = if (isWifi) R.string.download_wifi_speed_limit_title else R.string.download_cellular_speed_limit_title,
            currentAmount = if (isWifi) wifiLimitAmount else cellLimitAmount,
            currentUnit = if (isWifi) wifiLimitUnit else cellLimitUnit,
            onConfirm = { amount, unit ->
                if (isWifi) {
                    wifiLimitAmount = amount
                    wifiLimitUnit = unit
                    prefs.edit()
                        .putInt(DownloadSettingsKeys.WIFI_SPEED_LIMIT_AMOUNT.key, amount)
                        .putString(DownloadSettingsKeys.WIFI_SPEED_LIMIT_UNIT.key, unit)
                        .apply()
                } else {
                    cellLimitAmount = amount
                    cellLimitUnit = unit
                    prefs.edit()
                        .putInt(DownloadSettingsKeys.CELLULAR_SPEED_LIMIT_AMOUNT.key, amount)
                        .putString(DownloadSettingsKeys.CELLULAR_SPEED_LIMIT_UNIT.key, unit)
                        .apply()
                }
                editingRoute = null
            },
            onDismiss = { editingRoute = null }
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PulseNetworkSpeedChip(
            icon = Icons.Rounded.Wifi,
            label = stringResource(R.string.downloads_pulse_net_wifi),
            ready = snapshot.wifiReady,
            bytesPerSec = snapshot.wifiBytesPerSec,
            limitLabel = wifiLimitLabel,
            onClick = { editingRoute = "wifi" },
            modifier = Modifier.weight(1f)
        )
        PulseNetworkSpeedChip(
            icon = Icons.Rounded.SignalCellularAlt,
            label = stringResource(R.string.downloads_pulse_net_cellular),
            ready = snapshot.cellularReady,
            bytesPerSec = snapshot.cellularBytesPerSec,
            limitLabel = cellLimitLabel,
            onClick = { editingRoute = "cellular" },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PulseNetworkSpeedChip(
    icon: ImageVector,
    label: String,
    ready: Boolean,
    bytesPerSec: Long,
    limitLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val streaming = ready && bytesPerSec > 0L
    val accent = when {
        streaming -> colors.liveEmerald
        ready -> colors.primary
        else -> colors.secondaryText
    }
    val valueText = if (ready) {
        stringResource(R.string.download_speed_only, formatFileSize(bytesPerSec))
    } else {
        "--"
    }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceVariant)
            .border(1.dp, if (streaming) colors.liveEmerald.copy(alpha = 0.45f) else colors.divider, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = if (ready) colors.onSurface else colors.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (limitLabel != null) {
                Text(
                    text = limitLabel,
                    color = colors.primary,
                    style = FluxGetMonoStyle.copy(fontSize = 10.sp, lineHeight = 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = valueText,
            color = if (streaming) colors.onSurface else colors.secondaryText,
            style = FluxGetMonoStyle.copy(fontSize = 12.sp),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PulseStatDivider(color: Color = LocalFluxGetColors.current.divider.copy(alpha = 0.7f)) {
    Box(
        Modifier
            .width(1.dp)
            .height(28.dp)
            .background(color)
    )
}

@Composable
private fun LiveStatusDot(active: Boolean, activeColor: Color, idleColor: Color) {
    FluxGlassLiveDot(color = if (active) activeColor else idleColor, active = active, size = 8.dp)
}

@Composable
private fun PulseStat(
    value: String,
    label: String,
    modifier: Modifier,
    valueColor: Color = LocalFluxGetColors.current.onSurface,
    labelColor: Color = LocalFluxGetColors.current.secondaryText
) {
    Column(modifier) {
        Text(
            value,
            color = valueColor,
            style = FluxGetMonoStyle.copy(fontSize = 13.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            label,
            color = labelColor,
            style = MaterialTheme.typography.labelSmall.tabular(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun PillButton(
    label: String,
    icon: ImageVector?,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false
) {
    val colors = LocalFluxGetColors.current
    val background = when {
        danger -> colors.colorErrorContainer
        filled -> colors.buttonBackground
        else -> colors.surfaceVariant
    }
    val content = when {
        danger -> colors.colorOnErrorContainer
        filled -> colors.buttonTextColor
        else -> colors.onSurface
    }
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier
            .height(FluxGetMinTouchTarget)
            .fluxGetPressScale(interactionSource)
            .clip(CircleShape)
            .background(background)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DownloadCard(
    item: DownloadItem,
    tick: Long,
    expanded: Boolean,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    history: List<Long>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit = {},
    onToggleExpand: () -> Unit,
    onPause: (Int) -> Unit,
    onResume: (Int) -> Unit,
    onRetry: (Int) -> Unit,
    onMore: () -> Unit,
    onChangeSettings: () -> Unit,
    onRemove: () -> Unit,
    etaSeconds: Long? = DownloadEta.secondsLeft(item)
) {
    val colors = LocalFluxGetColors.current
    val appearance = LocalDownloadAppearance.current
    val density = appearance.density
    val ring = appearance.progressStyle == DownloadProgressStyle.RING
    val info = downloadStatusInfo(item, onPause, onResume, onRetry, etaSeconds)
    val parts = downloadPartFractions(item)
    val shape = RoundedCornerShape(FluxGetRadius.Large)
    val accent = if (info.isError) colors.colorError else if (info.muted) colors.secondaryText else colors.accentStroke
    val tabularStyle = remember { TextStyle(fontFeatureSettings = TABULAR_NUMS_FEATURE) }

    SwipeActionsBox(
        enabled = !isInSelectionMode,
        shape = shape,
        startAction = info.action?.let { action ->
            SwipeAction(info.actionLabel, info.actionIcon ?: Icons.Rounded.PlayArrow, colors.primary, colors.onPrimary, action)
        },
        endAction = SwipeAction(stringResource(R.string.action_delete), Icons.Rounded.Delete, colors.colorErrorContainer, colors.colorOnErrorContainer, onRemove),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = density.outer)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fluxGlassSurface(
                    shape = shape,
                    strong = true,
                    tintOverride = if (isSelected) colors.primary.copy(alpha = 0.12f) else null
                )
                .then(
                    if (isSelected) Modifier.border(1.5.dp, colors.primary, shape)
                    else Modifier
                )
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(density.cardPadding),
            verticalArrangement = Arrangement.spacedBy(density.gap)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ring) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleSelect),
                        contentAlignment = Alignment.Center
                    ) {
                        ProgressRing(progress = info.progress, color = accent, modifier = Modifier.fillMaxSize())
                        DownloadThumb(
                            item = item,
                            modifier = Modifier.size(40.dp),
                            requestPx = 0,
                            corner = 20.dp,
                            iconSize = 20.dp,
                            showDuration = false,
                            showPreview = false,
                            selected = isSelected,
                            onSelectClick = onToggleSelect
                        )
                    }
                } else {
                    DownloadThumb(
                        item = item,
                        modifier = Modifier.size(44.dp),
                        requestPx = 0,
                        corner = FluxGetRadius.Tile,
                        iconSize = 22.dp,
                        showDuration = false,
                        showPreview = false,
                        selected = isSelected,
                        onSelectClick = onToggleSelect
                    )
                }
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(
                        item.filename,
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                        if (info.percent != null) {
                            Text(
                                "${info.percent}%",
                                color = accent,
                                style = FluxGetMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            info.headline,
                            color = if (info.isError) colors.colorError else colors.secondaryText,
                            style = FluxGetMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!info.subHeadline.isNullOrBlank()) {
                        Text(
                            info.subHeadline,
                            color = accent,
                            style = FluxGetMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                if (info.action != null && info.actionIcon != null) {
                    val isPlayIcon = info.actionIcon == Icons.Rounded.PlayArrow
                    val actionInteraction = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .size(48.dp)
                            .fluxGetPressScale(actionInteraction)
                            .clip(CircleShape)
                            .clickable(interactionSource = actionInteraction, indication = null, onClick = info.action),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceVariant)
                                .border(1.dp, colors.divider, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                info.actionIcon,
                                contentDescription = info.actionLabel,
                                tint = if (info.isError) colors.colorError else colors.onSurface,
                                modifier = Modifier
                                    .size(20.dp)
                                    .then(if (isPlayIcon) Modifier.absoluteOffset(x = (-0.5).dp) else Modifier)
                            )
                        }
                    }
                }
            }
            if (!ring) {
                DownloadProgressBar(info.progress, accent, showDot = !info.muted)
            }
            if (info.detail != null) {
                Text(
                    info.detail,
                    color = if (info.isError) colors.colorError else colors.secondaryText, fontSize = 13.sp, lineHeight = 18.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(FluxGetRadius.Tile)).background(
                        if (info.isError) colors.colorError.copy(alpha = 0.10f) else colors.surfaceVariant
                    ).padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            if (info.hint != null) {
                Text(info.hint, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall, lineHeight = 16.sp)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(FluxGetRadius.Small)).clickable(onClick = onToggleExpand).padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(if (expanded) R.string.downloads_collapse else R.string.downloads_expand),
                    color = colors.secondaryText, fontSize = 12.sp, style = tabularStyle, modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(if (expanded) R.string.downloads_collapse else R.string.downloads_expand),
                    tint = colors.secondaryText, modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                ExpandedDetails(item = item, info = info, parts = parts, history = history, accent = accent, onMore = onMore, onChangeSettings = onChangeSettings, onRemove = onRemove)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedDetails(
    item: DownloadItem,
    info: StatusInfo,
    parts: List<Float>?,
    history: List<Long>,
    accent: Color,
    onMore: () -> Unit,
    onChangeSettings: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (history.size >= 2 && LocalDownloadAppearance.current.showItemGraph) {
            val nonZero = history.filter { it > 0L }
            val average = if (nonZero.isNotEmpty()) nonZero.sum() / nonZero.size else 0L
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(FluxGetRadius.Card)).background(colors.primary.copy(alpha = 0.06f)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row {
                    Text(stringResource(R.string.downloads_speed_graph_title), color = colors.onSurface, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(R.string.downloads_speed_avg_peak, formatFileSize(average), formatFileSize(history.max())),
                        color = colors.secondaryText,
                        style = FluxGetMonoStyle.copy(fontSize = 11.sp),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                SpeedGraph(
                    samples = history,
                    color = accent,
                    fillColor = colors.buttonBackground,
                    fillAlpha = 0.16f,
                    endpointColor = accent,
                    modifier = Modifier.fillMaxWidth().height(72.dp)
                )
            }
        }
        if (parts != null && LocalDownloadAppearance.current.showParts) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (item.isStream) stringResource(R.string.downloads_segments_summary, item.segmentsCompleted, item.segmentsTotal)
                    else stringResource(R.string.downloads_parts_title),
                    color = colors.onSurface, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold
                )
                if (item.isStream && parts.size > 16) {
                    val cell = when {
                        parts.size > 1024 -> 5.dp
                        parts.size > 256 -> 6.dp
                        else -> 8.dp
                    }
                    val gap = if (parts.size > 256) 1.dp else 2.dp
                    PartsStrip(fractions = parts, color = accent, cellHeight = cell, gap = gap, minCellWidth = cell, maxHeight = 240.dp)
                } else {
                    PartsStrip(fractions = parts, color = accent, columns = 16, cellHeight = 14.dp, gap = 3.dp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendDot(accent, stringResource(R.string.downloads_parts_done))
                    LegendDot(accent.copy(alpha = 0.55f), stringResource(R.string.downloads_parts_active))
                    LegendDot(colors.primary.copy(alpha = 0.12f), stringResource(R.string.downloads_parts_waiting))
                }
            }
        }
        val host = sourceHost(item)
        if (host != null) {
            Text(host, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
        }
        if (item.isTorrent && item.status in DownloadStatus.NOT_FINISHED) {
            Text(
                stringResource(
                    R.string.torrent_details_line,
                    item.torrentSeeds,
                    item.torrentPeers,
                    item.torrentListSeeds,
                    item.torrentListPeers,
                    item.torrentDhtNodes
                ),
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodySmall
            )
            if (item.torrentTrackerStatus.isNotBlank()) {
                Text(
                    stringResource(R.string.torrent_details_tracker, item.torrentTrackerStatus),
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (item.status in DownloadStatus.NOT_FINISHED) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingChip(
                    text = if (item.speedLimitBytesPerSec > 0L) context.getString(R.string.download_speed_only, formatFileSize(item.speedLimitBytesPerSec))
                    else stringResource(R.string.downloads_setting_no_limit),
                    icon = Icons.Rounded.Speed, active = item.speedLimitBytesPerSec > 0L, onClick = onChangeSettings
                )
                SettingChip(
                    text = stringResource(R.string.downloads_setting_wifi_only),
                    icon = Icons.Rounded.Wifi, active = item.unmeteredOnly, onClick = onChangeSettings
                )
                if (!item.isStream) {
                    SettingChip(
                        text = when {
                            !DownloadAutoTuner.isAuto(item.multithreadingParts) ->
                                pluralStringResource(R.plurals.downloads_setting_connections, item.multithreadingParts, item.multithreadingParts)
                            item.activeConnections > 0 -> stringResource(
                                R.string.downloads_setting_auto_value,
                                pluralStringResource(R.plurals.downloads_setting_connections, item.activeConnections, item.activeConnections)
                            )
                            else -> stringResource(R.string.download_setting_auto)
                        },
                        icon = Icons.Rounded.Layers, active = false, onClick = onChangeSettings
                    )
                }
                SettingChip(text = stringResource(R.string.downloads_setting_more), icon = Icons.Rounded.Tune, active = false, onClick = onChangeSettings)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (info.action != null) {
                PillButton(label = info.actionLabel, icon = info.actionIcon, filled = true, onClick = info.action, modifier = Modifier.weight(1f))
            }
            PillButton(
                label = stringResource(R.string.action_delete),
                icon = Icons.Rounded.Delete, filled = false, danger = item.status == DownloadStatus.FAILED, onClick = onRemove, modifier = Modifier.weight(1f)
            )
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(colors.surfaceVariant).clickable(onClick = onMore),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.download_more_desc), tint = colors.onSurface, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun DownloadProgressBar(progress: DownloadRowProgress, color: Color, showDot: Boolean = true) {
    val colors = LocalFluxGetColors.current
    val track = colors.surfaceVariant
    when (progress) {
        is DownloadRowProgress.Determinate -> {
            val animatedFraction by animateFloatAsState(
                targetValue = progress.fraction.coerceIn(0f, 1f),
                animationSpec = FluxGetMotion.fastEaseOut(220),
                label = "downloadProgressDot"
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
            ) {
                val trackHeight = 4.dp.toPx()
                val dotRadius = 4.dp.toPx()
                val centerY = size.height / 2f
                val trackTop = centerY - trackHeight / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                drawRoundRect(
                    color = track,
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner
                )
                val fillWidth = (size.width * animatedFraction).coerceIn(0f, size.width)
                if (fillWidth > 0f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, trackTop),
                        size = Size(fillWidth, trackHeight),
                        cornerRadius = corner
                    )
                    if (showDot) {
                        val dotCenterX = fillWidth.coerceIn(dotRadius, (size.width - dotRadius).coerceAtLeast(dotRadius))
                        drawCircle(
                            color = color,
                            radius = dotRadius,
                            center = Offset(dotCenterX, centerY)
                        )
                    }
                }
            }
        }
        is DownloadRowProgress.Indeterminate -> LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = color,
            trackColor = track
        )
        is DownloadRowProgress.None -> Unit
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = LocalFluxGetColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, color = colors.secondaryText, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SettingChip(text: String, icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    Row(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (active) colors.primary.copy(alpha = 0.18f) else colors.primary.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (active) colors.primary else colors.secondaryText, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = if (active) colors.primary else colors.onSurface, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun UpNextRow(
    item: DownloadItem,
    position: Int,
    isFirst: Boolean,
    isLast: Boolean,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onPause: () -> Unit,
    onRemove: () -> Unit,
    onMore: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val shape = RoundedCornerShape(18.dp)
    val started = item.bytesDownloaded > 0L
    val pct = item.progressPercent
    val sizeMeta = when {
        started && item.totalBytes > 0 -> stringResource(R.string.downloads_bytes_of, formatFileSize(item.bytesDownloaded), formatFileSize(item.totalBytes))
        started -> formatFileSize(item.bytesDownloaded)
        item.totalBytes > 0 -> formatFileSize(item.totalBytes)
        else -> stringResource(R.string.downloads_size_unknown)
    }
    val meta = listOfNotNull(
        sizeMeta,
        if (started && pct >= 0) "$pct%" else null,
        if (item.unmeteredOnly) stringResource(R.string.downloads_setting_wifi_only) else null,
        sourceHost(item)
    ).joinToString(DOT)
    SwipeActionsBox(
        enabled = !isInSelectionMode,
        shape = shape,
        startAction = SwipeAction(stringResource(R.string.downloads_action_pause), Icons.Rounded.Pause, colors.primary, colors.onPrimary, onPause),
        endAction = SwipeAction(stringResource(R.string.action_delete), Icons.Rounded.Delete, colors.colorErrorContainer, colors.colorOnErrorContainer, onRemove),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fluxGlassSurface(
                    shape = shape,
                    strong = true,
                    tintOverride = if (isSelected) colors.primary.copy(alpha = 0.12f) else null
                )
                .then(
                    if (isSelected) Modifier.border(1.5.dp, colors.primary, shape)
                    else Modifier
                )
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    position.toString(),
                    color = colors.accentStroke,
                    style = FluxGetMonoStyle.copy(fontSize = 12.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(20.dp)
                )
                DownloadThumb(
                    item = item,
                    modifier = Modifier.size(40.dp),
                    requestPx = 0,
                    corner = FluxGetRadius.Tile,
                    iconSize = 20.dp,
                    showPreview = false,
                    selected = isSelected,
                    onSelectClick = onToggleSelect
                )
                Text(
                    item.filename,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f).padding(start = 10.dp, end = 4.dp)
                )
                if (!isInSelectionMode) {
                    IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.download_more_desc), tint = colors.iconTint, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 30.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 6.dp)) {
                    Text(
                        listOf(stringResource(R.string.download_status_queued), meta).filter { it.isNotBlank() }.joinToString(DOT),
                        color = colors.secondaryText,
                        style = FluxGetMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (started && pct >= 0) {
                        Spacer(Modifier.height(4.dp))
                        DownloadProgressBar(DownloadRowProgress.Determinate(pct / 100f), colors.accentStroke.copy(alpha = 0.7f), showDot = false)
                    }
                }
                if (!isInSelectionMode) {
                    IconButton(onClick = onMoveUp, enabled = !isFirst, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = stringResource(R.string.downloads_move_up), tint = if (isFirst) colors.divider else colors.iconTint, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = !isLast, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.downloads_move_down), tint = if (isLast) colors.divider else colors.iconTint, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun DownloadsEmptyState(title: String, hint: String?, actionLabel: String?, onAction: () -> Unit) {
    val colors = LocalFluxGetColors.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(84.dp).clip(RoundedCornerShape(28.dp)).background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.accentStroke, modifier = Modifier.size(38.dp))
            }
            Text(
                title, color = colors.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 18.dp)
            )
            if (hint != null) {
                Text(
                    hint, color = colors.secondaryText, style = MaterialTheme.typography.bodyMedium, lineHeight = 19.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (actionLabel != null) {
                PillButton(label = actionLabel, icon = null, filled = false, onClick = onAction, modifier = Modifier.padding(top = 20.dp))
            }
        }
    }
}
