package com.aion.calculator.core.engine

import java.math.BigDecimal

/** The largest literal the parser admits, each way (spec §8.4). */
internal const val MATRIX_LITERAL_MAX = 12

/** The largest `|n|` a matrix `^` accepts (spec §8.4, D2). */
internal const val MATRIX_POWER_MAX = 100

/**
 * The matrix-only functions' gate: a matrix answers itself, anything else is refused by name with
 * the *shape* in the reason — D9's adapter read right-to-left, and the reason the message for
 * `transpose(i)` is "a complex value" and not the adapter's two-kind sentence.
 */
internal fun Value.matrixOrDomain(name: String): Value.Matrix = (this as? Value.Matrix)
    ?: throw EngineException(ExpressionError.Domain(name, MatrixMath.shapeOf(this)))

/**
 * The matrix arithmetic and the one elimination routine its reduction family shares — the
 * [DecimalMath] of the third sibling. Batch 3's `rref`, `rank`, `solve`, `det` and `lu` are built
 * on [eliminate]; a second elimination anywhere in the module is a review rejection, because the
 * roadmap's "solving via the same reduction path, not a separate solver" is a shape the code must
 * keep (spec §8.1).
 *
 * ## The pivot contract (D3), and why it is here in writing
 *
 * **Every elimination below picks its pivot as the remaining row with the largest `abs(entry)`,
 * ties to the lowest row index.** Elimination divides by the pivot at [ENGINE_CONTEXT], so the
 * order of operations changes the last digits, and "first non-zero" is exact only in an engine
 * that never divides — this one divides in nearly every step. Largest-magnitude is the choice
 * that keeps the divisor farthest from zero, which is the direction that minimizes the rounding
 * it causes; ties to the lowest index make the answer a function of the input alone. A test pins
 * the choice on an input where the two rules disagree, so a reorder is a red test, not a silent
 * last-digit change.
 *
 * ## Domain refusals name the shapes (D5)
 *
 * `Domain(op, "a 2×2 and a 2×3 matrix")` — the message names both operands, because *which two
 * shapes disagreed* is the thing a user holding a phone can act on. A singular matrix is
 * [ExpressionError.DivisionByZero] (D4), never an `Infinity` leaking out of a `BigDecimal` divide.
 */
internal object MatrixMath {

    /** Square-only operations say so in one voice rather than a two-shape mismatch sentence. */
    private fun requireSquare(op: String, a: Value.Matrix) {
        if (a.rows != a.cols) {
            throw EngineException(ExpressionError.Domain(op, "a non-square ${a.rows}×${a.cols} matrix"))
        }
    }

    /** The shape sentence a [ExpressionError.Domain] reason carries for one operand. */
    fun shapeOf(value: Value): String = when (value) {
        is Value.Scalar -> "a scalar"
        is Value.Complex -> "a complex value"
        is Value.Matrix -> "a ${value.rows}×${value.cols} matrix"
    }

    /** D5's refusal, in one place, so every operation says it the same way. */
    fun mismatch(op: String, left: Value, right: Value): Nothing =
        throw EngineException(ExpressionError.Domain(op, "${shapeOf(left)} and ${shapeOf(right)}"))

    fun negate(a: Value.Matrix): Value.Matrix = Value.Matrix(a.rows, a.cols, a.cells.map { it.negate() })

    /** Element-wise, shapes must agree exactly — there is no broadcast (§6.3). */
    fun add(op: String, a: Value.Matrix, b: Value.Matrix): Value.Matrix {
        if (a.rows != b.rows || a.cols != b.cols) mismatch(op, a, b)
        return Value.Matrix(a.rows, a.cols, a.cells.mapIndexed { i, x -> x.add(b.cells[i], ENGINE_CONTEXT) })
    }

