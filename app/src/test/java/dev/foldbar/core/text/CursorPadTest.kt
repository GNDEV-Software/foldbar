package dev.foldbar.core.text

import kotlin.test.Test
import kotlin.test.assertEquals

class CursorPadTest {
    private val pad = CursorPad.PAD

    @Test fun `cursor pushed right of the query moves the selection down`() {
        assertEquals(CursorPad.Change("se", 1), CursorPad.read("se", "se$pad", 3))
    }

    @Test fun `cursor pushed left moves the selection up`() {
        assertEquals(CursorPad.Change("se", -1), CursorPad.read("se", "se$pad", 1))
    }

    @Test fun `a jump of several places is still one step`() {
        assertEquals(1, CursorPad.read("se", "se$pad", 5).move)
    }

    @Test fun `typing changes the query and moves nothing`() {
        assertEquals(CursorPad.Change("set", 0), CursorPad.read("se", "set$pad", 3))
    }

    @Test fun `deleting changes the query and moves nothing`() {
        assertEquals(CursorPad.Change("s", 0), CursorPad.read("se", "s$pad", 1))
    }

    @Test fun `a trailing space the owner typed is part of the query`() {
        assertEquals(CursorPad.Change("/remind ", 0), CursorPad.read("/remind", "/remind $pad", 8))
    }

    @Test fun `cursor resting at the end of the query moves nothing`() {
        assertEquals(CursorPad.Change("se", 0), CursorPad.read("se", "se$pad", 2))
    }

    @Test fun `a damaged pad is not mistaken for query text`() {
        assertEquals("se", CursorPad.read("se", "se  ", 2).query)
    }

    @Test fun `wrap appends the pad`() {
        assertEquals("se$pad", CursorPad.wrap("se"))
    }
}
