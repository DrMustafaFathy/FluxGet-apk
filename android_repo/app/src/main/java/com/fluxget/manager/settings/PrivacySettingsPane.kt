package com.fluxget.manager.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.backup.BackupAuthGate
import com.fluxget.manager.history.HistoryActivity
import com.fluxget.manager.parental.ParentalControls
import com.fluxget.manager.parental.ParentalGateHost
import com.fluxget.manager.parental.ParentalGateRequest
import com.fluxget.manager.privacy.DeleteBrowsingDataActivity
import com.fluxget.manager.privacy.PrivacyPrefs
import com.fluxget.manager.settings.privacy.PrivacySettingsScreen
import com.fluxget.manager.settings.privacy.PrivacySettingsUiState

private const val PREF_BLOCK_THIRD_PARTY_COOKIES = "block_third_party_cookies"
private const val PREF_HTTPS_ONLY = "https_only"
private const val DEFAULT_BLOCK_THIRD_PARTY_COOKIES = false
private const val DEFAULT_HTTPS_ONLY = false

@Composable
fun PrivacySettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val uiState = remember {
        PrivacySettingsUiState(
            initialBlockThirdPartyCookies = prefs.getBoolean(PREF_BLOCK_THIRD_PARTY_COOKIES, DEFAULT_BLOCK_THIRD_PARTY_COOKIES),
            initialHttpsOnly = prefs.getBoolean(PREF_HTTPS_ONLY, DEFAULT_HTTPS_ONLY),
            initialClearOnExit = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT),
            initialClearHistory = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT_HISTORY, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT_HISTORY),
            initialClearCookies = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT_COOKIES, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT_COOKIES),
            initialClearCache = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT_CACHE, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT_CACHE),
            initialClearTabs = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT_TABS, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT_TABS),
            initialAppLock = prefs.getBoolean(PrivacyPrefs.APP_LOCK, PrivacyPrefs.DEFAULT_APP_LOCK)
        )
    }

    var parentalGate by remember { mutableStateOf<ParentalGateRequest?>(null) }

    fun gateHistoryExit(action: () -> Unit) {
        ParentalControls.gate(
            context = activity,
            area = ParentalControls.AREA_HISTORY,
            title = activity.getString(R.string.parental_history_title),
            message = activity.getString(R.string.parental_history_exit_message),
            positiveLabel = activity.getString(R.string.restore_action_continue),
            show = { parentalGate = it },
            action = action
        )
    }

    fun toggle(prefKey: String, current: Boolean, apply: (Boolean) -> Unit) {
        val newValue = !current
        prefs.edit().putBoolean(prefKey, newValue).apply()
        apply(newValue)
    }

    PrivacySettingsScreen(
        state = uiState,
        onBlockThirdPartyCookiesClick = { toggle(PREF_BLOCK_THIRD_PARTY_COOKIES, uiState.blockThirdPartyCookies) { uiState.blockThirdPartyCookies = it } },
        onHttpsOnlyClick = { toggle(PREF_HTTPS_ONLY, uiState.httpsOnly) { uiState.httpsOnly = it } },
        onClearOnExitClick = {
            val applyToggle = { toggle(PrivacyPrefs.CLEAR_ON_EXIT, uiState.clearOnExit) { uiState.clearOnExit = it } }
            if (!uiState.clearOnExit && uiState.clearHistory) gateHistoryExit(applyToggle) else applyToggle()
        },
        onClearOnExitConfirmed = { history, cookies, cache, tabs ->
            val applyChoices = {
                prefs.edit()
                    .putBoolean(PrivacyPrefs.CLEAR_ON_EXIT_HISTORY, history)
                    .putBoolean(PrivacyPrefs.CLEAR_ON_EXIT_COOKIES, cookies)
                    .putBoolean(PrivacyPrefs.CLEAR_ON_EXIT_CACHE, cache)
                    .putBoolean(PrivacyPrefs.CLEAR_ON_EXIT_TABS, tabs)
                    .apply()
                uiState.clearHistory = history
                uiState.clearCookies = cookies
                uiState.clearCache = cache
                uiState.clearTabs = tabs
                uiState.clearOnExitDialogOpen = false
            }
            if (history && !uiState.clearHistory && uiState.clearOnExit) gateHistoryExit(applyChoices) else applyChoices()
        },
        onAppLockClick = {
            if (!uiState.appLock && !BackupAuthGate.isAuthenticationAvailable(activity)) {
                Toast.makeText(activity, R.string.app_lock_unavailable, Toast.LENGTH_LONG).show()
            } else {
                toggle(PrivacyPrefs.APP_LOCK, uiState.appLock) { uiState.appLock = it }
            }
        },
        onHistoryClick = { activity.startActivity(Intent(activity, HistoryActivity::class.java)) },
        onDeleteBrowsingDataClick = { activity.startActivity(Intent(activity, DeleteBrowsingDataActivity::class.java)) }
    )
    ParentalGateHost(parentalGate) { parentalGate = null }
}
