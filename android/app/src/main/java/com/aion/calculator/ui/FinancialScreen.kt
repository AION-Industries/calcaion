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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aion.calculator.core.CONVENTIONS_NOTE
import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.FINANCIAL_BREAK_EVEN_LABEL
import com.aion.calculator.core.FINANCIAL_GROWTH_LABEL
import com.aion.calculator.core.FINANCIAL_PAYMENT_LABEL
import com.aion.calculator.core.FINANCIAL_ROI_LABEL
import com.aion.calculator.core.FINANCIAL_SIMPLE_LABEL
import com.aion.calculator.core.FINANCIAL_TOTAL_INTEREST_LABEL
import com.aion.calculator.core.FinancialAction
import com.aion.calculator.core.FinancialAnswers
import com.aion.calculator.core.FinancialCore
import com.aion.calculator.core.FinancialField
import com.aion.calculator.core.ScheduleRow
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
import com.aion.calculator.settings.AppSettings

/** The screen's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val FINANCIAL_TITLE = "Financial"

/** The fields' captions, in the order the tools read them: loan, growth, ROI, break-even. */
private const val FIELD_PRINCIPAL_LABEL = "Principal"
private const val FIELD_RATE_LABEL = "Annual rate (%)"
private const val FIELD_MONTHS_LABEL = "Term (months)"
private const val FIELD_YEARS_LABEL = "Years"
private const val FIELD_CONTRIBUTION_LABEL = "Monthly contribution"
private const val FIELD_COST_LABEL = "Cost"
private const val FIELD_FINAL_VALUE_LABEL = "Final value"
private const val FIELD_FIXED_LABEL = "Fixed costs"
private const val FIELD_PRICE_LABEL = "Price per unit"
private const val FIELD_VARIABLE_LABEL = "Variable cost per unit"

/** The schedule card's heading row: what each column of a month's row means. */
private const val SCHEDULE_HEADER = "Month · Payment · Interest · Balance"

/** The placeholder drawn for a field value or an answer that does not exist yet. */
private const val FINANCIAL_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the number-theory fields use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards and the answers cards share the matte preview's eighteen-dp corners. */
private val FINANCIAL_CARD_RADIUS = 18.dp

/** The schedule list's bounded height inside the page's own scroll, a month column tall enough. */
private val SCHEDULE_LIST_HEIGHT = 320.dp

/**
 * The financial screen: the loan first with its conventions stated, then the growth, ROI and
 * break-even mini-tools beside it (Phase 5, D-P5-4).
 *
 * ## Matte, aurora-backed, and sheet-driven like every screen here
 *
 * **The screen sits on the accent aurora** and its own surfaces are ordinary opaque raised
 * cards. Every field is a number, so **tapping one focuses it and opens the converter sheet** —
 * the number-theory arrangement, dispatched through the converter's own [convertActionFor]
 * table, with the back handler, tab-bar report and dispose reset the keypad screens all share.
 *
 * ## The conventions are on screen because the cents are exact
 *
 * **The conventions note sits under the loan fields, above every answer it governs**: a nominal
 * annual rate compounded monthly, equal end-of-month payments, each month's interest rounded
 * to cents before the principal portion is taken. The schedule that follows is a lazy list of
 * the core's own rows — month, payment, interest, balance — because a 360-month loan drawn as
 * an eager column would compose its whole year-count before the first row settled.
 */
