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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.aion.calculator.core.NumberTheoryCore
import com.aion.calculator.core.NumberTheoryUiState
import com.aion.calculator.core.VariableRow
import com.aion.calculator.core.VariableValidation
import com.aion.calculator.core.VariablesCore
import com.aion.calculator.core.engine.EvalContext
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
private const val VARIABLES_TITLE = "Variables"

/** The define card's captions: the name is typed, the value is keyed. */
private const val NAME_LABEL = "Variable name"
private const val NAME_PLACEHOLDER = "x"
private const val VALUE_LABEL = "Value"

/** The Save action's label — the define card's one verb. */
private const val SAVE_LABEL = "Save"

/** The placeholder drawn for an empty value field. */
private const val VARIABLES_PLACEHOLDER = "—"

/** The empty state's sentence, drawn in place of the rows when nothing is bound. */
private const val EMPTY_VARIABLES = "No variables yet"

/** The clear action and its dialog's words, the history clear's shape restated. */
private const val CLEAR_ALL_LABEL = "Clear all"
private const val CLEAR_CONFIRM_TITLE = "Clear all variables?"
private const val CLEAR_CONFIRM_BODY = "Every variable you defined will be removed. Constants are not variables and stay."
private const val CONFIRM_LABEL = "Clear all"
private const val CANCEL_LABEL = "Cancel"

/**
 * The refusal sentences, one per [VariableValidation] arm — the panel names the arm that refused
 * in the order the core checked: shape first, then the reserved constants, then the value.
 */
private const val REFUSAL_INVALID_NAME = "Invalid name: start with a letter or _ and use letters, digits or _"
private const val REFUSAL_RESERVED_NAME = "That name is a constant and cannot be redefined"
private const val REFUSAL_INVALID_VALUE = "Invalid value: enter a number"

/** §4.10's touch floor, the same 48dp the hub rows and the matrix actions use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The define card and the variable rows share the matte preview's eighteen-dp corners. */
private val VARIABLES_CARD_RADIUS = 18.dp

/**
 * The variables page: define a name, see every binding sorted, tap one to use it (Phase 4,
 * D-P4-7/D-P4-8).
 *
 * ## Reads the container directly, and holds no ViewModel
 *
 * **The History screen's arrangement**: the page needs the calculator's own bindings, which live
 * on [com.aion.calculator.core.CalculatorCore] inside [LocalAppContainer], so it builds a
 * [VariablesCore] over that one core rather than being handed a second. A refresh counter
 * re-reads the rows after every define, delete and clear — the bindings are not Compose state
 * anywhere else, so the counter is the whole of the reactivity this page needs.
 *
 * ## Constants are not rows
 *
 * **The rows come only from `core.rows()`** — the engine's bindings, never a list this screen
 * keeps. `π`, `e` and the rest are not bindings, so they never appear here, and defining one is
 * refused by the core's reserved-name arm rather than shadowed silently.
 *
 * ## The value is keyed like a whole number
 *
 * **The value field opens the converter sheet, dispatched through [numberTheoryActionFor]** —
 * the whole-number editor the number-theory screen already trusts, reused here rather than a
 * second text editor with its own sign and backspace rules.
 */
