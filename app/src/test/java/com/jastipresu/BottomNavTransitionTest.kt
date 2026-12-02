package com.jastipresu

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.MainAppScreen
import com.jastipresu.ui.theme.JastiPresTheme
import com.jastipresu.viewmodel.ExploreViewModel
import com.jastipresu.viewmodel.HomeViewModel
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.OrdersViewModel
import com.jastipresu.viewmodel.ProfileViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class BottomNavTransitionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeUserRepository : UserRepository {
        private val userFlow = MutableStateFlow<User?>(
            User(
                id = "usr_test_1",
                fullName = "Zahara Amalia",
                major = "Information Systems",
                batch = "Batch 24",
                studentEmail = "zahara@student.president.ac.id",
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
    fun repeatedTabNavigationKeepsSingleBackgroundStationaryNavBarAndPreservesState() {
        val userRepo = FakeUserRepository()
        val dataRepo = JastipDataRepositoryImpl()
        val homeVm = HomeViewModel(userRepo, dataRepo)
        val exploreVm = ExploreViewModel(dataRepo)
        val messagesVm = MessagesViewModel(dataRepo)
        val profileVm = ProfileViewModel(userRepo)
        val ordersVm = OrdersViewModel(userRepo, dataRepo)

        composeTestRule.setContent {
            JastiPresTheme {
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

        // 1. Initial Home destination: single persistent GlassBackground and stationary FloatingBottomNavBar
        composeTestRule.onNodeWithTag("home_screen_content").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("glass_background_layer").assertCountEquals(1)
        val initialNavBarBounds = composeTestRule.onNodeWithTag("floating_bottom_nav_bar")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot

        // 2. Home -> Explore
        composeTestRule.onNodeWithTag("nav_item_explore").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("explore_screen_content").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("glass_background_layer").assertCountEquals(1)
        assertEquals(
            initialNavBarBounds,
            composeTestRule.onNodeWithTag("floating_bottom_nav_bar").fetchSemanticsNode().boundsInRoot
        )
        exploreVm.onSearchQueryChanged("AEON")
        exploreVm.onFilterSelected("Aktif Sekarang")
        composeTestRule.waitForIdle()

        // 3. Explore -> Messages
        composeTestRule.onNodeWithTag("nav_item_messages").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("messages_conversation_list").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("glass_background_layer").assertCountEquals(1)
        assertEquals(
            initialNavBarBounds,
            composeTestRule.onNodeWithTag("floating_bottom_nav_bar").fetchSemanticsNode().boundsInRoot
        )
        composeTestRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("messages_search_bar"))
        ).performTextInput("Zahara")
        composeTestRule.waitForIdle()

        // 4. Messages -> Orders (List Pesanan)
        composeTestRule.onNodeWithTag("nav_item_orders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("orders_screen_content").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("glass_background_layer").assertCountEquals(1)
        assertEquals(
            initialNavBarBounds,
            composeTestRule.onNodeWithTag("floating_bottom_nav_bar").fetchSemanticsNode().boundsInRoot
        )

        // 5. Orders -> Profile
        composeTestRule.onNodeWithTag("nav_item_profile").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_screen_content").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("glass_background_layer").assertCountEquals(1)
        assertEquals(
            initialNavBarBounds,
            composeTestRule.onNodeWithTag("floating_bottom_nav_bar").fetchSemanticsNode().boundsInRoot
        )

        // 6. Profile -> Home -> Explore -> Messages -> Orders (repeated cycle & state restoration check)
        composeTestRule.onNodeWithTag("nav_item_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_screen_content").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("glass_background_layer").assertCountEquals(1)

        composeTestRule.onNodeWithTag("nav_item_explore").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("explore_screen_content").assertIsDisplayed()
        assertEquals("AEON", exploreVm.uiState.value.searchQuery)
        assertEquals("Aktif Sekarang", exploreVm.uiState.value.selectedFilter)

        composeTestRule.onNodeWithTag("nav_item_messages").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("messages_conversation_list").assertIsDisplayed()
        composeTestRule.onNodeWithText("Zahara").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_item_orders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("orders_screen_content").assertIsDisplayed()

        composeTestRule.onAllNodesWithTag("glass_background_layer").assertCountEquals(1)
        assertTrue(
            composeTestRule.onAllNodesWithTag("glass_background_layer").fetchSemanticsNodes().size == 1
        )
    }
}
