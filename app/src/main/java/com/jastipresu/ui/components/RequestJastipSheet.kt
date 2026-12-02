package com.jastipresu.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jastipresu.R
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.ProvideJastipKuLocale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestJastipSheet(
    jastiper: ActiveJastiper,
    onDismiss: () -> Unit,
    savedAddresses: List<UserAddress> = emptyList(),
    defaultDropOff: DropOffLocation = DropOffLocation.SBH,
    defaultRecipientName: String = "",
    isSavingAddress: Boolean = false,
    addressSaveError: String? = null,
    onSaveNewAddress: ((
        label: String,
        recipientName: String,
        phoneNumber: String,
        fullAddress: String,
        landmark: String,
        latitude: Double?,
        longitude: Double?,
        isPrimary: Boolean,
        onSaved: (UserAddress) -> Unit
    ) -> Unit)? = null,
    onClearAddressError: () -> Unit = {},
    onSubmitRequest: (
        itemName: String,
        quantity: Int,
        photoPreset: String?,
        notes: String,
        dropOff: DropOffLocation,
        selectedAddress: UserAddress?
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    val textMuted = palette.inkMuted
    val cardBorder = palette.hairlineBorder

    var itemName by remember { mutableStateOf("Iced Caramel Macchiato Grande") }
    var quantity by remember { mutableIntStateOf(2) }
    var notes by remember { mutableStateOf("Less ice and normal sugar yaa, makasih!") }
    var hasPhoto by remember { mutableStateOf(true) }
    var selectedDropOff by remember(jastiper.tripId, defaultDropOff) {
        mutableStateOf(if (defaultDropOff == DropOffLocation.CUSTOM) DropOffLocation.SBH else defaultDropOff)
    }
    var hasUserSelectedDropOffMode by remember(jastiper.tripId) { mutableStateOf(false) }
    var selectedAddressId by remember(jastiper.tripId) {
        mutableStateOf(savedAddresses.firstOrNull { it.isPrimary }?.id ?: savedAddresses.firstOrNull()?.id)
    }
    var useSavedAddress by remember(jastiper.tripId) {
        mutableStateOf(savedAddresses.isNotEmpty())
    }
    var showAddAddressEditor by remember { mutableStateOf(false) }

    LaunchedEffect(savedAddresses) {
        if (savedAddresses.isNotEmpty()) {
            if (!hasUserSelectedDropOffMode) {
                useSavedAddress = true
                selectedAddressId = savedAddresses.firstOrNull { it.isPrimary }?.id ?: savedAddresses.first().id
            } else if (useSavedAddress && (selectedAddressId == null || savedAddresses.none { it.id == selectedAddressId })) {
                selectedAddressId = savedAddresses.firstOrNull { it.isPrimary }?.id ?: savedAddresses.first().id
            }
        } else {
            selectedAddressId = null
        }
    }

    val selectedAddress = remember(savedAddresses, selectedAddressId, useSavedAddress) {
        if (useSavedAddress) savedAddresses.firstOrNull { it.id == selectedAddressId } else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) palette.surface else palette.canvasSubtle,
        shape = RoundedCornerShape(topStart = JastipKuTokens.Radius.sheet, topEnd = JastipKuTokens.Radius.sheet),
        modifier = Modifier.testTag("request_jastip_sheet")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // HEADER: Back button | Title & Subtitle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(JastipKuTokens.Surface.minTouchTarget)
                        .clip(CircleShape)
                        .background(palette.surfaceSecondary)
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
                        text = stringResource(R.string.request_sheet_short_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = textPrimary
                    )
                    Text(
                        text = stringResource(R.string.request_sheet_short_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 12.sp
                        ),
                        color = textSecondary
                    )
                }
            }

            // 1. NAMA BARANG INPUT
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.request_sheet_item_name_simple),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = textPrimary
                    )
                    Text(
                        text = " *",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = Color.Red
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color(0x33000000) else Color.White)
                        .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (itemName.isEmpty()) {
                        Text(
                            text = stringResource(R.string.request_sheet_item_example_simple),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = textMuted
                        )
                    }

                    BasicTextField(
                        value = itemName,
                        onValueChange = { itemName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(PresUBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 2. JUMLAH STEPPER
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.request_sheet_qty_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = textPrimary
                    )
                    Text(
                        text = " *",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = Color.Red
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color(0x33000000) else Color.White)
                        .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (quantity > 1) quantity-- },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFEFF4FA)),
                        enabled = quantity > 1
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = stringResource(R.string.request_sheet_qty_decrease_short),
                            tint = PresUBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = "$quantity",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JastipKuFontFamilies.mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = textPrimary
                    )

                    IconButton(
                        onClick = { if (quantity < 10) quantity++ },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceSecondary),
                        enabled = quantity < 10
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.request_sheet_qty_increase_short),
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 3. FOTO BARANG (OPSIONAL)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.request_sheet_photo_optional),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    color = textPrimary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasPhoto) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(16.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_macchiato),
                                contentDescription = stringResource(R.string.request_sheet_photo_desc),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )

                            // Remove button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                                    .clickable { hasPhoto = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.common_clear),
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    // Tambah Foto card
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isDark) Color(0x33000000) else Color.White)
                            .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(16.dp))
                            .clickable { hasPhoto = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = stringResource(R.string.request_sheet_add_photo_btn),
                                tint = PresUBlue,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.request_sheet_add_photo_btn),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = textSecondary
                            )
                        }
                    }
                }
            }

            // 4. CATATAN (OPSIONAL)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.request_sheet_notes_simple),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    color = textPrimary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color(0x33000000) else Color.White)
                        .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    if (notes.isEmpty()) {
                        Text(
                            text = stringResource(R.string.request_sheet_notes_hint_simple),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = textMuted
                        )
                    }

                    BasicTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        textStyle = TextStyle(
                            color = textPrimary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        cursorBrush = SolidColor(PresUBlue),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 5. PILIH ALAMAT PENGANTARAN (SAVED ADDRESSES + FALLBACK DORM DROP-OFF)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.address_section_title),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = textPrimary
                    )
                    if (onSaveNewAddress != null) {
                        OutlinedButton(
                            onClick = {
                                onClearAddressError()
                                showAddAddressEditor = true
                            },
                            shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                            border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, palette.accent.copy(alpha = 0.6f)),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("checkout_add_address_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.request_sheet_add_address_short),
                                fontFamily = JastipKuFontFamilies.compact,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent
                            )
                        }
                    }
                }

                if (savedAddresses.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedAddresses.forEach { addr ->
                            val isSelected = useSavedAddress && selectedAddressId == addr.id
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                                    .background(
                                        if (isSelected) palette.accentSoft else palette.surface
                                    )
                                    .border(
                                        BorderStroke(if (isSelected) 1.5.dp else JastipKuTokens.Surface.hairlineWidth, if (isSelected) palette.accent else cardBorder),
                                        RoundedCornerShape(JastipKuTokens.Radius.cardCompact)
                                    )
                                    .clickable {
                                        hasUserSelectedDropOffMode = true
                                        useSavedAddress = true
                                        selectedAddressId = addr.id
                                    }
                                    .padding(12.dp)
                                    .testTag("checkout_address_option_${addr.id}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = if (isSelected) palette.accent else textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = addr.label,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = JastipKuFontFamilies.primary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                ),
                                                color = if (isSelected) palette.accent else textPrimary
                                            )
                                        }
                                        if (addr.isPrimary) {
                                            GlassBadge(
                                                text = stringResource(R.string.address_primary_badge),
                                                color = PresUEmerald,
                                                backgroundColor = PresUEmeraldLight,
                                                hasDot = false
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = addr.recipientName,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JastipKuFontFamilies.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            ),
                                            color = textPrimary
                                        )
                                        if (addr.phoneNumber.isNotBlank()) {
                                            Text(
                                                text = "· ${addr.phoneNumber}",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = JastipKuFontFamilies.mono,
                                                    fontSize = 10.sp
                                                ),
                                                color = textSecondary
                                            )
                                        }
                                    }
                                    Text(
                                        text = addr.fullAddress,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JastipKuFontFamilies.primary,
                                            fontSize = 11.sp
                                        ),
                                        color = textSecondary,
                                        maxLines = 2
                                    )
                                    if (addr.landmark.isNotBlank()) {
                                        Text(
                                            text = stringResource(R.string.address_landmark_prefix, addr.landmark),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JastipKuFontFamilies.primary,
                                                fontSize = 10.sp
                                            ),
                                            color = palette.accent
                                        )
                                    }
                                    addr.formatCoordinates()?.let { coord ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = PresUEmerald, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = coord,
                                                fontFamily = JastipKuFontFamilies.mono,
                                                fontSize = 10.sp,
                                                color = textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.request_sheet_dorm_hint_saved),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 11.sp
                        ),
                        color = textSecondary
                    )
                } else {
                    Text(
                        text = stringResource(R.string.request_sheet_dorm_hint_empty),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 11.sp
                        ),
                        color = textSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(DropOffLocation.SBH, DropOffLocation.NBH, DropOffLocation.ELVIS, DropOffLocation.MONROE).forEach { loc ->
                        val isSelected = !useSavedAddress && selectedDropOff == loc
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(JastipKuTokens.Radius.sm))
                                .background(
                                    if (isSelected) palette.accentSoft else palette.surface
                                )
                                .border(
                                    BorderStroke(JastipKuTokens.Surface.hairlineWidth, if (isSelected) palette.accent else cardBorder),
                                    RoundedCornerShape(JastipKuTokens.Radius.sm)
                                )
                                .clickable {
                                    hasUserSelectedDropOffMode = true
                                    useSavedAddress = false
                                    selectedDropOff = loc
                                }
                                .testTag("checkout_dorm_chip_${loc.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = loc.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) palette.accent else textPrimary
                            )
                        }
                    }
                }
            }

            // 6. CALLOUT INFO BOX
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                    .background(palette.accentSoft)
                    .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, palette.accent.copy(alpha = 0.25f)), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = PresUBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.request_sheet_fee_locked_info_fmt, jastiper.jastipFee),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        ),
                        color = if (isDark) Color(0xFFDCEAF9) else Color(0xFF1E4273)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 7. BOTTOM CTA BUTTON
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(PresUBlue)
                    .clickable {
                        onSubmitRequest(
                            itemName.ifBlank { "Iced Caramel Macchiato Grande" },
                            quantity,
                            if (hasPhoto) "Coffee" else null,
                            notes,
                            selectedDropOff,
                            selectedAddress
                        )
                    }
                    .testTag("checkout_submit_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.request_sheet_send_cta),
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

    if (showAddAddressEditor && onSaveNewAddress != null) {
        AddressEditorSheet(
            editingAddress = null,
            defaultRecipientName = defaultRecipientName,
            isSaving = isSavingAddress,
            errorMessage = addressSaveError,
            onDismiss = {
                onClearAddressError()
                showAddAddressEditor = false
            },
            onSave = { label, recipient, phone, full, landmark, lat, lng, isPrim ->
                onSaveNewAddress(label, recipient, phone, full, landmark, lat, lng, isPrim) { saved ->
                    hasUserSelectedDropOffMode = true
                    useSavedAddress = true
                    selectedAddressId = saved.id
                    showAddAddressEditor = false
                }
            }
        )
    }
}
