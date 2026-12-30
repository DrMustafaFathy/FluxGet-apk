package com.fluxget.manager.settings.search

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.settings.SettingsDestination
import com.fluxget.manager.settings.about.AboutSettings
import com.fluxget.manager.settings.browser.BrowserSettings
import com.fluxget.manager.settings.browser.VideoPlayerRows
import com.fluxget.manager.settings.common.SettingsGroupSpec
import com.fluxget.manager.settings.downloads.DownloadAppearanceSettings
import com.fluxget.manager.settings.downloads.DownloadSettings
import com.fluxget.manager.settings.find.FindSettings
import com.fluxget.manager.settings.lookandfeel.LookAndFeelSettings
import com.fluxget.manager.settings.privacy.PrivacySettings
import com.fluxget.manager.settings.translations.TranslationSettings
import com.fluxget.manager.ui.listscreen.FluxGetSearchField
import com.fluxget.manager.ui.rememberMaxContentWidth
import com.fluxget.manager.ui.theme.FluxGetTopBarHeight
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import java.text.Normalizer
import com.fluxget.manager.ui.theme.FluxGetRadius

class SettingsSearchEntry internal constructor(
    val destination: SettingsDestination,
    @StringRes val title: Int,
    @StringRes val summary: Int?,
    @StringRes val section: Int?,
    val icon: ImageVector,
    val extras: List<Int>,
    val highlight: Boolean
)

class SettingsSearchResult internal constructor(
    val destination: SettingsDestination,
    val highlightTitle: String?
)

private class ResolvedEntry(
    val entry: SettingsSearchEntry,
    val title: String,
    val summary: String?,
    val category: String,
    val normalizedTitle: String,
    val normalizedRest: String
)

private fun MutableList<SettingsSearchEntry>.page(context: Context, destination: SettingsDestination, groups: List<SettingsGroupSpec>) {
    groups.forEach { group ->
        group.rows.filter { it.isAvailable(context) }.forEach { spec ->
            add(SettingsSearchEntry(destination, spec.title, spec.summary, group.label, spec.icon, spec.keywords, true))
        }
    }
}

private fun MutableList<SettingsSearchEntry>.category(destination: SettingsDestination) {
    val summary = destination.summary.takeUnless { destination.summaryShowsVersion }
    add(SettingsSearchEntry(destination, destination.title, summary, null, destination.icon, emptyList(), false))
}

internal fun buildSettingsSearchEntries(context: Context): List<SettingsSearchEntry> = buildList {
    val visibleDestinations = setOf(
        SettingsDestination.DOWNLOADS,
        SettingsDestination.LOOK_AND_FEEL,
        SettingsDestination.BROWSER,
        SettingsDestination.PRIVACY,
        SettingsDestination.ADDITIONAL_SETTINGS,
        SettingsDestination.ABOUT
    )
    SettingsDestination.entries
        .filter { it.parent == null && it in visibleDestinations }
        .forEach { category(it) }

    category(SettingsDestination.SITE_SETTINGS)
    category(SettingsDestination.DOWNLOAD_APPEARANCE)
    category(SettingsDestination.TRANSLATIONS)
    category(SettingsDestination.FIND_IN_PAGE)
    category(SettingsDestination.VIDEO_PLAYER)

    page(context, SettingsDestination.LOOK_AND_FEEL, LookAndFeelSettings.groups)
    page(context, SettingsDestination.BROWSER, BrowserSettings.groups)
    page(context, SettingsDestination.VIDEO_PLAYER, VideoPlayerRows.groups)
    page(context, SettingsDestination.PRIVACY, PrivacySettings.groups)
    page(context, SettingsDestination.DOWNLOADS, DownloadSettings.groups)
    page(context, SettingsDestination.DOWNLOAD_APPEARANCE, DownloadAppearanceSettings.groups)
    page(context, SettingsDestination.TRANSLATIONS, TranslationSettings.groups)
    page(context, SettingsDestination.FIND_IN_PAGE, FindSettings.groups)
    page(context, SettingsDestination.ABOUT, AboutSettings.groups)
}

private val CombiningMarks = Regex("\\p{Mn}+")

private fun normalizeForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(CombiningMarks, "").lowercase()

private fun resolveEntries(context: Context): List<ResolvedEntry> =
    buildSettingsSearchEntries(context).map { entry ->
        val title = context.getString(entry.title)
        val summary = entry.summary?.let { context.getString(it) }
        val category = context.getString(entry.destination.title)
        val rest = buildString {
            append(category)
            entry.section?.let { append(' ').append(context.getString(it)) }
            summary?.let { append(' ').append(it) }
            entry.extras.forEach { append(' ').append(context.getString(it)) }
        }
        ResolvedEntry(entry, title, summary, category, normalizeForSearch(title), normalizeForSearch(rest))
    }

private fun searchEntries(entries: List<ResolvedEntry>, query: String): List<ResolvedEntry> {
    val tokens = normalizeForSearch(query).split(' ', '\t').filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()
    return entries
        .mapNotNull { resolved ->
            var total = 0
            for (token in tokens) {
                val inTitle = resolved.normalizedTitle.indexOf(token)
                val score = when {
                    inTitle == 0 || (inTitle > 0 && resolved.normalizedTitle[inTitle - 1] == ' ') -> 4
                    inTitle > 0 -> 3
                    resolved.normalizedRest.contains(token) -> 1
                    else -> return@mapNotNull null
                }
                total += score
            }
            resolved to total
        }
        .sortedByDescending { it.second }
        .map { it.first }
}

@Composable
fun SettingsSearchToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    Surface(color = colors.background, modifier = Modifier.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(FluxGetTopBarHeight).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.onSurface)
            }
            FluxGetSearchField(
                query = query,
                onQueryChange = onQueryChange,
                hint = stringResource(R.string.settings_search_hint),
                onClose = onClose,
                autoFocus = query.isEmpty()
            )
        }
    }
}

@Composable
fun SettingsSearchResults(query: String, onResultClick: (SettingsSearchResult) -> Unit) {
    val colors = LocalFluxGetColors.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val entries = remember(context, configuration) { resolveEntries(context) }
    val results = remember(entries, query) { searchEntries(entries, query) }
    val maxContentWidth = rememberMaxContentWidth(context)

    Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when {
                query.isBlank() -> SearchMessage(stringResource(R.string.settings_search_prompt), showIcon = true)
                results.isEmpty() -> SearchMessage(stringResource(R.string.settings_search_no_results, query.trim()), showIcon = true)
                else -> LazyColumn(
                    modifier = Modifier
                        .then(if (maxContentWidth != null) Modifier.widthIn(max = maxContentWidth) else Modifier.fillMaxWidth())
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results) { resolved ->
                        SearchResultCard(resolved) {
                            keyboardController?.hide()
                            onResultClick(
                                SettingsSearchResult(
                                    destination = resolved.entry.destination,
                                    highlightTitle = if (resolved.entry.highlight) resolved.title else null
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchMessage(text: String, showIcon: Boolean) {
    val colors = LocalFluxGetColors.current
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (showIcon) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(48.dp))
            }
            Text(
                text,
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun SearchResultCard(resolved: ResolvedEntry, onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FluxGetRadius.Medium),
        colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
        border = BorderStroke(1.dp, colors.divider)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(resolved.entry.icon, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(resolved.title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                resolved.summary?.let {
                    Text(
                        it,
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                if (resolved.entry.highlight) {
                    Text(
                        resolved.category,
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}
