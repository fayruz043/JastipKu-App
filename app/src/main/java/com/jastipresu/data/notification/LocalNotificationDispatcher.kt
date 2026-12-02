package com.jastipresu.data.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.jastipresu.MainActivity
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.ui.IncomingCallActivity

interface LocalNotificationDispatcher {
    fun notifyNewChatMessage(
        conversationId: String,
        senderName: String,
        messagePreview: String,
        preferences: NotificationPreferences,
    ): Boolean

    fun notifyOrderStatusChanged(
        orderId: String,
        itemName: String,
        statusDisplayName: String,
        preferences: NotificationPreferences,
    ): Boolean

    fun notifyIncomingVoiceCall(
        conversationId: String,
        callId: String,
        callerName: String,
        preferences: NotificationPreferences,
    ): Boolean = false

    fun notifyMissedVoiceCall(
        conversationId: String,
        callId: String,
        callerName: String,
        preferences: NotificationPreferences,
    ): Boolean = false

    fun cancelIncomingCallNotification(callId: String) {}
}

class AndroidLocalNotificationDispatcher(
    private val context: Context,
) : LocalNotificationDispatcher {

    private val appContext = context.applicationContext.also {
        AppLocaleManager.initContext(it)
    }

    private fun localizedContext(): Context {
        return AppLocaleManager.createLocalizedConfigurationContext(
            appContext,
            AppLocaleManager.currentLanguage.value
        )
    }

    override fun notifyNewChatMessage(
        conversationId: String,
        senderName: String,
        messagePreview: String,
        preferences: NotificationPreferences,
    ): Boolean {
        if (!preferences.chatNotificationsEnabled) return false
        if (!canPostNotifications()) return false

        val resCtx = localizedContext()
        ensureNotificationChannels(resCtx)
        val channelId = if (preferences.soundAndVibrationEnabled) {
            CHANNEL_CHAT_SOUND
        } else {
            CHANNEL_CHAT_SILENT
        }

        val openChatIntent = Intent(appContext, MainActivity::class.java).apply {
            action = NotificationIntentContract.ACTION_OPEN_CHAT
            putExtra(NotificationIntentContract.EXTRA_CONVERSATION_ID, conversationId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val chatPendingIntent = PendingIntent.getActivity(
            appContext,
            chatNotificationId(conversationId),
            openChatIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_jastipku_notification)
            .setContentTitle(
                senderName.ifBlank { resCtx.getString(R.string.notif_chat_default_title) }
            )
            .setContentText(
                messagePreview.ifBlank { resCtx.getString(R.string.notif_chat_default_body) }
            )
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(chatPendingIntent)
            .setPriority(
                if (preferences.soundAndVibrationEnabled) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_LOW
            )
            .setAutoCancel(true)
            .setSilent(!preferences.soundAndVibrationEnabled)
            .build()

        return runCatching {
            NotificationManagerCompat.from(appContext)
                .notify(chatNotificationId(conversationId), notification)
            android.util.Log.d("JastipKuNotif", "Chat notification posted successfully for conversation=$conversationId")
            true
        }.getOrElse { e ->
            android.util.Log.e("JastipKuNotif", "Failed posting chat notification: ${e.message}", e)
            false
        }
    }

    override fun notifyOrderStatusChanged(
        orderId: String,
        itemName: String,
        statusDisplayName: String,
        preferences: NotificationPreferences,
    ): Boolean {
        if (!preferences.orderUpdateNotificationsEnabled) return false
        if (!canPostNotifications()) return false

        val resCtx = localizedContext()
        ensureNotificationChannels(resCtx)
        val channelId = if (preferences.soundAndVibrationEnabled) {
            CHANNEL_ORDER_SOUND
        } else {
            CHANNEL_ORDER_SILENT
        }

        val title = if (orderId.isNotBlank()) {
            resCtx.getString(R.string.notif_order_title_with_id, orderId)
        } else {
            resCtx.getString(R.string.notif_order_title_default)
        }
        val statusText = statusDisplayName.ifBlank {
            resCtx.getString(R.string.notif_order_status_updated_fallback)
        }
        val statusLine = resCtx.getString(R.string.notif_order_status_prefix, statusText)
        val body = buildString {
            if (itemName.isNotBlank()) {
                append(itemName)
                append(" · ")
            }
            append(statusLine)
        }

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            orderNotificationId(orderId),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_jastipku_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)
            .setPriority(
                if (preferences.soundAndVibrationEnabled) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_LOW
            )
            .setAutoCancel(true)
            .setSilent(!preferences.soundAndVibrationEnabled)
            .build()

        return runCatching {
            NotificationManagerCompat.from(appContext)
                .notify(orderNotificationId(orderId), notification)
            true
        }.getOrDefault(false)
    }

    override fun notifyIncomingVoiceCall(
        conversationId: String,
        callId: String,
        callerName: String,
        preferences: NotificationPreferences,
    ): Boolean {
        if (!canPostNotifications()) return false
        if (conversationId.isBlank() || callId.isBlank()) return false

        val resCtx = localizedContext()
        ensureNotificationChannels(resCtx)
        val channelId = if (preferences.soundAndVibrationEnabled) {
            CHANNEL_CALL_SOUND
        } else {
            CHANNEL_CALL_SILENT
        }

        val resolvedCaller = callerName.ifBlank { resCtx.getString(R.string.voice_call_caller_fallback) }
        val requestBase = callNotificationId(callId)

        val acceptIntent = Intent(appContext, MainActivity::class.java).apply {
            action = NotificationIntentContract.ACTION_INCOMING_CALL_ACCEPT
            putExtra(NotificationIntentContract.EXTRA_CONVERSATION_ID, conversationId)
            putExtra(NotificationIntentContract.EXTRA_CALL_ID, callId)
            putExtra(NotificationIntentContract.EXTRA_CALLER_NAME, resolvedCaller)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val acceptPendingIntent = PendingIntent.getActivity(
            appContext,
            requestBase + 1,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(appContext, IncomingCallActionReceiver::class.java).apply {
            action = NotificationIntentContract.ACTION_INCOMING_CALL_DECLINE
            putExtra(NotificationIntentContract.EXTRA_CONVERSATION_ID, conversationId)
            putExtra(NotificationIntentContract.EXTRA_CALL_ID, callId)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestBase + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val incomingActivityIntent = Intent(appContext, IncomingCallActivity::class.java).apply {
            action = NotificationIntentContract.ACTION_INCOMING_CALL_VIEW
            putExtra(NotificationIntentContract.EXTRA_CONVERSATION_ID, conversationId)
            putExtra(NotificationIntentContract.EXTRA_CALL_ID, callId)
            putExtra(NotificationIntentContract.EXTRA_CALLER_NAME, resolvedCaller)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
        }
        val incomingActivityPendingIntent = PendingIntent.getActivity(
            appContext,
            requestBase + 3,
            incomingActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callerPerson = Person.Builder()
            .setName(resolvedCaller)
            .setImportant(true)
            .build()

        val callStyle = NotificationCompat.CallStyle.forIncomingCall(
            callerPerson,
            declinePendingIntent,
            acceptPendingIntent
        )

        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_jastipku_notification)
            .setContentTitle(resolvedCaller)
            .setContentText(resCtx.getString(R.string.notif_call_incoming_title))
            .setSubText(resCtx.getString(R.string.notif_call_incoming_subtitle))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setTimeoutAfter(INCOMING_CALL_TIMEOUT_MS)
            .setContentIntent(incomingActivityPendingIntent)
            .setStyle(callStyle)
            .setSilent(!preferences.soundAndVibrationEnabled)

        if (canUseFullScreenIntent()) {
            builder.setFullScreenIntent(incomingActivityPendingIntent, true)
        }

        val notification = builder.build().apply {
            if (preferences.soundAndVibrationEnabled) {
                flags = flags or Notification.FLAG_INSISTENT
            }
        }

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(requestBase, notification)
            android.util.Log.d("JastipKuNotif", "Incoming call notification posted successfully for callId=$callId")
            true
        }.getOrElse { e ->
            android.util.Log.e("JastipKuNotif", "Failed posting incoming call notification: ${e.message}", e)
            false
        }
    }

    override fun notifyMissedVoiceCall(
        conversationId: String,
        callId: String,
        callerName: String,
        preferences: NotificationPreferences,
    ): Boolean {
        cancelIncomingCallNotification(callId)
        if (!canPostNotifications()) return false
        if (conversationId.isBlank()) return false

        val resCtx = localizedContext()
        ensureNotificationChannels(resCtx)
        val channelId = if (preferences.soundAndVibrationEnabled) {
            CHANNEL_CHAT_SOUND
        } else {
            CHANNEL_CHAT_SILENT
        }

        val resolvedCaller = callerName.ifBlank { resCtx.getString(R.string.voice_call_caller_fallback) }
        val openChatIntent = Intent(appContext, MainActivity::class.java).apply {
            action = NotificationIntentContract.ACTION_OPEN_CHAT
            putExtra(NotificationIntentContract.EXTRA_CONVERSATION_ID, conversationId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val chatPendingIntent = PendingIntent.getActivity(
            appContext,
            chatNotificationId(conversationId),
            openChatIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_jastipku_notification)
            .setContentTitle(resCtx.getString(R.string.notif_call_missed_title))
            .setContentText(resCtx.getString(R.string.notif_call_missed_body, resolvedCaller))
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(chatPendingIntent)
            .setAutoCancel(true)
            .setSilent(!preferences.soundAndVibrationEnabled)
            .build()

        return runCatching {
            NotificationManagerCompat.from(appContext)
                .notify(missedCallNotificationId(callId), notification)
            true
        }.getOrDefault(false)
    }

    override fun cancelIncomingCallNotification(callId: String) {
        if (callId.isBlank()) return
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(callNotificationId(callId))
        }
    }

    fun canUseFullScreenIntent(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return runCatching { manager.canUseFullScreenIntent() }.getOrDefault(false)
    }

    fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return runCatching { NotificationManagerCompat.from(appContext).areNotificationsEnabled() }
            .getOrDefault(true)
    }

    private fun ensureNotificationChannels(resCtx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ringtoneAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channels = listOf(
            NotificationChannel(
                CHANNEL_CHAT_SOUND,
                resCtx.getString(R.string.notif_channel_chat_sound_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = resCtx.getString(R.string.notif_channel_chat_sound_desc)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
            NotificationChannel(
                CHANNEL_CHAT_SILENT,
                resCtx.getString(R.string.notif_channel_chat_silent_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = resCtx.getString(R.string.notif_channel_chat_silent_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
            NotificationChannel(
                CHANNEL_ORDER_SOUND,
                resCtx.getString(R.string.notif_channel_order_sound_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = resCtx.getString(R.string.notif_channel_order_sound_desc)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
            NotificationChannel(
                CHANNEL_ORDER_SILENT,
                resCtx.getString(R.string.notif_channel_order_silent_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = resCtx.getString(R.string.notif_channel_order_silent_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
            NotificationChannel(
                CHANNEL_CALL_SOUND,
                resCtx.getString(R.string.notif_channel_call_sound_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = resCtx.getString(R.string.notif_channel_call_sound_desc)
                setSound(ringtoneUri, ringtoneAttributes)
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 600L, 400L, 600L, 400L)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
            NotificationChannel(
                CHANNEL_CALL_SILENT,
                resCtx.getString(R.string.notif_channel_call_silent_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = resCtx.getString(R.string.notif_channel_call_silent_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        manager.createNotificationChannels(channels)
    }

    companion object {
        const val CHANNEL_CHAT_SOUND = "jastipku_chat_sound"
        const val CHANNEL_CHAT_SILENT = "jastipku_chat_silent"
        const val CHANNEL_ORDER_SOUND = "jastipku_order_sound"
        const val CHANNEL_ORDER_SILENT = "jastipku_order_silent"
        const val CHANNEL_CALL_SOUND = "jastipku_call_incoming_sound"
        const val CHANNEL_CALL_SILENT = "jastipku_call_incoming_silent"

        private const val INCOMING_CALL_TIMEOUT_MS = 40_000L

        internal fun chatNotificationId(conversationId: String): Int =
            10_000 + (conversationId.hashCode() and 0x7FFF)

        internal fun orderNotificationId(orderId: String): Int =
            20_000 + (orderId.hashCode() and 0x7FFF)

        internal fun callNotificationId(callId: String): Int =
            30_000 + (callId.hashCode() and 0x3FFF) * 4

        internal fun missedCallNotificationId(callId: String): Int =
            50_000 + (callId.hashCode() and 0x7FFF)
    }
}
