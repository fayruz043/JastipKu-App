package com.jastipresu

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.HomeScreen
import com.jastipresu.ui.MainAppScreen
import com.jastipresu.ui.theme.JastipKuTheme
import com.jastipresu.ui.theme.LocalReducedMotionEnabled
import com.jastipresu.viewmodel.ExploreViewModel
import com.jastipresu.viewmodel.HomeViewModel
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.OrdersViewModel
import com.jastipresu.viewmodel.ProfileViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xxhdpi")
class Phase415FStartupAndAnimationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeUserRepository(
        initialMode: UserMode = UserMode.BUYER
    ) : UserRepository {
        private val userFlow = MutableStateFlow<User?>(
            User(
                id = "usr_415f_1",
                fullName = "Zahara Amalia",
                major = "Informatics",
                batch = "Batch 24",
                studentEmail = "zahara@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH,
            )
        )

        override fun getCurrentUser(): Flow<User?> = userFlow
        override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
        override fun isUserSignedIn(): Boolean = true
        override fun toggleUserMode() {
            val current = userFlow.value ?: return
            userFlow.value = current.copy(
                currentMode = if (current.currentMode == UserMode.BUYER) UserMode.JASTIPER else UserMode.BUYER
            )
        }

        override fun updateDefaultDropOff(location: DropOffLocation) {
            userFlow.value = userFlow.value?.copy(defaultDropOff = location)
        }

        override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = AuthResult.Success
        override fun signOut() {}
    }

    @Test
    fun splashThemeManifestAndDrawablesAreConfiguredForLightAndDarkStartup() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val splashIcon = ContextCompat.getDrawable(context, R.drawable.ic_jastipku_splash)
        assertNotNull("Splash vector drawable must resolve", splashIcon)

        val lightSplashBg = ContextCompat.getColor(context, R.color.jastipku_splash_bg_light)
        val darkSplashBg = ContextCompat.getColor(context, R.color.jastipku_splash_bg_dark)
        assertEquals(0xFFFFFFFF.toInt(), lightSplashBg)
        assertEquals(0xFF070E1A.toInt(), darkSplashBg)

        val activityInfo = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            0
        )
        assertEquals(
            "MainActivity must launch with Theme.JastipKu.Splash",
            R.style.Theme_JastipKu_Splash,
            activityInfo.themeResource
        )

        // Launcher icons must remain untouched
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_background))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_monochrome))
    }

    @Test
    fun mainActivityColdStartResolvesSessionOffMainThreadQuickly() {
        val startMs = SystemClock.elapsedRealtime()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val onCreateToResumeMs = SystemClock.elapsedRealtime() - startMs

        val activity = controller.get()
        val sessionVm = ViewModelProvider(activity)[MainSessionViewModel::class.java]

        // Pump main looper briefly until IO coroutine emits Ready
        val deadline = SystemClock.elapsedRealtime() + 3_000L
        while (sessionVm.startupState.value is StartupAuthState.Loading &&
            SystemClock.elapsedRealtime() < deadline
        ) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }

        val state = sessionVm.startupState.value
        assertTrue("StartupAuthState must transition to Ready cleanly", state is StartupAuthState.Ready)
        assertTrue(
            "MainActivity onCreate/setup stayed non-blocking (${onCreateToResumeMs}ms)",
            onCreateToResumeMs < 5_000L
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun lazyTabProvidersDeferUnusedTabViewModelsUntilNavigatedTo() {
        val userRepo = FakeUserRepository()
        val dataRepo = JastipDataRepositoryImpl()
        val homeVm = HomeViewModel(userRepo, dataRepo)
        val messagesVm = MessagesViewModel(dataRepo, userRepo)

        val exploreInitCount = AtomicInteger(0)
        val ordersInitCount = AtomicInteger(0)
        val profileInitCount = AtomicInteger(0)

        var cachedExploreVm: ExploreViewModel? = null
        var cachedOrdersVm: OrdersViewModel? = null
        var cachedProfileVm: ProfileViewModel? = null

        composeTestRule.setContent {
            JastipKuTheme {
                MainAppScreen(
                    homeViewModel = homeVm,
                    exploreViewModelProvider = {
                        cachedExploreVm ?: ExploreViewModel(dataRepo, userRepo).also {
                            exploreInitCount.incrementAndGet()
                            cachedExploreVm = it
                        }
                    },
                    messagesViewModel = messagesVm,
                    profileViewModelProvider = {
                        cachedProfileVm ?: ProfileViewModel(userRepo).also {
                            profileInitCount.incrementAndGet()
                            cachedProfileVm = it
                        }
                    },
                    ordersViewModelProvider = {
                        cachedOrdersVm ?: OrdersViewModel(userRepo, dataRepo).also {
                            ordersInitCount.incrementAndGet()
                            cachedOrdersVm = it
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Frame 1 on Home must NOT construct Explore, Orders, or Profile ViewModels
        composeTestRule.onNodeWithTag("home_screen_content").assertIsDisplayed()
        assertEquals(0, exploreInitCount.get())
        assertEquals(0, ordersInitCount.get())
        assertEquals(0, profileInitCount.get())

        // Simulate chat typing while on Home/Messages - must not break UI or recreate tabs
        messagesVm.onMessageTextChanged("Titip kopi kenangan ya")
        composeTestRule.waitForIdle()
        assertEquals(0, exploreInitCount.get())
        assertEquals(0, ordersInitCount.get())
        assertEquals(0, profileInitCount.get())

        // Navigate sequentially and verify on-demand creation
        composeTestRule.onNodeWithTag("nav_item_explore").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("explore_screen_content").assertIsDisplayed()
        assertEquals(1, exploreInitCount.get())
        assertEquals(0, ordersInitCount.get())
        assertEquals(0, profileInitCount.get())

        composeTestRule.onNodeWithTag("nav_item_orders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("orders_screen_content").assertIsDisplayed()
        assertEquals(1, ordersInitCount.get())
        assertEquals(0, profileInitCount.get())

        composeTestRule.onNodeWithTag("nav_item_profile").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_screen_content").assertIsDisplayed()
        assertEquals(1, profileInitCount.get())
    }

    @Test
    fun homeBuyerToJastiperModeSwitchRespectsReducedMotionCleanly() {
        val userRepo = FakeUserRepository(initialMode = UserMode.BUYER)
        val dataRepo = JastipDataRepositoryImpl()
        val homeVm = HomeViewModel(userRepo, dataRepo)

        composeTestRule.setContent {
            JastipKuTheme {
                CompositionLocalProvider(LocalReducedMotionEnabled provides true) {
                    HomeScreen(viewModel = homeVm)
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Pesanan Aktif").assertIsDisplayed()
        composeTestRule.onNodeWithText("Jastiper").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Trip Aktif Saya").assertIsDisplayed()
        composeTestRule.onNodeWithText("Buyer").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Pesanan Aktif").assertIsDisplayed()
    }
}
