package com.fluxget.manager.setup

import com.fluxget.manager.browser.toolbar.ToolbarPrefs
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fluxget.manager.R
import com.fluxget.manager.ui.ThemeSwatchUtils
import com.fluxget.manager.ui.theme.LocalFluxGetColors

private data class LayoutChoice(val key: String, val titleRes: Int, val descRes: Int)

private val AddressBarChoices = listOf(
    LayoutChoice("floating", R.string.address_bar_position_floating, R.string.address_bar_position_floating_desc),
    LayoutChoice("top", R.string.address_bar_position_top, R.string.address_bar_position_top_desc),
    LayoutChoice("bottom", R.string.address_bar_position_bottom, R.string.address_bar_position_bottom_desc),
    LayoutChoice("split", R.string.address_bar_position_split, R.string.address_bar_position_split_desc)
)

@Composable
internal fun SetupLayoutPage(state: SetupUiState, metrics: PageMetrics, scrollState: ScrollState) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    val haptics = rememberSetupHaptics()
    val swatchTheme = if (colors.isLight) "light" else "dark"
    val swatch = remember(swatchTheme, state.accent) {
        ThemeSwatchUtils.resolveSwatchColors(context, swatchTheme, state.accent)
    }
    val bg = Color(swatch.bg)
    val surface = Color(swatch.surface)
    val onSurface = colors.onSurface
    val hideOnScroll = state.scrollHideMode != "off"

    SetupPage(
        metrics,
        scrollState,
        hero = { LayoutPreviewHero(state.addressBarPosition, "popup", hideOnScroll, it) }
    ) {
        PageHeader(stringResource(R.string.setup_layout_title), stringResource(R.string.setup_layout_subtitle), metrics)
        Spacer(Modifier.height(24.dp))
        SectionTitle(stringResource(R.string.setup_section_address_bar), metrics, Modifier.rise(2))
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .rise(3)
        ) {
            AddressBarChoices.forEach { choice ->
                ChoiceCard(
                    label = stringResource(choice.titleRes),
                    selected = state.addressBarPosition == choice.key,
                    onClick = {
                        if (state.addressBarPosition != choice.key) {
                            haptics.tick()
                            state.addressBarPosition = choice.key
                            state.scrollHideMode = if (hideOnScroll) ToolbarPrefs.fullScrollHideMode(choice.key) else "off"
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    AddressBarPreview(choice.key, bg, surface, onSurface)
                }
            }
        }
        Crossfade(targetState = state.addressBarPosition, label = "address_caption", modifier = Modifier.rise(3)) { key ->
            AddressBarChoices.firstOrNull { it.key == key }?.let { SetupCaptionText(stringResource(it.descRes), metrics) }
        }
        Spacer(Modifier.height(22.dp))
        SetupToggleCard(
            icon = Icons.Rounded.UnfoldLess,
            title = stringResource(R.string.setup_layout_hide_on_scroll_title),
            body = stringResource(R.string.setup_layout_hide_on_scroll),
            checked = hideOnScroll,
            onCheckedChange = { enabled ->
                haptics.toggle(enabled)
                state.scrollHideMode = if (enabled) ToolbarPrefs.fullScrollHideMode(state.addressBarPosition) else "off"
            },
            modifier = Modifier.rise(4)
        )
    }
}
