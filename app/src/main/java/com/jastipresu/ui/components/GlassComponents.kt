package com.jastipresu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.jastipresu.R
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LocalReducedMotionEnabled
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import com.jastipresu.ui.theme.LiquidCanvasLightEnd
import com.jastipresu.ui.theme.LiquidCanvasLightMid
import com.jastipresu.ui.theme.LiquidCanvasLightStart
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassBorderLight
import com.jastipresu.ui.theme.LiquidGlassBorderLightSubtle
import com.jastipresu.ui.theme.LiquidGlassCard
import com.jastipresu.ui.theme.LiquidGlassCardLight
import com.jastipresu.ui.theme.LiquidGlassGlowIndigoLight
import com.jastipresu.ui.theme.LiquidGlassGlowSky
import com.jastipresu.ui.theme.LiquidGlassGlowSkyLight
import com.jastipresu.ui.theme.LiquidGlassGlowTeal
import com.jastipresu.ui.theme.LiquidGlassGlowTealLight
import com.jastipresu.ui.theme.LiquidGlassHighlight
import com.jastipresu.ui.theme.LiquidGlassHighlightLight
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.LiquidGlassSurfaceLight
import com.jastipresu.ui.theme.LiquidNavyCanvas
import com.jastipresu.ui.theme.LiquidSlateBg
import com.jastipresu.ui.theme.LiquidTextMuted
import com.jastipresu.ui.theme.LiquidTextMutedLight
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextPrimaryLight
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LiquidTextSecondaryLight
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.PresUNavyPrimary
import com.jastipresu.ui.theme.PresURose
import com.jastipresu.ui.theme.PresURoseLight
import com.jastipresu.ui.theme.PresUSkyBlue
import com.jastipresu.ui.theme.PresUTealAccent

private val GlassPillShape = RoundedCornerShape(50)
private val DefaultGlassSurfaceShape = RoundedCornerShape(24.dp)
private val DefaultGlassCardShape = RoundedCornerShape(JastipKuTokens.Radius.card)
private val DefaultSearchBarShape = RoundedCornerShape(28.dp)
private val GlassAvatarMonogramBrush = Brush.linearGradient(
    listOf(Color(0xFF0066FF), Color(0xFF00C49F))
)

/**
 * 1. GlassBackground:
 * Ambient background container supporting:
 * - Light Mode: Soft airy sky/periwinkle gradient with luminous subtle blue/cyan/indigo ambient glows.
 * - Dark Mode: Deep slate/navy canvas with restrained sky/teal ambient glows.
 */
@Composable
fun GlassBackground(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    if (!enabled) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
        }
        return
    }

    val isDark = isSystemInDarkTheme()

    val bgBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    LiquidSlateBg,
                    LiquidNavyCanvas,
                    Color(0xFF0D1B2E)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    LiquidCanvasLightStart,
                    LiquidCanvasLightMid,
                    LiquidCanvasLightEnd
                )
            )
        }
    }

    val topGlowColor = remember(isDark) {
        if (isDark) LiquidGlassGlowSky.copy(alpha = 0.20f) else LiquidGlassGlowSkyLight
    }
    val leftGlowColor = remember(isDark) {
        if (isDark) LiquidGlassGlowTeal.copy(alpha = 0.16f) else LiquidGlassGlowIndigoLight
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .drawWithCache {
                val topGlowRadius = 190.dp.toPx()
                val topGlowCenter = Offset(size.width - topGlowRadius * 0.65f, topGlowRadius * 0.65f)
                val topGlowBrush = Brush.radialGradient(
                    colors = listOf(topGlowColor, Color.Transparent),
                    center = topGlowCenter,
                    radius = topGlowRadius
                )
                val leftGlowRadius = 180.dp.toPx()
                val leftGlowCenter = Offset(leftGlowRadius * 0.65f, size.height * 0.5f)
                val leftGlowBrush = Brush.radialGradient(
                    colors = listOf(leftGlowColor, Color.Transparent),
                    center = leftGlowCenter,
                    radius = leftGlowRadius
                )
                onDrawBehind {
                    drawCircle(brush = topGlowBrush, radius = topGlowRadius, center = topGlowCenter)
                    drawCircle(brush = leftGlowBrush, radius = leftGlowRadius, center = leftGlowCenter)
                }
            }
            .testTag("glass_background_layer")
    ) {
        content()
    }
}

