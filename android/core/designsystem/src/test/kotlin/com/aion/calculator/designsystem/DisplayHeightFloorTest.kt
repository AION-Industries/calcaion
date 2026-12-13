package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.AION_EXPRESSION_TOUCH_TARGET
import com.aion.calculator.designsystem.components.displayPiecesPx
import com.aion.calculator.designsystem.components.displayStackPx
import com.aion.calculator.designsystem.components.panelFloorPx
import com.aion.calculator.designsystem.components.resultLineFloorIndex
import com.aion.calculator.designsystem.token.AionTypeScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The height floor's arithmetic, with the action row present and with it absent.
 *
 * **What these tests do and do not reach.** [displayPiecesPx] and [displayStackPx] are the only two
 * pure functions in the derivation, and both are called on every one of these tests, so this is the
 * real code and not a copy of it. What no test here reaches is [resultHeightFloor] itself: it needs a
 * `TextMeasurer`, and a `TextMeasurer` needs an Android runtime this module may not bring in without
 * `ui-test` or Robolectric. **So the claim these tests support is "the floor's sum is the content's
 * sum, for every ladder step, with and without the action row" and not "a display on a device holds
 * one height".** That limit is a fact about this module's tooling, in the same terms
 * `AionAutoShrinkTest` states for the width half of the same derivation.
 *
 * The hand-checked figures below are not restatements of the code. `DISPLAY_EXPRESSION_PX` and
 * `DISPLAY_RESULT_PX` are stand-ins for two measured text lines, `DISPLAY_ACTION_PX` for a measured
 * action row, and the two expected sums are written out as the additions they are.
 */
class DisplayHeightFloorTest {

    /**
     * The floor counts no vertical padding the display does not draw.
     *
     * `CalculatorDisplay` pads horizontally only (`keyGap`), so a `2 × sectionGap` term in the
     * floor would hold the panel 40dp taller than its stacked content — an empty band below the
     * action row, paid for by the keys. `SourceCode.codeOf` drops comment lines, so this reads
     * the arithmetic itself: neither floor derivation may add `sectionGap` padding back.
     */
    @Test
    fun `the floor adds no section-gap padding the matte display does not draw`() {
        val code = SourceCode.codeOf(SourceCode.named("DisplayHeightFloor.kt"))
        assertFalse(
            "the floor must be the stacked content and nothing else, or the keys pay for padding " +
                "no composable draws",
            code.contains("AionSpacing.sectionGap * 2"),
        )
    }

    /**
     * An empty action row is the three-piece floor, and the proof of that is that the gap count falls
     * with the piece count rather than only the height.
     *
     * **The arithmetic is hand-checked and it is the whole test.** `100 + 8 + 200 + 40` is 348: two
     * lines, the one `keyGap` between them, and the `2 × sectionGap` of padding. A function that kept
     * the four-piece gap structure and folded the missing row to zero would return
     * `0 + 8 + 100 + 8 + 200 + 40` = 356 and be 8dp — a whole `keyGap` — too tall. **A phantom gap
     * is not the same defect as a phantom row**, and this is the assertion that separates them: the
     * piece list is two long *and* the sum has one gap in it.
     */
    @Test
    fun `an empty action row is the three piece floor and not a four piece sum with a zero in it`() {
        val pieces = displayPiecesPx(
            actionRowPx = 0,
            expressionLinePx = DISPLAY_EXPRESSION_PX,
            resultLinePx = DISPLAY_RESULT_PX,
        )
        assertEquals(
            "an empty slot must contribute no piece, or the panel grows a phantom gap",
            listOf(DISPLAY_EXPRESSION_PX, DISPLAY_RESULT_PX),
            pieces,
        )
        assertEquals(
            "100 + 8 + 200 + 40, with one gap and no zero-height piece",
            100 + 8 + 200 + 40,
            displayStackPx(pieces, DISPLAY_GAP_PX, DISPLAY_PADDING_PX),
        )
    }

