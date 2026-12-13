package com.aion.calculator

import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.errorOrNull
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * §10's unmeasured claim, measured.
 *
 * The spec asserts that re-parsing on every keystroke is cheap, and then admits it had never been
 * checked. This checks it, once, in a way that stays honest: it measures the real engine on a real
 * expression and asserts against a **budget wide enough not to be flaky on a slow machine** but
 * tight enough to catch a regression that would matter. It does not assert a specific duration,
 * because a test that pins a duration fails on a loaded CI box and teaches everyone to ignore it.
 *
 * The expression is deliberately the worst a user can type in phase 1: nested calls to the most
 * expensive functions, a right-associative power, and a trailing percent.
 *
 * Two details of it are load-bearing, and both were found the hard way. Do not "tidy" either.
 *
 * **The constant is `π` (U+03C0), not ASCII `pi`.** `CONSTANTS` in the engine is keyed by the symbol
 * the user must type — there is no ASCII alias — so `pi` fails as an unknown name. Part A design
 * once ruled that `CalculatorCore` should bind `"pi"` and `"e"` in an `init` block; that ruling is
 * withdrawn, because binding `"e"` would overwrite a constant the engine deliberately truncates to
 * thirty-five places.
 *
 * **The context is RADIANS, not the DEGREES default.** In degrees `acos` returns a degree count
 * (≈41.7 here), which `asin` then refuses — its argument has to be in [-1, 1]. The nest `asin∘acos`
 * is only in domain in radians, so a degrees default makes the whole benchmark a domain error and
 * the timing meaningless.
 *
 * **The measurement, as of 2026-09-30: 24.9 µs per parse, 249 ms for 10 000 parses.** That is 8.0×
 * inside the budget, and one keystroke reparse costs about 0.15% of a 60 Hz frame (16.7 ms) — the
 * evidence §10 never had for claiming the preview is not debounced.
 *
 * Read that number with its caveats, because it is the one thing here that is not portable. It is
 * itself rounded to one decimal, so the 8.0× margin is 8.0× to within about half a percent, not
 * exactly 8. And it is a *quiet-machine* number. Across eleven runs of this test, sampling the
 * box's CPU load per run, the quiet ones cluster at 22.3–24.8 µs — 24.9 is one of those runs, and
 * the independent 25.9 µs reading sits just above that band — so ordinary variance is a few
 * percent. Under load it does not stay near that: those same eleven runs peaked at 65 µs, and a
 * later round of ten, load sampled per run, read 95.5 µs at 87% load against 24.3 µs at 18% — a
 * 3.9× swing. Record the worst observation, not the best: that 95.5 is a property of the busiest
 * run anyone happened to do, not a ceiling, so a later measurement may well exceed it. So a few
 * percent of movement is noise, and a number in the 40s or above is more likely this machine than
 * this parser. That is the whole argument for the two assertions below being what they are — a
 * ceiling rather than a duration, and a ratio rather than either. **The per-parse figure moves 3.9×
 * across the load range; the ratio moves further, and that is what the section below is about** — at
 * the old 5× length multiple the ratio spanned 2.9–5.3× over those ten runs and then read 11.2× on
 * the release variant, so the per-parse 3.9× is *not* an upper bound on how far the ratio can move.
 * That ratio of timed quantities was never a scaling property, and the guard is now built where the
 * linear and quadratic predictions are far enough apart for the machine's freedom to be irrelevant.
 *
 * If 24.9 ever stops being roughly 8× below the ceiling, the ceiling is the first thing to revisit:
 * tighten it toward the measured figure, or the test has quietly stopped guarding anything.
 *
 * ## The scaling assertion's bound, and the measurement that broke it
 *
 * **This test guards an *algorithmic* change, and the shape of a linear parser against a quadratic one
 * is a ratio of orders of magnitude. A ratio of 11% is not what a change of algorithm looks like.**
 * So a bound is the right instrument, and it has to be a bound whose *gap* to the linear prediction is
 * far larger than any measurement artifact — which is the whole of the argument for the two constants
 * below, and the reason they were changed.
 *
 * **The release variant measured 11.2×, and the limit was 10.** `:app:test` runs **both** variants, so
 * this was a gate failure rather than something to ignore — and the load arithmetic above explains it
 * without any mystery: the same code measured 24.9µs quiet and 95.5µs at 87% load, and the *ratio* is
 * far more exposed to load than either loop is, because it is a ratio of two quantities the machine is
 * free to time independently.
 *
 * **A 5× length multiple could not have told a quadratic parser from a busy one, and that — not the
 * number 10 — is the defect.** The linear prediction is 5.07 and a quadratic parser reads 25.7, so the
 * limit at 10 sat only **2.6× above what a correct parser reads and 2.6× below what a wrong one
 * reads**: a measurement artifact of 2.2× on the long loop fits *inside* the guard. **A bound with no
 * room to be wrong about the machine is not a bound, it is a coin toss.**
 *
 * **So [LENGTH_MULTIPLE] is 20 and [SCALING_LIMIT] is 90, and both are derived, not fitted.** At 20×
 * the length is 1,139 characters against 56 — a ratio of 20.3 — so a linear parser reads ≈20.3 and a
 * quadratic one reads ≈414, and the guard's exponent is `log10(90)/log10(20.3)` ≈ **1.49**, which is
 * the same intent the original bound expressed (catch quadratic-and-worse; do not catch a mild
 * superlinear exponent). **The limit is 4.4× above the linear prediction and 4.6× below the quadratic
 * one**, against 2.6× and 2.6× before — and an artifact of the 2.2× kind that produced 11.2 would
 * read ≈45 here, comfortably inside the guard and nowhere near 414.
 *
 * **Why a longer expression fixes this and more rounds would not.** A pause, a GC or a descheduled
 * thread adds a roughly *fixed* number of nanoseconds, so lengthening the timed loop dilutes it: the
 * 60 ms long loop the artifact was 2.2× on is a 240 ms one, where the same pause is a 1.3× artifact
 * instead. **The lever is the denominator's size, not the sample count.**
 *
 * **What the rounds were then for, and the measurement that says so.** A *second* defect turned up in
 * the same rebuild and is why [SCALING_ROUNDS] is 8 and not 3: **the minimum of two loops taken
 * separately is only unbiased once both have converged**, and the short one does not converge inside
 * three rounds of 1,000 parses — nine probe rounds read 28.1, 16.4, 6.3, 6.2, 6.1, 4.8, 5.7, 4.9 and
 * 4.2 ms for it against 589, 210, 89, 94, 94, 93, 102, 86 and 95 ms for the long one. **The long loop
 * settles in two rounds and the short one takes five, so three rounds reported a ratio biased upwards
 * by ~1.4×** — the one direction in which a guard fires on a parser that is fine.
 *
 * **What the rebuilt guard then reads, over five runs of both variants: 21.1, 22.3, 22.6, 22.8, 22.9,
 * 23.9, 24.3, 24.3, 26.1 and 26.3 — a 1.25× spread sitting either side of the 20.3 the parser should
 * read, and 3.4× below the limit at the worst of them.** The old instrument over the same box read
 * 2.9–5.3× against a limit of 10, and 11.2× on the release variant under load — a 3.9× spread with
 * the worst observation *over* the bound. **A guard that fires on the machine is not a guard, and this
 * is the number that says whether it does.** The residual 20.3 → ~24 is not noise to be explained
 * away: at 1,139 characters the token list and the expression tree stop fitting in cache, and a
 * per-token cost that rises slightly with the working set is not a change in the parser's complexity
 * class. **A quadratic parser still reads 414, and 24 is nowhere near it.**
 *
 * **The minimum of the two loops separately, and not the minimum of the per-round ratios**, because
 * only this arrangement is unbiased in the direction that matters. `min(short)` and `min(long)` are the
 * two floors of their own distributions, so their quotient estimates the parser. **The per-round
 * ratios over the same nine rounds were 21.0, 12.8, 14.1, 15.3, 15.4, 19.4, 17.7, 17.6 and 22.8 —
 * and their minimum is 12.8×, produced by the round whose *long* loop was slow.** Taking the minimum
 * of a ratio therefore rewards a contended long loop, which is the exact defect the original limit had
 * and the reason a bound "chosen after seeing the failure" would have been worthless. **A ratio built
 * from two floors cannot be argued down by the machine; a ratio built from per-round pairs can.**
 *
 * **What is deliberately unchanged: the assertion is still a ratio, and it is still a ceiling rather
 * than a duration.** A duration is a machine-dependent assertion and the first version of this file
 * says why it is not one. A ratio is the right instrument for "cost grows with length" — **it just has
 * to be measured where the machine's freedom to move cannot dominate the answer.**
 */
