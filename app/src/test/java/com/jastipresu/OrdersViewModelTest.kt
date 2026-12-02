package com.jastipresu

import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.viewmodel.BuyerOrderFilter
import com.jastipresu.viewmodel.OrdersViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OrdersViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class TestUserRepository(
        initialMode: UserMode = UserMode.BUYER,
        val userId: String = "usr_1"
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = userId,
                fullName = "Fayruz Novarendi",
                studentEmail = "fayruz@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH
            )
        )

        override fun getCurrentUser(): Flow<User?> = userFlow
        override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
        override fun isUserSignedIn(): Boolean = true
        override fun toggleUserMode() {
            val cur = userFlow.value ?: return
            userFlow.value = cur.copy(currentMode = if (cur.currentMode == UserMode.BUYER) UserMode.JASTIPER else UserMode.BUYER)
        }
        override fun updateDefaultDropOff(location: DropOffLocation) {
            userFlow.value = userFlow.value?.copy(defaultDropOff = location)
        }
        override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = AuthResult.Success
        override fun signOut() {}
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun buyerModeFiltersOrdersCorrectlyByStatus() = runTest(testDispatcher) {
        val userRepo = TestUserRepository(initialMode = UserMode.BUYER, userId = "usr_1")
        val dataRepo = JastipDataRepositoryImpl()
        val viewModel = OrdersViewModel(userRepo, dataRepo)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(UserMode.BUYER, state.currentMode)
        assertFalse("Buyer orders should not be empty", state.buyerOrders.isEmpty())
        assertTrue("All buyer orders belong to usr_1", state.buyerOrders.all { it.buyerId == "usr_1" })

        // Test filter by COMPLETED
        viewModel.onBuyerFilterSelected(BuyerOrderFilter.COMPLETED)
        advanceUntilIdle()
        val completedState = viewModel.uiState.value
        assertEquals(BuyerOrderFilter.COMPLETED, completedState.selectedBuyerFilter)
        assertTrue(completedState.buyerOrders.all { it.status == OrderStatus.COMPLETED })

        // Test filter by SHOPPING
        viewModel.onBuyerFilterSelected(BuyerOrderFilter.SHOPPING)
        advanceUntilIdle()
        val shoppingState = viewModel.uiState.value
        assertTrue(shoppingState.buyerOrders.all { it.status == OrderStatus.SHOPPING })
    }

    @Test
    fun jastiperModeGroupsOrdersByTripIdAndDoesNotMergeDifferentTripsAtSameDestination() = runTest(testDispatcher) {
        val userRepo = TestUserRepository(initialMode = UserMode.JASTIPER, userId = "usr_jastiper_test")
        val dataRepo = JastipDataRepositoryImpl()

        // Create two distinct trips to the SAME destination ("AEON Mall Deltamas")
        // and orders for each trip
        val order1 = JastipOrder(
            id = "ORD-001",
            buyerId = "buyer_a",
            buyerName = "Buyer A",
            jastiperId = "usr_jastiper_test",
            jastiperName = "Jastiper Test",
            tripId = "trip_aeon_morning",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas",
            itemName = "Matcha Latte",
            quantity = 2,
            status = OrderStatus.PENDING
        )
        val order2 = JastipOrder(
            id = "ORD-002",
            buyerId = "buyer_b",
            buyerName = "Buyer B",
            jastiperId = "usr_jastiper_test",
            jastiperName = "Jastiper Test",
            tripId = "trip_aeon_evening", // Different trip!
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas", // Same destination!
            itemName = "Croissant",
            quantity = 1,
            status = OrderStatus.ACCEPTED
        )

        // Inject orders into repo
        val repoImpl = dataRepo as JastipDataRepositoryImpl
        // create new ViewModel with data
        dataRepo.createJastipOrder(
            jastiperId = "usr_jastiper_test",
            jastiperName = "Jastiper Test",
            tripId = "trip_aeon_morning",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas",
            itemName = "Matcha Latte",
            quantity = 2,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH
        )

        dataRepo.createJastipOrder(
            jastiperId = "usr_jastiper_test",
            jastiperName = "Jastiper Test",
            tripId = "trip_aeon_evening",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas",
            itemName = "Croissant",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.NBH
        )

        val viewModel = OrdersViewModel(userRepo, dataRepo)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(UserMode.JASTIPER, state.currentMode)

        val tripGroups = state.jastiperTripGroups
        // Verify that trip_aeon_morning and trip_aeon_evening are separate groups!
        val tripIds = tripGroups.map { it.tripId }
        assertTrue("Morning trip should exist as a distinct group", tripIds.contains("trip_aeon_morning"))
        assertTrue("Evening trip should exist as a distinct group", tripIds.contains("trip_aeon_evening"))
        assertEquals("Different trips to AEON Mall Deltamas must NOT be merged together", 2, tripGroups.size)
    }

    @Test
    fun jastiperCanUpdateOrderStatusAndConfirmPrice() = runTest(testDispatcher) {
        val userRepo = TestUserRepository(initialMode = UserMode.JASTIPER, userId = "usr_jastiper_test")
        val dataRepo = JastipDataRepositoryImpl()

        val order = dataRepo.createJastipOrder(
            jastiperId = "usr_jastiper_test",
            jastiperName = "Jastiper Test",
            tripId = "trip_test_1",
            destinationId = "spot_test",
            destinationName = "Living Plaza",
            itemName = "Chatime Milk Tea",
            quantity = 2,
            productPhotoPreset = null,
            notes = "Normal ice",
            dropOffLocation = DropOffLocation.SBH
        )

        val viewModel = OrdersViewModel(userRepo, dataRepo)
        advanceUntilIdle()

        // 1. Advance status: PENDING -> ACCEPTED
        viewModel.updateOrderStatus(order.id, OrderStatus.ACCEPTED)
        advanceUntilIdle()
        assertEquals(OrderStatus.ACCEPTED, dataRepo.getOrderById(order.id)?.status)

        // 2. Advance status: ACCEPTED -> SHOPPING
        viewModel.updateOrderStatus(order.id, OrderStatus.SHOPPING)
        advanceUntilIdle()
        assertEquals(OrderStatus.SHOPPING, dataRepo.getOrderById(order.id)?.status)

        // 3. Confirm price
        viewModel.confirmOrderPrice(
            orderId = order.id,
            actualPriceText = "Rp 28.000",
            productSubtotalText = "Rp 56.000",
            totalPriceText = "Rp 61.000"
        )
        advanceUntilIdle()

        val updatedOrder = dataRepo.getOrderById(order.id)
        assertNotNull(updatedOrder)
        assertEquals("Rp 28.000", updatedOrder?.actualProductPrice)
        assertEquals("Rp 56.000", updatedOrder?.productSubtotal)
        assertEquals("Rp 61.000", updatedOrder?.totalPrice)
        assertTrue(updatedOrder?.isPriceConfirmedByJastiper == true)
    }

    @Test
    fun buyerCanCancelPendingOrder() = runTest(testDispatcher) {
        val userRepo = TestUserRepository(initialMode = UserMode.BUYER, userId = "usr_1")
        val dataRepo = JastipDataRepositoryImpl()

        val order = dataRepo.createJastipOrder(
            jastiperId = "usr_jastiper_test",
            jastiperName = "Jastiper Test",
            tripId = "trip_test_cancel",
            destinationId = "spot_test",
            destinationName = "Living Plaza",
            itemName = "Donut",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH
        )

        val viewModel = OrdersViewModel(userRepo, dataRepo)
        advanceUntilIdle()

        viewModel.cancelOrder(order.id)
        advanceUntilIdle()

        val updated = dataRepo.getOrderById(order.id)
        assertEquals(OrderStatus.CANCELLED, updated?.status)
    }
}
