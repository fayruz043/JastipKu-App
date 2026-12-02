package com.jastipresu

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.ExploreScreen
import com.jastipresu.ui.OrdersScreen
import com.jastipresu.ui.theme.JastipKuTheme
import com.jastipresu.viewmodel.ExploreViewModel
import com.jastipresu.viewmodel.OrdersViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xxhdpi")
class Phase415CExploreAndOrdersTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeUserRepository(
        initialMode: UserMode = UserMode.BUYER,
        userId: String = "usr_415c_1",
    ) : UserRepository {
        private val userFlow = MutableStateFlow<User?>(
            User(
                id = userId,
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
    fun exploreScreenDisplaysEditorialHeaderRadarFiltersAndTripDetailsOnCompactPhone() {
        val userRepo = FakeUserRepository(initialMode = UserMode.BUYER)
        val dataRepo = JastipDataRepositoryImpl()
        dataRepo.createTrip(
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Cikarang",
            departureEstimate = "15:00 WIB",
            returnEstimate = "17:30 WIB",
            maxOrders = 5,
            jastipFee = "Rp 6.000",
            notes = "Makanan & skincare siap dititip",
            enableLocationSharing = true
        )

        val exploreVm = ExploreViewModel(dataRepo, userRepo)

        composeTestRule.setContent {
            JastipKuTheme {
                ExploreScreen(
                    viewModel = exploreVm,
                    showBackground = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("explore_large_title").assertIsDisplayed()
        composeTestRule.onNodeWithText("Explore").assertIsDisplayed()
        composeTestRule.onNodeWithTag("explore_search_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("explore_filter_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("filter_chip_Semua").assertIsDisplayed()
        composeTestRule.onNodeWithTag("explore_delivery_radar_card").assertIsDisplayed()

        // Scroll to active trip card and verify destination, fee, slot, and actions
        composeTestRule.onNodeWithTag("explore_screen_content")
            .performScrollToNode(hasTestTag("jastiper_card_jas_user_1"))
        composeTestRule.onNodeWithTag("jastiper_card_jas_user_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tujuan: AEON Mall Cikarang").assertIsDisplayed()
        composeTestRule.onNodeWithText("Jasa Rp 6.000").assertIsDisplayed()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("jastiper_card_jas_user_1")) and hasText("Titip Beli")
        )
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(44.dp)

        // Verify search query filtering works
        composeTestRule.onNodeWithTag("explore_screen_content")
            .performScrollToNode(hasTestTag("explore_search_bar"))
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("explore_search_bar")) and hasSetTextAction()
        ).performTextInput("NotFoundDestinationXYZ")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("explore_screen_content")
            .performScrollToNode(hasTestTag("empty_active_jastipers_card"))
        composeTestRule.onNodeWithTag("empty_active_jastipers_card").assertIsDisplayed()
    }

    @Test
    fun ordersScreenPreservesTripIdGroupingAndAccessibleActionsOnCompactPhone() {
        val jastiperId = "usr_jastiper_415c"
        val userRepo = FakeUserRepository(initialMode = UserMode.JASTIPER, userId = jastiperId)
        val dataRepo = JastipDataRepositoryImpl()

        val orderTripA = dataRepo.createJastipOrder(
            jastiperId = jastiperId,
            jastiperName = "Zahara Amalia",
            tripId = "trip_aeon_alpha",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Matcha Latte",
            quantity = 2,
            productPhotoPreset = null,
            notes = "Less sugar",
            dropOffLocation = DropOffLocation.SBH,
            jastipFee = "Rp 5.000"
        )
        dataRepo.updateOrderStatus(orderTripA.id, OrderStatus.ACCEPTED)
        dataRepo.updateOrderStatus(orderTripA.id, OrderStatus.SHOPPING)
        dataRepo.updateOrderStatus(orderTripA.id, OrderStatus.READY)

        val orderTripB = dataRepo.createJastipOrder(
            jastiperId = jastiperId,
            jastiperName = "Zahara Amalia",
            tripId = "trip_lippomall_beta",
            destinationId = "spot_lippo",
            destinationName = "Lippo Mall Cikarang",
            itemName = "Roti O",
            quantity = 3,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.NBH,
            jastipFee = "Rp 7.000"
        )

        val ordersVm = OrdersViewModel(userRepo, dataRepo)

        composeTestRule.setContent {
            JastipKuTheme {
                OrdersScreen(ordersViewModel = ordersVm)
            }
        }
        composeTestRule.waitForIdle()

        // Large title & segmented tabs
        composeTestRule.onNodeWithTag("orders_large_title").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pesanan").assertIsDisplayed()
        composeTestRule.onNodeWithTag("orders_section_tabs").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aktif (2)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Riwayat Pesanan (0)").assertIsDisplayed()

        // Strictly separate tripId cards
        composeTestRule.onNodeWithTag("trip_group_card_trip_aeon_alpha").assertIsDisplayed()
        composeTestRule.onNodeWithTag("jastiper_active_list")
            .performScrollToNode(hasTestTag("trip_group_card_trip_lippomall_beta"))
        composeTestRule.onNodeWithTag("trip_group_card_trip_lippomall_beta").assertIsDisplayed()

        // Verify handover button has accessible touch height on 360dp phone
        composeTestRule.onNodeWithTag("jastiper_active_list")
            .performScrollToNode(hasTestTag("trip_group_card_trip_aeon_alpha"))
        composeTestRule.onNodeWithTag("jastiper_handover_button_${orderTripA.id}")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(44.dp)
    }

    @Test
    fun ordersScreenBuyerFiltersAndOrderCardRenderOnCompactPhone() {
        val userRepo = FakeUserRepository(initialMode = UserMode.BUYER, userId = "usr_1")
        val dataRepo = JastipDataRepositoryImpl()

        val buyerOrder = dataRepo.createJastipOrder(
            jastiperId = "usr_4",
            jastiperName = "Zahara Amalia",
            tripId = "trip_buyer_415c",
            destinationId = "spot_lippo",
            destinationName = "Lippo Mall Cikarang",
            itemName = "Roti O",
            quantity = 3,
            productPhotoPreset = null,
            notes = "Hangat ya",
            dropOffLocation = DropOffLocation.NBH,
            jastipFee = "Rp 7.000"
        )

        val ordersVm = OrdersViewModel(userRepo, dataRepo)

        composeTestRule.setContent {
            JastipKuTheme {
                OrdersScreen(ordersViewModel = ordersVm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("orders_large_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("orders_buyer_mode").assertIsDisplayed()
        composeTestRule.onNodeWithTag("orders_filter_chip_all").assertIsDisplayed()
        composeTestRule.onNodeWithTag("orders_filter_chip_pending").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("order_card_${buyerOrder.id}").assertIsDisplayed()
    }
}
