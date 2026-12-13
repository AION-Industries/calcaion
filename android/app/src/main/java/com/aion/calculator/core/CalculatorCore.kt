package com.aion.calculator.core

import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.ExpressionError
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.Value
import com.aion.calculator.core.engine.errorOrNull
import java.math.BigDecimal

/**
 * The calculator, as one function of `(state, action)` — plus one thing it writes as it goes.
 *
 * **One [Engine] for the lifetime of the instance, and that is load-bearing.**
 * `Parser.parseSafely` resets its own token cursor before each parse, with a comment saying it is
 * there because the live preview reuses one instance across keystrokes. Building an [Engine] per call
 * would also be correct and would throw that guarantee away, so the field is the reason this class is
 * written this way rather than the obvious alternative.
 *
 * **The one side effect is writing the angle unit into the [EvalContext] the engine was built with**,
 * and [evaluate] is the only place that does it — immediately before every call to the engine, from
 * [CalculatorUiState.angleMode] rather than from anything the action carried. **That is what makes
 * `reduce` a function of `(state, action)` *plus* the context**: the caller's context is read, and
 * written, across the whole lifetime of this object. Putting the write in one place also means the
 * unit can never be stale in the one case that matters, where a state arrives from outside — a
 * `SavedStateHandle` after a rotation says `RADIANS` while this core's context still says `DEGREES`,
 * and the first preview would otherwise be computed in the wrong unit. Nothing else in this file
 * reaches outside itself.
 *
 * **The core may not import `android.*` and may not start a coroutine.** That is the whole reason
 * `CalculatorCoreTest` can drive the entire calculator — real engine, real formatting, real errors — in
 * a JVM suite with no fake and no emulator. The single cost is that it cannot publish anything, and
 * [Reduction] is how it hands the commit out instead.
 *
 * **Re-parsing on every keystroke costs 95.5 µs at its worst, and that is the figure worth keeping.**
 * `PreviewCostTest` measured the worst expression a user can type in phase 1 —
 * `sin(cos(tan(asin(acos(sqrt(cbrt(log(1.5))))))))+2^3^2*π%` — at **24.9 µs on a quiet machine** and at
 * **95.5 µs on 87% CPU load**, a 3.9× swing. **The KDoc records the worse of the two on purpose**: the
 * quiet figure is the flattering one, the loaded figure is what a keystroke can actually cost while
 * the phone is busy, and 95.5 µs is not a ceiling — a busier run will exceed it. Even so it is 0.57% of
 * a 60 Hz frame, which is why the preview is not debounced and why no state field for a debounce
 * exists. A measurement that is not written down is a measurement the next reader will assume.
 */
internal class CalculatorCore(context: EvalContext) {

    private val engine = Engine(context)

    // **There is deliberately no `init` block and no binding.** An earlier draft of this plan bound
    // `pi` and `e` here and that was wrong twice over. The engine's `CONSTANTS` already registers `π`,
    // `e`, `φ`, `c` and `g`, keyed exactly as the user must type them, and `ConstantsTest` pins those
    // keys; worse, binding `"e"` would have *overwritten* the engine's value, which is a deliberate
    // truncation to thirty-five places that its own KDoc spends a paragraph defending. The keypad
    // inserts the symbols and the engine resolves them. Nothing here binds anything.

