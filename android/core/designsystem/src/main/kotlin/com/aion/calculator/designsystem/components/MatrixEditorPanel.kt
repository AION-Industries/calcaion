package com.aion.calculator.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * The largest grid the editor offers a stepper, and the one place the spec's "1..6" became 4.
 *
 * **The device geometry argued, and the spec's own argument is the one that lost.** Spec §11.1
 * named 6 as "the largest grid a phone sheet can hold a keyboard under" — but this editor's
 * screen is the workbench, whose keypad sits below the grid and whose operation buttons and result
 * card must share the same column: a 6-row grid of square cells would push the keypad under
 * the tab bar. Four rows at the same cell size keep the whole workbench — grid, operations, result
 * and keypad — on one screen, which is the property the design actually needs. **The engine's 12×12
 * cap is untouched headroom** — a pasted `[[…]]` literal
 * evaluates whatever the editor offers — and revising this figure is one constant, on a device,
 * exactly the way the converter hero's ladder was revised.
 */
internal const val MATRIX_EDITOR_MAX_DIMENSION = 4

/** One editor cell: a modest fixed square, centred in its row rather than stretched to the full width. */
internal val MATRIX_CELL_SIZE = 64.dp

/**
 * The matrix editor's whole state, as a pure value with no Compose in it — the
 * [KeyGridPopupContent] arrangement, again: the model is where a JVM test can reach the decisions,
 * and the composable below is placement and paint.
 *
 * ## The cells, and the grammar they are already in
 *
 * **A cell is a `String` holding at most `[−] digits [. digits]`** — the engine's own §6.1 cell
 * production, enforced here as characters are typed rather than checked once at the end, because
 * a cell that rejected a keystroke after the fact would be a keypad that lies. **[cellText] is the
 * grammar**, and it is a *filter* rather than a validator: a character that cannot appear in the
 * cell's current state simply does not change the cell, which is what every phone dialler does
 * with a letter on a numeric field and what keeps "the cell shows what the user typed" true
 * without a second grammar that could disagree with the engine's.
 *
 * **An empty cell composes as `0`**, at [compose], and that is a decision rather than a default:
 * a matrix the user drew and half-filled is a matrix of the numbers they typed and zeroes where
 * they did not, which is what `zeros(r, c)` means in the same engine — not a refusal that sends
 * the user back through six cells to find the empty one.
 *
 * **`focused` is an index into [cells] and nothing more.** No cursor, no selection, no per-cell
 * history: the cell is one number typed left to right, and backspace drops its last character.
 */
data class MatrixEditorState(
    val rows: Int = 2,
    val cols: Int = 2,
    val cells: List<String> = List(rows * cols) { "" },
    val focused: Int = 0,
) {
    init {
        require(rows in 1..MATRIX_EDITOR_MAX_DIMENSION && cols in 1..MATRIX_EDITOR_MAX_DIMENSION) {
            "a matrix editor is 1..$MATRIX_EDITOR_MAX_DIMENSION per side, was ${rows}×$cols"
        }
        require(cells.size == rows * cols) { "cells must be rows*cols, was ${cells.size} for ${rows}×$cols" }
        require(focused in cells.indices) { "focused index $focused outside ${cells.size} cells" }
    }

    /** The focused cell's text, for the composable to draw and for nothing else to re-derive. */
    val focusedText: String get() = cells[focused]
}

/** One character typed into the focused cell, through [cellText]'s grammar. */
fun MatrixEditorState.edit(ch: Char): MatrixEditorState {
    val edited = cellText(cells[focused] + ch)
    if (edited == cells[focused]) return this
    return copy(cells = cells.toMutableList().also { it[focused] = edited })
}

/** The focused cell's last character, gone. An empty cell stays empty, which is not an error. */
fun MatrixEditorState.backspace(): MatrixEditorState {
    val text = cells[focused]
    if (text.isEmpty()) return this
    return copy(cells = cells.toMutableList().also { it[focused] = text.dropLast(1) })
}

/** A tap on a cell moves the focus, which is the whole of what a tap on a cell does. */
fun MatrixEditorState.focus(index: Int): MatrixEditorState =
    if (index == focused || index !in cells.indices) this else copy(focused = index)

/**
 * The `±` key over the focused cell: a leading minus added, or the one that is there removed.
 *
 * **A toggle and not an insert, and the grammar is the reason.** [cellText] admits a minus only at
 * the head, so `edit('-')` on a cell that already carries one would be a keystroke that changes
 * nothing — a dead key under the finger. Toggling is what the key means everywhere else on this
 * calculator, and a cell with a leading minus is the same state `(-` composes on the expression.
 */
