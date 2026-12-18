package io.github.korrozyf.mychecklists.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.data.AppData
import io.github.korrozyf.mychecklists.data.Checklist
import io.github.korrozyf.mychecklists.util.localized

/** Schedules one alarm per checklist reminder. */
object ReminderScheduler {
    const val CHANNEL_ID = "reminders"
    const val ACTION_REMIND = "io.github.korrozyf.mychecklists.action.REMIND"
    const val EXTRA_CHECKLIST_ID = "checklist_id"

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.localized().getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        nm.createNotificationChannel(channel)
    }

    private fun pendingIntent(context: Context, checklistId: String, flags: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_REMIND)
            .setData(Uri.parse("mychecklists://reminder/$checklistId"))
            .putExtra(EXTRA_CHECKLIST_ID, checklistId)
        return PendingIntent.getBroadcast(context, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(context: Context, checklist: Checklist) {
        val reminder = checklist.reminder ?: return cancel(context, checklist.id)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context, checklist.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (exactAllowed) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, pi)
        }
    }

    fun cancel(context: Context, checklistId: String) {
        val pi = pendingIntent(context, checklistId, PendingIntent.FLAG_NO_CREATE) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(pi)
        pi.cancel()
    }

    /** Keeps alarms in sync with the data after every change. */
    fun onDataChanged(context: Context, old: AppData, new: AppData) {
        val before = old.checklists.associateBy { it.id }
        val afterIds = new.checklists.map { it.id }.toSet()
        new.checklists.forEach { c ->
            if (c.reminder != before[c.id]?.reminder) schedule(context, c)
        }
        old.checklists.filter { it.reminder != null && it.id !in afterIds }.forEach { cancel(context, it.id) }
    }

    /** After a reboot or an update, alarms are lost: schedule them again. Past ones fire immediately. */
    fun rescheduleAll(context: Context, data: AppData) {
        data.checklists.filter { it.reminder != null }.forEach { schedule(context, it) }
    }
}
