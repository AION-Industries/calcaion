package com.aion.calculator

import com.aion.calculator.core.COG_KEYPAD
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorKeyKind
import com.aion.calculator.core.KeypadEntry
import com.aion.calculator.core.SECOND_BLOCK
import com.aion.calculator.core.beginsOperand
import com.aion.calculator.core.cogBlock
import com.aion.calculator.core.keypadFor
import com.aion.calculator.core.specFor
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.ExpressionError
import com.aion.calculator.core.engine.errorOrNull
import com.aion.calculator.designsystem.components.KeyRows
import com.aion.calculator.designsystem.components.KeypadTables
import com.aion.calculator.ui.keysFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app's key inventory and the two tables it draws them from, held as data.
 *
 * These are JVM tests over four-value rows, which is the only reason the rows are data: a keypad
 * composed in place is a picture, and a picture cannot be asserted without a composition. Nothing
 * here needs `AndroidJUnit4` and nothing here touches the engine.
 *
 * **The sixth test is the one that carries the file, and it got stronger by stopping to ask what it
 * was comparing.** Everything else here checks the app against itself, which is worth doing and is not
 * the same thing: an earlier draft of the key enum and both layouts were internally consistent and
 * drew seven keys phase-1 §4.6 never had while dropping nine it did. Only the sixth can see that,
 * because [KeypadTables] publishes the very objects the screen renders — so an app that drifts from
 * them is drawing a keypad the spec never had, and nothing in `:app` would otherwise notice. **It
 * compares whole [com.aion.calculator.designsystem.components.KeySpec]s and not labels**, which is
 * what let `PI`'s description, `log`'s description, `POWER`'s role and the angle key's caption and
 * description all diverge while every label still agreed. **It walked all four states of the
 * block while the block had two of them, and Task 6 deleted the second dimension**: the angle key left
 * the block for the display's action row, so there are two combinations and not four. **What replaced
 * the fourth walk is a test that the block is *identical* in both angle units**, which makes a re-added
 * angle key inside it a red assertion rather than an unexamined row.
 *
 * **Task 3 changed what "two layouts" means and this class now says one table and one block.** There is
 * one keypad: [keypadFor] takes no mode and returns five rows, and the scientific rows come from
 * [cogBlock] — the panel's. **So the tests that walked both modes now walk the keypad's rows and the
 * block's two layers separately, and the two are still compared against the same published tables**,
 * which is the arrangement that makes the cross-module check worth anything.
 */
class KeypadTest {

    @Test
    fun `a key carries insert text if and only if its kind is INSERT`() {
        // Exactly `""` for the other four kinds, not merely "blank": an INSERT key that inserted
        // nothing would be a key that does nothing while looking as though it worked, and a
        // COMMIT/CLEAR/TOGGLE key with text in it would insert and then also toggle or commit.
        for (key in CalculatorKey.entries) {
            if (key.kind == CalculatorKeyKind.INSERT) {
                assertTrue("$key is ${key.kind} and inserts nothing at all", key.insert.isNotEmpty())
            } else {
                assertEquals("$key is ${key.kind} and must insert nothing", "", key.insert)
            }
        }
    }

    @Test
    fun `every key names its action and none is named after its own glyph`() {
        // §4.10's rule, over the app's inventory rather than over the design system's — the two
        // are separate tables, so the design system's own suite holding it says nothing about this
        // one. `EULER` is the key that earns the test: its label is `e`, and a description written
        // as `e` is the one key in this table whose name is its glyph.
        for (key in CalculatorKey.entries) {
            assertTrue("'$key' has a blank description", key.contentDescription.isNotBlank())
            assertFalse(
                "'${key.label}' is described as itself, which is the glyph and not the action",
                key.contentDescription == key.label,
            )
        }
    }

