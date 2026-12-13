package com.aion.calculator

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorCore
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorKeyKind
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.DisplayPolicy
import com.aion.calculator.core.cogBlock
import com.aion.calculator.core.displayExpression
import com.aion.calculator.core.withExpression
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.ExpressionError
import java.math.BigDecimal
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.Value.Scalar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The whole calculator, with the real engine.
 *
 * **Every assertion here runs the actual `:core:engine` parser, evaluator and formatter.** There is no
 * fake in this file, which is what design §3.1 bought: a test against a fake engine would be a test of
 * the fake, and a reducer is exactly the code where a fake's answers would be the answers under test.
 *
 * **Every expected value is a literal, typed by hand from the engine's own documented rules.** Nothing
 * here calls [NumberFormatter] to build an expectation, because an expectation computed the same way
 * as the result passes no matter what the code does. Where a value looks surprising — `sin(30)` in
 * degrees formatting as `0.5` while its raw value is `0.49999999999999994` — the comment gives the
 * arithmetic, because a surprising literal that cannot be explained is a literal that will be "fixed"
 * the next time it fails.
 *
 * **The numeric values were read from the engine itself before being written here**, which is not the
 * same as deriving them from the code under test: `:core:engine` is a *dependency* and its KDoc names
 * itself the authority on its own results, while the code under test is the reducer three files away.
 */
class CalculatorCoreTest : ReducerFixture() {

    /**
     * Bracket pairs in the nested-expression test below, and why this figure and not "a lot".
     *
     * **Twenty times the depth at which this JVM's stack actually overflows**, which was bisected at
     * 1,025. The margin is not caution for its own sake: the depth that overflows is a property of the
     * thread's stack size, which Gradle, an IDE and a device all set differently, so a test sitting one
     * pair above the local limit would pass on the machine that wrote it and fail everywhere else. **A
     * bound chosen after seeing the failure is not a bound, and the same is true of a test depth
     * chosen from a guess** — this one is twenty times a measurement, and the comment that uses it says
     * which measurement.
     */
    private companion object {
        const val NESTED_PAIRS = 20_000
    }

    // ---- the shape of the state -------------------------------------------------

    @Test
    fun `a fresh calculator is empty, on the basic keypad, in degrees`() {
        // **The defaults, all six of them that are not expressions.** A field's default is behaviour: it
        // is what a user sees before they touch anything and what a restored state that saved nothing
        // falls back to. The break this names is a changed default — `angleMode` starting in radians, or
        // `cursor` starting at 1.
        //
        // **The seventh this used to assert is gone, and its absence is the assertion's own news.**
        // `2nd`'s latch was a field from Task 5 to Task 6, and "2nd must not be latched on a fresh
        // calculator" was true of a field rather than of a screen. **A latch that cannot be held here
        // cannot be wrongly held here**, and the absence is not something an assertion can pin — it is
        // pinned by the type, and `CalculatorUiState`'s KDoc is where that is argued.
        assertEquals("", start.expression)
        assertEquals(0, start.cursor)
        assertNull(start.preview)
        assertNull(start.result)
        assertNull(start.error)
        assertEquals(CalculatorMode.BASIC, start.mode)
        assertEquals(AngleMode.DEGREES, start.angleMode)
    }

    // ---- text at the caret -------------------------------------------------------

