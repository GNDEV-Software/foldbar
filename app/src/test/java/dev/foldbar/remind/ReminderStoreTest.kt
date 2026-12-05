package dev.foldbar.remind

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReminderStoreTest {
    private val file = File.createTempFile("reminders", ".json").apply { delete(); deleteOnExit() }
    private val store = ReminderStore(file)

    @Test
    fun addedRemindersComeBackSortedByTime() {
        store.add("late", 300)
        store.add("early", 100)
        assertEquals(listOf("early", "late"), ReminderStore(file).all().map { it.text })
    }

    @Test
    fun idsAreUniqueAndIncreasing() {
        val a = store.add("a", 1)
        val b = store.add("b", 1)
        store.remove(b.id)
        val c = store.add("c", 1)
        assertTrue(a.id < b.id && b.id < c.id, "${a.id} ${b.id} ${c.id}")
    }

    @Test
    fun removeDeletesOnlyThatReminder() {
        val a = store.add("a", 1)
        val b = store.add("b", 2)
        store.remove(a.id)
        assertEquals(listOf(b), store.all())
    }

    @Test
    fun updateChangesOnlyThatReminder() {
        val a = store.add("a", 1)
        val b = store.add("b", 2)
        store.update(a.copy(atEpochMillis = 50))
        assertEquals(listOf(b, a.copy(atEpochMillis = 50)), store.all())
    }

    @Test
    fun overdueReturnsThoseDueNowOrEarlier() {
        store.add("past", 10)
        store.add("now", 20)
        store.add("future", 30)
        assertEquals(listOf("past", "now"), store.overdue(20).map { it.text })
    }

    @Test
    fun unreadableFileBehavesAsEmptyAndCanBeWrittenAgain() {
        file.writeText("not json")
        assertEquals(emptyList(), store.all())
        store.add("fresh", 1)
        assertEquals(listOf("fresh"), ReminderStore(file).all().map { it.text })
    }

    @Test
    fun missingFileBehavesAsEmpty() {
        assertEquals(emptyList(), store.all())
        assertEquals(emptyList(), store.overdue(Long.MAX_VALUE))
    }
}
