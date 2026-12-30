package com.fluxget.manager.downloads.ytdlp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.FluxGetRadioButton
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import com.fluxget.manager.ui.theme.FluxGetRadius

private val thumbnailClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YtDlpQualityPickerDialog(
    url: String,
    cookies: String? = null,
    userAgent: String = "",
    referer: String = "",
    useBrowserCookies: Boolean = false,
    tabId: String? = null,
    onOpenInBrowser: (() -> Unit)? = null,
    onFallbackToMediaCapture: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSelect: (YtDlpMediaInfo, YtDlpFormatOption) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalFluxGetColors.current
    val matched = remember(url) { YtFbUrlMatcher.extractYouTube(url) }
    val isYouTube = matched != null
    val usePrefetch = tabId != null && isYouTube
    val titleRes = R.string.ytdlp_picker_title_youtube

    var retryKey by remember { mutableIntStateOf(0) }
    var autoFetchSuppressed by remember(url, tabId) { mutableStateOf(false) }

    val prefetchState by if (usePrefetch && tabId != null) {
        YtDlpPrefetchManager.observe(tabId).collectAsState()
    } else {
        remember { mutableStateOf<YtDlpPrefetchState>(YtDlpPrefetchState.Idle) }
    }

    var localLoading by remember { mutableStateOf(!usePrefetch) }
    var localMediaInfo by remember { mutableStateOf<YtDlpMediaInfo?>(null) }
    var localErrorMessage by remember { mutableStateOf<String?>(null) }
    var localProcessId by remember { mutableStateOf<String?>(null) }

    var selectedOptionId by remember(url) { mutableStateOf<String?>(null) }
    var thumbnailBitmap by remember(url) { mutableStateOf<Bitmap?>(null) }

    // Attach to existing background prefetch (or start once if Idle) for YouTube tabs.
    LaunchedEffect(usePrefetch, tabId, url, retryKey, autoFetchSuppressed) {
        if (!usePrefetch || tabId == null || autoFetchSuppressed) return@LaunchedEffect
        val forceRetry = retryKey > 0
        YtDlpPrefetchManager.ensureFetch(
            context = context,
            tabId = tabId,
            url = url,
            userAgent = userAgent,
            forceRetry = forceRetry
        )
    }

    // Standalone cookieless fetch when opened without a browser tab prefetch (e.g. external shares).
    LaunchedEffect(usePrefetch, url, retryKey) {
        if (usePrefetch) return@LaunchedEffect
        localLoading = true
        localMediaInfo = null
        localErrorMessage = null
        selectedOptionId = null
        thumbnailBitmap = null
        val pid = YtDlpEngine.newInfoProcessId()
        localProcessId = pid
        val res = YtDlpEngine.fetchInfo(
            context = context,
            rawUrl = url,
            cookies = if (useBrowserCookies) cookies else null,
            userAgent = userAgent,
            referer = referer,
            useBrowserCookies = useBrowserCookies,
            processId = pid
        )
        localProcessId = null
        when (res) {
            is YtDlpInfoResult.Success -> {
                localMediaInfo = res.info
                selectedOptionId = res.info.options.firstOrNull()?.id
                localLoading = false
            }
            is YtDlpInfoResult.Failure -> {
                localErrorMessage = YtDlpEngine.localizeError(context, res.error)
                localLoading = false
            }
        }
    }

    DisposableEffect(usePrefetch) {
        onDispose {
            if (!usePrefetch) {
                localProcessId?.let { YtDlpEngine.cancelProcessById(it) }
                localProcessId = null
            }
        }
    }

    val matchingPrefetch = if (usePrefetch) {
        when (val st = prefetchState) {
            is YtDlpPrefetchState.Loading -> if (matched?.videoId == null || st.videoId == matched.videoId) st else null
            is YtDlpPrefetchState.Ready -> if (matched?.videoId == null || st.videoId == matched.videoId) st else null
            is YtDlpPrefetchState.Error -> if (matched?.videoId == null || st.videoId == matched.videoId) st else null
            is YtDlpPrefetchState.Idle -> null
        }
    } else null

    val loading = if (usePrefetch) {
        !autoFetchSuppressed && (matchingPrefetch == null || matchingPrefetch is YtDlpPrefetchState.Loading)
    } else {
        localLoading
    }

    val mediaInfo = if (usePrefetch) {
        (matchingPrefetch as? YtDlpPrefetchState.Ready)?.info
    } else {
        localMediaInfo
    }

    val errorMessage = if (usePrefetch) {
        (matchingPrefetch as? YtDlpPrefetchState.Error)?.let { YtDlpEngine.localizeError(context, it.error) }
    } else {
        localErrorMessage
    }

    LaunchedEffect(mediaInfo) {
        val info = mediaInfo
        if (info == null) {
            selectedOptionId = null
        } else if (selectedOptionId == null || info.options.none { it.id == selectedOptionId }) {
            selectedOptionId = info.options.firstOrNull()?.id
        }
    }

    val thumbUrl = mediaInfo?.thumbnailUrl
    LaunchedEffect(thumbUrl) {
        if (thumbUrl.isNullOrBlank()) {
            thumbnailBitmap = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(thumbUrl).apply {
                    if (userAgent.isNotBlank()) header("User-Agent", userAgent)
                }.build()
                thumbnailClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body.bytes()
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrNull()
        }
        thumbnailBitmap = bmp
    }

    val activeOption = mediaInfo?.options?.firstOrNull { it.id == selectedOptionId }

    FluxGetDialog(
        title = stringResource(titleRes),
        onDismiss = onDismiss,
        footer = {
            if (!loading && errorMessage != null && !isYouTube && (onFallbackToMediaCapture != null || onOpenInBrowser != null)) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalArrangement = Arrangement.Center
                ) {
                    FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                    if (onFallbackToMediaCapture != null) {
                        FluxGetDialogButton(stringResource(R.string.ytdlp_picker_use_media_capture), onClick = onFallbackToMediaCapture)
                    } else if (onOpenInBrowser != null) {
                        FluxGetDialogButton(stringResource(R.string.ytdlp_picker_open_in_browser), onClick = onOpenInBrowser)
                    }
                    FluxGetDialogButton(stringResource(R.string.ytdlp_picker_retry)) {
                        autoFetchSuppressed = false
                        retryKey++
                    }
                }
            } else {
                FluxGetDialogFooter {
                    if (usePrefetch && tabId != null && (loading || mediaInfo != null)) {
                        FluxGetDialogButton(stringResource(R.string.ytdlp_picker_clear_cache)) {
                            autoFetchSuppressed = true
                            YtDlpPrefetchManager.cancelAndClear(tabId)
                        }
                    }
                    FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                    if (!loading && (errorMessage != null || autoFetchSuppressed)) {
                        FluxGetDialogButton(stringResource(R.string.ytdlp_picker_retry)) {
                            autoFetchSuppressed = false
                            retryKey++
                        }
                    } else {
                        FluxGetDialogButton(
                            label = stringResource(R.string.ytdlp_picker_download),
                            enabled = !loading && mediaInfo != null && activeOption != null
                        ) {
                            val info = mediaInfo ?: return@FluxGetDialogButton
                            val opt = activeOption ?: return@FluxGetDialogButton
                            onSelect(info, opt)
                        }
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            when {
                loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            color = colors.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.ytdlp_picker_loading),
                            color = colors.secondaryText,
                            fontSize = 14.sp
                        )
                    }
                }

                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colors.colorError,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            color = colors.onSurface,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                    }
                }

                mediaInfo != null -> {
                    val info = mediaInfo!!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(FluxGetRadius.Small))
                                .background(colors.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = thumbnailBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircleOutline,
                                    contentDescription = null,
                                    tint = colors.secondaryText,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = info.title,
                                color = colors.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(textDirection = TextDirection.Content)
                            )
                            val metaParts = buildList {
                                info.uploader?.takeIf { it.isNotBlank() }?.let { add(it) }
                                info.durationSeconds?.takeIf { it > 0L }?.let { add(formatDuration(it)) }
                            }
                            if (metaParts.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    color = colors.secondaryText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.divider)
                    Spacer(Modifier.height(8.dp))

                    val videoOptions = info.options.filter { !it.isAudioOnly }
                    val audioOptions = info.options.filter { it.isAudioOnly }

                    if (videoOptions.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.ytdlp_picker_video_section),
                            color = colors.secondaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                        )
                        videoOptions.forEach { option ->
                            FormatOptionRow(
                                option = option,
                                selected = option.id == selectedOptionId,
                                onClick = { selectedOptionId = option.id }
                            )
                        }
                    }

                    if (audioOptions.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.ytdlp_picker_audio_section),
                            color = colors.secondaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                        )
                        audioOptions.forEach { option ->
                            FormatOptionRow(
                                option = option,
                                selected = option.id == selectedOptionId,
                                onClick = { selectedOptionId = option.id }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatOptionRow(
    option: YtDlpFormatOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val isBest = option.id == "best"
    val label = when (option.id) {
        "best" -> if (option.height != null) {
            "${option.height}p"
        } else {
            stringResource(R.string.ytdlp_picker_best_generic)
        }
        "audio_m4a" -> stringResource(R.string.ytdlp_picker_audio_m4a)
        "audio_mp3" -> stringResource(R.string.ytdlp_picker_audio_mp3)
        else -> option.label
    }
    val sizeText = option.estimatedBytes?.takeIf { it > 0L }?.let {
        stringResource(R.string.ytdlp_picker_size_approx, formatFileSize(it))
    } ?: stringResource(R.string.ytdlp_picker_size_unknown)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(FluxGetRadius.Tile))
            .background(if (selected) colors.primary.copy(alpha = 0.12f) else colors.cardBackground)
            .border(
                width = 1.dp,
                color = if (selected) colors.primary else colors.divider,
                shape = RoundedCornerShape(FluxGetRadius.Tile)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FluxGetRadioButton(selected = selected)
        Icon(
            imageVector = if (option.isAudioOnly) Icons.Rounded.AudioFile else Icons.Rounded.VideoFile,
            contentDescription = null,
            tint = if (selected) colors.primary else colors.iconTint,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    color = colors.onSurface,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isBest && option.height != null) {
                    Text(
                        text = stringResource(R.string.media_capture_best_badge),
                        color = colors.primary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "${option.extension.uppercase()} • $sizeText",
                color = colors.secondaryText,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600L
    val m = (totalSeconds % 3600L) / 60L
    val s = totalSeconds % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
