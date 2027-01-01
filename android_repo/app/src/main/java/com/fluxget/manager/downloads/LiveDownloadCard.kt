package com.fluxget.manager.downloads

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fluxget.manager.R
import com.fluxget.manager.util.formatFileSize
import com.fluxget.manager.util.ignoreErrors
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

internal object LiveDownloadCard {

    const val NOTIFICATION_ID = 9002
    const val LIVE_GROUP_KEY = "com.fluxget.manager.downloads.LIVE"

    private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"
    private const val PREF_SELECTED_ID = "live_card_selected_id"
    private const val PREF_DISMISSED = "live_card_dismissed"
    private const val PREF_LAST_APP_OPEN_MS = "live_card_last_app_open_ms"
    private const val UNIQUE_IDLE_WORK = "live_card_idle_dismiss"

    private const val IDLE_AUTO_DISMISS_MS = 5L * 60L * 1000L
    private const val ITEM_THROTTLE_MS = 1000L
    private const val GLOBAL_WINDOW_MS = 1000L
    private const val GLOBAL_POSTS_PER_WINDOW = 4
    private const val INDETERMINATE_CYCLE_MS = 2400L

    private const val TITLE_MAX_SINGLE = 22
    private const val TITLE_MAX_MULTI = 18
    private const val INVISIBLE_ACTION_LABEL = "\u200B"

    private const val REQ_OPEN_LIST = 90100
    private const val REQ_PREV = 90101
    private const val REQ_NEXT = 90102
    private const val REQ_DISMISS = 90103
    private const val REQ_NOOP = 90104
    private const val REQ_DISMISS_CURRENT = 90105

    // Opaque RGB colors required for Android 16 / ColorOS ProgressStyle segments (Cobalt Pulse).
    private val SEGMENT_ACTIVE_FILL = Color.rgb(0x25, 0x63, 0xEB)
    private val SEGMENT_PAUSED_FILL = Color.rgb(0x90, 0x90, 0x99)
    private val SEGMENT_TRACK = Color.rgb(0x34, 0x34, 0x3C)

    private val recentlyFinishedIds = ConcurrentHashMap.newKeySet<Int>()
    private val dismissedItemIds = ConcurrentHashMap.newKeySet<Int>()
    private val lastStatusById = ConcurrentHashMap<Int, DownloadStatus>()
    private val lastEventSeqById = ConcurrentHashMap<Int, Long>()
    private val eventSeq = AtomicLong(0L)
    private val lastItemPostAt = ConcurrentHashMap<Int, Long>()
    private val globalPosts = ArrayDeque<Long>()

    @Volatile
    private var statusTrackingSeeded = false

    private val artworkCache = ConcurrentHashMap<Int, Bitmap>()
    private val orbIconCache = ConcurrentHashMap<Boolean, Icon>()

    @Volatile
    private var cachedWhiteBadge: Bitmap? = null

    @Volatile
    private var cachedSelectedId: Int = -1

    @Volatile
    private var selectedLoaded = false

    @Volatile
    private var appInForeground = false

    fun isEnabled(context: Context): Boolean =
        DownloadAppearance.read(PreferenceManager.getDefaultSharedPreferences(context)).notifLiveUpdate