/**
 * 2. GlassSurface:
 * Primary translucent surface recreating the iOS 26 Liquid Glass aesthetic.
 * Includes translucent fill, soft inner highlight gradient, and translucent border.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = DefaultGlassSurfaceShape,
    tonalElevation: Dp = 2.dp,
    shadowElevation: Dp = 4.dp,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val finalBg = backgroundColor ?: if (isDark) LiquidGlassSurface else LiquidGlassSurfaceLight
    val finalBorder = borderColor ?: if (isDark) LiquidGlassBorder else LiquidGlassBorderLightSubtle
    val highlightColor = if (isDark) LiquidGlassHighlight else LiquidGlassHighlightLight
    val borderStroke = remember(finalBorder) { BorderStroke(1.dp, finalBorder) }

    Surface(
        modifier = modifier.then(
            if (shadowElevation > 0.dp) {
                Modifier.shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    ambientColor = if (isDark) Color.Black.copy(alpha = 0.4f) else Color(0xFF0F1E36).copy(alpha = 0.08f),
                    spotColor = if (isDark) PresUSkyBlue.copy(alpha = 0.12f) else PresUBlue.copy(alpha = 0.08f)
                )
            } else Modifier
        ),
        shape = shape,
        color = finalBg,
        tonalElevation = tonalElevation,
        border = borderStroke
    ) {
        // Inner highlight layer drawn only across top 100px strip
        Box(
            modifier = Modifier.drawWithCache {
                val highlightBrush = Brush.verticalGradient(
                    colors = listOf(highlightColor, Color.Transparent),
                    startY = 0f,
                    endY = 100f
                )
                onDrawBehind {
                    val h = 100f.coerceAtMost(size.height)
                    if (h > 0f) {
                        drawRect(brush = highlightBrush, size = Size(size.width, h))
                    }
                }
            }
        ) {
            content()
        }
    }
}

/**
 * 3. GlassCard:
 * High contrast, elevated card with smooth rounded corners, restrained shadow,
 * optional click listener with ripple.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = DefaultGlassCardShape,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    shadowElevation: Dp = 1.5.dp,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val finalBg = backgroundColor ?: if (isDark) LiquidGlassCard else LiquidGlassCardLight
    val finalBorder = borderColor ?: if (isDark) LiquidGlassBorder else LiquidGlassBorderLight
    val highlightTopColor = if (isDark) Color(0x0DFFFFFF) else Color(0x99FFFFFF)
    val ambientShadow = if (isDark) Color(0x59000000) else Color(0x0D0B1220)
    val spotShadow = if (isDark) Color(0x1A38BDF8) else Color(0x0D0066FF)
    val borderStroke = remember(finalBorder) {
        BorderStroke(JastipKuTokens.Surface.hairlineWidth, finalBorder)
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = PresUBlue),
            onClick = onClick
        )
    } else Modifier

    val baseModifier = modifier
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .then(
            if (shadowElevation > 0.dp) {
                Modifier.shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    ambientColor = ambientShadow,
                    spotColor = spotShadow
                )
            } else Modifier
        )
        .clip(shape)
        .background(finalBg)
        .drawWithCache {
            val highlightBrush = Brush.verticalGradient(
                colors = listOf(highlightTopColor, Color.Transparent),
                startY = 0f,
                endY = 60f
            )
            onDrawBehind {
                val h = 60f.coerceAtMost(size.height)
                if (h > 0f) {
                    drawRect(brush = highlightBrush, size = Size(size.width, h))
                }
            }
        }
        .border(borderStroke, shape)
        .then(clickableModifier)

    Box(modifier = baseModifier) {
        content()
    }
}

/**
 * 4. GlassButton:
 * Distinctive button styling supporting:
 * - PRIMARY: Electric Blue gradient pill with crisp white text.
 * - SECONDARY: Translucent soft glass pill with subtle border.
 * - EMERALD: Emerald green accent gradient.
 * - DANGER: Coral rose gradient.
 */
