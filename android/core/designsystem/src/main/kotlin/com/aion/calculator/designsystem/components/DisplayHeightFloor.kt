package com.aion.calculator.designsystem.components

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.AionTypography
import com.aion.calculator.designsystem.token.AionSpacing

/** One character, so the paragraph is one line; never the caller's text. See [resultHeightFloor]. */
private const val HEIGHT_PROBE = "0"

/**
 * The pieces [CalculatorDisplay]'s column stacks, in the order it stacks them, in pixels.
 *
 * **A zero-height action row is not a piece, and that is the whole content of this function.** The
 * slot is `actionRow: @Composable () -> Unit = {}` and a composable cannot ask whether its own slot
 * emits anything — the only answer available is the height the slot turned out to have. A slot that
 * emitted nothing measures 0, and a 0 in this list would still be a piece, and three pieces carry
 * two gaps where two carry one: **an empty action row would leave a phantom `keyGap` above the
 * expression line and a panel one gap too tall.** So a non-positive height drops out entirely, and
 * the two-piece list this returns for an empty slot is exactly the three-piece content Task 15
 * derived — same two lines, same one gap — with the old floor's value unchanged to the pixel.
 *
 * `> 0` and not `!= 0`, because a slot cannot measure negative; a negative height would be a
 * measurement that has gone wrong, and folding it in would be a floor quietly half-applied.
 */
internal fun displayPiecesPx(
    actionRowPx: Int,
    expressionLinePx: Int,
    resultLinePx: Int,
): List<Int> = if (actionRowPx > 0) {
    listOf(actionRowPx, expressionLinePx, resultLinePx)
} else {
    listOf(expressionLinePx, resultLinePx)
}

/**
 * The column's content height: the pieces, the gap *between* each adjacent pair, and the padding the
 * `Column` puts around the whole of it.
 *
 * **`pieces.size - 1` gaps and not `pieces.size`**, and that is what lets one function serve both
 * shapes. Three pieces are `actionRow · gap · expression · gap · result` — two gaps, because a gap
 * is a separator and there are two separations — and two pieces are `expression · gap · result`, one.
 * Written as `size` instead, the empty-slot case would carry a gap above the expression line that
 * nothing separates, which is the phantom gap [displayPiecesPx] exists to prevent arriving one step
 * later than it should.
 *
 * [paddingPx] is added rather than left to `heightIn`, and the caller is what decides that — see
 * [resultHeightFloor] for why the padding is in the sum at all.
 */
internal fun displayStackPx(pieces: List<Int>, gapPx: Int, paddingPx: Int): Int =
    pieces.sum() + gapPx * (pieces.size - 1).coerceAtLeast(0) + paddingPx

/**
 * The panel's ladder measured on the height axis: one measured result line per step, and the content
 * height the panel would hold at that step.
 *
 * **Two lists rather than one, and the second is derived from the first for a reason.** The *content*
 * at a step is what the panel is held at; the *result line* at that step is what decides whether the
 * step is allowed at all, and [resultLineFloorIndex] reads it. A single list of contents could not
 * answer the second question — the expression line's 48dp touch target and the action row are in every
 * entry, so subtracting them to recover the line would be arithmetic that could drift from the
 * measurement — so both are measured once and carried together.
 *
 * **Six text layouts rather than one, and the cache is why that is free.** The largest-step content is
 * what [resultHeightFloor] measured on its own; the other four exist so the walk has something to
 * compare a budget against. `TextLayoutCache` holds 8 entries (`TextMeasurerHelper.kt:28,44-45`) and
 * this asks for six distinct styles, so **every layout is a miss the first time and a hit on every
 * recomposition after** — and this is inside a `remember` keyed on the typography and the density, so
 * it is not per keystroke and not per frame.
 */
internal class DisplayLadderPx(
    val resultLines: List<Int>,
    val content: List<Int>,
)

