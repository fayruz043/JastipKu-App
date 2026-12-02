package com.jastipresu.data.repository

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.domain.model.CallStatus
import com.jastipresu.domain.model.ChatMessage
import com.jastipresu.domain.model.VoiceCallSession
import com.jastipresu.domain.model.WebRtcIceCandidateModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceCallRepo"

interface VoiceCallRepository {
    fun observeIncomingCalls(currentUserId: String): Flow<VoiceCallSession?>
    fun observeCall(conversationId: String, callId: String): Flow<VoiceCallSession?>
    suspend fun getCall(conversationId: String, callId: String): VoiceCallSession? = null
    fun observeRemoteIceCandidates(conversationId: String, callId: String, excludeSenderId: String): Flow<WebRtcIceCandidateModel>
    suspend fun initiateCall(
        conversationId: String,
        calleeId: String,
        calleeName: String,
        calleePhotoUrl: String?,
        callerId: String,
        callerName: String,
        callerPhotoUrl: String?,
        sdpOffer: String
    ): Result<VoiceCallSession>
    suspend fun setRinging(conversationId: String, callId: String): Result<Unit>
    suspend fun acceptCall(conversationId: String, callId: String, sdpAnswer: String): Result<Unit>
    suspend fun rejectCall(conversationId: String, callId: String, reason: String = "Ditolak"): Result<Unit>
    suspend fun endCall(conversationId: String, callId: String, durationSeconds: Int, reason: String = "Selesai"): Result<Unit>
    suspend fun sendIceCandidate(conversationId: String, callId: String, candidate: WebRtcIceCandidateModel): Result<Unit>
    suspend fun recordCallHistoryMessage(call: VoiceCallSession): Result<Unit>
}

