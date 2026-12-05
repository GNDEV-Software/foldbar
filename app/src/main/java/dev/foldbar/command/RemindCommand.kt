package dev.foldbar.command

import dev.foldbar.core.remind.DateTimeParser
import dev.foldbar.core.remind.ParsedReminder
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class RemindCommand(private val addReminder: (text: String, at: LocalDateTime) -> Unit) : Command {
    override val name = "remind"
    override val hint = "/remind nội dung ngày giờ"

    override fun preview(args: String, now: LocalDateTime): CommandPreview =
        when (val parsed = DateTimeParser.parse(args, now)) {
            is ParsedReminder.Ready -> CommandPreview(
                title = title(parsed.text),
                subtitle = describe(parsed.at, now) + if (parsed.rolledOver) " (thời điểm gần nhất)" else "",
                canRun = true,
            )
            is ParsedReminder.NeedsWhen -> CommandPreview(title(parsed.text), NEEDS_WHEN, canRun = false)
        }

    override fun run(args: String, now: LocalDateTime): Boolean {
        val parsed = DateTimeParser.parse(args, now) as? ParsedReminder.Ready ?: return false
        addReminder(parsed.text, parsed.at)
        return true
    }

    companion object {
        const val NEEDS_WHEN = "Thêm ngày hoặc giờ, ví dụ: mai 9h"
        private val SAME_YEAR = DateTimeFormatter.ofPattern("dd/MM HH:mm")
        private val OTHER_YEAR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

        fun title(text: String): String =
            if (text.isBlank()) "Lời nhắc" else text.replaceFirstChar { it.uppercase() }

        /** "Chủ nhật 06/12 09:00"; the year appears only when it is not the current one. */
        fun describe(at: LocalDateTime, now: LocalDateTime): String =
            weekday(at.dayOfWeek) + " " + at.format(if (at.year == now.year) SAME_YEAR else OTHER_YEAR)

        private fun weekday(day: DayOfWeek) = when (day) {
            DayOfWeek.MONDAY -> "Thứ hai"
            DayOfWeek.TUESDAY -> "Thứ ba"
            DayOfWeek.WEDNESDAY -> "Thứ tư"
            DayOfWeek.THURSDAY -> "Thứ năm"
            DayOfWeek.FRIDAY -> "Thứ sáu"
            DayOfWeek.SATURDAY -> "Thứ bảy"
            DayOfWeek.SUNDAY -> "Chủ nhật"
        }
    }
}
