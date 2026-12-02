package com.jastipresu.ui

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.repository.JastiperLiveLocation
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.domain.model.UserMode
import kotlinx.coroutines.launch
import com.jastipresu.ui.components.GlassAvatar
import com.jastipresu.ui.components.GlassBackground
import com.jastipresu.ui.components.GlassBadge
import com.jastipresu.ui.components.GlassButton
import com.jastipresu.ui.components.GlassButtonVariant
import com.jastipresu.ui.components.GlassCard
import com.jastipresu.ui.components.GlassChip
import com.jastipresu.ui.components.GlassSearchBar
import com.jastipresu.ui.components.GlassSectionHeader
import com.jastipresu.ui.components.JastiperDetailSheet
import com.jastipresu.ui.components.NativeDeliveryRadarMap
import com.jastipresu.ui.components.RequestJastipSheet
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.PresUAmber
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.PresUNavyPrimary
import com.jastipresu.ui.theme.PresURose
import com.jastipresu.ui.theme.PresUSkyBlue
import com.jastipresu.viewmodel.ExploreViewModel

private val DefaultExploreFilters = listOf("Semua", "Aktif Sekarang", "Ada Slot", "Terima Pesanan")
private val ExploreCardLargeShape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge)
private val ExploreCardShape = RoundedCornerShape(JastipKuTokens.Radius.card)
private val ExploreRowSmShape = RoundedCornerShape(JastipKuTokens.Radius.sm)
private val ExploreGpsBtnShape = RoundedCornerShape(10.dp)

/**
 * Phase 4.8 Redesigned Explore Screen:
 * Real-Time Active Jastiper Discovery & Dynamic Location Marketplace.
 * Completely eliminates static predefined shopping spot catalogs and focuses entirely
 * on authentic Jastiper availability, dynamic destinations, and GPS radar tracking.
 */
