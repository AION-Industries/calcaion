package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import com.aion.calculator.core.engine.NumberFormatter
import java.math.BigDecimal
import java.math.BigInteger

/** Distributions mode or tools mode — the screen's top-level toggle (§5.2). */
internal enum class ProbabilityMode {
    DISTRIBUTIONS, TOOLS,
}

/** The six distributions, in the chip row's order (§5.1). */
internal enum class Distribution {
    BINOMIAL, POISSON, NORMAL, EXPONENTIAL, GEOMETRIC, HYPERGEOMETRIC,
}

/** The three probability tools (§5.2). */
internal enum class ProbabilityTool {
    CONDITIONAL, BAYES, EXPECTED_VALUE,
}

/** Whether the normal's evaluated field holds an x or a z (§5.3). */
internal enum class NormalInput {
    X, Z,
}

/**
 * Which of the probability screen's fields a tap or a typed text is aimed at: the fifteen
 * keypad parameters, plus [EV_TABLE], the typed expected-value table (D-P6-2) — the
 * Statistics retinue (DATA/POINTS) restated for this screen's one typed field.
 */
internal enum class ProbabilityField {
    N, P, K, LAMBDA, MU, SIGMA, VALUE, BIG_N, BIG_K,
    COND_PA, COND_PB, COND_PAB, BAYES_PA, BAYES_PBA, BAYES_PNOTBA, EV_TABLE,
}

/**
 * The probability screen's whole state (Phase 6): the mode, the selected distribution or tool,
 * and every parameter as typed text — shared texts where distributions share a parameter's
 * meaning (`n`, `p`, `k`, `lambda`), one text per tool field. Answers are derived on read by
 * [ProbabilityCore.answers], never stored; the ViewModel persists the texts (D-P6-8).
 */
internal data class ProbabilityUiState(
    val mode: ProbabilityMode = ProbabilityMode.DISTRIBUTIONS,
    val distribution: Distribution = Distribution.BINOMIAL,
    val tool: ProbabilityTool = ProbabilityTool.CONDITIONAL,
    val normalInput: NormalInput = NormalInput.X,
    val nText: String = "",
    val pText: String = "",
    val kText: String = "",
    val lambdaText: String = "",
    val muText: String = "",
    val sigmaText: String = "",
    val valueText: String = "",
    val bigNText: String = "",
    val bigKText: String = "",
    val condPaText: String = "",
    val condPbText: String = "",
    val condPabText: String = "",
    val bayesPaText: String = "",
    val bayesPbaText: String = "",
    val bayesPnotbaText: String = "",
    val evTableText: String = "",
    val focused: ProbabilityField = ProbabilityField.N,
)

/** What the probability screen can be told, and nothing else. */
internal sealed interface ProbabilityAction {
    /** Typed or keypad text for a field, taken as-is — [ProbabilityCore.answers] judges it on read. */
    data class SetText(val field: ProbabilityField, val text: String) : ProbabilityAction

    /** A tap on a field card: focus moves there. */
    data class FocusField(val field: ProbabilityField) : ProbabilityAction

    /** The Distributions/Tools toggle. */
    data class SetMode(val mode: ProbabilityMode) : ProbabilityAction

    /** A distribution chip. */
    data class SetDistribution(val distribution: Distribution) : ProbabilityAction

    /** A tool chip. */
    data class SetTool(val tool: ProbabilityTool) : ProbabilityAction

    /** The normal's value-or-z toggle (§5.3). */
    data class SetNormalInput(val input: NormalInput) : ProbabilityAction
}

/**
 * Everything the probability screen can show: the answer rows, at most one refusal sentence,
 * and whether the answers are numerical (D-P6-4) — the flag that puts the accuracy sentence
 * on the results card. Blank or half-typed parameters answer empty rows with no refusal:
 * silence, exactly as blank fields are silent elsewhere (§5.1).
 */
internal data class ProbabilityAnswers(
    val rows: List<AnswerRow>,
    val refusal: String?,
    val numerical: Boolean,
)

/** The accuracy sentence a transcendental answer carries on screen (D-P6-4), verbatim. */
internal const val PROBABILITY_NUMERICAL_NOTE =
    "Numerical - accurate to about 12 significant digits; exact forms are shown exact."

