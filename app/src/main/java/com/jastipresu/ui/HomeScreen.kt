package com.jastipresu.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jastipresu.R
import com.jastipresu.data.util.LocaleFormatUtils
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.JastiperTrip
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.PersonalRecommendation
import com.jastipresu.domain.model.RecentActivity
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.components.CreateTripSheet
import com.jastipresu.ui.components.GlassAvatar
import com.jastipresu.ui.components.GlassBackground
import com.jastipresu.ui.components.GlassBadge
import com.jastipresu.ui.components.GlassButton
import com.jastipresu.ui.components.GlassButtonVariant
import com.jastipresu.ui.components.GlassCard
import com.jastipresu.ui.components.GlassSectionHeader
import com.jastipresu.ui.components.GlassSegmentedControl
import com.jastipresu.ui.components.ManageTripSheet
import com.jastipresu.ui.components.OrderDetailSheet
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassCard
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
import com.jastipresu.ui.theme.rememberReducedMotionEnabled
import com.jastipresu.viewmodel.HomeViewModel

private val HomeCardLargeShape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge)
private val HomeCardShape = RoundedCornerShape(JastipKuTokens.Radius.card)
private val HomeCardCompactShape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact)
private val HomeIconBoxShape = RoundedCornerShape(16.dp)
private val HomeActivityIconShape = RoundedCornerShape(13.dp)
private val HomeProgressShape = RoundedCornerShape(3.dp)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToMessages: () -> Unit = {},
    onChatWithJastiper: (String) -> Unit = { onNavigateToMessages() },
    onNavigateToExplore: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
    showBackground: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()
    val reducedMotion = rememberReducedMotionEnabled()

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

            val recentActivitiesSlice = remember(uiState.recentActivities) {
                uiState.recentActivities.take(3)
            }
            val itemFadeSpec = remember(reducedMotion) {
                if (reducedMotion) null else tween<Float>(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing)
            }
            val itemPlacementSpec = remember(reducedMotion) {
                if (reducedMotion) null else tween<androidx.compose.ui.unit.IntOffset>(JastipKuTokens.Duration.nav, easing = FastOutSlowInEasing)
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .testTag("home_screen_content"),
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomListClearance),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. LARGE EDITORIAL TOP HEADER ("JastipKu") + UTILITY ACTIONS + MODE SWITCHER
                    item(key = "home_editorial_header", contentType = "home_header") {
                        val defaultStudentName = stringResource(R.string.common_default_student_name)
                        val defaultMajor = stringResource(R.string.jastiper_detail_default_major)
                        val defaultBatch = stringResource(R.string.common_default_batch)
                        HomeEditorialHeader(
                            userName = uiState.user?.fullName ?: defaultStudentName,
                            majorBatch = "${uiState.user?.major ?: defaultMajor} · ${uiState.user?.batch ?: defaultBatch}",
                            avatarPhotoUrl = uiState.user?.photoUrl,
                            currentMode = uiState.currentMode,
                            horizontalPadding = horizontalPadding,
                            isCompactPhone = isCompactPhone,
                            onNotificationClick = onNavigateToMessages,
                            onAvatarClick = onNavigateToProfile,
                            onModeSelected = { index ->
                                if ((index == 0 && uiState.currentMode != UserMode.BUYER) ||
                                    (index == 1 && uiState.currentMode != UserMode.JASTIPER)
                                ) {
                                    viewModel.toggleMode()
                                }
                            },
                            modifier = Modifier.padding(bottom = 14.dp)
                        )
                    }

                    // 2. DASHBOARD CONTENT (Keyed LazyColumn sections instead of full-tree SizeTransform)
                    if (uiState.currentMode == UserMode.BUYER) {
                        item(key = "buyer_active_order_section", contentType = "buyer_hero_order") {
                            BuyerActiveOrderSection(
                                currentOrder = uiState.currentOrder,
                                horizontalPadding = horizontalPadding,
                                isCompactPhone = isCompactPhone,
                                onOpenOrderDetail = { order -> viewModel.openOrderDetail(order) },
                                onChatJastiper = {
                                    val jastiperId = uiState.currentOrder?.jastiperId ?: "usr_4"
                                    onChatWithJastiper(jastiperId)
                                },
                                onExploreClick = onNavigateToExplore,
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .animateItem(
                                        fadeInSpec = itemFadeSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeSpec
                                    )
                            )
                        }

                        item(key = "buyer_recommendations_section", contentType = "buyer_recommendations") {
                            BuyerRecommendationsSection(
                                recommendations = uiState.recommendations,
                                horizontalPadding = horizontalPadding,
                                isCompactPhone = isCompactPhone,
                                onExploreClick = onNavigateToExplore,
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .animateItem(
                                        fadeInSpec = itemFadeSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeSpec
                                    )
                            )
                        }

                        item(key = "buyer_recent_activity_header", contentType = "section_header") {
                            GlassSectionHeader(
                                title = stringResource(R.string.home_recent_activity_title),
                                actionText = stringResource(R.string.nav_explore),
                                onActionClick = onNavigateToExplore,
                                modifier = Modifier
                                    .padding(horizontal = horizontalPadding)
                                    .animateItem(
                                        fadeInSpec = itemFadeSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeSpec
                                    )
                            )
                        }

                        if (recentActivitiesSlice.isNotEmpty()) {
                            items(
                                items = recentActivitiesSlice,
                                key = { "activity_${it.id}" },
                                contentType = { "recent_activity" }
                            ) { activity ->
                                BuyerRecentActivityRow(
                                    activity = activity,
                                    horizontalPadding = horizontalPadding,
                                    onClick = {
                                        viewModel.openOrderDetailById(activity.relatedOrderId ?: "JP-882")
                                    },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = itemFadeSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeSpec
                                    )
                                )
                            }
                        } else {
                            item(key = "buyer_recent_activity_empty", contentType = "empty_card") {
                                BuyerRecentActivityEmptyCard(
                                    horizontalPadding = horizontalPadding,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = itemFadeSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeSpec
                                    )
                                )
                            }
                        }
                    } else {
                        item(key = "jastiper_active_trip_section", contentType = "jastiper_trip") {
                            JastiperActiveTripSection(
                                trip = uiState.activeTrip,
                                horizontalPadding = horizontalPadding,
                                isCompactPhone = isCompactPhone,
                                onCreateTripClick = { viewModel.showCreateTripSheet() },
                                onManageTripClick = { viewModel.showManageTripSheet() },
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .animateItem(
                                        fadeInSpec = itemFadeSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeSpec
                                    )
                            )
                        }

                        item(key = "jastiper_metrics_section", contentType = "jastiper_metrics") {
                            JastiperMetricsSection(
                                trip = uiState.activeTrip,
                                orders = uiState.allOrders,
                                horizontalPadding = horizontalPadding,
                                onManageTripClick = { viewModel.showManageTripSheet() },
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .animateItem(
                                        fadeInSpec = itemFadeSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeSpec
                                    )
                            )
                        }

                        item(key = "jastiper_latest_request_section", contentType = "jastiper_request") {
                            JastiperLatestRequestSection(
                                trip = uiState.activeTrip,
                                orders = uiState.allOrders,
                                horizontalPadding = horizontalPadding,
                                onManageTripClick = { viewModel.showManageTripSheet() },
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .animateItem(
                                        fadeInSpec = itemFadeSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeSpec
                                    )
                            )
                        }

                        if (uiState.activeTrip != null) {
                            item(key = "jastiper_create_trip_cta", contentType = "jastiper_cta") {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = horizontalPadding)
                                        .animateItem(
                                            fadeInSpec = itemFadeSpec,
                                            placementSpec = itemPlacementSpec,
                                            fadeOutSpec = itemFadeSpec
                                        )
                                ) {
                                    GlassButton(
                                        text = stringResource(R.string.home_create_new_trip_btn),
                                        onClick = { viewModel.showCreateTripSheet() },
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

                // FEEDBACK SNACKBAR (Positioned cleanly above the floating bottom nav & gesture bar)
                AnimatedVisibility(
                    visible = uiState.feedbackMessage != null,
                    enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing)),
                    exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .imePadding()
                        .padding(start = horizontalPadding, end = horizontalPadding, bottom = 92.dp)
                ) {
                    uiState.feedbackMessage?.let { msg ->
                        Snackbar(
                            action = {
                                TextButton(onClick = { viewModel.clearFeedbackMessage() }) {
                                    Text(
                                        text = stringResource(R.string.common_close),
                                        color = if (isDark) PresUSkyBlue else Color(0xFF93C5FD),
                                        fontFamily = JastipKuFontFamilies.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            },
                            containerColor = if (isDark) LiquidGlassCard else Color(0xFF0B1220),
                            contentColor = Color.White,
                            shape = HomeCardCompactShape
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }

    // CONTEXTUAL MODALS / BOTTOM SHEETS
    uiState.selectedOrderForDetail?.let { order ->
        OrderDetailSheet(
            order = order,
            onDismiss = { viewModel.closeOrderDetail() },
            onChatWithJastiper = { jastiperId ->
                viewModel.closeOrderDetail()
                onChatWithJastiper(jastiperId)
            },
            onCancelOrder = { orderId ->
                viewModel.updateOrderStatus(orderId, OrderStatus.CANCELLED)
            },
            isJastiperMode = uiState.currentMode == UserMode.JASTIPER,
            onUpdateStatus = if (uiState.currentMode == UserMode.JASTIPER) viewModel::updateOrderStatus else null,
            qrisUrl = uiState.orderQrisUrls[order.id],
            isQrisLoading = uiState.qrisLoadingOrderId == order.id,
            qrisError = uiState.qrisErrorByOrderId[order.id],
            onRetryLoadQris = { viewModel.loadQrisForOrder(order) },
            isHandoverActionInFlight = uiState.confirmingOrderIds.contains(order.id),
            onJastiperConfirmHandover = viewModel::confirmJastiperHandover,
            onBuyerConfirmReceived = viewModel::confirmBuyerOrderReceived
        )
    }

    if (uiState.isCreateTripSheetVisible) {
        val defaultFee = LocaleFormatUtils.formatIdr(5000L, LocalAppLanguage.current.toFormattingLocale())
        CreateTripSheet(
            defaultJastipFee = uiState.user?.defaultJastipFee ?: defaultFee,
            onDismiss = { viewModel.hideCreateTripSheet() },
            onCreateTrip = { destId, destName, depTime, retTime, maxOrders, fee, notes, locShare ->
                viewModel.createTrip(destId, destName, depTime, retTime, maxOrders, fee, notes, locShare)
            }
        )
    }

    if (uiState.isManageTripSheetVisible && uiState.activeTrip != null) {
        val tripOrders = uiState.allOrders.filter { it.tripId == uiState.activeTrip?.id }
        ManageTripSheet(
            trip = uiState.activeTrip!!,
            orders = tripOrders,
            onDismiss = { viewModel.hideManageTripSheet() },
            onUpdateStatus = { status -> viewModel.updateTripStatus(status) },
            onToggleLocationSharing = { enabled -> viewModel.toggleLocationSharing(enabled) },
            onUpdateOrderStatus = { orderId, newStatus -> viewModel.updateOrderStatus(orderId, newStatus) },
            onDeleteTrip = { tripId -> viewModel.deleteTrip(tripId) }
        )
    }
}

@Composable
private fun HomeEditorialHeader(
    userName: String,
    majorBatch: String,
    avatarPhotoUrl: String?,
    currentMode: UserMode,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    isCompactPhone: Boolean,
    onNotificationClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onModeSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val defaultStudentName = stringResource(R.string.common_default_student_name)
    val firstName = remember(userName, defaultStudentName) {
        userName.trim().substringBefore(" ").ifBlank { defaultStudentName }
    }
    val modeLabels = listOf(
        stringResource(R.string.mode_buyer_short),
        stringResource(R.string.mode_jastiper_short)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
    ) {
        // Top Utility Row: Brand Crest + Campus Context on left, 48dp Notification + Avatar on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_jastipresu_logo),
                    contentDescription = stringResource(R.string.home_logo_content_desc),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(BorderStroke(1.dp, hairline), CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (currentMode == UserMode.BUYER) R.string.home_badge_buyer_hub
                            else R.string.home_badge_jastiper_workspace
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JastipKuFontFamilies.compact,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = if (isDark) PresUSkyBlue else PresUBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.campus_subtitle_presuniv),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp
                        ),
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Notification Bell (48dp accessible touch target)
                Box(
                    modifier = Modifier
                        .size(JastipKuTokens.Surface.minTouchTarget)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = PresUBlue),
                            onClick = onNotificationClick
                        )
                        .testTag("top_bar_notifications_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else JastipKuTokens.Colors.Light.surfaceSecondary)
                            .border(BorderStroke(1.dp, hairline), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = stringResource(R.string.home_notifications_content_desc),
                            tint = textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 7.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(PresURose)
                        )
                    }
                }

                // User Avatar (48dp accessible touch target)
                Box(
                    modifier = Modifier
                        .size(JastipKuTokens.Surface.minTouchTarget)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = PresUBlue),
                            onClick = onAvatarClick
                        )
                        .testTag("top_bar_avatar_button"),
                    contentAlignment = Alignment.Center
                ) {
                    GlassAvatar(
                        name = userName,
                        photoUrl = avatarPhotoUrl,
                        size = 40.dp,
                        isOnline = true
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Large Bold Apple Music-inspired Title
        Text(
            text = "JastipKu",
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = JastipKuFontFamilies.primary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isCompactPhone) 30.sp else 36.sp,
                lineHeight = if (isCompactPhone) 36.sp else 42.sp,
                letterSpacing = (-0.9).sp
            ),
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("home_large_brand_title")
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.home_greeting_subtitle, firstName, majorBatch),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JastipKuFontFamilies.primary,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
            ),
            color = textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(18.dp))

        GlassSegmentedControl(
            items = modeLabels,
            selectedIndex = if (currentMode == UserMode.BUYER) 0 else 1,
            onItemSelected = onModeSelected,
            testTag = "home_mode_segmented_control"
        )
    }
}

