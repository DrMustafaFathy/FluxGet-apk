package com.fluxget.manager.downloads.mega

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fluxget.manager.R
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.browser.MainUiState
import com.fluxget.manager.browser.delegates.openMegaOffer
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
internal fun MegaDownloadFab(activity: MainActivity, state: MainUiState, visible: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    val density = LocalDensity.current
    val offer = state.activeTabId?.let { state.megaOffers[it] }
    val findBottom = if (state.find.open && !state.find.barAtTop) state.find.barHeightPx else 0
    val visibleBottomBarPx = ((1f - state.bottomBarFraction) * state.bottomBarFullHeightPx).toInt()
    val bottomPx = maxOf(state.contentPaddingBottomPx, visibleBottomBarPx, state.imeInsetPx) + findBottom
    AnimatedVisibility(
        visible = visible && offer != null,
        enter = fadeIn() + scaleIn(initialScale = 0.6f),
        exit = fadeOut() + scaleOut(targetScale = 0.6f),
        modifier = modifier.padding(end = 16.dp, bottom = with(density) { bottomPx.toDp() } + 16.dp)
    ) {
        FloatingActionButton(
            onClick = { state.activeTabId?.let { state.megaOffers[it] }?.let { activity.openMegaOffer(it) } },
            containerColor = colors.buttonBackground,
            contentColor = colors.buttonIconTint
        ) {
            Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.mega_fab_download))
        }
    }
}
