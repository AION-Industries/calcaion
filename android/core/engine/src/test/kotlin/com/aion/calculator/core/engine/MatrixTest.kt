package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 3, batch 2: the matrix literal, the typed arithmetic, and the display that mirrors the
 * grammar.
 *
 * Golden values carry their derivations (rule 5); the properties are rule 4: `A·A⁻¹ = I`,
 * `A/A = I`, `A^0 = I`, transpose-of-transpose lands with batch 3's `transpose`, and the D10
 * string round-trip — a formatted matrix re-parses and re-evaluates to the same value.
 *
 * The pivot contract (D3) is pinned on an input where first-non-zero and largest-magnitude
 * disagree, by name, so a future reorder is a red test rather than a silent last-digit change.
 */
class MatrixTest {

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

    /** Every cell within `1e-12` of its counterpart, shapes equal — the round-trip tolerance. */
    private fun assertSameMatrix(what: String, expected: Value.Matrix, actual: Value.Matrix) {
        assertEquals("$what: shapes differ (${expected.rows}×${expected.cols} vs ${actual.rows}×${actual.cols})", expected.rows, actual.rows)
        assertEquals("$what: shapes differ", expected.cols, actual.cols)
        expected.cells.forEachIndexed { i, want ->
            assertTrue(
                "$what: cell $i expected ${want.toPlainString()}, got ${actual.cells[i].toPlainString()}",
                want.subtract(actual.cells[i]).abs() < BigDecimal("0.000000000001"),
            )
        }
    }

    private fun of(vararg rows: String): Value.Matrix {
        val parsed = rows.map { row -> row.split(",").map { BigDecimal(it.trim()) } }
        return Value.Matrix(parsed.size, parsed[0].size, parsed.flatten())
    }

    // ---- the grammar (D6) ---------------------------------------------

    @Test
    fun `a literal parses and evaluates cell for cell`() {
        assertSameMatrix("2×2", of("1,2", "3,4"), matrix("[[1,2],[3,4]]"))
        // A vector is a 1×n matrix and nothing else (D7) — no third sibling.
        assertSameMatrix("row vector", of("1,2,3"), matrix("[[1,2,3]]"))
        assertSameMatrix("column vector", of("1", "2", "3"), matrix("[[1],[2],[3]]"))
        assertEquals("[[1, 2], [3, 4]]", run("[[1,2],[3,4]]"))
    }

    @Test
    fun `a cell is a number with an optional minus and nothing else`() {
        assertSameMatrix("negative cells", of("-1,2", "3,-4"), matrix("[[-1,2],[3,-4]]"))
        // `[[1,x]]` — a name in a cell is malformed text, not an unknown identifier.
        assertEquals(ExpressionError.Syntax::class, failWith("[[1,x]]")::class)
        // `[[1+1]]` — composition is the editor's job; a cell is data (§1 non-goal).
        assertEquals(ExpressionError.Syntax::class, failWith("[[1+1]]")::class)
    }

    @Test
    fun `a ragged row is a syntax error at the row that disagrees`() {
        // The second row has three cells where the first has two; the caret belongs at that row.
        val error = failWith("[[1,2],[3,4,5]]")
        assertTrue("expected a Syntax error, got $error", error is ExpressionError.Syntax)
        // The position names the second row's opening bracket: index 7 in the source.
        assertEquals(7, (error as ExpressionError.Syntax).position)
    }

    @Test
    fun `an empty row or an empty matrix is a syntax error`() {
        assertEquals(ExpressionError.Syntax::class, failWith("[[]]")::class)
        // `[]` alone never enters the matrix production — the second '[' is missing.
        assertEquals(ExpressionError.Syntax::class, failWith("[]")::class)
        assertEquals(ExpressionError.Syntax::class, failWith("[[1,2],[]]")::class)
    }

    @Test
    fun `brackets do not mean anything anywhere else`() {
        // `f[1]` and `(1,2)` were syntax errors before Phase 3 and stay syntax errors: the
        // brackets lex, and nothing but the matrix production accepts them (§6.1).
        assertEquals(ExpressionError.Syntax::class, failWith("sin[1]")::class)
        assertEquals(ExpressionError.Syntax::class, failWith("(1,2)")::class)
    }

    @Test
    fun `a literal past twelve by twelve is a cost refusal not a grammar one`() {
        // §8.4: the cap is Domain because the text is well formed; the engine declines the cost.
        val wide = "[[" + (1..13).joinToString(",") { it.toString() } + "]]"
        assertEquals(
            ExpressionError.Domain("matrix", "a literal larger than 12×12"),
            failWith(wide),
        )
    }

    // ---- arithmetic, golden, with derivations -------------------------

    @Test
    fun `addition and subtraction are element wise and shape checked`() {
        // [[1,2],[3,4]] + [[5,6],[7,8]] = [[6,8],[10,12]]
        assertEquals("[[6, 8], [10, 12]]", run("[[1,2],[3,4]]+[[5,6],[7,8]]"))
        // [[5,6],[7,8]] - [[1,2],[3,4]] = [[4,4],[4,4]]
        assertEquals("[[4, 4], [4, 4]]", run("[[5,6],[7,8]]-[[1,2],[3,4]]"))
    }

