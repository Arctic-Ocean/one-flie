package com.personal.timetable.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromDate(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun toDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)
}

private const val SCHEDULE_ON_DAY =
    "SELECT * FROM todos WHERE type = 'SCHEDULE' AND " +
        "((repeatType = 'NONE' AND date = :day) OR (repeatType != 'NONE' AND date <= :day))"

@Dao
interface TodoDao {
    /** 그날 나올 수 있는 일정 후보 (반복 규칙은 Kotlin에서 한 번 더 거릅니다) */
    @Query(SCHEDULE_ON_DAY)
    fun observeScheduleCandidates(day: LocalDate): Flow<List<TodoEntity>>

    @Query(SCHEDULE_ON_DAY)
    suspend fun scheduleCandidates(day: LocalDate): List<TodoEntity>

    @Query("SELECT * FROM todos WHERE type = 'GOAL' ORDER BY date")
    fun observeGoals(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos WHERE id = :id")
    suspend fun get(id: Long): TodoEntity?

    @Query("SELECT * FROM todos")
    suspend fun all(): List<TodoEntity>

    @Insert
    suspend fun insert(todo: TodoEntity): Long

    @Update
    suspend fun update(todo: TodoEntity)

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM completions WHERE date = :day")
    fun observeCompletions(day: LocalDate): Flow<List<CompletionEntity>>

    @Query("SELECT * FROM completions WHERE date = :day")
    suspend fun completions(day: LocalDate): List<CompletionEntity>

    @Query("SELECT c.* FROM completions c INNER JOIN todos t ON t.id = c.todoId WHERE t.type = 'GOAL'")
    fun observeGoalCompletions(): Flow<List<CompletionEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM completions WHERE todoId = :todoId AND date = :day)")
    suspend fun isDone(todoId: Long, day: LocalDate): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(completion: CompletionEntity)

    @Query("DELETE FROM completions WHERE todoId = :todoId AND date = :day")
    suspend fun deleteCompletion(todoId: Long, day: LocalDate)

    @Query("SELECT * FROM alarms WHERE todoId = :todoId ORDER BY minutesBefore")
    suspend fun alarmsFor(todoId: Long): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun alarm(id: Long): AlarmEntity?

    @Insert
    suspend fun insertAlarms(alarms: List<AlarmEntity>): List<Long>

    @Query("DELETE FROM alarms WHERE todoId = :todoId")
    suspend fun deleteAlarms(todoId: Long)

    // 전체 데이터 (모아보기·통계·백업)
    @Query("SELECT * FROM todos")
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM completions")
    fun observeAllCompletions(): Flow<List<CompletionEntity>>

    @Query("SELECT * FROM completions")
    suspend fun allCompletions(): List<CompletionEntity>

    @Query("SELECT * FROM alarms")
    suspend fun allAlarms(): List<AlarmEntity>

    @Insert
    suspend fun insertTodos(todos: List<TodoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletions(completions: List<CompletionEntity>)

    @Query("DELETE FROM todos")
    suspend fun deleteAllTodos()

    @Query("DELETE FROM completions")
    suspend fun deleteAllCompletions()

    @Query("DELETE FROM alarms")
    suspend fun deleteAllAlarms()

    @Query("DELETE FROM completions WHERE todoId = :todoId")
    suspend fun deleteCompletionsOf(todoId: Long)

    @Query("UPDATE todos SET parentId = NULL WHERE parentId = :parentId")
    suspend fun detachChildren(parentId: Long)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder")
    suspend fun all(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

/** 색약 검증을 통과한 기본 카테고리 색 */
val DEFAULT_CATEGORIES = listOf(
    "공부" to 0xFF338CEDL,
    "업무" to 0xFFE76624L,
    "생활" to 0xFF00A888L,
    "취미" to 0xFF9887EFL,
    "운동" to 0xFFE24D8BL,
)

@Database(
    entities = [TodoEntity::class, CompletionEntity::class, AlarmEntity::class, CategoryEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun todoDao(): TodoDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "timetable.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        DEFAULT_CATEGORIES.forEachIndexed { index, (name, color) ->
                            db.execSQL(
                                "INSERT INTO categories (name, color, sortOrder) VALUES (?, ?, ?)",
                                arrayOf<Any>(name, color, index),
                            )
                        }
                    }
                })
                .build()
    }
}
