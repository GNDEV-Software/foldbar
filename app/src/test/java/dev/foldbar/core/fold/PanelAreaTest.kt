package dev.foldbar.core.fold

import kotlin.test.Test
import kotlin.test.assertEquals

class PanelAreaTest {
    private val window = Area(0, 0, 2000, 2400)

    @Test fun `with no fold the panel has the whole window`() {
        assertEquals(window, panelArea(window, fold = null))
    }

    @Test fun `flat open, the hinge is ignored`() {
        val hinge = Fold(Area(990, 0, 1010, 2400), vertical = true, halfOpen = false)
        assertEquals(window, panelArea(window, hinge))
    }

    // Flex mode: the phone stands like a laptop, the screen bends along a horizontal hinge.
    @Test fun `half open like a laptop, the panel stays above the hinge`() {
        val hinge = Fold(Area(0, 1190, 2000, 1210), vertical = false, halfOpen = true)
        assertEquals(Area(0, 0, 2000, 1190), panelArea(window, hinge))
    }

    // Book posture: the hinge runs top to bottom; the panel takes the right-hand page.
    @Test fun `half open like a book, the panel keeps to one page`() {
        val hinge = Fold(Area(990, 0, 1010, 2400), vertical = true, halfOpen = true)
        assertEquals(Area(1010, 0, 2000, 2400), panelArea(window, hinge))
    }
}