fun MatrixEditorState.toggleSign(): MatrixEditorState {
    val text = cells[focused]
    val toggled = when {
        text.startsWith("-") -> text.drop(1)
        text.isEmpty() || text[0] in '0'..'9' || text[0] == '.' -> "-$text"
        else -> text
    }
    if (toggled == text) return this
    return copy(cells = cells.toMutableList().also { it[focused] = toggled })
}

/**
 * A new shape, the old values kept row-major wherever both grids have a cell.
 *
 * **Shrinking is not a deletion prompt and growing is not a reset.** The cells are re-tiled by
 * index into the new row-major shape — the same reading a user gives the grid — and the focus
 * follows the shape: clamped into range, staying on the same *index* rather than hunting for the
 * old coordinates, because the index is the only thing the state can promise.
 */
fun MatrixEditorState.resize(rows: Int, cols: Int): MatrixEditorState {
    val clampedRows = rows.coerceIn(1, MATRIX_EDITOR_MAX_DIMENSION)
    val clampedCols = cols.coerceIn(1, MATRIX_EDITOR_MAX_DIMENSION)
    if (clampedRows == this.rows && clampedCols == this.cols) return this
    val newCells = List(clampedRows * clampedCols) { cells.getOrNull(it) ?: "" }
    return copy(
        rows = clampedRows,
        cols = clampedCols,
        cells = newCells,
        focused = focused.coerceIn(newCells.indices),
    )
}

/**
 * The literal the editor composes, as the engine's own §6.1 grammar writes it — `[[1, 2], [3, 4]]`
 * with `, ` between cells and rows, an empty cell as `0`, **and no space the parser would refuse**.
 */
fun MatrixEditorState.compose(): String = cells.chunked(cols)
    .joinToString(", ", prefix = "[", postfix = "]") { row ->
        row.joinToString(", ", prefix = "[", postfix = "]") { it.ifEmpty { "0" } }
    }

/**
 * The cell grammar: what the text a cell has accumulated may become.
 *
 * **Four rules, each the engine's rather than this file's.** A `-` only ever leads (§6.1's
 * `[−] number`); a `.` appears at most once (`Tokenizer.scanNumber`'s single-point scan); a digit
 * is the ASCII range and never [Char.isDigit], whose Unicode `Nd` acceptance the tokenizer's own
 * KDoc refuses by name; and the cell is capped at 16 characters, one more than the 15 significant
 * digits the engine rounds at, so a cell can always be the *complete* value the user meant.
 * **The first character outside the grammar ends the cell** — which is what makes this a filter
 * over *typed* input rather than a validator over pasted text: the editor's cells are typed, and
 * the panel's insert is the only path a cell takes out of it.
 */
fun cellText(text: String): String {
    val out = StringBuilder()
    var seenDot = false
    for ((index, ch) in text.withIndex()) {
        when {
            ch == '-' && index == 0 -> out.append(ch)
            ch in '0'..'9' -> out.append(ch)
            ch == '.' && !seenDot && out.isNotEmpty() -> {
                out.append(ch)
                seenDot = true
            }
            else -> break
        }
        if (out.length >= MAX_CELL_LENGTH) break
    }
    return out.toString()
}

/** One more than the digits the engine's arithmetic carries; see [cellText]'s fourth rule. */
private const val MAX_CELL_LENGTH = 16


/**
 * The reusable editor grid: the dimension steppers and the rows of cells, **and nothing that
 * presents it** — no popup, no scrim, no animation, no insert control.
 *
 * **Extracted from the calculator's `[ ]` panel when Matrix became its own tab.** The panel this
 * content used to live inside was a calculator accessory: it drew over the calculator keypad, routed
 * the keypad's digits into the focused cell, and inserted the composed literal into the expression.
 * All three of those are now the standalone workbench's business — the screen owns its keypad and
 * its operations — so what remains here is the one part that was never the calculator's: the grid a
 * person types a matrix into. The state above ([MatrixEditorState], [cellText], [MatrixEditorSaver])
 * is unchanged by the extraction; only the presentation left.
 *
 * **No digits of its own, exactly as the panel had none.** The caller routes its keypad presses to
 * [MatrixEditorState.edit]/[MatrixEditorState.backspace]/[MatrixEditorState.toggleSign] on the
 * focused cell — the workbench does this from the converter keypad's fourteen specs. A grid carrying
 * its own keypad would be a second number-entry surface to keep in step with the first.
 *
 * ## What is untested, stated as the panel stated it
 *
 * The rendering is a device: the fills, the hairlines and the focus edge are below what this
 * module's JVM suite can see. **[MatrixEditorState] and the functions above it are the whole
 * testable surface**, and `MatrixEditorStateTest` says so.
 */
