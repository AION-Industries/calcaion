package com.aion.calculator.core.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * The only place a number becomes a display string.
 *
 * Any `toString`, `String.format`, or string template that formats a numeric value outside this
 * object is a defect: it would bypass grouping, the 15-digit policy, and the scientific-notation
 * threshold all at once.
 *
 * ## Two forms, one policy, and why they are two bodies
 *
 * **[format] is the engine's 15-significant-digit policy with nothing said about it, and the
 * three-argument form beside it is that same policy plus a user's two display settings.** They are
 * written as separate bodies rather than one body with two defaulted parameters, and the reason is
 * about what can be *proved* rather than about the number of lines:
 *
 * - **A single body would make the agreement untestable.** `NumberFormatterSettingsTest` asserts that
 *   the two forms are one answer at the default settings — the honest check that the settings-aware
 *   form did not quietly invent a second rounding policy. **With one body that assertion is a function
 *   compared with itself through a default**, which is the same vacuous green `SavedStateHandleStubTest`
 *   exists to warn about, and it would pass with the rounding mode set to `DOWN`.
 * - **One body would also make the notation thresholds parameters**, and they are not settings. §5's
 *   "≥ 21 or ≤ -7" is a fact about the display, and a signature carrying it would invite a caller to
 *   move it.
 *
 * **The shared parts *are* shared** — [scientific] and [group] are the same two private functions both
 * bodies call — so what is duplicated is the four lines of round-strip-classify-branch and nothing
 * else. **What that duplication buys is that the two forms can be compared, and that a change to one
 * which is not made to the other reds a test instead of shipping.**
 */
object NumberFormatter {

    /** At or above this decimal exponent the value is shown in scientific notation. */
    const val SCI_UPPER_EXPONENT = 21

    /** At or below this decimal exponent the value is shown in scientific notation. */
    const val SCI_LOWER_EXPONENT = -7

    /**
     * **The most significant digits any display setting may ask for, and it is [ENGINE_CONTEXT]'s own
     * precision rather than a number written here twice.**
     *
     * **§5's policy table says "Significant digits | 15", and the arithmetic policy says 15, and
     * those are two statements about one limit.** Deriving one from the other means a future change to
     * [ENGINE_CONTEXT]'s precision moves the display ceiling with it instead of leaving a settings
     * range that can ask the display for digits the arithmetic never computed — which is exactly what
     * an `Int` precision on a `Double`-backed transcendental would produce.
     *
     * **`val` and not `const val` because [ENGINE_CONTEXT] is a `val`**, which is the same reason the
     * two notation thresholds above are `const` and this is not: one is a literal in this file and the
     * other is read out of another.
     */
    val MAX_DISPLAY_DIGITS: Int = ENGINE_CONTEXT.precision

    fun format(value: BigDecimal): String {
        val trimmed = value.round(ENGINE_CONTEXT).stripTrailingZeros()
        val exponent = trimmed.precision().toLong() - trimmed.scale().toLong() - 1L

        return if (exponent >= SCI_UPPER_EXPONENT || exponent <= SCI_LOWER_EXPONENT) {
            scientific(trimmed, exponent)
        } else {
            group(trimmed.toPlainString())
        }
    }

