package com.guaracode.evofit.domain.usecase.profile

import com.guaracode.evofit.domain.repository.UserRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateProfilePictureUseCaseTest {

    private val repository: UserRepository = mockk(relaxed = true)
    private val useCase = UpdateProfilePictureUseCaseImpl(repository)

    @Test
    fun `should invoke updateProfilePicture on repository`() = runBlocking {
        val uri = "photo.png"
        coEvery { repository.updateProfilePicture(uri) } returns Result.success(Unit)

        val result = useCase(uri)

        assertTrue(result.isSuccess)
        coVerify { repository.updateProfilePicture(uri) }
    }
}
