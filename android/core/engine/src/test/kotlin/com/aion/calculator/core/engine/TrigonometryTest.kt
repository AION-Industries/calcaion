package com.aion.calculator.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The poles of `tan`, `cot`, `sec` and `csc`, reached through the public entry point.
 *
 * A **pole** is an argument where the function has no value at all. Before the fix, `Math.cos(π/2)`
 * returned `6.12E-17` and the engine believed it: `tan(90)` displayed `16,331,239,353,195,400`, a
 * grouped integer with an exponent low enough that nothing flagged it. `FunctionRegistryTest` pins the
 * non-singular points, so nothing here duplicates it — this is the other half of the same contract.
 *
 * Every assertion goes through [Engine.evaluate] rather than the registry, because the registry is
 * where the guard lives and the facade is where the user is: a guard that works and is not reached
 * from a typed expression is still a defect.
 */
class TrigonometryTest {

    private fun engine(radians: Boolean = false): Engine =
        Engine().apply { if (radians) context.angleMode = AngleMode.RADIANS }

    private fun errorOf(source: String, radians: Boolean = false): ExpressionError? =
        engine(radians).evaluate(source).errorOrNull()

    private fun displayOf(source: String, radians: Boolean = false): String? =
        (engine(radians).evaluate(source).getOrNull() as? Value.Scalar)?.value?.let { NumberFormatter.format(it) }

    private val ODD_NINETY = "an argument that is an odd multiple of 90 degrees"
    private val EVERY_TURN = "an argument that is a multiple of 180 degrees"

    @Test
    fun `a pole in degrees is a domain error rather than a rounded up infinity`() {
        // Both ends of each function's lattice, plus the negative half, so a test that only knew about
        // `tan(90)` would not pass. `tan(90)` and `sec(90)` each used to display
        // 16,331,239,353,195,400; `csc(180)` used to display 8,165,619,676,597,690.
        for (expression in listOf(
            "tan(90)", "tan(270)", "tan(-90)", "tan(450)",
            "sec(90)", "sec(270)", "sec(-90)",
            "cot(0)", "cot(180)", "cot(-180)", "cot(360)",
            "csc(0)", "csc(180)", "csc(-180)",
        )) {
            val name = expression.substringBefore('(')
            val reason = if (name == "tan" || name == "sec") ODD_NINETY else EVERY_TURN
            assertEquals("expression: $expression", ExpressionError.Domain(name, reason), errorOf(expression))
        }
    }

    @Test
    fun `an even multiple of ninety is not a pole of tan or sec`() {
        // The half of the lattice that is *not* a pole, and the mistake the first cut at this made:
        // "a multiple of 90" is true of 0 and 180, where `sec(0)` is 1 and `tan(180)` is 0. The pole is
        // the odd multiple. `FunctionRegistryTest` pins `sec(0)` and `csc(90)`, and this row is here so
        // the same distinction is pinned from the *other* side, on the values that most look like poles.
        for (expression in listOf("tan(0)", "tan(180)", "sec(0)", "sec(180)", "cot(90)", "csc(90)")) {
            val result = engine().evaluate(expression)
            assertNotNull("expression: $expression, error: ${result.errorOrNull()}", result.getOrNull())
        }
    }

    @Test
    fun `a pole is an error and not a non finite result`() {
        // `cot(0)` and `csc(0)` already failed before the fix, but as `NotFinite` — 1/0 is an infinity
        // and `toDecimal` refuses one. The *reason* was wrong: the function is undefined there, which
        // is what `Domain` says. Pinned separately because it is the one pole that was already red, and
        // a reader checking the other thirteen needs to know that one changed.
        for (expression in listOf("cot(0)", "csc(0)")) {
            val error = errorOf(expression)
            assertTrue("expression: $expression, error: $error", error is ExpressionError.Domain)
        }
    }

    @Test
    fun `an argument a tenth of a degree from a pole is still answered`() {
        // The reason the degrees test is arithmetic and not a tolerance. A threshold loose enough to
        // catch `tan(90)` — anything under half a degree would do — would refuse all eight of these,
        // and each of them is a large, well-defined, perfectly ordinary answer. Both sides of each
        // pole are here, because a one-sided test would accept a bound placed on the wrong side of it.
        //
        // **No display string is pinned for these, deliberately.** At a tenth of a degree from a pole
        // the value is 1/0.1 ≈ 10 times the argument's own rounding error, so the fifteenth displayed
        // digit is the JDK's conditioning rather than the mathematics: `tan(89.9)` comes out as
        // 572.9572133543032 where the true value is 572.9572133542877. Pinning that would freeze a
        // floating-point detail of one JDK in a table whose other rows are a display contract.
        for (expression in listOf(
            "tan(89.9)", "tan(90.1)", "cot(0.1)", "cot(179.9)", "sec(89.9)", "sec(90.1)",
            "csc(0.1)", "csc(179.9)",
        )) {
            val result = engine().evaluate(expression)
            assertNotNull("expression: $expression, error: ${result.errorOrNull()}", result.getOrNull())
        }
    }