class FirestoreVoiceCallRepository(
    private val firestoreProvider: () -> FirebaseFirestore,
    private val authProvider: () -> FirebaseAuth = { FirebaseAuth.getInstance() }
) : VoiceCallRepository {

    constructor(firestore: FirebaseFirestore, auth: FirebaseAuth = FirebaseAuth.getInstance()) :
        this({ firestore }, { auth })

    constructor(context: Context, auth: FirebaseAuth? = null) :
        this(
            {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            },
            { auth ?: FirebaseAuth.getInstance() }
        )

    private val firestore: FirebaseFirestore by lazy { firestoreProvider() }
    private val auth: FirebaseAuth by lazy { authProvider() }

    override fun observeIncomingCalls(currentUserId: String): Flow<VoiceCallSession?> = callbackFlow {
        if (currentUserId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        // Defer Firestore initialization and listener registration off the main thread
        // so MainActivity frame sync (SurfaceSyncGroup) is never stalled.
        val registration: ListenerRegistration = withContext(Dispatchers.IO) {
            val db = firestore
            db.collection("conversations")
                .whereArrayContains("participantIds", currentUserId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Error observing conversations for incoming call", error)
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                        val activeConvs = snapshot.documents.filter { doc ->
                            !doc.getString("activeCallId").isNullOrBlank()
                        }

                        if (activeConvs.isEmpty()) {
                            trySend(null)
                        } else {
                            for (activeConv in activeConvs) {
                                val convId = activeConv.id
                                val callId = activeConv.getString("activeCallId").orEmpty()
                                db.collection("conversations")
                                    .document(convId)
                                    .collection("calls")
                                    .document(callId)
                                    .get()
                                    .addOnSuccessListener { callDoc ->
                                        if (callDoc != null && callDoc.exists()) {
                                            val session = VoiceCallSession.fromFirestoreMap(callDoc.data)
                                            if (session != null &&
                                                session.calleeId == currentUserId &&
                                                (session.status == CallStatus.OFFERING || session.status == CallStatus.RINGING)
                                            ) {
                                                trySend(session)
                                            }
                                        }
                                    }
                                    .addOnFailureListener { e ->
                                        Log.w(TAG, "Failed fetching call $callId in $convId", e)
                                    }
                            }
                        }
                    }
                }
        }

        awaitClose {
            registration.remove()
        }
    }

    override fun observeCall(conversationId: String, callId: String): Flow<VoiceCallSession?> = callbackFlow {
        if (conversationId.isBlank() || callId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val registration = withContext(Dispatchers.IO) {
            firestore.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Error observing call $callId in $conversationId", error)
                        return@addSnapshotListener
                    }

                    if (snapshot != null && snapshot.exists()) {
                        val session = VoiceCallSession.fromFirestoreMap(snapshot.data)
                        trySend(session)
                    } else {
                        trySend(null)
                    }
                }
        }

        awaitClose {
            registration.remove()
        }
    }

    override suspend fun getCall(conversationId: String, callId: String): VoiceCallSession? = withContext(Dispatchers.IO) {
        if (conversationId.isBlank() || callId.isBlank()) return@withContext null
        runCatching {
            val snapshot = firestore.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            if (snapshot.exists()) VoiceCallSession.fromFirestoreMap(snapshot.data) else null
        }.getOrNull()
    }

    override fun observeRemoteIceCandidates(
        conversationId: String,
        callId: String,
        excludeSenderId: String
    ): Flow<WebRtcIceCandidateModel> = callbackFlow {
        if (conversationId.isBlank() || callId.isBlank()) {
            close()
            return@callbackFlow
        }

        val registration = withContext(Dispatchers.IO) {
            firestore.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .collection("candidates")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Error observing candidates for $callId", error)
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.ADDED) {
                                val doc = change.document
                                val sender = doc.getString("senderId").orEmpty()
                                if (sender != excludeSenderId) {
                                    val candidate = WebRtcIceCandidateModel.fromFirestoreMap(doc.id, doc.data)
                                    if (candidate != null) {
                                        trySend(candidate)
                                    }
                                }
                            }
                        }
                    }
                }
        }

        awaitClose {
            registration.remove()
        }
    }

    override suspend fun initiateCall(
        conversationId: String,
        calleeId: String,
        calleeName: String,
        calleePhotoUrl: String?,
        callerId: String,
        callerName: String,
        callerPhotoUrl: String?,
        sdpOffer: String
    ): Result<VoiceCallSession> = withContext(Dispatchers.IO) {
        try {
            val callId = "call_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val convRef = firestore.collection("conversations").document(conversationId)

            // 1. Check if callee is already engaged in an active call in this conversation
            val convDoc = convRef.get().await()
            val currentActiveCall = convDoc.getString("activeCallId")
            if (!currentActiveCall.isNullOrBlank()) {
                // Verify if that call is still active
                val activeCallDoc = convRef.collection("calls").document(currentActiveCall).get().await()
                val activeStatus = activeCallDoc.getString("status")
                if (activeStatus in listOf("OFFERING", "RINGING", "CONNECTED")) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            AppLocaleManager.getString(
                                R.string.voice_call_busy_error,
                                "Pengguna tujuan sedang berada dalam panggilan lain."
                            )
                        )
                    )
                }
            }

            val newSession = VoiceCallSession(
                id = callId,
                callId = callId,
                conversationId = conversationId,
                callerId = callerId,
                callerName = callerName,
                callerPhotoUrl = callerPhotoUrl,
                calleeId = calleeId,
                calleeName = calleeName,
                calleePhotoUrl = calleePhotoUrl,
                status = CallStatus.OFFERING,
                sdpOffer = mapOf("type" to "offer", "sdp" to sdpOffer),
                createdAt = System.currentTimeMillis(),
                participantIds = listOf(callerId, calleeId)
            )

            val batch = firestore.batch()
            val callRef = convRef.collection("calls").document(callId)
            batch.set(callRef, newSession.toFirestoreMap())
            batch.update(
                convRef,
                mapOf(
                    "activeCallId" to callId,
                    "latestMessage" to AppLocaleManager.getString(R.string.voice_call_calling_emoji, "📞 Memanggil..."),
                    "lastSenderId" to callerId,
                    "timestamp" to SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date()),
                    "timestampEpoch" to System.currentTimeMillis()
                )
            )
            batch.commit().await()

            Log.d(TAG, "Initiated call $callId in conversation $conversationId")
            Result.success(newSession)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initiate call in $conversationId", e)
            Result.failure(e)
        }
    }

    override suspend fun setRinging(conversationId: String, callId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val callRef = firestore.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)

            callRef.update("status", CallStatus.RINGING.rawValue).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set status RINGING for $callId", e)
            Result.failure(e)
        }
    }

    override suspend fun acceptCall(
        conversationId: String,
        callId: String,
        sdpAnswer: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
        val callRef = firestore.collection("conversations")
            .document(conversationId)
            .collection("calls")
            .document(callId)

        val updates = mapOf(
            "status" to CallStatus.CONNECTED.rawValue,
            "sdpAnswer" to mapOf("type" to "answer", "sdp" to sdpAnswer),
            "connectedAt" to System.currentTimeMillis()
        )
        callRef.update(updates).await()

        val convRef = firestore.collection("conversations").document(conversationId)
        convRef.update(
            "latestMessage",
            AppLocaleManager.getString(R.string.voice_call_status_ongoing, "📞 Panggilan Suara Berlangsung")
        ).await()

        Log.d(TAG, "Accepted call $callId with SDP answer")
        Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to accept call $callId", e)
            Result.failure(e)
        }
    }

    override suspend fun rejectCall(
        conversationId: String,
        callId: String,
        reason: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val convRef = firestore.collection("conversations").document(conversationId)
            val callRef = convRef.collection("calls").document(callId)

            val batch = firestore.batch()
            batch.update(
                callRef,
                mapOf(
                    "status" to CallStatus.REJECTED.rawValue,
                    "endedAt" to System.currentTimeMillis(),
                    "endReason" to reason
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "activeCallId" to FieldValue.delete(),
                    "latestMessage" to AppLocaleManager.getString(R.string.voice_call_rejected_emoji, "📞 Panggilan Ditolak")
                )
            )
            batch.commit().await()

            Log.d(TAG, "Rejected call $callId: $reason")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to reject call $callId", e)
            Result.failure(e)
        }
    }

    override suspend fun endCall(
        conversationId: String,
        callId: String,
        durationSeconds: Int,
        reason: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val convRef = firestore.collection("conversations").document(conversationId)
            val callRef = convRef.collection("calls").document(callId)

            val batch = firestore.batch()
            batch.update(
                callRef,
                mapOf(
                    "status" to CallStatus.ENDED.rawValue,
                    "endedAt" to System.currentTimeMillis(),
                    "durationSeconds" to durationSeconds,
                    "endReason" to reason
                )
            )
            val summaryText = if (durationSeconds > 0) {
                val mins = durationSeconds / 60
                val secs = durationSeconds % 60
                val durationStr = String.format(Locale.US, "%02d:%02d", mins, secs)
                AppLocaleManager.getString(
                    R.string.voice_call_history_ended_duration_fmt,
                    "📞 Panggilan Selesai (%1\$s)",
                    durationStr
                )
            } else {
                AppLocaleManager.getString(R.string.voice_call_missed_emoji, "📞 Panggilan Tak Terjawab")
            }
            batch.update(
                convRef,
                mapOf(
                    "activeCallId" to FieldValue.delete(),
                    "latestMessage" to summaryText
                )
            )
            batch.commit().await()

            Log.d(TAG, "Ended call $callId with duration $durationSeconds s ($reason)")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to end call $callId", e)
            Result.failure(e)
        }
    }

    override suspend fun sendIceCandidate(
        conversationId: String,
        callId: String,
        candidate: WebRtcIceCandidateModel
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val candId = candidate.id.ifBlank { "cand_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" }
            val candRef = firestore.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .collection("candidates")
                .document(candId)

            candRef.set(candidate.copy(id = candId).toFirestoreMap()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send ICE candidate for $callId", e)
            Result.failure(e)
        }
    }

    override suspend fun recordCallHistoryMessage(call: VoiceCallSession): Result<Unit> = withContext(Dispatchers.IO) {
        try {
        val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date())
        val timestampEpoch = System.currentTimeMillis()
        val msgId = "msg_call_${timestampEpoch}_${UUID.randomUUID().toString().take(6)}"

        val durationDesc = if (call.durationSeconds > 0) {
            val mins = call.durationSeconds / 60
            val secs = call.durationSeconds % 60
            String.format(Locale.US, "%02d:%02d", mins, secs)
        } else null

        val summaryLabel = when {
            call.status == CallStatus.CONNECTED || (call.durationSeconds > 0) ->
                AppLocaleManager.getString(
                    R.string.voice_call_history_connected_fmt,
                    "📞 Panggilan Suara (Terhubung · %1\$s)",
                    durationDesc ?: AppLocaleManager.getString(R.string.voice_call_status_ended, "Selesai")
                )
            call.status == CallStatus.REJECTED ->
                AppLocaleManager.getString(R.string.voice_call_history_rejected_text, "📞 Panggilan Suara Ditolak")
            call.status == CallStatus.MISSED ->
                AppLocaleManager.getString(R.string.voice_call_history_missed_text, "📞 Panggilan Suara Tak Terjawab")
            call.status == CallStatus.BUSY ->
                AppLocaleManager.getString(R.string.voice_call_history_busy_text, "📞 Panggilan Suara (Pengguna Sibuk)")
            else ->
                AppLocaleManager.getString(
                    R.string.voice_call_history_generic_fmt,
                    "📞 Panggilan Suara (%1\$s)",
                    call.endReason ?: AppLocaleManager.getString(R.string.voice_call_status_ended, "Berakhir")
                )
        }

        val actorUid = auth.currentUser?.uid ?: call.callerId
        val isActorCaller = actorUid == call.callerId
        val resolvedSenderId = if (isActorCaller) call.callerId else call.calleeId
        val resolvedReceiverId = if (isActorCaller) call.calleeId else call.callerId
        val resolvedSenderName = if (isActorCaller) call.callerName else call.calleeName

        val chatMessage = ChatMessage(
            id = msgId,
            conversationId = call.conversationId,
            senderName = resolvedSenderName,
            text = summaryLabel,
            timestamp = timeNow,
            isFromMe = true,
            senderId = resolvedSenderId,
            receiverId = resolvedReceiverId,
            timestampEpoch = timestampEpoch,
            attachmentType = "VOICE_CALL",
            attachmentTitle = summaryLabel,
            attachmentSubtitle = durationDesc?.let {
                AppLocaleManager.getString(R.string.voice_call_duration_inline_fmt, "Durasi: %1\$s", it)
            } ?: call.endReason,
            messageId = msgId,
            messageType = ChatMessage.TYPE_CALL,
            status = ChatMessage.STATUS_SENT
        )

        val convRef = firestore.collection("conversations").document(call.conversationId)
        val msgRef = convRef.collection("messages").document(msgId)

        val batch = firestore.batch()
        batch.set(msgRef, chatMessage.toFirestoreMap())
        batch.update(
            convRef,
            mapOf(
                "latestMessage" to summaryLabel,
                "lastSenderId" to resolvedSenderId,
                "timestamp" to timeNow,
                "timestampEpoch" to timestampEpoch,
                "activeCallId" to FieldValue.delete()
            )
        )
        batch.commit().await()
        Log.d(TAG, "Recorded call history message $msgId for call ${call.callId}")
        Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to record call history message for call ${call.callId}", e)
            Result.failure(e)
        }
    }
}