/** The refusal sentences, as constants beside the answers so screen and tests pin one copy. */
internal const val PROBABILITY_P_REFUSAL = "p must be between 0 and 1"
internal const val PROBABILITY_GEOMETRIC_P_REFUSAL = "Geometric p must be greater than 0"
internal const val PROBABILITY_SIGMA_REFUSAL = "sigma must be greater than 0"
internal const val PROBABILITY_LAMBDA_NEGATIVE_REFUSAL = "lambda cannot be negative"
internal const val PROBABILITY_LAMBDA_POSITIVE_REFUSAL = "lambda must be greater than 0"
internal const val PROBABILITY_N_CAP_REFUSAL = "n is capped at 1000"
internal const val PROBABILITY_BIG_N_CAP_REFUSAL = "N is capped at 1000"
internal const val PROBABILITY_LAMBDA_CAP_REFUSAL = "lambda is capped at 100"
internal const val PROBABILITY_K_CAP_REFUSAL = "k is capped at 10000"
internal const val PROBABILITY_K_NEGATIVE_REFUSAL = "k cannot be negative"
internal const val PROBABILITY_N_NEGATIVE_REFUSAL = "n cannot be negative"
internal const val PROBABILITY_K_MIN_REFUSAL = "k must be at least 1"
internal const val PROBABILITY_BINOMIAL_K_REFUSAL = "k must be between 0 and n"
internal const val PROBABILITY_K_EXCEEDS_N_REFUSAL = "K cannot exceed N"
internal const val PROBABILITY_N_EXCEEDS_BIG_N_REFUSAL = "n cannot exceed N"
internal const val PROBABILITY_BIG_N_POSITIVE_REFUSAL = "N must be greater than 0"
internal const val PROBABILITY_COND_PB_ZERO_REFUSAL = "P(B) is zero, so P(A|B) does not exist"
internal const val PROBABILITY_COND_PA_ZERO_REFUSAL = "P(A) is zero, so P(B|A) does not exist"
internal const val PROBABILITY_COND_IMPOSSIBLE_REFUSAL = "P(A and B) cannot exceed P(A) or P(B)"
internal const val PROBABILITY_BIG_N_NEGATIVE_REFUSAL = "N cannot be negative"
internal const val PROBABILITY_BIG_K_NEGATIVE_REFUSAL = "K cannot be negative"
internal const val PROBABILITY_EV_RANGE_REFUSAL = "Probabilities must be between 0 and 1"
internal const val PROBABILITY_RANGE_REFUSAL = "Values are outside the computable range"

/** The parameter names refusals speak in, spelled as the screen captions them. */
private const val NAME_N = "n"
private const val NAME_K = "k"
private const val NAME_BIG_N = "N"
private const val NAME_BIG_K = "K"

/**
 * The probability tools as one function of `(state, action)` plus a live reading of the answers.
 *
 * **Stateless, like [FinancialCore] — an `object` with no context and no container field**
 * (D-P6-7): exact counts are `BigInteger` in [ProbabilityMath], transcendental forms are
 * `Double` there, and everything renders through [NumberFormatter] here.
 *
 * **Validation order is parse → domain → caps → math.** A field that does not parse yet
 * (blank, half-typed) withholds its answers silently; a parsed field outside its domain
 * refuses in its own sentence; every cap (D-P6-5) is checked before the math that would loop
 * — binomial `n`, hypergeometric `N`, Poisson `lambda`, and the evaluated `k` of the two
 * unbounded supports — so no typed input can strand the device.
 */
internal object ProbabilityCore {

