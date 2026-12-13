package com.aion.calculator

import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.KeypadEntry
import com.aion.calculator.core.cogBlock
import com.aion.calculator.core.keypadFor
import com.aion.calculator.designsystem.components.KeyRole
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.KeypadTables
import com.aion.calculator.ui.keysFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen's `spec` to `key` lookup, which is the one place in the app where a drawn key can be
 * lost.
 *
 * **The whole file exists because the lookup has two silent failure modes and neither of them
 * throws.** A `KeySpec` with no entry in the map is a key the user can see, tap and get nothing
 * from — the "reads as broken" defect phase-1 §4.8 keeps naming. Two entries under one `KeySpec` is
 * the same failure with the opposite cause: a `Map` keeps the last, so one of the two keys is drawn
 * and cannot be reached.
 *
 * **The expected values are derived from [KeypadTables], never from the app's own tables.** That is
 * the arrangement `KeypadTest` uses and for the same reason: `cogBlock` and `keypadFor` and the
 * design system's rows are two modules' answers to one question, and only a comparison across the
 * boundary can see them disagree. A test that compared the lookup against `keypadFor` would pass with
 * any key the app drew, including a key the spec never had.
 *
 * **Task 3 removed the mode loop and the mode-index test, and Task 6 removed the latch.** There is one
 * keypad and no segmented control, so the eight states collapsed to four, and Task 6 collapsed them
 * further to two: **the latch is `KeyGridPopup`'s, so this app no longer knows which layer the panel is
 * in and the map has to hold both.** **So the first test below became "everything drawn is in the map"
 * over the two angle units, and the second is a union over both layers** — forty-seven specs when the
 * second layer was twelve keys, fifty-one now that it is sixteen, and the count has to be reported each
 * time it moves rather than absorbed. **A superset is the safe direction** — a spec in the map that
 * nothing draws is a key waiting for its panel, and a spec on screen that is not in the map is a button
 * that does nothing — and every spec in the panel *is* drawn by something.
 */
class KeyBySpecTest {

    /**
     * **The totality test, and the state it exists for is the angle key.** Every spec the sample draws
     * is in the map, in both angle units.
     *
     * **The angle key is the one no keypad row can account for, and it is more so after this task.**
     * The display's action row draws an angle control and hands it to the same `onKey` the keys use —
     * `SampleChrome.DisplayActionRow` composes `AngleMode.specFor` — while neither the keypad's five rows
     * nor either scientific layer contains an angle key any more, because it left the block for the
     * action row. **So a map built from `keypadFor` alone is missing it by two rows as well as by five**,
     * and a calculator drawing the keypad would draw a `DEG` button that dispatches on a `KeySpec`
     * nothing else produced.
     *
     * **It was the eight-state Basic case that named the defect, and it is named here as history
     * rather than as a live case.** There is no mode any more, so the same defect would now hit the
     * only mode the app has — which is why the break this catches is unchanged and the loop is shorter.
     */
    @Test
    fun `every spec the sample draws is in the map, in both angle units`() {
        for (inDegrees in listOf(true, false)) {
            assertTrue(
                "the lookup map inDegrees=$inDegrees is missing a spec the sample draws, so a key on " +
                    "screen would dispatch to nothing",
                keysFor(inDegrees).keys.containsAll(drawnSpecs(inDegrees)),
            )
        }
    }

