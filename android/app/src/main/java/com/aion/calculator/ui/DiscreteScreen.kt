package com.aion.calculator.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor as SolidCursorBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aion.calculator.core.AnswerRow
import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.DiscreteAction
import com.aion.calculator.core.DiscreteCore
import com.aion.calculator.core.DiscreteField
import com.aion.calculator.core.DiscreteSection
import com.aion.calculator.core.DiscreteUiState
import com.aion.calculator.core.DiscreteMath
import com.aion.calculator.core.ModularTool
import com.aion.calculator.core.ParsedGraph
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
import java.math.BigDecimal
import kotlin.math.min

/** The screen's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val DISCRETE_TITLE = "Discrete Mathematics"

/** The field captions, spelled as the refusals speak them, with the meaning beside. */
private const val FIELD_LOGIC_EXPR_LABEL = "Expression"
private const val FIELD_LOGIC_EXPR2_LABEL = "Compare with (optional)"
private const val FIELD_SET_A_LABEL = "Set A"
private const val FIELD_SET_B_LABEL = "Set B"
private const val FIELD_SET_U_LABEL = "Set U (universal)"
private const val FIELD_VERTICES_LABEL = "Vertices"
private const val FIELD_EDGES_LABEL = "Edges"
private const val FIELD_SOURCE_LABEL = "Source"
private const val FIELD_DEST_LABEL = "Destination"
private const val FIELD_INV_A_LABEL = "a"
private const val FIELD_INV_M_LABEL = "m"
private const val FIELD_GCD_A_LABEL = "a"
private const val FIELD_GCD_B_LABEL = "b"
private const val FIELD_CRT_PAIRS_LABEL = "Pairs (r, m)"
private const val FIELD_DLOG_G_LABEL = "g"
private const val FIELD_DLOG_H_LABEL = "h"
private const val FIELD_DLOG_P_LABEL = "p"
private const val FIELD_REC_ORDER_LABEL = "Order (k)"
private const val FIELD_REC_SEEDS_LABEL = "Seeds"
private const val FIELD_REC_COEFFS_LABEL = "Coefficients"
private const val FIELD_REC_N_LABEL = "n (term index)"
private const val FIELD_INFIX_LABEL = "Infix expression"

/** The typed fields' worked placeholders: one honest example of each list's spelling. */
private const val FIELD_LOGIC_EXPR_PLACEHOLDER = "P -> Q"
private const val FIELD_LOGIC_EXPR2_PLACEHOLDER = "~P | Q"
private const val FIELD_SET_A_PLACEHOLDER = "{1, 2, 3}"
private const val FIELD_SET_B_PLACEHOLDER = "{3, 4}"
private const val FIELD_SET_U_PLACEHOLDER = "{1, 2, 3, 4, 5}"
private const val FIELD_VERTICES_PLACEHOLDER = "A, B, C"
private const val FIELD_EDGES_PLACEHOLDER = "A-B, B-C:2"
private const val FIELD_SOURCE_PLACEHOLDER = "A"
private const val FIELD_DEST_PLACEHOLDER = "C"
private const val FIELD_CRT_PAIRS_PLACEHOLDER = "(2, 3), (3, 5)"
private const val FIELD_REC_SEEDS_PLACEHOLDER = "0, 1"
private const val FIELD_REC_COEFFS_PLACEHOLDER = "1, 1"
private const val FIELD_INFIX_PLACEHOLDER = "2 + 3 * 4"

/** The placeholder drawn for a keypad field with nothing in it yet. */
private const val DISCRETE_PLACEHOLDER = "—"

/** §4.10's touch floor, the same 48dp the hub rows and the probability fields use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards, chips and the answers card share the matte preview's eighteen-dp corners. */
private val DISCRETE_CARD_RADIUS = 18.dp

/** The graph drawing card's height — room for the settled layout at phone widths (spec §6). */
private val GRAPH_DRAWING_HEIGHT = 320.dp

/** One vertex node's radius: room for a short vertex label drawn inside it. */
private val GRAPH_NODE_RADIUS = 20.dp

/**
 * The fields the converter keypad sheet edits (D-P7-2): the modular scalars and the
 * recurrence order and term index. Every other field is typed text — a list, a pair
 * list, a vertex name — and a tap there aims the phone keyboard, not the sheet.
 */
