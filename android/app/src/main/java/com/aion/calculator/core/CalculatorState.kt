package com.aion.calculator.core

import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.ExpressionError

/**
 * The whole of what the calculator knows, and exactly the seven fields the plan allows.
 *
 * **All seven are phase-1 §3.8's, and the eighth that was here until one-keypad Task 6 is not coming
 * back.** That eighth was `secondActive`, the latch on the `2nd` key's shifted row, and this file argued
 * for it at length: Task 5 built `2nd` as a real [CalculatorKey] with [CalculatorKeyKind.TOGGLE_SECOND],
 * [cogBlock] took `secondActive` to swap row [SHIFTED_ROW_INDEX], and a field that could not be written
 * would have meant pressing `2nd` changed nothing. **All three halves of that argument were true and all
 * three stopped being the question**, because `2nd` is now inside `KeyGridPopup` and the panel owns the
 * latch: it is a `remember` in that composable, it is false again when the panel closes, and no screen,
 * state or saved bundle can see it. **What follows is the reasoning for the seven, and the four things
 * this class still rules out — with the fifth, which used to be on this list, argued where it now lives.**
 *
 * **The fifth exclusion: no field for a latch that belongs to a surface, and that is the one Task 6 had
 * to add.** The four below are all about fields that would duplicate something derivable or that nothing
 * could restore. **`secondActive` duplicated nothing — it was independent user state — and it still was
 * not a field here once the panel existed**, because the thing that made it state was never the value:
 * it was that the value had to outlive the surface that reads it. **It does not have to.** A user who
 * latches `2nd`, rotates and comes back to a panel that is still open with the primary row showing has
 * lost a latch, not a line, not an answer and not a preference — **and the panel's own KDoc records that
 * as the accepted consequence rather than a defect to engineer around.** Saving it would mean putting a
 * screen's private state in `SavedStateHandle` for the sake of a panel that is not on screen when the
 * user is not looking at it, which is the ghost-field argument one level up. **The screen knows which
 * panel is open; this class does not, and a field here could not have made it.**
 *
 * **And [mode] is the exception this class argues about.** It duplicates nothing and is derivable from
 * nothing, and it has no writer since Task 3 — see its own KDoc, which is where that is argued rather
 * than here. **So the seven are six plus one that is not a ghost and one that has no writer**, which is
 * the honest count rather than a tidy one.
 *
 * **It does not contradict "no field was added" in the Part A design §4.1.** That argument is against a
 * field which duplicates something derivable — a ghost count, an "is being edited" flag — and none of
 * the six does.
 *
 * **No field for a ghost.** Design §5.1's invariant is that [expression] holds only characters the
 * user typed and the closing brackets are derived by [unclosedOpenParens], so a count here would be a
 * second source of truth that could disagree with the string it describes.
 *
 * **No field for "is being edited", and the screen's answer to the same question is the reason.**
 * Whether the direct-edit field has focus is a property of the screen rather than of the calculation,
 * and nothing here can restore it — so it is a `rememberSaveable` local in `CalculatorScreen` beside
 * `themeMode`, in the same `Bundle` as this class's own saved fields. **This paragraph used to argue
 * the opposite: that persisting it would bring the keyboard back after a rotation the user wanted a
 * still screen for. That was the wrong way round, and the screen is what settled it** — a rotation is
 * not the user asking for a still screen, it is the user asking for their own work back, and cancelling
 * an edit halfway through is a worse answer than re-opening a keyboard they had just dismissed. **The
 * argument belongs here in the negative for the reason that has always been true: there is nothing in
 * this class for such a flag to be derived from or written into.**
 *
 * **And the panel's own visibility is the same kind of thing, one task later.** `CalculatorScreen` holds
 * `functionsOpen` as a `rememberSaveable` local beside `editing`, for the same two reasons: it is a
 * property of what is on screen rather than of the calculation, and there is nothing here for it to be
 * derived from. **The difference between it and `editing` is that the panel is not reachable at all
 * without this file having a reader** — and it is not: `KeyGridPopup` asks the screen for a boolean and
 * the screen keeps it.
 *
 * **Two fields, two owners, and no overlap: [result] is owned by `commit` and [preview] is owned by
 * `recompute`.** They are not two spellings of one number — [preview] is the value of the expression
 * *as it currently stands*, so it moves with every keystroke and is null whenever the expression is
 * half-typed, while [result] is the last answer the user actually asked for and survives every
 * keystroke until another `=`. **A user who has `2+3=` on screen and then types `4+` is mid-thought,
 * and their committed `5` is still what they are looking at** — which is what iOS and Google both do,
 * and what makes [result] the same fact as [CommittedResult.result] so the display and a history row
 * cannot disagree.
 *
 * **Both are `String?`, and that is a Task 8 ruling rather than a tidiness one.** [preview] was always
 * the display's own form; [result] was the engine's [com.aion.calculator.core.engine.Value.Scalar] and
 * became a string because it has to survive a rotation, which a `Scalar` cannot do — `SavedStateHandle`
 * accepts only the handful of types a `Bundle` can hold, and a `Scalar` is not one of them. **What keeps
 * the two apart is owner and provenance, never the type**: `commit` versus `recompute`, committed versus
 * live. The type was never what made them different, and pretending otherwise is what let a plan write
 * "derived, so never saved" about a field that was not derived.
 *
 * **"Owned by `commit`" means `commit` is the only writer, not that `commit` is the only clearer.**
 * A *failed* commit nulls [result] as well as [preview]: every keystroke is unfinished input and keeps
 * the answer, while `=` is the user asserting an expression and being told it is wrong, and a confident
 * number beside a red error invites believing the number. The two differ on purpose, and
 * [CalculatorCore.commit] carries the argument.
 *
 * @see CalculatorCore for which action writes which of these.
 */