@Composable
private fun BuyerActiveOrderSection(
    currentOrder: JastipOrder?,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    isCompactPhone: Boolean,
    onOpenOrderDetail: (JastipOrder) -> Unit,
    onChatJastiper: () -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue

    Column(
        modifier = modifier.padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassSectionHeader(
            title = stringResource(R.string.home_active_orders_title),
            actionText = if (currentOrder != null) stringResource(R.string.home_detail_action) else null,
            onActionClick = { currentOrder?.let { onOpenOrderDetail(it) } }
        )

        if (currentOrder != null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HomeCardLargeShape,
                onClick = { onOpenOrderDetail(currentOrder) },
                testTag = "buyer_hero_order_card"
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isCompactPhone) 66.dp else 74.dp)
                                .clip(HomeCardCompactShape)
                                .background(PresUBlueLight)
                                .border(BorderStroke(1.dp, hairline), HomeCardCompactShape)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_macchiato),
                                contentDescription = currentOrder.itemName,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassBadge(
                                    text = currentOrder.status.localizedLabel(),
                                    color = PresUEmerald,
                                    backgroundColor = PresUEmeraldLight
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = currentOrder.timestamp.ifBlank { currentOrder.orderTime },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    color = textSecondary,
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = currentOrder.itemName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    lineHeight = 21.sp
                                ),
                                color = textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = stringResource(
                                    R.string.home_order_by_place,
                                    currentOrder.jastiperName,
                                    currentOrder.destinationName
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = hairline, thickness = JastipKuTokens.Surface.hairlineWidth)
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassButton(
                            text = stringResource(R.string.home_chat_jastiper_btn),
                            onClick = onChatJastiper,
                            variant = GlassButtonVariant.SECONDARY,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = JastipKuTokens.Surface.minTouchTarget),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        )

                        GlassButton(
                            text = stringResource(R.string.home_view_detail_btn),
                            onClick = { onOpenOrderDetail(currentOrder) },
                            variant = GlassButtonVariant.PRIMARY,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = JastipKuTokens.Surface.minTouchTarget),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        )
                    }
                }
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HomeCardLargeShape
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(HomeIconBoxShape)
                            .background(if (isDark) PresUSkyBlue.copy(alpha = 0.14f) else PresUBlueLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingBag,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.home_no_active_order_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_no_active_order_desc),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    GlassButton(
                        text = stringResource(R.string.home_explore_jastiper_btn),
                        onClick = onExploreClick,
                        variant = GlassButtonVariant.PRIMARY,
                        modifier = Modifier.heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                    )
                }
            }
        }
    }
}

