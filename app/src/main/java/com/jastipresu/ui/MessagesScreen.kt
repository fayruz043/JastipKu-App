package com.jastipresu.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import com.google.firebase.FirebaseApp
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.repository.FirestoreVoiceCallRepository
import com.jastipresu.domain.model.ChatMessage
import com.jastipresu.domain.model.Conversation
import com.jastipresu.ui.components.GlassAvatar
import com.jastipresu.ui.components.GlassBackground
import com.jastipresu.ui.components.GlassCard
import com.jastipresu.ui.components.GlassChip
import com.jastipresu.ui.components.GlassSearchBar
import com.jastipresu.ui.components.OrderDetailSheet
import com.jastipresu.ui.components.VoiceCallOverlay
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassCard
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.LiquidTextMuted
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LiquidTextSecondaryLight
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresURose
import com.jastipresu.ui.theme.PresUSkyBlue
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import com.jastipresu.viewmodel.ConversationOrderClassification
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.VoiceCallViewModel

private val MessagesCardLargeShape = RoundedCornerShape(JastipKuTokens.Radius.cardLarge)
private val MessagesCardCompactShape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact)
private val MessagesPillShape = RoundedCornerShape(JastipKuTokens.Radius.pill)
private val MessagesOrderTagShape = RoundedCornerShape(8.dp)
private val MessagesAttachShape = RoundedCornerShape(10.dp)
private val MessagesChatImageShape = RoundedCornerShape(14.dp)
private val BubbleShapeMe = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 5.dp)
private val BubbleShapeOther = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 5.dp, bottomEnd = 20.dp)
private val MyBubbleGradientBrush = Brush.horizontalGradient(listOf(Color(0xFF0066FF), Color(0xFF2575FC)))

