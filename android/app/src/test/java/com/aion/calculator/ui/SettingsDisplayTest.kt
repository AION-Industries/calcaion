package com.aion.calculator.ui

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.viewModel
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * §3.7's precision and exact mode reach the string the screen draws, and **this is the only thing in
 * the project standing between a stored setting and an inert one.**
 *
 * ## Why this file is the important one
 *
 * **The other settings are observable in a way these two are not.** A theme that does not apply is a
 * wrong colour and a unit that does not apply is a wrong label *and* a wrong number, because
 * `EvalContext.angleMode` has a single writer and every recomputation re-asserts it. **Precision and
 * exact mode have neither a label nor a colour: a calculator that ignores both draws a perfectly
 * plausible number at the wrong number of digits, and nothing on screen says anything is wrong.** A
 * user cannot report that, because there is nothing to point at.
 *
 * **So what is held here is a chain rather than a link.** Settings in hand → a display policy the core
 * is given → the formatter called with it → the string in
 * [com.aion.calculator.core.CalculatorUiState.preview]. **Every test below drives the real ViewModel,
 * the real core and the real engine**, and no test constructs a policy and hands it to a formatter
 * directly — a test that did that would pass against a core that dropped the policy on the floor three
 * links earlier, which is precisely the mutation this file exists to catch.
 *
 * ## What the expected strings are, and why they are not read off the implementation
 *
 * **Each is the published behaviour of `NumberFormatter.format(value, digits, exact)`, which
 * `NumberFormatterSettingsTest` pins in the engine**, and each is cross-checked here against that
 * function called with the engine's own registered constant — so a change to the formatter's policy
 * reds this file rather than quietly redefining it.
 */
class SettingsDisplayTest {

    /**
     * **The stored precision is the digit count the preview is drawn at, and the two are not the same
     * drawing.**
     *
     * **The default is asserted alongside it because the default is the drawing every other test in
     * this project already reaches.** A call site that had stopped passing the precision and fallen
     * back to the published policy would still produce the first assertion — **so the assertion that
     * can fail is the second one, and it is written to be readable on its own**: six significant
     * digits is not what this app draws unless it has been told to.
     */
    @Test
    fun `the stored precision is the digit count the preview is drawn at`() {
        val published = viewModel(settings = AppSettings())
        published.onAction(CalculatorAction.InsertKey(CalculatorKey.PI))

        val narrowed = viewModel(settings = AppSettings(precision = 6))
        narrowed.onAction(CalculatorAction.InsertKey(CalculatorKey.PI))

        assertEquals("the fifteen the policy publishes", "3.14159265358979", published.uiState.value.preview)
        assertEquals("six significant digits is six significant digits", "3.14159", narrowed.uiState.value.preview)
        assertEquals(
            "and the second is the formatter asked for six, on the engine's own pi",
            NumberFormatter.format(PI_AS_REGISTERED, 6, exact = false),
            narrowed.uiState.value.preview,
        )
        assertNotEquals(
            "so the two drawings are visibly different",
            published.uiState.value.preview,
            narrowed.uiState.value.preview,
        )
    }

