package com.jastipresu.viewmodel

import androidx.compose.runtime.Immutable
import com.jastipresu.domain.route.ComputedDeliveryRoute
import com.jastipresu.domain.route.ConfirmedDeliveryStop
import com.jastipresu.domain.route.DeliveryRouteAccessDenialReason
import com.jastipresu.domain.route.RouteCoordinate
import com.jastipresu.domain.route.UnconfirmedDeliveryStop

@Immutable
data class DeliveryRouteUiState(
    val tripId: String = "",
    val destinationName: String = "",
    val isAuthorized: Boolean = false,
    val denialReason: DeliveryRouteAccessDenialReason? = null,
    val startCoordinate: RouteCoordinate? = null,
    val startAccuracyMeters: Double? = null,
    val isAcquiringGps: Boolean = false,
    val gpsStatusNote: String? = null,
    val isCalculatingRoute: Boolean = false,
    val confirmedStops: List<ConfirmedDeliveryStop> = emptyList(),
    val unconfirmedStops: List<UnconfirmedDeliveryStop> = emptyList(),
    val nonReadyActiveCount: Int = 0,
    val otherTripSkippedCount: Int = 0,
    val computedRoute: ComputedDeliveryRoute? = null,
    val manualOrderIds: List<String>? = null,
)
