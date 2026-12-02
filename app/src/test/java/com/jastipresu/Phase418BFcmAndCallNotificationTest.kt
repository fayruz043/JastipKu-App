package com.jastipresu

import com.google.firebase.firestore.FieldValue
import com.jastipresu.data.notification.AndroidLocalNotificationDispatcher
import com.jastipresu.data.notification.AppNotificationAction
import com.jastipresu.data.notification.FcmPayloadParser
import com.jastipresu.data.notification.FirestoreFcmTokenRepository
import com.jastipresu.data.notification.LocalNotificationDispatcher
import com.jastipresu.data.notification.NotificationCoordinationState
import com.jastipresu.data.notification.NotificationDeduplicator
import com.jastipresu.data.notification.NotificationIntentContract
import com.jastipresu.data.notification.ParsedFcmPayload
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.data.repository.VoiceCallRepository
import com.jastipresu.domain.model.CallStatus
import com.jastipresu.domain.model.VoiceCallSession
import com.jastipresu.domain.model.WebRtcIceCandidateModel
import com.jastipresu.viewmodel.VoiceCallViewModel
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase418BFcmAndCallNotificationTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeVoiceCallRepository(
        private val seededCall: VoiceCallSession?,
    ) : VoiceCallRepository {
        val callFlow = MutableStateFlow(seededCall)
        var ringingCalls = mutableListOf<Pair<String, String>>()
        var rejectedCalls = mutableListOf<Pair<String, String>>()

        override fun observeIncomingCalls(currentUserId: String): Flow<VoiceCallSession?> = flowOf(null)
        override fun observeCall(conversationId: String, callId: String): Flow<VoiceCallSession?> = callFlow
        override suspend fun getCall(conversationId: String, callId: String): VoiceCallSession? =
            seededCall?.takeIf { it.conversationId == conversationId && it.callId == callId }

        override fun observeRemoteIceCandidates(
            conversationId: String,
            callId: String,
            excludeSenderId: String,
        ): Flow<WebRtcIceCandidateModel> = flowOf()

        override suspend fun initiateCall(
            conversationId: String,
            calleeId: String,
            calleeName: String,
            calleePhotoUrl: String?,
            callerId: String,
            callerName: String,
            callerPhotoUrl: String?,
            sdpOffer: String,
        ): Result<VoiceCallSession> = Result.failure(UnsupportedOperationException())

        override suspend fun setRinging(conversationId: String, callId: String): Result<Unit> {
            ringingCalls.add(conversationId to callId)
            return Result.success(Unit)
        }

        override suspend fun acceptCall(conversationId: String, callId: String, sdpAnswer: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun rejectCall(conversationId: String, callId: String, reason: String): Result<Unit> {
            rejectedCalls.add(conversationId to callId)
            return Result.success(Unit)
        }

        override suspend fun endCall(conversationId: String, callId: String, durationSeconds: Int, reason: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun sendIceCandidate(conversationId: String, callId: String, candidate: WebRtcIceCandidateModel): Result<Unit> =
            Result.success(Unit)

        override suspend fun recordCallHistoryMessage(call: VoiceCallSession): Result<Unit> =
            Result.success(Unit)
    }

    private class RecordingNotificationDispatcher : LocalNotificationDispatcher {
        val cancelledCallIds = mutableListOf<String>()

        override fun notifyNewChatMessage(
            conversationId: String,
            senderName: String,
            messagePreview: String,
            preferences: NotificationPreferences,
        ): Boolean = true

        override fun notifyOrderStatusChanged(
            orderId: String,
            itemName: String,
            statusDisplayName: String,
            preferences: NotificationPreferences,
        ): Boolean = true

        override fun cancelIncomingCallNotification(callId: String) {
            cancelledCallIds.add(callId)
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        NotificationCoordinationState.isAppInForeground = false
        NotificationCoordinationState.activeChatConversationId = null
        NotificationCoordinationState.activeCallId = null
        NotificationCoordinationState.deduplicator.clear()
    }

    @After
    fun tearDown() {
        NotificationCoordinationState.deduplicator.clear()
        NotificationCoordinationState.activeCallId = null
        NotificationCoordinationState.activeChatConversationId = null
        NotificationCoordinationState.isAppInForeground = false
        Dispatchers.resetMain()
    }

    @Test
    fun parsePayload_handlesChatIncomingCallAndCallCancelled() {
        val chatPayload = FcmPayloadParser.parse(
            mapOf(
                "type" to FcmPayloadParser.TYPE_CHAT_MESSAGE,
                "recipientId" to "uid_buyer",
                "conversationId" to "conv_123",
                "messageId" to "msg_999",
                "senderId" to "uid_jastiper",
                "senderName" to "Zahara",
                "messagePreview" to "Sudah dibeli ya!",
                "sentAtEpoch" to "1730000001000"
            )
        )
        assertTrue(chatPayload is ParsedFcmPayload.ChatMessage)
        chatPayload as ParsedFcmPayload.ChatMessage
        assertEquals("uid_buyer", chatPayload.recipientId)
        assertEquals("conv_123", chatPayload.conversationId)
        assertEquals("msg_999", chatPayload.messageId)
        assertEquals(1730000001000L, chatPayload.sentAtEpoch)

        val incomingCall = FcmPayloadParser.parse(
            mapOf(
                "type" to FcmPayloadParser.TYPE_INCOMING_CALL,
                "recipientId" to "uid_buyer",
                "conversationId" to "conv_123",
                "callId" to "call_abc",
                "callerId" to "uid_jastiper",
                "callerName" to "Zahara",
                "sentAtEpoch" to "1730000002000"
            )
        )
        assertTrue(incomingCall is ParsedFcmPayload.IncomingCall)
        assertEquals("call_abc", (incomingCall as ParsedFcmPayload.IncomingCall).callId)

        val cancelledCall = FcmPayloadParser.parse(
            mapOf(
                "type" to FcmPayloadParser.TYPE_CALL_CANCELLED,
                "recipientId" to "uid_buyer",
                "conversationId" to "conv_123",
                "callId" to "call_abc",
                "callerName" to "Zahara",
                "reason" to "MISSED"
            )
        )
        assertTrue(cancelledCall is ParsedFcmPayload.CallCancelled)
        assertEquals("MISSED", (cancelledCall as ParsedFcmPayload.CallCancelled).reason)

        // Missing required fields or unknown type return null
        assertNull(FcmPayloadParser.parse(mapOf("type" to FcmPayloadParser.TYPE_INCOMING_CALL, "recipientId" to "uid_buyer", "conversationId" to "conv_123")))
        assertNull(FcmPayloadParser.parse(mapOf("type" to "UNKNOWN", "recipientId" to "uid_buyer", "conversationId" to "conv_123")))
    }

    @Test
    fun recipientAuthorization_rejectsNullWrongUidAndSelfSent() {
        assertTrue(FcmPayloadParser.isRecipientAuthorized("uid_buyer", "uid_buyer", "uid_jastiper"))
        assertFalse(FcmPayloadParser.isRecipientAuthorized(null, "uid_buyer", "uid_jastiper"))
        assertFalse(FcmPayloadParser.isRecipientAuthorized("", "uid_buyer", "uid_jastiper"))
        assertFalse(FcmPayloadParser.isRecipientAuthorized("uid_other", "uid_buyer", "uid_jastiper"))
        assertFalse(FcmPayloadParser.isRecipientAuthorized("uid_buyer", "uid_buyer", "uid_buyer"))
    }

    @Test
    fun intentContract_parsesDeepLinksAndRejectsMalformedExtras() {
        val openChat = NotificationIntentContract.parseAction(
            action = NotificationIntentContract.ACTION_OPEN_CHAT,
            conversationId = "conv_77",
            callId = null
        )
        assertEquals(AppNotificationAction.OpenChat("conv_77"), openChat)

        val viewCall = NotificationIntentContract.parseAction(
            action = NotificationIntentContract.ACTION_INCOMING_CALL_VIEW,
            conversationId = "conv_77",
            callId = "call_55"
        )
        assertEquals(AppNotificationAction.IncomingCall("conv_77", "call_55", autoAccept = false), viewCall)

        val acceptCall = NotificationIntentContract.parseAction(
            action = NotificationIntentContract.ACTION_INCOMING_CALL_ACCEPT,
            conversationId = "conv_77",
            callId = "call_55"
        )
        assertEquals(AppNotificationAction.IncomingCall("conv_77", "call_55", autoAccept = true), acceptCall)

        assertNull(NotificationIntentContract.parseAction(NotificationIntentContract.ACTION_OPEN_CHAT, "  ", null))
        assertNull(NotificationIntentContract.parseAction(NotificationIntentContract.ACTION_INCOMING_CALL_ACCEPT, "conv_77", ""))
        assertNull(NotificationIntentContract.parseAction("other.ACTION", "conv_77", "call_55"))
    }

    @Test
    fun deduplicator_preventsDoubleChatAndDismissedCallNotifications() {
        val dedup = NotificationDeduplicator(ttlMs = 120_000L)

        // Foreground inside same chat suppresses both local and FCM
        assertFalse(
            dedup.shouldShowChatNotification(
                conversationId = "conv_1",
                messageId = "msg_1",
                timestampEpoch = 1000L,
                fromFcm = false,
                isAppInForeground = true,
                activeChatConversationId = "conv_1",
                nowMs = 10_000L
            )
        )

        // Foreground FCM yields to local listener
        assertFalse(
            dedup.shouldShowChatNotification(
                conversationId = "conv_1",
                messageId = "msg_1",
                timestampEpoch = 1000L,
                fromFcm = true,
                isAppInForeground = true,
                activeChatConversationId = null,
                nowMs = 10_000L
            )
        )

        // Background FCM notifies once, then local listener with same messageId or timestamp is deduplicated
        assertTrue(
            dedup.shouldShowChatNotification(
                conversationId = "conv_1",
                messageId = "msg_2",
                timestampEpoch = 2000L,
                fromFcm = true,
                isAppInForeground = false,
                activeChatConversationId = null,
                nowMs = 11_000L
            )
        )
        assertFalse(
            dedup.shouldShowChatNotification(
                conversationId = "conv_1",
                messageId = "msg_2",
                timestampEpoch = 2000L,
                fromFcm = false,
                isAppInForeground = true,
                activeChatConversationId = null,
                nowMs = 12_000L
            )
        )
        // Same timestamp fallback even without messageId is also deduplicated
        assertFalse(
            dedup.shouldShowChatNotification(
                conversationId = "conv_1",
                messageId = null,
                timestampEpoch = 2000L,
                fromFcm = false,
                isAppInForeground = true,
                activeChatConversationId = null,
                nowMs = 12_500L
            )
        )

        // Incoming call shows once, suppresses repeats and dismissed calls, expires after TTL
        assertTrue(dedup.shouldShowIncomingCallNotification("call_1", activeCallId = null, isAppInForeground = false, nowMs = 20_000L))
        assertFalse(dedup.shouldShowIncomingCallNotification("call_1", activeCallId = null, isAppInForeground = false, nowMs = 21_000L))

        dedup.markCallDismissed("call_2", nowMs = 22_000L)
        assertTrue(dedup.isCallDismissed("call_2", nowMs = 25_000L))
        assertFalse(dedup.shouldShowIncomingCallNotification("call_2", activeCallId = null, isAppInForeground = false, nowMs = 25_000L))

        // After TTL, key expires cleanly
        assertTrue(dedup.shouldShowIncomingCallNotification("call_1", activeCallId = null, isAppInForeground = false, nowMs = 200_000L))
    }

    @Test
    fun fcmTokenPayload_matchesFirestoreRulesSchema() {
        val payload = FirestoreFcmTokenRepository.buildFcmTokenPayload(
            deviceId = " and_device_12345678 ",
            token = " token_abcdefghij_1234567890 "
        )
        assertEquals(setOf("token", "deviceId", "platform", "updatedAt"), payload.keys)
        assertEquals("and_device_12345678", payload["deviceId"])
        assertEquals("token_abcdefghij_1234567890", payload["token"])
        assertEquals("android", payload["platform"])
        assertEquals(FieldValue.serverTimestamp(), payload["updatedAt"])

        // Ensure notification IDs stay isolated across categories
        assertTrue(AndroidLocalNotificationDispatcher.chatNotificationId("conv_1") in 10_000..42_767)
        assertTrue(AndroidLocalNotificationDispatcher.orderNotificationId("ord_1") in 20_000..52_767)
        assertTrue(AndroidLocalNotificationDispatcher.callNotificationId("call_1") in 30_000..95_532)
        assertTrue(AndroidLocalNotificationDispatcher.missedCallNotificationId("call_1") in 50_000..82_767)
    }

    @Test
    fun voiceCallViewModel_handleNotificationCallAction_verifiesCalleeAndTerminalStates() = runBlocking {
        // 1. Valid OFFERING call activates incoming UI state, cancels notification, and marks RINGING
        val offeringCall = VoiceCallSession(
            id = "call_valid",
            callId = "call_valid",
            conversationId = "conv_1",
            callerId = "uid_caller",
            callerName = "Zahara",
            calleeId = "uid_callee",
            calleeName = "Fayruz",
            status = CallStatus.OFFERING,
        )
        val offeringRepo = FakeVoiceCallRepository(offeringCall)
        val dispatcher = RecordingNotificationDispatcher()
        val vm = VoiceCallViewModel(offeringRepo, dispatcher)

        vm.handleNotificationCallAction(
            context = null,
            conversationId = "conv_1",
            callId = "call_valid",
            expectedUserId = "uid_callee",
            autoAccept = false
        )

        waitUntil { vm.uiState.value.isCallActive && offeringRepo.ringingCalls.isNotEmpty() }
        assertTrue(vm.uiState.value.isCallActive)
        assertTrue(vm.uiState.value.isIncoming)
        assertEquals("call_valid", vm.uiState.value.activeCall?.callId)
        assertEquals(listOf("call_valid"), dispatcher.cancelledCallIds)
        assertEquals(listOf("conv_1" to "call_valid"), offeringRepo.ringingCalls)
        assertTrue(NotificationCoordinationState.isCallDismissed("call_valid"))
        vm.cleanup()

        // 2. Wrong callee UID never activates a call
        val wrongUserRepo = FakeVoiceCallRepository(offeringCall)
        val wrongUserVm = VoiceCallViewModel(wrongUserRepo, dispatcher)
        wrongUserVm.handleNotificationCallAction(
            context = null,
            conversationId = "conv_1",
            callId = "call_valid",
            expectedUserId = "uid_intruder",
            autoAccept = false
        )
        Thread.sleep(150)
        assertFalse(wrongUserVm.uiState.value.isCallActive)
        assertNull(wrongUserVm.uiState.value.activeCall)
        wrongUserVm.cleanup()

        // 3. Terminal MISSED call surfaces status feedback instead of creating a dummy call
        val missedCall = offeringCall.copy(id = "call_missed", callId = "call_missed", status = CallStatus.MISSED)
        val missedRepo = FakeVoiceCallRepository(missedCall)
        val missedVm = VoiceCallViewModel(missedRepo, dispatcher)
        missedVm.handleNotificationCallAction(
            context = null,
            conversationId = "conv_1",
            callId = "call_missed",
            expectedUserId = "uid_callee",
            autoAccept = false
        )
        waitUntil { missedVm.uiState.value.feedbackMessage != null }
        assertFalse(missedVm.uiState.value.isCallActive)
        assertNotNull(missedVm.uiState.value.feedbackMessage)
        missedVm.cleanup()
    }

    private fun waitUntil(timeoutMs: Long = 2_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            Thread.sleep(20)
        }
    }
}
