package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The engine's own context: the [ENGINE_CONTEXT] arithmetic on one side, and the [EvalContext] a
 * caller supplies on the other.
 *
 * The two binding tests below moved here from `FunctionRegistryTest` when that file crossed the
 * 300-line cap, and the reason they belonged there rather than in the suite they came from is that
 * they say nothing about the function table. `EvalContext` is the *public* class a caller hands to
 * `Engine`; the registry is `internal` and is not what either test touches. What they *do* pin is
 * the property the spec names — a bare variable is case sensitive, and a binding is visible through
 * `lookup` and through nothing else — so a later change to either is caught here rather than
 * incidentally in a suite about forty-two unrelated functions.
 *
 * **The last test below is the one that does reach the registry, and it is here for that reason
 * rather than in spite of it.** The two unrounded `square`/`cube` bodies are a claim [ENGINE_CONTEXT]
 * makes about itself, and only the engine path can falsify it: a test that writes the product out as
 * a literal asserts the arithmetic of the digits, never the decision about which path produced them.
 */
class EngineContextTest {

    @Test
    fun `a bound variable can be looked up and shadows nothing`() {
        val context = EvalContext()
        assertNull(context.lookup("x"))
        context.bind("x", BigDecimal("42"))
        assertEquals("42", context.lookup("x")!!.stripTrailingZeros().toPlainString())
    }

    @Test
    fun `binding is case sensitive`() {
        val context = EvalContext()
        context.bind("X", BigDecimal("1"))
        assertNull(context.lookup("x"))
    }

    @Test
    fun `the snapshot is a copy a later bind or remove cannot reach`() {
        val context = EvalContext()
        context.bind("x", BigDecimal("1"))
        val snapshot = context.bindingsSnapshot()
        context.bind("y", BigDecimal("2"))
        assertTrue(context.removeBinding("x"))
        assertEquals(mapOf("x" to BigDecimal("1")), snapshot)
        assertNull(context.lookup("x"))
        assertEquals(BigDecimal("2"), context.lookup("y"))
    }

    @Test
    fun `removing an absent binding answers false and clearing empties`() {
        val context = EvalContext()
        assertFalse(context.removeBinding("absent"))
        context.bind("x", BigDecimal("1"))
        context.clearBindings()
        assertNull(context.lookup("x"))
        assertEquals(emptyMap<String, BigDecimal>(), context.bindingsSnapshot())
    }

    @Test
    fun `the constant names are reserved and ordinary names are not`() {
        // Bindings shadow constants in resolveVariable, so each engine constant name must refuse a
        // user binding (D-P4-8) — a bound `e` would silently replace Euler's number.
        for (name in listOf("π", "e", "φ", "c", "g", "i")) {
            assertTrue("$name is a constant and must be reserved", isReservedVariableName(name))
        }
        for (name in listOf("x", "Ans", "myVar")) {
            assertFalse("$name is an ordinary name and must not be reserved", isReservedVariableName(name))
        }
    }

    @Test
    fun `a finite double widens to the decimal that names it`() {
        // `BigDecimal.valueOf` goes through `Double.toString`, so the shortest round-tripping
        // decimal wins rather than the exact binary expansion: 1.5 comes back as 1.5, not
        // 1.10000000000000008881784197001252323389053344726562500.
        assertEquals(BigDecimal("1.5"), 1.5.toDecimal())
        assertEquals(BigDecimal("-0.25"), (-0.25).toDecimal())
    }

    @Test
    fun `a whole double keeps the scale Double toString gave it`() {
        // `Double.toString(2.0)` is "2.0", so the widened value is unscaled 20 at scale 1 — not
        // `BigDecimal("2")`. Nothing here normalises it, on purpose: trailing zeros are stripped by
        // `NumberFormatter` at the display edge, and doing it here would mean a second place that
        // decides what a number looks like. Pinned so a refactor to `stripTrailingZeros` here is a
        // deliberate change rather than a silent one.
        assertEquals(BigDecimal("2.0"), 2.0.toDecimal())
        assertEquals(0, BigDecimal("2").compareTo(2.0.toDecimal()))
    }

    @Test
    fun `NaN is rejected rather than widened`() {
        val thrown = runCatching { Double.NaN.toDecimal() }.exceptionOrNull()
        assertEquals(ExpressionError.NotFinite, (thrown as EngineException).error)
    }

    @Test
    fun `a positive infinity is rejected rather than widened`() {
        val thrown = runCatching { Double.POSITIVE_INFINITY.toDecimal() }.exceptionOrNull()
        assertEquals(ExpressionError.NotFinite, (thrown as EngineException).error)
    }

    @Test
    fun `a negative infinity is rejected rather than widened`() {
        val thrown = runCatching { Double.NEGATIVE_INFINITY.toDecimal() }.exceptionOrNull()
        assertEquals(ExpressionError.NotFinite, (thrown as EngineException).error)
    }

