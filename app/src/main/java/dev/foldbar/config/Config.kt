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
    /** Connectors left out of the search; apps can be switched off too. */
    val hiddenSources: Set<Source> = emptySet(),
    /**
     * How see-through the search panel is over the blurred screen behind it:
     * 0 is a solid panel, 100 leaves only the blur.
     */
    val blurPercent: Int = 30,
    /** Size of the whole search panel, in percent of normal. */
    val searchZoom: Int = 100,
    /** Leave apps that are switched off (disabled) out of the results. */
    val hideDisabledApps: Boolean = false,
    /** A search that finds one app and nothing else opens it without Enter. */
    val launchLoneApp: Boolean = true,
    /** How long a lone app waits before it opens, in milliseconds: time to keep typing. */
    val launchLoneAppDelayMs: Int = DEFAULT_LONE_APP_DELAY_MS,
    /** The Translate connector: online, so off until the owner turns it on. */
    val translateEnabled: Boolean = false,
    /** Look for a newer release on GitHub now and then, and say so in a notification. */
    val autoUpdateCheck: Boolean = true,
) {
    /** The panel's opacity for [blurPercent]: 1 at 0 %, 0 at 100 %. */
    val panelAlpha: Float get() = 1f - blurPercent / 100f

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
        BLUR_PERCENT to blurPercent.toString(),
        SEARCH_ZOOM to searchZoom.toString(),
        HIDE_DISABLED to hideDisabledApps.toString(),
        LAUNCH_LONE_APP to launchLoneApp.toString(),
        LONE_APP_DELAY to launchLoneAppDelayMs.toString(),
        TRANSLATE to translateEnabled.toString(),
        AUTO_UPDATE to autoUpdateCheck.toString(),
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
        const val BLUR_PERCENT = "blur_percent"
        const val MAX_BLUR_PERCENT = 100
        const val SEARCH_ZOOM = "search_zoom"
        const val HIDE_DISABLED = "hide_disabled_apps"
        const val LAUNCH_LONE_APP = "launch_lone_app"
        const val LONE_APP_DELAY = "launch_lone_app_delay_ms"
        const val DEFAULT_LONE_APP_DELAY_MS = 350
        const val MAX_LONE_APP_DELAY_MS = 2_000
        const val TRANSLATE = "translate_enabled"
        const val AUTO_UPDATE = "auto_update_check"
        const val MIN_ZOOM = 50
        const val MAX_ZOOM = 130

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
                    .filter { it.searchable }.toSet(),
                blurPercent = (map[BLUR_PERCENT]?.toIntOrNull() ?: d.blurPercent).coerceIn(0, MAX_BLUR_PERCENT),
                searchZoom = (map[SEARCH_ZOOM]?.toIntOrNull() ?: d.searchZoom).coerceIn(MIN_ZOOM, MAX_ZOOM),
                hideDisabledApps = map[HIDE_DISABLED]?.toBooleanStrictOrNull() ?: d.hideDisabledApps,
                launchLoneApp = map[LAUNCH_LONE_APP]?.toBooleanStrictOrNull() ?: d.launchLoneApp,
                launchLoneAppDelayMs = (map[LONE_APP_DELAY]?.toIntOrNull() ?: d.launchLoneAppDelayMs)
                    .coerceIn(0, MAX_LONE_APP_DELAY_MS),
                translateEnabled = map[TRANSLATE]?.toBooleanStrictOrNull() ?: d.translateEnabled,
                autoUpdateCheck = map[AUTO_UPDATE]?.toBooleanStrictOrNull() ?: d.autoUpdateCheck,
            )
        }
    }
}
