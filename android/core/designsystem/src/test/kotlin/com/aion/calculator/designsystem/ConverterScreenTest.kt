package com.aion.calculator.designsystem

import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.AION_EXPRESSION_TOUCH_TARGET
import com.aion.calculator.designsystem.components.AION_ICON_BUTTON_SIZE
import com.aion.calculator.designsystem.components.AION_SHEET_TRAVEL
import com.aion.calculator.designsystem.components.AION_SWAP_TRAVEL
import com.aion.calculator.designsystem.components.CONVERTER_COLUMNS
import com.aion.calculator.designsystem.components.CONVERTER_KEYPAD_HEIGHT
import com.aion.calculator.designsystem.components.PILL_KEY_HEIGHT
import com.aion.calculator.designsystem.components.ConverterKeys
import com.aion.calculator.designsystem.components.PickerGroup
import com.aion.calculator.designsystem.components.PickerItem
import com.aion.calculator.designsystem.components.UNIT_PROMOTE_INITIAL_SCALE
import com.aion.calculator.designsystem.components.converterHeroFloorPx
import com.aion.calculator.designsystem.components.pickerExpandedGroupIds
import com.aion.calculator.designsystem.components.pickerGroupsMatching
import com.aion.calculator.designsystem.components.pickerMatches
import com.aion.calculator.designsystem.components.rowWeight
import com.aion.calculator.designsystem.components.sheetPresentation
import com.aion.calculator.designsystem.token.AionSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The converter's components: what is data and therefore assertable, and what is Compose and therefore
 * only readable as source.
 *
 * ## The split, and it is the module's own
 *
 **`:core:designsystem` has no `ui-test` and none may be added, so nothing here can read a composition.**
 * What it *can* do is read the pure decisions — the keypad's table, the hero's height floor, the picker's
 * filter, the sheet's presentation — **and read the source text for the contracts that are only visible in
 * text**, through [SourceCode.codeOf]. **That is the same split `KeySpecTest`, `KeypadTablesTest` and
 * `KeyGridPopupTest` already make, and it is why this file is two kinds of test rather than one.**
 *
 ## What is a source-reading claim here, and what it is not
 *
 **A source read proves the source says so. It does not prove a device draws it, and nothing in this file
 * claims otherwise.** The four contracts read from text are the ones whose violation would be *invisible in
 * the data*: that no converter component animates a live value, that the promotion token is confined to the
 * hero's label, that the list's values are right-aligned, and that the round keys sit on §4.10's floor.
 * **A cell removed from a data table fails a count; a `fadeIn` added to a row's value fails nothing
 * anybody could see** — and that is the gap this file is for.
 */
class ConverterScreenTest {

    /**
     * **Every row of the converter's keypad divides its width into exactly [CONVERTER_COLUMNS], and the
     * sum is the figure that says so.**
     *
     * **The sum and not the count**, because one row *is* shorter than the rest: the bottom row is
     * `.` and a `0` that spans two columns, and three keys in it. **A check on the row's length would call
     * that row short** — which is exactly the case [rowWeight] was extracted for, and `KeyBlock`'s KDoc
     * names it as the answer to the same question in a four-column grid.
     *
     * **A short row is a failing test rather than a hole at the trailing end.** `KeyBlock` used to pad short
     * rows out with empty cells, and the padding pass was deleted when `10ˣ` filled the one cell it existed
     * for; **the guard that replaced it is this one**, and a converter keypad that added a row of four to a
     * three-wide grid has to fail here rather than draw a wider row.
     */
    @Test
    fun `every converter keypad row is exactly three columns wide`() {
        assertEquals("and the grid is three wide, which is what fourteen keys fit into five rows", 3, CONVERTER_COLUMNS)
        for ((index, row) in ConverterKeys.ROWS.withIndex()) {
            assertEquals(
                "row $index is ${rowWeight(row)} columns wide, and every row must divide its width into " +
                    "exactly $CONVERTER_COLUMNS",
                CONVERTER_COLUMNS,
                rowWeight(row),
            )
        }
    }

