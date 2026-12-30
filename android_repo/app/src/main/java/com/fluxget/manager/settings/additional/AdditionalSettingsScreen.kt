package com.fluxget.manager.settings.additional

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fluxget.manager.R
import com.fluxget.manager.settings.SettingsDestination
import com.fluxget.manager.settings.common.RowDivider
import com.fluxget.manager.settings.common.SettingsScreenScaffold
import com.fluxget.manager.settings.common.SettingsSection
import com.fluxget.manager.settings.common.SettingsSectionLabel
import com.fluxget.manager.ui.theme.LocalFluxGetColors

@Composable
fun AdditionalSettingsScreen(
    onDestinationClick: (SettingsDestination) -> Unit
) {
    val downloadsAndSites = listOf(
        SettingsDestination.DOWNLOAD_APPEARANCE,
        SettingsDestination.SITE_SETTINGS
    )
    val browserTools = listOf(
        SettingsDestination.TRANSLATIONS,
        SettingsDestination.FIND_IN_PAGE,
        SettingsDestination.VIDEO_PLAYER
    )

    SettingsScreenScaffold {
        SettingsSectionLabel(stringResource(R.string.additional_section_downloads_sites))
        AdditionalSettingsGroup(downloadsAndSites, onDestinationClick)

        SettingsSectionLabel(stringResource(R.string.additional_section_browser_tools))
        AdditionalSettingsGroup(browserTools, onDestinationClick)
    }
}

@Composable
private fun AdditionalSettingsGroup(
    destinations: List<SettingsDestination>,
    onDestinationClick: (SettingsDestination) -> Unit
) {
    val colors = LocalFluxGetColors.current
    SettingsSection(colors.cardBackground) {
        destinations.forEachIndexed { index, destination ->
            if (index > 0) RowDivider(colors.divider)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDestinationClick(destination) }
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp, end = 8.dp)
                ) {
                    Text(
                        text = stringResource(destination.title),
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium
                    )
                    destination.summary?.let { summaryRes ->
                        Text(
                            text = stringResource(summaryRes),
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.secondaryText.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
