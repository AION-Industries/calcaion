package com.aion.calculator

import com.aion.calculator.core.FINANCIAL_BREAK_EVEN_REFUSAL
import com.aion.calculator.core.FINANCIAL_MONTHS_CAP_REFUSAL
import com.aion.calculator.core.FINANCIAL_RATE_REFUSAL
import com.aion.calculator.core.FinancialAction
import com.aion.calculator.core.FinancialCore
import com.aion.calculator.core.FinancialField
import com.aion.calculator.core.FinancialUiState
import com.aion.calculator.core.engine.NumberFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class FinancialCoreTest {

    private fun money(v: String) = BigDecimal(v).setScale(2, RoundingMode.HALF_UP)

    @Test
    fun `loan answers carry the payment, the total interest and the full schedule`() {
        val answers = FinancialCore.answers(
            FinancialUiState(principalText = "300000", rateText = "6", monthsText = "360"),
        )
        assertEquals("1,798.65", answers.paymentText)
        assertEquals(360, answers.schedule.size)
        val first = answers.schedule.first()
        assertEquals(1, first.month)
        assertEquals(0, money("1798.65").compareTo(first.payment))
        assertEquals(0, money("1500.00").compareTo(first.interest))
        assertEquals(0, money("298.65").compareTo(first.principal))
        assertEquals(0, money("299701.35").compareTo(first.balance))
        assertEquals(0, BigDecimal.ZERO.compareTo(answers.schedule.last().balance))
        val interestTotal = answers.schedule.fold(BigDecimal.ZERO) { acc, row -> acc.add(row.interest) }
        assertEquals(NumberFormatter.format(money(interestTotal.toPlainString())), answers.totalInterestText)
        assertNull(answers.refusal)
    }

    @Test
    fun `months past the cap refuse with the cap sentence and no schedule`() {
        val answers = FinancialCore.answers(
            FinancialUiState(principalText = "300000", rateText = "6", monthsText = "1201"),
        )
        assertEquals(FINANCIAL_MONTHS_CAP_REFUSAL, answers.refusal)
        assertNull(answers.paymentText)
        assertNull(answers.totalInterestText)
        assertTrue(answers.schedule.isEmpty())
    }

    @Test
    fun `a negative rate refuses`() {
        val answers = FinancialCore.answers(
            FinancialUiState(principalText = "300000", rateText = "-1", monthsText = "360"),
        )
        assertEquals(FINANCIAL_RATE_REFUSAL, answers.refusal)
        assertNull(answers.paymentText)
        assertTrue(answers.schedule.isEmpty())
    }

    @Test
    fun `blank and half-typed inputs are silent, not refusals`() {
        val blank = FinancialCore.answers(FinancialUiState())
        assertNull(blank.paymentText)
        assertNull(blank.totalInterestText)
        assertTrue(blank.schedule.isEmpty())
        assertNull(blank.growthText)
        assertNull(blank.simpleText)
        assertNull(blank.roiText)
        assertNull(blank.breakEvenText)
        assertNull(blank.refusal)

        val halfTyped = FinancialCore.answers(
            FinancialUiState(principalText = "1..2", rateText = "6", monthsText = "360"),
        )
        assertNull(halfTyped.paymentText)
        assertNull(halfTyped.refusal)
    }

    @Test
    fun `growth, simple interest, roi and break-even answer from their texts`() {
        val growthState = FinancialUiState(
            principalText = "1000", rateText = "12", yearsText = "1", contributionText = "100",
        )
        val growthAnswers = FinancialCore.answers(growthState)
        var expectedGrowth = money("1000")
        repeat(12) {
            expectedGrowth =
                expectedGrowth.multiply(BigDecimal("1.01")).setScale(2, RoundingMode.HALF_UP)
                    .add(money("100"))
        }
        assertEquals(NumberFormatter.format(expectedGrowth), growthAnswers.growthText)

        val simpleAnswers = FinancialCore.answers(
            FinancialUiState(principalText = "1000", rateText = "5", yearsText = "2.5"),
        )
        assertEquals("125", simpleAnswers.simpleText)

        val roiAnswers = FinancialCore.answers(
            FinancialUiState(costText = "200", gainText = "250"),
        )
        assertEquals("25", roiAnswers.roiText)

        val breakEvenAnswers = FinancialCore.answers(
            FinancialUiState(fixedText = "10000", priceText = "50", variableText = "30"),
        )
        assertEquals("500", breakEvenAnswers.breakEvenText)
        assertNull(breakEvenAnswers.refusal)
    }

    @Test
    fun `break-even with a non-positive margin refuses instead of answering`() {
        val answers = FinancialCore.answers(
            FinancialUiState(fixedText = "10000", priceText = "30", variableText = "30"),
        )
        assertEquals(FINANCIAL_BREAK_EVEN_REFUSAL, answers.refusal)
        assertNull(answers.breakEvenText)
    }

    @Test
    fun `a zero-rate loan's schedule ends with the corrected final payment`() {
        val answers = FinancialCore.answers(
            FinancialUiState(principalText = "100", rateText = "0", monthsText = "3"),
        )
        assertEquals(3, answers.schedule.size)
        assertEquals("33.33", answers.schedule[0].payment.toPlainString())
        assertEquals("33.33", answers.schedule[1].payment.toPlainString())
        assertEquals("33.34", answers.schedule[2].payment.toPlainString())
        assertEquals("33.33", answers.paymentText)
        assertEquals("0", answers.totalInterestText)
    }

    @Test
    fun `reduce sets text and focus purely`() {
        val state = FinancialUiState(principalText = "1000")
        val typed = FinancialCore.reduce(state, FinancialAction.SetText(FinancialField.RATE, "6"))
        assertEquals("6", typed.rateText)
        assertEquals("1000", typed.principalText)
        val focused = FinancialCore.reduce(typed, FinancialAction.FocusField(FinancialField.MONTHS))
        assertEquals(FinancialField.MONTHS, focused.focused)
        assertEquals("6", focused.rateText)
    }

    @Test
    fun `growth without a contribution treats the blank contribution as zero`() {
        val answers = FinancialCore.answers(
            FinancialUiState(principalText = "1000", rateText = "12", yearsText = "1"),
        )
        assertNotNull(answers.growthText)
        assertNull(answers.refusal)
    }
}