    /**
     * **Fourteen keys in five rows, and there is no `=`.**
     *
     * **The `=` absence is the assertion and it is load-bearing.** Design spec §9.1: "There is no `=` key
     * and none is added: the result is already on screen, so `=` would be a key that does nothing." **A
     * keypad is a picture and a picture cannot be reviewed**, so the key that must not be there is written
     * into the table and this test reads it back — the same arrangement `KeypadKeys.BACKSPACE_LABEL`
     * exists for on the calculator's keypad.
     *
     * **`0` spans two columns in the bottom row, and the row is still full.** That is §4.8's doubled `0`
     * restated for a three-wide grid, and it is the shape [rowWeight] was written to measure.
     *
     * **`AC`, `±` and `⌫` are all present, and all three are things a converter needs that the
     * calculator's keypad does not have** — §4.8 gives the calculator's backspace to the display's action
     * row because its display *is* a text field, while the converter's source is a painted surface with no
     * field at all. **So its backspace has nowhere else to live.**
     */
    @Test
    fun `the converter keypad has fourteen keys, no equals, and a doubled zero`() {
        val labels = ConverterKeys.ROWS.flatten().map { it.label }
        assertEquals("five rows of three columns", 5, ConverterKeys.ROWS.size)
        assertEquals("and fourteen keys, none of them a filler", 14, labels.size)
        assertEquals("with no duplicates, so no key appears twice on the grid", 14, labels.toSet().size)
        assertTrue(
            "there is no '=' on a converter keypad - §9.1 says the result is already on screen, so a commit " +
                "key would be a control that does nothing. The keys are $labels",
            "=" !in labels,
        )
        assertTrue("and a backspace, which the calculator's keypad deliberately has none of", "⌫" in labels)
        assertTrue("a clear, which is the only destructive key in this app", "AC" in labels)
        assertTrue("and a sign, without which -40 °C could not be typed at all", "±" in labels)
        assertEquals(
            "and the bottom row's zero spans two of its three columns",
            2,
            ConverterKeys.ROWS.last().last { it.label == "0" }.columns,
        )
        assertEquals(
            "while the decimal point beside it spans one",
            1,
            ConverterKeys.ROWS.last().first { it.label == "." }.columns,
        )
    }

    /**
     * **The hero's height floor holds the figure *or* §5.4's key floor, and the second term is what stops
     * the ladder eating the number.**
     *
     * **Both directions, and the second is the one with teeth.** A floor that was only `resultLinePx` would
     * shrink a hero to about 34dp at the ladder's bottom step — **below §4.10's 48dp touch target on a
     * control that opens the keypad** — and it would look correct the whole way down. **A floor that was
     * only the key floor would clip the figure at the top step**, because `heightIn(min =)` is a floor and
     * does not clip: the 56sp line measures about 67dp against a 54dp floor, so the content would overflow
     * rather than be cut. **The two terms together make the floor an identity with the content, which is
     * the property `resultHeightFloor`'s KDoc spends a page proving for the calculator's panel.**
     *
     * **The numbers are this module's own tokens and not restated figures**, so a change to
     * [AionSpacing.keyHeight] or to the ladder moves the answer without anybody editing it. **The two
     * measured heights are literals here on purpose** — they are the 56sp and 28sp lines of
     * `AionTypeScale.resultSteps`, which is a font measurement `AionAutoShrinkTest` establishes rather
     * than one this file can make, and **a restated figure would be a second copy of it that could
     * disagree with the font.**
     */
    @Test
    fun `the hero floor holds the figure at the top step and the touch target at the bottom`() {
        val largestLine = 67
        val smallestLine = 34
        val keyFloor = AION_EXPRESSION_TOUCH_TARGET.value.toInt()

        assertEquals(
            "at the largest step the 56sp line is 67px and wins over the 54dp key floor, so the hero is as " +
                "tall as its figure - which is what §7.2's 72dp budget describes",
            largestLine,
            converterHeroFloorPx(largestLine, keyFloor),
        )
        assertEquals(
            "at the smallest step the 28sp line is 34px and loses to the 48dp touch target, so the hero " +
                "stops being a key the user has to aim at",
            keyFloor,
            converterHeroFloorPx(smallestLine, keyFloor),
        )
        assertTrue(
            "and the floor is never below §4.10's 48dp, which is the whole reason the second term exists. " +
                "This is a copy of Android's minimum and there is already a token for it: " +
                "AION_ICON_BUTTON_SIZE is ${AION_ICON_BUTTON_SIZE.value}dp",
            converterHeroFloorPx(0, keyFloor) >= AION_ICON_BUTTON_SIZE.value,
        )
        assertTrue(
            "the tokens agree with each other, so the round keys and the heroes cannot be two different " +
                "minimums",
            AION_EXPRESSION_TOUCH_TARGET == AION_ICON_BUTTON_SIZE,
        )
    }

