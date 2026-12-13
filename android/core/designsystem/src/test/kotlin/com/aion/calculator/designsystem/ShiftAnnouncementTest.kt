package com.aion.calculator.designsystem

import androidx.compose.ui.state.ToggleableState
import com.aion.calculator.designsystem.components.KeypadTables
import com.aion.calculator.designsystem.components.ScientificKeys
import com.aion.calculator.designsystem.components.toggleStateFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The `2nd` key's announced state, and the split between what a JVM test can hold and what it cannot.
 *
 * ## The gap this closes, and the three refusals that were wrong
 *
 * **A screen reader announced `2nd` as "toggle second functions" and nothing about whether it was on.**
 * The visible half was already right — `KeyState.SELECTED` draws the border and the highlight — so the
 * indicator a user can see and the one they can hear disagreed, and the disagreement was invisible to
 * every test in the project.
 *
 * **Three implementers declined this as needing an app type or `ui-test`, and neither was true.** The
 * shift key and whether it is latched were *already parameters* of `KeyBlock`, in the file that draws
 * the keys. **The fix needed no app type, no table change, no new dependency and no `ui-test`** — only
 * one parameter opened on `CalculatorKey`, which is the task this file is written by.
 *
 * ## What is held here, and what is deliberately not claimed
 *
 * **Two tests, and the line between them is the point of the file.**
 *
 * - **The first is a value assertion over every key in both blocks in every state they can be drawn
 *   in.** Which key is a toggle, and what it announces in each of the two states, is a pure function —
 *   `toggleStateFor` — so a plain JUnit test reads it. **That is not a proxy for the semantics tree; it
 *   is the half of the contract that genuinely lives in a value.**
 * - **The second reads this module's source.** Where `Role.Switch` and `toggleableState` are set is a
 *   fact about a modifier chain, and no amount of JVM assertion can reach it.
 *
 * **A source-reading test proves the source says so. It does not prove a screen reader hears it**, and
 * this file does not claim it does — there is no `ui-test` in this module and adding one is ruled out.
 * `AngleStateTest` uses the same instrument for the same reason, and `SourceCode` says what it is.
 */
class ShiftAnnouncementTest {

    /**
     * Exactly one key in the whole project announces a toggled state, and it is `2nd`.
     *
     * **Walked over every key in both blocks in both drawn layers, because the interesting failure
     * is a *false* toggle.** A `toggleStateFor` that returned `ToggleableState.Off` for everything
     * would leave every other assertion in this module green — the digits, the operators, `=` — and
     * would produce a screen reader narrating "off" under every button that has no positions.
     * **A test that only checked the shift key could not tell that from a correct implementation**, so
     * the count is the assertion: exactly one key per layer, and it is the shift key.
     *
     * **The second layer is walked too, and it is the harder case now.** `2nd` replaces four rows of
     * four with four rows of four, so the two layers share exactly one key — the `2nd` itself — and a
     * predicate keyed on a row's *index* rather than on the spec would find nothing in the base layer
     * and one in the second, or the reverse.
     *
     * **The angle unit is no longer part of this walk and its absence is the finding.** It used to be a
     * fourth axis, because the block carried an angle key; that key has left for the display's action
     * row, so a block no longer has a second rendering and there is nothing here to hold.
     *
     * **`Off` rather than `null` is asserted on its own, because that distinction is the whole defect.**
     * The gap was silence — a switch whose position was not announced — and a function returning
     * `null` for an unlatched `2nd` would close the code gap and leave the announced gap exactly as it
     * was. **`null` is the answer for a key that has no positions; `Off` is the answer for the one key
     * that does, and neither may be substituted for the other.**
     *
     * **[shift] compared by value and never by a `"2nd"` literal**, which is §4.8's rule about dispatch
     * and the reason [ScientificKeys.SHIFT_KEY] exists as a `KeySpec`. A `label == "2nd"` comparison
     * would pass here and be the exact regression that broke the WinForms calculator.
     *
     * **The latch, and not a `KeyState`, is the argument this is asserted through.** `KeyState` has
     * three values and `ToggleableState` has two, so a disabled shift key would have to announce
     * something it is not: "off" for a key the user cannot reach, or silence for the one key whose
     * position matters most. `KeyBlock` never draws a `DISABLED` key today, so this half is a property
     * of the function rather than of a screen — which is the honest shape, and it is why the parameter
     * is named rather than passed positionally.
     */
    @Test
    fun `only the 2nd key announces a toggled state, in every state of every block`() {
        val shift = ScientificKeys.SHIFT_KEY
        val blocks = listOf(
            "the base layer" to KeypadTables.scientific(secondActive = false),
            "the second layer" to KeypadTables.scientific(secondActive = true),
        )
        for ((what, rows) in blocks) {
            for (latched in listOf(false, true)) {
                val announced = rows.flatten().filter { toggleStateFor(it, shift, latched) != null }
                assertEquals(
                    "exactly one key announces a toggle in $what with 2nd $latched, and these did: " +
                        "${announced.map { it.label }}",
                    listOf(shift),
                    announced,
                )
            }
        }
        assertEquals(
            "the latched shift key announces On, which is the half a user cannot see",
            ToggleableState.On,
            toggleStateFor(shift, shift, shiftActive = true),
        )
        assertEquals(
            "and the unlatched one announces Off rather than nothing, which is the half it used to " +
                "be missing",
            ToggleableState.Off,
            toggleStateFor(shift, shift, shiftActive = false),
        )

        val keypad = KeypadTables.basic.flatten()
        assertEquals(
            "the keypad has no 2nd, so it has no toggle at all — a switch with no positions would be " +
                "the lie in the other direction",
            emptyList<Any>(),
            keypad.filter { toggleStateFor(it, shift = null, shiftActive = true) != null },
        )
        assertNull(
            "and the shift key itself announces nothing in a block that has no shift key",
            toggleStateFor(shift, shift = null, shiftActive = true),
        )
    }

