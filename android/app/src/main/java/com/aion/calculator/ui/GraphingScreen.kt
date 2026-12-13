package com.aion.calculator.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor as SolidCursorBrush
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.GraphSampler
import com.aion.calculator.core.GraphingAction
import com.aion.calculator.core.GraphingField
import com.aion.calculator.core.GraphingMode
import com.aion.calculator.core.GraphingTableRow
import com.aion.calculator.core.convertActionFor
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.designsystem.components.ConverterKeypadSheet
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.graphing.AxisConfig
import com.aion.calculator.designsystem.graphing.PlotPoint
import com.aion.calculator.designsystem.graphing.CartesianPlot
import com.aion.calculator.designsystem.graphing.PlotRange
import com.aion.calculator.designsystem.graphing.PlotSeries
import com.aion.calculator.designsystem.graphing.PlotSeriesStyle
import com.aion.calculator.designsystem.graphing.PlotViewportStateHolder
import com.aion.calculator.designsystem.graphing.rememberPlotViewportState
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.di.LocalAppContainer
import com.aion.calculator.settings.AppSettings
import java.math.BigDecimal

/** The screen's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val GRAPHING_TITLE = "Graphing"

/** The equation fields' captions: the primary curve, and the optional second. */
private const val FIRST_LABEL = "First equation f(x)"
private const val SECOND_LABEL = "Second equation g(x) — optional"

/** The placeholders inside the empty equation fields: worked shapes, not requirements. */
private const val FIRST_PLACEHOLDER = "x^2"
private const val SECOND_PLACEHOLDER = "sin(x)"

/** The domain fields' captions: blank means the default window's end, as the KDoc states. */
private const val FIELD_X_MIN_LABEL = "Domain start"
private const val FIELD_X_MAX_LABEL = "Domain end"

/** The mode toggle's two choices: functions of x, or a parametric pair in t. */
private const val MODE_FUNCTION_LABEL = "Function"
private const val MODE_PARAMETRIC_LABEL = "Parametric"

/** The parametric fields' captions and placeholders: coordinates, not functions. */
private const val PARAM_FIRST_LABEL = "x(t)"
private const val PARAM_SECOND_LABEL = "y(t)"
private const val PARAM_FIRST_PLACEHOLDER = "cos(t)"
private const val PARAM_SECOND_PLACEHOLDER = "sin(t)"
private const val FIELD_T_MIN_LABEL = "Parameter start"
private const val FIELD_T_MAX_LABEL = "Parameter end"

/** The presets row's caption and the values table's title. */
private const val TRY_LABEL = "Try one:"
private const val TABLE_TITLE = "Values"

/**
 * The parametric mode's stated convention, beside the toggle it qualifies: the parameter is an
 * angle-shaped variable, so its trig is radians and `0…2π` is one full turn — the window every
 * preset below restates. Hidden conventions read as bugs; this one is on the screen.
 */
private const val PARAMETRIC_RADIAN_HINT = "t in radians: 0 to 2π is one full turn"

/** The values table's header lines, one per mode shape the table can take. */
private const val TABLE_HEADER_FUNCTION = "x · f(x)"
private const val TABLE_HEADER_FUNCTION_SECOND = "x · f(x) · g(x)"
private const val TABLE_HEADER_PARAMETRIC = "x(t) · y(t)"

/** The readout line before any point is tapped: what a tap will report, said plainly. */
private const val READOUT_HINT = "Tap the plot to read a point — snapped to the nearest sample"

/** The way back to the opening window after a pan or pinch. */
private const val RESET_VIEW_LABEL = "Reset view"

/** The placeholder drawn for a domain value that is still empty (blank = the default end). */
private const val GRAPHING_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the number-theory fields use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards and the plot card share the matte preview's eighteen-dp corners. */
private val GRAPHING_CARD_RADIUS = 18.dp

/** The plot's height inside the page's scroll: a square-ish window a thumb can pinch. */
private val PLOT_HEIGHT = 320.dp