internal data class CalculatorUiState(
    /** Only characters the user typed, or that a direct edit supplied — never a derived bracket. */
    val expression: String = "",
    /** Invariant `0 <= cursor <= expression.length`, kept by [clampCursor] rather than by the type. */
    val cursor: Int = 0,
    /** The formatted value of [displayExpression], or null when that cannot be evaluated yet. */
    val preview: String? = null,
    /**
     * The last committed answer, **as the string the display shows**. Only `commit` writes this — and a
     * *failed* commit clears it, which is the one thing `recompute` never does. A commit *refused* for
     * being too wide for a line also leaves it, because that refusal is about the new value and says
     * nothing about the last answer, which is still true.
     *
     * **The formatted string rather than the engine's value, and the reason is that this field has to
     * survive a rotation.** It is the last thing the user *asked for*, so it is not derivable from the
     * expression — after `2+3=` then `4+` the expression reads `4+` while the committed `5` is still the
     * answer — and a field that cannot be derived has to be saved or the number the user was reading
     * vanishes on a rotation with no error and nothing to notice. **`Value.Scalar` is not a type a
     * `SavedStateHandle` accepts**, so keeping it would have meant a serializer for one number that the
     * display has already formatted. [preview] and this are therefore the same kind of value, and
     * [commit] formats once and puts that one string in both — so [CommittedResult.result] and this
     * cannot disagree, which is the guarantee [CommittedResult]'s own KDoc makes about its [result].
     */
    val result: String? = null,
    /** A failure the user asked for by pressing `=`. Null the rest of the time, by design. */
    val error: ExpressionError? = null,
    /**
     * **Which tool, and it is a field with no writer in this build — which is not what "no field was
     * added" argues against.**
     *
     * **What it was and what it is.** Until Task 3 of the one-keypad plan this named the keypad variant
     * and `CalculatorAction.SelectMode` set it. There is one keypad now, the segmented control is
     * deleted, and the value names the tool instead — §2.1's roadmap adds seven more in phases 2 to 5,
     * and a field naming the tool is the column the history table wants.
     *
     * **Why it is not the "ghost field" this class argues against.** A ghost duplicates something
     * derivable: a ghost bracket count, a focus flag. **This duplicates nothing and is derivable from
     * nothing** — the expression does not imply it, the keypad does not imply it, and there is no
     * function that would recover it. It is read here, persisted to the rotation tier, copied into every
     * [CommittedResult], stored in the history table and captioned on the history screen, so it is
     * carried end to end today with exactly one possible value.
     *
     * **So it is read-now and write-later, and that is a state this class has never been in.** The
     * honest sentence is that Phase 2's drawer selection is the writer this field is waiting for, and
     * the action that will carry it is gone rather than left orphaned — a sealed interface with an arm
     * nothing dispatches is the shape `LayoutRuleTest` calls "built and does nothing", and the test that
     * used to drive it through the selector is gone with the selector. **The cost is real and small: one
     * field that cannot move, which the round-trip tests below cannot fail on and say so.**
     */
    val mode: CalculatorMode = CalculatorMode.BASIC,
    val angleMode: AngleMode = AngleMode.DEGREES,
)

