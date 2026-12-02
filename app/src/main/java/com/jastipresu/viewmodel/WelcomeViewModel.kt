package com.jastipresu.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.repository.UserRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WelcomeUiState(
    val appTitle: String = "JastipKu",
    val tagline: String = "Location-based jastip for President University students.",
    val campusLocation: String = "President University, Cikarang",
    val isStarted: Boolean = false,
)

class WelcomeViewModel(
    private val userRepository: UserRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WelcomeUiState())
    val uiState: StateFlow<WelcomeUiState> = _uiState.asStateFlow()

    fun onGetStartedClicked() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isStarted = true)
        }
    }
}
