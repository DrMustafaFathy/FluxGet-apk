package com.fluxget.manager.ui.theme

import com.fluxget.manager.util.EnumPref
import com.fluxget.manager.util.StringPref

object AppearancePrefs {
    val THEME = StringPref("app_theme", ThemeMode.SYSTEM)
    val ACCENT = StringPref("accent_color", DEFAULT_ACCENT)
    val INTENSITY = EnumPref("surface_intensity", SurfaceIntensity.SOFT_TINT, SurfaceIntensity.entries, SurfaceIntensity::key)
}
