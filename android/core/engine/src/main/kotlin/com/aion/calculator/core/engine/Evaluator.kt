package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * Walks the abstract syntax tree produced by the parser and produces a value.
 *
 * This class never throws to a caller: [evaluate] converts every internal failure into an
 * [ExpressionError] exactly once, at the top, so a hundred throw sites need no error plumbing.
 *
 * ## Phase 3, spec D8: the walk is typed end to end
 *
 * In Phase 1 every operator node wrapped its result in `Value.Scalar` through a `number(expr)`
 * helper whose KDoc said "the only value is `Value.Scalar`" — the honest Phase 1 assumption, and
 * the one line Phase 3 had to delete. **[walk] now returns whatever the operands are**, and the
 * typed dispatch lives in [applyBinary] and friends as a `when` over the sealed hierarchy, so a
 * later sibling (`Matrix`) turns every non-exhaustive `when` red at compile time instead of
 * answering `NotFinite` for a matrix. The scalar gate survives as [Value.scalarOrDomain] — a
 * *Domain* refusal carrying the operator's or function's name, which is what "this operand has the
 * wrong shape" always was — and it is applied to evaluated values, not to sub-expressions, because
 * nothing between here and the leaves needs a bare number anymore.
 */
internal class Evaluator(
    private val functions: Map<String, FunctionEntry>,
    private val constants: Map<String, BigDecimal>,
    private val valueConstants: Map<String, Value>,
    private val context: EvalContext,
) {

    /**
     * The one place an internal failure becomes a public [ExpressionError].
     *
     * [EngineException] is the module's own carrier, and converting it here — once, at the top —
     * is what lets the walk and every function body below throw freely instead of threading a
     * `Result` through their own logic.
     *
     * [ArithmeticException] is caught beside it for the failures the *parser* cannot produce.
     * `BigDecimal` refuses a result whose scale leaves the `Int` range with a raw
     * `ArithmeticException` ("Overflow" or "Underflow"), and an expression such as `1e2147483647^2`
     * reaches one by raising a literal that is already at the edge of that range to a power. The
     * arithmetic is well defined and the answer is enormous; it simply has no encoding in the
     * engine's numeric type, which is exactly the situation [toDecimal] reports as
     * [ExpressionError.NotFinite] for NaN and the infinities. So it is reported the same way
     * rather than escaping as a crash through a contract that promises it never will.
     *
     * Nothing wider is caught. A `StackOverflowError` or an `OutOfMemoryError` is a defect, not a
     * domain failure, and converting it into a tidy [ExpressionError] would hide the one thing the
     * caller most needs to see.
     */
    fun evaluate(expr: Expr): Result<Value> =
        try {
            Result.success(walk(expr))
        } catch (e: EngineException) {
            Result.failure(e)
        } catch (e: ArithmeticException) {
            Result.failure(EngineException(ExpressionError.NotFinite))
        }

    private fun walk(expr: Expr): Value = when (expr) {
        is Expr.Literal -> Value.Scalar(expr.value)
        is Expr.Var -> resolveVariable(expr.name)
        is Expr.Unary -> applyUnary(expr.op, walk(expr.operand))
        is Expr.Binary -> applyBinary(expr.op, walk(expr.left), walk(expr.right))
        is Expr.Postfix -> applyPostfix(expr.op, walk(expr.operand))
        is Expr.Call -> applyCall(expr.name, expr.args)
        is Expr.MatrixLiteral -> Value.Matrix(
            rows = expr.rows.size,
            cols = expr.rows[0].size,
            cells = expr.rows.flatten(),
        )
    }

    /**
     * Bindings first, then the real constants, then the [Value]-valued ones — `i` — so a caller
     * cannot shadow a constant by accident but the tables keep their Phase 1 lookup order.
     */
    private fun resolveVariable(name: String): Value {
        context.lookup(name)?.let { return Value.Scalar(it) }
        constants[name]?.let { return Value.Scalar(it) }
        valueConstants[name]?.let { return it }
        throw EngineException(ExpressionError.UnknownIdentifier(name))
    }

    private fun applyUnary(op: String, operand: Value): Value = when (op) {
        Ops.PLUS -> operand
        // Negation is defined on both siblings: every cell of a matrix and both parts of a
        // complex value, so `-i` is `Complex(0, -1)` and `-[[]]`-of-numbers negates its cells.
        Ops.MINUS -> when (operand) {
            is Value.Scalar -> Value.Scalar(operand.value.negate())
            is Value.Complex -> Value.Complex(operand.re.negate(), operand.im.negate())
            is Value.Matrix -> MatrixMath.negate(operand)
        }
        else -> error("Evaluator.applyUnary has no arm for '$op'; add it alongside the operator in Ops")
    }

    /**
     * The typed dispatch table (spec §6.3), as a `when` over the sealed hierarchy so that adding a
     * sibling is a compile error here and not a silent `else`.
     *
     * Scalar ⊕ scalar is the Phase 1 body, byte for byte, behind one indirection. Scalar meets
     * complex: the scalar promotes for that operation (spec §7.3) — and nothing demotes back, per
     * [Value]'s contract. `^` refuses a complex operand on either side (§15). **A matrix scales by
     * a scalar from either side, adds and subtracts only shape-for-shape, multiplies on the inner
     * dimensions, and divides as `A · inv(B)` — one inversion path for D4 to live in. A scalar
     * never broadcasts over a matrix (`1 + [[1]]` is a Domain), and a complex never meets a
     * matrix at all.**
     */
    private fun applyBinary(op: String, left: Value, right: Value): Value = when (left) {
        is Value.Scalar -> when (right) {
            is Value.Scalar -> Value.Scalar(scalarBinary(op, left.value, right.value))
            is Value.Complex -> complexBinaryOrScalar(op, left.value.toComplex(), right)
            is Value.Matrix -> when (op) {
                Ops.TIMES -> MatrixMath.scale(right, left.value)
                else -> MatrixMath.mismatch(op, left, right)
            }
        }
        is Value.Complex -> when (right) {
            is Value.Scalar -> complexBinaryOrScalar(op, left, right.value.toComplex())
            is Value.Complex -> complexBinaryOrScalar(op, left, right)
            is Value.Matrix -> MatrixMath.mismatch(op, left, right)
        }
        is Value.Matrix -> when (right) {
            is Value.Scalar -> when (op) {
                Ops.TIMES -> MatrixMath.scale(left, right.value)
                Ops.DIVIDE -> MatrixMath.divideByScalar(op, left, right.value)
                Ops.CARET -> MatrixMath.power(op, left, right.value)
                else -> MatrixMath.mismatch(op, left, right)
            }
            is Value.Matrix -> when (op) {
                Ops.PLUS -> MatrixMath.add(op, left, right)
                Ops.MINUS -> MatrixMath.subtract(op, left, right)
                Ops.TIMES -> MatrixMath.multiply(op, left, right)
                Ops.DIVIDE -> MatrixMath.multiply(op, left, MatrixMath.inverseOf(op, right))
                Ops.CARET -> throw EngineException(
                    ExpressionError.Domain(Ops.CARET, "a matrix exponent — the exponent is an integer scalar"),
                )
                else -> error("Evaluator.applyBinary has no arm for '$op'; add it alongside the operator in Ops")
            }
            is Value.Complex -> MatrixMath.mismatch(op, left, right)
        }
    }

    /** The Phase 1 arithmetic, unchanged in meaning and moved rather than rewritten. */
    private fun scalarBinary(op: String, left: BigDecimal, right: BigDecimal): BigDecimal = when (op) {
        Ops.PLUS -> left.add(right, ENGINE_CONTEXT)
        Ops.MINUS -> left.subtract(right, ENGINE_CONTEXT)
        Ops.TIMES -> left.multiply(right, ENGINE_CONTEXT)
        Ops.DIVIDE -> {
            if (right.signum() == 0) throw EngineException(ExpressionError.DivisionByZero)
            left.divide(right, ENGINE_CONTEXT)
        }
        Ops.CARET -> DecimalMath.pow(left, right)
        else -> error("Evaluator.applyBinary has no arm for '$op'; add it alongside the operator in Ops")
    }

    /**
     * The complex half of the dispatch table. The arithmetic itself lives in [ComplexMath] — this
     * method decides *which* operation applies and hands the operands over whole, so there is one
     * definition of complex multiplication in the module even though division scales by a
     * conjugate first (which is a multiplication).
     */
    private fun complexBinaryOrScalar(op: String, left: Value.Complex, right: Value.Complex): Value = when (op) {
        Ops.PLUS -> ComplexMath.add(left, right)
        Ops.MINUS -> ComplexMath.subtract(left, right)
        Ops.TIMES -> ComplexMath.multiply(left, right)
        Ops.DIVIDE -> ComplexMath.divide(left, right)
        Ops.CARET -> throw EngineException(
            ExpressionError.Domain(
                Ops.CARET,
                if (left.im.signum() != 0) "a complex base" else "a complex exponent",
            ),
        )
        else -> error("Evaluator.applyBinary has no arm for '$op'; add it alongside the operator in Ops")
    }

    /**
     * Postfix operators are scalar mathematics (spec D14): `%` is divide-by-100 and `!` is the
     * factorial, and neither is defined on a sibling. **`x²`/`x³` are sugar for `^2`/`^3`**, so on
     * a *square* matrix they are matrix powers (`A·A`, `A·A·A`), on a complex value they follow
     * caret into the same refusal — `i*i` is −1 while `i²` is a domain error, which is one rule
     * (complex powers deferred as a set, §15), not an inconsistency — and on a non-square matrix
     * the power's own square-only refusal fires.
     */
    private fun applyPostfix(op: String, operand: Value): Value = when (op) {
        Ops.BANG -> Value.Scalar(
            DecimalMath.factorial(FunctionRegistry.toWhole("factorial", operand.scalarOrDomain(op))),
        )
        Ops.PERCENT -> Value.Scalar(operand.scalarOrDomain(op).divide(HUNDRED, ENGINE_CONTEXT))
        Ops.SQUARED -> when (operand) {
            is Value.Scalar -> Value.Scalar(operand.value.multiply(operand.value, ENGINE_CONTEXT))
            is Value.Matrix -> MatrixMath.multiply(op, operand, operand)
            is Value.Complex -> throw EngineException(ExpressionError.Domain(op, "a complex value"))
        }
        Ops.CUBED -> when (operand) {
            is Value.Scalar -> Value.Scalar(
                operand.value.multiply(operand.value, ENGINE_CONTEXT).multiply(operand.value, ENGINE_CONTEXT),
            )
            is Value.Matrix -> MatrixMath.multiply(op, MatrixMath.multiply(op, operand, operand), operand)
            is Value.Complex -> throw EngineException(ExpressionError.Domain(op, "a complex value"))
        }
        else -> error("Evaluator.applyPostfix has no arm for '$op'; add it alongside the operator in Ops")
    }

    private fun applyCall(name: String, args: List<Expr>): Value {
        val entry = functions[name] ?: throw EngineException(ExpressionError.UnknownIdentifier(name))
        val evaluated = args.map { walk(it) }
        checkArity(entry, name, evaluated.size)
        return entry.body(evaluated)
    }

    private companion object {
        val HUNDRED: BigDecimal = BigDecimal("100")
    }
}
