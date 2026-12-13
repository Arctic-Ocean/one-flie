package com.personal.timetable.ui.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.personal.timetable.TimetableApp
import com.personal.timetable.alarm.DailySummary
import com.personal.timetable.data.AppSettings
import com.personal.timetable.data.CarryoverPolicy
import com.personal.timetable.data.ThemeMode
import com.personal.timetable.domain.Format
import com.personal.timetable.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class SettingsViewModel(private val app: TimetableApp) : ViewModel() {
    private val c = app.container
    val settings: StateFlow<AppSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val message = MutableStateFlow<String?>(null)

    private fun io(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    fun setLinkDown(v: Boolean) = io { c.settings.setLinkDown(v) }
    fun setLinkUp(v: Boolean) = io { c.settings.setLinkUp(v) }
    fun setCarryover(v: CarryoverPolicy) = io { c.settings.setCarryover(v) }
    fun setDefaultAlarm(v: Int) = io { c.settings.setDefaultAlarm(v) }
    fun setTheme(v: ThemeMode) = io { c.settings.setTheme(v) }

    fun setDailySummary(v: Boolean) = io {
        c.settings.setDailySummary(v)
        DailySummary.schedule(app, c.settings.current())
    }

    fun setDailyMinute(m: Int) = io {
        c.settings.setDailySummaryMinute(m)
        DailySummary.schedule(app, c.settings.current())
    }

    fun export(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            message.value = runCatching {
                val text = c.repository.exportBackup()
                app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                c.settings.setLastBackup(System.currentTimeMillis())
                "백업 파일을 저장했어요"
            }.getOrElse { "저장하지 못했어요 (${it.message})" }
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            message.value = runCatching {
                val text = app.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                c.repository.importBackup(text)
                "백업에서 복원했어요"
            }.getOrElse { it.message ?: "복원하지 못했어요" }
        }
    }

    fun reset() = io {
        c.repository.resetAll()
        message.value = "모든 기록을 지웠어요"
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { SettingsViewModel(this[APPLICATION_KEY] as TimetableApp) }
        }
    }
}

