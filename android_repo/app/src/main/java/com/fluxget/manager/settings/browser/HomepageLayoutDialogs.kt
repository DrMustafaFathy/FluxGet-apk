package com.fluxget.manager.settings.browser

import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.browser.home.HOMEPAGE_CUSTOM
import com.fluxget.manager.browser.home.HOMEPAGE_DESIGN_CUSTOM_GRADIENT
import com.fluxget.manager.browser.home.HOMEPAGE_DESIGN_GRADIENT
import com.fluxget.manager.browser.home.HOMEPAGE_DESIGN_IMAGE
import com.fluxget.manager.browser.home.HOMEPAGE_DESIGN_PLAIN
import com.fluxget.manager.browser.home.HOMEPAGE_DESIGN_SOLID
import com.fluxget.manager.browser.home.HOMEPAGE_FLUXGET
import com.fluxget.manager.browser.home.HOMEPAGE_SEARCH_ENGINE
import com.fluxget.manager.browser.home.normalizeCustomHomepageUrl
import com.fluxget.manager.settings.common.SettingsPickerOptionBottomSpacing
import com.fluxget.manager.settings.common.SettingsPickerOptionContentPadding
import com.fluxget.manager.ui.DefaultChip
import com.fluxget.manager.ui.SelectableCard
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetOutlinedTextField
import com.fluxget.manager.ui.FluxGetRadioButton
import com.fluxget.manager.ui.FluxGetSlider
import com.fluxget.manager.ui.theme.LocalFluxGetColors

private const val TITLE_MAX_LENGTH = 24

@Composable
private fun HomepageDialogFooter(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    FluxGetDialogFooter {
        FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
        FluxGetDialogButton(stringResource(R.string.action_ok), onClick = onConfirm)
    }
}

@Composable
fun HomepageChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var selected by remember(current) { mutableStateOf(current) }

    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(selected) } }
    ) {
        options.forEach { (key, label) ->
            val sel = selected == key
            SelectableCard(
                selected = sel, onClick = { selected = key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                FluxGetRadioButton(selected = sel)
                Text(
                    label, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)
                )
            }
        }
    }
}

@Composable
fun HomepageOrderDialog(
    title: String,
    keys: List<String>,
    enabled: Set<String>?,
    label: @Composable (String) -> String,
    icon: (String) -> ImageVector?,
    onConfirm: (List<String>, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var order by remember(keys) { mutableStateOf(keys) }
    var checked by remember(enabled) { mutableStateOf(enabled ?: keys.toSet()) }

    fun move(index: Int, delta: Int) {
        val target = index + delta
        if (target !in order.indices) return
        order = order.toMutableList().apply { add(target, removeAt(index)) }
    }

    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(order, checked) } }
    ) {
        order.forEachIndexed { index, key ->
            val isChecked = key in checked
            SelectableCard(
                selected = enabled != null && isChecked,
                onClick = { if (enabled != null) checked = if (isChecked) checked - key else checked + key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                if (enabled != null) {
                    FluxGetCheckbox(
                        checked = isChecked,
                        onCheckedChange = { checked = if (isChecked) checked - key else checked + key }
                    )
                }
                icon(key)?.let {
                    Icon(imageVector = it, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                }
                Text(
                    label(key), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)
                )
                IconButton(
                    onClick = { move(index, -1) },
                    enabled = index > 0,
                    modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.downloads_move_up),
                        tint = colors.iconTint
                    )
                }
                IconButton(
                    onClick = { move(index, 1) },
                    enabled = index < order.lastIndex,
                    modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.downloads_move_down),
                        tint = colors.iconTint
                    )
                }
            }
        }
    }
}

@Composable
fun HomepageSliderDialog(
    title: String,
    value: Int,
    range: IntRange,
    step: Int,
    valueLabel: @Composable (Int) -> String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var current by remember(value) { mutableIntStateOf(value.coerceIn(range.first, range.last)) }

    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(current) } }
    ) {
        Text(
            valueLabel(current), color = colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        FluxGetSlider(
            value = current.toFloat(),
            onValueChange = { raw ->
                current = (Math.round(raw / step) * step).coerceIn(range.first, range.last)
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun HomepageConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss, onConfirm) }
    ) {
        Text(message, color = colors.secondaryText, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
    }
}

@Composable
fun HomepageTitleDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var text by remember(current) { mutableStateOf(current) }

    FluxGetDialog(
        title = stringResource(R.string.homepage_title_text_title),
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(text.trim()) } }
    ) {
        FluxGetOutlinedTextField(
            value = text,
            onValueChange = { text = it.take(TITLE_MAX_LENGTH) },
            label = { Text(stringResource(R.string.homepage_title_text_hint)) },
            singleLine = true,
            supportingText = {
                Text(stringResource(R.string.homepage_title_text_helper), color = colors.secondaryText, fontSize = 12.sp)
            },
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
        )
    }
}

