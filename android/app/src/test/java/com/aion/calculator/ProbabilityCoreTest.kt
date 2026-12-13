package com.aion.calculator

import com.aion.calculator.core.AnswerRow
import com.aion.calculator.core.Distribution
import com.aion.calculator.core.NormalInput
import com.aion.calculator.core.PROBABILITY_BIG_N_CAP_REFUSAL
import com.aion.calculator.core.PROBABILITY_BINOMIAL_K_REFUSAL
import com.aion.calculator.core.PROBABILITY_COND_IMPOSSIBLE_REFUSAL
import com.aion.calculator.core.PROBABILITY_COND_PA_ZERO_REFUSAL
import com.aion.calculator.core.PROBABILITY_COND_PB_ZERO_REFUSAL
import com.aion.calculator.core.PROBABILITY_EV_RANGE_REFUSAL
import com.aion.calculator.core.PROBABILITY_GEOMETRIC_P_REFUSAL
import com.aion.calculator.core.PROBABILITY_K_CAP_REFUSAL
import com.aion.calculator.core.PROBABILITY_K_EXCEEDS_N_REFUSAL
import com.aion.calculator.core.PROBABILITY_K_MIN_REFUSAL
import com.aion.calculator.core.PROBABILITY_LAMBDA_CAP_REFUSAL
import com.aion.calculator.core.PROBABILITY_LAMBDA_NEGATIVE_REFUSAL
import com.aion.calculator.core.PROBABILITY_LAMBDA_POSITIVE_REFUSAL
import com.aion.calculator.core.PROBABILITY_N_CAP_REFUSAL
import com.aion.calculator.core.PROBABILITY_N_EXCEEDS_BIG_N_REFUSAL
import com.aion.calculator.core.PROBABILITY_P_REFUSAL
import com.aion.calculator.core.PROBABILITY_RANGE_REFUSAL
import com.aion.calculator.core.PROBABILITY_SIGMA_REFUSAL
import com.aion.calculator.core.ProbabilityAction
import com.aion.calculator.core.ProbabilityCore
import com.aion.calculator.core.ProbabilityField
import com.aion.calculator.core.ProbabilityMode
import com.aion.calculator.core.ProbabilityTool
import com.aion.calculator.core.ProbabilityUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import kotlin.math.abs

class ProbabilityCoreTest {

    private fun rowValue(rows: List<AnswerRow>, label: String): String =
        rows.firstOrNull { it.label == label }?.value
            ?: error("no row labelled $label in ${rows.map { it.label }}")

    private fun rowDecimal(rows: List<AnswerRow>, label: String): BigDecimal =
        BigDecimal(rowValue(rows, label))

    private fun assertClose(expected: Double, actual: BigDecimal, delta: Double) {
        val gap = abs(expected - actual.toDouble())
        assertTrue("expected $expected but was $actual", gap <= delta)
    }

    private fun answers(state: ProbabilityUiState) = ProbabilityCore.answers(state)

    // -- Binomial ----------------------------------------------------------------

    @Test
    fun `binomial rows come from the Pascal row`() {
        // n=4, p=1/2, k=2: PMF = 6/16 = 0.375; CDF(<=2) = (1+4+6)/16 = 0.6875; mean 2, var 1.
        val result = answers(ProbabilityUiState(nText = "4", pText = "0.5", kText = "2"))
        assertNull(result.refusal)
        assertFalse(result.numerical)
        assertEquals("0.375", rowValue(result.rows, "P(X = 2)"))
        assertEquals("0.6875", rowValue(result.rows, "P(X <= 2)"))
        assertEquals("2", rowValue(result.rows, "Mean (np)"))
        assertEquals("1", rowValue(result.rows, "Variance (npq)"))
    }

