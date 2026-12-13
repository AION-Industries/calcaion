package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 3, batch 3: the ten-name reduction family, on the one elimination (spec §7.1, §8).
 *
 * Golden values carry their derivations (rule 5); the properties are rule 4: `T(T(A)) = A`,
 * `rref(rref(A)) = rref(A)`, and **substitution-back** — `A·solve(A, b) = b`, the proof a solver
 * solved. `det` of a singular matrix is asserted as the *answer* `0`, per D4's sentence that the
 * singular divisor is the refusal, not the singular determinant.
 */
class MatrixFunctionsTest {

    private fun run(source: String): String {
        val result = Engine().evaluate(source)
        return NumberFormatter.format(
            result.getOrNull() ?: error("expected a value from '$source', got ${result.errorOrNull()}"),
        )
    }

    private fun failWith(source: String): ExpressionError {
        val result = Engine().evaluate(source)
        return result.errorOrNull() ?: error("expected an error from '$source', got ${result.getOrNull()}")
    }

    private fun matrix(source: String): Value.Matrix {
        val result = Engine().evaluate(source)
        return result.getOrNull() as? Value.Matrix
            ?: error("expected a matrix from '$source', got ${result.getOrNull() ?: result.errorOrNull()}")
    }

    private fun scalar(source: String): String {
        val result = Engine().evaluate(source)
        return NumberFormatter.format(
            (result.getOrNull() as? Value.Scalar)?.value
                ?: error("expected a scalar from '$source', got ${result.getOrNull() ?: result.errorOrNull()}"),
        )
    }

    /**
     * A scalar compared as a *number*, within the last-digit slack the elimination's 15-digit
     * divisions earn (spec §8.3's relative-tolerance reasoning): det([[1,2],[3,4]]) is −2 in
     * exact arithmetic and `-2.00000000000001` through Gauss–Jordan at [ENGINE_CONTEXT], and the
     * honest assertion is about the value, not the display string.
     */
    private fun assertNearScalar(what: String, expected: String, source: String) {
        val result = Engine().evaluate(source)
        val got = (result.getOrNull() as? Value.Scalar)?.value
            ?: error("expected a scalar from '$source', got ${result.getOrNull() ?: result.errorOrNull()}")
        val want = BigDecimal(expected)
        assertTrue(
            "$what: expected $expected, got ${got.toPlainString()}",
            want.subtract(got).abs() < BigDecimal("0.00000000001"),
        )
    }

    private fun assertNearMatrix(what: String, expected: Value.Matrix, actual: Value.Matrix) {
        assertEquals("$what: rows", expected.rows, actual.rows)
        assertEquals("$what: cols", expected.cols, actual.cols)
        expected.cells.forEachIndexed { i, want ->
            assertTrue(
                "$what: cell $i expected ${want.toPlainString()}, got ${actual.cells[i].toPlainString()}",
                want.subtract(actual.cells[i]).abs() < BigDecimal("0.00000000001"),
            )
        }
    }

    // ---- transpose and trace -------------------------------------------

    @Test
    fun `transpose swaps rows for columns and twice is the identity`() {
        // T([[1,2],[3,4],[5,6]]) = [[1,3,5],[2,4,6]] — out[c][r] = A[r][c].
        assertEquals("[[1, 3, 5], [2, 4, 6]]", run("transpose([[1,2],[3,4],[5,6]])"))
        // The property: transposing twice returns the original, any shape.
        for (source in listOf("[[1,2],[3,4],[5,6]]", "[[1,2,3]]", "[[1],[2],[3]]")) {
            val original = matrix(source)
            val twice = matrix("transpose(transpose($source))")
            assertEquals("T(T(A)) shape for $source", original.rows, twice.rows)
            assertEquals("T(T(A)) shape for $source", original.cols, twice.cols)
            original.cells.forEachIndexed { i, want ->
                assertEquals("T(T(A)) cell $i for $source", 0, want.compareTo(twice.cells[i]))
            }
        }
    }

