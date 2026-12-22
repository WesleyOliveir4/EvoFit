package com.guaracode.evofit.domain.repository

import com.guaracode.evofit.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun getUserProfile(): Flow<UserProfile?>
    fun getUserId(): Flow<String?>
    suspend fun updateUserProfile(profile: UserProfile): Result<Unit>
    suspend fun updateProfilePicture(uri: String): Result<Unit>
    suspend fun deleteGoal(goalId: String): Result<Unit>
}
