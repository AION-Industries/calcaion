package com.aion.calculator

import com.aion.calculator.core.GraphSampler
import com.aion.calculator.core.ScalarProbe
import com.aion.calculator.designsystem.graphing.PlotPoint
import com.aion.calculator.designsystem.graphing.PlotRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.MathContext

/**
 * The sampler's contract (Phase 5, Task 12): 361 points across the domain through the one
 * probe, `null` where the probe refuses, and a break inserted wherever neighbours jump by
 * more than the caller allows — because a bridged pole is a drawn lie.
 */
class GraphSamplerTest {

    /** Exact `x²` probe — no engine, no division rounding in the way of the assertions. */
    private val square = ScalarProbe { x -> x.multiply(x) }

    /** `1/x` probe: refuses exactly at 0, reciprocates elsewhere at 20-digit context. */
    private val reciprocal = ScalarProbe { x ->
        if (x.signum() == 0) null else BigDecimal.ONE.divide(x, MathContext(20))
    }

    @Test
    fun `x squared on minus two to two has 361 points, no breaks, and exact ends`() {
        val points = GraphSampler.sample(square, BigDecimal("-2"), BigDecimal("2"), maxJump = 4.0)

        assertEquals(361, GraphSampler.SAMPLES)
        assertEquals(GraphSampler.SAMPLES, points.size)
        assertTrue("no breaks in a smooth curve", points.none { it == null })
        assertEquals(PlotPoint(-2.0, 4.0), points.first())
        assertEquals(PlotPoint(2.0, 4.0), points.last())
        // The middle sample sits at x = 0 (within the step's 20-digit rounding), y ≈ 0.
        val middle = points[180]
        assertNotNull(middle)
        assertTrue("middle x ≈ 0: ${middle!!.x}", kotlin.math.abs(middle.x) < 1e-9)
        assertTrue("middle y ≈ 0: ${middle.y}", kotlin.math.abs(middle.y) < 1e-18)
    }

    @Test
    fun `one over x breaks straddling zero and no segment connects negative to positive`() {
        val points = GraphSampler.sample(reciprocal, BigDecimal("-2"), BigDecimal("2"), maxJump = 4.0)

        // The invariant the whole phase exists for: any two neighbours both drawn are within
        // the jump the caller allowed, so no drawn segment can leap across the pole.
        for (index in 0 until points.lastIndex) {
            val a = points[index]
            val b = points[index + 1]
            if (a != null && b != null) {
                assertTrue(
                    "neighbours $a -> $b jump by more than maxJump",
                    kotlin.math.abs(b.y - a.y) <= 4.0,
                )
                assertTrue(
                    "a segment connects $a to $b across the pole",
                    !(a.y < 0.0 && b.y > 0.0),
                )
            }
        }
        // And there really is a break between the last negative and the first positive sample.
        val lastNegative = points.indexOfLast { it != null && it.y < 0.0 }
        val firstYetPositive = points.indexOfFirst { it != null && it.y > 0.0 }
        assertTrue(lastNegative in 0 until firstYetPositive)
        assertTrue(
            "no break between the negative and positive branches",
            points.subList(lastNegative + 1, firstYetPositive).contains(null),
        )
    }

    @Test
    fun `a probe that always refuses samples to all breaks`() {
        val points = GraphSampler.sample(
            ScalarProbe { null },
            BigDecimal("-2"),
            BigDecimal("2"),
            maxJump = 4.0,
        )

        assertEquals(GraphSampler.SAMPLES, points.size)
        assertTrue(points.all { it == null })
    }

    @Test
    fun `autoYRange pads the sampled min and max by ten percent on each side`() {
        val range = GraphSampler.autoYRange(
            listOf(PlotPoint(0.0, 0.0), null, PlotPoint(1.0, 10.0), PlotPoint(2.0, 5.0)),
        )

        assertEquals(PlotRange(-1.0, 11.0), range)
    }

