package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * The settings-aware form of the formatter, and the one test that matters most: **that it agrees with
 * [NumberFormatter.format] at the default settings.**
 *
 * **The two forms are two bodies on purpose, and that is the whole reason this file exists.** The
 * obvious design is one body with two parameters and a default, which is less code and cannot
 * disagree with itself. **It would also make every assertion here a tautology** — "the default form
 * equals the settings form called with the defaults" would be asserting that a function equals itself
 * through a defaulted parameter, which is the same vacuous green [SavedStateHandleStubTest] exists to
 * warn about. So [NumberFormatter.format] keeps its body byte for byte and the settings-aware form is
 * written beside it; the agreement is then a *fact about two implementations* that a mutation can
 * break. **Mutating the new form's rounding mode from `HALF_UP` to `DOWN` turns the first test red**,
 * which is the measurement that makes this file worth its length.
 *
 * **The second reason the two are separate is that they can legitimately differ, and the default is
 * only one setting among two.** [NumberFormatter.format] is the engine's 15-significant-digit policy
 * with nothing said about it; the settings-aware form is that policy plus a user's two knobs, and a
 * user who asks for 5 digits or for no trimming at all must get something other than the default
 * string. **A single body with defaults could express that too — and would then have no way to be
 * *proved* right at the default.**
 */
class NumberFormatterSettingsTest {

    /**
     * Ruling 2's load-bearing assertion, and the reason the first two tests in this file are this one
     * and then the mutation that breaks it.
     *
     * **The spread is chosen to cross both notation boundaries rather than to be large**, and — because
     * the first version of it failed to do that — the three values at the bottom were added after
     * measuring what the mutation actually did. See the paragraph on them; they are the ones that make
     * this test worth having.
     *
     * The ordinary cases are `0` and `2.000` (trailing-zero stripping, where a rounding change shows up
     * first), `1234567.5` and `-1234.5` (grouping and the negative sign), `1/3` (a recurring decimal),
     * `1e20`/`1e21` and `1e-6`/`1e-7` (the four values straddling both thresholds), `-1.5e21` (the
     * negative mantissa this formatter already got wrong once), `9.9999999999999e20` and `9.9999999e-7`
     * (one below each threshold, so both sides are represented), `1e2147483648` (an exponent one past
     * `Int.MAX_VALUE`, which only survives a `Long` carried throughout) and `pi` (the one value the
     * engine carries with deliberately more digits than the policy publishes).
     *
     * **The last three are the ones that carry the weight, and each was added because a mutation got
     * past the spread without it.** Every other value above carries fifteen significant digits or fewer
     * by the time it reaches the formatter, so at the default precision the two forms agreed no matter
     * what the rounding mode was — measured: changing `HALF_UP` to `DOWN` left this test green with all
     * of them in place, which is exactly the corner the brief says a golden table exists to catch.
     *
     * - **`1.000000000000005`** is a value the user can type, and it carries *sixteen* digits with a
     *   sixteenth of `5`. `HALF_UP` gives `1.00000000000001`; `DOWN` gives `1`. **This is the value that
     *   makes a rounding-mode mutation red**, and its absence is why the first attempt at this test was
     *   a change detector with a green face.
     * - **`9.999999999999999e20`** rounds up at fifteen digits, so its exponent rises from 20 to 21 and
     *   it becomes scientific. **A form that classified before it rounded would call it plain**, which is
     *   the ordering this file's two threshold tests are about — at the default precision, and at the
     *   upper edge.
     * - **`9.999999999999999e-7`** rounds up the same way, from exponent -7 to -6, and comes *out* of
     *   scientific notation. **It is the only value that catches the ordering mutation at the lower
     *   edge**, because rounding can raise a magnitude but never lower one, so the boundary is only ever
     *   crossed in this direction there.
     *
     * **Derived from `java.math` rather than read off the implementation**: every expected string in
     * this file is what `BigDecimal.round`, `precision`, `scale` and `toPlainString` produce, which are
     * JDK semantics this project does not own.
     */
    @Test
    fun `the settings-aware form and the default form are one answer at the default settings`() {
        val third = BigDecimal.ONE.divide(BigDecimal(3), ENGINE_CONTEXT)

        val spread = listOf(
            "zero" to BigDecimal("0"),
            "trailing zeros stripped" to BigDecimal("2.000"),
            "a grouped integer part with a fraction" to BigDecimal("1234567.5"),
            "a negative grouped value" to BigDecimal("-1234.5"),
            "a fifteen digit recurring decimal" to third,
            "plain, one below the upper threshold" to BigDecimal("1e20"),
            "scientific, at the upper threshold" to BigDecimal("1e21"),
            "plain, one above the lower threshold" to BigDecimal("1e-6"),
            "scientific, at the lower threshold" to BigDecimal("1e-7"),
            "a negative two digit mantissa" to BigDecimal("-1.5e21"),
            "a plain value just under the upper threshold" to BigDecimal("9.9999999999999e20"),
            "a scientific value just under the lower threshold" to BigDecimal("9.9999999e-7"),
            "an exponent one past Int.MAX_VALUE" to BigDecimal("1e2147483648"),
            "pi, which the engine carries at thirty five places" to PI,
            "sixteen digits with a sixteenth of five" to BigDecimal("1.000000000000005"),
            "sixteen nines whose rounding crosses the upper threshold" to BigDecimal("9.999999999999999e20"),
            "sixteen nines whose rounding crosses the lower threshold" to BigDecimal("9.999999999999999e-7"),
        )

        for ((what, value) in spread) {
            assertEquals(
                "the two forms must be one answer at the default settings, for $what",
                NumberFormatter.format(value),
                NumberFormatter.format(value, DEFAULT_DISPLAY_DIGITS, false),
            )
        }

        // **The three discriminating values, with their strings written out, because the claim above is
        // load-bearing and prose is the weakest form a claim can take.** If any of these strings ever
        // changes, the spread stops discriminating and the mutation below stops being caught — which is
        // invisible until somebody runs the mutation, so it is asserted here instead.
        assertEquals("1.00000000000001", NumberFormatter.format(BigDecimal("1.000000000000005")))
        assertEquals("1E21", NumberFormatter.format(BigDecimal("9.999999999999999e20")))
        assertEquals("0.000001", NumberFormatter.format(BigDecimal("9.999999999999999e-7")))
    }

