package com.personal.finanzas.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.personal.finanzas.Graph
import com.personal.finanzas.core.FinanceMath
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Programa alarmas locales para los recordatorios de corte, pago y vencimiento.
 * Se reprograma todo cada vez que cambian datos o ajustes, y una vez al día con WorkManager.
 * Las alarmas exactas se usan solo si Android las permite; si no, se usa una alarma
 * inexacta (puede llegar con algunos minutos de diferencia, pero conserva el día).
 */
object ReminderScheduler {

    const val ACTION_REMINDER = "com.personal.finanzas.action.REMINDER"
    const val EXTRA_SOURCE = "source"
    const val EXTRA_SOURCE_ID = "source_id"
    const val EXTRA_KIND = "kind"
    const val EXTRA_DAYS = "days"
    const val EXTRA_EVENT_DATE = "event_date"

    private const val PREFS = "finanzas_reminders"
    private const val KEY_ALARMS = "scheduled_alarms"
    private const val KEY_NEXT_REQUEST = "next_request_code"
    private const val WINDOW_DAYS = 60L
    private const val WORK_NAME = "finanzas_daily_refresh"
    private const val FIRST_REQUEST_CODE = 10_000

    @Synchronized
    fun rescheduleAll(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        cancelPrevious(app, alarmManager, prefs)

        val settings = Graph.repository.getSettings()
        if (!settings.notificationsEnabled) {
            prefs.edit().remove(KEY_ALARMS).apply()
            return
        }
        val today = now.toLocalDate()
        val overview = runCatching {
            Graph.repository.getOverview(today = today, recordSnapshot = false)
        }.getOrNull() ?: return
        val horizonEnd = today.plusDays(WINDOW_DAYS)
        val zone = ZoneId.systemDefault()
        val hour = settings.reminderHour
        val entries = JSONArray()
        var requestCode = prefs.getInt(KEY_NEXT_REQUEST, FIRST_REQUEST_CODE)
        if (requestCode < FIRST_REQUEST_CODE || requestCode > 1_000_000_000) requestCode = FIRST_REQUEST_CODE

        fun addAlarm(
            source: String,
            sourceId: Long,
            kind: String,
            days: Int,
            eventDate: LocalDate,
            triggerDate: LocalDate
        ) {
            if (triggerDate.isBefore(today) || triggerDate.isAfter(horizonEnd)) return
            val trigger = triggerDate.atTime(hour, 0).atZone(zone)
            if (!trigger.isAfter(now)) return
            val pendingIntent = buildPendingIntent(app, requestCode, source, sourceId, kind, days, eventDate)
            val triggerAtMillis = trigger.toInstant().toEpochMilli()
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (exactAllowed) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } catch (_: SecurityException) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            entries.put(
                JSONObject()
                    .put("req", requestCode)
                    .put("source", source)
                    .put("sourceId", sourceId)
                    .put("kind", kind)
                    .put("days", days)
                    .put("eventDate", eventDate.toString())
                    .put("triggerDate", triggerDate.toString())
            )
            requestCode++
        }

        for (cardView in overview.cards) {
            val card = cardView.card
            val currentMonth = YearMonth.from(today)

            // Cortes: mes actual y siguientes tres meses.
            for (offset in 0..3) {
                val cutDate = FinanceMath.clampDate(currentMonth.plusMonths(offset.toLong()), card.cutDay)
                if (cutDate.isBefore(today) || cutDate.isAfter(horizonEnd)) continue
                for (daysBefore in settings.cutDaysBefore.sortedDescending()) {
                    addAlarm(Notifications.SOURCE_CARD, card.id, Notifications.KIND_CUT, daysBefore, cutDate, cutDate.minusDays(daysBefore.toLong()))
                }
                if (settings.notifyOnCutDay) {
                    addAlarm(Notifications.SOURCE_CARD, card.id, Notifications.KIND_CUT, 0, cutDate, cutDate)
                }
            }

            // Fechas límite de pago: desde el mes anterior (para avisos de vencidos) hasta +3 meses.
            for (offset in -1..3) {
                val dueDate = FinanceMath.clampDate(currentMonth.plusMonths(offset.toLong()), card.dueDay)
                if (dueDate.isBefore(today.minusDays(8)) || dueDate.isAfter(horizonEnd.plusDays(8))) continue
                for (daysBefore in settings.dueDaysBefore.sortedDescending()) {
                    addAlarm(Notifications.SOURCE_CARD, card.id, Notifications.KIND_DUE, daysBefore, dueDate, dueDate.minusDays(daysBefore.toLong()))
                }
                if (settings.notifyOnDueDay) {
                    addAlarm(Notifications.SOURCE_CARD, card.id, Notifications.KIND_DUE, 0, dueDate, dueDate)
                }
                if (settings.notifyOverdue) {
                    for (lateDays in listOf(1, 3, 7)) {
                        addAlarm(Notifications.SOURCE_CARD, card.id, Notifications.KIND_OVERDUE, lateDays, dueDate, dueDate.plusDays(lateDays.toLong()))
                    }
                }
            }
        }

        // Deudas recurrentes: avisos antes del día de pago y el día del pago (sin vencidos).
        val currentMonth = YearMonth.from(today)
        for (recurring in overview.recurringExpenses) {
            for (offset in 0..3) {
                val dueDate = FinanceMath.clampDate(currentMonth.plusMonths(offset.toLong()), recurring.expense.paymentDay)
                if (dueDate.isBefore(today) || dueDate.isAfter(horizonEnd)) continue
                for (daysBefore in settings.dueDaysBefore.sortedDescending()) {
                    addAlarm(
                        Notifications.SOURCE_RECURRING,
                        recurring.expense.id,
                        Notifications.KIND_RECURRING,
                        daysBefore,
                        dueDate,
                        dueDate.minusDays(daysBefore.toLong())
                    )
                }
                if (settings.notifyOnDueDay) {
                    addAlarm(
                        Notifications.SOURCE_RECURRING,
                        recurring.expense.id,
                        Notifications.KIND_RECURRING,
                        0,
                        dueDate,
                        dueDate
                    )
                }
            }
        }

        prefs.edit()
            .putString(KEY_ALARMS, entries.toString())
            .putInt(KEY_NEXT_REQUEST, requestCode)
            .apply()
    }

    private fun buildPendingIntent(
        context: Context,
        requestCode: Int,
        source: String,
        sourceId: Long,
        kind: String,
        days: Int,
        eventDate: LocalDate
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_SOURCE, source)
            putExtra(EXTRA_SOURCE_ID, sourceId)
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_DAYS, days)
            putExtra(EXTRA_EVENT_DATE, eventDate.toString())
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancelPrevious(context: Context, alarmManager: AlarmManager, prefs: android.content.SharedPreferences) {
        val raw = prefs.getString(KEY_ALARMS, null) ?: return
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return
        for (i in 0 until array.length()) {
            val entry = array.optJSONObject(i) ?: continue
            val requestCode = entry.optInt("req", -1)
            if (requestCode < 0) continue
            val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMINDER)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    fun ensureDailyWorker(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderRefreshWorker>(24, TimeUnit.HOURS).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
