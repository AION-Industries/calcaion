package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.AngleMode
import com.aion.calculator.designsystem.components.KeyGridPopupContent
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.KeypadTables
import com.aion.calculator.designsystem.components.rowWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the `f(x)` panel carries, held as an inventory rather than as a comment about one.
 *
 * ## The defect this file is written against, and it is the project's third instance
 *
 * **Task 3's mutation M3 dropped the whole scientific block from `:app`'s `spec` to `key` lookup and
 * the pre-existing containment test — "every spec the sample draws is in the map" — stayed green.** It
 * was green because it asked one question: every spec on screen is in the map. It never asked the
 * other, which is that the map holds the keys it is supposed to hold, so a lookup missing *every* panel
 * key satisfied it perfectly. **Only an equality against a written-out inventory caught it.**
 *
 * **So the first test below is an `assertEquals` against a written-out list of the approved table, and
 * not a containment check, a size check or a search.** A containment assertion cannot fail on a missing
 * key, and a count alone cannot either — sixteen keys with the wrong sixteen is still sixteen.
 * **Deleting one entry from the written inventory turns this red.**
 *
 * ## What changed when the second layer arrived, and it is most of this class
 *
 * **The panel used to be the published block *less the angle key*, and the filter was the substance of
 * the first and fourth tests here.** The angle control has left the block itself, so the panel is now
 * the block in the layer the latch names: four rows of four in both states, **sixteen keys either way,
 * and no empty cell anywhere in either.** The fourth test has changed subject rather than disappeared —
 * it now asserts that *no* layer holds the angle control, which is the decision `10ˣ` was needed for.
 *
 * **The second layer grew a fourth row, so the panel no longer resizes when `2nd` is pressed.** It used
 * to be three rows against the base layer's four, which meant a key-row disappeared under the finger
 * that had just pressed the shift. **Both layers are four rows of four now**, and the first test below
 * asserts that as a count rather than leaving it to the reader's arithmetic.
 *
 * ## What this file cannot reach, and it is the whole of Task 5
 *
 * **Nothing about the panel is verified except its contents.** This module has `junit` and no
 * `ui-test`, so the matte fill, the position beside `f(x)`, the 200ms/140ms motion, the scrim, the
 * bottom-inset compensation and whether the panel resizing by a row when `2nd` is pressed reads well
 * are all KDoc and a device. **No source grep stands in for them, and the omission is deliberate** —
 * the project holds two recorded instances of a source-reading test that passed for the wrong reason,
 * and one of them existed to prove something a grep cannot prove.
 */
class KeyGridPopupContentTest {