    /**
     * **Exact mode draws the digits the engine carried, and the digit count does not compose with it.**
     *
     * **The engine holds thirty-five decimal places of `pi` and the display policy publishes fifteen,
     * so exact mode has something to reveal and a rounding mode to switch off.** The first assertion
     * is that the full constant reaches the screen; the second is the cross-check against the
     * formatter's own documentation of the pair, which is explicit that when `exact` is true
     * `significantDigits` has no effect. A caller that added the rounding on top would produce a
     * string that has been trimmed, which reads as a formatter bug rather than a caller's.
     *
     * **`pi` rather than a square, and the reason is one key press rather than a typed-out literal.**
     * `AppSettings.exactMode`'s KDoc motivates the setting with `square(1.000000000000001)`, **and
     * that example stands** — the `square` *function* is `it.multiply(it)` with no `MathContext`, so
     * the product is thirty-one digits and the fifteen-digit policy draws `1` for it — but this
     * test wants the formatter's behaviour rather than the key handler's, and reaching that value
     * through a screen would mean typing the whole expression out one key at a time. **`pi` is a
     * registered constant — keyed as the symbol `π`, not as the ASCII word — that the evaluator never
     * touches, so it carries all thirty-five places however it is reached.** `SettingsStoreTest` and
     * `NumberFormatterSettingsTest` both reason from it for the same reason.
     *
     * **The two forms of squaring are different paths, and conflating them is what makes the
     * `AppSettings` example look falsified when it is not.** `square`/`cube` as *functions* multiply
     * with no context at all; the `²`/`³` keys are `Ops.SQUARED`/`Ops.CUBED`, and `Evaluator` reduces
     * those with `ENGINE_CONTEXT` exactly as it reduces every other operator, so **they** arrive
     * already rounded and exact mode has nothing left to reveal. So `1.000000000000001` squared is
     * `1` in *both* modes, while `square(1.000000000000001)` is thirty-one digits in one of them, and
     * only the first of those two statements says anything about exact mode.
     */
    @Test
    fun `exact mode draws the digits the engine carried`() {
        val vm = viewModel(settings = AppSettings(precision = 1, exactMode = true))

        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.PI))

        assertEquals(
            "one significant digit, and exact mode is not a large number of them",
            NumberFormatter.format(PI_AS_REGISTERED, NumberFormatter.MAX_DISPLAY_DIGITS, exact = true),
            vm.uiState.value.preview,
        )
        assertEquals(
            "which is every one of the thirty-five places the engine registers it at",
            "3.14159265358979323846264338327950288",
            vm.uiState.value.preview,
        )
    }

    /**
     * **A display setting that arrives while the calculator is up is redrawn, not merely stored.**
     *
     * **This is the test the Settings screen's precision and exact-mode controls exist for.** The user
     * changes the setting, presses back, and looks at the calculator: **if nothing redraws until they
     * type, the control reads as broken** — the defect this part exists to close, and the one
     * `MainActivity`'s wait-frame KDoc is about for a launch rather than a return. The value is `1/3`
     * because a *preview* is what changes here; the committed answer is the subject of the test below.
     */
    @Test
    fun `a display setting that arrives while the calculator is up is redrawn at once`() {
        val vm = viewModel(settings = AppSettings(precision = 15))
        vm.onAction(CalculatorAction.ReplaceExpression("1/3", 3))
        assertEquals("the fifteen digits the policy publishes", "0.333333333333333", vm.uiState.value.preview)

        vm.applyDisplaySettings(AppSettings(precision = 5))

        assertEquals("and five, without a keystroke in between", "0.33333", vm.uiState.value.preview)
    }

    /**
     * **A committed answer keeps the digits it was committed at, and that is a decision rather than an
     * oversight.**
     *
     * **Redrawing it is not available at this layer, and pretending otherwise would be dishonest.**
     * `CalculatorUiState.result` is a `String?` that only `commit` writes, and the only way to produce
     * one is to run the commit again — which rewrites the line with the answer, so a user who had typed
     * `4+` would find their own input replaced by a re-answering of an expression they had already
     * replaced. **So `result` is a record of what was on screen when they pressed `=`,** and a display
     * setting applied afterwards changes what the *next* number is drawn like rather than re-drawing a
     * past one.
     *
     * **The test states the boundary rather than leaving it to be found**, because the alternative — a
     * display whose live preview and whose answer disagree in width with nothing to explain it — reads
     * as a formatter bug, and belongs in a comment rather than in a bug report.
     */
    @Test
    fun `a committed answer is not redrawn by a display setting that arrives later`() {
        val vm = viewModel(settings = AppSettings(precision = 15))
        vm.onAction(CalculatorAction.ReplaceExpression("1/3", 3))
        vm.onAction(CalculatorAction.Equals)
        assertEquals("the answer as it was drawn", "0.333333333333333", vm.uiState.value.result)

        vm.applyDisplaySettings(AppSettings(precision = 5))

        assertEquals("and it is still the answer they were reading", "0.333333333333333", vm.uiState.value.result)
        assertEquals("while the line they would type next is drawn at the new width", "0.33333", vm.uiState.value.preview)
    }

    /**
     * **A display setting that has not changed recomputes nothing, and the reason is an error the user
     * was reading.**
     *
     * **The redraw is the `SetCursor` reduction `CalculatorViewModel`'s own constructor uses, and that
     * reduction clears `error`.** So applying a display setting that changed nothing would clear a
     * refusal the user was looking at — for a setting they did not touch. **The guard is the equality
     * of the two policies, and this test is why it is a guard rather than a comment:** a screen that
     * reapplied its settings on every recomposition would blank that error repeatedly.
     *
     * **The unit differs here on purpose and is not what is under test.** This is about the *display*
     * policy, and `AppSettings` differing only in its angle must not be mistaken for a display change:
     * the unit has its own writer and its own producer, which is what `SettingsWriteThroughTest` holds.
     */
    @Test
    fun `a display setting that has not changed recomputes nothing`() {
        val vm = viewModel(settings = AppSettings(angleMode = AngleMode.DEGREES))
        vm.onAction(CalculatorAction.ReplaceExpression("2+", 2))
        vm.onAction(CalculatorAction.Equals)
        val refusal = vm.uiState.value.error
        assertNotNull("the refusal the user is reading", refusal)

        vm.applyDisplaySettings(AppSettings(angleMode = AngleMode.RADIANS))

        assertEquals(
            "and a settings value that differs only in its unit has left it alone",
            refusal,
            vm.uiState.value.error,
        )
    }

    private companion object {
        /**
         * `pi` as `FunctionRegistry.CONSTANTS` registers it, restated here so that a cross-check against
         * the formatter says something.
         *
         **A literal rather than reaching for the registry's map**, because the registry's own keys are
         * the typed glyph and this file is asserting about the *value*; `ConstantsTest` already holds
         * the key and `NumberFormatterSettingsTest` holds this literal's rendering.
         */
        val PI_AS_REGISTERED = BigDecimal("3.14159265358979323846264338327950288")
    }
}
