package com.aion.calculator

import com.aion.calculator.core.sqrtFloor
import com.aion.calculator.core.sqrtRounded
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The API-26-safe roots in `core/ExactSqrt.kt`, pinned against the platform members they replace.
 *
 * **The oracle is the host JDK's own `BigInteger.sqrt()` / `BigDecimal.sqrt(MathContext)`** —
 * legitimate here, in test code that never ships, because the question is purely "does the
 * replacement compute the same digits", and the platform member is the definition of those digits.
 * What this file cannot and does not claim is that it runs on an API 26 device; that is
 * `ApiCompatWiringTest`'s needle, which keeps the shipped code off the API-33 members entirely.
 * The consumers (`DiscreteCoreTest`'s discrete logs, `StatisticsCoreTest`'s standard deviations,
 * `ProbabilityCoreTest`'s expectations) pin the same values end to end through the UI cores.
 */
class ExactSqrtTest {

    private val engineContext = MathContext(15, RoundingMode.HALF_UP)

    @Test
    fun `sqrtFloor matches the platform integer root, squares included`() {
        val cases = listOf(
            BigInteger.ZERO,
            BigInteger.ONE,
            BigInteger.valueOf(2),
            BigInteger.valueOf(3),
            BigInteger.valueOf(4),
            BigInteger.valueOf(99),
            BigInteger.valueOf(100),
            BigInteger.valueOf(101),
            BigInteger("123456789012345678901234567890"),
            BigInteger.TEN.pow(50),
            BigInteger.TEN.pow(50).add(BigInteger.ONE),
            BigInteger.TEN.pow(50).subtract(BigInteger.ONE),
        )
        for (n in cases) {
            assertEquals("floor sqrt of $n", n.sqrt(), n.sqrtFloor())
        }
    }

    @Test
    fun `sqrtFloor squares back to at most the input and the next integer over`() {
        // The defining property, checked directly on values with no platform oracle needed:
        // r^2 <= n < (r+1)^2 — the shape the baby-step step adjustment relies on.
        for (n in listOf(BigInteger.valueOf(2), BigInteger.valueOf(8), BigInteger.valueOf(10).pow(31))) {
            val r = n.sqrtFloor()
            assertEquals("r^2 <= n for $n", true, r.multiply(r) <= n)
            val next = r.add(BigInteger.ONE)
            assertEquals("(r+1)^2 > n for $n", true, next.multiply(next) > n)
        }
    }

    @Test
    fun `sqrtRounded matches the platform root at ENGINE_CONTEXT precision`() {
        val cases = listOf(
            "0", "1", "2", "3", "4", "2.25", "0.0001",
            "123456789.987654321",
            "1E+200", "1E-200", "9.99999999999999E+999", "5E-999",
            "0.555555555555555555555555",
        )
        for (text in cases) {
            val x = BigDecimal(text)
            val expected = x.sqrt(engineContext)
            val actual = x.sqrtRounded(engineContext)
            assertEquals(
                "sqrt($text) at 15 digits",
                0,
                expected.compareTo(actual),
            )
        }
    }

    @Test
    fun `sqrtRounded honours the caller's context, not ENGINE_CONTEXT's`() {
        val context = MathContext(6, RoundingMode.HALF_UP)
        val x = BigDecimal("2")
        assertEquals(0, x.sqrt(context).compareTo(x.sqrtRounded(context)))
        assertEquals(6, x.sqrtRounded(context).precision())
    }
}