class PreviewCostTest {

    private companion object {
        /** Parses timed in the budget test. The test name states this number. */
        const val PARSES = 10_000

        /** Total budget for [PARSES], in milliseconds. The test name states this number. */
        const val BUDGET_MILLIS = 2_000.0

        /** Untimed calls first, so class loading and JIT are not billed to the measurement. */
        const val WARMUP = 100

        /** Length multiple for the scaling expression; [SCALING_LIMIT] is chosen against it. */
        const val LENGTH_MULTIPLE = 20

        /** Parses per expression per round in the scaling test — sets precision, not the limit. */
        const val SCALING_PARSES = 1_000

        /**
         * Rounds in the scaling test, best taken. **Eight, and the number is measured rather than
         * chosen**: the *short* loop's timed cost kept falling for more than three rounds, because the
         * loop that holds 1,000 parses is the code the JIT is still compiling while it runs. Nine probe
         * rounds of 1,000 parses read 28.06ms, 16.35, 6.30, 6.17, 6.09, 4.76, 5.74, 4.88, 4.17ms for
         * the short loop and 589.02, 209.60, 88.51, 94.15, 93.59, 92.51, 101.55, 85.75, 95.06ms for
         * the long one. **The long loop converges inside two rounds; the short one takes five**, so
         * three rounds took the minimum of a short loop that was still 1.4× slower than its own floor
         * and reported a ratio biased *upwards* by that much — which is the one direction that makes
         * the guard fire on a correct parser.
         *
         * **See the class KDoc for why the minimum of the two loops is taken separately rather than
         * the minimum of the per-round ratios**, which would have picked 12.8× here and passed a
         * quadratic parser more comfortably than this one does.
         */
        const val SCALING_ROUNDS = 8

        /**
         * Bounded from the exponent, not from the run that failed. **[LENGTH_MULTIPLE] copies of the
         * 56-character expression joined by `+` is 1,139 characters — 20.3× the length** — so a linear
         * parser reads 20.3 and a quadratic one reads 414. `20.3^1.5` is 91.7, so **90 bounds the
         * exponent at `log10(90)/log10(20.3)` ≈ 1.49**: quadratic-and-worse fails loudly, and a mild
         * superlinear exponent of 1.2 reads `20.3^1.2` ≈ 38 and passes, which is the point — the limit
         * is a boundary, not a superlative.
         *
         * **The margin is the reason, and it is arithmetic rather than taste.** 90 sits **4.4× above
         * the linear prediction and 4.6× below the quadratic one**, so the guard can absorb a timing
         * artifact of more than 4× and still fire on a parser that stopped being linear. The 10 this
         * replaced sat 2.6× above linear *and* 2.6× below quadratic at a 5× length multiple — which is
         * the arithmetic that let the release variant's 11.2 be indistinguishable from a real
         * regression. **That figure is recorded here rather than used: a bound chosen after seeing the
         * failure is not a bound**, and the one above comes from the exponent instead.
         */
        const val SCALING_LIMIT = 90.0
    }

