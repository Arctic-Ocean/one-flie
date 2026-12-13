package com.personal.timetable

import com.personal.timetable.data.CategoryEntity
import com.personal.timetable.data.CompletionEntity
import com.personal.timetable.data.RepeatType
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.data.TodoType
import com.personal.timetable.domain.Format
import com.personal.timetable.domain.Schedule
import com.personal.timetable.domain.buildDay
import com.personal.timetable.widget.WidgetSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ScheduleTest {
    private val sun = LocalDate.of(2026, 12, 13) // 일요일

    private fun todo(
        id: Long = 1,
        date: LocalDate = sun,
        start: Int? = 10 * 60,
        end: Int? = 11 * 60,
        repeat: RepeatType = RepeatType.NONE,
        days: Int = 0,
        type: TodoType = TodoType.SCHEDULE,
    ) = TodoEntity(
        id = id, title = "t$id", type = type, date = date, startMinute = start, endMinute = end,
        repeatType = repeat, repeatDays = days, createdAt = id,
    )

    @Test
    fun weeklyRepeatMatchesSelectedDaysOnly() {
        val t = todo(repeat = RepeatType.WEEKLY, days = Schedule.dayBit(DayOfWeek.TUESDAY) or Schedule.dayBit(DayOfWeek.THURSDAY))
        assertTrue(Schedule.occursOn(t, LocalDate.of(2026, 12, 15))) // 화
        assertTrue(Schedule.occursOn(t, LocalDate.of(2026, 12, 17))) // 목
        assertFalse(Schedule.occursOn(t, LocalDate.of(2026, 12, 16))) // 수
        assertFalse(Schedule.occursOn(t, LocalDate.of(2026, 12, 8))) // 시작일 이전
    }

    @Test
    fun monthlyRepeatUsesDayOfMonth() {
        val t = todo(date = LocalDate.of(2026, 1, 31), repeat = RepeatType.MONTHLY)
        assertTrue(Schedule.occursOn(t, LocalDate.of(2026, 3, 31)))
        assertFalse(Schedule.occursOn(t, LocalDate.of(2026, 2, 28)))
    }

    @Test
    fun nextTriggerForOneOffTodo() {
        val t = todo()
        val trig = Schedule.nextTrigger(t, 10, LocalDateTime.of(sun, LocalTime.of(8, 0)))!!
        assertEquals(LocalDateTime.of(sun, LocalTime.of(9, 50)), trig.at)
        assertNull(Schedule.nextTrigger(t, 10, LocalDateTime.of(sun, LocalTime.of(9, 55))))
    }

    @Test
    fun nextTriggerForDailyTodoSkipsToTomorrowWhenPassed() {
        val t = todo(repeat = RepeatType.DAILY)
        val trig = Schedule.nextTrigger(t, 0, LocalDateTime.of(sun, LocalTime.of(10, 0)))!!
        assertEquals(sun.plusDays(1), trig.occurrence)
        assertEquals(LocalDateTime.of(sun.plusDays(1), LocalTime.of(10, 0)), trig.at)
    }

    @Test
    fun dayBeforeAlarmFiresTheDayBefore() {
        val t = todo(repeat = RepeatType.DAILY)
        val trig = Schedule.nextTrigger(t, 1440, LocalDateTime.of(sun, LocalTime.of(11, 0)))!!
        assertEquals(sun.plusDays(2), trig.occurrence)
        assertEquals(LocalDateTime.of(sun.plusDays(1), LocalTime.of(10, 0)), trig.at)
    }

    @Test
    fun untimedAndGoalAlarmsAnchorAtNine() {
        val untimed = todo(start = null, end = null)
        assertEquals(LocalDateTime.of(sun, LocalTime.of(9, 0)), Schedule.nextTrigger(untimed, 0, LocalDateTime.of(sun, LocalTime.of(7, 0)))!!.at)
        val goal = todo(type = TodoType.GOAL, date = sun.plusDays(6), start = null, end = null)
        assertEquals(LocalDateTime.of(sun.plusDays(5), LocalTime.of(9, 0)), Schedule.nextTrigger(goal, 1440, LocalDateTime.of(sun, LocalTime.of(7, 0)))!!.at)
    }

    @Test
    fun widgetShowsCurrentThenRemaining() {
        val todos = listOf(
            todo(id = 1, start = 8 * 60, end = 9 * 60),
            todo(id = 2, start = 14 * 60, end = 15 * 60 + 30),
            todo(id = 3, start = 16 * 60, end = 17 * 60),
            todo(id = 4, start = null, end = null),
        )
        val cats = listOf(CategoryEntity(1, "공부", 0xFF338CEDL))
        val items = buildDay(sun, todos, listOf(CompletionEntity(4, sun)), cats)
        val snap = WidgetSnapshot.build(items, sun, LocalTime.of(14, 20))
        assertEquals("지금", snap.highlightLabel)
        assertEquals("t2", snap.highlight!!.title)
        assertEquals("15:30까지", snap.highlightSub)
        assertEquals(listOf("t3"), snap.rows.map { it.title })
        assertEquals(1, snap.done)
        assertEquals(1, snap.overdue)

        val gap = WidgetSnapshot.build(items, sun, LocalTime.of(15, 40))
        assertEquals("다음", gap.highlightLabel)
        assertEquals("t3", gap.highlight!!.title)
    }

    @Test
    fun alarmLabels() {
        assertEquals("10분 전", Format.alarmChip(10, false))
        assertEquals("1시간 30분 전", Format.alarmChip(90, false))
        assertEquals("1일 전 09:00", Format.alarmChip(1440, true))
        assertEquals("정시", Format.alarmChip(0, false))
    }
}
