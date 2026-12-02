package com.jastipresu.data.repository

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.OnProgressListener
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storageMetadata
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.ChatMessage
import com.jastipresu.domain.model.Conversation
import com.jastipresu.domain.model.DeliveryAddressSnapshot
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.JastiperTrip
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.PersonalRecommendation
import com.jastipresu.domain.model.RecentActivity
import com.jastipresu.domain.model.ShoppingSpot
import com.jastipresu.domain.model.TripStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "FirestoreDataRepo"

class FirestoreJastipRepository(
    private val firestoreProvider: () -> FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val storageProvider: () -> FirebaseStorage = { AccountMediaUtils.resolveFirebaseStorage(auth) },
    private val chatImageUploader: suspend (ByteArray, String, String, (Float) -> Unit) -> Result<String> = { bytes, fileName, tagLabel, progressCb ->
        AccountMediaUtils.uploadToCloudinary(
            imageBytes = bytes,
            fileName = fileName,
            tagLabel = tagLabel,
            onProgress = progressCb
        )
    }
) : JastipDataRepository {

    constructor(
        firestore: FirebaseFirestore,
        auth: FirebaseAuth = FirebaseAuth.getInstance()
    ) : this(
        firestoreProvider = { firestore },
        auth = auth,
        storageProvider = { AccountMediaUtils.resolveFirebaseStorage(auth) }
    )

    constructor(context: Context) : this(
        {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        },
        FirebaseAuth.getInstance(),
        { AccountMediaUtils.resolveFirebaseStorage(FirebaseAuth.getInstance()) }
    )

    private val firestore: FirebaseFirestore by lazy { firestoreProvider() }
    private val storage: FirebaseStorage by lazy { storageProvider() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cloudSessionGeneration: Long = 0L

    // Reactive StateFlows observed by ViewModels
    private val _currentOrder = MutableStateFlow<JastipOrder?>(null)
    private val _allOrders = MutableStateFlow<List<JastipOrder>>(emptyList())
    private val _activeTrip = MutableStateFlow<JastiperTrip?>(null)
    private val _activeTripsList = MutableStateFlow<List<JastiperTrip>>(emptyList())
    private val _activeJastipers = MutableStateFlow<List<ActiveJastiper>>(emptyList())

    // Internal maps to store separate server-filtered snapshots for deduplication
    private val buyerOrdersMap = mutableMapOf<String, JastipOrder>()
    private val jastiperOrdersMap = mutableMapOf<String, JastipOrder>()
    private var rawMergedOrders: List<JastipOrder> = emptyList()
    private var rawActiveJastipers: List<ActiveJastiper> = emptyList()
    private var rawConversations: List<Conversation> = emptyList()

    // Cache successful Cloudinary chat image uploads per conversation/messageId so retries
    // triggered after a Firestore persistence error do NOT re-upload the image to Cloudinary.
    private val uploadedChatImageCache = ConcurrentHashMap<String, Pair<String, String>>()

    // Live per-UID /users/{uid} photoUrl cache & listeners so profile photo updates
    // propagate across Orders, Home, Explore, and Messages without mutating old order docs.
    private val userPhotoCache = ConcurrentHashMap<String, String?>()
    private val EMPTY_PHOTO_SENTINEL = ""
    private val userProfileListeners = mutableMapOf<String, ListenerRegistration>()

    // Listeners registrations
    private var tripsListener: ListenerRegistration? = null
    private var buyerOrdersListener: ListenerRegistration? = null
    private var jastiperOrdersListener: ListenerRegistration? = null
    private var conversationsListener: ListenerRegistration? = null
    private var liveLocationsListener: ListenerRegistration? = null

    // Dynamic Shopping Spots derived exclusively from live active trips
    private val _shoppingSpots = MutableStateFlow<List<ShoppingSpot>>(emptyList())
    private val _liveJastiperLocations = MutableStateFlow<List<JastiperLiveLocation>>(emptyList())

    // Local in-memory fallback for Chat & Recommendations
    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    private val _messagesMap = MutableStateFlow<Map<String, MutableList<ChatMessage>>>(emptyMap())
    private val _recentActivities = MutableStateFlow<List<RecentActivity>>(emptyList())
    private val _recommendations = MutableStateFlow<List<PersonalRecommendation>>(emptyList())

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        val isCampusStudent = user?.email.orEmpty().trim().lowercase().endsWith("@student.president.ac.id")
        if (user != null && isCampusStudent) {
            startObservingCloudData(user.uid)
        } else {
            stopObservingCloudData()
        }
    }

    init {
        // Continuous Auth listener to attach/detach Firestore listeners safely
        auth.addAuthStateListener(authStateListener)
    }

    fun dispose() {
        auth.removeAuthStateListener(authStateListener)
        stopObservingCloudData()
    }

    private fun startObservingCloudData(currentUserId: String) {
        val generation = synchronized(this) {
            stopObservingCloudDataLocked()
            ++cloudSessionGeneration
        }

        // Defer Firestore instance creation & snapshot registration off the main thread
        // to avoid stalling MainActivity's first frame / SurfaceSyncGroup.
        scope.launch {
            val db = firestore
            val stillValid = synchronized(this@FirestoreJastipRepository) {
                cloudSessionGeneration == generation && auth.currentUser?.uid == currentUserId
            }
            if (!stillValid) return@launch

            // 1. Observe all public Trips in Cloud Firestore
            val newTripsListener = db.collection("trips")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Error observing /trips collection", error)
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                    val trips = snapshot.documents.mapNotNull { JastiperTrip.fromFirestoreMap(it.data) }
                    _activeTripsList.value = trips

                    // Active trip hosted by current user
                    val myTrip = trips.firstOrNull { it.jastiperId == currentUserId && it.status.isActive }
                    _activeTrip.value = myTrip

                    // Map trips into ActiveJastiper representation for Explore screen
                    val jastipers = trips.filter { it.status.isActive }.map { trip ->
                        val slotsLeft = (trip.maxOrders - trip.currentOrdersCount).coerceAtLeast(0)
                        ActiveJastiper(
                            id = trip.jastiperId,
                            tripId = trip.id,
                            name = trip.jastiperName,
                            headingTo = trip.destinationName,
                            destinationId = trip.destinationId,
                            status = trip.status,
                            departureTime = trip.departureEstimate,
                            returnEstimate = trip.returnEstimate,
                            currentOrders = trip.currentOrdersCount,
                            maxOrders = trip.maxOrders,
                            availableSlots = if (slotsLeft > 0) "$slotsLeft slots left" else "Penuh (0 slot)",
                            jastipFee = trip.jastipFee,
                            rating = 5.0f,
                            notes = trip.notes,
                            completedTrips = 0,
                            completedOrders = 0,
                            jastiperPhotoUrl = trip.jastiperPhotoUrl
                        )
                    }
                    synchronized(this@FirestoreJastipRepository) {
                        rawActiveJastipers = jastipers
                    }
                    ensureUserPhotoListeners(db, jastipers.map { it.id }, generation)
                    publishActiveJastipersLocked()

                    // Dynamically derive shopping spots from active trips only (zero static dummy spots)
                    val activeTrips = trips.filter { it.status.isActive }
                    _shoppingSpots.value = activeTrips.map { trip ->
                        val count = activeTrips.count { it.destinationName.equals(trip.destinationName, ignoreCase = true) }
                        ShoppingSpot(
                            id = trip.destinationId,
                            name = trip.destinationName,
                            area = "Tujuan Belanja",
                            category = "Trip Aktif",
                            distance = "Destinasi Jastiper",
                            address = trip.destinationName,
                            description = "Destinasi belanja dari trip mahasiswa yang sedang aktif.",
                            popularItems = emptyList(),
                            popularStores = emptyList(),
                            categories = listOf("Trip Aktif"),
                            activeJastipersCount = count,
                            totalStores = "-"
                        )
                    }.distinctBy { it.name.trim().lowercase() }
                }
            }

        // 2. Server-filtered query A: Orders where user is the BUYER
        val newBuyerOrdersListener = db.collection("orders")
            .whereEqualTo("buyerId", currentUserId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing buyer orders (buyerId == $currentUserId)", error)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    synchronized(this) {
                        buyerOrdersMap.clear()
                        for (doc in snapshot.documents) {
                            val order = JastipOrder.fromFirestoreMap(doc.data)
                            if (order != null) {
                                buyerOrdersMap[order.id] = order
                            }
                        }
                    }
                    mergeAndPublishOrders()
                }
            }

        // 3. Server-filtered query B: Orders where user is the JASTIPER
        val newJastiperOrdersListener = db.collection("orders")
            .whereEqualTo("jastiperId", currentUserId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing jastiper orders (jastiperId == $currentUserId)", error)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    synchronized(this) {
                        jastiperOrdersMap.clear()
                        for (doc in snapshot.documents) {
                            val order = JastipOrder.fromFirestoreMap(doc.data)
                            if (order != null) {
                                jastiperOrdersMap[order.id] = order
                            }
                        }
                    }
                    mergeAndPublishOrders()
                }
            }

        // 4. Observe Conversations where user is a participant
        val newConversationsListener = db.collection("conversations")
            .whereArrayContains("participantIds", currentUserId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing conversations for user $currentUserId", error)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val convs = snapshot.documents.mapNotNull { doc ->
                        Conversation.fromFirestoreMap(doc.data, currentUserId)
                    }.sortedByDescending { it.timestampEpoch }
                    synchronized(this@FirestoreJastipRepository) {
                        rawConversations = convs
                    }
                    val participantUids = convs.flatMap { it.participantIds + listOf(it.participantId) }
                    ensureUserPhotoListeners(db, participantUids, generation)
                    publishConversationsLocked()
                }
            }

        // 5. Observe live Jastiper locations for authenticated students
        val newLiveLocationsListener = db.collection("jastiper_locations")
            .whereEqualTo("isSharingLocation", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (auth.currentUser != null) {
                        Log.w(TAG, "Notice from live jastiper locations listener: ${error.message}")
                    }
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val nowMs = System.currentTimeMillis()
                    val freshLocations = snapshot.documents.mapNotNull { doc ->
                        JastiperLiveLocation.fromFirestoreMap(
                            doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            doc.id
                        )
                    }.filter { it.isSharingLocation && it.hasValidCoordinates() && it.isFresh(nowMs) }
                    _liveJastiperLocations.value = freshLocations
                }
            }

        synchronized(this@FirestoreJastipRepository) {
            if (cloudSessionGeneration == generation && auth.currentUser?.uid == currentUserId) {
                tripsListener = newTripsListener
                buyerOrdersListener = newBuyerOrdersListener
                jastiperOrdersListener = newJastiperOrdersListener
                conversationsListener = newConversationsListener
                liveLocationsListener = newLiveLocationsListener
            } else {
                newTripsListener.remove()
                newBuyerOrdersListener.remove()
                newJastiperOrdersListener.remove()
                newConversationsListener.remove()
                newLiveLocationsListener.remove()
            }
        }
        }
    }

    private fun mergeAndPublishOrders() {
        val mergedList = synchronized(this) {
            val union = LinkedHashMap<String, JastipOrder>()
            union.putAll(buyerOrdersMap)
            union.putAll(jastiperOrdersMap) // Deduplicates by orderId
            union.values.toList().also { rawMergedOrders = it }
        }

        val referencedUids = mergedList.flatMap { listOf(it.buyerId, it.jastiperId) }
        val generation = cloudSessionGeneration
        if (referencedUids.isNotEmpty() && auth.currentUser != null) {
            ensureUserPhotoListeners(firestore, referencedUids, generation)
        }

        publishOrdersWithLivePhotos(mergedList)
    }

    private fun ensureUserPhotoListeners(
        db: FirebaseFirestore,
        userIds: Iterable<String>,
        generation: Long
    ) {
        val distinctIds = userIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        for (uid in distinctIds) {
            val shouldAttach = synchronized(this) {
                cloudSessionGeneration == generation &&
                    auth.currentUser != null &&
                    !userProfileListeners.containsKey(uid)
            }
            if (!shouldAttach) continue

            val registration = db.collection("users").document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Notice listening to /users/$uid photo: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val rawUrl = snapshot.getString("photoUrl")?.trim().orEmpty()
                        val previous = userPhotoCache.put(uid, rawUrl)
                        if (previous != rawUrl) {
                            republishAllWithLivePhotos()
                        }
                    }
                }

            synchronized(this) {
                if (cloudSessionGeneration == generation && !userProfileListeners.containsKey(uid)) {
                    userProfileListeners[uid] = registration
                } else {
                    registration.remove()
                }
            }
        }
    }

    private fun resolveCachedPhoto(uid: String, fallbackUrl: String?): String? {
        if (uid.isBlank()) return fallbackUrl
        val cached = userPhotoCache[uid] ?: return fallbackUrl
        return cached.takeIf { it != EMPTY_PHOTO_SENTINEL }
    }

    private fun republishAllWithLivePhotos() {
        val ordersSnapshot: List<JastipOrder>
        synchronized(this) {
            ordersSnapshot = rawMergedOrders
        }
        publishOrdersWithLivePhotos(ordersSnapshot)
        publishActiveJastipersLocked()
        publishConversationsLocked()
    }

    private fun publishActiveJastipersLocked() {
        val base = synchronized(this) { rawActiveJastipers }
        _activeJastipers.value = base.map { jastiper ->
            val livePhoto = resolveCachedPhoto(jastiper.id, jastiper.jastiperPhotoUrl)
            if (livePhoto == jastiper.jastiperPhotoUrl) jastiper
            else jastiper.copy(jastiperPhotoUrl = livePhoto)
        }
    }

    private fun publishConversationsLocked() {
        val base = synchronized(this) { rawConversations }
        _conversations.value = base.map { conv ->
            val liveParticipantPhoto = resolveCachedPhoto(conv.participantId, conv.participantPhotoUrl)
            val updatedPhotos = conv.participantPhotos.toMutableMap()
            conv.participantIds.forEach { pid ->
                val cached = userPhotoCache[pid]
                if (cached != null) {
                    if (cached == EMPTY_PHOTO_SENTINEL) updatedPhotos.remove(pid)
                    else updatedPhotos[pid] = cached
                }
            }
            conv.copy(
                participantPhotoUrl = liveParticipantPhoto,
                participantPhotos = updatedPhotos
            )
        }
    }

    private fun publishOrdersWithLivePhotos(mergedList: List<JastipOrder>) {
        val enrichedList = mergedList.map { order ->
            val liveJastiperPhoto = resolveCachedPhoto(order.jastiperId, order.jastiperPhotoUrl)
            val liveBuyerPhoto = resolveCachedPhoto(order.buyerId, order.buyerPhotoUrl)
            if (liveJastiperPhoto == order.jastiperPhotoUrl && liveBuyerPhoto == order.buyerPhotoUrl) {
                order
            } else {
                order.copy(
                    jastiperPhotoUrl = liveJastiperPhoto,
                    buyerPhotoUrl = liveBuyerPhoto
                )
            }
        }

        _allOrders.value = enrichedList

        // Most relevant order for the Buyer dashboard (active or waiting buyer receipt confirmation)
        val currentUid = auth.currentUser?.uid
        val myBuyerOrders = if (!currentUid.isNullOrBlank()) {
            enrichedList.filter { it.buyerId == currentUid }
        } else {
            enrichedList
        }
        val activeOrder = myBuyerOrders.firstOrNull { !it.status.isTerminal }
            ?: myBuyerOrders.firstOrNull { it.status == OrderStatus.COMPLETED && !it.effectiveIsArchived }
        _currentOrder.value = activeOrder

        // Sync recent activities and recommendations from completed orders
        val completedOrders = mergedList.filter { it.status == OrderStatus.COMPLETED }
        val completedActivities = completedOrders.map { ord ->
            RecentActivity(
                id = "act_${ord.id}",
                title = ord.itemName,
                storeOrPlace = ord.storeName.ifBlank { ord.destinationName },
                timeAgo = ord.timestamp.ifBlank { ord.orderTime },
                cost = ord.totalPrice.ifBlank { ord.totalEstimate },
                isDeliveryCompleted = true,
                relatedOrderId = ord.id,
                destinationName = ord.destinationName,
                dropOffLocation = ord.dropOffLocation
            )
        }
        _recentActivities.value = completedActivities

        val recs = completedOrders.mapIndexed { idx, ord ->
            PersonalRecommendation(
                id = "rec_${ord.id}_$idx",
                title = ord.itemName,
                spotName = ord.destinationName,
                tag = "Sering Dipesan",
                estPrice = ord.totalPrice.ifBlank { ord.totalEstimate },
                destinationId = ord.destinationId
            )
        }
        _recommendations.value = recs
    }

    private fun stopObservingCloudData() {
        synchronized(this) {
            cloudSessionGeneration++
            stopObservingCloudDataLocked()
        }
    }

    private fun stopObservingCloudDataLocked() {
        tripsListener?.remove()
        tripsListener = null
        buyerOrdersListener?.remove()
        buyerOrdersListener = null
        jastiperOrdersListener?.remove()
        jastiperOrdersListener = null
        conversationsListener?.remove()
        conversationsListener = null
        liveLocationsListener?.remove()
        liveLocationsListener = null
        userProfileListeners.values.forEach { it.remove() }
        userProfileListeners.clear()
        userPhotoCache.clear()

        buyerOrdersMap.clear()
        jastiperOrdersMap.clear()
        rawMergedOrders = emptyList()
        rawActiveJastipers = emptyList()
        rawConversations = emptyList()

        _activeTrip.value = null
        _activeTripsList.value = emptyList()
        _activeJastipers.value = emptyList()
        _allOrders.value = emptyList()
        _currentOrder.value = null
        _conversations.value = emptyList()
        _liveJastiperLocations.value = emptyList()
    }

    // --- Repositories interface methods ---

    override fun getCurrentOrder(): Flow<JastipOrder?> = _currentOrder.asStateFlow()

    override fun getAllOrders(): Flow<List<JastipOrder>> = _allOrders.asStateFlow()

    override fun getOrderById(orderId: String): JastipOrder? {
        return _allOrders.value.firstOrNull { it.id == orderId }
    }

    override fun getActiveTrip(): Flow<JastiperTrip?> = _activeTrip.asStateFlow()

    override fun getRecentActivities(): Flow<List<RecentActivity>> = _recentActivities.asStateFlow()

    override fun getRecommendations(): Flow<List<PersonalRecommendation>> = _recommendations.asStateFlow()

    override fun getActiveJastipers(): Flow<List<ActiveJastiper>> = _activeJastipers.asStateFlow()

    override fun getActiveTripsForDestination(destinationId: String): List<ActiveJastiper> {
        return _activeJastipers.value.filter { it.destinationId == destinationId }
    }

    override fun getActiveJastipersCount(destinationId: String): Int {
        return _activeJastipers.value.count { it.destinationId == destinationId }
    }

    override fun getShoppingSpots(): Flow<List<ShoppingSpot>> = _shoppingSpots.asStateFlow()

    override fun getConversations(): Flow<List<Conversation>> = _conversations.asStateFlow()

    override fun getChatMessages(conversationId: String): Flow<List<ChatMessage>> = callbackFlow {
        val currentUserId = auth.currentUser?.uid ?: ""
        if (conversationId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = withContext(Dispatchers.IO) {
            firestore.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .orderBy("timestampEpoch", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Error listening to messages in conversation $conversationId", error)
                        close(error)
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                        // Deterministic sorting by timestampEpoch with secondary tie-breaker on document id
                        val msgs = snapshot.documents.mapNotNull { doc ->
                            ChatMessage.fromFirestoreMap(doc.data, currentUserId)
                        }.sortedWith(compareBy<ChatMessage> { it.timestampEpoch }.thenBy { it.id })
                        trySend(msgs)
                    }
                }
        }

        awaitClose {
            listener.remove()
        }
    }

    override suspend fun sendMessage(
        conversationId: String,
        text: String,
        attachmentType: String?,
        attachmentTitle: String?,
        attachmentSubtitle: String?,
        messageId: String?
    ): Result<Unit> {
        val currentUser = auth.currentUser ?: return Result.failure(
            IllegalStateException(
                AppLocaleManager.getString(R.string.repo_user_not_logged_in, "Pengguna belum login.")
            )
        )
        if (text.isBlank() && attachmentType == null) return Result.success(Unit)

        val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date())
        val timestampEpoch = System.currentTimeMillis()
        val uidTag = currentUser.uid.take(5)
        val actualMessageId = messageId.takeIf { !it.isNullOrBlank() }
            ?: "msg_${timestampEpoch}_${uidTag}_${(100..999).random()}"

        return try {
            val convRef = firestore.collection("conversations").document(conversationId)

            // Resolve receiverId locally from in-memory conversation list or Firestore doc
            val receiverId = resolveReceiverId(conversationId, currentUser.uid)

            val newMsg = ChatMessage(
                id = actualMessageId,
                conversationId = conversationId,
                senderName = currentUser.displayName ?: AppLocaleManager.getString(R.string.common_presuniv_student, "Mahasiswa PresUniv"),
                text = text.trim(),
                timestamp = timeNow,
                isFromMe = true,
                senderId = currentUser.uid,
                receiverId = receiverId,
                timestampEpoch = timestampEpoch,
                attachmentType = attachmentType,
                attachmentTitle = attachmentTitle,
                attachmentSubtitle = attachmentSubtitle,
                messageId = actualMessageId,
                messageType = ChatMessage.TYPE_TEXT,
                createdAt = timestampEpoch,
                status = ChatMessage.STATUS_SENT
            )

            val batch = firestore.batch()

            // 1. Atomically set message document in subcollection
            val msgRef = convRef.collection("messages").document(actualMessageId)
            batch.set(msgRef, newMsg.toFirestoreMap())

            // 2. Atomically update conversation metadata document
            val previewText = when {
                attachmentType != null -> "📎 [${attachmentType.replace('_', ' ')}] ${attachmentTitle ?: text}"
                else -> text.trim()
            }

            val updates = mutableMapOf<String, Any?>(
                "latestMessage" to previewText,
                "lastSenderId" to currentUser.uid,
                "timestamp" to timeNow,
                "timestampEpoch" to timestampEpoch
            )

            if (receiverId.isNotBlank()) {
                // Atomic unread counter increment using dot-notation field path
                updates["unreadCounts.$receiverId"] = FieldValue.increment(1)
            }

            batch.update(convRef, updates)

            // Commit atomic WriteBatch (works offline in local persistence queue)
            batch.commit().await()

            Log.d(TAG, "Message $actualMessageId committed atomically in WriteBatch to conversation $conversationId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send batch message to Firestore: ${e.message}", e)
            Result.failure(e)
        }
    }

    override suspend fun sendImageMessage(
        conversationId: String,
        messageId: String,
        imageBytes: ByteArray,
        caption: String,
        createdAt: Long,
        onProgress: (Float) -> Unit
    ): Result<ChatMessage> {
        val currentUser = auth.currentUser
        val email = currentUser?.email.orEmpty().trim().lowercase()
        if (currentUser == null || !email.endsWith("@student.president.ac.id")) {
            return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(
                        R.string.repo_session_invalid_campus,
                        "Sesi login mahasiswa tidak valid. Gunakan akun @student.president.ac.id."
                    )
                )
            )
        }
        if (conversationId.isBlank() || messageId.isBlank()) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.repo_chat_conv_id_invalid, "ID percakapan atau pesan tidak valid.")
                )
            )
        }
        if (!AccountMediaUtils.validateImageSize(imageBytes.size.toLong(), AccountMediaUtils.MAX_CHAT_IMAGE_COMPRESSED_BYTES.toLong())) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.messages_image_size_limit_2mb,
                        "Ukuran foto chat melebihi batas maksimal 2 MB."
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
        val cleanCaption = caption.trim()
        if (cleanCaption.length > 2000) {
            return Result.failure(IllegalArgumentException("Caption max 2000 chars."))
        }

        return withContext(Dispatchers.IO) {
            try {
                onProgress(0.05f)
                currentUser.getIdToken(false).await()

                val receiverId = resolveReceiverId(conversationId, currentUser.uid)
                if (receiverId.isBlank() || receiverId == currentUser.uid) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            AppLocaleManager.getString(
                                R.string.repo_chat_members_missing,
                                "Anggota percakapan tujuan tidak ditemukan."
                            )
                        )
                    )
                }

                val convRef = firestore.collection("conversations").document(conversationId)
                val msgRef = convRef.collection("messages").document(messageId)

                // Idempotency guard on retry: if message doc already persisted earlier, return it cleanly without duplicating or re-uploading.
                val existingSnap = runCatching { msgRef.get().await() }.getOrNull()
                if (existingSnap != null && existingSnap.exists()) {
                    val parsedExisting = ChatMessage.fromFirestoreMap(existingSnap.data, currentUser.uid)
                    if (parsedExisting != null) {
                        uploadedChatImageCache.remove("$conversationId/$messageId")
                        onProgress(1f)
                        return@withContext Result.success(parsedExisting)
                    }
                }

                val result = executeCachedChatImageSend(
                    conversationId = conversationId,
                    messageId = messageId,
                    imageBytes = imageBytes,
                    onProgress = onProgress
                ) { downloadUrl, storagePath ->
                    val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date(createdAt))
                    val newMsg = ChatMessage(
                        id = messageId,
                        conversationId = conversationId,
                        senderName = currentUser.displayName ?: AppLocaleManager.getString(R.string.common_presuniv_student, "Mahasiswa PresUniv"),
                        text = cleanCaption,
                        timestamp = timeNow,
                        isFromMe = true,
                        senderId = currentUser.uid,
                        receiverId = receiverId,
                        timestampEpoch = createdAt,
                        messageId = messageId,
                        messageType = ChatMessage.TYPE_IMAGE,
                        imageUrl = downloadUrl,
                        storagePath = storagePath,
                        createdAt = createdAt,
                        status = ChatMessage.STATUS_SENT
                    )

                    try {
                        val batch = firestore.batch()
                        batch.set(msgRef, newMsg.toFirestoreMap())
                        val previewLabel = if (cleanCaption.isNotBlank()) "📷 $cleanCaption" else "📷 Foto produk / struk"
                        batch.update(
                            convRef,
                            mapOf(
                                "latestMessage" to previewLabel,
                                "lastSenderId" to currentUser.uid,
                                "timestamp" to timeNow,
                                "timestampEpoch" to createdAt,
                                "unreadCounts.$receiverId" to FieldValue.increment(1)
                            )
                        )
                        batch.commit().await()
                        Result.success(newMsg)
                    } catch (e: Exception) {
                        Log.e(TAG, "Firestore failure persisting chat image message $messageId", e)
                        Result.failure(AccountMediaUtils.formatFirestoreUploadException(e, "foto chat"))
                    }
                }
                if (result.isSuccess) {
                    onProgress(1f)
                }
                result
            } catch (e: Exception) {
                Log.e(TAG, "Failed sendImageMessage for $conversationId/$messageId", e)
                Result.failure(e)
            }
        }
    }

    internal suspend fun executeCachedChatImageSend(
        conversationId: String,
        messageId: String,
        imageBytes: ByteArray,
        onProgress: (Float) -> Unit,
        persistMessage: suspend (downloadUrl: String, storagePath: String) -> Result<ChatMessage>
    ): Result<ChatMessage> {
        val cacheKey = "$conversationId/$messageId"
        val (downloadUrl, storagePath) = uploadedChatImageCache[cacheKey]?.also {
            onProgress(0.85f)
        } ?: run {
            val uploadResult = chatImageUploader(
                imageBytes,
                "chat_${messageId}.jpg",
                "foto chat",
                onProgress
            )
            if (uploadResult.isFailure) {
                return Result.failure(uploadResult.exceptionOrNull()!!)
            }
            val url = uploadResult.getOrThrow()
            val path = "cloudinary://eus77ztk/jastipu/chat_$messageId"
            val uploaded = url to path
            if (uploadedChatImageCache.size > 64) {
                uploadedChatImageCache.clear()
            }
            uploadedChatImageCache[cacheKey] = uploaded
            uploaded
        }

        val persistResult = persistMessage(downloadUrl, storagePath)
        if (persistResult.isSuccess) {
            uploadedChatImageCache.remove(cacheKey)
        }
        return persistResult
    }

    private suspend fun resolveReceiverId(conversationId: String, currentUid: String): String {
        val localConv = _conversations.value.firstOrNull { it.id == conversationId }
        val localReceiver = localConv?.participantId?.takeIf { it.isNotBlank() && it != currentUid }
            ?: localConv?.participantIds?.firstOrNull { it != currentUid }
        if (!localReceiver.isNullOrBlank()) return localReceiver

        val snapshot = runCatching {
            firestore.collection("conversations").document(conversationId).get().await()
        }.getOrNull()
        @Suppress("UNCHECKED_CAST")
        val pIds = snapshot?.get("participantIds") as? List<String> ?: emptyList()
        return pIds.firstOrNull { it != currentUid }.orEmpty()
    }

    private suspend fun uploadTaskWithProgress(
        task: UploadTask,
        onProgress: (Float) -> Unit
    ) {
        val listener = OnProgressListener<UploadTask.TaskSnapshot> { snapshot ->
            val total = snapshot.totalByteCount
            if (total > 0L) {
                val ratio = (snapshot.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                onProgress(0.08f + ratio * 0.82f)
            }
        }
        task.addOnProgressListener(listener)
        try {
            task.await()
        } finally {
            task.removeOnProgressListener(listener)
        }
    }

    override fun markConversationAsRead(conversationId: String) {
        val currentUser = auth.currentUser ?: return
        if (conversationId.isBlank()) return

        scope.launch {
            try {
                val convRef = firestore.collection("conversations").document(conversationId)
                // Use dot-notation field path update to reset ONLY current user's unread counter to 0.
                // This atomic field update never touches unreadCounts of other participants or concurrent incoming messages.
                convRef.update("unreadCounts.${currentUser.uid}", 0).await()
                Log.d(TAG, "Marked conversation $conversationId as read for ${currentUser.uid}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to mark conversation $conversationId as read: ${e.message}", e)
            }
        }
    }

    override suspend fun getConversationById(conversationId: String): Conversation? {
        if (conversationId.isBlank()) return null
        val local = _conversations.value.firstOrNull { it.id == conversationId }
        if (local != null) return local

        val currentUserId = auth.currentUser?.uid ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val doc = firestore.collection("conversations").document(conversationId).get().await()
                if (doc.exists()) Conversation.fromFirestoreMap(doc.data, currentUserId) else null
            }.getOrNull()
        }
    }

    override suspend fun getOrCreateConversation(
        otherUserId: String,
        otherUserName: String,
        orderContext: String,
        relatedOrderId: String?,
        otherUserPhotoUrl: String?
    ): Conversation {
        val currentUser = auth.currentUser ?: throw IllegalStateException(
            AppLocaleManager.getString(R.string.repo_user_not_logged_in, "Pengguna belum login.")
        )
        val currentUserId = currentUser.uid
        val currentUserName = currentUser.displayName ?: AppLocaleManager.getString(R.string.common_presuniv_student, "Mahasiswa PresUniv")

        val sortedUids = listOf(currentUserId, otherUserId).sorted()
        val convId = "conv_${sortedUids[0]}_${sortedUids[1]}"
        val convRef = firestore.collection("conversations").document(convId)

        val photoMap = mutableMapOf<String, String>()
        if (!otherUserPhotoUrl.isNullOrBlank()) {
            photoMap[otherUserId] = otherUserPhotoUrl
        }

        return try {
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(convRef)
                if (snapshot.exists()) {
                    val existing = Conversation.fromFirestoreMap(snapshot.data, currentUserId)
                    if (existing != null) return@runTransaction existing
                }

                val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date())
                val timestampEpoch = System.currentTimeMillis()

                val payload = mutableMapOf<String, Any?>(
                    "id" to convId,
                    "participantIds" to listOf(currentUserId, otherUserId),
                    "participantNames" to mapOf(currentUserId to currentUserName, otherUserId to otherUserName),
                    "latestMessage" to "Percakapan baru dimulai",
                    "lastSenderId" to currentUserId,
                    "timestamp" to timeNow,
                    "timestampEpoch" to timestampEpoch,
                    "unreadCounts" to mapOf(currentUserId to 0, otherUserId to 0),
                    "orderContext" to orderContext,
                    "relatedOrderId" to relatedOrderId
                )
                if (photoMap.isNotEmpty()) {
                    payload["participantPhotos"] = photoMap
                }

                transaction.set(convRef, payload, SetOptions.merge())

                Conversation(
                    id = convId,
                    participantId = otherUserId,
                    participantName = otherUserName,
                    participantPhotoUrl = otherUserPhotoUrl,
                    participantPhotos = photoMap,
                    participantMajor = "Industrial Engineering · Batch 24",
                    role = "Jastiper",
                    latestMessage = "Percakapan baru dimulai",
                    timestamp = timeNow,
                    unreadCount = 0,
                    orderContext = orderContext,
                    relatedOrderId = relatedOrderId,
                    timestampEpoch = timestampEpoch,
                    participantIds = listOf(currentUserId, otherUserId),
                    lastSenderId = currentUserId,
                    unreadCounts = mapOf(currentUserId to 0, otherUserId to 0)
                )
            }.await()
        } catch (e: Exception) {
            Log.e(TAG, "Fallback initialization for conversation $convId: ${e.message}")
            val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date())
            val timestampEpoch = System.currentTimeMillis()

            val payload = mutableMapOf<String, Any?>(
                "id" to convId,
                "participantIds" to listOf(currentUserId, otherUserId),
                "participantNames" to mapOf(currentUserId to currentUserName, otherUserId to otherUserName),
                "latestMessage" to "Percakapan baru dimulai",
                "lastSenderId" to currentUserId,
                "timestamp" to timeNow,
                "timestampEpoch" to timestampEpoch,
                "unreadCounts" to mapOf(currentUserId to 0, otherUserId to 0),
                "orderContext" to orderContext,
                "relatedOrderId" to relatedOrderId
            )
            if (photoMap.isNotEmpty()) {
                payload["participantPhotos"] = photoMap
            }

            convRef.set(payload, SetOptions.merge()).await()

            Conversation(
                id = convId,
                participantId = otherUserId,
                participantName = otherUserName,
                participantPhotoUrl = otherUserPhotoUrl,
                participantPhotos = photoMap,
                participantMajor = "Industrial Engineering · Batch 24",
                role = "Jastiper",
                latestMessage = "Percakapan baru dimulai",
                timestamp = timeNow,
                unreadCount = 0,
                orderContext = orderContext,
                relatedOrderId = relatedOrderId,
                timestampEpoch = timestampEpoch,
                participantIds = listOf(currentUserId, otherUserId),
                lastSenderId = currentUserId,
                unreadCounts = mapOf(currentUserId to 0, otherUserId to 0)
            )
        }
    }

    override fun createJastipOrder(
        jastiperId: String,
        jastiperName: String,
        tripId: String,
        destinationId: String,
        destinationName: String,
        itemName: String,
        quantity: Int,
        productPhotoPreset: String?,
        notes: String,
        dropOffLocation: DropOffLocation,
        jastipFee: String,
        jastiperPhotoUrl: String?,
        buyerPhotoUrl: String?,
        shippingAddressLabel: String,
        shippingRecipientName: String,
        shippingPhoneNumber: String,
        shippingFullAddress: String,
        shippingLandmark: String,
        shippingLatitude: Double?,
        shippingLongitude: Double?,
        deliveryAddress: DeliveryAddressSnapshot?
    ): JastipOrder {
        val currentUser = auth.currentUser
        val buyerUid = currentUser?.uid ?: "usr_temp"
        val buyerName = currentUser?.displayName ?: AppLocaleManager.getString(R.string.common_presuniv_student, "Mahasiswa PresUniv")

        val orderId = "JP-${(100..999).random()}"
        val timeNow = SimpleDateFormat("d MMM, HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date())

        val fallbackFeeAmount = com.jastipresu.data.util.AccountMediaUtils.parseRupiahAmount(jastipFee, 5000L)
        val fallbackFeeText = com.jastipresu.data.util.AccountMediaUtils.formatRupiah(fallbackFeeAmount)
        val resolvedDeliveryPoint = when {
            shippingAddressLabel.isNotBlank() && shippingFullAddress.isNotBlank() ->
                "$shippingAddressLabel · $shippingFullAddress".take(600)
            shippingAddressLabel.isNotBlank() -> shippingAddressLabel.take(600)
            else -> dropOffLocation.displayName
        }

        val newOrder = JastipOrder(
            id = orderId,
            buyerId = buyerUid,
            buyerName = buyerName,
            jastiperId = jastiperId,
            jastiperName = jastiperName,
            tripId = tripId,
            destinationId = destinationId,
            destinationName = destinationName,
            storeName = destinationName,
            itemName = itemName,
            quantity = quantity,
            productPhotoPreset = productPhotoPreset,
            notes = notes,
            actualProductPrice = null,
            productSubtotal = null,
            jastipFee = fallbackFeeText,
            jastipFeeAmount = fallbackFeeAmount,
            totalPrice = "",
            isPriceConfirmedByJastiper = false,
            isConfirmedByBuyer = false,
            jastiperPhotoUrl = jastiperPhotoUrl,
            buyerPhotoUrl = buyerPhotoUrl,
            status = OrderStatus.PENDING,
            timestamp = "Menunggu konfirmasi jastiper",
            orderTime = timeNow,
            dropOffLocation = dropOffLocation,
            title = itemName,
            itemsSummary = "$quantity item · oleh $buyerName",
            deliveryPoint = resolvedDeliveryPoint,
            totalEstimate = "Estimasi + $fallbackFeeText fee",
            shippingAddressLabel = shippingAddressLabel.ifBlank { dropOffLocation.displayName },
            shippingRecipientName = shippingRecipientName.ifBlank { buyerName },
            shippingPhoneNumber = shippingPhoneNumber,
            shippingFullAddress = shippingFullAddress.ifBlank { dropOffLocation.displayName },
            shippingLandmark = shippingLandmark,
            shippingLatitude = shippingLatitude,
            shippingLongitude = shippingLongitude,
            deliveryAddress = deliveryAddress
        )

        // Atomic transaction: check trip capacity, snapshot trip jastip fee, create order, and grant QRIS read permission to buyer
        scope.launch {
            try {
                val orderRef = firestore.collection("orders").document(orderId)
                val grantRef = if (jastiperId.isNotBlank() && jastiperId != buyerUid) {
                    firestore.collection("jastiper_qris")
                        .document(jastiperId)
                        .collection("authorized_buyers")
                        .document(buyerUid)
                } else null

                if (tripId.isNotBlank()) {
                    val tripRef = firestore.collection("trips").document(tripId)

                    firestore.runTransaction { transaction ->
                        val tripSnapshot = transaction.get(tripRef)
                        if (!tripSnapshot.exists()) {
                            throw IllegalStateException(
                                AppLocaleManager.getString(R.string.repo_trip_not_found, "Trip tidak ditemukan.")
                            )
                        }

                        val maxOrders = tripSnapshot.getLong("maxOrders") ?: 5
                        val currentOrdersCount = tripSnapshot.getLong("currentOrdersCount") ?: 0

                        if (currentOrdersCount >= maxOrders) {
                            throw IllegalStateException(
                                AppLocaleManager.getString(
                                    R.string.repo_trip_slots_full,
                                    "Slot pesanan trip sudah penuh (%1\$d/%2\$d).",
                                    currentOrdersCount.toInt(),
                                    maxOrders.toInt()
                                )
                            )
                        }

                        val tripFeeRaw = tripSnapshot.getString("jastipFee") ?: fallbackFeeText
                        val feeAmount = com.jastipresu.data.util.AccountMediaUtils.parseRupiahAmount(tripFeeRaw, fallbackFeeAmount)
                            .coerceIn(0L, com.jastipresu.data.util.AccountMediaUtils.MAX_JASTIP_FEE_IDR)
                        val feeFormatted = com.jastipresu.data.util.AccountMediaUtils.formatRupiah(feeAmount)
                        val tripPhoto = tripSnapshot.getString("jastiperPhotoUrl") ?: jastiperPhotoUrl

                        val orderWithSnapshotFee = newOrder.copy(
                            jastipFee = feeFormatted,
                            jastipFeeAmount = feeAmount,
                            jastiperPhotoUrl = tripPhoto,
                            totalEstimate = "Estimasi + $feeFormatted fee"
                        )

                        // Atomically increment trip capacity
                        transaction.update(tripRef, "currentOrdersCount", currentOrdersCount + 1)
                        // Atomically create order with snapshotted fee
                        transaction.set(orderRef, orderWithSnapshotFee.toFirestoreMap())
                        // Atomically register buyer authorization to view Jastiper QRIS
                        if (grantRef != null) {
                            transaction.set(
                                grantRef,
                                mapOf(
                                    "buyerId" to buyerUid,
                                    "jastiperId" to jastiperId,
                                    "orderId" to orderId,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }.await()

                    Log.d(TAG, "Order $orderId atomically committed with capacity check & fee snapshot to trip $tripId")
                } else {
                    val batch = firestore.batch()
                    batch.set(orderRef, newOrder.toFirestoreMap())
                    if (grantRef != null) {
                        batch.set(
                            grantRef,
                            mapOf(
                                "buyerId" to buyerUid,
                                "jastiperId" to jastiperId,
                                "orderId" to orderId,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                    Log.d(TAG, "Order $orderId created without trip link")
                }

                // Create/retrieve conversation and send initial chat message in Firestore
                if (jastiperId.isNotBlank() && jastiperId != buyerUid) {
                    val conv = getOrCreateConversation(
                        otherUserId = jastiperId,
                        otherUserName = jastiperName,
                        orderContext = "Order #$orderId · $destinationName",
                        relatedOrderId = orderId,
                        otherUserPhotoUrl = jastiperPhotoUrl
                    )
                    sendMessage(
                        conversationId = conv.id,
                        text = "Halo $jastiperName, aku baru mengajukan titipan: ${quantity}x $itemName ke $destinationName. Drop-off di ${dropOffLocation.shortName} yaa!"
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create order or conversation in Firestore: ${e.message}", e)
            }
        }

        return newOrder
    }

    override fun createTrip(
        destinationId: String,
        destinationName: String,
        departureEstimate: String,
        returnEstimate: String,
        maxOrders: Int,
        jastipFee: String,
        notes: String,
        enableLocationSharing: Boolean,
        jastiperPhotoUrl: String?
    ): JastiperTrip {
        val currentUser = auth.currentUser
        val jastiperUid = currentUser?.uid ?: "usr_jastiper_temp"
        val jastiperName = currentUser?.displayName ?: "Mahasiswa PresUniv"

        val tripId = "trip_${System.currentTimeMillis()}"
        val parsedFeeAmount = com.jastipresu.data.util.AccountMediaUtils.parseRupiahAmount(jastipFee, 5000L)
            .coerceIn(0L, com.jastipresu.data.util.AccountMediaUtils.MAX_JASTIP_FEE_IDR)
        val cleanFeeText = com.jastipresu.data.util.AccountMediaUtils.formatRupiah(parsedFeeAmount)

        val newTrip = JastiperTrip(
            id = tripId,
            jastiperId = jastiperUid,
            jastiperName = jastiperName,
            destinationId = destinationId,
            destinationName = destinationName,
            status = TripStatus.EN_ROUTE,
            departureEstimate = departureEstimate,
            returnEstimate = returnEstimate,
            maxOrders = maxOrders,
            currentOrdersCount = 0,
            jastipFee = cleanFeeText,
            notes = notes,
            isLocationSharingEnabled = enableLocationSharing,
            jastiperPhotoUrl = jastiperPhotoUrl
        )

        _activeTrip.value = newTrip

        // Write directly to Cloud Firestore /trips/{tripId}
        scope.launch {
            try {
                firestore.collection("trips").document(tripId)
                    .set(newTrip.toFirestoreMap())
                    .await()
                Log.d(TAG, "Trip $tripId persisted to Cloud Firestore")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist trip to Cloud Firestore", e)
            }
        }

        return newTrip
    }

    override fun updateTripStatus(status: TripStatus) {
        val current = _activeTrip.value ?: return
        val updated = current.copy(
            status = status,
            isLocationSharingEnabled = if (status == TripStatus.COMPLETED || status == TripStatus.CANCELLED) false else current.isLocationSharingEnabled
        )
        _activeTrip.value = updated

        if (status == TripStatus.COMPLETED || status == TripStatus.CANCELLED) {
            stopJastiperLocationSharing()
        }

        scope.launch {
            try {
                firestore.collection("trips").document(current.id)
                    .update(
                        mapOf(
                            "status" to status.name,
                            "isLocationSharingEnabled" to updated.isLocationSharingEnabled
                        )
                    ).await()
                Log.d(TAG, "Trip ${current.id} status updated to $status in Cloud Firestore")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update trip status in Cloud Firestore", e)
            }
        }
    }

    override fun toggleTripLocationSharing(enabled: Boolean) {
        val current = _activeTrip.value ?: return
        if (current.status.isActive) {
            _activeTrip.value = current.copy(isLocationSharingEnabled = enabled)
            if (!enabled) {
                stopJastiperLocationSharing()
            }
            scope.launch {
                try {
                    firestore.collection("trips").document(current.id)
                        .update("isLocationSharingEnabled", enabled)
                        .await()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to update location sharing", e)
                }
            }
        }
    }

    override fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        if (newStatus == OrderStatus.COMPLETED) {
            scope.launch {
                confirmJastiperHandover(orderId)
            }
            return
        }

        val current = getOrderById(orderId)
        if (current != null && (current.effectiveIsArchived || current.status == OrderStatus.CANCELLED || current.status == OrderStatus.REJECTED)) {
            Log.w(TAG, "Ignored illegal status change on terminal/archived order $orderId")
            return
        }

        val statusTimestamp = when (newStatus) {
            OrderStatus.ACCEPTED -> "Diterima oleh jastiper"
            OrderStatus.SHOPPING -> "Sedang dibelikan di toko"
            OrderStatus.READY -> "Siap diserahkan di asrama"
            OrderStatus.CANCELLED -> "Dibatalkan oleh pembeli"
            OrderStatus.REJECTED -> "Ditolak oleh jastiper"
            else -> current?.timestamp ?: ""
        }

        scope.launch {
            try {
                firestore.collection("orders").document(orderId)
                    .update(
                        mapOf(
                            "status" to newStatus.name,
                            "timestamp" to statusTimestamp
                        )
                    )
                    .await()
                Log.d(TAG, "Order $orderId status updated to $newStatus in Cloud Firestore")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update order status in Cloud Firestore: ${e.message}", e)
            }
        }
    }

    override fun updateOrderPrice(orderId: String, actualProductPrice: String, productSubtotal: String, totalPrice: String) {
        scope.launch {
            try {
                firestore.collection("orders").document(orderId)
                    .update(
                        mapOf(
                            "actualProductPrice" to actualProductPrice,
                            "productSubtotal" to productSubtotal,
                            "totalPrice" to totalPrice,
                            "isPriceConfirmedByJastiper" to true,
                            "totalEstimate" to totalPrice,
                            "timestamp" to "Harga struk dikonfirmasi"
                        )
                    )
                    .await()
                Log.d(TAG, "Order $orderId price updated to $totalPrice in Cloud Firestore")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update order price in Cloud Firestore: ${e.message}", e)
            }
        }
    }

    override suspend fun confirmJastiperHandover(orderId: String): Result<Unit> {
        val currentUser = auth.currentUser
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_user_not_logged_in, "Pengguna belum login.")
                )
            )
        val uid = currentUser.uid

        return try {
            val orderRef = firestore.collection("orders").document(orderId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(orderRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException(
                        AppLocaleManager.getString(R.string.repo_order_not_found, "Pesanan tidak ditemukan.")
                    )
                }
                if (snapshot.getString("jastiperId") != uid) {
                    throw SecurityException(
                        AppLocaleManager.getString(
                            R.string.repo_handover_unauthorized,
                            "Hanya jastiper terkait yang dapat mengonfirmasi penyerahan barang."
                        )
                    )
                }
                val currentStatus = snapshot.getString("status") ?: ""
                val alreadyHandedOver = snapshot.getBoolean("handoverConfirmedByJastiper") ?: false
                val isArchived = snapshot.getBoolean("isArchived") ?: false
                if (currentStatus != OrderStatus.READY.name || alreadyHandedOver || isArchived) {
                    throw IllegalStateException(
                        AppLocaleManager.getString(
                            R.string.repo_handover_invalid_state,
                            "Pesanan harus berstatus Siap Diantar dan belum dikonfirmasi sebelumnya."
                        )
                    )
                }

                transaction.update(
                    orderRef,
                    mapOf(
                        "status" to OrderStatus.COMPLETED.name,
                        "handoverConfirmedByJastiper" to true,
                        "completedAt" to FieldValue.serverTimestamp(),
                        "timestamp" to "Menunggu konfirmasi diterima buyer"
                    )
                )
            }.await()
            Log.d(TAG, "Jastiper handover confirmed for order $orderId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed confirmJastiperHandover for $orderId: ${e.message}", e)
            Result.failure(e)
        }
    }

    override suspend fun confirmBuyerOrderReceived(orderId: String): Result<Unit> {
        val currentUser = auth.currentUser
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_user_not_logged_in, "Pengguna belum login.")
                )
            )
        val uid = currentUser.uid

        return try {
            val orderRef = firestore.collection("orders").document(orderId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(orderRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException(
                        AppLocaleManager.getString(R.string.repo_order_not_found, "Pesanan tidak ditemukan.")
                    )
                }
                if (snapshot.getString("buyerId") != uid) {
                    throw SecurityException(
                        AppLocaleManager.getString(
                            R.string.repo_receipt_unauthorized,
                            "Hanya pembeli terkait yang dapat mengonfirmasi penerimaan barang."
                        )
                    )
                }
                val currentStatus = snapshot.getString("status") ?: ""
                val alreadyBuyerConfirmed = snapshot.getBoolean("isConfirmedByBuyer") ?: false
                val alreadyArchived = snapshot.getBoolean("isArchived") ?: false
                if (currentStatus != OrderStatus.COMPLETED.name || alreadyBuyerConfirmed || alreadyArchived) {
                    throw IllegalStateException(
                        AppLocaleManager.getString(
                            R.string.repo_receipt_invalid_state,
                            "Pesanan belum siap diterima atau sudah diarsipkan."
                        )
                    )
                }

                transaction.update(
                    orderRef,
                    mapOf(
                        "isConfirmedByBuyer" to true,
                        "handoverConfirmedByBuyer" to true,
                        "receivedConfirmedBy" to uid,
                        "isArchived" to true,
                        "archivedAt" to FieldValue.serverTimestamp(),
                        "timestamp" to "Barang diterima · Selesai"
                    )
                )
            }.await()
            Log.d(TAG, "Buyer receipt & archiving confirmed for order $orderId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed confirmBuyerOrderReceived for $orderId: ${e.message}", e)
            Result.failure(e)
        }
    }

    override suspend fun fetchAuthorizedJastiperQrisUrl(orderId: String, jastiperId: String): Result<String?> {
        val currentUser = auth.currentUser
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_user_not_logged_in, "Pengguna belum login.")
                )
            )
        val uid = currentUser.uid
        if (jastiperId.isBlank()) {
            return Result.success(null)
        }

        val qrisRef = firestore.collection("jastiper_qris").document(jastiperId)
        return try {
            val snapshot = qrisRef.get().await()
            if (!snapshot.exists()) Result.success(null)
            else Result.success(snapshot.getString("qrisImageUrl"))
        } catch (e: Exception) {
            // Self-heal missing buyer authorization grant for pre-existing orders referencing this jastiper
            if (uid != jastiperId && orderId.isNotBlank()) {
                return try {
                    qrisRef.collection("authorized_buyers").document(uid)
                        .set(
                            mapOf(
                                "buyerId" to uid,
                                "jastiperId" to jastiperId,
                                "orderId" to orderId,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        .await()
                    val retry = qrisRef.get().await()
                    if (!retry.exists()) Result.success(null)
                    else Result.success(retry.getString("qrisImageUrl"))
                } catch (retryError: Exception) {
                    Log.w(TAG, "Authorized QRIS fetch denied or unavailable for $jastiperId: ${retryError.message}")
                    Result.failure(retryError)
                }
            }
            Log.w(TAG, "QRIS fetch failed for $jastiperId: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun deleteTrip(tripId: String): Result<Unit> {
        val currentUser = auth.currentUser ?: return Result.failure(
            IllegalStateException(
                AppLocaleManager.getString(R.string.repo_user_not_logged_in, "Pengguna belum login.")
            )
        )
        return try {
            val tripRef = firestore.collection("trips").document(tripId)
            val snapshot = tripRef.get().await()

            if (!snapshot.exists()) {
                return Result.failure(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.repo_trip_not_found, "Trip tidak ditemukan.")
                    )
                )
            }

            val jastiperId = snapshot.getString("jastiperId")
            if (jastiperId != currentUser.uid) {
                return Result.failure(
                    IllegalStateException(
                        AppLocaleManager.getString(
                            R.string.repo_trip_delete_unauthorized,
                            "Hanya jastiper pembuat trip yang dapat menghapus trip ini."
                        )
                    )
                )
            }

            val currentOrdersCount = snapshot.getLong("currentOrdersCount") ?: 0
            val statusStr = snapshot.getString("status") ?: ""
            val isCancelledOrDone = statusStr == TripStatus.CANCELLED.name || statusStr == TripStatus.COMPLETED.name

            if (currentOrdersCount > 0 && !isCancelledOrDone) {
                return Result.failure(
                    IllegalStateException(
                        AppLocaleManager.getString(
                            R.string.repo_trip_delete_has_active_orders,
                            "Trip masih memiliki %1\$d pesanan aktif. Batalkan atau selesaikan pesanan terlebih dahulu.",
                            currentOrdersCount.toInt()
                        )
                    )
                )
            }

            tripRef.delete().await()
            if (_activeTrip.value?.id == tripId) {
                _activeTrip.value = null
            }
            stopJastiperLocationSharing()
            Log.d(TAG, "Trip $tripId successfully deleted by owner")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete trip $tripId: ${e.message}", e)
            Result.failure(e)
        }
    }

    override fun publishJastiperLocation(
        latitude: Double,
        longitude: Double,
        isSharing: Boolean,
        tripId: String?,
        accuracyMeters: Double?
    ) {
        if (!isSharing) {
            stopJastiperLocationSharing()
            return
        }
        val user = auth.currentUser ?: return
        val email = user.email.orEmpty().trim().lowercase()
        if (!email.endsWith("@student.president.ac.id")) return

        if (!latitude.isFinite() || !longitude.isFinite()) return
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        if (kotlin.math.abs(latitude) < 1e-6 && kotlin.math.abs(longitude) < 1e-6) return

        val activeTrip = _activeTrip.value
        if (activeTrip == null || !activeTrip.status.isActive || !activeTrip.isLocationSharingEnabled) {
            return
        }
        val resolvedTripId = tripId?.trim().orEmpty().ifBlank { activeTrip.id }.take(100)
        if (resolvedTripId.isBlank()) return

        val userId = user.uid
        val displayName = user.displayName?.trim().orEmpty()
            .ifBlank { activeTrip.jastiperName.trim() }
            .ifBlank { "Jastiper PresUniv" }
            .take(60)
        val safeAccuracy = accuracyMeters?.takeIf { it.isFinite() && it in 0.0..10_000.0 }

        val payload = mutableMapOf<String, Any>(
            "userId" to userId,
            "displayName" to displayName,
            "latitude" to latitude,
            "longitude" to longitude,
            "isSharingLocation" to true,
            "tripId" to resolvedTripId,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (safeAccuracy != null) {
            payload["accuracyMeters"] = safeAccuracy
        }

        val nowMs = System.currentTimeMillis()
        val optimistic = JastiperLiveLocation(
            userId = userId,
            displayName = displayName,
            latitude = latitude,
            longitude = longitude,
            isSharingLocation = true,
            tripId = resolvedTripId,
            accuracyMeters = safeAccuracy,
            updatedAt = com.google.firebase.Timestamp.now(),
            updatedAtEpoch = nowMs
        )
        _liveJastiperLocations.value = _liveJastiperLocations.value
            .filterNot { it.userId == userId } + optimistic

        scope.launch {
            try {
                firestore.collection("jastiper_locations").document(userId)
                    .set(payload, SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to publish jastiper location", e)
            }
        }
    }

    override fun stopJastiperLocationSharing() {
        val user = auth.currentUser
        val userId = user?.uid.orEmpty()
        if (userId.isNotBlank()) {
            _liveJastiperLocations.value = _liveJastiperLocations.value.filterNot { it.userId == userId }
        }
        val email = user?.email.orEmpty().trim().lowercase()
        if (user == null || !email.endsWith("@student.president.ac.id")) return

        scope.launch {
            try {
                firestore.collection("jastiper_locations").document(userId)
                    .update(
                        mapOf(
                            "isSharingLocation" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                    Log.w(TAG, "Failed to stop jastiper location sharing: ${e.message}")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to stop jastiper location sharing: ${e.message}")
            }
        }
    }

    override fun getLiveJastiperLocations(): Flow<List<JastiperLiveLocation>> = _liveJastiperLocations.asStateFlow()
}
