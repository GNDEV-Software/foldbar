package dev.foldbar.remind

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Reminders in one small JSON file. An unreadable or missing file is an empty list.
 * A reminder stays here after it fires, until the owner marks it done.
 */
class ReminderStore(private val file: File) {
    @Serializable
    private data class Saved(val nextId: Long = 1, val reminders: List<Reminder> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun all(): List<Reminder> = read().reminders.sortedBy { it.atEpochMillis }

    @Synchronized
    fun add(text: String, atEpochMillis: Long): Reminder {
        val saved = read()
        val reminder = Reminder(saved.nextId, text, atEpochMillis)
        write(Saved(saved.nextId + 1, saved.reminders + reminder))
        return reminder
    }

    @Synchronized
    fun remove(id: Long) {
        val saved = read()
        write(saved.copy(reminders = saved.reminders.filter { it.id != id }))
    }

    @Synchronized
    fun update(reminder: Reminder) {
        val saved = read()
        write(saved.copy(reminders = saved.reminders.map { if (it.id == reminder.id) reminder else it }))
    }

    @Synchronized
    fun get(id: Long): Reminder? = read().reminders.firstOrNull { it.id == id }

    fun overdue(nowMillis: Long): List<Reminder> = all().filter { it.atEpochMillis <= nowMillis }

    private fun read(): Saved = try {
        if (file.exists()) json.decodeFromString(Saved.serializer(), file.readText()) else Saved()
    } catch (e: Exception) {
        Saved()
    }

    /** Write to a temp file, then rename, so a crash mid-write cannot leave half a file. */
    private fun write(saved: Saved) {
        val temp = File(file.path + ".tmp")
        temp.writeText(json.encodeToString(Saved.serializer(), saved))
        if (!temp.renameTo(file)) {
            file.delete()
            temp.renameTo(file)
        }
    }
}
