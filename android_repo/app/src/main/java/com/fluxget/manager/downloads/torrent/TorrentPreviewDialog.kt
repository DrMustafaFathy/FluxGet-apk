package com.fluxget.manager.downloads.torrent

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogButtonStyle
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.FluxGetSwitch
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.TABULAR_NUMS_FEATURE
import com.fluxget.manager.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream
import com.fluxget.manager.ui.theme.FluxGetRadius

private const val MAX_TORRENT_FILE_BYTES: Long = 10L * 1024L * 1024L

data class TorrentPreviewRequest(
    val sourceUri: String,
    val contentUri: String? = null
)

@Composable
fun TorrentPreviewDialog(
    request: TorrentPreviewRequest,
    onDismiss: () -> Unit,
    onStartDownload: (metadata: TorrentMetadata, selectedIndices: List<Int>, sequentialDownload: Boolean) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalFluxGetColors.current

    var loading by remember(request) { mutableStateOf(true) }
    var errorMessage by remember(request) { mutableStateOf<String?>(null) }
    var metadata by remember(request) { mutableStateOf<TorrentMetadata?>(null) }
    var selectedIndices by remember(request) { mutableStateOf<Set<Int>>(emptySet()) }
    var sequentialDownload by remember(request) { mutableStateOf(false) }
    var retryToken by remember(request) { mutableStateOf(0) }

    LaunchedEffect(request, retryToken) {
        loading = true
        errorMessage = null
        metadata = null
        val result = runCatching { loadTorrentMetadata(context, request) }
        loading = false
        result.onSuccess { meta ->
            metadata = meta
            selectedIndices = meta.files.map { it.index }.toSet()
        }.onFailure { err ->
            errorMessage = err.message ?: context.getString(R.string.torrent_error_metadata_failed)
        }
    }

    val currentMeta = metadata
    val selectedBytes = remember(currentMeta, selectedIndices) {
        currentMeta?.files?.filter { it.index in selectedIndices }?.sumOf { it.sizeBytes } ?: 0L
    }

    FluxGetDialog(
        title = stringResource(R.string.torrent_preview_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), color = colors.secondaryText, onClick = onDismiss)
                if (errorMessage != null) {
                    FluxGetDialogButton(
                        label = stringResource(R.string.torrent_preview_retry),
                        style = FluxGetDialogButtonStyle.PRIMARY
                    ) {
                        retryToken++
                    }
                } else {
                    val canDownload = currentMeta != null && selectedIndices.isNotEmpty() && !loading
                    FluxGetDialogButton(
                        label = stringResource(R.string.torrent_start_action),
                        enabled = canDownload,
                        style = FluxGetDialogButtonStyle.PRIMARY,
                        onClick = {
                            if (currentMeta != null && selectedIndices.isNotEmpty()) {
                                onStartDownload(currentMeta, selectedIndices.sorted(), sequentialDownload)
                            }
                        }
                    )
                }
            }
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                loading -> {
                    TorrentPreviewSkeleton()
                }
                errorMessage != null -> {
                    Text(
                        errorMessage.orEmpty(),
                        color = colors.colorError,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FluxGetRadius.Tile))
                            .background(colors.colorError.copy(alpha = 0.10f))
                            .padding(12.dp)
                    )
                }
                currentMeta != null -> {
                    val isMagnet = TorrentLinkParser.isMagnetUri(request.sourceUri)
                    val tabularStyle = remember { TextStyle(fontFeatureSettings = TABULAR_NUMS_FEATURE) }
                    Text(
                        text = stringResource(if (isMagnet) R.string.torrent_badge_magnet else R.string.torrent_badge_file),
                        color = colors.onPrimaryFixed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.primary)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Text(
                        currentMeta.displayName,
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(
                                R.string.torrent_preview_selected_summary,
                                selectedIndices.size,
                                currentMeta.files.size,
                                formatFileSize(selectedBytes)
                            ),
                            color = colors.secondaryText,
                            fontSize = 12.sp,
                            style = tabularStyle,
                            modifier = Modifier.weight(1f)
                        )
                        val allSelected = selectedIndices.size == currentMeta.files.size
                        Text(
                            stringResource(
                                if (allSelected) R.string.torrent_preview_deselect_all
                                else R.string.torrent_preview_select_all
                            ),
                            color = colors.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    selectedIndices = if (allSelected) emptySet()
                                    else currentMeta.files.map { it.index }.toSet()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    LazyColumn(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(currentMeta.files, key = { it.index }) { file ->
                            val checked = file.index in selectedIndices
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FluxGetRadius.Tile))
                                    .background(colors.surfaceVariant.copy(alpha = 0.5f))
                                    .border(1.dp, colors.divider, RoundedCornerShape(FluxGetRadius.Tile))
                                    .clickable {
                                        selectedIndices = if (checked) selectedIndices - file.index
                                        else selectedIndices + file.index
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FluxGetCheckbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedIndices = if (isChecked) selectedIndices + file.index
                                        else selectedIndices - file.index
                                    }
                                )
                                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                                    Text(
                                        file.path,
                                        color = colors.onSurface,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        formatFileSize(file.sizeBytes),
                                        color = colors.secondaryText,
                                        fontSize = 11.sp,
                                        style = tabularStyle
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FluxGetRadius.Tile))
                            .background(colors.surfaceVariant.copy(alpha = 0.5f))
                            .border(1.dp, colors.divider, RoundedCornerShape(FluxGetRadius.Tile))
                            .clickable { sequentialDownload = !sequentialDownload }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                stringResource(R.string.torrent_sequential_title),
                                color = colors.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                stringResource(R.string.torrent_sequential_summary),
                                color = colors.secondaryText,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        FluxGetSwitch(checked = sequentialDownload)
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun TorrentPreviewSkeleton() {
    val colors = LocalFluxGetColors.current
    val transition = rememberInfiniteTransition(label = "torrent_skeleton")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "torrent_skeleton_shimmer"
    )
    val base = colors.onSurface.copy(alpha = 0.10f)
    val highlight = colors.primary.copy(alpha = 0.18f)

    // Title placeholder
    SkeletonBlock(
        modifier = Modifier.fillMaxWidth(0.76f),
        height = 16.dp,
        baseColor = base,
        highlightColor = highlight,
        shimmer = shimmer
    )

    // Summary row placeholder
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SkeletonBlock(
            modifier = Modifier.fillMaxWidth(0.45f),
            height = 11.dp,
            baseColor = base,
            highlightColor = highlight,
            shimmer = shimmer
        )
        SkeletonBlock(
            modifier = Modifier.width(64.dp),
            height = 11.dp,
            baseColor = base,
            highlightColor = highlight,
            shimmer = shimmer
        )
    }

    // File row placeholders matching loaded card geometry
    val titleWidths = listOf(0.84f, 0.68f, 0.78f)
    val sizeWidths = listOf(0.26f, 0.20f, 0.30f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in titleWidths.indices) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FluxGetRadius.Small))
                    .background(colors.cardBackground)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBlock(
                    modifier = Modifier.size(20.dp),
                    height = 20.dp,
                    baseColor = base,
                    highlightColor = highlight,
                    shimmer = shimmer,
                    shape = RoundedCornerShape(FluxGetRadius.XSmall)
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SkeletonBlock(
                        modifier = Modifier.fillMaxWidth(titleWidths[i]),
                        height = 12.dp,
                        baseColor = base,
                        highlightColor = highlight,
                        shimmer = shimmer
                    )
                    SkeletonBlock(
                        modifier = Modifier.fillMaxWidth(sizeWidths[i]),
                        height = 9.dp,
                        baseColor = base,
                        highlightColor = highlight,
                        shimmer = shimmer
                    )
                }
            }
        }
    }
}

