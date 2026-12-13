package com.aion.calculator.designsystem

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.AION_PANEL_TRAVEL
import com.aion.calculator.designsystem.components.KeyGridPopupContent
import com.aion.calculator.designsystem.components.KeyRole
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.KeypadTables
import com.aion.calculator.designsystem.components.panelEnterSpec
import com.aion.calculator.designsystem.components.panelHeightFor
import com.aion.calculator.designsystem.components.panelExitSpec
import com.aion.calculator.designsystem.components.panelPresentation
import com.aion.calculator.designsystem.components.rowWeight
import com.aion.calculator.designsystem.token.AionSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pure helpers `KeyGridPopup` is built from, and **nothing about the panel it draws.**
 *
 * ## What this file can reach, and the list is short on purpose
 *
 * **Two things are pure in that component and both are read below:** what the panel looks like at a
 * point in its transition ([panelPresentation]), and which specs drive it in each direction
 * ([panelEnterSpec], [panelExitSpec]). **Everything else about the component is a `@Composable`**, and
 * this module has `junit` and no `ui-test` and may not add one, so the fill, the hairline, the
 * animation, the position, the bottom-inset compensation and whether a panel one row shorter reads
 * well are held by KDoc and by a device and by nothing else.
 *
 * **It used to read three, and the third is the `emptyCellsIn` this task deleted** — the panel's first
 * row left an empty cell for three tasks and `10ˣ` fills it, so the helper, the `columns` parameter that
 * drove it and `AION_PANEL_COLUMNS` are all gone. **What replaced them is the first two tests here**,
 * which hold every row of every block at exactly four columns wide: a short row is now a failing
 * assertion rather than a hole at the trailing end of one row.
 *
 * ## The source-reading test that was declined, and the one that was added after it
 *
 * **This module has the instrument and two precedents for it** — `SourceCode.codeOf`, and
 * `ShiftAnnouncementTest` and `AngleStateTest` before it — and it declined to read `KeyGridPopup.kt`'s
 * own text to assert that it paints `bgMatte`, draws the shared hairline, applies the bottom inset and
 * keeps the panel composed through its exit. **That refusal still stands, because every one of those is
 * a claim about a rendering and not one of them is one.**
 *
 * **One assertion was added after a device, and it is the exception that proves the rule.** The scrim
 * carried a `clickable`, it filled the caller's keypad box, and it therefore took every press aimed at a
 * key underneath it: the calculator was dead while a panel was open and no suite in this project could
 * see it. **The claim that closes that is not a rendering claim.** It is about which modifiers are in a
 * chain, which is a fact about the source text and not about a picture, and the text either names
 * `clickable` or it does not. **The failure mode of a grep is that it is silent on an edit to
 * behaviour, and this particular behaviour is the text.**
 *
 * **What that assertion still cannot say is the half a person would care about**, and the test says so
 * where it is written: whether a press on a key reaches the key is a property of Compose's hit-test
 * order over the tree, and **the tree is not this file's text.** The device item from Task 5 is a device
 * item still.
 */
class KeyGridPopupTest {

