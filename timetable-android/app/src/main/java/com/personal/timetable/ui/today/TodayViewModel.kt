package com.personal.timetable.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.personal.timetable.TimetableApp
import com.personal.timetable.data.TodoRepository
import com.personal.timetable.domain.DayItem
import com.personal.timetable.domain.GoalItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class ViewMode { TIMELINE, RING }

data class TodayUiState(
    val date: LocalDate = LocalDate.now(),
    val items: List<DayItem> = emptyList(),
    val goals: List<GoalItem> = emptyList(),
    val mode: ViewMode = ViewMode.TIMELINE,
    val loaded: Boolean = false,
) {
    val timed: List<DayItem> get() = items.filter { it.timed }
    val untimed: List<DayItem> get() = items.filter { !it.timed }
    val doneCount: Int get() = items.count { it.done }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val repo: TodoRepository) : ViewModel() {
    private val date = MutableStateFlow(LocalDate.now())
    private val mode = MutableStateFlow(ViewMode.TIMELINE)

    private val day = date.flatMapLatest { d -> repo.observeDay(d).map { d to it } }

    val state: StateFlow<TodayUiState> =
        combine(day, repo.observeGoals(), mode) { (d, items), goals, m ->
            val today = LocalDate.now()
            TodayUiState(
                date = d,
                items = items,
                // 열린 목표 + 아직 기한이 지나지 않은 완료 목표만 보여줍니다.
                goals = goals.filter { !it.done || !it.todo.date.isBefore(today) }
                    .sortedWith(compareBy({ it.done }, { it.todo.date })),
                mode = m,
                loaded = true,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun shiftDay(days: Long) {
        date.value = date.value.plusDays(days)
    }

    fun goToday() {
        date.value = LocalDate.now()
    }

    fun setMode(m: ViewMode) {
        mode.value = m
    }

    fun toggle(item: DayItem) {
        viewModelScope.launch { repo.setDone(item.id, item.date, !item.done) }
    }

    fun toggleGoal(goal: GoalItem) {
        viewModelScope.launch { repo.setDone(goal.todo.id, goal.todo.date, !goal.done) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TimetableApp
                TodayViewModel(app.container.repository)
            }
        }
    }
}
