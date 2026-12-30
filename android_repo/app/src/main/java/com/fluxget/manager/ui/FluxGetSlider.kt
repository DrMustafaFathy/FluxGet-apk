package com.fluxget.manager.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FluxGetSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val active = isPressed || isDragged

    val thumbSize by animateDpAsState(
        targetValue = if (active) 24.dp else 20.dp,
        animationSpec = tween(durationMillis = 120),
        label = "fluxget_slider_thumb"
    )
    val trackHeight by animateDpAsState(
        targetValue = if (active) 8.dp else 6.dp,
        animationSpec = tween(durationMillis = 120),
        label = "fluxget_slider_track"
    )

    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    state.value = value

    val activeTrackColor = if (enabled) colors.primary else colors.primary.copy(alpha = 0.38f)
    val inactiveTrackColor = if (enabled) colors.onSurface.copy(alpha = 0.14f) else colors.onSurface.copy(alpha = 0.08f)
    val thumbFill = if (enabled) colors.surface else colors.surface.copy(alpha = 0.7f)
    val thumbRing = if (enabled) colors.primary else colors.primary.copy(alpha = 0.38f)

    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interactionSource,
        colors = SliderDefaults.colors(
            thumbColor = thumbRing,
            activeTrackColor = activeTrackColor,
            activeTickColor = Color.Transparent,
            inactiveTrackColor = inactiveTrackColor,
            inactiveTickColor = Color.Transparent
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .shadow(
                        elevation = if (active && enabled) 6.dp else 2.dp,
                        shape = CircleShape,
                        clip = false
                    )
                    .clip(CircleShape)
                    .background(thumbFill)
                    .border(
                        width = if (active) 3.5.dp else 3.dp,
                        color = thumbRing,
                        shape = CircleShape
                    )
            )
        },
        track = { sliderState ->
            val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
            val fraction = ((sliderState.value - valueRange.start) / rangeSpan).coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
            ) {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = inactiveTrackColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = radius
                )
                val activeWidth = size.width * fraction
                if (activeWidth > 0f) {
                    drawRoundRect(
                        color = activeTrackColor,
                        topLeft = Offset.Zero,
                        size = Size(activeWidth, size.height),
                        cornerRadius = radius
                    )
                }
            }
        }
    )
}
