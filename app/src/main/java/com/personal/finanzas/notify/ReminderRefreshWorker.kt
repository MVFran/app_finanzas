package com.personal.finanzas.notify

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.personal.finanzas.Graph

/** Trabajo diario: actualiza la foto del patrimonio y mantiene la ventana de 60 días de alarmas. */
class ReminderRefreshWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {
    override fun doWork(): Result {
        return try {
            Graph.repository.getOverview(recordSnapshot = true)
            ReminderScheduler.rescheduleAll(applicationContext)
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}
