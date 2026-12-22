package com.guaracode.evofit.data.mapper

import com.guaracode.evofit.core.common.randomUuid
import com.guaracode.evofit.data.local.entities.UserEntity
import com.guaracode.evofit.data.local.entities.UserGoalEntity
import com.guaracode.evofit.data.local.entities.WeightUpdateEntity
import com.guaracode.evofit.domain.model.MeasurementUnit
import com.guaracode.evofit.domain.model.UserGoal
import com.guaracode.evofit.domain.model.UserOnboardingData
import com.guaracode.evofit.domain.model.UserProfile
import com.guaracode.evofit.domain.model.WeightUpdate
import kotlinx.datetime.Clock

private fun generateUuid(): String {
    return randomUuid()
}

fun WeightUpdate.toEntity(userId: String): WeightUpdateEntity {
    return WeightUpdateEntity(
        id = id.ifBlank { generateUuid() },
        userId = userId,
        weight = weight,
        date = date,
        timestamp = Clock.System.now().toEpochMilliseconds()
    )
}

fun WeightUpdateEntity.toDomain(): WeightUpdate {
    return WeightUpdate(
        id = id,
        weight = weight,
        date = date
    )
}

fun UserOnboardingData.toEntity(userId: String = generateUuid()): UserEntity {
    return UserEntity(
        id = userId,
        name = name,
        birthDate = birthDate,
        weight = weight,
        height = height,
        profilePictureUri = profilePictureUri,
        onboardingCompleted = false,
        updatedAt = Clock.System.now().toEpochMilliseconds()
    )
}

fun UserGoal.toEntity(userId: String): UserGoalEntity {
    return when (this) {
        is UserGoal.Strength -> UserGoalEntity(
            id = id,
            userId = userId,
            type = "STRENGTH",
            exerciseName = exerciseName,
            value = value,
            unit = unit.name,
            cardioType = null,
            distance = null,
            time = null
        )
        is UserGoal.Cardio -> UserGoalEntity(
            id = id,
            userId = userId,
            type = "CARDIO",
            exerciseName = null,
            value = null,
            unit = null,
            cardioType = type,
            distance = distance,
            time = time
        )
        is UserGoal.Weight -> UserGoalEntity(
            id = id,
            userId = userId,
            type = "WEIGHT",
            exerciseName = null,
            value = targetWeight,
            unit = null,
            cardioType = null,
            distance = null,
            time = null
        )
    }
}

fun mapToDomain(user: UserEntity, goals: List<UserGoalEntity>): UserOnboardingData {
    return UserOnboardingData(
        name = user.name,
        birthDate = user.birthDate,
        weight = user.weight,
        height = user.height,
        profilePictureUri = user.profilePictureUri,
        goals = goals.map { it.toDomain() }
    )
}

fun mapToUserProfile(user: UserEntity, goals: List<UserGoalEntity>): UserProfile {
    return UserProfile(
        id = user.id,
        name = user.name,
        birthDate = user.birthDate,
        weight = user.weight,
        height = user.height,
        profilePictureUri = user.profilePictureUri,
        goals = goals.map { it.toDomain() }
    )
}

fun UserProfile.toEntity(userId: String = id.ifBlank { generateUuid() }, onboardingCompleted: Boolean = true): UserEntity {
    return UserEntity(
        id = userId,
        name = name,
        birthDate = birthDate,
        weight = weight,
        height = height,
        profilePictureUri = profilePictureUri,
        onboardingCompleted = onboardingCompleted,
        updatedAt = Clock.System.now().toEpochMilliseconds()
    )
}

fun UserGoalEntity.toDomain(): UserGoal {
    return when (type) {
        "STRENGTH" -> UserGoal.Strength(
            id = id,
            exerciseName = exerciseName ?: "",
            value = value ?: "",
            unit = unit?.let { MeasurementUnit.valueOf(it) } ?: MeasurementUnit.WEIGHT
        )
        "CARDIO" -> UserGoal.Cardio(
            id = id,
            type = cardioType ?: "",
            distance = distance,
            time = time ?: ""
        )
        "WEIGHT" -> UserGoal.Weight(
            id = id,
            targetWeight = value ?: ""
        )
        else -> throw IllegalArgumentException("Unknown goal type: $type")
    }
}
