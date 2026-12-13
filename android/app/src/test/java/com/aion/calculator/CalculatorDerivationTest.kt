package com.aion.calculator

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.displayExpression
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.withExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The two derivations the whole reducer is built from, and the ghost bracket they produce.
 *
 * **`withExpression` and `displayExpression` are pure functions of the state**, and they are the only
 * two things in this task that are: everything else is a [com.aion.calculator.core.CalculatorCore]
 * reduction. Testing them here rather than through `reduce` is not tidiness, it is the only way some of
 * their behaviour is reachable at all — see the note on each.
 *
 * **This is a third file because forty-six tests did not fit under the project's 500-line cap**, and
 * the seam is one the code has rather than one a line count has: `CalculatorCoreTest` is what the
 * *actions* do, `CalculatorCommitTest` is what `=` does, and this is what the two derivations do.
 *
 * **The ghost is here because a ghost is what [displayExpression] returns.** Design §5.1's invariant
 * is that the stored string holds only typed characters and the brackets are derived, so the bracket and
 * the function that inserts it are one subject; splitting them would put a test of a pure function in
 * the file about keystrokes for no reason a reader could reconstruct.
 *
 * The shared helpers and their one-definition rationale are in [ReducerFixture], at the bottom of
 * `CalculatorCoreTest.kt`.
 */
class CalculatorDerivationTest : ReducerFixture() {

    // ---- withExpression ----------------------------------------------------------

    @Test
    fun `withExpression clamps the caret and drops the error, and derives nothing itself`() {
        // **[withExpression] tested as the unit it is, because every caller of it also recomputes** —
        // so through `reduce` its two jobs are invisible: the recompute that follows clears the same
        // error, and a caret past the end of the new text is clamped by the next `Edit` anyway. Called
        // directly, both are the helper's own and both are checkable.
        //
        // **The last assertion is the one that keeps the helper a helper**: it sets the text and the
        // caret and nothing else, so `preview` stays null rather than being re-derived. The break is a
        // `withExpression` that grew a recompute — which would make it a second place the derived
        // fields are written, and the ghost count's "no second source of truth" argument is exactly
        // about there being one.
        val errored = equals(type(CalculatorKey.DIGIT_1, CalculatorKey.DIVIDE, CalculatorKey.DIGIT_0)).state
        assertNotNull("the precondition, or there is no error to drop", errored.error)

        val edited = errored.withExpression("5", 99)
        assertEquals("5", edited.expression)
        assertEquals("the caret is clamped to the text it is now in", 1, edited.cursor)
        assertNull("a text change says nothing about the last `=`", edited.error)
        assertNull("and it derives nothing itself", edited.preview)
    }

    @Test
    fun `withExpression leaves the committed result and the settings alone`() {
        // **The other half of [withExpression]'s contract**, and the one ruling 2 is about: a text
        // change moves the expression, the caret and the error, and touches neither the committed
        // answer nor the two settings. The break is either field being copied along for the ride.
        //
        // **This used to route through `ToggleSecond` to reach a third non-default field and asserted it
        // was carried across; one-keypad Task 6 deleted that field, so the "carried along for the ride"
        // half is now two fields rather than three.** The tool still cannot be reached by an action —
        // Task 3 deleted `SelectMode` — so it is copied into the state by hand, which is the only way to
        // make it non-default and therefore the only way this test can catch a `withExpression` that
        // dropped it.
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        assertNotNull("the precondition, or this passes on a state where commit wrote no result", committed.result)
        val loaded = core.reduce(
            committed.copy(mode = CalculatorMode.SCIENTIFIC),
            CalculatorAction.SetAngleMode(AngleMode.RADIANS),
        ).state

        val edited = loaded.withExpression("7", 1)
        assertEquals("the committed answer, as the display showed it", "5", edited.result)
        assertEquals(CalculatorMode.SCIENTIFIC, edited.mode)
        assertEquals(AngleMode.RADIANS, edited.angleMode)
    }

