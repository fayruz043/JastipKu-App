package com.jastipresu.viewmodel

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jastipresu.R
import com.jastipresu.data.notification.LocalNotificationDispatcher
import com.jastipresu.data.notification.NotificationCoordinationState
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.data.repository.VoiceCallRepository
import com.jastipresu.data.webrtc.WebRtcAudioClient
import com.jastipresu.data.webrtc.WebRtcEvents
import com.jastipresu.domain.model.CallStatus
import com.jastipresu.domain.model.Conversation
import com.jastipresu.domain.model.VoiceCallSession
import com.jastipresu.domain.model.WebRtcIceCandidateModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.AudioTrack
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.SessionDescription

private const val TAG = "VoiceCallVM"

data class VoiceCallUiState(
    val activeCall: VoiceCallSession? = null,
    val isIncoming: Boolean = false,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val callDurationSeconds: Int = 0,
    val connectionStatusText: String = "",
    val isConnecting: Boolean = false,
    val isCallActive: Boolean = false,
    val feedbackMessage: String? = null,
    @StringRes val connectionStatusRes: Int? = null
)

class VoiceCallViewModel(
    private val voiceCallRepository: VoiceCallRepository,
    private val localNotificationDispatcher: LocalNotificationDispatcher? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceCallUiState())
    val uiState: StateFlow<VoiceCallUiState> = _uiState.asStateFlow()

    private var webRtcClient: WebRtcAudioClient? = null
    private var callObserverJob: Job? = null
    private var candidatesObserverJob: Job? = null
    private var incomingCallJob: Job? = null
    private var durationTimerJob: Job? = null
    private var callTimeoutJob: Job? = null

    private var currentUserId: String = ""

    fun startListeningForIncomingCalls(userId: String) {
        if (userId.isBlank() || currentUserId == userId) return
        currentUserId = userId

        incomingCallJob?.cancel()
        incomingCallJob = viewModelScope.launch(Dispatchers.IO) {
            Log.d(TAG, "Starting incoming call listener for userId=$userId")
            voiceCallRepository.observeIncomingCalls(userId).collect { incomingSession ->
                Log.d(TAG, "Incoming call snapshot received: callId=${incomingSession?.callId}, caller=${incomingSession?.callerName}, status=${incomingSession?.status}")
                if (incomingSession != null) {
                    // Prevent double ringing if user is already in a call
                    if (_uiState.value.isCallActive) {
                        if (_uiState.value.activeCall?.callId != incomingSession.callId) {
                            Log.d(TAG, "User busy, auto-rejecting incoming call ${incomingSession.callId}")
                            voiceCallRepository.rejectCall(
                                incomingSession.conversationId,
                                incomingSession.callId,
                                reason = AppLocaleManager.getString(
                                    R.string.voice_call_err_busy_reason,
                                    "Pengguna sedang dalam panggilan lain"
                                )
                            )
                        }
                        return@collect
                    }

                    NotificationCoordinationState.activeCallId = incomingSession.callId
                    _uiState.update {
                        it.copy(
                            activeCall = incomingSession,
                            isIncoming = true,
                            isCallActive = true,
                            connectionStatusRes = R.string.voice_call_status_incoming,
                            connectionStatusText = AppLocaleManager.getString(
                                R.string.voice_call_status_incoming,
                                "Panggilan Suara Masuk..."
                            ),
                            isConnecting = false
                        )
                    }

                    val showNotif = NotificationCoordinationState.shouldShowIncomingCallNotification(incomingSession.callId)
                    Log.d(TAG, "shouldShowIncomingCallNotification(${incomingSession.callId}) = $showNotif")
                    if (showNotif) {
                        val dispatched = localNotificationDispatcher?.notifyIncomingVoiceCall(
                            conversationId = incomingSession.conversationId,
                            callId = incomingSession.callId,
                            callerName = incomingSession.callerName,
                            preferences = NotificationPreferences(soundAndVibrationEnabled = true)
                        ) ?: false
                        Log.d(TAG, "Dispatched local incoming call notification: success=$dispatched")
                    }

                    // Acknowledge call as ringing
                    if (incomingSession.status == CallStatus.OFFERING) {
                        voiceCallRepository.setRinging(incomingSession.conversationId, incomingSession.callId)
                    }

                    // Observe call state while ringing
                    observeCallSession(incomingSession.conversationId, incomingSession.callId)
                }
            }
        }
    }

    fun startCall(
        context: Context,
        conversation: Conversation,
        callerId: String,
        callerName: String,
        callerPhotoUrl: String?
    ) {
        if (_uiState.value.isCallActive) return
        if (currentUserId.isBlank() && callerId.isNotBlank()) {
            currentUserId = callerId
        }
        val otherUserId = conversation.participantId.ifBlank {
            conversation.participantIds.firstOrNull { it != callerId }.orEmpty()
        }
        if (otherUserId.isBlank() || otherUserId == callerId) {
            _uiState.update {
                it.copy(
                    feedbackMessage = AppLocaleManager.getString(
                        R.string.voice_call_err_invalid_peer,
                        "Peserta panggilan tujuan tidak valid."
                    )
                )
            }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update {
                    it.copy(
                        isIncoming = false,
                        isCallActive = true,
                        isConnecting = true,
                        connectionStatusRes = R.string.voice_call_status_calling,
                        connectionStatusText = AppLocaleManager.getString(
                            R.string.voice_call_status_calling,
                            "Memanggil..."
                        ),
                        callDurationSeconds = 0,
                        isMuted = false,
                        isSpeakerOn = false
                    )
                }

                initWebRtc(context.applicationContext ?: context)
                webRtcClient?.initPeerConnection()

                val offer = webRtcClient?.createOffer() ?: throw IllegalStateException(
                    AppLocaleManager.getString(R.string.voice_call_err_sdp_offer, "Gagal membuat SDP offer")
                )
                webRtcClient?.setLocalDescription(offer)

                val result = voiceCallRepository.initiateCall(
                    conversationId = conversation.id,
                    calleeId = otherUserId,
                    calleeName = conversation.participantName,
                    calleePhotoUrl = conversation.participantPhotoUrl,
                    callerId = callerId,
                    callerName = callerName,
                    callerPhotoUrl = callerPhotoUrl,
                    sdpOffer = offer.description
                )

                if (result.isFailure) {
                    val errorMsg = result.exceptionOrNull()?.message
                        ?: AppLocaleManager.getString(R.string.voice_call_err_start, "Gagal memulai panggilan suara.")
                    Log.e(TAG, "Failed to initiate call: $errorMsg")
                    tearDownCall(reason = errorMsg)
                    _uiState.update { it.copy(feedbackMessage = errorMsg) }
                    return@launch
                }

                val session = result.getOrThrow()
                _uiState.update {
                    it.copy(
                        activeCall = session,
                        connectionStatusRes = R.string.voice_call_status_connecting,
                        connectionStatusText = AppLocaleManager.getString(
                            R.string.voice_call_status_connecting,
                            "Menghubungkan..."
                        )
                    )
                }

                // 30-second ringing timeout
                startCallTimeoutTimer(conversation.id, session.callId)

                // Observe call document & trickle candidates
                observeCallSession(conversation.id, session.callId)
                observeRemoteCandidates(conversation.id, session.callId, callerId)
            } catch (e: Exception) {
                Log.e(TAG, "Error starting call: ${e.message}", e)
                val cause = e.localizedMessage
                    ?: AppLocaleManager.getString(R.string.voice_call_err_connection_generic, "Kesalahan koneksi")
                val msg = AppLocaleManager.getString(
                    R.string.voice_call_err_connect,
                    "Gagal menghubungi: %1\$s",
                    cause
                )
                tearDownCall(reason = msg)
                _uiState.update { it.copy(feedbackMessage = msg) }
            }
        }
    }

    fun handleNotificationCallAction(
        context: Context?,
        conversationId: String,
        callId: String,
        expectedUserId: String,
        autoAccept: Boolean,
    ) {
        if (conversationId.isBlank() || callId.isBlank()) return
        if (currentUserId.isBlank() && expectedUserId.isNotBlank()) {
            currentUserId = expectedUserId
        }
        NotificationCoordinationState.markCallDismissed(callId)
        localNotificationDispatcher?.cancelIncomingCallNotification(callId)

        val current = _uiState.value.activeCall
        if (current != null && current.callId == callId) {
            if (autoAccept && context != null) {
                acceptIncomingCall(context)
            }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val session = voiceCallRepository.getCall(conversationId, callId)
            if (session == null || (expectedUserId.isNotBlank() && session.calleeId != expectedUserId)) {
                return@launch
            }
            if (session.status != CallStatus.OFFERING && session.status != CallStatus.RINGING) {
                val msg = when (session.status) {
                    CallStatus.MISSED -> AppLocaleManager.getString(R.string.voice_call_status_missed, "Tidak Terjawab")
                    CallStatus.REJECTED -> AppLocaleManager.getString(R.string.voice_call_status_rejected, "Panggilan Ditolak")
                    else -> AppLocaleManager.getString(R.string.voice_call_status_ended, "Panggilan Berakhir")
                }
                _uiState.update { it.copy(feedbackMessage = msg) }
                return@launch
            }

            NotificationCoordinationState.activeCallId = session.callId
            _uiState.update {
                it.copy(
                    activeCall = session,
                    isIncoming = true,
                    isCallActive = true,
                    connectionStatusRes = R.string.voice_call_status_incoming,
                    connectionStatusText = AppLocaleManager.getString(
                        R.string.voice_call_status_incoming,
                        "Panggilan Suara Masuk..."
                    ),
                    isConnecting = false
                )
            }
            if (session.status == CallStatus.OFFERING) {
                voiceCallRepository.setRinging(session.conversationId, session.callId)
            }
            observeCallSession(session.conversationId, session.callId)
            if (autoAccept && context != null) {
                acceptIncomingCall(context)
            }
        }
    }

    fun acceptIncomingCall(context: Context) {
        val call = _uiState.value.activeCall ?: return
        if (!_uiState.value.isIncoming) return
        NotificationCoordinationState.markCallDismissed(call.callId)
        localNotificationDispatcher?.cancelIncomingCallNotification(call.callId)

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update {
                    it.copy(
                        isConnecting = true,
                        connectionStatusRes = R.string.voice_call_status_connecting_audio,
                        connectionStatusText = AppLocaleManager.getString(
                            R.string.voice_call_status_connecting_audio,
                            "Menghubungkan suara..."
                        )
                    )
                }

                callTimeoutJob?.cancel()

                val offerSdp = call.sdpOffer?.get("sdp") as? String
                if (offerSdp.isNullOrBlank()) {
                    throw IllegalStateException(
                        AppLocaleManager.getString(
                            R.string.voice_call_err_offer_missing,
                            "SDP Offer tidak ditemukan pada data panggilan."
                        )
                    )
                }

                initWebRtc(context.applicationContext ?: context)
                webRtcClient?.initPeerConnection()

                // Set Remote Description (Caller's Offer)
                val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
                webRtcClient?.setRemoteDescription(remoteOffer)

                // Create Answer
                val answer = webRtcClient?.createAnswer() ?: throw IllegalStateException(
                    AppLocaleManager.getString(R.string.voice_call_err_sdp_answer, "Gagal membuat SDP answer")
                )
                webRtcClient?.setLocalDescription(answer)

                // Accept in Firestore
                val acceptResult = voiceCallRepository.acceptCall(
                    conversationId = call.conversationId,
                    callId = call.callId,
                    sdpAnswer = answer.description
                )

                if (acceptResult.isFailure) {
                    throw acceptResult.exceptionOrNull() ?: Exception(
                        AppLocaleManager.getString(
                            R.string.voice_call_firestore_accept_failed,
                            "Gagal menerima panggilan di Firestore"
                        )
                    )
                }

                // Start WebRTC audio routing through earpiece (default)
                webRtcClient?.startAudioRouting(isSpeaker = false)

                // Observe remote candidates from caller
                observeRemoteCandidates(call.conversationId, call.callId, call.calleeId)

                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        connectionStatusRes = R.string.voice_call_status_connected,
                        connectionStatusText = AppLocaleManager.getString(
                            R.string.voice_call_status_connected,
                            "Terhubung"
                        )
                    )
                }
                startDurationTimer()
            } catch (e: Exception) {
                Log.e(TAG, "Error accepting call: ${e.message}", e)
                val cause = e.localizedMessage
                    ?: AppLocaleManager.getString(R.string.voice_call_err_technical, "Kesalahan teknis")
                val msg = AppLocaleManager.getString(
                    R.string.voice_call_err_accept,
                    "Gagal menerima panggilan: %1\$s",
                    cause
                )
                tearDownCall(reason = msg)
                _uiState.update { it.copy(feedbackMessage = msg) }
            }
        }
    }

    fun rejectIncomingCall() {
        val call = _uiState.value.activeCall ?: return
        NotificationCoordinationState.markCallDismissed(call.callId)
        localNotificationDispatcher?.cancelIncomingCallNotification(call.callId)
        viewModelScope.launch(Dispatchers.IO) {
            val rejectedReason = AppLocaleManager.getString(R.string.voice_call_btn_reject, "Ditolak")
            voiceCallRepository.rejectCall(call.conversationId, call.callId, reason = rejectedReason)
            voiceCallRepository.recordCallHistoryMessage(call.copy(status = CallStatus.REJECTED, endReason = rejectedReason))
            tearDownCall(
                reason = AppLocaleManager.getString(R.string.voice_call_status_rejected, "Panggilan Ditolak")
            )
        }
    }

    fun endActiveCall() {
        val call = _uiState.value.activeCall ?: return
        val duration = _uiState.value.callDurationSeconds
        NotificationCoordinationState.markCallDismissed(call.callId)
        localNotificationDispatcher?.cancelIncomingCallNotification(call.callId)
        viewModelScope.launch(Dispatchers.IO) {
            val endedReason = AppLocaleManager.getString(R.string.voice_call_status_ended, "Panggilan Berakhir")
            val missedReason = AppLocaleManager.getString(R.string.voice_call_status_missed, "Tidak Terjawab")
            voiceCallRepository.endCall(call.conversationId, call.callId, duration, reason = endedReason)
            voiceCallRepository.recordCallHistoryMessage(
                call.copy(
                    status = if (duration > 0) CallStatus.ENDED else CallStatus.MISSED,
                    durationSeconds = duration,
                    endReason = if (duration > 0) endedReason else missedReason
                )
            )
            tearDownCall(suppressFeedback = true)
        }
    }

    fun toggleMute() {
        val newMute = !_uiState.value.isMuted
        webRtcClient?.setMute(newMute)
        _uiState.update { it.copy(isMuted = newMute) }
    }

    fun toggleSpeaker() {
        val newSpeaker = !_uiState.value.isSpeakerOn
        webRtcClient?.setSpeakerphone(newSpeaker)
        _uiState.update { it.copy(isSpeakerOn = newSpeaker) }
    }

    fun showFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun observeCallSession(conversationId: String, callId: String) {
        callObserverJob?.cancel()
        callObserverJob = viewModelScope.launch(Dispatchers.IO) {
            voiceCallRepository.observeCall(conversationId, callId).collect { session ->
                if (session == null) return@collect

                _uiState.update { it.copy(activeCall = session) }

                when (session.status) {
                    CallStatus.RINGING -> {
                        if (!_uiState.value.isIncoming) {
                            _uiState.update {
                                it.copy(
                                    connectionStatusRes = R.string.voice_call_status_ringing,
                                    connectionStatusText = AppLocaleManager.getString(
                                        R.string.voice_call_status_ringing,
                                        "Berdering..."
                                    )
                                )
                            }
                        }
                    }
                    CallStatus.CONNECTED -> {
                        callTimeoutJob?.cancel()
                        NotificationCoordinationState.markCallDismissed(session.callId)
                        localNotificationDispatcher?.cancelIncomingCallNotification(session.callId)
                        val alreadyConnected = _uiState.value.connectionStatusRes == R.string.voice_call_status_connected ||
                            _uiState.value.connectionStatusText == "Terhubung"
                        if (!_uiState.value.isIncoming && !alreadyConnected) {
                            // Caller applies Callee's SDP Answer
                            val answerSdp = session.sdpAnswer?.get("sdp") as? String
                            if (!answerSdp.isNullOrBlank()) {
                                val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
                                webRtcClient?.setRemoteDescription(remoteAnswer)
                                webRtcClient?.startAudioRouting(isSpeaker = false)
                            }
                            _uiState.update {
                                it.copy(
                                    isConnecting = false,
                                    connectionStatusRes = R.string.voice_call_status_connected,
                                    connectionStatusText = AppLocaleManager.getString(
                                        R.string.voice_call_status_connected,
                                        "Terhubung"
                                    )
                                )
                            }
                            startDurationTimer()
                        }
                    }
                    CallStatus.REJECTED -> {
                        val rejectedMsg = AppLocaleManager.getString(R.string.voice_call_status_rejected, "Panggilan Ditolak")
                        _uiState.update {
                            it.copy(
                                connectionStatusRes = R.string.voice_call_status_rejected,
                                connectionStatusText = rejectedMsg
                            )
                        }
                        delay(1200)
                        tearDownCall(rejectedMsg)
                    }
                    CallStatus.ENDED -> {
                        _uiState.update {
                            it.copy(
                                connectionStatusRes = R.string.voice_call_status_ended,
                                connectionStatusText = AppLocaleManager.getString(
                                    R.string.voice_call_status_ended,
                                    "Panggilan Berakhir"
                                )
                            )
                        }
                        delay(1200)
                        tearDownCall(suppressFeedback = true)
                    }
                    CallStatus.MISSED -> {
                        val missedMsg = AppLocaleManager.getString(R.string.voice_call_status_missed, "Tidak Terjawab")
                        _uiState.update {
                            it.copy(
                                connectionStatusRes = R.string.voice_call_status_missed,
                                connectionStatusText = missedMsg
                            )
                        }
                        delay(1200)
                        tearDownCall(missedMsg)
                    }
                    CallStatus.BUSY -> {
                        val busyMsg = AppLocaleManager.getString(R.string.voice_call_status_busy, "Sedang Sibuk")
                        _uiState.update {
                            it.copy(
                                connectionStatusRes = R.string.voice_call_status_busy,
                                connectionStatusText = busyMsg
                            )
                        }
                        delay(1200)
                        tearDownCall(busyMsg)
                    }
                    else -> {}
                }
            }
        }
    }

    private fun observeRemoteCandidates(conversationId: String, callId: String, currentUserId: String) {
        candidatesObserverJob?.cancel()
        candidatesObserverJob = viewModelScope.launch(Dispatchers.IO) {
            voiceCallRepository.observeRemoteIceCandidates(conversationId, callId, excludeSenderId = currentUserId)
                .collect { candModel ->
                    val iceCandidate = IceCandidate(candModel.sdpMid, candModel.sdpMLineIndex, candModel.sdp)
                    webRtcClient?.addIceCandidate(iceCandidate)
                }
        }
    }

    private fun startCallTimeoutTimer(conversationId: String, callId: String) {
        callTimeoutJob?.cancel()
        callTimeoutJob = viewModelScope.launch {
            delay(30_000L) // 30 seconds ring timeout
            val alreadyConnected = _uiState.value.connectionStatusRes == R.string.voice_call_status_connected ||
                _uiState.value.connectionStatusText == "Terhubung"
            if (_uiState.value.isCallActive && !alreadyConnected) {
                Log.d(TAG, "Call $callId timed out after 30s")
                val missedReason = AppLocaleManager.getString(R.string.voice_call_status_missed, "Tidak Terjawab")
                voiceCallRepository.endCall(conversationId, callId, 0, reason = missedReason)
                _uiState.value.activeCall?.let {
                    voiceCallRepository.recordCallHistoryMessage(it.copy(status = CallStatus.MISSED, endReason = missedReason))
                }
                tearDownCall(
                    AppLocaleManager.getString(R.string.voice_call_err_timeout_reason, "Tidak ada jawaban")
                )
            }
        }
    }

    private fun startDurationTimer() {
        durationTimerJob?.cancel()
        durationTimerJob = viewModelScope.launch {
            var seconds = 0
            while (_uiState.value.isCallActive) {
                delay(1000L)
                seconds++
                _uiState.update { it.copy(callDurationSeconds = seconds) }
            }
        }
    }

    private fun initWebRtc(context: Context) {
        if (webRtcClient == null) {
            webRtcClient = WebRtcAudioClient(
                context = context,
                events = object : WebRtcEvents {
                    override fun onLocalIceCandidate(candidate: IceCandidate) {
                        val active = _uiState.value.activeCall ?: return
                        val sender = currentUserId.ifBlank {
                            if (_uiState.value.isIncoming) active.calleeId else active.callerId
                        }
                        val candModel = WebRtcIceCandidateModel(
                            senderId = sender,
                            sdpMid = candidate.sdpMid,
                            sdpMLineIndex = candidate.sdpMLineIndex,
                            sdp = candidate.sdp
                        )
                        viewModelScope.launch(Dispatchers.IO) {
                            voiceCallRepository.sendIceCandidate(active.conversationId, active.callId, candModel)
                        }
                    }

                    override fun onIceConnectionState(state: PeerConnection.IceConnectionState) {
                        Log.d(TAG, "WebRTC ICE State: $state")
                        when (state) {
                            PeerConnection.IceConnectionState.CONNECTED,
                            PeerConnection.IceConnectionState.COMPLETED -> {
                                _uiState.update {
                                    it.copy(
                                        isConnecting = false,
                                        connectionStatusRes = R.string.voice_call_status_connected,
                                        connectionStatusText = AppLocaleManager.getString(
                                            R.string.voice_call_status_connected,
                                            "Terhubung"
                                        )
                                    )
                                }
                            }
                            PeerConnection.IceConnectionState.DISCONNECTED -> {
                                _uiState.update {
                                    it.copy(
                                        connectionStatusRes = R.string.voice_call_status_disconnected,
                                        connectionStatusText = AppLocaleManager.getString(
                                            R.string.voice_call_status_disconnected,
                                            "Koneksi terganggu..."
                                        )
                                    )
                                }
                            }
                            PeerConnection.IceConnectionState.FAILED -> {
                                _uiState.update {
                                    it.copy(
                                        connectionStatusRes = R.string.voice_call_status_failed,
                                        connectionStatusText = AppLocaleManager.getString(
                                            R.string.voice_call_status_failed,
                                            "Koneksi terputus"
                                        )
                                    )
                                }
                                viewModelScope.launch {
                                    delay(1500)
                                    endActiveCall()
                                }
                            }
                            else -> {}
                        }
                    }

                    override fun onRemoteAudioTrackReceived(track: AudioTrack) {
                        Log.d(TAG, "Remote audio track received and playing")
                    }

                    override fun onError(error: String) {
                        Log.e(TAG, "WebRTC Error: $error")
                        _uiState.update { it.copy(feedbackMessage = error) }
                    }
                }
            )
        }
    }

    private fun tearDownCall(reason: String? = null, suppressFeedback: Boolean = false) {
        val previousCallId = _uiState.value.activeCall?.callId
        if (!previousCallId.isNullOrBlank()) {
            NotificationCoordinationState.markCallDismissed(previousCallId)
            localNotificationDispatcher?.cancelIncomingCallNotification(previousCallId)
        }
        NotificationCoordinationState.activeCallId = null

        callObserverJob?.cancel()
        callObserverJob = null
        candidatesObserverJob?.cancel()
        candidatesObserverJob = null
        callTimeoutJob?.cancel()
        callTimeoutJob = null
        durationTimerJob?.cancel()
        durationTimerJob = null

        webRtcClient?.cleanup()
        webRtcClient = null

        _uiState.update {
            it.copy(
                activeCall = null,
                isIncoming = false,
                isCallActive = false,
                isConnecting = false,
                callDurationSeconds = 0,
                isMuted = false,
                isSpeakerOn = false,
                connectionStatusRes = null,
                connectionStatusText = "",
                feedbackMessage = if (suppressFeedback) null else reason?.takeIf { r -> r.isNotBlank() }
            )
        }
    }

    fun cleanup() {
        tearDownCall()
        incomingCallJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        cleanup()
    }
}
