package com.fluxget.manager.tabs

import com.fluxget.manager.ui.FluxGetDropdownMenu
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import com.fluxget.manager.ui.listscreen.ListMenuItem
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R
import com.fluxget.manager.ui.FluxGetCheckbox
import com.fluxget.manager.ui.FaviconCache
import com.fluxget.manager.ui.fluxGlassSurface
import com.fluxget.manager.ui.theme.FluxGetIncognitoColors
import com.fluxget.manager.ui.theme.FluxGetMinTouchTarget
import com.fluxget.manager.ui.theme.FluxGetMotion
import com.fluxget.manager.ui.theme.FluxGetRadius
import com.fluxget.manager.ui.theme.LocalFluxGetColors
import com.fluxget.manager.ui.theme.fluxGetPressScale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign
import android.net.Uri
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.preference.PreferenceManager
import com.fluxget.manager.browser.home.isFluxGetHomeUrl
import com.fluxget.manager.profiles.BrowserProfile
import com.fluxget.manager.profiles.ProfileRepository
import com.fluxget.manager.profiles.WebProfiles
import com.fluxget.manager.ui.SharpFavicon
import com.fluxget.manager.util.PREF_STRIP_URL_SCHEME
import com.fluxget.manager.util.stripUrlForDisplay

private val IncognitoCardBackground = FluxGetIncognitoColors.CardBackground
private val IncognitoOnCard = FluxGetIncognitoColors.OnCard
private val IncognitoOnCardSecondary = FluxGetIncognitoColors.OnCardSecondary
private val IncognitoAccent = FluxGetIncognitoColors.Accent

