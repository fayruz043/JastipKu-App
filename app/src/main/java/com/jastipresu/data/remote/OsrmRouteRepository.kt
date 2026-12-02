package com.jastipresu.data.remote

import com.jastipresu.domain.route.ComputedDeliveryRoute
import com.jastipresu.domain.route.ConfirmedDeliveryStop
import com.jastipresu.domain.route.DeliveryRoutePlanner
import com.jastipresu.domain.route.PolylineSource
import com.jastipresu.domain.route.RouteCalculationSource
import com.jastipresu.domain.route.RouteCoordinate
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

interface DeliveryRouteEngine {
    suspend fun computeOptimizedRoute(
        tripId: String,
        start: RouteCoordinate,
        stops: List<ConfirmedDeliveryStop>,
        forceRefresh: Boolean = false,
    ): ComputedDeliveryRoute

    suspend fun computeRouteForOrderedStops(
        tripId: String,
        start: RouteCoordinate,
        orderedStops: List<ConfirmedDeliveryStop>,
        optimalOrderIds: List<String>,
        isManualOrder: Boolean,
        forceRefresh: Boolean = false,
    ): ComputedDeliveryRoute
}

@JsonClass(generateAdapter = false)
internal data class OsrmTableResponse(
    val code: String? = null,
    val message: String? = null,
    val durations: List<List<Double?>>? = null,
    val distances: List<List<Double?>>? = null,
)

@JsonClass(generateAdapter = false)
internal data class OsrmRouteResponse(
    val code: String? = null,
    val message: String? = null,
    val routes: List<OsrmRouteDto>? = null,
)

@JsonClass(generateAdapter = false)
internal data class OsrmRouteDto(
    val distance: Double? = null,
    val duration: Double? = null,
    val geometry: OsrmGeometryDto? = null,
    val legs: List<OsrmLegDto>? = null,
)

@JsonClass(generateAdapter = false)
internal data class OsrmGeometryDto(
    val type: String? = null,
    val coordinates: List<List<Double>>? = null,
)

@JsonClass(generateAdapter = false)
internal data class OsrmLegDto(
    val distance: Double? = null,
    val duration: Double? = null,
)

