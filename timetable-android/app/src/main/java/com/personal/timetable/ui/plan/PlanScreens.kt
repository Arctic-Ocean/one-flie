package com.personal.timetable.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.timetable.data.PlanLevel
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.data.TodoType
import com.personal.timetable.domain.DayCount
import com.personal.timetable.domain.Format
import com.personal.timetable.domain.PlanData
import com.personal.timetable.domain.weekStart
import com.personal.timetable.ui.theme.AppTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** 목표를 새로 만들 때: 계획 단위, 기한, 상위 목표 */
typealias AddGoal = (level: PlanLevel, due: LocalDate, parentId: Long?) -> Unit

private val WEEKDAY = listOf("일", "월", "화", "수", "목", "금", "토")

private fun dueText(goal: TodoEntity, today: LocalDate) = "${Format.dateShort(goal.date)}까지 · ${Format.dDay(goal.date, today)}"

@Composable
private fun rateColor(rate: Int?): Color {
    val a = AppTheme.colors.accent
    return when {
        rate == null -> Color.Transparent
        rate >= 85 -> a
        rate >= 65 -> a.copy(alpha = 0.72f)
        rate >= 45 -> a.copy(alpha = 0.48f)
        else -> a.copy(alpha = 0.26f)
    }
}

// ───────────────────────── 주간 ─────────────────────────

