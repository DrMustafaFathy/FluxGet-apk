package com.fluxget.manager.mediacapture

import com.fluxget.manager.ui.FluxGetDropdownMenu
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.downloads.formatElapsed
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.fluxGlassSurface
import com.fluxget.manager.ui.listscreen.ListMenuItem
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetMonoStyle
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.TABULAR_NUMS_FEATURE
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.util.formatFileSize
import com.fluxget.manager.util.ignoreErrors
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import java.util.Locale
import android.content.Context

private fun mediaKindIcon(kind: MediaKind): ImageVector = when (kind) {
    MediaKind.VIDEO -> Icons.Rounded.Movie
    MediaKind.AUDIO -> Icons.Rounded.GraphicEq
    MediaKind.SUBTITLE -> Icons.Rounded.Subtitles
}

private fun formatBitrate(bitsPerSec: Long): String {
    val mbps = bitsPerSec / 1_000_000.0
    return if (mbps >= 1.0) {
        String.format(Locale.US, "%.1f Mbps", mbps)
    } else {
        String.format(Locale.US, "%.0f Kbps", bitsPerSec / 1000.0)
    }
}

private fun formatVideoQualityLabel(width: Int?, height: Int?, frameRate: Double? = null): String? {
    if (width == null && height == null) return null
    val shortSide = when {
        width != null && height != null -> minOf(width, height)
        else -> height ?: width ?: return null
    }
    val tier = when (shortSide) {
        in 2000..2300 -> "2160p"
        in 1350..1500 -> "1440p"
        in 1000..1120 -> "1080p"
        in 680..760 -> "720p"
        in 450..540 -> "480p"
        in 330..390 -> "360p"
        in 220..260 -> "240p"
        in 130..160 -> "144p"
        else -> "${shortSide}p"
    }
    val fps = frameRate?.let { kotlin.math.round(it).toInt() }
    return if (fps != null && fps >= 50) "$tier$fps" else tier
}

@Composable
internal fun mediaCaptureTitle(media: DetectedMedia): String {
    if (media.kind == MediaKind.VIDEO) {
        formatVideoQualityLabel(media.width, media.height, media.frameRate)?.let { return it }
    }
    media.label?.takeIf { it.isNotBlank() }?.let { return it }
    if (media.width != null && media.height != null) return formatVideoQualityLabel(media.width, media.height, media.frameRate) ?: "${media.width}×${media.height}"
    val name = remember(media.url) { runCatching { Uri.parse(media.url).lastPathSegment }.getOrNull() }
    return name?.takeIf { it.isNotBlank() } ?: media.format
}

private fun mediaCaptureLanguage(media: DetectedMedia): String? {
    if (media.kind == MediaKind.VIDEO) return null
    val tag = media.language?.takeIf { it.isNotBlank() } ?: return null
    val locale = Locale.forLanguageTag(tag.replace('_', '-'))
    val localName = locale.getDisplayName(Locale.getDefault()).takeIf { it.isNotBlank() && !it.equals(tag, ignoreCase = true) }
    val englishName = locale.getDisplayName(Locale.ENGLISH).takeIf { it.isNotBlank() && !it.equals(tag, ignoreCase = true) }
    val name = localName ?: tag.uppercase(Locale.ROOT)
    val label = media.label
    if (label != null && listOfNotNull(localName, englishName).any { label.contains(it, ignoreCase = true) }) return null
    return name
}

private enum class MediaInfoChipKind { NORMAL, ALERT }

private data class MediaInfoChip(val text: String, val kind: MediaInfoChipKind = MediaInfoChipKind.NORMAL)

@Composable
private fun mediaCaptureSummaryLine(
    media: DetectedMedia,
    audio: DetectedMedia?,
    estimatedBytes: Long?
): String {
    val parts = mutableListOf<String>()
    val exactBytes = if (audio == null) media.sizeBytes?.takeIf { it > 0L } else null
    when {
        exactBytes != null -> parts += formatFileSize(exactBytes)
        estimatedBytes != null && estimatedBytes > 0L -> parts += stringResource(R.string.media_capture_estimated_size, formatFileSize(estimatedBytes))
        else -> mediaEstimatedBytes(media)?.takeIf { it > 0L }?.let {
            parts += stringResource(R.string.media_capture_estimated_size, formatFileSize(it))
        }
    }
    val duration = media.durationSeconds ?: audio?.durationSeconds
    if (duration != null && duration > 0.0) {
        parts += formatElapsed(duration.toLong())
    }
    if (media.kind == MediaKind.AUDIO) {
        media.bandwidthBitsPerSec?.takeIf { it > 0L }?.let { parts += formatBitrate(it) }
    }
    if (media.kind == MediaKind.SUBTITLE) {
        mediaCaptureLanguage(media)?.let { parts += it }
        media.cueCount?.takeIf { it > 0 }?.let { parts += stringResource(R.string.media_capture_cue_count, it) }
    }
    parts += media.format
    return parts.joinToString(INFO_SEPARATOR)
}

@Composable
private fun mediaCaptureAlertChips(media: DetectedMedia, audio: DetectedMedia?): List<MediaInfoChip> {
    val chips = mutableListOf<MediaInfoChip>()
    if (media.isLive) {
        chips += MediaInfoChip(stringResource(R.string.media_capture_live_badge), MediaInfoChipKind.ALERT)
    }
    if (media.kind == MediaKind.VIDEO && media.hasAudio == false && audio == null) {
        chips += MediaInfoChip(stringResource(R.string.media_capture_no_audio_badge), MediaInfoChipKind.ALERT)
    }
    if (audio != null) {
        audio.language
            ?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
            ?.let { trackLanguageName(null, it) }
            ?.let { chips += MediaInfoChip(it) }
    }
    return chips
}