@Composable
fun ExploreScreen(
    viewModel: ExploreViewModel,
    onNavigateToMessages: () -> Unit = {},
    onChatWithJastiper: (String) -> Unit = { onNavigateToMessages() },
    modifier: Modifier = Modifier,
    showBackground: Boolean = true,
    manageGpsUpdatesInParent: Boolean = false,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()

    // Dynamic Filter Chips: Standard categories + dynamically derived unique destinations from active trips
    val dynamicDestinations = remember(uiState.activeJastipers) {
        uiState.activeJastipers
            .map { it.headingTo.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }
    val allFilters = remember(dynamicDestinations) {
        DefaultExploreFilters + dynamicDestinations
    }

    // Filter active jastipers based on search query and selected filter
    val filteredJastipers = remember(uiState.activeJastipers, uiState.searchQuery, uiState.selectedFilter) {
        uiState.activeJastipers.filter { jastiper ->
            val query = uiState.searchQuery.trim()
            val matchesQuery = query.isBlank() ||
                    jastiper.name.contains(query, ignoreCase = true) ||
                    jastiper.headingTo.contains(query, ignoreCase = true) ||
                    jastiper.notes.contains(query, ignoreCase = true)

            val filter = uiState.selectedFilter
            val matchesFilter = when (filter) {
                "Semua", "All" -> true
                "Aktif Sekarang" -> jastiper.status.isActive
                "Ada Slot" -> (jastiper.maxOrders - jastiper.currentOrders) > 0
                "Terima Pesanan" -> jastiper.status.isActive && (jastiper.maxOrders - jastiper.currentOrders) > 0
                else -> jastiper.headingTo.contains(filter, ignoreCase = true)
            }

            matchesQuery && matchesFilter
        }
    }

    LaunchedEffect(uiState.submittedOrderSuccess) {
        uiState.submittedOrderSuccess?.let { order ->
            snackbarHostState.showSnackbar(
                AppLocaleManager.getString(
                    R.string.explore_order_submitted_snackbar_fmt,
                    "Pesanan #%1\$s berhasil diajukan ke %2\$s!",
                    order.id,
                    order.jastiperName
                )
            )
            viewModel.clearSubmittedOrderNotice()
        }
    }

    val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomListClearance = 112.dp + navBarsBottom

    GlassBackground(modifier = modifier, enabled = showBackground) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            val isCompactPhone = maxWidth < 370.dp
            val horizontalPadding = if (isCompactPhone) JastipKuTokens.Spacing.lg else JastipKuTokens.Spacing.screenHorizontal

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(top = 12.dp, bottom = bottomListClearance)
                        .testTag("explore_screen_content"),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // 1. SCREEN HEADER & SEARCH BAR
                    ExploreHeaderSection(
                        query = uiState.searchQuery,
                        onQueryChange = { viewModel.onSearchQueryChanged(it) },
                        horizontalPadding = horizontalPadding,
                        isCompactPhone = isCompactPhone
                    )

                    // 2. DYNAMIC QUICK FILTER CHIPS (full-bleed horizontal scroll)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = horizontalPadding),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_filter_row")
                    ) {
                        items(
                            items = allFilters,
                            key = { it },
                            contentType = { "explore_filter_chip" }
                        ) { filterName ->
                            val isSelected = (filterName == "Semua" && (uiState.selectedFilter == "Semua" || uiState.selectedFilter == "All")) ||
                                uiState.selectedFilter == filterName
                            val chipLabel = when (filterName) {
                                "Semua" -> stringResource(R.string.explore_filter_all)
                                "Aktif Sekarang" -> stringResource(R.string.explore_filter_live_now)
                                "Ada Slot" -> stringResource(R.string.explore_filter_slots_open)
                                "Terima Pesanan" -> stringResource(R.string.explore_filter_open_order)
                                else -> filterName
                            }

                            GlassChip(
                                text = chipLabel,
                                selected = isSelected,
                                onClick = {
                                    if (filterName == "Semua") viewModel.onFilterSelected("Semua")
                                    else viewModel.onFilterSelected(filterName)
                                },
                                modifier = Modifier.heightIn(min = 36.dp),
                                testTag = "filter_chip_$filterName"
                            )
                        }
                    }

                    // 3. DELIVERY RADAR CARD (Native MapLibre GPS tracking kept alive across scroll)
                    val myOwnLiveLocation = remember(uiState.liveJastiperLocations, uiState.currentUserId, uiState.activeOwnTrip) {
                        uiState.liveJastiperLocations.firstOrNull { loc ->
                            loc.userId == uiState.currentUserId ||
                                (uiState.activeOwnTrip != null && loc.tripId == uiState.activeOwnTrip?.id)
                        }
                    }
                    Box(modifier = Modifier.padding(horizontal = horizontalPadding)) {
                        DeliveryRadarSection(
                            currentUserMode = uiState.currentUserMode,
                            canShareJastiperLocation = uiState.canShareJastiperLocation,
                            isJastiperGpsSharingActive = uiState.isJastiperGpsSharingActive,
                            myOwnLiveLocation = myOwnLiveLocation,
                            activeJastipers = uiState.activeJastipers,
                            liveJastiperLocations = uiState.liveJastiperLocations,
                            focusedJastiper = uiState.focusedJastiperOnMap,
                            manageGpsUpdatesInParent = manageGpsUpdatesInParent,
                            onJastiperSelected = { jastiper ->
                                viewModel.focusJastiperOnMap(jastiper)
                                viewModel.openJastiperDetail(jastiper)
                            },
                            onToggleGpsSharing = { enabled ->
                                viewModel.setJastiperLocationSharingEnabled(enabled)
                            },
                            onPublishLocation = { lat, lng, sharing, accuracyMeters ->
                                viewModel.publishLocation(lat, lng, sharing, accuracyMeters)
                            },
                            onShowSnackbar = { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    // 4. ACTIVE JASTIPERS MARKETPLACE LIST
                    Box(modifier = Modifier.padding(horizontal = horizontalPadding)) {
                        ActiveJastipersSection(
                            jastipers = filteredJastipers,
                            isFiltered = uiState.searchQuery.isNotBlank() || uiState.selectedFilter != "Semua",
                            isCompactPhone = isCompactPhone,
                            onFocusOnMap = { jastiper -> viewModel.focusJastiperOnMap(jastiper) },
                            onViewDetail = { jastiper -> viewModel.openJastiperDetail(jastiper) },
                            onRequestJastip = { jastiper -> viewModel.openRequestJastip(jastiper) },
                            onChat = { jastiper -> onChatWithJastiper(jastiper.id) }
                        )
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .imePadding()
                        .padding(horizontal = horizontalPadding, vertical = 0.dp)
                        .padding(bottom = 92.dp)
                )
            }
        }
    }

    // CONTEXTUAL MODALS / BOTTOM SHEETS
    uiState.selectedJastiperForDetail?.let { jastiper ->
        JastiperDetailSheet(
            jastiper = jastiper,
            onDismiss = { viewModel.closeJastiperDetail() },
            onRequestJastip = { j -> viewModel.openRequestJastip(j) },
            onChatJastiper = { jId ->
                viewModel.closeJastiperDetail()
                onChatWithJastiper(jId)
            }
        )
    }

    uiState.selectedJastiperForRequest?.let { targetJastiper ->
        RequestJastipSheet(
            jastiper = targetJastiper,
            onDismiss = { viewModel.closeRequestJastip() },
            savedAddresses = uiState.savedAddresses,
            defaultDropOff = uiState.defaultDropOff,
            defaultRecipientName = uiState.defaultRecipientName,
            isSavingAddress = uiState.isSavingAddress,
            addressSaveError = uiState.addressSaveError,
            onSaveNewAddress = { label, recipient, phone, full, landmark, lat, lng, isPrim, onSaved ->
                viewModel.saveAddressDuringCheckout(
                    label = label,
                    recipientName = recipient,
                    phoneNumber = phone,
                    fullAddress = full,
                    landmark = landmark,
                    latitude = lat,
                    longitude = lng,
                    isPrimary = isPrim,
                    onSaved = onSaved
                )
            },
            onClearAddressError = viewModel::clearAddressSaveError,
            onSubmitRequest = { itemName, quantity, photoPreset, notes, dropOff, selectedAddress ->
                viewModel.submitJastipRequest(
                    jastiper = targetJastiper,
                    itemName = itemName,
                    quantity = quantity,
                    photoPreset = photoPreset,
                    notes = notes,
                    dropOffLocation = dropOff,
                    selectedAddress = selectedAddress
                )
            }
        )
    }
}

