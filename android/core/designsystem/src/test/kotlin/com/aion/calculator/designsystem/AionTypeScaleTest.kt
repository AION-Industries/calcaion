package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.token.AionTypeScale
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A pin, not a red-green test.
 *
 * Task 11 wrote the numbers this asserts, from design spec §6.2. Nothing here is discovered; the
 * value of the test is that it fails if a ladder step or a `tabular` flag is later edited without
 * the design moving with it.
 *
 * **The flag test was rewritten twice and both rewrites inverted its assertion, which is worth saying
 * because that is what a decision-driven test does.** It first read "exactly the result line takes the
 * display face", over five `false` flags — the state that put the whole app in Inter because a
 * `FontFamily` is matched by weight and never by glyph. It then read "every style asks for the display
 * face", over six `true` ones, once per-run `SpanStyle.fontFamily` made the rest of the app able to
 * follow. **It now reads "every style's text goes through `displayText`"**, because there is one family
 * and nothing to ask for — and the flag was renamed rather than deleted, because the rule it now carries
 * ("every `Text` in this app goes through one function", held by `TextFaceWiringTest` in `:app`) is worth
 * more than the one it used to. See `AionDisplayFallback.kt` for the whole of it.
 */
class AionTypeScaleTest {

    /**
     * `tnum` is required on the two styles that show a number that changes under the user, and this
     * is narrower than the binding authority asks for.
     *
     * Phase-1 spec §4.4 still says, in the present tense, that "every numeric token in the design
     * system must set `tnum`", and nothing amended it. The design spec's own header makes the
     * phase-1 spec the authority and that document the defect, so narrowing the rule to `result` and
     * `expression` is a live deviation from §4.4 rather than a supersession of it — recorded as row
     * D5 in the design spec's §2 ledger. Read D5 before changing what this asserts.
     */
    @Test
    fun `the two styles that show a changing number ask for tabular figures`() {
        assertTrue("result must be tabular", AionTypeScale.result.tabular)
        assertTrue("expression must be tabular", AionTypeScale.expression.tabular)
    }

    /**
     * The negative half of the deviation recorded as D5, and the half with a visible cost if it is
     * got wrong. A key label is fixed and may be narrow, and forcing tabular figures onto one wastes
     * exactly the horizontal room the keypad is short of — so a later sweep that does what §4.4 says
     * has to fail here rather than pass unnoticed.
     */
    @Test
    fun `the fixed-label styles deliberately do not ask for tabular figures`() {
        assertTrue("keyLabel is fixed and may be narrow", !AionTypeScale.keyLabel.tabular)
        assertTrue("keyLabelFn is fixed and may be narrow", !AionTypeScale.keyLabelFn.tabular)
        assertTrue("caption has no figures to align", !AionTypeScale.caption.tabular)
        assertTrue("drawerItem is fixed and may be narrow", !AionTypeScale.drawerItem.tabular)
        assertTrue("pageTitle is fixed and may be narrow", !AionTypeScale.pageTitle.tabular)
    }

    /**
     * The page title is its own step: **larger than a key label, because a screen's name is read
     * once and from across the room, while a key label is read under a thumb.** It must not be
     * `keyLabel` enlarged at the call site, so the size lives here beside the others.
     */
    @Test
    fun `the page title stands above the key label`() {
        assertEquals(28f, AionTypeScale.pageTitle.sizeSp, 0.0001f)
        assertTrue(
            "and it is strictly larger than the key label it replaced",
            AionTypeScale.pageTitle.sizeSp > AionTypeScale.keyLabel.sizeSp,
        )
    }

    @Test
    fun `the result shrink ladder is exactly the five specified steps`() {
        assertEquals(
            listOf(56f, 48f, 40f, 34f, 28f),
            AionTypeScale.resultSteps.map { it.sizeSp },
        )
    }

    @Test
    fun `the ladder is strictly decreasing so a wider result always picks a later step`() {
        val sizes = AionTypeScale.resultSteps.map { it.sizeSp }
        assertEquals(sizes.sortedDescending(), sizes)
    }

