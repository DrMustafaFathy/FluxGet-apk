package com.fluxget.manager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fluxget.manager.ui.theme.FluxGetGlassPalette
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.ui.theme.rememberReducedMotion
import com.fluxget.manager.ui.theme.tabular

/**
 * Clean flat solid surface modifier with a crisp 1dp hairline border.
 * Keeps existing signature for compatibility across screens while eliminating
 * translucency, sheen gradients, specular rims, and colored shadows.
 */
@Composable
fun Modifier.fluxGlassSurface(
    shape: Shape = RoundedCornerShape(FluxGetRadius.Card),
    strong: Boolean = false,
    tintOverride: Color? = null,
    borderAlphaMultiplier: Float = 1f,
    elevation: Dp = 0.dp
): Modifier {
    val colors = LocalFluxGetColors.current
    val fillColor = tintOverride ?: if (strong) colors.cardBackground else colors.surfaceVariant
    val borderColor = colors.divider

    return this
        .clip(shape)
        .background(fillColor)
        .border(BorderStroke(width = 1.dp, color = borderColor), shape = shape)
}

/**
 * Backdrop blur intentionally disabled for crisp solid surfaces and smooth GPU performance.
 */
fun Modifier.fluxGlassBackdropBlur(
    radiusDp: Dp,
    enabled: Boolean = true
): Modifier = this

/**
 * Flat solid screen background replacing the animated mesh/aura canvas.
 */
@Composable
fun FluxGlassMeshBackground(
    modifier: Modifier = Modifier,
    isIncognito: Boolean = false,
    intensity: Float = 1f,
    hillHeightFraction: Float = 0.44f,
    showTopAura: Boolean = true
) {
    val colors = LocalFluxGetColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    )
}

/**
 * Flat solid hero/summary card with clean 1dp border and optional flat sparkline.
 */