    /**
     * Every row of the panel is **four keys wide in both layers**, and the fourth cell of the bracket
     * row is a key rather than a hole.
     *
     * ## The defect this is written against, and it is now closed
     *
     * **Task 4's rows were `2nd` `(` `)` over three rows of four.** `KeyBlock` weights a cell by
     * `key.columns`, so three one-column cells in a four-column row divide it three ways and **each of
     * them renders a third wider than every key beneath it** — a first row of three wide blocks sitting
     * on a grid of even keys, which is invisible in a diff and obvious on a device. Task 4 asserted
     * `rowWeight == 3`, set no span, and recorded that the picture was Task 5's to look at; **Task 5
     * settled it by padding the row with an empty cell and giving `KeyBlock` a declared grid width.**
     *
     * **`10ˣ` fills that cell, so the padding pass, the `columns` parameter and `emptyCellsIn` are all
     * deleted** — see `KeySpec.kt` for that argument and for what replaced the guard. **This test is
     * what replaced it: a short row is now a failing assertion rather than a hole at the trailing end
     * of one row**, and the "span was rejected for a second reason" argument in the old KDoc — that a
     * `2nd` spanning two columns can only be had from `copy(columns = 2)`, which is an equal copy, and
     * would have cost this module's provenance guard — is why the cell took a real key rather than a
     * wider one.
     *
     * **Both layers are walked, because both are four rows of four and a defect in either would be a
     * defect the other could not see.**
     */
    @Test
    fun `every row of the panel is four keys wide in both layers`() {
        for (secondActive in listOf(false, true)) {
            val rows = KeyGridPopupContent.rows(secondActive)
            for ((index, row) in rows.withIndex()) {
                assertEquals(
                    "panel row $index with 2nd $secondActive is ${rowWeight(row)} wide, and a row that " +
                        "is not four wide either renders its keys a third too wide or leaves a hole",
                    4,
                    rowWeight(row),
                )
                assertEquals(
                    "panel row $index with 2nd $secondActive is four keys as well as four columns wide",
                    4,
                    row.size,
                )
            }
            // Every key one column wide, which is what makes every row the same size. A span left over
            // from the shape this replaced would satisfy the sums above and fail here.
            val spanned = rows.flatten().filter { it.columns != 1 }
            assertEquals(
                "every key in the panel is one column wide with 2nd $secondActive, and these are not: " +
                    "${spanned.map { it.label }}",
                emptyList<KeySpec>(),
                spanned,
            )
            }
        assertEquals(
            "the base layer's bracket row ends in a real key rather than the hole this whole arrangement " +
                "used to pad",
            "10ˣ",
            KeyGridPopupContent.rows(secondActive = false).first().last().label,
        )
        assertEquals(
            "and with 2nd latched the same row ends in csc, so the second layer fills its bracket row " +
                "with functions rather than leaving the base layer's key behind",
            "csc",
            KeyGridPopupContent.rows(secondActive = true).first().last().label,
        )
        // And the claim that this is *the same grid* is made against the keypad rather than asserted
        // about the panel alone: the panel is drawn over the keypad, and every row of the keypad sums
        // to the same four.
        for (row in KeypadTables.basic) {
            assertEquals(
                "a keypad row is already four wide, so every cell edge in the panel lands on a column " +
                    "the keypad also uses",
                4,
                rowWeight(row),
            )
        }
    }

    /**
     * **Every row of every block in this module is exactly four wide**, which is the guard that replaced
     * the deleted padding pass.
     *
     * **Asserted over the published tables rather than against literals**, for the reason the whole
     * module argues for: a row list written out here is a second copy that can be edited without the
     * tables noticing. The keypad's `0` spans two columns and its bottom row still sums to four, so the
     * *sum* rather than the length is the figure that says the row is full — and the second layer's
     * fourth row is the row a "three rows of four" assumption would have had no cell for at all.
     *
     * **A row that is over the grid is caught here and would not have been caught by the padding pass,
     * which clamped to zero.** `emptyCellsIn` reported "no empty cells" for an overflowing row and
     * nothing else; this reports the weight itself, so `columns = 5` on one key is a failing number
     * rather than a silently ignored one.
     */
    @Test
    fun `every row of every block is exactly four wide, and an overflowing row is caught`() {
        val blocks = listOf(
            "the keypad" to KeypadTables.basic,
            "the base layer" to KeypadTables.scientific(secondActive = false),
            "the second layer" to KeypadTables.scientific(secondActive = true),
        )
        for ((where, rows) in blocks) {
            for ((index, row) in rows.withIndex()) {
                assertEquals(
                    "$where row $index must divide its width into exactly four",
                    4,
                    rowWeight(row),
                )
            }
        }
        assertEquals(
            "a key wider than the grid used to be padded to nothing and drew nothing about itself",
            5,
            rowWeight(listOf(KeySpec("x", "a key wider than the grid", KeyRole.FUNCTION, columns = 5))),
        )
    }

