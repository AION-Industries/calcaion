package com.aion.calculator.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.AION_EXPRESSION_TOUCH_TARGET
import com.aion.calculator.designsystem.components.AION_ICON_BUTTON_SIZE
import com.aion.calculator.designsystem.components.themeGlyphFor
import com.aion.calculator.designsystem.components.themeToggleLabelFor
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.token.AionSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The toolbar controls' shared floor, and everything `ThemeToggle` decides on its own.
 *
 * **`ModeSelector`'s own tests went with the component in one-keypad Task 3, and the two 48dp
 * assertions that named it went with them** — which left this class owning the floor for the two
 * controls that exist rather than half of it. The floor itself is unchanged: `AION_ICON_BUTTON_SIZE` was
 * 48dp when the selector shared the number and it is 48dp now, so nothing about a reachable control
 * lost its minimum. **What is gone is the claim that a third control was at it**, and the file says so
 * rather than quietly narrowing the wording.
 */
class ControlsTest {

    /**
     * §4.10's "minimum touch target 48dp", asserted against the literal rather than against a
     * constant of this file, because a token compared with itself is a restatement rather than a
     * pin.
     *
     * **The figure the external UI/UX guidance most often quotes is 44, and it is the iOS one**, in
     * points. This module has no iOS target, so 44dp here would sit below the project's own floor —
     * and it would sit below it silently, because nothing in a `Dp` remembers where it came from.
     *
     * **This is one assertion rather than the three it was, and the loss is named rather than hidden.**
     * Two of them compared the selector's height with this number and with each other; the selector is
     * deleted, so what is left is the button's own floor. **A second assertion written to fill the gap
     * would have been the tautology this project refuses** — a token compared with itself is true for
     * every value including zero — so the test says one thing and the cross-token agreement that used
     * to live here now lives in the expression-line test below, which still has two numbers to
     * compare.
     */
    @Test
    fun `the icon controls clear the 48dp touch target`() {
        assertTrue(
            "the icon button is ${AION_ICON_BUTTON_SIZE.value}dp, below §4.10's 48dp",
            AION_ICON_BUTTON_SIZE >= 48.dp,
        )
    }

    /**
     * **§4.10's 48dp floor applied to the two controls it says nothing about, because they are the
     * ones a thumb lands on.** The toolbar's icons are chrome; a calculator key is the whole product,
     * and this module measures its own touch targets for the icon controls above without ever having
     * asked about the keys.
     *
     * **The height is a token and the width is arithmetic, and they are two different questions.**
     * [AionSpacing.keyHeight] is 54dp and §5.4 calls it a *floor*, so a key is never shorter than
     * it — measured against 48dp with room to spare. The width has no token: `KeyBlock`'s row takes
     * the panel's width, `screenH` comes off both edges and `keyGap` off each of the three
     * inter-column gaps, and the four columns divide what is left. At the narrowest viewport Android
     * phones ship, 320dp, that is `(320 - 2*18 - 3*8) / 4 = 65dp` — and `0` spans two columns,
     * so the *narrowest* key on that screen is a one-column one, not the wide `0`.
     *
     * **The viewport figure is the load-bearing part of the assertion, and 320dp is where Android's
     * own floor is.** `smallestScreenWidthDp` has never gone below 320 on a shipping phone, and a
     * device narrower than `48*4 + 2*screenH + 3*keyGap = 230dp` is the only one on which a key would
     * fall under the minimum — so the pair of them is the whole margin, and the margin is asserted
     * rather than the 70.5dp it happens to come out as. `Dp` has no arithmetic here that the tokens
     * do not already carry.
     *
     * The break this catches: [AionSpacing.keyHeight] lowered, or `screenH` or `keyGap` raised, taking
     * a key under 48dp on a small phone. All three are decisions somebody would make for the picture,
     * and none of them would look wrong on the 411dp screen it was made on. **A fifth column is the
     * fourth break and this test is not the one that catches it** — [COLUMNS] is a literal here, so a
     * row that stopped summing to four would leave this green; `LayoutSampleTest`'s `rowWeight`
     * assertions are what hold the four, and this arithmetic inherits that rather than re-proving it.
     */
    @Test
    fun `a keypad key clears the 48dp touch target in both axes at the narrowest phone viewport`() {
        assertTrue(
            "a key's height floor is ${AionSpacing.keyHeight.value}dp, below §4.10's 48dp",
            AionSpacing.keyHeight >= 48.dp,
        )
        // `COLUMNS - 1` gaps between `COLUMNS` cells, and the columns divide what is left equally, so
        // the one-column key is the narrow one: `0`'s two columns make it wider, not narrower.
        val oneColumnKey =
            (NARROWEST_PHONE_WIDTH_DP.dp - AionSpacing.screenH * 2 - AionSpacing.keyGap * (COLUMNS - 1)) /
                COLUMNS
        assertTrue(
            "a one-column key is ${oneColumnKey.value}dp wide at ${NARROWEST_PHONE_WIDTH_DP}dp, " +
                "below §4.10's 48dp",
            oneColumnKey >= 48.dp,
        )
        // And the margin, stated as the arithmetic that produces it: below 230dp of viewport a key
        // is under the floor, and no phone Android ships is that narrow.
        assertEquals(
            "the viewport width at which a one-column key reaches 48dp exactly",
            230.dp,
            48.dp * COLUMNS + AionSpacing.screenH * 2 + AionSpacing.keyGap * (COLUMNS - 1),
        )
        assertTrue(
            "${NARROWEST_PHONE_WIDTH_DP}dp is not wider than the 230dp a key needs for 48dp",
            NARROWEST_PHONE_WIDTH_DP.dp > 230.dp,
        )
    }

