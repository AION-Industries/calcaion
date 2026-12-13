package com.aion.calculator.core

import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.NumberTheoryMath
import com.aion.calculator.core.engine.Value
import com.aion.calculator.core.engine.bind
import com.aion.calculator.designsystem.components.KeySpec
import java.math.BigDecimal
import java.math.BigInteger

/** Which of the number-theory screen's two inputs the keypad is editing. */
internal enum class NumberTheoryField { A, B }

/**
 * The number-theory screen's whole state (Phase 4): two whole-number inputs as typed text, and
 * which one the keypad edits. The answers are derived on read — [NumberTheoryCore.answers] — never
 * stored, exactly as [GeometryUiState]'s figures are.
 */
internal data class NumberTheoryUiState(
    val inputA: String = "",
    val inputB: String = "",
    val focused: NumberTheoryField = NumberTheoryField.A,
)

/** What the number-theory screen can be told, and nothing else. */
internal sealed interface NumberTheoryAction {
    /** A tap on the A or B card: the keypad is aimed at that field. */
    data class FocusField(val field: NumberTheoryField) : NumberTheoryAction

    /** One digit key (`0`–`9`), appended to the focused field. Whole numbers only, by the digit's own shape. */
    data class Digit(val text: String) : NumberTheoryAction

    data object ToggleSign : NumberTheoryAction
    data object Backspace : NumberTheoryAction

    /** `AC`: clears the focused field only. */
    data object ClearField : NumberTheoryAction
}

/**
 * Every row the screen can show, as a display string or `null`.
 *
 * **A `null` answer and a refusal are different things, and both are represented**: [refusal] is set
 * exactly when A does not parse as a whole number (with every other row `null`), while a row whose
 * operation has no answer for a parsed A — 2's previous prime, 0's factors — is `null` beside an
 * unset [refusal]. gcd/lcm are `null` whenever B does not parse, and the rest still answer.
 */
internal data class NumberTheoryAnswers(
    val prime: String?,
    val nextPrime: String?,
    val previousPrime: String?,
    val nthPrime: String?,
    val factors: String?,
    val divisors: String?,
    val totient: String?,
    val perfect: String?,
    val gcd: String?,
    val lcm: String?,
    val refusal: String?,
)

/** The row labels, as constants beside the answers so the screen draws the same words the tests pin. */
internal const val NT_PRIME_LABEL = "Prime"
internal const val NT_NEXT_PRIME_LABEL = "Next prime"
internal const val NT_PREVIOUS_PRIME_LABEL = "Previous prime"
internal const val NT_NTH_PRIME_LABEL = "Nth prime"
internal const val NT_FACTORS_LABEL = "Prime factors"
internal const val NT_DIVISORS_LABEL = "Divisors"
internal const val NT_TOTIENT_LABEL = "Totient"
internal const val NT_PERFECT_LABEL = "Perfect number"
internal const val NT_GCD_LABEL = "GCD"
internal const val NT_LCM_LABEL = "LCM"

/**
 * The number-theory tool as one function of `(state, action)` plus a live reading of the answers
 * (Phase 4).
 *
 * **One [Engine] on the caller's own context, [GeometryCore]'s arrangement** — and the context is
 * this tool's alone, never the calculator's: this core binds `a` and `b` to evaluate gcd/lcm, and a
 * bound `a` arriving in the calculator's context would be a leak the user could read as a variable
 * they never defined. `AppContainer` owns that context for the tool's lifetime (Task 10).
 *
 * **gcd and lcm are the engine's, evaluated and not reimplemented** — bound as `a`/`b` and asked as
 * `gcd(a, b)` / `lcm(a, b)`, so the narrowing `DecimalMath` applies to a `BigInteger` beyond the
 * 15-digit window is the same narrowing the calculator shows, rather than a second implementation
 * in this file that could answer `100000000000000000000` where the engine refuses. The rest of the
 * rows are [NumberTheoryMath]'s exact `BigInteger` work, which needs no narrowing because it
 * answers in integers.
 *
 * **Sign-blind where the mathematics is.** Factors, divisors, totient and perfectness read `|A|` —
 * -12 has the prime factors of 12 — because [NumberTheoryMath] already reads them that way in the
 * engine; this core passes A through and lets the engine's rule be the only one.
 */
internal class NumberTheoryCore(context: EvalContext) {

    private val engine = Engine(context)

