package com.aion.calculator.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.glass.ACCENT_BORDER_ALPHA
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * One row of the converter's unit list, as three drawn strings.
 *
 * ## Why this is a data class and not a `Unit`
 *
 * **`:core:designsystem` has no dependency on `:core:engine`** — the project's C10. A row holding a
 * `Unit` would put the engine's data model in a design-system signature, **which is a dependency wearing
 * a data class's clothes**, and `:app` would inherit it. So the unit is held by `:app` and mapped here,
 * which is the direction spec §5.1 states.
 *
 * **[symbol] and not [id]:** the engine's `Unit` deliberately has no `id`, because a unit is a value and
 * not a lookup key — that is what lets `m`-is-metre and `min`-is-minute both exist without a namespace.
 * **So nothing in this module can ask for a unit by name, and both fields are drawn strings instead.**
 * `[ConversionUnitRow.onClick]` hands [symbol] back, and the caller resolves it against the category it
 * already holds — a resolution that *cannot* be wrong, because `UnitCategory.init` refuses two units in
 * one category sharing a symbol.
 */
data class ConversionRowModel(
    /** What a user reads: `nm`, `°C`, `gal (US)`. */
    val symbol: String,
    /** The spelled-out name beneath it: `nanometre`, `gallon (US)`. */
    val name: String,
    /** The converted figure, formatted **at this unit's own `displaySignificant`** — see below. */
    val value: String,
)

/** One unit row's height: taller than the bare 48dp touch floor, so the list breathes and reads as rows rather than squeezed lines. */
internal val UNIT_ROW_HEIGHT = 64.dp

/**
 * One unit's row: symbol and name on the left, the figure on the right.
 *
 * ## The values are right-aligned, and this is decision D6 rather than an alignment choice
 *
 * **Seventeen right-aligned values of differing lengths put the decimals in one column and that is the
 * whole point of the list; seventeen centred ones put them in seventeen columns and destroy the magnitude
 * scan**, which is the only reason the list is worth having — a user opens it to see that `1 km` is a
 * million nanometres and ten millimetres, and that is a comparison of *where the digits end*. **The heroes
 * above are centred and this list is not, and the asymmetry is the design**: §7.1's heroes are read one at
 * a time while the list is read down.
 *
 * ## The figure **steps down rather than wrapping**, and that is a decision rather than a font
 *
 * **A device screenshot showed `25 000 000 000` breaking across two lines, and two causes mattered.**
 * The face was Space-Gome, whose advances were about 1.1 em per glyph, so a fourteen-figure number was
 * roughly fifteen em wide; **the font change fixed most of that and Inter's figures are 0.5 em.** What a
 * font cannot fix is the figure at a fixed 20sp on a narrow phone, **so the figure walks
 * [resultStepIndex] over `AionTypeScale.expressionSteps` — the scale's own four sizes, 20 / 17 / 15 /
 * 12sp — and takes the largest one that fits.**
 *
 * **Wrapping is worse here than clipping and worse than truncating, and the reason is §7.4.** The list is
 * read down and the eye compares where the digits end, **so a wrapped figure puts its second line
 * somewhere else entirely and the decimal point stops being in one column** — the scan the list exists for
 * is destroyed by the wrap rather than served by it. **Truncating would be worse still: a truncated
 * magnitude is a wrong magnitude**, and `25 000 000 00` is a number this app would be asserting. **So the
 * answer is a smaller size, and the smallest is the scale's smallest — nothing below `caption` is
 * reachable.** `ConversionFigureFitTest` holds that the widest figure in the widest category fits at the
 * bottom step on the narrowest phone the project supports.
 *
 * **[maxLines = 1] is the guarantee and not the mechanism.** The ladder is what makes the figure fit;
 * `maxLines` is what makes it *impossible* to wrap even on a viewport wider than anything this project
 * claims to support, where the derivation in that test would not hold. **They are not alternatives: the
 * ladder is the design and `maxLines` is the floor under it.**
 *
 * **The step is written straight to the style with no animation**, for §8.1: the list changes several times
 * a second and a value that only becomes correct when its animation ends can be left wrong. **A step down
 * is a discrete jump, and a jump is not an animation** — the same ruling `ConverterHero` follows and the
 * same one `ConverterScreenTest` reads both files' sources to hold.
 *
 * ## The figure is `tnum` at every step, and that is what the ladder protects
 *
 * **`expressionSteps` is `expression` at four sizes, so every step carries its `tnum`**, and tabular figures
 * are the reason the decimal point sits in one column down the whole list. **A ladder that dropped the flag
 * would still fit and would still not wrap, and would re-lay out its digits on every keystroke** — so
 * `AionTypeScaleTest` reads `AionTypography`'s source to hold that the steps are `expression.copy(sizeSp =
 * …)` rather than four styles built by hand.
 *
 * ## What marks the target unit, and it is a wash and a hue rather than a border and a hue
 *
 * **[selected] fills the row with `accentWash` and draws the symbol and the figure in
 * `accentPrimary`.** It used to draw a 2dp accent border at [ACCENT_BORDER_ALPHA] and nothing else; **a
 * 2dp outline inside a 48dp row reads as a box, and the design this came from marks the row with a fill**,
 * so the border is gone and the fill is in. **The accent border's width is still drawn** — see below —
 * because §4.9's "never colour alone" is a rule and not a preference.
 *
 * ## The rows draw **no glass surface**, and that is unchanged by the flat conversion
 *
 * **A row is a rule, an accent wash and text.** It was never a translucent panel and it is not one now:
 * seventeen panels would spend a whole screen's surface budget on a list whose content is text on a known
 * backdrop. **What the flat conversion changed here is the material the *edge* is drawn in** — `bgFlatRule`
 * rather than nothing — and the fact that a row's figure now carries the accent, which is the accent's
 * second and last appearance on this screen. **The calculator's own keyboard is five opaque `SOLID` keys
 * per row and no card behind them at all**, which is the 70% "soft" tier doing this job correctly.
 *
 * ## §4.10's 48dp floor, through the token that states it
 *
 * **[AION_EXPRESSION_TOUCH_TARGET] and not a 48 written here.** It is the design system's own published
 * 48dp — the same value `CalculatorDisplay` holds its expression line to — and reusing it is what keeps
 * "a row a finger can hit" one number in this module. `heightIn(min =)` rather than `height`, because a
 * figure at the smallest ladder step is taller than 48dp and a row must be able to hold it.
 *
 * ## What no JVM test here can check
 *
 * **None of the drawing.** There is no `ui-test` in this module, so the alignment, the sizes and the
 * border are KDoc-guarded and device-verified claims. What `ConverterScreenTest` *can* reach is the
 * alignment decision, the ladder's existence and the absence of a glass surface, because all three are
 * visible in this file's source; and `ConversionFigureFitTest` reaches the widths, by measuring the
 * bundled font's own `hmtx` against the column this file's own tokens imply.
 */
