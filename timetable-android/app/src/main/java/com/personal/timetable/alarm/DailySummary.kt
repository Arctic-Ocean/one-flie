package com.personal.timetable.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.personal.timetable.MainActivity
import com.personal.timetable.R
import com.personal.timetable.TimetableApp
import com.personal.timetable.data.AppSettings
import com.personal.timetable.domain.DayCount
import java.time.LocalDate
import java.time.LocalDateTime

/** 매일 아침 "어제 달성률" 알림 */
object DailySummary {
    const val CHANNEL = "daily_summary"
    private const val NOTIFICATION_ID = Int.MAX_VALUE - 1

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "어제 달성률", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "매일 아침 어제 할 일을 얼마나 끝냈는지 알려줘요"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun pending(context: Context) = PendingIntent.getBroadcast(
        context,
        1,
        Intent(context, DailySummaryReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(context: Context, settings: AppSettings) {
        val pi = pending(context)
        if (!settings.dailySummary) {
            context.getSystemService(AlarmManager::class.java).cancel(pi)
            return
        }
        val now = LocalDateTime.now()
        var at = now.toLocalDate().atStartOfDay().plusMinutes(settings.dailySummaryMinute.toLong())
        if (!at.isAfter(now)) at = at.plusDays(1)
        AlarmScheduler.setExact(context, at, pi)
    }

    /** 알림 문구 (테스트하기 쉽게 분리) */
    fun texts(yesterday: DayCount, dayBefore: DayCount, pendingCount: Int): Pair<String, String>? {
        val rate = yesterday.rate
        if (rate == null && pendingCount == 0) return null
        val title = if (rate == null) "어제는 계획된 할 일이 없었어요" else "어제 달성률 $rate%"
        val parts = mutableListOf<String>()
        if (rate != null) {
            parts += "${yesterday.total}개 중 ${yesterday.done}개 완료"
            dayBefore.rate?.let { prev ->
                val diff = rate - prev
                parts += when {
                    diff > 0 -> "그저께보다 ${diff}%p 올랐어요"
                    diff < 0 -> "그저께보다 ${-diff}%p 낮아요"
                    else -> "그저께와 같아요"
                }
            }
        }
        if (pendingCount > 0) parts += "못 끝낸 ${pendingCount}개를 정리해 주세요"
        return title to parts.joinToString(" · ")
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, title: String, body: String) {
        if (!Notifications.canNotify(context)) return
        val open = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
    }
}

class DailySummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as TimetableApp).container
        runAsync {
            val settings = container.settings.current()
            if (settings.dailySummary) {
                val today = LocalDate.now()
                val pendingItems = container.carryover.pending(today)
                val plan = container.repository.loadPlan()
                DailySummary.texts(
                    plan.countOn(today.minusDays(1)),
                    plan.countOn(today.minusDays(2)),
                    pendingItems.size,
                )?.let { (title, body) -> DailySummary.show(context, title, body) }
            }
            DailySummary.schedule(context, settings)
        }
    }
}
