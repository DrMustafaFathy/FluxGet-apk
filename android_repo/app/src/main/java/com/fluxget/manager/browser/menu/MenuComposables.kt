package com.fluxget.manager.browser.menu

import com.fluxget.manager.ui.status.formatCompactCount
import com.fluxget.manager.util.get
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.fluxget.manager.R
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.ui.FluxGetSwitch
import com.fluxget.manager.ui.listscreen.PopupShape
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.TABULAR_NUMS_FEATURE
import com.fluxget.manager.ui.theme.fluxGetPressScale

private class BrowserMenuPositionProvider(
    private val gapPx: Int,
    private val edgeMarginPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val spaceBelow = windowSize.height - edgeMarginPx - anchorBounds.bottom - gapPx
        val spaceAbove = anchorBounds.top - edgeMarginPx - gapPx
        val openBelow = spaceBelow >= spaceAbove

        val anchorCenterX = anchorBounds.left + anchorBounds.width / 2
        val rawX = if (anchorCenterX >= windowSize.width / 2) {
            anchorBounds.right - popupContentSize.width
        } else {
            anchorBounds.left
        }
        val rawY = if (openBelow) {
            anchorBounds.bottom + gapPx
        } else {
            anchorBounds.top - gapPx - popupContentSize.height
        }
        val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val maxY = (windowSize.height - popupContentSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        return IntOffset(
            x = rawX.coerceIn(edgeMarginPx, maxX),
            y = rawY.coerceIn(edgeMarginPx, maxY)
        )
    }
}

@Composable
internal fun MenuTriggerButton(
    activity: MainActivity,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.MoreVert,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    var openCount by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf<BrowserMenuSnapshot?>(null) }
    var anchorTopPx by remember { mutableIntStateOf(0) }
    var anchorBottomPx by remember { mutableIntStateOf(0) }
    val colors = LocalFluxGetColors.current
    val density = LocalDensity.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val gapPx = with(density) { 8.dp.roundToPx() }
    val edgeMarginPx = with(density) { 10.dp.roundToPx() }
    val positionProvider = remember(gapPx, edgeMarginPx) {
        BrowserMenuPositionProvider(gapPx = gapPx, edgeMarginPx = edgeMarginPx)
    }
    val screenHeightPx = view.height.takeIf { it > 0 } ?: with(density) { configuration.screenHeightDp.dp.roundToPx() }
    val availableSpacePx = maxOf(
        anchorTopPx - edgeMarginPx - gapPx,
        screenHeightPx - edgeMarginPx - anchorBottomPx - gapPx
    ).coerceAtLeast(with(density) { 220.dp.roundToPx() })
    val maxMenuHeight = with(density) { availableSpacePx.toDp() }.coerceAtMost(configuration.screenHeightDp.dp * 0.85f)
    val actions = remember(activity) { activity.buildMenuActions(dismiss = { expanded = false }) }
    val rememberScroll = activity.prefs[MenuPrefs.REMEMBER_SCROLL]
    val scrollResetKey = if (rememberScroll) null else openCount
    val popupScrollState = remember(scrollResetKey) { ScrollState(0) }

    LaunchedEffect(expanded) {
        if (!expanded) return@LaunchedEffect
        val url = snapshot?.url ?: return@LaunchedEffect
        val page = activity.loadMenuPageState(url)
        snapshot = snapshot?.let { current -> if (current.url == url) current.copy(page = page) else current }
    }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            val top = coords.positionInWindow().y.toInt()
            anchorTopPx = top
            anchorBottomPx = top + coords.size.height
        }
    ) {
        IconButton(
            enabled = enabled,
            onClick = {
                snapshot = activity.buildMenuSnapshot()
                openCount++
                expanded = true
            }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(R.string.menu),
                tint = colors.iconTint
            )
        }

        val currentSnapshot = snapshot
        if (expanded && currentSnapshot != null) {
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true, clippingEnabled = false)
            ) {
                Surface(
                    shape = PopupShape,
                    color = colors.popupBackground,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, colors.popupStroke),
                    modifier = Modifier
                        .width(PopupMenuWidth)
                        .heightIn(max = maxMenuHeight)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(popupScrollState)
                            .padding(vertical = 8.dp)
                    ) {
                        BrowserMenuContent(currentSnapshot, actions)
                    }
                }
            }
        }
    }
}

internal val PopupMenuWidth = 308.dp

internal class MenuEntryUi(
    val item: CustomizableMenuItem?,
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val checked: Boolean? = null,
    val badge: String? = null,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null
) {
    val active: Boolean get() = checked == true
}