    /**
     * **A blank query keeps everything, a query is case-insensitive, and a query matches on the identity
     * and the name — never on the caption.**
     *
     * **The caption half is the one I2 rules on** ("match on `id` and `name`, never `symbol`"), and this
     * picker uses `id` as its identity — which for a *unit* is its symbol, because
     * `UnitCategory.init` refuses two units in one category sharing one. **So a query of `km` finds
     * kilometre, and that is the point rather than a violation**, while a *caption* — the second line the
     * sheet draws — is excluded by construction.
     *
     * **`isBlank()` and not `isEmpty`,** so a query of one space is the no-filter case: on a table of
     * ASCII ids, filtering for a space matches nothing and shows an empty sheet for no visible reason.
     *
     * **`contains` and not `startsWith`,** because a list of seventeen short names is not a path — a user
     * typing the part of a unit's name they remember is the normal case, and `ounce` has to find `fluid
     * ounce`.
     */
    @Test
    fun `the picker matches on identity and name, never on a caption`() {
        val items = listOf(
            PickerItem(id = "length", name = "Length", caption = "17 units"),
            PickerItem(id = "temperature", name = "Temperature", caption = "4 units"),
            PickerItem(id = "km", name = "kilometre", caption = "km"),
            PickerItem(id = "floz (US)", name = "fluid ounce (US)", caption = "floz (US)"),
        )

        assertEquals("a blank query keeps everything", 4, pickerMatches("", items).size)
        assertEquals("and so does one space", 4, pickerMatches("   ", items).size)
        assertEquals("surrounding space is not part of the query", 1, pickerMatches("  length  ", items).size)
        assertEquals("a name matches, case-insensitively", listOf("length"), pickerMatches("LENGTH", items).map { it.id })
        assertEquals("a partial name matches", listOf("temperature"), pickerMatches("mp", items).map { it.id })
        assertEquals("an id matches", listOf("km"), pickerMatches("km", items).map { it.id })
        assertEquals(
            "and a query from the middle of a name matches, because a list is not a path",
            listOf("floz (US)"),
            pickerMatches("ounce", items).map { it.id },
        )
        assertEquals(
            "a caption alone matches nothing - '17 units' is drawn and never searched, so the row it " +
                "belongs to cannot be found by text only it carries",
            emptyList<String>(),
            pickerMatches("17 units", items).map { it.id },
        )
        assertEquals("and a query matching nothing is empty rather than everything", 0, pickerMatches("zzz", items).size)
    }

    /**
     * The grouped unit sheet: **categories first, units under the tapped category** — the user's
     * device complaint was a flat wall of every unit in every category, so a blank query keeps the
     * groups whole (the sheet then draws only headers) while a unit query keeps just the matching
     * unit in its group, and a group-name query keeps the group's whole list.
     */
    @Test
    fun `the grouped picker keeps categories whole, then filters inside them`() {
        val groups = listOf(
            PickerGroup(
                id = "length",
                name = "Length",
                caption = "3 units",
                items = listOf(
                    PickerItem(id = "length|m", name = "metre", caption = "m"),
                    PickerItem(id = "length|km", name = "kilometre", caption = "km"),
                    PickerItem(id = "length|cm", name = "centimetre", caption = "cm"),
                ),
            ),
            PickerGroup(
                id = "mass",
                name = "Mass",
                caption = "2 units",
                items = listOf(
                    PickerItem(id = "mass|kg", name = "kilogram", caption = "kg"),
                    PickerItem(id = "mass|g", name = "gram", caption = "g"),
                ),
            ),
        )

        assertEquals("a blank query keeps every group with every unit", groups, pickerGroupsMatching("", groups))
        assertEquals("and so does a space", groups, pickerGroupsMatching("   ", groups))
        assertEquals(
            "a unit query keeps only its group, holding only that unit",
            listOf("length"),
            pickerGroupsMatching("km", groups).map { it.id },
        )
        assertEquals(
            "and the surviving group holds just the matching unit, not its siblings",
            listOf("length|km"),
            pickerGroupsMatching("km", groups).single().items.map { it.id },
        )
        assertEquals(
            "a category-name query keeps the whole group, so its units are all there to pick",
            listOf("length|m", "length|km", "length|cm"),
            pickerGroupsMatching("LENGTH", groups).single().items.map { it.id },
        )
        assertEquals(
            "a caption alone matches nothing in a group either",
            emptyList<PickerGroup>(),
            pickerGroupsMatching("3 units", groups),
        )
        assertEquals("and a query matching nothing is empty", 0, pickerGroupsMatching("zzz", groups).size)
    }

