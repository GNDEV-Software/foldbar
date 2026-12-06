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

    @Test fun `timer goes to the clock app when there is one`() {
        val started = mutableListOf<Pair<Int, String>>()
        val timer = TimerCommand(addReminder = { _, _ -> error("must not add a reminder") }, clockTimer = { sec, label -> started += sec to label; true })
        assertTrue(timer.run("1h30 trà", now))
        assertEquals(listOf(5400 to "trà"), started)
    }

    @Test fun `timer falls back to a reminder when the clock app refuses`() {
        val added = mutableListOf<LocalDateTime>()
        val timer = TimerCommand(addReminder = { _, at -> added += at }, clockTimer = { _, _ -> false })
        assertTrue(timer.run("5m", now))
        assertEquals(listOf(now.plusMinutes(5)), added)
    }

    @Test fun `alarm without a clock app offers to install one`() {
        var installed = 0
        val alarm = AlarmCommand(setAlarm = { _, _, _ -> error("no clock") }, clockMissing = { true }, installClock = { installed++; true })
        val p = alarm.preview("6h30", now)
        assertTrue(p.canRun)
        assertTrue(p.subtitle!!.contains("Galaxy Store"))
        assertTrue(alarm.run("6h30", now))
        assertEquals(1, installed)
    }

    @Test fun `remind says where the reminder goes`() {
        val remind = RemindCommand(addReminder = { _, _ -> }, destination = { "Samsung Reminder" })
        assertTrue(remind.preview("họp mai 9h", now).subtitle!!.endsWith("Samsung Reminder"))
    }
}
