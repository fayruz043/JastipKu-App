package com.jastipresu.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Build
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.PresURose
import com.jastipresu.ui.theme.PresUSkyBlue
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import java.util.Locale
import kotlin.coroutines.resume

@Composable
fun SavedAddressesSection(
    addresses: List<UserAddress>,
    isSaving: Boolean,
    onAddClick: () -> Unit,
    onEditClick: (UserAddress) -> Unit,
    onDeleteClick: (String) -> Unit,
    onSetPrimaryClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    var pendingDeleteAddress by remember { mutableStateOf<UserAddress?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("saved_addresses_section"),
        verticalArrangement = Arrangement.spacedBy(JastipKuTokens.Spacing.md)
    ) {
        GlassSectionHeader(
            title = stringResource(R.string.address_section_title),
            actionText = if (addresses.isNotEmpty()) {
                stringResource(R.string.address_count_badge, addresses.size)
            } else null
        )

        if (addresses.isEmpty()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge),
                testTag = "saved_addresses_empty_card"
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(JastipKuTokens.Spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(JastipKuTokens.Spacing.md)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(palette.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.HomeWork,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.address_empty_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = FontWeight.Bold
                        ),
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.address_empty_desc),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        ),
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )
                    GlassButton(
                        text = stringResource(R.string.address_add_first_btn),
                        onClick = onAddClick,
                        enabled = !isSaving,
                        variant = GlassButtonVariant.PRIMARY,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = JastipKuTokens.Surface.minTouchTarget),
                        testTag = "add_address_button"
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(JastipKuTokens.Spacing.md)) {
                addresses.forEach { address ->
                    key(address.id) {
                        SavedAddressCard(
                            address = address,
                            isSaving = isSaving,
                            onEditClick = { onEditClick(address) },
                            onDeleteClick = { pendingDeleteAddress = address },
                            onSetPrimaryClick = { onSetPrimaryClick(address.id) }
                        )
                    }
                }

                GlassButton(
                    text = stringResource(R.string.address_add_new_btn),
                    onClick = onAddClick,
                    enabled = !isSaving,
                    variant = GlassButtonVariant.SECONDARY,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = JastipKuTokens.Surface.minTouchTarget),
                    testTag = "add_address_button"
                )
            }
        }
    }

    pendingDeleteAddress?.let { target ->
        JastipKuAlertDialog(
            onDismissRequest = { if (!isSaving) pendingDeleteAddress = null },
            containerColor = palette.surface,
            shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
            title = {
                Text(
                    text = stringResource(R.string.address_delete_dialog_title, target.label),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.address_delete_dialog_desc),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    ),
                    color = textSecondary
                )
            },
            confirmButton = {
                GlassButton(
                    text = stringResource(R.string.address_delete_confirm_btn),
                    variant = GlassButtonVariant.DANGER,
                    onClick = {
                        val idToDelete = target.id
                        pendingDeleteAddress = null
                        onDeleteClick(idToDelete)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    testTag = "confirm_delete_address_${target.id}"
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteAddress = null },
                    modifier = Modifier.heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                ) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        fontFamily = JastipKuFontFamilies.primary,
                        color = textSecondary
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedAddressCard(
    address: UserAddress,
    isSaving: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSetPrimaryClick: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge),
        borderColor = if (address.isPrimary) palette.accent.copy(alpha = 0.5f) else palette.hairlineBorder,
        testTag = "address_card_${address.id}"
    ) {
        Column(
            modifier = Modifier.padding(JastipKuTokens.Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(JastipKuTokens.Spacing.sm)
        ) {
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
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (address.isPrimary) PresUEmeraldLight else palette.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = if (address.isPrimary) PresUEmerald else palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = address.label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (address.isPrimary) {
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassBadge(
                        text = stringResource(R.string.address_primary_badge),
                        color = PresUEmerald,
                        backgroundColor = PresUEmeraldLight,
                        hasDot = true
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = textSecondary, modifier = Modifier.size(14.dp))
                Text(
                    text = address.recipientName,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (address.phoneNumber.isNotBlank()) {
                    Text(
                        text = "· ${address.phoneNumber}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.mono,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = address.fullAddress,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JastipKuFontFamilies.primary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                ),
                color = textSecondary
            )

            if (address.landmark.isNotBlank()) {
                Text(
                    text = stringResource(R.string.address_landmark_prefix, address.landmark),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.accent
                )
            }

            address.formatCoordinates()?.let { coordText ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(JastipKuTokens.Radius.xs))
                        .background(palette.surfaceSecondary)
                        .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, palette.hairlineBorderSubtle), RoundedCornerShape(JastipKuTokens.Radius.xs))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.GpsFixed, contentDescription = null, tint = PresUEmerald, modifier = Modifier.size(13.dp))
                    Text(
                        text = stringResource(R.string.address_gps_prefix, coordText),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JastipKuFontFamilies.mono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = textSecondary
                    )
                }
            }

            HorizontalDivider(
                thickness = JastipKuTokens.Surface.hairlineWidth,
                color = palette.hairlineBorderSubtle
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JastipKuTokens.Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(JastipKuTokens.Spacing.sm)
            ) {
                if (!address.isPrimary) {
                    OutlinedButton(
                        onClick = onSetPrimaryClick,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, palette.accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .heightIn(min = 44.dp)
                            .testTag("set_primary_address_${address.id}")
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.address_set_primary_btn),
                            fontFamily = JastipKuFontFamilies.compact,
                            color = palette.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                OutlinedButton(
                    onClick = onEditClick,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, palette.hairlineBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .heightIn(min = 44.dp)
                        .testTag("edit_address_${address.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.address_edit_desc), tint = textPrimary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.address_edit_btn),
                        fontFamily = JastipKuFontFamilies.compact,
                        color = textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onDeleteClick,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, PresURose.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .heightIn(min = 44.dp)
                        .testTag("delete_address_${address.id}")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.address_delete_desc), tint = PresURose, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.address_delete_btn),
                        fontFamily = JastipKuFontFamilies.compact,
                        color = PresURose,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddressEditorSheet(
    editingAddress: UserAddress?,
    defaultRecipientName: String = "",
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        label: String,
        recipientName: String,
        phoneNumber: String,
        fullAddress: String,
        landmark: String,
        latitude: Double?,
        longitude: Double?,
        isPrimary: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    val cardBorder = palette.hairlineBorder

    var label by remember(editingAddress?.id) { mutableStateOf(editingAddress?.label ?: "") }
    var recipientName by remember(editingAddress?.id) {
        mutableStateOf(editingAddress?.recipientName?.ifBlank { defaultRecipientName } ?: defaultRecipientName)
    }
    var phoneNumber by remember(editingAddress?.id) { mutableStateOf(editingAddress?.phoneNumber ?: "") }
    var fullAddress by remember(editingAddress?.id) { mutableStateOf(editingAddress?.fullAddress ?: "") }
    var landmark by remember(editingAddress?.id) { mutableStateOf(editingAddress?.landmark ?: "") }
    var latitude by remember(editingAddress?.id) { mutableStateOf(editingAddress?.latitude) }
    var longitude by remember(editingAddress?.id) { mutableStateOf(editingAddress?.longitude) }
    var isPrimary by remember(editingAddress?.id) { mutableStateOf(editingAddress?.isPrimary ?: false) }

    var showMapPicker by remember { mutableStateOf(false) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsStatusText by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    fun fetchCurrentGpsLocation() {
        isFetchingGps = true
        gpsStatusText = null
        localError = null
        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { currentLoc: Location? ->
                    if (currentLoc != null) {
                        latitude = currentLoc.latitude
                        longitude = currentLoc.longitude
                        isFetchingGps = false
                        gpsStatusText = context.getString(R.string.address_gps_success)
                        if (fullAddress.isBlank()) {
                            scope.launch {
                                val resolved = reverseGeocodeAddress(context, currentLoc.latitude, currentLoc.longitude)
                                if (!resolved.isNullOrBlank() && fullAddress.isBlank()) {
                                    fullAddress = resolved
                                }
                            }
                        }
                    } else {
                        fusedClient.lastLocation
                            .addOnSuccessListener { lastLoc: Location? ->
                                isFetchingGps = false
                                if (lastLoc != null) {
                                    latitude = lastLoc.latitude
                                    longitude = lastLoc.longitude
                                    gpsStatusText = context.getString(R.string.address_gps_last_success)
                                } else {
                                    gpsStatusText = context.getString(R.string.address_gps_unavailable)
                                }
                            }
                            .addOnFailureListener {
                                isFetchingGps = false
                                gpsStatusText = context.getString(R.string.address_gps_read_error)
                            }
                    }
                }
                .addOnFailureListener {
                    isFetchingGps = false
                    gpsStatusText = context.getString(R.string.address_gps_fetch_error)
                }
        } catch (_: SecurityException) {
            isFetchingGps = false
            gpsStatusText = context.getString(R.string.address_gps_permission_needed)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentGpsLocation()
        } else {
            gpsStatusText = context.getString(R.string.address_gps_permission_denied)
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = if (isDark) palette.surface else palette.canvasSubtle,
        shape = RoundedCornerShape(topStart = JastipKuTokens.Radius.sheet, topEnd = JastipKuTokens.Radius.sheet),
        modifier = Modifier.testTag("address_editor_sheet")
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (!isSaving) onDismiss() },
                    modifier = Modifier
                        .size(JastipKuTokens.Surface.minTouchTarget)
                        .clip(CircleShape)
                        .background(palette.surfaceSecondary)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.address_editor_close_desc),
                        tint = textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (editingAddress == null) R.string.address_editor_add_title
                            else R.string.address_editor_edit_title
                        ),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = textPrimary
                    )
                    Text(
                        text = stringResource(R.string.address_editor_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 12.sp
                        ),
                        color = textSecondary
                    )
                }
            }

            val displayError = localError ?: errorMessage
            AnimatedVisibility(visible = !displayError.isNullOrBlank()) {
                displayError?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PresURose.copy(alpha = 0.14f))
                            .border(BorderStroke(1.dp, PresURose.copy(alpha = 0.5f)), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                            .testTag("address_error_banner")
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = PresURose
                        )
                    }
                }
            }

            // Quick Label Suggestions
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.address_quick_labels_title),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        R.string.address_quick_chip_kos,
                        R.string.address_quick_chip_dorm,
                        R.string.address_quick_chip_apt,
                        R.string.address_quick_chip_campus,
                        R.string.address_quick_chip_home
                    ).forEach { chipRes ->
                        val suggestion = stringResource(chipRes)
                        GlassChip(
                            text = suggestion,
                            selected = label.equals(suggestion, ignoreCase = true),
                            onClick = {
                                label = suggestion
                                localError = null
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = {
                    label = it.take(UserAddress.MAX_LABEL_LENGTH)
                    localError = null
                },
                label = { Text(stringResource(R.string.address_label_field)) },
                placeholder = { Text(stringResource(R.string.address_label_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PresUBlue,
                    unfocusedBorderColor = cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("address_label_input")
            )

            OutlinedTextField(
                value = recipientName,
                onValueChange = {
                    recipientName = it.take(UserAddress.MAX_RECIPIENT_LENGTH)
                    localError = null
                },
                label = { Text(stringResource(R.string.address_recipient_field)) },
                placeholder = { Text(stringResource(R.string.address_recipient_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PresUBlue,
                    unfocusedBorderColor = cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("address_recipient_input")
            )

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = {
                    phoneNumber = it.filter { ch -> ch.isDigit() || ch == '+' || ch == '-' || ch == ' ' }
                        .take(UserAddress.MAX_PHONE_LENGTH)
                    localError = null
                },
                label = { Text(stringResource(R.string.address_phone_field)) },
                placeholder = { Text(stringResource(R.string.address_phone_placeholder)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JastipKuFontFamilies.mono),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("address_phone_input")
            )

            OutlinedTextField(
                value = fullAddress,
                onValueChange = {
                    fullAddress = it.take(UserAddress.MAX_FULL_ADDRESS_LENGTH)
                    localError = null
                },
                label = { Text(stringResource(R.string.address_full_field)) },
                placeholder = { Text(stringResource(R.string.address_full_placeholder)) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("address_full_input")
            )

            OutlinedTextField(
                value = landmark,
                onValueChange = {
                    landmark = it.take(UserAddress.MAX_LANDMARK_LENGTH)
                    localError = null
                },
                label = { Text(stringResource(R.string.address_landmark_field)) },
                placeholder = { Text(stringResource(R.string.address_landmark_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("address_landmark_input")
            )

            // GPS & MAP PICKER CARD
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(JastipKuTokens.Radius.card)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.address_gps_card_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = textPrimary
                            )
                        }

                        if (latitude != null && longitude != null) {
                            TextButton(
                                onClick = {
                                    latitude = null
                                    longitude = null
                                    gpsStatusText = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.address_remove_pin_desc), tint = PresURose, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.address_remove_pin_btn), fontFamily = JastipKuFontFamilies.compact, fontSize = 11.sp, color = PresURose)
                            }
                        }
                    }

                    if (latitude != null && longitude != null) {
                        Text(
                            text = stringResource(
                                R.string.address_gps_selected,
                                String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JastipKuFontFamilies.mono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            ),
                            color = PresUEmerald,
                            modifier = Modifier.testTag("address_selected_coordinates")
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.address_gps_empty_hint),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JastipKuFontFamilies.primary,
                                fontSize = 11.sp
                            ),
                            color = textSecondary
                        )
                    }

                    gpsStatusText?.let { status ->
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JastipKuFontFamilies.primary,
                                fontSize = 11.sp
                            ),
                            color = palette.accent
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val hasFine = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                val hasCoarse = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasFine || hasCoarse) {
                                    fetchCurrentGpsLocation()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            enabled = !isFetchingGps && !isSaving,
                            shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                            border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, palette.accent.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                                .testTag("address_gps_button")
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (isFetchingGps) R.string.address_gps_loading
                                    else R.string.address_gps_current_btn
                                ),
                                fontFamily = JastipKuFontFamilies.compact,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (!showMapPicker && (latitude == null || longitude == null)) {
                                    latitude = MapConstants.PRES_UNIV_CENTER.latitude
                                    longitude = MapConstants.PRES_UNIV_CENTER.longitude
                                }
                                showMapPicker = !showMapPicker
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                            border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, if (showMapPicker) PresUEmerald else palette.accent.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                                .testTag("address_map_toggle_button")
                        ) {
                            Icon(
                                Icons.Default.Map,
                                contentDescription = null,
                                tint = if (showMapPicker) PresUEmerald else palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (showMapPicker) R.string.address_map_close_btn
                                    else R.string.address_map_pick_btn
                                ),
                                fontFamily = JastipKuFontFamilies.compact,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (showMapPicker) PresUEmerald else palette.accent,
                                maxLines = 1
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showMapPicker,
                        enter = fadeIn(),
                        exit = ExitTransition.None
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            InlineAddressMapPicker(
                                initialLatLng = if (latitude != null && longitude != null) {
                                    LatLng(latitude!!, longitude!!)
                                } else {
                                    MapConstants.PRES_UNIV_CENTER
                                },
                                onLocationSelected = { latLng ->
                                    latitude = latLng.latitude
                                    longitude = latLng.longitude
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            )
                            Text(
                                text = stringResource(R.string.address_map_drag_hint),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontSize = 11.sp
                                ),
                                color = textSecondary
                            )
                        }
                    }
                }
            }

            // Primary Switch Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                    .background(palette.surface)
                    .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, cardBorder), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.address_primary_switch_title),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = textPrimary
                    )
                    Text(
                        text = stringResource(R.string.address_primary_switch_desc),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 11.sp
                        ),
                        color = textSecondary
                    )
                }
                Switch(
                    checked = isPrimary,
                    onCheckedChange = { isPrimary = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
                    modifier = Modifier.testTag("address_primary_switch")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            GlassButton(
                text = stringResource(
                    if (isSaving) R.string.profile_saving
                    else R.string.address_save_btn
                ),
                enabled = !isSaving,
                onClick = {
                    val clientValidation = UserAddress.validateFields(
                        label = label,
                        recipientName = recipientName,
                        phoneNumber = phoneNumber,
                        fullAddress = fullAddress,
                        landmark = landmark,
                        latitude = latitude,
                        longitude = longitude
                    )
                    if (clientValidation != null) {
                        localError = clientValidation
                    } else {
                        localError = null
                        onSave(
                            label.trim(),
                            recipientName.trim(),
                            phoneNumber.trim(),
                            fullAddress.trim(),
                            landmark.trim(),
                            latitude,
                            longitude,
                            isPrimary
                        )
                    }
                },
                variant = GlassButtonVariant.PRIMARY,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = JastipKuTokens.Surface.minTouchTarget),
                testTag = "address_save_button"
            )
        }
        }
    }
}

