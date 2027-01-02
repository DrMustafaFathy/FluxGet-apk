package com.fluxget.manager.downloads

import com.fluxget.manager.R

import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.fluxget.manager.base.FluxGetActivity
import com.fluxget.manager.settings.downloads.DownloadSettingsKeys
import com.fluxget.manager.ui.FluxGetSnackbarHost
import com.fluxget.manager.ui.ConfirmDialogHostActivity
import com.fluxget.manager.ui.OverlayHostActivity
import com.fluxget.manager.ui.SnackbarHostActivity
import com.fluxget.manager.ui.rememberMaxContentWidth
import com.fluxget.manager.ui.showFluxGetSnackbar
import com.fluxget.manager.ui.theme.FluxGetComposeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.app.Activity
import android.content.Context
import android.webkit.WebSettings
import com.fluxget.manager.profiles.ActiveProfile
import com.fluxget.manager.settings.SettingsActivity
import com.fluxget.manager.ui.listscreen.ConfirmDialogConfig
import com.fluxget.manager.ui.listscreen.ConfirmDialogHost
import com.fluxget.manager.util.get
import com.fluxget.manager.util.copyToClipboard
import com.fluxget.manager.browser.refreshlink.RefreshLinkTarget
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.downloads.torrent.TorrentLinkParser
import com.fluxget.manager.downloads.torrent.TorrentPreviewDialog
import com.fluxget.manager.downloads.torrent.TorrentPreviewRequest
import com.fluxget.manager.downloads.ytdlp.YtDlpQualityPickerDialog
import com.fluxget.manager.downloads.ytdlp.YtFbUrlMatcher
import com.fluxget.manager.mediacapture.BackgroundCaptureProgressDialog
import com.fluxget.manager.mediacapture.BackgroundSocialCaptureSession
import com.fluxget.manager.mediacapture.MediaCaptureDialog
import com.fluxget.manager.mediacapture.MediaCaptureStore
import com.fluxget.manager.mediacapture.PageMediaIdentity
import com.fluxget.manager.mediacapture.enqueueCapturedMediaFromDownloads
import com.fluxget.manager.setup.SetupActivity

private val CLIPBOARD_LINK_REGEX = Regex("https?://[^\\s<>\"']+", RegexOption.IGNORE_CASE)

open class DownloadsActivity :FluxGetActivity(), OverlayHostActivity, SnackbarHostActivity, ConfirmDialogHostActivity {

    protected open val isDownloadReceiver: Boolean get() = false

    override var overlayContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    override val snackbarHostState = SnackbarHostState()

    override var confirmDialogConfig: ConfirmDialogConfig?
        get() = uiState.confirmDialogConfig
        set(value) { uiState.confirmDialogConfig = value }

    private var activeBackgroundCapture: BackgroundSocialCaptureSession? = null

    companion object {
        const val EXTRA_OPEN_ID = "open_download_id"
        const val EXTRA_YTDLP_URL = "ytdlp_url"
        const val EXTRA_YTDLP_COOKIES = "ytdlp_cookies"
        const val EXTRA_YTDLP_USER_AGENT = "ytdlp_user_agent"
        const val EXTRA_YTDLP_REFERER = "ytdlp_referer"
        const val EXTRA_TORRENT_URI = "torrent_uri"
        const val EXTRA_TORRENT_CONTENT_URI = "torrent_content_uri"

        fun openTorrentPreview(
            context: Context,
            sourceUri: String,
            contentUri: String? = null
        ) {
            context.startActivity(
                Intent(context, DownloadsActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    putExtra(EXTRA_TORRENT_URI, sourceUri)
                    if (!contentUri.isNullOrBlank()) putExtra(EXTRA_TORRENT_CONTENT_URI, contentUri)
                }
            )
        }

        fun open(context: Context) {
            context.startActivity(
                Intent(context, DownloadsActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                }
            )
        }

        fun openYtDlpPicker(
            context: Context,
            url: String,
            cookies: String = "",
            userAgent: String = "",
            referer: String = ""
        ) {
            context.startActivity(
                Intent(context, DownloadsActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    putExtra(EXTRA_YTDLP_URL, url)
                    putExtra(EXTRA_YTDLP_COOKIES, cookies)
                    putExtra(EXTRA_YTDLP_USER_AGENT, userAgent)
                    putExtra(EXTRA_YTDLP_REFERER, referer)
                }
            )
        }
    }

    internal lateinit var uiState: DownloadsUiState

    internal var lastRefreshMs = 0L
    internal fun refresh() {}

    private var backPressedOnce = false
    private val backPressHandler = Handler(Looper.getMainLooper())

