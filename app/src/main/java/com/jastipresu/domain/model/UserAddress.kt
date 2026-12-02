package com.jastipresu.domain.model

import androidx.compose.runtime.Immutable
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import java.util.Locale

@Immutable
data class UserAddress(
    val id: String = "",
    val userId: String = "",
    val label: String = "Rumah",
    val recipientName: String = "",
    val phoneNumber: String = "",
    val fullAddress: String = "",
    val landmark: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isPrimary: Boolean = false,
) {
    val isDefault: Boolean get() = isPrimary

    fun formatCoordinates(): String? {
        if (latitude == null || longitude == null) return null
        return String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    }

    fun toFirestoreMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "id" to id,
            "userId" to userId,
            "label" to label,
            "recipientName" to recipientName,
            "phoneNumber" to phoneNumber,
            "fullAddress" to fullAddress,
            "landmark" to landmark,
            "isPrimary" to isPrimary
        )
        if (latitude != null) map["latitude"] = latitude
        if (longitude != null) map["longitude"] = longitude
        return map
    }

    fun toDeliverySnapshot(): DeliveryAddressSnapshot {
        return DeliveryAddressSnapshot(
            addressId = id,
            label = label,
            recipientName = recipientName,
            phoneNumber = phoneNumber,
            fullAddress = fullAddress,
            landmark = landmark,
            latitude = latitude,
            longitude = longitude
        )
    }

    companion object {
        const val MAX_LABEL_LENGTH = 40
        const val MAX_RECIPIENT_LENGTH = 100
        const val MAX_PHONE_LENGTH = 30
        const val MAX_FULL_ADDRESS_LENGTH = 500
        const val MAX_LANDMARK_LENGTH = 200

        fun validateFields(
            label: String,
            recipientName: String,
            phoneNumber: String,
            fullAddress: String,
            landmark: String = "",
            latitude: Double? = null,
            longitude: Double? = null,
        ): String? {
            if (label.isBlank()) {
                return AppLocaleManager.getString(R.string.address_val_label_required, "Label alamat wajib diisi.")
            }
            if (label.length > MAX_LABEL_LENGTH) {
                return AppLocaleManager.getString(
                    R.string.address_val_label_max,
                    "Label alamat maksimal %1\$d karakter.",
                    MAX_LABEL_LENGTH
                )
            }
            if (recipientName.isBlank()) {
                return AppLocaleManager.getString(R.string.address_val_recipient_required, "Nama penerima wajib diisi.")
            }
            if (recipientName.length > MAX_RECIPIENT_LENGTH) {
                return AppLocaleManager.getString(
                    R.string.address_val_recipient_max,
                    "Nama penerima maksimal %1\$d karakter.",
                    MAX_RECIPIENT_LENGTH
                )
            }
            if (phoneNumber.isBlank()) {
                return AppLocaleManager.getString(R.string.address_val_phone_required, "Nomor telepon wajib diisi.")
            }
            val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }
            if (cleanPhone.length < 8) {
                return AppLocaleManager.getString(R.string.address_val_phone_min_digits, "Nomor telepon minimal 8 digit.")
            }
            if (phoneNumber.length > MAX_PHONE_LENGTH) {
                return AppLocaleManager.getString(
                    R.string.address_val_phone_max,
                    "Nomor telepon maksimal %1\$d karakter.",
                    MAX_PHONE_LENGTH
                )
            }
            if (fullAddress.isBlank()) {
                return AppLocaleManager.getString(R.string.address_val_full_required, "Alamat lengkap wajib diisi.")
            }
            if (fullAddress.length > MAX_FULL_ADDRESS_LENGTH) {
                return AppLocaleManager.getString(
                    R.string.address_val_full_max,
                    "Alamat maksimal %1\$d karakter.",
                    MAX_FULL_ADDRESS_LENGTH
                )
            }
            if (landmark.length > MAX_LANDMARK_LENGTH) {
                return AppLocaleManager.getString(
                    R.string.address_val_landmark_max,
                    "Patokan maksimal %1\$d karakter.",
                    MAX_LANDMARK_LENGTH
                )
            }
            if (latitude != null && longitude == null) {
                return AppLocaleManager.getString(
                    R.string.address_val_gps_pair_required,
                    "Koordinat GPS harus berupa pasangan latitude dan longitude."
                )
            }
            if (latitude == null && longitude != null) {
                return AppLocaleManager.getString(
                    R.string.address_val_gps_pair_required,
                    "Koordinat GPS harus berupa pasangan latitude dan longitude."
                )
            }
            if (latitude != null && (latitude < -90.0 || latitude > 90.0)) {
                return AppLocaleManager.getString(
                    R.string.address_val_gps_lat_invalid,
                    "Koordinat lintang GPS tidak valid."
                )
            }
            if (longitude != null && (longitude < -180.0 || longitude > 180.0)) {
                return AppLocaleManager.getString(
                    R.string.address_val_gps_lng_invalid,
                    "Koordinat bujur GPS tidak valid."
                )
            }
            return null
        }

        fun formatCoordinates(lat: Double?, lng: Double?): String {
            if (lat == null || lng == null) {
                return AppLocaleManager.getString(R.string.address_gps_unset, "GPS tidak disetel")
            }
            return String.format(Locale.US, "%.5f, %.5f", lat, lng)
        }

        fun inferDropOffLocation(address: UserAddress?): DropOffLocation {
            if (address == null) return DropOffLocation.SBH
            val lowerLabel = address.label.lowercase()
            val lowerAddress = address.fullAddress.lowercase()
            return when {
                lowerLabel.contains("sbh") || lowerAddress.contains("sbh") -> DropOffLocation.SBH
                lowerLabel.contains("nbh") || lowerAddress.contains("nbh") -> DropOffLocation.NBH
                lowerLabel.contains("elvis") || lowerAddress.contains("elvis") -> DropOffLocation.ELVIS
                lowerLabel.contains("monroe") || lowerAddress.contains("monroe") -> DropOffLocation.MONROE
                else -> DropOffLocation.CUSTOM
            }
        }

        fun fromFirestoreMap(data: Map<String, Any>?): UserAddress? {
            if (data == null) return null
            val id = data["id"] as? String ?: ""
            if (id.isBlank()) return null
            val isPrim = (data["isPrimary"] as? Boolean) ?: (data["isDefault"] as? Boolean) ?: false
            return UserAddress(
                id = id,
                userId = data["userId"] as? String ?: "",
                label = data["label"] as? String ?: "Rumah",
                recipientName = data["recipientName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String ?: "",
                fullAddress = data["fullAddress"] as? String ?: "",
                landmark = data["landmark"] as? String ?: "",
                latitude = (data["latitude"] as? Number)?.toDouble(),
                longitude = (data["longitude"] as? Number)?.toDouble(),
                isPrimary = isPrim
            )
        }
    }
}

