package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertTrue

/**
 * Two assertions the conversion tests need, and both exist because `BigDecimal`'s own `equals` is the
 * wrong tool for this module.
 *
 * ## `BigDecimal.equals` compares **scale as well as value**
 *
 * **`BigDecimal("0.3048") != BigDecimal("0.30480")`**, and neither is a different number. Every
 * "exactly" assertion in §12.1 — `1 ft = 0.3048 m`, `1 gal (US) = 231 in³`, `1 mi = 1609.344 m` — is a
 * claim that no digit was lost, and `assertEquals` on two `BigDecimal`s tests a claim that is *false*:
 * it would fail on `0.30480` and pass on nothing else. **[compareTo] is the comparison that says what
 * these assertions mean**, and this helper is a named one so that no test in the suite reaches for
 * `assertEquals` on a `BigDecimal` and quietly inherits a scale check it did not ask for.
 *
 * ## Unwrapping a `Result<Value>` says *why* it was empty
 *
 * **`Result<Value>` has exactly one failure channel and `errorOrNull` is the only way to read it**, so an
 * unwrap that discarded the error would leave a failure reported as "the value was null" — which is the
 * vacuous green this project refuses more often than any other. The message here names the operation and
 * the engine's own English, so a failure says `1 gal (US) to in³: the conversion failed with Division by
 * zero` rather than a bare `AssertionError`.
 */
internal fun assertExactly(expected: String, actual: BigDecimal, what: String) {
    val want = BigDecimal(expected)
    assertTrue(
        "$what: expected $expected exactly, but the engine answered ${actual.toPlainString()}. A conversion " +
            "is compared this way because BigDecimal.equals also compares scale, and 0.3048 and 0.30480 are " +
            "the same number - a test using assertEquals here would be asserting that no trailing zero was " +
            "ever produced, which is not what 'exactly' means in this module.",
        want.compareTo(actual) == 0,
    )
}

/**
 * The number a successful conversion produced, **or a failure naming the conversion and the engine's own
 * reason there is not one.**
 *
 * **`Value.Scalar` is cast rather than pattern-matched into a failure because a `Value` that is not a
 * scalar cannot exist today** — the sealed hierarchy has one case — and because the interesting failure
 * here is the *conversion's*, which arrives through [errorOrNull] as an [ExpressionError].
 */
internal fun Result<Value>.decimal(what: String): BigDecimal {
    val failure = exceptionOrNull()
    if (failure != null) {
        throw AssertionError("$what: the conversion failed, and ${errorOrNull()?.message ?: failure} is why")
    }
    val value = getOrNull()
    if (value !is Value.Scalar) {
        throw AssertionError("$what: the conversion answered $value, which is not a Scalar")
    }
    return value.value
}