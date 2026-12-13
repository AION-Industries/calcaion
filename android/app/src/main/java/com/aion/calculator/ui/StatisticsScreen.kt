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
import com.aion.calculator.core.AnswerRow
import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.STATISTICS_PERCENTILE_NOTE
import com.aion.calculator.core.StatisticsAction
import com.aion.calculator.core.StatisticsCore
import com.aion.calculator.core.StatisticsField
import com.aion.calculator.core.convertActionFor
import com.aion.calculator.designsystem.components.ConverterKeypadSheet
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.settings.AppSettings

/** The screen's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val STATISTICS_TITLE = "Statistics"

/** The typed fields' captions and placeholders: worked shapes, not requirements. */
private const val FIELD_DATA_LABEL = "Data (comma-separated numbers)"
private const val FIELD_DATA_PLACEHOLDER = "1, 2, 3.5, -4"
private const val FIELD_POINTS_LABEL = "Regression points (x, y)"
private const val FIELD_POINTS_PLACEHOLDER = "(1, 2), (3, 4)"

/** The keypad fields' captions: scalars short enough for the converter sheet (D-P6-2). */
private const val FIELD_PERCENTILE_LABEL = "Percentile (0-100)"
private const val FIELD_PREDICTION_LABEL = "Prediction x"

/** The placeholder drawn for a keypad field with nothing in it yet. */
private const val STATISTICS_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the financial fields use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards and the answers cards share the matte preview's eighteen-dp corners. */
private val STATISTICS_CARD_RADIUS = 18.dp

/**
 * The statistics screen: a typed data list with its descriptive answers, then typed regression
 * points with the prediction at an entered x (Phase 6, D-P6-1/D-P6-2).
 *
 * ## Matte, aurora-backed, typed where long and sheet-driven where short
 *
 * **The screen sits on the accent aurora** and its surfaces are ordinary opaque raised cards.
 * The data and points are **typed text** — pasted lists are the whole point of entering a
 * hundred values — while the percentile and the prediction x are small scalars: tapping one
 * focuses it and opens the converter sheet, dispatched through the converter's own
 * [convertActionFor] table, with the back handler, tab-bar report and dispose reset the
 * keypad screens all share.
 *
 * ## The convention is on screen, and last good answers stay behind a refusal
 *
 * **The percentile note sits between the percentile field and every answer it governs**
 * (D-P6-3): linear interpolation at p·(n−1) on the 0–100 scale, population and sample forms
 * both shown and labelled. And per spec §7, a bad token refuses in one sentence while the
 * **last good rows stay drawn behind it** — the ViewModel's cache — where clearing a field
 * to blank is deliberate silence and draws no card.
 */
