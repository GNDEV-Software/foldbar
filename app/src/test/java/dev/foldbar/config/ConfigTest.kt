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
            launchLoneApp = false, launchLoneAppDelayMs = 1_200, translateEnabled = true, autoUpdateCheck = false,
        )
        assertEquals(c, Config.fromMap(c.toMap()))
    }

    @Test fun `the lone app delay defaults to 350 ms and stays inside its range`() {
        assertEquals(350, Config().launchLoneAppDelayMs)
        assertEquals(0, Config.fromMap(mapOf("launch_lone_app_delay_ms" to "-5")).launchLoneAppDelayMs)
        assertEquals(2_000, Config.fromMap(mapOf("launch_lone_app_delay_ms" to "99999")).launchLoneAppDelayMs)
        assertEquals(350, Config.fromMap(mapOf("launch_lone_app_delay_ms" to "slow")).launchLoneAppDelayMs)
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

    @Test fun `the panel blur percentage is kept between 0 and 100`() {
        assertEquals(30, Config().blurPercent)
        assertEquals(75, Config.fromMap(Config(blurPercent = 75).toMap()).blurPercent)
        assertEquals(100, Config.fromMap(mapOf("blur_percent" to "250")).blurPercent)
        assertEquals(0, Config.fromMap(mapOf("blur_percent" to "-5")).blurPercent)
        assertEquals(30, Config.fromMap(mapOf("blur_percent" to "lots")).blurPercent)
    }

    @Test fun `0 percent is a fully opaque panel and 100 percent a fully transparent one`() {
        assertEquals(1f, Config(blurPercent = 0).panelAlpha)
        assertEquals(0f, Config(blurPercent = 100).panelAlpha)
        assertEquals(0.75f, Config(blurPercent = 25).panelAlpha)
    }

    @Test fun `search zoom runs from 50 to 130 percent and starts at 100`() {
        assertEquals(100, Config().searchZoom)
        assertEquals(70, Config.fromMap(Config(searchZoom = 70).toMap()).searchZoom)
        assertEquals(50, Config.fromMap(mapOf("search_zoom" to "10")).searchZoom)
        assertEquals(130, Config.fromMap(mapOf("search_zoom" to "500")).searchZoom)
        assertEquals(100, Config.fromMap(mapOf("search_zoom" to "big")).searchZoom)
    }

    @Test fun `disabled apps show until the owner hides them`() {
        assertEquals(false, Config().hideDisabledApps)
        assertEquals(true, Config.fromMap(Config(hideDisabledApps = true).toMap()).hideDisabledApps)
    }

    @Test fun `apps can be switched off like any other connector`() {
        assertEquals(setOf(dev.foldbar.core.search.Source.APP), Config.fromMap(mapOf("hidden_sources" to "APP")).hiddenSources)
    }

    @Test fun `results made from the query are not connectors and cannot be switched off`() {
        assertEquals(emptySet(), Config.fromMap(mapOf("hidden_sources" to "WEB,CALC")).hiddenSources)
    }
}
