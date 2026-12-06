package dev.foldbar.core.fold

/** A rectangle in window pixels. */
data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** A fold of the screen as Jetpack WindowManager reports it. */
data class Fold(val bounds: Area, val vertical: Boolean, val halfOpen: Boolean)

/**
 * The part of the window the search panel may use. Flat, a fold is just more screen. Half open, the
 * panel keeps off the bend: above it when the phone stands like a laptop (Flex mode, the keyboard
 * comes up in the lower half), on the right-hand page when it is held like a book.
 */
fun panelArea(window: Area, fold: Fold?): Area = when {
    fold == null || !fold.halfOpen -> window
    fold.vertical -> window.copy(left = fold.bounds.right)
    else -> window.copy(bottom = fold.bounds.top)
}
