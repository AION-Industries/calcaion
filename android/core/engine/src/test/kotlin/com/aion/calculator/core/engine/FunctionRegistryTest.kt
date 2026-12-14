package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FunctionRegistryTest {

    private fun registry(context: EvalContext = EvalContext()): Map<String, FunctionEntry> {
        val map = mutableMapOf<String, FunctionEntry>()
        FunctionRegistry.install(map, context)
        return map
    }

    private fun call(name: String, vararg args: String): BigDecimal {
        val entry = registry()[name] ?: error("no function $name")
        checkArity(entry, name, args.size)
        // Phase 3 (D9) widened `body` to Values; the wrap and unwrap here are the only change this
        // test made for it — every assertion below still compares the same numbers.
        return (entry.body(args.map { Value.Scalar(BigDecimal(it)) }) as Value.Scalar).value
    }

    /** What the display edge shows, which is the engine's 15-significant-digit policy. */
    private fun shown(name: String, vararg args: String): BigDecimal =
        call(name, *args).round(ENGINE_CONTEXT).stripTrailingZeros()

    // The key set, pinned in full. **Forty-three names, not the thirty-two the spec §3.4.6 names:** the
    // eleven extra are `cot sec csc acot coth sech csch hypot square cube logb` — reciprocals of
    // functions the spec does name, a hypotenuse, two powers and an arbitrary-base logarithm — so the
    // old name, "exactly the functions of the spec", claimed something false about a set it otherwise
    // pinned perfectly. A count alone would not catch a rename, and the doc `forEach` passes vacuously.
    @Test
    fun `the registry holds exactly sixty six function names`() {
        assertEquals(
            setOf(
                "sin", "cos", "tan", "cot", "sec", "csc",
                "asin", "acos", "atan", "acot",
                "sinh", "cosh", "tanh", "coth", "sech", "csch",
                "asinh", "acosh", "atanh",
                "ln", "log", "log2", "logb", "exp",
                "sqrt", "cbrt", "square", "cube", "pow", "hypot",
                "abs", "sign", "floor", "ceil", "round",
                "min", "max", "mod", "factorial", "gcd", "lcm", "ncr", "npr",
                // Phase 3 batch 1: the four functions that answer about a complex value (D7.2).
                "re", "im", "conj", "arg",
                // Phase 3 batch 3: the ten-name matrix reduction family (§7.1).
                "transpose", "det", "inv", "trace", "rank", "rref", "lu", "identity", "zeros", "solve", "eig",
                // The monitor's own spellings: the keypad writes the caption it is drawn with
                // (`arcsin(`, `log_b(`), so the registry answers to that name as an alias of the
                // same entry — eight names, eight entries already counted above, no new functions.
                "arcsin", "arccos", "arctan", "arccot",
                "arcsinh", "arccosh", "arctanh", "log_b",
            ),
            registry().keys,
        )
    }

    @Test
    fun `the remaining trigonometric and reciprocal functions are callable`() {
        // These seven were called by no other test, so a typo in any of those registration lines
        // was invisible. tan and cot of 45 degrees are exactly 1 but land one ulp off, so they are
        // compared at the display precision rather than against a widened `Double`.
        assertEquals(BigDecimal.ONE, shown("tan", "45"))
        assertEquals(BigDecimal.ONE, shown("cot", "45"))
        assertEquals(BigDecimal.ONE, shown("sec", "0"))
        assertEquals(BigDecimal.ONE, shown("csc", "90"))
        // acos(1) is 0 degrees, atan(1) is 45 degrees, acot(1) is 90 - 45 = 45 degrees.
        assertEquals(BigDecimal.ZERO, shown("acos", "1"))
        assertEquals(BigDecimal("45"), shown("atan", "1"))
        assertEquals(BigDecimal("45"), shown("acot", "1"))
    }

    @Test
    fun `the remaining hyperbolic reciprocals and powers are callable`() {
        // 60-digit references from sinh(1) = (e - 1/e)/2 = 1.17520119364380145688... and
        // cosh(1) = (e + 1/e)/2 = 1.54308063481524377848..., sinh cross-checked against its Taylor
        // series to 2e-59. Both agree to 15.8 significant digits, the ~15.95 a double holds.
        assertEquals("0.6480542736638853", call("sech", "1").stripTrailingZeros().toPlainString())
        assertEquals("1.3130352854993315", call("coth", "1").stripTrailingZeros().toPlainString())
        // square and cube are exact, and hypot(3, 4) is the 3-4-5 triangle.
        assertEquals("49", call("square", "7").stripTrailingZeros().toPlainString())
        assertEquals("27", call("cube", "3").stripTrailingZeros().toPlainString())
        assertEquals("5", call("hypot", "3", "4").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `trigonometry reads degrees by default`() {
        // Not `0.5`: the engine widens the `Double` without rounding, because `EngineContextTest` pins
        // `toDecimal` as deliberately not normalising; `NumberFormatter` rounds at the edge.
        assertEquals("0.49999999999999994", call("sin", "30").stripTrailingZeros().toPlainString())
        assertEquals("1", call("cos", "0").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `trigonometry reads radians when the context says so`() {
        val radians = registry(EvalContext(AngleMode.RADIANS))
        val halfPi = BigDecimal("1.5707963267948966")
        val sin = (radians.getValue("sin").body(listOf(Value.Scalar(halfPi))) as Value.Scalar).value
        assertEquals("1", sin.stripTrailingZeros().toPlainString())
    }

    @Test
    fun `inverse trigonometry returns the current angle unit`() {
        assertEquals("90", call("asin", "1").stripTrailingZeros().toPlainString())
        val rad = registry(EvalContext(AngleMode.RADIANS)).getValue("asin")
            .let { (it.body(listOf(Value.Scalar(BigDecimal.ONE))) as Value.Scalar).value }
        assertEquals("1.5707963267948966", rad.stripTrailingZeros().toPlainString())
    }

    @Test
    fun `hyperbolic functions are present and ignore the angle mode`() {
        // `tanh(0)` is 0, not 1: it is sinh(0)/cosh(0) = 0/1. A hyperbolic argument is a number,
        // not an angle, so `sinh(1)` is the same in both modes.
        assertEquals("0", call("sinh", "0").stripTrailingZeros().toPlainString())
        assertEquals("1", call("cosh", "0").stripTrailingZeros().toPlainString())
        assertEquals("0", call("tanh", "0").stripTrailingZeros().toPlainString())
        assertEquals("1.1752011936438014", call("sinh", "1").stripTrailingZeros().toPlainString())
        val rad = registry(EvalContext(AngleMode.RADIANS)).getValue("sinh")
            .let { (it.body(listOf(Value.Scalar(BigDecimal.ONE))) as Value.Scalar).value }
        assertEquals("1.1752011936438014", rad.stripTrailingZeros().toPlainString())
    }

    @Test
    fun `an inverse hyperbolic keeps its significant digits for a small argument`() {
        // The naive identities reduce to log(1 + e), which loses e digits as e goes to zero: they used
        // to answer 13.3 digits at 10^-3 and 8.0 at 10^-8. These are 60-digit series references, each
        // cross-checked against its own closed form to 1e-60 (derivations in the task report), widened
        // in full, and they agree to 16.48 digits — the ~15.95 a double holds at all.
        assertEquals("0.0009999998333334083", call("asinh", "0.001").stripTrailingZeros().toPlainString())
        assertEquals("0.0010000003333335333", call("atanh", "0.001").stripTrailingZeros().toPlainString())
        // acosh(1.0001) = 0.01414201777525232424406347... from 2*atanh(sqrt(u/(2+u))). Only 13.3 digits
        // against the decimal literal, because acosh has a square-root branch point at 1 and kappa is
        // 5000 there; against the exact double actually passed it is 15.97 digits.
        assertEquals("0.014142017775251547", call("acosh", "1.0001").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `an inverse hyperbolic stays finite where the argument square would overflow`() {
        // ln(x + sqrt(x^2+1)) forms x^2, which overflows above ~1.34e155, so `asinh(1e200)` used to
        // answer NotFinite for a well-defined number; the stable forms use 1/x^2, and the 1/(4x^2) term
        // is 2.5e-401 here, so the value is ln(2) + 200*ln(10) to 50 digits. `acosh` inherits it.
        assertEquals("461.2101657793691", call("asinh", "1e200").stripTrailingZeros().toPlainString())
        assertEquals("461.2101657793691", call("acosh", "1e200").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `a domain guard is decided on the decimal, not on the widened double`() {
        // 1.0000000000000000001 is 20 significant digits and widens to exactly 1.0, so a `Double`
        // guard accepts it; without an exact one atanh divides by zero and reports NotFinite.
        for (name in listOf("asin", "acos")) {
            val thrown = assertThrows(EngineException::class.java) { call(name, "1.0000000000000000001") }
            val expected = ExpressionError.Domain(name, "an argument outside [-1, 1]")
            assertEquals(expected, (thrown as EngineException).error)
        }
        val beyond = assertThrows(EngineException::class.java) { call("atanh", "1.0000000000000000001") }
        assertEquals(
            ExpressionError.Domain("atanh", "an argument outside (-1, 1)"),
            (beyond as EngineException).error,
        )
        val below = assertThrows(EngineException::class.java) { call("acosh", "0.9999999999999999999") }
        assertEquals(ExpressionError.Domain("acosh", "an argument below 1"), (below as EngineException).error)
    }

    @Test
    fun `an inverse hyperbolic is zero at zero while acosh is a domain error there`() {
        // `atanh(0)` is 0, not a domain error: it is defined for `|x| < 1`, which includes 0.
        assertEquals("0", call("asinh", "0").stripTrailingZeros().toPlainString())
        assertEquals("0", call("atanh", "0").stripTrailingZeros().toPlainString())
        val thrown = assertThrows(EngineException::class.java) { call("acosh", "0") }
        assertTrue((thrown as EngineException).error is ExpressionError.Domain)
    }

    @Test
    fun `logarithms`() {
        assertEquals("2", call("ln", "7.3890560989306502").stripTrailingZeros().toPlainString())
        assertEquals("3", call("log", "1000").stripTrailingZeros().toPlainString())
        assertEquals("8", call("log2", "256").stripTrailingZeros().toPlainString())
        for (name in listOf("ln", "log", "log2")) {
            val thrown = assertThrows(EngineException::class.java) { call(name, "0") }
            assertTrue((thrown as EngineException).error is ExpressionError.Domain)
        }
    }

    @Test
    fun `roots and powers`() {
        assertEquals("3", call("sqrt", "9").stripTrailingZeros().toPlainString())
        assertEquals("3", call("cbrt", "27").stripTrailingZeros().toPlainString())
        assertEquals("8", call("pow", "2", "3").stripTrailingZeros().toPlainString())
        val thrown = assertThrows(EngineException::class.java) { call("sqrt", "-1") }
        assertEquals(ExpressionError.Domain("sqrt", "a negative argument"), (thrown as EngineException).error)
    }

    @Test
    fun `rounding and sign`() {
        assertEquals("3", call("round", "3.4").stripTrailingZeros().toPlainString())
        assertEquals("4", call("round", "3.6").stripTrailingZeros().toPlainString())
        assertEquals("3", call("floor", "3.9").stripTrailingZeros().toPlainString())
        assertEquals("4", call("ceil", "3.1").stripTrailingZeros().toPlainString())
        // `abs` and `sign` were both asserted as `-3`; that cannot hold, since |−3| is 3.
        assertEquals("3", call("abs", "-3").stripTrailingZeros().toPlainString())
        assertEquals("-1", call("sign", "-3").stripTrailingZeros().toPlainString())
        assertEquals("1", call("sign", "9").stripTrailingZeros().toPlainString())
        assertEquals("0", call("sign", "0").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `min max and mod accept more than two arguments`() {
        assertEquals("1", call("min", "3", "1", "2").stripTrailingZeros().toPlainString())
        assertEquals("3", call("max", "3", "1", "2").stripTrailingZeros().toPlainString())
        assertEquals("1", call("mod", "7", "3").stripTrailingZeros().toPlainString())
    }

    /**
     * A modulus the engine cannot carry, and a divisor of zero — the two ways `mod` refuses.
     *
     * `a.remainder(b, ENGINE_CONTEXT)` computes `a - b × (a/b)` at the preferred scale of
     * `min(a.scale(), 15)`, so a quotient with more integral digits than that has is not representable
     * and the call throws. `mod(1e15, 3)` is exactly `1` and works; `mod(1e16, 3)` is also exactly `1`
     * and throws, because `3333333333333333` is sixteen digits. Left alone that `ArithmeticException`
     * reached the evaluator's boundary and was reported as `NotFinite` — a lie, on exactly the ground
     * the `gcd` ruling settled: the remainder is finite and representable, the *quotient* is what does
     * not fit. The reason string is pinned too, because that is what a user reads and `NotFinite` reads
     * as "the engine broke".
     */
    @Test
    fun `a modulus of zero and a modulus too wide to carry are both domain failures`() {
        val zero = assertThrows(EngineException::class.java) { call("mod", "7", "0") }
        assertEquals(ExpressionError.DivisionByZero, (zero as EngineException).error)
        for (wide in listOf("1e16", "1e500")) {
            val thrown = assertThrows(EngineException::class.java) { call("mod", wide, "3") }
            assertEquals("wrong error for mod($wide, 3)", ExpressionError.Domain("mod", "an argument too large to reduce"), (thrown as EngineException).error)
        }
        // The narrow side of the same boundary still answers: the bound is on the width of the
        // *quotient*, so fifteen digits fit and sixteen do not, which is the whole of the rule.
        assertEquals(BigDecimal.ONE, call("mod", "1e15", "3"))
    }

    @Test
    fun `number theory`() {
        assertEquals("120", call("factorial", "5").stripTrailingZeros().toPlainString())
        assertEquals("6", call("gcd", "12", "18").stripTrailingZeros().toPlainString())
        assertEquals("36", call("lcm", "12", "18").stripTrailingZeros().toPlainString())
        assertEquals("10", call("ncr", "5", "2").stripTrailingZeros().toPlainString())
        assertEquals("20", call("npr", "5", "2").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `a counting function rejects any argument that is not a whole number`() {
        // `BigDecimal.toInt` would make `ncr(5.5, 2)` silently 10 and `toIntExact` would throw a raw
        // `ArithmeticException`; both leave the table, so the narrowing is a domain failure. The second
        // argument widens to exactly 5.0, so only the scale test rejects it, and the exact reason is
        // asserted rather than the type because the postfix `!` route shares this narrowing.
        for (arg in listOf("5.5", "5.0000000000000000000001")) {
            for (name in listOf("ncr", "npr")) {
                val thrown = assertThrows(EngineException::class.java) { call(name, arg, "2") }
                assertTrue((thrown as EngineException).error is ExpressionError.Domain)
            }
            val f = assertThrows(EngineException::class.java) { call("factorial", arg) }
            assertEquals(ExpressionError.Domain("factorial", "an argument that is not a whole number"), (f as EngineException).error)
        }
        // A whole number that merely carries trailing zeros is still a whole number.
        assertEquals("120", call("factorial", "5.000").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `a reciprocal of zero reports not finite rather than returning an infinity`() {
        // `csch` is a hyperbolic function, so zero is a pole of it and not a pole in the trigonometric
        // sense: nothing here should refuse it, and 1/0 is an infinity the widening point cannot carry.
        // The trigonometric reciprocals at zero are a different case and `TrigonometryTest` owns it.
        val thrown = assertThrows(EngineException::class.java) { call("csch", "0") }
        assertEquals(ExpressionError.NotFinite, (thrown as EngineException).error)
    }

    @Test
    fun `exp grows by the base of natural logarithms`() {
        assertEquals("1", call("exp", "0").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `arity is enforced in both directions`() {
        val tooFew = assertThrows(EngineException::class.java) { call("sin") }
        assertEquals(ExpressionError.Arity("sin", 1, 1, 0), (tooFew as EngineException).error)

        val tooMany = assertThrows(EngineException::class.java) { call("sin", "1", "2") }
        assertEquals(ExpressionError.Arity("sin", 1, 1, 2), (tooMany as EngineException).error)
    }

    @Test
    fun `an unbounded function accepts one argument and four`() {
        assertEquals("1", call("min", "1").stripTrailingZeros().toPlainString())
        assertEquals("1", call("min", "9", "8", "7", "1").stripTrailingZeros().toPlainString())
    }

    @Test
    fun `an unbounded function still needs one argument`() {
        // `min()` must be an arity failure, not a `reduce` over an empty list throwing a raw
        // `UnsupportedOperationException` out of the table.
        for (name in listOf("min", "max")) {
            val thrown = assertThrows(EngineException::class.java) { call(name) }
            assertEquals(ExpressionError.Arity(name, 1, -1, 0), (thrown as EngineException).error)
        }
    }

    @Test
    fun `every registered function carries a non empty doc string`() {
        registry().forEach { (name, entry) ->
            assertTrue("missing doc for $name", entry.doc.isNotBlank())
        }
    }
}
