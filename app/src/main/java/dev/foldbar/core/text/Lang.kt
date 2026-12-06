package dev.foldbar.core.text

/** Which of the two interface languages is shown. Set once when a screen or receiver starts. */
object Lang {
    @Volatile var english = false
}

/** The Vietnamese or the English wording, by the current [Lang]. */
fun tr(vi: String, en: String): String = if (Lang.english) en else vi
