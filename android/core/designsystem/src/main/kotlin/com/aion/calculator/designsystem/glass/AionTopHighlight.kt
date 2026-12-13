package com.aion.calculator.designsystem.glass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

// ---- the highlight's own numbers, fixed by spec §7 -----------------------------------------------
// `Aion*` owns neither the share nor the alpha — §7 freezes both — so they are constants of this
// file rather than tokens, and neither is derived from anything that can move.
private const val HIGHLIGHT_RADIUS_SHARE = 0.4f

/**
 * The highlight's own alpha, and the glass package's published name for it.
 *
 * `internal` rather than private because [Modifier.aionGlassBody] defaults to it and
 * `CalculatorKey` multiplies it: one number for one treatment. A component that passed its own
 * alpha would be a second number for the same highlight, which is the drift these constants exist
 * to prevent — the same argument [GlassStyle.blursBackdrop] exists for.
 */
internal const val glassHighlightAlpha = 0.10f

/** White, with the alpha applied at the draw call so [Modifier.aionTopHighlight]'s `alpha` is the
 * only place a highlight's opacity is chosen. `Aion*` has no white of its own. */
private val HIGHLIGHT_COLOUR = Color.White

/**
 * `drawArc` puts 0° at 3 o'clock and sweeps clockwise, so 180° to 360° runs 9 o'clock through 12
 * o'clock to 3 o'clock: the upper half, which is the half that catches the light.
 */
private const val ARC_START_DEGREES = 180f
private const val ARC_SWEEP_DEGREES = 180f

/**
 * The top highlight that makes a surface read as physically raised.
 *
 * An arc across the top of the shape, following the shape's own rounding at
 * [HIGHLIGHT_RADIUS_SHARE] of its top-left corner radius, so the highlight of a pill is rounder
 * than the highlight of a key instead of both being the same constant. This is the cheapest
 * possible "tactile" and it does more for the feel of a keypad than any amount of shadow would —
 * which matters, because spec §4.3 caps elevation at 8dp.
 *
 * The radius is read from [Shape.createOutline] rather than from `AionShapes`, so the [shape]
 * argument is what the highlight follows. A shape whose outline is not rounded gets no highlight at
 * all, which is the honest answer for a surface with no corner to catch the light.
 *
 * `drawWithCache` rather than `drawBehind` because [Shape.createOutline] builds a new outline
 * whenever it is called, and this runs on every frame of every key.
 *
 * [alpha] is the highlight's own alpha and defaults to the spec's 10%, which is what a caller that
 * wants the spec should pass by saying nothing. It is a value rather than a multiple on purpose: a
 * caller that wants *more* light passes a larger alpha, and one that wants none passes 0, and
 * neither has to know what the spec's figure was.
 *
 * **An [alpha] above 1f is held at full white by the platform, and this line relies on that.**
 * `Color.copy` is `Color(red, green, blue, alpha, colorSpace)`, and `HIGHLIGHT_COLOUR` is
 * `Color.White`, whose colour space is sRGB — so the call takes `Color`'s `isSrgb` path, which runs
 * each component through `fastCoerceIn(0f, 1f)` before packing. Nothing here clamps, and a caller
 * that reaches `1.06` — a `SELECTED` key under a press brighten, which is exactly what
 * `CalculatorKey` asks for — gets full white rather than a packed byte off the end of a float. This
 * is load-bearing, not a coincidence: the press and the selection compose, so the product really does
 * exceed 1. It was written down here rather than in a test because no assertion over this function is
 * reachable from a JVM test, and because the reader who needs it is the reader of this line.
 */
fun Modifier.aionTopHighlight(shape: Shape, alpha: Float = glassHighlightAlpha): Modifier =
    drawWithCache {
        val arcHeight = shape.highlightRadius(size, layoutDirection, this) * ARC_HEIGHT_SCALE
        onDrawBehind {
            if (arcHeight <= 0f) return@onDrawBehind
            // **A gradient, not a flat fill, and the first render on a device is why.** This used to
            // draw the arc in one flat white at 10%, and the arc's lower boundary is a hard ellipse:
            // every key read as two blocks, a lighter cap over a darker body, with a visible seam across
            // it. A highlight has to fall off, because that is what light does — so the top edge carries
            // the spec's 10% and it decays to nothing by the arc's own height. The peak is unchanged and
            // the band is still 40% of the shape's corner radius, so section 7's figure is intact; only
            // the hard edge is gone.
            drawArc(
                brush = Brush.verticalGradient(
                    0f to HIGHLIGHT_COLOUR.copy(alpha = alpha),
                    1f to Color.Transparent,
                    startY = 0f,
                    endY = arcHeight,
                ),
                startAngle = ARC_START_DEGREES,
                sweepAngle = ARC_SWEEP_DEGREES,
                useCenter = false,
                topLeft = Offset.Zero,
                size = Size(size.width, arcHeight),
            )
        }
    }

/**
 * The arc is a half-ellipse, so its bounding box is the full width by twice the highlight radius.
 * This is the file's own scale, not a design value.
 */
private const val ARC_HEIGHT_SCALE = 2f

/**
 * The shape's top-left corner radius reduced to [HIGHLIGHT_RADIUS_SHARE] of itself, which is the
 * arc's own radius — **not** the shape's corner radius, which is what the name it replaced implied.
 *
 * Clamped to half the shorter side first, which is what `AionShapes.pill` needs and what Compose's
 * own `PercentCornerSize` does **not** do: `PercentCornerSize.toPx` is `percent × minDimension`
 * (`foundation/shape/CornerSize.kt:101-102` in 1.7.0), which agrees with `min(corner, minDimension
 * ÷ 2)` only at or below 50%. The clamp is a *stronger* rule than a percentage corner size, not the
 * same rule: `DpCornerSize.toPx()` does not clamp at all, so a 999dp corner radius on a 58dp-tall
 * surface would give an arc nearly 800dp tall — a band arching across the middle of the surface
 * instead of a highlight along its top edge. A pill's real corner radius is half its height, and
 * that is what the clamp arrives at.
 *
 * 0 for a shape whose outline is not rounded, which draws no highlight at all.
 */
private fun Shape.highlightRadius(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): Float = when (val outline = createOutline(size, layoutDirection, density)) {
    is Outline.Rounded -> {
        val clamped = minOf(outline.roundRect.topLeftCornerRadius.x, size.minDimension / 2f)
        clamped * HIGHLIGHT_RADIUS_SHARE
    }
    is Outline.Rectangle, is Outline.Generic -> 0f
}