    fun reduce(state: ProbabilityUiState, action: ProbabilityAction): ProbabilityUiState = when (action) {
        is ProbabilityAction.FocusField -> state.copy(focused = action.field)
        is ProbabilityAction.SetMode -> state.copy(mode = action.mode)
        is ProbabilityAction.SetDistribution -> state.copy(distribution = action.distribution)
        is ProbabilityAction.SetTool -> state.copy(tool = action.tool)
        is ProbabilityAction.SetNormalInput -> state.copy(normalInput = action.input)
        is ProbabilityAction.SetText -> when (action.field) {
            ProbabilityField.N -> state.copy(nText = action.text)
            ProbabilityField.P -> state.copy(pText = action.text)
            ProbabilityField.K -> state.copy(kText = action.text)
            ProbabilityField.LAMBDA -> state.copy(lambdaText = action.text)
            ProbabilityField.MU -> state.copy(muText = action.text)
            ProbabilityField.SIGMA -> state.copy(sigmaText = action.text)
            ProbabilityField.VALUE -> state.copy(valueText = action.text)
            ProbabilityField.BIG_N -> state.copy(bigNText = action.text)
            ProbabilityField.BIG_K -> state.copy(bigKText = action.text)
            ProbabilityField.COND_PA -> state.copy(condPaText = action.text)
            ProbabilityField.COND_PB -> state.copy(condPbText = action.text)
            ProbabilityField.COND_PAB -> state.copy(condPabText = action.text)
            ProbabilityField.BAYES_PA -> state.copy(bayesPaText = action.text)
            ProbabilityField.BAYES_PBA -> state.copy(bayesPbaText = action.text)
            ProbabilityField.BAYES_PNOTBA -> state.copy(bayesPnotbaText = action.text)
            ProbabilityField.EV_TABLE -> state.copy(evTableText = action.text)
        }
    }

    fun answers(state: ProbabilityUiState): ProbabilityAnswers = when (state.mode) {
        ProbabilityMode.DISTRIBUTIONS -> distributionAnswers(state)
        ProbabilityMode.TOOLS -> toolAnswers(state)
    }

    // -- Distributions -----------------------------------------------------------

    private fun distributionAnswers(state: ProbabilityUiState): ProbabilityAnswers = when (state.distribution) {
        Distribution.BINOMIAL -> binomialAnswers(state)
        Distribution.POISSON -> poissonAnswers(state)
        Distribution.NORMAL -> normalAnswers(state)
        Distribution.EXPONENTIAL -> exponentialAnswers(state)
        Distribution.GEOMETRIC -> geometricAnswers(state)
        Distribution.HYPERGEOMETRIC -> hypergeometricAnswers(state)
    }

    private fun binomialAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val n = state.nText.wholeOrNull(NAME_N) { refuse(it) }
        val nInt = n?.validatedInt(
            cap = BigInteger.valueOf(ProbabilityMath.MAX_BINOMIAL_N.toLong()),
            capRefusal = PROBABILITY_N_CAP_REFUSAL,
            negativeRefusal = PROBABILITY_N_NEGATIVE_REFUSAL,
        ) { refuse(it) }

        val p = state.pText.decimalOrNull()
        val pOk = p != null && p >= BigDecimal.ZERO && p <= BigDecimal.ONE
        if (p != null && !pOk) refuse(PROBABILITY_P_REFUSAL)

        val k = state.kText.wholeOrNull(NAME_K) { refuse(it) }
        val kInt = k?.validatedInt(
            cap = null,
            capRefusal = PROBABILITY_BINOMIAL_K_REFUSAL,
            negativeRefusal = PROBABILITY_K_NEGATIVE_REFUSAL,
        ) { refuse(it) }
        if (nInt != null && kInt != null && kInt > nInt) refuse(PROBABILITY_BINOMIAL_K_REFUSAL)

