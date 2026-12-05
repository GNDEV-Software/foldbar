package dev.foldbar.core.remind

import dev.foldbar.core.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.text.Normalizer as JNormalizer

sealed interface ParsedReminder {
    /** [rolledOver]: the moment as written was already past and was moved to its next occurrence. */
    data class Ready(val text: String, val at: LocalDateTime, val rolledOver: Boolean) : ParsedReminder

    /** Neither a date nor a time was found. */
    data class NeedsWhen(val text: String) : ParsedReminder
}

/**
 * Finds Vietnamese and English date/time phrases anywhere in a reminder and returns the rest
 * as its text (spec 5.6). Case and diacritics do not matter. A token that looks like a date or
 * time but is impossible ("31/02", "25h") is left in the text. Never throws.
 */
object DateTimeParser {
    private val DEFAULT_TIME: LocalTime = LocalTime.of(9, 0)
    private val WHITESPACE = Regex("\\s+")
    private val H_FORM = Regex("^(\\d{1,2})(?:h|gio)(\\d{1,2})?$")
    private val COLON_FORM = Regex("^(\\d{1,2}):(\\d{2})$")
    private val AMPM_FORM = Regex("^(\\d{1,2})(?::(\\d{2}))?(am|pm)$")
    private val DATE_FORM = Regex("^(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}))?$")
    private val T_WEEKDAY = Regex("^t([2-7])$")
    private val NUMBER_UNIT = Regex("^(\\d{1,5})([a-z]+)$")

    /**
     * Vocabulary is matched on [Token.key]: a word typed with marks must be exactly the marked word
     * ("tối" is evening; "tôi" and "tới" are not), a word typed without marks matches its bare form.
     */
    private fun words(vararg marked: String): Set<String> =
        marked.flatMap { listOf(it, Normalizer.normalize(it)) }.toSet()

    private fun <V> wordMap(vararg pairs: Pair<String, V>): Map<String, V> =
        pairs.flatMap { (word, value) -> listOf(word to value, Normalizer.normalize(word) to value) }.toMap()

    private val UNIT_MINUTES: Map<String, Long> = wordMap(
        "phút" to 1L, "p" to 1L, "ph" to 1L, "min" to 1L, "mins" to 1L, "minute" to 1L, "minutes" to 1L, "m" to 1L,
        "tiếng" to 60L, "giờ" to 60L, "h" to 60L, "hour" to 60L, "hours" to 60L, "hr" to 60L, "hrs" to 60L,
        "ngày" to 1440L, "day" to 1440L, "days" to 1440L,
        "tuần" to 10080L, "week" to 10080L, "weeks" to 10080L,
    )

    private val VI_WEEKDAY: Map<String, DayOfWeek> = wordMap(
        "2" to DayOfWeek.MONDAY, "hai" to DayOfWeek.MONDAY,
        "3" to DayOfWeek.TUESDAY, "ba" to DayOfWeek.TUESDAY,
        "4" to DayOfWeek.WEDNESDAY, "tư" to DayOfWeek.WEDNESDAY,
        "5" to DayOfWeek.THURSDAY, "năm" to DayOfWeek.THURSDAY,
        "6" to DayOfWeek.FRIDAY, "sáu" to DayOfWeek.FRIDAY,
        "7" to DayOfWeek.SATURDAY, "bảy" to DayOfWeek.SATURDAY, "bẩy" to DayOfWeek.SATURDAY,
    )

    private val HOUR_WORDS = words("giờ", "h")
    private val MINUTE_WORDS = words("phút")
    private val HALF = words("rưỡi")
    private val LESS = words("kém")
    private val MORE = words("nữa")
    private val TODAY = words("hôm")
    private val THIS = words("nay")
    private val DAY = words("ngày")
    private val TOMORROW = setOf("mai", "tomorrow", "tmr")
    private val AFTER_TOMORROW = words("mốt", "kia")
    private val WEEK = words("tuần")
    private val NEXT = words("sau", "tới")
    private val ORDINAL = words("thứ")
    private val SUNDAY_1 = words("chủ")
    private val SUNDAY_2 = words("nhật")

