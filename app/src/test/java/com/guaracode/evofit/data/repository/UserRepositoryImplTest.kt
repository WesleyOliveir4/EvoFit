package com.guaracode.evofit.data.repository

import com.guaracode.evofit.core.monitoring.CrashReporter
import com.guaracode.evofit.data.datasource.UserLocalDataSource
import com.guaracode.evofit.data.datasource.UserRemoteDataSource
import com.guaracode.evofit.data.local.entities.UserEntity
import com.guaracode.evofit.domain.model.UserProfile
import com.guaracode.evofit.domain.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserRepositoryImplTest {

    private val userDataSource: UserLocalDataSource = mockk(relaxed = true)
    private val userRemoteDataSource: UserRemoteDataSource = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val crashReporter: CrashReporter = mockk(relaxed = true)

    private val repository = UserRepositoryImpl(
        userDataSource,
        userRemoteDataSource,
        authRepository,
        crashReporter
    )

    @Test
    fun `getUserProfile should return null flow when user entity is null`() = runBlocking {
        every { userDataSource.getUser() } returns flowOf(null)

        val result = repository.getUserProfile().first()

        assertNull(result)
    }

    @Test
    fun `getUserProfile should return mapped user profile when user entity exists`() = runBlocking {
        val userEntity = UserEntity("u123", "User", "01/01/1990", "80", "180", profilePictureUri = "pic.jpg", onboardingCompleted = true)
        every { userDataSource.getUser() } returns flowOf(userEntity)
        every { userDataSource.getGoalsForUser("u123") } returns flowOf(emptyList())

        val result = repository.getUserProfile().first()

        assertEquals("u123", result?.id)
        assertEquals("User", result?.name)
        assertEquals("pic.jpg", result?.profilePictureUri)
    }

    @Test
    fun `updateUserProfile should preserve existing onboardingCompleted true status`() = runBlocking {
        val existingUser = UserEntity("u123", "User", "01/01/1990", "80", "180", onboardingCompleted = true)
        coEvery { userDataSource.getUserDirect() } returns existingUser
        every { authRepository.getCurrentUserId() } returns "u123"

        val profile = UserProfile(id = "u123", name = "Updated User", weight = "85")

        val result = repository.updateUserProfile(profile)

        assertTrue(result.isSuccess)
        coVerify { userDataSource.saveUserWithGoals(match { it.id == "u123" && it.onboardingCompleted }, any()) }
    }

    @Test
    fun `updateProfilePicture should update user photo and trigger sync`() = runBlocking {
        val existingUser = UserEntity("u123", "User", "01/01/1990", "80", "180", onboardingCompleted = true)
        coEvery { userDataSource.getUserDirect() } returns existingUser
        every { authRepository.getCurrentUserId() } returns "u123"

        val result = repository.updateProfilePicture("new_photo.jpg")

        assertTrue(result.isSuccess)
        coVerify { userDataSource.updateUser(match { it.profilePictureUri == "new_photo.jpg" && it.onboardingCompleted }) }
    }
}
