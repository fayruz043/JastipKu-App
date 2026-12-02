package com.jastipresu.viewmodel

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jastipresu.R
import com.jastipresu.data.notification.LocalNotificationDispatcher
import com.jastipresu.data.notification.NotificationCoordinationState
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.data.preferences.NotificationPreferencesRepository
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.ChatMessage
import com.jastipresu.domain.model.Conversation
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.UserMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Immutable
data class ConversationOrderClassification(
    val hasActiveOrder: Boolean = false,
    val hasFinishedOrder: Boolean = false,
    val totalLinkedOrders: Int = 0,
    val activeOrderCount: Int = 0,
    val finishedOrderCount: Int = 0,
) {
    val matchesActiveTab: Boolean get() = hasActiveOrder
    val matchesCompletedTab: Boolean get() = !hasActiveOrder && hasFinishedOrder
}

@Immutable
data class MessagesUiState(
    val conversations: List<Conversation> = emptyList(),
    val conversationOrderClassifications: Map<String, ConversationOrderClassification> = emptyMap(),
    val selectedConversation: Conversation? = null,
    val currentMessages: List<ChatMessage> = emptyList(),
    val messageText: String = "",
    val selectedOrderForDetail: JastipOrder? = null,
    val currentMode: UserMode = UserMode.BUYER,
    val currentUserId: String = "",
    val currentUserName: String = AppLocaleManager.getString(R.string.common_presuniv_student, "Mahasiswa PresUniv"),
    val currentUserPhotoUrl: String? = null,
    val confirmingOrderIds: Set<String> = emptySet(),
    val orderQrisUrls: Map<String, String?> = emptyMap(),
    val qrisLoadingOrderId: String? = null,
    val qrisErrorByOrderId: Map<String, String?> = emptyMap(),
    val feedbackMessage: String? = null,
)

