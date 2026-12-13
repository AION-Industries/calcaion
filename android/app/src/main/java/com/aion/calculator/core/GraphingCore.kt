package com.aion.calculator.core

import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.Value
import com.aion.calculator.core.engine.bind
import com.aion.calculator.core.engine.errorOrNull
import com.aion.calculator.designsystem.graphing.PlotPoint
import com.aion.calculator.designsystem.graphing.PlotRange
import java.math.BigDecimal

/** Which of the graphing screen's fields a tap or a typed text is aimed at. */
internal enum class GraphingField { FIRST, SECOND, X_MIN, X_MAX }

/**
 * How the two equation fields are read. [FUNCTION] is the Phase 5 shape — `f(x)` and an
 * optional `g(x)` over the domain window. [PARAMETRIC] reads them as `x(t)` and `y(t)` over
 * the parameter window, which is how a circle, an ellipse or a heart gets drawn: shapes the
 * explicit form cannot reach at all.
 */
internal enum class GraphingMode { FUNCTION, PARAMETRIC }

/**
 * The graphing screen's whole state (Phase 5): up to two equations in `x` as typed text, the
 * domain ends as typed texts **initialised to the default window** — a blank end means the
 * same default again, so clearing a field widens back to `[-10, 10]` instead of stranding
 * the plot on a half-typed bound — and the focused field. Answers are derived on read.
 */
internal data class GraphingUiState(
    val firstText: String = "",
    val secondText: String = "",
    val xMinText: String = "-10",
    val xMaxText: String = "10",
    val focused: GraphingField = GraphingField.FIRST,
    val mode: GraphingMode = GraphingMode.FUNCTION,
)

/** What the graphing screen can be told, and nothing else. */
internal sealed interface GraphingAction {
    /** Typed or pasted text for a field, taken as-is — [GraphingCore.answers] judges it on read. */
    data class SetText(val field: GraphingField, val text: String) : GraphingAction

    /** A tap on a field card: focus moves there. */
    data class FocusField(val field: GraphingField) : GraphingAction

    /** The mode toggle: the same two texts, read as functions or as `x(t)`/`y(t)`. */
    data class SetMode(val mode: GraphingMode) : GraphingAction
}

/**
 * One row of the values table: a stored sample's own coordinates. In function mode [first] is
 * `f(x)` and [second] is `g(x)` where a second series was drawn; in parametric mode [first] is
 * the sample's y and [second] stays null. Values are the sampler's, decimated — never a
 * recomputation at rounder x.
 */
internal data class GraphingTableRow(
    val x: Double,
    val first: Double,
    val second: Double?,
)

/**
 * Everything the graphing screen can draw: both series as the sampler left them (breaks
 * included), the domain window, the shared auto y window, and the one refusal sentence when
 * the domain runs backwards or an equation is refused everywhere it was asked.
 *
 * **Silence while typing is not an error** — the SolverCore rule restated: a blank equation
 * simply contributes no series, beside an unset [refusal]. A refusal appears only once the
 * texts parse and the mathematics refuses: an inverted domain, or an equation the engine
 * rejects at every sample, named with the engine's own message.
 */
internal data class GraphingAnswers(
    val firstPoints: List<PlotPoint?>,
    val secondPoints: List<PlotPoint?>,
    val xRange: PlotRange,
    val yRange: PlotRange,
    val refusal: String?,
    val mode: GraphingMode,
    val tableRows: List<GraphingTableRow>,
)

/** The refusal sentences, as constants beside the answers so screen and tests pin one copy. */
internal const val GRAPHING_DOMAIN_REFUSAL =
    "The domain start must be less than the domain end"

internal const val GRAPHING_EXPRESSION_REFUSAL_PREFIX = "The expression was refused: "

/**
 * The graphing screen's engine work as one function of `(state, action)` plus a live sampling.
 *
 * **One [Engine] on the caller's own context, the [SolverCore] arrangement** — this core binds
 * `x` at every sample, and the context is this tool's alone, never the calculator's. The probe
 * is the engine re-asked per sample (D-P5-8), so `sin(x)` means here what it means in the
 * calculator, and a failed evaluation is a break in the series, never a substituted zero.
 *
 * ## The jump threshold is half the sampled height, and the spec's wording is why it is stated
 *
 * Spec §8.3 breaks a series where neighbours "jump by more than the viewport height". Taken
 * literally against the padded auto-range, `tan(x)` near its pole jumps by *just under* the
 * full height — the two enormous neighbours are themselves most of the span — so the wall
 * across the pole survives the rule written to catch it. The threshold here is **half the
 * combined sampled span**: one sample step (1/360 of the width) covering more than half the
 * plot's height is a pole crossing drawn as a wall, not a slope. Smooth steepness never comes
 * near it — `x³`'s largest step covers well under a hundredth of its span — so the half-height
 * rule only ever fires where the function genuinely tears.
 */
