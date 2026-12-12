package dev.foldbar.remind

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Alarms do not survive a reboot or an app update; set them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            dev.foldbar.config.ConfigStore(context).load() // overdue reminders notify now, in the set language
            Reminders.scheduler(context).rescheduleAll(System.currentTimeMillis())
        }
    }
}