@Composable
internal fun VariablesScreen(
    settings: AppSettings,
    onClose: () -> Unit,
    onUseVariable: (String) -> Unit,
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val calculatorCore = LocalAppContainer.current.core
    val core = remember(calculatorCore) {
        VariablesCore(calculatorCore)
    }
    var refresh by remember { mutableIntStateOf(0) }
    val rows = remember(refresh) { core.rows() }

    var nameText by rememberSaveable { mutableStateOf("") }
    val editor = remember { NumberTheoryCore(EvalContext()) }
    var editState by remember { mutableStateOf(NumberTheoryUiState()) }
    var refusal by remember { mutableStateOf<String?>(null) }
    var clearConfirm by remember { mutableStateOf(false) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current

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
        numberTheoryActionFor(spec)?.let { action ->
            editState = editor.reduce(editState, action)
        }
    }

    val onSave: () -> Unit = {
        refusal = when (core.define(nameText.trim(), editState.inputA)) {
            VariableValidation.Ok -> {
                nameText = ""
                editState = NumberTheoryUiState()
                refresh++
                null
            }
            VariableValidation.InvalidName -> REFUSAL_INVALID_NAME
            VariableValidation.ReservedName -> REFUSAL_RESERVED_NAME
            VariableValidation.InvalidValue -> REFUSAL_INVALID_VALUE
        }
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
                    ScreenHeader(title = VARIABLES_TITLE, onClose = onClose)
                    VariablesDefineCard(
                        name = nameText,
                        onNameChange = { nameText = it },
                        value = editState.inputA.ifEmpty { VARIABLES_PLACEHOLDER },
                        onValueClick = { sheetOpen = true },
                    )
                    val refusalText = refusal
                    if (refusalText != null) {
                        Text(
                            text = AionTheme.typography.displayText(
                                refusalText,
                                AionTypeScale.caption,
                            ),
                            color = AionTheme.colors.statusDestructive,
                            style = AionTheme.typography.caption,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    VariablesSaveButton(onClick = onSave)
                    if (rows.isEmpty()) {
                        Text(
                            text = AionTheme.typography.displayText(
                                EMPTY_VARIABLES,
                                AionTypeScale.drawerItem,
                            ),
                            color = AionTheme.colors.textSecondary,
                            style = AionTheme.typography.drawerItem,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        rows.forEach { row ->
                            VariableRowCard(
                                row = row,
                                onUse = { onUseVariable(row.name) },
                                onDelete = {
                                    core.remove(row.name)
                                    refresh++
                                },
                            )
                        }
                        VariablesClearRow(onClick = { clearConfirm = true })
                    }
                }
            }

            if (clearConfirm) {
                AlertDialog(
                    onDismissRequest = { clearConfirm = false },
                    containerColor = AionTheme.colors.bgRaised,
                    titleContentColor = AionTheme.colors.textPrimary,
                    textContentColor = AionTheme.colors.textSecondary,
                    title = {
                        Text(
                            text = AionTheme.typography.displayText(
                                CLEAR_CONFIRM_TITLE,
                                AionTypeScale.drawerItem,
                            ),
                            color = AionTheme.colors.textPrimary,
                            style = AionTheme.typography.drawerItem,
                        )
                    },
                    text = {
                        Text(
                            text = AionTheme.typography.displayText(
                                CLEAR_CONFIRM_BODY,
                                AionTypeScale.caption,
                            ),
                            color = AionTheme.colors.textSecondary,
                            style = AionTheme.typography.caption,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                core.clearAll()
                                refresh++
                                clearConfirm = false
                            },
                            modifier = Modifier.heightIn(min = MINIMUM_TARGET_HEIGHT),
                        ) {
                            Text(
                                text = AionTheme.typography.displayText(
                                    CONFIRM_LABEL,
                                    AionTypeScale.caption,
                                ),
                                color = AionTheme.colors.statusDestructive,
                                style = AionTheme.typography.caption,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { clearConfirm = false },
                            modifier = Modifier.heightIn(min = MINIMUM_TARGET_HEIGHT),
                        ) {
                            Text(
                                text = AionTheme.typography.displayText(
                                    CANCEL_LABEL,
                                    AionTypeScale.caption,
                                ),
                                color = AionTheme.colors.textPrimary,
                                style = AionTheme.typography.caption,
                            )
                        }
                    },
                )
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

/** The define card: a typed name above a keyed value, both in one raised card. */
@Composable
private fun VariablesDefineCard(
    name: String,
    onNameChange: (String) -> Unit,
    value: String,
    onValueClick: () -> Unit,
) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(VARIABLES_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(VARIABLES_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(NAME_LABEL, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        BasicTextField(
            value = name,
            onValueChange = onNameChange,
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
                .semantics { contentDescription = NAME_LABEL },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) {
                        Text(
                            text = type.displayText(NAME_PLACEHOLDER, AionTypeScale.keyLabel),
                            color = colors.textTertiary,
                            style = type.keyLabel,
                        )
                    }
                    inner()
                }
            },
        )
        Text(
            text = AionTheme.typography.displayText(VALUE_LABEL, AionTypeScale.caption),
            color = colors.textSecondary,
            style = AionTheme.typography.caption,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MINIMUM_TARGET_HEIGHT)
                .clip(RoundedCornerShape(AionShapes.pill))
                .background(colors.bgMatte)
                .clickable(role = Role.Button) { onValueClick() }
                .semantics { contentDescription = VALUE_LABEL }
                .padding(horizontal = AionSpacing.keyGap),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = AionTheme.typography.displayText(value, AionTypeScale.keyLabel),
                color = colors.textPrimary,
                style = AionTheme.typography.keyLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The define card's verb: the accent pill that asks the core to bind the name. */
@Composable
private fun VariablesSaveButton(onClick: () -> Unit) {
    val colors = AionTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(colors.accentPrimary)
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = SAVE_LABEL },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(SAVE_LABEL, AionTypeScale.drawerItem),
            style = AionTheme.typography.drawerItem,
            color = colors.textOnAccent,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/**
 * One bound variable: its name left, its value right-aligned, its delete at the row's end.
 * Tapping the row uses the name — the calculator opens with it as its line.
 */
@Composable
private fun VariableRowCard(
    row: VariableRow,
    onUse: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AionTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(VARIABLES_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(VARIABLES_CARD_RADIUS),
            )
            .clickable(role = Role.Button) { onUse() }
            .padding(start = AionSpacing.screenH, end = AionSpacing.keyGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = AionTheme.typography.displayText(row.name, AionTypeScale.drawerItem),
            color = colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = AionTheme.typography.displayText(row.valueText, AionTypeScale.drawerItem),
            color = colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(MINIMUM_TARGET_HEIGHT)
                .semantics { contentDescription = "Delete ${row.name}" },
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = null,
                tint = colors.textTertiary,
            )
        }
    }
}

/** The clear-all row: destructive words on the neutral fill, behind the confirm dialog. */
@Composable
private fun VariablesClearRow(onClick: () -> Unit) {
    val colors = AionTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(colors.bgRaised)
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = CLEAR_ALL_LABEL },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(CLEAR_ALL_LABEL, AionTypeScale.drawerItem),
            style = AionTheme.typography.drawerItem,
            color = colors.statusDestructive,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