internal class GraphingCore(context: EvalContext) {

    private val engine = Engine(context)

    /**
     * The angle unit and the bound variable name are set **per answers() call, from the mode**:
     * function probes bind `x` in degrees (the calculator's own default, Phase 5's shipped
     * behaviour), parametric probes bind `t` in **radians** — the parameter-window convention
     * every parametric preset and textbook formula (`cos(t)`/`sin(t)` over `0…2π`) is written
     * in, stated on the screen beside the toggle rather than hidden. The other mode's variable
     * is unbound first, so a function text carried into parametric mode refuses as unbound
     * instead of silently reading the stale `x` the last function sample left behind.
     */
    private fun prepareMode(mode: GraphingMode) {
        when (mode) {
            GraphingMode.FUNCTION -> {
                engine.context.angleMode = AngleMode.DEGREES
                engine.context.removeBinding("t")
            }
            GraphingMode.PARAMETRIC -> {
                engine.context.angleMode = AngleMode.RADIANS
                engine.context.removeBinding("x")
            }
        }
    }

    fun reduce(state: GraphingUiState, action: GraphingAction): GraphingUiState = when (action) {
        is GraphingAction.SetMode -> state.copy(mode = action.mode)
        is GraphingAction.FocusField -> state.copy(focused = action.field)
        is GraphingAction.SetText -> when (action.field) {
            GraphingField.FIRST -> state.copy(firstText = action.text)
            GraphingField.SECOND -> state.copy(secondText = action.text)
            GraphingField.X_MIN -> state.copy(xMinText = action.text)
            GraphingField.X_MAX -> state.copy(xMaxText = action.text)
        }
    }

    /**
     * The live sampling over the current texts.
     *
     * Validation order is the Phase 4 pattern: a blank or half-typed domain end falls back to
     * the default window silently; a parsed domain that runs backwards (or off the drawable
     * number line entirely) refuses in one sentence and samples nothing; only then do the
     * equations probe, each through the engine, and an equation refused at every sample
     * refuses beside its series of breaks with the engine's message attached.
     */
    fun answers(state: GraphingUiState): GraphingAnswers {
        val xMin = state.xMinText.toBigDecimalOrNull() ?: DEFAULT_MIN
        val xMax = state.xMaxText.toBigDecimalOrNull() ?: DEFAULT_MAX
        val xMinDouble = xMin.toDouble()
        val xMaxDouble = xMax.toDouble()
        if (xMin >= xMax || !xMinDouble.isFinite() || !xMaxDouble.isFinite()) {
            return GraphingAnswers(
                firstPoints = emptyList(),
                secondPoints = emptyList(),
                xRange = FALLBACK_X_RANGE,
                yRange = FALLBACK_Y_RANGE,
                refusal = GRAPHING_DOMAIN_REFUSAL,
                mode = state.mode,
                tableRows = emptyList(),
            )
        }
        val xRange = PlotRange(xMinDouble, xMaxDouble)
        prepareMode(state.mode)
        return when (state.mode) {
            GraphingMode.FUNCTION -> functionAnswers(state, xMin, xMax, xRange)
            GraphingMode.PARAMETRIC -> parametricAnswers(state, xMin, xMax)
        }
    }

    /** The Phase 5 sampling: `f(x)` and optional `g(x)` over the domain window. */
    private fun functionAnswers(
        state: GraphingUiState,
        xMin: BigDecimal,
        xMax: BigDecimal,
        xRange: PlotRange,
    ): GraphingAnswers {
        var firstMessage: String? = null
        var secondMessage: String? = null
        val rawFirst = if (state.firstText.isBlank()) {
            emptyList()
        } else {
            GraphSampler.sampleRaw(probe(state.firstText) { firstMessage = it }, xMin, xMax)
        }
        val rawSecond = if (state.secondText.isBlank()) {
            emptyList()
        } else {
            GraphSampler.sampleRaw(probe(state.secondText) { secondMessage = it }, xMin, xMax)
        }

        val combined = rawFirst + rawSecond
        val yRange = GraphSampler.autoYRange(combined)
        val ys = combined.filterNotNull().map { it.y }
        val sampledSpan = if (ys.isEmpty()) 0.0 else ys.max() - ys.min()
        val maxJump = if (sampledSpan > 0.0) sampledSpan / 2.0 else 1.0

        val refusal = when {
            state.firstText.isNotBlank() && rawFirst.isNotEmpty() && rawFirst.all { it == null } ->
                GRAPHING_EXPRESSION_REFUSAL_PREFIX + (firstMessage ?: "the expression is not a number in x")
            state.secondText.isNotBlank() && rawSecond.isNotEmpty() && rawSecond.all { it == null } ->
                GRAPHING_EXPRESSION_REFUSAL_PREFIX + (secondMessage ?: "the expression is not a number in x")
            else -> null
        }

        return GraphingAnswers(
            firstPoints = GraphSampler.withJumpBreaks(rawFirst, maxJump),
            secondPoints = GraphSampler.withJumpBreaks(rawSecond, maxJump),
            xRange = xRange,
            yRange = yRange,
            refusal = refusal,
            mode = GraphingMode.FUNCTION,
            tableRows = tableRows(rawFirst, rawSecond, parametric = false),
        )
    }

