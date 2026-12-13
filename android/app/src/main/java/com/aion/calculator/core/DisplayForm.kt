package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.Value
import java.math.BigDecimal

/**
 * The one place a value becomes a string for a person to read, and the noise floor underneath it.
 *
 * ## What this is for, which is a defect a person reported against a device
 *
 * **A measured `sin(30)` read `0.4999999` on a screen, and the engine was right to produce the number
 * it produced.** The chain is worth writing out because every step of it is somewhere else:
 *
 * - `Math.sin(Math.toRadians(30.0))` is the binary double `0.49999999999999994`, one ulp under a half,
 *   because `Math.toRadians(30)` is not exact. **That is correct arithmetic and not a defect.**
 * - `EngineContext.toDecimal` widens it with `BigDecimal.valueOf`, which is `Double.toString`, so the
 *   engine's own value is the *exact decimal expansion of that double*: seventeen digits, ending
 *   `...994`. `FunctionRegistryTest` pins that string, and it is the answer to "is the engine exact".
 *   **It is not.** `sin(30)` is a half, and the engine holds a double's expansion of it.
 * - So **the noise is introduced in the engine**, at the one widening point every `Math` result passes
 *   through, and not in the formatter.
 *
 * ## Why the display was clean anyway, and the one setting where it is not
 *
 * **At the published precision of fifteen digits the formatter hides all of it, and that is arithmetic
 * rather than luck.** The shortest decimal that identifies a binary64 double is at most seventeen
 * significant digits, so a double's noise lives in its last digit or two, and rounding to fifteen
 * discards exactly those. `sin(30)` reads `0.5`, `tan(45)` reads `1` and `cos(60)` reads `0.5`, which
 * is what `CalculatorCoreTest` and `GoldenTableTest` already assert.
 *
 * **The one way to ask for more digits than the engine computed is `exact = true`, and that is a
 * control on the Settings screen.** `NumberFormatter`'s three-argument form then does no rounding at
 * all, so it prints the seventeen digits, and `sin(30)` reads `0.49999999999999994` on the result line
 * while the line beside it, written by `toEditableLine`, reads `0.5`. **Two renderings of one number on
 * one screen, disagreeing, and the noisier one is the answer.** That is the defect this file fixes.
 *
 * ## The rule, and why seventeen is a fact rather than a tuning constant
 *
 * **A value carrying more than [MAX_DOUBLE_SIGNIFICANT_DIGITS] significant digits cannot have come from
 * a `Double`.** `BigDecimal.valueOf` is `Double.toString`, and the shortest round-tripping decimal of a
 * binary64 double is at most seventeen significant digits, so eighteen digits is a proof rather than a
 * heuristic. Everything the engine computes exactly is on the far side of it: `pi` at thirty-five
 * places, a `square`/`cube` product multiplied with no `MathContext` at all, a literal typed with
 * eighteen digits. **Those are left exactly as they are**, which is what keeps exact mode worth turning
 * on.
 *
 * **Everything that could be a widened double is rounded to [ENGINE_CONTEXT], the engine's own published
 * arithmetic precision, before the user's settings are applied at all.** The user's precision setting
 * still governs the width, exactly as `NumberFormatterSettingsTest` and `SettingsDisplayTest` pin, and
 * `1/3` is the case that proves the floor is a floor and not a truncation: fifteen digits in, fifteen
 * digits out, never `0.3`.
 *
 * **The cost is one number this file cannot get from anywhere else.** A literal typed with sixteen or
 * seventeen digits is indistinguishable here from a widened double, so exact mode reveals fifteen of
 * them rather than seventeen. **It is stated rather than hidden, and it is the price of not guessing
 * which of the two a value was.**
 *
 * ## What this does not touch, and each of those is a separate path someone could have broken
 *
 * - **The value.** This is a rendering, and the state holds strings: `preview` and `result` are the
 *   display's own form by definition (`CalculatorUiState.result`'s KDoc says so), and a history row is
 *   the same string, formatted once. **Nothing is rounded twice and nothing is rounded after it is
 *   stored.**
 * - **The committed line.** `toEditableLine` is a different function with a different job, because the
 *   line has to survive the tokenizer, and it already rounds with [ENGINE_CONTEXT]. **That is why the
 *   two lines agree after this change and did not before it in exact mode.**
 * - **The clipboard.** `IconAction.COPY` copies `displayExpression()`, the user's own text with its
 *   derived brackets. **No formatted result reaches the clipboard at all**, so nothing here can put a
 *   rounded number on it.
 *
 * ## Why it is a function and not a branch at the two call sites
 *
 * **[CalculatorCore] formats in exactly two places, `commit` and `recompute`, and they were two calls
 * to [NumberFormatter] that each had to remember this.** A third thing to remember at a call site is a
 * third thing a future edit can leave out, and the omission is invisible: a core that formatted one way
 * and not the other would show a committed answer and a live preview drawn by two different policies
 * with nothing on screen to say so. **One function, called twice, is the whole of the seam.**
 */
internal fun displayString(value: BigDecimal, display: DisplayPolicy): String =
    NumberFormatter.format(value.withoutBinaryNoise(), display.significantDigits, display.exact)

