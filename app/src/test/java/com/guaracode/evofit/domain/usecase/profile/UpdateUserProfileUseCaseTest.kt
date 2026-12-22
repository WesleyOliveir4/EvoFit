package com.guaracode.evofit.domain.usecase.profile

import com.guaracode.evofit.domain.model.UserProfile
import com.guaracode.evofit.domain.repository.UserRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateUserProfileUseCaseTest {

    private val repository: UserRepository = mockk(relaxed = true)
    private val useCase = UpdateUserProfileUseCaseImpl(repository)

    @Test
    fun `should invoke updateUserProfile on repository`() = runBlocking {
        val userProfile = UserProfile(id = "u123", name = "Test User")
        coEvery { repository.updateUserProfile(userProfile) } returns Result.success(Unit)

        val result = useCase(userProfile)

        assertTrue(result.isSuccess)
        coVerify { repository.updateUserProfile(userProfile) }
    }
}