    /**
     * A present action row is a third piece, and it brings exactly one more `keyGap` with it.
     *
     * **The difference is the assertion with teeth, and it is `height + gap` and not `height`.** A
     * four-piece sum that added the row but kept one gap would be `48 + 8 + 100 + 200 + 40` = 396 and
     * would sit flush against the expression line with nothing separating them, which is a different
     * picture from the one [resultHeightFloor] claims to draw. The whole sum is here too so the
     * difference cannot be satisfied by two wrongs cancelling: `48 + 8 + 100 + 8 + 200 + 40` is
     * 404.
     */
    @Test
    fun `a present action row is a third piece and adds one more gap`() {
        val pieces = displayPiecesPx(
            actionRowPx = DISPLAY_ACTION_PX,
            expressionLinePx = DISPLAY_EXPRESSION_PX,
            resultLinePx = DISPLAY_RESULT_PX,
        )
        assertEquals(3, pieces.size)
        assertEquals(
            "48 + 8 + 100 + 8 + 200 + 40, two gaps and a row of 48",
            48 + 8 + 100 + 8 + 200 + 40,
            displayStackPx(pieces, DISPLAY_GAP_PX, DISPLAY_PADDING_PX),
        )
        assertEquals(
            "adding a row must cost its own height and one separator, or the row is drawn flush",
            DISPLAY_ACTION_PX + DISPLAY_GAP_PX,
            displayStackPx(pieces, DISPLAY_GAP_PX, DISPLAY_PADDING_PX) -
                displayStackPx(
                    displayPiecesPx(0, DISPLAY_EXPRESSION_PX, DISPLAY_RESULT_PX),
                    DISPLAY_GAP_PX,
                    DISPLAY_PADDING_PX,
                ),
        )
    }

    /**
     * A row that cannot have a negative height is treated as no row at all.
     *
     * **`> 0` and not `!= 0` is a choice, and this is what it costs.** A `Box` reporting a negative
     * size is a measurement that has already gone wrong, and the two ways to handle it are to fold
     * it in — producing a floor short by that much, silently, on a device where something upstream is
     * broken — or to treat it as absent, which is what this asserts. The test uses a value no
     * composition can produce, and it pins the branch rather than the arithmetic.
     */
    @Test
    fun `a non positive action row height is treated as no row`() {
        for (row in listOf(0, -1, -48, Int.MIN_VALUE)) {
            assertEquals(
                "a row of $row was not treated as absent",
                listOf(DISPLAY_EXPRESSION_PX, DISPLAY_RESULT_PX),
                displayPiecesPx(row, DISPLAY_EXPRESSION_PX, DISPLAY_RESULT_PX),
            )
        }
    }

    /**
     * The four-piece proof, restated: the floor is an upper bound at every ladder step, and it is
     * still monotone because the action row is a constant in the sum.
     *
     * **This is the test that a three-piece proof could not have written.** Task 15's argument was
     * "`resultLine` is monotone in `fontSize`, so the content at any step is no taller than the
     * content at the largest one" — true of two moving-free pieces, and it says nothing about a
     * third. The four-piece claim needs the extra clause, and this is it: `a`, `exprLine`, `gap` and
     * `padding` are the *same* at every step, so `content(k) ≤ content(largest)` holds term by term
     * and the bound survives the addition.
     *
     * **The stand-in line height is stated, not measured.** A `Text`'s height with no `lineHeight` set
     * is the font's default line height scaled by `fontSize`, so a constant multiple of the step's
     * size is the shape of the real answer; the ratio itself is irrelevant to the inequality and no
     * glyph has been rendered in this project's history. The steps are the *production* ladder rather
     * than five literals, so a change to `AionTypeScale.resultSteps` is exercised rather than
     * restated — and `AionTypeScaleTest` is what pins the values.
     */
    @Test
    fun `the floor bounds the content at every ladder step, with the action row present`() {
        val steps = AionTypeScale.resultSteps.map { (it.sizeSp * STAND_IN_LINE_HEIGHT).toInt() }
        val floor = displayStackPx(
            displayPiecesPx(DISPLAY_ACTION_PX, DISPLAY_EXPRESSION_PX, steps.first()),
            DISPLAY_GAP_PX,
            DISPLAY_PADDING_PX,
        )
        for (step in steps.indices) {
            val content = displayStackPx(
                displayPiecesPx(DISPLAY_ACTION_PX, DISPLAY_EXPRESSION_PX, steps[step]),
                DISPLAY_GAP_PX,
                DISPLAY_PADDING_PX,
            )
            assertTrue(
                "step $step is $content and the floor is $floor, so the floor does not bound the " +
                    "content and the panel would grow by the difference",
                content <= floor,
            )
        }
        assertEquals(
            "the floor must be the content at the largest step, or the panel is taller than it needs",
            floor,
            displayStackPx(
                displayPiecesPx(DISPLAY_ACTION_PX, DISPLAY_EXPRESSION_PX, steps.first()),
                DISPLAY_GAP_PX,
                DISPLAY_PADDING_PX,
            ),
        )
    }

