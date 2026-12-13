package com.personal.timetable.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.timetable.domain.DayItem
import com.personal.timetable.domain.Format
import com.personal.timetable.ui.components.CheckCircle
import com.personal.timetable.ui.theme.AppTheme
import kotlin.math.cos
import kotlin.math.sin

val HOUR_HEIGHT: Dp = 56.dp
val TIMELINE_TOP_PAD: Dp = 10.dp
private val LABEL_WIDTH = 54.dp

data class LaidBlock(val item: DayItem, val lane: Int, val lanes: Int)

/** 겹치는 일정을 나란히 놓기 위한 칸 배치 */
fun layoutLanes(items: List<DayItem>): List<LaidBlock> {
    val timed = items.filter { it.timed }.sortedWith(compareBy({ it.startMin }, { -(it.endMin - it.startMin) }))
    val result = mutableListOf<LaidBlock>()
    val cluster = mutableListOf<Pair<DayItem, Int>>()
    val laneEnds = mutableListOf<Int>()
    var clusterEnd = -1

    fun flush() {
        val n = laneEnds.size
        cluster.forEach { (item, lane) -> result += LaidBlock(item, lane, n) }
        cluster.clear()
        laneEnds.clear()
    }

    for (item in timed) {
        if (cluster.isNotEmpty() && item.startMin >= clusterEnd) flush()
        var lane = laneEnds.indexOfFirst { it <= item.startMin }
        if (lane == -1) {
            lane = laneEnds.size
            laneEnds += item.endMin
        } else {
            laneEnds[lane] = item.endMin
        }
        cluster += item to lane
        clusterEnd = maxOf(clusterEnd, item.endMin)
    }
    flush()
    return result
}

@Composable
fun Timeline(
    items: List<DayItem>,
    showNow: Boolean,
    nowMinute: Int,
    onToggle: (DayItem) -> Unit,
    onOpen: (DayItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val blocks = remember(items) { layoutLanes(items) }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(HOUR_HEIGHT * 24 + TIMELINE_TOP_PAD * 2)
            .padding(end = 16.dp),
    ) {
        val area = maxWidth - LABEL_WIDTH
        for (h in 0..24) {
            Row(
                Modifier
                    .offset(y = HOUR_HEIGHT * h + TIMELINE_TOP_PAD - 12.dp)
                    .fillMaxWidth()
                    .height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (h < 24) "%02d:00".format(h) else "",
                    fontSize = 11.sp,
                    color = c.text3,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.width(LABEL_WIDTH - 10.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f).height(1.dp).background(c.border))
            }
        }
        blocks.forEach { block ->
            val item = block.item
            val laneWidth = area / block.lanes
            val height = (HOUR_HEIGHT * ((item.endMin - item.startMin) / 60f) - 3.dp).coerceAtLeast(26.dp)
            TimelineBlock(
                item = item,
                tall = height >= 46.dp,
                narrow = laneWidth < 140.dp,
                onToggle = { onToggle(item) },
                onOpen = { onOpen(item) },
                modifier = Modifier
                    .offset(
                        x = LABEL_WIDTH + laneWidth * block.lane,
                        y = HOUR_HEIGHT * (item.startMin / 60f) + TIMELINE_TOP_PAD + 1.dp,
                    )
                    .width(laneWidth - 4.dp)
                    .height(height),
            )
        }
        if (showNow) {
            Row(
                Modifier
                    .offset(x = LABEL_WIDTH - 5.dp, y = HOUR_HEIGHT * (nowMinute / 60f) + TIMELINE_TOP_PAD - 5.dp)
                    .width(area + 5.dp)
                    .height(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(c.now))
                Box(Modifier.weight(1f).height(2.dp).background(c.now))
            }
        }
    }
}