    /**
     * The only place state changes.
     *
     * **Which arms recompute, and the rule behind the answers:**
     *
     * - **Text changes** — [CalculatorAction.InsertKey] of an inserting key, [Backspace],
     *   [ReplaceExpression] — recompute, because [CalculatorUiState.displayExpression] has changed.
     * - **[SetCursor] recomputes**, and it is the one arm that surprises: the ghost is scoped to the
     *   caret, so moving the caret over a `(` legitimately changes what the expression means and the
     *   preview has to follow.
     * - **[SetAngleMode] and [CalculatorKeyKind.TOGGLE_ANGLE] recompute**, because the unit changes the
     *   *value* — the same text is a different answer in each.
     * - **[CalculatorKeyKind.TOGGLE_SECOND does nothing at all, and that is a ruling rather than a gap.**
     *   See [reduceKey]: the `2nd` key's latch is `KeyGridPopup`'s, the panel swallows the press before it
     *   reaches here, and an arm that *could* be reached would mean the latch had two owners.
     * - **[Clear] does not recompute**, because there is nothing left to evaluate.
     *
     * **The `SelectMode` arm is gone and the reduction it made is gone with it.** It set a mode without
     * touching the expression, so it did not recompute — and the arm was the only thing in this `when`
     * that existed to change a keypad variant. **Nothing dispatches a mode change any more**, which is
     * the honest consequence of deleting the control that did: the state machine has seven arms and
     * [CalculatorUiState.mode] has no writer, which its own KDoc records as a read-now-write-later
     * field rather than a defect. `displayHeightBudget`'s counterpart on the layout side went the same
     * way, and the test that used to pin the arm's non-recompute property went with it — **a property
     * of an arm that does not exist cannot fail, and a test that cannot fail is worse than none.**
     *
     * **[display] is a third argument rather than a field on this class, and that is what keeps this
     * function the pure one the rest of the project depends on.** §3.7's precision and exact mode
     * decide what a number *looks* like, they arrive from a store this class cannot read, and the core
     * is one object for the whole process — so a `var` here would be mutable state on a class whose
     * virtue is that `reduce` is a function of what it is given, and it would be a second holder of a
     * value alongside `AppSettings`. **No default argument either**: a defaulted `display` would leave
     * every call that forgot it silently on the published policy, which is the "a seam that looks wired
     * and carries nothing" shape this project has refused three times — and, worse, it would make
     * `SettingsDisplayTest` green against a core that had dropped the policy on the floor.
     * `SettingsDisplayTest` holds the chain from the settings to the drawn string.
     *
     * **The `ToggleSecond` arm went with the field it wrote, and Task 6 is why there are seven arms.**
     * Nothing in this module dispatched it any more, which is the same argument `CalculatorAction`'s own
     * KDoc makes about an arm with no dispatcher: **a control reachable only through a component this
     * module cannot see is not this module's business.**
     */
    fun reduce(state: CalculatorUiState, action: CalculatorAction, display: DisplayPolicy): Reduction =
        when (action) {
            is CalculatorAction.InsertKey -> reduceKey(state, action.key, display)
            is CalculatorAction.InsertText -> {
                // **The matrix editor's arm (Phase 3, batch 5)** — the same text-change path a key
                // takes, carrying the composed literal instead of a key. [insertTextFor] applies the
                // multiply rule, so `2` then the editor's insert composes `2*[[1,2],[3,4]]`.
                val edit = insertTextFor(state.expression, state.cursor, action.text)
                Reduction(recompute(state.withExpression(edit.text, edit.cursor), display))
            }
            CalculatorAction.Backspace -> {
                val edit = backspaceAt(state.expression, state.cursor)
                Reduction(recompute(state.withExpression(edit.text, edit.cursor), display))
            }
            CalculatorAction.Equals -> commit(state, display)
            CalculatorAction.Clear -> Reduction(cleared(state))
            is CalculatorAction.SetCursor ->
                Reduction(recompute(state.copy(cursor = clampCursor(state.expression, action.position)), display))
            is CalculatorAction.ReplaceExpression ->
                Reduction(recompute(state.withExpression(action.text, action.cursor), display))
            is CalculatorAction.SetAngleMode -> Reduction(recompute(state.copy(angleMode = action.mode), display))
        }

    /**
     * The Phase 4 variables surface — four delegations to the context this core's one [Engine] reads.
     *
     * **Delegations and nothing more, because the one-writer arrangement is the point.** The panel
     * binds, lists, removes and clears through here so the calculator's context stays the single holder
     * of bindings; a second copy in the panel would be a second answer to "what is `x`". A snapshot
     * handed out here is [EvalContext.bindingsSnapshot]'s copy, so a panel holding it can neither
     * mutate the context through it nor watch it change under a drawn list.
     */
    fun variableBindings(): Map<String, BigDecimal> = engine.context.bindingsSnapshot()

    fun bindVariable(name: String, value: BigDecimal) = engine.context.bind(name, value)

    fun removeVariable(name: String): Boolean = engine.context.removeBinding(name)

    fun clearVariables() = engine.context.clearBindings()

