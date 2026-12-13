package com.personal.timetable.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personal.timetable.TimetableApp
import com.personal.timetable.data.TodoType
import com.personal.timetable.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** BroadcastReceiver에서 suspend 작업을 안전하게 끝까지 실행합니다. */
internal fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        if (alarmId < 0) return
        val occurrence = LocalDate.ofEpochDay(
            intent.getLongExtra(AlarmScheduler.EXTRA_OCCURRENCE, LocalDate.now().toEpochDay()),
        )
        val repo = (context.applicationContext as TimetableApp).container.repository
        runAsync {
            val alarm = repo.alarm(alarmId) ?: return@runAsync
            val todo = repo.get(alarm.todoId) ?: return@runAsync
            val doneDay = if (todo.type == TodoType.GOAL) todo.date else occurrence
            if (!repo.isDone(todo.id, doneDay)) {
                Notifications.showTodoAlarm(context, alarm, todo, occurrence)
            }
            // 반복 일정이면 다음 회차를 예약합니다.
            repo.scheduleAlarmsFor(todo.id)
        }
    }
}

/** 재부팅, 앱 업데이트, 시간·시간대 변경 시 알림을 다시 예약합니다. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as TimetableApp).container
        runAsync {
            container.repository.rescheduleAll()
            DailySummary.schedule(context, container.settings.current())
            WidgetUpdater.update(context)
        }
    }
}