private val KEYPAD_FIELDS = setOf(
    DiscreteField.INV_A,
    DiscreteField.INV_M,
    DiscreteField.GCD_A,
    DiscreteField.GCD_B,
    DiscreteField.DLOG_G,
    DiscreteField.DLOG_H,
    DiscreteField.DLOG_P,
    DiscreteField.REC_ORDER,
    DiscreteField.REC_N,
)

/**
 * The discrete mathematics screen: Logic, Sets, Graphs, Modular and Recurrences
 * behind section chips, each section's texts judged live by the stateless core
 * (Phase 7, D-P7-1/D-P7-2/D-P7-10).
 *
 * ## Matte, aurora-backed, typed where long and sheet-driven where short
 *
 * **The screen sits on the accent aurora** and its surfaces are ordinary opaque raised
 * cards. Long structured input — logic expressions, the three sets, graph vertices
 * and edges, the CRT pair list, recurrence seeds and coefficients, the infix
 * expression — is typed text on the phone keyboard, pasting being its natural input;
 * the short integer scalars (the modular a/m/g/h/p, the recurrence order and term
 * index) are tappable fields the converter sheet edits through the converter's own
 * [convertActionFor] table, with the back handler, tab-bar report and dispose reset
 * the keypad screens all share. Graph source and destination are short typed fields,
 * because vertex names are not numbers and cannot be typed on a digits-only sheet.
 *
 * ## The drawing is the entered graph, and the answers wrap
 *
 * **In Graphs the parsed graph draws above the answers card** (spec §6): node
 * positions from the core's own deterministic spring layout, mapped to pixels here
 * and nowhere else, every stroke and fill a theme token. **Answer values wrap to as
 * many lines as they need** — set and graph outputs are lists, and an ellipsis would
 * hide the tail of an answer behind a character that looks exact.
 */