    /** "thu" alone is left out: it is also how "thứ"/"thư" look when typed without marks. */
    private val EN_WEEKDAY = mapOf(
        "mon" to DayOfWeek.MONDAY, "monday" to DayOfWeek.MONDAY,
        "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY, "tuesday" to DayOfWeek.TUESDAY,
        "wed" to DayOfWeek.WEDNESDAY, "wednesday" to DayOfWeek.WEDNESDAY,
        "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY, "thursday" to DayOfWeek.THURSDAY,
        "fri" to DayOfWeek.FRIDAY, "friday" to DayOfWeek.FRIDAY,
        "sat" to DayOfWeek.SATURDAY, "saturday" to DayOfWeek.SATURDAY,
        "sun" to DayOfWeek.SUNDAY, "sunday" to DayOfWeek.SUNDAY,
    )

    private enum class DayPart(val default: LocalTime) {
        SANG(LocalTime.of(9, 0)), TRUA(LocalTime.of(12, 0)), CHIEU(LocalTime.of(15, 0)),
        TOI(LocalTime.of(20, 0)), DEM(LocalTime.of(22, 0));

        fun adjust(t: LocalTime): LocalTime = when (this) {
            SANG -> t
            TRUA -> if (t.hour in 1..5) t.plusHours(12) else t
            CHIEU, TOI -> if (t.hour in 1..11) t.plusHours(12) else t
            DEM -> when (t.hour) {
                in 6..11 -> t.plusHours(12)
                12 -> t.withHour(0)
                else -> t
            }
        }
    }

    private val DAY_PARTS = wordMap(
        "sáng" to DayPart.SANG, "trưa" to DayPart.TRUA, "chiều" to DayPart.CHIEU,
        "tối" to DayPart.TOI, "đêm" to DayPart.DEM,
    )
    private val FILLERS = words("lúc", "vào", "ngày") + setOf("at", "on", "@")

    private sealed interface DateSpec {
        data class Offset(val days: Long) : DateSpec
        data class Weekday(val day: DayOfWeek) : DateSpec
        data class DayMonth(val day: Int, val month: Int) : DateSpec
        data class Full(val date: LocalDate) : DateSpec
    }

    private class Token(val original: String) {
        val bare: String = original.trim { it in ",.;!?" }
        val norm: String = Normalizer.normalize(bare)
        val isAscii: Boolean get() = bare.lowercase() == norm

        /** What vocabulary is matched against: the word as typed if it has marks, else its bare form. */
        val key: String = if (bare.lowercase() == norm) norm else JNormalizer.normalize(bare.lowercase(), JNormalizer.Form.NFC)
        var used = false
        val number: Int? get() = if (norm.length <= 5) norm.toIntOrNull() else null
    }

    fun parse(input: String, now: LocalDateTime): ParsedReminder {
        val whole = input.trim()
        val tokens = whole.split(WHITESPACE).filter { it.isNotEmpty() }.map(::Token)
        if (tokens.isEmpty()) return ParsedReminder.NeedsWhen("")
        return Scan(tokens).run { scan(); resolve(whole, now) }
    }

    private class Scan(private val tokens: List<Token>) {
        private var relativeMinutes: Long? = null
        private var date: DateSpec? = null
        private var nextWeek = false
        private var time: LocalTime? = null
        private var timeFirst = -1
        private var timeLast = -1
        private var dayPart: DayPart? = null
        /** Indexes of tokens that were read as a date or time; day parts and fillers attach to them. */
        private val anchors = HashSet<Int>()

        private fun norm(i: Int): String? = tokens.getOrNull(i)?.takeIf { !it.used }?.norm
        private fun key(i: Int): String? = tokens.getOrNull(i)?.takeIf { !it.used }?.key

        private fun take(from: Int, count: Int, anchor: Boolean = true): Int {
            for (i in from until from + count) {
                tokens[i].used = true
                if (anchor) anchors += i
            }
            return count
        }

        fun scan() {
            var i = 0
            while (i < tokens.size) {
                val took = if (tokens[i].used) 0 else relativeAt(i) ?: dateAt(i) ?: timeAt(i) ?: 0
                i += maxOf(took, 1)
            }
            dayParts()
            fillers()
        }