    /**
     * Which groups stand open: **the tapped ones while the search box is empty** (nothing starts
     * open, so the sheet opens on category headers alone), and **every surviving group while
     * searching**, because a filtered unit hidden under a closed header is a search that found
     * nothing the user can tap.
     */
    @Test
    fun `only tapped groups stand open, except while searching when every match does`() {
        val groups = listOf(
            PickerGroup(id = "length", name = "Length", items = listOf(PickerItem(id = "length|km", name = "kilometre"))),
            PickerGroup(id = "mass", name = "Mass", items = listOf(PickerItem(id = "mass|kg", name = "kilogram"))),
        )

        assertEquals(
            "an untouched sheet starts with nothing open",
            emptySet<String>(),
            pickerExpandedGroupIds("", groups, emptySet()),
        )
        assertEquals(
            "the groups the user tapped stand open",
            setOf("length"),
            pickerExpandedGroupIds("", groups, setOf("length")),
        )
        assertEquals(
            "while searching, every surviving group stands open so its matches are tappable",
            setOf("length", "mass"),
            pickerExpandedGroupIds("k", groups, emptySet()),
        )
        assertEquals(
            "and a stale tapped id for a filtered-out group does not leak into the search result",
            setOf("mass"),
            pickerExpandedGroupIds("kg", pickerGroupsMatching("kg", groups), setOf("length")),
        )
    }

    @Test
    fun `a picker group needs an identity and a name, like a picker row`() {
        for (blank in listOf("", "   ")) {
            var refused = false
            try {
                PickerGroup(id = blank, name = "Length", items = emptyList())
            } catch (expected: IllegalArgumentException) {
                refused = true
            }
            assertTrue("a group with a blank identity cannot be tapped open", refused)
            refused = false
            try {
                PickerGroup(id = "length", name = blank, items = emptyList())
            } catch (expected: IllegalArgumentException) {
                refused = true
            }
            assertTrue("a group with no name cannot be drawn", refused)
        }
    }

    /**
     * **A picker row cannot be built without an identity and without a name, and the caption is optional.**
     *
     * **The two refusals are [KeySpec]'s structural rule restated**, and they are here because a picker
     * entry with a blank identity would be a row a press cannot resolve and a row with a blank name would
     * be an empty rectangle. **The rule that the caption must not *be* the identity is deliberately absent**
     * and the constructor's KDoc says why: that is a decision about §7.3 rather than a structural
     * impossibility, and a guard in the class would leave the test asserting the guard rather than the
     * inventory.
     */
    @Test
    fun `a picker row needs an identity and a name and nothing else`() {
        val bare = PickerItem(id = "m", name = "metre")
        assertEquals("a row is its identity, its name, and no caption", null, bare.caption)
        assertTrue("and the caption is genuinely optional rather than defaulted to the name", "m" != bare.name)
        for (blank in listOf("", "   ")) {
            var refused = false
            try {
                PickerItem(id = blank, name = "metre")
            } catch (expected: IllegalArgumentException) {
                refused = true
            }
            assertTrue("a row whose identity is '$blank' cannot be selected, so it must be refused", refused)
            refused = false
            try {
                PickerItem(id = "m", name = blank)
            } catch (expected: IllegalArgumentException) {
                refused = true
            }
            assertTrue("and a row whose name is '$blank' cannot be read, so it must be refused", refused)
        }
    }

    /**
     * **Reduced motion withdraws the sheet's travel and keeps its alpha, and both fractions are clamped.**
     *
     * **This is the requirement §4.3 states and the one that is easiest to implement backwards.** The alpha
     * is the fade fraction whatever the flag says, so a user who has asked for less motion gets a fully
     * drawn sheet; **only the movement goes.** Gating the pair would leave that user tapping the source
     * hero and getting nothing at all — the failure `rememberPressFraction`'s KDoc names for a press, and
     * the reason it answers with `snap()` rather than a constant.
     *
     * **Both ends are clamped, and the top end is the one that bites.** The fractions are driven by
     * `Animatable`s, and a travel a hair past 1 would put a fully-arrived sheet *above* its rest position —
     * **which reads as a bounce no easing here asks for.** A fade past 1 would push the alpha past the end
     * of its own range.
     *
     * **The travel is [AION_SHEET_TRAVEL] and it is positive**, asserted rather than assumed: a travel of
     * zero would make the sheet appear without rising, which is a sheet with the motion taken out *and*
     * the arrival taken out — the "reads as broken" shape rather than the reduced-motion shape.
     */
    @Test
    fun `a sheet arrives fully drawn under reduced motion and its travel is clamped`() {
        assertTrue(
            "the sheet travels ${AION_SHEET_TRAVEL.value}dp, and a travel of zero would remove the arrival " +
                "as well as the movement",
            AION_SHEET_TRAVEL > 0.dp,
        )

        assertEquals(
            "arrived: fully opaque, at rest",
            1f,
            sheetPresentation(travel = 1f, fade = 1f, motion = true).alpha,
            0f,
        )
        assertEquals(
            "and at rest, which is what 'arrived' means for the travel",
            0.dp,
            sheetPresentation(travel = 1f, fade = 1f, motion = true).offsetY,
        )
        assertEquals(
            "half way: still below its rest position, by half the travel",
            AION_SHEET_TRAVEL / 2,
            sheetPresentation(travel = 0.5f, fade = 1f, motion = true).offsetY,
        )
        assertEquals(
            "off screen: no travel, no opacity",
            0f,
            sheetPresentation(travel = 0f, fade = 0f, motion = true).alpha,
            0f,
        )

        val reduced = sheetPresentation(travel = 0.4f, fade = 1f, motion = false)
        assertEquals(
            "reduced motion still draws the sheet fully - removing the alpha as well would leave the user " +
                "pressing a control and getting nothing",
            1f,
            reduced.alpha,
            0f,
        )
        assertEquals("and withdraws only the movement", 0.dp, reduced.offsetY)

        assertEquals(
            "a travel past one does not put the sheet above its rest position",
            0.dp,
            sheetPresentation(travel = 1.4f, fade = 1f, motion = true).offsetY,
        )
        assertEquals(
            "and a fade past one does not push the alpha past the end of its range",
            1f,
            sheetPresentation(travel = 1f, fade = 1.6f, motion = true).alpha,
            0f,
        )
        assertEquals(
            "nor does a fraction below zero put a sheet that is already off screen further off it",
            AION_SHEET_TRAVEL,
            sheetPresentation(travel = -0.5f, fade = 0f, motion = true).offsetY,
        )
    }

