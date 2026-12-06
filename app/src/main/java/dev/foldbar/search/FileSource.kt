package dev.foldbar.search

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import dev.foldbar.core.search.FuzzyMatcher
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.os.CancellationSignal
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job

/** Files on shared storage, matched on file name through MediaStore. */
class FileSource(context: Context) : SearchSource {
    private val app = context.applicationContext
    override val source = Source.FILE
    override val minQueryLength = 2

    override fun missingPermission(): String? =
        Manifest.permission.MANAGE_EXTERNAL_STORAGE.takeIf { !Environment.isExternalStorageManager() }

    override suspend fun search(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val cols = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.RELATIVE_PATH,
            MediaStore.Files.FileColumns.MIME_TYPE,
        )
        val args = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\' AND ${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL",
            )
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(SqlLike.pattern(query)))
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.Files.FileColumns.DATE_MODIFIED))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
        }
        val out = ArrayList<SearchResult>()
        // A newer keystroke cancels this search: stop SQLite too, not only the coroutine.
        val signal = CancellationSignal()
        val stop = coroutineContext.job.invokeOnCompletion { signal.cancel() }
        try { app.contentResolver.query(files, cols, args, signal)?.use { c ->
            // The LIKE pattern over-matches, so walk newest-first until enough real hits are found.
            var scanned = 0
            while (c.moveToNext() && out.size < MAX_RESULTS && scanned++ < SCAN_CAP) {
                ensureActive()
                val name = c.getString(1) ?: continue
                if (!SqlLike.matches(query, name)) continue
                val id = c.getLong(0)
                out += SearchResult(
                    key = "file:$id",
                    source = Source.FILE,
                    title = name,
                    subtitle = c.getString(2)?.trimEnd('/'),
                    score = FuzzyMatcher.score(query, name) ?: continue,
                    target = Target.FileItem(ContentUris.withAppendedId(files, id).toString(), c.getString(3)),
                )
            }
        } } finally {
            stop.dispose()
        }
        out
    }

    private companion object {
        const val SCAN_CAP = 5_000
        const val MAX_RESULTS = 20
    }
}