@Composable
internal fun StatisticsScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val viewModel: StatisticsViewModel = viewModel(factory = remember { StatisticsViewModel.factory() })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lastGoodDescriptive by viewModel.lastGoodDescriptiveRows.collectAsStateWithLifecycle()
    val lastGoodRegression by viewModel.lastGoodRegressionRows.collectAsStateWithLifecycle()
    val answers = StatisticsCore.answers(state)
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
        // **The sheet edits whichever scalar field is focused, through the converter's own
        // dispatch.** The data and points are typed text and never reach this lambda.
        val field = state.focused
        if (field == StatisticsField.PERCENTILE || field == StatisticsField.PREDICTION_X) {
            val current = if (field == StatisticsField.PERCENTILE) {
                state.percentileText
            } else {
                state.predictionXText
            }
            editedNumericText(current, spec)?.let { text ->
                viewModel.onAction(StatisticsAction.SetText(field, text))
            }
        }
    }

    val onFocusNumericField: (StatisticsField) -> Unit = { field ->
        viewModel.onAction(StatisticsAction.FocusField(field))
        sheetOpen = true
    }

    // **The rows behind a refusal are the last good ones** (spec §7): live rows while the
    // reading answers, the ViewModel's cache only while it refuses, and nothing when the
    // field is blank — blank is silence, not a refusal.
    val descriptiveRows = answers.descriptiveRows
        ?: if (answers.descriptiveRefusal != null) lastGoodDescriptive else null
    val regressionRows = answers.regressionRows
        ?: if (answers.regressionRefusal != null) lastGoodRegression else null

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
                    ScreenHeader(title = STATISTICS_TITLE, onClose = onClose)
                    StatisticsTypedField(
                        label = FIELD_DATA_LABEL,
                        placeholder = FIELD_DATA_PLACEHOLDER,
                        value = state.dataText,
                        focused = state.focused == StatisticsField.DATA,
                        onValueChange = {
                            viewModel.onAction(StatisticsAction.SetText(StatisticsField.DATA, it))
                        },
                        onFocus = {
                            viewModel.onAction(StatisticsAction.FocusField(StatisticsField.DATA))
                        },
                    )
                    StatisticsNumericField(
                        label = FIELD_PERCENTILE_LABEL,
                        value = state.percentileText.ifEmpty { STATISTICS_PLACEHOLDER },
                        focused = state.focused == StatisticsField.PERCENTILE,
                        onClick = { onFocusNumericField(StatisticsField.PERCENTILE) },
                    )
                    Text(
                        text = AionTheme.typography.displayText(
                            STATISTICS_PERCENTILE_NOTE,
                            AionTypeScale.caption,
                        ),
                        color = AionTheme.colors.textSecondary,
                        style = AionTheme.typography.caption,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (answers.descriptiveRefusal != null) {
                        Text(
                            text = AionTheme.typography.displayText(
                                answers.descriptiveRefusal,
                                AionTypeScale.caption,
                            ),
                            color = AionTheme.colors.statusDestructive,
                            style = AionTheme.typography.caption,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (descriptiveRows != null) {
                        StatisticsAnswersCard(rows = descriptiveRows)
                    }
                    StatisticsTypedField(
                        label = FIELD_POINTS_LABEL,
                        placeholder = FIELD_POINTS_PLACEHOLDER,
                        value = state.pointsText,
                        focused = state.focused == StatisticsField.POINTS,
                        onValueChange = {
                            viewModel.onAction(StatisticsAction.SetText(StatisticsField.POINTS, it))
                        },
                        onFocus = {
                            viewModel.onAction(StatisticsAction.FocusField(StatisticsField.POINTS))
                        },
                    )
                    StatisticsNumericField(
                        label = FIELD_PREDICTION_LABEL,
                        value = state.predictionXText.ifEmpty { STATISTICS_PLACEHOLDER },
                        focused = state.focused == StatisticsField.PREDICTION_X,
                        onClick = { onFocusNumericField(StatisticsField.PREDICTION_X) },
                    )
                    if (answers.regressionRefusal != null) {
                        Text(
                            text = AionTheme.typography.displayText(
                                answers.regressionRefusal,
                                AionTypeScale.caption,
                            ),
                            color = AionTheme.colors.statusDestructive,
                            style = AionTheme.typography.caption,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (regressionRows != null) {
                        StatisticsAnswersCard(rows = regressionRows)
                    }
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
 * field-editing meaning here (swap, done) answers `null` and edits nothing. Every keypad
 * screen restates its own.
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

/** One typed list field: its caption above the typed text, lit while it holds focus. */
@Composable
private fun StatisticsTypedField(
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
            .clip(RoundedCornerShape(STATISTICS_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(STATISTICS_CARD_RADIUS),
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
            singleLine = false,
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
private fun StatisticsNumericField(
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
            .clip(RoundedCornerShape(STATISTICS_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(STATISTICS_CARD_RADIUS),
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

/** One answers card: the core's labelled rows, label left and value right-aligned. */
@Composable
private fun StatisticsAnswersCard(rows: List<AnswerRow>) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(STATISTICS_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(STATISTICS_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        rows.forEach { row ->
            StatisticsAnswerRow(row = row)
        }
    }
}

/** One answer row: label left, value right-aligned, one line or ellipsis. */
@Composable
private fun StatisticsAnswerRow(row: AnswerRow) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = AionTheme.typography.displayText(row.label, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(row.value, AionTypeScale.drawerItem),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
