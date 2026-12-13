package com.aion.calculator.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The engine's main correctness gate.
 *
 * Most rows are an expression and the exact display string it must produce; the rest assert that
 * [Engine.evaluate] never throws and a bad expression comes back as a failed `Result` rather than as a
 * value. The strings are the display contract, not the internal value: they are what `NumberFormatter`
 * produces, so a change to grouping, precision or the scientific-notation threshold fails here.
 *
 * **A row belongs here for anything a user can observe, not only for interactions.** An earlier version
 * of this rule said a row was added "when the risk is *interaction*", and about half the file does not
 * honour it — `round(3.4)`, `abs(-7)`, `sign(0)`, `sinh(0)` and the logarithm rows are single-function
 * evaluations, pinned here and in `FunctionRegistryTest` alike. The duplication is the design, not an
 * oversight: this is the one place to read the whole contract end to end.
 */
class GoldenTableTest {

    private fun check(vararg rows: Pair<String, String>) {
        rows.forEach { (expression, expected) ->
            val result = Engine().evaluate(expression)
            // The error rides along in the message because a row that fails on `null` cannot be
            // triaged: "the engine answered 4" and "the engine raised a domain error" both print it.
            assertEquals("expression: $expression, error: ${result.errorOrNull()}", expected, display(result))
        }
    }

    /** The display string a [Result] carries, or null when it carries none. */
    private fun display(result: Result<Value>): String? =
        (result.getOrNull() as? Value.Scalar)?.value?.let { NumberFormatter.format(it) }

    /** The same contract for the other half of what ships: the exact sentence an error shows a user. */
    private fun checkMessages(vararg rows: Pair<String, String>) {
        for ((expression, expected) in rows) {
            val error = Engine().evaluate(expression).errorOrNull()
            assertEquals("expression: $expression, error: $error", expected, error?.message)
        }
    }

    @Test
    fun `precedence and grouping`() = check(
        "2+3*4" to "14",
        "(2+3)*4" to "20",
        "2+3*4^2" to "50",
        "2450*18" to "44,100",
        "1+2+3+4+5+6+7+8+9+10" to "55",
        "2-3-4" to "-5",
        "100/4/5" to "5",
        "2*3+4*5" to "26",
        "1-2*3" to "-5",
    )

    @Test
    fun `powers`() = check(
        "2^10" to "1,024",
        "2^0" to "1",
        "0^0" to "1",
        "(-2)^3" to "-8",
        "9^(1/2)" to "3",
        "2^3^2" to "512",
    )

    @Test
    fun `unary and postfix`() = check(
        "-2^2" to "-4",
        "-2^-2" to "-0.25",
        "5!" to "120",
        "0!" to "1",
        "50%" to "0.5",
        // `200 + 10%` is 200.1 and not 220, and that is the spec, not a bug in the row: postfix `%` is
        // divide-by-100 and the "ten percent of two hundred" behaviour every phone calculator ships is
        // explicitly not implemented, so the parse is `(200 + (10%))`. It is commented *here* because a
        // maintainer who reads `200.1` beside `200 + 10%` will read it as a defect and fix it — and
        // because the plan, the ledger and the README each claim this row is documented, which until
        // this comment was true only in files deleted when the plan closes.
        "200+10%" to "200.1",
        "3!!" to "720",
    )

    @Test
    fun `absolute value and parentheses`() = check(
        "|-3|" to "3",
        "|-2-1|" to "3",
        "(|4-9|)*2" to "10",
        "((2+3)*4)-5" to "15",
    )

    @Test
    fun `fractions and precision`() = check(
        "1/3" to "0.333333333333333",
        "2/3" to "0.666666666666667",
        "1/8" to "0.125",
        "355/113" to "3.14159292035398",
        "0.1+0.2" to "0.3",
        "1.1*3" to "3.3",
    )

    @Test
    fun `constants and the exponent collision`() = check(
        "2e3" to "2,000",
        "2e-3" to "0.002",
        "e" to "2.71828182845905",
        "2*e" to "5.43656365691809",
        "c/1000" to "299,792.458",
    )

