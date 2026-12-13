package com.aion.calculator.ui

import com.aion.calculator.core.CalculatorUiState

/**
 * The one string the display's result line shows, and the whole of the `result` line's precedence.
 *
 * **[Its own file rather than a paragraph, and the reason is the 500-line cap]:** `CalculatorScreen` was
 * at 477 with the Settings screen's wiring about to land in it, and this argument is most of what was
 * in those 477. **The split is by responsibility, which is the reason the cap moved from 300 to 500 in
 * the first place** — what the line *says* is not how the screen is wired, and a reader arriving at the
 * screen to answer "which control calls what" does not need this. **The function and its package are
 * unchanged and `ResultLineTest` needed no edit**, which is the test that the move was a move.
 *
 * **[CalculatorUiState.error]'s message, then [CalculatorUiState.result], then
 * [CalculatorUiState.preview], and each step is above the one below it for a different reason.**
 *
 * 1. **The error's message first, and it is the arm that did not exist.** The middle case is a
 *    *failed* commit, and it nulls both `result` and `preview` — deliberately, so a confident number
 *    never sits beside a red error. **Which left the display's result line with nothing to draw:**
 *    `""`, so the coral tint landed on a `Text` with no text and the shake moved an empty full-width
 *    box. `ExpressionError` already carries a message written for a user ("that string ships in the
 *    UI"), the engine already produces it, and nothing shipped it. **This is a rendering of a string
 *    that exists rather than a new one.**
 * 2. **[CalculatorUiState.result] second, and the message is above it because a tinted line must not
 *    vouch for a number.** This is the only pair of arms that can both be non-null:
 *    `CalculatorCore.commit`'s refusal arm — a result too wide for a line — touches nothing else, so
 *    a committed answer and an error can be on screen together. **Whenever both are set, `result`
 *    answers a *different* expression than the one on the line**, and that is not incidental.
 *    [CalculatorUiState.result] has two writers — `commit`'s success arm and
 *    `CalculatorViewModel.restored` — and the second leaves `error` null by design, so it cannot
 *    reach here. From `commit` the invariant is that a successful expression re-committed would
 *    succeed again and clear the error, so the only route to both non-null is a refusal about input
 *    typed since the last answer. **`2+3=`, then typing `5^5000`, then `=` is the smallest one:
 *    `result = 5` beside `error = RESULT_TOO_WIDE`.** **The committed
 *    answer was first, on the argument that a message would take away the number they were still
 *    reading — and that number is the `5` from an expression the user has already replaced with
 *    `5^5000`.** It is not what they were reading; it is what was left behind, and drawing it in coral
 *    is the same defect one layer down that this file's second arm was added to fix: a
 *    confident-looking number beside a refusal reads as an answer to the *current* expression. **The
 *    tint is a claim about what the expression on screen produced, and the only strings that may sit
 *    under it are ones that are certainly true about it.** `ResultLineTest` pins this with the state
 *    it protects; the arms' order is the same precedence `CalculatorCore` `commit` refuses to blur
 *    for the *state*, and this is the half that says which of the two the display draws, which was
 *    unpinned.
 * 3. **[CalculatorUiState.preview] last, and it is there for the user who is mid-thought rather than
 *    for the failure case.** While typing, `error` is null by design — §5.3's rule, and the reason a
 *    half-typed `2+` does not flash red — so this is the branch every ordinary keystroke takes, and
 *    it is the *live* value because the user is still deciding what they meant.
 *
 * **The treatment stays on the result rather than moving to the expression line, and the reason is
 * what the two strings are for.** §7.3 and phase-1 §4.9 put the tint and the shake on the result;
 * phase-1 §3.4.4 wants a message on the expression line, which this does not provide — **and should
 * not**, because the expression is the one string the user has to read in order to *fix* the input,
 * and `CalculatorCore`'s derived closing brackets mean the model behind it is not what the engine was
 * handed. Tinting that line would make the user's own text the thing that turned red. The message
 * lands beside it instead, in the slot §4.9 already gave the treatment.
 *
 * **A repeated `=` on the same bad expression does not shake again, and that is a decision rather than
 * an accident.** `ExpressionError` is a sealed interface of `data class`es and `data object`s, so
 * committing the same bad line twice produces an *equal* state; `CalculatorViewModel` publishes
 * through a `MutableStateFlow`, which conflates equal values, so the second press emits nothing, the
 * screen does not recompose, and `errorShakeOffset` never re-runs. **The other choice was a counter,
 * and it was rejected:** a per-press nonce in [CalculatorUiState] is precisely the ghost field that
 * state's own KDoc rules out, and it would make two genuinely identical states unequal — which is the
 * property that makes the flow's conflation correct. **Every *distinct* error does shake**, because
 * any keystroke clears `error` and the next `=` sets a different one. `ResultLineTest` pins the
 * equality so this stays a decision.
 *
 * **What this does not do is invent a number.** No formatting happens here and none may be added: the
 * state's two strings are already the display's own form, because `commit` formats once and puts that
 * one string in both `result` and `CommittedResult.result`. A third `NumberFormatter` call at this
 * call site is what the plan's removed version did, and `it.value` on a `String` did not even compile.
 *
 * ## What no test in this project holds, and what each mutation would cost
 *
 * **`ResultLineTest` pins this function's *output* for six states, and that is not the same as pinning
 * what the screen does with it. Both mutations below leave every test in the project green, and the
 * second one is a silent wrong answer.**
 *
 * - **Swapping [CalculatorUiState.result] and [CalculatorUiState.preview] in the order below.** After
 *   `2+3=`, `result` is `"5"` and `preview` is null; type `4+` and the live preview becomes `"4"`.
 *   Today's order draws **`5`** — the answer to the calculation the user finished. The swap draws
 *   **`4`** — the half-finished sum currently on the line. **Every assertion still passes, because the
 *   states are the states: only the order between two arms changed.** `ResultLineTest` cannot see it,
 *   because it asserts `resultLineFor(...)` and not "what the screen drew".
 * - **Giving [com.aion.calculator.core.displayExpression] to the editor above, in place of
 *   [CalculatorUiState.expression].** The engine is handed `displayExpression()` — the user's text
 *   with the derived ghost closing brackets inserted — and the editor is handed `state.expression`
 *   because an editor must show what the user typed. Swap the two and the editor **appends a `)` to
 *   its own text and writes it back** through `ReplaceExpression`, so the user's line grows a bracket
 *   per keystroke and stops parsing. **Silent, wrong, and invisible to every JVM test**, because
 *   none of them composes.
 *
 * **Neither is closed here, and the reason is that closing them needs Compose UI testing in `:app`,
 *  which this project has ruled out twice** — the same category as the androidTest row the spec's §8.1
 *  records as open. **This KDoc is the record rather than a source grep dressed up as coverage**: a
 *  grep proves the source is the source, and the first mutation would pass it happily.
 *
 * **So this is recorded where a reader of the screen meets it, and it is the first item of Part A's
 * Task 12** — the first task that can afford Compose UI testing, because it is the first one whose
 * premise is "the screen works and now it is proved". A green `resultLineFor` is not that proof and
 * must not be read as it.
 */
internal fun resultLineFor(state: CalculatorUiState): String =
    state.error?.message ?: state.result ?: state.preview.orEmpty()