/**
 * The lowest ladder step the result may be drawn at: the smallest step whose **line** is still at least
 * as tall as [minResultLinePx].
 *
 * **This is the rule that stops the ladder from eating the result, and it is arithmetic rather than a
 * taste.** The result is display text and the expression line above it is a control with a 48dp touch
 * target, so a result line that fell to that line's own height would be the same size as the control
 * directly above it and would read as one. **A ladder that shrinks the result into the touch target is
 * not a ladder** — it is a font-size slider wearing a ladder's name — and this is the bound that says
 * so without naming a step.
 *
 * **`indexOfLast` and not `indexOfFirst`, and the descending order is what makes it correct.**
 * `AionTypeScale.resultSteps` is strictly descending in line height, so the last element still at or
 * above the minimum is the *smallest* step that qualifies. `indexOfFirst` would return step 0 every
 * time and quietly restore the fixed floor this whole mechanism exists to lower — **a test that only
 * checked the value came back would not have caught that**, which is why [DisplayHeightFloorTest] holds
 * the index rather than the result.
 *
 * **`coerceAtLeast(0)` because a list where nothing qualifies would answer `-1`.** No step can qualify
 * only if the font's line ratio is far below 1, and the honest response to that is the largest step
 * rather than an index that crashes the caller.
 */
internal fun resultLineFloorIndex(resultLinesPx: List<Int>, minResultLinePx: Int): Int =
    resultLinesPx.indexOfLast { it >= minResultLinePx }.coerceAtLeast(0)

/**
 * The height the panel is held at, given what is left for it — **and the same function in both
 * directions, which is why there is one of them.**
 *
 * - **A budget the content at the largest step fits inside is surplus, and the panel takes it.** The
 *   keypad is `weight(1f)` and has been handed everything the panel does not use, so a budget larger
 *   than the panel's own content can only mean the *keys* have stopped growing — [AionSpacing.keyHeightMax]
 *   capping them — and the leftover is in the keypad block, where it would land as a band between the
 *   bottom key row and the screen's bottom edge. **D10 forbids that band and there is nowhere else for
 *   the space to go**, so the panel grows. The alternative is stated in the report rather than hidden:
 *   a taller display is the object the user complained about, and it is a different object from the one
 *   they complained about — a *fixed* 220dp floor squeezing the keypad below its own floor on a short
 *   screen, which is what [resultLineFloorIndex] and the branch below fix.
 * - **A budget the largest step does not fit inside is a shortfall, and the panel gives ground.** The
 *   walk takes the smallest step whose content still fits, so the height comes *off the result* rather
 *   than off the layout around it: the expression line's 48dp and the action row's 48dp are in every
 *   entry of `contentPx` and cannot move. **[lowestStep] is the backstop** — if even that step does not
 *   fit, the panel is held at it and the screen overflows, because a result drawn below the bound is
 *   worse than a keypad one notch short.
 *
 * **`coerceAtMost` and not `coerceAtLeast`, and the ladder's direction is what makes this the easy
 * mistake in the file.** `lowestStep` is the *largest index still allowed* — [resultLineFloorIndex]
 * answers "how far down may it go" with a number that rises as the ladder descends — so a budget that
 * fits nothing must be clamped **up** to it by clamping the index **down** to it. `coerceAtLeast` reads
 * as the natural-looking thing and lets the panel through to the 28sp step, which is a result line
 * shorter than the touch target two lines above it.
 *
 * **`null` is "no budget was offered" and it is not the same as a large one.** A caller that cannot
 * measure a height — a gallery, a preview, the first frame before `onSizeChanged` has run — passes
 * `null` and gets the largest step, which is the floor this function existed to express before the
 * ladder was given a direction. **The alternative would be `Int.MAX_VALUE`, which routes through the
 * surplus branch and hands the panel the whole screen** — so the absent case is spelled as absent.
 *
 * **`>=` on the surplus branch and `indexOfFirst` on the shortfall branch, and the two meet exactly.**
 * A budget equal to the largest step's content is both "fits" and "is", so it takes the surplus branch
 * and returns the same number the shortfall branch would have. **There is no step of the budget at
 * which the panel's height jumps.**
 */
