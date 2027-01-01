package com.fluxget.manager.settings.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.ui.FluxGetDropdownMenu
import com.fluxget.manager.ui.rememberMaxContentWidth
import com.fluxget.manager.ui.theme.FluxGetColors
import com.fluxget.manager.ui.theme.FluxGetMonoStyle
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.TABULAR_NUMS_FEATURE
import kotlinx.coroutines.delay

@Composable
fun SettingsScreenScaffold(
    overlay: @Composable () -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalFluxGetColors.current
    val scrollState = rememberSettingsScrollState()
    Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
        val maxContentWidth = rememberMaxContentWidth(LocalContext.current)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            CompositionLocalProvider(LocalSettingsDividerInset provides SettingsRowDividerInset) {
                if (header == null) {
                    Column(
                        Modifier
                            .then(if (maxContentWidth != null) Modifier.widthIn(max = maxContentWidth) else Modifier.fillMaxWidth())
                            .verticalScroll(scrollState)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        content = content
                    )
                } else {
                    Column(
                        Modifier
                            .then(if (maxContentWidth != null) Modifier.widthIn(max = maxContentWidth) else Modifier.fillMaxWidth())
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)) { header() }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(scrollState)
                                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                            content = content
                        )
                    }
                }
            }
        }
        overlay()
    }
}

val FluxGetColors.dialogSectionBackground: Color
    get() = lerp(popupBackground, onSurface, 0.06f)

val SettingsRowDividerInset = 72.dp

val LocalSettingsDividerInset = compositionLocalOf { 0.dp }

@Composable
fun SettingsSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = LocalFluxGetColors.current.primary,
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)
    )
}

@Composable
fun SettingsIconTile(icon: ImageVector, colors: FluxGetColors, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(40.dp)
            .clip(RoundedCornerShape(FluxGetRadius.Tile))
            .background(colors.primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun SettingsSection(background: Color, modifier: Modifier = Modifier, elevation: Dp = 0.dp, bottomSpacing: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth().padding(bottom = bottomSpacing),
        shape = RoundedCornerShape(FluxGetRadius.Sheet),
        colors = CardDefaults.cardColors(containerColor = background),
        border = BorderStroke(1.dp, LocalFluxGetColors.current.divider),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation)
    ) {
        Column(content = content)
    }
}

@Composable
fun RowDivider(color: Color) {
    val inset = LocalSettingsDividerInset.current
    if (inset > 0.dp) {
        Box(Modifier.fillMaxWidth().padding(start = inset, end = 16.dp).height(1.dp).background(color.copy(alpha = color.alpha * 0.6f)))
    } else {
        Box(Modifier.fillMaxWidth().height(1.dp).background(color))
    }
}

class SettingsSearchTarget(val title: String) {
    var consumed = false
}

val LocalSettingsSearchTarget = compositionLocalOf<SettingsSearchTarget?> { null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.settingsSearchHighlight(title: String, highlightColor: Color): Modifier {
    val target = LocalSettingsSearchTarget.current
    val requester = remember { BringIntoViewRequester() }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (target != null && !target.consumed && target.title == title) {
            target.consumed = true
            delay(350)
            requester.bringIntoView()
            flash.snapTo(1f)
            flash.animateTo(0f, tween(durationMillis = 1600))
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .drawBehind { drawRect(highlightColor.copy(alpha = 0.22f * flash.value)) }
}

@Composable
fun SettingsValueBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    Surface(
        shape = RoundedCornerShape(FluxGetRadius.Small),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.divider),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = colors.primary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = FluxGetMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun SettingsInfoIcon(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { expanded = true }
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "$title: $description",
                tint = colors.primary.copy(alpha = 0.78f),
                modifier = Modifier.size(16.dp)
            )
        }
        FluxGetDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 180.dp, max = 280.dp)
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(
                    text = title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = description,
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String,
    colors: FluxGetColors,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    valueLabel: String? = null,
    infoDescription: String? = null,
    trailing: @Composable () -> Unit = {}
) {
    val hasSubtitle = summary.isNotEmpty()
    Row(
        Modifier
            .fillMaxWidth()
            .settingsSearchHighlight(title, colors.primary)
            .then(if (selected) Modifier.background(colors.primary.copy(alpha = 0.12f)) else Modifier)
            .clickable(onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = if (hasSubtitle) 72.dp else 60.dp)
            .padding(horizontal = 16.dp, vertical = if (hasSubtitle) 14.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconTile(icon, colors)
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!infoDescription.isNullOrBlank()) {
                    SettingsInfoIcon(
                        title = title,
                        description = infoDescription,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
            if (hasSubtitle) {
                Text(summary, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (!valueLabel.isNullOrEmpty()) {
            SettingsValueBadge(
                text = valueLabel,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
        trailing()
    }
}
