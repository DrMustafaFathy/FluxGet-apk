package com.fluxget.manager.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fluxget.manager.R

enum class AppIcon(
    private val aliasSuffix: String,
    @StringRes val titleRes: Int,
    @ColorRes val backgroundRes: Int,
    @DrawableRes val foregroundRes: Int
) {
    CLASSIC("Classic", R.string.app_icon_classic, R.color.ic_launcher_bg, R.drawable.ic_launcher_foreground),
    WHITE("White", R.string.app_icon_white, R.color.ic_launcher_bg_white, R.drawable.ic_launcher_foreground_on_white),
    LIGHT("Light", R.string.app_icon_light, R.color.ic_launcher_bg_light, R.drawable.ic_launcher_foreground_light),
    DARK("Dark", R.string.app_icon_dark, R.color.ic_launcher_bg_dark, R.drawable.ic_launcher_foreground_dark);

    fun component(context: Context): ComponentName =
        ComponentName(context, "com.fluxget.manager.appicon.Launcher$aliasSuffix")

    companion object {
        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull { icon ->
                when (pm.getComponentEnabledSetting(icon.component(context))) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == CLASSIC
                    else -> false
                }
            } ?: CLASSIC
        }

        fun apply(context: Context, icon: AppIcon) {
            if (current(context) == icon) return
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                icon.component(context),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            entries.filter { it != icon }.forEach { other ->
                pm.setComponentEnabledSetting(
                    other.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