    @Test
    fun `trace sums the diagonal`() {
        // trace([[1,2],[3,4]]) = 1 + 4 = 5.
        assertEquals("5", scalar("trace([[1,2],[3,4]])"))
    }

    // ---- determinant ----------------------------------------------------

    @Test
    fun `det of the two by two is minus two`() {
        // det([[1,2],[3,4]]) = 1·4 − 2·3 = −2 — the number the spec's own §13 carries. Compared
        // as a number: the Jordan pivots divide at 15 digits, so the display string carries a
        // last-digit remainder (−2.00000000000001) that is the arithmetic's honest answer.
        assertNearScalar("det 2×2", "-2", "det([[1,2],[3,4]])")
    }

    @Test
    fun `det of a three by three by cofactor derivation`() {
        // det([[1,2,3],[4,5,6],[7,8,10]]) along the first row:
        //   1·(5·10−6·8) − 2·(4·10−6·7) + 3·(4·8−5·7) = 1·2 − 2·(−2) + 3·(−3) = 2 + 4 − 9 = −3.
        assertNearScalar("det 3×3", "-3", "det([[1,2,3],[4,5,6],[7,8,10]])")
    }

    @Test
    fun `det of a singular matrix is zero, an answer not an error`() {
        // det([[1,2],[2,4]]): 1·4 − 2·2 = 0. D4: dividing *by* this matrix is the refusal;
        // its determinant is a perfectly good number.
        assertEquals("0", scalar("det([[1,2],[2,4]])"))
    }

    @Test
    fun `det and the reduction's own pivot product agree with a hand value`() {
        // A permutation swaps rows once, so det is the negated diagonal product:
        // det([[0,2],[3,4]]) = 0·4 − 2·3 = −6, and the D3 pivot must swap to find the 3 first.
        assertNearScalar("det with a swap", "-6", "det([[0,2],[3,4]])")
    }

    // ---- inverse --------------------------------------------------------

    @Test
    fun `inv of the two by two by the adjugate`() {
        // inv([[1,2],[3,4]]) = (1/det)·[[4,−2],[−3,1]] with det = −2, so [[−2,1],[1.5,−0.5]] —
        // compared cell for cell, for the same 15-digit reason as det.
        val expected = Value.Matrix(
            2, 2,
            listOf(BigDecimal("-2"), BigDecimal.ONE, BigDecimal("1.5"), BigDecimal("-0.5")),
        )
        assertNearMatrix("inv 2×2", expected, matrix("inv([[1,2],[3,4]])"))
    }

    @Test
    fun `inv of a singular matrix is division by zero`() {
        assertEquals(ExpressionError.DivisionByZero, failWith("inv([[1,2],[2,4]])"))
    }

    // ---- rank and rref --------------------------------------------------

    @Test
    fun `rank counts the pivots`() {
        // [[1,2],[2,4]] has one independent row (the second is twice the first): rank 1.
        assertEquals("1", scalar("rank([[1,2],[2,4]])"))
        assertEquals("3", scalar("rank(identity(3))"))
    }

    @Test
    fun `rref reduces and is idempotent`() {
        // rref([[1,2],[2,4]]): row2 − 2·row1 = [0,0], so [[1,2],[0,0]].
        assertEquals("[[1, 2], [0, 0]]", run("rref([[1,2],[2,4]])"))
        // A free column in the middle: [[0,1,2],[0,3,6]] → [[0,1,2],[0,0,0]].
        assertEquals("[[0, 1, 2], [0, 0, 0]]", run("rref([[0,1,2],[0,3,6]])"))
        // The property: a reduced matrix reduces to itself, every cell.
        for (source in listOf("[[1,2],[2,4]]", "[[0,1,2],[0,3,6]]", "[[1,2],[3,4]]")) {
            val once = matrix("rref($source)")
            val twice = matrix("rref(rref($source))")
            assertEquals("rref idempotence shape for $source", once.rows, twice.rows)
            assertEquals("rref idempotence shape for $source", once.cols, twice.cols)
            once.cells.forEachIndexed { i, want ->
                assertEquals("rref idempotence cell $i for $source", 0, want.compareTo(twice.cells[i]))
            }
        }
    }

