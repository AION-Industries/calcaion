package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberFormatterTest {

    private fun format(text: String) = NumberFormatter.format(BigDecimal(text))

    private fun format(value: BigDecimal) = NumberFormatter.format(value)

    @Test
    fun `groups integer digits in threes`() {
        assertEquals("1,234", format("1234"))
        assertEquals("1,234,567", format("1234567"))
        assertEquals("123", format("123"))
    }

    @Test
    fun `keeps the fraction beside a grouped integer part`() {
        assertEquals("1,234.5", format("1234.5"))
    }

    @Test
    fun `strips trailing zeros`() {
        assertEquals("1.5", format("1.5000"))
        assertEquals("2", format("2.000"))
    }

    @Test
    fun `rounds to fifteen significant digits`() {
        val third = BigDecimal.ONE.divide(BigDecimal(3), ENGINE_CONTEXT)
        assertEquals("0.333333333333333", format(third))
    }

    @Test
    fun `switches to scientific notation at the upper threshold`() {
        assertEquals("100,000,000,000,000,000,000", format("1e20"))
        assertEquals("1E21", format("1e21"))
    }

    @Test
    fun `switches to scientific notation at the lower threshold`() {
        assertEquals("0.000001", format("1e-6"))
        assertEquals("1E-7", format("1e-7"))
    }

    @Test
    fun `scientific mantissa keeps its significant digits`() {
        assertEquals("1.5E21", format("1.5e21"))
    }

    @Test
    fun `zero has no sign`() {
        assertEquals("0", format("0"))
        assertEquals("0", format("0.000"))
    }

    @Test
    fun `negative values group their integer digits`() {
        assertEquals("-1,234", format("-1234"))
    }

    @Test
    fun `a negative one digit mantissa does not pick up a stray sign`() {
        // `unscaledValue()` on a negative value carries its `-`, which made the digit string
        // length 2 and split as `-.1E21`. The magnitude is now measured before the sign is
        // reapplied, so the `-` belongs in front of the mantissa and nowhere else.
        assertEquals("-1E21", format("-1e21"))
        assertEquals("-5E-8", format("-5e-8"))
        assertEquals("-1E-7", format("-1e-7"))
    }

    @Test
    fun `a negative multi digit mantissa keeps its decimal point after the sign`() {
        assertEquals("-1.5E21", format("-1.5e21"))
    }

    @Test
    fun `an exponent past the Int range still formats`() {
        // `1e2147483648` is a valid `BigDecimal` — unscaled 1, scale `Int.MIN_VALUE` — and the engine
        // returns it as a finished result, so the display edge has to survive it. The exponent is
        // 2147483648, which *is* one past `Int.MAX_VALUE`: computed in an `Int` it wraps to a large
        // negative number. The branch it used to take was still the correct one, though — a negative
        // exponent satisfies `exponent <= SCI_LOWER_EXPONENT` too — so the bug was the inverted sign in
        // the string, not a wrong format. `movePointLeft` takes an `Int` and cannot express 2147483648
        // at all, so that was a second defect on the same value, and it is why the exponent is carried
        // as a `Long` and never handed to an `Int` API.
        assertEquals("1E2147483648", format("1e2147483648"))
        val edge = BigDecimal("1e2147483648")
        assertEquals("2E2147483648", format(edge.multiply(BigDecimal("2"))))
        assertEquals("1.5E2147483648", format(edge.multiply(BigDecimal("1.5"))))
    }
}