    @Test
    fun `digits build an expression and a live preview`() {
        // **One reduction per key, and the preview is derived rather than asked for.** The break this
        // names is an INSERT arm that edits without calling `recompute`: the expression would be right
        // and the preview stale, which is the one defect no display test would catch.
        val state = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)
        assertEquals("2+3", state.expression)
        assertEquals(3, state.cursor)
        assertEquals("5", state.preview)
        assertNull(state.error)
    }

    @Test
    fun `an edit lands at the caret and not at the end of the string`() {
        // **The caret is the only place an edit is placed**, which is the whole reason a caret exists:
        // a reducer that appended would produce `1+29` here and pass every other text test in this file.
        val typed = type(CalculatorKey.DIGIT_1, CalculatorKey.ADD, CalculatorKey.DIGIT_2)
        val moved = core.reduce(typed, CalculatorAction.SetCursor(0)).state
        assertEquals("91+2", press(moved, CalculatorKey.DIGIT_9).state.expression)
        assertEquals(1, press(moved, CalculatorKey.DIGIT_9).state.cursor)
    }

    @Test
    fun `the caret is clamped, because a TextField's TextRange can arrive out of range`() {
        // `ExpressionText`'s own rule: `String.substring` throws rather than saturating, and this is
        // called on every keystroke, which is the worst place to find out. The break is a `SetCursor`
        // arm that assigns the position without clamping — 99 here, and a crash rather than a failure.
        val typed = type(CalculatorKey.DIGIT_1, CalculatorKey.DIGIT_2)
        assertEquals(2, core.reduce(typed, CalculatorAction.SetCursor(99)).state.cursor)
        assertEquals(0, core.reduce(typed, CalculatorAction.SetCursor(-1)).state.cursor)
    }

    @Test
    fun `backspace deletes the character before the caret`() {
        // The break is a backspace that trims the end of the string instead of the text before the
        // caret — invisible at caret 3, wrong at every other caret, which is why the caret matters.
        val typed = type(CalculatorKey.DIGIT_1, CalculatorKey.DIGIT_2)
        assertEquals("1", core.reduce(typed, CalculatorAction.Backspace).state.expression)
    }

    @Test
    fun `backspace at the start of the line is a no-op and not a crash`() {
        // **`backspaceAt` returns the text unchanged at cursor 0**, so the text has to be non-empty for
        // this to be a test of anything — from an empty line any reducer passes. The caret is moved to
        // 0 first, which is also how a user reaches this state. The break is a backspace that trims
        // the end of the string regardless of the caret, which would silently delete the `1`.
        val atStart = core.reduce(
            type(CalculatorKey.DIGIT_1, CalculatorKey.DIGIT_2),
            CalculatorAction.SetCursor(0),
        ).state
        assertEquals("12", atStart.expression)
        val after = core.reduce(atStart, CalculatorAction.Backspace).state
        assertEquals("12", after.expression)
        assertEquals(0, after.cursor)
    }

    @Test
    fun `the direct-edit field replaces the text and the caret together`() {
        // **The paste path**, and it carries the caret so the two cannot arrive out of step. The break
        // is a `ReplaceExpression` arm that sets `expression` and leaves `cursor` — the preview would
        // then be computed for the wrong caret, and the ghost with it.
        val edited = core.reduce(start, CalculatorAction.ReplaceExpression("3*4", 3)).state
        assertEquals("3*4", edited.expression)
        assertEquals(3, edited.cursor)
        assertEquals("12", edited.preview)
        assertNull(edited.error)
    }

    @Test
    fun `a direct edit re-derives the preview and drops the error`() {
        // **Both halves, from a state that has an error on it.** The break is either one: a
        // `ReplaceExpression` that does not recompute leaves `5` from the old text, and one that does
        // not clear `error` leaves a red field the user has already corrected.
        val errored = equals(type(CalculatorKey.DIGIT_1, CalculatorKey.DIVIDE, CalculatorKey.DIGIT_0)).state
        assertNotNull("this state must have an error for the test to mean anything", errored.error)
        val edited = core.reduce(errored, CalculatorAction.ReplaceExpression("2+2", 3)).state
        assertEquals("4", edited.preview)
        assertNull(edited.error)
    }

    @Test
    fun `a decimal point and the digit after it are one number`() {
        // `Tokenizer.scanNumber` normalises a trailing `.` to `2.0` and extends the same literal for
        // the `7`, so this is `2.7` and not `2.*7`. The break is a reducer that bypasses
        // `insertKeyFor` — and it is the *number*, not an error, so nothing on screen would look wrong.
        val state = type(CalculatorKey.DIGIT_2, CalculatorKey.DECIMAL, CalculatorKey.DIGIT_7)
        assertEquals("2.7", state.expression)
        assertEquals("2.7", state.preview)
    }

    @Test
    fun `a constant after a digit gets the multiply the grammar refuses to infer`() {
        // **The silent-parse case.** `2e` is the tokenizer's exponent marker, so a reducer that
        // inserted the key's own text would hand the engine an exponent and report nothing. The break
        // is bypassing `insertKeyFor`; the assertion is on the expression because that is where the
        // defect is visible, and on the value because a wrong one is not.
        val state = type(CalculatorKey.DIGIT_2, CalculatorKey.EULER)
        assertEquals("2*e", state.expression)
        assertEquals("5.43656365691809", state.preview)
    }

    @Test
    fun `the constants resolve as the engine already registers them`() {
        // `π` is U+03C0 and there is no ASCII `pi` alias; the core binds nothing, so this is the
        // assertion that fails if `PI.insert` ever becomes the ASCII spelling. Both values are the
        // engine's thirty-five-place truncations read back at fifteen digits.
        assertEquals("3.14159265358979", type(CalculatorKey.PI).preview)
        assertEquals("2.71828182845905", type(CalculatorKey.EULER).preview)
    }

    @Test
    fun `a postfix percent ends the value, so fifty percent is a half`() {
        // `%` is postfix in the engine, so `50%` is a *complete* expression and evaluates to `0.5`. The
        // break is a preview that never recomputed on the `%` keystroke: `50` would still be showing.
        assertEquals("0.5", type(CalculatorKey.DIGIT_5, CalculatorKey.DIGIT_0, CalculatorKey.PERCENT).preview)
    }

    // ---- the preview -------------------------------------------------------------

    @Test
    fun `a half-typed expression has no preview and is NOT an error`() {
        // **Design §5.3, and the distinction the whole feature turns on.** `2+` is a thought in
        // progress. The break is a `recompute` failure arm that surfaced the engine's error: every
        // keystroke would flash the line red, which is the flicker §5.3 exists to forbid.
        val state = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD)
        assertEquals("2+", state.expression)
        assertNull(state.preview)
        assertNull("a half-typed expression must not look like a mistake", state.error)
    }

    @Test
    fun `an expression the engine refuses on its merits is still not an error`() {
        // **A domain failure rather than a syntax one**, which is the pair the previous test does not
        // cover: `log(0)` tokenizes and parses perfectly and is refused by the function. A `recompute`
        // that reported only *syntax* failures would pass the test above and fail this one.
        val state = type(CalculatorKey.LOG_BASE_TEN, CalculatorKey.DIGIT_0)
        assertEquals("log(0)", state.displayExpression())
        assertNull(state.preview)
        assertNull("the user is still typing", state.error)
    }

    @Test
    fun `the angle unit is degrees by default and the toggle reaches radians`() {
        // **Two literals for the same text, and they are the whole point of the toggle.** `sin(30)` in
        // degrees is `0.49999999999999994` as a `Double` — one ulp under a half, because
        // `Math.toRadians(30)` is not exact — which rounds at fifteen digits to `0.5`; the same text in
        // radians is `-0.988031624092862`. **The expression is `sin(30` with the ghost supplying the
        // bracket**, which is how a user is halfway through typing this in the first place: pressing
        // `sin` and leaving the argument empty evaluates to nothing at all.
        val degrees = type(CalculatorKey.SINE, CalculatorKey.DIGIT_3, CalculatorKey.DIGIT_0)
        assertEquals("sin(30)", degrees.displayExpression())
        assertEquals("0.5", degrees.preview)

        val radians = press(degrees, CalculatorKey.ANGLE_MODE).state
        assertEquals(AngleMode.RADIANS, radians.angleMode)
        assertEquals("-0.988031624092862", radians.preview)
    }

    @Test
    fun `setting the angle unit outright evaluates in the unit that was set`() {
        // The other route to the same setting, which a restore path needs and a key cannot provide.
        // The break is a `SetAngleMode` arm that copies the field and returns, without recomputing.
        val degrees = type(CalculatorKey.SINE, CalculatorKey.DIGIT_3, CalculatorKey.DIGIT_0)
        val radians = core.reduce(degrees, CalculatorAction.SetAngleMode(AngleMode.RADIANS)).state
        assertEquals(AngleMode.RADIANS, radians.angleMode)
        assertEquals("-0.988031624092862", radians.preview)
    }

    @Test
    fun `the core writes the angle unit into the context it was given`() {
        // **The one permitted side effect, observed from outside the core.** `EvalContext.angleMode` is
        // a `var` because the unit is a setting, so the core owns writing it — but the object is the
        // *caller's*, which is what makes `reduce` a function of `(state, action)` **plus** the
        // context and is why the core holds the engine for its lifetime. The break is a core that
        // copied the context, or built an `Engine` per call: both would leave this one at `DEGREES`.
        val context = EvalContext(AngleMode.DEGREES)
        CalculatorCore(context)
            .reduce(start, CalculatorAction.SetAngleMode(AngleMode.RADIANS), DisplayPolicy.PUBLISHED)
        assertEquals(AngleMode.RADIANS, context.angleMode)
    }

    @Test
    fun `a state that arrives in radians is evaluated in radians without a toggle first`() {
        // **A restore, not a keystroke.** A `SavedStateHandle` says `RADIANS` while this core's context
        // still says `DEGREES`, and the first reduction after a rotation recomputes the preview — so
        // the unit has to be read from the state on the way in rather than remembered from the last
        // toggle. The break is a core that only writes the unit where a toggle happens.
        val radians = type(CalculatorKey.SINE, CalculatorKey.DIGIT_3, CalculatorKey.DIGIT_0)
            .let { core.reduce(it, CalculatorAction.SetAngleMode(AngleMode.RADIANS)).state }
        val freshCore = CalculatorCore(EvalContext(AngleMode.DEGREES))
        val recomputed = freshCore
            .reduce(radians, CalculatorAction.SetCursor(6), DisplayPolicy.PUBLISHED)
            .state
        assertEquals("-0.988031624092862", recomputed.preview)
    }

    @Test
    fun `many keystrokes through one core leave the last one correct`() {
        // **Engine reuse, from the side the reuse can break.** `Parser` holds a token cursor and
        // `Parser.parseSafely` resets it before each parse; two hundred evaluations through one engine
        // is the shape that would notice if a future engine stopped doing so. **It does not prove the
        // engine is reused** — a core building one per call would pass it too — and the KDoc on the
        // field, not this test, is that guarantee.
        val typed = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)
        for (round in 0 until 200) {
            assertEquals("round $round", "5", core.reduce(typed, CalculatorAction.SetCursor(3)).state.preview)
        }
    }

    // ---- the toggles and the clear ----------------------------------------------

    /**
     * **`2nd` changes nothing here, and that is the contract rather than a gap.**
     *
     * **The latch moved to `KeyGridPopup` in one-keypad Task 6 and the state lost the field with it**, so
     * `reduceKey`'s [CalculatorKeyKind.TOGGLE_SECOND] arm returns the state untouched and
     * `CalculatorAction.ToggleSecond` no longer exists. **This test is what that arm is pinned by**, and
     * it is worth being exact about what it can and cannot see.
     *
     * **What it holds: the press does not reach the evaluation path.** The strongest form of "nothing
     * else" is state equality, and the committed case is the one that earns the name — a *committed* state
     * has a null preview by ruling 3, so a `recompute` on the shift press would hand one back and the
     * equality would break. **A half-typed state would not catch that mutation at all**: `sin(4` already
     * previews to `0.0697564737441253`, and recomputing it produces the same number, so the two states are
     * equal either way. **A test that cannot fail is not a test**, so the committed case is in it.
     *
     * **What it cannot hold, and this is the honest cost of the move: the latch itself.** Three tests here
     * used to walk it — that the shift is a drawing instruction, that two presses return to the start, and
     * that `AC` does not unlatch it. **A latch in a composable is not reachable from a JVM suite**, so
     * those are now `KeyGridPopup`'s KDoc and a device. **What survives is the boundary: the app does not
     * answer for the shift, so a press that got past the panel cannot have quietly evaluated something.**
     *
     * **The two rows are still compared, because the *data* for the panel's two states is on this side of
     * the module boundary.** A `2nd` whose two states were the same table would be a control the user
     * could press and see nothing happen, and `KeypadTest` holds both states against the design system's.
     */
    @Test
    fun `second changes nothing in this app, because the panel owns the latch`() {
        val committed = equals(type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)).state
        assertNull("the precondition: a committed state has no preview", committed.preview)
        assertEquals(
            "a 2nd press that reached the reducer must not evaluate: the shift changes glyphs, not values, " +
                "so a preview here would mean it had been wired into the evaluation path",
            committed,
            press(committed, CalculatorKey.SECOND_FUNCTIONS).state,
        )

        val typed = type(CalculatorKey.SINE, CalculatorKey.DIGIT_4)
        assertEquals(
            "and the same on a half-typed line, which is the case that cannot catch a recompute and is " +
                "here so the equality is about the whole contract rather than about one state",
            typed,
            press(typed, CalculatorKey.SECOND_FUNCTIONS).state,
        )
        assertEquals(
            "twice over, because a latch that could be un-pressed had two states to hold and this has " +
                "none: the press is idempotent from here rather than a toggle",
            committed,
            press(press(committed, CalculatorKey.SECOND_FUNCTIONS).state, CalculatorKey.SECOND_FUNCTIONS)
                .state,
        )

        val primary = cogBlock(secondActive = false)
        val shifted = cogBlock(secondActive = true)
        assertEquals("the base layer has four rows", 4, primary.size)
        assertEquals(
            "and the second layer has four too, because 2nd substitutes a whole block rather than a row " +
                "and both layers are the same height",
            4,
            shifted.size,
        )
        assertFalse("and the two layers must differ", primary == shifted)
    }

    @Test
    fun `clear empties the line and keeps the tool and the unit`() {
        // **The two settings that are not about the calculation.** Every calculator keeps its tool
        // through a clear. The break is a `cleared` that rebuilt the defaults, which would silently reset
        // the unit to degrees — and the user would not notice until the next `sin`.
        // **The tool is set by copying the state rather than by an action, because Task 3 deleted
        // `SelectMode`**: nothing in phase 1 changes the tool, so the hand-built state is the only way
        // to reach a non-default one and `cleared` is the only thing that could quietly drop it.
        //
        // **The shift is not the third of the three any more, and it was not dropped — there is nothing
        // to keep.** A user who latched `2nd`, pressed `AC` and reopened the panel gets the primary row,
        // which is exactly what closing and reopening the panel gives them. `CalculatorCore.cleared`'s own
        // KDoc says so, and this is the assertion that the state cannot hold a latch across a clear even
        // by accident.
        val loaded = core.reduce(
            start.copy(mode = CalculatorMode.SCIENTIFIC),
            CalculatorAction.SetAngleMode(AngleMode.RADIANS),
        ).state

        val expected = CalculatorUiState(
            mode = CalculatorMode.SCIENTIFIC,
            angleMode = AngleMode.RADIANS,
        )
        assertEquals(expected, core.reduce(loaded, CalculatorAction.Clear).state)
        assertEquals("the AC key must be the action", expected, press(loaded, CalculatorKey.CLEAR).state)
    }

    // ---- totality ----------------------------------------------------------------

    @Test
    fun `an expression nested past the parser's stack is an error, not a crash`() {
        // **What "deeply nested" means here is 20,000 pairs of brackets, and the figure is not
        // arbitrary.** Bisected on this JVM's stack, `engine.evaluate` overflows at **1,025** nested
        // pairs — about 2,050 characters, which is a paste and not a keystroke, and design §7.2's
        // direct-edit field is a real `TextField`, so a paste is a supported way into this calculator.
        // **Twenty times the measured boundary**, because the test has to overflow on a machine with a
        // larger stack too: a depth chosen just above the local limit would pass here by luck and fail
        // on a CI box with `-Xss4m`.
        val nested = "(".repeat(NESTED_PAIRS) + "1" + ")".repeat(NESTED_PAIRS)

        // **Arrived at through `ReplaceExpression`, because that is how a paste arrives** and it is
        // the only action that can put 40,001 characters on the line. §5.3's rule then holds it: a
        // half-finished thought leaves `preview` and `error` null, so *typing* this shows nothing —
        // which is correct, and is why the assertion that an error exists is on `=` rather than here.
        val typed = core.reduce(start, CalculatorAction.ReplaceExpression(nested, nested.length)).state
        assertEquals("the user's own input survives the refusal", nested, typed.expression)
        assertNull("and nothing is previews it while they are still typing", typed.preview)
        assertNull("nor is it an error yet", typed.error)

        // **The press of `=` is where the message has to appear, because an assertion on a crash is
        // not an assertion.** A `StackOverflowError` that escaped `parseSafely` — which is what this
        // test exists to prevent, and what it did before `CalculatorCore.evaluate` caught it — would
        // take the whole test worker with it, so this line is the difference between a green suite and
        // a red one for a *structural* reason rather than an assertion about a wrong value.
        val committed = equals(typed)
        assertEquals(
            "the message names the expression and the nesting, and nothing else",
            "this expression is undefined for nested too deeply to evaluate",
            committed.state.error?.message,
        )
        assertNull("a refused nesting invents no answer", committed.state.result)
        assertNull("and leaves no preview of one", committed.state.preview)

        // **The calculator still works afterwards, and that is half of what makes the catch safe.**
        // Unwinding has already restored the stack by the time the handler runs, so the next
        // reduction must be a normal one — a catch that left the thread wedged would satisfy every
        // assertion above and then fail the next keystroke in a real session.
        assertEquals("5", type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3).preview)
    }

    @Test
    fun `every action reduces the empty state without throwing, to the line it names`() {
        // **A table of literals, one row per action**, because a reducer is called on keystrokes and on
        // a restore with whatever state it has — including an empty one. The break each row names is
        // the arm that mishandles a blank expression: `SetCursor` without the clamp, `Backspace`
        // slicing an empty string, or an action that recomputed on nothing and reported it.
        //
        // **`InsertKey(SECOND_FUNCTIONS)` is in the table and `ToggleSecond` is not, and that is Task 6's
        // count movement rather than a gap.** The action was deleted with the field it wrote, so there are
        // five non-key actions here where there were six; the *key* is still walked, because `2nd` is
        // still a key this app can be handed and its arm's whole contract is that it changes nothing.
        val expected = mapOf<CalculatorAction, String>(
            CalculatorAction.InsertKey(CalculatorKey.DIGIT_5) to "5",
            CalculatorAction.Backspace to "",
            CalculatorAction.Equals to "",
            CalculatorAction.Clear to "",
            CalculatorAction.SetCursor(3) to "",
            CalculatorAction.SetCursor(-1) to "",
            CalculatorAction.ReplaceExpression("7", 1) to "7",
            CalculatorAction.ReplaceExpression("7", 99) to "7",
            CalculatorAction.SetAngleMode(AngleMode.RADIANS) to "",
            CalculatorAction.InsertKey(CalculatorKey.CLEAR) to "",
            CalculatorAction.InsertKey(CalculatorKey.SECOND_FUNCTIONS) to "",
        )
        val wrong = expected.keys
            .map { action -> action to core.reduce(start, action).state }
            .filter { (action, state) -> state.expression != expected[action] }
            .map { (action, state) -> "$action leaves '${state.expression}', pinned '${expected[action]}'" }
        assertEquals("actions whose expression is not the one the table pins", emptyList<String>(), wrong)
    }

    // ---- variables (Phase 4) ---------------------------------------------------

    @Test
    fun `a bound variable evaluates through the calculator and refuses when removed`() {
        // **The removal half is Review Focus 5's pin**: a line still naming a deleted variable must
        // surface the engine's UnknownIdentifier refusal, never a crash or a stale bound value.
        val calculator = CalculatorCore(EvalContext())
        calculator.bindVariable("x", BigDecimal("41"))
        assertEquals(BigDecimal("41"), calculator.variableBindings()["x"])

        val bound = calculator.reduce(start, CalculatorAction.ReplaceExpression("x + 1", 5), DisplayPolicy.PUBLISHED).state
        assertEquals("42", bound.preview)

        assertEquals(true, calculator.removeVariable("x"))
        // **Through Equals, because recompute leaves error null by design** — a live preview is a
        // thought in progress and stays silent (§5.3, recompute's KDoc); the refusal is reported by
        // the commit, which is the action that asserts the line.
        val typed = calculator.reduce(start, CalculatorAction.ReplaceExpression("x", 1), DisplayPolicy.PUBLISHED).state
        assertNull(typed.preview)
        val removed = calculator.reduce(typed, CalculatorAction.Equals, DisplayPolicy.PUBLISHED).state
        assertEquals(ExpressionError.UnknownIdentifier("x"), removed.error)
    }

    @Test
    fun `clearing variables empties what the core hands out`() {
        val calculator = CalculatorCore(EvalContext())
        calculator.bindVariable("x", BigDecimal("1"))
        calculator.bindVariable("y", BigDecimal("2"))
        calculator.clearVariables()
        assertEquals(emptyMap<String, BigDecimal>(), calculator.variableBindings())
        assertEquals(false, calculator.removeVariable("x"))
    }
}