enum class GlassButtonVariant {
    PRIMARY,      // Electric Blue Gradient
    SECONDARY,    // Translucent Glass Pill
    EMERALD,      // Emerald Teal Gradient
    DANGER        // Crimson Rose Gradient
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: GlassButtonVariant = GlassButtonVariant.PRIMARY,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = GlassPillShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
    testTag: String? = null,
) {
    val isDark = isSystemInDarkTheme()

    val backgroundBrush = remember(variant, isDark) {
        when (variant) {
            GlassButtonVariant.PRIMARY -> Brush.horizontalGradient(
                listOf(Color(0xFF0066FF), Color(0xFF2575FC))
            )
            GlassButtonVariant.EMERALD -> Brush.horizontalGradient(
                listOf(Color(0xFF00BFA5), Color(0xFF00D2B4))
            )
            GlassButtonVariant.DANGER -> Brush.horizontalGradient(
                listOf(Color(0xFFEF4444), Color(0xFFF43F5E))
            )
            GlassButtonVariant.SECONDARY -> if (isDark) {
                SolidColor(Color.White.copy(alpha = 0.08f))
            } else {
                SolidColor(Color(0xFFF0F5FD))
            }
        }
    }

    val contentColor = when (variant) {
        GlassButtonVariant.PRIMARY -> Color.White
        GlassButtonVariant.EMERALD -> Color.White
        GlassButtonVariant.DANGER -> Color.White
        GlassButtonVariant.SECONDARY -> if (isDark) LiquidTextPrimary else PresUNavyPrimary
    }

    val border = remember(variant, isDark) {
        when (variant) {
            GlassButtonVariant.SECONDARY -> BorderStroke(1.dp, if (isDark) LiquidGlassBorder else Color(0xFFD4E2F4))
            GlassButtonVariant.PRIMARY -> BorderStroke(1.dp, Color(0xFF90BFFF).copy(alpha = 0.5f))
            GlassButtonVariant.EMERALD -> BorderStroke(1.dp, Color(0xFF5EEAD4).copy(alpha = 0.5f))
            GlassButtonVariant.DANGER -> BorderStroke(1.dp, Color(0xFFFECDD3).copy(alpha = 0.5f))
        }
    }

    val shadowElevation = if (variant == GlassButtonVariant.PRIMARY || variant == GlassButtonVariant.EMERALD) 5.dp else 1.dp

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = if (variant == GlassButtonVariant.PRIMARY) PresUBlue else PresUTealAccent
            )
            .clip(shape)
            .background(backgroundBrush)
            .border(border, shape)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = contentColor.copy(alpha = 0.2f)),
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    icon()
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 0.2.sp
                ),
                color = contentColor
            )
        }
    }
}

/**
 * 5. GlassSegmentedControl:
 * iOS 26-inspired liquid glass segmented pill switch (e.g. [ Buyer ] | [ Jastiper ]).
 */
@Composable
fun GlassSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "glass_segmented_control"
) {
    val isDark = isSystemInDarkTheme()
    val reducedMotion = LocalReducedMotionEnabled.current
    val animDuration = if (reducedMotion) 0 else JastipKuTokens.Duration.fast

    val containerBg = if (isDark) Color(0x33000000) else Color(0xFFF1F5F9)
    val containerBorder = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val containerBorderStroke = remember(containerBorder) {
        BorderStroke(JastipKuTokens.Surface.hairlineWidth, containerBorder)
    }

    Box(
        modifier = modifier
            .testTag(testTag)
            .clip(GlassPillShape)
            .background(containerBg)
            .border(containerBorderStroke, GlassPillShape)
            .padding(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, title ->
                val isSelected = selectedIndex == index
                val itemBgState = animateColorAsState(
                    targetValue = if (isSelected) {
                        if (isDark) Color(0xFF1E3A5F) else Color.White
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(durationMillis = animDuration, easing = FastOutSlowInEasing),
                    label = "seg_bg_$index"
                )

                val itemTextColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        if (isDark) PresUSkyBlue else PresUBlue
                    } else {
                        if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
                    },
                    animationSpec = tween(durationMillis = animDuration, easing = FastOutSlowInEasing),
                    label = "seg_text_$index"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .then(
                            if (isSelected) Modifier.shadow(
                                elevation = 1.5.dp,
                                shape = GlassPillShape,
                                ambientColor = Color.Black.copy(alpha = 0.08f)
                            ) else Modifier
                        )
                        .clip(GlassPillShape)
                        .drawBehind {
                            val bg = itemBgState.value
                            if (bg.alpha > 0f) drawRect(bg)
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onItemSelected(index) }
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp
                        ),
                        color = itemTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 6. GlassChip:
 * Pill filter or category chip with animated active/inactive glass states.
 */
@Composable
fun GlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null,
) {
    val isDark = isSystemInDarkTheme()
    val reducedMotion = LocalReducedMotionEnabled.current
    val animDuration = if (reducedMotion) 0 else JastipKuTokens.Duration.fast

    val targetBg = if (selected) {
        if (isDark) Color(0x3300D2B4) else PresUBlue
    } else {
        if (isDark) Color(0x14FFFFFF) else Color(0xEEFFFFFF)
    }

    val targetBorder = if (selected) {
        if (isDark) PresUTealAccent.copy(alpha = 0.75f) else PresUBlue
    } else {
        if (isDark) LiquidGlassBorder else Color(0xFFDDE6F2)
    }

    val targetTextColor = if (selected) {
        Color.White
    } else {
        if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    }

    val animatedBgState = animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
        label = "chip_bg"
    )
    val animatedBorderState = animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
        label = "chip_border"
    )
    val animatedTextColor by animateColorAsState(
        targetValue = targetTextColor,
        animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
        label = "chip_text"
    )

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .then(
                if (selected) Modifier.shadow(
                    elevation = 2.dp,
                    shape = GlassPillShape,
                    ambientColor = Color.Black.copy(alpha = 0.1f)
                ) else Modifier
            )
            .clip(GlassPillShape)
            .drawBehind {
                val bg = animatedBgState.value
                if (bg.alpha > 0f) drawRect(bg)
                val border = animatedBorderState.value
                if (border.alpha > 0f) {
                    val strokePx = 1.dp.toPx()
                    val half = strokePx * 0.5f
                    val radius = size.height * 0.5f
                    drawRoundRect(
                        color = border,
                        topLeft = Offset(half, half),
                        size = Size((size.width - strokePx).coerceAtLeast(0f), (size.height - strokePx).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = PresUBlue),
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                CompositionLocalProvider(LocalContentColor provides animatedTextColor) {
                    leadingIcon()
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp
                ),
                color = animatedTextColor
            )
        }
    }
}

