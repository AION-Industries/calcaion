package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/** The mean, variance and standard deviation of a discrete distribution. */
internal data class Expectation(
    val mean: BigDecimal,
    val variance: BigDecimal,
    val sd: BigDecimal,
)

/**
 * Probability arithmetic (Phase 6, spec §5): exact where the mathematics is rational, numerical
 * in `Double` only where it is transcendental — and the core says which, per answer (D-P6-4).
 *
 * **Exact paths.** Binomial and geometric PMF/CDF with decimal p are `BigDecimal` products of
 * exact decimal powers; [choose] is `BigInteger`. Hypergeometric probabilities are ratios of
 * exact `BigInteger` counts, divided once at a stated 40-digit context — the display rounds to
 * 15 significant digits, so the division precision is invisible and the counts stay exact.
 * Bounded-power loops ([powExact]) are called only after the core has checked D-P6-5's caps.
 *
 * **Numerical paths.** Poisson runs the stable recurrence p₀ = e^(−λ), pₖ₊₁ = pₖ·λ/(k+1) — at
 * the capped λ ≤ 100, e^(−λ) stays far inside `Double` range, so no rescaling is needed.
 * Exponential uses its closed forms (`-expm1` for the CDF, so tiny λx keeps its digits).
 * Normal goes through [erf]: the regularized lower incomplete gamma P(½, x²) by series below
 * a+1 and continued fraction above it, with Γ(½) = √π known exactly — accurate to about 12
 * significant digits, which is the sentence the results card carries.
 */
internal object ProbabilityMath {

    /** Binomial n cap (D-P6-5), checked by the core before any power table exists. */
    const val MAX_BINOMIAL_N = 1000

    /** Hypergeometric N cap (D-P6-5). */
    const val MAX_HYPERGEOMETRIC_N = 1000

    /** Poisson lambda cap (D-P6-5): the Double recurrence's honest range. */
    const val MAX_POISSON_LAMBDA = 100.0

    /** The evaluated-point cap for the unbounded supports (D-P6-5): Poisson and Geometric k. */
    const val MAX_K = 10000

    /** The division precision for hypergeometric ratios of exact counts. */
    private val RATIO_CONTEXT = MathContext(40, RoundingMode.HALF_UP)

    private val SQRT_TWO = sqrt(2.0)
    private val INV_SQRT_TWO_PI = 1.0 / sqrt(2.0 * Math.PI)
    private val LN_GAMMA_HALF = 0.5 * ln(Math.PI)

    /** The exact binomial coefficient C(n, k) as [BigInteger], multiplicative with exact divides. */
    fun choose(n: Int, k: Int): BigInteger {
        require(k >= 0 && k <= n) { "choose($n, $k) out of range" }
        val smaller = minOf(k, n - k)
        var result = BigInteger.ONE
        for (i in 1..smaller) {
            result = result
                .multiply(BigInteger.valueOf((n - smaller + i).toLong()))
                .divide(BigInteger.valueOf(i.toLong()))
        }
        return result
    }

    /**
     * An exact decimal power by binary exponentiation (log₂ exponent multiplications, so the
     * capped geometric k = 10000 stays prompt); `0^0` answers 1, as the PMFs require.
     */
    fun powExact(base: BigDecimal, exponent: Int): BigDecimal {
        require(exponent >= 0) { "negative exponent" }
        var result = BigDecimal.ONE
        var factor = base
        var remaining = exponent
        while (remaining > 0) {
            if (remaining and 1 == 1) result = result.multiply(factor)
            remaining = remaining ushr 1
            if (remaining > 0) factor = factor.multiply(factor)
        }
        return result
    }

    /** Binomial PMF: C(n,k)·p^k·q^(n−k), exact in decimal arithmetic. */
    fun binomialPmf(n: Int, p: BigDecimal, k: Int): BigDecimal {
        require(k in 0..n) { "binomial k out of support" }
        return binomialPmf(n, p, powExact(p, k), powExact(BigDecimal.ONE.subtract(p), n - k), k)
    }

    /** Binomial CDF P(X ≤ k): the finite sum of PMFs over precomputed exact power tables. */
    fun binomialCdf(n: Int, p: BigDecimal, k: Int): BigDecimal {
        require(k in 0..n) { "binomial k out of support" }
        val q = BigDecimal.ONE.subtract(p)
        val pPowers = powerTable(p, n)
        val qPowers = powerTable(q, n)
        var total = BigDecimal.ZERO
        for (i in 0..k) {
            total = total.add(binomialPmf(n, p, pPowers[i], qPowers[n - i], i))
        }
        return total
    }

