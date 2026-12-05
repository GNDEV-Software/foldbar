package dev.foldbar.search

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import dev.foldbar.core.search.FuzzyMatcher
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import dev.foldbar.core.text.Normalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Launcher activities of the current user, disabled apps included. */
class AppSource(context: Context) : SearchSource {
    private val app = context.applicationContext
    override val source = Source.APP
    override val minQueryLength = 1

    data class Entry(
        val packageName: String,
        val activity: String,
        val label: String,
        val normalized: String,
        val disabled: Boolean,
        val isSystem: Boolean,
    )

    @Volatile private var index: List<Entry>? = null

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        app.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = refresh()
        }, filter, Context.RECEIVER_NOT_EXPORTED)
    }

    override fun missingPermission(): String? = null

    /** Forget the index; the next search rebuilds it. */
    fun refresh() {
        index = null
    }

    fun entry(packageName: String): Entry? = index?.firstOrNull { it.packageName == packageName }

    suspend fun entries(): List<Entry> = index ?: withContext(Dispatchers.IO) { build().also { index = it } }

    override suspend fun search(query: String): List<SearchResult> {
        val q = Normalizer.normalize(query)
        return entries().mapNotNull { e ->
            FuzzyMatcher.scoreNormalized(q, e.normalized)?.let { score ->
                SearchResult(
                    key = "app:${e.packageName}",
                    source = Source.APP,
                    title = e.label,
                    subtitle = if (e.disabled) "Đã tắt" else null,
                    score = score,
                    target = Target.App(e.packageName, e.activity),
                    disabled = e.disabled,
                )
            }
        }
    }

    private fun build(): List<Entry> {
        val pm = app.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val flags = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
        return pm.queryIntentActivities(launcher, flags)
            .filter { it.activityInfo.packageName != app.packageName }
            .map { info ->
                val ai = info.activityInfo
                val label = info.loadLabel(pm).toString()
                Entry(
                    packageName = ai.packageName,
                    activity = ai.name,
                    label = label,
                    normalized = Normalizer.normalize(label),
                    disabled = !ai.applicationInfo.enabled ||
                        pm.getApplicationEnabledSetting(ai.packageName) >= PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    isSystem = ai.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0,
                )
            }
            .distinctBy { it.packageName }
    }
}
