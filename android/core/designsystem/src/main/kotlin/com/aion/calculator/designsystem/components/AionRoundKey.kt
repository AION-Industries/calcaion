package com.aion.calculator.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.aion.calculator.designsystem.flat.FlatSurface
import com.aion.calculator.designsystem.glass.rememberPressFraction
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.text
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * A round key at §4.10's 48dp floor, and the one surface the converter's keys and its swap key are both
 * made of.
 *
 * ## Why this is not [CalculatorKey], and the answer is a shape and a size
 *
 * **Design spec §7.1's converter is drawn with "round 48dp keys"** — which is a different object from
 * the calculator's 54dp floor with a 22dp radius, in two numbers rather than in taste. Reusing
 * [CalculatorKey] would have meant overriding its height clamp and its `RoundedCornerShape(AionShapes
 * .key)`, and **both of those are its contract rather than its defaults**: the clamp is §4.11's and the
 * radius is what the top highlight is drawn at 40% of, so a rounded-rect key with a different height is
 * not this key drawn differently, it is a second key.
 *
 * **It is also the reason flattening this key was in scope, and that is a fact about who calls it.**
 * [AionRoundKey] is used by the converter's keypad, by the swap key between the heroes and by the pickers'
 * close button — **and by nothing else in this repository.** [CalculatorKey] draws the calculator's
 * twenty-odd keys and the scientific block, and it is untouched. **So this surface could be made flat
 * without asking anyone's permission about a screen they did not want changed**, which is the condition the
 * whole flat conversion depended on.
 *
 * ## The surface is **flat**, and the press is still the shared one
 *
 * **A fill and a hairline, no blur and no bloom, drawn by [FlatSurface]** — the same two draws as the chip
 * and the hero, and the same reason: on a screen with no aurora a translucent panel has nothing behind it
 * to composite. **The press rides the same [rememberPressFraction] and the same `pressFillFor` the glass
 * package uses**, so the converter's keys acknowledge a press the way the calculator's do and the tint is
 * still the user's blue against an orange accent. **The fraction is the shared one for `PressFraction`'s
 * own reason: the press was written inline in `CalculatorKey`, then needed on the toolbar buttons and the
 * display's action row, and each copy was a place for the reduced-motion gate to be forgotten in.** A
 * converter keypad is pressed three to ten times a second, which is exactly the condition under which a
 * forgotten gate shows.
 *
 * **[ICON_PRESS_SCALE] rather than [KEY_PRESS_SCALE], for [IconGlassButton]'s measured reason.** A 4%
 * shrink on a surface roughly 58dp tall and 100dp wide is a press; the same 4% on a 48dp circle is a
 * proportionally larger move on a control that reads as a small target, and the icon button's KDoc
 * already re-derived that number for exactly this size.
 *
 * **The scale rides the surface rather than the content box**, which is [IconGlassButton]'s arrangement
 * and not `CalculatorKey`'s: the fill, the tint and the edge are all drawn on the modifier chain handed
 * to [FlatSurface], **so a scale inside the content box would move the label and leave the surface
 * behind**, and a press would read as the caption shrinking rather than the key.
 *
 * **The side is [AION_ICON_BUTTON_SIZE] and not a new 48, so there is still exactly one 48dp in this
 * module.** That token's KDoc says it is §4.10's floor reached through the name three components already
 * use, and this is the fourth; **a fourth `48.dp` written here would be a second copy of Android's
 * minimum that nothing could fail on.**
 *
 * ## The name is the action and never the glyph
 *
 * **[contentDescription] is required and not defaulted**, which is §4.10 and the same refusal
 * [IconGlassButton] makes. **The `↔` glyph is drawn inside and carries no description of its own** —
 * `clickable` merges descendant semantics into this node, so a described label inside would compete with
 * the name above it for what a screen reader says.
 *
 * ## What no JVM test here can check
 *
 * **None of the drawing.** There is no `ui-test` in this module and none may be added, so the circle,
 * the 48dp, the flat fill, the press and the announcement are KDoc-guarded and device-verified claims and
 * nothing more. [ConverterScreenTest] reads this file's *source* for the two contracts that are visible in
 * text — that it names §4.10's token rather than a number, and that it carries no description of its own —
 * and for the third, which is new: **that it names no glass surface.**
 */