    private fun binomialPmf(
        n: Int,
        @Suppress("UNUSED_PARAMETER") p: BigDecimal,
        pPowK: BigDecimal,
        qPowNK: BigDecimal,
        k: Int,
    ): BigDecimal = BigDecimal(choose(n, k)).multiply(pPowK).multiply(qPowNK)

    private fun powerTable(base: BigDecimal, maxExponent: Int): List<BigDecimal> {
        val table = ArrayList<BigDecimal>(maxExponent + 1)
        var current = BigDecimal.ONE
        table.add(current)
        repeat(maxExponent) {
            current = current.multiply(base)
            table.add(current)
        }
        return table
    }

    /** Hypergeometric PMF: C(K,k)·C(N−K,n−k) / C(N,n) — exact counts, one stated division. */
    fun hypergeometricPmf(bigN: Int, bigK: Int, n: Int, k: Int): BigDecimal {
        val support = hypergeometricSupport(bigN, bigK, n)
        require(k in support) { "hypergeometric k out of support" }
        val numerator = choose(bigK, k).multiply(choose(bigN - bigK, n - k))
        return BigDecimal(numerator).divide(BigDecimal(choose(bigN, n)), RATIO_CONTEXT)
    }

    /** Hypergeometric CDF P(X ≤ k): the finite sum of PMFs over the support's lower range. */
    fun hypergeometricCdf(bigN: Int, bigK: Int, n: Int, k: Int): BigDecimal {
        val support = hypergeometricSupport(bigN, bigK, n)
        require(k in support) { "hypergeometric k out of support" }
        var total = BigDecimal.ZERO
        for (i in support.first..k) {
            total = total.add(hypergeometricPmf(bigN, bigK, n, i))
        }
        return total
    }

    /** The hypergeometric support bounds: max(0, n−(N−K)) to min(n, K). */
    fun hypergeometricSupport(bigN: Int, bigK: Int, n: Int): IntRange =
        maxOf(0, n - (bigN - bigK))..minOf(n, bigK)

    /** Geometric PMF (trials to first success, support {1, 2, …}): q^(k−1)·p, exact. */
    fun geometricPmf(p: BigDecimal, k: Int): BigDecimal {
        require(k >= 1) { "geometric k out of support" }
        return powExact(BigDecimal.ONE.subtract(p), k - 1).multiply(p)
    }

    /** Geometric CDF P(X ≤ k) = 1 − q^k, exact. */
    fun geometricCdf(p: BigDecimal, k: Int): BigDecimal {
        require(k >= 1) { "geometric k out of support" }
        return BigDecimal.ONE.subtract(powExact(BigDecimal.ONE.subtract(p), k))
    }

    /** Poisson PMF by the stable recurrence from p₀ = e^(−λ). λ is the core-checked ≤ 100. */
    fun poissonPmf(lambda: Double, k: Int): Double {
        require(k >= 0) { "poisson k negative" }
        var probability = exp(-lambda)
        repeat(k) { step ->
            probability *= lambda / (step + 1)
        }
        return probability
    }

    /** Poisson CDF P(X ≤ k): the recurrence summed, k+1 bounded terms. */
    fun poissonCdf(lambda: Double, k: Int): Double {
        require(k >= 0) { "poisson k negative" }
        var probability = exp(-lambda)
        var total = probability
        repeat(k) { step ->
            probability *= lambda / (step + 1)
            total += probability
        }
        return total
    }

    /** Exponential density λ·e^(−λx) for x ≥ 0; 0 below the support. */
    fun exponentialPdf(lambda: Double, x: Double): Double =
        if (x < 0.0) 0.0 else lambda * exp(-lambda * x)

    /** Exponential CDF 1 − e^(−λx) via `-expm1`, so a tiny λx keeps its significant digits. */
    fun exponentialCdf(lambda: Double, x: Double): Double =
        if (x < 0.0) 0.0 else -Math.expm1(-lambda * x)

    /** The standard normal density at z. */
    fun normalPdfZ(z: Double): Double = INV_SQRT_TWO_PI * exp(-0.5 * z * z)

    /** The standard normal CDF Φ(z) = ½·erfc(−z/√2) — the erfc form keeps the left tail honest. */
    fun normalCdf(z: Double): Double = 0.5 * erfc(-z / SQRT_TWO)

    /** The error function: erf(x) = sign(x)·P(½, x²) through the incomplete gamma below. */
    fun erf(x: Double): Double {
        if (x == 0.0) return 0.0
        val lower = regularizedLowerGammaHalf(x * x)
        return if (x > 0.0) lower else -lower
    }

