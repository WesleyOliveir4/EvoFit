package com.guaracode.evofit.domain.usecase.profile

import com.guaracode.evofit.domain.model.UserProfile
import com.guaracode.evofit.domain.repository.UserRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class GetUserProfileUseCaseTest {

    private val repository: UserRepository = mockk(relaxed = true)
    private val useCase = GetUserProfileUseCaseImpl(repository)

    @Test
    fun `should invoke getUserProfile from repository`() = runBlocking {
        val userProfile = UserProfile(id = "u123", name = "Test User")
        every { repository.getUserProfile() } returns flowOf(userProfile)

        val result = useCase().first()

        assertEquals(userProfile, result)
        verify { repository.getUserProfile() }
    }
}
