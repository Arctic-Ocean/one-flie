package com.personal.timetable.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.personal.timetable.data.CategoryEntity
import com.personal.timetable.data.PlanLevel
import com.personal.timetable.data.RepeatType
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.data.TodoRepository
import com.personal.timetable.data.TodoType
import com.personal.timetable.domain.Schedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class EditorState(
    val loaded: Boolean = false,
    val id: Long = 0,
    val title: String = "",
    val memo: String = "",
    val type: TodoType = TodoType.SCHEDULE,
    val level: PlanLevel = PlanLevel.WEEK,
    val date: LocalDate = LocalDate.now(),
    val hasTime: Boolean = true,
    val start: Int = 9 * 60,
    val end: Int = 10 * 60,
    val repeatType: RepeatType = RepeatType.NONE,
    val repeatDays: Int = 0,
    val categoryId: Long? = null,
    val alarms: List<Int> = listOf(10),
    val parentId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val error: String? = null,
    val finished: Boolean = false,
) {
    val isNew: Boolean get() = id == 0L
    /** 알림이 09:00 기준인지 (시간 미정 일정, 기한 목표) */
    val anchoredAtNine: Boolean get() = type == TodoType.GOAL || !hasTime
}

class EditorViewModel(
    private val repo: TodoRepository,
    private val todoId: Long,
    initialDate: LocalDate,
) : ViewModel() {
    private val _state = MutableStateFlow(newState(initialDate))
    val state: StateFlow<EditorState> = _state.asStateFlow()

    val categories: StateFlow<List<CategoryEntity>> =
        repo.observeCategories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val firstCategory = repo.categories().firstOrNull()?.id
            if (todoId == 0L) {
                _state.update { it.copy(loaded = true, categoryId = it.categoryId ?: firstCategory) }
                return@launch
            }
            val todo = repo.get(todoId)
            if (todo == null) {
                _state.update { it.copy(loaded = true, finished = true) }
                return@launch
            }
            val alarms = repo.alarmsFor(todoId).map { it.minutesBefore }
            _state.value = EditorState(
                loaded = true,
                id = todo.id,
                title = todo.title,
                memo = todo.memo,
                type = todo.type,
                level = if (todo.type == TodoType.GOAL) todo.level else PlanLevel.WEEK,
                date = todo.date,
                hasTime = todo.startMinute != null,
                start = todo.startMinute ?: 9 * 60,
                end = todo.endMinute ?: ((todo.startMinute ?: (9 * 60)) + 60),
                repeatType = todo.repeatType,
                repeatDays = todo.repeatDays,
                categoryId = todo.categoryId ?: firstCategory,
                alarms = alarms,
                parentId = todo.parentId,
                createdAt = todo.createdAt,
            )
        }
    }

    private fun newState(date: LocalDate): EditorState {
        val now = LocalTime.now()
        val start = if (date == LocalDate.now() && now.hour < 23) (now.hour + 1) * 60 else 9 * 60
        return EditorState(date = date, start = start, end = start + 60)
    }

    fun edit(transform: (EditorState) -> EditorState) {
        _state.update { transform(it).copy(error = null) }
    }

    fun setStart(minute: Int) = edit {
        val length = (it.end - it.start).coerceAtLeast(30)
        it.copy(start = minute, end = (minute + length).coerceAtMost(24 * 60))
    }

    /** 00:00을 고르면 24:00(자정)으로 봅니다. */
    fun setEnd(minute: Int) = edit { it.copy(end = if (minute == 0) 24 * 60 else minute) }

    fun toggleDay(bit: Int) = edit { it.copy(repeatDays = it.repeatDays xor bit) }

    fun addAlarm(minutes: Int) = edit { s ->
        if (minutes < 0 || minutes in s.alarms) s else s.copy(alarms = (s.alarms + minutes).sorted())
    }

    fun removeAlarm(minutes: Int) = edit { it.copy(alarms = it.alarms - minutes) }

    fun save() {
        val s = _state.value
        val title = s.title.trim()
        when {
            title.isEmpty() -> {
                _state.update { it.copy(error = "제목을 입력해 주세요") }
                return
            }
            s.type == TodoType.SCHEDULE && s.hasTime && s.end <= s.start -> {
                _state.update { it.copy(error = "끝나는 시간이 시작 시간보다 늦어야 해요") }
                return
            }
        }
        val schedule = s.type == TodoType.SCHEDULE
        val repeatType = if (schedule) s.repeatType else RepeatType.NONE
        val repeatDays = when {
            repeatType != RepeatType.WEEKLY -> 0
            s.repeatDays == 0 -> Schedule.dayBit(s.date.dayOfWeek)
            else -> s.repeatDays
        }
        val todo = TodoEntity(
            id = s.id,
            title = title,
            memo = s.memo.trim(),
            type = s.type,
            level = if (schedule) PlanLevel.DAY else s.level,
            date = s.date,
            startMinute = if (schedule && s.hasTime) s.start else null,
            endMinute = if (schedule && s.hasTime) s.end else null,
            repeatType = repeatType,
            repeatDays = repeatDays,
            categoryId = s.categoryId,
            parentId = s.parentId,
            createdAt = s.createdAt,
        )
        viewModelScope.launch {
            repo.save(todo, s.alarms)
            _state.update { it.copy(finished = true) }
        }
    }

    fun delete() {
        val id = _state.value.id
        if (id == 0L) return
        viewModelScope.launch {
            repo.delete(id)
            _state.update { it.copy(finished = true) }
        }
    }

    companion object {
        fun factory(repo: TodoRepository, todoId: Long, date: LocalDate) = viewModelFactory {
            initializer { EditorViewModel(repo, todoId, date) }
        }
    }
}
