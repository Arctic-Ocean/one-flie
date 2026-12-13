package com.personal.timetable.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/** SCHEDULE: 날짜(+선택적으로 시간)가 있는 일정, GOAL: 기한만 있는 목표 */
enum class TodoType { SCHEDULE, GOAL }

/** 목표가 속한 계획 단위 */
enum class PlanLevel(val label: String) {
    DAY("하루"), WEEK("주간"), MONTH("월간"), YEAR("연간")
}

enum class RepeatType(val label: String) {
    NONE("안 함"), DAILY("매일"), WEEKLY("매주"), MONTHLY("매월")
}

@Entity(
    tableName = "todos",
    indices = [Index("date"), Index("type")],
)
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val memo: String = "",
    val type: TodoType = TodoType.SCHEDULE,
    val level: PlanLevel = PlanLevel.DAY,
    /** SCHEDULE: 일정 날짜(반복이면 시작일), GOAL: 기한 */
    val date: LocalDate,
    /** 0~1439, null이면 시간 미정 */
    val startMinute: Int? = null,
    /** 1~1440 */
    val endMinute: Int? = null,
    val repeatType: RepeatType = RepeatType.NONE,
    /** WEEKLY일 때 요일 비트 (월=1, 화=2, … 일=64) */
    val repeatDays: Int = 0,
    val categoryId: Long? = null,
    /** 상위 목표 (계획 연동용, 2차 버전에서 사용) */
    val parentId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** 할 일 완료 기록. 반복 일정은 날짜마다 따로 완료됩니다. */
@Entity(
    tableName = "completions",
    primaryKeys = ["todoId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = TodoEntity::class,
            parentColumns = ["id"],
            childColumns = ["todoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("date")],
)
data class CompletionEntity(
    val todoId: Long,
    val date: LocalDate,
    val doneAt: Long = System.currentTimeMillis(),
)

/** 항목별 알림. minutesBefore분 전에 울립니다 (시간 미정·목표는 09:00 기준). */
@Entity(
    tableName = "alarms",
    foreignKeys = [
        ForeignKey(
            entity = TodoEntity::class,
            parentColumns = ["id"],
            childColumns = ["todoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("todoId")],
)
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val todoId: Long,
    val minutesBefore: Int,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** ARGB */
    val color: Long,
    val sortOrder: Int = 0,
)