    fun subtract(op: String, a: Value.Matrix, b: Value.Matrix): Value.Matrix {
        if (a.rows != b.rows || a.cols != b.cols) mismatch(op, a, b)
        return Value.Matrix(a.rows, a.cols, a.cells.mapIndexed { i, x -> x.subtract(b.cells[i], ENGINE_CONTEXT) })
    }

    /** The row-by-column product; inner dimensions must agree. */
    fun multiply(op: String, a: Value.Matrix, b: Value.Matrix): Value.Matrix {
        if (a.cols != b.rows) mismatch(op, a, b)
        val out = ArrayList<BigDecimal>(a.rows * b.cols)
        for (r in 0 until a.rows) {
            for (c in 0 until b.cols) {
                var sum = BigDecimal.ZERO
                for (k in 0 until a.cols) {
                    sum = sum.add(a.cells[r * a.cols + k].multiply(b.cells[k * b.cols + c], ENGINE_CONTEXT), ENGINE_CONTEXT)
                }
                out += sum
            }
        }
        return Value.Matrix(a.rows, b.cols, out)
    }

    /** `s · A` — a scalar may scale a matrix from either side (§6.3). */
    fun scale(a: Value.Matrix, s: BigDecimal): Value.Matrix =
        Value.Matrix(a.rows, a.cols, a.cells.map { it.multiply(s, ENGINE_CONTEXT) })

    /** `A / s` — element-wise; a zero scalar is the ordinary [ExpressionError.DivisionByZero]. */
    fun divideByScalar(op: String, a: Value.Matrix, s: BigDecimal): Value.Matrix {
        if (s.signum() == 0) throw EngineException(ExpressionError.DivisionByZero)
        return Value.Matrix(a.rows, a.cols, a.cells.map { it.divide(s, ENGINE_CONTEXT) })
    }

    fun identity(n: Int): Value.Matrix {
        val cells = ArrayList<BigDecimal>(n * n)
        for (r in 0 until n) for (c in 0 until n) cells += if (r == c) BigDecimal.ONE else BigDecimal.ZERO
        return Value.Matrix(n, n, cells)
    }

    /**
     * `A^n`, integer `n` only (D2): non-negative by repeated squaring on exact multiplies,
     * negative as `A^|n|` inverted *once* — the same order `DecimalMath.pow` settled for scalars in
     * Phase 1 (power first, one division at the end), because one convention must serve both
     * siblings. `A^0` is the identity, `A` must be square, and `|n| ≤ [MATRIX_POWER_MAX]`.
     */
    fun power(op: String, a: Value.Matrix, n: BigDecimal): Value.Matrix {
        requireSquare(op, a)
        val isInteger = n.signum() == 0 || n.stripTrailingZeros().scale() <= 0
        if (!isInteger || n.abs() > BigDecimal(MATRIX_POWER_MAX)) {
            throw EngineException(
                ExpressionError.Domain(op, "an integer exponent up to $MATRIX_POWER_MAX in magnitude"),
            )
        }
        var e = n.abs().toInt()
        var base = a
        var result = identity(a.rows)
        while (e > 0) {
            if (e and 1 == 1) result = multiply(op, result, base)
            e = e shr 1
            if (e > 0) base = multiply(op, base, base)
        }
        return if (n.signum() < 0) inverseOf(op, result) else result
    }

    /**
     * `A⁻¹` by Gauss–Jordan on `[A｜I]`, D3 pivots throughout. **A zero pivot column after the
     * search means no inverse exists and the refusal is [ExpressionError.DivisionByZero]** — the
     * matrix is a divisor that can be zero, and that is the sentence D4 chose for exactly this.
     *
     * **This is the one elimination (§8.1).** `rref`, `rank`, `solve` and `det` call [eliminate]
     * rather than writing their own; only `lu` runs the forward-only variant [factorize], because
     * a Jordan-reduced matrix is not the `U` of any `A`.
     */
    fun inverseOf(op: String, a: Value.Matrix): Value.Matrix {
        requireSquare(op, a)
        val n = a.rows
        val work = Array(n) { r -> Array(n * 2) { c -> if (c < n) a.cells[r * n + c] else if (c - n == r) BigDecimal.ONE else BigDecimal.ZERO } }
        eliminate(op, work, n, n, strict = true)
        // The left half is now the identity; the right half is the inverse.
        val cells = ArrayList<BigDecimal>(n * n)
        for (r in 0 until n) for (c in n until 2 * n) cells += work[r][c]
        return Value.Matrix(n, n, cells)
    }

