package com.guaracode.evofit.domain.usecase

import com.guaracode.evofit.domain.model.ExerciseCategory
import com.guaracode.evofit.domain.model.StrengthGain
import com.guaracode.evofit.domain.model.WorkoutDone

interface GetStrengthGainsUseCase {
    operator fun invoke(history: List<WorkoutDone>): List<StrengthGain>?
}

class GetStrengthGainsUseCaseImpl : GetStrengthGainsUseCase {
    override fun invoke(history: List<WorkoutDone>): List<StrengthGain>? {
        val exercisesLoads = mutableMapOf<String, MutableList<Double>>()
        val exerciseNames = mutableMapOf<String, String>()

        history.forEach { workout ->
            workout.exercisesByGroup.forEach { group ->
                if (group.muscleGroup?.category == ExerciseCategory.STRENGTH) {
                    group.exercises.forEach { exercise ->
                        val maxLoad = exercise.sets.maxOfOrNull { it.load } ?: 0.0
                        if (maxLoad > 0) {
                            exercisesLoads.getOrPut(exercise.exerciseId) { mutableListOf() }.add(maxLoad)
                            exerciseNames.getOrPut(exercise.exerciseId) { 
                                exercise.sets.firstOrNull()?.exerciseName ?: "Exercício" 
                            }
                        }
                    }
                }
            }
        }

        val strengthGainsList = mutableListOf<StrengthGain>()

        exercisesLoads.forEach { (exerciseId, loads) ->
            if (loads.size >= 3) {
                val sortedLoads = loads.sorted()
                val secondLowest = sortedLoads[1]
                val secondHighest = sortedLoads[sortedLoads.size - 2]
                
                val gainKg = secondHighest - secondLowest
                if (gainKg > 0) {
                    strengthGainsList.add(
                        StrengthGain(
                            exerciseName = exerciseNames[exerciseId] ?: "Exercício",
                            gainKg = gainKg
                        )
                    )
                }
            }
        }

        return if (strengthGainsList.isEmpty()) null 
               else strengthGainsList.sortedByDescending { it.gainKg }.take(3)
    }
}
