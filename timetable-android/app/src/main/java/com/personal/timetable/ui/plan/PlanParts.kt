package com.personal.timetable.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.timetable.domain.DayItem
import com.personal.timetable.domain.Format
import com.personal.timetable.domain.GoalProgress
import com.personal.timetable.ui.components.CheckCircle
import com.personal.timetable.ui.theme.AppTheme

/** 화면 위쪽 제목 + 이전/다음 버튼 */
@Composable
fun PeriodHeader(caption: String, title: String, onPrev: () -> Unit, onNext: () -> Unit, onTitle: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "지금으로 이동", onClick = onTitle)) {
            Text(caption, fontSize = 13.sp, color = c.text2)
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.text, letterSpacing = (-0.5).sp)
        }
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전", tint = c.text2)
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "다음", tint = c.text2)
        }
    }
}

@Composable
fun SectionTitle(title: String, hint: String? = null, action: String? = null, onAction: (() -> Unit)? = null) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.text)
        if (hint != null) {
            Spacer(Modifier.width(8.dp))
            Text(hint, fontSize = 11.sp, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
        Spacer(Modifier.weight(1f))
        if (action != null && onAction != null) {
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).heightIn(min = 36.dp).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(action, fontSize = 13.sp, color = c.accent)
            }
        }
    }
}

@Composable
fun ThinBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Box(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.surface2)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color))
    }
}

/** 목표 한 줄 (진행률 막대 포함) */
@Composable
fun GoalCard(
    g: GoalProgress,
    showProgress: Boolean,
    subtitle: String,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    extra: @Composable () -> Unit = {},
) {
    val c = AppTheme.colors
    val color = Color(g.color)
    Column(
        modifier
            .padding(horizontal = 20.dp, vertical = 3.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(end = 12.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckCircle(done = g.done, onToggle = onToggle, size = 16.dp, touch = 40.dp)
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(
                g.goal.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (g.done) c.text3 else c.text,
                textDecoration = if (g.done) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (showProgress && g.childCount > 0 && !g.done) "${g.percent}%" else if (g.done) "완료" else "",
                fontSize = 12.sp,
                color = c.text2,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showProgress) {
                ThinBar(g.fraction, color, Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
            } else {
                Spacer(Modifier.weight(1f))
            }
            Text(subtitle, fontSize = 11.sp, color = c.text3, maxLines = 1, softWrap = false)
        }
        extra()
    }
}

/** 날짜별 일정 목록의 한 줄 */
@Composable
fun DayItemRow(item: DayItem, onToggle: () -> Unit, onOpen: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 20.dp)
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CheckCircle(done = item.done, onToggle = onToggle, size = 15.dp, touch = 36.dp)
        Text(
            if (item.timed) Format.minute(item.startMin) else "—",
            fontSize = 12.sp,
            color = c.text2,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 40.dp),
        )
        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(item.color)))
        Text(
            item.title,
            fontSize = 14.sp,
            color = if (item.done) c.text3 else c.text,
            textDecoration = if (item.done) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        color = AppTheme.colors.text3,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
}