    /**
     * **Reduced motion removes the travel and never the surface**, which is §4.3's rule and the one
     * requirement in this task most easily written backwards.
     *
     * **The two properties are asserted together because the failure mode is a gate on both.** An
     * implementation that read the flag once for the pair — `if (motion) alpha = progress` — passes an
     * assertion about the travel and leaves a user who has asked for less motion pressing `f(x)` and
     * getting no panel at all. **Asserting that the alpha still reaches 1 with motion off is the half
     * that catches it**, and asserting the offset is zero is the half that catches the other mistake: a
     * panel that fades in from 12dp below is still moving, however short the movement is.
     *
     * **The nine intermediate fractions are walked rather than the two ends alone**, so the guarantee is
     * a statement about the whole transition and not about a frame. A reverse pair — a flag that only
     * bit at 0f and 1f — would satisfy an endpoints-only test.
     *
     * **[AION_PANEL_TRAVEL] is held to being a real distance and to nothing else, on purpose.** It is
     * the one measurement in this file that is a decision rather than a rule: the motion guidance's
     * 10-15px band is written in nominal-density pixels and a `Dp` is not comparable to it, so there is
     * no authority here to hold a figure against.
     *
     * **What this does not prove: that a device honours the flag.** The flag is
     * `ValueAnimator.areAnimatorsEnabled()` behind `motionEnabled`, and it is read here as a `Boolean`,
     * which is the half that lives in a value. **The composition that reads the other half — `snap()`
     * inside a `LaunchedEffect`, so that reduced motion removes the animation rather than only the
     * travel — is not reachable from this module, and there is no `ui-test` to reach it with.**
     */
    @Test
    fun `reduced motion removes the panel's travel and not the panel`() {
        val arrived = panelPresentation(progress = 1f, motion = true)
        assertEquals("a fully arrived panel is fully opaque", 1f, arrived.alpha, 0f)
        assertEquals(
            "and it is at rest, which is the same end of the transition its opacity is at",
            0.dp,
            arrived.offset,
        )

        val starting = panelPresentation(progress = 0f, motion = true)
        assertEquals("a panel at the start of its transition is invisible", 0f, starting.alpha, 0f)
        assertEquals(
            "and it is the whole travel from rest, which is the second of the two properties",
            AION_PANEL_TRAVEL,
            starting.offset,
        )
        assertTrue(
            "the travel is a real distance rather than a zero nobody would notice, and it is " +
                "${AION_PANEL_TRAVEL}",
            AION_PANEL_TRAVEL > 0.dp,
        )

        val half = panelPresentation(progress = 0.5f, motion = true)
        assertEquals("half way is half way for the opacity too", 0.5f, half.alpha, 1e-6f)
        assertEquals(
            "and half the travel back, because the two properties share one fraction",
            AION_PANEL_TRAVEL / 2,
            half.offset,
        )

        val still = panelPresentation(progress = 1f, motion = false)
        assertEquals(
            "**with motion off the panel is still fully drawn.** §4.3 removes the animation and not the " +
                "treatment, and a gate on the alpha would leave a reduced-motion user pressing f(x) and " +
                "getting nothing at all.",
            1f,
            still.alpha,
            0f,
        )
        assertEquals(
            "and it does not travel: the one property reduced motion withdraws is the movement",
            0.dp,
            still.offset,
        )
        for (step in 1..9) {
            val fraction = step / 10f
            assertEquals(
                "at $fraction the panel is exactly as opaque with motion off as it is with it",
                panelPresentation(fraction, motion = true).alpha,
                panelPresentation(fraction, motion = false).alpha,
                0f,
            )
            assertEquals(
                "and at $fraction it is already at rest, so the guarantee is not a statement about the " +
                    "two ends of the transition alone",
                0.dp,
                panelPresentation(fraction, motion = false).offset,
            )
        }
    }

