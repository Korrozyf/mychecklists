package io.github.korrozyf.mychecklists.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.app
import io.github.korrozyf.mychecklists.ui.MainActivity
import io.github.korrozyf.mychecklists.util.localized
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_CHECKLIST_ID) ?: return
        val app = context.app
        val repo = app.repository
        val checklist = repo.checklist(id) ?: return
        val reminder = checklist.reminder ?: return
        val now = System.currentTimeMillis()
        if (reminder.at > now + 60_000L) {
            // Fired too early (stale alarm): simply schedule it again.
            ReminderScheduler.schedule(context, checklist)
            return
        }
        notify(context, id)
        val pending = goAsync()
        app.appScope.launch {
            try {
                repo.advanceReminder(id)?.join()
            } finally {
                pending.finish()
            }
        }
    }

    private fun notify(context: Context, checklistId: String) {
        val checklist = context.app.repository.checklist(checklistId) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val res = context.localized().resources
        val title = listOfNotNull(checklist.emoji, checklist.title).joinToString(" ")
        val text = if (checklist.remainingCount == 0) {
            res.getString(R.string.notification_all_done)
        } else {
            res.getQuantityString(R.plurals.items_left, checklist.remainingCount, checklist.remainingCount)
        }
        val open = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse("mychecklists://checklist/$checklistId"))
            .putExtra(MainActivity.EXTRA_CHECKLIST_ID, checklistId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val contentIntent = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(checklistId.hashCode(), notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }
}