/**
 * One tap-to-try preset. A null field leaves the corresponding text alone — a function preset
 * never clears a second equation the user typed; a parametric preset restates all four texts,
 * window included, because a heart over `[-10, 10]` is not a heart.
 */
private data class GraphingPreset(
    val label: String,
    val first: String,
    val second: String? = null,
    val min: String? = null,
    val max: String? = null,
)

/** Function-mode presets: worked shapes, the pole-break included on purpose (`1/x`). */
private val FUNCTION_PRESETS = listOf(
    GraphingPreset(label = "x^2", first = "x^2"),
    GraphingPreset(label = "sin(x)", first = "sin(x)"),
    GraphingPreset(label = "1/x", first = "1/x"),
    GraphingPreset(label = "e^x", first = "e^x"),
)

/** Parametric presets: the shapes the explicit form cannot draw, over `t ∈ [0, 2π]`. */
private val PARAMETRIC_PRESETS = listOf(
    GraphingPreset("Circle", "cos(t)", "sin(t)", "0", "6.28318530718"),
    GraphingPreset("Ellipse", "2*cos(t)", "sin(t)", "0", "6.28318530718"),
    GraphingPreset(
        "Heart",
        "16*sin(t)^3",
        "13*cos(t)-5*cos(2*t)-2*cos(3*t)-cos(4*t)",
        "0",
        "6.28318530718",
    ),
    GraphingPreset("Lissajous", "sin(3*t)", "sin(2*t)", "0", "6.28318530718"),
)

/**
 * The graphing screen: two typed equations in `x`, a domain window, and the design-system
 * plot over the core's samples (Phase 5, D-P5-8).
 *
 * ## Matte, aurora-backed, and typed like its sibling screens
 *
 * **The screen sits on the accent aurora** and its own surfaces are ordinary opaque raised
 * cards; the plot card inside them is transparent by the library's contract, so the card
 * here is the surface and the plot draws on it. The equations are **typed** — the solver
 * screen's arrangement. The domain ends are numbers: **tapping one focuses it and opens the
 * converter sheet**, dispatched through the converter's own dispatch table, with the back
 * handler, tab-bar report and dispose reset the keypad screens all share.
 *
 * ## The plot keeps the last good series while an equation refuses
 *
 * Spec §9's row for this screen: *"inline refusal under the field; plot keeps the last good
 * series."* So the drawn series is the core's current one while it holds any drawn point,
 * and the last series that did while the current equation is refused at every sample — the
 * refusal sentence says so beside it, rather than the plot silently emptying mid-keystroke.
 * Clearing the field to blank is deliberate instead: no equation, no series.
 *
 * ## The readout reports a stored sample, never a recomputation
 *
 * The library inverse-transforms the finger and reports that point; this screen **snaps it
 * to the nearest drawn sample** through [GraphSampler.nearest] and reports that sample's own
 * coordinates — the same numbers the polyline was drawn from, at the sample spacing's
 * granularity (361 across the domain). The crosshair the library draws stays where the
 * finger tapped; the readout line names the sample it snapped to.
 */
