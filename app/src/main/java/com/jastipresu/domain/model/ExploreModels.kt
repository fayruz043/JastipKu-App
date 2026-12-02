package com.jastipresu.domain.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager

enum class DropOffLocation(val displayName: String, val shortName: String) {
    SBH("Student Boarding House (SBH)", "SBH Dorm"),
    NBH("New Beverly Hills (NBH)", "NBH Dorm"),
    ELVIS("Elvis Tower", "Elvis Tower"),
    MONROE("Monroe Apartment", "Monroe Apt"),
    CUSTOM("Alamat Tersimpan", "Alamat");

    fun localizedDisplayName(): String = if (this == CUSTOM) {
        AppLocaleManager.getString(R.string.dropoff_custom_full, displayName)
    } else {
        displayName
    }

    fun localizedShortName(): String = if (this == CUSTOM) {
        AppLocaleManager.getString(R.string.dropoff_custom_short, shortName)
    } else {
        shortName
    }

    companion object {
        fun fromString(value: String?): DropOffLocation {
            if (value == null) return SBH
            return entries.firstOrNull { 
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.contains(value, ignoreCase = true) ||
                it.shortName.contains(value, ignoreCase = true)
            } ?: SBH
        }
    }
}

enum class TripStatus(
    val displayName: String,
    @StringRes val labelRes: Int,
) {
    EN_ROUTE("En Route", R.string.trip_status_otw),
    AT_DESTINATION("At Destination", R.string.trip_status_at_dest),
    RETURNING("Returning", R.string.trip_status_otw_back),
    COMPLETED("Completed", R.string.trip_status_completed),
    CANCELLED("Cancelled", R.string.order_status_cancelled);

    val isActive: Boolean
        get() = this == EN_ROUTE || this == AT_DESTINATION || this == RETURNING

    fun localizedDisplayName(): String = AppLocaleManager.getString(labelRes, displayName)

    companion object {
        fun fromString(value: String?): TripStatus {
            if (value == null) return EN_ROUTE
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EN_ROUTE
        }
    }
}

@Immutable
data class ActiveJastiper(
    val id: String = "",
    val tripId: String = "",
    val name: String = "",
    val batchMajor: String = "Industrial Engineering '24",
    val headingTo: String = "",
    val destinationId: String = "",
    val status: TripStatus = TripStatus.EN_ROUTE,
    val departureTime: String = "Hari ini, 13:00",
    val returnEstimate: String = "Hari ini, 18:00",
    val currentOrders: Int = 0,
    val maxOrders: Int = 5,
    val availableSlots: String = "5 slots left",
    val jastipFee: String = "Rp 5.000 / item",
    val rating: Float = 5.0f,
    val reviewsCount: Int = 0,
    val phoneOrTelegramTag: String = "@presuniv_jastip",
    val notes: String = "Bisa titip makanan, minuman, dan barang retail. Chat dulu ya! 😊",
    val completedTrips: Int = 0,
    val completedOrders: Int = 0,
    val jastiperPhotoUrl: String? = null,
) {
    val estimatedReturn: String get() = returnEstimate
}

@Immutable
data class ShoppingSpot(
    val id: String,
    val name: String,
    val area: String,
    val category: String,
    val distance: String,
    val address: String,
    val description: String = "Mall modern dengan berbagai pilihan toko, restoran, dan kebutuhan sehari-hari.",
    val popularItems: List<String> = emptyList(),
    val popularStores: List<String> = listOf("AEON Supermarket", "Uniqlo Fashion", "Starbucks F&B", "Gramedia Books"),
    val categories: List<String> = listOf("Fashion", "F&B", "Lifestyle", "Groceries"),
    val activeJastipersCount: Int = 0,
    val totalStores: String = "50+",
) {
    val estimatedDistance: String get() = distance
}

@Immutable
data class JastiperTrip(
    val id: String = "",
    val jastiperId: String = "",
    val jastiperName: String = "",
    val destinationId: String = "",
    val destinationName: String = "",
    val status: TripStatus = TripStatus.EN_ROUTE,
    val departureEstimate: String = "",
    val returnEstimate: String = "",
    val maxOrders: Int = 5,
    val currentOrdersCount: Int = 0,
    val jastipFee: String = "Rp 5.000",
    val notes: String = "",
    val isLocationSharingEnabled: Boolean = true,
    val jastiperPhotoUrl: String? = null,
) {
    fun toFirestoreMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "id" to id,
            "jastiperId" to jastiperId,
            "jastiperName" to jastiperName,
            "destinationId" to destinationId,
            "destinationName" to destinationName,
            "status" to status.name,
            "departureEstimate" to departureEstimate,
            "returnEstimate" to returnEstimate,
            "maxOrders" to maxOrders,
            "currentOrdersCount" to currentOrdersCount,
            "jastipFee" to jastipFee,
            "notes" to notes,
            "isLocationSharingEnabled" to isLocationSharingEnabled
        )
        if (!jastiperPhotoUrl.isNullOrBlank()) map["jastiperPhotoUrl"] = jastiperPhotoUrl
        return map
    }

    companion object {
        fun fromFirestoreMap(data: Map<String, Any>?): JastiperTrip? {
            if (data == null) return null
            val id = data["id"] as? String ?: ""
            if (id.isBlank()) return null
            val statusStr = data["status"] as? String

            return JastiperTrip(
                id = id,
                jastiperId = data["jastiperId"] as? String ?: "",
                jastiperName = data["jastiperName"] as? String ?: "",
                destinationId = data["destinationId"] as? String ?: "",
                destinationName = data["destinationName"] as? String ?: "",
                status = TripStatus.fromString(statusStr),
                departureEstimate = data["departureEstimate"] as? String ?: "",
                returnEstimate = data["returnEstimate"] as? String ?: "",
                maxOrders = (data["maxOrders"] as? Number)?.toInt() ?: 5,
                currentOrdersCount = (data["currentOrdersCount"] as? Number)?.toInt() ?: 0,
                jastipFee = data["jastipFee"] as? String ?: "Rp 5.000",
                notes = data["notes"] as? String ?: "",
                isLocationSharingEnabled = data["isLocationSharingEnabled"] as? Boolean ?: true,
                jastiperPhotoUrl = data["jastiperPhotoUrl"] as? String
            )
        }
    }
}
