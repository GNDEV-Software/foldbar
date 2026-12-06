package dev.foldbar.core.setup

import kotlin.test.Test
import kotlin.test.assertEquals

class LaunchTest {
    private val home = setOf("com.sec.android.app.launcher")

    @Test fun `before setup everything opens setup`() {
        assertEquals(LaunchTarget.SETUP, launchTarget(false, "com.sec.android.app.launcher", home))
        assertEquals(LaunchTarget.SETUP, launchTarget(false, "com.samsung.android.sidegesturepad", home))
    }

    @Test fun `the app icon on the home screen opens settings`() =
        assertEquals(LaunchTarget.SETTINGS, launchTarget(true, "com.sec.android.app.launcher", home))

    @Test fun `another app opening Foldbar gets the search panel`() =
        assertEquals(LaunchTarget.SEARCH, launchTarget(true, "com.samsung.android.sidegesturepad", home))

    @Test fun `an unknown opener gets settings`() = assertEquals(LaunchTarget.SETTINGS, launchTarget(true, null, home))

    // One Hand Operation+ has One UI Home start the app, with the task kept out of Recents.
    @Test fun `a home-app launch kept out of Recents gets the search panel`() =
        assertEquals(LaunchTarget.SEARCH, launchTarget(true, "com.sec.android.app.launcher", home, excludedFromRecents = true))
}
