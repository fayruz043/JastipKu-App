package com.jastipresu.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLanguage
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.data.util.LocaleFormatUtils
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.components.AddressEditorSheet
import com.jastipresu.ui.components.GlassAvatar
import com.jastipresu.ui.components.GlassBackground
import com.jastipresu.ui.components.GlassBadge
import com.jastipresu.ui.components.GlassButton
import com.jastipresu.ui.components.GlassButtonVariant
import com.jastipresu.ui.components.GlassCard
import com.jastipresu.ui.components.GlassChip
import com.jastipresu.ui.components.GlassSectionHeader
import com.jastipresu.ui.components.JastipKuAlertDialog
import com.jastipresu.ui.components.SavedAddressesSection
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassCard
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.LiquidTextMuted
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LocalAppLanguage
import com.jastipresu.ui.theme.PresUAmber
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.PresURose
import com.jastipresu.ui.theme.PresUSkyBlue
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import com.jastipresu.ui.theme.rememberReducedMotionEnabled
import com.jastipresu.viewmodel.ProfileUiState
import com.jastipresu.viewmodel.ProfileViewModel

private val ProfileDropOffOptions = listOf(
    DropOffLocation.SBH,
    DropOffLocation.NBH,
    DropOffLocation.ELVIS,
    DropOffLocation.MONROE
)
private val ProfileCardLargeShape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge)
private val ProfileCardShape = RoundedCornerShape(JastipKuTokens.Radius.card)
private val ProfileCardCompactShape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact)
private val ProfileSmShape = RoundedCornerShape(JastipKuTokens.Radius.sm)
private val ProfilePillShape = RoundedCornerShape(JastipKuTokens.Radius.pill)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
    showBackground: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val user = uiState.user
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val reducedMotion = rememberReducedMotionEnabled()

    val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val extraFontClearance = ((fontScale - 1f) * 32f).dp
    val bottomListClearance = 136.dp + navBarsBottom + extraFontClearance

    var activeDialog by remember { mutableStateOf<String?>(null) }
    var showPhotoOptionsDialog by remember { mutableStateOf(false) }
    var showZoomedQrisUrl by remember { mutableStateOf<String?>(null) }
    var confirmDeleteQris by remember { mutableStateOf(false) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            showPhotoOptionsDialog = false
            viewModel.onProfilePhotoSelected(uri)
        }
    }

    val qrisPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onQrisPhotoSelected(uri)
        }
    }

    GlassBackground(modifier = modifier, enabled = showBackground) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .imePadding()
        ) {
            val isCompactPhone = maxWidth < 370.dp
            val horizontalPadding = if (isCompactPhone) JastipKuTokens.Spacing.lg else JastipKuTokens.Spacing.screenHorizontal

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .testTag("profile_screen_content"),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = 12.dp,
                        bottom = bottomListClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // EDITORIAL LARGE HEADER
                    item(key = "profile_header", contentType = "profile_header") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.profile_overline),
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
                                text = stringResource(R.string.profile_title),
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
                                modifier = Modifier.testTag("profile_large_title")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.profile_subtitle),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JastipKuFontFamilies.editorial,
                                    fontSize = 13.sp
                                ),
                                color = textSecondary
                            )
                        }
                    }

                    // FEEDBACK / STATUS BANNER
                    val bannerText = uiState.feedbackMessage ?: uiState.photoError ?: uiState.qrisError
                    if (bannerText != null) {
                        item(key = "profile_feedback_banner") {
                            val isErrorBanner = uiState.photoError != null || uiState.qrisError != null
                            Snackbar(
                                action = {
                                    TextButton(onClick = { viewModel.clearFeedback() }) {
                                        Text(
                                            text = stringResource(R.string.common_close),
                                            fontFamily = JastipKuFontFamilies.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isErrorBanner) Color.White else PresUSkyBlue
                                        )
                                    }
                                },
                                containerColor = when {
                                    isErrorBanner -> Color(0xFFB91C1C)
                                    isDark -> LiquidGlassCard
                                    else -> JastipKuTokens.Colors.Light.inkPrimary
                                },
                                contentColor = Color.White,
                                shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                                modifier = Modifier.testTag("profile_feedback_banner")
                            ) {
                                Text(
                                    text = bannerText,
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // USER HERO CARD (with Profile Photo Upload/Edit + Campus Identity + Mode Switch)
                    item(key = "profile_hero_card", contentType = "profile_hero") {
                        user?.let {
                            StudentHeroCard(
                                user = it,
                                isCompactPhone = isCompactPhone,
                                isUploadingPhoto = uiState.isUploadingPhoto,
                                onEditPhotoClick = { showPhotoOptionsDialog = true },
                                onToggleMode = { viewModel.toggleMode() }
                            )
                        }
                    }

                    // STATS METRICS (3 CARDS)
                    item(key = "profile_stats_row", contentType = "profile_stats") {
                        user?.let {
                            StudentStatsRow(user = it, isCompactPhone = isCompactPhone)
                        }
                    }

                    // BUYER SETTINGS: DORM DROP-OFF DEFAULT SELECTOR
                    item(key = "profile_dropoff_selector", contentType = "profile_dropoff") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassSectionHeader(
                                title = stringResource(R.string.profile_dropoff_title),
                                actionText = user?.defaultDropOff?.localizedDisplayName()
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) {
                                items(
                                    items = ProfileDropOffOptions,
                                    key = { it.name },
                                    contentType = { "profile_dropoff_chip" }
                                ) { loc ->
                                    val isSelected = user?.defaultDropOff == loc
                                    GlassChip(
                                        text = loc.localizedDisplayName(),
                                        selected = isSelected,
                                        onClick = { viewModel.updateDefaultDropOff(loc) },
                                        modifier = Modifier.heightIn(min = 40.dp),
                                        testTag = "profile_drop_off_${loc.name}"
                                    )
                                }
                            }
                        }
                    }

                    // BUYER ADDRESS MANAGEMENT SECTION (Phase 4.13 + 4.15E)
                    item(key = "profile_saved_addresses", contentType = "profile_addresses") {
                        SavedAddressesSection(
                            addresses = uiState.addresses,
                            isSaving = uiState.isSavingAddress,
                            onAddClick = viewModel::openAddAddressEditor,
                            onEditClick = viewModel::openEditAddressEditor,
                            onDeleteClick = viewModel::deleteAddress,
                            onSetPrimaryClick = viewModel::setPrimaryAddress
                        )
                    }

                    // JASTIPER ACCOUNT SETTINGS SECTION (Fee + QRIS) — visible strictly in JASTIPER mode
                    if (user?.currentMode == UserMode.JASTIPER) {
                        item(key = "jastiper_account_settings") {
                            JastiperAccountSettingsSection(
                                user = user,
                                uiState = uiState,
                                isCompactPhone = isCompactPhone,
                                onFeeInputChanged = viewModel::onJastipFeeInputChanged,
                                onSaveFee = viewModel::saveDefaultJastipFee,
                                onPickQrisClick = {
                                    qrisPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onPreviewCurrentQris = { url -> showZoomedQrisUrl = url },
                                onDeleteQrisClick = { confirmDeleteQris = true }
                            )
                        }
                    }

                    // MENU SETTINGS
                    item(key = "profile_settings_menu") {
                        val currentLanguage = LocalAppLanguage.current
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassSectionHeader(title = stringResource(R.string.profile_settings_help_header))

                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge),
                                borderColor = hairline
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ProfileMenuRow(
                                        icon = Icons.Default.Language,
                                        title = stringResource(R.string.profile_language_title),
                                        subtitle = stringResource(R.string.profile_language_subtitle, currentLanguage.nativeLabel),
                                        onClick = { activeDialog = "language" },
                                        testTag = "profile_language_row"
                                    )
                                    HorizontalDivider(
                                        thickness = JastipKuTokens.Surface.hairlineWidth,
                                        color = hairline,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    ProfileMenuRow(
                                        icon = Icons.Default.Notifications,
                                        title = stringResource(R.string.profile_notifications_title),
                                        subtitle = stringResource(R.string.profile_notifications_subtitle),
                                        onClick = { activeDialog = "notifications" },
                                        testTag = "profile_notifications_row"
                                    )
                                    HorizontalDivider(
                                        thickness = JastipKuTokens.Surface.hairlineWidth,
                                        color = hairline,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    ProfileMenuRow(
                                        icon = Icons.Default.Security,
                                        title = stringResource(R.string.profile_security_title),
                                        subtitle = stringResource(R.string.profile_security_subtitle),
                                        onClick = { activeDialog = "security" }
                                    )
                                    HorizontalDivider(
                                        thickness = JastipKuTokens.Surface.hairlineWidth,
                                        color = hairline,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    ProfileMenuRow(
                                        icon = Icons.Default.HelpOutline,
                                        title = stringResource(R.string.profile_help_title),
                                        subtitle = stringResource(R.string.profile_help_subtitle),
                                        onClick = { activeDialog = "help" }
                                    )
                                }
                            }
                        }
                    }

                    // SIGN OUT CARD (separate LazyColumn item so scrolling to sign-out clears bottom nav cleanly)
                    item(key = "profile_sign_out_card") {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(JastipKuTokens.Radius.card),
                            borderColor = PresURose.copy(alpha = 0.28f),
                            onClick = { viewModel.signOut() },
                            testTag = "profile_sign_out_button"
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(PresURose.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        tint = PresURose,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.profile_sign_out_title),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JastipKuFontFamilies.primary,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = PresURose
                                    )
                                    Text(
                                        text = stringResource(R.string.profile_sign_out_subtitle),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = textSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                    contentDescription = null,
                                    tint = PresURose.copy(alpha = 0.7f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.isAddressEditorOpen) {
        AddressEditorSheet(
            editingAddress = uiState.editingAddress,
            defaultRecipientName = user?.fullName.orEmpty(),
            isSaving = uiState.isSavingAddress,
            errorMessage = uiState.addressError,
            onDismiss = viewModel::closeAddressEditor,
            onSave = { label, recipientName, phoneNumber, fullAddress, landmark, lat, lng, isPrimary ->
                viewModel.saveAddress(
                    label = label,
                    recipientName = recipientName,
                    phoneNumber = phoneNumber,
                    fullAddress = fullAddress,
                    landmark = landmark,
                    latitude = lat,
                    longitude = lng,
                    isPrimary = isPrimary
                )
            }
        )
    }

    // Profile Photo Action Menu Dialog
    if (showPhotoOptionsDialog && user != null) {
        JastipKuAlertDialog(
            onDismissRequest = { showPhotoOptionsDialog = false },
            containerColor = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.surface,
            shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
            title = {
                Text(
                    text = stringResource(R.string.profile_photo_dialog_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textPrimary
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassAvatar(
                        name = user.fullName,
                        photoUrl = user.photoUrl,
                        size = 88.dp,
                        isOnline = false
                    )
                    Text(
                        text = stringResource(R.string.profile_photo_dialog_desc),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = textSecondary
                    )
                }
            },
            confirmButton = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!user.photoUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                showPhotoOptionsDialog = false
                                viewModel.deleteProfilePhoto()
                            },
                            border = BorderStroke(1.dp, PresURose),
                            shape = RoundedCornerShape(JastipKuTokens.Radius.pill),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("delete_profile_photo_button")
                        ) {
                            Text(
                                stringResource(R.string.profile_photo_delete_btn),
                                color = PresURose,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    GlassButton(
                        text = stringResource(
                            if (user.photoUrl.isNullOrBlank()) R.string.profile_photo_pick_btn
                            else R.string.profile_photo_replace_btn
                        ),
                        onClick = {
                            avatarPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        variant = GlassButtonVariant.PRIMARY,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                        testTag = "pick_profile_photo_button"
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPhotoOptionsDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    // Profile Photo Upload Preview Dialog
    uiState.photoPreviewUri?.let { previewUri ->
        JastipKuAlertDialog(
            onDismissRequest = { if (!uiState.isUploadingPhoto) viewModel.dismissPhotoPreview() },
            containerColor = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.surface,
            shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
            title = {
                Text(
                    text = stringResource(R.string.profile_photo_preview_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textPrimary
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(CircleShape)
                            .border(BorderStroke(2.dp, PresUBlue), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val density = LocalDensity.current
                        val previewPx = remember(density) { with(density) { 140.dp.roundToPx() } }
                        val photoRequest = remember(context, previewUri, previewPx) {
                            ImageRequest.Builder(context)
                                .data(previewUri)
                                .size(previewPx)
                                .crossfade(120)
                                .build()
                        }
                        val photoPainter = rememberAsyncImagePainter(model = photoRequest)
                        Image(
                            painter = photoPainter,
                            contentDescription = stringResource(R.string.profile_photo_preview_desc),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (uiState.isUploadingPhoto) {
                        val progress = uiState.photoUploadProgress
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_photo_upload_progress")
                        ) {
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress.coerceIn(0f, 1f) },
                                    color = PresUBlue,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = stringResource(R.string.profile_photo_uploading_pct, (progress * 100).toInt()),
                                    fontFamily = JastipKuFontFamilies.mono,
                                    fontSize = 12.sp,
                                    color = textSecondary
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = PresUBlue,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                )
                                Text(stringResource(R.string.profile_photo_uploading), fontSize = 12.sp, color = textSecondary)
                            }
                        }
                    } else {
                        Text(stringResource(R.string.profile_photo_confirm_question), fontSize = 12.sp, color = textSecondary)
                    }

                    uiState.photoError?.let { errorMsg ->
                        Surface(
                            color = PresURose.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                            border = BorderStroke(1.dp, PresURose.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg,
                                color = PresURose,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .testTag("profile_photo_dialog_error")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                GlassButton(
                    text = when {
                        uiState.isUploadingPhoto -> stringResource(R.string.profile_uploading)
                        uiState.photoError != null -> stringResource(R.string.profile_retry_btn)
                        else -> stringResource(R.string.profile_photo_save_btn)
                    },
                    enabled = !uiState.isUploadingPhoto,
                    onClick = { viewModel.confirmProfilePhotoUpload(context, previewUri) },
                    variant = GlassButtonVariant.PRIMARY,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                    testTag = "confirm_upload_profile_photo_button"
                )
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isUploadingPhoto,
                    onClick = { viewModel.dismissPhotoPreview() }
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    // QRIS Upload Preview Dialog
    uiState.qrisPreviewUri?.let { previewUri ->
        JastipKuAlertDialog(
            onDismissRequest = { if (!uiState.isUploadingQris) viewModel.dismissQrisPreview() },
            containerColor = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.surface,
            shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
            title = {
                Text(
                    text = stringResource(R.string.profile_qris_preview_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textPrimary
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .clip(ProfileCardShape)
                            .background(Color.White)
                            .border(BorderStroke(1.dp, PresUBlue.copy(alpha = 0.4f)), ProfileCardShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val density = LocalDensity.current
                        val qrisPx = remember(density) { with(density) { 210.dp.roundToPx() } }
                        val qrisRequest = remember(context, previewUri, qrisPx) {
                            ImageRequest.Builder(context)
                                .data(previewUri)
                                .size(qrisPx)
                                .crossfade(120)
                                .build()
                        }
                        val qrisPainter = rememberAsyncImagePainter(model = qrisRequest)
                        Image(
                            painter = qrisPainter,
                            contentDescription = stringResource(R.string.profile_qris_preview_desc),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(8.dp)
                        )
                    }
                    if (uiState.isUploadingQris) {
                        val progress = uiState.qrisUploadProgress
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qris_upload_progress")
                        ) {
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress.coerceIn(0f, 1f) },
                                    color = PresUEmerald,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = stringResource(R.string.profile_qris_uploading_pct, (progress * 100).toInt()),
                                    fontFamily = JastipKuFontFamilies.mono,
                                    fontSize = 12.sp,
                                    color = textSecondary
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = PresUEmerald,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                )
                                Text(stringResource(R.string.profile_qris_uploading), fontSize = 12.sp, color = textSecondary)
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.profile_qris_upload_hint),
                            fontSize = 12.sp,
                            color = textSecondary
                        )
                    }

                    uiState.qrisError?.let { errorMsg ->
                        Surface(
                            color = PresURose.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                            border = BorderStroke(1.dp, PresURose.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg,
                                color = PresURose,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .testTag("qris_upload_dialog_error")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                GlassButton(
                    text = when {
                        uiState.isUploadingQris -> stringResource(R.string.profile_saving)
                        uiState.qrisError != null -> stringResource(R.string.profile_retry_btn)
                        else -> stringResource(R.string.profile_qris_save_btn)
                    },
                    enabled = !uiState.isUploadingQris,
                    onClick = { viewModel.confirmQrisUpload(context, previewUri) },
                    variant = GlassButtonVariant.PRIMARY,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                    testTag = "confirm_upload_qris_button"
                )
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isUploadingQris,
                    onClick = { viewModel.dismissQrisPreview() }
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    // Confirm Delete QRIS Dialog
    if (confirmDeleteQris) {
        JastipKuAlertDialog(
            onDismissRequest = { confirmDeleteQris = false },
            containerColor = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.surface,
            shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
            title = {
                Text(stringResource(R.string.profile_qris_delete_confirm_title), fontWeight = FontWeight.Bold, color = textPrimary)
            },
            text = {
                Text(
                    stringResource(R.string.profile_qris_delete_confirm_desc),
                    fontSize = 13.sp,
                    color = textSecondary
                )
            },
            confirmButton = {
                GlassButton(
                    text = stringResource(R.string.profile_qris_delete_btn),
                    variant = GlassButtonVariant.DANGER,
                    onClick = {
                        confirmDeleteQris = false
                        viewModel.deleteQrisImage()
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteQris = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    // Fullscreen Zoomed QRIS Preview
    showZoomedQrisUrl?.let { url ->
        Dialog(onDismissRequest = { showZoomedQrisUrl = null }) {
            ProvideJastipKuLocale {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
                    borderColor = hairline
                ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.profile_qris_zoom_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontWeight = FontWeight.Bold
                        ),
                        color = textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(ProfileCardShape)
                            .background(Color.White)
                            .border(BorderStroke(1.dp, hairline), ProfileCardShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val zoomQrisRequest = remember(context, url) {
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(900)
                                .crossfade(120)
                                .build()
                        }
                        val zoomQrisPainter = rememberAsyncImagePainter(model = zoomQrisRequest)
                        Image(
                            painter = zoomQrisPainter,
                            contentDescription = stringResource(R.string.profile_qris_zoom_desc),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        )
                        when (zoomQrisPainter.state) {
                            is AsyncImagePainter.State.Loading -> CircularProgressIndicator(color = PresUBlue)
                            is AsyncImagePainter.State.Error -> Text(
                                stringResource(R.string.profile_qris_zoom_error),
                                color = PresURose,
                                fontSize = 12.sp
                            )
                            else -> {}
                        }
                    }
                    GlassButton(
                        text = stringResource(R.string.common_close),
                        onClick = { showZoomedQrisUrl = null },
                        variant = GlassButtonVariant.SECONDARY,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                    )
                }
            }
            }
        }
    }

    when (activeDialog) {
        "language" -> LanguagePickerDialog(
            currentLanguage = LocalAppLanguage.current,
            onDismiss = { activeDialog = null },
            onSelectLanguage = { selectedLanguage ->
                AppLocaleManager.setAppLanguage(context, selectedLanguage)
                activeDialog = null
            }
        )
        "notifications" -> NotificationSettingsDialog(
            savedPreferences = uiState.notificationPreferences,
            onDismiss = { activeDialog = null },
            onSave = { chatEnabled, orderUpdateEnabled, soundEnabled ->
                viewModel.saveNotificationPreferences(
                    chatEnabled = chatEnabled,
                    orderUpdateEnabled = orderUpdateEnabled,
                    soundEnabled = soundEnabled
                )
                activeDialog = null
            }
        )
        "security" -> CampusSecurityDialog(user = user, onDismiss = { activeDialog = null })
        "help" -> CampusHelpFaqDialog(onDismiss = { activeDialog = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentHeroCard(
    user: User,
    isCompactPhone: Boolean,
    isUploadingPhoto: Boolean,
    onEditPhotoClick: () -> Unit,
    onToggleMode: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val subtleBg = if (isDark) Color(0x33000000) else JastipKuTokens.Colors.Light.surfaceSecondary

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge),
        borderColor = hairline,
        testTag = "student_hero_card"
    ) {
        Column(modifier = Modifier.padding(if (isCompactPhone) 16.dp else 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassAvatar(
                    name = user.fullName,
                    photoUrl = user.photoUrl,
                    size = if (isCompactPhone) 60.dp else 68.dp,
                    isOnline = true
                )

                Spacer(modifier = Modifier.width(if (isCompactPhone) 12.dp else 16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = user.fullName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JastipKuFontFamilies.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isCompactPhone) 16.sp else 18.sp
                            ),
                            color = textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        GlassBadge(
                            text = stringResource(R.string.profile_verified_badge),
                            color = PresUEmerald,
                            backgroundColor = PresUEmeraldLight
                        )
                    }

                    Text(
                        text = "${user.major} · ${user.batch}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 12.sp
                        ),
                        color = textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (user.studentEmail.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = user.studentEmail,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JastipKuFontFamilies.mono,
                                    fontSize = 11.sp
                                ),
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${user.defaultDropOff.localizedDisplayName()} · ${user.campus}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JastipKuFontFamilies.compact,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Explicit Edit Photo Control + Campus Verification Note
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (user.photoUrl.isNullOrBlank()) R.string.profile_photo_empty
                        else R.string.profile_photo_synced
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JastipKuFontFamilies.compact,
                        fontSize = 11.sp
                    ),
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onEditPhotoClick,
                    enabled = !isUploadingPhoto,
                    shape = RoundedCornerShape(JastipKuTokens.Radius.pill),
                    border = BorderStroke(1.dp, hairline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("profile_edit_photo_pill_button")
                ) {
                    if (isUploadingPhoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = accentColor,
                            strokeWidth = 1.8.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(
                            if (isUploadingPhoto) R.string.profile_uploading
                            else R.string.profile_change_photo
                        ),
                        fontFamily = JastipKuFontFamilies.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // MODE SWITCH TOGGLE CARD
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                    .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                    .background(subtleBg)
                    .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (user.currentMode == UserMode.BUYER) R.string.profile_mode_buyer_title
                                else R.string.profile_mode_jastiper_title
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JastipKuFontFamilies.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            color = textPrimary
                        )
                        Text(
                            text = stringResource(
                                if (user.currentMode == UserMode.BUYER) R.string.profile_mode_buyer_subtitle
                                else R.string.profile_mode_jastiper_subtitle
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = user.currentMode == UserMode.JASTIPER,
                    onCheckedChange = { onToggleMode() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PresUBlue
                    ),
                    modifier = Modifier.testTag("mode_toggle_switch")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JastiperAccountSettingsSection(
    user: User?,
    uiState: ProfileUiState,
    isCompactPhone: Boolean,
    onFeeInputChanged: (String) -> Unit,
    onSaveFee: () -> Unit,
    onPickQrisClick: () -> Unit,
    onPreviewCurrentQris: (String) -> Unit,
    onDeleteQrisClick: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val subtleBg = if (isDark) Color(0x22FFFFFF) else JastipKuTokens.Colors.Light.surfaceSecondary
    val context = LocalContext.current
    var qrisPreviewRetryKey by remember { mutableIntStateOf(0) }

    val activeLocale = LocalAppLanguage.current.toFormattingLocale()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassSectionHeader(
            title = stringResource(R.string.profile_jastiper_section_title),
            actionText = stringResource(R.string.common_active)
        )

        // CARD A: DEFAULT JASTIP FEE SETTINGS
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge),
            borderColor = hairline,
            testTag = "jastiper_fee_settings_card"
        ) {
            Column(
                modifier = Modifier.padding(if (isCompactPhone) 14.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color(0x280066FF) else JastipKuTokens.Colors.Light.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.profile_fee_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = textPrimary
                            )
                            Text(
                                text = stringResource(
                                    R.string.profile_fee_current,
                                    AccountMediaUtils.formatRupiah(
                                        user?.defaultJastipFeeAmount ?: 5000L,
                                        locale = activeLocale
                                    )
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JastipKuFontFamilies.mono,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accentColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    GlassBadge(
                        text = stringResource(R.string.profile_fee_range_badge),
                        color = PresUBlue,
                        backgroundColor = PresUBlueLight,
                        hasDot = false
                    )
                }

                val previewValidation = remember(uiState.jastipFeeInput) {
                    AccountMediaUtils.validateJastipFeeInput(uiState.jastipFeeInput)
                }

                OutlinedTextField(
                    value = uiState.jastipFeeInput,
                    onValueChange = onFeeInputChanged,
                    label = { Text(stringResource(R.string.profile_fee_input_label)) },
                    prefix = {
                        Text(
                            text = "Rp ",
                            fontFamily = JastipKuFontFamilies.mono,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    },
                    supportingText = {
                        val err = uiState.feeError
                        when {
                            err != null -> Text(err, color = PresURose)
                            previewValidation.isSuccess -> Text(
                                text = stringResource(
                                    R.string.profile_fee_preview,
                                    AccountMediaUtils.formatRupiah(
                                        previewValidation.getOrThrow(),
                                        locale = activeLocale
                                    )
                                ),
                                fontFamily = JastipKuFontFamilies.mono,
                                color = PresUEmerald
                            )
                            else -> Text(stringResource(R.string.profile_fee_helper))
                        }
                    },
                    isError = uiState.feeError != null,
                    singleLine = true,
                    shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = JastipKuFontFamilies.mono,
                        fontWeight = FontWeight.SemiBold
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PresUBlue,
                        unfocusedBorderColor = hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("jastip_fee_input")
                )

                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(JastipKuTokens.Radius.sm))
                        .background(subtleBg)
                        .padding(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.profile_fee_note),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = textSecondary
                    )
                }

                GlassButton(
                    text = stringResource(if (uiState.isSavingFee) R.string.profile_saving else R.string.profile_save_fee_btn),
                    enabled = !uiState.isSavingFee && uiState.feeError == null && uiState.jastipFeeInput.isNotBlank(),
                    onClick = onSaveFee,
                    variant = GlassButtonVariant.PRIMARY,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = JastipKuTokens.Surface.minTouchTarget),
                    testTag = "save_jastip_fee_button"
                )
            }
        }

        // CARD B: QRIS PAYMENT SETUP
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge),
            borderColor = hairline,
            testTag = "jastiper_qris_settings_card"
        ) {
            Column(
                modifier = Modifier.padding(if (isCompactPhone) 14.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val hasQris = user?.hasQris == true || !user?.qrisImageUrl.isNullOrBlank()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(PresUEmeraldLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = PresUEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.profile_qris_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = textPrimary
                            )
                            Text(
                                text = stringResource(
                                    if (hasQris) R.string.profile_qris_ready_subtitle
                                    else R.string.profile_qris_empty_subtitle
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    GlassBadge(
                        text = stringResource(
                            if (hasQris) R.string.profile_qris_active_badge
                            else R.string.profile_qris_unset_badge
                        ),
                        color = if (hasQris) PresUEmerald else PresUAmber,
                        backgroundColor = if (hasQris) PresUEmeraldLight else Color(0xFFFEF3C7)
                    )
                }

                // Inline upload progress when active
                if (uiState.isUploadingQris && uiState.qrisPreviewUri == null) {
                    val progress = uiState.qrisUploadProgress
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.sm))
                            .background(subtleBg)
                            .padding(10.dp)
                            .testTag("qris_card_upload_progress")
                    ) {
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                color = PresUEmerald,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = stringResource(R.string.profile_qris_processing_pct, (progress * 100).toInt()),
                                fontFamily = JastipKuFontFamilies.mono,
                                fontSize = 11.sp,
                                color = textSecondary
                            )
                        } else {
                            LinearProgressIndicator(
                                color = PresUEmerald,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                            )
                            Text(stringResource(R.string.profile_qris_processing), fontSize = 11.sp, color = textSecondary)
                        }
                    }
                }

                // Inline error state when upload/delete fails without preview modal open
                val cardQrisError = uiState.qrisError
                if (cardQrisError != null && uiState.qrisPreviewUri == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.sm))
                            .background(PresURose.copy(alpha = 0.12f))
                            .border(BorderStroke(1.dp, PresURose.copy(alpha = 0.45f)), RoundedCornerShape(JastipKuTokens.Radius.sm))
                            .padding(10.dp)
                            .testTag("profile_qris_card_error"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = PresURose,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = cardQrisError,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                            color = PresURose,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onPickQrisClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(stringResource(R.string.profile_repick), color = PresURose, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                if (!user?.qrisImageUrl.isNullOrBlank()) {
                    val qrisUrl = user!!.qrisImageUrl!!
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(184.dp)
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.card))
                            .background(Color.White)
                            .border(BorderStroke(1.dp, hairline), RoundedCornerShape(JastipKuTokens.Radius.card))
                            .clickable { onPreviewCurrentQris(qrisUrl) }
                            .testTag("profile_qris_thumbnail"),
                        contentAlignment = Alignment.Center
                    ) {
                        key(qrisUrl, qrisPreviewRetryKey) {
                            val density = LocalDensity.current
                            val thumbH = remember(density) { with(density) { 184.dp.roundToPx() } }
                            val thumbRequest = remember(context, qrisUrl, qrisPreviewRetryKey, thumbH) {
                                ImageRequest.Builder(context)
                                    .data(qrisUrl)
                                    .size(thumbH * 2, thumbH)
                                    .setParameter("retry_nonce", qrisPreviewRetryKey, memoryCacheKey = null)
                                    .crossfade(120)
                                    .build()
                            }
                            val thumbPainter = rememberAsyncImagePainter(model = thumbRequest)

                            Image(
                                painter = thumbPainter,
                                contentDescription = stringResource(R.string.profile_qris_content_desc),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            )

                            when (thumbPainter.state) {
                                is AsyncImagePainter.State.Loading -> {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(26.dp), color = PresUBlue)
                                        Text(
                                            text = stringResource(R.string.profile_qris_loading_preview),
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = JastipKuTokens.Colors.Light.inkSecondary
                                        )
                                    }
                                }
                                is AsyncImagePainter.State.Error -> {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = PresURose,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.profile_qris_load_failed),
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = PresURose
                                        )
                                        OutlinedButton(
                                            onClick = { qrisPreviewRetryKey += 1 },
                                            shape = ProfilePillShape,
                                            border = BorderStroke(1.dp, PresUBlue.copy(alpha = 0.5f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 40.dp)
                                                .testTag("profile_qris_preview_retry_button")
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = PresUBlue, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.common_reload), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PresUBlue)
                                        }
                                    }
                                }
                                else -> {}
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(JastipKuTokens.Radius.pill),
                            color = Color(0xCC0B1220),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Text(
                                    text = stringResource(R.string.profile_qris_zoom),
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.profile_qris_zoom_hint),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = textSecondary
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.sm))
                            .background(subtleBg)
                            .padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.profile_qris_empty_info),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 16.sp),
                            color = textSecondary
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasQris) {
                        OutlinedButton(
                            onClick = onDeleteQrisClick,
                            enabled = !uiState.isUploadingQris,
                            border = BorderStroke(1.dp, PresURose.copy(alpha = 0.75f)),
                            shape = RoundedCornerShape(JastipKuTokens.Radius.pill),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                                .testTag("delete_qris_button")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = PresURose, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.profile_qris_delete_btn),
                                fontFamily = JastipKuFontFamilies.primary,
                                color = PresURose,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    GlassButton(
                        text = when {
                            uiState.isUploadingQris -> stringResource(R.string.profile_uploading)
                            hasQris -> stringResource(R.string.profile_qris_replace_btn)
                            else -> stringResource(R.string.profile_qris_upload_btn)
                        },
                        enabled = !uiState.isUploadingQris,
                        onClick = onPickQrisClick,
                        variant = GlassButtonVariant.EMERALD,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = JastipKuTokens.Surface.minTouchTarget),
                        testTag = "upload_qris_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentStatsRow(
    user: User,
    isCompactPhone: Boolean,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val cellPadding = if (isCompactPhone) 10.dp else 14.dp
    val activeLocale = LocalAppLanguage.current.toFormattingLocale()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 8.dp else 10.dp)
    ) {
        GlassCard(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(JastipKuTokens.Radius.card),
            borderColor = hairline
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(cellPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = LocaleFormatUtils.formatInteger(user.totalOrders, activeLocale),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JastipKuFontFamilies.mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompactPhone) 18.sp else 20.sp,
                        color = accentColor
                    ),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.profile_stat_orders),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JastipKuFontFamilies.compact,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        GlassCard(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(JastipKuTokens.Radius.card),
            borderColor = hairline
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(cellPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = LocaleFormatUtils.formatInteger(user.completedTrips, activeLocale),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JastipKuFontFamilies.mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompactPhone) 18.sp else 20.sp,
                        color = PresUEmerald
                    ),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.profile_stat_completed_trips),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JastipKuFontFamilies.compact,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        GlassCard(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(JastipKuTokens.Radius.card),
            borderColor = hairline
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(cellPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = PresUAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = LocaleFormatUtils.formatDecimal(user.rating, 1, activeLocale),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JastipKuFontFamilies.mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactPhone) 18.sp else 20.sp,
                            color = textPrimary
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.profile_stat_rating),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JastipKuFontFamilies.compact,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit = {},
    testTag: String? = null,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isDark) Color(0x280066FF) else JastipKuTokens.Colors.Light.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JastipKuFontFamilies.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
                color = textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = textSecondary
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = if (isDark) LiquidTextMuted else JastipKuTokens.Colors.Light.inkMuted,
            modifier = Modifier.size(13.dp)
        )
    }
}

@Composable
private fun NotificationSettingsDialog(
    savedPreferences: NotificationPreferences,
    onDismiss: () -> Unit,
    onSave: (chatEnabled: Boolean, orderUpdateEnabled: Boolean, soundEnabled: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary

    var chatNotif by remember(savedPreferences) { mutableStateOf(savedPreferences.chatNotificationsEnabled) }
    var orderUpdateNotif by remember(savedPreferences) { mutableStateOf(savedPreferences.orderUpdateNotificationsEnabled) }
    var soundNotif by remember(savedPreferences) { mutableStateOf(savedPreferences.soundAndVibrationEnabled) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission outcome respected seamlessly by AndroidLocalNotificationDispatcher */ }

    JastipKuAlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
        title = {
            Text(
                text = stringResource(R.string.profile_notifications_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JastipKuFontFamilies.primary,
                    fontWeight = FontWeight.Bold
                ),
                color = textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.profile_notif_chat_title), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = textPrimary)
                        Text(stringResource(R.string.profile_notif_chat_desc), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = textSecondary)
                    }
                    Switch(
                        checked = chatNotif,
                        onCheckedChange = { chatNotif = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PresUBlue),
                        modifier = Modifier.testTag("notif_switch_chat")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.profile_notif_order_title), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = textPrimary)
                        Text(stringResource(R.string.profile_notif_order_desc), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = textSecondary)
                    }
                    Switch(
                        checked = orderUpdateNotif,
                        onCheckedChange = { orderUpdateNotif = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PresUBlue),
                        modifier = Modifier.testTag("notif_switch_order_update")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.profile_notif_sound_title), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = textPrimary)
                        Text(stringResource(R.string.profile_notif_sound_desc), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = textSecondary)
                    }
                    Switch(
                        checked = soundNotif,
                        onCheckedChange = { soundNotif = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PresUBlue),
                        modifier = Modifier.testTag("notif_switch_sound")
                    )
                }

                Text(
                    text = stringResource(R.string.profile_notif_footer),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = textSecondary
                )
            }
        },
        confirmButton = {
            GlassButton(
                text = stringResource(R.string.common_save),
                onClick = {
                    if ((chatNotif || orderUpdateNotif) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    onSave(chatNotif, orderUpdateNotif, soundNotif)
                },
                variant = GlassButtonVariant.PRIMARY,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                testTag = "notif_save_button"
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("notif_cancel_button")
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        },
        containerColor = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.surface
    )
}

