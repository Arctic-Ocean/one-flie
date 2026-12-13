package com.personal.timetable

import com.personal.timetable.data.AlarmEntity
import com.personal.timetable.data.BackupCodec
import com.personal.timetable.data.BackupData
import com.personal.timetable.data.CategoryEntity
import com.personal.timetable.data.CompletionEntity
import com.personal.timetable.data.PlanLevel
import com.personal.timetable.data.RepeatType
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.data.TodoType
import com.personal.timetable.domain.PlanData
import com.personal.timetable.domain.weekStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanTest {
    private val sun = LocalDate.of(2026, 12, 13) // 일요일
    private val sat = sun.plusDays(6)
    private val study = CategoryEntity(id = 1, name = "공부", color = 0xFF338CED, sortOrder = 0)

    private fun schedule(id: Long, date: LocalDate, start: Int? = 600, end: Int? = 660, parent: Long? = null, repeat: RepeatType = RepeatType.NONE) =
        TodoEntity(
            id = id, title = "s$id", type = TodoType.SCHEDULE, date = date, startMinute = start, endMinute = end,
            repeatType = repeat, categoryId = 1, parentId = parent, createdAt = id,
        )

    private fun goal(id: Long, level: PlanLevel, due: LocalDate, parent: Long? = null) = TodoEntity(
        id = id, title = "g$id", type = TodoType.GOAL, level = level, date = due, parentId = parent, createdAt = id,
    )

    private fun done(id: Long, d: LocalDate) = CompletionEntity(todoId = id, date = d, doneAt = 0)

    @Test
    fun weekStartsOnSunday() {
        assertEquals(sun, weekStart(sun))
        assertEquals(sun, weekStart(sat))
        assertEquals(sun, weekStart(sun.plusDays(3)))
    }

    @Test
    fun goalProgressRollsUpFromChildren() {
        val todos = listOf(
            goal(10, PlanLevel.WEEK, sat),
            schedule(1, sun, parent = 10),
            schedule(2, sun.plusDays(1), parent = 10),
            // 매일 반복, 일~화 3회 중 2회 완료 → 2/3
            schedule(3, sun, repeat = RepeatType.DAILY, parent = 10),
        )
        val plan = PlanData(todos, listOf(done(1, sun), done(3, sun), done(3, sun.plusDays(1))), listOf(study))
        val p = plan.progress(plan.byId.getValue(10), useChildren = true, today = sun.plusDays(2))
        assertEquals(3, p.childCount)
        assertEquals((1f + 0f + 2f / 3f) / 3f, p.fraction, 0.001f)
        // 연동을 끄면 목표 자체 완료 여부만 봅니다
        assertEquals(0f, plan.progress(plan.byId.getValue(10), useChildren = false, today = sun).fraction, 0f)
    }

    @Test
    fun finishedGoalIsFullEvenWithOpenChildren() {
        val todos = listOf(goal(10, PlanLevel.MONTH, sat), schedule(1, sun, parent = 10))
        val plan = PlanData(todos, listOf(done(10, sat)), listOf(study))
        assertEquals(100, plan.progress(plan.byId.getValue(10), useChildren = true, today = sun).percent)
    }

    @Test
    fun nestedGoalsAverageThroughLevels() {
        val todos = listOf(
            goal(100, PlanLevel.YEAR, LocalDate.of(2026, 12, 31)),
            goal(20, PlanLevel.MONTH, LocalDate.of(2026, 12, 31), parent = 100),
            goal(21, PlanLevel.MONTH, LocalDate.of(2026, 11, 30), parent = 100),
            schedule(1, sun, parent = 20),
            schedule(2, sun, parent = 20),
        )
        val plan = PlanData(todos, listOf(done(1, sun), done(21, LocalDate.of(2026, 11, 30))), listOf(study))
        // 월간 20 = 50%, 월간 21 = 완료 100% → 연간 75%
        assertEquals(75, plan.progress(plan.byId.getValue(100), useChildren = true, today = sun).percent)
    }

    @Test
    fun countsAndCategoryMinutes() {
        val todos = listOf(
            schedule(1, sun, 600, 690),
            schedule(2, sun, 700, 760),
            schedule(3, sun, start = null, end = null),
            schedule(4, sun.plusDays(1), 600, 630),
        )
        val plan = PlanData(todos, listOf(done(1, sun), done(4, sun.plusDays(1))), listOf(study))
        assertEquals(1, plan.countOn(sun).done)
        assertEquals(3, plan.countOn(sun).total)
        assertEquals(33, plan.countOn(sun).rate)
        assertEquals(null, plan.countOn(sun.plusDays(5)).rate)
        val week = plan.countBetween(sun, sat)
        assertEquals(2, week.done)
        assertEquals(4, week.total)
        assertEquals(listOf(study to 120), plan.minutesByCategory(sun, sat))
    }

    @Test
    fun parentCandidatesOnlyAllowHigherLevels() {
        val todos = listOf(
            goal(1, PlanLevel.WEEK, sat),
            goal(2, PlanLevel.MONTH, sat),
            goal(3, PlanLevel.YEAR, sat),
        )
        val plan = PlanData(todos, emptyList(), listOf(study))
        assertEquals(listOf(1L, 2L, 3L), plan.parentCandidates(TodoType.SCHEDULE, PlanLevel.DAY, 0).map { it.id })
        assertEquals(listOf(3L), plan.parentCandidates(TodoType.GOAL, PlanLevel.MONTH, 2).map { it.id })
        assertTrue(plan.parentCandidates(TodoType.GOAL, PlanLevel.YEAR, 3).isEmpty())
    }

    @Test
    fun backupRoundTrip() {
        val data = BackupData(
            categories = listOf(study),
            todos = listOf(
                goal(10, PlanLevel.WEEK, sat).copy(memo = "메모 \"따옴표\"\n줄바꿈"),
                schedule(1, sun, parent = 10, repeat = RepeatType.WEEKLY).copy(repeatDays = 5),
                schedule(2, sun, start = null, end = null),
            ),
            completions = listOf(done(1, sun)),
            alarms = listOf(AlarmEntity(id = 7, todoId = 1, minutesBefore = 10)),
        )
        assertEquals(data, BackupCodec.decode(BackupCodec.encode(data)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun backupRejectsForeignFile() {
        BackupCodec.decode("""{"format":"other"}""")
    }
}