    @Test
    fun `an implicit multiply follows a digit, a constant or a function and never an operator, a reciprocal or a power, and the last group is where a text rule fails`() {
        // **The name names the last group because that is where the discrimination is.** Replacing
        // `beginsOperand` with the text-derived `insert.isNotEmpty() && !insert.endsWith("(")` fails
        // this test and no other in the class, and it disagrees with **six of the eight keys below**.
        // Measured, not argued — see the report.
        val operandKeys = CalculatorKey.entries.filter { it.beginsOperand() }.toSet()

        // A digit and a constant: the two the text rule happens to get right, because their inserts
        // are neither empty nor a call.
        for (key in listOf(CalculatorKey.DIGIT_7, CalculatorKey.PI)) {
            assertTrue("$key begins an operand, and this test says it must", key in operandKeys)
        }

        // **Functions that open a value, and the text rule is wrong about every one of them.** It
        // reads `sin(`, `sqrt(` and `(` as "the previous term already ends in a call", so it answers
        // `false` where the answer is `true`. `2` then `√` is `2*sqrt(` and evaluates; the `false`
        // reading makes it `2sqrt(`, which does not parse at all — `parseBinary` returns its left
        // operand as soon as `peek()` is not a `Token.Op`, so the parse stops on the identifier and
        // then throws "end of expression".
        for (key in listOf(CalculatorKey.SINE, CalculatorKey.SQUARE_ROOT, CalculatorKey.OPEN_PAREN)) {
            assertTrue("$key begins an operand, and this test says it must", key in operandKeys)
        }

        // **And keys that continue a term, which is the half the text rule cannot express.** It
        // reads `^`, `^(-1)` and `+` as the start of a value because none of them ends in `(`, so it
        // answers `true` where the answer is `false`. `x⁻¹` is the sharpest of the three: it inserts
        // `^(-1)`, so `4` then `x⁻¹` is `4^(-1)` and must never become `4*^(-1)`.
        for (key in listOf(CalculatorKey.ADD, CalculatorKey.RECIPROCAL, CalculatorKey.POWER)) {
            assertFalse("$key begins an operand, and this test says it must not", key in operandKeys)
        }
    }

    @Test
    fun `the keypad is five rows and every row accounts for four columns`() {
        // Rows and column sums, and the name says which is which, because §4.8's bottom row is
        // `0` (span 2) · `.` · `=`: three entries that still fill four columns. A check on a row's
        // *length* would call that row short, so it is the sum that says the row is full — and the
        // sum is what the design system's own `rowWeight` computes.
        val rows = keypadFor()
        assertEquals("the keypad's row count, and there is only one keypad now", 5, rows.size)
        for ((index, row) in rows.withIndex()) {
            assertEquals(
                "row $index accounts for four columns",
                4,
                row.sumOf { it.spec.columns },
            )
        }
    }

    @Test
    fun `the scientific block is four rows in both of its layers`() {
        assertEquals("the base layer's row count", 4, COG_KEYPAD.size)
        assertEquals(
            "the second layer's row count, and it is four so that pressing 2nd does not resize the panel",
            4,
            SECOND_BLOCK.size,
        )
        // Four in both, and that is the assertion worth its lines: `2nd` **replaces** the whole block
        // rather than appending to it, so a shift implemented as an append would grow the panel by four
        // rows — the defect D10's inset rules are already paying for on the keypad. **It is no longer
        // stacked above anything**, so the count this file used to assert as nine is now each layer's
        // own. **The second layer was three rows until this task**, and pressing `2nd` took a key-row out
        // of the panel under the finger that pressed it; one figure for both states is what holds that.
        for (secondActive in listOf(false, true)) {
            assertEquals(
                "the block is four rows with 2nd $secondActive",
                4,
                cogBlock(secondActive = secondActive).size,
            )
            for ((index, row) in cogBlock(secondActive = secondActive).withIndex()) {
                assertEquals(
                    "row $index of the block with 2nd $secondActive must divide its width into four",
                    4,
                    row.sumOf { it.spec.columns },
                )
            }
        }
        assertNotEquals(
            "and the two layers are the same rows, so 2nd does nothing when pressed",
            COG_KEYPAD,
            SECOND_BLOCK,
        )
    }

