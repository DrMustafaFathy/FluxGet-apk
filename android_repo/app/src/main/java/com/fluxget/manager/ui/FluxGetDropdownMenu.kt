package com.fluxget.manager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.fluxget.manager.ui.listscreen.PopupShape
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
fun FluxGetDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalFluxGetColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
        scrollState = scrollState,
        shape = PopupShape,
        containerColor = colors.popupBackground,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, colors.popupStroke),
        content = content
    )
}

@Composable
fun FluxGetDropdownTextItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label, color = LocalFluxGetColors.current.popupText) }, onClick = onClick)
}
