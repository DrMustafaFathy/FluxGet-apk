package com.fluxget.manager.customtab

import android.Manifest
import android.os.Build
import android.webkit.JavascriptInterface
import android.widget.Toast
import com.fluxget.manager.R
import com.fluxget.manager.browser.delegates.blobDownloadScript
import com.fluxget.manager.browser.delegates.downloadBase64Blob
import com.fluxget.manager.browser.delegates.handsOffToExternalDownloadManager
import com.fluxget.manager.browser.delegates.mountLinkDownloadDialog
import com.fluxget.manager.browser.delegates.showDownloadAddedSnackbar
import com.fluxget.manager.browser.delegates.showDownloadStartedSnackbar
import com.fluxget.manager.browser.webview.FluxGetWebView
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.downloads.DownloadFilenameResolver
import com.fluxget.manager.downloads.DownloadRequestSubmission
import com.fluxget.manager.profiles.WebProfiles

private class CustomTabBlobBridge(private val activity: CustomTabActivity) {

    @JavascriptInterface
    fun receiveBlob(base64: String, filename: String, mimeType: String) {
        activity.downloadBase64Blob(base64, filename, mimeType)
    }

    @JavascriptInterface
    fun onError(error: String) {
        activity.runOnUiThread {
            Toast.makeText(activity, R.string.download_response_failed, Toast.LENGTH_SHORT).show()
        }
    }
}

internal fun CustomTabActivity.bindDownloads(view: FluxGetWebView) {
    view.addJavascriptInterface(CustomTabBlobBridge(this), "BlobDownloadBridge")
    view.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
        val filename = DownloadFilenameResolver.resolve(url, contentDisposition, mimeType)
        if (url.startsWith("blob:")) {
            view.evaluateJavascript(blobDownloadScript(url, filename, mimeType), null)
            return@setDownloadListener
        }
        val referer = view.url.orEmpty()
        val cookies = WebProfiles.cookieFor(WebProfiles.profileOf(view), url)
        requestDownload(url, filename, userAgent, referer, cookies)
    }
}

private fun CustomTabActivity.requestDownload(url: String, filename: String, userAgent: String, referer: String, cookies: String) {
    if (isFinishing || isDestroyed) return
    if (handsOffToExternalDownloadManager(url, filename, userAgent, referer, cookies)) return
    mountLinkDownloadDialog(url, filename, userAgent, referer, cookies, forceQuick = false) { submission, dismiss, _ ->
        enqueueWithStorageAccess {
            dismiss()
            enqueueDownload(url, userAgent, referer, cookies, submission)
        }
    }
}

private fun CustomTabActivity.enqueueWithStorageAccess(start: () -> Unit) {
    if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P || isSystemPermissionGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
        start()
        return
    }
    requestSystemPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) { granted -> if (granted) start() }
}

private fun CustomTabActivity.enqueueDownload(
    url: String,
    userAgent: String,
    referer: String,
    cookies: String,
    submission: DownloadRequestSubmission
) {
    FluxGetDownloadManager.enqueue(
        this, url, submission.filename, userAgent, referer, cookies,
        submission.retryEnabled, submission.unmeteredOnly, submission.splitParts, submission.multithreadingParts,
        submission.speedLimitBytesPerSec, submission.locationMode, submission.customLocationUri,
        if (submission.startPaused) 0L else submission.scheduledStartAtMillis,
        submission.categorizeEnabled, referer, submission.startPaused
    )
    if (submission.startPaused) showDownloadAddedSnackbar(submission.filename)
    else showDownloadStartedSnackbar(submission.filename, submission.locationMode, submission.customLocationUri)
}
