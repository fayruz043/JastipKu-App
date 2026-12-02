package com.jastipresu.viewmodel

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.remote.DeliveryRouteEngine
import com.jastipresu.data.remote.OsrmDeliveryRouteEngine
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.domain.route.DeliveryRoutePlanner
import com.jastipresu.domain.route.RouteCoordinate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OrderSectionTab(val label: String, @StringRes val labelRes: Int) {
    AKTIF("Aktif", R.string.orders_tab_active_count),
    RIWAYAT("Riwayat Pesanan", R.string.orders_tab_history_count)
}

enum class JastiperHistoryFilter(val displayName: String, @StringRes val labelRes: Int) {
    ALL("Semua", R.string.orders_history_filter_all),
    COMPLETED("Selesai", R.string.orders_history_filter_completed),
    CANCELLED("Dibatalkan / Ditolak", R.string.orders_history_filter_cancelled);

    fun matches(order: JastipOrder): Boolean = when (this) {
        ALL -> order.handoverConfirmedByJastiper || order.effectiveIsArchived || order.status.isTerminal
        COMPLETED -> order.status == OrderStatus.COMPLETED
        CANCELLED -> order.status == OrderStatus.CANCELLED || order.status == OrderStatus.REJECTED
    }
}

enum class BuyerOrderFilter(val displayName: String, @StringRes val labelRes: Int) {
    ALL("Semua", R.string.orders_filter_all),
    PENDING("Menunggu Konfirmasi", R.string.orders_filter_pending),
    ACCEPTED("Diproses", R.string.orders_filter_accepted),
    SHOPPING("Sedang Dibelikan", R.string.orders_filter_shopping),
    READY("Dalam Perjalanan", R.string.orders_filter_ready),
    COMPLETED("Selesai", R.string.orders_filter_completed),
    CANCELLED("Dibatalkan", R.string.orders_filter_cancelled);

    fun matches(status: OrderStatus): Boolean {
        return when (this) {
            ALL -> true
            PENDING -> status == OrderStatus.PENDING
            ACCEPTED -> status == OrderStatus.ACCEPTED
            SHOPPING -> status == OrderStatus.SHOPPING
            READY -> status == OrderStatus.READY
            COMPLETED -> status == OrderStatus.COMPLETED
            CANCELLED -> status == OrderStatus.CANCELLED || status == OrderStatus.REJECTED
        }
    }
}

@Immutable
data class JastiperTripOrderGroup(
    val tripId: String,
    val destinationName: String,
    val orders: List<JastipOrder>,
    val totalOrders: Int,
    val totalItems: Int,
    val pendingCount: Int,
    val acceptedCount: Int,
    val shoppingCount: Int,
    val readyCount: Int,
    val completedCount: Int,
    val needsAttentionCount: Int,
    val isExpanded: Boolean = true
)

@Immutable
data class OrdersUiState(
    val currentUser: User? = null,
    val currentMode: UserMode = UserMode.BUYER,
    val selectedSectionTab: OrderSectionTab = OrderSectionTab.AKTIF,
    val selectedBuyerFilter: BuyerOrderFilter = BuyerOrderFilter.ALL,
    val selectedJastiperHistoryFilter: JastiperHistoryFilter = JastiperHistoryFilter.ALL,
    val searchQuery: String = "",
    val allOrders: List<JastipOrder> = emptyList(),
    val buyerOrders: List<JastipOrder> = emptyList(),
    val activeBuyerOrders: List<JastipOrder> = emptyList(),
    val archivedBuyerOrders: List<JastipOrder> = emptyList(),
    val jastiperTripGroups: List<JastiperTripOrderGroup> = emptyList(),
    val activeJastiperTripGroups: List<JastiperTripOrderGroup> = emptyList(),
    val archivedJastiperOrders: List<JastipOrder> = emptyList(),
    val activeBuyerCount: Int = 0,
    val archivedBuyerCount: Int = 0,
    val activeJastiperCount: Int = 0,
    val archivedJastiperCount: Int = 0,
    val selectedOrderForDetail: JastipOrder? = null,
    val orderForPriceDialog: JastipOrder? = null,
    val orderPendingJastiperHandover: JastipOrder? = null,
    val orderPendingBuyerReceipt: JastipOrder? = null,
    val confirmingOrderIds: Set<String> = emptySet(),
    val orderQrisUrls: Map<String, String?> = emptyMap(),
    val qrisLoadingOrderId: String? = null,
    val qrisErrorByOrderId: Map<String, String?> = emptyMap(),
    val expandedTripIds: Set<String> = emptySet(),
    val deliveryRouteState: DeliveryRouteUiState? = null,
    val isLoading: Boolean = false,
    val feedbackMessage: String? = null
)

