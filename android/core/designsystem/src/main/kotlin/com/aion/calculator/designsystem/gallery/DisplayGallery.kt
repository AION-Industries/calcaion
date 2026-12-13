package com.aion.calculator.designsystem.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.CalculatorDisplay
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

// ---- gallery furniture, deliberately not design tokens -----------------------------------------
// These size the preview's own panels. They are not part of the design and nothing in `token/` may
// read them; the panel a display gets on a screen is the caller's, which is the first thing this
// gallery is for. The arithmetic that puts these five widths on five different ladder steps is in
// the KDoc below, with every number in it checkable by hand.
//
// **Narrowest first, so reading down the frame is reading the ladder descending.** The monotonicity
// this file is checking is Task 14's: narrowing the width never moves the ladder *backwards*, so a
// reader should never have to reason about the opposite direction to check it.
private val LadderWidths = listOf(360.dp, 325.dp, 280.dp, 245.dp, 210.dp)

/** The step each of [LadderWidths] is built to land on, in the same order. See the KDoc. */
private val LadderSteps = listOf(56, 48, 40, 34, 28)

/** The width the length sweep holds still, chosen because four of the five steps are visible in it. */
private val SweepWidth = 245.dp

/**
 * Exactly [n] digits, and no punctuation.
 *
 * **Digits only is the load-bearing part of the choice**: a comma is narrower than a tabular figure,
 * so a string of digits has exactly one unknown in its width — the advance — and a string of digits
 * and separators has two. Every number in the KDoc is therefore tight for these strings rather than
 * an upper bound loose in an uncontrolled direction.
 *
 * **It is a function and not a constant because `take` clamps.** An earlier version seeded the
 * length sweep from a nine-digit string and reached for `.take(11)`, which returns all nine — so the
 * fourth and fifth panels were the same string, both at 34sp, while the fifth was captioned 28sp. A
 * frame disagreeing with its own caption is the defect this file says its captions exist to catch,
 * and the diagnostic was the thing that was wrong. `0 until n` cannot produce fewer than *n*
 * characters, so the property the arithmetic needs is a property of this function's body and is
 * visible in one line, rather than something a reader has to remember about `String.take`.
 */
private fun digits(n: Int): String = (0 until n).joinToString("") { (it % 10).toString() }

/** The width sweep's seed. Nine digits is load-bearing for the KDoc's tables; see [digits]. */
private val LADDER_RESULT = digits(9)

/**
 * Digit counts for the length sweep, and the step each is expected to take: 3, 5, 7, 9, 11 digits.
 *
 * The eleven is the bottom of the ladder and it is the reason this section exists — a string that
 * cannot fit even at 28sp is the case that ellipsises. **The counts go through [digits], so eleven
 * is eleven.**
 */
private val SweepLengths = listOf(3 to 56, 5 to 56, 7 to 48, 9 to 34, 11 to 28)

private const val EXPRESSION = "12 + 7 × 3 = 33"