    /** What one elimination run did: the pivots it normalised by, the swaps, and the rank. */
    internal class Reduction(
        val pivots: List<BigDecimal>,
        val swaps: Int,
        val rank: Int,
    )

    /**
     * In-place Gauss–Jordan elimination of the first [leading] columns of [work], D3 pivots.
     *
     * After it returns, every one of the leading columns that found a pivot is a pivot column: one
     * row holds a 1 in it and every other row holds a 0, and the pivot rows are in ascending
     * order.
     *
     * **[strict] decides what a pivot-less column means, and the two readings are both correct for
     * their callers:** in *strict* mode (the inverse, `solve`) a column with no non-zero entry
     * below the current row is singular input and reports [ExpressionError.DivisionByZero] — the
     * matrix is a divisor that can be zero (D4). In skip mode (`rref`, `rank`, `det`) the column
     * is simply *free*: no pivot row is consumed, the elimination moves to the next column, and
     * [Reduction.rank] comes back smaller than [leading].
     */
    internal fun eliminate(
        op: String,
        work: Array<Array<BigDecimal>>,
        leading: Int,
        rows: Int,
        strict: Boolean,
    ): Reduction {
        val pivots = mutableListOf<BigDecimal>()
        var swaps = 0
        var pivotRow = 0
        var col = 0
        while (col < leading && pivotRow < rows) {
            // D3: the pivot is the remaining row with the largest abs(entry); ties keep the lowest index.
            var best = pivotRow
            var bestAbs = work[pivotRow][col].abs()
            for (r in pivotRow + 1 until rows) {
                val candidate = work[r][col].abs()
                if (candidate > bestAbs) {
                    best = r
                    bestAbs = candidate
                }
            }
            if (bestAbs.signum() == 0) {
                if (strict) throw EngineException(ExpressionError.DivisionByZero)
                col++ // a free column: no pivot, no row consumed
                continue
            }
            if (best != pivotRow) {
                val tmp = work[best]
                work[best] = work[pivotRow]
                work[pivotRow] = tmp
                swaps++
            }
            val pivot = work[pivotRow][col]
            pivots += pivot
            for (c in col until work[pivotRow].size) {
                work[pivotRow][c] = work[pivotRow][c].divide(pivot, ENGINE_CONTEXT)
            }
            for (r in 0 until rows) {
                if (r == pivotRow) continue
                val factor = work[r][col]
                if (factor.signum() == 0) continue
                for (c in col until work[r].size) {
                    work[r][c] = work[r][c].subtract(factor.multiply(work[pivotRow][c], ENGINE_CONTEXT), ENGINE_CONTEXT)
                }
            }
            pivotRow++
            col++
        }
        return Reduction(pivots, swaps, pivotRow)
    }

    /** `Aᵀ` — `cols×rows`, `out[c][r] = A[r][c]`. */
    fun transpose(a: Value.Matrix): Value.Matrix {
        val out = ArrayList<BigDecimal>(a.rows * a.cols)
        for (c in 0 until a.cols) for (r in 0 until a.rows) out += a.cells[r * a.cols + c]
        return Value.Matrix(a.cols, a.rows, out)
    }

    /** The sum of the diagonal; square only. */
    fun trace(op: String, a: Value.Matrix): BigDecimal {
        requireSquare(op, a)
        var sum = BigDecimal.ZERO
        for (i in 0 until a.rows) sum = sum.add(a.cells[i * a.cols + i], ENGINE_CONTEXT)
        return sum
    }