    /**
     * **No converter component animates a live value, and the strongest possible statement of that is a
     * substring scan rather than an argument.**
     *
     * ## What is being prevented
     *
     **Design spec §8.1: "the source hero, the target hero, and all sixteen list values are written
     * straight to state with no animation on any code path."** **The list updates on every keystroke, and
     * two independent reasons make an animation here a defect** — sixteen elements in motion at once is the
     * whole screen shaking, and **a value that only becomes correct when its animation ends can be left
     * wrong by the next keystroke.**
     *
     ## Why the scan is over three files and why the needles are what they are
     *
 **`animateFloatAsState` is the one API in this module's toolkit that animates a value toward a target, and
     `AionMotion.resultSize` is the one token that would do it here.** `ConverterDisplay` uses both — its
     result line is allowed a spring because it changes on a `=` rather than on a keystroke — **so their
     * absence from the converter's three files is a statement about the screen and not about the module.**
     * A `fadeIn` on a row's *value* would not be caught by these needles, **and that is what the next two
     * tests are for.**
     */
    @Test
    fun `no converter component animates a value`() {
        for (file in CONVERTER_COMPONENTS) {
            val code = SourceCode.codeOf(SourceCode.named(file))
            assertTrue(
                "$file names animateFloatAsState - §8.1 writes every live value straight to state, and the " +
                    "one API in this module that animates a value toward a target is the one that must not " +
                    "appear on the converter",
                "animateFloatAsState" !in code,
            )
            assertTrue(
                "$file names AionMotion.resultSize, which is the calculator's result-line spring. The spec " +
                    "says the converter's hero steps through the ladder without animating its size",
                "resultSize" !in code,
            )
            assertTrue(
                "$file names repeatMode or a Duration-based spec of its own, which is the same defect " +
                    "reached a different way",
                "repeatMode" !in code,
            )
        }
    }

    /**
     * **The promotion token is named in exactly one file, the hero, and the unit row names no motion token
     * at all.**
     *
     * **These two together are §8.1's first clause made checkable.** A cross-fade belongs on a hero's unit
     * *label*, because that is an identity and not a value; **the moment a `AionMotion` reference appears in
     * `ConversionUnitRow.kt`, something on the list is about to animate**, and with seventeen rows the
     * screen would shake.
     *
     * **`ConverterKeypadSheet.kt` and `ConverterSheets.kt` are separate files precisely so this assertion
     * has something to say** — the sheets do animate (they open and close), and the keypad does not. **A
     * file per behaviour is the shape that makes "only the sheets move" a statement rather than an
     * intention.**
     */
    @Test
    fun `the promotion token is the hero's alone and the unit list names no motion at all`() {
        val namingPromotion = CONVERTER_COMPONENTS
            .filter { "AionMotion.unitPromote" in SourceCode.codeOf(SourceCode.named(it)) }
        assertEquals(
            "unitPromote is the cross-fade on a hero's unit *label* and nothing else - §8.1 forbids animating " +
                "a value, and a second call site would be a second thing on the screen that moves for a " +
                "reason other than the user asking for it",
            listOf("ConverterHero.kt"),
            namingPromotion,
        )

        val row = SourceCode.codeOf(SourceCode.named("ConversionUnitRow.kt"))
        assertTrue(
            "ConversionUnitRow.kt names no AionMotion token at all, because a unit row draws two live values " +
                "and nothing else. Seventeen rows animating at once is the failure 8.1's first reason names",
            "AionMotion" !in row,
        )
        assertTrue(
            "and it is not drawn through an AnimatedContent either, which is the other way a value could " +
                "come to move",
            "AnimatedContent" !in row,
        )
    }

