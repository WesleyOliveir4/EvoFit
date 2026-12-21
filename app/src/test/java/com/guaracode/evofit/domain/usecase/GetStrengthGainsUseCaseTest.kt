package com.guaracode.evofit.domain.usecase

import com.guaracode.evofit.domain.model.ExerciseCategory
import com.guaracode.evofit.domain.model.ExerciseSet
import com.guaracode.evofit.domain.model.MuscleGroup
import com.guaracode.evofit.domain.model.MuscleGroupType
import com.guaracode.evofit.domain.model.WorkoutDone
import com.guaracode.evofit.domain.model.WorkoutExercise
import com.guaracode.evofit.domain.model.WorkoutGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GetStrengthGainsUseCaseTest {

    private val useCase = GetStrengthGainsUseCaseImpl()

    @Test
    fun `when exercise has fewer than 3 records, strength gains should be null`() {
        val mg = MuscleGroup("1", "Peito", MuscleGroupType.CHEST, ExerciseCategory.STRENGTH)
        val history = (1..2).map { i ->
            WorkoutDone(
                id = "$i",
                exercisesByGroup = listOf(
                    WorkoutGroup(
                        muscleGroupId = "1",
                        muscleGroup = mg,
                        exercises = listOf(
                            WorkoutExercise(
                                exerciseId = "ex1",
                                sets = listOf(ExerciseSet(exerciseName = "Supino", setNumber = 1, load = i * 10.0))
                            )
                        )
                    )
                )
            )
        }

        val result = useCase(history)

        assertNull(result)
    }

    @Test
    fun `when exercise has 3 or more records, should calculate strength gain using 2nd lowest and 2nd highest`() {
        val mg = MuscleGroup("1", "Peito", MuscleGroupType.CHEST, ExerciseCategory.STRENGTH)
        val loads = listOf(10.0, 20.0, 30.0, 40.0)
        val history = loads.mapIndexed { index, load ->
            WorkoutDone(
                id = "$index",
                exercisesByGroup = listOf(
                    WorkoutGroup(
                        muscleGroupId = "1",
                        muscleGroup = mg,
                        exercises = listOf(
                            WorkoutExercise(
                                exerciseId = "ex1",
                                sets = listOf(ExerciseSet(exerciseName = "Supino", setNumber = 1, load = load))
                            )
                        )
                    )
                )
            )
        }

        val result = useCase(history)

        assertNotNull(result)
        assertEquals(1, result?.size)
        assertEquals("Supino", result?.first()?.exerciseName)
        assertEquals(10.0, result?.first()?.gainKg ?: 0.0, 0.01)
    }

    @Test
    fun `when exercise gain is 0, should not include in strength gains`() {
        val mg = MuscleGroup("1", "Peito", MuscleGroupType.CHEST, ExerciseCategory.STRENGTH)
        val loads = listOf(20.0, 20.0, 20.0, 20.0)
        val history = loads.mapIndexed { index, load ->
            WorkoutDone(
                id = "$index",
                exercisesByGroup = listOf(
                    WorkoutGroup(
                        muscleGroupId = "1",
                        muscleGroup = mg,
                        exercises = listOf(
                            WorkoutExercise(
                                exerciseId = "ex1",
                                sets = listOf(ExerciseSet(exerciseName = "Supino", setNumber = 1, load = load))
                            )
                        )
                    )
                )
            )
        }

        val result = useCase(history)

        assertNull(result)
    }
}
