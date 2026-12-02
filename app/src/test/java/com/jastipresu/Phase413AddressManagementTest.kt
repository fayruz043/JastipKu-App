package com.jastipresu

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.DeliveryAddressSnapshot
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.ProfileScreen
import com.jastipresu.ui.components.OrderDeliveryAddressCard
import com.jastipresu.ui.theme.JastiPresTheme
import com.jastipresu.viewmodel.ExploreViewModel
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class Phase413AddressManagementTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakeAddressUserRepository(
        val uid: String = "usr_buyer_413",
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = uid,
                fullName = "Fayruz Novarendi",
                studentEmail = "fayruz@student.president.ac.id",
                currentMode = UserMode.BUYER,
                defaultDropOff = DropOffLocation.SBH
            )
        )
        val addressesFlow = MutableStateFlow<List<UserAddress>>(emptyList())
        private var nextId = 1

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

        override fun getUserAddresses(): Flow<List<UserAddress>> = addressesFlow

        override suspend fun saveUserAddress(address: UserAddress): Result<UserAddress> {
            val validationError = UserAddress.validateFields(
                label = address.label,
                recipientName = address.recipientName,
                phoneNumber = address.phoneNumber,
                fullAddress = address.fullAddress,
                landmark = address.landmark,
                latitude = address.latitude,
                longitude = address.longitude
            )
            if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

            val existing = addressesFlow.value.toMutableList()
            val id = address.id.ifBlank { "addr_${nextId++}" }
            val shouldBePrimary = address.isPrimary || existing.none { it.id != id }
            val saved = address.copy(
                id = id,
                userId = uid,
                label = address.label.trim(),
                recipientName = address.recipientName.trim(),
                phoneNumber = address.phoneNumber.trim(),
                fullAddress = address.fullAddress.trim(),
                landmark = address.landmark.trim(),
                isPrimary = shouldBePrimary
            )

            val updated = existing
                .filterNot { it.id == id }
                .map { if (shouldBePrimary) it.copy(isPrimary = false) else it }
                .toMutableList()
            updated.add(saved)
            addressesFlow.value = updated.sortedByDescending { it.isPrimary }
            return Result.success(saved)
        }

        override suspend fun deleteUserAddress(addressId: String): Result<Unit> {
            val remaining = addressesFlow.value.filterNot { it.id == addressId }.toMutableList()
            if (remaining.isNotEmpty() && remaining.none { it.isPrimary }) {
                remaining[0] = remaining[0].copy(isPrimary = true)
            }
            addressesFlow.value = remaining
            return Result.success(Unit)
        }

        override suspend fun setPrimaryAddress(addressId: String): Result<Unit> {
            val current = addressesFlow.value
            if (current.none { it.id == addressId }) {
                return Result.failure(IllegalArgumentException("Alamat tidak ditemukan"))
            }
            addressesFlow.value = current
                .map { it.copy(isPrimary = it.id == addressId) }
                .sortedByDescending { it.isPrimary }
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
    fun userAddressValidationRejectsInvalidInputsAndAcceptsFlexibleAddresses() {
        assertNotNull(UserAddress.validateFields("", "Fayruz", "081234567890", "Jl. Merdeka", "", null, null))
        assertNotNull(UserAddress.validateFields("Kos", "", "081234567890", "Jl. Merdeka", "", null, null))
        assertNotNull(UserAddress.validateFields("Kos", "Fayruz", "123", "Jl. Merdeka", "", null, null))
        assertNotNull(UserAddress.validateFields("Kos", "Fayruz", "081234567890", "", "", null, null))
        assertNotNull(UserAddress.validateFields("Kos", "Fayruz", "081234567890", "Jl. Merdeka", "", -6.3, null))
        assertNotNull(UserAddress.validateFields("Kos", "Fayruz", "081234567890", "Jl. Merdeka", "", 95.0, 107.1))
        assertNotNull(UserAddress.validateFields("Kos", "Fayruz", "081234567890", "Jl. Merdeka", "", -6.3, 185.0))

        assertNull(
            UserAddress.validateFields(
                label = "Kos Melati",
                recipientName = "Fayruz Novarendi",
                phoneNumber = "081234567890",
                fullAddress = "Jl. Ki Hajar Dewantara No. 18, Jababeka",
                landmark = "Depan Minimarket",
                latitude = -6.3156,
                longitude = 107.1706
            )
        )
        assertNull(
            UserAddress.validateFields(
                label = "Gedung B Kampus",
                recipientName = "Fayruz Novarendi",
                phoneNumber = "+62 812-3456-7890",
                fullAddress = "President University Building B Lobby",
                landmark = "",
                latitude = null,
                longitude = null
            )
        )
    }

    @Test
    fun deliveryAddressSnapshotRoundTripsThroughFirestoreMapCleanly() {
        val address = UserAddress(
            id = "addr_custom_99",
            userId = "usr_1",
            label = "Kontrakan Cikarang Baru",
            recipientName = "Fayruz",
            phoneNumber = "081299887766",
            fullAddress = "Blok A3 No. 12 Cikarang Baru",
            landmark = "Pagar hitam",
            latitude = -6.31123,
            longitude = 107.17456,
            isPrimary = true
        )
        val order = JastipOrder(
            id = "JP-413",
            buyerId = "usr_1",
            jastiperId = "usr_2",
            tripId = "trip_1",
            destinationName = "AEON Mall",
            itemName = "Sushi Box",
            quantity = 1,
            dropOffLocation = UserAddress.inferDropOffLocation(address),
            deliveryPoint = "${address.label} · ${address.fullAddress}",
            deliveryAddress = address.toDeliverySnapshot()
        )

        assertEquals(DropOffLocation.CUSTOM, order.dropOffLocation)
        assertEquals("Kontrakan Cikarang Baru", order.effectiveDeliveryTitle)

        val restored = JastipOrder.fromFirestoreMap(order.toFirestoreMap())
        assertNotNull(restored)
        assertEquals(DropOffLocation.CUSTOM, restored?.dropOffLocation)
        assertEquals("Kontrakan Cikarang Baru", restored?.deliveryAddress?.label)
        assertEquals("081299887766", restored?.deliveryAddress?.phoneNumber)
        assertEquals("Pagar hitam", restored?.deliveryAddress?.landmark)
        assertEquals(-6.31123, restored?.deliveryAddress?.latitude ?: 0.0, 0.00001)
    }

    @Test
    fun profileViewModelSupportsMultipleAddressesSetPrimaryEditAndAutoPromoteOnDelete() = runTest(testDispatcher) {
        val repo = FakeAddressUserRepository()
        val vm = ProfileViewModel(repo)
        advanceUntilIdle()

        // Add 3 unlimited non-dorm addresses
        vm.openAddAddressEditor()
        vm.saveAddress("Kos Melati", "Fayruz", "081111111111", "Jl. Melati No. 1", "Warung Kuning", -6.31, 107.17, false)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.addresses.size)
        assertTrue(vm.uiState.value.addresses.first().isPrimary) // first auto-primary

        vm.openAddAddressEditor()
        vm.saveAddress("Apartemen Paviliun", "Fayruz", "082222222222", "Tower B Unit 11", "Lobi Selatan", -6.32, 107.18, false)
        advanceUntilIdle()

        vm.openAddAddressEditor()
        vm.saveAddress("Gedung B PresUniv", "Fayruz", "083333333333", "Ruang B204", "Dekat Lift", null, null, true)
        advanceUntilIdle()

        val all = vm.uiState.value.addresses
        assertEquals(3, all.size)
        assertEquals(1, all.count { it.isPrimary })
        assertEquals("Gedung B PresUniv", all.first { it.isPrimary }.label)

        // Edit non-primary address
        val apt = all.first { it.label == "Apartemen Paviliun" }
        vm.openEditAddressEditor(apt)
        vm.saveAddress("Apartemen Paviliun Timur", "Fayruz N", "082222229999", "Tower C Unit 5", "Resepsionis", -6.33, 107.19, false)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.addresses.any { it.label == "Apartemen Paviliun Timur" && it.phoneNumber == "082222229999" })

        // Delete current primary -> another remaining address becomes primary automatically
        val primaryId = vm.uiState.value.addresses.first { it.isPrimary }.id
        vm.deleteAddress(primaryId)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.addresses.size)
        assertEquals(1, vm.uiState.value.addresses.count { it.isPrimary })

        // Explicitly switch primary
        val nonPrimary = vm.uiState.value.addresses.first { !it.isPrimary }
        vm.setPrimaryAddress(nonPrimary.id)
        advanceUntilIdle()
        assertEquals(nonPrimary.id, vm.uiState.value.addresses.first { it.isPrimary }.id)
    }

    @Test
    fun checkoutSnapshotsAddressOntoOrderAndProfileChangesDoNotAlterExistingOrder() = runTest(testDispatcher) {
        val userRepo = FakeAddressUserRepository()
        val dataRepo = JastipDataRepositoryImpl()
        val exploreVm = ExploreViewModel(dataRepo, userRepo)
        val profileVm = ProfileViewModel(userRepo)
        advanceUntilIdle()

        profileVm.saveAddress(
            label = "Kos Melati Cikarang",
            recipientName = "Fayruz",
            phoneNumber = "081234567890",
            fullAddress = "Jl. Ki Hajar Dewantara No. 18",
            landmark = "Sebelah Alfamart",
            latitude = -6.3156,
            longitude = 107.1706,
            isPrimary = true
        )
        advanceUntilIdle()
        val savedAddr = exploreVm.uiState.value.savedAddresses.first()

        val jastiper = ActiveJastiper(
            id = "usr_jastiper_1",
            tripId = "trip_snap_check",
            name = "Zahara",
            headingTo = "AEON Mall",
            destinationId = "spot_aeon",
            status = TripStatus.AT_DESTINATION,
            jastipFee = "Rp 5.000",
            maxOrders = 5
        )
        val created = exploreVm.submitJastipRequest(
            jastiper = jastiper,
            itemName = "Matcha Latte",
            quantity = 1,
            photoPreset = "Coffee",
            notes = "No sugar",
            dropOffLocation = DropOffLocation.SBH,
            selectedAddress = savedAddr
        )

        // Verify immutable snapshot stored on order
        assertEquals("Kos Melati Cikarang", created.deliveryAddress?.label)
        assertEquals("Jl. Ki Hajar Dewantara No. 18", created.deliveryAddress?.fullAddress)
        assertEquals("081234567890", created.deliveryAddress?.phoneNumber)
        assertEquals("Sebelah Alfamart", created.deliveryAddress?.landmark)
        assertEquals(DropOffLocation.CUSTOM, created.dropOffLocation)

        // Edit & delete the saved address from profile afterward
        profileVm.openEditAddressEditor(savedAddr)
        profileVm.saveAddress(
            label = "Alamat Baru Setelah Checkout",
            recipientName = "Nama Lain",
            phoneNumber = "089999999999",
            fullAddress = "Jl. Berubah Total No. 99",
            landmark = "Patokan Baru",
            latitude = -6.35,
            longitude = 107.20,
            isPrimary = true
        )
        advanceUntilIdle()
        profileVm.deleteAddress(savedAddr.id)
        advanceUntilIdle()

        // Existing order MUST retain the original immutable snapshot
        val persistedOrder = dataRepo.getOrderById(created.id)
        assertNotNull(persistedOrder)
        assertEquals("Kos Melati Cikarang", persistedOrder?.deliveryAddress?.label)
        assertEquals("Jl. Ki Hajar Dewantara No. 18", persistedOrder?.deliveryAddress?.fullAddress)
        assertEquals("081234567890", persistedOrder?.deliveryAddress?.phoneNumber)
    }

    @Test
    fun orderDeliveryAddressCardRedactsSensitiveInfoForJastiperAfterArchiveOrCancel() {
        val snapshot = DeliveryAddressSnapshot(
            addressId = "addr_priv_1",
            label = "Kos Melati Privasi",
            recipientName = "Fayruz Novarendi",
            phoneNumber = "081288887777",
            fullAddress = "Jl. Rahasia Kampus No. 77",
            landmark = "Gerbang Biru",
            latitude = -6.3156,
            longitude = 107.1706
        )

        val activeOrder = JastipOrder(
            id = "order_active_priv",
            buyerId = "usr_1",
            jastiperId = "usr_2",
            itemName = "Croissant",
            status = OrderStatus.SHOPPING,
            dropOffLocation = DropOffLocation.CUSTOM,
            deliveryAddress = snapshot,
            isArchived = false
        )
        assertTrue(activeOrder.canJastiperViewSensitiveAddress())

        val archivedOrder = activeOrder.copy(
            id = "order_archived_priv",
            status = OrderStatus.COMPLETED,
            isArchived = true,
            isConfirmedByBuyer = true
        )
        assertFalse(archivedOrder.canJastiperViewSensitiveAddress())

        // 1. Jastiper viewing archived order -> sensitive fields redacted
        composeTestRule.setContent {
            JastiPresTheme {
                OrderDeliveryAddressCard(order = archivedOrder, isJastiperMode = true)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("jastiper_address_redacted_notice").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Jl. Rahasia Kampus No. 77").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Patokan: Gerbang Biru").assertCountEquals(0)
    }

    @Test
    fun orderDeliveryAddressCardShowsFullSnapshotWhileActiveForJastiper() {
        val activeOrder = JastipOrder(
            id = "order_active_full",
            buyerId = "usr_1",
            jastiperId = "usr_2",
            itemName = "Croissant",
            status = OrderStatus.READY,
            dropOffLocation = DropOffLocation.CUSTOM,
            deliveryAddress = DeliveryAddressSnapshot(
                addressId = "addr_priv_2",
                label = "Apartemen Meadow",
                recipientName = "Nabila",
                phoneNumber = "081355556666",
                fullAddress = "Tower North Lt. 9 No. 12",
                landmark = "Samping Lobi Barat",
                latitude = -6.314,
                longitude = 107.168
            )
        )

        composeTestRule.setContent {
            JastiPresTheme {
                OrderDeliveryAddressCard(order = activeOrder, isJastiperMode = true)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Tower North Lt. 9 No. 12").assertIsDisplayed()
        composeTestRule.onNodeWithText("Patokan: Samping Lobi Barat").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_address_open_map_button").assertIsDisplayed()
    }

    @Test
    fun profileScreenUiSupportsAddingAddressViaEditorSheet() {
        val repo = FakeAddressUserRepository()
        val vm = ProfileViewModel(repo)

        composeTestRule.setContent {
            JastiPresTheme {
                ProfileScreen(viewModel = vm, showBackground = false)
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("saved_addresses_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_address_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("address_editor_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("address_label_input").performTextReplacement("Kos Harmoni Cikarang")
        composeTestRule.onNodeWithTag("address_recipient_input").performTextReplacement("Fayruz N")
        composeTestRule.onNodeWithTag("address_phone_input").performTextReplacement("081234567890")
        composeTestRule.onNodeWithTag("address_full_input").performTextReplacement("Jl. Dr. Cipto Mangunkusumo No. 5")
        composeTestRule.onNodeWithTag("address_landmark_input").performTextReplacement("Depan Klinik Campus")
        composeTestRule.onNodeWithTag("address_save_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        assertEquals(1, repo.addressesFlow.value.size)
        assertEquals("Kos Harmoni Cikarang", repo.addressesFlow.value.first().label)
    }

    @Test
    fun canonicalAddressSchemaUserSerializationAndEmulatorGatingAreEnforced() {
        val address = UserAddress(
            id = "addr_canon_1",
            userId = "usr_canon",
            label = "Kos Melati",
            recipientName = "Fayruz",
            phoneNumber = "081234567890",
            fullAddress = "Jl. Ki Hajar Dewantara No. 18",
            landmark = "Dekat Kampus",
            latitude = -6.3156,
            longitude = 107.1706,
            isPrimary = true
        )
        val map = address.toFirestoreMap()
        assertEquals(true, map["isPrimary"])
        assertFalse("Canonical map must not emit legacy isDefault", map.containsKey("isDefault"))

        val legacyRestored = UserAddress.fromFirestoreMap(
            mapOf(
                "id" to "addr_legacy_1",
                "userId" to "usr_canon",
                "label" to "Kos Lama",
                "recipientName" to "Fayruz",
                "phoneNumber" to "081234567890",
                "fullAddress" to "Jl. Lama No. 1",
                "isDefault" to true
            )
        )
        assertNotNull(legacyRestored)
        assertTrue(legacyRestored!!.isPrimary)

        val userWithCustom = User(
            id = "usr_canon",
            fullName = "Fayruz",
            studentEmail = "fayruz@student.president.ac.id",
            defaultDropOff = DropOffLocation.CUSTOM
        )
        assertEquals(DropOffLocation.SBH.name, userWithCustom.toFirestoreMap()["defaultDropOff"])

        assertFalse(shouldUseFirebaseEmulator(isDebugBuild = false, emulatorProperty = "true"))
        assertFalse(shouldUseFirebaseEmulator(isDebugBuild = true, emulatorProperty = null))
        assertFalse(shouldUseFirebaseEmulator(isDebugBuild = true, emulatorProperty = "false"))
        assertTrue(shouldUseFirebaseEmulator(isDebugBuild = true, emulatorProperty = "true"))
    }
}