    /**
     * The parametric sampling: `x(t)` and `y(t)` paired per sample over the parameter window.
     * Both axes auto-range from the drawn points — the window fields bound `t`, never x or y —
     * and a blank coordinate equation draws nothing, silently, as blank equations do.
     */
    private fun parametricAnswers(
        state: GraphingUiState,
        tMin: BigDecimal,
        tMax: BigDecimal,
    ): GraphingAnswers {
        if (state.firstText.isBlank() || state.secondText.isBlank()) {
            return GraphingAnswers(
                firstPoints = emptyList(),
                secondPoints = emptyList(),
                xRange = FALLBACK_Y_RANGE,
                yRange = FALLBACK_Y_RANGE,
                refusal = null,
                mode = GraphingMode.PARAMETRIC,
                tableRows = emptyList(),
            )
        }
        var xMessage: String? = null
        var yMessage: String? = null
        val raw = GraphSampler.sampleParametricRaw(
            probe(state.firstText, variable = "t") { xMessage = it },
            probe(state.secondText, variable = "t") { yMessage = it },
            tMin,
            tMax,
        )

        val drawn = raw.filterNotNull()
        val xSpan = if (drawn.isEmpty()) 0.0 else drawn.maxOf { it.x } - drawn.minOf { it.x }
        val ySpan = if (drawn.isEmpty()) 0.0 else drawn.maxOf { it.y } - drawn.minOf { it.y }
        val span = maxOf(xSpan, ySpan)
        val maxJump = if (span > 0.0) span / 2.0 else 1.0

        val refusal = if (raw.isNotEmpty() && raw.all { it == null }) {
            GRAPHING_EXPRESSION_REFUSAL_PREFIX +
                (xMessage ?: yMessage ?: "the expression is not a number in t")
        } else {
            null
        }

        return GraphingAnswers(
            firstPoints = GraphSampler.withDistanceBreaks(raw, maxJump),
            secondPoints = emptyList(),
            xRange = GraphSampler.autoRange(drawn.map { it.x }),
            yRange = GraphSampler.autoYRange(raw),
            refusal = refusal,
            mode = GraphingMode.PARAMETRIC,
            tableRows = tableRows(raw, emptyList(), parametric = true),
        )
    }

    /**
     * Every [TABLE_STEP]-th stored sample, paired by sample index — the values table. Built
     * from the raw probes (before break insertion can misalign the two series' lists), so a
     * row's numbers are samples the sampler actually produced, at the domain's own spacing.
     */
    private fun tableRows(
        firstRaw: List<PlotPoint?>,
        secondRaw: List<PlotPoint?>,
        parametric: Boolean,
    ): List<GraphingTableRow> {
        if (firstRaw.isEmpty()) return emptyList()
        return (0 until firstRaw.size step TABLE_STEP).mapNotNull { index ->
            val point = firstRaw[index] ?: return@mapNotNull null
            GraphingTableRow(
                x = point.x,
                first = point.y,
                second = if (parametric) null else secondRaw.getOrNull(index)?.y,
            )
        }
    }

    /**
     * The engine as a [ScalarProbe] over one typed expression, **the SolverCore arrangement
     * restated**: bind `x`, evaluate, scalar-or-null — and every refusal's engine message is
     * reported to [onRefusal] as it happens, so the last one can name an all-refused series.
     */
    private fun probe(
        expression: String,
        variable: String = "x",
        onRefusal: (String) -> Unit,
    ): ScalarProbe = ScalarProbe { x ->
        engine.bind(variable, x)
        val result = engine.evaluate(expression)
        val scalar = result.getOrNull() as? Value.Scalar
        when {
            scalar != null -> scalar.value
            else -> {
                onRefusal(
                    result.errorOrNull()?.message ?: "the expression is not a number in $variable",
                )
                null
            }
        }
    }

    private companion object {
        /** The default domain ends a blank (or half-typed) field falls back to. */
        val DEFAULT_MIN: BigDecimal = BigDecimal("-10")
        val DEFAULT_MAX: BigDecimal = BigDecimal("10")

        /** The windows an inverted domain draws while it refuses — axes, and nothing claimed. */
        val FALLBACK_X_RANGE = PlotRange(-10.0, 10.0)
        val FALLBACK_Y_RANGE = PlotRange(-1.0, 1.0)

        /** The values table decimates the 361 samples by this step — eleven rows, ends included. */
        const val TABLE_STEP = 36
    }
}
