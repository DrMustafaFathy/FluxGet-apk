package com.fluxget.manager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.fluxget.manager.R
import com.fluxget.manager.base.FluxGetActivity
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetContrastInkFor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val FluxGetDialogContentMaxHeight = 440.dp

private val FluxGetDialogChromeHeight = 140.dp

enum class FluxGetDialogButtonStyle {
    DEFAULT,
    PRIMARY,
    DESTRUCTIVE
}

@Composable
internal fun FluxGetDialogStatusBarEffect() {
    val view = LocalView.current
    val context = LocalContext.current
    val systemBars = LocalSystemBars.current

    DisposableEffect(Unit) {
        val activity = context as? FluxGetActivity
        activity?.trackDialogShown()
        onDispose { activity?.trackDialogDismissed() }
    }

    DisposableEffect(systemBars) {
        (view.parent as? DialogWindowProvider)?.window?.let(systemBars::applyTo)
        onDispose {}
    }
}

fun Modifier.scrollToSelection(scrollState: ScrollState, selected: Boolean): Modifier = composed {
    val coroutineScope = rememberCoroutineScope()
    var hasScrolled by remember { mutableStateOf(false) }
    if (selected) {
        onGloballyPositioned { coordinates ->
            if (!hasScrolled) {
                hasScrolled = true
                val targetY = coordinates.positionInParent().y.roundToInt().coerceAtLeast(0)
                coroutineScope.launch { scrollState.scrollTo(targetY) }
            }
        }
    } else this
}

@Composable
private fun DialogEntranceBox(content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(FluxGetMotion.DIALOG_ENTER_MS, easing = FastOutSlowInEasing),
        label = "dialogAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.94f,
        animationSpec = tween(FluxGetMotion.DIALOG_ENTER_MS, easing = FastOutSlowInEasing),
        label = "dialogScale"
    )
    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha
            this.scaleX = scale
            this.scaleY = scale
        }
    ) {
        content()
    }
}

@Composable
fun FluxGetDialogFooter(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun FluxGetDialogButton(
    label: String,
    enabled: Boolean = true,
    color: Color = LocalFluxGetColors.current.primary,
    style: FluxGetDialogButtonStyle = FluxGetDialogButtonStyle.DEFAULT,
    onClick: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    when (style) {
        FluxGetDialogButtonStyle.DEFAULT -> {
            TextButton(onClick = onClick, enabled = enabled) {
                Text(
                    label,
                    color = if (enabled) color else colors.secondaryText,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
        FluxGetDialogButtonStyle.PRIMARY -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimaryFixed,
                    disabledContainerColor = colors.surfaceVariant,
                    disabledContentColor = colors.secondaryText
                )
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
        FluxGetDialogButtonStyle.DESTRUCTIVE -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.colorErrorContainer,
                    contentColor = colors.colorOnErrorContainer,
                    disabledContainerColor = colors.surfaceVariant,
                    disabledContentColor = colors.secondaryText
                )
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

@Composable
fun HoldToConfirmButton(
    label: String,
    enabled: Boolean = true,
    durationMs: Int = FluxGetMotion.HOLD_DELETE_MS,
    containerColor: Color = LocalFluxGetColors.current.colorErrorContainer,
    fillColor: Color = LocalFluxGetColors.current.colorError,
    contentColor: Color = LocalFluxGetColors.current.colorOnErrorContainer,
    modifier: Modifier = Modifier,
    onConfirmed: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (holding) FluxGetMotion.PRESS_SCALE else 1f,
        animationSpec = tween(FluxGetMotion.PRESS_DURATION_MS, easing = FastOutSlowInEasing),
        label = "holdButtonScale"
    )
    val shape = RoundedCornerShape(FluxGetRadius.Medium)
    val resolvedContent = if (progress.value > 0.55f) fluxGetContrastInkFor(fillColor) else contentColor

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(FluxGetMinTouchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (enabled) containerColor else LocalFluxGetColors.current.surfaceVariant)
            .pointerInput(enabled, durationMs) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        holding = true
                        val job = scope.launch {
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
                            )
                            if (progress.value >= 0.999f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onConfirmed()
                            }
                        }
                        tryAwaitRelease()
                        holding = false
                        job.cancel()
                        if (progress.value < 0.999f) {
                            scope.launch {
                                progress.animateTo(0f, tween(160, easing = FastOutSlowInEasing))
                            }
                        }
                    }
                )
            }
    ) {
        if (progress.value > 0f) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                    .background(fillColor)
            )
        }
        Text(
            text = label,
            color = if (enabled) resolvedContent else LocalFluxGetColors.current.secondaryText,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
    }
}

