package com.fluxget.manager.browser.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.downloads.DownloadRowProgress
import com.fluxget.manager.downloads.DownloadStatus
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.downloads.ProgressRing
import com.fluxget.manager.ui.fluxGlassSurface
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.tabular
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.delay
import android.text.format.DateFormat
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Date
import com.fluxget.manager.ui.theme.FluxGetRadius

@Composable
internal fun HomeWidgets(
    items: List<String>,
    dateText: String,
    continueTitle: String?,
    continueHost: String?,
    downloadsActive: Boolean,
    onContinue: () -> Unit,
    onDownloads: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { key ->
            when (key) {
                HOMEPAGE_WIDGET_CLOCK -> HomeClockWidget(dateText)
                HOMEPAGE_WIDGET_CONTINUE -> if (continueTitle != null) {
                    HomeInfoWidget(
                        icon = Icons.Rounded.History,
                        label = stringResource(R.string.homepage_widget_continue),
                        title = continueTitle,
                        subtitle = continueHost.orEmpty(),
                        onClick = onContinue
                    )
                }
                else -> if (downloadsActive) HomeDownloadsWidget(onDownloads)
            }
        }
    }
}

@Composable
private fun HomeWidgetCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(LocalHomeCardCorner.current)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .fluxGlassSurface(shape = shape, strong = true)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        content()
    }
}

@Composable
private fun HomeClockWidget(dateText: String) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            val current = System.currentTimeMillis()
            value = current
            delay(60_000L - current % 60_000L)
        }
    }
    val timeText = remember(now) { DateFormat.getTimeFormat(context).format(Date(now)) }
    HomeWidgetCard {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text(
                text = timeText,
                color = colors.onSurface,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                style = LocalTextStyle.current.tabular()
            )
            Text(text = dateText, color = colors.secondaryText, fontSize = 14.sp)
        }
    }
}

@Composable
private fun HomeInfoWidget(icon: ImageVector, label: String, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    HomeWidgetCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(FluxGetRadius.Tile)).background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    text = label.uppercase(),
                    color = colors.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = title,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = colors.secondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeDownloadsWidget(onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val items by FluxGetDownloadManager.downloadsFlow.collectAsState()
    val working = items.filter { it.status in DownloadStatus.ACTIVELY_WORKING }
    val sized = working.filter { it.totalBytes > 0 }
    val fraction = if (sized.isEmpty()) null else (sized.sumOf { it.bytesDownloaded }.toFloat() / sized.sumOf { it.totalBytes }).coerceIn(0f, 1f)
    val percent = fraction?.let { (it * 100f).toInt().coerceIn(0, 100) }
    val ringProgress = if (fraction != null) DownloadRowProgress.Determinate(fraction) else DownloadRowProgress.Indeterminate
    HomeWidgetCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                ProgressRing(
                    progress = ringProgress,
                    color = colors.accentStroke,
                    strokeWidth = 3.5.dp,
                    modifier = Modifier.size(48.dp)
                )
                if (percent != null) {
                    Text(
                        text = "$percent%",
                        color = colors.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        style = LocalTextStyle.current.tabular()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = colors.accentStroke,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp, end = 10.dp)) {
                Text(
                    text = stringResource(R.string.homepage_widget_downloads),
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.homepage_widget_downloads_active, working.size),
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = LocalTextStyle.current.tabular()
                )
            }
            Button(
                onClick = onClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(FluxGetMinTouchTarget)
            ) {
                Text(
                    text = stringResource(R.string.homepage_widget_open_queue),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
