package com.aion.calculator.designsystem.graphing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionTypeScale
import kotlin.math.ceil

/**
 * How one series is stroked, **stated by the caller in its own tokens and invented nowhere here.**
 *
 * The library takes a stroke [color] rather than choosing one because the accent that means
 * "first function" is a screen-level decision (Task 12's graphing screen pairs it against the
 * theme's accent), and a reusable plot that carried its own palette would be a second answer
 * to what the app's first-function colour is. [strokeWidth] and [markerRadius] are **dp**,
 * converted at draw time, so a caller stating `2f` means two density-independent pixels on
 * every device rather than two physical ones on whichever density happens to render it.
 * `markerRadius == 0f` (the default) means no markers: at 361 samples a marker per sample is
 * a filled band, not an emphasis, so markers are an opt-in for sparse series.
 */
data class PlotSeriesStyle(
    val color: Color,
    val strokeWidth: Float = 2f,
    val markerRadius: Float = 0f,
)

/**
 * One polyline and its stroke, **with `null` points as the breaks.**
 *
 * A `null` entry means "no value at this x" — the sampler refused there, or the curve jumped
 * too far between neighbours to be drawn honestly — and the polyline **stops** at a break and
 * **resumes** after it, never bridging across. Bridging is the drawn lie Phase 5 exists to
 * prevent: `1/x` across its pole would connect a deep negative to a deep positive with one
 * segment spanning the viewport, asserting values the function never takes. Breaks are data
 * (`null` in the list), not a drawing mode the caller toggles, so a series cannot silently
 * choose to bridge.
 */
data class PlotSeries(
    val points: List<PlotPoint?>,
    val style: PlotSeriesStyle,
)

/**
 * One axis's furniture: **gridlines, tick labels, and an optional title.**
 *
 * [label] is the axis title (`x`, `f(x)`) — drawn centred under the x tick labels for the
 * horizontal axis, and at the plot's top-left for the vertical one, where a rotated title
 * would spend the very padding the tick labels need. Both axes draw their hairline (the left
 * and bottom plot edges) regardless of these flags: an axis with no grid and no labels is
 * still an axis, and the flags govern only the decoration hung on it.
 */
data class AxisConfig(
    val showGrid: Boolean = true,
    val showLabels: Boolean = true,
    val label: String? = null,
)

/**
 * The live viewport, **snapshot state a composable can hold across recompositions.**
 *
 * [PlotViewportState] (Task 8) is the pure math — immutable in, immutable out — and this holder
 * is its remembered twin: two snapshot-backed range vars that a gesture writes and [reset]
 * restores to the ranges the holder opened on. A caller passes one in to own the viewport
 * (Task 12 recreates it per expression and calls [reset] from its reset-view button); a caller
 * that passes none gets an internal one from [rememberPlotViewportState], recreated when the
 * `xRange`/`yRange` parameters change — which is the auto-range case, where a fresh viewport
 * is the point.
 */
class PlotViewportStateHolder(x: PlotRange, y: PlotRange) {

    private val initialX: PlotRange = x
    private val initialY: PlotRange = y

    /** The x window currently shown. Written by gestures; read by the draw. */
    var xRange: PlotRange by mutableStateOf(x)

    /** The y window currently shown. Written by gestures; read by the draw. */
    var yRange: PlotRange by mutableStateOf(y)

    /** Back to the ranges this holder opened on. */
    fun reset() {
        xRange = initialX
        yRange = initialY
    }
}

/**
 * A remembered [PlotViewportStateHolder] opening on ([initialX], [initialY]).
 *
 * Keyed on both ranges, so a caller whose auto-range produces new initial bounds gets a fresh
 * holder — the pan state of the previous graph must not survive into the next one's axes.
 */
@Composable
fun rememberPlotViewportState(initialX: PlotRange, initialY: PlotRange): PlotViewportStateHolder =
    remember(initialX, initialY) { PlotViewportStateHolder(initialX, initialY) }

