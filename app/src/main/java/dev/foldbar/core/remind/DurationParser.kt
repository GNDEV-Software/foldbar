package dev.foldbar.core.remind

import java.time.Duration

/** "5m", "1h30", "10 phút 30 giây", "90s"; a bare number is minutes. What follows is a label. */
object DurationParser {
    private const val HOUR = "giờ|gio|tiếng|tieng|hours|hour|hrs|hr|h|g"
    private const val MINUTE = "phút|phut|minutes|minute|mins|min|ph|p|m|'"
    private const val SECOND = "giây|giay|seconds|second|secs|sec|s"
    private val PART = Regex("""^\s*(\d+(?:[.,]\d+)?)\s*(?:(?<h>$HOUR)|(?<m>$MINUTE)|(?<s>$SECOND))?(?![\p{L}])""", RegexOption.IGNORE_CASE)

    /** Null when the text does not start with a length of time. */
    fun parse(text: String): Pair<Duration, String>? {
        var rest = text
        var seconds = 0.0
        var lastUnit = 0 // seconds per unit of the previous part
        while (true) {
            val m = PART.find(rest) ?: break
            val unit = when {
                m.groups["h"] != null -> 3600
                m.groups["m"] != null -> 60
                m.groups["s"] != null -> 1
                lastUnit == 0 -> 60 // "5"
                lastUnit == 3600 -> 60 // "1h30"
                lastUnit == 60 -> 1 // "5m30"
                else -> break
            }
            seconds += m.groupValues[1].replace(',', '.').toDouble() * unit
            lastUnit = unit
            rest = rest.substring(m.range.last + 1)
        }
        if (lastUnit == 0 || seconds < 1) return null
        return Duration.ofSeconds(Math.round(seconds)) to rest.trim()
    }
}
