package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.IconAction
import com.aion.calculator.designsystem.components.KeypadKeys
import com.aion.calculator.designsystem.components.KeyRole
import com.aion.calculator.designsystem.components.SampleChrome
import com.aion.calculator.designsystem.components.ScientificKeys
import com.aion.calculator.designsystem.components.rowWeight
import com.aion.calculator.designsystem.components.scientificRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two blocks' *shapes*, held against the phase-1 spec's own rows.
 *
 * **The plan's "Test: none new — this task is visual" was wrong, and this class is why.** The keypad's
 * bottom row is a decision §4.8 records and D10 reinforces, and the next person to read a keypad
 * without a backspace will assume it is an oversight and helpfully make room. A comment does not stop
 * that; a failing test does. The same is true of the scientific block's second row, of every
 * description, and of the correspondence between a row and its shifted form.
 *
 * **Every expectation below is a hand-written literal, not a value computed from the data.** A
 * comparison like `assertEquals(rows, scientificRows(false))` would pass whatever the data became;
 * these write out `2nd ( ) 10ˣ` because that is what the block draws and a reader can check it
 * against §4.6 in one glance.
 *
 * **`DEG` is not in the first row and not in either block, and that is this task's change.** [AngleMode]
 * argues that a caption naming the control cannot say which unit the user is in, so the display's
 * action row draws the live value; the block carried a second copy of the key that nothing drew, and
 * **its cell is what `10ˣ` fills.** `AngleStateTest` holds the angle state against the one control
 * that has it.
 *
 * **What this class cannot reach, stated once.** It reads *data*. It does not compose a screen, so it
 * says nothing about where anything lands, how tall a panel is, or whether a preview renders — this
 * module has no `ui-test` and no Robolectric and may not add either. Those are the user's to look at.
 */
class LayoutSampleTest {

    /**
     * The base layer is four rows of four, written out, and every row is full.
     *
     * **The `rowWeight` check and not `row.size`, because of the bottom keypad row.** Four *keys* is
     * the shape for three of these four rows and the shape would be wrong for the fourth, where `0`
     * spans two columns. `rowWeight` says the row divides its width into four and so is the same width
     * as the rows above it, which is the property a mis-weighted `0` breaks.
     *
     * **`10ˣ` is in row zero and the angle control is not, and both are this task's change.** The
     * bracket row used to be `2nd` `DEG` `(` `)` — four keys whose fourth was the angle control, which
     * the panel filtered out, so the row a user sees was three keys and a hole. `10ˣ` fills the cell
     * and the angle control belongs to the display's action row, so **every row here is four keys and
     * there is no hole anywhere in the panel.**
     */
    @Test
    fun `the base layer is four rows of four, as the phase 1 sketch draws them`() {
        assertEquals(4, ScientificKeys.PRIMARY_ROWS.size)
        assertEquals(
            "the block draws 2nd ( ) 10ˣ / sin cos tan log / ln √ x² π / e x^y ! x⁻¹",
            listOf(
                listOf("2nd", "(", ")", "10ˣ"),
                listOf("sin", "cos", "tan", "log"),
                listOf("ln", "√", "x²", "π"),
                listOf("e", "x^y", "!", "x⁻¹"),
            ),
            ScientificKeys.PRIMARY_ROWS.map { row -> row.map { it.label } },
        )
        for (row in ScientificKeys.PRIMARY_ROWS) {
            assertEquals("a base-layer row is four keys wide", 4, row.size)
            assertEquals("a base-layer row must divide its width into four", 4, rowWeight(row))
        }
    }

