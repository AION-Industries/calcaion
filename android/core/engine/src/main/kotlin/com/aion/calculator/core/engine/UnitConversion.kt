package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * One unit value, in terms of the base unit it is written in.
 *
 * ## Direction is the whole contract, and it is the same whichever way the numbers are stored
 *
 * **`toBase` is always a multiply and `fromBase` is always a divide**, and neither is the other's
 * inverse for an [UnitTransform.Affine] — which is exactly why both exist rather than one function and a
 * flag:
 *
 * ```
 * toBase(x, Scale(f))       = x · f
 * toBase(x, Affine(f, o))   = (x + o) · f
 * toBase(x, Reciprocal(f))  = f / x
 *
 * fromBase(b, Scale(f))       = b / f
 * fromBase(b, Affine(f, o))   = b / f - o
 * fromBase(b, Reciprocal(f))  = f / b
 * ```
 *
 * **The offset is added before the scale on the way up, and subtracted after the divide on the way
 * down** — `toBase` is `(x + o) · f`, not `(x · f) + o`. A unit's offset is expressed in *that unit's
 * own scale*, which is what makes the add come first:
 *
 * ```
 * 0 °F → (0 + 459.67) × 5/9 = 255.3722… K
 * ```
 *
 * Reading the same relationship the other way round — `°F = °C × 9/5 + 32` — puts the offset *after*
 * the scale, and the two phrasings look like they contradict each other. **They do not, because the
 * engine never converts directly.** It always routes `value → toBase(from) → base → fromBase(to)`, and
 * the apparent contradiction is an artefact of describing the user-facing shortcut rather than the
 * route the code takes. Reversing the order here would produce `0 °C = 459.67 °F` — the roadmap's
 * named risk for this phase, written out as a number.
 *
 * **An earlier draft of the design spec stated the offset rule the other way round** ("after the scale
 * going up"), which contradicted its own formula. The formula was always correct; the prose was not.
 * This paragraph is the resolution, kept because a reader who meets only the old phrasing needs to
 * know it was wrong rather than alternate.
 *
 * ## Every operation is at [ENGINE_CONTEXT], and C3 is why that is not optional
 *
 * **A `BigDecimal` operation with no context keeps every digit it can**, which would make the answer to
 * "what is `1 ft` in metres" depend on whether the caller remembered a context rather than on the
 * engine's one rounding policy. C3 says [ENGINE_CONTEXT] is the module's only `MathContext` so that one
 * question has one answer, **and the price is that a conversion's intermediates are rounded at fifteen
 * significant digits** — which is what [CONVERSION_TOLERANCE] has to allow for, and why it is *relative*
 * rather than absolute.
 *
 * ## A reciprocal of zero is a [ExpressionError.DivisionByZero], never an infinity
 *
 * **C8 applies unchanged, and it applies with more force here than anywhere else in the engine.**
 * `L/100km → km/L` at a source of `0` is genuinely unbounded, and a `BigDecimal` cannot hold the infinity
 * that `f / 0` would produce — `BigDecimal.divide` by zero throws `ArithmeticException`, which is the
 * wrong exception from the wrong layer. **So the zero is refused here, by name, as the engine's own
 * failure type**, and no screen ever sees a `0` where the answer is "no answer" or a `∞` where the answer
 * is a domain error.
 *
 * `internal` and not public because [convert] is the named entry point and cross-phase rule 3 forbids
 * engine surface with no caller: nothing outside this module converts anything. The engine's own tests
 * can still reach these two — they are in the same module — which is what lets the reciprocal-at-zero
 * contract be asserted now rather than in Batch 4 when Fuel economy finally needs it.
 */
internal fun UnitTransform.toBase(x: BigDecimal): BigDecimal = when (this) {
    is UnitTransform.Scale -> x.multiply(factor, ENGINE_CONTEXT)
    is UnitTransform.Affine -> x.add(offset, ENGINE_CONTEXT).multiply(factor, ENGINE_CONTEXT)
    is UnitTransform.Reciprocal -> {
        if (x.signum() == 0) throw EngineException(ExpressionError.DivisionByZero)
        factor.divide(x, ENGINE_CONTEXT)
    }
}

/** [UnitTransform.toBase] read backwards. See that function for the whole contract. */
internal fun UnitTransform.fromBase(b: BigDecimal): BigDecimal = when (this) {
    is UnitTransform.Scale -> b.divide(factor, ENGINE_CONTEXT)
    is UnitTransform.Affine -> b.divide(factor, ENGINE_CONTEXT).subtract(offset, ENGINE_CONTEXT)
    is UnitTransform.Reciprocal -> {
        if (b.signum() == 0) throw EngineException(ExpressionError.DivisionByZero)
        factor.divide(b, ENGINE_CONTEXT)
    }
}

/**
 * Converts [value] from one unit to another, and **is the whole of the engine's conversion surface.**
 *
 * ## Why this is a named entry point and not `evaluate("value * factor")`
 *
 * **That is decision D4, and each of its three costs is a contract this project already holds.**
 *
 * - **A `BigDecimal` → `String` → `BigDecimal` round trip per conversion.** The value the user typed
 *   would be re-serialised and re-parsed on every keystroke, for every one of a category's units.
 * - **It would put conversion behind C4.** C4 says the tokenizer is the only text→number path and accepts
 *   only `.` as a decimal separator — and a locale decimal separator reaching that tokenizer is the
 *   WinForms `double.TryParse("1.5", de-DE) → 15` defect this project exists to not reproduce. **There is
 *   no text in this function at all**, which is a stronger statement than "the text happens to be right
 *   today": a value cannot be misparsed here because it is never parsed.
 * - **It would mis-type a unit overflow as [ExpressionError.Syntax].** A conversion between categories
 *   is [ExpressionError.UnitMismatch] with the two symbols named, not "expected a value at position 0".
 *
 * ## The route is through the base unit, and it always is
 *
 * **`value → toBase(from) → base → fromBase(to) → result`**, in that order and through both transforms
 * even when `from` *is* the base. **Routing a base-to-base conversion through itself is deliberate: it
 * means "the base unit" is the only arithmetic in this function, and there is no special case that could
 * disagree with it.** The special case that *would* be tempting — return [value] unchanged when
 * `from === to` — is deliberately absent: it would make the identity transform a second answer to the
 * same question, and at fifteen digits `b / 1` is exact anyway, so it would buy nothing.
 *
 * ## It never throws, and it never builds a string
 *
 * **C1 holds without exception here.** The only two failures reachable are [EngineException]s from the
 * two transform functions above — [ExpressionError.DivisionByZero] and, in the unreachable case of a
 * `Reciprocal` whose factor is zero, `ArithmeticException` — and both are caught and returned as a failed
 * [Result]. **The caller reads the engine's own error type back with [errorOrNull], exactly as it reads
 * a parse failure**, so a screen has one error path rather than two.
 *
 * ## A conversion is only defined within one category, and this is where that is decided
 *
 * **[UnitCategory] identity is the test, not unit-symbol arithmetic.** `metres → litres` has a perfectly
 * good number behind it (`1 m³ = 1000 L`) and it is meaningless: length and volume are different
 * quantities and the road's sign says so. **So both units must belong to the same category, and a unit
 * that belongs to none has no defined conversion at all** — which is how §11's "unknown unit symbol is
 * unrepresentable" arrives as a runtime answer rather than as a claim.
 *
 * ## It is an extension on [Engine] for the same reason [bind] is
 *
 * **The engine's public surface is decided in `Engine.kt` and it is one file's worth of decisions**, and
 * this function takes the receiver so that the surface reads as *"an `Engine` evaluates expressions and
 * converts units"* rather than as a free function that happens to live next to one. **It reads no state
 * from the receiver today** — conversion is pure arithmetic and needs no [EvalContext] — and that is
 * recorded rather than left implicit: if a future category needed the angle mode, the receiver is where
 * the write would go, and it would not be a signature change.
 */
fun Engine.convert(value: BigDecimal, from: Unit, to: Unit): Result<Value> {
    val category = UnitCatalog.categoryOf(from)
    if (category == null || category != UnitCatalog.categoryOf(to)) {
        // **`from`'s own category name, or its own unit name when `from` belongs to no category at
        // all.** A hand-built unit that is not in the catalog can only have been built by a test or by a
        // future batch that forgot to register its table, and in that case there is no category to name
        // — so the message names the unit the caller asked to convert *from*, which is the one it can
        // still say something certainly true about.
        return Result.failure(
            EngineException(ExpressionError.UnitMismatch(category?.name ?: from.name, from.symbol, to.symbol)),
        )
    }
    return try {
        val base = from.transform.toBase(value)
        Result.success(Value.Scalar(to.transform.fromBase(base)))
    } catch (failure: EngineException) {
        Result.failure(failure)
    }
}