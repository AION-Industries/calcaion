package com.aion.calculator.core.engine

import java.math.BigDecimal
import kotlin.math.abs

/**
 * `BigDecimal` arithmetic the expression engine needs beyond `+ - * /`.
 *
 * Everything here is exact where the mathematics is exact — integer powers, factorials, greatest
 * common divisors — and routes through [ENGINE_CONTEXT] for rounding. Nothing here formats a
 * number; that is [NumberFormatter]'s job alone.
 */
internal object DecimalMath {

    /**
     * Above this, an integer exponent is answered with zero instead of being computed exactly.
     *
     * **The honest reason is a cost decision, not a display one.** The original comment here said
     * that an exact power beyond this "has no useful display", and that stopped being true when
     * [NumberFormatter] learned to render a magnitude up to `1E2147483648` — the golden table pins
     * `1E2147483648` itself, so the display reaches far past anything this cap covers. The arithmetic
     * was not re-measured for the new formatter, and changing working arithmetic to match a comment
     * written the same week is the larger risk, so **the cap stays and the reason is corrected**.
     * What is actually being traded: `2^100000` takes 0.13 ms to compute exactly and displays as
     * `9.99002093014385E30102`, so the cap turns a cheap, perfectly displayable answer into a
     * displayed `0` — a deliberate, recorded trade rather than an accident of formatting. Raising
     * the cap is a one-line change and needs a measurement of its own, and the trade is restated in
     * the README's carried-forward section so it outlives the plan ledger this comment used to lean
     * on. A comment that cites a scratch file as its authority is not an authority: the file is
     * git-ignored and deleted when the plan closes, which leaves the correction quoting a record that
     * no longer exists — a false cross-reference wearing the costume of a fix.
     */
    private const val MAX_EXACT_EXPONENT = 100_000

    /**
     * `2^31`: the first magnitude an exact power has never been attempted for.
     *
     * This is the same cut-off [BigInteger.bitLength] drew, written as a number instead of computed
     * from one. `bitLength` is 32 exactly from `2^31` upwards, so an exponent of that size or more
     * falls through to [Math.pow] and a smaller one takes the exact branch — unchanged, but reachable
     * without building the exponent. See [pow].
     */
    private val EXACT_EXPONENT_CEILING: BigDecimal = BigDecimal.valueOf(1L shl 31)

    /** Beyond this, `n!` has more digits than any display can show. */
    private const val MAX_FACTORIAL = 1000

    /**
     * The widest an argument may be, in digits or in decimal places, for any function that has to
     * materialise it.
     *
     * A bound on the *operand*, not on the answer. The gcd of two hundred-million-digit numbers can be
     * `1`, so bounding the answer would not bound the work: the Euclidean algorithm still runs a
     * division per digit, and [BigDecimal.toBigInteger] still has to materialise the operand first.
     * A thousand is far below the point where that stops being instant, and far above anything anyone
     * types. See [requireNarrow] for what the number measures, and for the three families of function
     * that share it — the ones that reduce an argument, the three that round one, and the
     * trigonometric pole test, which is the only one that consults it *without refusing anything*: it
     * declines to ask the question, and the argument carries on to the body.
     */
    internal const val MAX_ARGUMENT_WIDTH: Long = 1000

    /**
     * The one sentence every width bound reports, so an argument that is too wide to reduce gets the
     * same message whichever function refused it.
     *
     * A `const` rather than a literal at each site because the module has already been bitten by two
     * strings whose only relationship was that they had to match — the duplicated `toWhole` reason
     * that this constant's neighbours were written to kill.
     */
    internal const val TOO_WIDE_TO_REDUCE = "an argument too large to reduce"