/**
 * How a test drives the reducer, in one place.
 *
 * **Shared rather than copied**, because `type`, `press` and `equals` are three definitions of how to
 * reach the core, and two copies of them could disagree about which action a key press is — the same
 * objection this project raises about a duplicated `'0'..'9'` range in `KeyInsert.kt`.
 *
 * **A base class rather than top-level helpers, and the reason is state.** The core holds the
 * [EvalContext] whose `angleMode` the toggle tests write, so it has to be a *fresh* one per test
 * method: a top-level `val core` is initialised once per JVM, and the radians tests would leak their
 * setting into whatever ran after them. A test whose answer depends on the order it ran in is the
 * worst kind, and this is the shape that avoids one without each test having to remember to reset.
 *
 * **[core] is a [CoreUnderTest] rather than a [CalculatorCore], and that is what keeps this file at
 * 475 lines.** `reduce` names the display policy these arithmetic tests draw at, once, in the wrapper
 * — see that file's KDoc for why the policy is not a default on the production signature.
 *
 * **Public rather than `internal`, and only because of the compiler.** JUnit 4 has to instantiate the
 * test class reflectively, so the two classes have to be public — and Kotlin refuses a public subclass
 * of an `internal` supertype. The production types in this package are all `internal`; this one is in
 * the test source set, which is not published, so nothing escapes either way.
 */
abstract class ReducerFixture {

    /** A core over a fresh DEGREES context, so the angle tests cannot leak into each other. */
    internal val core = CoreUnderTest(CalculatorCore(EvalContext()), DisplayPolicy.PUBLISHED)

    /** The state a fresh calculator publishes, built from the defaults `CalculatorCoreTest` pins. */
    internal val start = CalculatorUiState()

    /** Types [keys] in order from [start], the way a finger would. */
    internal fun type(vararg keys: CalculatorKey): CalculatorUiState =
        keys.fold(start) { state, key -> core.reduce(state, CalculatorAction.InsertKey(key)).state }

    internal fun press(state: CalculatorUiState, key: CalculatorKey) =
        core.reduce(state, CalculatorAction.InsertKey(key))

    internal fun equals(state: CalculatorUiState) = core.reduce(state, CalculatorAction.Equals)
}