/**
 * 7. GlassSearchBar:
 * Reusable translucent search bar with search icon, clear button, and subtle focus border.
 */
@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.glass_search_default_placeholder),
    onSearch: () -> Unit = {},
    testTag: String = "glass_search_bar",
) {
    val isDark = isSystemInDarkTheme()

    val bg = if (isDark) LiquidGlassSurface else Color.White
    val border = if (isDark) LiquidGlassBorder else Color(0xFFDCE6F2)
    val borderStroke = remember(border) { BorderStroke(1.dp, border) }
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textMuted = if (isDark) LiquidTextMuted else LiquidTextMutedLight

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
            .shadow(
                elevation = 2.dp,
                shape = DefaultSearchBarShape,
                ambientColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(DefaultSearchBarShape)
            .background(bg)
            .border(borderStroke, DefaultSearchBarShape)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = stringResource(R.string.common_search),
                tint = PresUBlue,
                modifier = Modifier.size(20.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = textMuted
                    )
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(PresUBlue),
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(R.string.common_clear),
                        tint = textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * 8. GlassSectionHeader:
 * Standardized section header with title and action button ("Lihat Semua >" / "Lihat Detail >").
 */
@Composable
fun GlassSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val isDark = isSystemInDarkTheme()
    val titleColor = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JastipKuFontFamilies.primary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                letterSpacing = (-0.4).sp
            ),
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )

        if (actionText != null && onActionClick != null) {
            Box(
                modifier = Modifier
                    .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = PresUBlue),
                        onClick = onActionClick
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    ),
                    color = PresUBlue,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 9. GlassAvatar:
 * Standardized avatar component supporting remote photoUrl via Coil (with error fallback),
 * local image resource (e.g. img_avatar_zahara), gradient monogram initials, and active online dot.
 */
@Composable
fun GlassAvatar(
    name: String,
    modifier: Modifier = Modifier,
    imageRes: Int? = null,
    photoUrl: String? = null,
    size: Dp = 46.dp,
    isOnline: Boolean = false,
    testTag: String? = null,
) {
    val isDark = isSystemInDarkTheme()
    val borderColor = if (isDark) PresUSkyBlue.copy(alpha = 0.5f) else Color.White

    Box(
        modifier = modifier
            .size(size)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (!photoUrl.isNullOrBlank()) {
            val context = LocalContext.current
            val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
            val imageRequest = remember(photoUrl, sizePx, context) {
                ImageRequest.Builder(context)
                    .data(photoUrl)
                    .size(sizePx)
                    .crossfade(120)
                    .build()
            }
            val painter = rememberAsyncImagePainter(model = imageRequest)
            val isLoaded = painter.state is AsyncImagePainter.State.Success

            if (!isLoaded) {
                GlassAvatarFallback(
                    name = name,
                    imageRes = imageRes,
                    size = size,
                    borderColor = borderColor
                )
            }
            Image(
                painter = painter,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(BorderStroke(1.5.dp, borderColor), CircleShape)
            )
        } else {
            GlassAvatarFallback(
                name = name,
                imageRes = imageRes,
                size = size,
                borderColor = borderColor
            )
        }

        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(Color(0xFF00C49F))
                    .border(BorderStroke(1.5.dp, Color.White), CircleShape)
            )
        }
    }
}