        if (refusal != null || nInt == null || !pOk || kInt == null) {
            return ProbabilityAnswers(emptyList(), refusal, numerical = false)
        }
        val q = BigDecimal.ONE.subtract(p!!)
        val mean = BigDecimal(nInt).multiply(p)
        val variance = mean.multiply(q)
        return ProbabilityAnswers(
            rows = listOf(
                AnswerRow("P(X = $kInt)", NumberFormatter.format(ProbabilityMath.binomialPmf(nInt, p, kInt))),
                AnswerRow("P(X <= $kInt)", NumberFormatter.format(ProbabilityMath.binomialCdf(nInt, p, kInt))),
                AnswerRow("Mean (np)", NumberFormatter.format(mean)),
                AnswerRow("Variance (npq)", NumberFormatter.format(variance)),
            ),
            refusal = null,
            numerical = false,
        )
    }

    private fun poissonAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val lambda = state.lambdaText.decimalOrNull()
        val lambdaOk = lambda != null && lambda >= BigDecimal.ZERO && lambda <= BigDecimal(ProbabilityMath.MAX_POISSON_LAMBDA)
        if (lambda != null) {
            when {
                lambda < BigDecimal.ZERO -> refuse(PROBABILITY_LAMBDA_NEGATIVE_REFUSAL)
                lambda > BigDecimal(ProbabilityMath.MAX_POISSON_LAMBDA) -> refuse(PROBABILITY_LAMBDA_CAP_REFUSAL)
            }
        }

        val k = state.kText.wholeOrNull(NAME_K) { refuse(it) }
        val kInt = k?.validatedInt(
            cap = BigInteger.valueOf(ProbabilityMath.MAX_K.toLong()),
            capRefusal = PROBABILITY_K_CAP_REFUSAL,
            negativeRefusal = PROBABILITY_K_NEGATIVE_REFUSAL,
        ) { refuse(it) }

        if (refusal != null || !lambdaOk || kInt == null) {
            return ProbabilityAnswers(emptyList(), refusal, numerical = true)
        }
        val lambdaDouble = lambda!!.toDouble()
        return ProbabilityAnswers(
            rows = listOf(
                AnswerRow("P(X = $kInt)", NumberFormatter.format(BigDecimal.valueOf(ProbabilityMath.poissonPmf(lambdaDouble, kInt)))),
                AnswerRow("P(X <= $kInt)", NumberFormatter.format(BigDecimal.valueOf(ProbabilityMath.poissonCdf(lambdaDouble, kInt)))),
                AnswerRow("Mean (lambda)", NumberFormatter.format(lambda)),
                AnswerRow("Variance (lambda)", NumberFormatter.format(lambda)),
            ),
            refusal = null,
            numerical = true,
        )
    }

    private fun normalAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val mu = state.muText.decimalOrNull()
        val sigma = state.sigmaText.decimalOrNull()
        val sigmaOk = sigma != null && sigma > BigDecimal.ZERO
        if (sigma != null && !sigmaOk) refuse(PROBABILITY_SIGMA_REFUSAL)
        val value = state.valueText.decimalOrNull()

        if (refusal != null || mu == null || !sigmaOk || value == null) {
            return ProbabilityAnswers(emptyList(), refusal, numerical = true)
        }
        val (zDecimal, xDecimal) = when (state.normalInput) {
            NormalInput.X -> (value.subtract(mu!!).divide(sigma!!, ENGINE_CONTEXT)) to value
            NormalInput.Z -> value to (mu!!.add(value.multiply(sigma!!, ENGINE_CONTEXT), ENGINE_CONTEXT))
        }
        val z = zDecimal.toDouble()
        val density = BigDecimal.valueOf(ProbabilityMath.normalPdfZ(z))
            .divide(sigma!!, ENGINE_CONTEXT)
        return ProbabilityAnswers(
            rows = listOf(
                AnswerRow(
                    if (state.normalInput == NormalInput.X) "z" else "x",
                    NumberFormatter.format(if (state.normalInput == NormalInput.X) zDecimal else xDecimal),
                ),
                AnswerRow("Phi(z)", NumberFormatter.format(BigDecimal.valueOf(ProbabilityMath.normalCdf(z)))),
                AnswerRow("Density at x", NumberFormatter.format(density)),
            ),
            refusal = null,
            numerical = true,
        )
    }

    private fun exponentialAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val lambda = state.lambdaText.decimalOrNull()
        val lambdaOk = lambda != null && lambda > BigDecimal.ZERO
        if (lambda != null && !lambdaOk) refuse(PROBABILITY_LAMBDA_POSITIVE_REFUSAL)
        val x = state.valueText.decimalOrNull()
        val lambdaDouble = lambda?.toDouble()
        val xDouble = x?.toDouble()
        if (lambdaOk && x != null && (lambdaDouble == null || lambdaDouble == 0.0 || lambdaDouble.isInfinite() || xDouble == null || xDouble.isInfinite())) {
            refuse(PROBABILITY_RANGE_REFUSAL)
        }

        if (refusal != null || !lambdaOk || x == null) {
            return ProbabilityAnswers(emptyList(), refusal, numerical = true)
        }
        val mean = BigDecimal.ONE.divide(lambda!!, ENGINE_CONTEXT)
        return ProbabilityAnswers(
            rows = listOf(
                AnswerRow(
                    "Density at x = " + NumberFormatter.format(x),
                    NumberFormatter.format(BigDecimal.valueOf(ProbabilityMath.exponentialPdf(lambdaDouble!!, xDouble!!))),
                ),
                AnswerRow(
                    "P(X <= " + NumberFormatter.format(x) + ")",
                    NumberFormatter.format(BigDecimal.valueOf(ProbabilityMath.exponentialCdf(lambdaDouble, xDouble))),
                ),
                AnswerRow("Mean (1/lambda)", NumberFormatter.format(mean)),
            ),
            refusal = null,
            numerical = true,
        )
    }

    private fun geometricAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val p = state.pText.decimalOrNull()
        val pOk = p != null && p > BigDecimal.ZERO && p <= BigDecimal.ONE
        if (p != null) {
            when {
                p < BigDecimal.ZERO || p > BigDecimal.ONE -> refuse(PROBABILITY_P_REFUSAL)
                p.compareTo(BigDecimal.ZERO) == 0 -> refuse(PROBABILITY_GEOMETRIC_P_REFUSAL)
            }
        }

        val k = state.kText.wholeOrNull(NAME_K) { refuse(it) }
        val kInt = k?.validatedInt(
            cap = BigInteger.valueOf(ProbabilityMath.MAX_K.toLong()),
            capRefusal = PROBABILITY_K_CAP_REFUSAL,
            negativeRefusal = PROBABILITY_K_MIN_REFUSAL,
        ) { refuse(it) }
        // Geometric support starts at 1 (trials to first success): k = 0 is out of support,
        // refused here so the math never sees a value its PMF cannot answer.
        if (kInt == 0) refuse(PROBABILITY_K_MIN_REFUSAL)

        if (refusal != null || !pOk || kInt == null) {
            return ProbabilityAnswers(emptyList(), refusal, numerical = false)
        }
        val mean = BigDecimal.ONE.divide(p!!, ENGINE_CONTEXT)
        return ProbabilityAnswers(
            rows = listOf(
                AnswerRow("P(X = $kInt)", NumberFormatter.format(ProbabilityMath.geometricPmf(p, kInt))),
                AnswerRow("P(X <= $kInt)", NumberFormatter.format(ProbabilityMath.geometricCdf(p, kInt))),
                AnswerRow("Mean (1/p)", NumberFormatter.format(mean)),
            ),
            refusal = null,
            numerical = false,
        )
    }

    private fun hypergeometricAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val bigN = state.bigNText.wholeOrNull(NAME_BIG_N) { refuse(it) }
        val bigNInt = bigN?.validatedInt(
            cap = BigInteger.valueOf(ProbabilityMath.MAX_HYPERGEOMETRIC_N.toLong()),
            capRefusal = PROBABILITY_BIG_N_CAP_REFUSAL,
            negativeRefusal = PROBABILITY_BIG_N_NEGATIVE_REFUSAL,
        ) { refuse(it) }
        if (bigNInt != null && bigNInt == 0) refuse(PROBABILITY_BIG_N_POSITIVE_REFUSAL)

        val bigK = state.bigKText.wholeOrNull(NAME_BIG_K) { refuse(it) }
        val bigKInt = bigK?.validatedInt(
            cap = null,
            capRefusal = PROBABILITY_K_EXCEEDS_N_REFUSAL,
            negativeRefusal = PROBABILITY_BIG_K_NEGATIVE_REFUSAL,
        ) { refuse(it) }
        if (bigNInt != null && bigKInt != null && bigKInt > bigNInt) refuse(PROBABILITY_K_EXCEEDS_N_REFUSAL)

        val n = state.nText.wholeOrNull(NAME_N) { refuse(it) }
        val nInt = n?.validatedInt(
            cap = null,
            capRefusal = PROBABILITY_N_EXCEEDS_BIG_N_REFUSAL,
            negativeRefusal = PROBABILITY_N_NEGATIVE_REFUSAL,
        ) { refuse(it) }
        if (bigNInt != null && nInt != null && nInt > bigNInt) refuse(PROBABILITY_N_EXCEEDS_BIG_N_REFUSAL)

        val k = state.kText.wholeOrNull(NAME_K) { refuse(it) }
        val kInt = k?.validatedInt(
            cap = null,
            capRefusal = "k is outside the support",
            negativeRefusal = PROBABILITY_K_NEGATIVE_REFUSAL,
        ) { refuse(it) }
        if (bigNInt != null && bigKInt != null && nInt != null && kInt != null) {
            val support = ProbabilityMath.hypergeometricSupport(bigNInt, bigKInt, nInt)
            if (kInt !in support) {
                refuse("k must be between ${support.first} and ${support.last}")
            }
        }

        if (refusal != null || bigNInt == null || bigKInt == null || nInt == null || kInt == null) {
            return ProbabilityAnswers(emptyList(), refusal, numerical = false)
        }
        val mean = BigDecimal(nInt.toLong() * bigKInt)
            .divide(BigDecimal(bigNInt), ENGINE_CONTEXT)
        return ProbabilityAnswers(
            rows = listOf(
                AnswerRow("P(X = $kInt)", NumberFormatter.format(ProbabilityMath.hypergeometricPmf(bigNInt, bigKInt, nInt, kInt))),
                AnswerRow("P(X <= $kInt)", NumberFormatter.format(ProbabilityMath.hypergeometricCdf(bigNInt, bigKInt, nInt, kInt))),
                AnswerRow("Mean (nK/N)", NumberFormatter.format(mean)),
            ),
            refusal = null,
            numerical = false,
        )
    }

    // -- Tools -------------------------------------------------------------------

    private fun toolAnswers(state: ProbabilityUiState): ProbabilityAnswers = when (state.tool) {
        ProbabilityTool.CONDITIONAL -> conditionalAnswers(state)
        ProbabilityTool.BAYES -> bayesAnswers(state)
        ProbabilityTool.EXPECTED_VALUE -> expectedValueAnswers(state)
    }

    private fun conditionalAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val pa = state.condPaText.probabilityOrNull("P(A)") { refuse(it) }
        val pb = state.condPbText.probabilityOrNull("P(B)") { refuse(it) }
        val pab = state.condPabText.probabilityOrNull("P(A and B)") { refuse(it) }

        if (refusal != null || pa == null || pb == null || pab == null) {
            return ProbabilityAnswers(emptyList(), refusal, numerical = false)
        }
        // An impossible intersection would dress a probability above 1 as an answer.
        if (pab > pa || pab > pb) {
            return ProbabilityAnswers(emptyList(), PROBABILITY_COND_IMPOSSIBLE_REFUSAL, numerical = false)
        }
        if (pb.compareTo(BigDecimal.ZERO) == 0) {
            return ProbabilityAnswers(emptyList(), PROBABILITY_COND_PB_ZERO_REFUSAL, numerical = false)
        }
        if (pa.compareTo(BigDecimal.ZERO) == 0) {
            return ProbabilityAnswers(emptyList(), PROBABILITY_COND_PA_ZERO_REFUSAL, numerical = false)
        }
        return ProbabilityAnswers(
            rows = listOf(
                AnswerRow("P(A|B)", NumberFormatter.format(pab.divide(pb, ENGINE_CONTEXT))),
                AnswerRow("P(B|A)", NumberFormatter.format(pab.divide(pa, ENGINE_CONTEXT))),
            ),
            refusal = null,
            numerical = false,
        )
    }

    private fun bayesAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val pa = state.bayesPaText.probabilityOrNull("P(A)") { refuse(it) }
        val pba = state.bayesPbaText.probabilityOrNull("P(B|A)") { refuse(it) }
        val pnotba = state.bayesPnotbaText.probabilityOrNull("P(B|not A)") { refuse(it) }

        if (refusal != null || pa == null || pba == null || pnotba == null) {
            return ProbabilityAnswers(emptyList(), refusal, numerical = false)
        }
        val (pb, paGivenB) = ProbabilityMath.bayes(pa, pba, pnotba)
            ?: return ProbabilityAnswers(emptyList(), PROBABILITY_COND_PB_ZERO_REFUSAL, numerical = false)
        return ProbabilityAnswers(
            rows = listOf(
                AnswerRow("1 - P(A)", NumberFormatter.format(BigDecimal.ONE.subtract(pa))),
                AnswerRow("P(B)", NumberFormatter.format(pb)),
                AnswerRow("P(A|B)", NumberFormatter.format(paGivenB)),
            ),
            refusal = null,
            numerical = false,
        )
    }

    private fun expectedValueAnswers(state: ProbabilityUiState): ProbabilityAnswers {
        return when (val parse = StatisticsMath.parsePairs(state.evTableText)) {
            PairListParse.Blank -> ProbabilityAnswers(emptyList(), null, numerical = false)
            is PairListParse.Refused -> ProbabilityAnswers(emptyList(), parse.message, numerical = false)
            is PairListParse.Ok -> {
                val values = parse.pairs.map { it.first }
                val probabilities = parse.pairs.map { it.second }
                if (probabilities.any { it < BigDecimal.ZERO || it > BigDecimal.ONE }) {
                    return ProbabilityAnswers(emptyList(), PROBABILITY_EV_RANGE_REFUSAL, numerical = false)
                }
                val sum = probabilities.fold(BigDecimal.ZERO) { acc, p -> acc.add(p) }
                if (sum.compareTo(BigDecimal.ONE) != 0) {
                    val refusal = "Probabilities sum to " + NumberFormatter.format(sum) + ", not 1"
                    return ProbabilityAnswers(emptyList(), refusal, numerical = false)
                }
                val result = ProbabilityMath.expectation(values, probabilities)
                ProbabilityAnswers(
                    rows = listOf(
                        AnswerRow("E[X]", NumberFormatter.format(result.mean)),
                        AnswerRow("Var(X)", NumberFormatter.format(result.variance)),
                        AnswerRow("SD(X)", NumberFormatter.format(result.sd)),
                    ),
                    refusal = null,
                    numerical = false,
                )
            }
        }
    }

    // -- Parameter parsing ---------------------------------------------------------

    /**
     * The whole number a field holds, or `null` while it is blank or half-typed (silence).
     * A parsed decimal that is not whole refuses through [onRefused] in its own sentence.
     */
    private fun String.wholeOrNull(name: String, onRefused: (String) -> Unit): BigInteger? {
        val decimal = decimalOrNull() ?: return null
        return try {
            decimal.toBigIntegerExact()
        } catch (_: ArithmeticException) {
            onRefused("$name must be a whole number")
            null
        }
    }

    /**
     * Checks a parsed whole number against its cap and its sign, refusing through [onRefused]
     * and answering `null` when either fails — the checked Int the math may loop over.
     */
    private fun BigInteger.validatedInt(
        cap: BigInteger?,
        capRefusal: String,
        negativeRefusal: String,
        onRefused: (String) -> Unit,
    ): Int? {
        if (signum() < 0) {
            onRefused(negativeRefusal)
            return null
        }
        if (cap != null && this > cap) {
            onRefused(capRefusal)
            return null
        }
        return try {
            intValueExact()
        } catch (_: ArithmeticException) {
            // Past Int range with no cap of its own: the math must never see a wrapped
            // value, so refuse here in the caller's words for this field (its support or
            // cap sentence), never as a bare digit string.
            onRefused(capRefusal.ifEmpty { "Value is out of range" })
            null
        }
    }

    /** A probability field: silent while blank or half-typed, refused outside [0, 1] when parsed. */
    private fun String.probabilityOrNull(name: String, onRefused: (String) -> Unit): BigDecimal? {
        val value = decimalOrNull() ?: return null
        if (value < BigDecimal.ZERO || value > BigDecimal.ONE) {
            onRefused("$name must be between 0 and 1")
            return null
        }
        return value
    }

    private fun String.decimalOrNull(): BigDecimal? {
        val trimmed = trim()
        if (trimmed.isEmpty()) return null
        return try {
            BigDecimal(trimmed)
        } catch (_: NumberFormatException) {
            null
        }
    }
}