    /**
     * The determinant, from the same Jordan elimination the inverse runs on: every row division
     * by a pivot divides the determinant by that pivot, every swap flips it, and the row
     * subtractions change nothing — so `det(A) = (−1)^swaps · ∏pivots`. **A rank-deficient run
     * answers `0`**, which is an answer and not an error (D4) — the singular *divisor* is the
     * refusal, the singular *determinant* is a number.
     */
    fun determinant(op: String, a: Value.Matrix): BigDecimal {
        requireSquare(op, a)
        val work = Array(a.rows) { r -> Array(a.cols) { c -> a.cells[r * a.cols + c] } }
        val reduction = eliminate(op, work, a.cols, a.rows, strict = false)
        if (reduction.rank < a.rows) return BigDecimal.ZERO
        var product = BigDecimal.ONE
        reduction.pivots.forEach { product = product.multiply(it, ENGINE_CONTEXT) }
        return if (reduction.swaps % 2 == 1) product.negate() else product
    }

    /**
     * Reduced row-echelon form, skip-mode [eliminate] on the matrix alone. **Idempotent by the
     * definition of RREF** — every pivot column of the result is already a unit column with
     * zeroes above and below, so a second pass finds the same pivots and does nothing — and the
     * property test pins it.
     */
    fun rref(a: Value.Matrix): Value.Matrix {
        val work = Array(a.rows) { r -> Array(a.cols) { c -> a.cells[r * a.cols + c] } }
        eliminate("rref", work, a.cols, a.rows, strict = false)
        return Value.Matrix(a.rows, a.cols, List(a.rows * a.cols) { i -> work[i / a.cols][i % a.cols] })
    }

    /** The rank: how many pivots the skip-mode elimination found. */
    fun rank(a: Value.Matrix): Int {
        val work = Array(a.rows) { r -> Array(a.cols) { c -> a.cells[r * a.cols + c] } }
        return eliminate("rank", work, a.cols, a.rows, strict = false).rank
    }

    /**
     * `A·x = b` by the same strict elimination on `[A｜b]` — the roadmap's "no separate solver"
     * is this function having no arithmetic of its own. `b` may be n×1 or 1×n (D7); the answer is
     * n×1. **Substitution-back is the property test**: `A·solve(A, b) = b`.
     */
    fun solve(op: String, a: Value.Matrix, b: Value.Matrix): Value.Matrix {
        requireSquare(op, a)
        val n = a.rows
        val asColumn = b.rows == n && b.cols == 1
        val asRow = b.rows == 1 && b.cols == n
        if (!asColumn && !asRow) mismatch(op, a, b)
        val column = if (asColumn) b.cells else transpose(b).cells
        val work = Array(n) { r -> Array(n + 1) { c -> if (c < n) a.cells[r * n + c] else column[r] } }
        eliminate(op, work, n, n, strict = true)
        return Value.Matrix(n, 1, List(n) { r -> work[r][n] })
    }

    /**
     * Forward-only LU with D3 pivoting, in place: `u` ends upper-triangular with the multipliers
     * left below its diagonal (the classic packed storage), `perm` records the row order, and
     * `complete` is false when a pivot column ran dry — which `lu` reports as
     * [ExpressionError.DivisionByZero] (spec §7.1). `PA = LU`.
     */
    internal class Factorization(
        val u: Array<Array<BigDecimal>>,
        val perm: IntArray,
        val swaps: Int,
        val complete: Boolean,
    )