@Composable
internal fun TabMenuCard(
    preview: TabPreview,
    isActive: Boolean,
    thumbnail: Bitmap?,
    selectionMode: Boolean,
    selected: Boolean,
    dragHandleModifier: Modifier,
    onOpen: () -> Unit,
    onEnterSelection: () -> Unit,
    onToggleSelect: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleMute: () -> Unit = {},
    onTogglePin: () -> Unit = {},
    mergeHighlighted: Boolean = false,
    showDragHandle: Boolean = true,
    longPressDragModifier: Modifier? = null
) {
    val colors = LocalFluxGetColors.current
    val favicon = rememberTabFavicon(preview)
    val profile = rememberTabProfile(preview)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberTabPressScale(interactionSource, mergeHighlighted)
    val borderWidth = rememberTabBorderWidth(isActive, mergeHighlighted)
    val accentColor = if (preview.isIncognito) IncognitoAccent else colors.accentStroke
    val borderColor = if (isActive || mergeHighlighted) accentColor else if (preview.isIncognito) IncognitoAccent.copy(alpha = 0.25f) else colors.divider
    val cardBg = if (preview.isIncognito) IncognitoCardBackground else colors.cardBackground
    val onCard = if (preview.isIncognito) IncognitoOnCard else colors.onSurface
    val onCardSecondary = if (preview.isIncognito) IncognitoOnCardSecondary else colors.secondaryText

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.76f)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .fluxGlassSurface(
                shape = RoundedCornerShape(FluxGetRadius.Card),
                strong = true,
                tintOverride = cardBg.copy(alpha = if (preview.isIncognito) 0.92f else 0.86f),
                elevation = if (isActive) 10.dp else 4.dp
            )
            .then(
                if (isActive || mergeHighlighted) Modifier.border(borderWidth, borderColor, RoundedCornerShape(FluxGetRadius.Card))
                else Modifier
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { if (selectionMode) onToggleSelect() else onOpen() },
                onLongClick = if (longPressDragModifier == null) ({ if (!selectionMode) onEnterSelection() }) else null
            )
            .then(longPressDragModifier ?: Modifier)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = selectionMode,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.6f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.6f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FluxGetCheckbox(checked = selected, onCheckedChange = { onToggleSelect() }, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                }
                AnimatedVisibility(
                    visible = !selectionMode,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.6f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.6f)
                ) {
                    if (favicon != null && !preview.isIncognito) {
                        Image(favicon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(
                            if (preview.isIncognito) Icons.Outlined.VisibilityOff else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (preview.isIncognito) IncognitoAccent else onCardSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (preview.isPinned) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.tab_pinned),
                        tint = accentColor,
                        modifier = Modifier.padding(start = 6.dp).size(14.dp)
                    )
                }
                Text(
                    preview.title.ifBlank { stringResource(R.string.new_tab) },
                    color = onCard,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 6.dp)
                )
                AnimatedVisibility(visible = !selectionMode, enter = fadeIn(tween(150)), exit = fadeOut(tween(120))) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val audio = preview.audio
                        if (audio != null && (audio.audible || audio.muted)) {
                            IconButton(onClick = onToggleMute, modifier = Modifier.minimumInteractiveComponentSize().size(26.dp)) {
                                Icon(
                                    if (audio.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = stringResource(if (audio.muted) R.string.tab_unmute_desc else R.string.tab_mute_desc),
                                    tint = if (audio.muted) onCardSecondary else accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (showDragHandle) {
                            Icon(
                                Icons.Rounded.DragIndicator,
                                contentDescription = stringResource(R.string.tab_menu_drag_handle_desc),
                                tint = onCardSecondary,
                                modifier = dragHandleModifier.size(22.dp).padding(2.dp)
                            )
                        }
                        TabPinMenuButton(preview.isPinned, onTogglePin, onCardSecondary, 26.dp, 16.dp)
                        IconButton(onClick = onClose, modifier = Modifier.minimumInteractiveComponentSize().size(26.dp)) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close_tab),
                                tint = onCardSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(bottomStart = FluxGetRadius.Medium, bottomEnd = FluxGetRadius.Medium))
                    .background(if (preview.isIncognito) FluxGetIncognitoColors.CardThumbnailBackground else colors.surfaceVariant)
            ) {
                if (thumbnail != null) {
                    Image(
                        thumbnail.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High
                    )
                } else {
                    Icon(
                        if (preview.isIncognito) Icons.Outlined.VisibilityOff else Icons.Rounded.Public,
                        contentDescription = null,
                        tint = onCardSecondary,
                        modifier = Modifier.size(36.dp).align(Alignment.Center)
                    )
                }

                if (profile != null && !preview.isIncognito) {
                    Row(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(profile.color)))
                        Text(
                            profile.name,
                            color = Color.White,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 5.dp).widthIn(max = 90.dp)
                        )
                    }
                }

                if (preview.isIncognito) {
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.VisibilityOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TabMenuListRow(
    preview: TabPreview,
    isActive: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    dragHandleModifier: Modifier,
    onOpen: () -> Unit,
    onEnterSelection: () -> Unit,
    onToggleSelect: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleMute: () -> Unit = {},
    onTogglePin: () -> Unit = {},
    mergeHighlighted: Boolean = false,
    showDragHandle: Boolean = true,
    longPressDragModifier: Modifier? = null
) {
    val colors = LocalFluxGetColors.current
    val favicon = rememberTabFavicon(preview)
    val profile = rememberTabProfile(preview)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberTabPressScale(interactionSource, mergeHighlighted)
    val borderWidth = rememberTabBorderWidth(isActive, mergeHighlighted)
    val accentColor = if (preview.isIncognito) IncognitoAccent else colors.accentStroke
    val borderColor = if (isActive || mergeHighlighted) accentColor else if (preview.isIncognito) IncognitoAccent.copy(alpha = 0.25f) else colors.divider
    val rowBg = if (preview.isIncognito) IncognitoCardBackground else colors.cardBackground
    val onRow = if (preview.isIncognito) IncognitoOnCard else colors.onSurface
    val onRowSecondary = if (preview.isIncognito) IncognitoOnCardSecondary else colors.secondaryText
    val context = LocalContext.current
    val stripUrlScheme = remember {
        runCatching {
            PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(PREF_STRIP_URL_SCHEME, true)
        }.getOrDefault(true)
    }
    val host = remember(preview.url, stripUrlScheme) {
        if (stripUrlScheme) {
            if (preview.url.startsWith("http://", true) || preview.url.startsWith("https://", true)) {
                stripUrlForDisplay(preview.url)
            } else {
                runCatching { Uri.parse(preview.url).host }.getOrNull().orEmpty()
            }
        } else {
            preview.url.takeUnless { isFluxGetHomeUrl(it) }.orEmpty()
        }
    }
    val shape = RoundedCornerShape(FluxGetRadius.Medium)

    Row(
        modifier
            .fillMaxWidth()
            .height(TabListRowHeight)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(shape)
            .background(rowBg)
            .border(borderWidth, borderColor, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { if (selectionMode) onToggleSelect() else onOpen() },
                onLongClick = if (longPressDragModifier == null) ({ if (!selectionMode) onEnterSelection() }) else null
            )
            .then(longPressDragModifier ?: Modifier)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = selectionMode,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.6f),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.6f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FluxGetCheckbox(checked = selected, onCheckedChange = { onToggleSelect() }, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
            }
        }
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(FluxGetRadius.Small))
                .background(if (preview.isIncognito) FluxGetIncognitoColors.CardThumbnailBackground else colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (favicon != null && !preview.isIncognito) {
                Image(favicon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(20.dp))
            } else {
                Icon(
                    if (preview.isIncognito) Icons.Outlined.VisibilityOff else Icons.Rounded.Public,
                    contentDescription = null,
                    tint = if (preview.isIncognito) IncognitoAccent else onRowSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (preview.isPinned) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.tab_pinned),
                        tint = accentColor,
                        modifier = Modifier.padding(end = 4.dp).size(14.dp)
                    )
                }
                Text(
                    preview.title.ifBlank { stringResource(R.string.new_tab) },
                    color = onRow,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            if (host.isNotEmpty() || profile != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (profile != null && !preview.isIncognito) {
                        Box(Modifier.padding(end = 5.dp).size(8.dp).clip(CircleShape).background(Color(profile.color)))
                    }
                    Text(
                        host.ifEmpty { profile?.name.orEmpty() },
                        color = onRowSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        AnimatedVisibility(visible = !selectionMode, enter = fadeIn(tween(150)), exit = fadeOut(tween(120))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val audio = preview.audio
                if (audio != null && (audio.audible || audio.muted)) {
                    IconButton(onClick = onToggleMute, modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)) {
                        Icon(
                            if (audio.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(if (audio.muted) R.string.tab_unmute_desc else R.string.tab_mute_desc),
                            tint = if (audio.muted) onRowSecondary else accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (showDragHandle) {
                    Icon(
                        Icons.Rounded.DragIndicator,
                        contentDescription = stringResource(R.string.tab_menu_drag_handle_desc),
                        tint = onRowSecondary,
                        modifier = dragHandleModifier.size(36.dp).padding(8.dp)
                    )
                }
                TabPinMenuButton(preview.isPinned, onTogglePin, onRowSecondary, 36.dp, 18.dp)
                IconButton(onClick = onClose, modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_tab),
                        tint = onRowSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabPinMenuButton(
    pinned: Boolean,
    onTogglePin: () -> Unit,
    tint: Color,
    buttonSize: Dp,
    iconSize: Dp
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.minimumInteractiveComponentSize().size(buttonSize)) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.tab_menu_more_options),
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
        FluxGetDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            ListMenuItem(
                if (pinned) Icons.Outlined.PushPin else Icons.Rounded.PushPin,
                stringResource(if (pinned) R.string.tab_menu_unpin_tab else R.string.tab_menu_pin_tab),
                checked = false
            ) {
                expanded = false; onTogglePin()
            }
        }
    }
}

internal val TabListRowHeight = 64.dp

@Composable
internal fun SwipeToCloseContainer(
    enabled: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val flingThreshold = with(LocalDensity.current) { 900.dp.toPx() }

    fun settleTo(target: Float, onSettled: (() -> Unit)? = null) {
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(offset, target, animationSpec = if (target == 0f) spring(dampingRatio = 0.7f) else tween(160)) { value, _ -> offset = value }
            if (onSettled != null) {
                onSettled()
                delay(600)
                offset = 0f
            }
        }
    }

    LaunchedEffect(enabled) {
        if (!enabled && offset != 0f) settleTo(0f)
    }

    val draggableState = rememberDraggableState { delta -> offset += delta }
    Box(
        modifier
            .onSizeChanged { width = it.width }
            .graphicsLayer {
                translationX = offset
                alpha = if (width > 0) (1f - abs(offset) / width).coerceIn(0f, 1f) else 1f
            }
            .draggable(
                state = draggableState,
                orientation = Orientation.Horizontal,
                enabled = enabled,
                onDragStarted = { settleJob?.cancel() },
                onDragStopped = { velocity ->
                    val direction = if (offset != 0f) sign(offset) else sign(velocity)
                    val flung = abs(velocity) > flingThreshold && sign(velocity) == direction
                    if (width > 0 && direction != 0f && (abs(offset) > width * 0.4f || flung)) {
                        settleTo(direction * width, onClose)
                    } else {
                        settleTo(0f)
                    }
                }
            )
    ) {
        content()
    }
}

@Composable
private fun rememberTabProfile(preview: TabPreview): BrowserProfile? {
    val appContext = LocalContext.current
    return remember(preview.profileId) {
        if (preview.profileId == WebProfiles.DEFAULT_ID) null
        else ProfileRepository.get(appContext, preview.profileId)
    }
}

@Composable
private fun rememberTabPressScale(interactionSource: MutableInteractionSource, mergeHighlighted: Boolean): Float {
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
            }
        }
    }
    val scale by animateFloatAsState(
        when {
            mergeHighlighted -> 0.9f
            pressed -> FluxGetMotion.PRESS_SCALE
            else -> 1f
        },
        animationSpec = FluxGetMotion.tactileSpring(),
        label = "cardPressScale"
    )
    return scale
}