@Composable
fun WeekScreen(vm: PlanViewModel, onOpen: (Long) -> Unit, onAddGoal: AddGoal) {
    val c = AppTheme.colors
    val s by vm.state.collectAsStateWithLifecycle()
    val plan = s.plan ?: return
    val today = LocalDate.now()
    var startEpoch by rememberSaveable { mutableLongStateOf(weekStart(today).toEpochDay()) }
    val start = LocalDate.ofEpochDay(startEpoch)
    val end = start.plusDays(6)
    var selEpoch by rememberSaveable(startEpoch) {
        mutableLongStateOf(if (!today.isBefore(start) && !today.isAfter(end)) today.toEpochDay() else startEpoch)
    }
    val sel = LocalDate.ofEpochDay(selEpoch)
    val weeksAway = ChronoUnit.WEEKS.between(weekStart(today), start)
    val title = when (weeksAway) {
        0L -> "이번 주"
        -1L -> "지난 주"
        1L -> "다음 주"
        else -> "${start.monthValue}.${start.dayOfMonth} 주"
    }
    val nth = (end.dayOfMonth - 1) / 7 + 1

    Column(Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState())) {
        PeriodHeader(
            caption = "${end.monthValue}월 ${nth}주차 · ${start.monthValue}.${start.dayOfMonth} – ${end.monthValue}.${end.dayOfMonth}",
            title = title,
            onPrev = { startEpoch -= 7 },
            onNext = { startEpoch += 7 },
            onTitle = { startEpoch = weekStart(today).toEpochDay() },
        )

        if (s.settings.linkUp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                (0 until 7).forEach { i ->
                    val d = start.plusDays(i.toLong())
                    val count = plan.countOn(d)
                    val on = d == sel
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (on) c.surface2 else Color.Transparent)
                            .clickable { selEpoch = d.toEpochDay() }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(WEEKDAY[i], fontSize = 11.sp, color = c.text2)
                        Text(
                            "${d.dayOfMonth}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (d == today) c.accent else c.text,
                        )
                        ThinBar(
                            if (count.total == 0) 0f else count.done / count.total.toFloat(),
                            c.accent,
                            Modifier.width(22.dp),
                        )
                        Text(
                            when {
                                count.total == 0 -> "–"
                                d.isAfter(today) -> "${count.total}개"
                                else -> "${count.done}/${count.total}"
                            },
                            fontSize = 10.sp,
                            color = c.text3,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        SectionTitle(
            "주간 목표",
            hint = if (s.settings.linkDown) "하위 할 일로 진행률 계산" else null,
            action = "+ 목표",
            onAction = { onAddGoal(PlanLevel.WEEK, end, null) },
        )
        val goals = plan.weekGoals(start)
        if (goals.isEmpty()) EmptyNote("이 주의 목표가 없어요")
        goals.forEach { g ->
            val p = plan.progress(g, s.settings.linkDown, today)
            GoalCard(
                g = p,
                showProgress = s.settings.linkDown,
                subtitle = dueText(g, today),
                onToggle = { vm.toggleGoal(g, p.done) },
                onOpen = { onOpen(g.id) },
            )
        }

        if (s.settings.linkUp) {
            SectionTitle(
                "${sel.monthValue}월 ${sel.dayOfMonth}일 (${WEEKDAY[sel.dayOfWeek.value % 7]})" + if (sel == today) " · 오늘" else "",
                hint = "하루 일정 모아보기",
            )
            val items = plan.itemsOn(sel)
            if (items.isEmpty()) EmptyNote("일정이 없어요")
            items.forEach { DayItemRow(it, onToggle = { vm.toggleItem(it) }, onOpen = { onOpen(it.id) }) }
        }
        Spacer(Modifier.height(32.dp))
    }
}

// ───────────────────────── 월간 ─────────────────────────

@Composable
fun MonthScreen(vm: PlanViewModel, onOpen: (Long) -> Unit, onAddGoal: AddGoal) {
    val c = AppTheme.colors
    val s by vm.state.collectAsStateWithLifecycle()
    val plan = s.plan ?: return
    val today = LocalDate.now()
    var ymText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val ym = YearMonth.parse(ymText)
    var selDay by rememberSaveable(ymText) { mutableIntStateOf(if (YearMonth.from(today) == ym) today.dayOfMonth else 1) }
    val sel = ym.atDay(selDay.coerceIn(1, ym.lengthOfMonth()))

    Column(Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState())) {
        PeriodHeader(
            caption = "${ym.year}년",
            title = "${ym.monthValue}월",
            onPrev = { ymText = ym.minusMonths(1).toString() },
            onNext = { ymText = ym.plusMonths(1).toString() },
            onTitle = { ymText = YearMonth.from(today).toString() },
        )

        // 달력
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth()) {
                WEEKDAY.forEach {
                    Text(
                        it,
                        fontSize = 11.sp,
                        color = c.text3,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val lead = ym.atDay(1).dayOfWeek.value % 7
            val cells: List<Int?> = List(lead) { null } + (1..ym.lengthOfMonth()).toList()
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    (0 until 7).forEach { i ->
                        val day = week.getOrNull(i)
                        Box(Modifier.weight(1f).heightIn(min = 50.dp).padding(1.dp), propagateMinConstraints = true) {
                            if (day != null) {
                                val d = ym.atDay(day)
                                val count = if (s.settings.linkUp && !d.isAfter(today)) plan.countOn(d) else DayCount(0, 0)
                                MonthCell(
                                    day = day,
                                    isToday = d == today,
                                    selected = day == sel.dayOfMonth,
                                    heat = rateColor(count.rate),
                                    onClick = { selDay = day },
                                )
                            }
                        }
                    }
                }
            }
            if (s.settings.linkUp) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("달성률 낮음", fontSize = 10.sp, color = c.text3)
                    listOf(30, 50, 70, 90).forEach {
                        Spacer(Modifier.width(4.dp))
                        Box(Modifier.size(width = 12.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(rateColor(it)))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("높음", fontSize = 10.sp, color = c.text3)
                }
            }
        }

        SectionTitle(
            "${ym.monthValue}월 목표",
            hint = if (s.settings.linkDown) "주간 목표로 나눠 진행" else null,
            action = "+ 목표",
            onAction = { onAddGoal(PlanLevel.MONTH, ym.atEndOfMonth(), null) },
        )
        val goals = plan.monthGoals(ym)
        if (goals.isEmpty()) EmptyNote("이 달의 목표가 없어요")
        goals.forEach { g ->
            val p = plan.progress(g, s.settings.linkDown, today)
            GoalCard(p, s.settings.linkDown, dueText(g, today), { vm.toggleGoal(g, p.done) }, { onOpen(g.id) })
        }

        if (s.settings.linkUp) {
            val count = plan.countOn(sel)
            SectionTitle(
                "${sel.monthValue}월 ${sel.dayOfMonth}일 (${WEEKDAY[sel.dayOfWeek.value % 7]})",
                hint = when {
                    count.total == 0 -> null
                    sel.isAfter(today) -> "할 일 ${count.total}개 예정"
                    else -> "${count.total}개 중 ${count.done}개 완료 · ${count.rate}%"
                },
            )
            val items = plan.itemsOn(sel)
            if (items.isEmpty()) EmptyNote("일정이 없어요")
            items.forEach { DayItemRow(it, onToggle = { vm.toggleItem(it) }, onOpen = { onOpen(it.id) }) }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun MonthCell(day: Int, isToday: Boolean, selected: Boolean, heat: Color, onClick: () -> Unit) {
    val c = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) c.surface2 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
                .clip(CircleShape)
                .background(if (isToday) c.accent else Color.Transparent)
                .padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$day",
                maxLines = 1,
                softWrap = false,
                fontSize = 14.sp,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isToday) c.onAccent else c.text,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.size(width = 16.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(heat))
    }
}

