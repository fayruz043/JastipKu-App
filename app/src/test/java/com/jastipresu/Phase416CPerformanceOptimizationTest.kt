package com.jastipresu

import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.performance.FrameTimingMonitor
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase416CPerformanceOptimizationTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeUserRepository(
        initialMode: UserMode = UserMode.BUYER,
        userId: String = "usr_1"
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = userId,
                fullName = "Test Student",
                studentEmail = "student@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH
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
    fun frameTimingMonitor_summarizeBuckets_handlesEmptyHistogram() {
        val summary = FrameTimingMonitor.summarizeBuckets(emptyList(), durationMs = 1_500L)

        assertEquals(0, summary.totalFrames)
        assertEquals(0, summary.slowFrames)
        assertEquals(0, summary.frozenFrames)
        assertEquals(0f, summary.slowFramePercent, 0.001f)
        assertEquals(0f, summary.estimatedAvgFps, 0.001f)
    }

    @Test
    fun frameTimingMonitor_summarizeBuckets_countsSmoothFramesWithoutSlowOrFrozen() {
        val summary = FrameTimingMonitor.summarizeBuckets(
            buckets = listOf(8 to 30, 12 to 20, 16 to 10),
            durationMs = 1_000L
        )

        assertEquals(60, summary.totalFrames)
        assertEquals(0, summary.slowFrames)
        assertEquals(0, summary.frozenFrames)
        assertEquals(0f, summary.slowFramePercent, 0.001f)
        assertEquals(60f, summary.estimatedAvgFps, 0.001f)
    }

    @Test
    fun frameTimingMonitor_summarizeBuckets_detectsSlowAndFrozenFramesAccurately() {
        // 75 smooth (<=16ms), 23 slow (>16ms and <700ms), 2 frozen (>=700ms) -> 25 slow out of 100
        // Also ensure zero/negative bucket counts are ignored.
        val summary = FrameTimingMonitor.summarizeBuckets(
            buckets = listOf(
                10 to 75,
                17 to 15,
                34 to 8,
                700 to 1,
                950 to 1,
                25 to 0,
                100 to -3
            ),
            durationMs = 2_000L
        )

        assertEquals(100, summary.totalFrames)
        assertEquals(25, summary.slowFrames)
        assertEquals(2, summary.frozenFrames)
        assertEquals(25f, summary.slowFramePercent, 0.001f)
        assertEquals(50f, summary.estimatedAvgFps, 0.001f)
    }

    @Test
    fun ordersViewModel_singlePassPartitioning_andModeTogglePreserveAccuracy() = runTest(testDispatcher) {
        val userRepo = FakeUserRepository(initialMode = UserMode.BUYER, userId = "usr_perf")
        val dataRepo = JastipDataRepositoryImpl()

        // Create orders via repository (note: in-memory repository assigns buyerId = "usr_1")
        val activeBuyerOrder = dataRepo.createJastipOrder(
            jastiperId = "jastiper_other_1",
            jastiperName = "Other Jastiper 1",
            tripId = "trip_other_1",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Ramen",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH
        )

        val cancelledBuyerOrder = dataRepo.createJastipOrder(
            jastiperId = "jastiper_other_2",
            jastiperName = "Other Jastiper 2",
            tripId = "trip_other_2",
            destinationId = "spot_living",
            destinationName = "Living Plaza",
            itemName = "Boba",
            quantity = 2,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.NBH
        )

        val jastiperPendingOrder = dataRepo.createJastipOrder(
            jastiperId = "usr_perf",
            jastiperName = "Test Student",
            tripId = "trip_mine_1",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Sushi",
            quantity = 3,
            productPhotoPreset = null,
            notes = "Soy sauce",
            dropOffLocation = DropOffLocation.SBH
        )

        dataRepo.updateOrderStatus(cancelledBuyerOrder.id, OrderStatus.CANCELLED)

        val viewModel = OrdersViewModel(userRepo, dataRepo)
        advanceUntilIdle()

        // Toggle Buyer -> Jastiper and inspect jastiper partitioning for usr_perf
        assertEquals(UserMode.BUYER, viewModel.uiState.value.currentMode)
        userRepo.toggleUserMode()
        advanceUntilIdle()

        val jastiperState = viewModel.uiState.value
        assertEquals(UserMode.JASTIPER, jastiperState.currentMode)
        assertEquals(1, jastiperState.activeJastiperCount)
        assertEquals(0, jastiperState.archivedJastiperCount)
        assertEquals(1, jastiperState.activeJastiperTripGroups.size)
        assertEquals(jastiperPendingOrder.id, jastiperState.activeJastiperTripGroups.first().orders.first().id)

        // Switch user back to buyer mode matching repository's usr_1 orders
        userRepo.userFlow.value = userRepo.userFlow.value?.copy(id = "usr_1", currentMode = UserMode.BUYER)
        advanceUntilIdle()

        val buyerState = viewModel.uiState.value
        val activeIds = buyerState.activeBuyerOrders.map { it.id }
        val archivedIds = buyerState.archivedBuyerOrders.map { it.id }
        assertEquals(UserMode.BUYER, buyerState.currentMode)
        assertTrue("Expected activeBuyerCount >= 1, got ${buyerState.activeBuyerCount}", buyerState.activeBuyerCount >= 1)
        assertTrue("Expected archivedBuyerCount >= 1, got ${buyerState.archivedBuyerCount}", buyerState.archivedBuyerCount >= 1)
        assertTrue(
            "Expected ${activeBuyerOrder.id} in activeIds=$activeIds (cancelled=${cancelledBuyerOrder.id}, archived=$archivedIds)",
            activeBuyerOrder.id in activeIds
        )
        assertTrue(
            "Expected ${cancelledBuyerOrder.id} in archivedIds=$archivedIds",
            cancelledBuyerOrder.id in archivedIds
        )
        assertFalse(cancelledBuyerOrder.id in activeIds)

        // Filter to CANCELLED
        viewModel.onBuyerFilterSelected(BuyerOrderFilter.CANCELLED)
        advanceUntilIdle()
        val filteredState = viewModel.uiState.value
        assertTrue(filteredState.buyerOrders.all { it.status == OrderStatus.CANCELLED || it.status == OrderStatus.REJECTED })
    }
}
