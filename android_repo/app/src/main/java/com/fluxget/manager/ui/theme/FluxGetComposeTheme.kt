package com.fluxget.manager.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.fluxget.manager.customtheme.CUSTOM_THEME_REVISION_PREF
import com.fluxget.manager.customtheme.isCustomAccent
import com.fluxget.manager.customtheme.resolveCustomPalette
import com.fluxget.manager.customtheme.toFluxGetColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceManager
import com.fluxget.manager.base.FluxGetActivity
import com.fluxget.manager.ui.LocalSystemBars
import com.fluxget.manager.ui.SystemBars
import com.fluxget.manager.util.get

data class FluxGetColors(
    val background: Color,
    val onSurface: Color,
    val secondaryText: Color,
    val cardBackground: Color,
    val buttonBackground: Color,
    val surfaceVariant: Color,
    val popupBackground: Color,
    val primary: Color,
    val iconTint: Color,
    val divider: Color,
    val popupText: Color,
    val surface: Color,
    val buttonIconTint: Color,
    val popupStroke: Color,
    val popupCheck: Color,
    val onPrimary: Color,
    val colorError: Color,
    val colorErrorContainer: Color,
    val colorOnErrorContainer: Color,
    val buttonTextColor: Color,
    val addressBarColor: Color,
    val isLight: Boolean,
    val accentStroke: Color = primary,
    val liveEmerald: Color = if (isLight) FLUX_LIVE_EMERALD_LIGHT else FLUX_LIVE_EMERALD_DARK,
    val capsuleBackground: Color = addressBarColor,
    val capsuleBorder: Color = divider,
    val capsuleAmbientGlow: Color = Color.Transparent,
    val onPrimaryFixed: Color = FLUX_INDIGO_ON_PRIMARY,
    val glassSurface: Color = cardBackground,
    val glassSurfaceStrong: Color = cardBackground,
    val glassSpecularTop: Color = divider,
    val glassSpecularBottom: Color = divider,
    val meshHighlight: Color = primary,
    val meshPrimary: Color = background,
    val meshSecondary: Color = surface
)

val LocalFluxGetColors = compositionLocalOf<FluxGetColors> {
    error("FluxGetComposeTheme not applied")
}

private fun FluxGetColors(resolved: FluxGetResolvedTheme) = FluxGetColors(
    background = resolved.background,
    onSurface = resolved.onSurface,
    secondaryText = resolved.secondaryText,
    cardBackground = resolved.cardBackground,
    buttonBackground = resolved.buttonBackground,
    surfaceVariant = resolved.surfaceVariant,
    popupBackground = resolved.popupBackground,
    primary = resolved.primary,
    iconTint = resolved.iconTint,
    divider = resolved.divider,
    popupText = resolved.popupText,
    surface = resolved.surface,
    buttonIconTint = resolved.buttonIconTint,
    popupStroke = resolved.popupStroke,
    popupCheck = resolved.popupCheck,
    onPrimary = resolved.onPrimary,
    colorError = resolved.error,
    colorErrorContainer = resolved.errorContainer,
    colorOnErrorContainer = resolved.onErrorContainer,
    buttonTextColor = resolved.buttonTextColor,
    addressBarColor = resolved.addressBar,
    isLight = resolved.isLight,
    accentStroke = resolved.accentStroke,
    liveEmerald = resolved.liveEmerald,
    capsuleBackground = resolved.capsuleBackground,
    capsuleBorder = resolved.capsuleBorder,
    capsuleAmbientGlow = resolved.capsuleAmbientGlow,
    onPrimaryFixed = resolved.onPrimaryFixed
)

fun resolveFluxGetColors(context: Context, isLight: Boolean, accent: String, intensity: SurfaceIntensity): FluxGetColors {
    val palette = resolveCustomPalette(context, accent, isLight)
    if (palette != null) return palette.toFluxGetColors(isLight)
    val safeAccent = if (isCustomAccent(accent)) "material_you" else accent
    return FluxGetColors(resolveFluxGetTheme(context, if (isLight) "light" else "dark", safeAccent, intensity))
}

@Composable
fun rememberAppTheme(): String {
    val context = LocalContext.current
    return remember(context) { PreferenceManager.getDefaultSharedPreferences(context)[AppearancePrefs.THEME] }
}

@Composable
fun FluxGetComposeTheme(theme: String = rememberAppTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val isLightTheme = rememberIsLightTheme(theme)
    val resolvedTheme = if (isLightTheme) "light" else "dark"
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val accent = prefs[AppearancePrefs.ACCENT]
    val intensity = prefs[AppearancePrefs.INTENSITY]

    val revision = prefs.getLong(CUSTOM_THEME_REVISION_PREF, 0L)

    val fluxgetColors = remember(resolvedTheme, accent, intensity, revision) {
        resolveFluxGetColors(context, isLightTheme, accent, intensity)
    }

    val isLight = fluxgetColors.isLight
    val base = if (isLight) lightColorScheme() else darkColorScheme()
    val colorScheme = base.copy(
        primary = fluxgetColors.primary,
        onPrimary = fluxgetColors.onPrimary,
        background = fluxgetColors.background,
        onBackground = fluxgetColors.onSurface,
        surface = fluxgetColors.cardBackground,
        onSurface = fluxgetColors.onSurface,
        surfaceVariant = fluxgetColors.surfaceVariant,
        onSurfaceVariant = fluxgetColors.secondaryText,
        error = fluxgetColors.colorError,
        errorContainer = fluxgetColors.colorErrorContainer,
        onErrorContainer = fluxgetColors.colorOnErrorContainer
    )

    val systemBars = (context as? FluxGetActivity)?.systemBars ?: remember(context) { SystemBars.read(context) }
    CompositionLocalProvider(LocalFluxGetColors provides fluxgetColors, LocalSystemBars provides systemBars) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FluxGetTypography,
            shapes = FluxGetShapes,
            content = content
        )
    }
}
