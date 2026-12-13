package com.aion.calculator

import com.aion.calculator.core.ProbabilityMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

class ProbabilityMathTest {

    private fun bd(v: String) = BigDecimal(v)

    private fun assertBd(expected: String, actual: BigDecimal) {
        assertEquals("expected $expected but was $actual", 0, bd(expected).compareTo(actual))
    }

    private fun assertClose(expected: Double, actual: Double, delta: Double = 1e-12) {
        assertEquals("expected $expected but was $actual", expected, actual, delta)
    }

    @Test
    fun `choose matches the small Pascal values`() {
        assertEquals(BigInteger.valueOf(120), ProbabilityMath.choose(10, 3))
        assertEquals(BigInteger.ONE, ProbabilityMath.choose(5, 0))
        assertEquals(BigInteger.ONE, ProbabilityMath.choose(5, 5))
        assertEquals(ProbabilityMath.choose(9, 4), ProbabilityMath.choose(9, 5))
    }

    @Test
    fun `binomial pmf and cdf come from the Pascal row at n equals four`() {
        // Row 1 4 6 4 1 over 2^4: PMF(2) = 6/16 = 0.375; CDF(<=1) = 5/16 = 0.3125.
        val half = bd("0.5")
        assertBd("0.375", ProbabilityMath.binomialPmf(4, half, 2))
        assertBd("0.3125", ProbabilityMath.binomialCdf(4, half, 1))
        assertBd("1", ProbabilityMath.binomialCdf(4, half, 4))
    }

    @Test
    fun `binomial pmfs sum to one over the support`() {
        val p = bd("0.3")
        val total = (0..10).fold(BigDecimal.ZERO) { acc, k -> acc.add(ProbabilityMath.binomialPmf(10, p, k)) }
        assertBd("1", total)
    }

    @Test
    fun `cdf step equals the pmf for binomial and hypergeometric`() {
        val binStep = ProbabilityMath.binomialCdf(8, bd("0.25"), 3)
            .subtract(ProbabilityMath.binomialCdf(8, bd("0.25"), 2))
        assertEquals(0, ProbabilityMath.binomialPmf(8, bd("0.25"), 3).compareTo(binStep))

        // Hypergeometric ratios divide at a stated 40 digits, so the step agrees with the
        // PMF to that precision rather than bit-exactly — the display rounds at 15 anyway.
        val hypStep = ProbabilityMath.hypergeometricCdf(12, 5, 4, 2)
            .subtract(ProbabilityMath.hypergeometricCdf(12, 5, 4, 1))
        val hypGap = ProbabilityMath.hypergeometricPmf(12, 5, 4, 2).subtract(hypStep).abs()
        assertTrue(hypGap.compareTo(bd("1E-30")) < 0)
    }

    @Test
    fun `binomial at p zero and p one is the degenerate point mass`() {
        assertBd("1", ProbabilityMath.binomialPmf(6, bd("0"), 0))
        assertBd("0", ProbabilityMath.binomialPmf(6, bd("0"), 3))
        assertBd("1", ProbabilityMath.binomialPmf(6, bd("1"), 6))
        assertBd("0", ProbabilityMath.binomialPmf(6, bd("1"), 2))
    }

    @Test
    fun `binomial n equals one thousand completes inside the cap`() {
        val pmf = ProbabilityMath.binomialPmf(1000, bd("0.5"), 500)
        // The peak of Bin(1000, 0.5) is about 0.0252.
        assertTrue(pmf.compareTo(BigDecimal.ZERO) > 0)
        assertTrue(pmf.compareTo(bd("0.03")) < 0)
        assertBd("1", ProbabilityMath.binomialCdf(1000, bd("0.5"), 1000))
    }

    @Test
    fun `hypergeometric matches a hand enumeration at N ten K four n three`() {
        // C(10,3)=120 bags. k=2: C(4,2)*C(6,1)=36 -> 0.3.
        // CDF(<=1): (C(6,3) + 4*C(6,2))/120 = (20+60)/120 = 2/3.
        assertBd("0.3", ProbabilityMath.hypergeometricPmf(10, 4, 3, 2))
        assertEquals(
            0,
            bd("0.66666666666667").compareTo(
                ProbabilityMath.hypergeometricCdf(10, 4, 3, 1).setScale(14, RoundingMode.HALF_UP),
            ),
        )
        val total = (0..3).fold(BigDecimal.ZERO) { acc, k ->
            acc.add(ProbabilityMath.hypergeometricPmf(10, 4, 3, k))
        }
        // Counts are exact integers; the one 40-digit division per term leaves the display
        // total at 1 well inside 12 significant digits.
        assertTrue(total.subtract(BigDecimal.ONE).abs().compareTo(bd("1E-30")) < 0)
    }

    @Test
    fun `geometric pmf and cdf are exact decimal powers`() {
        // p = 1/4: PMF(1) = 1/4; PMF(3) = (3/4)^2 * 1/4 = 0.140625;
        // CDF(<=2) = 1 - (3/4)^2 = 0.4375.
        val p = bd("0.25")
        assertBd("0.25", ProbabilityMath.geometricPmf(p, 1))
        assertBd("0.140625", ProbabilityMath.geometricPmf(p, 3))
        assertBd("0.4375", ProbabilityMath.geometricCdf(p, 2))
    }