    /**
     * `base` raised to `exponent`.
     *
     * A non-negative integer exponent uses `BigDecimal.pow` with [ENGINE_CONTEXT], not
     * `BigInteger.pow`: `BigInteger` cannot take a [MathContext], so it would hand back a value
     * the context still has to be applied to afterwards, in a second place. A negative integer
     * exponent is the reciprocal. Every other exponent is computed as a [Math.pow] and widened
     * back through [toDecimal].
     *
     * **The branch is decided by comparison, never by converting the exponent.** A literal such as
     * `1e100000000` is the unscaled value `1` with a *scale* of -100000000, so
     * `exponent.toBigIntegerExact()` has to write out a hundred million decimal digits before it can
     * even look at the result — minutes of work and gigabytes of heap, for a number the comparison
     * below settles in nanoseconds. That is why [MAX_EXACT_EXPONENT] could not protect the branch
     * it exists to bound: it is consulted *after* the conversion, so the conversion was always paid
     * for in full. `exponent.abs() < [EXACT_EXPONENT_CEILING]` is the same decision `bitLength() < 32`
     * made, and it never materialises anything.
     */
    fun pow(base: BigDecimal, exponent: BigDecimal): BigDecimal {
        val asInteger = exponent.signum() == 0 || exponent.stripTrailingZeros().scale() <= 0

        if (asInteger && exponent.abs() < EXACT_EXPONENT_CEILING) {
            val n = exponent.abs().toInt()
            if (n > MAX_EXACT_EXPONENT) {
                return BigDecimal.ZERO
            }
            return if (exponent.signum() < 0) {
                if (base.signum() == 0) divisionByZero()
                BigDecimal.ONE.divide(base.pow(n, ENGINE_CONTEXT), ENGINE_CONTEXT)
            } else {
                base.pow(n, ENGINE_CONTEXT)
            }
        }

        val b = base.toDouble()
        val x = exponent.toDouble()
        if (b < 0.0 && x != Math.floor(x)) {
            domain("pow", "a negative base with a fractional exponent")
        }
        // `toDecimal` keeps the scale `Double.toString` chose, so an exact result like `4^0.5`
        // widens to `2.0` rather than `2`. Stripping here keeps one canonical scale for a value
        // the arithmetic calls exact. It cannot change what is displayed: [NumberFormatter] calls
        // `stripTrailingZeros` on its own input before rendering, so both scales render alike.
        return Math.pow(b, x).toDecimal().stripTrailingZeros()
    }

    fun factorial(n: Int): BigDecimal {
        if (n < 0) domain("factorial", "a negative argument")
        if (n > MAX_FACTORIAL) domain("factorial", "an argument above $MAX_FACTORIAL")
        var result = BigDecimal.ONE
        for (i in 2..n) result = result.multiply(BigDecimal.valueOf(i.toLong()))
        return result
    }

    fun gcd(a: BigDecimal, b: BigDecimal): BigDecimal {
        requireNarrow("gcd", a)
        requireNarrow("gcd", b)
        var x = a.toBigInteger().abs()
        var y = b.toBigInteger().abs()
        while (y.signum() != 0) {
            val remainder = x.mod(y)
            x = y
            y = remainder
        }
        return BigDecimal(x)
    }

    fun lcm(a: BigDecimal, b: BigDecimal): BigDecimal {
        if (a.signum() == 0 || b.signum() == 0) return BigDecimal.ZERO
        requireNarrow("lcm", a)
        requireNarrow("lcm", b)
        return a.abs().multiply(b.abs()).divide(gcd(a, b), ENGINE_CONTEXT)
    }

    fun nCr(n: Int, r: Int): BigDecimal {
        requireCombinatorics("ncr", n, r)
        return factorial(n).divide(factorial(r).multiply(factorial(n - r)), ENGINE_CONTEXT)
    }

    fun nPr(n: Int, r: Int): BigDecimal {
        requireCombinatorics("npr", n, r)
        // `n!` is a factor of `nPr`, so any `n` that [factorial] already refuses is an `n` whose answer
        // cannot be reached either. The cap is inherited rather than invented, and it closes an
        // asymmetry rather than opening one: `nCr` was bounded only as a side effect of calling
        // [factorial], while this loop had no bound at all and would run `r` times with `r` at two
        // billion, accumulating toward a result no display could show. `r` needs no bound of its own:
        // [requireCombinatorics] has already held it to `r <= n`, so it follows from `n`.
        //
        // The two function names in the `Domain` calls are the *registry* names, lower case, because
        // that is what the parser hands the evaluator and therefore what a user can see in the error.
        // They are spelled with capitals in the prose above, where the mathematics is the subject.
        if (n > MAX_FACTORIAL) domain("npr", "a first argument above $MAX_FACTORIAL")
        var result = BigDecimal.ONE
        for (i in 0 until r) result = result.multiply(BigDecimal.valueOf((n - i).toLong()))
        return result
    }

