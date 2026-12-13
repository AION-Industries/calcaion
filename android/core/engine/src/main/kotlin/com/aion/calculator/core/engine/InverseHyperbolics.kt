package com.aion.calculator.core.engine

import kotlin.math.abs

/**
 * The inverse hyperbolic functions, which [Math] does not provide at all.
 *
 * They are in their own file because they are the one place in the engine where accuracy is knowingly
 * reduced, and that deserves a place where the whole argument is visible rather than three bodies
 * among forty-two registrations.
 */
internal object InverseHyperbolics {

    /**
     * `asinh`.
     *
     * `java.lang.Math` has `sinh`, `cosh` and `tanh`, but the JDK has never had `asinh`, `acosh` or
     * `atanh`, so `Math::asinh` does not compile. The textbook identity `ln(x + sqrt(x² + 1))` reduces
     * to `log(1 + ε)`, and `log` loses ε digits as ε goes to zero. Measured against a 28-digit
     * reference, the naive form delivered only 13.3 digits for an argument of 10⁻³ and 8.0 digits at
     * 10⁻⁸, and [acosh] lost the same digits a second time to the `x² - 1` cancellation just above 1.
     *
     * All three are therefore written through [Math.log1p], which is in the JDK and is accurate for
     * small arguments. Measured the same way they now deliver 16.5 digits for `asinh` and `atanh` at
     * 10⁻³ and 16.1 to 16.5 digits at 10⁻⁸, which is the ~15.95 digits an IEEE double can represent at
     * all — the forms are at the conditioning limit, not merely close to it.
     *
     * Two bands still fall short of 15 digits, and in both the loss is the function's own conditioning
     * rather than the algorithm: [acosh] just above 1 (13.3 digits at 1.0001) and `atanh` near ±1
     * (11.7 digits at 0.999999) sit on square-root branch points, with condition numbers of 5000 and
     * 69000, so a one-ulp error in the *argument* is amplified by that factor. Measured against the
     * exact value of the double that was actually passed, those two come out at 15.97 and 16.30
     * digits.
     */
    fun asinh(x: Double): Double = when {
        // log1p(x + x²/(sqrt(1+x²)+1)): the correction is added to x *before* the logarithm, so
        // nothing small is ever handed to `log`. `x²` is safe here because |x| <= 2.
        abs(x) <= 2.0 -> Math.log1p(x + x * x / (Math.sqrt(1.0 + x * x) + 1.0))
        // Above 2, `x²` overflows for arguments past ~1.34 × 10¹⁵⁵, so the other arrangement is
        // used: asinh(x) = ln|x| + log1p(sqrt(1 + 1/x²)), which forms 1/x² and never x². That is
        // what makes `asinh(1e200)` a finite number instead of a spurious NotFinite. Odd function,
        // so the sign is reapplied at the end.
        else -> (if (x < 0.0) -1.0 else 1.0) *
            (Math.log(abs(x)) + Math.log1p(Math.sqrt(1.0 + (1.0 / x) * (1.0 / x))))
    }

    /**
     * `atanh`, as `½log1p(2x/(1-x))`.
     *
     * The ratio approaches ±1 only as x approaches ∓1, so `log1p` is applied to something far from its
     * singularity and keeps its digits over the whole interior of the domain.
     */
    fun atanh(x: Double): Double = 0.5 * Math.log1p(2.0 * x / (1.0 - x))

    /**
     * `acosh`, from `cosh(t) = 1 + 2sinh²(t/2)`, which gives `acosh(x) = 2*asinh(sqrt((x-1)/2))`.
     *
     * `ln(x + sqrt(x² - 1))` cancels catastrophically just above 1, which is the whole region `acosh`
     * exists to serve. Two things avoid that here: `x - 1` is exact for x in [1, 2] by Sterbenz's
     * lemma, and delegating to [asinh] inherits its large-argument branch, so no `x²` is ever formed
     * and `acosh(1e200)` is finite.
     */
    fun acosh(x: Double): Double = 2.0 * asinh(Math.sqrt((x - 1.0) / 2.0))
}