@Composable
private fun TimelineBlock(
    item: DayItem,
    tall: Boolean,
    narrow: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    val c = AppTheme.colors
    val color = Color(item.color)
    Row(
        modifier
            .alpha(if (item.done) 0.55f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = if (c.isDark) 0.16f else 0.13f))
            .clickable(onClick = onOpen)
            .padding(start = 0.dp, end = 10.dp, top = if (tall) 2.dp else 0.dp),
        verticalAlignment = if (tall) Alignment.Top else Alignment.CenterVertically,
    ) {
        CheckCircle(done = item.done, onToggle = onToggle, size = 16.dp, touch = if (tall) 34.dp else 26.dp)
        Column(Modifier.weight(1f).padding(top = if (tall) 7.dp else 0.dp)) {
            Text(
                item.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (item.done) c.text2 else c.text,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tall) {
                // 겹친 일정으로 칸이 좁으면 시작 시각만
                Text(
                    if (narrow) "${Format.minute(item.startMin)}~" else Format.range(item),
                    fontSize = 11.sp,
                    color = c.text2,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            Modifier
                .padding(top = if (tall) 12.dp else 0.dp, start = 6.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/** 24시간 원형 시계 보기 */
@Composable
fun RingView(
    items: List<DayItem>,
    showNow: Boolean,
    nowMinute: Int,
    onOpen: (DayItem) -> Unit,
) {
    val c = AppTheme.colors
    val timed = items.filter { it.timed }
    val current = if (showNow) {
        timed.filter { !it.done && it.startMin <= nowMinute && nowMinute < it.endMin }.minByOrNull { it.startMin }
    } else {
        null
    }
    val next = if (showNow) timed.filter { !it.done && it.startMin > nowMinute }.minByOrNull { it.startMin } else null

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.widthIn(max = 290.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 22.dp.toPx()
                val r = size.minDimension / 2 - stroke / 2 - 8.dp.toPx()
                val topLeft = Offset(center.x - r, center.y - r)
                val arc = Size(r * 2, r * 2)
                drawCircle(c.surface2, radius = r, style = Stroke(stroke))
                timed.forEach { item ->
                    val start = item.startMin / 1440f * 360f - 90f
                    val sweep = ((item.endMin - item.startMin) / 1440f * 360f - 0.8f).coerceAtLeast(0.8f)
                    drawArc(
                        color = Color(item.color).copy(alpha = if (item.done) 0.45f else 1f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arc,
                        style = Stroke(stroke, cap = StrokeCap.Butt),
                    )
                }
                for (h in 0 until 24) {
                    val a = Math.toRadians(h * 15.0 - 90.0)
                    val major = h % 6 == 0
                    val r2 = r - stroke / 2 - 4.dp.toPx()
                    val r1 = r2 - (if (major) 10.dp else 5.dp).toPx()
                    drawLine(
                        color = c.text3.copy(alpha = 0.7f),
                        start = Offset(center.x + r1 * cos(a).toFloat(), center.y + r1 * sin(a).toFloat()),
                        end = Offset(center.x + r2 * cos(a).toFloat(), center.y + r2 * sin(a).toFloat()),
                        strokeWidth = (if (major) 1.6.dp else 1.dp).toPx(),
                    )
                }
                if (showNow) {
                    val a = Math.toRadians(nowMinute / 4.0 - 90.0)
                    val p = Offset(center.x + r * cos(a).toFloat(), center.y + r * sin(a).toFloat())
                    drawCircle(c.bg, radius = 9.dp.toPx(), center = p)
                    drawCircle(c.now, radius = 6.dp.toPx(), center = p)
                }
            }
            Text("0", fontSize = 11.sp, color = c.text3, modifier = Modifier.align(Alignment.TopCenter).padding(top = 58.dp))
            Text("6", fontSize = 11.sp, color = c.text3, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 58.dp))
            Text("12", fontSize = 11.sp, color = c.text3, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 58.dp))
            Text("18", fontSize = 11.sp, color = c.text3, modifier = Modifier.align(Alignment.CenterStart).padding(start = 58.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (showNow) Format.minute(nowMinute) else "${items.count { it.done }} / ${items.size}",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.text,
                    maxLines = 1,
                    softWrap = false,
                )
                val sub = current?.title ?: next?.let { "다음 · ${it.title}" } ?: ""
                if (sub.isNotEmpty()) {
                    Text(
                        sub,
                        fontSize = 12.sp,
                        color = c.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showNow) {
                current?.let { NowCard("지금", c.now, it, "~${Format.minute(it.endMin)}", onOpen) }
                next?.let { NowCard("다음", c.text2, it, Format.minute(it.startMin), onOpen) }
            } else {
                timed.forEach { NowCard(Format.minute(it.startMin), c.text2, it, "~${Format.minute(it.endMin)}", onOpen) }
            }
        }
    }
}

@Composable
private fun NowCard(label: String, labelColor: Color, item: DayItem, trailing: String, onOpen: (DayItem) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .clickable { onOpen(item) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 38.dp),
        )
        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(item.color)))
        Text(
            item.title,
            fontSize = 14.sp,
            color = c.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textDecoration = if (item.done) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f),
        )
        Text(trailing, fontSize = 12.sp, color = c.text2, maxLines = 1, softWrap = false)
    }
}