@Composable
private fun menuEntryFor(
    item: CustomizableMenuItem,
    snapshot: BrowserMenuSnapshot,
    actions: BrowserMenuActions
): MenuEntryUi? {
    val label = stringResource(item.titleRes())
    return when (item) {
        CustomizableMenuItem.NEW_TAB -> MenuEntryUi(item, item.icon(), label, onClick = actions.onNewTab)
        CustomizableMenuItem.NEW_INCOGNITO_TAB -> MenuEntryUi(item, item.icon(), label, onClick = actions.onIncognito)
        CustomizableMenuItem.DOWNLOADS -> MenuEntryUi(
            item, item.icon(), label,
            badge = if (snapshot.pendingDownloadCount > 0L) formatCompactCount(snapshot.pendingDownloadCount) else null,
            onClick = actions.onDownloads,
            onLongClick = actions.onOpenDownloadSettings
        )
        CustomizableMenuItem.GRABBER -> MenuEntryUi(
            item, item.icon(), label,
            enabled = snapshot.isWebPage,
            onClick = actions.onGrabber
        )
        CustomizableMenuItem.BOOKMARKS -> MenuEntryUi(item, item.icon(), label, onClick = actions.onBookmarks)
        CustomizableMenuItem.HISTORY -> MenuEntryUi(item, item.icon(), label, onClick = actions.onHistory)
        CustomizableMenuItem.FIND_IN_PAGE -> MenuEntryUi(item, item.icon(), label, enabled = snapshot.isWebPage, onClick = actions.onFindInPage)
        CustomizableMenuItem.TRANSLATE -> MenuEntryUi(
            item, item.icon(), label,
            enabled = snapshot.canTranslatePage,
            checked = null,
            onClick = actions.onTranslate,
            onLongClick = actions.onOpenTranslationSettings
        )
        CustomizableMenuItem.DESKTOP_MODE -> MenuEntryUi(
            item, item.icon(), label,
            checked = snapshot.isDesktopMode,
            onClick = actions.onDesktopMode,
            onLongClick = actions.onOpenDesktopModeSettings
        )
        CustomizableMenuItem.AD_BLOCKER -> MenuEntryUi(
            item, item.icon(), label,
            checked = snapshot.isAdBlockerEnabled,
            onClick = actions.onAdBlocker
        )
        CustomizableMenuItem.MUTE_TAB -> if (snapshot.canToggleTabMute) {
            MenuEntryUi(
                item,
                if (snapshot.isTabMuted) Icons.AutoMirrored.Rounded.VolumeUp else item.icon(),
                stringResource(if (snapshot.isTabMuted) R.string.menu_unmute_tab else item.titleRes()),
                onClick = actions.onToggleTabMute
            )
        } else null
        CustomizableMenuItem.CREATE_FAVORITE -> MenuEntryUi(
            item, item.icon(), label,
            enabled = snapshot.isWebPage,
            onClick = actions.onCreateFavorite
        )
        CustomizableMenuItem.APP_THEME -> MenuEntryUi(item, item.icon(), label, onClick = actions.onAppTheme)
        CustomizableMenuItem.EXIT -> MenuEntryUi(item, item.icon(), label, onClick = actions.onExit)
        CustomizableMenuItem.NEW_PROFILE_TAB,
        CustomizableMenuItem.SHARE,
        CustomizableMenuItem.OPEN_IN_APP,
        CustomizableMenuItem.CREATE_SHORTCUT,
        CustomizableMenuItem.MEDIA_CAPTURE,
        CustomizableMenuItem.USER_SCRIPTS,
        CustomizableMenuItem.WEBSITE_BLOCKER,
        CustomizableMenuItem.READER_MODE,
        CustomizableMenuItem.WEB_THEME,
        CustomizableMenuItem.DATA_SAVER,
        CustomizableMenuItem.DISABLE_DATA_SAVER_FOR_SITE,
        CustomizableMenuItem.COOKIES_CONTROL -> null
    }
}

@Composable
private fun BrowserMenuContent(
    snapshot: BrowserMenuSnapshot,
    actions: BrowserMenuActions,
    modifier: Modifier = Modifier
) {
    val layout = snapshot.layout
    val grid = layout.itemsIn(MenuSection.GRID).mapNotNull { menuEntryFor(it, snapshot, actions) }
    val toggles = layout.itemsIn(MenuSection.TOGGLES).mapNotNull { menuEntryFor(it, snapshot, actions) }
    val list = layout.itemsIn(MenuSection.LIST).mapNotNull { menuEntryFor(it, snapshot, actions) }
    PopupMenuLayout(snapshot, actions, grid, toggles, list, modifier)
}