    /**
     * A fraction outside `0f..1f` is clamped rather than extrapolated, **and the two directions clamp
     * to opposite ends** — so each side is compared against the end it belongs to.
     *
     * **Past 1 the panel would sit above its rest position and read as a bounce**, and no easing in this
     * module asks for one; it settles at 1, which is fully arrived and at rest. **Below 0 it would be
     * pushed further off the screen** rather than stopped at the edge, and it settles at 0 — invisible,
     * and a whole travel away rather than beyond it. That is `pressFillFor`'s clamp argued for the same
     * reason and `ErrorShake`'s argued one level up, and it is why the clamp lives in the value that
     * computes the drawing rather than in a spec's guarantees.
     *
     * **The comparison is against the value at the end, not against a second copy of its numbers**,
     * because that is what "clamped" means: an out-of-range fraction produces the *same* panel as the
     * end it ran past. **And the two ends are pinned absolutely before that, so the equality cannot be
     * satisfied by both ends being the same value** — a comparison between two derived values is
     * vacuous if the values agree, which is the mistake `SourceCode.productionSources` refuses to make
     * with an empty list.
     *
     * **This test went red twice on the run that wrote it, both times on the negative side.** The first
     * draft asserted 1f for all four out-of-range fractions, which is wrong for anything below zero —
     * `-0.5f` is not past the end of the transition, it is before the start of it. The second assumed
     * the offset clamps to rest at both ends, when a panel at progress 0 is a whole travel *away* from
     * rest, not at it. **Both were the test being wrong rather than the clamp, and both are the reason
     * the halves are asserted as pairs now.**
     */
    @Test
    fun `a fraction outside the transition is clamped rather than extrapolated`() {
        val atRest = panelPresentation(progress = 1f, motion = true)
        val offScreen = panelPresentation(progress = 0f, motion = true)
        assertEquals("the two ends are not the same panel", false, atRest == offScreen)
        assertEquals("a fully arrived panel is opaque", 1f, atRest.alpha, 0f)
        assertEquals("and at rest", 0.dp, atRest.offset)
        assertEquals("a panel at the start is invisible", 0f, offScreen.alpha, 0f)
        assertEquals("and the whole travel from rest", AION_PANEL_TRAVEL, offScreen.offset)

        for (overshoot in listOf(1.25f, 2f)) {
            assertEquals(
                "a fraction of $overshoot is past the end and should draw the panel exactly as progress " +
                    "1 does",
                atRest,
                panelPresentation(progress = overshoot, motion = true),
            )
        }
        for (undershoot in listOf(-0.5f, -3f)) {
            assertEquals(
                "a fraction of $undershoot is before the start and should draw the panel exactly as " +
                    "progress 0 does — a whole travel below the screen, and not further",
                offScreen,
                panelPresentation(progress = undershoot, motion = true),
            )
        }
    }

    /**
     * The panel arrives at 200ms decelerating and leaves at 140ms accelerating, and **the directions
     * are asserted rather than the names.**
     *
     * ## Why the easing is sampled instead of compared by name
     *
     * **A duration test cannot see a swapped easing, and `AionMotionTest` says so in as many words
     * about the error shake.** With both tokens at 200ms the suite would be green and the panel would
     * accelerate into the screen and decelerate out of it, which is the exact inverse of what it should
     * feel like. **So the assertion is the curve's own behaviour at its midpoint:** a decelerating
     * easing is *ahead* of the diagonal half way through, because it started fast, and an accelerating
     * one is *behind* it.
     *
     * **The measured figures come from the artifact's own curves** — `FastOutSlowInEasing` is
     * cubic-bezier(0.4, 0, 0.2, 1) and `FastOutLinearInEasing` is cubic-bezier(0.4, 0, 1, 1), read out of
     * animation-core 1.7.6's `Easing.kt` — and they are **0.776 and 0.325 at 0.5.** The gap is nearly
     * half the whole scale, so this is not a hairline tolerance either: a component that reached for
     * the wrong curve would be caught with room to spare.
     *
     * **The names are asserted as well, and for a reason that is not tidiness.** Compose's
     * `FastOutLinearInEasing` reads like the opposite of what it is — its own KDoc says "elements
     * **exiting** a screen use acceleration easing, where they **start at rest and end at peak
     * velocity**" — so the second `assertSame` is what stops a future reader "correcting" it to the
     * easing whose name matches the intent.
     *
     * ## The asymmetry, as an ordering
     *
     * **Enter longer than exit, asserted as a relation rather than as two independent ceilings**, for
     * the reason `AionMotionTest` gives the press pair: a future edit that raised the exit to 300ms, or
     * dropped the entrance to 120ms, would still pass the 450ms ceiling and both would be wrong.
     * **Ruling 4's reason is that a user is looking at what appeared and has no idea yet whether it is
     * what they asked for, while a departure is committed the moment it starts.**
     */
    @Test
    fun `the panel arrives decelerating and leaves accelerating, and the entrance is the longer`() {
        val midpoint = 0.5f
        assertEquals(
            "the entrance is design spec Ruling 4's own 200ms",
            200,
            panelEnterSpec().durationMillis,
        )
        assertEquals("and the exit is its 140ms", 140, panelExitSpec().durationMillis)
        assertTrue(
            "the entrance runs 200ms against the exit's 140ms, and an entrance at least as long as its " +
                "exit means a user spends no longer watching it leave than they watched it arrive",
            panelEnterSpec().durationMillis > panelExitSpec().durationMillis,
        )

        assertSame(
            "the entrance is Compose's FastOutSlowInEasing, whose own KDoc says elements 'speed up " +
                "quickly and slow down gradually' — arriving fast and settling is what reads as appearing",
            FastOutSlowInEasing,
            panelEnterSpec().easing,
        )
        assertSame(
            "and the exit is FastOutLinearInEasing, whose name reads like the opposite of what it is: " +
                "its KDoc says elements 'exiting a screen use acceleration easing'. Do not correct it.",
            FastOutLinearInEasing,
            panelExitSpec().easing,
        )

        val enterHalf = panelEnterSpec().easing.transform(midpoint)
        val exitHalf = panelExitSpec().easing.transform(midpoint)
        assertTrue(
            "the entrance's easing is decelerating, so at the midpoint it is ahead of the diagonal (it " +
                "was $enterHalf at 0.5); an accelerating curve would be behind it, and the panel would " +
                "arrive by slowing down rather than by settling",
            enterHalf > midpoint,
        )
        assertTrue(
            "the exit's easing is accelerating, so at the midpoint it is behind the diagonal (it was " +
                "$exitHalf at 0.5); leaving is committed, and a decelerated exit is still visibly on " +
                "screen when the user has started reading the keypad underneath it",
            exitHalf < midpoint,
        )
    }

