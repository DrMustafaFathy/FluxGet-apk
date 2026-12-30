package com.fluxget.manager.setup

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fluxget.manager.R
import com.fluxget.manager.browser.BuiltInSearchEngine
import com.fluxget.manager.downloads.DownloadNotificationHelper
import com.fluxget.manager.settings.lookandfeel.LanguageSelectorDialog
import com.fluxget.manager.settings.lookandfeel.languageSummaryText
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.fluxGlassSurface
import com.fluxget.manager.ui.rememberFluxGetFavicon
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetPressScale
import kotlin.math.PI
import kotlin.math.sin

@Composable
private fun EditorialScreenScaffold(
    scrollState: ScrollState,
    hero: @Composable () -> Unit,
    bottom: @Composable ColumnScope.() -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp)
            .padding(bottom = 22.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(min = 240.dp)
                .padding(vertical = 8.dp)
        ) {
            hero()
        }
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            content = bottom
        )
    }
}

@Composable
internal fun SetupEditorialWelcomePage(
    activity: SetupActivity,
    state: SetupUiState,
    scrollState: ScrollState,
    onContinue: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val haptics = rememberSetupHaptics()
    var showLanguageDialog by remember { mutableStateOf(false) }

    if (showLanguageDialog) {
        LanguageSelectorDialog(
            current = state.language,
            onSelect = {
                showLanguageDialog = false
                activity.selectLanguage(it)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    val shake = remember { Animatable(1f) }
    LaunchedEffect(state.consentNudge) {
        if (state.consentNudge > 0) {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(520, easing = LinearEasing))
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp)
            .padding(bottom = 22.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Spacer(Modifier.height(6.dp))
            FloatingLanguagePill(
                label = languageSummaryText(state.language),
                onClick = {
                    haptics.tick()
                    showLanguageDialog = true
                }
            )
            Spacer(Modifier.height(14.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                KineticSpectrumHero(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(264.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            TwoToneHeadline(
                lead = stringResource(R.string.setup_v2_welcome_lead),
                accent = stringResource(R.string.setup_v2_welcome_accent),
                twoLines = true,
                modifier = Modifier.rise(0)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.setup_v2_welcome_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.secondaryText,
                modifier = Modifier.rise(1)
            )
            Spacer(Modifier.height(16.dp))
            CompactConsentRow(
                checked = state.consentChecked,
                nudgeActive = shake.value < 1f,
                onToggle = { checked ->
                    haptics.toggle(checked)
                    state.consentChecked = checked
                },
                onTermsClick = { activity.openTerms() },
                onPrivacyClick = { activity.openPrivacyPolicy() },
                modifier = Modifier
                    .graphicsLayer {
                        val v = shake.value
                        translationX = sin(v * PI.toFloat() * 6f) * (1f - v) * 12.dp.toPx()
                    }
                    .rise(2)
            )
            Spacer(Modifier.height(14.dp))
            EditorialActionButton(
                label = stringResource(R.string.setup_v2_get_started),
                trailingArrow = true,
                dimmed = !state.consentChecked,
                onClick = onContinue,
                modifier = Modifier.rise(3)
            )
        }
    }
}

@Composable
private fun FloatingLanguagePill(label: String, onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val interaction = remember { MutableInteractionSource() }
    val desc = stringResource(R.string.pref_language_title) + ": " + label
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = FluxGetMinTouchTarget)
            .fluxGetPressScale(interaction)
            .fluxGlassSurface(shape = CircleShape, strong = true, elevation = 8.dp)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = desc }
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Language,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = colors.secondaryText,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactConsentRow(
    checked: Boolean,
    nudgeActive: Boolean,
    onToggle: (Boolean) -> Unit,
    onTermsClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val linkColor = if (nudgeActive) colors.colorError else colors.onSurface
    val borderTint = if (nudgeActive) colors.colorError.copy(alpha = 0.7f) else Color.Transparent

    FlowRow(
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .fluxGlassSurface(
                shape = RoundedCornerShape(FluxGetRadius.Large),
                strong = false,
                tintOverride = colors.glassSurfaceStrong.copy(alpha = if (colors.isLight) 0.72f else 0.56f),
                borderAlphaMultiplier = if (nudgeActive) 0f else 0.9f
            )
            .then(
                if (nudgeActive) Modifier.border(1.dp, borderTint, RoundedCornerShape(FluxGetRadius.Large))
                else Modifier
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = FluxGetMinTouchTarget)
                .clip(RoundedCornerShape(FluxGetRadius.Small))
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle)
                .padding(horizontal = 6.dp)
        ) {
            FluxGetCheckbox(checked = checked, onCheckedChange = onToggle)
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.setup_v2_terms_prefix),
                style = MaterialTheme.typography.bodyMedium,
                color = if (nudgeActive) colors.colorError else colors.secondaryText
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = FluxGetMinTouchTarget)
                .clip(RoundedCornerShape(FluxGetRadius.Small))
                .clickable(role = Role.Button, onClick = onTermsClick)
                .padding(horizontal = 6.dp)
        ) {
            Text(
                text = stringResource(R.string.setup_v2_terms_link),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline
                ),
                color = linkColor
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = FluxGetMinTouchTarget)
                .padding(horizontal = 2.dp)
        ) {
            Text(
                text = stringResource(R.string.setup_v2_terms_and),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = FluxGetMinTouchTarget)
                .clip(RoundedCornerShape(FluxGetRadius.Small))
                .clickable(role = Role.Button, onClick = onPrivacyClick)
                .padding(horizontal = 6.dp)
        ) {
            Text(
                text = stringResource(R.string.setup_v2_privacy_link),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline
                ),
                color = linkColor
            )
        }
    }
}

