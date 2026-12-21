package com.guaracode.evofit.data.repository

import com.guaracode.evofit.core.common.DateMapper
import com.guaracode.evofit.core.common.randomUuid
import com.guaracode.evofit.core.monitoring.CrashReporter
import com.guaracode.evofit.data.datasource.LocalExerciseDataSource
import com.guaracode.evofit.data.datasource.WorkoutLocalDataSource
import com.guaracode.evofit.data.datasource.WorkoutRemoteDataSource
import com.guaracode.evofit.data.local.entities.SyncStatus
import com.guaracode.evofit.data.mapper.toDomain
import com.guaracode.evofit.data.mapper.toEntity
import com.guaracode.evofit.domain.model.Workout
import com.guaracode.evofit.domain.model.WorkoutDone
import com.guaracode.evofit.domain.repository.WorkoutRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

class WorkoutRepositoryImpl(
    private val workoutDataSource: WorkoutLocalDataSource,
    private val exerciseDataSource: LocalExerciseDataSource,
    private val workoutRemoteDataSource: WorkoutRemoteDataSource,
    private val crashReporter: CrashReporter
) : WorkoutRepository {

    private val scope = CoroutineScope(Dispatchers.IO)

    override fun getWorkouts(userId: String): Flow<List<Workout>> {
        return workoutDataSource.getFullWorkouts(userId).map { fullWorkouts ->
            val muscleGroups = exerciseDataSource.getAllMuscleGroups().map { it.toDomain() }
            fullWorkouts.map { fullWorkout ->
                val nameResolver = buildExerciseNameResolver(fullWorkout.exercises.map { it.workoutExercise.exerciseId })
                fullWorkout.toDomain(muscleGroups, nameResolver)
            }
        }
    }

    override fun getWorkoutById(workoutId: String): Flow<Workout?> {
        return workoutDataSource.getFullWorkoutById(workoutId).map { fullWorkout ->
            fullWorkout?.let {
                val muscleGroups = exerciseDataSource.getAllMuscleGroups().map { it.toDomain() }
                val nameResolver = buildExerciseNameResolver(fullWorkout.exercises.map { ex -> ex.workoutExercise.exerciseId })
                fullWorkout.toDomain(muscleGroups, nameResolver)
            }
        }
    }

    private fun buildExerciseNameResolver(exerciseIds: List<String>): (String) -> String {
        val namesById = exerciseDataSource.getExercisesByIds(exerciseIds).associate { it.id to it.name }
        return { exerciseId -> namesById[exerciseId] ?: "" }
    }

    override suspend fun saveWorkout(workout: Workout): String {
        val nextOrderIndex = (workoutDataSource.getMaxOrderIndex(workout.userId) ?: -1) + 1
        
        val workoutId = randomUuid()
        val workoutEntity = workout.toEntity().copy(
            workoutId = workoutId,
            orderIndex = nextOrderIndex,
            updatedAt = kotlinx.datetime.Clock.System.now().toEpochMilliseconds(),
            syncStatus = SyncStatus.PENDING
        )
        
        val exercises = workout.exercisesByGroup.flatMap { group ->
            group.exercises.map { exercise ->
                val workoutExerciseUuid = if (exercise.id.isEmpty()) randomUuid() else exercise.id
                val exerciseEntity = exercise.toEntity(workoutId, group.muscleGroupId, group.orderIndex).copy(id = workoutExerciseUuid)
                val sets = exercise.sets.map { set ->
                    set.toEntity(workoutExerciseUuid).copy(id = exercise.exerciseId)
                }
                exerciseEntity to sets
            }
        }

        val exerciseEntities = exercises.map { it.first }
        val setsEntities = exercises.map { it.second }

        workoutDataSource.insertFullWorkout(workoutEntity, exerciseEntities, setsEntities)

        scope.launch {
            try {
                workoutRemoteDataSource.saveFullWorkout(workoutEntity, exerciseEntities, setsEntities)
            } catch (e: Exception) {
                crashReporter.recordException(e)
            }
        }

        return workoutId
    }

    override suspend fun updateWorkout(workout: Workout): String {
        val workoutEntity = workout.toEntity().copy(
            updatedAt = kotlinx.datetime.Clock.System.now().toEpochMilliseconds(),
            syncStatus = SyncStatus.PENDING
        )

        val exercises = workout.exercisesByGroup.flatMap { group ->
            group.exercises.map { exercise ->
                val workoutExerciseUuid = if (exercise.id.isEmpty()) randomUuid() else exercise.id
                val exerciseEntity = exercise.toEntity(workout.id, group.muscleGroupId, group.orderIndex).copy(id = workoutExerciseUuid)
                val sets = exercise.sets.map { set ->
                    set.toEntity(workoutExerciseUuid).copy(id = exercise.exerciseId)
                }
                exerciseEntity to sets
            }
        }

        val exerciseEntities = exercises.map { it.first }
        val setsEntities = exercises.map { it.second }

        workoutDataSource.updateFullWorkout(workoutEntity, exerciseEntities, setsEntities)

        scope.launch {
            try {
                workoutRemoteDataSource.saveFullWorkout(workoutEntity, exerciseEntities, setsEntities)
            } catch (e: Exception) {
                crashReporter.recordException(e)
            }
        }

        return workout.id
    }

    override suspend fun deleteWorkout(workoutId: String) {
        val fullWorkout = workoutDataSource.getFullWorkoutById(workoutId).firstOrNull()
        val userId = fullWorkout?.workout?.userId ?: ""

        workoutDataSource.deleteWorkoutById(workoutId)

        if (userId.isNotEmpty()) {
            scope.launch {
                try {
                    workoutRemoteDataSource.deleteWorkout(userId, workoutId)
                } catch (e: Exception) {
                    crashReporter.recordException(e)
                }
            }
        }
    }

    override suspend fun updateWorkoutsOrder(workouts: List<Workout>) {
        val entities = workouts.map { 
            it.toEntity().copy(
                syncStatus = SyncStatus.PENDING,
                updatedAt = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
            )
        }
        workoutDataSource.updateWorkoutsOrder(entities)

        val userId = workouts.firstOrNull()?.userId ?: ""
        if (userId.isNotEmpty()) {
            scope.launch {
                try {
                    workoutRemoteDataSource.updateWorkoutsOrder(userId, entities)
                } catch (e: Exception) {
                    crashReporter.recordException(e)
                }
            }
        }
    }

    override suspend fun getMaxOrderIndex(userId: String): Int {
        return workoutDataSource.getMaxOrderIndex(userId) ?: -1
    }

    override suspend fun saveWorkoutDone(userId: String, workoutDone: WorkoutDone) {
        val nextId = if (workoutDone.id.isEmpty()) randomUuid() else workoutDone.id
        val workoutWithId = workoutDone.copy(id = nextId, userId = userId)
        
        val entity = workoutWithId.toEntity().copy(
            syncStatus = SyncStatus.PENDING,
            isDeleted = false
        )
        workoutDataSource.insertWorkoutDone(entity)

        scope.launch {
            try {
                workoutRemoteDataSource.saveWorkoutDone(workoutWithId)
            } catch (e: Exception) {
                crashReporter.recordException(e)
            }
        }
    }

    override suspend fun deleteWorkoutDone(userId: String, workoutDoneId: String) {
        workoutDataSource.deleteWorkoutDoneById(workoutDoneId)

        if (userId.isNotEmpty()) {
            scope.launch {
                try {
                    workoutRemoteDataSource.deleteWorkoutDone(userId, workoutDoneId)
                } catch (e: Exception) {
                    crashReporter.recordException(e)
                }
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun getWorkoutDoneHistory(userId: String): Flow<List<WorkoutDone>> {
        return getWorkoutDoneHistory(userId, Int.MAX_VALUE)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun getWorkoutDoneHistory(userId: String, limit: Int): Flow<List<WorkoutDone>> {
        return flow {
            // Check legacy history (summary) and migrate any items into workout_done table
            try {
                val legacyHistory = workoutDataSource.getWorkoutDoneHistory(userId).firstOrNull()
                if (legacyHistory != null && legacyHistory.history.isNotEmpty()) {
                    println("EvoFit_Debug: Found ${legacyHistory.history.size} legacy workouts in summary. Migrating to workout_done table...")
                    val currentMillis = Clock.System.now().toEpochMilliseconds()
                    val migratedHistory = legacyHistory.history.map { workout ->
                        if (workout.createdAt == 0L || workout.createdAt > currentMillis - 1000) {
                            val timestamp = DateMapper.parseDateUtc(workout.date) ?: workout.createdAt
                            workout.copy(createdAt = timestamp)
                        } else workout
                    }

                    migratedHistory.forEach { workout ->
                        try {
                            workoutDataSource.insertWorkoutDone(workout.toEntity())
                            println("EvoFit_Debug: Migrated legacy workout id=${workout.id}, name=${workout.name}")
                        } catch (e: Exception) {
                            crashReporter.recordException(e)
                        }
                    }

                    // Clear legacy summary so migration doesn't run repeatedly
                    scope.launch {
                        try {
                            workoutDataSource.insertWorkoutDoneHistory(legacyHistory.copy(history = emptyList()))
                            workoutRemoteDataSource.deleteOldHistorySummary(userId)
                        } catch (e: Exception) {
                            crashReporter.recordException(e)
                        }
                    }
                }
            } catch (e: Exception) {
                crashReporter.recordException(e)
            }

            emit(Unit)
        }.flatMapLatest {
            val muscleGroups = exerciseDataSource.getAllMuscleGroups().map { it.toDomain() }
            val exerciseNames = exerciseDataSource.getAllExercises().associate { it.id to it.name }
            val resolver = { id: String -> exerciseNames[id] ?: "" }

            workoutDataSource.getAllWorkoutDoneHistory(userId).map { list ->
                val domainList = list.map { it.toDomain(muscleGroups, resolver) }
                if (limit == Int.MAX_VALUE) domainList else domainList.take(limit)
            }
        }
    }

    override fun getWorkoutDoneSince(userId: String, sinceTimestamp: Long): Flow<List<WorkoutDone>> {
        val muscleGroups = exerciseDataSource.getAllMuscleGroups().map { it.toDomain() }
        val exerciseNames = exerciseDataSource.getAllExercises().associate { it.id to it.name }
        val resolver = { id: String -> exerciseNames[id] ?: "" }

        return workoutDataSource.getAllWorkoutDoneHistory(userId).map { list ->
            println("${list.size} + wesley")
            list.filter { it.createdAt >= sinceTimestamp }.map { it.toDomain(muscleGroups, resolver) }
        }
    }
}