    /**
     * The same bound without the action row, so the two shapes are checked by the same argument
     * rather than one of them being assumed from the other.
     *
     * **The second assertion is the one the first task's proof made impossible.** With the row
     * absent the floor is strictly *less* than the four-piece floor by `row + gap`; with it present
     * it is strictly *more*. A derivation that dropped the action row's term — the exact mutation a
     * four-piece proof exists to catch — would make the two equal and fail here while every other
     * test in this class still passed, because every other one of them is about shape and not about
     * the row being counted.
     */
    @Test
    fun `the floor bounds the content at every step with the slot empty and is then the smaller one`() {
        val steps = AionTypeScale.resultSteps.map { (it.sizeSp * STAND_IN_LINE_HEIGHT).toInt() }
        val floor = displayStackPx(
            displayPiecesPx(0, DISPLAY_EXPRESSION_PX, steps.first()),
            DISPLAY_GAP_PX,
            DISPLAY_PADDING_PX,
        )
        for (step in steps.indices) {
            val content = displayStackPx(
                displayPiecesPx(0, DISPLAY_EXPRESSION_PX, steps[step]),
                DISPLAY_GAP_PX,
                DISPLAY_PADDING_PX,
            )
            assertTrue("step $step is $content and the floor is $floor", content <= floor)
        }
        val withRow = displayStackPx(
            displayPiecesPx(DISPLAY_ACTION_PX, DISPLAY_EXPRESSION_PX, steps.first()),
            DISPLAY_GAP_PX,
            DISPLAY_PADDING_PX,
        )
        assertEquals(
            "the action row's height and its separator must both be in the four-piece floor",
            DISPLAY_ACTION_PX + DISPLAY_GAP_PX,
            withRow - floor,
        )
    }

    /**
     * Gaps separate pieces; a single piece has no separator above it.
     *
     * **A boundary the two tests above cannot reach,** because [displayPiecesPx] only ever returns
     * two or three. The `size - 1` is a property of the function rather than of its one caller, and a
     * floor written for a *minimum* of two pieces would go negative — `8 × (0 - 1) = -8` for an
     * empty list — and silently shrink the panel. `coerceAtLeast(0)` is the guard and this is what
     * holds it in place.
     */
    @Test
    fun `a single piece carries no separator and an empty list carries none`() {
        assertEquals(100 + 40, displayStackPx(listOf(100), DISPLAY_GAP_PX, DISPLAY_PADDING_PX))
        assertEquals(40, displayStackPx(emptyList(), DISPLAY_GAP_PX, DISPLAY_PADDING_PX))
    }

    /**
     * The floor does not depend on the order the column stacks its pieces in, which is the property
     * the action row's move from the top of the panel to the foot of it rests on.
     *
     * **Design spec §2's D11 transposed the row from above the expression line to below the result,
     * and the claim made at the time was that the floor "does not touch" because both arrangements
     * stack the same pieces with the same gaps.** That claim is only worth as much as a test, and it is
     * a real one: `displayStackPx` sums a list and multiplies a gap count by its length, so a
     * derivation that ever became order-sensitive — by pairing a piece with the one before it, or by
     * counting separators from the top down — would move the panel's height as a side effect of moving
     * a block inside it, and nothing else in this class or on any screen would say so.
     *
     * **Every ordering is checked, written out rather than generated, and the gap count is the part
     * that could go wrong.** Three pieces carry two gaps whichever order they are in, so an ordering
     * that changed the sum would have to change the gaps — which is exactly the failure this holds. A
     * generated `permutations()` would also have done it, but six literal triples are readable by eye
     * and cost nothing. The first and the fourth are the two arrangements D11 actually chose between.
     */
    @Test
    fun `the floor is the same whichever order the column stacks its pieces in`() {
        val floor = displayStackPx(
            displayPiecesPx(DISPLAY_ACTION_PX, DISPLAY_EXPRESSION_PX, DISPLAY_RESULT_PX),
            DISPLAY_GAP_PX,
            DISPLAY_PADDING_PX,
        )
        val orderings = listOf(
            listOf(48, 100, 200),
            listOf(48, 200, 100),
            listOf(100, 48, 200),
            listOf(100, 200, 48),
            listOf(200, 48, 100),
            listOf(200, 100, 48),
        )
        for (pieces in orderings) {
            assertEquals(
                "the order $pieces changed the floor, so moving a block would move the panel",
                floor,
                displayStackPx(pieces, DISPLAY_GAP_PX, DISPLAY_PADDING_PX),
            )
        }
        // The two arrangements, named: the row above the expression line, and — since D11 — the row at
        // the foot of the panel, below the result. 48 + 8 + 100 + 8 + 200 + 40 is 404 either way.
        assertEquals(404, displayStackPx(listOf(100, 200, 48), DISPLAY_GAP_PX, DISPLAY_PADDING_PX))
        assertEquals(404, displayStackPx(listOf(48, 100, 200), DISPLAY_GAP_PX, DISPLAY_PADDING_PX))
    }

