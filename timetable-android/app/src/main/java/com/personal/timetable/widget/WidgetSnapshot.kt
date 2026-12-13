package com.personal.timetable.widget

import com.personal.timetable.domain.DayItem
import com.personal.timetable.domain.Format
import java.time.LocalDate
import java.time.LocalTime

data class WidgetRow(val key: Long, val time: String, val title: String, val color: Long)

/** 위젯에 그릴 내용. 안드로이드와 무관한 순수 계산이라 테스트할 수 있습니다. */
data class WidgetSnapshot(
    val dateLabel: String,
    val done: Int,
    val total: Int,
    /** "지금" 또는 "다음" (없으면 null) */
    val highlightLabel: String?,
    val highlight: WidgetRow?,
    val highlightSub: String,
    val rows: List<WidgetRow>,
    val overdue: Int,
) {
    companion object {
        fun build(items: List<DayItem>, today: LocalDate, now: LocalTime): WidgetSnapshot {
            val nowMin = now.hour * 60 + now.minute
            val open = items.filter { !it.done }
            val current = open
                .filter { it.timed && it.startMin <= nowMin && nowMin < it.endMin }
                .minByOrNull { it.startMin }
            val next = if (current == null) {
                open.filter { it.timed && it.startMin > nowMin }.minByOrNull { it.startMin }
            } else {
                null
            }
            val highlight = current ?: next
            val rest = open
                .filter { it.timed && it.endMin > nowMin && it != highlight }
                .sortedBy { it.startMin } +
                open.filter { !it.timed }
            return WidgetSnapshot(
                dateLabel = Format.dateShort(today),
                done = items.count { it.done },
                total = items.size,
                highlightLabel = when {
                    current != null -> "지금"
                    next != null -> "다음"
                    else -> null
                },
                highlight = highlight?.let(::row),
                highlightSub = when {
                    current != null -> "${Format.minute(current.endMin)}까지"
                    next != null -> "${Format.minute(next.startMin)} 시작"
                    else -> ""
                },
                rows = rest.map(::row),
                overdue = open.count { it.timed && it.endMin <= nowMin },
            )
        }

        private fun row(item: DayItem) = WidgetRow(
            key = item.id,
            time = if (item.timed) Format.minute(item.startMin) else "—",
            title = item.title,
            color = item.color,
        )
    }
}
