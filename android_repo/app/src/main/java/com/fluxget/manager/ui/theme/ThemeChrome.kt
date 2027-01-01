package com.fluxget.manager.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.toArgb

data class ThemeChrome(
    val background: Int,
    val statusBar: Int,
    val navigationBar: Int,
    val cardBackground: Int,
    val primary: Int,
    val lightStatusBar: Boolean,
    val lightNavigationBar: Boolean
)

fun resolveThemeChrome(
    context: Context,
    theme: String,
    accent: String,
    intensity: SurfaceIntensity
): ThemeChrome {
    val safeAccent = if (accent.startsWith("custom:")) DEFAULT_ACCENT else accent
    val r = resolveFluxGetTheme(context, theme, safeAccent, intensity)
    return ThemeChrome(
        background = r.background.toArgb(),
        statusBar = r.statusBar.toArgb(),
        navigationBar = r.navigationBar.toArgb(),
        cardBackground = r.cardBackground.toArgb(),
        primary = r.primary.toArgb(),
        lightStatusBar = r.isLight,
        lightNavigationBar = r.isLight
    )
}
