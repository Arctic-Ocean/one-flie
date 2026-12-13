package com.personal.timetable.domain

import com.personal.timetable.data.CategoryEntity
import com.personal.timetable.data.CompletionEntity
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.data.TodoType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

const val FALLBACK_COLOR = 0xFF8A8A8AL

/** 어느 하루에 나타나는 일정 한 건 (반복 일정이면 그날의 회차) */
data class DayItem(
    val todo: TodoEntity,
    val date: LocalDate,
    val done: Boolean,
    val color: Long,
) {
    val id: Long get() = todo.id
    val title: String get() = todo.title
    val timed: Boolean get() = todo.startMinute != null
    val startMin: Int get() = todo.startMinute ?: 0
    val endMin: Int
        get() {
            val start = startMin
            val end = todo.endMinute ?: (start + 60)
            return if (end > start) end.coerceAtMost(24 * 60) else (start + 30).coerceAtMost(24 * 60)
        }
}

data class GoalItem(
    val todo: TodoEntity,
    val done: Boolean,
    val color: Long,
)

fun buildDay(
    day: LocalDate,
    todos: List<TodoEntity>,
    completions: List<CompletionEntity>,
    categories: List<CategoryEntity>,
): List<DayItem> {
    val doneIds = completions.filter { it.date == day }.map { it.todoId }.toSet()
    val colors = categories.associate { it.id to it.color }
    return todos
        .filter { it.type == TodoType.SCHEDULE && Schedule.occursOn(it, day) }
        .map { DayItem(it, day, it.id in doneIds, colors[it.categoryId] ?: FALLBACK_COLOR) }
        .sortedWith(compareBy<DayItem>({ !it.timed }, { it.startMin }, { it.todo.createdAt }))
}

fun buildGoals(
    goals: List<TodoEntity>,
    completions: List<CompletionEntity>,
    categories: List<CategoryEntity>,
): List<GoalItem> {
    val done = completions.map { it.todoId to it.date }.toSet()
    val colors = categories.associate { it.id to it.color }
    return goals.map { GoalItem(it, (it.id to it.date) in done, colors[it.categoryId] ?: FALLBACK_COLOR) }
}

object Format {
    private val korean = Locale.KOREAN
    private val dayFull = DateTimeFormatter.ofPattern("M월 d일 EEEE", korean)
    private val dayShort = DateTimeFormatter.ofPattern("M월 d일 (E)", korean)

    fun minute(m: Int): String = "%02d:%02d".format(m / 60, m % 60)

    fun range(item: DayItem): String = "${minute(item.startMin)}–${minute(item.endMin)}"

    fun dateFull(d: LocalDate): String = d.format(dayFull)

    fun dateShort(d: LocalDate): String = d.format(dayShort)

    fun relativeTitle(d: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, d)) {
        0L -> "오늘"
        -1L -> "어제"
        1L -> "내일"
        else -> d.format(DateTimeFormatter.ofPattern("M월 d일", korean))
    }

    fun dDay(due: LocalDate, today: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(today, due)
        return when {
            diff == 0L -> "D-day"
            diff > 0 -> "D-$diff"
            else -> "D+${-diff}"
        }
    }

    fun duration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "${m}분"
            m == 0 -> "${h}시간"
            else -> "${h}시간 ${m}분"
        }
    }

    private fun span(minutes: Int): String = when {
        minutes % 1440 == 0 -> "${minutes / 1440}일"
        minutes >= 1440 -> "${minutes / 1440}일 ${duration(minutes % 1440)}"
        else -> duration(minutes)
    }

    /** 편집 화면의 알림 칩 문구 */
    fun alarmChip(minutesBefore: Int, anchoredAtNine: Boolean): String = when {
        anchoredAtNine && minutesBefore == 0 -> "당일 09:00"
        anchoredAtNine && minutesBefore % 1440 == 0 -> "${minutesBefore / 1440}일 전 09:00"
        anchoredAtNine -> "09:00 기준 ${span(minutesBefore)} 전"
        minutesBefore == 0 -> "정시"
        else -> "${span(minutesBefore)} 전"
    }

    /** 알림 본문 문구 */
    fun alarmBody(todo: TodoEntity, occurrence: LocalDate, minutesBefore: Int): String {
        if (todo.type == TodoType.GOAL) {
            val left = if (minutesBefore == 0) "오늘이 기한이에요" else "기한까지 ${span(minutesBefore)} 남았어요"
            return "$left · ${dateShort(todo.date)}까지"
        }
        val start = todo.startMinute ?: return if (minutesBefore < 1440) "오늘 할 일이에요" else "${dateShort(occurrence)} 할 일이에요"
        val end = todo.endMinute
        val time = if (end != null) "${minute(start)}–${minute(end)}" else minute(start)
        val lead = if (minutesBefore == 0) "지금 시작" else "${span(minutesBefore)} 후 시작"
        return "$lead · $time"
    }
}
