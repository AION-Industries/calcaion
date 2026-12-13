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
import com.aion.calculator.core.SolverAction
import com.aion.calculator.core.SolverField
import com.aion.calculator.core.SolverMethod
import com.aion.calculator.core.SolverOutcome
import com.aion.calculator.core.SolverStep
import com.aion.calculator.core.convertActionFor
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.designsystem.components.ConverterKeypadSheet
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.di.LocalAppContainer
import com.aion.calculator.settings.AppSettings

/** The screen's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val SOLVER_TITLE = "Solver"

/** The equation field's caption: one unknown, written `f(x)`. */
private const val EQUATION_LABEL = "Equation f(x)"

/** The placeholder inside an empty equation field: a worked shape, not a requirement. */
private const val EQUATION_PLACEHOLDER = "x^2 - 4"

/** The numeric fields' captions: the bracket ends, and Newton's guess. */
private const val FIELD_A_LABEL = "Bracket start a"
private const val FIELD_B_LABEL = "Bracket end b"
private const val FIELD_X0_LABEL = "Guess x0"

/** The root row's label, and the steps card's heading. */
private const val ROOT_LABEL = "Root"
private const val STEPS_LABEL = "Iterations"

/** The way back to the calculator with the root as its pending expression. */
private const val OPEN_IN_CALCULATOR_LABEL = "Open in Calculator"

/** The placeholder drawn for a field value that is still empty. */
private const val SOLVER_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the number-theory fields use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards and the steps card share the matte preview's eighteen-dp corners. */
private val SOLVER_CARD_RADIUS = 18.dp

/**
 * The solver screen: one typed equation in `x`, the method that hunts its root, and the walk it
 * took to get there (Phase 5, D-P5-3).
 *
 * ## Matte, aurora-backed, and typed like its sibling screens
 *
 * **The screen sits on the accent aurora** and its own surfaces are ordinary opaque raised
 * cards. The equation is **typed** — a text field on each keystroke's own terms, the
 * date-and-time arrangement — because an expression has letters, carets and parentheses a
 * numeric keypad would only spell out. The parameters are the opposite: **tapping a parameter
 * card focuses it and opens the converter sheet**, dispatched through the converter's own
 * [convertActionFor] table, with the back handler, tab-bar report and dispose reset the keypad
 * screens all share. The method chips choose which parameters exist: a bracket for bisection
 * and Brent, a guess for Newton.
 *
 * ## The steps are drawn, not summarised
 *
 * **Every iteration the run recorded is a row** — its index, its candidate `x` and `f(x)`
 * there — for a refused run exactly as for a converged one, because a refusal's steps are how
 * far it got before it stopped, and hiding them would leave the refusal sentence asserting a
 * failure the screen never showed. The root, when there is one, opens in the calculator as
 * the pending expression, the programmer screen's handoff restated over the root text.
 */
