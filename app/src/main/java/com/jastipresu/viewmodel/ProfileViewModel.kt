package com.jastipresu.viewmodel

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.data.preferences.NotificationPreferencesRepository
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.util.AccountMediaUtils
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.domain.model.UserMode
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ProfileUiState(
    val user: User? = null,
    val isBuyerMode: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val tripAlertsEnabled: Boolean = true,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val isNotificationPrefsLoaded: Boolean = false,
    val isSigningOut: Boolean = false,
    val photoPreviewUri: Uri? = null,
    val qrisPreviewUri: Uri? = null,
    val isUploadingPhoto: Boolean = false,
    val photoUploadProgress: Float? = null,
    val isUploadingQris: Boolean = false,
    val qrisUploadProgress: Float? = null,
    val isSavingFee: Boolean = false,
    val jastipFeeInput: String = "5000",
    val isFeeDirty: Boolean = false,
    val feeError: String? = null,
    val photoError: String? = null,
    val qrisError: String? = null,
    val feedbackMessage: String? = null,
    val addresses: List<UserAddress> = emptyList(),
    val isAddressEditorOpen: Boolean = false,
    val editingAddress: UserAddress? = null,
    val isSavingAddress: Boolean = false,
    val addressError: String? = null,
)

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val notificationPreferencesRepository: NotificationPreferencesRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userRepository.getCurrentUser().collect { user ->
                _uiState.update { current ->
                    val syncedFee = if (!current.isFeeDirty) {
                        (user?.defaultJastipFeeAmount ?: 5000L).toString()
                    } else {
                        current.jastipFeeInput
                    }
                    current.copy(
                        user = user,
                        isBuyerMode = user?.currentMode != UserMode.JASTIPER,
                        jastipFeeInput = syncedFee
                    )
                }
            }
        }
        viewModelScope.launch {
            userRepository.getUserAddresses().collect { addresses ->
                _uiState.update { it.copy(addresses = addresses) }
            }
        }
        notificationPreferencesRepository?.let { prefsRepo ->
            viewModelScope.launch {
                prefsRepo.preferences.collect { prefs ->
                    _uiState.update {
                        it.copy(
                            notificationPreferences = prefs,
                            isNotificationPrefsLoaded = true,
                            notificationsEnabled = prefs.chatNotificationsEnabled || prefs.orderUpdateNotificationsEnabled,
                            tripAlertsEnabled = prefs.orderUpdateNotificationsEnabled
                        )
                    }
                }
            }
        }
    }

    fun toggleMode() {
        userRepository.toggleUserMode()
    }

    fun updateDefaultDropOff(location: DropOffLocation) {
        userRepository.updateDefaultDropOff(location)
    }

    fun toggleNotifications(enabled: Boolean) {
        val current = _uiState.value.notificationPreferences
        saveNotificationPreferences(
            chatEnabled = enabled,
            orderUpdateEnabled = enabled,
            soundEnabled = current.soundAndVibrationEnabled
        )
    }

    fun toggleTripAlerts(enabled: Boolean) {
        val current = _uiState.value.notificationPreferences
        saveNotificationPreferences(
            chatEnabled = current.chatNotificationsEnabled,
            orderUpdateEnabled = enabled,
            soundEnabled = current.soundAndVibrationEnabled
        )
    }

    fun saveNotificationPreferences(
        chatEnabled: Boolean,
        orderUpdateEnabled: Boolean,
        soundEnabled: Boolean,
    ) {
        val updated = NotificationPreferences(
            chatNotificationsEnabled = chatEnabled,
            orderUpdateNotificationsEnabled = orderUpdateEnabled,
            soundAndVibrationEnabled = soundEnabled
        )
        _uiState.update {
            it.copy(
                notificationPreferences = updated,
                isNotificationPrefsLoaded = true,
                notificationsEnabled = updated.chatNotificationsEnabled || updated.orderUpdateNotificationsEnabled,
                tripAlertsEnabled = updated.orderUpdateNotificationsEnabled,
                feedbackMessage = AppLocaleManager.getString(
                    R.string.vm_notif_prefs_saved,
                    "Preferensi notifikasi lokal disimpan."
                )
            )
        }
        viewModelScope.launch {
            notificationPreferencesRepository?.savePreferences(updated)
        }
    }

    fun signOut() {
        userRepository.signOut()
    }

    // --- Profile Photo Actions ---

    fun onProfilePhotoSelected(uri: Uri?) {
        _uiState.update {
            it.copy(
                photoPreviewUri = uri,
                photoError = null,
                photoUploadProgress = null
            )
        }
    }

    fun dismissPhotoPreview() {
        _uiState.update {
            it.copy(
                photoPreviewUri = null,
                photoError = null,
                photoUploadProgress = null
            )
        }
    }

    fun confirmProfilePhotoUpload(context: Context, uri: Uri) {
        if (_uiState.value.isUploadingPhoto) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUploadingPhoto = true,
                    photoUploadProgress = 0.03f,
                    photoError = null
                )
            }
            val prepResult = AccountMediaUtils.prepareImageBytesForUpload(
                context = context,
                uri = uri,
                maxDimensionPx = 720,
                maxOutputBytes = AccountMediaUtils.MAX_PROFILE_COMPRESSED_BYTES
            )
            if (prepResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        photoUploadProgress = null,
                        photoError = prepResult.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_photo_invalid, "Gambar profil tidak valid.")
                    )
                }
                return@launch
            }
            val previousPhotoUrl = _uiState.value.user?.photoUrl
            val uploadResult = userRepository.uploadProfilePhoto(prepResult.getOrThrow()) { progress ->
                _uiState.update { it.copy(photoUploadProgress = progress.coerceIn(0f, 1f)) }
            }
            if (uploadResult.isSuccess) {
                clearCoilCache(context, uploadResult.getOrNull(), previousPhotoUrl)
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        photoUploadProgress = null,
                        photoPreviewUri = null,
                        photoError = null,
                        feedbackMessage = AppLocaleManager.getString(
                            R.string.vm_photo_updated,
                            "Foto profil berhasil diperbarui."
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        photoUploadProgress = null,
                        photoError = uploadResult.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_photo_upload_failed, "Gagal mengunggah foto profil.")
                    )
                }
            }
        }
    }

    fun deleteProfilePhoto() {
        if (_uiState.value.isUploadingPhoto) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true, photoUploadProgress = null, photoError = null) }
            val result = userRepository.deleteProfilePhoto()
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        photoUploadProgress = null,
                        photoPreviewUri = null,
                        feedbackMessage = AppLocaleManager.getString(
                            R.string.vm_photo_deleted,
                            "Foto profil berhasil dihapus."
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        photoUploadProgress = null,
                        photoError = result.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_photo_delete_failed, "Gagal menghapus foto profil.")
                    )
                }
            }
        }
    }

    // --- Jastip Fee Settings Actions ---

    fun onJastipFeeInputChanged(raw: String) {
        val cleaned = if (raw.startsWith("-")) {
            raw.take(10)
        } else {
            raw.filter { it.isDigit() }.take(7)
        }
        val liveError = if (cleaned.isNotEmpty()) {
            AccountMediaUtils.validateJastipFeeInput(cleaned).exceptionOrNull()?.message
        } else {
            null
        }
        _uiState.update {
            it.copy(
                jastipFeeInput = cleaned,
                isFeeDirty = true,
                feeError = liveError
            )
        }
    }

    fun saveDefaultJastipFee() {
        if (_uiState.value.isSavingFee) return
        val validation = AccountMediaUtils.validateJastipFeeInput(_uiState.value.jastipFeeInput)
        if (validation.isFailure) {
            _uiState.update {
                it.copy(
                    feeError = validation.exceptionOrNull()?.message
                        ?: AppLocaleManager.getString(R.string.vm_fee_invalid, "Biaya jastip tidak valid.")
                )
            }
            return
        }
        val amount = validation.getOrThrow()
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingFee = true, feeError = null) }
            val result = userRepository.updateDefaultJastipFee(amount)
            if (result.isSuccess) {
                val formatted = result.getOrThrow()
                _uiState.update {
                    it.copy(
                        isSavingFee = false,
                        isFeeDirty = false,
                        jastipFeeInput = amount.toString(),
                        feeError = null,
                        feedbackMessage = AppLocaleManager.getString(
                            R.string.vm_fee_saved_fmt,
                            "Biaya jastip default disimpan (%1\$s). Hanya berlaku untuk pesanan baru.",
                            formatted
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSavingFee = false,
                        feeError = result.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_fee_save_failed, "Gagal menyimpan biaya jastip.")
                    )
                }
            }
        }
    }

    // --- QRIS Settings Actions ---

    fun onQrisPhotoSelected(uri: Uri?) {
        _uiState.update {
            it.copy(
                qrisPreviewUri = uri,
                qrisError = null,
                qrisUploadProgress = null
            )
        }
    }

    fun dismissQrisPreview() {
        _uiState.update {
            it.copy(
                qrisPreviewUri = null,
                qrisError = null,
                qrisUploadProgress = null
            )
        }
    }

    fun confirmQrisUpload(context: Context, uri: Uri) {
        if (_uiState.value.isUploadingQris) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUploadingQris = true,
                    qrisUploadProgress = 0.03f,
                    qrisError = null
                )
            }
            val prepResult = AccountMediaUtils.prepareImageBytesForUpload(
                context = context,
                uri = uri,
                maxDimensionPx = 1200,
                maxOutputBytes = AccountMediaUtils.MAX_QRIS_COMPRESSED_BYTES
            )
            if (prepResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isUploadingQris = false,
                        qrisUploadProgress = null,
                        qrisError = prepResult.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_qris_invalid, "Gambar QRIS tidak valid.")
                    )
                }
                return@launch
            }
            val previousQrisUrl = _uiState.value.user?.qrisImageUrl
            val uploadResult = userRepository.uploadQrisImage(prepResult.getOrThrow()) { progress ->
                _uiState.update { it.copy(qrisUploadProgress = progress.coerceIn(0f, 1f)) }
            }
            if (uploadResult.isSuccess) {
                clearCoilCache(context, uploadResult.getOrNull(), previousQrisUrl)
                _uiState.update {
                    it.copy(
                        isUploadingQris = false,
                        qrisUploadProgress = null,
                        qrisPreviewUri = null,
                        qrisError = null,
                        feedbackMessage = AppLocaleManager.getString(
                            R.string.vm_qris_saved,
                            "Kode QRIS pembayaran berhasil disimpan."
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isUploadingQris = false,
                        qrisUploadProgress = null,
                        qrisError = uploadResult.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_qris_upload_failed, "Gagal mengunggah kode QRIS.")
                    )
                }
            }
        }
    }

    fun deleteQrisImage() {
        if (_uiState.value.isUploadingQris) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingQris = true, qrisUploadProgress = null, qrisError = null) }
            val result = userRepository.deleteQrisImage()
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isUploadingQris = false,
                        qrisUploadProgress = null,
                        qrisPreviewUri = null,
                        feedbackMessage = AppLocaleManager.getString(
                            R.string.vm_qris_deleted,
                            "Kode QRIS berhasil dihapus."
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isUploadingQris = false,
                        qrisUploadProgress = null,
                        qrisError = result.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_qris_delete_failed, "Gagal menghapus kode QRIS.")
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    private fun clearCoilCache(context: Context, imageUrl: String?, previousUrl: String? = null) {
        runCatching {
            val loader = context.applicationContext.imageLoader
            loader.memoryCache?.clear()
            listOfNotNull(imageUrl, previousUrl)
                .filter { it.isNotBlank() }
                .distinct()
                .forEach { url ->
                    loader.diskCache?.remove(url)
                }
        }
    }

    fun clearFeedback() {
        _uiState.update {
            it.copy(
                feedbackMessage = null,
                photoError = null,
                qrisError = null
            )
        }
    }

    fun openAddAddressEditor() {
        _uiState.update {
            it.copy(
                isAddressEditorOpen = true,
                editingAddress = null,
                addressError = null
            )
        }
    }

    fun openEditAddressEditor(address: UserAddress) {
        _uiState.update {
            it.copy(
                isAddressEditorOpen = true,
                editingAddress = address,
                addressError = null
            )
        }
    }

    fun closeAddressEditor() {
        _uiState.update {
            it.copy(
                isAddressEditorOpen = false,
                editingAddress = null,
                addressError = null
            )
        }
    }

    fun setPrimaryAddress(addressId: String) {
        viewModelScope.launch {
            userRepository.setPrimaryAddress(addressId)
        }
    }

    fun saveAddress(
        label: String,
        recipientName: String,
        phoneNumber: String,
        fullAddress: String,
        landmark: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
        isPrimary: Boolean = false,
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        val validation = UserAddress.validateFields(
            label = label,
            recipientName = recipientName,
            phoneNumber = phoneNumber,
            fullAddress = fullAddress,
            landmark = landmark,
            latitude = latitude,
            longitude = longitude
        )
        if (validation != null) {
            _uiState.update { it.copy(addressError = validation) }
            onComplete(Result.failure(IllegalArgumentException(validation)))
            return
        }

        val existing = _uiState.value.editingAddress
        val addressId = existing?.id?.takeIf { it.isNotBlank() }
            ?: "addr_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
        val userUid = _uiState.value.user?.id ?: ""
        val newAddress = UserAddress(
            id = addressId,
            userId = userUid,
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
            _uiState.update { it.copy(isSavingAddress = true, addressError = null) }
            val result = userRepository.saveUserAddress(newAddress)
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSavingAddress = false,
                        isAddressEditorOpen = false,
                        editingAddress = null,
                        feedbackMessage = AppLocaleManager.getString(
                            R.string.vm_address_saved,
                            "Alamat berhasil disimpan."
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSavingAddress = false,
                        addressError = result.exceptionOrNull()?.message
                            ?: AppLocaleManager.getString(R.string.vm_address_save_failed, "Gagal menyimpan alamat.")
                    )
                }
            }
            onComplete(result.map { })
        }
    }

    fun saveAddress(address: UserAddress, onComplete: (Result<Unit>) -> Unit = {}) {
        saveAddress(
            label = address.label,
            recipientName = address.recipientName,
            phoneNumber = address.phoneNumber,
            fullAddress = address.fullAddress,
            landmark = address.landmark,
            latitude = address.latitude,
            longitude = address.longitude,
            isPrimary = address.isPrimary,
            onComplete = onComplete
        )
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            val result = userRepository.deleteUserAddress(addressId)
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        feedbackMessage = AppLocaleManager.getString(
                            R.string.vm_address_deleted,
                            "Alamat berhasil dihapus."
                        )
                    )
                }
            }
        }
    }

    fun setDefaultAddress(addressId: String) {
        setPrimaryAddress(addressId)
    }
}
