package dev.foldbar.core.text

/**
 * Lets a keyboard's cursor gesture (sliding along the space bar) drive the result selection.
 * Such keyboards move the text cursor directly and stop at the end of the text, so the field keeps
 * a few spaces after the query as room to move into. A cursor pushed right of the query means
 * "next result", pushed left "previous result"; the caller then puts the cursor back.
 */
object CursorPad {
    const val PAD = "    "

    data class Change(val query: String, val move: Int)

    fun wrap(query: String): String = query + PAD

    /** [newText] and [newCursor] are what the field now holds; [oldQuery] is the query before. */
    fun read(oldQuery: String, newText: String, newCursor: Int): Change {
        val query = if (newText.endsWith(PAD)) {
            newText.dropLast(PAD.length)
        } else {
            // part of the pad was deleted: whatever trailing spaces are left belong to it
            newText.dropLast(newText.takeLast(PAD.length).takeLastWhile { it == ' ' }.length)
        }
        val move = if (query == oldQuery) (newCursor - query.length).coerceIn(-1, 1) else 0
        return Change(query, move)
    }
}
