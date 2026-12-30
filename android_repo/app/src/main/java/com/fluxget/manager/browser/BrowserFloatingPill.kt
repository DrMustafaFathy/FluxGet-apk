package com.fluxget.manager.browser

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.downloads.DownloadStatus
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.downloads.ytdlp.YtDlpPrefetchManager
import com.fluxget.manager.downloads.ytdlp.YtDlpPrefetchState
import com.fluxget.manager.mediacapture.FacebookMediaFilter
import com.fluxget.manager.mediacapture.MediaCapturePostDedupe
import com.fluxget.manager.mediacapture.MediaCaptureStore
import com.fluxget.manager.mediacapture.PageMediaIdentity
import com.fluxget.manager.ui.status.formatCompactCount
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.ui.theme.tabular
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val PREF_PILL_SIDE_RIGHT = "browser_floating_pill_side_right"
private const val PREF_PILL_OFFSET_Y_FRAC = "browser_floating_pill_offset_y_frac"

/**
 * Translucent floating dock for Media Capture and Back to Downloads in unified single-bar mode.
 *
 * Uses independent translated surfaces (no AnimatedContent resize clip) so rounded shadows never
 * flash square and the docked peek handle sits flush against the chosen screen edge.
 */
@Composable
internal fun BrowserFloatingPill(
    state: MainUiState,
    topInsetPx: Int,
    bottomInsetPx: Int,
    onMediaCaptureClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalFluxGetColors.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }

    val activeTabId = state.activeTabId
    val pageUrlHint = if (state.addressBarPosition == AddressBarPosition.BOTTOM) {
        state.addressBarTextBottom
    } else {
        state.addressBarTextTop
    }

    val mediaCaptureCount = if (state.isMediaCaptureEnabled && activeTabId != null) {
        val items by MediaCaptureStore.observe(activeTabId).collectAsState()
        val activeContext by MediaCaptureStore.observeActiveContext(activeTabId).collectAsState()
        val pageUrl = MediaCaptureStore.pageUrlFor(activeTabId)?.takeIf { it.isNotBlank() }
            ?: activeContext?.pageUrl?.takeIf { it.isNotBlank() }
            ?: pageUrlHint
        remember(items, pageUrl, activeContext) {
            MediaCapturePostDedupe.dedupe(FacebookMediaFilter.filter(items, pageUrl, activeContext)).size
        }
    } else 0

    val ytPrefetchState by if (state.isMediaCaptureEnabled && activeTabId != null) {
        YtDlpPrefetchManager.observe(activeTabId).collectAsState()
    } else {
        remember { mutableStateOf<YtDlpPrefetchState>(YtDlpPrefetchState.Idle) }
    }
    val currentYtVideoId = remember(pageUrlHint) { PageMediaIdentity.youtubeVideoId(pageUrlHint) }
    val ytPrefetchLoading = currentYtVideoId != null &&
        (ytPrefetchState as? YtDlpPrefetchState.Loading)?.videoId == currentYtVideoId
    val ytPrefetchReady = currentYtVideoId != null &&
        (ytPrefetchState as? YtDlpPrefetchState.Ready)?.videoId == currentYtVideoId
    val hasMediaSignal = mediaCaptureCount > 0 || ytPrefetchReady
    val allDownloads by FluxGetDownloadManager.downloadsFlow.collectAsState()
    val downloadsActiveCount = remember(allDownloads) {
        allDownloads.count { it.status in DownloadStatus.RUNNING_OR_QUEUED }
    }
    val hasEdgeSignal = hasMediaSignal || downloadsActiveCount > 0

    var onRightEdge by remember { mutableStateOf(prefs.getBoolean(PREF_PILL_SIDE_RIGHT, true)) }
    var offsetYFrac by remember { mutableFloatStateOf(prefs.getFloat(PREF_PILL_OFFSET_Y_FRAC, 0f).coerceIn(0f, 1f)) }
    var userManuallyHidden by remember { mutableStateOf(true) }
    var userExpandedWhileScrolled by remember { mutableStateOf(false) }

    val hideFraction = maxOf(state.topBarFraction, state.bottomBarFraction)
    val autoHidden = state.floatingPillScrollDocked || hideFraction > 0.35f

    LaunchedEffect(autoHidden) {
        if (!autoHidden) userExpandedWhileScrolled = false
    }

    var lastDismissTick by remember { mutableIntStateOf(state.floatingPillDismissTick) }
    LaunchedEffect(state.floatingPillDismissTick) {
        if (state.floatingPillDismissTick != lastDismissTick) {
            lastDismissTick = state.floatingPillDismissTick
            if (!userManuallyHidden && !(autoHidden && !userExpandedWhileScrolled)) {
                userManuallyHidden = true
                userExpandedWhileScrolled = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { state.floatingPillBounds.setEmpty() }
    }

    val docked = userManuallyHidden || (autoHidden && !userExpandedWhileScrolled)

    val glassFill = colors.capsuleBackground
    val glassBorder = BorderStroke(1.dp, if (hasMediaSignal) colors.accentStroke else colors.capsuleBorder)
    val glowColor = colors.capsuleAmbientGlow
    val highlightTop = if (colors.isLight) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f)

    val edgeMarginPx = with(density) { 16.dp.toPx() }
    val tuckPaddingPx = with(density) { 28.dp.toPx() }
    val verticalGapPx = with(density) { 12.dp.toPx() }

    val barBottomClearancePx = if (state.addressBarPosition == AddressBarPosition.BOTTOM) {
        maxOf(((1f - state.bottomBarFraction) * state.bottomBarFullHeightPx).toInt(), bottomInsetPx) + verticalGapPx
    } else {
        bottomInsetPx + with(density) { 16.dp.toPx() }
    }
    val barTopClearancePx = if (state.addressBarPosition == AddressBarPosition.TOP) {
        val visibleTopBar = (state.topBarFullHeightPx - topInsetPx).coerceAtLeast(0) * (1f - state.topBarFraction)
        topInsetPx + visibleTopBar + verticalGapPx
    } else {
        topInsetPx + verticalGapPx
    }

    val dockProgress by animateFloatAsState(
        targetValue = if (docked) 1f else 0f,
        animationSpec = FluxGetMotion.tactileSpring(),
        label = "floatingPillDock"
    )
    val edgeFraction by animateFloatAsState(
        targetValue = if (onRightEdge) 1f else 0f,
        animationSpec = FluxGetMotion.tactileSpring(),
        label = "floatingPillSide"
    )

    val dragXAnim = remember { Animatable(0f) }
    var isDraggingY by remember { mutableStateOf(false) }
    var dragYBasePx by remember { mutableFloatStateOf(0f) }

    var pillWidthPx by remember { mutableIntStateOf(0) }
    var pillHeightPx by remember { mutableIntStateOf(0) }
    var handleWidthPx by remember { mutableIntStateOf(0) }
    var handleHeightPx by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val activeHeightPx = (if (docked) handleHeightPx else pillHeightPx).coerceAtLeast(with(density) { 52.dp.toPx().toInt() })
        val maxTravelYPx = (containerHeightPx - barBottomClearancePx - barTopClearancePx - activeHeightPx).coerceAtLeast(0f)

        val currentUpwardOffsetPx = if (isDraggingY) {
            dragYBasePx.coerceIn(0f, maxTravelYPx)
        } else {
            (offsetYFrac * maxTravelYPx).coerceIn(0f, maxTravelYPx)
        }

        val effectiveOffsetYFrac = if (maxTravelYPx > 0f) (currentUpwardOffsetPx / maxTravelYPx).coerceIn(0f, 1f) else 0f

        fun saveVerticalFraction(frac: Float) {
            val clamped = frac.coerceIn(0f, 1f)
            offsetYFrac = clamped
            prefs.edit().putFloat(PREF_PILL_OFFSET_Y_FRAC, clamped).apply()
        }

        fun saveSide(right: Boolean) {
            onRightEdge = right
            prefs.edit().putBoolean(PREF_PILL_SIDE_RIGHT, right).apply()
        }

        val restLeftX = edgeMarginPx
        val restRightX = (containerWidthPx - pillWidthPx - edgeMarginPx).coerceAtLeast(restLeftX)
        val pillBaseX = restLeftX + (restRightX - restLeftX) * edgeFraction
        val tuckDirection = if (edgeFraction >= 0.5f) 1f else -1f
        val pillHideDistance = pillWidthPx + edgeMarginPx + tuckPaddingPx
        val pillOffsetX = pillBaseX + dragXAnim.value + tuckDirection * pillHideDistance * dockProgress
        val pillOffsetY = containerHeightPx - barBottomClearancePx - pillHeightPx - currentUpwardOffsetPx

        // Expanded floating pill (rendered independently, never clipped by AnimatedContent)
        if (dockProgress < 0.995f || pillWidthPx == 0) {
            val dragThresholdX = (containerWidthPx * 0.22f).coerceAtLeast(with(density) { 72.dp.toPx() })
            val dockDragThresholdX = with(density) { 56.dp.toPx() }
            Surface(
                shape = CircleShape,
                color = glassFill,
                border = glassBorder,
                shadowElevation = 10.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .onSizeChanged {
                        pillWidthPx = it.width
                        pillHeightPx = it.height
                    }
                    .offset { IntOffset(pillOffsetX.roundToInt(), pillOffsetY.roundToInt()) }
                    .drawBehind {
                        val glowInsetX = size.width * 0.04f
                        val glowHeight = size.height * 0.85f
                        val glowTop = size.height * 0.28f
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(glowColor, Color.Transparent),
                                center = Offset(size.width / 2f, size.height * 0.92f),
                                radius = maxOf(size.width * 0.56f, size.height * 1.1f)
                            ),
                            topLeft = Offset(glowInsetX, glowTop),
                            size = Size(size.width - glowInsetX * 2f, glowHeight),
                            cornerRadius = CornerRadius(glowHeight / 2f, glowHeight / 2f)
                        )
                    }
                    .onGloballyPositioned { coords ->
                        if (!docked) {
                            val b = coords.boundsInWindow()
                            state.floatingPillBounds.set(b.left, b.top, b.right, b.bottom)
                        }
                    }
                    .pointerInput(onRightEdge, maxTravelYPx, containerWidthPx) {
                        var axisLocked = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                        var totalDragX = 0f
                        detectDragGestures(
                            onDragStart = {
                                axisLocked = 0
                                totalDragX = 0f
                                dragYBasePx = offsetYFrac * maxTravelYPx
                            },
                            onDragCancel = {
                                axisLocked = 0
                                isDraggingY = false
                                scope.launch { dragXAnim.animateTo(0f, FluxGetMotion.tactileSpring()) }
                            },
                            onDragEnd = {
                                if (axisLocked == 2) {
                                    isDraggingY = false
                                    if (maxTravelYPx > 0f) saveVerticalFraction(dragYBasePx / maxTravelYPx)
                                } else if (axisLocked == 1) {
                                    val draggedToSameEdge = (onRightEdge && totalDragX > dockDragThresholdX) ||
                                        (!onRightEdge && totalDragX < -dockDragThresholdX)
                                    val draggedToOppositeEdge = (onRightEdge && totalDragX < -dragThresholdX) ||
                                        (!onRightEdge && totalDragX > dragThresholdX)
                                    when {
                                        draggedToOppositeEdge -> saveSide(!onRightEdge)
                                        draggedToSameEdge -> {
                                            userManuallyHidden = true
                                            userExpandedWhileScrolled = false
                                        }
                                    }
                                }
                                axisLocked = 0
                                totalDragX = 0f
                                scope.launch { dragXAnim.animateTo(0f, FluxGetMotion.tactileSpring()) }
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            if (axisLocked == 0) {
                                axisLocked = if (abs(dragAmount.x) >= abs(dragAmount.y)) 1 else 2
                                if (axisLocked == 2) isDraggingY = true
                            }
                            if (axisLocked == 2) {
                                dragYBasePx = (dragYBasePx - dragAmount.y).coerceIn(0f, maxTravelYPx)
                            } else {
                                totalDragX += dragAmount.x
                                scope.launch { dragXAnim.snapTo(totalDragX) }
                            }
                        }
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Brush.verticalGradient(listOf(highlightTop, Color.Transparent)))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    val hideChevron: @Composable () -> Unit = {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(
                                    onClickLabel = stringResource(R.string.browser_pill_hide),
                                    onClick = {
                                        userManuallyHidden = true
                                        userExpandedWhileScrolled = false
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = if (onRightEdge) {
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight
                                } else {
                                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft
                                },
                                contentDescription = stringResource(R.string.browser_pill_hide),
                                tint = colors.iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    val verticalDivider: @Composable () -> Unit = {
                        Box(
                            Modifier
                                .padding(horizontal = 4.dp)
                                .width(1.dp)
                                .height(22.dp)
                                .background(colors.divider)
                        )
                    }

                    if (!onRightEdge) {
                        hideChevron()
                        verticalDivider()
                    }

                    if (state.isMediaCaptureEnabled) {
                        // Outer Box stays unclipped so the badge count and YouTube dot never clip.
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onMediaCaptureClick)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoLibrary,
                                    contentDescription = stringResource(R.string.menu_media_capture),
                                    tint = if (hasMediaSignal) colors.accentStroke else colors.iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (mediaCaptureCount > 0) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 2.dp, y = (-1).dp)
                                        .defaultMinSize(minWidth = 17.dp)
                                        .height(17.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary)
                                        .border(1.5.dp, colors.capsuleBackground, CircleShape)
                                        .padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = formatCompactCount(mediaCaptureCount.toLong()),
                                        color = colors.onPrimaryFixed,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        fontSize = 10.sp,
                                        lineHeight = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else if (ytPrefetchLoading) {
                                CircularProgressIndicator(
                                    color = colors.accentStroke,
                                    strokeWidth = 1.75.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 0.dp, y = 1.dp)
                                        .size(11.dp)
                                )
                            } else if (ytPrefetchReady) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 0.dp, y = 1.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary)
                                        .border(1.5.dp, colors.capsuleBackground, CircleShape)
                                )
                            }
                        }
                        verticalDivider()
                    }

                    val downloadsInteraction = remember { MutableInteractionSource() }
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .fluxGetPressScale(downloadsInteraction)
                                .clip(CircleShape)
                                .background(colors.primary)
                                .clickable(
                                    interactionSource = downloadsInteraction,
                                    indication = null,
                                    onClick = onDownloadsClick
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.menu_downloads),
                                tint = colors.onPrimaryFixed,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        if (downloadsActiveCount > 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-2).dp)
                                    .defaultMinSize(minWidth = 17.dp)
                                    .height(17.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentStroke)
                                    .border(1.5.dp, colors.capsuleBackground, CircleShape)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = formatCompactCount(downloadsActiveCount.toLong()),
                                    color = colors.onPrimaryFixed,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontSize = 10.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (onRightEdge) {
                        verticalDivider()
                        hideChevron()
                    }
                }
            }
        }

        // Edge-flush docked peek handle (supports vertical drag + tap to restore)
        if (dockProgress > 0.005f) {
            val handleShape = if (onRightEdge) {
                RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
            } else {
                RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
            }
            val handleTuckDistance = (handleWidthPx + tuckPaddingPx) * (1f - dockProgress)
            val handleTranslationX = if (onRightEdge) handleTuckDistance else -handleTuckDistance
            val handleY = containerHeightPx - barBottomClearancePx - handleHeightPx - currentUpwardOffsetPx
            val handleX = if (onRightEdge) containerWidthPx - handleWidthPx else 0f

            val handleDraggable = rememberDraggableState { deltaY ->
                isDraggingY = true
                dragYBasePx = (dragYBasePx - deltaY).coerceIn(0f, maxTravelYPx)
            }

            Surface(
                shape = handleShape,
                color = glassFill,
                border = glassBorder,
                shadowElevation = 8.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .onSizeChanged {
                        handleWidthPx = it.width
                        handleHeightPx = it.height
                    }
                    .offset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
                    .graphicsLayer { translationX = handleTranslationX }
                    .drawBehind {
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(glowColor, Color.Transparent),
                                center = Offset(size.width / 2f, size.height * 0.88f),
                                radius = maxOf(size.width, size.height) * 0.9f
                            ),
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                        )
                    }
                    .onGloballyPositioned { coords ->
                        if (docked) {
                            val b = coords.boundsInWindow()
                            state.floatingPillBounds.set(b.left, b.top, b.right, b.bottom)
                        }
                    }
                    .draggable(
                        state = handleDraggable,
                        orientation = Orientation.Vertical,
                        onDragStarted = {
                            isDraggingY = true
                            dragYBasePx = effectiveOffsetYFrac * maxTravelYPx
                        },
                        onDragStopped = {
                            isDraggingY = false
                            if (maxTravelYPx > 0f) saveVerticalFraction(dragYBasePx / maxTravelYPx)
                        }
                    )
                    .clickable(
                        onClickLabel = stringResource(R.string.menu_media_capture),
                        onClick = {
                            userManuallyHidden = false
                            state.floatingPillScrollDocked = false
                            userExpandedWhileScrolled = true
                        }
                    )
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 34.dp, height = 52.dp)
                        .padding(
                            start = if (onRightEdge) 4.dp else 2.dp,
                            end = if (onRightEdge) 2.dp else 4.dp
                        )
                ) {
                    Icon(
                        imageVector = if (onRightEdge) {
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft
                        } else {
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight
                        },
                        contentDescription = stringResource(R.string.menu_media_capture),
                        tint = colors.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                    if (hasEdgeSignal) {
                        Box(
                            modifier = Modifier
                                .align(if (onRightEdge) Alignment.TopStart else Alignment.TopEnd)
                                .offset(x = if (onRightEdge) 4.dp else (-4).dp, y = 10.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (hasMediaSignal) colors.primary else colors.liveEmerald)
                                .border(1.5.dp, colors.capsuleBackground, CircleShape)
                        )
                    }
                }
            }
        }
    }
}
