package com.aion.calculator.core.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * The module's **arithmetic** policy, and the only `MathContext` allowed in `:core:engine`.
 *
 * Every division, every power, and every rounding to a display precision goes through this one
 * value, so one question has one answer no matter which operation the engine reaches it through. It
 * lives in its own file because it is not a display concern: [NumberFormatter] only *reads* it, and
 * the evaluator needs it for each operation it performs.
 *
 * **The "no matter which call site" claim has exactly two exceptions, and they are deliberate.**
 * `square(x)` and `cube(x)` multiply with no context at all, because a product of exact decimals is
 * exact and rounding one would only lose digits. Their answers are therefore *more* precise than
 * [ENGINE_CONTEXT]'s, never differently rounded, and the bodies say so at the site — so "one question,
 * one answer" is a claim about rounding, not about the number of digits a value happens to carry.
 * Applying the context there is a later decision, and it is recorded there rather than made here. The
 * exception is to those two *spellings* rather than to the operation — the postfix `x²` / `x³` and the
 * infix `x^2` all reduce through [ENGINE_CONTEXT] as [Ops.SQUARED], [Ops.CUBED] and [Ops.CARET] — so
 * `square(1.000000000000001)` carries thirty-one digits where `1.000000000000001²` carries fifteen.
 *
 * Transcendental functions are computed in `Double` and widened back through [toDecimal], so
 * results are correct to roughly 15 significant digits. That limit is a deliberate, documented
 * trade-off, not an accident.
 */
val ENGINE_CONTEXT: MathContext = MathContext(15, RoundingMode.HALF_UP)

/**
 * The single widening point from `Double` to [BigDecimal].
 *
 * Every `Math.*` result passes through here, so the engine has exactly one place where a
 * binary float becomes an exact decimal and exactly one place where the 15-digit limit of
 * [ENGINE_CONTEXT] is applied. It lives here, beside the context it feeds, because it is
 * **arithmetic** policy rather than display policy: [NumberFormatter] only reads [ENGINE_CONTEXT],
 * it never widens a number.
 *
 * NaN and the infinities throw [ExpressionError.NotFinite] rather than being returned, because
 * neither can exist in a [BigDecimal] — there is no encoding to hand back, and a non-finite result
 * is a domain failure the caller has to be told about, not a value to format.
 */
internal fun Double.toDecimal(): BigDecimal =
    if (isNaN() || isInfinite()) throw EngineException(ExpressionError.NotFinite)
    else BigDecimal.valueOf(this)

/**
 * The relative bound a conversion's answer is asserted within, and **the one number in this module that
 * is deliberately not a rounding mode.**
 *
 * ## Why it is *relative*, and an absolute `1e-12` is the wrong answer
 *
 * **The rounding floor of [ENGINE_CONTEXT]'s fifteen significant digits is roughly 5 × 10⁻¹⁶
 * *relative* per operation**, and a conversion is three operations — a divide, a multiply and a
 * subtract — so it accumulates to about 1.5 × 10⁻¹⁵ relative. **An *absolute* tolerance is measured
 * against the magnitude of the intermediates, and Temperature's intermediates reach 491.67**, where a
 * single fifteen-digit rounding is already ≈5 × 10⁻¹³ absolute. An absolute `1e-12` therefore leaves
 * under 2× headroom on `0 °C = 32 °F`: it would pass today and fail on a factor change nobody made.
 *
 * **[approximately] scales the bound by the magnitude being compared, so the headroom is the same
 * 1.5 × 10⁻¹⁵-to-1e-12 ratio at every magnitude** — which is the property an absolute tolerance lacks
 * outright. It also separates two failure modes that are twelve orders of magnitude apart: ≈660× above
 * the rounding floor, and ≈10¹² below a wrong factor, which is typically off by 10¹ or 10⁶.
 *
 * ## It lives beside [ENGINE_CONTEXT] rather than in the conversion file, and that is the argument
 *
 * **A tolerance written into each test is the magic-number sin; one constant beside the context it
 * describes is not.** The bound exists *because* of [ENGINE_CONTEXT]'s fifteen digits, it moves if they
 * move, and a reader who wants to know why a conversion's answer is allowed to differ from a hand-computed
 * one needs to see both numbers in the same place. **[approximately] is public because the engine's own
 * round-trip tests read it and a `:app` test will need it too** — cross-phase rule 3 asks for a named
 * caller and the round-trip suite is one.
 *
 * **Correction of record:** an earlier draft of the design spec's §5.1 said an absolute `1e-12` gives
 * "three orders of magnitude" of headroom over a 3e-15 floor. 1e-12 / 3e-15 is about 330×, which is two
 * and a half orders — and the absolute form has the worse problem described above regardless.
 */
val CONVERSION_TOLERANCE: BigDecimal = BigDecimal("1e-12")

/**
 * Whether this value and [other] agree to within [CONVERSION_TOLERANCE] **relative to their magnitude**.
 *
 * **The `maxOf(…, BigDecimal.ONE)` floor is what makes a comparison against zero usable**, and it is not
 * cosmetic: without it the bound for `0` against `1e-13` would be `0 × 1e-12 = 0`, so the assertion
 * would demand *bitwise* equality for any value at or near zero — which is exactly where a round trip is
 * most likely to land (`x = 0` is in the test matrix, and so is `0 °C`, whose intermediates are 273.15).
 * With the floor, a comparison at or below 1 uses an absolute `1e-12` and above 1 a relative one.
 *
 * **The bound is one multiply rather than a division, and that is why it is not `abs(this/other − 1)`.**
 * `BigDecimal` has no `hypot` and a division would need its own context to be exact; scaling the tolerance
 * by the magnitude keeps the whole comparison in exact decimal arithmetic with no rounding of the bound
 * itself.
 */
fun BigDecimal.approximately(other: BigDecimal): Boolean {
    val magnitude = maxOf(abs(), other.abs())
    val scale = if (magnitude > BigDecimal.ONE) magnitude else BigDecimal.ONE
    return subtract(other).abs() <= CONVERSION_TOLERANCE.multiply(scale)
}