    @Test
    fun `every drawn key is the design system's own spec, value for value`() {
        // **The test that would have caught the invented keypad, held against the objects the screen
        // actually draws rather than against a restatement of them here — and now against whole
        // specs.** `KeySpec` is a data class of four values, so one `assertEquals` on two `KeyRows`
        // compares the label, the contentDescription, the role and the column span of every key at
        // once, and the failure names the position and prints all four. The labels-only version of
        // this test passed while four keys disagreed on a value no label shows.
        assertEquals(
            "the keypad proper has drifted from KeypadTables.basic",
            KeypadTables.basic,
            specsOf(keypadFor()),
        )
        // The block, through `scientific(secondActive)` — the design system's own published form, which
        // is what `cogBlock` builds the app's rows against. **Both layers, because the second one is a
        // drawn state and not a suggestion.** `2nd` swaps the whole block and no key in either depends on
        // the angle unit, so the two states are the two combinations there are.
        for (secondActive in listOf(false, true)) {
            assertEquals(
                "the scientific block has drifted from scientific(secondActive=$secondActive)",
                KeypadTables.scientific(secondActive),
                specsOf(cogBlock(secondActive)),
            )
        }
        // The second layer on its own. The comparison above could pass with `2nd` swapping some other
        // table, which is why this is here and not folded into them.
        assertEquals(
            "the second layer has drifted from KeypadTables.shiftRows",
            KeypadTables.shiftRows,
            specsOf(SECOND_BLOCK),
        )
        // **The one key the two layers share, and it is the very same entry rather than an equal one.**
        // `KeyGridPopup` hands `KeyBlock` one `shift` key and `KeyBlock` compares every drawn key
        // against it, so two equal entries would leave the drawn half and the pressed half reading
        // different objects — and an `equals` comparison cannot see that at all.
        assertSame(
            "the two layers hold equal copies of the shift key rather than the same entry",
            COG_KEYPAD[0][0].spec,
            SECOND_BLOCK[0][0].spec,
        )
    }

    @Test
    fun `no two keys that insert text insert the same text, which is how log and log_b were one key twice`() {
        // **`log_b` inserted `log(` — byte for byte what `log` inserts** — so two keys on two rows,
        // with two captions and two descriptions, did exactly the same thing, and the key that says
        // "a chosen base" was doing base ten. No comparison of drawn specs can see this: `insert` is
        // not one of `KeySpec`'s four values, so the sixth test passes with either text in place.
        // That is why this is a test of its own rather than another assertion in that one.
        //
        // **`logb(1024, 2)` is `10` and `log(1024)` is not**, so the two texts are two different
        // functions rather than two names for one — which is what makes the pair worth holding apart
        // and not merely unequal.
        val inserters = CalculatorKey.entries.filter { it.kind == CalculatorKeyKind.INSERT }
        for ((text, keys) in inserters.groupBy { it.insert }) {
            assertEquals("two or more keys insert '$text', so one of them does another's job", 1, keys.size)
        }
    }

@Test
    fun `the angle unit changes exactly one drawn key, and it is the action row's caption`() {
        // **The caption is the value and not the control's name, so it cannot be a constant** — that is
        // `core:designsystem`'s `AngleMode.kt` arguing it, and it is why the entry is built from the
        // published spec rather than written out twice.
        //
        // **The block has no angle state at all any more, and that is the finding this test now
        // carries.** The angle control was in the block's first row for three tasks, filtered out of
        // the panel on the way to the screen and drawn by nothing; it has left for the display's action
        // row, so there is no block that changes with the unit and no flag to thread through `cogBlock`.
        // **The two units draw the same block, and the only key in the whole inventory that moves is
        // the action row's own.**
        val degrees = keypadFor().flatten() + COG_KEYPAD.flatten() + SECOND_BLOCK.flatten()
        val radians = degrees.map { it.key.specFor(inDegrees = false) }
        assertEquals(
            "the block carries no key whose drawn values move with the unit",
            degrees.map { it.spec },
            radians,
        )

        val radiansActionRow = keysFor(inDegrees = false)
        assertEquals(
            "and the action row's angle control is the module's own published radians key",
            CalculatorKey.ANGLE_MODE,
            radiansActionRow[KeypadTables.angleKey(false)],
        )
        assertEquals(
            "the degrees half is a different spec from the radians half, so only one of them is in any " +
                "one map",
            CalculatorKey.ANGLE_MODE,
            keysFor(inDegrees = true)[KeypadTables.angleKey(true)],
        )
        assertNotEquals(
            "and the two are different keys, or the unit could not be read off the screen",
            KeypadTables.angleKey(true),
            KeypadTables.angleKey(false),
        )
    }

