package com.fluxget.manager.ui
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetPressScale
import android.view.View
import androidx.compose.material.icons.rounded.Check

@Composable
fun SelectableCard(
    selected: Boolean,
    onClick: () -> Unit,
    cardBackground: Color,
    primary: Color,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 16.dp,
    bottomSpacing: Dp = 10.dp,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomSpacing)
            .fluxGetPressScale(interactionSource)
            .alpha(if (selected) 1.0f else 0.85f)
            .semantics { this.selected = selected },
        shape = RoundedCornerShape(FluxGetRadius.Medium),
        colors = CardDefaults.cardColors(containerColor = cardBackground),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) primary else colors.divider
        )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun RowScope.CheckSlot(visible: Boolean, tint: Color) {
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        if (visible) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = tint
            )
        }
    }
}

@Composable
fun SectionLabel(text: String, primary: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = primary,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
    )
}

@Composable
fun FluxGetPrimaryButton(
    text: String,
    onClick: () -> Unit,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    textColor: Color = Color.Unspecified
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .fluxGetPressScale(interactionSource)
            .alpha(if (enabled) 1.0f else 0.5f),
        shape = RoundedCornerShape(FluxGetRadius.Large),
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor,
            disabledContainerColor = backgroundColor
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = textColor)
    }
}

@Composable
fun DefaultChip(text: String, color: Color, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    Box(
        modifier
            .clip(RoundedCornerShape(FluxGetRadius.Tile))
            .background(colors.surfaceVariant)
            .border(1.dp, color, RoundedCornerShape(FluxGetRadius.Tile))
    ) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun DrawableImage(drawableRes: Int, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx -> View(ctx) },
        update = { view -> view.background = ContextCompat.getDrawable(view.context, drawableRes) },
        modifier = modifier
    )
}
