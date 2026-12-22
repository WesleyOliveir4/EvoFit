package com.guaracode.evofit.domain.usecase.profile

import com.guaracode.evofit.domain.model.UserProfile
import com.guaracode.evofit.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow

interface GetUserProfileUseCase {
    operator fun invoke(): Flow<UserProfile?>
}

class GetUserProfileUseCaseImpl(
    private val userRepository: UserRepository
) : GetUserProfileUseCase {
    override operator fun invoke(): Flow<UserProfile?> {
        return userRepository.getUserProfile()
    }
}
