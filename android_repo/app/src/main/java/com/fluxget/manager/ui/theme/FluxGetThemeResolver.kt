package com.fluxget.manager.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

internal data class FluxGetResolvedTheme(
    val primary: Color,
    val onPrimary: Color,
    val surface: Color,
    val onSurface: Color,
    val background: Color,
    val statusBar: Color,
    val navigationBar: Color,
    val addressBar: Color,
    val popupBackground: Color,
    val popupText: Color,
    val popupStroke: Color,
    val popupCheck: Color,
    val secondaryText: Color,
    val divider: Color,
    val surfaceVariant: Color,
    val buttonBackground: Color,
    val buttonTextColor: Color,
    val buttonIconTint: Color,
    val iconTint: Color,
    val cardBackground: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val accentStroke: Color,
    val liveEmerald: Color,
    val capsuleBackground: Color,
    val capsuleBorder: Color,
    val capsuleAmbientGlow: Color,
    val onPrimaryFixed: Color,
    val isLight: Boolean
)

internal val FLUX_INDIGO_PRIMARY = Color(0xFF4F46E5)
internal val FLUX_INDIGO_ON_PRIMARY = Color(0xFFF8FAFC)
internal val FLUX_INDIGO_STROKE = Color(0xFF6366F1)
internal val FLUX_LIVE_EMERALD_DARK = Color(0xFF34D399)
internal val FLUX_LIVE_EMERALD_LIGHT = Color(0xFF059669)
internal val FLUX_ERROR_DARK = Color(0xFFF0645A)
internal val FLUX_ERROR_LIGHT = Color(0xFFDC2626)
internal val FLUX_CAPSULE_BG_DARK = Color(0xFF222533).copy(alpha = 0.90f)
internal val FLUX_CAPSULE_BG_LIGHT = Color(0xFFE9EBF2).copy(alpha = 0.92f)
internal val FLUX_CAPSULE_BORDER_DARK = Color(0xFF333748).copy(alpha = 0.90f)
internal val FLUX_CAPSULE_BORDER_LIGHT = Color(0xFFDADDE8).copy(alpha = 0.95f)
internal val FLUX_CAPSULE_GLOW_DARK = Color(0xFF4F46E5).copy(alpha = 0.24f)
internal val FLUX_CAPSULE_GLOW_LIGHT = Color(0xFF4F46E5).copy(alpha = 0.16f)

private val M3_DARK = darkColorScheme()
private val M3_LIGHT = lightColorScheme()

internal fun dynamicScheme(context: Context, isLight: Boolean): ColorScheme {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isLight) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
    } else {
        if (isLight) M3_LIGHT else M3_DARK
    }
}

private fun materialYouBase(context: Context, isLight: Boolean): FluxGetResolvedTheme {
    val s = dynamicScheme(context, isLight)
    return FluxGetResolvedTheme(
        primary = s.primary,
        onPrimary = s.onPrimary,
        surface = s.surface,
        onSurface = s.onSurface,
        background = s.background,
        statusBar = s.surface,
        navigationBar = s.surface,
        addressBar = s.surfaceVariant,
        popupBackground = s.surfaceContainerHigh,
        popupText = s.onSurface,
        popupStroke = if (isLight) Color(0x1A000000) else Color(0x33FFFFFF),
        popupCheck = s.primary,
        secondaryText = s.onSurfaceVariant,
        divider = s.outlineVariant,
        surfaceVariant = s.surfaceVariant,
        buttonBackground = s.primary,
        buttonTextColor = s.onPrimary,
        buttonIconTint = s.onPrimary,
        iconTint = s.primary,
        cardBackground = s.surfaceContainerHigh,
        error = s.error,
        errorContainer = s.errorContainer,
        onErrorContainer = s.onErrorContainer,
        accentStroke = s.primary,
        liveEmerald = if (isLight) FLUX_LIVE_EMERALD_LIGHT else FLUX_LIVE_EMERALD_DARK,
        capsuleBackground = s.surfaceVariant.copy(alpha = if (isLight) 0.92f else 0.90f),
        capsuleBorder = s.outlineVariant.copy(alpha = if (isLight) 0.95f else 0.90f),
        capsuleAmbientGlow = s.primary.copy(alpha = if (isLight) 0.16f else 0.24f),
        onPrimaryFixed = FLUX_INDIGO_ON_PRIMARY,
        isLight = isLight
    )
}

private val ON_DARK = Color(0xFFF1F2F7)
private val ON_DARK_MEDIUM = Color(0xFF9CA1B3)
private val ON_LIGHT = Color(0xFF161821)
private val ON_LIGHT_MEDIUM = Color(0xFF5B6072)
private val INK_DARK = Color(0xFF101318)

private fun contrastOn(background: Color): Color {
    val r = background.red
    val g = background.green
    val b = background.blue
    val luminance = 0.2126f * r + 0.7152f * g + 0.0722f * b
    return if (luminance > 0.50f) INK_DARK else ON_DARK
}

