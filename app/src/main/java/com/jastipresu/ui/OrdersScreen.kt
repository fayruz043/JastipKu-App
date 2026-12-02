package com.jastipresu.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jastipresu.R
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.data.util.LocaleFormatUtils
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.components.DeliveryRouteOptimizationSheet
import com.jastipresu.ui.components.GlassAvatar
import com.jastipresu.ui.components.GlassBadge
import com.jastipresu.ui.components.GlassButton
import com.jastipresu.ui.components.GlassButtonVariant
import com.jastipresu.ui.components.GlassSearchBar
import com.jastipresu.ui.components.GlassSegmentedControl
import com.jastipresu.ui.components.JastipKuAlertDialog
import com.jastipresu.ui.components.OrderDetailSheet
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassCard
import com.jastipresu.ui.theme.LiquidGlassCardLight
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LocalAppLanguage
import com.jastipresu.ui.theme.PresUAmber
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.PresUSkyBlue
import com.jastipresu.ui.theme.rememberReducedMotionEnabled
import com.jastipresu.viewmodel.BuyerOrderFilter
import com.jastipresu.viewmodel.JastiperHistoryFilter
import com.jastipresu.viewmodel.JastiperTripOrderGroup
import com.jastipresu.viewmodel.OrderSectionTab
import com.jastipresu.viewmodel.OrdersUiState
import com.jastipresu.viewmodel.OrdersViewModel

private val OrderCardLargeShape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge)
private val OrderCardShape = RoundedCornerShape(JastipKuTokens.Radius.card)
private val OrderCardCompactShape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact)
private val OrderSmShape = RoundedCornerShape(JastipKuTokens.Radius.sm)
private val OrderThumbShape = RoundedCornerShape(14.dp)
private val OrderMetricBadgeShape = RoundedCornerShape(10.dp)