    fun shouldUsePromotedLiveUpdates(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && isEnabled(context)

    fun canUsePromotedLiveUpdates(context: Context): Boolean =
        shouldUsePromotedLiveUpdates(context)

    fun onAppOpened(context: Context) {
        val app = context.applicationContext
        appInForeground = true
        PreferenceManager.getDefaultSharedPreferences(app).edit()
            .putLong(PREF_LAST_APP_OPEN_MS, System.currentTimeMillis())
            .apply()
        runCatching { WorkManager.getInstance(app).cancelUniqueWork(UNIQUE_IDLE_WORK) }
    }

    fun onAppBackgrounded(context: Context) {
        val app = context.applicationContext
        appInForeground = false
        PreferenceManager.getDefaultSharedPreferences(app).edit()
            .putLong(PREF_LAST_APP_OPEN_MS, System.currentTimeMillis())
            .apply()
        scheduleIdleDismiss(app)
    }

    private fun scheduleIdleDismiss(context: Context) {
        runCatching {
            val request = OneTimeWorkRequestBuilder<LiveCardIdleWorker>()
                .setInitialDelay(IDLE_AUTO_DISMISS_MS, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_IDLE_WORK, ExistingWorkPolicy.REPLACE, request)
        }
    }

    fun autoDismissIfIdle(context: Context) {
        val app = context.applicationContext
        if (hasActiveDownload()) return
        dismiss(app)
    }

    fun focusItem(context: Context, id: Int) {
        val app = context.applicationContext
        recentlyFinishedIds.remove(id)
        dismissedItemIds.remove(id)
        lastEventSeqById[id] = eventSeq.incrementAndGet()
        saveSelectedId(app, id)
        setDismissed(app, false)
    }

    fun onDownloadStarted(context: Context, id: Int) {
        val app = context.applicationContext
        recentlyFinishedIds.remove(id)
        dismissedItemIds.remove(id)
        lastEventSeqById[id] = eventSeq.incrementAndGet()
        saveSelectedId(app, id)
        setDismissed(app, false)
    }

    fun markRecentlyFinished(context: Context, id: Int) {
        val app = context.applicationContext
        recentlyFinishedIds.add(id)
        dismissedItemIds.remove(id)
        lastEventSeqById[id] = eventSeq.incrementAndGet()
        saveSelectedId(app, id)
        setDismissed(app, false)
        refresh(app, force = true)
    }

    fun dismissCurrent(context: Context) {
        val app = context.applicationContext
        val items = eligibleItems()
        if (items.isEmpty()) {
            dismiss(app)
            return
        }
        val current = resolveSelectedItem(app, items)
        dismissedItemIds.add(current.id)
        recentlyFinishedIds.remove(current.id)
        val remaining = eligibleItems()
        if (remaining.isEmpty()) {
            dismiss(app)
            return
        }
        saveSelectedId(app, remaining.first().id)
        setDismissed(app, false)
        refresh(app, force = true)
    }

    fun dismiss(context: Context) {
        val app = context.applicationContext
        recentlyFinishedIds.clear()
        dismissedItemIds.clear()
        lastItemPostAt.clear()
        setDismissed(app, true)
        app.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    fun cycle(context: Context, delta: Int) {
        val app = context.applicationContext
        val items = eligibleItems()
        if (items.isEmpty()) {
            cancelAndReset(app)
            return
        }
        val current = resolveSelectedItem(app, items)
        val idx = items.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        val nextIdx = (idx + delta).mod(items.size)
        saveSelectedId(app, items[nextIdx].id)
        setDismissed(app, false)
        refresh(app, force = true)
    }

    fun buildForegroundNotification(context: Context, activeCount: Int): Notification {
        val app = context.applicationContext
        val items = eligibleItems()
        if (items.isNotEmpty()) {
            val current = resolveSelectedItem(app, items)
            val currentIndex = items.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
            val activeNow = items.count { it.status in DownloadStatus.ACTIVELY_WORKING }
            val appearance = DownloadAppearance.read(PreferenceManager.getDefaultSharedPreferences(app))
            return if (shouldUsePromotedLiveUpdates(app)) {
                buildPromotedNotification(
                    context = app,
                    item = current,
                    index = currentIndex,
                    totalCount = items.size,
                    activeCount = activeNow,
                    showProgress = appearance.notifProgress,
                    showSpeed = appearance.notifSpeed
                )
            } else {
                buildStandardShadeNotification(
                    context = app,
                    item = current,
                    index = currentIndex,
                    totalCount = items.size,
                    activeCount = activeNow,
                    showProgress = appearance.notifProgress,
                    showSpeed = appearance.notifSpeed
                )
            }
        }
        return DownloadNotificationHelper.buildSummaryNotification(app, activeCount)
    }

    fun refresh(context: Context, force: Boolean = false): Boolean {
        val app = context.applicationContext
        val nm = app.getSystemService(NotificationManager::class.java) ?: return false
        syncStatusTransitions(app)
        val items = eligibleItems()

        // Keep per-item progress notifications cleared so all active items live in the unified card.
        items.filter { it.status in DownloadStatus.NOT_FINISHED }.forEach { nm.cancel(it.id) }

        if (items.isEmpty()) {
            cancelAndReset(app)
            return true
        }

        val hasActive = items.any { it.status in DownloadStatus.ACTIVELY_WORKING }
        if (!hasActive && !appInForeground) {
            scheduleIdleDismiss(app)
        }

        if (isDismissed(app) && !force) {
            return true
        }
        if (force && hasActive) {
            setDismissed(app, false)
        }
        if (isDismissed(app)) {
            return true
        }

        val current = resolveSelectedItem(app, items)
        if (!force && !shouldPost(current.id)) {
            return true
        }
        recordPost(current.id, force)

        val currentIndex = items.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        val activeNow = items.count { it.status in DownloadStatus.ACTIVELY_WORKING }
        val appearance = DownloadAppearance.read(PreferenceManager.getDefaultSharedPreferences(app))
        val notification = if (shouldUsePromotedLiveUpdates(app)) {
            buildPromotedNotification(
                context = app,
                item = current,
                index = currentIndex,
                totalCount = items.size,
                activeCount = activeNow,
                showProgress = appearance.notifProgress,
                showSpeed = appearance.notifSpeed
            )
        } else {
            buildStandardShadeNotification(
                context = app,
                item = current,
                index = currentIndex,
                totalCount = items.size,
                activeCount = activeNow,
                showProgress = appearance.notifProgress,
                showSpeed = appearance.notifSpeed
            )
        }

        // Update in-place without cancel() so Android 16 keeps the Live Update anchored smoothly.
        nm.notify(NOTIFICATION_ID, notification)
        return true
    }

    private fun syncStatusTransitions(context: Context) {
        val all = FluxGetDownloadManager.downloadsFlow.value
        val existingIds = HashSet<Int>(all.size)
        var latestChangedId = -1
        for (item in all) {
            existingIds.add(item.id)
            val prev = lastStatusById.put(item.id, item.status)
            if (statusTrackingSeeded && prev != item.status) {
                val isInteresting = item.status in DownloadStatus.NOT_FINISHED ||
                    item.status == DownloadStatus.COMPLETE ||
                    item.status == DownloadStatus.FAILED
                if (isInteresting) {
                    lastEventSeqById[item.id] = eventSeq.incrementAndGet()
                    dismissedItemIds.remove(item.id)
                    latestChangedId = item.id
                }
            }
        }
        lastStatusById.keys.retainAll(existingIds)
        lastEventSeqById.keys.retainAll(existingIds)
        statusTrackingSeeded = true
        if (latestChangedId != -1) {
            saveSelectedId(context, latestChangedId)
            setDismissed(context, false)
        }
    }

    private fun shouldPost(itemId: Int): Boolean {
        val now = SystemClock.elapsedRealtime()
        val lastForItem = lastItemPostAt[itemId]
        if (lastForItem != null && now - lastForItem < ITEM_THROTTLE_MS) return false
        return synchronized(globalPosts) {
            while (globalPosts.isNotEmpty() && now - globalPosts.first() >= GLOBAL_WINDOW_MS) {
                globalPosts.removeFirst()
            }
            globalPosts.size < GLOBAL_POSTS_PER_WINDOW
        }
    }

    private fun recordPost(itemId: Int, force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        lastItemPostAt[itemId] = now
        synchronized(globalPosts) {
            while (globalPosts.isNotEmpty() && now - globalPosts.first() >= GLOBAL_WINDOW_MS) {
                globalPosts.removeFirst()
            }
            if (force || globalPosts.size < GLOBAL_POSTS_PER_WINDOW) {
                globalPosts.addLast(now)
            }
        }
    }

    private fun cancelAndReset(context: Context) {
        recentlyFinishedIds.clear()
        dismissedItemIds.clear()
        lastItemPostAt.clear()
        setDismissed(context, false)
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    private fun eligibleItems(): List<DownloadItem> {
        val all = FluxGetDownloadManager.downloadsFlow.value
        val existingIds = all.asSequence().map { it.id }.toHashSet()
        recentlyFinishedIds.retainAll(existingIds)
        dismissedItemIds.retainAll(existingIds)
        return all
            .filter {
                it.id !in dismissedItemIds &&
                    (it.status in DownloadStatus.NOT_FINISHED || it.id in recentlyFinishedIds)
            }
            .sortedWith(
                compareByDescending<DownloadItem> { lastEventSeqById[it.id] ?: 0L }
                    .thenByDescending { item ->
                        item.completedAt.takeIf { it > 0L }
                            ?: item.startedAt.takeIf { it > 0L }
                            ?: item.queueOrder
                    }
            )
    }

    private fun hasActiveDownload(): Boolean =
        FluxGetDownloadManager.downloadsFlow.value.any { it.status in DownloadStatus.ACTIVELY_WORKING }

    private fun resolveSelectedItem(context: Context, items: List<DownloadItem>): DownloadItem {
        val savedId = loadSelectedId(context)
        items.firstOrNull { it.id == savedId }?.let { return it }
        val fallback = items.firstOrNull { it.status in DownloadStatus.ACTIVELY_WORKING }
            ?: items.firstOrNull { it.status == DownloadStatus.QUEUED }
            ?: items.first()
        saveSelectedId(context, fallback.id)
        return fallback
    }

    private fun loadSelectedId(context: Context): Int {
        if (!selectedLoaded) {
            cachedSelectedId = PreferenceManager.getDefaultSharedPreferences(context)
                .getInt(PREF_SELECTED_ID, -1)
            selectedLoaded = true
        }
        return cachedSelectedId
    }

    private fun saveSelectedId(context: Context, id: Int) {
        cachedSelectedId = id
        selectedLoaded = true
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putInt(PREF_SELECTED_ID, id)
            .apply()
    }

    private fun isDismissed(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(PREF_DISMISSED, false)

    private fun setDismissed(context: Context, dismissed: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(PREF_DISMISSED, dismissed)
            .apply()
    }

    /**
     * Mode 1: Standard Shade custom RemoteViews notification with transparent root
     * sitting directly on Android's native notification surface (no nested card box).
     */
    private fun buildStandardShadeNotification(
        context: Context,
        item: DownloadItem,
        index: Int,
        totalCount: Int,
        activeCount: Int,
        showProgress: Boolean,
        showSpeed: Boolean
    ): Notification {
        val display = buildDisplayModel(context, item, showSpeed)
        val darkSurface = isNightMode(context)
        val openListPi = openDownloadsPendingIntent(context)
        val openItemPi = openItemPendingIntent(context, item)
        val dismissAllPi = liveActionPendingIntent(context, DownloadActionReceiver.ACTION_LIVE_DISMISS, REQ_DISMISS)
        val dismissCurrentPi = liveActionPendingIntent(context, DownloadActionReceiver.ACTION_LIVE_DISMISS_CURRENT, REQ_DISMISS_CURRENT)
        val prevPi = liveActionPendingIntent(context, DownloadActionReceiver.ACTION_LIVE_PREV, REQ_PREV)
        val nextPi = liveActionPendingIntent(context, DownloadActionReceiver.ACTION_LIVE_NEXT, REQ_NEXT)

        val retryPi = downloadActionPendingIntent(context, DownloadActionReceiver.ACTION_RETRY, item.id)
        val primaryPi = when {
            display.isComplete -> openItemPi
            display.isFailed -> retryPi
            !display.canToggle -> noopPendingIntent(context)
            display.showsPause -> downloadActionPendingIntent(context, DownloadActionReceiver.ACTION_PAUSE, item.id)
            else -> downloadActionPendingIntent(context, DownloadActionReceiver.ACTION_RESUME, item.id)
        }
        val primaryIcon = when {
            display.isComplete -> R.drawable.ic_island_open
            display.isFailed -> R.drawable.ic_island_retry
            display.showsPause -> R.drawable.ic_live_pause
            else -> R.drawable.ic_live_play
        }
        val primaryDesc = context.getString(
            when {
                display.isComplete -> R.string.action_open
                display.isFailed -> R.string.downloads_action_retry
                display.showsPause -> R.string.action_pause
                else -> R.string.action_resume
            }
        )
        val primaryAlpha = if (display.isComplete || display.isFailed || display.canToggle) 255 else 110
        val extBadge = extractFileExtension(item.filename)
        val hasMultiple = totalCount > 1
        val percentText = if (!display.indeterminate) "${display.progress}%" else ""
        val cleanSubtitle = if (percentText.isNotEmpty()) {
            display.shadeSubtitle
                .replace(" \u2022 $percentText", "")
                .replace("$percentText \u2022 ", "")
                .trim()
        } else {
            display.shadeSubtitle
        }

        val activeLabel = if (activeCount > 0) {
            context.resources.getQuantityString(R.plurals.downloads_pulse_active, activeCount, activeCount)
        } else ""
        val collapsedSubtitle = if (activeCount > 1 || (totalCount > 1 && activeCount > 0)) {
            if (cleanSubtitle.isNotEmpty()) "$cleanSubtitle \u2022 $activeLabel" else activeLabel
        } else {
            cleanSubtitle
        }

        val expanded = RemoteViews(context.packageName, R.layout.notification_download_island).apply {
            setViewVisibility(R.id.island_thumb, View.GONE)
            setViewVisibility(R.id.island_ext_badge, View.VISIBLE)
            setTextViewText(R.id.island_ext_badge, extBadge)
            setTextViewTextSize(R.id.island_ext_badge, TypedValue.COMPLEX_UNIT_SP, if (extBadge.length >= 4) 9.5f else 11f)
            setTextViewText(R.id.island_title, item.filename)
            setImageViewResource(R.id.island_status_badge, display.badgeRes)
            setTextViewText(R.id.island_subtitle, cleanSubtitle)

            if (percentText.isNotEmpty()) {
                setViewVisibility(R.id.island_percent, View.VISIBLE)
                setTextViewText(R.id.island_percent, percentText)
            } else {
                setViewVisibility(R.id.island_percent, View.GONE)
            }

            if (hasMultiple) {
                setViewVisibility(R.id.island_pager, View.VISIBLE)
                setTextViewText(R.id.island_counter, "${index + 1}/$totalCount")
                setOnClickPendingIntent(R.id.island_prev, prevPi)
                setOnClickPendingIntent(R.id.island_next, nextPi)
            } else {
                setViewVisibility(R.id.island_pager, View.GONE)
                setOnClickPendingIntent(R.id.island_prev, noopPendingIntent(context))
                setOnClickPendingIntent(R.id.island_next, noopPendingIntent(context))
            }

            if (activeLabel.isNotEmpty()) {
                setViewVisibility(R.id.island_active_count, View.VISIBLE)
                setTextViewText(R.id.island_active_count, activeLabel)
            } else {
                setViewVisibility(R.id.island_active_count, View.GONE)
            }

            if (showProgress) {
                setViewVisibility(R.id.island_progress_section, View.VISIBLE)
                setImageViewBitmap(
                    R.id.island_progress_bar,
                    renderGlowingProgressBitmap(
                        widthPx = 640,
                        heightPx = 32,
                        trackHeight = 6.5f,
                        padX = 14f,
                        beamLength = 96f,
                        outerGlowRadius = 15f,
                        dotRadius = 4.6f,
                        drawStreak = true,
                        progress = display.progress,
                        indeterminate = display.indeterminate,
                        state = display.barState,
                        darkSurface = darkSurface
                    )
                )
                setTextViewText(R.id.island_progress_left, display.leftLabel)
                setTextViewText(R.id.island_progress_right, display.rightLabel)
            } else {
                setViewVisibility(R.id.island_progress_section, View.GONE)
            }

            setImageViewResource(R.id.island_primary_icon, primaryIcon)
            setInt(R.id.island_primary_icon, "setImageAlpha", primaryAlpha)
            setTextViewText(R.id.island_primary_label, primaryDesc)
            setContentDescription(R.id.island_primary, primaryDesc)
            setOnClickPendingIntent(R.id.island_primary, primaryPi)
            setOnClickPendingIntent(R.id.island_dismiss, dismissCurrentPi)
        }

        val collapsed = RemoteViews(context.packageName, R.layout.notification_download_island_collapsed).apply {
            setViewVisibility(R.id.island_thumb, View.GONE)
            setViewVisibility(R.id.island_ext_badge, View.VISIBLE)
            setTextViewText(R.id.island_ext_badge, extBadge)
            setTextViewTextSize(R.id.island_ext_badge, TypedValue.COMPLEX_UNIT_SP, if (extBadge.length >= 4) 9f else 10.5f)
            setTextViewText(R.id.island_title, item.filename)
            setTextViewText(R.id.island_subtitle, collapsedSubtitle)

            if (percentText.isNotEmpty()) {
                setViewVisibility(R.id.island_percent, View.VISIBLE)
                setTextViewText(R.id.island_percent, percentText)
            } else {
                setViewVisibility(R.id.island_percent, View.GONE)
            }

            if (showProgress) {
                setViewVisibility(R.id.island_progress_bar, View.VISIBLE)
                setImageViewBitmap(
                    R.id.island_progress_bar,
                    renderGlowingProgressBitmap(
                        widthPx = 480,
                        heightPx = 22,
                        trackHeight = 5f,
                        padX = 10f,
                        beamLength = 64f,
                        outerGlowRadius = 10f,
                        dotRadius = 3.4f,
                        drawStreak = false,
                        progress = display.progress,
                        indeterminate = display.indeterminate,
                        state = display.barState,
                        darkSurface = darkSurface
                    )
                )
            } else {
                setViewVisibility(R.id.island_progress_bar, View.GONE)
            }

            setImageViewResource(R.id.island_primary, primaryIcon)
            setInt(R.id.island_primary, "setImageAlpha", primaryAlpha)
            setContentDescription(R.id.island_primary, primaryDesc)
            setOnClickPendingIntent(R.id.island_primary, primaryPi)
        }

        return NotificationCompat.Builder(context, FluxGetDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setColor(Color.rgb(0x25, 0x63, 0xEB))
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .setGroup(LIVE_GROUP_KEY)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(if (display.isComplete) openItemPi else openListPi)
            .setDeleteIntent(dismissAllPi)
            .build()
    }

    /**
     * Mode 2: Android 16+ (API 36+) native Promoted Live Update using Notification.ProgressStyle.
     */
    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun buildPromotedNotification(
        context: Context,
        item: DownloadItem,
        index: Int,
        totalCount: Int,
        activeCount: Int,
        showProgress: Boolean,
        showSpeed: Boolean
    ): Notification {
        val display = buildDisplayModel(context, item, showSpeed)
        val openListPi = openDownloadsPendingIntent(context)
        val openItemPi = openItemPendingIntent(context, item)
        val retryPi = downloadActionPendingIntent(context, DownloadActionReceiver.ACTION_RETRY, item.id)
        val dismissPi = liveActionPendingIntent(context, DownloadActionReceiver.ACTION_LIVE_DISMISS, REQ_DISMISS)
        val nextPi = liveActionPendingIntent(context, DownloadActionReceiver.ACTION_LIVE_NEXT, REQ_NEXT)

        val baseTitle = truncateTitle(
            item.filename,
            maxChars = if (totalCount > 1) TITLE_MAX_MULTI else TITLE_MAX_SINGLE
        )
        val title = if (totalCount > 1) "$baseTitle \u2022 ${index + 1}/$totalCount" else baseTitle
        val promotedSubtitle = if (activeCount > 1 || (totalCount > 1 && activeCount > 0)) {
            val activeLabel = context.resources.getQuantityString(R.plurals.downloads_pulse_active, activeCount, activeCount)
            "${display.liveSubtitle} \u2022 $activeLabel"
        } else {
            display.liveSubtitle
        }

        val fillColor = when (display.barState) {
            BarState.PAUSED -> SEGMENT_PAUSED_FILL
            BarState.ACTIVE, BarState.COMPLETED -> SEGMENT_ACTIVE_FILL
        }

        val builder = Notification.Builder(context, FluxGetDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_badge_cutout)
            .setLargeIcon(fileArtworkBitmap(context, categoryIconRes(item)))
            .setColor(Color.rgb(0x25, 0x63, 0xEB))
            .setContentTitle(title)
            .setContentText(promotedSubtitle)
            .setGroup(LIVE_GROUP_KEY)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setContentIntent(if (display.isComplete) openItemPi else openListPi)
            .setDeleteIntent(dismissPi)

        builder.extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        ignoreErrors { builder.setRequestPromotedOngoing(true) }

        if (!display.indeterminate) {
            builder.setShortCriticalText("${display.progress}%")
        }

        if (showProgress) {
            val style = Notification.ProgressStyle().apply {
                setProgress(display.progress.coerceIn(0, 100))
                setProgressIndeterminate(display.indeterminate)
                setStyledByProgress(false)
                if (!display.indeterminate) {
                    val filled = display.progress.coerceIn(0, 100)
                    val remaining = 100 - filled
                    val segments = buildList {
                        if (filled > 0) add(Notification.ProgressStyle.Segment(filled).setColor(fillColor))
                        if (remaining > 0) add(Notification.ProgressStyle.Segment(remaining).setColor(SEGMENT_TRACK))
                    }
                    if (segments.isNotEmpty()) setProgressSegments(segments)
                }
                setProgressTrackerIcon(trackerOrbIcon(active = display.barState != BarState.PAUSED))
            }
            builder.setStyle(style)
        } else {
            builder.setStyle(Notification.BigTextStyle().bigText(display.liveSubtitle))
        }

        // Use a real invisible zero-width character so ColorOS/Android 16 renders icon-only buttons cleanly.
        fun makeIconAction(iconRes: Int, pi: PendingIntent): Notification.Action =
            Notification.Action.Builder(
                Icon.createWithResource(context, iconRes),
                INVISIBLE_ACTION_LABEL,
                pi
            ).build()

        val primaryAction = when {
            display.isComplete -> makeIconAction(R.drawable.ic_island_open, openItemPi)
            display.isFailed -> makeIconAction(R.drawable.ic_island_retry, retryPi)
            display.showsPause -> makeIconAction(
                android.R.drawable.ic_media_pause,
                if (display.canToggle) {
                    downloadActionPendingIntent(context, DownloadActionReceiver.ACTION_PAUSE, item.id)
                } else {
                    noopPendingIntent(context)
                }
            )
            else -> makeIconAction(
                android.R.drawable.ic_media_play,
                if (display.canToggle) {
                    downloadActionPendingIntent(context, DownloadActionReceiver.ACTION_RESUME, item.id)
                } else {
                    noopPendingIntent(context)
                }
            )
        }

        val nextAction = if (totalCount > 1) {
            makeIconAction(R.drawable.ic_live_next, nextPi)
        } else {
            makeIconAction(R.drawable.ic_live_next_disabled, noopPendingIntent(context))
        }
        val dismissAction = makeIconAction(R.drawable.ic_live_close, dismissPi)

        // Always emit exact 3 icon-only slots: Smart Primary | Next (dimmed if single) | Dismiss (X).
        builder.addAction(primaryAction)
        builder.addAction(nextAction)
        builder.addAction(dismissAction)

        return builder.build()
    }

    /**
     * Cached 96x96 white circular badge with the black FluxGet mark at 0.82 scale
     * for Complete / Failed push notifications.
     */
    fun whiteBadgeBitmap(context: Context): Bitmap {
        cachedWhiteBadge?.let { return it }
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        ContextCompat.getDrawable(context, R.drawable.ic_island_logo_black)?.mutate()?.let { drawable ->
            val iconSize = (size * 0.82f).toInt()
            val inset = (size - iconSize) / 2
            drawable.setBounds(inset, inset, inset + iconSize, inset + iconSize)
            drawable.draw(canvas)
        }
        cachedWhiteBadge = bitmap
        return bitmap
    }

    private fun fileArtworkBitmap(context: Context, iconRes: Int): Bitmap {
        artworkCache[iconRes]?.let { return it }
        val size = 128
        val radius = size * 0.22f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(1f, 1f, size - 1f, size - 1f)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x29, 0x29, 0x31)
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.rgb(0x46, 0x46, 0x4E)
        }
        canvas.drawRoundRect(rect, radius, radius, strokePaint)

        ContextCompat.getDrawable(context, iconRes)?.mutate()?.let { drawable ->
            drawable.setTint(Color.WHITE)
            val pad = (size * 0.28f).toInt()
            drawable.setBounds(pad, pad, size - pad, size - pad)
            drawable.draw(canvas)
        }

        artworkCache[iconRes] = bitmap
        return bitmap
    }

    private fun trackerOrbIcon(active: Boolean): Icon {
        orbIconCache[active]?.let { return it }
        val size = 34
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val c = size / 2f

        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                c, c, c,
                intArrayOf(
                    if (active) Color.argb(0xB8, 0xFF, 0xFF, 0xFF) else Color.argb(0x55, 0xD4, 0xDC, 0xE6),
                    if (active) Color.argb(0x42, 0xFF, 0xFF, 0xFF) else Color.argb(0x1C, 0xD4, 0xDC, 0xE6),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(c, c, c, haloPaint)

        val coreRadius = if (active) size * 0.21f else size * 0.17f
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (active) Color.WHITE else Color.rgb(0xD4, 0xDC, 0xE6)
        }
        canvas.drawCircle(c, c, coreRadius, corePaint)

        return Icon.createWithBitmap(bitmap).also { orbIconCache[active] = it }
    }

    private enum class BarState { ACTIVE, PAUSED, COMPLETED }

    private fun renderGlowingProgressBitmap(
        widthPx: Int,
        heightPx: Int,
        trackHeight: Float,
        padX: Float,
        beamLength: Float,
        outerGlowRadius: Float,
        dotRadius: Float,
        drawStreak: Boolean,
        progress: Int,
        indeterminate: Boolean,
        state: BarState,
        darkSurface: Boolean
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cy = heightPx / 2f
        val trackHalf = trackHeight / 2f
        val trackStart = padX
        val trackEnd = widthPx - padX
        val usableW = (trackEnd - trackStart).coerceAtLeast(1f)

        val (fgR, fgG, fgB) = when {
            darkSurface && state == BarState.COMPLETED -> Triple(0x4E, 0xDE, 0xA3)
            darkSurface && state == BarState.PAUSED -> Triple(0x90, 0x90, 0x99)
            darkSurface -> Triple(0xB4, 0xC5, 0xFF)
            state == BarState.COMPLETED -> Triple(0x00, 0x6C, 0x49)
            state == BarState.PAUSED -> Triple(0x73, 0x76, 0x86)
            else -> Triple(0x25, 0x63, 0xEB)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Flat Cobalt Pulse track
        paint.color = if (darkSurface) Color.rgb(0x34, 0x34, 0x3C) else Color.rgb(0xD3, 0xE4, 0xFE)
        canvas.drawRoundRect(
            RectF(trackStart, cy - trackHalf, trackEnd, cy + trackHalf),
            trackHalf, trackHalf, paint
        )

        if (indeterminate) {
            val phase = (SystemClock.elapsedRealtime() % INDETERMINATE_CYCLE_MS) / INDETERMINATE_CYCLE_MS.toFloat()
            val segW = usableW * 0.28f
            val segStart = trackStart + (usableW - segW) * phase
            val segEnd = segStart + segW
            val center = (segStart + segEnd) / 2f
            paint.shader = LinearGradient(
                segStart, cy, segEnd, cy,
                intArrayOf(
                    Color.argb(0x00, fgR, fgG, fgB),
                    Color.argb(if (darkSurface) 0xEE else 0xD0, fgR, fgG, fgB),
                    Color.argb(0x00, fgR, fgG, fgB)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(
                RectF(segStart, cy - trackHalf, segEnd, cy + trackHalf),
                trackHalf, trackHalf, paint
            )
            paint.shader = RadialGradient(
                center, cy, outerGlowRadius,
                intArrayOf(
                    Color.argb(if (darkSurface) 0xCC else 0x88, fgR, fgG, fgB),
                    Color.argb(if (darkSurface) 0x44 else 0x28, fgR, fgG, fgB),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(center, cy, outerGlowRadius, paint)
            return bitmap
        }

        val fraction = progress.coerceIn(0, 100) / 100f
        val tipX = trackStart + usableW * fraction
        val fillLength = tipX - trackStart

        // Determinate filled pill
        val fillAlpha = when (state) {
            BarState.ACTIVE -> 0xEB
            BarState.PAUSED -> 0xA8
            BarState.COMPLETED -> 0xFF
        }
        if (fillLength > 0.5f) {
            paint.color = Color.argb(fillAlpha, fgR, fgG, fgB)
            canvas.drawRoundRect(
                RectF(trackStart, cy - trackHalf, tipX.coerceAtLeast(trackStart + trackHeight), cy + trackHalf),
                trackHalf, trackHalf, paint
            )
        }

        // Feathered beam behind tip when active/completed and long enough
        if (state != BarState.PAUSED && fillLength > 24f) {
            val beamStart = (tipX - beamLength).coerceAtLeast(trackStart)
            val beamHalf = (trackHeight * 1.45f) / 2f
            paint.shader = LinearGradient(
                beamStart, cy, tipX, cy,
                intArrayOf(
                    Color.argb(0x00, fgR, fgG, fgB),
                    Color.argb(0x98, fgR, fgG, fgB),
                    Color.argb(0xFF, fgR, fgG, fgB)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(
                RectF(beamStart, cy - beamHalf, tipX, cy + beamHalf),
                beamHalf, beamHalf, paint
            )
            paint.shader = null
        }

        // Radial tip flare aura
        val (innerAlpha, midAlpha) = when (state) {
            BarState.ACTIVE -> if (darkSurface) 0xF2 to 0x70 else 0xB8 to 0x44
            BarState.PAUSED -> 0x6E to 0x22
            BarState.COMPLETED -> 0xA8 to 0x42
        }
        paint.shader = RadialGradient(
            tipX, cy, outerGlowRadius,
            intArrayOf(
                Color.argb(innerAlpha, fgR, fgG, fgB),
                Color.argb(midAlpha, fgR, fgG, fgB),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(tipX, cy, outerGlowRadius, paint)
        paint.shader = null

        // Subtle horizontal oval streak on expanded non-paused bar
        if (drawStreak && state != BarState.PAUSED) {
            paint.shader = LinearGradient(
                tipX - 36f, cy, tipX + 21.6f, cy,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(if (darkSurface) 0x90 else 0x55, fgR, fgG, fgB),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawOval(RectF(tipX - 36f, cy - 5f, tipX + 21.6f, cy + 5f), paint)
            paint.shader = null
        }

        // Solid core dot
        paint.color = Color.argb(if (state == BarState.PAUSED) 0xDC else 0xFF, fgR, fgG, fgB)
        canvas.drawCircle(tipX, cy, dotRadius, paint)

        return bitmap
    }

    private class DisplayModel(
        val badgeRes: Int,
        val shadeSubtitle: String,
        val liveSubtitle: String,
        val leftLabel: String,
        val rightLabel: String,
        val progress: Int,
        val indeterminate: Boolean,
        val barState: BarState,
        val showsPause: Boolean,
        val canToggle: Boolean,
        val isComplete: Boolean,
        val isFailed: Boolean
    )

    private fun buildDisplayModel(context: Context, item: DownloadItem, showSpeed: Boolean): DisplayModel {
        val pct = item.progressPercent
        val downloadedStr = if (item.bytesDownloaded > 0L) formatFileSize(item.bytesDownloaded) else "0 B"
        val totalStr = if (item.totalBytes > 0L) formatFileSize(item.totalBytes) else "\u2014"

        val badgeRes: Int
        val statusLabel: String
        val extraParts = mutableListOf<String>()
        var progress = pct.coerceIn(0, 100)
        var indeterminate = pct < 0
        var barState = BarState.PAUSED
        var showsPause = false
        var canToggle = true
        var isComplete = false
        var isFailed = false
        var rightLabel = if (!indeterminate && item.totalBytes <= 0L) "100%" else totalStr
        var leftLabel = if (!indeterminate && item.totalBytes <= 0L) "$progress%" else downloadedStr

        when (item.status) {
            DownloadStatus.COMPLETE -> {
                badgeRes = R.drawable.ic_island_done
                statusLabel = context.getString(R.string.download_status_complete_label)
                progress = 100
                indeterminate = false
                barState = BarState.COMPLETED
                canToggle = false
                isComplete = true
                leftLabel = "100%"
                rightLabel = if (item.totalBytes > 0L) totalStr else downloadedStr
            }
            DownloadStatus.FAILED -> {
                badgeRes = R.drawable.ic_island_error
                statusLabel = context.getString(R.string.download_status_failed_label)
                progress = pct.coerceIn(0, 100)
                indeterminate = false
                barState = BarState.PAUSED
                canToggle = false
                isFailed = true
                if (pct > 0) extraParts.add("$pct%")
            }
            DownloadStatus.CONNECTING -> {
                badgeRes = R.drawable.ic_island_dot_processing
                statusLabel = context.getString(R.string.download_status_connecting)
                progress = 0
                indeterminate = true
                barState = BarState.ACTIVE
                showsPause = true
            }
            DownloadStatus.RETRYING -> {
                badgeRes = R.drawable.ic_island_dot_waiting
                statusLabel = if (item.retryDelaySec > 0) {
                    context.getString(R.string.download_status_retrying_in, item.retryDelaySec)
                } else {
                    context.getString(R.string.download_status_retrying)
                }
                progress = 0
                indeterminate = true
                barState = BarState.PAUSED
                showsPause = true
            }
            DownloadStatus.ALLOCATING -> {
                badgeRes = R.drawable.ic_island_dot_processing
                statusLabel = context.getString(R.string.download_status_allocating, item.allocationProgress)
                progress = item.allocationProgress.coerceIn(0, 100)
                indeterminate = item.allocationProgress <= 0
                barState = BarState.ACTIVE
                canToggle = false
            }
            DownloadStatus.DECRYPTING -> {
                val totalSeg = item.segmentsTotal.coerceAtLeast(1)
                badgeRes = R.drawable.ic_island_dot_processing
                statusLabel = context.getString(R.string.download_status_decrypting)
                progress = (item.segmentsCompleted * 100 / totalSeg).coerceIn(0, 100)
                indeterminate = false
                extraParts.add("$progress%")
                barState = BarState.ACTIVE
                canToggle = false
            }
            DownloadStatus.MUXING -> {
                badgeRes = R.drawable.ic_island_dot_processing
                statusLabel = muxStatusLabel(context, item)
                val fraction = muxProgressFraction(item)
                indeterminate = fraction == null
                progress = ((fraction ?: 0f) * 100f).toInt().coerceIn(0, 100)
                if (!indeterminate) extraParts.add("$progress%")
                barState = BarState.ACTIVE
                canToggle = false
            }
            DownloadStatus.CONVERTING -> {
                badgeRes = R.drawable.ic_island_dot_processing
                statusLabel = context.getString(R.string.download_status_converting, item.muxProgress)
                progress = item.muxProgress.coerceIn(0, 100)
                indeterminate = item.muxProgress <= 0
                barState = BarState.ACTIVE
                canToggle = false
            }
            DownloadStatus.COPYING_TEMP -> {
                badgeRes = R.drawable.ic_island_dot_processing
                statusLabel = context.getString(R.string.download_status_copying_temp, item.copyProgress)
                progress = item.copyProgress.coerceIn(0, 100)
                indeterminate = item.copyProgress <= 0
                barState = BarState.ACTIVE
                canToggle = false
            }
            DownloadStatus.DELETING_TEMP -> {
                badgeRes = R.drawable.ic_island_dot_processing
                statusLabel = context.getString(R.string.download_status_deleting_temp)
                progress = 0
                indeterminate = true
                barState = BarState.ACTIVE
                canToggle = false
            }
            DownloadStatus.QUEUED -> {
                badgeRes = R.drawable.ic_island_dot_waiting
                statusLabel = context.getString(R.string.download_status_queued)
                if (pct >= 0) extraParts.add("$pct%")
                indeterminate = false
                barState = BarState.PAUSED
                showsPause = true
            }
            DownloadStatus.PAUSED -> {
                when (item.wait) {
                    DownloadWait.UNMETERED -> {
                        badgeRes = R.drawable.ic_island_dot_waiting
                        statusLabel = context.getString(R.string.download_notification_waiting_unmetered)
                        showsPause = true
                    }
                    DownloadWait.NETWORK -> {
                        badgeRes = R.drawable.ic_island_dot_waiting
                        statusLabel = context.getString(R.string.download_notification_waiting_network)
                        showsPause = true
                    }
                    DownloadWait.SCHEDULE -> {
                        badgeRes = R.drawable.ic_island_dot_waiting
                        statusLabel = context.getString(R.string.download_notification_waiting_schedule)
                        showsPause = true
                    }
                    DownloadWait.CUSTOM_SCHEDULE -> {
                        badgeRes = R.drawable.ic_island_dot_waiting
                        statusLabel = context.getString(
                            R.string.download_notification_waiting_custom_schedule,
                            formatScheduledDateTime(context, item.scheduledStartAtMillis)
                        )
                        showsPause = true
                    }
                    DownloadWait.NONE, DownloadWait.SYSTEM -> {
                        badgeRes = R.drawable.ic_island_dot_paused
                        statusLabel = context.getString(R.string.download_notification_paused)
                        showsPause = false
                    }
                }
                if (pct >= 0) extraParts.add("$pct%")
                indeterminate = false
                barState = BarState.PAUSED
            }
            else -> {
                badgeRes = R.drawable.ic_island_dot_active
                statusLabel = context.getString(R.string.download_status_downloading_label)
                if (pct >= 0) extraParts.add("$pct%")
                if (showSpeed) {
                    val speed = item.speedBytesPerSec
                    if (speed > 0L) {
                        val eta = DownloadEta.secondsLeft(item)
                        val speedStr = if (eta == null) {
                            context.getString(R.string.download_speed_only, formatFileSize(speed))
                        } else {
                            rightLabel = formatEta(context, eta)
                            context.getString(R.string.download_speed_only, formatFileSize(speed))
                        }
                        extraParts.add(speedStr)
                    }
                }
                barState = BarState.ACTIVE
                showsPause = true
                canToggle = item.resumable
            }
        }

        val shadeSubtitle = buildString {
            append(statusLabel)
            extraParts.forEach { part ->
                append(" \u2022 ")
                append(part)
            }
        }

        val liveSubtitle = buildString {
            append(statusLabel)
            when (item.status) {
                DownloadStatus.COMPLETE -> {
                    val size = if (item.totalBytes > 0L) totalStr else if (item.bytesDownloaded > 0L) downloadedStr else null
                    if (size != null) {
                        append(" \u2022 ")
                        append(size)
                    }
                }
                DownloadStatus.PAUSED -> {
                    if (pct >= 0) {
                        append(" \u2022 ")
                        append("$pct%")
                    }
                    val size = if (item.totalBytes > 0L) totalStr else if (item.bytesDownloaded > 0L) downloadedStr else null
                    if (size != null) {
                        append(" \u2022 ")
                        append(size)
                    }
                }
                else -> {
                    extraParts.forEach { part ->
                        append(" \u2022 ")
                        append(part)
                    }
                }
            }
        }

        return DisplayModel(
            badgeRes = badgeRes,
            shadeSubtitle = shadeSubtitle,
            liveSubtitle = liveSubtitle,
            leftLabel = leftLabel,
            rightLabel = rightLabel,
            progress = progress,
            indeterminate = indeterminate,
            barState = barState,
            showsPause = showsPause,
            canToggle = canToggle,
            isComplete = isComplete,
            isFailed = isFailed
        )
    }

    private fun categoryIconRes(item: DownloadItem): Int {
        if (item.isTorrent) return R.drawable.ic_island_torrent
        if (item.isYtDlp) {
            return if (item.ytdlp?.isAudioOnly == true) R.drawable.ic_island_audio else R.drawable.ic_island_video
        }
        return categoryIconRes(item.filename)
    }

    private fun categoryIconRes(filename: String): Int {
        val ext = filename.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "iso", "img", "dmg", "vhd", "vhdx", "vmdk", "cue", "bin" -> R.drawable.ic_island_disc
            "apk", "apks", "apkm", "xapk", "apkz", "aab" -> R.drawable.ic_island_apk
            "pdf" -> R.drawable.ic_island_pdf
            "xls", "xlsx", "xlsm", "ods", "csv", "tsv", "numbers" -> R.drawable.ic_island_sheet
            "ppt", "pptx", "pptm", "odp", "key" -> R.drawable.ic_island_slides
            "epub", "mobi", "azw", "azw3", "azw4", "fb2", "djvu", "cbz", "cbr" -> R.drawable.ic_island_book
            "srt", "vtt", "ass", "sub", "ssa", "sbv", "smi" -> R.drawable.ic_island_subtitle
            "kt", "kts", "java", "py", "js", "mjs", "jsx", "tsx",
            "c", "cpp", "cc", "h", "hpp", "cs", "go", "rs", "rb",
            "php", "swift", "sh", "ps1", "lua", "sql", "yaml", "yml",
            "toml", "ini", "cfg", "conf", "gradle", "json", "xml",
            "html", "htm", "css", "scss", "less", "vue", "dart", "tex" -> R.drawable.ic_island_code
            "ttf", "otf", "woff", "woff2", "eot" -> R.drawable.ic_island_font
            "psd", "ai", "xd", "sketch", "fig", "indd", "eps", "odg" -> R.drawable.ic_island_design
            "db", "sqlite", "sqlite3", "mdb", "accdb", "dbf" -> R.drawable.ic_island_db
            "pem", "crt", "cer", "pfx", "p12", "der", "csr", "gpg", "pgp", "asc" -> R.drawable.ic_island_lock
            "ics", "ical", "vcs", "vcf" -> R.drawable.ic_island_event
            "torrent" -> R.drawable.ic_island_torrent
            else -> when (DownloadCategories.categoryForFilename(filename)) {
                DownloadCategories.CATEGORY_VIDEOS -> R.drawable.ic_island_video
                DownloadCategories.CATEGORY_AUDIO -> R.drawable.ic_island_audio
                DownloadCategories.CATEGORY_IMAGES -> R.drawable.ic_island_image
                DownloadCategories.CATEGORY_DOCUMENTS -> R.drawable.ic_island_doc
                DownloadCategories.CATEGORY_ARCHIVES -> R.drawable.ic_island_archive
                DownloadCategories.CATEGORY_APPS -> R.drawable.ic_island_app
                else -> R.drawable.ic_island_file
            }
        }
    }

    private fun isNightMode(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun truncateTitle(filename: String, maxChars: Int): String =
        truncateDownloadTitle(filename, maxChars)

    private fun openDownloadsPendingIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            REQ_OPEN_LIST,
            Intent(context, DownloadsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun openItemPendingIntent(context: Context, item: DownloadItem): PendingIntent {
        val intent = if (item.status == DownloadStatus.COMPLETE && (item.file != null || item.contentUri != null)) {
            Intent(context, DownloadsActivity::class.java).apply {
                action = "com.fluxget.manager.downloads.OPEN"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                putExtra(DownloadsActivity.EXTRA_OPEN_ID, item.id)
            }
        } else {
            Intent(context, DownloadsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        return PendingIntent.getActivity(
            context,
            item.id xor 0x30000000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun liveActionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, DownloadActionReceiver::class.java).apply { this.action = action },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun downloadActionPendingIntent(context: Context, action: String, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id xor when (action) {
                DownloadActionReceiver.ACTION_PAUSE -> 0x10000000
                DownloadActionReceiver.ACTION_RETRY -> 0x50000000
                else -> 0x20000000
            },
            Intent(context, DownloadActionReceiver::class.java).apply {
                this.action = action
                putExtra(DownloadActionReceiver.EXTRA_ID, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun noopPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQ_NOOP,
            Intent(context, DownloadActionReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

class LiveCardIdleWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        FluxGetDownloadManager.init(applicationContext).join()
        LiveDownloadCard.autoDismissIfIdle(applicationContext)
        return Result.success()
    }
}
