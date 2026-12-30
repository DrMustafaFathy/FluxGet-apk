package com.fluxget.manager.settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.ArrowBack

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.fluxget.manager.ui.SystemBars
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import com.fluxget.manager.R
import com.fluxget.manager.base.FluxGetActivity
import com.fluxget.manager.settings.common.LocalSettingsScrollKey
import com.fluxget.manager.settings.common.LocalSettingsScrollStates
import com.fluxget.manager.settings.common.LocalSettingsSearchTarget
import com.fluxget.manager.settings.common.rememberSettingsScrollStates
import com.fluxget.manager.settings.common.SettingsSearchTarget
import com.fluxget.manager.settings.additional.AdditionalSettingsScreen
import com.fluxget.manager.settings.main.MainSettingsPane
import com.fluxget.manager.settings.search.SettingsSearchResults
import com.fluxget.manager.settings.search.SettingsSearchToolbar
import com.fluxget.manager.ui.OverlayHostActivity
import com.fluxget.manager.ui.theme.FluxGetComposeTheme
import com.fluxget.manager.ui.theme.FluxGetTopBarHeight
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import android.os.Process
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.fluxget.manager.settings.browser.VideoPlayerSettingsPane
import com.fluxget.manager.settings.downloads.DownloadAppearancePane
import com.fluxget.manager.settings.find.FindSettingsPane
import com.fluxget.manager.settings.translations.TranslationsSettingsPane
import com.fluxget.manager.util.get
import com.fluxget.manager.browser.toolbar.ToolbarPrefs

class SettingsActivity : FluxGetActivity(), OverlayHostActivity {

    override var overlayContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    var pendingRestart = false

    override val systemBars: SystemBars
        get() = SystemBars.read(this)

    private var systemBarsAtLaunch = SystemBars(hideStatusBar = false, hideSystemNavigation = false)
    private var addressBarPositionAtLaunch = "top"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        if (savedInstanceState == null) {
            systemBarsAtLaunch = SystemBars.read(this)
            addressBarPositionAtLaunch = prefs[ToolbarPrefs.ADDRESS_BAR_POSITION]
        } else {
            restorePendingRestart(savedInstanceState)
        }

        val initialDestination = when (intent.getStringExtra(EXTRA_OPEN_FRAGMENT)) {
            "download_settings" -> SettingsDestination.DOWNLOADS
            "site_settings" -> SettingsDestination.SITE_SETTINGS
            "translations" -> SettingsDestination.TRANSLATIONS
            else -> null
        }

        setContent {
            FluxGetComposeTheme {
                SettingsNavHost(activity = this, initialDestination = initialDestination)
                overlayContent?.invoke()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_PENDING_RESTART, pendingRestart)
        outState.putString(STATE_POSITION_AT_LAUNCH, addressBarPositionAtLaunch)
        outState.putBoolean(STATE_STATUS_BAR_AT_LAUNCH, systemBarsAtLaunch.hideStatusBar)
        outState.putBoolean(STATE_NAVIGATION_AT_LAUNCH, systemBarsAtLaunch.hideSystemNavigation)
    }

    private fun restorePendingRestart(state: Bundle) {
        pendingRestart = state.getBoolean(STATE_PENDING_RESTART)
        addressBarPositionAtLaunch = state.getString(STATE_POSITION_AT_LAUNCH) ?: ToolbarPrefs.ADDRESS_BAR_POSITION.default
        systemBarsAtLaunch = SystemBars(state.getBoolean(STATE_STATUS_BAR_AT_LAUNCH), state.getBoolean(STATE_NAVIGATION_AT_LAUNCH))
    }

    fun scheduleRestartIfChanged() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val positionChanged = prefs[ToolbarPrefs.ADDRESS_BAR_POSITION] != addressBarPositionAtLaunch
        pendingRestart = systemBars != systemBarsAtLaunch || positionChanged
    }

    fun restartApp() {
        applyPendingChanges()
        val restartIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        restartIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(restartIntent)
    }

    fun applyPendingChanges() {
        pendingRestart = false
    }

    override fun onStop() {
        super.onStop()
        if (pendingRestart && !isChangingConfigurations) restartApp()
    }

    fun restartAppAfterRestore() {
        val restartIntent = packageManager.getLaunchIntentForPackage(packageName)
        restartIntent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (restartIntent != null) startActivity(restartIntent)
        Process.killProcess(Process.myPid())
    }

    companion object {
        const val EXTRA_OPEN_FRAGMENT = "extra_open_fragment"
        private const val STATE_PENDING_RESTART = "pending_restart"
        private const val STATE_POSITION_AT_LAUNCH = "address_bar_position_at_launch"
        private const val STATE_STATUS_BAR_AT_LAUNCH = "hide_status_bar_at_launch"
        private const val STATE_NAVIGATION_AT_LAUNCH = "hide_navigation_at_launch"
    }
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
private fun SettingsNavHost(activity: SettingsActivity, initialDestination: SettingsDestination?) {
    var selectedDestination by rememberSaveable { mutableStateOf(initialDestination) }
    var hasShownList by rememberSaveable { mutableStateOf(initialDestination == null) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchTarget by remember { mutableStateOf<SettingsSearchTarget?>(null) }
    val isTwoPane = calculateWindowSizeClass(activity).widthSizeClass != WindowWidthSizeClass.Compact
    val scrollStates = rememberSettingsScrollStates()

    val navigate: (SettingsDestination, String?) -> Unit = { destination, targetTitle ->
        searchTarget = targetTitle?.let { SettingsSearchTarget(it) }
        selectedDestination = destination
    }

    val listPane: @Composable (onNavigate: (SettingsDestination, String?) -> Unit) -> Unit = { onNavigate ->
        SettingsListPane(
            activity = activity,
            selectedDestination = if (isTwoPane) selectedDestination else null,
            searchActive = searchActive,
            searchQuery = searchQuery,
            onSearchActiveChange = { active ->
                searchActive = active
                if (!active) searchQuery = ""
            },
            onSearchQueryChange = { searchQuery = it },
            onNavigate = onNavigate
        )
    }

    CompositionLocalProvider(LocalSettingsScrollStates provides scrollStates) {
        if (isTwoPane) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(360.dp).fillMaxHeight()) {
                    listPane(navigate)
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(LocalFluxGetColors.current.divider))
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    SettingsDetailPane(
                        activity = activity,
                        destination = selectedDestination,
                        searchTarget = searchTarget,
                        onNavigate = { navigate(it, null) },
                        onBack = { selectedDestination = selectedDestination?.parent }
                    )
                }
            }
        } else {
            val handleBack: () -> Unit = {
                if (hasShownList) selectedDestination = selectedDestination?.parent else activity.finish()
            }
            if (selectedDestination != null) {
                BackHandler(onBack = handleBack)
            }
            AnimatedContent(
                targetState = selectedDestination,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "settings_pane"
            ) { destination ->
                if (destination == null) {
                    listPane { newDestination, targetTitle ->
                        hasShownList = true
                        navigate(newDestination, targetTitle)
                    }
                } else {
                    SettingsDetailPane(
                        activity = activity,
                        destination = destination,
                        searchTarget = searchTarget,
                        onNavigate = { navigate(it, null) },
                        onBack = handleBack
                    )
                }
            }
        }
    }
}