@Composable
private fun GlassAvatarFallback(
    name: String,
    imageRes: Int?,
    size: Dp,
    borderColor: Color,
) {
    val borderStroke = remember(borderColor) { BorderStroke(1.5.dp, borderColor) }
    if (imageRes != null) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = name,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(borderStroke, CircleShape),
            contentScale = ContentScale.Crop
        )
    } else {
        val initials = remember(name) {
            name.split(" ")
                .mapNotNull { it.firstOrNull()?.toString() }
                .take(2)
                .joinToString("")
                .uppercase()
                .ifEmpty { "JP" }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(GlassAvatarMonogramBrush)
                .border(borderStroke, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = TextStyle(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.38f).sp
                )
            )
        }
    }
}

/**
 * 10. GlassBadge:
 * Semantic status badge with soft background and vibrant text.
 */
@Composable
fun GlassBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PresUEmerald,
    backgroundColor: Color = PresUEmeraldLight,
    hasDot: Boolean = true,
) {
    val isDark = isSystemInDarkTheme()
    val finalBg = if (isDark) color.copy(alpha = 0.18f) else backgroundColor
    val finalTextColor = color
    val borderStroke = remember(color) { BorderStroke(1.dp, color.copy(alpha = 0.3f)) }

    Box(
        modifier = modifier
            .clip(GlassPillShape)
            .background(finalBg)
            .border(borderStroke, GlassPillShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (hasDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JastipKuFontFamilies.compact,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = finalTextColor
            )
        }
    }
}

/**
 * 11. GlassTopBar:
 * Clean iOS-inspired header with App Logo Crest, title "JastipKu", subtitle,
 * notifications bell, and user avatar with >= 48dp accessible touch targets.
 */
@Composable
fun GlassTopBar(
    subtitle: String = stringResource(R.string.glass_topbar_default_subtitle),
    userName: String = stringResource(R.string.common_default_student_name),
    avatarRes: Int? = null,
    avatarPhotoUrl: String? = null,
    onAvatarClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val titleColor = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val subtitleColor = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JastipKuTokens.Spacing.screenHorizontal, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // App identity (Logo + Title + Subtitle) with weight to prevent cramping
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App Logo Crest
            Image(
                painter = painterResource(id = R.drawable.ic_jastipresu_logo),
                contentDescription = stringResource(R.string.glass_logo_content_desc),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(BorderStroke(1.5.dp, Color.White), CircleShape),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "JastipKu",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JastipKuFontFamilies.compact,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Action buttons: Notifications Bell + User Avatar with 48dp minimum touch targets
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Notification Bell with Badge (48dp touch target)
            Box(
                modifier = Modifier
                    .size(JastipKuTokens.Surface.minTouchTarget)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = PresUBlue),
                        onClick = onNotificationClick
                    )
                    .testTag("top_bar_notifications_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.White)
                        .border(BorderStroke(1.dp, if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = stringResource(R.string.home_notifications_content_desc),
                        tint = if (isDark) LiquidTextSecondary else LiquidTextPrimaryLight,
                        modifier = Modifier.size(20.dp)
                    )
                    // Small indicator dot
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 7.dp, end = 7.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(PresURose)
                    )
                }
            }

            // User Avatar (48dp touch target)
            Box(
                modifier = Modifier
                    .size(JastipKuTokens.Surface.minTouchTarget)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = PresUBlue),
                        onClick = onAvatarClick
                    )
                    .testTag("top_bar_avatar_button"),
                contentAlignment = Alignment.Center
            ) {
                GlassAvatar(
                    name = userName,
                    imageRes = avatarRes,
                    photoUrl = avatarPhotoUrl,
                    size = 42.dp,
                    isOnline = true
                )
            }
        }
    }
}

@Composable
fun JastipKuAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { ProvideJastipKuLocale { confirmButton() } },
        modifier = modifier,
        dismissButton = dismissButton?.let { btn -> { ProvideJastipKuLocale { btn() } } },
        icon = icon?.let { ic -> { ProvideJastipKuLocale { ic() } } },
        title = title?.let { t -> { ProvideJastipKuLocale { t() } } },
        text = text?.let { body -> { ProvideJastipKuLocale { body() } } },
        shape = shape,
        containerColor = containerColor,
    )
}
