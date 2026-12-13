package com.aion.calculator

import com.aion.calculator.core.STATISTICS_ALL_X_REFUSAL
import com.aion.calculator.core.STATISTICS_CORRELATION_UNDEFINED
import com.aion.calculator.core.STATISTICS_MIN_POINTS_REFUSAL
import com.aion.calculator.core.STATISTICS_PERCENTILE_RANGE_REFUSAL
import com.aion.calculator.core.STATISTICS_SAMPLE_ROW_REFUSAL
import com.aion.calculator.core.StatisticsAction
import com.aion.calculator.core.StatisticsCore
import com.aion.calculator.core.StatisticsField
import com.aion.calculator.core.StatisticsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatisticsCoreTest {

    private fun rowValue(answersRows: List<com.aion.calculator.core.AnswerRow>, label: String): String =
        answersRows.firstOrNull { it.label == label }?.value
            ?: error("no row labelled $label in ${answersRows.map { it.label }}")

    private fun descriptive(state: StatisticsUiState) =
        StatisticsCore.answers(state).descriptiveRows
            ?: error("expected descriptive rows")

    @Test
    fun `descriptive answers carry every labelled row for a known list`() {
        // List 10,20,30,40: sum 100, mean 25, median 25, Q1 at 0.75 -> 17.5,
        // Q3 at 2.25 -> 32.5, IQR 15, range 30. Deviations from 25: 225+25+25+225=500;
        // population variance 125, sample 500/3. No mode (all distinct).
        val rows = descriptive(StatisticsUiState(dataText = "10, 20, 30, 40", percentileText = "90"))
        assertEquals("4", rowValue(rows, "Count"))
        assertEquals("100", rowValue(rows, "Sum"))
        assertEquals("25", rowValue(rows, "Mean"))
        assertEquals("25", rowValue(rows, "Median"))
        assertEquals("17.5", rowValue(rows, "Q1"))
        assertEquals("32.5", rowValue(rows, "Q3"))
        assertEquals("15", rowValue(rows, "IQR"))
        assertEquals("10", rowValue(rows, "Min"))
        assertEquals("40", rowValue(rows, "Max"))
        assertEquals("30", rowValue(rows, "Range"))
        assertEquals("125", rowValue(rows, "Population variance"))
        // P90 at 0.9*3 = 2.7 -> 30 + 0.7*10 = 37 by type-7 interpolation.
        assertEquals("37", rowValue(rows, "P90"))
        assertTrue(rowValue(rows, "Mode").startsWith("none"))
    }

    @Test
    fun `a single value answers everything except the sample rows, which refuse as rows`() {
        val rows = descriptive(StatisticsUiState(dataText = "42"))
        assertEquals("42", rowValue(rows, "Mean"))
        assertEquals("0", rowValue(rows, "Population variance"))
        assertEquals(STATISTICS_SAMPLE_ROW_REFUSAL, rowValue(rows, "Sample variance"))
        assertEquals(STATISTICS_SAMPLE_ROW_REFUSAL, rowValue(rows, "Sample SD"))
    }

    @Test
    fun `an entered percentile outside zero to one hundred refuses as its own row only`() {
        val rows = descriptive(StatisticsUiState(dataText = "1, 2, 3", percentileText = "150"))
        assertEquals(STATISTICS_PERCENTILE_RANGE_REFUSAL, rowValue(rows, "P150"))
        // The rest of the card still answers.
        assertEquals("2", rowValue(rows, "Mean"))
    }

    @Test
    fun `a blank percentile field silently omits its row`() {
        val rows = descriptive(StatisticsUiState(dataText = "1, 2, 3", percentileText = ""))
        assertTrue(rows.none { it.label.startsWith("P") && it.label != "Population variance" && it.label != "Population SD" })
    }

    @Test
    fun `blank fields are silence - no rows and no refusal`() {
        val answers = StatisticsCore.answers(StatisticsUiState())
        assertNull(answers.descriptiveRows)
        assertNull(answers.descriptiveRefusal)
        assertNull(answers.regressionRows)
        assertNull(answers.regressionRefusal)
    }

    @Test
    fun `a bad token refuses the descriptive card in one sentence naming the token`() {
        val answers = StatisticsCore.answers(StatisticsUiState(dataText = "1, oops, 3"))
        assertNull(answers.descriptiveRows)
        assertEquals("\"oops\" is not a number", answers.descriptiveRefusal)
    }

    @Test
    fun `regression answers slope intercept r and the prediction`() {
        // Perfect line y = 2x + 1; prediction at x=5 is 11.
        val answers = StatisticsCore.answers(
            StatisticsUiState(pointsText = "(1, 3), (2, 5), (3, 7)", predictionXText = "5"),
        )
        val rows = answers.regressionRows ?: error("expected regression rows")
        assertEquals("2", rowValue(rows, "Slope"))
        assertEquals("1", rowValue(rows, "Intercept"))
        assertEquals("1", rowValue(rows, "Pearson r"))
        assertEquals("11", rowValue(rows, "Prediction at x = 5"))
        assertNull(answers.regressionRefusal)
    }

    @Test
    fun `fewer than two points refuses the regression card`() {
        val answers = StatisticsCore.answers(StatisticsUiState(pointsText = "(1, 2)"))
        assertNull(answers.regressionRows)
        assertEquals(STATISTICS_MIN_POINTS_REFUSAL, answers.regressionRefusal)
    }

    @Test
    fun `all x equal refuses the regression card in one sentence`() {
        val answers = StatisticsCore.answers(StatisticsUiState(pointsText = "(2, 1), (2, 5)"))
        assertNull(answers.regressionRows)
        assertEquals(STATISTICS_ALL_X_REFUSAL, answers.regressionRefusal)
    }

    @Test
    fun `all y equal still answers slope and intercept with r undefined as a row`() {
        val answers = StatisticsCore.answers(StatisticsUiState(pointsText = "(1, 7), (2, 7), (3, 7)"))
        val rows = answers.regressionRows ?: error("expected regression rows")
        assertEquals("0", rowValue(rows, "Slope"))
        assertEquals("7", rowValue(rows, "Intercept"))
        assertEquals(STATISTICS_CORRELATION_UNDEFINED, rowValue(rows, "Pearson r"))
        assertEquals(STATISTICS_CORRELATION_UNDEFINED, rowValue(rows, "r-squared"))
    }

    @Test
    fun `a blank prediction x omits the prediction row only`() {
        val answers = StatisticsCore.answers(StatisticsUiState(pointsText = "(1, 3), (2, 5)"))
        val rows = answers.regressionRows ?: error("expected regression rows")
        assertTrue(rows.none { it.label.startsWith("Prediction") })
    }

    @Test
    fun `reduce sets text and moves focus`() {
        val start = StatisticsUiState()
        val typed = StatisticsCore.reduce(
            start,
            StatisticsAction.SetText(StatisticsField.DATA, "1, 2"),
        )
        assertEquals("1, 2", typed.dataText)
        val focused = StatisticsCore.reduce(typed, StatisticsAction.FocusField(StatisticsField.POINTS))
        assertEquals(StatisticsField.POINTS, focused.focused)
        // The percentile default is 90 (D-P6-3) until the user clears it.
        assertEquals("90", focused.percentileText)
    }
}
