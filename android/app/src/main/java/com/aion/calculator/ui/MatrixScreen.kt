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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CommittedResult
import com.aion.calculator.designsystem.components.ConverterKeypadSheet
import com.aion.calculator.designsystem.components.MatrixEditorGrid
import com.aion.calculator.designsystem.components.resultStepIndex
import com.aion.calculator.designsystem.components.MatrixEditorSaver
import com.aion.calculator.designsystem.components.MatrixEditorState
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.history.HistoryStore
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.settings.displayPolicy
import kotlinx.coroutines.launch

/**
 * The Matrix tab: two grids, eight operations, one result — **and the calculator's `[ ]` panel's
 * replacement, not its relocation.**
 *
 * ## A tab place, in the More screen's shape
 *
 * **Matrix is one of the tab bar's five places**, so it carries [ScreenHeader] with no back arrow
 * and claims no system back of its own, exactly as Convert and Geometry do. The sheet is the matte
 * fill over the aurora that More reads, for the reason More records: a second surface pretending to
 * be the same sheet.
 *
 * ## What the screen holds, and what it computes
 *
 * **Two [MatrixEditorState]s, A and B, saved across rotation by [MatrixEditorSaver]** — the saver
 * the calculator's panel used, so a half-typed grid survives the same events it survived there.
 * The A/B switch chooses which grid is showing; it does not copy, swap or merge anything. Every
 * decision past that is [MatrixWorkbench]'s: the expression an operation names, the answer or
 * refusal the engine returns for it, and the cell action a keypad press means. This file draws
 * those decisions and records a settled one.
 *
 * **An operation press is this screen's `=`**: it evaluates through the existing engine, draws the
 * answer or the refusal in the result card, and — only when settled — records a
 * [CommittedResult] with [CalculatorMode.MATRIX] in the calculator's own history table, which is
 * what makes `MATRIX` a mode with a writer where `CONVERT` has none. A refusal is drawn and
 * recorded nowhere: history is a record of calculations, not of questions the engine declined.
 *
 * ## The keypad, and the result display
 *
 * **Digits route through the shared numeric sheet**, dispatched by [matrixCellActionFor] — the
 * fourteen specs the converter and geometry keypads already draw, mapped by position onto cell
 * edits. Tapping a cell focuses it and opens that sheet over the workbench, so no permanent
 * keypad row eats the column; Done and system back put the sheet away, and the sheet reports
 * into the shell's tab-bar hiding through [onNumericSheetVisibilityChanged] exactly as Convert
 * does. The result display sits at the top in the calculator's own big-figure arrangement, and
 * the column scrolls beneath it, because display, grid and eight operations together are taller
 * than a small phone — reachable beats cropped, and the tab bar below the graph is never covered.
 *
 * ## Going back to the calculator
 *
 * **Open in Calculator hands the operation's literal expression to [onOpenInCalculator]**, which
 * the shell turns into a `ReplaceExpression` on the calculator's retained ViewModel — the literal
 * is already a complete expression the calculator evaluates, so the handoff needs no second
 * answer to "what was computed". Copy takes the settled result string, the same string History
 * carries.
 */
