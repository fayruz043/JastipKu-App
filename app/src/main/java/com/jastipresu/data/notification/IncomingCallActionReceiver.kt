package com.jastipresu.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.repository.FirestoreVoiceCallRepository
import com.jastipresu.domain.model.CallStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "IncomingCallReceiver"

class IncomingCallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != NotificationIntentContract.ACTION_INCOMING_CALL_DECLINE) return

        val conversationId = intent.getStringExtra(NotificationIntentContract.EXTRA_CONVERSATION_ID)?.trim().orEmpty()
        val callId = intent.getStringExtra(NotificationIntentContract.EXTRA_CALL_ID)?.trim().orEmpty()
        if (conversationId.isBlank() || callId.isBlank()) return

        NotificationCoordinationState.markCallDismissed(callId)
        AndroidLocalNotificationDispatcher(context).cancelIncomingCallNotification(callId)

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        AppLocaleManager.initContext(appContext)

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(6_000L) {
                    val currentUid = FirebaseAuth.getInstance().currentUser?.uid
                    if (currentUid.isNullOrBlank()) return@withTimeoutOrNull

                    val repo = FirestoreVoiceCallRepository(appContext)
                    val session = repo.getCall(conversationId, callId) ?: return@withTimeoutOrNull
                    if (session.calleeId != currentUid) return@withTimeoutOrNull
                    if (session.status == CallStatus.OFFERING || session.status == CallStatus.RINGING) {
                        val reason = AppLocaleManager.getString(R.string.voice_call_btn_reject, "Ditolak")
                        repo.rejectCall(conversationId, callId, reason = reason)
                        repo.recordCallHistoryMessage(
                            session.copy(status = CallStatus.REJECTED, endReason = reason)
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error handling incoming call decline: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
