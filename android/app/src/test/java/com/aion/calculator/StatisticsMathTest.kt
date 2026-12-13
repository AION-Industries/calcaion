package com.aion.calculator

import com.aion.calculator.core.NumberListParse
import com.aion.calculator.core.PairListParse
import com.aion.calculator.core.StatisticsMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class StatisticsMathTest {

    private fun bd(v: String) = BigDecimal(v)

    private fun assertBd(expected: String, actual: BigDecimal) {
        assertEquals(
            "expected $expected but was $actual",
            0,
            bd(expected).compareTo(actual),
        )
    }

    // Textbook list 2,4,4,4,5,5,7,9: sum 40, mean 5.
    // Squared deviations from 5: 9+1+1+1+0+0+4+16 = 32.
    // Population variance 32/8 = 4; sample variance 32/7.
    private val textbook = listOf("2", "4", "4", "4", "5", "5", "7", "9").map { bd(it) }

    @Test
    fun `mean and variances of a textbook list match the hand derivation`() {
        assertBd("5", StatisticsMath.mean(textbook))
        assertBd("4", StatisticsMath.populationVariance(textbook))
        val sample = StatisticsMath.sampleVariance(textbook)
        // 32/7 = 4.571428571428571... asserted to ENGINE_CONTEXT's 15 digits.
        assertBd("4.57142857142857", sample.setScale(14, RoundingMode.HALF_UP))
    }

    @Test
    fun `population standard deviation is the square root of the population variance`() {
        val sd = StatisticsMath.standardDeviation(StatisticsMath.populationVariance(textbook))
        assertBd("2", sd)
    }

    @Test
    fun `a constant list has exactly zero variance and zero sd`() {
        val constant = listOf(bd("3.5"), bd("3.5"), bd("3.5"))
        assertEquals(0, BigDecimal.ZERO.compareTo(StatisticsMath.populationVariance(constant)))
        assertEquals(0, BigDecimal.ZERO.compareTo(StatisticsMath.sampleVariance(constant)))
        assertEquals(0, BigDecimal.ZERO.compareTo(StatisticsMath.standardDeviation(BigDecimal.ZERO)))
    }

    @Test
    fun `variance is never negative`() {
        assertTrue(StatisticsMath.populationVariance(textbook) >= BigDecimal.ZERO)
        val skew = listOf("0.1", "0.2", "0.3", "1000").map { bd(it) }
        assertTrue(StatisticsMath.populationVariance(skew) >= BigDecimal.ZERO)
    }

    @Test
    fun `percentile endpoints are the minimum and the maximum`() {
        val sorted = listOf("10", "20", "30", "40").map { bd(it) }
        assertBd("10", StatisticsMath.percentile(sorted, bd("0")))
        assertBd("40", StatisticsMath.percentile(sorted, bd("100")))
    }

    @Test
    fun `percentile interpolates linearly at p times n minus one - type seven`() {
        // Sorted 10,20,30,40 (n=4): P25 sits at 0.25*3 = 0.75, i.e. 3/4 of the way
        // from 10 to 20 -> 17.5. Nearest-rank would wrongly say 10 or 20; this pins D-P6-3.
        val sorted = listOf("10", "20", "30", "40").map { bd(it) }
        assertBd("17.5", StatisticsMath.percentile(sorted, bd("25")))
        // P50 at 1.5 -> halfway between 20 and 30.
        assertBd("25", StatisticsMath.percentile(sorted, bd("50")))
        // P75 at 2.25 -> 30 + 0.25*10 = 32.5.
        assertBd("32.5", StatisticsMath.percentile(sorted, bd("75")))
    }

    @Test
    fun `median of odd and even counts`() {
        assertBd("3", StatisticsMath.median(listOf("5", "1", "3").map { bd(it) }))
        assertBd("2.5", StatisticsMath.median(listOf("4", "1", "3", "2").map { bd(it) }))
    }

    @Test
    fun `modes are every value at maximum frequency`() {
        val modes = StatisticsMath.modes(listOf("1", "2", "2", "3", "3", "4").map { bd(it) })
        assertEquals(listOf(bd("2"), bd("3")), modes)
    }

    @Test
    fun `an all-distinct list has no modes`() {
        assertTrue(StatisticsMath.modes(listOf("1", "2", "3").map { bd(it) }).isEmpty())
    }

    @Test
    fun `a blank data field parses as blank, not as an error`() {
        assertEquals(NumberListParse.Blank, StatisticsMath.parseNumbers("   "))
        assertEquals(PairListParse.Blank, StatisticsMath.parsePairs(""))
    }

    @Test
    fun `a non-numeric token refuses the whole list naming the token`() {
        val parse = StatisticsMath.parseNumbers("1, abc, 3")
        assertTrue(parse is NumberListParse.Refused)
        assertEquals("\"abc\" is not a number", (parse as NumberListParse.Refused).message)
    }

    @Test
    fun `spaces and a trailing comma are tolerated in the data list`() {
        val parse = StatisticsMath.parseNumbers(" 1 , 2.5 ,-4, ")
        assertTrue(parse is NumberListParse.Ok)
        assertEquals(listOf(bd("1"), bd("2.5"), bd("-4")), (parse as NumberListParse.Ok).values)
    }

    @Test
    fun `one thousand values answer and one thousand and one refuses at the cap`() {
        val atCap = (1..1000).joinToString(",") { "1" }
        assertTrue(StatisticsMath.parseNumbers(atCap) is NumberListParse.Ok)
        val pastCap = (1..1001).joinToString(",") { "1" }
        val parse = StatisticsMath.parseNumbers(pastCap)
        assertTrue(parse is NumberListParse.Refused)
        assertEquals("At most 1000 values are allowed", (parse as NumberListParse.Refused).message)
    }

    @Test
    fun `pairs parse in the typed points format`() {
        val parse = StatisticsMath.parsePairs("(1, 2), (3.5, -4)")
        assertTrue(parse is PairListParse.Ok)
        assertEquals(
            listOf(bd("1") to bd("2"), bd("3.5") to bd("-4")),
            (parse as PairListParse.Ok).pairs,
        )
    }

    @Test
    fun `a malformed pair refuses naming the pair`() {
        val parse = StatisticsMath.parsePairs("(1, 2), (3, x)")
        assertTrue(parse is PairListParse.Refused)
        assertEquals("\"(3, x)\" is not a pair of numbers", (parse as PairListParse.Refused).message)
    }

    @Test
    fun `points without parentheses refuse`() {
        val parse = StatisticsMath.parsePairs("1, 2, 3, 4")
        assertTrue(parse is PairListParse.Refused)
    }

    @Test
    fun `two hundred points answer and two hundred and one refuses at the cap`() {
        val atCap = (1..200).joinToString(", ") { "($it, $it)" }
        assertTrue(StatisticsMath.parsePairs(atCap) is PairListParse.Ok)
        val pastCap = (1..201).joinToString(", ") { "($it, $it)" }
        val parse = StatisticsMath.parsePairs(pastCap)
        assertTrue(parse is PairListParse.Refused)
        assertEquals("At most 200 points are allowed", (parse as PairListParse.Refused).message)
    }

    @Test
    fun `regression on a perfect line is exact with r equal to one`() {
        // y = 2x + 1 at x = 1,2,3,4.
        val points = listOf(1, 2, 3, 4).map { bd(it.toString()) to bd((2 * it + 1).toString()) }
        val regression = StatisticsMath.regression(points)
        assertNotNull(regression)
        assertBd("2", regression!!.slope)
        assertBd("1", regression.intercept)
        assertBd("1", regression.correlation!!)
        assertBd("1", regression.correlationSquared!!)
        assertBd("11", regression.predict(bd("5")))
    }

    @Test
    fun `regression on a hand-computed five point set`() {
        // Points (0,1) (1,2) (2,2) (3,4) (4,5). x-bar = 2, y-bar = 14/5 = 2.8.
        // Sxy = (-2)(-1.8)+(-1)(-0.8)+0+(1)(1.2)+(2)(2.2) = 3.6+0.8+0+1.2+4.4 = 10.
        // Sxx = 4+1+0+1+4 = 10. Slope = 1, intercept = 2.8 - 2 = 0.8.
        // Syy = 3.24+0.64+0.64+1.44+4.84 = 10.8. r = 10/sqrt(108): the sqrt at
        // ENGINE_CONTEXT is 10.3923048454133 (15 digits), and 10 over that at 15 digits is
        // 0.962250448649373 — the two roundings are the stated precision, not an error.
        // r-squared = 100/108 = 0.9259259259259259... -> 0.925925925925926 at 15 digits.
        val points = listOf(
            bd("0") to bd("1"), bd("1") to bd("2"), bd("2") to bd("2"),
            bd("3") to bd("4"), bd("4") to bd("5"),
        )
        val regression = StatisticsMath.regression(points)!!
        assertBd("1", regression.slope)
        assertBd("0.8", regression.intercept)
        assertEquals(
            0,
            bd("0.962250448649373").compareTo(regression.correlation!!.setScale(15, RoundingMode.HALF_UP)),
        )
        assertEquals(
            0,
            bd("0.925925925925926").compareTo(regression.correlationSquared!!.setScale(15, RoundingMode.HALF_UP)),
        )
    }

    @Test
    fun `regression prediction at the mean x equals the mean y`() {
        val points = listOf(
            bd("0") to bd("1"), bd("1") to bd("2"), bd("2") to bd("2"),
            bd("3") to bd("4"), bd("4") to bd("5"),
        )
        val regression = StatisticsMath.regression(points)!!
        // x-bar = 2 for this set.
        assertBd("2.8", regression.predict(bd("2")))
    }

    @Test
    fun `regression with all y equal answers slope zero and an undefined correlation`() {
        val points = listOf(bd("1") to bd("7"), bd("2") to bd("7"), bd("3") to bd("7"))
        val regression = StatisticsMath.regression(points)
        assertNotNull(regression)
        assertBd("0", regression!!.slope)
        assertBd("7", regression.intercept)
        assertNull(regression.correlation)
        assertNull(regression.correlationSquared)
    }

    @Test
    fun `regression is null when every x is equal or fewer than two points`() {
        assertNull(
            StatisticsMath.regression(listOf(bd("2") to bd("1"), bd("2") to bd("5"))),
        )
        assertNull(StatisticsMath.regression(listOf(bd("1") to bd("1"))))
    }
}