@Composable
internal fun MatrixScreen(
    settings: AppSettings,
    history: HistoryStore,
    onOpenInCalculator: (String) -> Unit,
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    var matrixA by rememberSaveable(stateSaver = MatrixEditorSaver) { mutableStateOf(MatrixEditorState()) }
    var matrixB by rememberSaveable(stateSaver = MatrixEditorSaver) { mutableStateOf(MatrixEditorState()) }
    var showingB by rememberSaveable { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<MatrixOutcome?>(null) }
    var keypadOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(keypadOpen) {
        onNumericSheetVisibilityChanged(keypadOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onNumericSheetVisibilityChanged(false) }
    }
    BackHandler(enabled = keypadOpen) { keypadOpen = false }

    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current

    val shown = if (showingB) matrixB else matrixA
    val showGrid: (MatrixEditorState) -> Unit = { next ->
        if (showingB) matrixB = next else matrixA = next
    }

    val onKey: (com.aion.calculator.designsystem.components.KeySpec) -> Unit = { spec ->
        if (settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        matrixCellActionFor(spec)?.let { action -> showGrid(applyMatrixCellAction(shown, action)) }
    }

    val onOperation: (MatrixOp) -> Unit = { op ->
        val settled = evaluateMatrixOperation(
            op,
            matrixA,
            matrixB,
            targetIsB = showingB,
            display = settings.displayPolicy(),
        )
        outcome = settled
        if (settled is MatrixOutcome.Settled) {
            scope.launch {
                history.record(
                    CommittedResult(settled.expression, settled.result, CalculatorMode.MATRIX),
                )
            }
        }
    }

    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        Box(modifier = Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    // Matte revision: no full-cover sheet — the accent aurora shows
                    // behind the editor, the operations and the result card.
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ScreenHeader(title = MATRIX_TITLE)
                    MatrixResultDisplay(
                        outcome = outcome,
                        onCopy = { result ->
                            clipboard.setText(AnnotatedString(result))
                        },
                        onOpenInCalculator = onOpenInCalculator,
                    )
                    Text(
                        text = AionTheme.typography.displayText(
                            if (showingB) MATRIX_B_TITLE else MATRIX_A_TITLE,
                            AionTypeScale.caption,
                        ),
                        style = AionTheme.typography.caption,
                        color = AionTheme.colors.textSecondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MatrixEditorGrid(
                        state = shown,
                        onStateChange = showGrid,
                        onCellTap = { keypadOpen = true },
                    )
                    Text(
                        text = AionTheme.typography.displayText(OPERATION_TITLE, AionTypeScale.caption),
                        style = AionTheme.typography.caption,
                        color = AionTheme.colors.textSecondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MatrixOperations(onOperation = onOperation)
                    MatrixTargetSwitch(
                        showingB = showingB,
                        onSelect = { showingB = it },
                    )
                }
            }
        }

        ConverterKeypadSheet(
            visible = keypadOpen,
            modifier = Modifier.fillMaxSize(),
            onKey = onKey,
            onDismiss = { keypadOpen = false },
        )
    }
}

/**
 * The "Use matrix B" row, matte revision: which grid is showing, **and nothing about the
 * operations** — a unary operation reads the switch as its target, and the two binary
 * operations ignore it, which is [matrixOperationExpression]'s contract rather than a rule
 * restated here.
 */
@Composable
private fun MatrixTargetSwitch(showingB: Boolean, onSelect: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(AionTheme.colors.bgRaised)
            .border(AionShapes.matteHairline, AionTheme.colors.bgFlatHairline, RoundedCornerShape(AionShapes.pill))
            .padding(horizontal = AionSpacing.keyGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = AionTheme.typography.displayText(USE_MATRIX_B_LABEL, AionTypeScale.drawerItem),
            style = AionTheme.typography.drawerItem,
            color = AionTheme.colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = showingB, onCheckedChange = onSelect)
    }
}

