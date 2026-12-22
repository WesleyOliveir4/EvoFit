package com.guaracode.evofit.domain.usecase.profile

import com.guaracode.evofit.domain.model.UserProfile
import com.guaracode.evofit.domain.repository.UserRepository

interface UpdateUserProfileUseCase {
    suspend operator fun invoke(profile: UserProfile): Result<Unit>
}

class UpdateUserProfileUseCaseImpl(
    private val userRepository: UserRepository
) : UpdateUserProfileUseCase {
    override suspend operator fun invoke(profile: UserProfile): Result<Unit> {
        return userRepository.updateUserProfile(profile)
    }
}