    /**
     * **The map is the design system's published inventory across *both* of the panel's layers —
     * fifty-one specs — and the number attached to it has moved twice.**
     *
     * **Why fifty-one, and the arithmetic is the point.** The design spec said "the key inventory is 35
     * either way", and that was true of the old two-shape block: sixteen keys with `2nd` off and the same
     * sixteen with four of them swapped. **The second layer became a different block** — twelve keys,
     * eleven of them the base layer does not carry — which took the union over both to `16 + 12 - 1` for
     * the block, nineteen on the keypad and the action row's own angle control, which had left the block:
     * **47.** **The second layer then grew a fourth row** — `log_b` restored beside the three inverse
     * hyperbolics — so the block is now `16 + 16 - 1` over both layers and the whole is **51.**
     *
     * **A map built for one layer would leave the other layer's fifteen keys unnameable**, and the
     * symptom is the one this file exists for: a key the user can see, tap and get nothing from. **So
     * the expected set is the union over both, and the components come out of the arithmetic rather than
     * being written down.**
     *
     * **The equality is against the union and not against "the drawn specs", and the direction matters.**
     * A *subset* of what can be pressed is the defect; a superset is a spec nothing draws yet, which
     * `KeyBySpecTest`'s own KDoc calls the safe direction.
     */
    @Test
    fun `the map is the published inventory across both layers, and not one key more`() {
        for (inDegrees in listOf(true, false)) {
            assertEquals(
                "the lookup map inDegrees=$inDegrees is not the set of specs the design system publishes " +
                    "across both of the panel's layers",
                publishedInventory(inDegrees),
                keysFor(inDegrees).keys.toSet(),
            )
        }
        assertEquals(
            "and the inventory is fifty-one across both layers: nineteen on the keypad, thirty-one in " +
                "the panel (sixteen base plus sixteen second less the one key they share) and the action " +
                "row's own angle control, which is in neither layer",
            51,
            publishedInventory(inDegrees = true).size,
        )
        assertEquals(
            "and the base layer alone is thirty-six a user can press in that state: nineteen on the " +
                "keypad, sixteen in the panel and the angle control once",
            36,
            KeypadTables.scientific(secondActive = false).flatten().toSet().size +
                KeypadTables.basic.flatten().toSet().size + 1,
        )
        assertEquals(
            "and the second layer alone is the same thirty-six, which is the shape the design spec's " +
                "'35 either way' described before the angle control left the block — pressing 2nd changes " +
                "which keys are on screen and not how many",
            36,
            KeypadTables.scientific(secondActive = true).flatten().toSet().size +
                KeypadTables.basic.flatten().toSet().size + 1,
        )
    }

    /**
     * Every drawn spec resolves to the key that owns it, against hand-written pairs rather than
     * against `CalculatorKey.specFor`.
     *
     * **The pairs are literals because the alternative is a tautology.** `keys[spec]` compared with
     * `CalculatorKey.entries.first { it.specFor(inDegrees) == spec }` says the map agrees with a
     * search of the same enum it was built from, and would be green if the map *were* that search.
     * These seven are the keys whose drawn spec is worth naming — the shift key, both halves of the
     * angle key, and the four below — so they are the ones a wrong association would survive on.
     *
     * The break: a `KeySpec` associated with a neighbour's key. Nothing structural catches that — a
     * `Map` accepts any pairing — and the symptom is one key computing another's answer.
     */
    @Test
    fun `each drawn spec resolves to the key that owns it`() {
        // Shifted, in radians: the one state that draws `2nd`, `csc` and the radians caption at the
        // same time, so every pair below is in this map.
        val radians = keysFor(inDegrees = false)

        val expected = mapOf(
            KeySpec("2nd", "toggle second functions", KeyRole.FUNCTION) to
                CalculatorKey.SECOND_FUNCTIONS,
            KeySpec("RAD", "switch to degrees", KeyRole.FUNCTION) to CalculatorKey.ANGLE_MODE,
            KeySpec("AC", "all clear", KeyRole.DESTRUCTIVE) to CalculatorKey.CLEAR,
            // The one key with a two-column span, because a spec that lost its `columns` is a
            // different spec and would not be found at all.
            KeySpec("0", "zero", KeyRole.NUMBER, columns = 2) to CalculatorKey.DIGIT_0,
            KeySpec("x^y", "raise to a power", KeyRole.FUNCTION) to CalculatorKey.POWER,
            // **The three new captions whose identity is the whole risk in this task.** `|x|` closes
            // the second layer, `arccot` is the key before it and `10ˣ` fills the base layer's bracket
            // row — so a table assembled in the wrong order would swap two functions or resolve a
            // caption to the wrong key without any structural complaint.
            KeySpec("|x|", "absolute value", KeyRole.FUNCTION) to CalculatorKey.ABSOLUTE_VALUE,
            KeySpec("arccot", "inverse cotangent", KeyRole.FUNCTION) to CalculatorKey.ARCCOTANGENT,
            KeySpec("10ˣ", "ten to the power of the argument", KeyRole.FUNCTION) to
                CalculatorKey.TEN_TO_THE_X,
        )
        for ((spec, key) in expected) {
            assertEquals("'$spec' resolves to the wrong key", key, radians[spec])
        }
        // And every one of them really is in the map this state builds, so a miss above is a wrong
        // answer rather than an absent question.
        assertEquals(expected.keys.count { it in radians }, expected.size)

        // **The other half of the angle key, and the one place this file can catch the caption and
        // the state being drawn independently of each other.** `AngleMode` swaps the *label and the
        // description* together, so the degrees half is a different spec from the radians half and
        // only one of them can be in any one map — an earlier version of this test asked for `DEG`
        // from the radians map and failed on exactly that, which is the correct answer and the wrong
        // question.
        assertEquals(
            CalculatorKey.ANGLE_MODE,
            keysFor(inDegrees = true)[
                KeySpec("DEG", "switch to radians", KeyRole.FUNCTION)
            ],
        )
    }

