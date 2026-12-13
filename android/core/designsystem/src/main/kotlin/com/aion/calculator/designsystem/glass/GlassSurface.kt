package com.aion.calculator.designsystem.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.token.AionShapes

// ---- the values §7 fixes that no Aion* token owns -------------------------------------------------
// `Aion*` has no hairline and no white. All three are spec numbers rather than anything derived
// from a token that could move, so they are constants of this file. Two of the three are published
// to the module because a component has to name them; the third is `TRANSLUCENT_BORDER_ALPHA` and
// nothing outside this file ever asks for it, so it keeps the leanest form.
private const val TRANSLUCENT_BORDER_ALPHA = 0.09f

/**
 * The accent border §7 tabulates, and the glass package's published name for it.
 *
 * `internal` rather than private because a `SELECTED` key insists on this border even on a tier that
 * draws none of its own — see [borderColourFor]. One number, two callers, and the two are the same
 * border: a selected key is being *promoted to* the accent cue, so it wears the accent tier's border
 * rather than a second one derived from it. Design spec §2 D7 records the choice of this figure over
 * §4.10's "accent border at +18% opacity", which was legible only against `bg.base` and invisible on
 * the raised surfaces keys are filled with.
 */
internal const val ACCENT_BORDER_ALPHA = 0.34f

/**
 * The hairline every bordered tier draws, and the glass package's published name for it.
 *
 * `internal` rather than private so `CalculatorKey` names *this* 1dp when it draws a selected key's
 * 2dp beside it, rather than typing the tier's own width a second time. A component re-typing the
 * hairline is the same drift [GlassStyle.blursBackdrop] exists to prevent, one number smaller.
 */
internal val glassBorderWidth: Dp = 1.dp

// ---- the ACCENT glow, which §7 asks for by name and no spec numbers -------------------------------
// The reach is *half* the surface's shorter side, so the bloom is a disc inscribed in the surface
// rather than one the clip cuts in half: the alpha reaches nothing at or before the nearest edge on
// either axis, for any surface. **Half is the value that makes the arithmetic contain the disc, and
// that is the whole reason for it (design spec §2 D6).** At the full shorter side, as §7 first wrote
// it, the disc overhung the surface and the clip sliced it where the alpha was still half its peak on
// the short edges and a quarter of it on the long ones — a bloom with a hard rim along three sides of
// every surface. D6 records the correction. The peak is the glow's own alpha; what the surface's
// centre ends up at once that is composited over the tier's fill is a separate figure, and
// `GlassStyleTest` owns it rather than a comment here.
private const val GLOW_REACH_SHARE = 0.5f
internal const val GLOW_PEAK_ALPHA = 0.22f

/**
 * Whether this tier draws its glow, and the one thing a caller may do to that answer.
 *
 * Extracted from [Modifier.aionGlassBody] so the tier contract is *assertable* rather than agreed, and
 * combined as a subtraction for the same reason the parameter it replaces was: a boolean
 * `glow: Boolean = style.glows` was the one argument on that function a caller could have used to
 * hand a bloom to a tier that has none — which is what [GlassStyle] calls "a bloom on a key that is
 * supposed to be opaque … the same kind of mistake wearing a different hat". **A caller can now only
 * take a glow away.** `GlassStyleTest` pins that `SOLID` and `TRANSLUCENT` never glow under any
 * argument, and that `ACCENT` glows unless it is removed.
 */
internal fun glowsFor(style: GlassStyle, glowRemoved: Boolean): Boolean =
    style.glows && !glowRemoved

/**
 * The peak of the sheen a panel draws: **7% of the accent**, fading diagonally to nothing.
 *
 * A whisper by the same arithmetic the key's missing highlight is absent by — a near-black panel
 * resolves a whisper as a seam and a pale one resolves it as a stain, so the figure is held low
 * enough to read as light on glass in both themes and high enough to be seen at all. `GlassStyleTest`
 * pins it for the same reason [GLOW_PEAK_ALPHA] is pinned: an alpha nobody is allowed to drift.
 */
internal const val GLASS_SHEEN_ALPHA = 0.07f

/**
 * Whether this tier carries the sheen, as a pure function in [glowsFor]'s shape.
 *
 * The TRANSLUCENT and ACCENT tiers — the panels, the display, the history cards — get it; SOLID
 * does not, and the reason is the one the key's absent highlight already settled: the 70% tier is
 * the keypad, and a diagonal wash across twenty keys is a gradient the screen reads as dirt on
 * glass rather than light on it. The sheen is drawn by [GlassSurface] *around* [aionGlassBody]
 * rather than inside it for exactly that reason — the body is shared with the keys, and a key
 * asking for a body with no sheen is the draw this file exists to keep single-sourced. `SOLID` is
 * the only tier without one, which is an assertion `GlassStyleTest` can make over the enum.
 */
internal fun sheensFor(style: GlassStyle): Boolean = false

