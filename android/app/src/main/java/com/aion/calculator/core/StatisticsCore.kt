package com.aion.calculator.core

import com.aion.calculator.core.engine.NumberFormatter
import java.math.BigDecimal

/** Which of the statistics screen's fields a tap or a typed text is aimed at. */
internal enum class StatisticsField {
    DATA, POINTS, PERCENTILE, PREDICTION_X,
}

/**
 * The statistics screen's whole state (Phase 6): the typed data list, the typed points list,
 * the entered percentile (defaulting to 90, D-P6-3) and the prediction x, each as typed text.
 *
 * Answers are derived on read by [StatisticsCore.answers], never stored — the FinancialCore
 * arrangement. The typed texts themselves are persisted by the screen's ViewModel (D-P6-8),
 * because a data list is expensive to retype.
 */
internal data class StatisticsUiState(
    val dataText: String = "",
    val pointsText: String = "",
    val percentileText: String = "90",
    val predictionXText: String = "",
    val focused: StatisticsField = StatisticsField.DATA,
)

/** What the statistics screen can be told, and nothing else. */
internal sealed interface StatisticsAction {
    /** Typed or pasted text for a field, taken as-is — [StatisticsCore.answers] judges it on read. */
    data class SetText(val field: StatisticsField, val text: String) : StatisticsAction

    /** A tap on a field card: focus moves there. */
    data class FocusField(val field: StatisticsField) : StatisticsAction
}

/** One labelled answer row, already formatted for display through [NumberFormatter]. */
internal data class AnswerRow(val label: String, val value: String)

/**
 * Everything the statistics screen can show. `null` rows with a `null` refusal is the blank
 * silence; `null` rows with a refusal is the one-sentence refusal (spec §7). The screen keeps
 * the last good rows visible behind a refusal — that caching is the ViewModel's, not this
 * value's, because a live reading cannot remember.
 */
internal data class StatisticsAnswers(
    val descriptiveRows: List<AnswerRow>?,
    val descriptiveRefusal: String?,
    val regressionRows: List<AnswerRow>?,
    val regressionRefusal: String?,
)

/** The percentile convention sentence the screen states above the descriptive card (D-P6-3). */
internal const val STATISTICS_PERCENTILE_NOTE =
    "Percentiles and quartiles use linear interpolation at p*(n-1) (the numpy/Excel " +
        "PERCENTILE.INC convention). Population and sample variance and SD are both shown, labelled."

/** The refusal sentences, as constants beside the answers so screen and tests pin one copy. */
internal const val STATISTICS_MIN_POINTS_REFUSAL = "Regression needs at least two points"
internal const val STATISTICS_ALL_X_REFUSAL = "All x values are equal, so the slope does not exist"
internal const val STATISTICS_SAMPLE_ROW_REFUSAL = "Needs at least 2 values"
internal const val STATISTICS_PERCENTILE_RANGE_REFUSAL = "Percentile must be between 0 and 100"
internal const val STATISTICS_MODE_NONE = "none - all values are distinct"
internal const val STATISTICS_CORRELATION_UNDEFINED = "undefined - all y values are equal"

/** The row labels, as constants beside the answers so the screen draws the same words the tests pin. */
internal const val STATISTICS_COUNT_LABEL = "Count"
internal const val STATISTICS_SUM_LABEL = "Sum"
internal const val STATISTICS_MEAN_LABEL = "Mean"
internal const val STATISTICS_MEDIAN_LABEL = "Median"
internal const val STATISTICS_MODE_LABEL = "Mode"
internal const val STATISTICS_MIN_LABEL = "Min"
internal const val STATISTICS_MAX_LABEL = "Max"
internal const val STATISTICS_RANGE_LABEL = "Range"
internal const val STATISTICS_Q1_LABEL = "Q1"
internal const val STATISTICS_Q3_LABEL = "Q3"
internal const val STATISTICS_IQR_LABEL = "IQR"
internal const val STATISTICS_POP_VAR_LABEL = "Population variance"
internal const val STATISTICS_POP_SD_LABEL = "Population SD"
internal const val STATISTICS_SAMPLE_VAR_LABEL = "Sample variance"
internal const val STATISTICS_SAMPLE_SD_LABEL = "Sample SD"
internal const val STATISTICS_SLOPE_LABEL = "Slope"
internal const val STATISTICS_INTERCEPT_LABEL = "Intercept"
internal const val STATISTICS_CORRELATION_LABEL = "Pearson r"
internal const val STATISTICS_CORRELATION_SQ_LABEL = "r-squared"

