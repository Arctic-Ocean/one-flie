package com.personal.timetable.domain

import com.personal.timetable.data.RepeatType
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.data.TodoType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** 반복 규칙과 알림 시각 계산. 안드로이드에 의존하지 않아 단위 테스트할 수 있습니다. */
object Schedule {
    /** 시간 미정 일정과 기한 목표의 알림 기준 시각 (09:00) */
    const val DEFAULT_ANCHOR_MINUTE = 9 * 60

    fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun occursOn(todo: TodoEntity, day: LocalDate): Boolean {
        if (todo.type == TodoType.GOAL) return todo.date == day
        if (day.isBefore(todo.date)) return false
        return when (todo.repeatType) {
            RepeatType.NONE -> todo.date == day
            RepeatType.DAILY -> true
            RepeatType.WEEKLY -> (todo.repeatDays and dayBit(day.dayOfWeek)) != 0
            RepeatType.MONTHLY -> day.dayOfMonth == todo.date.dayOfMonth
        }
    }

    fun anchorMinute(todo: TodoEntity): Int =
        if (todo.type == TodoType.SCHEDULE) todo.startMinute ?: DEFAULT_ANCHOR_MINUTE else DEFAULT_ANCHOR_MINUTE

    data class Trigger(val occurrence: LocalDate, val at: LocalDateTime)

    /** now 이후 처음으로 울려야 할 알림. 없으면 null. */
    fun nextTrigger(todo: TodoEntity, minutesBefore: Int, now: LocalDateTime): Trigger? {
        val anchor = anchorMinute(todo)
        fun triggerFor(day: LocalDate) = day.atStartOfDay().plusMinutes((anchor - minutesBefore).toLong())

        if (todo.type == TodoType.GOAL || todo.repeatType == RepeatType.NONE) {
            val at = triggerFor(todo.date)
            return if (at.isAfter(now)) Trigger(todo.date, at) else null
        }
        var day = maxOf(now.toLocalDate(), todo.date)
        val limit = day.plusDays(400L + minutesBefore / 1440)
        while (!day.isAfter(limit)) {
            if (occursOn(todo, day)) {
                val at = triggerFor(day)
                if (at.isAfter(now)) return Trigger(day, at)
            }
            day = day.plusDays(1)
        }
        return null
    }
}
