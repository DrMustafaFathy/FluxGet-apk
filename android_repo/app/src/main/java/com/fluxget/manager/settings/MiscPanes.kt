package com.fluxget.manager.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fluxget.manager.R
import com.fluxget.manager.downloads.ytdlp.YtDlpEngineUpdateDialog
import com.fluxget.manager.settings.about.AboutScreen
import com.fluxget.manager.update.UpdateChecker
import com.fluxget.manager.util.ignoreErrors

@Composable
fun AboutPane(activity: SettingsActivity) {
    val versionInfo = remember { aboutVersionInfoText(activity) }
    val webViewInfo = remember { aboutWebViewInfoText(activity) }
    var ytDlpDialogOpen by remember { mutableStateOf(false) }

    if (ytDlpDialogOpen) {
        YtDlpEngineUpdateDialog(onDismiss = { ytDlpDialogOpen = false })
    }

    AboutScreen(
        versionInfo = versionInfo,
        webViewInfo = webViewInfo,
        onCheckAppUpdatesClick = { UpdateChecker.check(activity, isBeta = false, silent = false) },
        onCheckYtDlpUpdatesClick = { ytDlpDialogOpen = true },
        onLinkClick = { url -> aboutOpenLink(activity, url) }
    )
}

private fun aboutVersionInfoText(context: Context): String {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
    return context.getString(R.string.about_version_info, packageInfo.versionName, arch)
}

private fun aboutWebViewInfoText(context: Context): String {
    val webViewPackage = WebView.getCurrentWebViewPackage() ?: return context.getString(R.string.about_webview_unavailable)
    val appName = webViewPackage.applicationInfo?.let { context.packageManager.getApplicationLabel(it).toString() } ?: webViewPackage.packageName
    val version = webViewPackage.versionName ?: context.getString(R.string.about_webview_unavailable)
    return context.getString(R.string.about_webview_info, appName, webViewPackage.packageName, version)
}

private fun aboutOpenLink(context: Context, url: String) {
    val intent = if (url.startsWith("mailto:")) {
        Intent(Intent.ACTION_SENDTO, Uri.parse(url)).apply { putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name)) }
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }
    ignoreErrors { context.startActivity(intent) }
}