    @Test
    fun `a pole in radians is found and says so in the unit that was typed`() {
        // The radians path is a tolerance, because a pole there is an odd multiple of π/2 and π is not
        // a number this engine can write down. Its own reason string therefore cannot name an exact
        // figure, and says that instead — one message per unit, rather than a degrees string that
        // would be false for an argument measured in radians.
        for (expression in listOf("tan(π/2)", "sec(π/2)", "cot(π)", "csc(π)")) {
            val name = expression.substringBefore('(')
            assertEquals(
                "expression: $expression",
                ExpressionError.Domain(name, "an argument within 1e-9 radians of a pole"),
                errorOf(expression, radians = true),
            )
        }
    }

    @Test
    fun `a multiple of pi is a pole for cot and csc and not for tan or sec`() {
        // The half of the reduction the previous test cannot see: at a whole turn `cot` and `csc` are
        // undefined and `tan` and `sec` are exactly zero. A tolerance that treated "close to a
        // multiple of π" as "at a pole" would refuse all four, and `tan(π)` is 0.
        for (expression in listOf("tan(π)", "sec(π)")) {
            val result = engine(radians = true).evaluate(expression)
            assertNotNull("expression: $expression, error: ${result.errorOrNull()}", result.getOrNull())
        }
        // tan(1) is 1.5574077246549022305... in radians, which is 1.5574077246549 at the engine's
        // fifteen significant digits. The degrees path is not applied at all in this mode, so this is
        // also the assertion that the mode is read when the body runs.
        assertEquals("1.5574077246549", displayOf("tan(1)", radians = true))
    }

    @Test
    fun `the same expression is an ordinary number in degrees and a pole in radians`() {
        // `π/2` as a *degrees* argument is 1.57 degrees, nothing like a pole, and `tan` of it is
        // 0.0274. One expression, two modes, two different correct answers, which is the whole reason
        // the refusal is decided per mode rather than once against a threshold both units would share.
        //
        // The expected string is derived, not read off the engine. The engine rounds `π/2` to
        // [ENGINE_CONTEXT]'s fifteen significant digits first, giving 1.57079632679490, and
        // `toRadians` of that is 0.027415567780803833; the tangent of that exact angle, from the
        // Maclaurin series rather than from `Math.tan`, is 0.0274224384820978276864927, and the
        // fifteen-digit display policy rounds it to the string below. The sixteenth digit is a 7, so
        // the rounding is nowhere near a boundary.
        assertEquals("0.0274224384820978", displayOf("tan(π/2)"))
        assertEquals(
            ExpressionError.Domain("tan", "an argument within 1e-9 radians of a pole"),
            errorOf("tan(π/2)", radians = true),
        )
    }

    @Test
    fun `a pole is found for the spellings that reach it through a scale`() {
        // Both of these are the same number reached two different ways, and both are cheap to get
        // wrong in a fix. `stripTrailingZeros` turns `90.000` into `9E+1` and `-0.000` into `0`, so a
        // test written only with `90` and `0` would not notice a check that reads the scale instead of
        // the value, which is the exact error this module has already fixed twice.
        assertEquals(ExpressionError.Domain("tan", ODD_NINETY), errorOf("tan(90.000)"))
        assertEquals(ExpressionError.Domain("cot", EVERY_TURN), errorOf("cot(-0.000)"))
    }

    @Test
    fun `a pole approached too closely to see is answered rather than refused`() {
        // The last of the three guards in `isPoleInDegrees`, and the one a `Double` would get wrong.
        // `90.0000000000000000000001` is twenty-three decimal places past ninety and is therefore *not*
        // a multiple of it, but it widens to exactly `90.0`, so anything testing the widened double, or
        // a threshold on the cosine, would call this a pole and refuse an argument that is defined.
        // What the engine then answers is a large number with only double conditioning behind it, and
        // that is not pinned: the claim here is the narrower and more important one, that the pole
        // test did not fire. A domain error would mean the exactness had been given up.
        val result = engine().evaluate("tan(90.0000000000000000000001)")
        assertNotNull(
            "a pole test that reads the widened double would have refused this: ${result.errorOrNull()}",
            result.getOrNull(),
        )
    }

