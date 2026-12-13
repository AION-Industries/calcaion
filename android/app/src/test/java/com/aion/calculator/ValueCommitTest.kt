package com.aion.calculator

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 3, batch 5: the value-form commit, and the matrix editor's insert path.
 *
 * **The commit rule did not change; the values it can carry did.** `i*i=`, `[[1,2],[3,4]]*[[5,6],[7,8]]=`
 * and `det(...)=` all follow the one rule `commit` has always held — the answer becomes the
 * expression, as text the tokenizer reads, and the display string is the one string `result` and
 * the history row share. **The insert path is the same one a key takes**: [CalculatorAction.InsertText]
 * carries the editor's composed literal through `insertTextFor`, multiply rule and all.
 */
class ValueCommitTest {

    private fun core() = CoreUnderTest(com.aion.calculator.core.CalculatorCore(com.aion.calculator.core.engine.EvalContext()))

    private fun committed(source: String): CalculatorUiState {
        val core = core()
        var state = CalculatorUiState()
        state = core.reduce(state, CalculatorAction.ReplaceExpression(source, source.length)).state
        return core.reduce(state, CalculatorAction.Equals).state
    }

    // ---- complex commits ------------------------------------------------

    @Test
    fun `i times i commits as minus one and the line is editable`() {
        val state = committed("i*i")
        // i*i is Complex(-1, 0): the display drops the zero part (D10's grammar), and the line is
        // the plain -1 the tokenizer reads back — so typing *3 after it continues the calculation.
        assertEquals("-1", state.expression)
        assertEquals("-1", state.result)
        assertNull(state.error)
    }

    @Test
    fun `a complex answer keeps both parts on the display and the line`() {
        val state = committed("(1+i)*(1-i)")
        // (1+i)(1-i) = 2, real and typed complex; the display says 2 and the line says 2.
        assertEquals("2", state.expression)
        assertEquals("2", state.result)
    }

    @Test
    fun `a genuinely complex answer composes on both forms`() {
        val state = committed("3+4*i")
        assertEquals("3 + 4*i", state.expression)
        assertEquals("3 + 4*i", state.result)
    }

    @Test
    fun `exp of i pi in radians commits to the identity`() {
        val core = core()
        var state = CalculatorUiState()
        // **The identity lives in radians** — the engine reads exp's imaginary part as an angle in
        // the current mode, which is the one-angle-convention rule — so the test sets the mode
        // the way the keypad's DEG control would.
        state = core.reduce(state, CalculatorAction.SetAngleMode(com.aion.calculator.core.engine.AngleMode.RADIANS)).state
        state = core.reduce(state, CalculatorAction.ReplaceExpression("exp(i*π)", 9)).state
        state = core.reduce(state, CalculatorAction.Equals).state
        // exp(iπ) = −1 + i·sin(π), and sin of the *double* π is 1.22e-16 — not zero, honestly
        // displayed. The identity is the real part; the noise part is the widened double it is.
        assertTrue("expected the real part −1, got ${state.result}", state.result.orEmpty().startsWith("-1"))
        assertNull(state.error)
    }

    // ---- matrix commits -------------------------------------------------

    @Test
    fun `a matrix literal commits as its own literal`() {
        val state = committed("[[1,2],[3,4]]")
        assertEquals("[[1, 2], [3, 4]]", state.expression)
        assertEquals("[[1, 2], [3, 4]]", state.result)
    }

    @Test
    fun `the promised product commits`() {
        val state = committed("[[1,2],[3,4]]*[[5,6],[7,8]]")
        assertEquals("[[19, 22], [43, 50]]", state.expression)
        assertEquals("[[19, 22], [43, 50]]", state.result)
    }

    @Test
    fun `det commits as a scalar`() {
        val state = committed("det([[1,2],[3,4]])")
        // det through the Jordan pivots carries a last-digit remainder (−2.00000000000001), and
        // the honest assertion is that the line and the display agree — which is the one-string
        // rule — and that the value re-evaluates. The exact digits are the engine's own tests'.
        assertEquals(state.result, state.expression)
        assertTrue(state.expression.startsWith("-2"))
    }

    @Test
    fun `a matrix commit writes a history row like any other`() {
        val core = core()
        var state = CalculatorUiState()
        val reduction = core.reduce(
            core.reduce(state, CalculatorAction.ReplaceExpression("[[1,2],[3,4]]", 11)).state,
            CalculatorAction.Equals,
        )
        assertNotNull(reduction.committed)
        assertEquals("[[1, 2], [3, 4]]", reduction.committed!!.result)
    }

    // ---- the insert path --------------------------------------------------

    @Test
    fun `insert text is the same insertion a key makes`() {
        val core = core()
        var state = CalculatorUiState()
        // 2 then the editor's literal: the multiply rule applies by the character before the
        // caret, exactly as `2` then `√` composes `2*sqrt(`.
        state = core.reduce(state, CalculatorAction.InsertKey(com.aion.calculator.core.CalculatorKey.DIGIT_2)).state
        state = core.reduce(state, CalculatorAction.InsertText("[[1,2],[3,4]]")).state
        assertEquals("2*[[1,2],[3,4]]", state.expression)
        // And the preview is live, because it is the same recompute path.
        assertEquals("[[2, 4], [6, 8]]", state.preview)
    }

    @Test
    fun `insert after an operator takes no multiply`() {
        val core = core()
        var state = CalculatorUiState()
        state = core.reduce(state, CalculatorAction.InsertKey(com.aion.calculator.core.CalculatorKey.DIGIT_1)).state
        state = core.reduce(state, CalculatorAction.InsertKey(com.aion.calculator.core.CalculatorKey.ADD)).state
        state = core.reduce(state, CalculatorAction.InsertText("[[2]]")).state
        assertEquals("1+[[2]]", state.expression)
    }

    @Test
    fun `an empty insert changes nothing`() {
        val core = core()
        val state = CalculatorUiState(expression = "5", cursor = 1)
        val after = core.reduce(state, CalculatorAction.InsertText("")).state
        assertEquals("5", after.expression)
    }
}
