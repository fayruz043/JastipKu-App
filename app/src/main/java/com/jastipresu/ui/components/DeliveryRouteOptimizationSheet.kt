package com.jastipresu.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.jastipresu.R
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.route.ConfirmedDeliveryStop
import com.jastipresu.domain.route.CoordinateAuditStatus
import com.jastipresu.domain.route.RouteCalculationSource
import com.jastipresu.domain.route.RouteCoordinate
import com.jastipresu.domain.route.UnconfirmedDeliveryStop
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.PresUAmber
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.PresUSkyBlue
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import com.jastipresu.viewmodel.DeliveryRouteUiState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryRouteOptimizationSheet(
    routeState: DeliveryRouteUiState,
    allOrders: List<JastipOrder>,
    onDismiss: () -> Unit,
    onGpsAcquiring: (isAcquiring: Boolean, note: String?) -> Unit,
    onGpsAcquired: (coordinate: RouteCoordinate, accuracyMeters: Double?, forceRecalculate: Boolean) -> Unit,
    onRecalculateClick: (latestCoordinate: RouteCoordinate?, accuracyMeters: Double?) -> Unit,
    onMoveStop: (orderId: String, direction: Int) -> Unit,
    onResetToOptimal: () -> Unit,
    onOpenOrderDetail: (JastipOrder) -> Unit,
    onChatBuyer: (buyerId: String, buyerName: String, orderId: String, photoUrl: String?) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else palette.hairlineBorder
    val cardBg = if (isDark) LiquidGlassSurface else Color.White

    var hasLocationPermission by remember {
        mutableStateOf(hasAnyLocationPermission(context))
    }

    fun requestCurrentGpsFix(forceRecalculate: Boolean) {
        if (!hasAnyLocationPermission(context)) {
            onGpsAcquiring(false, context.getString(R.string.route_permission_needed))
            return
        }
        onGpsAcquiring(true, null)
        fetchDeviceGpsLocation(
            context = context,
            onSuccess = { coord, acc ->
                if (forceRecalculate) {
                    onRecalculateClick(coord, acc)
                } else {
                    onGpsAcquired(coord, acc, false)
                }
            },
            onUnavailable = {
                onGpsAcquiring(false, context.getString(R.string.route_start_gps_unavailable))
                if (forceRecalculate) {
                    onRecalculateClick(null, null)
                }
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            requestCurrentGpsFix(forceRecalculate = false)
        } else {
            onGpsAcquiring(false, context.getString(R.string.route_permission_needed))
        }
    }

    LaunchedEffect(routeState.tripId, routeState.isAuthorized, hasLocationPermission) {
        if (!routeState.isAuthorized) return@LaunchedEffect
        hasLocationPermission = hasAnyLocationPermission(context)
        if (hasLocationPermission && routeState.startCoordinate == null) {
            requestCurrentGpsFix(forceRecalculate = false)
        }
    }

    val ordersById = remember(allOrders) { allOrders.associateBy { it.id } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) palette.surface else palette.canvasSubtle,
        shape = RoundedCornerShape(topStart = JastipKuTokens.Radius.sheet, topEnd = JastipKuTokens.Radius.sheet),
        modifier = Modifier.testTag("delivery_route_sheet")
    ) {
        ProvideJastipKuLocale {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = JastipKuTokens.Spacing.xl)
                    .padding(bottom = JastipKuTokens.Spacing.xxl)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isDark) PresUSkyBlue.copy(alpha = 0.16f) else PresUBlueLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AltRoute, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.route_sheet_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = textPrimary
                            )
                            Text(
                                text = routeState.destinationName.ifBlank { routeState.tripId },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceSecondary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.common_close),
                            tint = textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Access Guard Notice
                if (!routeState.isAuthorized) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                            .background(Color(0x22EF4444))
                            .border(BorderStroke(1.dp, Color(0x66EF4444)), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                            .padding(14.dp)
                            .testTag("route_access_denied_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.route_access_denied_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color(0xFFDC2626)
                            )
                            Text(
                                text = stringResource(R.string.route_access_denied_desc),
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                    }
                    return@ProvideJastipKuLocale
                }

                // Travel efficiency disclaimer (honest phrasing, no fuel savings promise)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(JastipKuTokens.Radius.sm))
                        .background(palette.accentSoft)
                        .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, accentColor.copy(alpha = 0.25f)), RoundedCornerShape(JastipKuTokens.Radius.sm))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.route_efficiency_disclaimer),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                            color = textPrimary
                        )
                    }
                }

                // Start GPS Card + Permission / Recalculate Controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                        .background(cardBg)
                        .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (routeState.startCoordinate != null) Icons.Default.GpsFixed else Icons.Default.MyLocation,
                                    contentDescription = null,
                                    tint = if (routeState.startCoordinate != null) PresUEmerald else PresUAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.route_start_gps_label),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                        color = textPrimary
                                    )
                                    val coord = routeState.startCoordinate
                                    val acc = routeState.startAccuracyMeters
                                    val subtitleText = when {
                                        !hasLocationPermission -> stringResource(R.string.route_permission_needed)
                                        routeState.isAcquiringGps -> stringResource(R.string.route_start_gps_acquiring)
                                        coord != null && acc != null -> stringResource(
                                            R.string.route_start_gps_coords_fmt,
                                            String.format(Locale.US, "%.5f, %.5f", coord.latitude, coord.longitude),
                                            acc.roundToInt()
                                        )
                                        coord != null -> stringResource(
                                            R.string.route_start_gps_no_acc_fmt,
                                            String.format(Locale.US, "%.5f, %.5f", coord.latitude, coord.longitude)
                                        )
                                        else -> routeState.gpsStatusNote ?: stringResource(R.string.route_start_gps_unavailable)
                                    }
                                    Text(
                                        text = subtitleText,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = if (coord != null) JastipKuFontFamilies.mono else JastipKuFontFamilies.primary,
                                            fontSize = 11.sp
                                        ),
                                        color = textSecondary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!hasLocationPermission) {
                                Button(
                                    onClick = {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PresUBlue),
                                    shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("route_grant_gps_button")
                                ) {
                                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.route_allow_gps_btn), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            } else {
                                Button(
                                    onClick = { requestCurrentGpsFix(forceRecalculate = true) },
                                    enabled = !routeState.isCalculatingRoute && !routeState.isAcquiringGps,
                                    colors = ButtonDefaults.buttonColors(containerColor = PresUBlue),
                                    shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("route_recalculate_button")
                                ) {
                                    if (routeState.isCalculatingRoute || routeState.isAcquiringGps) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.route_recalculating_btn), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.route_recalculate_btn), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                val displayStops = routeState.computedRoute?.orderedStops ?: routeState.confirmedStops

                // Map + Route Summary when confirmed stops and start GPS are ready
                val startCoord = routeState.startCoordinate
                if (startCoord != null && displayStops.isNotEmpty()) {
                    DeliveryRouteMapView(
                        startCoordinate = startCoord,
                        orderedStops = displayStops,
                        computedRoute = routeState.computedRoute,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(235.dp)
                    )

                    routeState.computedRoute?.let { computed ->
                        val isOfflineFallback = computed.calculationSource == RouteCalculationSource.OFFLINE_DIRECT_FALLBACK
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                                .background(
                                    if (isOfflineFallback) Color(0x22F59E0B)
                                    else if (isDark) PresUEmerald.copy(alpha = 0.14f) else PresUEmeraldLight
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (isOfflineFallback) PresUAmber.copy(alpha = 0.5f) else PresUEmerald.copy(alpha = 0.4f)
                                    ),
                                    RoundedCornerShape(JastipKuTokens.Radius.cardCompact)
                                )
                                .padding(12.dp)
                                .testTag("route_summary_banner")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!isOfflineFallback && computed.totalDistanceMeters != null && computed.totalDurationSeconds != null) {
                                    val distLabel = formatDistanceLabel(computed.totalDistanceMeters)
                                    val mins = (computed.totalDurationSeconds / 60.0).roundToInt()
                                    Text(
                                        text = if (mins >= 1) {
                                            stringResource(R.string.route_summary_osrm_fmt, distLabel, mins, displayStops.size)
                                        } else {
                                            stringResource(R.string.route_summary_osrm_under_min_fmt, distLabel, displayStops.size)
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        color = if (isDark) PresUEmerald else Color(0xFF065F46)
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.route_summary_offline_fallback),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        ),
                                        color = if (isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.route_summary_offline_direct_fmt,
                                            formatDistanceLabel(computed.totalDirectDistanceMeters)
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JastipKuFontFamilies.mono, fontSize = 11.sp),
                                        color = textSecondary
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.route_open_trip_note),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = textSecondary
                                )

                                if (computed.isManualOrder) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        GlassBadge(
                                            text = stringResource(R.string.route_manual_order_badge),
                                            color = accentColor,
                                            backgroundColor = palette.accentSoft,
                                            hasDot = false
                                        )
                                        TextButton(
                                            onClick = onResetToOptimal,
                                            modifier = Modifier
                                                .heightIn(min = 40.dp)
                                                .testTag("route_reset_optimal_button")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.route_reset_optimal_btn),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Confirmed Ordered Stops
                if (displayStops.isNotEmpty()) {
                    displayStops.forEachIndexed { index, stop ->
                        DeliveryStopCard(
                            sequenceNumber = index + 1,
                            stop = stop,
                            canMoveUp = index > 0 && !routeState.isCalculatingRoute,
                            canMoveDown = index < displayStops.lastIndex && !routeState.isCalculatingRoute,
                            isOfflineMode = routeState.computedRoute?.calculationSource == RouteCalculationSource.OFFLINE_DIRECT_FALLBACK,
                            onMoveUp = { onMoveStop(stop.orderId, -1) },
                            onMoveDown = { onMoveStop(stop.orderId, +1) },
                            onOpenDetail = {
                                ordersById[stop.orderId]?.let(onOpenOrderDetail)
                            },
                            onChatBuyer = {
                                onChatBuyer(stop.buyerId, stop.buyerName, stop.orderId, stop.buyerPhotoUrl)
                            }
                        )
                    }

                    Text(
                        text = stringResource(R.string.route_manual_handover_note),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = textSecondary
                    )
                } else if (routeState.unconfirmedStops.isEmpty()) {
                    // Empty ready state
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                            .background(cardBg)
                            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                            .padding(16.dp)
                            .testTag("route_empty_ready_state")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.route_empty_ready_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = textPrimary
                            )
                            Text(
                                text = stringResource(R.string.route_empty_ready_desc),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                color = textSecondary
                            )
                        }
                    }
                }

                // Non-ready orders skipped info
                if (routeState.nonReadyActiveCount > 0) {
                    Text(
                        text = stringResource(R.string.route_non_ready_skipped_fmt, routeState.nonReadyActiveCount),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = textSecondary,
                        modifier = Modifier.testTag("route_non_ready_skipped_notice")
                    )
                }

                // Unconfirmed Stops Section (NO fabricated pins!)
                if (routeState.unconfirmedStops.isNotEmpty()) {
                    HorizontalDivider(color = hairline, thickness = JastipKuTokens.Surface.hairlineWidth)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("route_unconfirmed_section")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = PresUAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.route_unconfirmed_section_title_fmt, routeState.unconfirmedStops.size),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                                color = if (isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
                            )
                        }
                        Text(
                            text = stringResource(R.string.route_unconfirmed_section_desc),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 16.sp),
                            color = textSecondary
                        )

                        routeState.unconfirmedStops.forEach { unconfirmed ->
                            UnconfirmedDeliveryStopCard(
                                stop = unconfirmed,
                                onChatBuyer = {
                                    onChatBuyer(
                                        unconfirmed.buyerId,
                                        unconfirmed.buyerName,
                                        unconfirmed.orderId,
                                        unconfirmed.buyerPhotoUrl
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryStopCard(
    sequenceNumber: Int,
    stop: ConfirmedDeliveryStop,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isOfflineMode: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onOpenDetail: () -> Unit,
    onChatBuyer: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else palette.hairlineBorder
    val cardBg = if (isDark) LiquidGlassSurface else Color.White

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
            .background(cardBg)
            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
            .padding(12.dp)
            .testTag("route_stop_card_${stop.orderId}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(PresUBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$sequenceNumber",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JastipKuFontFamilies.mono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stop.buyerName.ifBlank { stringResource(R.string.orders_fallback_buyer) },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "#${stop.orderId} · ${stop.quantity}x ${stop.itemName}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Manual reorder controls (min 48dp accessible target via Row or IconButtons)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("route_move_up_${stop.orderId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.route_move_up_desc),
                            tint = if (canMoveUp) accentColor else textSecondary.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("route_move_down_${stop.orderId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.route_move_down_desc),
                            tint = if (canMoveDown) accentColor else textSecondary.copy(alpha = 0.35f)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stop.addressLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                    color = accentColor
                )
                Text(
                    text = stop.fullAddress,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = textPrimary
                )
                if (stop.landmark.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.address_landmark_prefix, stop.landmark),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = textSecondary
                    )
                }
            }

            // Honest leg metric + quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val legText = when {
                    !isOfflineMode && stop.legDistanceMeters != null && stop.legDurationSeconds != null -> {
                        val d = formatDistanceLabel(stop.legDistanceMeters)
                        val m = (stop.legDurationSeconds / 60.0).roundToInt()
                        if (m >= 1) stringResource(R.string.route_leg_osrm_fmt, d, m)
                        else stringResource(R.string.route_leg_osrm_under_min_fmt, d)
                    }
                    stop.directDistanceFromPreviousMeters != null -> {
                        stringResource(
                            R.string.route_leg_direct_only_fmt,
                            formatDistanceLabel(stop.directDistanceFromPreviousMeters)
                        )
                    }
                    else -> ""
                }
                if (legText.isNotBlank()) {
                    Text(
                        text = legText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JastipKuFontFamilies.mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = if (!isOfflineMode && stop.legDurationSeconds != null) PresUEmerald else PresUAmber,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onChatBuyer,
                        shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.common_chat), fontSize = 11.sp, color = textPrimary)
                    }
                    OutlinedButton(
                        onClick = onOpenDetail,
                        shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, accentColor.copy(alpha = 0.5f)),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Text(stringResource(R.string.route_open_detail_btn), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnconfirmedDeliveryStopCard(
    stop: UnconfirmedDeliveryStop,
    onChatBuyer: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else palette.hairlineBorder

    val reasonText = when (stop.auditStatus) {
        CoordinateAuditStatus.MISSING_DELIVERY_SNAPSHOT -> stringResource(R.string.route_unconfirmed_reason_snapshot)
        CoordinateAuditStatus.MISSING_COORDINATES -> stringResource(R.string.route_unconfirmed_reason_coords)
        CoordinateAuditStatus.INVALID_COORDINATES -> stringResource(R.string.route_unconfirmed_reason_invalid)
        CoordinateAuditStatus.CONFIRMED_SNAPSHOT -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
            .background(if (isDark) Color(0x1FF59E0B) else Color(0xFFFEF3C7))
            .border(BorderStroke(1.dp, PresUAmber.copy(alpha = 0.45f)), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
            .padding(12.dp)
            .testTag("route_unconfirmed_stop_card_${stop.orderId}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.LocationOff, contentDescription = null, tint = PresUAmber, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = "${stop.buyerName.ifBlank { stringResource(R.string.orders_fallback_buyer) }} · #${stop.orderId}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = textPrimary
                        )
                        Text(
                            text = "${stop.quantity}x ${stop.itemName} · ${stop.addressLabel}",
                            fontSize = 11.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (stop.fullAddress.isNotBlank()) {
                Text(stop.fullAddress, fontSize = 11.sp, color = textPrimary)
            }
            Text(
                text = reasonText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
            )
            OutlinedButton(
                onClick = onChatBuyer,
                shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .testTag("route_confirm_location_chat_${stop.orderId}")
            ) {
                Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.route_confirm_location_chat_btn), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
            }
        }
    }
}

private fun hasAnyLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
}

private fun fetchDeviceGpsLocation(
    context: Context,
    onSuccess: (coordinate: RouteCoordinate, accuracyMeters: Double?) -> Unit,
    onUnavailable: () -> Unit,
) {
    try {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { fresh: Location? ->
                val coord = fresh?.let { RouteCoordinate(it.latitude, it.longitude) }?.takeIf { it.isValid() }
                if (fresh != null && coord != null) {
                    onSuccess(coord, if (fresh.hasAccuracy()) fresh.accuracy.toDouble() else null)
                } else {
                    fused.lastLocation
                        .addOnSuccessListener { cached: Location? ->
                            val cachedCoord = cached?.let { RouteCoordinate(it.latitude, it.longitude) }?.takeIf { it.isValid() }
                            if (cached != null && cachedCoord != null) {
                                onSuccess(cachedCoord, if (cached.hasAccuracy()) cached.accuracy.toDouble() else null)
                            } else {
                                onUnavailable()
                            }
                        }
                        .addOnFailureListener { onUnavailable() }
                }
            }
            .addOnFailureListener {
                fused.lastLocation
                    .addOnSuccessListener { cached: Location? ->
                        val cachedCoord = cached?.let { RouteCoordinate(it.latitude, it.longitude) }?.takeIf { it.isValid() }
                        if (cached != null && cachedCoord != null) {
                            onSuccess(cachedCoord, if (cached.hasAccuracy()) cached.accuracy.toDouble() else null)
                        } else {
                            onUnavailable()
                        }
                    }
                    .addOnFailureListener { onUnavailable() }
            }
    } catch (_: SecurityException) {
        onUnavailable()
    }
}

private fun formatDistanceLabel(meters: Double): String {
    return if (meters >= 1000.0) {
        String.format(Locale.US, "%.1f km", meters / 1000.0)
    } else {
        "${meters.roundToInt().coerceAtLeast(1)} m"
    }
}
