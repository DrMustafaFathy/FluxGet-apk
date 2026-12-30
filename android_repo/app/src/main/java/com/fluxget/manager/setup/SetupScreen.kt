package com.fluxget.manager.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.fluxget.manager.ui.LiveUpdatesGuideSheet
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import com.fluxget.manager.ui.theme.FluxGetMotion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.FluxGlassMeshBackground
import com.fluxget.manager.ui.FluxGetSwitch
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.util.ignoreErrors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.BreakIterator
import androidx.compose.ui.text.TextStyle
import com.fluxget.manager.ui.listscreen.ConfirmDialogConfig

internal data class PageMetrics(val wide: Boolean, val heroHeight: Dp) {
    val align: TextAlign get() = if (wide) TextAlign.Start else TextAlign.Center
}

internal val LocalSetupEntrance = staticCompositionLocalOf { true }

internal class SetupHaptics(private val feedback: HapticFeedback) {
    fun tick() = feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
    fun click() = feedback.performHapticFeedback(HapticFeedbackType.ContextClick)
    fun confirm() = feedback.performHapticFeedback(HapticFeedbackType.Confirm)
    fun reject() = feedback.performHapticFeedback(HapticFeedbackType.Reject)
    fun toggle(on: Boolean) = feedback.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
}

@Composable
internal fun rememberSetupHaptics(): SetupHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { SetupHaptics(feedback) }
}

