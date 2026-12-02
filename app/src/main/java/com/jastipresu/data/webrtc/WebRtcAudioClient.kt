package com.jastipresu.data.webrtc

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import kotlinx.coroutines.suspendCancellableCoroutine
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "WebRtcAudioClient"

object WebRtcConfig {
    val defaultIceServers: List<PeerConnection.IceServer> = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
    )

    @Volatile
    var customIceServers: List<PeerConnection.IceServer>? = null

    fun getIceServers(): List<PeerConnection.IceServer> {
        return customIceServers ?: defaultIceServers
    }
}

interface WebRtcEvents {
    fun onLocalIceCandidate(candidate: IceCandidate)
    fun onIceConnectionState(state: PeerConnection.IceConnectionState)
    fun onRemoteAudioTrackReceived(track: AudioTrack)
    fun onError(error: String)
}

class WebRtcAudioClient(
    private val context: Context,
    private val events: WebRtcEvents
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private val iceLock = Any()
    private var hasRemoteDescription = false
    private val pendingIceCandidates = mutableListOf<IceCandidate>()

    companion object {
        @Volatile
        private var isFactoryInitialized = false

        private fun initFactoryIfNeeded(context: Context) {
            if (!isFactoryInitialized) {
                synchronized(this) {
                    if (!isFactoryInitialized) {
                        PeerConnectionFactory.initialize(
                            PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                                .setEnableInternalTracer(false)
                                .createInitializationOptions()
                        )
                        isFactoryInitialized = true
                    }
                }
            }
        }
    }

    init {
        initFactoryIfNeeded(context)
        buildPeerConnectionFactory()
    }

    private fun buildPeerConnectionFactory() {
        val options = PeerConnectionFactory.Options()
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setOptions(options)
            .createPeerConnectionFactory()
    }

    fun initPeerConnection(iceServers: List<PeerConnection.IceServer> = WebRtcConfig.getIceServers()) {
        val factory = peerConnectionFactory ?: return

        // 1. Create MediaConstraints for crystal-clear HD voice (echo cancellation, noise suppression)
        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
        }

        audioSource = factory.createAudioSource(audioConstraints)
        localAudioTrack = factory.createAudioTrack("ARDAMSa0", audioSource).apply {
            setEnabled(true)
        }

        // 2. Configure PeerConnection RTCConfiguration
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            iceTransportsType = PeerConnection.IceTransportsType.ALL
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
        }

        peerConnection = factory.createPeerConnection(rtcConfig, peerConnectionObserver)

        // 3. Add local audio track to connection
        localAudioTrack?.let { track ->
            peerConnection?.addTrack(track, listOf("ARDAMS"))
        }
    }

    suspend fun createOffer(constraints: MediaConstraints = defaultAudioMediaConstraints()): SessionDescription =
        suspendCancellableCoroutine { continuation ->
            val pc = peerConnection ?: run {
                continuation.resumeWithException(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.voice_call_err_pc_uninitialized, "PeerConnection belum diinisialisasi")
                    )
                )
                return@suspendCancellableCoroutine
            }

            pc.createOffer(object : SdpObserver {
                override fun onCreateSuccess(desc: SessionDescription) {
                    continuation.resume(desc)
                }

                override fun onCreateFailure(error: String?) {
                    continuation.resumeWithException(
                        Exception(error ?: AppLocaleManager.getString(R.string.voice_call_err_sdp_offer, "Gagal membuat SDP offer"))
                    )
                }

                override fun onSetSuccess() {}
                override fun onSetFailure(p0: String?) {}
            }, constraints)
        }

    suspend fun createAnswer(constraints: MediaConstraints = defaultAudioMediaConstraints()): SessionDescription =
        suspendCancellableCoroutine { continuation ->
            val pc = peerConnection ?: run {
                continuation.resumeWithException(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.voice_call_err_pc_uninitialized, "PeerConnection belum diinisialisasi")
                    )
                )
                return@suspendCancellableCoroutine
            }

            pc.createAnswer(object : SdpObserver {
                override fun onCreateSuccess(desc: SessionDescription) {
                    continuation.resume(desc)
                }

                override fun onCreateFailure(error: String?) {
                    continuation.resumeWithException(
                        Exception(error ?: AppLocaleManager.getString(R.string.voice_call_err_sdp_answer, "Gagal membuat SDP answer"))
                    )
                }

                override fun onSetSuccess() {}
                override fun onSetFailure(p0: String?) {}
            }, constraints)
        }

    suspend fun setLocalDescription(desc: SessionDescription): Unit =
        suspendCancellableCoroutine { continuation ->
            val pc = peerConnection ?: run {
                continuation.resumeWithException(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.voice_call_err_pc_uninitialized, "PeerConnection belum diinisialisasi")
                    )
                )
                return@suspendCancellableCoroutine
            }

            pc.setLocalDescription(object : SdpObserver {
                override fun onSetSuccess() {
                    continuation.resume(Unit)
                }

                override fun onSetFailure(error: String?) {
                    continuation.resumeWithException(
                        Exception(
                            error ?: AppLocaleManager.getString(
                                R.string.voice_call_err_set_local_desc,
                                "Gagal menetapkan Local Description"
                            )
                        )
                    )
                }

                override fun onCreateSuccess(p0: SessionDescription?) {}
                override fun onCreateFailure(p0: String?) {}
            }, desc)
        }

    suspend fun setRemoteDescription(desc: SessionDescription): Unit =
        suspendCancellableCoroutine { continuation ->
            val pc = peerConnection ?: run {
                continuation.resumeWithException(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.voice_call_err_pc_uninitialized, "PeerConnection belum diinisialisasi")
                    )
                )
                return@suspendCancellableCoroutine
            }

            pc.setRemoteDescription(object : SdpObserver {
                override fun onSetSuccess() {
                    val buffered: List<IceCandidate>
                    synchronized(iceLock) {
                        hasRemoteDescription = true
                        buffered = pendingIceCandidates.toList()
                        pendingIceCandidates.clear()
                    }
                    buffered.forEach { pc.addIceCandidate(it) }
                    continuation.resume(Unit)
                }

                override fun onSetFailure(error: String?) {
                    continuation.resumeWithException(
                        Exception(
                            error ?: AppLocaleManager.getString(
                                R.string.voice_call_err_set_remote_desc,
                                "Gagal menetapkan Remote Description"
                            )
                        )
                    )
                }

                override fun onCreateSuccess(p0: SessionDescription?) {}
                override fun onCreateFailure(p0: String?) {}
            }, desc)
        }

    fun addIceCandidate(candidate: IceCandidate): Boolean {
        synchronized(iceLock) {
            if (!hasRemoteDescription || peerConnection == null) {
                pendingIceCandidates.add(candidate)
                return true
            }
        }
        return peerConnection?.addIceCandidate(candidate) ?: false
    }

    private fun defaultAudioMediaConstraints(): MediaConstraints = MediaConstraints().apply {
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
    }

    // --- Audio Routing & Focus Management ---

    fun startAudioRouting(isSpeaker: Boolean = false) {
        try {
            requestAudioFocus()
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = isSpeaker
            audioManager.isMicrophoneMute = false
        } catch (e: Exception) {
            Log.e(TAG, "Error starting audio routing: ${e.message}", e)
        }
    }

    fun setSpeakerphone(speakerOn: Boolean) {
        try {
            audioManager.isSpeakerphoneOn = speakerOn
        } catch (e: Exception) {
            Log.e(TAG, "Error setting speakerphone: ${e.message}", e)
        }
    }

    fun setMute(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
        try {
            audioManager.isMicrophoneMute = muted
        } catch (_: Exception) {}
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val playbackAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(playbackAttributes)
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener { focusChange ->
                    Log.d(TAG, "Audio focus changed: $focusChange")
                }
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                { focusChange -> Log.d(TAG, "Audio focus changed: $focusChange") },
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
        }
    }

    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus { }
            }
        } catch (_: Exception) {}
    }

    fun cleanup() {
        try {
            synchronized(iceLock) {
                hasRemoteDescription = false
                pendingIceCandidates.clear()
            }
            localAudioTrack?.setEnabled(false)
            localAudioTrack?.dispose()
            localAudioTrack = null

            audioSource?.dispose()
            audioSource = null

            peerConnection?.close()
            peerConnection?.dispose()
            peerConnection = null

            audioManager.isSpeakerphoneOn = false
            audioManager.mode = AudioManager.MODE_NORMAL
            abandonAudioFocus()
        } catch (e: Exception) {
            Log.e(TAG, "Error during WebRtc cleanup: ${e.message}", e)
        }
    }

    private val peerConnectionObserver = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) {
            events.onLocalIceCandidate(candidate)
        }

        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

        override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState) {
            Log.d(TAG, "ICE Connection State: $newState")
            events.onIceConnectionState(newState)
        }

        override fun onIceConnectionReceivingChange(receiving: Boolean) {}

        override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState) {
            Log.d(TAG, "ICE Gathering State: $newState")
        }

        override fun onAddStream(stream: MediaStream) {
            if (stream.audioTracks.isNotEmpty()) {
                val remoteTrack = stream.audioTracks[0]
                remoteTrack.setEnabled(true)
                events.onRemoteAudioTrackReceived(remoteTrack)
            }
        }

        override fun onRemoveStream(stream: MediaStream) {}

        override fun onDataChannel(channel: DataChannel) {}

        override fun onRenegotiationNeeded() {}

        override fun onAddTrack(receiver: RtpReceiver, mediaStreams: Array<out MediaStream>) {
            val track = receiver.track()
            if (track is AudioTrack) {
                track.setEnabled(true)
                events.onRemoteAudioTrackReceived(track)
            }
        }

        override fun onSignalingChange(newState: PeerConnection.SignalingState) {}
    }
}