    // The threshold itself, on both edges, reached through the whole path. `NumberFormatterTest` pins
    // 21 and -7 correctly, but on literals handed straight to `format`, so the *comparison* at those
    // figures had never been decided on a value from the engine. The upper branch had been reached —
    // `1e2147483648` below renders as `1E2147483648` — but only far above the threshold, where any
    // constant from 2 to 2147483648 takes the same branch. Each row sits *on* a boundary, so moving
    // either constant fails all four.
    @Test
    fun `the scientific notation threshold is reached through the engine`() = check(
        // Multiplying by one is deliberate: it puts the value through `multiply(_, ENGINE_CONTEXT)`, so
        // the row also pins that a 15-digit multiply leaves a 21-digit value's scale alone.
        "1e20*1" to "100,000,000,000,000,000,000",
        "1e21" to "1E21",
        "1e-6" to "0.000001",
        "1e-7" to "1E-7",
    )

    @Test
    fun `rounding and sign functions`() = check(
        "round(3.4)" to "3",
        "round(3.5)" to "4",
        "round(-3.5)" to "-4",
        "floor(3.9)" to "3",
        "ceil(3.1)" to "4",
        "abs(-7)" to "7",
        "sign(-3)" to "-1",
        "sign(0)" to "0",
    )

    @Test
    fun `trigonometry in degrees`() = check(
        "sin(30)" to "0.5",
        "cos(60)" to "0.5",
        "tan(45)" to "1",
        "asin(1)" to "90",
        "atan(1)" to "45",
    )

    @Test
    fun `hyperbolic functions`() = check(
        "sinh(0)" to "0",
        "cosh(0)" to "1",
        "tanh(0)" to "0",
        "asinh(0)" to "0",
        // Zero is the degenerate argument for the first four, and it is exactly where the two routings
        // agree: every hyperbolic body answers 0 or 1 there whether or not it converts its argument to
        // radians, so these four rows could not have caught the defect this plan actually shipped and
        // fixed — every hyperbolic function routed through the angle conversion, so `sinh(1)` answered
        // `sinh(toRadians(1))`, which is 0.0174541786295951 here and not the 0.0175 an earlier version
        // of this comment claimed. The pairs below are the same four where the routings disagree, plus
        // `csch`, which had no non-zero assertion in the module at all.
        "sinh(1)" to "1.1752011936438",
        "cosh(1)" to "1.54308063481524",
        "tanh(1)" to "0.761594155955765",
        "asinh(0.001)" to "0.000999999833333408",
        // 1/sinh(1) = 1/((e - 1/e)/2) = 0.85091812823932154513... from a sixty-digit e, so the
        // fifteen-digit display is 0.850918128239322, and the double agrees: the sixteenth digit is a 5
        // with more after it in both, so the rounding is not a tie.
        "csch(1)" to "0.850918128239322",
        "ln(e)" to "1",
        "log(1000)" to "3",
        "log2(256)" to "8",
    )

    /**
     * `exp`, `φ` and `g` — a function asserted only at zero and two constants with no row at all.
     *
     * `exp` was pinned at `exp(0)` = 1, which is the blind spot the hyperbolic routing bug lived in, and
     * `exp(2)` is not: e² = 7.3890560989306502272… from a sixty-digit e, so the display is
     * 7.38905609893065 with a 0 in the sixteenth place. `φ` and `g` are here for a different reason — a
     * constant registered under a name the parser cannot reach is dead, which is how `nCr` and `nPr` were
     * dead while every registry-level test passed. `φ` is the golden ratio to fifteen digits and `g` is
     * standard gravity, exact as written.
     */

    @Test
    fun `the exponential and the two constants that had no row`() = check(
        "exp(2)" to "7.38905609893065",
        "φ" to "1.61803398874989",
        "g" to "9.80665",
    )

    // The other half of the same claim, from the side the degree rows cannot see. The degree rows fail
    // loudly if a hyperbolic body is routed through `toAngle`, because the answer is then a small number
    // instead of 1.175. The defect they *cannot* see is the mirror of that: a body that converts only in
    // `RADIANS` mode, correct in degrees and wrong in radians — and in radians mode the conversion is
    // the identity, which is why only this row can see that one.
    @Test
    fun `the angle mode does not reach a hyperbolic function`() {
        val result = Engine(EvalContext(AngleMode.RADIANS)).evaluate("sinh(1)")
        assertEquals("expression: sinh(1) in radians, error: ${result.errorOrNull()}", "1.1752011936438", display(result))
    }

