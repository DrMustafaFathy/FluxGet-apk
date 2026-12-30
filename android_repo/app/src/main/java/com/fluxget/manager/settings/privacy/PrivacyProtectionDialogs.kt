package com.fluxget.manager.settings.privacy

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.settings.common.SettingsPickerOptionBottomSpacing
import com.fluxget.manager.settings.common.SettingsPickerOptionContentPadding
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.SelectableCard
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
internal fun ClearOnExitDialog(
    history: Boolean,
    cookies: Boolean,
    cache: Boolean,
    tabs: Boolean,
    onConfirm: (history: Boolean, cookies: Boolean, cache: Boolean, tabs: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var historyChecked by remember(history) { mutableStateOf(history) }
    var cookiesChecked by remember(cookies) { mutableStateOf(cookies) }
    var cacheChecked by remember(cache) { mutableStateOf(cache) }
    var tabsChecked by remember(tabs) { mutableStateOf(tabs) }

    FluxGetDialog(
        title = stringResource(R.string.clear_on_exit_items_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                FluxGetDialogButton(stringResource(R.string.action_ok)) { onConfirm(historyChecked, cookiesChecked, cacheChecked, tabsChecked) }
            }
        }
    ) {
        CheckOption(R.string.clear_on_exit_history, historyChecked) { historyChecked = it }
        CheckOption(R.string.clear_on_exit_cookies, cookiesChecked) { cookiesChecked = it }
        CheckOption(R.string.clear_on_exit_cache, cacheChecked) { cacheChecked = it }
        CheckOption(R.string.clear_on_exit_tabs, tabsChecked) { tabsChecked = it }
    }
}

@Composable
private fun CheckOption(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalFluxGetColors.current
    SelectableCard(
        selected = checked, onClick = { onChange(!checked) },
        cardBackground = colors.surfaceVariant, primary = colors.primary,
        contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
    ) {
        FluxGetCheckbox(checked = checked, onCheckedChange = onChange)
        Text(
            stringResource(label),
            color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
