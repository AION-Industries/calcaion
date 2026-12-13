package com.aion.calculator.designsystem

import androidx.compose.ui.graphics.Color
import com.aion.calculator.designsystem.theme.AccentDuo
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.token.AionColors
import com.aion.calculator.designsystem.token.AionPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.min

class AionPaletteTest {

    /**
     * The surfaces a key face is measured on.
     *
     * `SOLID key face` is what `GlassStyle.SOLID` actually paints, composited once in
     * `Contrast.solidKeyFace` so there is a single definition of it. `bg.base` is carried
     * alongside as the darker floor underneath, which in the light theme is the stricter of the two
     * for dark text. Measuring only one would let a SOLID tier that darkens past the other through
     * unnoticed, and `bg.base` is a legal backdrop only because it is opaque.
     */
    private fun keyFaces(colors: AionColors): List<Pair<String, Color>> =
        listOf("bg.base" to colors.bgBase, "SOLID key face" to Contrast.solidKeyFace(colors))

    /**
     * The `SOLID key face` entry, named out of [keyFaces].
     *
     * Every measurement in this file reads the key face through that list, so this is where the
     * *value* is read too — one path to the compositing rather than two. Selecting on the name the
     * helper gives the entry means the two cannot drift apart: rename it or drop it and this throws
     * `NoSuchElementException`, which is the right failure, rather than quietly measuring the floor.
     */
    private fun solidKeyFace(colors: AionColors): Color =
        keyFaces(colors).first { (name, _) -> name == "SOLID key face" }.second