@Composable
fun FluxGlassStackedCard(
    accentStart: Color,
    accentEnd: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(FluxGetRadius.Card),
    sparklinePoints: List<Float> = emptyList(),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val clickableMod = if (onClick != null) {
        Modifier
            .fluxGetPressScale(interactionSource)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(clickableMod)
            .clip(shape)
            .background(colors.cardBackground)
            .drawBehind {
                if (sparklinePoints.size >= 2) {
                    val path = Path()
                    val chartWidth = size.width * 0.32f
                    val startX = size.width - chartWidth - 16.dp.toPx()
                    val topY = size.height * 0.34f
                    val bottomY = size.height * 0.78f
                    val maxVal = sparklinePoints.maxOrNull()?.coerceAtLeast(1f) ?: 1f
                    val step = chartWidth / (sparklinePoints.size - 1).coerceAtLeast(1)
                    sparklinePoints.forEachIndexed { i, v ->
                        val norm = (v / maxVal).coerceIn(0f, 1f)
                        val x = startX + i * step
                        val y = bottomY - norm * (bottomY - topY)
                        if (i == 0) path.moveTo(x, y) else {
                            val prevX = startX + (i - 1) * step
                            val prevNorm = (sparklinePoints[i - 1] / maxVal).coerceIn(0f, 1f)
                            val prevY = bottomY - prevNorm * (bottomY - topY)
                            val midX = (prevX + x) / 2f
                            path.cubicTo(midX, prevY, midX, y, x, y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = colors.primary,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
            .border(BorderStroke(1.dp, colors.divider), shape = shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Compact flat pill badge with a crisp 1dp border and single-line text.
 */
@Composable
fun FluxGlassBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = LocalFluxGetColors.current.surfaceVariant,
    contentColor: Color = LocalFluxGetColors.current.onSurface,
    leadingDotColor: Color? = null,
    leadingIcon: ImageVector? = null
) {
    val colors = LocalFluxGetColors.current
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .border(BorderStroke(1.dp, colors.divider), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingDotColor != null) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(leadingDotColor)
            )
        }
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall.tabular(),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

data class FluxGlassActionItem(
    val label: String,
    val icon: ImageVector,
    val subtitle: String? = null,
    val emphasized: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Clean solid action overlay with flat scrim and staggered spring entrance animations.
 */
@Composable
fun FluxGlassActionOverlay(
    visible: Boolean,
    actions: List<FluxGlassActionItem>,
    closeContentDescription: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    centerAligned: Boolean = false
) {
    val colors = LocalFluxGetColors.current
    BackHandler(enabled = visible, onBack = onDismiss)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(FluxGetMotion.fastEaseOut(FluxGetMotion.OVERLAY_ENTER_MS)),
        exit = fadeOut(FluxGetMotion.fastEaseOut(FluxGetMotion.OVERLAY_EXIT_MS)),
        modifier = modifier.fillMaxSize()
    ) {
        val scrimColor = if (colors.isLight) {
            FluxGetGlassPalette.ScrimLight.copy(alpha = 0.28f)
        } else {
            FluxGetGlassPalette.ScrimDark.copy(alpha = 0.72f)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(if (centerAligned) Alignment.BottomCenter else Alignment.BottomEnd)
                    .padding(bottom = 78.dp),
                horizontalAlignment = if (centerAligned) Alignment.CenterHorizontally else Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                actions.forEachIndexed { index, action ->
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(180, delayMillis = (actions.lastIndex - index) * 35)) +
                            slideInVertically(
                                animationSpec = FluxGetMotion.popSpring(),
                                initialOffsetY = { (it * 0.6f).toInt() }
                            ) +
                            scaleIn(
                                animationSpec = FluxGetMotion.popSpring(),
                                initialScale = 0.88f
                            ),
                        exit = fadeOut(tween(110)) +
                            slideOutVertically(targetOffsetY = { it / 2 }) +
                            scaleOut(targetScale = 0.9f)
                    ) {
                        val pillInteraction = remember { MutableInteractionSource() }
                        val pillBg = if (action.emphasized) colors.buttonBackground else colors.cardBackground
                        val pillFg = if (action.emphasized) colors.buttonTextColor else colors.onSurface
                        val pillBorder = if (action.emphasized) null else BorderStroke(1.dp, colors.divider)
                        val iconBadgeBg = if (action.emphasized) colors.buttonTextColor.copy(alpha = 0.16f) else colors.surfaceVariant
                        Surface(
                            shape = RoundedCornerShape(FluxGetRadius.Card),
                            color = pillBg,
                            border = pillBorder,
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .fluxGetPressScale(pillInteraction)
                                .semantics { role = Role.Button }
                                .clickable(
                                    interactionSource = pillInteraction,
                                    indication = null,
                                    onClick = {
                                        onDismiss()
                                        action.onClick()
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    horizontalAlignment = if (centerAligned) Alignment.CenterHorizontally else Alignment.End
                                ) {
                                    Text(
                                        text = action.label,
                                        color = pillFg,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                    if (!action.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = action.subtitle,
                                            color = if (action.emphasized) pillFg.copy(alpha = 0.82f) else colors.secondaryText,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(iconBadgeBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = action.icon,
                                        contentDescription = null,
                                        tint = pillFg,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Close circle anchored cleanly where the + trigger sits
            val closeRotation by animateFloatAsState(
                targetValue = if (visible) 0f else -45f,
                animationSpec = FluxGetMotion.popSpring(),
                label = "overlayCloseRotation"
            )
            val closeInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = colors.cardBackground,
                border = BorderStroke(1.dp, colors.divider),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .align(if (centerAligned) Alignment.BottomCenter else Alignment.BottomEnd)
                    .size(56.dp)
                    .fluxGetPressScale(closeInteraction)
                    .semantics {
                        role = Role.Button
                        contentDescription = closeContentDescription
                    }
                    .clickable(
                        interactionSource = closeInteraction,
                        indication = null,
                        onClick = onDismiss
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer { rotationZ = closeRotation }
                    )
                }
            }
        }
    }
}

/**
 * Clean 1dp solid hairline divider.
 */
@Composable
fun FluxGlassDivider(
    modifier: Modifier = Modifier,
    color: Color = LocalFluxGetColors.current.divider
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

/**
 * Flat live status indicator dot honoring reduced motion (no ambient glow halo).
 */
@Composable
fun FluxGlassLiveDot(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    val reducedMotion = rememberReducedMotion()
    val alpha = if (active && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "fluxGlassLiveDot")
        val anim by transition.animateFloat(
            initialValue = 0.52f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = FluxGetMotion.PULSE_DOT_DURATION_MS),
                repeatMode = RepeatMode.Reverse
            ),
            label = "fluxGlassLiveDotAlpha"
        )
        anim
    } else if (active) {
        1f
    } else {
        0.55f
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer { this.alpha = alpha }
                .clip(CircleShape)
                .background(color)
        )
    }
}