    /**
     * **What "precision" is numerically, and the answer is a count of significant digits rather than a
     * count of decimal places.**
     *
     * **A decimal-place count would be wrong in the direction that matters most.** `1/3` at 15 digits
     * is `0.333333333333333`, and trimming it to "two decimal places" would give `0.33` — but
     * trimming `1234567.5` to two decimal places is a no-op while trimming it to two significant
     * digits is `1,200,000`. **One number of places and one number of digits are different questions,
     * and the digits are the one the spec's policy table already asks for**: "Significant digits | 15,
     * trailing zeros stripped". A place count would also make the answer depend on how large the
     * number is, which is not a property of "precision" that anyone asking for it means.
     *
     * **The default is the engine's own limit and is derived from it rather than written as `15`.**
     * [NumberFormatter.MAX_DISPLAY_DIGITS] reads `ENGINE_CONTEXT.precision`, so "the most digits any
     * display setting may ask for" and "the most digits the arithmetic trusts" cannot drift apart.
     */
    @Test
    fun `precision is a count of significant digits, and its default is the engine's own limit`() {
        val third = BigDecimal.ONE.divide(BigDecimal(3), ENGINE_CONTEXT)

        assertEquals("0.333333333333333", NumberFormatter.format(third, DEFAULT_DISPLAY_DIGITS, false))
        assertEquals("0.3333333333", NumberFormatter.format(third, 10, false))
        assertEquals("0.3333", NumberFormatter.format(third, 4, false))
        assertEquals(
            "a big integer at four significant digits is 1,235,000, where four decimal places would be a no-op",
            "1,235,000",
            NumberFormatter.format(BigDecimal("1234567.5"), 4, false),
        )
        assertEquals(
            "and the ceiling is the arithmetic policy's own precision, not a number written here twice",
            ENGINE_CONTEXT.precision,
            NumberFormatter.MAX_DISPLAY_DIGITS,
        )
    }

