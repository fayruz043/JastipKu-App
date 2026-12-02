package com.jastipresu

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xxhdpi")
class Phase415BHomeAndBottomNavTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeUserRepository : UserRepository {
        private val userFlow = MutableStateFlow<User?>(
            User(
                id = "usr_415b_1",
                fullName = "Fayruz Novarendi",
                major = "Industrial Engineering",
                batch = "Batch 24",
                studentEmail = "fayruz@student.president.ac.id",
                currentMode = UserMode.BUYER,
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
    fun compactPhoneDisplaysEditorialHomeHeaderFiveTabsAndAccessibleTouchTargets() {
        val userRepo = FakeUserRepository()
        val dataRepo = JastipDataRepositoryImpl()
        val homeVm = HomeViewModel(userRepo, dataRepo)
        val exploreVm = ExploreViewModel(dataRepo)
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

        // Large editorial header & utility 48dp targets
        composeTestRule.onNodeWithTag("home_large_brand_title").assertIsDisplayed()
        composeTestRule.onNodeWithText("JastipKu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("top_bar_notifications_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("top_bar_avatar_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("home_mode_segmented_control").assertIsDisplayed()

        // Buyer sections & horizontal recommendations carousel
        composeTestRule.onNodeWithText("Pesanan Aktif").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_recommendations_carousel").assertIsDisplayed()

        // All 5 floating bottom nav tabs visible & >= 48dp touch height without clipping on 360dp phone
        val navRoutes = listOf("home", "explore", "messages", "orders", "profile")
        navRoutes.forEach { route ->
            composeTestRule.onNodeWithTag("nav_item_$route")
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
        }

        // Verify tab titles remain cleanly rendered inside the floating bottom nav bar
        listOf("Home", "Explore", "Messages", "Pesanan", "Profile").forEach { label ->
            composeTestRule.onNode(
                hasAnyAncestor(hasTestTag("floating_bottom_nav_bar")) and hasText(label),
                useUnmergedTree = true
            ).assertIsDisplayed()
        }

        // Verify nav bar sits inside root bounds with no clipping
        val navBarBounds = composeTestRule.onNodeWithTag("floating_bottom_nav_bar")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(navBarBounds.left >= 0f)
        assertTrue(navBarBounds.width > 0f)

        // Verify bottom sections scroll into view cleanly above the floating nav bar
        composeTestRule.onNodeWithTag("home_screen_content")
            .performScrollToNode(hasText("Aktivitas Terakhir"))
        composeTestRule.onNodeWithText("Aktivitas Terakhir").assertIsDisplayed()

        // Toggle to Jastiper mode inside Home works cleanly
        composeTestRule.onNodeWithTag("home_screen_content")
            .performScrollToNode(hasTestTag("home_mode_segmented_control"))
        composeTestRule.onNodeWithText("Jastiper").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Trip Aktif Saya").assertIsDisplayed()
    }
}
