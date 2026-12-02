package com.jastipresu

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.FirestoreJastipRepository
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.ChatMessage
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.ProfileScreen
import com.jastipresu.ui.theme.JastiPresTheme
import com.jastipresu.viewmodel.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp-xxhdpi")
class Phase415G1PhysicalRegressionsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakeRegressionsUserRepository(
        initialMode: UserMode = UserMode.BUYER,
        initialPhotoUrl: String? = null,
        initialQrisUrl: String? = "https://res.cloudinary.com/eus77ztk/image/upload/v1/qris_saved.png",
        initialFeeAmount: Long = 10000L,
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = "usr_415g1",
                fullName = "Nabila Maharani",
                studentEmail = "nabila.maharani@student.president.ac.id",
                major = "Information Systems",
                batch = "2024",
                campus = "Jababeka Campus",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.NBH,
                defaultJastipFee = AccountMediaUtils.formatRupiah(initialFeeAmount),
                defaultJastipFeeAmount = initialFeeAmount,
                photoUrl = initialPhotoUrl,
                qrisImageUrl = initialQrisUrl,
                hasQris = !initialQrisUrl.isNullOrBlank()
            )
        )
        val addressesFlow = MutableStateFlow(
            listOf(
                UserAddress(
                    id = "addr_g1",
                    userId = "usr_415g1",
                    label = "Kos Pusaka",
                    recipientName = "Nabila",
                    phoneNumber = "081234567890",
                    fullAddress = "Jl. Industri Raya No. 7",
                    isPrimary = true
                )
            )
        )
        var signOutCount = 0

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
        override fun signOut() {
            signOutCount++
        }

        override suspend fun deleteProfilePhoto(): Result<Unit> {
            userFlow.value = userFlow.value?.copy(photoUrl = null)
            return Result.success(Unit)
        }

        override fun getUserAddresses(): Flow<List<UserAddress>> = addressesFlow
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
    fun bug007_splashDrawableUsesOfficialLauncherLogoAssetWithoutTouchingLauncherIcons() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val splashDrawable = ContextCompat.getDrawable(context, R.drawable.ic_jastipku_splash)
        assertNotNull("Splash drawable must resolve", splashDrawable)
        assertTrue(
            "Splash drawable must be LayerDrawable backing + official launcher artwork",
            splashDrawable is LayerDrawable
        )
        val splashLayers = splashDrawable as LayerDrawable
        assertEquals(2, splashLayers.numberOfLayers)

        val officialIcon = ContextCompat.getDrawable(context, R.drawable.img_app_launcher_icon)
        assertNotNull(officialIcon)

        // Launcher adaptive icon layers remain intact
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_background))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_monochrome))
    }

    @Test
    fun bug008_cloudinaryUploadIsCachedAcrossFirestoreRetryAndNotReUploaded() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val cloudinaryUploadCount = AtomicInteger(0)
        val repo = FirestoreJastipRepository(
            firestoreProvider = {
                FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            },
            auth = FirebaseAuth.getInstance(),
            chatImageUploader = { _, fileName, _, onProgress ->
                val count = cloudinaryUploadCount.incrementAndGet()
                onProgress(0.8f)
                Result.success("https://res.cloudinary.com/eus77ztk/image/upload/v$count/$fileName")
            }
        )

        val validJpegBytes = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
            0, 16, 'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0, 1
        )
        val convId = "conv_retry_test"
        val msgId = "img_retry_1"

        // Attempt 1: Cloudinary upload succeeds, Firestore WriteBatch fails with PERMISSION_DENIED
        val attempt1 = repo.executeCachedChatImageSend(
            conversationId = convId,
            messageId = msgId,
            imageBytes = validJpegBytes,
            onProgress = {},
            persistMessage = { url, path ->
                assertEquals("cloudinary://eus77ztk/jastipu/chat_$msgId", path)
                assertTrue(url.contains("chat_$msgId.jpg"))
                Result.failure(
                    AccountMediaUtils.formatFirestoreUploadException(
                        FirebaseFirestoreException("PERMISSION_DENIED", FirebaseFirestoreException.Code.PERMISSION_DENIED),
                        "foto chat"
                    )
                )
            }
        )
        assertTrue(attempt1.isFailure)
        assertEquals("Cloudinary should be called exactly once on attempt 1", 1, cloudinaryUploadCount.get())

        // Attempt 2: Retry same messageId -> Cloudinary MUST NOT be called again
        val attempt2 = repo.executeCachedChatImageSend(
            conversationId = convId,
            messageId = msgId,
            imageBytes = validJpegBytes,
            onProgress = {},
            persistMessage = { url, path ->
                Result.success(
                    ChatMessage(
                        id = msgId,
                        messageId = msgId,
                        conversationId = convId,
                        senderId = "u1",
                        receiverId = "u2",
                        messageType = ChatMessage.TYPE_IMAGE,
                        imageUrl = url,
                        storagePath = path,
                        status = ChatMessage.STATUS_SENT
                    )
                )
            }
        )
        assertTrue(attempt2.isSuccess)
        assertEquals(
            "Retry after Firestore failure must NOT re-upload to Cloudinary",
            1,
            cloudinaryUploadCount.get()
        )
        assertEquals(
            "https://res.cloudinary.com/eus77ztk/image/upload/v1/chat_$msgId.jpg",
            attempt2.getOrThrow().imageUrl
        )

        // New messageId gets a fresh upload normally (cache was cleaned after attempt2)
        val attempt3 = repo.executeCachedChatImageSend(
            conversationId = convId,
            messageId = "img_fresh_2",
            imageBytes = validJpegBytes,
            onProgress = {},
            persistMessage = { url, path ->
                Result.success(
                    ChatMessage(
                        id = "img_fresh_2",
                        messageId = "img_fresh_2",
                        conversationId = convId,
                        messageType = ChatMessage.TYPE_IMAGE,
                        imageUrl = url,
                        storagePath = path,
                        status = ChatMessage.STATUS_SENT
                    )
                )
            }
        )
        assertTrue(attempt3.isSuccess)
        assertEquals(2, cloudinaryUploadCount.get())
        repo.dispose()
    }

    @Test
    fun bug009_jastiperSettingsHiddenInBuyerModeAndRestoredInJastiperModeWithoutDataLoss() {
        val repo = FakeRegressionsUserRepository(
            initialMode = UserMode.BUYER,
            initialQrisUrl = "https://res.cloudinary.com/eus77ztk/image/upload/v1/qris_saved.png",
            initialFeeAmount = 12000L
        )
        val vm = ProfileViewModel(repo)

        composeTestRule.setContent {
            JastiPresTheme {
                ProfileScreen(viewModel = vm, showBackground = false)
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        // In BUYER mode, both Tarif Jastip Default and QRIS Jastiper MUST be hidden
        composeTestRule.onNodeWithText("Mode Buyer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("jastiper_fee_settings_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("jastiper_qris_settings_card").assertDoesNotExist()
        composeTestRule.onNodeWithText("Tarif Jastip Default").assertDoesNotExist()
        composeTestRule.onNodeWithText("QRIS Jastiper").assertDoesNotExist()

        // Switch BUYER -> JASTIPER: both sections appear with previously saved fee and QRIS preserved
        composeTestRule.onNodeWithTag("mode_toggle_switch").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Mode Jastiper").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("jastiper_fee_settings_card"))
        composeTestRule.onNodeWithTag("jastiper_fee_settings_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Saat ini: Rp 12.000").assertIsDisplayed()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("jastiper_qris_settings_card"))
        composeTestRule.onNodeWithTag("jastiper_qris_settings_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_qris_thumbnail").assertIsDisplayed()

        // Switch JASTIPER -> BUYER again: sections hide cleanly while underlying User data stays intact
        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("mode_toggle_switch"))
        composeTestRule.onNodeWithTag("mode_toggle_switch").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("jastiper_fee_settings_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("jastiper_qris_settings_card").assertDoesNotExist()
        assertEquals(12000L, repo.userFlow.value?.defaultJastipFeeAmount)
        assertEquals(
            "https://res.cloudinary.com/eus77ztk/image/upload/v1/qris_saved.png",
            repo.userFlow.value?.qrisImageUrl
        )
    }

    @Test
    fun bug010_onlySingleUbahFotoPillControlExistsAndHandlesDialogAndDeleteFallback() {
        val repo = FakeRegressionsUserRepository(
            initialMode = UserMode.BUYER,
            initialPhotoUrl = "https://res.cloudinary.com/eus77ztk/image/upload/v1/avatar.jpg"
        )
        val vm = ProfileViewModel(repo)

        composeTestRule.setContent {
            JastiPresTheme {
                ProfileScreen(viewModel = vm, showBackground = false)
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        // Duplicate avatar camera overlay is removed; single Ubah Foto pill remains
        composeTestRule.onNodeWithTag("profile_avatar_edit_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_edit_photo_pill_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Foto Profil Mahasiswa").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pick_profile_photo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("delete_profile_photo_button").assertIsDisplayed().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        // Fallback avatar remains intact cleanly without photoUrl
        assertEquals(null, repo.userFlow.value?.photoUrl)
        composeTestRule.onNodeWithText("Belum ada foto profil").assertIsDisplayed()
    }

    @Test
    fun bug011_bottomSettingsAndSignOutClearFloatingBottomNavAtHighFontScaleOnNarrowScreen() {
        val repo = FakeRegressionsUserRepository(initialMode = UserMode.JASTIPER)
        val vm = ProfileViewModel(repo)

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.5f)
            ) {
                JastiPresTheme {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ProfileScreen(viewModel = vm, showBackground = false)
                        // Simulate FloatingBottomNavBar footprint at bottom (~96dp tall)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(96.dp)
                                .background(Color.Black.copy(alpha = 0.1f))
                                .testTag("simulated_bottom_nav_overlay")
                        )
                    }
                }
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_sign_out_button"))
        composeTestRule.waitForIdle()

        val signOutBounds = composeTestRule.onNodeWithTag("profile_sign_out_button").fetchSemanticsNode().boundsInRoot
        val navBarBounds = composeTestRule.onNodeWithTag("simulated_bottom_nav_overlay").fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Sign-out card bottom (${signOutBounds.bottom}) must clear above floating bottom nav top (${navBarBounds.top})",
            signOutBounds.bottom <= navBarBounds.top
        )

        composeTestRule.onNodeWithTag("profile_sign_out_button").assertIsDisplayed().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, repo.signOutCount)
    }
}