    /**
     * **A digit count outside `1..MAX_DISPLAY_DIGITS` is refused rather than clamped.**
     *
     * **Clamping is the wrong answer in both directions.** Clamping `0` up to `1` hands back a string
     * for a setting nobody asked for, and clamping `40` down to 15 does the same to a user who chose
     * "exact, forty digits" — and it does it silently, which is a display that quietly disagrees with
     * a control the user is looking at. **A refusal arrives at the line that caused it**, which is the
     * same reason `CalculatorCore.evaluate` throws on a non-scalar rather than casting.
     *
     * **The upper bound is a claim about the engine and is the reason the test names both ends.** The
     * engine's transcendentals are computed in `Double` and widened, so a display asked for more digits
     * than `ENGINE_CONTEXT` trusts would be printing digits the arithmetic never computed. **`pi` is
     * the exception that makes the claim honest rather than absolute**, and the exact-mode test below
     * is what it is for.
     */
    @Test
    fun `a precision outside the engine's own range is refused rather than clamped`() {
        assertThrows(IllegalArgumentException::class.java) {
            NumberFormatter.format(BigDecimal("1"), 0, false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            NumberFormatter.format(BigDecimal("1"), NumberFormatter.MAX_DISPLAY_DIGITS + 1, false)
        }
        // **Both ends of the range itself are legal**, so the refusal above is a range and not a
        // "nothing is allowed" accident that would pass every one of the other tests in this file.
        assertEquals("1", NumberFormatter.format(BigDecimal("1"), 1, false))
        assertEquals(
            "3.14159265358979",
            NumberFormatter.format(PI, NumberFormatter.MAX_DISPLAY_DIGITS, false),
        )
    }

    /**
     * **The ordering the brief warned about, stated as a test: the rounding comes first and the
     * notation is chosen from the rounded value.**
     *
     * **`9.9999999999999e20` is plain at 15 digits and scientific at 5, and that is not a defect.**
     * At the engine's precision the value is `999,999,999,999,990,000,000`, which sits at decimal
     * exponent 19 and is therefore below [NumberFormatter.SCI_UPPER_EXPONENT]. **Round the same value
     * to five significant digits and it becomes `1E21`** — the leading digit rounds up, the exponent
     * rises from 19 to 21, and the formatter switches notation *because of the rounding it just did*.
     * A precision knob measured on the value's magnitude rather than on its rendered form would miss
     * this entirely, and it is why the tests below are named after the direction they cross rather
     * than after the digits.
     */
    @Test
    fun `coarser precision can push a plain value into scientific notation, because rounding comes first`() {
        val value = BigDecimal("9.9999999999999e20")

        assertEquals(
            "at the engine's precision the exponent is 19, which is plain",
            "999,999,999,999,990,000,000",
            NumberFormatter.format(value, DEFAULT_DISPLAY_DIGITS, false),
        )
        assertEquals(
            "five significant digits rounds the leading 9 up, the exponent becomes 21, and the notation follows",
            "1E21",
            NumberFormatter.format(value, 5, false),
        )
    }

    /**
     * **And the same ordering crosses the lower boundary the other way, which is the half that rules a
     * "one direction only" implementation out.**
     *
     * `9.9999999e-7` is scientific at the engine's precision — `9.9999999E-7`, decimal exponent -7 — and
     * **plain at five digits**: rounding to `0.00000` strips to `1E-6`, whose exponent is -6, which is
     * above [NumberFormatter.SCI_LOWER_EXPONENT] and therefore drawn as `0.000001`. **A settings
     * implementation that classified on the un-rounded value would keep the `E-7` here and disagree
     * with the default form for a reason no ordinary value would reveal.**
     */
    @Test
    fun `coarser precision can pull a scientific value out of scientific notation`() {
        val value = BigDecimal("9.9999999e-7")

        assertEquals("9.9999999E-7", NumberFormatter.format(value, DEFAULT_DISPLAY_DIGITS, false))
        assertEquals("0.000001", NumberFormatter.format(value, 5, false))
    }

    /**
     * **What "exact mode" is, and why it is not a fourth digit count.**
     *
     * **It is the absence of the trim: every digit the value carries is shown.** That is a genuinely
     * different question from "how many digits", which is why it is a separate setting rather than a
     * large value of the same one — and it is why the ceiling on [NumberFormatter.MAX_DISPLAY_DIGITS]
     * applies to *precision* and not to exact mode, which is the one thing that is allowed to exceed
     * the engine's stated accuracy.
     *
     * **`pi` is the value that earns its place**, because the engine registers it at thirty-five
     * decimal places *deliberately* (the constant's own KDoc defends the truncation) while the display
     * policy publishes fifteen. **At the default the screen shows `3.14159265358979`; in exact mode it
     * shows all thirty-five.** No other value in phase 1 makes the difference this large, and it is
     * the argument for shipping the setting in phase 1 rather than deferring it.
     */
    @Test
    fun `exact mode shows every digit the engine carried, and pi is where it is worth the most`() {
        assertEquals(
            "the default is fifteen of pi's thirty five places",
            "3.14159265358979",
            NumberFormatter.format(PI, DEFAULT_DISPLAY_DIGITS, false),
        )
        assertEquals(
            "and exact mode is the other thirty five",
            "3.14159265358979323846264338327950288",
            NumberFormatter.format(PI, DEFAULT_DISPLAY_DIGITS, true),
        )
    }

    /**
     * **The case that says exact mode is not a curiosity: a product the engine computes exactly and
     * the display policy rounds to nothing at all.**
     *
     * **`square` multiplies with no `MathContext` at all**, because a product of exact decimals is
     * exact — `EngineContext`'s own KDoc makes that exception. So `square(1.000000000000001)` is
     * `1.000000000000002000000000000001`, thirty-one digits, and **the display policy rounds it to
     * `1`.** That string is not *wrong* at fifteen significant digits — the sixteenth digit is the
     * first one that is not `0` — but it is a screen saying `1` about a value that is not `1`, and
     * exact mode is the only way a phase-1 user can see that it is there.
     *
     * **Written as a literal rather than a computed value on purpose.** The number is 31 digits of
     * pattern, and a reader should be able to check the pattern by eye rather than trust a
     * multiplication this file performs.
     */
    @Test
    fun `an exact product the display policy rounds away is what exact mode is for`() {
        val exact = BigDecimal("1.000000000000002000000000000001")

        assertEquals(
            "at fifteen digits the value is one",
            "1",
            NumberFormatter.format(exact, DEFAULT_DISPLAY_DIGITS, false),
        )
        assertEquals(
            "and exact mode shows the product the engine actually returned",
            "1.000000000000002000000000000001",
            NumberFormatter.format(exact, DEFAULT_DISPLAY_DIGITS, true),
        )
    }

    /**
     * **Exact mode overrides the digit count rather than composing with it, and the test says so by
     * pairing a count with exact mode that the count alone would never produce.**
     *
     * **This is the shape a future implementer gets wrong**: treating exact mode as a fourth digit
     * count, or applying the trim and *then* deciding not to show trailing zeros. Both are visible
     * here — at one significant digit and exact mode, the digit count has no effect whatsoever, and
     * `pi` still shows all thirty-five places rather than one significant digit's `3`.
     *
     * **Which means the two knobs are not independent, and the honest statement of the relationship is
     * in the KDoc rather than in the signature.** They are independent in *what the user can choose*
     * (4 digits, or no trimming at all) and exclusive in *what the formatter applies* (one of them,
     * never both).
     */
    @Test
    fun `exact mode overrides the precision setting rather than composing with it`() {
        assertEquals("3", NumberFormatter.format(PI, 1, false))
        assertEquals(
            "a digit count of one has no effect at all once exact mode is on",
            "3.14159265358979323846264338327950288",
            NumberFormatter.format(PI, 1, true),
        )
    }

    /**
     * **The one hazard the engine already fixed, re-asserted on the new form because a second body is
     * a second chance to get it wrong.**
     *
     * `1e2147483648` is a valid `BigDecimal` — unscaled `1`, scale `Int.MIN_VALUE` — and its decimal
     * exponent is 2147483648, which is **one past `Int.MAX_VALUE`**. Computed as `precision() - scale()`
     * in `Int` arithmetic it wraps; converted to `Long` first it does not. **The default form has
     * carried the exponent as a `Long` since it was found broken, and the settings-aware form has to
     * carry it the same way** — a form that reached for the `Int` subtraction would print
     * `1E-2147483648`, which is a number on the other side of zero.
     */
    @Test
    fun `an exponent past the Int range survives the settings-aware form`() {
        assertEquals(
            "1E2147483648",
            NumberFormatter.format(BigDecimal("1e2147483648"), DEFAULT_DISPLAY_DIGITS, false),
        )
        assertEquals(
            "2E2147483648",
            NumberFormatter.format(BigDecimal("2e2147483648"), DEFAULT_DISPLAY_DIGITS, false),
        )
        assertEquals(
            "and exact mode, which does no rounding at all, still classifies it from a Long",
            "1E2147483648",
            NumberFormatter.format(BigDecimal("1e2147483648"), DEFAULT_DISPLAY_DIGITS, true),
        )
    }

    private companion object {
        /**
         * **The engine's own `MathContext` precision, written out as a literal in the test on purpose.**
         * The production side derives it from `ENGINE_CONTEXT`, so a test that read it back from the
         * production constant would be asserting that a constant equals itself; the point here is that
         * "the default is fifteen" is the number a reader of the spec's policy table would recognise.
         */
        const val DEFAULT_DISPLAY_DIGITS = 15

        /** The engine's registered `pi`, spelled out. `FunctionRegistry.CONSTANTS` keys it as a symbol. */
        val PI = BigDecimal("3.14159265358979323846264338327950288")
    }
}
