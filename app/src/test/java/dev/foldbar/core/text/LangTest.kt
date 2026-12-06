package dev.foldbar.core.text

import dev.foldbar.command.RemindCommand
import dev.foldbar.config.Config
import dev.foldbar.config.Language
import java.time.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LangTest {
    @AfterTest fun reset() { Lang.english = false }

    @Test fun `tr picks the Vietnamese text by default and English when switched`() {
        assertEquals("Huỷ", tr("Huỷ", "Cancel"))
        Lang.english = true
        assertEquals("Cancel", tr("Huỷ", "Cancel"))
    }

    @Test fun `system language decides unless the owner picked one`() {
        assertTrue(Language.SYSTEM.isEnglish("en"))
        assertTrue(Language.SYSTEM.isEnglish("de"))
        assertFalse(Language.SYSTEM.isEnglish("vi"))
        assertFalse(Language.VIETNAMESE.isEnglish("en"))
        assertTrue(Language.ENGLISH.isEnglish("vi"))
    }

    @Test fun `language survives a config round trip and defaults to system`() {
        assertEquals(Language.SYSTEM, Config().language)
        val c = Config(language = Language.ENGLISH)
        assertEquals(c, Config.fromMap(c.toMap()))
    }

    @Test fun `reminder preview is in English when switched`() {
        Lang.english = true
        val now = LocalDateTime.of(2026, 12, 5, 10, 0)
        assertEquals("Sunday 06/12 09:00", RemindCommand.describe(LocalDateTime.of(2026, 12, 6, 9, 0), now))
        assertEquals("Add a date or time, e.g. tomorrow 9am", RemindCommand.NEEDS_WHEN)
        assertEquals("Reminder", RemindCommand.title(""))
    }
}
