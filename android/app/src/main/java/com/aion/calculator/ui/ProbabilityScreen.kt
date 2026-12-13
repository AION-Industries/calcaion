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
import com.aion.calculator.core.Distribution
import com.aion.calculator.core.NormalInput
import com.aion.calculator.core.PROBABILITY_NUMERICAL_NOTE
import com.aion.calculator.core.ProbabilityAction
import com.aion.calculator.core.ProbabilityCore
import com.aion.calculator.core.ProbabilityField
import com.aion.calculator.core.ProbabilityMode
import com.aion.calculator.core.ProbabilityTool
import com.aion.calculator.core.ProbabilityUiState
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
private const val PROBABILITY_TITLE = "Probability"

/** The mode toggle's two readings: the distributions proper, or the three tools (§5.2). */
private const val MODE_DISTRIBUTIONS_LABEL = "Distributions"
private const val MODE_TOOLS_LABEL = "Tools"

/** The tool chips' labels (§5.2). */
private const val TOOL_CONDITIONAL_LABEL = "Conditional"
private const val TOOL_BAYES_LABEL = "Bayes"
private const val TOOL_EXPECTED_VALUE_LABEL = "Expected value"

/** The normal's value-or-z toggle (§5.3): the evaluated field holds an x or a z. */
private const val NORMAL_X_LABEL = "x"
private const val NORMAL_Z_LABEL = "z"

/** The parameter captions, spelled as the refusals speak them, with the meaning beside. */
private const val FIELD_N_LABEL = "n (trials)"
private const val FIELD_P_LABEL = "p (success probability)"
private const val FIELD_K_LABEL = "k"
private const val FIELD_LAMBDA_LABEL = "lambda (mean)"
private const val FIELD_MU_LABEL = "mu (mean)"
private const val FIELD_SIGMA_LABEL = "sigma (SD)"
private const val FIELD_EXPONENTIAL_LAMBDA_LABEL = "lambda (rate)"
private const val FIELD_X_LABEL = "x"
private const val FIELD_BIG_N_LABEL = "N (population)"
private const val FIELD_BIG_K_LABEL = "K (successes in population)"
private const val FIELD_DRAW_LABEL = "n (draws)"
private const val FIELD_COND_PA_LABEL = "P(A)"
private const val FIELD_COND_PB_LABEL = "P(B)"
private const val FIELD_COND_PAB_LABEL = "P(A and B)"
private const val FIELD_BAYES_PA_LABEL = "P(A)"
private const val FIELD_BAYES_PBA_LABEL = "P(B|A)"
private const val FIELD_BAYES_PNOTBA_LABEL = "P(B|not A)"

/** The typed expected-value table's caption and worked placeholder (D-P6-2). */
private const val FIELD_EV_LABEL = "Value, probability pairs"
private const val FIELD_EV_PLACEHOLDER = "(10, 0.5), (20, 0.5)"

/** The placeholder drawn for a keypad field with nothing in it yet. */
private const val PROBABILITY_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the statistics fields use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards, chips and the answers card share the matte preview's eighteen-dp corners. */
private val PROBABILITY_CARD_RADIUS = 18.dp

/**
 * The probability screen: six distributions and three tools behind one Distributions/Tools
 * toggle, every parameter a keypad field and the expected-value table typed text (Phase 6,
 * D-P6-1/D-P6-2).
 *
 * ## Matte, aurora-backed, sheet-driven where short
 *
 * **The screen sits on the accent aurora** and its surfaces are ordinary opaque raised cards.
 * Tapping a parameter field focuses it and opens the converter sheet, dispatched through
 * the converter's own [convertActionFor] table, with the back handler, tab-bar report and
 * dispose reset the keypad screens all share; the one typed field is the expected-value
 * table, pasted pairs being its natural input.
 *
 * ## Exact answers exact, numerical answers say so
 *
 * **The results card carries the accuracy sentence whenever the answers are numerical**
 * (D-P6-4): Poisson, exponential and normal forms are transcendental and ride `Double`
 * behind `erf`, so a reader who reproduces them deserves the claim on screen, while the
 * exact `BigDecimal`/`BigInteger` answers carry no such note.
 */
