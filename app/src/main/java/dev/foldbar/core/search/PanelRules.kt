package dev.foldbar.core.search

/**
 * With the keyboard up, Back only hides the keyboard and never reaches the app, so a keyboard that
 * goes away reads as "close the panel" - unless a search has something on screen. Then hiding the
 * keyboard is how the owner gets a look at all of it, so the panel stays (Back closes it).
 */
fun closesOnKeyboardHide(query: String, hasResults: Boolean): Boolean = query.isBlank() || !hasResults
