package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * A lexical unit produced by [Tokenizer].
 *
 * Every token carries its character offset because `ExpressionError.Syntax.position` is part of
 * the public contract and the UI draws a caret at that offset.
 *
 * `internal`, like the rest of the lexical layer: a token is not a result a caller can hold. The
 * public error contract carries the *position*; the token itself never crosses the module edge.
 */
internal sealed interface Token {
    val pos: Int

    data class Num(val value: BigDecimal, override val pos: Int) : Token
    data class Ident(val name: String, override val pos: Int) : Token
    data class Op(val symbol: String, override val pos: Int) : Token
    data class LParen(override val pos: Int) : Token
    data class RParen(override val pos: Int) : Token
    data class Comma(override val pos: Int) : Token

    /** `[` — a matrix literal's outer or row opening bracket (Phase 3, spec §6.1). */
    data class LBracket(override val pos: Int) : Token

    /** `]` — a matrix literal's closing bracket. */
    data class RBracket(override val pos: Int) : Token

    data class Pipe(override val pos: Int) : Token
    data class Bang(override val pos: Int) : Token
    data class End(override val pos: Int) : Token
}

/**
 * Canonical operator symbols. The tokenizer folds Unicode glyphs onto these forms, so a value
 * arriving here is always ASCII: `−` becomes [MINUS], `×` [TIMES], `÷` [DIVIDE], and the keypad's
 * `²` / `³` keys become [SQUARED] / [CUBED]. Nothing that dispatches on a symbol needs a second
 * Unicode-aware comparison.
 */
internal object Ops {
    const val PLUS = "+"
    const val MINUS = "-"
    const val TIMES = "*"
    const val DIVIDE = "/"
    const val CARET = "^"

    /**
     * **Postfix percent, not modulo** — the operand is divided by 100, so `50%` is `0.5`.
     *
     * This matches every phone calculator, where `%` follows a value already typed. Modulo is
     * exposed as the *function* `mod(a, b)` instead, so the two are never ambiguous: one is a
     * postfix symbol in this table, the other is a name in [Functions] and the function registry.
     */
    const val PERCENT = "%"

    const val BANG = "!"

    /** Keypad `x²`. Postfix, binds tighter than [CARET]: `2^3²` is `2^(3²)`. */
    const val SQUARED = "sq"

    /** Keypad `x³`. Postfix, binds tighter than [CARET]. */
    const val CUBED = "cu"

    /** The postfix symbols [Parser] accepts after a primary. [BANG] is a token type, not a symbol. */
    val POSTFIX = setOf(PERCENT, SQUARED, CUBED)
}
