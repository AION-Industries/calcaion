package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.AngleMode
import com.aion.calculator.designsystem.components.KeypadTables
import com.aion.calculator.designsystem.components.ScientificKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The angle state, on the one control that has it, held here rather than in `:app`.
 *
 * ## What this class is about now, and what it stopped being about
 *
 * **Until this task the angle control had two homes**: the display's action row, where it is drawn and
 * where a user reads the live unit, and the scientific block's first row, where it was drawn by
 * nothing. `KeyGridPopupContent` filtered the block's copy out on the way to the panel, because §4.6
 * puts `DEG`/`RAD` in the action row — and a second control for one value is what `AngleMode`'s own KDoc
 * calls "very likely wrong". **So the block's copy was a table entry alive only on its own assertions,
 * and its cell was the one the panel's first row was short of.**
 *
 * **The key has left the block, and this class is what that costs its tests.** The first two tests here
 * used to compare two renderings of the *block* in degrees and in radians and walk every other key in
 * it by identity; **there is no second rendering of the block any more, because no key in either layer
 * depends on the unit.** What survives is smaller and sharper: the two states of the one key, the fact
 * that the block is *not* one of them, and the fact that the two radians strings exist in exactly one
 * place.
 *
 * ## What the last test in here can and cannot prove, stated before it is read
 *
 * **Two of the three facts below are invisible to a runtime assertion, and the third is a claim about
 * Kotlin's visibility that a unit test in this module cannot make at all.** The reasons are measured
 * rather than assumed, and they are in the KDoc of the test that depends on each one:
 *
 * - **Whether a declaration is `public` or `internal` cannot be read from a unit test in the module
 *   that declares it.** Android's unit-test compilation is associated with the module's own main
 *   compilation, so a test sees `internal` declarations — this file's own neighbours prove it, since
 *   `KeypadTablesTest` imports the `internal object KeypadKeys` and calls the `internal` function
 *   `scientificRows`. It is not even a bytecode question: `javap` on the compiled
 *   `internal object AngleMode` shows `public final java.lang.String label(boolean)`, unmangled,
 *   because Kotlin does not name-mangle a `final` member. **A reflection-based visibility check would
 *   pass either way, which is worse than not having one.**
 * - **What the sample passes to a composable cannot be observed without a composition**, and this
 *   module may not add `ui-test`. The one remaining instrument is the source text, and the last test
 *   uses it and says so rather than implying a preview proved anything.
 */
class AngleStateTest {

    /**
     * The two units draw one key differently, and it is the caption and the description.
     *
     * **Held as *exactly* this, because both of the ways it can be wrong are invisible to a weaker
     * assertion.** A substitution that never happened leaves the two keys equal, and every other
     * assertion in this class green. A substitution applied to the wrong field — the `role`, the
     * `columns` — leaves a pair that is merely "not equal", so the **field-by-field walk is the
     * assertion** and it is this test rather than a count of one that holds it.
     *
     * **`KeySpec` is a `data class`, so a `role` or a `columns` that moved with the unit would show up
     * as the same differing key and would sail through a count of one.** The two unchanged fields are
     * asserted individually, by name.
     *
     * **The description moves *with* the caption and not with the unit it leaves**, which is the whole
     * of §4.10 on this control: `DEG` announces "switch to radians" and `RAD` announces "switch to
     * degrees", so a screen reader is told where a press goes rather than what state the key is in.
     */
    @Test
    fun `the two angle units draw one key differently, and it is the caption and the description`() {
        val degrees = KeypadTables.angleKey(inDegrees = true)
        val radians = KeypadTables.angleKey(inDegrees = false)
        assertEquals("the degrees key is the one the surface publishes", AngleMode.specFor(true), degrees)
        assertEquals("the radians key is the one the surface publishes", AngleMode.specFor(false), radians)
        assertNotEquals("the caption is the current unit, so it moves", degrees.label, radians.label)
        assertNotEquals(
            "the description is where a press goes, so it moves with the caption and not with the " +
                "unit it leaves",
            degrees.contentDescription,
            radians.contentDescription,
        )
        assertEquals("a change of unit is not a change of tier", degrees.role, radians.role)
        assertEquals("a change of unit is not a change of width", degrees.columns, radians.columns)
        assertEquals("and the caption and the description are each other's opposites",
            listOf("DEG", "switch to radians"), listOf(degrees.label, degrees.contentDescription))
        assertEquals(
            "and in the other unit too",
            listOf("RAD", "switch to degrees"),
            listOf(radians.label, radians.contentDescription),
        )
    }

