package com.aion.calculator.ui

import com.aion.calculator.designsystem.components.ConverterTables
import com.aion.calculator.designsystem.components.KeyRole
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.MatrixEditorState
import com.aion.calculator.designsystem.components.backspace
import com.aion.calculator.designsystem.components.toggleSign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import java.math.BigDecimal
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Matrix workbench's pure edge: operation expressions, settled evaluation through the existing
 * engine, refusals as strings, and the numeric keypad's cell actions.
 *
 * **Why this file exists rather than assertions in the composable.** `:app` has no Compose UI
 * testing, so everything the workbench screen decides that can be a pure function is one — the
 * expression an operation composes, the answer or refusal that expression earns, and the cell
 * action a keypad press names — and this suite holds those decisions without a composition.
 * Evaluation drives the existing engine with hand-built matrix literals, exactly as the
 * calculator's own `[ ]` insert path did, and a refusal is asserted as the string the result card
 * draws: never an exception reaching the screen.
 */
class MatrixWorkbenchTest {

    private fun editor(rows: Int, cols: Int, vararg cells: String): MatrixEditorState =
        MatrixEditorState(rows = rows, cols = cols, cells = cells.toList(), focused = 0)

    private val sampleA = editor(2, 2, "1", "2", "3", "4")
    private val sampleB = editor(2, 2, "5", "6", "7", "8")

    // The symbolic mapping: A and B are the workbench's two operands, and the engine's function
    // names are MatrixFunctions.install's, verbatim.

    @Test
    fun `each unary operation names its target matrix`() {
        assertEquals("det(A)", matrixOperationExpression(MatrixOp.DET, targetIsB = false))
        assertEquals("det(B)", matrixOperationExpression(MatrixOp.DET, targetIsB = true))
        assertEquals("inv(A)", matrixOperationExpression(MatrixOp.INVERSE, targetIsB = false))
        assertEquals("inv(B)", matrixOperationExpression(MatrixOp.INVERSE, targetIsB = true))
        assertEquals("transpose(A)", matrixOperationExpression(MatrixOp.TRANSPOSE, targetIsB = false))
        assertEquals("transpose(B)", matrixOperationExpression(MatrixOp.TRANSPOSE, targetIsB = true))
        assertEquals("rank(A)", matrixOperationExpression(MatrixOp.RANK, targetIsB = false))
        assertEquals("rank(B)", matrixOperationExpression(MatrixOp.RANK, targetIsB = true))
        assertEquals("rref(A)", matrixOperationExpression(MatrixOp.RREF, targetIsB = false))
        assertEquals("rref(B)", matrixOperationExpression(MatrixOp.RREF, targetIsB = true))
        assertEquals("eig(A)", matrixOperationExpression(MatrixOp.EIGEN, targetIsB = false))
        assertEquals("eig(B)", matrixOperationExpression(MatrixOp.EIGEN, targetIsB = true))
    }

    @Test
    fun `the operation labels are the preview's short labels, so four fit a row without wrapping mid-word`() {
        assertEquals(
            listOf("det", "Inverse", "Transpose", "Rank", "RREF", "Eigen", "A × B", "Solve Ax=b"),
            MatrixOp.entries.map { it.label },
        )
    }

    @Test
    fun `the binary operations take both matrices whichever target is selected`() {
        assertEquals("A*B", matrixOperationExpression(MatrixOp.MULTIPLY, targetIsB = false))
        assertEquals("A*B", matrixOperationExpression(MatrixOp.MULTIPLY, targetIsB = true))
        assertEquals("solve(A,B)", matrixOperationExpression(MatrixOp.SOLVE, targetIsB = false))
        assertEquals("solve(A,B)", matrixOperationExpression(MatrixOp.SOLVE, targetIsB = true))
    }

    @Test
    fun `the literal expression substitutes the composed grids`() {
        assertEquals(
            "det([[1, 2], [3, 4]])",
            matrixLiteralExpression(MatrixOp.DET, sampleA, sampleB, targetIsB = false),
        )
        assertEquals(
            "inv([[5, 6], [7, 8]])",
            matrixLiteralExpression(MatrixOp.INVERSE, sampleA, sampleB, targetIsB = true),
        )
        assertEquals(
            "[[1, 2], [3, 4]]*[[5, 6], [7, 8]]",
            matrixLiteralExpression(MatrixOp.MULTIPLY, sampleA, sampleB, targetIsB = false),
        )
        assertEquals(
            "solve([[1, 2], [3, 4]], [[5, 6], [7, 8]])",
            matrixLiteralExpression(MatrixOp.SOLVE, sampleA, sampleB, targetIsB = true),
        )
    }

    // Settled evaluation: the engine answers, and the result card's string is the engine
    // formatter's — the same string a calculator commit would carry.

