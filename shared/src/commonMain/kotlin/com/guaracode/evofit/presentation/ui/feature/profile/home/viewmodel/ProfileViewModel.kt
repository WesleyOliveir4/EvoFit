package com.guaracode.evofit.presentation.ui.feature.profile.home.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guaracode.evofit.domain.model.UserOnboardingData
import com.guaracode.evofit.domain.usecase.GetOnboardingDataUseCase
import com.guaracode.evofit.domain.usecase.LogoutUseCase
import com.guaracode.evofit.domain.usecase.NukeUserDataUseCase
import com.guaracode.evofit.domain.usecase.SaveOnboardingDataUseCase
import com.guaracode.evofit.presentation.ui.feature.profile.home.state.ProfileUiState
import com.guaracode.evofit.presentation.ui.feature.profile.home.tracking.ProfileHomeTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val getOnboardingDataUseCase: GetOnboardingDataUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val nukeUserDataUseCase: NukeUserDataUseCase,
    private val saveOnboardingDataUseCase: SaveOnboardingDataUseCase,
    private val tracker: ProfileHomeTracker
) : ViewModel() {

    private val _isLoggedOut = MutableStateFlow(false)
    private val _isUpdatingPhoto = MutableStateFlow(false)

    val uiState: StateFlow<ProfileUiState> = combine(
        getOnboardingDataUseCase(),
        _isLoggedOut,
        _isUpdatingPhoto
    ) { userData, isLoggedOut, isUpdating ->
        if (isLoggedOut) {
            ProfileUiState(isLoggedOut = true)
        } else {
            ProfileUiState(
                name = getFirstName(userData?.name ?: ""),
                birthDate = userData?.birthDate ?: "",
                weight = userData?.weight ?: "",
                height = userData?.height ?: "",
                profilePictureUri = userData?.profilePictureUri,
                isLoading = false,
                isUpdatingPhoto = isUpdating
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState(isLoading = true)
    )

    private fun getFirstName(fullName: String): String {
        return fullName.trim().split("\\s+".toRegex()).firstOrNull() ?: fullName
    }

    fun updateProfilePicture(uri: String) {
        println("EvoFit_Profile: updateProfilePicture called with uri: $uri")
        tracker.trackProfilePictureUpdated()
        viewModelScope.launch {
            _isUpdatingPhoto.value = true
            try {
                val currentData = getOnboardingDataUseCase().first()
                val updatedData = currentData?.copy(profilePictureUri = uri) ?: UserOnboardingData(profilePictureUri = uri)
                println("EvoFit_Profile: saving onboarding data with profilePictureUri: ${updatedData.profilePictureUri}")
                saveOnboardingDataUseCase(updatedData)
                println("EvoFit_Profile: onboarding data saved successfully")
            } finally {
                _isUpdatingPhoto.value = false
            }
        }
    }

    fun logout() {
        tracker.trackLogoutClicked()
        viewModelScope.launch {
            logoutUseCase().onSuccess {
                nukeUserDataUseCase()
                _isLoggedOut.value = true
            }
        }
    }
}
