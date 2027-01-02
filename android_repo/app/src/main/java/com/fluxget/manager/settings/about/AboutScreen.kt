package com.fluxget.manager.settings.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.settings.common.RowDivider
import com.fluxget.manager.settings.common.SettingsRow
import com.fluxget.manager.settings.common.SettingsScreenScaffold
import com.fluxget.manager.settings.common.SettingsSection
import com.fluxget.manager.ui.theme.FluxGetColors
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.FluxGetRadius

private const val LICENSE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

@Composable
private fun AboutCard(label: String, colors: FluxGetColors, content: @Composable () -> Unit) {
    Surface(
        color = colors.cardBackground,
        shape = RoundedCornerShape(FluxGetRadius.Medium),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                label,
                color = colors.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            content()
        }
    }
}

@Composable
private fun AboutThinDivider(color: Color) {
    HorizontalDivider(color = color, thickness = 1.dp, modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
private fun AboutStandaloneLink(text: String, colors: FluxGetColors, onClick: () -> Unit) {
    Text(
        text,
        color = colors.primary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.clickable(onClick = onClick).padding(4.dp)
    )
}

@Composable
fun AboutScreen(
    versionInfo: String,
    webViewInfo: String,
    onCheckAppUpdatesClick: () -> Unit,
    onCheckYtDlpUpdatesClick: () -> Unit,
    onLinkClick: (String) -> Unit
) {
    val colors = LocalFluxGetColors.current

    SettingsScreenScaffold {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(30))
                    .background(colorResource(R.color.ic_launcher_bg))
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.fillMaxSize().scale(1.28f)
                )
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text(stringResource(R.string.app_name), color = colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.about_acronym),
                    color = colors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        AboutCard(stringResource(R.string.about_section_about), colors) {
            Text(stringResource(R.string.about_description), color = colors.onSurface, fontSize = 14.sp, lineHeight = 21.sp)
        }

        Text(
            stringResource(R.string.about_section_updates),
            color = colors.primary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp, top = 4.dp)
        )
        SettingsSection(colors.cardBackground, bottomSpacing = 12.dp) {
            SettingsRow(
                icon = Icons.Rounded.SystemUpdate,
                title = stringResource(R.string.about_check_app_updates_title),
                summary = "",
                infoDescription = stringResource(R.string.about_check_app_updates_summary),
                colors = colors,
                onClick = onCheckAppUpdatesClick
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Rounded.VideoLibrary,
                title = stringResource(R.string.about_check_ytdlp_updates_title),
                summary = "",
                infoDescription = stringResource(R.string.about_check_ytdlp_updates_summary),
                colors = colors,
                onClick = onCheckYtDlpUpdatesClick
            )
        }

        AboutCard(stringResource(AboutSettings.VERSION.title), colors) {
            Text(versionInfo, color = colors.onSurface, fontSize = 13.sp, lineHeight = 21.sp, fontFamily = FontFamily.Monospace)
            AboutThinDivider(colors.divider)
            Text(
                stringResource(R.string.about_webview_label),
                color = colors.secondaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Text(webViewInfo, color = colors.onSurface, fontSize = 13.sp, lineHeight = 21.sp, fontFamily = FontFamily.Monospace)
        }

        AboutCard(stringResource(AboutSettings.LICENSE.title), colors) {
            Text(
                stringResource(R.string.about_license_text),
                color = colors.onSurface,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            AboutStandaloneLink(stringResource(R.string.about_license_link_label), colors) { onLinkClick(LICENSE_URL) }
        }
    }
}
