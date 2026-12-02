package com.jastipresu

import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.viewmodel.OrdersViewModel
import com.jastipresu.viewmodel.ProfileViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase412AccountAndArchivingTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeAccountUserRepository(
        initialMode: UserMode = UserMode.BUYER,
        val userId: String = "usr_1",
        initialFeeAmount: Long = 5000L
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = userId,
                fullName = "Fayruz Novarendi",
                studentEmail = "fayruz@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH,
                defaultJastipFee = AccountMediaUtils.formatRupiah(initialFeeAmount),
                defaultJastipFeeAmount = initialFeeAmount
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

        override suspend fun uploadProfilePhoto(imageBytes: ByteArray): Result<String> {
            val url = "https://firebasestorage.googleapis.com/v0/b/test/o/avatar.jpg"
            userFlow.value = userFlow.value?.copy(photoUrl = url)
            return Result.success(url)
        }

        override suspend fun deleteProfilePhoto(): Result<Unit> {
            userFlow.value = userFlow.value?.copy(photoUrl = null)
            return Result.success(Unit)
        }

        override suspend fun uploadQrisImage(imageBytes: ByteArray): Result<String> {
            val url = "https://firebasestorage.googleapis.com/v0/b/test/o/qris.jpg"
            userFlow.value = userFlow.value?.copy(qrisImageUrl = url, hasQris = true)
            return Result.success(url)
        }

        override suspend fun deleteQrisImage(): Result<Unit> {
            userFlow.value = userFlow.value?.copy(qrisImageUrl = null, hasQris = false)
            return Result.success(Unit)
        }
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
    fun accountMediaUtilsValidatesFeesAndImagesCorrectly() {
        // Fee validation
        assertEquals(0L, AccountMediaUtils.validateJastipFeeInput("0").getOrNull())
        assertEquals(15000L, AccountMediaUtils.validateJastipFeeInput("15000").getOrNull())
        assertEquals(500_000L, AccountMediaUtils.validateJastipFeeInput("500000").getOrNull())
        assertTrue(AccountMediaUtils.validateJastipFeeInput("").isFailure)
        assertTrue(AccountMediaUtils.validateJastipFeeInput("-1000").isFailure)
        assertTrue(AccountMediaUtils.validateJastipFeeInput("500001").isFailure)
        assertTrue(AccountMediaUtils.validateJastipFeeInput("abc").isFailure)

        // Formatting & parsing
        val formatted = AccountMediaUtils.formatRupiah(12500L)
        assertTrue(formatted.startsWith("Rp "))
        assertEquals(12500L, AccountMediaUtils.parseRupiahAmount(formatted))

        // MIME type & size validation
        assertTrue(AccountMediaUtils.validateImageMimeType("image/jpeg"))
        assertTrue(AccountMediaUtils.validateImageMimeType("image/png"))
        assertTrue(AccountMediaUtils.validateImageMimeType("image/webp"))
        assertFalse(AccountMediaUtils.validateImageMimeType("application/pdf"))
        assertFalse(AccountMediaUtils.validateImageMimeType(null))
        assertTrue(AccountMediaUtils.validateImageSize(1024L, 2048L))
        assertFalse(AccountMediaUtils.validateImageSize(0L, 2048L))
        assertFalse(AccountMediaUtils.validateImageSize(3000L, 2048L))
    }

    @Test
    fun jastiperHandoverAndBuyerReceiptArchiveOrderWithoutDoubleConfirmation() = runTest(testDispatcher) {
        val jastiperRepo = FakeAccountUserRepository(initialMode = UserMode.JASTIPER, userId = "usr_jastiper_412")
        val buyerRepo = FakeAccountUserRepository(initialMode = UserMode.BUYER, userId = "usr_1")
        val dataRepo = JastipDataRepositoryImpl()

        val order = dataRepo.createJastipOrder(
            jastiperId = "usr_jastiper_412",
            jastiperName = "Nabila Maharani",
            tripId = "trip_412_aeon",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas",
            itemName = "Matcha Ice Cream",
            quantity = 1,
            productPhotoPreset = null,
            notes = "Cepat mencair",
            dropOffLocation = DropOffLocation.SBH,
            jastipFee = "Rp 8.000"
        )

        val jastiperVm = OrdersViewModel(jastiperRepo, dataRepo)
        val buyerVm = OrdersViewModel(buyerRepo, dataRepo)
        advanceUntilIdle()

        // Progress to READY
        jastiperVm.updateOrderStatus(order.id, OrderStatus.ACCEPTED)
        jastiperVm.updateOrderStatus(order.id, OrderStatus.SHOPPING)
        jastiperVm.updateOrderStatus(order.id, OrderStatus.READY)
        advanceUntilIdle()

        assertTrue(
            "READY order must remain in Jastiper active list",
            jastiperVm.uiState.value.activeJastiperTripGroups.flatMap { it.orders }.any { it.id == order.id }
        )

        // Jastiper confirms physical handover -> moves to Jastiper Riwayat Pesanan (COMPLETED)
        jastiperVm.confirmJastiperHandover(order.id)
        advanceUntilIdle()

        val afterHandover = dataRepo.getOrderById(order.id)!!
        assertEquals(OrderStatus.COMPLETED, afterHandover.status)
        assertTrue(afterHandover.handoverConfirmedByJastiper)
        assertFalse(afterHandover.effectiveIsArchived)
        assertFalse(
            "Handed-over order must leave Jastiper active list",
            jastiperVm.uiState.value.activeJastiperTripGroups.flatMap { it.orders }.any { it.id == order.id }
        )
        assertTrue(
            "Handed-over order must appear in Jastiper Riwayat Pesanan",
            jastiperVm.uiState.value.archivedJastiperOrders.any { it.id == order.id }
        )

        // Double confirmation by Jastiper must fail cleanly
        val doubleHandover = dataRepo.confirmJastiperHandover(order.id)
        assertTrue(doubleHandover.isFailure)

        // Buyer still sees COMPLETED unarchived order in active list with Barang Diterima CTA
        assertTrue(
            "Buyer keeps unarchived COMPLETED order in active list",
            buyerVm.uiState.value.activeBuyerOrders.any { it.id == order.id }
        )

        // Buyer confirms "Barang Diterima" -> sets archived fields and moves to Buyer Riwayat Pesanan
        buyerVm.confirmBuyerOrderReceived(order.id)
        advanceUntilIdle()

        val archivedOrder = dataRepo.getOrderById(order.id)!!
        assertTrue(archivedOrder.isConfirmedByBuyer)
        assertTrue(archivedOrder.handoverConfirmedByBuyer)
        assertEquals("usr_1", archivedOrder.receivedConfirmedBy)
        assertTrue(archivedOrder.effectiveIsArchived)
        assertNotNull(archivedOrder.archivedAt)

        assertFalse(
            "Archived order must leave Buyer active list",
            buyerVm.uiState.value.activeBuyerOrders.any { it.id == order.id }
        )
        assertTrue(
            "Archived order must move into Buyer Riwayat Pesanan",
            buyerVm.uiState.value.archivedBuyerOrders.any { it.id == order.id }
        )

        // Double confirmation by Buyer must fail cleanly
        val doubleReceipt = dataRepo.confirmBuyerOrderReceived(order.id)
        assertTrue(doubleReceipt.isFailure)
    }

    @Test
    fun cancelledAndRejectedOrdersMoveToHistoryAutomatically() = runTest(testDispatcher) {
        val buyerRepo = FakeAccountUserRepository(initialMode = UserMode.BUYER, userId = "usr_1")
        val dataRepo = JastipDataRepositoryImpl()

        val cancelled = dataRepo.createJastipOrder(
            jastiperId = "usr_4",
            jastiperName = "Zahara",
            tripId = "trip_hist_1",
            destinationId = "spot_1",
            destinationName = "Living Plaza",
            itemName = "Cancelled Snack",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH
        )
        val rejected = dataRepo.createJastipOrder(
            jastiperId = "usr_4",
            jastiperName = "Zahara",
            tripId = "trip_hist_1",
            destinationId = "spot_1",
            destinationName = "Living Plaza",
            itemName = "Rejected Drink",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH
        )

        val buyerVm = OrdersViewModel(buyerRepo, dataRepo)
        advanceUntilIdle()

        buyerVm.cancelOrder(cancelled.id)
        dataRepo.updateOrderStatus(rejected.id, OrderStatus.REJECTED)
        advanceUntilIdle()

        val activeIds = buyerVm.uiState.value.activeBuyerOrders.map { it.id }
        val archivedIds = buyerVm.uiState.value.archivedBuyerOrders.map { it.id }

        assertFalse(activeIds.contains(cancelled.id))
        assertFalse(activeIds.contains(rejected.id))
        assertTrue(archivedIds.contains(cancelled.id))
        assertTrue(archivedIds.contains(rejected.id))
    }

    @Test
    fun profileFeeSettingsAreValidatedAndNonRetroactiveForExistingOrders() = runTest(testDispatcher) {
        val userRepo = FakeAccountUserRepository(initialMode = UserMode.JASTIPER, userId = "usr_fee_test", initialFeeAmount = 5000L)
        val dataRepo = JastipDataRepositoryImpl()
        val profileVm = ProfileViewModel(userRepo)
        advanceUntilIdle()

        // Create existing order at Rp 5.000
        val existingOrder = dataRepo.createJastipOrder(
            jastiperId = "usr_fee_test",
            jastiperName = "Fayruz",
            tripId = "trip_fee_1",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Ramen",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH,
            jastipFee = "Rp 5.000"
        )

        // Try invalid negative fee
        profileVm.onJastipFeeInputChanged("-500")
        profileVm.saveDefaultJastipFee()
        advanceUntilIdle()
        assertNotNull(profileVm.uiState.value.feeError)
        assertEquals(5000L, userRepo.userFlow.value?.defaultJastipFeeAmount)

        // Try above ceiling
        profileVm.onJastipFeeInputChanged("750000")
        profileVm.saveDefaultJastipFee()
        advanceUntilIdle()
        assertNotNull(profileVm.uiState.value.feeError)
        assertEquals(5000L, userRepo.userFlow.value?.defaultJastipFeeAmount)

        // Save valid new fee Rp 12.000
        profileVm.onJastipFeeInputChanged("12000")
        assertNull(profileVm.uiState.value.feeError)
        profileVm.saveDefaultJastipFee()
        advanceUntilIdle()

        assertEquals(12000L, userRepo.userFlow.value?.defaultJastipFeeAmount)
        assertFalse(profileVm.uiState.value.isFeeDirty)
        assertNotNull(profileVm.uiState.value.feedbackMessage)

        // Existing order keeps its snapshotted Rp 5.000 fee (non-retroactive)
        val storedExisting = dataRepo.getOrderById(existingOrder.id)!!
        assertEquals("Rp 5.000", storedExisting.jastipFee)
        assertEquals(5000L, storedExisting.jastipFeeAmount)
    }

    @Test
    fun qrisFetchOnlySucceedsForMatchingOrderJastiper() = runTest(testDispatcher) {
        val buyerRepo = FakeAccountUserRepository(initialMode = UserMode.BUYER, userId = "usr_1")
        val dataRepo = JastipDataRepositoryImpl()
        val expectedQrisUrl = "https://firebasestorage.googleapis.com/v0/b/test/o/qris_usr_4.jpg"
        dataRepo.setJastiperQrisForTest("usr_4", expectedQrisUrl)

        val order = dataRepo.createJastipOrder(
            jastiperId = "usr_4",
            jastiperName = "Zahara",
            tripId = "trip_qris_test",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Sushi",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH
        )

        val buyerVm = OrdersViewModel(buyerRepo, dataRepo)
        advanceUntilIdle()

        buyerVm.loadQrisForOrder(order)
        advanceUntilIdle()

        assertEquals(expectedQrisUrl, buyerVm.uiState.value.orderQrisUrls[order.id])
        assertNull(buyerVm.uiState.value.qrisErrorByOrderId[order.id])

        // Mismatched jastiper ID must fail access check
        val deniedResult = dataRepo.fetchAuthorizedJastiperQrisUrl(order.id, "wrong_jastiper_id")
        assertTrue(deniedResult.isFailure)
    }
}