/**
 * Everything that can change the state.
 *
 * **A sealed interface rather than a bag of mutable fields**, so the reducer's `when` is exhaustive
 * and the compiler refuses to build against an action nothing handles.
 *
 * **[InsertKey] carries every kind of key rather than one action per kind**, because design §4.2's
 * reasoning holds and now has five kinds rather than four: one switch in the reducer instead of five,
 * and a sixth [CalculatorKeyKind] cannot be added without the `when` failing to compile. **The actions
 * that are *not* keys still exist separately**, because a screen has things a keypad cannot press — a
 * caret move and a direct-edit paste.
 *
 * ## The two actions that went, and the one sentence they have in common
 *
 * **`CalculatorAction.SelectMode` is not here any more.** It was `SelectMode(CalculatorMode)` — "which
 * keypad to draw", which changed no part of the expression and recomputed nothing — and its only
 * producer in `:app` was the segmented control the one-keypad plan removed in Task 2. Task 3 deleted
 * the component and the action together.
 *
 * **`CalculatorAction.ToggleSecond` went the same way in Task 6, and for the same structural reason.**
 * It was the non-key route to `CalculatorKeyKind.TOGGLE_SECOND` — an action so "a preview, a gesture or a
 * restored state" could set the latch without inventing a key — **and the field it wrote left the state
 * in the same task, because `KeyGridPopup` holds the latch now.** An action with no field to write is an
 * arm that cannot do anything, which is the arm this file's own KDoc calls "a parameter with no reader,
 * a token asserted and read by nobody, a test that cannot fail". **The key kind stays** — `2nd` is still
 * a real key and still a toggle, and `KeyBlock` reads the *spec*, not this enum, to announce it — **so
 * the thing that went is the duplicate route and not the fact.**
 *
 * **What is left of `ToggleSecond` is `2nd` itself, and where it is answered.** `KeyGridPopup` swallows
 * the shift key before it reaches this module (`KeyGridPopupContent.isShift` is the predicate, and
 * `CalculatorCore.reduceKey`'s `TOGGLE_SECOND` arm is where a press that got through anyway would be
 * refused). **Nothing dispatches a mode change or a shift latch any more**, and both of those are honest
 * consequences of deleting the controls that did rather than accidents.
 *
 * **The alternative was to keep them with a stated reason, and for `SelectMode` the reason did not
 * survive being stated.** `CalculatorMode` does survive, so an argument that "the tool will need a setter
 * in Phase 2, so keep the setter now" is available — and it is the wrong answer for this file, because a
 * sealed interface is a promise that every arm has a dispatcher. **Phase 2 re-adds it in a commit that
 * has the drawer row that dispatches it, which is the only moment at which it would be honest.** No such
 * moment exists for the shift, and none is being held open: the panel is where `2nd` lives now.
 *
 * **What is left of [CalculatorMode] is the value, and that is the part that is not throwaway:** [mode]
 * still names the tool, it is persisted, recorded in every commit and captioned in the history — so the
 * plumbing Phase 2 needs is in place and the only thing missing is the control that writes it.
 */

internal sealed interface CalculatorAction {
    /** Any of the fifty-one keys, whatever its [CalculatorKey.kind]. */
    data class InsertKey(val key: CalculatorKey) : CalculatorAction

    /**
     * A composed operand the keypad's own keys cannot spell — the matrix editor's literal today,
     * and nothing else until a phase names one.
     *
     * **A second insert action and not a `CalculatorKey` with a dynamic insert**, because a key's
     * `insert` is a constant by that type's own contract (`KeypadEntry` compares a drawn spec
     * against the constant, and `KeyInsertTest` walks the enum), and a dynamic string on an enum
     * entry would be a second source of truth about what the press does. **It is still one insert
     * path**: `CalculatorCore` hands the text to `insertTextFor`, which applies the same
     * multiply-before-operand rule `insertKeyFor` applies, so `2` then the editor's insert composes
     * `2*[[1,2],[3,4]]` by the same rule `2` then `√` composes `2*sqrt(`.
     */
    data class InsertText(val text: String) : CalculatorAction

