package com.aion.calculator.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluatorTest {

    private fun run(source: String): String {
        val result = Engine().evaluate(source)
        return (result.getOrNull() ?: error("expected a value, got ${result.errorOrNull()}")).formatted()
    }

    private fun failWith(source: String): ExpressionError {
        val result = Engine().evaluate(source)
        val error = result.errorOrNull() ?: error("expected an error, got ${result.getOrNull()}")
        return error
    }

    @Test
    fun `arithmetic respects precedence and parentheses`() {
        assertEquals("14", run("2+3*4"))
        assertEquals("20", run("(2+3)*4"))
        assertEquals("50", run("2+3*4^2"))
    }

    @Test
    fun `thousands separate and fractions keep their digits`() {
        assertEquals("44,100", run("2450*18"))
        assertEquals("0.333333333333333", run("1/3"))
    }

    @Test
    fun `a non integer factorial operand is a domain error not a truncation`() {
        assertEquals(ExpressionError.Domain("factorial", "an argument that is not a whole number"), failWith("5.5!"))
    }

    @Test
    fun `unary minus and exponent follow the grammar`() {
        assertEquals("-4", run("-2^2"))
        assertEquals("4", run("(-2)^2"))
        assertEquals("0.125", run("2^-3"))
    }

    @Test
    fun `postfix factorial and percent`() {
        assertEquals("120", run("5!"))
        assertEquals("0.5", run("50%"))
    }

    @Test
    fun `pipe is absolute value`() {
        assertEquals("3", run("|-3|"))
        assertEquals("3", run("|-2-1|"))
    }

    @Test
    fun `constants resolve`() {
        assertEquals("3.14159265358979", run("π"))
        assertEquals("2.71828182845905", run("e"))
        assertEquals("299,792,458", run("c"))
    }

    @Test
    fun `scientific notation wins over the e constant`() {
        assertEquals("2,000", run("2e3"))
    }

    @Test
    fun `the e constant is reachable when not part of a number`() {
        assertEquals("5.43656365691809", run("2*e"))
    }

    @Test
    fun `variables resolve and persist across calls`() {
        val engine = Engine()
        engine.bind("x", java.math.BigDecimal("5"))
        assertEquals("25", engine.evaluate("x^2").getOrThrow().formatted())
        // A second call, and a second name. The first binding is still there afterwards, so this
        // pins persistence across calls rather than one lookup that happened to succeed.
        engine.bind("y", java.math.BigDecimal("7"))
        assertEquals("12", engine.evaluate("x+y").getOrThrow().formatted())
    }

    @Test
    fun `an unknown identifier is an error naming it`() {
        assertEquals(ExpressionError.UnknownIdentifier("q"), failWith("q + 1"))
    }

    @Test
    fun `an unknown function is an error naming it`() {
        assertEquals(ExpressionError.UnknownIdentifier("frobnicate"), failWith("frobnicate(1)"))
    }

    @Test
    fun `a syntax error carries a zero based position`() {
        val error = failWith("1+") as ExpressionError.Syntax
        assertEquals(2, error.position)
    }

    @Test
    fun `division by zero is reported as itself`() {
        assertEquals(ExpressionError.DivisionByZero, failWith("1/0"))
    }

    @Test
    fun `a domain error names the function`() {
        assertEquals(ExpressionError.Domain("sqrt", "a negative argument"), failWith("sqrt(-1)"))
    }

    @Test
    fun `an arity error names the function`() {
        assertEquals(ExpressionError.Arity("sin", 1, 1, 2), failWith("sin(1,2)"))
    }

    @Test
    fun `a variable name keeps its case`() {
        val engine = Engine()
        engine.bind("X", java.math.BigDecimal("1"))
        // The lowercase name is a *different* name, so the error has to say which one was missing.
        // A bare `isFailure` would also pass on an engine that failed every input, and would pass
        // whether or not the uppercase binding the test just made resolved at all.
        assertEquals(ExpressionError.UnknownIdentifier("x"), engine.evaluate("x").errorOrNull())
        assertEquals("1", engine.evaluate("X").getOrThrow().formatted())
    }

    @Test
    fun `evaluate never throws for any malformed input`() {
        for (bad in listOf("", "1+", "(1", "|", "((()))", ",", "1..2", "%%%", "1,2")) {
            val result = Engine().evaluate(bad)
            assertTrue("expected failure for '$bad'", result.isFailure)
        }
    }

    @Test
    fun `a result the numeric range cannot hold is an error and not a crash`() {
        // These are exactly the failures the malformed-input table above cannot reach: the expression
        // parses, and the damage happens in an arithmetic operation *below* the parser. A literal
        // already at the edge of the `Int` scale range, multiplied or divided past it, makes
        // `BigDecimal` throw a raw `ArithmeticException` ("Overflow" / "Underflow") instead of an
        // engine error — a real value with no encoding in the engine's numeric type, which is the
        // situation `Double.toDecimal` already reports as `NotFinite` for NaN and the infinities.
        for (source in listOf(
            "1e2147483647^2", "1e2147483647^3", "1e-2147483647^2", "1e-2147483647^3",
            "1e-2147483647^4", "1e-2147483647/3", "1e-2147483647%", "1/(1e2147483647)",
        )) {
            val error = Engine().evaluate(source).errorOrNull()
            assertEquals("wrong error for '$source'", ExpressionError.NotFinite, error)
        }
    }

    @Test(timeout = 5000)
    fun `an astronomical exponent is answered at once instead of expanded`() {
        // `BigDecimal("1e100000000")` is the unscaled value 1 carrying a *scale* of -100000000, so
        // converting it to a `BigInteger` in order to read its `bitLength` has to write out a hundred
        // million decimal digits first. `pow` has to choose its branch by comparison instead; the
        // timeout is what makes a regression here a failed test rather than a hung suite.
        assertEquals(ExpressionError.NotFinite, Engine().evaluate("2^1e100000000").errorOrNull())
    }

    @Test
    fun `a result at the top of the scale range still reaches the display`() {
        // The engine hands `1e2147483648` back as a finished value — unscaled 1, scale
        // `Int.MIN_VALUE` — so the first render of it must not throw. Evaluation already succeeded;
        // this is the other half of the path, and it used to end in `ArithmeticException: Overflow`.
        assertEquals("1E2147483648", Engine().evaluate("1e2147483648").getOrThrow().formatted())
    }

    @Test(timeout = 5000)
    fun `an operand too wide to reduce is an error and not a crash`() {
        // These reach the engine as ordinary typed input. Both used to answer by materialising it —
        // an `OutOfMemoryError` — and an `Error` is not an `ArithmeticException`, so the `catch` at
        // the evaluator's boundary cannot see it, and that catch is deliberately not widened: the
        // bound is the only thing that stops this from reaching it. `Domain` rather than `NotFinite`,
        // because the gcd of these two arguments is finite and representable — the true answer is the
        // larger argument — so "not finite" would be a lie about the mathematics.
        for (source in listOf("gcd(1e5000, 2)", "gcd(1e-5000, 2)", "gcd(1e100000000, 2)", "lcm(1e100000000, 2)")) {
            val error = Engine().evaluate(source).errorOrNull()
            assertTrue("expected a Domain error for '$source', got $error", error is ExpressionError.Domain)
        }
    }

    /**
     * The same defect in `floor`, `ceil` and `round`, one layer up, reached by a shorter expression.
     *
     * `setScale(0, …)` is not the free operation it looks like: rounding to zero decimal places means
     * dividing by `10^scale`, so it *builds* a divisor as wide as the scale and then divides by it.
     * `round(1e-100000000)` is nineteen typed characters and measured **about 80 seconds** on this JDK
     * before the bound was called from these three bodies — 78.9 s, 80.7 s and 81.1 s in three runs at
     * three different heap sizes, so the figure belongs to the scale rather than to the machine. The
     * bound had existed all along inside `DecimalMath` for `gcd` and `lcm`, which is precisely why
     * this survived a review that looked for the `gcd` case: a guard
     * on the wrong side of the abstraction protects only what is behind it.
     *
     * `Domain` and not `NotFinite`, on the same ground as `gcd` above: `round(1e-100000000)` is 0 and
     * is perfectly well defined, so an engine that says "not finite" is describing itself rather than
     * the mathematics. The reason string is the one these functions own and is pinned exactly, because
     * it is a *new* string — the reduction reason is not true here, a value is not being divided down.
     *
     * Both directions of the decimal point are in the list because the cost is in both: a large
     * positive scale builds a divisor, and a large negative one expands into digits. The timeout is
     * the assertion as much as the error is, for the reason the sibling test above gives.
     */
    @Test(timeout = 5000)
    fun `an argument too wide to round is an error rather than a divisor nobody can build`() {
        for (function in listOf("floor", "ceil", "round")) {
            for (huge in listOf("1e-100000000", "1e100000000", "1e-5000", "1e-1001")) {
                val source = "$function($huge)"
                val expected = ExpressionError.Domain(function, "an argument too wide to round to a whole number")
                assertEquals("expression: $source", expected, Engine().evaluate(source).errorOrNull())
            }
        }
        // And the narrow side of the same bound still answers, so a later tightening cannot be mistaken
        // for a fix. A thousand decimal places is the widest allowed and `1e-1000` sits exactly on it;
        // 10^-1000 is under one, so floor is 0, ceil is 1, and a half-up rounding of a positive value
        // smaller than a half is 0. Measured, the three calls take 1.4 ms each at that width.
        for ((source, expected) in listOf(
            "floor(1e-1000)" to "0",
            "ceil(1e-1000)" to "1",
            "round(1e-1000)" to "0",
            "round(3.5)" to "4",
            "round(-3.5)" to "-4",
        )) {
            assertEquals("expression: $source", expected, run(source))
        }
    }

    @Test
    fun `the combinatorics functions are reachable from the engine`() {
        // Through the parser, not the registry — which is the whole point. The parser folds a call
        // name to lower case before the evaluator looks it up, so a key registered with capitals
        // matches no spelling at all and the function is dead from the user's side while every test
        // that calls the registry directly still passes. `nCr` and `nPr` shipped that way.
        assertEquals("10", run("nCr(5, 2)"))
        assertEquals("20", run("nPr(5, 2)"))
    }

    @Test
    fun `a function name is case insensitive even when it looks case sensitive`() {
        // `ncr` and `npr` are the only names a user would naturally type with capitals, because that
        // is how the mathematics is written, so they are where "a function name is case insensitive"
        // is easiest to get wrong and hardest to notice. One test over every spelling beats three
        // that each only prove one of them resolves.
        for (spellings in listOf(
            listOf("ncr", "nCr", "NCR"),
            listOf("npr", "nPr", "NPR"),
        )) {
            val expected = run("${spellings.first()}(5, 2)")
            for (spelling in spellings) {
                assertEquals(
                    "'$spelling(5, 2)' should match '${spellings.first()}(5, 2)'",
                    expected,
                    run("$spelling(5, 2)"),
                )
            }
        }
    }

    @Test
    fun `the angle mode is a setting and switching it keeps every binding`() {
        val engine = Engine()
        engine.bind("x", java.math.BigDecimal("1"))
        assertEquals("0.5", engine.evaluate("sin(30)*x").getOrThrow().formatted())

        // The same engine, the same expression, the same bound name: only the unit moved. A `val`
        // here would force a caller to build a second `Engine`, which is what would silently lose
        // `x` — so the second assertion is the part that makes this a regression test.
        engine.context.angleMode = AngleMode.RADIANS
        assertEquals("-0.988031624092862", engine.evaluate("sin(30)*x").getOrThrow().formatted())
        assertEquals("1", engine.evaluate("x").getOrThrow().formatted())
    }

    private fun Value.formatted(): String = NumberFormatter.format(scalar().value)

    private fun Value.scalar(): Value.Scalar {
        assertTrue("expected a scalar, was $this", this is Value.Scalar)
        return this as Value.Scalar
    }
}