    @Test
    fun `no key is drawn twice in either table, second state included`() {
        // The defect this catches is real: `PERCENT` was once on both blocks, and a key drawn twice
        // is a key the user cannot tell they have already pressed. Both layers are walked
        // because `SECOND_BLOCK` is a second table, and a key in it that also sat in `COG_KEYPAD`
        // would exist in one layer only — which is a `2nd` that eats a key rather than showing
        // one. **Both tables are walked rather than the nine rows one `keypadFor` used to return**,
        // because the two are separate answers now: the block is the panel's and the keypad is the
        // screen's, and a caption drawn twice *within one of them* is the same defect as one drawn
        // twice across both. **The block is state-dependent and the keypad is not, so the two are
        // built differently and that difference is the point** — a loop that asked the keypad for
        // `2nd` would be testing a parameter it does not have.
        for (secondActive in listOf(false, true)) {
            assertNoRepeats("the keypad", keypadFor())
            assertNoRepeats("the block with 2nd $secondActive", cogBlock(secondActive = secondActive))
        }
    }

    @Test
    fun `every key that opens a call names a function the engine has, so no key is a dead press`() {
        // **A key can be drawn, named, given a distinct insert text and still do nothing at all, and
        // every other assertion in this file would pass.** `KeypadTest`'s spec comparison holds the app's
        // rows against the design system's `KeySpec`s; `KeySpec` is four values and `insert` is not one
        // of them, so nothing that walks specs can see an insert text at all. **This walks the one thing
        // that decides whether a key works: the engine's own registry.**
        //
        // **It reached this task through a choice rather than through a defect.** The second layer's
        // fourth row took three keys — `arcsinh` `arccosh` `arctanh` — and the risk in choosing functions
        // is precisely that the design system and the app can agree on a caption and an insert text that
        // the engine has never heard of. The engine registers all three, but "the engine registers all
        // three" was a reading of `DefaultFunctions.kt`, and a reading is what this project keeps
        // replacing with a failing build.
        //
        // **The assertion is on the *kind* of failure rather than on success, and that is what makes one
        // argument enough for all of them.** `atanh(2)` is a domain error and `logb(2)` is an arity error,
        // so a test demanding a value would be demanding the wrong thing from two keys that are working
        // correctly. **What must never happen is `UnknownIdentifier`**, which is the engine's answer for a
        // name it does not have — and that is a failure no argument can turn into anything else.
        val engine = Engine()
        val callers = CalculatorKey.entries
            .filter { it.kind == CalculatorKeyKind.INSERT && it.insert.endsWith("(") }
            .toList()
        assertTrue(
            "no key opens a call, so this test is walking nothing and would pass on an empty key enum",
            callers.isNotEmpty(),
        )
        for (key in callers) {
            val expression = key.insert + "2)"
            assertTrue(
                "$key inserts '${key.insert}', and '$expression' is reported as an unknown name, so the " +
                    "engine has no function this key presses: a key the user can see and tap that computes " +
                    "nothing",
                engine.evaluate(expression).errorOrNull() !is ExpressionError.UnknownIdentifier,
            )
        }
    }

    /** [drawn]'s keys, asserted pairwise-unique, with [where] naming the table in the failure. */
    private fun assertNoRepeats(where: String, drawn: List<List<KeypadEntry>>) {
        val keys = drawn.flatten().map { it.key }
        val repeats = keys.size - keys.toSet().size
        assertEquals("$where draws a key $repeats times too often", 0, repeats)
    }
}

/**
 * Row for row, spec for spec — [com.aion.calculator.designsystem.components.KeySpec] being a data
 * class is what makes one `assertEquals` cover all four of a key's values, and printing the whole
 * row is what puts the position and the four values in the failure message.
 */
private fun specsOf(rows: List<List<KeypadEntry>>): KeyRows = rows.map { row -> row.map { it.spec } }