/**
 * The same seam extended to the engine's siblings (Phase 3, batch 5): a [Value] becomes the display's
 * own string under [display], one call for `commit` and `recompute` as before.
 *
 * **The composition is the engine's and the per-number render is this file's.**
 * `NumberFormatter.composeComplex` and `composeMatrix` take the render as a parameter precisely so a
 * second policy can reuse the shapes without re-writing the `±`/zero/unit rules — a second copy of
 * those is the drift the shared-body argument exists to prevent. **What this policy adds over the
 * engine's own settings-aware form is the binary-noise floor**, applied per number: every part of a
 * complex value and every cell of a matrix could be a widened `Double`, and `exp(i*pi)`'s imaginary
 * part is exactly the value `sin(30)`'s noise argument was about.
 *
 * **A matrix cell keeps the engine's own two grammar-forced exceptions** — ungrouped, and the
 * [NumberFormatter.MATRIX_SCI_UPPER_EXPONENT]/lower thresholds — because neither is a display
 * preference a setting may move: a comma inside a cell would be a row separator, and a 144-cell row
 * past the thresholds is a row that does not fit the display budget (spec §10.1).
 */
internal fun displayString(value: Value, display: DisplayPolicy): String = when (value) {
    is Value.Scalar -> displayString(value.value, display)
    is Value.Complex -> NumberFormatter.composeComplex(value) { displayString(it, display) }
    is Value.Matrix -> NumberFormatter.composeMatrix(value) { displayCell(it, display) }
}

/**
 * One matrix cell under [display]: the noise floor, the settings round, the matrix thresholds, and
 * **no grouping** — the round-trip forbids a comma inside a cell.
 */
private fun displayCell(value: BigDecimal, display: DisplayPolicy): String {
    val narrowed = value.withoutBinaryNoise()
    val trimmed = if (display.exact) {
        narrowed.stripTrailingZeros()
    } else {
        narrowed.round(java.math.MathContext(display.significantDigits, java.math.RoundingMode.HALF_UP))
            .stripTrailingZeros()
    }
    val exponent = trimmed.precision().toLong() - trimmed.scale().toLong() - 1L
    return if (
        exponent >= NumberFormatter.MATRIX_SCI_UPPER_EXPONENT ||
        exponent <= NumberFormatter.MATRIX_SCI_LOWER_EXPONENT
    ) {
        scientificFallback(trimmed)
    } else {
        trimmed.toPlainString()
    }
}

/**
 * The scientific rendering of one already-trimmed number, built in this file because the engine's
 * own is private and widening it for one caller would publish a rendering this module's settings
 * tests do not reach. **The shape is `mantissa E exponent`** — the same shape `NumberFormatter`
 * prints — and the mantissa is `precision`-driven rather than re-derived, so a trimmed
 * `1.5E10`-shaped value renders as `1.5E10` and re-lexes, which is the property the D10 round-trip
 * test holds.
 */
private fun scientificFallback(trimmed: java.math.BigDecimal): String {
    val negative = trimmed.signum() < 0
    val digits = trimmed.abs().unscaledValue().toString()
    val exponent = trimmed.precision().toLong() - trimmed.scale().toLong() - 1L
    val mantissa = if (digits.length <= 1) digits else "${digits[0]}.${digits.substring(1)}"
    return (if (negative) "-" else "") + "$mantissa" + "E$exponent"
}

/**
 * The most significant digits a value widened from a `Double` can carry, and it is a JDK guarantee
 * rather than a figure chosen here.
 *
 * **`BigDecimal.valueOf(double)` is `Double.toString`, which produces the shortest decimal that
 * uniquely identifies the value, and for a `binary64` double that is at most seventeen significant
 * digits.** So a value with eighteen is not a double's expansion whatever it looks like, and the one
 * line of arithmetic above can tell the two apart without being told which operation produced the
 * value. **A larger figure here would be a tuning constant wearing a proof's clothes**, and a smaller
 * one would round digits the engine computed exactly.
 */
private const val MAX_DOUBLE_SIGNIFICANT_DIGITS = 17

/**
 * [value] with the part of it that is a binary float's representation rather than its digits removed.
 *
 * **`precision()` and not `stripTrailingZeros().precision()`, and the order matters.** A trailing zero
 * is not a digit of information but it is counted by `precision()`, so `1.500` reports three where it
 * carries two; **reading the precision of the unstripped value can only ever overcount**, and
 * overcounting here means treating an exact decimal as a double and rounding it for nothing. Undercounting
 * is the error that would destroy digits, and this cannot produce it.
 *
 * **Rounding rather than truncating, because [ENGINE_CONTEXT] says [java.math.RoundingMode.HALF_UP] and
 * this must not be a second rounding policy.** `sin(30)` is a hair *below* a half, and a truncating
 * narrowing would leave `0.499999999999999` on screen where the answer is `0.5`.
 *
 * **A no-op on anything already at or under the engine's precision**, because `BigDecimal.round` returns
 * the value untouched when the context is at least as wide as the value. That is what leaves `1/3` at
 * fifteen digits, and it is why this function can be applied to every value rather than only to the ones
 * that look wrong.
 */
private fun BigDecimal.withoutBinaryNoise(): BigDecimal =
    if (precision() > MAX_DOUBLE_SIGNIFICANT_DIGITS) this else round(ENGINE_CONTEXT)