    internal var manualFolderPickerCallback: ((Uri) -> Unit)? = null
    internal val manualFolderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@registerForActivityResult
            manualFolderPickerCallback?.invoke(uri)
        }
        manualFolderPickerCallback = null
    }

    private var pendingApkItem: DownloadItem? = null
    private val installPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val item = pendingApkItem ?: return@registerForActivityResult
        pendingApkItem = null
        if (packageManager.canRequestPackageInstalls()) launchApkInstall(item)
    }

    fun launchManualFolderPicker(onPicked: (Uri) -> Unit) {
        manualFolderPickerCallback = { uri ->
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            onPicked(uri)
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        manualFolderPickerLauncher.launch(intent)
    }

    private fun submitManualDownload(submission: ManualDownloadSubmission, onDismiss: () -> Unit, onRename: () -> Unit) {
        val ua = submission.userAgent.ifBlank { WebSettings.getDefaultUserAgent(this) }
        performManualDownload(
            submission = submission,
            userAgent = ua,
            onDismiss = {
                if (isDownloadReceiver) {
                    Toast.makeText(
                        this,
                        getString(if (submission.startPaused) R.string.download_added_paused else R.string.toast_downloading, submission.filename),
                        Toast.LENGTH_SHORT
                    ).show()
                    onDismiss()
                    finish()
                    return@performManualDownload
                }
                showFluxGetSnackbar(
                    message = getString(
                        if (submission.startPaused) R.string.download_added_paused else R.string.toast_downloading,
                        submission.filename
                    ),
                    actionLabel = getString(R.string.download_started_view_action),
                    timeoutMs = 2500L,
                    onAction = { DownloadsActivity.open(this) }
                )
                onDismiss()
            },
            onRename = onRename
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        if (!isDownloadReceiver && !prefs.getBoolean("setup_complete", false)) {
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
            return
        }
        uiState = DownloadsUiState()
        uiState.libraryViewMode = LibraryViewModeStore.load(prefs)
        DownloadAppearance.read(prefs).let {
            uiState.appearance = it
            uiState.sortKey = it.sortKey
            uiState.sortOrder = it.sortOrder
        }
        handleOpenIntent(intent)
        handleDownloaderIntent(intent)

        if (isDownloadReceiver) {
            setContent {
                FluxGetComposeTheme {
                    Box {
                        if (uiState.manualDownloadDialogOpen) {
                            androidx.compose.runtime.key(uiState.manualDownloadPrefillUrl, uiState.manualDownloadSession) {
                                DownloadManualDialog(
                                    prefillUrl = uiState.manualDownloadPrefillUrl,
                                    session = uiState.manualDownloadSession,
                                    onDismiss = { finish() },
                                    onSubmit = { submission, onDismiss, onRename -> submitManualDownload(submission, onDismiss, onRename) }
                                )
                            }
                        }
                        uiState.ytDlpPickerRequest?.let { req ->
                            YtDlpQualityPickerDialog(
                                url = req.url,
                                cookies = null,
                                userAgent = req.userAgent,
                                referer = req.referer,
                                useBrowserCookies = false,
                                onOpenInBrowser = {
                                    uiState.ytDlpPickerRequest = null
                                    startActivity(
                                        Intent(this@DownloadsActivity, MainActivity::class.java)
                                            .setAction(Intent.ACTION_VIEW)
                                            .setData(Uri.parse(req.url))
                                            .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                                    )
                                    finish()
                                },
                                onDismiss = {
                                    uiState.ytDlpPickerRequest = null
                                    finish()
                                },
                                onSelect = { info, option ->
                                    uiState.ytDlpPickerRequest = null
                                    val unmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY]
                                    val proceed: (Boolean) -> Unit = { effectiveUnmetered ->
                                        val item = FluxGetDownloadManager.enqueueYtDlp(
                                            context = this@DownloadsActivity,
                                            info = info,
                                            option = option,
                                            cookies = "",
                                            userAgent = req.userAgent,
                                            referer = req.referer,
                                            unmeteredOnlyOverride = effectiveUnmetered
                                        )
                                        if (item != null) {
                                            Toast.makeText(
                                                this@DownloadsActivity,
                                                getString(R.string.mediagrab_started_toast, item.filename),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        finish()
                                    }
                                    if (!DownloadDestinationGate.confirmMeteredIfNeeded(
                                            context = this@DownloadsActivity,
                                            unmeteredOnly = unmeteredOnly,
                                            onCancel = { finish() },
                                            onProceed = proceed
                                        )
                                    ) {
                                        proceed(unmeteredOnly)
                                    }
                                }
                            )
                        }
                        uiState.torrentPreviewRequest?.let { req ->
                            TorrentPreviewDialog(
                                request = req,
                                onDismiss = {
                                    uiState.torrentPreviewRequest = null
                                    finish()
                                },
                                onStartDownload = { meta, selectedIndices, sequentialDownload ->
                                    uiState.torrentPreviewRequest = null
                                    val unmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY]
                                    val proceed: (Boolean) -> Unit = { effectiveUnmetered ->
                                        val item = FluxGetDownloadManager.enqueueTorrent(
                                            context = this@DownloadsActivity,
                                            metadata = meta,
                                            selectedIndices = selectedIndices,
                                            sourceUri = req.sourceUri,
                                            unmeteredOnlyOverride = effectiveUnmetered,
                                            sequentialDownload = sequentialDownload
                                        )
                                        if (item != null) {
                                            Toast.makeText(
                                                this@DownloadsActivity,
                                                getString(R.string.torrent_started_toast, item.filename),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        finish()
                                    }
                                    if (!DownloadDestinationGate.confirmMeteredIfNeeded(
                                            context = this@DownloadsActivity,
                                            unmeteredOnly = unmeteredOnly,
                                            onCancel = { finish() },
                                            onProceed = proceed
                                        )
                                    ) {
                                        proceed(unmeteredOnly)
                                    }
                                }
                            )
                        }
                        ConfirmDialogHost(uiState.confirmDialogConfig) { uiState.confirmDialogConfig = null }
                        uiState.conflictDialogRequest?.let { req ->
                            DownloadConflictDialog(req) { uiState.conflictDialogRequest = null }
                        }
                        BackgroundCaptureOverlays(finishOnClose = true)
                        overlayContent?.invoke()
                    }
                }
            }
            return
        }

        setContent {
            FluxGetComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this)
                val everyItem by FluxGetDownloadManager.downloadsFlow.collectAsState()
                val activeProfileId = remember { ActiveProfile.id(this@DownloadsActivity) }
                val allItems = remember(everyItem) { everyItem.filter { it.isIncognito || it.profileId == activeProfileId } }

                LaunchedEffect(allItems) {
                    val keepScreenOnEnabled = prefs[DownloadSettingsKeys.KEEP_SCREEN_ON]
                    val hasPendingDownloads = allItems.any { it.status in DownloadStatus.NOT_FINISHED }
                    if (keepScreenOnEnabled && hasPendingDownloads) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                var tick by remember { mutableStateOf(0L) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(1000)
                        tick++
                    }
                }

                Box {
                    CompositionLocalProvider(LocalDownloadAppearance provides uiState.appearance) {
                    DownloadsScreen(
                        state = uiState,
                        allItems = allItems,
                        tick = tick,
                        maxContentWidth = maxContentWidth,
                        onExit = { finish() },
                        onOpenItem = { item -> handleOpenItem(item) },
                        onDownloadSettingsClick = {
                            startActivity(Intent(this@DownloadsActivity, SettingsActivity::class.java))
                        },
                        onPause = { id -> FluxGetDownloadManager.pauseByUser(this@DownloadsActivity, id) },
                        onResume = { id -> confirmResumeOnMeteredIfNeeded(id) },
                        onResumeAll = { confirmResumeAllOnMeteredIfNeeded(allItems) },
                        onRetry = { id -> FluxGetDownloadManager.retryFailed(this@DownloadsActivity, id) },
                        itemActions = DownloadItemActions(
                            onOpen = { item -> handleOpenItem(item) },
                            onShare = { item -> shareFile(item) },
                            onOpenFolder = { item -> openFolder(item) },
                            onRename = { item -> uiState.renameItem = item },
                            onRedownload = { item -> redownload(item) },
                            onRedownloadOptions = { item -> showRedownloadDialog(item) },
                            onChangeSettings = { item -> uiState.changeSettingsItem = item },
                            onUpdateLink = { item -> uiState.updateLinkItem = item },
                            onUpdateLinkInBrowser = { item -> openBrowserForRefreshLink(item) },
                            onRemove = { item -> uiState.deleteConfirmItems = listOf(item) },
                            onCopyLink = { item -> copyDownloadLink(item) },
                            onCopyFilename = { item -> copyFileName(item) },
                            onCopyPath = { item -> copyFilePath(item) },
                            onProperties = { item -> uiState.propertiesItem = item },
                            onSelectTorrentFiles = { item -> uiState.torrentFilesItem = item },
                            onExtractZip = { item -> extractZip(item) }
                        ),
                        onAddClick = { uiState.manualDownloadDialogOpen = true },
                        onDeleteSelectedClick = { items -> uiState.deleteConfirmItems = items },
                        onDeleteConfirmed = { items, deleteFromStorage -> executeDelete(items, deleteFromStorage) },
                        onMultiRedownload = { items -> multiRedownload(items); uiState.exitSelectionMode() },
                        onMultiCopyLink = { items -> copyToClipboard("", items.joinToString("\n") { it.url }, getString(R.string.download_menu_link_copied)) },
                        onMultiCopyFilename = { items -> copyToClipboard("", items.joinToString("\n") { it.filename }, getString(R.string.download_menu_filename_copied)) },
                        onMultiCopyPath = { items -> copyToClipboard("", items.joinToString("\n") { pathFor(it) }, getString(R.string.download_menu_path_copied)) },
                        onSubmitManualDownload = { submission, onDismiss, onRename -> submitManualDownload(submission, onDismiss, onRename) },
                        onOpenBrowser = { openBrowser() }
                    )
                    }
                    uiState.ytDlpPickerRequest?.let { req ->
                        YtDlpQualityPickerDialog(
                            url = req.url,
                            cookies = null,
                            userAgent = req.userAgent,
                            referer = req.referer,
                            useBrowserCookies = false,
                            onOpenInBrowser = {
                                uiState.ytDlpPickerRequest = null
                                startActivity(
                                    Intent(this@DownloadsActivity, MainActivity::class.java)
                                        .setAction(Intent.ACTION_VIEW)
                                        .setData(Uri.parse(req.url))
                                        .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                                )
                            },
                            onDismiss = { uiState.ytDlpPickerRequest = null },
                            onSelect = { info, option ->
                                uiState.ytDlpPickerRequest = null
                                val unmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY]
                                val proceed: (Boolean) -> Unit = { effectiveUnmetered ->
                                    val item = FluxGetDownloadManager.enqueueYtDlp(
                                        context = this@DownloadsActivity,
                                        info = info,
                                        option = option,
                                        cookies = "",
                                        userAgent = req.userAgent,
                                        referer = req.referer,
                                        unmeteredOnlyOverride = effectiveUnmetered
                                    )
                                    if (item != null) {
                                        showFluxGetSnackbar(
                                            message = getString(R.string.mediagrab_started_toast, item.filename)
                                        )
                                    }
                                }
                                if (!DownloadDestinationGate.confirmMeteredIfNeeded(
                                        context = this@DownloadsActivity,
                                        unmeteredOnly = unmeteredOnly,
                                        onProceed = proceed
                                    )
                                ) {
                                    proceed(unmeteredOnly)
                                }
                            }
                        )
                    }
                    uiState.torrentPreviewRequest?.let { req ->
                        TorrentPreviewDialog(
                            request = req,
                            onDismiss = { uiState.torrentPreviewRequest = null },
                            onStartDownload = { meta, selectedIndices, sequentialDownload ->
                                uiState.torrentPreviewRequest = null
                                val unmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY]
                                val proceed: (Boolean) -> Unit = { effectiveUnmetered ->
                                    val item = FluxGetDownloadManager.enqueueTorrent(
                                        context = this@DownloadsActivity,
                                        metadata = meta,
                                        selectedIndices = selectedIndices,
                                        sourceUri = req.sourceUri,
                                        unmeteredOnlyOverride = effectiveUnmetered,
                                        sequentialDownload = sequentialDownload
                                    )
                                    if (item != null) {
                                        showFluxGetSnackbar(
                                            message = getString(R.string.torrent_started_toast, item.filename)
                                        )
                                    }
                                }
                                if (!DownloadDestinationGate.confirmMeteredIfNeeded(
                                        context = this@DownloadsActivity,
                                        unmeteredOnly = unmeteredOnly,
                                        onProceed = proceed
                                    )
                                ) {
                                    proceed(unmeteredOnly)
                                }
                            }
                        )
                    }
                    ConfirmDialogHost(uiState.confirmDialogConfig) { uiState.confirmDialogConfig = null }
                    uiState.conflictDialogRequest?.let { req ->
                        DownloadConflictDialog(req) { uiState.conflictDialogRequest = null }
                    }
                    BackgroundCaptureOverlays(finishOnClose = false)
                    overlayContent?.invoke()
                    FluxGetSnackbarHost(hostState = snackbarHostState, bottomPadding = 92.dp)
                }
            }
        }
        setupBackPressedDispatcher()
    }

    private fun setupBackPressedDispatcher() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    uiState.isSearchMode -> {
                        uiState.isSearchMode = false
                        uiState.searchQuery = ""
                    }
                    uiState.isInSelectionMode -> uiState.exitSelectionMode()
                    else -> handleDoubleBackExit()
                }
            }
        })
    }

    private fun handleDoubleBackExit() {
        if (backPressedOnce) {
            backPressHandler.removeCallbacksAndMessages(null)
            if (isDownloadReceiver) {
                finish()
            } else {
                com.fluxget.manager.browser.BrowserHosts.cancelIdleRelease()
                finishAffinity()
            }
            return
        }
        backPressedOnce = true
        Toast.makeText(this, getString(R.string.exit_tap_again), Toast.LENGTH_SHORT).show()
        backPressHandler.postDelayed({ backPressedOnce = false }, 2000L)
    }

    override fun onDestroy() {
        backPressHandler.removeCallbacksAndMessages(null)
        activeBackgroundCapture?.cancel()
        activeBackgroundCapture = null
        if (::uiState.isInitialized) {
            uiState.backgroundCapture.readyTabId?.let { BackgroundSocialCaptureSession.releaseTabData(it) }
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenIntent(intent)
        handleDownloaderIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (!isDownloadReceiver) {
            com.fluxget.manager.browser.BrowserHosts.scheduleIdleRelease()
        }
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        uiState.libraryViewMode = LibraryViewModeStore.load(prefs)
        uiState.appearance = DownloadAppearance.read(prefs)
        FluxGetDownloadManager.resumeTimeoutPaused(this)
    }

    private fun pathFor(item: DownloadItem): String = when {
        item.file != null -> item.file.absolutePath
        item.contentUri != null -> {
            val uri = Uri.parse(item.contentUri)
            val seg = uri.lastPathSegment ?: item.contentUri
            when {
                seg.startsWith("primary:") -> "/storage/emulated/0/${seg.removePrefix("primary:")}"
                seg.contains(":") -> { val p = seg.split(":", limit = 2); "/storage/${p[0]}/${p[1]}" }
                else -> item.contentUri
            }
        }
        else -> item.filename
    }

    private fun executeDelete(toRemove: List<DownloadItem>, deleteFromStorage: Boolean) {
        val count = toRemove.size
        if (count == 0) return
        uiState.deleteProgress = DeleteProgress(0, count)
        lifecycleScope.launch {
            withContext(Dispatchers.Default) {
                toRemove.forEachIndexed { index, item ->
                    FluxGetDownloadManager.remove(this@DownloadsActivity, item.id, deleteFromStorage)
                    val done = index + 1
                    withContext(Dispatchers.Main) { uiState.deleteProgress = DeleteProgress(done, count) }
                }
            }
            uiState.deleteProgress = null
            uiState.exitSelectionMode()
            Toast.makeText(this@DownloadsActivity, getString(R.string.downloads_items_removed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openBrowser() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
        )
    }

    internal fun openUrlInBrowser(url: String) {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(url)
                addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
        )
    }

    internal fun startBackgroundSocialCapture(url: String) {
        activeBackgroundCapture?.cancel()
        uiState.backgroundCapture.readyTabId?.let { BackgroundSocialCaptureSession.releaseTabData(it) }
        uiState.backgroundCapture.readyTabId = null
        uiState.backgroundCapture.activeUrl = url
        activeBackgroundCapture = BackgroundSocialCaptureSession(
            activity = this,
            url = url,
            onReady = { tabId, pageUrl, pageTitle ->
                activeBackgroundCapture = null
                uiState.backgroundCapture.activeUrl = null
                uiState.backgroundCapture.readyPageUrl = pageUrl
                uiState.backgroundCapture.readyPageTitle = pageTitle
                uiState.backgroundCapture.readyTabId = tabId
            },
            onFallbackToBrowser = { targetUrl, reason ->
                activeBackgroundCapture = null
                uiState.backgroundCapture.activeUrl = null
                val msgRes = if (reason == BackgroundSocialCaptureSession.FallbackReason.LOGIN_OR_CAPTCHA) {
                    R.string.bg_capture_fallback_login
                } else {
                    R.string.bg_capture_fallback_timeout
                }
                Toast.makeText(this, getString(msgRes), Toast.LENGTH_SHORT).show()
                openUrlInBrowser(targetUrl)
                if (isDownloadReceiver) finish()
            },
            onCancelled = {
                activeBackgroundCapture = null
                uiState.backgroundCapture.activeUrl = null
                if (isDownloadReceiver) finish()
            }
        ).also { it.start() }
    }

    @Composable
    private fun BackgroundCaptureOverlays(finishOnClose: Boolean) {
        val bg = uiState.backgroundCapture
        bg.activeUrl?.let { url ->
            BackgroundCaptureProgressDialog(
                url = url,
                onOpenInBrowser = { activeBackgroundCapture?.openInBrowserNow() },
                onCancel = { activeBackgroundCapture?.cancel() }
            )
        }
        bg.readyTabId?.let { tabId ->
            val dismissCapture = {
                bg.readyTabId = null
                BackgroundSocialCaptureSession.releaseTabData(tabId)
                if (finishOnClose) finish()
            }
            MediaCaptureDialog(
                tabId = tabId,
                onDismiss = dismissCapture,
                onCopyLink = { text ->
                    copyToClipboard(
                        getString(R.string.media_capture_link_clip_label),
                        text,
                        getString(R.string.media_capture_link_copied)
                    )
                },
                onPreviewMediaStarted = {},
                onDownload = { media, audio, allItems, estimatedBytes, containerExtension ->
                    val activeTitle = MediaCaptureStore.activeContextFor(tabId)?.title
                    enqueueCapturedMediaFromDownloads(
                        activity = this,
                        media = media,
                        audio = audio,
                        allItems = allItems,
                        pageUrl = bg.readyPageUrl,
                        pageTitle = bg.readyPageTitle,
                        estimatedBytes = estimatedBytes,
                        containerExtension = containerExtension,
                        activeTitle = activeTitle,
                        onStarted = { filename ->
                            if (finishOnClose) {
                                Toast.makeText(this, getString(R.string.toast_downloading, filename), Toast.LENGTH_SHORT).show()
                            } else {
                                showFluxGetSnackbar(
                                    message = getString(R.string.toast_downloading, filename),
                                    actionLabel = getString(R.string.download_started_view_action),
                                    timeoutMs = 2500L,
                                    onAction = { DownloadsActivity.open(this) }
                                )
                            }
                            dismissCapture()
                        }
                    )
                },
                onDownloadSelected = { entries, allItems ->
                    val activeTitle = MediaCaptureStore.activeContextFor(tabId)?.title
                    var startedCount = 0
                    entries.forEachIndexed { index, entry ->
                        enqueueCapturedMediaFromDownloads(
                            activity = this,
                            media = entry.media,
                            audio = entry.audio,
                            allItems = allItems,
                            pageUrl = bg.readyPageUrl,
                            pageTitle = bg.readyPageTitle,
                            estimatedBytes = entry.estimatedBytes,
                            containerExtension = entry.containerExtension,
                            activeTitle = activeTitle,
                            onStarted = {
                                startedCount++
                                if (index == entries.lastIndex) {
                                    val msg = getString(R.string.media_capture_batch_started, startedCount)
                                    if (finishOnClose) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                                    else showFluxGetSnackbar(message = msg)
                                    dismissCapture()
                                }
                            }
                        )
                    }
                }
            )
        }
    }

    internal fun extractClipboardLink(rawText: String?): String? =
        rawText?.let { CLIPBOARD_LINK_REGEX.find(it)?.value?.trimEnd('.', ',', ';', ':', '!', '?') }

    internal fun clipboardText(): String? {
        val clip = getSystemService(ClipboardManager::class.java)?.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(this)?.toString()
    }

    private fun handleDownloaderIntent(intent: Intent?) {
        if (intent == null) return
        val explicitTorrentUri = intent.getStringExtra(EXTRA_TORRENT_URI)
        val explicitTorrentContentUri = intent.getStringExtra(EXTRA_TORRENT_CONTENT_URI)
        if (!explicitTorrentUri.isNullOrBlank() || !explicitTorrentContentUri.isNullOrBlank()) {
            uiState.torrentPreviewRequest = TorrentPreviewRequest(
                sourceUri = explicitTorrentUri.orEmpty(),
                contentUri = explicitTorrentContentUri
            )
            intent.removeExtra(EXTRA_TORRENT_URI)
            intent.removeExtra(EXTRA_TORRENT_CONTENT_URI)
            return
        }
        if (intent.action == Intent.ACTION_VIEW) {
            val dataUri = intent.data
            val dataStr = dataUri?.toString().orEmpty()
            val mime = intent.type?.lowercase().orEmpty()
            val scheme = dataUri?.scheme?.lowercase().orEmpty()
            if (TorrentLinkParser.isMagnetUri(dataStr)) {
                uiState.torrentPreviewRequest = TorrentPreviewRequest(sourceUri = dataStr)
                return
            }
            val isTorrentMime = mime == "application/x-bittorrent"
            val isTorrentPath = TorrentLinkParser.isTorrentUrl(dataStr) ||
                dataUri?.lastPathSegment?.lowercase()?.endsWith(".torrent") == true
            if (isTorrentMime || isTorrentPath) {
                val content = if (scheme == "content" || scheme == "file") dataStr else null
                uiState.torrentPreviewRequest = TorrentPreviewRequest(
                    sourceUri = dataStr,
                    contentUri = content
                )
                return
            }
        }
        if (intent.action == Intent.ACTION_SEND) {
            val sharedText = runCatching { intent.getStringExtra(Intent.EXTRA_TEXT) }.getOrNull()
            val sharedMagnet = TorrentLinkParser.extractMagnetUri(sharedText)
            if (sharedMagnet != null) {
                uiState.torrentPreviewRequest = TorrentPreviewRequest(sourceUri = sharedMagnet)
                return
            }
        }
        val explicitYtDlp = intent.getStringExtra(EXTRA_YTDLP_URL)
        if (!explicitYtDlp.isNullOrBlank()) {
            val fbTtUrl = PageMediaIdentity.extractFacebookOrTikTokUrl(explicitYtDlp)
            if (fbTtUrl != null) {
                intent.removeExtra(EXTRA_YTDLP_URL)
                startBackgroundSocialCapture(fbTtUrl)
                return
            }
            val matched = YtFbUrlMatcher.extractYouTube(explicitYtDlp)
            val resolvedUrl = matched?.url ?: explicitYtDlp
            val ua = intent.getStringExtra(EXTRA_YTDLP_USER_AGENT).orEmpty()
                .ifBlank { runCatching { WebSettings.getDefaultUserAgent(this) }.getOrNull().orEmpty() }
            val referer = intent.getStringExtra(EXTRA_YTDLP_REFERER).orEmpty().ifBlank { resolvedUrl }
            uiState.ytDlpPickerRequest = YtDlpPickerRequest(
                url = resolvedUrl,
                cookies = "",
                userAgent = ua,
                referer = referer
            )
            intent.removeExtra(EXTRA_YTDLP_URL)
            return
        }
        if (intent.action == Intent.ACTION_SEND) {
            val sharedText = runCatching { intent.getStringExtra(Intent.EXTRA_TEXT) }.getOrNull()
            val matchedYt = YtFbUrlMatcher.extractYouTube(sharedText)
            if (matchedYt != null) {
                val incoming = parseIncomingDownload(intent)
                val ua = incoming?.session?.userAgent.orEmpty()
                    .ifBlank { runCatching { WebSettings.getDefaultUserAgent(this) }.getOrNull().orEmpty() }
                val referer = incoming?.session?.referer.orEmpty().ifBlank { matchedYt.url }
                uiState.ytDlpPickerRequest = YtDlpPickerRequest(
                    url = matchedYt.url,
                    cookies = "",
                    userAgent = ua,
                    referer = referer
                )
                return
            }
            val fbTtUrl = PageMediaIdentity.extractFacebookOrTikTokUrl(sharedText)
            if (fbTtUrl != null) {
                startBackgroundSocialCapture(fbTtUrl)
                return
            }
        }
        val incoming = parseIncomingDownload(intent) ?: return
        val incomingMagnet = TorrentLinkParser.extractMagnetUri(incoming.url)
        if (incomingMagnet != null) {
            uiState.torrentPreviewRequest = TorrentPreviewRequest(sourceUri = incomingMagnet)
            return
        }
        if (TorrentLinkParser.isTorrentUrl(incoming.url)) {
            uiState.torrentPreviewRequest = TorrentPreviewRequest(sourceUri = incoming.url)
            return
        }
        val matchedIncomingYt = YtFbUrlMatcher.extractYouTube(incoming.url)
        if (matchedIncomingYt != null) {
            val ua = incoming.session?.userAgent.orEmpty()
                .ifBlank { runCatching { WebSettings.getDefaultUserAgent(this) }.getOrNull().orEmpty() }
            val referer = incoming.session?.referer.orEmpty().ifBlank { matchedIncomingYt.url }
            uiState.ytDlpPickerRequest = YtDlpPickerRequest(
                url = matchedIncomingYt.url,
                cookies = "",
                userAgent = ua,
                referer = referer
            )
            return
        }
        val incomingFbTtUrl = PageMediaIdentity.extractFacebookOrTikTokUrl(incoming.url)
        if (incomingFbTtUrl != null) {
            startBackgroundSocialCapture(incomingFbTtUrl)
            return
        }
        uiState.manualDownloadPrefillUrl = incoming.url
        uiState.manualDownloadSession = incoming.session
        uiState.manualDownloadDialogOpen = true
    }

    private fun handleOpenIntent(intent: Intent?) {
        val id = intent?.getIntExtra(EXTRA_OPEN_ID, -1) ?: return
        if (id == -1) return
        val item = FluxGetDownloadManager.findItem(id) ?: return
        handleOpenItem(item)
    }

    internal fun handleOpenItem(item: DownloadItem) {
        if (item.status != DownloadStatus.COMPLETE) return
        if (!fileStillExists(item)) {
            Toast.makeText(this, getString(R.string.download_file_missing), Toast.LENGTH_SHORT).show()
            return
        }
        if (item.isTorrent && item.file?.isDirectory == true) {
            openFolder(item)
            return
        }
        val ext = when {
            item.file != null -> item.file.extension.lowercase()
            item.contentUri != null -> item.filename.substringAfterLast('.').lowercase()
            else -> return
        }
        if (ext == "apk") handleApkOpen(item) else openFile(item)
    }

    private fun fileStillExists(item: DownloadItem): Boolean = when {
        item.file != null -> item.file.exists()
        item.contentUri != null -> runCatching {
            DocumentFile.fromSingleUri(this, Uri.parse(item.contentUri))?.exists() == true
        }.getOrDefault(false)
        else -> false
    }

    private fun handleApkOpen(item: DownloadItem) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.install_apk_dialog_title),
            message = getString(R.string.install_apk_dialog_message, item.filename),
            positiveLabel = getString(R.string.install_apk_dialog_confirm),
            onPositive = {
                if (packageManager.canRequestPackageInstalls()) launchApkInstall(item)
                else showInstallPermissionDialog(item)
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun showInstallPermissionDialog(item: DownloadItem) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.install_apk_permission_title),
            message = getString(R.string.install_apk_permission_message),
            positiveLabel = getString(R.string.action_open_settings),
            onPositive = {
                pendingApkItem = item
                installPermissionLauncher.launch(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                )
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun launchApkInstall(item: DownloadItem) {
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(this, "$packageName.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {}
    }

    private fun multiRedownload(items: List<DownloadItem>) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.redownload_multi_confirm_title, items.size),
            message = getString(R.string.redownload_multi_confirm_message),
            positiveLabel = getString(R.string.redownload_confirm_action),
            onPositive = {
                items.forEach { item ->
                    FluxGetDownloadManager.remove(this, item.id, true)
                    FluxGetDownloadManager.redownloadItem(this, item)
                }
                lastRefreshMs = 0L
                uiState.exitSelectionMode()
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun shareFile(item: DownloadItem) {
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(this, "$packageName.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        val ext = item.filename.substringAfterLast('.').lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, item.filename))
        } catch (_: Exception) {}
    }

    private fun openFolder(item: DownloadItem) {
        DownloadFolderOpener.open(this, item.file, item.contentUri)?.let(::showOpenFolderError)
    }

    private fun extractZip(item: DownloadItem) {
        showFluxGetSnackbar(message = getString(R.string.download_extract_zip_started, item.filename))
        lifecycleScope.launch {
            when (val result = DownloadZipExtractor.extract(this@DownloadsActivity, item)) {
                is DownloadZipExtractor.ExtractResult.Success -> {
                    showFluxGetSnackbar(
                        message = getString(R.string.download_extract_zip_done, result.fileCount, result.folderName),
                        actionLabel = getString(R.string.download_menu_open_folder),
                        onAction = {
                            DownloadFolderOpener.open(this@DownloadsActivity, result.targetFolder, null)?.let(::showOpenFolderError)
                        }
                    )
                }
                is DownloadZipExtractor.ExtractResult.Failure -> {
                    showFluxGetSnackbar(
                        message = getString(R.string.download_extract_zip_failed, result.reason)
                    )
                }
            }
        }
    }

    private fun showOpenFolderError(path: String) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.open_folder_error_title),
            message = getString(R.string.open_folder_error_message, path),
            positiveLabel = getString(R.string.action_ok)
        )
    }

    private fun confirmResumeOnMeteredIfNeeded(id: Int) {
        val item = FluxGetDownloadManager.downloadsFlow.value.find { it.id == id }
        if (item == null || item.status != DownloadStatus.PAUSED || !item.unmeteredOnly || !DownloadDestinationGate.isNetworkMetered(this)) {
            FluxGetDownloadManager.resume(this, id)
            return
        }
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.download_metered_warning_title),
            message = getString(R.string.download_metered_resume_warning_message),
            positiveLabel = getString(R.string.download_metered_resume_now),
            onPositive = {
                FluxGetDownloadManager.updateDownloadSettings(
                    context = this,
                    id = item.id,
                    retryEnabled = item.retryEnabled,
                    unmeteredOnly = false,
                    speedLimitBytesPerSec = item.speedLimitBytesPerSec
                )
                if (FluxGetDownloadManager.latestItem(item.id)?.status == DownloadStatus.PAUSED) {
                    FluxGetDownloadManager.resume(this, item.id)
                }
            },
            negativeLabel = getString(R.string.download_metered_wait_unmetered),
            onNegative = {
                FluxGetDownloadManager.resume(this, item.id)
            },
            neutralLabel = getString(R.string.action_cancel)
        )
    }

    private fun confirmResumeAllOnMeteredIfNeeded(items: List<DownloadItem>) {
        val paused = items.filter { it.status == DownloadStatus.PAUSED }
        if (paused.isEmpty()) return
        val unmeteredPaused = paused.filter { it.unmeteredOnly }
        if (unmeteredPaused.isEmpty() || !DownloadDestinationGate.isNetworkMetered(this)) {
            paused.forEach { FluxGetDownloadManager.resume(this, it.id) }
            return
        }
        val message = if (unmeteredPaused.size == 1) {
            getString(R.string.download_metered_resume_warning_message)
        } else {
            getString(R.string.download_metered_resume_all_warning_message, unmeteredPaused.size)
        }
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.download_metered_warning_title),
            message = message,
            positiveLabel = getString(R.string.download_metered_resume_now),
            onPositive = {
                unmeteredPaused.forEach { item ->
                    FluxGetDownloadManager.updateDownloadSettings(
                        context = this,
                        id = item.id,
                        retryEnabled = item.retryEnabled,
                        unmeteredOnly = false,
                        speedLimitBytesPerSec = item.speedLimitBytesPerSec
                    )
                }
                paused.forEach { item ->
                    if (FluxGetDownloadManager.latestItem(item.id)?.status == DownloadStatus.PAUSED) {
                        FluxGetDownloadManager.resume(this, item.id)
                    }
                }
            },
            negativeLabel = getString(R.string.download_metered_wait_unmetered),
            onNegative = {
                paused.forEach { FluxGetDownloadManager.resume(this, it.id) }
            },
            neutralLabel = getString(R.string.action_cancel)
        )
    }

    private fun redownload(item: DownloadItem) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.redownload_confirm_title),
            message = getString(R.string.redownload_confirm_message),
            positiveLabel = getString(R.string.redownload_confirm_action),
            onPositive = {
                FluxGetDownloadManager.remove(this, item.id, true)
                lastRefreshMs = 0L
                FluxGetDownloadManager.redownloadItem(this, item)
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun copyDownloadLink(item: DownloadItem) {
        copyToClipboard(getString(R.string.download_dialog_link_clip_label), item.mega?.link?.takeIf { it.isNotBlank() } ?: item.url, getString(R.string.download_menu_link_copied))
    }

    private fun copyFileName(item: DownloadItem) {
        copyToClipboard(getString(R.string.download_menu_copy_filename), item.filename, getString(R.string.download_menu_filename_copied))
    }

    private fun copyFilePath(item: DownloadItem) {
        val path = when {
            item.file != null -> item.file.absolutePath
            item.contentUri != null -> {
                val uri = Uri.parse(item.contentUri)
                val segment = uri.lastPathSegment ?: item.contentUri
                when {
                    segment.startsWith("primary:") -> "/storage/emulated/0/${segment.removePrefix("primary:")}"
                    segment.contains(":") -> {
                        val parts = segment.split(":", limit = 2)
                        "/storage/${parts[0]}/${parts[1]}"
                    }
                    else -> item.contentUri
                }
            }
            else -> return
        }
        copyToClipboard(getString(R.string.download_menu_copy_path), path, getString(R.string.download_menu_path_copied))
    }

    private fun openFile(item: DownloadItem) {
        val ext = item.filename.substringAfterLast('.').lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(this, "$packageName.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (_: Exception) {}
    }

    private fun openBrowserForRefreshLink(item: DownloadItem) {
        startActivity(RefreshLinkTarget.of(item).intent(this))
    }

}
