package com.fluxget.manager.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.profiles.WebProfiles
import com.fluxget.manager.ui.FluxGetFloatingCapsule
import com.fluxget.manager.ui.TabMenuOverflowMenu
import com.fluxget.manager.ui.TabSelectionOverflowMenu
import com.fluxget.manager.ui.listscreen.FluxGetSearchField
import com.fluxget.manager.ui.status.formatCompactCount
import com.fluxget.manager.ui.theme.FluxGetMonoStyle
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.tabular

internal enum class TabMenuSection {
    NORMAL,
    INCOGNITO,
    GROUPS
}

@Composable
internal fun TabMenuTopBar(
    activeSection: TabMenuSection,
    normalCount: Int,
    incognitoCount: Int,
    onSelectSection: (TabMenuSection) -> Unit,
    selectionMode: Boolean,
    selectedCount: Int,
    groupsEnabled: Boolean,
    hasGroups: Boolean,
    allGroupsCollapsed: Boolean,
    showGroupBar: Boolean,
    searchActive: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    listView: Boolean,
    onToggleListView: () -> Unit,
    onCloseDuplicates: (() -> Unit)?,
    onSortTabs: (() -> Unit)?,
    onGroupBySite: (() -> Unit)?,
    onRecentlyClosed: () -> Unit,
    onToggleSelectionMode: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    selectedAllPinned: Boolean = false,
    onTogglePinSelected: (() -> Unit)? = null,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onNewTabGroup: () -> Unit,
    onToggleGroupBar: () -> Unit,
    onCollapseAllGroups: () -> Unit,
    onExpandAllGroups: () -> Unit,
    onNewProfileTab: () -> Unit,
    onCloseAllTabs: () -> Unit,
    buttonsAtBottom: Boolean,
    onToggleButtonsAtBottom: () -> Unit,
    tabsAtBottom: Boolean,
    onToggleTabsAtBottom: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var overflowMenuExpanded by remember { mutableStateOf(false) }

    val onPrimaryAdd: () -> Unit = when (activeSection) {
        TabMenuSection.NORMAL -> onNewTab
        TabMenuSection.INCOGNITO -> onNewIncognitoTab
        TabMenuSection.GROUPS -> if (groupsEnabled) onNewTabGroup else onNewTab
    }
    val addContentDesc = stringResource(
        when (activeSection) {
            TabMenuSection.NORMAL -> R.string.new_tab
            TabMenuSection.INCOGNITO -> R.string.new_incognito_tab
            TabMenuSection.GROUPS -> if (groupsEnabled) R.string.tab_group_new else R.string.new_tab
        }
    )

    val controlsRow: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = if (buttonsAtBottom) 4.dp else 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                AnimatedContent(
                    targetState = selectedCount,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 }) togetherWith
                            (fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 3 })
                    },
                    label = "tabMenuSelectedCount"
                ) { count ->
                    Text(
                        pluralStringResource(R.plurals.tab_menu_selected_count, count, count),
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = colors.buttonBackground,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClickLabel = addContentDesc, onClick = onPrimaryAdd)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = addContentDesc,
                            tint = colors.buttonTextColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                val showIncognitoSegment = incognitoCount > 0
                val showGroupsSegment = groupsEnabled && hasGroups
                if (showIncognitoSegment || showGroupsSegment) {
                    Spacer(Modifier.weight(1f))
                    TabSectionSegmentedToggle(
                        activeSection = activeSection,
                        normalCount = normalCount,
                        incognitoCount = incognitoCount,
                        showIncognito = showIncognitoSegment,
                        showGroups = showGroupsSegment,
                        onSelect = onSelectSection
                    )
                    Spacer(Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }

            if (selectionMode && selectedCount > 0 && onTogglePinSelected != null) {
                IconButton(onClick = onTogglePinSelected) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = stringResource(if (selectedAllPinned) R.string.tab_menu_unpin_tab else R.string.tab_menu_pin_tab),
                        tint = if (selectedAllPinned) colors.primary else colors.onSurface
                    )
                }
            }
            Box {
                IconButton(onClick = { overflowMenuExpanded = true }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.tab_menu_overflow_desc),
                        tint = colors.onSurface
                    )
                }
                if (selectionMode) {
                    TabSelectionOverflowMenu(
                        expanded = overflowMenuExpanded,
                        onDismiss = { overflowMenuExpanded = false },
                        onSelectAll = onSelectAll,
                        onInvertSelection = onInvertSelection,
                        onDeleteSelected = onDeleteSelected
                    )
                } else {
                    TabMenuOverflowMenu(
                        expanded = overflowMenuExpanded,
                        onDismiss = { overflowMenuExpanded = false },
                        onNewTab = onNewTab,
                        onNewIncognitoTab = onNewIncognitoTab,
                        onCloseAllTabs = onCloseAllTabs,
                        onSelectTabs = onToggleSelectionMode,
                        showProfileTab = WebProfiles.isSupported(),
                        onNewProfileTab = onNewProfileTab,
                        onNewTabGroup = if (groupsEnabled) onNewTabGroup else null,
                        showGroupBar = showGroupBar,
                        onToggleGroupBar = if (groupsEnabled) onToggleGroupBar else null,
                        onCollapseAllGroups = if (hasGroups && !allGroupsCollapsed) onCollapseAllGroups else null,
                        onExpandAllGroups = if (hasGroups && allGroupsCollapsed) onExpandAllGroups else null,
                        onCloseDuplicates = onCloseDuplicates,
                        onSortTabs = onSortTabs,
                        onGroupBySite = onGroupBySite,
                        onRecentlyClosed = onRecentlyClosed,
                        listView = listView,
                        onToggleListView = onToggleListView,
                        buttonsAtBottom = buttonsAtBottom,
                        onToggleButtonsAtBottom = onToggleButtonsAtBottom,
                        tabsAtBottom = tabsAtBottom,
                        onToggleTabsAtBottom = onToggleTabsAtBottom
                    )
                }
            }
        }
    }

    val searchBarRow: @Composable () -> Unit = {
        if (!selectionMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp)
            ) {
                if (searchActive) {
                    FluxGetSearchField(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        hint = stringResource(R.string.tab_menu_search_hint),
                        onClose = onCloseSearch
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(FluxGetRadius.Sheet),
                        color = colors.capsuleBackground,
                        border = BorderStroke(1.dp, colors.capsuleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(FluxGetRadius.Sheet))
                            .clickable(onClick = onOpenSearch)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.accentStroke,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.tab_menu_search_hint),
                                color = colors.secondaryText,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        if (buttonsAtBottom) {
            searchBarRow()
            controlsRow()
        } else {
            controlsRow()
            searchBarRow()
        }
    }
}

