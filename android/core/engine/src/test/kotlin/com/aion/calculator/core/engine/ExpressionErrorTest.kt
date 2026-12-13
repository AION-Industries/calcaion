package com.aion.calculator.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpressionErrorTest {

    @Test
    fun `syntax error keeps a zero based position but reports one based`() {
        // `position` is the raw character offset the tokenizer and parser already hold — it must
        // stay zero based so the UI can place a caret without an off-by-one. Only the human-facing
        // message converts to one based. Asserting both directions pins that contract.
        val error = ExpressionError.Syntax(4, "')'")
        assertEquals(4, error.position)
        assertEquals("Expected ')' at position 5", error.message)
    }

    @Test
    fun `arity error distinguishes a range from an open minimum`() {
        assertEquals(
            "gammaln needs 1..3 argument(s), got 4",
            ExpressionError.Arity("gammaln", 1, 3, 4).message,
        )
        assertEquals(
            "round needs at least 2 argument(s), got 0",
            ExpressionError.Arity("round", 2, -2, 0).message,
        )
    }

    @Test
    fun `domain error names the function and the reason`() {
        assertEquals(
            "ln is undefined for a non-positive value",
            ExpressionError.Domain("ln", "a non-positive value").message,
        )
    }

    @Test
    fun `unknown identifier names the identifier`() {
        assertEquals("Unknown name 'foo'", ExpressionError.UnknownIdentifier("foo").message)
    }

    @Test
    fun `not finite explains that the result is not finite`() {
        assertEquals("Result is not finite", ExpressionError.NotFinite.message)
    }

    @Test
    fun `division by zero says so`() {
        assertEquals("Division by zero", ExpressionError.DivisionByZero.message)
    }

    @Test
    fun `engine exception carries the error it was built with`() {
        val error = ExpressionError.Arity("sin", 1, 1, 2)
        val thrown = EngineException(error)
        assertEquals(error, thrown.error)
        assertEquals("sin needs 1 argument(s), got 2", thrown.message)
    }

    @Test
    fun `engine exception suppresses its stack trace`() {
        // This is thrown for every malformed *keystroke* once the next plan previews live, and the
        // trace is never read — `error` is the whole payload. Filling it in on every character
        // would be pure allocation.
        val thrown = EngineException(ExpressionError.DivisionByZero)
        assertEquals(0, thrown.stackTrace.size)
        assertEquals(thrown, thrown.fillInStackTrace())
    }
}
