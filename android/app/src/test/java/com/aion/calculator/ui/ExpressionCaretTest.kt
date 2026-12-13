package com.aion.calculator.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The caret's x, and above all that an empty expression is never asked about at all.
 *
 * ## The crash this exists for, and the wider one behind it
 *
 * **`ExpressionEditor` called `TextLayoutResult.getBoundingBox(cursor.coerceIn(0, text.length))` and
 * Compose's `require` rejected the offset.** Read from the `ui-text-android-1.7.0` sources jar rather
 * than remembered: `MultiParagraph.getBoundingBox` (line 566) validates with `requireIndexInRange`
 * (line 906), which is `require(offset in text.indices)` — **end-exclusive, so the valid offsets are
 * `0 until length`.** The caller passed `cursor.coerceIn(0, text.length)`, and on a fresh launch
 * `text.length` is `0` and the line is empty, **so the first tap on the display line died.**
 *
 * **And the empty line was the smaller half of it.** `cursor == text.length` is the resting position of
 * any line the user has typed to the end of, so the same call also threw for the common non-empty case.
 * **That is why the composable now asks `getCursorRect`, whose check is `offset in 0..length` and whose
 * body branches on `offset == length` explicitly** — and why the test named
 * `a caret at the end of a line is measured at the text length itself` exists as its own case.
 *
 * ## Why this is not a `try`/`catch`, which is the shape this test refuses to accept
 *
 * **An empty expression is a normal state, not an exceptional one.** The line is empty when the app
 * opens, it is empty after the user clears it, and it is empty between deleting the last digit and typing
 * the next. **Code that asks a question of an empty line must have an answer for the empty line** — a
 * catch would leave the question unanswered and only stop the exception, and the next empty line would
 * land in a different branch with no stated answer. So the guard is at the source, and what it says is
 * the subject of the first test below.
 *
 * ## What an empty line's caret should do, stated
 *
 * **It should sit flush against the panel's right edge, which is where the caret already sits on any
 * line whose caret is at its end.** The line is end-aligned, so an empty line's own right edge *is* the
 * panel's right edge, and an empty line has zero width, so "at the end of the text" and "at the start of
 * the text" are the same column. **The offset within the text is therefore zero — and zero is not a
 * value that has to be measured, it is the arithmetic answer when there is nothing to measure.** The
 * first two tests below assert that the measurement is never requested and that the resulting x equals
 * the non-empty line's resting position, which is the strongest form of the claim available: the empty
 * case is not merely non-crashing, it is indistinguishable from a caret at the end of a full line.
 *
 * ## Why the measurement is a parameter
 *
 * **For the reason `AionAutoShrink.resultStepIndex` gives, and it is load-bearing here rather than
 * merely tidy.** `TextLayoutResult.getCursorRect` needs a composition and a laid-out paragraph, and this
 * module has neither in a JVM test — `:app` has no `ui-test` and no Robolectric. **So the measurement is
 * a lambda and the arithmetic is the unit under test**, which means the guard itself is testable: these
 * tests hand in a lambda that records the offset it was asked for, or throws, and the claim "an empty
 * line is never measured" is a claim about an observed interaction rather than about the shape of a
 * branch. **The wiring — that the composable passes `layout::getCursorRect` — is not established here,
 * and `ExpressionEditor`'s KDoc is where that is recorded.**
 */
class ExpressionCaretTest {

    /**
     * **The crash: an empty line asks for nothing, and its caret sits where a full line's resting caret
     * sits.**
     *
     * **The lambda throws, so a call is a failure that names the offset** rather than an assertion that
     * could be satisfied by a measurement which happened to be harmless. The offset is in the message
     * because "it was called" alone would not say what the offending call asked for.
     */
    @Test
    fun `an empty expression is never measured, and its caret is the resting position`() {
        val x = expressionCaretX(
            boxWidthPx = 320f,
            textWidthPx = 0f,
            caretWidthPx = 2f,
            cursor = 0,
            textLength = 0,
            measureCursorRightPx = { offset ->
                throw AssertionError(
                    "the caret offset was measured at $offset on an empty expression, and the platform " +
                        "has no character there to measure - this is the crash, which is also why the " +
                        "empty line is answered arithmetically rather than delegated",
                )
            },
        )
        assertEquals(
            "an empty end-aligned line has zero width, so its caret belongs flush against the panel's " +
                "right edge - the same column a caret at the end of a full line occupies",
            318f,
            x,
            0f,
        )
    }