@Composable
fun FluxGetDialogCancelFooter(onDismiss: () -> Unit) {
    FluxGetDialogFooter {
        FluxGetDialogButton(
            label = stringResource(R.string.action_cancel),
            color = LocalFluxGetColors.current.secondaryText,
            onClick = onDismiss
        )
    }
}

@Composable
fun FluxGetDialogActionFooter(
    onCancel: () -> Unit,
    positiveLabel: String,
    onPositive: () -> Unit,
    positiveEnabled: Boolean = true,
    cancelLabel: String = stringResource(R.string.action_cancel)
) {
    FluxGetDialogFooter {
        FluxGetDialogButton(
            label = cancelLabel,
            color = LocalFluxGetColors.current.secondaryText,
            onClick = onCancel
        )
        FluxGetDialogButton(
            label = positiveLabel,
            enabled = positiveEnabled,
            style = FluxGetDialogButtonStyle.PRIMARY,
            onClick = onPositive
        )
    }
}

@Composable
fun FluxGetDialog(
    title: String,
    onDismiss: () -> Unit,
    cancelable: Boolean = true,
    footer: @Composable () -> Unit = { FluxGetDialogCancelFooter(onDismiss) },
    scrollState: ScrollState = rememberScrollState(),
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalFluxGetColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = true,
            dismissOnBackPress = cancelable,
            dismissOnClickOutside = cancelable
        )
    ) {
        FluxGetDialogStatusBarEffect()
        DialogEntranceBox {
            BoxWithConstraints {
                val maxContentHeight = (maxHeight - FluxGetDialogChromeHeight)
                    .coerceIn(0.dp, FluxGetDialogContentMaxHeight)
                Surface(
                    shape = RoundedCornerShape(if (compact) FluxGetRadius.Large else FluxGetRadius.Sheet),
                    color = colors.cardBackground,
                    border = BorderStroke(1.dp, colors.divider),
                    tonalElevation = 0.dp
                ) {
                    Column {
                        Text(
                            title,
                            color = colors.onSurface,
                            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            modifier = if (compact) {
                                Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)
                            } else {
                                Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 8.dp)
                            }
                        )
                        Column(
                            Modifier
                                .heightIn(max = maxContentHeight)
                                .verticalScroll(scrollState)
                                .padding(horizontal = 8.dp)
                        ) { content() }
                        footer()
                    }
                }
            }
        }
    }
}

@Composable
fun FluxGetTitlelessDialog(
    onDismiss: () -> Unit,
    cancelable: Boolean = true,
    footer: @Composable () -> Unit = { FluxGetDialogCancelFooter(onDismiss) },
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalFluxGetColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = true,
            dismissOnBackPress = cancelable,
            dismissOnClickOutside = cancelable
        )
    ) {
        FluxGetDialogStatusBarEffect()
        DialogEntranceBox {
            BoxWithConstraints {
                val maxContentHeight = (maxHeight - FluxGetDialogChromeHeight)
                    .coerceIn(0.dp, FluxGetDialogContentMaxHeight)
                Surface(
                    shape = RoundedCornerShape(FluxGetRadius.Sheet),
                    color = colors.cardBackground,
                    border = BorderStroke(1.dp, colors.divider),
                    tonalElevation = 0.dp
                ) {
                    Column {
                        Column(
                            Modifier
                                .heightIn(max = maxContentHeight)
                                .verticalScroll(scrollState)
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) { content() }
                        footer()
                    }
                }
            }
        }
    }
}
