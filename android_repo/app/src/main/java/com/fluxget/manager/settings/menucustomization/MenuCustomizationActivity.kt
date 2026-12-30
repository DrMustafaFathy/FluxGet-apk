package com.fluxget.manager.settings.menucustomization

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.base.FluxGetActivity
import com.fluxget.manager.browser.menu.BrowserMenuCustomizationStore
import com.fluxget.manager.ui.listscreen.ConfirmDialogConfig
import com.fluxget.manager.ui.listscreen.ConfirmDialogHost
import com.fluxget.manager.ui.rememberMaxContentWidth
import com.fluxget.manager.ui.theme.FluxGetComposeTheme
import android.content.SharedPreferences

class MenuCustomizationActivity : FluxGetActivity() {

    private lateinit var uiState: MenuCustomizationUiState

    private fun persist(prefs: SharedPreferences) {
        val (order, sections) = uiState.arrangement()
        BrowserMenuCustomizationStore.writeArrangement(prefs, order, sections)
        BrowserMenuCustomizationStore.writeGridColumns(prefs, uiState.gridColumns)
        BrowserMenuCustomizationStore.writeCompact(prefs, uiState.compact)
        BrowserMenuCustomizationStore.writeShowHeader(prefs, uiState.showHeader)
        BrowserMenuCustomizationStore.writeGridLabels(prefs, uiState.gridLabels)
        BrowserMenuCustomizationStore.writeNavSlots(prefs, uiState.navSlots.toList())
        BrowserMenuCustomizationStore.writeShowNavBar(prefs, uiState.showNavBar)
        prefs.edit().putString("menu_style", "popup").apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)

        uiState = MenuCustomizationUiState(
            BrowserMenuCustomizationStore.readLayout(prefs),
            "popup"
        )

        setContent {
            FluxGetComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this)
                var resetConfirm by remember { mutableStateOf<ConfirmDialogConfig?>(null) }

                Box {
                    MenuCustomizationScreen(
                        state = uiState,
                        maxContentWidth = maxContentWidth,
                        onExit = { finish() },
                        onChanged = { persist(prefs) },
                        onResetClick = {
                            resetConfirm = ConfirmDialogConfig(
                                title = getString(R.string.menu_customization_reset_confirm_title),
                                message = getString(R.string.menu_customization_reset_confirm_message),
                                negativeLabel = getString(R.string.action_cancel),
                                positiveLabel = getString(R.string.menu_customization_reset_action),
                                onPositive = {
                                    BrowserMenuCustomizationStore.resetToDefault(prefs)
                                    uiState.load(BrowserMenuCustomizationStore.readLayout(prefs))
                                }
                            )
                        }
                    )

                    ConfirmDialogHost(resetConfirm) { resetConfirm = null }
                }
            }
        }
    }
}
