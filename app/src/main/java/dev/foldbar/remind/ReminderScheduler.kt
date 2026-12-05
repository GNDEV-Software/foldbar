package dev.foldbar.remind

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import java.io.File

class ReminderScheduler(context: Context, private val store: ReminderStore) {
    private val app = context.applicationContext
    private val alarms = app.getSystemService(AlarmManager::class.java)

    fun schedule(r: Reminder) {
        val pending = pending(app, r.id, ReminderReceiver.ACTION_FIRE)
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atEpochMillis, pending)
        } catch (e: SecurityException) {
            Log.w("Foldbar", "exact alarm refused; using an inexact one", e)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atEpochMillis, pending)
        }
    }

    fun cancel(id: Long) {
        alarms.cancel(pending(app, id, ReminderReceiver.ACTION_FIRE))
        app.getSystemService(NotificationManager::class.java).cancel(id.toInt())
    }

    /** After boot: alarms are gone. Overdue reminders notify now, once each; the rest are set again. */
    fun rescheduleAll(nowMillis: Long) {
        for (r in store.all()) {
            if (r.atEpochMillis <= nowMillis) ReminderReceiver.notify(app, r) else schedule(r)
        }
    }

    companion object {
        fun pending(context: Context, id: Long, action: String): PendingIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ReminderReceiver::class.java).setAction(action).setData(Uri.parse("foldbar://reminder/$id")),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/** Process-wide reminder store and scheduler, usable from receivers without the search graph. */
object Reminders {
    @Volatile private var storeInstance: ReminderStore? = null

    fun store(context: Context): ReminderStore = storeInstance ?: synchronized(this) {
        storeInstance ?: ReminderStore(File(context.applicationContext.filesDir, "reminders.json")).also { storeInstance = it }
    }

    fun scheduler(context: Context) = ReminderScheduler(context, store(context))
}
