package dev.foldbar.search

import dev.foldbar.core.text.tr
import android.content.BroadcastReceiver
import android.content.ComponentName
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    /** Leave disabled apps out of the results (the owner's setting). */
    @Volatile var hideDisabled = false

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
        dev.foldbar.ui.ResultIcons.clear() // an updated app may bring a new icon
    }

    /** Build the index ahead of the first keystroke. */
    suspend fun warmUp() {
        entries()
    }

    fun entry(packageName: String): Entry? = index?.firstOrNull { it.packageName == packageName }

    private val building = Mutex()

    // warmUp and the first search can start at once; the lock lets them share one build
    suspend fun entries(): List<Entry> = index ?: building.withLock {
        index ?: withContext(Dispatchers.IO) { build().also { index = it } }
    }

    override suspend fun search(query: String): List<SearchResult> {
        val q = Normalizer.normalize(query)
        val all = entries()
        val hide = hideDisabled
        return withContext(Dispatchers.Default) { all.mapNotNull { e ->
            if (hide && e.disabled) return@mapNotNull null
            FuzzyMatcher.scoreNormalized(q, e.normalized)?.let { score ->
                SearchResult(
                    key = "app:${e.packageName}",
                    source = Source.APP,
                    title = e.label,
                    subtitle = if (e.disabled) tr("Đã tắt", "Disabled") else null,
                    score = score,
                    target = Target.App(e.packageName, e.activity),
                    disabled = e.disabled,
                )
            }
        } }
    }

    private fun build(): List<Entry> {
        val pm = app.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val flags = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
        return pm.queryIntentActivities(launcher, flags)
            .filter { it.activityInfo.packageName != app.packageName }
            .mapNotNull { info ->
                val ai = info.activityInfo
                val appDisabled = !ai.applicationInfo.enabled ||
                    pm.getApplicationEnabledSetting(ai.packageName) >= PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                val componentEnabled = when (pm.getComponentEnabledSetting(ComponentName(ai.packageName, ai.name))) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> ai.enabled
                    else -> false
                }
                // MATCH_DISABLED_COMPONENTS also returns switched-off icon aliases of working apps;
                // those cannot be opened, so only a wholly disabled app is kept in its disabled form.
                if (!appDisabled && !componentEnabled) return@mapNotNull null
                val label = info.loadLabel(pm).toString()
                componentEnabled to Entry(
                    packageName = ai.packageName,
                    activity = ai.name,
                    label = label,
                    normalized = Normalizer.normalize(label),
                    disabled = appDisabled,
                    isSystem = ai.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0,
                )
            }
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.packageName }
    }
}