internal fun panelFloorPx(
    contentPx: List<Int>,
    budgetPx: Int?,
    lowestStep: Int,
): Int {
    val largest = contentPx.first()
    if (budgetPx == null) return largest
    if (budgetPx >= largest) return budgetPx
    val step = contentPx.indexOfFirst { it <= budgetPx }.let { if (it < 0) contentPx.lastIndex else it }
    return contentPx[step.coerceAtMost(lowestStep)]
}

/**
 * The floor the panel's height is held at: the content height with the result at **[step]**, plus the
 * padding this `Column` puts around it. Three pieces when the action row is empty and the slot's own
 * height is not yet known, four when it is.
 *
 * ## Which step, and why the default is still the largest
 *
 * **`[step]` defaults to `0` and every argument above still describes the largest step**, so a caller
 * that passes nothing gets exactly the floor this function was written to express. The step exists
 * because the ladder now walks **down** as well as up: [panelFloorPx] chooses it from a measured
 * budget, and the step is what that choice is spent on. **The proof below is written for the largest
 * step and holds unchanged for any step** — its claim is `content(k) ≤ content(largest)` for every *k*,
 * and the largest step is the one this function returns when the panel is not being squeezed.
 *
 * ## Why the whole content and not the result's line alone
 *
 * A measurement of one `Text` in the largest step would be a floor of nothing: the column also holds
 * the action row and the expression line and the gaps between them, so `content(k)` is larger than
 * `resultLine` at *every* step, largest included, and a floor below the content never engages. The
 * floor is therefore the sum of what the column actually stacks at the largest step, which is the
 * largest the content can ever be.
 *
 * ## The teeth check, restated for the four pieces
 *
 * **This is the four-piece version of a proof, not the three-piece one, and the difference is
 * load-bearing.** For any step *k* the content is
 * `a + exprLine + g + resultLine(k) + g + padding` when the action row measures `a > 0`, and
 * `exprLine + g + resultLine(k) + padding` when it does not. Two facts make the floor an
 * upper bound at every step:
 *
 * 1. **`resultLine` is monotone in `fontSize`,** and `AionTypeScale.resultSteps` is strictly
 *    descending, so `resultLine(k)` is at most `resultLine(largest)`. This is Task 15's argument and
 *    it is unchanged: it is a statement about the one piece that moves.
 * 2. **`a`, `exprLine`, `g` and `padding` do not vary with the step.** This is the new
 *    clause, and it is what carries the extra piece. The action row is a caller-supplied slot whose
 *    height is a function of the buttons in it and the tokens those buttons are sized from — it is
 *    not a function of what the result says, and it is not re-measured as the result walks the
 *    ladder. **A constant term cannot break a bound**, so adding one to both sides of `content(k) ≤
 *    floor` leaves the inequality true.
 *
 * So `content(k) ≤ floor` for every *k*, with equality only at the largest step. `heightIn` sits
 * ahead of the padding, so the padding subtracts its own insets and the main-axis minimum the
 * `Column` measures against is `floor − padding`; the measure policy returns
 * `max(content(k), floor − padding) = floor − padding` at every step, and the padding
 * adds its `padding` back on top. **One height, all five steps, and the floor cannot be too
 * small because it is the largest value the content takes.** A floor that dropped the action row's
 * term would be *below* `content(k)` whenever the row is present, so the panel would grow by
 * `a + keyGap` — and only when the row is present, which is why a proof written for three pieces
 * could not have caught it.
 *
 * ## Why the empty slot is not merely a smaller floor
 *
 * When `a = 0` the list is the two-piece one and the sum is Task 15's figure with the same terms in
 * the same order: `exprLine + keyGap + resultLine + padding`. **The empty-slot case is the old
 * floor exactly, and not a four-piece floor with a term set to zero** — the difference is the extra
 * `keyGap`, not the row's own height, and a floor that kept the gap would hold the panel one gap
 * taller than the content it contains.
 *
 * ## The measurement, and why it gives one line's height
 *
 * `TextMeasurer.measure(text, style)` with its default `Constraints()` has
 * `maxWidth = Constraints.Infinity`, so a one-character string cannot wrap and the paragraph is
 * exactly one line, and `size.height` is `multiParagraph.height.ceilToInt()`
 * (`TextMeasurer.kt:173-178`). The real `Text` is `maxLines = 1`, which truncates rather than adds a
 * line, so it has the same height for the same style. A line's height is the font's default line
 * height scaled by `fontSize`; `AionTypography.styleOf` sets no `lineHeight`, and neither `tnum` nor
 * the weight changes vertical metrics — so the answer depends on the style, not on the probe glyph.
 *
 * **The one measurement that is not the whole of its node's height is the expression line's**, and it
 * is why that line carries a `maxOf` below. §4.10's touch target is 48dp and a 20sp line is about
 * 24dp, so the node is twice the measurement; the result line has no such floor and is its own
 * measurement. **The floor's contract is that it equals the content at the largest ladder step**, and
 * taking the `max` is what keeps that true after the touch target rather than before it.
 *
 * ## It is not the caller's strings, and it is not the caller's row
 *
 * A floor measured from the `expression` or `result` the user has typed would be a function of what
 * has been typed, and a height that moves as you type is the defect this floor exists to remove.
 * [actionRowPx] is a *measurement of a slot* rather than a decision about one: a caller that renders
 * a different number of buttons changes the floor, which is correct, and a caller whose slot is
 * empty leaves it at Task 15's value, which is also correct.
 *
 * ## The cost, stated rather than waved at
 *
 * Two one-glyph text layouts the first time a theme is composed, inside a `remember` keyed on the
 * typography, the density and [actionRowPx] — not per keystroke, not per frame. `rememberTextMeasurer`'s
 * `TextLayoutCache` holds 8 entries (`TextMeasurerHelper.kt:28,44-45`), so a recomposition is a cache
 * hit. It does not depend on the width, so rotation does not move it.
 *
 * ## What it does not fix
 *
 * The first composition still walks the ladder with no width and lands on the largest step, which
 * [CalculatorDisplay] records; a floor does not change which step is chosen. And the surplus at the
 * four smaller steps sits *below* the result, because a `Column` arranges its children from the top
 * by default — anchoring it is a layout decision, and Plan 5 owns layout, so this records the
 * consequence rather than quietly choosing an arrangement.
 *
 * Not `@Composable`: it reads nothing from the composition, so it is an ordinary function of its
 * arguments, which is what lets it sit inside a `remember`.
 */
