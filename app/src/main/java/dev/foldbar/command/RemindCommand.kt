package dev.foldbar.command

import dev.foldbar.core.text.tr
import dev.foldbar.core.remind.DateTimeParser
import dev.foldbar.core.remind.ParsedReminder
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class RemindCommand(
    /** Name of the app the reminder is saved to, shown after the date; null for Foldbar itself. */
    private val destination: () -> String? = { null },
    private val addReminder: (text: String, at: LocalDateTime) -> Unit,
) : Command {
    override val name = "remind"
    override val hint get() = tr("/remind nội dung ngày giờ", "/remind text date time")

    override fun preview(args: String, now: LocalDateTime): CommandPreview =
        when (val parsed = DateTimeParser.parse(args, now)) {
            is ParsedReminder.Ready -> CommandPreview(
                title = title(parsed.text),
                subtitle = describe(parsed.at, now) + (if (parsed.rolledOver) tr(" (thời điểm gần nhất)", " (next occurrence)") else "") +
                    (destination()?.let { " · $it" } ?: ""),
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
        val NEEDS_WHEN get() = tr("Thêm ngày hoặc giờ, ví dụ: mai 9h", "Add a date or time, e.g. tomorrow 9am")
        private val SAME_YEAR = DateTimeFormatter.ofPattern("dd/MM HH:mm")
        private val OTHER_YEAR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

        fun title(text: String): String =
            if (text.isBlank()) tr("Lời nhắc", "Reminder") else text.replaceFirstChar { it.uppercase() }

        /** "Chủ nhật 06/12 09:00"; the year appears only when it is not the current one. */
        fun describe(at: LocalDateTime, now: LocalDateTime): String =
            weekday(at.dayOfWeek) + " " + at.format(if (at.year == now.year) SAME_YEAR else OTHER_YEAR)

        private fun weekday(day: DayOfWeek) = when (day) {
            DayOfWeek.MONDAY -> tr("Thứ hai", "Monday")
            DayOfWeek.TUESDAY -> tr("Thứ ba", "Tuesday")
            DayOfWeek.WEDNESDAY -> tr("Thứ tư", "Wednesday")
            DayOfWeek.THURSDAY -> tr("Thứ năm", "Thursday")
            DayOfWeek.FRIDAY -> tr("Thứ sáu", "Friday")
            DayOfWeek.SATURDAY -> tr("Thứ bảy", "Saturday")
            DayOfWeek.SUNDAY -> tr("Chủ nhật", "Sunday")
        }
    }
}
