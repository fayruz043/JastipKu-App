package com.jastipresu.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jastipresu.R

/**
 * Centralized 4-role typography system for JastipKu using APK-bundled open-source Google Fonts:
 * - primary (SF Pro-inspired) -> Inter
 * - compact (SF Compact-inspired) -> Roboto Condensed
 * - mono (SF Mono-inspired) -> Roboto Mono
 * - editorial (New York-inspired) -> Source Serif 4
 */
object JastipKuFontFamilies {
    val primary: FontFamily = FontFamily(
        Font(R.font.inter, weight = FontWeight.Normal)
    )
    val compact: FontFamily = FontFamily(
        Font(R.font.roboto_condensed, weight = FontWeight.Normal)
    )
    val mono: FontFamily = FontFamily(
        Font(R.font.roboto_mono, weight = FontWeight.Normal)
    )
    val editorial: FontFamily = FontFamily(
        Font(R.font.source_serif_4, weight = FontWeight.Normal)
    )
}

/**
 * Specialized semantic typography styles outside standard Material 3 slots.
 */
object JastipKuTypeRoles {
    val editorialHeadline = TextStyle(
        fontFamily = JastipKuFontFamilies.editorial,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
    )
    val editorialTitle = TextStyle(
        fontFamily = JastipKuFontFamilies.editorial,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    )
    val monoNumber = TextStyle(
        fontFamily = JastipKuFontFamilies.mono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    )
    val monoCode = TextStyle(
        fontFamily = JastipKuFontFamilies.mono,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.4.sp,
    )
    val monoTimer = TextStyle(
        fontFamily = JastipKuFontFamilies.mono,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
    )
    val compactBadge = TextStyle(
        fontFamily = JastipKuFontFamilies.compact,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    )
    val compactNav = TextStyle(
        fontFamily = JastipKuFontFamilies.compact,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.1.sp,
    )
}

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.6).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = JastipKuFontFamilies.primary,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = JastipKuFontFamilies.compact,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = JastipKuFontFamilies.compact,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
    ),
)
