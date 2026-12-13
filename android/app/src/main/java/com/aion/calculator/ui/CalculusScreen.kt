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
import com.aion.calculator.core.CALCULUS_TAYLOR_NOTE
import com.aion.calculator.core.CalculusAction
import com.aion.calculator.core.CalculusAnswers
import com.aion.calculator.core.CalculusField
import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.convertActionFor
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
private const val CALCULUS_TITLE = "Calculus"

/** The expression field's caption: one function of `x`, as on the solver screen. */
private const val EXPRESSION_LABEL = "Expression f(x)"

/** The placeholder inside an empty expression field: a worked shape, not a requirement. */
private const val EXPRESSION_PLACEHOLDER = "x^2"

/** The numeric fields' captions: the point, the integral's bounds, and the Taylor degree. */
private const val FIELD_POINT_LABEL = "Point a"
private const val FIELD_LOWER_LABEL = "Lower bound"
private const val FIELD_UPPER_LABEL = "Upper bound"
private const val FIELD_DEGREE_LABEL = "Taylor degree"

/** The answers card's row labels: each answer stated with the method that produced it. */
private const val DERIVATIVE_LABEL = "Derivative at a"
private const val DERIVATIVE_STEP_LABEL = "Step h"
private const val INTEGRAL_LABEL = "Integral"
private const val INTEGRAL_EVALUATIONS_LABEL = "Evaluations"
private const val TAYLOR_LABEL = "Taylor at a"

/** The placeholder drawn for an answer that does not exist yet. */
private const val CALCULUS_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the number-theory fields use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards and the answers card share the matte preview's eighteen-dp corners. */
private val CALCULUS_CARD_RADIUS = 18.dp

/**
 * The calculus screen: one typed expression in `x`, its point and bounds over the converter's
 * keypad sheet, and the answers card below them (Phase 5).
 *
 * ## Matte, aurora-backed, and typed like its sibling screens
 *
 * **The screen sits on the accent aurora** and its own surfaces are ordinary opaque raised
 * cards. The expression is **typed** — the solver screen's arrangement — because it has
 * letters a numeric keypad would only spell out. The point, bounds and degree are the
 * opposite: **tapping one focuses it and opens the converter sheet**, dispatched through the
 * converter's own [convertActionFor] table, with the back handler, tab-bar report and
 * dispose reset the keypad screens all share.
 *
 * ## Every answer states its method
 *
 * **The derivative carries its step `h`, the integral its evaluation count, and the Taylor
 * line its [CALCULUS_TAYLOR_NOTE]** — an unlabelled approximation is a wrong answer in better
 * type (spec §5). A row whose inputs do not parse yet draws the placeholder dash beside an
 * unset refusal, because the refusal and the empty answer are different facts and the card
 * states both without conflating them.
 */
@Composable
internal fun CalculusScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val calculus = LocalAppContainer.current.calculusCore
    val viewModel: CalculusViewModel = viewModel(
        factory = remember(calculus) { CalculusViewModel.factory(calculus) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = calculus.answers(state)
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
        // dispatch.** The expression is typed text and never reaches this lambda.
        val field = state.focused
        if (field != CalculusField.EXPRESSION) {
            val current = when (field) {
                CalculusField.POINT -> state.pointText
                CalculusField.LOWER -> state.lowerText
                CalculusField.UPPER -> state.upperText
                CalculusField.DEGREE -> state.degreeText
                CalculusField.EXPRESSION -> ""
            }
            editedNumericText(current, spec)?.let { text ->
                viewModel.onAction(CalculusAction.SetText(field, text))
            }
        }
    }

    val onFocusNumericField: (CalculusField) -> Unit = { field ->
        viewModel.onAction(CalculusAction.FocusField(field))
        sheetOpen = true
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
                    ScreenHeader(title = CALCULUS_TITLE, onClose = onClose)
                    CalculusExpressionField(
                        value = state.expressionText,
                        focused = state.focused == CalculusField.EXPRESSION,
                        onValueChange = {
                            viewModel.onAction(CalculusAction.SetText(CalculusField.EXPRESSION, it))
                        },
                        onFocus = {
                            viewModel.onAction(CalculusAction.FocusField(CalculusField.EXPRESSION))
                        },
                    )
                    CalculusNumericField(
                        label = FIELD_POINT_LABEL,
                        value = state.pointText.ifEmpty { CALCULUS_PLACEHOLDER },
                        focused = state.focused == CalculusField.POINT,
                        onClick = { onFocusNumericField(CalculusField.POINT) },
                    )
                    CalculusNumericField(
                        label = FIELD_LOWER_LABEL,
                        value = state.lowerText.ifEmpty { CALCULUS_PLACEHOLDER },
                        focused = state.focused == CalculusField.LOWER,
                        onClick = { onFocusNumericField(CalculusField.LOWER) },
                    )
                    CalculusNumericField(
                        label = FIELD_UPPER_LABEL,
                        value = state.upperText.ifEmpty { CALCULUS_PLACEHOLDER },
                        focused = state.focused == CalculusField.UPPER,
                        onClick = { onFocusNumericField(CalculusField.UPPER) },
                    )
                    CalculusNumericField(
                        label = FIELD_DEGREE_LABEL,
                        value = state.degreeText.ifEmpty { CALCULUS_PLACEHOLDER },
                        focused = state.focused == CalculusField.DEGREE,
                        onClick = { onFocusNumericField(CalculusField.DEGREE) },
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
                    CalculusAnswersCard(answers = answers)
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

/** The expression field: its caption above the typed text, lit while it holds focus. */
@Composable
private fun CalculusExpressionField(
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
            .clip(RoundedCornerShape(CALCULUS_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(CALCULUS_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(EXPRESSION_LABEL, AionTypeScale.caption),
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
                .semantics { contentDescription = EXPRESSION_LABEL },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = type.displayText(EXPRESSION_PLACEHOLDER, AionTypeScale.keyLabel),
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
private fun CalculusNumericField(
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
            .clip(RoundedCornerShape(CALCULUS_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(CALCULUS_CARD_RADIUS),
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
 * Every row the answers can show: the derivative with its step, the integral with its
 * evaluation count, and the Taylor line under its numeric note — each method stated beside
 * the number it produced, because an unlabelled approximation is a wrong answer in better type.
 */
@Composable
private fun CalculusAnswersCard(answers: CalculusAnswers) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CALCULUS_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(CALCULUS_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        CalculusAnswerRow(DERIVATIVE_LABEL to answers.derivativeText)
        CalculusAnswerRow(DERIVATIVE_STEP_LABEL to answers.derivativeStepText)
        CalculusAnswerRow(INTEGRAL_LABEL to answers.integralText)
        CalculusAnswerRow(INTEGRAL_EVALUATIONS_LABEL to answers.integralEvaluations?.toString())
        Text(
            text = AionTheme.typography.displayText(TAYLOR_LABEL, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = AionTheme.typography.displayText(
                answers.taylorText ?: CALCULUS_PLACEHOLDER,
                AionTypeScale.drawerItem,
            ),
            color = colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = AionTheme.typography.displayText(CALCULUS_TAYLOR_NOTE, AionTypeScale.caption),
            color = colors.textTertiary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** One answer row: label left, value right-aligned, the placeholder when there is no value. */
@Composable
private fun CalculusAnswerRow(row: Pair<String, String?>) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = AionTheme.typography.displayText(row.first, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(
                row.second ?: CALCULUS_PLACEHOLDER,
                AionTypeScale.drawerItem,
            ),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
