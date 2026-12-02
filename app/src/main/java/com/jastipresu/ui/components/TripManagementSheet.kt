package com.jastipresu.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.location.LocationServices
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.data.util.LocaleFormatUtils
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.JastiperTrip
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextPrimaryLight
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LiquidTextSecondaryLight
import com.jastipresu.ui.theme.LocalAppLanguage
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageTripSheet(
    trip: JastiperTrip,
    orders: List<JastipOrder> = emptyList(),
    onDismiss: () -> Unit,
    onUpdateStatus: (TripStatus) -> Unit,
    onToggleLocationSharing: (Boolean) -> Unit,
    onUpdateOrderStatus: ((orderId: String, newStatus: OrderStatus) -> Unit)? = null,
    onDeleteTrip: ((tripId: String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val cardBg = if (isDark) Color(0xCC132644) else Color.White
    val cardBorder = if (isDark) LiquidGlassBorder else Color(0xFFE2EAF4)

    var currentStatus by remember { mutableStateOf(trip.status) }
    var showStatusModal by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) LiquidGlassSurface else Color(0xFFF7FAFD),
        modifier = Modifier.testTag("manage_trip_sheet")
    ) {
        ProvideJastipKuLocale {
        val formattingLocale = LocalAppLanguage.current.toFormattingLocale()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // HEADER: Back button | "Trip Saya" | "Sedang Berlangsung" Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFEFF4FA))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = stringResource(R.string.trip_manage_my_trip_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = textPrimary
                    )
                }

                GlassBadge(
                    text = stringResource(R.string.trip_manage_ongoing_badge),
                    color = PresUEmerald,
                    backgroundColor = PresUEmeraldLight
                )
            }

            // DESTINATION CARD
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else PresUBlueLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Store,
                            contentDescription = null,
                            tint = PresUBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = trip.destinationName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = textPrimary
                        )
                        Text(
                            text = stringResource(R.string.trip_manage_area_subtitle),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = textSecondary
                        )
                    }
                }
            }

            // TRIP STATUS STEPPER (En Route -> At Destination -> Returning)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color(0x33000000) else Color(0xFFEFF4FA))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val stepList = listOf(
                    TripStatus.EN_ROUTE,
                    TripStatus.AT_DESTINATION,
                    TripStatus.RETURNING
                )

                stepList.forEach { status ->
                    val isSelected = currentStatus == status
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) PresUBlue else Color.Transparent)
                            .clickable {
                                currentStatus = status
                                onUpdateStatus(status)
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = status.localizedDisplayName(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = if (isSelected) Color.White else textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // INTERACTIVE ROUTE MAP CARD
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_radar_map),
                    contentDescription = stringResource(R.string.trip_manage_route_map_desc),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Overlay pill on map
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.9f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.trip_manage_route_from_pu_fmt, trip.destinationName),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = PresUBlue
                    )
                }
            }

            // STATS INFO (Dynamic Capacity Progress, Estimasi Kembali, Estimasi Total Jastip Fee)
            val safeMaxOrders = trip.maxOrders.coerceAtLeast(1)
            val capacityRatio = (trip.currentOrdersCount.toFloat() / safeMaxOrders).coerceIn(0f, 1f)
            val capacityPercent = (capacityRatio * 100).toInt()
            val perOrderFeeIdr = AccountMediaUtils.parseRupiahAmount(trip.jastipFee, 5000L)
            val estimatedTotalFeeIdr = if (orders.isNotEmpty()) {
                orders.filter { !it.status.isTerminal || it.status == OrderStatus.COMPLETED }
                    .sumOf { AccountMediaUtils.parseRupiahAmount(it.jastipFee, perOrderFeeIdr) }
            } else {
                trip.currentOrdersCount.toLong() * perOrderFeeIdr
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Capacity Progress
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.home_order_capacity_label),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = textSecondary
                            )
                            Text(
                                text = stringResource(
                                    R.string.trip_manage_capacity_ratio_pct_fmt,
                                    trip.currentOrdersCount,
                                    safeMaxOrders,
                                    capacityPercent
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = textPrimary
                            )
                        }

                        LinearProgressIndicator(
                            progress = { capacityRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = PresUEmerald,
                            trackColor = if (isDark) Color.White.copy(alpha = 0.1f) else Color(0xFFE2EAF4)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.jastiper_detail_eta),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = textSecondary
                        )
                        Text(
                            text = trip.returnEstimate.ifBlank { stringResource(R.string.trip_manage_waiting_update) },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = textPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Sell,
                                contentDescription = null,
                                tint = PresUBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.trip_manage_fee_label_fmt, trip.jastipFee),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = textSecondary
                            )
                        }
                        Text(
                            text = LocaleFormatUtils.formatIdr(estimatedTotalFeeIdr, formattingLocale),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = PresUBlue
                        )
                    }
                }
            }

            // PESANAN SAAT INI SECTION
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.trip_manage_current_orders_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                        color = textPrimary
                    )
                    Text(
                        text = "${stringResource(R.string.common_see_all)} >",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                        color = PresUBlue
                    )
                }

                if (orders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(cardBg)
                            .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(20.dp))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.trip_manage_empty_orders),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = textSecondary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        orders.forEach { orderItem ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(cardBg)
                                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(20.dp))
                                    .padding(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${orderItem.quantity}x ${orderItem.itemName}",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                ),
                                                color = textPrimary
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.trip_manage_order_meta_fmt,
                                                    orderItem.buyerName,
                                                    orderItem.effectiveDeliveryTitle
                                                ),
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = textSecondary
                                            )
                                        }

                                        GlassBadge(
                                            text = orderItem.status.localizedDisplayName(),
                                            color = when (orderItem.status) {
                                                OrderStatus.PENDING -> PresUBlue
                                                OrderStatus.ACCEPTED -> PresUEmerald
                                                OrderStatus.SHOPPING -> PresUEmerald
                                                OrderStatus.COMPLETED -> PresUEmerald
                                                else -> Color.Gray
                                            },
                                            backgroundColor = when (orderItem.status) {
                                                OrderStatus.PENDING -> PresUBlueLight
                                                OrderStatus.ACCEPTED -> PresUEmeraldLight
                                                OrderStatus.SHOPPING -> PresUEmeraldLight
                                                OrderStatus.COMPLETED -> PresUEmeraldLight
                                                else -> Color.LightGray.copy(alpha = 0.3f)
                                            }
                                        )
                                    }

                                    // Action buttons for Jastiper to Accept or Reject pending requests
                                    if (orderItem.status == OrderStatus.PENDING && onUpdateOrderStatus != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color(0xFFFFECEB))
                                                    .clickable { onUpdateOrderStatus(orderItem.id, OrderStatus.REJECTED) }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.trip_manage_reject_request_btn),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFC00010)
                                                    )
                                                )
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(PresUEmerald)
                                                    .clickable { onUpdateOrderStatus(orderItem.id, OrderStatus.ACCEPTED) }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.order_detail_action_accept),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                )
                                            }
                                        }
                                    } else if (orderItem.status == OrderStatus.ACCEPTED && onUpdateOrderStatus != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(PresUBlueLight)
                                                .clickable { onUpdateOrderStatus(orderItem.id, OrderStatus.SHOPPING) }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.trip_manage_start_item_btn),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = PresUBlue
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // BOTTOM CTA BUTTON: [ Kelola Trip ]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(PresUBlue)
                    .clickable {
                        // Cycles to next status
                        val nextStatus = when (currentStatus) {
                            TripStatus.EN_ROUTE -> TripStatus.AT_DESTINATION
                            TripStatus.AT_DESTINATION -> TripStatus.RETURNING
                            TripStatus.RETURNING -> TripStatus.COMPLETED
                            else -> TripStatus.AT_DESTINATION
                        }
                        currentStatus = nextStatus
                        onUpdateStatus(nextStatus)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (currentStatus) {
                        TripStatus.EN_ROUTE -> stringResource(R.string.trip_manage_cta_arrived_fmt, trip.destinationName)
                        TripStatus.AT_DESTINATION -> stringResource(R.string.trip_manage_cta_returning)
                        TripStatus.RETURNING -> stringResource(R.string.trip_manage_cta_complete)
                        else -> stringResource(R.string.trip_manage_cta_update)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            // Hapus Trip Button (available only if owner and currentOrdersCount == 0 or completed/cancelled)
            if (onDeleteTrip != null && (trip.currentOrdersCount == 0 || !trip.status.isActive)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(Color(0xFFFFECEB))
                        .clickable {
                            onDeleteTrip(trip.id)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.trip_manage_delete_cancel_btn),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC00010)
                        )
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTripSheet(
    defaultJastipFee: String = "Rp 5.000",
    onDismiss: () -> Unit,
    onCreateTrip: (
        destinationId: String,
        destinationName: String,
        departureEstimate: String,
        returnEstimate: String,
        maxOrders: Int,
        jastipFee: String,
        notes: String,
        enableLocationSharing: Boolean
    ) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val cardBorder = if (isDark) LiquidGlassBorder else Color(0xFFE2EAF4)

    // 3 Destination Options: 0 = Current Location (GPS), 1 = Select on Map, 2 = Enter Address
    var destMode by remember { mutableIntStateOf(0) }

    // GPS State
    var gpsLat by remember { mutableDoubleStateOf(-6.3156) }
    var gpsLng by remember { mutableDoubleStateOf(107.1706) }
    var gpsAddressName by remember {
        mutableStateOf(
            AppLocaleManager.getString(
                R.string.trip_create_gps_default_name,
                "President University Cikarang (GPS)"
            )
        )
    }
    var isFetchingGps by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            isFetchingGps = true
            try {
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    isFetchingGps = false
                    if (loc != null) {
                        gpsLat = loc.latitude
                        gpsLng = loc.longitude
                        gpsAddressName = AppLocaleManager.getString(
                            R.string.trip_create_gps_coords_fmt,
                            "GPS: Lat %1\$s, Lng %2\$s",
                            String.format(Locale.US, "%.4f", loc.latitude),
                            String.format(Locale.US, "%.4f", loc.longitude)
                        )
                    }
                }.addOnFailureListener {
                    isFetchingGps = false
                }
            } catch (e: SecurityException) {
                isFetchingGps = false
            }
        }
    }

    // Map Pin State
    var mapLat by remember { mutableDoubleStateOf(-6.3156) }
    var mapLng by remember { mutableDoubleStateOf(107.1706) }
    var mapPlaceName by remember {
        mutableStateOf(
            AppLocaleManager.getString(
                R.string.trip_create_map_default_name,
                "Titik Peta Custom Cikarang"
            )
        )
    }

    // Manual Address State
    var manualAddressInput by remember { mutableStateOf("") }

    var departureTime by remember {
        mutableStateOf(
            AppLocaleManager.getString(
                R.string.trip_create_depart_default_time,
                "Hari ini, 13:00"
            )
        )
    }
    var returnTime by remember {
        mutableStateOf(
            AppLocaleManager.getString(
                R.string.trip_create_return_default_time,
                "Hari ini, 18:00"
            )
        )
    }
    var maxOrders by remember { mutableIntStateOf(5) }
    val initialFeeDigits = remember(defaultJastipFee) {
        AccountMediaUtils.parseRupiahAmount(defaultJastipFee, 5000L).toString()
    }
    var jastipFeeDigits by remember(initialFeeDigits) { mutableStateOf(initialFeeDigits) }
    var notes by remember {
        mutableStateOf(
            AppLocaleManager.getString(
                R.string.trip_create_notes_default,
                "Bisa titip makanan, minuman, dan barang retail. Chat dulu ya! 😊"
            )
        )
    }
    var locationSharing by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) LiquidGlassSurface else Color(0xFFF7FAFD),
        modifier = Modifier.testTag("create_trip_sheet")
    ) {
        ProvideJastipKuLocale {
        val formattingLocale = LocalAppLanguage.current.toFormattingLocale()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFEFF4FA))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = stringResource(R.string.trip_create_short_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = textPrimary
                    )
                    Text(
                        text = stringResource(R.string.trip_create_short_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = textSecondary
                    )
                }
            }

            // DESTINATION SELECTION TABS / OPTIONS
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.trip_create_dest_method_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = textPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tabs = listOf(
                        stringResource(R.string.trip_create_method_gps),
                        stringResource(R.string.trip_create_method_map),
                        stringResource(R.string.trip_create_method_manual)
                    )
                    tabs.forEachIndexed { index, title ->
                        val isSelected = destMode == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) PresUBlue else (if (isDark) Color(0x33000000) else Color.White))
                                .border(BorderStroke(1.dp, if (isSelected) PresUBlue else cardBorder), RoundedCornerShape(12.dp))
                                .clickable { destMode = index }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) Color.White else textPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // CONTENT FOR SELECTED DESTINATION MODE
                when (destMode) {
                    0 -> {
                        // Current Location (GPS)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDark) Color(0x33000000) else Color.White)
                                .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(14.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = null,
                                    tint = PresUBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = gpsAddressName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = textPrimary
                                )
                            }
                            GlassButton(
                                text = stringResource(
                                    if (isFetchingGps) R.string.trip_create_detecting_gps
                                    else R.string.trip_create_refresh_gps_btn
                                ),
                                variant = GlassButtonVariant.SECONDARY,
                                onClick = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    1 -> {
                        // Select on Map
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDark) Color(0x33000000) else Color.White)
                                .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(14.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = null,
                                    tint = PresUBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = mapPlaceName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = textPrimary
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.trip_create_coords_label_fmt,
                                    String.format(Locale.US, "%.4f", mapLat),
                                    String.format(Locale.US, "%.4f", mapLng)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = textSecondary
                            )
                            GlassButton(
                                text = stringResource(R.string.trip_create_pick_map_btn),
                                variant = GlassButtonVariant.SECONDARY,
                                onClick = {
                                    mapLat = -6.3156 + (Math.random() - 0.5) * 0.05
                                    mapLng = 107.1706 + (Math.random() - 0.5) * 0.05
                                    mapPlaceName = AppLocaleManager.getString(
                                        R.string.trip_create_map_custom_dest_fmt,
                                        "Destinasi Peta Custom (%1\$s, %2\$s)",
                                        String.format(Locale.US, "%.3f", mapLat),
                                        String.format(Locale.US, "%.3f", mapLng)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    else -> {
                        // Enter Address
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDark) Color(0x33000000) else Color.White)
                                .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(14.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = PresUBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.trip_create_manual_prompt),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = textPrimary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isDark) Color(0x22FFFFFF) else Color(0xFFF0F4FA))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                BasicTextField(
                                    value = manualAddressInput,
                                    onValueChange = { manualAddressInput = it },
                                    textStyle = TextStyle(color = textPrimary, fontSize = 14.sp),
                                    cursorBrush = SolidColor(PresUBlue),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { innerTextField ->
                                        if (manualAddressInput.isBlank()) {
                                            Text(
                                                text = stringResource(R.string.trip_create_manual_hint),
                                                style = TextStyle(color = textSecondary, fontSize = 13.sp)
                                            )
                                        }
                                        innerTextField()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // TRIP FEE CONFIG FIELD (Prefilled from Jastiper defaultJastipFee)
            val feeValidation = remember(jastipFeeDigits) {
                AccountMediaUtils.validateJastipFeeInput(jastipFeeDigits)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.trip_create_fee_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = textPrimary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDark) Color(0x33000000) else Color.White)
                        .border(BorderStroke(1.dp, if (feeValidation.isFailure) Color(0xFFEF4444) else cardBorder), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rp",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = PresUBlue
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicTextField(
                            value = jastipFeeDigits,
                            onValueChange = { input ->
                                jastipFeeDigits = input.filter { it.isDigit() }.take(7)
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(PresUBlue),
                            modifier = Modifier.weight(1f)
                        )
                        if (feeValidation.isSuccess) {
                            Text(
                                text = LocaleFormatUtils.formatIdr(feeValidation.getOrThrow(), formattingLocale),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PresUEmerald
                            )
                        }
                    }
                }
                feeValidation.exceptionOrNull()?.message?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Color(0xFFEF4444)
                    )
                }
            }

            // SUBMIT BUTTON
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (feeValidation.isSuccess) PresUBlue else PresUBlue.copy(alpha = 0.4f))
                    .clickable(enabled = feeValidation.isSuccess) {
                        val finalDestName = when (destMode) {
                            0 -> gpsAddressName
                            1 -> mapPlaceName
                            else -> manualAddressInput.ifBlank {
                                AppLocaleManager.getString(
                                    R.string.trip_create_manual_fallback,
                                    "Destinasi Kustom Cikarang"
                                )
                            }
                        }
                        val finalDestId = "trip_dest_${System.currentTimeMillis()}"
                        val formattedFee = LocaleFormatUtils.formatIdr(feeValidation.getOrThrow(), formattingLocale)

                        onCreateTrip(
                            finalDestId,
                            finalDestName,
                            departureTime,
                            returnTime,
                            maxOrders,
                            formattedFee,
                            notes,
                            locationSharing
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.trip_create_open_new_btn),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    ),
                    color = Color.White
                )
            }
        }
        }
    }
}
