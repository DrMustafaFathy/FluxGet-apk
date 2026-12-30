package com.fluxget.manager.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fluxget.manager.R
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.FluxGetTopBarHeight
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
fun FluxGetTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    showDivider: Boolean = true,
    containerColor: Color = LocalFluxGetColors.current.background,
    navigationIcon: ImageVector = Icons.AutoMirrored.Rounded.ArrowBack,
    navigationContentDescription: String = stringResource(R.string.back)
) {
    val colors = LocalFluxGetColors.current
    Surface(color = containerColor, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FluxGetTopBarHeight)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = navigationIcon,
                        contentDescription = navigationContentDescription,
                        tint = colors.onSurface
                    )
                }
                Text(
                    text = title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                )
                actions()
            }
            if (showDivider) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.divider.copy(alpha = 0.6f))
                )
            }
        }
    }
}

@Composable
fun FluxGetEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = LocalFluxGetColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            color = colors.onSurface,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        if (message.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(FluxGetRadius.Medium),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                modifier = Modifier.height(FluxGetMinTouchTarget)
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun FluxGetLoadingSkeleton(
    modifier: Modifier = Modifier,
    rowCount: Int = 6
) {
    val colors = LocalFluxGetColors.current
    val transition = rememberInfiniteTransition(label = "fluxGetSkeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fluxGetSkeletonPulse"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(rowCount) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = pulse }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(FluxGetRadius.Tile))
                        .background(colors.surfaceVariant)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.72f else 0.56f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(FluxGetRadius.XSmall))
                            .background(colors.surfaceVariant)
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.45f else 0.62f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(FluxGetRadius.XSmall))
                            .background(colors.surfaceVariant.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }
}

@Composable
fun FluxGetFloatingCapsule(
    modifier: Modifier = Modifier,
    glowColor: Color = LocalFluxGetColors.current.capsuleAmbientGlow,
    backgroundColor: Color = LocalFluxGetColors.current.capsuleBackground,
    borderColor: Color = LocalFluxGetColors.current.capsuleBorder,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalFluxGetColors.current
    val highlightTop = if (colors.isLight) Color.White.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.12f)
    val rimTop = if (colors.isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f)
    val rimBottom = borderColor.copy(alpha = if (colors.isLight) 0.58f else 0.52f)
    val glassFill = backgroundColor.copy(alpha = if (colors.isLight) 0.84f else 0.78f)
    Box(
        modifier = modifier
            .drawBehind {
                val glowInsetX = size.width * 0.04f
                val glowHeight = size.height * 0.85f
                val glowTop = size.height * 0.28f
                val centerX = size.width / 2f
                val centerY = size.height * 0.92f
                val radius = maxOf(size.width * 0.56f, size.height * 1.1f)
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = Offset(centerX, centerY),
                        radius = radius
                    ),
                    topLeft = Offset(glowInsetX, glowTop),
                    size = Size(size.width - glowInsetX * 2f, glowHeight),
                    cornerRadius = CornerRadius(glowHeight / 2f, glowHeight / 2f)
                )
            }
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = colors.primary.copy(alpha = if (colors.isLight) 0.14f else 0.24f),
                spotColor = colors.primary.copy(alpha = if (colors.isLight) 0.20f else 0.30f),
                clip = false
            )
            .clip(CircleShape)
            .background(glassFill)
            .background(
                Brush.verticalGradient(
                    colors = listOf(highlightTop, Color.Transparent)
                )
            )
            .border(
                BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(colors = listOf(rimTop, rimBottom))
                ),
                CircleShape
            )
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

