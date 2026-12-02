package com.jastipresu.data.repository

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface JastipDataRepository {
    fun getCurrentOrder(): Flow<JastipOrder?>
    fun getAllOrders(): Flow<List<JastipOrder>>
    fun getOrderById(orderId: String): JastipOrder?
    fun getActiveTrip(): Flow<JastiperTrip?>
    fun getRecentActivities(): Flow<List<RecentActivity>>
    fun getRecommendations(): Flow<List<PersonalRecommendation>>
    fun getActiveJastipers(): Flow<List<ActiveJastiper>>
    fun getActiveTripsForDestination(destinationId: String): List<ActiveJastiper>
    fun getActiveJastipersCount(destinationId: String): Int
    fun getShoppingSpots(): Flow<List<ShoppingSpot>>
    fun getConversations(): Flow<List<Conversation>>
    fun getChatMessages(conversationId: String): Flow<List<ChatMessage>>
    suspend fun sendMessage(
        conversationId: String,
        text: String,
        attachmentType: String? = null,
        attachmentTitle: String? = null,
        attachmentSubtitle: String? = null,
        messageId: String? = null
    ): Result<Unit>
    suspend fun sendImageMessage(
        conversationId: String,
        messageId: String,
        imageBytes: ByteArray,
        caption: String = "",
        createdAt: Long = System.currentTimeMillis(),
        onProgress: (Float) -> Unit = {}
    ): Result<ChatMessage> = Result.failure(UnsupportedOperationException("Not supported"))
    fun markConversationAsRead(conversationId: String)
    suspend fun getOrCreateConversation(
        otherUserId: String,
        otherUserName: String,
        orderContext: String,
        relatedOrderId: String? = null,
        otherUserPhotoUrl: String? = null
    ): Conversation
    suspend fun getConversationById(conversationId: String): Conversation? = null
    fun createJastipOrder(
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
        jastipFee: String = "Rp 5.000",
        jastiperPhotoUrl: String? = null,
        buyerPhotoUrl: String? = null,
        shippingAddressLabel: String = "",
        shippingRecipientName: String = "",
        shippingPhoneNumber: String = "",
        shippingFullAddress: String = "",
        shippingLandmark: String = "",
        shippingLatitude: Double? = null,
        shippingLongitude: Double? = null,
        deliveryAddress: DeliveryAddressSnapshot? = null
    ): JastipOrder
    fun createTrip(
        destinationId: String,
        destinationName: String,
        departureEstimate: String,
        returnEstimate: String,
        maxOrders: Int,
        jastipFee: String,
        notes: String,
        enableLocationSharing: Boolean,
        jastiperPhotoUrl: String? = null
    ): JastiperTrip
    fun updateTripStatus(status: TripStatus)
    fun toggleTripLocationSharing(enabled: Boolean)
    fun updateOrderStatus(orderId: String, newStatus: OrderStatus)
    fun updateOrderPrice(orderId: String, actualProductPrice: String, productSubtotal: String, totalPrice: String)
    suspend fun confirmJastiperHandover(orderId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Not supported"))
    suspend fun confirmBuyerOrderReceived(orderId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Not supported"))
    suspend fun fetchAuthorizedJastiperQrisUrl(orderId: String, jastiperId: String): Result<String?> =
        Result.success(null)
    suspend fun deleteTrip(tripId: String): Result<Unit>
    fun publishJastiperLocation(
        latitude: Double,
        longitude: Double,
        isSharing: Boolean,
        tripId: String? = null,
        accuracyMeters: Double? = null
    )
    fun stopJastiperLocationSharing() {}
    fun getLiveJastiperLocations(): Flow<List<JastiperLiveLocation>>
}

@Keep
@IgnoreExtraProperties
@Immutable
data class JastiperLiveLocation(
    val userId: String = "",
    val displayName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @get:PropertyName("isSharingLocation")
    val isSharingLocation: Boolean = false,
    val tripId: String = "",
    val accuracyMeters: Double? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null,
    val updatedAtEpoch: Long = 0L
) {
    val effectiveUpdatedAtEpoch: Long
        get() = updatedAt?.toDate()?.time ?: updatedAtEpoch

    fun hasValidCoordinates(): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
        if (kotlin.math.abs(latitude) < 1e-6 && kotlin.math.abs(longitude) < 1e-6) return false
        return true
    }

    fun isFresh(
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = DEFAULT_LIVE_LOCATION_MAX_AGE_MS
    ): Boolean {
        val ts = effectiveUpdatedAtEpoch
        if (ts <= 0L) return false
        val ageMs = nowMs - ts
        return ageMs <= maxAgeMs && ageMs >= -60_000L
    }

    fun ageMinutes(nowMs: Long = System.currentTimeMillis()): Int {
        val ts = effectiveUpdatedAtEpoch
        if (ts <= 0L) return Int.MAX_VALUE
        return ((nowMs - ts).coerceAtLeast(0L) / 60_000L).toInt()
    }

    companion object {
        const val DEFAULT_LIVE_LOCATION_MAX_AGE_MS: Long = 5 * 60 * 1000L

        fun fromFirestoreMap(data: Map<String, Any>?, documentId: String = ""): JastiperLiveLocation? {
            if (data == null) return null
            val userId = (data["userId"] as? String)?.trim().orEmpty().ifBlank { documentId.trim() }
            if (userId.isBlank()) return null

            val displayName = (data["displayName"] as? String)?.trim().orEmpty().ifBlank { "Jastiper PresUniv" }
            val lat = (data["latitude"] as? Number)?.toDouble() ?: Double.NaN
            val lng = (data["longitude"] as? Number)?.toDouble() ?: Double.NaN
            val isSharing = (data["isSharingLocation"] as? Boolean)
                ?: (data["sharingLocation"] as? Boolean)
                ?: false
            val tripId = (data["tripId"] as? String)?.trim().orEmpty()
            val accuracyMeters = (data["accuracyMeters"] as? Number)?.toDouble()
                ?.takeIf { it.isFinite() && it in 0.0..10_000.0 }
            val updatedAtTs = data["updatedAt"] as? Timestamp
            val updatedAtEpochRaw = (data["updatedAtEpoch"] as? Number)?.toLong() ?: 0L

            return JastiperLiveLocation(
                userId = userId,
                displayName = displayName,
                latitude = lat,
                longitude = lng,
                isSharingLocation = isSharing,
                tripId = tripId,
                accuracyMeters = accuracyMeters,
                updatedAt = updatedAtTs,
                updatedAtEpoch = updatedAtEpochRaw
            )
        }
    }
}

class JastipDataRepositoryImpl : JastipDataRepository {

    private val _currentOrder = MutableStateFlow<JastipOrder?>(
        JastipOrder(
            id = "JP-882",
            buyerId = "usr_1",
            buyerName = "Fayruz Novarendi",
            jastiperId = "usr_4",
            jastiperName = "Zahara Amalia",
            tripId = "trip_1",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas",
            storeName = "Starbucks AEON Mall Deltamas",
            itemName = "Iced Caramel Macchiato Grande & Croissant",
            quantity = 2,
            productPhotoPreset = "☕ Minuman & Pastry",
            notes = "Less ice and normal sugar yaa, makasih!",
            actualProductPrice = "Rp 32.000",
            productSubtotal = "Rp 64.000",
            jastipFee = "Rp 5.000",
            totalPrice = "Rp 69.000",
            isPriceConfirmedByJastiper = true,
            isConfirmedByBuyer = true,
            status = OrderStatus.SHOPPING,
            timestamp = "ETA ± 15 menit",
            orderTime = "20 Sep 2024, 10:15",
            dropOffLocation = DropOffLocation.SBH,
            title = "Starbucks Coffee & Pastry",
            itemsSummary = "2 item · oleh Fayruz Novarendi",
            deliveryPoint = "Student Boarding House (SBH)",
            totalEstimate = "Rp 69.000"
        )
    )

    private val _allOrders = MutableStateFlow(
        listOfNotNull(
            _currentOrder.value,
            JastipOrder(
                id = "JP-879",
                buyerId = "usr_1",
                buyerName = "Fayruz Novarendi",
                jastiperId = "usr_6",
                jastiperName = "Yoseph Sihite (IE '24)",
                tripId = "trip_2",
                destinationId = "spot_living",
                destinationName = "Living Plaza Jababeka",
                storeName = "Chatime & Ace Hardware",
                itemName = "Chatime Roasted Milk Tea L + Battery AA",
                quantity = 2,
                productPhotoPreset = "🧋 Chatime",
                notes = "Less sugar 70%, pearl topping.",
                actualProductPrice = "Rp 42.000",
                productSubtotal = "Rp 42.000",
                jastipFee = "Rp 12.000",
                totalPrice = "Rp 54.000",
                isPriceConfirmedByJastiper = true,
                isConfirmedByBuyer = true,
                status = OrderStatus.COMPLETED,
                timestamp = "Selesai 12:30 WIB",
                orderTime = "Kemarin, 11:30 WIB",
                dropOffLocation = DropOffLocation.NBH,
                title = "Chatime Roasted Milk Tea",
                itemsSummary = "1x Roasted Milk Tea Large (Pearl), 1x Duracell AA",
                deliveryPoint = "New Beverly Hills (NBH) Gazebo",
                totalEstimate = "Rp 54.000"
            ),
            JastipOrder(
                id = "JP-870",
                buyerId = "usr_1",
                buyerName = "Fayruz Novarendi",
                jastiperId = "usr_2",
                jastiperName = "Chinta Carelina (IE '24)",
                tripId = "trip_4",
                destinationId = "spot_lippo",
                destinationName = "Mall Lippo Cikarang",
                storeName = "J.CO Donuts & Guardian",
                itemName = "J.CO 1/2 Dozen Donuts",
                quantity = 1,
                productPhotoPreset = "🍩 J.CO Donuts",
                notes = "Campur rasa coklat dan almond yaa.",
                actualProductPrice = "Rp 56.000",
                productSubtotal = "Rp 56.000",
                jastipFee = "Rp 10.000",
                totalPrice = "Rp 66.000",
                isPriceConfirmedByJastiper = true,
                isConfirmedByBuyer = true,
                status = OrderStatus.COMPLETED,
                timestamp = "3 hari lalu",
                orderTime = "18 Sep, 16:45 WIB",
                dropOffLocation = DropOffLocation.ELVIS,
                title = "J.CO 1/2 Dozen Donuts",
                itemsSummary = "1x 1/2 Dozen Assorted Donuts",
                deliveryPoint = "Elvis Tower Lobby",
                totalEstimate = "Rp 66.000"
            )
        )
    )

    // JASTIPER ACTIVE TRIP
    private val _activeTrip = MutableStateFlow<JastiperTrip?>(
        JastiperTrip(
            id = "trip_aeon_1",
            jastiperId = "usr_7",
            jastiperName = "Nabila Maharani",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas",
            status = TripStatus.AT_DESTINATION,
            departureEstimate = "Hari ini, 13:00",
            returnEstimate = "Hari ini, 18:00",
            maxOrders = 5,
            currentOrdersCount = 3,
            jastipFee = "Rp 25.000",
            notes = "Bisa titip makanan, minuman, dan barang retail. Chat dulu ya! 😊",
            isLocationSharingEnabled = true
        )
    )

    private val _recentActivities = MutableStateFlow(
        listOf(
            RecentActivity(
                id = "act_1",
                title = "Mixue Boba Milk Tea x2",
                storeOrPlace = "Living Plaza Jababeka",
                timeAgo = "Selesai · 2 hari lalu",
                cost = "Rp 32.000",
                isDeliveryCompleted = true,
                relatedOrderId = "JP-879",
                destinationName = "Living Plaza Jababeka",
                dropOffLocation = DropOffLocation.SBH
            ),
            RecentActivity(
                id = "act_2",
                title = "A4 Printing & Paper Supplies",
                storeOrPlace = "President Stationery",
                timeAgo = "Selesai · 3 hari lalu",
                cost = "Rp 18.500",
                isDeliveryCompleted = true,
                relatedOrderId = "JP-870",
                destinationName = "Living Plaza Jababeka",
                dropOffLocation = DropOffLocation.NBH
            ),
            RecentActivity(
                id = "act_3",
                title = "Starbucks Iced Caramel Macchiato",
                storeOrPlace = "AEON Mall Deltamas",
                timeAgo = "Selesai · 5 hari lalu",
                cost = "Rp 69.000",
                isDeliveryCompleted = true,
                relatedOrderId = "JP-882",
                destinationName = "AEON Mall Deltamas",
                dropOffLocation = DropOffLocation.SBH
            )
        )
    )

    private val _recommendations = MutableStateFlow(
        listOf(
            PersonalRecommendation(
                id = "rec_1",
                title = "Starbucks Iced Caramel Macchiato",
                spotName = "Farmers Market Jababeka (1.4 km)",
                tag = "Favorit Belajar Midterm",
                estPrice = "Rp 58.000",
                destinationId = "spot_farmers"
            ),
            PersonalRecommendation(
                id = "rec_2",
                title = "Roasted Milk Tea with Pearl Large",
                spotName = "Living Plaza Jababeka (2.8 km)",
                tag = "Teman Lembur Dorm",
                estPrice = "Rp 28.000",
                destinationId = "spot_living"
            ),
            PersonalRecommendation(
                id = "rec_3",
                title = "Japanese Fresh Bento & Bakery",
                spotName = "AEON Mall Deltamas (8.5 km)",
                tag = "Weekend Treats",
                estPrice = "Rp 45.000",
                destinationId = "spot_aeon"
            ),
            PersonalRecommendation(
                id = "rec_4",
                title = "J.CO Donuts 1/2 Dozen Assorted",
                spotName = "Mall Lippo Cikarang (5.4 km)",
                tag = "Sharing bareng Roommate",
                estPrice = "Rp 56.000",
                destinationId = "spot_lippo"
            )
        )
    )

    // SHOPPING SPOTS
    private val _shoppingSpots = MutableStateFlow(
        listOf(
            ShoppingSpot(
                id = "spot_aeon",
                name = "AEON Mall Deltamas",
                area = "Deltamas, Cikarang",
                category = "Mega Mall & Japanese Retail",
                distance = "± 2.4 km",
                address = "Jl. Deltamas Boulevard, Hegarmukti, Cikarang Pusat",
                description = "Mall modern dengan berbagai pilihan toko, restoran, dan kebutuhan sehari-hari.",
                popularItems = listOf("Fresh Sushi", "Japanese Snacks", "Uniqlo Wear", "Dorm Goods"),
                popularStores = listOf("AEON Supermarket", "Uniqlo Fashion", "Starbucks F&B", "Gramedia Books"),
                categories = listOf("Fashion", "F&B", "Lifestyle", "Groceries"),
                activeJastipersCount = 12,
                totalStores = "50+"
            ),
            ShoppingSpot(
                id = "spot_living",
                name = "Living Plaza Jababeka",
                area = "Jababeka 2, Cikarang",
                category = "Lifestyle, Food & Home Living",
                distance = "± 2.8 km",
                address = "Jl. Niaga Raya No. 2, Kota Jababeka, Simpangan",
                description = "Pusat lifestyle dan perbelanjaan favorit mahasiswa dekat kampus PU.",
                popularItems = listOf("Chatime Drink", "Stationery", "Room Organizers", "Richeese"),
                popularStores = listOf("Chatime", "Ace Hardware", "Informa", "Richeese Factory", "Gong Cha"),
                categories = listOf("F&B", "Lifestyle", "Stationery"),
                activeJastipersCount = 8,
                totalStores = "30+"
            ),
            ShoppingSpot(
                id = "spot_lippo",
                name = "Mall Lippo Cikarang",
                area = "Lippo Cikarang",
                category = "Shopping Mall & Entertainment",
                distance = "± 5.4 km",
                address = "Jl. M.H. Thamrin Kav. 108, Lippo Cikarang",
                description = "Mall komprehensif dengan cinema, department store, dan kafe.",
                popularItems = listOf("J.CO Donuts", "Pharmacy & Skincare", "Gramedia Books", "Boba"),
                popularStores = listOf("Matahari", "Cinema XXI", "Gramedia", "J.CO", "Guardian Pharmacy"),
                categories = listOf("Fashion", "F&B", "Entertainment"),
                activeJastipersCount = 6,
                totalStores = "45+"
            ),
            ShoppingSpot(
                id = "spot_farmers",
                name = "Farmers Market Jababeka",
                area = "Hollywood Junction, Cikarang",
                category = "Supermarket & Fresh Groceries",
                distance = "± 1.4 km",
                address = "Hollywood Junction, Jl. KH. Noer Ali, Kota Jababeka",
                description = "Pusat supermarket segar dan deretan coffeeshop dekat dorm mahasiswa.",
                popularItems = listOf("Starbucks Coffee", "Fresh Bakery", "Imported Drinks", "Instant Noodles"),
                popularStores = listOf("Farmers Market", "Starbucks", "Kopi Kenangan", "Burger King"),
                categories = listOf("Groceries", "F&B"),
                activeJastipersCount = 5,
                totalStores = "20+"
            )
        )
    )

    // ACTIVE JASTIPERS
    private val _activeJastipers = MutableStateFlow(
        listOf(
            ActiveJastiper(
                id = "jas_1",
                tripId = "trip_jas_1",
                name = "Zahara Amalia",
                batchMajor = "Industrial Engineering · Batch 24",
                headingTo = "AEON Mall Deltamas",
                destinationId = "spot_aeon",
                status = TripStatus.AT_DESTINATION,
                departureTime = "Hari ini, 13:00",
                returnEstimate = "Hari ini, 18:00",
                currentOrders = 3,
                maxOrders = 5,
                availableSlots = "3/5 slot (60%)",
                jastipFee = "Rp 5.000 / item",
                rating = 4.9f,
                reviewsCount = 24,
                phoneOrTelegramTag = "@zamalia_ie",
                notes = "Bisa titip makanan, minuman, dan barang retail. Chat dulu ya! 😊",
                completedTrips = 8,
                completedOrders = 24
            ),
            ActiveJastiper(
                id = "jas_2",
                tripId = "trip_jas_2",
                name = "Chinta Carelina",
                batchMajor = "Industrial Engineering · Batch 24",
                headingTo = "AEON Mall Deltamas",
                destinationId = "spot_aeon",
                status = TripStatus.EN_ROUTE,
                departureTime = "Hari ini, 13:30",
                returnEstimate = "Hari ini, 17:00",
                currentOrders = 3,
                maxOrders = 5,
                availableSlots = "3/5 slot",
                jastipFee = "Rp 5.000 / item",
                rating = 4.9f,
                reviewsCount = 18,
                phoneOrTelegramTag = "@ccarelina_ie",
                notes = "Lagi otw AEON Mall Deltamas. Titip max 3 barang per orang yaa!",
                completedTrips = 11,
                completedOrders = 32
            ),
            ActiveJastiper(
                id = "jas_3",
                tripId = "trip_jas_3",
                name = "Yoseph Sihite",
                batchMajor = "Industrial Engineering · Batch 24",
                headingTo = "Living Plaza Jababeka",
                destinationId = "spot_living",
                status = TripStatus.AT_DESTINATION,
                departureTime = "Hari ini, 14:00",
                returnEstimate = "Hari ini, 17:30",
                currentOrders = 1,
                maxOrders = 5,
                availableSlots = "1/5 slot",
                jastipFee = "Rp 5.000 / item",
                rating = 4.8f,
                reviewsCount = 15,
                phoneOrTelegramTag = "@ysihite_ie",
                notes = "Di Living Plaza Jababeka, drop-off aman ke dorm SBH & NBH sore ini.",
                completedTrips = 9,
                completedOrders = 25
            ),
            ActiveJastiper(
                id = "jas_4",
                tripId = "trip_jas_4",
                name = "Zahara Aulia",
                batchMajor = "Industrial Engineering · Batch 24",
                headingTo = "AEON Mall Deltamas",
                destinationId = "spot_aeon",
                status = TripStatus.AT_DESTINATION,
                departureTime = "Hari ini, 13:15",
                returnEstimate = "Hari ini, 17:30",
                currentOrders = 2,
                maxOrders = 5,
                availableSlots = "2/5 slot",
                jastipFee = "Rp 5.000 / item",
                rating = 4.9f,
                reviewsCount = 24,
                phoneOrTelegramTag = "@zaulia_ie",
                notes = "Lagi di AEON Deltamas lantai 1 supermarket & makanan jepang.",
                completedTrips = 8,
                completedOrders = 24
            ),
            ActiveJastiper(
                id = "jas_5",
                tripId = "trip_jas_5",
                name = "Kayla Zavana",
                batchMajor = "Industrial Engineering · Batch 24",
                headingTo = "AEON Mall Deltamas",
                destinationId = "spot_aeon",
                status = TripStatus.EN_ROUTE,
                departureTime = "Hari ini, 14:00",
                returnEstimate = "Hari ini, 18:30",
                currentOrders = 3,
                maxOrders = 5,
                availableSlots = "3/5 slot",
                jastipFee = "Rp 5.000 / item",
                rating = 4.8f,
                reviewsCount = 18,
                phoneOrTelegramTag = "@kzavana_ie",
                notes = "Otw bareng anak batch 24, bisa titip skincare atau snack.",
                completedTrips = 7,
                completedOrders = 18
            )
        )
    )

    private val _conversations = MutableStateFlow(
        listOf(
            Conversation(
                id = "conv_1",
                participantId = "usr_4",
                participantName = "Zahara Amalia",
                participantMajor = "Industrial Engineering · Batch 24",
                role = "Jastiper",
                latestMessage = "Oke! 👍",
                timestamp = "14:08",
                unreadCount = 2,
                orderContext = "Order #JP-882 · AEON Mall Deltamas",
                relatedOrderId = "JP-882",
                timestampEpoch = 1726913400000L
            ),
            Conversation(
                id = "conv_3",
                participantId = "usr_2",
                participantName = "Chinta Carelina",
                participantMajor = "Industrial Engineering · Batch 24",
                role = "Buyer",
                latestMessage = "Siap, nanti aku kabarin lagi!",
                timestamp = "12:21",
                unreadCount = 1,
                orderContext = "Trip AEON Mall Deltamas",
                relatedOrderId = "JP-870",
                timestampEpoch = 1726910000000L
            ),
            Conversation(
                id = "conv_4",
                participantId = "usr_7",
                participantName = "Nabila Maharani",
                participantMajor = "Industrial Engineering · Batch 24",
                role = "Jastiper",
                latestMessage = "Siap nanti...",
                timestamp = "Kemarin",
                unreadCount = 0,
                orderContext = "Trip Living Plaza Jababeka",
                relatedOrderId = null,
                timestampEpoch = 1726820000000L
            ),
            Conversation(
                id = "conv_2",
                participantId = "usr_6",
                participantName = "Yoseph Sihite",
                participantMajor = "Industrial Engineering · Batch 24",
                role = "Jastiper",
                latestMessage = "Barangnya sudah sampai",
                timestamp = "Kemarin",
                unreadCount = 0,
                orderContext = "Order #JP-879 · Living Plaza Jababeka",
                relatedOrderId = "JP-879",
                timestampEpoch = 1726815000000L
            ),
            Conversation(
                id = "conv_5",
                participantId = "usr_3",
                participantName = "Zahara Aulia",
                participantMajor = "Industrial Engineering · Batch 24",
                role = "Buyer",
                latestMessage = "Bisa titip ini juga?",
                timestamp = "2 hari lalu",
                unreadCount = 0,
                orderContext = "Order Titip AEON",
                relatedOrderId = null,
                timestampEpoch = 1726733600000L
            ),
            Conversation(
                id = "conv_6",
                participantId = "usr_5",
                participantName = "Kayla Zavana",
                participantMajor = "Industrial Engineering · Batch 24",
                role = "Jastiper",
                latestMessage = "Siappp 👍",
                timestamp = "3 hari lalu",
                unreadCount = 0,
                orderContext = "Trip Living Plaza",
                relatedOrderId = null,
                timestampEpoch = 1726647200000L
            )
        )
    )

    private val _messagesMap = MutableStateFlow<Map<String, List<ChatMessage>>>(
        mapOf(
            "conv_1" to listOf(
                ChatMessage("m1", "conv_1", "Zahara Amalia", "Halo! 👋", "13:50", false),
                ChatMessage("m2", "conv_1", "Fayruz Novarendi", "Hai! Bisa titip Iced Caramel Macchiato Grande & Croissant?", "13:52", true),
                ChatMessage("m3", "conv_1", "Zahara Amalia", "Bisa! Ada yang perlu disesuaikan?", "13:53", false),
                ChatMessage("m4", "conv_1", "Fayruz Novarendi", "Less ice and normal sugar yaa, makasih!", "13:56", true),
                ChatMessage("m5", "conv_1", "Zahara Amalia", "Siap, nanti aku kabarin lagi kalau sudah beli ya!", "13:57", false),
                ChatMessage(
                    id = "m6",
                    conversationId = "conv_1",
                    senderName = "Zahara Amalia",
                    text = "Oke! 👍",
                    timestamp = "14:08",
                    isFromMe = false,
                    attachmentType = "PRODUCT_PHOTO",
                    attachmentTitle = "Iced Caramel Macchiato",
                    attachmentSubtitle = "Starbucks AEON Deltamas"
                )
            ),
            "conv_2" to listOf(
                ChatMessage("m7", "conv_2", "Fayruz Novarendi", "Bro, masih di Living Plaza kah?", "Kemarin, 11:30", true),
                ChatMessage("m8", "conv_2", "Yoseph Sihite", "Barangnya sudah sampai", "Kemarin, 11:45", false),
            ),
            "conv_3" to listOf(
                ChatMessage("m9", "conv_3", "Fayruz Novarendi", "Halo Chinta, titip skincare nanti ya!", "12:18", true),
                ChatMessage("m10", "conv_3", "Chinta Carelina", "Siap, nanti aku kabarin lagi!", "12:21", false),
            ),
            "conv_4" to listOf(
                ChatMessage("m11", "conv_4", "Fayruz Novarendi", "Halo Nabila! Makasih yaa", "Kemarin, 14:00", true),
                ChatMessage("m12", "conv_4", "Nabila Maharani", "Siap nanti...", "Kemarin, 14:05", false),
            ),
            "conv_5" to listOf(
                ChatMessage("m13", "conv_5", "Zahara Aulia", "Bisa titip ini juga?", "2 hari lalu", false),
            ),
            "conv_6" to listOf(
                ChatMessage("m14", "conv_6", "Fayruz Novarendi", "Titip ya Kayla!", "3 hari lalu", true),
                ChatMessage("m15", "conv_6", "Kayla Zavana", "Siappp 👍", "3 hari lalu", false),
            )
        )
    )

    override fun getCurrentOrder(): Flow<JastipOrder?> = _currentOrder.asStateFlow()

    override fun getAllOrders(): Flow<List<JastipOrder>> = _allOrders.asStateFlow()

    override fun getOrderById(orderId: String): JastipOrder? {
        return _allOrders.value.firstOrNull { it.id == orderId }
            ?: if (_currentOrder.value?.id == orderId) _currentOrder.value else null
    }

    override fun getActiveTrip(): Flow<JastiperTrip?> = _activeTrip.asStateFlow()

    override fun getRecentActivities(): Flow<List<RecentActivity>> = _recentActivities.asStateFlow()

    override fun getRecommendations(): Flow<List<PersonalRecommendation>> = _recommendations.asStateFlow()

    override fun getActiveJastipers(): Flow<List<ActiveJastiper>> = _activeJastipers.asStateFlow()

    override fun getActiveTripsForDestination(destinationId: String): List<ActiveJastiper> {
        return _activeJastipers.value.filter { it.destinationId == destinationId && it.status.isActive }
    }

    override fun getActiveJastipersCount(destinationId: String): Int {
        // Active statuses: EN_ROUTE, AT_DESTINATION, RETURNING. Excludes COMPLETED, CANCELLED.
        return _activeJastipers.value.count { it.destinationId == destinationId && it.status.isActive }
    }

    override fun getShoppingSpots(): Flow<List<ShoppingSpot>> = _shoppingSpots.asStateFlow()

    override fun getConversations(): Flow<List<Conversation>> = _conversations.asStateFlow()

    override fun getChatMessages(conversationId: String): Flow<List<ChatMessage>> {
        return _messagesMap.map { map -> map[conversationId] ?: emptyList() }
    }

    override suspend fun sendMessage(
        conversationId: String,
        text: String,
        attachmentType: String?,
        attachmentTitle: String?,
        attachmentSubtitle: String?,
        messageId: String?
    ): Result<Unit> {
        if (text.isBlank() && attachmentType == null) return Result.success(Unit)
        val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date())
        val actualMessageId = messageId.takeIf { !it.isNullOrBlank() } ?: "msg_${System.currentTimeMillis()}"
        val newMsg = ChatMessage(
            id = actualMessageId,
            conversationId = conversationId,
            senderName = "Fayruz Novarendi",
            text = text.trim(),
            timestamp = timeNow,
            isFromMe = true,
            attachmentType = attachmentType,
            attachmentTitle = attachmentTitle,
            attachmentSubtitle = attachmentSubtitle
        )

        val currentMap = _messagesMap.value
        val existingList = currentMap[conversationId] ?: emptyList()
        val updatedList = existingList + newMsg
        _messagesMap.value = currentMap + (conversationId to updatedList)

        // Update latest message and order of conversation
        val convList = _conversations.value.toMutableList()
        val index = convList.indexOfFirst { it.id == conversationId }
        val previewText = when {
            attachmentType != null -> "📎 [${attachmentType.replace('_', ' ')}] ${attachmentTitle ?: text}"
            else -> text.trim()
        }
        if (index != -1) {
            val updated = convList[index].copy(
                latestMessage = previewText,
                timestamp = timeNow,
                timestampEpoch = System.currentTimeMillis()
            )
            convList.removeAt(index)
            convList.add(0, updated) // Move to top (newest first)
            _conversations.value = convList
        }
        return Result.success(Unit)
    }

    override suspend fun sendImageMessage(
        conversationId: String,
        messageId: String,
        imageBytes: ByteArray,
        caption: String,
        createdAt: Long,
        onProgress: (Float) -> Unit
    ): Result<ChatMessage> {
        if (!com.jastipresu.data.util.AccountMediaUtils.validateImageSize(
                imageBytes.size.toLong(),
                com.jastipresu.data.util.AccountMediaUtils.MAX_CHAT_IMAGE_COMPRESSED_BYTES.toLong()
            )
        ) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.messages_image_size_limit_2mb,
                        "Ukuran foto chat melebihi batas maksimal 2 MB."
                    )
                )
            )
        }
        if (!com.jastipresu.data.util.AccountMediaUtils.validateImageMagicBytes(imageBytes)) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.messages_image_format_invalid,
                        "File bukan gambar valid (JPG/PNG/WEBP/HEIC)."
                    )
                )
            )
        }

        val actualMessageId = messageId.ifBlank { "msg_${System.currentTimeMillis()}" }
        val storagePath = "conversations/$conversationId/images/$actualMessageId.jpg"
        onProgress(0.25f)
        onProgress(0.75f)
        val mockUrl = "https://firebasestorage.googleapis.com/v0/b/demo/o/${android.net.Uri.encode(storagePath)}?alt=media&token=local"
        val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date(createdAt))
        val newMsg = ChatMessage(
            id = actualMessageId,
            conversationId = conversationId,
            senderName = "Fayruz Novarendi",
            text = caption.trim(),
            timestamp = timeNow,
            isFromMe = true,
            senderId = "usr_1",
            receiverId = _conversations.value.firstOrNull { it.id == conversationId }?.participantId.orEmpty(),
            timestampEpoch = createdAt,
            messageId = actualMessageId,
            messageType = ChatMessage.TYPE_IMAGE,
            imageUrl = mockUrl,
            storagePath = storagePath,
            createdAt = createdAt,
            status = ChatMessage.STATUS_SENT
        )

        val currentMap = _messagesMap.value
        val existingList = currentMap[conversationId] ?: emptyList()
        val updatedList = if (existingList.any { it.messageId == actualMessageId || it.id == actualMessageId }) {
            existingList.map { if (it.messageId == actualMessageId || it.id == actualMessageId) newMsg else it }
        } else {
            existingList + newMsg
        }
        _messagesMap.value = currentMap + (conversationId to updatedList)

        val convList = _conversations.value.toMutableList()
        val index = convList.indexOfFirst { it.id == conversationId }
        if (index != -1) {
            val preview = caption.trim().ifBlank {
                AppLocaleManager.getString(R.string.messages_image_preview_fallback, "Foto produk / struk")
            }
            val updated = convList[index].copy(
                latestMessage = "📷 $preview",
                timestamp = timeNow,
                timestampEpoch = createdAt
            )
            convList.removeAt(index)
            convList.add(0, updated)
            _conversations.value = convList
        }
        onProgress(1f)
        return Result.success(newMsg)
    }

    override fun markConversationAsRead(conversationId: String) {
        val convList = _conversations.value.map {
            if (it.id == conversationId) it.copy(unreadCount = 0) else it
        }
        _conversations.value = convList
    }

    private val jastiperQrisUrls = mutableMapOf<String, String>()

    fun setJastiperQrisForTest(jastiperId: String, qrisUrl: String) {
        jastiperQrisUrls[jastiperId] = qrisUrl
    }

    override suspend fun getOrCreateConversation(
        otherUserId: String,
        otherUserName: String,
        orderContext: String,
        relatedOrderId: String?,
        otherUserPhotoUrl: String?
    ): Conversation {
        val existing = _conversations.value.find { it.participantId == otherUserId }
        if (existing != null) return existing
        val newConvId = "conv_${System.currentTimeMillis()}"
        val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date())
        val newConv = Conversation(
            id = newConvId,
            participantId = otherUserId,
            participantName = otherUserName,
            participantPhotoUrl = otherUserPhotoUrl,
            participantMajor = "Industrial Engineering '24",
            role = "Jastiper",
            latestMessage = "Percakapan baru dimulai",
            timestamp = timeNow,
            unreadCount = 0,
            orderContext = orderContext,
            relatedOrderId = relatedOrderId,
            timestampEpoch = System.currentTimeMillis()
        )
        val list = _conversations.value.toMutableList()
        list.add(0, newConv)
        _conversations.value = list
        return newConv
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
        val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date())
        val orderNum = (883..999).random()
        val orderId = "JP-$orderNum"

        val matchedTripFee = _activeJastipers.value.firstOrNull {
            it.tripId == tripId || it.id == jastiperId
        }?.jastipFee ?: _activeTrip.value?.takeIf { it.id == tripId }?.jastipFee ?: jastipFee
        val feeAmount = com.jastipresu.data.util.AccountMediaUtils.parseRupiahAmount(matchedTripFee, 5000L)
        val jastiperFeeText = com.jastipresu.data.util.AccountMediaUtils.formatRupiah(feeAmount)
        val resolvedDeliveryPoint = when {
            shippingAddressLabel.isNotBlank() && shippingFullAddress.isNotBlank() ->
                "$shippingAddressLabel · $shippingFullAddress".take(600)
            shippingAddressLabel.isNotBlank() -> shippingAddressLabel.take(600)
            else -> dropOffLocation.displayName
        }

        val newOrder = JastipOrder(
            id = orderId,
            buyerId = "usr_1",
            buyerName = "Fayruz Novarendi",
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
            actualProductPrice = null, // Buyer does NOT enter price; Jastiper confirms in store!
            productSubtotal = null,
            jastipFee = jastiperFeeText,
            jastipFeeAmount = feeAmount,
            totalPrice = "Menunggu konfirmasi harga di toko",
            isPriceConfirmedByJastiper = false,
            isConfirmedByBuyer = false,
            jastiperPhotoUrl = jastiperPhotoUrl,
            buyerPhotoUrl = buyerPhotoUrl,
            status = OrderStatus.PENDING,
            timestamp = "Baru saja diajukan",
            orderTime = "Hari ini, $timeNow WIB",
            dropOffLocation = dropOffLocation,
            title = itemName,
            itemsSummary = "${quantity}x $itemName",
            deliveryPoint = resolvedDeliveryPoint,
            totalEstimate = "Estimasi fee $jastiperFeeText",
            shippingAddressLabel = shippingAddressLabel.ifBlank { dropOffLocation.displayName },
            shippingRecipientName = shippingRecipientName.ifBlank { "Fayruz Novarendi" },
            shippingPhoneNumber = shippingPhoneNumber,
            shippingFullAddress = shippingFullAddress.ifBlank { dropOffLocation.displayName },
            shippingLandmark = shippingLandmark,
            shippingLatitude = shippingLatitude,
            shippingLongitude = shippingLongitude,
            deliveryAddress = deliveryAddress
        )

        // Set as current order
        _currentOrder.value = newOrder
        val currentOrdersList = _allOrders.value.toMutableList()
        currentOrdersList.add(0, newOrder)
        _allOrders.value = currentOrdersList

        // Update active jastiper available capacity
        val jastipersList = _activeJastipers.value.toMutableList()
        val jIndex = jastipersList.indexOfFirst { it.id == jastiperId || it.tripId == tripId }
        if (jIndex != -1) {
            val jastiper = jastipersList[jIndex]
            val newOrders = (jastiper.currentOrders + 1).coerceAtMost(jastiper.maxOrders)
            val slotsLeft = (jastiper.maxOrders - newOrders).coerceAtLeast(0)
            jastipersList[jIndex] = jastiper.copy(
                currentOrders = newOrders,
                availableSlots = if (slotsLeft > 0) "$slotsLeft slots left" else "Penuh (0 slot)"
            )
            _activeJastipers.value = jastipersList
        }

        // Also ensure a chat conversation exists for coordination
        val convList = _conversations.value.toMutableList()
        val existingConv = convList.find { it.participantId == jastiperId }
        if (existingConv != null) {
            kotlinx.coroutines.runBlocking {
                sendMessage(
                    existingConv.id,
                    "Halo $jastiperName, aku baru mengajukan titipan: ${quantity}x $itemName ke $destinationName. Drop-off di ${dropOffLocation.shortName} yaa! Tolong infokan harga riilnya pas di toko."
                )
            }
        } else {
            val newConvId = "conv_${System.currentTimeMillis()}"
            val newConv = Conversation(
                id = newConvId,
                participantId = jastiperId,
                participantName = jastiperName,
                participantPhotoUrl = jastiperPhotoUrl,
                participantMajor = "Industrial Engineering '24",
                role = "Jastiper",
                latestMessage = "Titipan baru diajukan: ${quantity}x $itemName",
                timestamp = timeNow,
                unreadCount = 0,
                orderContext = "Order #$orderId · $destinationName",
                relatedOrderId = orderId,
                timestampEpoch = System.currentTimeMillis()
            )
            convList.add(0, newConv)
            _conversations.value = convList

            val currentMessages = _messagesMap.value
            _messagesMap.value = currentMessages + (newConvId to listOf(
                ChatMessage(
                    id = "msg_${System.currentTimeMillis()}",
                    conversationId = newConvId,
                    senderName = "Fayruz Novarendi",
                    text = "Halo $jastiperName, aku baru mengajukan titipan: ${quantity}x $itemName ke $destinationName. Drop-off di ${dropOffLocation.shortName} yaa!",
                    timestamp = timeNow,
                    isFromMe = true
                )
            ))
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
        val newTrip = JastiperTrip(
            id = "trip_${System.currentTimeMillis()}",
            jastiperId = "usr_1",
            jastiperName = "Fayruz Novarendi",
            destinationId = destinationId,
            destinationName = destinationName,
            status = TripStatus.EN_ROUTE,
            departureEstimate = departureEstimate,
            returnEstimate = returnEstimate,
            maxOrders = maxOrders,
            currentOrdersCount = 0,
            jastipFee = jastipFee,
            notes = notes,
            isLocationSharingEnabled = enableLocationSharing,
            jastiperPhotoUrl = jastiperPhotoUrl
        )

        _activeTrip.value = newTrip

        // Add to active jastipers list so others discover it
        val jList = _activeJastipers.value.toMutableList()
        jList.add(
            0,
            ActiveJastiper(
                id = "jas_user_1",
                tripId = newTrip.id,
                name = "Fayruz Novarendi",
                batchMajor = "Industrial Engineering '24",
                headingTo = destinationName,
                destinationId = destinationId,
                status = TripStatus.EN_ROUTE,
                departureTime = departureEstimate,
                returnEstimate = returnEstimate,
                currentOrders = 0,
                maxOrders = maxOrders,
                availableSlots = "$maxOrders slots left",
                jastipFee = jastipFee,
                rating = 5.0f,
                phoneOrTelegramTag = "@fnovarendi_ie",
                notes = notes,
                completedTrips = 6,
                completedOrders = 14,
                jastiperPhotoUrl = jastiperPhotoUrl
            )
        )
        _activeJastipers.value = jList

        return newTrip
    }

    override fun updateTripStatus(status: TripStatus) {
        val current = _activeTrip.value ?: return
        val updated = current.copy(
            status = status,
            // Automatically stop location sharing when trip is completed or cancelled
            isLocationSharingEnabled = if (status == TripStatus.COMPLETED || status == TripStatus.CANCELLED) false else current.isLocationSharingEnabled
        )
        _activeTrip.value = updated

        // Sync with active jastipers list
        val jList = _activeJastipers.value.map {
            if (it.tripId == current.id) {
                it.copy(status = status)
            } else it
        }
        _activeJastipers.value = jList

        if (status == TripStatus.COMPLETED || status == TripStatus.CANCELLED) {
            stopJastiperLocationSharing()
        }
    }

    override fun toggleTripLocationSharing(enabled: Boolean) {
        val current = _activeTrip.value ?: return
        // Location sharing only active while trip is active
        if (current.status.isActive) {
            _activeTrip.value = current.copy(isLocationSharingEnabled = enabled)
            if (!enabled) {
                stopJastiperLocationSharing()
            }
        }
    }

    override fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        val existing = getOrderById(orderId) ?: return
        if (existing.effectiveIsArchived || existing.status == OrderStatus.CANCELLED || existing.status == OrderStatus.REJECTED) {
            return
        }
        val valid = when (existing.status) {
            OrderStatus.PENDING -> newStatus == OrderStatus.ACCEPTED || newStatus == OrderStatus.REJECTED || newStatus == OrderStatus.CANCELLED
            OrderStatus.ACCEPTED -> newStatus == OrderStatus.SHOPPING
            OrderStatus.SHOPPING -> newStatus == OrderStatus.READY
            OrderStatus.READY -> newStatus == OrderStatus.COMPLETED
            else -> false
        }
        if (!valid) return

        val updatedOrder = if (newStatus == OrderStatus.COMPLETED) {
            existing.copy(
                status = OrderStatus.COMPLETED,
                handoverConfirmedByJastiper = true,
                completedAt = Timestamp.now(),
                timestamp = "Menunggu konfirmasi diterima buyer"
            )
        } else {
            existing.copy(status = newStatus)
        }

        if (_currentOrder.value?.id == orderId) {
            _currentOrder.value = updatedOrder
        }
        _allOrders.value = _allOrders.value.map {
            if (it.id == orderId) updatedOrder else it
        }
    }

    override fun updateOrderPrice(orderId: String, actualProductPrice: String, productSubtotal: String, totalPrice: String) {
        val existing = getOrderById(orderId) ?: return
        if (existing.effectiveIsArchived || (existing.status != OrderStatus.ACCEPTED && existing.status != OrderStatus.SHOPPING)) {
            return
        }
        val updatedOrder = existing.copy(
            actualProductPrice = actualProductPrice,
            productSubtotal = productSubtotal,
            totalPrice = totalPrice,
            isPriceConfirmedByJastiper = true,
            totalEstimate = totalPrice
        )
        if (_currentOrder.value?.id == orderId) {
            _currentOrder.value = updatedOrder
        }
        _allOrders.value = _allOrders.value.map {
            if (it.id == orderId) updatedOrder else it
        }
    }

    override suspend fun confirmJastiperHandover(orderId: String): Result<Unit> {
        val existing = getOrderById(orderId)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_order_not_found, "Pesanan tidak ditemukan.")
                )
            )
        if (existing.status != OrderStatus.READY || existing.handoverConfirmedByJastiper || existing.effectiveIsArchived) {
            return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(
                        R.string.repo_handover_invalid_or_done_short,
                        "Pesanan belum siap diserahkan atau sudah dikonfirmasi."
                    )
                )
            )
        }
        val updated = existing.copy(
            status = OrderStatus.COMPLETED,
            handoverConfirmedByJastiper = true,
            completedAt = Timestamp.now(),
            timestamp = "Menunggu konfirmasi diterima buyer"
        )
        if (_currentOrder.value?.id == orderId) {
            _currentOrder.value = updated
        }
        _allOrders.value = _allOrders.value.map { if (it.id == orderId) updated else it }
        return Result.success(Unit)
    }

    override suspend fun confirmBuyerOrderReceived(orderId: String): Result<Unit> {
        val existing = getOrderById(orderId)
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(R.string.repo_order_not_found, "Pesanan tidak ditemukan.")
                )
            )
        if (existing.status != OrderStatus.COMPLETED || existing.effectiveIsArchived || existing.isConfirmedByBuyer) {
            return Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(
                        R.string.repo_receipt_invalid_state,
                        "Pesanan belum siap diterima atau sudah diarsipkan."
                    )
                )
            )
        }
        val updated = existing.copy(
            isConfirmedByBuyer = true,
            handoverConfirmedByBuyer = true,
            receivedConfirmedBy = existing.buyerId.ifBlank { "usr_1" },
            isArchived = true,
            archivedAt = Timestamp.now(),
            timestamp = "Barang diterima · Selesai"
        )
        if (_currentOrder.value?.id == orderId) {
            _currentOrder.value = _allOrders.value.firstOrNull { it.id != orderId && !it.status.isTerminal }
        }
        _allOrders.value = _allOrders.value.map { if (it.id == orderId) updated else it }
        return Result.success(Unit)
    }

    override suspend fun fetchAuthorizedJastiperQrisUrl(orderId: String, jastiperId: String): Result<String?> {
        val order = getOrderById(orderId)
            ?: return Result.failure(
                SecurityException(
                    AppLocaleManager.getString(
                        R.string.repo_qris_access_denied_no_order,
                        "Akses QRIS ditolak: pesanan tidak ditemukan."
                    )
                )
            )
        if (order.jastiperId != jastiperId) {
            return Result.failure(
                SecurityException(
                    AppLocaleManager.getString(R.string.repo_qris_access_denied, "Akses QRIS ditolak.")
                )
            )
        }
        return Result.success(jastiperQrisUrls[jastiperId])
    }

    override suspend fun deleteTrip(tripId: String): Result<Unit> {
        if (_activeTrip.value?.id == tripId) {
            _activeTrip.value = null
            stopJastiperLocationSharing()
        }
        return Result.success(Unit)
    }

    private val _liveLocations = MutableStateFlow<List<JastiperLiveLocation>>(emptyList())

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
        if (!latitude.isFinite() || !longitude.isFinite()) return
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        if (kotlin.math.abs(latitude) < 1e-6 && kotlin.math.abs(longitude) < 1e-6) return

        val resolvedTripId = tripId?.trim().orEmpty().ifBlank { _activeTrip.value?.id.orEmpty() }
        val nowMs = System.currentTimeMillis()
        val current = _liveLocations.value.toMutableList()
        val existingIndex = current.indexOfFirst { it.userId == "local_jastiper" }
        val loc = JastiperLiveLocation(
            userId = "local_jastiper",
            displayName = "Zahara Amalia (You)",
            latitude = latitude,
            longitude = longitude,
            isSharingLocation = true,
            tripId = resolvedTripId,
            accuracyMeters = accuracyMeters?.takeIf { it.isFinite() && it >= 0.0 },
            updatedAt = Timestamp.now(),
            updatedAtEpoch = nowMs
        )
        if (existingIndex >= 0) {
            current[existingIndex] = loc
        } else {
            current.add(loc)
        }
        _liveLocations.value = current
    }

    override fun stopJastiperLocationSharing() {
        val current = _liveLocations.value
        val hasLocal = current.any { it.userId == "local_jastiper" && it.isSharingLocation }
        if (hasLocal) {
            _liveLocations.value = current.map {
                if (it.userId == "local_jastiper") {
                    it.copy(isSharingLocation = false, updatedAt = Timestamp.now(), updatedAtEpoch = System.currentTimeMillis())
                } else it
            }
        }
    }

    override fun getLiveJastiperLocations(): Flow<List<JastiperLiveLocation>> = _liveLocations
}
