package com.aion.calculator.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.KEY_CIRCLE_PERCENT
import com.aion.calculator.designsystem.components.KEY_FACE_ACCENT_TOP_DARKEN
import com.aion.calculator.designsystem.components.KEY_FACE_BOTTOM_DARKEN
import com.aion.calculator.designsystem.components.KEY_FACE_FUNCTION_BOTTOM_LIGHTEN
import com.aion.calculator.designsystem.components.KEY_FACE_FUNCTION_TOP_LIGHTEN
import com.aion.calculator.designsystem.components.KEY_FACE_TOP_LIGHTEN
import com.aion.calculator.designsystem.components.KEY_HIGHLIGHT_ALPHA
import com.aion.calculator.designsystem.components.KEY_DISABLED_ALPHA
import com.aion.calculator.designsystem.components.KEY_LABEL_PRESS_SCALE
import com.aion.calculator.designsystem.components.KEY_PRESS_SCALE
import com.aion.calculator.designsystem.components.KEY_PRESS_TRAVEL
import com.aion.calculator.designsystem.components.KEY_SELECTED_BORDER
import com.aion.calculator.designsystem.components.KEY_SHADOW_ALPHA
import com.aion.calculator.designsystem.components.KeyRole
import com.aion.calculator.designsystem.components.KeyState
import com.aion.calculator.designsystem.components.keyFaceFor
import com.aion.calculator.designsystem.glass.ACCENT_BORDER_ALPHA
import com.aion.calculator.designsystem.glass.GlassStyle
import com.aion.calculator.designsystem.glass.glassHighlightAlpha
import com.aion.calculator.designsystem.theme.AccentDuo
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.token.AionPalette
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyRoleTest {

    /**
     * Spec §2 D2 and §7. Only the `=` key is the accent tier at rest, and the selected operator
     * joins it — which is what makes the 10% share a 10% share rather than a suggestion.
     */
    @Test
    fun `only equals is the accent tier at rest`() {
        assertEquals(GlassStyle.ACCENT, KeyRole.EQUALS.glassStyle)
        assertEquals(GlassStyle.TRANSLUCENT, KeyRole.OPERATOR.glassStyle)
        for (role in listOf(KeyRole.NUMBER, KeyRole.FUNCTION, KeyRole.DESTRUCTIVE)) {
            assertEquals(GlassStyle.SOLID, role.glassStyle)
        }
    }

    /**
     * The second half of that rule, which is the half that decides what a selected key may look
     * like. `SELECTED` is the only value that moves a tier and the operator the only role it moves, so
     * the other four roles keep their own tier when selected — and a selected `SOLID` key is a cell
     * this system paints, because `CalculatorKey` is public and takes a public `state`, and
     * `KeyGallery` renders one for each `SOLID` role. What it keeps and what it borrows are two
     * different questions: the tier is this function's, and the border is `borderColourFor`'s, which
     * `GlassStyleTest` covers.
     */
    @Test
    fun `the operator is the only role that changes tier, and only when selected`() {
        assertEquals(GlassStyle.ACCENT, KeyRole.OPERATOR.glassStyleFor(KeyState.SELECTED))
        for (role in KeyRole.entries) {
            if (role == KeyRole.OPERATOR) continue
            assertEquals(role.name, role.glassStyle, role.glassStyleFor(KeyState.SELECTED))
        }
    }

    /**
     * A press multiplies the tier's alpha by a named constant; it never moves the key to a different
     * tier. If it could, the 70/20/10 budget would depend on whether a finger happened to be down.
     *
     * **Press is not a [KeyState], so this cannot test it directly, and that is why the enum was
     * reduced.** What it can test is the complement, which is the stronger half: a key's tier is a
     * function of its role and its resting state and nothing else, so every state that is *not*
     * [KeyState.SELECTED] leaves every role's tier exactly where it rests. The test above pins the
     * other side — that `SELECTED` is the only value that moves a tier, and the operator the only
     * role it moves. Together the two say the tier is total and constant, and no third input reaches
     * it. With `PRESSED` in the enum, neither held: a press replaced the caller's state instead of
     * joining it, so a held operator could leave the accent tier on the way down.
     */
    @Test
    fun `the tier is a function of role and state alone, and press is not a state`() {
        for (role in KeyRole.entries) {
            for (resting in listOf(KeyState.IDLE, KeyState.DISABLED)) {
                assertEquals(
                    "${role.name} left the tier at $resting",
                    role.glassStyle,
                    role.glassStyleFor(resting),
                )
            }
        }
    }

    /**
     * Every role's label style, not two of the five, and the styles themselves rather than their
     * sizes. Three reasons, in the order they matter:
     *
     * 1. **All five roles.** The pair this used to pin — `FUNCTION` at 17sp, `NUMBER` at 22sp — left
     *    the other three unchecked, so `OPERATOR` moving to `keyLabelFn`, a real mistake that would
     *    render a scientific operator at the scientific tier's 17sp, passed the suite.
     * 2. **The objects, not the sizes.** `AionTypeScale.Style` is a data class, so its `equals`
     *    compares `sizeSp`, `weight`, `letterSpacingEm` and `tabular` together, and comparing the
     *    objects pins all four. Comparing sizes alone left a weight change passing on all five roles —
     *    which is the risk a sentence in this file claimed to be avoiding and was not.
     * 3. **The literals, as well as the identity.** The first assertion compares each role against the
     *    token, so a token whose own figures moved would satisfy every one of them. §6.2's numbers are
     *    therefore written out too, which makes this the only place the key-label size and weight are
     *    pinned: `AionTypeScaleTest` covers the ladder and the tabular figures, not these.
     */
    @Test
    fun `the key label style is the function one only for the scientific role`() {
        assertEquals(AionTypeScale.keyLabelFn, KeyRole.FUNCTION.labelStyle)
        for (role in KeyRole.entries) {
            if (role == KeyRole.FUNCTION) continue
            assertEquals("${role.name} label style", AionTypeScale.keyLabel, role.labelStyle)
        }
        assertEquals(17f, KeyRole.FUNCTION.labelStyle.sizeSp, 0.01f)
        assertEquals(500, KeyRole.FUNCTION.labelStyle.weight)
        assertEquals(22f, KeyRole.NUMBER.labelStyle.sizeSp, 0.01f)
        assertEquals(500, KeyRole.NUMBER.labelStyle.weight)
    }

    /**
     * Spec §4.9's press and disabled figures, §7's accent border and selected highlight, pinned as
     * numbers rather than left in comments — `AionMotion`'s own rule is that a component may not name a
     * duration, and the same argument applies to an alpha nobody is allowed to drift.
     *
     * The key's own highlight is not in this list, and that is deliberate: a key draws none, and
     * `the key draws no top highlight, and the arithmetic says why` below is where that is pinned.
     *
     * [ACCENT_BORDER_ALPHA] is here because a `SELECTED` key insists it on every tier, and that border
     * is the hue cue §4.9's "never colour alone" rule leans on. The decision that uses it,
     * `borderColourFor`, is a pure function and `GlassStyleTest` pins it, so the figure below is a
     * second and independent pin rather than the only one. What no JVM test in this module can reach
     * is the wiring — the two arguments `aionGlassBody` passes to that function — which is a fact
     * about this module's testing and not a claim that the wiring is covered.
     */
    @Test
    fun `the press, disabled and selected figures are the spec's`() {
        assertEquals(0.96f, KEY_PRESS_SCALE, 0.0001f)
        assertEquals(0.4f, KEY_DISABLED_ALPHA, 0.0001f)
        assertEquals(2f, KEY_SELECTED_BORDER.value, 0.0001f)
        assertEquals(0.34f, ACCENT_BORDER_ALPHA, 0.0001f)
        // The press's secondary motion, pinned beside the figures it rides: a 1dp sink and a
        // 0.97 label step, both off the one fraction. A drift in either is a press that reads
        // differently from the one this table settles, and neither is visible to a review that
        // only reads the diff's numbers — which is why they are numbers here.
        assertEquals(1f, KEY_PRESS_TRAVEL.value, 0.0001f)
        assertEquals(0.97f, KEY_LABEL_PRESS_SCALE, 0.0001f)
        assertTrue(
            "the label's step is smaller than the key's, so the caption settles into the key " +
                "rather than leading it",
            KEY_LABEL_PRESS_SCALE > KEY_PRESS_SCALE,
        )
    }

    /**
     * **A key draws no top highlight, and this pins that.** Two renders of this screen showed every key
     * as two blocks with a seam across it rather than as a raised surface, and the cause was arithmetic
     * rather than taste: design spec section 7 asks for "white @ 10%" over `bg.raised` (#0F0F18), and
     * that is a **153% relative luminance jump**, 15.6 to 39.6 of 255. Softening the arc into a gradient
     * removed the hard edge and not the reading, because the band itself was too strong. An alpha near
     * 0.033 is what keeps the jump under about 8 units, so the spec's figure is roughly three times what
     * this surface can carry and the key takes none.
     *
     * **This test replaces two others, and deleting them is part of the change rather than a tidy-up.**
     * `the press brighten multiplies the highlight, and full white is the ceiling it is held to` and
     * `a press can only add light to a highlight, for any role in any state` both pinned the
     * composition of an alpha the key no longer asks for. They would have stayed green while describing
     * nothing the component does, **which is worse than a failing test**: a green test that no longer has
     * a subject is a false signal. The monotonicity idea they carried is not lost, it is now vacuous,
     * because a press can no longer take light away from a highlight that is not there.
     *
     * The second assertion is the one that stops the two surfaces being conflated: the display panel
     * still draws a highlight, at the spec's own figure, and a future edit that reached for a single
     * shared constant would take that away as well.
     */
    @Test
    fun `a key draws no top highlight, and the arithmetic says why`() {
        assertEquals(0f, KEY_HIGHLIGHT_ALPHA, 0.0001f)
        assertTrue(
            "the display panel's highlight is gone as well, and the two surfaces are not the same thing",
            glassHighlightAlpha > 0f,
        )
    }

    /**
     * §4.9's "+6% brightness" no longer lives on this side of the module, and that is the point of the
     * change rather than a detail of it: `KEY_PRESS_BRIGHTEN` was multiplied into an overlay alpha,
     * which is a no-op on the 70% `SOLID` tier, so the key's only brightness lever was the top
     * highlight above. Turning that highlight off took the press with it, and 70% of the keypad was
     * left with nothing but a scale. The figure now lives beside the function that applies it, as
     * `PRESS_OVERLAY_GAIN` and `PRESS_TINT_AMOUNT` in `GlassPress.kt`, and `GlassPressTest` pins both
     * **and** the property this test used to protect — that a press cannot push a fill past opaque.
     *
     * Moving the assertion is not a tidiness: the old one tested arithmetic on a constant, whereas the
     * clamp it was protecting now lives inside `pressFillFor`, and a test that pins a constant while
     * the code that consumes it has moved is a test that has quietly stopped describing anything.
     */

    // ---------------------------------------------------------------------------
    // Task 4 of the iOS redesign: the key face itself. Operators take colour 1
    // (`accentPrimary`), equals takes colour 2 (`accentEquals`), digits stay
    // neutral, and every face is a two-stop gradient (lightened top, darkened
    // bottom) over its base colour — asserted here as mapping, never as pixels.
    // ---------------------------------------------------------------------------

    private fun gradientOf(base: Color): Pair<Color, Color> = Pair(
        androidx.compose.ui.graphics.lerp(base, Color.White, KEY_FACE_TOP_LIGHTEN),
        androidx.compose.ui.graphics.lerp(base, Color.Black, KEY_FACE_BOTTOM_DARKEN),
    )

    /**
     * The accent faces' gradient: **both stops darkened from the base**, top less than bottom.
     *
     * **Not the neutral gradient's lightened top, and the reason is measured, not aesthetic.**
     * White on Flare's `#FF4A1C` lightened 18% toward white is 2.83:1 and on Emerald's `#0CA678`
     * is 2.54:1 — both under the dark theme's 3.0:1 glyph bar at the exact pixels the upper
     * glyph strokes sit on. Darkening the top stop instead puts every duo's worst stop at
     * 3.63:1 or better in the dark theme and 7.3:1 or better in the light one, with the
     * top-to-bottom progression — and so the depth — unchanged.
     */
    private fun accentGradientOf(base: Color): Pair<Color, Color> = Pair(
        androidx.compose.ui.graphics.lerp(base, Color.Black, KEY_FACE_ACCENT_TOP_DARKEN),
        androidx.compose.ui.graphics.lerp(base, Color.Black, KEY_FACE_BOTTOM_DARKEN),
    )

    @Test
    fun `operators take colour one and equals takes colour two, in every duo and mode`() {
        for (duo in AccentDuo.entries) {
            for (mode in ThemeMode.entries) {
                val colors = AionPalette.colorsFor(mode, duo)
                val (opTop, opBottom) = accentGradientOf(colors.accentPrimary)
                val op = keyFaceFor(KeyRole.OPERATOR, colors)
                assertEquals("$duo $mode operator top", opTop, op.top)
                assertEquals("$duo $mode operator bottom", opBottom, op.bottom)
                assertEquals("$duo $mode operator label is white on the accent fill", Color.White, op.label)
                assertEquals("$duo $mode operator shadow is colour one", colors.accentPrimary, op.shadow)
                assertEquals("$duo $mode operator shadow alpha", KEY_SHADOW_ALPHA, op.shadowAlpha, 0.0001f)

                val (eqTop, eqBottom) = accentGradientOf(colors.accentEquals)
                val eq = keyFaceFor(KeyRole.EQUALS, colors)
                assertEquals("$duo $mode equals top", eqTop, eq.top)
                assertEquals("$duo $mode equals bottom", eqBottom, eq.bottom)
                assertEquals("$duo $mode equals label is white on the equals fill", Color.White, eq.label)
                assertEquals("$duo $mode equals shadow is colour two", colors.accentEquals, eq.shadow)
            }
        }
    }

    @Test
    fun `digits stay neutral and function keys are a pastel of colour one`() {
        for (duo in AccentDuo.entries) {
            for (mode in ThemeMode.entries) {
                val colors = AionPalette.colorsFor(mode, duo)
                val (top, bottom) = gradientOf(colors.bgRaised)
                val number = keyFaceFor(KeyRole.NUMBER, colors)
                assertEquals("$duo $mode digit top", top, number.top)
                assertEquals("$duo $mode digit bottom", bottom, number.bottom)
                assertEquals("$duo $mode digit label", colors.textPrimary, number.label)
                assertEquals("$duo $mode digit shadow is black", Color.Black, number.shadow)

                val fn = keyFaceFor(KeyRole.FUNCTION, colors)
                assertEquals(
                    "$duo $mode function top is colour one lightened toward white",
                    androidx.compose.ui.graphics.lerp(
                        colors.accentPrimary,
                        Color.White,
                        KEY_FACE_FUNCTION_TOP_LIGHTEN,
                    ),
                    fn.top,
                )
                assertEquals(
                    "$duo $mode function bottom is colour one less lightened, so the gradient deepens",
                    androidx.compose.ui.graphics.lerp(
                        colors.accentPrimary,
                        Color.White,
                        KEY_FACE_FUNCTION_BOTTOM_LIGHTEN,
                    ),
                    fn.bottom,
                )
                assertEquals("$duo $mode function label is ink on the pastel face", Color.Black, fn.label)
                assertEquals("$duo $mode function shadow is colour one", colors.accentPrimary, fn.shadow)
            }
        }
    }

    @Test
    fun `the destructive key keeps the neutral face with the destructive label`() {
        val colors = AionPalette.colorsFor(ThemeMode.DARK, AccentDuo.VOLT)
        val face = keyFaceFor(KeyRole.DESTRUCTIVE, colors)
        val number = keyFaceFor(KeyRole.NUMBER, colors)
        assertEquals(number.top, face.top)
        assertEquals(number.bottom, face.bottom)
        assertEquals(colors.statusDestructive, face.label)
    }

    @Test
    fun `a selected operator earns the colour-one border and an idle one has none`() {
        val colors = AionPalette.colorsFor(ThemeMode.DARK, AccentDuo.FLARE)
        assertEquals(colors.accentPrimary, keyFaceFor(KeyRole.OPERATOR, colors, KeyState.SELECTED).border)
        assertEquals(null, keyFaceFor(KeyRole.OPERATOR, colors, KeyState.IDLE).border)
        assertEquals(null, keyFaceFor(KeyRole.NUMBER, colors, KeyState.SELECTED).border)
    }

    @Test
    fun `keys are circles and cast the accent shadow at forty two percent`() {
        assertEquals(50, KEY_CIRCLE_PERCENT)
        assertEquals(0.42f, KEY_SHADOW_ALPHA, 0.0001f)
        assertEquals(72.dp, AionSpacing.keyHeight)
    }

    /**
     * **The glyph clears its bar on both stops of both accent gradients, and on both function
     * stops — because a gradient is drawn, not a fill.**
     *
     * `AionPaletteTest` holds the base fills at ≥3.0:1 (dark) / ≥4.5:1 (light) under white, but
     * the key is painted as a two-stop gradient, so the base colour is the one value never
     * actually drawn. This test measures the stops that are drawn: white on the operator's and
     * equals' top and bottom stops at the palette's own bars, and ink on the function face's
     * stops at the ordinary 4.5:1 text bar — the function glyphs are short words (`AC`, `±`),
     * ordinary text by any definition.
     */
    @Test
    fun `the glyph clears its bar on both gradient stops of every accent and function face`() {
        for (duo in AccentDuo.entries) {
            for (mode in ThemeMode.entries) {
                val colors = AionPalette.colorsFor(mode, duo)
                val bar = if (mode == ThemeMode.DARK) 3.0 else 4.5
                val op = keyFaceFor(KeyRole.OPERATOR, colors)
                val eq = keyFaceFor(KeyRole.EQUALS, colors)
                for ((name, stop) in listOf(
                    "operator top" to op.top,
                    "operator bottom" to op.bottom,
                    "equals top" to eq.top,
                    "equals bottom" to eq.bottom,
                )) {
                    val ratio = Contrast.ratio(Color.White, stop)
                    assertTrue(
                        "white on $duo's $name stop in $mode was $ratio, under the $bar:1 glyph bar",
                        ratio >= bar,
                    )
                }
                val fn = keyFaceFor(KeyRole.FUNCTION, colors)
                for ((name, stop) in listOf("function top" to fn.top, "function bottom" to fn.bottom)) {
                    // **Composited over `bgBase` first, because a translucent stop has no ratio
                    // until it sits on what the device draws it over — the screen's base.** The
                    // pastel stops are opaque (colour 1 lightened toward white), so the
                    // composite is the identity today; it stays so a future translucent stop
                    // is measured on the surface it is actually drawn over.
                    val solid = Contrast.composite(stop, stop.alpha, colors.bgBase)
                    val ratio = Contrast.ratio(Color.Black, solid)
                    assertTrue(
                        "ink on $duo's $name stop in $mode was $ratio, under the 4.5:1 text bar",
                        ratio >= 4.5,
                    )
                }
            }
        }
    }
}
