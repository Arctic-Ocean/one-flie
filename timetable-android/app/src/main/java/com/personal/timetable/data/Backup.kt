package com.personal.timetable.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** 백업 파일(JSON) 형식. 버전이 바뀌어도 읽을 수 있게 필드를 이름으로 저장합니다. */
data class BackupData(
    val categories: List<CategoryEntity>,
    val todos: List<TodoEntity>,
    val completions: List<CompletionEntity>,
    val alarms: List<AlarmEntity>,
)

object BackupCodec {
    private const val FORMAT = "timetable-backup"
    private const val VERSION = 1

    fun encode(data: BackupData): String {
        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
        root.put("categories", JSONArray().apply {
            data.categories.forEach {
                put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color).put("sortOrder", it.sortOrder))
            }
        })
        root.put("todos", JSONArray().apply {
            data.todos.forEach { t ->
                put(
                    JSONObject()
                        .put("id", t.id)
                        .put("title", t.title)
                        .put("memo", t.memo)
                        .put("type", t.type.name)
                        .put("level", t.level.name)
                        .put("date", t.date.toEpochDay())
                        .put("startMinute", t.startMinute ?: JSONObject.NULL)
                        .put("endMinute", t.endMinute ?: JSONObject.NULL)
                        .put("repeatType", t.repeatType.name)
                        .put("repeatDays", t.repeatDays)
                        .put("categoryId", t.categoryId ?: JSONObject.NULL)
                        .put("parentId", t.parentId ?: JSONObject.NULL)
                        .put("createdAt", t.createdAt),
                )
            }
        })
        root.put("completions", JSONArray().apply {
            data.completions.forEach {
                put(JSONObject().put("todoId", it.todoId).put("date", it.date.toEpochDay()).put("doneAt", it.doneAt))
            }
        })
        root.put("alarms", JSONArray().apply {
            data.alarms.forEach {
                put(JSONObject().put("id", it.id).put("todoId", it.todoId).put("minutesBefore", it.minutesBefore))
            }
        })
        return root.toString(2)
    }

    /** 잘못된 파일이면 IllegalArgumentException */
    fun decode(text: String): BackupData {
        val root = runCatching { JSONObject(text) }.getOrElse { throw IllegalArgumentException("백업 파일을 읽을 수 없어요") }
        require(root.optString("format") == FORMAT) { "이 앱의 백업 파일이 아니에요" }

        fun JSONObject.longOrNull(key: String): Long? = if (isNull(key) || !has(key)) null else getLong(key)
        fun JSONObject.intOrNull(key: String): Int? = if (isNull(key) || !has(key)) null else getInt(key)
        fun <T> JSONArray?.mapObjects(block: (JSONObject) -> T): List<T> =
            if (this == null) emptyList() else (0 until length()).map { block(getJSONObject(it)) }

        val categories = root.optJSONArray("categories").mapObjects {
            CategoryEntity(it.getLong("id"), it.getString("name"), it.getLong("color"), it.optInt("sortOrder"))
        }
        val todos = root.optJSONArray("todos").mapObjects {
            TodoEntity(
                id = it.getLong("id"),
                title = it.getString("title"),
                memo = it.optString("memo"),
                type = TodoType.valueOf(it.getString("type")),
                level = PlanLevel.valueOf(it.optString("level", PlanLevel.DAY.name)),
                date = LocalDate.ofEpochDay(it.getLong("date")),
                startMinute = it.intOrNull("startMinute"),
                endMinute = it.intOrNull("endMinute"),
                repeatType = RepeatType.valueOf(it.optString("repeatType", RepeatType.NONE.name)),
                repeatDays = it.optInt("repeatDays"),
                categoryId = it.longOrNull("categoryId"),
                parentId = it.longOrNull("parentId"),
                createdAt = it.optLong("createdAt"),
            )
        }
        val ids = todos.map { it.id }.toSet()
        val completions = root.optJSONArray("completions").mapObjects {
            CompletionEntity(it.getLong("todoId"), LocalDate.ofEpochDay(it.getLong("date")), it.optLong("doneAt"))
        }.filter { it.todoId in ids }
        val alarms = root.optJSONArray("alarms").mapObjects {
            AlarmEntity(it.getLong("id"), it.getLong("todoId"), it.getInt("minutesBefore"))
        }.filter { it.todoId in ids }
        return BackupData(categories, todos, completions, alarms)
    }
}
