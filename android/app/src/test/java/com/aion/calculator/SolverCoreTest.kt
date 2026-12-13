package com.aion.calculator

import com.aion.calculator.core.SolverAction
import com.aion.calculator.core.SolverCore
import com.aion.calculator.core.SolverField
import com.aion.calculator.core.SolverMethod
import com.aion.calculator.core.SolverOutcome
import com.aion.calculator.core.SolverRefusal
import com.aion.calculator.core.SolverUiState
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.NumberFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class SolverCoreTest {

    private val core = SolverCore(EvalContext())

    private fun bracketState(
        expression: String,
        a: String,
        b: String,
        method: SolverMethod = SolverMethod.BRENT,
    ) = SolverUiState(expressionText = expression, method = method, aText = a, bText = b)

    @Test
    fun `brent through the engine converges on x cubed minus x minus two`() {
        val answers = core.answers(bracketState("x^3-x-2", "0", "2"))
        val converged = answers.outcome as SolverOutcome.Converged
        assertEquals(SolverMethod.BRENT, converged.method)
        assertEquals(
            0,
            BigDecimal("1.52137970680").compareTo(
                converged.root.stripTrailingZeros().setScale(11, RoundingMode.HALF_UP),
            ),
        )
        assertEquals(NumberFormatter.format(converged.root), answers.rootText)
        assertNull(answers.refusal)
    }

    @Test
    fun `newton through the engine converges from the starting guess`() {
        val answers = core.answers(
            SolverUiState(
                expressionText = "x^2-2",
                method = SolverMethod.NEWTON,
                x0Text = "1",
            ),
        )
        val converged = answers.outcome as SolverOutcome.Converged
        assertEquals(
            0,
            BigDecimal("1.41421356237").compareTo(
                converged.root.stripTrailingZeros().setScale(11, RoundingMode.HALF_UP),
            ),
        )
        assertNull(answers.refusal)
    }

    @Test
    fun `a bracket without a sign change refuses naming both endpoint values`() {
        val answers = core.answers(bracketState("x^2+1", "0", "1"))
        val refused = answers.outcome as SolverOutcome.Refused
        assertEquals(SolverRefusal.NO_SIGN_CHANGE, refused.kind)
        assertEquals("No sign change on the bracket — f(0)=1, f(1)=2", answers.refusal)
        assertNull(answers.rootText)
    }

    @Test
    fun `a malformed expression refuses with the engine's own message`() {
        val answers = core.answers(bracketState("x^^2", "0", "2"))
        val refused = answers.outcome as SolverOutcome.Refused
        assertEquals(SolverRefusal.DOMAIN_ERROR, refused.kind)
        assertTrue(answers.refusal!!.contains("Expected"))
    }

    @Test
    fun `an unknown name in the expression refuses with the engine's message`() {
        val answers = core.answers(bracketState("y+1", "0", "1"))
        assertTrue(answers.refusal!!.contains("Unknown name 'y'"))
    }

    @Test
    fun `empty or half-typed parameters are silent, not refusals`() {
        val empty = core.answers(bracketState("x^2-2", "", "2"))
        assertNull(empty.outcome)
        assertNull(empty.refusal)
        assertNull(empty.rootText)

        val halfTyped = core.answers(bracketState("x^2-2", "1..2", "2"))
        assertNull(halfTyped.outcome)
        assertNull(halfTyped.refusal)
    }

    @Test
    fun `reduce sets text, focus and method purely`() {
        val state = SolverUiState()
        val typed = core.reduce(state, SolverAction.SetText(SolverField.A, "3"))
        assertEquals("3", typed.aText)
        assertEquals("", typed.expressionText)
        val focused = core.reduce(typed, SolverAction.FocusField(SolverField.EXPRESSION))
        assertEquals(SolverField.EXPRESSION, focused.focused)
        val method = core.reduce(focused, SolverAction.SetMethod(SolverMethod.NEWTON))
        assertEquals(SolverMethod.NEWTON, method.method)
        assertEquals("3", method.aText) // nothing else moved
    }
}
