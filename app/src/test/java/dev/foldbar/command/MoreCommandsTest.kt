package dev.foldbar.command

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MoreCommandsTest {
    private val now = LocalDateTime.of(2026, 12, 6, 10, 0)

    @Test fun `calc previews the answer and copies it on run`() {
        var copied: String? = null
        val calc = CalcCommand { copied = it }
        assertEquals("= 14", calc.preview("2+3*4", now).title)
        assertTrue(calc.run("2+3*4", now))
        assertEquals("14", copied)
    }

    @Test fun `calc cannot run on something that is not arithmetic`() {
        val calc = CalcCommand { error("must not copy") }
        assertFalse(calc.preview("2+", now).canRun)
        assertFalse(calc.run("2+", now))
    }

    @Test fun `timer adds a reminder that far from now`() {
        val added = mutableListOf<Pair<String, LocalDateTime>>()
        val timer = TimerCommand { text, at -> added += text to at }
        assertEquals("10:07", timer.preview("7m luộc trứng", now).subtitle?.takeLast(5))
        assertTrue(timer.run("7m luộc trứng", now))
        assertEquals(listOf("luộc trứng" to now.plusMinutes(7)), added)
    }

    @Test fun `timer without a duration cannot run`() {
        val timer = TimerCommand { _, _ -> error("must not add") }
        assertFalse(timer.preview("trứng", now).canRun)
        assertFalse(timer.run("trứng", now))
    }

    @Test fun `web searches for words and opens what looks like an address`() {
        val opened = mutableListOf<String>()
        val web = Commands.web { opened += it; true }
        web.run("phở bò", now)
        web.run("vnexpress.net/thoi-su", now)
        web.run("https://example.com/a b", now)
        assertEquals(
            listOf("https://www.google.com/search?q=ph%E1%BB%9F+b%C3%B2", "https://vnexpress.net/thoi-su", "https://example.com/a b"),
            opened,
        )
    }

    @Test fun `map and youtube build their links`() {
        val opened = mutableListOf<String>()
        Commands.map { opened += it; true }.run("chợ Bến Thành", now)
        Commands.youtube { opened += it; true }.run("lofi mix", now)
        assertEquals(
            listOf("geo:0,0?q=ch%E1%BB%A3%20B%E1%BA%BFn%20Th%C3%A0nh", "https://www.youtube.com/results?search_query=lofi+mix"),
            opened,
        )
    }

    @Test fun `a link that could not be opened keeps the panel`() {
        assertFalse(Commands.web { false }.run("abc", now))
    }

    @Test fun `a command without arguments runs bare`() {
        var ran = 0
        val flash = ActionCommand("flash", { "Đèn pin" }, { "" }) { ran++; true }
        assertFalse(flash.needsArgs)
        assertTrue(flash.preview("", now).canRun)
        assertTrue(flash.run("", now))
        assertEquals(1, ran)
    }
}
