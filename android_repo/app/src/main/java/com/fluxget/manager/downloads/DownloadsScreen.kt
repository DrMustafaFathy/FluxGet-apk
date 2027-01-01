package com.fluxget.manager.downloads

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import com.fluxget.manager.R
import com.fluxget.manager.downloads.torrent.TorrentFilesDialog
import com.fluxget.manager.downloads.torrent.TorrentLinkParser
import com.fluxget.manager.downloads.torrent.TorrentPreviewRequest
import com.fluxget.manager.ui.FluxGlassActionItem
import com.fluxget.manager.ui.FluxGlassActionOverlay
import com.fluxget.manager.ui.FluxGlassMeshBackground
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.FluxGetFloatingCapsule
import com.fluxget.manager.ui.listscreen.ListSortOrder
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetMonoStyle
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.TABULAR_NUMS_FEATURE
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.ui.theme.tabular
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch

@Composable
fun DownloadsScreen(
    state: DownloadsUiState,
    allItems: List<DownloadItem>,
    tick: Long,
    maxContentWidth: Dp?,
    onExit: () -> Unit,
    onOpenItem: (DownloadItem) -> Unit,
    onDownloadSettingsClick: () -> Unit,
    onPause: (Int) -> Unit,
    onResume: (Int) -> Unit,
    onResumeAll: () -> Unit = { allItems.filter { it.status == DownloadStatus.PAUSED }.forEach { onResume(it.id) } },
    onRetry: (Int) -> Unit,
    itemActions: DownloadItemActions,
    onAddClick: () -> Unit,
    onDeleteSelectedClick: (List<DownloadItem>) -> Unit,
    onDeleteConfirmed: (List<DownloadItem>, Boolean) -> Unit,
    onMultiRedownload: (List<DownloadItem>) -> Unit,
    onMultiCopyLink: (List<DownloadItem>) -> Unit,
    onMultiCopyFilename: (List<DownloadItem>) -> Unit,
    onMultiCopyPath: (List<DownloadItem>) -> Unit,
    onSubmitManualDownload: (ManualDownloadSubmission, onDismiss: () -> Unit, onRename: () -> Unit) -> Unit,
    onOpenBrowser: () -> Unit = {}
) {
    val colors = LocalFluxGetColors.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val totalHistory by DownloadSpeedHistory.total.collectAsState()
    val perItemHistory by DownloadSpeedHistory.perItem.collectAsState()

    val unfinished = remember(allItems, state.sortKey, state.sortOrder) {
        sortDownloads(allItems.filter { it.status != DownloadStatus.COMPLETE }, state.sortKey, state.sortOrder)
    }
    val finished = remember(allItems, state.sortKey, state.sortOrder) {
        sortDownloads(allItems.filter { it.status == DownloadStatus.COMPLETE }, state.sortKey, state.sortOrder)
    }
    val query = state.searchQuery.trim().lowercase()
    val queueItems = remember(unfinished, query) { if (query.isBlank()) unfinished else unfinished.filter { it.filename.lowercase().contains(query) } }
    val libraryItems = remember(finished, query) { if (query.isBlank()) finished else finished.filter { it.filename.lowercase().contains(query) } }
    val displayed = if (state.section == DownloadsSection.QUEUE) queueItems else libraryItems
    val selectedItems = remember(allItems, state.selectedKeys) { allItems.filter { it.id in state.selectedKeys } }
    val queueGridState = rememberLazyGridState()
    val libraryGridState = rememberLazyGridState()

    LaunchedEffect(allItems.isNotEmpty()) {
        if (allItems.isNotEmpty() && !state.sectionInitialized) {
            state.section = if (unfinished.isNotEmpty()) DownloadsSection.QUEUE else DownloadsSection.LIBRARY
            state.sectionInitialized = true
        }
    }

    val resumeAll = onResumeAll
    val pauseAll = {
        allItems.filter {
            it.status == DownloadStatus.QUEUED ||
                (it.status in DownloadStatus.ACTIVELY_WORKING && (it.resumable || it.bytesDownloaded == 0L))
        }.forEach { onPause(it.id) }
    }
    val onItemClick: (DownloadItem) -> Unit = { item ->
        focusManager.clearFocus(force = true)
        when {
            state.isInSelectionMode -> state.toggleSelection(item.id)
            item.status == DownloadStatus.COMPLETE -> when (state.appearance.tapAction) {
                DownloadTapAction.OPEN -> onOpenItem(item)
                DownloadTapAction.SHEET -> state.sheetItemId = item.id
                DownloadTapAction.SHARE -> itemActions.onShare(item)
            }
            item.status == DownloadStatus.QUEUED -> state.sheetItemId = item.id
            else -> state.toggleExpanded(item.id)
        }
    }
    val onItemLongClick: (DownloadItem) -> Unit = { item ->
        state.enterSelectionWith(item.id)
    }
    val onItemIconClick: (DownloadItem) -> Unit = { item ->
        if (state.isInSelectionMode) state.toggleSelection(item.id) else state.enterSelectionWith(item.id)
    }
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val onTogglePulseCollapsed: () -> Unit = {
        val next = !state.appearance.pulseCollapsed
        state.appearance = state.appearance.copy(pulseCollapsed = next)
        DownloadAppearance.savePulseCollapsed(prefs, next)
    }

    fun handleBack() {
        when {
            state.isInSelectionMode -> state.exitSelectionMode()
            state.searchQuery.isNotBlank() -> {
                state.searchQuery = ""
                focusManager.clearFocus(force = true)
            }
            else -> onExit()
        }
    }

    val pagerState = rememberPagerState(
        initialPage = if (state.section == DownloadsSection.QUEUE) 0 else 1,
        pageCount = { 2 }
    )
    val pagerScope = rememberCoroutineScope()
    var hasSyncedInitialSection by remember { mutableStateOf(state.sectionInitialized) }

    LaunchedEffect(state.section, state.sectionInitialized) {
        val targetPage = if (state.section == DownloadsSection.QUEUE) 0 else 1
        if (state.sectionInitialized && !hasSyncedInitialSection) {
            hasSyncedInitialSection = true
            if (pagerState.currentPage != targetPage) {
                pagerState.scrollToPage(targetPage)
            }
        } else if (pagerState.currentPage != targetPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(targetPage)
        }
    }
    LaunchedEffect(pagerState.settledPage) {
        val pageSection = if (pagerState.settledPage == 0) DownloadsSection.QUEUE else DownloadsSection.LIBRARY
        if (state.section != pageSection) {
            state.section = pageSection
            state.sectionInitialized = true
        }
    }

    var quickAddOpen by remember { mutableStateOf(false) }
    var dockVisibleByScroll by remember { mutableStateOf(true) }
    val activeGridState = if (state.section == DownloadsSection.QUEUE) queueGridState else libraryGridState

    LaunchedEffect(state.section, state.isInSelectionMode, quickAddOpen) {
        dockVisibleByScroll = true
        state.sortMenuOpen = false
    }
    LaunchedEffect(activeGridState.canScrollBackward) {
        if (!activeGridState.canScrollBackward) dockVisibleByScroll = true
    }

    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible && !quickAddOpen && state.sheetItemId == null) {
            focusManager.clearFocus(force = true)
        }
        wasImeVisible = imeVisible
    }

    val dockScrollConnection = remember(state.section, queueGridState, libraryGridState, focusManager) {
        object : NestedScrollConnection {
            private var downAccumulated = 0f
            private var upAccumulated = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (abs(available.y) <= abs(available.x)) return Offset.Zero
                focusManager.clearFocus(force = true)
                val currentGrid = if (state.section == DownloadsSection.QUEUE) queueGridState else libraryGridState
                if (available.y < 0f && currentGrid.canScrollForward) {
                    upAccumulated = 0f
                    downAccumulated += -available.y
                    if (downAccumulated > 24f && dockVisibleByScroll) {
                        dockVisibleByScroll = false
                    }
                } else if (available.y > 0f) {
                    downAccumulated = 0f
                    upAccumulated += available.y
                    if (upAccumulated > 6f && !dockVisibleByScroll) {
                        dockVisibleByScroll = true
                    }
                }
                return Offset.Zero
            }
        }
    }

    val bottomMode = when {
        state.isInSelectionMode -> BottomBarMode.SELECTION
        state.sortMenuOpen -> BottomBarMode.HIDDEN
        dockVisibleByScroll || quickAddOpen -> BottomBarMode.DOCK
        else -> BottomBarMode.HIDDEN
    }

    val torrentFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            state.torrentPreviewRequest = TorrentPreviewRequest(
                sourceUri = uri.toString(),
                contentUri = uri.toString()
            )
        }
    }

    fun clipboardUrlPreview(): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        return text.takeIf {
            it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("https://", ignoreCase = true) ||
                it.startsWith("magnet:", ignoreCase = true)
        }
    }

    val quickAddLabel = stringResource(R.string.downloads_dock_add)
    val quickPasteLabel = stringResource(R.string.address_bar_paste)
    val quickTorrentLabel = stringResource(R.string.download_manual_pick_torrent)
    val quickCloseLabel = stringResource(R.string.action_cancel)
    val clipboardEmptyMessage = stringResource(R.string.downloads_clipboard_empty)

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .pointerInput(focusManager) {
                detectTapGestures(onTap = { focusManager.clearFocus(force = true) })
            }
    ) {
        Box(
            Modifier.fillMaxSize()
        ) {
            FluxGlassMeshBackground()
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SectionSwitch(
                        section = state.section,
                        pageProgress = remember(pagerState) {
                            { (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f) }
                        },
                        queueCount = unfinished.size,
                        libraryCount = finished.size,
                        activeCount = allItems.count { it.status in DownloadStatus.ACTIVELY_WORKING },
                        onSelect = { target ->
                            focusManager.clearFocus(force = true)
                            state.section = target
                            state.sectionInitialized = true
                            val page = if (target == DownloadsSection.QUEUE) 0 else 1
                            pagerScope.launch { pagerState.animateScrollToPage(page) }
                        }
                    )
                    AnimatedVisibility(
                        visible = state.isInSelectionMode,
                        enter = expandVertically(FluxGetMotion.layoutSpring()) + fadeIn(FluxGetMotion.fastEaseOut(160)),
                        exit = shrinkVertically(FluxGetMotion.layoutSpring()) + fadeOut(FluxGetMotion.fastEaseOut(120))
                    ) {
                        DownloadsSelectionCapsule(
                            selectedCount = state.selectedCount,
                            onClose = { state.exitSelectionMode() },
                            onSelectAll = { state.selectAll(displayed.map { it.id }) },
                            onDeselectAll = { state.deselectAll() }
                        )
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(dockScrollConnection)) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        if (page == 0) {
                            DownloadsQueueContent(
                                state = state,
                                items = queueItems,
                                allItems = allItems,
                                hasAnyQueueItems = unfinished.isNotEmpty(),
                                tick = tick,
                                gridState = queueGridState,
                                maxContentWidth = maxContentWidth,
                                showPulse = unfinished.isNotEmpty() && query.isBlank() && state.appearance.showLiveStats,
                                pulseCollapsed = state.appearance.pulseCollapsed,
                                onTogglePulseCollapsed = onTogglePulseCollapsed,
                                totalHistory = totalHistory,
                                perItemHistory = perItemHistory,
                                onPause = onPause, onResume = onResume, onRetry = onRetry,
                                onPauseAll = pauseAll,
                                onResumeAll = resumeAll,
                                onOpenLibrary = {
                                    state.section = DownloadsSection.LIBRARY
                                    pagerScope.launch { pagerState.animateScrollToPage(1) }
                                },
                                onItemClick = onItemClick,
                                onItemLongClick = onItemLongClick,
                                onItemIconClick = onItemIconClick,
                                onShowSheet = { state.sheetItemId = it.id },
                                onChangeSettings = { itemActions.onChangeSettings(it) },
                                onRemove = { itemActions.onRemove(it) }
                            )
                        } else {
                            DownloadsLibraryContent(
                                state = state,
                                items = libraryItems,
                                hasAnyLibraryItems = finished.isNotEmpty(),
                                gridState = libraryGridState,
                                maxContentWidth = maxContentWidth,
                                onItemClick = onItemClick,
                                onItemLongClick = onItemLongClick,
                                onItemIconClick = onItemIconClick,
                                onShowSheet = { state.sheetItemId = it.id },
                                onShare = { itemActions.onShare(it) },
                                onRemove = { itemActions.onRemove(it) }
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = bottomMode,
                        transitionSpec = {
                            (slideInVertically(FluxGetMotion.liquidSpring()) { it / 2 } +
                                fadeIn(FluxGetMotion.fastEaseOut(180)) +
                                scaleIn(initialScale = 0.94f, animationSpec = FluxGetMotion.fastEaseOut(180))) togetherWith
                                (slideOutVertically(FluxGetMotion.fastEaseOut(150)) { it / 2 } +
                                    fadeOut(FluxGetMotion.fastEaseOut(130)) +
                                    scaleOut(targetScale = 0.94f, animationSpec = FluxGetMotion.fastEaseOut(130)))
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                        label = "downloadsBottomBar"
                    ) { mode ->
                        when (mode) {
                            BottomBarMode.SELECTION -> SelectionActionBar(
                                enabled = selectedItems.isNotEmpty(),
                                onRedownload = { onMultiRedownload(selectedItems) },
                                onCopyLink = { onMultiCopyLink(selectedItems) },
                                onCopyName = { onMultiCopyFilename(selectedItems) },
                                onDelete = { onDeleteSelectedClick(selectedItems) },
                                onMore = {
                                    val single = selectedItems.singleOrNull()
                                    if (single != null) state.sheetItemId = single.id else state.selectionSheetOpen = true
                                }
                            )
                            BottomBarMode.DOCK -> FloatingDownloadsDock(
                                onOpenBrowser = onOpenBrowser,
                                onAddClick = { quickAddOpen = true },
                                onDownloadSettingsClick = onDownloadSettingsClick
                            )
                            BottomBarMode.HIDDEN -> Spacer(Modifier.size(1.dp))
                        }
                    }
                }
            }
        }

        val clipboardPreview = remember(quickAddOpen) { if (quickAddOpen) clipboardUrlPreview() else null }
        val overlayActions = listOf(
            FluxGlassActionItem(
                label = quickTorrentLabel,
                icon = Icons.Rounded.FolderOpen,
                onClick = {
                    torrentFileLauncher.launch(
                        arrayOf("application/x-bittorrent", "application/octet-stream", "*/*")
                    )
                }
            ),
            FluxGlassActionItem(
                label = quickPasteLabel,
                subtitle = clipboardPreview?.removePrefix("https://")?.removePrefix("http://")?.take(36),
                icon = Icons.Rounded.ContentPaste,
                onClick = {
                    val clip = clipboardUrlPreview()
                    when {
                        clip == null -> Toast.makeText(context, clipboardEmptyMessage, Toast.LENGTH_SHORT).show()
                        TorrentLinkParser.isMagnetUri(clip) || TorrentLinkParser.isTorrentUrl(clip) -> {
                            state.torrentPreviewRequest = TorrentPreviewRequest(sourceUri = clip)
                        }
                        else -> {
                            state.manualDownloadPrefillUrl = clip
                            state.manualDownloadSession = null
                            state.manualDownloadDialogOpen = true
                        }
                    }
                }
            ),
            FluxGlassActionItem(
                label = quickAddLabel,
                icon = Icons.Rounded.Add,
                emphasized = true,
                onClick = onAddClick
            )
        )
        FluxGlassActionOverlay(
            visible = quickAddOpen,
            actions = overlayActions,
            closeContentDescription = quickCloseLabel,
            centerAligned = true,
            onDismiss = { quickAddOpen = false }
        )
    }

    state.sheetItemId?.let { id ->
        val liveItem = allItems.firstOrNull { it.id == id }
        if (liveItem == null) {
            LaunchedEffect(id) { state.sheetItemId = null }
        } else {
            DownloadItemSheet(
                item = liveItem,
                itemActions = itemActions,
                onPause = onPause, onResume = onResume, onRetry = onRetry,
                onViewLog = { state.logViewerId = liveItem.id },
                onDismiss = { state.sheetItemId = null }
            )
        }
    }

    if (state.selectionSheetOpen && state.isInSelectionMode && selectedItems.size > 1) {
        DownloadsSelectionSheet(
            count = selectedItems.size,
            onRedownload = { onMultiRedownload(selectedItems) },
            onCopyLink = { onMultiCopyLink(selectedItems) },
            onCopyName = { onMultiCopyFilename(selectedItems) },
            onCopyPath = { onMultiCopyPath(selectedItems) },
            onDelete = { onDeleteSelectedClick(selectedItems) },
            onDismiss = { state.selectionSheetOpen = false }
        )
    } else if (state.selectionSheetOpen) {
        LaunchedEffect(Unit) { state.selectionSheetOpen = false }
    }

    state.logViewerId?.let { logId ->
        DownloadLogViewer(
            logId = logId,
            title = if (logId == DownloadLog.GLOBAL_ID) stringResource(R.string.download_log_title)
            else stringResource(R.string.download_log_item_title, allItems.firstOrNull { it.id == logId }?.filename ?: "#$logId"),
            onDismiss = { state.logViewerId = null }
        )
    }

    val pendingDelete = state.deleteConfirmItems
    if (pendingDelete != null) {
        DownloadsDeleteConfirmDialog(
            count = pendingDelete.size,
            onDismiss = { state.deleteConfirmItems = null },
            onConfirm = { deleteFromStorage ->
                state.deleteConfirmItems = null
                onDeleteConfirmed(pendingDelete, deleteFromStorage)
            }
        )
    }

    val progress = state.deleteProgress
    if (progress != null) {
        DownloadsDeleteProgressDialog(progress)
    }

    state.propertiesItem?.let { snapshot ->
        val liveItem = allItems.firstOrNull { it.id == snapshot.id }
        if (liveItem == null) {
            LaunchedEffect(snapshot.id) { state.propertiesItem = null }
        } else {
            DownloadPropertiesDialog(
                item = liveItem,
                tick = tick,
                onDismiss = { state.propertiesItem = null },
                onShare = { itemActions.onShare(it) },
                onOpen = { itemActions.onOpen(it) }
            )
        }
    }
    state.renameItem?.let { item ->
        DownloadRenameDialog(item = item, onDismiss = { state.renameItem = null })
    }
    state.changeSettingsItem?.let { item ->
        DownloadChangeSettingsDialog(item = item, onDismiss = { state.changeSettingsItem = null })
    }
    state.updateLinkItem?.let { item ->
        DownloadUpdateLinkDialog(item = item, onDismiss = { state.updateLinkItem = null })
    }
    if (state.manualDownloadDialogOpen) {
        androidx.compose.runtime.key(state.manualDownloadPrefillUrl, state.manualDownloadSession) {
            DownloadManualDialog(
                prefillUrl = state.manualDownloadPrefillUrl,
                session = state.manualDownloadSession,
                onDismiss = { state.manualDownloadDialogOpen = false; state.manualDownloadPrefillUrl = null; state.manualDownloadSession = null },
                onSubmit = onSubmitManualDownload
            )
        }
    }
    state.torrentFilesItem?.let { item ->
        val ctx = LocalContext.current
        val liveItem = allItems.firstOrNull { it.id == item.id }
        if (liveItem == null) {
            LaunchedEffect(item.id) { state.torrentFilesItem = null }
        } else {
            TorrentFilesDialog(
                item = liveItem,
                onDismiss = { state.torrentFilesItem = null },
                onApply = { selectedIndices, wantedBytes ->
                    state.torrentFilesItem = null
                    val updated = FluxGetDownloadManager.updateTorrentSelectedFiles(
                        context = ctx,
                        itemId = liveItem.id,
                        selectedIndices = selectedIndices,
                        fallbackWantedBytes = wantedBytes
                    )
                    if (updated) {
                        Toast.makeText(ctx, ctx.getString(R.string.torrent_select_files_updated), Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

private enum class BottomBarMode { DOCK, SELECTION, HIDDEN }

@Composable
private fun DownloadsSelectionCapsule(
    selectedCount: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        FluxGetFloatingCapsule(
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(FluxGetMinTouchTarget)) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.history_cancel_selection_desc),
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = stringResource(R.string.downloads_selected_count, selectedCount),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall.tabular(),
                modifier = Modifier.weight(1f).padding(start = 2.dp, end = 6.dp)
            )
            val deselectEnabled = selectedCount > 0
            SelectionCapsuleIconButton(
                icon = Icons.Rounded.SelectAll,
                contentDescription = stringResource(R.string.history_select_all),
                tint = colors.primary,
                enabled = true,
                onClick = onSelectAll
            )
            SelectionCapsuleIconButton(
                icon = Icons.Rounded.Deselect,
                contentDescription = stringResource(R.string.history_deselect_all),
                tint = if (deselectEnabled) colors.onSurface else colors.secondaryText.copy(alpha = 0.45f),
                enabled = deselectEnabled,
                onClick = onDeselectAll
            )
        }
    }
}

@Composable
private fun SelectionCapsuleIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(FluxGetMinTouchTarget)
            .fluxGetPressScale(interactionSource)
            .clip(CircleShape)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SectionSwitch(
    section: DownloadsSection,
    pageProgress: () -> Float,
    queueCount: Int,
    libraryCount: Int,
    activeCount: Int,
    onSelect: (DownloadsSection) -> Unit
) {
    val colors = LocalFluxGetColors.current
    val libraryBlend by remember(pageProgress) { derivedStateOf { pageProgress().coerceIn(0f, 1f) } }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        FluxGetFloatingCapsule(
            contentPadding = PaddingValues(4.dp)
        ) {
            BoxWithConstraints(
                Modifier
                    .widthIn(min = 248.dp, max = 312.dp)
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                val segmentWidth = maxWidth / 2f
                Box(
                    Modifier
                        .offset {
                            val halfPx = constraints.maxWidth / 2f
                            IntOffset((halfPx * pageProgress().coerceIn(0f, 1f)).roundToInt(), 0)
                        }
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colors.buttonBackground)
                )
                Row(Modifier.fillMaxSize()) {
                    SectionTab(
                        label = stringResource(R.string.downloads_section_queue),
                        count = queueCount,
                        live = activeCount > 0,
                        selected = section == DownloadsSection.QUEUE,
                        selectionFraction = 1f - libraryBlend,
                        onClick = { onSelect(DownloadsSection.QUEUE) },
                        modifier = Modifier.weight(1f)
                    )
                    SectionTab(
                        label = stringResource(R.string.downloads_section_library),
                        count = libraryCount,
                        live = false,
                        selected = section == DownloadsSection.LIBRARY,
                        selectionFraction = libraryBlend,
                        onClick = { onSelect(DownloadsSection.LIBRARY) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTab(
    label: String,
    count: Int,
    live: Boolean,
    selected: Boolean,
    selectionFraction: Float,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = LocalFluxGetColors.current
    val content = lerp(colors.onSurface.copy(alpha = 0.85f), colors.buttonTextColor, selectionFraction.coerceIn(0f, 1f))
    val interactionSource = remember { MutableInteractionSource() }
    val dotAlpha = if (live) {
        val transition = rememberInfiniteTransition(label = "tabLiveDot")
        val a by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(FluxGetMotion.PULSE_DOT_DURATION_MS, easing = LinearEasing),
                RepeatMode.Reverse
            ),
            label = "tabLiveDotAlpha"
        )
        a
    } else 1f
    Row(
        modifier
            .fillMaxSize()
            .fluxGetPressScale(interactionSource)
            .clip(CircleShape)
            .semantics { role = Role.Tab }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (live) {
            Box(
                Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = dotAlpha }
                    .clip(CircleShape)
                    .background(colors.liveEmerald)
                    .then(
                        if (selected) Modifier.border(1.dp, colors.buttonTextColor.copy(alpha = 0.35f), CircleShape)
                        else Modifier
                    )
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            color = content,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(5.dp))
        Text(
            count.toString(),
            color = content.copy(alpha = if (selected) 0.88f else 0.62f),
            style = FluxGetMonoStyle.copy(fontSize = 12.sp),
            maxLines = 1
        )
    }
}

@Composable
private fun FloatingDownloadsDock(
    onOpenBrowser: () -> Unit,
    onAddClick: () -> Unit,
    onDownloadSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    FluxGetFloatingCapsule(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        DockIconButton(
            icon = Icons.Rounded.Language,
            contentDescription = stringResource(R.string.downloads_dock_browser),
            tint = colors.onSurface,
            onClick = onOpenBrowser
        )
        Spacer(Modifier.width(24.dp))
        DockPrimaryAddButton(
            contentDescription = stringResource(R.string.downloads_dock_add),
            onClick = onAddClick
        )
        Spacer(Modifier.width(24.dp))
        DockIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = stringResource(R.string.settings),
            tint = colors.onSurface,
            onClick = onDownloadSettingsClick
        )
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(FluxGetMinTouchTarget)
            .fluxGetPressScale(interactionSource)
            .clip(CircleShape)
            .semantics { role = Role.Button }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun DockPrimaryAddButton(
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(68.dp)
            .height(FluxGetMinTouchTarget)
            .fluxGetPressScale(interactionSource)
            .clip(CircleShape)
            .background(colors.buttonBackground)
            .semantics { role = Role.Button }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        Icon(
            Icons.Rounded.Add,
            contentDescription = contentDescription,
            tint = colors.buttonTextColor,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun SelectionActionBar(
    enabled: Boolean,
    onRedownload: () -> Unit,
    onCopyLink: () -> Unit,
    onCopyName: () -> Unit,
    onDelete: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    FluxGetFloatingCapsule(
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .fillMaxWidth()
    ) {
        SelectionAction(Icons.Rounded.Refresh, stringResource(R.string.downloads_sheet_redownload), enabled, false, onRedownload, Modifier.weight(1f))
        SelectionAction(Icons.Rounded.Link, stringResource(R.string.downloads_sheet_copy_link), enabled, false, onCopyLink, Modifier.weight(1f))
        SelectionAction(Icons.Rounded.ContentCopy, stringResource(R.string.downloads_sheet_copy_name), enabled, false, onCopyName, Modifier.weight(1f))
        SelectionAction(Icons.Rounded.Delete, stringResource(R.string.action_delete), enabled, true, onDelete, Modifier.weight(1f))
        SelectionAction(Icons.Rounded.MoreHoriz, stringResource(R.string.downloads_selection_more), enabled, false, onMore, Modifier.weight(1f))
    }
}

@Composable
private fun SelectionAction(icon: ImageVector, label: String, enabled: Boolean, danger: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = LocalFluxGetColors.current
    val tint = when {
        !enabled -> colors.secondaryText.copy(alpha = 0.5f)
        danger -> colors.colorError
        else -> colors.onSurface
    }
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier
            .fluxGetPressScale(interactionSource)
            .clip(CircleShape)
            .semantics { role = Role.Button }
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            label,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun DownloadsDeleteConfirmDialog(count: Int, onDismiss: () -> Unit, onConfirm: (Boolean) -> Unit) {
    val colors = LocalFluxGetColors.current
    var deleteFromStorage by remember { mutableStateOf(false) }
    FluxGetDialog(
        title = stringResource(R.string.downloads_delete_confirm_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(
                    label = stringResource(R.string.action_cancel),
                    color = colors.secondaryText,
                    onClick = onDismiss
                )
                if (deleteFromStorage) {
                    com.fluxget.manager.ui.HoldToConfirmButton(
                        label = stringResource(R.string.downloads_hold_to_delete),
                        onConfirmed = { onConfirm(true) }
                    )
                } else {
                    FluxGetDialogButton(
                        label = stringResource(R.string.action_delete),
                        style = com.fluxget.manager.ui.FluxGetDialogButtonStyle.DESTRUCTIVE,
                        onClick = { onConfirm(false) }
                    )
                }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.downloads_delete_confirm_message, count), color = colors.onSurface, fontSize = 14.sp)
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(FluxGetRadius.Small)).clickable { deleteFromStorage = !deleteFromStorage }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluxGetCheckbox(checked = deleteFromStorage, onCheckedChange = { deleteFromStorage = it })
                Text(stringResource(R.string.downloads_delete_also_from_storage), color = colors.onSurface, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun DownloadsDeleteProgressDialog(progress: DeleteProgress) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = stringResource(R.string.downloads_deleting_title),
        onDismiss = {},
        cancelable = false,
        footer = {}
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            LinearProgressIndicator(
                progress = { if (progress.total > 0) progress.done.toFloat() / progress.total else 0f },
                modifier = Modifier.fillMaxWidth(),
                color = colors.primary, trackColor = colors.surfaceVariant
            )
            Text(
                stringResource(R.string.downloads_deleting_progress, progress.done, progress.total),
                color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

private val statusPriority = mapOf(
    DownloadStatus.DOWNLOADING to 0, DownloadStatus.CONNECTING to 0, DownloadStatus.ALLOCATING to 0,
    DownloadStatus.DECRYPTING to 0, DownloadStatus.MUXING to 0, DownloadStatus.CONVERTING to 0,
    DownloadStatus.COPYING_TEMP to 0, DownloadStatus.DELETING_TEMP to 0,
    DownloadStatus.RETRYING to 1, DownloadStatus.QUEUED to 2, DownloadStatus.PAUSED to 3,
    DownloadStatus.FAILED to 4, DownloadStatus.COMPLETE to 5
)

private fun sortDownloads(
    items: List<DownloadItem>,
    sortKey: DownloadSortKey,
    sortOrder: ListSortOrder
): List<DownloadItem> {
    val sorted = when (sortKey) {
        DownloadSortKey.NAME -> items.sortedBy { it.filename.lowercase() }
        DownloadSortKey.DATE -> items.sortedBy { it.startedAt }
        DownloadSortKey.SIZE -> items.sortedBy { it.totalBytes }
        DownloadSortKey.STATUS -> items.sortedBy { statusPriority[it.status] ?: 99 }
    }
    return if (sortOrder == ListSortOrder.DESCENDING && sortKey != DownloadSortKey.STATUS) sorted.reversed() else sorted
}
