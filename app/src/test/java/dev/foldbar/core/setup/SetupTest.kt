package dev.foldbar.core.setup

import kotlin.test.Test
import kotlin.test.assertEquals

class SetupTest {
    private val none = DeviceFacts()

    @Test fun `a phone with no sign of root is the no-root mode`() = assertEquals(Mode.NO_ROOT, detectMode(none))
    @Test fun `a root manager means root mode`() = assertEquals(Mode.ROOT, detectMode(none.copy(rootManagerInstalled = true)))
    @Test fun `working su means root mode`() = assertEquals(Mode.ROOT, detectMode(none.copy(rootGranted = true)))
    @Test fun `a running module means root mode`() = assertEquals(Mode.ROOT, detectMode(none.copy(hookSeen = true)))
    @Test fun `the owner's choice wins`() {
        assertEquals(Mode.NO_ROOT, detectMode(none.copy(rootGranted = true), override = Mode.NO_ROOT))
        assertEquals(Mode.ROOT, detectMode(none, override = Mode.ROOT))
    }
}