@Composable
internal fun DiscreteScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val viewModel: DiscreteViewModel = viewModel(factory = remember { DiscreteViewModel.factory() })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = DiscreteCore.answers(state)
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
        // dispatch.** The typed texts never reach this lambda: they are lists and names,
        // not numbers, and the sheet has no letters to offer them.
        val field = state.focused
        if (field in KEYPAD_FIELDS) {
            editedNumericText(textForField(state, field), spec)?.let { text ->
                viewModel.onAction(DiscreteAction.SetText(field, text))
            }
        }
    }

    val onFocusNumericField: (DiscreteField) -> Unit = { field ->
        viewModel.onAction(DiscreteAction.FocusField(field))
        sheetOpen = true
    }

    val onTypedField: (DiscreteField, String) -> Unit = { field, text ->
        viewModel.onAction(DiscreteAction.SetText(field, text))
    }
    val onFocusTypedField: (DiscreteField) -> Unit = { field ->
        viewModel.onAction(DiscreteAction.FocusField(field))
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
                    ScreenHeader(title = DISCRETE_TITLE, onClose = onClose)
                    DiscreteSectionChips(
                        section = state.section,
                        onSelect = { viewModel.onAction(DiscreteAction.SetSection(it)) },
                    )
                    when (state.section) {
                        DiscreteSection.LOGIC -> {
                            DiscreteTypedField(
                                label = FIELD_LOGIC_EXPR_LABEL,
                                placeholder = FIELD_LOGIC_EXPR_PLACEHOLDER,
                                value = state.logicExprText,
                                focused = state.focused == DiscreteField.LOGIC_EXPR,
                                onValueChange = { onTypedField(DiscreteField.LOGIC_EXPR, it) },
                                onFocus = { onFocusTypedField(DiscreteField.LOGIC_EXPR) },
                            )
                            DiscreteTypedField(
                                label = FIELD_LOGIC_EXPR2_LABEL,
                                placeholder = FIELD_LOGIC_EXPR2_PLACEHOLDER,
                                value = state.logicExpr2Text,
                                focused = state.focused == DiscreteField.LOGIC_EXPR2,
                                onValueChange = { onTypedField(DiscreteField.LOGIC_EXPR2, it) },
                                onFocus = { onFocusTypedField(DiscreteField.LOGIC_EXPR2) },
                            )
                        }
                        DiscreteSection.SETS -> {
                            DiscreteTypedField(
                                label = FIELD_SET_A_LABEL,
                                placeholder = FIELD_SET_A_PLACEHOLDER,
                                value = state.setAText,
                                focused = state.focused == DiscreteField.SET_A,
                                onValueChange = { onTypedField(DiscreteField.SET_A, it) },
                                onFocus = { onFocusTypedField(DiscreteField.SET_A) },
                            )
                            DiscreteTypedField(
                                label = FIELD_SET_B_LABEL,
                                placeholder = FIELD_SET_B_PLACEHOLDER,
                                value = state.setBText,
                                focused = state.focused == DiscreteField.SET_B,
                                onValueChange = { onTypedField(DiscreteField.SET_B, it) },
                                onFocus = { onFocusTypedField(DiscreteField.SET_B) },
                            )
                            DiscreteTypedField(
                                label = FIELD_SET_U_LABEL,
                                placeholder = FIELD_SET_U_PLACEHOLDER,
                                value = state.setUText,
                                focused = state.focused == DiscreteField.SET_U,
                                onValueChange = { onTypedField(DiscreteField.SET_U, it) },
                                onFocus = { onFocusTypedField(DiscreteField.SET_U) },
                            )
                        }
                        DiscreteSection.GRAPHS -> {
                            DiscreteTypedField(
                                label = FIELD_VERTICES_LABEL,
                                placeholder = FIELD_VERTICES_PLACEHOLDER,
                                value = state.verticesText,
                                focused = state.focused == DiscreteField.VERTICES,
                                onValueChange = { onTypedField(DiscreteField.VERTICES, it) },
                                onFocus = { onFocusTypedField(DiscreteField.VERTICES) },
                            )
                            DiscreteTypedField(
                                label = FIELD_EDGES_LABEL,
                                placeholder = FIELD_EDGES_PLACEHOLDER,
                                value = state.edgesText,
                                focused = state.focused == DiscreteField.EDGES,
                                onValueChange = { onTypedField(DiscreteField.EDGES, it) },
                                onFocus = { onFocusTypedField(DiscreteField.EDGES) },
                            )
                            DiscreteTypedField(
                                label = FIELD_SOURCE_LABEL,
                                placeholder = FIELD_SOURCE_PLACEHOLDER,
                                value = state.sourceText,
                                focused = state.focused == DiscreteField.SOURCE,
                                onValueChange = { onTypedField(DiscreteField.SOURCE, it) },
                                onFocus = { onFocusTypedField(DiscreteField.SOURCE) },
                            )
                            DiscreteTypedField(
                                label = FIELD_DEST_LABEL,
                                placeholder = FIELD_DEST_PLACEHOLDER,
                                value = state.destText,
                                focused = state.focused == DiscreteField.DEST,
                                onValueChange = { onTypedField(DiscreteField.DEST, it) },
                                onFocus = { onFocusTypedField(DiscreteField.DEST) },
                            )
                        }
                        DiscreteSection.MODULAR -> {
                            DiscreteModularToolChips(
                                tool = state.modularTool,
                                onSelect = {
                                    viewModel.onAction(DiscreteAction.SetModularTool(it))
                                },
                            )
                            when (state.modularTool) {
                                ModularTool.INVERSE -> {
                                    DiscreteNumericField(
                                        label = FIELD_INV_A_LABEL,
                                        value = state.invAText,
                                        focused = state.focused == DiscreteField.INV_A,
                                        onClick = { onFocusNumericField(DiscreteField.INV_A) },
                                    )
                                    DiscreteNumericField(
                                        label = FIELD_INV_M_LABEL,
                                        value = state.invMText,
                                        focused = state.focused == DiscreteField.INV_M,
                                        onClick = { onFocusNumericField(DiscreteField.INV_M) },
                                    )
                                }
                                ModularTool.EXTENDED_GCD -> {
                                    DiscreteNumericField(
                                        label = FIELD_GCD_A_LABEL,
                                        value = state.gcdAText,
                                        focused = state.focused == DiscreteField.GCD_A,
                                        onClick = { onFocusNumericField(DiscreteField.GCD_A) },
                                    )
                                    DiscreteNumericField(
                                        label = FIELD_GCD_B_LABEL,
                                        value = state.gcdBText,
                                        focused = state.focused == DiscreteField.GCD_B,
                                        onClick = { onFocusNumericField(DiscreteField.GCD_B) },
                                    )
                                }
                                ModularTool.CRT -> {
                                    DiscreteTypedField(
                                        label = FIELD_CRT_PAIRS_LABEL,
                                        placeholder = FIELD_CRT_PAIRS_PLACEHOLDER,
                                        value = state.crtPairsText,
                                        focused = state.focused == DiscreteField.CRT_PAIRS,
                                        onValueChange = { onTypedField(DiscreteField.CRT_PAIRS, it) },
                                        onFocus = { onFocusTypedField(DiscreteField.CRT_PAIRS) },
                                    )
                                }
                                ModularTool.DISCRETE_LOG -> {
                                    DiscreteNumericField(
                                        label = FIELD_DLOG_G_LABEL,
                                        value = state.dlogGText,
                                        focused = state.focused == DiscreteField.DLOG_G,
                                        onClick = { onFocusNumericField(DiscreteField.DLOG_G) },
                                    )
                                    DiscreteNumericField(
                                        label = FIELD_DLOG_H_LABEL,
                                        value = state.dlogHText,
                                        focused = state.focused == DiscreteField.DLOG_H,
                                        onClick = { onFocusNumericField(DiscreteField.DLOG_H) },
                                    )
                                    DiscreteNumericField(
                                        label = FIELD_DLOG_P_LABEL,
                                        value = state.dlogPText,
                                        focused = state.focused == DiscreteField.DLOG_P,
                                        onClick = { onFocusNumericField(DiscreteField.DLOG_P) },
                                    )
                                }
                            }
                        }
                        DiscreteSection.RECURRENCES -> {
                            DiscreteNumericField(
                                label = FIELD_REC_ORDER_LABEL,
                                value = state.recOrderText,
                                focused = state.focused == DiscreteField.REC_ORDER,
                                onClick = { onFocusNumericField(DiscreteField.REC_ORDER) },
                            )
                            DiscreteTypedField(
                                label = FIELD_REC_SEEDS_LABEL,
                                placeholder = FIELD_REC_SEEDS_PLACEHOLDER,
                                value = state.recSeedsText,
                                focused = state.focused == DiscreteField.REC_SEEDS,
                                onValueChange = { onTypedField(DiscreteField.REC_SEEDS, it) },
                                onFocus = { onFocusTypedField(DiscreteField.REC_SEEDS) },
                            )
                            DiscreteTypedField(
                                label = FIELD_REC_COEFFS_LABEL,
                                placeholder = FIELD_REC_COEFFS_PLACEHOLDER,
                                value = state.recCoeffsText,
                                focused = state.focused == DiscreteField.REC_COEFFS,
                                onValueChange = { onTypedField(DiscreteField.REC_COEFFS, it) },
                                onFocus = { onFocusTypedField(DiscreteField.REC_COEFFS) },
                            )
                            DiscreteNumericField(
                                label = FIELD_REC_N_LABEL,
                                value = state.recNText,
                                focused = state.focused == DiscreteField.REC_N,
                                onClick = { onFocusNumericField(DiscreteField.REC_N) },
                            )
                            DiscreteTypedField(
                                label = FIELD_INFIX_LABEL,
                                placeholder = FIELD_INFIX_PLACEHOLDER,
                                value = state.infixText,
                                focused = state.focused == DiscreteField.INFIX,
                                onValueChange = { onTypedField(DiscreteField.INFIX, it) },
                                onFocus = { onFocusTypedField(DiscreteField.INFIX) },
                            )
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
                    if (answers.graph != null) {
                        DiscreteGraphDrawingCard(graph = answers.graph)
                    }
                    if (answers.rows.isNotEmpty()) {
                        DiscreteAnswersCard(rows = answers.rows)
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
private fun textForField(state: DiscreteUiState, field: DiscreteField): String = when (field) {
    DiscreteField.LOGIC_EXPR -> state.logicExprText
    DiscreteField.LOGIC_EXPR2 -> state.logicExpr2Text
    DiscreteField.SET_A -> state.setAText
    DiscreteField.SET_B -> state.setBText
    DiscreteField.SET_U -> state.setUText
    DiscreteField.VERTICES -> state.verticesText
    DiscreteField.EDGES -> state.edgesText
    DiscreteField.SOURCE -> state.sourceText
    DiscreteField.DEST -> state.destText
    DiscreteField.INV_A -> state.invAText
    DiscreteField.INV_M -> state.invMText
    DiscreteField.GCD_A -> state.gcdAText
    DiscreteField.GCD_B -> state.gcdBText
    DiscreteField.CRT_PAIRS -> state.crtPairsText
    DiscreteField.DLOG_G -> state.dlogGText
    DiscreteField.DLOG_H -> state.dlogHText
    DiscreteField.DLOG_P -> state.dlogPText
    DiscreteField.REC_ORDER -> state.recOrderText
    DiscreteField.REC_SEEDS -> state.recSeedsText
    DiscreteField.REC_COEFFS -> state.recCoeffsText
    DiscreteField.REC_N -> state.recNText
    DiscreteField.INFIX -> state.infixText
}

/** One section's chip label: the section's own name, as the spec lists the five. */
private fun sectionLabel(section: DiscreteSection): String = when (section) {
    DiscreteSection.LOGIC -> "Logic"
    DiscreteSection.SETS -> "Sets"
    DiscreteSection.GRAPHS -> "Graphs"
    DiscreteSection.MODULAR -> "Modular"
    DiscreteSection.RECURRENCES -> "Recurrences"
}

/** One modular sub-tool's chip label: the tool's own name. */
private fun modularToolLabel(tool: ModularTool): String = when (tool) {
    ModularTool.INVERSE -> "Inverse"
    ModularTool.EXTENDED_GCD -> "Extended gcd"
    ModularTool.CRT -> "CRT"
    ModularTool.DISCRETE_LOG -> "Discrete log"
}

/**
 * One keypad press applied to a numeric field's text, **through the converter's own
 * dispatch** — [convertActionFor] already answers every spec in the table by
 * identity, so this translates its answer rather than zipping a second list against
 * the same table. A press with no field-editing meaning here (swap, done) answers
 * `null` and edits nothing. Every keypad screen restates its own.
 */
private fun editedNumericText(current: String, spec: KeySpec): String? =
    when (val action = convertActionFor(spec)) {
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

/** The five section chips, three to a row in the core's order, the last row padded to match. */
@Composable
private fun DiscreteSectionChips(
    section: DiscreteSection,
    onSelect: (DiscreteSection) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        DiscreteSection.entries.chunked(3).forEach { rowSections ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                rowSections.forEach { candidate ->
                    DiscreteChip(
                        label = sectionLabel(candidate),
                        selected = section == candidate,
                        modifier = Modifier.weight(1f),
                    ) {
                        onSelect(candidate)
                    }
                }
                repeat(3 - rowSections.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** The four modular sub-tool chips, two to a row so their longer names keep room. */
@Composable
private fun DiscreteModularToolChips(
    tool: ModularTool,
    onSelect: (ModularTool) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        ModularTool.entries.chunked(2).forEach { rowTools ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                rowTools.forEach { candidate ->
                    DiscreteChip(
                        label = modularToolLabel(candidate),
                        selected = tool == candidate,
                        modifier = Modifier.weight(1f),
                    ) {
                        onSelect(candidate)
                    }
                }
            }
        }
    }
}

/** One pill chip: accent-filled when [selected], the neutral raised fill otherwise, at the touch floor. */
@Composable
private fun DiscreteChip(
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
private fun DiscreteTypedField(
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
            .clip(RoundedCornerShape(DISCRETE_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(DISCRETE_CARD_RADIUS),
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
private fun DiscreteNumericField(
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
            .clip(RoundedCornerShape(DISCRETE_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(DISCRETE_CARD_RADIUS),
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
                value.ifEmpty { DISCRETE_PLACEHOLDER },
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
 * The drawing card (spec §6): the entered graph on a canvas in its own raised card,
 * above the answers card. **Node positions come from the core's deterministic spring
 * layout** — the screen only maps unit coordinates to pixels around the canvas
 * centre — edges are accent lines drawn centre to centre, each node's circle is
 * filled with the raised colour under an accent hairline with its vertex label
 * centred inside, and an edge whose weight is not the unweighted default 1 carries
 * its weight at its midpoint. Every colour is a theme token; an invalid graph
 * answers a refusal instead and draws nothing, because the core carries no graph
 * for it.
 */
@Composable
private fun DiscreteGraphDrawingCard(graph: ParsedGraph) {
    val colors = AionTheme.colors
    val typography = AionTheme.typography
    val measurer = rememberTextMeasurer()
    val positions = remember(graph) { DiscreteMath.layoutPositions(graph) }
    val vertexStyle = remember(typography, colors.textPrimary) {
        typography.caption.copy(color = colors.textPrimary)
    }
    val weightStyle = remember(typography, colors.textSecondary) {
        typography.caption.copy(color = colors.textSecondary)
    }
    val vertexLayouts = remember(graph, vertexStyle) {
        graph.vertices.map { vertex ->
            measurer.measure(typography.displayText(vertex, AionTypeScale.caption), vertexStyle)
        }
    }
    val weightLayouts = remember(graph, weightStyle) {
        graph.edges.map { edge ->
            if (edge.weight.compareTo(BigDecimal.ONE) == 0) {
                null
            } else {
                measurer.measure(
                    typography.displayText(plainWeight(edge.weight), AionTypeScale.caption),
                    weightStyle,
                )
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DISCRETE_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(DISCRETE_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(GRAPH_DRAWING_HEIGHT),
        ) {
            val nodeRadiusPx = GRAPH_NODE_RADIUS.toPx()
            val plotRadius = (min(size.width, size.height) / 2f - nodeRadiusPx - 4.dp.toPx())
                .coerceAtLeast(0f)
            fun pixel(index: Int): Offset {
                val position = positions[index]
                return Offset(
                    center.x + position.first.toFloat() * plotRadius,
                    center.y + position.second.toFloat() * plotRadius,
                )
            }
            val indexOf = graph.vertices.withIndex().associate { it.value to it.index }
            val edgeStrokePx = 2.dp.toPx()
            graph.edges.forEachIndexed { edgeIndex, edge ->
                val from = pixel(indexOf.getValue(edge.from))
                val to = pixel(indexOf.getValue(edge.to))
                drawLine(
                    colors.accentPrimary,
                    start = from,
                    end = to,
                    strokeWidth = edgeStrokePx,
                    cap = StrokeCap.Round,
                )
                weightLayouts[edgeIndex]?.let { layout ->
                    val midpoint = Offset((from.x + to.x) / 2f, (from.y + to.y) / 2f)
                    drawText(
                        layout,
                        topLeft = Offset(
                            midpoint.x - layout.size.width / 2f,
                            midpoint.y - layout.size.height / 2f,
                        ),
                    )
                }
            }
            graph.vertices.forEachIndexed { index, _ ->
                val nodeCenter = pixel(index)
                drawCircle(
                    color = colors.bgRaised,
                    radius = nodeRadiusPx,
                    center = nodeCenter,
                )
                drawCircle(
                    color = colors.accentPrimary,
                    radius = nodeRadiusPx,
                    center = nodeCenter,
                    style = Stroke(
                        width = AionShapes.matteHairline.toPx(),
                        cap = StrokeCap.Round,
                    ),
                )
                val layout = vertexLayouts[index]
                drawText(
                    layout,
                    topLeft = Offset(
                        nodeCenter.x - layout.size.width / 2f,
                        nodeCenter.y - layout.size.height / 2f,
                    ),
                )
            }
        }
    }
}

/** An entered weight in plain form — the answers card's rule, restated for the drawing. */
private fun plainWeight(weight: BigDecimal): String =
    weight.stripTrailingZeros().toPlainString()

/** The results card: the core's labelled rows, each value wrapping as far as it needs. */
@Composable
private fun DiscreteAnswersCard(rows: List<AnswerRow>) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DISCRETE_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(DISCRETE_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        rows.forEach { row ->
            DiscreteAnswerRow(row = row)
        }
    }
}

/**
 * One answer row: label left, value right-aligned — and **the value wraps**, with no
 * single-line cap and no ellipsis (spec §8): set and graph answers are lists, and a
 * truncated tail would read as a finished answer it is not.
 */
@Composable
private fun DiscreteAnswerRow(row: AnswerRow) {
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
            modifier = Modifier.weight(1f),
        )
    }
}