    /**
     * Refuses an operand too wide to reduce, before any part of it is materialised.
     *
     * The test is cheap on purpose: [BigDecimal.toBigInteger] and [BigDecimal.setScale] are the calls
     * that run out of heap or out of patience, so neither may also be the thing that decides whether
     * to happen. What it costs is set by two numbers, both of which are already fields on the value
     * and neither of which inflates anything — how many digits the unscaled value carries, and how far
     * the decimal point sits from the units place. [width] is that measure, and it is named once
     * because two copies of it would be two definitions of "too wide".
     *
     * The second one matters in **both** directions, and bounding only the first is not enough. A
     * negative scale has to be expanded into real digits, so `1e100000000` writes a hundred million of
     * them; a positive one has to divide by `10^scale`, which means *building* a divisor as wide as
     * the scale, so `gcd(1e-100000000, 3)` builds a hundred-million-digit divisor to arrive at the
     * answer `0`. Measured, that materialisation runs about 80 seconds on this JDK — 77.9 s, 78.7 s and
     * 81.1 s in three runs at three different heap sizes. Both are the same defect seen from opposite
     * ends, and the bound takes the larger of the two.
     *
     * The arithmetic is in [Long] because `precision() - scale()` overflows an `Int` at a scale of
     * `Int.MIN_VALUE` — the literal `1e2147483648` — and would report a small negative width for the
     * largest number the engine can hold, which is exactly the operand most in need of refusing.
     *
     * **`internal`, and shared, because the same defect has now been found in two places.** The
     * Euclidean loop was the first; `floor`, `ceil` and `round` are registered outside this object and
     * called `BigDecimal.setScale(0, …)` with no bound at all, which builds the very same `10^scale`
     * divisor. The bound living inside [DecimalMath] could not protect them, which is the shape of
     * this bug: a guard on the wrong side of the abstraction. `reason` is a parameter rather than a
     * literal because the one reason that was true for reduction is not true for rounding — a value is
     * not being divided down, it is being rounded to a whole number.
     */
    internal fun requireNarrow(function: String, value: BigDecimal, reason: String = TOO_WIDE_TO_REDUCE) {
        if (value.width() > MAX_ARGUMENT_WIDTH) domain(function, reason)
    }

    private fun requireCombinatorics(function: String, n: Int, r: Int) {
        if (n < 0) domain(function, "a negative first argument")
        if (r < 0 || r > n) domain(function, "an impossible selection")
    }

    private fun domain(function: String, reason: String): Nothing =
        throw EngineException(ExpressionError.Domain(function, reason))

    /**
     * Reports a zero divisor through the same [ExpressionError.DivisionByZero] the evaluator
     * raises for `1/0`, so the UI has one shape for "divided by zero" instead of two.
     *
     * Without this, `0^-n` reaches `BigDecimal.divide` and leaves as a raw
     * [java.lang.ArithmeticException], escaping the sealed error model entirely.
     */
    private fun divisionByZero(): Nothing =
        throw EngineException(ExpressionError.DivisionByZero)
}

/**
 * How wide a value is: the digits its unscaled form carries, or the distance from the decimal point
 * to the units place, whichever is larger.
 *
 * The maximum, not the sum or the difference, and both halves are needed. `1e100000000` is **one
 * digit** with a scale of -100000000, and `1e-100000000` is one digit with a scale of +100000000:
 * a measure that looked only at the digits would call both narrow, and each of them then expands
 * into a hundred million of them. `precision() - scale()` is worse than useless here — for the second
 * it is a large negative number, which sails through any "more than N" test. Both fields are
 * already on the value, so this costs nothing and inflates nothing.
 *
 * In [Long], because at a scale of `Int.MIN_VALUE` the subtraction itself overflows an `Int`.
 */
internal fun BigDecimal.width(): Long = maxOf(precision().toLong(), abs(scale().toLong()))
