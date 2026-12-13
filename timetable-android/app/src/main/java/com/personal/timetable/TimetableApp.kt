package com.personal.timetable

import android.app.Application
import android.content.Context
import com.personal.timetable.alarm.AlarmScheduler
import com.personal.timetable.alarm.DailySummary
import com.personal.timetable.alarm.Notifications
import com.personal.timetable.data.AppDatabase
import com.personal.timetable.data.Carryover
import com.personal.timetable.data.SettingsRepository
import com.personal.timetable.data.TodoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 앱 전체에서 공유하는 객체 (간단한 수동 의존성 주입) */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.build(context)
    val alarmScheduler = AlarmScheduler(context)
    val repository = TodoRepository(context, database, alarmScheduler)
    val settings = SettingsRepository(context)
    val carryover = Carryover(repository, settings)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

class TimetableApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        DailySummary.createChannel(this)
        container.appScope.launch { DailySummary.schedule(this@TimetableApp, container.settings.current()) }
    }
}
