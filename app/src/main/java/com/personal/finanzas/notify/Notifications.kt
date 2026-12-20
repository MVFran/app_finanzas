package com.personal.finanzas.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.personal.finanzas.Graph
import com.personal.finanzas.MainActivity
import com.personal.finanzas.R
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.SurchargeEstimate
import java.time.LocalDate

object Notifications {

    const val KIND_CUT = "CUT"
    const val KIND_DUE = "DUE"
    const val KIND_OVERDUE = "OVERDUE"

    private const val CHANNEL_PAYMENTS = "pagos_recordatorios"
    private const val CHANNEL_CUTS = "cortes_recordatorios"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val payments = NotificationChannel(
            CHANNEL_PAYMENTS,
            "Pagos y vencimientos",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Recordatorios de fechas límite, pagos vencidos y recargos estimados."
            enableVibration(true)
        }
        val cuts = NotificationChannel(
            CHANNEL_CUTS,
            "Cortes de tarjeta",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos antes y el día del corte de cada tarjeta."
        }
        manager.createNotificationChannel(payments)
        manager.createNotificationChannel(cuts)
    }

    fun hasPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showTestNotification(context: Context) {
        if (!hasPermission(context)) return
        val body = "Así te avisaremos de cortes, pagos próximos y recargos estimados."
        val notification = NotificationCompat.Builder(context, CHANNEL_PAYMENTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0F3D2E.toInt())
            .setContentTitle("Notificaciones de Finanzas activas")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, "inicio", 999_999))
            .build()
        safeNotify(context, 999_999, notification)
    }

    const val SOURCE_CARD = "CARD"
    const val SOURCE_RECURRING = "RECURRING"
    const val KIND_RECURRING = "RECURRING"

    fun showReminder(
        context: Context,
        source: String,
        sourceId: Long,
        kind: String,
        days: Int,
        eventDateRaw: String
    ) {
        if (!hasPermission(context)) return
        val overview = runCatching { Graph.repository.getOverview(recordSnapshot = false) }.getOrNull() ?: return
        val eventDate = runCatching { LocalDate.parse(eventDateRaw) }.getOrNull()

        if (source == SOURCE_RECURRING || kind == KIND_RECURRING) {
            val recurring = overview.recurringById(sourceId) ?: return
            val name = recurring.expense.name
            val title = when (days) {
                0 -> "Hoy vence: $name"
                1 -> "Pago recurrente: $name mañana"
                else -> "Pago recurrente: $name en $days días"
            }
            val body = "Monto: ${FinanceMath.formatMoney(recurring.expense.amountCents)}. " +
                "Se repite cada mes el día ${recurring.expense.paymentDay}." +
                (eventDate?.let { " Próximo pago: ${FinanceMath.formatDayMonth(it)}." } ?: "")
            postReminder(
                context = context,
                notificationId = notificationId(sourceId, kindCode = 4, days = days),
                channel = CHANNEL_PAYMENTS,
                tab = "pagos",
                title = title,
                body = body
            )
            return
        }

        val card = overview.cardById(sourceId) ?: return
        val name = card.card.name
        val title: String
        val body: String
        val channel: String
        val tab: String

        when (kind) {
            KIND_CUT -> {
                channel = CHANNEL_CUTS
                tab = "deudas"
                // Si la tarjeta ya no tiene deuda, no vale la pena avisar del corte.
                if (card.totalDebtCents <= 0L) return
                val cutDate = eventDate ?: LocalDate.parse(card.nextCutDate)
                title = when (days) {
                    0 -> "Hoy es el corte de $name"
                    1 -> "Corte de $name mañana"
                    else -> "Corte de $name en $days días"
                }
                val debtText = "Deuda actual: ${FinanceMath.formatMoney(card.totalDebtCents)}."
                val paymentText = if (card.requiredNowCents > 0L) {
                    val nextDate = card.nextDueDate?.let { LocalDate.parse(it) }
                        ?: LocalDate.parse(card.nextDueCalendarDate)
                    " Próximo pago: ${FinanceMath.formatMoney(card.requiredNowCents)} (${FinanceMath.formatDayMonth(nextDate)})."
                } else {
                    ""
                }
                body = "Corte: ${FinanceMath.formatDayMonth(cutDate)}. $debtText$paymentText"
            }

            KIND_DUE -> {
                channel = CHANNEL_PAYMENTS
                tab = "pagos"
                if (card.requiredNowCents <= 0L) return
                title = when (days) {
                    0 -> "Hoy vence el pago de $name"
                    1 -> "Pago de $name mañana"
                    else -> "Pago de $name en $days días"
                }
                val dueDate = card.nextDueDate?.let { LocalDate.parse(it) }
                    ?: LocalDate.parse(card.nextDueCalendarDate)
                body = buildDueBody(
                    baseCents = card.requiredNowCents,
                    dueLabel = "vence ${FinanceMath.formatDayMonth(dueDate)}",
                    surcharge = card.surcharge
                )
            }

            KIND_OVERDUE -> {
                channel = CHANNEL_PAYMENTS
                tab = "pagos"
                if (card.overdueCents <= 0L) return
                title = "Pago vencido: $name"
                val surcharge = FinanceMath.surchargeEstimate(
                    card.overdueCents,
                    card.card.annualRateBps,
                    card.card.lateFeeCents
                )
                val base = "Adeudo vencido: ${FinanceMath.formatMoney(card.overdueCents)}."
                body = if (surcharge != null) {
                    "$base Si no pagas, podrías deber ~${FinanceMath.formatMoney(card.overdueCents + surcharge.totalCents)} " +
                        "(+${FinanceMath.formatMoney(surcharge.totalCents)} est.)."
                } else {
                    "$base Regulariza tu pago para evitar más intereses y comisiones."
                }
            }

            else -> return
        }

        val kindCode = when (kind) {
            KIND_CUT -> 1
            KIND_DUE -> 2
            else -> 3
        }
        postReminder(
            context = context,
            notificationId = notificationId(sourceId, kindCode, days),
            channel = channel,
            tab = tab,
            title = title,
            body = body
        )
    }

    private fun postReminder(
        context: Context,
        notificationId: Int,
        channel: String,
        tab: String,
        title: String,
        body: String
    ) {
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0F3D2E.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, tab, notificationId))
            .build()
        safeNotify(context, notificationId, notification)
    }

    private fun buildDueBody(baseCents: Long, dueLabel: String, surcharge: SurchargeEstimate?): String {
        val base = "Pago estimado: ${FinanceMath.formatMoney(baseCents)} ($dueLabel)."
        return if (surcharge != null && surcharge.totalCents > 0L) {
            "$base Si no pagas, podrías deber ~${FinanceMath.formatMoney(surcharge.totalWithSurchargeCents)} " +
                "(+${FinanceMath.formatMoney(surcharge.totalCents)} est.)."
        } else {
            "$base Si no pagas, podrían generarse intereses y comisiones."
        }
    }

    private fun notificationId(cardId: Long, kindCode: Int, days: Int): Int {
        val base = ((cardId % 1_000_000L).toInt()) * 1000
        return base + kindCode * 100 + days.coerceIn(0, 99)
    }

    private fun contentIntent(context: Context, tab: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_TAB, tab)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun safeNotify(context: Context, id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // El permiso pudo revocarse entre la verificación y el envío.
        }
    }
}