@Composable
internal fun ProbabilityScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val viewModel: ProbabilityViewModel = viewModel(factory = remember { ProbabilityViewModel.factory() })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = ProbabilityCore.answers(state)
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
        // **The sheet edits whichever parameter field is focused, through the converter's own
        // dispatch.** The expected-value table is typed text and never reaches this lambda.
        val field = state.focused
        if (field != ProbabilityField.EV_TABLE) {
            editedNumericText(textForField(state, field), spec)?.let { text ->
                viewModel.onAction(ProbabilityAction.SetText(field, text))
            }
        }
    }

    val onFocusNumericField: (ProbabilityField) -> Unit = { field ->
        viewModel.onAction(ProbabilityAction.FocusField(field))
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
                    ScreenHeader(title = PROBABILITY_TITLE, onClose = onClose)
                    ProbabilityModeToggle(
                        mode = state.mode,
                        onSelect = { viewModel.onAction(ProbabilityAction.SetMode(it)) },
                    )
                    when (state.mode) {
                        ProbabilityMode.DISTRIBUTIONS -> {
                            ProbabilityDistributionChips(
                                distribution = state.distribution,
                                onSelect = {
                                    viewModel.onAction(ProbabilityAction.SetDistribution(it))
                                },
                            )
                            when (state.distribution) {
                                Distribution.BINOMIAL -> {
                                    ProbabilityNumericField(
                                        label = FIELD_N_LABEL,
                                        value = state.nText,
                                        focused = state.focused == ProbabilityField.N,
                                        onClick = { onFocusNumericField(ProbabilityField.N) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_P_LABEL,
                                        value = state.pText,
                                        focused = state.focused == ProbabilityField.P,
                                        onClick = { onFocusNumericField(ProbabilityField.P) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_K_LABEL,
                                        value = state.kText,
                                        focused = state.focused == ProbabilityField.K,
                                        onClick = { onFocusNumericField(ProbabilityField.K) },
                                    )
                                }
                                Distribution.POISSON -> {
                                    ProbabilityNumericField(
                                        label = FIELD_LAMBDA_LABEL,
                                        value = state.lambdaText,
                                        focused = state.focused == ProbabilityField.LAMBDA,
                                        onClick = { onFocusNumericField(ProbabilityField.LAMBDA) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_K_LABEL,
                                        value = state.kText,
                                        focused = state.focused == ProbabilityField.K,
                                        onClick = { onFocusNumericField(ProbabilityField.K) },
                                    )
                                }
                                Distribution.NORMAL -> {
                                    ProbabilityNumericField(
                                        label = FIELD_MU_LABEL,
                                        value = state.muText,
                                        focused = state.focused == ProbabilityField.MU,
                                        onClick = { onFocusNumericField(ProbabilityField.MU) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_SIGMA_LABEL,
                                        value = state.sigmaText,
                                        focused = state.focused == ProbabilityField.SIGMA,
                                        onClick = { onFocusNumericField(ProbabilityField.SIGMA) },
                                    )
                                    ProbabilityNormalInputToggle(
                                        input = state.normalInput,
                                        onSelect = {
                                            viewModel.onAction(ProbabilityAction.SetNormalInput(it))
                                        },
                                    )
                                    ProbabilityNumericField(
                                        label = if (state.normalInput == NormalInput.X) {
                                            FIELD_X_LABEL
                                        } else {
                                            NORMAL_Z_LABEL
                                        },
                                        value = state.valueText,
                                        focused = state.focused == ProbabilityField.VALUE,
                                        onClick = { onFocusNumericField(ProbabilityField.VALUE) },
                                    )
                                }
                                Distribution.EXPONENTIAL -> {
                                    ProbabilityNumericField(
                                        label = FIELD_EXPONENTIAL_LAMBDA_LABEL,
                                        value = state.lambdaText,
                                        focused = state.focused == ProbabilityField.LAMBDA,
                                        onClick = { onFocusNumericField(ProbabilityField.LAMBDA) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_X_LABEL,
                                        value = state.valueText,
                                        focused = state.focused == ProbabilityField.VALUE,
                                        onClick = { onFocusNumericField(ProbabilityField.VALUE) },
                                    )
                                }
                                Distribution.GEOMETRIC -> {
                                    ProbabilityNumericField(
                                        label = FIELD_P_LABEL,
                                        value = state.pText,
                                        focused = state.focused == ProbabilityField.P,
                                        onClick = { onFocusNumericField(ProbabilityField.P) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_K_LABEL,
                                        value = state.kText,
                                        focused = state.focused == ProbabilityField.K,
                                        onClick = { onFocusNumericField(ProbabilityField.K) },
                                    )
                                }
                                Distribution.HYPERGEOMETRIC -> {
                                    ProbabilityNumericField(
                                        label = FIELD_BIG_N_LABEL,
                                        value = state.bigNText,
                                        focused = state.focused == ProbabilityField.BIG_N,
                                        onClick = { onFocusNumericField(ProbabilityField.BIG_N) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_BIG_K_LABEL,
                                        value = state.bigKText,
                                        focused = state.focused == ProbabilityField.BIG_K,
                                        onClick = { onFocusNumericField(ProbabilityField.BIG_K) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_DRAW_LABEL,
                                        value = state.nText,
                                        focused = state.focused == ProbabilityField.N,
                                        onClick = { onFocusNumericField(ProbabilityField.N) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_K_LABEL,
                                        value = state.kText,
                                        focused = state.focused == ProbabilityField.K,
                                        onClick = { onFocusNumericField(ProbabilityField.K) },
                                    )
                                }
                            }
                        }
                        ProbabilityMode.TOOLS -> {
                            ProbabilityToolChips(
                                tool = state.tool,
                                onSelect = { viewModel.onAction(ProbabilityAction.SetTool(it)) },
                            )
                            when (state.tool) {
                                ProbabilityTool.CONDITIONAL -> {
                                    ProbabilityNumericField(
                                        label = FIELD_COND_PA_LABEL,
                                        value = state.condPaText,
                                        focused = state.focused == ProbabilityField.COND_PA,
                                        onClick = { onFocusNumericField(ProbabilityField.COND_PA) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_COND_PB_LABEL,
                                        value = state.condPbText,
                                        focused = state.focused == ProbabilityField.COND_PB,
                                        onClick = { onFocusNumericField(ProbabilityField.COND_PB) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_COND_PAB_LABEL,
                                        value = state.condPabText,
                                        focused = state.focused == ProbabilityField.COND_PAB,
                                        onClick = { onFocusNumericField(ProbabilityField.COND_PAB) },
                                    )
                                }
                                ProbabilityTool.BAYES -> {
                                    ProbabilityNumericField(
                                        label = FIELD_BAYES_PA_LABEL,
                                        value = state.bayesPaText,
                                        focused = state.focused == ProbabilityField.BAYES_PA,
                                        onClick = { onFocusNumericField(ProbabilityField.BAYES_PA) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_BAYES_PBA_LABEL,
                                        value = state.bayesPbaText,
                                        focused = state.focused == ProbabilityField.BAYES_PBA,
                                        onClick = { onFocusNumericField(ProbabilityField.BAYES_PBA) },
                                    )
                                    ProbabilityNumericField(
                                        label = FIELD_BAYES_PNOTBA_LABEL,
                                        value = state.bayesPnotbaText,
                                        focused = state.focused == ProbabilityField.BAYES_PNOTBA,
                                        onClick = { onFocusNumericField(ProbabilityField.BAYES_PNOTBA) },
                                    )
                                }
                                ProbabilityTool.EXPECTED_VALUE -> {
                                    ProbabilityTypedField(
                                        label = FIELD_EV_LABEL,
                                        placeholder = FIELD_EV_PLACEHOLDER,
                                        value = state.evTableText,
                                        focused = state.focused == ProbabilityField.EV_TABLE,
                                        onValueChange = {
                                            viewModel.onAction(
                                                ProbabilityAction.SetText(ProbabilityField.EV_TABLE, it),
                                            )
                                        },
                                        onFocus = {
                                            viewModel.onAction(
                                                ProbabilityAction.FocusField(ProbabilityField.EV_TABLE),
                                            )
                                        },
                                    )
                                }
                            }
                        }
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
                    if (answers.rows.isNotEmpty()) {
                        ProbabilityAnswersCard(rows = answers.rows, numerical = answers.numerical)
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

/** The text the keypad currently edits: the focused field's own, read off the state. */
private fun textForField(state: ProbabilityUiState, field: ProbabilityField): String = when (field) {
    ProbabilityField.N -> state.nText
    ProbabilityField.P -> state.pText
    ProbabilityField.K -> state.kText
    ProbabilityField.LAMBDA -> state.lambdaText
    ProbabilityField.MU -> state.muText
    ProbabilityField.SIGMA -> state.sigmaText
    ProbabilityField.VALUE -> state.valueText
    ProbabilityField.BIG_N -> state.bigNText
    ProbabilityField.BIG_K -> state.bigKText
    ProbabilityField.COND_PA -> state.condPaText
    ProbabilityField.COND_PB -> state.condPbText
    ProbabilityField.COND_PAB -> state.condPabText
    ProbabilityField.BAYES_PA -> state.bayesPaText
    ProbabilityField.BAYES_PBA -> state.bayesPbaText
    ProbabilityField.BAYES_PNOTBA -> state.bayesPnotbaText
    ProbabilityField.EV_TABLE -> state.evTableText
}

/** One distribution's chip label: the distribution's own name, as the core answers spell it. */
private fun distributionLabel(distribution: Distribution): String = when (distribution) {
    Distribution.BINOMIAL -> "Binomial"
    Distribution.POISSON -> "Poisson"
    Distribution.NORMAL -> "Normal"
    Distribution.EXPONENTIAL -> "Exponential"
    Distribution.GEOMETRIC -> "Geometric"
    Distribution.HYPERGEOMETRIC -> "Hypergeometric"
}

/** One tool's chip label: the tool's own name. */
private fun toolLabel(tool: ProbabilityTool): String = when (tool) {
    ProbabilityTool.CONDITIONAL -> TOOL_CONDITIONAL_LABEL
    ProbabilityTool.BAYES -> TOOL_BAYES_LABEL
    ProbabilityTool.EXPECTED_VALUE -> TOOL_EXPECTED_VALUE_LABEL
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

/** The mode toggle: distributions or tools, the chosen one filled with the accent. */
@Composable
private fun ProbabilityModeToggle(
    mode: ProbabilityMode,
    onSelect: (ProbabilityMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        ProbabilityChip(
            label = MODE_DISTRIBUTIONS_LABEL,
            selected = mode == ProbabilityMode.DISTRIBUTIONS,
            modifier = Modifier.weight(1f),
        ) {
            onSelect(ProbabilityMode.DISTRIBUTIONS)
        }
        ProbabilityChip(
            label = MODE_TOOLS_LABEL,
            selected = mode == ProbabilityMode.TOOLS,
            modifier = Modifier.weight(1f),
        ) {
            onSelect(ProbabilityMode.TOOLS)
        }
    }
}

/** The six distribution chips, three to a row in the core's §5.1 order. */
@Composable
private fun ProbabilityDistributionChips(
    distribution: Distribution,
    onSelect: (Distribution) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Distribution.entries.chunked(3).forEach { rowDistributions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                rowDistributions.forEach { candidate ->
                    ProbabilityChip(
                        label = distributionLabel(candidate),
                        selected = distribution == candidate,
                        modifier = Modifier.weight(1f),
                    ) {
                        onSelect(candidate)
                    }
                }
                if (rowDistributions.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** The three tool chips in one row. */
@Composable
private fun ProbabilityToolChips(
    tool: ProbabilityTool,
    onSelect: (ProbabilityTool) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        ProbabilityTool.entries.forEach { candidate ->
            ProbabilityChip(
                label = toolLabel(candidate),
                selected = tool == candidate,
                modifier = Modifier.weight(1f),
            ) {
                onSelect(candidate)
            }
        }
    }
}

/** The normal's x-or-z toggle (§5.3): what the evaluated field holds. */
@Composable
private fun ProbabilityNormalInputToggle(
    input: NormalInput,
    onSelect: (NormalInput) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        ProbabilityChip(
            label = NORMAL_X_LABEL,
            selected = input == NormalInput.X,
            modifier = Modifier.weight(1f),
        ) {
            onSelect(NormalInput.X)
        }
        ProbabilityChip(
            label = NORMAL_Z_LABEL,
            selected = input == NormalInput.Z,
            modifier = Modifier.weight(1f),
        ) {
            onSelect(NormalInput.Z)
        }
    }
}

/** One pill chip: accent-filled when [selected], the neutral raised fill otherwise, at the touch floor. */
@Composable
private fun ProbabilityChip(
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

/** One typed field: its caption above the typed text, lit while it holds focus. */
@Composable
private fun ProbabilityTypedField(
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
            .clip(RoundedCornerShape(PROBABILITY_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(PROBABILITY_CARD_RADIUS),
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
private fun ProbabilityNumericField(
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
            .clip(RoundedCornerShape(PROBABILITY_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(PROBABILITY_CARD_RADIUS),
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
            text = AionTheme.typography.displayText(
                value.ifEmpty { PROBABILITY_PLACEHOLDER },
                AionTypeScale.keyLabel,
            ),
            color = colors.textPrimary,
            style = AionTheme.typography.keyLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The results card: the core's labelled rows, and — while the answers are numerical — the
 * accuracy sentence beneath them (D-P6-4), so a transcendental answer never dresses as exact.
 */
@Composable
private fun ProbabilityAnswersCard(
    rows: List<AnswerRow>,
    numerical: Boolean,
) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PROBABILITY_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(PROBABILITY_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        rows.forEach { row ->
            ProbabilityAnswerRow(row = row)
        }
        if (numerical) {
            Text(
                text = AionTheme.typography.displayText(
                    PROBABILITY_NUMERICAL_NOTE,
                    AionTypeScale.caption,
                ),
                color = colors.textSecondary,
                style = AionTheme.typography.caption,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** One answer row: label left, value right-aligned, one line or ellipsis. */
@Composable
private fun ProbabilityAnswerRow(row: AnswerRow) {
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
