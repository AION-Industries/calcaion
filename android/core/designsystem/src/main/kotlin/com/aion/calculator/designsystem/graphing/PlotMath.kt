package com.aion.calculator.designsystem.graphing

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * One axis interval, **[min] through [max] inclusive, never inverted and never infinite.**
 *
 * ## The refusal at construction is the contract
 *
 * **An inverted range is a caller bug, and it is refused where it is made rather than discovered
 * as a mirrored graph two screens later.** `PlotRange(10.0, 0.0)` throws, so every range that
 * exists satisfies `min <= max`; [span] is therefore never negative, [contains] never has to ask
 * which end is which, and the transform below can divide by the span behind a single zero check.
 * The same reasoning refuses a non-finite end: an infinite bound has no tick ladder and no pixel
 * mapping, and letting one through would trade a named construction failure for a `NaN` on
 * canvas. `NaN` ends fail the `min <= max` requirement on their own — every comparison with
 * `NaN` is false — so no separate case is needed.
 *
 * Degenerate is **not** refused: `min == max` is a range a constant function legitimately
 * produces (Task 12's sampler over a flat line), and the consumers below each state their
 * degenerate behaviour — ticks return the single value, the transform maps everything to the
 * centre, padding adds nothing.
 *
 * ## Why `Double` here, when the rest of the app is `BigDecimal`
 *
 * **This file is the one place the plan allows floating point, and the allowance is scoped to
 * pixel-and-range math** — positions on a canvas, never an answer a user reads as a number. A
 * tick label is formatted from a tick value at draw time (Task 9), and the value at a sample is
 * the sampler's `BigDecimal`-turned-`Double` at a stored sample, never recomputed here. Range
 * arithmetic in `Double` is exact enough for the question being asked — *where does this pixel
 * fall* — and wrong in ways that cannot reach a displayed figure, because no figure is displayed
 * from this file.
 */
data class PlotRange(val min: Double, val max: Double) {

    init {
        require(min <= max) { "a plot range cannot run backwards: min $min is above max $max" }
        require(min.isFinite() && max.isFinite()) {
            "a plot range must end somewhere drawable: [$min, $max] has an infinite end"
        }
    }

    /** `max - min`, and **never negative** — the init above is what makes that a fact. */
    val span: Double get() = max - min

    /** Whether [value] lies in this range, **ends included**: an axis endpoint is on the axis. */
    fun contains(value: Double): Boolean = value >= min && value <= max

    /** The smallest range holding both this range and [other]. */
    fun union(other: PlotRange): PlotRange =
        PlotRange(minOf(min, other.min), maxOf(max, other.max))

    /**
     * This range grown by [fraction] of its span **on each side** — `padded(0.1)` widens the
     * span by a fifth, a tenth at each end. Task 12's auto-range pads its ten percent this way,
     * so a curve touching the edge of its own bounding box keeps a margin of empty plot around
     * it. A degenerate range pads to itself: zero times anything is zero, and inventing a width
     * for a flat line is the caller's decision (Task 12 falls back to `[-1, 1]` and says so).
     */
    fun padded(fraction: Double): PlotRange {
        require(fraction >= 0.0) { "padding cannot shrink a range inward: $fraction" }
        val pad = span * fraction
        return PlotRange(min - pad, max + pad)
    }
}

/** One drawable point, **already in data coordinates** — pixel space is [PlotTransform]'s job. */
data class PlotPoint(val x: Double, val y: Double)

/**
 * Data ↔ pixel mapping for one plot area, **linear on both axes with y inverted.**
 *
 * ## The padding is part of the mapping, not a margin around it
 *
 * The plot area is the canvas inset by [paddingPx] on every side, and both directions include
 * the inset: `xToPx(xRange.min) == paddingPx` and `pxToX(paddingPx) == xRange.min`. That makes
 * the two functions true inverses over the whole canvas — including the padding band, where
 * they extrapolate linearly — which is what a gesture handler needs: a finger released in the
 * label margin still inverse-maps to a definite data point rather than to a clamped lie.
 * Clamping, if a caller wants it, is `coerceIn` on the data side, visibly, at that call site.
 *
 * ## Y is inverted, and the inversion is stated once
 *
 * Canvas pixels grow downward and data grows upward, so `yToPx` maps [PlotRange.max] to the
 * smallest pixel and [PlotRange.min] to the largest. The inversion lives here and nowhere else:
 * Task 9's drawing, Task 12's crosshair and every future consumer read the same two functions,
 * so a sign error would have exactly one place to be wrong — and `PlotMathTest` pins both ends
 * so it cannot be wrong quietly.
 *
 * ## A degenerate span maps to the centre, and says so
 *
 * Division by a zero span would produce `NaN` pixels, which a canvas draws as nothing — the
 * worst failure available. Instead a zero span maps every value to the middle of its plot area
 * and the inverse maps every pixel back to the single value: a flat line draws through the
 * centre of its axis rather than vanishing, and the round-trip identity
 * `pxToX(xToPx(v)) == v` still holds at the only value that exists.
 */
class PlotTransform(
    val xRange: PlotRange,
    val yRange: PlotRange,
    val widthPx: Float,
    val heightPx: Float,
    val paddingPx: Float,
) {

    init {
        require(paddingPx >= 0f) { "plot padding cannot be negative: $paddingPx" }
        require(widthPx > 2f * paddingPx && heightPx > 2f * paddingPx) {
            "the plot area must be positive: ${widthPx}x${heightPx} consumed by padding $paddingPx"
        }
    }

    /** The pixel column for data [x]; the centre column when the x span is degenerate. */
    fun xToPx(x: Double): Float {
        if (xRange.span == 0.0) return widthPx / 2f
        val plotWidth = (widthPx - 2f * paddingPx).toDouble()
        return (paddingPx.toDouble() + (x - xRange.min) / xRange.span * plotWidth).toFloat()
    }

    /** The pixel row for data [y], **inverted**: data up is pixel up. */
    fun yToPx(y: Double): Float {
        if (yRange.span == 0.0) return heightPx / 2f
        val plotHeight = (heightPx - 2f * paddingPx).toDouble()
        return (paddingPx.toDouble() + (yRange.max - y) / yRange.span * plotHeight).toFloat()
    }

    /** The data x at pixel column [px]; the single value when the x span is degenerate. */
    fun pxToX(px: Float): Double {
        if (xRange.span == 0.0) return xRange.min
        val plotWidth = (widthPx - 2f * paddingPx).toDouble()
        return xRange.min + (px.toDouble() - paddingPx.toDouble()) / plotWidth * xRange.span
    }

    /** The data y at pixel row [py], **inverted** to match [yToPx]. */
    fun pxToY(py: Float): Double {
        if (yRange.span == 0.0) return yRange.min
        val plotHeight = (heightPx - 2f * paddingPx).toDouble()
        return yRange.max - (py.toDouble() - paddingPx.toDouble()) / plotHeight * yRange.span
    }
}

/**
 * Tick positions on the **1 / 2 / 5 × 10ⁿ ladder**, the ticks a reader can interpolate between.
 *
 * ## Endpoints appear only when they land on the ladder
 *
 * A tick is a ladder value inside the range — `ceil(min / step) × step` upward — so `[0, 10]`
 * at step 2 yields `0, 2, 4, 6, 8, 10` (both ends happen to be ladder values) while
 * `[-3.7, 8.2]` yields `-2, 0, 2, 4, 6, 8` and neither ragged end. Drawing the endpoints as
 * ticks instead would print `8.2` beside `8` and imply a step the axis does not have; the
 * axis line itself still ends at the range bounds, so nothing is hidden — only the labelling
 * refuses to round.
 *
 * ## Step choice, and the count it implies
 *
 * The raw step is `span / target`; its decade is taken by floor, the mantissa is rounded to
 * `1`, `2`, `5` or `10` at the `1.5 / 3 / 7` thresholds, and ticks are generated by integer
 * index (`index × step`) rather than repeated addition, so `{0.001, …, 0.009}` does not drift
 * a last-digit error per tick. Rounding the mantissa down to `1` can stretch the count toward
 * `1.5 × target`, and up to `10` can shrink it toward `0.7 × target` — both are the ladder's
 * price for round numbers, and a grid with `target ± a few` lines is the readable outcome.
 * Indices are nudged by a relative `1e-9` so a bound that is a ladder value in decimal but a
 * hair above it in binary (`0.3 / 0.1`) still starts at that value rather than skipping it.
 *
 * ## Degenerate and pathological spans
 *
 * A zero span yields the single value itself as the only tick — a flat axis still gets its one
 * honest label. A span so small its step underflows to `0.0` (below `1e-308`, a range no
 * screen can show) takes the same single-tick answer rather than dividing by the underflowed
 * step; the guard is named here so the branch is a decision and not a mystery.
 */
object NiceTicks {

    /** Ticks across [range], aiming at roughly [target] labelled lines; see the class KDoc. */
    fun ticks(range: PlotRange, target: Int = 6): List<Double> {
        require(target >= 1) { "an axis asking for $target ticks cannot be drawn" }
        if (range.span <= 0.0) return listOf(range.min)
        val rawStep = range.span / target
        val magnitude = 10.0.pow(floor(log10(rawStep)))
        val normalized = rawStep / magnitude
        val ladder = when {
            normalized < 1.5 -> 1.0
            normalized < 3.0 -> 2.0
            normalized < 7.0 -> 5.0
            else -> 10.0
        }
        val step = ladder * magnitude
        if (step <= 0.0 || !step.isFinite()) return listOf(range.min)
        val tolerance = step * 1e-9
        val ticks = mutableListOf<Double>()
        var index = ceil(range.min / step - 1e-9).toLong()
        while (true) {
            val value = index * step
            if (value > range.max + tolerance) break
            ticks += value
            index++
        }
        return ticks
    }
}

/**
 * What the plot currently shows, **as pure range operations with nothing remembered mutably.**
 *
 * ## Immutable, because a gesture is a sequence of previews
 *
 * Every operation returns a new state and leaves the receiver untouched, so Task 9 can fold a
 * pointer stream through `zoomBy`/`panBy` and keep the pre-gesture state for free — the undo
 * of a pinch is not having mutated anything. The opening ranges are carried privately so
 * [reset] needs no external copy: a state remembers where it started the way a slider
 * remembers its initial value, and a reset state starts remembering itself.
 *
 * ## The two clamps, and why there are exactly two
 *
 * **The span floor** ([MIN_SPAN]) refuses the zoom-to-a-point singularity: past it, pixel
 * differences stop meaning anything and the transform's divisions produce noise. A clamped
 * zoom widens symmetrically about the (clamped) focus, so the focus stays inside the window
 * and centred in the tiny span it forced. **The inverted-range refusal** is [PlotRange]'s, and
 * zoom honours it by construction — a positive factor preserves order on both sides of the
 * focus — so no range this class returns can run backwards. There is no span *ceiling*: zooming
 * out to include everything is a legitimate thing to ask, and the ticks ladder absorbs any
 * magnitude.
 *
 * ## Pan translates the window; the content follows inversely
 *
 * [panBy] adds its deltas **to the ranges** — the window moves by `(dx, dy)` in data
 * coordinates — which means the drawn content moves the opposite way on screen. That is the
 * "grab the graph" convention stated once here: Task 9 converts a pixel drag into data deltas
 * through the current transform and applies the sign its convention needs at that one site,
 * rather than the sign being re-derived — or re-flipped — in every gesture handler.
 */
class PlotViewportState(
    val xRange: PlotRange,
    val yRange: PlotRange,
    private val initialX: PlotRange = xRange,
    private val initialY: PlotRange = yRange,
) {

    /** The window translated by ([dxData], [dyData]) in data coordinates. See the class KDoc. */
    fun panBy(dxData: Double, dyData: Double): PlotViewportState =
        PlotViewportState(xRange.translatedBy(dxData), yRange.translatedBy(dyData), initialX, initialY)

    /**
     * The window scaled by [factor] about (`focusX`, `focusY`), **the focus keeping its exact
     * relative position** inside the window — what "the graph stays under the fingers" means
     * when the fingers are the focus of a pinch. `factor > 1` zooms in. A focus outside the
     * window is clamped to the nearer end first, so an imprecise gesture widens toward the
     * edge it pointed at instead of producing a window that excludes its own anchor.
     */
    fun zoomBy(factor: Double, focusX: Double, focusY: Double): PlotViewportState {
        require(factor > 0.0) { "a zoom factor must be positive: $factor" }
        return PlotViewportState(
            xRange.zoomedBy(factor, focusX),
            yRange.zoomedBy(factor, focusY),
            initialX,
            initialY,
        )
    }

    /** A fresh state showing the ranges this one opened on. */
    fun reset(): PlotViewportState = PlotViewportState(initialX, initialY)

    companion object {
        /**
         * The smallest span a zoom may produce, **below which pixels stop meaning anything.**
         *
         * `1e-9` data units: far below any range a screen shows, far above the `Double`
         * noise floor at ordinary magnitudes, so the clamp engages only on a genuinely
         * pathological pinch and never during ordinary exploration.
         */
        const val MIN_SPAN: Double = 1e-9
    }

    /** This range slid by [by], span preserved. File-private: the slide is a viewport verb. */
    private fun PlotRange.translatedBy(by: Double): PlotRange = PlotRange(min + by, max + by)

    /** This range scaled about [focus] by [factor], span-floored. See [zoomBy]. */
    private fun PlotRange.zoomedBy(factor: Double, focus: Double): PlotRange {
        val clampedFocus = focus.coerceIn(min, max)
        val newMin = clampedFocus - (clampedFocus - min) / factor
        val newMax = clampedFocus + (max - clampedFocus) / factor
        val zoomed = PlotRange(newMin, newMax)
        if (zoomed.span >= MIN_SPAN) return zoomed
        val half = MIN_SPAN / 2.0
        return PlotRange(clampedFocus - half, clampedFocus + half)
    }
}
