package com.jastipresu.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.location.Location
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.repository.JastiperLiveLocation
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.ShoppingSpot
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
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import java.util.Locale
import kotlin.math.hypot

/**
 * OpenFreeMap Basemap Constants & Cikarang / President University Coordinates
 */
object MapConstants {
    const val OPEN_FREE_MAP_LIBERTY_STYLE = "https://tiles.openfreemap.org/styles/liberty"

    val PRES_UNIV_CENTER = LatLng(-6.3156, 107.1706)
    const val DEFAULT_ZOOM = 13.5

    // Campus Dorm Locations
    val DORM_SBH = LatLng(-6.3168, 107.1725)
    val DORM_NBH = LatLng(-6.3182, 107.1712)
    val DORM_ELVIS = LatLng(-6.3145, 107.1695)
    val DORM_MONROE = LatLng(-6.3138, 107.1680)

    // Shopping Destinations in Cikarang
    val SPOT_AEON = LatLng(-6.3620, 107.1850)
    val SPOT_LIVING_PLAZA = LatLng(-6.3025, 107.1750)
    val SPOT_LIPPO_CIKARANG = LatLng(-6.3300, 107.1350)
    val SPOT_FARMERS_MARKET = LatLng(-6.3080, 107.1710)
    val SPOT_CIFEST = LatLng(-6.3450, 107.1250)
    val SPOT_CHADSTONE = LatLng(-6.3210, 107.1420)
}

/**
 * Wraps MapView's internal TextureView.SurfaceTextureListener so MapView.onPause/onStop/onDestroy
 * completes synchronously (joining MapLibre's GL render thread and releasing EGLSurface) BEFORE
 * TextureView tears down its SurfaceTexture and calls Surface::freeAllBuffers().
 */
