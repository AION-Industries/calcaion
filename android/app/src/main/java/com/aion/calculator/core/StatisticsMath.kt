package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import java.math.BigDecimal

/** The parse of a typed data list, judged whole: a bad token refuses everything (spec §4.1). */
internal sealed interface NumberListParse {
    /** Blank input is silence, not an error — the Graphing blank rule. */
    data object Blank : NumberListParse

    /** Every token parsed, in entry order. */
    data class Ok(val values: List<BigDecimal>) : NumberListParse

    /** One sentence naming what went wrong; nothing is silently skipped. */
    data class Refused(val message: String) : NumberListParse
}

/** The parse of a typed `(x, y)` pair list — points mode (§4.2) and the expected-value table (§5.2). */
internal sealed interface PairListParse {
    /** Blank input is silence, not an error. */
    data object Blank : PairListParse

    /** Every pair parsed, in entry order. */
    data class Ok(val pairs: List<Pair<BigDecimal, BigDecimal>>) : PairListParse

    /** One sentence naming the malformed pair. */
    data class Refused(val message: String) : PairListParse
}

/** Least-squares regression over exact decimal sums; [correlation] is `null` iff every y is equal. */
internal data class Regression(
    val slope: BigDecimal,
    val intercept: BigDecimal,
    val correlation: BigDecimal?,
    val correlationSquared: BigDecimal?,
) {
    /** ŷ at [x]: intercept + slope·x, through [ENGINE_CONTEXT]. */
    fun predict(x: BigDecimal): BigDecimal =
        intercept.add(slope.multiply(x, ENGINE_CONTEXT), ENGINE_CONTEXT)
}

/**
 * Descriptive statistics and linear regression in exact `BigDecimal` (Phase 6, spec §4).
 *
 * **Two-pass throughout**: the mean comes first, then squared deviations from it, so variance
 * never goes negative to rounding and a constant list's variance is exactly zero. Every division
 * goes through [ENGINE_CONTEXT], the engine's one rounding policy; the products of finite
 * decimals are exact and are not rounded early. Square roots are the single `BigDecimal.sqrt`
 * at the same context, taken once at the end of an SD or a correlation.
 *
 * **Percentiles are type 7** (D-P6-3): linear interpolation at `p·(n−1)` on the 0–100 scale,
 * the numpy/Excel PERCENTILE.INC convention. Q1/Q3/median are this rule at 25/50/75, used
 * everywhere in the phase so two calculators cannot silently disagree about quartiles.
 *
 * **Caps are the parse's business** (D-P6-5): more than [MAX_VALUES] values or [MAX_POINTS]
 * pairs refuses in the parse, before any arithmetic starts — a pasted megabyte cannot strand
 * the device in a loop nobody bounded.
 */
internal object StatisticsMath {

    /** The data-list cap (D-P6-5): past 1000 values the parse refuses rather than computes. */
    const val MAX_VALUES = 1000

    /** The pair-list cap (D-P6-5), shared by regression points and the expected-value table. */
    const val MAX_POINTS = 200

    /** The sentence a past-cap data list is refused with, naming the cap. */
    const val VALUES_CAP_REFUSAL = "At most 1000 values are allowed"

    /** The sentence a past-cap pair list is refused with, naming the cap. */
    const val POINTS_CAP_REFUSAL = "At most 200 points are allowed"

    private val PAIR = Regex("""\(([^()]*)\)""")

