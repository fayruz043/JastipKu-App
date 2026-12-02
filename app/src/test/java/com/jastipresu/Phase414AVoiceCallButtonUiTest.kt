package com.jastipresu

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.repository.VoiceCallRepository
import com.jastipresu.domain.model.CallStatus
import com.jastipresu.domain.model.Conversation
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.domain.model.VoiceCallSession
import com.jastipresu.domain.model.WebRtcIceCandidateModel
import com.jastipresu.ui.MessagesScreen
import com.jastipresu.ui.theme.JastiPresTheme
import com.jastipresu.viewmodel.MessagesViewModel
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp-xxhdpi")
class Phase414AVoiceCallButtonUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeUserRepository(
        uid: String = "buyer_1",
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
        initialConversations: List<Conversation>
    ) : JastipDataRepository by JastipDataRepositoryImpl() {
        private val convFlow = MutableStateFlow(initialConversations)
        override fun getConversations(): Flow<List<Conversation>> = convFlow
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
                id = "call_1",
                callId = "call_1",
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
    fun voiceCallButton_isVisibleOnSmallScreen_forBuyerAndJastiper_withoutOrder() {
        val validConversation = Conversation(
            id = "conv_buyer_1_jastiper_2",
            participantId = "jastiper_2",
            participantName = "Nabila Maharani Putri",
            orderContext = "AEON Mall Deltamas",
            relatedOrderId = null,
            participantIds = listOf("buyer_1", "jastiper_2"),
            latestMessage = "Halo kak",
            timestamp = "10:15"
        )

        val userRepo = FakeUserRepository(uid = "buyer_1", mode = UserMode.BUYER)
        val chatRepo = FakeChatRepository(listOf(validConversation))
        val messagesVm = MessagesViewModel(chatRepo, userRepo)
        val voiceCallVm = VoiceCallViewModel(FakeVoiceCallRepository())
        messagesVm.openConversation(validConversation)

        composeTestRule.setContent {
            JastiPresTheme {
                MessagesScreen(
                    viewModel = messagesVm,
                    voiceCallViewModel = voiceCallVm
                )
            }
        }
        composeTestRule.waitForIdle()

        // Must be visible and clickable in Buyer mode even on a narrow 320dp screen and without relatedOrderId
        composeTestRule.onNodeWithTag("voice_call_button")
            .assertIsDisplayed()
            .assertHasClickAction()
        composeTestRule.onNodeWithContentDescription("Panggilan Suara")
            .assertIsDisplayed()

        // Switching active user mode to JASTIPER must keep the call button visible
        userRepo.userFlow.value = userRepo.userFlow.value?.copy(currentMode = UserMode.JASTIPER)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_call_button")
            .assertIsDisplayed()
            .assertHasClickAction()
    }

    @Test
    fun voiceCallButton_isHidden_whenConversationLacksSecondParticipant() {
        val invalidConversation = Conversation(
            id = "conv_invalid",
            participantId = "",
            participantName = "Unknown",
            participantIds = listOf("buyer_1"),
            latestMessage = "",
            timestamp = "10:15"
        )

        val userRepo = FakeUserRepository(uid = "buyer_1", mode = UserMode.BUYER)
        val chatRepo = FakeChatRepository(listOf(invalidConversation))
        val messagesVm = MessagesViewModel(chatRepo, userRepo)
        val voiceCallVm = VoiceCallViewModel(FakeVoiceCallRepository())
        messagesVm.openConversation(invalidConversation)

        composeTestRule.setContent {
            JastiPresTheme {
                MessagesScreen(
                    viewModel = messagesVm,
                    voiceCallViewModel = voiceCallVm
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_call_button").assertDoesNotExist()
    }

    @Test
    fun incomingCall_displaysVoiceCallOverlayWithAcceptAndRejectButtons() {
        val validConversation = Conversation(
            id = "conv_buyer_1_jastiper_2",
            participantId = "jastiper_2",
            participantName = "Nabila Maharani",
            participantIds = listOf("buyer_1", "jastiper_2")
        )
        val userRepo = FakeUserRepository(uid = "buyer_1", mode = UserMode.BUYER)
        val chatRepo = FakeChatRepository(listOf(validConversation))
        val callRepo = FakeVoiceCallRepository()
        val messagesVm = MessagesViewModel(chatRepo, userRepo)
        val voiceCallVm = VoiceCallViewModel(callRepo)

        composeTestRule.setContent {
            JastiPresTheme {
                MessagesScreen(
                    viewModel = messagesVm,
                    voiceCallViewModel = voiceCallVm
                )
            }
        }
        composeTestRule.waitForIdle()

        callRepo.incomingCallsFlow.value = VoiceCallSession(
            id = "call_incoming_1",
            callId = "call_incoming_1",
            conversationId = validConversation.id,
            callerId = "jastiper_2",
            callerName = "Nabila Maharani",
            calleeId = "buyer_1",
            calleeName = "Fayruz Novarendi",
            status = CallStatus.OFFERING,
            participantIds = listOf("jastiper_2", "buyer_1")
        )
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_call_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("call_accept_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("call_reject_button").assertIsDisplayed()
    }
}
