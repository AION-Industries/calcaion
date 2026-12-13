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
import com.aion.calculator.core.DT_AGE_LABEL
import com.aion.calculator.core.DT_DAYS_BETWEEN_LABEL
import com.aion.calculator.core.DT_DAY_OF_YEAR_LABEL
import com.aion.calculator.core.DT_ISO_WEEK_LABEL
import com.aion.calculator.core.DT_SHIFTED_LABEL
import com.aion.calculator.core.DateTimeAction
import com.aion.calculator.core.DateTimeAnswers
import com.aion.calculator.core.DateTimeCore
import com.aion.calculator.core.DateTimeField
import com.aion.calculator.core.dateTimeActionFor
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
private const val DATE_TIME_TITLE = "Date & Time"

/** The two date fields' captions, in the order the answers read them. */
private const val FIRST_DATE_LABEL = "First date"
private const val SECOND_DATE_LABEL = "Second date"

/** The placeholder inside an empty date field: the strict ISO shape the core reads. */
private const val DATE_PLACEHOLDER = "yyyy-MM-dd"

/** The Today chip's label, on each date field. */
private const val TODAY_LABEL = "Today"

/**
 * The working-days field's caption, stating the weekend rule beside the field it governs:
 * **Saturday and Sunday are skipped, and nothing else is** (D-P4-6).
 */
private const val WORKDAYS_CAPTION = "Working days to add (Sat/Sun skipped)"

/** The placeholder drawn for an answer that does not exist yet. */
private const val DATE_TIME_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the matrix actions use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The date fields and the answers card share the matte preview's eighteen-dp corners. */
private val DATE_TIME_CARD_RADIUS = 18.dp

/**
 * The date-and-time screen: two ISO date texts, a working-day shift over the converter's keypad
 * sheet, and the answers card below them (Phase 4, D-P4-6).
 *
 * ## Matte, aurora-backed, and typed like its sibling screens
 *
 * **The screen sits on the accent aurora** and its own surfaces are ordinary opaque raised
 * cards. The dates are **typed** — a [BasicTextField] on each, the geometry search field's
 * arrangement — because a date has dashes a keypad would only have to spell digit by digit,
 * and the Today chip beside each field is the one-tap way to stop typing. The shift is the
 * opposite: **tapping its card opens the converter sheet**, dispatched through
 * [dateTimeActionFor], with the back handler, tab-bar report and dispose reset the keypad
 * screens all share.
 *
 * ## A calendar day, and nothing more
 *
 * **No timezone, no DST, no holidays, no picker** — the core reads strict ISO text and refuses
 * a rolled-over day rather than inventing one, and the weekend is Saturday/Sunday, stated on
 * screen in the shift's caption. The answers describe FIRST, and measure FIRST to SECOND;
 * reversing the two gives a negative days-between and no age, which is the signed answer
 * stated honestly rather than hidden.
 */
@Composable
internal fun DateTimeScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val viewModel: DateTimeViewModel = viewModel(factory = remember { DateTimeViewModel.factory() })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = DateTimeCore.answers(state)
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
        dateTimeActionFor(spec)?.let(viewModel::onAction)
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
                    ScreenHeader(title = DATE_TIME_TITLE, onClose = onClose)
                    DateTimeDateField(
                        label = FIRST_DATE_LABEL,
                        value = state.firstText,
                        focused = state.focused == DateTimeField.FIRST,
                        onValueChange = {
                            viewModel.onAction(DateTimeAction.SetText(DateTimeField.FIRST, it))
                        },
                        onFocus = {
                            viewModel.onAction(DateTimeAction.FocusField(DateTimeField.FIRST))
                        },
                        onToday = { viewModel.setToday(DateTimeField.FIRST) },
                    )
                    DateTimeDateField(
                        label = SECOND_DATE_LABEL,
                        value = state.secondText,
                        focused = state.focused == DateTimeField.SECOND,
                        onValueChange = {
                            viewModel.onAction(DateTimeAction.SetText(DateTimeField.SECOND, it))
                        },
                        onFocus = {
                            viewModel.onAction(DateTimeAction.FocusField(DateTimeField.SECOND))
                        },
                        onToday = { viewModel.setToday(DateTimeField.SECOND) },
                    )
                    DateTimeWorkdaysField(
                        value = state.workdaysText.ifEmpty { DATE_TIME_PLACEHOLDER },
                        focused = state.focused == DateTimeField.WORKDAYS,
                        onClick = {
                            viewModel.onAction(DateTimeAction.FocusField(DateTimeField.WORKDAYS))
                            sheetOpen = true
                        },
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
                    DateTimeAnswersCard(answers = answers)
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

/** One typed date field: its caption, its text, and the Today chip that fills it in one tap. */
@Composable
private fun DateTimeDateField(
    label: String,
    value: String,
    focused: Boolean,
    onValueChange: (String) -> Unit,
    onFocus: () -> Unit,
    onToday: () -> Unit,
) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DATE_TIME_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(DATE_TIME_CARD_RADIUS),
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
        ) {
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
                    .weight(1f)
                    .heightIn(min = MINIMUM_TARGET_HEIGHT)
                    .onFocusChanged { if (it.isFocused) onFocus() }
                    .semantics { contentDescription = label },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = type.displayText(DATE_PLACEHOLDER, AionTypeScale.keyLabel),
                                color = colors.textTertiary,
                                style = type.keyLabel,
                            )
                        }
                        inner()
                    }
                },
            )
            DateTimeTodayChip(onClick = onToday)
        }
    }
}

/** The Today chip: one tap replaces the field's text with today's ISO date. */
@Composable
private fun DateTimeTodayChip(onClick: () -> Unit) {
    val colors = AionTheme.colors
    Box(
        modifier = Modifier
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(colors.accentPrimary)
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = TODAY_LABEL }
            .padding(horizontal = AionSpacing.keyGap),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(TODAY_LABEL, AionTypeScale.drawerItem),
            style = AionTheme.typography.drawerItem,
            color = colors.textOnAccent,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/**
 * The shift field: typed on the keypad sheet, never by keyboard — a whole number of days is the
 * one input here a keypad spells better than a text field, and its caption states the rule.
 */
@Composable
private fun DateTimeWorkdaysField(
    value: String,
    focused: Boolean,
    onClick: () -> Unit,
) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(DATE_TIME_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(DATE_TIME_CARD_RADIUS),
            )
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = WORKDAYS_CAPTION }
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(WORKDAYS_CAPTION, AionTypeScale.caption),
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
 * Every row the answers can show: age and days-between measure FIRST to SECOND; the shift and
 * the two calendar rows describe FIRST. A row with no answer yet draws the placeholder beside
 * an unset refusal — the user is still typing, which is not an error.
 */
@Composable
private fun DateTimeAnswersCard(answers: DateTimeAnswers) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DATE_TIME_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(DATE_TIME_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        DateTimeAnswerRow(DT_AGE_LABEL to answers.age)
        DateTimeAnswerRow(DT_DAYS_BETWEEN_LABEL to answers.daysBetween)
        DateTimeAnswerRow(DT_SHIFTED_LABEL to answers.shifted)
        DateTimeAnswerRow(DT_ISO_WEEK_LABEL to answers.isoWeek)
        DateTimeAnswerRow(DT_DAY_OF_YEAR_LABEL to answers.dayOfYear)
    }
}

/** One answer row: label left, value right-aligned, the placeholder when there is no value. */
@Composable
private fun DateTimeAnswerRow(row: Pair<String, String?>) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = AionTheme.typography.displayText(row.first, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(
                row.second ?: DATE_TIME_PLACEHOLDER,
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