@Composable
fun InlineAddressMapPicker(
    initialLatLng: LatLng,
    onLocationSelected: (LatLng) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    val glassBorder = palette.hairlineBorder

    var mapLibreMapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var isMapLoaded by remember { mutableStateOf(false) }
    var mapLoadError by remember { mutableStateOf<String?>(null) }
    var currentPin by remember { mutableStateOf(initialLatLng) }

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
            mapLoadError = error.localizedMessage ?: AppLocaleManager.getString(R.string.address_map_unavailable, "Peta tidak tersedia di perangkat ini")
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

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(BorderStroke(1.dp, glassBorder), RoundedCornerShape(18.dp))
            .testTag("inline_address_map_picker")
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
                            map.cameraPosition = CameraPosition.Builder()
                                .target(initialLatLng)
                                .zoom(15.5)
                                .build()

                            map.setStyle(Style.Builder().fromUri(MapConstants.OPEN_FREE_MAP_LIBERTY_STYLE)) { _ ->
                                if (lifecycleTracker.isDestroyed) return@setStyle
                                isMapLoaded = true
                            }

                            map.addOnCameraIdleListener {
                                val target = map.cameraPosition.target
                                if (target != null) {
                                    currentPin = target
                                    onLocationSelected(target)
                                }
                            }

                            map.addOnMapClickListener { latLng ->
                                currentPin = latLng
                                onLocationSelected(latLng)
                                map.animateCamera(
                                    CameraUpdateFactory.newCameraPosition(
                                        CameraPosition.Builder().target(latLng).zoom(map.cameraPosition.zoom.coerceAtLeast(15.0)).build()
                                    ),
                                    400
                                )
                                true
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

        // Loading / Fallback Overlay
        if (!isMapLoaded && mapLoadError == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color(0xCC0D131F) else Color(0xCCF0F4FA)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), color = PresUBlue, strokeWidth = 2.5.dp)
                    Text(stringResource(R.string.address_map_loading), fontSize = 11.sp, color = textSecondary)
                }
            }
        }

        mapLoadError?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color(0xEE132644) else Color(0xFFF1F6FD))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Fixed center crosshair pin
        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = stringResource(R.string.address_map_pin_desc),
                tint = PresURose,
                modifier = Modifier.size(36.dp)
            )
        }

        // Live coordinate chip at top-start
        Surface(
            color = if (isDark) Color(0xCC0D131F) else Color(0xEEFFFFFF),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, glassBorder),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Text(
                text = String.format(Locale.US, "%.5f, %.5f", currentPin.latitude, currentPin.longitude),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = textPrimary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Controls at bottom-end (campus recenter + zoom)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = {
                    val target = MapConstants.PRES_UNIV_CENTER
                    currentPin = target
                    onLocationSelected(target)
                    mapLibreMapInstance?.animateCamera(
                        CameraUpdateFactory.newCameraPosition(
                            CameraPosition.Builder().target(target).zoom(15.2).build()
                        ),
                        500
                    )
                },
                color = if (isDark) Color(0xCC0D131F) else Color(0xEEFFFFFF),
                shape = CircleShape,
                border = BorderStroke(1.dp, glassBorder),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Navigation,
                        contentDescription = stringResource(R.string.address_map_center_presuniv_desc),
                        tint = PresUBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Surface(
                color = if (isDark) Color(0xCC0D131F) else Color(0xEEFFFFFF),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Column {
                    IconButton(
                        onClick = { mapLibreMapInstance?.animateCamera(CameraUpdateFactory.zoomIn(), 300) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = stringResource(R.string.address_map_zoom_in_desc),
                            tint = textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { mapLibreMapInstance?.animateCamera(CameraUpdateFactory.zoomOut(), 300) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Remove,
                            contentDescription = stringResource(R.string.address_map_zoom_out_desc),
                            tint = textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OrderDeliveryAddressCard(
    order: JastipOrder,
    isJastiperMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    val cardBg = palette.surface
    val cardBorder = palette.hairlineBorder

    val snapshot = order.deliveryAddress
    val allowSensitiveDetails = !isJastiperMode || order.canJastiperViewSensitiveAddress()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(JastipKuTokens.Radius.cardLarge))
            .background(cardBg)
            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, cardBorder), RoundedCornerShape(JastipKuTokens.Radius.cardLarge))
            .padding(JastipKuTokens.Spacing.lg)
            .testTag("order_delivery_address_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.address_section_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = FontWeight.Bold
                        ),
                        color = textPrimary
                    )
                }

                GlassBadge(
                    text = if (snapshot != null) {
                        snapshot.label.ifBlank { stringResource(R.string.dropoff_custom_full) }
                    } else {
                        order.dropOffLocation.localizedShortName()
                    },
                    color = palette.accent,
                    backgroundColor = palette.accentSoft,
                    hasDot = false
                )
            }

            if (snapshot != null) {
                if (allowSensitiveDetails) {
                    if (snapshot.recipientName.isNotBlank() || snapshot.phoneNumber.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = textSecondary, modifier = Modifier.size(14.dp))
                            Text(
                                text = listOf(snapshot.recipientName, snapshot.phoneNumber)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                ),
                                color = textPrimary
                            )
                        }
                    }

                    Text(
                        text = snapshot.fullAddress,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = textPrimary
                    )

                    if (snapshot.landmark.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.address_landmark_prefix, snapshot.landmark),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JastipKuFontFamilies.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.accent
                        )
                    }

                    snapshot.formatCoordinates()?.let { coordText ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.GpsFixed, contentDescription = null, tint = PresUEmerald, modifier = Modifier.size(14.dp))
                                Text(
                                    text = stringResource(R.string.address_gps_prefix, coordText),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = textSecondary
                                )
                            }

                            TextButton(
                                onClick = {
                                    val lat = snapshot.latitude ?: return@TextButton
                                    val lng = snapshot.longitude ?: return@TextButton
                                    val fallbackLabel = AppLocaleManager.getString(R.string.address_delivery_point_fallback, "Titik Pengantaran")
                                    val labelEncoded = Uri.encode(snapshot.label.ifBlank { fallbackLabel })
                                    val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($labelEncoded)")
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("order_address_open_map_button")
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.address_open_map_btn),
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.sm))
                            .background(palette.surfaceSecondary)
                            .padding(10.dp)
                            .testTag("jastiper_address_redacted_notice"),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = textSecondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.address_redacted_notice),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JastipKuFontFamilies.primary,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            ),
                            color = textSecondary
                        )
                    }
                }
            } else {
                Text(
                    text = order.effectiveDeliveryFullAddress,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ),
                    color = textPrimary
                )
            }
        }
    }
}

@Suppress("DEPRECATION")
private suspend fun reverseGeocodeAddress(
    context: Context,
    lat: Double,
    lng: Double,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        if (!Geocoder.isPresent()) return@withContext null
        val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(lat, lng, 1) { addresses ->
                    val line = addresses.firstOrNull()?.getAddressLine(0)
                    if (cont.isActive) cont.resume(line)
                }
            }
        } else {
            geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0)
        }
    }.getOrNull()
}
