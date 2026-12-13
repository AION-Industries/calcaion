package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import java.math.BigDecimal
import kotlin.math.pow

/**
 * The screen's integral answer: the value, or `null` when the run refused (budget spent or a
 * probe refused) — and the evaluation count either way, because the count is part of the answer:
 * it is how the user sees how hard the number worked.
 */
internal data class IntegralResult(val value: BigDecimal?, val evaluations: Int)

/**
 * Numerical calculus over a [ScalarProbe] (Phase 5, spec §5): a stated derivative rule, an
 * adaptive-Simpson integral with a hard evaluation budget, and numeric Taylor coefficients.
 * Every method is honest about being numeric — the screen states the step, the count and the
 * degree — and a refusal is a `null`, never a substituted number.
 */
internal object CalculusMath {

    const val MAX_EVALUATIONS = 10_000
    const val MAX_TAYLOR_DEGREE = 10

    val INTEGRAL_TOLERANCE: BigDecimal = BigDecimal("1e-10")

    private const val MAX_DEPTH = 30

    private class BudgetSpent : RuntimeException()
    private class ProbeRefused : RuntimeException()

    /**
     * The central-difference step `1e-6 · max(1, |x|)`. SolverMath differentiates Newton's
     * iterates by the same rule, so this delegates to its one copy rather than drifting from it.
     */
    fun derivativeStep(x: BigDecimal): BigDecimal = SolverMath.derivativeStep(x)

    /** Central difference `(f(x+h) − f(x−h)) / 2h` at [derivativeStep]; `null` if either probe refuses. */
    fun derivative(f: ScalarProbe, x: BigDecimal): BigDecimal? {
        val h = derivativeStep(x)
        return centralDifference(f, x, h)
    }

    /**
     * Adaptive Simpson over `[a, b]` to [INTEGRAL_TOLERANCE]. The budget is checked **before**
     * each probe — a check after descending would be no check at all — and a probe that refuses
     * anywhere refuses the whole integral: a pole inside the interval is a divergent integral,
     * not a number with a hole in it.
     */
    fun integrate(f: ScalarProbe, a: BigDecimal, b: BigDecimal): IntegralResult {
        var evaluations = 0
        fun probe(x: BigDecimal): BigDecimal {
            if (evaluations >= MAX_EVALUATIONS) throw BudgetSpent()
            evaluations++
            return f.at(x) ?: throw ProbeRefused()
        }
        fun simpson(lo: BigDecimal, hi: BigDecimal, flo: BigDecimal, fmid: BigDecimal, fhi: BigDecimal): BigDecimal =
            hi.subtract(lo).multiply(
                flo.add(fmid.multiply(BigDecimal(4))).add(fhi),
            ).divide(BigDecimal(6), ENGINE_CONTEXT)

        fun adapt(
            lo: BigDecimal,
            hi: BigDecimal,
            flo: BigDecimal,
            fmid: BigDecimal,
            fhi: BigDecimal,
            whole: BigDecimal,
            eps: BigDecimal,
            depth: Int,
        ): BigDecimal {
            val mid = lo.add(hi).divide(BigDecimal(2), ENGINE_CONTEXT)
            val leftMid = lo.add(mid).divide(BigDecimal(2), ENGINE_CONTEXT)
            val rightMid = mid.add(hi).divide(BigDecimal(2), ENGINE_CONTEXT)
            val flm = probe(leftMid)
            val frm = probe(rightMid)
            val left = simpson(lo, mid, flo, flm, fmid)
            val right = simpson(mid, hi, fmid, frm, fhi)
            val delta = left.add(right).subtract(whole)
            val toleranceHere = eps.multiply(BigDecimal(15))
            if (depth <= 0 || delta.abs().compareTo(toleranceHere) <= 0) {
                return left.add(right).add(delta.divide(BigDecimal(15), ENGINE_CONTEXT))
            }
            val halfEps = eps.divide(BigDecimal(2), ENGINE_CONTEXT)
            return adapt(lo, mid, flo, flm, fmid, left, halfEps, depth - 1)
                .add(adapt(mid, hi, fmid, frm, fhi, right, halfEps, depth - 1))
        }

        return try {
            val fa = probe(a)
            val fb = probe(b)
            val mid = a.add(b).divide(BigDecimal(2), ENGINE_CONTEXT)
            val fm = probe(mid)
            val whole = simpson(a, b, fa, fm, fb)
            val value = adapt(a, b, fa, fm, fb, whole, INTEGRAL_TOLERANCE, MAX_DEPTH)
            IntegralResult(value, evaluations)
        } catch (_: BudgetSpent) {
            IntegralResult(null, evaluations)
        } catch (_: ProbeRefused) {
            IntegralResult(null, evaluations)
        }
    }

    /**
     * Taylor coefficients `f⁽ᵏ⁾(a)/k!` for `k = 0..degree`, each by numerically differentiating
     * the previous derivative. `null` past [MAX_TAYLOR_DEGREE] or on any refused probe.
     *
     * **The step is not [derivativeStep].** Differentiating a derivative `k` times amplifies the
     * probe's 15-digit rounding by roughly `1/h` per level, so the tiny `1e-6` step that serves
     * a single derivative destroys the third. Each level uses the step that balances that
     * amplification against truncation for its order — `10^(−15/(k+2)) · max(1, |a|)` — and the
     * coefficients are still only numeric, which is why the screen says so beside the polynomial
     * and the degree is capped.
     */
    fun taylorCoefficients(f: ScalarProbe, a: BigDecimal, degree: Int): List<BigDecimal>? {
        if (degree < 0 || degree > MAX_TAYLOR_DEGREE) return null
        val coefficients = mutableListOf(f.at(a) ?: return null)
        var current: ScalarProbe = f
        var factorial = BigDecimal.ONE
        for (k in 1..degree) {
            val previous = current
            val h = taylorStep(k, a)
            val differentiated = ScalarProbe { x -> centralDifference(previous, x, h) }
            val dk = differentiated.at(a) ?: return null
            factorial = factorial.multiply(BigDecimal(k))
            coefficients += dk.divide(factorial, ENGINE_CONTEXT)
            current = differentiated
        }
        return coefficients
    }

    private fun centralDifference(g: ScalarProbe, x: BigDecimal, h: BigDecimal): BigDecimal? {
        val gp = g.at(x.add(h)) ?: return null
        val gm = g.at(x.subtract(h)) ?: return null
        return gp.subtract(gm).divide(h.multiply(BigDecimal(2)), ENGINE_CONTEXT)
    }

    private fun taylorStep(order: Int, a: BigDecimal): BigDecimal {
        val base = BigDecimal.valueOf(10.0.pow(-15.0 / (order + 2)))
        return base.multiply(maxOf(BigDecimal.ONE, a.abs()))
    }
}
