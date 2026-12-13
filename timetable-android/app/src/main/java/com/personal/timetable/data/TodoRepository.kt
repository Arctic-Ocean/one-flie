package com.personal.timetable.data

import android.content.Context
import androidx.room.withTransaction
import com.personal.timetable.alarm.AlarmScheduler
import com.personal.timetable.domain.DayItem
import com.personal.timetable.domain.GoalItem
import com.personal.timetable.domain.Schedule
import com.personal.timetable.domain.buildDay
import com.personal.timetable.domain.buildGoals
import com.personal.timetable.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.LocalDateTime

class TodoRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val alarms: AlarmScheduler,
) {
    private val todoDao = db.todoDao()
    private val categoryDao = db.categoryDao()

    fun observeDay(day: LocalDate): Flow<List<DayItem>> =
        combine(
            todoDao.observeScheduleCandidates(day),
            todoDao.observeCompletions(day),
            categoryDao.observeAll(),
        ) { todos, completions, categories -> buildDay(day, todos, completions, categories) }

    suspend fun loadDay(day: LocalDate): List<DayItem> =
        buildDay(day, todoDao.scheduleCandidates(day), todoDao.completions(day), categoryDao.all())

    fun observeGoals(): Flow<List<GoalItem>> =
        combine(
            todoDao.observeGoals(),
            todoDao.observeGoalCompletions(),
            categoryDao.observeAll(),
        ) { goals, completions, categories -> buildGoals(goals, completions, categories) }

    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    suspend fun categories(): List<CategoryEntity> = categoryDao.all()

    suspend fun get(id: Long): TodoEntity? = todoDao.get(id)

    suspend fun alarmsFor(todoId: Long): List<AlarmEntity> = todoDao.alarmsFor(todoId)

    suspend fun alarm(id: Long): AlarmEntity? = todoDao.alarm(id)

    suspend fun isDone(todoId: Long, day: LocalDate): Boolean = todoDao.isDone(todoId, day)

    /** 할 일 저장 + 알림 다시 예약 + 위젯 갱신 */
    suspend fun save(todo: TodoEntity, alarmMinutes: List<Int>): Long {
        if (todo.id != 0L) todoDao.alarmsFor(todo.id).forEach { alarms.cancel(it.id) }
        val id = db.withTransaction {
            val id = if (todo.id == 0L) todoDao.insert(todo) else todo.id.also { todoDao.update(todo) }
            todoDao.deleteAlarms(id)
            todoDao.insertAlarms(alarmMinutes.distinct().sorted().map { AlarmEntity(todoId = id, minutesBefore = it) })
            id
        }
        scheduleAlarmsFor(id)
        WidgetUpdater.update(context)
        return id
    }

    suspend fun delete(id: Long) {
        todoDao.alarmsFor(id).forEach { alarms.cancel(it.id) }
        todoDao.delete(id)
        WidgetUpdater.update(context)
    }

    suspend fun setDone(todoId: Long, day: LocalDate, done: Boolean) {
        if (done) todoDao.insertCompletion(CompletionEntity(todoId, day)) else todoDao.deleteCompletion(todoId, day)
        WidgetUpdater.update(context)
    }

    suspend fun scheduleAlarmsFor(todoId: Long) {
        val todo = todoDao.get(todoId) ?: return
        val now = LocalDateTime.now()
        todoDao.alarmsFor(todoId).forEach { alarm ->
            val trigger = Schedule.nextTrigger(todo, alarm.minutesBefore, now)
            if (trigger == null) alarms.cancel(alarm.id) else alarms.schedule(alarm.id, trigger)
        }
    }

    /** 재부팅·시간 변경 후 모든 알림을 다시 예약합니다. */
    suspend fun rescheduleAll() {
        todoDao.all().forEach { scheduleAlarmsFor(it.id) }
    }
}