class OsrmDeliveryRouteEngine(
    private val baseUrl: String = DEFAULT_OSRM_BASE_URL,
    private val httpGet: suspend (url: String) -> String = defaultOkHttpGet(),
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
) : DeliveryRouteEngine {

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    private val tableAdapter = moshi.adapter(OsrmTableResponse::class.java)
    private val routeAdapter = moshi.adapter(OsrmRouteResponse::class.java)

    private val routeCache = object : LinkedHashMap<String, ComputedDeliveryRoute>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ComputedDeliveryRoute>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

    override suspend fun computeOptimizedRoute(
        tripId: String,
        start: RouteCoordinate,
        stops: List<ConfirmedDeliveryStop>,
        forceRefresh: Boolean,
    ): ComputedDeliveryRoute {
        if (stops.isEmpty()) {
            return ComputedDeliveryRoute(
                tripId = tripId,
                startCoordinate = start,
                orderedStops = emptyList(),
                optimalOrderIds = emptyList(),
                polylinePoints = emptyList(),
                polylineSource = PolylineSource.STRAIGHT_LINE_FALLBACK,
                calculationSource = RouteCalculationSource.OFFLINE_DIRECT_FALLBACK,
                totalDistanceMeters = null,
                totalDirectDistanceMeters = 0.0,
                totalDurationSeconds = null,
                isManualOrder = false,
            )
        }

        val cacheKey = buildCacheKey("opt", tripId, start, stops)
        if (!forceRefresh) {
            synchronized(routeCache) {
                routeCache[cacheKey]?.takeIf {
                    System.currentTimeMillis() - it.computedAtEpochMs <= cacheTtlMs
                }?.let { return it }
            }
        }

        if (stops.size > MAX_WAYPOINTS_PER_REQUEST) {
            return buildDirectFallbackRoute(
                tripId = tripId,
                start = start,
                stops = DeliveryRoutePlanner.orderByNearestDirectDistance(start, stops),
                optimalOrderIds = stops.map { it.orderId },
                isManualOrder = false,
                fallbackReason = "Melebihi batas waypoint OSRM publik ($MAX_WAYPOINTS_PER_REQUEST titik).",
            )
        }

        return try {
            val orderedStops = if (stops.size == 1) {
                stops
            } else {
                val allPoints = listOf(start) + stops.map { it.coordinate }
                val coordsParam = formatCoords(allPoints)
                val tableUrl = "$baseUrl/table/v1/driving/$coordsParam?annotations=duration,distance"
                val tableJson = httpGet(tableUrl)
                val tableResponse = tableAdapter.fromJson(tableJson)
                    ?: throw IOException("Empty OSRM table response")
                if (!tableResponse.code.equals("Ok", ignoreCase = true)) {
                    throw IOException(tableResponse.message ?: "OSRM table status: ${tableResponse.code}")
                }
                val durations = tableResponse.durations
                    ?: throw IOException("Missing OSRM duration matrix")
                val expectedDim = allPoints.size
                if (durations.size != expectedDim || durations.any { it.size != expectedDim }) {
                    throw IOException("OSRM matrix dimension mismatch")
                }

                val optimalIndices = DeliveryRoutePlanner.optimizeOpenTripSequence(
                    stopsCount = stops.size,
                    durationMatrixSeconds = durations,
                    distanceMatrixMeters = tableResponse.distances,
                )
                optimalIndices.map { stops[it] }
            }

            val optimalIds = orderedStops.map { it.orderId }
            val result = fetchRouteAndAttachLegs(
                tripId = tripId,
                start = start,
                orderedStops = orderedStops,
                optimalOrderIds = optimalIds,
                isManualOrder = false,
            )
            synchronized(routeCache) {
                routeCache[cacheKey] = result
            }
            result
        } catch (t: Throwable) {
            val fallbackOrdered = DeliveryRoutePlanner.orderByNearestDirectDistance(start, stops)
            buildDirectFallbackRoute(
                tripId = tripId,
                start = start,
                stops = fallbackOrdered,
                optimalOrderIds = fallbackOrdered.map { it.orderId },
                isManualOrder = false,
                fallbackReason = t.message ?: "OSRM tidak dapat dijangkau",
            )
        }
    }

    override suspend fun computeRouteForOrderedStops(
        tripId: String,
        start: RouteCoordinate,
        orderedStops: List<ConfirmedDeliveryStop>,
        optimalOrderIds: List<String>,
        isManualOrder: Boolean,
        forceRefresh: Boolean,
    ): ComputedDeliveryRoute {
        if (orderedStops.isEmpty()) {
            return computeOptimizedRoute(tripId, start, orderedStops, forceRefresh)
        }

        val cacheKey = buildCacheKey(if (isManualOrder) "man" else "ord", tripId, start, orderedStops)
        if (!forceRefresh) {
            synchronized(routeCache) {
                routeCache[cacheKey]?.takeIf {
                    System.currentTimeMillis() - it.computedAtEpochMs <= cacheTtlMs
                }?.let { return it }
            }
        }

        return try {
            val result = fetchRouteAndAttachLegs(
                tripId = tripId,
                start = start,
                orderedStops = orderedStops,
                optimalOrderIds = optimalOrderIds,
                isManualOrder = isManualOrder,
            )
            synchronized(routeCache) {
                routeCache[cacheKey] = result
            }
            result
        } catch (t: Throwable) {
            buildDirectFallbackRoute(
                tripId = tripId,
                start = start,
                stops = orderedStops,
                optimalOrderIds = optimalOrderIds,
                isManualOrder = isManualOrder,
                fallbackReason = t.message ?: "OSRM tidak dapat dijangkau",
            )
        }
    }

    private suspend fun fetchRouteAndAttachLegs(
        tripId: String,
        start: RouteCoordinate,
        orderedStops: List<ConfirmedDeliveryStop>,
        optimalOrderIds: List<String>,
        isManualOrder: Boolean,
    ): ComputedDeliveryRoute {
        val waypoints = listOf(start) + orderedStops.map { it.coordinate }
        val coordsParam = formatCoords(waypoints)
        val routeUrl = "$baseUrl/route/v1/driving/$coordsParam?overview=full&geometries=geojson&steps=false"
        val routeJson = httpGet(routeUrl)
        val parsed = routeAdapter.fromJson(routeJson)
            ?: throw IOException("Empty OSRM route response")
        if (!parsed.code.equals("Ok", ignoreCase = true)) {
            throw IOException(parsed.message ?: "OSRM route status: ${parsed.code}")
        }
        val firstRoute = parsed.routes?.firstOrNull()
            ?: throw IOException("OSRM returned 0 routes")

        val polyline = firstRoute.geometry?.coordinates
            ?.mapNotNull { pair ->
                if (pair.size >= 2) {
                    val coord = RouteCoordinate(latitude = pair[1], longitude = pair[0])
                    coord.takeIf { it.isValid() }
                } else {
                    null
                }
            }
            .orEmpty()
        if (polyline.size < 2) {
            throw IOException("OSRM route geometry missing")
        }

        val legs = firstRoute.legs.orEmpty()
        var previousCoord = start
        val annotatedStops = orderedStops.mapIndexed { idx, stop ->
            val leg = legs.getOrNull(idx)
            val directMeters = DeliveryRoutePlanner.haversineMeters(previousCoord, stop.coordinate)
            previousCoord = stop.coordinate
            stop.copy(
                legDistanceMeters = leg?.distance,
                legDurationSeconds = leg?.duration,
                directDistanceFromPreviousMeters = directMeters,
            )
        }

        val totalDistance = firstRoute.distance ?: annotatedStops.mapNotNull { it.legDistanceMeters }.takeIf { it.size == annotatedStops.size }?.sum()
        val totalDuration = firstRoute.duration ?: annotatedStops.mapNotNull { it.legDurationSeconds }.takeIf { it.size == annotatedStops.size }?.sum()
        val totalDirect = DeliveryRoutePlanner.computeDirectRouteDistanceMeters(start, annotatedStops)

        return ComputedDeliveryRoute(
            tripId = tripId,
            startCoordinate = start,
            orderedStops = annotatedStops,
            optimalOrderIds = optimalOrderIds,
            polylinePoints = polyline,
            polylineSource = PolylineSource.OSRM_ROAD_GEOMETRY,
            calculationSource = RouteCalculationSource.OSRM_ROAD,
            totalDistanceMeters = totalDistance,
            totalDirectDistanceMeters = totalDirect,
            totalDurationSeconds = totalDuration,
            isManualOrder = isManualOrder,
            fallbackReason = null,
        )
    }

    private fun buildDirectFallbackRoute(
        tripId: String,
        start: RouteCoordinate,
        stops: List<ConfirmedDeliveryStop>,
        optimalOrderIds: List<String>,
        isManualOrder: Boolean,
        fallbackReason: String,
    ): ComputedDeliveryRoute {
        var previous = start
        val fallbackStops = stops.map { stop ->
            val direct = DeliveryRoutePlanner.haversineMeters(previous, stop.coordinate)
            previous = stop.coordinate
            stop.copy(
                legDistanceMeters = null,
                legDurationSeconds = null,
                directDistanceFromPreviousMeters = direct,
            )
        }
        val totalDirect = DeliveryRoutePlanner.computeDirectRouteDistanceMeters(start, fallbackStops)
        return ComputedDeliveryRoute(
            tripId = tripId,
            startCoordinate = start,
            orderedStops = fallbackStops,
            optimalOrderIds = optimalOrderIds,
            polylinePoints = listOf(start) + fallbackStops.map { it.coordinate },
            polylineSource = PolylineSource.STRAIGHT_LINE_FALLBACK,
            calculationSource = RouteCalculationSource.OFFLINE_DIRECT_FALLBACK,
            totalDistanceMeters = null,
            totalDirectDistanceMeters = totalDirect,
            totalDurationSeconds = null,
            isManualOrder = isManualOrder,
            fallbackReason = fallbackReason,
        )
    }

    private fun formatCoords(points: List<RouteCoordinate>): String {
        return points.joinToString(";") { point ->
            String.format(Locale.US, "%.6f,%.6f", point.longitude, point.latitude)
        }
    }

    private fun buildCacheKey(
        mode: String,
        tripId: String,
        start: RouteCoordinate,
        stops: List<ConfirmedDeliveryStop>,
    ): String {
        val startKey = String.format(Locale.US, "%.4f,%.4f", start.latitude, start.longitude)
        val stopsKey = stops.joinToString("|") {
            "${it.orderId}:${String.format(Locale.US, "%.5f,%.5f", it.coordinate.latitude, it.coordinate.longitude)}"
        }
        return "$mode::$tripId::$startKey::$stopsKey"
    }

    companion object {
        const val DEFAULT_OSRM_BASE_URL = "https://router.project-osrm.org"
        private const val DEFAULT_CACHE_TTL_MS = 60_000L
        private const val MAX_CACHE_ENTRIES = 20
        private const val MAX_WAYPOINTS_PER_REQUEST = 25

        private fun defaultOkHttpGet(): suspend (url: String) -> String {
            val client = OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .writeTimeout(6, TimeUnit.SECONDS)
                .build()

            return { url ->
                withContext(Dispatchers.IO) {
                    val request = Request.Builder()
                        .url(url)
                        .header("User-Agent", "JastipKu-Android/1.0 (OpenStreetMap OSRM Route Planner)")
                        .header("Accept", "application/json")
                        .get()
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IOException("HTTP ${response.code} from OSRM")
                        }
                        response.body?.string() ?: throw IOException("Empty OSRM response body")
                    }
                }
            }
        }
    }
}
