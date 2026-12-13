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
import com.aion.calculator.core.NT_DIVISORS_LABEL
import com.aion.calculator.core.NT_FACTORS_LABEL
import com.aion.calculator.core.NT_GCD_LABEL
import com.aion.calculator.core.NT_LCM_LABEL
import com.aion.calculator.core.NT_NEXT_PRIME_LABEL
import com.aion.calculator.core.NT_NTH_PRIME_LABEL
import com.aion.calculator.core.NT_PERFECT_LABEL
import com.aion.calculator.core.NT_PREVIOUS_PRIME_LABEL
import com.aion.calculator.core.NT_PRIME_LABEL
import com.aion.calculator.core.NT_TOTIENT_LABEL
import com.aion.calculator.core.NumberTheoryAction
import com.aion.calculator.core.NumberTheoryAnswers
import com.aion.calculator.core.NumberTheoryField
import com.aion.calculator.core.numberTheoryActionFor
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
private const val NUMBER_THEORY_TITLE = "Number Theory"

/** The two field cards' captions: the engine names these two inputs `a` and `b`. */
private const val FIELD_A_LABEL = "A"
private const val FIELD_B_LABEL = "B"

/** The placeholder drawn for an empty field and for an answer that does not exist. */
private const val NUMBER_THEORY_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the matrix actions use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards and the answers card share the matte preview's eighteen-dp corners. */
private val NUMBER_THEORY_CARD_RADIUS = 18.dp

/**
 * The number-theory screen: two whole-number fields over the converter's keypad sheet, and the
 * answers card below them (Phase 4).
 *
 * ## Matte, aurora-backed, and sheet-driven like every screen here
 *
 * **The screen sits on the accent aurora** and its own surfaces are ordinary opaque raised
 * cards. **Tapping a field card focuses it and opens the sheet** — the Matrix cell-tap
 * arrangement, including the back handler that closes the sheet first, the tab-bar visibility
 * report keyed to the same fact that drives the sheet, and the dispose reset that guards
 * against leaving with the bar hidden.
 *
 * ## The answers are read, not recorded
 *
 * **No history writes** — the geometry precedent: live figures are read, not recorded, so this
 * screen holds no store and settles nothing. A row whose operation has no answer for the parsed
 * A draws its label with the placeholder dash beside an unset refusal, because the refusal and
 * the empty answer are different facts and the card states both without conflating them.
 */
@Composable
internal fun NumberTheoryScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val numberTheory = LocalAppContainer.current.numberTheoryCore
    val viewModel: NumberTheoryViewModel = viewModel(
        factory = remember(numberTheory) { NumberTheoryViewModel.factory(numberTheory) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = numberTheory.answers(state)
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
        numberTheoryActionFor(spec)?.let(viewModel::onAction)
    }

    val onFocusField: (NumberTheoryField) -> Unit = { field ->
        viewModel.onAction(NumberTheoryAction.FocusField(field))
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
                    ScreenHeader(title = NUMBER_THEORY_TITLE, onClose = onClose)
                    NumberTheoryFieldCard(
                        label = FIELD_A_LABEL,
                        value = state.inputA.ifEmpty { NUMBER_THEORY_PLACEHOLDER },
                        focused = state.focused == NumberTheoryField.A,
                        onClick = { onFocusField(NumberTheoryField.A) },
                    )
                    NumberTheoryFieldCard(
                        label = FIELD_B_LABEL,
                        value = state.inputB.ifEmpty { NUMBER_THEORY_PLACEHOLDER },
                        focused = state.focused == NumberTheoryField.B,
                        onClick = { onFocusField(NumberTheoryField.B) },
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
                    NumberTheoryAnswersCard(answers = answers)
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

/** One tappable field: its caption above its digits, lit when the keypad is aiming at it. */
@Composable
private fun NumberTheoryFieldCard(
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
            .clip(RoundedCornerShape(NUMBER_THEORY_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(NUMBER_THEORY_CARD_RADIUS),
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
 * Every row the answers can show, one per [NumberTheoryAnswers] field: label left, value
 * right-aligned, and the placeholder dash where the operation has no answer — the converter's
 * unit-row arrangement, because two answer lists drawn two ways would read as two tools.
 */
@Composable
private fun NumberTheoryAnswersCard(answers: NumberTheoryAnswers) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NUMBER_THEORY_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(NUMBER_THEORY_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        NumberTheoryAnswerRow(NT_PRIME_LABEL to answers.prime)
        NumberTheoryAnswerRow(NT_NEXT_PRIME_LABEL to answers.nextPrime)
        NumberTheoryAnswerRow(NT_PREVIOUS_PRIME_LABEL to answers.previousPrime)
        NumberTheoryAnswerRow(NT_NTH_PRIME_LABEL to answers.nthPrime)
        NumberTheoryAnswerRow(NT_FACTORS_LABEL to answers.factors)
        NumberTheoryAnswerRow(NT_DIVISORS_LABEL to answers.divisors)
        NumberTheoryAnswerRow(NT_TOTIENT_LABEL to answers.totient)
        NumberTheoryAnswerRow(NT_PERFECT_LABEL to answers.perfect)
        NumberTheoryAnswerRow(NT_GCD_LABEL to answers.gcd)
        NumberTheoryAnswerRow(NT_LCM_LABEL to answers.lcm)
    }
}

/** One answer row: label left, value right-aligned, the placeholder when there is no value. */
@Composable
private fun NumberTheoryAnswerRow(row: Pair<String, String?>) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = AionTheme.typography.displayText(row.first, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(
                row.second ?: NUMBER_THEORY_PLACEHOLDER,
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
