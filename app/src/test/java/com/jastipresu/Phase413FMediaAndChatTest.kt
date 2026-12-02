package com.jastipresu

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.storage.StorageException
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.data.util.MediaUploadException
import com.jastipresu.domain.model.ChatMessage
import com.jastipresu.domain.model.Conversation
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.MessagesScreen
import com.jastipresu.ui.theme.JastiPresTheme
import com.jastipresu.viewmodel.MessagesViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class Phase413FMediaAndChatTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakeStudentUserRepository(
        val uid: String = "buyer_1",
        val fullName: String = "Fayruz Novarendi",
        mode: UserMode = UserMode.BUYER,
        photoUrl: String? = null,
        qrisUrl: String? = null,
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = uid,
                fullName = fullName,
                studentEmail = "$uid@student.president.ac.id",
                currentMode = mode,
                defaultDropOff = DropOffLocation.SBH,
                photoUrl = photoUrl,
                qrisImageUrl = qrisUrl,
                hasQris = !qrisUrl.isNullOrBlank()
            )
        )

        override fun getCurrentUser(): Flow<User?> = userFlow
        override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
        override fun isUserSignedIn(): Boolean = true
        override fun toggleUserMode() {}
        override fun updateDefaultDropOff(location: DropOffLocation) {}
        override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = AuthResult.Success
        override fun signOut() {}
    }

    private class SharedCloudChatRepository : JastipDataRepository by JastipDataRepositoryImpl() {
        val conversationsFlow = MutableStateFlow(
            listOf(
                Conversation(
                    id = "conv_buyer1_jastiper2",
                    participantId = "jastiper_2",
                    participantName = "Nabila Maharani",
                    orderContext = "AEON Mall Deltamas",
                    relatedOrderId = "JP-413F",
                    participantIds = listOf("buyer_1", "jastiper_2"),
                    latestMessage = "Siap kak, otw mall",
                    timestamp = "10:00",
                    timestampEpoch = 1730000000000L
                )
            )
        )
        val cloudMessagesFlow = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
        val uploadAttempts = mutableListOf<Pair<String, ByteArray>>()
        var activeSenderId: String = "buyer_1"
        var activeSenderName: String = "Fayruz Novarendi"
        var imageUploadBehavior: suspend (
            conversationId: String,
            messageId: String,
            bytes: ByteArray,
            onProgress: (Float) -> Unit
        ) -> Result<String> = { convId, msgId, _, onProgress ->
            onProgress(0.25f)
            onProgress(0.8f)
            onProgress(1f)
            Result.success(
                "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0555510710.firebasestorage.app/o/conversations%2F$convId%2Fimages%2F$msgId.jpg?alt=media&token=tok_$msgId"
            )
        }

        override fun getConversations(): Flow<List<Conversation>> = conversationsFlow

        override fun getChatMessages(conversationId: String): Flow<List<ChatMessage>> =
            cloudMessagesFlow.map { map ->
                map[conversationId].orEmpty().map { msg ->
                    msg.copy(isFromMe = msg.senderId == activeSenderId)
                }
            }

        override suspend fun sendImageMessage(
            conversationId: String,
            messageId: String,
            imageBytes: ByteArray,
            caption: String,
            createdAt: Long,
            onProgress: (Float) -> Unit
        ): Result<ChatMessage> {
            uploadAttempts.add(messageId to imageBytes)
            val urlResult = imageUploadBehavior(conversationId, messageId, imageBytes, onProgress)
            if (urlResult.isFailure) {
                return Result.failure(urlResult.exceptionOrNull()!!)
            }
            val downloadUrl = urlResult.getOrThrow()
            val storagePath = "conversations/$conversationId/images/$messageId.jpg"
            val existing = cloudMessagesFlow.value[conversationId].orEmpty()
                .firstOrNull { it.messageId == messageId || it.id == messageId }
            if (existing != null) {
                return Result.success(existing.copy(isFromMe = existing.senderId == activeSenderId))
            }

            val conv = conversationsFlow.value.first { it.id == conversationId }
            val receiverId = conv.participantIds.firstOrNull { it != activeSenderId }.orEmpty()
            val message = ChatMessage(
                id = messageId,
                conversationId = conversationId,
                senderName = activeSenderName,
                text = caption.trim(),
                timestamp = "10:05",
                isFromMe = true,
                senderId = activeSenderId,
                receiverId = receiverId,
                timestampEpoch = createdAt,
                messageId = messageId,
                messageType = ChatMessage.TYPE_IMAGE,
                imageUrl = downloadUrl,
                storagePath = storagePath,
                createdAt = createdAt,
                status = ChatMessage.STATUS_SENT
            )
            cloudMessagesFlow.value = cloudMessagesFlow.value + (
                conversationId to (cloudMessagesFlow.value[conversationId].orEmpty() + message)
            )
            return Result.success(message)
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

    private fun createTempJpegUri(context: Context, fileName: String = "product_receipt.jpg"): Uri {
        val dir = File(context.cacheDir, "chat_test_images").apply { mkdirs() }
        val file = File(dir, fileName)
        val bitmap = Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        bitmap.recycle()
        return Uri.fromFile(file)
    }

    @Test
    fun storageExceptionFormatterDistinguishes13010UploadVsGetDownloadUrlAnd13011Bucket() {
        val ex404 = StorageException.fromExceptionAndHttpCode(Exception("Not Found"), 404)!!
        assertEquals(StorageException.ERROR_OBJECT_NOT_FOUND, ex404.errorCode)

        val uploadStage = AccountMediaUtils.formatStorageException(
            error = ex404,
            targetLabel = "foto profil",
            stage = "upload",
            bucket = "gen-lang-client-0555510710.firebasestorage.app",
            objectPath = "users/u1/profile/avatar.jpg"
        )
        assertTrue(uploadStage.message!!.contains("errorCode=-13010"))
        assertTrue(uploadStage.message!!.contains("HTTP 404"))
        assertTrue(uploadStage.message!!.contains("gen-lang-client-0555510710.firebasestorage.app"))
        assertTrue(uploadStage.message!!.contains("users/u1/profile/avatar.jpg"))
        assertTrue(uploadStage.message!!.contains("belum diaktifkan"))

        val downloadUrlStage = AccountMediaUtils.formatStorageException(
            error = ex404,
            targetLabel = "kode QRIS",
            stage = "getDownloadUrl",
            bucket = "gen-lang-client-0555510710.firebasestorage.app",
            objectPath = "users/u1/qris/qris.jpg"
        )
        assertTrue(downloadUrlStage.message!!.contains("errorCode=-13010"))
        assertTrue(downloadUrlStage.message!!.contains("download URL"))
        assertTrue(downloadUrlStage.message!!.contains("users/u1/qris/qris.jpg"))
    }

    @Test
    fun chatMessageModelSerializesAndParsesCanonicalImageFieldsAndTimestampFormats() {
        val rawMsg = ChatMessage(
            id = "img_1730001_ab",
            conversationId = "conv_1_2",
            senderName = "Nabila",
            text = "Struk belanja Alfamart",
            timestamp = "12:15",
            isFromMe = true,
            senderId = "uid_jastiper",
            receiverId = "uid_buyer",
            timestampEpoch = 1730001000000L,
            messageId = "img_1730001_ab",
            messageType = ChatMessage.TYPE_IMAGE,
            imageUrl = "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0555510710.firebasestorage.app/o/conversations%2Fconv_1_2%2Fimages%2Fimg_1730001_ab.jpg?alt=media",
            storagePath = "conversations/conv_1_2/images/img_1730001_ab.jpg",
            createdAt = 1730001000000L,
            status = ChatMessage.STATUS_SENT
        )

        val firestoreMap = rawMsg.toFirestoreMap().toMutableMap()
        assertEquals("img_1730001_ab", firestoreMap["messageId"])
        assertEquals("uid_jastiper", firestoreMap["senderId"])
        assertEquals("IMAGE", firestoreMap["messageType"])
        assertEquals(rawMsg.imageUrl, firestoreMap["imageUrl"])
        assertEquals("conversations/conv_1_2/images/img_1730001_ab.jpg", firestoreMap["storagePath"])
        assertEquals(1730001000000L, firestoreMap["createdAt"])
        assertEquals("SENT", firestoreMap["status"])

        // Ensure server-Timestamp createdAt parses back cleanly as well
        firestoreMap["createdAt"] = Timestamp(Date(1730001000000L))
        val parsedForBuyer = ChatMessage.fromFirestoreMap(firestoreMap, currentUserId = "uid_buyer")
        assertNotNull(parsedForBuyer)
        assertTrue(parsedForBuyer!!.isImageMessage)
        assertFalse(parsedForBuyer.isFromMe)
        assertEquals("img_1730001_ab", parsedForBuyer.messageId)
        assertEquals("IMAGE", parsedForBuyer.messageType)
        assertEquals(rawMsg.imageUrl, parsedForBuyer.imageUrl)
        assertEquals("conversations/conv_1_2/images/img_1730001_ab.jpg", parsedForBuyer.storagePath)
        assertEquals(1730001000000L, parsedForBuyer.createdAt)
        assertEquals("SENT", parsedForBuyer.status)
    }

    @Test
    fun chatImageUploadFailureSupportsIdempotentRetryWithoutDuplicatesAndBothSidesSeeRealImage() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = createTempJpegUri(context, "struk_nota.jpg")
        val cloudRepo = SharedCloudChatRepository()
        val buyerUserRepo = FakeStudentUserRepository(
            uid = "buyer_1",
            fullName = "Fayruz Novarendi",
            mode = UserMode.BUYER
        )
        val jastiperUserRepo = FakeStudentUserRepository(
            uid = "jastiper_2",
            fullName = "Nabila Maharani",
            mode = UserMode.JASTIPER
        )

        fun waitIo(condition: () -> Boolean) {
            val deadline = System.currentTimeMillis() + 5_000L
            while (!condition() && System.currentTimeMillis() < deadline) {
                advanceUntilIdle()
                Thread.sleep(20)
            }
            advanceUntilIdle()
        }

        // Open Buyer chat VM
        val buyerVm = MessagesViewModel(cloudRepo, buyerUserRepo)
        advanceUntilIdle()
        val conv = cloudRepo.conversationsFlow.value.first()
        buyerVm.openConversation(conv)
        advanceUntilIdle()

        // 1. Simulate Storage upload failure (network/error -13010)
        val storageEx = StorageException.fromExceptionAndHttpCode(Exception("Network lost"), 404)!!
        val formattedFailure = AccountMediaUtils.formatStorageException(
            error = storageEx,
            targetLabel = "gambar chat",
            stage = "upload",
            bucket = "gen-lang-client-0555510710.firebasestorage.app",
            objectPath = "conversations/conv_buyer1_jastiper2/images/test.jpg"
        )
        cloudRepo.imageUploadBehavior = { _, _, _, _ -> Result.failure(formattedFailure) }

        buyerVm.sendChatImage(context, uri, caption = "Struk belanja")
        waitIo {
            buyerVm.uiState.value.currentMessages.any { it.status == ChatMessage.STATUS_FAILED }
        }

        val failedList = buyerVm.uiState.value.currentMessages
        assertEquals("Must have exactly 1 pending failed image bubble (no duplicates)", 1, failedList.size)
        val failedMsg = failedList.first()
        assertEquals(ChatMessage.TYPE_IMAGE, failedMsg.messageType)
        assertEquals(ChatMessage.STATUS_FAILED, failedMsg.status)
        assertTrue(failedMsg.errorMessage.orEmpty().contains("errorCode=-13010"))
        assertTrue(cloudRepo.cloudMessagesFlow.value[conv.id].orEmpty().isEmpty())

        // 2. Retry succeeds reusing EXACT SAME messageId & storagePath without duplicates
        val recordedProgress = mutableListOf<Float>()
        cloudRepo.imageUploadBehavior = { cId, mId, _, onProgress ->
            recordedProgress.add(0.4f)
            onProgress(0.4f)
            recordedProgress.add(1f)
            onProgress(1f)
            Result.success(
                "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0555510710.firebasestorage.app/o/conversations%2F$cId%2Fimages%2F$mId.jpg?alt=media&token=ok"
            )
        }

        buyerVm.retryFailedImageMessage(context, failedMsg.messageId)
        waitIo {
            cloudRepo.cloudMessagesFlow.value[conv.id].orEmpty().size == 1 &&
                buyerVm.uiState.value.currentMessages.firstOrNull()?.status == ChatMessage.STATUS_SENT
        }

        assertEquals(2, cloudRepo.uploadAttempts.size)
        assertEquals(
            "Retry MUST reuse original messageId without creating duplicate message",
            failedMsg.messageId,
            cloudRepo.uploadAttempts[1].first
        )
        assertEquals("Must deduplicate optimistic & cloud stream into 1 bubble", 1, buyerVm.uiState.value.currentMessages.size)
        val sentMsg = buyerVm.uiState.value.currentMessages.first()
        assertEquals(ChatMessage.STATUS_SENT, sentMsg.status)
        assertEquals("conversations/${conv.id}/images/${failedMsg.messageId}.jpg", sentMsg.storagePath)
        assertNotNull(sentMsg.imageUrl)
        assertEquals("Struk belanja", sentMsg.text)

        // 3. Switch to Jastiper perspective: Jastiper receives Buyer's photo AND replies with receipt photo
        cloudRepo.activeSenderId = "jastiper_2"
        cloudRepo.activeSenderName = "Nabila Maharani"
        val jastiperVm = MessagesViewModel(cloudRepo, jastiperUserRepo)
        advanceUntilIdle()
        jastiperVm.openConversation(
            conv.copy(participantId = "buyer_1", participantName = "Fayruz Novarendi")
        )
        advanceUntilIdle()

        assertEquals(1, jastiperVm.uiState.value.currentMessages.size)
        val receivedByJastiper = jastiperVm.uiState.value.currentMessages.first()
        assertFalse(receivedByJastiper.isFromMe)
        assertEquals(sentMsg.imageUrl, receivedByJastiper.imageUrl)

        jastiperVm.sendChatImage(context, uri, caption = "Foto struk kasir")
        waitIo {
            cloudRepo.cloudMessagesFlow.value[conv.id].orEmpty().size == 2 &&
                jastiperVm.uiState.value.currentMessages.size == 2
        }

        // Verify Buyer also receives Jastiper's receipt photo cleanly
        cloudRepo.activeSenderId = "buyer_1"
        cloudRepo.activeSenderName = "Fayruz Novarendi"
        buyerVm.openConversation(conv)
        advanceUntilIdle()
        assertEquals(2, buyerVm.uiState.value.currentMessages.size)
        assertTrue(buyerVm.uiState.value.currentMessages.all { it.isImageMessage && it.status == ChatMessage.STATUS_SENT && !it.imageUrl.isNullOrBlank() })
    }

    @Test
    fun messagesScreenRendersRealImageBubblesProgressErrorRetryAndZoomModal() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = createTempJpegUri(context, "ui_bubble_test.jpg")
        val cloudRepo = SharedCloudChatRepository()
        val buyerUserRepo = FakeStudentUserRepository()
        val vm = MessagesViewModel(cloudRepo, buyerUserRepo)
        advanceUntilIdle()
        vm.openConversation(cloudRepo.conversationsFlow.value.first())
        advanceUntilIdle()

        val releaseGate = CompletableDeferred<Unit>()
        cloudRepo.imageUploadBehavior = { cId, mId, _, onProgress ->
            onProgress(0.45f)
            releaseGate.await()
            Result.failure(
                Exception("Cloudinary upload foto chat gagal (HTTP 404): Not Found")
            )
        }

        composeTestRule.setContent {
            JastiPresTheme {
                MessagesScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // 1. Trigger upload and verify progress UI is displayed while uploading
        vm.sendChatImage(context, uri, caption = "Produk A")
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            testDispatcher.scheduler.advanceUntilIdle()
            vm.uiState.value.currentMessages.any { it.status == ChatMessage.STATUS_UPLOADING }
        }
        val uploadingMsgId = vm.uiState.value.currentMessages.first { it.status == ChatMessage.STATUS_UPLOADING }.id
        composeTestRule.onNodeWithTag("chat_image_bubble_$uploadingMsgId").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_image_progress_$uploadingMsgId").assertIsDisplayed()

        // 2. Complete with failure and verify error overlay + retry button appear (and no fake placeholder text)
        releaseGate.complete(Unit)
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            testDispatcher.scheduler.advanceUntilIdle()
            vm.uiState.value.currentMessages.any { it.status == ChatMessage.STATUS_FAILED }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chat_image_error_$uploadingMsgId").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_image_retry_button_$uploadingMsgId").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_feedback_banner")
            .assertIsDisplayed()
            .assertTextContains("Cloudinary upload foto chat gagal", substring = true)
        composeTestRule.onNodeWithText("📷 Mengirim foto produk / struk pembelian").assertDoesNotExist()

        // 3. Configure retry to succeed and click "Coba Lagi"
        cloudRepo.imageUploadBehavior = { cId, mId, _, onProgress ->
            onProgress(1f)
            Result.success(
                "https://firebasestorage.googleapis.com/v0/b/demo/o/conversations%2F$cId%2Fimages%2F$mId.jpg?alt=media"
            )
        }
        composeTestRule.onNodeWithTag("chat_image_retry_button_$uploadingMsgId").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            testDispatcher.scheduler.advanceUntilIdle()
            vm.uiState.value.currentMessages.firstOrNull()?.status == ChatMessage.STATUS_SENT &&
                composeTestRule.onAllNodesWithTag("chat_image_error_$uploadingMsgId").fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.waitForIdle()

        // 4. Tap sent image bubble -> full-screen zoom modal appears and closes cleanly
        composeTestRule.onNodeWithTag("chat_image_bubble_$uploadingMsgId").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_image_zoom_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_image_zoom_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_image_zoom_dialog").assertDoesNotExist()
    }
}
