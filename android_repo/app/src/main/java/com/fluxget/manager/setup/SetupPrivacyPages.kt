package com.fluxget.manager.setup

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fluxget.manager.R

@Composable
internal fun SetupPrivacyPage(state: SetupUiState, metrics: PageMetrics, scrollState: ScrollState) {
    val haptics = rememberSetupHaptics()
    SetupPage(metrics, scrollState, hero = { PrivacyHero(it) }) {
        PageHeader(stringResource(R.string.setup_privacy_title), stringResource(R.string.setup_privacy_body), metrics)
        Spacer(Modifier.height(24.dp))
        SetupToggleCard(
            icon = Icons.Outlined.Cookie,
            title = stringResource(R.string.block_third_party_cookies),
            body = stringResource(R.string.block_third_party_cookies_summary),
            checked = state.blockThirdPartyCookies,
            onCheckedChange = {
                haptics.toggle(it)
                state.blockThirdPartyCookies = it
            },
            modifier = Modifier.rise(2)
        )
        Spacer(Modifier.height(10.dp))
        SetupToggleCard(
            icon = Icons.Outlined.Lock,
            title = stringResource(R.string.https_only),
            body = stringResource(R.string.https_only_summary),
            checked = state.httpsOnly,
            onCheckedChange = {
                haptics.toggle(it)
                state.httpsOnly = it
            },
            modifier = Modifier.rise(3)
        )
        Spacer(Modifier.height(10.dp))
        SetupToggleCard(
            icon = Icons.Outlined.DeleteSweep,
            title = stringResource(R.string.clear_on_exit_title),
            body = stringResource(R.string.clear_on_exit_summary),
            checked = state.clearOnExit,
            onCheckedChange = {
                haptics.toggle(it)
                state.clearOnExit = it
            },
            modifier = Modifier.rise(4)
        )
    }
}

@Composable
internal fun SetupSecurityPage(state: SetupUiState, metrics: PageMetrics, scrollState: ScrollState) {
    val haptics = rememberSetupHaptics()
    SetupPage(metrics, scrollState, hero = { SecurityHero(it) }) {
        PageHeader(stringResource(R.string.setup_security_title), stringResource(R.string.setup_security_body), metrics)
        Spacer(Modifier.height(24.dp))
        SetupToggleCard(
            icon = Icons.Outlined.Lock,
            title = stringResource(R.string.https_only),
            body = stringResource(R.string.https_only_summary),
            checked = state.httpsOnly,
            onCheckedChange = {
                haptics.toggle(it)
                state.httpsOnly = it
            },
            modifier = Modifier.rise(2)
        )
        Spacer(Modifier.height(22.dp))
        SectionTitle(stringResource(R.string.setup_section_more_protection).uppercase(), metrics, Modifier.rise(3))
        Spacer(Modifier.height(10.dp))
        SetupToggleCard(
            icon = Icons.Outlined.Router,
            title = stringResource(R.string.webrtc_protection_title),
            body = stringResource(R.string.webrtc_protection_summary),
            checked = state.webRtcProtection,
            onCheckedChange = {
                haptics.toggle(it)
                state.webRtcProtection = it
            },
            modifier = Modifier.rise(4)
        )
        Spacer(Modifier.height(10.dp))
        SetupToggleCard(
            icon = Icons.Outlined.DeleteSweep,
            title = stringResource(R.string.clear_on_exit_title),
            body = stringResource(R.string.clear_on_exit_summary),
            checked = state.clearOnExit,
            onCheckedChange = {
                haptics.toggle(it)
                state.clearOnExit = it
            },
            modifier = Modifier.rise(5)
        )
        Spacer(Modifier.height(10.dp))
        SetupToggleCard(
            icon = Icons.Outlined.ScreenLockPortrait,
            title = stringResource(R.string.screenshot_blocking_title),
            body = stringResource(R.string.screenshot_blocking_summary),
            checked = state.screenshotBlocking,
            onCheckedChange = {
                haptics.toggle(it)
                state.screenshotBlocking = it
            },
            modifier = Modifier.rise(6)
        )
    }
}
