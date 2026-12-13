package com.aion.calculator

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.displayExpression
import com.aion.calculator.core.engine.ExpressionError
import com.aion.calculator.ui.resultLineFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The display's result line: which of the state's three strings it shows, and in what order.
 *
 * **These tests exist because the precedence was unpinned and it is the kind of thing that is
 * unpinned.** `CalculatorCoreTest` holds that a committed `5` survives typing `4+`; nothing held that
 * the *display* then shows the `5` rather than the live preview, and swapping the two arms of a
 * `?:` produces a screen that is correct in every state it has a test for and wrong in the state a
 * user spends their time in. Measured on this suite before the tests below existed: swapping the
 * result and preview precedence, dropping the preview fallback, and rendering `""` instead of the
 * error message all left every test green.
 *
 * **The arrangement is what makes them testable at all.** `resultLineFor` is a plain function of the
 * state rather than an expression written at a `CalculatorLayoutSample` call site, so it can be driven
 * with real reductions instead of a fabricated `CalculatorUiState`. `:app` still has no Compose UI
 * testing — nothing here renders a frame — but the *decision* this line makes is now ordinary code,
 * and that is the part worth holding. **What is still not covered is which `Text` the string is drawn
 * in**; see `CalculatorScreen.resultLineFor`'s KDoc and the review note in this task's commit message.
 *
 * Every state below is reached by driving the real core rather than by building one, so a test that
 * passed would be saying something about a state a user can actually be in. The two exceptions are
 * named where they occur.
 */
class ResultLineTest : ReducerFixture() {

    /**
     * The defect this file was written for: `=` on a half-typed expression drew an empty result line,
     * and the coral tint and the shake landed on it.
     *
     * **The whole chain is asserted rather than assumed, because each link could be the one that is
     * wrong.** `commit` has to null *both* `result` and `preview` — that is `CalculatorCore.commit`'s
     * ruled arm, and if either survived the message would never be reached. Then the line has to be
     * the engine's own message rather than a string written here. **The mutation that matters is
     * `state.error?.message` replaced with `""`, and it turns the first assertion below red** — which
     * is the whole difference between this file existing and the severe finding in this task being
     * held by a KDoc.
     *
     * **The message is compared, not restated.** `ExpressionError.message` is written for a user and
     * `CalculatorCommitTest` already pins the wording of the other kinds, so naming `Syntax`'s exact
     * string here would be a second copy of it that has to be edited when the wording improves.
     */
    @Test
    fun `a failed commit puts the engine's own message on the result line`() {
        val halfTyped = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD)
        val failed = equals(halfTyped).state

        assertNotNull("the precondition: 2+ has to be a refusal", failed.error)
        assertNull("a failed commit nulls the answer, so there is no number to draw", failed.result)
        assertNull("and the preview, so there is no live value to fall back to", failed.preview)