        /** "30 phút nữa", "1 tiếng 30 phút nữa", "in 2 hours", "sau 2 ngày". */
        private fun relativeAt(i: Int): Int? {
            if (relativeMinutes != null) return null
            val lead = key(i) == "in" || key(i) == "sau"
            val start = if (lead) i + 1 else i
            var j = start
            var total = 0L
            while (true) {
                val number = tokens.getOrNull(j)?.takeIf { !it.used }?.number
                val unit = key(j + 1)?.let(UNIT_MINUTES::get)
                val joined = norm(j)?.let { NUMBER_UNIT.matchEntire(it) }
                val joinedUnit = joined?.let { UNIT_MINUTES[it.groupValues[2]] }
                if (number != null && number > 0 && unit != null) {
                    total += number * unit
                    j += 2
                } else if (joined != null && joinedUnit != null && joined.groupValues[1].toInt() > 0) {
                    total += joined.groupValues[1].toInt() * joinedUnit
                    j += 1
                } else break
            }
            if (j == start) return null
            val trailing = key(j) in MORE
            if (!lead && !trailing) return null
            relativeMinutes = total
            return take(i, j - i + if (trailing) 1 else 0)
        }

        private fun dateAt(i: Int): Int? {
            val t = key(i) ?: return null
            val next = key(i + 1)
            if ((t in WEEK && next in NEXT) || (t == "next" && next == "week")) {
                if (nextWeek) return null
                nextWeek = true
                return take(i, 2)
            }
            if (date != null) return null

            val two: DateSpec? = when {
                t in TODAY && next in THIS -> DateSpec.Offset(0)
                t in DAY && next == "mai" -> DateSpec.Offset(1)
                t in DAY && next in AFTER_TOMORROW -> DateSpec.Offset(2)
                t in SUNDAY_1 && next in SUNDAY_2 -> DateSpec.Weekday(DayOfWeek.SUNDAY)
                t in ORDINAL && next != null -> VI_WEEKDAY[next]?.let(DateSpec::Weekday)
                else -> null
            }
            if (two != null) {
                date = two
                // "thứ 2 tới" = the coming Monday
                return take(i, if (two is DateSpec.Weekday && key(i + 2) == "tới") 3 else 2)
            }

            val token = tokens[i]
            val one: DateSpec? = when {
                t in TOMORROW -> DateSpec.Offset(1)
                t == "today" || t in THIS -> DateSpec.Offset(0)
                // "mốt" needs its marks: without them it is indistinguishable from "một" (one)
                t == "mốt" -> DateSpec.Offset(2)
                t == "cn" -> DateSpec.Weekday(DayOfWeek.SUNDAY)
                T_WEEKDAY.matches(t) -> VI_WEEKDAY[t.substring(1)]?.let(DateSpec::Weekday)
                token.isAscii && t in EN_WEEKDAY -> DateSpec.Weekday(EN_WEEKDAY.getValue(t))
                else -> DATE_FORM.matchEntire(token.norm)?.let(::calendarDate)
            }
            if (one != null) {
                date = one
                return take(i, 1)
            }
            return null
        }

        private fun calendarDate(m: MatchResult): DateSpec? {
            val day = m.groupValues[1].toInt()
            val month = m.groupValues[2].toInt()
            if (month !in 1..12 || day !in 1..Month.of(month).maxLength()) return null
            val year = m.groupValues[3].toIntOrNull() ?: return DateSpec.DayMonth(day, month)
            if (year !in 2000..2100) return null
            return runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let(DateSpec::Full)
        }

