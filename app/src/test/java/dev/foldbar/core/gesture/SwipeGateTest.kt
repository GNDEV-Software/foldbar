package dev.foldbar.core.gesture

import dev.foldbar.core.gesture.SwipeGate.Decision.OPEN
import dev.foldbar.core.gesture.SwipeGate.Decision.PASS
import dev.foldbar.core.gesture.SwipeGate.Decision.SWALLOW
import dev.foldbar.core.gesture.SwipeGate.Phase.END
import dev.foldbar.core.gesture.SwipeGate.Phase.MOVE
import dev.foldbar.core.gesture.SwipeGate.Phase.START
import kotlin.test.Test
import kotlin.test.assertEquals

class SwipeGateTest {
    private val gate = SwipeGate()

    @Test fun `opens only once the finger has travelled the threshold`() {
        assertEquals(SWALLOW, gate.onEvent(START, 500f, 100f, true))
        assertEquals(SWALLOW, gate.onEvent(MOVE, 599f, 100f, true))
        assertEquals(OPEN, gate.onEvent(MOVE, 600f, 100f, true))
    }

    @Test fun `opens once per gesture`() {
        gate.onEvent(START, 0f, 100f, true)
        assertEquals(OPEN, gate.onEvent(MOVE, 150f, 100f, true))
        assertEquals(SWALLOW, gate.onEvent(MOVE, 300f, 100f, true))
        assertEquals(SWALLOW, gate.onEvent(END, 300f, 100f, true))
    }

    @Test fun `a short swipe opens nothing`() {
        gate.onEvent(START, 0f, 100f, true)
        gate.onEvent(MOVE, 60f, 100f, true)
        assertEquals(SWALLOW, gate.onEvent(END, 60f, 100f, true))
    }

    @Test fun `the next gesture measures from its own start`() {
        gate.onEvent(START, 0f, 100f, true)
        gate.onEvent(END, 90f, 100f, true)
        assertEquals(SWALLOW, gate.onEvent(START, 400f, 100f, true))
        assertEquals(SWALLOW, gate.onEvent(MOVE, 450f, 100f, true))
        assertEquals(OPEN, gate.onEvent(MOVE, 520f, 100f, true))
    }

    @Test fun `a stream that begins without a start event measures from its first event`() {
        assertEquals(SWALLOW, gate.onEvent(MOVE, 200f, 100f, true))
        assertEquals(OPEN, gate.onEvent(MOVE, 310f, 100f, true))
    }

    @Test fun `the release itself can cross the threshold`() {
        gate.onEvent(START, 0f, 100f, true)
        assertEquals(OPEN, gate.onEvent(END, 120f, 100f, true))
    }

    @Test fun `switched off it passes the whole gesture through`() {
        assertEquals(PASS, gate.onEvent(START, 0f, 100f, false))
        assertEquals(PASS, gate.onEvent(MOVE, 500f, 100f, false))
        assertEquals(PASS, gate.onEvent(END, 500f, 100f, false))
    }

    @Test fun `a gesture keeps the on-off state it started with`() {
        gate.onEvent(START, 0f, 100f, false)
        assertEquals(PASS, gate.onEvent(MOVE, 500f, 100f, true))
    }
}
