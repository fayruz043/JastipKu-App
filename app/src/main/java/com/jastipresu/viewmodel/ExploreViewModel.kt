package com.jastipresu.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.JastiperLiveLocation
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.JastiperTrip
import com.jastipresu.domain.model.ShoppingSpot
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.domain.model.UserMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ExploreUiState(
    val currentUserId: String = "",
    val currentUserMode: UserMode = UserMode.BUYER,
    val activeOwnTrip: JastiperTrip? = null,
    val canShareJastiperLocation: Boolean = false,
    val isJastiperGpsSharingActive: Boolean = false,
    val activeJastipers: List<ActiveJastiper> = emptyList(),
    val shoppingSpots: List<ShoppingSpot> = emptyList(),
    val liveJastiperLocations: List<JastiperLiveLocation> = emptyList(),
    val savedAddresses: List<UserAddress> = emptyList(),
    val defaultDropOff: DropOffLocation = DropOffLocation.SBH,
    val defaultRecipientName: String = "",
    val isSavingAddress: Boolean = false,
    val addressSaveError: String? = null,
    val searchQuery: String = "",
    val selectedFilter: String = "Semua",
    val focusedJastiperOnMap: ActiveJastiper? = null,
    val selectedCategory: String = "All",
    val selectedSpotForDetail: ShoppingSpot? = null,
    val selectedJastiperForDetail: ActiveJastiper? = null,
    val selectedJastiperForRequest: ActiveJastiper? = null,
    val submittedOrderSuccess: JastipOrder? = null,
)

