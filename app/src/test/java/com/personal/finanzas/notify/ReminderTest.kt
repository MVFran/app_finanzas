package com.personal.finanzas.notify

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.personal.finanzas.FinanzasApp
import com.personal.finanzas.Graph
import com.personal.finanzas.data.AppSettings
import com.personal.finanzas.data.FinanceRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FinanzasApp::class)
class ReminderTest {

    private lateinit var context: Context
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        Graph.resetForTests()
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("finanzas.db")
        context.getSharedPreferences("finanzas_settings", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("finanzas_reminders", Context.MODE_PRIVATE).edit().clear().commit()
        Graph.init(context)
        repository = Graph.repository
    }

    @After
    fun tearDown() {
        Graph.resetForTests()
    }

    @Test
    fun schedulesCutAndDueRemindersWithinSixtyDayWindow() {
        val cardId = repository.addCard("Nu Crédito", "Nu", 15, 25, 4_000_000, 4500, 30_000)
        repository.addPurchase(cardId, "Laptop", LocalDate.of(2026, 3, 10), 100_000, false, 1, 0, "")
        repository.saveSettings(
            AppSettings(
                notificationsEnabled = true,
                cutDaysBefore = setOf(3, 1),
                notifyOnCutDay = true,
                dueDaysBefore = setOf(5, 3, 1),
                notifyOnDueDay = true,
                notifyOverdue = true,
                reminderHour = 9
            )
        )

        val now = ZonedDateTime.of(2026, 3, 10, 7, 0, 0, 0, ZoneId.systemDefault())
        ReminderScheduler.rescheduleAll(context, now)
        // Llamar dos veces no debe duplicar alarmas: primero se cancelan las anteriores.
        ReminderScheduler.rescheduleAll(context, now)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(20, alarms.size)
        val triggers = alarms.map { it.triggerAtTime }.toSet()
        fun trigger(date: LocalDate): Long =
            date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 3, 12)))) // 3 días antes del corte
        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 3, 15)))) // día del corte
        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 3, 20)))) // 5 días antes del pago
        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 3, 25)))) // día límite
        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 3, 26)))) // vencido +1
        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 4, 25)))) // siguiente límite
        assertFalse(triggers.contains(trigger(LocalDate.of(2026, 5, 15)))) // fuera de la ventana de 60 días

        repository.saveSettings(repository.getSettings().copy(notificationsEnabled = false))
        ReminderScheduler.rescheduleAll(context, now)
        assertEquals(0, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun dueNotificationIncludesEstimatedSurcharge() {
        val today = LocalDate.now()
        val cutDate = today.plusDays(1)
        val dueDate = today.plusDays(4)
        val cardId = repository.addCard(
            "Nu Crédito", "Nu", cutDate.dayOfMonth, dueDate.dayOfMonth, 4_000_000, 4500, 30_000
        )
        repository.addPurchase(cardId, "Laptop", today, 100_000, false, 1, 0, "")

        val app = context as Application
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(Notifications.hasPermission(context))

        Notifications.showReminder(context, Notifications.SOURCE_CARD, cardId, Notifications.KIND_DUE, 3, dueDate.toString())
        Notifications.showReminder(context, Notifications.SOURCE_CARD, cardId, Notifications.KIND_CUT, 1, cutDate.toString())

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifications = shadowOf(manager).allNotifications
        assertTrue(notifications.size >= 2)

        fun body(notification: Notification): String {
            val extras = notification.extras
            return extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: ""
        }

        val due = notifications.firstOrNull {
            it.extras.getString(Notification.EXTRA_TITLE) == "Pago de Nu Crédito en 3 días"
        }
        assertNotNull(due)
        val dueBody = body(due!!)
        assertTrue(dueBody.contains("Pago estimado: \$1,000.00"))
        assertTrue(dueBody.contains("vence ${com.personal.finanzas.core.FinanceMath.formatDayMonth(dueDate)}"))
        assertTrue(dueBody.contains("+\$391.50 est."))
        assertTrue(dueBody.contains("1,391.50"))

        val cut = notifications.firstOrNull {
            it.extras.getString(Notification.EXTRA_TITLE) == "Corte de Nu Crédito mañana"
        }
        assertNotNull(cut)
        val cutBody = body(cut!!)
        assertTrue(cutBody.contains("Corte: ${com.personal.finanzas.core.FinanceMath.formatDayMonth(cutDate)}."))
        assertTrue(cutBody.contains("Deuda actual: \$1,000.00."))
        assertTrue(cutBody.contains("Próximo pago: \$1,000.00"))

        val testNotification = notifications.firstOrNull {
            it.extras.getString(Notification.EXTRA_TITLE) == "Notificaciones de Finanzas activas"
        }
        assertEquals(null, testNotification)
    }
    @Test
    fun schedulesAndBuildsRecurringReminder() {
        val recurringId = repository.addRecurringExpense("Renta", 500_000, 25, "Casa")
        repository.saveSettings(
            AppSettings(
                notificationsEnabled = true,
                cutDaysBefore = setOf(3, 1),
                dueDaysBefore = setOf(5, 3, 1),
                notifyOnDueDay = true,
                notifyOverdue = true,
                reminderHour = 9
            )
        )
        val now = ZonedDateTime.of(2026, 3, 10, 7, 0, 0, 0, ZoneId.systemDefault())
        ReminderScheduler.rescheduleAll(context, now)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarms = shadowOf(alarmManager).scheduledAlarms
        // Mar 25: 20, 22, 24 y 25. Abr 25: 20, 22, 24 y 25. Mayo queda fuera de la ventana de 60 días.
        assertEquals(8, alarms.size)
        fun trigger(date: LocalDate): Long =
            date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val triggers = alarms.map { it.triggerAtTime }.toSet()
        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 3, 20))))
        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 3, 25))))
        assertTrue(triggers.contains(trigger(LocalDate.of(2026, 4, 25))))
        assertFalse(triggers.contains(trigger(LocalDate.of(2026, 5, 25))))

        val app = context as Application
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Notifications.showReminder(
            context, Notifications.SOURCE_RECURRING, recurringId, Notifications.KIND_RECURRING, 3, "2026-03-25"
        )
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(manager).allNotifications.firstOrNull {
            it.extras.getString(Notification.EXTRA_TITLE) == "Pago recurrente: Renta en 3 días"
        }
        assertNotNull(notification)
        val extras = notification!!.extras
        val body = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: ""
        assertTrue(body.contains("Monto: \$5,000.00."))
        assertTrue(body.contains("Se repite cada mes el día 25."))
        assertTrue(body.contains("Próximo pago: 25 mar."))
    }

}
