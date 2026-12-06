package dev.foldbar.core.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SetupTest {
    private val none = DeviceFacts()

    @Test fun `a phone with no sign of root uses One Hand Operation`() = assertEquals(Mode.NO_ROOT, detectMode(none))

    @Test fun `a rooted phone waits for the owner to choose`() {
        assertNull(detectMode(none.copy(rootManagerInstalled = true)))
        assertNull(detectMode(none.copy(rootGranted = true)))
        assertNull(detectMode(none.copy(hookSeen = true)))
    }

    @Test fun `the owner's choice wins on a rooted phone`() {
        assertEquals(Mode.ROOT, detectMode(none.copy(rootGranted = true), override = Mode.ROOT))
        assertEquals(Mode.NO_ROOT, detectMode(none.copy(rootGranted = true), override = Mode.NO_ROOT))
    }

    @Test fun `a phone without root cannot be set to root mode`() =
        assertEquals(Mode.NO_ROOT, detectMode(none, override = Mode.ROOT))

    @Test fun `rooted means any sign of root`() {
        assertFalse(none.rooted)
        assertTrue(none.copy(rootManagerInstalled = true).rooted)
    }

    @Test fun `the swipe works only in root mode`() {
        assertTrue(swipeActive(swipeSetting = true, override = Mode.ROOT))
        assertFalse(swipeActive(swipeSetting = true, override = Mode.NO_ROOT))
        assertFalse(swipeActive(swipeSetting = true, override = null))
        assertFalse(swipeActive(swipeSetting = false, override = Mode.ROOT))
    }
}
