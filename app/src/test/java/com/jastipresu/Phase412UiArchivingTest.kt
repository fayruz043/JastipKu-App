package com.jastipresu

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.OrdersScreen
import com.jastipresu.ui.ProfileScreen
import com.jastipresu.ui.theme.JastiPresTheme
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
class Phase412UiArchivingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeUiUserRepository(
        initialMode: UserMode = UserMode.BUYER,
        val userId: String = "usr_1"
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = userId,
                fullName = "Fayruz Novarendi",
                studentEmail = "fayruz@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH,
                defaultJastipFee = "Rp 5.000",
                defaultJastipFeeAmount = 5000L
            )
        )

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
        override fun signOut() {}

        override suspend fun updateDefaultJastipFee(amountIdr: Long): Result<String> {
            val formatted = AccountMediaUtils.formatRupiah(amountIdr)
            userFlow.value = userFlow.value?.copy(
                defaultJastipFee = formatted,
                defaultJastipFeeAmount = amountIdr
            )
            return Result.success(formatted)
        }
    }

    @Test
    fun jastiperHandoverConfirmationMovesOrderToHistoryInOrdersScreen() {
        val userRepo = FakeUiUserRepository(initialMode = UserMode.JASTIPER, userId = "usr_jastiper_ui")
        val dataRepo = JastipDataRepositoryImpl()
        val order = dataRepo.createJastipOrder(
            jastiperId = "usr_jastiper_ui",
            jastiperName = "Fayruz",
            tripId = "trip_ui_handover",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Takoyaki Box",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH
        )
        dataRepo.updateOrderStatus(order.id, OrderStatus.ACCEPTED)
        dataRepo.updateOrderStatus(order.id, OrderStatus.SHOPPING)
        dataRepo.updateOrderStatus(order.id, OrderStatus.READY)

        val ordersVm = OrdersViewModel(userRepo, dataRepo)

        composeTestRule.setContent {
            JastiPresTheme {
                OrdersScreen(ordersViewModel = ordersVm)
            }
        }
        composeTestRule.waitForIdle()

        // Tap "Barang Sudah Diberikan" on READY order
        composeTestRule.onNodeWithTag("jastiper_handover_button_${order.id}").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Confirm dialog appears and confirms handover
        composeTestRule.onNodeWithText("Konfirmasi Barang Sudah Diberikan?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dialog_confirm_jastiper_handover_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(OrderStatus.COMPLETED, dataRepo.getOrderById(order.id)?.status)
        assertTrue(dataRepo.getOrderById(order.id)?.handoverConfirmedByJastiper == true)

        // Switch to Riwayat Pesanan tab and verify the order appears in Jastiper history
        composeTestRule.onNodeWithText("Riwayat Pesanan (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("jastiper_history_card_${order.id}").assertIsDisplayed()
    }

    @Test
    fun buyerReceiptConfirmationArchivesCompletedOrderToHistory() {
        val userRepo = FakeUiUserRepository(initialMode = UserMode.BUYER, userId = "usr_1")
        val dataRepo = JastipDataRepositoryImpl()
        val ordersVm = OrdersViewModel(userRepo, dataRepo)

        // Create and advance a fresh order via Jastiper handover so it sits in COMPLETED unarchived
        val order = dataRepo.createJastipOrder(
            jastiperId = "usr_4",
            jastiperName = "Zahara Amalia",
            tripId = "trip_ui_buyer_rec",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Gyoza Set",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH
        )
        dataRepo.updateOrderStatus(order.id, OrderStatus.ACCEPTED)
        dataRepo.updateOrderStatus(order.id, OrderStatus.SHOPPING)
        dataRepo.updateOrderStatus(order.id, OrderStatus.READY)

        composeTestRule.setContent {
            JastiPresTheme {
                OrdersScreen(ordersViewModel = ordersVm)
            }
        }
        composeTestRule.waitForIdle()

        // Complete handover so Buyer sees "Barang Diterima"
        ordersVm.confirmJastiperHandover(order.id)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("buyer_confirm_received_button_${order.id}").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Konfirmasi Barang Diterima?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dialog_confirm_buyer_received_button").performClick()
        composeTestRule.waitForIdle()

        val archived = dataRepo.getOrderById(order.id)
        assertTrue(archived?.effectiveIsArchived == true)
        assertEquals("usr_1", archived?.receivedConfirmedBy)
    }

    @Test
    fun profileScreenValidatesAndSavesJastipFeeSettings() {
        val userRepo = FakeUiUserRepository(initialMode = UserMode.JASTIPER)
        val profileVm = ProfileViewModel(userRepo)

        composeTestRule.setContent {
            JastiPresTheme {
                ProfileScreen(viewModel = profileVm, showBackground = false)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_edit_photo_pill_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_avatar_edit_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("jastiper_fee_settings_card"))
        composeTestRule.onNodeWithTag("jastiper_fee_settings_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("jastiper_qris_settings_card"))
        composeTestRule.onNodeWithTag("jastiper_qris_settings_card").assertIsDisplayed()

        // Invalid over-ceiling fee disables save button
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("jastiper_fee_settings_card"))
        composeTestRule.onNodeWithTag("jastip_fee_input").performTextReplacement("600000")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_jastip_fee_button").assertIsNotEnabled()

        // Valid fee enables save button and updates repository
        composeTestRule.onNodeWithTag("jastip_fee_input").performTextReplacement("15000")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_jastip_fee_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(15000L, userRepo.userFlow.value?.defaultJastipFeeAmount)
    }
}
