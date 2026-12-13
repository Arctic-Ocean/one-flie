package com.personal.timetable.widget

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.personal.timetable.MainActivity
import com.personal.timetable.TimetableApp
import com.personal.timetable.alarm.AlarmScheduler
import com.personal.timetable.alarm.runAsync
import com.personal.timetable.domain.DayItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object WidgetUpdater {
    suspend fun update(context: Context) {
        runCatching { TodayWidget().updateAll(context) }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

/** 일정이 시작하거나 끝나는 시각, 그리고 자정에 위젯을 새로 그립니다. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runAsync { WidgetUpdater.update(context) }
    }

    companion object {
        fun scheduleNext(context: Context, items: List<DayItem>, now: LocalDateTime) {
            val nowMin = now.hour * 60 + now.minute
            val next = items
                .filter { it.timed }
                .flatMap { listOf(it.startMin, it.endMin) }
                .filter { it in (nowMin + 1) until 24 * 60 }
                .minOrNull()
            val at = if (next != null) {
                now.toLocalDate().atStartOfDay().plusMinutes(next.toLong())
            } else {
                now.toLocalDate().plusDays(1).atStartOfDay()
            }
            val pending = PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, WidgetRefreshReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            AlarmScheduler.setExact(context, at.plusSeconds(1), pending)
        }
    }
}

class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as TimetableApp).container.repository
        val now = LocalDateTime.now()
        val items = repo.loadDay(now.toLocalDate())
        WidgetRefreshReceiver.scheduleNext(context, items, now)
        val snapshot = WidgetSnapshot.build(items, LocalDate.now(), LocalTime.now())
        provideContent { WidgetContent(snapshot) }
    }
}

private object WColors {
    val bg = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1E1E1E))
    val card = ColorProvider(day = Color(0xFFF1F1EF), night = Color(0xFF2A2A2A))
    val text = ColorProvider(day = Color(0xFF37352F), night = Color(0xFFEDEDED))
    val text2 = ColorProvider(day = Color(0xFF6F6E69), night = Color(0xFF9B9B9B))
    val now = ColorProvider(day = Color(0xFFD0502F), night = Color(0xFFF07A5A))
}

@Composable
private fun WidgetContent(s: WidgetSnapshot) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(WColors.bg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("오늘 할 일", style = TextStyle(color = WColors.text, fontSize = 15.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.width(8.dp))
            Text(s.dateLabel, maxLines = 1, style = TextStyle(color = WColors.text2, fontSize = 12.sp))
            Spacer(GlanceModifier.defaultWeight())
            Text("${s.done} / ${s.total}", maxLines = 1, style = TextStyle(color = WColors.text2, fontSize = 12.sp))
        }
        Spacer(GlanceModifier.height(10.dp))

        val highlight = s.highlight
        if (highlight != null) {
            val isNow = s.highlightLabel == "지금"
            Row(
                modifier = GlanceModifier.fillMaxWidth().cornerRadius(12.dp).background(WColors.card).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = GlanceModifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        s.highlightLabel ?: "",
                        maxLines = 1,
                        style = TextStyle(
                            color = if (isNow) WColors.now else WColors.text2,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(highlight.time, maxLines = 1, style = TextStyle(color = WColors.text2, fontSize = 12.sp))
                }
                Spacer(GlanceModifier.width(8.dp))
                Box(GlanceModifier.width(3.dp).height(30.dp).cornerRadius(2.dp).background(Color(highlight.color))) {}
                Spacer(GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        highlight.title,
                        maxLines = 1,
                        style = TextStyle(color = WColors.text, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(s.highlightSub, maxLines = 1, style = TextStyle(color = WColors.text2, fontSize = 12.sp))
                }
            }
            Spacer(GlanceModifier.height(6.dp))
        }

        if (s.rows.isEmpty() && highlight == null) {
            Box(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                Text(
                    if (s.total == 0) "오늘은 일정이 없어요" else "오늘 할 일을 모두 끝냈어요",
                    style = TextStyle(color = WColors.text2, fontSize = 13.sp),
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                items(s.rows, itemId = { it.key }) { row ->
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            row.time,
                            maxLines = 1,
                            modifier = GlanceModifier.width(52.dp),
                            style = TextStyle(color = WColors.text2, fontSize = 12.sp),
                        )
                        Box(GlanceModifier.size(7.dp).cornerRadius(4.dp).background(Color(row.color))) {}
                        Spacer(GlanceModifier.width(10.dp))
                        Text(row.title, maxLines = 1, style = TextStyle(color = WColors.text, fontSize = 14.sp))
                    }
                }
            }
        }

        if (s.done > 0 || s.overdue > 0) {
            val parts = buildList {
                if (s.done > 0) add("완료 ${s.done}개")
                if (s.overdue > 0) add("지난 미완료 ${s.overdue}개")
            }
            Text(
                parts.joinToString(" · "),
                modifier = GlanceModifier.padding(top = 6.dp),
                style = TextStyle(color = WColors.text2, fontSize = 11.sp),
            )
        }
    }
}