/**
 * The statistics tools as one function of `(state, action)` plus a live reading of the answers.
 *
 * **Stateless, like [FinancialCore] — an `object` with no context and no container field.** No
 * engine is involved: every answer is [StatisticsMath] over guarded [BigDecimal] text parsing,
 * and the screen's ViewModel owns persistence (D-P6-8).
 *
 * **Validation order is parse → domain → math, per card.** A blank field is silence; a refused
 * parse refuses its whole card in one sentence; only then does the math run. The sample rows
 * refuse as rows when n = 1 while every other row still answers (spec §7), and an entered
 * percentile outside 0–100 refuses as its own row the same way.
 */
internal object StatisticsCore {

    fun reduce(state: StatisticsUiState, action: StatisticsAction): StatisticsUiState = when (action) {
        is StatisticsAction.FocusField -> state.copy(focused = action.field)
        is StatisticsAction.SetText -> when (action.field) {
            StatisticsField.DATA -> state.copy(dataText = action.text)
            StatisticsField.POINTS -> state.copy(pointsText = action.text)
            StatisticsField.PERCENTILE -> state.copy(percentileText = action.text)
            StatisticsField.PREDICTION_X -> state.copy(predictionXText = action.text)
        }
    }

    fun answers(state: StatisticsUiState): StatisticsAnswers {
        var descriptiveRows: List<AnswerRow>? = null
        var descriptiveRefusal: String? = null
        when (val parse = StatisticsMath.parseNumbers(state.dataText)) {
            NumberListParse.Blank -> Unit
            is NumberListParse.Refused -> descriptiveRefusal = parse.message
            is NumberListParse.Ok -> descriptiveRows = descriptiveRows(parse.values, state.percentileText)
        }

        var regressionRows: List<AnswerRow>? = null
        var regressionRefusal: String? = null
        when (val parse = StatisticsMath.parsePairs(state.pointsText)) {
            PairListParse.Blank -> Unit
            is PairListParse.Refused -> regressionRefusal = parse.message
            is PairListParse.Ok -> {
                val points = parse.pairs
                val regression = StatisticsMath.regression(points)
                when {
                    points.size < 2 -> regressionRefusal = STATISTICS_MIN_POINTS_REFUSAL
                    regression == null -> regressionRefusal = STATISTICS_ALL_X_REFUSAL
                    else -> regressionRows = regressionRows(regression, state.predictionXText)
                }
            }
        }

        return StatisticsAnswers(
            descriptiveRows = descriptiveRows,
            descriptiveRefusal = descriptiveRefusal,
            regressionRows = regressionRows,
            regressionRefusal = regressionRefusal,
        )
    }

