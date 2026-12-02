package com.jastipresu.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.JastiperTrip
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.PersonalRecommendation
import com.jastipresu.domain.model.RecentActivity
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class HomeUiState(
    val user: User? = null,
    val currentMode: UserMode = UserMode.BUYER,
    val currentOrder: JastipOrder? = null,
    val allOrders: List<JastipOrder> = emptyList(),
    val activeTrip: JastiperTrip? = null,
    val recentActivities: List<RecentActivity> = emptyList(),
    val recommendations: List<PersonalRecommendation> = emptyList(),
    val selectedOrderForDetail: JastipOrder? = null,
    val confirmingOrderIds: Set<String> = emptySet(),
    val orderQrisUrls: Map<String, String?> = emptyMap(),
    val qrisLoadingOrderId: String? = null,
    val qrisErrorByOrderId: Map<String, String?> = emptyMap(),
    val feedbackMessage: String? = null,
    val isCreateTripSheetVisible: Boolean = false,
    val isManageTripSheetVisible: Boolean = false,
)

class HomeViewModel(
    private val userRepository: UserRepository,
    private val dataRepository: JastipDataRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    @Volatile
    private var trackedPhotoUid: String? = null
    @Volatile
    private var hasSeenNonNullPhoto: Boolean = false

    init {
        viewModelScope.launch {
            combine(
                userRepository.getCurrentUser(),
                dataRepository.getCurrentOrder(),
                dataRepository.getAllOrders(),
                dataRepository.getActiveTrip(),
                dataRepository.getRecentActivities(),
            ) { user, order, orders, trip, activities ->
                _uiState.update { current ->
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
                    val enrichedOrders = if (shouldOverlay) {
                        orders.map { overlayOrderPhoto(it, currentUid, userPhotoUrl) }
                    } else {
                        orders
                    }
                    val rawHeroOrder = order?.takeUnless {
                        it.effectiveIsArchived || it.status == OrderStatus.CANCELLED || it.status == OrderStatus.REJECTED
                    } ?: enrichedOrders.firstOrNull {
                        (currentUid.isBlank() || it.buyerId == currentUid) &&
                            !it.effectiveIsArchived &&
                            it.status != OrderStatus.CANCELLED &&
                            it.status != OrderStatus.REJECTED
                    }
                    val activeHeroOrder = if (shouldOverlay && rawHeroOrder != null) {
                        overlayOrderPhoto(rawHeroOrder, currentUid, userPhotoUrl)
                    } else {
                        rawHeroOrder
                    }

                    current.copy(
                        user = user,
                        currentMode = user?.currentMode ?: UserMode.BUYER,
                        currentOrder = activeHeroOrder,
                        allOrders = enrichedOrders,
                        activeTrip = trip,
                        recentActivities = activities,
                        selectedOrderForDetail = current.selectedOrderForDetail?.let { sel ->
                            val updated = enrichedOrders.firstOrNull { it.id == sel.id } ?: sel
                            if (shouldOverlay) overlayOrderPhoto(updated, currentUid, userPhotoUrl) else updated
                        }
                    )
                }
            }.collect {}
        }
        viewModelScope.launch {
            dataRepository.getRecommendations().collect { recs ->
                _uiState.update { it.copy(recommendations = recs) }
            }
        }
    }

    private fun overlayOrderPhoto(
        order: JastipOrder,
        currentUid: String,
        userPhotoUrl: String?
    ): JastipOrder {
        val updatedBuyer = if (order.buyerId == currentUid) userPhotoUrl else order.buyerPhotoUrl
        val updatedJastiper = if (order.jastiperId == currentUid) userPhotoUrl else order.jastiperPhotoUrl
        return if (updatedBuyer == order.buyerPhotoUrl && updatedJastiper == order.jastiperPhotoUrl) order
        else order.copy(buyerPhotoUrl = updatedBuyer, jastiperPhotoUrl = updatedJastiper)
    }

    fun toggleMode() {
        userRepository.toggleUserMode()
    }

    fun openOrderDetail(order: JastipOrder) {
        _uiState.update { it.copy(selectedOrderForDetail = order) }
        if (_uiState.value.currentMode == UserMode.BUYER && order.jastiperId.isNotBlank()) {
            loadQrisForOrder(order)
        }
    }

    fun openOrderDetailById(orderId: String) {
        val order = dataRepository.getOrderById(orderId) ?: _uiState.value.currentOrder
        if (order != null) {
            openOrderDetail(order)
        }
    }

    fun closeOrderDetail() {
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

    fun clearFeedbackMessage() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun showFeedbackMessage(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun showCreateTripSheet() {
        _uiState.update { it.copy(isCreateTripSheetVisible = true) }
    }

    fun hideCreateTripSheet() {
        _uiState.update { it.copy(isCreateTripSheetVisible = false) }
    }

    fun showManageTripSheet() {
        _uiState.update { it.copy(isManageTripSheetVisible = true) }
    }

    fun hideManageTripSheet() {
        _uiState.update { it.copy(isManageTripSheetVisible = false) }
    }

    fun createTrip(
        destinationId: String,
        destinationName: String,
        departureEstimate: String,
        returnEstimate: String,
        maxOrders: Int,
        jastipFee: String,
        notes: String,
        enableLocationSharing: Boolean
    ) {
        val currentUser = _uiState.value.user
        val normalizedFee = AccountMediaUtils.validateJastipFeeInput(jastipFee).fold(
            onSuccess = { AccountMediaUtils.formatRupiah(it) },
            onFailure = { currentUser?.defaultJastipFee ?: "Rp 5.000" }
        )
        val newTrip = dataRepository.createTrip(
            destinationId = destinationId,
            destinationName = destinationName,
            departureEstimate = departureEstimate,
            returnEstimate = returnEstimate,
            maxOrders = maxOrders,
            jastipFee = normalizedFee,
            notes = notes,
            enableLocationSharing = enableLocationSharing,
            jastiperPhotoUrl = currentUser?.photoUrl
        )
        if (!enableLocationSharing) {
            dataRepository.stopJastiperLocationSharing()
        }
        _uiState.update {
            it.copy(
                activeTrip = newTrip,
                isCreateTripSheetVisible = false
            )
        }
    }

    fun updateTripStatus(status: TripStatus) {
        dataRepository.updateTripStatus(status)
    }

    fun toggleLocationSharing(enabled: Boolean) {
        dataRepository.toggleTripLocationSharing(enabled)
    }

    fun publishJastiperLocation(
        latitude: Double,
        longitude: Double,
        isSharing: Boolean,
        tripId: String? = null,
        accuracyMeters: Double? = null
    ) {
        if (!isSharing) {
            dataRepository.stopJastiperLocationSharing()
            return
        }
        dataRepository.publishJastiperLocation(latitude, longitude, true, tripId, accuracyMeters)
    }

    fun stopJastiperLocationSharing() {
        dataRepository.stopJastiperLocationSharing()
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        if (newStatus == OrderStatus.COMPLETED) {
            confirmJastiperHandover(orderId)
            return
        }
        dataRepository.updateOrderStatus(orderId, newStatus)
    }

    fun updateOrderPrice(orderId: String, actualPrice: String, productSubtotal: String, totalPrice: String) {
        dataRepository.updateOrderPrice(orderId, actualPrice, productSubtotal, totalPrice)
    }

    fun deleteTrip(tripId: String) {
        viewModelScope.launch {
            dataRepository.deleteTrip(tripId)
            _uiState.update {
                it.copy(
                    activeTrip = null,
                    isManageTripSheetVisible = false
                )
            }
        }
    }
}
