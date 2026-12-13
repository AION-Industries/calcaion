package com.aion.calculator.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext

/**
 * The two square roots this module needs, spelled without the members Android only gained at
 * API 33 — `BigInteger.sqrt()` and `BigDecimal.sqrt(MathContext)`.
 *
 * ## Why these exist, and what `:app:lintDebug` caught
 *
 * **The host JDK has had both members since Java 9, so every JVM test here passes with them —
 * and an API 26–32 device throws `NoSuchMethodError` on first use.** `minSdk` is 26. Lint's
 * `NewApi` check is the only gate that names the difference, and Task 8's final-review run found
 * eight sites (four `BigInteger.TWO` fields beside these roots: discrete-log refusals, the
 * baby-step table, every standard deviation, the regression correlation) that would have been
 * crash-on-first-use defects in the first public APK, invisible on the owner's API-34 phone.
 * `ApiCompatWiringTest` needles the call sites so a regression back to the platform members
 * goes red on the host too.
 *
 * ## The two algorithms, and why they are exact enough to trust
 *
 * [sqrtFloor] is Newton's method over `BigInteger`, seeded above the root (`2^ceil(bitLength/2)`
 * is an over-estimate for every input) and iterated while the iterates strictly decrease; the
 * decreasing sequence lands exactly on `floor(sqrt(n))`, the same integer `BigInteger.sqrt()`
 * returns — the baby-step code then adjusts up by one when the square is short, as it always has.
 *
 * [sqrtRounded] is Newton's method over `BigDecimal` at fifteen guard digits beyond the caller's
 * context, seeded from a `Double` root of the value rescaled into `[1, 100)` (so a variance near
 * `10^1000` or `10^-1000` still seeds finitely), iterated to a fixed point, and rounded once to
 * the caller's context at the end. Carrying guard digits through the iteration — rather than
 * rounding every step to the target precision — is what makes the final rounding the correctly
 * rounded root: the pinned outputs in `StatisticsCoreTest`/`ProbabilityCoreTest` were computed
 * against the platform member and did not move.
 *
 * Both name their preconditions (`require` non-negative) rather than answering nonsense: a
 * negative variance is a caller bug, and a loud one beats a plausible-looking `0`.
 */

/**
 * `floor(sqrt(this))` for `this >= 0` — the integer `BigInteger.sqrt()` Android withheld until
 * API 33, by Newton's method from above. See the file KDoc.
 */
internal fun BigInteger.sqrtFloor(): BigInteger {
    require(signum() >= 0) { "integer square root of a negative: $this" }
    if (this == BigInteger.ZERO || this == BigInteger.ONE) return this
    var x = BigInteger.ONE.shiftLeft((bitLength() + 1) / 2)
    var y = x.add(divide(x)).shiftRight(1)
    while (y < x) {
        x = y
        y = x.add(divide(x)).shiftRight(1)
    }
    return x
}

/**
 * The square root of `this >= 0` rounded to [context] — the correctly rounded
 * `BigDecimal.sqrt(MathContext)` Android withheld until API 33, by Newton's method at guard
 * precision. See the file KDoc.
 */
internal fun BigDecimal.sqrtRounded(context: MathContext): BigDecimal {
    require(signum() >= 0) { "square root of a negative: $this" }
    if (signum() == 0) return BigDecimal.ZERO

    // Fifteen guard digits: enough that the fixed point at guard precision rounds to the
    // correctly rounded root at the caller's fifteen, for every input the tests pin.
    val guard = MathContext(context.precision + GUARD_DIGITS, context.roundingMode)
    val two = BigDecimal.valueOf(2)

    // Seed from a Double root of the value scaled into [1, 100): dividing the adjusted
    // exponent by two (floor, so negatives round down) puts the mantissa in that window,
    // where Double is always finite and ~16 digits accurate — Newton's quadratic convergence
    // does the rest in two or three steps at guard precision.
    val halfExponent = Math.floorDiv(precision() - scale() - 1, 2)
    val scaled = scaleByPowerOfTen(-2 * halfExponent)
    var estimate = BigDecimal.valueOf(Math.sqrt(scaled.toDouble()))
        .scaleByPowerOfTen(halfExponent)
        .round(guard)

    // Newton fixed point at guard precision. The iteration cap is a formality: quadratic
    // convergence from a 16-digit seed reaches 30 digits in three steps, and a last-ulp
    // two-cycle at guard precision rounds identically at the caller's precision.
    repeat(MAX_NEWTON_STEPS) {
        val next = estimate.add(divide(estimate, guard)).divide(two, guard)
        if (next.compareTo(estimate) == 0) return correctlyRoundedRoot(next.round(context), context)
        estimate = next
    }
    return correctlyRoundedRoot(estimate.round(context), context)
}

/**
 * Corrects [candidate] — this value's guard-precision root rounded to [context] — by exact
 * midpoint comparison, so the result is the correctly rounded root rather than a double-rounded one.
 *
 * **Rounding twice (guard, then context) can flip the last digit** when the true root sits within
 * the guard's error of a context midpoint — measured, not hypothetical:
 * `sqrt(9.99999999999999E+999)` at fifteen digits came out one ulp high that way, where the
 * platform member answers correctly. So the candidate is checked against the only two
 * boundaries that matter, with exact (context-free) squaring: the root rounds up to the next
 * representable value iff `x` reaches the squared midpoint above the candidate, and down iff it
 * falls below the squared midpoint under it. The spacing under a power of ten is a tenth of the
 * spacing over it, which the correction accounts for rather than stepping over the boundary.
 * `HALF_UP` only — [ENGINE_CONTEXT][com.aion.calculator.core.engine.ENGINE_CONTEXT] is the sole
 * caller context; any other mode keeps the plain rounded candidate.
 */
private fun BigDecimal.correctlyRoundedRoot(candidate: BigDecimal, context: MathContext): BigDecimal {
    if (context.roundingMode != java.math.RoundingMode.HALF_UP) return candidate
    var result = candidate
    var steps = 0
    while (steps < MAX_CORRECTION_STEPS) {
        steps++
        val adjustedExponent = result.precision() - result.scale() - 1
        val ulpUp = BigDecimal.ONE.scaleByPowerOfTen(adjustedExponent - context.precision + 1)
        val isPowerOfTen = result.compareTo(BigDecimal.ONE.scaleByPowerOfTen(adjustedExponent)) == 0
        val ulpDown = if (isPowerOfTen) ulpUp.scaleByPowerOfTen(-1) else ulpUp
        val two = BigDecimal.valueOf(2)
        val midpointUp = result.add(ulpUp.divide(two))
        if (compareTo(midpointUp.multiply(midpointUp)) >= 0) {
            result = result.add(ulpUp)
            continue
        }
        val midpointDown = result.subtract(ulpDown.divide(two))
        if (compareTo(midpointDown.multiply(midpointDown)) < 0) {
            result = result.subtract(ulpDown)
            continue
        }
        return result
    }
    return result
}

/** Guard digits carried through [sqrtRounded]'s Newton iteration past the caller's precision. */
private const val GUARD_DIGITS = 15

/** Iteration cap for [sqrtRounded]'s Newton loop — convergence takes three; this bounds the rest. */
private const val MAX_NEWTON_STEPS = 100

/** Step cap for the midpoint correction — the candidate is within a few ulp; eight is generous. */
private const val MAX_CORRECTION_STEPS = 8
