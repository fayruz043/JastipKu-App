package com.jastipresu.data.notification

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import com.jastipresu.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

private const val TAG = "FcmTokenManager"
private const val PRES_UNIV_DOMAIN = "@student.president.ac.id"

private val Context.jastipkuFcmDeviceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jastipku_fcm_device_state"
)

interface FcmTokenRepository {
    suspend fun getOrCreateDeviceId(): String
    suspend fun syncTokenForUser(userId: String): Result<Unit>
    suspend fun onNewTokenReceived(token: String)
    suspend fun unregisterDeviceTokenForUser(userId: String): Result<Unit>
}

class FirestoreFcmTokenRepository(
    context: Context,
    private val firestoreProvider: () -> FirebaseFirestore = {
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    },
    private val authProvider: () -> FirebaseAuth = { FirebaseAuth.getInstance() },
    private val messagingProvider: () -> FirebaseMessaging = { FirebaseMessaging.getInstance() },
) : FcmTokenRepository {

    private val appContext = context.applicationContext
    private val dataStore = appContext.jastipkuFcmDeviceDataStore
    private val firestore: FirebaseFirestore by lazy { firestoreProvider() }
    private val auth: FirebaseAuth by lazy { authProvider() }
    private val messaging: FirebaseMessaging by lazy { messagingProvider() }

    private fun isAuthorizedCampusEmail(email: String?): Boolean =
        email.orEmpty().trim().lowercase().endsWith(PRES_UNIV_DOMAIN)

    override suspend fun getOrCreateDeviceId(): String = withContext(Dispatchers.IO) {
        val prefs = dataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .first()
        val existing = prefs[KEY_DEVICE_ID]?.trim().orEmpty()
        if (existing.length >= 8) {
            return@withContext existing
        }
        val generated = "and_${UUID.randomUUID()}"
        dataStore.edit { mutable ->
            val current = mutable[KEY_DEVICE_ID]?.trim().orEmpty()
            if (current.length < 8) {
                mutable[KEY_DEVICE_ID] = generated
            }
        }
        val persisted = dataStore.data
            .catch { emit(emptyPreferences()) }
            .first()[KEY_DEVICE_ID]
            ?.trim()
            .orEmpty()
        persisted.ifBlank { generated }
    }

    override suspend fun syncTokenForUser(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val currentUser = auth.currentUser
        val uid = userId.trim()
        if (uid.isBlank() || currentUser == null || currentUser.uid != uid || !isAuthorizedCampusEmail(currentUser.email)) {
            return@withContext Result.failure(IllegalStateException("Unauthenticated FCM token sync rejected."))
        }

        try {
            val deviceId = getOrCreateDeviceId()
            val prefs = dataStore.data.catch { emit(emptyPreferences()) }.first()
            val pendingToken = prefs[KEY_PENDING_TOKEN]?.trim().orEmpty()
            val token = if (pendingToken.length in 20..512) {
                pendingToken
            } else {
                messaging.token.await().trim()
            }
            if (token.length !in 20..512) {
                return@withContext Result.failure(IllegalStateException("Invalid FCM registration token."))
            }

            writeTokenDocument(uid, deviceId, token)
            dataStore.edit { mutable ->
                mutable[KEY_PENDING_TOKEN] = token
                mutable[KEY_LAST_SYNCED_UID] = uid
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed syncing FCM token for $uid: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun onNewTokenReceived(token: String) {
        val normalized = token.trim()
        if (normalized.length !in 20..512) return

        withContext(Dispatchers.IO) {
            try {
                dataStore.edit { mutable ->
                    mutable[KEY_PENDING_TOKEN] = normalized
                }
                val currentUser = auth.currentUser
                if (currentUser != null && isAuthorizedCampusEmail(currentUser.email)) {
                    val deviceId = getOrCreateDeviceId()
                    writeTokenDocument(currentUser.uid, deviceId, normalized)
                    dataStore.edit { mutable ->
                        mutable[KEY_LAST_SYNCED_UID] = currentUser.uid
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "onNewTokenReceived sync deferred: ${e.message}")
            }
        }
    }

    override suspend fun unregisterDeviceTokenForUser(userId: String): Result<Unit> =
        withContext(Dispatchers.IO + NonCancellable) {
            val uid = userId.trim()
            if (uid.isBlank()) return@withContext Result.success(Unit)
            try {
                val deviceId = getOrCreateDeviceId()
                firestore.collection("users")
                    .document(uid)
                    .collection("fcm_tokens")
                    .document(deviceId)
                    .delete()
                    .await()
                dataStore.edit { mutable ->
                    if (mutable[KEY_LAST_SYNCED_UID] == uid) {
                        mutable.remove(KEY_LAST_SYNCED_UID)
                    }
                }
                Result.success(Unit)
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    Result.success(Unit)
                } else {
                    Log.w(TAG, "Best-effort FCM token cleanup skipped: ${e.message}")
                    Result.failure(e)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Best-effort FCM token cleanup skipped: ${e.message}")
                Result.failure(e)
            }
        }

    private suspend fun writeTokenDocument(uid: String, deviceId: String, token: String) {
        val payload = buildFcmTokenPayload(deviceId = deviceId, token = token)
        firestore.collection("users")
            .document(uid)
            .collection("fcm_tokens")
            .document(deviceId)
            .set(payload)
            .await()
    }

    companion object {
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
        private val KEY_PENDING_TOKEN = stringPreferencesKey("pending_fcm_token")
        private val KEY_LAST_SYNCED_UID = stringPreferencesKey("last_synced_uid")

        fun buildFcmTokenPayload(deviceId: String, token: String): Map<String, Any> = mapOf(
            "token" to token.trim(),
            "deviceId" to deviceId.trim(),
            "platform" to "android",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}
