package com.jastipresu.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class Conversation(
    val id: String = "",
    val participantId: String = "",
    val participantName: String = "",
    val participantPhotoUrl: String? = null,
    val participantPhotos: Map<String, String> = emptyMap(),
    val participantMajor: String = "Industrial Engineering · Batch 24",
    val role: String = "Jastiper",
    val latestMessage: String = "",
    val timestamp: String = "",
    val unreadCount: Int = 0,
    val orderContext: String = "",
    val relatedOrderId: String? = null,
    val timestampEpoch: Long = System.currentTimeMillis(),
    val participantIds: List<String> = emptyList(),
    val lastSenderId: String = "",
    val unreadCounts: Map<String, Int> = emptyMap(),
    val activeCallId: String? = null,
) {
    fun toFirestoreMap(): Map<String, Any?> {
        val photosMap = if (participantPhotos.isNotEmpty()) {
            participantPhotos
        } else if (!participantPhotoUrl.isNullOrBlank() && participantId.isNotBlank()) {
            mapOf(participantId to participantPhotoUrl)
        } else {
            emptyMap()
        }
        val map = mutableMapOf<String, Any?>(
            "id" to id,
            "participantIds" to participantIds,
            "participantNames" to mapOf(participantId to participantName),
            "latestMessage" to latestMessage,
            "lastSenderId" to lastSenderId,
            "timestamp" to timestamp,
            "timestampEpoch" to timestampEpoch,
            "unreadCounts" to unreadCounts,
            "orderContext" to orderContext,
            "relatedOrderId" to relatedOrderId
        )
        if (photosMap.isNotEmpty()) {
            map["participantPhotos"] = photosMap
        }
        if (!activeCallId.isNullOrBlank()) {
            map["activeCallId"] = activeCallId
        }
        return map
    }

    companion object {
        fun fromFirestoreMap(data: Map<String, Any?>?, currentUserId: String): Conversation? {
            if (data == null) return null
            val id = data["id"] as? String ?: return null
            @Suppress("UNCHECKED_CAST")
            val pIds = data["participantIds"] as? List<String> ?: emptyList()
            val otherUserId = pIds.firstOrNull { it != currentUserId } ?: pIds.firstOrNull() ?: ""

            @Suppress("UNCHECKED_CAST")
            val pNames = data["participantNames"] as? Map<String, String> ?: emptyMap()
            val otherUserName = pNames[otherUserId] ?: (data["participantName"] as? String) ?: "Mahasiswa PresUniv"

            @Suppress("UNCHECKED_CAST")
            val pPhotos = (data["participantPhotos"] as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (k, v) ->
                    val key = k as? String
                    val value = v as? String
                    if (!key.isNullOrBlank() && !value.isNullOrBlank()) key to value else null
                }
                ?.toMap() ?: emptyMap()
            val otherPhoto = pPhotos[otherUserId] ?: (data["participantPhotoUrl"] as? String)

            @Suppress("UNCHECKED_CAST")
            val uCounts = (data["unreadCounts"] as? Map<String, Number>)?.mapValues { it.value.toInt() } ?: emptyMap()
            val unreadCountForMe = uCounts[currentUserId] ?: (data["unreadCount"] as? Number)?.toInt() ?: 0

            val orderCtx = data["orderContext"] as? String ?: ""
            val relOrderId = data["relatedOrderId"] as? String
            val actCallId = data["activeCallId"] as? String

            return Conversation(
                id = id,
                participantId = otherUserId,
                participantName = otherUserName,
                participantPhotoUrl = otherPhoto,
                participantPhotos = pPhotos,
                participantMajor = "Industrial Engineering · Batch 24",
                role = if (orderCtx.contains("Jastiper", ignoreCase = true)) "Jastiper" else "Buyer",
                latestMessage = data["latestMessage"] as? String ?: "",
                timestamp = data["timestamp"] as? String ?: "",
                unreadCount = unreadCountForMe,
                orderContext = orderCtx,
                relatedOrderId = relOrderId,
                timestampEpoch = (data["timestampEpoch"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                participantIds = pIds,
                lastSenderId = data["lastSenderId"] as? String ?: "",
                unreadCounts = uCounts,
                activeCallId = actCallId
            )
        }
    }
}

@Immutable
data class ChatMessage(
    val id: String = "",
    val conversationId: String = "",
    val senderName: String = "",
    val text: String = "",
    val timestamp: String = "",
    val isFromMe: Boolean = false,
    val senderId: String = "",
    val receiverId: String = "",
    val timestampEpoch: Long = System.currentTimeMillis(),
    val attachmentType: String? = null,
    val attachmentTitle: String? = null,
    val attachmentSubtitle: String? = null,
    val messageId: String = id,
    val messageType: String = TYPE_TEXT,
    val imageUrl: String? = null,
    val storagePath: String? = null,
    val createdAt: Long = timestampEpoch,
    val status: String = STATUS_SENT,
    val localPreviewUri: String? = null,
    val uploadProgress: Float? = null,
    val errorMessage: String? = null,
) {
    val isImageMessage: Boolean
        get() = messageType == TYPE_IMAGE || !imageUrl.isNullOrBlank() || !localPreviewUri.isNullOrBlank()

    val isCallMessage: Boolean
        get() = messageType == TYPE_CALL

    fun toFirestoreMap(): Map<String, Any?> {
        val resolvedMessageId = messageId.ifBlank { id }
        val resolvedCreatedAt = if (createdAt > 0L) createdAt else timestampEpoch
        val map = mutableMapOf<String, Any?>(
            "id" to id,
            "messageId" to resolvedMessageId,
            "conversationId" to conversationId,
            "senderId" to senderId,
            "receiverId" to receiverId,
            "senderName" to senderName,
            "text" to text,
            "timestamp" to timestamp,
            "timestampEpoch" to timestampEpoch,
            "createdAt" to resolvedCreatedAt,
            "messageType" to messageType,
            "status" to status,
            "attachmentType" to attachmentType,
            "attachmentTitle" to attachmentTitle,
            "attachmentSubtitle" to attachmentSubtitle
        )
        if (!imageUrl.isNullOrBlank()) {
            map["imageUrl"] = imageUrl
        }
        if (!storagePath.isNullOrBlank()) {
            map["storagePath"] = storagePath
        }
        return map
    }

    companion object {
        const val TYPE_TEXT = "TEXT"
        const val TYPE_IMAGE = "IMAGE"
        const val TYPE_CALL = "CALL"

        const val STATUS_UPLOADING = "UPLOADING"
        const val STATUS_SENT = "SENT"
        const val STATUS_FAILED = "FAILED"

        private fun extractEpoch(raw: Any?): Long? = when (raw) {
            is Number -> raw.toLong()
            is com.google.firebase.Timestamp -> raw.toDate().time
            else -> null
        }

        fun fromFirestoreMap(data: Map<String, Any?>?, currentUserId: String): ChatMessage? {
            if (data == null) return null
            val id = (data["id"] as? String)?.takeIf { it.isNotBlank() }
                ?: (data["messageId"] as? String)?.takeIf { it.isNotBlank() }
                ?: return null
            val messageId = (data["messageId"] as? String)?.takeIf { it.isNotBlank() } ?: id
            val senderId = data["senderId"] as? String ?: ""
            val receiverId = data["receiverId"] as? String ?: ""
            val epoch = extractEpoch(data["timestampEpoch"])
                ?: extractEpoch(data["createdAt"])
                ?: System.currentTimeMillis()
            val created = extractEpoch(data["createdAt"]) ?: epoch
            val rawImageUrl = (data["imageUrl"] as? String)?.takeIf { it.isNotBlank() }
            val rawStoragePath = (data["storagePath"] as? String)?.takeIf { it.isNotBlank() }
            val rawType = (data["messageType"] as? String)?.takeIf { it.isNotBlank() }
                ?: if (rawImageUrl != null) TYPE_IMAGE else TYPE_TEXT
            val rawStatus = (data["status"] as? String)?.takeIf { it.isNotBlank() } ?: STATUS_SENT

            return ChatMessage(
                id = id,
                conversationId = data["conversationId"] as? String ?: "",
                senderName = data["senderName"] as? String ?: "Mahasiswa",
                text = data["text"] as? String ?: "",
                timestamp = data["timestamp"] as? String ?: "",
                isFromMe = senderId == currentUserId,
                senderId = senderId,
                receiverId = receiverId,
                timestampEpoch = epoch,
                attachmentType = data["attachmentType"] as? String,
                attachmentTitle = data["attachmentTitle"] as? String,
                attachmentSubtitle = data["attachmentSubtitle"] as? String,
                messageId = messageId,
                messageType = rawType,
                imageUrl = rawImageUrl,
                storagePath = rawStoragePath,
                createdAt = created,
                status = rawStatus
            )
        }
    }
}