@Composable
fun MessagesScreen(
    viewModel: MessagesViewModel,
    modifier: Modifier = Modifier,
    showBackground: Boolean = true,
    voiceCallViewModel: VoiceCallViewModel? = null,
    showVoiceCallOverlay: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    var zoomedImageModel by remember { mutableStateOf<Any?>(null) }
    var localCallFeedback by remember { mutableStateOf<String?>(null) }

    val fallbackVoiceCallViewModel = remember(voiceCallViewModel, context) {
        if (voiceCallViewModel == null &&
            runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        ) {
            runCatching {
                VoiceCallViewModel(FirestoreVoiceCallRepository(context.applicationContext))
            }.getOrNull()
        } else {
            null
        }
    }
    DisposableEffect(fallbackVoiceCallViewModel) {
        onDispose { fallbackVoiceCallViewModel?.cleanup() }
    }

    val effectiveVoiceCallViewModel = voiceCallViewModel ?: fallbackVoiceCallViewModel
    val voiceCallUiStateState = effectiveVoiceCallViewModel?.uiState?.collectAsStateWithLifecycle()
    val voiceCallUiState = voiceCallUiStateState?.value

    LaunchedEffect(uiState.currentUserId, effectiveVoiceCallViewModel) {
        if (effectiveVoiceCallViewModel != null && uiState.currentUserId.isNotBlank()) {
            effectiveVoiceCallViewModel.startListeningForIncomingCalls(uiState.currentUserId)
        }
    }

    var pendingStartCallConversation by remember { mutableStateOf<Conversation?>(null) }
    var pendingAcceptCall by remember { mutableStateOf(false) }

    val startCallAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val conv = pendingStartCallConversation
        pendingStartCallConversation = null
        if (isGranted && conv != null && effectiveVoiceCallViewModel != null) {
            effectiveVoiceCallViewModel.startCall(
                context = context,
                conversation = conv,
                callerId = uiState.currentUserId,
                callerName = uiState.currentUserName,
                callerPhotoUrl = uiState.currentUserPhotoUrl
            )
        } else if (!isGranted) {
            val msg = AppLocaleManager.getString(R.string.messages_mic_permission_outgoing, "Izin mikrofon diperlukan untuk melakukan panggilan suara.")
            if (effectiveVoiceCallViewModel != null) {
                effectiveVoiceCallViewModel.showFeedback(msg)
            } else {
                localCallFeedback = msg
            }
        }
    }

    val acceptCallAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val shouldAccept = pendingAcceptCall
        pendingAcceptCall = false
        if (isGranted && shouldAccept) {
            effectiveVoiceCallViewModel?.acceptIncomingCall(context)
        } else if (!isGranted) {
            val msg = AppLocaleManager.getString(R.string.permission_mic_required_incoming_call, "Izin mikrofon diperlukan untuk menerima panggilan suara.")
            if (effectiveVoiceCallViewModel != null) {
                effectiveVoiceCallViewModel.showFeedback(msg)
            } else {
                localCallFeedback = msg
            }
        }
    }

    val initiateVoiceCall: (Conversation) -> Unit = { conv ->
        val vm = effectiveVoiceCallViewModel
        if (vm == null) {
            localCallFeedback = AppLocaleManager.getString(R.string.messages_voice_not_ready, "Layanan panggilan suara belum siap.")
        } else {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                vm.startCall(
                    context = context,
                    conversation = conv,
                    callerId = uiState.currentUserId,
                    callerName = uiState.currentUserName,
                    callerPhotoUrl = uiState.currentUserPhotoUrl
                )
            } else {
                pendingStartCallConversation = conv
                startCallAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val activeFeedbackMessage = voiceCallUiState?.feedbackMessage ?: localCallFeedback ?: uiState.feedbackMessage
    val clearAllFeedback = {
        localCallFeedback = null
        viewModel.clearFeedbackMessage()
        effectiveVoiceCallViewModel?.clearFeedback()
        Unit
    }

    GlassBackground(modifier = modifier, enabled = showBackground) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTablet = maxWidth >= 700.dp

            if (isTablet) {
                // 2-Pane Tablet layout
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(0.4f)
                            .fillMaxHeight()
                    ) {
                        ConversationListView(
                            conversations = uiState.conversations,
                            conversationOrderClassifications = uiState.conversationOrderClassifications,
                            selectedId = uiState.selectedConversation?.id,
                            feedbackMessage = activeFeedbackMessage,
                            onClearFeedback = { clearAllFeedback() },
                            onConversationClick = { viewModel.openConversation(it) }
                        )
                    }

                    // Hairline divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(if (isDark) LiquidGlassBorder else Color(0xFFDCE6F2))
                    )

                    Box(
                        modifier = Modifier
                            .weight(0.6f)
                            .fillMaxHeight()
                    ) {
                        if (uiState.selectedConversation != null) {
                            val selectedConv = uiState.selectedConversation!!
                            val canCall = hasValidVoiceCallRecipient(selectedConv, uiState.currentUserId)
                            ChatDetailView(
                                conversation = selectedConv,
                                messages = uiState.currentMessages,
                                inputText = uiState.messageText,
                                feedbackMessage = activeFeedbackMessage,
                                onClearFeedback = { clearAllFeedback() },
                                onInputChange = { viewModel.onMessageTextChanged(it) },
                                onSendMessage = { viewModel.sendMessage() },
                                onSendQuickMessage = { quickMsg ->
                                    viewModel.onMessageTextChanged(quickMsg)
                                    viewModel.sendMessage()
                                },
                                onImageSelected = { uri -> viewModel.sendChatImage(context, uri) },
                                onRetryImageUpload = { msgId -> viewModel.retryFailedImageMessage(context, msgId) },
                                onDismissFailedImage = { msgId -> viewModel.dismissFailedImageMessage(msgId) },
                                onImageClick = { model -> zoomedImageModel = model },
                                onOpenOrderContext = { orderId -> viewModel.openOrderContextDetail(orderId) },
                                onStartVoiceCall = if (canCall) {
                                    { initiateVoiceCall(selectedConv) }
                                } else null,
                                onBack = { viewModel.closeConversation() }
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.messages_select_conv_prompt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isDark) LiquidTextMuted else LiquidTextSecondaryLight
                                )
                            }
                        }
                    }
                }
            } else {
                // Phone layout: Show conversation list OR full-screen chat
                if (uiState.selectedConversation != null) {
                    val selectedConv = uiState.selectedConversation!!
                    val canCall = hasValidVoiceCallRecipient(selectedConv, uiState.currentUserId)
                    ChatDetailView(
                        conversation = selectedConv,
                        messages = uiState.currentMessages,
                        inputText = uiState.messageText,
                        feedbackMessage = activeFeedbackMessage,
                        onClearFeedback = { clearAllFeedback() },
                        onInputChange = { viewModel.onMessageTextChanged(it) },
                        onSendMessage = { viewModel.sendMessage() },
                        onSendQuickMessage = { quickMsg ->
                            viewModel.onMessageTextChanged(quickMsg)
                            viewModel.sendMessage()
                        },
                        onImageSelected = { uri -> viewModel.sendChatImage(context, uri) },
                        onRetryImageUpload = { msgId -> viewModel.retryFailedImageMessage(context, msgId) },
                        onDismissFailedImage = { msgId -> viewModel.dismissFailedImageMessage(msgId) },
                        onImageClick = { model -> zoomedImageModel = model },
                        onOpenOrderContext = { orderId -> viewModel.openOrderContextDetail(orderId) },
                        onStartVoiceCall = if (canCall) {
                            { initiateVoiceCall(selectedConv) }
                        } else null,
                        onBack = { viewModel.closeConversation() },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    ConversationListView(
                        conversations = uiState.conversations,
                        conversationOrderClassifications = uiState.conversationOrderClassifications,
                        selectedId = null,
                        feedbackMessage = activeFeedbackMessage,
                        onClearFeedback = { clearAllFeedback() },
                        onConversationClick = { viewModel.openConversation(it) }
                    )
                }
            }
        }
    }

    // Full-screen zoom modal for chat images
    zoomedImageModel?.let { imageData ->
        ChatImageZoomDialog(
            imageModel = imageData,
            onDismiss = { zoomedImageModel = null }
        )
    }

    // Order detail modal opened from within chat header
    uiState.selectedOrderForDetail?.let { order ->
        val isJastiperMode = uiState.currentMode == com.jastipresu.domain.model.UserMode.JASTIPER ||
            (uiState.currentUserId.isNotBlank() && order.jastiperId == uiState.currentUserId && order.buyerId != uiState.currentUserId)
        OrderDetailSheet(
            order = order,
            onDismiss = { viewModel.closeOrderContextDetail() },
            onChatWithJastiper = { /* already in chat */ },
            onCancelOrder = if (!isJastiperMode) viewModel::cancelOrder else null,
            isJastiperMode = isJastiperMode,
            onUpdateStatus = if (isJastiperMode) viewModel::updateOrderStatus else null,
            qrisUrl = uiState.orderQrisUrls[order.id],
            isQrisLoading = uiState.qrisLoadingOrderId == order.id,
            qrisError = uiState.qrisErrorByOrderId[order.id],
            onRetryLoadQris = { viewModel.loadQrisForOrder(order) },
            isHandoverActionInFlight = uiState.confirmingOrderIds.contains(order.id),
            onJastiperConfirmHandover = viewModel::confirmJastiperHandover,
            onBuyerConfirmReceived = viewModel::confirmBuyerOrderReceived
        )
    }

    if (showVoiceCallOverlay && effectiveVoiceCallViewModel != null && voiceCallUiState != null) {
        VoiceCallOverlay(
            uiState = voiceCallUiState,
            currentUserId = uiState.currentUserId,
            onAcceptCall = {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    effectiveVoiceCallViewModel.acceptIncomingCall(context)
                } else {
                    pendingAcceptCall = true
                    acceptCallAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onRejectCall = { effectiveVoiceCallViewModel.rejectIncomingCall() },
            onEndCall = { effectiveVoiceCallViewModel.endActiveCall() },
            onToggleMute = { effectiveVoiceCallViewModel.toggleMute() },
            onToggleSpeaker = { effectiveVoiceCallViewModel.toggleSpeaker() }
        )
    }
}

