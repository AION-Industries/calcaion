package com.aion.calculator.core.engine

import java.math.BigDecimal
import kotlin.reflect.KClass

/**
 * Precedence-climbing parser.
 *
 * ```
 * expr    := term (('+' | '-') term)*
 * term    := unary (('*' | '/') unary)*
 * unary   := ('-' | '+') unary | power
 * power   := postfix ('^' unary)?          right-associative
 * postfix := primary ('!' | '%' | '²' | '³')*
 * primary := NUMBER | NAME | NAME '(' args ')' | '(' expr ')' | '|' expr '|'
 *          | MATRIX                          Phase 3, spec §6.1
 * MATRIX  := '[[' row (',' row)* ']]'
 * row     := '[' CELL (',' CELL)* ']'
 * CELL    := [ '-'] NUMBER                   a cell is data, not an expression
 * ```
 *
 * `^` is handled inside [parsePower] rather than the binary table because it is right-associative,
 * and unary minus sits below `power` in the precedence order so that `-2^2` parses as `-(2^2)`.
 *
 * `internal` is the error boundary, not a detail. The whole lexical layer is `internal`, so nothing
 * outside `:core:engine` can construct a [Parser] and therefore cannot reach the throwing [init]
 * guard or receive a raw [EngineException]. A caller goes through the module's public entry point
 * instead. The `*Safely` wrappers exist only because a `kotlin.Result` can carry nothing but a
 * [Throwable] — they catch [EngineException] so that [errorOrNull] can hand back an [ExpressionError].
 */
internal class Parser(private val tokens: List<Token>) {

    private var index = 0

    companion object {

        /**
         * Runs the whole lexical layer over [source] and returns a failed [Result] rather than
         * throwing.
         *
         * A `kotlin.Result` carries its failure as a [Throwable], and the only [Throwable] this
         * module raises is the `internal` [EngineException] — so the failure has to be caught and
         * wrapped rather than discarded. This is the module-internal route from text to a tree, and
         * it is useless without [errorOrNull], which unwraps the failed [Result] back into the
         * public [ExpressionError]. The two are one mechanism: keep them together.
         */
        internal fun parseSafely(source: String): Result<Expr> =
            try {
                Result.success(Parser(Tokenizer(source).tokenize()).parse())
            } catch (e: EngineException) {
                Result.failure(e)
            }
    }

    /**
     * [Tokenizer] always appends a [Token.End], but the constructor is still reachable from
     * anywhere inside `:core:engine`, so a hand-built token list is possible. Without this guard a
     * list ending in [Token.Bang] makes [parsePostfix] spin forever, and an empty list indexes
     * `-1`. Either would let a raw runtime exception escape instead of an [ExpressionError].
     */
    init {
        if (tokens.isEmpty() || tokens.last() !is Token.End) {
            throw EngineException(ExpressionError.Syntax(0, "end of expression"))
        }
    }

    /**
     * Resets the cursor first so a second call is identical to the first. The live preview reuses
     * one instance across keystrokes, and without the reset the second parse would read from an
     * exhausted index and report a syntax error for an expression that parsed cleanly a moment ago.
     */
    internal fun parse(): Expr {
        index = 0
        val expr = parseExpr()
        if (peek() !is Token.End) throw syntax(peek().pos, "end of expression")
        return expr
    }

    /**
     * The top of the grammar. `private` on purpose: it neither resets the cursor nor checks for
     * [Token.End], so it is a partial parse on its own and calling it twice from outside would
     * silently return two different trees. [parse] is the only entry point.
     */
    private fun parseExpr(): Expr = parseBinary(0)

    private fun parseBinary(minPrecedence: Int): Expr {
        var left = parseUnary()
        while (true) {
            val op = (peek() as? Token.Op)?.symbol ?: return left
            val precedence = binaryPrecedence(op) ?: return left
            if (precedence < minPrecedence) return left
            index++
            left = Expr.Binary(op, left, parseBinary(precedence + 1))
        }
    }

    private fun parseUnary(): Expr {
        val token = peek()
        if (token is Token.Op && (token.symbol == Ops.PLUS || token.symbol == Ops.MINUS)) {
            index++
            return Expr.Unary(token.symbol, parseUnary())
        }
        return parsePower()
    }

    private fun parsePower(): Expr {
        val base = parsePostfix()
        val token = peek()
        if (token is Token.Op && token.symbol == Ops.CARET) {
            index++
            return Expr.Binary(Ops.CARET, base, parseUnary())
        }
        return base
    }

    /**
     * `%` here is **percent** — the operand is divided by 100 — and never modulo; modulo is the
     * function `mod(a, b)`, so the two can never be confused. See [Ops.PERCENT].
     *
     * The postfix symbols all bind tighter than [Ops.CARET], so `2^3²` is `2^(3²)` and not
     * `(2^3)²`.
     */
    private fun parsePostfix(): Expr {
        var operand = parsePrimary()
        while (true) {
            when (val token = peek()) {
                is Token.Bang -> { index++; operand = Expr.Postfix(Ops.BANG, operand) }
                is Token.Op -> if (token.symbol in Ops.POSTFIX) {
                    index++
                    operand = Expr.Postfix(token.symbol, operand)
                } else return operand
                else -> return operand
            }
        }
    }

