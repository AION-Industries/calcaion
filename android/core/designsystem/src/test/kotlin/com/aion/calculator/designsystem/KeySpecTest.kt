package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.AngleMode
import com.aion.calculator.designsystem.components.KeyRole
import com.aion.calculator.designsystem.components.KeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.fail
import org.junit.Test

/**
 * The two contracts the *key type* carries, as opposed to the shapes of the two blocks.
 *
 * **Split out of `LayoutSampleTest` because that file crossed the 300-line cap, and by subject rather
 * than by size.** `LayoutSampleTest` holds the spec's two blocks; this holds the one data type both of
 * them are written in and the one control whose caption is a function of state. Neither is a row of
 * keys, so neither belongs in a class about rows of keys — and the alternative was deleting coverage,
 * which the plan's global constraints rule out in as many words.
 */
class KeySpecTest {

    /**
     * The angle control's drawn caption is the current value, and its name is the destination.
     *
     * **A toggle wired the wrong way round still looks like a toggle and still does the right thing when
     * pressed, and nothing on the screen shows that it is describing the mode it is already in** — the
     * same argument `ThemeToggle` makes and the reason it put its two functions in a test, and the
     * reason they are functions rather than a `when` inside a composable. Phase 1 §4.6 also requires the
     * current value to be visible without opening anything, which a caption reading `DEG/RAD` is not.
     *
     * The two functions are checked in both directions rather than one, because the failure *is* one
     * direction: a control that says "DEG" and announces "switch to degrees" is describing the state it
     * is already in, and nothing on screen would show it.
     */
    @Test
    fun `the angle control names the destination and draws the current value`() {
        assertEquals("degrees are drawn as DEG", "DEG", AngleMode.label(inDegrees = true))
        assertEquals("radians are drawn as RAD", "RAD", AngleMode.label(inDegrees = false))
        assertEquals(
            "from degrees the control offers radians",
            "switch to radians",
            AngleMode.actionDescription(inDegrees = true),
        )
        assertEquals(
            "from radians the control offers degrees",
            "switch to degrees",
            AngleMode.actionDescription(inDegrees = false),
        )
        assertEquals(
            "the scientific block's own row still carries the spec's label, so the sketch is asserted",
            "DEG/RAD",
            AngleMode.KEY_LABEL,
        )
        for (inDegrees in listOf(true, false)) {
            val key = AngleMode.specFor(inDegrees)
            assertEquals("the key's label is the drawn caption", AngleMode.label(inDegrees), key.label)
            assertEquals(
                "the key's description is the drawn action, so the two cannot be built from " +
                    "different states",
                AngleMode.actionDescription(inDegrees),
                key.contentDescription,
            )
            assertFalse(
                "the angle key must not be named after its own caption",
                key.contentDescription == key.label,
            )
        }
    }

    /**
     * [KeySpec] refuses a key that could not be drawn or spoken, and the message names the key.
     *
     * **A validation test rather than a restatement of the guards.** These three `require`s are a
     * contract with whoever writes the next row of keys, and without a test the natural way to silence
     * a build error from one of them is to delete it. The blank-description one is the case that
     * matters most: §4.10 requires a name on every key, and a key with an empty one is an unlabelled
     * rectangle on a device with nothing in the source to notice it.
     *
     * **The message is checked for the key's own caption** rather than merely for being non-null,
     * because a message that says "a key with a blank label" and a caller holding four hundred of them
     * has to read four hundred identical lines. The one that names the offending caption is the one
     * worth having.
     */
    @Test
    fun `a key that could not be drawn or spoken is refused at construction, naming itself`() {
        val refused = listOf(
            Triple("a blank label", { KeySpec("  ", "a name", KeyRole.NUMBER) }, "blank label"),
            Triple("a blank description", { KeySpec("7", " ", KeyRole.NUMBER) }, "7"),
            Triple("a span below one", { KeySpec("7", "seven", KeyRole.NUMBER, columns = 0) }, "7"),
        )
        for ((what, build, named) in refused) {
            try {
                build()
                fail("$what was accepted, and it would reach a screen as an unusable control")
            } catch (expected: IllegalArgumentException) {
                assertNotNull("the message for $what was null", expected.message)
                assertFalse(
                    "the message for $what was '${expected.message}' and named nothing",
                    expected.message!!.isBlank(),
                )
                if (named != "blank label") {
                    assertFalse(
                        "the message for $what was '${expected.message}' and did not name the key",
                        !expected.message!!.contains(named),
                    )
                }
            }
        }
        assertEquals(
            "a well-formed key is still constructible",
            "seven",
            KeySpec("7", "seven", KeyRole.NUMBER).contentDescription,
        )
    }
}
