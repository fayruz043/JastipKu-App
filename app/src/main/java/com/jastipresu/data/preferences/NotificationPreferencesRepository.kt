package com.jastipresu.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

@Immutable
data class NotificationPreferences(
    val chatNotificationsEnabled: Boolean = true,
    val orderUpdateNotificationsEnabled: Boolean = true,
    val soundAndVibrationEnabled: Boolean = true,
    val hasPromptedNotificationPermission: Boolean = false,
)

interface NotificationPreferencesRepository {
    val preferences: Flow<NotificationPreferences>
    suspend fun savePreferences(preferences: NotificationPreferences)
    suspend fun updateChatNotifications(enabled: Boolean)
    suspend fun updateOrderUpdateNotifications(enabled: Boolean)
    suspend fun updateSoundAndVibration(enabled: Boolean)
    suspend fun markNotificationPermissionPrompted() {}
}

private val Context.jastipkuNotificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jastipku_notification_preferences"
)

class DataStoreNotificationPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : NotificationPreferencesRepository {

    override val preferences: Flow<NotificationPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            NotificationPreferences(
                chatNotificationsEnabled = prefs[KEY_CHAT_NOTIF] ?: true,
                orderUpdateNotificationsEnabled = prefs[KEY_ORDER_UPDATE_NOTIF] ?: true,
                soundAndVibrationEnabled = prefs[KEY_SOUND_VIBRATION] ?: true,
                hasPromptedNotificationPermission = prefs[KEY_PERMISSION_PROMPTED] ?: false,
            )
        }

    override suspend fun savePreferences(preferences: NotificationPreferences) {
        dataStore.edit { mutablePrefs ->
            mutablePrefs[KEY_CHAT_NOTIF] = preferences.chatNotificationsEnabled
            mutablePrefs[KEY_ORDER_UPDATE_NOTIF] = preferences.orderUpdateNotificationsEnabled
            mutablePrefs[KEY_SOUND_VIBRATION] = preferences.soundAndVibrationEnabled
        }
    }

    override suspend fun updateChatNotifications(enabled: Boolean) {
        dataStore.edit { it[KEY_CHAT_NOTIF] = enabled }
    }

    override suspend fun updateOrderUpdateNotifications(enabled: Boolean) {
        dataStore.edit { it[KEY_ORDER_UPDATE_NOTIF] = enabled }
    }

    override suspend fun updateSoundAndVibration(enabled: Boolean) {
        dataStore.edit { it[KEY_SOUND_VIBRATION] = enabled }
    }

    override suspend fun markNotificationPermissionPrompted() {
        dataStore.edit { it[KEY_PERMISSION_PROMPTED] = true }
    }

    companion object {
        val KEY_CHAT_NOTIF = booleanPreferencesKey("chat_notifications_enabled")
        val KEY_ORDER_UPDATE_NOTIF = booleanPreferencesKey("order_update_notifications_enabled")
        val KEY_SOUND_VIBRATION = booleanPreferencesKey("sound_vibration_enabled")
        val KEY_PERMISSION_PROMPTED = booleanPreferencesKey("notification_permission_prompted")

        fun fromContext(context: Context): DataStoreNotificationPreferencesRepository {
            return DataStoreNotificationPreferencesRepository(
                dataStore = context.applicationContext.jastipkuNotificationDataStore
            )
        }
    }
}