@Composable
fun BrowserMenuPreview(
    layout: BrowserMenuLayout,
    popup: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val snapshot = remember(layout) {
        BrowserMenuSnapshot(
            url = "https://example.com",
            isWebPage = true,
            showNavRow = true,
            canGoBack = true,
            canGoForward = false,
            page = BrowserMenuPageState(isBookmarked = false),
            isLoading = false,
            isDesktopMode = false,
            pendingDownloadCount = 2L,
            isAdBlockerEnabled = true,
            canToggleTabMute = true,
            isTabMuted = false,
            canTranslatePage = true,
            isPageTranslated = false,
            layout = layout
        )
    }
    val actions = remember { BrowserMenuActions() }
    if (popup) {
        Surface(
            color = colors.cardBackground,
            shape = RoundedCornerShape(FluxGetRadius.Sheet),
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, colors.divider),
            modifier = modifier.width(PopupMenuWidth)
        ) {
            BrowserMenuContent(snapshot, actions, modifier = Modifier.padding(vertical = 8.dp))
        }
    } else {
        BrowserMenuContent(snapshot, actions, modifier = modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun PopupMenuLayout(
    snapshot: BrowserMenuSnapshot,
    actions: BrowserMenuActions,
    grid: List<MenuEntryUi>,
    toggles: List<MenuEntryUi>,
    list: List<MenuEntryUi>,
    modifier: Modifier
) {
    val colors = LocalFluxGetColors.current
    val layout = snapshot.layout
    val rowHeight = if (layout.compact) 40.dp else 42.dp
    Column(modifier.padding(horizontal = 8.dp)) {
        if (snapshot.showNavRow && snapshot.layout.showNavBar) {
            MenuNavRow(snapshot, actions, height = 48.dp, corner = 16.dp)
        }
        if (grid.isNotEmpty()) {
            Box(Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                MenuGrid(
                    grid,
                    columns = layout.gridColumns.coerceAtMost(4),
                    iconBox = if (layout.compact) 38.dp else 44.dp,
                    labels = layout.gridLabels,
                    rowGap = 2.dp
                )
            }
        }
        if (toggles.isNotEmpty()) {
            MenuDivider()
            toggles.forEach { entry -> MenuItemRow(entry, height = rowHeight, switchStyle = true) }
        }
        val exitEntry = list.firstOrNull { it.item == CustomizableMenuItem.EXIT }
        val nonExitList = list.filterNot { it.item == CustomizableMenuItem.EXIT }
        MenuDivider()
        nonExitList.forEach { entry -> MenuItemRow(entry, height = rowHeight) }
        MenuItemRow(
            MenuEntryUi(null, Icons.Rounded.Settings, stringResource(R.string.settings), onClick = actions.onSettings),
            height = rowHeight
        )
        if (exitEntry != null) {
            MenuDivider()
            MenuItemRow(exitEntry, height = rowHeight)
        }
    }
}

@Composable
private fun MenuNavRow(snapshot: BrowserMenuSnapshot, actions: BrowserMenuActions, height: Dp, corner: Dp) {
    val colors = LocalFluxGetColors.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(corner))
            .background(colors.surfaceVariant)
            .border(1.dp, colors.divider, RoundedCornerShape(corner))
            .height(height),
        verticalAlignment = Alignment.CenterVertically
    ) {
        snapshot.layout.navSlots.forEach { slot ->
            val label = stringResource(slot.titleRes())
            when (slot) {
                MenuNavSlot.BACK -> MenuNavIcon(slot.icon(), label, snapshot.canGoBack, actions.onGoBack)
                MenuNavSlot.FORWARD -> MenuNavIcon(slot.icon(), label, snapshot.canGoForward, actions.onGoForward)
                MenuNavSlot.HOME -> MenuNavIcon(slot.icon(), label, true, actions.onHome)
                MenuNavSlot.RELOAD -> MenuNavIcon(if (snapshot.isLoading) Icons.Rounded.Close else slot.icon(), label, true, actions.onRefreshOrStop)
                MenuNavSlot.BOOKMARK -> MenuNavIcon(if (snapshot.page.isBookmarked) Icons.Rounded.Bookmark else slot.icon(), label, true, actions.onToggleBookmark)
                MenuNavSlot.SHARE -> MenuNavIcon(slot.icon(), label, snapshot.isWebPage, actions.onShare)
                MenuNavSlot.NEW_TAB -> MenuNavIcon(slot.icon(), label, true, actions.onNewTab)
            }
        }
    }
}