    @Test
    fun `autoYRange over a constant opens one unit each way so the flat line stays visible`() {
        val range = GraphSampler.autoYRange(listOf(PlotPoint(0.0, 5.0), PlotPoint(1.0, 5.0)))

        assertEquals(PlotRange(4.0, 6.0), range)
    }

    @Test
    fun `autoYRange over all breaks falls back to minus one to one`() {
        assertEquals(
            PlotRange(-1.0, 1.0),
            GraphSampler.autoYRange(listOf(null, null)),
        )
        assertEquals(PlotRange(-1.0, 1.0), GraphSampler.autoYRange(emptyList()))
    }

    @Test
    fun `parametric sampling pairs both coordinates and breaks where either one jumps`() {
        val identity = ScalarProbe { x -> x }
        val square = ScalarProbe { x -> x.multiply(x) }
        val curve = GraphSampler.sampleParametric(
            identity, square, BigDecimal("-1"), BigDecimal("1"), maxJump = 4.0,
        )
        assertEquals(GraphSampler.SAMPLES, curve.size)
        assertTrue(curve.none { it == null })
        assertEquals(PlotPoint(-1.0, 1.0), curve.first())
        assertEquals(PlotPoint(1.0, 1.0), curve.last())

        val step = ScalarProbe { x -> if (x.signum() < 0) BigDecimal("-10") else BigDecimal("10") }
        val torn = GraphSampler.sampleParametric(
            identity, step, BigDecimal("-1"), BigDecimal("1"), maxJump = 4.0,
        )
        for (index in 0 until torn.lastIndex) {
            val a = torn[index]
            val b = torn[index + 1]
            if (a != null && b != null) {
                val distance = kotlin.math.hypot(b.x - a.x, b.y - a.y)
                assertTrue("neighbours $a -> $b leap $distance across the tear", distance <= 4.0)
            }
        }
        assertTrue("a break straddles the tear", torn.contains(null))
    }

    @Test
    fun `autoRange pads values by ten percent, opens a constant by one unit, and falls back on empty`() {
        assertEquals(PlotRange(-1.0, 11.0), GraphSampler.autoRange(listOf(0.0, 10.0, 5.0)))
        assertEquals(PlotRange(4.0, 6.0), GraphSampler.autoRange(listOf(5.0, 5.0)))
        assertEquals(PlotRange(-1.0, 1.0), GraphSampler.autoRange(emptyList()))
    }

    @Test
    fun `nearest snaps an inspected x to the nearest stored non-null sample`() {
        val points = GraphSampler.sample(square, BigDecimal("-2"), BigDecimal("2"), maxJump = 4.0)

        val snapped = GraphSampler.nearest(points, 0.501)
        assertNotNull(snapped)
        // Sample spacing is 4/360 ≈ 0.0111; 0.501 is nearest the sample at x ≈ 0.5.
        assertTrue("snapped to ${snapped!!.x}", kotlin.math.abs(snapped.x - 0.5) < 0.006)
        assertTrue("its stored y: ${snapped.y}", kotlin.math.abs(snapped.y - 0.25) < 0.01)

        assertNull(GraphSampler.nearest(listOf(null, null), 0.0))
        assertNull(GraphSampler.nearest(emptyList(), 0.0))
    }

    @Test
    fun `nearestTo snaps by distance, so a circle's far side never wins a near tap`() {
        // Two samples share x≈0.99 (near the circle's right side, top and bottom);
        // a tap near the top one must name it, which x-only snapping cannot promise.
        val points = listOf(
            PlotPoint(0.99, 0.14),
            PlotPoint(0.99, -0.14),
            PlotPoint(-1.0, 0.0),
        )

        assertEquals(
            PlotPoint(0.99, 0.14),
            GraphSampler.nearestTo(points, PlotPoint(0.95, 0.20)),
        )
        assertNull(GraphSampler.nearestTo(listOf(null), PlotPoint(0.95, 0.20)))
        assertNull(GraphSampler.nearestTo(points, PlotPoint(Double.NaN, 0.0)))
    }
}