    private val worstCase = "sin(cos(tan(asin(acos(sqrt(cbrt(log(1.5))))))))+2^3^2*π%"

    private val longestCase = List(LENGTH_MULTIPLE) { worstCase }.joinToString("+")

    /**
     * Rounds for display, in a fixed locale, so a comma decimal separator on a de-DE box cannot
     * change what the failure message reads. `Double` comparison itself is locale-independent.
     */
    private fun oneDecimal(value: Double) = java.lang.String.format(Locale.ROOT, "%.1f", value)

    @Test
    fun `parsing on every keystroke stays inside a two second budget for ten thousand parses`() {
        // RADIANS, because in degrees `acos` returns degrees and `asin` then refuses the result.
        val engine = Engine(EvalContext(angleMode = AngleMode.RADIANS))

        // A failed Result costs the clock just as much as a real evaluation, so timing one would
        // measure error construction and call it a parse. Gate on success before the clock starts.
        val probe = engine.evaluate(worstCase)
        assertTrue(
            "the worst case does not evaluate: ${probe.errorOrNull()?.message}",
            probe.isSuccess,
        )

        repeat(WARMUP) { engine.evaluate(worstCase) }

        // The gate above only proves the *first* call succeeded, and the engine is deliberately
        // reused — so a failure on parse 5 001 would still land under the ceiling while billing the
        // clock for error construction. That is the exact defect this test exists to catch, so count
        // the failures in the timed loop itself rather than trusting the probe.
        var failures = 0
        val started = System.nanoTime()
        repeat(PARSES) { if (!engine.evaluate(worstCase).isSuccess) failures++ }
        val elapsed = System.nanoTime() - started

        val eachMicroseconds = elapsed / PARSES / 1_000.0
        val totalMilliseconds = elapsed / 1_000_000.0
        println("worst-case parse: ${oneDecimal(eachMicroseconds)}us x$PARSES")
        assertTrue("$failures of $PARSES timed parses returned a failed Result", failures == 0)

        // Derived from the count and the budget so the two cannot drift apart: change PARSES and the
        // ceiling moves with it instead of silently becoming a different per-parse limit.
        val ceilingMicroseconds = BUDGET_MILLIS * 1_000.0 / PARSES

        // The ceiling is a constant-factor blow-up guard — 8x the measured 24.9us — and nothing
        // more. It is NOT the point at which the core would need debouncing, and the earlier
        // version of this comment claimed it was, with frame math to match that was off by orders
        // of magnitude. One 60Hz frame is 16.7ms, so even *at* the ceiling a keystroke reparse
        // costs 1.2% of a frame and §5.3's "not debounced" ruling would still be right. Actually
        // needing debouncing takes a 670x blow-up, to a whole frame per keystroke, which is more
        // than two orders of magnitude past where this test has already failed loudly.
        assertTrue(
            "a single parse took ${oneDecimal(eachMicroseconds)}us; $PARSES took " +
                "${oneDecimal(totalMilliseconds)}ms, over the ${oneDecimal(BUDGET_MILLIS)}ms budget",
            eachMicroseconds < ceilingMicroseconds,
        )
    }