    /**
     * **The angle control is in the display's action row and in neither layer of the block, and the
     * second half is this task's change.**
     *
     * **The block's copy was drawn by nothing for three tasks and it is the shape this project removes
     * four times.** `KeyGridPopupContent` filtered it out on the way to the panel, §4.6 puts `DEG`/`RAD`
     * in the action row, and `AngleMode`'s own KDoc calls a second control for one value "very likely
     * wrong". **Its cell in the bracket row is what `10ˣ` fills**, which is why the panel's first row is
     * four keys wide and not three keys and a hole.
     *
     * **Both layers are walked and both are asserted on the *caption*, not only on the spec.** A
     * rebuilt `KeySpec("DEG", "switch to radians", …)` written inside the block would satisfy a
     * comparison against [KeypadTables.angleKey] and still be a second control for one value, so the
     * caption set is what closes that door — the same two directions this class has always held, one
     * module's table and the other.
     *
     * **The count of two is asserted before the walk**, so neither loop can quietly narrow to one key
     * and stop being the guard.
     */
    @Test
    fun `the angle control is in the action row and in neither layer of the block`() {
        val angleKeys = listOf(
            KeypadTables.angleKey(inDegrees = true),
            KeypadTables.angleKey(inDegrees = false),
        )
        assertEquals(
            "the two angle specs are different keys, so this test is asking about two and not one",
            2,
            angleKeys.toSet().size,
        )
        val everyKey = listOf(false, true)
            .flatMap { secondActive -> KeypadTables.scientific(secondActive).flatten() }
        for (key in everyKey) {
            assertFalse(
                "'${key.label}' is in a scientific layer, and the display's action row already draws the " +
                    "angle control — two controls for one value, which is the duplicate this design removes",
                key in angleKeys,
            )
        }
        val captions = everyKey.map { it.label }.toSet()
        for (key in angleKeys) {
            assertFalse(
                "no key in either layer is captioned '${key.label}' either, and a rebuilt KeySpec would " +
                    "satisfy every identity check above while being the same duplicate",
                key.label in captions,
            )
        }
        assertEquals(
            "and neither layer is empty because the key left: both layers are four rows of four, which " +
                "is also why pressing 2nd does not resize the panel",
            listOf(4, 4),
            listOf(false, true).map { KeypadTables.scientific(it).size },
        )
    }

    /**
     * The radians caption is written down once, and the surface has a way to ask for it.
     *
     * **The two radians strings are written down once, and both facts are only visible in the source,
     * read out of the source, and **said here to be a source reading rather than a proof about the
     * running program.**
     *
     * ## Why this reads files at all
     *
     * **Both of these are the brief's central constraint and neither is a runtime property.** "Derive
     * the radians spec from `AngleMode` rather than restating it" cannot be tested by comparing two
     * equal `KeySpec`s — a restated literal compares equal to a derived one, which is the whole reason
     * a copy is dangerous and the whole reason a value comparison cannot catch it. And "`:app` can ask
     * the surface for the key" is a statement about one member existing, which no assertion in this
     * module can reach without a composition.
     *
     * **A source reading is a real check and it is falsifiable in both directions.** Planting
     * `KeySpec("RAD", "switch to degrees", ...)` anywhere in the main source set fails the first
     * assertion; deleting `angleKey` from `KeypadTables.kt` fails the second. Neither is a comment that
     * can be satisfied by rewriting the comment.
     *
     * **Comment lines are dropped before the search, and that is what makes the first assertion
     * meaningful.** This module quotes both strings in prose — the two functions above are *about* them
     * — so a raw text search would find the discussion of the caption as well as the caption, and
     * would have to be weakened into a search that cannot fail. A string literal in production code is
     * never on a line that opens with a KDoc or comment marker, and a caption restated as data always
     * is.
     *
     * **The degrees pair is deliberately not searched, and the reason is a fact rather than a
     * preference.** `TokenGallery.kt` writes `"DEG"` as the specimen on the caption row of the type
     * ladder, which is a gallery's example text and not a key, so searching the degrees pair would
     * report a legitimate call site. The radians pair has no such call site, which is the fact worth
     * asserting — it is the pair `:app` had to copy, because the module published no way to ask for it.
     */
    @Test
    fun `the radians caption is written down once, and the surface publishes a way to ask for it`() {
        val sources = SourceCode.productionSources()
        val restated = sources
            .filterNot { it.name == "AngleMode.kt" }
            .filter { file -> listOf("\"RAD\"", "\"switch to degrees\"").any { it in SourceCode.codeOf(file) } }
        assertTrue(
            "the radians caption is written down outside AngleMode.kt, in " +
                restated.joinToString { it.name } + " — a second copy of the two strings `:app` had to " +
                "hold itself, which is the drift this surface exists to end",
            restated.isEmpty(),
        )
        val tables = SourceCode.codeOf(SourceCode.named("KeypadTables.kt"))
        assertTrue(
            "KeypadTables must publish angleKey, because the display's action row is now the only place " +
                "the angle control is drawn and `:app` builds its entry from this surface rather than " +
                "holding the two radians strings itself",
            Regex("""fun angleKey\(\s*inDegrees:\s*Boolean\s*\):\s*KeySpec\s*=\s*AngleMode\.specFor\(inDegrees\)""")
                .containsMatchIn(tables),
        )
        assertTrue(
            "and the block's accessor must take one parameter, because no key in either layer depends on " +
                "the angle unit any more — a parameter that cannot change the answer is a dead parameter",
            Regex("""fun scientific\(\s*secondActive:\s*Boolean\s*\):\s*KeyRows""").containsMatchIn(tables),
        )
        assertFalse(
            "and no layer may hold an angle key, so a re-added one in either table is a second control " +
                "for a value the action row already shows",
            Regex("""AngleMode\.specFor""").containsMatchIn(
                SourceCode.codeOf(SourceCode.named("ScientificKeys.kt")),
            ),
        )
        assertEquals(
            "and the layer that used to hold it is the base layer's own first row, where `10ˣ` now sits",
            listOf("2nd", "(", ")", "10ˣ"),
            ScientificKeys.PRIMARY_ROWS[0].map { it.label },
        )
    }
}
