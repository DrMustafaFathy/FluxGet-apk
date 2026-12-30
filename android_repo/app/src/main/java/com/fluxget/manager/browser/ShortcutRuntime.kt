package com.fluxget.manager.browser

import com.fluxget.manager.browser.delegates.applyBackgroundPlaybackSetting
import com.fluxget.manager.browser.delegates.refreshDataSaverSiteState
import com.fluxget.manager.browser.media.BackgroundPlayback
import com.fluxget.manager.settings.datasaver.DataSaverSiteException
import com.fluxget.manager.shortcuts.ShortcutOverrides
import java.lang.ref.WeakReference

internal object ShortcutRuntime {

    private var owner: WeakReference<MainActivity>? = null
    private var applied: ShortcutOverrides? = null
    private var appliedSite: String? = null

    fun activate(activity: MainActivity, overrides: ShortcutOverrides?, site: String?) {
        owner = WeakReference(activity)
        if (overrides == applied && site == appliedSite) return
        val previous = applied
        applied = overrides
        appliedSite = site
        if (previous?.backgroundPlayback != overrides?.backgroundPlayback) {
            BackgroundPlayback.override = overrides?.backgroundPlayback
            activity.applyBackgroundPlaybackSetting()
        }
        val dataSaverSite = site?.takeIf { overrides?.dataSaverOff == true }
        if (dataSaverSite != DataSaverSiteException.overrideSite) {
            DataSaverSiteException.setOverrideSite(dataSaverSite)
            activity.refreshDataSaverSiteState()
        }
    }

    fun release(activity: MainActivity) {
        if (owner?.get() !== activity) return
        activate(activity, null, null)
        owner = null
    }
}
