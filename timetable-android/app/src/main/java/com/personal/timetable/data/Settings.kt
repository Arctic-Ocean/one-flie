package com.personal.timetable.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

enum class CarryoverPolicy(val label: String) {
    ASK("다음 날 아침에 묻기"),
    AUTO_TODAY("자동으로 오늘로 옮기기"),
    KEEP("그대로 두기"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("시스템 설정 따르기"),
    DARK("다크"),
    LIGHT("라이트"),
}

data class AppSettings(
    /** 위→아래: 목표를 상위 목표에 연결하고 하위 항목으로 진행률 계산 */
    val linkDown: Boolean = true,
    /** 아래→위: 하루 기록을 주간·월간·연간 화면에 모아 보여주기 */
    val linkUp: Boolean = true,
    val carryover: CarryoverPolicy = CarryoverPolicy.ASK,
    /** 새 할 일 기본 알림 (분 전), -1이면 없음 */
    val defaultAlarm: Int = 10,
    val dailySummary: Boolean = true,
    val dailySummaryMinute: Int = 8 * 60,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val lastCarryoverCheck: LocalDate? = null,
    val lastBackupMillis: Long? = null,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object K {
        val linkDown = booleanPreferencesKey("link_down")
        val linkUp = booleanPreferencesKey("link_up")
        val carryover = stringPreferencesKey("carryover")
        val defaultAlarm = intPreferencesKey("default_alarm")
        val dailySummary = booleanPreferencesKey("daily_summary")
        val dailySummaryMinute = intPreferencesKey("daily_summary_minute")
        val theme = stringPreferencesKey("theme")
        val lastCarryoverCheck = longPreferencesKey("last_carryover_check")
        val lastBackup = longPreferencesKey("last_backup")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map(::read)

    suspend fun current(): AppSettings = settings.first()

    private fun read(p: Preferences) = AppSettings(
        linkDown = p[K.linkDown] ?: true,
        linkUp = p[K.linkUp] ?: true,
        carryover = p[K.carryover]?.let { runCatching { CarryoverPolicy.valueOf(it) }.getOrNull() } ?: CarryoverPolicy.ASK,
        defaultAlarm = p[K.defaultAlarm] ?: 10,
        dailySummary = p[K.dailySummary] ?: true,
        dailySummaryMinute = p[K.dailySummaryMinute] ?: (8 * 60),
        theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        lastCarryoverCheck = p[K.lastCarryoverCheck]?.let(LocalDate::ofEpochDay),
        lastBackupMillis = p[K.lastBackup],
    )

    suspend fun setLinkDown(v: Boolean) = context.dataStore.edit { it[K.linkDown] = v }
    suspend fun setLinkUp(v: Boolean) = context.dataStore.edit { it[K.linkUp] = v }
    suspend fun setCarryover(v: CarryoverPolicy) = context.dataStore.edit { it[K.carryover] = v.name }
    suspend fun setDefaultAlarm(v: Int) = context.dataStore.edit { it[K.defaultAlarm] = v }
    suspend fun setDailySummary(v: Boolean) = context.dataStore.edit { it[K.dailySummary] = v }
    suspend fun setDailySummaryMinute(v: Int) = context.dataStore.edit { it[K.dailySummaryMinute] = v }
    suspend fun setTheme(v: ThemeMode) = context.dataStore.edit { it[K.theme] = v.name }
    suspend fun setLastCarryoverCheck(d: LocalDate) = context.dataStore.edit { it[K.lastCarryoverCheck] = d.toEpochDay() }
    suspend fun setLastBackup(millis: Long) = context.dataStore.edit { it[K.lastBackup] = millis }
}
