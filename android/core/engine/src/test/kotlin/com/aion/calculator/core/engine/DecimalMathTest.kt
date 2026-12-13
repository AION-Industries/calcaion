package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DecimalMathTest {

    private fun bd(text: String) = BigDecimal(text)

    @Test
    fun `power of a positive integer exponent is exact`() {
        assertEquals(bd("8"), DecimalMath.pow(bd("2"), bd("3")))
        assertEquals(bd("1024"), DecimalMath.pow(bd("2"), bd("10")))
        assertEquals(bd("1"), DecimalMath.pow(bd("7"), bd("0")))
    }

    @Test
    fun `negative integer exponent is the reciprocal`() {
        assertEquals(bd("0.125"), DecimalMath.pow(bd("2"), bd("-3")))
    }

    @Test
    fun `fractional exponent uses double maths`() {
        assertEquals(bd("2"), DecimalMath.pow(bd("4"), bd("0.5")))
    }

    @Test
    fun `a negative base with a fractional exponent is a domain error`() {
        val thrown = assertThrows(EngineException::class.java) { DecimalMath.pow(bd("-4"), bd("0.5")) }
        assertEquals(ExpressionError.Domain("pow", "a negative base with a fractional exponent"), (thrown as EngineException).error)
    }

    @Test
    fun `a zero base to a negative power is a division by zero`() {
        val thrown = assertThrows(EngineException::class.java) { DecimalMath.pow(bd("0"), bd("-3")) }
        assertEquals(ExpressionError.DivisionByZero, (thrown as EngineException).error)
    }

    @Test
    fun `a zero base to a positive power is still zero`() {
        assertEquals(bd("0"), DecimalMath.pow(bd("0"), bd("3")))
    }

    @Test(timeout = 5000)
    fun `an exponent of astronomical size is not expanded to choose the branch`() {
        // `BigDecimal("1e100000000")` holds the unscaled value 1 and the *scale* -100000000, so
        // `toBigIntegerExact` on it has to write a hundred million decimal digits before it can read
        // anything. The branch has to be chosen by comparison; the timeout is what turns a
        // regression here into a failed test instead of a hung suite.
        val thrown = assertThrows(EngineException::class.java) { DecimalMath.pow(bd("2"), bd("1e100000000")) }
        assertEquals(ExpressionError.NotFinite, (thrown as EngineException).error)
    }

    @Test
    fun `the exact power branch still stops exactly where bitLength did`() {
        // Both sides of the cut-off are pinned, because a cheaper branch test is free to move either.
        // Over `MAX_EXACT_EXPONENT` an exact power is reported as zero, and from 2^31 upwards the
        // exponent has always gone to `Math.pow` instead — which is where `2^2147483648` overflows to
        // an infinity and is reported as `NotFinite`.
        assertEquals(bd("0"), DecimalMath.pow(bd("2"), bd("100001")))
        assertEquals(bd("0"), DecimalMath.pow(bd("2"), bd("2147483647")))
        val atCeiling = assertThrows(EngineException::class.java) { DecimalMath.pow(bd("2"), bd("2147483648")) }
        assertEquals(ExpressionError.NotFinite, (atCeiling as EngineException).error)
    }

    @Test(timeout = 5000)
    fun `an operand too large to reduce is a domain error`() {
        // `toBigInteger` is what runs out of heap, so the size has to be measured before it is ever
        // called, not while calling it. The cheapest over-large input comes first on purpose: with no
        // guard it reduces in milliseconds, so this test fails on it quickly instead of taking the
        // suite down with whatever the wide ones behind it do to the heap.
        //
        // The list spans both directions of the decimal point on purpose. `1e-100000000` is a *one
        // digit* number, so a bound on the integer width alone waves it through — and it then builds
        // a hundred-million-digit divisor to answer 0, which measured about 80 seconds on this JDK.
        // The huge negative scale and the huge positive one are the same defect seen from opposite
        // ends.
        for (huge in listOf("1e5000", "1e-5000", "0.5e100000000", "1e100000000", "1e-100000000", "1e2147483648")) {
            for (function in listOf("gcd", "lcm")) {
                val thrown = assertThrows(EngineException::class.java) {
                    if (function == "gcd") DecimalMath.gcd(bd(huge), bd("2")) else DecimalMath.lcm(bd(huge), bd("2"))
                }
                val expected = ExpressionError.Domain(function, "an argument too large to reduce")
                assertEquals("wrong error for $function($huge, 2)", expected, (thrown as EngineException).error)
            }
        }
    }

    @Test
    fun `an operand at the limit still reduces`() {
        // Both sides of the bound, so a later tightening cannot be mistaken for a fix. A thousand
        // decimal places is the widest allowed and must still answer, in ordinary time.
        assertEquals(bd("1"), DecimalMath.gcd(bd("1e1000"), bd("3")))
        assertEquals(bd("3"), DecimalMath.gcd(bd("1e-1000"), bd("3")))
        val refused = assertThrows(EngineException::class.java) { DecimalMath.gcd(bd("1e1001"), bd("3")) }
        assertEquals(ExpressionError.Domain("gcd", "an argument too large to reduce"), (refused as EngineException).error)
    }

    @Test(timeout = 10000)
    fun `a permutation count is bounded by the same cap as a factorial`() {
        // `n!` is a factor of `nPr`, so the cap is inherited from [DecimalMath.factorial] rather than
        // invented, and both sides of it are pinned. The narrowest over-cap input comes first for the
        // same reason as above: with no cap it returns a 2570-digit number in milliseconds, so this
        // fails fast instead of hanging the suite on the two-billion-iteration input behind it.
        // The name in the expected error is the registry's, lower case, so it is the one a user sees.
        for (n in listOf(1001, 2000000000)) {
            val thrown = assertThrows(EngineException::class.java) { DecimalMath.nPr(n, n) }
            assertEquals(
                ExpressionError.Domain("npr", "a first argument above 1000"),
                (thrown as EngineException).error,
            )
        }
        // The cap is on `n` and not on the size of the answer, and `r` needs no bound of its own:
        // `requireCombinatorics` already holds it to `r <= n`, so it follows from `n`.
        assertEquals(bd("1"), DecimalMath.nPr(1000, 0))
        assertEquals(bd("1000"), DecimalMath.nPr(1000, 1))
    }

    @Test
    fun `factorial matches the definition and its edges`() {
        assertEquals(bd("1"), DecimalMath.factorial(0))
        assertEquals(bd("1"), DecimalMath.factorial(1))
        assertEquals(bd("120"), DecimalMath.factorial(5))
        assertEquals(bd("3628800"), DecimalMath.factorial(10))
    }

    @Test
    fun `factorial rejects a negative argument and an absurd one`() {
        for (bad in listOf(-1, 1001)) {
            val thrown = assertThrows(EngineException::class.java) { DecimalMath.factorial(bad) }
            assertTrue((thrown as EngineException).error is ExpressionError.Domain)
        }
    }

    @Test
    fun `gcd is non negative and handles zero`() {
        assertEquals(bd("6"), DecimalMath.gcd(bd("12"), bd("18")))
        assertEquals(bd("6"), DecimalMath.gcd(bd("-12"), bd("18")))
        assertEquals(bd("7"), DecimalMath.gcd(bd("0"), bd("7")))
    }

    @Test
    fun `lcm of two non zero values`() {
        assertEquals(bd("36"), DecimalMath.lcm(bd("12"), bd("18")))
    }

    @Test
    fun `lcm with a zero is zero`() {
        assertEquals(bd("0"), DecimalMath.lcm(bd("0"), bd("7")))
    }

    @Test
    fun `combinations and permutations`() {
        assertEquals(bd("10"), DecimalMath.nCr(5, 2))
        assertEquals(bd("20"), DecimalMath.nPr(5, 2))
        assertEquals(bd("1"), DecimalMath.nCr(5, 0))
    }

    @Test
    fun `combinations and permutations reject an impossible request`() {
        for (bad in listOf(-1 to 2, 5 to -1, 5 to 6)) {
            val thrown = assertThrows(EngineException::class.java) {
                DecimalMath.nCr(bad.first, bad.second)
            }
            assertTrue((thrown as EngineException).error is ExpressionError.Domain)
        }
    }
}
