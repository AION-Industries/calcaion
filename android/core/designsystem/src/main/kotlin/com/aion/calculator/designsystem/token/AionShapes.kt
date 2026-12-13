package com.aion.calculator.designsystem.token

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Corner radii, the one stroke width, and the three aurora blob radii.
 *
 * `key` is the one that matters: the top highlight is drawn at 40% of this radius, clamped to half the
 * surface's shorter side, so changing this number changes how raised every key looks.
 */
object AionShapes {
    val key: Dp = 22.dp
    val display: Dp = 28.dp

    /** Top corners only. §6.1 gives a sheet no bottom radius. */
    val sheet: Dp = 32.dp

    val iconButton: Dp = 16.dp
    val pill: Dp = 999.dp

    /**
     * The width of a **matte** panel's edge, and the second of the two numbers `AionPalette`'s
     * `bgMatteHairline` completes.
     *
     * **It is a shape measure and not a `Dp` literal at either call site because there are two call
     * sites in two modules.** The `f(x)` panel reads it from inside `:core:designsystem` and the
     * drawer sheet reads it from `:app`, and the object is public while the glass package's own
     * `glassBorderWidth` is `internal` — so a literal in the drawer would be the second copy of a
     * decision the panel already makes, which is the drift the shared colour token exists to prevent.
     *
     * **1dp, and it is the glass hairline's own figure rather than a second one.** `glassBorderWidth` in
     * `GlassSurface.kt` is also 1dp and measures a different material, so this is not a reuse of that
     * value — a hairline is a hairline, and two names for one number is how a reader ends up unable to
     * say which one a surface uses. **What is shared is the number; what is separate is the material,
     * and the colour is what tells them apart.**
     */
    val matteHairline: Dp = 1.dp

    /**
     * The selected unit row's wash radius, and the only shape on the converter that is its own.
     *
     * **9dp, and it is the design's own figure rather than a number chosen beside the others.** The other
     * five radii here are the spec's: a key, a display panel, a sheet, an icon button, a pill. **A
     * selected row is none of those things** — it is a tint pressed into a list rather than a control or a
     * panel — and giving it `key`'s 22dp would draw a lozenge in a column of full-width rows, so the radius
     * had to be a decision and the decision belongs in this file rather than at the one call site.
     *
     * **Why a shape token and not a number in `ConversionUnitRow`:** cross-phase rule 7 is tokens only, and
     * this is the third family of surface in the module — glass radii here, matte radii here, and a flat
     * row's radius here — so **a reader who finds a radius in this object finds every radius.**
     */
    val flatRow: Dp = 9.dp

    /**
     * Blob radii, not corner radii. §5.1 fixes all three, and `AuroraBackground` draws with them
     * directly, so they are tokens rather than three literals in a draw call.
     */
    val auroraVioletRadius: Dp = 320.dp
    val auroraBlueRadius: Dp = 380.dp
    val auroraDisplayRadius: Dp = 260.dp
}
