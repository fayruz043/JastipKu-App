package com.jastipresu.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.jastipresu.R
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextPrimaryLight
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LiquidTextSecondaryLight
import com.jastipresu.ui.theme.LocalAppLanguage
import com.jastipresu.ui.theme.PresUAmber
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailSheet(
    order: JastipOrder,
    onDismiss: () -> Unit,
    onChatWithJastiper: (jastiperId: String) -> Unit,
    onCancelOrder: ((orderId: String) -> Unit)? = null,
    isJastiperMode: Boolean = false,
    onUpdateStatus: ((orderId: String, newStatus: OrderStatus) -> Unit)? = null,
    onPromptPriceUpdate: ((order: JastipOrder) -> Unit)? = null,
    qrisUrl: String? = null,
    isQrisLoading: Boolean = false,
    qrisError: String? = null,
    onRetryLoadQris: (() -> Unit)? = null,
    isHandoverActionInFlight: Boolean = false,
    onJastiperConfirmHandover: ((orderId: String) -> Unit)? = null,
    onBuyerConfirmReceived: ((orderId: String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val cardBg = if (isDark) Color(0xCC132644) else Color.White
    val cardBorder = if (isDark) LiquidGlassBorder else Color(0xFFE2EAF4)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showZoomedQris by remember { mutableStateOf(false) }
    var isSavingQris by remember { mutableStateOf(false) }
    var qrisSaveFeedback by remember { mutableStateOf<String?>(null) }
    var showJastiperHandoverDialog by remember { mutableStateOf(false) }
    var showBuyerReceivedDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) LiquidGlassSurface else Color(0xFFF7FAFD),
        modifier = Modifier.testTag("order_detail_sheet")
    ) {
        ProvideJastipKuLocale {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // TOP HEADER: Back button | "Detail Pesanan" | Share button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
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

                Text(
                    text = stringResource(R.string.order_detail_sheet_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    ),
                    color = textPrimary
                )

                val shareSubject = stringResource(R.string.order_detail_share_subject_fmt, order.id)
                val shareBody = stringResource(
                    R.string.order_detail_share_body_fmt,
                    order.id,
                    order.itemName,
                    order.buyerName,
                    order.jastiperName,
                    order.destinationName,
                    order.effectiveDeliveryTitle,
                    order.status.localizedDisplayName(),
                    order.totalPrice.ifBlank { order.totalEstimate }
                )
                val shareChooser = stringResource(R.string.order_detail_share_chooser)
                IconButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                            putExtra(Intent.EXTRA_TEXT, shareBody)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, shareChooser))
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFEFF4FA))
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = stringResource(R.string.jastiper_detail_share_desc),
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 1. PRODUCT SUMMARY CARD
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(PresUBlueLight)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_macchiato),
                            contentDescription = order.itemName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = order.itemName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                lineHeight = 20.sp
                            ),
                            color = textPrimary
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = stringResource(
                                R.string.order_detail_qty_dest_fmt,
                                order.quantity,
                                order.destinationName
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = textSecondary
                        )

                        if (order.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.order_detail_notes_inline_fmt, order.notes),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = PresUBlue
                                ),
                                maxLines = 2
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val (statusColor, statusBg) = when (order.status) {
                            OrderStatus.PENDING -> Color(0xFFF59E0B) to Color(0xFFFEF3C7)
                            OrderStatus.ACCEPTED -> PresUBlue to PresUBlueLight
                            OrderStatus.SHOPPING -> PresUEmerald to PresUEmeraldLight
                            OrderStatus.READY -> Color(0xFF8B5CF6) to Color(0xFFEDE9FE)
                            OrderStatus.COMPLETED -> PresUEmerald to PresUEmeraldLight
                            OrderStatus.CANCELLED, OrderStatus.REJECTED -> Color(0xFFEF4444) to Color(0xFFFEE2E2)
                        }

                        GlassBadge(
                            text = order.status.localizedDisplayName(),
                            color = statusColor,
                            backgroundColor = statusBg
                        )
                    }
                }
            }

            // 1B. PARTICIPANT PROFILE CARDS (Consistent Avatar Display)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassAvatar(
                            name = order.jastiperName.ifBlank { stringResource(R.string.order_detail_jastiper_label) },
                            photoUrl = order.jastiperPhotoUrl,
                            imageRes = if (order.jastiperName.contains("Zahara", ignoreCase = true)) R.drawable.img_avatar_zahara else null,
                            size = 38.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.order_detail_jastiper_label), fontSize = 10.sp, color = textSecondary)
                            Text(
                                text = order.jastiperName.ifBlank { stringResource(R.string.common_presuniv_student) },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassAvatar(
                            name = order.buyerName.ifBlank { stringResource(R.string.order_detail_buyer_label) },
                            photoUrl = order.buyerPhotoUrl,
                            size = 38.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.order_detail_buyer_label), fontSize = 10.sp, color = textSecondary)
                            Text(
                                text = order.buyerName.ifBlank { stringResource(R.string.common_presuniv_student) },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 2. FINANCIAL BREAKDOWN CARD
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.order_detail_product_price_actual),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = textSecondary
                        )
                        Text(
                            text = order.actualProductPrice ?: stringResource(R.string.order_detail_waiting_store_receipt),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            color = textPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.order_detail_subtotal_items_fmt, order.quantity),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = textSecondary
                        )
                        Text(
                            text = order.productSubtotal ?: stringResource(
                                if (order.actualProductPrice != null) R.string.order_detail_confirmed_badge
                                else R.string.order_detail_waiting_price_confirm
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            color = textPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.order_detail_jastip_fee),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = textSecondary
                        )
                        Text(
                            text = order.jastipFee,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            color = textPrimary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE2EBF5))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.orders_card_total_label),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = textPrimary
                        )
                        Text(
                            text = order.totalPrice.ifBlank {
                                order.totalEstimate.ifBlank { stringResource(R.string.order_detail_waiting_price_confirm) }
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = PresUBlue,
                                fontSize = 17.sp
                            )
                        )
                    }
                }
            }

            // 2B. BUYER QRIS PAYMENT VIEW CARD
            if (!isJastiperMode) {
                val qrisSaveDeviceFailed = stringResource(R.string.order_detail_qris_save_device_failed)
                BuyerQrisPaymentCard(
                    jastiperName = order.jastiperName,
                    qrisUrl = qrisUrl,
                    isLoading = isQrisLoading,
                    error = qrisError,
                    isSaving = isSavingQris,
                    saveFeedback = qrisSaveFeedback,
                    onRetry = onRetryLoadQris,
                    onZoomClick = { showZoomedQris = true },
                    onSaveClick = {
                        val url = qrisUrl ?: return@BuyerQrisPaymentCard
                        scope.launch {
                            isSavingQris = true
                            qrisSaveFeedback = null
                            val res = AccountMediaUtils.saveQrisImageToDevice(context, url, order.jastiperName)
                            isSavingQris = false
                            qrisSaveFeedback = res.fold(
                                onSuccess = { it },
                                onFailure = { it.message ?: qrisSaveDeviceFailed }
                            )
                        }
                    }
                )
            }

            // 2C. DUAL HANDOVER & ARCHIVING AUDIT CARD
            if (order.status == OrderStatus.COMPLETED || order.handoverConfirmedByJastiper || order.effectiveIsArchived) {
                HandoverAuditCard(order = order)
            }

            // 3. STATUS PESANAN TIMELINE
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = stringResource(R.string.order_detail_timeline_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = textPrimary
                    )

                    val status = order.status
                    val isPendingDone = status != OrderStatus.PENDING && status != OrderStatus.CANCELLED && status != OrderStatus.REJECTED
                    val isPendingActive = status == OrderStatus.PENDING

                    val isAcceptedDone = status == OrderStatus.SHOPPING || status == OrderStatus.READY || status == OrderStatus.COMPLETED
                    val isAcceptedActive = status == OrderStatus.ACCEPTED

                    val isShoppingDone = status == OrderStatus.READY || status == OrderStatus.COMPLETED
                    val isShoppingActive = status == OrderStatus.SHOPPING

                    val isReadyDone = status == OrderStatus.COMPLETED
                    val isReadyActive = status == OrderStatus.READY

                    val isCompletedDone = status == OrderStatus.COMPLETED && order.effectiveIsArchived
                    val isCompletedActive = status == OrderStatus.COMPLETED && !order.effectiveIsArchived

                    val isCancelledOrRejected = status == OrderStatus.CANCELLED || status == OrderStatus.REJECTED

                    VerticalStatusStep(
                        isCompleted = isPendingDone,
                        isActive = isPendingActive,
                        title = OrderStatus.PENDING.localizedDisplayName(),
                        subtitle = if (isPendingActive) {
                            stringResource(R.string.order_detail_timeline_pending_sub)
                        } else {
                            order.orderTime.ifBlank { stringResource(R.string.order_detail_timeline_submitted) }
                        },
                        isLast = false
                    )

                    if (!isCancelledOrRejected) {
                        VerticalStatusStep(
                            isCompleted = isAcceptedDone,
                            isActive = isAcceptedActive,
                            title = OrderStatus.ACCEPTED.localizedDisplayName(),
                            subtitle = if (isAcceptedActive) stringResource(R.string.order_detail_timeline_accepted_sub) else null,
                            isLast = false
                        )

                        VerticalStatusStep(
                            isCompleted = isShoppingDone,
                            isActive = isShoppingActive,
                            title = OrderStatus.SHOPPING.localizedDisplayName(),
                            subtitle = if (isShoppingActive) {
                                stringResource(R.string.order_detail_timeline_shopping_sub_fmt, order.destinationName)
                            } else null,
                            isLast = false
                        )

                        VerticalStatusStep(
                            isCompleted = isReadyDone,
                            isActive = isReadyActive,
                            title = OrderStatus.READY.localizedDisplayName(),
                            subtitle = if (isReadyActive) {
                                stringResource(R.string.order_detail_timeline_ready_sub_fmt, order.effectiveDeliveryTitle)
                            } else null,
                            isLast = false
                        )

                        VerticalStatusStep(
                            isCompleted = isCompletedDone,
                            isActive = isCompletedActive,
                            title = OrderStatus.COMPLETED.localizedDisplayName(),
                            subtitle = when {
                                order.effectiveIsArchived -> stringResource(R.string.order_detail_timeline_completed_archived_sub)
                                status == OrderStatus.COMPLETED -> stringResource(R.string.order_detail_timeline_completed_waiting_sub)
                                else -> null
                            },
                            isLast = true
                        )
                    } else {
                        VerticalStatusStep(
                            isCompleted = false,
                            isActive = true,
                            title = if (status == OrderStatus.CANCELLED) {
                                OrderStatus.CANCELLED.localizedDisplayName()
                            } else {
                                OrderStatus.REJECTED.localizedDisplayName()
                            },
                            subtitle = if (status == OrderStatus.CANCELLED) {
                                stringResource(R.string.order_detail_timeline_cancelled_sub)
                            } else {
                                stringResource(R.string.order_detail_timeline_rejected_sub)
                            },
                            isLast = true
                        )
                    }
                }
            }

            // 4. ALAMAT PENGANTARAN SNAPSHOT (Privacy-aware for Jastiper)
            OrderDeliveryAddressCard(
                order = order,
                isJastiperMode = isJastiperMode
            )

            Spacer(modifier = Modifier.height(6.dp))

            // JASTIPER ROLE ACTIONS
            if (isJastiperMode && (onUpdateStatus != null || onJastiperConfirmHandover != null)) {
                when (order.status) {
                    OrderStatus.PENDING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassButton(
                                text = stringResource(R.string.order_detail_action_reject_full),
                                onClick = {
                                    onUpdateStatus?.invoke(order.id, OrderStatus.REJECTED)
                                    onDismiss()
                                },
                                variant = GlassButtonVariant.SECONDARY,
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(
                                text = stringResource(R.string.order_detail_action_accept),
                                onClick = {
                                    onUpdateStatus?.invoke(order.id, OrderStatus.ACCEPTED)
                                    onDismiss()
                                },
                                variant = GlassButtonVariant.PRIMARY,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OrderStatus.ACCEPTED -> {
                        GlassButton(
                            text = stringResource(R.string.order_detail_action_start_shopping_long),
                            onClick = {
                                onUpdateStatus?.invoke(order.id, OrderStatus.SHOPPING)
                                onDismiss()
                            },
                            variant = GlassButtonVariant.PRIMARY,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OrderStatus.SHOPPING -> {
                        if (onPromptPriceUpdate != null) {
                            GlassButton(
                                text = stringResource(
                                    if (order.isPriceConfirmedByJastiper) R.string.order_detail_action_edit_price
                                    else R.string.order_detail_action_input_price_short
                                ),
                                onClick = {
                                    onPromptPriceUpdate(order)
                                    onDismiss()
                                },
                                variant = GlassButtonVariant.SECONDARY,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        GlassButton(
                            text = stringResource(R.string.order_detail_action_mark_ready),
                            onClick = {
                                onUpdateStatus?.invoke(order.id, OrderStatus.READY)
                                onDismiss()
                            },
                            variant = GlassButtonVariant.PRIMARY,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OrderStatus.READY -> {
                        if (showJastiperHandoverDialog) {
                            InlineHandoverConfirmationCard(
                                title = stringResource(R.string.order_detail_handover_title),
                                message = stringResource(
                                    R.string.order_detail_handover_body_fmt,
                                    order.itemName,
                                    order.buyerName.ifBlank { stringResource(R.string.orders_fallback_buyer) }
                                ),
                                confirmText = stringResource(R.string.orders_handover_dialog_confirm),
                                cancelText = stringResource(R.string.common_cancel),
                                confirmTestTag = "confirm_jastiper_handover_dialog_button",
                                onConfirm = {
                                    showJastiperHandoverDialog = false
                                    if (onJastiperConfirmHandover != null) {
                                        onJastiperConfirmHandover(order.id)
                                    } else {
                                        onUpdateStatus?.invoke(order.id, OrderStatus.COMPLETED)
                                    }
                                    onDismiss()
                                },
                                onCancel = { showJastiperHandoverDialog = false }
                            )
                        } else {
                            GlassButton(
                                text = stringResource(
                                    if (isHandoverActionInFlight) R.string.order_detail_processing_btn
                                    else R.string.order_detail_action_handover_done
                                ),
                                enabled = !isHandoverActionInFlight && !order.handoverConfirmedByJastiper,
                                onClick = { showJastiperHandoverDialog = true },
                                variant = GlassButtonVariant.EMERALD,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "detail_jastiper_handover_button"
                            )
                        }
                    }
                    else -> {}
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // BUYER RECEIPT CONFIRMATION CTA (On COMPLETED & !effectiveIsArchived)
            if (!isJastiperMode && order.status == OrderStatus.COMPLETED && !order.effectiveIsArchived && onBuyerConfirmReceived != null) {
                if (showBuyerReceivedDialog) {
                    InlineHandoverConfirmationCard(
                        title = stringResource(R.string.orders_receipt_dialog_title),
                        message = stringResource(
                            R.string.order_detail_received_body_fmt,
                            order.itemName,
                            order.jastiperName.ifBlank { stringResource(R.string.orders_fallback_jastiper) }
                        ),
                        confirmText = stringResource(R.string.orders_receipt_dialog_confirm),
                        cancelText = stringResource(R.string.common_no),
                        confirmTestTag = "confirm_buyer_received_dialog_button",
                        onConfirm = {
                            showBuyerReceivedDialog = false
                            onBuyerConfirmReceived.invoke(order.id)
                        },
                        onCancel = { showBuyerReceivedDialog = false }
                    )
                } else {
                    GlassButton(
                        text = stringResource(
                            if (isHandoverActionInFlight) R.string.orders_card_confirming_btn
                            else R.string.orders_card_received_btn
                        ),
                        enabled = !isHandoverActionInFlight,
                        onClick = { showBuyerReceivedDialog = true },
                        variant = GlassButtonVariant.EMERALD,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "detail_buyer_received_button"
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // CANCEL ORDER BUTTON (Available only while status is PENDING for Buyer)
            if (order.status == OrderStatus.PENDING && onCancelOrder != null && !isJastiperMode) {
                GlassButton(
                    text = stringResource(R.string.order_detail_action_cancel_short),
                    onClick = {
                        onCancelOrder(order.id)
                        onDismiss()
                    },
                    variant = GlassButtonVariant.SECONDARY,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // CHAT CTA BUTTON
            GlassButton(
                text = if (isJastiperMode) {
                    stringResource(
                        R.string.order_detail_action_chat_buyer_fmt,
                        order.buyerName.ifBlank { stringResource(R.string.common_default_student_name) }
                    )
                } else {
                    stringResource(R.string.order_detail_action_chat_jastiper)
                },
                onClick = {
                    onDismiss()
                    onChatWithJastiper(if (isJastiperMode) order.buyerId else order.jastiperId)
                },
                variant = if (isJastiperMode) GlassButtonVariant.SECONDARY else GlassButtonVariant.PRIMARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
        }
    }

    // Fullscreen Zoomed QRIS Dialog
    if (showZoomedQris && !qrisUrl.isNullOrBlank()) {
        Dialog(onDismissRequest = { showZoomedQris = false }) {
            ProvideJastipKuLocale {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.order_detail_qris_dialog_title_fmt,
                            order.jastiperName.ifBlank { stringResource(R.string.order_detail_jastiper_label) }
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        val zoomReq = remember(context, qrisUrl) {
                            ImageRequest.Builder(context)
                                .data(qrisUrl)
                                .size(960)
                                .crossfade(120)
                                .build()
                        }
                        val zoomPainter = rememberAsyncImagePainter(model = zoomReq)
                        Image(
                            painter = zoomPainter,
                            contentDescription = stringResource(R.string.order_detail_qris_zoom_desc),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        )
                        if (zoomPainter.state is AsyncImagePainter.State.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = PresUBlue)
                        }
                    }
                    GlassButton(
                        text = stringResource(R.string.common_close),
                        onClick = { showZoomedQris = false },
                        variant = GlassButtonVariant.SECONDARY,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun BuyerQrisPaymentCard(
    jastiperName: String,
    qrisUrl: String?,
    isLoading: Boolean,
    error: String?,
    isSaving: Boolean,
    saveFeedback: String?,
    onRetry: (() -> Unit)?,
    onZoomClick: () -> Unit,
    onSaveClick: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val cardBg = if (isDark) Color(0xCC132644) else Color.White
    val cardBorder = if (isDark) LiquidGlassBorder else Color(0xFFE2EAF4)
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
            .padding(16.dp)
            .testTag("buyer_qris_payment_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = null,
                        tint = PresUBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.order_detail_qris_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = textPrimary
                    )
                }

                if (!qrisUrl.isNullOrBlank()) {
                    GlassBadge(
                        text = stringResource(R.string.order_detail_qris_available_badge),
                        color = PresUEmerald,
                        backgroundColor = PresUEmeraldLight
                    )
                }
            }

            when {
                isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PresUBlue, strokeWidth = 2.dp)
                        Text(stringResource(R.string.order_detail_qris_loading_short), fontSize = 12.sp, color = textSecondary)
                    }
                }
                error != null -> {
                    Text(error, fontSize = 12.sp, color = Color(0xFFEF4444))
                    if (onRetry != null) {
                        OutlinedButton(onClick = onRetry) {
                            Text(stringResource(R.string.order_detail_qris_reload_btn), fontSize = 12.sp)
                        }
                    }
                }
                !qrisUrl.isNullOrBlank() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(16.dp))
                            .clickable(onClick = onZoomClick)
                            .testTag("order_qris_image"),
                        contentAlignment = Alignment.Center
                    ) {
                        val density = LocalDensity.current
                        val qrisH = remember(density) { with(density) { 190.dp.roundToPx() } }
                        val qrisReq = remember(context, qrisUrl, qrisH) {
                            ImageRequest.Builder(context)
                                .data(qrisUrl)
                                .size(qrisH * 2, qrisH)
                                .crossfade(120)
                                .build()
                        }
                        val qrisPainter = rememberAsyncImagePainter(model = qrisReq)
                        Image(
                            painter = qrisPainter,
                            contentDescription = stringResource(
                                R.string.order_detail_qris_content_desc_fmt,
                                jastiperName.ifBlank { stringResource(R.string.order_detail_jastiper_label) }
                            ),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(10.dp)
                        )
                        if (qrisPainter.state is AsyncImagePainter.State.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = PresUBlue)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onZoomClick,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.order_detail_qris_zoom_btn_short), fontSize = 12.sp)
                        }
                        GlassButton(
                            text = stringResource(
                                if (isSaving) R.string.order_detail_qris_saving
                                else R.string.order_detail_qris_save_btn_short
                            ),
                            enabled = !isSaving,
                            onClick = onSaveClick,
                            variant = GlassButtonVariant.SECONDARY,
                            icon = {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f),
                            testTag = "save_qris_image_button"
                        )
                    }

                    if (!saveFeedback.isNullOrBlank()) {
                        Text(
                            text = saveFeedback,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            color = PresUEmerald
                        )
                    }

                    Text(
                        text = stringResource(R.string.order_detail_qris_scan_note),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = textSecondary
                    )
                }
                else -> {
                    Text(
                        text = stringResource(R.string.order_detail_qris_empty_note),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun HandoverAuditCard(order: JastipOrder) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val formattingLocale = LocalAppLanguage.current.toFormattingLocale()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color(0x2600BFA5) else PresUEmeraldLight)
            .border(BorderStroke(1.dp, PresUEmerald.copy(alpha = 0.35f)), RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("handover_audit_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PresUEmerald, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (order.effectiveIsArchived) R.string.order_detail_audit_archived_title
                        else R.string.order_detail_audit_handed_title
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = textPrimary
                )
            }

            val jastiperStatus = stringResource(
                if (order.handoverConfirmedByJastiper) R.string.order_detail_audit_jastiper_confirmed
                else R.string.order_detail_audit_jastiper_done
            )
            val completedSuffix = order.formattedCompletedAt(formattingLocale)?.let { " ($it)" } ?: ""
            Text(
                text = stringResource(R.string.order_detail_audit_jastiper_line_fmt, jastiperStatus, completedSuffix),
                fontSize = 12.sp,
                color = textSecondary
            )

            Text(
                text = if (order.effectiveIsArchived) {
                    val archivedSuffix = order.formattedArchivedAt(formattingLocale)?.let { " ($it)" } ?: ""
                    stringResource(R.string.order_detail_audit_buyer_confirmed_fmt, archivedSuffix)
                } else {
                    stringResource(R.string.order_detail_audit_buyer_waiting)
                },
                fontSize = 12.sp,
                color = if (order.effectiveIsArchived) PresUEmerald else PresUAmber,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun VerticalStatusStep(
    isCompleted: Boolean,
    isActive: Boolean,
    title: String,
    subtitle: String?,
    isLast: Boolean,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight

    Row(modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isCompleted -> PresUEmerald
                            isActive -> PresUBlue
                            else -> if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFFD8E2EC)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                } else if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }

            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(28.dp)
                        .background(
                            if (isCompleted) PresUEmerald
                            else if (isDark) Color.White.copy(alpha = 0.1f)
                            else Color(0xFFE2EBF5)
                        )
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.padding(top = 2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isActive || isCompleted) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 14.sp
                ),
                color = if (isActive) PresUBlue else textPrimary
            )

            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = textSecondary
                )
            }
        }
    }
}

@Composable
private fun InlineHandoverConfirmationCard(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    confirmTestTag: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        borderColor = PresUEmerald.copy(alpha = 0.45f),
        backgroundColor = if (isDark) Color(0xFF0E2924) else PresUEmeraldLight
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = textPrimary
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                ),
                color = textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (isDark) LiquidGlassBorder else Color(0xFFCBD5E1)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = cancelText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary
                    )
                }
                GlassButton(
                    text = confirmText,
                    onClick = onConfirm,
                    variant = GlassButtonVariant.EMERALD,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1.3f),
                    testTag = confirmTestTag
                )
            }
        }
    }
}

