package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * Abstract syntax tree produced by [Parser] and consumed by the evaluator.
 *
 * `internal`, like the rest of the lexical layer: a tree is an intermediate inside the module, not
 * a value a caller can hold. The public result of evaluating one is [Value].
 */
internal sealed interface Expr {
    data class Literal(val value: BigDecimal) : Expr
    data class Var(val name: String) : Expr
    data class Unary(val op: String, val operand: Expr) : Expr
    data class Binary(val op: String, val left: Expr, val right: Expr) : Expr
    data class Postfix(val op: String, val operand: Expr) : Expr
    data class Call(val name: String, val args: List<Expr>) : Expr

    /**
     * A matrix literal's rows, already numbers (Phase 3, spec §6.1). **The seventh node, and the
     * one addition Phase 1's "the AST is frozen at six cases" always deferred to this phase.**
     *
     * The cells are evaluated numbers rather than sub-[Expr]s because that is the grammar: a cell
     * is `[−] number`, and composition is the *editor's* job (the literal is data; §1 non-goal).
     * `walk` therefore constructs a [Value.Matrix] from this node without recursing, and the
     * ragged/empty/oversized refusals happened already, at the parser, where D6 puts them.
     */
    data class MatrixLiteral(val rows: List<List<BigDecimal>>) : Expr
}

/**
 * Names that are **functions, not operator symbols**.
 *
 * These live apart from [Ops] on purpose. The evaluator dispatches twice — a `when (op)` over
 * [Ops] for operators, and a registry lookup for functions — and keeping the function names in a
 * separate table is what stops `abs` from being routed through the operator path, where it would
 * bypass the arity check that `abs(x, y)` is supposed to fail.
 */
internal object Functions {
    /** Absolute value. The `|x|` pipe form is sugar for this call. */
    const val ABS = "abs"
}
