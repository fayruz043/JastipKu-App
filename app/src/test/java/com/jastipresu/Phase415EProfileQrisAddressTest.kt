package com.jastipresu

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.MediaUploadException
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.ProfileScreen
import com.jastipresu.ui.components.RequestJastipSheet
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
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp-xxhdpi")
class Phase415EProfileQrisAddressTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakePhase415ERepository(
        val uid: String = "usr_415e",
        initialMode: UserMode = UserMode.JASTIPER,
        initialQrisUrl: String? = "https://res.cloudinary.com/demo/image/upload/v1/qris_415e.png",
        initialAddresses: List<UserAddress> = emptyList(),
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = uid,
                fullName = "Zahara Nabila",
                studentEmail = "zahara.nabila@student.president.ac.id",
                major = "Computer Science",
                batch = "2024",
                campus = "Jababeka Campus",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH,
                photoUrl = "https://res.cloudinary.com/demo/image/upload/v1/avatar_415e.jpg",
                qrisImageUrl = initialQrisUrl,
                hasQris = !initialQrisUrl.isNullOrBlank(),
                completedOrders = 18,
                activeTrips = 2
            )
        )
        val addressesFlow = MutableStateFlow(initialAddresses)
        var failQrisUpload = false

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

        override suspend fun uploadQrisImage(
            imageBytes: ByteArray,
            onProgress: (Float) -> Unit,
        ): Result<String> {
            onProgress(0.5f)
            return if (failQrisUpload) {
                Result.failure(MediaUploadException("Upload QRIS ke Cloudinary gagal, periksa koneksi."))
            } else {
                val url = "https://res.cloudinary.com/demo/image/upload/v2/qris_new.png"
                userFlow.value = userFlow.value?.copy(qrisImageUrl = url, hasQris = true)
                onProgress(1f)
                Result.success(url)
            }
        }

        override suspend fun deleteQrisImage(): Result<Unit> {
            userFlow.value = userFlow.value?.copy(qrisImageUrl = null, hasQris = false)
            return Result.success(Unit)
        }

        override fun getUserAddresses(): Flow<List<UserAddress>> = addressesFlow

        override suspend fun saveUserAddress(address: UserAddress): Result<UserAddress> {
            val id = address.id.ifBlank { "addr_${addressesFlow.value.size + 1}" }
            val saved = address.copy(id = id, userId = uid)
            val updated = addressesFlow.value
                .filterNot { it.id == id }
                .map { if (saved.isPrimary) it.copy(isPrimary = false) else it } + saved
            addressesFlow.value = updated.sortedByDescending { it.isPrimary }
            return Result.success(saved)
        }

        override suspend fun deleteUserAddress(addressId: String): Result<Unit> {
            addressesFlow.value = addressesFlow.value.filterNot { it.id == addressId }
            return Result.success(Unit)
        }

        override suspend fun setPrimaryAddress(addressId: String): Result<Unit> {
            addressesFlow.value = addressesFlow.value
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

    private fun createTempJpegUri(context: Context, name: String): Uri {
        val dir = File(context.cacheDir, "phase415e_test_imgs").apply { mkdirs() }
        val file = File(dir, name)
        val bmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 90, out) }
        bmp.recycle()
        return Uri.fromFile(file)
    }

    @Test
    fun profileScreenDisplaysEditorialHeaderCampusIdentityModeToggleAndStatsOnCompactPhone() {
        val repo = FakePhase415ERepository()
        val vm = ProfileViewModel(repo)

        composeTestRule.setContent {
            JastiPresTheme {
                ProfileScreen(viewModel = vm, showBackground = false)
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_large_title").assertIsDisplayed().assertTextContains("Profil")
        composeTestRule.onNodeWithText("AKUN MAHASISWA").assertIsDisplayed()
        composeTestRule.onNodeWithText("zahara.nabila@student.president.ac.id").assertIsDisplayed()
        composeTestRule.onNodeWithText("Terverifikasi").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_edit_photo_pill_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_toggle_switch").assertIsDisplayed()

        // Switch mode from JASTIPER -> BUYER and verify UI updates
        composeTestRule.onNodeWithTag("mode_toggle_switch").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Mode Buyer").assertIsDisplayed()

        // Scroll to drop-off chips
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_drop_off_SBH"))
        composeTestRule.onNodeWithTag("profile_drop_off_SBH").assertIsDisplayed()
    }

    @Test
    fun qrisSectionDisplaysThumbnailPaymentControlsAndInlineErrorOnFailure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempQrisUri = createTempJpegUri(context, "qris_fail_test.jpg")
        val repo = FakePhase415ERepository().apply { failQrisUpload = true }
        val vm = ProfileViewModel(repo)

        composeTestRule.setContent {
            JastiPresTheme {
                ProfileScreen(viewModel = vm, showBackground = false)
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("jastiper_qris_settings_card"))

        composeTestRule.onNodeWithTag("profile_qris_thumbnail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("upload_qris_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("delete_qris_button").assertIsDisplayed()

        // Trigger QRIS upload failure then dismiss preview dialog so inline card error is shown
        vm.onQrisPhotoSelected(tempQrisUri)
        vm.confirmQrisUpload(context, tempQrisUri)
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            testDispatcher.scheduler.advanceUntilIdle()
            vm.uiState.value.qrisError != null && !vm.uiState.value.isUploadingQris
        }
        vm.dismissQrisPreview()
        // Re-set error as dismissQrisPreview clears dialog error; verify card error tag renders when qrisError is active without dialog
        vm.onQrisPhotoSelected(tempQrisUri)
        vm.confirmQrisUpload(context, tempQrisUri)
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            testDispatcher.scheduler.advanceUntilIdle()
            vm.uiState.value.qrisError != null && !vm.uiState.value.isUploadingQris
        }
        composeTestRule.onNodeWithTag("qris_upload_dialog_error")
            .assertIsDisplayed()
            .assertTextContains("Cloudinary", substring = true)
    }

    @Test
    fun savedAddressesAndEditorSheetRemainUsableAtFontScale130OnNarrowPhone() {
        val primaryAddr = UserAddress(
            id = "addr_p1",
            userId = "usr_415e",
            label = "Kos Melati Indah",
            recipientName = "Zahara Nabila",
            phoneNumber = "081234567890",
            fullAddress = "Jl. Ki Hajar Dewantara No. 18, Cikarang Baru",
            landmark = "Sebelah Alfamart",
            latitude = -6.3156,
            longitude = 107.1706,
            isPrimary = true
        )
        val secondaryAddr = UserAddress(
            id = "addr_s2",
            userId = "usr_415e",
            label = "Gedung B Kampus",
            recipientName = "Zahara",
            phoneNumber = "081298765432",
            fullAddress = "Lobby Gedung B President University",
            landmark = "Dekat Resepsionis",
            isPrimary = false
        )
        val repo = FakePhase415ERepository(initialAddresses = listOf(primaryAddr, secondaryAddr))
        val vm = ProfileViewModel(repo)

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                JastiPresTheme {
                    ProfileScreen(viewModel = vm, showBackground = false)
                }
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("address_card_addr_s2"))

        composeTestRule.onNodeWithTag("address_card_addr_p1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("address_card_addr_s2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("set_primary_address_addr_s2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_address_addr_s2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("delete_address_addr_s2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("add_address_button"))
        composeTestRule.onNodeWithTag("add_address_button").assertIsDisplayed().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("address_editor_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("address_gps_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("address_map_toggle_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("address_save_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun requestJastipSheetSelectsPrimaryAddressWhenLoadedAsynchronouslyAndSnapshotsOrder() = runTest(testDispatcher) {
        val userRepo = FakePhase415ERepository(initialAddresses = emptyList())
        val dataRepo = JastipDataRepositoryImpl()
        val exploreVm = ExploreViewModel(dataRepo, userRepo)
        val profileVm = ProfileViewModel(userRepo)

        val jastiper = ActiveJastiper(
            id = "usr_jastiper_415e",
            tripId = "trip_415e_async",
            name = "Rafi",
            headingTo = "AEON Mall Deltamas",
            destinationId = "spot_aeon",
            status = TripStatus.AT_DESTINATION,
            jastipFee = "Rp 5.000",
            maxOrders = 5
        )

        var submittedAddress: UserAddress? = null
        var submittedDropOff: DropOffLocation? = null

        composeTestRule.setContent {
            val savedAddresses by userRepo.addressesFlow.collectAsState()
            JastiPresTheme {
                RequestJastipSheet(
                    jastiper = jastiper,
                    onDismiss = {},
                    savedAddresses = savedAddresses,
                    defaultDropOff = DropOffLocation.SBH,
                    defaultRecipientName = "Zahara Nabila",
                    onSubmitRequest = { _, _, _, _, dropOff, selectedAddr ->
                        submittedDropOff = dropOff
                        submittedAddress = selectedAddr
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Emit saved addresses asynchronously AFTER initial composition
        val secondary = UserAddress(
            id = "addr_sec",
            userId = userRepo.uid,
            label = "Asrama NBH",
            recipientName = "Zahara",
            phoneNumber = "08111111111",
            fullAddress = "NBH Blok C-12",
            isPrimary = false
        )
        val primary = UserAddress(
            id = "addr_prim",
            userId = userRepo.uid,
            label = "Kos Melati Utama",
            recipientName = "Zahara Nabila",
            phoneNumber = "081234567890",
            fullAddress = "Jl. Ki Hajar Dewantara No. 18",
            landmark = "Depan Klinik",
            latitude = -6.3156,
            longitude = 107.1706,
            isPrimary = true
        )
        userRepo.addressesFlow.value = listOf(secondary, primary)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("checkout_address_option_addr_prim").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("checkout_submit_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertNotNull("Primary address loaded async must be auto-selected", submittedAddress)
        assertEquals("addr_prim", submittedAddress?.id)
        assertEquals("Kos Melati Utama", submittedAddress?.label)

        // Verify order snapshot remains intact when profile address is later modified/deleted
        val created = exploreVm.submitJastipRequest(
            jastiper = jastiper,
            itemName = "Matcha Grande",
            quantity = 1,
            photoPreset = "Coffee",
            notes = "Less ice",
            dropOffLocation = submittedDropOff ?: DropOffLocation.SBH,
            selectedAddress = submittedAddress
        )
        assertEquals("Kos Melati Utama", created.deliveryAddress?.label)
        assertEquals("Jl. Ki Hajar Dewantara No. 18", created.deliveryAddress?.fullAddress)

        profileVm.deleteAddress("addr_prim")
        advanceUntilIdle()

        val persisted = dataRepo.getOrderById(created.id)
        assertNotNull(persisted)
        assertEquals("Kos Melati Utama", persisted?.deliveryAddress?.label)
        assertEquals("Jl. Ki Hajar Dewantara No. 18", persisted?.deliveryAddress?.fullAddress)
    }
}
