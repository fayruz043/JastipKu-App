package com.jastipresu

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.JastipKuTypeRoles
import com.jastipresu.viewmodel.WelcomeUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase413ARebrandingTest {

    @Test
    fun appNameIsConsistentlyJastipKu() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("JastipKu", appName)

        val welcomeState = WelcomeUiState()
        assertEquals("JastipKu", welcomeState.appTitle)
    }

    @Test
    fun launcherIconsAndMonochromeDrawablesAreConfigured() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Foreground and background drawables
        val fgDrawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)
        assertNotNull(fgDrawable)

        val bgDrawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)
        assertNotNull(bgDrawable)

        // Monochrome adaptive drawable
        val monoDrawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_monochrome)
        assertNotNull(monoDrawable)

        // Logo image drawable
        val logoDrawable = ContextCompat.getDrawable(context, R.drawable.ic_jastipresu_logo)
        assertNotNull(logoDrawable)

        // Mipmap launcher icons
        val icLauncher = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        assertNotNull(icLauncher)

        val icLauncherRound = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        assertNotNull(icLauncherRound)

        // Application package label
        val packageManager = context.packageManager
        val appInfo = packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        val label = packageManager.getApplicationLabel(appInfo).toString()
        assertEquals("JastipKu", label)
    }

    @Test
    fun bundledTypographyAndDesignTokensAreAvailable() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertNotNull(ResourcesCompat.getFont(context, R.font.inter))
        assertNotNull(ResourcesCompat.getFont(context, R.font.roboto_condensed))
        assertNotNull(ResourcesCompat.getFont(context, R.font.roboto_mono))
        assertNotNull(ResourcesCompat.getFont(context, R.font.source_serif_4))

        assertNotNull(JastipKuFontFamilies.primary)
        assertNotNull(JastipKuFontFamilies.compact)
        assertNotNull(JastipKuFontFamilies.mono)
        assertNotNull(JastipKuFontFamilies.editorial)

        assertNotNull(JastipKuTypeRoles.editorialHeadline)
        assertNotNull(JastipKuTypeRoles.monoTimer)
        assertNotNull(JastipKuTypeRoles.compactBadge)

        assertTrue(JastipKuTokens.Surface.minTouchTarget.value >= 48f)
        assertTrue(JastipKuTokens.Radius.card.value in 16f..22f)
    }
}