internal fun resultHeightFloor(
    type: AionTypography,
    density: Density,
    measurer: TextMeasurer,
    actionRowPx: Int,
    step: Int = 0,
): Dp = with(density) {
    // **The expression line is the larger of its own text and §4.10's 48dp touch target, and this is
    // where that `max` is taken.** The probe below measures one 20sp line — about 24dp — while the node
    // the panel actually stacks is `heightIn(min = AION_EXPRESSION_TOUCH_TARGET)` tall. **Measuring the
    // text alone would leave the floor under the content it exists to bound**, and because
    // `heightIn(min = …)` only raises a minimum, the panel would simply grow by the difference: one
    // height still, since the expression line does not vary with the ladder step, but a floor that no
    // longer equals the content at the largest step, which is the identity every proof in this file
    // rests on. Taking the `max` here keeps that identity true at the node rather than at the glyph.
    val expressionLine = maxOf(
        measurer.measure(HEIGHT_PROBE, type.expression).size.height,
        AION_EXPRESSION_TOUCH_TARGET.roundToPx(),
    )
    // `[step]` and not a restated `0`, and the default is the largest step so every existing behaviour
    // is reachable by saying nothing. `first()` was here when the floor could only ever be the content
    // at the largest step; the ladder now walks **down** as well, and a hard-coded first step would be a
    // parameter that exists and is ignored. The index is checked against the list's size rather than
    // trusted, because a `get` out of range here is a `IndexOutOfBoundsException` during composition and
    // the caller that computes it is the one that should be told.
    require(step in type.resultSteps.indices) {
        "result step $step is outside the ${type.resultSteps.size} steps the ladder holds"
    }
    val resultLine = measurer.measure(HEIGHT_PROBE, type.resultSteps[step]).size.height
    val gap = AionSpacing.keyGap.roundToPx()
    // No vertical padding: `CalculatorDisplay` pads horizontally only (`keyGap`), so the floor is
    // exactly the stacked content. Counting section padding here held the panel taller than its
    // content — an empty band below the action row, paid for by making every key smaller.
    val padding = 0
    displayStackPx(displayPiecesPx(actionRowPx, expressionLine, resultLine), gap, padding).toDp()
}