    /**
     * The value-form (Phase 3): whatever the engine produced, drawn through the same policy.
     *
     * **A `Scalar` answers exactly what [format] above would** — delegated, not re-derived, so the
     * two forms cannot drift and the settings tests keep proving they agree.
     *
     * **A `Complex` is drawn as the user types it (spec D1): `3 + 4*i`**, sign flipped to ` - ` for
     * a negative imaginary part, a zero part dropped (`4*i`, and `i*i` draws as `-1`), and each
     * surviving part through the same [format] a scalar gets — grouping, fifteen digits, and the
     * scientific thresholds all inherited rather than second-guessed. **The output is valid input
     * grammar**, because the string is built from the tokens the parser already accepts — `3 - 4*i`
     * pasted back into the expression bar re-parses and re-evaluates to the same value, which is
     * the D10 round-trip property and the reason the separator between the parts is ` + `/` - `
     * and not a comma or a `+` without spaces.
     *
     * **A `Matrix` mirrors its own input grammar: `[[1, 2], [3, 4]]` (D10)** — every cell through
     * the same policy with two exceptions the round-trip forces, and both are the grammar's fault
     * rather than the policy's taste: **cells are not grouped** (`1,234` in a cell would put a row
     * separator inside a number), and **cells switch to scientific earlier** — at
     * [MATRIX_SCI_UPPER_EXPONENT]/[MATRIX_SCI_LOWER_EXPONENT] rather than 21/−7 — because a
     * 12×12 result has 144 cells and the display budget is one result line (§10.1). The formatted
     * matrix is a valid expression, pinned by the same round-trip test as the complex form.
     *
     * **This one-argument form and the three-argument form beside it are two bodies, for the same
     * reason the two scalar forms are**: a single body with defaults would make "they agree at the
     * default settings" a function compared with itself, which is the vacuous green
     * `NumberFormatterSettingsTest` exists to refuse. **What the two share is the *composition*** —
     * [composeComplex] and [composeMatrix] take the per-number render as a parameter — so the part
     * that can drift silently is written once and each body supplies only its own render. The
     * agreement itself is asserted, not inherited.
     */
    fun format(value: Value): String = when (value) {
        is Value.Scalar -> format(value.value)
        is Value.Complex -> composeComplex(value, ::format)
        is Value.Matrix -> composeMatrix(value, ::cell)
    }

    /**
     * The same value-form under a user's display settings — `format(BigDecimal, …)` extended to
     * the siblings, for the caller `:app`'s `DisplayForm` and no other.
     *
     * **A `Scalar` delegates to the scalar settings form.** A `Complex` draws each surviving part
     * through it, so precision and exact mode trim the parts and never the composition. **A
     * `Matrix` draws each cell through the settings round and keeps its own two grammar-forced
     * exceptions** — ungrouped, and the matrix thresholds — so a settings change can neither
     * introduce a comma into a cell nor push a 144-cell row past the display budget. **The same
     * `1..MAX_DISPLAY_DIGITS` refusal applies**, unchanged, for the reason the scalar form gives.
     */
    fun format(value: Value, significantDigits: Int, exact: Boolean): String {
        require(significantDigits in 1..MAX_DISPLAY_DIGITS) {
            "significantDigits must be 1..$MAX_DISPLAY_DIGITS, the engine's own arithmetic precision, " +
                "but was $significantDigits"
        }
        return when (value) {
            is Value.Scalar -> format(value.value, significantDigits, exact)
            is Value.Complex -> composeComplex(value) { format(it, significantDigits, exact) }
            is Value.Matrix -> composeMatrix(value) { cell(it, significantDigits, exact) }
        }
    }

    /**
     * The complex composition, written once and shared by both forms: `re ± im*i`, the zero and
     * unit cases named, every part handed to [render].
     *
     * **Public, not private, and the caller that made it so is `:app`'s `DisplayForm`** — Kotlin's
     * `internal` is module-scoped, and the binary-noise floor is that *module's* policy, so it
     * reuses this composition across the module edge rather than re-implementing it: a second copy
     * of the `±`/zero/unit rules is exactly the drift the shared-body argument exists to prevent.
     * **A named caller per cross-phase rule 3**, and both names are in `DisplayForm.kt`.
     */
    fun composeComplex(value: Value.Complex, render: (BigDecimal) -> String): String {
        val realPart = render(value.re)
        // A modulus of one writes `i` and not `1*i` — the same name the user types, and a
        // string that still parses back (the D10 round-trip) because `i` is a constant.
        val magnitude = value.im.abs()
        val unit = if (magnitude.compareTo(BigDecimal.ONE) == 0) "i" else "${render(magnitude)}*i"
        return when {
            value.im.signum() == 0 -> realPart
            value.re.signum() == 0 && value.im.signum() < 0 -> "-$unit"
            value.re.signum() == 0 -> unit
            else -> realPart + (if (value.im.signum() < 0) " - " else " + ") + unit
        }
    }

