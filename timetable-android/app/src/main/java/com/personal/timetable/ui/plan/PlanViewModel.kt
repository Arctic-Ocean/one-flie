package com.personal.timetable.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.personal.timetable.TimetableApp
import com.personal.timetable.data.AppSettings
import com.personal.timetable.data.SettingsRepository
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.data.TodoRepository
import com.personal.timetable.domain.DayItem
import com.personal.timetable.domain.PlanData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlanState(val plan: PlanData? = null, val settings: AppSettings = AppSettings())

/** 주간·월간·연간·기록 탭이 함께 쓰는 데이터 */
class PlanViewModel(private val repo: TodoRepository, settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<PlanState> =
        combine(repo.observePlan(), settings.settings) { p, s -> PlanState(p, s) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanState())

    fun toggleGoal(goal: TodoEntity, done: Boolean) {
        viewModelScope.launch { repo.setDone(goal.id, goal.date, !done) }
    }

    fun toggleItem(item: DayItem) {
        viewModelScope.launch { repo.setDone(item.id, item.date, !item.done) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TimetableApp
                PlanViewModel(app.container.repository, app.container.settings)
            }
        }
    }
}
