package com.fluxget.manager.browser.delegates

import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.privacy.PrivacyPrefs
import com.fluxget.manager.profiles.ProfileWiper
import com.fluxget.manager.util.FluxGetExit

internal fun MainActivity.exitFluxGet() {
    recordBrowsingMode()
    if (PrivacyPrefs.closesTabsOnExit(prefs)) discardSavedTabs() else saveTabs(blocking = true)
    ProfileWiper.purgeTemporary(this, synchronous = true)
    FluxGetExit.run(this)
}
