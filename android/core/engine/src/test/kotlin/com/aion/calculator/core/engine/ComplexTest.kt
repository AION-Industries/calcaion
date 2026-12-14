package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 3, batch 1: the complex sibling, end to end.
 *
 * Every golden value below carries its derivation beside it — cross-phase rule 5 — and the
 * property tests are rule 4: `z/z = 1`, `exp(log(z)) = z`, and the string round-trip, which is
 * D10's claim that what the display draws is what the parser reads.
 *
 * The engine defaults to degrees, and that is deliberate in these tests rather than an accident to
 * work around: `arg` and `exp` follow the angle mode like every trigonometric function, so the
 * degrees arms and the radians arms are both pinned and neither is the "real" one.
 */
class ComplexTest {

    private fun run(source: String, mode: AngleMode = AngleMode.DEGREES): String {
        val engine = Engine(EvalContext(mode))
        val result = engine.evaluate(source)
        return NumberFormatter.format(
            result.getOrNull() ?: error("expected a value from '$source', got ${result.errorOrNull()}"),
        )
    }

    private fun failWith(source: String): ExpressionError {
        val result = Engine().evaluate(source)
        return result.errorOrNull() ?: error("expected an error from '$source', got ${result.getOrNull()}")
    }

    private fun complex(source: String, mode: AngleMode = AngleMode.DEGREES): Value.Complex {
        val result = Engine(EvalContext(mode)).evaluate(source)
        return result.getOrNull() as? Value.Complex
            ?: error("expected a complex value from '$source', got ${result.getOrNull() ?: result.errorOrNull()}")
    }

    // ---- the constant and promotion -----------------------------------

    @Test
    fun `i is a constant and needs its own star`() {
        // C7's rule for e, held for i: `2i` is two identifiers and a syntax error, `2*i` is the
        // multiplication. The keypad inserts the star, so the user never types it.
        assertEquals("i", run("i"))
        assertEquals(ExpressionError.Syntax::class, failWith("2i")::class)
        assertEquals("2*i", run("2*i"))
    }

    @Test
    fun `i times i is minus one and does not demote`() {
        // i*i = Complex(-1, 0): mathematically −1, typed as complex, because nothing demotes
        // (Value's contract). The display drops the zero part and draws "-1".
        val value = complex("i*i")
        assertEquals(0, BigDecimal("-1").compareTo(value.re))
        assertEquals(0, BigDecimal.ZERO.compareTo(value.im))
        assertEquals("-1", run("i*i"))
    }

    // ---- arithmetic, golden, with derivations -------------------------

    @Test
    fun `addition and subtraction`() {
        // (1+i) + (2+3i) = 3+4i
        assertEquals("3 + 4*i", run("1+i+2+3*i"))
        // (1+i) - (1-i) = 2i
        assertEquals("2*i", run("(1+i)-(1-i)"))
    }

    @Test
    fun `multiplication and the conjugate identity`() {
        // (1+i)(1-i) = 1 - i² = 1 + 1 = 2 — real, and typed complex because an operand was.
        val value = complex("(1+i)*(1-i)")
        assertEquals(0, BigDecimal("2").compareTo(value.re))
        assertEquals(0, BigDecimal.ZERO.compareTo(value.im))
        assertEquals("2", run("(1+i)*(1-i)"))
    }

    @Test
    fun `division by the conjugate`() {
        // (3+4i)/(1+i) = (3+4i)(1-i)/2 = (3-3i+4i+4)/2 = (7+i)/2 = 3.5+0.5i
        assertEquals("3.5 + 0.5*i", run("(3+4*i)/(1+i)"))
    }

    @Test
    fun `a complex zero divisor is division by zero`() {
        // i*0 is Complex(0, 0); dividing by it meets the one zero denominator in the complex path.
        assertEquals(ExpressionError.DivisionByZero, failWith("(1+i)/(i*0)"))
    }

