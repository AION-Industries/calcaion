package com.aion.calculator.designsystem.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * How far a fully-pressed surface travels toward `pressTint`, as a fraction.
 *
 * §4.9 called the press "surface brightness +6%", and brightness is the one part of that which could
 * not be delivered: a surface that fills with an opaque colour has no alpha to raise, and the only
 * brightness lever a key had was the top highlight — which design spec D10 then switched off for
 * keys, because on a near-black fill a white @ 10% band is a 153% relative luminance jump that read
 * as a seam. **Removing the highlight silently removed the press from 70% of the keypad**, and a
 * multiplier on nothing is not a cue.
 *
 * So the press is a **hue** rather than a brightness, which every surface can carry regardless of
 * how it fills. This is why the press is a tint and not a glow — §7 restricts the bloom to the 10%
 * tier, and a glow handed to the 70% tier would be the same mistake §7 names in "a bloom on a key
 * that is supposed to be opaque", wearing a different hat.
 *
 * **The target is `pressTint` and not `accent.primary`, and that is the user's choice rather than this
 * system's argument.** The first version tinted toward the accent, on the reasoning that a press reads
 * as briefly promoting a key toward the accent cue and so reinforces the 70/20/10 hierarchy. The colour
 * was then set to `#2438BD`, which is not the accent, so the press is no longer a promotion between
 * tiers — it is a cue of its own in the same blue family as the aurora. The resting tiers are still
 * untouched by it, which is the part of the old argument that survives: a transient effect cannot
 * flatten a hierarchy of resting states.
 *
 * **20% because the target is darker than the accent it replaced, not because 20% is nicer.** A press is
 * a lerp *toward* the target, so a darker target buys less luminance per unit of fraction. Over the dark
 * theme's `bg.raised` (#0F0F18), the original 12% toward the violet `#8B7CFF` reached #1E1C34 and the user
 * approved that render; the same 12% toward `#2438BD` reaches only #12142C, which is a *weaker* press than
 * the one that was signed off. At 20% the same target reaches #131739 — blue channel 24 to 57, against the
 * violet's 24 to 52. The one number moved to hold a constant the user had already judged, rather than a
 * second aesthetic guess stacked on the first.
 *
 * Both figures are the plain sRGB component lerp, computed rather than eyeballed, and **each starts
 * from the colour a surface actually shows.** The dark theme's `bg.raised` is opaque, so that is its
 * own base and there is no compositing step. The light theme's is not: `bg.raised` is `White @ 76%`,
 * which is translucent, so what a key shows is that white over `bg.base` — the key face, #FCFDFE, and
 * that is the base the lerp starts from. Lerping from the `White` the token happens to be made of
 * would land a step away from the colour on screen. At 20% from the key face the light theme's lifted
 * tint reaches #D8DDFA, which is why `pressTint` is a lighter blue there — see its entry in
 * `AionPalette`.
 */
internal const val PRESS_TINT_AMOUNT = 0.20f

/**
 * The alpha rise a fully-pressed overlay tier gets, as a fraction of its own.
 *
 * This is §4.9's "+6%" and it is unchanged; only its meaning is now explicit. It used to be written
 * `KEY_PRESS_BRIGHTEN = 1.06f` and multiplied the tier's overlay alpha, so the code read
 * `effectiveOverlayAlpha(canBlur) * 1.06`. A gain is the same number stated the way it is used, and
 * stating it as a gain is what lets [pressFillFor] know how far to move the alpha **before** it chooses
 * a tint target, which the two-step composition needs.
 *
 * It is a no-op for an opaque fill by construction rather than by a special case, because that fill's
 * alpha is already 1f and `1f * 1.06` is 1f.
 */
internal const val PRESS_OVERLAY_GAIN = 0.06f

/**
 * The fill of a surface under a press, as a pure function of its resting fill, the tint to travel
 * toward, and a press fraction in `0f..1f`.
 *
 * Two steps, in this order, and the order is the composition:
 *
 * 1. the surface's own overlay alpha rises by [PRESS_OVERLAY_GAIN] — the old brighten, unchanged
 * 2. the result travels [PRESS_TINT_AMOUNT] of the way toward [tint] **at its own new alpha**
 *
 * Step 2 carrying the *scaled* alpha is what keeps the two steps from compounding. Lerping toward a
 * fully opaque colour instead would drag a 9%-alpha translucent surface up to roughly 19% alpha as a
 * side effect of a hue shift, so an overlay tier would brighten for two unrelated reasons and the one
 * token would no longer describe what the key is doing.
 *
 * [tint] is a parameter and not read from the theme here, so this function stays a pure one and
 * `GlassPressTest` can pin it against colours of its own choosing rather than only the two the
 * palette happens to ship.
 *
 * **It takes a colour rather than a [GlassStyle], and that is a repair rather than a preference.** The
 * signature carried a `GlassStyle` argument for its whole life and **no body ever read it** — the tier's
 * own behaviour arrives as [base], and `aionGlassBody` passed the very tier it had already built that
 * base from. **Every call site supplied it and the function ignored it**, which is the shape
 * `PressFraction`'s KDoc warns about with six copies of a press treatment: an argument that looks load-
 * bearing and is not is a reader's invitation to believe a surface's press depends on its tier.
 *
 * **And the reason to remove it now is that the flat family needs the same press.** A flat surface is
 * not a `GlassStyle`, so with the tier parameter in place the flat body would have had to pass one
 * meaninglessly — **and a flat surface whose press is a second expression of the same two constants is
 * the copy this module has been removing one at a time.** One function, two fills, one answer.
 *
 * [press] is clamped rather than trusted, because it is driven by an `Animatable` that a spec governs
 * and `lerp` with a fraction outside `0f..1f` extrapolates instead of saturating — a key that overshot
 * would tint past the target rather than stopping at it.
 *
 * **This is a pure function on purpose: it is the decision §4.9's press row is *about*, and a decision a
 * JVM test cannot reach is a decision nothing holds.** `GlassPressTest` pins that a surface with an
 * opaque fill moves, that a translucent one moves without changing its transparency, and that every press
 * and every alpha stays inside `0f..1f`.
 */
internal fun pressFillFor(
    base: Color,
    tint: Color,
    press: Float,
): Color {
    val amount = press.coerceIn(0f, 1f)
    val gain = 1f + PRESS_OVERLAY_GAIN * amount
    // A surface at full opacity has an alpha of 1f and 1f * gain is 1f, so an opaque fill needs no
    // branch to be a no-op here — the arithmetic is the branch.
    val scaled = base.copy(alpha = (base.alpha * gain).coerceAtMost(1f))
    return lerp(scaled, tint.copy(alpha = scaled.alpha), PRESS_TINT_AMOUNT * amount)
}

/**
 * The press applied to a surface that has **no fill of its own to tint** — a glyph on a surface that
 * draws only an edge, which is what a flat surface's label is.
 *
 * Same [PRESS_TINT_AMOUNT] and the same clamp as [pressFillFor], with no overlay gain, because there is
 * no overlay to raise here and applying one to a glyph's colour would be an alpha change on text. It
 * exists as its own function so that "how far does a press carry on something that is not a surface" has
 * one answer in the module rather than one per call site.
 *
 * The mode selector was the original consumer and is gone; the flat family's labels are the current one,
 * **and that is exactly why the function survives its first subject** — a flat control has no fill to
 * darken, so its press has to travel on the content instead.
 */
internal fun pressTintFor(base: Color, tint: Color, press: Float): Color =
    lerp(base, tint, PRESS_TINT_AMOUNT * press.coerceIn(0f, 1f))