class MessagesViewModel(
    private val dataRepository: JastipDataRepository,
    private val userRepository: UserRepository? = null,
    private val notificationPreferencesRepository: NotificationPreferencesRepository? = null,
    private val localNotificationDispatcher: LocalNotificationDispatcher? = null,
) : ViewModel() {

    private data class PendingImageDraft(
        val conversationId: String,
        val messageId: String,
        val sourceUri: Uri,
        val createdAt: Long,
        val caption: String,
        val preparedBytes: ByteArray? = null,
        val cacheFilePath: String? = null,
    )

    private val _uiState = MutableStateFlow(MessagesUiState())
    val uiState: StateFlow<MessagesUiState> = _uiState.asStateFlow()

    private val pendingImageMessagesFlow = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val pendingImageDrafts = mutableMapOf<String, PendingImageDraft>()
    private val activeImageUploadIds = mutableSetOf<String>()

    private var messagesJob: Job? = null

    @Volatile
    private var trackedPhotoUid: String? = null
    @Volatile
    private var hasSeenNonNullPhoto: Boolean = false
    @Volatile
    private var currentNotificationPreferences: NotificationPreferences = NotificationPreferences()
    private val sessionStartedEpoch = System.currentTimeMillis()
    private val previousUnreadByConv = mutableMapOf<String, Int>()
    private val previousOrderStatusById = mutableMapOf<String, OrderStatus>()
    private var hasSeenNonEmptyOrders = false

    init {
        notificationPreferencesRepository?.let { prefsRepo ->
            viewModelScope.launch {
                prefsRepo.preferences.collect { prefs ->
                    currentNotificationPreferences = prefs
                }
            }
        }

        val currentUserFlow = userRepository?.getCurrentUser() ?: flowOf(null)
        viewModelScope.launch {
            combine(
                currentUserFlow,
                dataRepository.getConversations(),
                dataRepository.getAllOrders()
            ) { user, convs, orders ->
                val currentUid = user?.id.orEmpty()
                val userPhotoUrl = user?.photoUrl?.takeIf { it.isNotBlank() }
                if (currentUid.isNotBlank()) {
                    if (trackedPhotoUid != currentUid) {
                        trackedPhotoUid = currentUid
                        hasSeenNonNullPhoto = userPhotoUrl != null
                    } else if (userPhotoUrl != null) {
                        hasSeenNonNullPhoto = true
                    }
                }
                val shouldOverlay = currentUid.isNotBlank() && (userPhotoUrl != null || hasSeenNonNullPhoto)
                val sortedConvs = convs.map { conv ->
                    if (!shouldOverlay) conv
                    else {
                        val updatedPhotos = conv.participantPhotos.toMutableMap()
                        if (conv.participantIds.contains(currentUid)) {
                            if (userPhotoUrl != null) updatedPhotos[currentUid] = userPhotoUrl
                            else updatedPhotos.remove(currentUid)
                        }
                        val updatedParticipantPhoto = if (conv.participantId == currentUid) userPhotoUrl else conv.participantPhotoUrl
                        conv.copy(
                            participantPhotoUrl = updatedParticipantPhoto,
                            participantPhotos = updatedPhotos
                        )
                    }
                }.sortedByDescending { it.timestampEpoch }

                val enrichedOrders = if (shouldOverlay) {
                    orders.map { ord ->
                        val updatedBuyer = if (ord.buyerId == currentUid) userPhotoUrl else ord.buyerPhotoUrl
                        val updatedJastiper = if (ord.jastiperId == currentUid) userPhotoUrl else ord.jastiperPhotoUrl
                        if (updatedBuyer == ord.buyerPhotoUrl && updatedJastiper == ord.jastiperPhotoUrl) ord
                        else ord.copy(buyerPhotoUrl = updatedBuyer, jastiperPhotoUrl = updatedJastiper)
                    }
                } else {
                    orders
                }

                val orderClassifications = sortedConvs.associate { conv ->
                    conv.id to classifyConversationOrders(
                        conversation = conv,
                        orders = enrichedOrders,
                        currentUserId = currentUid
                    )
                }

                dispatchLocalNotificationsIfNeeded(
                    currentUserId = currentUid,
                    conversations = sortedConvs,
                    orders = enrichedOrders
                )

                _uiState.update { cur ->
                    cur.copy(
                        currentMode = user?.currentMode ?: cur.currentMode,
                        currentUserId = user?.id ?: cur.currentUserId,
                        currentUserName = user?.fullName?.takeIf { it.isNotBlank() }
                            ?: AppLocaleManager.getString(R.string.common_presuniv_student, "Mahasiswa PresUniv"),
                        currentUserPhotoUrl = user?.photoUrl?.takeIf { it.isNotBlank() } ?: cur.currentUserPhotoUrl,
                        conversations = sortedConvs,
                        conversationOrderClassifications = orderClassifications,
                        selectedConversation = cur.selectedConversation?.let { sel ->
                            sortedConvs.firstOrNull { it.id == sel.id } ?: sel
                        },
                        selectedOrderForDetail = cur.selectedOrderForDetail?.let { sel ->
                            enrichedOrders.firstOrNull { it.id == sel.id } ?: sel
                        }
                    )
                }
            }.collect {}
        }
    }

    private fun dispatchLocalNotificationsIfNeeded(
        currentUserId: String,
        conversations: List<Conversation>,
        orders: List<JastipOrder>,
    ) {
        val dispatcher = localNotificationDispatcher ?: return
        val prefs = currentNotificationPreferences
        val openConvId = _uiState.value.selectedConversation?.id

        conversations.forEach { conv ->
            val prevUnread = previousUnreadByConv.put(conv.id, conv.unreadCount)
            val isIncoming = currentUserId.isBlank() || conv.lastSenderId != currentUserId
            val isConversationClosed = openConvId != conv.id
            val isUnreadIncrease = prevUnread != null && conv.unreadCount > prevUnread
            val isBrandNewConvUnread = prevUnread == null &&
                conv.unreadCount > 0 &&
                conv.timestampEpoch > sessionStartedEpoch
            if (isIncoming && isConversationClosed && (isUnreadIncrease || isBrandNewConvUnread)) {
                val shouldNotify = NotificationCoordinationState.shouldShowChatNotification(
                    conversationId = conv.id,
                    timestampEpoch = conv.timestampEpoch,
                    fromFcm = false
                )
                if (shouldNotify) {
                    dispatcher.notifyNewChatMessage(
                        conversationId = conv.id,
                        senderName = conv.participantName,
                        messagePreview = conv.latestMessage,
                        preferences = prefs
                    )
                }
            }
        }

        if (orders.isNotEmpty()) {
            val hadOrdersBefore = hasSeenNonEmptyOrders
            orders.forEach { order ->
                val prevStatus = previousOrderStatusById.put(order.id, order.status)
                val statusChanged = prevStatus != null && prevStatus != order.status
                val isNewPendingForJastiper = hadOrdersBefore &&
                    prevStatus == null &&
                    order.status == OrderStatus.PENDING &&
                    currentUserId.isNotBlank() &&
                    order.jastiperId == currentUserId &&
                    order.buyerId != currentUserId
                if (statusChanged || isNewPendingForJastiper) {
                    dispatcher.notifyOrderStatusChanged(
                        orderId = order.id,
                        itemName = order.itemName,
                        statusDisplayName = order.status.localizedDisplayName(),
                        preferences = prefs
                    )
                }
            }
            hasSeenNonEmptyOrders = true
        }
    }

    companion object {
        internal fun isOrderActiveForFilter(order: JastipOrder): Boolean {
            return !order.status.isTerminal && !order.effectiveIsArchived
        }

        internal fun isOrderFinishedForFilter(order: JastipOrder): Boolean {
            return order.status.isTerminal || order.effectiveIsArchived
        }

        internal fun resolveOrdersForConversation(
            conversation: Conversation,
            orders: List<JastipOrder>,
            currentUserId: String,
        ): List<JastipOrder> {
            val convOtherId = conversation.participantId.takeIf { it.isNotBlank() }
                ?: conversation.participantIds.firstOrNull { currentUserId.isBlank() || it != currentUserId }
                .orEmpty()
            val convParticipantSet = buildSet {
                if (currentUserId.isNotBlank()) add(currentUserId)
                if (convOtherId.isNotBlank()) add(convOtherId)
                conversation.participantIds.filterTo(this) { it.isNotBlank() }
            }

            return orders.filter { order ->
                val matchesDirectOrderId = !conversation.relatedOrderId.isNullOrBlank() &&
                    order.id == conversation.relatedOrderId
                val matchesParticipants = when {
                    currentUserId.isNotBlank() && convOtherId.isNotBlank() ->
                        (order.buyerId == currentUserId && order.jastiperId == convOtherId) ||
                            (order.jastiperId == currentUserId && order.buyerId == convOtherId)
                    convParticipantSet.size >= 2 ->
                        order.buyerId.isNotBlank() &&
                            order.jastiperId.isNotBlank() &&
                            order.buyerId != order.jastiperId &&
                            convParticipantSet.contains(order.buyerId) &&
                            convParticipantSet.contains(order.jastiperId)
                    convOtherId.isNotBlank() ->
                        order.buyerId == convOtherId || order.jastiperId == convOtherId
                    else -> false
                }
                matchesDirectOrderId || matchesParticipants
            }
        }

        internal fun classifyConversationOrders(
            conversation: Conversation,
            orders: List<JastipOrder>,
            currentUserId: String,
        ): ConversationOrderClassification {
            val related = resolveOrdersForConversation(conversation, orders, currentUserId)
            if (related.isEmpty()) {
                return ConversationOrderClassification()
            }
            val activeCount = related.count { isOrderActiveForFilter(it) }
            val finishedCount = related.count { isOrderFinishedForFilter(it) }
            return ConversationOrderClassification(
                hasActiveOrder = activeCount > 0,
                hasFinishedOrder = finishedCount > 0,
                totalLinkedOrders = related.size,
                activeOrderCount = activeCount,
                finishedOrderCount = finishedCount
            )
        }
    }

    fun openConversation(conversation: Conversation) {
        NotificationCoordinationState.activeChatConversationId = conversation.id
        _uiState.update {
            it.copy(
                selectedConversation = conversation,
                messageText = ""
            )
        }
        dataRepository.markConversationAsRead(conversation.id)

        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            combine(
                dataRepository.getChatMessages(conversation.id),
                pendingImageMessagesFlow
            ) { cloudMsgs, pendingMap ->
                val pendingForConv = pendingMap[conversation.id].orEmpty()
                val cloudIds = cloudMsgs.flatMap { listOf(it.id, it.messageId) }
                    .filter { it.isNotBlank() }
                    .toSet()
                val unresolvedPending = pendingForConv.filter { pending ->
                    pending.messageId !in cloudIds && pending.id !in cloudIds
                }
                (cloudMsgs + unresolvedPending).sortedWith(
                    compareBy<ChatMessage> { it.createdAt }.thenBy { it.id }
                )
            }.collect { merged ->
                if (_uiState.value.selectedConversation?.id == conversation.id) {
                    _uiState.update { it.copy(currentMessages = merged) }
                }
            }
        }
    }

    fun openOrCreateConversation(
        participantId: String,
        participantName: String,
        orderContext: String = "",
        relatedOrderId: String? = null,
        otherUserPhotoUrl: String? = null
    ) {
        val resolvedName = participantName.ifBlank {
            AppLocaleManager.getString(R.string.common_presuniv_student, "Mahasiswa PresUniv")
        }
        val resolvedContext = orderContext.ifBlank {
            AppLocaleManager.getString(R.string.messages_default_context, "Jastip Chat")
        }
        viewModelScope.launch {
            try {
                val conv = dataRepository.getOrCreateConversation(
                    otherUserId = participantId,
                    otherUserName = resolvedName,
                    orderContext = resolvedContext,
                    relatedOrderId = relatedOrderId,
                    otherUserPhotoUrl = otherUserPhotoUrl
                )
                openConversation(conv)
            } catch (_: Exception) {
                // Handled gracefully
            }
        }
    }

    fun openConversationByParticipant(
        participantId: String,
        participantName: String = "",
        orderContext: String = "",
        relatedOrderId: String? = null,
        otherUserPhotoUrl: String? = null
    ) {
        val conv = _uiState.value.conversations.find { it.participantId == participantId }
        if (conv != null) {
            openConversation(conv)
        } else {
            openOrCreateConversation(participantId, participantName, orderContext, relatedOrderId, otherUserPhotoUrl)
        }
    }

    fun openConversationById(conversationId: String) {
        if (conversationId.isBlank()) return
        val existing = _uiState.value.conversations.firstOrNull { it.id == conversationId }
        if (existing != null) {
            openConversation(existing)
            return
        }
        viewModelScope.launch {
            val fetched = dataRepository.getConversationById(conversationId)
            if (fetched != null) {
                openConversation(fetched)
            }
        }
    }

    fun closeConversation() {
        NotificationCoordinationState.activeChatConversationId = null
        messagesJob?.cancel()
        messagesJob = null
        _uiState.update {
            it.copy(
                selectedConversation = null,
                currentMessages = emptyList(),
                messageText = ""
            )
        }
    }

    fun onMessageTextChanged(newText: String) {
        _uiState.update { it.copy(messageText = newText) }
    }

    fun sendMessage() {
        val convId = _uiState.value.selectedConversation?.id ?: return
        val text = _uiState.value.messageText
        if (text.isNotBlank()) {
            _uiState.update { it.copy(messageText = "") }
            viewModelScope.launch {
                val result = dataRepository.sendMessage(convId, text)
                if (result.isFailure) {
                    _uiState.update {
                        it.copy(
                            messageText = text,
                            feedbackMessage = result.exceptionOrNull()?.message
                                ?: AppLocaleManager.getString(R.string.messages_send_failed, "Gagal mengirim pesan.")
                        )
                    }
                }
            }
        }
    }

    fun sendChatImage(context: Context, uri: Uri, caption: String = _uiState.value.messageText) {
        val conv = _uiState.value.selectedConversation ?: return
        val convId = conv.id
        val createdAt = System.currentTimeMillis()
        val uidTag = _uiState.value.currentUserId.take(5).ifBlank { "usr" }
        val messageId = "img_${createdAt}_${uidTag}_${UUID.randomUUID().toString().take(6)}"
        val storagePath = "cloudinary://eus77ztk/jastipu/chat_$messageId"
        val cleanCaption = caption.trim()
        if (cleanCaption.isNotEmpty() && _uiState.value.messageText.trim() == cleanCaption) {
            _uiState.update { it.copy(messageText = "") }
        }

        val initialDraft = PendingImageDraft(
            conversationId = convId,
            messageId = messageId,
            sourceUri = uri,
            createdAt = createdAt,
            caption = cleanCaption
        )
        pendingImageDrafts[messageId] = initialDraft

        val timeNow = SimpleDateFormat("HH:mm", AppLocaleManager.currentFormattingLocale()).format(Date(createdAt))
        val initialBubble = ChatMessage(
            id = messageId,
            conversationId = convId,
            senderName = _uiState.value.currentUserName,
            text = cleanCaption,
            timestamp = timeNow,
            isFromMe = true,
            senderId = _uiState.value.currentUserId,
            receiverId = conv.participantId,
            timestampEpoch = createdAt,
            messageId = messageId,
            messageType = ChatMessage.TYPE_IMAGE,
            imageUrl = null,
            storagePath = storagePath,
            createdAt = createdAt,
            status = ChatMessage.STATUS_UPLOADING,
            localPreviewUri = uri.toString(),
            uploadProgress = 0.03f,
            errorMessage = null
        )
        upsertPendingMessage(convId, initialBubble)
        executeImageUpload(context.applicationContext ?: context, messageId)
    }

    fun retryFailedImageMessage(context: Context, messageId: String) {
        if (!pendingImageDrafts.containsKey(messageId) || activeImageUploadIds.contains(messageId)) return
        val draft = pendingImageDrafts[messageId] ?: return
        updatePendingMessage(draft.conversationId, messageId) { msg ->
            msg.copy(
                status = ChatMessage.STATUS_UPLOADING,
                uploadProgress = 0.05f,
                errorMessage = null
            )
        }
        executeImageUpload(context.applicationContext ?: context, messageId)
    }

    fun dismissFailedImageMessage(messageId: String) {
        val draft = pendingImageDrafts.remove(messageId)
        activeImageUploadIds.remove(messageId)
        if (draft != null) {
            draft.cacheFilePath?.let { path -> runCatching { File(path).delete() } }
            removePendingMessage(draft.conversationId, messageId)
        }
    }

    private fun executeImageUpload(appContext: Context, messageId: String) {
        if (!activeImageUploadIds.add(messageId)) return

        viewModelScope.launch {
            try {
                val currentDraft = pendingImageDrafts[messageId] ?: return@launch
                val bytes = currentDraft.preparedBytes ?: run {
                    val prepResult = AccountMediaUtils.prepareImageBytesForUpload(
                        context = appContext,
                        uri = currentDraft.sourceUri,
                        maxDimensionPx = AccountMediaUtils.CHAT_IMAGE_MAX_DIMENSION_PX,
                        maxOutputBytes = AccountMediaUtils.MAX_CHAT_IMAGE_COMPRESSED_BYTES
                    )
                    if (prepResult.isFailure) {
                        val err = prepResult.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.messages_image_invalid, "Gambar tidak valid.")
                        updatePendingMessage(currentDraft.conversationId, messageId) { msg ->
                            msg.copy(
                                status = ChatMessage.STATUS_FAILED,
                                uploadProgress = null,
                                errorMessage = err
                            )
                        }
                        _uiState.update { it.copy(feedbackMessage = err) }
                        return@launch
                    }

                    val compressed = prepResult.getOrThrow()
                    val cacheFile = writePendingCacheFile(appContext, messageId, compressed)
                    val previewUriStr = cacheFile?.let { Uri.fromFile(it).toString() }
                        ?: currentDraft.sourceUri.toString()

                    pendingImageDrafts[messageId] = currentDraft.copy(
                        preparedBytes = compressed,
                        cacheFilePath = cacheFile?.absolutePath
                    )
                    updatePendingMessage(currentDraft.conversationId, messageId) { msg ->
                        msg.copy(localPreviewUri = previewUriStr)
                    }
                    compressed
                }

                val uploadResult = dataRepository.sendImageMessage(
                    conversationId = currentDraft.conversationId,
                    messageId = messageId,
                    imageBytes = bytes,
                    caption = currentDraft.caption,
                    createdAt = currentDraft.createdAt,
                    onProgress = { progress ->
                        updatePendingMessage(currentDraft.conversationId, messageId) { msg ->
                            msg.copy(
                                status = ChatMessage.STATUS_UPLOADING,
                                uploadProgress = progress.coerceIn(0f, 1f)
                            )
                        }
                    }
                )

                if (uploadResult.isSuccess) {
                    val sentMsg = uploadResult.getOrThrow()
                    pendingImageDrafts.remove(messageId)?.cacheFilePath?.let { path ->
                        runCatching { File(path).delete() }
                    }
                    updatePendingMessage(currentDraft.conversationId, messageId) { msg ->
                        msg.copy(
                            status = ChatMessage.STATUS_SENT,
                            imageUrl = sentMsg.imageUrl,
                            storagePath = sentMsg.storagePath,
                            uploadProgress = null,
                            errorMessage = null
                        )
                    }
                } else {
                    val errMsg = uploadResult.exceptionOrNull()?.message
                        ?: AppLocaleManager.getString(
                            R.string.messages_image_upload_failed,
                            "Gagal mengunggah gambar ke Cloudinary."
                        )
                    updatePendingMessage(currentDraft.conversationId, messageId) { msg ->
                        msg.copy(
                            status = ChatMessage.STATUS_FAILED,
                            uploadProgress = null,
                            errorMessage = errMsg
                        )
                    }
                    _uiState.update { it.copy(feedbackMessage = errMsg) }
                }
            } finally {
                activeImageUploadIds.remove(messageId)
            }
        }
    }

    private suspend fun writePendingCacheFile(
        context: Context,
        messageId: String,
        bytes: ByteArray
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "pending_chat_uploads").apply { mkdirs() }
            val file = File(dir, "$messageId.jpg")
            file.writeBytes(bytes)
            file
        }.getOrNull()
    }

    private fun upsertPendingMessage(conversationId: String, message: ChatMessage) {
        pendingImageMessagesFlow.update { currentMap ->
            val currentList = currentMap[conversationId].orEmpty()
            val idx = currentList.indexOfFirst { it.messageId == message.messageId || it.id == message.id }
            val updatedList = if (idx >= 0) {
                currentList.toMutableList().apply { set(idx, message) }
            } else {
                currentList + message
            }
            currentMap + (conversationId to updatedList)
        }
    }

    private fun updatePendingMessage(
        conversationId: String,
        messageId: String,
        transform: (ChatMessage) -> ChatMessage
    ) {
        pendingImageMessagesFlow.update { currentMap ->
            val currentList = currentMap[conversationId] ?: return@update currentMap
            val updatedList = currentList.map { msg ->
                if (msg.messageId == messageId || msg.id == messageId) transform(msg) else msg
            }
            currentMap + (conversationId to updatedList)
        }
    }

    private fun removePendingMessage(conversationId: String, messageId: String) {
        pendingImageMessagesFlow.update { currentMap ->
            val currentList = currentMap[conversationId] ?: return@update currentMap
            val updatedList = currentList.filterNot { it.messageId == messageId || it.id == messageId }
            if (updatedList.isEmpty()) currentMap - conversationId
            else currentMap + (conversationId to updatedList)
        }
    }

    fun sendAttachment(type: String, title: String, subtitle: String) {
        val convId = _uiState.value.selectedConversation?.id ?: return
        viewModelScope.launch {
            dataRepository.sendMessage(
                conversationId = convId,
                text = AppLocaleManager.getString(
                    R.string.messages_attachment_sent_prefix,
                    "Lampiran terkirim: %1\$s",
                    title
                ),
                attachmentType = type,
                attachmentTitle = title,
                attachmentSubtitle = subtitle
            )
        }
    }

    fun openOrderContextDetail(orderId: String?) {
        if (orderId == null) return
        val order = dataRepository.getOrderById(orderId) ?: return
        _uiState.update { it.copy(selectedOrderForDetail = order) }
        val mode = _uiState.value.currentMode
        if (mode == UserMode.BUYER && order.jastiperId.isNotBlank()) {
            loadQrisForOrder(order)
        }
    }

    fun closeOrderContextDetail() {
        _uiState.update { it.copy(selectedOrderForDetail = null) }
    }

    fun loadQrisForOrder(order: JastipOrder) {
        if (order.jastiperId.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    qrisLoadingOrderId = order.id,
                    qrisErrorByOrderId = it.qrisErrorByOrderId - order.id
                )
            }
            val result = dataRepository.fetchAuthorizedJastiperQrisUrl(order.id, order.jastiperId)
            _uiState.update { state ->
                if (result.isSuccess) {
                    state.copy(
                        qrisLoadingOrderId = if (state.qrisLoadingOrderId == order.id) null else state.qrisLoadingOrderId,
                        orderQrisUrls = state.orderQrisUrls + (order.id to result.getOrNull()),
                        qrisErrorByOrderId = state.qrisErrorByOrderId - order.id
                    )
                } else {
                    state.copy(
                        qrisLoadingOrderId = if (state.qrisLoadingOrderId == order.id) null else state.qrisLoadingOrderId,
                        qrisErrorByOrderId = state.qrisErrorByOrderId + (
                            order.id to (
                                result.exceptionOrNull()?.message
                                    ?: AppLocaleManager.getString(R.string.vm_qris_load_failed, "Gagal memuat QRIS jastiper.")
                                )
                        )
                    )
                }
            }
        }
    }

    fun confirmJastiperHandover(orderId: String) {
        if (_uiState.value.confirmingOrderIds.contains(orderId)) return
        viewModelScope.launch {
            _uiState.update { it.copy(confirmingOrderIds = it.confirmingOrderIds + orderId) }
            try {
                val result = dataRepository.confirmJastiperHandover(orderId)
                _uiState.update { cur ->
                    cur.copy(
                        feedbackMessage = if (result.isSuccess) {
                            AppLocaleManager.getString(
                                R.string.vm_handover_confirmed_short,
                                "Penyerahan barang #%1\$s dikonfirmasi.",
                                orderId
                            )
                        } else {
                            result.exceptionOrNull()?.message ?: AppLocaleManager.getString(
                                R.string.vm_handover_failed,
                                "Gagal mengonfirmasi penyerahan barang."
                            )
                        }
                    )
                }
            } finally {
                _uiState.update { it.copy(confirmingOrderIds = it.confirmingOrderIds - orderId) }
            }
        }
    }

    fun confirmBuyerOrderReceived(orderId: String) {
        if (_uiState.value.confirmingOrderIds.contains(orderId)) return
        viewModelScope.launch {
            _uiState.update { it.copy(confirmingOrderIds = it.confirmingOrderIds + orderId) }
            try {
                val result = dataRepository.confirmBuyerOrderReceived(orderId)
                _uiState.update { cur ->
                    cur.copy(
                        selectedOrderForDetail = if (result.isSuccess && cur.selectedOrderForDetail?.id == orderId) null else cur.selectedOrderForDetail,
                        feedbackMessage = if (result.isSuccess) {
                            AppLocaleManager.getString(
                                R.string.vm_receipt_confirmed_short,
                                "Barang #%1\$s dikonfirmasi diterima & diarsipkan.",
                                orderId
                            )
                        } else {
                            result.exceptionOrNull()?.message ?: AppLocaleManager.getString(
                                R.string.vm_receipt_failed,
                                "Gagal mengonfirmasi penerimaan barang."
                            )
                        }
                    )
                }
            } finally {
                _uiState.update { it.copy(confirmingOrderIds = it.confirmingOrderIds - orderId) }
            }
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        if (newStatus == OrderStatus.COMPLETED) {
            confirmJastiperHandover(orderId)
            return
        }
        dataRepository.updateOrderStatus(orderId, newStatus)
    }

    fun cancelOrder(orderId: String) {
        dataRepository.updateOrderStatus(orderId, OrderStatus.CANCELLED)
    }

    fun clearFeedbackMessage() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