    @Test
    fun `a scalar meets a complex operand and promotes for that operation only`() {
        // 2*(3+4i) = 6+8i — the 2 promotes; and the *scalar* side of the same expression is
        // untouched: 2*3 in the same source is Scalar(6), so promotion is per operation (§7.3).
        assertEquals("6 + 8*i", run("2*(3+4*i)"))
    }

    // ---- the deferred powers, one rule --------------------------------

    @Test
    fun `caret refuses a complex operand on either side`() {
        // Spec D2/§15: complex ^ is deferred as a set, so i^2 and 2^i are both Domain, and the
        // reason names which side was complex. exp(i*pi) is the supported spelling of the idea.
        assertEquals(ExpressionError.Domain("^", "a complex base"), failWith("i^2"))
        assertEquals(ExpressionError.Domain("^", "a complex exponent"), failWith("2^i"))
    }

    @Test
    fun `the squared and cubed sugar follows caret into the refusal`() {
        // x² is sugar for ^2 (Ops), so it admits exactly what ^ admits — one rule, not two, and
        // `i*i` answering −1 while `i²` refuses is that rule visible, not an inconsistency.
        // (Batch 2 sharpened the reason to name the kind: a matrix gets its own sentence.)
        assertEquals(ExpressionError.Domain("sq", "a complex value"), failWith("i²"))
    }

    @Test
    fun `percent and factorial are scalar mathematics`() {
        // D14: `%` is divide-by-100 and `!` is the factorial; neither is defined on a sibling.
        assertEquals(ExpressionError.Domain("%", "a matrix or complex value"), failWith("i%"))
        assertEquals(ExpressionError.Domain("!", "a matrix or complex value"), failWith("i!"))
    }

    // ---- the about functions ------------------------------------------

    @Test
    fun `re and im read the parts`() {
        // re/im return Scalar by definition — their answers are real numbers.
        assertEquals("3", run("re(3+4*i)"))
        assertEquals("4", run("im(3+4*i)"))
    }

    @Test
    fun `re im conj and arg promote a scalar rather than refusing it`() {
        // §7.3: a real number *is* s+0i, so im(5) is 0 and arg(-5) is 180° — refusing im(5) while
        // answering re(3+4*i) would be two policies for one hierarchy.
        assertEquals("5", run("re(5)"))
        assertEquals("0", run("im(5)"))
        assertEquals("5", run("conj(5)"))
        // arg(-5): atan2(0, -5) = π = 180° in degrees mode.
        assertEquals("180", run("arg(-5)"))
    }

    @Test
    fun `conj negates the imaginary part`() {
        assertEquals("3 - 4*i", run("conj(3+4*i)"))
    }

    @Test
    fun `abs is the modulus on a complex value and unchanged on a scalar`() {
        // |3+4i| = √(9+16) = 5 — the Pythagorean triple, asserted since it is the derivation.
        assertEquals("5", run("abs(3+4*i)"))
        // The Phase 1 body is behind the scalar arm; -3 is still 3.
        assertEquals("3", run("abs(-3)"))
    }

    @Test
    fun `arg reports in the current angle mode and refuses zero`() {
        // arg(1+i) = atan2(1,1) = 45°, and π/4 in radians.
        assertEquals("45", run("arg(1+i)", AngleMode.DEGREES))
        assertEquals("0.785398163397448", run("arg(1+i)", AngleMode.RADIANS))
        assertEquals(ExpressionError.Domain("arg", "zero, which has no argument"), failWith("arg(0)"))
        assertEquals(ExpressionError.Domain("arg", "zero, which has no argument"), failWith("arg(i*0)"))
    }

    // ---- the transcendental branches and the gate ---------------------

