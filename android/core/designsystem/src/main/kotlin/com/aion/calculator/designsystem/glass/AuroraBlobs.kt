package com.aion.calculator.designsystem.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import com.aion.calculator.designsystem.token.AionColors
import com.aion.calculator.designsystem.token.AionShapes

/**
 * The middle of the drift cycle, and the phase a reduced-motion user gets. It puts the violet blob
 * exactly on its own centre, and nothing else: blue runs at [BLUE_DRIFT_SHARE] of the cycle and
 * display at [DISPLAY_DRIFT_SHARE], so both are at 0.6% of their own radius off theirs, in
 * opposite directions. It is named rather than written as a literal in two files because both files
 * subtract it and both must agree.
 */
internal const val DRIFT_MIDPOINT = 0.5f

/**
 * Scales a blob's wander, applied to how far the drift is from the middle of its cycle, so the
 * violet and blue blobs never get more than 3% of their own radius from their centres and the
 * display blob, running the same scale against a faster drift, gets 4.2%.
 */
private const val WOBBLE_SHARE = 0.06f

/**
 * How fast each blob runs its own drift, as a share of the cycle length. The violet blob runs at
 * the cycle's own rate; the other two are scaled against it.
 */
private const val BLUE_DRIFT_SHARE = 0.8f
private const val DISPLAY_DRIFT_SHARE = 1.2f

/**
 * Where each blob sits, as a fraction of the aurora box, so the aurora follows the box it is
 * drawn in rather than a fixed pixel position. Violet upper-left, blue lower-right, display
 * top-centre, which is where §5.1 puts it.
 */
private val VioletCentre = Offset(0.88f, 0.12f)
private val BlueCentre = Offset(0.08f, 0.88f)
private val DisplayCentre = Offset(0.50f, 0.06f)

/**
 * The three blobs, with the centres and radii spec §5.1 fixes. The radii are [AionShapes]' tokens
 * rather than three numbers written here, and the fills are the theme's own `aurora.*` colours.
 */
internal fun DrawScope.drawAurora(colors: AionColors, drift: Float) {
    drawAuroraBlob(colors.auroraVioletFill, AionShapes.auroraVioletRadius, VioletCentre, drift)
    drawAuroraBlob(
        colors.auroraBlueFill,
        AionShapes.auroraBlueRadius,
        BlueCentre,
        drift * BLUE_DRIFT_SHARE,
    )
    drawAuroraBlob(
        colors.auroraDisplayFill,
        AionShapes.auroraDisplayRadius,
        DisplayCentre,
        drift * DISPLAY_DRIFT_SHARE,
    )
}

/**
 * One blob: a radial falloff from [peak] at its centre to nothing at its rim.
 *
 * **A falloff, not a flat disc, and that is a change of meaning for the same number.** §5.1's
 * alphas are the peak alpha of the blob, not a constant across it, and the radius is the distance
 * at which the blob has faded out. A flat disc of one colour is *invariant under a blur* — blurring
 * a flat region returns that region — so with flat discs the ACCENT tier's backdrop blur could only
 * have differed from its surroundings within a blur radius of a blob's rim, which at the radii §5.1
 * fixes is a thin arc on a very large blob. With the falloff the alpha varies across the whole body
 * of the blob, so a blur can differ everywhere the blob is rather than only at its rim.
 *
 * "Can differ" is the whole of the claim. A blur's reach at the rim of a blob that size is a small
 * fraction of its radius, so in the outer part of the falloff the difference is a few percent of the
 * peak and is not something anyone would be expected to see. Whether the tier reads as glass is
 * `GlassGallery`'s question and it has not been answered.
 */
private fun DrawScope.drawAuroraBlob(peak: Color, radius: Dp, centre: Offset, drift: Float) {
    val r = radius.toPx()
    val wobble = (drift - DRIFT_MIDPOINT) * r * WOBBLE_SHARE
    val c = Offset(size.width * centre.x, size.height * centre.y) + Offset(wobble, -wobble)
    drawCircle(
        // The brush is in the draw scope's own coordinates, the same space `center` is given in.
        brush = Brush.radialGradient(
            0.0f to peak,
            1.0f to peak.copy(alpha = 0.0f),
            center = c,
            radius = r,
        ),
        radius = r,
        center = c,
    )
}
