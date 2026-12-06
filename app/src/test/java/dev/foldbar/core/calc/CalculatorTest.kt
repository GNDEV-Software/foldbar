package dev.foldbar.core.calc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalculatorTest {
    private fun calc(s: String) = Calculator.evaluate(s)?.let(Calculator::format)

    @Test fun `adds and multiplies with the usual precedence`() = assertEquals("14", calc("2+3*4"))
    @Test fun `brackets come first`() = assertEquals("20", calc("(2+3)*4"))
    @Test fun `spaces are ignored`() = assertEquals("7", calc(" 1 + 2 * 3 "))
    @Test fun `division gives decimals`() = assertEquals("2.5", calc("5/2"))
    @Test fun `long decimals are rounded`() = assertEquals("0.333333", calc("1/3"))
    @Test fun `a comma is a decimal point`() = assertEquals("4", calc("1,5+2,5"))
    @Test fun `x and the printed signs work`() = assertEquals("3", calc("2x3÷2×1"))
    @Test fun `powers bind tighter and to the right`() = assertEquals("512", calc("2^3^2"))
    @Test fun `a leading minus`() = assertEquals("-4", calc("-2*2"))
    @Test fun `minus after an operator`() = assertEquals("-6", calc("3*-2"))
    @Test fun `percent of a number`() = assertEquals("30", calc("15%*200"))
    @Test fun `float noise is hidden`() = assertEquals("0.3", calc("0.1+0.2"))
    @Test fun `large whole numbers stay whole`() = assertEquals("1000000", calc("1000*1000"))
    @Test fun `division by zero has no answer`() = assertNull(calc("1/0"))
    @Test fun `unfinished input has no answer`() = assertNull(calc("2+"))
    @Test fun `unbalanced brackets have no answer`() = assertNull(calc("(2+3"))
    @Test fun `letters have no answer`() = assertNull(calc("abc"))
    @Test fun `empty input has no answer`() = assertNull(calc(""))
    @Test fun `two numbers in a row have no answer`() = assertNull(calc("2 3"))
}
