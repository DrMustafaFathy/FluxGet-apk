package com.fluxget.manager.profiles

import com.fluxget.manager.ui.FluxGetDropdownMenu
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.settings.common.RowDivider
import com.fluxget.manager.settings.common.SettingsSection
import com.fluxget.manager.ui.AdaptiveWidthContainer
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.FluxGetColorSwatchGrid
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogActionFooter
import com.fluxget.manager.ui.FluxGetOutlinedTextField
import com.fluxget.manager.ui.FluxGetTopBar
import com.fluxget.manager.ui.listscreen.ListMenuItem
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetContrastInkFor

@Composable
internal fun ProfileAvatar(name: String, color: Int, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(Color(color)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "?",
            color = fluxGetContrastInkFor(Color(color)),
            fontSize = (sizeDp * 0.45f).sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun ProfilesScreen(
    profiles: List<BrowserProfile>,
    supported: Boolean,
    maxContentWidth: Dp?,
    onExit: () -> Unit,
    onCreate: (String, Int, Boolean) -> Unit,
    onUpdate: (String, String, Int, Boolean) -> Unit,
    onClearData: (BrowserProfile) -> Unit,
    onDelete: (BrowserProfile) -> ProfileDeleteResult,
    activeId: String,
    onSwitch: (String) -> Unit
) {
    val colors = LocalFluxGetColors.current
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BrowserProfile?>(null) }
    var clearing by remember { mutableStateOf<BrowserProfile?>(null) }
    var deleting by remember { mutableStateOf<BrowserProfile?>(null) }
    var inUse by remember { mutableStateOf<BrowserProfile?>(null) }

    Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FluxGetTopBar(
                title = stringResource(R.string.profiles_title),
                onBack = onExit
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AdaptiveWidthContainer(maxContentWidth) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        if (!supported) {
                            item(key = "unsupported_banner") {
                                SettingsSection(colors.cardBackground, bottomSpacing = 12.dp) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
                                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = colors.colorError, modifier = Modifier.size(24.dp))
                                        Column(Modifier.padding(start = 16.dp)) {
                                            Text(
                                                stringResource(R.string.profiles_unsupported_title),
                                                color = colors.onSurface,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                stringResource(R.string.profiles_unsupported_message),
                                                color = colors.secondaryText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "profiles_info") {
                            Text(
                                stringResource(R.string.profiles_info),
                                color = colors.secondaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp)
                            )
                        }
                        item(key = "profile_default") {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(topStart = FluxGetRadius.Sheet, topEnd = FluxGetRadius.Sheet))
                                    .background(colors.cardBackground)
                            ) {
                                ProfileRow(
                                    name = stringResource(R.string.profiles_default_name),
                                    summary = stringResource(R.string.profiles_default_summary),
                                    color = ProfileRepository.defaultColor,
                                    selected = activeId == WebProfiles.DEFAULT_ID,
                                    onClick = { onSwitch(WebProfiles.DEFAULT_ID) },
                                    menu = null
                                )
                            }
                        }
                        itemsIndexed(profiles, key = { _, profile -> profile.id }) { _, profile ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardBackground)
                            ) {
                                RowDivider(colors.divider)
                                ProfileRow(
                                    name = profile.name,
                                    summary = if (profile.temporary) stringResource(R.string.profiles_temporary_label) else null,
                                    color = profile.color,
                                    selected = activeId == profile.id,
                                    onClick = { onSwitch(profile.id) },
                                    menu = {
                                        ProfileMenu(
                                            onEdit = { editing = profile },
                                            onClear = { clearing = profile },
                                            onDelete = { deleting = profile }
                                        )
                                    }
                                )
                            }
                        }
                        item(key = "profile_add") {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(bottomStart = FluxGetRadius.Sheet, bottomEnd = FluxGetRadius.Sheet))
                                    .background(colors.cardBackground)
                            ) {
                                RowDivider(colors.divider)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .alpha(if (supported) 1f else 0.45f)
                                        .clickable(enabled = supported) { showCreate = true }
                                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(40.dp).clip(CircleShape).background(colors.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.primary)
                                    }
                                    Text(
                                        stringResource(R.string.profiles_add),
                                        color = colors.primary,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(start = 16.dp)
                                    )
                                }
                            }
                        }
                        item(key = "nav_spacer") {
                            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        ProfileEditorDialog(
            title = stringResource(R.string.profiles_dialog_create_title),
            positiveLabel = stringResource(R.string.profiles_action_create),
            initialName = "",
            initialColor = ProfileRepository.palette[profiles.size % ProfileRepository.palette.size],
            initialTemporary = false,
            onDismiss = { showCreate = false },
            onConfirm = { name, color, temporary -> showCreate = false; onCreate(name, color, temporary) }
        )
    }

    editing?.let { target ->
        ProfileEditorDialog(
            title = stringResource(R.string.profiles_dialog_edit_title),
            positiveLabel = stringResource(R.string.action_save),
            initialName = target.name,
            initialColor = target.color,
            initialTemporary = target.temporary,
            onDismiss = { editing = null },
            onConfirm = { name, color, temporary -> editing = null; onUpdate(target.id, name, color, temporary) }
        )
    }

    clearing?.let { target ->
        ProfileMessageDialog(
            title = stringResource(R.string.profiles_clear_title),
            message = stringResource(R.string.profiles_clear_message, target.name),
            positiveLabel = stringResource(R.string.profiles_menu_clear_data),
            onDismiss = { clearing = null },
            onConfirm = { clearing = null; onClearData(target) }
        )
    }

    deleting?.let { target ->
        ProfileMessageDialog(
            title = stringResource(R.string.profiles_delete_title),
            message = stringResource(R.string.profiles_delete_message, target.name),
            positiveLabel = stringResource(R.string.action_delete),
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                if (onDelete(target) == ProfileDeleteResult.IN_USE) inUse = target
            }
        )
    }

    inUse?.let { target ->
        ProfileMessageDialog(
            title = stringResource(R.string.profiles_in_use_title),
            message = stringResource(R.string.profiles_in_use_message, target.name),
            positiveLabel = null,
            onDismiss = { inUse = null },
            onConfirm = { inUse = null }
        )
    }
}