    /**
     * **§4.10's 48dp floor, now covering the third control that had none.**
     *
     * **The expression line was the only control on the screen below the floor, and it is the one a
     * thumb lands on to reach the keypad.** A `Modifier.clickable` applies no minimum interactive size
     * — that is Material 3's `Button` doing it for its own buttons, not the modifier — so the
     * clickable `Text` was exactly one 20sp line tall, about 24dp. The icon controls were already at
     * 48dp and the keys are 54dp, so the control that opens the editor was the shortest thing on the
     * screen.
     *
     * **Both are asserted to be the same number, and that is the part that is not a restatement.**
     * `CalculatorDisplay` computes its own height floor from the expression line while a caller
     * composes an arbitrary widget into `expressionSlot` — `:app` puts an inline `BasicTextField`
     * there, and that file cannot read this module's `internal` constant, so the editor carries its
     * own copy of the number. **A floor and a touch target that disagreed would make the panel jump
     * the moment the user tapped the line**, which is a touch-target fix that costs a layout
     * regression. Asserting the two together is what stops that; asserting one of them alone would
     * not. **It was three numbers before the segmented control's deletion and it is two now**, and the
     * comparison survives only because the third was the *same* `Dp` rather than a restatement of it.
     *
     * **What this cannot reach is the height itself**, and the reason is the module's tooling rather
     * than a gap in the assertion: the `heightIn` is inside a `@Composable`, and `:core:designsystem`
     * has no `ui-test` and no Robolectric. What is pinned is the number the modifier is given.
     */
    @Test
    fun `the expression line clears the 48dp touch target and is the same number as the icon button`() {
        assertTrue(
            "the expression line is ${AION_EXPRESSION_TOUCH_TARGET.value}dp tall, below §4.10's 48dp",
            AION_EXPRESSION_TOUCH_TARGET >= 48.dp,
        )
        assertEquals(
            "the expression line and the icon button disagree, so the panel's height floor and its " +
                "touch target are two numbers",
            AION_ICON_BUTTON_SIZE,
            AION_EXPRESSION_TOUCH_TARGET,
        )
    }

