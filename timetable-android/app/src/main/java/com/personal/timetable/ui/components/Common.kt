package com.personal.timetable.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.timetable.ui.theme.AppTheme

/** 노션 스타일의 2~3칸 세그먼트 선택 */
@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    val c = AppTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface2)
            .padding(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = (if (fill) Modifier.weight(1f) else Modifier)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) (if (c.isDark) Color(0xFF3A3A3A) else c.bg) else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .heightIn(min = 34.dp)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (on) c.text else c.text2,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 선택형 칩 */
@Composable
fun Pill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dot: Color? = null,
) {
    val c = AppTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, if (selected) c.accent else c.border, RoundedCornerShape(8.dp))
            .background(if (selected) c.accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .heightIn(min = 34.dp)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Text(text, fontSize = 13.sp, color = if (selected) c.text else c.text2, maxLines = 1, softWrap = false)
    }
}

/** 동그란 완료 체크 (터치 영역은 size보다 넉넉하게) */
@Composable
fun CheckCircle(done: Boolean, onToggle: () -> Unit, size: Dp = 18.dp, touch: Dp = 32.dp) {
    val c = AppTheme.colors
    Box(
        Modifier
            .size(touch)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClickLabel = if (done) "완료 취소" else "완료") { onToggle() },
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Box(
                Modifier.size(size).clip(CircleShape).background(c.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = "완료됨", tint = c.onAccent, modifier = Modifier.size(size * 0.7f))
            }
        } else {
            Box(Modifier.size(size).border(1.5.dp, c.text3, CircleShape))
        }
    }
}

/** 편집 화면의 "라벨 | 값" 한 줄 */
@Composable
fun PropRow(label: String, content: @Composable RowScope.() -> Unit) {
    val c = AppTheme.colors
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(label, fontSize = 13.sp, color = c.text2, modifier = Modifier.width(76.dp))
            content()
        }
        HorizontalDivider(color = c.border, thickness = 1.dp)
    }
}

/** 눌러서 값을 고르는 회색 버튼 (날짜·시간) */
@Composable
fun ValueButton(text: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.surface2)
            .clickable(onClick = onClick)
            .heightIn(min = 36.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 14.sp, color = c.text, maxLines = 1, softWrap = false)
    }
}