@Composable
private fun ExploreHeaderSection(
    query: String,
    onQueryChange: (String) -> Unit,
    horizontalPadding: Dp,
    isCompactPhone: Boolean,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
    ) {
        Text(
            text = stringResource(R.string.explore_real_time_overline),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JastipKuFontFamilies.compact,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.9.sp
            ),
            color = accentColor
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.explore_title),
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = JastipKuFontFamilies.primary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isCompactPhone) 28.sp else 34.sp,
                lineHeight = if (isCompactPhone) 34.sp else 40.sp,
                letterSpacing = (-0.8).sp
            ),
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("explore_large_title")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.explore_marketplace_subtitle),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = textSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        GlassSearchBar(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.explore_search_market_placeholder),
            testTag = "explore_search_bar"
        )
    }
}

/**
 * Delivery Radar Section featuring MapLibre Native integration with live Jastiper tracking
 */
@Composable
private fun DeliveryRadarSection(
    currentUserMode: UserMode = UserMode.BUYER,
    canShareJastiperLocation: Boolean = false,
    isJastiperGpsSharingActive: Boolean = false,
    myOwnLiveLocation: JastiperLiveLocation? = null,
    activeJastipers: List<ActiveJastiper> = emptyList(),
    liveJastiperLocations: List<JastiperLiveLocation> = emptyList(),
    focusedJastiper: ActiveJastiper? = null,
    manageGpsUpdatesInParent: Boolean = false,
    onJastiperSelected: (ActiveJastiper) -> Unit = {},
    onToggleGpsSharing: (Boolean) -> Unit = {},
    onPublishLocation: (Double, Double, Boolean, Double?) -> Unit = { _, _, _, _ -> },
    onShowSnackbar: (String) -> Unit = {},
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var hasLocationPermission by remember { mutableStateOf(checkLocationPermission()) }
    val latestCanShare by rememberUpdatedState(canShareJastiperLocation)
    val latestOnToggleSharing by rememberUpdatedState(onToggleGpsSharing)
    val latestOnPublish by rememberUpdatedState(onPublishLocation)
    val latestOnShowSnackbar by rememberUpdatedState(onShowSnackbar)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLocationPermission = checkLocationPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            if (latestCanShare) {
                latestOnToggleSharing(true)
            }
        } else {
            latestOnToggleSharing(false)
            latestOnShowSnackbar(
                AppLocaleManager.getString(
                    R.string.explore_gps_permission_denied,
                    "Izin lokasi ditolak. Aktifkan izin lokasi di Pengaturan untuk menyiarkan GPS jastip."
                )
            )
        }
    }

    // Fallback standalone GPS publisher when ExploreScreen is hosted without MainAppScreen coordinator
    val shouldRunLocalPublisher = !manageGpsUpdatesInParent &&
        currentUserMode == UserMode.JASTIPER &&
        canShareJastiperLocation &&
        isJastiperGpsSharingActive &&
        hasLocationPermission

    DisposableEffect(shouldRunLocalPublisher) {
        if (shouldRunLocalPublisher) {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val locationRequest = LocationRequest.Builder(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                12_000L
            )
                .setMinUpdateIntervalMillis(6_000L)
                .setMinUpdateDistanceMeters(0f)
                .build()

            var lastPublishedLoc: Location? = null
            var lastPublishTimeMs = 0L

            fun maybePublish(loc: Location) {
                if (!loc.latitude.isFinite() || !loc.longitude.isFinite()) return
                if (kotlin.math.abs(loc.latitude) < 1e-6 && kotlin.math.abs(loc.longitude) < 1e-6) return
                val now = System.currentTimeMillis()
                val prev = lastPublishedLoc
                val movedFarEnough = prev == null || prev.distanceTo(loc) >= 15f
                val keepaliveDue = (now - lastPublishTimeMs) >= 90_000L
                if (movedFarEnough || keepaliveDue) {
                    lastPublishedLoc = loc
                    lastPublishTimeMs = now
                    val accuracy = if (loc.hasAccuracy()) loc.accuracy.toDouble() else null
                    latestOnPublish(loc.latitude, loc.longitude, true, accuracy)
                }
            }

            val locationCallback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    maybePublish(loc)
                }
            }

            try {
                fusedClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { freshLoc: Location? ->
                        if (freshLoc != null) {
                            maybePublish(freshLoc)
                        } else {
                            fusedClient.lastLocation.addOnSuccessListener { cached: Location? ->
                                if (cached != null) maybePublish(cached)
                            }
                        }
                    }
                    .addOnFailureListener {
                        fusedClient.lastLocation.addOnSuccessListener { cached: Location? ->
                            if (cached != null) maybePublish(cached)
                        }
                    }
            } catch (e: SecurityException) {
                hasLocationPermission = false
                latestOnToggleSharing(false)
            }

            onDispose {
                cts.cancel()
                runCatching { fusedClient.removeLocationUpdates(locationCallback) }
            }
        } else {
            onDispose { }
        }
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ExploreCardLargeShape,
        testTag = "explore_delivery_radar_card"
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Native MapLibre Map Container with Live Jastiper Locations & Synchronization
            NativeDeliveryRadarMap(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                activeJastipers = activeJastipers,
                liveJastiperLocations = liveJastiperLocations,
                focusedJastiper = focusedJastiper,
                onJastiperSelected = onJastiperSelected,
                showControls = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (currentUserMode == UserMode.JASTIPER) {
                // Jastiper GPS Sharing Control (only active/usable with an eligible active trip)
                val isActuallyBroadcasting = canShareJastiperLocation && isJastiperGpsSharingActive && hasLocationPermission
                val indicatorColor = when {
                    isActuallyBroadcasting && myOwnLiveLocation != null -> PresUEmerald
                    isActuallyBroadcasting -> PresUAmber
                    else -> textSecondary.copy(alpha = 0.4f)
                }
                val accuracyInt = myOwnLiveLocation?.accuracyMeters?.toInt()
                val subtitleText = when {
                    !canShareJastiperLocation -> stringResource(R.string.explore_gps_need_trip)
                    !hasLocationPermission -> stringResource(R.string.explore_gps_permission_needed)
                    !isJastiperGpsSharingActive -> stringResource(R.string.explore_gps_broadcast_off)
                    myOwnLiveLocation == null -> stringResource(R.string.explore_gps_waiting_fix)
                    accuracyInt != null && accuracyInt <= 50 -> stringResource(R.string.explore_gps_accuracy_good_fmt, accuracyInt)
                    accuracyInt != null -> stringResource(R.string.explore_gps_accuracy_low_fmt, accuracyInt)
                    else -> stringResource(R.string.explore_gps_broadcast_on)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ExploreRowSmShape)
                        .background(if (isDark) Color(0x2E0066FF) else JastipKuTokens.Colors.Light.accentSoft)
                        .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline), ExploreRowSmShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("explore_gps_sharing_panel"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(indicatorColor)
                        )
                        Column {
                            Text(
                                text = stringResource(
                                    if (isActuallyBroadcasting) R.string.explore_gps_sharing_active
                                    else R.string.explore_gps_sharing_idle
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                ),
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (canShareJastiperLocation) {
                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = {
                                if (!hasLocationPermission) {
                                    gpsPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                } else if (isJastiperGpsSharingActive) {
                                    onToggleGpsSharing(false)
                                } else {
                                    onToggleGpsSharing(true)
                                }
                            },
                            color = when {
                                !hasLocationPermission -> PresUAmber
                                isJastiperGpsSharingActive -> PresURose
                                else -> PresUBlue
                            },
                            shape = ExploreGpsBtnShape,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("explore_gps_toggle_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        when {
                                            !hasLocationPermission -> R.string.explore_gps_grant_btn
                                            isJastiperGpsSharingActive -> R.string.explore_gps_stop_btn
                                            else -> R.string.explore_gps_start_btn
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                // Buyer Mode: Radar observer status only (never publishes Buyer GPS to jastiper_locations)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ExploreRowSmShape)
                        .background(if (isDark) Color(0x2E0066FF) else JastipKuTokens.Colors.Light.accentSoft)
                        .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline), ExploreRowSmShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("radar_buyer_status_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (liveJastiperLocations.isNotEmpty()) PresUEmerald else textSecondary.copy(alpha = 0.4f))
                    )
                    Text(
                        text = if (liveJastiperLocations.isNotEmpty()) {
                            stringResource(R.string.radar_buyer_live_summary_fmt, liveJastiperLocations.size)
                        } else {
                            stringResource(R.string.radar_buyer_no_live_gps)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
                        ),
                        color = textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Radar Info Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isDark) PresUSkyBlue.copy(alpha = 0.16f) else PresUBlueLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Radar,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.explore_radar_native_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = textPrimary
                    )
                    Text(
                        text = stringResource(R.string.explore_radar_native_subtitle_fmt, activeJastipers.size),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.compact,
                            fontSize = 12.sp
                        ),
                        color = textSecondary
                    )
                }
            }
        }
    }
}

