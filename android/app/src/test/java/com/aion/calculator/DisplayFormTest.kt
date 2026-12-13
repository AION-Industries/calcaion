package com.aion.calculator

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorCore
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.DisplayPolicy
import com.aion.calculator.core.displayString
import com.aion.calculator.core.engine.ENGINE_CONTEXT
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.Value
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What a result looks like on the screen, and **where the floating-point noise in it comes from.**
 *
 * ## The claim this file exists to settle
 *
 * **A person read `0.4999999` off a `sin(30)` on a device, and the question is which layer put it
 * there.** The answer is the engine, and it is settled here from both ends rather than argued: the
 * engine's own value for `sin(30)` is asserted as the seventeen-digit expansion of a binary double,
 * and the string the screen draws for the same expression is asserted beside it. **The engine is not
 * exact.** `Math.sin(Math.toRadians(30.0))` is one ulp under a half, `EngineContext.toDecimal` widens
 * it with `BigDecimal.valueOf`, and `Double.toString` writes every one of those digits down. **What
 * the engine got right is the double; what it hands on is the double's decimal expansion, expansion
 * and all.**
 *
 * ## Why the default settings were never showing it, which is the surprising half
 *
 * **At fifteen significant digits the noise rounds away, and that is arithmetic rather than luck.** The
 * shortest decimal that identifies a `binary64` double is at most seventeen significant digits, so a
 * double's noise is in its last digit or two, and a fifteen-digit `HALF_UP` rounding discards exactly
 * those. `CalculatorCoreTest` and `GoldenTableTest` already pin `0.5` for `sin(30)` at the published
 * policy, so **the reported symptom does not reproduce at the default settings, and this file says so
 * rather than pretending otherwise.**
 *
 * **It reproduces the moment the display asks for more digits than the engine computed**, which is
 * `exact = true`, a control on the Settings screen. `NumberFormatter`'s three-argument form then does
 * no rounding at all and prints all seventeen, beside a committed line that `toEditableLine` rounds to
 * fifteen. **The fix is `displayString`, which narrows the binary expansion before the settings are
 * applied and leaves everything the engine computed exactly alone**, and the second test below is what
 * keeps it from being a blunt instrument.
 *
 * ## Why these drive the core rather than the formatter
 *
 * **The subject is the string a person reads, and that string is three layers away from a
 * `BigDecimal`.** A test that called `NumberFormatter.format` directly would be green against a core
 * that had stopped passing the display policy at all, which is the mutation `SettingsDisplayTest` was
 * written for. **Everything here goes through [CalculatorCore.reduce]** with a real engine, so the
 * policy, the formatter and the reduction are in the path of every assertion.
 *
 * **`ReplaceExpression` rather than a run of key presses, and the two reach the same line.** Both arms
 * of `reduce` finish in `recompute(state.withExpression(...), display)`, and typing `sin(30)` as
 * `SINE, DIGIT_3, DIGIT_0` would say the same thing in a form nobody could read. The keys are
 * `KeyInsertTest`'s subject and this is not.
 *
 * **What no test in this file can see:** that the string reaches the panel. `:app` has no Compose UI
 * testing and may not add one, so the wiring from `preview` to the drawn `Text` is `ResultLine`'s and
 * a device's.
 */
class DisplayFormTest {

    /**
     * **The three results a person measured, drawn as the answers they are.**
     *
     * **Both halves are asserted in one test on purpose.** The engine half is what says the noise is
     * the engine's, and the display half is what says the screen does not show it; either alone is a
     * claim about one layer, and **a core that narrowed correctly while the engine changed would satisfy
     * the second and fail the first.**
     *
     * **The exact-mode column is where this was red.** With `exact = true` and no narrowing, these
     * three expressions read `0.49999999999999994`, `0.9999999999999999` and `0.5000000000000001`,
     * which is the defect. **The published column is asserted as well even though it passed before the
     * fix**, because it is the case the report was about, and a test covering only the broken column
     * would leave the working one unguarded.
     */
    @Test
    fun `the three measured results are drawn as the answers rather than as the doubles underneath`() {
        val measured = mapOf(
            "sin(30)" to Triple("0.49999999999999994", "0.5", "0.5"),
            "tan(45)" to Triple("0.9999999999999999", "1", "1"),
            "cos(60)" to Triple("0.5000000000000001", "0.5", "0.5"),
        )
        for ((expression, expectations) in measured) {
            val (raw, published, exact) = expectations
            assertEquals(
                "the engine's own value for $expression, which is the decimal expansion of a binary " +
                    "double: this is where the noise is introduced, and the double it widens is correct",
                raw,
                engineValueOf(expression),
            )
            assertEquals(
                "$expression at the published precision, which rounds the noise away and is what this " +
                    "app has always drawn",
                published,
                previewOf(expression, DisplayPolicy.PUBLISHED),
            )
            assertEquals(
                "$expression with exact mode on, which asks for every digit the engine carried and used " +
                    "to print the expansion itself",
                exact,
                previewOf(expression, exactPolicy()),
            )
        }
    }