    /**
     * Every style's text goes through `displayText`, and the flag is the only place that is written.
     *
     * **This inverts the assertion it replaces, and the reason is the ruling rather than a refactor.** It
     * used to read "every style asks for the display face", over six `true` flags, because a
     * `FontFamily` is matched by weight and never by glyph — so the whole-string answer to "Space-Gome
     * everywhere" was "put the line the user types in Inter" and only the digits kept the display face.
     * The mechanism that replaced it was per run: every `Text` was handed an `AnnotatedString` whose runs
     * carried their own `fontFamily`, so `π` was Inter beside a Space-Gome `2+3` on one line.
     *
     * **There is one family now, so there is nothing left to ask for — and the flag was renamed rather
     * than deleted, because the rule it now carries is worth more than the one it used to.** The rule is
     * "every `Text` in this app is handed a string from `displayText`", `TextFaceWiringTest` in `:app`
     * holds it across all seventeen `Text(` call sites, **and deleting this flag would mean deleting the
     * only in-module statement that a style opts in.** `AionGlyphFontTest` holds the other half: a style
     * that clears it is drawn as a plain string with no spans in it.
     */
    @Test
    fun `every style's text goes through displayText`() {
        for (style in STYLES) {
            assertTrue(
                "$style must go through displayText: the app's face is decided in exactly one function, " +
                    "and clearing this flag would draw a whole style from whatever its style happens to " +
                    "ask for",
                style.throughDisplayText,
            )
        }
        assertEquals(
            "and the seven styles of the scale are the seven this holds — an eighth added to the scale and " +
                "not walked here would be unchecked",
            7,
            STYLES.size,
        )
    }

    /**
     * **The unit list's figure ladder is four sizes the scale already declares, in descending order, and
     * its bottom step is the scale's smallest.**
     *
     * **This is the ladder the device screenshot forced, and the whole of its design is that it is not a
     * second ladder.** `0.025 km` rendered as `25 000 000 000` nanometres broke across two lines in the
     * unit list, and a right-aligned figure that wraps puts its second line somewhere else entirely — so
     * the wrap destroyed the magnitude scan that is the list's only reason to exist and the reason §7.4
     * makes right-alignment load-bearing. **The fix is that the figure steps down rather than wrapping,
     * and the steps come out of the scale's own four sizes**: 20 (`expression`, where the figure is drawn
     * today), 17 (`keyLabelFn`), 15 (`drawerItem`) and 12 (`caption`).
     *
     * **All four assertions are load-bearing and each one is a different way the ladder could go wrong.**
     * The equality is the derivation — the sizes are read off the styles rather than written down, so a
     * change to any of the four moves the ladder and there is no second copy that could disagree. The
     * literal list is the pin, and it is `resultSteps`' own pin repeated for the same reason
     * `AionAutoShrinkTest` repeats its ladder's: a reader who finds four numbers typed by hand deserves to
     * be told. The descent is what makes `resultStepIndex` return "the *largest* step that fits" rather
     * than the smallest that does — **a ladder ordered smallest-first would leave a 20sp figure at 12sp
     * however wide the screen got.** And the floor is the "do not go below what the scale defines" rule:
     * `caption` is the smallest size this design system declares, and a step under it would be a size
     * this design system does not have.
     */
    @Test
    fun `the unit list's figure ladder is the scale's four sizes, descending, bottoming out at the floor`() {
        assertEquals(
            "the ladder is derived from the four styles it steps through rather than written down, so a " +
                "change to any of them moves the ladder with it",
            listOf(
                AionTypeScale.expression.sizeSp,
                AionTypeScale.keyLabelFn.sizeSp,
                AionTypeScale.drawerItem.sizeSp,
                AionTypeScale.caption.sizeSp,
            ),
            AionTypeScale.expressionSteps.map { it.sizeSp },
        )
        assertEquals(
            "and the values themselves, pinned. This is the second pin after the derivation above — " +
                "resultSteps' own pin is repeated in AionAutoShrinkTest for the same reason",
            listOf(20f, 17f, 15f, 12f),
            AionTypeScale.expressionSteps.map { it.sizeSp },
        )
        val sizes = AionTypeScale.expressionSteps.map { it.sizeSp }
        assertEquals(
            "strictly decreasing, so a wider figure always picks an earlier step. An ascending ladder " +
                "would make resultStepIndex return the *smallest* step that fits, and a list figure would " +
                "sit at 12sp on a phone with room to spare",
            sizes.sortedDescending(),
            sizes,
        )
        assertEquals(
            "and the bottom step is the scale's smallest declared size: 'do not go below what AionTypeScale " +
                "defines' is the rule, and caption is what it defines",
            AionTypeScale.caption.sizeSp,
            AionTypeScale.expressionSteps.last().sizeSp,
        )
        assertTrue(
            "every step must be a size some style in this scale declares, so the ladder cannot introduce a " +
                "size this design system does not have",
            AionTypeScale.expressionSteps.all { step -> STYLES.any { it.sizeSp == step.sizeSp } },
        )
    }