@Composable
fun ConversionUnitRow(
    model: ConversionRowModel,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = AionTheme.colors
    val typography = AionTheme.typography
    val measurer = rememberTextMeasurer()

    // The figure's ladder, over the scale's own sizes. Measured from the row's own text box rather than
    // from a width the caller hands in, for `ConverterHero`'s reason: the width is a property of this row
    // on this screen and a figure written here would be a width that is wrong on every screen that is not
    // exactly as wide as the one it was measured on. `0f` on the first composition means "not measured
    // yet", and `resultStepIndex` answers the largest step for that — which is the step that is one frame
    // too large, corrected on the frame after.
    val drawnValue = typography.displayText(model.value, AionTypeScale.expression)
    var valueWidthPx by remember { mutableFloatStateOf(0f) }
    val step = remember(drawnValue, valueWidthPx, typography.expressionSteps) {
        resultStepIndex(
            text = drawnValue,
            availableWidthPx = valueWidthPx,
            // **The walk is handed the *drawn* string, not [model]'s `value`,** for `ConverterHero`'s reason: every
            // `Text` in this app is drawn from `displayText(...)` and what the device measures is the
            // `AnnotatedString` it is handed, so fitting a plain `String` would choose a step for a width
            // the device never draws. **With one family the two happen to render identically today — and
            // that is exactly why it must not be left as a `String`,** because the next face that needs a
            // run split would silently get the wrong step.
            measure = { text, style ->
                measurer.measure(text as AnnotatedString, style).size.width.toFloat()
            },
            steps = typography.expressionSteps,
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = UNIT_ROW_HEIGHT)
            // **The selected row's wash, its radius, and the accent border that is §4.9's weight cue.**
            // All three are tokens: the wash is this theme's own accent at a published opacity, the radius
            // is `AionShapes.flatRow`, and the border is the key's own `KEY_SELECTED_BORDER` at the glass
            // package's `ACCENT_BORDER_ALPHA`, so a converter row and a selected calculator key cannot
            // drift apart and no new alpha enters the module.
            .then(
                if (selected) {
                    Modifier
                        .background(colors.accentWash, RoundedCornerShape(AionShapes.flatRow))
                        .border(
                            width = KEY_SELECTED_BORDER,
                            color = colors.accentPrimary.copy(alpha = ACCENT_BORDER_ALPHA),
                            shape = RoundedCornerShape(AionShapes.flatRow),
                        )
                } else {
                    Modifier
                },
            )
            // **The row's rule, and it is on every row rather than between them.** The list's
            // `verticalArrangement` leaves a gap above each row, so a rule drawn on the row's own bottom
            // edge is the table's baseline and the gap above it is the row's leading; a rule *between* two
            // rows would need the list's spacing to be zero, and the spacing is what keeps a 48dp row off
            // the next one. The last row's rule reads as the list's own bottom edge, which is what a list
            // needs at the end of a scroll anyway.
            .drawRuleBelow(colors.bgFlatRule)
            .then(
                if (onClick == null) {
                    Modifier
                } else {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                },
            )
            .semantics {
                this.contentDescription = "${model.name}, ${model.value} ${model.symbol}"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = AionSpacing.keyGap),
            verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap / 2),
        ) {
            Text(
                text = typography.displayText(model.symbol, AionTypeScale.drawerItem),
                // **The accent on the selected row's symbol as well as its figure**, which is the hue half
                // of the cue and is why a screen reader and a glance agree about the same row.
                // **The ink variant**: the selected row's figure sits on the accent wash, and dark
                // Volt/Burgundy colour 1 measures ~2:1 there — `accentText` is held at 4.5:1 on
                // exactly this surface by `AionPaletteTest`. See `AccentDuo`.
                color = if (selected) colors.accentText else colors.textPrimary,
                style = typography.drawerItem,
            )
            Text(
                text = typography.displayText(model.name, AionTypeScale.caption),
                color = colors.textTertiary,
                style = typography.caption,
            )
        }
        Box(
            // **`TextAlign.End` on a `weight(1f)` box, and both halves are load-bearing.** The weight is
            // what gives the figure a known right edge to align to rather than one that moves with its own
            // length, and `End` rather than `Right` so a locale that lays out right-to-left puts the figure
            // at its own trailing edge — which is the *same* rule, expressed in the coordinate system the
            // device is using. **The padding is on the box rather than on the `Row`, so the figure and the
            // label share one horizontal inset and the list's left and right margins cannot disagree by a
            // gap** — and it is also what the figure's width is measured from.
            modifier = Modifier
                .weight(1f)
                .padding(end = AionSpacing.keyGap)
                .onSizeChanged { valueWidthPx = it.width.toFloat() },
        ) {
            Text(
                text = drawnValue,
                color = if (selected) colors.accentText else colors.textSecondary,
                style = typography.expressionSteps[step],
                textAlign = TextAlign.End,
                // **The two lines that are the wrap fix and the anti-wrap guarantee.** `maxLines = 1` makes
                // a second line impossible whatever the viewport; `overflow = Clip` says what happens in the
                // case the ladder exists to prevent — and `ConversionFigureFitTest` holds that it does not
                // happen for the widest figure in the widest category on the narrowest phone.
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * The rule along a row's bottom edge, drawn in [colour].
 *
 * **A one-line `Modifier.drawBehind` and not a `HorizontalDivider`,** because `HorizontalDivider` draws
 * across whatever width it is given and takes its thickness from `DividerDefaults.Thickness` — a 1dp
 * default this module would have to override, or accept as a thickness nobody in this design system
 * published. **The width here is the same `AionShapes.matteHairline` the flat surfaces' edges use and the
 * colour is `bgFlatRule`, so a rule and a hairline are the same line in two colours** — which is the whole
 * of the flat family's vocabulary: fills, edges and rules, and nothing else.
 *
 * **It is drawn inside the row's own bounds rather than as a sibling below it**, which is what lets the
 * list's `verticalArrangement` gap stay where it is: the rule is part of the row and travels with it when
 * the row scrolls.
 */
private fun Modifier.drawRuleBelow(colour: androidx.compose.ui.graphics.Color): Modifier =
    drawBehind {
        drawRect(color = colour, size = Size(size.width, AionShapes.matteHairline.toPx()))
    }