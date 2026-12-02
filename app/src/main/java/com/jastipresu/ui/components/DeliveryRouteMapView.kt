package com.jastipresu.ui.components

import android.graphics.PointF
import android.graphics.RectF
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.domain.route.ComputedDeliveryRoute
import com.jastipresu.domain.route.ConfirmedDeliveryStop
import com.jastipresu.domain.route.PolylineSource
import com.jastipresu.domain.route.RouteCoordinate
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassBorderLight
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextPrimaryLight
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LiquidTextSecondaryLight
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUEmerald
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.hypot

@Composable
fun DeliveryRouteMapView(
    startCoordinate: RouteCoordinate,
    orderedStops: List<ConfirmedDeliveryStop>,
    computedRoute: ComputedDeliveryRoute?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isSystemInDarkTheme()

    var mapLibreMapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var isMapLoaded by remember { mutableStateOf(false) }
    var mapLoadError by remember { mutableStateOf<String?>(null) }
    var isMapDisposed by remember { mutableStateOf(false) }
    var selectedStopPopup by remember { mutableStateOf<Pair<String, String>?>(null) }

    val latestStops by rememberUpdatedState(orderedStops)
    val startMarkerLabel = stringResource(R.string.route_start_marker_label)

    var mapView by remember { mutableStateOf<MapView?>(null) }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        runCatching {
            MapLibre.getInstance(context.applicationContext)
            val options = MapLibreMapOptions.createFromAttributes(context)
                .textureMode(true)
            MapView(context, options).apply {
                onCreate(null)
            }
        }.onSuccess { created ->
            mapView = created
        }.onFailure { err ->
            mapLoadError = err.localizedMessage ?: AppLocaleManager.getString(
                R.string.radar_map_unavailable,
                "Peta tidak tersedia di lingkungan ini"
            )
        }
    }

    val lifecycleTracker = remember(mapView) {
        object {
            var isStarted = false
            var isResumed = false
            var isDestroyed = false

            fun startIfNeeded(view: MapView) {
                if (isDestroyed || isStarted) return
                isStarted = true
                runCatching { view.onStart() }
            }

            fun resumeIfNeeded(view: MapView) {
                if (isDestroyed) return
                startIfNeeded(view)
                if (!isResumed) {
                    isResumed = true
                    runCatching { view.onResume() }
                }
            }

            fun pauseIfNeeded(view: MapView) {
                if (isDestroyed || !isResumed) return
                isResumed = false
                runCatching { mapLibreMapInstance?.cancelTransitions() }
                runCatching { view.onPause() }
            }

            fun stopIfNeeded(view: MapView) {
                if (isDestroyed) return
                pauseIfNeeded(view)
                if (isStarted) {
                    isStarted = false
                    runCatching { view.onStop() }
                }
            }

            fun destroyIfNeeded(view: MapView) {
                if (isDestroyed) return
                stopIfNeeded(view)
                isDestroyed = true
                isMapDisposed = true
                loadedStyle = null
                mapLibreMapInstance = null
                runCatching { view.onDestroy() }
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val currentMapView = mapView ?: return@DisposableEffect onDispose { }

        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                val state = lifecycleOwner.lifecycle.currentState
                if (state.isAtLeast(Lifecycle.State.STARTED)) {
                    lifecycleTracker.startIfNeeded(currentMapView)
                }
                if (state.isAtLeast(Lifecycle.State.RESUMED)) {
                    lifecycleTracker.resumeIfNeeded(currentMapView)
                }
            }

            override fun onViewDetachedFromWindow(v: View) {
                lifecycleTracker.stopIfNeeded(currentMapView)
            }
        }
        currentMapView.addOnAttachStateChangeListener(attachListener)
        if (currentMapView.isAttachedToWindow) {
            attachListener.onViewAttachedToWindow(currentMapView)
        }

        val observer = LifecycleEventObserver { _, event ->
            if (lifecycleTracker.isDestroyed) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_START -> if (currentMapView.isAttachedToWindow) lifecycleTracker.startIfNeeded(currentMapView)
                Lifecycle.Event.ON_RESUME -> if (currentMapView.isAttachedToWindow) lifecycleTracker.resumeIfNeeded(currentMapView)
                Lifecycle.Event.ON_PAUSE -> lifecycleTracker.pauseIfNeeded(currentMapView)
                Lifecycle.Event.ON_STOP -> lifecycleTracker.stopIfNeeded(currentMapView)
                Lifecycle.Event.ON_DESTROY -> lifecycleTracker.destroyIfNeeded(currentMapView)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentMapView.removeOnAttachStateChangeListener(attachListener)
            if (currentMapView.isAttachedToWindow) {
                lifecycleTracker.stopIfNeeded(currentMapView)
            } else {
                lifecycleTracker.destroyIfNeeded(currentMapView)
            }
        }
    }

    // Update GeoJson sources + fit bounds whenever route changes
    LaunchedEffect(startCoordinate, orderedStops, computedRoute, loadedStyle, mapLibreMapInstance) {
        if (isMapDisposed) return@LaunchedEffect
        val style = loadedStyle ?: return@LaunchedEffect
        ensureRouteMapLayers(style)

        val linePoints = computedRoute?.polylinePoints?.takeIf { it.size >= 2 }
            ?: (listOf(startCoordinate) + orderedStops.map { it.coordinate })
        val isRoadGeometry = computedRoute?.polylineSource == PolylineSource.OSRM_ROAD_GEOMETRY

        val roadSource = style.getSourceAs<GeoJsonSource>(ROUTE_ROAD_SOURCE_ID)
        val fallbackSource = style.getSourceAs<GeoJsonSource>(ROUTE_FALLBACK_SOURCE_ID)

        if (linePoints.size >= 2) {
            val lineString = LineString.fromLngLats(linePoints.map { Point.fromLngLat(it.longitude, it.latitude) })
            val collection = FeatureCollection.fromFeature(Feature.fromGeometry(lineString))
            if (isRoadGeometry) {
                roadSource?.setGeoJson(collection)
                fallbackSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
            } else {
                roadSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
                fallbackSource?.setGeoJson(collection)
            }
        } else {
            roadSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
            fallbackSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        }

        val startSource = style.getSourceAs<GeoJsonSource>(ROUTE_START_SOURCE_ID)
        val startFeature = Feature.fromGeometry(
            Point.fromLngLat(startCoordinate.longitude, startCoordinate.latitude)
        ).apply {
            addStringProperty(PROP_START_LABEL, startMarkerLabel)
        }
        startSource?.setGeoJson(FeatureCollection.fromFeature(startFeature))

        val stopsSource = style.getSourceAs<GeoJsonSource>(ROUTE_STOPS_SOURCE_ID)
        val stopFeatures = orderedStops.mapIndexed { index, stop ->
            Feature.fromGeometry(Point.fromLngLat(stop.coordinate.longitude, stop.coordinate.latitude)).apply {
                addStringProperty(PROP_STOP_ORDER_ID, stop.orderId)
                addStringProperty(PROP_STOP_SEQ, "${index + 1}")
                addStringProperty(PROP_STOP_BUYER, stop.buyerName)
                addStringProperty(PROP_STOP_ADDRESS_TITLE, stop.addressLabel)
            }
        }
        stopsSource?.setGeoJson(FeatureCollection.fromFeatures(stopFeatures))

        mapLibreMapInstance?.let { map ->
            fitCameraToRoute(map, startCoordinate, orderedStops, computedRoute?.polylinePoints.orEmpty())
        }
    }

    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val glassBorder = if (isDark) LiquidGlassBorder else LiquidGlassBorderLight

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .border(BorderStroke(1.dp, glassBorder), RoundedCornerShape(20.dp))
            .testTag("delivery_route_map_container")
    ) {
        val activeMapView = mapView
        if (activeMapView != null) {
            AndroidView(
                factory = {
                    attachSafeSurfaceTeardownHook(activeMapView) {
                        lifecycleTracker.destroyIfNeeded(activeMapView)
                    }
                    activeMapView.apply {
                        getMapAsync { map ->
                            if (lifecycleTracker.isDestroyed) return@getMapAsync
                            mapLibreMapInstance = map
                            map.setStyle(
                                Style.Builder().fromUri(MapConstants.OPEN_FREE_MAP_LIBERTY_STYLE)
                            ) { style ->
                                if (lifecycleTracker.isDestroyed) return@setStyle
                                ensureRouteMapLayers(style)
                                loadedStyle = style
                                isMapLoaded = true
                                fitCameraToRoute(map, startCoordinate, latestStops, computedRoute?.polylinePoints.orEmpty())

                                map.addOnMapClickListener { clickLatLng ->
                                    val screenPt: PointF = map.projection.toScreenLocation(clickLatLng)
                                    val hitRect = RectF(
                                        screenPt.x - 42f,
                                        screenPt.y - 42f,
                                        screenPt.x + 42f,
                                        screenPt.y + 42f
                                    )
                                    val rendered = runCatching {
                                        map.queryRenderedFeatures(
                                            hitRect,
                                            ROUTE_STOPS_CIRCLE_LAYER_ID,
                                            ROUTE_STOPS_NUMBER_LAYER_ID
                                        )
                                    }.getOrDefault(emptyList())

                                    val tappedOrderId = rendered.firstOrNull()
                                        ?.getStringProperty(PROP_STOP_ORDER_ID)
                                        ?.takeIf { it.isNotBlank() }

                                    val stops = latestStops
                                    val matchIndex = if (tappedOrderId != null) {
                                        stops.indexOfFirst { it.orderId == tappedOrderId }
                                    } else {
                                        stops.indices.minByOrNull { idx ->
                                            val c = stops[idx].coordinate
                                            val pt = map.projection.toScreenLocation(LatLng(c.latitude, c.longitude))
                                            hypot((pt.x - screenPt.x).toDouble(), (pt.y - screenPt.y).toDouble())
                                        }?.takeIf { idx ->
                                            val c = stops[idx].coordinate
                                            val pt = map.projection.toScreenLocation(LatLng(c.latitude, c.longitude))
                                            hypot((pt.x - screenPt.x).toDouble(), (pt.y - screenPt.y).toDouble()) <= 64.0
                                        } ?: -1
                                    }

                                    if (matchIndex in stops.indices) {
                                        val stop = stops[matchIndex]
                                        selectedStopPopup = "#${matchIndex + 1} · ${stop.buyerName}" to
                                            "${stop.addressLabel} · ${stop.fullAddress}"
                                        map.animateCamera(
                                            CameraUpdateFactory.newCameraPosition(
                                                CameraPosition.Builder()
                                                    .target(LatLng(stop.coordinate.latitude, stop.coordinate.longitude))
                                                    .zoom(15.5)
                                                    .build()
                                            ),
                                            600
                                        )
                                        true
                                    } else {
                                        false
                                    }
                                }
                            }
                        }
                    }
                },
                onRelease = { view -> lifecycleTracker.destroyIfNeeded(view) },
                modifier = Modifier.fillMaxSize()
            )
        }

        AnimatedVisibility(
            visible = !isMapLoaded && mapLoadError == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color(0xCC0D131F) else Color(0xCCF0F4FA)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(color = PresUBlue, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                    Text(
                        text = stringResource(R.string.radar_loading_style),
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )
                }
            }
        }

        mapLoadError?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color(0xEE1E0B0B) else Color(0xEEFDF2F2))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, tint = Color.Red, modifier = Modifier.size(30.dp))
                    Text(stringResource(R.string.radar_load_failed), fontWeight = FontWeight.Bold, color = textPrimary)
                    Text(err, style = MaterialTheme.typography.bodySmall, color = textSecondary)
                }
            }
        }

        // Attribution
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Surface(
                color = if (isDark) Color(0xAA0D131F) else Color(0xAAFFFFFF),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.route_map_attribution),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = textSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        selectedStopPopup?.let { (title, snippet) ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Surface(
                    color = if (isDark) Color(0xEE132644) else Color(0xEEFFFFFF),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = PresUBlue, modifier = Modifier.size(18.dp))
                            Column {
                                Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = textPrimary)
                                Text(snippet, fontSize = 10.sp, color = textSecondary, maxLines = 2)
                            }
                        }
                        IconButton(onClick = { selectedStopPopup = null }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = textSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // Camera controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                color = if (isDark) Color(0xCC0D131F) else Color(0xCCFFFFFF),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, glassBorder)
            ) {
                IconButton(
                    onClick = {
                        mapLibreMapInstance?.let {
                            fitCameraToRoute(it, startCoordinate, latestStops, computedRoute?.polylinePoints.orEmpty())
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = stringResource(R.string.radar_center_campus_desc),
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Surface(
                color = if (isDark) Color(0xCC0D131F) else Color(0xCCFFFFFF),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Column {
                    IconButton(
                        onClick = { mapLibreMapInstance?.animateCamera(CameraUpdateFactory.zoomIn(), 300) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.radar_zoom_in_desc), tint = textPrimary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { mapLibreMapInstance?.animateCamera(CameraUpdateFactory.zoomOut(), 300) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.radar_zoom_out_desc), tint = textPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

private fun fitCameraToRoute(
    map: MapLibreMap,
    start: RouteCoordinate,
    stops: List<ConfirmedDeliveryStop>,
    polylinePoints: List<RouteCoordinate>,
) {
    val allPoints = buildList {
        add(start)
        stops.forEach { add(it.coordinate) }
        polylinePoints.forEach { add(it) }
    }.filter { it.isValid() }

    if (allPoints.isEmpty()) return
    if (allPoints.size == 1) {
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(allPoints.first().latitude, allPoints.first().longitude))
                    .zoom(15.0)
                    .build()
            ),
            650
        )
        return
    }

    val latMin = allPoints.minOf { it.latitude }
    val latMax = allPoints.maxOf { it.latitude }
    val lngMin = allPoints.minOf { it.longitude }
    val lngMax = allPoints.maxOf { it.longitude }

    if (kotlin.math.abs(latMax - latMin) < 1e-5 && kotlin.math.abs(lngMax - lngMin) < 1e-5) {
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(latMin, lngMin))
                    .zoom(15.5)
                    .build()
            ),
            650
        )
        return
    }

    val bounds = LatLngBounds.Builder()
        .include(LatLng(latMin, lngMin))
        .include(LatLng(latMax, lngMax))
        .build()
    runCatching {
        map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 84, 84, 84, 84), 650)
    }
}

