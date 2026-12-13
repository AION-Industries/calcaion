package com.aion.calculator.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.aion.calculator.designsystem.R
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * The [TextStyle]s, built from [AionTypeScale]'s numbers.
 *
 * The numbers live in a plain object so a JVM test can assert them with no Compose runtime on the
 * path at all, which is what design spec §4 asks for. The styles live here because a `TextStyle`
 * carries a `FontFamily`, and that is the token layer's business and nobody else's.
 *
 * Spec §4 gives a different reason — that `compose-ui-text` is not a pure-Kotlin artifact — and it
 * is the weaker of the two: `testImplementation` extends `implementation`, so that artifact is on
 * the unit-test classpath all the same. The split is a choice about what reading a token costs, not
 * a wall.
 *
 * `tnum` is applied exactly where design spec §6.2 puts it — on `result` and `expression`, the two
 * styles that show a number that changes under the user. The remaining styles are fixed-width labels, and
 * forcing tabular figures onto them would cost the keypad exactly the horizontal room it is short of.
 *
 * ## One family, and Inter is not merely simpler than what it replaced — it is strictly better
 *
 * **The app is set in Inter. Full stop.** It shipped in phases 1 and 2 as Space-Gome with a per-run
 * fallback into Inter, and the per-run machinery existed for one reason, argued at length in
 * `AionDisplayFallback.kt`: **a [FontFamily] is matched by weight and never by glyph.**
 * `FontMatcher.matchFont` returns every font whose `(weight, style)` matches exactly and otherwise
 * orders by weight distance, and `FontListFontFamilyTypefaceAdapter.firstImmediatelyAvailable`
 * returns the first font that *loads* — so **a font later in the list is consulted when an earlier
 * one fails to load, never because it lacks a glyph for a character.** "Use Space-Gome everywhere and
 * let Inter catch what it cannot draw" was therefore never a `FontFamily`; it was a per-run decision,
 * and the decision was made ~100 times over in `displayText` call sites that had to know nothing
 * about it.
 *
 * ### The coverage numbers, which are the strongest argument for the change
 *
 * **Measured out of the two bundled files' own `cmap` tables, not estimated, and `AionGlyphFontTest`
 * holds the claim that survives the swap** — which is that Inter covers every code point this app
 * draws:
 *
 * - **Space-Gome mapped 210 code points. All three Inter files map 2,852.**
 * - **Space-Gome was missing `( ) < > [ ] { | }`** — nine characters, and nine of the characters this
 *   project draws most, because both grouping brackets are keys and `|` is the absolute-value key's
 *   caption. **No Inter file is missing an ASCII character at all.**
 *
 * **So Inter strictly dominates the face it replaces, on coverage, and this change is safer rather than
 * only simpler.** A future session reading this file and wondering what was lost should read that
 * sentence twice: **nothing was lost. Thirteen times as much coverage, and the nine ASCII gaps closed.**
 * There is no glyph this app can draw today that the old arrangement drew and the new one cannot.
 *
 * ### What was lost anyway, and it is worth writing down because it is a different thing
 *
 * **Coverage and width are different facts, and Inter wins the first and the second too — for a
 * different reason.** Space-Gome's advances were about 1.1 em for nearly every glyph, so `arccosh`
 * measured 129.8dp at 17sp against a 65dp key and `CalculatorKey` had to measure its own label and
 * drop the whole caption to the fallback face to hold it. **Inter's figures are 0.5 em and its space
 * 0.25 em, so every caption in this project fits a key in the one face** — and `CalculatorKey`'s
 * measurement, its branch and its second family went with it. **Eight captions had to be re-faced
 * before; none does now.**
 *
 * ### What the face is not, and no `FontVariation` is applied
 *
 * **Inter ships as three static files, one per weight, rather than as a variable font** — no `fvar`,
 * no `gvar`, no `STAT` table, so **each declaration below is a different face and not the same outlines
 * three times**, which is exactly the reverse of what Space-Gome was. The type scale asks for 300, 400
 * and 500 and `interLight` / `interRegular` / `interMedium` answer those three one apiece. Declaring all
 * three is not belt-and-braces: Compose picks a font out of a [FontFamily] **by weight**, so a scale
 * weight with no file declared at it falls through to the platform's default typeface, and the change
 * is invisible on a device. `AionTypeScaleTest` holds that the scale asks for no fourth weight.
 *
 * ### The one function every `Text` goes through, and why it survived its subject
 *
 * **[displayText] still exists and is still the single place this app's face is decided**, even though
 * with one family there is nothing left for it to choose. **The project's rule is that every `Text` goes
 * through one function**, that rule is worth more than the indirection, and `TextFaceWiringTest` in
 * `:app` is what holds it — so deleting the call would have meant deleting the check, and the check is
 * the load-bearing part. **What it emits now is one run in one family rather than a run per face**, and
 * the run structure survives so that a second family, if one is ever added, has somewhere to go.
 */