@Composable
private fun LanguagePickerDialog(
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val palette = if (isDark) JastipKuTokens.Colors.Dark else JastipKuTokens.Colors.Light
    val textPrimary = palette.inkPrimary
    val textSecondary = palette.inkSecondary
    val hairline = if (isDark) LiquidGlassBorder else palette.hairlineBorder

    JastipKuAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("language_picker_dialog"),
        shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
        containerColor = if (isDark) LiquidGlassSurface else palette.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.profile_language_dialog_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.profile_language_dialog_desc),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    ),
                    color = textSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                AppLanguage.entries.forEach { language ->
                    val isSelected = language == currentLanguage
                    val optionTag = "language_option_${language.bcp47Tag.replace('-', '_')}"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                            .background(
                                if (isSelected) palette.accentSoft else palette.surfaceSecondary
                            )
                            .border(
                                BorderStroke(
                                    JastipKuTokens.Surface.hairlineWidth,
                                    if (isSelected) palette.accent else hairline
                                ),
                                RoundedCornerShape(JastipKuTokens.Radius.cardCompact)
                            )
                            .semantics { role = Role.RadioButton }
                            .clickable { onSelectLanguage(language) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag(optionTag),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = palette.accent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = language.nativeLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp
                                ),
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = language.shortCode,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JastipKuFontFamilies.mono,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) palette.accent else textSecondary,
                                maxLines = 1
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = JastipKuTokens.Surface.minTouchTarget)
                    .testTag("language_picker_close_button")
            ) {
                Text(
                    text = stringResource(R.string.common_close),
                    fontFamily = JastipKuFontFamilies.primary,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
            }
        }
    )
}