@Composable
fun AionRoundKey(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = rememberPressFraction(pressed)
    val travelPx = with(LocalDensity.current) { KEY_PRESS_TRAVEL.toPx() }

    FlatSurface(
        modifier = modifier
            // Ahead of the clip and the body's two draws, which is the only place a disabled key can dim
            // its own surface — the same argument `IconGlassButton` gives, for the same reason.
            .then(if (enabled) Modifier else Modifier.alpha(KEY_DISABLED_ALPHA))
            .graphicsLayer {
                scaleX = 1f + (ICON_PRESS_SCALE - 1f) * press
                scaleY = 1f + (ICON_PRESS_SCALE - 1f) * press
                // The key's 1dp sink ([KEY_PRESS_TRAVEL]) from the same fraction: a round key goes
                // down under the finger rather than merely shrinking around its glyph.
                translationY = travelPx * press
            }
            .size(AION_ICON_BUTTON_SIZE),
        shape = CircleShape,
        press = if (enabled) press else 0f,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interaction,
                    // `indication = null`, as on the key and on the icon button: the press treatment *is*
                    // the scale and the fill tint, and a ripple drawn after the clip would be a second,
                    // unbudgeted response on a surface that already has one.
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                )
                .semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/**
 * The swap glyph this module draws, and **a named constant so the design system's own coverage walk can
 * reach it.**
 *
 * **`AionDrawnText` enumerates every character this app draws, and this is the one character the
 * converter's only control introduces.** A glyph written at the call site would be a character no
 * coverage assertion could see — `AionGlyphFontTest`'s whole claim is that a caption added with an
 * exotic character is covered *because the walk reached it*, and a literal in a component body is
 * exactly the case the walk misses. `internal` rather than public because nothing outside this module
 * draws the swap; `:app` presses the key and never spells the glyph.
 *
 * ## **`↔` and not the spec's `⇄`, and this was measured rather than preferred**
 *
 **The design spec §8.3 writes the key as `⇄` (U+21C4), and U+21C4 is in `cmap` of *neither* bundled
 * face.** Measured against both fonts' tables rather than assumed: `AionDrawnText` cannot reach this
 * decision, so it was taken by asking the fonts — and the answer is that `⇄` renders as a
 * missing-glyph box on every device this app can run on, **which is precisely the defect the per-run
 * fallback exists to prevent and the one `AionGlyphFontTest` fails the build over.**
 *
 **`↔` (U+2194) is in Inter at all three weights and is not in Space-Gome**, so `displayText` splits it
 * into a fallback run and it draws. **The semantics are the same and arguably better:** `⇄` is two arrows
 * stacked, which reads as "exchange"; `↔` is one double-headed arrow, which reads as "these two are
 * related and reversible" — **and the control's own job is exactly that, since a swap preserves the
 * value rather than exchanging anything.**
 */
internal const val SWAP_GLYPH = "↔"

/**
 * What the swap key is called, in words. ASCII, so it is reachable by nothing here and by
 * `AionDrawnText` through [SWAP_GLYPH]'s own row.
 *
 * **"swap units" and not "swap", because the control reverses a *pair* of unit selections and a reader
 * who cannot see the screen needs to know that both heroes are involved** — the calculator's keys all
 * name an action on the expression, and `⇄` is the one whose action is on two other pieces of state.
 */
internal const val SWAP_DESCRIPTION = "swap units"

/**
 * The swap key: one round [AionRoundKey] carrying [SWAP_GLYPH].
 *
 * ## One key and not two, and this is a correctness requirement rather than a layout preference
 *
 * **The roadmap's defect ledger has the entry: "No swap button — reversing a conversion destroyed the
 * source value."** That is what makes this component exist at all, and it is also why there is **no
 * second control anywhere on the converter screen**: the reference design's dead `↑`/`↓` column is gone,
 * and this key sits between the two heroes — which is the one place on the screen where the relationship
 * it reverses is visible.
 *
 * **It preserves the value, and the screen is where that is implemented.** Swapping a converter's units
 * *destroys* the source unless the *converted number* becomes the new source and the old source becomes
 * the target — a reversal, not a re-aim. `ConvertCore`'s `Swap` arm is the implementation and it is
 * where the invariant is pinned; **this component holds no state at all and therefore cannot get it
 * wrong**, which is the reason it is a button and not a behaviour.
 *
 * ## The glyph and the name, and why the glyph is worth having at all
 *
 * **`↔` is the one character on this screen that a reader who has used every other converter in the
 * world will recognise without being told what it does**, which is why it is drawn rather than spelled.
 * **It is U+2194 and it is not in the display face's `cmap`** — measured, and named in this constant's own
 * KDoc together with the `⇄` that is in neither face — **so `displayText` puts that one run in Inter**,
 * and this component hands the glyph to it rather than to a bare `String`.
 *
 * **The description is the action and the action is two words, per [SWAP_DESCRIPTION].**
 *
 * ## What this does not decide
 *
 * **Haptics, reduced motion, the animation and the value.** Haptics belong to the screen (it owns the
 * `AppSettings` that governs them and the platform `View` the tick goes through), the animation belongs
 * to the layout sample that owns the swap's direction and its tick, and the value belongs to
 * `ConvertCore`. **A component that decided any of them would be a second answer to a question the
 * screen already owns**, and `ConverterScreenTest` reads this file's source to hold the split.
 */
@Composable
fun AionSwapKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    AionRoundKey(
        contentDescription = SWAP_DESCRIPTION,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    ) {
        // **Through `displayText`, like every other caption in this module.** `⇄` is U+21C4 and the
        // display face's `cmap` does not carry it, so the run belongs to the fallback — which is the
        // whole mechanism `AionDisplayFallback` exists for, and a bare `String` here would draw the
        // glyph in whichever face `keyLabel` happened to ask for with no per-run split at all.
        Text(
            text = AionTheme.typography.displayText(SWAP_GLYPH, AionTypeScale.keyLabel),
            style = AionTypeScale.keyLabel.text,
            color = AionTheme.colors.textPrimary,
        )
    }
}