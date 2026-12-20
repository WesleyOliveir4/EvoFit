package com.guaracode.evofit.presentation.ui.feature.workout.startworkout.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guaracode.evofit.core.common.AppConstants
import com.guaracode.evofit.core.common.randomUuid
import com.guaracode.evofit.domain.model.CompletedSet
import com.guaracode.evofit.domain.model.ExerciseSet
import com.guaracode.evofit.domain.model.MeasurementUnit
import com.guaracode.evofit.domain.model.Workout
import com.guaracode.evofit.domain.model.WorkoutDone
import com.guaracode.evofit.domain.model.WorkoutExercise
import com.guaracode.evofit.domain.usecase.ClearWorkoutSessionUseCase
import com.guaracode.evofit.domain.usecase.GetActiveWorkoutSessionUseCase
import com.guaracode.evofit.domain.usecase.GetExercisesByIdsUseCase
import com.guaracode.evofit.domain.usecase.GetMuscleGroupsUseCase
import com.guaracode.evofit.domain.usecase.GetUserIdUseCase
import com.guaracode.evofit.domain.usecase.GetWorkoutByIdUseCase
import com.guaracode.evofit.domain.usecase.SaveWorkoutDoneUseCase
import com.guaracode.evofit.domain.usecase.StartWorkoutSessionUseCase
import com.guaracode.evofit.domain.usecase.UpdateCompletedSetsUseCase
import com.guaracode.evofit.core.common.DateMapper
import com.guaracode.evofit.presentation.ui.feature.workout.startworkout.session.ExerciseProgressState
import com.guaracode.evofit.presentation.ui.feature.workout.startworkout.session.SetProgressState
import com.guaracode.evofit.presentation.ui.feature.workout.startworkout.session.WorkoutStartUiState
import com.guaracode.evofit.presentation.ui.feature.workout.startworkout.tracking.StartWorkoutTracker
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.launchIn
import kotlinx.datetime.Clock
import kotlin.random.Random

