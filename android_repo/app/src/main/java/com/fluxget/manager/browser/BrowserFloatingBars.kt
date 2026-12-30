package com.fluxget.manager.browser

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.fluxget.manager.R
import com.fluxget.manager.browser.delegates.clipboardHasText
import com.fluxget.manager.browser.delegates.copyCurrentPageLink
import com.fluxget.manager.browser.delegates.openTranslatePage
import com.fluxget.manager.browser.delegates.pasteAndGo
import com.fluxget.manager.browser.delegates.pasteIntoSearch
import com.fluxget.manager.browser.delegates.updateMainContentInsets
import com.fluxget.manager.browser.menu.MenuTriggerButton
import com.fluxget.manager.browser.toolbar.PROGRESS_SQUIGGLE
import com.fluxget.manager.browser.toolbar.SquigglyProgress
import com.fluxget.manager.downloads.DownloadStatus
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.downloads.ytdlp.YtDlpPrefetchManager
import com.fluxget.manager.downloads.ytdlp.YtDlpPrefetchState
import com.fluxget.manager.mediacapture.FacebookMediaFilter
import com.fluxget.manager.mediacapture.MediaCapturePostDedupe
import com.fluxget.manager.mediacapture.MediaCaptureStore
import com.fluxget.manager.mediacapture.PageMediaIdentity
import com.fluxget.manager.translation.EmptyPageTranslationState
import com.fluxget.manager.ui.status.formatCompactCount
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.ui.theme.tabular
import com.fluxget.manager.util.stripUrlForDisplay
import com.fluxget.manager.ui.theme.FluxGetRadius

