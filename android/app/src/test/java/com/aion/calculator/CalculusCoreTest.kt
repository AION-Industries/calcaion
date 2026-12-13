package com.aion.calculator

import com.aion.calculator.core.CALCULUS_TAYLOR_CAP_REFUSAL
import com.aion.calculator.core.CalculusAction
import com.aion.calculator.core.CalculusCore
import com.aion.calculator.core.CalculusField
import com.aion.calculator.core.CalculusMath
import com.aion.calculator.core.CalculusUiState
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.NumberFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CalculusCoreTest {

    private val core = CalculusCore(EvalContext())

    @Test
    fun `derivative of x squared at three is six and states its step`() {
        val answers = core.answers(
            CalculusUiState(expressionText = "x^2", pointText = "3"),
        )
        assertEquals("6", answers.derivativeText)
        assertEquals(
            NumberFormatter.format(CalculusMath.derivativeStep(BigDecimal(3))),
            answers.derivativeStepText,
        )
        assertNull(answers.refusal)
    }

    @Test
    fun `integral of x squared from zero to one is one third with its count`() {
        val answers = core.answers(
            CalculusUiState(expressionText = "x^2", lowerText = "0", upperText = "1"),
        )
        val value = BigDecimal(answers.integralText)
        assertTrue(
            value.subtract(BigDecimal("0.333333333333333")).abs() < BigDecimal("0.000000000001"),
        )
        assertNotNull(answers.integralEvaluations)
        assertTrue(answers.integralEvaluations!! > 0)
        assertNull(answers.refusal)
    }

    @Test
    fun `integral of sin over zero to 180 degrees is 360 over pi`() {
        // The engine's context defaults to degrees, the calculator's own default.
        val answers = core.answers(
            CalculusUiState(expressionText = "sin(x)", lowerText = "0", upperText = "180"),
        )
        val value = BigDecimal(answers.integralText)
        val expected = BigDecimal("114.591559026165")
        assertTrue(value.subtract(expected).abs() < BigDecimal("0.001"))
    }

    @Test
    fun `integral across a pole refuses instead of answering`() {
        val answers = core.answers(
            CalculusUiState(expressionText = "1/x", lowerText = "-1", upperText = "1"),
        )
        assertNull(answers.integralText)
        assertNotNull(answers.refusal)
        assertTrue(answers.refusal!!.contains("Division by zero"))
    }

    @Test
    fun `taylor of x squared at zero renders the polynomial`() {
        val answers = core.answers(
            CalculusUiState(expressionText = "x^2", pointText = "0", degreeText = "2"),
        )
        assertEquals("0 + 0x + 1x^2", answers.taylorText)
        assertNull(answers.refusal)
    }

    @Test
    fun `taylor degree past the cap refuses with the cap sentence`() {
        val answers = core.answers(
            CalculusUiState(expressionText = "x^2", pointText = "0", degreeText = "11"),
        )
        assertNull(answers.taylorText)
        assertEquals(CALCULUS_TAYLOR_CAP_REFUSAL, answers.refusal)
    }

    @Test
    fun `a malformed expression refuses with the engine's message at the point`() {
        val answers = core.answers(
            CalculusUiState(expressionText = "x^^2", pointText = "1"),
        )
        assertNull(answers.derivativeText)
        assertTrue(answers.refusal!!.contains("Expected"))
    }

    @Test
    fun `blank inputs are silent, not refusals`() {
        val blank = core.answers(CalculusUiState())
        assertNull(blank.derivativeText)
        assertNull(blank.integralText)
        assertNull(blank.taylorText)
        assertNull(blank.refusal)

        val halfTyped = core.answers(
            CalculusUiState(expressionText = "x^2", pointText = "1..2"),
        )
        assertNull(halfTyped.derivativeText)
        assertNull(halfTyped.refusal)
    }

    @Test
    fun `reduce sets text and focus purely`() {
        val state = CalculusUiState(expressionText = "x^2")
        val typed = core.reduce(state, CalculusAction.SetText(CalculusField.POINT, "3"))
        assertEquals("3", typed.pointText)
        assertEquals("x^2", typed.expressionText)
        val focused = core.reduce(typed, CalculusAction.FocusField(CalculusField.DEGREE))
        assertEquals(CalculusField.DEGREE, focused.focused)
    }
}
