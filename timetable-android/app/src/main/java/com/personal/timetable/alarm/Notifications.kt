package com.personal.timetable.alarm

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.personal.timetable.MainActivity
import com.personal.timetable.R
import com.personal.timetable.data.AlarmEntity
import com.personal.timetable.data.TodoEntity
import com.personal.timetable.domain.Format
import java.time.LocalDate

object Notifications {
    const val CHANNEL_TODO = "todo_alarm"

    fun createChannels(context: Context) {
        val channel = NotificationChannel(CHANNEL_TODO, "할 일 알림", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "할 일마다 설정한 시간에 울리는 알림"
            enableVibration(true)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun showTodoAlarm(context: Context, alarm: AlarmEntity, todo: TodoEntity, occurrence: LocalDate) {
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_TODO)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(todo.title)
            .setContentText(Format.alarmBody(todo, occurrence, alarm.minutesBefore))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        NotificationManagerCompat.from(context).notify(alarm.id.toInt(), notification)
    }
}
