package com.fluxget.manager.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.ThemeSwatchUtils
import com.fluxget.manager.ui.fluxGlassSurface
import com.fluxget.manager.ui.theme.FluxGetGlassPalette
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetMonoStyle
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetPressScale
import com.fluxget.manager.ui.theme.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun EditorialTopBar(
    stepIndex: Int,
    stepCount: Int,
    showBack: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .heightIn(min = FluxGetMinTouchTarget)
    ) {
        AnimatedContent(
            targetState = showBack,
            transitionSpec = {
                (fadeIn(FluxGetMotion.fastEaseOut(180)) + scaleIn(FluxGetMotion.popSpring(), initialScale = 0.85f)) togetherWith
                    (fadeOut(FluxGetMotion.fastEaseOut(140)) + scaleOut(FluxGetMotion.fastEaseOut(140), targetScale = 0.85f))
            },
            label = "editorial_back"
        ) { visible ->
            if (visible) {
                EditorialBackButton(onClick = onBack)
            } else {
                Spacer(Modifier.size(FluxGetMinTouchTarget))
            }
        }
        Spacer(Modifier.width(12.dp))
        EditorialProgressBar(
            count = stepCount,
            current = stepIndex,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Spacer(Modifier.size(FluxGetMinTouchTarget))
    }
}

@Composable
private fun EditorialBackButton(onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val interaction = remember { MutableInteractionSource() }
    val label = stringResource(R.string.back)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(FluxGetMinTouchTarget)
            .fluxGetPressScale(interaction)
            .fluxGlassSurface(shape = CircleShape, strong = true)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick
            )
            .semantics { contentDescription = label }
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = null,
            tint = colors.onSurface,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun EditorialProgressBar(count: Int, current: Int, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    val description = stringResource(R.string.setup_step_counter, current + 1, count)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.clearAndSetSemantics { contentDescription = description }
    ) {
        repeat(count) { i ->
            val fill by animateFloatAsState(
                targetValue = if (i <= current) 1f else 0f,
                animationSpec = FluxGetMotion.liquidSpring(),
                label = "editorial_progress_$i"
            )
            Box(
                modifier = Modifier
                    .weight(if (i == current) 1.4f else 1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.divider)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fill.coerceIn(0f, 1f))
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (i <= current) colors.buttonBackground else Color.Transparent
                        )
                )
            }
        }
    }
}

@Composable
internal fun TwoToneHeadline(
    lead: String,
    accent: String,
    modifier: Modifier = Modifier,
    twoLines: Boolean = false
) {
    val colors = LocalFluxGetColors.current
    val text = remember(lead, accent, twoLines, colors.onSurface, colors.primary) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.onSurface)) {
                append(lead)
                append(if (twoLines) "\n" else " ")
            }
            withStyle(SpanStyle(color = colors.primary)) {
                append(accent)
            }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.headlineLarge.copy(
            fontWeight = FontWeight.Bold
        ),
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() }
    )
}

@Composable
internal fun EditorialActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingArrow: Boolean = false,
    dimmed: Boolean = false
) {
    val colors = LocalFluxGetColors.current
    val interaction = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        targetValue = if (dimmed) colors.surfaceVariant else colors.buttonBackground,
        animationSpec = FluxGetMotion.fastEaseOut(220),
        label = "editorial_cta_bg"
    )
    val content by animateColorAsState(
        targetValue = if (dimmed) colors.secondaryText else colors.buttonTextColor,
        animationSpec = FluxGetMotion.fastEaseOut(220),
        label = "editorial_cta_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (dimmed) colors.divider else colors.buttonBackground,
        animationSpec = FluxGetMotion.fastEaseOut(220),
        label = "editorial_cta_border"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .fluxGetPressScale(interaction)
            .clip(CircleShape)
            .background(container)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingArrow) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Flat geometric emblem centered within crisp orbital hairline rings.
 * Respects system reduced motion.
 */
