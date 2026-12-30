package com.fluxget.manager.downloads
import com.fluxget.manager.ui.FluxGetDropdownMenu
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Abc
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune

import com.fluxget.manager.R

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fluxget.manager.ui.listscreen.ListMenuItem
import com.fluxget.manager.ui.listscreen.ListSortOrder
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import androidx.compose.material.icons.Icons

@Composable
fun DownloadsSortMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    sortKey: DownloadSortKey,
    sortOrder: ListSortOrder,
    onSortByName: () -> Unit,
    onSortByDate: () -> Unit,
    onSortBySize: () -> Unit,
    onSortByStatus: () -> Unit,
    onSortAscending: () -> Unit,
    onSortDescending: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    FluxGetDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Rounded.Abc, stringResource(R.string.downloads_sort_by_name), sortKey == DownloadSortKey.NAME) {
            onDismiss(); onSortByName()
        }
        ListMenuItem(Icons.Rounded.DateRange, stringResource(R.string.downloads_sort_by_date), sortKey == DownloadSortKey.DATE) {
            onDismiss(); onSortByDate()
        }
        ListMenuItem(Icons.Rounded.FormatSize, stringResource(R.string.downloads_sort_by_size), sortKey == DownloadSortKey.SIZE) {
            onDismiss(); onSortBySize()
        }
        ListMenuItem(Icons.Rounded.SwapVert, stringResource(R.string.downloads_sort_by_status), sortKey == DownloadSortKey.STATUS) {
            onDismiss(); onSortByStatus()
        }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Rounded.ArrowUpward, stringResource(R.string.history_sort_ascending), sortOrder == ListSortOrder.ASCENDING) {
            onDismiss(); onSortAscending()
        }
        ListMenuItem(Icons.Rounded.ArrowDownward, stringResource(R.string.history_sort_descending), sortOrder == ListSortOrder.DESCENDING) {
            onDismiss(); onSortDescending()
        }
    }
}

data class DownloadItemActions(
    val onOpen: (DownloadItem) -> Unit,
    val onShare: (DownloadItem) -> Unit,
    val onOpenFolder: (DownloadItem) -> Unit,
    val onRename: (DownloadItem) -> Unit,
    val onRedownload: (DownloadItem) -> Unit,
    val onRedownloadOptions: (DownloadItem) -> Unit,
    val onChangeSettings: (DownloadItem) -> Unit,
    val onUpdateLink: (DownloadItem) -> Unit,
    val onUpdateLinkInBrowser: (DownloadItem) -> Unit,
    val onRemove: (DownloadItem) -> Unit,
    val onCopyLink: (DownloadItem) -> Unit,
    val onCopyFilename: (DownloadItem) -> Unit,
    val onCopyPath: (DownloadItem) -> Unit,
    val onProperties: (DownloadItem) -> Unit,
    val onSelectTorrentFiles: (DownloadItem) -> Unit = {}
)

@Composable
fun DownloadItemOptionsMenu(
    expanded: Boolean,
    item: DownloadItem,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onOpenFolder: () -> Unit,
    onRename: () -> Unit,
    onRedownload: () -> Unit,
    onRedownloadOptions: () -> Unit,
    onChangeSettings: () -> Unit,
    onUpdateLink: () -> Unit,
    onUpdateLinkInBrowser: () -> Unit,
    onRemove: () -> Unit,
    onCopyLink: () -> Unit,
    onCopyFilename: () -> Unit,
    onCopyPath: () -> Unit,
    onProperties: () -> Unit
) {
    FluxGetDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.action_open), false) { onDismiss(); onOpen() }
        ListMenuItem(Icons.Rounded.Share, stringResource(R.string.download_menu_share), false) { onDismiss(); onShare() }
        ListMenuItem(Icons.Outlined.Folder, stringResource(R.string.download_menu_open_folder), false) { onDismiss(); onOpenFolder() }
        if (item.status == DownloadStatus.COMPLETE) {
            ListMenuItem(Icons.Rounded.Edit, stringResource(R.string.download_menu_rename), false) { onDismiss(); onRename() }
        }
        ListMenuItem(Icons.Rounded.Refresh, stringResource(R.string.download_menu_redownload), false) { onDismiss(); onRedownload() }
        ListMenuItem(Icons.Rounded.Download, stringResource(R.string.download_menu_redownload_options), false) { onDismiss(); onRedownloadOptions() }
        if (item.status in DownloadStatus.NOT_FINISHED) {
            ListMenuItem(Icons.Rounded.Tune, stringResource(R.string.download_menu_change_settings), false) { onDismiss(); onChangeSettings() }
        }
        if (item.status != DownloadStatus.COMPLETE && item.mega == null) {
            ListMenuItem(Icons.Rounded.Link, stringResource(R.string.download_menu_update_link), false) { onDismiss(); onUpdateLink() }
            ListMenuItem(Icons.Rounded.Language, stringResource(R.string.download_menu_update_link_in_browser), false) { onDismiss(); onUpdateLinkInBrowser() }
        }
        ListMenuItem(Icons.Outlined.Delete, stringResource(R.string.download_menu_remove), false) { onDismiss(); onRemove() }
        ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.download_menu_copy_link), false) { onDismiss(); onCopyLink() }
        ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.download_menu_copy_filename), false) { onDismiss(); onCopyFilename() }
        ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.download_menu_copy_path), false) { onDismiss(); onCopyPath() }
        ListMenuItem(Icons.Outlined.Info, stringResource(R.string.download_menu_properties), false) { onDismiss(); onProperties() }
    }
}

@Composable
fun DownloadsMultiItemOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRedownload: () -> Unit,
    onRemove: () -> Unit,
    onCopyLink: () -> Unit,
    onCopyFilename: () -> Unit,
    onCopyPath: () -> Unit
) {
    FluxGetDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Rounded.Refresh, stringResource(R.string.download_menu_redownload), false) { onDismiss(); onRedownload() }
        ListMenuItem(Icons.Outlined.Delete, stringResource(R.string.download_menu_remove), false) { onDismiss(); onRemove() }
        ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.download_menu_copy_link), false) { onDismiss(); onCopyLink() }
        ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.download_menu_copy_filename), false) { onDismiss(); onCopyFilename() }
        ListMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.download_menu_copy_path), false) { onDismiss(); onCopyPath() }
    }
}