/**
 * The panel's ladder measured on the height axis, and the only place that touches a `TextMeasurer`.
 *
 * **Six layouts, and this exists so the walk has something to walk.** [resultHeightFloor] measures one
 * step; the ladder needs every step's content height to choose between them, and measuring them at the
 * call site would put font arithmetic in a composable. Both lists come back together because they are
 * two readings of the same measurement and [resultLineFloorIndex] needs the second while
 * [panelFloorPx] needs the first.
 *
 * **`actionRowPx` is in the list, so the ladder is only as correct as the row's own measured height** —
 * which is the same one-frame lag the floor has always had, and the reason the empty-slot shape
 * ([displayPiecesPx]) is a floor in its own right rather than an edge case.
 */
internal fun displayLadderPx(
    type: AionTypography,
    density: Density,
    measurer: TextMeasurer,
    actionRowPx: Int,
): DisplayLadderPx = with(density) {
    // **The expression line's `maxOf` is repeated here rather than shared, and it is the one line of
    // this derivation that is not a measurement.** See [resultHeightFloor] for why taking the max is what
    // keeps the floor an identity with the content; a shared private helper would be the DRY answer, and
    // the two are three lines apart with a KDoc between them, so the duplication that survives is the one
    // a reader can see in both places at once.
    val expressionLine = maxOf(
        measurer.measure(HEIGHT_PROBE, type.expression).size.height,
        AION_EXPRESSION_TOUCH_TARGET.roundToPx(),
    )
    val gap = AionSpacing.keyGap.roundToPx()
    // No vertical padding: `CalculatorDisplay` pads horizontally only (`keyGap`), so the floor is
    // exactly the stacked content. Counting section padding here held the panel taller than its
    // content — an empty band below the action row, paid for by making every key smaller.
    val padding = 0
    val lines = type.resultSteps.map { measurer.measure(HEIGHT_PROBE, it).size.height }
    DisplayLadderPx(
        resultLines = lines,
        content = lines.map { line ->
            displayStackPx(displayPiecesPx(actionRowPx, expressionLine, line), gap, padding)
        },
    )
}

