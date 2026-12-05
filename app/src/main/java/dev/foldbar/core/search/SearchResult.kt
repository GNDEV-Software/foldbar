package dev.foldbar.core.search

import kotlinx.serialization.Serializable

/** Declaration order is the tie-break priority between sources. */
@Serializable
enum class Source { APP, SETTING, CONTACT, FILE, MESSAGE }

@Serializable
sealed interface Target {
    @Serializable
    data class App(val packageName: String, val activity: String) : Target
    @Serializable
    data class SettingPage(val action: String, val packageName: String? = null, val className: String? = null) : Target
    @Serializable
    data class Contact(val lookupUri: String) : Target
    @Serializable
    data class Conversation(val address: String) : Target
    @Serializable
    data class FileItem(val contentUri: String, val mimeType: String?) : Target
}

@Serializable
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
