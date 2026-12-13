package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.glass.PRESS_OVERLAY_GAIN
import com.aion.calculator.designsystem.glass.PRESS_TINT_AMOUNT
import com.aion.calculator.designsystem.glass.pressFillFor
import com.aion.calculator.designsystem.glass.pressTintFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The press, and the three tiers' ability to show it at all.
 *
 * Every test here used to be about a multiplier on an overlay alpha, and every one of them was about
 * a tier that is *not* the press's subject. This class exists because the press stopped being a
 * brightness and became a hue, and because the defect that made the change necessary could not be
 * seen from the component side: a `SOLID` key's overlay alpha is `0f`, so `0f * 1.06` is `0f`, and a
 * key that cannot brighten is a key whose only feedback is a scale.
 */
class GlassPressTest {

    /**
     * The two figures, and the reason the second one exists at all.
     *
     * §4.9's "+6% brightness" is [PRESS_OVERLAY_GAIN] and nothing else: the alpha rise, on the tiers
     * that have an alpha. The press's *colour* is [PRESS_TINT_AMOUNT], which §4.9 never mentioned,
     * because §4.9 assumed brightness was reachable on every tier and it was not. Both are pinned
     * here rather than in `KeyRoleTest` because both now live beside the function that applies them;
     * a copy of either number on the component side is a number that can drift from the one drawn.
     *
     * **20% and not the 12% the first version used, and the test says so deliberately.** The user set
     * the tint colour to #2438BD, which is *darker* than the accent it replaced, and a press is a lerp
     * toward that colour — so a darker target buys less response per unit of fraction. At 12% the new
     * colour moved `bg.raised` to #12142C, a weaker press than the #1E1C34 the user had approved. The
     * figure is held at a constant the user judged rather than re-guessed, and pinning it is what
     * stops the next person quietly re-tuning it to a number that looks better in isolation.
     */
    @Test
    fun `the press figures are the tokens rather than copies of them`() {
        assertEquals(0.06f, PRESS_OVERLAY_GAIN, 0.0001f)
        assertEquals(0.20f, PRESS_TINT_AMOUNT, 0.0001f)
    }

/**
 * The defect, stated as a test: **an opaque surface at rest and the same surface fully pressed were the
 * same colour.** That was 70% of the keypad, and it passed every test that existed because the constant
 * was `1.06` and the constant was correct — the multiplication was the bug, and it was in a `when` branch
 * that only the two overlay tiers reached.
 *
 * `press` is covered by looping the *overlay* fills separately below; here the point is only that an
 * opaque fill moves in hue, so the base is a plausible dark `bg.raised`. **The name of the tier it used
 * to be is gone from the call and not from the claim: what this asserts is a property of the fill, and
 * the flat family now has opaque fills of its own.**
 */
    @Test
fun `an opaque fill moves under a press, which is the whole reason this function exists`() {
        val base = androidx.compose.ui.graphics.Color(0xFF0F0F18)
        val accent = androidx.compose.ui.graphics.Color(0xFFFF7420)
        val resting = pressFillFor(base, accent, 0f)
        val pressed = pressFillFor(base, accent, 1f)

        assertEquals("a press of zero must be exactly the resting fill", base, resting)
        assertNotEquals("a surface with no alpha to raise does not move, so 70% of the keypad is dead", resting, pressed)
        assertTrue(
            "the press must travel toward the tint, not away from it",
            pressed.blue > resting.blue && pressed.red > resting.red,
        )
    }

/**
 * **This test's premise was wrong and the colour change is what proved it.**
 *
 * The first version tinted toward `accent.primary` and asserted that the accent-filled tier therefore
 * moved in alpha and *not* in hue, on the argument that a press promotes a key toward the accent cue.
 * That argument was sound while the tint target *was* the accent. The user then set the tint to
 * `#2438BD`, which is not the accent, so that tier now moves in hue as well and the old assertion would
 * have been a test protecting a coincidence.
 *
 * What survives is the part that is actually load-bearing: **a surface whose resting fill is already
 * close to the tint must still move**, because a press that is invisible on the `=` key — the 10% tier,
 * the only key a user reaches for deliberately — is the failure worth guarding, and this asserts movement
 * in both channels so neither can be reintroduced as the only one.
 */
    @Test
    fun `a fill that already sits near the tint moves too, and not only in its alpha`() {
        val tint = androidx.compose.ui.graphics.Color(0xFF2438BD)
        val accent = androidx.compose.ui.graphics.Color(0xFFFF7420)
        val base = accent.copy(alpha = 0.3f)
        val pressed = pressFillFor(base, tint, 1f)

        assertTrue("its alpha must still rise", pressed.alpha > base.alpha)
        assertNotEquals(
            "with a tint that is not the accent, a translucent accent fill moves in hue too",
            base.blue,
            pressed.blue,
        )
        assertNotEquals("and it is no longer the accent's own hue", accent.blue, pressed.blue)
    }