private fun hasValidVoiceCallRecipient(
    conversation: Conversation,
    currentUserId: String
): Boolean {
    if (conversation.id.isBlank()) return false
    val otherId = conversation.participantId.ifBlank {
        conversation.participantIds.firstOrNull { it.isNotBlank() && it != currentUserId }.orEmpty()
    }
    if (otherId.isBlank() || (currentUserId.isNotBlank() && otherId == currentUserId)) {
        return false
    }
    return conversation.participantIds.isEmpty() || conversation.participantIds.size == 2
}

@Composable
private fun ConversationListView(
    conversations: List<Conversation>,
    conversationOrderClassifications: Map<String, ConversationOrderClassification> = emptyMap(),
    selectedId: String?,
    feedbackMessage: String? = null,
    onClearFeedback: () -> Unit = {},
    onConversationClick: (Conversation) -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val textMuted = if (isDark) LiquidTextMuted else JastipKuTokens.Colors.Light.inkMuted
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableStateOf("Semua") }
    val listState = rememberLazyListState()

    val filteredConversations = remember(
        conversations,
        conversationOrderClassifications,
        searchQuery,
        selectedTab
    ) {
        conversations.filter { conv ->
            val matchesQuery = searchQuery.isBlank() ||
                conv.participantName.contains(searchQuery, ignoreCase = true) ||
                conv.latestMessage.contains(searchQuery, ignoreCase = true) ||
                conv.orderContext.contains(searchQuery, ignoreCase = true)

            val orderClass = conversationOrderClassifications[conv.id]
            val matchesTab = when (selectedTab) {
                "Semua" -> orderClass?.matchesCompletedTab != true
                "Aktif Belanja" -> orderClass?.matchesActiveTab == true
                "Selesai" -> orderClass?.matchesCompletedTab == true
                else -> true
            }

            matchesQuery && matchesTab
        }
    }

    val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomListClearance = 112.dp + navBarsBottom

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
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .testTag("messages_conversation_list"),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 12.dp,
                    bottom = bottomListClearance
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "messages_header", contentType = "messages_header") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.messages_overline),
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
                            text = stringResource(R.string.messages_title),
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
                            modifier = Modifier.testTag("messages_large_title")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.messages_subtitle),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = textSecondary
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        GlassSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = stringResource(R.string.messages_search_placeholder),
                            testTag = "messages_search_bar"
                        )
                    }
                }

                item(key = "messages_filters", contentType = "messages_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "semua", contentType = "filter_chip") {
                            GlassChip(
                                text = stringResource(R.string.messages_filter_all),
                                selected = selectedTab == "Semua",
                                onClick = { selectedTab = "Semua" },
                                modifier = Modifier.heightIn(min = 38.dp),
                                testTag = "messages_filter_semua"
                            )
                        }
                        item(key = "aktif", contentType = "filter_chip") {
                            GlassChip(
                                text = stringResource(R.string.messages_filter_active),
                                selected = selectedTab == "Aktif Belanja",
                                onClick = { selectedTab = "Aktif Belanja" },
                                modifier = Modifier.heightIn(min = 38.dp),
                                testTag = "messages_filter_aktif"
                            )
                        }
                        item(key = "selesai", contentType = "filter_chip") {
                            GlassChip(
                                text = stringResource(R.string.messages_filter_completed),
                                selected = selectedTab == "Selesai",
                                onClick = { selectedTab = "Selesai" },
                                modifier = Modifier.heightIn(min = 38.dp),
                                testTag = "messages_filter_selesai"
                            )
                        }
                    }
                }

                if (filteredConversations.isEmpty()) {
                    item(key = "messages_empty", contentType = "empty_card") {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MessagesCardLargeShape,
                            testTag = "empty_conversations_card"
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
                                        .background(if (isDark) Color(0x22FFFFFF) else JastipKuTokens.Colors.Light.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (searchQuery.isNotBlank()) {
                                        stringResource(R.string.messages_empty_not_found)
                                    } else {
                                        stringResource(R.string.messages_empty_none)
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    ),
                                    color = textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (searchQuery.isNotBlank()) {
                                        stringResource(R.string.messages_empty_not_found_desc, searchQuery)
                                    } else {
                                        stringResource(R.string.messages_empty_none_desc)
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                    color = textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredConversations,
                        key = { it.id },
                        contentType = { "conversation_card" }
                    ) { conv ->
                        val isSelected = conv.id == selectedId
                        val avatarRes = remember(conv.participantName) {
                            if (conv.participantName.contains("Zahara", ignoreCase = true)) {
                                R.drawable.img_avatar_zahara
                            } else null
                        }
                        val onConvClick = remember(conv, onConversationClick) { { onConversationClick(conv) } }

                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    role = Role.Button
                                },
                            shape = MessagesCardLargeShape,
                            borderColor = if (isSelected) accentColor.copy(alpha = 0.55f) else hairline,
                            backgroundColor = if (isSelected) {
                                if (isDark) PresUBlue.copy(alpha = 0.2f) else JastipKuTokens.Colors.Light.accentSoft
                            } else null,
                            onClick = onConvClick,
                            testTag = "conversation_item_${conv.id}"
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassAvatar(
                                    name = conv.participantName,
                                    imageRes = avatarRes,
                                    photoUrl = conv.participantPhotoUrl,
                                    size = if (isCompactPhone) 46.dp else 52.dp,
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
                                            text = conv.participantName,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JastipKuFontFamilies.primary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            ),
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )

                                        Spacer(modifier = Modifier.width(8.dp))

                                        if (conv.timestamp.isNotBlank()) {
                                            Text(
                                                text = conv.timestamp,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JastipKuFontFamilies.mono,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (conv.unreadCount > 0) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (conv.unreadCount > 0) accentColor else textMuted
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(3.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = conv.latestMessage.ifBlank { stringResource(R.string.messages_tap_to_start) },
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JastipKuFontFamilies.primary,
                                                fontSize = 13.sp,
                                                fontWeight = if (conv.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = if (conv.unreadCount > 0) textPrimary else textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )

                                        if (conv.unreadCount > 0) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                                                    .clip(CircleShape)
                                                    .background(PresURose)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (conv.unreadCount > 99) "99+" else "${conv.unreadCount}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JastipKuFontFamilies.mono,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        fontSize = 10.sp
                                                    ),
                                                    modifier = Modifier.testTag("conversation_unread_${conv.id}")
                                                )
                                            }
                                        }
                                    }

                                    if (conv.orderContext.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(MessagesOrderTagShape)
                                                .background(if (isDark) PresUSkyBlue.copy(alpha = 0.14f) else JastipKuTokens.Colors.Light.accentSoft)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = conv.orderContext,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JastipKuFontFamilies.compact,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = accentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (feedbackMessage != null) {
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = horizontalPadding)
                        .padding(bottom = 92.dp)
                        .semantics(mergeDescendants = true) {}
                        .testTag("messages_list_feedback_banner"),
                    shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                    containerColor = if (isDark) LiquidGlassCard else JastipKuTokens.Colors.Light.inkPrimary,
                    contentColor = Color.White,
                    action = {
                        TextButton(onClick = onClearFeedback) {
                            Text(
                                stringResource(R.string.common_close),
                                color = if (isDark) PresUSkyBlue else Color(0xFF93C5FD),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                ) {
                    Text(text = feedbackMessage, fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * Individual Chat Detail View:
 * Uses a transparent Scaffold with contentWindowInsets = WindowInsets(0) so topBar and bottomBar
 * handle their respective safeDrawing / navigationBars.union(ime) insets strictly in the layout
 * phase without duplicate consumption or composition-phase inset reads.
 */
@Composable
private fun ChatDetailView(
    conversation: Conversation,
    messages: List<ChatMessage>,
    inputText: String,
    feedbackMessage: String?,
    onClearFeedback: () -> Unit,
    onInputChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onSendQuickMessage: (String) -> Unit,
    onImageSelected: (Uri) -> Unit,
    onRetryImageUpload: (String) -> Unit,
    onDismissFailedImage: (String) -> Unit,
    onImageClick: (Any) -> Unit,
    onOpenOrderContext: (String?) -> Unit,
    onStartVoiceCall: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Intercept hardware/system back button to return to conversation list
    BackHandler {
        onBack()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onImageSelected(uri)
        }
    }

    val listState = rememberLazyListState()
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val textMuted = if (isDark) LiquidTextMuted else JastipKuTokens.Colors.Light.inkMuted
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val focusRequester = remember { FocusRequester() }
    var isInputFocused by remember { mutableStateOf(false) }

    val chip1 = stringResource(R.string.messages_quick_chip_1)
    val chip2 = stringResource(R.string.messages_quick_chip_2)
    val chip3 = stringResource(R.string.messages_quick_chip_3)
    val chip4 = stringResource(R.string.messages_quick_chip_4)
    val quickMessageChips = remember(chip1, chip2, chip3, chip4) {
        listOf(chip1, chip2, chip3, chip4)
    }

    // Scroll to bottom on conversation open or new messages,
    // and keep latest message visible whenever system bars or IME resize the viewport.
    var hasInitialScrolled by remember(conversation.id) { mutableStateOf(false) }
    val currentMessageCount by rememberUpdatedState(messages.size)
    val currentInputFocused by rememberUpdatedState(isInputFocused)
    var wasAtBottom by remember(conversation.id) { mutableStateOf(true) }

    LaunchedEffect(conversation.id, messages.size) {
        if (messages.isNotEmpty()) {
            if (!hasInitialScrolled) {
                listState.scrollToItem(messages.lastIndex)
                hasInitialScrolled = true
                wasAtBottom = true
            } else {
                listState.animateScrollToItem(messages.lastIndex)
                wasAtBottom = true
            }
        }
    }

    // Track scroll-at-bottom state only when scrolling settles (zero per-frame work during fling)
    LaunchedEffect(listState, conversation.id) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                val count = currentMessageCount
                if (count > 0) {
                    val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                    wasAtBottom = !listState.canScrollForward || lastVisibleIndex >= count - 2
                }
            }
    }

    // Keep latest message visible when keyboard / IME shrinks viewport height
    LaunchedEffect(listState, conversation.id) {
        var previousHeight = 0
        snapshotFlow { listState.layoutInfo.viewportSize.height }
            .distinctUntilChanged()
            .collect { newHeight ->
                if (newHeight > 0) {
                    val count = currentMessageCount
                    if (previousHeight > 0 && newHeight < previousHeight && count > 0) {
                        if (wasAtBottom || currentInputFocused) {
                            withFrameNanos { }
                            val latestCount = currentMessageCount
                            if (latestCount > 0) {
                                listState.scrollToItem(latestCount - 1)
                            }
                        }
                    }
                    previousHeight = newHeight
                }
            }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_detail_view"),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            // TOP APP BAR - Translucent iOS-inspired frosted bar extending behind status bar
            Surface(
                color = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.translucentSurface,
                shadowElevation = JastipKuTokens.Elevation.subtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .requiredSize(48.dp)
                                .testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        GlassAvatar(
                            name = conversation.participantName,
                            imageRes = if (conversation.participantName.contains("Zahara", ignoreCase = true)) R.drawable.img_avatar_zahara else null,
                            photoUrl = conversation.participantPhotoUrl,
                            size = 40.dp,
                            isOnline = true
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conversation.participantName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                ),
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(PresUEmerald)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = conversation.orderContext.ifBlank { stringResource(R.string.messages_detail_context_fallback) },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 11.sp
                                    ),
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (onStartVoiceCall != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            val callTapDesc = stringResource(
                                R.string.messages_call_tap_desc_fmt,
                                conversation.participantName
                            )
                            IconButton(
                                onClick = onStartVoiceCall,
                                modifier = Modifier
                                    .requiredSize(48.dp)
                                    .semantics {
                                        role = Role.Button
                                        stateDescription = callTapDesc
                                    }
                                    .testTag("voice_call_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isDark) PresUSkyBlue.copy(alpha = 0.2f) else JastipKuTokens.Colors.Light.accentSoft
                                        )
                                        .border(
                                            BorderStroke(1.dp, accentColor.copy(alpha = 0.38f)),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Call,
                                        contentDescription = stringResource(R.string.messages_call_btn_desc),
                                        tint = accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // ORDER CONTEXT PILL
                    if (conversation.relatedOrderId != null) {
                        HorizontalDivider(color = hairline, thickness = JastipKuTokens.Surface.hairlineWidth)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .background(if (isDark) Color(0x28000000) else JastipKuTokens.Colors.Light.canvasSubtle)
                                .clickable { onOpenOrderContext(conversation.relatedOrderId) }
                                .semantics { role = Role.Button }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.messages_order_pill_fmt,
                                            conversation.relatedOrderId,
                                            conversation.orderContext
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JastipKuFontFamilies.compact,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = accentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = stringResource(R.string.messages_order_detail_desc),
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = hairline, thickness = JastipKuTokens.Surface.hairlineWidth)
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.ime)
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    )
            ) {
                // Feedback / Upload Error Banner
                AnimatedVisibility(visible = feedbackMessage != null) {
                    feedbackMessage?.let { msg ->
                        Snackbar(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("chat_feedback_banner"),
                            shape = RoundedCornerShape(JastipKuTokens.Radius.cardCompact),
                            containerColor = Color(0xFFB91C1C),
                            contentColor = Color.White,
                            action = {
                                TextButton(onClick = onClearFeedback) {
                                    Text(stringResource(R.string.common_close), color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        ) {
                            Text(text = msg, fontSize = 12.sp)
                        }
                    }
                }

                // QUICK MESSAGE CHIPS - Shown while input is empty (pure UI state, no composition inset read)
                if (inputText.isEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.canvasSubtle)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = quickMessageChips,
                            key = { it },
                            contentType = { "quick_chip" }
                        ) { chip ->
                            GlassChip(
                                text = chip,
                                selected = false,
                                onClick = { onSendQuickMessage(chip) },
                                testTag = "quick_chip_${chip.take(5)}"
                            )
                        }
                    }
                }

                // MESSAGE COMPOSER - Strictly sits above navigation bar or software keyboard
                Surface(
                    color = if (isDark) LiquidGlassSurface else JastipKuTokens.Colors.Light.translucentSurface,
                    shadowElevation = JastipKuTokens.Elevation.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_composer_bar")
                ) {
                    Column {
                        HorizontalDivider(color = hairline, thickness = JastipKuTokens.Surface.hairlineWidth)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Attachment button for launching Android Photo Picker (real image upload)
                            IconButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .requiredSize(48.dp)
                                    .testTag("chat_attachment_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = stringResource(R.string.messages_attach_photo_short_desc),
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(JastipKuTokens.Radius.pill))
                                    .background(if (isDark) Color(0x33000000) else JastipKuTokens.Colors.Light.surfaceSecondary)
                                    .border(
                                        BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline),
                                        RoundedCornerShape(JastipKuTokens.Radius.pill)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        focusRequester.requestFocus()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.messages_input_short_placeholder),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JastipKuFontFamilies.primary,
                                            fontSize = 14.sp
                                        ),
                                        color = textMuted
                                    )
                                }

                                BasicTextField(
                                    value = inputText,
                                    onValueChange = onInputChange,
                                    textStyle = TextStyle(
                                        fontFamily = JastipKuFontFamilies.primary,
                                        color = textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Normal
                                    ),
                                    cursorBrush = SolidColor(accentColor),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Send
                                    ),
                                    keyboardActions = KeyboardActions(onSend = {
                                        if (inputText.isNotBlank()) onSendMessage()
                                    }),
                                    maxLines = 4,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .onFocusChanged { focusState ->
                                            isInputFocused = focusState.isFocused
                                        }
                                        .testTag("message_input_field")
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Box(
                                modifier = Modifier
                                    .requiredSize(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (inputText.isNotBlank()) {
                                            Brush.horizontalGradient(listOf(Color(0xFF0066FF), Color(0xFF2575FC)))
                                        } else {
                                            SolidColor(if (isDark) Color.White.copy(alpha = 0.08f) else JastipKuTokens.Colors.Light.surfaceSecondary)
                                        }
                                    )
                                    .border(
                                        BorderStroke(
                                            JastipKuTokens.Surface.hairlineWidth,
                                            if (inputText.isNotBlank()) Color.Transparent else hairline
                                        ),
                                        CircleShape
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = ripple(color = Color.White),
                                        onClick = {
                                            if (inputText.isNotBlank()) {
                                                onSendMessage()
                                            }
                                        }
                                    )
                                    .semantics { role = Role.Button }
                                    .testTag("send_message_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.messages_send_short_desc),
                                    tint = if (inputText.isNotBlank()) Color.White else textSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        // CHAT MESSAGE LIST - Occupies exact remaining height between topBar and bottomBar
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .testTag("chat_message_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = messages,
                key = { it.id },
                contentType = { msg ->
                    when {
                        msg.isImageMessage -> "chat_image_bubble"
                        msg.isCallMessage -> "chat_call_bubble"
                        else -> "chat_text_bubble"
                    }
                }
            ) { msg ->
                ChatBubble(
                    message = msg,
                    onRetryImageUpload = onRetryImageUpload,
                    onDismissFailedImage = onDismissFailedImage,
                    onImageClick = onImageClick
                )
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onRetryImageUpload: (String) -> Unit,
    onDismissFailedImage: (String) -> Unit,
    onImageClick: (Any) -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val context = LocalContext.current
    val density = LocalDensity.current

    val bubbleAlignment = if (message.isFromMe) Alignment.End else Alignment.Start
    val bubbleShape = if (message.isFromMe) BubbleShapeMe else BubbleShapeOther

    val bubbleBg = if (message.isFromMe) {
        MyBubbleGradientBrush
    } else {
        if (isDark) SolidColor(LiquidGlassSurface) else SolidColor(Color.White)
    }

    val textPrimary = if (isDark) LiquidTextPrimary else JastipKuTokens.Colors.Light.inkPrimary
    val textSecondary = if (isDark) LiquidTextSecondary else JastipKuTokens.Colors.Light.inkSecondary
    val textMuted = if (isDark) LiquidTextMuted else JastipKuTokens.Colors.Light.inkMuted
    val hairline = if (isDark) LiquidGlassBorder else JastipKuTokens.Colors.Light.hairlineBorder
    val accentColor = if (isDark) PresUSkyBlue else PresUBlue
    val textColor = if (message.isFromMe) Color.White else textPrimary
    val subtitleColor = if (message.isFromMe) Color.White.copy(alpha = 0.78f) else textMuted

    val imageModel: Any? = message.imageUrl?.takeIf { it.isNotBlank() }
        ?: message.localPreviewUri?.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = bubbleAlignment
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 284.dp)
                .clip(bubbleShape)
                .background(bubbleBg)
                .then(
                    if (!message.isFromMe) {
                        Modifier.border(
                            BorderStroke(JastipKuTokens.Surface.hairlineWidth, hairline),
                            bubbleShape
                        )
                    } else Modifier
                )
                .padding(
                    horizontal = if (message.isImageMessage) 8.dp else 14.dp,
                    vertical = if (message.isImageMessage) 8.dp else 10.dp
                )
        ) {
            Column {
                if (message.attachmentType != null && !message.isCallMessage) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (message.isFromMe) Color.White.copy(alpha = 0.2f) else JastipKuTokens.Colors.Light.accentSoft)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = if (message.isFromMe) Color.White else accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = message.attachmentTitle ?: stringResource(R.string.messages_attachment_fallback_title),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (message.isFromMe) Color.White else textPrimary
                            )
                            if (message.attachmentSubtitle != null) {
                                Text(
                                    text = message.attachmentSubtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 10.sp
                                    ),
                                    color = if (message.isFromMe) Color.White.copy(alpha = 0.85f) else textSecondary
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (message.isImageMessage) {
                    val canOpenZoom = imageModel != null && message.status == ChatMessage.STATUS_SENT
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(min = 180.dp, max = 260.dp)
                            .heightIn(min = 150.dp, max = 220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDark) Color(0xFF0F172A) else Color(0xFFE8EFF9))
                            .then(
                                if (canOpenZoom) {
                                    Modifier.clickable { onImageClick(imageModel!!) }
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("chat_image_bubble_${message.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (imageModel != null) {
                            val maxBubbleImgW = remember(density) { with(density) { 260.dp.roundToPx() } }
                            val maxBubbleImgH = remember(density) { with(density) { 220.dp.roundToPx() } }
                            val imageRequest = remember(context, imageModel, maxBubbleImgW, maxBubbleImgH) {
                                ImageRequest.Builder(context)
                                    .data(imageModel)
                                    .size(maxBubbleImgW, maxBubbleImgH)
                                    .crossfade(120)
                                    .build()
                            }
                            val imagePainter = rememberAsyncImagePainter(model = imageRequest)
                            val painterState = imagePainter.state

                            androidx.compose.foundation.Image(
                                painter = imagePainter,
                                contentDescription = stringResource(R.string.messages_chat_photo_desc),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 150.dp, max = 220.dp)
                            )

                            when (painterState) {
                                is AsyncImagePainter.State.Loading -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            color = accentColor,
                                            strokeWidth = 2.5.dp
                                        )
                                    }
                                }
                                is AsyncImagePainter.State.Error -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp)
                                            .padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.BrokenImage,
                                            contentDescription = stringResource(R.string.messages_img_load_failed),
                                            tint = if (message.isFromMe) Color.White else accentColor,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.messages_img_cannot_load),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JastipKuFontFamilies.compact),
                                            color = textColor
                                        )
                                    }
                                }
                                else -> {}
                            }
                        }

                        if (message.status == ChatMessage.STATUS_SENT && canOpenZoom) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.56f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomIn,
                                    contentDescription = stringResource(R.string.messages_img_zoom_action_desc),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        if (message.status == ChatMessage.STATUS_UPLOADING) {
                            val progress = (message.uploadProgress ?: 0f).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(12.dp)
                                    .testTag("chat_image_progress_${message.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.size(34.dp),
                                        color = Color.White,
                                        trackColor = Color.White.copy(alpha = 0.28f),
                                        strokeWidth = 3.dp
                                    )
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth(0.75f)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = Color.White,
                                        trackColor = Color.White.copy(alpha = 0.25f)
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.messages_img_uploading_simple_fmt,
                                            (progress * 100).toInt()
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JastipKuFontFamilies.mono,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        if (message.status == ChatMessage.STATUS_FAILED) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(10.dp)
                                    .testTag("chat_image_error_${message.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = stringResource(R.string.messages_img_upload_failed_desc),
                                        tint = Color(0xFFFCA5A5),
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.messages_img_upload_failed_title),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JastipKuFontFamilies.compact,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (message.status == ChatMessage.STATUS_FAILED) {
                        Spacer(modifier = Modifier.height(6.dp))
                        message.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = if (message.isFromMe) Color(0xFFFEE2E2) else PresURose,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = { onRetryImageUpload(message.messageId.ifBlank { message.id }) },
                                colors = ButtonDefaults.textButtonColors(
                                    containerColor = if (message.isFromMe) Color.White.copy(alpha = 0.22f) else JastipKuTokens.Colors.Light.accentSoft,
                                    contentColor = if (message.isFromMe) Color.White else accentColor
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_image_retry_button_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.common_retry), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }

                            TextButton(
                                onClick = { onDismissFailedImage(message.messageId.ifBlank { message.id }) },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = if (message.isFromMe) Color.White.copy(alpha = 0.85f) else textSecondary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_image_dismiss_button_${message.id}")
                            ) {
                                Text(stringResource(R.string.common_dismiss), fontSize = 12.sp)
                            }
                        }
                    }

                    if (message.text.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JastipKuFontFamilies.primary,
                                fontSize = 14.sp,
                                lineHeight = 19.sp
                            ),
                            color = textColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (message.isCallMessage) {
                    val localizedRejectedText = stringResource(R.string.voice_call_history_rejected_text)
                    val localizedMissedText = stringResource(R.string.voice_call_history_missed_text)
                    val isMissedOrRejected = message.text.contains("Ditolak", ignoreCase = true) ||
                        message.text.contains("Tak Terjawab", ignoreCase = true) ||
                        message.text.contains("Rejected", ignoreCase = true) ||
                        message.text.contains("Declined", ignoreCase = true) ||
                        message.text.contains("Missed", ignoreCase = true) ||
                        message.text.contains("拒绝") ||
                        message.text.contains("未接") ||
                        message.text.contains("拒否") ||
                        message.text.contains("不在") ||
                        message.text.contains(localizedRejectedText, ignoreCase = true) ||
                        message.text.contains(localizedMissedText, ignoreCase = true)
                    val callIcon = if (isMissedOrRejected) Icons.AutoMirrored.Filled.PhoneMissed else Icons.Default.Call
                    val callIconBg = when {
                        message.isFromMe && isMissedOrRejected -> Color(0x38FCA5A5)
                        message.isFromMe -> Color.White.copy(alpha = 0.22f)
                        isMissedOrRejected -> Color(0x1AEF4444)
                        else -> JastipKuTokens.Colors.Light.accentSoft
                    }
                    val callIconTint = when {
                        message.isFromMe -> Color.White
                        isMissedOrRejected -> PresURose
                        else -> accentColor
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("chat_call_bubble_${message.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(callIconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = callIcon,
                                contentDescription = stringResource(R.string.messages_call_history_icon_desc),
                                tint = callIconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = message.text.removePrefix("📞 ").ifBlank { stringResource(R.string.voice_call_history_latest_label) },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 18.sp
                                ),
                                color = textColor
                            )
                            message.attachmentSubtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontSize = 11.sp
                                    ),
                                    color = subtitleColor
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 14.sp,
                            lineHeight = 19.sp
                        ),
                        color = textColor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(
                text = when (message.status) {
                    ChatMessage.STATUS_UPLOADING -> stringResource(R.string.messages_status_uploading_fmt, message.timestamp)
                    ChatMessage.STATUS_FAILED -> stringResource(R.string.messages_status_failed_fmt, message.timestamp)
                    else -> message.timestamp
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JastipKuFontFamilies.mono,
                    fontSize = 10.sp
                ),
                color = when (message.status) {
                    ChatMessage.STATUS_FAILED -> PresURose
                    ChatMessage.STATUS_UPLOADING -> accentColor
                    else -> textMuted
                }
            )
            if (message.isFromMe && message.status == ChatMessage.STATUS_SENT) {
                Icon(
                    imageVector = Icons.Default.DoneAll,
                    contentDescription = stringResource(R.string.messages_status_sent_desc),
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatImageZoomDialog(
    imageModel: Any,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProvideJastipKuLocale {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("chat_image_zoom_dialog"),
                contentAlignment = Alignment.Center
            ) {
                val zoomRequest = remember(context, imageModel) {
                    ImageRequest.Builder(context)
                        .data(imageModel)
                        .size(1080)
                        .crossfade(120)
                        .build()
                }
                val zoomPainter = rememberAsyncImagePainter(model = zoomRequest)
                androidx.compose.foundation.Image(
                    painter = zoomPainter,
                    contentDescription = stringResource(R.string.messages_img_zoom_full_desc),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
                if (zoomPainter.state is AsyncImagePainter.State.Loading) {
                    CircularProgressIndicator(color = Color.White)
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(16.dp)
                        .requiredSize(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)), CircleShape)
                        .testTag("chat_image_zoom_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.messages_img_zoom_close_desc),
                        tint = Color.White
                    )
                }
            }
        }
    }
}
