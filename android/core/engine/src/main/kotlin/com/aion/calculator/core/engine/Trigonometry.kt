package com.aion.calculator.core.engine

import java.math.BigDecimal
import kotlin.math.abs

/** `π/2`, which is where the pole of `tan` and `sec` sits inside one turn. */
private val QUARTER_TURN: Double = Math.PI / 2.0

/**
 * How close to a pole the radians path has to be before it calls one, in radians.
 *
 * A `Double` on purpose: this is a tolerance *against floating-point trigonometry*, and a
 * [BigDecimal] threshold would be a lie about what is being compared. It is compared against
 * `Poles.poleWhenReduced`, the enum's third component, which is where the comparison happens.
 */
private const val RADIANS_TOLERANCE = 1e-9

/**
 * Where the four pole-bound trigonometric functions are undefined.
 *
 * A **pole** is an argument where a function is not large but *undefined*: `tan(90°)` has no value at
 * all, and the only thing standing between that fact and the user is what `java.lang.Math` returns for
 * a rounding error. It returns `6.12E-17` for the cosine of ninety degrees, so `tan(90)` computed the
 * ordinary way is `1.633123935319537E16` — a grouped integer, `16,331,239,353,195,400`, with an
 * exponent low enough that nothing flags it and a magnitude that looks like an answer. `sec(90)` is
 * the same number and `csc(180)` is half of it. That is the class of defect this project treats as the
 * worst one: output that is confidently wrong rather than absent, from an expression seven characters
 * long. `cot(0)` and `csc(0)` were the only two already reporting an error, and only because
 * `1.0 / 0.0` is an infinity that [toDecimal] refuses — the right answer for the wrong reason, and
 * "undefined" is the right reason.
 */
internal enum class Poles(
    private val offsetDegrees: BigDecimal,
    private val degreesReason: String,
    private val poleWhenReduced: (Double) -> Boolean,
) {

    /**
     * `tan` and `sec`, undefined 90° past every multiple of 180°.
     *
     * **90 past the turn, not every 90°.** Both readings look like "a multiple of ninety" and one of
     * them is wrong: `sec(0)` is 1 and `tan(180)` is 0, and `FunctionRegistryTest` pins `sec(0)`. The
     * pole is the *odd* multiple of ninety — `tan(90)`, `tan(270)`, `sec(450)` — and not the even ones,
     * which is the same distinction, in the other direction, that keeps `cot(90) = 0` out of `cot`'s list.
     */
    QUARTER_PAST_A_TURN(
        BigDecimal(90),
        "an argument that is an odd multiple of 90 degrees",
        { reduced -> abs(abs(reduced) - QUARTER_TURN) < RADIANS_TOLERANCE },
    ),

    /** `cot` and `csc`, undefined at every multiple of 180°, so at the origin of the reduction. */
    EACH_TURN(
        BigDecimal.ZERO,
        "an argument that is a multiple of 180 degrees",
        { reduced -> abs(reduced) < RADIANS_TOLERANCE },
    ),
    ;

    /**
     * Refuses [argument] when it is at one of this function's poles, and answers otherwise.
     *
     * The error is [ExpressionError.Domain] and not a non-finite result, because `tan(90°)` is
     * *undefined* rather than too large, and [ExpressionError.Domain] is already the module's shape
     * for "this function is undefined here" — the same one `sqrt(-1)` and `acosh(0.5)` use.
     */
    fun refuse(name: String, argument: BigDecimal, context: EvalContext) {
        val atPole = if (context.angleMode == AngleMode.DEGREES) {
            isPoleInDegrees(argument, offsetDegrees, TURN)
        } else {
            // `IEEEremainder` reduces to within one turn *exactly*; comparing the result against π/2 is
            // what cannot be exact, and that is what the tolerance is for. See the KDoc above.
            poleWhenReduced(Math.IEEEremainder(toAngle(argument, context), Math.PI))
        }
        if (atPole) throw EngineException(ExpressionError.Domain(name, reason(context.angleMode)))
    }

    /**
     * Why the function refused, in the unit the argument was typed in.
     *
     * Two strings because one would have to be a lie in the other mode: the degrees test is arithmetic
     * and can name the exact figure, while the radians test is a tolerance and can only report that
     * the argument is at a pole to within it. Each degrees string sits beside the number it describes.
     */
    private fun reason(mode: AngleMode): String = when (mode) {
        AngleMode.DEGREES -> degreesReason
        AngleMode.RADIANS -> "an argument within 1e-9 radians of a pole"
    }
}

/**
 * Wraps a trigonometric body so an argument at one of its poles is refused *before* the function is
 * asked for a value, and the body is reached only for an argument where it has one.
 */
internal fun atPoles(
    name: String,
    poles: Poles,
    context: EvalContext,
    body: (Double) -> Double,
): (BigDecimal) -> BigDecimal = { argument ->
    poles.refuse(name, argument, context)
    body(toAngle(argument, context)).toDecimal()
}