    /**
     * The panel is sixteen keys in each of its two layers, both written out.
     *
     * **Every expectation here is a hand-written literal, and that is the requirement rather than a
     * convenience.** `LayoutSampleTest` sets the precedent for the whole module: a comparison against a
     * value computed from the data passes whatever the data becomes, and the point of the inventory is
     * that it can disagree. **So both grids are written down here exactly as the design records them,
     * and a reader can check all thirty-two captions against the document in one glance.**
     *
     * **Both layers, because the second one is a drawn state rather than a hypothetical one.** `2nd`
     * replaces four rows with four others, so the second layer is the only place the substitution is
     * visible at all.
     *
     * **The row widths are asserted as sums and not as key counts**, and **every row of every layer
     * divides into four.** That is the property `10ˣ` was added for: the panel's first row used to be
     * three keys in a four-column grid, `KeyBlock` weights a cell by `key.columns`, and three one-column
     * cells each rendered a third wider than every key beneath them. Task 5 settled the picture by
     * padding the row with an empty cell; **a key in that cell makes the question disappear, and this
     * assertion is what would go red if it came back.**
     *
     * **The key counts are asserted separately from the row shapes.** A panel that lost its last key
     * *and* gained one elsewhere would keep every row four wide and pass every row-level assertion.
     */
    @Test
    fun `the panel is the approved base layer of sixteen and second layer of sixteen`() {
        val base = listOf(
            listOf("2nd", "(", ")", "10ˣ"),
            listOf("sin", "cos", "tan", "log"),
            listOf("ln", "√", "x²", "π"),
            listOf("e", "x^y", "!", "x⁻¹"),
        )
        val shifted = listOf(
            listOf("2nd", "cot", "sec", "csc"),
            listOf("sinh", "cosh", "tanh", "arcsin"),
            listOf("arccos", "arctan", "arccot", "|x|"),
            listOf("log_b", "arcsinh", "arccosh", "arctanh"),
        )
        for ((secondActive, expected) in listOf(
            false to base,
            true to shifted,
        )) {
            val panel = KeyGridPopupContent.rows(secondActive)
            assertEquals(
                "the panel with 2nd $secondActive is not the grid the design approved, so it is not the " +
                    "shape the user asked for",
                expected,
                panel.map { row -> row.map { it.label } },
            )
            assertEquals(
                "the panel is four rows with 2nd $secondActive, and it was three in the second state " +
                    "until the fourth row was restored",
                4,
                panel.size,
            )
            assertEquals(
                "the panel is sixteen keys with 2nd $secondActive — the shift, two brackets, ten more " +
                    "in the bracket row's fourth cell, and fifteen functions",
                16,
                panel.flatten().size,
            )
            for ((index, row) in panel.withIndex()) {
                assertEquals(
                    "panel row $index is four keys wide with 2nd $secondActive, so every key in it is " +
                        "exactly as wide as a key in the rows below",
                    4,
                    rowWeight(row),
                )
            }
        }
    }

    /**
     * The panel *is* the published block, and every key in it is that block's own.
     *
     * **This file used to hold a set equality against the block less the angle key, and there is no
     * filter left to hold.** The angle control left the block for the display's action row, so
     * [KeyGridPopupContent.rows] is the block and the identity walk below is the whole of what is left
     * to assert about provenance — **and it is not nothing**: a panel rebuilt from equal copies of the
     * specs would satisfy the written inventory above perfectly while drifting from `ScientificKeys` on
     * the next edit to a description, which is the failure this file exists for.
     *
     * **`assertSame` on the row lists as well as on the keys, because `scientificRows` answers with the
     * two tables themselves.** A caller that got a rebuilt list would still hand back the module's own
     * keys, so the key walk alone cannot see it — and a rebuilt list is the second copy of a table that
     * every "an accessor and not a second set of tables" comment in this module is against.
     */
    @Test
    fun `the panel is the published block itself, and every key is that block's own`() {
        for (secondActive in listOf(false, true)) {
            val published = KeypadTables.scientific(secondActive = secondActive)
            val panel = KeyGridPopupContent.rows(secondActive)
            assertSame(
                "the panel with 2nd $secondActive is a rebuilt list rather than the published block, so " +
                    "a change to one of them would not reach the other",
                published,
                panel,
            )
            val publishedKeys = published.flatten()
            for (key in panel.flatten()) {
                assertTrue(
                    "'$key' with 2nd $secondActive is an equal copy rather than the design system's own " +
                        "key, so a caption edited in ScientificKeys would not reach the panel",
                    publishedKeys.any { it === key },
                )
            }
            assertEquals(
                "and the panel holds exactly what the block holds",
                publishedKeys.size,
                panel.flatten().size,
            )
        }
    }

/**
     * `2nd` substitutes a whole second layer, and the two layers share exactly one key.
 *
 * **The shared-key count is the assertion with teeth.** The old shape replaced one row of four, so the
 * interesting claim was that the *other* three rows were untouched — which an identity walk over row
 * indices could say. **The two layers now share one key out of sixteen and sixteen**, so "the
 * substitution happened at the level of the block and nowhere else" is exactly a statement about the
 * intersection, and a `2nd` wired to a partial merge would pass a row-width check and fail this.
 *
 * **[shiftKey] is asserted by caption once, and the identity comes from the intersection.** A
 * `label == "2nd"` comparison is §4.8's forbidden dispatch and would reintroduce the WinForms
 * failure, so the predicate compares [KeySpec]s; what the caption assertion adds is that the key
 * being compared is the one the reader expects, which identity alone cannot say.
 *
 * **Both layers are four rows, and that is what `2nd` no longer does.** It used to be three in the
 * second state, so the panel lost a key-row under the finger that pressed the shift. **A model-level
 * row count is the closest this repository can get to that picture** — `KeyBlock` lays out one `Row`
 * per row of the list it is handed at [com.aion.calculator.designsystem.components.AionSpacing] key
 * height each — **and whether a panel that resizes nothing reads well on a device is not in this
 * repository's reach.**
 */
    @Test
    fun `2nd substitutes a whole second layer, and the two share one key`() {
        val off = KeyGridPopupContent.rows(secondActive = false)
        val on = KeyGridPopupContent.rows(secondActive = true)
        assertEquals("the base layer is four rows", 4, off.size)
        assertEquals("and the second layer is four, so the panel does not resize", 4, on.size)
        assertEquals(
            "the two layers share exactly one key, and it is the shift control — every other shared key " +
                "would be a caption drawn twice on one panel, and the panel shows only one layer at a time " +
                "so it would not even be visible",
            listOf(KeyGridPopupContent.shiftKey),
            off.flatten().filter { key -> key in on.flatten() },
        )
        assertFalse(
            "2nd substituted nothing: the two layers are equal, which is a control that does nothing " +
                "when pressed",
            off == on,
        )
    }

