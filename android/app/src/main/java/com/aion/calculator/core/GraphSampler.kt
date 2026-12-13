package com.aion.calculator.core

import com.aion.calculator.designsystem.graphing.PlotPoint
import com.aion.calculator.designsystem.graphing.PlotRange
import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Turns a [ScalarProbe] into drawable points (Phase 5, Task 12): **[SAMPLES] probes evenly
 * across the domain**, `null` wherever the probe refuses, and a break inserted wherever
 * neighbouring samples jump by more than the caller allows (D-P5-8).
 *
 * ## Breaks are inserted, never bridged
 *
 * A `null` probe (a pole the engine refuses, a domain error) is already a break in the list
 * the plot library draws from. The jump rule covers the poles the probe *answers*: `tan` near
 * π/2 returns enormous finite values on both sides, and the segment between those neighbours
 * would draw a near-vertical wall through every intermediate value the function never takes.
 * So [sample] inserts a `null` between any two drawn neighbours whose `|Δy|` exceeds
 * `maxJump` — the list grows past [SAMPLES] by exactly the breaks it needed, and no segment
 * in it ever leaps further than the caller allowed. [GraphSamplerTest] pins both halves:
 * the invariant over `1/x`, and 361 unbroken points over `x²`.
 *
 * ## Why the core samples raw first, then breaks
 *
 * The honest `maxJump` is a property of the *picture* — how tall the drawn window is — which
 * only exists once every series on it has been probed. So the graphing core probes once
 * through [sampleRaw], reads the combined height off those points, and only then applies
 * [withJumpBreaks] per series. Probing twice to learn the threshold would re-ask the engine
 * 361 times per function for a decision the first pass already contains.
 *
 * ## Coordinates are `Double`, and the allowance is scoped to drawing
 *
 * [PlotPoint] is `Double` because pixel math is `Double` (Task 8's scoping): a stored sample
 * is the probe's exact `BigDecimal` rounded once to the nearest drawable coordinate, and the
 * readout reports that stored sample — never a recomputation. A value too large to draw
 * (`x^400` at `x = 10` rounds to infinity) becomes a break rather than a point at infinity,
 * because an infinite coordinate has no pixel and drawing nothing at it is the honest shape.
 */
internal object GraphSampler {

    /** Probes across every domain: 361 samples, the spec §8.3 count. */
    const val SAMPLES = 361

    /**
     * The drawable series for [f] over `[xMin, xMax]`: [SAMPLES] probes, refusals as breaks,
     * and a further break between any drawn neighbours jumping by more than [maxJump].
     *
     * The first and last samples land **exactly** on the domain ends — the step is a rounded
     * decimal, so the ends are stated rather than multiplied into being.
     */
    fun sample(
        f: ScalarProbe,
        xMin: BigDecimal,
        xMax: BigDecimal,
        maxJump: Double,
    ): List<PlotPoint?> = withJumpBreaks(sampleRaw(f, xMin, xMax), maxJump)

    /**
     * The probes alone, before any jump rule: [SAMPLES] points, `null` exactly where [f]
     * refused or the value is not drawable. The graphing core starts here so the jump
     * threshold can be read off the combined samples instead of probing a second time.
     */
    fun sampleRaw(
        f: ScalarProbe,
        xMin: BigDecimal,
        xMax: BigDecimal,
    ): List<PlotPoint?> {
        require(xMin <= xMax) { "a sample domain cannot run backwards: $xMin to $xMax" }
        val steps = SAMPLES - 1
        val step = xMax.subtract(xMin).divide(BigDecimal(steps), MathContext(20))
        return List(SAMPLES) { index ->
            val x = when (index) {
                0 -> xMin
                steps -> xMax
                else -> xMin.add(step.multiply(BigDecimal(index)))
            }
            val xDouble = x.toDouble()
            val y = f.at(x)?.toDouble()
            if (xDouble.isFinite() && y != null && y.isFinite()) PlotPoint(xDouble, y) else null
        }
    }

    /**
     * [points] with a break inserted between any two adjacent drawn neighbours whose `|Δy|`
     * exceeds [maxJump]. Neighbours already separated by a `null` stay separated; nothing is
     * ever joined. `maxJump = Double.POSITIVE_INFINITY` is the identity — the raw probes.
     */
    fun withJumpBreaks(points: List<PlotPoint?>, maxJump: Double): List<PlotPoint?> {
        require(maxJump >= 0.0) { "a jump allowance cannot be negative: $maxJump" }
        if (points.size < 2) return points
        val broken = ArrayList<PlotPoint?>(points.size)
        for (index in points.indices) {
            val point = points[index]
            broken += point
            val next = points.getOrNull(index + 1)
            if (point != null && next != null && abs(next.y - point.y) > maxJump) {
                broken += null
            }
        }
        return broken
    }

    /**
     * The y window holding every drawn point here, **padded by ten percent of its span on
     * each side** so a curve touching its bounding box keeps a margin of empty plot around it.
     *
     * Two stated degenerates: a constant series opens **one unit each way** (`5` becomes
     * `[4, 6]`), because a zero-height window would draw the flat line through the axis centre
     * with no room to read values against; and no drawn point at all — every probe refused —
     * falls back to `[-1, 1]`, the documented empty-plot window, rather than refusing to
     * produce a range a caller must then special-case.
     */
    fun autoYRange(points: List<PlotPoint?>): PlotRange =
        autoRange(points.filterNotNull().map { it.y })

    /**
     * The window holding every finite value here, padded and degenerated exactly as
     * [autoYRange] states — factored out because a parametric plot auto-ranges **both** axes,
     * and the x window comes from the points' x coordinates, not their y.
     */
    fun autoRange(values: List<Double>): PlotRange {
        val finite = values.filter { it.isFinite() }
        if (finite.isEmpty()) return PlotRange(-1.0, 1.0)
        val min = finite.min()
        val max = finite.max()
        if (min == max) return PlotRange(min - 1.0, max + 1.0)
        return PlotRange(min, max).padded(0.1)
    }

    /**
     * The parametric raw probes: [SAMPLES] points over `[tMin, tMax]`, each point drawn only
     * where **both** coordinate probes answered finitely — a point with one missing coordinate
     * has no pixel, so it is a break, never a half-point.
     */
    fun sampleParametricRaw(
        fx: ScalarProbe,
        fy: ScalarProbe,
        tMin: BigDecimal,
        tMax: BigDecimal,
    ): List<PlotPoint?> {
        require(tMin <= tMax) { "a sample domain cannot run backwards: $tMin to $tMax" }
        val steps = SAMPLES - 1
        val step = tMax.subtract(tMin).divide(BigDecimal(steps), MathContext(20))
        return List(SAMPLES) { index ->
            val t = when (index) {
                0 -> tMin
                steps -> tMax
                else -> tMin.add(step.multiply(BigDecimal(index)))
            }
            val x = fx.at(t)?.toDouble()
            val y = fy.at(t)?.toDouble()
            if (x != null && y != null && x.isFinite() && y.isFinite()) PlotPoint(x, y) else null
        }
    }

    /** [sampleParametricRaw] with a break inserted wherever neighbours leap over [maxJump]. */
    fun sampleParametric(
        fx: ScalarProbe,
        fy: ScalarProbe,
        tMin: BigDecimal,
        tMax: BigDecimal,
        maxJump: Double,
    ): List<PlotPoint?> = withDistanceBreaks(sampleParametricRaw(fx, fy, tMin, tMax), maxJump)

    /**
     * [points] with a break inserted between any two adjacent drawn neighbours whose
     * **Euclidean distance** exceeds [maxDistance] — the parametric form of [withJumpBreaks],
     * because a parametric tear can jump in x, in y, or both, and either one drawn straight
     * across is a wall the curve never travelled.
     */
    fun withDistanceBreaks(points: List<PlotPoint?>, maxDistance: Double): List<PlotPoint?> {
        require(maxDistance >= 0.0) { "a jump allowance cannot be negative: $maxDistance" }
        if (points.size < 2) return points
        val broken = ArrayList<PlotPoint?>(points.size)
        for (index in points.indices) {
            val point = points[index]
            broken += point
            val next = points.getOrNull(index + 1)
            if (point != null && next != null &&
                hypot(next.x - point.x, next.y - point.y) > maxDistance
            ) {
                broken += null
            }
        }
        return broken
    }

    /**
     * The stored sample nearest [x], or `null` when the series holds no drawn point at all.
     *
     * This is the readout's snap (the pre-flight ruling over the plan's re-evaluation wording):
     * the number on screen is a sample the sampler actually produced, at the sample's own
     * stored coordinates, so the readout can never disagree with the polyline it names. The
     * price is granularity — the readout resolves to the nearest of [SAMPLES] across the
     * domain — and that is stated on the graphing screen rather than smoothed over.
     */
    fun nearest(points: List<PlotPoint?>, x: Double): PlotPoint? {
        if (x.isNaN()) return null
        return points.filterNotNull().minByOrNull { abs(it.x - x) }
    }

    /**
     * The stored sample nearest [point] by **Euclidean distance** — the parametric form of
     * [nearest]. A parametric curve's x is not monotonic (a circle passes one x twice), so
     * snapping by x alone can name the far-side sample; the finger's point is two-dimensional,
     * and the snap is too. Same contract: a stored sample, never a recomputation.
     */
    fun nearestTo(points: List<PlotPoint?>, point: PlotPoint): PlotPoint? {
        if (!point.x.isFinite() || !point.y.isFinite()) return null
        return points.filterNotNull().minByOrNull { hypot(it.x - point.x, it.y - point.y) }
    }
}