    @Test
    fun `row by column multiplication`() {
        // [[1,2],[3,4]]·[[5,6],[7,8]]: c11 = 1·5+2·7 = 19, c12 = 1·6+2·8 = 22,
        // c21 = 3·5+4·7 = 43, c22 = 3·6+4·8 = 50 — the example the Value KDoc has
        // promised since Phase 1.
        assertEquals("[[19, 22], [43, 50]]", run("[[1,2],[3,4]]*[[5,6],[7,8]]"))
        // Inner dimensions must agree: (1×2)·(1×2) has no meaning.
        assertEquals(
            ExpressionError.Domain("*", "a 1×2 matrix and a 1×2 matrix"),
            failWith("[[1,2]]*[[3,4]]"),
        )
    }

    @Test
    fun `a shape mismatch names both shapes in the message`() {
        // D5: the reason is the thing a user holding a phone can act on — which two shapes.
        assertEquals(
            ExpressionError.Domain("+", "a 2×2 matrix and a 2×3 matrix"),
            failWith("[[1,2],[3,4]]+[[1,2,3],[4,5,6]]"),
        )
    }

    @Test
    fun `a scalar scales from either side and never broadcasts`() {
        assertEquals("[[2, 4], [6, 8]]", run("2*[[1,2],[3,4]]"))
        assertEquals("[[2, 4], [6, 8]]", run("[[1,2],[3,4]]*2"))
        // Element-wise by a scalar, with the ordinary zero-divisor refusal.
        assertEquals("[[0.5, 1], [1.5, 2]]", run("[[1,2],[3,4]]/2"))
        assertEquals(ExpressionError.DivisionByZero, failWith("[[1,2],[3,4]]/0"))
        // §6.3: no silent broadcast — `1 + [[1]]` is a Domain, not a matrix of twos.
        assertEquals(
            ExpressionError.Domain("+", "a scalar and a 1×1 matrix"),
            failWith("1+[[1]]"),
        )
        assertEquals(
            ExpressionError.Domain("-", "a 1×1 matrix and a scalar"),
            failWith("[[1]]-1"),
        )
    }

    @Test
    fun `division is multiplication by the inverse`() {
        // A/I is A, because inv(I) = I.
        assertEquals("[[1, 2], [3, 4]]", run("[[1,2],[3,4]]/[[1,0],[0,1]]"))
    }

    @Test
    fun `a singular divisor is division by zero`() {
        // [[1,2],[2,4]] has determinant 1·4−2·2 = 0, so no inverse exists — D4's sentence.
        assertEquals(ExpressionError.DivisionByZero, failWith("[[1,2],[2,4]]/[[1,2],[2,4]]"))
    }

    @Test
    fun `a complex operand never meets a matrix`() {
        assertEquals(
            ExpressionError.Domain("*", "a complex value and a 1×1 matrix"),
            failWith("i*[[1]]"),
        )
        assertEquals(
            ExpressionError.Domain("+", "a 1×1 matrix and a complex value"),
            failWith("[[1]]+i"),
        )
    }

    @Test
    fun `unary minus negates every cell`() {
        // -[[-1,2],[-3,4]] = [[1,-2],[3,-4]] — cell for cell, both signs flipped.
        assertEquals("[[1, -2], [3, -4]]", run("-[[-1,2],[-3,4]]"))
    }

    // ---- powers (D2) ---------------------------------------------------

    @Test
    fun `an integer power is repeated multiplication`() {
        // [[2]]^3 = [[8]]; A^0 is the identity of A's size.
        assertEquals("[[8]]", run("[[2]]^3"))
        assertEquals("[[1, 0], [0, 1]]", run("[[1,2],[3,4]]^0"))
        // x² and x³ are the sugar for ^2/^3 (D14), so a square matrix squares.
        assertEquals("[[7, 10], [15, 22]]", run("[[1,2],[3,4]]²"))
        // [[1,2],[3,4]]² = [[1+6, 2+8],[3+12, 6+16]] = [[7,10],[15,22]].
    }

    @Test
    fun `a negative exponent inverts the positive power once`() {
        // [[2]]^-1 = [[0.5]] — power first, one inversion at the end, exactly the order
        // DecimalMath.pow settled for scalars in Phase 1 (D2).
        assertEquals("[[0.5]]", run("[[2]]^-1"))
        // And [[2]]^-2 = inv([[4]]) = [[0.25]].
        assertEquals("[[0.25]]", run("[[2]]^-2"))
    }

