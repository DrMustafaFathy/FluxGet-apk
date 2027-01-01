package com.fluxget.manager.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.ListenableWorker.Result
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fluxget.manager.settings.downloads.DownloadSettingsKeys
import com.fluxget.manager.util.ignoreErrors
import java.util.Calendar
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import com.fluxget.manager.util.get

internal object DownloadScheduleMonitor {

    private const val UNIQUE_WORK_NAME = "download_schedule_check"
    private const val LOW_BATTERY_THRESHOLD_PCT = 15

    private val batteryRegistered = AtomicBoolean(false)
    @Volatile
    private var lastAllowedState: Boolean? = null

    fun isEnabled(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs[DownloadSettingsKeys.SCHEDULE_ENABLED]
    }

    fun isPauseLowBattery(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs[DownloadSettingsKeys.SCHEDULE_PAUSE_LOW_BATTERY]
    }

    private fun windowMinutes(context: Context): Pair<Int, Int> {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val start = prefs[DownloadSettingsKeys.SCHEDULE_START_MINUTES]
        val end = prefs[DownloadSettingsKeys.SCHEDULE_END_MINUTES]
        return start to end
    }

    private fun isTimeWindowOpen(context: Context): Boolean {
        if (!isEnabled(context)) return true
        val (start, end) = windowMinutes(context)
        if (start == end) return true
        val now = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
        return if (start < end) now in start until end else now >= start || now < end
    }

    private fun readBatteryState(context: Context): Pair<Boolean, Int> {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return true to 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            plugged != 0
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        return charging to pct
    }

    fun isBatteryConditionMet(context: Context): Boolean {
        if (!isPauseLowBattery(context)) return true
        val (charging, pct) = readBatteryState(context)
        return charging || pct >= LOW_BATTERY_THRESHOLD_PCT
    }

    fun isWithinWindow(context: Context): Boolean =
        isTimeWindowOpen(context) && isBatteryConditionMet(context)

    fun registerBatteryReceiver(context: Context) {
        if (!batteryRegistered.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (!isPauseLowBattery(appCtx)) {
                    lastAllowedState = null
                    return
                }
                val allowedNow = isWithinWindow(appCtx)
                if (lastAllowedState == null || lastAllowedState != allowedNow) {
                    lastAllowedState = allowedNow
                    reconcile(appCtx)
                }
            }
        }
        ignoreErrors {
            ContextCompat.registerReceiver(appCtx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }

    private fun millisUntilNextBoundary(context: Context): Long {
        val (start, end) = windowMinutes(context)
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val boundary = if (isTimeWindowOpen(context)) end else start
        var deltaMinutes = boundary - nowMinutes
        if (deltaMinutes <= 0) deltaMinutes += 24 * 60
        val secondsIntoMinute = cal.get(Calendar.SECOND)
        return (deltaMinutes * 60_000L - secondsIntoMinute * 1000L).coerceAtLeast(1_000L)
    }

    fun scheduleNextCheck(context: Context) {
        val workManager = WorkManager.getInstance(context)
        if (!isEnabled(context)) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val (start, end) = windowMinutes(context)
        if (start == end) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val request = OneTimeWorkRequestBuilder<DownloadScheduleWorker>()
            .setInitialDelay(millisUntilNextBoundary(context), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun reconcile(context: Context) {
        val allowed = isWithinWindow(context)
        lastAllowedState = allowed
        if (allowed) {
            DownloadLifecycle.resumeWaiting(context, DownloadWait.SCHEDULE)
            FluxGetDownloadManager.tryDequeueNext(context)
        } else {
            FluxGetDownloadManager.downloadsFlow.value
                .filter { it.status in DownloadStatus.RUNNING_OR_QUEUED && it.scheduledStartAtMillis == 0L }
                .forEach { DownloadLifecycle.pause(context, it.id, DownloadWait.SCHEDULE) }
        }
        scheduleNextCheck(context)
    }

    fun onScheduleChanged(context: Context) {
        reconcile(context)
    }
}

class DownloadScheduleWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        ignoreErrors { setForeground(foregroundInfo()) }
        FluxGetDownloadManager.init(applicationContext).join()
        DownloadScheduleMonitor.reconcile(applicationContext)
        return Result.success()
    }

    private fun foregroundInfo(): ForegroundInfo {
        FluxGetDownloadManager.createNotificationChannel(applicationContext)
        val notification = LiveDownloadCard.buildForegroundNotification(applicationContext, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(
                DownloadForegroundService.FOREGROUND_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(DownloadForegroundService.FOREGROUND_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(DownloadForegroundService.FOREGROUND_ID, notification)
        }
    }
}
