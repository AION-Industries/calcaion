package com.aion.calculator

import com.aion.calculator.core.ScalarProbe
import com.aion.calculator.core.SolverMath
import com.aion.calculator.core.SolverMethod
import com.aion.calculator.core.SolverOutcome
import com.aion.calculator.core.SolverRefusal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class SolverMathTest {

    private fun converged(outcome: SolverOutcome) = outcome as SolverOutcome.Converged
    private fun refused(outcome: SolverOutcome) = outcome as SolverOutcome.Refused

    private fun assertRootAtScale(expected: String, actual: BigDecimal, scale: Int) {
        assertEquals(
            0,
            BigDecimal(expected).compareTo(
                actual.stripTrailingZeros().setScale(scale, RoundingMode.HALF_UP),
            ),
        )
    }

    @Test
    fun `bisection finds the root of x squared minus two`() {
        val outcome = SolverMath.bisect(
            ScalarProbe { x -> x * x - BigDecimal(2) },
            BigDecimal.ZERO,
            BigDecimal(2),
        )
        val result = converged(outcome)
        assertEquals(SolverMethod.BISECTION, result.method)
        assertRootAtScale("1.41421356237", result.root, 11)
        assertTrue(result.steps.size > 10) // bisection really iterated
        assertEquals((0 until result.steps.size).toList(), result.steps.map { it.index })
        assertEquals(0, result.root.compareTo(result.steps.last().x))
    }

    @Test
    fun `a bracket without a sign change is refused before any step`() {
        val outcome = SolverMath.bisect(
            ScalarProbe { x -> x * x + BigDecimal.ONE },
            BigDecimal.ZERO,
            BigDecimal.ONE,
        )
        val result = refused(outcome)
        assertEquals(SolverRefusal.NO_SIGN_CHANGE, result.kind)
        assertTrue(result.steps.isEmpty())
        assertEquals("f(0)=1, f(1)=2", result.detail)
    }

    @Test
    fun `an exact endpoint root converges at step zero`() {
        val outcome = SolverMath.bisect(
            ScalarProbe { x -> x - BigDecimal.ONE },
            BigDecimal.ONE,
            BigDecimal(5),
        )
        val result = converged(outcome)
        assertEquals(0, BigDecimal.ONE.compareTo(result.root))
        assertEquals(1, result.steps.size)
        assertEquals(0, result.steps[0].index)
        assertEquals(0, BigDecimal.ZERO.compareTo(result.steps[0].fx))
    }

    @Test
    fun `newton at the vertex of x minus one squared plus one refuses at the zero derivative`() {
        // f(1) = 1 (not a root) but the central difference at the vertex is exactly zero:
        // f(1+h) == f(1−h), so the first step cannot be taken.
        val outcome = SolverMath.newton(
            ScalarProbe { x -> val d = x - BigDecimal.ONE; d * d + BigDecimal.ONE },
            BigDecimal.ONE,
        )
        val result = refused(outcome)
        assertEquals(SolverRefusal.ZERO_DERIVATIVE, result.kind)
        assertEquals(0, BigDecimal.ONE.compareTo(result.atX))
        assertEquals(1, result.steps.size)
        assertEquals(0, BigDecimal.ONE.compareTo(result.steps[0].x))
        assertEquals(0, BigDecimal.ONE.compareTo(result.steps[0].fx))
    }

    @Test
    fun `newton converges on x squared minus two from one`() {
        val outcome = SolverMath.newton(
            ScalarProbe { x -> x * x - BigDecimal(2) },
            BigDecimal.ONE,
        )
        val result = converged(outcome)
        assertEquals(SolverMethod.NEWTON, result.method)
        assertRootAtScale("1.41421356237", result.root, 11)
        assertTrue(result.steps.size < 10)
        assertEquals(0, BigDecimal.ONE.compareTo(result.steps[0].x))
    }

    @Test
    fun `brent converges in fewer steps than bisection on x cubed minus x minus two`() {
        // root ≈ 1.5213797068045676
        val probe = ScalarProbe { x -> x * x * x - x - BigDecimal(2) }
        val brentResult = converged(SolverMath.brent(probe, BigDecimal.ZERO, BigDecimal(2)))
        val bisectResult = converged(SolverMath.bisect(probe, BigDecimal.ZERO, BigDecimal(2)))
        assertEquals(SolverMethod.BRENT, brentResult.method)
        assertRootAtScale("1.52137970680", brentResult.root, 11)
        assertTrue(brentResult.steps.size < bisectResult.steps.size)
    }

    @Test
    fun `a probe that refuses mid-run stops the run as DOMAIN_ERROR with steps taken so far`() {
        // Refuses in (1.2, 1.8) only, so both endpoints evaluate: the guard passes and the
        // second bisection midpoint (1.5) is the one refused.
        val probe = ScalarProbe { x ->
            if (x > BigDecimal("1.2") && x < BigDecimal("1.8")) null else x * x - BigDecimal(2)
        }
        val result = refused(SolverMath.bisect(probe, BigDecimal.ZERO, BigDecimal(2)))
        assertEquals(SolverRefusal.DOMAIN_ERROR, result.kind)
        assertEquals(0, BigDecimal("1.5").compareTo(result.atX))
        assertEquals(1, result.steps.size)
        assertEquals(0, BigDecimal.ONE.compareTo(result.steps[0].x))
    }

    @Test
    fun `a refused derivative probe is DOMAIN_ERROR at the starting guess`() {
        // Refuses below 0.4: the central-difference probe left of x0 is refused.
        val probe = ScalarProbe { x ->
            if (x < BigDecimal("0.4")) null else x - BigDecimal("0.5")
        }
        val result = refused(SolverMath.newton(probe, BigDecimal("0.4000005")))
        assertEquals(SolverRefusal.DOMAIN_ERROR, result.kind)
        assertEquals(0, BigDecimal("0.4000005").compareTo(result.atX))
        assertEquals(1, result.steps.size)
    }

    @Test
    fun `newton cycling forever refuses at MAX_ITERATIONS with the steps attached`() {
        // x³−2x+2 cycles 0 → 1 → 0 → 1… under Newton: it never converges and never stalls.
        val outcome = SolverMath.newton(
            ScalarProbe { x -> x * x * x - BigDecimal(2) * x + BigDecimal(2) },
            BigDecimal.ZERO,
        )
        val result = refused(outcome)
        assertEquals(SolverRefusal.MAX_ITERATIONS, result.kind)
        assertEquals(SolverMath.MAX_ITERATIONS, result.steps.size)
        // The cycle is approximate under a central-difference derivative (never exact 0, 1, 0),
        // so the iterates are pinned to a small neighbourhood instead.
        val epsilon = BigDecimal("0.000001")
        assertEquals(0, BigDecimal.ZERO.compareTo(result.steps[0].x))
        assertTrue(result.steps[1].x.subtract(BigDecimal.ONE).abs().compareTo(epsilon) < 0)
        assertTrue(result.steps[2].x.abs().compareTo(epsilon) < 0)
    }
}
