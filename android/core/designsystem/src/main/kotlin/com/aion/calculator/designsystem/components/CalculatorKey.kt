package com.aion.calculator.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.glass.glassBorderWidth
import com.aion.calculator.designsystem.glass.pressFillFor
import com.aion.calculator.designsystem.glass.rememberPressFraction
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.text
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * Spec §4.9: "scale 0.96", and the only press figure this file owns.
 *
 * §4.9's other half — "+6% brightness" — is no longer named here. It became a *hue* rather than a
 * brightness, and the hue and the alpha gain belong to the tier system rather than to a key: they
 * are `PRESS_TINT_AMOUNT` and `PRESS_OVERLAY_GAIN` in `GlassPress.kt`, and a second copy of either
 * number on the component side is a number that could drift away from the one that is drawn.
 */
internal const val KEY_PRESS_SCALE = 0.96f

/**
 * How much *further* a calculator key's own face travels toward the press tint, beyond the shared
 * [com.aion.calculator.designsystem.glass.pressFillFor] step: the press colour lands on the key
 * itself — visibly, on its face — rather than as a halo around it.
 */
internal const val KEY_PRESS_FACE_STRENGTH = 0.20f

/**
 * How far a pressed key sinks: **1dp**, read by the same press fraction as the scale and the tint.
 *
 * The press treatment this file documents is scale and hue; the sink is the secondary motion the
 * motion-design rules ask a primary action to carry — the surface translates *with* the shrink
 * rather than only shrinking around it, so the finger reads a key going down instead of a key
 * getting smaller. It rides the existing `graphicsLayer`, so the rounding still scales with the
 * key and no second layer is paid for per key. A `val` rather than a `const val`: `Dp` is an
 * inline class, the same reason `KEY_SELECTED_BORDER` is a value.
 */
internal val KEY_PRESS_TRAVEL = 1.dp

/**
 * How far the *label* shrinks under a press relative to the key around it: **0.97**.
 *
 * The key as a whole already scales to [KEY_PRESS_SCALE]; the label takes a second, smaller step
 * from the same fraction so the caption settles into the key a beat behind the surface rather
 * than moving as one rigid card. The figure is deliberately close to one — the label is a glyph
 * the user is aiming at, and a caption that visibly shrank would read as the target moving away
 * from the finger rather than as acknowledgement.
 */
internal const val KEY_LABEL_PRESS_SCALE = 0.97f

/** Spec §4.9: "opacity 40%". */
internal const val KEY_DISABLED_ALPHA = 0.4f

/** Spec §4.9: `Selected` takes the border from a hairline to 2dp, so weight carries the state. */
internal val KEY_SELECTED_BORDER = 2.dp

/**
 * How far a key's shadow sits below it: **6dp** of elevation, enough for the coloured
 * accent shadow the redesign asks for to read as depth rather than as a second key
 * behind the first. A `val` and not a `const val` for the same reason as
 * [KEY_PRESS_TRAVEL]: `Dp` is an inline class.
 */
internal val KEY_SHADOW_ELEVATION = 6.dp

/**
 * A key's top highlight, which is nothing, and the arithmetic for why.
 *
 * Design spec section 7 asks every key for a "white @ 10%" highlight so it "reads as physically
 * raised". On a key filled with `bg.raised` (#0F0F18) that is a **153% relative luminance jump**,
 * 15.6 to 39.6 of 255. A number that reads as a whisper is not one over a near-black surface, and the
 * first two renders of this screen both read as keys cut into two blocks with a seam across them
 * rather than as raised. Softening the arc into a gradient fixed the hard edge and not the reading,
 * because the band itself was too strong. An alpha near 0.033 is what keeps the jump under about 8
 * units, so **the spec's figure is roughly three times what this surface can carry.**
 *
 * **It is a named constant and not a literal at the call site so a test can pin it.** Every other
 * per-key figure in this file is named for exactly that reason, and a component capability with no
 * test is a capability that comes back.
 */
internal const val KEY_HIGHLIGHT_ALPHA = 0f

