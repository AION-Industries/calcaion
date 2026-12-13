package com.aion.calculator

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorKeyKind
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.displayExpression
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.ExpressionError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `=` and everything it hands back, which is half of the reducer and the half with the most rules.
 *
 * **This is a separate file from `CalculatorCoreTest` because forty-three tests did not fit under the
 * project's 500-line cap**, and the seam is the one the code itself has: **everything here is about
 * what a commit does, and everything there is about typing.** The split is by subject rather than by
 * size for the reason `FunctionRegistry.kt` was split — a file is a unit a reviewer can hold, and a
 * cut at an arbitrary line is two files that have to be read together to make sense of either.
 *
 * **The rules this file exists to pin, and each is a decision rather than an implementation detail:**
 *
 * 1. **[CalculatorUiState.result] is the last committed answer and belongs to `commit` alone**, so it
 *    survives a half-typed expression. Two tests here would go red if `recompute` or
 *    `withExpression` touched it, and both name a user: someone with `2+3=` on screen who types `4+`
 *    is mid-thought and their `5` is still what they are reading.
 * 2. **[CalculatorUiState.preview] is settled to null by a commit**, because after a commit the
 *    expression *is* the result and a preview kept from the old string would be describing a line that
 *    is no longer there.
 * 3. **A failure is reported here and nowhere else.** `2+` is a thought in progress; `2+` then `=` is a
 *    mistake the user made. `CalculatorCoreTest` pins the silence, this file pins the report, and the
 *    two cannot both be satisfied by one shared failure arm.
 * 4. **[Reduction.committed] is non-null for `=` and for nothing else** — the totality claim, checked
 *    by walking every key in the enum and every action there is.
 * 5. **What the commit leaves on the line is the engine's plain form, not the display form**, so the
 *    next keystroke still evaluates. Grouping and an exponent are for labels; `expression` is editable
 *    text that §7.2 hands to a real `TextField`, and both of `NumberFormatter`'s forms are unreadable
 *    by the tokenizer. **The tests in the last section are continuation tests rather than value tests**,
 *    because that defect is invisible until the *next* key is pressed.
 * 6. **A failed commit nulls both [CalculatorUiState.preview] and [CalculatorUiState.result]**, which
 *    is the one place ruling 2 does not apply — and the way to pin a null that no action sequence can
 *    reach is a hand-built state, which is why the last test in this file builds one.
 * 7. **A result too wide for one line is refused, and the refusal writes nothing.** It is not the
 *    display form: that is rule 5's defect again, for the values nobody would have spotted it on. So the
 *    line keeps the text the user typed, [CalculatorUiState.preview] keeps the number the engine really
 *    computed, and `Reduction.committed` is null. **The boundary is pinned too**, because a bound that
 *    quietly starts refusing ordinary results is a change nobody notices until it refuses everything.
 *
 * The shared helpers and their one-definition rationale are in `ReducerFixture`, at the bottom of
 * `CalculatorCoreTest.kt`.
 */
class CalculatorCommitTest : ReducerFixture() {