@Composable
internal fun FinancialScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val viewModel: FinancialViewModel = viewModel(factory = remember { FinancialViewModel.factory() })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = FinancialCore.answers(state)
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
        // **The sheet edits whichever field is focused, through the converter's own dispatch.**
        val field = state.focused
        val current = when (field) {
            FinancialField.PRINCIPAL -> state.principalText
            FinancialField.RATE -> state.rateText
            FinancialField.MONTHS -> state.monthsText
            FinancialField.YEARS -> state.yearsText
            FinancialField.CONTRIBUTION -> state.contributionText
            FinancialField.COST -> state.costText
            FinancialField.GAIN -> state.gainText
            FinancialField.FIXED -> state.fixedText
            FinancialField.PRICE -> state.priceText
            FinancialField.VARIABLE -> state.variableText
        }
        editedNumericText(current, spec)?.let { text ->
            viewModel.onAction(FinancialAction.SetText(field, text))
        }
    }

    val onFocusField: (FinancialField) -> Unit = { field ->
        viewModel.onAction(FinancialAction.FocusField(field))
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
                    ScreenHeader(title = FINANCIAL_TITLE, onClose = onClose)
                    FinancialNumericField(
                        label = FIELD_PRINCIPAL_LABEL,
                        value = state.principalText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.PRINCIPAL,
                        onClick = { onFocusField(FinancialField.PRINCIPAL) },
                    )
                    FinancialNumericField(
                        label = FIELD_RATE_LABEL,
                        value = state.rateText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.RATE,
                        onClick = { onFocusField(FinancialField.RATE) },
                    )
                    FinancialNumericField(
                        label = FIELD_MONTHS_LABEL,
                        value = state.monthsText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.MONTHS,
                        onClick = { onFocusField(FinancialField.MONTHS) },
                    )
                    Text(
                        text = AionTheme.typography.displayText(
                            CONVENTIONS_NOTE,
                            AionTypeScale.caption,
                        ),
                        color = AionTheme.colors.textSecondary,
                        style = AionTheme.typography.caption,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FinancialNumericField(
                        label = FIELD_YEARS_LABEL,
                        value = state.yearsText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.YEARS,
                        onClick = { onFocusField(FinancialField.YEARS) },
                    )
                    FinancialNumericField(
                        label = FIELD_CONTRIBUTION_LABEL,
                        value = state.contributionText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.CONTRIBUTION,
                        onClick = { onFocusField(FinancialField.CONTRIBUTION) },
                    )
                    FinancialNumericField(
                        label = FIELD_COST_LABEL,
                        value = state.costText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.COST,
                        onClick = { onFocusField(FinancialField.COST) },
                    )
                    FinancialNumericField(
                        label = FIELD_FINAL_VALUE_LABEL,
                        value = state.gainText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.GAIN,
                        onClick = { onFocusField(FinancialField.GAIN) },
                    )
                    FinancialNumericField(
                        label = FIELD_FIXED_LABEL,
                        value = state.fixedText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.FIXED,
                        onClick = { onFocusField(FinancialField.FIXED) },
                    )
                    FinancialNumericField(
                        label = FIELD_PRICE_LABEL,
                        value = state.priceText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.PRICE,
                        onClick = { onFocusField(FinancialField.PRICE) },
                    )
                    FinancialNumericField(
                        label = FIELD_VARIABLE_LABEL,
                        value = state.variableText.ifEmpty { FINANCIAL_PLACEHOLDER },
                        focused = state.focused == FinancialField.VARIABLE,
                        onClick = { onFocusField(FinancialField.VARIABLE) },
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
                    FinancialLoanAnswersCard(answers = answers)
                    if (answers.schedule.isNotEmpty()) {
                        FinancialScheduleCard(schedule = answers.schedule)
                    }
                    FinancialToolsAnswersCard(answers = answers)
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

/** One tappable numeric field: its caption above its digits, lit when the keypad aims at it. */
@Composable
private fun FinancialNumericField(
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
            .clip(RoundedCornerShape(FINANCIAL_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(FINANCIAL_CARD_RADIUS),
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

/** The loan's headline answers: the equal monthly payment and what the term costs in interest. */
@Composable
private fun FinancialLoanAnswersCard(answers: FinancialAnswers) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FINANCIAL_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(FINANCIAL_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        FinancialAnswerRow(FINANCIAL_PAYMENT_LABEL to answers.paymentText)
        FinancialAnswerRow(FINANCIAL_TOTAL_INTEREST_LABEL to answers.totalInterestText)
    }
}

/** The growth, simple-interest, ROI and break-even answers, one row per mini-tool. */
@Composable
private fun FinancialToolsAnswersCard(answers: FinancialAnswers) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FINANCIAL_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(FINANCIAL_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        FinancialAnswerRow(FINANCIAL_GROWTH_LABEL to answers.growthText)
        FinancialAnswerRow(FINANCIAL_SIMPLE_LABEL to answers.simpleText)
        FinancialAnswerRow(FINANCIAL_ROI_LABEL to answers.roiText)
        FinancialAnswerRow(FINANCIAL_BREAK_EVEN_LABEL to answers.breakEvenText)
    }
}

/**
 * The amortisation schedule itself: **a lazy list of the core's own rows**, month, payment,
 * interest and balance, values right-aligned — bounded in height inside the page's scroll so
 * redeeming a 1,200-month schedule composes a screenful, not the whole term.
 */
@Composable
private fun FinancialScheduleCard(schedule: List<ScheduleRow>) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FINANCIAL_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(FINANCIAL_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(SCHEDULE_HEADER, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(SCHEDULE_LIST_HEIGHT),
            verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
        ) {
            items(schedule) { row ->
                FinancialScheduleRow(row = row)
            }
        }
    }
}

/** One month of the schedule: its number, then payment, interest and balance, all exact cents. */
@Composable
private fun FinancialScheduleRow(row: ScheduleRow) {
    val colors = AionTheme.colors
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = AionTheme.typography.displayText(row.month.toString(), AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(
                NumberFormatter.format(row.payment),
                AionTypeScale.caption,
            ),
            color = colors.textPrimary,
            style = AionTheme.typography.caption,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = AionTheme.typography.displayText(
                NumberFormatter.format(row.interest),
                AionTypeScale.caption,
            ),
            color = colors.textPrimary,
            style = AionTheme.typography.caption,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = AionTheme.typography.displayText(
                NumberFormatter.format(row.balance),
                AionTypeScale.caption,
            ),
            color = colors.textPrimary,
            style = AionTheme.typography.caption,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** One answer row: label left, value right-aligned, the placeholder when there is no value. */
@Composable
private fun FinancialAnswerRow(row: Pair<String, String?>) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = AionTheme.typography.displayText(row.first, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(
                row.second ?: FINANCIAL_PLACEHOLDER,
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
