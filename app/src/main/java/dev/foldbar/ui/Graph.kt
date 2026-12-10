package dev.foldbar.ui

import android.content.Context
import android.provider.Settings
import dev.foldbar.root.AppActions
import dev.foldbar.root.RootShell
import dev.foldbar.search.AppSource
import dev.foldbar.search.ContactSource
import dev.foldbar.search.FileSource
import dev.foldbar.search.MessageSource
import dev.foldbar.search.SearchSource
import dev.foldbar.search.SettingSource
import dev.foldbar.search.UsageStore
import kotlinx.coroutines.launch

/** Process-wide singletons, so indexes survive between openings of the panel. */
object Graph {
    @Volatile private var built: Holder? = null

    class Holder(context: Context) {
        val apps = AppSource(context)
        val usage = UsageStore(context)
        val contacts = ContactSource(context)
        val sources: List<SearchSource> =
            listOf(apps, SettingSource(context), contacts, FileSource(context), MessageSource(context, contacts))
        /** The online Translate connector, added to [sources] only when the owner turned it on. */
        val translate = dev.foldbar.search.TranslateSource()

        /** Apps Foldbar refuses to disable, uninstall or wipe (spec 5.5). */
        val actions = AppActions(
            shell = { RootShell.run(it) },
            protectedPackages = setOfNotNull(
                "dev.foldbar", "com.sec.android.app.launcher", "com.android.systemui", "com.android.settings",
                "me.weishu.kernelsu", "android",
                Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                    ?.substringBefore('/')?.takeIf { it.isNotBlank() },
            ),
        )

        init {
            // first search in a new process should not wait for every app label to load
            @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
            kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { apps.warmUp() } }
        }

        @Volatile private var root = false

        /** Work that must outlive the panel, such as saving a reminder after it closed. */
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

        /** The last answer of [rootAvailable], without asking again. */
        val rootKnown: Boolean get() = root

        /** A root manager is installed, so asking for root is worth the wait. */
        fun rootMayExist(context: Context): Boolean =
            dev.foldbar.setup.SetupActivity.ROOT_MANAGERS.any { dev.foldbar.remind.isInstalled(context, it) }

        /** Asked each time until it succeeds, so granting root later needs no restart. */
        suspend fun rootAvailable(): Boolean = root || RootShell.available().also { root = it }
    }

    fun get(context: Context): Holder =
        built ?: synchronized(this) { built ?: Holder(context.applicationContext).also { built = it } }
}
