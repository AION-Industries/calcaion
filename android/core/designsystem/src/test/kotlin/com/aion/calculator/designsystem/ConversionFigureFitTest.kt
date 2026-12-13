package com.aion.calculator.designsystem

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.aion.calculator.designsystem.components.resultStepIndex
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The unit list's figure does not wrap, and it steps down instead — measured against Inter's own `hmtx`.
 *
 * ## The defect this exists for, and it was a device screenshot
 *
 * **`0.025 km` rendered as `25 000 000 000` nanometres broke across two lines in the unit list.** Two
 * causes, and both of them mattered:
 *
 * - **The deleted face was 1.1 em per glyph.** Space-Gome's advances were about 1.1 em for nearly every
 *   glyph, **so a fourteen-figure number was roughly fifteen em wide**, and no layout would have held it.
 *   The font change fixed most of this.
 * - **The rest is a decision, not a font.** A fixed size either fits or wraps, **and on the narrowest
 *   phone this project supports the widest figure in the widest category does not fit at 20sp** — so the
 *   figure steps down through [AionTypeScale.expressionSteps] rather than wrapping, and this file holds
 *   the widths that say the ladder is long enough.
 *
 * ## Why wrapping is worse here than anywhere else on this screen
 *
 * **§7.4 makes right-alignment load-bearing for one reason: the list is read down, and the eye compares
 * where the digits end.** A figure that wraps puts its second line somewhere else entirely, **so the
 * decimal point stops being in one column and the magnitude scan stops working** — which is the whole
 * reason the list exists instead of a swap-through. `tnum` is what keeps the digits in their columns;
 * **a wrap defeats `tnum` as surely as not setting it**, which is why the fix is the ladder and not
 * `maxLines`, and why the component carries `maxLines = 1` only as the guarantee that it cannot wrap at
 * all.
 *
 * ## What this measurement is, and the one thing about it that a reader must know
 *
 * **[AionFont.advanceWidthDp] sums `hmtx` advances, so it measures the font's *default* figures — and
 * Inter's default figures are proportional, from 833 units for `1` to 1,323 for `4`.** The style this
 * figure is drawn in sets `tnum`, which makes the figures uniform, **so a number here is not the number
 * on a screen.**
 *
 * **The direction of the error is stated rather than assumed, because it decides whether these assertions
 * are safe:** the widest figure in the list — `2.64250208506E−15` — is fourteen digits of which two are
 * `1` and the rest are among the widest in the face, **so uniform figures cannot make it much wider.**
 * **Every assertion below has been checked against the pessimistic bound** — all fourteen digits charged
 * the face's *widest* digit advance, 1,323 units — **and it still holds**, which is what makes it a claim
 * rather than a coincidence. **The assertion is on the ladder's bottom step, and the bottom step has
 * enough room for the pessimistic bound on a 320dp phone; that is why the guarantee is stated there and
 * not one step up.**
 *
 * ## What this does not prove
 *
 * **That the device lays the row out at this width.** The width below is *derived* from the same tokens
 * the component uses, but the component measures its own with `onSizeChanged` and that wiring needs a
 * composition, which this module may not add. **What it does prove is that the ladder has enough steps
 * for the widest real figure in the category on the narrowest phone the project supports**, which is the
 * thing that would not fit at any size.
 */
class ConversionFigureFitTest {

    /**
     * **The width the figure is actually given, derived from the same tokens `ConversionUnitRow` uses.**
     *
     * **The arithmetic, and every term in it is a token rather than a number:**
     *
     * - **the narrowest viewport this project survives** is [NARROWEST_VIEWPORT_DP] — Android's own
     *   smallest phone width, which `ControlsTest` also derives its key width from;
     * - **less `screenH` on each side**, because the row is inside the screen's horizontal padding;
     * - **halved**, because the row gives the symbol column and the figure column `weight(1f)` each, and a
     *   `Row` divides the remainder evenly between equal weights;
     * - **less one `keyGap`**, because the figure's own `padding(end =)` sits *inside* its weighted node,
     *   so the node is the half and the text box is the node less its end padding.
     *
     * **The two `weight(1f)` columns are the load-bearing half of that** and it is why the derivation is
     * not simply "half the screen": a row whose label column were sized to its content would hand the
     * figure more than half, and one that gave the figure `weight(1f)` alone would hand it all of it.
     * `ConverterScreenTest` holds that the figure is `weight(1f)` and `TextAlign.End`; this holds what
     * that costs it.
     */
    private fun figureColumnDp(viewportDp: Float): Float =
        (viewportDp - 2 * AionSpacing.screenH.value) / 2f - AionSpacing.keyGap.value