private fun elevatedCardColor(surface: Color, onSurface: Color, isLight: Boolean): Color =
    lerp(surface, if (isLight) Color(0xFFFFFFFF) else onSurface, if (isLight) 0.60f else 0.045f)

private fun elevatedPopupColor(surface: Color, onSurface: Color, isLight: Boolean): Color =
    lerp(surface, if (isLight) Color(0xFFFFFFFF) else onSurface, if (isLight) 0.75f else 0.07f)

private fun accentTheme(
    tones: AccentTones,
    darkButton: Color,
    isLight: Boolean,
    isFluxIndigoDefault: Boolean
): FluxGetResolvedTheme {
    val surfaces = tones.base
    val onSurface = if (isLight) ON_LIGHT else ON_DARK
    val scheme = if (isLight) M3_LIGHT else M3_DARK
    val buttonBg = if (isFluxIndigoDefault) FLUX_INDIGO_PRIMARY else if (isLight) tones.primary else darkButton
    val buttonInk = if (isFluxIndigoDefault) FLUX_INDIGO_ON_PRIMARY else contrastOn(buttonBg)
    val onPrimary = if (isFluxIndigoDefault) FLUX_INDIGO_ON_PRIMARY else contrastOn(tones.primary)
    val divider = if (isFluxIndigoDefault) tones.popupStroke else lerp(surfaces.surface, onSurface, if (isLight) 0.12f else 0.14f)
    val surfaceVariant = if (isFluxIndigoDefault) surfaces.addressBar else lerp(surfaces.surface, onSurface, if (isLight) 0.055f else 0.09f)
    val cardBackground = if (isFluxIndigoDefault) surfaces.surface else elevatedCardColor(surfaces.surface, onSurface, isLight)
    val popupBackground = if (isFluxIndigoDefault) surfaces.surface else elevatedPopupColor(surfaces.surface, onSurface, isLight)
    val error = if (isFluxIndigoDefault) {
        if (isLight) FLUX_ERROR_LIGHT else FLUX_ERROR_DARK
    } else {
        scheme.error
    }
    val accentStroke = if (isFluxIndigoDefault) FLUX_INDIGO_STROKE else tones.primary
    val liveEmerald = if (isLight) FLUX_LIVE_EMERALD_LIGHT else FLUX_LIVE_EMERALD_DARK
    val capsuleBg = if (isFluxIndigoDefault) {
        if (isLight) FLUX_CAPSULE_BG_LIGHT else FLUX_CAPSULE_BG_DARK
    } else {
        surfaces.addressBar.copy(alpha = if (isLight) 0.92f else 0.90f)
    }
    val capsuleBorder = if (isFluxIndigoDefault) {
        if (isLight) FLUX_CAPSULE_BORDER_LIGHT else FLUX_CAPSULE_BORDER_DARK
    } else {
        divider.copy(alpha = if (isLight) 0.95f else 0.90f)
    }
    val capsuleGlow = if (isFluxIndigoDefault) {
        if (isLight) FLUX_CAPSULE_GLOW_LIGHT else FLUX_CAPSULE_GLOW_DARK
    } else {
        tones.primary.copy(alpha = if (isLight) 0.16f else 0.24f)
    }
    return FluxGetResolvedTheme(
        primary = tones.primary,
        onPrimary = onPrimary,
        surface = surfaces.surface,
        onSurface = onSurface,
        background = surfaces.background,
        statusBar = surfaces.background,
        navigationBar = surfaces.background,
        addressBar = surfaces.addressBar,
        popupBackground = popupBackground,
        popupText = onSurface,
        popupStroke = tones.popupStroke,
        popupCheck = tones.primary,
        secondaryText = if (isLight) ON_LIGHT_MEDIUM else ON_DARK_MEDIUM,
        divider = divider,
        surfaceVariant = surfaceVariant,
        buttonBackground = buttonBg,
        buttonTextColor = buttonInk,
        buttonIconTint = buttonInk,
        iconTint = tones.primary,
        cardBackground = cardBackground,
        error = error,
        errorContainer = scheme.errorContainer,
        onErrorContainer = scheme.onErrorContainer,
        accentStroke = accentStroke,
        liveEmerald = liveEmerald,
        capsuleBackground = capsuleBg,
        capsuleBorder = capsuleBorder,
        capsuleAmbientGlow = capsuleGlow,
        onPrimaryFixed = FLUX_INDIGO_ON_PRIMARY,
        isLight = isLight
    )
}

