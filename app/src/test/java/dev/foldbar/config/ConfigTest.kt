package dev.foldbar.config

import dev.foldbar.core.search.Source
import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigTest {
    @Test fun `nothing stored gives the defaults`() {
        assertEquals(Config(), Config.fromMap(emptyMap()))
        assertEquals(90, Config().swipeDistanceDp)
        assertEquals(FontChoice.ONE_UI, Config().font)
    }

    @Test fun `survives a round trip`() {
        val c = Config(
            swipeEnabled = false, swipeDistanceDp = 200, font = FontChoice.SERIF, textSize = TextSize.LARGE,
            volumeKeysMove = false, spaceSwipeMoves = false, hiddenSources = setOf(Source.FILE, Source.MESSAGE),
        )
        assertEquals(c, Config.fromMap(c.toMap()))
    }

    @Test fun `swipe distance is kept inside its range`() {
        assertEquals(Config.MIN_SWIPE_DP, Config.fromMap(mapOf("swipe_distance_dp" to "1")).swipeDistanceDp)
        assertEquals(Config.MAX_SWIPE_DP, Config.fromMap(mapOf("swipe_distance_dp" to "9999")).swipeDistanceDp)
    }

    @Test fun `unreadable values fall back to the default`() {
        val c = Config.fromMap(mapOf("swipe_distance_dp" to "abc", "font" to "COMIC", "text_size" to "", "hidden_sources" to "FILE,NOPE"))
        assertEquals(90, c.swipeDistanceDp)
        assertEquals(FontChoice.ONE_UI, c.font)
        assertEquals(TextSize.MEDIUM, c.textSize)
        assertEquals(setOf(Source.FILE), c.hiddenSources)
    }

    @Test fun `setup state round trips and starts unfinished`() {
        assertEquals(false, Config().setupDone)
        assertEquals(null, Config().modeOverride)
        val c = Config(setupDone = true, modeOverride = dev.foldbar.core.setup.Mode.NO_ROOT)
        assertEquals(c, Config.fromMap(c.toMap()))
    }

    @Test fun `the search panel is blurred unless the owner picks opaque`() {
        assertEquals(PanelStyle.BLUR, Config().panelStyle)
        assertEquals(PanelStyle.OPAQUE, Config.fromMap(Config(panelStyle = PanelStyle.OPAQUE).toMap()).panelStyle)
        assertEquals(PanelStyle.BLUR, Config.fromMap(mapOf("panel_style" to "GLASS")).panelStyle)
    }

    @Test fun `apps can never be hidden`() {
        assertEquals(emptySet(), Config.fromMap(mapOf("hidden_sources" to "APP")).hiddenSources)
    }
}