internal class SafeSurfaceTextureListenerWrapper(
    private val delegate: TextureView.SurfaceTextureListener?,
    private val onBeforeSurfaceDestroyed: () -> Unit,
) : TextureView.SurfaceTextureListener {
    private var handledDestroy = false

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        delegate?.onSurfaceTextureAvailable(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        delegate?.onSurfaceTextureSizeChanged(surface, width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        if (!handledDestroy) {
            handledDestroy = true
            runCatching { onBeforeSurfaceDestroyed() }
        }
        return delegate?.onSurfaceTextureDestroyed(surface) ?: true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        delegate?.onSurfaceTextureUpdated(surface)
    }
}

internal fun attachSafeSurfaceTeardownHook(
    mapView: MapView,
    onBeforeSurfaceDestroyed: () -> Unit,
) {
    val textureView = findChildTextureView(mapView) ?: return
    val currentListener = textureView.surfaceTextureListener
    if (currentListener is SafeSurfaceTextureListenerWrapper) return
    textureView.surfaceTextureListener = SafeSurfaceTextureListenerWrapper(
        delegate = currentListener,
        onBeforeSurfaceDestroyed = onBeforeSurfaceDestroyed
    )
}

private fun findChildTextureView(viewGroup: ViewGroup): TextureView? {
    for (i in 0 until viewGroup.childCount) {
        val child = viewGroup.getChildAt(i)
        if (child is TextureView) return child
        if (child is ViewGroup) {
            val nested = findChildTextureView(child)
            if (nested != null) return nested
        }
    }
    return null
}

/**
 * Phase 4.8 Audited MapLibre Native Component.
 * Features live Jastiper GPS synchronization, dynamic marker clicks, safe lifecycle destruction,
 * and OpenFreeMap Liberty style vector rendering.
 */
@Composable
fun NativeDeliveryRadarMap(
    modifier: Modifier = Modifier,
    activeJastipers: List<ActiveJastiper> = emptyList(),
    liveJastiperLocations: List<com.jastipresu.data.repository.JastiperLiveLocation> = emptyList(),
    focusedJastiper: ActiveJastiper? = null,
    onJastiperSelected: (ActiveJastiper) -> Unit = {},
    shoppingSpots: List<ShoppingSpot> = emptyList(),
    selectedSpot: ShoppingSpot? = null,
    onSpotSelected: (ShoppingSpot) -> Unit = {},
    showControls: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isSystemInDarkTheme()

    // Location Permission Check State
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    var mapLibreMapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var isMapLoaded by remember { mutableStateOf(false) }
    var mapLoadError by remember { mutableStateOf<String?>(null) }
    var isMapDisposed by remember { mutableStateOf(false) }
    var freshnessTick by remember { mutableIntStateOf(0) }

    // Selected marker info popup state
    var selectedMarkerInfo by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Defer MapLibre native initialization & MapView creation until after first frame commits
    // so window/navigation SurfaceSyncGroup never stalls waiting on JNI/GL init.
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
        }.onFailure { error ->
            mapLoadError = error.localizedMessage ?: AppLocaleManager.getString(R.string.radar_map_unavailable, "Peta tidak tersedia di lingkungan ini")
        }
    }

    // Track fresh live Jastiper state safely inside map click listeners
    val latestLiveLocations by rememberUpdatedState(liveJastiperLocations)
    val latestActiveJastipers by rememberUpdatedState(activeJastipers)
    val latestOnJastiperSelected by rememberUpdatedState(onJastiperSelected)

    // Safe idempotent pause/stop/destroy helper so MapRenderer halts BEFORE TextureView destroys its SurfaceTexture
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

    // Bind MapView strictly to LifecycleOwner transitions and View detach events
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
                // Halt GL MapRenderer BEFORE TextureView tears down SurfaceTexture buffers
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
                Lifecycle.Event.ON_START -> {
                    if (currentMapView.isAttachedToWindow) {
                        lifecycleTracker.startIfNeeded(currentMapView)
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (currentMapView.isAttachedToWindow) {
                        lifecycleTracker.resumeIfNeeded(currentMapView)
                    }
                }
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
            // If never attached or already detaching, ensure renderer stops & cleans up without leaking
            if (currentMapView.isAttachedToWindow) {
                lifecycleTracker.stopIfNeeded(currentMapView)
            } else {
                lifecycleTracker.destroyIfNeeded(currentMapView)
            }
        }
    }

    // Refresh marker visibility right when the oldest fresh marker reaches the 5-minute TTL
    LaunchedEffect(liveJastiperLocations, freshnessTick) {
        val nowMs = System.currentTimeMillis()
        val nextExpiryDelayMs = liveJastiperLocations
            .filter { it.isSharingLocation && it.hasValidCoordinates() && it.isFresh(nowMs) }
            .minOfOrNull { loc ->
                (loc.effectiveUpdatedAtEpoch + JastiperLiveLocation.DEFAULT_LIVE_LOCATION_MAX_AGE_MS) - nowMs
            }
        if (nextExpiryDelayMs != null) {
            kotlinx.coroutines.delay(nextExpiryDelayMs.coerceAtLeast(500L) + 250L)
            freshnessTick++
        }
    }

    // Animate to focused Jastiper when provided from parent
    LaunchedEffect(focusedJastiper, mapLibreMapInstance) {
        if (isMapDisposed) return@LaunchedEffect
        focusedJastiper?.let { jastiper ->
            val nowMs = System.currentTimeMillis()
            val liveLoc = liveJastiperLocations.firstOrNull {
                it.isSharingLocation &&
                    it.hasValidCoordinates() &&
                    it.isFresh(nowMs) &&
                    (it.userId == jastiper.id || (it.tripId.isNotBlank() && it.tripId == jastiper.tripId))
            }
            val targetLatLng = if (liveLoc != null) {
                LatLng(liveLoc.latitude, liveLoc.longitude)
            } else {
                getLatLngForSpot(jastiper.destinationId)
            }
            mapLibreMapInstance?.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(targetLatLng)
                        .zoom(if (liveLoc != null) 15.5 else 14.5)
                        .build()
                ),
                900
            )
            selectedMarkerInfo = if (liveLoc != null) {
                formatLiveJastiperPopup(liveLoc, jastiper, nowMs)
            } else {
                Pair(
                    AppLocaleManager.getString(R.string.radar_focused_jastiper_title, "Jastiper: %s", jastiper.name),
                    AppLocaleManager.getString(
                        R.string.radar_focused_jastiper_snippet,
                        "Menuju %s · %s",
                        jastiper.headingTo,
                        jastiper.status.localizedDisplayName()
                    )
                )
            }
        }
    }

    // Animate to selected spot when provided from parent
    LaunchedEffect(selectedSpot, mapLibreMapInstance) {
        if (isMapDisposed) return@LaunchedEffect
        selectedSpot?.let { spot ->
            val targetLatLng = getLatLngForSpot(spot.id)
            mapLibreMapInstance?.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(targetLatLng)
                        .zoom(15.0)
                        .build()
                ),
                900
            )
            selectedMarkerInfo = Pair(spot.name, "${spot.area} · ${spot.distance}")
        }
    }

    // Sync GeoJsonSource whenever style is loaded, live locations change, trips change, or expiry ticks
    LaunchedEffect(liveJastiperLocations, activeJastipers, loadedStyle, freshnessTick) {
        if (isMapDisposed) return@LaunchedEffect
        val style = loadedStyle ?: return@LaunchedEffect
        ensureLiveJastiperLayers(style)
        val source = style.getSourceAs<GeoJsonSource>(LIVE_JASTIPER_SOURCE_ID) ?: return@LaunchedEffect
        val nowMs = System.currentTimeMillis()
        val validLocations = filterFreshActiveLocations(
            liveLocations = liveJastiperLocations,
            activeJastipers = activeJastipers,
            nowMs = nowMs
        )
        val features = validLocations.map { loc ->
            val matchedJastiper = matchActiveJastiper(loc, activeJastipers)
            Feature.fromGeometry(Point.fromLngLat(loc.longitude, loc.latitude)).apply {
                addStringProperty(PROP_USER_ID, loc.userId)
                addStringProperty(PROP_DISPLAY_NAME, matchedJastiper?.name ?: loc.displayName)
                addStringProperty(PROP_TRIP_ID, matchedJastiper?.tripId ?: loc.tripId)
                addNumberProperty(PROP_UPDATED_AT, loc.effectiveUpdatedAtEpoch)
                loc.accuracyMeters?.let { addNumberProperty(PROP_ACCURACY_METERS, it) }
            }
        }
        source.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val glassBorder = if (isDark) LiquidGlassBorder else LiquidGlassBorderLight

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .border(BorderStroke(1.dp, glassBorder), RoundedCornerShape(24.dp))
            .testTag("maplibre_radar_container")
    ) {
        // 1. MAPLIBRE NATIVE ANDROID VIEW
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
                                ensureLiveJastiperLayers(style)
                                loadedStyle = style
                                isMapLoaded = true

                                // Position Camera over President University if not already set
                                if (map.cameraPosition.target == null || map.cameraPosition.zoom < 2.0) {
                                    map.cameraPosition = CameraPosition.Builder()
                                        .target(MapConstants.PRES_UNIV_CENTER)
                                        .zoom(MapConstants.DEFAULT_ZOOM)
                                        .build()
                                }

                                // Interactive Map Click Listener against rendered GeoJSON pin/halo layers
                                map.addOnMapClickListener { clickLatLng ->
                                    val nowMs = System.currentTimeMillis()
                                    val screenPt: PointF = map.projection.toScreenLocation(clickLatLng)
                                    val hitRadiusPx = 44f
                                    val hitRect = RectF(
                                        screenPt.x - hitRadiusPx,
                                        screenPt.y - hitRadiusPx,
                                        screenPt.x + hitRadiusPx,
                                        screenPt.y + hitRadiusPx
                                    )

                                    val freshLocs = filterFreshActiveLocations(
                                        liveLocations = latestLiveLocations,
                                        activeJastipers = latestActiveJastipers,
                                        nowMs = nowMs
                                    )

                                    val rendered = runCatching {
                                        map.queryRenderedFeatures(
                                            hitRect,
                                            LIVE_JASTIPER_PIN_LAYER_ID,
                                            LIVE_JASTIPER_HALO_LAYER_ID,
                                            LIVE_JASTIPER_LABEL_LAYER_ID
                                        )
                                    }.getOrDefault(emptyList())

                                    val tappedUserId = rendered.firstOrNull()
                                        ?.getStringProperty(PROP_USER_ID)
                                        ?.takeIf { it.isNotBlank() }

                                    val liveMatch = if (tappedUserId != null) {
                                        freshLocs.firstOrNull { it.userId == tappedUserId }
                                    } else {
                                        freshLocs.minByOrNull { loc ->
                                            val pt = map.projection.toScreenLocation(LatLng(loc.latitude, loc.longitude))
                                            hypot((pt.x - screenPt.x).toDouble(), (pt.y - screenPt.y).toDouble())
                                        }?.takeIf { loc ->
                                            val pt = map.projection.toScreenLocation(LatLng(loc.latitude, loc.longitude))
                                            hypot((pt.x - screenPt.x).toDouble(), (pt.y - screenPt.y).toDouble()) <= 64.0
                                        }
                                    }

                                    if (liveMatch != null) {
                                        val jastiper = matchActiveJastiper(liveMatch, latestActiveJastipers)
                                        selectedMarkerInfo = formatLiveJastiperPopup(liveMatch, jastiper, nowMs)
                                        map.animateCamera(
                                            CameraUpdateFactory.newCameraPosition(
                                                CameraPosition.Builder()
                                                    .target(LatLng(liveMatch.latitude, liveMatch.longitude))
                                                    .zoom(15.5)
                                                    .build()
                                            ),
                                            700
                                        )
                                        if (jastiper != null) {
                                            latestOnJastiperSelected(jastiper)
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                }
                            }
                        }
                    }
                },
                onRelease = { view ->
                    lifecycleTracker.destroyIfNeeded(view)
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. LOADING OVERLAY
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
                    CircularProgressIndicator(
                        color = PresUBlue,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = stringResource(R.string.radar_loading_style),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = textSecondary
                    )
                }
            }
        }

        // 3. ERROR OVERLAY
        mapLoadError?.let { errorMsg ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color(0xEE1E0B0B) else Color(0xEEFDF2F2))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        tint = Color.Red,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = stringResource(R.string.radar_load_failed),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = textPrimary
                    )
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )
                }
            }
        }

        // 4. OVERLAY BADGE (CAMPUS RADAR INDICATOR)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Surface(
                color = if (isDark) Color(0xCC0D131F) else Color(0xCCFFFFFF),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(PresUEmerald)
                    )
                    Text(
                        text = stringResource(R.string.radar_badge_title),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = textPrimary
                    )
                }
            }
        }

        // 5. INTERACTIVE MARKER INFO POPUP CARD (Overlay at bottom if marker selected)
        selectedMarkerInfo?.let { (title, snippet) ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 65.dp)
            ) {
                Surface(
                    color = if (isDark) Color(0xEE132644) else Color(0xEEFFFFFF),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(PresUBlue.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = PresUBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    ),
                                    color = textPrimary
                                )
                                Text(
                                    text = snippet,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = textSecondary
                                )
                            }
                        }

                        IconButton(
                            onClick = { selectedMarkerInfo = null },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.common_close),
                                tint = textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 6. OPENSTREETMAP / OPENFREEMAP MANDATORY ATTRIBUTION BANNER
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
                    text = "© OpenFreeMap © OpenStreetMap contributors",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = textSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // 7. MAP CONTROL BUTTONS (Zoom, Recenter, My Location)
        if (showControls) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                // My Location / Permission Button
                if (!hasLocationPermission) {
                    Surface(
                        onClick = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        color = PresUBlue,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = stringResource(R.string.radar_activate_my_loc_desc),
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.radar_my_loc_badge),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                } else {
                    GlassMapIconButton(
                        icon = Icons.Default.MyLocation,
                        contentDescription = stringResource(R.string.radar_center_my_loc_desc),
                        onClick = {
                            try {
                                val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
                                val showLocationOnRadar: (Location) -> Unit = { location ->
                                    val userLatLng = LatLng(location.latitude, location.longitude)
                                    mapLibreMapInstance?.animateCamera(
                                        CameraUpdateFactory.newCameraPosition(
                                            CameraPosition.Builder()
                                                .target(userLatLng)
                                                .zoom(15.5)
                                                .build()
                                        ),
                                        900
                                    )
                                    val coords = String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)
                                    selectedMarkerInfo = Pair(
                                        AppLocaleManager.getString(R.string.radar_you_marker_title, "Lokasi Anda"),
                                        AppLocaleManager.getString(R.string.radar_my_loc_coords_fmt, "Koordinat GPS: %s", coords)
                                    )
                                }

                                val cts = CancellationTokenSource()
                                fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                                    .addOnSuccessListener { freshLoc: Location? ->
                                        if (freshLoc != null) {
                                            showLocationOnRadar(freshLoc)
                                        } else {
                                            fusedLocationClient.lastLocation
                                                .addOnSuccessListener { cachedLoc: Location? ->
                                                    if (cachedLoc != null) {
                                                        showLocationOnRadar(cachedLoc)
                                                    } else {
                                                        selectedMarkerInfo = Pair(
                                                            AppLocaleManager.getString(R.string.radar_gps_not_found_title, "GPS Tidak Ditemukan"),
                                                            AppLocaleManager.getString(R.string.radar_gps_not_found_desc, "Pastikan GPS aktif & coba beberapa saat lagi")
                                                        )
                                                    }
                                                }
                                                .addOnFailureListener {
                                                    selectedMarkerInfo = Pair(
                                                        AppLocaleManager.getString(R.string.radar_gps_fail_title, "Gagal Mendapatkan GPS"),
                                                        AppLocaleManager.getString(R.string.radar_gps_fail_desc, "Periksa izin dan layanan lokasi")
                                                    )
                                                }
                                        }
                                    }
                                    .addOnFailureListener {
                                        fusedLocationClient.lastLocation
                                            .addOnSuccessListener { cachedLoc: Location? ->
                                                if (cachedLoc != null) {
                                                    showLocationOnRadar(cachedLoc)
                                                } else {
                                                    selectedMarkerInfo = Pair(
                                                        AppLocaleManager.getString(R.string.radar_gps_fail_title, "Gagal Mendapatkan GPS"),
                                                        AppLocaleManager.getString(R.string.radar_gps_fail_desc, "Periksa izin dan layanan lokasi")
                                                    )
                                                }
                                            }
                                            .addOnFailureListener {
                                                selectedMarkerInfo = Pair(
                                                    AppLocaleManager.getString(R.string.radar_gps_fail_title, "Gagal Mendapatkan GPS"),
                                                    AppLocaleManager.getString(R.string.radar_gps_fail_desc, "Periksa izin dan layanan lokasi")
                                                )
                                            }
                                    }
                            } catch (e: SecurityException) {
                                selectedMarkerInfo = Pair(
                                    AppLocaleManager.getString(R.string.radar_permission_denied_title, "Izin Lokasi Ditolak"),
                                    AppLocaleManager.getString(R.string.radar_permission_denied_desc, "Aktifkan izin lokasi untuk menggunakan fitur ini")
                                )
                            }
                        }
                    )
                }

                // Reset Campus Center View
                GlassMapIconButton(
                    icon = Icons.Default.Navigation,
                    contentDescription = stringResource(R.string.radar_center_campus_desc),
                    onClick = {
                        mapLibreMapInstance?.animateCamera(
                            CameraUpdateFactory.newCameraPosition(
                                CameraPosition.Builder()
                                    .target(MapConstants.PRES_UNIV_CENTER)
                                    .zoom(MapConstants.DEFAULT_ZOOM)
                                    .build()
                            ),
                            800
                        )
                        selectedMarkerInfo = null
                    }
                )

                // Zoom Controls Group
                Surface(
                    color = if (isDark) Color(0xCC0D131F) else Color(0xCCFFFFFF),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, glassBorder)
                ) {
                    Column {
                        IconButton(
                            onClick = {
                                mapLibreMapInstance?.animateCamera(CameraUpdateFactory.zoomIn(), 400)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.radar_zoom_in_desc),
                                tint = textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                mapLibreMapInstance?.animateCamera(CameraUpdateFactory.zoomOut(), 400)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = stringResource(R.string.radar_zoom_out_desc),
                                tint = textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassMapIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val glassBorder = if (isDark) LiquidGlassBorder else LiquidGlassBorderLight

    Surface(
        onClick = onClick,
        color = if (isDark) Color(0xCC0D131F) else Color(0xCCFFFFFF),
        shape = CircleShape,
        border = BorderStroke(1.dp, glassBorder),
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = PresUBlue,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun getLatLngForSpot(spotId: String): LatLng {
    return when (spotId) {
        "spot_aeon" -> MapConstants.SPOT_AEON
        "spot_living_plaza" -> MapConstants.SPOT_LIVING_PLAZA
        "spot_lippo" -> MapConstants.SPOT_LIPPO_CIKARANG
        "spot_farmers" -> MapConstants.SPOT_FARMERS_MARKET
        "spot_cifest" -> MapConstants.SPOT_CIFEST
        "spot_chadstone" -> MapConstants.SPOT_CHADSTONE
        else -> MapConstants.PRES_UNIV_CENTER
    }
}

private const val LIVE_JASTIPER_SOURCE_ID = "jastipku-live-jastipers-source"
private const val LIVE_JASTIPER_HALO_LAYER_ID = "jastipku-live-jastipers-halo-layer"
private const val LIVE_JASTIPER_PIN_LAYER_ID = "jastipku-live-jastipers-pin-layer"
private const val LIVE_JASTIPER_LABEL_LAYER_ID = "jastipku-live-jastipers-label-layer"

private const val PROP_USER_ID = "userId"
private const val PROP_DISPLAY_NAME = "displayName"
private const val PROP_TRIP_ID = "tripId"
private const val PROP_UPDATED_AT = "updatedAtEpoch"
private const val PROP_ACCURACY_METERS = "accuracyMeters"

private fun ensureLiveJastiperLayers(style: Style) {
    if (style.getSource(LIVE_JASTIPER_SOURCE_ID) == null) {
        style.addSource(
            GeoJsonSource(
                LIVE_JASTIPER_SOURCE_ID,
                FeatureCollection.fromFeatures(emptyArray())
            )
        )
    }
    if (style.getLayer(LIVE_JASTIPER_HALO_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(LIVE_JASTIPER_HALO_LAYER_ID, LIVE_JASTIPER_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(18f),
                PropertyFactory.circleColor("#10B981"),
                PropertyFactory.circleOpacity(0.28f),
                PropertyFactory.circleStrokeWidth(0f)
            )
        )
    }
    if (style.getLayer(LIVE_JASTIPER_PIN_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(LIVE_JASTIPER_PIN_LAYER_ID, LIVE_JASTIPER_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(9f),
                PropertyFactory.circleColor("#0066FF"),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.circleStrokeColor("#FFFFFF")
            )
        )
    }
    if (style.getLayer(LIVE_JASTIPER_LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(LIVE_JASTIPER_LABEL_LAYER_ID, LIVE_JASTIPER_SOURCE_ID).withProperties(
                PropertyFactory.textField(Expression.get(PROP_DISPLAY_NAME)),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(12f),
                PropertyFactory.textColor("#0B1220"),
                PropertyFactory.textHaloColor("#FFFFFF"),
                PropertyFactory.textHaloWidth(1.5f),
                PropertyFactory.textOffset(arrayOf(0f, 1.4f)),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true)
            )
        )
    }
}

private fun filterFreshActiveLocations(
    liveLocations: List<JastiperLiveLocation>,
    activeJastipers: List<ActiveJastiper>,
    nowMs: Long
): List<JastiperLiveLocation> {
    return liveLocations.filter { loc ->
        loc.isSharingLocation &&
            loc.hasValidCoordinates() &&
            loc.isFresh(nowMs) &&
            (activeJastipers.isEmpty() || matchActiveJastiper(loc, activeJastipers) != null)
    }
}

private fun matchActiveJastiper(
    loc: JastiperLiveLocation,
    activeJastipers: List<ActiveJastiper>
): ActiveJastiper? {
    return activeJastipers.firstOrNull { j ->
        j.status.isActive &&
            (j.id == loc.userId || (loc.userId == "local_jastiper" && loc.tripId.isNotBlank() && j.tripId == loc.tripId)) &&
            (loc.tripId.isBlank() || j.tripId == loc.tripId)
    }
}

private fun formatLiveJastiperPopup(
    loc: JastiperLiveLocation,
    jastiper: ActiveJastiper?,
    nowMs: Long
): Pair<String, String> {
    val name = jastiper?.name ?: loc.displayName
    val title = AppLocaleManager.getString(R.string.radar_focused_jastiper_title, "Jastiper: %s", name)
    val baseStatus = if (jastiper != null) {
        AppLocaleManager.getString(
            R.string.radar_focused_jastiper_snippet,
            "Menuju %s · %s",
            jastiper.headingTo,
            jastiper.status.localizedDisplayName()
        )
    } else {
        AppLocaleManager.getString(R.string.radar_live_tracking_active, "Live Tracking Aktif")
    }
    val ageMin = loc.ageMinutes(nowMs)
    val ageText = if (ageMin <= 0) {
        AppLocaleManager.getString(R.string.radar_age_just_now, "baru saja")
    } else {
        AppLocaleManager.getString(R.string.radar_age_minutes_fmt, "%1\$d mnt lalu", ageMin)
    }
    val acc = loc.accuracyMeters?.toInt()
    val snippet = if (acc != null) {
        AppLocaleManager.getString(
            R.string.radar_marker_accuracy_age_fmt,
            "%1\$s · Akurasi ±%2\$d m · %3\$s",
            baseStatus,
            acc,
            ageText
        )
    } else {
        AppLocaleManager.getString(
            R.string.radar_marker_age_only_fmt,
            "%1\$s · Diperbarui %2\$s",
            baseStatus,
            ageText
        )
    }
    return Pair(title, snippet)
}
