package dev.foldbar.core.search

import kotlinx.serialization.Serializable

/** Declaration order is the tie-break priority between sources. */
@Serializable
enum class Source {
    APP, SETTING, CONTACT, FILE, MESSAGE,
    /** The query translated online (Google Translate); an opt-in connector, made from the query. */
    TRANSLATE,
    /** Made from the query itself, not found on the phone: searching the web for it. */
    WEB,
    /** Made from the query itself: the answer to the arithmetic typed. */
    CALC;

    /** Things found on the phone, which the owner switches on and off; the rest are made from the query. */
    val searchable: Boolean get() = this != WEB && this != CALC && this != TRANSLATE
}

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
    /** Search the web for [query] with the phone's default search engine. */
    @Serializable
    data class WebSearch(val query: String) : Target
    /** The answer [value] to [expression]; opening it copies the answer. */
    @Serializable
    data class Calculation(val expression: String, val value: String) : Target
    /** [text] translated from language [from] to [to]; opening it copies [translated]. */
    @Serializable
    data class Translation(val text: String, val translated: String, val from: String, val to: String) : Target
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
