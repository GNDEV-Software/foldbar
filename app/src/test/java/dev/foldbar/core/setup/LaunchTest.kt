package dev.foldbar.core.setup

import kotlin.test.Test
import kotlin.test.assertEquals

class LaunchTest {
    private val home = setOf("com.sec.android.app.launcher")
    private val launcher = "com.sec.android.app.launcher"

    @Test fun `before setup everything opens setup`() {
        assertEquals(LaunchTarget.SETUP, launchTarget(false, launcher, home, fromIcon = true))
        assertEquals(LaunchTarget.SETUP, launchTarget(false, "com.samsung.android.sidegesturepad", home, fromIcon = false))
    }

    // One UI Home sends the tapped icon's position with the launch; seen on the phone from the app drawer.
    @Test fun `tapping the icon on the home screen or in the app drawer opens settings`() =
        assertEquals(LaunchTarget.SETTINGS, launchTarget(true, launcher, home, fromIcon = true))

    @Test fun `another app opening Foldbar gets the search panel`() =
        assertEquals(LaunchTarget.SEARCH, launchTarget(true, "com.samsung.android.sidegesturepad", home, fromIcon = false))

    // One Hand Operation+ can have One UI Home start the app: then no icon was tapped.
    @Test fun `the home app starting Foldbar without an icon tap gets the search panel`() =
        assertEquals(LaunchTarget.SEARCH, launchTarget(true, launcher, home, fromIcon = false))

    @Test fun `an unknown opener gets settings`() =
        assertEquals(LaunchTarget.SETTINGS, launchTarget(true, null, home, fromIcon = false))
}
