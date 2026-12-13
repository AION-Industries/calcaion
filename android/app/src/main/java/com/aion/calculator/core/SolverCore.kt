package com.aion.calculator.core

import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.Value
import com.aion.calculator.core.engine.bind
import com.aion.calculator.core.engine.errorOrNull
import java.math.BigDecimal

/** Which of the solver screen's fields a tap or a typed text is aimed at. */
internal enum class SolverField { EXPRESSION, A, B, X0 }

/**
 * The solver screen's whole state (Phase 5): the equation as typed text, the chosen method, its
 * parameters as typed texts, and the focused field. Answers are derived on read by
 * [SolverCore.answers], never stored.
 */
internal data class SolverUiState(
    val expressionText: String = "",
    val method: SolverMethod = SolverMethod.BRENT,
    val aText: String = "",
    val bText: String = "",
    val x0Text: String = "",
    val focused: SolverField = SolverField.EXPRESSION,
)

/** What the solver screen can be told, and nothing else. */
internal sealed interface SolverAction {
    /** Typed or pasted text for a field, taken as-is — [SolverCore.answers] judges it on read. */
    data class SetText(val field: SolverField, val text: String) : SolverAction

    /** A tap on a field card: focus moves there. */
    data class FocusField(val field: SolverField) : SolverAction

    /** The method picker: Bisection, Newton or Brent. */
    data class SetMethod(val method: SolverMethod) : SolverAction
}

/**
 * Everything the solver screen can show: the run's [outcome] (with its steps), the one-sentence
 * [refusal] when the run refused, and the formatted root when it converged.
 *
 * **Silence while typing is not an error.** An empty expression, or a parameter that does not
 * parse yet (`""`, `"-"`, `"1..2"`), leaves all three `null` — the user is mid-keystroke, and a
 * refusal sentence under a half-typed bracket would be noise. A refusal appears only once the
 * inputs parse and the mathematics itself refuses.
 */
internal data class SolverAnswers(
    val outcome: SolverOutcome?,
    val refusal: String?,
    val rootText: String?,
)

/** The refusal sentence prefixes, as constants beside the answers so screen and tests pin one copy. */
internal const val SOLVER_NO_SIGN_CHANGE_PREFIX = "No sign change on the bracket — "
internal const val SOLVER_DOMAIN_PREFIX = "The expression was refused"
internal const val SOLVER_ZERO_DERIVATIVE_PREFIX = "Derivative is zero at x = "
internal const val SOLVER_ZERO_DERIVATIVE_SUFFIX = "; Newton cannot take a step from there"
internal const val SOLVER_MAX_ITERATIONS_PREFIX = "Did not converge in "
internal const val SOLVER_MAX_ITERATIONS_SUFFIX = " steps; treat that as no answer, not a root"

/**
 * The equation solver as one function of `(state, action)` plus a live reading of the answers.
 *
 * **One [Engine] on the caller's own context, the [NumberTheoryCore] arrangement** — this core
 * binds `x` per probe point, and a bound `x` arriving in the calculator's context would shadow
 * the user's own variable `x`. The context the caller passes is the solver's alone.
 *
 * **The probe is the engine, re-asked at every point.** Each evaluation binds `x` and evaluates
 * the typed expression, so `sin(x)` means the same here as in the calculator; a failed
 * evaluation becomes a `null` probe (a domain refusal at that point, never a substituted zero)
 * and its engine message is captured for the refusal sentence.
 */
internal class SolverCore(context: EvalContext) {

    private val engine = Engine(context)

    fun reduce(state: SolverUiState, action: SolverAction): SolverUiState = when (action) {
        is SolverAction.FocusField -> state.copy(focused = action.field)
        is SolverAction.SetMethod -> state.copy(method = action.method)
        is SolverAction.SetText -> when (action.field) {
            SolverField.EXPRESSION -> state.copy(expressionText = action.text)
            SolverField.A -> state.copy(aText = action.text)
            SolverField.B -> state.copy(bText = action.text)
            SolverField.X0 -> state.copy(x0Text = action.text)
        }
    }

    /**
     * The live run over the current texts.
     *
     * Validation order is the Phase 4 pattern: a blank expression is silent; the method's
     * parameters must parse as decimals, silently otherwise; only then does [SolverMath] run and
     * its refusals become sentences naming what was tried — both endpoint values, the iterate, or
     * the point where the engine refused, with the engine's own message attached.
     */
    fun answers(state: SolverUiState): SolverAnswers {
        val expression = state.expressionText
        if (expression.isBlank()) return SolverAnswers(null, null, null)

        var lastEngineMessage: String? = null
        val probe = ScalarProbe { x ->
            engine.bind("x", x)
            val result = engine.evaluate(expression)
            val scalar = result.getOrNull() as? Value.Scalar
            when {
                scalar != null -> scalar.value
                else -> {
                    lastEngineMessage = result.errorOrNull()?.message
                        ?: "the expression is not a number in x"
                    null
                }
            }
        }

        val outcome = when (state.method) {
            SolverMethod.NEWTON -> {
                val x0 = state.x0Text.toBigDecimalOrNull() ?: return SolverAnswers(null, null, null)
                SolverMath.newton(probe, x0)
            }
            SolverMethod.BISECTION, SolverMethod.BRENT -> {
                val a = state.aText.toBigDecimalOrNull() ?: return SolverAnswers(null, null, null)
                val b = state.bText.toBigDecimalOrNull() ?: return SolverAnswers(null, null, null)
                if (state.method == SolverMethod.BISECTION) {
                    SolverMath.bisect(probe, a, b)
                } else {
                    SolverMath.brent(probe, a, b)
                }
            }
        }

        return when (outcome) {
            is SolverOutcome.Converged -> SolverAnswers(
                outcome = outcome,
                refusal = null,
                rootText = NumberFormatter.format(outcome.root),
            )
            is SolverOutcome.Refused -> SolverAnswers(
                outcome = outcome,
                refusal = refusalSentence(outcome, lastEngineMessage),
                rootText = null,
            )
        }
    }

    private fun refusalSentence(outcome: SolverOutcome.Refused, engineMessage: String?): String =
        when (outcome.kind) {
            SolverRefusal.NO_SIGN_CHANGE ->
                SOLVER_NO_SIGN_CHANGE_PREFIX + (outcome.detail ?: "")
            SolverRefusal.ZERO_DERIVATIVE ->
                SOLVER_ZERO_DERIVATIVE_PREFIX + plain(outcome.atX ?: BigDecimal.ZERO) +
                    SOLVER_ZERO_DERIVATIVE_SUFFIX
            SolverRefusal.MAX_ITERATIONS ->
                SOLVER_MAX_ITERATIONS_PREFIX + SolverMath.MAX_ITERATIONS +
                    SOLVER_MAX_ITERATIONS_SUFFIX
            SolverRefusal.DOMAIN_ERROR -> buildString {
                append(SOLVER_DOMAIN_PREFIX)
                outcome.atX?.let { append(" at x = "); append(plain(it)) }
                engineMessage?.let { append(": "); append(it) }
            }
        }

    private fun plain(v: BigDecimal): String = v.stripTrailingZeros().toPlainString()

    private fun String.toBigDecimalOrNull(): BigDecimal? =
        try {
            BigDecimal(trim())
        } catch (_: NumberFormatException) {
            null
        }
}
