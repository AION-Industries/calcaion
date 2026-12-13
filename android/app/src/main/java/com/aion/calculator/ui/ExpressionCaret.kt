package com.aion.calculator.ui

/**
 * The caret's x on the expression line, and the empty-expression case that used to crash it.
 *
 * ## Its own file rather than two lines in `ExpressionEditor`, and the reason is testability
 *
 * **The arithmetic was inside the composable and the composable cannot be reached from a JVM test.**
 * `:app` has no `ui-test` and has ruled it out twice, and no Robolectric, so anything that needs a
 * composition is unreachable from this module's suite — **which is how a `getBoundingBox` at an
 * out-of-range offset survived a green run.** Lifting the arithmetic into a function that takes the
 * measurement as a parameter makes the guard itself testable, on the same terms as
 * `AionAutoShrink.resultStepIndex`, which is the precedent and not a coincidence: that one takes a
 * `measure` lambda for the same reason, and its KDoc says the walk is the logic and the measurement is
 * not.
 *
 * ## The crash, and why a `try`/`catch` would have been the wrong fix
 *
 * **`ExpressionEditor` called `TextLayoutResult.getBoundingBox(cursor.coerceIn(0, text.length))` and
 * Compose's `require` rejected the offset.** `MultiParagraph.getBoundingBox` validates with
 * `requireIndexInRange`, which is `require(offset in annotatedString.text.indices)` — **end-exclusive.**
 * **So the offsets that throw are `text.length` and everything an empty line offers, and this file's
 * caller hit one of them on the first tap of every fresh launch: the line is empty when the app opens.**
 *
 * **A `try`/`catch` would have stopped the exception and left the question unanswered.** An empty
 * expression is not an exceptional state, it is the state the app is in before the user has typed
 * anything, and code that asks an empty line where its caret goes has to have an answer for that.
 *
 * **So the answer is stated here rather than implied.** An empty line's offset within its text is
 * **zero**, and zero is not a measurement — it is the arithmetic answer when there is nothing to
 * measure, and [measureCursorRightPx] is therefore **not called at all**. That is the whole guard: one
 * condition on the length of the text, ahead of the call rather than around it.
 *
 * ## The wider trigger the empty line was hiding, read out of Compose's source rather than assumed
 *
 * **`getBoundingBox` is the wrong API for a caret even when it does not throw, and that is a second
 * fact from the same two lines of `MultiParagraph.kt`.** Read from the `ui-text-android-1.7.0` sources
 * jar, not remembered:
 *
 * - **`getBoundingBox(offset)` at `MultiParagraph.kt:566` calls `requireIndexInRange`, and
 *   `requireIndexInRange` at `MultiParagraph.kt:906` is `require(offset in text.indices)` — valid
 *   offsets are `0 until length`.** Its own KDoc says it returns "a bounding box for the character" —
 *   **a character's box, which is why the end of the text has none: there is no character there.**
 * - **`getCursorRect(offset)` at `MultiParagraph.kt:748` calls `requireIndexInRangeInclusiveEnd`, which
 *   is `require(offset in 0..text.length)`,** and its body explicitly branches on
 *   `offset == annotatedString.length`. `TextLayoutResult.getCursorRect`'s parameter is documented as
 *   "An character offset of the cursor".
 *
 * **So `text.length` was invalid for the old call on a non-empty line too, not only on an empty one.**
 * That is the resting position of every line whose caret is at its end — the state after each keystroke
 * at the end of the line, which is most keystrokes — **and it means the defect is broader than "the
 * empty line".** A guard written only for `text.isEmpty()` would have left the common case throwing.
 *
 * ## Why the empty case is still guarded rather than handed to `getCursorRect`
 *
 * **`getCursorRect(0)` on an empty paragraph passes the range check — `0 in 0..0` — and that is the
 * only reason this function could delegate it, so the guard is a judgement and not a necessity.** It is
 * kept because the arithmetic answer for an empty line is zero and needs nothing measured, because a
 * caret's resting column is a decision this file should state rather than inherit from a platform's
 * behaviour at one offset, and because `ExpressionCaretTest` can then hold the claim outright instead of
 * asserting that a platform call did not throw. **The empty line is the one state a user sees on every
 * launch, and it should not depend on how a native paragraph lays out zero characters.**
 *
 * ## Why that gives the right picture and not merely a non-crashing one
 *
 * **The line is end-aligned, so an empty line's own right edge is the panel's right edge, and an empty
 * line has zero width** — which means "at the end of the text" and "at the start of the text" are the
 * same column. An empty expression is an expression whose width is zero, so its caret belongs in exactly
 * the column a caret at the end of a full line occupies, and `ExpressionCaretTest` asserts the two are
 * the same number rather than each being plausible on its own. **Had the empty case been given a
 * different x, the first thing a user would see on tapping a fresh line would be a caret that jumped.**
 *
 * ## The clamp is arithmetic rather than policy, and both ends of it are here
 *
 * **`boxWidthPx - textWidthPx + offsetInTextPx` can leave the box at either end**, because a line wider
 * than its panel makes it negative and a caret whose offset runs past the panel's edge makes it larger
 * than the box. **A negative `Modifier.offset` would draw the caret outside the panel rather than
 * clamping it**, so the result is held to `0..boxWidthPx - caretWidthPx`: the caret is a 2dp box drawn
 * *in* the panel, not a point permitted to sit beyond its edge. **The bound is `coerceAtLeast(0f)`
 * because `boxWidthPx` is `0f` on the first frame**, before `onSizeChanged` has ever run, and
 * `0 - 2` would make an empty range and throw on `coerceIn` instead.
 *
 * ## The cursor is clamped here as well as in the core, and the duplicate is the point
 *
 * **`CalculatorCore` already clamps a `SetCursor`.** This clamps again because this function's contract
 * is about what reaches the layout result, and **an index past the end of a line is exactly as fatal
 * here as one inside an empty line** — the platform's own range check decides that, not this project.
 * `clampCursor` in `:core` keeps the *model* consistent and this keeps the *question* answerable, and
 * neither could be deleted by finding the other.
 *
 * ## What no test here establishes
 *
 * **That the composable passes `layout::getCursorRect`.** This module has no Compose UI testing, so the
 * wiring is a source claim and it is recorded in `ExpressionEditor`'s KDoc rather than dressed up as
 * coverage. **What `ExpressionCaretTest` does establish** is that an empty line is never measured, that
 * every index this function does measure is inside the range the platform documents for the call it
 * makes, and that the arithmetic gives the resting position — including that the measurement lambda,
 * when handed one, throws rather than returning a value that would let a wrong index pass unnoticed.
 */
internal fun expressionCaretX(
    boxWidthPx: Float,
    textWidthPx: Float,
    caretWidthPx: Float,
    cursor: Int,
    textLength: Int,
    measureCursorRightPx: (Int) -> Float,
): Float {
    // **The guard, and it is ahead of the call rather than around it.** An empty text has no offset to
    // place a caret in, so there is nothing to ask and the answer is the arithmetic one.
    val offsetInTextPx =
        if (textLength == 0) 0f else measureCursorRightPx(cursor.coerceIn(0, textLength))
    return (boxWidthPx - textWidthPx + offsetInTextPx)
        .coerceIn(0f, (boxWidthPx - caretWidthPx).coerceAtLeast(0f))
}
