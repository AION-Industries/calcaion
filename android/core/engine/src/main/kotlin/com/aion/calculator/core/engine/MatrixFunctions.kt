package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * The matrix function family's registrations — Phase 3, batch 3 (spec §7.1).
 *
 * **Split out of [DefaultFunctions] by subject, exactly as [Logarithms] was, and for the same
 * reason:** the matrix family is one unit — ten answers to one elimination — and keeping it in a
 * file of its own is what stops a future registration from being dropped into the middle of the
 * scalar table where the adapter sweep would never notice it is not scalar.
 *
 * **Eight of the ten open with [MatrixMath.matrixOrDomain], the matrix family's gate**, which is
 * D9's adapter read right-to-left: the scalar adapter refuses non-scalars on behalf of scalar
 * registrations, and this gate refuses non-matrices on behalf of matrix registrations, by name,
 * with the shape in the reason. The two exceptions are the *constructors* — `identity` and
 * `zeros` take scalar dimensions, and their gate is [Value.scalarOrDomain] plus the same whole-
 * number narrowing `factorial` uses.
 */
internal object MatrixFunctions {

    /** The dimension arguments of `identity` and `zeros`: a whole number 1..[MATRIX_LITERAL_MAX]. */
    private fun dimension(name: String, argument: Value): Int {
        val n = argument.scalarOrDomain(name)
        val whole = FunctionRegistry.toWhole(name, n)
        if (whole < 1 || whole > MATRIX_LITERAL_MAX) {
            throw EngineException(
                ExpressionError.Domain(name, "a whole number from 1 to $MATRIX_LITERAL_MAX"),
            )
        }
        return whole
    }

    fun install(
        oneValue: (String, String, (Value) -> Value) -> kotlin.Unit,
        twoValue: (String, String, (Value, Value) -> Value) -> kotlin.Unit,
    ) {
        oneValue("transpose", "the transpose, rows for columns") { argument ->
            MatrixMath.transpose(argument.matrixOrDomain("transpose"))
        }
        oneValue("det", "the determinant; zero for a singular matrix, which is an answer") { argument ->
            Value.Scalar(MatrixMath.determinant("det", argument.matrixOrDomain("det")))
        }
        oneValue("inv", "the inverse; a singular matrix is refused as division by zero") { argument ->
            MatrixMath.inverseOf("inv", argument.matrixOrDomain("inv"))
        }
        oneValue("trace", "the sum of the diagonal") { argument ->
            Value.Scalar(MatrixMath.trace("trace", argument.matrixOrDomain("trace")))
        }
        oneValue("rank", "the number of pivots in the reduction") { argument ->
            Value.Scalar(BigDecimal(MatrixMath.rank(argument.matrixOrDomain("rank"))))
        }
        oneValue("rref", "the reduced row-echelon form") { argument ->
            MatrixMath.rref(argument.matrixOrDomain("rref"))
        }
        oneValue("lu", "the LU factorisation as one block, L on the left and U on the right") { argument ->
            MatrixMath.lu("lu", argument.matrixOrDomain("lu"))
        }
        oneValue(
            "eig",
            "the eigenvalues of a 2×2 or 3×3 matrix, as two rows: real parts, then imaginary parts",
        ) { argument ->
            MatrixMath.eigenvalues("eig", argument.matrixOrDomain("eig"))
        }
        oneValue("identity", "the n×n identity matrix") { argument ->
            MatrixMath.identity(dimension("identity", argument))
        }
        twoValue("solve", "the x in A·x = b, where b is a column or a row") { a, b ->
            MatrixMath.solve("solve", a.matrixOrDomain("solve"), b.matrixOrDomain("solve"))
        }
        twoValue("zeros", "an r×c matrix of zeroes") { r, c ->
            val rows = dimension("zeros", r)
            val cols = dimension("zeros", c)
            Value.Matrix(rows, cols, List(rows * cols) { BigDecimal.ZERO })
        }
    }
}