    @Test
    fun `displayExpression is the stored text plus the derived brackets, and nothing else`() {
        // **[displayExpression] called directly, for the same reason as the test above.** Through
        // `reduce` the ghost is invisible whenever a ghosted expression happens to be evaluable for
        // another reason, so the two halves are pinned here instead: the closer count is the caret's,
        // and the function adds brackets without ever storing one.
        val stored = CalculatorUiState(expression = "2+sin(4", cursor = 7)
        assertEquals("2+sin(4", stored.expression)
        assertEquals("2+sin(4)", stored.displayExpression())

        val atStart = CalculatorUiState(expression = "2+sin(4", cursor = 0)
        assertEquals("2+sin(4", atStart.displayExpression())

        val twoOpen = CalculatorUiState(expression = "(sin(", cursor = 5)
        assertEquals("(sin())", twoOpen.displayExpression())

        // The closer count is the caret's and not the string's, which is the whole of the scoping: the
        // `(` at index 5 is the caret's business at caret 7 and nobody else's business at caret 5, and
        // the tail after the caret is carried through untouched either way.
        assertEquals(
            "2+sin(4",
            CalculatorUiState(expression = "2+sin(4", cursor = 5).displayExpression(),
        )
        assertEquals(
            "2+sin(4)",
            CalculatorUiState(expression = "2+sin(4", cursor = 7).displayExpression(),
        )

        // A caret past the end is clamped rather than an index error.
        assertEquals(
            "2+sin(4)",
            CalculatorUiState(expression = "2+sin(4", cursor = 99).displayExpression(),
        )
    }

    // ---- the ghost ---------------------------------------------------------------

    @Test
    fun `a half-typed call previews through the bracket the ghost supplies`() {
        // **`sin(4` is not an expression and `sin(4)` is**, and the difference is one derived `)` that
        // is never stored. The break is a `displayExpression` that returns the stored string, which
        // would leave every half-typed call unevaluable and every preview blank mid-calculation.
        val typed = type(CalculatorKey.SINE, CalculatorKey.DIGIT_4)
        assertEquals("sin(4", typed.expression)
        assertEquals("sin(4)", typed.displayExpression())
        assertEquals("0.0697564737441253", typed.preview)
    }

    @Test
    fun `the ghost is scoped to the caret, so the same string at caret zero does not preview`() {
        // **The half-open scan, observed from this side.** `unclosedOpenParens` counts `[0, cursor)`,
        // so the `(` at index 3 is inside the range at cursor 5 and outside it at cursor 0 — and the
        // engine is handed `sin(4` itself, which it refuses. The break is a `displayExpression` that
        // counted over the whole string, which would make a caret that means nothing appear to work
        // and would make the caret jump as the user moved left.
        val atCaret = core.reduce(start, CalculatorAction.ReplaceExpression("sin(4", 5)).state
        val atStart = core.reduce(start, CalculatorAction.ReplaceExpression("sin(4", 0)).state
        assertNotNull("at the caret the ghost closes the call", atCaret.preview)
        assertEquals("sin(4", atStart.displayExpression())
        assertNull("with the caret before the bracket there is no ghost to close it", atStart.preview)
        assertNull(atStart.error)
    }

    @Test
    fun `moving the caret takes the ghost with it, so the preview follows`() {
        // **The one action that recomputes without changing a character.** The ghost belongs to the
        // caret, so a caret move changes what the expression means. The break is a `SetCursor` arm
        // that assigned and returned — the preview would then describe a caret the user has left.
        val typed = type(CalculatorKey.SINE, CalculatorKey.DIGIT_4)
        val moved = core.reduce(typed, CalculatorAction.SetCursor(0)).state
        assertEquals("sin(4", moved.expression)
        assertNull(moved.preview)
        assertEquals(typed.preview, core.reduce(moved, CalculatorAction.SetCursor(5)).state.preview)
    }

    @Test
    fun `backspace over the open bracket takes the ghost with it`() {
        // **The ghost was never stored, so it cannot go stale.** The break is an implementation that
        // stored a `)` and tracked it: deleting the `(` would leave the `)` behind and the expression
        // would read `sin)0`, which the user did not type and cannot see the cause of.
        val typed = type(CalculatorKey.SINE, CalculatorKey.DIGIT_0)
        assertEquals("sin(0)", typed.displayExpression())
        val oneBack = core.reduce(typed, CalculatorAction.Backspace).state
        assertEquals("sin(", oneBack.expression)
        assertEquals("sin()", oneBack.displayExpression())
        assertEquals("sin", core.reduce(oneBack, CalculatorAction.Backspace).state.expression)
        assertEquals("sin", core.reduce(oneBack, CalculatorAction.Backspace).state.displayExpression())
    }
}
