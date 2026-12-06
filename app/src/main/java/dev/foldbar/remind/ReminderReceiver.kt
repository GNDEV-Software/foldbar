package dev.foldbar.remind

import dev.foldbar.core.text.tr
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        dev.foldbar.config.ConfigStore(context).load() // sets the language of the notification
        val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return
        val store = Reminders.store(context)
        val notifications = context.getSystemService(NotificationManager::class.java)
        when (intent.action) {
            ACTION_FIRE -> store.get(id)?.let { notify(context, it) }
            ACTION_DONE -> {
                store.remove(id)
                notifications.cancel(id.toInt())
            }
            ACTION_SNOOZE -> {
                notifications.cancel(id.toInt())
                val reminder = store.get(id) ?: return
                val later = reminder.copy(atEpochMillis = System.currentTimeMillis() + SNOOZE_MILLIS)
                store.update(later)
                Reminders.scheduler(context).schedule(later)
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "dev.foldbar.remind.FIRE"
        const val ACTION_DONE = "dev.foldbar.remind.DONE"
        const val ACTION_SNOOZE = "dev.foldbar.remind.SNOOZE"
        private const val CHANNEL = "reminders"
        private const val SNOOZE_MILLIS = 10 * 60 * 1000L

        fun notify(context: Context, r: Reminder) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, tr("Lời nhắc", "Reminder"), NotificationManager.IMPORTANCE_HIGH),
            )
            val done = ReminderScheduler.pending(context, r.id, ACTION_DONE)
            val snooze = ReminderScheduler.pending(context, r.id, ACTION_SNOOZE)
            val notification = Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(r.text.ifBlank { tr("Lời nhắc", "Reminder") })
                .setContentText(tr("Foldbar nhắc bạn", "Reminder from Foldbar"))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setWhen(r.atEpochMillis)
                .setShowWhen(true)
                .setDeleteIntent(done) // swiping it away counts as done
                .addAction(Notification.Action.Builder(null, tr("Xong", "Done"), done).build())
                .addAction(Notification.Action.Builder(null, tr("Hoãn 10 phút", "Snooze 10 min"), snooze).build())
                .build()
            try {
                manager.notify(r.id.toInt(), notification)
            } catch (e: SecurityException) {
                Log.w("Foldbar", "notification refused", e)
            }
        }
    }
}