@Composable
private fun TabSectionSegmentedToggle(
    activeSection: TabMenuSection,
    normalCount: Int,
    incognitoCount: Int,
    showIncognito: Boolean,
    showGroups: Boolean,
    onSelect: (TabMenuSection) -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetFloatingCapsule(contentPadding = PaddingValues(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val normalDesc = stringResource(R.string.tabs)
            TabSectionSegment(
                selected = activeSection == TabMenuSection.NORMAL,
                description = normalDesc,
                onClick = { onSelect(TabMenuSection.NORMAL) }
            ) { tint ->
                val countText = if (normalCount > 99) "99+" else formatCompactCount(normalCount.toLong())
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 24.dp, height = 22.dp)
                        .border(2.dp, tint, RoundedCornerShape(FluxGetRadius.XSmall))
                ) {
                    Text(
                        text = countText,
                        color = tint,
                        style = FluxGetMonoStyle.copy(
                            fontSize = if (countText.length >= 3) 9.sp else 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }

            if (showIncognito) {
                val incognitoDesc = stringResource(R.string.incognito)
                TabSectionSegment(
                    selected = activeSection == TabMenuSection.INCOGNITO,
                    description = incognitoDesc,
                    onClick = { onSelect(TabMenuSection.INCOGNITO) }
                ) { tint ->
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                        if (incognitoCount > 0 && activeSection != TabMenuSection.INCOGNITO) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary)
                            )
                        }
                    }
                }
            }

            if (showGroups) {
                val groupsDesc = stringResource(R.string.pref_tab_groups_title)
                TabSectionSegment(
                    selected = activeSection == TabMenuSection.GROUPS,
                    description = groupsDesc,
                    onClick = { onSelect(TabMenuSection.GROUPS) }
                ) { tint ->
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabSectionSegment(
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    content: @Composable (tint: Color) -> Unit
) {
    val colors = LocalFluxGetColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) colors.buttonBackground else Color.Transparent,
        animationSpec = tween(160),
        label = "tabSectionBg"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) colors.buttonTextColor else colors.secondaryText,
        animationSpec = tween(160),
        label = "tabSectionTint"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 48.dp, height = 36.dp)
            .clip(CircleShape)
            .background(bg)
            .semantics {
                this.selected = selected
                this.contentDescription = description
            }
            .clickable(role = Role.Tab, onClick = onClick)
    ) {
        content(tint)
    }
}
