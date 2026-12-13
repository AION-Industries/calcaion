package com.aion.calculator.core.engine

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberTheoryMathTest {

    private fun bi(text: String): BigInteger = BigInteger(text)

    @Test
    fun `primality edges`() {
        assertFalse(NumberTheoryMath.isPrime(bi("-7")))
        assertFalse(NumberTheoryMath.isPrime(BigInteger.ZERO))
        assertFalse(NumberTheoryMath.isPrime(BigInteger.ONE))
        assertTrue(NumberTheoryMath.isPrime(bi("2")))
        assertTrue(NumberTheoryMath.isPrime(bi("97")))
        assertTrue(NumberTheoryMath.isPrime(bi("999983")))
        // 561 = 3 x 11 x 17 is the first Carmichael number: it fools Fermat-style probable-prime
        // shortcuts, so a true answer here pins a real primality decision, not a shortcut.
        assertFalse(NumberTheoryMath.isPrime(bi("561")))
    }

    @Test
    fun `next and previous prime are strict neighbours`() {
        assertEquals(bi("101"), NumberTheoryMath.nextPrime(bi("97")))
        assertEquals(bi("89"), NumberTheoryMath.previousPrime(bi("97")))
        assertEquals(bi("3"), NumberTheoryMath.nextPrime(bi("2")))
        assertNull(NumberTheoryMath.previousPrime(bi("2")))
        assertEquals(bi("2"), NumberTheoryMath.nextPrime(bi("-5")))
        assertEquals(bi("2"), NumberTheoryMath.previousPrime(bi("3")))
    }

    @Test
    fun `the nth prime by sieve, with the cap as a refusal`() {
        assertEquals(bi("2"), NumberTheoryMath.nthPrime(1))
        assertEquals(bi("97"), NumberTheoryMath.nthPrime(25))
        assertEquals(bi("7919"), NumberTheoryMath.nthPrime(1000))
        assertEquals(bi("104729"), NumberTheoryMath.nthPrime(10_000))
        assertNull(NumberTheoryMath.nthPrime(0))
        assertNull(NumberTheoryMath.nthPrime(-3))
        assertNull(NumberTheoryMath.nthPrime(10_001))
    }

    @Test
    fun `factorisation carries multiplicity and the sign is dropped`() {
        assertEquals(listOf("2", "2", "2", "3", "3", "5").map(::bi), NumberTheoryMath.primeFactors(bi("360")))
        assertEquals(listOf("2", "2", "3").map(::bi), NumberTheoryMath.primeFactors(bi("-12")))
        assertEquals(emptyList<BigInteger>(), NumberTheoryMath.primeFactors(BigInteger.ONE))
        assertNull(NumberTheoryMath.primeFactors(BigInteger.ZERO))
    }

    @Test
    fun `a prime residual past the trial bound is still an answer`() {
        // 1000003 is prime and sits just past MAX_FACTOR_TRIAL = 1000000.
        assertEquals(listOf(bi("1000003")), NumberTheoryMath.primeFactors(bi("1000003")))
        // The product of two such primes leaves a composite residual the trial bound cannot split:
        // the refusal, not a partial factor list, is the answer (D-P4-5).
        val semiprime = bi("1000003").multiply(bi("1000033"))
        assertNull(NumberTheoryMath.primeFactors(semiprime))
    }

    @Test
    fun `divisors are built from the factorisation`() {
        assertEquals(listOf("1", "2", "4", "7", "14", "28").map(::bi), NumberTheoryMath.divisors(bi("28")))
        assertEquals(listOf(BigInteger.ONE), NumberTheoryMath.divisors(BigInteger.ONE))
        assertEquals(listOf("1", "2", "3", "4", "6", "12").map(::bi), NumberTheoryMath.divisors(bi("-12")))
        assertNull(NumberTheoryMath.divisors(BigInteger.ZERO))
        // 360 = 2^3 x 3^2 x 5, so (3+1)(2+1)(1+1) = 24 divisors, the largest being 360 itself.
        val divisors360 = NumberTheoryMath.divisors(bi("360"))!!
        assertEquals(24, divisors360.size)
        assertEquals(bi("360"), divisors360.last())
    }

    @Test
    fun `totient counts the numbers coprime to n`() {
        assertEquals(bi("6"), NumberTheoryMath.totient(bi("9")))
        assertEquals(BigInteger.ONE, NumberTheoryMath.totient(BigInteger.ONE))
        assertEquals(bi("12"), NumberTheoryMath.totient(bi("36")))
        assertNull(NumberTheoryMath.totient(BigInteger.ZERO))
    }

    @Test
    fun `perfect numbers by their proper-divisor sum`() {
        assertEquals(bi("16"), NumberTheoryMath.aliquotSum(bi("12")))
        assertEquals(BigInteger.ZERO, NumberTheoryMath.aliquotSum(BigInteger.ONE))
        assertNull(NumberTheoryMath.aliquotSum(BigInteger.ZERO))
        assertEquals(true, NumberTheoryMath.isPerfect(bi("6")))
        assertEquals(true, NumberTheoryMath.isPerfect(bi("28")))
        assertEquals(false, NumberTheoryMath.isPerfect(bi("12")))
        assertNull(NumberTheoryMath.isPerfect(BigInteger.ZERO))
    }

    @Test
    fun `consecutive integers share no prime factor`() {
        val left = NumberTheoryMath.primeFactors(bi("14"))!!.toSet()
        val right = NumberTheoryMath.primeFactors(bi("15"))!!.toSet()
        assertTrue(left.intersect(right).isEmpty())
        assertEquals(listOf("2", "7").map(::bi), NumberTheoryMath.primeFactors(bi("14")))
        assertEquals(listOf("3", "5").map(::bi), NumberTheoryMath.primeFactors(bi("15")))
    }
}