    /**
     * **Exact mode still shows every digit the engine computed exactly, and that is what stops the
     * narrowing from being a blunt fifteen-digit clamp.**
     *
     * **Three values, and each one is a different way to be wrong.** `pi` is a registered constant at
     * thirty-five places, so a narrowing that rounded everything would show fifteen of them and the
     * setting would be pointless. `1/3` is fifteen digits wide, so a *truncating* narrowing would show
     * `0.33333333333333` and the last digit a person can rely on would be gone. **The typed literal is
     * the case the seventeen-digit rule exists for**: nineteen significant digits is more than a
     * `Double` can carry, so it provably did not come from one and is left exactly as it was typed,
     * which is also what `Evaluator` hands over for a literal, since it does not round those either.
     *
     * **The mutation each half catches:** rounding every value goes red on `pi`; truncating goes red on
     * `1/3`; and dropping the seventeen-digit test so that everything is rounded goes red on the
     * literal, which is the only assertion here that can tell a narrowing rule from a clamp.
     */
    @Test
    fun `exact mode reveals every digit the engine computed exactly`() {
        val exact = exactPolicy()

        assertEquals(
            "pi is registered at thirty-five places and exact mode exists for it, so all thirty-five " +
                "reach the screen",
            "3.14159265358979323846264338327950288",
            previewOf("π", exact),
        )
        assertEquals(
            "and the published policy is what a person gets without asking, which is fifteen of them",
            "3.14159265358979",
            previewOf("π", DisplayPolicy.PUBLISHED),
        )
        assertEquals(
            "1/3 is fifteen digits wide, so the floor is a floor rather than a truncation",
            "0.333333333333333",
            previewOf("1/3", exact),
        )
        assertEquals(
            "and a literal typed with nineteen significant digits cannot have come from a Double, so " +
                "exact mode shows all nineteen",
            "1.234567890123456789",
            previewOf("1.234567890123456789", exact),
        )
        assertEquals(
            "while the published policy still trims it, because a precision setting is a request about " +
                "width rather than about provenance",
            "1.23456789012346",
            previewOf("1.234567890123456789", DisplayPolicy.PUBLISHED),
        )
    }

    /**
     * **The line between a widened double and an exact decimal is seventeen significant digits, and
     * every side of it is asserted.**
     *
     * **This is the only test here that reads [displayString] directly rather than through the core**,
     * and the reason is that the boundary is a property of the function rather than of any expression.
     * Seventeen digits is a `Double`'s shortest round-tripping decimal, so a value of eighteen digits
     * provably is not one and a value of sixteen provably could be.
     *
     * **The mutation is the constant, and it is the one no expression in this file can catch.** Raise it
     * to eighteen and every assertion above still passes, while a seventeen-digit double stops being
     * narrowed; lower it to sixteen and `pi` at thirty-five still passes, while an exact seventeen-digit
     * decimal is destroyed. **Both are silent against everything except this test**, which is why the
     * boundary is pinned on its own rather than inferred from a trigonometric function.
     *
     * **Sixteen digits is asserted against the same value the narrowing produces rather than against a
     * literal of its own**, because a sixteen-digit literal and its fifteen-digit rounding agree on the
     * first fifteen digits and differ only in the sixteenth, and the assertion that matters is that the
     * sixteenth is gone.
     */
    @Test
    fun `seventeen digits is the line between a widened double and an exact decimal`() {
        val sixteen = BigDecimal("1.234567890123456")
        val seventeen = BigDecimal("1.2345678901234567")
        val eighteen = BigDecimal("1.23456789012345678")

        assertEquals(
            "sixteen digits can be a Double's expansion, so it is narrowed to the engine's own precision",
            displayString(sixteen.round(ENGINE_CONTEXT), DisplayPolicy.PUBLISHED),
            displayString(sixteen, DisplayPolicy.PUBLISHED),
        )
        assertEquals(
            "and seventeen is the last width that can be one, so it is narrowed as well",
            "1.23456789012346",
            displayString(seventeen, DisplayPolicy.PUBLISHED),
        )
        assertEquals(
            "while eighteen digits provably did not come from a Double and is left exactly as it is",
            "1.23456789012345678",
            displayString(eighteen, exactPolicy()),
        )
        assertEquals(
            "and the published policy narrows even that one, because a precision setting is a request " +
                "about width rather than about provenance",
            "1.23456789012346",
            displayString(eighteen, DisplayPolicy.PUBLISHED),
        )
    }

    /** The engine's own value for [expression], written out in full. See the class KDoc. */
    private fun engineValueOf(expression: String): String {
        val value = Engine(EvalContext(AngleMode.DEGREES)).evaluate(expression).getOrThrow()
        return (value as Value.Scalar).value.stripTrailingZeros().toPlainString()
    }

    /** What the screen draws for [expression] under [policy], through the real core. */
    private fun previewOf(expression: String, policy: DisplayPolicy): String? =
        CoreUnderTest(CalculatorCore(EvalContext(AngleMode.DEGREES)), policy)
            .reduce(CalculatorUiState(), CalculatorAction.ReplaceExpression(expression, expression.length))
            .state
            .preview

    /**
     * Exact mode at the published precision, and the published precision read off the engine rather
     * than written here a third time.
     *
     * **A `const` cannot be initialised from another `const`, and this value is neither**, so it is a
     * `val` in a companion. **It is not `DisplayPolicy.PUBLISHED.exact = true` written out**, because
     * that phrase does not compile and the nearest thing that does is a second statement of the
     * published width.
     */
    private fun exactPolicy(): DisplayPolicy =
        DisplayPolicy(NumberFormatter.MAX_DISPLAY_DIGITS, exact = true)
}
