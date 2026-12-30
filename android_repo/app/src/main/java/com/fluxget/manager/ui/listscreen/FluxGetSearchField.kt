package com.fluxget.manager.ui.listscreen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.fluxget.manager.R
import com.fluxget.manager.ui.rememberSyncedTextFieldState
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
fun RowScope.FluxGetSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    onClose: () -> Unit,
    autoFocus: Boolean = true
) {
    val colors = LocalFluxGetColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val state = rememberSyncedTextFieldState(query, onQueryChange)

    LaunchedEffect(Unit) {
        if (autoFocus) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { keyboardController?.hide() },
        decorator = TextFieldDecorator { inner ->
            if (state.text.isEmpty()) {
                Text(hint, color = colors.secondaryText, style = MaterialTheme.typography.bodyLarge)
            }
            inner()
        },
        modifier = Modifier.weight(1f).padding(start = 4.dp, end = 4.dp).focusRequester(focusRequester)
    )
    IconButton(onClick = onClose) {
        Icon(
            Icons.Rounded.Close,
            contentDescription = stringResource(R.string.action_close_search),
            tint = colors.iconTint
        )
    }
}