@Composable
private fun BuyerRecommendationsSection(
    recommendations: List<PersonalRecommendation>,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    isCompactPhone: Boolean,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val recCardWidth = if (isCompactPhone) 172.dp else 192.dp

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassSectionHeader(
            title = stringResource(R.string.home_recommendations_title),
            actionText = stringResource(R.string.common_see_all),
            onActionClick = onExploreClick,
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )

        if (recommendations.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_recommendations_carousel"),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = horizontalPadding)
            ) {
                items(
                    items = recommendations,
                    key = { it.id },
                    contentType = { "recommendation_card" }
                ) { rec ->
                    RecommendationEditorialCard(
                        recommendation = rec,
                        cardWidth = recCardWidth,
                        onClick = onExploreClick
                    )
                }
            }
        } else {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
                shape = HomeCardShape,
                onClick = onExploreClick
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.home_recommendations_empty),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BuyerRecentActivityRow(
    activity: RecentActivity,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        shape = HomeCardShape,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(HomeActivityIconShape)
                    .background(if (isDark) PresUEmerald.copy(alpha = 0.18f) else PresUEmeraldLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = PresUEmerald,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    ),
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${activity.storeOrPlace} · ${activity.timeAgo}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            GlassBadge(
                text = stringResource(R.string.home_activity_completed_badge),
                color = PresUEmerald,
                backgroundColor = PresUEmeraldLight,
                hasDot = false
            )
        }
    }
}