    private fun descriptiveRows(values: List<BigDecimal>, percentileText: String): List<AnswerRow> {
        val sorted = values.sorted()
        val sum = values.fold(BigDecimal.ZERO) { acc, v -> acc.add(v) }
        val q1 = StatisticsMath.percentile(sorted, BigDecimal(25))
        val q3 = StatisticsMath.percentile(sorted, BigDecimal(75))
        val popVariance = StatisticsMath.populationVariance(values)
        val modes = StatisticsMath.modes(values)
        val rows = mutableListOf(
            AnswerRow(STATISTICS_COUNT_LABEL, values.size.toString()),
            AnswerRow(STATISTICS_SUM_LABEL, NumberFormatter.format(sum)),
            AnswerRow(STATISTICS_MEAN_LABEL, NumberFormatter.format(StatisticsMath.mean(values))),
            AnswerRow(STATISTICS_MEDIAN_LABEL, NumberFormatter.format(StatisticsMath.median(values))),
            AnswerRow(
                STATISTICS_MODE_LABEL,
                if (modes.isEmpty()) {
                    STATISTICS_MODE_NONE
                } else {
                    modes.joinToString(", ") { NumberFormatter.format(it) }
                },
            ),
            AnswerRow(STATISTICS_MIN_LABEL, NumberFormatter.format(sorted.first())),
            AnswerRow(STATISTICS_MAX_LABEL, NumberFormatter.format(sorted.last())),
            AnswerRow(
                STATISTICS_RANGE_LABEL,
                NumberFormatter.format(sorted.last().subtract(sorted.first())),
            ),
            AnswerRow(STATISTICS_Q1_LABEL, NumberFormatter.format(q1)),
            AnswerRow(STATISTICS_Q3_LABEL, NumberFormatter.format(q3)),
            AnswerRow(STATISTICS_IQR_LABEL, NumberFormatter.format(q3.subtract(q1))),
        )
        enteredPercentileRow(sorted, percentileText)?.let { rows.add(it) }
        rows += AnswerRow(STATISTICS_POP_VAR_LABEL, NumberFormatter.format(popVariance))
        rows += AnswerRow(
            STATISTICS_POP_SD_LABEL,
            NumberFormatter.format(StatisticsMath.standardDeviation(popVariance)),
        )
        if (values.size == 1) {
            rows += AnswerRow(STATISTICS_SAMPLE_VAR_LABEL, STATISTICS_SAMPLE_ROW_REFUSAL)
            rows += AnswerRow(STATISTICS_SAMPLE_SD_LABEL, STATISTICS_SAMPLE_ROW_REFUSAL)
        } else {
            val sampleVariance = StatisticsMath.sampleVariance(values)
            rows += AnswerRow(STATISTICS_SAMPLE_VAR_LABEL, NumberFormatter.format(sampleVariance))
            rows += AnswerRow(
                STATISTICS_SAMPLE_SD_LABEL,
                NumberFormatter.format(StatisticsMath.standardDeviation(sampleVariance)),
            )
        }
        return rows
    }

    /**
     * The entered-percentile row, or `null` while the field is blank or half-typed — silence,
     * like every blank field. A parsed value outside 0–100 refuses as the row's own sentence
     * while the rest of the card still answers (the n = 1 sample-row arrangement).
     */
    private fun enteredPercentileRow(sorted: List<BigDecimal>, percentileText: String): AnswerRow? {
        val percent = percentileText.decimalOrNull() ?: return null
        val label = "P" + NumberFormatter.format(percent)
        if (percent < BigDecimal.ZERO || percent > BigDecimal(100)) {
            return AnswerRow(label, STATISTICS_PERCENTILE_RANGE_REFUSAL)
        }
        return AnswerRow(label, NumberFormatter.format(StatisticsMath.percentile(sorted, percent)))
    }

    private fun regressionRows(regression: Regression, predictionXText: String): List<AnswerRow> {
        val rows = mutableListOf(
            AnswerRow(STATISTICS_SLOPE_LABEL, NumberFormatter.format(regression.slope)),
            AnswerRow(STATISTICS_INTERCEPT_LABEL, NumberFormatter.format(regression.intercept)),
            AnswerRow(
                STATISTICS_CORRELATION_LABEL,
                regression.correlation?.let { NumberFormatter.format(it) }
                    ?: STATISTICS_CORRELATION_UNDEFINED,
            ),
            AnswerRow(
                STATISTICS_CORRELATION_SQ_LABEL,
                regression.correlationSquared?.let { NumberFormatter.format(it) }
                    ?: STATISTICS_CORRELATION_UNDEFINED,
            ),
        )
        val x = predictionXText.decimalOrNull()
        if (x != null) {
            rows += AnswerRow(
                "Prediction at x = " + NumberFormatter.format(x),
                NumberFormatter.format(regression.predict(x)),
            )
        }
        return rows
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
