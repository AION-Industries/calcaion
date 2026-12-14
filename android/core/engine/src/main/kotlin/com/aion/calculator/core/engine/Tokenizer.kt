package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * Hand-written lexer. No regular expressions: this runs on every keystroke while the user is
 * typing, and hand-rolled scanning is both faster and easier to reason about for error positions.
 *
 * This class is the **only** place in the module allowed to turn text into a number. It rejects
 * every character that is not `[0-9_]`, `.`, an optional exponent, or a letter — in particular it
 * rejects `,` as a decimal separator. That is what makes the result independent of the host
 * locale, and it means a future locale setting is one branch in [scanNumber].
 *
 * "Digit" here is always the literal ASCII range `'0'..'9'`, never [Char.isDigit], which is
 * `Character.isDigit` and is true for every Unicode `Nd` code point — Arabic-Indic `٣` (U+0663)
 * would otherwise be scanned into a number literal and blow up inside [BigDecimal]. The keypad's
 * `²` and `³` are not `Nd` and so are unaffected, but the same rule is what keeps every non-ASCII
 * code point out of a number rather than half of them.
 *
 * `internal` is the error boundary, not a detail. The whole lexical layer is `internal`, so nothing
 * outside `:core:engine` can construct a [Tokenizer] and therefore cannot receive a raw
 * [EngineException] from it. A caller goes through the module's public entry point instead. The
 * `*Safely` wrappers exist only because a `kotlin.Result` can carry nothing but a [Throwable] —
 * they catch [EngineException] so that [errorOrNull] can hand back an [ExpressionError].
 */
internal class Tokenizer(private val source: String) {

    private var pos = 0

    companion object {

        /**
         * Tokenizes [source] and returns a failed [Result] rather than throwing.
         *
         * A `kotlin.Result` carries its failure as a [Throwable], and the only [Throwable] this
         * module raises is the `internal` [EngineException] — so the failure has to be caught and
         * wrapped rather than discarded. This is the module-internal route from text to tokens, and
         * it is useless without [errorOrNull], which unwraps the failed [Result] back into the
         * public [ExpressionError]. The two are one mechanism: keep them together.
         */
        internal fun tokenizeSafely(source: String): Result<List<Token>> =
            try {
                Result.success(Tokenizer(source).tokenize())
            } catch (e: EngineException) {
                Result.failure(e)
            }
    }

    /**
     * Resets the cursor first so a second call is identical to the first. The live preview reuses
     * one instance across keystrokes, and without the reset it would read from the end of a spent
     * source and return nothing but the terminator.
     */
    internal fun tokenize(): List<Token> {
        pos = 0
        val tokens = ArrayList<Token>()
        while (true) {
            skipWhitespace()
            if (pos >= source.length) break
            tokens += readToken()
        }
        tokens += Token.End(source.length)
        return tokens
    }

    private fun readToken(): Token {
        val start = pos
        val c = source[pos]
        return when {
            (c in '0'..'9') || c == '.' -> Token.Num(scanNumber(), start)
            // **The root glyph is an identifier of one character, spelled `sqrt` for the parser.**
            // `√` (U+221A) is a math symbol rather than a letter, so `isIdentStart` refuses it and
            // `scanIdent` would never start here; the keypad inserts the glyph the user pressed, so
            // the lexer reads that one glyph as the one function name it stands for. A single
            // character rather than a scan: nothing can follow `√` inside a name, because the glyph
            // *is* the name, and the `(` of its call is the next token either way.
            c == '√' -> { pos++; Token.Ident("sqrt", start) }
            isIdentStart(c) -> Token.Ident(scanIdent(), start)
            c == '(' -> { pos++; Token.LParen(start) }
            c == ')' -> { pos++; Token.RParen(start) }
            c == '[' -> { pos++; Token.LBracket(start) }
            c == ']' -> { pos++; Token.RBracket(start) }
            c == ',' -> { pos++; Token.Comma(start) }
            c == '|' -> { pos++; Token.Pipe(start) }
            c == '!' -> { pos++; Token.Bang(start) }
            c == '+' -> { pos++; Token.Op(Ops.PLUS, start) }
            c == '-' || c == '−' -> { pos++; Token.Op(Ops.MINUS, start) }
            c == '*' || c == '×' -> { pos++; Token.Op(Ops.TIMES, start) }
            c == '/' || c == '÷' -> { pos++; Token.Op(Ops.DIVIDE, start) }
            c == '^' -> { pos++; Token.Op(Ops.CARET, start) }
            c == '%' -> { pos++; Token.Op(Ops.PERCENT, start) }
            c == '²' -> { pos++; Token.Op(Ops.SQUARED, start) }
            c == '³' -> { pos++; Token.Op(Ops.CUBED, start) }
            else -> throw syntax(start, "a digit, name, or operator")
        }
    }

    /**
     * Scans `[0-9_]* ('.' [0-9_]*)? ([eE][+-]?[0-9]+)?` and hands the result to [BigDecimal].
     * Underscores are dropped rather than passed through, so `1_000` and `1000` are the same
     * literal. A bare `.` is a syntax error; a leading or trailing dot is normalised.
     */
    private fun scanNumber(): BigDecimal {
        val start = pos
        val text = StringBuilder()

        appendDigits(text)
        if (pos < source.length && source[pos] == '.') {
            text.append('.')
            pos++
            appendDigits(text)
        }
        appendExponent(text)

        var literal = text.toString()
        if (literal.isEmpty() || literal == ".") throw syntax(start, "a number")
        if (literal.startsWith(".")) literal = "0$literal"
        if (literal.endsWith(".")) literal = "${literal}0"

        return try {
            BigDecimal(literal)
        } catch (_: NumberFormatException) {
            throw syntax(start, "a number")
        }
    }

    private fun appendDigits(into: StringBuilder) {
        while (pos < source.length && (source[pos] in '0'..'9' || source[pos] == '_')) {
            if (source[pos] != '_') into.append(source[pos])
            pos++
        }
    }

    /**
     * Only consumes the exponent when it is actually followed by digits, so `2e` lexes as the
     * number `2` followed by the identifier `e` rather than failing.
     */
    private fun appendExponent(into: StringBuilder) {
        if (pos >= source.length) return
        if (source[pos] != 'e' && source[pos] != 'E') return

        val mark = pos
        val exponent = StringBuilder("e")
        pos++

        if (pos < source.length && (source[pos] == '+' || source[pos] == '-')) {
            exponent.append(source[pos])
            pos++
        }
        if (pos >= source.length || source[pos] !in '0'..'9') {
            pos = mark
            return
        }

        while (pos < source.length && (source[pos] in '0'..'9' || source[pos] == '_')) {
            if (source[pos] != '_') exponent.append(source[pos])
            pos++
        }
        into.append(exponent)
    }

    private fun scanIdent(): String {
        val text = StringBuilder()
        text.append(source[pos])
        pos++
        while (pos < source.length && (isIdentStart(source[pos]) || source[pos] in '0'..'9')) {
            text.append(source[pos])
            pos++
        }
        return text.toString()
    }

    private fun isIdentStart(c: Char): Boolean = c.isLetter() || c == '_'

    private fun skipWhitespace() {
        while (pos < source.length && source[pos].isWhitespace()) pos++
    }

    private fun syntax(at: Int, expected: String): EngineException =
        EngineException(ExpressionError.Syntax(at, expected))
}
