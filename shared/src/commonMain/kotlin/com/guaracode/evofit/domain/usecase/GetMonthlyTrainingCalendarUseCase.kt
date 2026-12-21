package com.guaracode.evofit.domain.usecase

import com.guaracode.evofit.core.common.DateMapper
import com.guaracode.evofit.domain.model.MonthlyTrainingSummary
import com.guaracode.evofit.domain.model.WorkoutDone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.*

interface GetMonthlyTrainingCalendarUseCase {
    operator fun invoke(userId: String, year: Int? = null, month: Int? = null): Flow<MonthlyTrainingSummary>
}

class GetMonthlyTrainingCalendarUseCaseImpl(
    private val getWorkoutDoneHistoryUseCase: GetWorkoutDoneHistoryUseCase
) : GetMonthlyTrainingCalendarUseCase {

    override fun invoke(userId: String, year: Int?, month: Int?): Flow<MonthlyTrainingSummary> {
        val today = Clock.System.now().toLocalDateTime(TimeZone.UTC).date
        val currentYear = today.year
        val currentMonth = today.monthNumber

        val targetYear = year ?: currentYear
        val targetMonth = month ?: currentMonth

        return getWorkoutDoneHistoryUseCase(userId, 1000).map { workouts ->
            calculateSummary(workouts, targetYear, targetMonth, currentYear, currentMonth)
        }
    }

    private fun calculateSummary(
        workouts: List<WorkoutDone>,
        targetYear: Int,
        targetMonth: Int,
        currentYear: Int,
        currentMonth: Int
    ): MonthlyTrainingSummary {
        val parsedWorkouts = workouts.mapNotNull { workout ->
            val millis = DateMapper.parseDateUtc(workout.date) ?: return@mapNotNull null
            Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC).date
        }

        val firstDayOfTarget = LocalDate(targetYear, targetMonth, 1)
        val daysInMonth = when (targetMonth) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(targetYear)) 29 else 28
            else -> 30
        }

        val isoDayNum = firstDayOfTarget.dayOfWeek.isoDayNumber // 1 (Mon) to 7 (Sun)
        val firstDayOfWeekIndex = if (isoDayNum == 7) 0 else isoDayNum

        val targetMonthWorkouts = parsedWorkouts.filter { it.year == targetYear && it.monthNumber == targetMonth }
        val trainedDays = targetMonthWorkouts.map { it.dayOfMonth }.toSet()
        val totalTrainedCount = trainedDays.size

        // Previous month calculation
        val prevMonthDate = firstDayOfTarget.minus(1, DateTimeUnit.MONTH)
        val prevYear = prevMonthDate.year
        val prevMonthNumber = prevMonthDate.monthNumber
        val prevMonthWorkouts = parsedWorkouts.filter { it.year == prevYear && it.monthNumber == prevMonthNumber }
        val prevTrainedDaysCount = prevMonthWorkouts.map { it.dayOfMonth }.toSet().size
        val comparison = totalTrainedCount - prevTrainedDaysCount

        // Navigation bounds (max 2 months prior)
        val currentTotalMonths = currentYear * 12 + currentMonth
        val targetTotalMonths = targetYear * 12 + targetMonth
        val minTotalMonths = currentTotalMonths - 2

        val canNavigatePrevious = targetTotalMonths > minTotalMonths
        val canNavigateNext = targetTotalMonths < currentTotalMonths

        val monthName = getMonthName(targetMonth)
        val monthTitle = monthName

        return MonthlyTrainingSummary(
            year = targetYear,
            month = targetMonth,
            monthTitle = monthTitle,
            trainedDays = trainedDays,
            totalTrainedCount = totalTrainedCount,
            comparisonVsPreviousMonth = comparison,
            canNavigatePrevious = canNavigatePrevious,
            canNavigateNext = canNavigateNext,
            daysInMonth = daysInMonth,
            firstDayOfWeek = firstDayOfWeekIndex
        )
    }

    private fun isLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    private fun getMonthName(monthNumber: Int): String {
        return when (monthNumber) {
            1 -> "jan"
            2 -> "fev"
            3 -> "mar"
            4 -> "abr"
            5 -> "mai"
            6 -> "jun"
            7 -> "jul"
            8 -> "ago"
            9 -> "set"
            10 -> "out"
            11 -> "nov"
            12 -> "dez"
            else -> ""
        }
    }
}