    @Test
    fun `number theory`() = check(
        "gcd(12,18)" to "6",
        "gcd(-12,18)" to "6",
        "lcm(12,18)" to "36",
        "nCr(5,2)" to "10",
        "nPr(5,2)" to "20",
        // `mod` is documented as the remainder, and for a positive argument the remainder and a
        // floor-modulo are the same number — which is what made `mod(7,3)` blind to the difference.
        // `mod(-7,3)` splits them: remainder gives -1, floor-modulo gives 2. `gcd(-12,18)` is here for
        // the same reason, and nothing equivalent stood next to it.
        "mod(7,3)" to "1",
        "mod(-7,3)" to "-1",
        "min(3,1,2)" to "1",
        "max(3,1,2)" to "3",
    )

    /**
     * The sentence the user is actually shown, pinned exactly.
     *
     * Spec §3.4.4 says every error's message "ships in the UI", and until this row **no row in the gate
     * pinned one** — the six expressions below were only asserted to fail, so `sqrt(-1)` could have
     * reported `NotFinite` and every row here would still have passed. The strings come from
     * [ExpressionError]'s own templates, not from a run: `Domain` is `"$function is undefined for
     * $reason"`, and `Syntax` adds one to the zero-based position, because the caret goes on a character
     * the user can see.
     */
    @Test
    fun `every message the user is shown is pinned and not merely its presence`() = checkMessages(
        "1/0" to "Division by zero",
        "1/(2-2)" to "Division by zero",
        "sqrt(-1)" to "sqrt is undefined for a negative argument",
        "ln(0)" to "ln is undefined for a non-positive value",
        "log(-1)" to "log is undefined for a non-positive value",
        "5.5!" to "factorial is undefined for an argument that is not a whole number",
        "mod(1e16, 3)" to "mod is undefined for an argument too large to reduce",
        "round(1e-100000000)" to "round is undefined for an argument too wide to round to a whole number",
        "tan(90)" to "tan is undefined for an argument that is an odd multiple of 90 degrees",
        "sin(1,2)" to "sin needs 1 argument(s), got 2",
        "zzz" to "Unknown name 'zzz'",
        "1+" to "Expected a value at position 3",
    )

    /**
     * The defects that review found during Plan 3, pinned here so they cannot return.
     *
     * **One of these four rows is new, and a reader who assumes four will be misled.** `2^2147483647`
     * has no end-to-end pin anywhere else: nothing else routes the exact-exponent cap through the
     * parser, the evaluator, the formatter and the display edge, and the cap is the part that regresses
     * into a hang rather than a wrong digit. The other three are display assertions the module already
     * has, and they stay because `EvaluatorTest`'s casing loop compares each spelling against *the
     * first spelling* rather than a literal. Earlier wording claimed none of the three had ever been
     * checked as a `NumberFormatter` output, which was false.
     */


    @Test
    fun `regressions found during Plan 3 stay fixed`() = check(
        // `NumberFormatter` used to throw `ArithmeticException: Overflow` on this one.
        "1e2147483648" to "1E2147483648",
        // The exact-exponent cap, which now has to be reached without materialising the exponent.
        "2^2147483647" to "0",
        // `nCr`/`nPr` were registered camelCase and the parser folds, so they were dead in every
        // casing. Every spelling must reach the same answer.
        "ncr(5,2)" to "10",
        "NCR(5,2)" to "10",
    )

    @Test(timeout = 5000)
    fun `the integer theory operands are bounded rather than hung on`() {
        // The timeout is the assertion as much as the `isFailure` is: a removed bound does not answer
        // wrongly, it runs — `gcd(1e-100000000, 3)` took about 80 seconds before `requireNarrow` — and
        // there is no global JUnit timeout in this module, so without one this is a hung suite rather
        // than a red one. Only `gcd(1e-100000000, 2)` needs it: it is the one expression here with no
        // other end-to-end pin. `nPr(1001, 0)` fails fast if its cap goes.
        for (expression in listOf("gcd(1e100000000, 2)", "gcd(1e-100000000, 2)", "nPr(1001, 0)")) {
            assertEquals("expression: $expression", true, Engine().evaluate(expression).isFailure)
        }
    }

    @Test
    fun `an unknown name fails rather than evaluating as zero`() {
        for (expression in listOf("zzz", "zzz(1)", "x+1")) {
            assertEquals("expression: $expression", true, Engine().evaluate(expression).isFailure)
        }
    }

    @Test
    fun `two bound names are reachable in one expression`() {
        val engine = Engine()
        engine.bind("a", java.math.BigDecimal("6"))
        engine.bind("b", java.math.BigDecimal("7"))
        val result = engine.evaluate("a*b")
        assertEquals("expression: a*b, error: ${result.errorOrNull()}", "42", display(result))
    }
}