        assertEquals(
            "the result line drew nothing at all, so the coral and the shake had nothing to treat",
            failed.error!!.message,
            resultLineFor(failed),
        )
        assertFalse(
            "and an empty result line is what the flag alone produced",
            resultLineFor(failed).isBlank(),
        )
    }

    /**
     * A refusal that the core deliberately leaves the preview beside — the result-too-wide arm — also
     * shows its message, and **this is the ordering decision the two arms disagree on.**
     *
     * **`CalculatorCore.commit` keeps [CalculatorUiState.preview] for this arm on purpose**: the
     * expression is right, the engine computed the answer, and only the write failed. So the state has
     * a non-null `preview` *and* an error, and the message has to outrank the preview to be seen. **A
     * line that showed the 21-digit preview here would be a confident number tinted as a refusal**,
     * which is the same confusion `commit`'s own KDoc refuses elsewhere — and the message is the
     * honest one, because it describes a limit rather than a mistake in the input.
     *
     * `2^5000` rather than `1E2147483647`: both reach the same arm, and the second's refusal is the
     * one `CalculatorCommitTest` records as spending hundreds of milliseconds building a
     * two-billion-character plain form.
     */
    @Test
    fun `a result too wide for a line shows the refusal, not the number beside it`() {
        val powered = core.reduce(start, CalculatorAction.ReplaceExpression("2^5000", 5)).state
        assertNotNull("the value is computable and on screen", powered.preview)

        val refused = equals(powered).state
        assertEquals(TOO_WIDE, refused.error)
        assertEquals(
            "the preview was kept, so this assertion is really about the message outranking it",
            "= is undefined for a result too large to hold in an editable line",
            resultLineFor(refused),
        )
    }

    /**
     * A refusal outranks a committed answer that was left on screen, and this state is reachable
     * rather than hand-built — `2+3=`, then typing `5^5000`, then `=`.
     *
     * **The rule this pins: a stale committed answer must not be drawn beside a refusal.** The
     * committed `5` is true, and it is the answer to a question the user has already replaced with
     * `5^5000`; the coral tint and the shake read as a verdict on `5^5000`, so a number under one
     * vouches for an answer that expression did not produce. **`result` is non-null here precisely
     * because `commit`'s refusal arm touches nothing else** — so `result` and `error` are set at the
     * same time, which is the one state where the first two arms compete, and the message wins.
     *
     * **It was the other way round, and the case that flipped said the opposite in plain words.** The
     * committed answer was first on the argument that a message would "take away the number they
     * were still reading" — but the number under discussion is the `5`, and the expression on the
     * line is `5^5000`, so it is not what they were reading, it is what was left behind. **The
     * mutation is the swap of the first two arms**, and it is silent in every other test: the *state*
     * is identical under either order, so only a test that reads the line can tell. Before this case
     * asserted the message, no test in `:app` would go red.
     */
    @Test
    fun `a stale committed answer is not drawn beside the refusal that replaced its expression`() {
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        assertEquals("5", committed.result)

        val powered = core.reduce(committed, CalculatorAction.ReplaceExpression("5^5000", 5)).state
        assertEquals("mid-thought input keeps the last answer", "5", powered.result)
        assertNull("and typing is not an error, so nothing is tinted", powered.error)

        val refused = equals(powered).state
        assertEquals(TOO_WIDE, refused.error)
        assertEquals(
            "the refusal arm touches nothing else, so the stale answer is still in the state",
            "5",
            refused.result,
        )
        assertEquals(
            "the stale answer was drawn in coral, vouching for 5^5000",
            "= is undefined for a result too large to hold in an editable line",
            resultLineFor(refused),
        )
    }

    /**
     * **The mutation this file was asked to catch: a committed answer must outrank the live preview.**
     *
     * `2+3=` leaves `5` committed, and typing `4` puts `4` in the preview — so the state has both, and
     * the display has to choose. **`CalculatorCoreTest` holds that the `5` survives; nothing held that
     * the *line* shows it**, and swapping the two arms of the elvis produces a screen that is correct
     * in every state it has a test for and wrong in the state a user spends their time in: a
     * half-finished `4` where the answer to the last finished thing should be. **Measured: before this
     * test the swap left all 130 of `:app` green.**
     *
     * `4` and not `4+`, because `4+` previews nothing — a half-typed operator evaluates to null, so it
     * never reaches the arm this is about.
     */
    @Test
    fun `a committed answer outranks the live preview`() {
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        assertEquals("5", committed.result)

        val typing = core.reduce(committed, CalculatorAction.ReplaceExpression("4", 1)).state
        assertEquals("the preview is the live value", "4", typing.preview)
        assertEquals("and the committed answer is still there", "5", typing.result)
        assertNull("typing is not an error", typing.error)

        assertEquals(
            "the live preview displaced the answer the user was reading",
            "5",
            resultLineFor(typing),
        )
    }

    /**
     * The preview is what the line shows when nothing has been committed, and it is the arm a dropped
     * fallback would silently remove.
     *
     * **`error` is null while typing by design** — §5.3, and the reason a half-typed `2+` does not
     * flash red — so this is the branch that runs on every keystroke that leaves something evaluable
     * behind, and it is the one the user reads while deciding what they meant. **Dropping it does not
     * crash and does not throw: the line goes blank mid-calculation**, which is the quietest of the
     * three mutations. **Measured: dropping the preview fallback left all 130 of `:app` green.**
     */
    @Test
    fun `the live preview is what the line shows while nothing has been committed`() {
        val typing = type(CalculatorKey.DIGIT_4, CalculatorKey.ADD, CalculatorKey.DIGIT_3)
        assertNull("nothing has been committed", typing.result)
        assertNull("typing is not an error", typing.error)
        assertEquals("7", typing.preview)

        assertEquals("the live value is not on the line", "7", resultLineFor(typing))
    }

    /**
     * A second `=` on the *same* bad expression produces an equal state, so the shake does not replay —
     * and this is a decision, not an accident, so it is pinned here.
     *
     * **`ExpressionError` is a sealed interface of `data class`es and `data object`s, so committing
     * `2+` twice reduces to the same value twice.** `CalculatorViewModel` publishes through a
     * `MutableStateFlow`, which conflates equal values, so the second press emits nothing and the
     * screen does not recompose — and `errorShakeOffset` is keyed on the `errored` flag, which never
     * moved. **The alternative was a per-press counter in `CalculatorUiState`, and it was rejected**:
     * that is the ghost field the state's own KDoc rules out, and it would make two genuinely
     * identical states unequal, which is the property that makes the flow's conflation correct.
     *
     * **The second half is the limit of that choice and it is the reason the equality is narrow.** A
     * keystroke between the two `=` clears `error`, so `errored` goes false and true again and the
     * shake *does* replay — every distinct error shakes, and only a repeat of the identical one does
     * not. **What is not tested here is the flow's conflation**, which is documented `StateFlow`
     * behaviour rather than this project's code; what is tested is the equality it depends on.
     */
    @Test
    fun `a repeated equals on the same bad expression is an equal state, and one keystroke apart is not`() {
        val halfTyped = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD)
        val first = equals(halfTyped).state
        assertNotNull(first.error)

        val second = equals(first).state
        assertEquals("the second = must not change the state, or the shake would replay", first, second)

        val retyped = core.reduce(first, CalculatorAction.ReplaceExpression("2*", 2)).state
        assertNull("a keystroke clears the error, and that is what re-arms the shake", retyped.error)
        assertNotEquals(
            "so the next refusal is a different state even when the error reads the same",
            first,
            equals(retyped).state,
        )
    }

    /**
     * A fresh calculator draws an empty line rather than the four characters `null`.
     *
     * **The last arm of the chain, and the one that would ship as text.** Every other arm ends in a
     * real string; this one is the fallback for a state with no result, no error and no preview, which
     * is exactly what a user sees before they type anything.
     */
    @Test
    fun `nothing typed draws an empty line`() {
        assertEquals("", resultLineFor(start))
        assertEquals("", resultLineFor(CalculatorUiState()))
    }

    /**
     * The reason the editor is handed the model rather than the line the engine reads, asserted so that
     * the claim in `CalculatorScreen`'s KDoc is not resting on nothing.
     *
     * **`displayExpression()` is not the model's string and the difference is the whole argument for
     * swapping the slot.** On `sin(0` with the caret at the end it is `sin(0)` — a string the tokenizer
     * reads and the model does not hold — and a keystroke on that editor comes straight back through
     * `ReplaceExpression` to be re-tokenized. **This test cannot see what the editor is handed**, since
     * `:app` has no Compose UI testing; what it pins is that the two strings genuinely differ, so the
     * hazard is real rather than theoretical. The control assertion is the other half: they are equal
     * when there is no bracket to derive, so a swap would be invisible for most expressions and must
     * not be argued away on that basis.
     */
    @Test
    fun `the model and the string the engine reads differ only where a bracket is derived`() {
        val halfTyped = CalculatorUiState(expression = "sin(0", cursor = 5)
        assertEquals("sin(0)", halfTyped.displayExpression())
        assertNotEquals(
            "the derived bracket is in one string and not the other, so they are not interchangeable",
            halfTyped.expression,
            halfTyped.displayExpression(),
        )

        val closed = CalculatorUiState(expression = "sin(0)", cursor = 6)
        assertEquals(
            "with nothing to derive the two agree, which is why the swap is invisible for most input",
            closed.expression,
            closed.displayExpression(),
        )
    }
}

/**
 * The refusal, written from literals for the same reason `CalculatorCommitTest` writes its own out:
 * importing the production constant would move the expectation with the change.
 */
private val TOO_WIDE = ExpressionError.Domain("=", "a result too large to hold in an editable line")
