package com.guaracode.evofit.domain.usecase.profile

import com.guaracode.evofit.domain.repository.UserRepository

interface UpdateProfilePictureUseCase {
    suspend operator fun invoke(uri: String): Result<Unit>
}

class UpdateProfilePictureUseCaseImpl(
    private val userRepository: UserRepository
) : UpdateProfilePictureUseCase {
    override suspend operator fun invoke(uri: String): Result<Unit> {
        return userRepository.updateProfilePicture(uri)
    }
}
