package com.fluxget.manager.setup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AppShortcut
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.backup.AuthGateResult
import com.fluxget.manager.backup.BackupAuthGate
import com.fluxget.manager.backup.BackupCategory
import com.fluxget.manager.backup.BackupManifest
import com.fluxget.manager.backup.RestoreManager
import com.fluxget.manager.backup.StageResult
import com.fluxget.manager.backup.StagedBackupFile
import com.fluxget.manager.backup.UnlockResult
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.FluxGetDialog
import com.fluxget.manager.ui.FluxGetDialogButton
import com.fluxget.manager.ui.FluxGetDialogFooter
import com.fluxget.manager.ui.FluxGetOutlinedPasswordField
import com.fluxget.manager.ui.PasswordVisibilityToggle
import com.fluxget.manager.ui.listscreen.ConfirmDialogConfig
import com.fluxget.manager.ui.listscreen.ConfirmDialogHost
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import java.io.File
import kotlinx.coroutines.launch

private enum class RestoreStage {
    IDLE,
    RESTORE_LOADING,
    DECRYPTING_BACKUP,
    RESTORE_PASSWORD,
    SELECT_RESTORE_CATEGORIES,
    RESTORING,
    RESTORE_RESULT
}

private class SetupRestoreUiState {
    var stage = mutableStateOf(RestoreStage.IDLE)
    var stagedFile = mutableStateOf<StagedBackupFile?>(null)
    var restorePassword = mutableStateOf("")
    var restorePasswordError = mutableStateOf<String?>(null)
    var restorePasswordVisible = mutableStateOf(false)
    var plainZipFile = mutableStateOf<File?>(null)
    var manifest = mutableStateOf<BackupManifest?>(null)
    val availableRestoreCategories = mutableStateListOf<BackupCategory>()
    val selectedRestoreCategories = mutableStateListOf<BackupCategory>()

    fun resetRestoreFlow() {
        stage.value = RestoreStage.IDLE
        stagedFile.value = null
        restorePassword.value = ""
        restorePasswordError.value = null
        restorePasswordVisible.value = false
        plainZipFile.value = null
        manifest.value = null
        availableRestoreCategories.clear()
        selectedRestoreCategories.clear()
    }
}