@Immutable
data class DeliveryAddressSnapshot(
    val addressId: String = "",
    val label: String = "",
    val recipientName: String = "",
    val phoneNumber: String = "",
    val fullAddress: String = "",
    val landmark: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
) {
    fun formatCoordinates(): String? {
        if (latitude == null || longitude == null) return null
        return String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    }

    fun toFirestoreMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "addressId" to addressId,
            "label" to label,
            "recipientName" to recipientName,
            "phoneNumber" to phoneNumber,
            "fullAddress" to fullAddress,
            "landmark" to landmark
        )
        if (latitude != null) map["latitude"] = latitude
        if (longitude != null) map["longitude"] = longitude
        return map
    }

    companion object {
        fun fromFirestoreMap(data: Map<String, Any>?): DeliveryAddressSnapshot? {
            if (data == null) return null
            val label = data["label"] as? String ?: ""
            val full = data["fullAddress"] as? String ?: ""
            if (label.isBlank() && full.isBlank()) return null
            return DeliveryAddressSnapshot(
                addressId = data["addressId"] as? String ?: "",
                label = label,
                recipientName = data["recipientName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String ?: "",
                fullAddress = full,
                landmark = data["landmark"] as? String ?: "",
                latitude = (data["latitude"] as? Number)?.toDouble(),
                longitude = (data["longitude"] as? Number)?.toDouble()
            )
        }
    }
}
