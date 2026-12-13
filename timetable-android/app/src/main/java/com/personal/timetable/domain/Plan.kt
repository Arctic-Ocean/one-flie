package com.personal.timetable.domain

import com.personal.timetable.data.CategoryEntity
import com.personal.timetable.data.CompletionEntity
import com.personal.timetable.data.PlanLevel
import com.personal.timetable.data.RepeatType
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.data.TodoType
import java.time.LocalDate
import java.time.YearMonth

data class DayCount(val done: Int, val total: Int) {
    /** 0~100, 할 일이 없으면 null */
    val rate: Int? get() = if (total == 0) null else Math.round(done * 100f / total)
}

data class GoalProgress(val goal: TodoEntity, val done: Boolean, val fraction: Float, val childCount: Int, val color: Long) {
    val percent: Int get() = Math.round(fraction * 100)
}

/** 일요일 시작 주의 첫날 */
fun weekStart(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value % 7).toLong())

/**
 * 모든 할 일·완료 기록을 한 번에 들고 기간별 모아보기(아래→위)와
 * 목표 진행률(위→아래)을 계산합니다. 개인용 앱 규모라 메모리에서 계산해도 충분합니다.
 */
class PlanData(
    val todos: List<TodoEntity>,
    completions: List<CompletionEntity>,
    val categories: List<CategoryEntity>,
) {
    private val doneSet: Set<Pair<Long, LocalDate>> = completions.mapTo(HashSet()) { it.todoId to it.date }
    private val colors = categories.associate { it.id to it.color }
    private val schedules = todos.filter { it.type == TodoType.SCHEDULE }
    private val childrenOf: Map<Long, List<TodoEntity>> = todos.filter { it.parentId != null }.groupBy { it.parentId!! }
    val byId: Map<Long, TodoEntity> = todos.associateBy { it.id }

    fun color(todo: TodoEntity): Long = colors[todo.categoryId] ?: FALLBACK_COLOR

    fun isDone(todoId: Long, day: LocalDate): Boolean = (todoId to day) in doneSet

    fun itemsOn(day: LocalDate): List<DayItem> = schedules
        .filter { Schedule.occursOn(it, day) }
        .map { DayItem(it, day, isDone(it.id, day), color(it)) }
        .sortedWith(compareBy<DayItem>({ !it.timed }, { it.startMin }, { it.todo.createdAt }))

    fun countOn(day: LocalDate): DayCount {
        var done = 0
        var total = 0
        for (t in schedules) {
            if (Schedule.occursOn(t, day)) {
                total++
                if (isDone(t.id, day)) done++
            }
        }
        return DayCount(done, total)
    }

    fun countBetween(from: LocalDate, to: LocalDate): DayCount {
        var done = 0
        var total = 0
        var d = from
        while (!d.isAfter(to)) {
            val c = countOn(d)
            done += c.done
            total += c.total
            d = d.plusDays(1)
        }
        return DayCount(done, total)
    }

    fun goals(level: PlanLevel, from: LocalDate, to: LocalDate): List<TodoEntity> = todos
        .filter { it.type == TodoType.GOAL && it.level == level && !it.date.isBefore(from) && !it.date.isAfter(to) }
        .sortedBy { it.date }

    fun weekGoals(start: LocalDate) = goals(PlanLevel.WEEK, start, start.plusDays(6))

    fun monthGoals(month: YearMonth) = goals(PlanLevel.MONTH, month.atDay(1), month.atEndOfMonth())

    fun yearGoals(year: Int) = goals(PlanLevel.YEAR, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))

    fun children(goalId: Long): List<TodoEntity> = childrenOf[goalId].orEmpty()

    /**
     * 목표 진행률. 목표 자체를 완료했으면 100%.
     * useChildren이 켜져 있으면 하위 항목(하위 목표·일정)의 완료 비율로 계산합니다.
     */
    fun progress(goal: TodoEntity, useChildren: Boolean, today: LocalDate = LocalDate.now()): GoalProgress {
        val done = isDone(goal.id, goal.date)
        val kids = if (useChildren) children(goal.id) else emptyList()
        val fraction = when {
            done -> 1f
            kids.isEmpty() -> 0f
            else -> kids.map { fractionOf(it, goal.date, today, depth = 0) }.average().toFloat()
        }
        return GoalProgress(goal, done, fraction, kids.size, color(goal))
    }

    private fun fractionOf(todo: TodoEntity, until: LocalDate, today: LocalDate, depth: Int): Float {
        if (todo.type == TodoType.GOAL) {
            if (isDone(todo.id, todo.date)) return 1f
            val kids = children(todo.id)
            if (kids.isEmpty() || depth > 3) return 0f
            return kids.map { fractionOf(it, todo.date, today, depth + 1) }.average().toFloat()
        }
        if (todo.repeatType == RepeatType.NONE) return if (isDone(todo.id, todo.date)) 1f else 0f
        // 반복 일정: 기한(또는 오늘)까지의 회차 중 완료한 비율
        val end = if (until.isBefore(today)) until else today
        var occ = 0
        var hit = 0
        var d = todo.date
        while (!d.isAfter(end) && occ < 1000) {
            if (Schedule.occursOn(todo, d)) {
                occ++
                if (isDone(todo.id, d)) hit++
            }
            d = d.plusDays(1)
        }
        return if (occ == 0) 0f else hit.toFloat() / occ
    }

    /** 기간 안에 완료한 시간 지정 일정의 카테고리별 분 합계 */
    fun minutesByCategory(from: LocalDate, to: LocalDate): List<Pair<CategoryEntity, Int>> {
        val sums = HashMap<Long?, Int>()
        var d = from
        while (!d.isAfter(to)) {
            itemsOn(d).filter { it.done && it.timed }.forEach {
                sums[it.todo.categoryId] = (sums[it.todo.categoryId] ?: 0) + (it.endMin - it.startMin)
            }
            d = d.plusDays(1)
        }
        return categories.mapNotNull { c -> sums[c.id]?.let { c to it } }.filter { it.second > 0 }
    }

    /** 이 항목의 상위 목표로 고를 수 있는 목표들 (더 큰 계획 단위만) */
    fun parentCandidates(type: TodoType, level: PlanLevel, selfId: Long): List<TodoEntity> {
        val allowed: Set<PlanLevel> = if (type == TodoType.SCHEDULE) {
            PlanLevel.entries.toSet()
        } else {
            PlanLevel.entries.filter { it.ordinal > level.ordinal }.toSet()
        }
        return todos.filter { it.type == TodoType.GOAL && it.id != selfId && it.level in allowed }
            .sortedWith(compareBy({ it.level.ordinal }, { it.date }))
    }
}