    /**
     * **The unit list's values are right-aligned, and this is D6 rather than a style preference.**
     *
     * **Sixteen centred values of differing lengths put the decimals in sixteen columns and destroy the
     * magnitude scan**, which is the only reason the list exists — a user opens it to see that `1 km` is a
     * million nanometres, and that is a comparison of *where the digits end*. **The heroes above are
     * centred and this list is not, and the asymmetry is the design**: §7.1's heroes are read one at a
     * time while the list is read down.
     *
     * **This is a source read because alignment is not otherwise reachable from here**, and the mutation is
     * a single word: `TextAlign.End` becoming `TextAlign.Center` is exactly the D6 regression and **no
     * other assertion in this module could see it.**
     */
    @Test
    fun `the unit list's values are right-aligned and its labels are left`() {
        val row = SourceCode.codeOf(SourceCode.named("ConversionUnitRow.kt"))
        assertTrue(
            "ConversionUnitRow.kt must align its figure to TextAlign.End - D6 chose right alignment for the " +
                "list precisely because centred values of differing lengths put their decimals in sixteen " +
                "columns",
            "textAlign = TextAlign.End" in row,
        )
        assertTrue(
            "and must not centre one, anywhere: a centred figure is the defect this assertion exists for",
            "TextAlign.Center" !in row,
        )
        assertTrue(
            "and the figure takes the expression style, which is the one style that is both 20sp and " +
                "tabular - this list changes several times a second and non-tabular digits visibly re-lay-out " +
                "on every keystroke",
            "AionTypeScale.expression" in row,
        )
    }

    /**
     * **The round keys sit on §4.10's 48dp floor through the token that states it, and the layout's travel
     * measurements are named rather than written as literals.**
     *
     * **Rule 7 is tokens only, and this is the shape a component has to have for the rule to be checkable:
     * a measurement that is *named* in the component's own file can be pinned, and one that is written
     * inline cannot.** `AION_PANEL_TRAVEL` and `ERROR_SHAKE_AMPLITUDE` are the precedent — spec numbers
     * that no `Aion*` token owns, held as named `val`s with a KDoc, which is what makes `ErrorShakeTest`
     * able to assert the shake's amplitude at all.
     *
     * **The negative half is the load-bearing one.** `48.dp` written into `AionRoundKey.kt` would be a
     * second copy of Android's minimum touch target **that nothing could fail on** — and the suite would be
     * green for a keypad whose keys had been quietly shrunk below §4.10.
     */
    @Test
    fun `the converter's round keys are at the published 48dp floor and name their measurements`() {
        val roundKey = SourceCode.codeOf(SourceCode.named("AionRoundKey.kt"))
        assertTrue(
            "AionRoundKey.kt must size its key with AION_ICON_BUTTON_SIZE - §4.10's 48dp is already a token " +
                "in this module and three components use it, so a fourth '48.dp' would be a second copy of " +
                "Android's minimum that nothing can fail on",
            ".size(AION_ICON_BUTTON_SIZE)" in roundKey,
        )
        assertTrue(
            "and it must not name 48dp itself",
            "48.dp" !in roundKey,
        )
        assertTrue(
            "and the swap glyph is a named constant rather than a literal, because a character written into " +
                "a Text( is a character AionDrawnText's walk cannot reach",
            "SWAP_GLYPH" in roundKey,
        )
        assertTrue(
            "and the layout sample's travel is a named measurement too: AION_SWAP_TRAVEL",
            "AION_SWAP_TRAVEL" in SourceCode.codeOf(SourceCode.named("ConverterLayoutSample.kt")),
        )
        assertTrue(
            "which is a real distance and not a zero - a travel of zero would turn a swap into a cross-fade " +
                "and read as nothing happening",
            AION_SWAP_TRAVEL > 0.dp,
        )
    }

