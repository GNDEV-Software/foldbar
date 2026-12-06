package dev.foldbar.core.remind

import java.time.LocalDateTime

/**
 * Parameters for Samsung Reminder's createTask app function, in the shell's GenericDocument JSON:
 * every property is a list, nested documents included.
 */
object SamsungReminderJson {
    fun createTask(title: String, at: LocalDateTime, zone: String): String =
        """{"createTaskParams":[{"title":[${quote(title)}],"dateTime":[{"date":[{"year":[${at.year}],"month":[${at.monthValue}],"day":[${at.dayOfMonth}]}],""" +
            """"timeOfDay":[{"hours":[${at.hour}],"minutes":[${at.minute}]}],"timeZone":[${quote(zone)}]}]}]}"""

    private fun quote(s: String): String = buildString {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
        append('"')
    }
}