    /**
     * One key, dispatched on its [CalculatorKey.kind].
     *
     * **Five arms for five kinds, and every kind named.** The compiler checks that, which is the whole
     * reason a kind is an enum value rather than a flag on the key: an earlier version of this `when`
     * had four arms, and `CalculatorKeyKind.TOGGLE_SECOND` — added by Task 5 — had none, so the `2nd`
     * key was a key that did nothing.
     *
     * **Every arm is the arm the equivalent action uses**, so a key press and the action a screen cannot
     * press are one implementation rather than two that have to agree: [CalculatorAction.Equals] and
     * [CalculatorKeyKind.COMMIT] both call [commit], and [CalculatorAction.Clear] and
     * [CalculatorKeyKind.CLEAR] both call [cleared].
     *
     * ## The one arm that is deliberately inert, and why it is inert rather than absent
     *
     * **[TOGGLE_SECOND] returns the state as it is, and that is a decision rather than a leftover.** `2nd`
     * is a real key and still means "toggle the shifted set", so the kind has to keep saying so — a `2nd`
     * filed under [CalculatorKeyKind.INSERT] would be a lie about a key that inserts nothing, and the arm
     * has to exist because this `when` is exhaustive. **The latch is `KeyGridPopup`'s and this module
     * never held it**: one-keypad Task 6 made the panel a `remember` local that is false again when the
     * panel closes, and `KeyGridPopupContent.isShift` keeps the press from ever arriving here. **So a
     * press that does reach this arm has already been answered, and the only honest reduction is the one
     * that changes nothing.**
     *
     * **The alternatives, and why each is worse.** Throwing would make a regression in the panel's
     * swallow fatal on a key press, and §4.8's "reads as broken" is the lesser evil — `CalculatorScreen`'s
     * own `UNKNOWN_SPEC` throw is about a key with *no* name, not one whose name is answered elsewhere.
     * **Dropping the kind would make the `when` unexhaustive or force a second description of the same
     * key**, which is the two-place answer this project removes everywhere else.
     *
     * **What this arm no longer guards is a real loss.** The three tests that pinned "the shift changes
     * nothing", "two presses return to the start" and "`AC` does not unlatch it" went with the field, and
     * a latch in a composable is not reachable from a JVM suite — so those are `KeyGridPopup`'s KDoc and a
     * device now. What survives here is a **stated boundary with a test on it**: `CalculatorCoreTest`
     * presses `2nd` and asserts the whole state is identical, which is a claim about this app's contract
     * rather than an absence nobody notices.
     */
    private fun reduceKey(
        state: CalculatorUiState,
        key: CalculatorKey,
        display: DisplayPolicy,
    ): Reduction = when (key.kind) {
        CalculatorKeyKind.INSERT -> {
            val edit = insertKeyFor(state.expression, state.cursor, key)
            Reduction(recompute(state.withExpression(edit.text, edit.cursor), display))
        }
        CalculatorKeyKind.COMMIT -> commit(state, display)
        CalculatorKeyKind.CLEAR -> Reduction(cleared(state))
        CalculatorKeyKind.TOGGLE_ANGLE -> {
            val next = if (state.angleMode == AngleMode.DEGREES) AngleMode.RADIANS else AngleMode.DEGREES
            Reduction(recompute(state.copy(angleMode = next), display))
        }
        // See the function's KDoc: `2nd` is answered by the panel and this arm is the boundary.
        CalculatorKeyKind.TOGGLE_SECOND -> Reduction(state)
    }