@Composable
private fun ProfileRow(
    name: String,
    summary: String?,
    color: Int,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    menu: (@Composable () -> Unit)?
) {
    val colors = LocalFluxGetColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = if (menu != null) 4.dp else 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileAvatar(name, color, 40)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(
                name,
                color = colors.onSurface,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (summary != null) {
                Text(summary, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
            if (selected) {
                Text(
                    stringResource(R.string.profiles_active_label),
                    color = colors.primary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.padding(horizontal = 8.dp).size(22.dp))
        }
        menu?.invoke()
    }
}

@Composable
private fun ProfileMenu(onEdit: () -> Unit, onClear: () -> Unit, onDelete: () -> Unit) {
    val colors = LocalFluxGetColors.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.downloads_overflow_menu_desc),
                tint = colors.iconTint
            )
        }
        FluxGetDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            ListMenuItem(Icons.Rounded.Edit, stringResource(R.string.action_edit), checked = false) {
                expanded = false; onEdit()
            }
            ListMenuItem(Icons.Rounded.CleaningServices, stringResource(R.string.profiles_menu_clear_data), checked = false) {
                expanded = false; onClear()
            }
            ListMenuItem(Icons.Rounded.Delete, stringResource(R.string.action_delete), checked = false) {
                expanded = false; onDelete()
            }
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    title: String,
    positiveLabel: String,
    initialName: String,
    initialColor: Int,
    initialTemporary: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, Boolean) -> Unit
) {
    val colors = LocalFluxGetColors.current
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableIntStateOf(initialColor) }
    var temporary by remember { mutableStateOf(initialTemporary) }
    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = positiveLabel,
                onPositive = { onConfirm(name.trim(), color, temporary) },
                positiveEnabled = name.isNotBlank()
            )
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            FluxGetOutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 30) name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profiles_name_hint)) },
                singleLine = true
            )
            Text(
                stringResource(R.string.profiles_color_label),
                color = colors.secondaryText,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)
            )
            FluxGetColorSwatchGrid(
                presets = ProfileRepository.palette,
                selected = color,
                onSelect = { color = it }
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { temporary = !temporary }
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluxGetCheckbox(checked = temporary, onCheckedChange = { temporary = it })
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        stringResource(R.string.profiles_temporary_title),
                        color = colors.onSurface,
                        fontSize = 16.sp
                    )
                    Text(
                        stringResource(R.string.profiles_temporary_summary),
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileMessageDialog(
    title: String,
    message: String,
    positiveLabel: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            if (positiveLabel != null) {
                FluxGetDialogActionFooter(onCancel = onDismiss, positiveLabel = positiveLabel, onPositive = onConfirm)
            } else {
                FluxGetDialogFooter {
                    FluxGetDialogButton(stringResource(R.string.action_ok), onClick = onConfirm)
                }
            }
        }
    ) {
        Text(
            message,
            color = colors.secondaryText,
            fontSize = 15.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
