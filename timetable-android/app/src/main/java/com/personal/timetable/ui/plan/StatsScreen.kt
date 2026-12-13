package com.personal.timetable.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.timetable.domain.DayCount
import com.personal.timetable.domain.Format
import com.personal.timetable.domain.weekStart
import com.personal.timetable.ui.theme.AppTheme
import java.time.LocalDate
import java.time.YearMonth

private val WD = listOf("일", "월", "화", "수", "목", "금", "토")

@Composable
fun StatsScreen(vm: PlanViewModel, onSettings: () -> Unit) {
    val c = AppTheme.colors
    val s by vm.state.collectAsStateWithLifecycle()
    val plan = s.plan ?: return
    val today = LocalDate.now()
    val yesterday = today.minusDays(1)
    val y = plan.countOn(yesterday)
    val yy = plan.countOn(today.minusDays(2))

    Column(Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("${Format.dateShort(today)} 기준", fontSize = 13.sp, color = c.text2)
                Text("기록", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.text, letterSpacing = (-0.5).sp)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "설정", tint = c.text2)
            }
        }

        // 어제 달성률
        Row(
            Modifier
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(14.dp))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("어제 달성률 · ${Format.dateShort(yesterday)}", fontSize = 12.sp, color = c.text2)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(y.rate?.toString() ?: "–", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 1, softWrap = false)
                    if (y.rate != null) Text("%", fontSize = 20.sp, color = c.text2, modifier = Modifier.padding(bottom = 8.dp, start = 2.dp))
                }
                Text(yesterdayLine(y, yy), fontSize = 13.sp, color = c.text2)
            }
            RateRing(y.rate)
        }

        // 최근 7일
        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val counts = days.map { plan.countOn(it) }
        var picked by rememberSaveable { mutableIntStateOf(5) }
        val pickedDay = days[picked]
        SectionTitle(
            "최근 7일 달성률",
            hint = counts[picked].rate?.let {
                "${pickedDay.monthValue}/${pickedDay.dayOfMonth} $it%" + if (picked == 6) " · 진행 중" else ""
            } ?: "${pickedDay.monthValue}/${pickedDay.dayOfMonth} 할 일 없음",
        )
        Row(
            Modifier.fillMaxWidth().height(150.dp).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            counts.forEachIndexed { i, count ->
                val rate = count.rate ?: 0
                val label = "${days[i].monthValue}월 ${days[i].dayOfMonth}일 ${count.rate?.let { "$it%" } ?: "할 일 없음"}"
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { picked = i }
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val isToday = i == 6
                    Box(
                        Modifier
                            .width(22.dp)
                            .fillMaxHeight((rate / 100f).coerceAtLeast(0.02f))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                when {
                                    isToday -> c.accent.copy(alpha = 0.35f)
                                    i == picked -> c.accent
                                    else -> c.accent.copy(alpha = 0.6f)
                                },
                            ),
                    )
                }
            }
        }
        Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(c.border))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEachIndexed { i, d ->
                Text(
                    if (i == 6) "오늘" else WD[d.dayOfWeek.value % 7],
                    fontSize = 11.sp,
                    color = if (i == picked) c.text else c.text3,
                    fontWeight = if (i == picked) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 이번 주 카테고리별 시간
        val ws = weekStart(today)
        val byCat = plan.minutesByCategory(ws, today)
        val totalMin = byCat.sumOf { it.second }
        SectionTitle("이번 주 완료한 시간", hint = if (totalMin > 0) "합계 ${Format.duration(totalMin)}" else null)
        if (byCat.isEmpty()) {
            EmptyNote("이번 주에 완료한 시간 지정 일정이 없어요")
        } else {
            Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                byCat.forEach { (cat, min) ->
                    Box(Modifier.weight(min.toFloat()).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Color(cat.color)))
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                byCat.forEach { (cat, min) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(Color(cat.color)))
                        Spacer(Modifier.width(8.dp))
                        Text(cat.name, fontSize = 13.sp, color = c.text2, modifier = Modifier.weight(1f))
                        Text(Format.duration(min), fontSize = 13.sp, color = c.text, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // 이번 달 요약
        val ym = YearMonth.from(today)
        val month = plan.countBetween(ym.atDay(1), today)
        SectionTitle("${ym.monthValue}월 지금까지")
        Text(
            if (month.total == 0) "아직 기록이 없어요" else "할 일 ${month.total}개 중 ${month.done}개 완료 · 달성률 ${month.rate}%",
            fontSize = 14.sp,
            color = c.text,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(32.dp))
    }
}

private fun yesterdayLine(y: DayCount, yy: DayCount): String {
    if (y.total == 0) return "어제는 계획된 할 일이 없었어요"
    val base = "${y.total}개 중 ${y.done}개 완료"
    val prev = yy.rate ?: return base
    val diff = (y.rate ?: 0) - prev
    return base + when {
        diff > 0 -> " · 그저께보다 ${diff}%p 높음"
        diff < 0 -> " · 그저께보다 ${-diff}%p 낮음"
        else -> " · 그저께와 같음"
    }
}

@Composable
private fun RateRing(rate: Int?) {
    val c = AppTheme.colors
    Canvas(Modifier.size(72.dp)) {
        val stroke = 8.dp.toPx()
        val r = size.minDimension / 2 - stroke / 2
        val topLeft = Offset(center.x - r, center.y - r)
        drawCircle(c.surface2, radius = r, style = Stroke(stroke))
        if (rate != null && rate > 0) {
            drawArc(
                color = c.accent,
                startAngle = -90f,
                sweepAngle = rate / 100f * 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(r * 2, r * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}