private fun ensureRouteMapLayers(style: Style) {
    if (style.getSource(ROUTE_ROAD_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_ROAD_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_ROAD_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_ROAD_LINE_LAYER_ID, ROUTE_ROAD_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#2563EB"),
                PropertyFactory.lineWidth(4.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineOpacity(0.9f)
            )
        )
    }

    if (style.getSource(ROUTE_FALLBACK_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_FALLBACK_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_FALLBACK_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_FALLBACK_LINE_LAYER_ID, ROUTE_FALLBACK_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#D97706"),
                PropertyFactory.lineWidth(3.0f),
                PropertyFactory.lineDasharray(arrayOf(2.5f, 2.0f)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineOpacity(0.85f)
            )
        )
    }

    if (style.getSource(ROUTE_START_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_START_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_START_CIRCLE_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(ROUTE_START_CIRCLE_LAYER_ID, ROUTE_START_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(10f),
                PropertyFactory.circleColor("#10B981"),
                PropertyFactory.circleStrokeWidth(3f),
                PropertyFactory.circleStrokeColor("#FFFFFF")
            )
        )
    }
    if (style.getLayer(ROUTE_START_LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(ROUTE_START_LABEL_LAYER_ID, ROUTE_START_SOURCE_ID).withProperties(
                PropertyFactory.textField("{$PROP_START_LABEL}"),
                PropertyFactory.textSize(11f),
                PropertyFactory.textOffset(arrayOf(0f, -1.6f)),
                PropertyFactory.textColor("#065F46"),
                PropertyFactory.textHaloColor("#FFFFFF"),
                PropertyFactory.textHaloWidth(1.6f),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true)
            )
        )
    }

    if (style.getSource(ROUTE_STOPS_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_STOPS_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_STOPS_CIRCLE_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(ROUTE_STOPS_CIRCLE_LAYER_ID, ROUTE_STOPS_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(13f),
                PropertyFactory.circleColor("#1D4ED8"),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.circleStrokeColor("#FFFFFF")
            )
        )
    }
    if (style.getLayer(ROUTE_STOPS_NUMBER_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(ROUTE_STOPS_NUMBER_LAYER_ID, ROUTE_STOPS_SOURCE_ID).withProperties(
                PropertyFactory.textField("{$PROP_STOP_SEQ}"),
                PropertyFactory.textSize(12f),
                PropertyFactory.textColor("#FFFFFF"),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true)
            )
        )
    }
}