@Composable
fun SetupScreen(activity: SetupActivity, state: SetupUiState) {
    val colors = LocalFluxGetColors.current
    val haptics = rememberSetupHaptics()
    val steps = state.steps

    val go: (Int) -> Unit = { target ->
        val next = target.coerceIn(0, steps.lastIndex)
        if (next != state.index) {
            haptics.click()
            state.animateEntrance = true
            state.index = next
        }
    }
    val goNext: () -> Unit = { go(state.index + 1) }
    BackHandler(enabled = state.index > 0) { go(state.index - 1) }

    var showLiveUpdatesGuide by remember { mutableStateOf(false) }
    var pendingLiveUpdatesGuide by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        activity.markNotificationsAsked()
        state.notificationsGranted = granted
        if (granted) {
            val prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity)
            if (!prefs.contains(com.fluxget.manager.downloads.DownloadAppearanceKeys.NOTIF_LIVE_UPDATE)) {
                prefs.edit().putBoolean(com.fluxget.manager.downloads.DownloadAppearanceKeys.NOTIF_LIVE_UPDATE, true).apply()
            }
            val allowed = com.fluxget.manager.downloads.DownloadNotificationHelper.canPostLiveUpdates(activity)
            state.liveUpdatesAllowed = allowed
            haptics.confirm()
            if (pendingLiveUpdatesGuide && com.fluxget.manager.downloads.DownloadNotificationHelper.supportsLiveUpdates() && !allowed) {
                showLiveUpdatesGuide = true
            }
        }
        pendingLiveUpdatesGuide = false
    }

    val onWelcomeContinue: () -> Unit = {
        if (state.consentChecked) {
            goNext()
        } else {
            haptics.reject()
            state.consentNudge++
        }
    }

    val onFinishSetup: () -> Unit = {
        activity.markNotificationsAsked()
        haptics.confirm()
        activity.finishSetup()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val hillHeight = when (steps[state.index.coerceIn(0, steps.lastIndex)]) {
            SetupStep.WELCOME -> 0.48f
            SetupStep.LOOK -> 0.42f
            SetupStep.SEARCH -> 0.36f
            else -> 0.44f
        }
        FluxGlassMeshBackground(
            hillHeightFraction = hillHeight,
            intensity = if (colors.isLight) 1.05f else 1.0f,
            showTopAura = true
        )
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Column(Modifier.fillMaxSize()) {
                EditorialTopBar(
                    stepIndex = state.index,
                    stepCount = steps.size,
                    showBack = state.index > 0,
                    onBack = { go(state.index - 1) }
                )
                AnimatedContent(
                    targetState = state.index,
                    transitionSpec = {
                        val forward = targetState > initialState
                        val sign = if (forward != rtl) 1 else -1
                        val enter = slideInHorizontally(FluxGetMotion.liquidSpring()) { full -> sign * full / 4 } +
                            fadeIn(FluxGetMotion.fastEaseOut(280)) +
                            scaleIn(FluxGetMotion.liquidSpring(), initialScale = 0.95f)
                        val exit = slideOutHorizontally(FluxGetMotion.fastEaseOut(220)) { full -> -sign * full / 5 } +
                            fadeOut(FluxGetMotion.fastEaseOut(160)) +
                            scaleOut(targetScale = 0.97f, animationSpec = FluxGetMotion.fastEaseOut(180))
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    },
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "setup_editorial_step"
                ) { target ->
                    val page = steps[target.coerceIn(0, steps.lastIndex)]
                    CompositionLocalProvider(LocalSetupEntrance provides state.animateEntrance) {
                        val scroll = state.scrollState(page)
                        when (page) {
                            SetupStep.WELCOME -> SetupEditorialWelcomePage(
                                activity = activity,
                                state = state,
                                scrollState = scroll,
                                onContinue = onWelcomeContinue
                            )
                            SetupStep.LOOK -> SetupEditorialLookPage(
                                activity = activity,
                                state = state,
                                scrollState = scroll,
                                onContinue = goNext
                            )
                            SetupStep.SEARCH -> SetupEditorialSearchPage(
                                state = state,
                                scrollState = scroll,
                                onContinue = goNext
                            )
                            SetupStep.NOTIFICATIONS -> SetupEditorialNotificationsPage(
                                state = state,
                                scrollState = scroll,
                                onAllowNotifications = {
                                    haptics.click()
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        pendingLiveUpdatesGuide = false
                                        ignoreErrors { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                    }
                                },
                                onAllowLiveUpdates = {
                                    haptics.click()
                                    if (!state.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        pendingLiveUpdatesGuide = true
                                        ignoreErrors { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                    } else if (com.fluxget.manager.downloads.DownloadNotificationHelper.supportsLiveUpdates() &&
                                        !com.fluxget.manager.downloads.DownloadNotificationHelper.canPostLiveUpdates(activity)
                                    ) {
                                        showLiveUpdatesGuide = true
                                    }
                                },
                                onFinish = onFinishSetup
                            )
                            else -> SetupEditorialWelcomePage(
                                activity = activity,
                                state = state,
                                scrollState = scroll,
                                onContinue = onWelcomeContinue
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLiveUpdatesGuide) {
        LiveUpdatesGuideSheet(
            onOpenSettings = {
                com.fluxget.manager.downloads.DownloadNotificationHelper.openLiveUpdatesSettings(activity)
            },
            onDismiss = { showLiveUpdatesGuide = false }
        )
    }
}

@Composable
internal fun rememberEntranceProgress(): Animatable<Float, AnimationVector1D> {
    val entrance = LocalSetupEntrance.current
    return remember { Animatable(if (entrance) 0f else 1f) }
}

@Composable
internal fun Modifier.rise(order: Int): Modifier {
    val progress = rememberEntranceProgress()
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(140L + order * 75L)
            progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 140f))
        }
    }
    return this.graphicsLayer {
        val v = progress.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * 36.dp.toPx()
    }
}

@Composable
internal fun SetupPage(
    metrics: PageMetrics,
    scrollState: ScrollState,
    hero: @Composable (Modifier) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    if (metrics.wide) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                hero(Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(24.dp))
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(vertical = 24.dp),
                    content = content
                )
            }
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            hero(
                Modifier
                    .fillMaxWidth()
                    .height(metrics.heroHeight)
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 16.dp),
                content = content
            )
        }
    }
}

@Composable
internal fun PageHeader(title: String, body: String, metrics: PageMetrics) {
    val colors = LocalFluxGetColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.ExtraBold,
        color = colors.onSurface,
        textAlign = metrics.align,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() }
            .rise(0)
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = body,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.secondaryText,
        textAlign = metrics.align,
        modifier = Modifier
            .fillMaxWidth()
            .rise(1)
    )
}

@Composable
internal fun SectionTitle(text: String, metrics: PageMetrics, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = colors.primary,
        textAlign = metrics.align,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
internal fun SetupCaptionText(text: String, metrics: PageMetrics, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalFluxGetColors.current.secondaryText,
        textAlign = metrics.align,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
    )
}