    /**
     * Ruling 8's actual subject, and the answer is that the premise is false.
     *
     * The plan's claim was that the two theme glyphs "have different intrinsic dimensions", so that
     * centring them in a fixed 48dp box keeps the layout still but not the optical weight. **They do
     * not: `LightMode` and `DarkMode` are both 24×24 viewports with a 24×24 default size.** That is
     * read out of the compiled `material-icons-extended` vectors rather than assumed, and the two
     * readings are from the same production objects the toggle composes — so if a future icons bump
     * replaced either glyph with one drawn at another size, this fails and the "provably
     * bounds-neutral" claim in `ThemeToggle`'s KDoc stops being true.
     *
     * The `assertNotEquals` is on the *names*, deliberately: the two glyphs are different artwork,
     * which is the residual caveat, and pinning that they are the pair `ThemeToggle` picked is what
     * makes the equality above a statement about those two and not about any two icons.
     *
     * **What this does not measure is the optical weight**, and the reason is not laziness. A
     * `PathNode` carries an arc's endpoint and its two sweep flags but not its radii — the radii live
     * in the argument list the path was parsed from and are not kept — so a bounding box computed
     * from a node list would understate a crescent built from radius-9 arcs and would report a
     * number this module had no way to trust. The caveat stays in the KDoc as a caveat.
     */
    @Test
    fun `the two theme glyphs have the same intrinsic size, so the swap cannot move the layout`() {
        val light: ImageVector = Icons.Filled.LightMode
        val dark: ImageVector = Icons.Filled.DarkMode

        assertEquals("LightMode's default width", 24.dp, light.defaultWidth)
        assertEquals("LightMode's default height", 24.dp, light.defaultHeight)
        assertEquals("DarkMode's default width", 24.dp, dark.defaultWidth)
        assertEquals("DarkMode's default height", 24.dp, dark.defaultHeight)
        // The viewport is in user units and the default size in dp, so the two are compared through
        // the size's own float — a 24 user-unit viewport with a 24dp default is a 1:1 glyph, which
        // is what makes the centred 24dp the whole of the artwork rather than a crop.
        assertEquals("LightMode's viewport width", 24f, light.viewportWidth, 0.01f)
        assertEquals("LightMode's viewport height", 24f, light.viewportHeight, 0.01f)
        assertEquals("DarkMode's viewport width", 24f, dark.viewportWidth, 0.01f)
        assertEquals("DarkMode's viewport height", 24f, dark.viewportHeight, 0.01f)

        // The equality ruling 8 rests on, read from the two objects rather than restated.
        assertEquals(
            "the two glyphs no longer draw at the same size, so the icon swap can move the layout",
            light.defaultWidth,
            dark.defaultWidth,
        )
        assertEquals(light.defaultHeight, dark.defaultHeight)

        assertEquals(light.viewportWidth, light.defaultWidth.value, 0.01f)
        assertEquals(light.viewportHeight, light.defaultHeight.value, 0.01f)
        assertEquals(dark.viewportWidth, dark.defaultWidth.value, 0.01f)
        assertEquals(dark.viewportHeight, dark.defaultHeight.value, 0.01f)

        assertNotEquals("the toggle is no longer swapping two different glyphs", light, dark)
    }

    /**
     * The direction the toggle is wired in, over both modes and checked against the picture rather
     * than against the string — so this fails if either of the two branches is transposed on its
     * own, which is the one mistake here that would ship invisibly.
     *
     * **A toggle wired the wrong way round has no symptom a screenshot would show.** It still looks
     * like a theme toggle, it still flips the theme when pressed, and nothing on screen says which
     * theme it is offering. It is a screen reader user who finds out, from a name that describes the
     * theme they are already in, or from a moon on a dark screen.
     *
     * **The cross-check is the design and the two literal assertions are only the start of it.** The
     * map says which picture stands for which destination, written out rather than derived, so the
     * loop below asks the question the wiring is actually for: *do the word in the name and the
     * shape in the picture name the same theme?* Transposing both branches at once would pass — the
     * control would still be self-consistent, just backwards — and the four `Icons.Filled`
     * assertions above are what catch that. Transposing one of them fails here and nowhere else.
     *
     * Over the whole enum rather than over the two values written above, so a third mode brings its
     * cells into this loop for free.
     */
    @Test
    fun `the toggle names and shows the theme it would switch to`() {
        assertEquals(Icons.Filled.LightMode, themeGlyphFor(ThemeMode.DARK))
        assertEquals(Icons.Filled.DarkMode, themeGlyphFor(ThemeMode.LIGHT))
        assertEquals("Switch to light theme", themeToggleLabelFor(ThemeMode.DARK))
        assertEquals("Switch to dark theme", themeToggleLabelFor(ThemeMode.LIGHT))

        val glyphForDestination = mapOf(
            "light" to Icons.Filled.LightMode,
            "dark" to Icons.Filled.DarkMode,
        )
        for (mode in ThemeMode.entries) {
            val destination = if (mode == ThemeMode.DARK) "light" else "dark"
            val label = themeToggleLabelFor(mode)
            assertTrue(
                "on $mode the name was '$label' and did not offer the $destination theme",
                label.contains(destination),
            )
            assertEquals(
                "on $mode the name offers $destination and the glyph stands for the other theme",
                glyphForDestination.getValue(destination),
                themeGlyphFor(mode),
            )
        }
    }

    private companion object {
        /** Four columns, which is §4.8's keypad and the block's own width in every state. */
        const val COLUMNS = 4

        /**
         * The narrowest viewport in dp that Android ships a phone at.
         *
         * **A viewport figure and not a `Dp`, because it is a fact about devices rather than a token
         * this module chose.** `smallestScreenWidthDp` has never gone below 320 on a phone, so this is
         * the narrowest screen the arithmetic above is asked to survive — and the assertion that uses
         * it is about the *margin* between that width and the 252dp a 48dp key needs, so a phone
         * narrower than this would not be a surprise to fail, it would be a new device class.
         */
        const val NARROWEST_PHONE_WIDTH_DP = 320
    }
}