    /**
     * Every answer the current inputs support, or the refusal that says why there are none.
     *
     * **The parse is strict and whole**: optional `-`, then digits, read with [BigInteger] and
     * nothing else — no `Double`, no locale separator, the [GeometryCore] parse rule restated for
     * integers. An unparseable A refuses the whole card; an unparseable B only leaves gcd/lcm
     * unanswered, because the other eight rows never needed it.
     */
    fun answers(state: NumberTheoryUiState): NumberTheoryAnswers {
        val a = parseWhole(state.inputA) ?: return NumberTheoryAnswers(
            prime = null, nextPrime = null, previousPrime = null, nthPrime = null,
            factors = null, divisors = null, totient = null, perfect = null,
            gcd = null, lcm = null, refusal = REFUSAL_A,
        )
        val factors = NumberTheoryMath.primeFactors(a)
        val b = parseWhole(state.inputB)
        return NumberTheoryAnswers(
            prime = yesNo(NumberTheoryMath.isPrime(a.abs())),
            nextPrime = NumberTheoryMath.nextPrime(a).toString(),
            previousPrime = NumberTheoryMath.previousPrime(a)?.toString(),
            nthPrime = a.takeIf { it in BigInteger.ONE..BigInteger.valueOf(NumberTheoryMath.MAX_NTH_PRIME.toLong()) }
                ?.let { NumberTheoryMath.nthPrime(it.toInt()) }?.toString(),
            // 1 answers the empty factor list in the engine; on screen an empty string would read
            // as a broken row, so the one itself stands in for "no prime factors".
            factors = factors?.let { list -> if (list.isEmpty()) "1" else list.joinToString(" × ") },
            divisors = NumberTheoryMath.divisors(a)?.joinToString(", "),
            totient = NumberTheoryMath.totient(a)?.toString(),
            perfect = NumberTheoryMath.isPerfect(a)?.let(::yesNo),
            gcd = engineQuery("gcd(a, b)", a, b),
            lcm = engineQuery("lcm(a, b)", a, b),
            refusal = null,
        )
    }

    /** `gcd(a, b)` through the engine, formatted as the calculator formats — or `null` when B is absent. */
    private fun engineQuery(expression: String, a: BigInteger, b: BigInteger?): String? {
        // B's absence is checked before binding, and never through a catch: the engine's own
        // result type carries the refusal, and a catch here would have to guess which failure it caught.
        if (b == null) return null
        engine.bind("a", BigDecimal(a))
        engine.bind("b", BigDecimal(b))
        val value = (engine.evaluate(expression).getOrNull() as? Value.Scalar)?.value ?: return null
        return NumberFormatter.format(value)
    }

    fun reduce(state: NumberTheoryUiState, action: NumberTheoryAction): NumberTheoryUiState = when (action) {
        is NumberTheoryAction.FocusField -> state.copy(focused = action.field)
        is NumberTheoryAction.Digit -> state.withFocused { current ->
            val digit = action.text.singleOrNull() ?: return@withFocused current
            if (!digit.isDigit()) current else when (current) {
                "0" -> action.text
                "-0" -> "-" + action.text
                else -> current + action.text
            }
        }
        NumberTheoryAction.ToggleSign -> state.withFocused { current ->
            if (current.startsWith("-")) current.drop(1) else "-" + current
        }
        NumberTheoryAction.Backspace -> state.withFocused { it.dropLast(1) }
        NumberTheoryAction.ClearField -> state.withFocused { "" }
    }

    /** The focused field's text, edited by [edit] — [GeometryCore.withCell]'s arrangement. */
    private fun NumberTheoryUiState.withFocused(edit: (String) -> String): NumberTheoryUiState = when (focused) {
        NumberTheoryField.A -> {
            val edited = edit(inputA)
            if (edited == inputA) this else copy(inputA = edited)
        }
        NumberTheoryField.B -> {
            val edited = edit(inputB)
            if (edited == inputB) this else copy(inputB = edited)
        }
    }

    private fun yesNo(value: Boolean): String = if (value) "Yes" else "No"

    private companion object {
        const val REFUSAL_A = "Enter a whole number in A"

        /** `-? digits`, read exactly — [BigInteger]'s constructor plus the shape check it cannot do for us. */
        fun parseWhole(text: String): BigInteger? {
            if (text.isEmpty() || text == "-") return null
            val digits = text.removePrefix("-")
            if (digits.isEmpty() || !digits.all(Char::isDigit)) return null
            return try {
                BigInteger(text)
            } catch (_: NumberFormatException) {
                null
            }
        }
    }
}

/**
 * The converter keypad's [KeySpec] turned into a [NumberTheoryAction], **through the converter's
 * own pinned dispatch** — [convertActionFor] already answers every spec in the table by identity,
 * so this map translates its answer rather than zipping a second list against the same table and
 * pinning a second alignment.
 *
 * **`.` answers `null`**: whole numbers only, so the decimal key is inert here by construction —
 * the press map has no entry for it — rather than a key the screen draws and a filter in the
 * caller quietly eats keys it arrives with.
 */
internal fun numberTheoryActionFor(spec: KeySpec): NumberTheoryAction? = when (val action = convertActionFor(spec)) {
    is ConvertAction.InsertDigit -> NumberTheoryAction.Digit(action.digit.toString())
    ConvertAction.ToggleSign -> NumberTheoryAction.ToggleSign
    ConvertAction.Backspace -> NumberTheoryAction.Backspace
    ConvertAction.Clear -> NumberTheoryAction.ClearField
    // Decimal, Swap, and any spec the converter map cannot name: no whole-number action exists for
    // them, and inert is the refusal each earns.
    else -> null
}