    /**
     * The second layer is four rows of four, written out, and every row is full.
     *
     * **Four rows against the base layer's four, and the equality is the assertion.** The shape this
     * replaces was three rows, so pressing `2nd` made the panel lose a row and resize under the finger
     * that pressed it. **`2nd` swaps what is in the cells and not how many cells there are**, which is
     * what the base layer's own fourth row — `e x^y ! x⁻¹` — already established for the other state, and
     * a second layer implemented as an append rather than a substitution would draw eight rows.
     *
     * **`log_b` is the first cell of the fourth row, and its absence for one task was the one deletion
     * in this block nobody asked for.** It had a key, it had `KeypadTest` holding its insert text apart
     * from `log`'s, and it went when the layer was made to fit twelve cells; the ruling restored it
     * rather than re-deciding it. **The three cells beside it are the inverse hyperbolics** — `arcsinh`
     * `arccosh` `arctanh` — because the layer carries `sin cos tan` beside `cot sec csc` beside
     * `arcsin arccos arctan` and `sinh cosh tanh` beside nothing at all, and those three are the only
     * functions in the engine's registry with no key anywhere in the app.
     *
     * **`coth` is still not here and `arccot` is still the user's own twelfth cell**, so the exclusion the
     * user's list made is untouched by this task: the three new cells fill a gap beside the hyperbolics,
     * not one beside `arccot`.
     */
    @Test
    fun `the second layer is four rows of four, so 2nd does not resize the panel`() {
        assertEquals(4, ScientificKeys.SECOND_ROWS.size)
        assertEquals(
            "2nd swaps in cot sec csc / sinh cosh tanh arcsin / arccos arctan arccot |x| / log_b and the " +
                "three inverse hyperbolics",
            listOf(
                listOf("2nd", "cot", "sec", "csc"),
                listOf("sinh", "cosh", "tanh", "arcsin"),
                listOf("arccos", "arctan", "arccot", "|x|"),
                listOf("log_b", "arcsinh", "arccosh", "arctanh"),
            ),
            ScientificKeys.SECOND_ROWS.map { row -> row.map { it.label } },
        )
        for ((index, row) in ScientificKeys.SECOND_ROWS.withIndex()) {
            assertEquals("second-layer row $index is four keys wide", 4, row.size)
            assertEquals("second-layer row $index divides its width into four", 4, rowWeight(row))
        }
        assertEquals(
            "and the layer is sixteen keys, none of them the base layer's except 2nd",
            16,
            ScientificKeys.SECOND_ROWS.flatten().size,
        )
        assertEquals(
            "the two layers share exactly one key, and it is the shift control: every other key would " +
                "be a caption drawn twice on one panel",
            setOf(ScientificKeys.SHIFT_KEY),
            ScientificKeys.PRIMARY_ROWS.flatten().toSet() intersect
                ScientificKeys.SECOND_ROWS.flatten().toSet(),
        )
    }

    /** The shift key is one object in both layers, so the latch and the drawn key cannot be two keys. */
    @Test
    fun `the shift key is the very same object in both layers`() {
        assertEquals("the shift key is the first key of the base layer's first row", "2nd", ScientificKeys.SHIFT_KEY.label)
        assertSame(
            "the base layer holds the module's own shift key, not an equal copy",
            ScientificKeys.SHIFT_KEY,
            ScientificKeys.PRIMARY_ROWS[0][0],
        )
        assertSame(
            "the second layer holds the very same object: KeyBlock compares every drawn key against " +
                "one shift key, and two equal copies would leave the drawn half and the pressed half " +
                "reading different objects",
            ScientificKeys.SHIFT_KEY,
            ScientificKeys.SECOND_ROWS[0][0],
        )
        assertSame(
            "and the shift is a real toggle rather than one key per layer",
            scientificRows(secondActive = true)[0][0],
            scientificRows(secondActive = false)[0][0],
        )
        // **And it is the same *cell*, which is a different claim from the same key.** `KeyBlock` gives
        // each key a `Row` weight of `key.columns` and no weight at all for anything else, so the cell
        // one key sits in is the whole of how wide it draws: a key alone in a four-column row would be
        // the full width, and three keys in one would each be a third wider than everything beneath.
        // **`2nd` is cell one of row zero in both layers, both rows hold four one-column keys, and every
        // other row is four wide too — so the latch is a quarter of the panel wide above and below the
        // toggle and does not move when it is pressed.** The base layer's first row was once three keys
        // beside a hole, which is what this exists to catch the return of.
        assertEquals("2nd spans one column, as every key in either panel row does", 1, ScientificKeys.SHIFT_KEY.columns)
        for (layer in listOf("base" to ScientificKeys.PRIMARY_ROWS, "second" to ScientificKeys.SECOND_ROWS)) {
            for ((index, key) in layer.second[0].withIndex()) {
                assertEquals(
                    "the $index key of the ${layer.first} layer's first row is one column wide, so the " +
                        "whole row divides into four and 2nd draws a quarter of the panel",
                    1,
                    key.columns,
                )
            }
        }
    }

