package com.jastipresu.data.notification

import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.jastipresu.R
import com.jastipresu.data.preferences.DataStoreNotificationPreferencesRepository
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.domain.model.CallStatus
import com.jastipresu.domain.model.VoiceCallSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

private const val TAG = "JastipKuFcmService"
private const val CALL_STALE_WINDOW_MS = 45_000L
private const val CALL_VERIFY_TIMEOUT_SEC = 3L

class JastipKuFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val appCtx = applicationContext
        serviceScope.launch {
            FirestoreFcmTokenRepository(appCtx).onNewTokenReceived(token)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val parsed = FcmPayloadParser.parse(remoteMessage.data) ?: return

        val authUser = FirebaseAuth.getInstance().currentUser
        val currentUid = authUser?.uid
        val senderId = when (parsed) {
            is ParsedFcmPayload.ChatMessage -> parsed.senderId
            is ParsedFcmPayload.IncomingCall -> parsed.callerId
            is ParsedFcmPayload.CallCancelled -> ""
        }
        if (!FcmPayloadParser.isRecipientAuthorized(currentUid, parsed.recipientId, senderId)) {
            Log.d(TAG, "Ignoring FCM payload not addressed to active authenticated user.")
            return
        }

        val prefs = readPreferencesQuickly()
        val dispatcher = AndroidLocalNotificationDispatcher(applicationContext)

        when (parsed) {
            is ParsedFcmPayload.ChatMessage -> handleChatMessage(parsed, prefs, dispatcher)
            is ParsedFcmPayload.IncomingCall -> handleIncomingCall(parsed, currentUid!!, prefs, dispatcher)
            is ParsedFcmPayload.CallCancelled -> handleCallCancelled(parsed, prefs, dispatcher)
        }
    }

    private fun handleChatMessage(
        payload: ParsedFcmPayload.ChatMessage,
        prefs: NotificationPreferences,
        dispatcher: AndroidLocalNotificationDispatcher,
    ) {
        val shouldNotify = NotificationCoordinationState.shouldShowChatNotification(
            conversationId = payload.conversationId,
            messageId = payload.messageId,
            timestampEpoch = payload.sentAtEpoch,
            fromFcm = true
        )
        if (!shouldNotify) return

        dispatcher.notifyNewChatMessage(
            conversationId = payload.conversationId,
            senderName = payload.senderName,
            messagePreview = payload.messagePreview,
            preferences = prefs
        )
    }

    private fun handleIncomingCall(
        payload: ParsedFcmPayload.IncomingCall,
        currentUid: String,
        prefs: NotificationPreferences,
        dispatcher: AndroidLocalNotificationDispatcher,
    ) {
        if (NotificationCoordinationState.isCallDismissed(payload.callId)) return

        val nowMs = System.currentTimeMillis()
        if (payload.sentAtEpoch > 0L && (nowMs - payload.sentAtEpoch) > CALL_STALE_WINDOW_MS) {
            dispatcher.notifyMissedVoiceCall(
                conversationId = payload.conversationId,
                callId = payload.callId,
                callerName = payload.callerName,
                preferences = prefs
            )
            return
        }

        val liveSession = verifyCallSessionBounded(payload.conversationId, payload.callId)
        if (liveSession != null) {
            if (liveSession.calleeId != currentUid) return
            if (liveSession.status != CallStatus.OFFERING && liveSession.status != CallStatus.RINGING) {
                NotificationCoordinationState.markCallDismissed(payload.callId)
                dispatcher.cancelIncomingCallNotification(payload.callId)
                if (liveSession.status == CallStatus.MISSED ||
                    (liveSession.status == CallStatus.ENDED && liveSession.durationSeconds <= 0)
                ) {
                    dispatcher.notifyMissedVoiceCall(
                        conversationId = payload.conversationId,
                        callId = payload.callId,
                        callerName = liveSession.callerName.ifBlank { payload.callerName },
                        preferences = prefs
                    )
                }
                return
            }
        }

        if (!NotificationCoordinationState.shouldShowIncomingCallNotification(payload.callId)) {
            return
        }

        val callerName = liveSession?.callerName?.takeIf { it.isNotBlank() } ?: payload.callerName
        dispatcher.notifyIncomingVoiceCall(
            conversationId = payload.conversationId,
            callId = payload.callId,
            callerName = callerName,
            preferences = prefs
        )
    }

    private fun handleCallCancelled(
        payload: ParsedFcmPayload.CallCancelled,
        prefs: NotificationPreferences,
        dispatcher: AndroidLocalNotificationDispatcher,
    ) {
        NotificationCoordinationState.markCallDismissed(payload.callId)
        dispatcher.cancelIncomingCallNotification(payload.callId)

        val normalizedReason = payload.reason.trim().uppercase()
        if (normalizedReason == CallStatus.MISSED.rawValue || normalizedReason == CallStatus.ENDED.rawValue) {
            dispatcher.notifyMissedVoiceCall(
                conversationId = payload.conversationId,
                callId = payload.callId,
                callerName = payload.callerName,
                preferences = prefs
            )
        }
    }

    private fun verifyCallSessionBounded(conversationId: String, callId: String): VoiceCallSession? {
        return runCatching {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            val docTask = FirebaseFirestore.getInstance(dbId)
                .collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .get(com.google.firebase.firestore.Source.SERVER)
            val snapshot = Tasks.await(docTask, CALL_VERIFY_TIMEOUT_SEC, TimeUnit.SECONDS)
            if (snapshot != null && snapshot.exists()) {
                VoiceCallSession.fromFirestoreMap(snapshot.data)
            } else {
                null
            }
        }.getOrNull()
    }

    private fun readPreferencesQuickly(): NotificationPreferences {
        return runBlocking {
            withTimeoutOrNull(800L) {
                DataStoreNotificationPreferencesRepository.fromContext(applicationContext)
                    .preferences
                    .first()
            } ?: NotificationPreferences()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
