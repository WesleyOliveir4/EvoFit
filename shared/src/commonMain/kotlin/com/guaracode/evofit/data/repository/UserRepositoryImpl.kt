package com.guaracode.evofit.data.repository

import com.guaracode.evofit.core.monitoring.CrashReporter
import com.guaracode.evofit.data.datasource.UserLocalDataSource
import com.guaracode.evofit.data.datasource.UserRemoteDataSource
import com.guaracode.evofit.data.local.entities.SyncStatus
import com.guaracode.evofit.data.mapper.mapToUserProfile
import com.guaracode.evofit.data.mapper.toEntity
import com.guaracode.evofit.domain.model.UserProfile
import com.guaracode.evofit.domain.repository.AuthRepository
import com.guaracode.evofit.domain.repository.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class UserRepositoryImpl(
    private val userDataSource: UserLocalDataSource,
    private val userRemoteDataSource: UserRemoteDataSource,
    private val authRepository: AuthRepository,
    private val crashReporter: CrashReporter
) : UserRepository {

    private val scope = CoroutineScope(Dispatchers.IO)

    override fun getUserProfile(): Flow<UserProfile?> {
        return userDataSource.getUser().flatMapLatest { userEntity ->
            if (userEntity == null) {
                flowOf(null)
            } else {
                userDataSource.getGoalsForUser(userEntity.id).map { goals ->
                    mapToUserProfile(userEntity, goals)
                }
            }
        }
    }

    override fun getUserId(): Flow<String?> {
        return userDataSource.getUser().map { it?.id }
    }

    override suspend fun updateUserProfile(profile: UserProfile): Result<Unit> {
        return try {
            val existingUser = userDataSource.getUserDirect()
            val userId = authRepository.getCurrentUserId()
                ?: existingUser?.id
                ?: getUserId().firstOrNull()
                ?: return Result.failure(IllegalStateException("User not logged in"))

            val onboardingCompleted = existingUser?.onboardingCompleted ?: true

            val userEntity = profile.toEntity(userId = userId, onboardingCompleted = onboardingCompleted).copy(
                updatedAt = Clock.System.now().toEpochMilliseconds(),
                syncStatus = SyncStatus.PENDING
            )
            val goalEntities = profile.goals.map {
                it.toEntity(userId).copy(
                    updatedAt = Clock.System.now().toEpochMilliseconds(),
                    syncStatus = SyncStatus.PENDING,
                    isDeleted = false
                )
            }

            userDataSource.saveUserWithGoals(userEntity, goalEntities)
            triggerBackgroundSync(userId)
            Result.success(Unit)
        } catch (e: Exception) {
            crashReporter.recordException(e)
            Result.failure(e)
        }
    }

    override suspend fun updateProfilePicture(uri: String): Result<Unit> {
        return try {
            val existingUser = userDataSource.getUserDirect()
            val userId = authRepository.getCurrentUserId()
                ?: existingUser?.id
                ?: getUserId().firstOrNull()
                ?: return Result.failure(IllegalStateException("User not logged in"))

            if (existingUser != null) {
                val updatedUser = existingUser.copy(
                    profilePictureUri = uri,
                    updatedAt = Clock.System.now().toEpochMilliseconds(),
                    syncStatus = SyncStatus.PENDING
                )
                userDataSource.updateUser(updatedUser)
                triggerBackgroundSync(userId)
            } else {
                val newProfile = UserProfile(id = userId, profilePictureUri = uri)
                updateUserProfile(newProfile)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            crashReporter.recordException(e)
            Result.failure(e)
        }
    }

    override suspend fun deleteGoal(goalId: String): Result<Unit> {
        return try {
            val existingUser = userDataSource.getUserDirect()
            val userId = existingUser?.id ?: getUserId().firstOrNull()
            if (userId != null) {
                userDataSource.deleteGoalById(goalId)
                triggerBackgroundSync(userId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            crashReporter.recordException(e)
            Result.failure(e)
        }
    }

    private fun triggerBackgroundSync(userId: String) {
        scope.launch {
            try {
                val pendingUser = userDataSource.getUserDirect()
                pendingUser?.let {
                    userRemoteDataSource.saveUser(it)
                }
            } catch (e: Exception) {
                crashReporter.recordException(e)
            }
        }
    }
}
