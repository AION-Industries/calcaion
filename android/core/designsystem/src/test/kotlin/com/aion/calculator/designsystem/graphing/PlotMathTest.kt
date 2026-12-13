package com.aion.calculator.designsystem.graphing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PlotMathTest {

    private val transform = PlotTransform(
        xRange = PlotRange(-10.0, 10.0),
        yRange = PlotRange(-5.0, 5.0),
        widthPx = 400f,
        heightPx = 300f,
        paddingPx = 40f,
    )

    private fun assertTicks(expected: List<Double>, actual: List<Double>) {
        assertEquals("tick count", expected.size, actual.size)
        for ((want, got) in expected.zip(actual)) {
            assertEquals("tick $want vs $got", want, got, 1e-9)
        }
    }

    @Test
    fun `transform round-trips at corners and centre`() {
        for (x in listOf(-10.0, 0.0, 10.0, 3.25)) {
            assertEquals(x, transform.pxToX(transform.xToPx(x)), 1e-9)
        }
        for (y in listOf(-5.0, 0.0, 5.0, -1.5)) {
            assertEquals(y, transform.pxToY(transform.yToPx(y)), 1e-9)
        }
    }

    @Test
    fun `y is inverted so the maximum sits at the smallest pixel`() {
        assertEquals(40f, transform.yToPx(5.0), 1e-4f)
        assertEquals(260f, transform.yToPx(-5.0), 1e-4f)
        assertTrue(transform.yToPx(5.0) < transform.yToPx(-5.0))
        assertEquals(40f, transform.xToPx(-10.0), 1e-4f)
        assertEquals(360f, transform.xToPx(10.0), 1e-4f)
    }

    @Test
    fun `ticks for zero to ten are the even ladder`() {
        assertTicks(listOf(0.0, 2.0, 4.0, 6.0, 8.0, 10.0), NiceTicks.ticks(PlotRange(0.0, 10.0), 6))
    }

    @Test
    fun `ticks inside a straddling range land on the ladder only`() {
        // Endpoints -3.7 and 8.2 are not on the step-2 ladder and must not appear.
        assertTicks(listOf(-2.0, 0.0, 2.0, 4.0, 6.0, 8.0), NiceTicks.ticks(PlotRange(-3.7, 8.2), 6))
    }

    @Test
    fun `ticks scale down to thousandths`() {
        val ticks = NiceTicks.ticks(PlotRange(0.001, 0.009), 6)
        assertEquals(9, ticks.size)
        assertEquals(0.001, ticks.first(), 1e-12)
        assertEquals(0.009, ticks.last(), 1e-12)
        for ((a, b) in ticks.zipWithNext()) {
            assertEquals(0.001, b - a, 1e-12)
        }
    }

    @Test
    fun `a degenerate range yields its single value as the only tick`() {
        assertTicks(listOf(5.0), NiceTicks.ticks(PlotRange(5.0, 5.0), 6))
    }

    @Test
    fun `range span contains union and padding are what they claim`() {
        val range = PlotRange(0.0, 10.0)
        assertEquals(10.0, range.span, 1e-12)
        assertTrue(range.contains(0.0))
        assertTrue(range.contains(10.0))
        assertTrue(range.contains(5.0))
        assertTrue(!range.contains(10.5))
        assertEquals(PlotRange(-2.0, 10.0), range.union(PlotRange(-2.0, 4.0)))
        val padded = range.padded(0.1)
        assertEquals(-1.0, padded.min, 1e-12)
        assertEquals(11.0, padded.max, 1e-12)
        assertEquals(12.0, padded.span, 1e-12)
    }

    @Test
    fun `an inverted range is refused at construction`() {
        try {
            PlotRange(10.0, 0.0)
            fail("an inverted range must not construct")
        } catch (expected: IllegalArgumentException) {
            // The refusal is the assertion.
        }
    }

    @Test
    fun `zoom keeps the focus point at its relative position`() {
        val state = PlotViewportState(PlotRange(0.0, 10.0), PlotRange(0.0, 10.0))
        val zoomed = state.zoomBy(2.0, focusX = 3.0, focusY = 7.0)
        assertEquals(5.0, zoomed.xRange.span, 1e-12)
        assertEquals(1.5, zoomed.xRange.min, 1e-12)
        assertEquals(6.5, zoomed.xRange.max, 1e-12)
        assertEquals(3.5, zoomed.yRange.min, 1e-12)
        assertEquals(8.5, zoomed.yRange.max, 1e-12)
        // The focus keeps its 30% / 70% place inside the window, which is what
        // "the graph stays under the fingers" means in numbers.
        assertEquals(0.3, (3.0 - zoomed.xRange.min) / zoomed.xRange.span, 1e-12)
        assertEquals(0.7, (7.0 - zoomed.yRange.min) / zoomed.yRange.span, 1e-12)
        // The pre-zoom state is untouched: viewport ops are pure.
        assertEquals(PlotRange(0.0, 10.0), state.xRange)
    }

    @Test
    fun `zoom never shrinks below the minimum span`() {
        val state = PlotViewportState(PlotRange(0.0, 10.0), PlotRange(0.0, 10.0))
        val zoomed = state.zoomBy(1e12, focusX = 5.0, focusY = 5.0)
        assertTrue(zoomed.xRange.span >= PlotViewportState.MIN_SPAN)
        assertTrue(zoomed.xRange.span < PlotViewportState.MIN_SPAN * 1.1)
        assertTrue(zoomed.xRange.contains(5.0))
    }

    @Test
    fun `a non-positive zoom factor is refused`() {
        val state = PlotViewportState(PlotRange(0.0, 10.0), PlotRange(0.0, 10.0))
        try {
            state.zoomBy(0.0, focusX = 5.0, focusY = 5.0)
            fail("a zero zoom factor must not divide")
        } catch (expected: IllegalArgumentException) {
            // The refusal is the assertion.
        }
    }

    @Test
    fun `pan translates the window and reset returns to the opening ranges`() {
        val state = PlotViewportState(PlotRange(0.0, 10.0), PlotRange(-5.0, 5.0))
        val panned = state.panBy(dxData = 2.0, dyData = -1.0)
        assertEquals(PlotRange(2.0, 12.0), panned.xRange)
        assertEquals(PlotRange(-6.0, 4.0), panned.yRange)
        assertEquals(PlotRange(0.0, 10.0), panned.reset().xRange)
        assertEquals(PlotRange(-5.0, 5.0), panned.reset().yRange)
    }
}