@Composable
internal fun SolverScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
    onOpenInCalculator: (String) -> Unit = {},
) {
    val solver = LocalAppContainer.current.solverCore
    val viewModel: SolverViewModel = viewModel(
        factory = remember(solver) { SolverViewModel.factory(solver) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = solver.answers(state)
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
        // **The sheet edits whichever numeric field is focused, through the converter's own
        // dispatch.** The equation is typed text and never reaches this lambda: its field is
        // focused only by typing in it, and the sheet opens only from a parameter card.
        val field = state.focused
        if (field != SolverField.EXPRESSION) {
            val current = when (field) {
                SolverField.A -> state.aText
                SolverField.B -> state.bText
                SolverField.X0 -> state.x0Text
                SolverField.EXPRESSION -> ""
            }
            editedNumericText(current, spec)?.let { text ->
                viewModel.onAction(SolverAction.SetText(field, text))
            }
        }
    }

    val onFocusNumericField: (SolverField) -> Unit = { field ->
        viewModel.onAction(SolverAction.FocusField(field))
        sheetOpen = true
    }

    val steps = when (val outcome = answers.outcome) {
        is SolverOutcome.Converged -> outcome.steps
        is SolverOutcome.Refused -> outcome.steps
        null -> emptyList()
    }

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
                    ScreenHeader(title = SOLVER_TITLE, onClose = onClose)
                    SolverEquationField(
                        value = state.expressionText,
                        focused = state.focused == SolverField.EXPRESSION,
                        onValueChange = {
                            viewModel.onAction(SolverAction.SetText(SolverField.EXPRESSION, it))
                        },
                        onFocus = {
                            viewModel.onAction(SolverAction.FocusField(SolverField.EXPRESSION))
                        },
                    )
                    SolverMethodRow(
                        selected = state.method,
                        onSelect = { viewModel.onAction(SolverAction.SetMethod(it)) },
                    )
                    if (state.method == SolverMethod.NEWTON) {
                        SolverNumericField(
                            label = FIELD_X0_LABEL,
                            value = state.x0Text.ifEmpty { SOLVER_PLACEHOLDER },
                            focused = state.focused == SolverField.X0,
                            onClick = { onFocusNumericField(SolverField.X0) },
                        )
                    } else {
                        SolverNumericField(
                            label = FIELD_A_LABEL,
                            value = state.aText.ifEmpty { SOLVER_PLACEHOLDER },
                            focused = state.focused == SolverField.A,
                            onClick = { onFocusNumericField(SolverField.A) },
                        )
                        SolverNumericField(
                            label = FIELD_B_LABEL,
                            value = state.bText.ifEmpty { SOLVER_PLACEHOLDER },
                            focused = state.focused == SolverField.B,
                            onClick = { onFocusNumericField(SolverField.B) },
                        )
                    }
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
                    answers.rootText?.let { root ->
                        SolverAnswerRow(label = ROOT_LABEL, value = root)
                    }
                    if (steps.isNotEmpty()) {
                        SolverStepsCard(steps = steps)
                    }
                    SolverOpenButton(
                        enabled = answers.rootText != null,
                        onClick = { answers.rootText?.let(onOpenInCalculator) },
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
 * One keypad press applied to a numeric field's text, **through the converter's own dispatch**
 * — [convertActionFor] already answers every spec in the table by identity, so this translates
 * its answer rather than zipping a second list against the same table. A press with no
 * field-editing meaning here (swap, done) answers `null` and edits nothing.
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

/** The equation field: its caption above the typed expression, lit while it holds focus. */
@Composable
private fun SolverEquationField(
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
            .clip(RoundedCornerShape(SOLVER_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(SOLVER_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(EQUATION_LABEL, AionTypeScale.caption),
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
                .semantics { contentDescription = EQUATION_LABEL },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = type.displayText(EQUATION_PLACEHOLDER, AionTypeScale.keyLabel),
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

/** The method picker: one chip per method, the chosen one filled with the accent. */
@Composable
private fun SolverMethodRow(
    selected: SolverMethod,
    onSelect: (SolverMethod) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        SolverMethodChip("Bisection", selected == SolverMethod.BISECTION, Modifier.weight(1f)) {
            onSelect(SolverMethod.BISECTION)
        }
        SolverMethodChip("Newton", selected == SolverMethod.NEWTON, Modifier.weight(1f)) {
            onSelect(SolverMethod.NEWTON)
        }
        SolverMethodChip("Brent", selected == SolverMethod.BRENT, Modifier.weight(1f)) {
            onSelect(SolverMethod.BRENT)
        }
    }
}

/** One method chip: its name, filled when it is the method the next run will use. */
@Composable
private fun SolverMethodChip(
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
        )
    }
}

/** One tappable numeric field: its caption above its digits, lit when the keypad aims at it. */
@Composable
private fun SolverNumericField(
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
            .clip(RoundedCornerShape(SOLVER_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(SOLVER_CARD_RADIUS),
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

/** The root, when the run converged: label left, the formatted root right-aligned. */
@Composable
private fun SolverAnswerRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(value, AionTypeScale.drawerItem),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The walk the run took: every recorded iteration as one row, heading first. */
@Composable
private fun SolverStepsCard(steps: List<SolverStep>) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SOLVER_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(SOLVER_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(STEPS_LABEL, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        steps.forEach { step ->
            SolverStepRow(step = step)
        }
    }
}

/** One iteration: its index, its candidate `x`, and `f(x)` there — stated, never summarised. */
@Composable
private fun SolverStepRow(step: SolverStep) {
    val colors = AionTheme.colors
    Text(
        text = AionTheme.typography.displayText(
            "${step.index} · x = ${NumberFormatter.format(step.x)} · f(x) = ${NumberFormatter.format(step.fx)}",
            AionTypeScale.caption,
        ),
        color = colors.textPrimary,
        style = AionTheme.typography.caption,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The way back to the calculator: **enabled exactly when the run converged**, because the root
 * text it hands over exists only then — a disabled pill here is the refusal's other half,
 * stated in the control rather than in a second sentence.
 */
@Composable
private fun SolverOpenButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = AionTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(if (enabled) colors.accentPrimary else colors.bgRaised)
            .clickable(role = Role.Button, enabled = enabled) { onClick() }
            .semantics { contentDescription = OPEN_IN_CALCULATOR_LABEL },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(
                OPEN_IN_CALCULATOR_LABEL,
                AionTypeScale.drawerItem,
            ),
            style = AionTheme.typography.drawerItem,
            color = if (enabled) colors.textOnAccent else colors.textTertiary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