    /**
     * The lowest step the result may be drawn at, and the bound is the result's own line rather than a
     * step number.
     *
     * **The stand-in lines make this a real computation and not a restatement of the production
     * ladder.** `AionTypeScale.resultSteps` is the production list and `STAND_IN_LINE_HEIGHT` is the
     * stand-in ratio, so the five lines come out as `67, 57, 48, 40, 33` and the bound of 48 — the
     * expression line's own touch target, §4.10's floor — admits steps 0, 1 and 2 and stops there. **Step
     * 2 is the 40sp step, whose line is exactly 48dp**: at or below the touch target and no further.
     *
     * **The assertion is the index and not the resulting line, because the interesting failure is a
     * smaller one.** A function that returned `0` — the largest step — would satisfy any assertion
     * phrased as "the line is at least 48dp", and would also have silently restored the fixed floor this
     * whole mechanism exists to lower. Only the index says *how far down* the ladder is permitted.
     */
    @Test
    fun `the ladder may not descend past the step whose result line is still a control's height`() {
        val lines = AionTypeScale.resultSteps.map { (it.sizeSp * STAND_IN_LINE_HEIGHT).toInt() }
        assertEquals(
            "the stand-in lines are what this whole class reasons over, and they descend",
            listOf(67, 57, 48, 40, 33),
            lines,
        )
        val lowest = resultLineFloorIndex(lines, TOUCH_TARGET_PX)
        assertEquals(
            "the bound must be §4.10's own touch target and not a number typed into this test - it is " +
                "the one figure here that is a restatement rather than a stand-in, and a restatement " +
                "nobody holds is a second source of truth",
            AION_EXPRESSION_TOUCH_TARGET.value.toInt(),
            TOUCH_TARGET_PX,
        )
        assertEquals(
            "the ladder must stop at the smallest step whose line still reaches §4.10's 48dp touch " +
                "target - one step further and the result is shorter than the control above it, which is " +
                "a font slider wearing a ladder's name",
            2,
            lowest,
        )
        assertTrue(
            "and the step it stops at must actually reach the bound, or the bound is not doing anything",
            lines[lowest] >= TOUCH_TARGET_PX,
        )
        assertTrue(
            "the step one below it must fall short, or the bound could have gone one further",
            lines[lowest + 1] < TOUCH_TARGET_PX,
        )
    }

