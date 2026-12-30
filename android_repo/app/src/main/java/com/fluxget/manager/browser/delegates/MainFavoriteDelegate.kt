package com.fluxget.manager.browser.delegates

import android.graphics.Bitmap
import com.fluxget.manager.R
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.browser.home.HomeEditRequest
import com.fluxget.manager.browser.home.HomeSiteTile
import com.fluxget.manager.browser.home.HomeTileStore
import com.fluxget.manager.browser.home.isFluxGetHomeUrl
import com.fluxget.manager.browser.home.newHomeTileId
import com.fluxget.manager.browser.home.readHomepageLayout
import com.fluxget.manager.profiles.WebProfiles
import com.fluxget.manager.ui.showFluxGetSnackbar

internal fun MainActivity.openCreateFavorite() {
    val tab = tabManager.activeTab ?: return
    val url = tab.webView.url
    if (url.isNullOrEmpty() || isFluxGetHomeUrl(url)) return
    val title = tab.title.trim().takeIf { it.isNotEmpty() && it != url }.orEmpty()
    uiState.favoriteRequest = HomeEditRequest(null, url, title)
}

internal fun MainActivity.saveFavorite(url: String, title: String, icon: Bitmap?) {
    val profileId = uiState.activeTabId?.let { WebProfiles.profileOfTab(it) } ?: WebProfiles.DEFAULT_ID
    val tileProfile = if (readHomepageLayout(this, prefs, profileId).separateTiles) profileId else null
    val appContext = applicationContext
    val site = HomeSiteTile(newHomeTileId(), url, title, icon != null)
    Thread {
        val tiles = HomeTileStore.load(appContext, tileProfile)
        HomeTileStore.saveAsync(appContext, tiles + site, icon?.let { site.id to it }, tileProfile) {
            if (!isFinishing && !isDestroyed) showFluxGetSnackbar(message = getString(R.string.home_favorite_added))
        }
    }.start()
}