@Composable
private fun MediaInfoChipView(chip: MediaInfoChip) {
    val colors = LocalFluxGetColors.current
    val accent = when (chip.kind) {
        MediaInfoChipKind.ALERT -> colors.colorError
        MediaInfoChipKind.NORMAL -> colors.secondaryText
    }
    Text(
        chip.text,
        color = accent,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontWeight = if (chip.kind == MediaInfoChipKind.ALERT) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(FluxGetRadius.XSmall))
            .background(if (chip.kind == MediaInfoChipKind.ALERT) accent.copy(alpha = 0.14f) else colors.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

private fun shareDownloadLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    ignoreErrors { context.startActivity(Intent.createChooser(intent, context.getString(R.string.link_share))) }
}

@Composable
internal fun MediaCaptureRow(
    media: DetectedMedia,
    onCopyLink: (String) -> Unit,
    audio: DetectedMedia? = null,
    audioOrdinal: Int = 0,
    isBest: Boolean = false,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onPreview: (() -> Unit)? = null,
    onDownload: (Long?, String?) -> Unit
) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    val estimate = media.estimate
    val optionBytes = if (audio != null) optionEstimatedBytes(MediaCaptureOption(media, audio)) else estimate?.estimatedBytes
    val title = mediaCaptureTitle(media)
    val summaryLine = mediaCaptureSummaryLine(media, audio, optionBytes)
    val alertChips = mediaCaptureAlertChips(media, audio)
    val isVideo = media.kind == MediaKind.VIDEO
    val isMutedVideo = isVideo && media.hasAudio == false && audio == null
    var menuExpanded by remember { mutableStateOf(false) }
    val rowInteraction = remember { MutableInteractionSource() }
    val rowShape = RoundedCornerShape(FluxGetRadius.Card)

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .fluxGetPressScale(rowInteraction)
            .fluxGlassSurface(
                shape = rowShape,
                strong = false,
                tintOverride = if (selected) colors.primary.copy(alpha = 0.16f) else null
            )
            .then(
                if (selected) Modifier.border(1.5.dp, colors.accentStroke, rowShape)
                else Modifier
            )
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = null,
                onClick = { if (selectionMode) onToggleSelect() else onDownload(optionBytes, estimate?.containerExtension) },
                onLongClick = onLongClick
            )
            .padding(
                start = if (selectionMode) 8.dp else 12.dp,
                end = if (selectionMode) 12.dp else 4.dp,
                top = 12.dp,
                bottom = 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            FluxGetCheckbox(checked = selected, onCheckedChange = { onToggleSelect() })
        }
        val badgeLabel = remember(media.format, media.kind) {
            val clean = media.format.trim().uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
            when {
                clean.isNotEmpty() && clean.length <= 4 -> clean
                clean.length > 4 -> clean.take(4)
                media.kind == MediaKind.VIDEO -> "VID"
                media.kind == MediaKind.AUDIO -> "AUD"
                else -> "SUB"
            }
        }
        val badgeShape = RoundedCornerShape(FluxGetRadius.Tile)
        Box(
            Modifier
                .size(42.dp)
                .clip(badgeShape)
                .background(if (isVideo) colors.primary.copy(alpha = 0.14f) else colors.surfaceVariant)
                .border(1.dp, if (isVideo) colors.primary.copy(alpha = 0.4f) else colors.divider, badgeShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badgeLabel,
                color = if (isVideo) colors.accentStroke else colors.onSurface,
                style = FluxGetMonoStyle.copy(
                    fontSize = if (badgeLabel.length >= 4) 10.sp else 11.5.sp,
                    letterSpacing = 0.2.sp
                ),
                maxLines = 1,
                softWrap = false
            )
            if (isMutedVideo) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(colors.cardBackground)
                        .border(1.dp, colors.divider, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = stringResource(R.string.media_capture_no_audio_badge),
                        tint = colors.colorError,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isBest) {
                    Text(
                        stringResource(R.string.media_capture_best_badge),
                        color = colors.accentStroke,
                        style = FluxGetMonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(FluxGetRadius.XSmall))
                            .background(colors.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (summaryLine.isNotEmpty()) {
                Text(
                    summaryLine,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = FluxGetMonoStyle.copy(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Normal),
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            if (alertChips.isNotEmpty()) {
                MediaCaptureFlowRow(Modifier.padding(top = 6.dp), spacing = 6) {
                    alertChips.forEach { MediaInfoChipView(it) }
                }
            }
        }
        if (!selectionMode) Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(FluxGetMinTouchTarget)) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.media_capture_more_options),
                    tint = colors.iconTint.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp)
                )
            }
            FluxGetDropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                if (onPreview != null) {
                    ListMenuItem(Icons.Rounded.PlayArrow, stringResource(R.string.media_capture_menu_play), checked = false) {
                        menuExpanded = false
                        onPreview()
                    }
                }
                ListMenuItem(Icons.Rounded.Download, stringResource(R.string.media_capture_download), checked = false) {
                    menuExpanded = false
                    onDownload(optionBytes, estimate?.containerExtension)
                }
                if (audio != null) {
                    ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.media_capture_menu_copy_audio_link), checked = false) {
                        menuExpanded = false
                        onCopyLink(audio.url)
                    }
                }
                ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.media_capture_menu_copy_link), checked = false) {
                    menuExpanded = false
                    onCopyLink(media.url)
                }
                ListMenuItem(Icons.Rounded.Share, stringResource(R.string.media_capture_menu_share_link), checked = false) {
                    menuExpanded = false
                    shareDownloadLink(context, media.url)
                }
            }
        }
    }
}