// ───────────────────────── 연간 ─────────────────────────

@Composable
fun YearScreen(vm: PlanViewModel, onOpen: (Long) -> Unit, onAddGoal: AddGoal) {
    val c = AppTheme.colors
    val s by vm.state.collectAsStateWithLifecycle()
    val plan = s.plan ?: return
    val today = LocalDate.now()
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    var expanded by rememberSaveable { mutableLongStateOf(-1L) }

    Column(Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState())) {
        PeriodHeader(
            caption = "연간 계획",
            title = "${year}년",
            onPrev = { year-- },
            onNext = { year++ },
            onTitle = { year = today.year },
        )

        SectionTitle(
            "올해 목표",
            hint = if (s.settings.linkDown) "눌러서 하위 목표 보기" else null,
            action = "+ 목표",
            onAction = { onAddGoal(PlanLevel.YEAR, LocalDate.of(year, 12, 31), null) },
        )
        val goals = plan.yearGoals(year)
        if (goals.isEmpty()) EmptyNote("올해 목표가 없어요")
        goals.forEach { g ->
            val p = plan.progress(g, s.settings.linkDown, today)
            val open = expanded == g.id && s.settings.linkDown
            GoalCard(
                g = p,
                showProgress = s.settings.linkDown,
                subtitle = if (s.settings.linkDown) "하위 ${p.childCount}개 · ${Format.dDay(g.date, today)}" else dueText(g, today),
                onToggle = { vm.toggleGoal(g, p.done) },
                onOpen = {
                    if (s.settings.linkDown) {
                        expanded = if (open) -1L else g.id
                    } else {
                        onOpen(g.id)
                    }
                },
                extra = {
                    if (open) YearGoalChildren(plan, g, today, onOpen, onAddGoal)
                },
            )
        }

        if (s.settings.linkUp) {
            SectionTitle("월별 달성률", hint = "하루 기록 모아보기")
            val months = (1..12).map { YearMonth.of(year, it) }
            months.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { ym ->
                        val first = ym.atDay(1)
                        val last = minOf(ym.atEndOfMonth(), today)
                        val count = if (first.isAfter(today)) DayCount(0, 0) else plan.countBetween(first, last)
                        val current = ym == YearMonth.from(today)
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (current) c.surface2 else c.surface)
                                .border(1.dp, if (current) c.accent else c.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("${ym.monthValue}월", fontSize = 12.sp, color = c.text2)
                            Text(count.rate?.let { "$it%" } ?: "–", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                            ThinBar((count.rate ?: 0) / 100f, c.accent, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun YearGoalChildren(plan: PlanData, goal: TodoEntity, today: LocalDate, onOpen: (Long) -> Unit, onAddGoal: AddGoal) {
    val c = AppTheme.colors
    Column(Modifier.padding(start = 12.dp, top = 8.dp)) {
        plan.children(goal.id).sortedBy { it.date }.forEach { child ->
            val done = plan.isDone(child.id, child.date)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { onOpen(child.id) }.heightIn(min = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(plan.color(child))))
                Spacer(Modifier.width(8.dp))
                Text(
                    child.title,
                    fontSize = 13.sp,
                    color = if (done) c.text3 else c.text,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (child.type == TodoType.GOAL) "${child.level.label} · ${child.date.monthValue}월" else Format.dateShort(child.date),
                    fontSize = 11.sp,
                    color = c.text3,
                )
            }
        }
        Text(
            "+ 월간 목표로 나누기",
            fontSize = 13.sp,
            color = c.accent,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    val month = if (goal.date.year == today.year) YearMonth.from(today) else YearMonth.of(goal.date.year, 1)
                    onAddGoal(PlanLevel.MONTH, month.atEndOfMonth(), goal.id)
                }
                .padding(vertical = 8.dp),
        )
    }
}