/**
 * An axis-based plot: **grid, ticks, labelled axes, breaking polylines, and a viewport the
 * fingers can move** — drawn from design-system tokens and knowing nothing about expressions.
 *
 * ## What it draws, in tokens
 *
 * Gridlines at [NiceTicks] positions in `bgMatteHairline`, axis hairlines in `textTertiary`,
 * tick labels and titles in the caption face (`displayText` over `AionTypeScale.caption`,
 * coloured `textSecondary`), series in the caller's own [PlotSeriesStyle.color]. The
 * background is **transparent**: the caller supplies the matte card it sits on, because a
 * library that painted its own background would be a second surface decision competing with
 * the screen's. Series and crosshair are clipped to the plot area — a curve leaving the
 * viewport is cut at the axis, not drawn over the labels.
 *
 * ## Padding is uniform, sized by the widest label either axis needs
 *
 * [PlotTransform] takes one padding for all four sides (Task 8's contract), so the left band
 * the y labels need and the bottom band the x labels and titles need become the padding
 * everywhere, right and top included. That wastes the right margin on a typical graph and is
 * stated rather than hidden: asymmetric padding would need a second transform contract, and
 * re-opening Task 8's tested math for one screen's margin was the larger change. The width is
 * quantized to an 8dp grid so a label crossing a decade boundary re-pads rarely, and never
 * mid-gesture by more than the quantum — the gesture handlers read the padding through
 * `rememberUpdatedState`, so a re-pad cannot restart a detector under the fingers.
 *
 * ## Gestures: pinch zooms, one finger pans, tap and long-press inspect
 *
 * Pinch zoom and one-finger pan go through [PlotViewportState]'s pure ops, which is what
 * makes the holder a pair of range vars rather than a gesture-shaped state machine: the
 * content **follows the fingers** (a rightward drag moves the curve right, so the window
 * translates left — the sign is derived once, in the detector). Inspection is a **tap**, or a
 * **long-press drag** to scrub — long-press rather than plain drag because one-finger drag
 * already means pan, and a scrub that fought the pan would be two gestures claiming one
 * finger. Inspection reports the **inverse-transformed point** under the finger and draws a
 * crosshair there; what the number *means* (Task 12 snaps it to the nearest stored sample
 * rather than re-evaluating) is the caller's decision, stated in its KDoc, not this library's
 * to re-decide per call site.
 *
 * A canvas too small for its own padding draws nothing rather than throwing:
 * [PlotTransform] refuses a non-positive plot area at construction, and a library that crashed
 * a preview at zero size would be unusable in exactly the places it gets composed first.
 */
