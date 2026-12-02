package com.jastipresu.domain.route

import androidx.compose.runtime.Immutable
import kotlin.math.abs

@Immutable
data class RouteCoordinate(
    val latitude: Double,
    val longitude: Double,
) {
    fun isValid(): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
        if (abs(latitude) < 1e-6 && abs(longitude) < 1e-6) return false
        return true
    }
}

enum class CoordinateAuditStatus {
    CONFIRMED_SNAPSHOT,
    MISSING_DELIVERY_SNAPSHOT,
    MISSING_COORDINATES,
    INVALID_COORDINATES,
}

enum class RouteCalculationSource {
    OSRM_ROAD,
    OFFLINE_DIRECT_FALLBACK,
}

enum class PolylineSource {
    OSRM_ROAD_GEOMETRY,
    STRAIGHT_LINE_FALLBACK,
}

enum class DeliveryRouteAccessDenialReason {
    NOT_JASTIPER_MODE,
    UNAUTHENTICATED_USER,
    MISSING_TRIP_SELECTION,
}

@Immutable
data class ConfirmedDeliveryStop(
    val orderId: String,
    val tripId: String,
    val buyerId: String,
    val buyerName: String,
    val buyerPhotoUrl: String? = null,
    val itemName: String,
    val quantity: Int,
    val addressLabel: String,
    val recipientName: String,
    val fullAddress: String,
    val landmark: String,
    val coordinate: RouteCoordinate,
    val auditStatus: CoordinateAuditStatus = CoordinateAuditStatus.CONFIRMED_SNAPSHOT,
    val legDistanceMeters: Double? = null,
    val legDurationSeconds: Double? = null,
    val directDistanceFromPreviousMeters: Double? = null,
)

@Immutable
data class UnconfirmedDeliveryStop(
    val orderId: String,
    val tripId: String,
    val buyerId: String,
    val buyerName: String,
    val buyerPhotoUrl: String? = null,
    val itemName: String,
    val quantity: Int,
    val addressLabel: String,
    val fullAddress: String,
    val auditStatus: CoordinateAuditStatus,
)

@Immutable
data class TripDeliveryPartitionResult(
    val isAuthorized: Boolean,
    val denialReason: DeliveryRouteAccessDenialReason? = null,
    val tripId: String = "",
    val destinationName: String = "",
    val confirmedStops: List<ConfirmedDeliveryStop> = emptyList(),
    val unconfirmedStops: List<UnconfirmedDeliveryStop> = emptyList(),
    val nonReadyActiveCount: Int = 0,
    val otherTripSkippedCount: Int = 0,
)

@Immutable
data class ComputedDeliveryRoute(
    val tripId: String,
    val startCoordinate: RouteCoordinate,
    val orderedStops: List<ConfirmedDeliveryStop>,
    val optimalOrderIds: List<String>,
    val polylinePoints: List<RouteCoordinate>,
    val polylineSource: PolylineSource,
    val calculationSource: RouteCalculationSource,
    val totalDistanceMeters: Double?,
    val totalDirectDistanceMeters: Double,
    val totalDurationSeconds: Double?,
    val isManualOrder: Boolean = false,
    val fallbackReason: String? = null,
    val computedAtEpochMs: Long = System.currentTimeMillis(),
)
