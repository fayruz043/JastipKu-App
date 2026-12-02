package com.jastipresu.domain.model

import androidx.compose.runtime.Immutable
import com.jastipresu.data.util.AccountMediaUtils

enum class UserMode {
    BUYER,
    JASTIPER
}

/**
 * Model representing a President University student user (Buyer or Jastiper).
 */
@Immutable
data class User(
    val id: String = "",
    val fullName: String = "",
    val major: String = "Industrial Engineering",
    val batch: String = "Batch 24",
    val campus: String = "President University, Cikarang",
    val currentMode: UserMode = UserMode.BUYER,
    val studentEmail: String = "",
    val rating: Float = 5.0f,
    val completedOrders: Int = 0,
    val completedTrips: Int = 0,
    val activeTrips: Int = 0,
    val defaultDropOff: DropOffLocation = DropOffLocation.SBH,
    val photoUrl: String? = null,
    val defaultJastipFee: String = "Rp 5.000",
    val defaultJastipFeeAmount: Long = AccountMediaUtils.parseRupiahAmount(defaultJastipFee, 5000L),
    val hasQris: Boolean = false,
    // Populated in-memory for the owner from /jastiper_qris/{uid}; never written to /users/{uid}.
    val qrisImageUrl: String? = null,
) {
    val totalOrders: Int get() = completedOrders
    val totalTrips: Int get() = completedTrips

    fun toFirestoreMap(): Map<String, Any> {
        val feeAmount = defaultJastipFeeAmount.coerceIn(0L, AccountMediaUtils.MAX_JASTIP_FEE_IDR)
        val normalizedFee = defaultJastipFee.ifBlank { AccountMediaUtils.formatRupiah(feeAmount) }
        val map = mutableMapOf<String, Any>(
            "id" to id,
            "fullName" to fullName,
            "major" to major,
            "batch" to batch,
            "campus" to campus,
            "currentMode" to currentMode.name,
            "studentEmail" to studentEmail,
            "rating" to rating.toDouble(),
            "completedOrders" to completedOrders,
            "completedTrips" to completedTrips,
            "activeTrips" to activeTrips,
            "defaultDropOff" to if (defaultDropOff == DropOffLocation.CUSTOM) DropOffLocation.SBH.name else defaultDropOff.name,
            "defaultJastipFee" to normalizedFee,
            "defaultJastipFeeAmount" to feeAmount,
            "hasQris" to hasQris
        )
        if (!photoUrl.isNullOrBlank()) map["photoUrl"] = photoUrl
        return map
    }

    companion object {
        fun fromFirestoreMap(data: Map<String, Any>?): User? {
            if (data == null) return null
            val id = data["id"] as? String ?: ""
            if (id.isBlank()) return null
            val modeStr = data["currentMode"] as? String ?: UserMode.BUYER.name
            val mode = runCatching { UserMode.valueOf(modeStr) }.getOrDefault(UserMode.BUYER)
            val dropOffStr = data["defaultDropOff"] as? String ?: DropOffLocation.SBH.name
            val dropOff = DropOffLocation.fromString(dropOffStr)
            val feeText = data["defaultJastipFee"] as? String ?: "Rp 5.000"
            val feeAmount = (data["defaultJastipFeeAmount"] as? Number)?.toLong()
                ?: AccountMediaUtils.parseRupiahAmount(feeText, 5000L)

            return User(
                id = id,
                fullName = data["fullName"] as? String ?: "Mahasiswa PresUniv",
                major = data["major"] as? String ?: "Industrial Engineering",
                batch = data["batch"] as? String ?: "Batch 24",
                campus = data["campus"] as? String ?: "President University, Cikarang",
                currentMode = mode,
                studentEmail = data["studentEmail"] as? String ?: "",
                rating = (data["rating"] as? Number)?.toFloat() ?: 5.0f,
                completedOrders = (data["completedOrders"] as? Number)?.toInt() ?: 0,
                completedTrips = (data["completedTrips"] as? Number)?.toInt() ?: 0,
                activeTrips = (data["activeTrips"] as? Number)?.toInt() ?: 0,
                defaultDropOff = dropOff,
                photoUrl = data["photoUrl"] as? String,
                defaultJastipFee = feeText,
                defaultJastipFeeAmount = feeAmount,
                hasQris = data["hasQris"] as? Boolean ?: false,
                qrisImageUrl = null
            )
        }
    }
}