    @Test
    fun `euler identity as a shipped test`() {
        // exp(i·θ) = cos θ + i·sin θ. θ = π radians: cos π = −1, sin π = 0, so exp(i*π) + 1 = 0
        // within the 15 significant digits the double-backed trigonometry carries — the identity
        // written the one way the engine admits it (§15: exp is a function, not a power). The
        // constant is `π`, the key the table registers; `pi` is not a name the engine knows.
        val radians = complex("exp(i*π) + 1", AngleMode.RADIANS)
        assertTrue("the real part should be zero, got ${radians.re}", delta(radians.re, BigDecimal.ZERO) < BigDecimal("1e-12"))
        assertTrue("the imaginary part should be zero, got ${radians.im}", delta(radians.im, BigDecimal.ZERO) < BigDecimal("1e-12"))
        // The same identity through the degrees door: θ = 180°.
        val degrees = complex("exp(i*180) + 1", AngleMode.DEGREES)
        assertTrue("the real part should be zero, got ${degrees.re}", delta(degrees.re, BigDecimal.ZERO) < BigDecimal("1e-12"))
        assertTrue("the imaginary part should be zero, got ${degrees.im}", delta(degrees.im, BigDecimal.ZERO) < BigDecimal("1e-12"))
    }

    @Test
    fun `exp of a complex value keeps both parts`() {
        // exp(1+i) = e·(cos 1 + i·sin 1) = e·cos1 + e·sin1·i ≈ 1.4687 + 2.2874*i (θ in radians).
        assertEquals("1.46869393991589 + 2.28735528717884*i", run("exp(1+i)", AngleMode.RADIANS))
    }

    @Test
    fun `the zero imaginary part gate routes a spelled real to the real rules`() {
        // The gate (ComplexMath's rule): i*i is Complex(-1, 0), a real value however spelled, so
        // its logarithm refuses exactly as ln(-1) has refused since Phase 1 — two spellings of one
        // value, one answer. The pinned ExpressionErrorTest copy is the other half of this pin.
        assertEquals(ExpressionError.Domain("ln", "a non-positive value"), failWith("ln(i*i)"))
        assertEquals(ExpressionError.Domain("ln", "a non-positive value"), failWith("ln(-1)"))
        // And the positive side of the gate: ln(i*i*i*i) is ln(1) — i⁴ = 1, spelled complexly.
        assertEquals("0", run("ln(i*i*i*i)"))
    }

    @Test
    fun `ln of a genuinely complex value is the principal branch`() {
        // ln(3+4i) = ln|3+4i| + i·arg(3+4i) = ln 5 + i·atan2(4,3); atan2(4,3) ≈ 53.130102354156°
        // in degrees mode. ln 5 ≈ 1.60943791243410.
        assertEquals("1.6094379124341 + 53.130102354156*i", run("ln(3+4*i)"))
    }

    @Test
    fun `log and log2 of a complex value divide the principal branch`() {
        // log(1+i) = ln(1+i)/ln10; ln(1+i) = ln√2 + i·45°. The parts are derived values (Python's
        // math module at 16 digits, an independent tool per rule 5):
        // ln√2/ln10 = 0.1505149978319906; 45/ln10 = 19.54325168564633.
        assertEquals("0.150514997831991 + 19.5432516856463*i", run("log(1+i)"))
        // log2(1+i) = ln(1+i)/ln2: ln√2/ln2 = 0.5 exactly (ln√2 = ½·ln2); 45/ln2 = 64.92127684000336.
        assertEquals("0.5 + 64.9212768400034*i", run("log2(1+i)"))
    }

    // ---- properties (rule 4) ------------------------------------------

    @Test
    fun `z divided by itself is one`() {
        // (3+4i)/(3+4i) = (3+4i)(3-4i)/25 = 25/25 = 1 — the round trip through the conjugate.
        assertEquals("1", run("(3+4*i)/(3+4*i)"))
    }

    @Test
    fun `exp of ln returns the value`() {
        // exp(ln(z)) = z on the principal branch: ln(2+i) then exp, compared part by part at the
        // tolerance the double-backed branches earn (15 significant digits, so 1e-12 relative-ish).
        val z = complex("2+i", AngleMode.RADIANS)
        val round = complex("exp(ln(2+i))", AngleMode.RADIANS)
        assertTrue(delta(z.re, round.re) < BigDecimal("0.000000000001"))
        assertTrue(delta(z.im, round.im) < BigDecimal("0.000000000001"))
    }