@Composable
private fun RowScope.MenuNavIcon(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    IconButton(onClick = onClick, modifier = Modifier.weight(1f).fillMaxHeight()) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = colors.iconTint,
            modifier = Modifier.alpha(if (enabled) 1.0f else 0.38f)
        )
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.menuClickable(
    entry: MenuEntryUi,
    interactionSource: MutableInteractionSource? = null
): Modifier {
    val toggle = entry.checked
    val base = if (toggle != null) semantics { toggleableState = ToggleableState(toggle) } else this
    return if (entry.enabled) {
        if (interactionSource != null) {
            base.combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = if (toggle != null) Role.Switch else Role.Button,
                onClick = entry.onClick,
                onLongClick = entry.onLongClick
            )
        } else {
            base.combinedClickable(
                role = if (toggle != null) Role.Switch else Role.Button,
                onClick = entry.onClick,
                onLongClick = entry.onLongClick
            )
        }
    } else base
}

@Composable
private fun MenuGrid(entries: List<MenuEntryUi>, columns: Int, iconBox: Dp, labels: Boolean, rowGap: Dp) {
    Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
        entries.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { entry -> MenuGridTile(entry, iconBox, labels, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MenuGridTile(entry: MenuEntryUi, iconBox: Dp, labels: Boolean, modifier: Modifier) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier
            .fluxGetPressScale(interactionSource)
            .clip(RoundedCornerShape(FluxGetRadius.Medium))
            .menuClickable(entry, interactionSource)
            .alpha(if (entry.enabled) 1f else 0.38f)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(iconBox)) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(iconBox * 0.34f))
                    .background(if (entry.active) colors.primary else colors.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (entry.item == CustomizableMenuItem.DOWNLOADS) {
                    Icon(
                        painter = painterResource(R.drawable.ic_island_logo_black),
                        contentDescription = if (labels) null else entry.label,
                        tint = if (entry.active) colors.onPrimaryFixed else colors.accentStroke,
                        modifier = Modifier.size(iconBox * 0.44f)
                    )
                } else {
                    Icon(
                        entry.icon,
                        contentDescription = if (labels) null else entry.label,
                        tint = if (entry.active) colors.onPrimaryFixed else colors.accentStroke,
                        modifier = Modifier.size(iconBox * 0.42f)
                    )
                }
            }
            entry.badge?.let { MenuBadge(it, Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp)) }
        }
        if (labels) {
            val tileLabel = if (entry.item == CustomizableMenuItem.NEW_INCOGNITO_TAB) {
                stringResource(R.string.incognito)
            } else {
                entry.label
            }
            Text(
                tileLabel,
                color = colors.popupText,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        color = LocalFluxGetColors.current.divider,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun MenuBadge(text: String, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 18.dp)
            .height(18.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(colors.primary)
            .border(2.dp, colors.cardBackground, RoundedCornerShape(9.dp))
            .padding(horizontal = 4.dp)
    ) {
        Text(
            text = text,
            color = colors.onPrimaryFixed,
            fontSize = 10.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = LocalTextStyle.current.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                fontFeatureSettings = TABULAR_NUMS_FEATURE
            )
        )
    }
}

@Composable
private fun MenuItemRow(entry: MenuEntryUi, height: Dp, switchStyle: Boolean = false) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .fluxGetPressScale(interactionSource)
            .clip(RoundedCornerShape(FluxGetRadius.Medium))
            .menuClickable(entry, interactionSource)
            .alpha(if (entry.enabled) 1f else 0.38f)
            .padding(horizontal = 10.dp)
    ) {
        Box(modifier = Modifier.size(34.dp)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(FluxGetRadius.Small))
                    .background(colors.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                if (entry.item == CustomizableMenuItem.DOWNLOADS) {
                    Icon(
                        painter = painterResource(R.drawable.ic_island_logo_black),
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(19.dp)
                    )
                } else {
                    Icon(entry.icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                }
            }
            entry.badge?.let { MenuBadge(it, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp)) }
        }
        Text(
            text = entry.label,
            color = colors.popupText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 14.dp)
        )
        when {
            switchStyle && entry.checked != null -> FluxGetSwitch(
                checked = entry.checked,
                modifier = Modifier.graphicsLayer { scaleX = 0.8f; scaleY = 0.8f }
            )
            entry.checked == true -> Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.accentStroke,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
