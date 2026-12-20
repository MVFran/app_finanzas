package com.personal.finanzas

import android.app.Application
import android.content.Context
import com.personal.finanzas.data.FinanceDatabase
import com.personal.finanzas.data.FinanceRepository
import com.personal.finanzas.notify.Notifications
import com.personal.finanzas.notify.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow

class FinanzasApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
    }
}

/** Contenedor de dependencias muy sencillo, sin frameworks de inyección. */
object Graph {
    lateinit var appContext: Context
        private set
    lateinit var repository: FinanceRepository
        private set

    private var initialized = false

    /** Pestaña que debe abrirse cuando se toca una notificación. */
    val pendingTab = MutableStateFlow<String?>(null)

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        val database = FinanceDatabase(appContext)
        val prefs = appContext.getSharedPreferences("finanzas_settings", Context.MODE_PRIVATE)
        repository = FinanceRepository(database, prefs)
        initialized = true
        runCatching { repository.migrateLegacyNextIncomeIfNeeded() }
        Notifications.createChannels(appContext)
        runCatching { ReminderScheduler.ensureDailyWorker(appContext) }
    }

    fun openTab(tab: String) {
        pendingTab.value = tab
    }

    /** Solo para pruebas: cierra la base y limpia el contenedor entre escenarios. */
    fun resetForTests() {
        if (initialized) {
            runCatching { repository.close() }
        }
        initialized = false
        pendingTab.value = null
    }
}