@Composable
fun HomepageDialog(
    current: String,
    currentCustomUrl: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var selected by remember(current) { mutableStateOf(current) }
    var urlText by remember(currentCustomUrl) { mutableStateOf(currentCustomUrl) }
    var urlError by remember { mutableStateOf(false) }

    data class HomepageOption(val key: String, val titleRes: Int, val descRes: Int, val isDefault: Boolean)
    val options = listOf(
        HomepageOption(HOMEPAGE_FLUXGET, R.string.homepage_fluxget, R.string.homepage_fluxget_desc, true),
        HomepageOption(HOMEPAGE_SEARCH_ENGINE, R.string.homepage_search_engine, R.string.homepage_search_engine_desc, false),
        HomepageOption(HOMEPAGE_CUSTOM, R.string.homepage_custom, R.string.homepage_custom_desc, false)
    )

    FluxGetDialog(
        title = stringResource(R.string.homepage_title),
        onDismiss = onDismiss,
        footer = {
            HomepageDialogFooter(onDismiss) {
                if (selected == HOMEPAGE_CUSTOM) {
                    val normalized = normalizeCustomHomepageUrl(urlText)
                    if (normalized == null) {
                        urlError = true
                    } else {
                        onConfirm(selected, normalized)
                    }
                } else {
                    onConfirm(selected, currentCustomUrl)
                }
            }
        }
    ) {
        options.forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel,
                onClick = {
                    selected = option.key
                    if (option.key != HOMEPAGE_CUSTOM) urlError = false
                },
                cardBackground = colors.surfaceVariant,
                primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding,
                bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                FluxGetRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(
                        stringResource(option.titleRes),
                        color = colors.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(option.descRes),
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                if (option.isDefault) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
        if (selected == HOMEPAGE_CUSTOM) {
            FluxGetOutlinedTextField(
                value = urlText,
                onValueChange = {
                    urlText = it
                    if (urlError) urlError = false
                },
                label = { Text(stringResource(R.string.homepage_custom_url_hint)) },
                singleLine = true,
                isError = urlError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                supportingText = {
                    Text(
                        stringResource(if (urlError) R.string.homepage_custom_url_error else R.string.homepage_custom_url_helper),
                        color = if (urlError) MaterialTheme.colorScheme.error else colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
fun HomepageDesignDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    var selected by remember(current) { mutableStateOf(current) }

    data class DesignOption(val key: String, val titleRes: Int, val descRes: Int, val isDefault: Boolean)
    val options = listOf(
        DesignOption(HOMEPAGE_DESIGN_GRADIENT, R.string.homepage_design_gradient, R.string.homepage_design_gradient_desc, false),
        DesignOption(HOMEPAGE_DESIGN_PLAIN, R.string.homepage_design_plain, R.string.homepage_design_plain_desc, true),
        DesignOption(HOMEPAGE_DESIGN_SOLID, R.string.homepage_design_solid, R.string.homepage_design_solid_desc, false),
        DesignOption(HOMEPAGE_DESIGN_CUSTOM_GRADIENT, R.string.homepage_design_custom_gradient, R.string.homepage_design_custom_gradient_desc, false),
        DesignOption(HOMEPAGE_DESIGN_IMAGE, R.string.homepage_design_image, R.string.homepage_design_image_desc, false)
    )

    FluxGetDialog(
        title = stringResource(R.string.homepage_design_title),
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(selected) } }
    ) {
        options.forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel,
                onClick = { selected = option.key },
                cardBackground = colors.surfaceVariant,
                primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding,
                bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                FluxGetRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(
                        stringResource(option.titleRes),
                        color = colors.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(option.descRes),
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                if (option.isDefault) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}

