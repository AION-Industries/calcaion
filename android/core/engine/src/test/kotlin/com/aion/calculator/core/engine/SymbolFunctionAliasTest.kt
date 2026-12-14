package com.aion.calculator.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The glyphs the keypad puts on the line are names the engine answers to.
 *
 * **The keypad's root key inserts `√(`, the inverse keys insert `arcsin(` where the registry's
 * name is `asin`, and `log_b` inserts with an underscore the registry never had.** Each pairing is
 * asserted here as *the same answer under both names* rather than as a number, so the claim is the
 * aliasing itself: a glyph that evaluated to something merely nearby would still pass a tolerant
 * numeric check and fail this one. The `√` case is tokenization rather than registration — the
 * lexer reads the glyph as the identifier `sqrt`, so the function the call names is the one
 * function the registry has always had, and a negative argument is its domain error.
 */
class SymbolFunctionAliasTest {

    private fun scalarOf(source: String, radians: Boolean = false): String? {
        val engine = Engine().apply { if (radians) context.angleMode = AngleMode.RADIANS }
        return (engine.evaluate(source).getOrNull() as? Value.Scalar)?.value?.let { NumberFormatter.format(it) }
    }

    @Test
    fun `the root glyph calls the square root function`() {
        assertEquals(scalarOf("sqrt(9)"), scalarOf("√(9)"))
        assertEquals(scalarOf("sqrt(2)"), scalarOf("√(2)"))
        val error = Engine().evaluate("√(-1)").errorOrNull()
        assertTrue("expression: √(-1), error: $error", error is ExpressionError.Domain)
    }

    @Test
    fun `the arc spellings call the same inverses as the registry names`() {
        for ((caption, registry) in listOf(
            "arcsin" to "asin", "arccos" to "acos", "arctan" to "atan", "arccot" to "acot",
        )) {
            assertEquals(
                "$caption(1) must answer what $registry(1) answers",
                scalarOf("$registry(1)"),
                scalarOf("$caption(1)"),
            )
        }
        for ((caption, registry) in listOf(
            "arcsinh" to "asinh", "arccosh" to "acosh", "arctanh" to "atanh",
        )) {
            assertEquals(
                "$caption(1) must answer what $registry(1) answers",
                scalarOf("$registry(1)"),
                scalarOf("$caption(1)"),
            )
        }
    }

    @Test
    fun `the underscored log base calls the logb function`() {
        assertEquals(scalarOf("logb(1024,2)"), scalarOf("log_b(1024,2)"))
    }
}