    /**
     * **The same, on a box too narrow to hold the caret — and still with nothing measured.**
     *
     * **`boxWidthPx` is `0f` here, which is the real shape of the first frame:** `onSizeChanged` has not
     * run. The clamp is `boxWidthPx - caretWidthPx` guarded by `coerceAtLeast(0f)`, so the bound is
     * `0f` and the answer is `0f`. **This is the degenerate case the guard most easily loses**, because
     * an implementation that special-cased the empty line with an early `return 0f` would pass the first
     * test and this one, and an implementation that measured first and guarded afterwards would pass both
     * and still crash.
     */
    @Test
    fun `an empty expression on an unmeasured box is zero and is still never measured`() {
        val x = expressionCaretX(
            boxWidthPx = 0f,
            textWidthPx = 0f,
            caretWidthPx = 2f,
            cursor = 0,
            textLength = 0,
            measureCursorRightPx = { offset -> throw AssertionError("measured an empty line at $offset") },
        )
        assertEquals(
            "before onSizeChanged has ever run the box is zero wide, so there is nowhere for the caret " +
                "to sit and the only honest x is the origin - and the bound must not go negative",
            0f,
            x,
            0f,
        )
    }

    /**
     * **The comparison that gives the empty case its meaning: it equals a full line's resting caret.**
     *
     * **Same box, same caret width, a line four characters wide and the caret at its end — and the two x
     * values are identical.** This is the assertion that says the empty line is *correct* rather than
     * merely safe: an empty expression is an expression whose text is zero wide, so its caret belongs in
     * the same column, and a reader who sees this test can tell whether a change to the empty case broke
     * the picture or only the arithmetic.
     */
    @Test
    fun `an empty expression and a caret at the end of a full line land in the same column`() {
        val empty = expressionCaretX(
            boxWidthPx = 320f,
            textWidthPx = 0f,
            caretWidthPx = 2f,
            cursor = 0,
            textLength = 0,
            measureCursorRightPx = { offset -> throw AssertionError("measured an empty line at $offset") },
        )
        val measuredAt = ArrayList<Int>()
        val resting = expressionCaretX(
            boxWidthPx = 320f,
            textWidthPx = 90f,
            caretWidthPx = 2f,
            cursor = 4,
            textLength = 4,
            measureCursorRightPx = { offset -> measuredAt += offset; 90f },
        )
        assertEquals(
            "the caret at the end of a four-character line is measured at offset 4, because that is the " +
                "offset the caret sits at",
            listOf(4),
            measuredAt,
        )
        assertEquals(
            "both carets belong in the same column on an end-aligned line, and they are the same column " +
                "because the empty line's width is zero - so an empty expression must land where a full " +
                "expression's resting caret lands",
            resting,
            empty,
            0f,
        )
    }

    /**
     * **The end-of-text offset is measured, and it is the offset the old call could not carry.**
     *
     * **`cursor == textLength` is the resting position of any line the user has typed to the end of.**
     * `MultiParagraph.getBoundingBox` validated with `require(offset in text.indices)`, whose range is
     * `0 until length`, so **that offset threw on every non-empty line as well as on every empty one** —
     * a wider defect than "the empty line", and the reason `expressionCaretX`'s KDoc quotes both
     * `requireIndexInRange` and `requireIndexInRangeInclusiveEnd`. `getCursorRect` takes `0..length` and
     * branches on `offset == length` explicitly.
     *
     * **So this pins the offset the platform accepts as inclusive: `textLength` itself.** It is a case of
     * its own rather than folded into the clamp test below because a test asserting only "the offset is
     * clamped" would have passed against a `0 until length` range too — **and that range is the bug.**
     */
    @Test
    fun `a caret at the end of a line is measured at the text length itself`() {
        val measuredAt = ArrayList<Int>()
        expressionCaretX(
            boxWidthPx = 320f,
            textWidthPx = 90f,
            caretWidthPx = 2f,
            cursor = 4,
            textLength = 4,
            measureCursorRightPx = { offset -> measuredAt += offset; 90f },
        )
        assertEquals(
            "the caret at the end of a four-character line sits at offset 4, and getCursorRect's range " +
                "is 0..4 inclusive - getBoundingBox's was 0 until 4, which is the crash",
            listOf(4),
            measuredAt,
        )
    }

    /**
     * **A caret in the middle of a line is measured at the cursor, and the arithmetic is from the end.**
     *
     * **The offset is the cursor rect's right edge at the cursor, and the x is
     * `box - textWidth + offset`,** which is what puts an end-aligned line's caret in the column under
     * the finger that set it. **The recorded offset is the assertion that matters here:** a caret moved by
     * `SetCursor` must be measured at the cursor and not at `coerceAtMost(textLength)`, and those are the
     * same number only when the cursor is already at the end — which is precisely the position that
     * makes a wrong clamp invisible.
     */
    @Test
    fun `a caret inside a line is measured at the cursor`() {
        val measuredAt = ArrayList<Int>()
        val x = expressionCaretX(
            boxWidthPx = 320f,
            textWidthPx = 90f,
            caretWidthPx = 2f,
            cursor = 2,
            textLength = 4,
            measureCursorRightPx = { offset -> measuredAt += offset; 50f },
        )
        assertEquals("the offset is measured at the cursor and nowhere else", listOf(2), measuredAt)
        assertEquals(
            "from the end of the text, because the line is end-aligned: 320 - 90 + 50",
            280f,
            x,
            0f,
        )
    }

    /**
     * **A cursor outside the text is clamped into it before anything is measured.**
     *
     * **`CalculatorCore` already clamps a `SetCursor`, and `expressionCaretX` clamps again.** The
     * duplicate is not redundant, because this function's contract is about what reaches the layout
     * result: **an offset past the end of a line is exactly as fatal as one inside an empty line**, and
     * the platform's own range check decides that rather than this project. **Below the start clamps to
     * `0` and above the end clamps to the length**, so the two directions are asserted separately rather
     * than as one "it was clamped" claim.
     */
    @Test
    fun `a cursor outside the text is clamped into it before it is measured`() {
        for ((cursor, clamped) in listOf(-4 to 0, 99 to 4)) {
            val measuredAt = ArrayList<Int>()
            expressionCaretX(
                boxWidthPx = 320f,
                textWidthPx = 90f,
                caretWidthPx = 2f,
                cursor = cursor,
                textLength = 4,
                measureCursorRightPx = { offset ->
                    measuredAt += offset
                    assertTrue(
                        "offset $offset is outside the 0..4 that MultiParagraph.getCursorRect accepts, " +
                            "and its require would throw on it",
                        offset in 0..4,
                    )
                    90f
                },
            )
            assertEquals(
                "cursor $cursor must reach getCursorRect as an offset in 0..4, and as $clamped - the " +
                    "nearest end - rather than as itself",
                listOf(clamped),
                measuredAt,
            )
        }
    }

    /**
     * **The clamp is arithmetic and it holds at both ends.**
     *
     * **A line wider than its panel is the case `ExpressionEditor`'s KDoc already names**, and the
     * expression `box - textWidth + offset` goes negative there. **A negative `offset` on a
     * `Modifier.offset` moves the caret left of the box rather than clamping it**, so the caret would
     * render outside the panel on a long expression instead of at its edge. Both are asserted here: a
     * caret whose arithmetic goes negative comes out at the origin, and one whose offset runs past the
     * panel's right edge is held to `box - caretWidth`.
     */
    @Test
    fun `the caret is held inside the box at both ends`() {
        val negative = expressionCaretX(
            boxWidthPx = 320f,
            textWidthPx = 400f,
            caretWidthPx = 2f,
            cursor = 0,
            textLength = 20,
            measureCursorRightPx = { 0f },
        )
        assertEquals(
            "a line wider than the panel makes box - textWidth + offset negative, and a negative offset " +
                "would draw the caret outside the panel rather than at its edge",
            0f,
            negative,
            0f,
        )
        val past = expressionCaretX(
            boxWidthPx = 320f,
            textWidthPx = 90f,
            caretWidthPx = 2f,
            cursor = 0,
            textLength = 4,
            measureCursorRightPx = { 900f },
        )
        assertEquals(
            "and an offset past the panel's right edge is held to box - caretWidth, because the caret is " +
                "a 2dp box drawn in the panel and not a point that may sit beyond it",
            318f,
            past,
            0f,
        )
    }
}