@Composable
private fun BuyerRecentActivityEmptyCard(
    horizontalPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        shape = HomeCardShape
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.home_recent_activity_empty),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = textSecondary
            )
        }
    }
}

@Composable
private fun RecommendationEditorialCard(
    recommendation: PersonalRecommendation,
    cardWidth: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue

    val headerStripBrush = remember(isDark) {
        Brush.linearGradient(
            if (isDark) {
                listOf(Color(0x280066FF), Color(0x1838BDF8))
            } else {
                listOf(Color(0xFFF3F7FF), Color(0xFFEAF2FF))
            }
        )
    }

    GlassCard(
        modifier = Modifier.width(cardWidth),
        shape = HomeCardShape,
        onClick = onClick
    ) {
        Column {
            // Subtle Apple Music-style tinted header strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerStripBrush)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                GlassBadge(
                    text = recommendation.tag,
                    color = accentColor,
                    backgroundColor = Color.White,
                    hasDot = false
                )
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = recommendation.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JastipKuFontFamilies.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    ),
                    color = textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.heightIn(min = 40.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = recommendation.spotName,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = hairline, thickness = JastipKuTokens.Surface.hairlineWidth)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = recommendation.estPrice,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JastipKuFontFamilies.mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = PresUAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        val activeLocale = LocalAppLanguage.current.toFormattingLocale()
                        Text(
                            text = LocaleFormatUtils.formatDecimal(5.0f, 1, activeLocale),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JastipKuFontFamilies.mono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JastiperActiveTripSection(
    trip: JastiperTrip?,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    isCompactPhone: Boolean,
    onCreateTripClick: () -> Unit,
    onManageTripClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val activeLocale = LocalAppLanguage.current.toFormattingLocale()

    Column(
        modifier = modifier.padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassSectionHeader(
            title = stringResource(R.string.home_my_active_trip_title),
            actionText = if (trip != null) stringResource(R.string.home_manage_action) else null,
            onActionClick = { if (trip != null) onManageTripClick() }
        )

        if (trip != null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HomeCardLargeShape,
                onClick = onManageTripClick,
                testTag = "jastiper_active_trip_card"
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isCompactPhone) 68.dp else 76.dp)
                                .clip(HomeCardCompactShape)
                                .background(PresUBlueLight)
                                .border(BorderStroke(1.dp, hairline), HomeCardCompactShape)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_aeon_deltamas),
                                contentDescription = trip.destinationName,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = trip.destinationName,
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
                                GlassBadge(
                                    text = trip.status.localizedLabel(),
                                    color = PresUEmerald,
                                    backgroundColor = PresUEmeraldLight
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = stringResource(R.string.home_return_estimate, trip.returnEstimate),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            val capacityRatio = trip.currentOrdersCount.toFloat() / trip.maxOrders.coerceAtLeast(1)
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_order_capacity_label),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = textSecondary
                                    )
                                    Text(
                                        text = "${LocaleFormatUtils.formatInteger(trip.currentOrdersCount, activeLocale)}/${LocaleFormatUtils.formatInteger(trip.maxOrders, activeLocale)} (${LocaleFormatUtils.formatInteger((capacityRatio * 100).toInt(), activeLocale)}%)",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JastipKuFontFamilies.mono,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        color = accentColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                LinearProgressIndicator(
                                    progress = { capacityRatio.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(HomeProgressShape),
                                    color = accentColor,
                                    trackColor = if (isDark) Color.White.copy(alpha = 0.1f) else Color(0xFFE7EEF8)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    GlassButton(
                        text = stringResource(R.string.home_manage_trip_btn),
                        onClick = onManageTripClick,
                        variant = GlassButtonVariant.PRIMARY,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                    )
                }
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HomeCardLargeShape
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(HomeIconBoxShape)
                            .background(if (isDark) PresUEmerald.copy(alpha = 0.18f) else PresUEmeraldLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeliveryDining,
                            contentDescription = null,
                            tint = PresUEmerald,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.home_no_active_trip_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_no_active_trip_desc),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    GlassButton(
                        text = stringResource(R.string.home_create_new_trip_btn),
                        onClick = onCreateTripClick,
                        variant = GlassButtonVariant.EMERALD,
                        modifier = Modifier.heightIn(min = JastipKuTokens.Surface.minTouchTarget)
                    )
                }
            }
        }
    }
}