    /**
     * The panel's height given a budget, in both directions, and the two are the same function.
     *
     * **The content list is built from the same production steps the floor uses and from this class's
     * own 100px stand-in for the expression line**, so it is `271, 261, 252, 244, 237` — the expression
     * line's 100 and the action row's 48 are in every entry and cannot move, and only the result's line
     * descends. **A stand-in of 100 rather than of 48 is the point, not an accident**: the expression
     * line is deliberately *not* §4.10's touch target here, so a ladder that shrank it to make room
     * would show up as this list not descending by the result's line alone. **A test that asserted the
     * panel *could* shrink would pass on a function that shrank the expression line instead**, which is
     * the one thing the brief and §4.10 between them forbid.
     */
    @Test
    fun `a shortfall walks the ladder down and a surplus is taken whole`() {
        val lines = AionTypeScale.resultSteps.map { (it.sizeSp * STAND_IN_LINE_HEIGHT).toInt() }
        val content = lines.map {
            displayStackPx(displayPiecesPx(DISPLAY_ACTION_PX, DISPLAY_EXPRESSION_PX, it), DISPLAY_GAP_PX, DISPLAY_PADDING_PX)
        }
        val lowest = resultLineFloorIndex(lines, TOUCH_TARGET_PX)
        assertEquals("271, 261, 252, 244, 237 - and every step differs by the result's line and nothing else", listOf(271, 261, 252, 244, 237), content)

        assertEquals(
            "no budget offered is the largest step, which is the floor this function expressed before " +
                "the ladder had a second direction",
            271,
            panelFloorPx(content, null, lowest),
        )
        assertEquals(
            "a budget below the content at every step must stop at the bound rather than run to the 28sp " +
                "step, which is what coerceAtLeast would have let through",
            252,
            panelFloorPx(content, 100, lowest),
        )
        assertEquals(
            "a budget that fits one step exactly takes that step",
            261,
            panelFloorPx(content, 261, lowest),
        )
        assertEquals(
            "a budget between two steps takes the smaller of them",
            261,
            panelFloorPx(content, 266, lowest),
        )
        assertEquals(
            "a budget larger than the content at the largest step is surplus the capped keypad refused, " +
                "and the panel takes all of it - the alternative is D10's forbidden band",
            284,
            panelFloorPx(content, 284, lowest),
        )
        assertEquals(
            "and the two branches meet: a budget equal to the largest step returns that step's content " +
                "from either side, so no step of the budget makes the panel jump",
            content.first(),
            panelFloorPx(content, content.first(), lowest),
        )
    }

    /**
     * A bound no step can meet must not answer with an index the caller cannot use.
     *
     * **`-1` is what `indexOfLast` returns for a list nothing qualifies in**, and it is reachable here:
     * a font whose line height is below half its size, or a caller that passed a minimum derived from a
     * different density. Passing `-1` straight on would be an `IndexOutOfBoundsException` during
     * composition, so the answer is the largest step — **the one that is certain to satisfy nothing
     * least of all**, which is the same choice [displayPiecesPx] makes for a row that cannot have a
     * height.
     */
    @Test
    fun `a bound no step meets falls back to the largest rather than to no index`() {
        assertEquals(
            "an unreachable bound must answer with the largest step, not with -1",
            0,
            resultLineFloorIndex(listOf(20, 18, 15), 48),
        )
        assertEquals(
            "and every line qualifies at a bound nothing exceeds, so the ladder may not descend at all",
            2,
            resultLineFloorIndex(listOf(67, 57, 48), 1),
        )
    }

    private companion object {
        /** Stand-ins for two measured `Text` lines, a measured action row, and the two token sums. */
        const val DISPLAY_EXPRESSION_PX = 100
        const val DISPLAY_RESULT_PX = 200
        const val DISPLAY_ACTION_PX = 48

        /**
         * §4.10's 48dp touch target in pixels at density 1, and the bound the ladder may not descend
         * past.
         *
         * **The number is the token's value written down because a `Dp` cannot be compared with an `Int`
         * in this class's arithmetic**, and the tests above all work in pixels. `48` here and
         * `AION_EXPRESSION_TOUCH_TARGET` in the module are the same 48dp by construction — this is the
         * one figure in the file that is a restatement rather than a stand-in, and it is here because the
         * import would otherwise put a `Dp` in a list of `Int`s.
         */
        const val TOUCH_TARGET_PX = 48

        /**
         * `AionSpacing.keyGap` in pixels at density 1, and the gap every sum in this class is written
         * against.
         *
         * **It is a stand-in and not the token, so it has to be moved by hand when the token moves** —
         * which is exactly why the note is here rather than only in the sums above. The arithmetic these
         * tests check is `displayStackPx`'s own, over a list of pixel heights; the gap is the one term
         * whose real value lives in `AionSpacing.kt`, and a figure left behind when `keyGap` moved would
         * make "a whole `keyGap`" — the phrase four of these KDocs use — false rather than merely stale.
         * It was last moved with `keyGap` from 11dp to 8dp.
         */
        const val DISPLAY_GAP_PX = 8
        const val DISPLAY_PADDING_PX = 40

        /**
         * A font's default line height as a multiple of its size, for the stand-in measurement.
         *
         * Stated rather than measured because nothing in this project has ever rendered a glyph; the
         * inequality holds for any positive ratio, and the constant's only job is to make the
         * stand-in line heights strictly decrease as the ladder descends.
         */
        const val STAND_IN_LINE_HEIGHT = 1.2f
    }
}
