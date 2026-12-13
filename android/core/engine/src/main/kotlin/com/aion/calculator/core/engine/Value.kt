package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * A value the engine can produce.
 *
 * Phase 1 defined only [Scalar]. Phase 3 adds [Complex] as a sibling — and `Matrix` after it — so
 * that `exp(i*pi)` and `[[1,2],[3,4]] * [[5,6],[7,8]]` evaluate through the same expression tree
 * without changing a signature, which is the promise this hierarchy has carried since Phase 1.
 *
 * ## Nothing demotes
 *
 * An operation whose mathematical result is real still returns [Complex] if a complex operand made
 * it so: `i*i` is `Complex(-1, 0)` and not `Scalar(-1)`, and only [NumberFormatter] decides how
 * that is drawn. The functions that answer *about* a complex value — `re`, `im`, `abs`, `arg` —
 * return `Scalar` by definition, because their answers are real numbers. **The one place a
 * zero-imaginary value takes the scalar path anyway is the transcendental gate:** `ln(i*i)` is the
 * logarithm of the real −1 and refuses exactly as `ln(-1)` refuses, because two spellings of one
 * value must not produce two answers. See [ComplexMath].
 */
sealed interface Value {
    data class Scalar(val value: BigDecimal) : Value

    /**
     * A complex number, both parts [BigDecimal] (contract C2).
     *
     * `re` and `im` are never null, and a real number is *not* stored as this type: promotion to
     * `Complex(s, 0)` happens per operation when a scalar meets a complex operand, and the result
     * keeps whatever type the operands gave it. `im == 0` is therefore a legal, meaningful state —
     * the value of `i*i` — and the display drops the zero part rather than the type.
     */
    data class Complex(val re: BigDecimal, val im: BigDecimal) : Value

    /**
     * A matrix: `rows × cols`, row-major, every cell a [BigDecimal] (C2 — a complex *matrix* is a
     * non-goal this phase).
     *
     * **A flat [cells] list and not a nest of lists, because a ragged matrix is then
     * unrepresentable.** The invariant `cells.size == rows * cols` is checked once, at the parser
     * (spec D6), and every operation indexes `row * cols + col` rather than re-checking shape —
     * the Phase 2 `Unit` lesson: make the bad value harder to construct than the good one is to
     * read. **There is deliberately no `init` require here:** a `require` throws
     * `IllegalArgumentException`, which is neither an [EngineException] nor an
     * `ArithmeticException`, so it would escape [Engine.evaluate] and break C1 — the class trusts
     * its single constructor path, which is the parser.
     *
     * A vector is a 1×n or n×1 matrix (D7) — no third sibling for it.
     */
    data class Matrix(val rows: Int, val cols: Int, val cells: List<BigDecimal>) : Value
}