private const val MAIN_SCROLL_KEY = "main"

@Composable
private fun SettingsListPane(
    activity: SettingsActivity,
    selectedDestination: SettingsDestination?,
    searchActive: Boolean,
    searchQuery: String,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNavigate: (SettingsDestination, String?) -> Unit
) {
    val versionName = remember {
        activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: ""
    }
    BackHandler(enabled = searchActive) { onSearchActiveChange(false) }
    Column(Modifier.fillMaxSize()) {
        if (searchActive) {
            SettingsSearchToolbar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                onClose = { onSearchActiveChange(false) }
            )
            Box(Modifier.weight(1f)) {
                SettingsSearchResults(query = searchQuery) { result ->
                    onNavigate(result.destination, result.highlightTitle)
                }
            }
        } else {
            SettingsToolbar(
                title = stringResource(R.string.settings),
                onBack = { activity.finish() }
            )
            Box(Modifier.weight(1f)) {
                CompositionLocalProvider(LocalSettingsScrollKey provides MAIN_SCROLL_KEY) {
                    MainSettingsPane(
                        activity = activity,
                        versionName = versionName,
                        selected = selectedDestination?.root,
                        onSearchClick = { onSearchActiveChange(true) },
                        onDestinationClick = { onNavigate(it, null) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsDetailPane(
    activity: SettingsActivity,
    destination: SettingsDestination?,
    searchTarget: SettingsSearchTarget?,
    onNavigate: (SettingsDestination) -> Unit,
    onBack: () -> Unit
) {
    if (destination == null) {
        SettingsEmptyDetailPane()
        return
    }
    Column(Modifier.fillMaxSize()) {
        SettingsToolbar(title = stringResource(destination.title), onBack = onBack)
        Box(Modifier.weight(1f)) {
            CompositionLocalProvider(
                LocalSettingsSearchTarget provides searchTarget,
                LocalSettingsScrollKey provides destination.name
            ) {
                when (destination) {
                    SettingsDestination.LOOK_AND_FEEL -> LookAndFeelPane(activity)
                    SettingsDestination.BROWSER -> BrowserSettingsPane(
                        activity,
                        onTranslationsClick = { onNavigate(SettingsDestination.TRANSLATIONS) },
                        onFindInPageClick = { onNavigate(SettingsDestination.FIND_IN_PAGE) },
                        onVideoPlayerClick = { onNavigate(SettingsDestination.VIDEO_PLAYER) }
                    )
                    SettingsDestination.PRIVACY -> PrivacySettingsPane(activity)
                    SettingsDestination.SITE_SETTINGS -> SiteSettingsPane(activity)
                    SettingsDestination.DOWNLOADS -> DownloadSettingsPane(activity, onCustomizeClick = { onNavigate(SettingsDestination.DOWNLOAD_APPEARANCE) })
                    SettingsDestination.DOWNLOAD_APPEARANCE -> DownloadAppearancePane(activity)
                    SettingsDestination.TRANSLATIONS -> TranslationsSettingsPane(activity)
                    SettingsDestination.FIND_IN_PAGE -> FindSettingsPane(activity)
                    SettingsDestination.VIDEO_PLAYER -> VideoPlayerSettingsPane(activity)
                    SettingsDestination.ADDITIONAL_SETTINGS -> AdditionalSettingsScreen(onDestinationClick = onNavigate)
                    SettingsDestination.ABOUT -> AboutPane(activity)
                }
            }
        }
    }
}

@Composable
private fun SettingsToolbar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val colors = LocalFluxGetColors.current
    Surface(color = colors.background, modifier = Modifier.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(FluxGetTopBarHeight).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.onSurface)
            }
            Text(
                title,
                color = colors.onSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            actions()
        }
    }
}

@Composable
private fun SettingsEmptyDetailPane() {
    val colors = LocalFluxGetColors.current
    Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 32.dp)) {
                Box(
                    Modifier.size(88.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Text(
                    stringResource(R.string.settings_select_category),
                    color = colors.secondaryText,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 20.dp)
                )
            }
        }
    }
}
