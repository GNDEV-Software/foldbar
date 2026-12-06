package dev.foldbar.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source

class SettingSource(context: Context) : SearchSource {
    override val source = Source.SETTING
    override val minQueryLength = 1

    /** Only pages this device can actually open. */
    private val entries: List<SettingEntry> by lazy {
        val pm = context.applicationContext.packageManager
        SettingsCatalog.entries.filter {
            pm.resolveActivity(Intent(it.target.action), PackageManager.ResolveInfoFlags.of(0)) != null
        }
    }

    private val vietnamese: Boolean get() = !dev.foldbar.core.text.Lang.english

    override fun missingPermission(): String? = null

    // the first call resolves every catalog page through the package manager, so none of it runs on the main thread
    override suspend fun search(query: String): List<SearchResult> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { entries.mapNotNull { e ->
        SettingsCatalog.score(query, e)?.let { score -> SettingsCatalog.result(e, score, english = !vietnamese) }
    } }
}