@Composable
internal fun SetupEditorialLookPage(
    activity: SetupActivity,
    state: SetupUiState,
    scrollState: ScrollState,
    onContinue: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val haptics = rememberSetupHaptics()

    val themeOptions = remember {
        listOf(
            Triple("system", R.string.theme_system, Icons.Rounded.BrightnessAuto),
            Triple("light", R.string.theme_light, Icons.Rounded.LightMode),
            Triple("dark", R.string.theme_dark, Icons.Rounded.DarkMode)
        )
    }

    EditorialScreenScaffold(
        scrollState = scrollState,
        hero = {
            ThemeLivePreviewHero(
                selectedTheme = state.theme,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(296.dp)
            )
        }
    ) {
        TwoToneHeadline(
            lead = stringResource(R.string.setup_v2_look_lead),
            accent = stringResource(R.string.setup_v2_look_accent),
            modifier = Modifier.rise(0)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.setup_v2_look_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.secondaryText,
            modifier = Modifier.rise(1)
        )
        Spacer(Modifier.height(22.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .fluxGlassSurface(shape = CircleShape, strong = false, elevation = 6.dp)
                .padding(4.dp)
                .rise(2)
        ) {
            themeOptions.forEach { (key, labelRes, icon) ->
                val selected = state.theme == key
                ThemeOptionPill(
                    label = stringResource(labelRes),
                    icon = icon,
                    selected = selected,
                    onClick = {
                        if (!selected) {
                            haptics.tick()
                            activity.selectTheme(key)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        EditorialActionButton(
            label = stringResource(R.string.setup_v2_continue),
            trailingArrow = true,
            onClick = onContinue,
            modifier = Modifier.rise(3)
        )
    }
}

@Composable
private fun ThemeOptionPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.primary else Color.Transparent,
        animationSpec = FluxGetMotion.fastEaseOut(220),
        label = "theme_pill_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurface,
        animationSpec = FluxGetMotion.fastEaseOut(220),
        label = "theme_pill_fg"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = FluxGetMinTouchTarget)
            .fluxGetPressScale(interaction)
            .clip(CircleShape)
            .background(bg)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SetupEditorialSearchPage(
    state: SetupUiState,
    scrollState: ScrollState,
    onContinue: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val haptics = rememberSetupHaptics()
    val engines = BuiltInSearchEngine.entries
    val select: (String) -> Unit = { key ->
        if (state.engine != key) {
            haptics.tick()
            state.engine = key
        }
    }

    EditorialScreenScaffold(
        scrollState = scrollState,
        hero = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
            ) {
                engines.chunked(2).forEachIndexed { rowIdx, pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEachIndexed { colIdx, engine ->
                            SearchEngineTile(
                                engine = engine,
                                selected = state.engine == engine.key,
                                onClick = { select(engine.key) },
                                modifier = Modifier
                                    .weight(1f)
                                    .rise(rowIdx * 2 + colIdx)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    ) {
        TwoToneHeadline(
            lead = stringResource(R.string.setup_v2_search_lead),
            accent = stringResource(R.string.setup_v2_search_accent),
            modifier = Modifier.rise(2)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.setup_v2_search_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.secondaryText,
            modifier = Modifier.rise(3)
        )
        Spacer(Modifier.height(22.dp))
        EditorialActionButton(
            label = stringResource(R.string.setup_v2_continue),
            trailingArrow = true,
            onClick = onContinue,
            modifier = Modifier.rise(4)
        )
    }
}

@Composable
private fun SearchEngineTile(
    engine: BuiltInSearchEngine,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val interaction = remember { MutableInteractionSource() }
    val title = stringResource(engine.titleRes)
    val favicon = rememberFluxGetFavicon(engine.homeUrl)
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = FluxGetMotion.popSpring(),
        label = "engine_tile_scale"
    )
    val container by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.glassSurfaceStrong,
        animationSpec = FluxGetMotion.fastEaseOut(220),
        label = "engine_tile_bg"
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurface,
        animationSpec = FluxGetMotion.fastEaseOut(220),
        label = "engine_tile_fg"
    )
    val shape = RoundedCornerShape(FluxGetRadius.Sheet)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 136.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .fluxGetPressScale(interaction)
            .shadow(
                elevation = if (selected) 14.dp else 4.dp,
                shape = shape,
                ambientColor = colors.primary.copy(alpha = if (selected) 0.28f else 0.08f),
                spotColor = colors.primary.copy(alpha = if (selected) 0.34f else 0.12f),
                clip = false
            )
            .fluxGlassSurface(
                shape = shape,
                strong = true,
                tintOverride = container,
                borderAlphaMultiplier = if (selected) 1.3f else 1f
            )
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(16.dp)
    ) {
        if (selected) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.onPrimary.copy(alpha = 0.20f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(if (selected) 1f else 0.88f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) Color.White
                        else colors.surfaceVariant
                    )
            ) {
                if (favicon != null) {
                    Image(
                        bitmap = favicon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(FluxGetRadius.XSmall))
                    )
                } else {
                    Text(
                        text = title.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (selected) colors.primary else colors.onSurface
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SetupEditorialNotificationsPage(
    state: SetupUiState,
    scrollState: ScrollState,
    onAllowNotifications: () -> Unit,
    onAllowLiveUpdates: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = LocalFluxGetColors.current
    val appName = stringResource(R.string.app_name)
    val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val supportsLive = DownloadNotificationHelper.supportsLiveUpdates()

    EditorialScreenScaffold(
        scrollState = scrollState,
        hero = {
            LiveUpdateHaloHero(
                notificationsGranted = !needsPermission || state.notificationsGranted,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(272.dp)
            )
        }
    ) {
        if (needsPermission) {
            TwoToneHeadline(
                lead = stringResource(R.string.setup_v2_notif_lead),
                accent = stringResource(R.string.setup_v2_notif_accent),
                modifier = Modifier.rise(0)
            )
            Spacer(Modifier.height(18.dp))
            EssentialActionRow(
                icon = Icons.Rounded.NotificationsActive,
                title = stringResource(R.string.setup_v2_notif_title),
                description = stringResource(R.string.setup_v2_notif_desc),
                enabled = state.notificationsGranted,
                onClick = onAllowNotifications,
                modifier = Modifier.rise(1)
            )
            if (supportsLive) {
                Spacer(Modifier.height(10.dp))
                EssentialActionRow(
                    icon = Icons.Rounded.Stream,
                    title = stringResource(R.string.setup_v2_live_title),
                    description = stringResource(R.string.setup_v2_live_desc),
                    enabled = state.liveUpdatesAllowed,
                    onClick = if (state.notificationsGranted) onAllowLiveUpdates else onAllowNotifications,
                    modifier = Modifier.rise(2)
                )
            }
        } else {
            TwoToneHeadline(
                lead = stringResource(R.string.setup_v2_ready_lead),
                accent = stringResource(R.string.setup_v2_ready_accent),
                modifier = Modifier.rise(0)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.setup_v2_ready_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.secondaryText,
                modifier = Modifier.rise(1)
            )
        }
        Spacer(Modifier.height(20.dp))
        EditorialActionButton(
            label = stringResource(R.string.setup_v2_start_app, appName),
            trailingArrow = true,
            onClick = onFinish,
            modifier = Modifier.rise(3)
        )
        if (needsPermission && !state.notificationsGranted) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.setup_v2_later_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .rise(4)
            )
        }
    }
}

@Composable
private fun EssentialActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFluxGetColors.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(FluxGetRadius.Large)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .fluxGetPressScale(interaction)
            .fluxGlassSurface(shape = shape, strong = true, elevation = 6.dp)
            .clickable(
                enabled = !enabled,
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (enabled) colors.liveEmerald.copy(alpha = 0.16f) else colors.primary.copy(alpha = 0.12f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) colors.liveEmerald else colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        AnimatedContent(
            targetState = enabled,
            transitionSpec = {
                (fadeIn(FluxGetMotion.fastEaseOut(200)) + scaleIn(FluxGetMotion.popSpring(), initialScale = 0.85f)) togetherWith
                    fadeOut(FluxGetMotion.fastEaseOut(120))
            },
            label = "essential_action_state"
        ) { isOn ->
            if (isOn) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.liveEmerald.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.liveEmerald,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.setup_v2_enabled),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.liveEmerald,
                        maxLines = 1
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(colors.primary)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.setup_v2_enable),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.onPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
