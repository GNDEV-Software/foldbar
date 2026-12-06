package dev.foldbar.command

import dev.foldbar.core.calc.Calculator
import dev.foldbar.core.remind.DateTimeParser
import dev.foldbar.core.remind.DurationParser
import dev.foldbar.core.remind.ParsedReminder
import dev.foldbar.core.text.tr
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** "/calc 2+3*4": shows the answer, Enter copies it. */
class CalcCommand(private val copy: (String) -> Unit) : Command {
    override val name = "calc"
    override val hint get() = tr("/calc phép tính, ví dụ 12*3+4", "/calc a calculation, e.g. 12*3+4")

    private fun answer(args: String) = Calculator.evaluate(args)?.let(Calculator::format)

    override fun preview(args: String, now: LocalDateTime): CommandPreview {
        val result = answer(args)
            ?: return CommandPreview(args, tr("Chưa phải một phép tính", "Not a calculation yet"), canRun = false, label = tr("Tính", "Calc"))
        return CommandPreview("= $result", tr("Enter để sao chép", "Enter to copy"), canRun = true, label = tr("Tính", "Calc"))
    }

    override fun run(args: String, now: LocalDateTime): Boolean {
        copy(answer(args) ?: return false)
        return true
    }
}

/** "/timer 7m luộc trứng": a reminder that long from now. */
class TimerCommand(
    /** Starts the clock app's timer; false when there is no clock app or it refused. */
    private val clockTimer: (seconds: Int, label: String) -> Boolean = { _, _ -> false },
    private val hasClock: () -> Boolean = { false },
    private val addReminder: (text: String, at: LocalDateTime) -> Unit,
) : Command {
    override val name = "timer"
    override val hint get() = tr("/timer thời lượng, ví dụ 5m hoặc 1h30", "/timer a length of time, e.g. 5m or 1h30")

    override fun preview(args: String, now: LocalDateTime): CommandPreview {
        val label = tr("Hẹn giờ", "Timer")
        val (length, text) = DurationParser.parse(args)
            ?: return CommandPreview(args, tr("Thêm thời lượng, ví dụ: 5m", "Add a length of time, e.g. 5m"), canRun = false, label = label)
        val at = now.plus(length)
        val clock = at.format(if (at.second == 0) HM else HMS)
        val where = if (hasClock()) tr(" · Đồng hồ", " · Clock") else ""
        return CommandPreview(RemindCommand.title(text.ifBlank { timesUp() }), tr("Kêu lúc ", "Rings at ") + clock + where, canRun = true, label = label)
    }

    override fun run(args: String, now: LocalDateTime): Boolean {
        val (length, text) = DurationParser.parse(args) ?: return false
        if (clockTimer(length.seconds.toInt(), text)) return true
        addReminder(text.ifBlank { timesUp() }, now.plus(length))
        return true
    }

    private fun timesUp() = tr("Hết giờ", "Time's up")

    private companion object {
        val HM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val HMS: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    }
}

/** "/alarm 6h30 dậy": sets an alarm in the phone's clock app. */
class AlarmCommand(
    private val setAlarm: (hour: Int, minute: Int, message: String) -> Boolean,
    private val clockMissing: () -> Boolean = { false },
    /** Opens the clock app's store page. */
    private val installClock: () -> Boolean = { false },
) : Command {
    override val name = "alarm"
    override val hint get() = tr("/alarm giờ, ví dụ 6h30", "/alarm a time, e.g. 6:30")

    override fun preview(args: String, now: LocalDateTime): CommandPreview {
        val label = tr("Báo thức", "Alarm")
        val parsed = DateTimeParser.parse(args, now) as? ParsedReminder.Ready
            ?: return CommandPreview(args, tr("Thêm giờ, ví dụ: 6h30", "Add a time, e.g. 6:30"), canRun = false, label = label)
        val title = tr("Báo thức lúc ", "Alarm at ") + "%02d:%02d".format(parsed.at.hour, parsed.at.minute)
        if (clockMissing()) {
            return CommandPreview(title, tr("Cần app Đồng hồ. Enter để cài từ Galaxy Store", "Needs the Clock app. Enter to get it from Galaxy Store"), canRun = true, label = label)
        }
        return CommandPreview(title, parsed.text.ifBlank { null }, canRun = true, label = label)
    }

    override fun run(args: String, now: LocalDateTime): Boolean {
        val parsed = DateTimeParser.parse(args, now) as? ParsedReminder.Ready ?: return false
        if (clockMissing()) return installClock()
        return setAlarm(parsed.at.hour, parsed.at.minute, parsed.text)
    }
}

/** A command that hands a link built from its arguments to another app. */
class UrlCommand(
    override val name: String,
    private val hintText: () -> String,
    private val label: () -> String,
    private val title: (String) -> String,
    private val url: (String) -> String,
    private val open: (String) -> Boolean,
) : Command {
    override val hint get() = hintText()
    override fun preview(args: String, now: LocalDateTime) = CommandPreview(title(args), url(args), canRun = true, label = label())
    override fun run(args: String, now: LocalDateTime): Boolean = open(url(args))
}

/** A command that takes no arguments: "/flash", "/settings". */
class ActionCommand(
    override val name: String,
    private val title: () -> String,
    private val subtitle: () -> String,
    private val action: () -> Boolean,
) : Command {
    override val needsArgs get() = false
    override val hint get() = title()
    override fun preview(args: String, now: LocalDateTime) =
        CommandPreview(title(), subtitle().ifBlank { null }, canRun = true, label = tr("Lệnh", "Command"))
    override fun run(args: String, now: LocalDateTime): Boolean = action()
}

object Commands {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private val ADDRESS = Regex("""^[\w-]+(\.[\w-]+)+(/\S*)?$""")

    fun web(open: (String) -> Boolean) = UrlCommand(
        "web",
        { tr("/web từ khoá hoặc địa chỉ trang", "/web search words or a web address") },
        { "Web" },
        { args -> if (isAddress(args)) tr("Mở $args", "Open $args") else tr("Tìm trên web: $args", "Search the web: $args") },
        { args ->
            when {
                args.startsWith("http://") || args.startsWith("https://") -> args
                ADDRESS.matches(args) -> "https://$args"
                else -> "https://www.google.com/search?q=" + enc(args)
            }
        },
        open,
    )

    private fun isAddress(args: String) = args.startsWith("http://") || args.startsWith("https://") || ADDRESS.matches(args)

    fun map(open: (String) -> Boolean) = UrlCommand(
        "map",
        { tr("/map địa điểm", "/map a place") },
        { tr("Bản đồ", "Map") },
        { args -> tr("Tìm trên bản đồ: $args", "Find on the map: $args") },
        { args -> "geo:0,0?q=" + enc(args).replace("+", "%20") },
        open,
    )

    fun youtube(open: (String) -> Boolean) = UrlCommand(
        "yt",
        { tr("/yt từ khoá", "/yt search words") },
        { "YouTube" },
        { args -> tr("Tìm trên YouTube: $args", "Search YouTube: $args") },
        { args -> "https://www.youtube.com/results?search_query=" + enc(args) },
        open,
    )

    fun translate(open: (String) -> Boolean) = UrlCommand(
        "tr",
        { tr("/tr câu cần dịch", "/tr text to translate") },
        { tr("Dịch", "Translate") },
        { args -> tr("Dịch: $args", "Translate: $args") },
        { args -> "https://translate.google.com/?sl=auto&tl=" + tr("vi", "en") + "&op=translate&text=" + enc(args) },
        open,
    )
}
