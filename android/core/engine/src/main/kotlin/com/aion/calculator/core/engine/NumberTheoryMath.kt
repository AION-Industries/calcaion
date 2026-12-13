package com.aion.calculator.core.engine

import java.math.BigInteger
import kotlin.math.ln

/**
 * Exact number-theory queries for the number-theory tool (Phase 4): primality, neighbours, the nth
 * prime, factorisation, divisors, totient and perfectness.
 *
 * **Caps are refusals, never hangs.** [nthPrime] stops at [MAX_NTH_PRIME] and [primeFactors]
 * trial-divides only to [MAX_FACTOR_TRIAL]; a composite residual past that bound answers `null` — the
 * single refusal shape for every function here — rather than a partial factor list that reads as a
 * complete one, or a phone spinning on `factor(999999999989)`. A *prime* residual past the bound is
 * still an answer: the refusal is for "cannot finish", not for "larger than a round number".
 *
 * **Primality is decided, not guessed, below 2^64.** Small-prime trial division first, then
 * Miller–Rabin against the first twelve prime bases, which is deterministic for
 * `n < 318665857834031151167461` — far past 2^64. Above that the twelve bases are mirrored by
 * [BigInteger.isProbablePrime] at certainty 100, and the KDoc is the record of which decision each
 * range gets. `561`, the first Carmichael number, is composite by this test and pins it: a Fermat-only
 * shortcut would call it prime.
 *
 * Sign-blind where the mathematics is: factorisation, divisors and totient read `|n|`, because the
 * negative of a number has the same primes. `0` refuses everywhere it has no answer (`primeFactors`,
 * `divisors`, `totient`, `aliquotSum`, `isPerfect` all answer `null` for it).
 */
object NumberTheoryMath {

    /** The largest index [nthPrime] answers. The 10 000th prime is 104729, a sieve of trivial size. */
    const val MAX_NTH_PRIME = 10_000

    /** Trial division stops here; beyond it a surviving composite residual is a refusal, not a wait. */
    const val MAX_FACTOR_TRIAL = 1_000_000L

    private val TWO: BigInteger = BigInteger.valueOf(2)
    private val TWO_POW_64: BigInteger = BigInteger.ONE.shiftLeft(64)

    /** The first twelve primes: trial divisors first, then the Miller–Rabin bases. */
    private val SMALL_PRIMES: List<BigInteger> =
        listOf(2L, 3L, 5L, 7L, 11L, 13L, 17L, 19L, 23L, 29L, 31L, 37L).map(BigInteger::valueOf)

    fun isPrime(n: BigInteger): Boolean {
        if (n < TWO) return false
        for (p in SMALL_PRIMES) {
            if (n == p) return true
            if (n.mod(p) == BigInteger.ZERO) return false
        }
        // Write n - 1 = d x 2^s with d odd, then let each base try to witness compositeness.
        var d = n.subtract(BigInteger.ONE)
        var s = 0
        while (!d.testBit(0)) {
            d = d.shiftRight(1)
            s++
        }
        val nMinusOne = n.subtract(BigInteger.ONE)
        for (base in SMALL_PRIMES) {
            var x = base.modPow(d, n)
            if (x == BigInteger.ONE || x == nMinusOne) continue
            var composite = true
            var r = 1
            while (r < s) {
                x = x.multiply(x).mod(n)
                if (x == nMinusOne) {
                    composite = false
                    break
                }
                r++
            }
            if (composite) return false
        }
        // Deterministic below 2^64 by the twelve-base bound above; mirrored probabilistically beyond.
        if (n < TWO_POW_64) return true
        return n.isProbablePrime(100)
    }

    /** The smallest prime strictly greater than [n]. */
    fun nextPrime(n: BigInteger): BigInteger {
        var candidate = n.add(BigInteger.ONE)
        if (candidate < TWO) candidate = TWO
        while (!isPrime(candidate)) {
            candidate = candidate.add(BigInteger.ONE)
        }
        return candidate
    }

    /** The largest prime strictly below [n], or `null` when there is none (`n <= 2`). */
    fun previousPrime(n: BigInteger): BigInteger? {
        if (n <= TWO) return null
        var candidate = n.subtract(BigInteger.ONE)
        while (candidate >= TWO && !isPrime(candidate)) {
            candidate = candidate.subtract(BigInteger.ONE)
        }
        return candidate.takeIf { it >= TWO }
    }

