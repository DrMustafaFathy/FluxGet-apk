package com.fluxget.manager.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fluxget.manager.R
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
fun FluxGetOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null
) {
    val state = rememberSyncedTextFieldState(value, onValueChange)
    OutlinedTextField(
        state = state,
        modifier = modifier,
        label = label?.let { content -> { content() } },
        placeholder = placeholder,
        enabled = enabled,
        readOnly = readOnly,
        isError = isError,
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minLines, maxLines),
        keyboardOptions = keyboardOptions,
        trailingIcon = trailingIcon,
        supportingText = supportingText,
        colors = fluxgetOutlinedTextFieldColors()
    )
}

@Composable
fun FluxGetOutlinedPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    passwordVisible: Boolean,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    val state = rememberSyncedTextFieldState(value, onValueChange)
    OutlinedSecureTextField(
        state = state,
        modifier = modifier,
        label = label?.let { content -> { content() } },
        isError = isError,
        textObfuscationMode = if (passwordVisible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        keyboardOptions = keyboardOptions,
        trailingIcon = trailingIcon,
        colors = fluxgetOutlinedTextFieldColors()
    )
}

@Composable
fun PasswordVisibilityToggle(visible: Boolean, onToggle: () -> Unit) {
    val colors = LocalFluxGetColors.current
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = stringResource(if (visible) R.string.backup_password_hide else R.string.backup_password_show),
            tint = colors.iconTint
        )
    }
}

@Composable
private fun fluxgetOutlinedTextFieldColors(): TextFieldColors {
    val colors = LocalFluxGetColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.onSurface,
        unfocusedTextColor = colors.onSurface,
        disabledTextColor = colors.onSurface,
        errorTextColor = colors.onSurface,
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.divider,
        disabledBorderColor = colors.divider,
        errorBorderColor = colors.colorError,
        cursorColor = colors.primary,
        errorCursorColor = colors.colorError,
        focusedLabelColor = colors.primary,
        unfocusedLabelColor = colors.secondaryText,
        disabledLabelColor = colors.secondaryText,
        errorLabelColor = colors.colorError,
        focusedTrailingIconColor = colors.iconTint,
        unfocusedTrailingIconColor = colors.iconTint,
        disabledTrailingIconColor = colors.iconTint,
        errorTrailingIconColor = colors.colorError
    )
}