    // ---- solve ----------------------------------------------------------

    @Test
    fun `solve answers the pivot test's system`() {
        // x + y = 3, 2x + y = 4 → x = 1, y = 2 (the system that distinguishes the pivot rules).
        assertEquals("[[1], [2]]", run("solve([[1,1],[2,1]],[[3],[4]])"))
        // b as a row vector is the same question (D7) and gets the same column answer.
        assertEquals("[[1], [2]]", run("solve([[1,1],[2,1]],[[3,4]])"))
    }

    @Test
    fun `solve substitutes back`() {
        // The property that proves a solver: A·solve(A, b) = b.
        val a = "[[2,1,0],[1,3,1],[0,1,2]]"
        val b = "[[4],[7],[5]]"
        val product = matrix("($a)*solve($a,$b)")
        val expected = matrix(b)
        assertEquals(expected.rows, product.rows)
        assertEquals(expected.cols, product.cols)
        expected.cells.forEachIndexed { i, want ->
            assertEquals("substitution-back cell $i", 0, want.compareTo(product.cells[i]))
        }
    }

    @Test
    fun `a singular system is refused as division by zero`() {
        assertEquals(ExpressionError.DivisionByZero, failWith("solve([[1,2],[2,4]],[[1],[2]])"))
        // And a b of the wrong shape is a shape refusal, not a solver failure.
        assertEquals(
            ExpressionError.Domain("solve", "a 2×2 matrix and a 3×1 matrix"),
            failWith("solve([[1,2],[2,4]],[[1],[2],[3]])"),
        )
    }

    // ---- identity, zeros, lu --------------------------------------------

    @Test
    fun `identity and zeros build their matrices`() {
        assertEquals("[[1, 0, 0], [0, 1, 0], [0, 0, 1]]", run("identity(3)"))
        assertEquals("[[0, 0, 0], [0, 0, 0]]", run("zeros(2,3)"))
        // Dimensions are whole numbers 1..12 (§8.4) — refused by name, with the range in the reason.
        assertEquals(
            ExpressionError.Domain("identity", "a whole number from 1 to 12"),
            failWith("identity(0)"),
        )
        assertEquals(
            ExpressionError.Domain("identity", "a whole number from 1 to 12"),
            failWith("identity(13)"),
        )
        assertEquals(
            ExpressionError.Domain("identity", "an argument that is not a whole number"),
            failWith("identity(1.5)"),
        )
    }

    @Test
    fun `lu returns L and U in one block and multiplies back when no swap occurred`() {
        // [[4,1],[1,3]] is diagonally dominant, so the D3 pivot keeps the row order and PA = LU
        // with P = I: L = [[1,0],[0.25,1]], U = [[4,1],[0,2.75]] — the 0.25 is 1/4, the 2.75 is
        // 3 − (1/4)·1.
        assertEquals("[[1, 0, 4, 1], [0.25, 1, 0, 2.75]]", run("lu([[4,1],[1,3]])"))
        // L·U (splitting the halves back out) returns A — the factorisation's own round trip.
        val block = matrix("lu([[4,1],[1,3]])")
        val left = Value.Matrix(2, 2, block.cells.subList(0, 2) + block.cells.subList(4, 6))
        val right = Value.Matrix(2, 2, block.cells.subList(2, 4) + block.cells.subList(6, 8))
        val product = MatrixMath.multiply("*", left, right)
        val original = matrix("[[4,1],[1,3]]")
        original.cells.forEachIndexed { i, want ->
            assertEquals("L·U cell $i", 0, want.compareTo(product.cells[i]))
        }
    }