@Composable
private fun JastiperMetricsSection(
    trip: JastiperTrip?,
    orders: List<JastipOrder>,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onManageTripClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val counts = remember(trip?.id, orders) {
        var pending = 0
        var shopping = 0
        var ready = 0
        val tripId = trip?.id
        for (o in orders) {
            if (tripId == null || o.tripId == tripId) {
                when (o.status) {
                    OrderStatus.PENDING -> pending++
                    OrderStatus.SHOPPING, OrderStatus.ACCEPTED -> shopping++
                    OrderStatus.READY -> ready++
                    else -> {}
                }
            }
        }
        Triple(pending, shopping, ready)
    }

    Column(
        modifier = modifier.padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassSectionHeader(
            title = stringResource(R.string.home_order_summary_title),
            actionText = stringResource(R.string.common_see_all),
            onActionClick = onManageTripClick
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            JastiperMetricCard(
                count = counts.first,
                label = stringResource(R.string.home_metric_pending),
                accentColor = PresUAmber,
                onClick = onManageTripClick,
                modifier = Modifier.weight(1f)
            )
            JastiperMetricCard(
                count = counts.second,
                label = stringResource(R.string.home_metric_shopping),
                accentColor = PresUEmerald,
                onClick = onManageTripClick,
                modifier = Modifier.weight(1f)
            )
            JastiperMetricCard(
                count = counts.third,
                label = stringResource(R.string.home_metric_ready),
                accentColor = accentColor,
                onClick = onManageTripClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun JastiperLatestRequestSection(
    trip: JastiperTrip?,
    orders: List<JastipOrder>,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onManageTripClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val latestPendingRequest = remember(trip?.id, orders) {
        val tripId = trip?.id
        orders.firstOrNull { (tripId == null || it.tripId == tripId) && it.status == OrderStatus.PENDING }
    }

    Column(
        modifier = modifier.padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassSectionHeader(
            title = stringResource(R.string.home_latest_requests_title),
            actionText = stringResource(R.string.common_see_all),
            onActionClick = onManageTripClick
        )

        if (latestPendingRequest != null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HomeCardShape,
                onClick = onManageTripClick
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassAvatar(
                        name = latestPendingRequest.buyerName.ifBlank { stringResource(R.string.common_presuniv_student) },
                        photoUrl = latestPendingRequest.buyerPhotoUrl,
                        size = 42.dp
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${latestPendingRequest.quantity}x ${latestPendingRequest.itemName}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.home_request_from_location,
                                latestPendingRequest.buyerName,
                                latestPendingRequest.effectiveDeliveryTitle
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    GlassButton(
                        text = stringResource(R.string.home_accept_btn),
                        onClick = onManageTripClick,
                        variant = GlassButtonVariant.PRIMARY,
                        modifier = Modifier.heightIn(min = JastipKuTokens.Surface.minTouchTarget),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HomeCardShape
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.home_no_pending_requests),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun JastiperMetricCard(
    count: Int,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary

    GlassCard(
        modifier = modifier,
        shape = HomeCardShape,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = LocaleFormatUtils.formatInteger(count, LocalAppLanguage.current.toFormattingLocale()),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JastipKuFontFamilies.mono,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JastipKuFontFamilies.compact,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = textSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OrderStatus.localizedLabel(): String = when (this) {
    OrderStatus.PENDING -> stringResource(R.string.order_status_pending)
    OrderStatus.ACCEPTED -> stringResource(R.string.order_status_accepted)
    OrderStatus.SHOPPING -> stringResource(R.string.order_status_shopping)
    OrderStatus.READY -> stringResource(R.string.order_status_ready)
    OrderStatus.COMPLETED -> stringResource(R.string.order_status_completed)
    OrderStatus.CANCELLED -> stringResource(R.string.order_status_cancelled)
    OrderStatus.REJECTED -> stringResource(R.string.order_status_rejected)
}

@Composable
private fun TripStatus.localizedLabel(): String = when (this) {
    TripStatus.EN_ROUTE -> stringResource(R.string.trip_status_otw)
    TripStatus.AT_DESTINATION -> stringResource(R.string.trip_status_at_dest)
    TripStatus.RETURNING -> stringResource(R.string.trip_status_otw_back)
    TripStatus.COMPLETED -> stringResource(R.string.trip_status_completed)
    TripStatus.CANCELLED -> stringResource(R.string.order_status_cancelled)
}
