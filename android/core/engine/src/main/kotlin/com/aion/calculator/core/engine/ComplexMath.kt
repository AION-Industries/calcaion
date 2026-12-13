package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * The complex arithmetic and the complex transcendental branches, pure, in one place — the
 * [DecimalMath] of the second sibling.
 *
 * **The transcendental gate, and the one rule this file exists to keep:** a [Value.Complex] whose
 * imaginary part is zero takes the *scalar* path everywhere a scalar path exists.
 * `ln(i*i)` is the logarithm of the real −1 — `i*i` evaluates to `Complex(-1, 0)` and nothing
 * demotes it, so the gate is the only place the two spellings can be made to agree — and it
 * refuses exactly as `ln(-1)` has refused since Phase 1. **Two spellings of one value producing
 * two answers is the failure mode this rule exists to prevent**, and the alternative (letting the
 * complex branch answer `i·π` for `Complex(-1, 0)` while `ln(-1)` refuses) would have been that
 * failure shipped as a feature.
 *
 * ## Angles follow the setting, both directions
 *
 * The engine has one angle convention: the [EvalContext.angleMode] the trigonometric functions
 * already read. `exp` therefore interprets its imaginary part *as an angle in the current mode* —
 * `exp(i*180)` is −1 in degrees mode — and `arg` reports in the current mode, `arg(1+i)` being 45
 * in degrees and π/4 in radians. A separate radians-only convention inside these two functions
 * would be a second angle policy in an engine that has exactly one (C3's argument, one horizon
 * over).
 */
/** Per-operation promotion (spec §7.3): a scalar becomes `Complex(s, 0)` for this call only. */
internal fun BigDecimal.toComplex(): Value.Complex = Value.Complex(this, BigDecimal.ZERO)

/**
 * The same promotion from an already-evaluated [Value]: a scalar widens, a complex value is
 * itself, **and a matrix is refused by the caller's name** — `re`, `im`, `conj`, `arg` and the
 * logarithms are complex-or-real functions, and D9's adapter message would name the wrong thing
 * ("a matrix or complex value") for an operand that is exactly a matrix.
 */
internal fun Value.toComplexOrKeep(name: String): Value.Complex = when (this) {
    is Value.Scalar -> value.toComplex()
    is Value.Complex -> this
    is Value.Matrix -> throw EngineException(ExpressionError.Domain(name, "a matrix value"))
}

internal object ComplexMath {

    fun add(left: Value.Complex, right: Value.Complex): Value.Complex = Value.Complex(
        left.re.add(right.re, ENGINE_CONTEXT),
        left.im.add(right.im, ENGINE_CONTEXT),
    )

    fun subtract(left: Value.Complex, right: Value.Complex): Value.Complex = Value.Complex(
        left.re.subtract(right.re, ENGINE_CONTEXT),
        left.im.subtract(right.im, ENGINE_CONTEXT),
    )

    /** `(ac − bd) + (ad + bc)i`, each product and the combine rounded at [ENGINE_CONTEXT]. */
    fun multiply(left: Value.Complex, right: Value.Complex): Value.Complex = Value.Complex(
        left.re.multiply(right.re, ENGINE_CONTEXT)
            .subtract(left.im.multiply(right.im, ENGINE_CONTEXT), ENGINE_CONTEXT),
        left.re.multiply(right.im, ENGINE_CONTEXT)
            .add(left.im.multiply(right.re, ENGINE_CONTEXT), ENGINE_CONTEXT),
    )

    /**
     * Conjugate scaling: `(a+bi)(c−di) / (c²+di²)`. The denominator is zero exactly when both parts
     * of the divisor are, which is the complex spelling of [ExpressionError.DivisionByZero].
     */
    fun divide(left: Value.Complex, right: Value.Complex): Value.Complex {
        val denominator = right.re.multiply(right.re, ENGINE_CONTEXT)
            .add(right.im.multiply(right.im, ENGINE_CONTEXT), ENGINE_CONTEXT)
        if (denominator.signum() == 0) throw EngineException(ExpressionError.DivisionByZero)
        val scaled = multiply(left, Value.Complex(right.re, right.im.negate()))
        return Value.Complex(
            scaled.re.divide(denominator, ENGINE_CONTEXT),
            scaled.im.divide(denominator, ENGINE_CONTEXT),
        )
    }

    /** Divide both parts by a real scalar — how `log(z) = ln(z) / ln(10)` and its kin are built. */
    fun scale(value: Value.Complex, by: BigDecimal): Value.Complex = Value.Complex(
        value.re.divide(by, ENGINE_CONTEXT),
        value.im.divide(by, ENGINE_CONTEXT),
    )

    /**
     * The modulus `√(re² + im²)`, as a real [BigDecimal]. `hypot` rather than a manual sum of
     * squares, for the reason `hypot` exists: it does not overflow when one part is large and the
     * answer is ordinary.
     */
    fun absOf(value: Value.Complex): BigDecimal =
        Math.hypot(value.re.toDouble(), value.im.toDouble()).toDecimal()

    /**
     * The argument, in the current angle mode. `atan2(im, re)` — not `atan(im/re)`, which loses
     * the quadrant and answers −45° for `arg(-1+i)`. Zero is refused: `atan2(0, 0)` is a Java
     * convention, not a value the number has.
     */
    fun argOf(value: Value.Complex, context: EvalContext): BigDecimal {
        if (value.re.signum() == 0 && value.im.signum() == 0) {
            throw EngineException(ExpressionError.Domain("arg", "zero, which has no argument"))
        }
        return fromAngle(
            Math.atan2(value.im.toDouble(), value.re.toDouble()),
            context,
        ).toDecimal()
    }

    /**
     * `e^(re) · (cos θ + i·sin θ)` where θ is the imaginary part read as an angle in the current
     * mode. The genuinely-complex branch of `exp`; a zero imaginary part never reaches here — the
     * registration routes it to the scalar body (see the class KDoc's gate).
     */
    fun expOf(value: Value.Complex, context: EvalContext): Value.Complex {
        val theta = toAngle(value.im, context)
        val magnitude = Math.exp(value.re.toDouble())
        return Value.Complex(
            (magnitude * Math.cos(theta)).toDecimal(),
            (magnitude * Math.sin(theta)).toDecimal(),
        )
    }

    /**
     * The principal branch, `ln|z| + i·arg(z)` — the logarithm Phase 5's solver was promised
     * (roadmap §4), landed now and round-trip-tested now. The imaginary part is `arg(z)` and so
     * follows the angle mode, like every angle this engine reports.
     */
    fun lnOf(value: Value.Complex, context: EvalContext): Value.Complex = Value.Complex(
        kotlin.math.ln(absOf(value).toDouble()).toDecimal(),
        argOf(value, context),
    )
}