    @Test
    fun `lu of a singular matrix is division by zero`() {
        // Spec §7.1: the factorisation refuses at a zero pivot, the same sentence as inv's.
        assertEquals(ExpressionError.DivisionByZero, failWith("lu([[1,2],[2,4]])"))
    }

    // ---- eig (D11) ------------------------------------------------------

    @Test
    fun `eig of the rotation is the pair plus-minus i`() {
        // [[0,−1],[1,0]] rotates by 90°; its characteristic polynomial is λ² + 1, so the pair is
        // ±i — row one the real parts (both 0), row two the imaginary parts (+1 before −1 by the
        // order contract).
        assertEquals("[[0, 0], [1, -1]]", run("eig([[0,-1],[1,0]])"))
    }

    @Test
    fun `eig of the two by two is the quadratic on trace and determinant`() {
        // [[1,2],[3,4]]: tr = 5, det = −2, λ = (5 ± √33)/2 with √33 = 5.744562646538029
        // → 5.37228132326901 and −0.372281323269014 (Python at 16 digits, an independent tool).
        val eigen = matrix("eig([[1,2],[3,4]])")
        assertEquals(2, eigen.rows)
        assertEquals(2, eigen.cols)
        assertTrue("real 1", BigDecimal("5.37228132326901").subtract(eigen.cells[0]).abs() < BigDecimal("0.000000000001"))
        assertTrue("real 2", BigDecimal("-0.372281323269014").subtract(eigen.cells[1]).abs() < BigDecimal("0.000000000001"))
        assertEquals(0, BigDecimal.ZERO.compareTo(eigen.cells[2]))
        assertEquals(0, BigDecimal.ZERO.compareTo(eigen.cells[3]))
    }

    @Test
    fun `eig of a diagonal is the diagonal, descending`() {
        // diag(1,2,3): the characteristic polynomial factors into (λ−1)(λ−2)(λ−3); the order
        // contract says descending real parts.
        assertEquals("[[3, 2, 1], [0, 0, 0]]", run("eig([[1,0,0],[0,2,0],[0,0,3]])"))
    }

    @Test
    fun `eig of a rotation with a spectator is one real and one pair`() {
        // [[0,−1,0],[1,0,0],[0,0,5]]: the z-block is the ±i pair, the spectator is 5 — one real
        // root and a conjugate pair through Cardano's door, sorted real-descending.
        val eigen = matrix("eig([[0,-1,0],[1,0,0],[0,0,5]])")
        assertEquals(2, eigen.rows)
        assertEquals(3, eigen.cols)
        assertTrue("the real root", BigDecimal("5").subtract(eigen.cells[0]).abs() < BigDecimal("0.000000000001"))
        assertEquals("pair re", 0, BigDecimal.ZERO.compareTo(eigen.cells[1]))
        assertEquals("pair re", 0, BigDecimal.ZERO.compareTo(eigen.cells[2]))
        assertTrue("pair +im", BigDecimal.ONE.subtract(eigen.cells[4]).abs() < BigDecimal("0.000000000001"))
        assertTrue("pair -im", BigDecimal("-1").subtract(eigen.cells[5]).abs() < BigDecimal("0.000000000001"))
    }

    @Test
    fun `eig beyond three by three is the closed-form cap`() {
        assertEquals(
            ExpressionError.Domain("eig", "matrices larger than 3×3 - closed forms exist only for 2×2 and 3×3"),
            failWith("eig(identity(4))"),
        )
    }

    // ---- the gates ------------------------------------------------------

    @Test
    fun `matrix functions refuse non-matrices by shape`() {
        assertEquals(ExpressionError.Domain("det", "a scalar"), failWith("det(5)"))
        assertEquals(ExpressionError.Domain("transpose", "a complex value"), failWith("transpose(i)"))
        assertEquals(
            ExpressionError.Domain("det", "a non-square 1×2 matrix"),
            failWith("det([[1,2]])"),
        )
    }
}