/**
 * The display, and the only view of the shrink ladder there is. **It has never been rendered.**
 *
 * `ui-tooling` reached this module two commits ago and this is the first preview that needs it, so
 * this frame may be the first thing in the project anyone has actually looked at. Nothing below is
 * a claim about how it looks; every line that says what to check is a question.
 *
 * ## The arithmetic, because "five steps" is a claim about width
 *
 * A width sweep does not traverse the ladder by accident, and the first version of this file proved
 * it: its sample string carried enough digits and separators that 40sp alone needed more than the
 * widest content width the frame provides, so 40, 48 and 56sp were unreachable at *any* width this
 * preview can show. Spec §9 requires "the result at every auto-shrink step", so the widths below are
 * derived rather than chosen, and every input is a number a reader can check.
 *
 * - **String length: 9 digits** — [LADDER_RESULT], digits only (see [digits]).
 * - **Tracking: `−0.02em`**, which is the `result` style's own `letterSpacingEm`. It is a length, so
 *   it comes off the advance rather than multiplying the string: a string of *n* digits at *S* sp
 *   measures **`n × S × (a − 0.02)` dp**, where `a` is the `tnum` digit advance in em.
 *   `SpanStyle`'s own KDoc calls `letterSpacing` the space "to add between each letter"
 *   (`SpanStyle.kt:74`), which would make the last character unspaced and the model `na − (n−1)×0.02`.
 *   **The two forms differ by exactly one tracking unit** — 1.12dp at 56sp on this string — and the
 *   per-character form is the one published below. The difference is well inside the window and is
 *   recorded here rather than assumed away.
 * - **Widest step's requirement: `9 × 56 × (a − 0.02)` = 504a − 10.08 dp — 292.32dp at `a = 0.6`.**
 *   That is the figure the widest panel below has to clear, and it is why the seed had to lose its
 *   separators and most of its digits: the first version's string needed a width this frame cannot
 *   show even on a tablet.
 * - **Content width: panel width − 2 × `sectionGap` = panel − 40dp**, because `onSizeChanged` sits
 *   after the padding and measures the inside of it. **So a change to `AionSpacing.sectionGap`
 *   invalidates every table in this comment** and the panels will have to be re-derived; the frame's
 *   own captions compute the content width from the token rather than repeating the figure, so they
 *   will keep telling the truth while this comment stops being true.
 * - **Frame: 420dp**, less `2 × screenH` (18dp) = **384dp** of usable width, so the widest panel
 *   below (360dp) fits with 24dp to spare.
 *
 * At the design advance **`a = 0.6em`** the nine-digit string measures:

 * | step | 56sp | 48sp | 40sp | 34sp | 28sp |
 * |---|---|---|---|---|---|
 * | width (dp) | 292.32 | 250.56 | 208.80 | 177.48 | 146.16 |

 * and each panel below is the width that takes exactly one of those, refusing the one above:

 * | panel | content | takes | refuses |
 * |---|---|---|---|
 * | 360dp | 320dp | 56sp (292.32) | — nothing larger exists |
 * | 325dp | 285dp | 48sp (250.56) | 56sp at 292.32 |
 * | 280dp | 240dp | 40sp (208.80) | 48sp at 250.56 |
 * | 245dp | 205dp | 34sp (177.48) | 40sp at 208.80 |
 * | 210dp | 170dp | 28sp (146.16) | 34sp at 177.48 |
 *
 * Each panel's own band on `a`, from the same two inequalities — `content ≥ n × own × (a − 0.02)` and
 * `content < n × previous × (a − 0.02)` — and the intersection of all five:
 *
 * | panel | band on `a` |
 * |---|---|
 * | 360dp | `a ≤ 0.6549` |
 * | 325dp | `0.5855 < a ≤ 0.6797` |
 * | 280dp | `0.5756 < a ≤ 0.6867` |
 * | 245dp | `0.5894 < a ≤ 0.6899` |
 * | 210dp | `0.5756 < a ≤ 0.6946` |
 *
 * **The advance is an assumption, and the assumption has a window: all five panels land as above for
 * `0.589em ≤ a ≤ 0.655em`.** That window is narrow and it is the ladder's own doing, not this file's:
 * a panel can only claim the band between one step's width and the next, and the top two steps are
 * only 56/48 = 1.17 apart, so no arrangement of panel widths can make a single step conditional on
 * less than about ±8% of the advance. **If the real `tnum` advance is outside that window, every
 * caption in the ladder frame is one step out and that is the first thing to check** — the captions
 * are there to be checked against, which is why each one names the step it claims rather than only
 * its width. Nothing in this repository has rendered a glyph, so the number is a stated assumption
 * and not a measurement.
 *
 * ## The length sweep
 *
 * The same panel (245dp, 205dp of content) with [digits] of 3, 5, 7, 9 and 11 characters, which at
 * `a = 0.6` take 56, 56, 48, 34 and 28sp. **It shows four of the five steps, not five: 40sp is
 * skipped**, because at 205dp of content a seven-digit string is already past 40sp and a nine-digit
 * one is past 34sp. The width sweep above is the one that reaches all five, and this one exists for
 * the other half of the claim — that a longer result never gets *bigger*. **The eleven is the bottom
 * of the ladder**: 11 × 34 × 0.58 = 216.92 > 205, so 34sp is refused, and 11 × 28 × 0.58 = 178.64
 * ≤ 205, so 28sp is taken and the panel is full at the only step that fits it.
 *
 * **It is a vertical stack and Plan 4's brief asked for a row.** Five panels side by side in 384dp
 * is 70dp each, at which every one of them is at the bottom of the ladder and the section shows
 * nothing. Stacking them is the same comparison with the numbers worth looking at, **and the stack is
 * what lets this section hold the width still at [SweepWidth] — the width being constant is the whole
 * point of it, since the length is the only variable.** The same arithmetic that made a row a bad
 * idea is the arithmetic that made the first version's *width* sweep useless, and only one of the two
 * was noticed at the time.
 *
 * ## What to look for
 *
 * 1. **The five figures, top to bottom.** They must get *smaller* down the frame and each must be
 *    one of the five sizes, never a size in between — the intermediate sizes a spring passes through
 *    are not what a settled panel shows. A figure that matches the one below it has found the width
 *    at which the next step down starts.
 * 2. **Every figure against its panel's edges.** A result one step too large is the failure this
 *    component can ship, and it looks like a `…` at the left of a row with room beside it.
 * 3. **Every panel the same height.** The height floor holds the panel at the largest step's content
 *    for all five steps, so a step change must not move the panel's top or bottom edge — only the
 *    figure inside it. A panel whose height tracks its figure is the defect that floor prevents, and
 *    it is visible here for the first time because these panels are stacked and directly comparable.
 * 4. **The `tnum` on the expression line of every panel.** A run of digits must not jitter. The
 *    expression line is tappable and keeps Material's ripple, unlike a key, and neither the ripple
 *    nor the tap can be seen in a static preview — a preview composes with no finger down.
 *
 * **What this frame cannot show is the animation, and the reason is structural.** The size change is
 * a spring from the old step to the new one, and a preview composes once with no prior frame, so
 * `animateFloatAsState` settles on its target immediately and every panel here is at rest. The
 * intermediate sizes are the ones a user actually sees, and no static preview can hold one.
 *
 * `bg.base` is painted outside [AuroraBackground], as in `GlassGallery` and `KeyGallery`, so a
 * `TRANSLUCENT` panel is composited over the theme's own backdrop exactly as it will be on a
 * screen. The 20% tier blurs nothing and blooms nothing, so the display reads the aurora sharp
 * through a 6% white fill and a 9% hairline — the whole of what the 20% share is.
 */