@OptIn(FlowPreview::class)
class WorkoutStartViewModel(
    private val workoutId: String,
    private val getWorkoutByIdUseCase: GetWorkoutByIdUseCase,
    private val getExercisesByIdsUseCase: GetExercisesByIdsUseCase,
    private val saveWorkoutDoneUseCase: SaveWorkoutDoneUseCase,
    private val getUserIdUseCase: GetUserIdUseCase,
    private val getActiveWorkoutSessionUseCase: GetActiveWorkoutSessionUseCase,
    private val startWorkoutSessionUseCase: StartWorkoutSessionUseCase,
    private val updateCompletedSetsUseCase: UpdateCompletedSetsUseCase,
    private val clearWorkoutSessionUseCase: ClearWorkoutSessionUseCase,
    private val getMuscleGroupsUseCase: GetMuscleGroupsUseCase,
    private val tracker: StartWorkoutTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow(WorkoutStartUiState())
    val uiState: StateFlow<WorkoutStartUiState> = _uiState.asStateFlow()

    private var workoutDomain: Workout? = null
    
    private val persistenceTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        loadWorkout()
        startOrResumeTimer()
        setupPersistence()
    }

    private fun setupPersistence() {
        persistenceTrigger
            .debounce(500)
            .onEach { persistCompletedSets() }
            .launchIn(viewModelScope)
    }

    private fun loadWorkout() {
        viewModelScope.launch {
            val workout = getWorkoutByIdUseCase(workoutId).first()
            val activeSession = getActiveWorkoutSessionUseCase.getSync()
            
            workoutDomain = workout
            workout?.let { w ->
                val exerciseIds = w.exercisesByGroup.flatMap { it.exercises }.map { it.exerciseId }
                val exerciseDataMap = getExercisesByIdsUseCase(exerciseIds).associateBy { it.id }
                val muscleGroups = getMuscleGroupsUseCase()
                val muscleGroupsMap = muscleGroups.associateBy { it.id }

                val completedSets = if (activeSession?.workout?.id == workoutId) {
                    activeSession.completedSets
                } else {
                    emptyList()
                }

                val exercises = w.exercisesByGroup.flatMap { group ->
                    group.exercises.map { workoutExercise ->
                        val exerciseInfo = exerciseDataMap[workoutExercise.exerciseId]
                        val mGroupId = group.muscleGroupId
                        val mGroupName = muscleGroupsMap[mGroupId]?.name ?: ""

                        ExerciseProgressState(
                            workoutExerciseId = workoutExercise.id,
                            exerciseId = workoutExercise.exerciseId,
                            name = exerciseInfo?.name ?: "",
                            muscleGroupId = mGroupId,
                            muscleGroupName = mGroupName,
                            unit = workoutExercise.sets.firstOrNull()?.unit ?: MeasurementUnit.WEIGHT,
                            sets = workoutExercise.sets.map { set ->
                                SetProgressState(
                                    setNumber = set.setNumber,
                                    weight = set.load,
                                    reps = set.reps,
                                    time = set.time,
                                    distance = set.distance,
                                    isDone = completedSets.any {
                                        it.workoutExerciseId == workoutExercise.id && it.setNumber == set.setNumber
                                    }
                                )
                            }
                        )
                    }
                }

                _uiState.update { it.copy(workoutTitle = w.name, exercises = exercises, isLoading = false) }
            }
        }
    }

    private fun startOrResumeTimer() {
        viewModelScope.launch {
            val activeSession = getActiveWorkoutSessionUseCase.getSync()
            val startTime = if (activeSession?.workout?.id == workoutId) {
                activeSession.startTime
            } else {
                val now = Clock.System.now().toEpochMilliseconds()
                tracker.trackWorkoutSessionStarted(workoutId)
                startWorkoutSessionUseCase(workoutId, now)
                now
            }

            while (true) {
                val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
                val cappedElapsed = elapsed.coerceAtMost(MAX_WORKOUT_DURATION_MILLIS)
                _uiState.update { it.copy(elapsedTime = formatElapsedTime(cappedElapsed)) }
                delay(1000)
            }
        }
    }

    companion object {
        private const val MAX_WORKOUT_DURATION_MILLIS = 5L * 3600 * 1000 // 5 hours
    }

    private fun formatElapsedTime(millis: Long): String {
        val totalSeconds = (millis / 1000).toInt()
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        val hStr = hours.toString().padStart(2, '0')
        val mStr = minutes.toString().padStart(2, '0')
        val sStr = seconds.toString().padStart(2, '0')
        return "$hStr:$mStr:$sStr"
    }

    fun toggleSetDone(workoutExerciseId: String, setNumber: Int) {
        _uiState.update { currentState ->
            val updatedExercises = currentState.exercises.map { exercise ->
                if (exercise.workoutExerciseId == workoutExerciseId) {
                    val updatedSets = exercise.sets.map { set ->
                        if (set.setNumber == setNumber) {
                            val newDoneState = !set.isDone
                            if (newDoneState) {
                                tracker.trackSetCompleted(workoutId, exercise.exerciseId, setNumber)
                            }
                            set.copy(isDone = newDoneState)
                        } else {
                            set
                        }
                    }
                    exercise.copy(sets = updatedSets)
                } else {
                    exercise
                }
            }
            currentState.copy(exercises = updatedExercises)
        }
        persistenceTrigger.tryEmit(Unit)
    }

    private suspend fun persistCompletedSets() {
        val completedSets = _uiState.value.exercises.flatMap { exercise ->
            exercise.sets.filter { it.isDone }.map { set ->
                CompletedSet(workoutExerciseId = exercise.workoutExerciseId, setNumber = set.setNumber)
            }
        }
        updateCompletedSetsUseCase(completedSets)
    }

    fun onFinishClick() {
        _uiState.update { it.copy(showFinishDialog = true) }
    }

    fun onDismissFinishDialog() {
        _uiState.update { it.copy(showFinishDialog = false) }
    }

    fun onCancelWorkoutClick() {
        _uiState.update { it.copy(showCancelDialog = true) }
    }

    fun onDismissCancelDialog() {
        _uiState.update { it.copy(showCancelDialog = false) }
    }

    fun onConfirmCancelWorkout() {
        tracker.trackWorkoutSessionDiscarded(workoutId)
        viewModelScope.launch {
            clearWorkoutSessionUseCase()
            _uiState.update { it.copy(showCancelDialog = false, workoutNotFinished = true) }
        }
    }

    fun onConfirmFinish() {
        tracker.trackWorkoutFinished(workoutId)
        viewModelScope.launch {
            val workout = workoutDomain ?: return@launch
            val userId = getUserIdUseCase().firstOrNull() ?: AppConstants.DEFAULT_USER_ID
            val workoutDoneId = randomUuid()

            val allWorkoutExercises = workout.exercisesByGroup.flatMap { it.exercises }

            val doneExercises = _uiState.value.exercises.mapNotNull { exercise ->
                val doneSets = exercise.sets.filter { it.isDone }.map { set ->
                    ExerciseSet(
                        id = exercise.exerciseId,
                        exerciseName = exercise.name,
                        workoutExerciseId = exercise.workoutExerciseId,
                        setNumber = set.setNumber,
                        reps = set.reps,
                        load = set.weight,
                        unit = exercise.unit,
                        time = set.time,
                        distance = set.distance
                    )
                }
                if (doneSets.isEmpty()) {
                    null
                } else {
                    val totalSetsPlanned = allWorkoutExercises.find { it.id == exercise.workoutExerciseId }?.sets?.size ?: 0

                    WorkoutExercise(
                        id = exercise.workoutExerciseId,
                        exerciseId = exercise.exerciseId,
                        muscleGroupId = exercise.muscleGroupId,
                        sets = doneSets,
                        totalSets = totalSetsPlanned
                    )
                }
            }

            val exercisesByGroup = workout.exercisesByGroup.mapNotNull { group ->
                val groupExercises = doneExercises.filter { de ->
                    group.exercises.any { ge -> ge.id == de.id }
                }.mapIndexed { index, de ->
                    de.copy(orderIndex = index)
                }
                
                if (groupExercises.isNotEmpty()) {
                    group.copy(exercises = groupExercises)
                } else {
                    null
                }
            }.mapIndexed { index, group -> 
                group.copy(orderIndex = index)
            }

            val workoutDone = WorkoutDone(
                id = workoutDoneId,
                userId = userId,
                name = workout.name,
                date = DateMapper.formatDateUtc(Clock.System.now().toEpochMilliseconds()),
                exercisesByGroup = exercisesByGroup,
                time = _uiState.value.elapsedTime
            )

            saveWorkoutDoneUseCase(userId, workoutDone)
            clearWorkoutSessionUseCase()

            _uiState.update { it.copy(
                showFinishDialog = false, 
                workoutCompleted = true,
                workoutDoneId = workoutDoneId
            ) }
        }
    }
}
