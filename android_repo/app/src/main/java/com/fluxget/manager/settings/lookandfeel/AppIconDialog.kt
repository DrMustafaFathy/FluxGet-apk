package com.fluxget.manager.settings.lookandfeel

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.appicon.AppIcon
import com.fluxget.manager.settings.common.SettingsPickerOptionBottomSpacing
import com.fluxget.manager.settings.common.SettingsPickerOptionContentPadding
import com.fluxget.manager.ui.CheckSlot
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.SelectableCard
import com.fluxget.manager.ui.scrollToSelection
import com.fluxget.manager.ui.theme.LocalFluxGetColors

private val AppIconShape = RoundedCornerShape(30)

@Composable
fun AppIconPreview(icon: AppIcon, size: Dp, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    Box(
        modifier
            .size(size)
            .clip(AppIconShape)
            .background(colorResource(icon.backgroundRes))
            .border(1.dp, colors.divider, AppIconShape)
    ) {
        Image(
            painter = painterResource(icon.foregroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().scale(1.28f)
        )
    }
}

@Composable
fun AppIconDialog(current: AppIcon, onSelect: (AppIcon) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val scrollState = rememberScrollState()
    FluxGetDialog(title = stringResource(R.string.pref_app_icon_title), onDismiss = onDismiss, scrollState = scrollState) {
        Text(
            stringResource(R.string.app_icon_dialog_note),
            color = colors.secondaryText,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
        )
        AppIcon.entries.forEach { icon ->
            val selected = current == icon
            SelectableCard(
                selected = selected, onClick = { onSelect(icon) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                AppIconPreview(icon, 44.dp)
                Text(
                    stringResource(icon.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)
                )
                CheckSlot(selected, colors.primary)
            }
        }
    }
}
