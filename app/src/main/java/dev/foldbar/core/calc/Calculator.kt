package dev.foldbar.core.calc

import java.math.BigDecimal
import java.math.RoundingMode

/** Plain arithmetic: + - * / ^ %, brackets, "x × ÷" as typed on a phone, comma or dot decimals. */
object Calculator {
    /** Null when the text is not a complete calculation or has no finite answer. */
    fun evaluate(text: String): Double? = try {
        val p = Parser(text)
        val value = p.sum()
        p.skipSpaces()
        value.takeIf { p.atEnd() && it.isFinite() }
    } catch (e: IllegalArgumentException) {
        null
    }

    /** At most six decimals, no trailing zeros, never scientific notation. */
    fun format(value: Double): String {
        val rounded = BigDecimal(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (rounded.signum() == 0) "0" else rounded.toPlainString()
    }

    private class Parser(private val s: String) {
        private var i = 0

        fun atEnd() = i >= s.length
        fun skipSpaces() { while (i < s.length && s[i].isWhitespace()) i++ }

        private fun take(chars: String): Char? {
            skipSpaces()
            return s.getOrNull(i)?.takeIf { it in chars }?.also { i++ }
        }

        fun sum(): Double {
            var v = product()
            while (true) v = when (take("+-")) { '+' -> v + product(); '-' -> v - product(); else -> return v }
        }

        private fun product(): Double {
            var v = signed()
            while (true) v = when (take("*xX×/÷")) {
                null -> return v
                '/', '÷' -> v / signed().also { require(it != 0.0) }
                else -> v * signed()
            }
        }

        private fun signed(): Double = when (take("+-")) { '-' -> -signed(); '+' -> signed(); else -> power() }

        private fun power(): Double {
            val base = percent()
            return if (take("^") != null) Math.pow(base, signed()) else base
        }

        private fun percent(): Double {
            var v = atom()
            while (take("%") != null) v /= 100
            return v
        }

        private fun atom(): Double {
            if (take("(") != null) return sum().also { require(take(")") != null) }
            skipSpaces()
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == ',')) i++
            return requireNotNull(s.substring(start, i).replace(',', '.').toDoubleOrNull())
        }
    }
}
