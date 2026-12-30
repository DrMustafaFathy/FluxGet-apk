package com.fluxget.manager.ui

import androidx.compose.runtime.Composable

interface OverlayHostActivity {
    var overlayContent: (@Composable () -> Unit)?
}
