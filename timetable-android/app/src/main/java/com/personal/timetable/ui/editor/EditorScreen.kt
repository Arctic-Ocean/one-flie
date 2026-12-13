package com.personal.timetable.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.sizeIn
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.timetable.TimetableApp
import com.personal.timetable.data.PlanLevel
import com.personal.timetable.data.RepeatType
import com.personal.timetable.data.TodoType
import com.personal.timetable.domain.Format
import com.personal.timetable.domain.Schedule
import com.personal.timetable.ui.components.Pill
import com.personal.timetable.ui.components.PropRow
import com.personal.timetable.ui.components.Segmented
import com.personal.timetable.ui.components.ValueButton
import com.personal.timetable.ui.theme.AppTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val WEEK_ORDER = listOf(
    DayOfWeek.SUNDAY to "일", DayOfWeek.MONDAY to "월", DayOfWeek.TUESDAY to "화", DayOfWeek.WEDNESDAY to "수",
    DayOfWeek.THURSDAY to "목", DayOfWeek.FRIDAY to "금", DayOfWeek.SATURDAY to "토",
)

private enum class Picker { NONE, DATE, START, END, CUSTOM_ALARM, DELETE, PARENT }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    todoId: Long,
    initialDate: LocalDate,
    onDone: () -> Unit,
    goalLevel: PlanLevel? = null,
    parentId: Long? = null,
) {
    val c = AppTheme.colors
    val app = LocalContext.current.applicationContext as TimetableApp
    val vm: EditorViewModel = viewModel(
        factory = remember {
            EditorViewModel.factory(app.container.repository, app.container.settings, todoId, initialDate, goalLevel, parentId)
        },
    )
    val s by vm.state.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val parentOptions = remember(plan, s.type, s.level, s.id, s.parentId) {
        val cutoff = LocalDate.now().minusMonths(1)
        plan?.parentCandidates(s.type, s.level, s.id)
            ?.filter { it.date >= cutoff || it.id == s.parentId }
            .orEmpty()
    }
    val parentTitle = s.parentId?.let { id -> plan?.byId?.get(id) }
        ?.takeIf { p -> parentOptions.any { it.id == p.id } }
        ?.let { "${it.level.label} · ${it.title}" }
    val categories by vm.categories.collectAsStateWithLifecycle()
    var picker by rememberSaveable { mutableStateOf(Picker.NONE) }
    var alarmMenu by remember { mutableStateOf(false) }

    LaunchedEffect(s.finished) { if (s.finished) onDone() }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDone) { Text("취소", color = c.text2, fontSize = 15.sp) }
            Text(
                if (s.type == TodoType.GOAL) (if (s.isNew) "새 목표" else "목표 수정") else (if (s.isNew) "새 할 일" else "할 일 수정"),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.text,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            TextButton(onClick = vm::save, enabled = s.loaded) {
                Text("저장", color = c.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            BasicTextField(
                value = s.title,
                onValueChange = { v -> vm.edit { it.copy(title = v) } },
                singleLine = true,
                textStyle = TextStyle(color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                decorationBox = { inner ->
                    if (s.title.isEmpty()) {
                        Text("할 일 제목", color = c.text3, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    inner()
                },
            )

            Segmented(
                options = listOf("시간 지정", "기한 목표"),
                selected = if (s.type == TodoType.SCHEDULE) 0 else 1,
                onSelect = { i -> vm.edit { it.copy(type = if (i == 0) TodoType.SCHEDULE else TodoType.GOAL) } },
                modifier = Modifier.fillMaxWidth(),
                fill = true,
            )
            Spacer(Modifier.height(8.dp))

            if (s.type == TodoType.SCHEDULE) {
                PropRow("날짜") { ValueButton(Format.dateShort(s.date)) { picker = Picker.DATE } }
                PropRow("시간") {
                    if (s.hasTime) {
                        // 좁은 화면에서도 시각이 잘리지 않도록 걸리는 시간은 아래 줄에 둡니다
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ValueButton(Format.minute(s.start)) { picker = Picker.START }
                                Text("→", color = c.text3)
                                ValueButton(Format.minute(s.end)) { picker = Picker.END }
                            }
                            if (s.end > s.start) {
                                Text(
                                    Format.duration(s.end - s.start),
                                    fontSize = 12.sp,
                                    color = c.text3,
                                    maxLines = 1,
                                    modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                                )
                            }
                        }
                    } else {
                        Text("시간 미정", fontSize = 14.sp, color = c.text2, modifier = Modifier.weight(1f))
                    }
                    Switch(
                        checked = s.hasTime,
                        onCheckedChange = { on -> vm.edit { it.copy(hasTime = on) } },
                        colors = switchColors(),
                    )
                }
                Column {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("반복", fontSize = 13.sp, color = c.text2, modifier = Modifier.width(76.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RepeatType.entries.forEach { r ->
                                Pill(r.label, s.repeatType == r, onClick = { vm.edit { it.copy(repeatType = r) } })
                            }
                        }
                    }
                    if (s.repeatType == RepeatType.WEEKLY) {
                        val effective = if (s.repeatDays == 0) Schedule.dayBit(s.date.dayOfWeek) else s.repeatDays
                        // 화면이 좁아도 7개가 한 줄에 들어가도록 칸을 나눠 씁니다
                        Row(
                            Modifier.fillMaxWidth().padding(start = 86.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            WEEK_ORDER.forEach { (day, label) ->
                                val bit = Schedule.dayBit(day)
                                val on = (effective and bit) != 0
                                Box(
                                    Modifier
                                        .weight(1f, fill = false)
                                        .sizeIn(maxWidth = 34.dp, maxHeight = 34.dp)
                                        .aspectRatio(1f)
                                        .clip(CircleShape)
                                        .background(if (on) c.accent else c.surface2)
                                        .clickable(role = Role.Checkbox) {
                                            if (s.repeatDays == 0) vm.edit { it.copy(repeatDays = effective) }
                                            vm.toggleDay(bit)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(label, fontSize = 12.sp, color = if (on) c.onAccent else c.text2, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                    if (s.repeatType == RepeatType.MONTHLY) {
                        Text(
                            "매월 ${s.date.dayOfMonth}일",
                            fontSize = 12.sp,
                            color = c.text3,
                            modifier = Modifier.padding(start = 86.dp, bottom = 10.dp),
                        )
                    }
                    HorizontalDivider(color = c.border)
                }
            } else {
                PropRow("계획 단위") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlanLevel.entries.forEach { lv ->
                            Pill(lv.label, s.level == lv, onClick = { vm.edit { it.copy(level = lv) } })
                        }
                    }
                }
                PropRow("기한") {
                    ValueButton("${Format.dateShort(s.date)}까지") { picker = Picker.DATE }
                    Text(Format.dDay(s.date, LocalDate.now()), fontSize = 12.sp, color = c.text3)
                }
            }

            // 알림 (항목마다 여러 개)
            Column {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("알림", fontSize = 13.sp, color = c.text2, modifier = Modifier.width(76.dp).padding(top = 9.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        s.alarms.forEach { m ->
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.surface2)
                                    .heightIn(min = 34.dp)
                                    .padding(start = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(Format.alarmChip(m, s.anchoredAtNine), fontSize = 13.sp, color = c.text, maxLines = 1, softWrap = false)
                                Box(
                                    Modifier.size(34.dp).clip(CircleShape).clickable { vm.removeAlarm(m) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "알림 삭제", tint = c.text3, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        Box {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, c.border, RoundedCornerShape(8.dp))
                                    .clickable { alarmMenu = true }
                                    .heightIn(min = 34.dp)
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("+ 추가", fontSize = 13.sp, color = c.text2)
                            }
                            DropdownMenu(expanded = alarmMenu, onDismissRequest = { alarmMenu = false }) {
                                alarmPresets(s.anchoredAtNine).forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(Format.alarmChip(m, s.anchoredAtNine)) },
                                        onClick = {
                                            vm.addAlarm(m)
                                            alarmMenu = false
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("직접 입력") },
                                    onClick = {
                                        alarmMenu = false
                                        picker = Picker.CUSTOM_ALARM
                                    },
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = c.border)
            }

            // 상위 목표 (위에서 아래로 나누기가 켜져 있을 때)
            if (s.linkDown && (parentOptions.isNotEmpty() || parentTitle != null)) {
                PropRow("상위 목표") {
                    ValueButton(parentTitle ?: "없음") { picker = Picker.PARENT }
                }
                HorizontalDivider(color = c.border)
            }

            // 카테고리
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("카테고리", fontSize = 13.sp, color = c.text2, modifier = Modifier.width(76.dp).padding(top = 9.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        categories.forEach { cat ->
                            Pill(
                                cat.name,
                                s.categoryId == cat.id,
                                onClick = { vm.edit { it.copy(categoryId = cat.id) } },
                                dot = Color(cat.color),
                            )
                        }
                    }
                }
                HorizontalDivider(color = c.border)
            }

            // 메모
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("메모", fontSize = 13.sp, color = c.text2, modifier = Modifier.width(76.dp))
                BasicTextField(
                    value = s.memo,
                    onValueChange = { v -> vm.edit { it.copy(memo = v) } },
                    textStyle = TextStyle(color = c.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    decorationBox = { inner ->
                        if (s.memo.isEmpty()) Text("메모 추가", color = c.text3, fontSize = 14.sp)
                        inner()
                    },
                )
            }

            s.error?.let {
                Text(it, color = c.danger, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
            }

            if (!s.isNew) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { picker = Picker.DELETE }) {
                    Text("이 할 일 삭제", color = c.danger, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    when (picker) {
        Picker.DATE -> {
            val state = rememberDatePickerState(
                initialSelectedDateMillis = s.date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            )
            DatePickerDialog(
                onDismissRequest = { picker = Picker.NONE },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { ms ->
                            val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                            vm.edit { it.copy(date = d) }
                        }
                        picker = Picker.NONE
                    }) { Text("확인") }
                },
                dismissButton = { TextButton(onClick = { picker = Picker.NONE }) { Text("취소") } },
            ) { DatePicker(state = state) }
        }
        Picker.START, Picker.END -> {
            val isStart = picker == Picker.START
            val initial = if (isStart) s.start else s.end % (24 * 60)
            val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
            AlertDialog(
                onDismissRequest = { picker = Picker.NONE },
                title = { Text(if (isStart) "시작 시간" else "끝나는 시간") },
                text = { TimePicker(state = state) },
                confirmButton = {
                    TextButton(onClick = {
                        val m = state.hour * 60 + state.minute
                        if (isStart) vm.setStart(m) else vm.setEnd(m)
                        picker = Picker.NONE
                    }) { Text("확인") }
                },
                dismissButton = { TextButton(onClick = { picker = Picker.NONE }) { Text("취소") } },
            )
        }
        Picker.CUSTOM_ALARM -> CustomAlarmDialog(
            anchoredAtNine = s.anchoredAtNine,
            onDismiss = { picker = Picker.NONE },
            onConfirm = { m ->
                vm.addAlarm(m)
                picker = Picker.NONE
            },
        )
        Picker.DELETE -> AlertDialog(
            onDismissRequest = { picker = Picker.NONE },
            title = { Text("이 할 일을 삭제할까요?") },
            text = {
                Text(if (s.repeatType != RepeatType.NONE) "반복되는 모든 회차와 완료 기록이 함께 지워져요." else "완료 기록과 알림도 함께 지워져요.")
            },
            confirmButton = {
                TextButton(onClick = {
                    picker = Picker.NONE
                    vm.delete()
                }) { Text("삭제", color = c.danger) }
            },
            dismissButton = { TextButton(onClick = { picker = Picker.NONE }) { Text("취소") } },
        )
        Picker.PARENT -> AlertDialog(
            onDismissRequest = { picker = Picker.NONE },
            title = { Text("상위 목표") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    ParentOption("없음", null, s.parentId == null) {
                        vm.edit { it.copy(parentId = null) }
                        picker = Picker.NONE
                    }
                    parentOptions.forEach { goal ->
                        ParentOption(
                            goal.title,
                            "${goal.level.label} · ${Format.dateShort(goal.date)}까지",
                            s.parentId == goal.id,
                        ) {
                            vm.edit { it.copy(parentId = goal.id) }
                            picker = Picker.NONE
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picker = Picker.NONE }) { Text("닫기") } },
        )
        Picker.NONE -> Unit
    }
}

@Composable
private fun ParentOption(title: String, caption: String?, selected: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .background(if (selected) c.surface2 else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            caption?.let { Text(it, color = c.text2, fontSize = 12.sp) }
        }
        if (selected) Text("✓", color = c.accent, fontSize = 15.sp)
    }
}

private fun alarmPresets(anchoredAtNine: Boolean): List<Int> =
    if (anchoredAtNine) listOf(0, 1440, 3 * 1440, 7 * 1440) else listOf(0, 5, 10, 30, 60, 1440)

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedTrackColor = AppTheme.colors.accent,
    checkedThumbColor = Color.White,
    checkedBorderColor = AppTheme.colors.accent,
)

@Composable
private fun CustomAlarmDialog(anchoredAtNine: Boolean, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var days by rememberSaveable { mutableStateOf("") }
    var hours by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    val total = (days.toIntOrNull() ?: 0) * 1440 + (hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (anchoredAtNine) "09:00 기준 얼마 전에 알릴까요?" else "시작 얼마 전에 알릴까요?") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("일", days) { v: String -> days = v },
                    Triple("시간", hours) { v: String -> hours = v },
                    Triple("분", minutes) { v: String -> minutes = v },
                ).forEach { (label, value, set) ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { v -> set(v.filter(Char::isDigit).take(3)) },
                        label = { Text(label) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(total) }) { Text("추가") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}