    /** Deletes the character before the caret. A no-op at caret 0, which is not an error. */
    data object Backspace : CalculatorAction

    /** The same commit as [CalculatorKey.EQUALS], for a caller that has no key to hand. */
    data object Equals : CalculatorAction

    /** The same clear as [CalculatorKey.CLEAR]. */
    data object Clear : CalculatorAction

    /** Moves the caret. Clamped, because a display line's own hit-test can arrive out of range. */
    data class SetCursor(val position: Int) : CalculatorAction

    /**
     * Direct editing, carrying the caret with the text so the two cannot arrive out of step.
     *
     * **No production writer since the display's editor stopped being a text field, and that is
     * recorded here rather than left as a ghost.** A person asked for the display to stay tappable
     * without the phone keyboard, and in Compose a text field cannot give a caret without raising the
     * IME — so `ExpressionEditor` draws its own caret and dispatches [SetCursor] when it moves.
     * **Nothing in phase 1 types into the model as text; the keypad is the input.** The action stays,
     * the reducer arm stays and every core-level test over it still runs, because Phase 2's tools are
     * the place a text entry would come from and this is the action it would dispatch.
     *
     * **This is the second field-with-no-writer in this file, and `mode` is the first** — see the class
     * KDoc for what such a field is and why it is not a ghost. **`persist` cannot be caught dropping
     * the state a writer-less action would have changed**, which is the shape of an assertion that
     * cannot fail, and it is named here so nobody reads that as coverage.
     */
    data class ReplaceExpression(val text: String, val cursor: Int) : CalculatorAction

    /**
     * The unit, set outright rather than flipped.
     *
     * **This paragraph used to open by contrasting itself with `SelectMode`, which Task 3 deleted.**
     * The contrast was there because `SelectMode` was the one action that set a value without changing
     * it, and it is why this one "does". Nothing needs the contrast any more, and a KDoc citing a
     * deleted type is the same defect as a test naming a deleted function.
     *
     * **The distinction that did survive is the one this action is for:** it recomputes, because the
     * unit changes the *value* of the same expression. `CalculatorCore.reduce`'s KDoc carries the
     * per-arm table.
     */
    data class SetAngleMode(val mode: AngleMode) : CalculatorAction
}

/**
 * One finished calculation, shaped the way Part C's history row will need it.
 *
 * **The result is the formatted string, and it is the same string [CalculatorUiState.result] holds.**
 * `CalculatorCore.commit` formats once and puts that one string in both places, so the display and a
 * history row cannot disagree — which is the whole failure this class exists to prevent. Re-formatting
 * on read would let a history entry disagree with the display it came from, which is the kind of quiet
 * inconsistency that is only ever noticed by someone who scrolls back and cannot work out why.
 *
 * **[expression] is [CalculatorUiState.displayExpression] and not [CalculatorUiState.expression],
 * deliberately.** The row records the expression *as it was understood*, so the derived bracket a
 * half-typed `sin(0` was completed with is in the record. That is what the user was looking at when
 * they pressed `=`, and a row reading `sin(0` for a calculation of `sin(0)` would be the history
 * disagreeing with the display — the exact failure this class exists to prevent.
 */
internal data class CommittedResult(
    val expression: String,
    val result: String,
    val mode: CalculatorMode,
)

/**
 * What one reduction produced: the new state, and a commit only if this action was an `=`.
 *
 * **The commit rides out of the pure core rather than being emitted by it.** A core that pushed to a
 * `Flow` would need a coroutine scope and would stop being testable without one, so it hands the event
 * back and the ViewModel — which may have a scope — publishes it.
 *
 * **[committed] is non-null for `=` and for nothing else**, which is a claim about totality rather
 * than about one key, so `CalculatorCoreTest` walks all fifty-one keys and every non-key action to
 * check it. A commit riding along on a keystroke is a history row for a calculation the user never
 * asked for.
 */
internal data class Reduction(
    val state: CalculatorUiState,
    val committed: CommittedResult? = null,
)