    internal fun factorize(op: String, a: Value.Matrix): Factorization {
        requireSquare(op, a)
        val n = a.rows
        val u = Array(n) { r -> Array(n) { c -> a.cells[r * n + c] } }
        val perm = IntArray(n) { it }
        var swaps = 0
        for (col in 0 until n) {
            var best = col
            var bestAbs = u[col][col].abs()
            for (r in col + 1 until n) {
                if (u[r][col].abs() > bestAbs) {
                    best = r
                    bestAbs = u[r][col].abs()
                }
            }
            if (bestAbs.signum() == 0) {
                throw EngineException(ExpressionError.DivisionByZero)
            }
            if (best != col) {
                val tmp = u[best]
                u[best] = u[col]
                u[col] = tmp
                val tp = perm[best]
                perm[best] = perm[col]
                perm[col] = tp
                swaps++
            }
            for (r in col + 1 until n) {
                val factor = u[r][col].divide(u[col][col], ENGINE_CONTEXT)
                u[r][col] = factor
                for (c in col + 1 until n) {
                    u[r][c] = u[r][c].subtract(factor.multiply(u[col][c], ENGINE_CONTEXT), ENGINE_CONTEXT)
                }
            }
        }
        return Factorization(u, perm, swaps, complete = true)
    }

    /**
     * `lu(A)`'s answer: the packed factorisation as one n×2n matrix, `L` on the left (unit
     * diagonal, the stored multipliers below it) and `U` on the right. **The permutation is
     * implicit** — `PA = LU` for the row order the D3 pivoting chose — and the app's result note
     * is where "rows were swapped" gets said to a user; a `Value` cannot carry a footnote, and
     * inventing a third block for `P` would make the answer harder to read rather than easier.
     */
    fun lu(op: String, a: Value.Matrix): Value.Matrix {
        val fact = factorize(op, a)
        val n = a.rows
        val cells = ArrayList<BigDecimal>(n * 2 * n)
        for (r in 0 until n) {
            for (c in 0 until n) {
                cells += if (c < r) fact.u[r][c] else if (c == r) BigDecimal.ONE else BigDecimal.ZERO
            }
            for (c in 0 until n) cells += if (c < r) BigDecimal.ZERO else fact.u[r][c]
        }
        return Value.Matrix(n, 2 * n, cells)
    }

    /**
     * The eigenvalues, closed-form and capped (D11): the quadratic formula for 2×2, the
     * trigonometric/Cardano cubic for 3×3, `Domain` beyond — `BigDecimal` has no iteration story
     * this engine could honestly stand behind at 15 significant digits, and "small" in the
     * roadmap is defined here.
     *
     * **The answer is a 2×n matrix: the first row the real parts, the second the imaginary
     * parts** — `[[0, 0], [1, -1]]` is the pair `±i`. The spec's §7.1 sketch said the entries
     * "may be Complex values", and that sketch was wrong about the frozen data model: a
     * [Value.Matrix] holds [BigDecimal] cells and widening them for one function is a bigger
     * change than the answer needs. Two rows of parts is displayable, re-parsable (D10), and
     * reads the way the answers are written in a textbook appendix.
     *
     * **Order is part of the contract:** real parts descending, and within a conjugate pair the
     * positive imaginary part first. The roots are computed in `Double` and widened once, the
     * same 15-digit honesty the transcendental functions carry.
     */
    fun eigenvalues(op: String, a: Value.Matrix): Value.Matrix {
        requireSquare(op, a)
        return when (a.rows) {
            2 -> eigen2(a)
            3 -> eigen3(a)
            else -> throw EngineException(
                ExpressionError.Domain(op, "matrices larger than 3×3 - closed forms exist only for 2×2 and 3×3"),
            )
        }
    }

