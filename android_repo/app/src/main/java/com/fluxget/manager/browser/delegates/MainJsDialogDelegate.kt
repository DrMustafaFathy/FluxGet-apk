package com.fluxget.manager.browser.delegates

import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.browser.dialogs.JsDialogRequest

internal fun MainActivity.isCustomJsDialogsEnabled(): Boolean =
    prefs.getBoolean("custom_js_dialogs_enabled", true)

internal fun MainActivity.onJsDialogRequest(request: JsDialogRequest) {
    uiState.jsDialogRequest?.cancel()
    uiState.jsDialogRequest = request
}