/**
 * The border this tier draws, and the one override a caller has: an insistence.
 *
 * `null` from the first argument means the tier has no border of its own, and only
 * [GlassStyle.SOLID] is in that position — which is precisely why the override exists. §4.9's selected
 * treatment is three cues, and "border weight 1dp to 2dp" is one of them; on a `SOLID` key there was
 * no border for that cue to widen, so the key signalled by brightness alone, which is the one thing
 * §4.9 forbids. So a selected key **borrows the accent tier's border at §7's 34%** — one cue with one
 * number, recorded as design spec §2 D7 — rather than deriving a second alpha of its own.
 *
 * The asymmetry is the design: a caller can insist a border exists, and no caller can take one away.
 * There is no spelling of "no border" that overrides a non-null result, because the first argument is
 * the tier and the tier's own answer stands unless the caller adds to it.
 *
 * Extracted from [Modifier.aionGlassBody] for the reason [glowsFor] was: this is the decision §4.9's
 * accessibility rule turns on, and a decision a JVM test cannot reach is a decision nothing holds.
 * `GlassStyleTest` pins that `SOLID` is the only tier with no border and that selection sets the
 * accent border on all three — which is **not** "the other two are unchanged": a selected
 * `TRANSLUCENT` key goes from white @ 9% to accent @ 34%, and that test says so. Only `ACCENT`, which
 * is already accent-bordered, comes out the other side as it went in.
 */
internal fun borderColourFor(style: GlassStyle, selected: Boolean, accent: Color): Color? = when {
    selected -> accent.copy(alpha = ACCENT_BORDER_ALPHA)
    else -> when (style) {
        GlassStyle.SOLID -> null
        GlassStyle.TRANSLUCENT -> Color.White.copy(alpha = TRANSLUCENT_BORDER_ALPHA)
        GlassStyle.ACCENT -> accent.copy(alpha = ACCENT_BORDER_ALPHA)
    }
}

/**
 * A surface in one of the three tiers.
 *
 * The tier decides the fill, the border, the backdrop and the glow: [GlassStyle.SOLID] paints
 * `bg.raised` and stops there, [GlassStyle.TRANSLUCENT] adds a 1dp border, and only
 * [GlassStyle.ACCENT] declares [GlassStyle.blursBackdrop] or [GlassStyle.glows]. All three get
 * the top highlight. Nothing here branches on anything a caller could use to bypass the budget —
 * both extras are read off the tier for the same reason the enum carries them.
 *
 * **The order of the chain is the design.** [clip] first, so the backdrop is cut to the surface
 * rather than to the screen; the backdrop next, so the fill's alpha tints the blur rather than the
 * blur washing over the fill; then the body's four draws. Move the backdrop *after*
 * `background(fill)` and the fill no longer tints it, which is a wash and not a backdrop.
 *
 * [press] is forwarded and never interpreted here, so that `GlassSurface` and a component that cannot
 * be a `Box` — a key, twenty of them — show the same press rather than two implementations of it.
 *
 * The clip and the backdrop stay *outside* [aionGlassBody] because they are the two things a caller
 * may legitimately not want: twenty keys on one screen clip but never read the aurora, and nesting
 * a `Box` per key to reach the same four draws is twenty layout nodes for nothing.
 *
 * The glow sits *inside* the clip and is therefore an inward bloom, which is the mechanism design
 * spec §7 now describes. An outward wash was available — a `drawBehind` ahead of the `clip` draws
 * past the surface's bounds and needs no elevation — and it was not taken: it would put the glow
 * ahead of the `clip`, and that chain's order is what two review rounds established.
 * [aionAccentGlow] says why a shadow was not used instead.
 */
@Composable
fun GlassSurface(
    style: GlassStyle,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AionShapes.key),
    press: Float = 0f,
    content: @Composable () -> Unit = {},
) {
    // Matte revision: no backdrop blur and no sheen on any tier. The accent shows in the
    // aurora background itself; surfaces are opaque raised fills with a hairline border.
    Box(
        modifier = modifier
            .clip(shape)
            .aionGlassBody(style, shape, press = press),
    ) {
        content()
    }
}