    /**
     * The width bound is consulted before the argument is touched, for **all four** pole families.
     *
     * `cot` and `csc` carry an offset of zero, so nothing is subtracted from their argument and the
     * bound could be moved anywhere in the function without them noticing. `tan` and `sec` shift by
     * ninety degrees, and **that subtraction builds a value as wide as the argument** before the bound
     * is read: on `1e-64000000` — *one* significant digit, a scale of sixty-four million — the
     * subtraction alone measured 36 seconds here, against a bound of a thousand. The guard was one
     * line out of position, sitting directly above the line it was written to stop.
     *
     * Both directions of the decimal point are here because the cost is in both: a large positive
     * scale writes the digits out, and a large negative one writes them out again to realign. A
     * guard placed after the subtraction is unbounded on the first and the second alike.
     *
     * **What is asserted is that the answer is not a pole**, because refusing to ask is all the bound
     * does here — everything downstream of it is `toDecimal`'s business, not this function's. Two of
     * the eight are pinned exactly because they are the two that are well defined: the tangent and
     * the secant of a vanishing angle are 0 and 1. The other six answer `NotFinite`, honestly —
     * `cot` and `csc` are reciprocals and genuinely diverge at zero, and at an infinite argument
     * `Math` returns NaN for all four.
     */
    @Test(timeout = 10000)
    fun `an argument too wide to examine is answered rather than materialised`() {
        for (expression in listOf(
            "tan(1e-64000000)", "sec(1e-64000000)", "cot(1e-64000000)", "csc(1e-64000000)",
            "tan(1e64000000)", "sec(1e64000000)", "cot(1e64000000)", "csc(1e64000000)",
        )) {
            val error = errorOf(expression)
            assertTrue(
                "expression: $expression refused itself as a pole: $error",
                error == null || error is ExpressionError.NotFinite,
            )
        }
        assertEquals("0", displayOf("tan(1e-64000000)"))
        assertEquals("1", displayOf("sec(1e-64000000)"))

        // The other half of the bound, which a fix that simply refused everything wide would also
        // pass. `1.2345e200` is a large magnitude and a *narrow* one — five significant digits, a
        // scale of 196, so `max(precision, |scale|)` is 196 and it is well inside the bound. It is
        // examined like any other argument. The contrast is the whole point of measuring width that
        // way rather than counting digits: `1e1000000` is the same *one* significant digit and is
        // refused, because its scale is a million. A value here that is refused as a pole would mean
        // the bound had been set on digits, and it would be wrong in the direction that hides a
        // perfectly ordinary answer behind an error about a singularity that is not there.
        for (name in listOf("tan", "cot", "sec", "csc")) {
            val error = errorOf("$name(1.2345e200)")
            assertTrue(
                "expression: $name(1.2345e200) refused itself as a pole: $error",
                error == null || error is ExpressionError.NotFinite,
            )
        }
        // And the tangent of a finite argument is a finite number, so this one is pinned as a value
        // rather than as a mere absence of an error: the narrow side answers, it does not survive.
        assertNull("a finite tangent cannot fail", errorOf("tan(1.2345e200)"))
    }

    /**
     * The exact edge of [DecimalMath.MAX_ARGUMENT_WIDTH], and the reason the guard above is proved
     * correct by an argument rather than only by an argument's *absence*.
     *
     * Moving a check earlier is only safe if it cannot change any answer it would have reached. Here
     * the two candidates are `9` followed by 999 zeros and the same digit followed by 1000, and both
     * are **exactly divisible by 180** — `9 × 10^n = 3² × 2ⁿ × 5ⁿ` and `180 = 3² × 2² × 5` — so
     * both are genuinely at a pole of `cot` and `csc` and the *only* thing that separates them is the
     * bound. The first is a thousand digits wide, which is the bound, and must be examined and found.
     * The second is a thousand and one, and must not be. Before the guard was moved the same pair
     * gave the same two answers from one line lower down, so this pins continuity across the move as
     * well as the bound itself.
     *
     * `cot` and not `tan`, and that is not an arbitrary choice. The offset of `tan` and `sec` is
     * ninety, so a multiple of a hundred and eighty is an *even* multiple of ninety and is not their
     * pole at all — a bound test on them would answer "not a pole" whether the bound fired or not,
     * and would prove nothing. `cot`'s offset is zero, so the bound is the only thing standing between
     * these two numbers and the answer, which is what makes the pair a test.
     */
    @Test
    fun `the width bound is exact at its last accepted width`() {
        val atBound = "9" + "0".repeat(999)
        val overBound = "9" + "0".repeat(1000)
        assertEquals(
            ExpressionError.Domain("cot", EVERY_TURN),
            errorOf("cot($atBound)"),
        )
        // Not `null`, and that is worth saying rather than leaving to be discovered. The answer is
        // `NotFinite`: the argument widens to a perfectly finite `9E1000`, but `Math.tan` of an angle
        // that size has no significant digits left and returns zero, so the reciprocal diverges.
        // **The assertion is the shape of the error and not its value**, because what is under test is
        // that the bound declined to ask — a bound that did not fire would answer `Domain` here, since
        // `9 × 10^1000` is exactly divisible by 180. What `Math` then does with the argument is its
        // own business, and pinning it would freeze a floating-point detail of one JDK.
        val beyond = errorOf("cot($overBound)")
        assertTrue("a pole one digit past the bound was asked about: $beyond", beyond !is ExpressionError.Domain)
    }
}