/**
 * One key, five roles, three resting states, and a press.
 *
 * [state] is the caller's *resting* state and the press comes from the interaction source, and the
 * two are read separately and never folded into one value — that is the shape of this whole function
 * and [KeyState] is why it can be so. `PRESSED` is not an enum value, so nothing here has to choose
 * between "selected" and "selected while being pressed", and a key that is held keeps all of its
 * selected cues. A caller does not have to remember to ask for a press, which is the difference
 * between a keypad and five unlabelled rectangles.
 *
 * **A press tints the key, and it does so with one fraction.** [KEY_PRESS_SCALE] and the fill tint
 * below are both read from the same animated value, so they cannot arrive at different times. The
 * tint is §4.9's "+6% brightness" re-expressed as a hue, because brightness was not reachable on this
 * tier — see `pressFillFor` for the arithmetic and `GlassPress.kt` for why the obvious repairs of it
 * (a scaled overlay alpha, the top highlight) each failed. The press is the one treatment no static
 * preview can show; see `KeyGallery`.
 *
 * **Height is set here, width is not.** A keypad needs a `0` or a `=` spanning two columns, and
 * [modifier] is how the caller says so; a key that sized itself would make that impossible.
 *
 * The height is [AionSpacing.keyHeight] as a *floor*, through `heightIn(min =)` rather than `height`,
 * because that is what the token says it is — a key may grow with the height the grid has and must
 * never shrink below 58dp. `height` would pin it to exactly 58dp and make a two-row `=` impossible
 * to ask for. **`heightIn` delivers the floor and not the growth**: a key in a taller row stays at
 * 58dp unless the caller also asks for the height, and that is what makes this the caller's half of
 * the layout rather than this function's. In a row that offers a key its 58dp the two forms draw the
 * same picture, and 58dp clears the 48dp touch target either way.
 *
 * The fill was the glass tiers' until the iOS redesign (task 4) retired them on keys for a
 * two-stop gradient face with a coloured shadow — [keyFaceFor] is the mapping, and the press
 * still rides `pressFillFor`, the tier system's one press function. (The paragraph this
 * replaced argued the tier fill; it is removed rather than left describing a fill no key paints.)
 *
 * [contentDescription] is required and is the *action*, never the glyph: "divide", not "÷". It is
 * merged rather than added, so the label underneath is not a second thing for a screen reader to
 * stop on and read the glyph the argument exists to replace.
 *
 * ## [toggleableState], the one parameter this component was reopened for
 *
 * **`null` means "not a toggle" and is the default, and it is the answer for every key in this project
 * except one.** The alternative — mirroring [state] wholesale, so every `SELECTED` key announced
 * itself as toggled — would be a lie in the other direction: a calculator whose `=` and whose `7`
 * both announce a toggle is a screen reader narrating state that does not exist. **Exactly one control
 * here is a toggle** — `2nd` — and [KeyBlock] is what knows which key that is, from the `shift` it
 * already held.
 *
 * **The mirroring is restricted to the shift key, and the reason is that [KeyState] has values a
 * toggle cannot have.** `SELECTED` and `IDLE` are the two ends of one fact — *is it on* — and they
 * map onto `ToggleableState.On` and `Off` without loss. A key that is *being pressed* is not in an
 * on-or-off state at all; it is in three at once, and there is no `ToggleableState` for that. Marking
 * a pressed `=` as a switch that is currently off would be reporting a state the key is not in.
 *
 * **Both properties go on together, and neither alone is worth having.** `Role.Switch` with no
 * `toggleableState` is a control announced as a switch whose position is unknown — the current defect,
 * one line above in a worse form. `toggleableState` with no `Role.Switch` is a position announced by a
 * role that has no concept of positions.
 *
 * **Set here, inside this function's own `semantics` block, and not from a modifier on the caller.** A
 * `Modifier.semantics` on an ancestor is a *different* semantics node, so the role would land on a node
 * that has no [contentDescription] and the description would stay on a node that has no role — two
 * nodes for one key, which is worse than the gap it closed. That is the whole reason the parameter
 * exists here and not as a `Modifier`.
 *
 * **What no test in this module can check: that any of it reaches a screen reader.** Reading a
 * semantics tree needs a composition, so it needs `ui-test`, which this module may not add. The value
 * half — *which* key is a toggle and *what* it announces — is a pure function and is pinned; see
 * `toggleStateFor`. The wiring half is held by reading this file's source, which proves the source says
 * this and not that a device hears it.
 *
 * ## The label's face, and there is only one question left to ask about it
 *
 * **Every label in the app is drawn from `displayText(...)`, in Inter, and that is the whole of the
 * face.** For the whole of phases 1 and 2 this component asked a second question — *can the display face
 * hold this caption at all?* — because Space-Gome's advances were about 1.1 em for nearly every glyph, so
 * `arccosh` measured 129.8dp at 17sp against a 65dp key on the narrowest screen this project supports,
 * and the component measured its own label against its own measured cell and dropped the whole caption to
 * the fallback family when it could not hold it. **Ten captions had to be re-faced that way and the set
 * was pinned in `AionGlyphFontTest`.**
 *
 * **Inter's figures are 0.5 em and its space 0.25 em, so every caption in this project fits a key in the
 * one face — `arccosh`, the worst of them, measures about 52dp of that 65dp cell.** So the measurement,
 * the `TextMeasurer`, the `onSizeChanged`, the two-way branch on the label and the second family are all
 * gone, **and `AionGlyphFontTest` now states the property directly: every caption fits, with the widest
 * one named and a 10% margin held back from the cell edge.**
 *
 * **Why that is a deletion and not a loss, and the sentence belongs here because the KDoc used to argue
 * the opposite.** A caption that overflows a key reads as a rendering bug exactly as a missing glyph does,
 * and the old mechanism repaired that at runtime — **but it repaired ten captions by drawing them in a
 * different face from the other twenty-five, which is a caption set half in 1.1 em and half in 0.5 em at
 * the same size.** The repair was a per-key workaround for a font that was too wide, and the font is not
 * too wide any more.
 *
 * **What this still cannot promise: that a caption the scale later grows would fit.** A future
 * `keyLabelFn` at 24sp would put `arccosh` at 73dp of a 65dp cell and nothing here would notice, **which is
 * why the width assertion is against the scale's own sizes rather than against a list of captions** — it
 * re-derives on every run, so raising the size raises the measurement with it and the test goes red on its
 * own.
 */
