package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * `logb`, the logarithm to a chosen base.
 *
 * [FunctionRegistryTest] is 299 lines against a 300-line cap, so the seven tests this function needs
 * have no room in it and they live here instead. The line count is not the only thing that separates
 * them: that class pins the table as a whole — the key set, the arity, the doc strings, one happy path
 * per function — whereas `logb`'s contract is mostly refusals, and it is the one function in the table
 * with an argument pair that every other function in the logarithms block would happily accept and
 * which still has no answer: `logb(1024, 1)` is two perfectly good arguments to `log2` and to `log`.
 *
 * The argument order is fixed the way `pow`, `ncr` and `npr` fix theirs: the value first, so the user
 * types `logb(1024, 2)`. Every assertion goes through the registry rather than the evaluator, because
 * the guards are what is under test and the evaluator would only re-wrap them.
 */
class LogBaseTest {

    private fun call(name: String, vararg args: String): BigDecimal {
        val table = mutableMapOf<String, FunctionEntry>()
        FunctionRegistry.install(table, EvalContext())
        val entry = table.getValue(name)
        checkArity(entry, name, args.size)
        // Phase 3 (D9) widened `body` to Values; the wrap and unwrap are the whole of the change.
        return (entry.body(args.map { Value.Scalar(BigDecimal(it)) }) as Value.Scalar).value
    }

    private fun plain(name: String, vararg args: String): String =
        call(name, *args).stripTrailingZeros().toPlainString()

    private fun refused(name: String, vararg args: String): ExpressionError =
        (assertThrows(EngineException::class.java) { call(name, *args) } as EngineException).error

    @Test
    fun `a logarithm to a chosen base reads the value first`() {
        // 1024 is 2^10, so this is 10. The order is what the test pins, not only the value: read the
        // other way round the base would be 1024 and the value 2, which is legal and answers about
        // 0.1 — so a body with the arguments swapped returns a plausible number rather than failing,
        // and nothing else in the suite would notice.
        assertEquals("10", plain("logb", "1024", "2"))
    }

    @Test
    fun `a logarithm to base ten agrees with the base ten logarithm`() {
        assertEquals("2", plain("logb", "100", "10"))
        // The cross-check is the assertion carrying the weight. `log(100)` is already registered and
        // already tested, so the two have to produce the *same decimal*, not merely two figures that
        // print alike: a `logb` a digit out at either end of the division fails here and nowhere else.
        assertEquals(call("log", "100"), call("logb", "100", "10"))
    }

    @Test
    fun `a non positive value and a non positive base are both refused`() {
        // Two cases, because `log2` only ever had the first and `logb` introduces the second: a guard
        // written on the value alone would leave the base unguarded and the second loop would pass
        // vacuously. Each reason string is pinned, because it is what the UI shows and because it is
        // the only place the message says *which* of the two arguments was the wrong one. Note that
        // `signum()` is a sign and not a magnitude, so a value or base between zero and one is legal
        // and must not appear here: `logb(8, 0.5)` is -3.
        for (value in listOf("0", "-8", "-0.5")) {
            assertEquals(
                ExpressionError.Domain("logb", "a non-positive value"),
                refused("logb", value, "2"),
            )
        }
        for (base in listOf("0", "-2", "-0.5")) {
            assertEquals(
                ExpressionError.Domain("logb", "a non-positive base"),
                refused("logb", "8", base),
            )
        }
    }

    @Test
    fun `a base of exactly one is refused rather than dividing by zero`() {
        // The one guard `log2` never needed, and the only one in this function that a positive
        // argument reaches: `ln(1)` is `0.0`, so without it the quotient is an infinity and
        // [toDecimal] reports [ExpressionError.NotFinite] — "Result is not finite", which tells the
        // user the engine broke rather than that the base was one. Asserting the exact
        // [ExpressionError.Domain] covers the "and not a NotFinite" half of the ruling, because the
        // two are different values and a NotFinite cannot satisfy it.
        //
        // The base is written four ways on purpose. The body tests it with `compareTo`, not `==`,
        // because `BigDecimal("1.0") == BigDecimal.ONE` is false while `compareTo` says they are the
        // same number; a guard narrowed to `== BigDecimal.ONE` answers NotFinite for three of these and
        // this test catches it.
        for (base in listOf("1", "1.0", "1e0", "1.000")) {
            assertEquals(
                "wrong error for logb(1024, $base)",
                ExpressionError.Domain("logb", "a base of one"),
                refused("logb", "1024", base),
            )
        }
    }

    @Test
    fun `a base whose own logarithm overflows is refused rather than answered as zero`() {
        // The one refusal in this function that no other test here would catch, because it is the only
        // defect whose wrong answer is a *finite* number. `1e1000` widens to an `Infinity`, whose
        // `Math.log` is another `Infinity`, and `ln(1024) / Infinity` is `0.0` — so without the guard
        // the body returns zero and nothing downstream objects: [toDecimal] refuses NaN and the
        // infinities, and `0.0` is neither. The true answer is `ln(1024) / ln(1e1000)`, measured at
        // `3.0103e-3`.
        //
        // The point of the test is the refusal, not the figure. Asserting the exact
        // [ExpressionError.Domain] covers the "and not a `0`" half as much as it covers the message:
        // `refused` returns only when the call threw, so there is no value for it to have returned.
        assertEquals(
            "wrong error for logb(1024, 1e1000)",
            ExpressionError.Domain("logb", "a base out of the range of a logarithm"),
            refused("logb", "1024", "1e1000"),
        )
        // The premise, asserted so the test above cannot pass on the wrong grounds: the unguarded
        // quotient really is a finite `0.0`, which is why this defect needs a guard of its own rather
        // than the [ExpressionError.NotFinite] the base-of-one case gets.
        assertEquals(0.0, Math.log(1024.0) / Math.log(BigDecimal("1e1000").toDouble()), 0.0)
    }

    @Test
    fun `a value too wide to take a logarithm of is refused rather than reported as not finite`() {
        // The mirror of the test above, and it is here because that test cannot see this. `1e400`
        // widens to an `Infinity` whose `Math.log` is another `Infinity`, and `Infinity / ln(2)` is
        // an `Infinity` — so the body hands [toDecimal] a non-finite quotient and the user is told
        // "Result is not finite". That is a **true report of a symptom and a false report of the
        // cause**: the answer is not one the engine could not produce, it is finite and measures at
        // `1328.771`, and what is actually wrong is that the value has no logarithm in a `Double`.
        //
        // **The pair above and this one fail in opposite directions, which is the whole reason they
        // are two tests.** A base of `1e1000` gave a quotient that was finite and wrong, so nothing
        // objected and the engine answered `0` with confidence; a value of `1e400` gives a quotient
        // that is infinite, so [ExpressionError.NotFinite] fires by itself and the guard is the only
        // thing that can replace it with an explanation. Remove this guard and the failure the user
        // sees is a wrong *message*; remove the one above and it is a wrong *number*. Neither guard
        // can stand in for the other, and a test that passed for both would be pinning nothing.
        assertEquals(
            "wrong error for logb(1e400, 2)",
            ExpressionError.Domain("logb", "a value out of the range of a logarithm"),
            refused("logb", "1e400", "2"),
        )
        // The premise, on the same terms as the one in the test above: the unguarded quotient really
        // is non-finite, which is the only reason this defect needs a guard of its own rather than
        // the refusal a base of one gets.
        assertEquals(
            "the unguarded quotient for logb(1e400, 2) is not finite",
            false,
            (Math.log(BigDecimal("1e400").toDouble()) / Math.log(2.0)).isFinite(),
        )
        // And the answer the user should have had, computed rather than recalled: `ln(1e400)` is
        // `400 ln 10` whether or not it fits in a `Double`.
        assertEquals(1328.771237954945, 400.0 * Math.log(10.0) / Math.log(2.0), 0.0)
        // **The widest value whose logarithm is still finite is still answered.** `1e308` is the
        // largest magnitude a `Double` holds, and `ln` of it is about `709`, so the guard is a bound
        // on the *logarithm* and not on the width of the argument. A guard written as a width test —
        // [DecimalMath.requireNarrow], which is the obvious tool and the wrong one, as the base-side
        // comment records — would refuse this, and would have refused `logb(1e308, 2)` in the name of
        // protecting an answer that was correct.
        assertEquals("1023.1538532253077", plain("logb", "1e308", "2"))
    }

    @Test
    fun `a base between zero and one is answered rather than refused`() {
        // **The `0.5` is deliberate and must not be tidied away.** A base below one is legal: `8 = 0.5^-3`,
        // so the answer is exactly `-3`, and this is the one input in this file that catches the
        // plausible wrong fix — rewriting the guards as `base < BigDecimal.ONE`, by analogy with the
        // `acosh` guard one screen up, which is right there and is about an *argument* rather than a
        // base. `signum()` is a sign, not a magnitude, so every base between zero and one is a legal
        // base and this one must survive; a `signum()`-only guard already passes the loops in
        // `a non positive value and a non positive base are both refused`, which is why the negative
        // answer has to be pinned here on its own.
        assertEquals("-3", plain("logb", "8", "0.5"))
        // Two spellings of the same half, because the base is read as a number: `5e-1` has a scale
        // of -1 and `0.50` a scale of 2, and a guard narrowed to a particular written form would pass
        // the first line above and fail one of these. A `Double` comparison gets all three right; a
        // textual one gets none of them.
        assertEquals("-3", plain("logb", "8", "5e-1"))
        assertEquals("-3", plain("logb", "8", "0.50"))
    }

    @Test
    fun `a negative base is refused even though its logarithm is not an exception`() {
        // `Math.log` of a negative argument is NaN rather than a thrown error, so a body that guarded
        // only the value and left the base to the arithmetic would carry NaN out of the function:
        // `ln(value) / NaN` is NaN, and NaN is what [toDecimal] refuses. Nothing divides by zero here,
        // which is what makes this a different defect from a base of one and not the same test twice.
        assertEquals(
            ExpressionError.Domain("logb", "a non-positive base"),
            refused("logb", "8", "-2"),
        )
    }
}