    /**
     * Exactly one key in the panel is the shift control, in both layers — and none outside it.
     *
     * **The count is the assertion, and it is a count because "mark them all" is the regression.** A
     * membership test — `assertTrue(panel.any { isShift(it) })` — is satisfied for ever by a predicate
     * that answers `true` for every key, and the visible result of that is a panel in which every key
     * carries the latched indicator. **Asserting the *list* of matching keys rather than a boolean
     * makes the length part of the expectation, and the failure message names them.**
     *
     * **Both layers, and the second one is the state that matters.** `2nd` replaces four rows of four
     * with four rows of four, so a predicate implemented against a row's position rather than against
     * the spec would find nothing in the base layer and several in the second.
     *
     * **The keypad is walked too, and that is the other direction of the same question.** The panel is
     * drawn *over* the keypad, so both blocks are on screen at once; a predicate that accepted a
     * keypad key would put a latched indicator on a key underneath the panel, where nobody would be
     * able to explain it.
     */
    @Test
    fun `exactly one key in the panel is the shift control, and no key of the keypad is`() {
        assertEquals(
            "the shift control is 2nd, and it is named by identity rather than by this comparison — " +
                "the assertion exists so a reader can see which key the count below is counting",
            "2nd",
            KeyGridPopupContent.shiftKey.label,
        )
        for (secondActive in listOf(false, true)) {
            val shifts = KeyGridPopupContent.rows(secondActive).flatten()
                .filter(KeyGridPopupContent::isShift)
            assertEquals(
                "exactly one key in the panel may be the shift control with 2nd $secondActive, and " +
                    "${shifts.size} answered yes: ${shifts.map { it.label }}",
                listOf(KeyGridPopupContent.shiftKey),
                shifts,
            )
        }
        assertEquals(
            "the panel is drawn over the keypad, so a keypad key the predicate accepts would carry a " +
                "latched indicator on a key underneath the panel",
            emptyList<KeySpec>(),
            KeypadTables.basic.flatten().filter(KeyGridPopupContent::isShift),
        )
    }