    @Test
    fun `a twenty times longer expression costs nowhere near quadratically more, so parsing is linear`() {
        val engine = Engine(EvalContext(angleMode = AngleMode.RADIANS))

        val probe = engine.evaluate(longestCase)
        assertTrue(
            "the longer case does not evaluate: ${probe.errorOrNull()?.message}",
            probe.isSuccess,
        )

        repeat(WARMUP) { engine.evaluate(worstCase) }
        repeat(WARMUP) { engine.evaluate(longestCase) }

        // A *ratio*, never a duration: a duration would be a machine-dependent assertion, and the
        // property worth protecting — cost growing with length — is not machine-dependent. **The
        // minimum of each loop over [SCALING_ROUNDS] rounds**, because a single round can read high
        // for reasons that have nothing to do with the parser, and a superlinear parser reads high on
        // every round so the minimum cannot hide the regression this is looking for. The short
        // expression goes first in every round, so any residual JIT warmth favours the long one — the
        // one ordering that cannot turn contention into a spurious failure.
        //
        // **The twenty-fold length is what makes the *ratio* trustworthy, and it is the reason the
        // guard was rebuilt rather than its limit nudged.** `minOf` rejects a round the machine stole;
        // it cannot reject a machine that steals the same slice out of every long loop, and at 5× that
        // artifact read 11.2× on the release variant against a limit of 10. At 20× the same fixed
        // pause is a fifth of the noise it was on the 60 ms loop, and the gap between the linear and
        // quadratic predictions is 20× wide instead of 5×.
        //
        // **The two floors are taken separately, and [SCALING_ROUNDS] exists so both are real floors.**
        // See the class KDoc: three rounds left the short loop mid-JIT and biased the ratio upwards by
        // 1.4×, and the minimum of the per-round *ratios* would have answered 12.8× here — a number a
        // quadratic parser would have passed more comfortably than this one.
        var failures = 0
        var shortNanos = Long.MAX_VALUE
        var longNanos = Long.MAX_VALUE
        repeat(SCALING_ROUNDS) {
            val shortStarted = System.nanoTime()
            repeat(SCALING_PARSES) { if (!engine.evaluate(worstCase).isSuccess) failures++ }
            shortNanos = minOf(shortNanos, System.nanoTime() - shortStarted)

            val longStarted = System.nanoTime()
            repeat(SCALING_PARSES) { if (!engine.evaluate(longestCase).isSuccess) failures++ }
            longNanos = minOf(longNanos, System.nanoTime() - longStarted)
        }

        val shortEach = shortNanos / 1_000.0 / SCALING_PARSES
        val longEach = longNanos / 1_000.0 / SCALING_PARSES
        val ratio = longNanos.toDouble() / shortNanos
        println(
            "length scaling: ${oneDecimal(shortEach)}us -> ${oneDecimal(longEach)}us, " +
                "${oneDecimal(ratio)}x cost for a ${LENGTH_MULTIPLE}x longer expression " +
                "(linear predicts 20.3x, quadratic would read about 414x)",
        )
        assertTrue("$failures of the scaling parses returned a failed Result", failures == 0)
        assertTrue(
            "a ${LENGTH_MULTIPLE}x longer expression cost ${oneDecimal(ratio)}x as much over " +
                "$SCALING_PARSES parses; over ${oneDecimal(SCALING_LIMIT)}x means the parser is " +
                "superlinear in length",
            ratio < SCALING_LIMIT,
        )
    }
}