@Composable
internal fun GraphingScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val graphing = LocalAppContainer.current.graphingCore
    val viewModel: GraphingViewModel = viewModel(
        factory = remember(graphing) { GraphingViewModel.factory(graphing) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = graphing.answers(state)
    val view = LocalView.current

    var sheetOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(sheetOpen) {
        onNumericSheetVisibilityChanged(sheetOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onNumericSheetVisibilityChanged(false) }
    }
    BackHandler(enabled = sheetOpen) { sheetOpen = false }

    val onKey: (KeySpec) -> Unit = { spec ->
        if (settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        // **The sheet edits whichever domain end is focused, through the converter's own
        // dispatch.** The equations are typed text and never reach this lambda.
        val field = state.focused
        if (field == GraphingField.X_MIN || field == GraphingField.X_MAX) {
            val current = if (field == GraphingField.X_MIN) state.xMinText else state.xMaxText
            editedNumericText(current, spec)?.let { text ->
                viewModel.onAction(GraphingAction.SetText(field, text))
            }
        }
    }

    val onFocusNumericField: (GraphingField) -> Unit = { field ->
        viewModel.onAction(GraphingAction.FocusField(field))
        sheetOpen = true
    }

    // **The last good series**, per spec §9: remembered here, in the screen, so the core
    // stays a pure function of its texts. Updated only while the current series draws.
    // Keyed by mode: a series kept from function mode must never be drawn as parametric
    // output (or the reverse) while the other mode's texts refuse.
    var lastGoodFirst by remember(state.mode) { mutableStateOf<List<PlotPoint?>>(emptyList()) }
    var lastGoodSecond by remember(state.mode) { mutableStateOf<List<PlotPoint?>>(emptyList()) }
    LaunchedEffect(state.mode, state.firstText, state.xMinText, state.xMaxText) {
        if (answers.firstPoints.any { it != null }) lastGoodFirst = answers.firstPoints
    }
    LaunchedEffect(state.mode, state.secondText, state.xMinText, state.xMaxText) {
        if (answers.secondPoints.any { it != null }) lastGoodSecond = answers.secondPoints
    }
    val drawnFirst = when {
        answers.firstPoints.any { it != null } -> answers.firstPoints
        state.firstText.isBlank() -> emptyList()
        else -> lastGoodFirst
    }
    val drawnSecond = when {
        answers.secondPoints.any { it != null } -> answers.secondPoints
        state.secondText.isBlank() -> emptyList()
        else -> lastGoodSecond
    }

    // The snapped readout samples. Cleared whenever the texts change, so a readout can
    // never name a sample of a series that is no longer drawn.
    var readoutFirst by remember { mutableStateOf<PlotPoint?>(null) }
    var readoutSecond by remember { mutableStateOf<PlotPoint?>(null) }
    LaunchedEffect(state.firstText, state.secondText, state.xMinText, state.xMaxText, state.mode) {
        readoutFirst = null
        readoutSecond = null
    }

    /** A preset tap restates whichever texts it carries — and nothing it leaves null. */
    val applyPreset: (GraphingPreset) -> Unit = { preset ->
        viewModel.onAction(GraphingAction.SetText(GraphingField.FIRST, preset.first))
        preset.second?.let { viewModel.onAction(GraphingAction.SetText(GraphingField.SECOND, it)) }
        preset.min?.let { viewModel.onAction(GraphingAction.SetText(GraphingField.X_MIN, it)) }
        preset.max?.let { viewModel.onAction(GraphingAction.SetText(GraphingField.X_MAX, it)) }
    }

    val parametric = state.mode == GraphingMode.PARAMETRIC

    val viewport = rememberPlotViewportState(answers.xRange, answers.yRange)

    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AionTheme.colors.bgBase),
        ) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    ScreenHeader(title = GRAPHING_TITLE, onClose = onClose)
                    GraphingModeToggle(
                        mode = state.mode,
                        onSelect = { viewModel.onAction(GraphingAction.SetMode(it)) },
                    )
                    if (parametric) {
                        Text(
                            text = AionTheme.typography.displayText(
                                PARAMETRIC_RADIAN_HINT,
                                AionTypeScale.caption,
                            ),
                            color = AionTheme.colors.textSecondary,
                            style = AionTheme.typography.caption,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    GraphingEquationField(
                        label = if (parametric) PARAM_FIRST_LABEL else FIRST_LABEL,
                        placeholder = if (parametric) PARAM_FIRST_PLACEHOLDER else FIRST_PLACEHOLDER,
                        value = state.firstText,
                        focused = state.focused == GraphingField.FIRST,
                        onValueChange = {
                            viewModel.onAction(GraphingAction.SetText(GraphingField.FIRST, it))
                        },
                        onFocus = {
                            viewModel.onAction(GraphingAction.FocusField(GraphingField.FIRST))
                        },
                    )
                    GraphingEquationField(
                        label = if (parametric) PARAM_SECOND_LABEL else SECOND_LABEL,
                        placeholder = if (parametric) PARAM_SECOND_PLACEHOLDER else SECOND_PLACEHOLDER,
                        value = state.secondText,
                        focused = state.focused == GraphingField.SECOND,
                        onValueChange = {
                            viewModel.onAction(GraphingAction.SetText(GraphingField.SECOND, it))
                        },
                        onFocus = {
                            viewModel.onAction(GraphingAction.FocusField(GraphingField.SECOND))
                        },
                    )
                    GraphingNumericField(
                        label = if (parametric) FIELD_T_MIN_LABEL else FIELD_X_MIN_LABEL,
                        value = state.xMinText.ifEmpty { GRAPHING_PLACEHOLDER },
                        focused = state.focused == GraphingField.X_MIN,
                        onClick = { onFocusNumericField(GraphingField.X_MIN) },
                    )
                    GraphingNumericField(
                        label = if (parametric) FIELD_T_MAX_LABEL else FIELD_X_MAX_LABEL,
                        value = state.xMaxText.ifEmpty { GRAPHING_PLACEHOLDER },
                        focused = state.focused == GraphingField.X_MAX,
                        onClick = { onFocusNumericField(GraphingField.X_MAX) },
                    )
                    GraphingPresetsRow(
                        presets = if (parametric) PARAMETRIC_PRESETS else FUNCTION_PRESETS,
                        onPreset = applyPreset,
                    )
                    if (answers.refusal != null) {
                        Text(
                            text = AionTheme.typography.displayText(
                                answers.refusal,
                                AionTypeScale.caption,
                            ),
                            color = AionTheme.colors.statusDestructive,
                            style = AionTheme.typography.caption,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    GraphingPlotCard(
                        firstPoints = drawnFirst,
                        secondPoints = drawnSecond,
                        xRange = answers.xRange,
                        yRange = answers.yRange,
                        viewportState = viewport,
                        onInspect = { point ->
                            if (parametric) {
                                // A parametric curve passes one x twice; the snap is by
                                // distance to the tapped point, not by x alone.
                                readoutFirst = GraphSampler.nearestTo(drawnFirst, point)
                                readoutSecond = null
                            } else {
                                readoutFirst = GraphSampler.nearest(drawnFirst, point.x)
                                readoutSecond = GraphSampler.nearest(drawnSecond, point.x)
                            }
                        },
                    )
                    GraphingReadoutLine(
                        first = readoutFirst,
                        second = readoutSecond,
                        hasSecond = state.secondText.isNotBlank(),
                        parametric = parametric,
                    )
                    GraphingResetButton(
                        onClick = {
                            viewport.reset()
                            readoutFirst = null
                            readoutSecond = null
                        },
                    )
                    GraphingTableCard(
                        rows = answers.tableRows,
                        parametric = parametric,
                        hasSecond = state.secondText.isNotBlank(),
                    )
                }
            }
        }

        ConverterKeypadSheet(
            visible = sheetOpen,
            modifier = Modifier.fillMaxSize(),
            onKey = onKey,
            onDismiss = { sheetOpen = false },
        )
    }
}