@Composable
private fun CampusSecurityDialog(user: User?, onDismiss: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary

    JastipKuAlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = PresUEmerald,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.profile_security_dialog_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                        .background(if (isDark) Color(0x330066FF) else JastipKuTokens.Colors.Light.accentSoft)
                        .padding(12.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PresUEmerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.profile_security_ktm_verified),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PresUBlue
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                R.string.profile_security_name,
                                user?.fullName ?: stringResource(R.string.common_presuniv_student)
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = textPrimary
                        )
                        Text(
                            text = stringResource(
                                R.string.profile_security_major,
                                user?.major ?: stringResource(R.string.jastiper_detail_default_major)
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = textPrimary
                        )
                        Text(
                            text = stringResource(R.string.profile_security_campus),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = textSecondary
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.profile_security_rules),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = textSecondary
                )
            }
        },
        confirmButton = {
            GlassButton(
                text = stringResource(R.string.common_close),
                onClick = onDismiss,
                variant = GlassButtonVariant.PRIMARY,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
            )
        },
        containerColor = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.surface
    )
}

@Composable
private fun CampusHelpFaqDialog(onDismiss: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary

    JastipKuAlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(JastipKuTokens.Radius.sheet),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = null,
                    tint = PresUBlue,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.profile_help_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.profile_faq_q1),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = textPrimary
                )
                Text(
                    text = stringResource(R.string.profile_faq_q2),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = textPrimary
                )
                Text(
                    text = stringResource(R.string.profile_faq_q3),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = textPrimary
                )
            }
        },
        confirmButton = {
            GlassButton(
                text = stringResource(R.string.common_understood),
                onClick = onDismiss,
                variant = GlassButtonVariant.PRIMARY,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
            )
        },
        containerColor = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.surface
    )
}