    @Test
    fun `the formatted value re-parses to the same value`() {
        // D10 as a property: format() output is input grammar, so evaluating the string again
        // answers the same *value*. The comparison is numeric and not on the type, and that is
        // the property's own ruling: `i*i` draws as "-1" and "-1" re-evaluates as Scalar(-1) —
        // the display dropped the type, never the value, and equality is about the value.
        for (source in listOf("3+4*i", "3-4*i", "i", "-i", "2*i", "i*i", "(1+i)/(1-i)")) {
            val first = complex(source)
            val formatted = NumberFormatter.format(first)
            val second = Engine(EvalContext(AngleMode.DEGREES)).evaluate(formatted).getOrNull()
                ?.let { value ->
                    when (value) {
                        is Value.Scalar -> value.value.toComplex()
                        is Value.Complex -> value
                        // A matrix cannot come out of a complex source's formatted string.
                        is Value.Matrix -> error("'$formatted' re-parsed as a matrix")
                    }
                }
                ?: error("'$formatted' did not re-parse")
            assertTrue(
                "$source drew as '$formatted' but re-parsed to ${NumberFormatter.format(second)}",
                delta(first.re, second.re) < BigDecimal("0.000000000000001") &&
                    delta(first.im, second.im) < BigDecimal("0.000000000000001"),
            )
        }
    }

    // ---- the adapter sweep (D9) ---------------------------------------

    @Test
    fun `every scalar function refuses a complex argument with a domain error`() {
        // The adapter is one line in `register`, and this sweep is its proof: every registration
        // that did not ask to be value-aware meets `i` and answers Domain carrying its own name.
        // The value-aware names are excluded because they answer — abs, the four about functions,
        // and the five logarithms/exponential, which promote or branch.
        // `log_b` stands beside `logb`: the alias shares its entry, value-aware body and all.
        val valueAware = setOf("abs", "re", "im", "conj", "arg", "ln", "log", "log2", "logb", "log_b", "exp")
        // An alias is the same entry under a second name, so its refusal carries the canonical
        // name the entry was registered with — `arcsin(i)` refuses as `asin`, which is the one
        // entry answering to both spellings.
        val aliases = mapOf(
            "arcsin" to "asin", "arccos" to "acos", "arctan" to "atan", "arccot" to "acot",
            "arcsinh" to "asinh", "arccosh" to "acosh", "arctanh" to "atanh", "log_b" to "logb",
        )
        // The matrix family (batch 3) refuses a complex argument with the *shape* in the reason,
        // not the adapter's sentence — asserted separately right after the loop.
        val matrixGated = setOf("transpose", "det", "inv", "trace", "rank", "rref", "lu", "solve", "eig")
        val table = mutableMapOf<String, FunctionEntry>()
        FunctionRegistry.install(table, EvalContext())
        assertTrue("the sweep found no scalar functions to test", table.keys.any { it !in valueAware && it !in matrixGated })
        for ((name, entry) in table) {
            if (name in valueAware || name in matrixGated) continue
            val args = List(maxOf(entry.minArgs, 1)) { "i" }.joinToString(",") { it }
            val error = failWith("$name($args)")
            assertEquals(
                "the scalar registration '$name' should refuse a complex argument by name",
                ExpressionError.Domain(aliases[name] ?: name, "a matrix or complex value"),
                error,
            )
        }
        for (name in matrixGated) {
            // solve takes two arguments; the rest take the one.
            val call = if (name == "solve") "solve(i,i)" else "$name(i)"
            assertEquals(
                "the matrix registration '$name' should refuse a complex argument by shape",
                ExpressionError.Domain(name, "a complex value"),
                failWith(call),
            )
        }
    }

    /** |a − b| as a BigDecimal, for the tolerance comparisons above. */
    private fun delta(a: BigDecimal, b: BigDecimal): BigDecimal = a.subtract(b).abs()
}