    /**
     * **The determinant is compared with tolerance, and so is the inverse below.** The engine's own
     * suite does the same (`MatrixFunctionsTest`'s `assertNearScalar`): its elimination runs through
     * widened doubles, so `det([[1,2],[3,4]])` settles at −2 to double precision and the formatted
     * string carries the last-digit noise (`-2.00000000000001`) — on the calculator's result line
     * exactly as here, since both draw through `displayString`. Asserting the exact string would
     * pin noise as a contract; asserting the expression exact and the value near is the claim the
     * workbench actually makes.
     */
    @Test
    fun `determinant, transpose and rank settle on the sample matrix`() {
        val det = evaluateMatrixOperation(MatrixOp.DET, sampleA, sampleB, targetIsB = false)
        assertTrue("det settles, was $det", det is MatrixOutcome.Settled)
        assertEquals("det([[1, 2], [3, 4]])", det.expression)
        assertNear("-2", (det as MatrixOutcome.Settled).result)

        val transpose = evaluateMatrixOperation(MatrixOp.TRANSPOSE, sampleA, sampleB, targetIsB = false)
        assertEquals(
            MatrixOutcome.Settled("transpose([[1, 2], [3, 4]])", "[[1, 3], [2, 4]]"),
            transpose,
        )

        val rank = evaluateMatrixOperation(MatrixOp.RANK, sampleA, sampleB, targetIsB = false)
        assertEquals(
            MatrixOutcome.Settled("rank([[1, 2], [3, 4]])", "2"),
            rank,
        )
    }

    @Test
    fun `inverse and rref settle on the sample matrix`() {
        val inverse = evaluateMatrixOperation(MatrixOp.INVERSE, sampleA, sampleB, targetIsB = false)
        assertTrue("inv settles, was $inverse", inverse is MatrixOutcome.Settled)
        assertEquals("inv([[1, 2], [3, 4]])", inverse.expression)
        assertNearMatrix("[[-2, 1], [1.5, -0.5]]", (inverse as MatrixOutcome.Settled).result)

        val rref = evaluateMatrixOperation(MatrixOp.RREF, sampleA, sampleB, targetIsB = false)
        assertEquals(
            MatrixOutcome.Settled("rref([[1, 2], [3, 4]])", "[[1, 0], [0, 1]]"),
            rref,
        )
    }

    @Test
    fun `eigenvalues settle for a two by two and refuse beyond three by three`() {
        val eig = evaluateMatrixOperation(MatrixOp.EIGEN, sampleA, sampleB, targetIsB = false)
        assertTrue("eig of a 2x2 settles, was $eig", eig is MatrixOutcome.Settled)
        assertEquals("eig([[1, 2], [3, 4]])", eig.expression)

        val big = editor(4, 4, *Array(16) { "1" })
        val refused = evaluateMatrixOperation(MatrixOp.EIGEN, big, sampleB, targetIsB = false)
        assertTrue("eig of a 4x4 refuses, was $refused", refused is MatrixOutcome.Refused)
        assertTrue(
            "the refusal names the closed-form bound, was '${(refused as MatrixOutcome.Refused).refusal}'",
            refused.refusal.contains("3×3"),
        )
    }

    @Test
    fun `A times B and solve settle with both matrices`() {
        val product = evaluateMatrixOperation(MatrixOp.MULTIPLY, sampleA, sampleB, targetIsB = false)
        assertEquals(
            MatrixOutcome.Settled(
                "[[1, 2], [3, 4]]*[[5, 6], [7, 8]]",
                "[[19, 22], [43, 50]]",
            ),
            product,
        )

        val a = editor(2, 2, "2", "1", "1", "3")
        val b = editor(2, 1, "5", "6")
        val solved = evaluateMatrixOperation(MatrixOp.SOLVE, a, b, targetIsB = false)
        assertEquals(
            MatrixOutcome.Settled("solve([[2, 1], [1, 3]], [[5], [6]])", "[[1.8], [1.4]]"),
            solved,
        )
    }

    // Refusals: strings the result card draws, never exceptions. Each case is a matrix the
    // workbench's own grids can hold, so the refusal is reachable from the screen.

    @Test
    fun `a non-square inverse is refused by name and shape`() {
        val wide = editor(2, 3, "1", "2", "3", "4", "5", "6")
        val outcome = evaluateMatrixOperation(MatrixOp.INVERSE, wide, sampleB, targetIsB = false)
        assertEquals(
            MatrixOutcome.Refused(
                "inv([[1, 2, 3], [4, 5, 6]])",
                "inv is undefined for a non-square 2×3 matrix",
            ),
            outcome,
        )
    }

    @Test
    fun `a singular inverse is refused as division by zero`() {
        val singular = editor(2, 2, "1", "2", "2", "4")
        val outcome = evaluateMatrixOperation(MatrixOp.INVERSE, singular, sampleB, targetIsB = false)
        assertEquals(
            MatrixOutcome.Refused("inv([[1, 2], [2, 4]])", "Division by zero"),
            outcome,
        )
    }

