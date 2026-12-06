package dev.foldbar.core.text

/**
 * Lets a keyboard's cursor gesture (sliding along the space bar) drive the result selection.
 * Such keyboards move the text cursor directly and stop at the ends of the text, so the field keeps
 * room on both sides of the query: invisible zero-width marks before it ([LEAD]) and a few spaces
 * after it ([PAD]). A cursor pushed right of the query means "next result", pushed left of where it
 * rests means "previous result"; the caller then puts the cursor back at the end of the query.
 * The lead matters when nothing is typed yet (Recent shows): without it the cursor sits at the very
 * start and has nowhere to go to the left.
 */
object CursorPad {
    const val PAD = "    "
    const val LEAD = "​​"

    data class Change(val query: String, val move: Int)

    fun wrap(query: String): String = LEAD + query + PAD

    /** [newText] and [newCursor] are what the field now holds; [oldQuery] is the query before. */
    fun read(oldQuery: String, newText: String, newCursor: Int): Change {
        val lead = newText.takeWhile { it == ZERO_WIDTH }.length
        val body = newText.drop(lead)
        val query = if (body.endsWith(PAD)) {
            body.dropLast(PAD.length)
        } else {
            // part of the pad was deleted: whatever trailing spaces are left belong to it
            body.dropLast(body.takeLast(PAD.length).takeLastWhile { it == ' ' }.length)
        }
        // A lead mark deleted by backspace is not a move: the query is untouched and wrap restores it.
        val move = if (query == oldQuery && lead == LEAD.length) (newCursor - (lead + query.length)).coerceIn(-1, 1) else 0
        return Change(query, move)
    }

    /** Where the cursor goes after [read]: back to the end of the query after a move, else kept inside the query. */
    fun cursorAfter(query: String, newCursor: Int, moved: Boolean): Int =
        if (moved) LEAD.length + query.length else newCursor.coerceIn(LEAD.length, LEAD.length + query.length)

    private const val ZERO_WIDTH = '​'
}