    @Test
    fun `poisson pmf and cdf match the closed form at lambda three`() {
        // PMF(2) = e^-3 * 3^2 / 2! = 4.5 e^-3; CDF(<=2) = e^-3 (1 + 3 + 4.5) = 8.5 e^-3.
        assertClose(4.5 * Math.exp(-3.0), ProbabilityMath.poissonPmf(3.0, 2), 1e-15)
        assertClose(8.5 * Math.exp(-3.0), ProbabilityMath.poissonCdf(3.0, 2), 1e-15)
    }

    @Test
    fun `poisson at lambda zero is the point mass at zero`() {
        assertClose(1.0, ProbabilityMath.poissonPmf(0.0, 0))
        assertClose(1.0, ProbabilityMath.poissonCdf(0.0, 5))
        assertClose(0.0, ProbabilityMath.poissonPmf(0.0, 3))
    }

    @Test
    fun `poisson cdf step equals the pmf`() {
        val step = ProbabilityMath.poissonCdf(4.0, 3) - ProbabilityMath.poissonCdf(4.0, 2)
        assertClose(ProbabilityMath.poissonPmf(4.0, 3), step, 1e-15)
    }

    @Test
    fun `exponential pdf and cdf match the closed forms`() {
        // lambda = 2, x = 0.5: pdf = 2 e^-1; cdf = 1 - e^-1.
        assertClose(2.0 * Math.exp(-1.0), ProbabilityMath.exponentialPdf(2.0, 0.5), 1e-15)
        assertClose(1.0 - Math.exp(-1.0), ProbabilityMath.exponentialCdf(2.0, 0.5), 1e-15)
        assertClose(0.0, ProbabilityMath.exponentialPdf(2.0, -1.0))
        assertClose(0.0, ProbabilityMath.exponentialCdf(2.0, -1.0))
    }

    @Test
    fun `erf matches the standard table values`() {
        assertClose(0.0, ProbabilityMath.erf(0.0))
        assertClose(0.5204998778130465, ProbabilityMath.erf(0.5))
        assertClose(0.8427007929497149, ProbabilityMath.erf(1.0))
        assertClose(0.9953222650189527, ProbabilityMath.erf(2.0))
        assertClose(-0.8427007929497149, ProbabilityMath.erf(-1.0))
    }

    @Test
    fun `normal cdf matches the standard table and is symmetric`() {
        assertClose(0.5, ProbabilityMath.normalCdf(0.0))
        assertClose(0.9750021048517795, ProbabilityMath.normalCdf(1.96))
        assertClose(0.15865525393145707, ProbabilityMath.normalCdf(-1.0))
        assertClose(1.0, ProbabilityMath.normalCdf(-1.3) + ProbabilityMath.normalCdf(1.3))
    }

    @Test
    fun `normal density at zero is one over root two pi`() {
        assertClose(0.3989422804014327, ProbabilityMath.normalPdfZ(0.0), 1e-15)
    }

    @Test
    fun `bayes on the classic medical test numbers`() {
        // Prevalence 0.01, sensitivity 0.99, false-positive rate 0.05.
        // P(B) = 0.01*0.99 + 0.99*0.05 = 0.0099 + 0.0495 = 0.0594.
        // P(A|B) = 0.0099 / 0.0594 = 1/6.
        val (pb, pab) = ProbabilityMath.bayes(bd("0.01"), bd("0.99"), bd("0.05"))!!
        assertBd("0.0594", pb)
        assertEquals(
            0,
            bd("0.16666666666667").compareTo(pab.setScale(14, RoundingMode.HALF_UP)),
        )
    }

    @Test
    fun `bayes answers null when P of B is zero`() {
        assertEquals(null, ProbabilityMath.bayes(bd("0.3"), bd("0"), bd("0")))
    }

    @Test
    fun `expected value of a three point table matches the hand sums`() {
        // Values 0,1,2 with probs 0.2,0.3,0.5: E = 1.3; E[x^2] = 0.3 + 2 = 2.3;
        // Var = 2.3 - 1.69 = 0.61; SD = sqrt(0.61) at ENGINE_CONTEXT.
        val result = ProbabilityMath.expectation(
            listOf(bd("0"), bd("1"), bd("2")),
            listOf(bd("0.2"), bd("0.3"), bd("0.5")),
        )
        assertBd("1.3", result.mean)
        assertBd("0.61", result.variance)
        assertEquals(
            0,
            bd("0.78102496759067").compareTo(result.sd.setScale(14, RoundingMode.HALF_UP)),
        )
    }

    @Test
    fun `a degenerate one point table has that point as its mean and zero variance`() {
        val result = ProbabilityMath.expectation(listOf(bd("5")), listOf(bd("1")))
        assertBd("5", result.mean)
        assertBd("0", result.variance)
    }
}
