package com.personal.timetable.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.timetable.data.CarryChoice
import com.personal.timetable.data.RepeatType
import com.personal.timetable.domain.DayItem
import com.personal.timetable.domain.Format
import com.personal.timetable.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** 다음 날 아침: 어제 못 끝낸 할 일을 항목마다 어떻게 할지 묻습니다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarryoverDialog(
    items: List<DayItem>,
    onApply: (choices: Map<DayItem, CarryChoice>, alwaysToday: Boolean) -> Unit,
    onLater: () -> Unit,
) {
    val c = AppTheme.colors
    val choices = remember(items) { mutableStateMapOf<Long, CarryChoice>().apply { items.forEach { put(it.id, CarryChoice.Today) } } }
    var always by remember { mutableStateOf(false) }
    var pickingFor by remember { mutableStateOf<DayItem?>(null) }

    Dialog(onDismissRequest = onLater, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("어제 못 끝낸 할 일이 ${items.size}개 있어요", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.text)
                Text(
                    "${Format.dateShort(items.first().date)} · 항목마다 어떻게 할지 골라 주세요",
                    fontSize = 13.sp,
                    color = c.text2,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { item ->
                    val choice = choices[item.id] ?: CarryChoice.Today
                    val repeating = item.todo.repeatType != RepeatType.NONE
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(item.color)))
                            Text(
                                item.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                            )
                            Text(if (item.timed) Format.range(item) else "시간 미정", fontSize = 12.sp, color = c.text2)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Option("오늘로", choice == CarryChoice.Today, false, Modifier.weight(1f)) {
                                choices[item.id] = CarryChoice.Today
                            }
                            val dateLabel = (choice as? CarryChoice.OnDate)?.let { "${it.date.monthValue}/${it.date.dayOfMonth}로" } ?: "날짜 선택"
                            Option(dateLabel, choice is CarryChoice.OnDate, false, Modifier.weight(1f)) { pickingFor = item }
                            Option(if (repeating) "건너뛰기" else "삭제", choice == CarryChoice.Drop, true, Modifier.weight(1f)) {
                                choices[item.id] = CarryChoice.Drop
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { always = !always },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = always,
                    onCheckedChange = { always = it },
                    colors = CheckboxDefaults.colors(checkedColor = c.accent, checkmarkColor = c.onAccent),
                )
                Text("다음부터 묻지 않고 모두 오늘로 옮기기", fontSize = 13.sp, color = c.text2)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .clickable { items.forEach { choices[it.id] = CarryChoice.Today } },
                    contentAlignment = Alignment.Center,
                ) { Text("모두 오늘로", fontSize = 14.sp, color = c.text) }
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.accent)
                        .clickable { onApply(items.associateWith { choices[it.id] ?: CarryChoice.Today }, always) },
                    contentAlignment = Alignment.Center,
                ) { Text("적용", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.onAccent) }
            }
        }
    }

    pickingFor?.let { item ->
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.now().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingFor = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        choices[item.id] = CarryChoice.OnDate(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    pickingFor = null
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { pickingFor = null }) { Text("취소") } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun Option(text: String, selected: Boolean, danger: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val tint = if (danger) c.danger else c.accent
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, if (selected) tint else c.border, RoundedCornerShape(9.dp))
            .background(if (selected) tint.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) c.text else c.text2,
            textAlign = TextAlign.Center,
        )
    }
}
