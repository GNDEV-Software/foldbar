package dev.foldbar.core.text

import java.text.Normalizer as JNormalizer

/** Lowercases and strips Vietnamese diacritics so "Cài đặt" and "cai dat" compare equal. */
object Normalizer {
    private val marks = Regex("\\p{M}+")
    private val spaces = Regex("\\s+")

    fun normalize(s: String): String =
        JNormalizer.normalize(s.lowercase(), JNormalizer.Form.NFD)
            .replace(marks, "")
            .replace('đ', 'd')
            .replace(spaces, " ")
            .trim()
}
