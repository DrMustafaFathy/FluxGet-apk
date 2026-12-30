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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val TABULAR_NUMS_FEATURE = "tnum"

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR_NUMS_FEATURE)

val FluxGetMinTouchTarget = 48.dp
val FluxGetTopBarHeight = 60.dp
val FluxGetContrastInk = Color(0xFF1B1B1F)

object FluxGetIncognitoColors {
    val CardBackground = Color(0xFF23202E)
    val CardThumbnailBackground = Color(0xFF191722)
    val OnCard = Color(0xFFF1EEF9)
    val OnCardSecondary = Color(0xFFA8A1B8)
    val Accent = Color(0xFFC4B5FD)
    val MeshPrimary = Color(0xFF4C1D95)
    val MeshSecondary = Color(0xFF312E81)
    val MeshHighlight = Color(0xFF8B5CF6)
}

object FluxGetGlassPalette {
    val MeshLightLime = Color(0xFFC7F56E)
    val MeshLightSky = Color(0xFF84B4EB)
    val MeshLightMist = Color(0xFFC7D2FE)
    val MeshDarkIndigo = Color(0xFF4F46E5)
    val MeshDarkAbyss = Color(0xFF1E1B4B)
    val MeshDarkEmerald = Color(0xFF34D399)

    val CardStackIndigoStart = Color(0xFF4338CA)
    val CardStackIndigoEnd = Color(0xFF6366F1)
    val CardStackLimeStart = Color(0xFFB4F04E)
    val CardStackLimeEnd = Color(0xFFD9F99D)
    val CardStackAmberStart = Color(0xFFF59E0B)
    val CardStackAmberEnd = Color(0xFFFCD34D)
    val CardStackPlumStart = Color(0xFF6D28D9)
    val CardStackPlumEnd = Color(0xFFA78BFA)
    val CardStackSlateStart = Color(0xFF334155)
    val CardStackSlateEnd = Color(0xFF64748B)
    val CardStackInkDark = Color(0xFF0E1117)
    val CardStackInkLight = Color(0xFFF8FAFC)
    val ScrimDark = Color(0xFF05060A)
    val ScrimLight = Color(0xFFF1F4F9)
}

object FluxGetRadius {
    val XSmall = 6.dp
    val Small = 10.dp
    val Tile = 12.dp
    val Medium = 14.dp
    val Card = 16.dp
    val Large = 20.dp
    val CardHero = 22.dp
    val Sheet = 24.dp
    val GlassSheet = 28.dp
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
        fontSize = 44.sp,
        lineHeight = 48.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    ),
    displayMedium = TextStyle(
        fontSize = 38.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    ),
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    ),
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = TABULAR_NUMS_FEATURE
    ),
    labelSmall = TextStyle(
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
