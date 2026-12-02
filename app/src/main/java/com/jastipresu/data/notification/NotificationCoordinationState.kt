package com.jastipresu.data.notification

import android.content.Intent

sealed interface AppNotificationAction {
    data class OpenChat(val conversationId: String) : AppNotificationAction
    data class IncomingCall(
        val conversationId: String,
        val callId: String,
        val autoAccept: Boolean,
    ) : AppNotificationAction
}

object NotificationIntentContract {
    const val ACTION_OPEN_CHAT = "com.jastipresu.action.OPEN_CHAT"
    const val ACTION_INCOMING_CALL_VIEW = "com.jastipresu.action.INCOMING_CALL_VIEW"
    const val ACTION_INCOMING_CALL_ACCEPT = "com.jastipresu.action.INCOMING_CALL_ACCEPT"
    const val ACTION_INCOMING_CALL_DECLINE = "com.jastipresu.action.INCOMING_CALL_DECLINE"

    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALLER_NAME = "extra_caller_name"

    fun parseAction(
        action: String?,
        conversationId: String?,
        callId: String?,
    ): AppNotificationAction? {
        val convId = conversationId?.trim().orEmpty()
        val cId = callId?.trim().orEmpty()
        return when (action) {
            ACTION_OPEN_CHAT -> if (convId.isNotBlank()) AppNotificationAction.OpenChat(convId) else null
            ACTION_INCOMING_CALL_VIEW -> if (convId.isNotBlank() && cId.isNotBlank()) {
                AppNotificationAction.IncomingCall(convId, cId, autoAccept = false)
            } else null
            ACTION_INCOMING_CALL_ACCEPT -> if (convId.isNotBlank() && cId.isNotBlank()) {
                AppNotificationAction.IncomingCall(convId, cId, autoAccept = true)
            } else null
            else -> null
        }
    }

    fun parseLaunchAction(intent: Intent?): AppNotificationAction? {
        if (intent == null) return null
        return parseAction(
            action = intent.action,
            conversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID),
            callId = intent.getStringExtra(EXTRA_CALL_ID),
        )
    }

    fun consumeLaunchAction(intent: Intent?): AppNotificationAction? {
        val parsed = parseLaunchAction(intent) ?: return null
        intent?.action = null
        intent?.removeExtra(EXTRA_CONVERSATION_ID)
        intent?.removeExtra(EXTRA_CALL_ID)
        intent?.removeExtra(EXTRA_CALLER_NAME)
        return parsed
    }
}

sealed interface ParsedFcmPayload {
    val recipientId: String
    val conversationId: String

    data class ChatMessage(
        override val recipientId: String,
        override val conversationId: String,
        val messageId: String,
        val senderId: String,
        val senderName: String,
        val messagePreview: String,
        val sentAtEpoch: Long,
    ) : ParsedFcmPayload

    data class IncomingCall(
        override val recipientId: String,
        override val conversationId: String,
        val callId: String,
        val callerId: String,
        val callerName: String,
        val sentAtEpoch: Long,
    ) : ParsedFcmPayload

    data class CallCancelled(
        override val recipientId: String,
        override val conversationId: String,
        val callId: String,
        val callerName: String,
        val reason: String,
    ) : ParsedFcmPayload
}

object FcmPayloadParser {
    const val TYPE_CHAT_MESSAGE = "CHAT_MESSAGE"
    const val TYPE_INCOMING_CALL = "INCOMING_CALL"
    const val TYPE_CALL_CANCELLED = "CALL_CANCELLED"

    fun parse(data: Map<String, String>): ParsedFcmPayload? {
        val type = data["type"]?.trim().orEmpty()
        val recipientId = data["recipientId"]?.trim().orEmpty()
        val conversationId = data["conversationId"]?.trim().orEmpty()
        if (type.isBlank() || recipientId.isBlank() || conversationId.isBlank()) return null

        val sentAtEpoch = data["sentAtEpoch"]?.trim()?.toLongOrNull() ?: 0L
        return when (type) {
            TYPE_CHAT_MESSAGE -> {
                ParsedFcmPayload.ChatMessage(
                    recipientId = recipientId,
                    conversationId = conversationId,
                    messageId = data["messageId"]?.trim().orEmpty(),
                    senderId = data["senderId"]?.trim().orEmpty(),
                    senderName = data["senderName"]?.trim().orEmpty(),
                    messagePreview = data["messagePreview"]?.trim().orEmpty(),
                    sentAtEpoch = sentAtEpoch
                )
            }
            TYPE_INCOMING_CALL -> {
                val callId = data["callId"]?.trim().orEmpty()
                if (callId.isBlank()) return null
                ParsedFcmPayload.IncomingCall(
                    recipientId = recipientId,
                    conversationId = conversationId,
                    callId = callId,
                    callerId = data["callerId"]?.trim().orEmpty(),
                    callerName = data["callerName"]?.trim().orEmpty(),
                    sentAtEpoch = sentAtEpoch
                )
            }
            TYPE_CALL_CANCELLED -> {
                val callId = data["callId"]?.trim().orEmpty()
                if (callId.isBlank()) return null
                ParsedFcmPayload.CallCancelled(
                    recipientId = recipientId,
                    conversationId = conversationId,
                    callId = callId,
                    callerName = data["callerName"]?.trim().orEmpty(),
                    reason = data["reason"]?.trim().orEmpty()
                )
            }
            else -> null
        }
    }