    /**
     * The matrix composition: rows as `[a, b]`, joined `, `, wrapped `[[…]…]`, cells to [render].
     * Public for the same reason [composeComplex] is — one composition, every render policy.
     */
    fun composeMatrix(value: Value.Matrix, render: (BigDecimal) -> String): String {
        val rows = (0 until value.rows).joinToString(", ") { r ->
            "[" + (0 until value.cols).joinToString(", ") { c -> render(value.cells[r * value.cols + c]) } + "]"
        }
        return "[$rows]"
    }

    /**
     * At or above this decimal exponent a *matrix cell* is shown in scientific notation (§10.1).
     * Far lower than the scalar 21, because a matrix holds up to 144 cells on one result line and
     * a row of fifteen-digit grouped integers does not fit anywhere — a row of ≤ 9-digit cells
     * grouped does.
     */
    const val MATRIX_SCI_UPPER_EXPONENT = 9

    /** At or below this decimal exponent a matrix cell is shown in scientific notation. */
    const val MATRIX_SCI_LOWER_EXPONENT = -4

    /**
     * One cell: the same round-strip-classify shape [format] uses, with the matrix thresholds and
     * **no grouping** — the round-trip forbids a comma inside a cell, and `scientific`'s output
     * (`1.5E9`) re-lexes because [Tokenizer]'s number scan accepts an `e`/`E` exponent.
     */
    private fun cell(value: BigDecimal): String {
        val trimmed = value.round(ENGINE_CONTEXT).stripTrailingZeros()
        val exponent = trimmed.precision().toLong() - trimmed.scale().toLong() - 1L
        return if (exponent >= MATRIX_SCI_UPPER_EXPONENT || exponent <= MATRIX_SCI_LOWER_EXPONENT) {
            scientific(trimmed, exponent)
        } else {
            trimmed.toPlainString()
        }
    }

    /**
     * The same cell under a user's display settings: the settings round replaces
     * [ENGINE_CONTEXT]'s and **the matrix thresholds are kept** — a settings change moves how many
     * digits a cell shows, never whether the row fits the display budget.
     */
    private fun cell(value: BigDecimal, significantDigits: Int, exact: Boolean): String {
        val trimmed = if (exact) {
            value.stripTrailingZeros()
        } else {
            value.round(MathContext(significantDigits, RoundingMode.HALF_UP)).stripTrailingZeros()
        }
        val exponent = trimmed.precision().toLong() - trimmed.scale().toLong() - 1L
        return if (exponent >= MATRIX_SCI_UPPER_EXPONENT || exponent <= MATRIX_SCI_LOWER_EXPONENT) {
            scientific(trimmed, exponent)
        } else {
            trimmed.toPlainString()
        }
    }