    /** The complementary error function: erfc(x) = Q(½, x²) for x ≥ 0, 2 − Q(½, x²) below. */
    fun erfc(x: Double): Double {
        val upper = regularizedUpperGammaHalf(x * x)
        return if (x >= 0.0) upper else 2.0 - upper
    }

    /**
     * P(½, x) for x ≥ 0: the power series where x < a+1 (a = ½), the continued fraction for Q
     * above it — the Numerical Recipes split, with Γ(½) = √π in place of a Lanczos sum. Past
     * x ≈ 750 the upper tail underflows `Double` entirely and P answers 1.
     */
    private fun regularizedLowerGammaHalf(x: Double): Double {
        if (x == 0.0) return 0.0
        if (x > 750.0) return 1.0
        return if (x < 1.5) {
            gammaSeriesHalf(x)
        } else {
            1.0 - gammaContinuedFractionHalf(x)
        }
    }

    /** Q(½, x) = 1 − P(½, x), computed on whichever side keeps its digits. */
    private fun regularizedUpperGammaHalf(x: Double): Double {
        if (x == 0.0) return 1.0
        if (x > 750.0) return 0.0
        return if (x < 1.5) {
            1.0 - gammaSeriesHalf(x)
        } else {
            gammaContinuedFractionHalf(x)
        }
    }

    /** The incomplete-gamma series: P(a, x) = e^(−x + a·ln x − lnΓa)·Σ xⁿ/(a(a+1)…(a+n)). */
    private fun gammaSeriesHalf(x: Double): Double {
        var ap = 0.5
        var sum = 1.0 / 0.5
        var term = sum
        repeat(1000) {
            ap += 1.0
            term *= x / ap
            sum += term
            if (abs(term) < abs(sum) * 1e-15) return sum * exp(-x + 0.5 * ln(x) - LN_GAMMA_HALF)
        }
        return sum * exp(-x + 0.5 * ln(x) - LN_GAMMA_HALF)
    }

    /** The modified Lentz continued fraction for Q(a, x), valid above x = a+1. */
    private fun gammaContinuedFractionHalf(x: Double): Double {
        val tiny = 1e-300
        var b = x + 1.0 - 0.5
        var c = 1.0 / tiny
        var d = 1.0 / b
        var h = d
        for (i in 1..1000) {
            val an = -i * (i - 0.5)
            b += 2.0
            d = an * d + b
            if (abs(d) < tiny) d = tiny
            c = b + an / c
            if (abs(c) < tiny) c = tiny
            d = 1.0 / d
            val delta = d * c
            h *= delta
            if (abs(delta - 1.0) < 1e-15) break
        }
        return exp(-x + 0.5 * ln(x) - LN_GAMMA_HALF) * h
    }

    /**
     * Two-hypothesis Bayes (D-P6-6): P(B) = P(A)·P(B|A) + (1−P(A))·P(B|¬A), then
     * P(A|B) = P(A)·P(B|A)/P(B). Returns `(P(B), P(A|B))`, or `null` when P(B) = 0 — the
     * core refuses that division in its own sentence rather than dressing it as a number.
     */
    fun bayes(pa: BigDecimal, pbGivenA: BigDecimal, pbGivenNotA: BigDecimal): Pair<BigDecimal, BigDecimal>? {
        val joint = pa.multiply(pbGivenA)
        val pb = joint.add(BigDecimal.ONE.subtract(pa).multiply(pbGivenNotA))
        if (pb.compareTo(BigDecimal.ZERO) == 0) return null
        return pb to joint.divide(pb, ENGINE_CONTEXT)
    }

    /**
     * E[X], Var(X) and SD(X) of a discrete table whose probabilities the core has already
     * checked sum to exactly 1. Variance is the two-pass Σ p·(x−E[X])², so it cannot go
     * negative to rounding; a one-point table answers that point with variance exactly 0.
     */
    fun expectation(values: List<BigDecimal>, probabilities: List<BigDecimal>): Expectation {
        require(values.isNotEmpty() && values.size == probabilities.size) { "table shape" }
        var mean = BigDecimal.ZERO
        for (i in values.indices) {
            mean = mean.add(values[i].multiply(probabilities[i]))
        }
        var variance = BigDecimal.ZERO
        for (i in values.indices) {
            val deviation = values[i].subtract(mean)
            variance = variance.add(probabilities[i].multiply(deviation.multiply(deviation)))
        }
        return Expectation(mean, variance, variance.sqrtRounded(ENGINE_CONTEXT))
    }
}