    /**
     * Parses the typed data field: comma-separated decimals, spaces tolerated, empty tokens
     * (a trailing comma, a doubled separator) skipped. A token that is not a decimal refuses
     * the whole list naming the token — a silently skipped value would change every statistic
     * after it.
     */
    fun parseNumbers(text: String): NumberListParse {
        if (text.isBlank()) return NumberListParse.Blank
        val tokens = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.size > MAX_VALUES) return NumberListParse.Refused(VALUES_CAP_REFUSAL)
        val values = ArrayList<BigDecimal>(tokens.size)
        for (token in tokens) {
            val value = try {
                BigDecimal(token)
            } catch (_: NumberFormatException) {
                return NumberListParse.Refused("\"$token\" is not a number")
            }
            values.add(value)
        }
        return NumberListParse.Ok(values)
    }

    /**
     * Parses a typed pair list — `(1, 2), (3, 4)` — for regression points and the
     * expected-value table alike. Each parenthesised segment must hold exactly two decimals;
     * anything else refuses naming that segment as typed. Text outside the parentheses may
     * only be commas and whitespace.
     */
    fun parsePairs(text: String): PairListParse {
        if (text.isBlank()) return PairListParse.Blank
        val matches = PAIR.findAll(text).toList()
        if (matches.isEmpty()) {
            return PairListParse.Refused("\"${text.trim()}\" is not a (x, y) pair")
        }
        val leftover = PAIR.replace(text, " ").trim(',', ' ')
        if (leftover.isNotEmpty()) {
            return PairListParse.Refused("\"${leftover.trim()}\" is not a (x, y) pair")
        }
        if (matches.size > MAX_POINTS) return PairListParse.Refused(POINTS_CAP_REFUSAL)
        val pairs = ArrayList<Pair<BigDecimal, BigDecimal>>(matches.size)
        for (match in matches) {
            val raw = match.value
            val parts = match.groupValues[1].split(',').map { it.trim() }
            val first = parts.getOrNull(0)?.decimalOrNull()
            val second = parts.getOrNull(1)?.decimalOrNull()
            if (parts.size != 2 || first == null || second == null) {
                return PairListParse.Refused("\"$raw\" is not a pair of numbers")
            }
            pairs.add(first to second)
        }
        return PairListParse.Ok(pairs)
    }

    /** The arithmetic mean: the exact sum over n through [ENGINE_CONTEXT]. */
    fun mean(values: List<BigDecimal>): BigDecimal {
        require(values.isNotEmpty()) { "mean of an empty list" }
        val sum = values.fold(BigDecimal.ZERO) { acc, v -> acc.add(v) }
        return sum.divide(BigDecimal(values.size), ENGINE_CONTEXT)
    }

    /** Population variance: mean squared deviation over n. Exactly zero for a constant list. */
    fun populationVariance(values: List<BigDecimal>): BigDecimal =
        squaredDeviationSum(values).divide(BigDecimal(values.size), ENGINE_CONTEXT)

    /** Sample variance: mean squared deviation over n−1. The caller refuses n = 1 as a row. */
    fun sampleVariance(values: List<BigDecimal>): BigDecimal {
        require(values.size >= 2) { "sample variance needs at least 2 values" }
        return squaredDeviationSum(values).divide(BigDecimal(values.size - 1), ENGINE_CONTEXT)
    }

    /** The standard deviation of a variance: one exact-context square root at the end. */
    fun standardDeviation(variance: BigDecimal): BigDecimal = variance.sqrtRounded(ENGINE_CONTEXT)

    /**
     * The [percent]-th percentile (0–100 scale) of an already-sorted non-empty list, type 7:
     * position `p·(n−1)`, interpolated linearly between the neighbouring order statistics.
     * P0 is the minimum and P100 the maximum by construction.
     */
    fun percentile(sorted: List<BigDecimal>, percent: BigDecimal): BigDecimal {
        require(sorted.isNotEmpty()) { "percentile of an empty list" }
        require(percent >= BigDecimal.ZERO && percent <= BigDecimal(100)) { "percent outside 0..100" }
        if (sorted.size == 1) return sorted[0]
        val position = percent
            .divide(BigDecimal(100), ENGINE_CONTEXT)
            .multiply(BigDecimal(sorted.size - 1), ENGINE_CONTEXT)
        val lower = position.toInt()
        if (lower >= sorted.size - 1) return sorted[sorted.size - 1]
        val fraction = position.subtract(BigDecimal(lower))
        if (fraction.compareTo(BigDecimal.ZERO) == 0) return sorted[lower]
        val span = sorted[lower + 1].subtract(sorted[lower])
        return sorted[lower].add(span.multiply(fraction, ENGINE_CONTEXT), ENGINE_CONTEXT)
    }

    /** The median: the 50th type-7 percentile of the sorted list (D-P6-3). */
    fun median(values: List<BigDecimal>): BigDecimal =
        percentile(values.sorted(), BigDecimal(50))

    /**
     * Every value at maximum frequency, ascending. An all-distinct list answers an empty
     * list — the core renders that as "none" rather than an empty row (D-P6-3).
     */
    fun modes(values: List<BigDecimal>): List<BigDecimal> {
        if (values.isEmpty()) return emptyList()
        val counts = values.groupingBy { it }.eachCount()
        val maxFrequency = counts.values.max()
        if (maxFrequency < 2) return emptyList()
        return counts.keys.filter { counts.getValue(it) == maxFrequency }.sorted()
    }

    /**
     * Textbook least squares over exact decimal sums: slope = Sxy/Sxx, intercept = ȳ − slope·x̄,
     * r = Sxy/√(Sxx·Syy) with one square root at the end (its sign rides on Sxy). Returns `null`
     * when the slope does not exist — fewer than two points, or every x equal (Sxx = 0) — which
     * the core refuses in its own sentence. When every y is equal the slope and intercept are
     * still exact (0 and ȳ) but r is 0/0, so both correlation fields answer `null`.
     */
    fun regression(points: List<Pair<BigDecimal, BigDecimal>>): Regression? {
        if (points.size < 2) return null
        val n = BigDecimal(points.size)
        var sumX = BigDecimal.ZERO
        var sumY = BigDecimal.ZERO
        var sumXX = BigDecimal.ZERO
        var sumXY = BigDecimal.ZERO
        var sumYY = BigDecimal.ZERO
        for ((x, y) in points) {
            sumX = sumX.add(x)
            sumY = sumY.add(y)
            sumXX = sumXX.add(x.multiply(x))
            sumXY = sumXY.add(x.multiply(y))
            sumYY = sumYY.add(y.multiply(y))
        }
        val meanX = sumX.divide(n, ENGINE_CONTEXT)
        val meanY = sumY.divide(n, ENGINE_CONTEXT)
        val sxx = sumXX.subtract(sumX.multiply(sumX).divide(n, ENGINE_CONTEXT), ENGINE_CONTEXT)
        if (sxx.compareTo(BigDecimal.ZERO) == 0) return null
        val sxy = sumXY.subtract(sumX.multiply(sumY).divide(n, ENGINE_CONTEXT), ENGINE_CONTEXT)
        val syy = sumYY.subtract(sumY.multiply(sumY).divide(n, ENGINE_CONTEXT), ENGINE_CONTEXT)
        val slope = sxy.divide(sxx, ENGINE_CONTEXT)
        val intercept = meanY.subtract(slope.multiply(meanX, ENGINE_CONTEXT), ENGINE_CONTEXT)
        if (syy.compareTo(BigDecimal.ZERO) == 0) {
            return Regression(slope, intercept, correlation = null, correlationSquared = null)
        }
        val product = sxx.multiply(syy, ENGINE_CONTEXT)
        val correlation = sxy.divide(product.sqrtRounded(ENGINE_CONTEXT), ENGINE_CONTEXT)
        val correlationSquared = sxy.multiply(sxy).divide(product, ENGINE_CONTEXT)
        return Regression(slope, intercept, correlation, correlationSquared)
    }

    private fun squaredDeviationSum(values: List<BigDecimal>): BigDecimal {
        val centre = mean(values)
        return values.fold(BigDecimal.ZERO) { acc, v ->
            val deviation = v.subtract(centre)
            acc.add(deviation.multiply(deviation))
        }
    }

    private fun String.decimalOrNull(): BigDecimal? = try {
        BigDecimal(this)
    } catch (_: NumberFormatException) {
        null
    }
}