@Composable
fun MatrixEditorGrid(
    state: MatrixEditorState,
    onStateChange: (MatrixEditorState) -> Unit,
    modifier: Modifier = Modifier,
    onCellTap: () -> Unit = {},
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        val colors = AionTheme.colors
        // The steppers, one pair per side, and the caption between them is the value — the same
        // read-the-current-value rule the DEG key records.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stepper(
                label = "rows",
                value = state.rows,
                onStep = { onStateChange(state.resize(it, state.cols)) },
            )
            Stepper(
                label = "columns",
                value = state.cols,
                onStep = { onStateChange(state.resize(state.rows, it)) },
            )
        }
        // The grid, row-major, the focused cell in the accent — the one accent use on this grid, the
        // same budget discipline the converter's hero records for its own single accented figure. The
        // cells are the flat family's fill and hairline rather than the matte panel's own colours, for
        // the reason the converter is flat: a cell is an entry field, not a panel.
        Column(verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
            for (r in 0 until state.rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap, Alignment.CenterHorizontally),
                ) {
                    for (c in 0 until state.cols) {
                        val index = r * state.cols + c
                        val focused = index == state.focused
                        // **Two hairlines of focus, and not a new width token.** The focused cell's
                        // edge is the matte hairline doubled — a token-derived figure rather than a
                        // second width this object would have to keep in step with the first.
                        val borderWidth = if (focused) AionShapes.matteHairline * 2 else AionShapes.matteHairline
                        Box(
                            modifier = Modifier
                                .size(MATRIX_CELL_SIZE)
                                .clip(RoundedCornerShape(AionShapes.flatRow))
                                .background(colors.bgFlatFill)
                                // **The ink variant for the focus edge**: the focused cell must be
                                // findable at a glance, and dark Volt colour 1 on the flat fill is 2.05:1
                                // — `accentText` is the legible form of the same hue. See `AccentDuo`.
                                .border(borderWidth, if (focused) colors.accentText else colors.bgFlatHairline, RoundedCornerShape(AionShapes.flatRow))
                                .clickable {
                                    onStateChange(state.focus(index))
                                    onCellTap()
                                }
                                .semantics {
                                    contentDescription =
                                        "matrix cell row ${r + 1}, column ${c + 1}: ${state.cells[index].ifEmpty { "empty" }}"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = AionTheme.typography.displayText(state.cells[index].ifEmpty { "·" }, AionTypeScale.expression),
                                style = AionTheme.typography.expression,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One dimension stepper: a minus, the value, a plus, named for what it counts. */
@Composable
private fun Stepper(label: String, value: Int, onStep: (Int) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconGlassButton(
            contentDescription = "one fewer $label",
            onClick = { onStep(value - 1) },
            enabled = value > 1,
        ) {
            Text(
                text = AionTheme.typography.displayText("−", AionTypeScale.keyLabelFn),
                style = AionTheme.typography.keyLabelFn,
                color = AionTheme.colors.textSecondary,
            )
        }
        Text(
            text = AionTheme.typography.displayText("$value", AionTypeScale.keyLabelFn),
            style = AionTheme.typography.keyLabelFn,
            color = AionTheme.colors.textPrimary,
            modifier = Modifier.width(AION_ICON_BUTTON_SIZE),
            textAlign = TextAlign.Center,
        )
        IconGlassButton(
            contentDescription = "one more $label",
            onClick = { onStep(value + 1) },
            enabled = value < MATRIX_EDITOR_MAX_DIMENSION,
        ) {
            Text(
                text = AionTheme.typography.displayText("+", AionTypeScale.keyLabelFn),
                style = AionTheme.typography.keyLabelFn,
                color = AionTheme.colors.textSecondary,
            )
        }
    }
}

/**
 * The saver that puts a half-typed grid in the rotation Bundle: three ints and the cells, the one
 * shape [listSaver] exists for — and the constructor's `require`s re-check the restored shape, so
 * a corrupted Bundle is a crash on restore rather than a grid that draws three cells as four.
 */
val MatrixEditorSaver = listSaver(
    save = { listOf(it.rows, it.cols, it.focused) + it.cells },
    restore = { values ->
        val rows = values[0] as Int
        val cols = values[1] as Int
        val focused = values[2] as Int
        MatrixEditorState(rows, cols, values.drop(3).map { it as String }, focused)
    },
)