private fun FluxGetResolvedTheme.withSurfaces(
    surfaces: Surfaces,
    preserveFluxTokens: Boolean = false
): FluxGetResolvedTheme = copy(
    surface = surfaces.surface,
    background = surfaces.background,
    statusBar = surfaces.background,
    navigationBar = surfaces.background,
    addressBar = surfaces.addressBar,
    popupBackground = if (preserveFluxTokens) surfaces.surface else elevatedPopupColor(surfaces.surface, onSurface, isLight),
    cardBackground = if (preserveFluxTokens) surfaces.surface else elevatedCardColor(surfaces.surface, onSurface, isLight),
    divider = if (preserveFluxTokens) popupStroke else lerp(surfaces.surface, onSurface, if (isLight) 0.12f else 0.14f),
    surfaceVariant = if (preserveFluxTokens) surfaces.addressBar else lerp(surfaces.surface, onSurface, if (isLight) 0.055f else 0.09f),
    capsuleBackground = if (preserveFluxTokens) {
        if (isLight) FLUX_CAPSULE_BG_LIGHT else FLUX_CAPSULE_BG_DARK
    } else {
        surfaces.addressBar.copy(alpha = if (isLight) 0.92f else 0.90f)
    }
)

private fun FluxGetResolvedTheme.withPureSurfaces(addressBar: Color?, card: Color?): FluxGetResolvedTheme {
    val pure = if (isLight) Color.White else Color.Black
    return copy(
        surface = pure,
        background = pure,
        statusBar = pure,
        navigationBar = pure,
        addressBar = addressBar ?: pure,
        popupBackground = pure,
        cardBackground = card ?: pure
    )
}

private fun FluxGetResolvedTheme.withStrongMaterialYou(context: Context): FluxGetResolvedTheme {
    val s = dynamicScheme(context, isLight)
    val pct = 0.16f
    return copy(
        surface = lerp(s.surfaceContainer, s.primary, pct),
        background = lerp(background, s.primary, pct),
        statusBar = lerp(s.surfaceContainer, s.primary, pct),
        navigationBar = lerp(s.surfaceContainer, s.primary, pct),
        addressBar = lerp(s.surfaceContainerHighest, s.primary, pct + 0.04f),
        popupBackground = lerp(popupBackground, s.primary, pct),
        cardBackground = lerp(cardBackground, s.primary, pct)
    )
}

private fun FluxGetResolvedTheme.withSoftMaterialYou(context: Context): FluxGetResolvedTheme {
    val s = dynamicScheme(context, isLight)
    return copy(
        surface = s.surfaceContainer,
        statusBar = s.surfaceContainer,
        navigationBar = s.surfaceContainer,
        addressBar = s.surfaceContainerHighest
    )
}

private fun FluxGetResolvedTheme.withPureMaterialYou(context: Context): FluxGetResolvedTheme {
    val s = dynamicScheme(context, isLight)
    return withPureSurfaces(s.surfaceContainerHigh, s.surfaceContainer).copy(popupBackground = s.surfaceContainerHigh)
}

internal fun resolveFluxGetTheme(context: Context, theme: String, accent: String, intensity: SurfaceIntensity): FluxGetResolvedTheme {
    val isLight = ThemeMode.isLight(theme)
    val neutral = ACCENT_PALETTES.getValue("default").tones(isLight)
    if (accent == MATERIAL_YOU_ACCENT) {
        val base = materialYouBase(context, isLight)
        return when (intensity) {
            SurfaceIntensity.NO_TINT -> base.withSurfaces(neutral.base)
            SurfaceIntensity.AMOLED_NO_TINT -> base.withPureSurfaces(null, null)
            SurfaceIntensity.STRONG_TINT -> base.withStrongMaterialYou(context)
            SurfaceIntensity.SOFT_TINT -> base.withSoftMaterialYou(context)
            SurfaceIntensity.PURE_MODE -> base.withPureMaterialYou(context)
        }
    }
    val palette = ACCENT_PALETTES[accent]
    val isFluxIndigoDefault = accent == "default" || palette == null
    val tones = palette?.tones(isLight) ?: ACCENT_PALETTES.getValue(DEFAULT_ACCENT).tones(isLight)
    val base = accentTheme(
        tones = tones,
        darkButton = (palette ?: ACCENT_PALETTES.getValue(DEFAULT_ACCENT)).darkButton,
        isLight = isLight,
        isFluxIndigoDefault = isFluxIndigoDefault
    )
    return when {
        intensity == SurfaceIntensity.NO_TINT -> base.withSurfaces(neutral.base, preserveFluxTokens = isFluxIndigoDefault)
        intensity == SurfaceIntensity.AMOLED_NO_TINT -> base.withPureSurfaces(null, null)
        palette == null -> base
        intensity == SurfaceIntensity.SOFT_TINT -> base.withSurfaces(tones.soft, preserveFluxTokens = isFluxIndigoDefault)
        intensity == SurfaceIntensity.PURE_MODE -> base.withPureSurfaces(tones.pureAddressBar, tones.pureCard)
        else -> tones.strong?.let { base.withSurfaces(it) } ?: base
    }
}
