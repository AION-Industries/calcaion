package com.aion.calculator.core

import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.Value
import com.aion.calculator.core.engine.bind
import com.aion.calculator.core.engine.errorOrNull
import java.math.BigDecimal

/** Which of the calculus screen's fields a tap or a typed text is aimed at. */
internal enum class CalculusField { EXPRESSION, POINT, LOWER, UPPER, DEGREE }

/**
 * The calculus screen's whole state (Phase 5): the expression in `x` as typed text, the point
 * for the derivative and the Taylor centre, the integral bounds, the Taylor degree, and the
 * focused field. Answers are derived on read by [CalculusCore.answers], never stored.
 */
internal data class CalculusUiState(
    val expressionText: String = "",
    val pointText: String = "",
    val lowerText: String = "",
    val upperText: String = "",
    val degreeText: String = "5",
    val focused: CalculusField = CalculusField.EXPRESSION,
)

/** What the calculus screen can be told, and nothing else. */
internal sealed interface CalculusAction {
    /** Typed or pasted text for a field, taken as-is — [CalculusCore.answers] judges it on read. */
    data class SetText(val field: CalculusField, val text: String) : CalculusAction

    /** A tap on a field card: focus moves there. */
    data class FocusField(val field: CalculusField) : CalculusAction
}

/**
 * Everything the calculus screen can show, as display strings or `null`.
 *
 * **Silence while typing is not an error** — the SolverCore rule restated: a blank expression, or
 * a field that does not parse yet, leaves its answers `null` beside an unset [refusal]. A
 * refusal appears once the inputs parse and the mathematics refuses, and it is the first refusal
 * in derivative → integral → Taylor order, because one sentence can only say one thing.
 */
internal data class CalculusAnswers(
    val derivativeText: String?,
    val derivativeStepText: String?,
    val integralText: String?,
    val integralEvaluations: Int?,
    val taylorText: String?,
    val refusal: String?,
)

/** The screen copy that states the methods, as constants so screen and tests pin one copy. */
internal const val CALCULUS_TAYLOR_NOTE = "Numeric Taylor coefficients, degree ≤ 10"
internal const val CALCULUS_TAYLOR_CAP_REFUSAL = "Taylor degree is capped at 10"
internal const val CALCULUS_DOMAIN_PREFIX = "The expression was refused near x = "
internal const val CALCULUS_INTEGRAL_BUDGET_PREFIX = "The integral did not settle within "
internal const val CALCULUS_INTEGRAL_BUDGET_SUFFIX = " evaluations"

/**
 * Numerical calculus as one function of `(state, action)` plus a live reading of the answers.
 *
 * **One [Engine] on the caller's own context, the [SolverCore] arrangement** — this core binds
 * `x` at every probe point, and the context is this tool's alone, never the calculator's. The
 * probe is the engine re-asked per point, capturing its message for the refusal sentence; a
 * failed evaluation is a `null` probe, never a substituted number.
 *
 * **Every answer states its method** (spec §5): the derivative carries its step `h`, the integral
 * its evaluation count, the Taylor line its [CALCULUS_TAYLOR_NOTE]. An unlabelled approximation
 * is a wrong answer in better type.
 */
internal class CalculusCore(context: EvalContext) {

    private val engine = Engine(context)

    fun reduce(state: CalculusUiState, action: CalculusAction): CalculusUiState = when (action) {
        is CalculusAction.FocusField -> state.copy(focused = action.field)
        is CalculusAction.SetText -> when (action.field) {
            CalculusField.EXPRESSION -> state.copy(expressionText = action.text)
            CalculusField.POINT -> state.copy(pointText = action.text)
            CalculusField.LOWER -> state.copy(lowerText = action.text)
            CalculusField.UPPER -> state.copy(upperText = action.text)
            CalculusField.DEGREE -> state.copy(degreeText = action.text)
        }
    }

