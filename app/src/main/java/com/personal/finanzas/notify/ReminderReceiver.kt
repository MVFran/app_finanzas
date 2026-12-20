package com.personal.finanzas.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMINDER) return
        val source = intent.getStringExtra(ReminderScheduler.EXTRA_SOURCE) ?: Notifications.SOURCE_CARD
        val sourceId = intent.getLongExtra(ReminderScheduler.EXTRA_SOURCE_ID, -1L)
        if (sourceId <= 0L) return
        val kind = intent.getStringExtra(ReminderScheduler.EXTRA_KIND) ?: return
        val days = intent.getIntExtra(ReminderScheduler.EXTRA_DAYS, 0)
        val eventDate = intent.getStringExtra(ReminderScheduler.EXTRA_EVENT_DATE) ?: return
        Notifications.showReminder(context, source, sourceId, kind, days, eventDate)
    }
}