    /**
     * The keypad is five rows of four, and the bottom row is `0` spanning two, `.`, `=`.
     *
     * **The three assertions on the bottom row are three separate decisions and any one of them can
     * be undone alone.** A `0` that spans one column leaves a hole; a `0` that spans three pushes `=`
     * off the row; and a `0` that spans two with the row *not* summing to four means a key has gone
     * missing from it. The last row's length is therefore checked as its sum and its labels are
     * checked as literals, and `BOTTOM_ROW_INDEX` is a named constant so the test is not restating a
     * `4` that could be miscounted on both sides at once.
     */
    @Test
    fun `the keypad is five rows of four and its bottom row is a doubled zero a point and an equals`() {
        assertEquals(5, KeypadKeys.ROWS.size)
        for ((index, row) in KeypadKeys.ROWS.withIndex()) {
            if (index == KeypadKeys.BOTTOM_ROW_INDEX) continue
            assertEquals("keypad row $index is four keys wide", 4, row.size)
            assertEquals("keypad row $index must divide its width into four", 4, rowWeight(row))
        }
        val bottom = KeypadKeys.ROWS[KeypadKeys.BOTTOM_ROW_INDEX]
        assertEquals(
            "the bottom row is 0 (span 2) · . · =, three keys and four columns",
            listOf("0", ".", "="),
            bottom.map { it.label },
        )
        assertEquals("0 spans two columns", 2, bottom[0].columns)
        assertEquals("the other two span one each", listOf(1, 1), bottom.drop(1).map { it.columns })
        assertEquals("the bottom row is still four columns wide", 4, rowWeight(bottom))
    }

    /**
     * No backspace is on the keypad, and it is in the display's action row instead.
     *
     * **Both halves, because either alone can be satisfied by a wrong screen.** An assertion that the
     * keypad has no backspace passes on a screen that has no backspace anywhere; an assertion that the
     * action row has one passes on a screen that also has one on the keypad. D10 is a statement about
     * *where* it is, so the test says both.
     *
     * The search is over labels *and* descriptions rather than over labels only, so moving the control
     * to a key whose caption is a glyph and whose description is the word does not slip past it.
     */
    @Test
    fun `no backspace is on the keypad, and it is in the display action row`() {
        val word = KeypadKeys.BACKSPACE_LABEL
        val blocks = listOf(
            "keypad" to KeypadKeys.ROWS,
            "base layer" to ScientificKeys.PRIMARY_ROWS,
            "second layer" to ScientificKeys.SECOND_ROWS,
        )
        for (block in blocks) {
            for ((rowIndex, row) in block.second.withIndex()) {
                for (key in row) {
                    assertFalse(
                        "the ${block.first} row $rowIndex has a key named '$word' as its label",
                        key.label.contains(word, ignoreCase = true),
                    )
                    assertFalse(
                        "the ${block.first} row $rowIndex describes a key as '$word'",
                        key.contentDescription.contains(word, ignoreCase = true),
                    )
                }
            }
        }
        assertTrue(
            "D10 puts backspace in the display's action row, and the sample must build it there",
            SampleChrome.ACTION_ROW.contains(IconAction.BACKSPACE),
        )
        assertFalse(
            "the toolbar is for screen-level destinations, not for editing the expression",
            SampleChrome.TOOLBAR.contains(IconAction.BACKSPACE),
        )
    }