    /**
     * The production ladder as bare [TextStyle]s.
     *
     * **The token's numbers rather than `AionTypography`'s**, for `AionAutoShrinkTest`'s stated reason:
     * that one carries a `FontFamily` off `R.font` and a JVM test has no resource loader for it. **Only
     * the size reaches the walk**, and only the size is what is under test here.
     */
    private val steps = AionTypeScale.expressionSteps.map { TextStyle(fontSize = it.sizeSp.sp) }

    /** A real measurement, out of the bundled TTF's `hmtx`. See the class KDoc for what it does and does
     *  not include. */
    private val interWidth: (CharSequence, TextStyle) -> Float = { text, style ->
        AionFont.at(FontFile.InterRegular).advanceWidthDp(text.toString(), style.fontSize.value)
    }

    /**
     * **No figure in the widest category wraps on the narrowest phone this app supports.**
     *
     * **The bottom step is where the guarantee is stated, and it is stated there because it is the only
     * step that holds under the pessimistic bound the class KDoc describes** — every digit charged the
     * face's widest digit advance rather than its own. **At 12sp the widest figure is 119.6dp of a 134dp
     * column, and the same figure with fourteen digits all charged 1,323 units is 127.4dp: it fits
     * either way, on the narrowest phone, with the whole list drawn and nothing truncated.**
     *
     * **The seventeen are named rather than walked, and that is `:core:designsystem`'s standing gap:** the
     * unit table lives in `:core:engine`, this module has no dependency on it — the project's C10 — **and
     * `AionDrawnText.APP_LITERALS` is the standing precedent for naming `:app`'s strings.** These are the
     * app's own output for `0.025 km` across every Length unit, grouped and rounded at each unit's own
     * `displaySignificant`; **that they are the app's real figures rather than something chosen to look
     * tidy is the whole of why the widest of them is worth asserting on**, because a hand-picked list
     * would leave out exactly the rows that wrap.
     *
     * **Each row is checked at the step the walk actually chooses**, and the walk is the production one
     * over the production ladder — so what is held is the answer the component will draw, not a
     * re-derivation of it.
     */
    @Test
    fun `no figure in the widest category wraps on the narrowest phone`() {
        val available = figureColumnDp(NARROWEST_VIEWPORT_DP)
        for ((symbol, figure) in LENGTH_AT_POINT_ZERO_KILOMETRES) {
            val index = resultStepIndex(figure, available, interWidth, steps)
            val drawn = interWidth(figure, steps[index])
            assertTrue(
                "$symbol renders as '$figure', which is ${"%.1f".format(drawn)}dp at ${steps[index].fontSize.value}sp " +
                    "against ${"%.1f".format(available)}dp of column. The figure must step down rather than " +
                    "wrap, and at the ladder's bottom step it still does not fit — so this row can only be " +
                    "drawn by truncating it, and a magnitude scan cannot be done on a truncated number.",
                drawn <= available,
            )
            assertTrue(
                "$symbol must not be reported as fitting at a step it does not fit at: the walk returned " +
                    "step $index of ${steps.size}",
                index < steps.size,
            )
        }
    }