    /**
     * `=` commits: the answer becomes the expression, so `2+3=` then `×4=` gives `20`, and a history row
     * is handed back.
     *
     * **The alternatives were both worse.** An empty expression after `=` loses the user's own input
     * from the line they are reading, and keeping the input unrewritten makes the next keystroke
     * ambiguous — is it continuing `2+3` or replacing it? Rewriting is what every calculator does and
     * it is the only one of the three where typing after `=` has an obvious meaning.
     *
     * **The rewrite is the engine's plain form, and that is not a formatting preference.** The
     * expression is not a label: `CalculatorDisplay` draws it verbatim, §7.2 swaps it into a real
     * `TextField`, and every keystroke on that field comes back through
     * [CalculatorAction.ReplaceExpression] to be evaluated again — so it has to be a string the
     * *tokenizer* can read, and [NumberFormatter]'s is not. It groups, so `999+999=` wrote `1,998`
     * and the calculator could not continue; and it uses an exponent, so `2^70=` wrote
     * `1.18059162071741E21` and one more digit previewed `1.18059162071741E215` — a wrong number,
     * displayed, with no error. [toEditableLine] is the plain form, its width bound is its own, and
     * [CommittedResult] below is the one place the *displayed* form is right, because a history row is
     * a record of what the user saw rather than a line they can type on. **[CalculatorUiState.result] is
     * now a second such place**, for a different reason: it is not on the line and it is never re-read by
     * the tokenizer, and it has to be a type Task 8 can save.
     *
     * **An error here, and only here.** Design §5.3: a parse failure *while typing* is a half-finished
     * thought and is reported by leaving `preview` null with `error` null, while pressing `=` on
     * nonsense is a mistake and is reported. Getting this backwards turns normal typing into a flicker
     * of red, so the two rules live in two different functions and neither is shared.
     *
     * **Both derived fields are settled to null on both arms, and the failure arm is the one that has
     * to be argued for.** On the success arm [preview] is null because the expression has just become
     * the result: a preview kept from the *old* expression would describe a string that is no longer
     * on screen, and one recomputed from the new expression would be a second copy of [result] — two
     * sources of truth for one number. On the failure arm the same nulling is *just* insurance, and it
     * is done anyway: a non-null preview does imply the last evaluation succeeded, so on this
     * transition function the field is already null — but that is a property of the *function*, not of
     * the *type*, and [CalculatorUiState] is an all-defaults data class that Task 8's ViewModel lives
     * beside. A hand-built state would put a stale `5` beside a red `2+`, so the invariant is held by
     * the arm rather than by an argument about it. Mutating this to "leave it alone" left the whole
     * suite green, which is the reason the test now pins it directly instead of relying on the
     * argument.
     *
     * **[result] is cleared by a failed commit, and that is the one place ruling 2 does not apply.**
     * Ruling 2 protects an answer from being hidden by *unfinished input* — a user with `2+3=` who
     * types `4+` is mid-thought, and their `5` is still what they are reading. A failed commit is the
     * user *asserting* an expression and being told it is wrong, and a confident number beside a red
     * error invites believing the number. **The two differ on purpose: the typing path keeps it, the
     * commit path drops it**, and the plan's original arm had this clear all along — applying ruling 2
     * to this arm was over-applying it, which is why it is written out here rather than left to the
     * reader to infer from [recompute]'s silence about the same field.
     *
     * **A repeated `=` writes a second history row, and that is left as it is.** `2+3=` then `=` gives
     * `2+3=5` and then `5=5`: the identity, not the last operation repeated, which is what iOS and
     * Google do (`2+3=` `=` is 8). **Suppressing it would need the core to remember the last commit,
     * which is extra state in a core that is otherwise pure**, and the row is not wrong — it records
     * what the user saw, and they did see `5` again. **Part C owns this**: it is the task that builds
     * the history, so it is the task that can say what a repeated `=` is *for*, and a suppression rule
     * written here would be a guess about a list that does not exist yet. It is deliberately not
     * pinned by a test for the same reason — a test would make changing it this task's job.
     *
     * **A result too wide for one line is refused, and it is the third arm.** `1E2147483647=` and
     * `2^5000=` both produce a value [toEditableLine] will not render as a line, and the answer is a
     * real [ExpressionError] on screen ([RESULT_TOO_WIDE]) with **nothing else touched**: [preview]
     * survives, [result] survives, and no [CommittedResult] is handed back.
     *
     * **So the line keeps the input the user typed, and there is nothing to unwrite.** The bound is
     * checked on `precision()` and `scale()` *before* `toPlainString()` is called — that ordering is
     * the whole `OutOfMemoryError` defence — so the refused write was never begun and [expression]
     * still holds their text, character for character. **The three substitutes were each worse:** the
     * display form is this file's own bug again (`2^5000` left as `1.41246703213943E1505` would extend
     * the mantissa on the next digit), the plain form is the two-billion-character string, and a
     * truncation is a wrong number. The user's own input is the only string available for that line
     * that is certainly true. Clearing it was considered and is worse twice over: [preview] is defined
     * as the value of [displayExpression], so a kept [preview] over an emptied line is precisely the
     * "a preview describing a string that is no longer on screen" this file's success arm refuses, and
     * the alternative — nulling [preview] with it — deletes the one copy of the number that exists.
     *
     * **A refusal keeps [preview] and [result] where [Evaluation.Failed] clears both, and the
     * difference is that nothing on screen is untrue.** A failed commit means *your expression is
     * wrong*, so the numbers beside it answer a question that was never answered and both come down.
     * A refusal means *your expression is right, the answer is real, and the engine computed it* — it
     * is in the state as [preview] — and the only thing that failed is one write. The red text
     * therefore describes a limit rather than an error in the input, which is why it is
     * [ExpressionError.Domain] and not a second failure.
     *
     * **Keeping the number is not the same as drawing it, and this paragraph used to say the wrong
     * one.** It claimed the value was "on screen right now as [preview]", and it is not: the result
     * line's precedence is `error.message ?: result ?: preview` (`resultLineFor`, whose own KDoc
     * argues all three arms), so on this arm — [preview] kept, [result] null, [error] set — the line
     * draws the **message**. **That is the better of the two, and the reason is the one this arm
     * exists for: a correct 21-digit answer under a coral treatment is a confident-looking number
     * beside a red refusal, which is precisely the confusion a red result line is there to prevent.**
     * What is kept is the value, not the display of it; what the user is shown is the limit, which is
     * the one sentence about the refusal that is certainly true.
     *
     * **[result] survives a refusal on purpose, and it is not drawn — which is a distinction this
     * paragraph previously got backwards.** Whenever [error] is set beside a non-null [result] the two
     * are about *different* expressions: [result] answers a calculation the user has finished and
     * since replaced, and this arm is about the expression in front of them. **So the message outranks
     * it.** An earlier order had [result] first, on the argument that a message "would take away the
     * number they were reading" — and the number in question is the `5` from `2+3=`, not from the
     * `5^5000` now on the line. **A coral treatment is a claim about the expression above it, and a
     * stale answer under it says nothing true about that expression; [preview] is the value that
     * does.** `ResultLineTest` pins the state, and its fresh-calculator case pins the fact that the
     * two orders agree there, so the flip costs no other state.
     *
     * **Pressing `=` again refuses again, and that is honest rather than a trap.** Nothing about the
     * input changed, so nothing about the answer changed; any keystroke rewrites the line through
     * [withExpression], which clears [error], and `AC` empties it.
     */
    private fun commit(state: CalculatorUiState, display: DisplayPolicy): Reduction = when (val value = evaluate(state)) {
        is Evaluation.Failed -> Reduction(state.copy(preview = null, result = null, error = value.error))
        is Evaluation.Ok -> when (val line = value.value.toEditableLine()) {
            is EditableLine.Plain -> {
                // **Formatted once, and the one string goes into both fields.** [CalculatorUiState.result]
                // is the display's own form so that Task 8 can save it — a `Value` is not a type a
                // `SavedStateHandle` accepts — and [CommittedResult.result] has been the display's own
                // form since it was written. **Formatting twice would make the two disagreeable, which is
                // the one thing [CommittedResult] exists to prevent**, so the value is bound once here and
                // both fields read it. They are now the same string by construction rather than by
                // agreement. **Phase 3, batch 5: the value is a [Value], so a complex or matrix answer
                // commits by the same rule the scalar always did** — the answer becomes the line through
                // D10's grammar, and the display form is the one string the result line and history share.
                val displayed = displayString(
                    value.value,
                    display,
                )
                Reduction(
                    state.copy(
                        expression = line.text,
                        cursor = line.text.length,
                        preview = null,
                        result = displayed,
                        error = null,
                    ),
                    CommittedResult(state.displayExpression(), displayed, state.mode),
                )
            }
            EditableLine.TooWide -> Reduction(state.copy(error = RESULT_TOO_WIDE))
        }
    }

