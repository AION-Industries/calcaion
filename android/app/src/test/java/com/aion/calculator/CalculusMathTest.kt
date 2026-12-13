package com.aion.calculator

import com.aion.calculator.core.CalculusMath
import com.aion.calculator.core.ScalarProbe
import com.aion.calculator.core.engine.bind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CalculusMathTest {

    private fun assertClose(expected: String, actual: BigDecimal?, tolerance: String) {
        assertNotNull("expected $expected but was null", actual)
        val error = BigDecimal(expected).subtract(actual!!).abs()
        assertTrue(
            "expected $expected ±$tolerance but was $actual",
            error.compareTo(BigDecimal(tolerance)) <= 0,
        )
    }

    @Test
    fun `derivative of x squared at three is six`() {
        val probe = ScalarProbe { x -> x * x }
        assertClose("6", CalculusMath.derivative(probe, BigDecimal(3)), "0.000000001")
    }

    @Test
    fun `derivative step follows the one-over-a-million rule`() {
        assertEquals(0, BigDecimal("0.000001").compareTo(CalculusMath.derivativeStep(BigDecimal.ZERO)))
        assertEquals(0, BigDecimal("0.000003").compareTo(CalculusMath.derivativeStep(BigDecimal(3))))
        assertEquals(
            0,
            BigDecimal("0.0005").compareTo(CalculusMath.derivativeStep(BigDecimal(500))),
        )
    }

    @Test
    fun `a refused derivative probe returns null, not a number`() {
        val probe = ScalarProbe { x -> if (x > BigDecimal(3)) null else x * x }
        assertNull(CalculusMath.derivative(probe, BigDecimal(3)))
    }

    @Test
    fun `integral of x squared from zero to one is one third`() {
        val probe = ScalarProbe { x -> x * x }
        val result = CalculusMath.integrate(probe, BigDecimal.ZERO, BigDecimal.ONE)
        assertClose("0.333333333333333", result.value, "0.000000000001")
        assertTrue(result.evaluations < CalculusMath.MAX_EVALUATIONS)
    }

    @Test
    fun `integral with reversed bounds negates`() {
        val probe = ScalarProbe { x -> x * x }
        val result = CalculusMath.integrate(probe, BigDecimal.ONE, BigDecimal.ZERO)
        assertClose("-0.333333333333333", result.value, "0.000000000001")
    }

    @Test
    fun `integral across a pole is refused, not a number`() {
        // 1/x is refused at 0 (the engine's division-by-zero), so the probe is null there.
        val probe = ScalarProbe { x ->
            if (x.compareTo(BigDecimal.ZERO) == 0) null
            else BigDecimal.ONE.divide(x, com.aion.calculator.core.engine.ENGINE_CONTEXT)
        }
        val result = CalculusMath.integrate(probe, BigDecimal.ONE.negate(), BigDecimal.ONE)
        assertNull(result.value)
        assertTrue(result.evaluations > 0)
    }

    @Test
    fun `an integral that never settles refuses at the evaluation budget`() {
        // Every probe answers differently, so no two Simpson estimates ever agree: the budget
        // is the only thing that can stop the recursion — and it must.
        var calls = 0
        val probe = ScalarProbe {
            calls++
            BigDecimal(calls)
        }
        val result = CalculusMath.integrate(probe, BigDecimal.ZERO, BigDecimal.ONE)
        assertNull(result.value)
        assertEquals(CalculusMath.MAX_EVALUATIONS, result.evaluations)
    }

    @Test
    fun `taylor coefficients of a quadratic are exact`() {
        val probe = ScalarProbe { x -> x * x }
        val coefficients = CalculusMath.taylorCoefficients(probe, BigDecimal.ZERO, 4)!!
        assertEquals(5, coefficients.size)
        assertClose("0", coefficients[0], "0.000000001")
        assertClose("0", coefficients[1], "0.000000001")
        assertClose("1", coefficients[2], "0.000000001")
        assertClose("0", coefficients[3], "0.000000001")
        assertClose("0", coefficients[4], "0.000000001")
    }

    @Test
    fun `taylor coefficients of exp at zero begin one, one, one half, one sixth`() {
        // The probe carries the engine's own 15-digit exp, as the screen's probe will.
        val engine = com.aion.calculator.core.engine.Engine(
            com.aion.calculator.core.engine.EvalContext(),
        )
        val probe = ScalarProbe { x ->
            engine.bind("x", x)
            (engine.evaluate("exp(x)").getOrNull() as? com.aion.calculator.core.engine.Value.Scalar)?.value
        }
        val coefficients = CalculusMath.taylorCoefficients(probe, BigDecimal.ZERO, 3)!!
        assertClose("1", coefficients[0], "0.000000001")
        assertClose("1", coefficients[1], "0.00000001")
        assertClose("0.5", coefficients[2], "0.000001")
        assertClose("0.166666666666667", coefficients[3], "0.0001")
    }

    @Test
    fun `taylor degree eleven is refused`() {
        val probe = ScalarProbe { x -> x }
        assertNull(CalculusMath.taylorCoefficients(probe, BigDecimal.ZERO, 11))
        assertNull(CalculusMath.taylorCoefficients(probe, BigDecimal.ZERO, -1))
    }

    @Test
    fun `taylor at the maximum degree returns eleven coefficients`() {
        val probe = ScalarProbe { x -> x * x }
        val coefficients = CalculusMath.taylorCoefficients(
            probe, BigDecimal.ZERO, CalculusMath.MAX_TAYLOR_DEGREE,
        )
        assertNotNull(coefficients)
        assertEquals(11, coefficients!!.size)
    }
}