    /**
     * The live answers over the current texts, in validation order: blank expression silent,
     * unparseable fields silent per-answer, mathematical refusals as one sentence.
     */
    fun answers(state: CalculusUiState): CalculusAnswers {
        if (state.expressionText.isBlank()) {
            return CalculusAnswers(null, null, null, null, null, null)
        }

        var engineMessage: String? = null
        val probe = ScalarProbe { x ->
            engine.bind("x", x)
            val result = engine.evaluate(state.expressionText)
            val scalar = result.getOrNull() as? Value.Scalar
            if (scalar != null) {
                scalar.value
            } else {
                engineMessage = result.errorOrNull()?.message
                    ?: "the expression is not a number in x"
                null
            }
        }

        var derivativeText: String? = null
        var derivativeStepText: String? = null
        var integralText: String? = null
        var integralEvaluations: Int? = null
        var taylorText: String? = null
        var refusal: String? = null

        val point = state.pointText.toBigDecimalOrNull()
        if (point != null) {
            derivativeStepText = NumberFormatter.format(CalculusMath.derivativeStep(point))
            engineMessage = null
            val derivative = CalculusMath.derivative(probe, point)
            if (derivative != null) {
                derivativeText = NumberFormatter.format(derivative)
            } else {
                refusal = domainSentence(point, engineMessage)
            }
        }

        val lower = state.lowerText.toBigDecimalOrNull()
        val upper = state.upperText.toBigDecimalOrNull()
        if (lower != null && upper != null) {
            engineMessage = null
            val integral = CalculusMath.integrate(probe, lower, upper)
            integralEvaluations = integral.evaluations
            if (integral.value != null) {
                integralText = NumberFormatter.format(integral.value)
            } else if (refusal == null) {
                refusal = engineMessage?.let { "$CALCULUS_DOMAIN_PREFIX${plain(point ?: lower)}: $it" }
                    ?: (CALCULUS_INTEGRAL_BUDGET_PREFIX + CalculusMath.MAX_EVALUATIONS +
                        CALCULUS_INTEGRAL_BUDGET_SUFFIX)
            }
        }

        val degree = state.degreeText.trim().toIntOrNull()
        if (point != null && degree != null) {
            when {
                degree > CalculusMath.MAX_TAYLOR_DEGREE -> {
                    if (refusal == null) refusal = CALCULUS_TAYLOR_CAP_REFUSAL
                }
                degree >= 0 -> {
                    engineMessage = null
                    val coefficients = CalculusMath.taylorCoefficients(probe, point, degree)
                    if (coefficients != null) {
                        taylorText = renderTaylor(coefficients, point)
                    } else if (refusal == null) {
                        refusal = domainSentence(point, engineMessage)
                    }
                }
                // A negative degree is a half-typed field, not a refusal: still typing.
            }
        }

        return CalculusAnswers(
            derivativeText = derivativeText,
            derivativeStepText = derivativeStepText,
            integralText = integralText,
            integralEvaluations = integralEvaluations,
            taylorText = taylorText,
            refusal = refusal,
        )
    }

    private fun domainSentence(atX: BigDecimal, engineMessage: String?): String =
        CALCULUS_DOMAIN_PREFIX + plain(atX) + (engineMessage?.let { ": $it" } ?: "")

    /**
     * The polynomial as text: signed terms of the variable part — `x` at a zero centre,
     * `(x - a)` / `(x + |a|)` otherwise — with an explicit coefficient on every term, so the
     * numeric values are exactly what was computed, nothing silently dropped.
     */
    private fun renderTaylor(coefficients: List<BigDecimal>, a: BigDecimal): String {
        val variable = when {
            a.compareTo(BigDecimal.ZERO) == 0 -> "x"
            a.signum() > 0 -> "(x - ${plain(a)})"
            else -> "(x + ${plain(a.negate())})"
        }
        return buildString {
            coefficients.forEachIndexed { k, coefficient ->
                val negative = coefficient.signum() < 0
                when {
                    k == 0 && negative -> append('-')
                    k > 0 && negative -> append(" - ")
                    k > 0 -> append(" + ")
                }
                val magnitude = NumberFormatter.format(coefficient.abs())
                append(
                    when (k) {
                        0 -> magnitude
                        1 -> magnitude + variable
                        else -> magnitude + variable + "^" + k
                    },
                )
            }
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