    /**
     * The two properties are set on the key's **own** semantics node, and nothing else announces one.
     *
     * **This is the instrument, and its limit is the reason it is written down at all.** Reading a
     * semantics tree needs a composition, so it needs `ui-test`, which this module may not add.
     * **What can be read without one is the source, and the two ways the wiring can be wrong are both
     * invisible to every other test here:**
     *
     * - **`Role.Switch` and `toggleableState` set on a `Modifier.semantics` above the key.** That is a
     *   *different* semantics node. The key would end up with a role and no description, and its
     *   description would live on a node with no role — one key, two nodes, and a screen reader
     *   stopping on both. **So both properties are asserted inside the same `.semantics { }` block that
     *   assigns `contentDescription`**, which is the only placement that puts all three on one node.
     * - **Both properties set unconditionally, which is the state before this task.** Every key would
     *   announce as a switch. The guard is asserted by *count*: `Role.Switch` is assigned once, and
     *   `KeyBlock` never mentions it at all.
     *
     * **`KeyBlock` is checked for one value computed once.** Its `state` and its `toggleableState` are
     * read from the same local, because two expressions over `key == shift && shiftActive` would agree
     * today and be editable apart tomorrow — and a screen reader disagreeing with the pixels is the
     * defect this whole file exists to close.
     *
     * **What this does not prove: that a screen reader reads any of it.** It proves `CalculatorKey.kt`
     * and `KeySpec.kt` say what they say. That is a weaker claim and it is the strongest one this
     * module's tooling supports, so it is made explicitly rather than left to be inferred from a
     * passing test.
     */
    @Test
    fun `both toggle properties are set on the key's own semantics node, and nothing else sets them`() {
        val key = SourceCode.codeOf(SourceCode.named("CalculatorKey.kt"))
        assertTrue(
            "Role.Switch and toggleableState must be assigned inside the same semantics block as the " +
                "contentDescription, or they land on a different node from the one a screen reader reads",
            Regex(
                """\.semantics\(mergeDescendants\s*=\s*true\)\s*\{[^}]*""" +
                    """this\.contentDescription\s*=\s*contentDescription[^}]*""" +
                    """this\.role\s*=\s*Role\.Switch[^}]*""" +
                    """this\.toggleableState\s*=\s*toggleableState""",
            ).containsMatchIn(key),
        )
        assertEquals(
            "Role.Switch is assigned once, so the guard around it is the only thing keeping every " +
                "other key out of it",
            1,
            Regex("""this\.role\s*=\s*Role\.Switch""").findAll(key).count(),
        )

        val block = SourceCode.codeOf(SourceCode.named("KeySpec.kt"))
        assertTrue(
            "KeyBlock must compute the answer once, from toggleStateFor, so the drawn indicator and " +
                "the announced state cannot be edited apart",
            Regex("""val toggle = toggleStateFor\(key,\s*shift,\s*shiftActive\)""").containsMatchIn(block),
        )
        assertTrue(
            "and the resting state must be read from that same value rather than from a second test of " +
                "the two flags",
            Regex("""state = if \(toggle == ToggleableState\.On\)""").containsMatchIn(block),
        )
        assertTrue(
            "and the announced state must be handed on as that value",
            Regex("""toggleableState = toggle,""").containsMatchIn(block),
        )
        assertEquals(
            "KeyBlock must not set the semantics role itself: an ancestor modifier is a different node",
            0,
            Regex("""Role\.Switch""").findAll(block).count(),
        )
        assertEquals(
            "and it must carry no semantics modifier of its own, for the same reason",
            0,
            Regex("""\.semantics\(""").findAll(block).count(),
        )
    }
}
