package com.fluxget.manager.browser.delegates

import android.content.Intent
import androidx.lifecycle.lifecycleScope
import com.fluxget.manager.R
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.browser.webview.FluxGetWebView
import com.fluxget.manager.settings.SettingsActivity
import com.fluxget.manager.translation.FluxGetTranslations
import com.fluxget.manager.translation.PREF_TRANSLATION_SHOW_BUTTON
import com.fluxget.manager.translation.TranslateBarRequest
import com.fluxget.manager.ui.showFluxGetSnackbar
import kotlinx.coroutines.launch

private const val SETTINGS_DESTINATION_TRANSLATIONS = "translations"

internal fun MainActivity.setupTranslations() {
    uiState.showTranslateButton = prefs.getBoolean(PREF_TRANSLATION_SHOW_BUTTON, false)
}

internal fun MainActivity.onTranslationPrefChanged(key: String?) {
    if (key == PREF_TRANSLATION_SHOW_BUTTON) {
        uiState.showTranslateButton = prefs.getBoolean(PREF_TRANSLATION_SHOW_BUTTON, false)
    }
}

internal fun MainActivity.onTranslationOffered(view: FluxGetWebView) {
    if (isFinishing || isDestroyed) return
    val tab = tabManager.activeTab ?: return
    if (tab.webView !== view) return
    if (uiState.translateBarRequest != null) return
    val state = view.translator.state.value
    if (!state.canTranslate || state.isRequested) return
    uiState.translateBarRequest = TranslateBarRequest(view, tab.id, allowSiteSetting = !tab.isIncognito, offered = true)
}

internal fun MainActivity.openTranslatePage() {
    val tab = tabManager.activeTab ?: return
    val view = tab.webView
    val url = view.url ?: return
    if (!url.startsWith("http://") && !url.startsWith("https://")) return
    if (uiState.translateBarRequest?.webView === view) {
        uiState.translateBarRequest = null
        return
    }
    uiState.translateBarRequest = TranslateBarRequest(view, tab.id, allowSiteSetting = !tab.isIncognito, offered = false)
}

internal fun MainActivity.translatePage(view: FluxGetWebView, from: String, to: String) {
    FluxGetTranslations.saveTarget(this, to)
    lifecycleScope.launch {
        val translated = view.translator.translate(from, to)
        val barShowsError = uiState.translateBarRequest?.webView === view && view.translator.state.value.error != null
        if (!translated && !isFinishing && !barShowsError) {
            showFluxGetSnackbar(getString(R.string.translation_failed))
        }
    }
}

internal fun MainActivity.restoreTranslatedPage(view: FluxGetWebView) {
    lifecycleScope.launch {
        if (!view.translator.restoreOriginal() && !isFinishing) {
            showFluxGetSnackbar(getString(R.string.translation_restore_failed))
        }
    }
}

internal fun MainActivity.openTranslationSettings() {
    startActivity(
        Intent(this, SettingsActivity::class.java)
            .putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, SETTINGS_DESTINATION_TRANSLATIONS)
    )
}