private fun graphemes(text: String): List<String> {
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    val parts = ArrayList<String>()
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        parts.add(text.substring(start, end))
        start = end
        end = iterator.next()
    }
    return parts
}

private fun isRtlText(text: String): Boolean = text.any {
    val d = Character.getDirectionality(it)
    d == Character.DIRECTIONALITY_RIGHT_TO_LEFT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RevealTitle(text: String, centered: Boolean) {
    val colors = LocalFluxGetColors.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val size = when {
            maxWidth < 330.dp -> 36.sp
            maxWidth < 420.dp -> 44.sp
            else -> 54.sp
        }
        val style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = size, lineHeight = size * 1.12f)
        val semanticsModifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = text
                heading()
            }
        if (isRtlText(text)) {
            Text(
                text = text,
                style = style,
                color = colors.onSurface,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                modifier = semanticsModifier.rise(1)
            )
        } else {
            val words = remember(text) { text.split(' ').filter { it.isNotEmpty() }.map { graphemes(it) } }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                FlowRow(
                    horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
                    modifier = semanticsModifier
                ) {
                    var order = 0
                    words.forEachIndexed { w, glyphs ->
                        Row {
                            glyphs.forEach { glyph ->
                                RevealGlyph(glyph, order++, style)
                            }
                            if (w < words.lastIndex) RevealGlyph(" ", order, style)
                        }
                    }
                }
            }
        }
    }

    if (showLiveUpdatesGuide) {
        LiveUpdatesGuideSheet(
            onOpenSettings = {
                com.fluxget.manager.downloads.DownloadNotificationHelper.openLiveUpdatesSettings(activity)
            },
            onDismiss = { showLiveUpdatesGuide = false }
        )
    }
}

@Composable
private fun RevealGlyph(glyph: String, order: Int, style: TextStyle) {
    val colors = LocalFluxGetColors.current
    val progress = rememberEntranceProgress()
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(260L + order * 70L)
            progress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 200f))
        }
    }
    Text(
        text = glyph,
        style = style,
        color = colors.onSurface,
        modifier = Modifier.graphicsLayer {
            val v = progress.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * 48.dp.toPx()
        }
    )
}

@Composable
internal fun IconTile(icon: ImageVector, selected: Boolean = false, size: Dp = 42.dp) {
    val colors = LocalFluxGetColors.current
    val container by animateColorAsState(if (selected) colors.primary else colors.primary.copy(alpha = 0.16f), label = "icon_tile_bg")
    val tint by animateColorAsState(if (selected) colors.onPrimary else colors.primary, label = "icon_tile_tint")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.31f))
            .background(container)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
internal fun FeatureRow(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.cardBackground)
            .padding(12.dp)
    ) {
        IconTile(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText
            )
        }
    }
}

@Composable
internal fun SetupToggleCard(
    icon: ImageVector,
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val container by animateColorAsState(
        if (checked) colors.primary.copy(alpha = 0.14f) else colors.cardBackground,
        label = "toggle_card_bg"
    )
    val stroke by animateColorAsState(
        if (checked) colors.primary else colors.divider,
        label = "toggle_card_stroke"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(if (checked) 2.dp else 1.dp, stroke, RoundedCornerShape(20.dp))
            .background(container)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 14.dp)
    ) {
        IconTile(icon, selected = checked)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText
            )
        }
        Spacer(Modifier.width(10.dp))
        FluxGetSwitch(checked = checked)
    }
}

