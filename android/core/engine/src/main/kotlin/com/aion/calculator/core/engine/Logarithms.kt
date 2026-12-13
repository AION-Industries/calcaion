package com.aion.calculator.core.engine

import java.math.BigDecimal
import kotlin.math.ln as kotlinLn

/**
 * The logarithms and exponentials half of the default function table.
 *
 * **Split out of [FunctionRegistry] because that file reached the 300-line cap, and by subject rather
 * than by size.** `ln`, `log`, `log2`, `logb` and `exp` are one unit — five answers to the same
 * question — and nothing outside the table calls any of them: the parser resolves a name through the
 * table, so a registration is reachable only by being in it. That is the seam, and it is why this
 * move changes nothing a test can observe.
 *
 * The registrations moved **whole**, in order, with their indentation and their comments. The one
 * thing that is new is how they reach the helpers they use. `one`, `two` and `domain` are local to
 * [FunctionRegistry.install] or private to that object, and neither is reachable from another file, so
 * all three arrive as parameters. `domain` in particular is passed rather than re-declared: a second
 * copy of `throw EngineException(ExpressionError.Domain(…))` would be a second definition of what a
 * domain failure *is*, on exactly the ground [DecimalMath.TOO_WIDE_TO_REDUCE] is one constant for the
 * whole module rather than a literal at each site.
 *
 * ## `kotlin.Unit` is now written out in three places in this package, and that is this type's fault
 *
 * **Adding a [Unit] to `com.aion.calculator.core.engine` shadows `kotlin.Unit` in every file of it** — a
 * bare `Unit` in a type position resolves to the measurement unit from here on, so a lambda that returns
 * nothing stops type-checking. The three sites are [install]'s two return types below and
 * `DefaultFunctions`'s two `body: (BigDecimal) -> Unit` defaults; **all four had to be qualified the
 * moment this class was created, and the compiler named every one.** It is recorded here because a
 * reader who arrives at a fully qualified `kotlin.Unit` in a signature of this module should find the
 * reason rather than re-derive it — and because it is the one cost of the design spec's naming that
 * §4's data model does not mention.
 */
internal object Logarithms {

