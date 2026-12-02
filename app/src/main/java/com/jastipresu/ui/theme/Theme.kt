package com.jastipresu.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jastipresu.data.preferences.AppLanguage
import com.jastipresu.data.preferences.AppLocaleManager

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.DEFAULT }
private val DefaultJastipKuTokens = JastipKuDesignTokens()

private val DarkColorScheme =
    darkColorScheme(
        primary = MdDarkPrimary,
        onPrimary = MdDarkOnPrimary,
        primaryContainer = MdDarkPrimaryContainer,
        onPrimaryContainer = MdDarkOnPrimaryContainer,
        secondary = MdDarkSecondary,
        onSecondary = MdDarkOnSecondary,
        secondaryContainer = MdDarkSecondaryContainer,
        onSecondaryContainer = MdDarkOnSecondaryContainer,
        tertiary = MdDarkTertiary,
        background = MdDarkBackground,
        onBackground = MdDarkOnBackground,
        surface = MdDarkSurface,
        onSurface = MdDarkOnSurface,
        surfaceVariant = MdDarkSurfaceVariant,
        onSurfaceVariant = MdDarkOnSurfaceVariant,
        outline = MdDarkOutline,
    )

private val LightColorScheme =
    lightColorScheme(
        primary = MdLightPrimary,
        onPrimary = MdLightOnPrimary,
        primaryContainer = MdLightPrimaryContainer,
        onPrimaryContainer = MdLightOnPrimaryContainer,
        secondary = MdLightSecondary,
        onSecondary = MdLightOnSecondary,
        secondaryContainer = MdLightSecondaryContainer,
        onSecondaryContainer = MdLightOnSecondaryContainer,
        tertiary = MdLightTertiary,
        background = MdLightBackground,
        onBackground = MdLightOnBackground,
        surface = MdLightSurface,
        onSurface = MdLightOnSurface,
        surfaceVariant = MdLightSurfaceVariant,
        onSurfaceVariant = MdLightOnSurfaceVariant,
        outline = MdLightOutline,
    )

val JastipKuShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ProvideJastipKuLocale(content: @Composable () -> Unit) {
    val currentContext = LocalContext.current
    val currentConfig = LocalConfiguration.current
    val observedLanguage by AppLocaleManager.currentLanguage.collectAsState()
    val effectiveLanguage = remember(currentContext, observedLanguage) {
        AppLocaleManager.ensureSynced(currentContext)
    }

    val configPrimaryLocale = remember(currentConfig) {
        val locales = currentConfig.locales
        if (locales.isEmpty) null else locales.get(0)
    }

    val localizedConfiguration = remember(currentConfig, configPrimaryLocale, effectiveLanguage) {
        if (effectiveLanguage.matchesLocale(configPrimaryLocale)) {
            currentConfig
        } else {
            val targetLocale = effectiveLanguage.toResourceLocale()
            Configuration(currentConfig).apply {
                setLocale(targetLocale)
                setLocales(LocaleList(targetLocale))
            }
        }
    }

    val localizedContext = remember(currentContext, currentConfig, configPrimaryLocale, effectiveLanguage) {
        if (effectiveLanguage.matchesLocale(configPrimaryLocale)) {
            currentContext
        } else {
            val configContext = currentContext.createConfigurationContext(localizedConfiguration)
            object : ContextWrapper(currentContext) {
                override fun getResources(): Resources = configContext.resources
                override fun createConfigurationContext(overrideConfiguration: Configuration): Context {
                    return baseContext.createConfigurationContext(overrideConfiguration)
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfiguration,
        LocalAppLanguage provides effectiveLanguage
    ) {
        content()
    }
}

@Composable
fun JastipKuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Preserve JastipKu clean white & blue accent system
    content: @Composable () -> Unit,
) {
    val reducedMotion = rememberReducedMotionEnabled()

    ProvideJastipKuLocale {
        val localizedContext = LocalContext.current
        val colorScheme =
            when {
                dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (darkTheme) dynamicDarkColorScheme(localizedContext) else dynamicLightColorScheme(localizedContext)
                }
                darkTheme -> DarkColorScheme
                else -> LightColorScheme
            }

        CompositionLocalProvider(
            LocalJastipKuTokens provides DefaultJastipKuTokens,
            LocalReducedMotionEnabled provides reducedMotion
        ) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = Typography,
                shapes = JastipKuShapes,
                content = content,
            )
        }
    }
}

@Composable
fun JastiPresTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    JastipKuTheme(
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        content = content,
    )
}
