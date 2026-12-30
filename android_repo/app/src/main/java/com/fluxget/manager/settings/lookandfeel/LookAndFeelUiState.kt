package com.fluxget.manager.settings.lookandfeel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fluxget.manager.appicon.AppIcon

enum class LookAndFeelDialog {
    THEME, ACCENT, APP_ICON, ADDRESS_BAR_POSITION, SCROLL_HIDE_MODE, EXIT_CONFIRMATION, LANGUAGE
}

class LookAndFeelUiState {
    var theme by mutableStateOf("")
    var accent by mutableStateOf("")
    var language by mutableStateOf("")
    var appIcon by mutableStateOf(AppIcon.CLASSIC)

    var scrollHideMode by mutableStateOf("")
    var addressBarPosition by mutableStateOf("")
    var showHomeButton by mutableStateOf(false)

    var exitConfirmation by mutableStateOf("")

    var openDialog by mutableStateOf<LookAndFeelDialog?>(null)
}