    /**
     * Every key in every block is named, and no key is named after its own caption.
     *
     * **§4.10's rule, and the reason it is a test rather than a review item.** "Every key has a
     * `contentDescription` naming the action, not the glyph" is the rule; a key written as
     * `contentDescription = label` satisfies it in the source and fails it on a device, because the
     * only difference is whether somebody typed the same string twice. [KeySpec]'s `init` already
     * refuses a *blank* description at construction — this is the half it deliberately does not guard,
     * so that the assertion is about the inventory rather than about the guard.
     *
     * **Both layers are covered, and that is the change this task makes to the count.** A description
     * added to the base layer and forgotten on the second layer is the likeliest miss, and the second
     * layer's fifteen keys that had no test over their descriptions at all are the reason the walk goes
     * over the whole of it.
     */
    @Test
    fun `every key names its action and none is named after its own glyph`() {
        val everyKey = KeypadKeys.ROWS.flatten() +
            ScientificKeys.PRIMARY_ROWS.flatten() +
            ScientificKeys.SECOND_ROWS.flatten()
        for (key in everyKey) {
            assertTrue("'$key' has a blank description", key.contentDescription.isNotBlank())
            assertFalse(
                "'${key.label}' is described as itself, which is the glyph rather than the action",
                key.contentDescription == key.label,
            )
        }
        assertEquals(
            "the keypad's 19 keys, the base layer's 16 and the second layer's 16 — and the shift key is " +
                "in both layers, so the union is 50",
            50,
            everyKey.size - 1,
        )
        assertEquals(
            "and the union really is 50: the shift key is counted once",
            50,
            (KeypadKeys.ROWS.flatten() +
                ScientificKeys.PRIMARY_ROWS.flatten() +
                ScientificKeys.SECOND_ROWS.flatten()).toSet().size,
        )
    }

    /**
     * The shift chooses between two whole layers and touches nothing inside either.
     *
     * **The identity walk is the half with teeth and it is nearly everything now.** `2nd` replaces
     * four rows with four others, so comparing the two layers by equality would pass a substitution
     * of some other table; **asserting that the two layers share exactly one key, and that it is the
     * shift control, says the swap happened at the level of the block and nowhere else.**
     *
     * **`scientificRows` returns the two tables themselves rather than copies**, which is what makes
     * `===` on the whole row list meaningful — the alternative would be a rebuilt block, and a rebuilt
     * block is the second copy of the table every "an accessor and not a second set of tables"
     * comment in this module is against.
     *
     * **The row counts are asserted equal to each other, because that is the ruling.** The second layer
     * used to be three rows, so this assertion was the difference between "the second layer is
     * shorter" and "the shift did nothing"; there is now nothing to tell apart, and the defect it can
     * still see is a layer that grew a fifth row and made the panel taller under the finger pressing it.
     */
    @Test
    fun `the shift replaces the whole block and only while it is active`() {
        val off = scientificRows(secondActive = false)
        val on = scientificRows(secondActive = true)
        assertEquals("the base layer is four rows", 4, off.size)
        assertEquals("and the second layer is four too, so the panel does not resize", 4, on.size)
        assertSame("the base layer is the module's own table, not a copy", ScientificKeys.PRIMARY_ROWS, off)
        assertSame("and so is the second layer", ScientificKeys.SECOND_ROWS, on)
        assertNotEquals("2nd substituted nothing: the two states are the same table", off, on)
        assertEquals(
            "the shift key is the first key of the first row of either layer",
            "2nd",
            ScientificKeys.SHIFT_KEY.label,
        )
        for (row in ScientificKeys.PRIMARY_ROWS + ScientificKeys.SECOND_ROWS) {
            assertEquals(
                "every scientific key is the FUNCTION tier",
                setOf(KeyRole.FUNCTION),
                row.map { it.role }.toSet(),
            )
        }
    }
}
