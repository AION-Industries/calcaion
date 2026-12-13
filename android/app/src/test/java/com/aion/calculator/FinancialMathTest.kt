package com.aion.calculator

import com.aion.calculator.core.FinancialMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class FinancialMathTest {

    private fun money(v: String) = BigDecimal(v).setScale(2, RoundingMode.HALF_UP)

    private fun assertMoney(expected: String, actual: BigDecimal) {
        assertEquals(0, money(expected).compareTo(actual))
    }

    @Test
    fun `money rounds half up to cents`() {
        assertMoney("2.35", FinancialMath.money(BigDecimal("2.345")))
        assertMoney("2.34", FinancialMath.money(BigDecimal("2.335")))
        assertMoney("2.33", FinancialMath.money(BigDecimal("2.3349")))
    }

    @Test
    fun `monthly payment on 300000 at six percent over 360 months is 1798 point 65`() {
        val payment = FinancialMath.monthlyPayment(
            BigDecimal("300000"), BigDecimal("6"), 360,
        )
        assertMoney("1798.65", payment)
    }

    @Test
    fun `the first amortisation year matches a hand schedule to the cent`() {
        // Independent recurrence, written here from the stated conventions (monthly rate 0.5%,
        // interest rounded to cents first, principal is the rest) — not by calling amortise.
        val rows = FinancialMath.amortise(BigDecimal("300000"), BigDecimal("6"), 360)
        var balance = money("300000")
        var expectedInterestTotal = money("0")
        for (month in 1..12) {
            val interest = balance.multiply(BigDecimal("0.005")).setScale(2, RoundingMode.HALF_UP)
            val principal = money("1798.65").subtract(interest)
            balance = balance.subtract(principal)
            expectedInterestTotal = expectedInterestTotal.add(interest)
            val row = rows[month - 1]
            assertEquals(month, row.month)
            assertMoney("1798.65", row.payment)
            assertEquals(0, interest.compareTo(row.interest))
            assertEquals(0, principal.compareTo(row.principal))
            assertEquals(0, balance.compareTo(row.balance))
        }
        val actualInterestTotal = rows.take(12).fold(money("0")) { acc, row -> acc.add(row.interest) }
        assertEquals(0, expectedInterestTotal.compareTo(actualInterestTotal))
    }

    @Test
    fun `the final row closes the loan exactly and balances never go negative`() {
        val rows = FinancialMath.amortise(BigDecimal("300000"), BigDecimal("6"), 360)
        assertEquals(360, rows.size)
        assertTrue(rows.all { it.balance.signum() >= 0 })
        assertEquals(0, BigDecimal.ZERO.compareTo(rows.last().balance))
        val principalTotal = rows.fold(BigDecimal.ZERO) { acc, row -> acc.add(row.principal) }
        assertEquals(0, money("300000").compareTo(principalTotal))
        // Every row but the last pays the level payment to the cent.
        assertTrue(rows.dropLast(1).all { money("1798.65").compareTo(it.payment) == 0 })
    }

    @Test
    fun `a zero rate loan splits evenly with a corrected final payment`() {
        assertMoney(
            "1000.00",
            FinancialMath.monthlyPayment(money("12000"), BigDecimal.ZERO, 12),
        )
        val rows = FinancialMath.amortise(money("100"), BigDecimal.ZERO, 3)
        assertEquals(3, rows.size)
        assertMoney("33.33", rows[0].payment)
        assertMoney("33.33", rows[1].payment)
        assertMoney("33.34", rows[2].payment)
        assertTrue(rows.all { it.interest.signum() == 0 })
        assertEquals(0, BigDecimal.ZERO.compareTo(rows.last().balance))
    }

    @Test
    fun `compound growth matches a month by month recurrence`() {
        // 1000 at 12% nominal, monthly compounding, 100 contributed monthly for one year.
        val expected = run {
            var balance = money("1000")
            repeat(12) {
                balance = balance.multiply(BigDecimal("1.01")).setScale(2, RoundingMode.HALF_UP)
                balance = balance.add(money("100"))
            }
            balance
        }
        val actual = FinancialMath.compoundValue(
            money("1000"), BigDecimal("12"), BigDecimal.ONE, money("100"),
        )
        assertEquals(0, expected.compareTo(actual))
    }

    @Test
    fun `simple interest is principal times rate times years`() {
        assertMoney(
            "125.00",
            FinancialMath.simpleInterest(money("1000"), BigDecimal("5"), BigDecimal("2.5")),
        )
    }

    @Test
    fun `roi is gain over cost as a percent`() {
        assertEquals(0, BigDecimal("25").compareTo(FinancialMath.roi(money("200"), money("250"))))
        assertEquals(
            0,
            BigDecimal("-20").compareTo(FinancialMath.roi(money("250"), money("200"))),
        )
    }

    @Test
    fun `break even divides fixed costs by the margin`() {
        val units = FinancialMath.breakEvenUnits(money("10000"), money("50"), money("30"))
        assertEquals(0, BigDecimal("500").compareTo(units!!))
    }

    @Test
    fun `break even with non-positive margin is null`() {
        assertNull(FinancialMath.breakEvenUnits(money("10000"), money("30"), money("30")))
        assertNull(FinancialMath.breakEvenUnits(money("10000"), money("20"), money("30")))
    }
}