class ExploreViewModel(
    private val dataRepository: JastipDataRepository,
    private val userRepository: UserRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    @Volatile
    private var currentUserPhotoUrl: String? = null
    @Volatile
    private var trackedPhotoUid: String? = null
    @Volatile
    private var hasSeenNonNullPhoto: Boolean = false

    init {
        viewModelScope.launch {
            userRepository?.getUserAddresses()?.collect { addresses ->
                _uiState.update { it.copy(savedAddresses = addresses) }
            }
        }
        viewModelScope.launch {
            combine(
                userRepository?.getCurrentUser() ?: flowOf(null),
                dataRepository.getActiveJastipers(),
                dataRepository.getShoppingSpots(),
                dataRepository.getLiveJastiperLocations(),
                dataRepository.getActiveTrip()
            ) { user, jastipers, spots, liveLocs, activeTrip ->
                val currentUid = user?.id.orEmpty()
                val currentMode = user?.currentMode ?: UserMode.BUYER
                val userPhotoUrl = user?.photoUrl?.takeIf { it.isNotBlank() }
                currentUserPhotoUrl = userPhotoUrl
                if (currentUid.isNotBlank()) {
                    if (trackedPhotoUid != currentUid) {
                        trackedPhotoUid = currentUid
                        hasSeenNonNullPhoto = userPhotoUrl != null
                    } else if (userPhotoUrl != null) {
                        hasSeenNonNullPhoto = true
                    }
                }
                val filteredJastipers = if (currentUid.isNotBlank()) {
                    jastipers.filter { jastiper -> jastiper.id != currentUid }
                } else {
                    jastipers
                }
                val enrichedJastipers = filteredJastipers

                val ownActiveTrip = activeTrip?.takeIf { it.status.isActive }
                val canShareLocation = currentMode == UserMode.JASTIPER && ownActiveTrip != null
                val isSharingGpsActive = canShareLocation && ownActiveTrip?.isLocationSharingEnabled == true

                val nowMs = System.currentTimeMillis()
                val validLiveLocs = liveLocs.filter { loc ->
                    loc.isSharingLocation &&
                        loc.hasValidCoordinates() &&
                        loc.isFresh(nowMs) &&
                        enrichedJastipers.any { j ->
                            j.status.isActive &&
                                (j.id == loc.userId || (loc.userId == "local_jastiper" && loc.tripId.isNotBlank() && j.tripId == loc.tripId)) &&
                                (loc.tripId.isBlank() || j.tripId == loc.tripId)
                        }
                }

                _uiState.update { current ->
                    current.copy(
                        currentUserId = currentUid,
                        currentUserMode = currentMode,
                        activeOwnTrip = ownActiveTrip,
                        canShareJastiperLocation = canShareLocation,
                        isJastiperGpsSharingActive = isSharingGpsActive,
                        defaultDropOff = user?.defaultDropOff ?: current.defaultDropOff,
                        defaultRecipientName = user?.fullName ?: current.defaultRecipientName,
                        activeJastipers = enrichedJastipers,
                        shoppingSpots = spots,
                        liveJastiperLocations = validLiveLocs,
                        selectedJastiperForDetail = current.selectedJastiperForDetail?.let { sel ->
                            enrichedJastipers.firstOrNull { it.tripId == sel.tripId && it.id == sel.id } ?: sel
                        },
                        selectedJastiperForRequest = current.selectedJastiperForRequest?.let { sel ->
                            enrichedJastipers.firstOrNull { it.tripId == sel.tripId && it.id == sel.id } ?: sel
                        },
                        focusedJastiperOnMap = current.focusedJastiperOnMap?.let { sel ->
                            enrichedJastipers.firstOrNull { it.tripId == sel.tripId && it.id == sel.id } ?: sel
                        }
                    )
                }
            }.collect {}
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun onFilterSelected(filter: String) {
        _uiState.value = _uiState.value.copy(selectedFilter = filter, selectedCategory = filter)
    }

    fun onCategorySelected(category: String) {
        _uiState.value = _uiState.value.copy(selectedCategory = category, selectedFilter = category)
    }

    fun focusJastiperOnMap(jastiper: ActiveJastiper?) {
        _uiState.value = _uiState.value.copy(focusedJastiperOnMap = jastiper)
    }

    fun openDestinationDetail(spot: ShoppingSpot) {
        _uiState.value = _uiState.value.copy(selectedSpotForDetail = spot)
    }

    fun closeDestinationDetail() {
        _uiState.value = _uiState.value.copy(selectedSpotForDetail = null)
    }

    fun openJastiperDetail(jastiper: ActiveJastiper) {
        _uiState.value = _uiState.value.copy(selectedJastiperForDetail = jastiper)
    }

    fun closeJastiperDetail() {
        _uiState.value = _uiState.value.copy(selectedJastiperForDetail = null)
    }

    fun openRequestJastip(jastiper: ActiveJastiper) {
        _uiState.value = _uiState.value.copy(
            selectedJastiperForRequest = jastiper,
            selectedJastiperForDetail = null,
            selectedSpotForDetail = null
        )
    }

    fun closeRequestJastip() {
        _uiState.value = _uiState.value.copy(selectedJastiperForRequest = null)
    }

    fun getActiveJastipersForSpot(destinationId: String): List<ActiveJastiper> {
        return dataRepository.getActiveTripsForDestination(destinationId)
    }

    fun getActiveCountForSpot(destinationId: String): Int {
        return dataRepository.getActiveJastipersCount(destinationId)
    }

    fun submitJastipRequest(
        jastiper: ActiveJastiper,
        itemName: String,
        quantity: Int,
        photoPreset: String?,
        notes: String,
        dropOffLocation: DropOffLocation,
        selectedAddress: UserAddress? = null
    ): JastipOrder {
        val effectiveDropOff = if (selectedAddress != null) {
            UserAddress.inferDropOffLocation(selectedAddress)
        } else {
            dropOffLocation
        }
        val createdOrder = dataRepository.createJastipOrder(
            jastiperId = jastiper.id,
            jastiperName = jastiper.name,
            tripId = jastiper.tripId,
            destinationId = jastiper.destinationId,
            destinationName = jastiper.headingTo,
            itemName = itemName,
            quantity = quantity,
            productPhotoPreset = photoPreset,
            notes = notes,
            dropOffLocation = effectiveDropOff,
            jastipFee = jastiper.jastipFee,
            jastiperPhotoUrl = jastiper.jastiperPhotoUrl,
            buyerPhotoUrl = currentUserPhotoUrl,
            shippingAddressLabel = selectedAddress?.label ?: "",
            shippingRecipientName = selectedAddress?.recipientName ?: "",
            shippingPhoneNumber = selectedAddress?.phoneNumber ?: "",
            shippingFullAddress = selectedAddress?.fullAddress ?: "",
            shippingLandmark = selectedAddress?.landmark ?: "",
            shippingLatitude = selectedAddress?.latitude,
            shippingLongitude = selectedAddress?.longitude,
            deliveryAddress = selectedAddress?.toDeliverySnapshot()
        )
        _uiState.update {
            it.copy(
                selectedJastiperForRequest = null,
                submittedOrderSuccess = createdOrder
            )
        }
        return createdOrder
    }

    fun saveAddressDuringCheckout(
        label: String,
        recipientName: String,
        phoneNumber: String,
        fullAddress: String,
        landmark: String,
        latitude: Double?,
        longitude: Double?,
        isPrimary: Boolean,
        onSaved: (UserAddress) -> Unit = {}
    ) {
        val repo = userRepository ?: return
        if (_uiState.value.isSavingAddress) return

        val validationError = UserAddress.validateFields(
            label = label,
            recipientName = recipientName,
            phoneNumber = phoneNumber,
            fullAddress = fullAddress,
            landmark = landmark,
            latitude = latitude,
            longitude = longitude
        )
        if (validationError != null) {
            _uiState.update { it.copy(addressSaveError = validationError) }
            return
        }

        val candidate = UserAddress(
            label = label.trim(),
            recipientName = recipientName.trim(),
            phoneNumber = phoneNumber.trim(),
            fullAddress = fullAddress.trim(),
            landmark = landmark.trim(),
            latitude = latitude,
            longitude = longitude,
            isPrimary = isPrimary
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAddress = true, addressSaveError = null) }
            val result = repo.saveUserAddress(candidate)
            if (result.isSuccess) {
                val saved = result.getOrThrow()
                _uiState.update { it.copy(isSavingAddress = false, addressSaveError = null) }
                onSaved(saved)
            } else {
                _uiState.update {
                    it.copy(
                        isSavingAddress = false,
                        addressSaveError = result.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_address_save_failed, "Gagal menyimpan alamat.")
                    )
                }
            }
        }
    }

    fun clearAddressSaveError() {
        _uiState.update { it.copy(addressSaveError = null) }
    }

    fun clearSubmittedOrderNotice() {
        _uiState.update { it.copy(submittedOrderSuccess = null) }
    }

    fun setJastiperLocationSharingEnabled(enabled: Boolean) {
        if (enabled && !_uiState.value.canShareJastiperLocation) return
        dataRepository.toggleTripLocationSharing(enabled)
        if (!enabled) {
            dataRepository.stopJastiperLocationSharing()
        }
    }

    fun publishLocation(lat: Double, lng: Double, isSharing: Boolean, accuracyMeters: Double? = null) {
        if (!isSharing || !_uiState.value.canShareJastiperLocation) {
            dataRepository.stopJastiperLocationSharing()
            return
        }
        dataRepository.publishJastiperLocation(
            latitude = lat,
            longitude = lng,
            isSharing = true,
            tripId = _uiState.value.activeOwnTrip?.id,
            accuracyMeters = accuracyMeters
        )
    }

    fun stopLocationSharing() {
        dataRepository.stopJastiperLocationSharing()
    }
}
