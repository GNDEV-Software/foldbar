package dev.foldbar.config

import dev.foldbar.core.search.Source
import dev.foldbar.core.setup.Mode
import dev.foldbar.core.text.tr

enum class FontChoice(private val vi: String, private val en: String) {
    ONE_UI("Mặc định (One UI Sans)", "Default (One UI Sans)"),
    ROBOTO("Roboto", "Roboto"),
    SERIF("Có chân (Serif)", "Serif"),
    MONO("Đơn cách (Monospace)", "Monospace");

    val label get() = tr(vi, en)
}

enum class TextSize(private val vi: String, private val en: String, val scale: Float) {
    SMALL("Nhỏ", "Small", 0.9f),
    MEDIUM("Trung bình", "Medium", 1f),
    LARGE("Lớn", "Large", 1.15f),
    HUGE("Rất lớn", "Extra large", 1.3f);

    val label get() = tr(vi, en)
}

enum class Language(private val vi: String, private val en: String) {
    SYSTEM("Theo hệ thống", "System default"),
    VIETNAMESE("Tiếng Việt", "Tiếng Việt"),
    ENGLISH("English", "English");

    val label get() = tr(vi, en)

    /** Vietnamese when the phone is in Vietnamese, English for every other system language. */
    fun isEnglish(systemLanguage: String): Boolean = when (this) {
        SYSTEM -> systemLanguage != "vi"
        VIETNAMESE -> false
        ENGLISH -> true
    }
}

/** How the search panel sits over what is behind it. */
enum class PanelStyle(private val vi: String, private val en: String) {
    /** The screen behind is blurred and the panel lets a little of it through. */
    BLUR("Mờ", "Blur"),
    /** A solid panel over a dimmed screen. */
    OPAQUE("Đặc", "Opaque");

    val label get() = tr(vi, en)
}

/** Everything the owner can change on the settings screen. */
data class Config(
    val swipeEnabled: Boolean = true,
    /** How far the finger must travel down before the panel opens. */
    val swipeDistanceDp: Int = 90,
    val language: Language = Language.SYSTEM,
    val font: FontChoice = FontChoice.ONE_UI,
    val textSize: TextSize = TextSize.MEDIUM,
    /** Sliding along the keyboard's space bar moves the selection up and down. */
    val spaceSwipeMoves: Boolean = true,
    /** Volume up/down move the selection while the panel is open. */
    val volumeKeysMove: Boolean = true,
    /** The first-run setup screen was finished; until then the app icon opens it. */
    val setupDone: Boolean = false,
    /** Root or no-root mode chosen by the owner; null means detected. */
    val modeOverride: Mode? = null,
    /** Sources left out of the search. Apps are always searched. */
    val hiddenSources: Set<Source> = emptySet(),
    val panelStyle: PanelStyle = PanelStyle.BLUR,
) {
    fun toMap(): Map<String, String> = mapOf(
        SWIPE_ENABLED to swipeEnabled.toString(),
        SWIPE_DISTANCE_DP to swipeDistanceDp.toString(),
        LANGUAGE to language.name,
        FONT to font.name,
        TEXT_SIZE to textSize.name,
        VOLUME_KEYS to volumeKeysMove.toString(),
        SPACE_SWIPE to spaceSwipeMoves.toString(),
        HIDDEN_SOURCES to hiddenSources.joinToString(",") { it.name },
        SETUP_DONE to setupDone.toString(),
        MODE to (modeOverride?.name ?: ""),
        PANEL_STYLE to panelStyle.name,
    )

    companion object {
        const val MIN_SWIPE_DP = 20
        const val MAX_SWIPE_DP = 400
        const val SWIPE_ENABLED = "swipe_enabled"
        const val SWIPE_DISTANCE_DP = "swipe_distance_dp"
        const val LANGUAGE = "language"
        const val FONT = "font"
        const val TEXT_SIZE = "text_size"
        const val VOLUME_KEYS = "volume_keys_move"
        const val SPACE_SWIPE = "space_swipe_moves"
        const val SETUP_DONE = "setup_done"
        const val MODE = "mode"
        const val HIDDEN_SOURCES = "hidden_sources"
        const val PANEL_STYLE = "panel_style"

        fun fromMap(map: Map<String, String>): Config {
            val d = Config()
            return Config(
                swipeEnabled = map[SWIPE_ENABLED]?.toBooleanStrictOrNull() ?: d.swipeEnabled,
                swipeDistanceDp = (map[SWIPE_DISTANCE_DP]?.toIntOrNull() ?: d.swipeDistanceDp).coerceIn(MIN_SWIPE_DP, MAX_SWIPE_DP),
                language = Language.entries.firstOrNull { it.name == map[LANGUAGE] } ?: d.language,
                font = FontChoice.entries.firstOrNull { it.name == map[FONT] } ?: d.font,
                textSize = TextSize.entries.firstOrNull { it.name == map[TEXT_SIZE] } ?: d.textSize,
                spaceSwipeMoves = map[SPACE_SWIPE]?.toBooleanStrictOrNull() ?: d.spaceSwipeMoves,
                volumeKeysMove = map[VOLUME_KEYS]?.toBooleanStrictOrNull() ?: d.volumeKeysMove,
                setupDone = map[SETUP_DONE]?.toBooleanStrictOrNull() ?: d.setupDone,
                modeOverride = Mode.entries.firstOrNull { it.name == map[MODE] },
                hiddenSources = map[HIDDEN_SOURCES].orEmpty().split(',')
                    .mapNotNull { name -> Source.entries.firstOrNull { it.name == name } }
                    .filter { it != Source.APP }.toSet(),
                panelStyle = PanelStyle.entries.firstOrNull { it.name == map[PANEL_STYLE] } ?: d.panelStyle,
            )
        }
    }
}
