package com.aion.calculator.ui

import com.aion.calculator.core.DisplayPolicy
import com.aion.calculator.core.displayString
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.errorOrNull
import com.aion.calculator.designsystem.components.ConverterTables
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.MatrixEditorState
import com.aion.calculator.designsystem.components.backspace
import com.aion.calculator.designsystem.components.compose
import com.aion.calculator.designsystem.components.edit
import com.aion.calculator.designsystem.components.toggleSign

/**
 * The Matrix workbench's decisions, as pure functions — the arrangement this module uses wherever a
 * screen's behaviour must be holdable without a composition.
 *
 * ## Three decisions live here
 *
 * **The operation expression.** [matrixOperationExpression] names an operation on the workbench's two
 * operands in the symbolic form a person reads — `det(A)`, `A*B`, `solve(A,B)` — with the engine's
 * function names (`MatrixFunctions.install`'s) verbatim, so the mapping is checked against the
 * registrations rather than remembered. **The literal expression** substitutes the composed grids,
 * which is the string the engine evaluates, the string a settled result records in History, and the
 * string *Open in Calculator* hands the calculator — one string for all three, or the three would
 * disagree about what was computed.
 *
 * **The outcome.** [evaluateMatrixOperation] drives the existing [Engine] with the literal expression
 * — the same expression path the calculator's core evaluates — and folds the `Result` into
 * [MatrixOutcome]: a [MatrixOutcome.Settled] carrying the formatter's display string, or a
 * [MatrixOutcome.Refused] carrying the engine error's own sentence. **A refusal is a string, never an
 * exception reaching the screen**, and the engine's `message` ships in the UI by its own contract, so
 * no second wording is invented here. No engine change is needed or made: every operation below is a
 * registration the engine already evaluates.
 *
 * **The keypad.** [matrixCellActionFor] maps the converter keypad's fourteen published specs onto
 * cell actions by their position in the flattening of [ConverterTables.converter] — the positional
 * arrangement `GeometryKeypad.kt` and the converter's own dispatch use, pinned by
 * `MatrixWorkbenchTest` against the table itself, so a moved key fails a test rather than typing the
 * wrong thing. The pill restyle of that keypad is a later batch's work; the *actions* are this
 * batch's, and they do not change when the keys' shape does.
 *
 * ## What this file does not decide
 *
 * **Which matrix is showing** (the screen's A/B switch), **when a settled result is recorded** (the
 * screen, on the operation press — the workbench's `=`), and **how anything is drawn**. The grid
 * itself is the design system's extracted editor; this file only turns its state into expressions and
 * its keypad into edits.
 */

/** The workbench's eight operations, in the order the screen offers them. */
internal enum class MatrixOp(val label: String, val engineName: String?) {
    DET("det", "det"),
    INVERSE("Inverse", "inv"),
    TRANSPOSE("Transpose", "transpose"),
    RANK("Rank", "rank"),
    RREF("RREF", "rref"),
    EIGEN("Eigen", "eig"),
    MULTIPLY("A × B", null),
    SOLVE("Solve Ax=b", "solve"),
}

/**
 * The symbolic expression for [op], and **the one mapping the screen and the tests share.**
 *
 * A unary operation names its target: [targetIsB] selects `B` over `A`, and the selected grid is the
 * operand. The two binary operations take both matrices whichever target is selected — `A*B` and
 * `solve(A,B)` do not change when the user flips the A/B switch to look at the other grid, which is
 * why the parameter exists for them too: one signature, no second question at the call site.
 */
internal fun matrixOperationExpression(op: MatrixOp, targetIsB: Boolean): String {
    val target = if (targetIsB) "B" else "A"
    return when (op) {
        MatrixOp.MULTIPLY -> "A*B"
        MatrixOp.SOLVE -> "solve(A,B)"
        else -> "${op.engineName}($target)"
    }
}

/**
 * [matrixOperationExpression] with the grids composed in place of the letters.
 *
 * Written as its own `when` rather than a `replace` over the symbolic form, because a replace would
 * be a second answer to "which operand goes where" that could drift from the first — and because the
 * engine names contain no `A`/`B` today only by luck, not by contract.
 */
internal fun matrixLiteralExpression(
    op: MatrixOp,
    a: MatrixEditorState,
    b: MatrixEditorState,
    targetIsB: Boolean,
): String {
    val target = if (targetIsB) b else a
    return when (op) {
        MatrixOp.MULTIPLY -> "${a.compose()}*${b.compose()}"
        MatrixOp.SOLVE -> "solve(${a.compose()}, ${b.compose()})"
        else -> "${op.engineName}(${target.compose()})"
    }
}

/** What an operation press settled to: the expression it ran, and either its answer or its refusal. */
internal sealed interface MatrixOutcome {
    val expression: String

    /** The engine answered; [result] is the display string the result card and History both carry. */
    data class Settled(
        override val expression: String,
        val result: String,
    ) : MatrixOutcome

    /** The engine refused; [refusal] is its sentence, drawn in the result card and nowhere recorded. */
    data class Refused(
        override val expression: String,
        val refusal: String,
    ) : MatrixOutcome
}

