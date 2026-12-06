package dev.foldbar.core.remind

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DurationParserTest {
    private fun p(s: String) = DurationParser.parse(s)

    @Test fun `a bare number is minutes`() = assertEquals(Duration.ofMinutes(5) to "", p("5"))
    @Test fun `minutes in short and long form`() {
        for (s in listOf("5m", "5p", "5 phút", "5 phut", "5min", "5 minutes", "5'")) assertEquals(Duration.ofMinutes(5), p(s)?.first, s)
    }
    @Test fun `hours`() {
        for (s in listOf("2h", "2 tiếng", "2 giờ", "2 hours", "2g")) assertEquals(Duration.ofHours(2), p(s)?.first, s)
    }
    @Test fun `seconds`() {
        for (s in listOf("90s", "90 giây", "90 sec")) assertEquals(Duration.ofSeconds(90), p(s)?.first, s)
    }
    @Test fun `parts add up`() = assertEquals(Duration.ofMinutes(90), p("1h30m")?.first)
    @Test fun `parts add up when spaced`() = assertEquals(Duration.ofSeconds(630), p("10 phút 30 giây")?.first)
    @Test fun `an hour followed by a bare number means minutes`() = assertEquals(Duration.ofMinutes(90), p("1h30")?.first)
    @Test fun `half units`() = assertEquals(Duration.ofMinutes(90), p("1.5h")?.first)
    @Test fun `what follows is the label`() = assertEquals(Duration.ofMinutes(7) to "luộc trứng", p("7m luộc trứng"))
    @Test fun `no number is not a duration`() = assertNull(p("luộc trứng"))
    @Test fun `zero is not a duration`() = assertNull(p("0m"))
    @Test fun `empty is not a duration`() = assertNull(p(""))
}
