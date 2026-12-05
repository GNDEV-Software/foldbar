package dev.foldbar.ui

import android.content.Context
import dev.foldbar.search.AppSource
import dev.foldbar.search.ContactSource
import dev.foldbar.search.FileSource
import dev.foldbar.search.MessageSource
import dev.foldbar.search.SearchSource
import dev.foldbar.search.SettingSource
import dev.foldbar.search.UsageStore

/** Process-wide singletons, so indexes survive between openings of the panel. */
object Graph {
    @Volatile private var built: Holder? = null

    class Holder(context: Context) {
        val apps = AppSource(context)
        val usage = UsageStore(context)
        val contacts = ContactSource(context)
        val sources: List<SearchSource> =
            listOf(apps, SettingSource(context), contacts, FileSource(context), MessageSource(context, contacts))
    }

    fun get(context: Context): Holder =
        built ?: synchronized(this) { built ?: Holder(context.applicationContext).also { built = it } }
}