@Composable
internal fun KineticSpectrumHero(modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    val dotPrimary = colors.buttonBackground
    val dotSecondary = colors.liveEmerald
    val reducedMotion = rememberReducedMotion()
    val phase = if (reducedMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "orbit_phase")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbit_phase_val"
        )
        anim
    }

    val divider = colors.divider
    val surfaceColor = colors.cardBackground

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(264.dp)
    ) {
        Canvas(modifier = Modifier.size(260.dp)) {
            val c = center
            val baseR = size.minDimension * 0.46f

            val radii = floatArrayOf(1.0f, 0.78f, 0.56f)
            val strokeAlphas = floatArrayOf(0.55f, 0.75f, 1.0f)
            for (i in radii.indices) {
                val r = baseR * radii[i]
                drawCircle(
                    color = divider.copy(alpha = strokeAlphas[i]),
                    radius = r,
                    center = c,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            val dot1Angle = phase
            val dot1Pos = androidx.compose.ui.geometry.Offset(
                c.x + cos(dot1Angle) * baseR * 0.78f,
                c.y + sin(dot1Angle) * baseR * 0.78f
            )
            drawCircle(
                color = dotPrimary,
                radius = 4.5.dp.toPx(),
                center = dot1Pos
            )
            val dot2Angle = -phase * 0.85f + 1.8f
            val dot2Pos = androidx.compose.ui.geometry.Offset(
                c.x + cos(dot2Angle) * baseR * 1.0f,
                c.y + sin(dot2Angle) * baseR * 1.0f
            )
            drawCircle(
                color = dotSecondary,
                radius = 3.5.dp.toPx(),
                center = dot2Pos
            )
        }

        // Solid flat emblem card displaying the two-tone Cobalt Pulse logo
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer {
                    translationY = if (reducedMotion) 0f else sin(phase) * 4.dp.toPx()
                }
                .fluxGlassSurface(
                    shape = RoundedCornerShape(FluxGetRadius.Sheet),
                    strong = true,
                    tintOverride = surfaceColor
                )
        ) {
            Image(
                painter = painterResource(R.drawable.ic_fluxget_logo),
                contentDescription = null,
                modifier = Modifier.size(58.dp)
            )
        }
    }
}

/**
 * Floating glass preview cards responding smoothly to theme selection (Light / Dark / System).
 * Uses zero hardcoded fake speed strings and honors reduced motion.
 */
@Composable
internal fun ThemeLivePreviewHero(
    selectedTheme: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    val drift = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "theme_preview_float")
        val anim by transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "preview_drift"
        )
        anim
    }
    val polarityShift by animateFloatAsState(
        targetValue = when (selectedTheme) {
            "light" -> 1f
            "dark" -> -1f
            else -> 0f
        },
        animationSpec = FluxGetMotion.liquidSpring(),
        label = "polarity_shift"
    )

    val oppositeMode = if (colors.isLight) "dark" else "light"
    val oppositeSwatch = remember(context, oppositeMode) {
        ThemeSwatchUtils.resolveSwatchColors(context, oppositeMode, "default")
    }
    val oppositeBg = Color(oppositeSwatch.bg)
    val oppositeSurface = Color(oppositeSwatch.surface)
    val oppositeInk = if (oppositeBg.luminance() > 0.5f) {
        FluxGetGlassPalette.CardStackInkDark
    } else {
        FluxGetGlassPalette.CardStackInkLight
    }

    val modeIcon = when (selectedTheme) {
        "light" -> Icons.Rounded.LightMode
        "dark" -> Icons.Rounded.DarkMode
        else -> Icons.Rounded.BrightnessAuto
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth()
    ) {
        // Back card showing opposite theme polarity peeking subtly
        MiniFluxGetPreviewCard(
            background = oppositeBg,
            surface = oppositeSurface,
            border = oppositeInk.copy(alpha = 0.16f),
            ink = oppositeInk,
            accent = colors.buttonBackground,
            accentInk = colors.buttonTextColor,
            progress = 0.42f,
            modifier = Modifier
                .width(178.dp)
                .graphicsLayer {
                    translationX = (-34f + polarityShift * 14f).dp.toPx()
                    translationY = (-14f - drift * 4f).dp.toPx()
                    rotationZ = -7f + polarityShift * 2f
                    alpha = 0.92f
                }
        )

        // Front live flat card reflecting active theme
        MiniFluxGetPreviewCard(
            background = colors.cardBackground,
            surface = colors.surfaceVariant,
            border = colors.divider,
            ink = colors.onSurface,
            accent = colors.buttonBackground,
            accentInk = colors.buttonTextColor,
            progress = 0.76f,
            badgeIcon = modeIcon,
            modifier = Modifier
                .width(198.dp)
                .graphicsLayer {
                    translationX = (22f + polarityShift * -6f).dp.toPx()
                    translationY = (12f + drift * 4f).dp.toPx()
                    rotationZ = 3f - polarityShift * 1.4f
                }
        )
    }
}