    /**
     * A panel key clears §4.10's 48dp floor, and this is [ControlsTest]'s arithmetic with the panel's
     * own padding taken off the width.
     *
     * **Held here rather than left to `ControlsTest` because the panel is a narrower surface than the
     * keypad is**, and that is the only reason it could be a different number. The panel's grid is
     * **four columns wide** — the keypad's own count, which is what keeps every cell edge in the panel on
     * a column the keypad uses — and the tokens below decide a panel key's width, and nothing in this
     * module can measure a composable, so the arithmetic is written out here as it is there, against
     * the same narrowest viewport. **The figure four is asserted from the table rather than from a
     * deleted constant**, which is the same claim `rowWeight` gives and is the one that cannot go stale
     * with the shape.
     *
     * **The figure is the panel's, not the keypad's: `keyGap` comes off each side for the panel's own
     * padding before the columns divide what is left.** That is the step `ControlsTest`'s expression does
     * not take, and it is the reason this is a second assertion and not a restatement of that one.
     */
    @Test
    fun `a panel key clears the 48dp touch target on the narrowest phone viewport`() {
        val inside = NARROWEST_PHONE_WIDTH_DP.dp -
            AionSpacing.screenH * 2 -
            AionSpacing.keyGap * 2
        val columns = KeyGridPopupContent.rows(secondActive = false).first().sumOf { it.columns }
        assertEquals("the panel's grid is four columns, which is the keypad's own count", 4, columns)
        val keyWidth = (inside - AionSpacing.keyGap * (columns - 1)) / columns
        assertTrue(
            "a panel key is ${keyWidth.value}dp wide at ${NARROWEST_PHONE_WIDTH_DP}dp, below §4.10's " +
                "48dp — and this is narrower than the keypad's own figure because the panel spends a " +
                "keyGap on padding at each side",
            keyWidth >= 48.dp,
        )
        assertTrue(
            "and ${AionSpacing.keyHeight.value}dp tall, which is the height floor every key in this " +
                "project already carries",
            AionSpacing.keyHeight >= 48.dp,
        )
    }