    @Test
    fun `a fractional or oversized exponent is a domain refusal`() {
        assertEquals(
            ExpressionError.Domain("^", "an integer exponent up to 100 in magnitude"),
            failWith("[[2]]^0.5"),
        )
        assertEquals(
            ExpressionError.Domain("^", "an integer exponent up to 100 in magnitude"),
            failWith("[[2]]^101"),
        )
        assertEquals(
            ExpressionError.Domain("^", "a non-square 1×2 matrix"),
            failWith("[[1,2]]^2"),
        )
        // Two matrices cannot be exponentiated together — the exponent is an integer scalar.
        assertEquals(
            ExpressionError.Domain("^", "a matrix exponent — the exponent is an integer scalar"),
            failWith("[[2]]^[[2]]"),
        )
    }

    // ---- properties (rule 4) ------------------------------------------

    @Test
    fun `a matrix times its inverse is the identity`() {
        // A/A is A·A⁻¹ on the division arm's one path — and the direct product spelling too.
        assertSameMatrix("A/A is I", of("1,0", "0,1"), matrix("[[1,2],[3,4]]/[[1,2],[3,4]]"))
        assertSameMatrix("A·A⁻¹ is I", of("1,0", "0,1"), matrix("[[1,2],[3,4]]*[[1,2],[3,4]]^-1"))
    }

    @Test
    fun `the formatted matrix re-parses to the same value`() {
        // D10: format() output is input grammar — "[[1, 2], [3, 4]]" pasted back re-evaluates.
        for (source in listOf(
            "[[1,2],[3,4]]",
            "[[-1,2],[3,-4]]",
            "[[1.5]]",
            "[[1,2,3],[4,5,6]]",
            "[[1],[2],[3]]",
        )) {
            val first = matrix(source)
            val formatted = NumberFormatter.format(first)
            val second = Engine().evaluate(formatted).getOrNull() as? Value.Matrix
                ?: error("'$formatted' did not re-parse as a matrix")
            assertSameMatrix("$source drew as '$formatted' but re-parsed differently", first, second)
        }
    }

    @Test
    fun `a big cell goes scientific without grouping so the row still re-parses`() {
        // 1.5e10 in a cell: past the matrix threshold of 9, so scientific — and ungrouped,
        // because a comma inside a cell would be a row separator (§10.1).
        val formatted = NumberFormatter.format(matrix("[[15000000000,2],[3,4]]"))
        assertEquals("[[1.5E10, 2], [3, 4]]", formatted)
        val second = Engine().evaluate(formatted).getOrNull() as? Value.Matrix
            ?: error("scientific cell did not re-parse")
        assertSameMatrix("scientific round trip", matrix("[[15000000000,2],[3,4]]"), second)
    }

    // ---- the pivot contract (D3) --------------------------------------

    @Test
    fun `the pivot is the largest remaining entry and a tie keeps the lowest row`() {
        // This system is where the two rules disagree: first-non-zero would pivot on row 0 (its
        // leading 1), D3 pivots on row 1 (its leading 2), because |2| > |1|. Solving it through
        // the one elimination — the inverse path the `/` and `^-1` spellings share — pins the
        // contract by outcome:  x + y = 3,  2x + y = 4  →  x = 1, y = 2.
        assertEquals("[[1], [2]]", run("[[1,1],[2,1]]^-1*[[3],[4]]"))
    }

    // ---- the adapter sweep (D9), matrix side --------------------------

    @Test
    fun `every scalar function refuses a matrix argument with a domain error`() {
        // The complex sweep in ComplexTest proves the adapter for Complex; this is the same proof
        // for Matrix. The value-aware names are excluded because they answer or refuse by design,
        // and the matrix family (batch 3) is excluded because a matrix is exactly what it accepts.
        // `log_b` stands beside `logb`: the alias shares its entry, value-aware body and all.
        val valueAware = setOf("abs", "re", "im", "conj", "arg", "ln", "log", "log2", "logb", "log_b", "exp")
        // An alias is the same entry under a second name, so its refusal carries the canonical
        // name the entry was registered with — `arcsin([[1]])` refuses as `asin`.
        val aliases = mapOf(
            "arcsin" to "asin", "arccos" to "acos", "arctan" to "atan", "arccot" to "acot",
            "arcsinh" to "asinh", "arccosh" to "acosh", "arctanh" to "atanh", "log_b" to "logb",
        )
        val matrixGated = setOf("transpose", "det", "inv", "trace", "rank", "rref", "lu", "solve", "eig")
        val table = mutableMapOf<String, FunctionEntry>()
        FunctionRegistry.install(table, EvalContext())
        for ((name, entry) in table) {
            if (name in valueAware || name in matrixGated) continue
            val args = List(maxOf(entry.minArgs, 1)) { "[[1]]" }.joinToString(",")
            assertEquals(
                "the scalar registration '$name' should refuse a matrix argument by name",
                ExpressionError.Domain(aliases[name] ?: name, "a matrix or complex value"),
                failWith("$name($args)"),
            )
        }
        // And the value-aware complex family refuses a matrix by its own name.
        for (name in listOf("re", "im", "conj", "arg", "abs")) {
            assertEquals(
                ExpressionError.Domain(name, "a matrix value"),
                failWith("$name([[1]])"),
            )
        }
    }
}
