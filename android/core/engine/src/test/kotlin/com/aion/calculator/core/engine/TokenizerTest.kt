package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenizerTest {

    private fun tokens(source: String) = Tokenizer(source).tokenize()

    @Test
    fun `tokenizes a plain expression with positions`() {
        assertEquals(
            listOf(
                Token.Num(BigDecimal("2"), 0),
                Token.Op(Ops.PLUS, 1),
                Token.Num(BigDecimal("3"), 2),
                Token.End(3),
            ),
            tokens("2+3"),
        )
    }

    @Test
    fun `maps unicode math glyphs onto canonical operators`() {
        val ops = tokens("2×3÷4−5").filterIsInstance<Token.Op>().map { it.symbol }
        assertEquals(listOf(Ops.TIMES, Ops.DIVIDE, Ops.MINUS), ops)
    }

    @Test
    fun `strips digit grouping underscores`() {
        assertEquals(Token.Num(BigDecimal("1234567.89"), 0), tokens("1_234_567.89").first())
    }

    @Test
    fun `accepts scientific notation`() {
        assertEquals(Token.Num(BigDecimal("1.5E10"), 0), tokens("1.5e10").first())
    }

    @Test
    fun `does not treat a trailing e as an exponent`() {
        val result = tokens("2e").filterIsInstance<Token.Num>().single()
        assertEquals(BigDecimal("2"), result.value)
        assertEquals(Token.Ident("e", 1), tokens("2e")[1])
    }

    @Test
    fun `normalises a leading and trailing dot`() {
        assertEquals(Token.Num(BigDecimal("0.5"), 0), tokens(".5").first())
        assertEquals(Token.Num(BigDecimal("2.0"), 0), tokens("2.").first())
    }

    @Test
    fun `a comma separates two numbers and is never a decimal point`() {
        // ',' is a legitimate token — the function-argument separator. What must never happen is
        // it being read as a decimal mark. Asserting the two-number split is the real guarantee:
        // under a locale-aware parser this would come back as the single value 15 or 1.5.
        assertEquals(
            listOf(
                Token.Num(BigDecimal("1"), 0),
                Token.Comma(1),
                Token.Num(BigDecimal("5"), 2),
                Token.End(3),
            ),
            tokens("1,5"),
        )
    }

    @Test
    fun `rejects a character that cannot begin any token`() {
        val thrown = runCatching { tokens("1#2") }.exceptionOrNull()
        assertEquals(
            ExpressionError.Syntax(1, "a digit, name, or operator"),
            (thrown as EngineException).error,
        )
    }

    @Test
    fun `reads identifiers including greek letters`() {
        // `π` and `φ` are admitted because `Char.isLetter()` is true for them — this is a real
        // guarantee, not an accident, so it is asserted with real Greek characters rather than
        // with the ASCII word "pi", which would prove nothing about it.
        assertEquals(
            listOf(
                Token.Ident("sin", 0),
                Token.Ident("π", 4),
                Token.Ident("x1", 6),
                Token.End(8),
            ),
            tokens("sin π x1"),
        )
    }

    @Test
    fun `tokenizes pipes commas and bang`() {
        assertEquals(
            listOf(
                Token.Pipe(0),
                Token.Ident("a", 1),
                Token.Pipe(2),
                Token.Comma(3),
                Token.Ident("b", 4),
                Token.Bang(5),
                Token.End(6),
            ),
            tokens("|a|,b!"),
        )
    }

    @Test
    fun `always terminates with exactly one End`() {
        val result = tokens("1+")
        assertEquals(1, result.count { it is Token.End })
        assertEquals(Token.End(2), result.last())
    }

    @Test
    fun `whitespace only input yields a single End at the source length`() {
        assertEquals(listOf(Token.End(3)), tokens("   "))
    }

    @Test
    fun `the superscript keypad keys are postfix operators`() {
        // The keypad has an `x²` key, so `2²` is what a user actually types. Without these
        // branches the character fell through to "not a digit, name, or operator" and the
        // function the user pressed reported a lexing error instead of parsing.
        assertEquals(
            listOf(
                Token.Num(BigDecimal("2"), 0),
                Token.Op(Ops.SQUARED, 1),
                Token.End(2),
            ),
            tokens("2²"),
        )
        assertEquals(
            listOf(
                Token.Num(BigDecimal("2"), 0),
                Token.Op(Ops.CUBED, 1),
                Token.End(2),
            ),
            tokens("2³"),
        )
    }

    @Test
    fun `a non-ascii digit is not a number`() {
        // U+0663 ARABIC-INDIC DIGIT THREE is category Nd, so `Char.isDigit()` — which is
        // `Character.isDigit` — is true for it and the old test scanned it into a literal that
        // `BigDecimal` then rejected. The digit test is the literal ASCII range, so it is now
        // rejected as a character that can begin no token at all.
        val thrown = runCatching { tokens("٣") }.exceptionOrNull()
        assertEquals(
            ExpressionError.Syntax(0, "a digit, name, or operator"),
            (thrown as EngineException).error,
        )
    }

    @Test
    fun `a second tokenize on the same instance matches the first`() {
        // The live preview reuses one tokenizer across keystrokes, so the cursor has to reset.
        // Without it the second call starts past the end and returns only the terminator.
        val tokenizer = Tokenizer("2+3")
        val first = tokenizer.tokenize()
        assertEquals(first, tokenizer.tokenize())
    }

    @Test
    fun `the safe wrapper reports a failure instead of throwing`() {
        val result = Tokenizer.tokenizeSafely("1#2")
        assertTrue(result.isFailure)
        assertEquals(ExpressionError.Syntax(1, "a digit, name, or operator"), result.errorOrNull())
    }

    @Test
    fun `the safe wrapper reports success for well formed input`() {
        val result = Tokenizer.tokenizeSafely("2+3")
        assertTrue(result.isSuccess)
        assertFalse(result.isFailure)
        assertEquals(null, result.errorOrNull())
        assertEquals(tokens("2+3"), result.getOrNull())
    }
}