/**
 * Active Jastipers Marketplace List Section with genuine real-world state and authentic empty state.
 */
@Composable
private fun ActiveJastipersSection(
    jastipers: List<ActiveJastiper>,
    isFiltered: Boolean,
    isCompactPhone: Boolean,
    onFocusOnMap: (ActiveJastiper) -> Unit,
    onViewDetail: (ActiveJastiper) -> Unit,
    onRequestJastip: (ActiveJastiper) -> Unit,
    onChat: (ActiveJastiper) -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val surfaceSecondary = if (isDark) Color(0x22000000) else JastipKuTokens.Colors.Light.surfaceSecondary

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassSectionHeader(
            title = stringResource(R.string.explore_section_active_jastipers),
            actionText = stringResource(R.string.explore_online_count_fmt, jastipers.size),
            onActionClick = {}
        )

        if (jastipers.isEmpty()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = ExploreCardLargeShape,
                testTag = "empty_active_jastipers_card"
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0x22FFFFFF) else PresUBlueLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(
                            if (isFiltered) R.string.explore_empty_filtered_title
                            else R.string.explore_empty_jastipers_title
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = textPrimary
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(
                            if (isFiltered) R.string.explore_empty_filtered_desc
                            else R.string.explore_empty_marketplace_desc
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = textSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                jastipers.forEach { jastiper ->
                    val stableItemKey = jastiper.tripId.ifBlank { jastiper.id }
                    key(stableItemKey) {
                        val avatarRes = remember(jastiper.name) {
                            if (jastiper.name.contains("Zahara", ignoreCase = true)) {
                                R.drawable.img_avatar_zahara
                            } else null
                        }

                        val statusBadgeText = jastiper.status.localizedDisplayName()

                        val statusBadgeColor = when (jastiper.status) {
                            TripStatus.AT_DESTINATION -> PresUEmerald
                            TripStatus.EN_ROUTE -> PresUAmber
                            TripStatus.RETURNING -> if (isDark) PresUSkyBlue else PresUNavyPrimary
                            else -> textSecondary
                        }

                        val statusBadgeBg = when (jastiper.status) {
                            TripStatus.AT_DESTINATION -> PresUEmeraldLight
                            TripStatus.EN_ROUTE -> PresUAmber.copy(alpha = 0.15f)
                            TripStatus.RETURNING -> PresUBlueLight
                            else -> textSecondary.copy(alpha = 0.15f)
                        }

                        val slotsRemaining = (jastiper.maxOrders - jastiper.currentOrders).coerceAtLeast(0)
                        val onCardClick = remember(jastiper, onViewDetail) { { onViewDetail(jastiper) } }
                        val onFocusClick = remember(jastiper, onFocusOnMap) { { onFocusOnMap(jastiper) } }
                        val onChatClick = remember(jastiper, onChat) { { onChat(jastiper) } }
                        val onRequestClick = remember(jastiper, onRequestJastip) { { onRequestJastip(jastiper) } }

                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = ExploreCardShape,
                            onClick = onCardClick,
                            testTag = "jastiper_card_${jastiper.id}"
                        ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Top Row: Avatar, Name, Rating, Status Badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassAvatar(
                                    name = jastiper.name,
                                    imageRes = avatarRes,
                                    photoUrl = jastiper.jastiperPhotoUrl,
                                    size = 48.dp,
                                    isOnline = true
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = jastiper.name,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp
                                            ),
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = PresUAmber,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "${jastiper.rating}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JastipKuFontFamilies.mono,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                ),
                                                color = textPrimary
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        GlassBadge(
                                            text = statusBadgeText,
                                            color = statusBadgeColor,
                                            backgroundColor = statusBadgeBg,
                                            hasDot = true
                                        )

                                        if (jastiper.batchMajor.isNotBlank()) {
                                            Text(
                                                text = "· ${jastiper.batchMajor}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Destination Row: Store icon + Heading To
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ExploreRowSmShape)
                                    .background(surfaceSecondary)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Store,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.explore_card_heading_to, jastiper.headingTo),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Slot & Biaya Info Row with tabular mono numbers
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ExploreRowSmShape)
                                    .background(if (isDark) Color(0x14FFFFFF) else JastipKuTokens.Colors.Light.canvasSubtle)
                                    .border(
                                        BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline),
                                        ExploreRowSmShape
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.explore_card_slot_detail_fmt,
                                        jastiper.currentOrders,
                                        jastiper.maxOrders,
                                        slotsRemaining
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (slotsRemaining > 0) PresUEmerald else textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.explore_card_fee, jastiper.jastipFee),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = accentColor,
                                    maxLines = 1
                                )
                            }

                            // Departure & Return estimates if present
                            if (jastiper.departureTime.isNotBlank() || jastiper.returnEstimate.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = textSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.explore_card_estimate_fmt,
                                            jastiper.departureTime,
                                            jastiper.returnEstimate
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Notes snippet if present
                            if (jastiper.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "\"${jastiper.notes}\"",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.sp,
                                        fontStyle = FontStyle.Italic
                                    ),
                                    color = textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = hairline, thickness = JastipKuTokens.Surface.hairlineWidth)
                            Spacer(modifier = Modifier.height(12.dp))

                            // Action Buttons Row: Radar focus, Chat, Titip Beli (44dp+ accessible height)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassButton(
                                    text = stringResource(R.string.explore_card_radar_btn),
                                    icon = if (isCompactPhone) null else {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.NearMe,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    },
                                    onClick = onFocusClick,
                                    variant = GlassButtonVariant.SECONDARY,
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .heightIn(min = 44.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                )

                                GlassButton(
                                    text = stringResource(R.string.common_chat),
                                    icon = if (isCompactPhone) null else {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.ChatBubbleOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    },
                                    onClick = onChatClick,
                                    variant = GlassButtonVariant.SECONDARY,
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .heightIn(min = 44.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                )

                                GlassButton(
                                    text = stringResource(R.string.explore_card_titip_btn),
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Default.ShoppingBag,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    onClick = onRequestClick,
                                    variant = GlassButtonVariant.PRIMARY,
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .heightIn(min = 44.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}