    /**
     * A surface that has no fill of its own takes the press on its *content* instead, and the two
     * answers must not drift apart. This is the mode selector's label, and it is the only
     * interactive surface in the module that does not scale under a press.
     *
     * **They agree only because the palette's tint is opaque, and that is worth pinning rather than
     * assuming.** `pressFillFor` forces the tint to the *base's* alpha before lerping, so a press
     * cannot change a surface's transparency; `pressTintFor` uses the tint's own alpha, because a
     * glyph has no overlay to raise and borrowing one would be an alpha change on type. With an opaque
     * tint the two are the same expression and this passes. With a translucent one they would
     * disagree, and the disagreement is a real difference in what each is for rather than a bug — so
     * the test states the precondition instead of asserting an identity that only holds sometimes.
     *
     * `Color(0xFF2438BD)` and not `Color(0x2438BD)`: the constructor taking a `Long` is **ARGB**, and
     * a six-digit literal has an alpha byte of `0x00`, so the "tint" would be fully transparent. Four
     * literals in this file were written that way and **passed anyway** — `lerp` moves every channel
     * including RGB whatever the alpha, so a colour-relationship assertion cannot catch it and only
     * the `base.copy(alpha = …)`-shaped ones could. A test that is green for the wrong reason is worse
     * than a failing one, and the fix is not an assertion but writing the literal correctly.
     */
    @Test
    fun `a label takes the same tint a surface does, given an opaque tint`() {
        val tint = androidx.compose.ui.graphics.Color(0xFF2438BD)
        val base = androidx.compose.ui.graphics.Color(0xFF0F0F18)
        for (press in listOf(0f, 0.25f, 0.5f, 1f)) {
            assertEquals(
                "a label and a surface disagree about the tint at press=$press",
                pressTintFor(base, tint, press),
                pressFillFor(base, tint, press),
            )
        }
    }

/**
     * The ceiling, and the assertion this module lost when the press moved.
     *
     * §4.9's brighten was a plain multiplication into `Color.copy(alpha =)`, so a surface already near
     * opaque could ask for an alpha above 1. Compose silently held it at 1 through
     * `fastCoerceIn(0f, 1f)`, which is why the old code got away with it and why the old comment
     * called the ceiling "a packed byte off the end of a float" — the clamp was Compose's, not ours,
     * and the day Compose stopped clamping there would have been nothing here to notice. The clamp is
     * now explicit in `pressFillFor` and this asserts it directly, including the extreme press value.
     *
     * **The loop is over alphas and presses rather than over the tiers, and that is the other change
     * here.** `pressFillFor` used to take a `GlassStyle` and every call site supplied one — **and no body
     * ever read it**, so this loop walked three values that produced byte-identical results three times
     * over. **The tier is not an argument any more, so there is nothing here to walk**, and the coverage
     * this test was buying is now bought where it actually lives: the two families of surface that call
     * this function are `aionGlassBody`'s three tiers and the flat body's one, and both are a single line
     * at their own call site.
     */
    @Test
    fun `a press cannot push a fill past opaque, at any alpha or any press`() {
        for (alpha in listOf(0.0f, 0.09f, 0.13f, 0.14f, 0.5f, 0.99f, 1f)) {
            for (press in listOf(0f, 0.5f, 1f, 1.8f, -0.4f)) {
                val accent = androidx.compose.ui.graphics.Color(0xFFFF7420)
                val out = pressFillFor(accent.copy(alpha = alpha), accent, press)
                assertTrue(
                    "alpha=$alpha press=$press produced ${out.alpha}",
                    out.alpha in 0f..1f,
                )
            }
        }
    }

    /**
     * The press is a fraction, and an out-of-range one saturates rather than extrapolating.
     *
     * `press` comes from an `Animatable` driven by a spec, so it is in `0f..1f` by construction and
     * these two arguments cannot occur — which is the point. A `press` of 1.8 is a spec that
     * overshoots, and `lerp` *extrapolates* on an out-of-range fraction rather than saturating, so an
     * unclamped version of this function would paint past the accent and produce a colour that is
     * neither the resting tier nor the pressed one. The clamp is asserted to make a full press and an
     * absurd press the same colour.
     */
    @Test
    fun `a press outside 0 to 1 saturates at the end rather than running past the accent`() {
        val base = androidx.compose.ui.graphics.Color(0xFF0F0F18)
        val accent = androidx.compose.ui.graphics.Color(0xFFFF7420)
        assertEquals(
            pressFillFor(base, accent, 1f),
            pressFillFor(base, accent, 4f),
        )
        assertEquals(
            pressFillFor(base, accent, 0f),
            pressFillFor(base, accent, -2f),
        )
    }
}
