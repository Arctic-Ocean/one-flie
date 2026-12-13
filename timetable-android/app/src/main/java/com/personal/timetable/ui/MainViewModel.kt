package com.personal.timetable.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.personal.timetable.TimetableApp
import com.personal.timetable.data.CarryChoice
import com.personal.timetable.data.Carryover
import com.personal.timetable.data.CarryoverPolicy
import com.personal.timetable.data.SettingsRepository
import com.personal.timetable.domain.DayItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 앱을 열 때마다 "어제 못 끝낸 일"을 물어볼지 확인합니다. */
class MainViewModel(private val carryover: Carryover, private val settings: SettingsRepository) : ViewModel() {
    private val _pending = MutableStateFlow<List<DayItem>>(emptyList())
    val pending: StateFlow<List<DayItem>> = _pending.asStateFlow()

    /** "나중에"를 누른 날. 그날은 다시 묻지 않습니다 (앱을 새로 켜면 다시 물어요). */
    private var laterOn: LocalDate? = null
    private var checking = false

    fun check() {
        val today = LocalDate.now()
        if (checking || laterOn == today) return
        checking = true
        viewModelScope.launch {
            try {
                _pending.value = carryover.pending(today)
            } finally {
                checking = false
            }
        }
    }

    fun apply(choices: Map<DayItem, CarryChoice>, alwaysToday: Boolean) {
        _pending.value = emptyList()
        viewModelScope.launch {
            if (alwaysToday) settings.setCarryover(CarryoverPolicy.AUTO_TODAY)
            carryover.resolve(choices)
        }
    }

    fun later() {
        laterOn = LocalDate.now()
        _pending.value = emptyList()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TimetableApp
                MainViewModel(app.container.carryover, app.container.settings)
            }
        }
    }
}