@Composable
private fun rememberTabBorderWidth(isActive: Boolean, mergeHighlighted: Boolean): Dp {
    val width by animateDpAsState(
        when {
            mergeHighlighted -> 3.dp
            isActive -> 2.dp
            else -> 1.dp
        },
        label = "cardBorderWidth"
    )
    return width
}

@Composable
internal fun TabMenuSectionHeader(isIncognitoSection: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalFluxGetColors.current
    Row(
        modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (isIncognitoSection) Icons.Outlined.VisibilityOff else Icons.Rounded.Public,
            contentDescription = null,
            tint = if (isIncognitoSection) IncognitoAccent else colors.secondaryText,
            modifier = Modifier.size(14.dp)
        )
        Text(
            stringResource(if (isIncognitoSection) R.string.tabs_section_incognito else R.string.tabs_section_normal),
            color = if (isIncognitoSection) IncognitoAccent else colors.secondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

@Composable
internal fun NewTabButton(text: String, iconRes: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalFluxGetColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier.height(FluxGetMinTouchTarget).fluxGetPressScale(interactionSource),
        shape = RoundedCornerShape(FluxGetRadius.Sheet),
        colors = ButtonDefaults.buttonColors(containerColor = colors.buttonBackground, contentColor = colors.buttonTextColor),
        contentPadding = PaddingValues(horizontal = 14.dp)
    ) {
        Icon(iconRes, contentDescription = null, tint = colors.buttonIconTint, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = colors.buttonTextColor, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
internal fun rememberTabFavicon(tab: TabPreview): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(tab.url, tab.isIncognito) { mutableStateOf<Bitmap?>(null) }
    var sharp by remember(tab.url, tab.isIncognito) {
        mutableStateOf(if (tab.isIncognito) null else SharpFavicon.cached(tab.url))
    }
    LaunchedEffect(tab.url, tab.isIncognito) {
        val faviconUrl = FaviconCache.faviconUrlFor(tab.url)
        if (faviconUrl.isEmpty()) return@LaunchedEffect
        FaviconCache.load(context, faviconUrl, incognito = tab.isIncognito) { bmp -> bitmap = bmp }
    }
    LaunchedEffect(tab.url, tab.isIncognito) {
        if (!tab.isIncognito && sharp == null) sharp = SharpFavicon.load(context, tab.url)
    }
    return SharpFavicon.pick(bitmap, sharp)
}