    /**
     * The [n]th prime, 1-based, by sieve of Eratosthenes. The sieve size is Rosser's bound
     * `n (ln n + ln ln n)` for `n >= 6` — derived, never a per-answer literal — and `null` outside
     * `1..MAX_NTH_PRIME`.
     */
    fun nthPrime(n: Int): BigInteger? {
        if (n !in 1..MAX_NTH_PRIME) return null
        val bound = if (n < 6) {
            15
        } else {
            (n * (ln(n.toDouble()) + ln(ln(n.toDouble())))).toInt() + 10
        }
        val composite = BooleanArray(bound + 1)
        var count = 0
        for (i in 2..bound) {
            if (composite[i]) continue
            count++
            if (count == n) return BigInteger.valueOf(i.toLong())
            if (i.toLong() * i <= bound) {
                var multiple = i * i
                while (multiple <= bound) {
                    composite[multiple] = true
                    multiple += i
                }
            }
        }
        return null
    }

    /**
     * The prime factors of `|n|`, ascending with multiplicity. `1` answers the empty list; `0` refuses.
     * Trial division by 2 and then the odd numbers, to [MAX_FACTOR_TRIAL] or `sqrt(residual)`,
     * whichever comes first. A surviving residual is emitted exactly when it is prime; a composite
     * residual past the bound is the refusal — a partial list would be a wrong answer wearing a
     * right one's clothes.
     */
    fun primeFactors(n: BigInteger): List<BigInteger>? {
        if (n == BigInteger.ZERO) return null
        var residual = n.abs()
        if (residual == BigInteger.ONE) return emptyList()
        val factors = mutableListOf<BigInteger>()
        fun extract(p: BigInteger) {
            while (residual.mod(p) == BigInteger.ZERO) {
                factors += p
                residual = residual.divide(p)
            }
        }
        extract(TWO)
        var d = 3L
        while (d <= MAX_FACTOR_TRIAL) {
            val divisor = BigInteger.valueOf(d)
            if (divisor.multiply(divisor) > residual) break
            extract(divisor)
            if (residual == BigInteger.ONE) break
            d += 2
        }
        if (residual == BigInteger.ONE) return factors
        return if (isPrime(residual)) {
            factors + residual
        } else {
            null
        }
    }

    /**
     * The positive divisors of `|n|`, ascending, built by multiplying the factorisation's choices
     * together — never by trial up to `n`, which at `10^12` would be the hang the caps exist to refuse.
     */
    fun divisors(n: BigInteger): List<BigInteger>? {
        val factors = primeFactors(n) ?: return null
        var result = listOf(BigInteger.ONE)
        for ((prime, exponent) in factors.groupingBy { it }.eachCount()) {
            val prefixSize = result.size
            var multiplier = BigInteger.ONE
            repeat(exponent) {
                multiplier = multiplier.multiply(prime)
                result = result + result.take(prefixSize).map { it.multiply(multiplier) }
            }
        }
        return result.sorted()
    }

    /** φ(n) over `|n|`: `n` scaled by `(p - 1) / p` for each distinct prime `p`. φ(1) is 1. */
    fun totient(n: BigInteger): BigInteger? {
        if (n == BigInteger.ZERO) return null
        val m = n.abs()
        if (m == BigInteger.ONE) return BigInteger.ONE
        val factors = primeFactors(m) ?: return null
        var result = m
        for (prime in factors.toSet()) {
            result = result.divide(prime).multiply(prime.subtract(BigInteger.ONE))
        }
        return result
    }

    /** The sum of the proper divisors of `|n|` — `0` for `1`, whose only divisor is itself. */
    fun aliquotSum(n: BigInteger): BigInteger? {
        val all = divisors(n) ?: return null
        return all.fold(BigInteger.ZERO, BigInteger::add).subtract(n.abs())
    }

    /** Whether `|n|`'s proper divisors sum to `|n|` itself. */
    fun isPerfect(n: BigInteger): Boolean? {
        val aliquot = aliquotSum(n) ?: return null
        return aliquot == n.abs()
    }
}
