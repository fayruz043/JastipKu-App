package com.jastipresu.data.repository

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.OnProgressListener
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storageMetadata
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.domain.model.UserMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "UserRepository"
private const val PRES_UNIV_DOMAIN = "@student.president.ac.id"

sealed interface AuthResult {
    data object Success : AuthResult
    data class Error(val message: String) : AuthResult
}

interface UserRepository {
    fun getCurrentUser(): Flow<User?>
    fun getFirebaseUser(): Flow<FirebaseUser?>
    fun currentFirebaseUser(): FirebaseUser? = null
    fun isUserSignedIn(): Boolean
    fun toggleUserMode()
    fun updateDefaultDropOff(location: DropOffLocation)
    suspend fun signInWithGoogleIdToken(idToken: String): AuthResult
    fun signOut()

    suspend fun updateDefaultJastipFee(amountIdr: Long): Result<String> =
        Result.failure(UnsupportedOperationException("Not supported"))

    suspend fun uploadProfilePhoto(imageBytes: ByteArray): Result<String> =
        Result.failure(UnsupportedOperationException("Not supported"))

    suspend fun uploadProfilePhoto(
        imageBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<String> {
        onProgress(0.15f)
        return uploadProfilePhoto(imageBytes).also { if (it.isSuccess) onProgress(1f) }
    }

    suspend fun deleteProfilePhoto(): Result<Unit> =
        Result.failure(UnsupportedOperationException("Not supported"))

    suspend fun uploadQrisImage(imageBytes: ByteArray): Result<String> =
        Result.failure(UnsupportedOperationException("Not supported"))

    suspend fun uploadQrisImage(
        imageBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<String> {
        onProgress(0.15f)
        return uploadQrisImage(imageBytes).also { if (it.isSuccess) onProgress(1f) }
    }

    suspend fun deleteQrisImage(): Result<Unit> =
        Result.failure(UnsupportedOperationException("Not supported"))

    fun getUserAddresses(): Flow<List<UserAddress>> = flowOf(emptyList())
    fun getAddresses(): Flow<List<UserAddress>> = getUserAddresses()

    suspend fun saveUserAddress(address: UserAddress): Result<UserAddress> = Result.success(address)
    suspend fun saveAddress(address: UserAddress): Result<Unit> = saveUserAddress(address).map { }

    suspend fun deleteUserAddress(addressId: String): Result<Unit> = Result.success(Unit)
    suspend fun deleteAddress(addressId: String): Result<Unit> = deleteUserAddress(addressId)

    suspend fun setPrimaryAddress(addressId: String): Result<Unit> = Result.success(Unit)
    suspend fun setDefaultAddress(addressId: String): Result<Unit> = setPrimaryAddress(addressId)
}

class UserRepositoryImpl(
    private val firestoreProvider: () -> FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val storageProvider: () -> FirebaseStorage = { AccountMediaUtils.resolveFirebaseStorage(auth) },
    private val fcmTokenUnregister: (suspend (String) -> Unit)? = null,
) : UserRepository {

    constructor(
        firestore: FirebaseFirestore,
        auth: FirebaseAuth = FirebaseAuth.getInstance()
    ) : this({ firestore }, auth)

    constructor(context: Context) : this(
        firestoreProvider = {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        },
        auth = FirebaseAuth.getInstance(),
        storageProvider = { AccountMediaUtils.resolveFirebaseStorage(FirebaseAuth.getInstance()) },
        fcmTokenUnregister = { uid ->
            com.jastipresu.data.notification.FirestoreFcmTokenRepository(context.applicationContext)
                .unregisterDeviceTokenForUser(uid)
        }
    )

    private val firestore: FirebaseFirestore by lazy { firestoreProvider() }
    private val storage: FirebaseStorage by lazy {
        storageProvider().apply {
            runCatching {
                maxUploadRetryTimeMillis = 30_000L
                maxDownloadRetryTimeMillis = 20_000L
                maxOperationRetryTimeMillis = 20_000L
            }
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val provisioningMutex = Mutex()
    private val _currentUser = MutableStateFlow<User?>(null)
    private val _firebaseUser = MutableStateFlow(authorizedUserOrNull(auth.currentUser))
    private var userListener: ListenerRegistration? = null
    private var qrisListener: ListenerRegistration? = null
    private var addressesListener: ListenerRegistration? = null
    private val _addresses = MutableStateFlow<List<UserAddress>>(emptyList())

    @Volatile
    private var ownerQrisUrl: String? = null

    @Volatile
    private var hasQrisSnapshot: Boolean = false

    @Volatile
    private var authSessionGeneration: Long = 0L

    private fun isAuthorizedCampusEmail(email: String?): Boolean =
        email.orEmpty().trim().lowercase().endsWith(PRES_UNIV_DOMAIN)

    private fun authorizedUserOrNull(user: FirebaseUser?): FirebaseUser? =
        user?.takeIf { isAuthorizedCampusEmail(it.email) }

    init {
        // Observe Firebase Auth state continuously across app restarts and logins
        auth.addAuthStateListener { firebaseAuth ->
            val authorizedUser = authorizedUserOrNull(firebaseAuth.currentUser)
            _firebaseUser.value = authorizedUser
            if (authorizedUser != null) {
                attachUserListener(authorizedUser)
            } else {
                detachUserListener()
                _currentUser.value = null
            }
        }
    }

    override fun getCurrentUser(): Flow<User?> = _currentUser.asStateFlow()

    override fun getFirebaseUser(): Flow<FirebaseUser?> = _firebaseUser.asStateFlow()

    override fun currentFirebaseUser(): FirebaseUser? = _firebaseUser.value

    override fun isUserSignedIn(): Boolean = _firebaseUser.value != null

    private fun attachUserListener(firebaseUser: FirebaseUser) {
        val uid = firebaseUser.uid
        val generation = synchronized(this) {
            userListener?.remove()
            userListener = null
            qrisListener?.remove()
            qrisListener = null
            addressesListener?.remove()
            addressesListener = null
            ownerQrisUrl = null
            hasQrisSnapshot = false
            ++authSessionGeneration
        }

        // Initialize Firestore and attach snapshot listener off the main thread
        // so MainActivity cold start does not stall SurfaceSyncGroup.
        scope.launch {
            val db = firestore
            val stillValid = synchronized(this@UserRepositoryImpl) {
                authSessionGeneration == generation && auth.currentUser?.uid == uid
            }
            if (!stillValid) return@launch

            val docRef = db.collection("users").document(uid)
            val registration = docRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening to user document /users/$uid", error)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val user = User.fromFirestoreMap(snapshot.data)
                    if (user != null) {
                        val resolvedQris = if (hasQrisSnapshot) {
                            ownerQrisUrl
                        } else {
                            ownerQrisUrl ?: _currentUser.value?.qrisImageUrl ?: user.qrisImageUrl
                        }
                        val resolvedHasQris = if (hasQrisSnapshot) {
                            !ownerQrisUrl.isNullOrBlank()
                        } else {
                            user.hasQris || !resolvedQris.isNullOrBlank()
                        }
                        _currentUser.value = user.copy(
                            qrisImageUrl = resolvedQris,
                            hasQris = resolvedHasQris
                        )
                    }
                } else {
                    // Document does not exist yet; auto-provision from Firebase User profile
                    scope.launch {
                        provisionUserFromFirebase(firebaseUser)
                    }
                }
            }

            val qrisRef = db.collection("jastiper_qris").document(uid)
            val qrisRegistration = qrisRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Notice listening to /jastiper_qris/$uid: ${error.message}")
                    return@addSnapshotListener
                }
                val qrisUrl = if (snapshot != null && snapshot.exists()) {
                    snapshot.getString("qrisImageUrl")?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                hasQrisSnapshot = true
                ownerQrisUrl = qrisUrl
                _currentUser.value = _currentUser.value?.copy(
                    qrisImageUrl = qrisUrl,
                    hasQris = !qrisUrl.isNullOrBlank()
                )
            }

            val addressesRef = db.collection("users").document(uid).collection("addresses")
            val addressesRegistration = addressesRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to addresses for /users/$uid: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val list = snapshot.documents.mapNotNull { UserAddress.fromFirestoreMap(it.data) }
                        .sortedByDescending { it.isPrimary }
                    _addresses.value = list
                }
            }

            synchronized(this@UserRepositoryImpl) {
                if (authSessionGeneration == generation && auth.currentUser?.uid == uid) {
                    userListener = registration
                    qrisListener = qrisRegistration
                    addressesListener = addressesRegistration
                } else {
                    registration.remove()
                    qrisRegistration.remove()
                    addressesRegistration.remove()
                }
            }
        }
    }

    private fun detachUserListener() {
        synchronized(this) {
            authSessionGeneration++
            userListener?.remove()
            userListener = null
            qrisListener?.remove()
            qrisListener = null
            addressesListener?.remove()
            addressesListener = null
            ownerQrisUrl = null
            hasQrisSnapshot = false
            _addresses.value = emptyList()
        }
    }

    internal suspend fun provisionUserFromFirebase(firebaseUser: FirebaseUser) {
        // Execute inside repository-owned NonCancellable context so SignInScreen leaving
        // composition immediately after FirebaseAuth succeeds never aborts Firestore provisioning.
        withContext(scope.coroutineContext + NonCancellable) {
            provisioningMutex.withLock {
                val uid = firebaseUser.uid
                val email = firebaseUser.email.orEmpty().trim().lowercase()
                val displayName = firebaseUser.displayName.takeUnless { it.isNullOrBlank() }
                    ?: AppLocaleManager.getString(R.string.common_presuniv_student, "Mahasiswa PresUniv")

                val newUser = User(
                    id = uid,
                    fullName = displayName,
                    major = "Industrial Engineering",
                    batch = "Batch 24",
                    campus = "President University, Cikarang",
                    currentMode = UserMode.BUYER,
                    studentEmail = email,
                    rating = 5.0f,
                    completedOrders = 0,
                    completedTrips = 0,
                    activeTrips = 0,
                    defaultDropOff = DropOffLocation.SBH
                )

                try {
                    val docRef = firestore.collection("users").document(uid)
                    val existing = docRef.get().await()
                    if (existing.exists()) {
                        val parsed = User.fromFirestoreMap(existing.data) ?: newUser
                        _currentUser.value = parsed.copy(qrisImageUrl = ownerQrisUrl ?: parsed.qrisImageUrl)
                        Log.d(TAG, "Loaded existing user profile /users/$uid from Firestore")
                    } else {
                        docRef.set(newUser.toFirestoreMap(), SetOptions.merge()).await()
                        _currentUser.value = newUser.copy(qrisImageUrl = ownerQrisUrl)
                        Log.d(TAG, "Successfully provisioned /users/$uid in Firestore")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to provision user profile in Firestore: ${e.message}", e)
                }
            }
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult {
        return withContext(scope.coroutineContext + NonCancellable) {
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = auth.signInWithCredential(credential).await()
                val user = authResult.user

                if (user == null) {
                    auth.signOut()
                    return@withContext AuthResult.Error(
                        AppLocaleManager.getString(R.string.repo_auth_google_failed, "Gagal mendapatkan akun Google.")
                    )
                }

                val email = user.email.orEmpty().trim().lowercase()

                // Verification of student campus domain: must end with @student.president.ac.id
                if (!isAuthorizedCampusEmail(email)) {
                    // Reject unauthorized domain and sign out immediately
                    auth.signOut()
                    Log.w(TAG, "Rejected unauthorized domain sign-in attempt: $email")
                    return@withContext AuthResult.Error(
                        AppLocaleManager.getString(
                            R.string.repo_auth_campus_email_only,
                            "Gunakan email kampus (@student.president.ac.id) untuk masuk."
                        )
                    )
                }

                // Sync user profile with Firestore outside any composition-scoped coroutine
                provisionUserFromFirebase(user)
                AuthResult.Success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sign-in with Google failed", e)
                AuthResult.Error(
                    e.localizedMessage ?: AppLocaleManager.getString(
                        R.string.repo_auth_google_generic_error,
                        "Autentikasi Google gagal. Silakan coba lagi."
                    )
                )
            }
        }
    }

    override fun signOut() {
        val signingOutUid = authorizedUserOrNull(auth.currentUser)?.uid
        detachUserListener()
        _currentUser.value = null
        _firebaseUser.value = null
        if (!signingOutUid.isNullOrBlank()) {
            scope.launch(NonCancellable) {
                try {
                    kotlinx.coroutines.withTimeoutOrNull(800L) {
                        fcmTokenUnregister?.invoke(signingOutUid)
                    }
                    kotlinx.coroutines.withTimeoutOrNull(800L) {
                        firestore.collection("jastiper_locations").document(signingOutUid)
                            .update(
                                mapOf(
                                    "isSharingLocation" to false,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            .await()
                    }
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                        Log.w(TAG, "Best-effort stop location sharing on signOut skipped: ${e.message}")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Best-effort stop location sharing on signOut skipped: ${e.message}")
                } finally {
                    if (auth.currentUser?.uid == signingOutUid) {
                        auth.signOut()
                    }
                }
            }
        } else {
            auth.signOut()
        }
        Log.d(TAG, "User successfully signed out from Firebase Auth")
    }

    override fun toggleUserMode() {
        val current = _currentUser.value ?: return
        val newMode = if (current.currentMode == UserMode.BUYER) UserMode.JASTIPER else UserMode.BUYER
        val updated = current.copy(currentMode = newMode)
        _currentUser.value = updated

        // Sync with Firestore
        scope.launch {
            try {
                firestore.collection("users").document(current.id)
                    .update("currentMode", newMode.name)
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update userMode in Firestore", e)
            }

            if (newMode == UserMode.BUYER) {
                try {
                    firestore.collection("jastiper_locations").document(current.id)
                        .update(
                            mapOf(
                                "isSharingLocation" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        .await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                        Log.w(TAG, "Failed to stop jastiper location sharing on Buyer switch: ${e.message}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to stop jastiper location sharing on Buyer switch: ${e.message}")
                }
            }
        }
    }

    override fun updateDefaultDropOff(location: DropOffLocation) {
        if (location == DropOffLocation.CUSTOM) return
        val current = _currentUser.value ?: return
        val updated = current.copy(defaultDropOff = location)
        _currentUser.value = updated

        // Sync with Firestore
        scope.launch {
            try {
                firestore.collection("users").document(current.id)
                    .update("defaultDropOff", location.name)
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update defaultDropOff in Firestore", e)
            }
        }
    }

    override suspend fun updateDefaultJastipFee(amountIdr: Long): Result<String> {
        val authUser = authorizedUserOrNull(auth.currentUser)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_session_invalid, "Sesi login mahasiswa tidak valid.")
                )
            )
        if (amountIdr !in 0L..AccountMediaUtils.MAX_JASTIP_FEE_IDR) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.fee_err_max,
                        "Biaya jastip maksimal %1\$s.",
                        AccountMediaUtils.formatRupiah(AccountMediaUtils.MAX_JASTIP_FEE_IDR)
                    )
                )
            )
        }

        val formattedFee = AccountMediaUtils.formatRupiah(amountIdr)
        return withContext(scope.coroutineContext) {
            try {
                val uid = authUser.uid
                firestore.collection("users").document(uid)
                    .update(
                        mapOf(
                            "defaultJastipFee" to formattedFee,
                            "defaultJastipFeeAmount" to amountIdr
                        )
                    )
                    .await()
                _currentUser.value = _currentUser.value?.copy(
                    defaultJastipFee = formattedFee,
                    defaultJastipFeeAmount = amountIdr
                )
                Result.success(formattedFee)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update default Jastip fee", e)
                Result.failure(e)
            }
        }
    }

    override suspend fun uploadProfilePhoto(imageBytes: ByteArray): Result<String> =
        uploadProfilePhoto(imageBytes) {}

    override suspend fun uploadProfilePhoto(
        imageBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<String> {
        val authUser = authorizedUserOrNull(auth.currentUser)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(
                        R.string.repo_session_invalid_campus,
                        "Sesi login mahasiswa tidak valid. Gunakan akun @student.president.ac.id."
                    )
                )
            )
        if (!AccountMediaUtils.validateImageSize(imageBytes.size.toLong(), AccountMediaUtils.MAX_PROFILE_COMPRESSED_BYTES.toLong())) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.repo_profile_size_exceeded,
                        "Ukuran foto profil tidak valid atau melebihi 1,5 MB."
                    )
                )
            )
        }
        if (!AccountMediaUtils.validateImageMagicBytes(imageBytes)) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.messages_image_format_invalid,
                        "File bukan gambar valid (JPG/PNG/WEBP/HEIC)."
                    )
                )
            )
        }

        return withContext(scope.coroutineContext) {
            try {
                val uid = authUser.uid
                if (uid.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            AppLocaleManager.getString(R.string.repo_uid_invalid, "UID pengguna tidak valid.")
                        )
                    )
                }

                onProgress(0.15f)
                authUser.getIdToken(false).await()

                val uploadResult = AccountMediaUtils.uploadToCloudinary(
                    imageBytes = imageBytes,
                    fileName = "profile_$uid.jpg",
                    tagLabel = "foto profil",
                    onProgress = onProgress
                )
                if (uploadResult.isFailure) {
                    return@withContext Result.failure(uploadResult.exceptionOrNull()!!)
                }
                val secureUrl = uploadResult.getOrThrow()

                try {
                    ensureUserDocumentReady(authUser)
                    firestore.collection("users").document(uid)
                        .update(
                            mapOf(
                                "photoUrl" to secureUrl,
                                "qrisImageUrl" to FieldValue.delete()
                            )
                        )
                        .await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Firestore failure persisting Cloudinary photoUrl for $uid", e)
                    return@withContext Result.failure(
                        AccountMediaUtils.formatFirestoreUploadException(e, "foto profil")
                    )
                }

                syncActiveTripsPhoto(uid, secureUrl)

                _currentUser.value = _currentUser.value?.copy(photoUrl = secureUrl)
                onProgress(1f)
                Result.success(secureUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to upload profile photo to Cloudinary", e)
                Result.failure(e)
            }
        }
    }

    override suspend fun deleteProfilePhoto(): Result<Unit> {
        val authUser = authorizedUserOrNull(auth.currentUser)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_session_invalid, "Sesi login mahasiswa tidak valid.")
                )
            )

        return withContext(scope.coroutineContext) {
            try {
                val uid = authUser.uid
                authUser.getIdToken(false).await()
                try {
                    storage.reference.child("users/$uid/profile/avatar.jpg").delete().await()
                } catch (e: StorageException) {
                    if (e.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND) throw e
                }

                ensureUserDocumentReady(authUser)
                firestore.collection("users").document(uid)
                    .update(
                        mapOf(
                            "photoUrl" to FieldValue.delete(),
                            "qrisImageUrl" to FieldValue.delete()
                        )
                    )
                    .await()

                syncActiveTripsPhoto(uid, null)

                _currentUser.value = _currentUser.value?.copy(photoUrl = null)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: StorageException) {
                Log.e(TAG, "Failed to delete profile photo (StorageException ${e.errorCode})", e)
                Result.failure(AccountMediaUtils.formatStorageException(e, "foto profil"))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete profile photo", e)
                Result.failure(e)
            }
        }
    }

    override suspend fun uploadQrisImage(imageBytes: ByteArray): Result<String> =
        uploadQrisImage(imageBytes) {}

    override suspend fun uploadQrisImage(
        imageBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<String> {
        val authUser = authorizedUserOrNull(auth.currentUser)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(
                        R.string.repo_session_invalid_campus,
                        "Sesi login mahasiswa tidak valid. Gunakan akun @student.president.ac.id."
                    )
                )
            )
        if (!AccountMediaUtils.validateImageSize(imageBytes.size.toLong(), AccountMediaUtils.MAX_QRIS_COMPRESSED_BYTES.toLong())) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.repo_qris_size_exceeded,
                        "Ukuran gambar QRIS tidak valid atau melebihi 2 MB."
                    )
                )
            )
        }
        if (!AccountMediaUtils.validateImageMagicBytes(imageBytes)) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.repo_qris_format_invalid,
                        "File QRIS bukan gambar valid (JPG/PNG/WEBP/HEIC)."
                    )
                )
            )
        }

        return withContext(scope.coroutineContext) {
            try {
                val uid = authUser.uid
                if (uid.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            AppLocaleManager.getString(R.string.repo_uid_invalid, "UID pengguna tidak valid.")
                        )
                    )
                }

                onProgress(0.15f)
                authUser.getIdToken(false).await()

                val uploadResult = AccountMediaUtils.uploadToCloudinary(
                    imageBytes = imageBytes,
                    fileName = "qris_$uid.jpg",
                    tagLabel = "QRIS",
                    onProgress = onProgress
                )
                if (uploadResult.isFailure) {
                    return@withContext Result.failure(uploadResult.exceptionOrNull()!!)
                }
                val secureUrl = uploadResult.getOrThrow()

                val qrisPayload = mapOf(
                    "jastiperId" to uid,
                    "qrisImageUrl" to secureUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                try {
                    ensureUserDocumentReady(authUser)
                    firestore.collection("jastiper_qris").document(uid)
                        .set(qrisPayload)
                        .await()

                    firestore.collection("users").document(uid)
                        .update(
                            mapOf(
                                "hasQris" to true,
                                "qrisImageUrl" to FieldValue.delete()
                            )
                        )
                        .await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Firestore failure persisting QRIS for $uid", e)
                    return@withContext Result.failure(
                        AccountMediaUtils.formatFirestoreUploadException(e, "kode QRIS")
                    )
                }

                ownerQrisUrl = secureUrl
                _currentUser.value = _currentUser.value?.copy(
                    qrisImageUrl = secureUrl,
                    hasQris = true
                )
                onProgress(1f)
                Result.success(secureUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to upload QRIS image to Cloudinary", e)
                Result.failure(e)
            }
        }
    }

    override suspend fun deleteQrisImage(): Result<Unit> {
        val authUser = authorizedUserOrNull(auth.currentUser)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_session_invalid, "Sesi login mahasiswa tidak valid.")
                )
            )

        return withContext(scope.coroutineContext) {
            try {
                val uid = authUser.uid
                authUser.getIdToken(false).await()
                try {
                    storage.reference.child("users/$uid/qris/qris.jpg").delete().await()
                } catch (e: StorageException) {
                    if (e.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND) throw e
                }

                firestore.collection("jastiper_qris").document(uid)
                    .delete()
                    .await()

                ensureUserDocumentReady(authUser)
                firestore.collection("users").document(uid)
                    .update(
                        mapOf(
                            "hasQris" to false,
                            "qrisImageUrl" to FieldValue.delete()
                        )
                    )
                    .await()

                ownerQrisUrl = null
                _currentUser.value = _currentUser.value?.copy(
                    qrisImageUrl = null,
                    hasQris = false
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: StorageException) {
                Log.e(TAG, "Failed to delete QRIS image (StorageException ${e.errorCode})", e)
                Result.failure(AccountMediaUtils.formatStorageException(e, "kode QRIS"))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete QRIS image", e)
                Result.failure(e)
            }
        }
    }

    private suspend fun uploadBytesWithProgress(
        task: UploadTask,
        onProgress: (Float) -> Unit
    ) {
        val listener = OnProgressListener<UploadTask.TaskSnapshot> { snapshot ->
            val total = snapshot.totalByteCount
            if (total > 0L) {
                val ratio = (snapshot.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                onProgress(0.05f + ratio * 0.85f)
            }
        }
        task.addOnProgressListener(listener)
        try {
            task.await()
        } finally {
            task.removeOnProgressListener(listener)
        }
    }

    private suspend fun ensureUserDocumentReady(authUser: FirebaseUser) {
        val docRef = firestore.collection("users").document(authUser.uid)
        val snapshot = docRef.get().await()
        if (!snapshot.exists()) {
            provisionUserFromFirebase(authUser)
            val verifiedSnapshot = docRef.get().await()
            if (!verifiedSnapshot.exists()) {
                throw IllegalStateException("Profil akun di Firestore belum siap. Periksa koneksi lalu coba kembali.")
            }
        }
    }

    private suspend fun syncActiveTripsPhoto(uid: String, photoUrl: String?) {
        try {
            val tripDocs = firestore.collection("trips")
                .whereEqualTo("jastiperId", uid)
                .get()
                .await()
            for (doc in tripDocs.documents) {
                val updateVal: Any = photoUrl ?: FieldValue.delete()
                doc.reference.update("jastiperPhotoUrl", updateVal).await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Best-effort trip photo sync skipped: ${e.message}")
        }
    }

    override fun getAddresses(): Flow<List<UserAddress>> = _addresses.asStateFlow()

    override fun getUserAddresses(): Flow<List<UserAddress>> = _addresses.asStateFlow()

    override suspend fun saveUserAddress(address: UserAddress): Result<UserAddress> {
        val authUser = authorizedUserOrNull(auth.currentUser)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_session_invalid, "Sesi login mahasiswa tidak valid.")
                )
            )

        val trimmedLabel = address.label.trim()
        val trimmedRecipient = address.recipientName.trim()
        val trimmedPhone = address.phoneNumber.trim()
        val trimmedFull = address.fullAddress.trim()
        val trimmedLandmark = address.landmark.trim()

        val validationError = UserAddress.validateFields(
            label = trimmedLabel,
            recipientName = trimmedRecipient,
            phoneNumber = trimmedPhone,
            fullAddress = trimmedFull,
            landmark = trimmedLandmark,
            latitude = address.latitude,
            longitude = address.longitude
        )
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }

        return withContext(scope.coroutineContext) {
            try {
                val uid = authUser.uid
                if (uid.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            AppLocaleManager.getString(R.string.repo_uid_invalid, "UID pengguna tidak valid.")
                        )
                    )
                }

                val addressId = address.id.ifBlank {
                    "addr_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
                }

                val addressesRef = firestore.collection("users").document(uid).collection("addresses")
                val existing = addressesRef.get().await()
                val siblingDocs = existing.documents.filter { it.id != addressId }
                val hasOtherPrimary = siblingDocs.any {
                    (it.getBoolean("isPrimary") ?: it.getBoolean("isDefault")) == true
                }
                val resolvedPrimary = address.isPrimary || siblingDocs.isEmpty() || !hasOtherPrimary

                val resolvedAddress = address.copy(
                    id = addressId,
                    userId = uid,
                    label = trimmedLabel,
                    recipientName = trimmedRecipient,
                    phoneNumber = trimmedPhone,
                    fullAddress = trimmedFull,
                    landmark = trimmedLandmark,
                    isPrimary = resolvedPrimary
                )

                val batch = firestore.batch()
                if (resolvedPrimary) {
                    for (doc in siblingDocs) {
                        val wasPrimary = (doc.getBoolean("isPrimary") ?: doc.getBoolean("isDefault")) == true
                        if (wasPrimary || doc.contains("isDefault")) {
                            batch.update(
                                doc.reference,
                                mapOf(
                                    "isPrimary" to false,
                                    "isDefault" to FieldValue.delete(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }

                val payload = resolvedAddress.toFirestoreMap().toMutableMap().apply {
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(addressesRef.document(addressId), payload)
                batch.commit().await()

                Result.success(resolvedAddress)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save address", e)
                Result.failure(e)
            }
        }
    }

    override suspend fun saveAddress(address: UserAddress): Result<Unit> =
        saveUserAddress(address).map { }

    override suspend fun deleteUserAddress(addressId: String): Result<Unit> {
        val authUser = authorizedUserOrNull(auth.currentUser)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_session_invalid, "Sesi login mahasiswa tidak valid.")
                )
            )
        if (addressId.isBlank()) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.repo_address_id_invalid, "ID alamat tidak valid.")
                )
            )
        }
        return withContext(scope.coroutineContext) {
            try {
                val uid = authUser.uid
                val addressesRef = firestore.collection("users").document(uid).collection("addresses")
                val snapshot = addressesRef.get().await()
                val remaining = snapshot.documents.filter { it.id != addressId }

                val batch = firestore.batch()
                batch.delete(addressesRef.document(addressId))

                if (remaining.isNotEmpty()) {
                    val hasPrimary = remaining.any {
                        (it.getBoolean("isPrimary") ?: it.getBoolean("isDefault")) == true
                    }
                    if (!hasPrimary) {
                        batch.update(
                            remaining.first().reference,
                            mapOf(
                                "isPrimary" to true,
                                "isDefault" to FieldValue.delete(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                batch.commit().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete address", e)
                Result.failure(e)
            }
        }
    }

    override suspend fun deleteAddress(addressId: String): Result<Unit> = deleteUserAddress(addressId)

    override suspend fun setPrimaryAddress(addressId: String): Result<Unit> {
        val authUser = authorizedUserOrNull(auth.currentUser)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_session_invalid, "Sesi login mahasiswa tidak valid.")
                )
            )
        if (addressId.isBlank()) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.repo_address_id_invalid, "ID alamat tidak valid.")
                )
            )
        }
        return withContext(scope.coroutineContext) {
            try {
                val uid = authUser.uid
                val addressesRef = firestore.collection("users").document(uid).collection("addresses")
                val snapshot = addressesRef.get().await()
                if (snapshot.documents.none { it.id == addressId }) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            AppLocaleManager.getString(R.string.repo_address_not_found, "Alamat tidak ditemukan.")
                        )
                    )
                }

                val batch = firestore.batch()
                for (doc in snapshot.documents) {
                    val isTarget = doc.id == addressId
                    val curPrimary = doc.getBoolean("isPrimary")
                    if (curPrimary != isTarget || doc.contains("isDefault")) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "isPrimary" to isTarget,
                                "isDefault" to FieldValue.delete(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to set primary address", e)
                Result.failure(e)
            }
        }
    }

    override suspend fun setDefaultAddress(addressId: String): Result<Unit> = setPrimaryAddress(addressId)
}