/**
 * One keypad press applied to a domain field's text, **through the converter's own dispatch**
 * — [convertActionFor] already answers every spec in the table by identity, so this translates
 * its answer rather than zipping a second list against the same table. A press with no
 * field-editing meaning here (swap, done) answers `null` and edits nothing. The solver
 * screen's helper restated for this screen's fields, as every keypad screen restates its own.
 */
private fun editedNumericText(current: String, spec: KeySpec): String? = when (val action = convertActionFor(spec)) {
    is ConvertAction.InsertDigit -> current + action.digit
    ConvertAction.Decimal -> when {
        '.' in current -> current
        current.isEmpty() || current == "-" -> current + "0."
        else -> current + "."
    }
    ConvertAction.ToggleSign ->
        if (current.startsWith("-")) current.drop(1) else "-" + current
    ConvertAction.Backspace -> current.dropLast(1)
    ConvertAction.Clear -> ""
    else -> null
}

/** One typed equation field: its caption above the typed text, lit while it holds focus. */
@Composable
private fun GraphingEquationField(
    label: String,
    placeholder: String,
    value: String,
    focused: Boolean,
    onValueChange: (String) -> Unit,
    onFocus: () -> Unit,
) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GRAPHING_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(GRAPHING_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = type.keyLabel.copy(color = colors.textPrimary),
            cursorBrush = SolidCursorBrush(colors.accentText),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                capitalization = KeyboardCapitalization.None,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MINIMUM_TARGET_HEIGHT)
                .onFocusChanged { if (it.isFocused) onFocus() }
                .semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = type.displayText(placeholder, AionTypeScale.keyLabel),
                            color = colors.textTertiary,
                            style = type.keyLabel,
                        )
                    }
                    inner()
                }
            },
        )
    }
}