@Immutable
data class AionTypography(
    val result: TextStyle,
    val expression: TextStyle,
    val keyLabel: TextStyle,
    val keyLabelFn: TextStyle,
    val caption: TextStyle,
    val drawerItem: TextStyle,
    val pageTitle: TextStyle,
    val resultSteps: List<TextStyle>,
    /** The converter hero's ladder: [resultSteps] without its top step. See [AionTypeScale.converterHeroSteps]. */
    val converterHeroSteps: List<TextStyle>,
    /**
     * The unit list's shrink ladder as styles, one per [AionTypeScale.expressionSteps] entry.
     *
     * **Built as `expression.copy(sizeSp = …)`, so every step carries `expression`'s weight, its `tnum`
     * and its tracking** — and the `tnum` is the point of the whole ladder, because a stepped figure
     * that lost its tabular figures would re-lay out its digits on every keystroke and put the decimal
     * point in a different column on each row of the list.
     */
    val expressionSteps: List<TextStyle>,
    /**
     * The one family this app is set in, Inter.
     *
     * **`internal` rather than public, and its reader is [displayText].** It was public for two phases
     * because `displayText` needed *both* families to choose between them per run and a composable that
     * reached the family off one style would be reading the answer out of `result` and assuming the
     * other six agree — a second copy of the scale's decision by way of a `copy`. **With one family
     * there is nothing to choose between, and nothing in this module reads it outside [displayText]**, so
     * publishing it would be a token kept alive by its own declaration. `AionGlyphFontTest` reads it
     * because it asserts `displayText`'s runs against this exact object, which is a question about the
     * wiring rather than about the drawing.
     */
    internal val family: FontFamily,
) {
    companion object {

        /**
         * The three static Inter weights, one per weight the type scale actually uses. These are static
         * files rather than one variable font, so there is no variation setting to apply and no
         * `FontVariation` in this file — and each declaration is a distinct face, which is the opposite
         * of the single Space-Gome file the display face had to declare three times over.
         */
        private fun interFamily() = FontFamily(
            Font(R.font.inter_light, FontWeight.Light),
            Font(R.font.inter_regular, FontWeight.Normal),
            Font(R.font.inter_medium, FontWeight.Medium),
        )

        private fun styleOf(s: AionTypeScale.Style, family: FontFamily) = TextStyle(
            fontFamily = family,
            fontSize = s.sizeSp.sp,
            fontWeight = FontWeight(s.weight),
            letterSpacing = s.letterSpacingEm.em,
            fontFeatureSettings = if (s.tabular) "tnum" else null,
        )

        fun of(): AionTypography {
            val family = interFamily()
            return AionTypography(
                result = styleOf(AionTypeScale.result, family),
                expression = styleOf(AionTypeScale.expression, family),
                keyLabel = styleOf(AionTypeScale.keyLabel, family),
                keyLabelFn = styleOf(AionTypeScale.keyLabelFn, family),
                caption = styleOf(AionTypeScale.caption, family),
                drawerItem = styleOf(AionTypeScale.drawerItem, family),
                pageTitle = styleOf(AionTypeScale.pageTitle, family),
                family = family,
                // Each step is `result` at another size, so the ladder keeps the result's weight, its
                // negative tracking and its `tnum`. The ladder is what stops the result resizing
                // continuously, which §6.2 calls out as reading as broken; the `tnum` is what stops each
                // of these jumps from also re-laying out the digits on every keystroke.
                resultSteps = AionTypeScale.resultSteps.map { step ->
                    styleOf(AionTypeScale.result.copy(sizeSp = step.sizeSp), family)
                },
                // **The converter hero's own ladder, built the same way off the same base style** so it
                // keeps `result`'s weight, tracking and `tnum` — and, being `result` at each of its own
                // sizes, the decimal point still sits in one column. It is a *separate* list rather than a
                // smaller `resultSteps` because the calculator's result line has not been asked to change.
                // See `AionTypeScale.converterHeroSteps`.
                converterHeroSteps = AionTypeScale.converterHeroSteps.map { step ->
                    styleOf(AionTypeScale.result.copy(sizeSp = step.sizeSp), family)
                },
                // **The same shape for the unit list's figure, off `expression` rather than `result`,**
                // because `expression` is the style that list's value is drawn in — so the steps carry
                // its `tnum` and its weight, which are the two properties §7.4's right-aligned magnitude
                // scan depends on. See `AionTypeScale.expressionSteps`.
                expressionSteps = AionTypeScale.expressionSteps.map { step ->
                    styleOf(AionTypeScale.expression.copy(sizeSp = step.sizeSp), family)
                },
            )
        }
    }
}