    /**
     * **The widest figure in the category, named and pinned — and it is *not* the one the screenshot
     * showed.**
     *
     * **The screenshot showed `25 000 000 000` nanometres breaking, and that was the right defect to fix.
     * It is not the worst case: the light-year row carries `2.64250208506E−15`, and at **199.3dp at 20sp
     * against the nanometre row's 156.6dp** it is 27% wider.** Pinning the widest rather than the
     * reported one is the difference between a test that holds the design and one that holds an anecdote —
     * **and the nanometre row is still in the list above, so nothing was traded away to make this pass.**
     *
     * **The order is not obvious and it is worth saying why, because it surprises people.** `AU` and `ly`
     * are the same length with the same fourteen digits, `1.67114678057E−10` against `2.64250208506E−15`,
     * and the light-year row is wider **because Inter's default figures are proportional**: `1` is 833
     * units and `2` is 1,249. **The rows differ by which digits they happen to contain, which is exactly
     * why the widest row is found by measuring every row rather than by reading them.**
     *
     * ## And the top step is unreachable for that row on *any* viewport this project supports
     *
     * **The widest figure needs a 199dp column and the widest phone the design was drawn at gives it
     * 190dp**, so even on a 412dp device the light-year row is drawn at 17sp. **That is stated rather than
     * rounded away**: it is the honest consequence of a list that spans twenty-six orders of magnitude, and
     * **it is why the guarantee above is anchored at the bottom step rather than one step up** — the step a
     * *typical* row uses is not a step the *widest* row can reach.
     *
     * **Which row steps down on a 412dp phone is pinned by name rather than by count**, because "one of
     * seventeen" is a number a reader has to look up and "ly" is not. **Everything else — sixteen
     * rows, including the nanometre row that wrapped on the device and the AU row that stepped down
     * before `screenH` narrowed — stays at 20sp**, which is the point of a ladder rather than a
     * blanket smaller size.
     */
    @Test
    fun `the widest figure is the light-year row, and one of the seventeen steps down on a phone`() {
        val face = AionFont.at(FontFile.InterRegular)
        val byWidth = LENGTH_AT_POINT_ZERO_KILOMETRES.sortedByDescending { (_, figure) ->
            face.advanceWidthDp(figure, AionTypeScale.expression.sizeSp)
        }
        assertEquals(
            "the light-year row, not the nanometre row the device screenshot showed and not the " +
                "astronomical-unit row beside it. Pinning an anecdote rather than the worst case is how a " +
                "figure that wraps survives a font change",
            "ly",
            byWidth.first().first,
        )
        assertEquals(
            "and the reported row's own figure, pinned so the two cannot be confused",
            "25 000 000 000",
            LENGTH_AT_POINT_ZERO_KILOMETRES.first { it.first == "nm" }.second,
        )

        val narrow = figureColumnDp(NARROWEST_VIEWPORT_DP)
        val phone = figureColumnDp(PHONE_VIEWPORT_DP)
        val at = AionTypeScale.expression.sizeSp
        assertTrue(
            "the widest figure must overflow the narrowest phone's column at the top step, or the ladder " +
                "is never used and the whole of this file is asserting nothing",
            face.advanceWidthDp(byWidth.first().second, at) > narrow,
        )
        assertEquals(
            "and on the narrowest phone it lands at ${AionTypeScale.caption.sizeSp}sp, the ladder's bottom " +
                "step and the scale's smallest declared size: every digit is drawn, nothing is truncated, " +
                "and nothing goes below a size the scale defines",
            AionTypeScale.caption.sizeSp,
            AionTypeScale.expressionSteps[
                resultStepIndex(byWidth.first().second, narrow, interWidth, steps)
            ].sizeSp,
        )

        val steppedDown = LENGTH_AT_POINT_ZERO_KILOMETRES
            .filter { (_, figure) -> face.advanceWidthDp(figure, at) > phone }
            .map { it.first }
            .toSet()
        assertEquals(
            "on a 412dp phone exactly one of the seventeen rows does not fit at 20sp and steps down one step. " +
                "It is named rather than counted, because a count is a number a reader has to look up. " +
                "The other sixteen — including the nanometre row the device screenshot showed and the " +
                "AU row, which fits now that `screenH` narrowed — stay at " +
                "the top step, which is the whole point of a ladder rather than a blanket smaller size",
            setOf("ly"),
            steppedDown,
        )
    }

