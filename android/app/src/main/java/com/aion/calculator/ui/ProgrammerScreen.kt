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
import androidx.compose.ui.Alignment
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
import com.aion.calculator.core.BaseGrid
import com.aion.calculator.core.ProgrammerAction
import com.aion.calculator.core.ProgrammerCore
import com.aion.calculator.core.ProgrammerField
import com.aion.calculator.core.ProgrammerUiState
import com.aion.calculator.core.programmerActionFor
import com.aion.calculator.core.engine.Base
import com.aion.calculator.core.engine.BitWidth
import com.aion.calculator.designsystem.components.ConverterKeypadSheet
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.ProgrammerKeypad
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.settings.AppSettings

/** The screen's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val PROGRAMMER_TITLE = "Programming"

/** The two field cards' captions: what each card holds, stated above its digits. */
private const val ENTRY_LABEL = "Entry"
private const val OPERAND_LABEL = "Operand (decimal)"

/** The base grid's row labels, in [BaseGrid]'s field order. */
private const val GRID_HEX_LABEL = "Hex"
private const val GRID_OCTAL_LABEL = "Oct"
private const val GRID_SIGNED_LABEL = "Dec signed"
private const val GRID_UNSIGNED_LABEL = "Dec unsigned"
private const val GRID_BINARY_LABEL = "Bin"

/** The placeholder drawn for a row whose entry does not parse in its base. */
private const val GRID_PLACEHOLDER = "—"

/** The settled answer's way back to the calculator. */
private const val OPEN_IN_CALCULATOR_LABEL = "Open in Calculator"

/** §4.10's touch floor, the same 48dp the hub rows and the matrix actions use. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The field cards and chips share the matte preview's eighteen-dp corners. */
private val PROGRAMMER_CARD_RADIUS = 18.dp

/**
 * The programmer screen: an entry and an operand over the one keypad sheet shell, the width
 * and base stated beside them, and the five readings of the entry's bits below (Phase 4).
 *
 * ## Matte, aurora-backed, and sheet-driven like every screen here
 *
 * **The screen sits on the accent aurora** and its own surfaces are ordinary opaque raised
 * cards. **Tapping a field card focuses it and opens the sheet** — the Matrix cell-tap
 * arrangement, including the back handler that closes the sheet first, the tab-bar visibility
 * report keyed to the same fact that drives the sheet, and the dispose reset that guards
 * against leaving with the bar hidden.
 *
 * ## The width is stated, because the wrap is the one surprise this screen can spring
 *
 * **Changing the width re-masks the bits the grid reads**, so the caption beside the width
 * chips says the selected width's words — "32-bit · values wrap" — rather than letting a
 * `256` that became `0` at 8 bits read as the calculator lying (D-P4-3).
 *
 * ## What this screen deliberately does not do
 *
 * **No arithmetic of its own.** Every operation is the core's, dispatched through
 * [programmerActionFor]; a `null` mapping is dropped rather than answered, the converter
 * precedent. The signed decimal is the one reading handed to the calculator, because it is
 * the literal the calculator can evaluate as written.
 */
