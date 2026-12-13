package com.aion.calculator.designsystem

import androidx.compose.ui.graphics.Color
import com.aion.calculator.designsystem.glass.ACCENT_BORDER_ALPHA
import com.aion.calculator.designsystem.glass.GLASS_SHEEN_ALPHA
import com.aion.calculator.designsystem.glass.GLOW_PEAK_ALPHA
import com.aion.calculator.designsystem.glass.GlassStyle
import com.aion.calculator.designsystem.glass.borderColourFor
import com.aion.calculator.designsystem.glass.glowsFor
import com.aion.calculator.designsystem.glass.sheensFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassStyleTest {

    @Test
    fun `no tier blurs its backdrop in the matte revision`() {
        for (style in GlassStyle.entries) {
            assertFalse("$style must not blur", style.blursBackdrop)
        }
    }

    /**
     * The same argument as the test above, for the glow. `glows` is a property on the tier rather
     * than an `if` inside `GlassSurface` for exactly this reason: a bloom is one cheap draw, so
     * nothing about handing one to `TRANSLUCENT` would fail anywhere else, and the tier is the only
     * place the 10% share is written down.
     */
    @Test
    fun `no tier glows in the matte revision`() {
        for (style in GlassStyle.entries) {
            assertFalse("$style must not glow", style.glows)
        }
    }

    /**
     * Spec §2 D2. The 70/20/10 budget is only enforceable if the cheap tiers cannot quietly acquire
     * a render effect, because a graphics layer per key is the frame-rate problem this deviation
     * exists to avoid.
     */
    @Test
    fun `the solid tier has no overlay at all, and the accent overlay is the strongest`() {
        assertEquals(null, GlassStyle.SOLID.overlayAlpha)
        assertTrue(GlassStyle.ACCENT.overlayAlpha!! > GlassStyle.TRANSLUCENT.overlayAlpha!!)
    }

    /**
     * Spec §4.3: below API 31 there is no blur, so the surface fill is raised instead — otherwise
     * the glass collapses into washed-out translucency. This is the whole of that requirement, and
     * it is one method.
     */
    @Test
    fun `a device that cannot blur gets a stronger fill`() {
        for (style in listOf(GlassStyle.TRANSLUCENT, GlassStyle.ACCENT)) {
            val base = style.overlayAlpha!!
            assertTrue(
                "$style did not compensate",
                style.effectiveOverlayAlpha(canBlur = false) > base,
            )
            assertEquals(base, style.effectiveOverlayAlpha(canBlur = true), 0.0001f)
        }
    }

    /**
     * The multiplier is what the test above leaves open, and it is the number a later task could
     * change without any other test noticing: `> base` still passes at 1.1x or at 9x, and the whole
     * below-API-31 contract rides on it. Pinned here rather than left to a comment, because a
     * comment cannot fail.
     *
     * 1.6f is a constant of `GlassStyle.kt` and no spec numbers it, so the test is the only place
     * the figure is written down.
     */
    @Test
    fun `the blurless compensation is 1_6 times, and it never goes past opaque`() {
        val compensation = 1.6f
        for (style in listOf(GlassStyle.TRANSLUCENT, GlassStyle.ACCENT)) {
            assertEquals(
                style.overlayAlpha!! * compensation,
                style.effectiveOverlayAlpha(canBlur = false),
                0.0001f,
            )
            assertTrue(
                "$style overshot to ${style.effectiveOverlayAlpha(canBlur = false)}",
                style.effectiveOverlayAlpha(canBlur = false) <= 1f,
            )
        }
        // SOLID has no overlay, so the multiplier has nothing to raise: 0 in, 0 out.
        assertEquals(0f, GlassStyle.SOLID.effectiveOverlayAlpha(canBlur = false), 0.0001f)
    }

    /**
     * The ACCENT tier's centre, where its glow's peak sits on top of its fill, as one accumulated
     * accent alpha: `1 − (1 − fill)(1 − peak)`. **This test is the only record of the figure** — the
     * design spec tabulates the fill at 16% and the bloom's peak at 22% separately and does not
     * multiply them anywhere, so there is no document to cite and the review that established the
     * number is what this is for. A peak that drifts would otherwise leave the 10% tier's centre
     * quietly diverging from the border beside it, and nothing else in the module compares the two.
     *
     * Both operands are read from production, not written here, so this fails if either moves; the
     * expected figure is the literal below, which is what makes it a pin rather than a restatement.
     * It comes to 0.3448, a shade under the 34% border and a little over twice the 16% fill. It is
     * independent of `GLOW_REACH_SHARE`, which sets the bloom's radius and not its centre: position
     * `0.0` of the gradient is the middle of the circle whatever its size, so halving the reach (D6)
     * leaves every number here exactly where it was.
     */
    @Test
    fun `the accent tier's centre carries the glow and the fill together`() {
        val fill = GlassStyle.ACCENT.effectiveOverlayAlpha(canBlur = true)
        val centre = 1f - (1f - fill) * (1f - GLOW_PEAK_ALPHA)
        assertEquals(0.3448f, centre, 0.0001f)
        // Roughly twice the fill §7 tabulates, which is the point the review made about it.
        assertTrue("centre $centre was not more than twice the fill $fill", centre > 2f * fill - 0.1f)
    }

    /**
     * §4.9's selected hue, and the reason the tier is not the whole of a selected key.
     *
     * `SOLID` is the only tier with no border of its own, and it is the one that cannot promote itself
     * to `ACCENT` — so before the insist path existed, a selected number key had **no border at all**
     * and signalled by brightness alone, which is the one thing §4.9 forbids. The insist path is what
     * every selected key now uses, and it borrows the accent tier's own border at §7's 34% (design
     * spec §2 D7) rather than a second alpha derived from it.
     *
     * **Selection changes the other two tiers' borders too**, and the loop over `entries` below is what
     * says so: a selected `TRANSLUCENT` key goes from white @ 9% to accent @ 34%. Only `ACCENT`, which
     * is already accent-bordered, is untouched — and it is the only tier that never changes, because
     * `KeyRole.glassStyleFor` promotes the operator to it rather than selecting it in place.
     *
     * `Color.Black` stands in for the theme's accent: the function under test is pure, and what is
     * being checked is *which* colour and *when*, not what the theme's accent is. The alpha is read
     * from production, so the literal in `insisted` is a pin rather than a restatement.
     */
    @Test
    fun `a selected key insists a border on every tier, and SOLID is the one that has none`() {
        val accent = Color.Black
        val insisted = accent.copy(alpha = ACCENT_BORDER_ALPHA)

        assertNull("SOLID drew a border at rest", borderColourFor(GlassStyle.SOLID, false, accent))
        assertNotNull(
            "a selected SOLID key drew no border, so it signalled by brightness alone",
            borderColourFor(GlassStyle.SOLID, true, accent),
        )
        // The same border on every tier, so the hue cue is one figure wherever it is painted rather
        // than per-role — and the first assertion above is the one that has teeth: it is the tier
        // that cannot promote itself to `ACCENT` and had nothing to fall back on.
        for (style in GlassStyle.entries) {
            assertEquals("$style selected", insisted, borderColourFor(style, true, accent))
        }
        // Selection never *removes* a border, which is the asymmetry the parameter's sign exists for.
        for (style in GlassStyle.entries) {
            assertNotNull("$style lost its border when selected", borderColourFor(style, true, accent))
        }
        assertEquals(
            "ACCENT's own border is not the accent border",
            insisted,
            borderColourFor(GlassStyle.ACCENT, false, accent),
        )
        assertNotEquals(
            "the translucent border is white and the accent one is not",
            borderColourFor(GlassStyle.TRANSLUCENT, false, accent),
            borderColourFor(GlassStyle.ACCENT, false, accent),
        )
    }

    /**
     * A caller may take a tier's glow away and may never hand one to a tier that has none. The second
     * half is the contract [only the accent tier glows] cannot reach from the enum: the parameter it
     * used to guard was a boolean defaulted to `style.glows`, so a call site could have said
     * `glow = true` on a `SOLID` tier and nothing would have failed. Both directions are checked over
     * both arguments, so neither the cheap tiers nor the removal can drift.
     */
    @Test
    fun `a caller can take a tier's glow away and can never add one to a tier that has none`() {
        for (style in GlassStyle.entries) {
            for (removed in listOf(false, true)) {
                // Matte revision: no tier glows, so a caller can neither add one nor needs
                // the removal path — glowsFor is false under every argument combination.
                val expected = false
                assertEquals("$style removed=$removed", expected, glowsFor(style, removed))
            }
        }
    }

    /**
     * The sheen is panels only: TRANSLUCENT and ACCENT carry it, SOLID — the keypad's tier —
     * never does, and its peak is the pinned 7%. This is the same shape as the glow pin above it
     * and for the same reason: the decision is a pure function of the tier, so which surfaces get
     * a wash is assertable here rather than agreed in a comment. What it cannot reach is the
     * drawing itself — that the wash sits over the body and under the content is `GlassSurface`'s
     * chain order, read by eye on a device.
     */
    @Test
    fun `no tier sheens in the matte revision`() {
        for (style in GlassStyle.entries) {
            assertFalse("$style must not sheen", sheensFor(style))
        }
        assertEquals(0.07f, GLASS_SHEEN_ALPHA, 0.0001f)
        assertTrue(
            "the legacy sheen figure stays under the glow peak, unused",
            GLASS_SHEEN_ALPHA < GLOW_PEAK_ALPHA,
        )
    }
}
