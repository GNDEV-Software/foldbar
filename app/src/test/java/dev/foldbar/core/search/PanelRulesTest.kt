package dev.foldbar.core.search

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PanelRulesTest {
    @Test fun `hiding the keyboard before typing anything closes the panel`() {
        assertTrue(closesOnKeyboardHide(""))
        assertTrue(closesOnKeyboardHide("   "))
    }

    @Test fun `hiding the keyboard after a search keeps the results open`() {
        assertFalse(closesOnKeyboardHide("kernel"))
        assertFalse(closesOnKeyboardHide("/remind"))
    }
}