private enum class Ask { NONE, TIME, RESTORE, RESET }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var ask by rememberSaveable { mutableStateOf(Ask.NONE) }

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vm.message.value = null
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(vm::export)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::import)
    }

    Column(Modifier.fillMaxSize().background(c.bg).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = c.text2)
            }
            Text("설정", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.text)
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Section("계획 연동") {
                SwitchRow("위에서 아래로 나누기", "연간 → 월간 → 주간 → 하루로 목표를 나누고, 하위 항목으로 진행률 계산", s.linkDown, vm::setLinkDown)
                Divider()
                SwitchRow("아래에서 위로 모아보기", "하루 일정을 주간 · 월간 · 연간 화면에 모아 보여주기", s.linkUp, vm::setLinkUp)
            }
            Section("할 일과 알림") {
                ChoiceRow("못 끝낸 할 일", s.carryover.label, CarryoverPolicy.entries.map { it.label }) {
                    vm.setCarryover(CarryoverPolicy.entries[it])
                }
                Divider()
                val alarmOptions = listOf(-1, 0, 5, 10, 30, 60)
                ChoiceRow(
                    "새 할 일 기본 알림",
                    alarmLabel(s.defaultAlarm),
                    alarmOptions.map(::alarmLabel),
                ) { vm.setDefaultAlarm(alarmOptions[it]) }
                Divider()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("어제 달성률 알림", fontSize = 14.sp, color = c.text)
                        Text(
                            "매일 ${Format.minute(s.dailySummaryMinute)} (눌러서 시간 변경)",
                            fontSize = 12.sp,
                            color = c.text2,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { ask = Ask.TIME },
                        )
                    }
                    Switch(checked = s.dailySummary, onCheckedChange = vm::setDailySummary, colors = switchColors())
                }
            }
            Section("화면") {
                ChoiceRow("테마", s.theme.label, ThemeMode.entries.map { it.label }) { vm.setTheme(ThemeMode.entries[it]) }
            }
            Section("데이터 · 이 휴대폰에만 저장됨") {
                ActionRow(
                    "백업 파일 내보내기",
                    s.lastBackupMillis?.let { "마지막 ${formatMillis(it)}" },
                ) { exportLauncher.launch("시간표-백업-${LocalDate.now()}.json") }
                Divider()
                ActionRow("백업 파일에서 복원", null) { ask = Ask.RESTORE }
                Divider()
                ActionRow("모든 기록 초기화", null, danger = true) { ask = Ask.RESET }
            }
            Text(
                "백업 파일은 원하는 곳(내 파일, 구글 드라이브 등)에 저장할 수 있어요. 휴대폰을 바꾸거나 앱을 지우기 전에 내보내 두세요.",
                fontSize = 12.sp,
                color = c.text3,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    when (ask) {
        Ask.TIME -> {
            val state = rememberTimePickerState(s.dailySummaryMinute / 60, s.dailySummaryMinute % 60, is24Hour = true)
            AlertDialog(
                onDismissRequest = { ask = Ask.NONE },
                title = { Text("알림 시간") },
                text = { TimePicker(state = state) },
                confirmButton = {
                    TextButton(onClick = {
                        vm.setDailyMinute(state.hour * 60 + state.minute)
                        ask = Ask.NONE
                    }) { Text("확인") }
                },
                dismissButton = { TextButton(onClick = { ask = Ask.NONE }) { Text("취소") } },
            )
        }
        Ask.RESTORE -> AlertDialog(
            onDismissRequest = { ask = Ask.NONE },
            title = { Text("백업에서 복원할까요?") },
            text = { Text("지금 앱에 있는 할 일과 기록이 모두 백업 파일 내용으로 바뀌어요.") },
            confirmButton = {
                TextButton(onClick = {
                    ask = Ask.NONE
                    importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }) { Text("파일 고르기") }
            },
            dismissButton = { TextButton(onClick = { ask = Ask.NONE }) { Text("취소") } },
        )
        Ask.RESET -> AlertDialog(
            onDismissRequest = { ask = Ask.NONE },
            title = { Text("모든 기록을 지울까요?") },
            text = { Text("할 일, 목표, 완료 기록, 알림이 모두 지워지고 되돌릴 수 없어요. 먼저 백업 파일을 내보내 두는 것을 권해요.") },
            confirmButton = {
                TextButton(onClick = {
                    ask = Ask.NONE
                    vm.reset()
                }) { Text("초기화", color = c.danger) }
            },
            dismissButton = { TextButton(onClick = { ask = Ask.NONE }) { Text("취소") } },
        )
        Ask.NONE -> Unit
    }
}

private fun alarmLabel(m: Int) = when {
    m < 0 -> "없음"
    m == 0 -> "정시"
    else -> "${Format.duration(m)} 전"
}

private fun formatMillis(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M월 d일 HH:mm"))

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedTrackColor = AppTheme.colors.accent,
    checkedThumbColor = Color.White,
    checkedBorderColor = AppTheme.colors.accent,
)

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Text(title, fontSize = 12.sp, color = c.text3, modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(12.dp)),
        content = content,
    )
}

@Composable
private fun Divider() = HorizontalDivider(color = AppTheme.colors.border)

@Composable
private fun SwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = c.text)
            Text(desc, fontSize = 12.sp, color = c.text2)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, colors = switchColors())
    }
}

@Composable
private fun ChoiceRow(title: String, value: String, options: List<String>, onPick: (Int) -> Unit) {
    val c = AppTheme.colors
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clickable { open = true }.heightIn(min = 50.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontSize = 14.sp, color = c.text, modifier = Modifier.weight(1f))
            Text(value, fontSize = 13.sp, color = c.text2)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.align(Alignment.CenterEnd)) {
            options.forEachIndexed { i, label ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    open = false
                    onPick(i)
                })
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, trailing: String?, danger: Boolean = false, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 50.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 14.sp, color = if (danger) c.danger else c.text, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, fontSize = 12.sp, color = c.text3)
    }
}