    private fun parsePrimary(): Expr = when (val token = peek()) {
        is Token.Num -> { index++; Expr.Literal(token.value) }
        is Token.Ident -> {
            index++
            if (peek() is Token.LParen) parseCall(token.name) else Expr.Var(token.name)
        }
        is Token.LParen -> {
            index++
            val inner = parseExpr()
            expect(Token.RParen::class, "')'")
            inner
        }
        is Token.Pipe -> {
            index++
            val inner = parseExpr()
            expect(Token.Pipe::class, "'|'")
            Expr.Call(Functions.ABS, listOf(inner))
        }
        // A matrix literal opens with two brackets. `f[1]` and `(1,2)` therefore fail *here*, in
        // the parser, as they always have: the brackets lex, and nothing but this production
        // accepts them, so no existing expression changes meaning (§6.1).
        is Token.LBracket -> parseMatrixLiteral()
        else -> throw syntax(token.pos, "a value")
    }

    /**
     * `[[$row, $row]]` — Phase 3's one grammar addition (spec §6.1, D6).
     *
     * **Every shape refusal here is a [ExpressionError.Syntax] because the input is malformed
     * *text*** — a ragged row, an empty row, an empty matrix, a cell that is not a number. The
     * size cap is the one exception: 12×12 is a *cost* limit (§8.4), not a grammar rule, and a
     * 13×13 literal is well-formed text the engine declines, so it reports `Domain`.
     *
     * **Rows are checked against the first row as they close**, and the error position is the
     * offending row's opening bracket — the character where a reader looking for the mistake
     * starts.
     */
    private fun parseMatrixLiteral(): Expr {
        index++ // outer '['
        expect(Token.LBracket::class, "'[' for a matrix row")
        val rows = mutableListOf<List<BigDecimal>>()
        val rowStarts = mutableListOf<Int>()
        rowStarts += tokens[index - 1].pos // this row's opening bracket, just consumed
        while (true) {
            rows += parseMatrixRow()
            when (peek()) {
                is Token.Comma -> {
                    index++
                    expect(Token.LBracket::class, "'[' for a matrix row")
                    rowStarts += tokens[index - 1].pos
                }
                is Token.RBracket -> { index++; break }
                else -> throw syntax(peek().pos, "']' to close the matrix")
            }
        }
        val cols = rows[0].size
        rows.forEachIndexed { i, row ->
            if (row.size != cols) {
                throw syntax(rowStarts[i], "a row of $cols number(s), like the first row")
            }
        }
        if (rows.size > MATRIX_LITERAL_MAX || cols > MATRIX_LITERAL_MAX) {
            throw EngineException(
                ExpressionError.Domain("matrix", "a literal larger than $MATRIX_LITERAL_MAX×$MATRIX_LITERAL_MAX"),
            )
        }
        return Expr.MatrixLiteral(rows)
    }

    /** One `[a, b, -c]`; the opening bracket is already consumed. */
    private fun parseMatrixRow(): List<BigDecimal> {
        val cells = mutableListOf<BigDecimal>()
        cells += parseMatrixCell()
        while (peek() is Token.Comma) {
            index++
            cells += parseMatrixCell()
        }
        expect(Token.RBracket::class, "']' to close the row")
        return cells
    }

    /** `[−] NUMBER` — unary minus only; a cell is data, not an expression (§1 non-goal). */
    private fun parseMatrixCell(): BigDecimal {
        var negative = false
        if (peek() is Token.Op && (peek() as Token.Op).symbol == Ops.MINUS) {
            negative = true
            index++
        }
        val token = peek()
        if (token !is Token.Num) throw syntax(token.pos, "a number in a matrix cell")
        index++
        return if (negative) token.value.negate() else token.value
    }

    private fun parseCall(name: String): Expr {
        index++ // consume '('
        val args = mutableListOf<Expr>()
        if (peek() !is Token.RParen) {
            args += parseExpr()
            while (peek() is Token.Comma) {
                index++
                args += parseExpr()
            }
        }
        expect(Token.RParen::class, "')'")
        return Expr.Call(name.lowercase(), args)
    }

    /**
     * Compares token *type* rather than value, so the reported position is always the position of
     * the token that is actually there — not the position of the token we wished for.
     */
    private fun expect(kind: KClass<out Token>, expected: String) {
        val token = peek()
        if (token::class != kind) throw syntax(token.pos, expected)
        index++
    }

    private fun peek(): Token = tokens[index.coerceAtMost(tokens.lastIndex)]

    private fun binaryPrecedence(op: String): Int? = when (op) {
        Ops.PLUS, Ops.MINUS -> 1
        Ops.TIMES, Ops.DIVIDE -> 2
        else -> null
    }

    private fun syntax(at: Int, expected: String): EngineException =
        EngineException(ExpressionError.Syntax(at, expected))
}
