package com.jastipresu.domain.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.util.AccountMediaUtils
import java.text.SimpleDateFormat
import java.util.Locale

enum class OrderStatus(
    val displayName: String,
    @StringRes val labelRes: Int,
) {
    PENDING("Pending", R.string.order_status_pending),
    ACCEPTED("Accepted", R.string.order_status_accepted),
    SHOPPING("Shopping", R.string.order_status_shopping),
    READY("Ready for Drop-off", R.string.order_status_ready),
    COMPLETED("Completed", R.string.order_status_completed),
    CANCELLED("Cancelled", R.string.order_status_cancelled),
    REJECTED("Rejected", R.string.order_status_rejected);

    val isTerminal: Boolean
        get() = this == COMPLETED || this == CANCELLED || this == REJECTED

    fun localizedDisplayName(): String = AppLocaleManager.getString(labelRes, displayName)

    companion object {
        val READY_FOR_PICKUP: OrderStatus get() = READY

        fun fromString(value: String?): OrderStatus {
            if (value == null) return PENDING
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PENDING
        }
    }
}

@Immutable
data class JastipOrder(
    val id: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val jastiperId: String = "",
    val jastiperName: String = "",
    val tripId: String = "",
    val destinationId: String = "",
    val destinationName: String = "",
    val storeName: String = "",
    val itemName: String = "",
    val quantity: Int = 1,
    val productPhotoPreset: String? = null,
    val notes: String = "",
    val actualProductPrice: String? = null,
    val productSubtotal: String? = null,
    val jastipFee: String = "Rp 5.000",
    val jastipFeeAmount: Long = AccountMediaUtils.parseRupiahAmount(jastipFee, 5000L),
    val totalPrice: String = "",
    val isPriceConfirmedByJastiper: Boolean = false,
    val isConfirmedByBuyer: Boolean = false,
    val isArchived: Boolean = false,
    val handoverConfirmedByJastiper: Boolean = false,
    val handoverConfirmedByBuyer: Boolean = false,
    val receivedConfirmedBy: String? = null,
    val completedAt: Timestamp? = null,
    val archivedAt: Timestamp? = null,
    val jastiperPhotoUrl: String? = null,
    val buyerPhotoUrl: String? = null,
    val status: OrderStatus = OrderStatus.PENDING,
    val timestamp: String = "Baru dibuat",
    val orderTime: String = "",
    val dropOffLocation: DropOffLocation = DropOffLocation.SBH,
    val title: String = "",
    val itemsSummary: String = "",
    val deliveryPoint: String = "",
    val totalEstimate: String = "",
    // Shipping Address Snapshot fields (Phase 4.13)
    val shippingAddressLabel: String = "",
    val shippingRecipientName: String = "",
    val shippingPhoneNumber: String = "",
    val shippingFullAddress: String = "",
    val shippingLandmark: String = "",
    val shippingLatitude: Double? = null,
    val shippingLongitude: Double? = null,
    val deliveryAddress: DeliveryAddressSnapshot? = null,
) {
    val destination: String get() = destinationName
    val productPriceFormatted: String
        get() = actualProductPrice ?: AppLocaleManager.getString(R.string.order_product_price_waiting, "Menunggu struk")
    val jastipFeeFormatted: String get() = jastipFee
    val totalFormatted: String
        get() = if (totalPrice.isNotBlank()) totalPrice else AppLocaleManager.getString(R.string.order_total_waiting, "Menunggu konfirmasi")

    val effectiveIsArchived: Boolean
        get() = isArchived || isConfirmedByBuyer || handoverConfirmedByBuyer

    val effectiveDeliveryTitle: String
        get() = deliveryAddress?.label?.ifBlank { null }
            ?: shippingAddressLabel.ifBlank { null }
            ?: deliveryPoint.ifBlank { dropOffLocation.localizedDisplayName() }

    val effectiveDeliveryFullAddress: String
        get() = deliveryAddress?.fullAddress?.ifBlank { null }
            ?: shippingFullAddress.ifBlank { null }
            ?: deliveryPoint.ifBlank { dropOffLocation.localizedDisplayName() }

    fun canJastiperViewSensitiveAddress(): Boolean {
        return !effectiveIsArchived && status != OrderStatus.CANCELLED && status != OrderStatus.REJECTED
    }

    fun formattedCompletedAt(
        locale: Locale = com.jastipresu.data.preferences.AppLocaleManager.currentFormattingLocale(),
    ): String? = formatTimestamp(completedAt, locale)

    fun formattedArchivedAt(
        locale: Locale = com.jastipresu.data.preferences.AppLocaleManager.currentFormattingLocale(),
    ): String? = formatTimestamp(archivedAt, locale)

    private fun formatTimestamp(
        ts: Timestamp?,
        locale: Locale = com.jastipresu.data.preferences.AppLocaleManager.currentFormattingLocale(),
    ): String? {
        val date = ts?.toDate() ?: return null
        return SimpleDateFormat("d MMM yyyy, HH:mm", locale).format(date)
    }

    fun toFirestoreMap(): Map<String, Any> {
        val resolvedLabel = deliveryAddress?.label ?: shippingAddressLabel
        val resolvedRecipient = deliveryAddress?.recipientName ?: shippingRecipientName
        val resolvedPhone = deliveryAddress?.phoneNumber ?: shippingPhoneNumber
        val resolvedFullAddress = deliveryAddress?.fullAddress ?: shippingFullAddress
        val resolvedLandmark = deliveryAddress?.landmark ?: shippingLandmark
        val resolvedLat = deliveryAddress?.latitude ?: shippingLatitude
        val resolvedLng = deliveryAddress?.longitude ?: shippingLongitude

        val map = mutableMapOf<String, Any>(
            "id" to id,
            "buyerId" to buyerId,
            "buyerName" to buyerName,
            "jastiperId" to jastiperId,
            "jastiperName" to jastiperName,
            "tripId" to tripId,
            "destinationId" to destinationId,
            "destinationName" to destinationName,
            "storeName" to storeName,
            "itemName" to itemName,
            "quantity" to quantity,
            "notes" to notes,
            "jastipFee" to jastipFee,
            "jastipFeeAmount" to jastipFeeAmount.coerceIn(0L, AccountMediaUtils.MAX_JASTIP_FEE_IDR),
            "totalPrice" to totalPrice,
            "isPriceConfirmedByJastiper" to isPriceConfirmedByJastiper,
            "isConfirmedByBuyer" to isConfirmedByBuyer,
            "isArchived" to isArchived,
            "handoverConfirmedByJastiper" to handoverConfirmedByJastiper,
            "handoverConfirmedByBuyer" to handoverConfirmedByBuyer,
            "status" to status.name,
            "timestamp" to timestamp,
            "orderTime" to orderTime,
            "dropOffLocation" to dropOffLocation.name,
            "title" to title.ifBlank { itemName },
            "itemsSummary" to itemsSummary.ifBlank { "$quantity item · $itemName" },
            "deliveryPoint" to deliveryPoint.ifBlank { resolvedLabel.ifBlank { dropOffLocation.displayName } },
            "totalEstimate" to totalEstimate,
            "shippingAddressLabel" to resolvedLabel,
            "shippingRecipientName" to resolvedRecipient,
            "shippingPhoneNumber" to resolvedPhone,
            "shippingFullAddress" to resolvedFullAddress,
            "shippingLandmark" to resolvedLandmark
        )
        if (resolvedLat != null) map["shippingLatitude"] = resolvedLat
        if (resolvedLng != null) map["shippingLongitude"] = resolvedLng
        if (deliveryAddress != null) {
            map["deliveryAddress"] = deliveryAddress.toFirestoreMap()
        }
        if (productPhotoPreset != null) map["productPhotoPreset"] = productPhotoPreset
        if (actualProductPrice != null) map["actualProductPrice"] = actualProductPrice
        if (productSubtotal != null) map["productSubtotal"] = productSubtotal
        if (!receivedConfirmedBy.isNullOrBlank()) map["receivedConfirmedBy"] = receivedConfirmedBy
        if (completedAt != null) map["completedAt"] = completedAt
        if (archivedAt != null) map["archivedAt"] = archivedAt
        if (!jastiperPhotoUrl.isNullOrBlank()) map["jastiperPhotoUrl"] = jastiperPhotoUrl
        if (!buyerPhotoUrl.isNullOrBlank()) map["buyerPhotoUrl"] = buyerPhotoUrl
        return map
    }

    companion object {
        fun fromFirestoreMap(data: Map<String, Any>?): JastipOrder? {
            if (data == null) return null
            val id = data["id"] as? String ?: ""
            if (id.isBlank()) return null

            val statusStr = data["status"] as? String
            val dropOffStr = data["dropOffLocation"] as? String ?: DropOffLocation.SBH.name
            val feeText = data["jastipFee"] as? String ?: "Rp 5.000"
            val feeAmount = (data["jastipFeeAmount"] as? Number)?.toLong()
                ?: AccountMediaUtils.parseRupiahAmount(feeText, 5000L)
            val confirmedByBuyer = data["isConfirmedByBuyer"] as? Boolean ?: false
            val handoverBuyer = data["handoverConfirmedByBuyer"] as? Boolean ?: confirmedByBuyer

            @Suppress("UNCHECKED_CAST")
            val deliveryMap = data["deliveryAddress"] as? Map<String, Any>
            val parsedDelivery = DeliveryAddressSnapshot.fromFirestoreMap(deliveryMap)
                ?: if (data.containsKey("shippingAddressLabel") || data.containsKey("shippingFullAddress")) {
                    DeliveryAddressSnapshot(
                        addressId = "",
                        label = data["shippingAddressLabel"] as? String ?: "",
                        recipientName = data["shippingRecipientName"] as? String ?: "",
                        phoneNumber = data["shippingPhoneNumber"] as? String ?: "",
                        fullAddress = data["shippingFullAddress"] as? String ?: "",
                        landmark = data["shippingLandmark"] as? String ?: "",
                        latitude = (data["shippingLatitude"] as? Number)?.toDouble(),
                        longitude = (data["shippingLongitude"] as? Number)?.toDouble()
                    )
                } else null

            val label = parsedDelivery?.label ?: (data["shippingAddressLabel"] as? String ?: "")
            val recipient = parsedDelivery?.recipientName ?: (data["shippingRecipientName"] as? String ?: "")
            val phone = parsedDelivery?.phoneNumber ?: (data["shippingPhoneNumber"] as? String ?: "")
            val fullAddr = parsedDelivery?.fullAddress ?: (data["shippingFullAddress"] as? String ?: "")
            val landmark = parsedDelivery?.landmark ?: (data["shippingLandmark"] as? String ?: "")
            val lat = parsedDelivery?.latitude ?: (data["shippingLatitude"] as? Number)?.toDouble()
            val lng = parsedDelivery?.longitude ?: (data["shippingLongitude"] as? Number)?.toDouble()

            return JastipOrder(
                id = id,
                buyerId = data["buyerId"] as? String ?: "",
                buyerName = data["buyerName"] as? String ?: "",
                jastiperId = data["jastiperId"] as? String ?: "",
                jastiperName = data["jastiperName"] as? String ?: "",
                tripId = data["tripId"] as? String ?: "",
                destinationId = data["destinationId"] as? String ?: "",
                destinationName = data["destinationName"] as? String ?: "",
                storeName = data["storeName"] as? String ?: "",
                itemName = data["itemName"] as? String ?: "",
                quantity = (data["quantity"] as? Number)?.toInt() ?: 1,
                productPhotoPreset = data["productPhotoPreset"] as? String,
                notes = data["notes"] as? String ?: "",
                actualProductPrice = data["actualProductPrice"] as? String,
                productSubtotal = data["productSubtotal"] as? String,
                jastipFee = feeText,
                jastipFeeAmount = feeAmount,
                totalPrice = data["totalPrice"] as? String ?: "",
                isPriceConfirmedByJastiper = data["isPriceConfirmedByJastiper"] as? Boolean ?: false,
                isConfirmedByBuyer = confirmedByBuyer,
                isArchived = data["isArchived"] as? Boolean ?: false,
                handoverConfirmedByJastiper = data["handoverConfirmedByJastiper"] as? Boolean ?: false,
                handoverConfirmedByBuyer = handoverBuyer,
                receivedConfirmedBy = data["receivedConfirmedBy"] as? String,
                completedAt = data["completedAt"] as? Timestamp,
                archivedAt = data["archivedAt"] as? Timestamp,
                jastiperPhotoUrl = data["jastiperPhotoUrl"] as? String,
                buyerPhotoUrl = data["buyerPhotoUrl"] as? String,
                status = OrderStatus.fromString(statusStr),
                timestamp = data["timestamp"] as? String ?: "",
                orderTime = data["orderTime"] as? String ?: "",
                dropOffLocation = DropOffLocation.fromString(dropOffStr),
                title = data["title"] as? String ?: "",
                itemsSummary = data["itemsSummary"] as? String ?: "",
                deliveryPoint = data["deliveryPoint"] as? String ?: "",
                totalEstimate = data["totalEstimate"] as? String ?: "",
                shippingAddressLabel = label,
                shippingRecipientName = recipient,
                shippingPhoneNumber = phone,
                shippingFullAddress = fullAddr,
                shippingLandmark = landmark,
                shippingLatitude = lat,
                shippingLongitude = lng,
                deliveryAddress = parsedDelivery
            )
        }
    }
}

@Immutable
data class RecentActivity(
    val id: String,
    val title: String,
    val storeOrPlace: String,
    val timeAgo: String,
    val isDeliveryCompleted: Boolean = true,
    val cost: String,
    val relatedOrderId: String? = null,
    val destinationName: String = "Hollywood Junction",
    val dropOffLocation: DropOffLocation = DropOffLocation.SBH,
)

@Immutable
data class PersonalRecommendation(
    val id: String,
    val title: String,
    val spotName: String,
    val tag: String,
    val estPrice: String,
    val destinationId: String = "spot_1",
)