@Composable
internal fun ChoiceCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val container by animateColorAsState(
        if (selected) colors.primary.copy(alpha = 0.14f) else colors.cardBackground,
        label = "choice_card_bg"
    )
    val stroke by animateColorAsState(
        if (selected) colors.primary else colors.divider,
        label = "choice_card_stroke"
    )
    val lift by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 300f), label = "choice_card_lift")
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = 1f + 0.03f * lift
                scaleY = 1f + 0.03f * lift
            }
            .clip(RoundedCornerShape(20.dp))
            .border(if (selected) 2.dp else 1.dp, stroke, RoundedCornerShape(20.dp))
            .background(container)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp)
        ) {
            preview()
            Spacer(Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) colors.onSurface else colors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(20.dp)
                .graphicsLayer {
                    scaleX = lift
                    scaleY = lift
                    alpha = lift.coerceIn(0f, 1f)
                }
                .clip(CircleShape)
                .background(colors.primary)
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
internal fun SetupActionButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    dimmed: Boolean = false,
    iconAtEnd: Boolean = false,
    minHeight: Dp = 48.dp
) {
    val colors = LocalFluxGetColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) FluxGetMotion.PRESS_SCALE else 1f,
        animationSpec = FluxGetMotion.tactileSpring(),
        label = "button_press"
    )
    val container by animateColorAsState(
        when {
            primary && dimmed -> colors.primary.copy(alpha = 0.38f)
            primary -> colors.primary
            else -> colors.cardBackground
        },
        label = "button_container"
    )
    val content by animateColorAsState(if (primary) colors.onPrimary else colors.onSurface, label = "button_content")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = minHeight)
            .clip(CircleShape)
            .background(container)
            .then(if (primary) Modifier else Modifier.border(1.dp, colors.divider, CircleShape))
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        if (icon != null && !iconAtEnd) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (icon != null && iconAtEnd) {
            Spacer(Modifier.width(8.dp))
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun StepDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    val description = stringResource(R.string.setup_step_counter, current + 1, count)
    val dense = count > 9
    val dot = if (dense) 6.dp else 7.dp
    val active = if (dense) 18.dp else 22.dp
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (dense) 4.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.clearAndSetSemantics { contentDescription = description }
    ) {
        repeat(count) { i ->
            val width by animateDpAsState(
                if (i == current) active else dot,
                spring(dampingRatio = 0.6f, stiffness = 320f),
                label = "dot_width"
            )
            val tint by animateColorAsState(
                when {
                    i == current -> colors.primary
                    i < current -> colors.primary.copy(alpha = 0.45f)
                    else -> colors.secondaryText.copy(alpha = 0.3f)
                },
                label = "dot_color"
            )
            Box(
                Modifier
                    .height(dot)
                    .width(width)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
    }
}

@Composable
private fun BackIconButton(onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val label = stringResource(R.string.back)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(colors.cardBackground)
            .border(1.dp, colors.divider, CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SetupBottomBar(
    step: SetupStep,
    index: Int,
    count: Int,
    nextLabel: String,
    nextPrimary: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val stacked = step == SetupStep.WELCOME || step == SetupStep.DONE
    val nextIcon = if (step == SetupStep.DONE) Icons.Rounded.Explore else Icons.AutoMirrored.Rounded.ArrowForward
    AnimatedContent(
        targetState = stacked,
        transitionSpec = { fadeIn(tween(300, delayMillis = 120)) togetherWith fadeOut(tween(160)) },
        modifier = Modifier.fillMaxWidth(),
        label = "setup_bar"
    ) { isStacked ->
        if (isStacked) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                StepDots(count, index)
                Spacer(Modifier.height(16.dp))
                SetupActionButton(
                    label = nextLabel,
                    icon = nextIcon,
                    iconAtEnd = step != SetupStep.DONE,
                    dimmed = !nextPrimary,
                    minHeight = 56.dp,
                    onClick = onNext,
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                )
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 420.dp
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Box(if (compact) Modifier else Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (compact) {
                            BackIconButton(onBack)
                        } else {
                            SetupActionButton(
                                label = stringResource(R.string.back),
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                primary = false,
                                onClick = onBack
                            )
                        }
                    }
                    Box(if (compact) Modifier.weight(1f) else Modifier, contentAlignment = Alignment.Center) {
                        StepDots(count, index, Modifier.padding(horizontal = 10.dp))
                    }
                    Box(if (compact) Modifier else Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        AnimatedContent(
                            targetState = nextLabel to nextPrimary,
                            transitionSpec = {
                                (fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.6f, stiffness = 320f), initialScale = 0.88f)) togetherWith fadeOut(tween(120))
                            },
                            contentAlignment = Alignment.CenterEnd,
                            label = "setup_next"
                        ) { (label, primary) ->
                            SetupActionButton(
                                label = label,
                                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                iconAtEnd = true,
                                primary = primary,
                                onClick = onNext
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLiveUpdatesGuide) {
        LiveUpdatesGuideSheet(
            onOpenSettings = {
                com.fluxget.manager.downloads.DownloadNotificationHelper.openLiveUpdatesSettings(activity)
            },
            onDismiss = { showLiveUpdatesGuide = false }
        )
    }
}