@Composable
internal fun ProgrammerScreen(
    settings: AppSettings,
    onClose: () -> Unit = {},
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
    onOpenInCalculator: (String) -> Unit = {},
) {
    val core = remember { ProgrammerCore() }
    val viewModel: ProgrammerViewModel = viewModel(
        factory = remember(core) { ProgrammerViewModel.factory(core) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val grid = core.grid(state)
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
        programmerActionFor(spec)?.let(viewModel::onAction)
    }

    val onFocusField: (ProgrammerField) -> Unit = { field ->
        viewModel.onAction(ProgrammerAction.FocusField(field))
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
                    ScreenHeader(title = PROGRAMMER_TITLE, onClose = onClose)
                    ProgrammerFieldCard(
                        label = ENTRY_LABEL,
                        value = state.entryText,
                        focused = state.focused == ProgrammerField.ENTRY,
                        onClick = { onFocusField(ProgrammerField.ENTRY) },
                    )
                    ProgrammerFieldCard(
                        label = OPERAND_LABEL,
                        value = state.operandText.ifEmpty { GRID_PLACEHOLDER },
                        focused = state.focused == ProgrammerField.OPERAND,
                        onClick = { onFocusField(ProgrammerField.OPERAND) },
                    )
                    val refusal = state.refusal
                    if (refusal != null) {
                        Text(
                            text = AionTheme.typography.displayText(
                                refusal,
                                AionTypeScale.caption,
                            ),
                            color = AionTheme.colors.statusDestructive,
                            style = AionTheme.typography.caption,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    ProgrammerWidthRow(
                        selected = state.width,
                        onSelect = { viewModel.onAction(ProgrammerAction.SetWidth(it)) },
                    )
                    Text(
                        text = AionTheme.typography.displayText(
                            "${state.width.bits}-bit · values wrap",
                            AionTypeScale.caption,
                        ),
                        color = AionTheme.colors.textSecondary,
                        style = AionTheme.typography.caption,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ProgrammerBaseRow(
                        selected = state.entryBase,
                        onSelect = { viewModel.onAction(ProgrammerAction.SetBase(it)) },
                    )
                    ProgrammerGridCard(grid = grid)
                    ProgrammerOpenButton(
                        enabled = grid != null,
                        onClick = { grid?.let { onOpenInCalculator(it.decimalSigned) } },
                    )
                }
            }
        }

        ConverterKeypadSheet(
            visible = sheetOpen,
            modifier = Modifier.fillMaxSize(),
            onKey = onKey,
            onDismiss = { sheetOpen = false },
            keypadContent = {
                ProgrammerKeypad(
                    onKey = onKey,
                    onDone = { sheetOpen = false },
                )
            },
        )
    }
}

/** One tappable field: its caption above its digits, lit when the keypad is aiming at it. */
@Composable
private fun ProgrammerFieldCard(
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
            .clip(RoundedCornerShape(PROGRAMMER_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (focused) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(PROGRAMMER_CARD_RADIUS),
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

/** The four width chips: the bit width the next reading is masked to. */
@Composable
private fun ProgrammerWidthRow(
    selected: BitWidth,
    onSelect: (BitWidth) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        BitWidth.entries.forEach { width ->
            ProgrammerChip(
                label = width.bits.toString(),
                selected = width == selected,
                onClick = { onSelect(width) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The four base chips: the base the entry field is typed in. */
@Composable
private fun ProgrammerBaseRow(
    selected: Base,
    onSelect: (Base) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Base.entries.forEach { base ->
            ProgrammerChip(
                label = when (base) {
                    Base.HEX -> "HEX"
                    Base.OCTAL -> "OCT"
                    Base.DECIMAL -> "DEC"
                    Base.BINARY -> "BIN"
                },
                selected = base == selected,
                onClick = { onSelect(base) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** One chip: accent when selected, the neutral raised fill otherwise, at the touch floor. */
@Composable
private fun ProgrammerChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AionTheme.colors
    Box(
        modifier = modifier
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(if (selected) colors.accentPrimary else colors.bgRaised)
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

/**
 * The five readings of the entry's bits, one row per base. When the entry does not parse in
 * its base the core answers `null` and every row draws the placeholder dash — the matrix
 * display's empty state, because a grid that vanished would read as a crash.
 */
@Composable
private fun ProgrammerGridCard(grid: BaseGrid?) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PROGRAMMER_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                colors.bgMatteHairline,
                RoundedCornerShape(PROGRAMMER_CARD_RADIUS),
            )
            .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        ProgrammerGridRow(GRID_HEX_LABEL, grid?.hex)
        ProgrammerGridRow(GRID_OCTAL_LABEL, grid?.octal)
        ProgrammerGridRow(GRID_SIGNED_LABEL, grid?.decimalSigned)
        ProgrammerGridRow(GRID_UNSIGNED_LABEL, grid?.decimalUnsigned)
        ProgrammerGridRow(GRID_BINARY_LABEL, grid?.binary)
    }
}

/** One grid row: label left, value right-aligned, the placeholder when there is no value. */
@Composable
private fun ProgrammerGridRow(label: String, value: String?) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(value ?: GRID_PLACEHOLDER, AionTypeScale.drawerItem),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * The way back to the calculator: **enabled exactly when the grid is present**, because the
 * signed decimal it hands over exists only when the entry parses — a disabled pill here is
 * the refusal's other half, stated in the control rather than in a second sentence.
 */
@Composable
private fun ProgrammerOpenButton(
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