@Composable
fun CalculatorKey(
    label: String,
    contentDescription: String,
    role: KeyRole,
    modifier: Modifier = Modifier,
    state: KeyState = KeyState.IDLE,
    toggleableState: ToggleableState? = null,
    onClick: () -> Unit,
) {
    val colors = AionTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // The label's one face, chosen once per composition. `displayText` is the coverage answer and, with
    // one family, it is the whole answer: Inter covers every code point this app draws, so there is no
    // per-run split left to make and no width left to measure.
    val typography = AionTheme.typography
    val labelStyle = role.labelStyle.text

    // Resting and transient, derived separately and from the right source, and never combined into
    // one "effective" value. A single value that both the resting treatments and the press treatments
    // read cannot tell "selected" from "selected and being pressed", which is how a held operator used
    // to lose its accent tier, its 2dp border, its glow and its full-white highlight on every press.
    // Nothing below re-joins them: the press reaches only the two animations and the two levers they
    // drive, and `state` reaches only the resting treatments.
    val selected = state == KeyState.SELECTED
    val disabled = state == KeyState.DISABLED

    // **One fraction for the whole key**, from the one place in the module that has one: the scale
    // below and the fill tint in `pressFillFor` both read this value, so they cannot arrive at
    // different times. The two were previously two `animateFloatAsState` calls on a `spring` and a
    // `tween`, which meant one press read as two events; see `rememberPressFraction`.
    //
    // Reduced motion removes the *animation*, not the response: a user who has asked for less motion
    // should get a key that still acknowledges a press, instantly.
    val press = rememberPressFraction(pressed)

    // **A circle, and the wide `0` is a pill by the same shape.** Fifty percent of the
    // smaller side is a circle in a square-ish cell and a stadium in the two-column
    // cell, so one shape answers both — see [KEY_CIRCLE_PERCENT].
    val shape = RoundedCornerShape(KEY_CIRCLE_PERCENT)
    // The face, from the role and the resting state alone: a press does not change what
    // a key is made of, only how far the fill has travelled toward the press tint, and
    // `keyFaceFor` is the one writer of the mapping `KeyRoleTest` pins.
    val face = keyFaceFor(role, colors, state)
    // The scale is the same fraction the fill reads, so there is one number and one curve. The
    // interpolation is written out rather than delegated to a `lerp` so the direction is legible at
    // the call site: `press` 0 is the resting scale and 1 is [KEY_PRESS_SCALE].
    val scale = 1f + (KEY_PRESS_SCALE - 1f) * press
    // The sink, in the px `graphicsLayer` speaks: one dp of [KEY_PRESS_TRAVEL] at full press, read
    // off the same fraction, so travel, scale and tint are one event at three amplitudes.
    val travelPx = with(LocalDensity.current) { KEY_PRESS_TRAVEL.toPx() }
    // **A key draws no top highlight, and the reason is arithmetic rather than taste.** Design spec
    // section 7 asks every key for a "white @ 10%" highlight so it "reads as physically raised", and
    // on a key filled with `bg.raised` (#0F0F18) that is a **153% relative luminance jump**: 15.6 to
    // 39.6 of 255. A percentage that sounds like a whisper is not one over a near-black surface, and
    // the first two renders of this screen both read as keys cut into two blocks with a seam across
    // them rather than as raised. Softening the arc into a gradient fixed the hard edge and not the
    // reading, because the band itself was too strong. An alpha near 0.033 would keep the jump under
    // about 8 units, so the spec's figure is roughly three times what this surface can carry.
    //
    // **So it is off for keys, and the key's raised quality comes from its border, its tier fill and
    // the aurora behind it instead.** The display panel still has one, because that is a different
    // surface at a different scale and nobody has asked for it to change.
    //
    // This constant used to double as the `SOLID` tier's *press* lever, and that was the trap: with
    // the highlight off, nothing was left to brighten 70% of the keypad on a press. The press now
    // carries its own lever in the fill — see `pressFillFor` — and this is back to being only about
    // the resting arc.
    //
    // **The redesign's gradient face does not resurrect the band.** The two stops are the
    // base colour itself lightened and darkened ([keyFaceFor]), spread over the whole
    // key, where the highlight was a white overlay concentrated at the top edge — the
    // seam the arithmetic above rejects is a property of the band, not of a gradient.

    Box(
        modifier = modifier
            // **`heightIn` with both ends of §4.11's clamp on it, and the maximum is the half that was
            // missing.** `min` was here alone while a key's height came from the row's share, so on a
            // large phone a key measured 94dp — 18dp past the `[52, 76]dp` clamp §4.11 line 518 writes.
            // `min` and `max` on one modifier is the clamp itself rather than a restatement of it, and
            // `LayoutRuleTest` holds both figures against the tokens.
            //
            // **A maximum and not a height, so the surplus is redistributed rather than discarded.** The
            // cell around this key keeps the row's full share and the key takes 76dp of it, so what the
            // ceiling refuses is not lost to the screen's bottom edge — `CalculatorLayoutSample` hands it
            // to the display. See `AionSpacing.keyHeightMax`.
            .heightIn(min = AionSpacing.keyHeight, max = AionSpacing.keyHeightMax)
            // One layer for both, and ahead of the `clip` so the rounding scales with the key: two
            // chained `graphicsLayer` modifiers are two layers per key, and a keypad is twenty-odd.
            .graphicsLayer {
                alpha = if (disabled) KEY_DISABLED_ALPHA else 1f
                scaleX = scale
                scaleY = scale
                translationY = travelPx * press
            }
            // No elevation shadow: a pressed key colours its own face (below), and must not
            // ring itself with colour around the circle.
            .clip(shape)
            // The face itself: the two gradient stops, each carried toward the press
            // tint by the same fraction the scale above reads, so a press is one event
            // in the fill and in the geometry at once. `pressFillFor` is the tier
            // system's one press function, reused here rather than copied.
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lerp(
                            pressFillFor(face.top, colors.pressTint, press),
                            colors.pressTint,
                            KEY_PRESS_FACE_STRENGTH * press,
                        ),
                        lerp(
                            pressFillFor(face.bottom, colors.pressTint, press),
                            colors.pressTint,
                            KEY_PRESS_FACE_STRENGTH * press,
                        ),
                    ),
                ),
                shape = shape,
            )
            // §4.9's selected cue, now the operator's colour-1 border at the selected
            // weight. Only a selected operator carries one — `keyFaceFor` returns null
            // for every other role and state, so the border cannot appear by accident.
            .then(
                face.border?.let { borderColor ->
                    Modifier.border(
                        width = if (selected) KEY_SELECTED_BORDER else glassBorderWidth,
                        color = borderColor,
                        shape = shape,
                    )
                } ?: Modifier,
            )
            // `indication = null`: §4.9 names the scale and the tint and no ripple, and a ripple on a
            // key whose own press treatment is a scale would double the feedback.
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = !disabled,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                // **Both properties, or neither.** `Role.Switch` alone announces a control whose
                // position is unknown, which is the defect this parameter exists to close; a
                // `toggleableState` alone announces a position from a role that has no positions.
                // The `null` guard is what keeps every key that is not a switch out of it, and it is
                // a guard rather than a default `Off` because `Off` is a claim about a control that
                // is not a switch at all.
                if (toggleableState != null) {
                    this.role = Role.Switch
                    this.toggleableState = toggleableState
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // **One face, and no measurement.** Inter holds every caption this project draws at the size the
        // role asks for, so there is nothing to compare the label's width against and no second family to
        // drop the whole caption into — which is what `AionGlyphFontTest`'s width test states, per caption,
        // against the narrowest key the layout can produce.
        Text(
            text = typography.displayText(label, role.labelStyle),
            style = labelStyle,
            color = face.label,
            textAlign = TextAlign.Center,
            // The caption's own, smaller step of the same press: the key sinks and shrinks around
            // it, and the label settles a fraction further, so the glyph reads as printed on the
            // key face rather than floating over a shrinking card.
            modifier = Modifier.graphicsLayer {
                val labelScale = 1f + (KEY_LABEL_PRESS_SCALE - 1f) * press
                scaleX = labelScale
                scaleY = labelScale
            },
        )
    }
}