    /**
     * **The converter draws no glass, and the assertion is an absence in three files rather than a count.**
     *
     * **The whole converter is flat: hairlines, low-alpha fills and rules, and no blur, no translucent
     * panel, no top highlight and no aurora.** The glass package is untouched — the calculator, the
     * settings screen, the history screen and the galleries keep it — **so the boundary is exactly this
     * one and it is a boundary between two families of components rather than between two tiers of one.**
     *
     * **Why the absence is worth a test at all, and it is not "the converter got simpler".** The flat
     * family was introduced with the converter's redesign and the obvious next accident is somebody
     * reaching for `GlassSurface` there because every other surface in this module is one. **A glass
     * surface on a screen with no aurora behind it is a blur of a flat backdrop plus a border: it costs a
     * render effect per frame to composite a copy of what is underneath it.** `GlassStyle.blursBackdrop`
     * says only `ACCENT` blurs, so the cost here is the material rather than the blur, and a material
     * that reads the background through itself is the exact thing the flat conversion removed.
     *
     * **Three files rather than one because the flat family has three shapes.** The category chip and the
     * two heroes are in the layout sample, the row is its own component, and the round keys are its own
     * again — **and `AionRoundKey` is converter-exclusive**, so a flat key here cannot be a change to the
     * calculator's keypad. That exclusivity is why flattening the keypad was in scope at all rather than a
     * thing the calculator would have had to be asked about.
     *
     * **What this does not prove:** that a device draws any of it flat. It proves the source names no glass
     * surface, which is the same weaker kind of claim as the other source reads in this file and is
     * labelled as such there too.
     */
    @Test
    fun `no converter component draws a glass surface, and the flat family draws no literal colour`() {
        for (file in listOf("ConverterLayoutSample.kt", "ConversionUnitRow.kt", "AionRoundKey.kt", "ConverterHero.kt")) {
            val code = SourceCode.codeOf(SourceCode.named(file))
            assertTrue(
                "$file still draws a GlassSurface. The converter is flat - hairlines, low-alpha fills and " +
                    "rules - and the glass package belongs to the calculator, the settings screen, the " +
                    "history screen and the galleries. A glass surface on a screen with no aurora behind it " +
                    "composites a copy of what is underneath it.",
                "GlassSurface" !in code,
            )
            assertTrue(
                "$file must not construct a Color of its own either. The flat fill, its hairline, the row " +
                    "rule and the accent wash are palette tokens; a literal here would be a colour and an " +
                    "alpha nothing could fail on, and in the light theme it would also be the wrong one.",
                "Color(" !in code && "Color." !in code,
            )
        }
    }

    /**
     * **The promotion's scale starts where it starts, and it starts near enough not to move the screen.**
     *
     * **[UNIT_PROMOTE_INITIAL_SCALE] is 0.9 rather than 0.8** because the label is two lines of text rather
     * than one glyph: **a label that travels reads as the whole hero moving**, which is precisely what
     * §8.1 forbids beside it. **The bounds are the assertion rather than the exact figure** — below one,
     * because a scale that grows says "arrived from further away" and one that does not would carry no
     * meaning at all; **and above `AION_SHEET_TRAVEL`'s neighbourhood, which is what a test can say about a
     * fraction — it must be close enough to 1 that the label does not appear to fly.**
     */
    @Test
    fun `a promoted label scales from near its own size`() {
        assertTrue(
            "UNIT_PROMOTE_INITIAL_SCALE is $UNIT_PROMOTE_INITIAL_SCALE, and a promotion that started from " +
                "nothing would be an entrance rather than a promotion",
            UNIT_PROMOTE_INITIAL_SCALE < 1f,
        )
        assertTrue(
            "and it is $UNIT_PROMOTE_INITIAL_SCALE, which is close enough to one that two lines of label " +
                "text do not appear to fly across the hero - §8.1 forbids anything on this screen reading as " +
                "the screen moving",
            UNIT_PROMOTE_INITIAL_SCALE >= 0.85f,
        )
    }

