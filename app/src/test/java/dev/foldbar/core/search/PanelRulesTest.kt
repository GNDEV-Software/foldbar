package dev.foldbar.core.search

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PanelRulesTest {
    @Test fun `hiding the keyboard before typing anything closes the panel`() {
        assertTrue(closesOnKeyboardHide("", hasResults = false))
        assertTrue(closesOnKeyboardHide("   ", hasResults = false))
    }

    @Test fun `hiding the keyboard after a search that found nothing closes the panel`() {
        assertTrue(closesOnKeyboardHide("zzzz", hasResults = false))
    }

    @Test fun `hiding the keyboard after a search with results keeps them open`() {
        assertFalse(closesOnKeyboardHide("kernel", hasResults = true))
        assertFalse(closesOnKeyboardHide("/remind", hasResults = true))
    }
}