    fun isRecipientAuthorized(
        authenticatedUid: String?,
        payloadRecipientId: String,
        senderId: String = "",
    ): Boolean {
        val uid = authenticatedUid?.trim().orEmpty()
        if (uid.isBlank() || payloadRecipientId.isBlank()) return false
        if (uid != payloadRecipientId.trim()) return false
        if (senderId.isNotBlank() && senderId.trim() == uid) return false
        return true
    }
}

class NotificationDeduplicator(
    private val ttlMs: Long = 120_000L,
    private val maxEntries: Int = 128,
) {
    private val entries = LinkedHashMap<String, Long>()

    @Synchronized
    fun shouldShowChatNotification(
        conversationId: String,
        messageId: String?,
        timestampEpoch: Long,
        fromFcm: Boolean,
        isAppInForeground: Boolean,
        activeChatConversationId: String?,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (conversationId.isBlank()) return false
        if (isAppInForeground && activeChatConversationId == conversationId) return false
        if (fromFcm && isAppInForeground) return false

        pruneExpired(nowMs)

        val msgKey = messageId?.trim()?.takeIf { it.isNotEmpty() }?.let { "chat_msg:$it" }
        val convTsKey = if (timestampEpoch > 0L) "chat_conv_ts:$conversationId:$timestampEpoch" else null

        if (msgKey != null && entries.containsKey(msgKey)) return false
        if (convTsKey != null && entries.containsKey(convTsKey)) return false

        if (msgKey != null) putBounded(msgKey, nowMs)
        if (convTsKey != null) putBounded(convTsKey, nowMs)
        return true
    }

    @Synchronized
    fun shouldShowIncomingCallNotification(
        callId: String,
        activeCallId: String?,
        isAppInForeground: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (callId.isBlank()) return false
        if (isAppInForeground && activeCallId == callId) return false

        pruneExpired(nowMs)
        if (entries.containsKey("call_dismissed:$callId")) return false
        val callKey = "call:$callId"
        if (entries.containsKey(callKey)) return false

        putBounded(callKey, nowMs)
        return true
    }

    @Synchronized
    fun markCallDismissed(callId: String, nowMs: Long = System.currentTimeMillis()) {
        if (callId.isBlank()) return
        pruneExpired(nowMs)
        putBounded("call_dismissed:$callId", nowMs)
    }

    @Synchronized
    fun isCallDismissed(callId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (callId.isBlank()) return false
        pruneExpired(nowMs)
        return entries.containsKey("call_dismissed:$callId")
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    private fun putBounded(key: String, nowMs: Long) {
        entries[key] = nowMs
        while (entries.size > maxEntries) {
            val firstKey = entries.entries.firstOrNull()?.key ?: break
            entries.remove(firstKey)
        }
    }

    private fun pruneExpired(nowMs: Long) {
        val it = entries.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            if (nowMs - entry.value > ttlMs) {
                it.remove()
            }
        }
    }
}

object NotificationCoordinationState {
    @Volatile
    var isAppInForeground: Boolean = false

    @Volatile
    var activeChatConversationId: String? = null

    @Volatile
    var activeCallId: String? = null

    val deduplicator = NotificationDeduplicator()

    fun shouldShowChatNotification(
        conversationId: String,
        messageId: String? = null,
        timestampEpoch: Long = 0L,
        fromFcm: Boolean,
    ): Boolean {
        return deduplicator.shouldShowChatNotification(
            conversationId = conversationId,
            messageId = messageId,
            timestampEpoch = timestampEpoch,
            fromFcm = fromFcm,
            isAppInForeground = isAppInForeground,
            activeChatConversationId = activeChatConversationId,
        )
    }

    fun shouldShowIncomingCallNotification(callId: String): Boolean {
        return deduplicator.shouldShowIncomingCallNotification(
            callId = callId,
            activeCallId = activeCallId,
            isAppInForeground = isAppInForeground,
        )
    }

    fun markCallDismissed(callId: String) {
        deduplicator.markCallDismissed(callId)
    }

    fun isCallDismissed(callId: String): Boolean {
        return deduplicator.isCallDismissed(callId)
    }
}
