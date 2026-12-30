package com.fluxget.manager.ui

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import com.fluxget.manager.ui.theme.FluxGetIncognitoColors
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.ui.theme.rememberReducedMotion
import com.fluxget.manager.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Android 17 frosted glass surface modifier.
 * Combines translucent tinted glass fill, subtle vertical inner sheen,
 * and a crisp top-to-bottom specular hairline rim border.
 */
@Composable
fun Modifier.fluxGlassSurface(
    shape: Shape = RoundedCornerShape(FluxGetRadius.Large),
    strong: Boolean = false,
    tintOverride: Color? = null,
    borderAlphaMultiplier: Float = 1f,
    elevation: Dp = 0.dp
): Modifier {
    val colors = LocalFluxGetColors.current
    val fillColor = tintOverride ?: if (strong) colors.glassSurfaceStrong else colors.glassSurface
    val sheenTop = if (colors.isLight) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.08f)
    val rimTop = colors.glassSpecularTop.copy(alpha = (colors.glassSpecularTop.alpha * borderAlphaMultiplier).coerceIn(0f, 1f))
    val rimBottom = colors.glassSpecularBottom.copy(alpha = (colors.glassSpecularBottom.alpha * borderAlphaMultiplier).coerceIn(0f, 1f))
    val ambient = colors.primary.copy(alpha = if (colors.isLight) 0.14f else 0.24f)

    return this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = ambient,
                    spotColor = ambient,
                    clip = false
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(fillColor)
        .background(Brush.verticalGradient(listOf(sheenTop, Color.Transparent)))
        .border(
            BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(rimTop, rimBottom))
            ),
            shape = shape
        )
}

/**
 * Real GPU backdrop blur modifier for content underneath glass overlays (API 31+).
 * Gracefully scales to a crisp translucent dim on API 26-30.
 */
fun Modifier.fluxGlassBackdropBlur(
    radiusDp: Dp,
    enabled: Boolean = true
): Modifier {
    if (!enabled || radiusDp <= 0.dp) return this
    return this.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val px = radiusDp.toPx().coerceAtLeast(1f)
            renderEffect = RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP).asComposeRenderEffect()
        }
    }
}

/**
 * Living animated fluid hill/mesh canvas inspired by modern Android 17 glass visuals
 * and Video 2's undulating organic waves. GPU-only Canvas draw with reduced-motion support.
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
    val reducedMotion = rememberReducedMotion()
    val phase = if (reducedMotion) {
        0.18f
    } else {
        val transition = rememberInfiniteTransition(label = "fluxGlassMesh")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = FluxGetMotion.MESH_LOOP_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "fluxGlassMeshPhase"
        )
        anim
    }

    val baseBg = colors.background
    val meshHighlight = if (isIncognito) FluxGetIncognitoColors.MeshHighlight else colors.meshHighlight
    val meshPrimary = if (isIncognito) FluxGetIncognitoColors.MeshPrimary else colors.meshPrimary
    val meshSecondary = if (isIncognito) FluxGetIncognitoColors.MeshSecondary else colors.meshSecondary
    val alphaScale = (if (colors.isLight) 0.72f else 0.46f) * intensity.coerceIn(0f, 1.5f)
    val isLight = colors.isLight

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        val w = size.width
        val h = size.height
        val rad = phase * (2f * PI.toFloat())
        val waveA = sin(rad)
        val waveB = cos(rad * 1.0f + 0.9f)
        val waveC = sin(rad * 2.0f + 1.6f)

        if (showTopAura) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        meshPrimary.copy(alpha = (if (isLight) 0.16f else 0.22f) * intensity.coerceIn(0f, 1.2f)),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.20f + 0.10f * waveA), h * 0.08f),
                    radius = w * 0.85f
                ),
                center = Offset(w * (0.20f + 0.10f * waveA), h * 0.08f),
                radius = w * 0.85f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        meshHighlight.copy(alpha = (if (isLight) 0.14f else 0.11f) * intensity.coerceIn(0f, 1.2f)),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.82f + 0.08f * waveB), h * 0.14f),
                    radius = w * 0.70f
                ),
                center = Offset(w * (0.82f + 0.08f * waveB), h * 0.14f),
                radius = w * 0.70f
            )
        }

        // Back organic hill (cerulean / indigo)
        val baseY = h * (1f - hillHeightFraction)
        val backPath = Path().apply {
            moveTo(-w * 0.08f, h)
            lineTo(-w * 0.08f, baseY + h * (0.14f + 0.03f * waveB))
            cubicTo(
                w * (0.22f + 0.05f * waveA), baseY - h * (0.04f + 0.03f * waveC),
                w * (0.58f - 0.06f * waveB), baseY + h * (0.11f - 0.03f * waveA),
                w * 1.08f, baseY + h * (0.04f + 0.04f * waveB)
            )
            lineTo(w * 1.08f, h)
            close()
        }
        drawPath(
            path = backPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    meshPrimary.copy(alpha = alphaScale * 0.85f),
                    meshSecondary.copy(alpha = alphaScale * 0.65f),
                    baseBg
                ),
                startY = baseY - h * 0.06f,
                endY = h
            )
        )

        // Glowing luminous crest hill (lime-mist light / emerald-indigo dark)
        val crestPath = Path().apply {
            moveTo(-w * 0.05f, h)
            lineTo(-w * 0.05f, baseY + h * (0.22f - 0.02f * waveA))
            cubicTo(
                w * (0.26f - 0.04f * waveB), baseY + h * (0.06f + 0.02f * waveA),
                w * (0.48f + 0.05f * waveA), baseY - h * (0.06f - 0.03f * waveB),
                w * (0.76f - 0.03f * waveC), baseY + h * (0.09f + 0.02f * waveB)
            )
            cubicTo(
                w * 0.88f, baseY + h * 0.14f,
                w * 0.96f, baseY + h * 0.12f,
                w * 1.05f, baseY + h * 0.15f
            )
            lineTo(w * 1.05f, h)
            close()
        }
        drawPath(
            path = crestPath,
            brush = Brush.radialGradient(
                colors = listOf(
                    meshHighlight.copy(alpha = alphaScale * 0.88f),
                    meshPrimary.copy(alpha = alphaScale * 0.48f),
                    Color.Transparent
                ),
                center = Offset(w * (0.48f + 0.05f * waveA), baseY + h * 0.02f),
                radius = maxOf(w * 0.62f, h * 0.34f)
            )
        )

        // Soft front atmospheric veil so foreground text/cards stay ultra legible
        val frontPath = Path().apply {
            moveTo(-w * 0.05f, h)
            lineTo(-w * 0.05f, baseY + h * (0.28f + 0.02f * waveB))
            cubicTo(
                w * 0.25f, baseY + h * (0.16f + 0.03f * waveA),
                w * (0.68f + 0.04f * waveB), baseY + h * (0.24f - 0.02f * waveC),
                w * 1.05f, baseY + h * (0.18f + 0.02f * waveA)
            )
            lineTo(w * 1.05f, h)
            close()
        }
        drawPath(
            path = frontPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    meshSecondary.copy(alpha = alphaScale * 0.32f),
                    baseBg.copy(alpha = if (isLight) 0.78f else 0.72f),
                    baseBg
                ),
                startY = baseY + h * 0.14f,
                endY = h
            )
        )

        // Subtle atmospheric film highlights for tactile depth
        val orbAlpha = (if (isLight) 0.18f else 0.12f) * intensity.coerceIn(0f, 1.2f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = orbAlpha), Color.Transparent),
                center = Offset(w * (0.50f + 0.04f * waveA), baseY + h * 0.06f),
                radius = w * 0.32f
            ),
            center = Offset(w * (0.50f + 0.04f * waveA), baseY + h * 0.06f),
            radius = w * 0.32f
        )
    }
}

/**
 * Stacked glossy vibrant glass card inspired by Video 1 frame 00:09.
 * Used for hero metrics, summary decks, and stacked active strips.
 */