@Composable
private fun SkeletonBlock(
    modifier: Modifier,
    height: Dp,
    baseColor: Color,
    highlightColor: Color,
    shimmer: Float,
    shape: Shape = RoundedCornerShape(percent = 50)
) {
    Box(
        modifier
            .height(height)
            .graphicsLayer { alpha = 0.55f + 0.45f * kotlin.math.abs(kotlin.math.sin(shimmer * kotlin.math.PI.toFloat())) }
            .clip(shape)
            .background(baseColor)
    )
}

private suspend fun loadTorrentMetadata(
    context: Context,
    request: TorrentPreviewRequest
): TorrentMetadata = withContext(Dispatchers.IO) {
    val contentUriStr = request.contentUri
    if (!contentUriStr.isNullOrBlank()) {
        val uri = Uri.parse(contentUriStr)
        val bytes = context.contentResolver.openInputStream(uri)?.use {
            readStreamBounded(context, it, MAX_TORRENT_FILE_BYTES)
        } ?: throw IllegalStateException(context.getString(R.string.torrent_error_read_file))
        return@withContext TorrentLinkParser.parseTorrentBytes(bytes)
            ?: throw IllegalStateException(context.getString(R.string.torrent_error_invalid_torrent))
    }

    val raw = request.sourceUri.trim()
    if (TorrentLinkParser.isMagnetUri(raw)) {
        return@withContext TorrentEngine.fetchMagnetMetadata(context, raw)
    }

    if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) {
        val httpReq = Request.Builder().url(raw).get().build()
        val bytes = FluxGetDownloadManager.httpClient.newCall(httpReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            readStreamBounded(context, resp.body.byteStream(), MAX_TORRENT_FILE_BYTES)
        }
        return@withContext TorrentLinkParser.parseTorrentBytes(bytes)
            ?: throw IllegalStateException(context.getString(R.string.torrent_error_invalid_torrent))
    }

    if (raw.startsWith("content://", true) || raw.startsWith("file://", true)) {
        val uri = Uri.parse(raw)
        val bytes = context.contentResolver.openInputStream(uri)?.use {
            readStreamBounded(context, it, MAX_TORRENT_FILE_BYTES)
        } ?: throw IllegalStateException(context.getString(R.string.torrent_error_read_file))
        return@withContext TorrentLinkParser.parseTorrentBytes(bytes)
            ?: throw IllegalStateException(context.getString(R.string.torrent_error_invalid_torrent))
    }

    throw IllegalArgumentException(context.getString(R.string.torrent_error_invalid_source))
}

private fun readStreamBounded(
    context: Context,
    input: InputStream,
    maxBytes: Long = MAX_TORRENT_FILE_BYTES
): ByteArray {
    val buffer = ByteArray(16 * 1024)
    val output = ByteArrayOutputStream()
    var totalRead = 0L
    while (true) {
        val remainingAllowed = (maxBytes - totalRead).coerceAtLeast(0L)
        val toRead = minOf(buffer.size.toLong(), remainingAllowed + 1L).toInt()
        val read = input.read(buffer, 0, toRead)
        if (read == -1) break
        totalRead += read
        if (totalRead > maxBytes) {
            throw IllegalStateException(context.getString(R.string.torrent_error_file_too_large))
        }
        output.write(buffer, 0, read)
    }
    val bytes = output.toByteArray()
    if (bytes.isEmpty()) {
        throw IllegalArgumentException(context.getString(R.string.torrent_error_invalid_torrent))
    }
    return bytes
}