/**
 * What is left for the display panel once the toolbar, the gaps and the keypad have been served, and
 * the whole of this file's arithmetic over tokens in one place.
 *
 * **Derived, and that is the point: there is no breakpoint in this function and no number in it.** The
 * input is the block's measured height and every term below is a token, so a token moving changes the
 * answer without anybody editing it. **The bug this replaces was a floor that could only be wrong one
 * way** — the panel held 220dp whatever the screen was, and a 640dp phone paid for it by putting the
 * keypad 38dp below its own floor. Nothing in the file knew the height at all, which is why the only
 * way to fix it was a rule about *which screen* rather than a rule about *how much room there is*.
 *
 * ## The two branches, and they are the two halves of §4.11
 *
 * §4.11 line 518 reads "Keypad: remaining height, key height clamped to `[52dp, 76dp]`" — so the keypad
 * takes what is left and is bounded at both ends, and **whatever it will not take is this function's
 * answer.**
 *
 * - **The keypad is under its cap: the answer is nothing.** `min(forKeys, capped)` is `forKeys`, so the
 *   budget is `0` and the panel is held at its own content — which is the ladder's *largest* step,
 *   because a zero budget takes the shortfall branch down to the bound and no further. **Nothing is
 *   absorbed and nothing is lost: the keys are still growing.**
 * - **The keypad is at or over its cap: the answer is the surplus.** `5 × keyHeightMax + 4 × keyGap` is
 *   412dp, so on any screen whose block is taller than 500dp the keys stop growing and the remainder
 *   would fall where a `Column`'s default arrangement puts it — **at the foot of the keypad, between the
 *   bottom row and the screen's bottom edge, which is the band D10 forbids.** The panel is a solid
 *   rounded surface and a gap is a hole, so the space goes there instead.
 *
 * ## §4.11's display band, and which of its two numbers gives way
 *
 * **This function existed to record an inconsistency in the spec, and the inconsistency is now resolved
 * — in the other direction from the one this KDoc used to describe.** §4.11 line 517 gives the display
 * 22–32% of the available height and line 518 clamps a key to `[52dp, 76dp]`; the two are **jointly
 * unsatisfiable above a 769dp viewport**, because a display capped at 32% and keys capped at 76dp leave
 * a surplus with nowhere to be. An 852dp viewport reaches 284dp of budget, which is 36% of the height
 * rather than 32%.
 *
 * **The ruling is that the CLAMP STANDS AND THE BAND YIELDS**, and the reason is which of the two is a
 * floor and which is a proportion: **48dp is an accessibility minimum and 32% is an aesthetic one.** You
 * cannot trade the first for the second — a calculator whose keys fall under 48dp on a tall phone has a
 * broken keypad, while a display four points above its band looks like a display. **So §4.11 line 517 is
 * being corrected, and this function is where the correction is visible**: above about 701dp of block the
 * panel takes the surplus, and the band does not decide how tall it is allowed to be.
 *
 * **This is also why the scientific block's row count left this signature.** The function used to take
 * `scientificRows` and subtract the block's height so that Basic's panel would not be handed the space
 * Scientific's keys were using. **There is one keypad now**, so the second term is always zero and a
 * parameter that can only be zero is the shape this project treats as worse than an absent feature. The
 * block's rows are not lost; `ScientificKeys` still publishes them and Task 5's panel draws them.
 *
 * ## The chip strip's term
 *
 * **When the caller draws the scientific chip strip between the display and the keypad, its
 * measured height and the extra `sectionGap` it adds are spent here before the panel is paid** —
 * the strip is an unweighted child of the same weighted column, so its height comes out of the
 * same block either way, and a budget that ignored it would hand the panel 60dp that belongs to
 * the strip and let the keypad fall below its floor on a short screen. The term is the *measured*
 * height rather than the strip's nominal token, so a caller that passes no strip (the gallery
 * previews) spends nothing and the two-gap arithmetic below is unchanged: the strip's presence,
 * not its token, is what enters the formula.
 *
 * ## The one figure here that is not a measurement
 *
 * **The toolbar is 48dp because its three `AION_ICON_BUTTON_SIZE` controls are**, which
 * `SampleChrome.Toolbar` argues is satisfied by construction rather than by a fourth number; reading it
 * off the tallest child would mean an `onSizeChanged` on a row whose height cannot differ.
 */
internal fun displayHeightBudget(blockHeight: Dp, chipStripHeight: Dp = 0.dp): Dp {
    val rows = KeypadKeys.ROWS.size
    val strip = if (chipStripHeight > 0.dp) chipStripHeight else 0.dp
    val gaps = AionSpacing.sectionGap * if (strip > 0.dp) 3 else 2
    val forKeys = blockHeight - AION_ICON_BUTTON_SIZE - gaps - strip
    val capped = AionSpacing.keyHeightMax * rows + AionSpacing.keyGap * (rows - 1)
    return forKeys - minOf(forKeys, capped)
}