private val FloatingBarCircleSize = 46.dp
private const val COLLAPSE_FRACTION_THRESHOLD = 0.35f

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FloatingBrowserTopBar(
    activity: MainActivity,
    state: MainUiState,
    statusBarPaddingPx: Int,
    onDownloadsClick: () -> Unit,
    onExpandRequest: () -> Unit,
    onAddressBarClick: () -> Unit,
    onSiteInfoClick: () -> Unit,
    onMediaCaptureClick: () -> Unit,
    onTabCountClick: () -> Unit,
    onSwipeTabChange: (Int) -> Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val collapsed = state.topBarFraction > COLLAPSE_FRACTION_THRESHOLD

    val allDownloads by FluxGetDownloadManager.downloadsFlow.collectAsState()
    val downloadsBadgeCount = remember(allDownloads) {
        allDownloads.count { it.status in DownloadStatus.RUNNING_OR_QUEUED }
    }

    val activeTabId = state.activeTabId
    val addressBarText = state.addressBarTextTop
    val mediaCaptureCount = if (state.isMediaCaptureEnabled && activeTabId != null) {
        val items by MediaCaptureStore.observe(activeTabId).collectAsState()
        val activeContext by MediaCaptureStore.observeActiveContext(activeTabId).collectAsState()
        val pageUrl = MediaCaptureStore.pageUrlFor(activeTabId)?.takeIf { it.isNotBlank() }
            ?: activeContext?.pageUrl?.takeIf { it.isNotBlank() }
            ?: addressBarText
        remember(items, pageUrl, activeContext) {
            MediaCapturePostDedupe.dedupe(FacebookMediaFilter.filter(items, pageUrl, activeContext)).size
        }
    } else 0
    val ytPrefetchState by if (state.isMediaCaptureEnabled && activeTabId != null) {
        YtDlpPrefetchManager.observe(activeTabId).collectAsState()
    } else {
        remember { mutableStateOf<YtDlpPrefetchState>(YtDlpPrefetchState.Idle) }
    }
    val currentYtVideoId = remember(addressBarText) { PageMediaIdentity.youtubeVideoId(addressBarText) }
    val ytPrefetchLoading = currentYtVideoId != null &&
        (ytPrefetchState as? YtDlpPrefetchState.Loading)?.videoId == currentYtVideoId
    val ytPrefetchReady = currentYtVideoId != null &&
        (ytPrefetchState as? YtDlpPrefetchState.Ready)?.videoId == currentYtVideoId
    val hasMediaSignal = mediaCaptureCount > 0 || ytPrefetchReady

    val activeWebView = remember(activeTabId, activity.uiState.tabsRevision) {
        activity.tabManager.find(activeTabId)?.webView
    }
    val translationState by (activeWebView?.translator?.state ?: EmptyPageTranslationState).collectAsState()
    val showTranslateButton = state.showTranslateButton && addressBarText.isNotEmpty() &&
        (translationState.canTranslate || translationState.isRequested)

    val addressBarHint = stringResource(
        R.string.search_bar_hint,
        engineDisplayName(
            searchEngineFor(activity.prefs, state.isIncognito),
            customSearchEngineName(activity.prefs, state.isIncognito)
        )
    )
    var showEditMenu by remember { mutableStateOf(false) }
    var canPaste by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var swipeDirection by remember { mutableIntStateOf(0) }
    val swipeThresholdPx = with(density) { 56.dp.toPx() }
    val maxDragPx = with(density) { 72.dp.toPx() }
    var verticalDrag by remember { mutableFloatStateOf(0f) }
    val openTabsThresholdPx = with(density) { 40.dp.toPx() }
    val openTabsFlingPx = with(density) { 600.dp.toPx() }
    val maxVerticalNudgePx = with(density) { 10.dp.toPx() }
    val verticalDragState = rememberDraggableState { delta -> verticalDrag += delta }

    LaunchedEffect(addressBarText) {
        if (swipeDirection != 0) {
            kotlinx.coroutines.delay(240)
            swipeDirection = 0
        }
    }

    val glassBorder = BorderStroke(1.dp, colors.capsuleBorder)
    val shadowElev = 0.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                val h = coordinates.size.height
                if (h > 0 && state.topBarFullHeightPx != h) {
                    state.topBarFullHeightPx = h
                    activity.swipeRefreshView.setProgressViewOffset(false, h + 4, h + 72)
                    activity.updateMainContentInsets()
                }
            }
            .padding(
                top = with(density) { statusBarPaddingPx.toDp() } + 8.dp,
                start = 12.dp,
                end = 12.dp,
                bottom = 4.dp
            )
    ) {
        // Downloads circle (always visible; 1st tap expands bar if collapsed, 2nd tap opens Downloads)
        val downloadsInteraction = remember { MutableInteractionSource() }
        Box(contentAlignment = Alignment.Center) {
            Surface(
                shape = CircleShape,
                color = colors.capsuleBackground,
                border = if (collapsed && hasMediaSignal) BorderStroke(1.2.dp, colors.accentStroke) else glassBorder,
                shadowElevation = shadowElev,
                modifier = Modifier
                    .size(FloatingBarCircleSize)
                    .fluxGetPressScale(downloadsInteraction)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = downloadsInteraction,
                        indication = null,
                        onClickLabel = stringResource(
                            if (collapsed) R.string.floating_bar_expand else R.string.menu_downloads
                        ),
                        onClick = {
                            if (collapsed) onExpandRequest() else onDownloadsClick()
                        }
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(
                            if (collapsed) R.string.floating_bar_expand else R.string.menu_downloads
                        ),
                        tint = if (downloadsBadgeCount > 0 || (collapsed && hasMediaSignal)) {
                            colors.accentStroke
                        } else {
                            colors.iconTint
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            if (downloadsBadgeCount > 0) {
                FloatingBadgeCount(
                    count = downloadsBadgeCount,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp)
                )
            } else if (collapsed && hasMediaSignal) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 1.dp, y = 1.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .border(1.5.dp, colors.surface, CircleShape)
                )
            }
        }

        // Collapsible address bar + Media Capture
        AnimatedVisibility(
            visible = !collapsed,
            enter = fadeIn(FluxGetMotion.fastEaseOut(170)) +
                expandHorizontally(animationSpec = FluxGetMotion.liquidSpring(), expandFrom = Alignment.Start),
            exit = fadeOut(FluxGetMotion.fastEaseOut(110)) +
                shrinkHorizontally(animationSpec = FluxGetMotion.fastEaseOut(170), shrinkTowards = Alignment.Start),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.capsuleBackground,
                    border = glassBorder,
                    shadowElevation = shadowElev,
                    modifier = Modifier
                        .weight(1f)
                        .height(FloatingBarCircleSize)
                        .combinedClickable(
                            onClick = onAddressBarClick,
                            onLongClick = {
                                canPaste = activity.clipboardHasText()
                                if (addressBarText.isNotEmpty() || canPaste) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showEditMenu = true
                                }
                            }
                        )
                        .draggable(
                            orientation = Orientation.Horizontal,
                            state = rememberDraggableState { delta ->
                                dragOffset = (dragOffset + delta).coerceIn(-maxDragPx, maxDragPx)
                            },
                            onDragStopped = {
                                val value = dragOffset
                                val settle: suspend (Float) -> Unit = { start ->
                                    androidx.compose.animation.core.animate(start, 0f, animationSpec = tween(220)) { v, _ -> dragOffset = v }
                                }
                                when {
                                    value <= -swipeThresholdPx -> {
                                        swipeDirection = -1
                                        if (onSwipeTabChange(-1)) dragOffset = 0f else settle(value)
                                    }
                                    value >= swipeThresholdPx -> {
                                        swipeDirection = 1
                                        if (onSwipeTabChange(1)) dragOffset = 0f else settle(value)
                                    }
                                    else -> settle(value)
                                }
                            }
                        )
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = verticalDragState,
                            onDragStopped = { velocity ->
                                val distance = verticalDrag
                                verticalDrag = 0f
                                if (distance >= openTabsThresholdPx || (distance > 0f && velocity >= openTabsFlingPx)) {
                                    onTabCountClick()
                                }
                            }
                        )
                ) {
                    if (showEditMenu) {
                        FloatingAddressBarEditMenu(
                            showCopy = addressBarText.isNotEmpty(),
                            showPaste = canPaste,
                            onCopy = {
                                showEditMenu = false
                                activity.copyCurrentPageLink(addressBarText)
                            },
                            onPaste = {
                                showEditMenu = false
                                activity.pasteIntoSearch(false)
                            },
                            onPasteAndGo = {
                                showEditMenu = false
                                activity.pasteAndGo(false)
                            },
                            onDismiss = { showEditMenu = false }
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(FloatingBarCircleSize)
                                .padding(start = 6.dp, end = 12.dp)
                                .graphicsLayer {
                                    translationX = dragOffset
                                    translationY = verticalDrag.coerceIn(0f, maxVerticalNudgePx)
                                }
                        ) {
                            val hasSiteInfo = addressBarText.isNotEmpty()
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (hasSiteInfo) {
                                            Modifier.clickable(
                                                onClickLabel = stringResource(R.string.site_info_title),
                                                onClick = onSiteInfoClick
                                            )
                                        } else Modifier
                                    )
                            ) {
                                Icon(
                                    imageVector = when {
                                        state.isIncognito && !hasSiteInfo -> Icons.Rounded.VisibilityOff
                                        !hasSiteInfo -> Icons.Rounded.Search
                                        state.addressBarSecureTop -> Icons.Rounded.Lock
                                        else -> Icons.Rounded.LockOpen
                                    },
                                    contentDescription = if (hasSiteInfo) stringResource(R.string.site_info_title) else null,
                                    tint = if (hasSiteInfo && state.addressBarSecureTop) colors.accentStroke else colors.iconTint,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            AnimatedContent(
                                targetState = addressBarText,
                                transitionSpec = {
                                    if (swipeDirection < 0) {
                                        (slideInHorizontally(tween(220)) { it } + fadeIn(tween(220))) togetherWith
                                            (slideOutHorizontally(tween(220)) { -it } + fadeOut(tween(220)))
                                    } else if (swipeDirection > 0) {
                                        (slideInHorizontally(tween(220)) { -it } + fadeIn(tween(220))) togetherWith
                                            (slideOutHorizontally(tween(220)) { it } + fadeOut(tween(220)))
                                    } else {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(180))
                                    }
                                },
                                modifier = Modifier.padding(start = 4.dp).weight(1f),
                                label = "floatingAddressText"
                            ) { text ->
                                Text(
                                    text = if (text.isEmpty()) addressBarHint else if (state.stripUrlScheme) stripUrlForDisplay(text) else text,
                                    color = if (text.isEmpty()) colors.secondaryText else colors.onSurface,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (showTranslateButton) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            onClickLabel = stringResource(R.string.translation_menu_translate),
                                            onClick = { activity.openTranslatePage() }
                                        )
                                ) {
                                    if (translationState.isTranslating) {
                                        CircularProgressIndicator(
                                            color = colors.primary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Translate,
                                            contentDescription = stringResource(R.string.translation_menu_translate),
                                            tint = if (translationState.isTranslated) colors.primary else colors.iconTint,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (state.isPageLoading) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp)
                                    .height(2.dp)
                            ) {
                                if (state.toolbarLayout.progressStyle == PROGRESS_SQUIGGLE) {
                                    SquigglyProgress(
                                        progress = state.pageLoadProgress / 100f,
                                        color = colors.accentStroke,
                                        trackColor = Color.Transparent,
                                        modifier = Modifier.fillMaxWidth().height(2.dp)
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        progress = { state.pageLoadProgress / 100f },
                                        color = colors.accentStroke,
                                        trackColor = Color.Transparent,
                                        modifier = Modifier.fillMaxWidth().height(2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.isMediaCaptureEnabled) {
                    val mediaInteraction = remember { MutableInteractionSource() }
                    Box(contentAlignment = Alignment.Center) {
                        Surface(
                            shape = CircleShape,
                            color = colors.capsuleBackground,
                            border = if (hasMediaSignal) BorderStroke(1.2.dp, colors.accentStroke) else glassBorder,
                            shadowElevation = shadowElev,
                            modifier = Modifier
                                .size(FloatingBarCircleSize)
                                .fluxGetPressScale(mediaInteraction)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = mediaInteraction,
                                    indication = null,
                                    onClick = onMediaCaptureClick
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoLibrary,
                                    contentDescription = stringResource(R.string.menu_media_capture),
                                    tint = if (hasMediaSignal) colors.accentStroke else colors.iconTint,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        if (mediaCaptureCount > 0) {
                            FloatingBadgeCount(
                                count = mediaCaptureCount,
                                modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp)
                            )
                        } else if (ytPrefetchLoading) {
                            CircularProgressIndicator(
                                color = colors.primary,
                                strokeWidth = 1.75.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 1.dp, y = 1.dp)
                                    .size(11.dp)
                            )
                        } else if (ytPrefetchReady) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 1.dp, y = 1.dp)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary)
                                    .border(1.5.dp, colors.surface, CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FloatingBrowserBottomBar(
    activity: MainActivity,
    state: MainUiState,
    navBarPaddingPx: Int,
    onHomeClick: () -> Unit,
    onExpandRequest: () -> Unit,
    onNewTabClick: () -> Unit,
    onTabCountClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val collapsed = state.bottomBarFraction > COLLAPSE_FRACTION_THRESHOLD
    val glassBorder = BorderStroke(1.dp, colors.capsuleBorder)
    val shadowElev = 0.dp
    val bottomPadding = with(density) { navBarPaddingPx.toDp() } + 10.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                val h = coordinates.size.height
                if (h > 0 && state.bottomBarFullHeightPx != h) {
                    state.bottomBarFullHeightPx = h
                    activity.updateMainContentInsets()
                }
            }
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottomPadding)
    ) {
        // Home circle (always visible; 1st tap expands bar if collapsed, 2nd tap goes Home)
        val homeInteraction = remember { MutableInteractionSource() }
        Surface(
            shape = CircleShape,
            color = colors.capsuleBackground,
            border = glassBorder,
            shadowElevation = shadowElev,
            modifier = Modifier
                .size(FloatingBarCircleSize)
                .fluxGetPressScale(homeInteraction)
                .clip(CircleShape)
                .clickable(
                    interactionSource = homeInteraction,
                    indication = null,
                    onClickLabel = stringResource(
                        if (collapsed) R.string.floating_bar_expand else R.string.home
                    ),
                    onClick = {
                        if (collapsed) onExpandRequest() else onHomeClick()
                    }
                )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = stringResource(
                        if (collapsed) R.string.floating_bar_expand else R.string.home
                    ),
                    tint = if (state.isHomePage && !collapsed) colors.accentStroke else colors.iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Collapsible capsule containing +, tab counter, and ...
        AnimatedVisibility(
            visible = !collapsed,
            enter = fadeIn(FluxGetMotion.fastEaseOut(170)) +
                expandHorizontally(animationSpec = FluxGetMotion.liquidSpring(), expandFrom = Alignment.Start),
            exit = fadeOut(FluxGetMotion.fastEaseOut(110)) +
                shrinkHorizontally(animationSpec = FluxGetMotion.fastEaseOut(170), shrinkTowards = Alignment.Start),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.capsuleBackground,
                border = glassBorder,
                shadowElevation = shadowElev,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp)
                    .height(FloatingBarCircleSize)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                ) {
                    val addInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(FloatingBarCircleSize)
                            .fluxGetPressScale(addInteraction)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = addInteraction,
                                indication = null,
                                onClickLabel = stringResource(
                                    if (state.isIncognito) R.string.new_incognito_tab else R.string.new_tab
                                ),
                                onClick = onNewTabClick
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(
                                if (state.isIncognito) R.string.new_incognito_tab else R.string.new_tab
                            ),
                            tint = colors.iconTint,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(FloatingBarCircleSize)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = onTabCountClick,
                                onLongClickLabel = stringResource(
                                    if (state.isIncognito) R.string.new_incognito_tab else R.string.new_tab
                                ),
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onNewTabClick()
                                }
                            )
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 26.dp, minHeight = 23.dp)
                                .border(1.8.dp, colors.accentStroke, RoundedCornerShape(FluxGetRadius.XSmall))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = state.tabCountText,
                                color = colors.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                style = LocalTextStyle.current.tabular()
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f).height(FloatingBarCircleSize)
                    ) {
                        MenuTriggerButton(activity = activity, icon = Icons.Rounded.MoreHoriz)
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBadgeCount(count: Int, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 17.dp)
            .height(17.dp)
            .clip(CircleShape)
            .background(colors.primary)
            .border(1.5.dp, colors.surface, CircleShape)
            .padding(horizontal = 4.dp)
    ) {
        Text(
            text = formatCompactCount(count.toLong()),
            color = colors.onPrimaryFixed,
            fontSize = 10.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = LocalTextStyle.current.tabular()
        )
    }
}