/** The eight operations, two to a row, in [MatrixOp]'s order — the whole menu on one screen. */
@Composable
private fun MatrixOperations(onOperation: (MatrixOp) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        for (row in MatrixOp.entries.chunked(OPERATION_COLUMNS)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                for (op in row) {
                    MatrixOperationButton(
                        label = op.label,
                        primary = op == MatrixOp.DET,
                        onClick = { onOperation(op) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // A short final row still divides the width evenly; there are eight operations
                // and two columns today, so this only ever pads a future odd-sized menu.
                repeat(OPERATION_COLUMNS - row.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * One operation button, **48dp at the floor and named by its semantics** — the visible label is
 * the operation's own name, so the description restates the same word rather than a second one
 * a screen reader could disagree with.
 */
@Composable
private fun MatrixOperationButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            // Matte revision, like the preview: det is the primary operation and
            // wears colour 1 solid; the rest stay on the flat raised fill.
            .background(if (primary) AionTheme.colors.accentPrimary else AionTheme.colors.bgRaised)
            .border(AionShapes.matteHairline, AionTheme.colors.bgFlatHairline, RoundedCornerShape(AionShapes.pill))
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.drawerItem),
            style = AionTheme.typography.drawerItem,
            color = if (primary) AionTheme.colors.textOnAccent else AionTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The result display: **the calculator's own arrangement moved to the top of the Matrix tab** —
 * the expression that ran as a small caption, then the answer at result size, shrinking down the
 * shared result ladder when a matrix answer runs long. Before the first operation it draws the
 * placeholder dash in the tertiary ink, so the place the answer will land is visible from the
 * start rather than appearing only once something has settled. A refusal keeps the destructive
 * ink; a settled answer keeps its footnote and its Copy / Open in Calculator actions.
 */
@Composable
private fun MatrixResultDisplay(
    outcome: MatrixOutcome?,
    onCopy: (String) -> Unit,
    onOpenInCalculator: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = AionTheme.typography
    val measurer = rememberTextMeasurer()
    val verdict = when (outcome) {
        is MatrixOutcome.Settled -> outcome.result
        is MatrixOutcome.Refused -> outcome.refusal
        null -> MATRIX_RESULT_PLACEHOLDER
    }
    val drawnVerdict = type.displayText(verdict, AionTypeScale.result)
    // The matrix monitor opens one step above the calculator's result ladder: the
    // answer below the grid is the screen's headline, so it earns the bigger figure
    // and shrinks down the shared ladder when it runs long.
    val steps = remember(type) {
        listOf(type.resultSteps.first().copy(fontSize = 72.sp)) + type.resultSteps
    }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val step = remember(drawnVerdict, widthPx, steps) {
        resultStepIndex(
            text = drawnVerdict,
            availableWidthPx = widthPx,
            measure = { text, style -> measurer.measure(text as AnnotatedString, style).size.width.toFloat() },
            steps = steps,
        )
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AionShapes.display))
            .background(AionTheme.colors.bgFlatFill)
            .border(AionShapes.matteHairline, AionTheme.colors.bgFlatHairline, RoundedCornerShape(AionShapes.display))
            .padding(horizontal = AionSpacing.sectionGap, vertical = AionSpacing.sectionGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(
                outcome?.expression ?: MATRIX_RESULT_CAPTION,
                AionTypeScale.caption,
            ),
            style = AionTheme.typography.caption,
            color = AionTheme.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = drawnVerdict,
            style = steps[step],
            color = when (outcome) {
                is MatrixOutcome.Refused -> AionTheme.colors.statusDestructive
                null -> AionTheme.colors.textTertiary
                else -> AionTheme.colors.textPrimary
            },
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { widthPx = it.width.toFloat() },
        )
        if (outcome is MatrixOutcome.Settled) {
            Text(
                text = AionTheme.typography.displayText(RESULT_FOOTNOTE, AionTypeScale.caption),
                style = AionTheme.typography.caption,
                color = AionTheme.colors.textSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                MatrixActionButton(
                    label = COPY_RESULT_LABEL,
                    onClick = { onCopy(outcome.result) },
                    modifier = Modifier.weight(1f),
                )
                MatrixActionButton(
                    label = OPEN_IN_CALCULATOR_LABEL,
                    onClick = { onOpenInCalculator(outcome.expression) },
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * One settled-result action: Copy on the neutral raised fill, **Open in Calculator** as the
 * primary accent pill — the preview's button row, where the accent marks the way forward.
 */
@Composable
private fun MatrixActionButton(
    label: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(if (primary) AionTheme.colors.accentPrimary else AionTheme.colors.bgRaised)
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.drawerItem),
            style = AionTheme.typography.drawerItem,
            color = if (primary) AionTheme.colors.textOnAccent else AionTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The screen's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val MATRIX_TITLE = "Matrix"

/** The section titles over the grid and the operations, as the preview draws them. */
private const val MATRIX_A_TITLE = "Matrix A"
private const val MATRIX_B_TITLE = "Matrix B"
private const val OPERATION_TITLE = "Operation"

/** The settled result card's footnote: where the answer came from and where it was recorded. */
private const val RESULT_FOOTNOTE = "Computed by the engine · saved to history"

/** The result display before any operation has run: its caption and its placeholder dash. */
private const val MATRIX_RESULT_CAPTION = "Result"
private const val MATRIX_RESULT_PLACEHOLDER = "—"

/** The "Use matrix B" row's label. */
private const val USE_MATRIX_B_LABEL = "Use matrix B"

/** The settled-result actions' labels. */
private const val COPY_RESULT_LABEL = "Copy"
private const val OPEN_IN_CALCULATOR_LABEL = "Open in Calculator"

/** Four operations to a row — the preview's operation grid. */
private const val OPERATION_COLUMNS = 4

/** §4.10's touch floor, the same 48dp the settings rows and hub entries use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp
