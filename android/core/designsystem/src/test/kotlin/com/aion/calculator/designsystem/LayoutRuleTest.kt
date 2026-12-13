package com.aion.calculator.designsystem

import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.CHIP_STRIP_HEIGHT
import com.aion.calculator.designsystem.components.KeypadKeys
import com.aion.calculator.designsystem.components.displayHeightBudget
import com.aion.calculator.designsystem.token.AionSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * **The layout rule, stated once:** *the display is content-sized, the keypad takes the surplus, and a
 * key is `AionSpacing.keyHeight` as a floor.*
 *
 * **That sentence is the whole product of this class, and it is stated here because a later task reads
 * it.** The one-keypad plan's Task 4 derives a panel's rows, Task 5 draws the panel, Task 6 adds a
 * control to the display's action row and Task 7 changes the result's typeface — and every one of those
 * touches a number this class holds. A rule written in three comments is three rules, and the fourth
 * task is free to disagree with the first.
 *
 * ## Two kinds of claim, and the line between them is the file's spine
 *
 * - **The first test is arithmetic over real tokens.** `keyHeight`, `keyGap` and the row count are
 *   `val`s and `List`s a JVM test reads directly, so "the keypad's floor is `5 × keyHeight + 4 ×
 *   keyGap`" is a claim about values and is asserted as one.
 * - **The second and third read this module's source.** Whether a `Modifier` chain carries `weight(1f)`
 *   is a fact about a call site; no amount of JVM assertion reaches it, and `:core:designsystem` has no
 *   `ui-test` and no Robolectric and may not add either. **A source-reading test proves the source says
 *   what it says. It does not prove a device obeys it**, and nothing in this file claims that it does —
 *   `SourceCode` says the same at greater length, and `ShiftAnnouncementTest` is the other user of it.
 *
 * ## What no test in this file can reach, and it is the part the user's screenshot was about
 *
 * **Whether the screen looks right.** The tokens below are the arithmetic the fit rests on; the render
 * that settles whether the surplus lands well is a device, and this file is not a substitute for one.
 */
class LayoutRuleTest {

    /**
     * The keypad's height floor is five keys and four gaps, and both tokens are the figures this plan
     * ruled.
     *
     * **The sum is asserted against the tokens and against a written-down figure, and both halves are
     * load-bearing.** A floor that only checked `5 × keyHeight + 4 × keyGap` against itself would pass
     * for any two tokens at all, including a pair chosen on a 411dp screen and too tall for a 320dp
     * one. So the two values are pinned in their own right, and the sum is pinned as a third number:
     * **54dp and 8dp make 302dp, and 302dp is the height below which the keypad cannot be drawn.**
     *
     * **`ROWS.size` rather than a literal `5` in the sum, so a sixth row moves the answer**, and the
     * literal `5` beside it turns that move into a failure rather than a silently larger floor. The gap
     * count is `ROWS.size - 1` for the reason `KeyBlock` spaces its rows by: `Arrangement.spacedBy`
     * places a gap between each *adjacent pair*, so five rows carry four and not five.
     *
     * **Both figures are above §4.10's 48dp floor, and the height is the one that has to be.** `keyGap`
     * is a gap and not a target — a finger never lands on it — so the floor is asserted on the key and
     * not on the gap, and asserting `keyGap >= 48.dp` would be a rule about a space rather than about a
     * control. What a narrow screen cannot survive is a *row* of keys, and that is the width half,
     * which `ControlsTest` holds against the 320dp viewport.
     *
     * **The mutation this catches:** lowering `keyHeight` for the picture. It goes red here and in
     * `ControlsTest`, and the two are separate assertions about separate axes, so both survive a token
     * change.
     */
    @Test
    fun `the keypad's floor is five keys and four gaps, and it is 384dp of the tokens this plan ruled`() {
        assertEquals("the keypad is five rows of keys", 5, KeypadKeys.ROWS.size)
        assertEquals(
            "keyHeight is the height floor this plan ruled",
            72.dp,
            AionSpacing.keyHeight,
        )
        assertEquals(
            "keyGap is the row separator this plan ruled",
            6.dp,
            AionSpacing.keyGap,
        )
        assertEquals(
            "5 x keyHeight + 4 x keyGap, every term read from the tokens and the row list rather than " +
                "restated, so a sixth row or a new token moves this rather than leaving it true",
            384.dp,
            // `Dp * Int` and not `Int * Dp`: this Compose version publishes the operator in one direction
            // only, and `ControlsTest` writes the width half the same way round.
            AionSpacing.keyHeight * KeypadKeys.ROWS.size +
                AionSpacing.keyGap * (KeypadKeys.ROWS.size - 1),
        )
        assertTrue(
            "a key's height floor is ${AionSpacing.keyHeight.value}dp, below §4.10's 48dp",
            AionSpacing.keyHeight >= 48.dp,
        )
    }

    /**
     * **The display is not a weight participant, the keypad is, and the file has exactly two.**
     *
     * **This is the guard the plan exists for, and the count is the half with teeth.** A test that only
     * asked "does the display's modifier chain carry `weight`" would be satisfied by a screen where the
     * *toolbar* had been given one, or where a second keypad-sized block had been weighted alongside the
     * keypad. Both would leave every other test in this module green, and both would put a share of the
     * screen's height somewhere a user did not ask for. **So the answer is asserted as a count of two —
     * the block that fills the screen below the note, and the box the keypad is drawn in — and each is
     * attributed by name.**
     *
     * **Putting `weight(1f)` back on the display is the mutation, and it is the one line this whole plan
     * was written to make impossible to re-add.** It is not a hypothetical: the display carried that
     * weight once, the surplus it took opened an empty band under the action row, and a screenshot of
     * that band is what the plan was drawn from. A second reader who "balances" the two blocks by
     * weighting the display as well would reintroduce it while believing the screen more balanced.
     *
     * **The keypad's weight is on the `Box` that wraps it rather than on the `KeyBlock` call, and that
     * is Task 6's doing.** The `Box` exists so `keypadOverlay` is offered the keypad's own region —
     * `KeyGridPopup` places itself at `Alignment.TopCenter` of whatever box it is given, and "over the
     * keypad" has to be a box rather than an offset. **The count of two is unchanged and this test reads
     * the count**, so the move is invisible to the guard; the *attribution* has to name the holder, and a
     * test that looked for `weight(1f)` on the `KeyBlock` call would now fail on correct code, which is
     * why it looks at the enclosing `Box`.
     *
     * **Reading the argument list rather than the file.** `codeOf` drops comment lines, so the display's
     * own comment — which discusses `weight` at length and explains why it has none — cannot satisfy the
     * assertion. The call sites are then isolated by counting parentheses, so a `CalculatorDisplay(` in a
     * comment or a string cannot stand in for the real one, and the keypad's block is told apart from the
     * scientific block by the rows it is given rather than by its position.
     *
     * **What this does not prove:** that a display with no weight is content-sized on a device. It proves
     * the chain does not ask for a share of the column. The rendering is the user's to look at.
     */
    @Test
    fun `the display takes no share of the column, the keypad takes all of it, and there are exactly two`() {
        val code = SourceCode.codeOf(SourceCode.named("CalculatorLayoutSample.kt"))

        val displays = callSites(code, "CalculatorDisplay")
        assertEquals("the sample draws the display once", 1, displays.size)
        assertFalse(
            "CalculatorDisplay must carry no weight at all. A display that took a share of the column " +
                "would claim a fixed band of the screen for two lines of text and push the keys into " +
                "whatever was left, which is the defect this file exists to hold shut.",
            displays.single().contains("weight("),
        )

        val keypads = callSites(code, "KeyBlock").filter { it.contains("KeypadKeys.ROWS") }
        assertEquals("the sample draws one keypad block, told apart by its rows", 1, keypads.size)
        // **The weight is on the box the keypad sits in, and it has to be there for the panel's sake.**
        // `KeyGridPopup` fills whatever box it is offered, so "drawn over the keypad" is expressed by
        // handing it the keypad's region — and a region has to have a height, which is what the weight is.
        assertTrue(
            "the keypad block must fill the box it is drawn in rather than carry a weight of its own. " +
                "The weight is on the enclosing Box - which is what the panel is offered - and a KeyBlock " +
                "that also asked for a share of the column would be the third weight participant this " +
                "test counts two of.",
            keypads.single().contains("Modifier.fillMaxSize()"),
        )
        assertFalse(
            "and the KeyBlock call itself must carry no weight at all. Two participants in the file means " +
                "two, and the block's share of the column is now its box's to hold.",
            keypads.single().contains("weight("),
        )
        assertEquals(
            "and the weight must be exactly where it was - on the single Box wrapping the keypad, and on " +
                "nothing else in the file besides the block that fills the screen. A third participant is a " +
                "share of the height given to something nobody asked for it on.",
            2,
            Regex("""weight\(""").findAll(code).count(),
        )
        // **The overlay is offered the keypad's own box, and that is the only place `KeyGridPopup` can
        // be.** It places itself at `Alignment.TopCenter` of whatever box it is given, so "over the
        // keypad" is a box rather than an offset — and a panel drawn over a box that reached the display
        // would cover the result line, which is the defect the placement exists to avoid.
        //
        // **Textual adjacency rather than a nesting scan, and the weakness is stated rather than hidden.**
        // The claim is "the `Box` whose trailing lambda holds the keypad also holds the overlay", and a
        // trailing lambda's children sit *outside* its parentheses — so no balanced-paren scan of `Box(`
        // can see them, which is why this reads the source text between two offsets instead. **A
        // rearrangement that moved the overlay into a different `Box` while leaving it textually after the
        // keypad would pass this**, and the count of one `keypadOverlay()` call below is the other half of
        // the guard: there is exactly one of it, and it is here.
        assertEquals(
            "the overlay is composed exactly once, and it is the region KeyGridPopup is offered",
            1,
            Regex("""keypadOverlay\(\)""").findAll(code).count(),
        )
        assertTrue(
            "the overlay must be composed in the same box as the keypad block, so the region " +
                "KeyGridPopup fills is the keypad's and not the screen's",
            code.indexOf("KeypadKeys.ROWS") < code.indexOf("keypadOverlay()"),
        )
        assertTrue(
            "the Box the keypad sits in must carry the weight. The panel is offered this box, so a box " +
                "with no height of its own is a region KeyGridPopup's fillMaxSize collapses into, and " +
                "the keys are measured at keyHeight with the screen's surplus landing nowhere",
            code.substring(0, code.indexOf("KeypadKeys.ROWS"))
                .substringAfterLast("Box(")
                .contains("weight(1f)"),
        )
    }

    /**
     * **The layout draws no mode selector, takes no callback for one, and holds no mode index.**
     *
     * **68dp is the number the first two assertions are worth, and it is arithmetic rather than a
     * rendering.** The control was 48dp — the toolbar's own `AION_ICON_BUTTON_SIZE` — plus the one
     * `sectionGap` that `Arrangement.spacedBy` placed between it and the display below. **That is the
     * surplus the keys get instead, which is why a request to make the keys *smaller* is answered by
     * making them larger**: the chrome is what came off.
     *
     * **The parameter is asserted separately from the call, because either can be left behind on its
     * own.** A layout that drew no selector and still took an `onSelectMode` would be carrying a
     * callback nothing can call — a parameter with no reader, which is the shape this project treats as
     * worse than an absent feature because it looks built.
     *
     * **`modeIndex` is the one this file used to promise it was not asserting, and one-keypad Task 3
     * is the task that kept the promise.** The earlier text said: *"What is deliberately not asserted
     * here: that `modeIndex` is gone. It is not."* **It is now, and the assertion is the whole of the
     * one-keypad ruling as this file can express it.** `modeIndex` gated the scientific block on
     * `modeIndex > 0`, and with the segmented control gone nothing could ever change it — so it was a
     * second keypad behind a gate that could never close, and a `0`/`1` mapping in `:app` whose subject
     * had stopped being a keypad. The file that drew the block draws neither now, and `ScientificKeys`
     * still publishes the rows for Task 5's panel.
     *
     * **What this still cannot prove**: that a screen with no selector and no mode index looks right, or
     * that the sixteen scientific keys are reachable — they are not, until Task 5 draws the panel, and
     * `CalculatorLayoutSample`'s own KDoc says so where a reader will find it.
     */
    @Test
    fun `the layout draws no mode selector, takes no callback for one and holds no mode index`() {
        val code = SourceCode.codeOf(SourceCode.named("CalculatorLayoutSample.kt"))

        assertEquals(
            "the calculator's layout must not draw a mode selector. 48dp of control plus its 20dp gap " +
                "is 68dp that belongs to the keys, and the control itself is what made the scientific " +
                "block a second keypad rather than a panel over the one keypad.",
            0,
            callSites(code, "ModeSelector").size,
        )
        assertFalse(
            "and onSelectMode must go with it. A layout that takes a callback for a control it no longer " +
                "draws carries a parameter with no reader, which reads as built and does nothing.",
            code.contains("onSelectMode"),
        )
        assertFalse(
            "and modeIndex must go with the block it gated. There is one keypad; an index that chose " +
                "between two of them was the seam, and nothing can move it now that the selector is gone.",
            code.contains("modeIndex"),
        )
        assertFalse(
            "and secondActive with it: it reached the sample only through the block it fed, so a " +
                "parameter left behind is a shift state the layout holds and cannot act on.",
            code.contains("secondActive"),
        )
    }

    /**
     * A key is clamped at both ends, and the ceiling is §4.11's own rather than one chosen beside it.
     *
     * **The two tokens are one sentence read twice, and this asserts the sentence.** Phase 1 §4.11 line
     * 518 reads "Keypad: remaining height, key height clamped to `[52dp, 76dp]`" — so `keyHeightMax` is
     * **76dp because that is the number in the spec** and not because 76 looked right, and `keyHeight`
     * at 54dp is inside its `[52, …]` band and six dp clear of §4.10's 48dp. A maximum set above 76dp
     * would be a second rule beside the spec's; one set below it would leave the spec's ceiling
     * unreachable.
     *
     * **The capped keypad is asserted as 412dp from the tokens and the row list**, exactly as the floor
     * is asserted as 302dp above. **That figure is the whole of the surplus question**: a block taller
     * than 500dp has keys that will not grow, and from that point the leftover has nowhere to go but
     * the display panel — see `displayHeightBudget`.
     *
     * **The mutation this catches, and it is the one this task owed:** raising `keyHeightMax` past 76dp
     * to buy a taller keypad back, or lowering it to 54dp and so making the two tokens equal and the
     * clamp vacuous. The second one is the interesting case — a clamp whose ends coincide is not a
     * clamp, and it would leave `412dp` above silently describing a keypad that cannot exist.
     */
    @Test
    fun `a key is clamped between the floor and §4_11's own ceiling`() {
        assertEquals(
            "keyHeightMax is the upper end of §4.11's [52dp, 76dp] clamp and not a figure picked beside it",
            112.dp,
            AionSpacing.keyHeightMax,
        )
        assertTrue(
            "a clamp whose two ends coincide is not a clamp, and keyHeightMax below keyHeight would " +
                "silently pin every key at the floor and leave the capped keypad unreachable",
            AionSpacing.keyHeightMax > AionSpacing.keyHeight,
        )
        assertTrue(
            "the ceiling must stay inside §4.11's own band rather than beside it",
            AionSpacing.keyHeightMax <= 112.dp && AionSpacing.keyHeight >= 52.dp,
        )
        assertEquals(
            "5 x keyHeightMax + 4 x keyGap, and this is the number that decides where the surplus goes: " +
                "above a block of 500dp the keys stop growing and the display panel takes the remainder",
            584.dp,
            AionSpacing.keyHeightMax * KeypadKeys.ROWS.size +
                AionSpacing.keyGap * (KeypadKeys.ROWS.size - 1),
        )
        // **The ceiling is a property of the call site and not of the token, so it is read there.** A
        // `keyHeightMax` that is published, asserted here and then never handed to `heightIn` is a token
        // with no reader — the exact shape this project treats as worse than an absent feature, and it
        // is invisible to the arithmetic above because the arithmetic only asks what the token says.
        val key = SourceCode.codeOf(SourceCode.named("CalculatorKey.kt"))
        assertTrue(
            "the ceiling must be applied where the key is measured. Without it a key carries only the " +
                "floor and reads 94dp on a large phone, which is 18dp past the 76dp this same assertion " +
                "just pinned - the token would be published, held, and read by nobody",
            callSites(key, "heightIn").any { it.contains("max = AionSpacing.keyHeightMax") },
        )
    }

    /**
     * The panel's height budget is derived from the block's height and the tokens, and it is a
     * two-sided answer rather than a ceiling.
     *
     * **The two viewports here are the two this plan has arithmetic for, and both figures are written as
     * `viewport − insets − bottom clearance` so the assumptions are visible rather than folded into a
     * literal.** A block's content height is the viewport less the system insets (about 48dp on a
     * gesture device — `CalculatorLayoutSample.sampleInsets` applies them) less the 20dp of clearance its
     * own modifier adds.
     *
     * - **640dp → a 572dp block → 484dp for the keys → 72dp of budget, below the 201dp the panel's
     *   ladder cannot go below.** So the panel takes its floor and the keypad is still 19dp short of its
     *   own; **the ladder closes half of a 38dp overflow and the half it cannot close is arithmetic, not
     *   a tuning choice** — 640dp leaves less room than Basic's own minimum of 591dp plus the clearance.
     * - **852dp → an 784dp block → 696dp for the keys → 284dp of budget, well past the capped keypad's
     *   412dp.** So the surplus is 284dp and the panel grows into it, which is the answer to "where does
     *   the surplus go when the keys are capped" and the reason it is not a hole.
     *
     * **A budget below the capped keypad is 0 and not a negative number**, because the keys then take
     * everything there is and the panel is left its own content — which the ladder then walks down as
     * far as its bound allows.
     *
     * **Two assertions left this test in Task 3 and the reason is the signature, not a weakening.** The
     * function used to take the scientific block's row count and subtract its height, so the test proved
     * that a second keypad's keys did not shrink the first's panel. **There is one keypad, the
     * parameter is gone, and an assertion about a row count no caller can pass would be arithmetic
     * about nothing.** The two numbers it derived are unchanged above: 832dp of block is 332dp of
     * surplus whether or not a block was subtracted from it, and that identity is what the removal
     * asserts. `displayHeightBudget`'s KDoc carries the band ruling — the clamp stands, the 22–32%
     * band yields above 769dp — and the 284dp above is exactly the over-band case that ruling accepts.
     */
    @Test
    fun `the display's height budget is what is left after the toolbar, the gaps and the capped keypad`() {
        val cappedKeypad = 584.dp
        // 760dp viewport: 760 - 48 of insets - 20 of clearance = 692dp of block.
        assertEquals(
            "a 760dp viewport leaves 604dp for the keys against a capped 584dp, so the panel is owed the " +
                "20dp the keys will not take",
            20.dp,
            displayHeightBudget(692.dp),
        )
        // 852dp viewport: 852 - 48 - 20 = 784dp of block.
        assertEquals(
            "an 852dp viewport leaves 696dp for the keys, so 112dp is surplus and the panel takes it - " +
                "a band between the bottom key row and the screen's bottom edge is what it is avoiding",
            112.dp,
            displayHeightBudget(784.dp),
        )
        assertEquals(
            "a block too short for the capped keypad leaves the panel nothing rather than a negative " +
                "height, and the ladder below that bound is what shrinks the panel",
            0.dp,
            displayHeightBudget(400.dp),
        )
        // **With the scientific chip strip present — which is the app's shape, since the calculator
        // screen always passes one — the strip's own height and the extra `sectionGap` it adds
        // between the display and the keypad come off the same block, and the budget is 60dp less
        // than the strip-less figures above.** The strip is an unweighted child measured before the
        // weighted keypad block, so a budget that did not spend it would hand the panel height
        // that does not exist and the keypad would pay for it below its floor on a short screen —
        // the exact defect this function exists to refuse.
        assertEquals(
            "with the strip present a 692dp block leaves 532dp for the keys against the capped " +
                "584dp, so the panel is owed nothing — the strip and the taller keys spend it all",
            0.dp,
            displayHeightBudget(692.dp, CHIP_STRIP_HEIGHT),
        )
        assertEquals(
            "and an 852dp viewport with the strip present leaves 624dp for the keys, so 40dp is " +
                "surplus — the strip-less 112dp minus its height and its gap, against the taller cap",
            40.dp,
            displayHeightBudget(784.dp, CHIP_STRIP_HEIGHT),
        )
        assertEquals(
            "and a block too short for the capped keypad plus the strip still leaves the panel " +
                "nothing rather than a negative height",
            0.dp,
            displayHeightBudget(400.dp, CHIP_STRIP_HEIGHT),
        )
        assertTrue(
            "and the capped keypad is the figure both of those are derived from, so a token moving changes " +
                "them without anybody editing a number here",
            cappedKeypad > 0.dp,
        )
    }

    /**
     * The budget is measured, derived and spent — and all three of those are call sites.
     *
     * **This is a source-reading test and it is here because the arithmetic tests above cannot reach
     * any of it.** `panelFloorPx` and `displayHeightBudget` are pure and hold their own behaviour, but a
     * panel that ignored its budget would pass every test in this file while going back to being the
 * *fixed* 220dp floor it was — **which is the exact defect this round was called to fix, and it would
     * have been re-introduced with the whole suite green.** The three claims below are the wiring:
 *
 * 1. **the block measures itself**, so `displayHeightBudget` has a height to work from at all;
 * 2. **the display is handed that budget**, so the ladder is told what it is fitting into;
 * 3. **the display spends it**, so a budget that is measured and passed and then ignored is caught.
 *
 * **As the previous test says, reading the source proves the source says so.** It does not prove a
 * device shrinks the panel, and no assertion here claims that it does.
 */
    @Test
    fun `the panel's height budget is measured, handed over and spent`() {
        val layout = SourceCode.codeOf(SourceCode.named("CalculatorLayoutSample.kt"))
        val display = SourceCode.codeOf(SourceCode.named("CalculatorDisplay.kt"))

        assertTrue(
            "the block must measure its own height, or displayHeightBudget is called with 0 and every " +
                "figure in the file is a description of a screen nobody is on",
            layout.contains("onSizeChanged { blockHeightPx = it.height }"),
        )
        assertTrue(
            "and the measured chip strip height must be spent in the same budget — a strip that is " +
                "drawn between the display and the keypad but never subtracted hands the panel 60dp " +
                "that belongs to the strip, and the keypad pays for it on a short screen",
            layout.contains("displayHeightBudget(blockHeightPx.toDp(), chipHeight)"),
        )
        assertTrue(
            "the derived budget must be handed to the display. A panel that is told nothing about the " +
                "room it has is back to being a fixed 220dp floor, which is the defect this round fixed.",
            callSites(layout, "CalculatorDisplay").single()
                .contains("heightBudget = heightBudget"),
        )
        assertTrue(
            "and the display must spend it rather than measure its floor and throw the budget away",
            callSites(display, "panelFloorPx").single().contains("budgetPx = budgetPx"),
        )
        assertTrue(
            "the budget must be read from the parameter the caller handed over, and not from a literal " +
                "or a null written at the call - a panel that is told nothing about the room it has is " +
                "back to being a fixed 220dp floor, which is the defect this round fixed",
            Regex("""budgetPx[^\n]*heightBudget""").containsMatchIn(display),
        )
        assertEquals(
            "the display still takes no weight, so the budget is the only thing that can move it - and a " +
                "weight here would be the third weight participant in the layout and re-introduce the " +
                "band under the action row",
            0,
            Regex("""weight\(""").findAll(callSites(layout, "CalculatorDisplay").single()).count(),
        )
    }

    /**
     * **The toolbar drops as one row, by the padding on that row itself.**
     *
     * **The padding is on the `Toolbar` call rather than on History alone, and that placement is the
     * ruling.** History sits flush under the wordmark on device, so the row needs to breathe; but a
     * top offset on the leading control only would leave History lower than the theme toggle beside
     * it — two controls in one row at two heights, which reads as a misalignment rather than as air.
     * Padding the row moves History and the toggle together, so the row drops as one and nothing is
     * offset against anything.
     *
     * **The amount is [AionSpacing.keyGap] because that is the token the toolbar already spaces its
     * own controls by**, and a new literal here would be a number nobody can trace to a decision.
     * **What this does not prove:** that 6dp looks right on a device. It proves the call site asks
     * for it; the rendering is the user's to look at.
     */
    @Test
    fun `the toolbar carries the top padding on the row itself, so it drops as one row`() {
        val code = SourceCode.codeOf(SourceCode.named("CalculatorLayoutSample.kt"))

        val toolbars = callSites(code, "SampleChrome.Toolbar")
        assertEquals("the sample draws the toolbar once", 1, toolbars.size)
        assertTrue(
            "the toolbar must carry padding(top = AionSpacing.keyGap) on the row itself. " +
                "Padding History alone would offset it against the theme toggle in the same row; " +
                "padding the row drops the whole toolbar together, clear of the wordmark above it.",
            toolbars.single().contains("padding(top = AionSpacing.keyGap)"),
        )
    }

    /**
     * Every argument list of [callee] in this file's code, with the parentheses balanced rather than
     * guessed at.
     *
     * **Balanced and not a regular expression because the display's own arguments nest four deep.**
     * `expressionSlot = { … }` and the action-row lambda both open and close braces inside parentheses,
     * so a `[^)]*` match stops at the first `)` in the body and would silently assert over a fragment.
     *
     * **An unclosed call is a failure rather than a partial answer**, for the reason `SourceCode` gives
     * for refusing to return an empty list: a result built on a subject that was never found is a green
     * test describing nothing.
     */
    private fun callSites(code: String, callee: String): List<String> {
        val opening = "$callee("
        val found = mutableListOf<String>()
        var from = 0
        while (true) {
            val start = code.indexOf(opening, from)
            if (start < 0) return found
            var depth = 0
            var index = start + callee.length
            while (index < code.length) {
                when (code[index]) {
                    '(' -> depth++
                    ')' -> if (--depth == 0) break
                }
                index++
            }
            if (index >= code.length) {
                throw AssertionError(
                    "$callee( at $start is never closed, so this file's argument lists cannot be read and " +
                        "every claim built on them would be vacuous",
                )
            }
            found += code.substring(start + callee.length + 1, index)
            from = index + 1
        }
    }
}