    @Test
    fun `a committed result reads five for two plus three`() {
        // **The number, not the machinery around it.** The break is a commit that formats with anything
        // other than `NumberFormatter`, or that formats the two answers separately — they are the same
        // string by construction now, and a display that said one thing while the row said another would
        // be the quietest defect in this file.
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3))
        assertEquals("5", committed.state.result)
        assertEquals("5", committed.committed?.result)
    }

    @Test
    fun `equals turns the result into the expression`() {
        // **The rewrite, which is what makes typing after `=` mean anything.** The break is a commit
        // that leaves the input alone: the line would read `2+3` with `5` beside it, and the next
        // keystroke would be ambiguous between continuing the sum and replacing it.
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        assertEquals("5", committed.expression)
        assertEquals(1, committed.cursor)
        assertNull(committed.error)
    }

    @Test
    fun `commit clears the preview, because the expression is the result now`() {
        // **The second source of truth.** A preview kept from `2+3` would still read `5` — the same
        // number, from a string that is no longer on screen. The break is a commit that copies the
        // state without settling `preview`, and nothing else here would notice: `5` and `5` are equal,
        // which is exactly why the field has to be *null* rather than merely correct. The first
        // assertion is the precondition that makes this a test at all — there has to be a preview to
        // lose, or a reducer that never wrote one passes.
        val typed = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)
        assertEquals("5", typed.preview)
        val committed = equals(typed).state
        assertEquals("5", committed.expression)
        assertNull("a preview here would be a second copy of the result", committed.preview)
    }

    @Test
    fun `two plus three equals then times four equals gives twenty`() {
        // **The consequence of the rewrite, end to end.** The break is a commit that emptied the
        // expression or kept the input: both stop here, and neither looks wrong on its own.
        var state = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        state = press(state, CalculatorKey.MULTIPLY).state
        state = press(state, CalculatorKey.DIGIT_4).state
        assertEquals("20", equals(state).state.result)
    }

    @Test
    fun `a committed result survives a half-typed expression`() {
        // **Ruling: `result` belongs to `commit` alone.** A user who has `2+3=` on screen and then types
        // `4+` is mid-thought, and their `5` is still what they are looking at — iOS and Google both
        // keep it. The break is the one this whole file is built around: a `recompute` or a
        // `withExpression` that clears `result`, which took the committed answer off the screen at the
        // exact moment the user was reading it. An earlier version of the plan cleared it on a parse
        // failure and left it on a success, so its own two rules disagreed and either one alone would
        // have passed this test.
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        val afterFour = press(committed, CalculatorKey.DIGIT_4).state
        val typing = press(afterFour, CalculatorKey.ADD).state
        assertEquals("54+", typing.expression)
        assertNull("54+ is not evaluable, so there is nothing to preview", typing.preview)
        assertEquals("the committed 5 is still the last answer the user asked for", "5", typing.result)
    }

    @Test
    fun `the committed row carries the expression the user saw, ghost bracket and all`() {
        // **`sin(0` is the expression and `sin(0)` is what was understood**, and the record keeps the
        // understood one: a history row reading `sin(0` for a calculation of `0` would be the history
        // disagreeing with the display, which is the single failure `CommittedResult` exists to
        // prevent. The break is a commit that records `state.expression` rather than
        // `displayExpression()`, and it is invisible in every other assertion in this file because
        // there is no ghost on any other expression here.
        val committed = equals(type(CalculatorKey.SINE, CalculatorKey.DIGIT_0)).committed
        assertEquals("sin(0)", committed?.expression)
        assertEquals("0", committed?.result)
    }

    @Test
    fun `the committed row carries the tool it was computed in`() {
        // **The tool is a property of the record, not of the keypad afterwards**: a calculation made
        // with the scientific rows available is recorded against the tool that was open, whatever the
        // screen is showing now. The break is a commit that reads the mode from anywhere but the state
        // it was handed. **The state is built by hand rather than by an action, because Task 3 deleted
        // `SelectMode` and nothing dispatches a mode change in phase 1** — so this is now the only
        // way to reach a non-default value, and it is the shape Phase 2's drawer selection will take.
        val scientific = start.copy(mode = CalculatorMode.SCIENTIFIC)
        val typed = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)
            .let { scientific.copy(expression = it.expression, cursor = it.cursor) }
        assertEquals(CalculatorMode.SCIENTIFIC, equals(typed).committed?.mode)
    }

    @Test
    fun `equals on an empty expression is a visible error`() {
        // **The asymmetry §5.3 is made of.** An empty line is not an error while there is nothing on it,
        // and pressing `=` on it is a mistake the user made, so it is reported. The break is a commit
        // routed through `recompute`, whose failure arm is silent *by design* for the typing case and
        // would make this one invisible.
        val reduction = equals(start)
        assertNotNull("pressing = on nothing is a mistake the user made", reduction.state.error)
        assertNull("and it committed nothing", reduction.committed)
        assertEquals("", reduction.state.expression)
    }

    @Test
    fun `equals on something the engine refuses is an error and writes no history`() {
        // **`1/0` tokenizes, parses and divides by zero** — a domain failure the user asked for, not a
        // half-typed thought. The break is a commit that swallowed the failure, which would leave the
        // screen showing the last good answer as though `=` had worked.
        val reduction = equals(type(CalculatorKey.DIGIT_1, CalculatorKey.DIVIDE, CalculatorKey.DIGIT_0))
        assertNotNull(reduction.state.error)
        assertNull("a failed commit is not a history row", reduction.committed)
        assertNull("and it commits no result", reduction.state.result)
        assertEquals("1/0", reduction.state.expression)
    }

    @Test
    fun `an error does not survive the next keystroke`() {
        // **The error is a response to the `=`**, and the user has typed something else, so it no longer
        // describes anything on screen. The break is a `withExpression` that stopped clearing `error` —
        // the field would stay red over a corrected expression for the rest of the session.
        val errored = equals(type(CalculatorKey.DIGIT_1, CalculatorKey.DIVIDE, CalculatorKey.DIGIT_0)).state
        val next = press(errored, CalculatorKey.DIGIT_1).state
        assertNull(next.error)
        assertEquals("1/01", next.expression)
    }

    @Test
    fun `clear drops the committed result as well as the line`() {
        // **`AC` is the one thing that clears everything on screen**, result included, which is why it
        // is the one action besides `commit` that is allowed to touch a field `commit` otherwise owns:
        // there is nothing left to keep a result for. The break is a `cleared` that preserved `result`,
        // leaving `5` sitting under an empty line.
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        assertNotNull("the precondition, or this passes on a state with no result in it", committed.result)
        val cleared = core.reduce(committed, CalculatorAction.Clear).state
        assertNull(cleared.result)
        assertNull(cleared.preview)
        assertNull(cleared.error)
    }

    @Test
    fun `only equals writes history, and the check walks every key and every action`() {
        // **The totality claim over [com.aion.calculator.core.Reduction.committed].** A commit riding
        // out on a keystroke is a history row for a calculation nobody asked for, and the only way to
        // see that is to press *everything*: an earlier version of this file checked four hand-picked
        // keys, which would have missed an entire [CalculatorKeyKind] added later — and it is exactly
        // that omission that let `2nd` exist with no behaviour at all. Collected rather than asserted
        // one key at a time, so a single failure names every offender.
        val typed = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)

        // The two routes that *do* commit, named literally rather than derived from `kind`.
        assertNotNull("`=` as an action", equals(typed).committed)
        assertNotNull("the `=` key", press(typed, CalculatorKey.EQUALS).committed)

        val offenders = mutableListOf<String>()
        for (key in CalculatorKey.entries) {
            if (key != CalculatorKey.EQUALS && press(typed, key).committed != null) {
                offenders += "InsertKey($key)"
            }
        }
        // **Five non-key actions, and there were six until Task 6 deleted `ToggleSecond`.** The key is
        // still walked above — `2nd` is still a key this app can be handed — so the walk's totality over
        // the *keys* is unchanged, and only the action list is shorter.
        for (action in listOf(
            CalculatorAction.Backspace,
            CalculatorAction.Clear,
            CalculatorAction.SetCursor(1),
            CalculatorAction.ReplaceExpression("9", 1),
            CalculatorAction.SetAngleMode(AngleMode.RADIANS),
        )) {
            if (core.reduce(typed, action).committed != null) offenders += "$action"
        }
        assertEquals(
            "actions that wrote history, of ${CalculatorKey.entries.size} keys and 5 non-key actions",
            emptyList<String>(),
            offenders,
        )
    }

    @Test
    fun `every key that is not an insert leaves the expression to its own branch`() {
        // **A table of the four non-inserting keys, by literal.** These are the keys whose *text* is
        // empty, so a reducer that branched on `insert.isEmpty()` instead of on [CalculatorKeyKind]
        // would get all four right by accident — and would then be wrong about every key that has
        // text, in a way the other tests here would catch only one at a time.
        val typed = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)
        val expected = mapOf(
            CalculatorKey.EQUALS to "5",
            CalculatorKey.CLEAR to "",
            CalculatorKey.ANGLE_MODE to "2+3",
            CalculatorKey.SECOND_FUNCTIONS to "2+3",
        )
        assertEquals(
            "the table must hold a row for every non-inserting key and no row twice",
            CalculatorKey.entries.filter { it.kind != CalculatorKeyKind.INSERT }.toSet(),
            expected.keys,
        )
        val actual = CalculatorKey.entries
            .filter { it.kind != CalculatorKeyKind.INSERT }
            .associateWith { press(typed, it).state.expression }
        assertEquals(
            "keys whose effect on the line is not the one the table pins",
            emptyList<String>(),
            expected.keys.filter { expected[it] != actual[it] }
                .map { "$it leaves '${actual[it]}', pinned '${expected[it]}'" },
        )
    }

    @Test
    fun `every action reduces a committed state without throwing`() {
        // **The same table against a state that has something in it**, by literal rather than by
        // invariant, because the empty-line case is the easy one: `SetCursor(99)` on `5` is the call
        // that would index past the end, and an invariant-only assertion here would pass on a reducer
        // that returned the empty state for everything.
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        assertEquals("5", committed.expression)
        // **Five actions and a key, and `ToggleSecond` was the sixth until Task 6.** The `2nd` *key* is
        // still in the table — it is a key this app can be handed and its arm's contract is that it
        // changes nothing — and the action it used to have a second route through is gone.
        val expected = mapOf<CalculatorAction, Pair<String, Int>>(
            // `5` at caret 1 has exactly one character before the caret, so backspacing empties the line.
            CalculatorAction.Backspace to ("" to 0),
            CalculatorAction.Clear to ("" to 0),
            CalculatorAction.SetCursor(99) to ("5" to 1),
            CalculatorAction.ReplaceExpression("", 0) to ("" to 0),
            CalculatorAction.SetAngleMode(AngleMode.RADIANS) to ("5" to 1),
            CalculatorAction.InsertKey(CalculatorKey.ANGLE_MODE) to ("5" to 1),
            CalculatorAction.InsertKey(CalculatorKey.SECOND_FUNCTIONS) to ("5" to 1),
        )
        val wrong = expected.keys
            .map { action -> action to core.reduce(committed, action).state }
            .filter { (action, state) ->
                state.expression != expected[action]?.first || state.cursor != expected[action]?.second
            }
            .map { (action, state) ->
                val want = expected[action]
                "$action leaves '${state.expression}' at ${state.cursor}, " +
                    "pinned '${want?.first}' at ${want?.second}"
            }
        assertEquals("actions whose line is not the one the table pins", emptyList<String>(), wrong)
    }

    // ---- the line a commit leaves behind ---------------------------------------

    @Test
    fun `a four-digit result is on the line ungrouped, and the next digit still works`() {
        // **The grouping half of the plain-form ruling, and it is a *continuation* test on purpose.**
        // `1,998` looks fine on screen and fails only on the *next* keystroke, so a test that asserts
        // the committed value alone cannot see the defect: the number is the same either way. The
        // assertions that matter are the last three. `Tokenizer` takes `,` only as a call-argument
        // separator, so the committed line used to be `Syntax(2, "end of expression")` on the next
        // `=` and the only way out was `AC` — which broke the `2+3=` then `×4=` headline for every
        // result at or above 1000.
        val typed = type(
            CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9,
            CalculatorKey.ADD,
            CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9,
        )
        assertEquals("999+999", typed.expression)
        val committed = equals(typed).state
        assertEquals("1998", committed.expression)
        assertEquals("1,998", committed.result)

        val afterFive = press(committed, CalculatorKey.DIGIT_5).state
        assertEquals("19985", afterFive.expression)
        assertEquals("a digit after a plain number extends the literal", "19,985", afterFive.preview)
        assertNull("and the line is still evaluable", afterFive.error)
    }

    @Test
    fun `a big result is on the line in plain notation, so a digit extends it and not the exponent`() {
        // **The exponent half of the same ruling, and the worse of the two.** `1.18059162071741E21`
        // looks *more* correct on screen than `1180591620717410000000` — grouping and an exponent are
        // what a calculator shows — and `Tokenizer.appendExponent` reads `E[+-]?digits`, so the next
        // digit made `1.18059162071741E215`, previewing as that number: wrong, displayed, and with no
        // error anywhere. **So the value here is not 2^70** — it is `2^70` rounded to the engine's
        // fifteen digits, `1180591620717410000000`, and the `5` is appended to *that* literal, which is
        // the same convention as typing it.
        val typed = type(CalculatorKey.DIGIT_2, CalculatorKey.POWER, CalculatorKey.DIGIT_7, CalculatorKey.DIGIT_0)
        assertEquals("2^70", typed.expression)
        assertEquals("1.18059162071741E21", typed.preview)

        val committed = equals(typed).state
        assertEquals("1180591620717410000000", committed.expression)
        assertEquals("the answer keeps the displayed form", "1.18059162071741E21", committed.result)

        val afterFive = press(committed, CalculatorKey.DIGIT_5).state
        assertEquals("11805916207174100000005", afterFive.expression)
        assertEquals("1.18059162071741E22", afterFive.preview)
        assertNull(afterFive.error)
    }

    @Test
    fun `a small result is on the line in plain notation, so a digit extends the literal`() {
        // **The same ruling at the other end of the exponent band.** `1e-7` displays as `1E-7` — `NumberFormatter`
        // switches to scientific at a decimal exponent of -7 — and one more digit made `1E-75`, which
        // previews as a number three hundred million times smaller. The plain form is `0.0000001`, so the
        // digit extends the literal. **It is typed through [CalculatorAction.ReplaceExpression] rather
        // than the keypad** because there is no key for an exponent: `e` on the keypad is Euler's number,
        // and `KeyInsert` correctly composes `1*e` for `1` then `e`.
        val typed = core.reduce(start, CalculatorAction.ReplaceExpression("1e-7", 4)).state
        assertEquals("1E-7", typed.preview)

        val committed = equals(typed).state
        assertEquals("0.0000001", committed.expression)
        assertEquals("1E-7", committed.result)

        val afterFive = press(committed, CalculatorKey.DIGIT_5).state
        assertEquals("0.00000015", afterFive.expression)
        assertEquals("1.5E-7", afterFive.preview)
        assertNull(afterFive.error)
    }

    @Test
    fun `a result at the width bound still commits in plain form, and one past it is refused`() {
        // **The boundary matters more than the refusal, so this is the test to read first.** `1E1000`
        // measures 1000 — one digit of precision against a scale of -1000, so `max(precision(), |scale|)`
        // is 1000 exactly — and `1E1001` measures 1001. **The comparison is `>` and not `>=`, and these
        // two values are what pins that**: lower the bound, or type `>=` by mistake, and the ordinary
        // results in this file keep passing while wide ones quietly start being refused.
        //
        // **The committed form is pinned by its length, not by a literal**, because a thousand zeros is a
        // thousand characters of expected string to read past. The shape is the claim: a `1` and then
        // nothing, which neither grouping nor an exponent can produce.
        val inside = core.reduce(start, CalculatorAction.ReplaceExpression("1E1000", 6)).state
        assertEquals("1E1000", inside.preview)
        val committed = equals(inside)
        assertNull("a value at the bound is inside it", committed.state.error)
        assertEquals(1001, committed.state.expression.length)
        assertEquals("1", committed.state.expression.take(1))
        assertTrue("and nothing but the one digit and the zeros", committed.state.expression.all { it == '0' || it == '1' })
        assertEquals("the answer still keeps the displayed form", "1E1000", committed.state.result)

        val outside = core.reduce(start, CalculatorAction.ReplaceExpression("1E1001", 6)).state
        val refused = equals(outside)
        assertEquals(TOO_WIDE, refused.state.error)
        assertNull("and no answer is handed back", refused.committed)
        assertEquals("the line is untouched, because nothing was written", "1E1001", refused.state.expression)
    }

    @Test
    fun `a result too wide for one line is refused with an error and the line keeps what was typed`() {
        // **The refusal, and the value is the one the engine itself cannot hold on a line.**
        // `Evaluator.walk` returns a literal unrounded ([Evaluator.kt:47]) and `Tokenizer.appendExponent`
        // takes any exponent digits, so `1E2147483647=` arrives as a valid `BigDecimal` whose plain form
        // is two billion characters: measured on this JDK, `1E1000000000` spends 807 ms building a
        // one-billion-character string and this one throws `OutOfMemoryError: too large to fit in a
        // String` out of the render itself, past every catch the engine has.
        //
        // **The error is a real `ExpressionError` and it is `Domain`,** because Task 10 renders it and
        // the other six kinds come from the engine; `NotFinite` would be a lie about a value as finite as
        // `2`, on the ground the engine refused it for `mod(1e16, 3)`. The reason is asserted too, since
        // `Domain`'s message *is* its reason and that string is what the user reads.
        val typed = core.reduce(start, CalculatorAction.ReplaceExpression("1E2147483647", 12)).state
        assertEquals("the value is computable, and on screen", "1E2147483647", typed.preview)

        val reduction = equals(typed)
        assertEquals(TOO_WIDE, reduction.state.error)
        assertEquals("= is undefined for a result too large to hold in an editable line", reduction.state.error?.message)
        assertNull("nothing was committed, so history records nothing", reduction.committed)
        assertNull("and no answer is claimed", reduction.state.result)
        assertEquals("the user's own text is still the line", "1E2147483647", reduction.state.expression)
        assertEquals("and the number they were shown is still there", "1E2147483647", reduction.state.preview)

        // **The second input is what proves the line was never rewritten.** `2^5000` is four characters
        // and wide anyway, and its display form is a different string entirely — so "the line still
        // reads what I typed" is distinguishable from "the line holds the display form", which is the
        // defect the fallback committed. **The bound is the exponent's magnitude, not the literal's
        // width**, which is also why the engine's own `requireNarrow` cannot catch either input.
        val powered = core.reduce(start, CalculatorAction.ReplaceExpression("2^5000", 5)).state
        assertEquals("1.41246703213943E1505", powered.preview)
        val refused = equals(powered)
        assertEquals(TOO_WIDE, refused.state.error)
        assertEquals("not the display form, and not the plain form", "2^5000", refused.state.expression)
        assertEquals(5, refused.state.cursor)
    }

    // ---- a commit that fails ----------------------------------------------------

    @Test
    fun `a failed commit clears the answer, where the same failure while typing keeps it`() {
        // **Ruling 2 does not reach this arm, and the two cases differ on purpose.** Typing is
        // unfinished input, so the answer the user is reading is the answer to the last thing they
        // *finished* — that is the half of ruling 2 that holds, and the middle assertions are it. A
        // failed commit is an assertion being refused: `=` is the user saying "this is what I mean", and
        // a confident `5` beside a red division-by-zero invites believing the `5`. The plan's original
        // arm cleared the field and was right; applying ruling 2 to it as well was over-applying it.
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        assertNotNull("the precondition: there has to be an answer to lose", committed.result)

        val emptied = core.reduce(committed, CalculatorAction.Backspace).state
        val typing = core.reduce(emptied, CalculatorAction.ReplaceExpression("1/0", 3)).state
        assertEquals("1/0", typing.expression)
        assertNull("and 1/0 previews nothing", typing.preview)
        assertEquals("mid-thought input keeps the last answer", "5", typing.result)

        val failed = equals(typing).state
        assertEquals(ExpressionError.DivisionByZero, failed.error)
        assertNull("a confident number beside a red error invites believing the number", failed.result)
    }

    @Test
    fun `a failed commit nulls a preview it did not write`() {
        // **Hand-built on purpose, because no sequence of actions can reach this state.**
        // A non-null preview does imply the last evaluation succeeded, and every arm that changes the
        // expression or the caret recomputes — so on this transition function a failed commit always
        // finds `preview` already null, and the argument is sound. **It is a property of the function
        // and not of the type**, and `CalculatorUiState` is an all-defaults data class that Task 8's
        // ViewModel lives beside: a hand-built state, or a restored one, puts a stale `5` beside a red
        // `1/0`. So the arm nulls it unconditionally and this pins that. The mutation this names —
        // writing only `error` — left all hundred of these green, which is why the test exists rather
        // than the argument.
        val handBuilt = CalculatorUiState(
            expression = "1/0",
            cursor = 3,
            preview = "5",
            result = "5",
        )
        val reduction = equals(handBuilt)
        assertEquals(ExpressionError.DivisionByZero, reduction.state.error)
        assertNull("a stale preview describes a line that is no longer there", reduction.state.preview)
        assertNull("and the committed answer goes with it", reduction.state.result)
    }
}

/**
 * The refusal, written from literals rather than imported, so this asserts *which* kind and *which*
 * reason: importing the production constant would move the expectation with the change. It also pins
 * that no new `ExpressionError` case was added — this must be the engine's own `Domain` to compile.
 */
private val TOO_WIDE = ExpressionError.Domain("=", "a result too large to hold in an editable line")
