package com.fluxget.manager.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import kotlinx.coroutines.delay

@Composable
fun FluxGetSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    var pulsing by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(checked) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        pulsing = true
        delay(95L)
        pulsing = false
    }

    val scaleX by animateFloatAsState(
        targetValue = if (pulsing) 1.05f else 1f,
        animationSpec = FluxGetMotion.tactileSpring(),
        label = "switchSquashX"
    )
    val scaleY by animateFloatAsState(
        targetValue = if (pulsing) 0.94f else 1f,
        animationSpec = FluxGetMotion.tactileSpring(),
        label = "switchSquashY"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.5f,
        animationSpec = tween(durationMillis = 120),
        label = "switchCheckScale"
    )

    Switch(
        checked = checked,
        onCheckedChange = null,
        modifier = modifier.graphicsLayer {
            this.scaleX = scaleX
            this.scaleY = scaleY
        },
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier
                        .size(SwitchDefaults.IconSize)
                        .graphicsLayer {
                            this.scaleX = checkScale
                            this.scaleY = checkScale
                        }
                )
            }
        } else null,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onPrimaryFixed,
            checkedTrackColor = colors.primary,
            checkedBorderColor = Color.Transparent,
            checkedIconColor = colors.primary,
            uncheckedThumbColor = colors.secondaryText,
            uncheckedTrackColor = colors.surfaceVariant,
            uncheckedBorderColor = colors.divider,
            uncheckedIconColor = colors.surfaceVariant,
            disabledCheckedThumbColor = colors.onPrimaryFixed.copy(alpha = 0.45f),
            disabledCheckedTrackColor = colors.primary.copy(alpha = 0.38f),
            disabledCheckedBorderColor = Color.Transparent,
            disabledCheckedIconColor = colors.primary.copy(alpha = 0.38f),
            disabledUncheckedThumbColor = colors.secondaryText.copy(alpha = 0.38f),
            disabledUncheckedTrackColor = colors.surfaceVariant.copy(alpha = 0.38f),
            disabledUncheckedBorderColor = colors.divider.copy(alpha = 0.38f),
            disabledUncheckedIconColor = colors.surfaceVariant.copy(alpha = 0.38f)
        )
    )
}