    /**
     * **The engine's own two exceptions, asked of the engine rather than written out as a literal,
     * because what is under test is which path ran — and a literal cannot see a path.**
     *
     * `NumberFormatterSettingsTest` pins the exact-mode example against a hand-written
     * `1.000000000000002000000000000001`, which is a real assertion about the digits and a vacuous
     * one about the decision: give `square` and `cube` a [ENGINE_CONTEXT] and that test stays green,
     * because it never asked anything of [Engine]. **These are the assertions that red.** Every value
     * below comes out of [Engine.evaluate], so the pair is thirty-one digits against fifteen because
     * of *which* body multiplied, and not because of what the answer happens to be.
     *
     * **The exception belongs to the two function names and not to squaring**, which is the clause
     * [ENGINE_CONTEXT]'s KDoc now states in those words. `Ops.SQUARED`, `Ops.CUBED` and `Ops.CARET`
     * all apply the context inside [Evaluator], so the postfix `x²` and `x³` and the infix `x^2` are
     * rounded while the spelled-out calls are not. **Pinned from both sides**, because a reader who
     * has just read `applyPostfix` is entitled to think otherwise — that is the exact inference the
     * documentation fix exists to block, and this is the test that blocks it independently.
     *
     * **The display half runs the opposite way from the arithmetic one, and that is the reason the
     * distinction is worth a test at all.** The published policy draws `1` for all five spellings,
     * and exact mode recovers the digits for only the two that never discarded them:
     * **`1.000000000000001²` in exact mode is still `1`**, because `1.00000000000000` is the value
     * the engine returned and there is nothing left for exact mode to reveal. "Exact mode shows every
     * digit the engine carried" is true, and reads as though it were true of every spelling.
     */
    @Test
    fun `the unrounded square and cube are the two function names, not the operator spellings`() {
        assertEquals(
            "square(x) multiplies with no context, so all thirty-one of its digits survive",
            "1.000000000000002000000000000001",
            plain("square($SQUARE_ARGUMENT)"),
        )
        assertEquals(
            "and cube(x) is the same exception, carrying forty-six of them",
            "1.000000000000003000000000000003000000000000001",
            plain("cube($SQUARE_ARGUMENT)"),
        )
        assertEquals(
            "the postfix x² is a different path and arrives already rounded to the policy's fifteen",
            "1.00000000000000",
            plain("$SQUARE_ARGUMENT²"),
        )
        assertEquals(
            "as is the postfix x³, by the same Ops.CUBED arm",
            "1.00000000000000",
            plain("$SQUARE_ARGUMENT³"),
        )
        assertEquals(
            "and the infix x^2, which reaches DecimalMath.pow and is rounded there rather than here",
            "1.00000000000000",
            plain("$SQUARE_ARGUMENT^2"),
        )

        val squared = value("square($SQUARE_ARGUMENT)")
        assertEquals("the published fifteen-digit policy draws 1 for the exact product", "1", NumberFormatter.format(squared))
        assertEquals(
            "and exact mode is the only way to see that the value is not 1",
            "1.000000000000002000000000000001",
            NumberFormatter.format(squared, DEFAULT_DISPLAY_DIGITS, true),
        )

        val postfixed = value("$SQUARE_ARGUMENT²")
        assertEquals("the policy draws 1 for the rounded spelling too", "1", NumberFormatter.format(postfixed))
        assertEquals(
            "but exact mode cannot recover digits the engine already discarded, so it is also 1 — which " +
                "is the whole difference between the two spellings, stated in the only terms a user sees",
            "1",
            NumberFormatter.format(postfixed, DEFAULT_DISPLAY_DIGITS, true),
        )
    }

    /**
     * The value [Engine.evaluate] returned, as the plain string its digits and scale make up.
     *
     * **`toPlainString`, and no `BigDecimal` comparison at all, because the scale is part of what is
     * being asserted.** `1.00000000000000` and `1` are the same number and two different answers
     * here: [BigDecimal.equals] calls them different on scale alone, while `compareTo` calls them the
     * same and so reports the rounded and the exact path as agreeing. **The plain string is the only
     * form of the value that says which path produced it**, and that is the whole question here.
     */
    private fun plain(source: String): String = value(source).toPlainString()

    private fun value(source: String): BigDecimal {
        val result = Engine().evaluate(source)
        val evaluated = result.getOrNull()
            ?: error("expected a value from '$source', got ${result.errorOrNull()}")
        return (evaluated as Value.Scalar).value
    }

    private companion object {
        /**
         * The argument the two paths are told apart on, chosen because squaring it produces digits
         * past the fifteenth: `1.000000000000001²` is `1.000000000000002000000000000001`, and the
         * sixteenth significant digit is the first non-zero one. A shorter argument would be rounded
         * back onto itself by both paths and the test would pass with the exception deleted.
         */
        const val SQUARE_ARGUMENT = "1.000000000000001"

        /**
         * [NumberFormatter.format]'s published precision, written out rather than read from
         * [NumberFormatter.MAX_DISPLAY_DIGITS] for the reason the sibling file's copy of this
         * constant carries: reading it back from production would assert that a constant equals
         * itself, and the "fifteen" of the policy table is the number this test's comments claim.
         */
        const val DEFAULT_DISPLAY_DIGITS = 15
    }
}