/** One tappable numeric field: its caption above its digits, lit when the keypad aims at it. */
@Composable
private fun GraphingNumericField(
    label: String,
    value: String,
    focused: Boolean,
    onClick: () -> Unit,
) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(GRAPHING_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(GRAPHING_CARD_RADIUS),
            )
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = label }
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = AionTheme.typography.displayText(value, AionTypeScale.keyLabel),
            color = colors.textPrimary,
            style = AionTheme.typography.keyLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The matte card the plot sits on: the library's transparent canvas over this screen's own
 * raised card, the first series in the accent, the second in the secondary accent — the two
 * strokes the theme already keeps for emphasis, stated here rather than invented in the
 * library. A series with no drawn point is not handed over at all: an empty polyline and an
 * absent one draw the same axes, and the absent one is the honest absence.
 */
@Composable
private fun GraphingPlotCard(
    firstPoints: List<PlotPoint?>,
    secondPoints: List<PlotPoint?>,
    xRange: PlotRange,
    yRange: PlotRange,
    viewportState: PlotViewportStateHolder,
    onInspect: (PlotPoint) -> Unit,
) {
    val colors = AionTheme.colors
    val series = buildList {
        if (firstPoints.any { it != null }) {
            add(PlotSeries(firstPoints, PlotSeriesStyle(color = colors.accentPrimary)))
        }
        if (secondPoints.any { it != null }) {
            add(PlotSeries(secondPoints, PlotSeriesStyle(color = colors.accentSecondary)))
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GRAPHING_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(GRAPHING_CARD_RADIUS),
            )
            .padding(AionSpacing.keyGap),
    ) {
        CartesianPlot(
            series = series,
            xRange = xRange,
            yRange = yRange,
            modifier = Modifier
                .fillMaxWidth()
                .height(PLOT_HEIGHT),
            xAxis = AxisConfig(label = "x"),
            yAxis = AxisConfig(label = "y"),
            tickLabel = { tick -> NumberFormatter.format(BigDecimal.valueOf(tick)) },
            onInspect = onInspect,
            viewportState = viewportState,
        )
    }
}

/**
 * The readout line under the plot: the snapped sample's coordinates, `(x, f(x))` — with
 * `g(x)` when a second equation is drawn — or the hint while nothing has been tapped. The
 * numbers are the stored samples' own, formatted like every other answer in the app.
 */
