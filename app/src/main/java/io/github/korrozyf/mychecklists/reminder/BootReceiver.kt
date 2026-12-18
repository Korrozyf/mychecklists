package io.github.korrozyf.mychecklists.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.korrozyf.mychecklists.app

/** Alarms do not survive a reboot or an app update; this receiver schedules them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
            -> ReminderScheduler.rescheduleAll(context, context.app.repository.data.value)
        }
    }
}