    /**
     * The derived fields, after any change that could affect them.
     *
     * **[result] is deliberately absent from both arms, and "absent" is scoped to these paths.** It is
     * owned by [commit] — and *only* by [commit] — so a committed answer survives every keystroke
     * until the user asks for another one or clears the line. An earlier version of this function
     * cleared it on a parse failure and left it on a success — two rules that disagree with each
     * other — and the observable consequence was that typing `4+` after `2+3=` took the `5` off the
     * screen while the user was still reading it.
     *
     * **A *failed* [commit] does clear it, and the difference is behavioural rather than a nuance of
     * wording.** Every path through this function is unfinished input: the user is still typing, so
     * the answer they are looking at is the answer to the last thing they finished. `=` is the one
     * action that is an *assertion* — the user saying "this is what I mean" — and being told it is
     * wrong is not a half-finished thought. **The KDoc on [commit] carries the full argument; this
     * sentence exists so the reader who arrives here first is told that [commit] writing the field is
     * a second rule and not an oversight**, which is precisely the mistake an earlier version of this
     * file made by reading "commit owns result" as "nothing else may clear it".
     *
     * **A failure leaves [error] null as well as [preview].** That is §5.3's whole rule, and it is
     * why this function cannot share its failure arm with [commit]: the same failure is *silent* here
     * and *reported* there, because `2+` is a thought in progress and `2+` followed by `=` is a
     * mistake the user made.
     */
    private fun recompute(state: CalculatorUiState, display: DisplayPolicy): CalculatorUiState =
        when (val value = evaluate(state)) {
            is Evaluation.Failed -> state.copy(preview = null, error = null)
            is Evaluation.Ok -> state.copy(
                preview = displayString(value.value, display),
                error = null,
            )
        }