@Preview(name = "Display · ladder · dark", showBackground = true, widthDp = 420, heightDp = 1000)
@Composable
fun DisplayLadderDark() = DisplayLadder(ThemeMode.DARK)

@Preview(name = "Display · ladder · light", showBackground = true, widthDp = 420, heightDp = 1000)
@Composable
fun DisplayLadderLight() = DisplayLadder(ThemeMode.LIGHT)

@Preview(name = "Display · lengths · dark", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun DisplayLengthsDark() = DisplayLengths(ThemeMode.DARK)

@Preview(name = "Display · lengths · light", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun DisplayLengthsLight() = DisplayLengths(ThemeMode.LIGHT)

@Composable
private fun DisplayLadder(mode: ThemeMode) = DisplayFrame(mode) {
    Heading("One result, five widths")
    Note("$LADDER_RESULT · ${LADDER_RESULT.length} digits · steps assume a 0.6em advance")
    for (i in LadderWidths.indices) {
        Panel(width = LadderWidths[i], result = LADDER_RESULT, step = LadderSteps[i])
    }
}

@Composable
private fun DisplayLengths(mode: ThemeMode) = DisplayFrame(mode) {
    Heading("Five lengths, one width")
    // Computed from the token rather than typed, so this caption keeps telling the truth if
    // `sectionGap` moves. The tables in the KDoc will not, and that is what the warning is for.
    val content = SweepWidth.value - 2 * AionSpacing.sectionGap.value
    Note("${SweepWidth.value}dp panel · ${content}dp content · 0.6em advance")
    for ((count, step) in SweepLengths) {
        Panel(width = SweepWidth, result = digits(count), step = step)
    }
}

@Composable
private fun DisplayFrame(mode: ThemeMode, content: @Composable () -> Unit) {
    AionTheme(mode) {
        Box(Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * One display, captioned with the width it was given and the step that width is built to produce.
 *
 * The caption is the check. Every other claim in this file is a table, and the tables are only as
 * good as the assumption in them; a caption that names a step and a width is something a reader can
 * hold the frame against, and a frame that disagrees with its own caption is the defect this whole
 * layout of panels exists to catch.
 */
@Composable
private fun Panel(width: Dp, result: String, step: Int) {
    Column {
        Box(Modifier.width(width)) {
            CalculatorDisplay(expression = EXPRESSION, result = result, modifier = Modifier.fillMaxWidth())
        }
        Label("${width.value}dp → ${step}sp")
    }
}

@Composable
private fun Note(text: String) = Label(text, AionTheme.colors.textTertiary)

@Composable
private fun Label(text: String, color: Color = AionTheme.colors.textSecondary) = BasicText(
    // **The gallery's own labels go through the fallback like every other `Text` in the project**, and
    // the reason it is not optional here is the arrow in `Panel`'s captions: `→` (U+2192) is one of the
    // characters the display face does not have, so a gallery left out of this would be the one place
    // in the module where a mixed-face string is assembled by hand.
    text = AionTheme.typography.displayText(text, AionTypeScale.caption),
    style = styleOf(color),
    maxLines = 1,
)

@Composable
private fun Heading(text: String) = Label(
    text = text.uppercase(),
    color = AionTheme.colors.accentPrimary,
)

@Composable
private fun styleOf(color: Color): TextStyle = AionTheme.typography.caption.copy(color = color)