    @Test
    fun `a singular solve is refused as division by zero`() {
        val singular = editor(2, 2, "1", "2", "2", "4")
        val b = editor(2, 1, "1", "2")
        val outcome = evaluateMatrixOperation(MatrixOp.SOLVE, singular, b, targetIsB = false)
        assertEquals(
            MatrixOutcome.Refused("solve([[1, 2], [2, 4]], [[1], [2]])", "Division by zero"),
            outcome,
        )
    }

    @Test
    fun `a mismatched product is refused naming both shapes`() {
        val wide = editor(2, 3, "1", "2", "3", "4", "5", "6")
        val outcome = evaluateMatrixOperation(MatrixOp.MULTIPLY, wide, sampleB, targetIsB = false)
        assertTrue("the mismatch refuses, was $outcome", outcome is MatrixOutcome.Refused)
        val refusal = (outcome as MatrixOutcome.Refused).refusal
        assertTrue("the refusal names the left shape, was '$refusal'", refusal.contains("2×3"))
        assertTrue("and the right shape, was '$refusal'", refusal.contains("2×2"))
        assertEquals("[[1, 2, 3], [4, 5, 6]]*[[5, 6], [7, 8]]", outcome.expression)
    }

    @Test
    fun `a non-square determinant is refused rather than answered zero`() {
        val wide = editor(2, 3, "1", "2", "3", "4", "5", "6")
        val outcome = evaluateMatrixOperation(MatrixOp.DET, wide, sampleB, targetIsB = false)
        assertEquals(
            MatrixOutcome.Refused(
                "det([[1, 2, 3], [4, 5, 6]])",
                "det is undefined for a non-square 2×3 matrix",
            ),
            outcome,
        )
    }

    // The numeric keypad: fourteen published specs, fourteen cell actions, dispatched on the
    // table's identity the way the converter and geometry keypads dispatch — position in the
    // flattening of ConverterTables.converter, never on a caption read back off a press.

    @Test
    fun `every converter keypad key names its cell action`() {
        val specs = ConverterTables.converter.flatten()
        assertEquals("fourteen keys, as the converter's own table holds", 14, specs.size)

        val expected: List<MatrixCellAction> = listOf(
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
        for ((spec, action) in specs.zip(expected)) {
            assertEquals("key '${spec.label}'", action, matrixCellActionFor(spec))
        }
    }

    @Test
    fun `a spec the table does not publish names no action`() {
        val stranger = KeySpec("?", "a key this app cannot name", KeyRole.NUMBER)
        assertNull(matrixCellActionFor(stranger))
        // And a published spec is never null, or the keypad would carry a dead key.
        for (spec in ConverterTables.converter.flatten()) {
            assertNotNull("key '${spec.label}' must name an action", matrixCellActionFor(spec))
        }
    }

    @Test
    fun `a cell action edits the focused cell and nothing else`() {
        val state = editor(2, 2, "1", "", "", "").copy(focused = 1)

        val typed = applyMatrixCellAction(state, MatrixCellAction.Edit('7'))
        assertEquals(listOf("1", "7", "", ""), typed.cells)
        assertEquals(1, typed.focused)

        val dotted = applyMatrixCellAction(typed, MatrixCellAction.Edit('.'))
        assertEquals(listOf("1", "7.", "", ""), dotted.cells)

        val backspaced = applyMatrixCellAction(dotted, MatrixCellAction.Backspace)
        assertEquals(listOf("1", "7", "", ""), backspaced.cells)
        assertEquals(state.backspace().cells, applyMatrixCellAction(state, MatrixCellAction.Backspace).cells)

        val signed = applyMatrixCellAction(typed, MatrixCellAction.ToggleSign)
        assertEquals(listOf("1", "-7", "", ""), signed.cells)
        assertEquals(state.toggleSign().cells, applyMatrixCellAction(state, MatrixCellAction.ToggleSign).cells)

        val cleared = applyMatrixCellAction(signed, MatrixCellAction.Clear)
        assertEquals(listOf("", "", "", ""), cleared.cells)
        assertEquals(2, cleared.rows)
        assertEquals(2, cleared.cols)
        assertEquals(0, cleared.focused)
    }

    /** Relative tolerance, the engine suite's own (§8.3): double-precision elimination noise. */
    private fun assertNear(expected: String, actual: String) {
        val want = BigDecimal(expected)
        val got = BigDecimal(actual)
        val tolerance = want.abs().max(BigDecimal.ONE).multiply(BigDecimal("1E-9"))
        assertTrue(
            "'$actual' is within tolerance of '$expected'",
            got.subtract(want).abs().compareTo(tolerance) <= 0,
        )
    }

    /** [assertNear] per cell, over the formatted matrix string's own brackets and commas. */
    private fun assertNearMatrix(expected: String, actual: String) {
        fun cells(of: String): List<String> =
            of.removePrefix("[").removeSuffix("]").split(",").map { it.trim().trim('[', ']') }
        val want = cells(expected)
        val got = cells(actual)
        assertEquals("same cell count in '$actual'", want.size, got.size)
        for ((w, g) in want.zip(got)) assertNear(w, g)
    }
}