    /**
     * **This component holds no press target at all, and the dismissal lives on the box that owns the
     * keys.** This is the one source-reading assertion in a file that has said for four tasks that it
     * has none, and the paragraphs below are why that is not a reversal.
     *
     * **The scrim carried a `clickable`, it filled the box the caller offers, which is the keypad's
     * region, and the whole calculator went dead while a panel was open:** every press aimed at a key
     * was taken by the scrim, which dismissed and consumed it. **Nothing in any JVM suite saw that**,
     * which is the claim this file's KDoc has been making since Task 5 and which a person has now
     * confirmed the expensive way.
     *
     * **The claim is about which modifiers are in a chain, and that is a fact about the source rather
     * than about a picture.** Every other thing this file declines to read is a rendering: the fill, the
     * hairline, the travel, the position, the inset. **A grep cannot tell whether a panel looks right,
     * and it can tell exactly whether this component can swallow a press.** The failure mode of a grep
     * is that it is silent on an edit to behaviour, and this behaviour is the text.
     *
     * **The negative half carries the defect, and three spellings are named** because a `pointerInput`
     * swallows a press as effectively as a `clickable` and is the other way to write one. **The positive
     * half is on the layout's file**, because that is where the dismissal now is, and a panel with no
     * press target and no dismissal on the caller is a panel that cannot be closed.
     *
     * **What this does not prove, and it is the half a person would care about:** that a press on a key
     * reaches the key. Compose's hit-test order is what makes the arrangement work, and the tree is not
     * this file's text. **A device is still the only thing that can say the calculator is alive.**
     */
    @Test
    fun `the panel holds no press target, and the dismissal is the box that owns the keys`() {
        val panel = SourceCode.codeOf(SourceCode.named("KeyGridPopup.kt"))
        for (press in listOf("clickable(", "pointerInput(", "combinedClickable")) {
            assertTrue(
                "KeyGridPopup.kt must not contain `$press`. The panel is offered the caller's keypad box " +
                    "as a sibling above the keys, so any press target in here takes every press aimed at " +
                    "a key underneath it, and a scrim that both draws over the keys and handles presses " +
                    "can only ever be one of the two jobs. The dismissal is CalculatorLayoutSample's " +
                    "onDismiss, on the box whose children are the keys.",
                !panel.contains(press),
            )
        }

        val layout = SourceCode.codeOf(SourceCode.named("CalculatorLayoutSample.kt"))
        assertTrue(
            "CalculatorLayoutSample.kt must carry the dismissal itself, on the box that wraps the keypad: " +
                "that box is the only node in the tree tested after the keys, and a panel with no press " +
                "target and no dismissal on the caller is a panel that cannot be closed",
            layout.contains("onDismiss"),
        )
        assertTrue(
            "and it must reach it through a press, which is the only thing on that box that can answer a " +
                "press no key claimed",
            layout.contains("clickable("),
        )
    }

    /**
     * The panel's rows share its capped height, and the panel takes no bottom inset of its own.
     *
     * **Both halves are the fix for a device failure, and the earlier shape (fixed rows, inset
     * retained) is what produced it.** The panel is offered the keypad region's box, which
     * already sits above the tab bar and the navigation inset — so the bottom inset was
     * subtracted twice, and a `Column` measuring fixed rows in order gave the first three their
     * full height and left the fourth a sliver. Weighted rows divide whatever height the box
     * offers, so a shortage lands on every row alike; the height is capped at nominal
     * ([panelHeightFor]) so a tall box never stretches the panel past the size its long labels
     * (`arccosh`, `arctanh`) were drawn for either — source-read, like the press-target
     * assertion above, with the cap's arithmetic asserted as a value.
     */
    @Test
    fun `the panel's rows share its nominal height and the panel takes no bottom inset`() {
        val panel = SourceCode.codeOf(SourceCode.named("KeyGridPopup.kt"))
        assertTrue(
            "the panel block must be asked to grow its rows, or a box a few dp short of nominal " +
                "leaves the last row whatever the rows above it did not take",
            panel.contains("growRows = true"),
        )
        assertTrue(
            "the panel column must be capped at its nominal height rather than a fraction of the box",
            panel.contains("heightIn(max = panelHeightFor("),
        )
        assertTrue(
            "and it must not subtract the bottom inset a second time: the box it is offered " +
                "already sits above the tab bar and the navigation inset",
            !panel.contains("windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom))"),
        )
        assertEquals(
            "four rows at the floor, three gaps between them and the panel's padding on both ends",
            318.dp,
            panelHeightFor(4),
        )
        assertEquals(
            AionSpacing.keyHeight * 4 + AionSpacing.keyGap * 5,
            panelHeightFor(4),
        )
    }

    private companion object {
        /**
         * The narrowest viewport in dp Android ships a phone at.
         *
         * **Carried from `ControlsTest` rather than chosen again here**, for that file's reason: it is a
         * fact about devices rather than a token this module owns, and two figures for it in two test
         * files are two answers to one question.
         */
        const val NARROWEST_PHONE_WIDTH_DP = 320
    }
}