private const val ROUTE_ROAD_SOURCE_ID = "delivery-route-road-source"
private const val ROUTE_ROAD_LINE_LAYER_ID = "delivery-route-road-line-layer"
private const val ROUTE_FALLBACK_SOURCE_ID = "delivery-route-fallback-source"
private const val ROUTE_FALLBACK_LINE_LAYER_ID = "delivery-route-fallback-line-layer"
private const val ROUTE_START_SOURCE_ID = "delivery-route-start-source"
private const val ROUTE_START_CIRCLE_LAYER_ID = "delivery-route-start-circle-layer"
private const val ROUTE_START_LABEL_LAYER_ID = "delivery-route-start-label-layer"
private const val ROUTE_STOPS_SOURCE_ID = "delivery-route-stops-source"
private const val ROUTE_STOPS_CIRCLE_LAYER_ID = "delivery-route-stops-circle-layer"
private const val ROUTE_STOPS_NUMBER_LAYER_ID = "delivery-route-stops-number-layer"

private const val PROP_START_LABEL = "start_label"
private const val PROP_STOP_ORDER_ID = "order_id"
private const val PROP_STOP_SEQ = "stop_seq"
private const val PROP_STOP_BUYER = "stop_buyer"
private const val PROP_STOP_ADDRESS_TITLE = "stop_addr_title"