@Composable
private fun GraphingReadoutLine(
    first: PlotPoint?,
    second: PlotPoint?,
    hasSecond: Boolean,
    parametric: Boolean,
) {
    val text = if (first == null) {
        READOUT_HINT
    } else if (parametric) {
        "(x(t), y(t)) = (${formatCoordinate(first.x)}, ${formatCoordinate(first.y)})"
    } else if (hasSecond && second != null) {
        "(x, f(x), g(x)) = (${formatCoordinate(first.x)}, ${formatCoordinate(first.y)}, " +
            "${formatCoordinate(second.y)})"
    } else {
        "(x, f(x)) = (${formatCoordinate(first.x)}, ${formatCoordinate(first.y)})"
    }
    Text(
        text = AionTheme.typography.displayText(text, AionTypeScale.caption),
        color = AionTheme.colors.textSecondary,
        style = AionTheme.typography.caption,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** A drawable coordinate as a display string — the stored sample, through the one formatter. */
private fun formatCoordinate(value: Double): String =
    NumberFormatter.format(BigDecimal.valueOf(value))

/**
 * The mode toggle: the two readings the equation fields can take, the chosen one filled with
 * the accent — the solver screen's method-chip arrangement restated for this screen's pair.
 */
@Composable
private fun GraphingModeToggle(
    mode: GraphingMode,
    onSelect: (GraphingMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        GraphingChip(
            label = MODE_FUNCTION_LABEL,
            selected = mode == GraphingMode.FUNCTION,
            modifier = Modifier.weight(1f),
        ) {
            onSelect(GraphingMode.FUNCTION)
        }
        GraphingChip(
            label = MODE_PARAMETRIC_LABEL,
            selected = mode == GraphingMode.PARAMETRIC,
            modifier = Modifier.weight(1f),
        ) {
            onSelect(GraphingMode.PARAMETRIC)
        }
    }
}

/**
 * The tap-to-try presets, two to a row: worked shapes one tap from the plot, so the first
 * thing a new user draws is proof the drawing works — the pole-break included on purpose
 * (`1/x`) among the functions, the shapes explicit form cannot draw among the parametric.
 */
@Composable
private fun GraphingPresetsRow(
    presets: List<GraphingPreset>,
    onPreset: (GraphingPreset) -> Unit,
) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(TRY_LABEL, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        presets.chunked(2).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                rowPresets.forEach { preset ->
                    GraphingChip(
                        label = preset.label,
                        selected = false,
                        modifier = Modifier.weight(1f),
                    ) {
                        onPreset(preset)
                    }
                }
                if (rowPresets.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** One pill chip: accent-filled when [selected], the neutral raised fill otherwise, at the touch floor. */
@Composable
private fun GraphingChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = AionTheme.colors
    Box(
        modifier = modifier
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(if (selected) colors.accentPrimary else colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (selected) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(AionShapes.pill),
            )
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.drawerItem),
            style = AionTheme.typography.drawerItem,
            color = if (selected) colors.textOnAccent else colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The values table: the core's decimated stored samples (eleven rows across the window) as one
 * matte card — the numbers the plot was drawn from, at a spacing a human can read, never a
 * recomputation at rounder arguments. Absent entirely while nothing is sampled, as an empty
 * card would only say so larger.
 */
@Composable
private fun GraphingTableCard(
    rows: List<GraphingTableRow>,
    parametric: Boolean,
    hasSecond: Boolean,
) {
    if (rows.isEmpty()) return
    val colors = AionTheme.colors
    val header = when {
        parametric -> TABLE_HEADER_PARAMETRIC
        hasSecond -> TABLE_HEADER_FUNCTION_SECOND
        else -> TABLE_HEADER_FUNCTION
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GRAPHING_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(GRAPHING_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(TABLE_TITLE, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = AionTheme.typography.displayText(header, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        rows.forEach { row ->
            val secondText = row.second?.let { formatCoordinate(it) } ?: GRAPHING_PLACEHOLDER
            val line = if (parametric) {
                "${formatCoordinate(row.x)} · ${formatCoordinate(row.first)}"
            } else if (hasSecond) {
                "${formatCoordinate(row.x)} · ${formatCoordinate(row.first)} · $secondText"
            } else {
                "${formatCoordinate(row.x)} · ${formatCoordinate(row.first)}"
            }
            Text(
                text = AionTheme.typography.displayText(line, AionTypeScale.caption),
                color = colors.textPrimary,
                style = AionTheme.typography.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The way back to the opening window after a pan or a pinch. */
@Composable
private fun GraphingResetButton(onClick: () -> Unit) {
    val colors = AionTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(AionShapes.pill),
            )
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = RESET_VIEW_LABEL },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(
                RESET_VIEW_LABEL,
                AionTypeScale.drawerItem,
            ),
            style = AionTheme.typography.drawerItem,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
