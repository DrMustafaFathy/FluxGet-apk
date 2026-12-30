package com.fluxget.manager.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import com.fluxget.manager.crash.CrashHandler
import com.fluxget.manager.settings.datasaver.DataSaverMode
import com.fluxget.manager.util.LocaleHelper
import com.fluxget.manager.ui.theme.SystemDarkState
import com.fluxget.manager.util.loadMeasurementSystemPreference
import java.lang.ref.WeakReference
import com.fluxget.manager.ui.theme.AppearancePrefs
import com.fluxget.manager.util.get
import com.fluxget.manager.browser.adblock.AdBlockManager
import com.fluxget.manager.browser.network.NetworkSwitchMonitor
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.downloads.LiveDownloadCard
import com.fluxget.manager.downloads.torrent.TorrentEngine
import com.fluxget.manager.downloads.ytdlp.YtDlpEngine
import com.fluxget.manager.privacy.PrivacyGuard
import com.fluxget.manager.widget.DownloadsWidgetUpdater
import com.fluxget.manager.widget.SearchWidgetUpdater

class FluxGetApplication : Application() {

    private var _currentActivity: WeakReference<Activity>? = null
    val currentActivity: Activity? get() = _currentActivity?.get()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
        applyNightMode()
        SystemDarkState.install(this)
        loadMeasurementSystemPreference(this)
        DataSaverMode.register(this)
        NetworkSwitchMonitor.register(this)
        PrivacyGuard.install(this)
        AdBlockManager.init(this)
        SearchWidgetUpdater.install(this)
        DownloadsWidgetUpdater.install(this)
        FluxGetDownloadManager.init(this)
        YtDlpEngine.initAsync(this)
        TorrentEngine.warmUpAsync(this)
        var startedActivities = 0
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                if (startedActivities++ == 0) LiveDownloadCard.onAppOpened(this@FluxGetApplication)
            }
            override fun onActivityResumed(activity: Activity) {
                _currentActivity = WeakReference(activity)
            }
            override fun onActivityPaused(activity: Activity) {
                if (_currentActivity?.get() === activity) _currentActivity = null
            }
            override fun onActivityStopped(activity: Activity) {
                startedActivities = (startedActivities - 1).coerceAtLeast(0)
                if (startedActivities == 0) LiveDownloadCard.onAppBackgrounded(this@FluxGetApplication)
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                if (_currentActivity?.get() === activity) _currentActivity = null
            }
        })
    }

    fun applyNightMode() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs[AppearancePrefs.THEME]
        AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                "light" -> AppCompatDelegate.MODE_NIGHT_NO
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}
