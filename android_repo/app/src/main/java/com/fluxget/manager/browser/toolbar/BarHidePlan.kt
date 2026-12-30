package com.fluxget.manager.browser.toolbar

import android.content.SharedPreferences
import com.fluxget.manager.util.StringPref
import com.fluxget.manager.util.get

object ToolbarPrefs {
    val ADDRESS_BAR_POSITION = StringPref("address_bar_position", "floating")
    val SCROLL_HIDE_MODE = StringPref("scroll_hide_mode", "both")

    private val DUAL_SCROLL_HIDE_MODES = setOf("off", "search_bar", "navigation_bar", "both")

    fun scrollHideModeFor(mode: String, position: String): String = when {
        position == "split" || position == "floating" -> if (mode in DUAL_SCROLL_HIDE_MODES) mode else "both"
        mode == "search_bar" || mode == "both" || (mode == "navigation_bar" && position == "bottom") -> "search_bar"
        else -> "off"
    }

    fun fullScrollHideMode(position: String): String =
        if (position == "split" || position == "floating") "both" else "search_bar"
}

internal enum class BarHidePlan(val hidesTop: Boolean, val hidesBottom: Boolean) {
    TOP(hidesTop = true, hidesBottom = false),
    BOTTOM(hidesTop = false, hidesBottom = true),
    BOTH(hidesTop = true, hidesBottom = true);

    fun leadFraction(topFraction: Float, bottomFraction: Float): Float = if (hidesBottom) bottomFraction else topFraction

    companion object {
        fun of(prefs: SharedPreferences): BarHidePlan? {
            val position = prefs[ToolbarPrefs.ADDRESS_BAR_POSITION]
            return when (prefs[ToolbarPrefs.SCROLL_HIDE_MODE]) {
                "search_bar" -> if (position == "bottom") BOTTOM else TOP
                "navigation_bar" -> BOTTOM
                "both" -> when (position) {
                    "top" -> TOP
                    "bottom" -> BOTTOM
                    else -> BOTH
                }
                else -> null
            }
        }
    }
}