@Composable
fun FluxGlassStackedCard(
    accentStart: Color,
    accentEnd: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(FluxGetRadius.CardHero),
    sparklinePoints: List<Float> = emptyList(),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    content: @Composable BoxScope.() -> Unit
) {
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
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = accentStart.copy(alpha = 0.28f),
                spotColor = accentStart.copy(alpha = 0.34f),
                clip = false
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(accentStart, lerp(accentStart, accentEnd, 0.72f), accentEnd)
                )
            )
            .drawBehind {
                // Glossy top specular sheen
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.52f
                    )
                )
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
                        color = contentColor.copy(alpha = 0.50f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
            .border(
                BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f))
                    )
                ),
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

/**
 * Compact pill stat badge used on glossy hero cards and live indicators.
 */
@Composable
fun FluxGlassBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.White.copy(alpha = 0.22f),
    contentColor: Color = Color.White,
    leadingDotColor: Color? = null,
    leadingIcon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .border(BorderStroke(1.dp, contentColor.copy(alpha = 0.16f)), CircleShape)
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
 * Dramatic frosted glass blur-backdrop action overlay inspired by
 * Video 1 frame 00:01 (stacked crisp white action pills) and
 * Video 2 frames 00:07-00:11 (morphing X close button over blurred canvas).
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
            FluxGetGlassPalette.ScrimLight.copy(alpha = 0.62f)
        } else {
            FluxGetGlassPalette.ScrimDark.copy(alpha = 0.66f)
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        val pillBg = when {
                            action.emphasized -> colors.primary
                            colors.isLight -> Color.White.copy(alpha = 0.96f)
                            else -> Color.White.copy(alpha = 0.94f)
                        }
                        val pillFg = when {
                            action.emphasized -> colors.onPrimary
                            else -> FluxGetGlassPalette.CardStackInkDark
                        }
                        Surface(
                            shape = RoundedCornerShape(FluxGetRadius.Large),
                            color = pillBg,
                            shadowElevation = 12.dp,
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
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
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
                                            color = pillFg.copy(alpha = 0.68f),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(pillFg.copy(alpha = 0.10f)),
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
                color = if (colors.isLight) colors.meshHighlight else Color.White,
                shadowElevation = 14.dp,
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
                        tint = FluxGetGlassPalette.CardStackInkDark,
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
 * Clean 1dp glass hairline divider.
 */
@Composable
fun FluxGlassDivider(
    modifier: Modifier = Modifier,
    color: Color = LocalFluxGetColors.current.divider.copy(alpha = 0.55f)
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

/**
 * Live emerald / active pulsing indicator dot honoring reduced motion.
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
            initialValue = 0.48f,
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
        0.45f
    }

    Box(
        modifier = modifier
            .size(size + 8.dp)
            .drawBehind {
                if (active) {
                    drawCircle(
                        color = color.copy(alpha = 0.28f * alpha),
                        radius = this.size.minDimension / 2f
                    )
                }
            },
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