    /**
     * No table draws the same spec twice in any state, because a map keeps the last of a pair.
     *
     * `KeypadTest`'s "no key is drawn twice" walks *keys* and this walks *specs*, so the two are not
     * the same assertion: two distinct keys whose drawn specs are equal would pass it and fail here.
     * `KeySpec` is four values, so two keys agreeing on all four is a real possibility rather than a
     * type error.
     *
     * **And today nothing can produce one, which is the honest limit of this test rather than a
     * weakness in it.** Two app keys agreeing on all four `KeySpec` values requires the design system
     * to publish the same spec twice, and `KeypadTest` and `KeypadTablesTest` both already hold that
     * red — so the specs-walk is *strictly stronger* than the keys-walk it sits beside, and on the
     * construction as it stands the extra strength is unreachable. **It is kept because the two
     * assertions guard different modules' tables**: `KeypadTest` compares the app's rows with the
     * design system's, this one walks the app's rows alone, so a future key added on one side only
     * would be caught by one of them and not the other. The `log`/`log_b` pair is the case that makes
     * the axis worth having — **those two keys inserted byte-for-byte the same text while carrying two
     * captions and two descriptions**, so `insert` was the only axis on which they agreed and
     * `KeySpec` cannot see it at all. That is the defect `KeypadTest`'s own "no two keys that insert
     * text insert the same text" exists for, and no test here could ever have caught it.
     */
    @Test
    fun `no table draws a spec twice, or the map would keep only the last of the pair`() {
        for (secondActive in listOf(false, true)) {
            assertNoDuplicateSpecs("the block with 2nd=$secondActive", cogBlock(secondActive))
        }
        // **The keypad's own five rows, which carry no state at all** — so it is walked once and the
        // loop above is the block's. Task 3 is what made this two separate walks rather than one over
        // nine rows: the block is the panel's and the keypad is the screen's.
        assertNoDuplicateSpecs("the keypad", keypadFor())
        // The second layer is a second table behind the block and it is *swapped in* rather than
        // appended, so a spec in it that also sat in the base layer would exist in one layer only — a
        // `2nd` that hides a key rather than showing one. **Held as an intersection and asserted to be
        // exactly the shift control**, because that is the one key the two layers are *supposed* to
        // share and asserting the labels rather than a boolean is what stops a second shared key.
        assertEquals(
            "the two layers share exactly the shift control, so 2nd hides nothing and draws nothing twice",
            listOf("2nd"),
            KeypadTables.shiftRows.flatten().toSet()
                .intersect(KeypadTables.scientific(secondActive = false).flatten().toSet())
                .map { it.label },
        )
    }
}

/** [rows]' drawn specs, asserted pairwise-distinct, with [where] naming the table in the failure. */
private fun assertNoDuplicateSpecs(where: String, rows: List<List<KeypadEntry>>) {
    val drawn = rows.flatten().map { it.spec }
    assertEquals("$where draws one spec twice", drawn.size, drawn.toSet().size)
}

/**
 * Every spec the sample draws in one angle state, read off the design system's published tables and not
 * off the app's.
 *
 * **Two sources, and each is one thing the screen actually draws.** The keypad's five rows, and the
 * display's action row's live angle control. **The panel's block is absent**, because the panel composes
 * its own rows from `KeyGridPopupContent` rather than from this app's lookup — and the map carries them
 * all anyway, so this set is a *subset* of the map, which is what the first test above asserts and what
 * the second test's equality widens to.
 */
private fun drawnSpecs(inDegrees: Boolean): Set<KeySpec> = buildSet {
    addAll(KeypadTables.basic.flatten())
    add(KeypadTables.angleKey(inDegrees))
}

/**
 * Everything the design system publishes for the whole inventory, in one angle state and **across both of
 * the panel's shift states**.
 *
 * **The keypad, the block in both of its versions, and the action row's angle control — and the union is
 * over four published values rather than three.** The shifted row is inside
 * [KeypadTables.scientific] when `secondActive` is true, and the other state's row is only reachable by
 * asking for `false`, so both calls are here. **The number fifty-one falls out of them rather than being
 * written down**; the count assertion in the test above is a backstop against the union quietly
 * collapsing to one shift state, which would make the equality pass for a forty-seven-entry map.
 */
private fun publishedInventory(inDegrees: Boolean): Set<KeySpec> = buildSet {
    addAll(KeypadTables.basic.flatten())
    addAll(KeypadTables.scientific(secondActive = false).flatten())
    addAll(KeypadTables.scientific(secondActive = true).flatten())
    add(KeypadTables.angleKey(inDegrees))
}
