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

    override fun missingPermission(): String? = null

    override suspend fun search(query: String): List<SearchResult> = entries.mapNotNull { e ->
        SettingsCatalog.score(query, e)?.let { score ->
            SearchResult(
                key = "setting:${e.id}",
                source = Source.SETTING,
                title = e.labelVi,
                subtitle = e.labelEn.takeIf { it != e.labelVi },
                score = score,
                target = e.target,
            )
        }
    }
}