@Composable
internal fun SetupRestorePage(
    activity: SetupActivity,
    metrics: PageMetrics,
    scrollState: ScrollState,
    onRestoreComplete: () -> Unit
) {
    val haptics = rememberSetupHaptics()
    val scope = rememberCoroutineScope()
    val uiState = remember { SetupRestoreUiState() }

    var simpleDialog by remember { mutableStateOf<ConfirmDialogConfig?>(null) }

    val okLabel = stringResource(R.string.backup_generic_ok)
    val cancelLabel = stringResource(R.string.action_cancel)
    val authTitle = stringResource(R.string.backup_auth_title)
    val authSubtitleRestore = stringResource(R.string.backup_auth_subtitle_restore)
    val authUnavailableTitle = stringResource(R.string.backup_auth_unavailable_title)
    val authUnavailableMessage = stringResource(R.string.backup_auth_unavailable_message)
    val restoreInvalidTitle = stringResource(R.string.restore_invalid_title)
    val restoreInvalidMessage = stringResource(R.string.restore_invalid_message)
    val restoreUnsupportedTitle = stringResource(R.string.restore_unsupported_title)
    val restoreUnsupportedMessage = stringResource(R.string.restore_unsupported_message)
    val restoreGenericErrorTitle = stringResource(R.string.restore_generic_error_title)
    val restoreGenericErrorMessage = stringResource(R.string.restore_generic_error_message)
    val restoreConfirmTitle = stringResource(R.string.restore_confirm_title)
    val restoreConfirmMessage = stringResource(R.string.restore_confirm_message)
    val restoreActionRestore = stringResource(R.string.restore_action_restore)
    val restoreResultSuccessTitle = stringResource(R.string.restore_result_success_title)
    val restoreResultSuccessMessage = stringResource(R.string.restore_result_success_message)
    val restoreResultErrorTitle = stringResource(R.string.restore_result_error_title)
    val restoreResultErrorMessage = stringResource(R.string.restore_result_error_message)
    val restoreActionRestartNow = stringResource(R.string.restore_action_restart_now)
    val restorePasswordWrong = stringResource(R.string.restore_password_wrong)

    fun handleUnlockResult(result: UnlockResult) {
        when (result) {
            is UnlockResult.Ready -> {
                uiState.plainZipFile.value = result.plainZipFile
                uiState.manifest.value = result.manifest
                uiState.availableRestoreCategories.clear()
                uiState.availableRestoreCategories.addAll(result.availableCategories)
                uiState.selectedRestoreCategories.clear()
                uiState.selectedRestoreCategories.addAll(result.availableCategories)
                uiState.stage.value = RestoreStage.SELECT_RESTORE_CATEGORIES
            }
            is UnlockResult.WrongPassword -> {
                uiState.restorePasswordError.value = restorePasswordWrong
                uiState.stage.value = RestoreStage.RESTORE_PASSWORD
            }
            is UnlockResult.InvalidFile -> {
                uiState.stage.value = RestoreStage.IDLE
                simpleDialog = ConfirmDialogConfig(title = restoreInvalidTitle, message = restoreInvalidMessage, positiveLabel = okLabel, onPositive = { uiState.resetRestoreFlow() })
            }
            is UnlockResult.UnsupportedVersion -> {
                uiState.stage.value = RestoreStage.IDLE
                simpleDialog = ConfirmDialogConfig(title = restoreUnsupportedTitle, message = restoreUnsupportedMessage, positiveLabel = okLabel, onPositive = { uiState.resetRestoreFlow() })
            }
            is UnlockResult.Error -> {
                uiState.stage.value = RestoreStage.IDLE
                simpleDialog = ConfirmDialogConfig(title = restoreGenericErrorTitle, message = restoreGenericErrorMessage, positiveLabel = okLabel, onPositive = { uiState.resetRestoreFlow() })
            }
        }
    }

    fun performRestoreNow() {
        val zipFile = uiState.plainZipFile.value ?: return
        val manifest = uiState.manifest.value ?: return
        uiState.stage.value = RestoreStage.RESTORING
        scope.launch {
            runCatching {
                RestoreManager.performRestore(activity, zipFile, manifest, uiState.selectedRestoreCategories.toSet())
            }.onSuccess {
                uiState.stage.value = RestoreStage.RESTORE_RESULT
                simpleDialog = ConfirmDialogConfig(
                    title = restoreResultSuccessTitle,
                    message = restoreResultSuccessMessage,
                    positiveLabel = restoreActionRestartNow,
                    onPositive = { onRestoreComplete() },
                    cancelable = false
                )
            }.onFailure {
                uiState.stage.value = RestoreStage.IDLE
                simpleDialog = ConfirmDialogConfig(
                    title = restoreResultErrorTitle,
                    message = restoreResultErrorMessage,
                    positiveLabel = okLabel,
                    onPositive = { uiState.resetRestoreFlow() }
                )
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uiState.resetRestoreFlow()
        uiState.stage.value = RestoreStage.RESTORE_LOADING
        scope.launch {
            when (val stageResult = RestoreManager.stageFromUri(activity, uri)) {
                is StageResult.Staged -> {
                    uiState.stagedFile.value = stageResult.file
                    if (stageResult.file.header.encrypted) {
                        uiState.stage.value = RestoreStage.RESTORE_PASSWORD
                    } else {
                        handleUnlockResult(RestoreManager.unlock(activity, stageResult.file, null))
                    }
                }
                is StageResult.InvalidFile -> {
                    uiState.stage.value = RestoreStage.IDLE
                    simpleDialog = ConfirmDialogConfig(title = restoreInvalidTitle, message = restoreInvalidMessage, positiveLabel = okLabel)
                }
                is StageResult.Error -> {
                    uiState.stage.value = RestoreStage.IDLE
                    simpleDialog = ConfirmDialogConfig(title = restoreGenericErrorTitle, message = restoreGenericErrorMessage, positiveLabel = okLabel)
                }
            }
        }
    }

    fun startRestoreFlow() {
        if (!BackupAuthGate.isAuthenticationAvailable(activity)) {
            simpleDialog = ConfirmDialogConfig(title = authUnavailableTitle, message = authUnavailableMessage, positiveLabel = okLabel)
            return
        }
        scope.launch {
            when (BackupAuthGate.authenticate(activity, authTitle, authSubtitleRestore)) {
                is AuthGateResult.Success -> openDocumentLauncher.launch(arrayOf("*/*"))
                is AuthGateResult.NotAvailable -> simpleDialog = ConfirmDialogConfig(title = authUnavailableTitle, message = authUnavailableMessage, positiveLabel = okLabel)
                else -> Unit
            }
        }
    }

    ConfirmDialogHost(config = simpleDialog, onDismiss = { simpleDialog = null })

    if (uiState.stage.value == RestoreStage.RESTORE_PASSWORD) {
        RestorePasswordDialog(
            uiState = uiState,
            onDismiss = {
                uiState.stagedFile.value?.let { RestoreManager.discard(it) }
                uiState.resetRestoreFlow()
            },
            onContinue = {
                val staged = uiState.stagedFile.value ?: return@RestorePasswordDialog
                uiState.stage.value = RestoreStage.RESTORE_LOADING
                scope.launch {
                    handleUnlockResult(
                        RestoreManager.unlock(
                            activity,
                            staged,
                            uiState.restorePassword.value.toCharArray(),
                            onDecryptStart = { uiState.stage.value = RestoreStage.DECRYPTING_BACKUP }
                        )
                    )
                }
            }
        )
    }

    if (uiState.stage.value == RestoreStage.SELECT_RESTORE_CATEGORIES) {
        RestoreCategoryDialog(
            uiState = uiState,
            onDismiss = {
                uiState.plainZipFile.value?.let { RestoreManager.discardPlain(it) }
                uiState.resetRestoreFlow()
            },
            onRestore = {
                simpleDialog = ConfirmDialogConfig(
                    title = restoreConfirmTitle,
                    message = restoreConfirmMessage,
                    positiveLabel = restoreActionRestore,
                    onPositive = { performRestoreNow() },
                    negativeLabel = cancelLabel
                )
            }
        )
    }

    if (uiState.stage.value == RestoreStage.RESTORE_LOADING ||
        uiState.stage.value == RestoreStage.DECRYPTING_BACKUP ||
        uiState.stage.value == RestoreStage.RESTORING
    ) {
        RestoreProgressDialog(
            message = stringResource(
                when (uiState.stage.value) {
                    RestoreStage.RESTORING -> R.string.backup_progress_restoring
                    RestoreStage.DECRYPTING_BACKUP -> R.string.backup_progress_decrypting
                    else -> R.string.backup_progress_reading
                }
            )
        )
    }

    SetupPage(metrics, scrollState, hero = { FloatingIconsHero(Icons.Rounded.Restore, RestoreSatellites, it) }) {
        PageHeader(stringResource(R.string.setup_restore_title), stringResource(R.string.setup_restore_subtitle), metrics)
        Spacer(Modifier.height(24.dp))
        SetupActionButton(
            label = stringResource(R.string.setup_restore_button),
            icon = Icons.Rounded.Restore,
            minHeight = 52.dp,
            onClick = {
                haptics.click()
                startRestoreFlow()
            },
            modifier = Modifier
                .fillMaxWidth()
                .rise(2)
        )
        SetupCaptionText(
            text = stringResource(R.string.setup_restore_card_desc),
            metrics = metrics,
            modifier = Modifier.rise(3)
        )
    }
}

private fun categoryTitleRes(category: BackupCategory): Int = when (category) {
    BackupCategory.SETTINGS -> R.string.backup_category_settings
    BackupCategory.TABS -> R.string.backup_category_tabs
    BackupCategory.DOWNLOADS -> R.string.backup_category_downloads
    BackupCategory.USER_SCRIPTS -> R.string.backup_category_userscripts
    BackupCategory.WEBSITE_BLOCKER -> R.string.backup_category_website_blocker
    BackupCategory.COOKIES -> R.string.backup_category_cookies
    BackupCategory.PROFILES -> R.string.backup_category_profiles
    BackupCategory.BOOKMARKS -> R.string.backup_category_bookmarks
    BackupCategory.SEARCH_HISTORY -> R.string.backup_category_search_history
    BackupCategory.SITE_PERMISSIONS -> R.string.backup_category_site_permissions
    BackupCategory.SHORTCUTS -> R.string.backup_category_shortcuts
    BackupCategory.UPDATE_SETTINGS -> R.string.backup_category_update_settings
}

private fun categoryDescRes(category: BackupCategory): Int = when (category) {
    BackupCategory.SETTINGS -> R.string.backup_category_settings_desc
    BackupCategory.TABS -> R.string.backup_category_tabs_desc
    BackupCategory.DOWNLOADS -> R.string.backup_category_downloads_desc
    BackupCategory.USER_SCRIPTS -> R.string.backup_category_userscripts_desc
    BackupCategory.WEBSITE_BLOCKER -> R.string.backup_category_website_blocker_desc
    BackupCategory.COOKIES -> R.string.backup_category_cookies_desc
    BackupCategory.PROFILES -> R.string.backup_category_profiles_desc
    BackupCategory.BOOKMARKS -> R.string.backup_category_bookmarks_desc
    BackupCategory.SEARCH_HISTORY -> R.string.backup_category_search_history_desc
    BackupCategory.SITE_PERMISSIONS -> R.string.backup_category_site_permissions_desc
    BackupCategory.SHORTCUTS -> R.string.backup_category_shortcuts_desc
    BackupCategory.UPDATE_SETTINGS -> R.string.backup_category_update_settings_desc
}

private fun categoryIcon(category: BackupCategory): ImageVector = when (category) {
    BackupCategory.SETTINGS -> Icons.Rounded.Settings
    BackupCategory.TABS -> Icons.Rounded.Tab
    BackupCategory.DOWNLOADS -> Icons.Rounded.Download
    BackupCategory.USER_SCRIPTS -> Icons.Rounded.Code
    BackupCategory.WEBSITE_BLOCKER -> Icons.Rounded.Shield
    BackupCategory.COOKIES -> Icons.Rounded.Cookie
    BackupCategory.PROFILES -> Icons.Rounded.SwitchAccount
    BackupCategory.BOOKMARKS -> Icons.Rounded.Bookmark
    BackupCategory.SEARCH_HISTORY -> Icons.Rounded.History
    BackupCategory.SITE_PERMISSIONS -> Icons.Rounded.PrivacyTip
    BackupCategory.SHORTCUTS -> Icons.Rounded.AppShortcut
    BackupCategory.UPDATE_SETTINGS -> Icons.Rounded.SystemUpdate
}

@Composable
private fun RestoreProgressDialog(message: String) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(title = message, onDismiss = {}, cancelable = false, footer = {}) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = colors.primary,
                trackColor = colors.surfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryCheckboxRow(category: BackupCategory, checked: Boolean, onToggle: () -> Unit) {
    val colors = LocalFluxGetColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(categoryIcon(category), contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(stringResource(categoryTitleRes(category)), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(stringResource(categoryDescRes(category)), color = colors.secondaryText, fontSize = 12.sp)
        }
        FluxGetCheckbox(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun RestorePasswordDialog(uiState: SetupRestoreUiState, onDismiss: () -> Unit, onContinue: () -> Unit) {
    val colors = LocalFluxGetColors.current
    FluxGetDialog(
        title = stringResource(R.string.restore_password_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                FluxGetDialogButton(stringResource(R.string.restore_action_continue), enabled = uiState.restorePassword.value.isNotEmpty(), onClick = onContinue)
            }
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(stringResource(R.string.restore_password_message), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
            FluxGetOutlinedPasswordField(
                value = uiState.restorePassword.value,
                onValueChange = { uiState.restorePassword.value = it; uiState.restorePasswordError.value = null },
                passwordVisible = uiState.restorePasswordVisible.value,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.backup_password_label)) },
                isError = uiState.restorePasswordError.value != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    PasswordVisibilityToggle(uiState.restorePasswordVisible.value) {
                        uiState.restorePasswordVisible.value = !uiState.restorePasswordVisible.value
                    }
                }
            )
            uiState.restorePasswordError.value?.let { error ->
                Text(error, color = colors.primary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun RestoreCategoryDialog(uiState: SetupRestoreUiState, onDismiss: () -> Unit, onRestore: () -> Unit) {
    FluxGetDialog(
        title = stringResource(R.string.restore_select_categories_title),
        onDismiss = onDismiss,
        footer = {
            FluxGetDialogFooter {
                FluxGetDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                FluxGetDialogButton(stringResource(R.string.restore_action_restore), enabled = uiState.selectedRestoreCategories.isNotEmpty(), onClick = onRestore)
            }
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            uiState.availableRestoreCategories.forEach { category ->
                CategoryCheckboxRow(
                    category = category,
                    checked = category in uiState.selectedRestoreCategories,
                    onToggle = {
                        if (category in uiState.selectedRestoreCategories) {
                            uiState.selectedRestoreCategories.remove(category)
                        } else {
                            uiState.selectedRestoreCategories.add(category)
                        }
                    }
                )
            }
        }
    }
}
