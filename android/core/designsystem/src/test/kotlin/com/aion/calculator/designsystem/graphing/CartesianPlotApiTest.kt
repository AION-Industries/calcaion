package com.aion.calculator.designsystem.graphing

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The compile-level API pin for `CartesianPlot` (Task 9, per the pre-flight ruling): this test
 * references the library's public types directly, so its RED is "the types do not exist" and its
 * GREEN is "a caller can state a series, an axis and a viewport exactly as Task 12 will". It
 * asserts no drawing — there is no ui-test in this module, and pretending a JVM test saw pixels
 * would be the dishonest version of coverage.
 */
class CartesianPlotApiTest {

    @Test
    fun `a series style carries the caller's colour and widths`() {
        val style = PlotSeriesStyle(color = Color.Red, strokeWidth = 3f, markerRadius = 2f)
        assertEquals(Color.Red, style.color)
        assertEquals(3f, style.strokeWidth, 0f)
        assertEquals(2f, style.markerRadius, 0f)
        val defaults = PlotSeriesStyle(color = Color.Blue)
        assertEquals(2f, defaults.strokeWidth, 0f)
        assertEquals(0f, defaults.markerRadius, 0f)
    }

    @Test
    fun `a series keeps its null breaks in order`() {
        val style = PlotSeriesStyle(color = Color.Red)
        val series = PlotSeries(
            points = listOf(PlotPoint(0.0, 0.0), null, PlotPoint(1.0, 1.0)),
            style = style,
        )
        assertEquals(3, series.points.size)
        assertNull(series.points[1])
        assertEquals(PlotPoint(1.0, 1.0), series.points[2])
        assertEquals(style, series.style)
    }

    @Test
    fun `axis config defaults to grid and labels with no title`() {
        val axis = AxisConfig()
        assertTrue(axis.showGrid)
        assertTrue(axis.showLabels)
        assertNull(axis.label)
        val titled = AxisConfig(showGrid = false, showLabels = true, label = "x")
        assertEquals("x", titled.label)
    }

    @Test
    fun `the viewport holder opens on its ranges and resets to them`() {
        val holder = PlotViewportStateHolder(PlotRange(0.0, 1.0), PlotRange(-1.0, 1.0))
        assertEquals(PlotRange(0.0, 1.0), holder.xRange)
        assertEquals(PlotRange(-1.0, 1.0), holder.yRange)
        holder.xRange = PlotRange(2.0, 3.0)
        holder.yRange = PlotRange(2.0, 3.0)
        holder.reset()
        assertEquals(PlotRange(0.0, 1.0), holder.xRange)
        assertEquals(PlotRange(-1.0, 1.0), holder.yRange)
    }
}
