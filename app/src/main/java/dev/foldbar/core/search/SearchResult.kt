package dev.foldbar.core.search

/** Declaration order is the tie-break priority between sources. */
enum class Source { APP, SETTING, CONTACT, FILE, MESSAGE }

sealed interface Target {
    data class App(val packageName: String, val activity: String) : Target
    data class SettingPage(val action: String, val packageName: String? = null, val className: String? = null) : Target
    data class Contact(val lookupUri: String) : Target
    data class Conversation(val address: String) : Target
    data class FileItem(val contentUri: String, val mimeType: String?) : Target
}

data class SearchResult(
    /** Stable id, e.g. "app:com.zing.zalo". */
    val key: String,
    val source: Source,
    val title: String,
    val subtitle: String? = null,
    val score: Int,
    val target: Target,
    val disabled: Boolean = false,
)