@Composable
fun OrdersScreen(
    ordersViewModel: OrdersViewModel,
    showBackground: Boolean = false,
    onNavigateToMessages: (conversationId: String) -> Unit = {},
    onNavigateToExplore: () -> Unit = {},
    onNavigateToHome: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by ordersViewModel.uiState.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val reducedMotion = rememberReducedMotionEnabled()
    val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomListClearance = 112.dp + navBarsBottom

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("orders_screen_content")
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
                    .imePadding()
            ) {
                // Header
                OrdersTopHeader(
                    userMode = uiState.currentMode,
                    horizontalPadding = horizontalPadding,
                    isCompactPhone = isCompactPhone
                )

                // Search bar & Aktif / Riwayat Pesanan segmented control
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassSearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = ordersViewModel::onSearchQueryChanged,
                        placeholder = stringResource(R.string.orders_search_short_placeholder),
                        testTag = "orders_search_bar"
                    )

                    val activeCount = if (uiState.currentMode == UserMode.BUYER) {
                        uiState.activeBuyerCount
                    } else {
                        uiState.activeJastiperCount
                    }
                    val archivedCount = if (uiState.currentMode == UserMode.BUYER) {
                        uiState.archivedBuyerCount
                    } else {
                        uiState.archivedJastiperCount
                    }

                    GlassSegmentedControl(
                        items = listOf(
                            stringResource(R.string.orders_tab_active_count, activeCount),
                            stringResource(R.string.orders_tab_history_count, archivedCount)
                        ),
                        selectedIndex = if (uiState.selectedSectionTab == OrderSectionTab.AKTIF) 0 else 1,
                        onItemSelected = { idx ->
                            ordersViewModel.onSectionTabSelected(
                                if (idx == 0) OrderSectionTab.AKTIF else OrderSectionTab.RIWAYAT
                            )
                        },
                        testTag = "orders_section_tabs"
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Feedback Message Bar
                AnimatedVisibility(
                    visible = uiState.feedbackMessage != null,
                    enter = if (reducedMotion) EnterTransition.None else {
                        fadeIn(tween(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing)) +
                            expandVertically(tween(JastipKuTokens.Duration.nav, easing = FastOutSlowInEasing))
                    },
                    exit = if (reducedMotion) ExitTransition.None else {
                        fadeOut(tween(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing)) +
                            shrinkVertically(tween(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing))
                    }
                ) {
                    uiState.feedbackMessage?.let { msg ->
                        Snackbar(
                            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp),
                            shape = OrderCardCompactShape,
                            action = {
                                TextButton(onClick = { ordersViewModel.clearFeedbackMessage() }) {
                                    Text(
                                        text = stringResource(R.string.common_close),
                                        color = if (isDark) PresUSkyBlue else PresUBlue
                                    )
                                }
                            },
                            containerColor = if (isDark) LiquidGlassCard else JastipKuTokens.Colors.Light.inkPrimary,
                            contentColor = Color.White
                        ) {
                            Text(msg, fontSize = 12.sp)
                        }
                    }
                }

                // Mode Content
                if (uiState.currentMode == UserMode.BUYER) {
                    BuyerOrdersView(
                        uiState = uiState,
                        horizontalPadding = horizontalPadding,
                        bottomListClearance = bottomListClearance,
                        isCompactPhone = isCompactPhone,
                        onFilterSelected = ordersViewModel::onBuyerFilterSelected,
                        onOrderClick = ordersViewModel::selectOrderForDetail,
                        onChatClick = { order ->
                            ordersViewModel.openChatWithUser(
                                otherUserId = order.jastiperId,
                                otherUserName = order.jastiperName,
                                orderContext = "Order #${order.id} · ${order.destinationName}",
                                relatedOrderId = order.id,
                                otherUserPhotoUrl = order.jastiperPhotoUrl,
                                onNavigateToMessages = onNavigateToMessages
                            )
                        },
                        onCancelOrder = ordersViewModel::cancelOrder,
                        onConfirmReceivedClick = ordersViewModel::requestBuyerReceiptConfirmation,
                        onExploreClick = onNavigateToExplore
                    )
                } else {
                    JastiperOrdersView(
                        uiState = uiState,
                        horizontalPadding = horizontalPadding,
                        bottomListClearance = bottomListClearance,
                        isCompactPhone = isCompactPhone,
                        reducedMotion = reducedMotion,
                        onHistoryFilterSelected = ordersViewModel::onJastiperHistoryFilterSelected,
                        onToggleGroupExpansion = ordersViewModel::toggleTripGroupExpansion,
                        onOrderClick = ordersViewModel::selectOrderForDetail,
                        onChatClick = { order ->
                            ordersViewModel.openChatWithUser(
                                otherUserId = order.buyerId,
                                otherUserName = order.buyerName,
                                orderContext = "Order #${order.id} · ${order.destinationName}",
                                relatedOrderId = order.id,
                                otherUserPhotoUrl = order.buyerPhotoUrl,
                                onNavigateToMessages = onNavigateToMessages
                            )
                        },
                        onUpdateStatus = ordersViewModel::updateOrderStatus,
                        onJastiperHandoverClick = ordersViewModel::requestJastiperHandover,
                        onPromptPriceUpdate = ordersViewModel::openPriceUpdateDialog,
                        onOptimizeRouteClick = { group ->
                            ordersViewModel.openDeliveryRouteForTrip(
                                tripId = group.tripId,
                                fallbackDestinationName = group.destinationName
                            )
                        },
                        onCreateTripClick = onNavigateToHome
                    )
                }
            }
        }

        // Order Detail Bottom Sheet
        uiState.selectedOrderForDetail?.let { selectedOrder ->
            OrderDetailSheet(
                order = selectedOrder,
                onDismiss = { ordersViewModel.selectOrderForDetail(null) },
                onChatWithJastiper = { otherUserId ->
                    ordersViewModel.openChatWithUser(
                        otherUserId = otherUserId,
                        otherUserName = if (uiState.currentMode == UserMode.BUYER) selectedOrder.jastiperName else selectedOrder.buyerName,
                        orderContext = "Order #${selectedOrder.id} · ${selectedOrder.destinationName}",
                        relatedOrderId = selectedOrder.id,
                        otherUserPhotoUrl = if (uiState.currentMode == UserMode.BUYER) selectedOrder.jastiperPhotoUrl else selectedOrder.buyerPhotoUrl,
                        onNavigateToMessages = onNavigateToMessages
                    )
                },
                onCancelOrder = if (uiState.currentMode == UserMode.BUYER) ordersViewModel::cancelOrder else null,
                isJastiperMode = uiState.currentMode == UserMode.JASTIPER,
                onUpdateStatus = if (uiState.currentMode == UserMode.JASTIPER) ordersViewModel::updateOrderStatus else null,
                onPromptPriceUpdate = if (uiState.currentMode == UserMode.JASTIPER) ordersViewModel::openPriceUpdateDialog else null,
                qrisUrl = uiState.orderQrisUrls[selectedOrder.id],
                isQrisLoading = uiState.qrisLoadingOrderId == selectedOrder.id,
                qrisError = uiState.qrisErrorByOrderId[selectedOrder.id],
                onRetryLoadQris = { ordersViewModel.loadQrisForOrder(selectedOrder) },
                isHandoverActionInFlight = uiState.confirmingOrderIds.contains(selectedOrder.id),
                onJastiperConfirmHandover = ordersViewModel::confirmJastiperHandover,
                onBuyerConfirmReceived = ordersViewModel::confirmBuyerOrderReceived
            )
        }

        // Buyer "Barang Diterima" Confirmation Dialog
        uiState.orderPendingBuyerReceipt?.let { orderToConfirm ->
            JastipKuAlertDialog(
                onDismissRequest = ordersViewModel::dismissBuyerReceiptDialog,
                containerColor = if (isDark) LiquidGlassSurface else Color.White,
                title = {
                    Text(
                        text = stringResource(R.string.orders_receipt_dialog_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = textPrimary
                    )
                },
                text = {
                    Text(
                        text = stringResource(
                            R.string.orders_receipt_dialog_body,
                            orderToConfirm.itemName,
                            orderToConfirm.jastiperName.ifBlank { stringResource(R.string.orders_fallback_jastiper) }
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = textSecondary
                    )
                },
                confirmButton = {
                    GlassButton(
                        text = stringResource(R.string.orders_receipt_dialog_confirm),
                        variant = GlassButtonVariant.EMERALD,
                        onClick = { ordersViewModel.confirmBuyerOrderReceived(orderToConfirm.id) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        testTag = "dialog_confirm_buyer_received_button"
                    )
                },
                dismissButton = {
                    TextButton(onClick = ordersViewModel::dismissBuyerReceiptDialog) {
                        Text(stringResource(R.string.common_no))
                    }
                }
            )
        }

        // Jastiper "Barang Sudah Diberikan" Confirmation Dialog
        uiState.orderPendingJastiperHandover?.let { orderToHandover ->
            JastipKuAlertDialog(
                onDismissRequest = ordersViewModel::dismissJastiperHandoverDialog,
                containerColor = if (isDark) LiquidGlassSurface else Color.White,
                title = {
                    Text(
                        text = stringResource(R.string.orders_handover_dialog_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = textPrimary
                    )
                },
                text = {
                    Text(
                        text = stringResource(
                            R.string.orders_handover_dialog_body,
                            orderToHandover.itemName,
                            orderToHandover.buyerName.ifBlank { stringResource(R.string.orders_fallback_buyer) }
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = textSecondary
                    )
                },
                confirmButton = {
                    GlassButton(
                        text = stringResource(R.string.orders_handover_dialog_confirm),
                        variant = GlassButtonVariant.EMERALD,
                        onClick = { ordersViewModel.confirmJastiperHandover(orderToHandover.id) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        testTag = "dialog_confirm_jastiper_handover_button"
                    )
                },
                dismissButton = {
                    TextButton(onClick = ordersViewModel::dismissJastiperHandoverDialog) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }

        // Jastiper Price Update Dialog
        uiState.orderForPriceDialog?.let { orderToPrice ->
            PriceUpdateDialog(
                order = orderToPrice,
                onDismiss = ordersViewModel::dismissPriceUpdateDialog,
                onConfirm = { actualPrice, subtotal, total ->
                    ordersViewModel.confirmOrderPrice(
                        orderId = orderToPrice.id,
                        actualPriceText = actualPrice,
                        productSubtotalText = subtotal,
                        totalPriceText = total
                    )
                }
            )
        }

        // Jastiper Trip Delivery Route Optimization Sheet (Jastiper mode only)
        val activeRouteState = uiState.deliveryRouteState
        if (activeRouteState != null && uiState.currentMode == UserMode.JASTIPER) {
            DeliveryRouteOptimizationSheet(
                routeState = activeRouteState,
                allOrders = uiState.allOrders,
                onDismiss = ordersViewModel::closeDeliveryRouteSheet,
                onGpsAcquiring = ordersViewModel::onJastiperRouteGpsAcquiring,
                onGpsAcquired = ordersViewModel::onJastiperGpsAcquired,
                onRecalculateClick = ordersViewModel::recalculateDeliveryRoute,
                onMoveStop = ordersViewModel::moveDeliveryStop,
                onResetToOptimal = ordersViewModel::resetDeliveryRouteToOptimal,
                onOpenOrderDetail = { order ->
                    ordersViewModel.closeDeliveryRouteSheet()
                    ordersViewModel.selectOrderForDetail(order)
                },
                onChatBuyer = { buyerId, buyerName, orderId, photoUrl ->
                    ordersViewModel.closeDeliveryRouteSheet()
                    ordersViewModel.openChatWithUser(
                        otherUserId = buyerId,
                        otherUserName = buyerName,
                        orderContext = "Order #$orderId · ${activeRouteState.destinationName}",
                        relatedOrderId = orderId,
                        otherUserPhotoUrl = photoUrl,
                        onNavigateToMessages = onNavigateToMessages
                    )
                }
            )
        }
    }
}

@Composable
private fun OrdersTopHeader(
    userMode: UserMode,
    horizontalPadding: Dp,
    isCompactPhone: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(top = 12.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    if (userMode == UserMode.BUYER) R.string.orders_overline_buyer
                    else R.string.orders_overline_jastiper
                ),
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
                text = stringResource(R.string.orders_title),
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
                modifier = Modifier.testTag("orders_large_title")
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(
                    if (userMode == UserMode.BUYER) R.string.orders_header_subtitle_buyer
                    else R.string.orders_header_subtitle_jastiper
                ),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Role Badge Pill
        val roleTint = if (userMode == UserMode.BUYER) accentColor else PresUEmerald
        val roleBg = if (userMode == UserMode.BUYER) {
            if (isDark) PresUSkyBlue.copy(alpha = 0.16f) else PresUBlueLight
        } else {
            if (isDark) PresUEmerald.copy(alpha = 0.16f) else PresUEmeraldLight
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                .background(roleBg)
                .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline), RoundedCornerShape(JastipKuTokens.Radius.cardCompact))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (userMode == UserMode.BUYER) Icons.Filled.ShoppingBag else Icons.Filled.DeliveryDining,
                    contentDescription = null,
                    tint = roleTint,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(
                        if (userMode == UserMode.BUYER) R.string.orders_role_buyer
                        else R.string.orders_role_jastiper
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JastipKuFontFamilies.compact,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = roleTint,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BuyerOrdersView(
    uiState: OrdersUiState,
    horizontalPadding: Dp,
    bottomListClearance: Dp,
    isCompactPhone: Boolean,
    onFilterSelected: (BuyerOrderFilter) -> Unit,
    onOrderClick: (JastipOrder) -> Unit,
    onChatClick: (JastipOrder) -> Unit,
    onCancelOrder: (String) -> Unit,
    onConfirmReceivedClick: (JastipOrder) -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue

    val isHistoryTab = uiState.selectedSectionTab == OrderSectionTab.RIWAYAT
    val displayedOrders = if (isHistoryTab) uiState.archivedBuyerOrders else uiState.activeBuyerOrders
    val availableFilters = remember(isHistoryTab) {
        if (isHistoryTab) {
            listOf(BuyerOrderFilter.ALL, BuyerOrderFilter.COMPLETED, BuyerOrderFilter.CANCELLED)
        } else {
            listOf(
                BuyerOrderFilter.ALL,
                BuyerOrderFilter.PENDING,
                BuyerOrderFilter.ACCEPTED,
                BuyerOrderFilter.SHOPPING,
                BuyerOrderFilter.READY,
                BuyerOrderFilter.COMPLETED
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("orders_buyer_mode")
    ) {
        // Status Filter Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = availableFilters,
                key = { it.name },
                contentType = { "buyer_filter_chip" }
            ) { filter ->
                val selected = uiState.selectedBuyerFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterSelected(filter) },
                    label = {
                        Text(
                            text = stringResource(filter.labelRes),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JastipKuFontFamilies.compact,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isDark) PresUBlue.copy(alpha = 0.25f) else JastipKuTokens.Colors.Light.accentSoft,
                        selectedLabelColor = accentColor,
                        containerColor = if (isDark) JastipKuTokens.Colors.Dark.surfaceSecondary else JastipKuTokens.Colors.Light.surfaceSecondary,
                        labelColor = textSecondary
                    ),
                    border = BorderStroke(
                        JastipKuTokens.Surface.hairlineWidth,
                        if (selected) accentColor else hairline
                    ),
                    shape = OrderCardCompactShape,
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("orders_filter_chip_${filter.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (displayedOrders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = bottomListClearance)
                    .testTag(if (isHistoryTab) "buyer_history_empty_state" else "buyer_active_empty_state"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(if (isDark) JastipKuTokens.Colors.Dark.surfaceSecondary else JastipKuTokens.Colors.Light.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isHistoryTab) Icons.Filled.History else Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(
                            if (isHistoryTab) R.string.orders_empty_title_history
                            else R.string.orders_empty_buyer_active_title
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(
                            if (isHistoryTab) R.string.orders_empty_buyer_history_desc_alt
                            else R.string.orders_empty_buyer_active_desc_alt
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
                        color = textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp),
                        textAlign = TextAlign.Center
                    )

                    if (!isHistoryTab && uiState.selectedBuyerFilter == BuyerOrderFilter.ALL) {
                        Spacer(modifier = Modifier.height(18.dp))
                        GlassButton(
                            text = stringResource(R.string.orders_explore_active_btn),
                            onClick = onExploreClick,
                            variant = GlassButtonVariant.PRIMARY,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .heightIn(min = 48.dp)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(if (isHistoryTab) "buyer_history_list" else "buyer_active_list"),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 8.dp,
                    bottom = bottomListClearance
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(
                    items = displayedOrders,
                    key = { it.id },
                    contentType = { "buyer_order_card" }
                ) { order ->
                    BuyerOrderCard(
                        order = order,
                        isConfirming = uiState.confirmingOrderIds.contains(order.id),
                        isCompactPhone = isCompactPhone,
                        onClick = { onOrderClick(order) },
                        onChatClick = { onChatClick(order) },
                        onCancelClick = { onCancelOrder(order.id) },
                        onConfirmReceivedClick = { onConfirmReceivedClick(order) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BuyerOrderCard(
    order: JastipOrder,
    isConfirming: Boolean,
    isCompactPhone: Boolean,
    onClick: () -> Unit,
    onChatClick: () -> Unit,
    onCancelClick: () -> Unit,
    onConfirmReceivedClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) LiquidGlassCard else LiquidGlassCardLight
    val cardBorder = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val cardShape = OrderCardLargeShape

    val formattingLocale = LocalAppLanguage.current.toFormattingLocale()

    val badgeLabel = when {
        order.effectiveIsArchived -> stringResource(R.string.orders_card_archived_done)
        order.status == OrderStatus.COMPLETED -> stringResource(R.string.orders_card_handed_by_jastiper)
        else -> order.status.localizedDisplayName()
    }
    val (statusColor, statusBg) = when (order.status) {
        OrderStatus.PENDING -> Color(0xFFD97706) to if (isDark) Color(0x33F59E0B) else Color(0xFFFEF3C7)
        OrderStatus.ACCEPTED -> accentColor to if (isDark) PresUSkyBlue.copy(alpha = 0.16f) else PresUBlueLight
        OrderStatus.SHOPPING -> PresUEmerald to if (isDark) PresUEmerald.copy(alpha = 0.16f) else PresUEmeraldLight
        OrderStatus.READY -> Color(0xFF7C3AED) to if (isDark) Color(0x337C3AED) else Color(0xFFEDE9FE)
        OrderStatus.COMPLETED -> PresUEmerald to if (isDark) PresUEmerald.copy(alpha = 0.16f) else PresUEmeraldLight
        OrderStatus.CANCELLED, OrderStatus.REJECTED -> Color(0xFFDC2626) to if (isDark) Color(0x33EF4444) else Color(0xFFFEE2E2)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 1.5.dp,
                shape = cardShape,
                ambientColor = if (isDark) Color.Black.copy(alpha = 0.35f) else Color(0xFF0F1E36).copy(alpha = 0.05f),
                spotColor = PresUBlue.copy(alpha = 0.06f)
            )
            .clip(cardShape)
            .background(cardBg)
            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, cardBorder), cardShape)
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag("order_card_${order.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header: Destination & Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storefront,
                        contentDescription = null,
                        tint = PresUBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = order.destinationName.ifBlank { stringResource(R.string.orders_card_dest_fallback) },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                GlassBadge(
                    text = badgeLabel,
                    color = statusColor,
                    backgroundColor = statusBg
                )
            }

            // Divider line
            HorizontalDivider(color = cardBorder, thickness = JastipKuTokens.Surface.hairlineWidth)

            // Item Details Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(OrderThumbShape)
                        .background(PresUBlueLight)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_macchiato),
                        contentDescription = order.itemName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.itemName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.orders_card_item_count_fmt, order.quantity),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JastipKuFontFamilies.mono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = accentColor
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.orders_card_deliver_prefix_fmt, order.effectiveDeliveryTitle),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (order.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "\"${order.notes}\"",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                fontStyle = FontStyle.Italic,
                                color = textSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Jastiper Avatar, Name & Price Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassAvatar(
                        name = order.jastiperName.ifBlank { stringResource(R.string.orders_role_jastiper) },
                        photoUrl = order.jastiperPhotoUrl,
                        imageRes = if (order.jastiperName.contains("Zahara", ignoreCase = true)) R.drawable.img_avatar_zahara else null,
                        size = 36.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = order.jastiperName.ifBlank { stringResource(R.string.common_default_student_name) },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            ),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (order.isPriceConfirmedByJastiper && order.totalPrice.isNotBlank()) {
                                order.totalPrice
                            } else {
                                order.totalEstimate.ifBlank {
                                    stringResource(R.string.orders_card_fee_waiting_fmt, order.jastipFee)
                                }
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JastipKuFontFamilies.mono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (order.isPriceConfirmedByJastiper) accentColor else textSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (order.status == OrderStatus.PENDING) {
                        OutlinedButton(
                            onClick = onCancelClick,
                            shape = OrderSmShape,
                            contentPadding = PaddingValues(horizontal = if (isCompactPhone) 8.dp else 10.dp, vertical = 8.dp),
                            border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, Color(0xFFEF4444)),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.orders_card_cancel_btn),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color(0xFFEF4444)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onChatClick,
                        shape = OrderSmShape,
                        contentPadding = PaddingValues(horizontal = if (isCompactPhone) 10.dp else 12.dp, vertical = 8.dp),
                        border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, cardBorder),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubbleOutline,
                            contentDescription = stringResource(R.string.common_chat),
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.common_chat),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JastipKuFontFamilies.compact,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = textPrimary
                        )
                    }
                }
            }

            // BUYER ACTION: "Barang Diterima" when Jastiper marked COMPLETED and Buyer hasn't archived yet
            if (order.status == OrderStatus.COMPLETED && !order.effectiveIsArchived) {
                GlassButton(
                    text = stringResource(
                        if (isConfirming) R.string.orders_card_confirming_btn
                        else R.string.orders_card_received_btn
                    ),
                    enabled = !isConfirming,
                    onClick = onConfirmReceivedClick,
                    variant = GlassButtonVariant.EMERALD,
                    icon = {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    testTag = "buyer_confirm_received_button_${order.id}"
                )
            } else if (order.effectiveIsArchived) {
                order.formattedArchivedAt(formattingLocale)?.let { archivedStr ->
                    Text(
                        text = stringResource(R.string.orders_card_archived_at_fmt, archivedStr),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JastipKuFontFamilies.compact,
                            fontSize = 11.sp
                        ),
                        color = PresUEmerald
                    )
                }
            }
        }
    }
}

@Composable
private fun JastiperOrdersView(
    uiState: OrdersUiState,
    horizontalPadding: Dp,
    bottomListClearance: Dp,
    isCompactPhone: Boolean,
    reducedMotion: Boolean,
    onHistoryFilterSelected: (JastiperHistoryFilter) -> Unit,
    onToggleGroupExpansion: (String) -> Unit,
    onOrderClick: (JastipOrder) -> Unit,
    onChatClick: (JastipOrder) -> Unit,
    onUpdateStatus: (orderId: String, newStatus: OrderStatus) -> Unit,
    onJastiperHandoverClick: (JastipOrder) -> Unit,
    onPromptPriceUpdate: (JastipOrder) -> Unit,
    onOptimizeRouteClick: (JastiperTripOrderGroup) -> Unit,
    onCreateTripClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val isHistoryTab = uiState.selectedSectionTab == OrderSectionTab.RIWAYAT

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("orders_jastiper_mode")
    ) {
        if (isHistoryTab) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = JastiperHistoryFilter.entries,
                    key = { it.name },
                    contentType = { "jastiper_history_chip" }
                ) { filter ->
                    val selected = uiState.selectedJastiperHistoryFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onHistoryFilterSelected(filter) },
                        label = {
                            Text(
                                text = stringResource(filter.labelRes),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (isDark) PresUBlue.copy(alpha = 0.25f) else JastipKuTokens.Colors.Light.accentSoft,
                            selectedLabelColor = accentColor,
                            containerColor = if (isDark) JastipKuTokens.Colors.Dark.surfaceSecondary else JastipKuTokens.Colors.Light.surfaceSecondary,
                            labelColor = textSecondary
                        ),
                        border = BorderStroke(
                            JastipKuTokens.Surface.hairlineWidth,
                            if (selected) accentColor else hairline
                        ),
                        shape = OrderCardCompactShape,
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("jastiper_history_chip_${filter.name.lowercase()}")
                    )
                }
            }

            if (uiState.archivedJastiperOrders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = bottomListClearance)
                        .testTag("jastiper_history_empty_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(if (isDark) JastipKuTokens.Colors.Dark.surfaceSecondary else PresUEmeraldLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = PresUEmerald,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.orders_empty_jastiper_history_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
                            color = textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.orders_empty_jastiper_history_desc_alt),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("jastiper_history_list"),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = 8.dp,
                        bottom = bottomListClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = uiState.archivedJastiperOrders,
                        key = { it.id },
                        contentType = { "jastiper_history_card" }
                    ) { order ->
                        JastiperHistoryOrderCard(
                            order = order,
                            onClick = { onOrderClick(order) },
                            onChatClick = { onChatClick(order) }
                        )
                    }
                }
            }
        } else {
            if (uiState.activeJastiperTripGroups.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = bottomListClearance)
                        .testTag("jastiper_active_empty_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(if (isDark) JastipKuTokens.Colors.Dark.surfaceSecondary else PresUEmeraldLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeliveryDining,
                                contentDescription = null,
                                tint = PresUEmerald,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = stringResource(R.string.orders_empty_title_active),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            color = textPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = stringResource(R.string.orders_empty_jastiper_active_desc_alt),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
                            color = textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        GlassButton(
                            text = stringResource(R.string.orders_open_new_trip_btn),
                            onClick = onCreateTripClick,
                            variant = GlassButtonVariant.PRIMARY,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .heightIn(min = 48.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("jastiper_active_list"),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = 8.dp,
                        bottom = bottomListClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = uiState.activeJastiperTripGroups,
                        key = { it.tripId },
                        contentType = { "jastiper_trip_group" }
                    ) { group ->
                        JastiperTripGroupCard(
                            group = group,
                            confirmingOrderIds = uiState.confirmingOrderIds,
                            isCompactPhone = isCompactPhone,
                            reducedMotion = reducedMotion,
                            onToggleExpansion = { onToggleGroupExpansion(group.tripId) },
                            onOrderClick = onOrderClick,
                            onChatClick = onChatClick,
                            onUpdateStatus = onUpdateStatus,
                            onJastiperHandoverClick = onJastiperHandoverClick,
                            onPromptPriceUpdate = onPromptPriceUpdate,
                            onOptimizeRouteClick = { onOptimizeRouteClick(group) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JastiperHistoryOrderCard(
    order: JastipOrder,
    onClick: () -> Unit,
    onChatClick: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) LiquidGlassCard else LiquidGlassCardLight
    val cardBorder = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val cardShape = OrderCardShape

    val (badgeText, badgeColor, badgeBg) = when {
        order.status == OrderStatus.CANCELLED -> Triple(stringResource(R.string.orders_history_badge_cancelled), Color(0xFFDC2626), if (isDark) Color(0x33EF4444) else Color(0xFFFEE2E2))
        order.status == OrderStatus.REJECTED -> Triple(stringResource(R.string.orders_history_badge_rejected), Color(0xFFDC2626), if (isDark) Color(0x33EF4444) else Color(0xFFFEE2E2))
        order.effectiveIsArchived -> Triple(stringResource(R.string.orders_history_badge_done_buyer), PresUEmerald, if (isDark) PresUEmerald.copy(alpha = 0.16f) else PresUEmeraldLight)
        else -> Triple(stringResource(R.string.orders_history_badge_handed_waiting), PresUAmber, if (isDark) Color(0x33F59E0B) else Color(0xFFFEF3C7))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 1.dp,
                shape = cardShape,
                ambientColor = if (isDark) Color.Black.copy(alpha = 0.35f) else Color(0xFF0F1E36).copy(alpha = 0.05f),
                spotColor = PresUBlue.copy(alpha = 0.06f)
            )
            .clip(cardShape)
            .background(cardBg)
            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, cardBorder), cardShape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("jastiper_history_card_${order.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassAvatar(
                        name = order.buyerName.ifBlank { stringResource(R.string.orders_role_buyer) },
                        photoUrl = order.buyerPhotoUrl,
                        size = 38.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "${order.quantity}x ${order.itemName}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val buyerDisplay = order.buyerName.ifBlank { stringResource(R.string.common_default_student_name) }
                        Text(
                            text = "${stringResource(R.string.orders_item_card_buyer_fmt, buyerDisplay)} · ${order.destinationName}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(onClick = onChatClick, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.ChatBubbleOutline, contentDescription = stringResource(R.string.common_chat), tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }

            HorizontalDivider(color = cardBorder, thickness = JastipKuTokens.Surface.hairlineWidth)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassBadge(
                    text = badgeText,
                    color = badgeColor,
                    backgroundColor = badgeBg
                )

                Text(
                    text = order.totalPrice.ifBlank { order.totalEstimate.ifBlank { order.jastipFee } },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JastipKuFontFamilies.mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun JastiperTripGroupCard(
    group: JastiperTripOrderGroup,
    confirmingOrderIds: Set<String>,
    isCompactPhone: Boolean,
    reducedMotion: Boolean,
    onToggleExpansion: () -> Unit,
    onOrderClick: (JastipOrder) -> Unit,
    onChatClick: (JastipOrder) -> Unit,
    onUpdateStatus: (orderId: String, newStatus: OrderStatus) -> Unit,
    onJastiperHandoverClick: (JastipOrder) -> Unit,
    onPromptPriceUpdate: (JastipOrder) -> Unit,
    onOptimizeRouteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) LiquidGlassCard else LiquidGlassCardLight
    val cardBorder = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val cardShape = OrderCardLargeShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 1.5.dp,
                shape = cardShape,
                ambientColor = if (isDark) Color.Black.copy(alpha = 0.4f) else Color(0xFF0F1E36).copy(alpha = 0.08f),
                spotColor = PresUBlue.copy(alpha = 0.12f)
            )
            .clip(cardShape)
            .background(cardBg)
            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, cardBorder), cardShape)
            .padding(16.dp)
            .testTag("trip_group_card_${group.tripId}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpansion),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isDark) PresUSkyBlue.copy(alpha = 0.16f) else PresUBlueLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(
                            text = group.destinationName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.orders_trip_group_summary_fmt, group.totalOrders, group.totalItems),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JastipKuFontFamilies.mono,
                                fontSize = 11.sp
                            ),
                            color = textSecondary
                        )
                    }
                }

                IconButton(
                    onClick = onToggleExpansion,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (group.isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = stringResource(
                            if (group.isExpanded) R.string.common_close else R.string.orders_trip_expand_short
                        ),
                        tint = textPrimary
                    )
                }
            }

            if (group.pendingCount > 0 || group.shoppingCount > 0 || group.readyCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (group.pendingCount > 0) {
                        MetricBadge(
                            label = stringResource(R.string.orders_metric_waiting_fmt, group.pendingCount),
                            color = Color(0xFFD97706),
                            bgColor = if (isDark) Color(0x33F59E0B) else Color(0xFFFEF3C7)
                        )
                    }
                    if (group.shoppingCount > 0) {
                        MetricBadge(
                            label = stringResource(R.string.orders_metric_shopping_fmt, group.shoppingCount),
                            color = PresUEmerald,
                            bgColor = if (isDark) PresUEmerald.copy(alpha = 0.16f) else PresUEmeraldLight
                        )
                    }
                    if (group.readyCount > 0) {
                        MetricBadge(
                            label = stringResource(R.string.orders_metric_ready_fmt, group.readyCount),
                            color = Color(0xFF7C3AED),
                            bgColor = if (isDark) Color(0x337C3AED) else Color(0xFFEDE9FE)
                        )
                    }
                }
            }

            if (group.orders.any { !it.effectiveIsArchived && !it.status.isTerminal }) {
                OutlinedButton(
                    onClick = onOptimizeRouteClick,
                    shape = OrderSmShape,
                    border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, accentColor.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("trip_route_optimize_button_${group.tripId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AltRoute,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (group.readyCount > 0) {
                            stringResource(R.string.route_optimize_btn_count_fmt, group.readyCount)
                        } else {
                            stringResource(R.string.route_optimize_btn)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JastipKuFontFamilies.compact,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        color = accentColor
                    )
                }
            }

            AnimatedVisibility(
                visible = group.isExpanded,
                enter = if (reducedMotion) EnterTransition.None else {
                    expandVertically(tween(JastipKuTokens.Duration.nav, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing))
                },
                exit = if (reducedMotion) ExitTransition.None else {
                    shrinkVertically(tween(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing)) +
                        fadeOut(tween(JastipKuTokens.Duration.fast, easing = FastOutSlowInEasing))
                }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    group.orders.forEach { order ->
                        key(order.id) {
                            JastiperOrderItemCard(
                                order = order,
                                isConfirming = confirmingOrderIds.contains(order.id),
                                isCompactPhone = isCompactPhone,
                                onClick = { onOrderClick(order) },
                                onChatClick = { onChatClick(order) },
                                onUpdateStatus = onUpdateStatus,
                                onHandoverClick = { onJastiperHandoverClick(order) },
                                onPromptPriceUpdate = { onPromptPriceUpdate(order) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBadge(
    label: String,
    color: Color,
    bgColor: Color
) {
    Box(
        modifier = Modifier
            .clip(OrderMetricBadgeShape)
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JastipKuFontFamilies.compact,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
    }
}

@Composable
private fun JastiperOrderItemCard(
    order: JastipOrder,
    isConfirming: Boolean,
    isCompactPhone: Boolean,
    onClick: () -> Unit,
    onChatClick: () -> Unit,
    onUpdateStatus: (orderId: String, newStatus: OrderStatus) -> Unit,
    onHandoverClick: () -> Unit,
    onPromptPriceUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val itemBg = if (isDark) JastipKuTokens.Colors.Dark.surfaceSecondary.copy(alpha = 0.72f) else JastipKuTokens.Colors.Light.surfaceSecondary
    val itemBorder = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val itemShape = OrderCardShape

    val (statusColor, statusBg) = when (order.status) {
        OrderStatus.PENDING -> Color(0xFFD97706) to if (isDark) Color(0x33F59E0B) else Color(0xFFFEF3C7)
        OrderStatus.ACCEPTED -> accentColor to if (isDark) PresUSkyBlue.copy(alpha = 0.16f) else PresUBlueLight
        OrderStatus.SHOPPING -> PresUEmerald to if (isDark) PresUEmerald.copy(alpha = 0.16f) else PresUEmeraldLight
        OrderStatus.READY -> Color(0xFF7C3AED) to if (isDark) Color(0x337C3AED) else Color(0xFFEDE9FE)
        OrderStatus.COMPLETED -> PresUEmerald to if (isDark) PresUEmerald.copy(alpha = 0.16f) else PresUEmeraldLight
        OrderStatus.CANCELLED, OrderStatus.REJECTED -> Color(0xFFDC2626) to if (isDark) Color(0x33EF4444) else Color(0xFFFEE2E2)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(itemShape)
            .background(itemBg)
            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, itemBorder), itemShape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("jastiper_order_item_${order.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassAvatar(
                        name = order.buyerName.ifBlank { stringResource(R.string.orders_role_buyer) },
                        photoUrl = order.buyerPhotoUrl,
                        size = 34.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        val buyerDisplay = order.buyerName.ifBlank { stringResource(R.string.common_default_student_name) }
                        Text(
                            text = stringResource(R.string.orders_item_card_buyer_fmt, buyerDisplay),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.orders_item_card_location_fmt, order.effectiveDeliveryTitle),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (order.canJastiperViewSensitiveAddress() && order.deliveryAddress != null && order.deliveryAddress.fullAddress.isNotBlank()) {
                            Text(
                                text = order.deliveryAddress.fullAddress,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                GlassBadge(
                    text = order.status.localizedDisplayName(),
                    color = statusColor,
                    backgroundColor = statusBg
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.quantity}x ${order.itemName}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        color = textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (order.notes.isNotBlank()) {
                        Text(
                            text = "\"${order.notes}\"",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                fontStyle = FontStyle.Italic,
                                color = textSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (order.isPriceConfirmedByJastiper && order.totalPrice.isNotBlank()) {
                            order.totalPrice
                        } else {
                            stringResource(R.string.orders_card_receipt_pending)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JastipKuFontFamilies.mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (order.isPriceConfirmedByJastiper) accentColor else Color(0xFFD97706)
                        )
                    )
                }
            }

            HorizontalDivider(color = itemBorder, thickness = JastipKuTokens.Surface.hairlineWidth)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onChatClick,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else JastipKuTokens.Colors.Light.surface)
                            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, itemBorder), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubbleOutline,
                            contentDescription = stringResource(R.string.common_chat),
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (order.status == OrderStatus.SHOPPING) {
                        IconButton(
                            onClick = onPromptPriceUpdate,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isDark) PresUSkyBlue.copy(alpha = 0.16f) else PresUBlueLight)
                                .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, itemBorder), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.orders_card_input_price_desc),
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                when (order.status) {
                    OrderStatus.PENDING -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onUpdateStatus(order.id, OrderStatus.REJECTED) },
                                shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                border = BorderStroke(JastipKuTokens.Surface.hairlineWidth, Color(0xFFEF4444)),
                                modifier = Modifier.heightIn(min = 42.dp)
                            ) {
                                Text(stringResource(R.string.orders_card_reject_btn), color = Color(0xFFEF4444), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onUpdateStatus(order.id, OrderStatus.ACCEPTED) },
                                shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PresUBlue),
                                modifier = Modifier.heightIn(min = 42.dp)
                            ) {
                                Text(stringResource(R.string.orders_card_accept_btn), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    OrderStatus.ACCEPTED -> {
                        Button(
                            onClick = { onUpdateStatus(order.id, OrderStatus.SHOPPING) },
                            shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PresUEmerald),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Text(stringResource(R.string.orders_card_start_shopping_btn), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OrderStatus.SHOPPING -> {
                        Button(
                            onClick = { onUpdateStatus(order.id, OrderStatus.READY) },
                            shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Text(stringResource(R.string.orders_card_ready_dropoff_btn), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OrderStatus.READY -> {
                        Button(
                            onClick = onHandoverClick,
                            enabled = !isConfirming,
                            shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                            contentPadding = PaddingValues(horizontal = if (isCompactPhone) 10.dp else 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PresUEmerald),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("jastiper_handover_button_${order.id}")
                        ) {
                            if (!isCompactPhone) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = stringResource(R.string.orders_card_handover_btn),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OrderStatus.COMPLETED -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = PresUEmerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.orders_card_handed_over_label), color = PresUEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OrderStatus.CANCELLED, OrderStatus.REJECTED -> {
                        Text(stringResource(R.string.orders_card_inactive_label), color = Color(0xFFEF4444), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceUpdateDialog(
    order: JastipOrder,
    onDismiss: () -> Unit,
    onConfirm: (actualPrice: String, subtotal: String, total: String) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val summaryBg = if (isDark) JastipKuTokens.Colors.Dark.surfaceSecondary else JastipKuTokens.Colors.Light.surfaceSecondary

    var rawPriceInput by remember {
        mutableStateOf(order.actualProductPrice?.filter { it.isDigit() } ?: "")
    }

    val parsedUnitPrice = rawPriceInput.toLongOrNull() ?: 0L
    val quantity = order.quantity.coerceAtLeast(1)
    val computedSubtotal = parsedUnitPrice * quantity
    val jastipFeeLong = order.jastipFeeAmount.takeIf { it >= 0L }
        ?: AccountMediaUtils.parseRupiahAmount(order.jastipFee, 5000L)
    val computedTotal = if (parsedUnitPrice > 0) computedSubtotal + jastipFeeLong else 0L

    val formattingLocale = LocalAppLanguage.current.toFormattingLocale()

    JastipKuAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) LiquidGlassSurface else Color.White,
        title = {
            Text(
                text = stringResource(R.string.orders_price_dialog_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.orders_price_dialog_order_info, order.id, order.quantity, order.itemName),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = accentColor
                )

                OutlinedTextField(
                    value = rawPriceInput,
                    onValueChange = { input ->
                        rawPriceInput = input.filter { it.isDigit() }.take(9)
                    },
                    label = { Text(stringResource(R.string.orders_price_dialog_unit_label)) },
                    placeholder = { Text(stringResource(R.string.orders_price_dialog_unit_placeholder)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = hairline,
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (parsedUnitPrice > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(JastipKuTokens.Radius.sm))
                            .background(summaryBg)
                            .border(BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline), RoundedCornerShape(JastipKuTokens.Radius.sm))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(stringResource(R.string.orders_price_dialog_subtotal, quantity), fontSize = 12.sp, color = textSecondary)
                                Text(
                                    text = LocaleFormatUtils.formatIdr(computedSubtotal, formattingLocale),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = textPrimary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(stringResource(R.string.orders_price_dialog_fee), fontSize = 12.sp, color = textSecondary)
                                Text(
                                    text = LocaleFormatUtils.formatIdr(jastipFeeLong, formattingLocale),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = textPrimary
                                )
                            }
                            HorizontalDivider(color = hairline, thickness = JastipKuTokens.Surface.hairlineWidth)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(stringResource(R.string.orders_price_dialog_total), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                Text(
                                    text = LocaleFormatUtils.formatIdr(computedTotal, formattingLocale),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    color = accentColor
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedUnitPrice > 0) {
                        val formattedUnit = LocaleFormatUtils.formatIdr(parsedUnitPrice, formattingLocale)
                        val formattedSubtotal = LocaleFormatUtils.formatIdr(computedSubtotal, formattingLocale)
                        val formattedTotal = LocaleFormatUtils.formatIdr(computedTotal, formattingLocale)
                        onConfirm(formattedUnit, formattedSubtotal, formattedTotal)
                    }
                },
                enabled = parsedUnitPrice > 0,
                colors = ButtonDefaults.buttonColors(containerColor = PresUBlue),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text(stringResource(R.string.orders_price_dialog_confirm_btn))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
