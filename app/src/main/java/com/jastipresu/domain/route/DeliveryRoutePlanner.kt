package com.jastipresu.domain.route

import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.UserMode
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object DeliveryRoutePlanner {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val UNREACHABLE_COST = 1e15

    fun partitionTripDeliveryOrders(
        orders: List<JastipOrder>,
        selectedTripId: String,
        currentUserId: String,
        currentUserMode: UserMode,
    ): TripDeliveryPartitionResult {
        if (currentUserMode != UserMode.JASTIPER) {
            return TripDeliveryPartitionResult(
                isAuthorized = false,
                denialReason = DeliveryRouteAccessDenialReason.NOT_JASTIPER_MODE,
                tripId = selectedTripId,
            )
        }
        if (currentUserId.isBlank()) {
            return TripDeliveryPartitionResult(
                isAuthorized = false,
                denialReason = DeliveryRouteAccessDenialReason.UNAUTHENTICATED_USER,
                tripId = selectedTripId,
            )
        }
        if (selectedTripId.isBlank()) {
            return TripDeliveryPartitionResult(
                isAuthorized = false,
                denialReason = DeliveryRouteAccessDenialReason.MISSING_TRIP_SELECTION,
                tripId = selectedTripId,
            )
        }

        val confirmed = mutableListOf<ConfirmedDeliveryStop>()
        val unconfirmed = mutableListOf<UnconfirmedDeliveryStop>()
        var nonReadyActiveCount = 0
        var otherTripSkippedCount = 0
        var destinationName = ""

        for (order in orders) {
            // Strict ownership check: never read or expose orders belonging to another Jastiper or Buyer.
            if (order.jastiperId != currentUserId) continue

            // Strict trip isolation: never mix orders across different trips.
            if (order.tripId != selectedTripId) {
                if (!order.effectiveIsArchived && !order.status.isTerminal) {
                    otherTripSkippedCount++
                }
                continue
            }

            if (destinationName.isBlank() && order.destinationName.isNotBlank()) {
                destinationName = order.destinationName
            }

            // Never include archived/cancelled/rejected/handed-over orders or leak their addresses.
            if (order.effectiveIsArchived || !order.canJastiperViewSensitiveAddress() || order.handoverConfirmedByJastiper) {
                continue
            }

            if (order.status != OrderStatus.READY) {
                if (!order.status.isTerminal) {
                    nonReadyActiveCount++
                }
                continue
            }

            val audit = auditOrderCoordinates(order)
            if (audit.coordinate != null && audit.status == CoordinateAuditStatus.CONFIRMED_SNAPSHOT) {
                val snap = order.deliveryAddress
                confirmed.add(
                    ConfirmedDeliveryStop(
                        orderId = order.id,
                        tripId = order.tripId,
                        buyerId = order.buyerId,
                        buyerName = order.buyerName,
                        buyerPhotoUrl = order.buyerPhotoUrl,
                        itemName = order.itemName,
                        quantity = order.quantity,
                        addressLabel = snap?.label?.ifBlank { order.effectiveDeliveryTitle } ?: order.effectiveDeliveryTitle,
                        recipientName = snap?.recipientName?.ifBlank { order.buyerName } ?: order.buyerName,
                        fullAddress = snap?.fullAddress?.ifBlank { order.effectiveDeliveryFullAddress } ?: order.effectiveDeliveryFullAddress,
                        landmark = snap?.landmark ?: order.shippingLandmark,
                        coordinate = audit.coordinate,
                        auditStatus = audit.status,
                    )
                )
            } else {
                unconfirmed.add(
                    UnconfirmedDeliveryStop(
                        orderId = order.id,
                        tripId = order.tripId,
                        buyerId = order.buyerId,
                        buyerName = order.buyerName,
                        buyerPhotoUrl = order.buyerPhotoUrl,
                        itemName = order.itemName,
                        quantity = order.quantity,
                        addressLabel = order.effectiveDeliveryTitle,
                        fullAddress = order.effectiveDeliveryFullAddress,
                        auditStatus = audit.status,
                    )
                )
            }
        }

        return TripDeliveryPartitionResult(
            isAuthorized = true,
            tripId = selectedTripId,
            destinationName = destinationName,
            confirmedStops = confirmed,
            unconfirmedStops = unconfirmed,
            nonReadyActiveCount = nonReadyActiveCount,
            otherTripSkippedCount = otherTripSkippedCount,
        )
    }

    data class CoordinateAuditResult(
        val status: CoordinateAuditStatus,
        val coordinate: RouteCoordinate?,
    )

    fun auditOrderCoordinates(order: JastipOrder): CoordinateAuditResult {
        val snapshot = order.deliveryAddress
            ?: return CoordinateAuditResult(
                status = CoordinateAuditStatus.MISSING_DELIVERY_SNAPSHOT,
                coordinate = null,
            )

        val lat = snapshot.latitude
        val lng = snapshot.longitude
        if (lat == null || lng == null) {
            return CoordinateAuditResult(
                status = CoordinateAuditStatus.MISSING_COORDINATES,
                coordinate = null,
            )
        }

        val coord = RouteCoordinate(latitude = lat, longitude = lng)
        if (!coord.isValid()) {
            return CoordinateAuditResult(
                status = CoordinateAuditStatus.INVALID_COORDINATES,
                coordinate = null,
            )
        }

        return CoordinateAuditResult(
            status = CoordinateAuditStatus.CONFIRMED_SNAPSHOT,
            coordinate = coord,
        )
    }

    /**
     * Optimizes an OPEN trip starting at matrix index 0 (Jastiper's current GPS position)
     * across stop matrix indices 1..N, WITHOUT returning to start.
     *
     * Returns 0-based stop indices [0 until stopsCount] in recommended delivery order.
     */
    fun optimizeOpenTripSequence(
        stopsCount: Int,
        durationMatrixSeconds: List<List<Double?>>,
        distanceMatrixMeters: List<List<Double?>>? = null,
    ): List<Int> {
        if (stopsCount <= 0) return emptyList()
        if (stopsCount == 1) return listOf(0)

        fun edgeCost(fromNode: Int, toNode: Int): Double {
            val dur = durationMatrixSeconds.getOrNull(fromNode)?.getOrNull(toNode)
            val dist = distanceMatrixMeters?.getOrNull(fromNode)?.getOrNull(toNode)
            return when {
                dur != null && dur.isFinite() && dur >= 0.0 -> {
                    val distTieBreaker = if (dist != null && dist.isFinite() && dist >= 0.0) dist * 1e-4 else 0.0
                    dur + distTieBreaker
                }
                dist != null && dist.isFinite() && dist >= 0.0 -> dist
                else -> UNREACHABLE_COST
            }
        }

        return if (stopsCount <= 10) {
            solveHeldKarpOpenPath(stopsCount, ::edgeCost)
        } else {
            solveNearestNeighborAndTwoOptOpenPath(stopsCount, ::edgeCost)
        }
    }

    private fun solveHeldKarpOpenPath(
        n: Int,
        edgeCost: (fromNode: Int, toNode: Int) -> Double,
    ): List<Int> {
        val totalMasks = 1 shl n
        val dp = Array(totalMasks) { DoubleArray(n) { Double.POSITIVE_INFINITY } }
        val parent = Array(totalMasks) { IntArray(n) { -1 } }

        for (i in 0 until n) {
            val mask = 1 shl i
            dp[mask][i] = edgeCost(0, i + 1)
        }

        for (mask in 1 until totalMasks) {
            for (last in 0 until n) {
                if ((mask and (1 shl last)) == 0) continue
                val currentCost = dp[mask][last]
                if (!currentCost.isFinite()) continue

                for (next in 0 until n) {
                    if ((mask and (1 shl next)) != 0) continue
                    val nextMask = mask or (1 shl next)
                    val candidate = currentCost + edgeCost(last + 1, next + 1)
                    if (candidate < dp[nextMask][next]) {
                        dp[nextMask][next] = candidate
                        parent[nextMask][next] = last
                    }
                }
            }
        }

        val fullMask = totalMasks - 1
        var bestEnd = 0
        var bestCost = Double.POSITIVE_INFINITY
        for (i in 0 until n) {
            if (dp[fullMask][i] < bestCost) {
                bestCost = dp[fullMask][i]
                bestEnd = i
            }
        }

        val reversed = mutableListOf<Int>()
        var mask = fullMask
        var curr = bestEnd
        while (curr != -1) {
            reversed.add(curr)
            val prev = parent[mask][curr]
            mask = mask xor (1 shl curr)
            curr = prev
        }
        return reversed.asReversed()
    }

    private fun solveNearestNeighborAndTwoOptOpenPath(
        n: Int,
        edgeCost: (fromNode: Int, toNode: Int) -> Double,
    ): List<Int> {
        val visited = BooleanArray(n)
        val route = IntArray(n)
        var currentMatrixNode = 0

        for (step in 0 until n) {
            var bestStop = -1
            var bestCost = Double.POSITIVE_INFINITY
            for (cand in 0 until n) {
                if (visited[cand]) continue
                val cost = edgeCost(currentMatrixNode, cand + 1)
                if (cost < bestCost) {
                    bestCost = cost
                    bestStop = cand
                }
            }
            if (bestStop == -1) {
                bestStop = (0 until n).first { !visited[it] }
            }
            visited[bestStop] = true
            route[step] = bestStop
            currentMatrixNode = bestStop + 1
        }

        fun openPathCost(order: IntArray): Double {
            var total = edgeCost(0, order[0] + 1)
            for (idx in 0 until order.size - 1) {
                total += edgeCost(order[idx] + 1, order[idx + 1] + 1)
            }
            return total
        }

        var improved = true
        var bestTotal = openPathCost(route)
        while (improved) {
            improved = false
            for (i in 0 until n - 1) {
                for (j in i + 1 until n) {
                    val candidate = route.copyOf()
                    var left = i
                    var right = j
                    while (left < right) {
                        val tmp = candidate[left]
                        candidate[left] = candidate[right]
                        candidate[right] = tmp
                        left++
                        right--
                    }
                    val candCost = openPathCost(candidate)
                    if (candCost + 1e-6 < bestTotal) {
                        candidate.copyInto(route)
                        bestTotal = candCost
                        improved = true
                    }
                }
            }
        }
        return route.toList()
    }

    fun orderByNearestDirectDistance(
        start: RouteCoordinate,
        stops: List<ConfirmedDeliveryStop>,
    ): List<ConfirmedDeliveryStop> {
        if (stops.size <= 1) {
            return stops.map { stop ->
                stop.copy(
                    legDistanceMeters = null,
                    legDurationSeconds = null,
                    directDistanceFromPreviousMeters = haversineMeters(start, stop.coordinate),
                )
            }
        }

        val remaining = stops.toMutableList()
        val ordered = mutableListOf<ConfirmedDeliveryStop>()
        var cursor = start

        while (remaining.isNotEmpty()) {
            val nextIdx = remaining.indices.minByOrNull { idx ->
                haversineMeters(cursor, remaining[idx].coordinate)
            } ?: 0
            val chosen = remaining.removeAt(nextIdx)
            val legDirect = haversineMeters(cursor, chosen.coordinate)
            ordered.add(
                chosen.copy(
                    legDistanceMeters = null,
                    legDurationSeconds = null,
                    directDistanceFromPreviousMeters = legDirect,
                )
            )
            cursor = chosen.coordinate
        }
        return ordered
    }

    fun computeDirectRouteDistanceMeters(
        start: RouteCoordinate,
        orderedStops: List<ConfirmedDeliveryStop>,
    ): Double {
        if (orderedStops.isEmpty()) return 0.0
        var total = 0.0
        var prev = start
        for (stop in orderedStops) {
            total += haversineMeters(prev, stop.coordinate)
            prev = stop.coordinate
        }
        return total
    }

    fun haversineMeters(a: RouteCoordinate, b: RouteCoordinate): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
}
