package com.jastipresu.domain.model

enum class CallStatus(val rawValue: String) {
    OFFERING("OFFERING"),
    RINGING("RINGING"),
    CONNECTED("CONNECTED"),
    REJECTED("REJECTED"),
    ENDED("ENDED"),
    MISSED("MISSED"),
    BUSY("BUSY");

    val isTerminal: Boolean
        get() = this in listOf(REJECTED, ENDED, MISSED, BUSY)

    val isActive: Boolean
        get() = this in listOf(OFFERING, RINGING, CONNECTED)

    companion object {
        fun fromString(value: String?): CallStatus = when (value?.uppercase()) {
            "OFFERING" -> OFFERING
            "RINGING" -> RINGING
            "CONNECTED" -> CONNECTED
            "REJECTED" -> REJECTED
            "ENDED" -> ENDED
            "MISSED" -> MISSED
            "BUSY" -> BUSY
            else -> ENDED
        }
    }
}

data class VoiceCallSession(
    val id: String = "",
    val callId: String = id,
    val conversationId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String? = null,
    val calleeId: String = "",
    val calleeName: String = "",
    val calleePhotoUrl: String? = null,
    val status: CallStatus = CallStatus.OFFERING,
    val sdpOffer: Map<String, Any?>? = null,
    val sdpAnswer: Map<String, Any?>? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val connectedAt: Long? = null,
    val endedAt: Long? = null,
    val durationSeconds: Int = 0,
    val endReason: String? = null,
    val participantIds: List<String> = emptyList()
) {
    fun toFirestoreMap(): Map<String, Any?> {
        val resolvedCallId = callId.ifBlank { id }
        val map = mutableMapOf<String, Any?>(
            "id" to resolvedCallId,
            "callId" to resolvedCallId,
            "conversationId" to conversationId,
            "callerId" to callerId,
            "callerName" to callerName,
            "calleeId" to calleeId,
            "receiverId" to calleeId,
            "calleeName" to calleeName,
            "status" to status.rawValue,
            "createdAt" to createdAt,
            "durationSeconds" to durationSeconds,
            "participantIds" to if (participantIds.isNotEmpty()) participantIds else listOf(callerId, calleeId)
        )
        if (!callerPhotoUrl.isNullOrBlank()) map["callerPhotoUrl"] = callerPhotoUrl
        if (!calleePhotoUrl.isNullOrBlank()) map["calleePhotoUrl"] = calleePhotoUrl
        if (sdpOffer != null) map["sdpOffer"] = sdpOffer
        if (sdpAnswer != null) map["sdpAnswer"] = sdpAnswer
        if (connectedAt != null) map["connectedAt"] = connectedAt
        if (endedAt != null) map["endedAt"] = endedAt
        if (!endReason.isNullOrBlank()) map["endReason"] = endReason
        return map
    }

    companion object {
        fun fromFirestoreMap(data: Map<String, Any?>?): VoiceCallSession? {
            if (data == null) return null
            val id = (data["id"] as? String)?.takeIf { it.isNotBlank() }
                ?: (data["callId"] as? String)?.takeIf { it.isNotBlank() }
                ?: return null
            val convId = data["conversationId"] as? String ?: return null
            val cId = data["callerId"] as? String ?: return null
            val eId = (data["calleeId"] as? String)?.takeIf { it.isNotBlank() }
                ?: (data["receiverId"] as? String)?.takeIf { it.isNotBlank() }
                ?: return null
            @Suppress("UNCHECKED_CAST")
            val pIds = data["participantIds"] as? List<String> ?: listOf(cId, eId)

            val rawStatus = data["status"] as? String
            val status = CallStatus.fromString(rawStatus)

            @Suppress("UNCHECKED_CAST")
            val offer = data["sdpOffer"] as? Map<String, Any?>
            @Suppress("UNCHECKED_CAST")
            val answer = data["sdpAnswer"] as? Map<String, Any?>

            val created = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            val connected = (data["connectedAt"] as? Number)?.toLong()
            val ended = (data["endedAt"] as? Number)?.toLong()
            val duration = (data["durationSeconds"] as? Number)?.toInt() ?: 0

            return VoiceCallSession(
                id = id,
                callId = id,
                conversationId = convId,
                callerId = cId,
                callerName = data["callerName"] as? String ?: "Mahasiswa",
                callerPhotoUrl = data["callerPhotoUrl"] as? String,
                calleeId = eId,
                calleeName = data["calleeName"] as? String ?: "Mahasiswa",
                calleePhotoUrl = data["calleePhotoUrl"] as? String,
                status = status,
                sdpOffer = offer,
                sdpAnswer = answer,
                createdAt = created,
                connectedAt = connected,
                endedAt = ended,
                durationSeconds = duration,
                endReason = data["endReason"] as? String,
                participantIds = pIds
            )
        }
    }
}

data class WebRtcIceCandidateModel(
    val id: String = "",
    val senderId: String = "",
    val sdpMid: String? = null,
    val sdpMLineIndex: Int = 0,
    val sdp: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "senderId" to senderId,
        "sdpMid" to sdpMid,
        "sdpMLineIndex" to sdpMLineIndex,
        "sdp" to sdp,
        "createdAt" to createdAt
    )

    companion object {
        fun fromFirestoreMap(id: String, data: Map<String, Any?>?): WebRtcIceCandidateModel? {
            if (data == null) return null
            val sdp = data["sdp"] as? String ?: return null
            val sender = data["senderId"] as? String ?: ""
            val mid = data["sdpMid"] as? String
            val lineIndex = (data["sdpMLineIndex"] as? Number)?.toInt() ?: 0
            val created = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            return WebRtcIceCandidateModel(
                id = id,
                senderId = sender,
                sdpMid = mid,
                sdpMLineIndex = lineIndex,
                sdp = sdp,
                createdAt = created
            )
        }
    }
}