/**
 * Whether [degrees] sits at a pole, decided by arithmetic on the angle and by nothing else.
 *
 * **Exactness is the point.** A tolerance loose enough to catch `tan(90)` also fires on `tan(89.9)`,
 * which is 572.9572133542877… and perfectly well defined — one wrong answer traded for another. So
 * nothing here compares a function value, or an angle, against a threshold: the argument is shifted by
 * its family's offset and the test is whether the remainder of dividing by a turn is zero, which is a
 * fact about the number rather than about the floating-point trigonometry of it. `tan(45)`, `cot(45)`,
 * `sec(0)` and `csc(90)` are at none of those offsets, which is why they are untouched.
 *
 * The guards, cheapest first, and each one is also what keeps the next from being a hang:
 *
 * 1. [width] bounds the **argument**, and it is read *before* the shift rather than after it. That
 *    ordering is the whole of the fix, and it is not cosmetic: a `BigDecimal` subtraction is not a
 *    field read. `degrees.subtract(90)` on `1e-64000000` — *one* significant digit, a scale of
 *    sixty-four million — has to realign the scales and write out sixty-four million digits, and it
 *    measured **36 seconds** here against a bound of a thousand. Read after the shift, the bound was a
 *    check that was also the thing deciding whether to happen, which is the exact defect
 *    [DecimalMath.requireNarrow] exists to prevent, one line lower down in this same function. It cost
 *    nothing before it was written, because `toDouble` underflowed the argument to `0.0` and
 *    `Math.tan(0.0)` is `0`. Beyond the bound the question is not asked, which is honest rather than
 *    complete: such an angle is either an infinity at [toDecimal] or astronomically past the last
 *    pole, and a thousand decimal places is far past anything that can be typed.
 * 2. A pole in degrees is a whole number of degrees, so a fractional argument cannot be one. That test
 *    is `stripTrailingZeros`, which never writes digits out. It is not free, though: measured at the
 *    bound it is under a microsecond on a 1000-digit value with no trailing zeros and 774 µs on one
 *    that is a `9` followed by a thousand of them, where it has to divide them away.
 * 3. The remainder, on a value narrow enough for it to be instant: 323 µs measured on a 1000-digit
 *    integer, where the division by 180 genuinely runs over every digit. **The cost this function
 *    pays is at 1, not here** — `remainder` divides a narrow value by a narrow divisor, whereas the
 *    shift above divides by `10^scale`, which means *building* the divisor, and the building is the
 *    cost. Both are cheap at the bound, 323 µs and 1 µs, because a thousand digits is not many; the
 *    difference is only visible past it, at sixty-four million places, where the shift is 36 seconds
 *    and the bound is what stops it getting there.
 * 4. The width bound again, on the shifted value. Given 1 and 2 this is unreachable — 2 has already
 *    returned for any argument that is not a whole number of degrees, and 1 has already refused every
 *    wide one — and it is kept because the one recorded defect in this function is a bound stated in
 *    the wrong place. A redundant read of two `Int` fields is cheaper than a second occurrence of that
 *    mistake, and the redundancy is the reason to notice the first one.
 *
 * Reading the bound on `degrees` rather than on `shifted` cannot change an answer, and the reason is
 * small enough to state outright. Whenever 2 lets the question through both values are whole numbers,
 * and a whole number's width is its digit count; subtracting ninety from a whole number of *d* digits
 * leaves at most *d*, because the subtraction borrows. The one case where the shift makes the value
 * *wider* is a single-digit argument below ninety, where the result is two digits — and two is nowhere
 * near a thousand. So an argument the bound admits cannot shift out of it, and every answer the old
 * order reached is one the new order reaches. `TrigonometryTest` pins that at the exact edge, one
 * digit either side of the bound.
 */
private fun isPoleInDegrees(degrees: BigDecimal, offset: BigDecimal, period: BigDecimal): Boolean {
    if (degrees.width() > DecimalMath.MAX_ARGUMENT_WIDTH) return false
    val shifted = if (offset.signum() == 0) degrees else degrees.subtract(offset)
    return when {
        shifted.stripTrailingZeros().scale() > 0 -> false
        shifted.width() > DecimalMath.MAX_ARGUMENT_WIDTH -> false
        else -> shifted.remainder(period).signum() == 0
    }
}

/** 180°, the period both pole families share. */
private val TURN: BigDecimal = BigDecimal(180)

/** The angle in radians, which is what every `java.lang.Math` function wants. */
internal fun toAngle(value: BigDecimal, context: EvalContext): Double =
    if (context.angleMode == AngleMode.DEGREES) Math.toRadians(value.toDouble()) else value.toDouble()

/** Radians back into the engine's current unit, for the inverse trigonometric functions. */
internal fun fromAngle(radians: Double, context: EvalContext): Double =
    if (context.angleMode == AngleMode.DEGREES) Math.toDegrees(radians) else radians

/**
 * Arccotangent, in the range `[0, π]`, which [Math] does not provide.
 *
 * It has no pole: `acot` is finite everywhere, which is the other half of why it is here rather than
 * among the four [Poles] — `cot`, the function it inverts, is undefined on a whole lattice of angles
 * and `acot` maps the real line onto a single point of it.
 */
internal fun acot(x: Double): Double = Math.PI / 2.0 - Math.atan(x)