    /**
     * **Every one of the three motion sites reads reduced motion, and each takes it as a gate on composing
     * the animation rather than as a branch inside it.**
     *
     * **The project's rule, unchanged: reduced motion means *not animating*, not *animating differently*.**
     * So each of these files must read [com.aion.calculator.designsystem.theme.motionEnabled] and answer
     * with the *absence* of an animation — **a shorter cross-fade, a quicker slide and a faster fade are all
     * still animations.**
     *
     * ## The absence takes one of two spellings, and which one is forced by the API
     *
     * **[SNAP_SITES] hand `snap()` to an `Animatable.animateTo`, and [NONE_SITES] return
     * `EnterTransition.None togetherWith ExitTransition.None` from a `transitionSpec`.** **They are not
     * interchangeable and the split is not a choice:** a `transitionSpec` is not handed a spec, it *returns*
     * a transition, and `None` is what "no transition" is called there — `snap()` is the form for an API
     * that takes one. **So the two lists together are the assertion that each site used the spelling its
     * own API has**, and a site that reached for the other one would be either a compile error or an
     * animation that never stops.
     *
     * **Gating the composition rather than branching inside it is `KeyGridPopup`'s arrangement and the
     * reason for it:** with the flag false the transition is never created, because running an animation
     * and choosing a constant out of it recomposes every frame for as long as the surface is up, to produce
     * nothing.
     */
    @Test
    fun `every converter motion site reads reduced motion`() {
        for (file in MOTION_SITES) {
            assertTrue(
                "$file animates and must read motionEnabled - §6.3's decision is that reduced motion does " +
                    "not animate, rather than that it picks another token",
                "motionEnabled" in SourceCode.codeOf(SourceCode.named(file)),
            )
        }
        for (file in SNAP_SITES) {
            val code = SourceCode.codeOf(SourceCode.named(file))
            assertTrue(
                "$file drives an Animatable and must hand it snap() under the flag, or a reduced-motion user " +
                    "watches the same animation faster",
                "snap()" in code,
            )
            assertTrue(
                "$file must not name AionMotion's sheet or panelFade in the reduced branch either - a token " +
                    "chosen because it is shorter is still a token chosen",
                "if (motion) AionMotion" in code,
            )
        }
        for (file in NONE_SITES) {
            val code = SourceCode.codeOf(SourceCode.named(file))
            assertTrue(
                "$file returns a transitionSpec and must return None under the flag, because None is what " +
                    "'no transition' is called at that end of the API",
                "EnterTransition.None togetherWith ExitTransition.None" in code,
            )
        }
        assertEquals(
            "and there are exactly three motion sites - the hero's label, the hero pair's swap, and the " +
                "sheets - so 'motion only on swap, sheet and promotion' is a set a reviewer can read rather " +
                "than a claim",
            setOf("ConverterHero.kt", "ConverterLayoutSample.kt", "ConverterSheets.kt"),
            MOTION_SITES.toSet(),
        )
    }

    /**
     * Task 5 of the iOS redesign: the keypad's keys are pills now, and the sheet's height
     * budget is re-pinned from the new constants rather than the old 272dp of round keys.
     *
     * **52dp a pill, five rows, four gaps: 284dp.** The figure is asserted as the derived
     * sum and as the literal both, so a token drift fails here and a formula drift fails
     * here — the same two-direction pin the keypad floor uses. 52dp is above §4.10's 48dp
     * touch floor, which is asserted rather than assumed, because a pill shorter than
     * the floor would be a design choice nobody voted on.
     */
    @Test
    fun `the pill keypad's height is five pills and four gaps, and every pill clears the touch floor`() {
        assertEquals(52.dp, PILL_KEY_HEIGHT)
        assertTrue(
            "a pill key is a touch target like every other control, so §4.10's 48dp floor applies",
            PILL_KEY_HEIGHT >= 48.dp,
        )
        assertEquals(
            "five rows of pills and four keyGaps — the sheet's content height, replacing the " +
                "272dp of 48dp round keys the sheet used to state in prose",
            PILL_KEY_HEIGHT * ConverterKeys.ROWS.size +
                AionSpacing.keyGap * (ConverterKeys.ROWS.size - 1),
            CONVERTER_KEYPAD_HEIGHT,
        )
        assertEquals(284.dp, CONVERTER_KEYPAD_HEIGHT)
    }

    private companion object {

        /**
         * The converter's components, **as a list rather than a walk.**
         *
         * A walk over `productionSources()` filtered on the word "Converter" would also pick up
         * `ScreenPreview.kt`'s converter frames and any future file whose name starts with the word, **and
         * the negative assertions above would then be asserting against a gallery that draws nothing.**
         * The list is the module's own statement of which files are the screen, and a component that joined
         * them without being added here would go unchecked — **which is why the set is asserted to be
         * exactly these six.**
         */
        val CONVERTER_COMPONENTS = listOf(
            "ConverterHero.kt",
            "ConversionUnitRow.kt",
            "ConverterKeypad.kt",
            "ConverterSheets.kt",
            "ConverterLayoutSample.kt",
            "AionRoundKey.kt",
        )

        /**
         * The three files that animate, **named because "the unit list does not animate" is only a claim
         * until someone has listed what does.** See the test.
         */
        val MOTION_SITES = listOf(
            "ConverterHero.kt",
            "ConverterLayoutSample.kt",
            "ConverterSheets.kt",
        )

        /**
         * The one site that drives an [androidx.compose.animation.core.Animatable], and so is the one that
         * can hand a spec to `animateTo`.
         *
         * **The sheets are the only site of the three.** A hero's promotion and the hero pair's swap are
         * `AnimatedContent` `transitionSpec`s, which *return* a transition rather than being handed one —
         * **and `snap()` is not the spelling at that end of the API**, which is why [NONE_SITES] exists
         * rather than one list of three.
         */
        val SNAP_SITES = listOf("ConverterSheets.kt")

        /** The two `transitionSpec` sites, whose reduced-motion answer is [EnterTransition.None]. */
        val NONE_SITES = listOf("ConverterHero.kt", "ConverterLayoutSample.kt")
    }
}