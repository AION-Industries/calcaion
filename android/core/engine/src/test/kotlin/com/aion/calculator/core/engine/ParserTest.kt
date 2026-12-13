package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserTest {

    private fun parse(source: String): Expr = Parser(Tokenizer(source).tokenize()).parse()

    @Test
    fun `addition is left associative`() {
        assertEquals(
            Expr.Binary("+", Expr.Binary("+", Expr.Literal(BigDecimal.ONE), Expr.Literal(BigDecimal.TWO)), Expr.Literal(BigDecimal("3"))),
            parse("1+2+3"),
        )
    }

    @Test
    fun `multiplication binds tighter than addition`() {
        assertEquals(
            Expr.Binary("+", Expr.Literal(BigDecimal.ONE), Expr.Binary("*", Expr.Literal(BigDecimal.TWO), Expr.Literal(BigDecimal("3")))),
            parse("1+2*3"),
        )
    }

    @Test
    fun `power is right associative`() {
        assertEquals(
            Expr.Binary("^", Expr.Literal(BigDecimal.TWO), Expr.Binary("^", Expr.Literal(BigDecimal("3")), Expr.Literal(BigDecimal.TWO))),
            parse("2^3^2"),
        )
    }

    @Test
    fun `unary minus binds looser than power`() {
        assertEquals(
            Expr.Unary("-", Expr.Binary("^", Expr.Literal(BigDecimal.TWO), Expr.Literal(BigDecimal.TWO))),
            parse("-2^2"),
        )
    }

    @Test
    fun `power accepts a negative exponent`() {
        assertEquals(
            Expr.Binary("^", Expr.Literal(BigDecimal.TWO), Expr.Unary("-", Expr.Literal(BigDecimal("3")))),
            parse("2^-3"),
        )
    }

    @Test
    fun `postfix factorial binds tighter than power`() {
        assertEquals(
            Expr.Binary("^", Expr.Literal(BigDecimal.TWO), Expr.Postfix("!", Expr.Literal(BigDecimal.TWO))),
            parse("2^2!"),
        )
    }

    @Test
    fun `postfix percent applies after the value`() {
        assertEquals(
            Expr.Binary("+", Expr.Postfix("%", Expr.Literal(BigDecimal("50"))), Expr.Literal(BigDecimal.ONE)),
            parse("50%+1"),
        )
    }

    @Test
    fun `parentheses override precedence`() {
        assertEquals(
            Expr.Binary("*", Expr.Binary("+", Expr.Literal(BigDecimal.ONE), Expr.Literal(BigDecimal.TWO)), Expr.Literal(BigDecimal("3"))),
            parse("(1+2)*3"),
        )
    }

    @Test
    fun `pipes become an absolute value call`() {
        assertEquals(
            Expr.Call("abs", listOf(Expr.Unary("-", Expr.Var("x")))),
            parse("|-x|"),
        )
    }

    @Test
    fun `calls collect comma separated arguments`() {
        assertEquals(
            Expr.Call("min", listOf(Expr.Literal(BigDecimal.ONE), Expr.Literal(BigDecimal.TWO), Expr.Literal(BigDecimal("3")))),
            parse("min(1,2,3)"),
        )
    }

    @Test
    fun `calls with no arguments produce an empty argument list`() {
        assertEquals(Expr.Call("rand", emptyList()), parse("rand()"))
    }

    @Test
    fun `a bare name becomes a variable reference`() {
        assertEquals(Expr.Var("x"), parse("x"))
    }

    @Test
    fun `variable names are case sensitive`() {
        // `parseCall` lowercases the function name but `parsePrimary` must not touch a variable,
        // so `X` and `x` are two different variables. Plan 3's variable table is case sensitive,
        // so folding here would silently merge two bindings.
        assertEquals(Expr.Var("X"), parse("X"))
        assertEquals(Expr.Var("x"), parse("x"))
    }

    @Test
    fun `function names are case insensitive`() {
        assertEquals(parse("sin(0)"), parse("SIN(0)"))
    }

    @Test
    fun `an unclosed call reports the missing parenthesis`() {
        // `min(1,2,3` is 9 characters, so the tokenizer's terminator sits at offset 9 and `expect`
        // reports the token that is actually present. The invariant across all three unclosed
        // cases is `position == source.length`: `(1+2` gives 4, `|-x` gives 3, this gives 9.
        val thrown = runCatching { parse("min(1,2,3") }.exceptionOrNull()
        assertEquals(ExpressionError.Syntax(9, "')'"), (thrown as EngineException).error)
    }

    @Test
    fun `an unclosed pipe reports the missing bar`() {
        val thrown = runCatching { parse("|-x") }.exceptionOrNull()
        assertEquals(ExpressionError.Syntax(3, "'|'"), (thrown as EngineException).error)
    }

    @Test
    fun `a token list that does not end with End is rejected`() {
        // `Parser` is `internal`, so only code inside `:core:engine` can hand it a list — but
        // that still includes `parseSafely` and the evaluator, so the guard is load-bearing. A
        // list ending in `Bang` makes `parsePostfix` loop forever, and an empty list indexes -1;
        // both would let a raw exception escape instead of an `ExpressionError`.
        val thrown = runCatching { Parser(listOf(Token.Bang(0))) }.exceptionOrNull()
        assertEquals(ExpressionError.Syntax(0, "end of expression"), (thrown as EngineException).error)

        // The `isEmpty()` half of the same guard: the list indexes -1, so without it `peek()`
        // would throw `ArrayIndexOutOfBoundsException` rather than report an `ExpressionError`.
        val empty = runCatching { Parser(emptyList()) }.exceptionOrNull()
        assertEquals(ExpressionError.Syntax(0, "end of expression"), (empty as EngineException).error)
    }

    @Test
    fun `trailing operator is a syntax error at its position`() {
        val thrown = runCatching { parse("1+") }.exceptionOrNull()
        assertEquals(ExpressionError.Syntax(2, "a value"), (thrown as EngineException).error)
    }

    @Test
    fun `a comma between two numbers is rejected as a syntax error`() {
        // Plan 2's exit criterion is that `1,5` is rejected. The tokenizer test only proves the
        // comma splits it into two numbers; the *rejection* is this layer's job, and it is
        // `parse`'s trailing-token check that does it — the comma parses as nothing, so `1` is a
        // complete expression and the comma is left over. Without that check `1,5` would silently
        // evaluate to 1, which is the locale bug the ASCII digit rule exists to prevent.
        val thrown = runCatching { parse("1,5") }.exceptionOrNull()
        assertEquals(ExpressionError.Syntax(1, "end of expression"), (thrown as EngineException).error)
    }

    @Test
    fun `unclosed parenthesis is a syntax error`() {
        val thrown = runCatching { parse("(1+2") }.exceptionOrNull()
        assertEquals(ExpressionError.Syntax(4, "')'"), (thrown as EngineException).error)
    }

    @Test
    fun `empty input is a syntax error`() {
        val thrown = runCatching { parse("") }.exceptionOrNull()
        assertEquals(ExpressionError.Syntax(0, "a value"), (thrown as EngineException).error)
    }

    @Test
    fun `the superscript keypad keys are postfix operations`() {
        assertEquals(
            Expr.Postfix(Ops.SQUARED, Expr.Literal(BigDecimal.TWO)),
            parse("2²"),
        )
        assertEquals(
            Expr.Postfix(Ops.CUBED, Expr.Literal(BigDecimal.TWO)),
            parse("2³"),
        )
    }

    @Test
    fun `a postfix superscript binds tighter than power`() {
        assertEquals(
            Expr.Binary(Ops.CARET, Expr.Literal(BigDecimal.TWO), Expr.Postfix(Ops.SQUARED, Expr.Literal(BigDecimal("3")))),
            parse("2^3²"),
        )
    }

    @Test
    fun `a second parse on the same instance matches the first`() {
        // The live preview reuses one parser across keystrokes. Without the cursor reset the
        // second parse started from an exhausted index and reported "a value" at the terminator —
        // a syntax error for an expression that parsed cleanly a moment earlier.
        val parser = Parser(Tokenizer("2+3").tokenize())
        val first = parser.parse()
        assertEquals(first, parser.parse())
    }

    @Test
    fun `the safe wrapper reports a failure instead of throwing`() {
        val result = Parser.parseSafely("1+")
        assertTrue(result.isFailure)
        assertEquals(ExpressionError.Syntax(2, "a value"), result.errorOrNull())
    }

    @Test
    fun `the safe wrapper reports success for well formed input`() {
        val result = Parser.parseSafely("2+3")
        assertTrue(result.isSuccess)
        assertFalse(result.isFailure)
        assertEquals(null, result.errorOrNull())
        assertEquals(Expr.Binary("+", Expr.Literal(BigDecimal.TWO), Expr.Literal(BigDecimal("3"))), result.getOrNull())
    }
}
