package dev.foldbar.core.search

/**
 * With the keyboard up, Back only hides the keyboard and never reaches the app, so a keyboard that
 * goes away reads as "close the panel" - but only before anything was typed. Once there is a search,
 * hiding the keyboard is how the owner gets a look at all the results, so the panel stays.
 */
fun closesOnKeyboardHide(query: String): Boolean = query.isBlank()
