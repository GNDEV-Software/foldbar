package dev.foldbar.core.text

import kotlin.test.Test
import kotlin.test.assertEquals

class CursorPadTest {
    private val pad = CursorPad.PAD
    private val lead = CursorPad.LEAD
    private val l = lead.length

    @Test fun `cursor pushed right of the query moves the selection down`() {
        assertEquals(CursorPad.Change("se", 1), CursorPad.read("se", "${lead}se$pad", l + 3))
    }

    @Test fun `cursor pushed left moves the selection up`() {
        assertEquals(CursorPad.Change("se", -1), CursorPad.read("se", "${lead}se$pad", l + 1))
    }

    // Recent results show while the field is empty; there must be room to slide left too.
    @Test fun `with nothing typed, sliding left still moves the selection up`() {
        assertEquals(CursorPad.Change("", -1), CursorPad.read("", "$lead$pad", l - 1))
    }

    @Test fun `with nothing typed, sliding right moves the selection down`() {
        assertEquals(CursorPad.Change("", 1), CursorPad.read("", "$lead$pad", l + 1))
    }

    @Test fun `a jump of several places is still one step`() {
        assertEquals(1, CursorPad.read("se", "${lead}se$pad", l + 5).move)
    }

    @Test fun `typing changes the query and moves nothing`() {
        assertEquals(CursorPad.Change("set", 0), CursorPad.read("se", "${lead}set$pad", l + 3))
    }

    @Test fun `deleting changes the query and moves nothing`() {
        assertEquals(CursorPad.Change("s", 0), CursorPad.read("se", "${lead}s$pad", l + 1))
    }

    @Test fun `backspace at the start eats into the lead, not the query`() {
        assertEquals(CursorPad.Change("se", 0), CursorPad.read("se", "${lead.drop(1)}se$pad", l - 1))
    }

    @Test fun `a trailing space the owner typed is part of the query`() {
        assertEquals(CursorPad.Change("/remind ", 0), CursorPad.read("/remind", "$lead/remind $pad", l + 8))
    }

    @Test fun `cursor resting at the end of the query moves nothing`() {
        assertEquals(CursorPad.Change("se", 0), CursorPad.read("se", "${lead}se$pad", l + 2))
    }

    @Test fun `a damaged pad is not mistaken for query text`() {
        assertEquals("se", CursorPad.read("se", "${lead}se  ", l + 2).query)
    }

    @Test fun `wrap puts the lead before and the pad after`() {
        assertEquals("${lead}se$pad", CursorPad.wrap("se"))
    }

    @Test fun `the cursor goes back to the end of the query after a move`() {
        assertEquals(l + 2, CursorPad.cursorAfter("se", newCursor = l + 4, moved = true))
    }

    @Test fun `while editing the cursor stays where it is, but never inside the lead or the pad`() {
        assertEquals(l + 1, CursorPad.cursorAfter("se", newCursor = l + 1, moved = false))
        assertEquals(l, CursorPad.cursorAfter("se", newCursor = 0, moved = false))
        assertEquals(l + 2, CursorPad.cursorAfter("se", newCursor = l + 4, moved = false))
    }
}