    /**
     * The three helpers, handed in rather than re-declared — see the class KDoc.
     *
     * **`kotlin.Unit` is spelled out on both returns, and this is not a style preference.** Adding a type
     * called [Unit] to this package shadows `kotlin.Unit` in every file of it, so a bare `Unit` in a type
     * position resolves to the measurement unit and a lambda that returns nothing no longer type-checks.
     * The compiler found both sites the moment this class was created — `DefaultFunctions` failed to pass
     * its registration lambdas — and a reader arriving at a fully qualified `kotlin.Unit` in a signature
     * should find this paragraph rather than re-deriving it.
     */
    /**
     * **Phase 3 widened these five to [Value]s (spec D9), and the parameters changed shape with
     * them:** `one` and `two` handed in `(BigDecimal) -> BigDecimal` bodies, and the value-aware
     * `oneValue` and `twoValue` that replace them hand in `(Value) -> Value` bodies so the complex
     * branches are written *here*, in the logarithm file, rather than overwritten later from a
     * second registration — one name, one registration, one file, as before.
     *
     * **Every body opens with the same gate, and it is [ComplexMath]'s rule:** a value whose
     * imaginary part is zero is a real value however it was spelled, and takes the scalar path —
     * `ln(i*i)` refuses as `ln(-1)` refuses. Only a genuinely complex value (imaginary part ≠ 0)
     * reaches the principal branch. The scalar paths below are the Phase 1 bodies, unchanged.
     */
    fun install(
        oneValue: (String, String, (Value) -> Value) -> kotlin.Unit,
        twoValue: (String, String, (Value, Value) -> Value) -> kotlin.Unit,
        domain: (String, String) -> Nothing,
        context: EvalContext,
    ) {
        oneValue("ln", "natural logarithm, or the principal branch for a complex value") { argument ->
            val z = argument.toComplexOrKeep("ln")
            if (z.im.signum() == 0) {
                if (z.re.signum() <= 0) domain("ln", "a non-positive value")
                Value.Scalar(kotlinLn(z.re.toDouble()).toDecimal())
            } else {
                ComplexMath.lnOf(z, context)
            }
        }
        oneValue("log", "base ten logarithm, or the principal branch for a complex value") { argument ->
            val z = argument.toComplexOrKeep("ln")
            if (z.im.signum() == 0) {
                if (z.re.signum() <= 0) domain("log", "a non-positive value")
                Value.Scalar(Math.log10(z.re.toDouble()).toDecimal())
            } else {
                // log(z) = ln(z) / ln(10) — the principal branch scaled by the real log of ten.
                ComplexMath.scale(ComplexMath.lnOf(z, context), Math.log(10.0).toDecimal())
            }
        }
        oneValue("log2", "base two logarithm, or the principal branch for a complex value") { argument ->
            val z = argument.toComplexOrKeep("ln")
            if (z.im.signum() == 0) {
                if (z.re.signum() <= 0) domain("log2", "a non-positive value")
                Value.Scalar((Math.log(z.re.toDouble()) / Math.log(2.0)).toDecimal())
            } else {
                ComplexMath.scale(ComplexMath.lnOf(z, context), Math.log(2.0).toDecimal())
            }
        }
        // The base is the second argument, as `pow` and `ncr` put theirs second, so `logb(1024, 2)`.
        // A base of exactly one is refused because `ln(1)` is `0.0` and the division is an infinity
        // for [toDecimal] to report as [ExpressionError.NotFinite] — a lie about why it failed.
        // **The base is real mathematics and stays scalar (D9's adapter answers a complex base);
        // the *value* may be complex, and takes the same principal branch `ln` does.**
        twoValue("logb", "the first argument in the base of the second") { argument, baseValue ->
            val z = argument.toComplexOrKeep("ln")
            val base = baseValue.scalarOrDomain("logb")
            if (base.signum() <= 0) domain("logb", "a non-positive base")
            if (base.compareTo(BigDecimal.ONE) == 0) domain("logb", "a base of one")
            val logBase = Math.log(base.toDouble())
            if (!logBase.isFinite()) domain("logb", "a base out of the range of a logarithm")
            if (z.im.signum() == 0) {
                if (z.re.signum() <= 0) domain("logb", "a non-positive value")
            // The last two guards are on the *logarithm* of each argument rather than on the argument
            // itself, and there are two of them for a reason that is not redundancy: each catches a
            // different way the quotient can come out wrong, and **they fail in opposite directions**,
            // so neither can stand in for the other.
            //
            // **The base is the defect [DecimalMath.requireNarrow] was written to record: a guard on
            // the wrong side of the abstraction.** `logb(1024, 1e1000)` widens the base to an
            // `Infinity` whose natural log is therefore an `Infinity` too, and `ln(1024) / Infinity`
            // is `0.0` — a quotient that is **finite and wrong**, where the true answer is
            // `ln(1024) / ln(1e1000)`, measured at `3.0103e-3`. A wrong finite number is precisely
            // what [toDecimal] cannot see: it refuses NaN and the infinities, and `0.0` is neither.
            // So the non-finite machinery never fires, no guard downstream can fire either, and the
            // engine answers `0` with complete confidence.
            //
            // **The value is that same defect with the arguments swapped, and it is why there are two
            // guards rather than one.** `logb(1e400, 2)` widens the value to an `Infinity` whose
            // natural log is another `Infinity`, and `Infinity / ln(2)` is an `Infinity` — so here
            // [toDecimal] *does* fire, and the user is told "Result is not finite". That is a true
            // report of a symptom and a false report of the cause: the answer is finite, measured at
            // `1328.771`, and what is actually wrong is that the value has no logarithm in a `Double`
            // at all. **The non-finite machinery catches this one and misses the other**, which is
            // why one guard cannot do the work of two: delete the value guard and the failure the
            // user sees is a wrong *message*; delete the base guard and it is a wrong *number*.
            //
            // Both guards therefore sit **before the division**, each immediately after the logarithm
            // it tests, and each asks the one question its own half of the answer depends on: a value
            // or a base whose own logarithm overflows the `Double` has no logarithm the engine could
            // have divided by, whatever the other argument is.
            //
            // **Not [DecimalMath.requireNarrow], which is the obvious tool and the wrong one.** That
            // bound refuses on the *width* of the argument — `if (value.width() > MAX_ARGUMENT_WIDTH)`
            // — and `logb(2, 1e50)` is legal input with a well-defined answer, measured at `0.00602`.
            // On the value side it is worse than imprecise: `1e400` is only `400` digits wide, so a
            // width bound passes it and refuses nothing here at all. A width bound would trade a
            // wrong answer for a spurious refusal of correct input, which is not a smaller defect
            // but a different one on a much commoner case.
            val logValue = Math.log(z.re.toDouble())
            if (!logValue.isFinite()) domain("logb", "a value out of the range of a logarithm")
            Value.Scalar((logValue / logBase).toDecimal())
            } else {
                // The principal branch, divided by the same real log of the base. The overflow
                // guard above cannot run here — the value's logarithm has two parts — and the
                // branch's own `ln` reports a non-finite modulus itself when the `Double` overflows.
                ComplexMath.scale(ComplexMath.lnOf(z, context), logBase.toDecimal())
            }
        }
        oneValue("exp", "e raised to the argument, or the complex exponential") { argument ->
            val z = argument.toComplexOrKeep("ln")
            if (z.im.signum() == 0) {
                Value.Scalar(Math.exp(z.re.toDouble()).toDecimal())
            } else {
                // e^(re)·(cos θ + i·sin θ), θ the imaginary part read as an angle in the current
                // mode — the reading that makes `exp(i*180)` −1 in degrees mode. This is the
                // function Phase 5's solver was promised the complex exponential for.
                ComplexMath.expOf(z, context)
            }
        }
    }
}
