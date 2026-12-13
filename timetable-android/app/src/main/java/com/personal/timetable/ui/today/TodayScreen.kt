package com.personal.timetable.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.timetable.domain.DayItem
import com.personal.timetable.domain.Format
import com.personal.timetable.domain.GoalItem
import com.personal.timetable.ui.components.CheckCircle
import com.personal.timetable.ui.components.Segmented
import com.personal.timetable.ui.theme.AppTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

/** 1분마다 바뀌는 현재 시각 */
@Composable
private fun rememberNowMinute(): Int {
    val now by produceState(LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    return now.hour * 60 + now.minute
}

@Composable
fun TodayScreen(
    onAdd: (LocalDate) -> Unit,
    onOpen: (Long) -> Unit,
    onSettings: () -> Unit,
    vm: TodayViewModel = viewModel(factory = TodayViewModel.Factory),
) {
    val c = AppTheme.colors
    val s by vm.state.collectAsStateWithLifecycle()
    val nowMinute = rememberNowMinute()
    val today = LocalDate.now()
    val isToday = s.date == today

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize()) {
            Header(
                date = s.date,
                today = today,
                onPrev = { vm.shiftDay(-1) },
                onNext = { vm.shiftDay(1) },
                onToday = vm::goToday,
                onSettings = onSettings,
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Segmented(
                    options = listOf("타임라인", "원형"),
                    selected = s.mode.ordinal,
                    onSelect = { vm.setMode(ViewMode.entries[it]) },
                )
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("${s.doneCount} / ${s.items.size} 완료", fontSize = 12.sp, color = c.text2, maxLines = 1, softWrap = false)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (s.items.isEmpty()) 0f else s.doneCount / s.items.size.toFloat() },
                        modifier = Modifier.width(96.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = c.accent,
                        trackColor = c.surface2,
                        drawStopIndicator = {},
                        gapSize = 0.dp,
                    )
                }
            }

            val scroll = rememberScrollState()
            var timelineTop by remember(s.date, s.mode) { mutableStateOf<Int?>(null) }
            val density = LocalDensity.current
            // 처음 열 때 지금 시각(다른 날은 첫 일정) 근처로 스크롤
            LaunchedEffect(s.date, s.mode, timelineTop, s.loaded) {
                val top = timelineTop ?: return@LaunchedEffect
                if (!s.loaded) return@LaunchedEffect
                val minute = when {
                    isToday -> nowMinute - 90
                    s.timed.isNotEmpty() -> s.timed.minOf { it.startMin } - 30
                    else -> 8 * 60
                }.coerceIn(0, 24 * 60)
                val px = with(density) { (HOUR_HEIGHT * (minute / 60f)).toPx() }.toInt()
                scroll.scrollTo(top + px)
            }

            Column(Modifier.weight(1f).verticalScroll(scroll)) {
                if (s.loaded && s.items.isEmpty() && s.goals.isEmpty()) {
                    Text(
                        "아직 할 일이 없어요. 오른쪽 아래 + 버튼으로 추가해 보세요.",
                        fontSize = 13.sp,
                        color = c.text2,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                    )
                }
                if (s.untimed.isNotEmpty()) {
                    UntimedSection(s.untimed, onToggle = vm::toggle, onOpen = { onOpen(it.id) })
                }
                if (s.goals.isNotEmpty()) {
                    GoalsSection(s.goals, today, onToggle = vm::toggleGoal, onOpen = { onOpen(it.todo.id) })
                }
                Spacer(Modifier.height(12.dp))
                when (s.mode) {
                    ViewMode.TIMELINE -> Timeline(
                        items = s.items,
                        showNow = isToday,
                        nowMinute = nowMinute,
                        onToggle = vm::toggle,
                        onOpen = { onOpen(it.id) },
                        modifier = Modifier.onGloballyPositioned { timelineTop = it.positionInParent().y.toInt() },
                    )
                    ViewMode.RING -> RingView(
                        items = s.items,
                        showNow = isToday,
                        nowMinute = nowMinute,
                        onOpen = { onOpen(it.id) },
                    )
                }
                Spacer(Modifier.height(96.dp))
            }
        }

        FloatingActionButton(
            onClick = { onAdd(s.date) },
            containerColor = c.accent,
            contentColor = c.onAccent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "할 일 추가")
        }
    }
}

@Composable
private fun Header(
    date: LocalDate,
    today: LocalDate,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onSettings: () -> Unit,
) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "오늘로 이동", onClick = onToday),
        ) {
            Text(Format.dateFull(date), fontSize = 13.sp, color = c.text2)
            Text(
                Format.relativeTitle(date, today),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = c.text,
                letterSpacing = (-0.5).sp,
            )
        }
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전 날", tint = c.text2)
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "다음 날", tint = c.text2)
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Outlined.Settings, contentDescription = "설정", tint = c.text2)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UntimedSection(items: List<DayItem>, onToggle: (DayItem) -> Unit, onOpen: (DayItem) -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
        Text("시간 미정", fontSize = 12.sp, color = c.text3)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                Row(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(8.dp))
                        .heightIn(min = 38.dp)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CheckCircle(done = item.done, onToggle = { onToggle(item) }, size = 15.dp, touch = 36.dp)
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(item.color)))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        item.title,
                        fontSize = 13.sp,
                        color = if (item.done) c.text3 else c.text,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                        modifier = Modifier.clickable { onOpen(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalsSection(goals: List<GoalItem>, today: LocalDate, onToggle: (GoalItem) -> Unit, onOpen: (GoalItem) -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
        Text("기한 목표", fontSize = 12.sp, color = c.text3)
        Spacer(Modifier.height(4.dp))
        goals.take(6).forEach { goal ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpen(goal) }
                    .heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckCircle(done = goal.done, onToggle = { onToggle(goal) }, size = 15.dp, touch = 36.dp)
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(goal.color)))
                Spacer(Modifier.width(8.dp))
                Text(
                    goal.todo.title,
                    fontSize = 14.sp,
                    color = if (goal.done) c.text3 else c.text,
                    textDecoration = if (goal.done) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${goal.todo.level.label} · ${Format.dDay(goal.todo.date, today)}",
                    fontSize = 12.sp,
                    color = if (!goal.done && goal.todo.date.isBefore(today)) c.danger else c.text2,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}
