package dev.foldbar.search

import dev.foldbar.core.text.Normalizer

/**
 * SQL LIKE cannot ignore Vietnamese diacritics, so the pattern lets every letter that can carry
 * a mark match any single character ("bao cao" -> "%b__ c__%"). The provider rows it returns are
 * a superset; callers filter them again with [matches].
 */
object SqlLike {
    private const val MARKABLE = "aeiouyd"

    fun pattern(query: String): String {
        val sb = StringBuilder("%")
        for (ch in Normalizer.normalize(query)) {
            when {
                ch in MARKABLE -> sb.append('_')
                ch == '%' || ch == '_' || ch == '\\' -> sb.append('\\').append(ch)
                else -> sb.append(ch)
            }
        }
        return sb.append('%').toString()
    }

    fun matches(query: String, text: String): Boolean =
        Normalizer.normalize(text).contains(Normalizer.normalize(query))
}