    /**
     * The panel carries no angle key in either unit, because the display's action row owns that value.
     *
     * **This is the one key the panel deliberately does *not* have, and it used to be a filter this
     * object performed.** The one-keypad ruling keeps `DEG`/`RAD` in the action row — where it already
     * was and where it draws the live unit rather than the control's name — and `AngleMode`'s own KDoc
     * calls the second control "very likely wrong". **The key has now left the block too, and the cell
     * it stood in is `10ˣ`'s**, so this is no longer a filter that could be forgotten: a layer that grew
     * one back would put two controls for one value on a screen that draws the keypad and the panel
     * together, and the set equality above would go red with a message about an invented key rather
     * than about this decision.
     *
     * **The captions are checked as well as the specs, and that is the one assertion here the written
     * inventory does not make redundant — because the two tests guard opposite errors.** The written
     * inventory fails when the *code* drifts from the approved shape, and it goes green the moment
     * somebody updates the inventory to match a code that grew a `DEG`. **This one holds the line on
     * the decision whatever the inventory says.**
     *
     * **Both layers are walked and the *count* of two specs is asserted first**, so neither loop can
     * quietly narrow to one key and stop being that guard.
     */
    @Test
    fun `the panel carries no angle key in either unit, because the action row owns that value`() {
        assertEquals(
            "the two angle specs are different keys, so this test is asking about two and not one",
            2,
            angleKeys.size,
        )
        val everyKey = listOf(false, true).flatMap { KeyGridPopupContent.rows(it).flatten() }
        for (key in everyKey) {
            assertFalse(
                "'${key.label}' is the angle control, and the display's action row already draws it — " +
                    "two controls for one value, which is the duplicate this design removes",
                key in angleKeys,
            )
        }
        val captions = everyKey.map { it.label }.toSet()
        for (key in angleKeys) {
            assertFalse(
                "no key in the panel is captioned '${key.label}' either, and a rebuilt KeySpec would " +
                    "satisfy every identity check above while being the same duplicate",
                key.label in captions,
            )
        }
    }

    /**
 * The panel is exactly as tall in both states, which is what pressing `2nd` must not change.
 *
 * **This is the first test in the file written against a ruling rather than against an inventory, and
 * the inventory tests beside it would all have stayed green without it.** Both grids could have been
 * edited together into three rows each, or into five rows each, and every caption assertion in this
 * class would have agreed — **what is pinned here is that the two states are the same size**, not what
 * is in either of them.
 *
 * **The row count is the whole of the arithmetic, and it is the right figure rather than the key
 * count.** `KeyBlock` lays out one `Row` per row of the list it is handed, every row's height is
 * [com.aion.calculator.designsystem.token.AionSpacing.keyHeight], and the gaps between them are
 * `Arrangement.spacedBy(AionSpacing.keyGap)` — so a block of four rows and a block of four rows are the
 * same height whatever is inside them, and a block of three is one row shorter by exactly
 * `keyHeight + keyGap`. **A key-count comparison would miss the case that matters**: the second layer
 * used to hold twelve keys against the base layer's sixteen and was a row shorter, but the two facts
 * are independent, and a layer given thirteen keys in three rows would still be shorter.
 *
 * **Nothing here composes anything.** Whether the panel's own container, its 200ms/140ms motion and the
 * chevron that opens it read well at one height in both states is the device's answer.
 */
    @Test
    fun `the panel is the same height in both states, so pressing 2nd does not resize it`() {
        val off = KeyGridPopupContent.rows(secondActive = false)
        val on = KeyGridPopupContent.rows(secondActive = true)
        assertEquals(
            "the two states hold a different number of rows, so the panel resizes when 2nd is pressed",
            off.size,
            on.size,
        )
        assertEquals(
            "and every row in either state is exactly one key-height of content, so the row count is " +
                "the whole of the height",
            off.map { rowWeight(it) },
            on.map { rowWeight(it) },
        )
    }

    /**
     * The two specs the angle control is drawn as, read from the file that owns both strings.
     *
     * **Built from [AngleMode.specFor] rather than written out, for the reason the whole module argues
     * for accessors over copies**: a literal `KeySpec("DEG", "switch to radians", …)` in this file is a
     * second copy of a caption and a description that exist so that no screen reader is handed a
     * control describing the state it is already in. **The key would agree with the owner today and
     * disagree the next time a caption was reworded**, and the identity assertions above would then be
     * asserting a fiction.
     */
    private val angleKeys: Set<KeySpec> = setOf(
        AngleMode.specFor(inDegrees = true),
        AngleMode.specFor(inDegrees = false),
    )
}