    /**
     * The same rendering under a user's display settings, and the form §3.7's `precision` and
     * `exact mode` reach.
     *
     * **[significantDigits] is a count of significant digits, not of decimal places**, and the
     * distinction is load-bearing rather than cosmetic: trimming `1/3` to two decimal places gives
     * `0.33` while trimming `1234567.5` to two *significant* digits gives `1,200,000`. One is a
     * question about where the decimal point falls and the other is a question about how much of the
     * number is shown, and only the second is what "precision" means to someone setting it.
     *
     * **[exact] means no trimming at all, and it is a separate setting rather than a large value of
     * [significantDigits] because it is a different question.** It is also the one thing allowed to
     * exceed [MAX_DISPLAY_DIGITS], which is the point: the engine registers `pi` at thirty-five decimal
     * places deliberately and `square`/`cube` multiply with no context at all, so there are values the
     * engine carries more of than the fifteen digits the policy publishes — and a display policy that
     * rounds `square(1.000000000000001)` to `1` needs somewhere to be told that is not the whole
     * answer. **When [exact] is true the two arguments are not composed: [significantDigits] has no
     * effect.**
     *
     * **Those two function names and not the operation, and the scoping is load-bearing rather than
     * pedantic.** `Ops.SQUARED`, `Ops.CUBED` and `Ops.CARET` all apply `ENGINE_CONTEXT` inside
     * [Evaluator], so the postfix `x²` and `x³` and the infix `x^2` are rounded *before this object ever
     * sees the value* — there are no digits left here for [exact] to reveal, and
     * `1.000000000000001²` is still `1` with exact mode on. **"Exact mode shows every digit the engine
     * carried" is true and reads as though it were true of every spelling**; for those three the
     * distinction is invisible at the display edge and exists only at the engine boundary, which is why
     * [EngineContextTest] asserts the raw value and not the string a user would be shown. `pi` and the
     * literal forms are the two cases this setting is really for, and they are the two the example above
     * names.
     *
     * **The rounding happens before the notation is chosen, and the two settings-aware tests that cross
     * the thresholds exist because that ordering is observable.** `9.9999999999999e20` is plain at 15
     * digits (`999,999,999,999,990,000,000`, decimal exponent 19) and scientific at five (`1E21`,
     * exponent 21), because the leading digit rounded up. A form that classified first and trimmed
     * after would disagree with [format] on exactly those values.
     *
     * **A [significantDigits] outside `1..MAX_DISPLAY_DIGITS` is refused rather than clamped.** A clamp
     * would hand back a string for a setting nobody asked for, silently, which is a display disagreeing
     * with a control the user can see. **The refusal arrives at the line that caused it.**
     */
    fun format(value: BigDecimal, significantDigits: Int, exact: Boolean): String {
        require(significantDigits in 1..MAX_DISPLAY_DIGITS) {
            "significantDigits must be 1..$MAX_DISPLAY_DIGITS, the engine's own arithmetic precision, " +
                "but was $significantDigits"
        }
        val trimmed = if (exact) {
            value.stripTrailingZeros()
        } else {
            value.round(MathContext(significantDigits, RoundingMode.HALF_UP)).stripTrailingZeros()
        }
        // `Long` throughout, for the reason `scientific` carries the long way round.
        val exponent = trimmed.precision().toLong() - trimmed.scale().toLong() - 1L

        return if (exponent >= SCI_UPPER_EXPONENT || exponent <= SCI_LOWER_EXPONENT) {
            scientific(trimmed, exponent)
        } else {
            group(trimmed.toPlainString())
        }
    }

    /**
     * Renders `mantissa E exponent`, prefixed by `-` when [trimmed] is negative.
     *
     * The mantissa is the significant digits of [trimmed] and nothing else. A `BigDecimal` is
     * `unscaled x 10^-scale`, and [trimmed] has already been rounded to [ENGINE_CONTEXT], so its
     * `unscaledValue` *is* the significand the exponent already indexes: the decimal point belongs
     * after its first digit, and no further rounding is due. That makes this branch shorter than the
     * one that used to rearrange the value with [BigDecimal.movePointLeft] and read the digits back
     * off, and it is also the only branch that can be right for *every* value the engine can return.
     *
     * `movePointLeft` takes an `Int` and derives a new `scale` by subtraction, so it cannot express
     * the exponent of a value whose scale is `Int.MIN_VALUE` — the literal `1e2147483648` is one,
     * it is a perfectly valid `BigDecimal`, and it reached this function as a finished result. The
     * exponent is therefore carried as a [Long] throughout and is never handed to an `Int` API. The
     * magnitude is measured before the sign is reapplied, because `unscaledValue` on a negative value
     * carries its `-` into the digit string, and a one-digit mantissa would then read as two digits
     * and split as `-.1E21`.
     */
    private fun scientific(trimmed: BigDecimal, exponent: Long): String {
        val negative = trimmed.signum() < 0
        val digits = trimmed.abs().unscaledValue().toString()

        val mantissa = if (digits.length <= 1) {
            digits
        } else {
            "${digits[0]}.${digits.substring(1)}"
        }
        return (if (negative) "-" else "") + "${mantissa}E$exponent"
    }

    /** Inserts `,` every three digits from the right of the integer part. */
    private fun group(plain: String): String {
        val negative = plain.startsWith("-")
        val digits = if (negative) plain.substring(1) else plain
        val point = digits.indexOf('.')
        val integerPart = if (point < 0) digits else digits.substring(0, point)
        val fraction = if (point < 0) "" else digits.substring(point)

        val grouped = integerPart
            .reversed()
            .chunked(3)
            .joinToString(",")
            .reversed()

        return (if (negative) "-" else "") + grouped + fraction
    }
}