/**
 * The body of a glass surface: fill, glow, border, highlight, in that order.
 *
 * Extracted from [GlassSurface] so a component that cannot be a `Box` — a key, twenty of them on
 * one screen — gets the same numbers instead of a second implementation of them. **The order is
 * unchanged from the chain two review rounds settled**, and the order is the design: the border
 * sits above the bloom and the highlight above both, so neither is tinted by the fill.
 *
 * Every argument past [style] and [shape] exists for a named state treatment and defaults to the
 * tier's own behaviour, which is what lets [GlassSurface] pass nothing at all and keep painting
 * exactly what it painted before this was extracted.
 *
 * - [press] is a `0f..1f` fraction and is the tier's whole press response: [pressFillFor] raises the
 *   overlay alpha by [PRESS_OVERLAY_GAIN] and then travels the fill toward `pressTint` by
 *   [PRESS_TINT_AMOUNT]. It was a `fillScale` multiplier on the overlay alpha until the press was
 *   rebuilt, and **that parameter could not reach the 70% tier at all** — `SOLID` paints an opaque
 *   `bg.raised`, so a multiplier on an alpha of 0f is 0f, and the brightness lever it was reaching
 *   for was the top highlight, which D10 switched off. This paragraph used to argue that lightening
 *   `bg.raised` towards white was rejected because it would mean a second surface colour in Task 11's
 *   palette; the press moves that colour now, and it does so **in hue rather than in brightness**,
 *   which keeps the palette single-sourced and the surface named for being solid still solid.
 * - [insistBorder] asks for a border this tier would not draw, and **can only add one.** It was a
 *   `Color?` named `insistBorderColour` until this round; it is a `Boolean` now because the colour it
 *   insisted with was composed at the call site, which put §4.9's hue cue outside every test in the
 *   module. The *semantics* are unchanged — a caller can insist a border and can never take one away,
 *   because [borderColourFor] is asked first about the tier and only then about the insistence — and
 *   the decision is now a pure function a JVM test can reach. `SELECTED` is the only thing that passes
 *   it today.
 * - [glowRemoved] may only take the tier's glow **away**: the answer is [glowsFor] and never anything
 *   else. See that function for why the sign had to be inverted rather than documented.
 * - [highlightAlpha] is [glassHighlightAlpha] unless a state brightens or selects. It does **not**
 *   ride [press] — for the same reason the press had to stop being a brightness: it is a per-surface
 *   arc that `SOLID` cannot carry, and asking it to was the bug.
 * - [canBlur] is [canBlurBackdrop], and [GlassStyle.effectiveOverlayAlpha] raises the fill when it
 *   is false, because a device that cannot blur has no blur for the fill to sit on.
 */
@Composable
internal fun Modifier.aionGlassBody(
    style: GlassStyle,
    shape: Shape,
    canBlur: Boolean = canBlurBackdrop,
    borderWidth: Dp = glassBorderWidth,
    insistBorder: Boolean = false,
    glowRemoved: Boolean = false,
    highlightAlpha: Float = 0f,
    press: Float = 0f,
): Modifier {
    val colors = AionTheme.colors
    // SOLID paints `bg.raised` and takes no overlay at all, so there is nothing to compensate; the
    // other two read their alpha off the tier, which is how a device that cannot blur ends up
    // painting the stronger fill.
    val base = when (style) {
        GlassStyle.SOLID -> colors.bgRaised
        GlassStyle.TRANSLUCENT -> colors.bgRaised.copy(alpha = 1f)
        GlassStyle.ACCENT -> colors.bgRaised.copy(alpha = 1f)
    }
    // The resting fill above is what the tier paints; this is what it paints under a press, and it
    // is a function rather than an arithmetic so that a tier whose fill is opaque can *carry* the
    // press as a hue rather than have nothing to move. See `GlassPress.kt` for why the old
    // `fillScale` multiplier could not be, and for why the tier is not an argument.
    val fill = pressFillFor(base, colors.pressTint, press)
    val borderColour = borderColourFor(style, insistBorder, colors.accentPrimary)
    return this
        .background(fill)
        .then(
            if (glowsFor(style, glowRemoved)) {
                Modifier.aionAccentGlow(colors.accentPrimary)
            } else {
                Modifier
            },
        )
        .then(if (borderColour != null) Modifier.border(borderWidth, borderColour, shape) else Modifier)
        .aionTopHighlight(shape, highlightAlpha)
}

/**
 * The soft accent glow spec §7 puts on the 10% tier: a bloom over the fill, fading to nothing
 * before the surface's edges, so the surface reads as lit from within rather than merely tinted.
 *
 * **It has no elevation, and the reason it is a bloom and not a shadow is that a shadow could not
 * carry a colour here.** `Modifier.shadow` is `GraphicsLayer.setAmbientShadowColor` and
 * `setSpotShadowColor`, and both of those document that below Android 9 they always return black and
 * ignore what is set — while `minSdk` here is 26. An accent shadow would therefore be a plain black
 * drop shadow on the light theme's two oldest supported versions, which is worse than no glow at
 * all, and gating it to API 28+ would leave those two versions with nothing.
 *
 * So the glass system uses **no elevation anywhere**, which leaves spec §4.3's 8dp ceiling with
 * nothing to be in violation of, and this costs one draw on one tier.
 */
private fun Modifier.aionAccentGlow(accent: Color): Modifier = drawBehind {
    val reach = size.minDimension * GLOW_REACH_SHARE
    drawCircle(
        // The brush is in this draw scope's own coordinates, the same space `center` is given in.
        brush = Brush.radialGradient(
            0.0f to accent.copy(alpha = GLOW_PEAK_ALPHA),
            1.0f to accent.copy(alpha = 0.0f),
            center = center,
            radius = reach,
        ),
        radius = reach,
        center = center,
    )
}
