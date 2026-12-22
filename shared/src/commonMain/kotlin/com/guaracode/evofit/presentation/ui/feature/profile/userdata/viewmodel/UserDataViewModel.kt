package com.guaracode.evofit.presentation.ui.feature.profile.userdata.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guaracode.evofit.domain.model.UserProfile
import com.guaracode.evofit.domain.usecase.AddWeightUpdateUseCase
import com.guaracode.evofit.domain.usecase.profile.GetUserProfileUseCase
import com.guaracode.evofit.domain.usecase.profile.UpdateUserProfileUseCase
import com.guaracode.evofit.presentation.ui.feature.profile.userdata.state.UserDataUiState
import com.guaracode.evofit.presentation.ui.feature.profile.userdata.tracking.UserDataTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserDataViewModel(
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val updateUserProfileUseCase: UpdateUserProfileUseCase,
    private val addWeightUpdateUseCase: AddWeightUpdateUseCase,
    private val tracker: UserDataTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserDataUiState())
    val uiState: StateFlow<UserDataUiState> = _uiState.asStateFlow()

    private var currentProfile = UserProfile.empty()

    init {
        loadUserData()
    }

    private fun loadUserData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            getUserProfileUseCase().collect { profile ->
                if (profile != null) {
                    currentProfile = profile
                    _uiState.update {
                        it.copy(
                            name = profile.name,
                            birthDate = profile.birthDate,
                            weight = profile.weight,
                            height = profile.height,
                            isLoading = false
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun updateUserData(
        name: String = currentProfile.name,
        birthDate: String = currentProfile.birthDate,
        weight: String = currentProfile.weight
    ) {
        val weightChanged = weight != currentProfile.weight && weight.isNotBlank()
        tracker.trackUserDataUpdated(weightChanged)

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            if (weight != currentProfile.weight && weight.isNotBlank()) {
                addWeightUpdateUseCase(weight)
            }

            val updatedProfile = currentProfile.copy(
                name = name,
                birthDate = birthDate,
                weight = weight
            )
            updateUserProfileUseCase(updatedProfile)
            _uiState.update { it.copy(isLoading = false, isSaved = true) }
        }
    }

    fun resetSavedState() {
        _uiState.update { it.copy(isSaved = false) }
    }
}