@Composable
private fun MiniFluxGetPreviewCard(
    background: Color,
    surface: Color,
    border: Color,
    ink: Color,
    accent: Color,
    accentInk: Color,
    progress: Float,
    modifier: Modifier = Modifier,
    badgeIcon: ImageVector? = null
) {
    val shape = RoundedCornerShape(FluxGetRadius.Sheet)
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Image(
                painter = painterResource(R.drawable.ic_fluxget_logo),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ink,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (badgeIcon != null) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = ink.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(surface)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = ink.copy(alpha = 0.55f),
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.setup_v2_preview_search),
                style = MaterialTheme.typography.labelSmall,
                color = ink.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FluxGetRadius.Card))
                .background(surface)
                .padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.setup_v2_preview_download),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${(progress * 100).roundToInt()}%",
                        color = accentInk,
                        maxLines = 1,
                        softWrap = false,
                        style = FluxGetMonoStyle.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    }
}

/**
 * Translucent glass halo wrapping a live download pill notification preview.
 * Respects reduced motion and smoothly confirms when granted.
 */
@Composable
internal fun LiveUpdateHaloHero(
    notificationsGranted: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val primary = colors.buttonBackground
    val primaryText = colors.primary
    val emerald = colors.liveEmerald
    val reducedMotion = rememberReducedMotion()
    val pulse: Float
    val progress: Float
    if (reducedMotion) {
        pulse = 0.5f
        progress = 0.68f
    } else {
        val transition = rememberInfiniteTransition(label = "live_halo")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "halo_pulse"
        )
        val prog by transition.animateFloat(
            initialValue = 0.36f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pill_progress"
        )
        pulse = p
        progress = prog
    }
    val effectiveProgress = if (notificationsGranted) 1f else progress
    val accent = if (notificationsGranted) emerald else primary
    val percentColor = if (notificationsGranted) emerald else primaryText

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth()
    ) {
        Canvas(modifier = Modifier.size(260.dp)) {
            val baseRadius = size.minDimension * 0.5f
            val rings = floatArrayOf(0.96f, 0.76f, 0.56f)
            val alphas = floatArrayOf(0.14f, 0.22f, 0.32f)
            for (i in rings.indices) {
                val r = baseRadius * rings[i] * (0.98f + pulse * 0.03f)
                drawCircle(
                    color = accent.copy(alpha = alphas[i] * 0.28f),
                    radius = r
                )
                drawCircle(
                    color = accent.copy(alpha = alphas[i]),
                    radius = r,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        // Flat solid live update pill notification preview
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .width(262.dp)
                .offset(y = (-2f + pulse * 4f).dp)
                .fluxGlassSurface(
                    shape = RoundedCornerShape(FluxGetRadius.Sheet),
                    strong = true
                )
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent)
            ) {
                AnimatedContent(
                    targetState = notificationsGranted,
                    transitionSpec = {
                        (fadeIn(FluxGetMotion.fastEaseOut(200)) + scaleIn(FluxGetMotion.popSpring(), initialScale = 0.6f)) togetherWith
                            fadeOut(FluxGetMotion.fastEaseOut(120))
                    },
                    label = "halo_pill_icon"
                ) { done ->
                    Icon(
                        imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.Download,
                        contentDescription = null,
                        tint = if (done) FluxGetGlassPalette.CardStackInkDark else colors.buttonTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.setup_preview_download_name),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${(effectiveProgress * 100).roundToInt()}%",
                        style = FluxGetMonoStyle.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = percentColor
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(colors.divider)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(effectiveProgress)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
            }
        }
    }
}
