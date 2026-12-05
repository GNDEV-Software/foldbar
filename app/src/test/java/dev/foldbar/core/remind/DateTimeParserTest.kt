package dev.foldbar.core.remind

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class DateTimeParserTest {
    /** A Saturday afternoon. */
    private val now = LocalDateTime.of(2026, 12, 5, 14, 0)

    private fun ready(text: String, at: String, rolledOver: Boolean = false) =
        ParsedReminder.Ready(text, LocalDateTime.parse(at), rolledOver)

    private val table = listOf(
        "họp team ngày mai 9h" to ready("họp team", "2026-12-06T09:00"),
        "mai gọi mẹ" to ready("gọi mẹ", "2026-12-06T09:00"),
        "uống thuốc 21h" to ready("uống thuốc", "2026-12-05T21:00"),
        "uống thuốc 9h" to ready("uống thuốc", "2026-12-06T09:00", rolledOver = true),
        "uống thuốc 9h tối" to ready("uống thuốc", "2026-12-05T21:00"),
        "hôm nay 9h họp" to ready("họp", "2026-12-06T09:00", rolledOver = true),
        "nộp báo cáo thứ 2" to ready("nộp báo cáo", "2026-12-07T09:00"),
        "thứ 7 đi chơi 8h30" to ready("đi chơi", "2026-12-12T08:30"),
        "cn dọn nhà" to ready("dọn nhà", "2026-12-06T09:00"),
        "mốt đi khám 7:15" to ready("đi khám", "2026-12-07T07:15"),
        "15/12 sinh nhật" to ready("sinh nhật", "2026-12-15T09:00"),
        "1/1 chúc tết" to ready("chúc tết", "2027-01-01T09:00", rolledOver = true),
        "15/12/2027 gia hạn" to ready("gia hạn", "2027-12-15T09:00"),
        "tuần sau họp" to ready("họp", "2026-12-12T09:00"),
        "30 phút nữa tắt bếp" to ready("tắt bếp", "2026-12-05T14:30"),
        "2 tiếng nữa gọi lại" to ready("gọi lại", "2026-12-05T16:00"),
        "in 2 hours call bob" to ready("call bob", "2026-12-05T16:00"),
        "tomorrow 9pm movie" to ready("movie", "2026-12-06T21:00"),
        "next week review" to ready("review", "2026-12-12T09:00"),
        "fri 3pm demo" to ready("demo", "2026-12-11T15:00"),
        "Ngày Mai 9H Họp" to ready("Họp", "2026-12-06T09:00"),
        // beyond the plan's table: forms an owner is likely to type
        "tối mai xem phim" to ready("xem phim", "2026-12-06T20:00"),
        "3h chiều họp" to ready("họp", "2026-12-05T15:00"),
        "9 giờ 30 sáng mai chạy bộ" to ready("chạy bộ", "2026-12-06T09:30"),
        "lúc 21h gọi điện" to ready("gọi điện", "2026-12-05T21:00"),
        "1 tiếng 30 phút nữa tắt lò" to ready("tắt lò", "2026-12-05T15:30"),
        "thứ hai tuần sau nộp bài" to ready("nộp bài", "2026-12-07T09:00"),
        "mua một ly cà phê 16h" to ready("mua một ly cà phê", "2026-12-05T16:00"),
        "mai 9h" to ready("", "2026-12-06T09:00"),
        // review I1: ordinary words that only look like date/time words once their marks are stripped
        "nhắc tôi 9h họp" to ready("nhắc tôi họp", "2026-12-06T09:00", rolledOver = true),
        "mai tôi đi khám" to ready("tôi đi khám", "2026-12-06T09:00"),
        "thứ 2 tới họp" to ready("họp", "2026-12-07T09:00"),
        "9h tới công ty" to ready("tới công ty", "2026-12-06T09:00", rolledOver = true),
        "mai đem sách trả" to ready("đem sách trả", "2026-12-06T09:00"),
        "mai chiếu phim" to ready("chiếu phim", "2026-12-06T09:00"),
        "sửa mái nhà 21h" to ready("sửa mái nhà", "2026-12-05T21:00"),
        "mua 2 giò lụa 21h" to ready("mua 2 giò lụa", "2026-12-05T21:00"),
        "thử sáu lần 21h" to ready("thử sáu lần", "2026-12-05T21:00"),
        "mai ôn bài 9h" to ready("ôn bài", "2026-12-06T09:00"),
        // typed without marks they still count
        "9h toi hop" to ready("hop", "2026-12-05T21:00"),
        "toi mai xem phim" to ready("xem phim", "2026-12-06T20:00"),
        // review I2: "5g" is a network, not five o'clock
        "mua sim 5g 21h" to ready("mua sim 5g", "2026-12-05T21:00"),
        // review I3: rưỡi / kém
        "họp 8h rưỡi" to ready("họp", "2026-12-06T08:30", rolledOver = true),
        "họp 8 giờ rưỡi tối" to ready("họp", "2026-12-05T20:30"),
        "9h kém 15 tối họp" to ready("họp", "2026-12-05T20:45"),
        "nay 21h họp" to ready("họp", "2026-12-05T21:00"),
    )

    @Test
    fun understandsDatesAndTimes() {
        val wrong = table.mapNotNull { (input, expected) ->
            val actual = DateTimeParser.parse(input, now)
            if (actual == expected) null else "'$input': expected $expected but was $actual"
        }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun textWithoutDateOrTimeNeedsWhen() {
        assertEquals(ParsedReminder.NeedsWhen("mua sữa"), DateTimeParser.parse("mua sữa", now))
    }

    @Test
    fun impossibleDatesAndHoursStayPlainText() {
        for (input in listOf("31/02 abc", "25h abc", "9h75 abc", "0/13 abc", "99999999999h abc", "mua sim 5g", "nhắc tôi đem sách")) {
            assertEquals(ParsedReminder.NeedsWhen(input), DateTimeParser.parse(input, now), input)
        }
    }

    @Test
    fun blankInputNeedsWhenWithEmptyText() {
        assertEquals(ParsedReminder.NeedsWhen(""), DateTimeParser.parse("", now))
        assertEquals(ParsedReminder.NeedsWhen(""), DateTimeParser.parse("   ", now))
    }

    @Test
    fun leapDayRollsToTheNextLeapYear() {
        assertEquals(ready("abc", "2028-02-29T09:00", rolledOver = true), DateTimeParser.parse("29/2 abc", now))
    }
}
