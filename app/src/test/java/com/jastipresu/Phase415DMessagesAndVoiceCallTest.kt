package com.jastipresu

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.repository.VoiceCallRepository
import com.jastipresu.domain.model.CallStatus
import com.jastipresu.domain.model.ChatMessage
import com.jastipresu.domain.model.Conversation
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.domain.model.VoiceCallSession
import com.jastipresu.domain.model.WebRtcIceCandidateModel
import com.jastipresu.ui.MessagesScreen
import com.jastipresu.ui.components.VoiceCallOverlay
import com.jastipresu.ui.theme.JastipKuTheme
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.VoiceCallUiState
import com.jastipresu.viewmodel.VoiceCallViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp-xxhdpi")
class Phase415DMessagesAndVoiceCallTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeUserRepository(
        uid: String = "buyer_415d",
        mode: UserMode = UserMode.BUYER
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = uid,
                fullName = "Fayruz Novarendi",
                studentEmail = "$uid@student.president.ac.id",
                currentMode = mode,
                defaultDropOff = DropOffLocation.SBH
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

    private class FakeChatRepository(
        initialConversations: List<Conversation>,
        private val messagesByConv: MutableMap<String, List<ChatMessage>> = mutableMapOf()
    ) : JastipDataRepository by JastipDataRepositoryImpl() {
        private val convFlow = MutableStateFlow(initialConversations)
        override fun getConversations(): Flow<List<Conversation>> = convFlow
        override fun getChatMessages(conversationId: String): Flow<List<ChatMessage>> =
            flowOf(messagesByConv[conversationId].orEmpty())
    }

    private class FakeVoiceCallRepository : VoiceCallRepository {
        val incomingCallsFlow = MutableStateFlow<VoiceCallSession?>(null)
        override fun observeIncomingCalls(currentUserId: String): Flow<VoiceCallSession?> = incomingCallsFlow
        override fun observeCall(conversationId: String, callId: String): Flow<VoiceCallSession?> = emptyFlow()
        override fun observeRemoteIceCandidates(
            conversationId: String,
            callId: String,
            excludeSenderId: String
        ): Flow<WebRtcIceCandidateModel> = emptyFlow()

        override suspend fun initiateCall(
            conversationId: String,
            calleeId: String,
            calleeName: String,
            calleePhotoUrl: String?,
            callerId: String,
            callerName: String,
            callerPhotoUrl: String?,
            sdpOffer: String
        ): Result<VoiceCallSession> = Result.success(
            VoiceCallSession(
                id = "call_415d",
                callId = "call_415d",
                conversationId = conversationId,
                callerId = callerId,
                callerName = callerName,
                calleeId = calleeId,
                calleeName = calleeName
            )
        )

        override suspend fun setRinging(conversationId: String, callId: String): Result<Unit> = Result.success(Unit)
        override suspend fun acceptCall(conversationId: String, callId: String, sdpAnswer: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun rejectCall(conversationId: String, callId: String, reason: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun endCall(
            conversationId: String,
            callId: String,
            durationSeconds: Int,
            reason: String
        ): Result<Unit> = Result.success(Unit)

        override suspend fun sendIceCandidate(
            conversationId: String,
            callId: String,
            candidate: WebRtcIceCandidateModel
        ): Result<Unit> = Result.success(Unit)

        override suspend fun recordCallHistoryMessage(call: VoiceCallSession): Result<Unit> = Result.success(Unit)
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun conversationListDisplaysEditorialHeaderSearchFiltersAndUnreadCountOnCompactPhone() {
        val conversations = listOf(
            Conversation(
                id = "conv_1",
                participantId = "jastiper_1",
                participantName = "Nabila Maharani",
                orderContext = "Order #JP-415D · AEON Mall",
                relatedOrderId = "JP-415D",
                participantIds = listOf("buyer_415d", "jastiper_1"),
                latestMessage = "Struk belanja sudah dikirim kak",
                timestamp = "14:22",
                unreadCount = 3
            )
        )

        val userRepo = FakeUserRepository()
        val chatRepo = FakeChatRepository(conversations)
        val messagesVm = MessagesViewModel(chatRepo, userRepo)
        val voiceCallVm = VoiceCallViewModel(FakeVoiceCallRepository())

        composeTestRule.setContent {
            JastipKuTheme {
                MessagesScreen(
                    viewModel = messagesVm,
                    voiceCallViewModel = voiceCallVm
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("messages_large_title").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pesan").assertIsDisplayed()
        composeTestRule.onNodeWithTag("messages_search_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("messages_filter_semua").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_item_conv_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_unread_conv_1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("14:22", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun chatHeaderKeepsVoiceCallButtonVisibleAndAccessibleWithFontScale130OnNarrowPhone() {
        val conv = Conversation(
            id = "conv_narrow",
            participantId = "jastiper_2",
            participantName = "Zahara Amalia Putri Mahasiswa PresUniv",
            orderContext = "Living Plaza Jababeka",
            relatedOrderId = "JP-901",
            participantIds = listOf("buyer_415d", "jastiper_2"),
            latestMessage = "Otw lobby SBH",
            timestamp = "09:40"
        )

        val messages = listOf(
            ChatMessage(
                id = "msg_call_done",
                conversationId = conv.id,
                senderName = "Fayruz Novarendi",
                text = "📞 Panggilan Suara (Terhubung · 01:15)",
                timestamp = "09:35",
                isFromMe = true,
                senderId = "buyer_415d",
                receiverId = "jastiper_2",
                attachmentType = "VOICE_CALL",
                attachmentSubtitle = "Durasi: 01:15",
                messageType = ChatMessage.TYPE_CALL,
                status = ChatMessage.STATUS_SENT,
                createdAt = 1000L
            ),
            ChatMessage(
                id = "msg_call_missed",
                conversationId = conv.id,
                senderName = "Zahara Amalia Putri Mahasiswa PresUniv",
                text = "📞 Panggilan Suara Tak Terjawab",
                timestamp = "09:38",
                isFromMe = false,
                senderId = "jastiper_2",
                receiverId = "buyer_415d",
                attachmentType = "VOICE_CALL",
                attachmentSubtitle = "Tidak terjawab",
                messageType = ChatMessage.TYPE_CALL,
                status = ChatMessage.STATUS_SENT,
                createdAt = 2000L
            )
        )

        val userRepo = FakeUserRepository()
        val chatRepo = FakeChatRepository(listOf(conv), mutableMapOf(conv.id to messages))
        val messagesVm = MessagesViewModel(chatRepo, userRepo)
        val voiceCallVm = VoiceCallViewModel(FakeVoiceCallRepository())
        messagesVm.openConversation(conv)

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                JastipKuTheme {
                    MessagesScreen(
                        viewModel = messagesVm,
                        voiceCallViewModel = voiceCallVm
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_call_button")
            .assertIsDisplayed()
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithContentDescription("Panggilan Suara").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_call_bubble_msg_call_done").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_call_bubble_msg_call_missed").assertIsDisplayed()
    }

    @Test
    fun voiceCallOverlayDisplaysConnectedControlsTimerAndInvokesMuteSpeakerEndCallbacks() {
        var muteToggled = false
        var speakerToggled = false
        var endedCall = false

        val activeSession = VoiceCallSession(
            id = "call_live",
            callId = "call_live",
            conversationId = "conv_1",
            callerId = "buyer_415d",
            callerName = "Fayruz Novarendi",
            calleeId = "jastiper_1",
            calleeName = "Nabila Maharani",
            status = CallStatus.CONNECTED,
            participantIds = listOf("buyer_415d", "jastiper_1")
        )

        val connectedState = VoiceCallUiState(
            activeCall = activeSession,
            isIncoming = false,
            isMuted = false,
            isSpeakerOn = false,
            callDurationSeconds = 75,
            connectionStatusText = "Terhubung",
            isConnecting = false,
            isCallActive = true
        )

        composeTestRule.setContent {
            JastipKuTheme {
                VoiceCallOverlay(
                    uiState = connectedState,
                    currentUserId = "buyer_415d",
                    onAcceptCall = {},
                    onRejectCall = {},
                    onEndCall = { endedCall = true },
                    onToggleMute = { muteToggled = true },
                    onToggleSpeaker = { speakerToggled = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_call_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("call_duration_timer").assertIsDisplayed()
        composeTestRule.onNodeWithText("01:15").assertIsDisplayed()

        composeTestRule.onNodeWithTag("call_mute_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("call_speaker_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("call_end_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(muteToggled)
        assertTrue(speakerToggled)
        assertTrue(endedCall)
    }
}
