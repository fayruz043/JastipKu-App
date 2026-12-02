package com.jastipresu

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.storage.StorageException
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.data.util.MediaUploadException
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.ProfileScreen
import com.jastipresu.ui.theme.JastiPresTheme
import com.jastipresu.viewmodel.ExploreViewModel
import com.jastipresu.viewmodel.HomeViewModel
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.OrdersViewModel
import com.jastipresu.viewmodel.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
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
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class Phase413DUploadTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakeUploadUserRepository(
        val userId: String = "usr_upload_1",
        initialMode: UserMode = UserMode.JASTIPER,
        initialPhotoUrl: String? = null,
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = userId,
                fullName = "Fayruz Novarendi",
                studentEmail = "fayruz@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH,
                photoUrl = initialPhotoUrl
            )
        )

        var profileUploadResultFactory: (ByteArray) -> Result<String> = {
            Result.success("https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0555510710.firebasestorage.app/o/users%2F$userId%2Fprofile%2Favatar.jpg?alt=media&token=abc")
        }
        var qrisUploadResultFactory: (ByteArray) -> Result<String> = {
            Result.success("https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0555510710.firebasestorage.app/o/users%2F$userId%2Fqris%2Fqris.jpg?alt=media&token=xyz")
        }
        val recordedProfileProgress = mutableListOf<Float>()
        val recordedQrisProgress = mutableListOf<Float>()
        var lastUploadedProfileBytes: ByteArray? = null
        var lastUploadedQrisBytes: ByteArray? = null

        override fun getCurrentUser(): Flow<User?> = userFlow
        override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
        override fun isUserSignedIn(): Boolean = true
        override fun toggleUserMode() {}
        override fun updateDefaultDropOff(location: DropOffLocation) {}
        override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = AuthResult.Success
        override fun signOut() {}

        override suspend fun uploadProfilePhoto(
            imageBytes: ByteArray,
            onProgress: (Float) -> Unit
        ): Result<String> {
            lastUploadedProfileBytes = imageBytes
            val steps = listOf(0.1f, 0.55f, 0.9f)
            for (p in steps) {
                recordedProfileProgress.add(p)
                onProgress(p)
            }
            val result = profileUploadResultFactory(imageBytes)
            if (result.isSuccess) {
                recordedProfileProgress.add(1f)
                onProgress(1f)
                userFlow.value = userFlow.value?.copy(photoUrl = result.getOrNull())
            }
            return result
        }

        override suspend fun deleteProfilePhoto(): Result<Unit> {
            userFlow.value = userFlow.value?.copy(photoUrl = null)
            return Result.success(Unit)
        }

        override suspend fun uploadQrisImage(
            imageBytes: ByteArray,
            onProgress: (Float) -> Unit
        ): Result<String> {
            lastUploadedQrisBytes = imageBytes
            val steps = listOf(0.15f, 0.65f, 0.92f)
            for (p in steps) {
                recordedQrisProgress.add(p)
                onProgress(p)
            }
            val result = qrisUploadResultFactory(imageBytes)
            if (result.isSuccess) {
                recordedQrisProgress.add(1f)
                onProgress(1f)
                userFlow.value = userFlow.value?.copy(qrisImageUrl = result.getOrNull(), hasQris = true)
            }
            return result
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

    private fun createTempImageFileUri(context: Context, name: String = "sample.jpg"): Uri {
        val dir = File(context.cacheDir, "upload_test_images").apply { mkdirs() }
        val file = File(dir, name)
        val bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        bitmap.recycle()
        return Uri.fromFile(file)
    }

    @Test
    fun accountMediaUtilsValidatesMimeMagicBytesAndStorageExceptionDiagnostics() {
        assertTrue(AccountMediaUtils.validateImageMimeType("image/jpeg"))
        assertTrue(AccountMediaUtils.validateImageMimeType("IMAGE/PNG"))
        assertTrue(AccountMediaUtils.validateImageMimeType("image/webp"))
        assertTrue(AccountMediaUtils.validateImageMimeType("image/heic"))
        assertTrue(AccountMediaUtils.validateImageMimeType("image/heif"))
        assertFalse(AccountMediaUtils.validateImageMimeType("application/pdf"))
        assertFalse(AccountMediaUtils.validateImageMimeType("image/gif"))
        assertFalse(AccountMediaUtils.validateImageMimeType(null))

        val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 16, 74, 70, 73, 70, 0, 1)
        val pngHeader = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 13, 10, 26, 10, 0, 0, 0, 13)
        val webpHeader = byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(), 16, 0, 0, 0, 'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte())
        val heicHeader = byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'h'.code.toByte(), 'e'.code.toByte(), 'i'.code.toByte(), 'c'.code.toByte())
        val invalidHeader = "NOT_AN_IMAGE_PAYLOAD".toByteArray()

        assertTrue(AccountMediaUtils.validateImageMagicBytes(jpegHeader))
        assertTrue(AccountMediaUtils.validateImageMagicBytes(pngHeader))
        assertTrue(AccountMediaUtils.validateImageMagicBytes(webpHeader))
        assertTrue(AccountMediaUtils.validateImageMagicBytes(heicHeader))
        assertFalse(AccountMediaUtils.validateImageMagicBytes(invalidHeader))

        val authDenied = StorageException.fromErrorStatus(
            com.google.android.gms.common.api.Status(403, "Forbidden")
        )
        val authEx = StorageException.fromExceptionAndHttpCode(Exception("Not authorized"), 403)!!
        val notAuthorizedMsg = AccountMediaUtils.formatStorageException(authEx, "foto profil")
        assertEquals(StorageException.ERROR_NOT_AUTHORIZED, notAuthorizedMsg.storageErrorCode)
        assertEquals(403, notAuthorizedMsg.httpStatusCode)
        assertTrue(notAuthorizedMsg.message!!.contains("errorCode=${StorageException.ERROR_NOT_AUTHORIZED}"))
        assertTrue(notAuthorizedMsg.message!!.contains("HTTP 403"))

        val notFoundEx = StorageException.fromExceptionAndHttpCode(Exception("Bucket not found"), 404)!!
        val notFoundMsg = AccountMediaUtils.formatStorageException(notFoundEx, "kode QRIS")
        assertTrue(notFoundMsg.message!!.contains("errorCode=${notFoundEx.errorCode}"))
        assertNotNull(authDenied)
    }

    @Test
    fun prepareImageBytesCompressesValidImageAndRejectsCorruptFile() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validUri = createTempImageFileUri(context, "valid_avatar.jpg")

        val validResult = AccountMediaUtils.prepareImageBytesForUpload(
            context = context,
            uri = validUri,
            maxDimensionPx = 720,
            maxOutputBytes = AccountMediaUtils.MAX_PROFILE_COMPRESSED_BYTES
        )
        assertTrue("Expected valid JPEG preparation to succeed", validResult.isSuccess)
        val preparedBytes = validResult.getOrThrow()
        assertTrue(AccountMediaUtils.validateImageMagicBytes(preparedBytes))
        assertTrue(preparedBytes.size <= AccountMediaUtils.MAX_PROFILE_COMPRESSED_BYTES)

        val badDir = File(context.cacheDir, "upload_test_images").apply { mkdirs() }
        val badFile = File(badDir, "corrupt.txt").apply { writeText("not an image") }
        val badResult = AccountMediaUtils.prepareImageBytesForUpload(
            context = context,
            uri = Uri.fromFile(badFile),
            maxDimensionPx = 720,
            maxOutputBytes = AccountMediaUtils.MAX_PROFILE_COMPRESSED_BYTES
        )
        assertTrue("Expected corrupt non-image file to fail", badResult.isFailure)
    }

    @Test
    fun profileViewModelUploadsProfilePhotoAndQrisWithProgressAndSurfaceDiagnosticsOnFailure() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageUri = createTempImageFileUri(context, "vm_upload.jpg")
        val repo = FakeUploadUserRepository()
        val vm = ProfileViewModel(repo)
        advanceUntilIdle()

        // Wait helper because prepareImageBytesForUpload switches to Dispatchers.IO
        fun waitUntilIdleWithIo(condition: () -> Boolean) {
            val deadline = System.currentTimeMillis() + 5_000L
            while (!condition() && System.currentTimeMillis() < deadline) {
                advanceUntilIdle()
                Thread.sleep(20)
            }
            advanceUntilIdle()
        }

        // 1. StorageException failure keeps preview dialog open and sets clear diagnostic error
        repo.profileUploadResultFactory = {
            Result.failure(
                MediaUploadException(
                    message = "Akses upload foto profil ditolak (StorageException errorCode=-13021, HTTP 403).",
                    storageErrorCode = StorageException.ERROR_NOT_AUTHORIZED,
                    httpStatusCode = 403
                )
            )
        }
        vm.onProfilePhotoSelected(imageUri)
        vm.confirmProfilePhotoUpload(context, imageUri)
        waitUntilIdleWithIo { !vm.uiState.value.isUploadingPhoto && vm.uiState.value.photoError != null }

        assertFalse(vm.uiState.value.isUploadingPhoto)
        assertNull(vm.uiState.value.photoUploadProgress)
        assertNotNull("Preview dialog should stay open so user can retry", vm.uiState.value.photoPreviewUri)
        assertTrue(vm.uiState.value.photoError.orEmpty().contains("errorCode=-13021"))

        // 2. Retry succeeds: progress recorded, error cleared, preview closed, photoUrl saved
        repo.profileUploadResultFactory = {
            Result.success("https://firebasestorage.googleapis.com/v0/b/demo/o/avatar_v2.jpg?alt=media")
        }
        vm.confirmProfilePhotoUpload(context, imageUri)
        waitUntilIdleWithIo { !vm.uiState.value.isUploadingPhoto && vm.uiState.value.photoPreviewUri == null }

        assertTrue(repo.recordedProfileProgress.isNotEmpty())
        assertEquals(1f, repo.recordedProfileProgress.last(), 0.001f)
        assertNull(vm.uiState.value.photoError)
        assertNull(vm.uiState.value.photoPreviewUri)
        assertEquals(
            "https://firebasestorage.googleapis.com/v0/b/demo/o/avatar_v2.jpg?alt=media",
            vm.uiState.value.user?.photoUrl
        )

        // 3. QRIS failure & success retry
        repo.qrisUploadResultFactory = {
            Result.failure(
                MediaUploadException(
                    message = "Lokasi/bucket kode QRIS di Firebase Storage tidak ditemukan (StorageException errorCode=-13010, HTTP 404).",
                    storageErrorCode = StorageException.ERROR_OBJECT_NOT_FOUND,
                    httpStatusCode = 404
                )
            )
        }
        vm.onQrisPhotoSelected(imageUri)
        vm.confirmQrisUpload(context, imageUri)
        waitUntilIdleWithIo { !vm.uiState.value.isUploadingQris && vm.uiState.value.qrisError != null }

        assertNotNull(vm.uiState.value.qrisPreviewUri)
        assertTrue(vm.uiState.value.qrisError.orEmpty().contains("errorCode=-13010"))

        repo.qrisUploadResultFactory = {
            Result.success("https://firebasestorage.googleapis.com/v0/b/demo/o/qris_v2.jpg?alt=media")
        }
        vm.confirmQrisUpload(context, imageUri)
        waitUntilIdleWithIo { !vm.uiState.value.isUploadingQris && vm.uiState.value.qrisPreviewUri == null }

        assertTrue(repo.recordedQrisProgress.isNotEmpty())
        assertEquals(1f, repo.recordedQrisProgress.last(), 0.001f)
        assertNull(vm.uiState.value.qrisError)
        assertNull(vm.uiState.value.qrisPreviewUri)
        assertTrue(vm.uiState.value.user?.hasQris == true)
        assertEquals(
            "https://firebasestorage.googleapis.com/v0/b/demo/o/qris_v2.jpg?alt=media",
            vm.uiState.value.user?.qrisImageUrl
        )
    }

    @Test
    fun profileScreenDisplaysInlineErrorCodeInPreviewDialogWhenUploadFails() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageUri = createTempImageFileUri(context, "dialog_err.jpg")
        val repo = FakeUploadUserRepository()
        repo.profileUploadResultFactory = {
            Result.failure(
                MediaUploadException(
                    message = "Bucket Firebase Storage belum tersedia (StorageException errorCode=-13011, HTTP 404).",
                    storageErrorCode = StorageException.ERROR_BUCKET_NOT_FOUND,
                    httpStatusCode = 404
                )
            )
        }
        repo.qrisUploadResultFactory = {
            Result.failure(
                MediaUploadException(
                    message = "Akses upload kode QRIS ditolak (StorageException errorCode=-13021, HTTP 403).",
                    storageErrorCode = StorageException.ERROR_NOT_AUTHORIZED,
                    httpStatusCode = 403
                )
            )
        }

        val vm = ProfileViewModel(repo)
        composeTestRule.setContent {
            JastiPresTheme {
                ProfileScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Open photo preview dialog and click Save -> error appears inline inside dialog
        vm.onProfilePhotoSelected(imageUri)
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_upload_profile_photo_button").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            testDispatcher.scheduler.advanceUntilIdle()
            vm.uiState.value.photoError != null && !vm.uiState.value.isUploadingPhoto
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_photo_dialog_error")
            .assertIsDisplayed()
            .assertTextContains("errorCode=-13011", substring = true)
        composeTestRule.onNodeWithText("Coba Lagi").assertIsDisplayed()

        vm.dismissPhotoPreview()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        // Open QRIS preview dialog and click Save -> error appears inline inside dialog
        vm.onQrisPhotoSelected(imageUri)
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_upload_qris_button").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            testDispatcher.scheduler.advanceUntilIdle()
            vm.uiState.value.qrisError != null && !vm.uiState.value.isUploadingQris
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("qris_upload_dialog_error")
            .assertIsDisplayed()
            .assertTextContains("errorCode=-13021", substring = true)
        composeTestRule.onNodeWithText("Coba Lagi").assertIsDisplayed()
    }

    @Test
    fun uploadedProfilePhotoUpdatesAcrossHomeOrdersExploreAndMessagesViewModels() = runTest(testDispatcher) {
        val currentUid = "usr_1"
        val userRepo = FakeUploadUserRepository(
            userId = currentUid,
            initialMode = UserMode.JASTIPER,
            initialPhotoUrl = null
        )
        val baseRepo = JastipDataRepositoryImpl()
        val dataRepo = object : com.jastipresu.data.repository.JastipDataRepository by baseRepo {
            override fun getActiveJastipers() = kotlinx.coroutines.flow.flowOf(
                listOf(
                    com.jastipresu.domain.model.ActiveJastiper(
                        id = currentUid,
                        tripId = "trip_usr_1",
                        name = "Fayruz Novarendi",
                        headingTo = "AEON Mall Deltamas",
                        destinationId = "spot_aeon",
                        jastiperPhotoUrl = null
                    )
                )
            )
        }

        val order = dataRepo.createJastipOrder(
            jastiperId = currentUid,
            jastiperName = "Fayruz Novarendi",
            tripId = "trip_1",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas",
            itemName = "Onigiri Salmon",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH,
            jastipFee = "Rp 5.000",
            jastiperPhotoUrl = null,
            buyerPhotoUrl = null
        )
        dataRepo.getOrCreateConversation(
            otherUserId = currentUid,
            otherUserName = "Fayruz Novarendi",
            orderContext = "Order #${order.id}",
            relatedOrderId = order.id,
            otherUserPhotoUrl = null
        )

        val homeVm = HomeViewModel(userRepo, dataRepo)
        val ordersVm = OrdersViewModel(userRepo, dataRepo)
        val exploreVm = ExploreViewModel(dataRepo, userRepo)
        val messagesVm = MessagesViewModel(dataRepo, userRepo)
        advanceUntilIdle()

        val uploadedUrl = "https://firebasestorage.googleapis.com/v0/b/demo/o/users%2Fusr_1%2Fprofile%2Favatar.jpg?alt=media&token=live123"
        userRepo.userFlow.value = userRepo.userFlow.value?.copy(photoUrl = uploadedUrl)
        advanceUntilIdle()

        assertEquals(uploadedUrl, homeVm.uiState.value.user?.photoUrl)
        assertEquals(uploadedUrl, homeVm.uiState.value.allOrders.first { it.id == order.id }.jastiperPhotoUrl)
        assertEquals(uploadedUrl, ordersVm.uiState.value.allOrders.first { it.id == order.id }.jastiperPhotoUrl)
        assertEquals(uploadedUrl, exploreVm.uiState.value.activeJastipers.first { it.id == currentUid }.jastiperPhotoUrl)
        assertEquals(uploadedUrl, messagesVm.uiState.value.conversations.first { it.participantId == currentUid }.participantPhotoUrl)

        // Deleting photo clears it cleanly everywhere too
        userRepo.deleteProfilePhoto()
        advanceUntilIdle()

        assertNull(homeVm.uiState.value.user?.photoUrl)
        assertNull(homeVm.uiState.value.allOrders.first { it.id == order.id }.jastiperPhotoUrl)
        assertNull(ordersVm.uiState.value.allOrders.first { it.id == order.id }.jastiperPhotoUrl)
        assertNull(exploreVm.uiState.value.activeJastipers.first { it.id == currentUid }.jastiperPhotoUrl)
        assertNull(messagesVm.uiState.value.conversations.first { it.participantId == currentUid }.participantPhotoUrl)
    }

    @Test
    fun failedProfilePhotoOrQrisUploadPreservesExistingUrlsWithoutOverwriting() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageUri = createTempImageFileUri(context, "preserve_existing.jpg")
        val existingPhoto = "https://firebasestorage.googleapis.com/v0/b/demo/o/existing_avatar.jpg?alt=media"
        val existingQris = "https://firebasestorage.googleapis.com/v0/b/demo/o/existing_qris.jpg?alt=media"

        val repo = FakeUploadUserRepository(initialPhotoUrl = existingPhoto).apply {
            userFlow.value = userFlow.value?.copy(qrisImageUrl = existingQris, hasQris = true)
            profileUploadResultFactory = {
                Result.failure(
                    MediaUploadException(
                        message = "Upload gagal (StorageException errorCode=-13021, HTTP 403).",
                        storageErrorCode = StorageException.ERROR_NOT_AUTHORIZED,
                        httpStatusCode = 403
                    )
                )
            }
            qrisUploadResultFactory = {
                Result.failure(
                    MediaUploadException(
                        message = "Upload QRIS gagal (StorageException errorCode=-13010, HTTP 404).",
                        storageErrorCode = StorageException.ERROR_OBJECT_NOT_FOUND,
                        httpStatusCode = 404
                    )
                )
            }
        }
        val vm = ProfileViewModel(repo)
        advanceUntilIdle()

        fun waitUntilIdleWithIo(condition: () -> Boolean) {
            val deadline = System.currentTimeMillis() + 5_000L
            while (!condition() && System.currentTimeMillis() < deadline) {
                advanceUntilIdle()
                Thread.sleep(20)
            }
            advanceUntilIdle()
        }

        vm.onProfilePhotoSelected(imageUri)
        vm.confirmProfilePhotoUpload(context, imageUri)
        waitUntilIdleWithIo { !vm.uiState.value.isUploadingPhoto && vm.uiState.value.photoError != null }

        assertEquals(existingPhoto, repo.userFlow.value?.photoUrl)
        assertEquals(existingPhoto, vm.uiState.value.user?.photoUrl)

        vm.onQrisPhotoSelected(imageUri)
        vm.confirmQrisUpload(context, imageUri)
        waitUntilIdleWithIo { !vm.uiState.value.isUploadingQris && vm.uiState.value.qrisError != null }

        assertEquals(existingQris, repo.userFlow.value?.qrisImageUrl)
        assertTrue(repo.userFlow.value?.hasQris == true)
        assertEquals(existingQris, vm.uiState.value.user?.qrisImageUrl)
        assertTrue(vm.uiState.value.user?.hasQris == true)
    }
}