/**
 * Runs [op] on the two grids through the existing engine and folds the answer into [MatrixOutcome].
 *
 * **A fresh [Engine] per press by default, and that is not the calculator's one-engine rule.**
 * `CalculatorCore` holds one engine for its lifetime because the live preview reuses it across
 * keystrokes; a workbench press is one evaluation, and the caller may supply a held engine, but
 * nothing here is re-evaluated per character, so the guarantee has nothing to hold.
 *
 * **The result is formatted once, by [displayString] under [display]** — the calculator core's own
 * seam, noise floor and all: the engine's matrix elimination runs on widened doubles, so a raw
 * `NumberFormatter.format` would draw `-2.00000000000001`/`0.999999999999994` cells here while the
 * calculator's result line for the same evaluation reads `-2`/`1`. One formatter or the two screens
 * would disagree about one answer, and the string recorded in History is the string shown.
 *
 * **The refusal is the engine error's `message`**, read back with `errorOrNull` because
 * `Engine.evaluate` never throws. The fallback sentence covers a failure carrying no
 * `ExpressionError`, which the engine's sealed errors say cannot happen for a composed literal —
 * stated rather than left as a `!!`, because a crash on an operation press would be this screen's
 * worst possible answer to a question about matrices.
 */
internal fun evaluateMatrixOperation(
    op: MatrixOp,
    a: MatrixEditorState,
    b: MatrixEditorState,
    targetIsB: Boolean,
    display: DisplayPolicy = DisplayPolicy.PUBLISHED,
    engine: Engine = Engine(),
): MatrixOutcome {
    val expression = matrixLiteralExpression(op, a, b, targetIsB)
    val evaluated = engine.evaluate(expression)
    return evaluated.fold(
        onSuccess = { value -> MatrixOutcome.Settled(expression, displayString(value, display)) },
        onFailure = {
            MatrixOutcome.Refused(
                expression,
                evaluated.errorOrNull()?.message ?: UNNAMED_REFUSAL,
            )
        },
    )
}

/** See [evaluateMatrixOperation]: the refusal a failure with no named engine error draws. */
private const val UNNAMED_REFUSAL = "This operation could not be done for these matrices."

/** One keypad press, as the focused cell hears it. */
internal sealed interface MatrixCellAction {

    /** A digit or the decimal point, typed into the focused cell through the cell grammar. */
    data class Edit(val ch: Char) : MatrixCellAction

    /** The focused cell's last character, gone. */
    data object Backspace : MatrixCellAction

    /** The focused cell's sign, toggled — the `±` key's one meaning everywhere in this app. */
    data object ToggleSign : MatrixCellAction

    /** Every cell emptied, the shape kept: `AC` on a grid the user is repopulating. */
    data object Clear : MatrixCellAction
}

/**
 * The fourteen actions in flattening order, **aligned to [ConverterTables.converter] by position**.
 *
 * The last row is `0` then `.` — the order the published rows flatten to — and
 * `MatrixWorkbenchTest` zips both lists and compares them, so a reordering in either is a failing
 * test rather than a key that types a decimal point where a zero was meant.
 */
private val MATRIX_CELL_ACTIONS: List<MatrixCellAction> = listOf(
    MatrixCellAction.Clear,
    MatrixCellAction.ToggleSign,
    MatrixCellAction.Backspace,
    MatrixCellAction.Edit('7'),
    MatrixCellAction.Edit('8'),
    MatrixCellAction.Edit('9'),
    MatrixCellAction.Edit('4'),
    MatrixCellAction.Edit('5'),
    MatrixCellAction.Edit('6'),
    MatrixCellAction.Edit('1'),
    MatrixCellAction.Edit('2'),
    MatrixCellAction.Edit('3'),
    MatrixCellAction.Edit('0'),
    MatrixCellAction.Edit('.'),
)

/**
 * The cell action a drawn keypad spec names, **`null` for a spec this table does not publish** — the
 * geometry keypad's arrangement restated: the sheet draws a fixed table this map covers in full, so a
 * miss is a caller with nothing to dispatch, and visibly inert is the refusal it earns.
 */
internal fun matrixCellActionFor(spec: KeySpec): MatrixCellAction? =
    ConverterTables.converter.flatten().zip(MATRIX_CELL_ACTIONS).toMap()[spec]

/** The flat action list, published for the test that pins the alignment. */
internal fun matrixCellActions(): List<MatrixCellAction> = MATRIX_CELL_ACTIONS

/**
 * One cell action applied to one grid state.
 *
 * `Edit`, `Backspace` and `ToggleSign` are the editor state's own three verbs, reused rather than
 * re-derived — the grammar lives in exactly one place. `Clear` empties every cell and returns the
 * focus to the first, keeping the shape: a user who clears a grid to repopulate it has asked for
 * blanks, not for a new matrix.
 */
internal fun applyMatrixCellAction(state: MatrixEditorState, action: MatrixCellAction): MatrixEditorState =
    when (action) {
        is MatrixCellAction.Edit -> state.edit(action.ch)
        MatrixCellAction.Backspace -> state.backspace()
        MatrixCellAction.ToggleSign -> state.toggleSign()
        MatrixCellAction.Clear -> state.copy(
            cells = List(state.rows * state.cols) { "" },
            focused = 0,
        )
    }
