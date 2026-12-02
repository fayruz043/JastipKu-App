package com.jastipresu

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.preferences.AppLanguage
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.data.util.LocaleFormatUtils
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.MainAppScreen
import com.jastipresu.ui.theme.JastipKuTheme
import com.jastipresu.viewmodel.ExploreViewModel
import com.jastipresu.viewmodel.HomeViewModel
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.OrdersViewModel
import com.jastipresu.viewmodel.ProfileViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS-w390dp-h844dp-xxhdpi")
class Phase416AMultilingualTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeMultilingualUserRepository(
        initialMode: UserMode = UserMode.BUYER,
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = "usr_416a",
                fullName = "Nadia Putri",
                major = "Information Systems",
                batch = "Batch 24",
                studentEmail = "nadia.putri@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH,
                defaultJastipFee = "Rp 10.000",
                defaultJastipFeeAmount = 10_000L,
                completedOrders = 12,
                completedTrips = 4,
                rating = 4.9f,
            )
        )
        var signedOutCount = 0

        override fun getCurrentUser(): Flow<User?> = userFlow
        override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
        override fun isUserSignedIn(): Boolean = true

        override fun toggleUserMode() {
            val cur = userFlow.value ?: return
            userFlow.value = cur.copy(
                currentMode = if (cur.currentMode == UserMode.BUYER) UserMode.JASTIPER else UserMode.BUYER
            )
        }

        override fun updateDefaultDropOff(location: DropOffLocation) {
            userFlow.value = userFlow.value?.copy(defaultDropOff = location)
        }

        override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = AuthResult.Success
        override fun signOut() {
            signedOutCount += 1
        }
    }

    private fun clearLocaleState(context: Context) {
        context.getSharedPreferences("jastipku_locale_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                LocaleList.getEmptyLocaleList()
        }
        AppLocaleManager.resetForTesting(AppLanguage.DEFAULT)
    }

    @Before
    fun setUp() {
        clearLocaleState(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        clearLocaleState(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun coldStartOnEnglishDeviceDefaultsToIndonesianAndAllFourResourcesResolve() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val synced = AppLocaleManager.syncFromSystem(context)
        assertEquals(AppLanguage.INDONESIAN, synced)

        val expectations = mapOf(
            AppLanguage.INDONESIAN to Triple("Pesanan", "Profil", "Pesanan Aktif"),
            AppLanguage.ENGLISH to Triple("Orders", "Profile", "Active Orders"),
            AppLanguage.CHINESE_SIMPLIFIED to Triple("订单", "个人中心", "进行中订单"),
            AppLanguage.JAPANESE to Triple("注文", "プロフィール", "進行中の注文"),
        )

        expectations.forEach { (language, expectedTriple) ->
            val localized = AppLocaleManager.createLocalizedConfigurationContext(context, language)
            assertEquals(expectedTriple.first, localized.getString(R.string.nav_orders))
            assertEquals(expectedTriple.second, localized.getString(R.string.profile_title))
            assertEquals(expectedTriple.third, localized.getString(R.string.home_active_orders_title))
            assertTrue(localized.getString(R.string.address_section_title).isNotBlank())
            assertTrue(localized.getString(R.string.profile_language_title).isNotBlank())
        }
    }

    @Test
    fun switchingLanguageInProfileImmediatelyUpdatesNavHomeAndProfileWithoutLogoutOrOrderLoss() {
        val userRepo = FakeMultilingualUserRepository(initialMode = UserMode.BUYER)
        val dataRepo = JastipDataRepositoryImpl()
        val homeVm = HomeViewModel(userRepo, dataRepo)
        val exploreVm = ExploreViewModel(dataRepo, userRepo)
        val messagesVm = MessagesViewModel(dataRepo)
        val profileVm = ProfileViewModel(userRepo)
        val ordersVm = OrdersViewModel(userRepo, dataRepo)

        composeTestRule.setContent {
            JastipKuTheme {
                MainAppScreen(
                    homeViewModel = homeVm,
                    exploreViewModel = exploreVm,
                    messagesViewModel = messagesVm,
                    profileViewModel = profileVm,
                    ordersViewModel = ordersVm,
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default Indonesian state
        composeTestRule.onNodeWithText("Pesanan Aktif").assertIsDisplayed()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("floating_bottom_nav_bar")) and hasText("Pesanan"),
            useUnmergedTree = true
        ).assertIsDisplayed()

        // Navigate to Profile & open Bahasa Aplikasi picker
        composeTestRule.onNodeWithTag("nav_item_profile").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_large_title").assertTextContains("Profil")

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_sign_out_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_language_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_picker_dialog").assertIsDisplayed()

        // Switch to English -> immediate UI update across Profile & Bottom Navigation
        composeTestRule.onNodeWithTag("language_option_en").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_large_title"))
        composeTestRule.onNodeWithTag("profile_large_title").assertTextContains("Profile")
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("floating_bottom_nav_bar")) and hasText("Orders"),
            useUnmergedTree = true
        ).assertIsDisplayed()

        // Navigate back to Home -> English UI reflected & existing active order / session preserved
        composeTestRule.onNodeWithTag("nav_item_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Active Orders").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nadia", substring = true).assertIsDisplayed()
        assertEquals(0, userRepo.signedOutCount)
        assertTrue(userRepo.isUserSignedIn())
        assertTrue(homeVm.uiState.value.allOrders.isNotEmpty())

        // Switch to Simplified Chinese from Profile
        composeTestRule.onNodeWithTag("nav_item_profile").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_sign_out_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_language_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_option_zh_CN").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_large_title"))
        composeTestRule.onNodeWithTag("profile_large_title").assertTextContains("个人中心")
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("floating_bottom_nav_bar")) and hasText("订单"),
            useUnmergedTree = true
        ).assertIsDisplayed()

        // Switch to Japanese from Profile
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_sign_out_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_language_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_option_ja").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_large_title"))
        composeTestRule.onNodeWithTag("profile_large_title").assertTextContains("プロフィール")
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("floating_bottom_nav_bar")) and hasText("注文"),
            useUnmergedTree = true
        ).assertIsDisplayed()

        // And switch cleanly back to Indonesian
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_sign_out_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_language_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_option_id").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_large_title"))
        composeTestRule.onNodeWithTag("profile_large_title").assertTextContains("Profil")
    }

    @Test
    fun languageSelectionPersistsAcrossSimulatedAppRestartOnApi33PlusAndKeepsComponentActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLocaleManager.setAppLanguage(context, AppLanguage.JAPANESE)
        assertEquals(AppLanguage.JAPANESE, AppLocaleManager.currentLanguage.value)

        // Simulate process death & fresh restart
        AppLocaleManager.resetForTesting(AppLanguage.INDONESIAN)
        val restored = AppLocaleManager.syncFromSystem(context)
        assertEquals(AppLanguage.JAPANESE, restored)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(activity is ComponentActivity)
        assertFalse(activity.javaClass.superclass?.name?.contains("AppCompatActivity") == true)
        assertEquals(AppLanguage.JAPANESE, AppLocaleManager.currentLanguage.value)
        controller.pause().stop().destroy()
    }

    @Test
    @Config(sdk = [31], qualifiers = "en-rUS-w390dp-h844dp-xxhdpi")
    fun legacyApi31PersistsLanguageInSingleSharedPreferencesStoreAndAppliesInAttachBaseContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLocaleManager.setAppLanguage(context, AppLanguage.CHINESE_SIMPLIFIED, recreateIfLegacy = false)
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLocaleManager.getPersistedLanguage(context))

        // Simulate cold restart calling attachBaseContext
        AppLocaleManager.resetForTesting(AppLanguage.INDONESIAN)
        val wrapped = AppLocaleManager.wrapAttachBaseContext(context)
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLocaleManager.currentLanguage.value)
        assertEquals("订单", wrapped.getString(R.string.nav_orders))
        assertEquals("个人中心", wrapped.getString(R.string.profile_title))
        assertEquals("我的", wrapped.getString(R.string.nav_profile))
    }

    @Test
    fun localeFormattingKeepsIdrCurrencyAcrossAllSupportedLocales() {
        val idLocale = AppLanguage.INDONESIAN.toFormattingLocale()
        val enLocale = AppLanguage.ENGLISH.toFormattingLocale()
        val zhLocale = AppLanguage.CHINESE_SIMPLIFIED.toFormattingLocale()
        val jaLocale = AppLanguage.JAPANESE.toFormattingLocale()

        val idFee = AccountMediaUtils.formatRupiah(12_500L, locale = idLocale)
        val enFee = AccountMediaUtils.formatRupiah(12_500L, locale = enLocale)
        val zhFee = AccountMediaUtils.formatRupiah(12_500L, locale = zhLocale)
        val jaFee = AccountMediaUtils.formatRupiah(12_500L, locale = jaLocale)

        assertEquals("Rp 12.500", idFee)
        assertEquals("Rp 12,500", enFee)
        assertEquals("Rp 12,500", zhFee)
        assertEquals("Rp 12,500", jaFee)

        listOf(idFee, enFee, zhFee, jaFee).forEach { formatted ->
            assertTrue(formatted.startsWith("Rp "))
            assertFalse(formatted.contains("$"))
            assertFalse(formatted.contains("¥"))
            assertEquals(12_500L, AccountMediaUtils.parseRupiahAmount(formatted))
        }

        assertEquals("5,0", LocaleFormatUtils.formatDecimal(5.0f, 1, idLocale))
        assertEquals("5.0", LocaleFormatUtils.formatDecimal(5.0f, 1, enLocale))
        assertEquals("1.250", LocaleFormatUtils.formatInteger(1250, idLocale))
        assertEquals("1,250", LocaleFormatUtils.formatInteger(1250, enLocale))

        val sampleDate = Date(1_735_689_600_000L)
        listOf(idLocale, enLocale, zhLocale, jaLocale).forEach { locale ->
            assertTrue(LocaleFormatUtils.formatDateTime(sampleDate, locale).isNotBlank())
        }
    }
}
