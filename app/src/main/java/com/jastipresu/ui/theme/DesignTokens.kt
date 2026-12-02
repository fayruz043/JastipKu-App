package com.jastipresu.ui.theme

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized Design Tokens for JastipKu.
 * Inspired by clean iOS / Apple Music light visual hierarchy:
 * - Dominant crisp white background with high-contrast near-black ink
 * - Subtle translucent surfaces and hairline borders
 * - Generous 4dp/8dp spacing rhythm and 16-22dp rounded cards
 * - Minimum 48dp accessible touch targets
 */
@Immutable
data class JastipKuPaletteTokens(
    val background: Color,
    val canvasSubtle: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val translucentSurface: Color,
    val translucentNavBar: Color,
    val hairlineBorder: Color,
    val hairlineBorderSubtle: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
)

@Immutable
data class JastipKuSpacingTokens(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val screenHorizontal: Dp = 18.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val xxxl: Dp = 32.dp,
)

@Immutable
data class JastipKuRadiusTokens(
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val cardCompact: Dp = 16.dp,
    val card: Dp = 18.dp,
    val cardLarge: Dp = 22.dp,
    val sheet: Dp = 26.dp,
    val pill: Dp = 28.dp,
    val navBar: Dp = 32.dp,
)

@Immutable
data class JastipKuElevationTokens(
    val none: Dp = 0.dp,
    val subtle: Dp = 1.dp,
    val card: Dp = 3.dp,
    val surface: Dp = 4.dp,
    val floating: Dp = 10.dp,
    val modal: Dp = 16.dp,
)

@Immutable
data class JastipKuSurfaceTokens(
    val hairlineWidth: Dp = 1.dp,
    val borderWidth: Dp = 1.dp,
    val minTouchTarget: Dp = 48.dp,
)

@Immutable
data class JastipKuIconSizeTokens(
    val xs: Dp = 14.dp,
    val sm: Dp = 18.dp,
    val md: Dp = 20.dp,
    val nav: Dp = 22.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
)

@Immutable
data class JastipKuDurationTokens(
    val fast: Int = 150,
    val nav: Int = 180,
    val medium: Int = 200,
    val slow: Int = 280,
)

object JastipKuColorTokens {
    val Light = JastipKuPaletteTokens(
        background = Color(0xFFFFFFFF),
        canvasSubtle = Color(0xFFFAFBFD),
        surface = Color(0xFFFFFFFF),
        surfaceSecondary = Color(0xFFF3F6FA),
        translucentSurface = Color(0xF5FFFFFF),
        translucentNavBar = Color(0xEBFFFFFF),
        hairlineBorder = Color(0xFFE4EAF3),
        hairlineBorderSubtle = Color(0xB3E2E8F0),
        inkPrimary = Color(0xFF0B1220),
        inkSecondary = Color(0xFF475569),
        inkMuted = Color(0xFF64748B),
        accent = Color(0xFF0066FF),
        accentSoft = Color(0xFFEBF3FE),
        success = Color(0xFF00A87A),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFEF4444),
    )

    val Dark = JastipKuPaletteTokens(
        background = Color(0xFF070E1A),
        canvasSubtle = Color(0xFF0B1728),
        surface = Color(0xEE0E1F38),
        surfaceSecondary = Color(0xFF132644),
        translucentSurface = Color(0xEB0E1F38),
        translucentNavBar = Color(0xEB0A1628),
        hairlineBorder = Color(0x3338BDF8),
        hairlineBorderSubtle = Color(0x26FFFFFF),
        inkPrimary = Color(0xFFF8FAFC),
        inkSecondary = Color(0xFF94A3B8),
        inkMuted = Color(0xFF64748B),
        accent = Color(0xFF38BDF8),
        accentSoft = Color(0x2E0066FF),
        success = Color(0xFF00D2B4),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFEF4444),
    )
}

@Immutable
data class JastipKuDesignTokens(
    val colors: JastipKuColorTokens = JastipKuColorTokens,
    val spacing: JastipKuSpacingTokens = JastipKuSpacingTokens(),
    val radius: JastipKuRadiusTokens = JastipKuRadiusTokens(),
    val elevation: JastipKuElevationTokens = JastipKuElevationTokens(),
    val surface: JastipKuSurfaceTokens = JastipKuSurfaceTokens(),
    val iconSize: JastipKuIconSizeTokens = JastipKuIconSizeTokens(),
    val duration: JastipKuDurationTokens = JastipKuDurationTokens(),
)

object JastipKuTokens {
    val Colors = JastipKuColorTokens
    val Spacing = JastipKuSpacingTokens()
    val Radius = JastipKuRadiusTokens()
    val Elevation = JastipKuElevationTokens()
    val Surface = JastipKuSurfaceTokens()
    val IconSize = JastipKuIconSizeTokens()
    val Duration = JastipKuDurationTokens()
}

val LocalJastipKuTokens = staticCompositionLocalOf { JastipKuDesignTokens() }
val LocalReducedMotionEnabled = staticCompositionLocalOf { false }

@Volatile
private var cachedReducedMotionSetting: Boolean? = null

fun resolveReducedMotionSetting(context: android.content.Context): Boolean {
    cachedReducedMotionSetting?.let { return it }
    val resolved = runCatching {
        val scale = Settings.Global.getFloat(
            context.applicationContext.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        val animatorsEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
        scale == 0f || !animatorsEnabled
    }.getOrDefault(false)
    cachedReducedMotionSetting = resolved
    return resolved
}

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        resolveReducedMotionSetting(context)
    }
}
