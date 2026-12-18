package io.github.korrozyf.mychecklists

import android.app.Application
import android.content.Context
import io.github.korrozyf.mychecklists.data.AppSettings
import io.github.korrozyf.mychecklists.data.ChecklistRepository
import io.github.korrozyf.mychecklists.reminder.ReminderScheduler
import io.github.korrozyf.mychecklists.widget.ChecklistWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.io.File

class MyChecklistsApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var repository: ChecklistRepository
        private set
    lateinit var settings: AppSettings
        private set

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        settings = AppSettings(this)
        repository = ChecklistRepository(File(filesDir, "checklists.json"), appScope)
        ReminderScheduler.createChannel(this)
        repository.addListener { old, new -> ReminderScheduler.onDataChanged(this, old, new) }
        appScope.launch {
            repository.data.drop(1).debounce(300).collect { ChecklistWidget.refreshAll(this@MyChecklistsApp) }
        }
        appScope.launch {
            settings.settings.drop(1).collect { ChecklistWidget.refreshAll(this@MyChecklistsApp) }
        }
    }
}

val Context.app: MyChecklistsApp get() = applicationContext as MyChecklistsApp