private class FloatingEditMenuPositionProvider(
    private val gapPx: Int,
    private val insetPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val x = if (layoutDirection == LayoutDirection.Ltr) {
            anchorBounds.left + insetPx
        } else {
            anchorBounds.right - insetPx - popupContentSize.width
        }
        val y = anchorBounds.bottom + gapPx
        return IntOffset(
            x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
        )
    }
}

@Composable
private fun FloatingAddressBarEditMenu(
    showCopy: Boolean,
    showPaste: Boolean,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onPasteAndGo: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val density = LocalDensity.current
    val positionProvider = remember(density) {
        with(density) {
            FloatingEditMenuPositionProvider(6.dp.roundToPx(), 16.dp.roundToPx())
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            color = colors.popupBackground,
            contentColor = colors.popupText,
            shape = RoundedCornerShape(FluxGetRadius.Tile),
            border = BorderStroke(1.dp, colors.popupStroke),
            shadowElevation = 0.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                if (showCopy) FloatingEditMenuAction(stringResource(R.string.action_copy), onCopy)
                if (showPaste) {
                    FloatingEditMenuAction(stringResource(R.string.address_bar_paste), onPaste)
                    FloatingEditMenuAction(stringResource(R.string.address_bar_paste_and_go), onPasteAndGo)
                }
            }
        }
    }
}

@Composable
private fun FloatingEditMenuAction(text: String, onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = text,
            color = colors.popupText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
