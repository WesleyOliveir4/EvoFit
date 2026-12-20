package com.guaracode.evofit.data.datasource

import com.guaracode.evofit.data.local.dao.UserDao
import com.guaracode.evofit.data.local.entities.ActiveSessionEntity
import com.guaracode.evofit.data.local.entities.ActiveSessionSetEntity
import com.guaracode.evofit.data.local.entities.ExerciseSetEntity
import com.guaracode.evofit.data.local.entities.WorkoutDoneEntity
import com.guaracode.evofit.data.local.entities.WorkoutDoneHistoryEntity
import com.guaracode.evofit.data.local.entities.WorkoutEntity
import com.guaracode.evofit.data.local.entities.WorkoutExerciseEntity
import com.guaracode.evofit.data.local.relations.ActiveSessionWithSets
import com.guaracode.evofit.data.local.relations.FullWorkout
import kotlinx.coroutines.flow.Flow

interface WorkoutLocalDataSource {
    fun getFullWorkouts(userId: String): Flow<List<FullWorkout>>
    fun getFullWorkoutById(workoutId: String): Flow<FullWorkout?>
    suspend fun getMaxOrderIndex(userId: String): Int?
    suspend fun insertFullWorkout(
        workout: WorkoutEntity,
        exercises: List<WorkoutExerciseEntity>,
        sets: List<List<ExerciseSetEntity>>
    ): String
    suspend fun updateFullWorkout(
        workout: WorkoutEntity,
        exercises: List<WorkoutExerciseEntity>,
        sets: List<List<ExerciseSetEntity>>
    )
    suspend fun deleteWorkoutById(workoutId: String)
    suspend fun softDeleteWorkout(workoutId: String, timestamp: Long)
    suspend fun updateWorkoutsOrder(workouts: List<WorkoutEntity>)
    fun getWorkoutDoneHistory(userId: String): Flow<WorkoutDoneHistoryEntity?>
    suspend fun insertWorkoutDoneHistory(history: WorkoutDoneHistoryEntity)
    suspend fun deleteWorkoutHistorySummary(userId: String)

    // New Workout History
    fun getLatestWorkoutDoneHistory(userId: String, limit: Int): Flow<List<WorkoutDoneEntity>>
    fun getAllWorkoutDoneHistory(userId: String): Flow<List<WorkoutDoneEntity>>
    fun getWorkoutsSince(userId: String, sinceTimestamp: Long): Flow<List<WorkoutDoneEntity>>
    suspend fun insertWorkoutDone(workoutDone: WorkoutDoneEntity)
    suspend fun softDeleteWorkoutDone(workoutDoneId: String, timestamp: Long)
    suspend fun deleteWorkoutDoneById(id: String)
    suspend fun deleteAllWorkoutDone(userId: String)
    suspend fun getPendingWorkouts(): List<FullWorkout>
    suspend fun getPendingWorkoutDone(): List<WorkoutDoneEntity>
    suspend fun markWorkoutSynced(workoutId: String, timestamp: Long)
    suspend fun markWorkoutDoneSynced(id: String)

    // Active Session
    fun getActiveSession(): Flow<ActiveSessionWithSets?>
    suspend fun getActiveSessionSync(): ActiveSessionWithSets?
    suspend fun insertActiveSession(session: ActiveSessionEntity, sets: List<ActiveSessionSetEntity>)
    suspend fun deleteActiveSession()
}

class WorkoutLocalDataSourceImpl(
    private val userDao: UserDao
) : WorkoutLocalDataSource {
    override fun getFullWorkouts(userId: String) = userDao.getFullWorkouts(userId)
    
    override fun getFullWorkoutById(workoutId: String) = userDao.getFullWorkoutById(workoutId)
    
    override suspend fun getMaxOrderIndex(userId: String) = userDao.getMaxOrderIndex(userId)
    
    override suspend fun insertFullWorkout(
        workout: WorkoutEntity,
        exercises: List<WorkoutExerciseEntity>,
        sets: List<List<ExerciseSetEntity>>
    ) = userDao.insertFullWorkoutReturnId(workout, exercises, sets)
    
    override suspend fun updateFullWorkout(
        workout: WorkoutEntity,
        exercises: List<WorkoutExerciseEntity>,
        sets: List<List<ExerciseSetEntity>>
    ) = userDao.updateFullWorkout(workout, exercises, sets)
    
    override suspend fun deleteWorkoutById(workoutId: String) = userDao.deleteWorkoutById(workoutId)
    
    override suspend fun softDeleteWorkout(workoutId: String, timestamp: Long) = 
        userDao.softDeleteWorkout(workoutId, timestamp)
    
    override suspend fun updateWorkoutsOrder(workouts: List<WorkoutEntity>) = userDao.updateWorkoutsOrder(workouts)
    
    override fun getWorkoutDoneHistory(userId: String) = userDao.getWorkoutDoneHistory(userId)
    
    override suspend fun insertWorkoutDoneHistory(history: WorkoutDoneHistoryEntity) = userDao.insertWorkoutDoneHistory(history)

    override suspend fun deleteWorkoutHistorySummary(userId: String) {
        userDao.deleteWorkoutHistorySummary(userId)
    }

    override fun getLatestWorkoutDoneHistory(userId: String, limit: Int) = 
        userDao.getLatestWorkoutDoneHistory(userId, limit)

    override fun getAllWorkoutDoneHistory(userId: String) = 
        userDao.getAllWorkoutDoneHistory(userId)

    override fun getWorkoutsSince(userId: String, sinceTimestamp: Long) = 
        userDao.getWorkoutsSince(userId, sinceTimestamp)

    override suspend fun insertWorkoutDone(workoutDone: WorkoutDoneEntity) = 
        userDao.insertWorkoutDone(workoutDone)

    override suspend fun softDeleteWorkoutDone(workoutDoneId: String, timestamp: Long) = 
        userDao.softDeleteWorkoutDone(workoutDoneId, timestamp)

    override suspend fun deleteWorkoutDoneById(id: String) = 
        userDao.deleteWorkoutDoneById(id).let { }

    override suspend fun deleteAllWorkoutDone(userId: String) = 
        userDao.deleteAllWorkoutDone(userId)

    override suspend fun getPendingWorkouts(): List<FullWorkout> = userDao.getPendingFullWorkouts()
    
    override suspend fun getPendingWorkoutDone(): List<WorkoutDoneEntity> = userDao.getPendingWorkoutDone()
    
    override suspend fun markWorkoutSynced(workoutId: String, timestamp: Long) = userDao.markWorkoutSynced(workoutId, timestamp)
    
    override suspend fun markWorkoutDoneSynced(id: String) = userDao.markWorkoutDoneSynced(id)

    override fun getActiveSession(): Flow<ActiveSessionWithSets?> = userDao.getActiveSessionWithSets()

    override suspend fun getActiveSessionSync() = userDao.getActiveSessionWithSetsSync()

    override suspend fun insertActiveSession(session: ActiveSessionEntity, sets: List<ActiveSessionSetEntity>) {
        userDao.updateActiveSession(session, sets)
    }

    override suspend fun deleteActiveSession() = userDao.deleteActiveSession()
}