    @Test
    fun `binomial p outside zero to one refuses in one sentence`() {
        val result = answers(ProbabilityUiState(nText = "4", pText = "1.5", kText = "2"))
        assertEquals(PROBABILITY_P_REFUSAL, result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `binomial n past the cap refuses before any loop`() {
        val result = answers(ProbabilityUiState(nText = "1001", pText = "0.5", kText = "2"))
        assertEquals(PROBABILITY_N_CAP_REFUSAL, result.refusal)
    }

    @Test
    fun `a huge typed n refuses at the cap instead of overflowing`() {
        val result = answers(ProbabilityUiState(nText = "999999999999999999999999", pText = "0.5", kText = "2"))
        assertEquals(PROBABILITY_N_CAP_REFUSAL, result.refusal)
    }

    @Test
    fun `binomial k above n refuses naming the support`() {
        val result = answers(ProbabilityUiState(nText = "4", pText = "0.5", kText = "5"))
        assertEquals(PROBABILITY_BINOMIAL_K_REFUSAL, result.refusal)
    }

    @Test
    fun `a fractional k refuses as not a whole number`() {
        val result = answers(ProbabilityUiState(nText = "4", pText = "0.5", kText = "2.5"))
        assertEquals("k must be a whole number", result.refusal)
    }

    @Test
    fun `a k past the Int range refuses in the support sentence, never wrapped`() {
        val result = answers(ProbabilityUiState(nText = "4", pText = "0.5", kText = "99999999999999999999"))
        assertEquals(PROBABILITY_BINOMIAL_K_REFUSAL, result.refusal)
    }

    @Test
    fun `binomial at p zero answers the degenerate point mass`() {
        val result = answers(ProbabilityUiState(nText = "6", pText = "0", kText = "0"))
        assertNull(result.refusal)
        assertEquals("1", rowValue(result.rows, "P(X = 0)"))
        assertEquals("0", rowValue(result.rows, "Mean (np)"))
    }

    // -- Poisson ---------------------------------------------------------------

    @Test
    fun `poisson rows are numerical and match the closed form`() {
        // lambda=3, k=2: PMF = 4.5 e^-3; CDF(<=2) = 8.5 e^-3; mean = variance = 3.
        val result = answers(
            ProbabilityUiState(distribution = Distribution.POISSON, lambdaText = "3", kText = "2"),
        )
        assertNull(result.refusal)
        assertTrue(result.numerical)
        assertClose(4.5 * Math.exp(-3.0), rowDecimal(result.rows, "P(X = 2)"), 1e-12)
        assertClose(8.5 * Math.exp(-3.0), rowDecimal(result.rows, "P(X <= 2)"), 1e-12)
        assertEquals("3", rowValue(result.rows, "Mean (lambda)"))
        assertEquals("3", rowValue(result.rows, "Variance (lambda)"))
    }

    @Test
    fun `poisson lambda past the cap and below zero each refuse`() {
        val capped = answers(
            ProbabilityUiState(distribution = Distribution.POISSON, lambdaText = "101", kText = "2"),
        )
        assertEquals(PROBABILITY_LAMBDA_CAP_REFUSAL, capped.refusal)
        val negative = answers(
            ProbabilityUiState(distribution = Distribution.POISSON, lambdaText = "-1", kText = "2"),
        )
        assertEquals(PROBABILITY_LAMBDA_NEGATIVE_REFUSAL, negative.refusal)
    }

    @Test
    fun `poisson k past its cap refuses before the recurrence runs`() {
        val result = answers(
            ProbabilityUiState(distribution = Distribution.POISSON, lambdaText = "3", kText = "10001"),
        )
        assertEquals(PROBABILITY_K_CAP_REFUSAL, result.refusal)
    }

    // -- Normal ------------------------------------------------------------------

    @Test
    fun `normal from x answers z Phi and the density`() {
        // mu=0, sigma=1, x=1.96: z = 1.96, Phi = 0.9750021048517795 (standard table),
        // density = exp(-1.9208)/sqrt(2pi) = 0.05844094433345146.
        val result = answers(
            ProbabilityUiState(
                distribution = Distribution.NORMAL,
                muText = "0", sigmaText = "1", valueText = "1.96",
            ),
        )
        assertNull(result.refusal)
        assertTrue(result.numerical)
        assertEquals("1.96", rowValue(result.rows, "z"))
        assertClose(0.9750021048517795, rowDecimal(result.rows, "Phi(z)"), 1e-12)
        assertClose(0.05844094433345146, rowDecimal(result.rows, "Density at x"), 1e-12)
    }

    @Test
    fun `normal from z answers x by the inverse map`() {
        // mu=10, sigma=2, z=1.5: x = 10 + 1.5*2 = 13; Phi(1.5) = 0.9331927987311419.
        val result = answers(
            ProbabilityUiState(
                distribution = Distribution.NORMAL,
                normalInput = NormalInput.Z,
                muText = "10", sigmaText = "2", valueText = "1.5",
            ),
        )
        assertNull(result.refusal)
        assertEquals("13", rowValue(result.rows, "x"))
        assertClose(0.9331927987311419, rowDecimal(result.rows, "Phi(z)"), 1e-12)
    }

    @Test
    fun `normal x to z to x round-trips through the core`() {
        // mu=5, sigma=2, x=9 -> z = 2; entering z=2 must answer x = 9 back (spec §5.3).
        val forward = answers(
            ProbabilityUiState(
                distribution = Distribution.NORMAL,
                muText = "5", sigmaText = "2", valueText = "9",
            ),
        )
        assertEquals("2", rowValue(forward.rows, "z"))
        val back = answers(
            ProbabilityUiState(
                distribution = Distribution.NORMAL,
                normalInput = NormalInput.Z,
                muText = "5", sigmaText = "2", valueText = "2",
            ),
        )
        assertEquals("9", rowValue(back.rows, "x"))
        assertEquals(rowValue(forward.rows, "Phi(z)"), rowValue(back.rows, "Phi(z)"))
    }

    @Test
    fun `sigma at or below zero refuses`() {
        val zero = answers(
            ProbabilityUiState(distribution = Distribution.NORMAL, muText = "0", sigmaText = "0", valueText = "1"),
        )
        assertEquals(PROBABILITY_SIGMA_REFUSAL, zero.refusal)
        val negative = answers(
            ProbabilityUiState(distribution = Distribution.NORMAL, muText = "0", sigmaText = "-2", valueText = "1"),
        )
        assertEquals(PROBABILITY_SIGMA_REFUSAL, negative.refusal)
    }

    // -- Exponential -------------------------------------------------------------

    @Test
    fun `exponential rows match the closed forms and are numerical`() {
        // lambda=2, x=0.5: density = 2 e^-1, CDF = 1 - e^-1, mean = 1/2.
        val result = answers(
            ProbabilityUiState(distribution = Distribution.EXPONENTIAL, lambdaText = "2", valueText = "0.5"),
        )
        assertNull(result.refusal)
        assertTrue(result.numerical)
        assertClose(2.0 * Math.exp(-1.0), rowDecimal(result.rows, "Density at x = 0.5"), 1e-12)
        assertClose(1.0 - Math.exp(-1.0), rowDecimal(result.rows, "P(X <= 0.5)"), 1e-12)
        assertEquals("0.5", rowValue(result.rows, "Mean (1/lambda)"))
    }

    @Test
    fun `exponential lambda must be positive`() {
        val zero = answers(
            ProbabilityUiState(distribution = Distribution.EXPONENTIAL, lambdaText = "0", valueText = "1"),
        )
        assertEquals(PROBABILITY_LAMBDA_POSITIVE_REFUSAL, zero.refusal)
        val negative = answers(
            ProbabilityUiState(distribution = Distribution.EXPONENTIAL, lambdaText = "-3", valueText = "1"),
        )
        assertEquals(PROBABILITY_LAMBDA_POSITIVE_REFUSAL, negative.refusal)
    }

    @Test
    fun `exponential beyond Double range refuses instead of printing Infinity`() {
        val result = answers(
            ProbabilityUiState(distribution = Distribution.EXPONENTIAL, lambdaText = "1E+400", valueText = "1"),
        )
        assertEquals(PROBABILITY_RANGE_REFUSAL, result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `exponential below the support answers zero density and zero cdf`() {
        val result = answers(
            ProbabilityUiState(distribution = Distribution.EXPONENTIAL, lambdaText = "2", valueText = "-1"),
        )
        assertNull(result.refusal)
        assertEquals("0", rowValue(result.rows, "Density at x = -1"))
        assertEquals("0", rowValue(result.rows, "P(X <= -1)"))
    }

    // -- Geometric ---------------------------------------------------------------

    @Test
    fun `geometric rows are exact decimal powers`() {
        // p=1/4, k=3: PMF = (3/4)^2 * 1/4 = 0.140625; CDF(<=3) = 1 - (3/4)^3 = 0.578125; mean 4.
        val result = answers(
            ProbabilityUiState(distribution = Distribution.GEOMETRIC, pText = "0.25", kText = "3"),
        )
        assertNull(result.refusal)
        assertFalse(result.numerical)
        assertEquals("0.140625", rowValue(result.rows, "P(X = 3)"))
        assertEquals("0.578125", rowValue(result.rows, "P(X <= 3)"))
        assertEquals("4", rowValue(result.rows, "Mean (1/p)"))
    }

    @Test
    fun `geometric p zero refuses, k zero refuses, k past the cap refuses`() {
        val zeroP = answers(
            ProbabilityUiState(distribution = Distribution.GEOMETRIC, pText = "0", kText = "3"),
        )
        assertEquals(PROBABILITY_GEOMETRIC_P_REFUSAL, zeroP.refusal)
        val zeroK = answers(
            ProbabilityUiState(distribution = Distribution.GEOMETRIC, pText = "0.25", kText = "0"),
        )
        assertEquals(PROBABILITY_K_MIN_REFUSAL, zeroK.refusal)
        val cappedK = answers(
            ProbabilityUiState(distribution = Distribution.GEOMETRIC, pText = "0.25", kText = "10001"),
        )
        assertEquals(PROBABILITY_K_CAP_REFUSAL, cappedK.refusal)
    }

    // -- Hypergeometric ------------------------------------------------------------

    @Test
    fun `hypergeometric rows come from the hand enumeration`() {
        // N=10, K=4, n=3: C(10,3)=120 bags; PMF(2) = C(4,2)C(6,1)/120 = 36/120 = 0.3;
        // CDF(<=2) = (20+60+36)/120 = 116/120; mean = 3*4/10 = 1.2.
        val result = answers(
            ProbabilityUiState(
                distribution = Distribution.HYPERGEOMETRIC,
                bigNText = "10", bigKText = "4", nText = "3", kText = "2",
            ),
        )
        assertNull(result.refusal)
        assertFalse(result.numerical)
        assertEquals("0.3", rowValue(result.rows, "P(X = 2)"))
        assertClose(116.0 / 120.0, rowDecimal(result.rows, "P(X <= 2)"), 1e-12)
        assertEquals("1.2", rowValue(result.rows, "Mean (nK/N)"))
    }

    @Test
    fun `hypergeometric domain refusals each speak once`() {
        val base = ProbabilityUiState(
            distribution = Distribution.HYPERGEOMETRIC,
            bigNText = "10", bigKText = "4", nText = "3", kText = "2",
        )
        assertEquals(
            PROBABILITY_K_EXCEEDS_N_REFUSAL,
            answers(base.copy(bigKText = "11")).refusal,
        )
        assertEquals(
            PROBABILITY_N_EXCEEDS_BIG_N_REFUSAL,
            answers(base.copy(nText = "11")).refusal,
        )
        assertEquals(
            PROBABILITY_BIG_N_CAP_REFUSAL,
            answers(base.copy(bigNText = "1001")).refusal,
        )
        // Support here is 0..3, so k=4 names both bounds.
        assertEquals(
            "k must be between 0 and 3",
            answers(base.copy(kText = "4")).refusal,
        )
    }

    // -- Tools: conditional ---------------------------------------------------------

    @Test
    fun `conditional answers both directions from the intersection`() {
        // P(A)=0.4, P(B)=0.5, P(A and B)=0.2: P(A|B) = 0.2/0.5 = 0.4; P(B|A) = 0.2/0.4 = 0.5.
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.CONDITIONAL,
                condPaText = "0.4", condPbText = "0.5", condPabText = "0.2",
            ),
        )
        assertNull(result.refusal)
        assertEquals("0.4", rowValue(result.rows, "P(A|B)"))
        assertEquals("0.5", rowValue(result.rows, "P(B|A)"))
    }

    @Test
    fun `conditional refuses a zero denominator in its own sentence`() {
        val pbZero = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.CONDITIONAL,
                condPaText = "0.4", condPbText = "0", condPabText = "0",
            ),
        )
        assertEquals(PROBABILITY_COND_PB_ZERO_REFUSAL, pbZero.refusal)
        val paZero = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.CONDITIONAL,
                condPaText = "0", condPbText = "0.5", condPabText = "0",
            ),
        )
        assertEquals(PROBABILITY_COND_PA_ZERO_REFUSAL, paZero.refusal)
    }

    @Test
    fun `an intersection larger than its events refuses as impossible`() {
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.CONDITIONAL,
                condPaText = "0.2", condPbText = "0.5", condPabText = "0.3",
            ),
        )
        assertEquals(PROBABILITY_COND_IMPOSSIBLE_REFUSAL, result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    // -- Tools: Bayes ---------------------------------------------------------------

    @Test
    fun `bayes on the classic medical test numbers`() {
        // P(A)=0.01, P(B|A)=0.99, P(B|not A)=0.05: P(B) = 0.0099 + 0.0495 = 0.0594;
        // P(A|B) = 0.0099/0.0594 = 1/6; the not-A row shows 1 - P(A) = 0.99.
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.BAYES,
                bayesPaText = "0.01", bayesPbaText = "0.99", bayesPnotbaText = "0.05",
            ),
        )
        assertNull(result.refusal)
        assertEquals("0.99", rowValue(result.rows, "1 - P(A)"))
        assertEquals("0.0594", rowValue(result.rows, "P(B)"))
        assertClose(1.0 / 6.0, rowDecimal(result.rows, "P(A|B)"), 1e-12)
    }

    @Test
    fun `bayes refuses when P of B would be zero`() {
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.BAYES,
                bayesPaText = "0.3", bayesPbaText = "0", bayesPnotbaText = "0",
            ),
        )
        assertEquals(PROBABILITY_COND_PB_ZERO_REFUSAL, result.refusal)
    }

    @Test
    fun `a bayes field outside zero to one refuses naming the field`() {
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.BAYES,
                bayesPaText = "1.5", bayesPbaText = "0.9", bayesPnotbaText = "0.1",
            ),
        )
        assertEquals("P(A) must be between 0 and 1", result.refusal)
    }

    // -- Tools: expected value --------------------------------------------------------

    @Test
    fun `expected value rows come from the hand sums`() {
        // (0,0.2) (1,0.3) (2,0.5): E = 1.3; E[x^2] = 2.3; Var = 2.3 - 1.69 = 0.61.
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.EXPECTED_VALUE,
                evTableText = "(0, 0.2), (1, 0.3), (2, 0.5)",
            ),
        )
        assertNull(result.refusal)
        assertFalse(result.numerical)
        assertEquals("1.3", rowValue(result.rows, "E[X]"))
        assertEquals("0.61", rowValue(result.rows, "Var(X)"))
        assertClose(Math.sqrt(0.61), rowDecimal(result.rows, "SD(X)"), 1e-12)
    }

    @Test
    fun `probabilities not summing to one refuse stating the actual sum`() {
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.EXPECTED_VALUE,
                evTableText = "(0, 0.2), (1, 0.3), (2, 0.4)",
            ),
        )
        assertEquals("Probabilities sum to 0.9, not 1", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `a probability past one refuses the table before the sum is judged`() {
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.EXPECTED_VALUE,
                evTableText = "(0, 1.2), (1, -0.2)",
            ),
        )
        assertEquals(PROBABILITY_EV_RANGE_REFUSAL, result.refusal)
    }

    @Test
    fun `a malformed expected value table refuses naming the pair`() {
        val result = answers(
            ProbabilityUiState(
                mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.EXPECTED_VALUE,
                evTableText = "(0, 0.5), (1, x)",
            ),
        )
        assertEquals("\"(1, x)\" is not a pair of numbers", result.refusal)
    }

    // -- Silence, numerical flag, reduce ----------------------------------------------

    @Test
    fun `blank parameters are silence in every mode`() {
        val binomial = answers(ProbabilityUiState())
        assertTrue(binomial.rows.isEmpty())
        assertNull(binomial.refusal)
        val tools = answers(ProbabilityUiState(mode = ProbabilityMode.TOOLS))
        assertTrue(tools.rows.isEmpty())
        assertNull(tools.refusal)
        val ev = answers(
            ProbabilityUiState(mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.EXPECTED_VALUE),
        )
        assertTrue(ev.rows.isEmpty())
        assertNull(ev.refusal)
    }

    @Test
    fun `the numerical flag is true exactly for poisson exponential and normal`() {
        fun flag(distribution: Distribution, state: ProbabilityUiState) =
            answers(state.copy(distribution = distribution)).numerical

        assertFalse(flag(Distribution.BINOMIAL, ProbabilityUiState(nText = "4", pText = "0.5", kText = "2")))
        assertTrue(flag(Distribution.POISSON, ProbabilityUiState(lambdaText = "3", kText = "2")))
        assertTrue(
            flag(
                Distribution.NORMAL,
                ProbabilityUiState(muText = "0", sigmaText = "1", valueText = "0"),
            ),
        )
        assertTrue(flag(Distribution.EXPONENTIAL, ProbabilityUiState(lambdaText = "2", valueText = "1")))
        assertFalse(flag(Distribution.GEOMETRIC, ProbabilityUiState(pText = "0.5", kText = "2")))
        assertFalse(
            flag(
                Distribution.HYPERGEOMETRIC,
                ProbabilityUiState(bigNText = "10", bigKText = "4", nText = "3", kText = "1"),
            ),
        )
        // Tools are exact: even a refused Bayes answer carries no numerical claim.
        assertFalse(
            answers(ProbabilityUiState(mode = ProbabilityMode.TOOLS, tool = ProbabilityTool.BAYES)).numerical,
        )
    }

    @Test
    fun `reduce sets every kind of field and chip`() {
        var state = ProbabilityUiState()
        state = ProbabilityCore.reduce(state, ProbabilityAction.SetText(ProbabilityField.LAMBDA, "3"))
        assertEquals("3", state.lambdaText)
        state = ProbabilityCore.reduce(state, ProbabilityAction.SetDistribution(Distribution.POISSON))
        assertEquals(Distribution.POISSON, state.distribution)
        state = ProbabilityCore.reduce(state, ProbabilityAction.SetMode(ProbabilityMode.TOOLS))
        assertEquals(ProbabilityMode.TOOLS, state.mode)
        state = ProbabilityCore.reduce(state, ProbabilityAction.SetTool(ProbabilityTool.BAYES))
        assertEquals(ProbabilityTool.BAYES, state.tool)
        state = ProbabilityCore.reduce(state, ProbabilityAction.SetNormalInput(NormalInput.Z))
        assertEquals(NormalInput.Z, state.normalInput)
        state = ProbabilityCore.reduce(state, ProbabilityAction.FocusField(ProbabilityField.K))
        assertEquals(ProbabilityField.K, state.focused)
        state = ProbabilityCore.reduce(state, ProbabilityAction.SetText(ProbabilityField.BAYES_PA, "0.01"))
        assertEquals("0.01", state.bayesPaText)
    }
}