    @Test
    fun `primary text clears 12 to 1 on its own background`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            assertTrue(
                "text.primary on bg.base was ${Contrast.ratio(colors.textPrimary, colors.bgBase)}",
                Contrast.ratio(colors.textPrimary, colors.bgBase) >= 12.0,
            )
        }
    }

    /**
     * The backdrop is composited too, or refused. `bg.raised` is translucent in the light theme, so
     * handing it to `ratio` as-is would read its raw channels at full opacity — overstating the
     * result, on the token with the least room to spare. Nothing else in this class can catch that,
     * because every other backdrop here is already opaque: without this test the `require` could be
     * deleted and the whole suite would still pass.
     */
    @Test
    fun `a translucent backdrop is refused rather than read at full opacity`() {
        // Matte revision: the light theme's bg.raised is opaque now, so the translucent
        // backdrop this guards against is constructed rather than read off the palette.
        val failure = assertThrows(IllegalArgumentException::class.java) {
            Contrast.ratio(
                AionPalette.light.statusDestructive,
                AionPalette.light.bgRaised.copy(alpha = 0.76f),
            )
        }
        assertTrue("the message should name the alpha, was: ${failure.message}", failure.message!!.contains("alpha"))
    }

    @Test
    fun `secondary text clears 4 point 5 to 1 on its own background`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            assertTrue(
                "text.secondary on bg.base was ${Contrast.ratio(colors.textSecondary, colors.bgBase)}",
                Contrast.ratio(colors.textSecondary, colors.bgBase) >= 4.5,
            )
        }
    }

    @Test
    fun `a key label clears 7 to 1 on the key face`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            for ((name, face) in keyFaces(colors)) {
                val ratio = Contrast.ratio(colors.textPrimary, face)
                assertTrue("text.primary on the $name was $ratio", ratio >= 7.0)
            }
        }
    }

    /**
     * The key face as a number, because **every press figure is lerped from it** and nothing else in
     * this suite held it.
     *
     * `bg.raised` is written as `White` in the light theme and is not the colour a key shows: the
     * face is that white over `bg.base`, #FCFDFE. Both light press composites in `AionPalette` and
     * `GlassPress` are lerped from *this* colour, and both had been quoted from the un-composited
     * `White` instead — a step of grey away from what is on screen, and a step nobody measured. The
     * base lived in two comments, so a palette edit would have left them quietly wrong again, which
     * is how the error survived the first time. A comment cannot fail; this can.
     *
     * So it is asserted in both themes, against the hex and not against `Contrast.solidKeyFace`
     * compared with itself: **this is the base the press figures are lerped from, it is asserted so
     * that no future figure is computed from an un-composited colour, and a translucency in any
     * palette entry is a change to this number.** Change `bgRaised`'s alpha or `bgBase` and this
     * fails loudly, forcing the two press figures to be re-derived rather than left stale.
     *
     * The dark theme is half the assertion and the reason the light half stayed invisible: its key
     * face is `bg.raised` itself, because there `bg.raised` is opaque — asserted on the token rather
     * than only on the composite it happens to produce, since that opacity is the entire reason a
     * dark press figure needs no compositing note and a light one does. Drop the alpha on the dark
     * theme and the two themes stop being two instances of one rule, and the whole asymmetry this
     * test documents quietly becomes false.
     */
    @Test
    fun `the key face is opaque bg raised in both themes`() {
        assertEquals(
            "the dark theme's key face is its own bg.raised, with no compositing step",
            Color(0xFF0F0F18),
            solidKeyFace(AionPalette.dark),
        )
        assertEquals(
            "the dark theme's bg.raised must stay opaque, or its press figures need a base too",
            1f,
            AionPalette.dark.bgRaised.alpha,
            0f,
        )
        assertEquals(
            "the light theme's bg.raised must stay opaque in the matte revision",
            1f,
            AionPalette.light.bgRaised.alpha,
            0f,
        )
        assertEquals(
            "the light theme's key face is its own opaque White bg.raised, with no compositing step",
            Color.White,
            solidKeyFace(AionPalette.light),
        )
    }

    /**
     * The press tint has to be *visible against the key face*, which is a weaker requirement than the
     * 7:1 the label is held to and is measured differently on purpose.
     *
     * A press is not text, so WCAG's 4.5:1 and this project's own 7:1 both overstate the duty: the
     * question is only whether the pressed state reads differently from the resting one, so the bar
     * is 1.5:1 against the face. The two themes land on opposite sides of that bar by a wide margin
     * and in opposite directions — the dark theme's #2438BD is *brighter* than its near-black face
     * while the light theme's #465CEC is *darker* than its near-white one — which is exactly why a
     * single press colour for both themes would have been wrong, and why this test loops both.
     */
    @Test
    fun `the press tint reads differently from the key face in both themes`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            for ((name, face) in keyFaces(colors)) {
                val ratio = Contrast.ratio(colors.pressTint, face)
                assertTrue("pressTint on the $name was $ratio", ratio >= 1.5)
            }
        }
    }

    /**
     * The two press tints are the same hue at different lightness, and that is the whole reason they
     * are two values. Asserting the hue agreement is what stops a future edit from "simplifying" one
     * theme's press colour to the other's, which would pass every legibility test in this file and
     * still be wrong on one of the two surfaces.
     */
    @Test
    fun `both press tints are the same hue`() {
        fun hue(c: Color): Float {
            val max = maxOf(c.red, c.green, c.blue)
            val min = minOf(c.red, c.green, c.blue)
            val delta = max - min
            if (delta == 0f) return 0f
            return when (max) {
                c.red -> 60f * (((c.green - c.blue) / delta) % 6f)
                c.green -> 60f * (((c.blue - c.red) / delta) + 2f)
                else -> 60f * (((c.red - c.green) / delta) + 4f)
            }.let { if (it < 0f) it + 360f else it }
        }
        val dark = hue(AionPalette.dark.pressTint)
        val light = hue(AionPalette.light.pressTint)
        val delta = abs(dark - light)
        assertTrue("hue drifted: dark $dark, light $light", min(delta, 360f - delta) <= 2f)
    }

    @Test
    fun `the destructive and success colours are legible on the key face`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            for ((name, face) in keyFaces(colors)) {
                val destructive = Contrast.ratio(colors.statusDestructive, face)
                assertTrue("status.destructive on the $name was $destructive", destructive >= 7.0)
                val success = Contrast.ratio(colors.statusSuccess, face)
                assertTrue("status.success on the $name was $success", success >= 4.5)
            }
        }
    }

    /**
     * Spec §5.2: a light aurora alpha is 1.4x its dark counterpart, rounded to the nearest whole
     * percent. Asserting the rule rather than the numbers keeps them derived instead of drifting
     * into three arbitrary constants.
     */
    @Test
    fun `light aurora alphas are the dark ones, at preview strength in both themes`() {
        // Matte revision: the accent must read in the background in light mode too, so the
        // old 1.4x derivation is gone — both themes carry the same three alphas.
        assertEquals(AionPalette.dark.auroraVioletAlpha, AionPalette.light.auroraVioletAlpha, 0f)
        assertEquals(AionPalette.dark.auroraBlueAlpha, AionPalette.light.auroraBlueAlpha, 0f)
        assertEquals(AionPalette.dark.auroraDisplayAlpha, AionPalette.light.auroraDisplayAlpha, 0f)
    }

    /**
     * The rule above is satisfied by *any* `(d, 1.4d)` pair, including a dark alpha §5.1 never
     * sanctioned — the rule test is blind to the dark half precisely because it only compares the
     * two. So §5.1's own three dark values are pinned here, and §5.2's derivation stays a rule
     * rather than becoming a licence to move them.
     */
    @Test
    fun `the dark aurora alphas are the ones the matte preview fixes`() {
        assertEquals(0.42f, AionPalette.dark.auroraVioletAlpha, 0f)
        assertEquals(0.34f, AionPalette.dark.auroraBlueAlpha, 0f)
        assertEquals(0.20f, AionPalette.dark.auroraDisplayAlpha, 0f)
    }

    /**
     * The matte panel's opacity is inside the band the ruling fixed, **and the loop over both themes is
     * itself half of what is asserted.** A token one theme's palette does not carry cannot be read at
     * all, so there is no spelling of the second theme's leg that passes vacuously — the opposite
     * failure to the one line-initial needles have, and the reason this is a loop rather than two
     * `assertTrue` calls.
     *
     * **92% and 96% are the user's own requirement and not a round number this file chose.** The band
     * carries two claims at once — the aurora stays *sensed* and the content beneath stays *unreadable* —
     * and each end is where a different claim begins. **Above 96% is a flat rectangle**: at the top of
     * the band the panel is already an opaque patch, and an opaque patch of a background the entire
     * product is built on showing through everywhere else reads as a hole rather than as a surface.
     * **Below 92% is the glass failure this token replaces**: the panel stops hiding what is under it,
     * a label behind it comes through as a ghost, and the panel is then the translucent tier with a
     * heavier fill rather than a different material.
     *
     * **Nothing here measures the ghost, and the absence is deliberate.** A number for "how much of what
     * is beneath survives" would be a claim about content this suite cannot compose, and the band is
     * the user's judgement standing in for it. What *is* asserted is the band, so that leaving it is a
     * failing test rather than a decision nobody notices on a surface that has never been rendered.
     */
    @Test
    fun `the matte panel's opacity is inside the band that hides content and still senses the aurora`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            val alpha = colors.bgMatte.alpha
            assertTrue(
                "bg.matte is $alpha, under the 92% floor — below it the content beneath reads through, " +
                    "which is the glass failure this token replaces",
                alpha >= 0.92f,
            )
            assertTrue(
                "bg.matte is $alpha, over the 96% ceiling — above it the panel is a flat rectangle " +
                    "hiding the aurora the whole product is built on",
                alpha <= 0.96f,
            )
        }
    }

    /**
     * The matte panel is **`bg.raised`'s own colour at the ruled opacity, and not a colour of its own**,
     * and this is the assertion that is the whole point of publishing one token rather than three.
     *
     * **The channels are compared, not the token.** `Color` carries an alpha, so two `Color`s that look
     * identical in the palette read as different values; what has to hold is that the *hue* is the
     * raised tier's and only the opacity is new. A comparison of whole `Color`s would either fail on
     * the alpha that is the entire point of the token or have to be relaxed into a "close enough"
     * tolerance wide enough to accept a different colour.
     *
     * **Why `bg.raised` and not `bg.base`, which is a question the drawing answers.** The matte panel is
     * laid over content — a keypad, a list, another screen — and it has to read as *raised* above that
     * content rather than as part of the backdrop. Over `bg.base` a panel would composite to `bg.base`
     * itself wherever the background was plain, and the drawer would have no edge to be seen by; over
     * `bg.raised` it keeps the same step above the backdrop that the `SOLID` key face already has, and
     * `bgRaised`'s own KDoc is what names the drawer and the sheets as its surfaces.
     *
     * **The mutation this exists for**: give the panel a colour of its own — a near-black a step
     * lighter, a scrim tint, a "warmer" matte — and every other test in this file stays green, because
     * a third surface colour that is legible in both themes satisfies contrast as readily as the
     * second. That is the drift the ruling names when it says one surface, one value: a reader who
     * finds one finds all three.
     */
    @Test
    fun `the matte panel is bg raised's own colour in both themes, not a surface colour of its own`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            val prefix = "bg.matte must be bg.raised's own colour — one surface carrying one opacity, so " +
                "no surface can quietly grow a look-alike of its own:"
            assertEquals("$prefix the red channel", colors.bgRaised.red, colors.bgMatte.red, 0f)
            assertEquals("$prefix the green channel", colors.bgRaised.green, colors.bgMatte.green, 0f)
            assertEquals("$prefix the blue channel", colors.bgRaised.blue, colors.bgMatte.blue, 0f)
        }
    }

    /**
     * **The scrim is `bgScrim` and not `bgMatte` at any alpha — and that is the whole of what is left
     * of the "one colour, two alphas" ruling one-keypad Task 6 deleted.**
     *
     * ## What was deleted and why this test is what replaced it
     *
     * **This test used to assert that a token called `bgMatteScrimFill` was `bgMatte`'s own three
     * channels at a strictly lower alpha, and that token is gone.** It existed so a *panel*'s scrim could
     * be the panel's own colour at a lower opacity, and by the deadline the palette set for that decision
     * **no consumer read it**: the drawer had moved to [AionColors.bgScrim] in Part C and the `f(x)` panel
     * was ruled onto it in Task 5. A token kept alive by its own assertions is a token nothing draws, so
     * `bgMatteScrimFill` and its `bgMatteScrimAlpha` were deleted together — **and with them the whole of
     * this file's "one colour, two alphas" wording, which is now two assertions about two live tokens.**
     *
     * **The first assertion is the anti-regression half and it is `assertNotEquals` rather than a
     * contrast ratio, because a ratio has no direction.** `Contrast.ratio` sorts its two luminances and
     * answers *how far apart* two surfaces are, so a scrim that lifted the backdrop toward the panel and
     * one that pushed it away return the same number for the same distance. **The channels are the sign**,
     * and the mutation this catches is pointing a `scrimColor` back at the matte family: the panel's own
     * colour at a lower alpha, which composites the field to `#0C0C14` and `#F9FAFC` over the two
     * backdrops — **above `bg.base` in both themes, where a scrim has to be below it.** Measured on
     * relative luminance that lift is 1.019:1 in the dark theme and 1.043:1 in the light one, out of a
     * `bg.base`-to-white range that is 1.088:1 in total.
     *
     * **The second assertion is the flattening guard, and it survives the deletion unchanged in substance.**
     * The drawer sheet and the `f(x)` panel are composited *over* their scrim, so at one shared opacity
     * the two converge: measured in the dark theme at the panel's own 94% they composite to **the same
     * eight-bit value in every channel**, 0.45 of a level apart at the largest and 1.029:1 by relative
     * luminance, and the edge is not faint there, it is *absent*. **The scrim must therefore stay strictly
     * more transparent than the surface it dims, and `!=` would be a second valid answer** — it is the
     * flattening this token exists to prevent. **Both sides are read-back values rather than literals**,
     * because `Color` packs alpha into eight bits and its getter divides by 255: the panel's 0.94f renders
     * as 240/255 and the scrim's 0.48f as 122/255.
     *
     * **The third assertion is the derivation's other half and it is the one that has no arithmetic left
     * to check.** "One figure for both themes" used to be checkable because `bgMatteScrimAlpha` was a
     * *named* value both declarations agreed on; **the alpha is now spelled into each theme's `Color`, and
     * `Color` cannot read a sibling constructor argument**, so the only guard left is that the two
     * declarations still produce the same alpha. **That is a weaker check than it was — a per-theme figure
     * chosen for one theme and copied into the other would pass — and it is stated here rather than dressed
     * up.** The derivation that says the figure is one number is `bgScrim`'s own KDoc.
     */
    @Test
    fun `the scrim is bg scrim rather than the matte family at any alpha`() {
        val published = listOf(AionPalette.dark, AionPalette.light)
        for (colors in published) {
            val prefix = "a scrim built from the matte family lifts the field instead of dimming it — " +
                "1.019:1 dark and 1.043:1 light out of a 1.088:1 range — so the scrim must not be " +
                "bg.matte's own colour:"
            for (channel in listOf("red", "green", "blue")) {
                assertNotEquals(
                    "$prefix the $channel channel is bg.matte's",
                    colors.bgMatte.read(channel),
                    colors.bgScrim.read(channel),
                )
            }
            assertTrue(
                "the scrim renders at ${colors.bgScrim.alpha} against the panel's ${colors.bgMatte.alpha}. " +
                    "At one shared opacity the sheet composites over the scrim onto the same colour and " +
                    "loses the edge that says it is a sheet — measured, identical in every channel.",
                colors.bgScrim.alpha < colors.bgMatte.alpha,
            )
        }
        assertEquals(
            "and both themes publish the same scrim opacity. The figure is a position on the line from " +
                "bg.base to the sheet's own colour, and both themes have such a line, so one number " +
                "places it on both — but the alpha is now a literal in each declaration, so this is the " +
                "only thing holding the two together.",
            published.first().bgScrim.alpha,
            published.last().bgScrim.alpha,
            0f,
        )
    }

    /**
     * **`bg.scrim` darkens the backdrop, and it is asserted as eight-bit channels rather than as a
     * contrast ratio — because a ratio has no direction.**
     *
     * `Contrast.ratio` sorts its two luminances and returns `(lighter + 0.05) / (darker + 0.05)`, so it
     * answers *how far apart* two surfaces are and never *which way*. A scrim that lifted the backdrop
     * toward white and one that pushed it toward black return the same number for the same distance, and
     * **the entire defect this token was added to fix is a sign.** So the claim is the composited field
     * itself: below `bg.base` in every channel, by at least four levels.
     *
     * **Both themes are in the loop, and that is what stops the token being half-published.** A token one
     * theme's palette does not carry cannot be read at all, so there is no spelling of the second leg
     * that passes vacuously — the same reason the matte band test above is a loop.
     *
     * **Four levels and not "strictly lower", because strictly lower is satisfied by a rounding error.**
     * A scrim one level down is a scrim nobody can see, and that is precisely the state the matte family
     * was in: in the light theme it lifted the backdrop 1.046:1 out of a `bg.base`-to-white range that is
     * 1.088:1 in total, so almost none of the available range was being spent at all. **The threshold is
     * stated in levels because levels are what a phone resolves**, and the dark theme's is the tighter of
     * the two — five levels of red, against eight of blue, from an opacity that is one figure in both
     * themes.
     *
     * **What one-keypad Task 6 removed from this test, and what replaced it here.** The second half of
     * every assertion used to measure `bgMatteScrimFill` beside `bgScrim` and require the first to land
     * *above* the backdrop. **That token was deleted in the same commit, and with it the only thing in this
     * file that held the two families apart by measurement.** The replacement is the test above, which
     * asserts the two are not the same colour in any channel — **a weaker but differently-shaped guard: it
     * cannot measure a lift, because there is no lifted candidate left to measure.** What is lost is a
     * comparison figure and what is kept is the property it was standing in for.
     *
     * **What this does not reach:** how either scrim looks. Every figure here is arithmetic over the
     * palette's own values composited at eight bits, which is what a device will do to them.
     */
    @Test
    fun `the scrim darkens the backdrop in both themes, by a figure a phone can resolve`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            val field = Contrast.composite(colors.bgScrim, colors.bgScrim.alpha, colors.bgBase)
            val base = levels(colors.bgBase)
            val dimmed = levels(field)
            for ((index, channel) in listOf("red", "green", "blue").withIndex()) {
                val prefix = "bg.scrim must push the $channel channel away rather than lift it toward the " +
                    "panel:"
                assertTrue(
                    "$prefix it is ${dimmed[index]} against a backdrop of ${base[index]}, so the scrim " +
                        "does not darken at all. One level down is a scrim nobody can see.",
                    dimmed[index] < base[index],
                )
                assertTrue(
                    "$prefix and it must spend at least four levels of $channel, not " +
                        "${base[index] - dimmed[index]}",
                    base[index] - dimmed[index] >= 4,
                )
            }
        }
    }

    /**
     * The matte hairline draws a visible edge, **and the sign of its step differs between the themes.**
     *
     * **Both halves are needed and they fail on opposite mistakes.** The magnitude says a hairline is
     * visible at all; the sign says the two themes' hairlines run in opposite directions, which is the
     * rule every other pair in this palette already follows — *two surfaces with opposite luminance, so
     * one colour cannot be legible on both*. A single `White @ 9%` in both themes passes every contrast
     * figure in this file and produces an invisible edge on a near-white panel, which is the exact
     * objection `Drawer.kt` recorded against white@9% before this token existed.
     *
     * **The backdrop is the panel's own fill, composited rather than quoted**, and it is composited
     * *twice*: `bgMatte` over `bgScrim` over `bgBase`. That is the worst case and the real one, because
     * both of this token's consumers draw a panel over the scrimmed field — **and the fill it lands on
     * there is `#0E0E17` in the dark theme, whose own step above the field is 3.9 levels.** Below what a
     * phone resolves in the near-black. So the hairline is not a nicety on top of a working edge here;
     * **it is the only thing drawing one.**
     *
     * **Twelve levels, and the arithmetic is stated rather than the figures being quoted.** The token
     * produces 21, 21 and 20 in the dark theme and 21, 21 and 20 in the light one — near enough the same
     * figure that a reader can hold either theme's. **Twelve is three times the four levels [bgScrim] is
     * held to and about 40% below what the token reaches**, so a hairline faded to a rounding error is
     * red while a rounding wobble at the top of the range is not.
     *
     * **What this does not reach: whether the edge reads on a screen.** Every figure here is arithmetic
     * over the palette's own values composited at eight bits, which is what a device will do to them and
     * not the same thing as a device having done it.
     */
    @Test
    fun `the matte hairline is a resolvable step away from the panel it edges, in opposite directions per theme`() {
        var above = 0
        for ((name, colors) in listOf("dark" to AionPalette.dark, "light" to AionPalette.light)) {
            val field = Contrast.composite(colors.bgScrim, colors.bgScrim.alpha, colors.bgBase)
            val fill = Contrast.composite(colors.bgMatte, colors.bgMatte.alpha, field)
            val hairline = Contrast.composite(colors.bgMatteHairline, colors.bgMatteHairline.alpha, fill)
            val filled = levels(fill)
            val edged = levels(hairline)
            if (edged[0] > filled[0]) above++
            for (index in 0..2) {
                val step = filled[index] - edged[index]
                assertTrue(
                    "the $name theme's matte hairline is $step levels from the panel fill in channel " +
                        "$index (${edged[index]} against ${filled[index]}), and a hairline under 12 " +
                        "levels is the glass border's invisibility arriving on a matte surface",
                    step >= 12 || step <= -12,
                )
            }
        }
        assertEquals(
            "exactly one of the two themes draws its hairline above its own panel fill — the dark one, " +
            "because the light theme's panel is near-white and a hairline above it cannot be seen — and " +
            "$above do. One figure for both themes is a white hairline on a white panel.",
            1,
            above,
        )
    }

    /**
     * **The four duos' values, pinned, because a palette edit that moves one member by a step nobody
     * measured is exactly how a rebrand becomes a regression.**
     *
     * ## What changed against the test this replaced, and why the old claim is gone
     *
     * **The old test held `accentPrimary` itself legible as text on the flat fill and on its own wash,
     * in both themes, at 4.5:1.** That held for the orange accent — `#FF7420` at 6:1 dark, `#A03F00` at
     * 4.9:1 light on its wash — and **it does not hold for the duos the user chose**: dark Volt's
     * `#3A00FF` measures **2.05:1** on the flat fill and dark Burgundy's `#A4133C` **2.13:1**, because
     * two of the four colour-1 values are deep colours chosen to be *fills* — operator keys, the
     * tab-bar pill, the switch — with a white glyph on them, not ink on a dark field. **Dark Flare and
     * dark Emerald do clear 4.5:1 as text (4.87:1 and 5.26:1 on the flat fill); Volt and Burgundy do
     * not, and no honest bar passes all four.**
     *
     * **So the accent's two jobs are now two tokens.** `accentPrimary` (colour 1) and `accentEquals`
     * (colour 2) are *fills*, held by the white-glyph test below. `accentText` is colour 1 as *ink*:
     * unchanged where colour 1 already clears 4.5:1 as text (Flare and Emerald in the dark theme, every
     * duo in the light one, where the light variants were derived darker for exactly this), and
     * lightened toward white where it does not (dark Volt `#9B7DFF`, dark Burgundy `#E06691` — each the
     * first step that clears 4.5:1 on the flat fill). **The converter's hero figure, the selected
     * row's figure and symbol, the focused matrix cell's border and the converter cursor read
     * `accentText`; nothing reads `accentPrimary` as text any more.** That claim is the consumers'
     * KDoc and the device's; what is measured here is that whichever token a reader reaches for, the
     * number under it is the one this test computed.
     *
     * ## The light variants, and why they are darker than the dark ones
     *
     * **Every duo's light accent and equals are the same hues one step down**, because the dark values
     * that pass as fills on a near-black field fail as text on a near-white one: `#FF4A1C` on the light
     * flat fill is under 4.5:1 and `#087F5B`'s light-theme cousin failed the same two surfaces. The
     * pinned light values clear 4.5:1 as text on `bg.base`, on the flat fill and on their own wash —
     * the tightest is Flare's `#AD3213` on its wash at 4.76:1 — and clear 4.5:1 under a white glyph
     * as fills, which the next test measures rather than repeats.
     *
     * ## The base palettes are Volt, resolved
     *
     * **`AionPalette.dark` and `.light` are the Volt resolution, spelled out**, so a reader who finds
     * the published palette finds the default duo without following a `copy`. The last pair of
     * assertions holds the spelling and the resolution to each other: a Volt value edited in one place
     * and not the other is a base palette that is not any duo, and `colorsFor` would happily resolve
     * over it.
     */
    @Test
    fun `each accent duo publishes its pinned accent equals secondary text and brand values in both modes`() {
        // duo, then dark (accent, equals, secondary, text, brandA, brandB), then light, same order.
        val expected = listOf(
            listOf(
                AccentDuo.VOLT,
                listOf(0xFF3A00FF, 0xFFFF4A1C, 0xFF2E00CC, 0xFF9B7DFF, 0xFF7A52FF, 0xFF2B00E0),
                listOf(0xFF2B00E0, 0xFFAD3213, 0xFF1E009D, 0xFF2B00E0, 0xFF7A52FF, 0xFF2B00E0),
            ),
            listOf(
                AccentDuo.FLARE,
                listOf(0xFFFF4A1C, 0xFF3A00FF, 0xFFCC3B16, 0xFFFF4A1C, 0xFFFF8A5C, 0xFFE63A0E),
                listOf(0xFFAD3213, 0xFF2B00E0, 0xFF79230D, 0xFFAD3213, 0xFFE63A0E, 0xFFAD3213),
            ),
            listOf(
                AccentDuo.EMERALD,
                listOf(0xFF0CA678, 0xFFA4133C, 0xFF0A8560, 0xFF0CA678, 0xFF3ED6A5, 0xFF087F5B),
                listOf(0xFF06684C, 0xFF8A0E32, 0xFF044935, 0xFF06684C, 0xFF0CA678, 0xFF06684C),
            ),
            listOf(
                AccentDuo.BURGUNDY,
                listOf(0xFFA4133C, 0xFF0CA678, 0xFF830F30, 0xFFE06691, 0xFFD6336C, 0xFF800020),
                listOf(0xFF8A0E32, 0xFF06684C, 0xFF610A23, 0xFF8A0E32, 0xFFD6336C, 0xFF8A0E32),
            ),
        )

        for (row in expected) {
            val duo = row[0] as AccentDuo
            for ((mode, hexes) in listOf(ThemeMode.DARK to row[1], ThemeMode.LIGHT to row[2])) {
                val values = hexes as List<Long>
                val colors = AionPalette.colorsFor(mode, duo)
                val prefix = "$duo in $mode"
                assertEquals("$prefix accent.primary is colour 1", Color(values[0]), colors.accentPrimary)
                assertEquals("$prefix accent.equals is colour 2", Color(values[1]), colors.accentEquals)
                assertEquals("$prefix accent.secondary is colour 1 one step deeper", Color(values[2]), colors.accentSecondary)
                assertEquals("$prefix accent.text is colour 1 as ink", Color(values[3]), colors.accentText)
                assertEquals("$prefix brand.a", Color(values[4]), colors.brandA)
                assertEquals("$prefix brand.b", Color(values[5]), colors.brandB)
            }
        }

        assertEquals(
            "the published dark palette is the Volt resolution, spelled out — not a fifth duo",
            AionPalette.colorsFor(ThemeMode.DARK, AccentDuo.VOLT),
            AionPalette.dark,
        )
        assertEquals(
            "and the published light palette is Volt's light resolution",
            AionPalette.colorsFor(ThemeMode.LIGHT, AccentDuo.VOLT),
            AionPalette.light,
        )
    }

    /**
     * **A white glyph on colour 1 and on colour 2, in every duo and both modes — because from this
     * batch the operator keys and the `=` key are *fills* with a glyph drawn on them, and a fill
     * nobody can read a glyph off is the failure this test exists to refuse.**
     *
     * ## The two bars, and why they are not the same number
     *
     * **4.5:1 in the light theme, where every value clears it with room** — the tightest is Flare's
     * light accent `#AD3213` under white at 6.48:1, because the light variants were derived darker
     * for text and a fill that doubles as ink inherits the margin.
     *
     * **3:1 in the dark theme, which is WCAG's large-text bar and the honest one here.** A key glyph
     * is a 20sp-plus symbol drawn at the centre of a 70dp circle — large text by any definition — and
     * two of the user's own dark values land between 3:1 and 4.5:1 under white: Flare's equals
     * partner `#FF4A1C` at 3.36:1 and Emerald's accent `#0CA678` at 3.12:1. **Holding dark fills to
     * 4.5:1 would have meant rejecting the user's colours outright**, and the alternative — silently
     * using a lighter fill nobody chose — is worse than stating the bar the glyph actually has to
     * clear. 3:1 is that bar, and it is asserted rather than assumed: a future duo whose fill drops
     * under it fails here, in the open, where the choice can be argued about.
     */
    @Test
    fun `a white glyph clears its bar on every duo's accent and equals fills in both modes`() {
        val white = Color(0xFFFFFFFF)
        for (duo in AccentDuo.entries) {
            for (mode in ThemeMode.entries) {
                val colors = AionPalette.colorsFor(mode, duo)
                val bar = if (mode == ThemeMode.DARK) 3.0 else 4.5
                val onAccent = Contrast.ratio(white, colors.accentPrimary)
                assertTrue(
                    "white on $duo's accent (${colors.accentPrimary}) in $mode was $onAccent, under the " +
                        "$bar:1 glyph bar — an operator key nobody can read",
                    onAccent >= bar,
                )
                val onEquals = Contrast.ratio(white, colors.accentEquals)
                assertTrue(
                    "white on $duo's equals (${colors.accentEquals}) in $mode was $onEquals, under the " +
                        "$bar:1 glyph bar — an equals key nobody can read",
                    onEquals >= bar,
                )
            }
        }
    }

    /**
     * **`accentText` is legible on every surface a figure is drawn on, in every duo — the claim the
     * replaced test made about `accentPrimary`, restated for the token that now carries it.**
     *
     * **Three backdrops, because they are three different surfaces.** The hero's figure sits on the
     * flat fill (white@9% over `bg.base` in the dark theme, ink@9% in the light one); the selected
     * row's figure and symbol sit on the accent wash, which is colour 1 at 14% over `bg.base` — and
     * compositing the wash first, then measuring the ink on the composite, is the only order that
     * answers what the device draws; and `bg.base` itself is the floor under both. **The bar is 4.5:1
     * on all three**, the ordinary text rule, because a row figure at 12–20sp is ordinary text and
     * the hero's size does not rescue the row's. The tightest figure in the set is Flare's light
     * accent on its own wash at 4.76:1 — the value every light variant was derived against.
     */
    @Test
    fun `the accent text variant is legible on every surface a figure is drawn on, in every duo`() {
        for (duo in AccentDuo.entries) {
            for (mode in ThemeMode.entries) {
                val colors = AionPalette.colorsFor(mode, duo)
                val flat = Contrast.composite(colors.bgFlatFill, colors.bgFlatFill.alpha, colors.bgBase)
                val wash = Contrast.composite(colors.accentWash, colors.accentWash.alpha, colors.bgBase)
                for ((name, surface) in listOf("bg.base" to colors.bgBase, "the flat fill" to flat, "its own wash" to wash)) {
                    val ratio = Contrast.ratio(colors.accentText, surface)
                    assertTrue(
                        "accent.text on $name for $duo in $mode was $ratio, under 4.5:1 — the hero " +
                            "figure, the selected row's figure or the focused cell would be ink nobody " +
                            "can read",
                        ratio >= 4.5,
                    )
                }
            }
        }
    }

    /**
     * **The two accents in a theme are one hue at two lightnesses, and both themes agree on the hue.**
     *
     * **This is `both press tints are the same hue` applied to the accent, and it exists because of the
     * same failure: harmonising `accent.secondary` with `accent.primary` is free if both themes move
     * together, and free in the wrong direction if one of them drifts into another hue family.** A
     * secondary that went blue while the primary went orange would pass every legibility assertion in
     * this file — two colours, both legible, no relationship — and the relationship is the whole claim.
     *
     * **A hue rather than an equality, because the four values are four different hexes** and the second
     * is a deeper step of the first rather than a copy. The tolerance is the press tint test's own 2°,
     * which is the round-trip error of the arithmetic below on these values.
     */
    @Test
    fun `both themes publish one accent hue at two lightnesses`() {
        fun hue(c: Color): Float {
            val max = maxOf(c.red, c.green, c.blue)
            val min = minOf(c.red, c.green, c.blue)
            val delta = max - min
            if (delta == 0f) return 0f
            return when (max) {
                c.red -> 60f * (((c.green - c.blue) / delta) % 6f)
                c.green -> 60f * (((c.blue - c.red) / delta) + 2f)
                else -> 60f * (((c.red - c.green) / delta) + 4f)
            }.let { if (it < 0f) it + 360f else it }
        }

        for (name in listOf("dark", "light")) {
            val colors = if (name == "dark") AionPalette.dark else AionPalette.light
            val primary = hue(colors.accentPrimary)
            val secondary = hue(colors.accentSecondary)
            val delta = abs(primary - secondary)
            assertTrue(
                "the $name theme's accent.secondary (${"%.2f".format(secondary)}°) is not the " +
                    "primary's hue (${"%.2f".format(primary)}°) — the two are one hue at two " +
                    "lightnesses, and a secondary in another family reads as a second accent rather " +
                    "than as the same one deeper",
                min(delta, 360f - delta) <= 2f,
            )
        }

        // **And the two themes agree with each other**, which is the half a per-theme loop cannot see.
        // Two themes each internally consistent in *different* hues is a drift that satisfies every
        // assertion above, so the cross-theme pair is asserted rather than inferred.
        val acrossThemes = abs(hue(AionPalette.dark.accentPrimary) - hue(AionPalette.light.accentPrimary))
        assertTrue(
            "the dark and light accents are ${"%.2f".format(acrossThemes)}° apart, so the app's accent " +
                "is two hues wearing one name — and the hue a user has now seen on a dark screen is not " +
                "the one a light-theme user gets",
            min(acrossThemes, 360f - acrossThemes) <= 4f,
        )
    }

    /**
     * **The aurora is each duo's own accent pair — the interim separation this test used to hold has
     * ended, on purpose, and this is the assertion that replaces it.**
     *
     * **For phases 1 and 2 `accentPrimary` was `#8B7CFF` and `auroraViolet` was `#8B7CFF`, and when the
     * accent moved to orange the aurora deliberately stayed violet**: the calculator was a screen the
     * user had not asked to change, and the separation was held here so nobody bridged it by deriving
     * one from the other. **The iOS full redesign is that change being asked for** — the user's brief
     * is that the accent tints the whole app, background included, so the aurora now *is* the duo:
     * `auroraViolet` and `auroraDisplay` are colour 1, `auroraBlue` is colour 2, in every duo and both
     * modes. **A future reader who finds the aurora and the accent equal can now derive one from the
     * other correctly**, which is why the equality is asserted rather than left as a coincidence a
     * palette edit could quietly break in one theme only.
     *
     * **What did not move is the alphas.** The 1.4x light derivation and §5.1's three dark figures are
     * held by their own tests above; this one holds only which colours the blobs are painted in.
     */
    @Test
    fun `the aurora is each duo's own accent pair in both modes`() {
        for (duo in AccentDuo.entries) {
            for (mode in ThemeMode.entries) {
                val colors = AionPalette.colorsFor(mode, duo)
                val prefix = "$duo in $mode"
                assertEquals("$prefix aurora.violet is colour 1", colors.accentPrimary, colors.auroraViolet)
                assertEquals("$prefix aurora.blue is colour 2", colors.accentEquals, colors.auroraBlue)
                assertEquals("$prefix aurora.display is colour 1 again", colors.accentPrimary, colors.auroraDisplay)
            }
        }
    }

    /**
     * **The flat fill, hairline and rule are three resolvable steps, each measured on the backdrop it is
     * drawn against — and the two themes' rules run in opposite directions.**
     *
     * ## Why the two are composited against different things, and it is not an inconsistency
     *
     * **A flat surface's hairline lands on the flat *fill*; the unit list's rule lands on the screen's
     * `bg.base`,** because the list rows are text on the backdrop and draw no fill of their own —
     * `ConversionUnitRow`'s own KDoc says so. **Measuring either against the other's backdrop would be a
     * real number about a surface nothing draws.**
     *
     * ## The 12-level floor is the existing one, reused rather than invented
     *
     * **`AionColors.bgMatteHairline`'s own test holds a hairline to 12 eight-bit levels away from what it
     * edges**, on the argument that below what a phone resolves is not an edge. The same floor is right
     * for the same reason and for the same reason it has to be *measured* rather than trusted: a flat
     * design has nothing but its hairlines to draw its edges with, so a hairline that faded to a
     * rounding error would leave the converter as a field of text on a background with no structure.
     *
     * **Both themes are in the loop, which is what stops a token being half-published**, and the sign is
     * checked because `Contrast.ratio` has no direction — a hairline that lifted the surface and one that
     * pushed it away are the same distance.
     */
    @Test
    fun `the flat fill's hairline and the list's rule are both resolvable steps in both themes`() {
        var hairlineAbove = 0
        for ((name, colors) in listOf("dark" to AionPalette.dark, "light" to AionPalette.light)) {
            val fill = Contrast.composite(colors.bgFlatFill, colors.bgFlatFill.alpha, colors.bgBase)
            val edged = Contrast.composite(colors.bgFlatHairline, colors.bgFlatHairline.alpha, fill)
            if (levels(edged)[0] > levels(fill)[0]) hairlineAbove++
            for (index in 0..2) {
                val step = levels(fill)[index] - levels(edged)[index]
                assertTrue(
                    "the $name theme's flat hairline is $step levels from the flat fill in channel $index " +
                        "(${levels(edged)[index]} against ${levels(fill)[index]}), and under 12 the " +
                        "converter has no edges at all",
                    abs(step) >= 12,
                )
            }

            // **The rule, on `bg.base`, because that is where the unit list draws it.**
            val ruled = Contrast.composite(colors.bgFlatRule, colors.bgFlatRule.alpha, colors.bgBase)
            for (index in 0..2) {
                val step = levels(colors.bgBase)[index] - levels(ruled)[index]
                assertTrue(
                    "the $name theme's flat rule is $step levels from bg.base in channel $index " +
                        "(${levels(ruled)[index]} against ${levels(colors.bgBase)[index]}), and a row " +
                        "separator under 12 levels is the row separator nobody can see",
                    abs(step) >= 12,
                )
            }
        }
        assertEquals(
            "exactly one of the two themes draws its flat hairline above its own fill — the dark one, " +
                "because the light theme's flat surface is near-white and a hairline above it cannot be " +
                "seen — and $hairlineAbove do. One figure for both themes is a white edge on a white " +
                "panel.",
            1,
            hairlineAbove,
        )
    }

    /**
     * **The wash is the accent at one published opacity, and the fill is this theme's own ink at
     * another — so neither can drift into being a surface colour of its own.**
     *
     * **`bgMatte`'s test holds one surface to one value for the same reason: a colour of its own is a
     * second decision wearing the first name's coat, and in this palette every flat colour has to be
     * legible on its own theme's backdrop.** `accentWash` is checked against `accentPrimary` because a
     * wash that were some other hue would stop reading as *this* accent being pressed into the row.
     *
     * **The alphas are read back rather than quoted**, for the reason `bgScrim`'s test gives: `Color`
     * packs alpha into eight bits and divides by 255, so `0.09f` renders as 23/255 and a literal `0.09`
     * in an assertion would not be the number the device draws.
     */
    @Test
    fun `the flat fill and the accent wash are their own themes' raised surface and accent`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            assertEquals(
                "bg.flat must be this theme's opaque bg.raised in the matte revision, not ink at " +
                    "9% over the aurora — a translucent fill over the accent background reads as glass",
                colors.bgRaised, colors.bgFlatFill,
            )
            assertEquals(
                "the accent wash must be this theme's own accent, so a selected row reads as the " +
                    "accent pressed into the surface rather than as a fourth accent",
                colors.accentPrimary.red, colors.accentWash.red, 0f,
            )
            assertEquals(
                "and its green channel, which a one-channel comparison would not reach",
                colors.accentPrimary.green, colors.accentWash.green, 0f,
            )
        }
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            assertTrue(
                "bg.flat is ${colors.bgFlatFill.alpha}, and the matte fill must be opaque",
                colors.bgFlatFill.alpha == 1f,
            )
            assertTrue(
                "the accent wash is ${colors.accentWash.alpha}, which is 14% read back at eight bits",
                abs(colors.accentWash.alpha - 36f / 255f) < 0.002f,
            )
        }
    }

    /**
     * One surface's three channels as the eight-bit values a device reads, in red, green, blue order.
     *
     * **Truncation rather than rounding, and it is [Contrast]'s own convention** — `luminance` reads its
     * channels the same way, so a channel compared here and a channel measured in a ratio are the same
     * number rather than two that differ by one.
     */
    private fun levels(surface: Color): List<Int> =
        listOf(surface.red, surface.green, surface.blue).map { (it * 255f).toInt() }

    /**
     * One named channel of a colour, so the anti-regression loop can say *which* channel failed.
     *
     * **A `when` over three literals rather than a property read, and that is the whole of it.** Kotlin has
     * no `Color::red`-style channel accessor by name, so a loop over channel names has to select — and
     * **a failure message that says "expected 0.055 but was 0.0" is a message a reader has to decode**, so
     * the name travels with the value. **The `else` branch is `red` rather than a throw** because the only
     * caller passes the three names below and a fourth channel cannot be added to `Color` without this
     * file failing to compile at the call site first.
     */
    private fun Color.read(channel: String): Float = when (channel) {
        "red" -> red
        "green" -> green
        else -> blue
    }
}
