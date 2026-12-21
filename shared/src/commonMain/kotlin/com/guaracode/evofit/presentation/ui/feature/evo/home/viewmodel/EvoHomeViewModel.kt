package com.guaracode.evofit.presentation.ui.feature.evo.home.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guaracode.evofit.domain.model.EvoPeriod
import com.guaracode.evofit.domain.usecase.GetEvoHomeSummaryUseCase
import com.guaracode.evofit.domain.usecase.GetMonthlyTrainingCalendarUseCase
import com.guaracode.evofit.domain.usecase.GetUserIdUseCase
import com.guaracode.evofit.presentation.model.MuscleEvolutionUIModel
import com.guaracode.evofit.presentation.model.StrengthGainUIModel
import com.guaracode.evofit.presentation.ui.feature.evo.home.state.EvoHomeUiState
import com.guaracode.evofit.presentation.ui.feature.evo.home.tracking.EvoHomeTracker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.*

@OptIn(ExperimentalCoroutinesApi::class)
class EvoHomeViewModel(
    private val getUserIdUseCase: GetUserIdUseCase,
    private val getEvoHomeSummaryUseCase: GetEvoHomeSummaryUseCase,
    private val getMonthlyTrainingCalendarUseCase: GetMonthlyTrainingCalendarUseCase,
    private val tracker: EvoHomeTracker
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(EvoPeriod.LAST_90_DAYS)
    
    private val today = Clock.System.now().toLocalDateTime(TimeZone.UTC).date
    private val _selectedYear = MutableStateFlow(today.year)
    private val _selectedMonth = MutableStateFlow(today.monthNumber)

    val uiState: StateFlow<EvoHomeUiState> = combine(
        _selectedPeriod,
        _selectedYear,
        _selectedMonth,
        getUserIdUseCase()
    ) { period, year, month, userId ->
        Quad(period, year, month, userId)
    }.flatMapLatest { (period, year, month, userId) ->
        if (userId.isNullOrEmpty()) {
            flowOf(EvoHomeUiState(selectedPeriod = period, isLoading = false))
        } else {
            combine(
                getEvoHomeSummaryUseCase(userId, period),
                getMonthlyTrainingCalendarUseCase(userId, year, month)
            ) { summary, monthlySummary ->
                EvoHomeUiState(
                    isLoading = false,
                    selectedPeriod = period,
                    strengthGains = summary.strengthGains?.map {
                        StrengthGainUIModel(exerciseName = it.exerciseName, gainKg = it.gainKg)
                    },
                    mostEvolvedMuscle = summary.mostEvolvedMuscle?.let {
                        MuscleEvolutionUIModel(
                            muscleGroupName = it.muscleGroupName,
                            evolutionPercentage = it.evolutionPercentage
                        )
                    },
                    workoutsCount = summary.workoutsCount,
                    leastTrainedGroup = summary.leastTrainedGroup,
                    kmPerWeek = summary.kmPerWeek,
                    averageWorkoutTime = summary.averageWorkoutTime,
                    monthlyTrainingSummary = monthlySummary
                )
            }
        }
    }
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EvoHomeUiState(isLoading = true)
    )

    fun onPeriodSelected(period: EvoPeriod) {
        tracker.trackPeriodSelected(period.name)
        _selectedPeriod.value = period
    }

    fun onPreviousMonthClicked() {
        val currentYear = _selectedYear.value
        val currentMonth = _selectedMonth.value
        if (currentMonth > 1) {
            _selectedMonth.value = currentMonth - 1
        } else {
            _selectedYear.value = currentYear - 1
            _selectedMonth.value = 12
        }
    }

    fun onNextMonthClicked() {
        val currentYear = _selectedYear.value
        val currentMonth = _selectedMonth.value
        if (currentMonth < 12) {
            _selectedMonth.value = currentMonth + 1
        } else {
            _selectedYear.value = currentYear + 1
            _selectedMonth.value = 1
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
