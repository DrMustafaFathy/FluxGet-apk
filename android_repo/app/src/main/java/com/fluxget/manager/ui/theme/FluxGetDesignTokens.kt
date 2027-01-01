package com.fluxget.manager.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluxget.manager.R

const val TABULAR_NUMS_FEATURE = "tnum"

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold)
)

val GeistFontFamily = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold)
)

val GeistMonoFontFamily = FontFamily(
    Font(R.font.geist_mono_medium, FontWeight.Medium)
)

val FluxGetMonoStyle = TextStyle(
    fontFamily = GeistMonoFontFamily,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = TABULAR_NUMS_FEATURE
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR_NUMS_FEATURE)

val FluxGetMinTouchTarget = 48.dp
val FluxGetTopBarHeight = 60.dp
val FluxGetContrastInk = Color(0xFF0B1C30)
val FluxGetLightContrastInk = Color(0xFFEEEFFF)

fun fluxGetContrastInkFor(background: Color, threshold: Float = 0.5f): Color =
    if (background.luminance() > threshold) FluxGetContrastInk else FluxGetLightContrastInk

object FluxGetIncognitoColors {
    val CardBackground = Color(0xFF1E1F27)
    val CardThumbnailBackground = Color(0xFF12131A)
    val OnCard = Color(0xFFE3E1EC)
    val OnCardSecondary = Color(0xFFC6C5CF)
    val Accent = Color(0xFF89CEFF)
}

object FluxGetGlassPalette {
    val CardStackInkDark = Color(0xFF12131A)
    val CardStackInkLight = Color(0xFFF8F9FF)
    val ScrimDark = Color(0xFF0D0E15)
    val ScrimLight = Color(0xFF0B1C30)
}

object FluxGetRadius {
    val XSmall = 6.dp
    val Small = 8.dp
    val Tile = 12.dp
    val Medium = 12.dp
    val Card = 16.dp
    val Large = 20.dp
    val CardHero = 24.dp
    val Sheet = 24.dp
    val GlassSheet = 24.dp
}

val FluxGetShapes = Shapes(
    extraSmall = RoundedCornerShape(FluxGetRadius.Small),
    small = RoundedCornerShape(FluxGetRadius.Small),
    medium = RoundedCornerShape(FluxGetRadius.Medium),
    large = RoundedCornerShape(FluxGetRadius.Large),
    extraLarge = RoundedCornerShape(FluxGetRadius.Sheet)
)

val FluxGetTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    ),
    displayMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    ),
    displaySmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    ),
    headlineLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = GeistFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontFamily = GeistFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontFamily = GeistFontFamily,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontFamily = GeistFontFamily,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontFamily = GeistFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontFamily = GeistFontFamily,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontFamily = GeistFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    ),
    labelSmall = TextStyle(
        fontFamily = GeistFontFamily,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    )
)

object FluxGetMotion {
    const val PRESS_SCALE = 0.96f
    const val PRESS_DURATION_MS = 80
    const val MENU_ENTER_MS = 180
    const val DIALOG_ENTER_MS = 220
    const val BAR_REVEAL_MS = 180
    const val OVERLAY_ENTER_MS = 260
    const val OVERLAY_EXIT_MS = 200
    const val HOLD_DELETE_MS = 850
    const val PULSE_DOT_DURATION_MS = 900
    const val MESH_LOOP_MS = 12000
    const val HIGHLIGHT_FLASH_MS = 1100

    fun <T> layoutSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> tactileSpring() = spring<T>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> liquidSpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = 340f
    )

    fun <T> popSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 420f
    )

    fun <T> fastEaseOut(durationMs: Int = MENU_ENTER_MS) = tween<T>(
        durationMillis = durationMs,
        easing = FastOutSlowInEasing
    )
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun Modifier.fluxGetPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = FluxGetMotion.PRESS_SCALE
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) {
            tween(durationMillis = FluxGetMotion.PRESS_DURATION_MS, easing = FastOutSlowInEasing)
        } else {
            FluxGetMotion.tactileSpring()
        },
        label = "fluxGetPressScale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