    /**
     * The empty line, keeping the two settings that are not about the calculation itself.
     *
     * **Two and not three, and the third left in Task 6.** `mode` is the tool and `angleMode` is the
     * unit, and a clear keeps both because every calculator does. **The `2nd` latch used to be the third
     * and it no longer is** — there is nothing in this class to keep, and a state field that survives a
     * clear for a control that is not on screen is the ghost-field argument one level up. **A user who
     * latched `2nd`, pressed `AC` and opened the panel again gets the primary row**, which is what closing
     * and reopening the panel gives them too.
     */
    private fun cleared(state: CalculatorUiState): CalculatorUiState = CalculatorUiState(
        mode = state.mode,
        angleMode = state.angleMode,
    )

    /** What one call to the engine produced: a value, or the engine's own reason there is none. */
    private sealed interface Evaluation {
        /**
         * The whole [Value] and not just its scalar case — **Phase 3, batch 5 kept this file's own
         * prediction**: the cast that "a future [Value] cannot be a wrong cast" guarded has become
         * the arm that hands complex and matrix values onward, and the constant it held is gone
         * with the branch that read it.
         */
        data class Ok(val value: Value) : Evaluation
        data class Failed(val error: ExpressionError) : Evaluation
    }

    /**
     * The one call to the engine, and the one place the context is written.
     *
     * **An empty expression is not short-circuited, because the engine already answers that question
     * with the same answer.** `Parser` refuses `""` with `Syntax(0, "a value")` — the missing value,
     * reported at position 0 — which is exactly what the guard an earlier version of this function
     * carried would have returned by hand. **It was measured rather than argued:** deleting it turned
     * nothing red anywhere in `CalculatorCoreTest` or `CalculatorCommitTest`, because a blank line and
     * a failed parse both leave `preview` and `error` null in [recompute] and leave `error` set in
     * [commit]. A branch no test can tell from its absence is a second answer to a question the engine
     * answers once, so it is gone rather than kept as decoration. That also makes [EMPTY] honest about
     * what it is: the value of the unreachable fallback below, and nothing else.
     *
     * **One arm here was defensive and unreachable, and Phase 3 took it away — the retirement its
     * own comment asked for.** The cast `value as? Scalar` existed so that "a future `Matrix` or
     * `Complex`" could not be a silent wrong cast, and batch 5 is the future it named:
     * [Evaluation.Ok] carries the whole [Value] now, `commit` and `recompute` format it through
     * [displayString]'s value form, and there is no cast left to be wrong.
     *
     * 2. `errorOrNull() ?: EMPTY` — a failed `Result` from this engine carries an `EngineException`,
     *    which is `internal` to `:core:engine` and so can only be read back through the published
     *    [errorOrNull] extension; its own KDoc says so. The fallback is here because a *null* error
     *    would leave [CalculatorUiState.error] as null — indistinguishable from "not an error", which
     *    is the one reading `=` must never produce.
     *
     * **The plan's version of this function read the failure as `throwable as? ExpressionError`, which
     * is always null** — the throwable is the engine's `internal` `EngineException`, which
     * `:app` cannot name — so every failure it reported would have been the fallback and the user
     * would have seen "expected a value" for a division by zero. [errorOrNull] is the engine's own
     * published way to read one back and is the only one that can work from this module.
     *
     * ## The one `Error` this catches, and why it is the only one
     *
     * **[EXPRESSION_TOO_DEEP] is not a workaround for a bad parser; it is the difference between a
     * message and a process death, and the input that triggers it is legal.** The engine's parser and
     * evaluator are both recursive descent — `parsePrimary` recurses into `parseExpr` for every `(`,
     * and the evaluator walks the tree it built — and `Parser.parseSafely` catches only
     * `EngineException`. So a deep enough *well-formed* expression recurses past the thread's stack and
     * a `StackOverflowError` leaves `parseSafely`, leaves the engine, leaves this function and unwinds
     * the app. **A calculator's job is to report bad input rather than die, and this input is not even
     * bad** — it is a bracketed `1`.
     *
     * **Measured on this JVM's stack: 1,025 nested bracket pairs overflow.** That is not absurd
     * input either — it is about 2,050 characters, which is a paste rather than a keystroke, and
     * design §7.2's direct-edit field is a real `TextField`, so a paste is a supported way to get
     * input into this calculator. The test pins 20,000 nested pairs, roughly twenty times the measured
     * boundary, so it cannot pass by accident on a machine with a deeper stack.
     *
     * **Catching an `Error` is otherwise wrong, and this is the whole argument for why this one is
     * not.** `java.lang.Error` is for conditions a program is *not expected to recover from* —
     * `OutOfMemoryError`, `NoClassDefFoundError`, a linkage error from a bad build. Catching `Error`
     * wholesale would turn every one of those into a coral "nesting too deep" on the result line: an
     * out-of-memory crash would be reported to the user as their own typing, which is a false
     * statement about their input and the worst thing this file could do. **The catch is named, not
     * widened, and this comment is the reason** — if a second `Error` ever needs handling it has to
     * argue for itself here rather than arriving through a broadened `catch`.
     *
     * **Why this one is safe to recover from, which is what makes the narrowness a decision rather
     * than a convenience.** A stack overflow is the one `Error` whose cause is a *function of the
     * input*: the same expression overflows on every run and on every device, and unwinding has
     * already restored the stack before the handler runs, so the thread is healthy afterwards. It is
     * not a machine being unlucky. **What it does not do is make the input small** — which is the
     * second reason it is a message and not a fix.
     *
     * **The real fix is a bound in the engine, and it belongs to a future engine plan.** The right
     * shape is `Parser` refusing a nesting depth before it recurses, so the limit is the engine's to
     * publish and every caller gets it — and `Parser` is the only place that knows a bracket was ever
     * opened. **`:core:engine` is out of scope for Part A**, so this catch is the second half of that
     * fix rather than the first: it converts a crash into an error and it does not pretend the bound
     * exists. **It is also why the catch is around the single `engine.evaluate` call and nowhere
     * else** — it wraps the one statement that can run someone else's recursion, and not this class's
     * own arithmetic, which has no recursion to overflow.
     */
    private fun evaluate(state: CalculatorUiState): Evaluation {
        // The permitted side effect, in the one place that can see both halves. See the class KDoc.
        engine.context.angleMode = state.angleMode
        val outcome = try {
            engine.evaluate(state.displayExpression())
        } catch (tooDeep: StackOverflowError) {
            // **The one `Error` this class catches, named rather than widened, and around the one call
            // that can produce it.** `engine.evaluate` is the only statement on this path that runs
            // `:core:engine`'s recursive descent; the context write above is an assignment and this
            // class's own arithmetic is a `when`. Catching `Error` here instead would report an
            // `OutOfMemoryError` to the user as their own typing — see the KDoc on this function for
            // the whole argument and for where the real bound belongs.
            return Evaluation.Failed(EXPRESSION_TOO_DEEP)
        }
        return outcome.fold(
            onSuccess = { value -> Evaluation.Ok(value) },
            onFailure = { Evaluation.Failed(outcome.errorOrNull() ?: EMPTY) },
        )
    }

    private companion object {
        /** Unreachable; see [evaluate]. Guards against a null error reading as "no error at all". */
        val EMPTY = ExpressionError.Syntax(0, "a value")
    }
}
