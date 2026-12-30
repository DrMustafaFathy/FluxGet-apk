package com.fluxget.manager.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class DownloadActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PAUSE        = "com.fluxget.manager.DOWNLOAD_PAUSE"
        const val ACTION_RESUME       = "com.fluxget.manager.DOWNLOAD_RESUME"
        const val ACTION_RETRY        = "com.fluxget.manager.DOWNLOAD_RETRY"
        const val ACTION_CANCEL       = "com.fluxget.manager.DOWNLOAD_CANCEL"
        const val ACTION_DISMISS      = "com.fluxget.manager.DOWNLOAD_DISMISS"
        const val ACTION_LIVE_PREV            = "com.fluxget.manager.LIVE_PREV"
        const val ACTION_LIVE_NEXT            = "com.fluxget.manager.LIVE_NEXT"
        const val ACTION_LIVE_DISMISS         = "com.fluxget.manager.LIVE_DISMISS"
        const val ACTION_LIVE_DISMISS_CURRENT = "com.fluxget.manager.LIVE_DISMISS_CURRENT"
        const val EXTRA_ID = "download_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext
        if (action == ACTION_LIVE_DISMISS) {
            LiveDownloadCard.dismiss(appContext)
            return
        }
        if (action == ACTION_LIVE_DISMISS_CURRENT) {
            val pendingResult = goAsync()
            FluxGetDownloadManager.init(appContext).invokeOnCompletion {
                try {
                    LiveDownloadCard.dismissCurrent(appContext)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        if (action == ACTION_LIVE_PREV || action == ACTION_LIVE_NEXT) {
            val delta = if (action == ACTION_LIVE_NEXT) 1 else -1
            val pendingResult = goAsync()
            FluxGetDownloadManager.init(appContext).invokeOnCompletion {
                try {
                    LiveDownloadCard.cycle(appContext, delta)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        val id = intent.getIntExtra(EXTRA_ID, -1)
        if (id == -1) return
        if (action == ACTION_DISMISS) {
            DownloadNotificationHelper.dismissProgressNotification(appContext, id)
            return
        }
        val pendingResult = goAsync()
        FluxGetDownloadManager.init(appContext).invokeOnCompletion {
            try {
                when (action) {
                    ACTION_PAUSE  -> {
                        FluxGetDownloadManager.pauseByUser(appContext, id)
                        LiveDownloadCard.refresh(appContext, force = true)
                    }
                    ACTION_RESUME -> {
                        DownloadNotificationHelper.clearDismissed(id)
                        LiveDownloadCard.focusItem(appContext, id)
                        FluxGetDownloadManager.resume(appContext, id)
                        LiveDownloadCard.refresh(appContext, force = true)
                    }
                    ACTION_RETRY -> {
                        DownloadNotificationHelper.clearDismissed(id)
                        LiveDownloadCard.focusItem(appContext, id)
                        FluxGetDownloadManager.retryFailed(appContext, id)
                        LiveDownloadCard.refresh(appContext, force = true)
                    }
                    ACTION_CANCEL -> {
                        FluxGetDownloadManager.cancel(appContext, id)
                        LiveDownloadCard.refresh(appContext, force = true)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