class OrdersViewModel(
    private val userRepository: UserRepository,
    private val dataRepository: JastipDataRepository,
    private val routeEngine: DeliveryRouteEngine = OsrmDeliveryRouteEngine()
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrdersUiState())
    val uiState: StateFlow<OrdersUiState> = _uiState.asStateFlow()
    private var routeCalculationJob: Job? = null

    private val expandedTripIdsFlow = MutableStateFlow<Set<String>?>(null)
    private val selectedFilterFlow = MutableStateFlow(BuyerOrderFilter.ALL)
    private val selectedSectionTabFlow = MutableStateFlow(OrderSectionTab.AKTIF)
    private val selectedJastiperHistoryFilterFlow = MutableStateFlow(JastiperHistoryFilter.ALL)
    private val searchQueryFlow = MutableStateFlow("")

    private data class FilterTuple(
        val buyerFilter: BuyerOrderFilter,
        val sectionTab: OrderSectionTab,
        val historyFilter: JastiperHistoryFilter,
        val searchQuery: String,
        val expandedIds: Set<String>?
    )

    @Volatile
    private var trackedPhotoUid: String? = null
    @Volatile
    private var hasSeenNonNullPhoto: Boolean = false

    private fun overlayOrderPhoto(
        order: JastipOrder,
        currentUid: String,
        userPhotoUrl: String?,
        shouldOverlay: Boolean
    ): JastipOrder {
        if (!shouldOverlay || currentUid.isBlank()) return order
        val updatedBuyer = if (order.buyerId == currentUid) userPhotoUrl else order.buyerPhotoUrl
        val updatedJastiper = if (order.jastiperId == currentUid) userPhotoUrl else order.jastiperPhotoUrl
        return if (updatedBuyer == order.buyerPhotoUrl && updatedJastiper == order.jastiperPhotoUrl) order
        else order.copy(buyerPhotoUrl = updatedBuyer, jastiperPhotoUrl = updatedJastiper)
    }

    init {
        val filterStateFlow = combine(
            selectedFilterFlow,
            selectedSectionTabFlow,
            selectedJastiperHistoryFilterFlow,
            searchQueryFlow,
            expandedTripIdsFlow
        ) { buyerFilter, sectionTab, historyFilter, query, expandedIds ->
            FilterTuple(buyerFilter, sectionTab, historyFilter, query, expandedIds)
        }

        viewModelScope.launch {
            combine(
                userRepository.getCurrentUser(),
                dataRepository.getAllOrders(),
                filterStateFlow
            ) { user, rawOrders, filters ->
                val currentMode = user?.currentMode ?: UserMode.BUYER
                val currentUserId = user?.id ?: ""
                val userPhotoUrl = user?.photoUrl?.takeIf { it.isNotBlank() }
                if (currentUserId.isNotBlank()) {
                    if (trackedPhotoUid != currentUserId) {
                        trackedPhotoUid = currentUserId
                        hasSeenNonNullPhoto = userPhotoUrl != null
                    } else if (userPhotoUrl != null) {
                        hasSeenNonNullPhoto = true
                    }
                }
                val shouldOverlay = currentUserId.isNotBlank() && (userPhotoUrl != null || hasSeenNonNullPhoto)
                val orders = if (shouldOverlay) {
                    rawOrders.map { overlayOrderPhoto(it, currentUserId, userPhotoUrl, true) }
                } else {
                    rawOrders
                }
                val filter = filters.buyerFilter
                val sectionTab = filters.sectionTab
                val historyFilter = filters.historyFilter
                val query = filters.searchQuery.trim()
                val manualExpanded = filters.expandedIds

                // 1. Single-pass filter & partition for BUYER mode and JASTIPER mode
                val buyerOrdersRaw = ArrayList<JastipOrder>(orders.size)
                val activeBuyerRaw = ArrayList<JastipOrder>(orders.size)
                val archivedBuyerRaw = ArrayList<JastipOrder>(orders.size)
                val filteredBuyerAll = ArrayList<JastipOrder>(orders.size)
                val filteredActiveBuyer = ArrayList<JastipOrder>(orders.size)
                val filteredArchivedBuyer = ArrayList<JastipOrder>(orders.size)

                val jastiperOrdersRaw = ArrayList<JastipOrder>(orders.size)
                val activeJastiperMatchingQuery = ArrayList<JastipOrder>(orders.size)
                val jastiperAllMatchingQuery = ArrayList<JastipOrder>(orders.size)
                val filteredArchivedJastiper = ArrayList<JastipOrder>(orders.size)
                val allTripIds = HashSet<String>()
                var activeJastiperCount = 0
                var archivedJastiperCount = 0

                for (order in orders) {
                    val matchesQuery = matchesSearchQuery(order, query)
                    if (currentUserId.isBlank() || order.buyerId == currentUserId) {
                        buyerOrdersRaw.add(order)
                        val buyerArchived = isBuyerArchived(order)
                        if (buyerArchived) archivedBuyerRaw.add(order) else activeBuyerRaw.add(order)

                        if (filter.matches(order.status) && matchesQuery) {
                            filteredBuyerAll.add(order)
                            if (buyerArchived) filteredArchivedBuyer.add(order)
                            else filteredActiveBuyer.add(order)
                        }
                    }

                    if (currentUserId.isBlank() || order.jastiperId == currentUserId) {
                        jastiperOrdersRaw.add(order)
                        allTripIds.add(order.tripId.ifBlank { "trip_unassigned_${order.destinationName}" })
                        val jastiperHistory = isJastiperHistory(order)
                        if (jastiperHistory) {
                            archivedJastiperCount++
                            if (historyFilter.matches(order) && matchesQuery) {
                                filteredArchivedJastiper.add(order)
                            }
                        } else {
                            activeJastiperCount++
                            if (matchesQuery) {
                                activeJastiperMatchingQuery.add(order)
                            }
                        }
                        if (matchesQuery) {
                            jastiperAllMatchingQuery.add(order)
                        }
                    }
                }
                if (filteredArchivedBuyer.size > 1) {
                    filteredArchivedBuyer.sortByDescending { it.id }
                }
                if (filteredArchivedJastiper.size > 1) {
                    filteredArchivedJastiper.sortByDescending { it.id }
                }
                val effectiveExpanded = manualExpanded ?: allTripIds

                val allTripGroups = buildTripGroups(
                    ordersList = jastiperAllMatchingQuery,
                    expandedIds = effectiveExpanded
                )
                val activeTripGroups = buildTripGroups(
                    ordersList = activeJastiperMatchingQuery,
                    expandedIds = effectiveExpanded
                )

                var shouldAutoComputeRoute = false
                var openTripIdForRoute = ""
                _uiState.update { current ->
                    val existingRoute = current.deliveryRouteState
                    val refreshedRoute = if (existingRoute != null) {
                        if (currentMode != UserMode.JASTIPER || currentUserId.isBlank()) {
                            null
                        } else {
                            val partition = DeliveryRoutePlanner.partitionTripDeliveryOrders(
                                orders = orders,
                                selectedTripId = existingRoute.tripId,
                                currentUserId = currentUserId,
                                currentUserMode = currentMode
                            )
                            val prevIds = existingRoute.confirmedStops.map { it.orderId }.toSet()
                            val newIds = partition.confirmedStops.map { it.orderId }.toSet()
                            val adjustedManualIds = existingRoute.manualOrderIds
                                ?.filter { id -> newIds.contains(id) }
                                ?.takeIf { it.size == newIds.size && newIds.isNotEmpty() }
                            val orderedStopsForDisplay = if (adjustedManualIds != null) {
                                val byId = partition.confirmedStops.associateBy { it.orderId }
                                adjustedManualIds.mapNotNull { byId[it] }
                            } else {
                                partition.confirmedStops
                            }
                            if (prevIds != newIds && existingRoute.startCoordinate != null) {
                                shouldAutoComputeRoute = true
                                openTripIdForRoute = existingRoute.tripId
                            }
                            existingRoute.copy(
                                destinationName = partition.destinationName.ifBlank { existingRoute.destinationName },
                                isAuthorized = partition.isAuthorized,
                                denialReason = partition.denialReason,
                                confirmedStops = orderedStopsForDisplay,
                                unconfirmedStops = partition.unconfirmedStops,
                                nonReadyActiveCount = partition.nonReadyActiveCount,
                                otherTripSkippedCount = partition.otherTripSkippedCount,
                                manualOrderIds = adjustedManualIds,
                                computedRoute = if (partition.confirmedStops.isEmpty()) null else existingRoute.computedRoute
                            )
                        }
                    } else null

                    current.copy(
                        currentUser = user,
                        currentMode = currentMode,
                        selectedSectionTab = sectionTab,
                        selectedBuyerFilter = filter,
                        selectedJastiperHistoryFilter = historyFilter,
                        searchQuery = filters.searchQuery,
                        allOrders = orders,
                        buyerOrders = filteredBuyerAll,
                        activeBuyerOrders = filteredActiveBuyer,
                        archivedBuyerOrders = filteredArchivedBuyer,
                        jastiperTripGroups = allTripGroups,
                        activeJastiperTripGroups = activeTripGroups,
                        archivedJastiperOrders = filteredArchivedJastiper,
                        activeBuyerCount = activeBuyerRaw.size,
                        archivedBuyerCount = archivedBuyerRaw.size,
                        activeJastiperCount = activeJastiperCount,
                        archivedJastiperCount = archivedJastiperCount,
                        expandedTripIds = effectiveExpanded,
                        deliveryRouteState = refreshedRoute,
                        selectedOrderForDetail = current.selectedOrderForDetail?.let { sel ->
                            val updated = orders.firstOrNull { it.id == sel.id } ?: sel
                            overlayOrderPhoto(updated, currentUserId, userPhotoUrl, shouldOverlay)
                        }
                    )
                }
                if (shouldAutoComputeRoute && openTripIdForRoute.isNotBlank()) {
                    launchRouteCalculation(forceRefresh = false)
                }
            }.collect {}
        }
    }

    private fun isBuyerArchived(order: JastipOrder): Boolean {
        return order.effectiveIsArchived ||
            order.status == OrderStatus.CANCELLED ||
            order.status == OrderStatus.REJECTED
    }

    private fun isJastiperHistory(order: JastipOrder): Boolean {
        return order.handoverConfirmedByJastiper ||
            order.effectiveIsArchived ||
            order.status.isTerminal
    }

    private fun matchesSearchQuery(order: JastipOrder, query: String): Boolean {
        if (query.isBlank()) return true
        return order.itemName.contains(query, ignoreCase = true) ||
            order.destinationName.contains(query, ignoreCase = true) ||
            order.jastiperName.contains(query, ignoreCase = true) ||
            order.buyerName.contains(query, ignoreCase = true) ||
            order.id.contains(query, ignoreCase = true)
    }

    private fun buildTripGroups(
        ordersList: List<JastipOrder>,
        expandedIds: Set<String>
    ): List<JastiperTripOrderGroup> {
        val groupedByTrip = ordersList.groupBy { ord ->
            ord.tripId.ifBlank { "trip_unassigned_${ord.destinationName}" }
        }
        val defaultDest = AppLocaleManager.getString(R.string.orders_trip_default_dest, "Destinasi Trip")
        return groupedByTrip.map { (tripId, tripOrders) ->
            val destName = tripOrders.firstOrNull()?.destinationName?.ifBlank { defaultDest } ?: defaultDest
            val sortedOrders = tripOrders.sortedWith(
                compareBy<JastipOrder> { it.status.isTerminal }
                    .thenBy { it.status != OrderStatus.PENDING }
                    .thenByDescending { it.id }
            )

            val totalOrders = tripOrders.size
            val totalItems = tripOrders.sumOf { it.quantity }
            val pendingCount = tripOrders.count { it.status == OrderStatus.PENDING }
            val acceptedCount = tripOrders.count { it.status == OrderStatus.ACCEPTED }
            val shoppingCount = tripOrders.count { it.status == OrderStatus.SHOPPING }
            val readyCount = tripOrders.count { it.status == OrderStatus.READY }
            val completedCount = tripOrders.count { it.status == OrderStatus.COMPLETED }
            val needsAttentionCount = tripOrders.count {
                it.status == OrderStatus.PENDING ||
                    (!it.isPriceConfirmedByJastiper && it.status == OrderStatus.SHOPPING)
            }

            JastiperTripOrderGroup(
                tripId = tripId,
                destinationName = destName,
                orders = sortedOrders,
                totalOrders = totalOrders,
                totalItems = totalItems,
                pendingCount = pendingCount,
                acceptedCount = acceptedCount,
                shoppingCount = shoppingCount,
                readyCount = readyCount,
                completedCount = completedCount,
                needsAttentionCount = needsAttentionCount,
                isExpanded = expandedIds.contains(tripId)
            )
        }.sortedWith(
            compareByDescending<JastiperTripOrderGroup> { it.needsAttentionCount > 0 }
                .thenByDescending { it.pendingCount + it.shoppingCount + it.readyCount }
                .thenBy { it.destinationName }
        )
    }

    fun onSectionTabSelected(tab: OrderSectionTab) {
        selectedSectionTabFlow.value = tab
    }

    fun onSearchQueryChanged(query: String) {
        searchQueryFlow.value = query
    }

    fun onBuyerFilterSelected(filter: BuyerOrderFilter) {
        selectedFilterFlow.value = filter
    }

    fun onJastiperHistoryFilterSelected(filter: JastiperHistoryFilter) {
        selectedJastiperHistoryFilterFlow.value = filter
    }

    fun toggleTripGroupExpansion(tripId: String) {
        val currentSet = _uiState.value.expandedTripIds
        val newSet = if (currentSet.contains(tripId)) {
            currentSet - tripId
        } else {
            currentSet + tripId
        }
        expandedTripIdsFlow.value = newSet
    }

    fun selectOrderForDetail(order: JastipOrder?) {
        _uiState.update { it.copy(selectedOrderForDetail = order) }
        if (order != null && _uiState.value.currentMode == UserMode.BUYER && order.jastiperId.isNotBlank()) {
            loadQrisForOrder(order)
        }
    }

    fun loadQrisForOrder(order: JastipOrder) {
        if (order.jastiperId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    qrisLoadingOrderId = order.id,
                    qrisErrorByOrderId = state.qrisErrorByOrderId - order.id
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

    fun openPriceUpdateDialog(order: JastipOrder) {
        _uiState.update { it.copy(orderForPriceDialog = order) }
    }

    fun dismissPriceUpdateDialog() {
        _uiState.update { it.copy(orderForPriceDialog = null) }
    }

    fun confirmOrderPrice(
        orderId: String,
        actualPriceText: String,
        productSubtotalText: String,
        totalPriceText: String
    ) {
        dataRepository.updateOrderPrice(
            orderId = orderId,
            actualProductPrice = actualPriceText,
            productSubtotal = productSubtotalText,
            totalPrice = totalPriceText
        )
        _uiState.update {
            it.copy(
                orderForPriceDialog = null,
                feedbackMessage = AppLocaleManager.getString(
                    R.string.vm_order_price_confirmed,
                    "Harga dan struk pesanan #%1\$s berhasil dikonfirmasi!",
                    orderId
                )
            )
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        val currentOrder = dataRepository.getOrderById(orderId)
        if (currentOrder?.status?.isTerminal == true) {
            _uiState.update {
                it.copy(
                    feedbackMessage = AppLocaleManager.getString(
                        R.string.vm_order_terminal_locked,
                        "Pesanan #%1\$s sudah berada di status akhir dan tidak dapat diubah.",
                        orderId
                    )
                )
            }
            return
        }
        if (newStatus == OrderStatus.COMPLETED) {
            if (currentOrder != null) {
                requestJastiperHandover(currentOrder)
            } else {
                confirmJastiperHandover(orderId)
            }
            return
        }
        dataRepository.updateOrderStatus(orderId, newStatus)
        _uiState.update {
            it.copy(
                feedbackMessage = AppLocaleManager.getString(
                    R.string.vm_order_status_updated,
                    "Status pesanan #%1\$s diubah menjadi %2\$s",
                    orderId,
                    newStatus.localizedDisplayName()
                )
            )
        }
    }

    // --- Handover & Automatic Archiving Flows ---

    fun requestJastiperHandover(order: JastipOrder) {
        val state = _uiState.value
        if (state.confirmingOrderIds.contains(order.id)) return
        if (order.status != OrderStatus.READY || order.handoverConfirmedByJastiper) {
            _uiState.update {
                it.copy(
                    feedbackMessage = AppLocaleManager.getString(
                        R.string.vm_handover_requires_ready,
                        "Penyerahan hanya dapat dikonfirmasi saat status Ready for Drop-off."
                    )
                )
            }
            return
        }
        _uiState.update { it.copy(orderPendingJastiperHandover = order) }
    }

    fun dismissJastiperHandoverDialog() {
        _uiState.update { it.copy(orderPendingJastiperHandover = null) }
    }

    fun confirmJastiperHandover(orderId: String) {
        val state = _uiState.value
        if (state.confirmingOrderIds.contains(orderId)) return
        val existing = dataRepository.getOrderById(orderId)
        if (existing != null && (existing.status != OrderStatus.READY || existing.handoverConfirmedByJastiper)) {
            _uiState.update {
                it.copy(
                    orderPendingJastiperHandover = null,
                    feedbackMessage = AppLocaleManager.getString(
                        R.string.vm_handover_invalid_or_done,
                        "Penyerahan barang #%1\$s sudah pernah dikonfirmasi atau status tidak valid.",
                        orderId
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    confirmingOrderIds = it.confirmingOrderIds + orderId,
                    orderPendingJastiperHandover = null
                )
            }
            try {
                val result = dataRepository.confirmJastiperHandover(orderId)
                _uiState.update { cur ->
                    if (result.isSuccess) {
                        cur.copy(
                            feedbackMessage = AppLocaleManager.getString(
                                R.string.vm_handover_confirmed_archived,
                                "Penyerahan barang #%1\$s dikonfirmasi. Pesanan dipindahkan ke Riwayat Pesanan.",
                                orderId
                            )
                        )
                    } else {
                        cur.copy(
                            feedbackMessage = result.exceptionOrNull()?.message
                                ?: AppLocaleManager.getString(
                                    R.string.vm_handover_failed,
                                    "Gagal mengonfirmasi penyerahan barang."
                                )
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(confirmingOrderIds = it.confirmingOrderIds - orderId) }
            }
        }
    }

    fun requestBuyerReceiptConfirmation(order: JastipOrder) {
        val state = _uiState.value
        if (state.confirmingOrderIds.contains(order.id)) return
        if (order.status != OrderStatus.COMPLETED || order.effectiveIsArchived) {
            _uiState.update {
                it.copy(
                    feedbackMessage = AppLocaleManager.getString(
                        R.string.vm_receipt_already_or_not_handed,
                        "Konfirmasi penerimaan sudah dilakukan atau pesanan belum diserahkan."
                    )
                )
            }
            return
        }
        _uiState.update { it.copy(orderPendingBuyerReceipt = order) }
    }

    fun dismissBuyerReceiptDialog() {
        _uiState.update { it.copy(orderPendingBuyerReceipt = null) }
    }

    fun confirmBuyerOrderReceived(orderId: String) {
        val state = _uiState.value
        if (state.confirmingOrderIds.contains(orderId)) return
        val existing = dataRepository.getOrderById(orderId)
        if (existing != null && (existing.status != OrderStatus.COMPLETED || existing.effectiveIsArchived)) {
            _uiState.update {
                it.copy(
                    orderPendingBuyerReceipt = null,
                    feedbackMessage = AppLocaleManager.getString(
                        R.string.vm_receipt_already_done,
                        "Pesanan #%1\$s sudah dikonfirmasi diterima sebelumnya.",
                        orderId
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    confirmingOrderIds = it.confirmingOrderIds + orderId,
                    orderPendingBuyerReceipt = null
                )
            }
            try {
                val result = dataRepository.confirmBuyerOrderReceived(orderId)
                _uiState.update { cur ->
                    if (result.isSuccess) {
                        cur.copy(
                            selectedOrderForDetail = if (cur.selectedOrderForDetail?.id == orderId) null else cur.selectedOrderForDetail,
                            feedbackMessage = AppLocaleManager.getString(
                                R.string.vm_receipt_confirmed_archived,
                                "Barang #%1\$s dikonfirmasi diterima dan diarsipkan ke Riwayat Pesanan.",
                                orderId
                            )
                        )
                    } else {
                        cur.copy(
                            feedbackMessage = result.exceptionOrNull()?.message
                                ?: AppLocaleManager.getString(
                                    R.string.vm_receipt_failed,
                                    "Gagal mengonfirmasi penerimaan barang."
                                )
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(confirmingOrderIds = it.confirmingOrderIds - orderId) }
            }
        }
    }

    fun cancelOrder(orderId: String) {
        val existing = dataRepository.getOrderById(orderId)
        if (existing != null && existing.status != OrderStatus.PENDING) {
            _uiState.update {
                it.copy(
                    feedbackMessage = AppLocaleManager.getString(
                        R.string.vm_cancel_requires_pending,
                        "Pesanan #%1\$s hanya dapat dibatalkan saat status Pending.",
                        orderId
                    )
                )
            }
            return
        }
        dataRepository.updateOrderStatus(orderId, OrderStatus.CANCELLED)
        _uiState.update {
            it.copy(
                selectedOrderForDetail = null,
                feedbackMessage = AppLocaleManager.getString(
                    R.string.vm_cancel_success,
                    "Pesanan #%1\$s berhasil dibatalkan dan dipindahkan ke Riwayat Pesanan.",
                    orderId
                )
            )
        }
    }

    fun clearFeedbackMessage() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun showFeedbackMessage(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun openChatWithUser(
        otherUserId: String,
        otherUserName: String,
        orderContext: String,
        relatedOrderId: String,
        otherUserPhotoUrl: String? = null,
        onNavigateToMessages: (conversationId: String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val conv = dataRepository.getOrCreateConversation(
                    otherUserId = otherUserId,
                    otherUserName = otherUserName,
                    orderContext = orderContext,
                    relatedOrderId = relatedOrderId,
                    otherUserPhotoUrl = otherUserPhotoUrl
                )
                onNavigateToMessages(conv.id)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        feedbackMessage = AppLocaleManager.getString(
                            R.string.vm_open_chat_failed,
                            "Gagal membuka pesan: %1\$s",
                            e.message ?: ""
                        )
                    )
                }
            }
        }
    }

    // --- Phase 4.17B Smart Delivery Route Optimization (Jastiper Only) ---

    fun openDeliveryRouteForTrip(
        tripId: String,
        fallbackDestinationName: String = "",
        initialStartCoordinate: RouteCoordinate? = null,
        initialAccuracyMeters: Double? = null,
    ) {
        val current = _uiState.value
        val uid = current.currentUser?.id.orEmpty()
        val partition = DeliveryRoutePlanner.partitionTripDeliveryOrders(
            orders = current.allOrders,
            selectedTripId = tripId,
            currentUserId = uid,
            currentUserMode = current.currentMode
        )

        val validStart = initialStartCoordinate?.takeIf { it.isValid() }
        routeCalculationJob?.cancel()

        _uiState.update { state ->
            state.copy(
                deliveryRouteState = DeliveryRouteUiState(
                    tripId = tripId,
                    destinationName = partition.destinationName.ifBlank { fallbackDestinationName },
                    isAuthorized = partition.isAuthorized,
                    denialReason = partition.denialReason,
                    startCoordinate = validStart,
                    startAccuracyMeters = initialAccuracyMeters,
                    isAcquiringGps = partition.isAuthorized && validStart == null,
                    confirmedStops = partition.confirmedStops,
                    unconfirmedStops = partition.unconfirmedStops,
                    nonReadyActiveCount = partition.nonReadyActiveCount,
                    otherTripSkippedCount = partition.otherTripSkippedCount,
                    computedRoute = null,
                    manualOrderIds = null,
                )
            )
        }

        if (partition.isAuthorized && validStart != null && partition.confirmedStops.isNotEmpty()) {
            launchRouteCalculation(forceRefresh = false)
        }
    }

    fun closeDeliveryRouteSheet() {
        routeCalculationJob?.cancel()
        _uiState.update { it.copy(deliveryRouteState = null) }
    }

    fun onJastiperRouteGpsAcquiring(isAcquiring: Boolean, statusNote: String? = null) {
        _uiState.update { state ->
            val route = state.deliveryRouteState ?: return@update state
            state.copy(
                deliveryRouteState = route.copy(
                    isAcquiringGps = isAcquiring,
                    gpsStatusNote = statusNote
                )
            )
        }
    }

    fun onJastiperGpsAcquired(
        coordinate: RouteCoordinate,
        accuracyMeters: Double? = null,
        forceRecalculate: Boolean = false,
    ) {
        if (!coordinate.isValid()) return
        val current = _uiState.value
        if (current.currentMode != UserMode.JASTIPER) return
        val existingRoute = current.deliveryRouteState ?: return
        if (!existingRoute.isAuthorized) return

        val shouldCalculate = forceRecalculate || existingRoute.computedRoute == null || existingRoute.startCoordinate == null
        _uiState.update { state ->
            val route = state.deliveryRouteState ?: return@update state
            state.copy(
                deliveryRouteState = route.copy(
                    startCoordinate = coordinate,
                    startAccuracyMeters = accuracyMeters,
                    isAcquiringGps = false,
                    gpsStatusNote = null,
                    manualOrderIds = if (forceRecalculate) null else route.manualOrderIds
                )
            )
        }
        if (shouldCalculate && existingRoute.confirmedStops.isNotEmpty()) {
            launchRouteCalculation(forceRefresh = forceRecalculate)
        }
    }

    fun recalculateDeliveryRoute(
        updatedStartCoordinate: RouteCoordinate? = null,
        updatedAccuracyMeters: Double? = null,
    ) {
        val current = _uiState.value
        val existingRoute = current.deliveryRouteState ?: return
        if (!existingRoute.isAuthorized || current.currentMode != UserMode.JASTIPER) return

        val uid = current.currentUser?.id.orEmpty()
        val partition = DeliveryRoutePlanner.partitionTripDeliveryOrders(
            orders = current.allOrders,
            selectedTripId = existingRoute.tripId,
            currentUserId = uid,
            currentUserMode = current.currentMode
        )

        val effectiveStart = updatedStartCoordinate?.takeIf { it.isValid() } ?: existingRoute.startCoordinate
        _uiState.update { state ->
            val route = state.deliveryRouteState ?: return@update state
            state.copy(
                deliveryRouteState = route.copy(
                    destinationName = partition.destinationName.ifBlank { route.destinationName },
                    isAuthorized = partition.isAuthorized,
                    denialReason = partition.denialReason,
                    startCoordinate = effectiveStart,
                    startAccuracyMeters = if (updatedStartCoordinate != null) updatedAccuracyMeters else route.startAccuracyMeters,
                    confirmedStops = partition.confirmedStops,
                    unconfirmedStops = partition.unconfirmedStops,
                    nonReadyActiveCount = partition.nonReadyActiveCount,
                    otherTripSkippedCount = partition.otherTripSkippedCount,
                    manualOrderIds = null,
                )
            )
        }
        if (partition.isAuthorized && effectiveStart != null && partition.confirmedStops.isNotEmpty()) {
            launchRouteCalculation(forceRefresh = true)
        }
    }

    fun moveDeliveryStop(orderId: String, direction: Int) {
        if (direction == 0) return
        val current = _uiState.value
        val route = current.deliveryRouteState ?: return
        if (!route.isAuthorized || current.currentMode != UserMode.JASTIPER) return

        val activeStops = route.computedRoute?.orderedStops ?: route.confirmedStops
        val idx = activeStops.indexOfFirst { it.orderId == orderId }
        if (idx == -1) return
        val targetIdx = idx + direction
        if (targetIdx !in activeStops.indices) return

        val reordered = activeStops.toMutableList()
        val moved = reordered.removeAt(idx)
        reordered.add(targetIdx, moved)
        val manualIds = reordered.map { it.orderId }

        _uiState.update { state ->
            val curRoute = state.deliveryRouteState ?: return@update state
            state.copy(
                deliveryRouteState = curRoute.copy(
                    confirmedStops = reordered,
                    manualOrderIds = manualIds,
                    computedRoute = curRoute.computedRoute?.copy(
                        orderedStops = reordered,
                        isManualOrder = true
                    )
                )
            )
        }
        if (route.startCoordinate != null) {
            launchRouteCalculation(forceRefresh = false)
        }
    }

    fun resetDeliveryRouteToOptimal() {
        val current = _uiState.value
        val route = current.deliveryRouteState ?: return
        if (!route.isAuthorized || current.currentMode != UserMode.JASTIPER) return

        _uiState.update { state ->
            val curRoute = state.deliveryRouteState ?: return@update state
            state.copy(deliveryRouteState = curRoute.copy(manualOrderIds = null))
        }
        if (route.startCoordinate != null && route.confirmedStops.isNotEmpty()) {
            launchRouteCalculation(forceRefresh = true)
        }
    }

    private fun launchRouteCalculation(forceRefresh: Boolean) {
        val snapshot = _uiState.value.deliveryRouteState ?: return
        val start = snapshot.startCoordinate?.takeIf { it.isValid() } ?: return
        val stops = snapshot.confirmedStops
        if (!snapshot.isAuthorized || stops.isEmpty()) return

        routeCalculationJob?.cancel()
        routeCalculationJob = viewModelScope.launch {
            _uiState.update { state ->
                val curRoute = state.deliveryRouteState ?: return@update state
                if (curRoute.tripId != snapshot.tripId) return@update state
                state.copy(deliveryRouteState = curRoute.copy(isCalculatingRoute = true))
            }

            val manualIds = snapshot.manualOrderIds
            val computed = if (!manualIds.isNullOrEmpty()) {
                val byId = stops.associateBy { it.orderId }
                val orderedManualStops = manualIds.mapNotNull { byId[it] }
                routeEngine.computeRouteForOrderedStops(
                    tripId = snapshot.tripId,
                    start = start,
                    orderedStops = orderedManualStops,
                    optimalOrderIds = snapshot.computedRoute?.optimalOrderIds ?: orderedManualStops.map { it.orderId },
                    isManualOrder = true,
                    forceRefresh = forceRefresh
                )
            } else {
                routeEngine.computeOptimizedRoute(
                    tripId = snapshot.tripId,
                    start = start,
                    stops = stops,
                    forceRefresh = forceRefresh
                )
            }

            _uiState.update { state ->
                val curRoute = state.deliveryRouteState ?: return@update state
                if (curRoute.tripId != snapshot.tripId) return@update state
                state.copy(
                    deliveryRouteState = curRoute.copy(
                        isCalculatingRoute = false,
                        confirmedStops = computed.orderedStops,
                        computedRoute = computed
                    )
                )
            }
        }
    }
}