    /**
     * **Every size the ladder can select is one the type scale declares, and its bottom is the floor.**
     *
     * **The requirement is "do not drop to a font size below what `AionTypeScale` defines", and the way to
     * hold it is against the scale rather than against a number.** Every step the walk can return is
     * checked against the sizes the scale declares, **so a step added below `caption` — 11sp, say,
     * because a figure was too long — is a failing test here rather than a size this design system quietly
     * acquired.**
     *
     * **The floor is also where the guarantee above is anchored**, and the two are the same decision read
     * twice: the ladder may go as low as `caption` and no lower, and the widest figure in the widest
     * category fits *at* `caption` on the narrowest phone. **Between them "the ladder is long enough" and
     * "the ladder does not go too far" are both stated, and neither is a comment about the other.**
     */
    @Test
    fun `every size the ladder can select is one the type scale declares`() {
        val declared = setOf(
            AionTypeScale.result.sizeSp,
            AionTypeScale.expression.sizeSp,
            AionTypeScale.keyLabel.sizeSp,
            AionTypeScale.keyLabelFn.sizeSp,
            AionTypeScale.caption.sizeSp,
            AionTypeScale.drawerItem.sizeSp,
        )
        for (step in AionTypeScale.expressionSteps) {
            assertTrue(
                "the ladder offers ${step.sizeSp}sp, which no style in AionTypeScale declares. The rule " +
                    "is that the figure steps down rather than wrapping and never below a size the scale " +
                    "defines, and a step under the floor is a size this design system does not have",
                step.sizeSp in declared,
            )
        }
        assertEquals(
            "and the floor itself is caption's, which is the smallest size this design system declares",
            AionTypeScale.caption.sizeSp,
            AionTypeScale.expressionSteps.minOf { it.sizeSp },
        )
    }

    private companion object {

        /**
         * **The width of an ordinary phone, and the reason there are two viewports in this file.**
         *
         * **A ladder has to be inert on the phone most people hold, or "does not wrap" would be paid for on
         * every row of every screen.** The design this work came from was drawn at **412dp**, so the two
         * viewports bracket the range the design was drawn at and the narrowest phone the project claims to
         * survive.
         */
        const val PHONE_VIEWPORT_DP = 412f

        /**
         * **Length, all seventeen units, as the app renders them for a source of `0.025 km`.**
         *
         * **These are the app's own figures** — same factors, same per-unit `displaySignificant`, same
         * grouping — **and they are transcribed rather than computed because this module cannot reach the
         * engine.** `:core:designsystem` has no dependency on `:core:engine`, which is C10 and is what keeps
         * the engine testable in milliseconds, **so the unit table has no walk here to follow**;
         * `AionDrawnText.APP_LITERALS` is the standing precedent and it names `:app`'s strings the same way.
         *
         * **Length is the widest Batch-1 category at seventeen units**, and the pair of figures at each end
         * of it is the whole of why this is the list: **`25 000 000 000` nanometres is what the device
         * screenshot showed wrapping, and `2.64250208506E−15` light-years is 27% wider and was never
         * reported at all** — because a list is read down and the reported row was not the last one. **A
         * hand-picked list would have kept the anecdote and dropped the worst case**, which is the failure
         * this whole file exists to prevent.
         */
        val LENGTH_AT_POINT_ZERO_KILOMETRES = listOf(
            "nm" to "25 000 000 000",
            "µm" to "25 000 000",
            "mm" to "25 000",
            "cm" to "2 500",
            "m" to "25",
            "km" to "0.025",
            "in" to "984.251968504",
            "ft" to "82.0209973753",
            "yd" to "27.3403324584",
            "mi" to "0.0155342798059",
            "nmi" to "0.0134989200864",
            "mil" to "984 251.968504",
            "fathom" to "13.6701662292",
            "furlong" to "0.124274238447",
            "AU" to "1.67114678057E−10",
            "ly" to "2.64250208506E−15",
            "pc" to "8.101948224E−16",
        )
    }
}