@Composable
fun CartesianPlot(
    series: List<PlotSeries>,
    xRange: PlotRange,
    yRange: PlotRange,
    modifier: Modifier = Modifier,
    xAxis: AxisConfig = AxisConfig(),
    yAxis: AxisConfig = AxisConfig(),
    tickLabel: (Double) -> String = { it.toString() },
    onInspect: ((PlotPoint) -> Unit)? = null,
    viewportState: PlotViewportStateHolder? = null,
) {
    val colors = AionTheme.colors
    val typography = AionTheme.typography
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val holder = viewportState ?: rememberPlotViewportState(xRange, yRange)
    val shownX = holder.xRange
    val shownY = holder.yRange

    var inspected by remember(series) { mutableStateOf<PlotPoint?>(null) }

    val labelStyle = remember(typography, colors.textSecondary) {
        typography.caption.copy(color = colors.textSecondary)
    }
    val xTicks = remember(shownX) { NiceTicks.ticks(shownX) }
    val yTicks = remember(shownY) { NiceTicks.ticks(shownY) }
    val xLabels = remember(xTicks, tickLabel, labelStyle, xAxis.showLabels) {
        if (xAxis.showLabels) {
            xTicks.map { tick ->
                measurer.measure(typography.displayText(tickLabel(tick), AionTypeScale.caption), labelStyle)
            }
        } else {
            emptyList()
        }
    }
    val yLabels = remember(yTicks, tickLabel, labelStyle, yAxis.showLabels) {
        if (yAxis.showLabels) {
            yTicks.map { tick ->
                measurer.measure(typography.displayText(tickLabel(tick), AionTypeScale.caption), labelStyle)
            }
        } else {
            emptyList()
        }
    }
    val xTitle = remember(xAxis.label, labelStyle) {
        xAxis.label?.let { measurer.measure(typography.displayText(it, AionTypeScale.caption), labelStyle) }
    }
    val yTitle = remember(yAxis.label, labelStyle) {
        yAxis.label?.let { measurer.measure(typography.displayText(it, AionTypeScale.caption), labelStyle) }
    }

    // **Uniform padding, sized by the widest need and quantized to 8dp.** See the class KDoc:
    // the padding a transform can state is one number, so the left band (y labels), the bottom
    // band (x labels + title) and the top band (y title) each bid for it, the largest bid wins,
    // and quantization keeps a decade-crossing label from re-padding on every pan frame.
    val gapPx = with(density) { 8.dp.toPx() }
    val quantumPx = with(density) { 8.dp.toPx() }
    val minPaddingPx = with(density) { 16.dp.toPx() }
    val labelHeightPx = (yLabels.firstOrNull()?.size?.height ?: xLabels.firstOrNull()?.size?.height)
        ?.toFloat() ?: with(density) { 16.dp.toPx() }
    val widestYLabelPx = yLabels.maxOfOrNull { it.size.width }?.toFloat() ?: 0f
    val leftNeededPx = if (yAxis.showLabels) widestYLabelPx + gapPx else 0f
    val bottomNeededPx = when {
        xAxis.showLabels && xTitle != null -> labelHeightPx * 2f + gapPx * 2f
        xAxis.showLabels -> labelHeightPx + gapPx
        xTitle != null -> labelHeightPx + gapPx
        else -> 0f
    }
    val topNeededPx = if (yTitle != null) labelHeightPx + gapPx else 0f
    val rawPaddingPx = maxOf(leftNeededPx, bottomNeededPx, topNeededPx, minPaddingPx)
    val paddingPx = ceil(rawPaddingPx / quantumPx) * quantumPx

    val paddingState = rememberUpdatedState(paddingPx)
    val onInspectState = rememberUpdatedState(onInspect)

    // **One inspection path for tap and scrub alike.** The pointer is inverse-transformed
    // through the CURRENT holder ranges at event time — never a transform captured at
    // composition time — so a scrub that straddles a pan still reports where the finger is.
    val inspectAt: (Offset, IntSize) -> Unit = { offset, canvasSize ->
        val pad = paddingState.value
        if (canvasSize.width > 2 * pad && canvasSize.height > 2 * pad) {
            val transform = PlotTransform(
                holder.xRange,
                holder.yRange,
                canvasSize.width.toFloat(),
                canvasSize.height.toFloat(),
                pad,
            )
            val point = PlotPoint(transform.pxToX(offset.x), transform.pxToY(offset.y))
            inspected = point
            onInspectState.value?.invoke(point)
        }
    }

    Canvas(
        modifier = modifier
            .pointerInput(holder) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val pad = paddingState.value
                    if (size.width <= 2 * pad || size.height <= 2 * pad) return@detectTransformGestures
                    val transform = PlotTransform(
                        holder.xRange,
                        holder.yRange,
                        size.width.toFloat(),
                        size.height.toFloat(),
                        pad,
                    )
                    val focusX = transform.pxToX(centroid.x)
                    val focusY = transform.pxToY(centroid.y)
                    var next = PlotViewportState(holder.xRange, holder.yRange)
                    if (zoom != 1f) {
                        next = next.zoomBy(zoom.toDouble(), focusX, focusY)
                    }
                    // **The window moves against the fingers so the content follows them.**
                    // A rightward pan must shift the curve right on screen, which means the
                    // x window translates left; a downward pan (positive pixel dy) must move
                    // the curve down, which — y being inverted — means the y window translates
                    // UP in data. Deltas are taken from the pre-event spans, over the plot
                    // area's pixel span, matching the transform the draw just used.
                    val plotWidthPx = (size.width - 2 * pad).toDouble()
                    val plotHeightPx = (size.height - 2 * pad).toDouble()
                    val dxWindow = -pan.x.toDouble() * (holder.xRange.span / plotWidthPx)
                    val dyWindow = pan.y.toDouble() * (holder.yRange.span / plotHeightPx)
                    next = next.panBy(dxWindow, dyWindow)
                    holder.xRange = next.xRange
                    holder.yRange = next.yRange
                }
            }
            .pointerInput(holder) {
                detectTapGestures(
                    onTap = { offset -> inspectAt(offset, size) },
                )
            }
            .pointerInput(holder) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { start -> inspectAt(start, size) },
                    onDrag = { change, _ ->
                        change.consume()
                        inspectAt(change.position, size)
                    },
                )
            },
    ) {
        val pad = paddingPx
        if (size.width <= 2 * pad || size.height <= 2 * pad) return@Canvas
        val transform = PlotTransform(shownX, shownY, size.width, size.height, pad)
        val hairlinePx = 1.dp.toPx()

        if (xAxis.showGrid) {
            for (tick in xTicks) {
                val px = transform.xToPx(tick)
                drawLine(colors.bgMatteHairline, Offset(px, pad), Offset(px, size.height - pad), hairlinePx)
            }
        }
        if (yAxis.showGrid) {
            for (tick in yTicks) {
                val py = transform.yToPx(tick)
                drawLine(colors.bgMatteHairline, Offset(pad, py), Offset(size.width - pad, py), hairlinePx)
            }
        }
        // The L of the two axes: left edge and bottom edge of the plot area.
        drawLine(colors.textTertiary, Offset(pad, pad), Offset(pad, size.height - pad), hairlinePx)
        drawLine(colors.textTertiary, Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad), hairlinePx)

        if (yAxis.showLabels) {
            yTicks.forEachIndexed { index, tick ->
                val layout = yLabels[index]
                drawText(
                    layout,
                    topLeft = Offset(
                        pad - gapPx - layout.size.width,
                        transform.yToPx(tick) - layout.size.height / 2f,
                    ),
                )
            }
        }
        if (xAxis.showLabels) {
            xTicks.forEachIndexed { index, tick ->
                val layout = xLabels[index]
                // **Edge labels are slid inside the canvas rather than clipped by it.** A tick
                // at the axis end labels a half-width of text past the plot edge; centring it
                // there would draw half a number outside the composable.
                val left = (transform.xToPx(tick) - layout.size.width / 2f)
                    .coerceIn(0f, maxOf(0f, size.width - layout.size.width))
                drawText(layout, topLeft = Offset(left, size.height - pad + gapPx))
            }
        }
        xTitle?.let { layout ->
            val titleTop = size.height - pad + gapPx + if (xAxis.showLabels) labelHeightPx + gapPx else 0f
            drawText(
                layout,
                topLeft = Offset((size.width - layout.size.width) / 2f, titleTop),
            )
        }
        yTitle?.let { layout ->
            drawText(layout, topLeft = Offset(gapPx, gapPx))
        }

        withTransform({
            clipRect(pad, pad, size.width - pad, size.height - pad)
        }) {
            for (oneSeries in series) {
                val path = Path()
                var penDown = false
                for (point in oneSeries.points) {
                    if (point == null) {
                        // **The break: pen up, and the next value starts a new sub-path.**
                        // Nothing connects across a null — that refusal is the library's
                        // whole reason to exist beside a naive `drawPoints`.
                        penDown = false
                        continue
                    }
                    val px = transform.xToPx(point.x)
                    val py = transform.yToPx(point.y)
                    if (penDown) path.lineTo(px, py) else path.moveTo(px, py)
                    penDown = true
                }
                drawPath(
                    path,
                    oneSeries.style.color,
                    style = Stroke(
                        width = oneSeries.style.strokeWidth.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                if (oneSeries.style.markerRadius > 0f) {
                    val radiusPx = oneSeries.style.markerRadius.dp.toPx()
                    for (point in oneSeries.points) {
                        if (point == null) continue
                        drawCircle(
                            oneSeries.style.color,
                            radius = radiusPx,
                            center = Offset(transform.xToPx(point.x), transform.yToPx(point.y)),
                        )
                    }
                }
            }
            inspected?.let { point ->
                val px = transform.xToPx(point.x)
                val py = transform.yToPx(point.y)
                drawLine(
                    colors.textSecondary,
                    Offset(px, pad),
                    Offset(px, size.height - pad),
                    hairlinePx,
                )
                drawLine(
                    colors.textSecondary,
                    Offset(pad, py),
                    Offset(size.width - pad, py),
                    hairlinePx,
                )
                drawCircle(
                    colors.textSecondary,
                    radius = 3.dp.toPx(),
                    center = Offset(px, py),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
    }
}
