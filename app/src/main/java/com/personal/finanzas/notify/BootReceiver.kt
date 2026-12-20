package com.personal.finanzas.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reprograma las alarmas después de reiniciar, actualizar la app o cambiar hora/zona. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in ALLOWED_ACTIONS) return
        val pendingResult = goAsync()
        Thread {
            try {
                ReminderScheduler.rescheduleAll(context)
            } catch (_: Throwable) {
                // Si falla, la app reprogramará al abrirse o en la siguiente ejecución diaria.
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    companion object {
        private val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED
        )
    }
}