    /**
     * The figure's ladder steps off `expression`, so every step keeps its `tnum` — and that is what makes
     * the decimal point sit in one column down the whole list.
     *
     * **This is a source read and the reason it has to be one is a real trap.** `AionTypography` builds
     * `expressionSteps` as `expression.copy(sizeSp = …)`, which carries `tabular`, the weight and the
     * tracking across every step for free — **and a hand-built list of four styles would carry none of
     * them.** A ladder that dropped `tnum` would still fit, would still not wrap, and would put every row's
     * decimal point in a different column, **which destroys the magnitude scan the ladder exists to
     * protect.** `ConversionFigureFitTest` measures the widths, which the `tnum` does not change for Inter's
     * already-tabular figures; nothing else in this module can see the flag survive four copies.
     *
     * **It is a source read because it is a claim about a construction, not about a value.** A `TextStyle`
     * carrying `R.font` cannot be built on a JVM here, so the assertion is that the copy is spelled — the
     * same weaker kind of claim `ConverterScreenTest` makes and the same honesty it states.
     */
    @Test
    fun `the unit list's ladder is built from expression, so every step keeps its tabular figures`() {
        val typography = SourceCode.codeOf(SourceCode.named("AionTypography.kt"))
        assertTrue(
            "AionTypography must build expressionSteps as expression.copy(sizeSp = ...), because a " +
                "hand-built list of four styles would carry none of expression's weight, tracking or tnum — " +
                "and tnum on every step is what keeps the decimal point in one column down the list",
            "AionTypeScale.expression.copy(sizeSp = step.sizeSp)" in typography,
        )
        assertTrue(
            "and it must read the size ladder from AionTypeScale rather than spelling four numbers, so " +
                "there is one place a list figure's size is written down",
            "AionTypeScale.expressionSteps" in typography,
        )
    }

    /**
     * Every weight the scale asks for is one of the three the family is declared at.
     *
     * **This is the guard on the arrangement that makes the one-face arrangement work at all, and it is
     * arithmetic rather than taste.** Compose picks a font out of a `FontFamily` by *weight* —
     * `FontMatcher.matchFont` returns every exact `(weight, style)` match first and otherwise orders by
     * weight distance — so `AionTypography` declares `inter_light`, `inter_regular` and `inter_medium` at
     * Light, Normal and Medium. **A fourth weight in the scale would have no face to resolve to**, and the
     * result would be the platform's default typeface rather than a build failure.
     *
     * **The ladder is included in the question without being enumerated**, because every step is
     * `result.copy(sizeSp = …)` or `expression.copy(sizeSp = …)` and so carries that style's weight by
     * construction. Asserting the two styles separately and leaving the ladders to that is the whole of it.
     */
    @Test
    fun `every weight the scale asks for is one of the three the family is declared at`() {
        val declared = setOf(FontWeight.Light.weight, FontWeight.Normal.weight, FontWeight.Medium.weight)
        val asked = STYLES.map { it.weight }.toSet()
        assertEquals(
            "a style asks for a weight no bundled face is declared at, so Compose falls through to the " +
                "platform's default typeface and the change is invisible on a device",
            declared,
            asked,
        )
    }

    /**
     * The seven entries the other tests walk, **named once so a style added to the scale cannot slip
     * past the assertions that enumerate them.**
     *
     * **Three of the assertions above walk "every style" and one of them walks a list it wrote
     * itself.** A list written at the call site is the shape this project keeps removing — it goes
     * stale at the first new style and the staleness is invisible — so the list is here, and the test
     * that asserts its own length is what says a seventh entry would have to be added to it.
     */
    private companion object {
        val STYLES = listOf(
            AionTypeScale.result,
            AionTypeScale.expression,
            AionTypeScale.keyLabel,
            AionTypeScale.keyLabelFn,
            AionTypeScale.caption,
            AionTypeScale.drawerItem,
            AionTypeScale.pageTitle,
        )
    }
}