        private fun timeAt(i: Int): Int? {
            if (time != null) return null
            val t = norm(i) ?: return null
            var count = 1
            val found: LocalTime? = H_FORM.matchEntire(t)?.let { clock(it.groupValues[1], it.groupValues[2]) }
                ?: COLON_FORM.matchEntire(t)?.let { clock(it.groupValues[1], it.groupValues[2]) }
                ?: AMPM_FORM.matchEntire(t)?.let { twelveHour(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
                ?: tokens[i].number?.let { hour ->
                    val next = key(i + 1)
                    when {
                        next == "am" || next == "pm" -> twelveHour(hour.toString(), "", next).also { count = 2 }
                        next != null && next in HOUR_WORDS -> {
                            // "9 giờ 30", "9 giờ 5 phút"
                            val minute = norm(i + 2)?.takeIf { it.length == 2 || key(i + 3) in MINUTE_WORDS }?.toIntOrNull()
                            if (minute != null && minute in 0..59) {
                                count = if (key(i + 3) in MINUTE_WORDS) 4 else 3
                                clock(hour.toString(), minute.toString())
                            } else {
                                count = 2
                                clock(hour.toString(), "")
                            }
                        }
                        else -> null
                    }
                }
            if (found == null) return null
            // "8h rưỡi" = 8:30, "9h kém 15" = 8:45
            var adjusted: LocalTime = found
            if (found.minute == 0) {
                val after = i + count
                val less = tokens.getOrNull(after + 1)?.takeIf { !it.used }?.number
                if (key(after) in HALF) {
                    adjusted = found.plusMinutes(30)
                    count += 1
                } else if (key(after) in LESS && less != null && less in 1..59) {
                    adjusted = found.minusMinutes(less.toLong())
                    count += 2
                }
            }
            time = adjusted
            timeFirst = i
            timeLast = i + count - 1
            return take(i, count)
        }

        private fun clock(hour: String, minute: String): LocalTime? {
            val h = hour.toIntOrNull() ?: return null
            val m = if (minute.isEmpty()) 0 else minute.toIntOrNull() ?: return null
            return if (h in 0..23 && m in 0..59) LocalTime.of(h, m) else null
        }

        private fun twelveHour(hour: String, minute: String, half: String): LocalTime? {
            val h = hour.toIntOrNull() ?: return null
            val m = if (minute.isEmpty()) 0 else minute.toIntOrNull() ?: return null
            if (h !in 1..12 || m !in 0..59) return null
            return LocalTime.of(if (half == "pm") h % 12 + 12 else h % 12, m)
        }

        /** "9h tối", "tối mai", "sáng nay": a day part counts only next to a date or time. */
        private fun dayParts() {
            for (i in tokens.indices) {
                if (dayPart != null) return
                val part = key(i)?.let(DAY_PARTS::get) ?: continue
                val withNay = key(i + 1) in THIS
                if (i - 1 in anchors || i + 1 in anchors || withNay) {
                    dayPart = part
                    take(i, 1)
                    if (withNay) {
                        take(i + 1, 1)
                        if (date == null) date = DateSpec.Offset(0)
                    }
                }
            }
        }

        /** "lúc 9h", "vào thứ 2", "ngày 15/12": drop the linking word in front of a date or time. */
        private fun fillers() {
            for (i in tokens.indices.reversed()) {
                if (key(i) in FILLERS && i + 1 in anchors) take(i, 1)
            }
        }

        fun resolve(whole: String, now: LocalDateTime): ParsedReminder {
            val text = tokens.filter { !it.used }.joinToString(" ") { it.original }
            relativeMinutes?.let {
                return ParsedReminder.Ready(text, now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(it), false)
            }
            if (date == null && !nextWeek && time == null && dayPart == null) return ParsedReminder.NeedsWhen(whole)

            val part = dayPart
            val clock = time?.let { part?.adjust(it) ?: it } ?: part?.default ?: DEFAULT_TIME
            val today = now.toLocalDate()
            val week = if (nextWeek) 7L else 0L

            return when (val d = date) {
                null -> {
                    val at = today.plusDays(week).atTime(clock)
                    if (at.isAfter(now)) ParsedReminder.Ready(text, at, false)
                    else ParsedReminder.Ready(text, at.plusDays(1), true)
                }
                is DateSpec.Offset -> {
                    val at = today.plusDays(d.days + week).atTime(clock)
                    if (at.isAfter(now)) ParsedReminder.Ready(text, at, false)
                    else ParsedReminder.Ready(text, at.plusDays(1), true)
                }
                is DateSpec.Weekday -> {
                    val at = if (nextWeek) {
                        today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusDays(d.day.value - 1L).atTime(clock)
                    } else {
                        val ahead = (d.day.value - today.dayOfWeek.value + 7) % 7
                        today.plusDays(ahead.toLong()).atTime(clock).let { if (it.isAfter(now)) it else it.plusDays(7) }
                    }
                    ParsedReminder.Ready(text, at, false)
                }
                is DateSpec.DayMonth -> {
                    for (year in now.year..now.year + 8) {
                        val at = runCatching { LocalDate.of(year, d.month, d.day) }.getOrNull()?.atTime(clock) ?: continue
                        if (at.isAfter(now)) return ParsedReminder.Ready(text, at, year != now.year)
                    }
                    ParsedReminder.NeedsWhen(whole)
                }
                is DateSpec.Full -> {
                    val at = d.date.atTime(clock)
                    // a full date in the past has no next occurrence to roll to
                    if (at.isAfter(now)) ParsedReminder.Ready(text, at, false) else ParsedReminder.NeedsWhen(whole)
                }
            }
        }
    }
}