    /** λ = (tr ± √(tr² − 4·det)) / 2, the quadratic on the characteristic polynomial. */
    private fun eigen2(a: Value.Matrix): Value.Matrix {
        val t = trace("eig", a).toDouble()
        val d = determinant("eig", a).toDouble()
        val discriminant = t * t - 4.0 * d
        val half = t / 2.0
        return if (discriminant >= 0.0) {
            val root = Math.sqrt(discriminant) / 2.0
            Value.Matrix(
                2, 2,
                listOf((half + root).toDecimal(), (half - root).toDecimal(), BigDecimal.ZERO, BigDecimal.ZERO),
            )
        } else {
            val imaginary = Math.sqrt(-discriminant) / 2.0
            Value.Matrix(
                2, 2,
                listOf(half.toDecimal(), half.toDecimal(), imaginary.toDecimal(), (-imaginary).toDecimal()),
            )
        }
    }

    /**
     * The cubic in two doors. The characteristic polynomial is `λ³ − c₂λ² + c₁λ − c₀` with
     * `c₂ = tr`, `c₁ = ½(tr² − tr(A²))` (the sum of the principal 2×2 minors) and `c₀ = det`;
     * depressed by `λ = x + c₂/3` to `x³ + px + q = 0`. **Three real roots** (discriminant ≥ 0)
     * come out of the trigonometric form; **one real and a conjugate pair** (discriminant < 0)
     * out of Cardano, with the pair's parts from `x₂x₃ = −q/x₁` and `x₂ + x₃ = −x₁`.
     */
    private fun eigen3(a: Value.Matrix): Value.Matrix {
        val c2 = trace("eig", a).toDouble()
        val aa2 = MatrixMath.multiply("eig", a, a)
        val c1 = (c2 * c2 - trace("eig", aa2).toDouble()) / 2.0
        val c0 = determinant("eig", a).toDouble()

        val shift = c2 / 3.0
        val p = c1 - c2 * c2 / 3.0
        val q = -2.0 * c2 * c2 * c2 / 27.0 + c1 * c2 / 3.0 - c0

        val roots: List<Double> = if (p == 0.0 && q == 0.0) {
            listOf(0.0, 0.0, 0.0) // a triple root at the shift
        } else {
            val discriminant = -4.0 * p * p * p - 27.0 * q * q
            if (discriminant >= 0.0) {
                // Trigonometric: xk = 2√(−p/3)·cos(⅓·arccos(3q/(2p)·√(−3/p)) − 2πk/3).
                val m = 2.0 * Math.sqrt(-p / 3.0)
                val ratio = 3.0 * q / (p * m)
                val theta = Math.acos(ratio.coerceIn(-1.0, 1.0))
                listOf(
                    m * Math.cos(theta / 3.0),
                    m * Math.cos(theta / 3.0 - 2.0 * Math.PI / 3.0),
                    m * Math.cos(theta / 3.0 - 4.0 * Math.PI / 3.0),
                )
            } else {
                // Cardano's one real root, then the pair from the sum and product of all three.
                val inside = q * q / 4.0 + p * p * p / 27.0
                val root = Math.cbrt(-q / 2.0 + Math.sqrt(inside)) + Math.cbrt(-q / 2.0 - Math.sqrt(inside))
                val re = -root / 2.0
                val imaginary = Math.sqrt(Math.max(0.0, -q / root - root * root / 4.0))
                listOf(root, re, re, imaginary)
            }
        }

        // One root versus a pair plus a root: normalise to (re, im) pairs, undo the depression,
        // and sort by the contract. **The cells are laid out row-major** — the real row then the
        // imaginary row — which is not what a `flatMap` over pairs writes, and was.
        val parts: List<Pair<Double, Double>> = if (roots.size == 3) {
            roots.map { (it + shift) to 0.0 }
        } else {
            listOf(
                (roots[0] + shift) to 0.0,
                (roots[1] + shift) to roots[3],
                (roots[2] + shift) to -roots[3],
            )
        }
        val sorted = parts.sortedWith(
            compareByDescending<Pair<Double, Double>> { it.first }.thenByDescending { it.second },
        )
        return Value.Matrix(
            2, sorted.size,
            sorted.map { it.first.toDecimal() } + sorted.map { it.second.toDecimal() },
        )
    }
}
