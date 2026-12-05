package dev.foldbar.command

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommandRegistryTest {
    private val registry = CommandRegistry(listOf(RemindCommand { _, _ -> }))

    @Test
    fun onlyALeadingSlashIsCommandInput() {
        assertTrue(registry.isCommandInput("/x"))
        assertFalse(registry.isCommandInput("x/"))
        assertFalse(registry.isCommandInput(""))
    }

    @Test
    fun suggestsByPrefix() {
        assertEquals(listOf("remind"), registry.suggestions("/").map { it.name })
        assertEquals(listOf("remind"), registry.suggestions("/re").map { it.name })
        assertEquals(emptyList(), registry.suggestions("/zz"))
    }

    @Test
    fun resolvesNameAndArguments() {
        val (command, args) = registry.resolve("/remind họp mai 9h")!!
        assertEquals("remind", command.name)
        assertEquals("họp mai 9h", args)
        assertEquals("", registry.resolve("/remind")!!.second)
        assertEquals("x", registry.resolve("/REMIND x")!!.second)
    }

    @Test
    fun unknownOrPartialNamesDoNotResolve() {
        assertNull(registry.resolve("/rem x"))
        assertNull(registry.resolve("/zz"))
        assertNull(registry.resolve("remind x"))
    }
}

class RemindCommandTest {
    private val now = LocalDateTime.of(2026, 12, 5, 14, 0)
    private val added = mutableListOf<Pair<String, LocalDateTime>>()
    private val remind = RemindCommand { text, at -> added += text to at }

    @Test
    fun previewShowsCapitalisedTextAndVietnameseDate() {
        assertEquals(
            CommandPreview("Họp team", "Chủ nhật 06/12 09:00", canRun = true),
            remind.preview("họp team ngày mai 9h", now),
        )
    }

    @Test
    fun previewSaysWhenTheTimeWasMovedToTheNextOccurrence() {
        assertEquals("Chủ nhật 06/12 09:00 (thời điểm gần nhất)", remind.preview("uống thuốc 9h", now).subtitle)
    }

    @Test
    fun previewShowsTheYearWhenItIsNotThisYear() {
        assertEquals("Thứ tư 15/12/2027 09:00", remind.preview("15/12/2027 gia hạn", now).subtitle)
    }

    @Test
    fun previewAsksForADateOrTimeWhenThereIsNone() {
        val p = remind.preview("mua sữa", now)
        assertFalse(p.canRun)
        assertEquals("Thêm ngày hoặc giờ, ví dụ: mai 9h", p.subtitle)
    }

    @Test
    fun runWithoutDateOrTimeDoesNothing() {
        assertFalse(remind.run("mua sữa", now))
        assertTrue(added.isEmpty())
    }

    @Test
    fun runAddsTheReminderOnce() {
        assertTrue(remind.run("họp mai 9h", now))
        assertEquals(listOf("họp" to LocalDateTime.of(2026, 12, 6, 9, 0)), added)
    }
}
