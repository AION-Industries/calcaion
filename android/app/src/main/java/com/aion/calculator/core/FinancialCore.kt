package com.aion.calculator.core

import com.aion.calculator.core.engine.NumberFormatter
import java.math.BigDecimal

/** Which of the financial screen's fields a tap or a typed text is aimed at. */
internal enum class FinancialField {
    PRINCIPAL, RATE, MONTHS, YEARS, CONTRIBUTION, COST, GAIN, FIXED, PRICE, VARIABLE,
}

/**
 * The financial screen's whole state (Phase 5): every mini-tool's inputs as typed text,
 * loan first, then compound growth / simple interest (sharing principal, rate and years),
 * ROI, and break-even. Answers are derived on read by [FinancialCore.answers], never stored.
 *
 * [gainText] holds the ROI **final value** the gain is measured against — the field name is the
 * plan's, the label on screen says "Final value", and [FinancialMath.roi] is `(final − cost) /
 * cost`, so a final value below cost answers a negative percent rather than a confused one.
 */
internal data class FinancialUiState(
    val principalText: String = "",
    val rateText: String = "",
    val monthsText: String = "",
    val yearsText: String = "",
    val contributionText: String = "",
    val costText: String = "",
    val gainText: String = "",
    val fixedText: String = "",
    val priceText: String = "",
    val variableText: String = "",
    val focused: FinancialField = FinancialField.PRINCIPAL,
)

/** What the financial screen can be told, and nothing else. */
internal sealed interface FinancialAction {
    /** Typed or pasted text for a field, taken as-is — [FinancialCore.answers] judges it on read. */
    data class SetText(val field: FinancialField, val text: String) : FinancialAction

    /** A tap on a field card: focus moves there. */
    data class FocusField(val field: FinancialField) : FinancialAction
}

/**
 * Everything the financial screen can show, as display strings or `null`, plus the loan
 * [schedule] itself (empty until the loan inputs parse and pass their domain checks).
 *
 * **Silence while typing is not an error** — the Phase 4 rule restated: a blank or half-typed
 * field (`""`, `"-"`, `"1..2"`) leaves its answers `null` beside an unset [refusal]. A refusal
 * appears once the field parses and the domain refuses — principal not positive, a negative
 * rate, a term past the cap — and it is the first refusal in loan → growth → simple → ROI →
 * break-even order, because one sentence can only say one thing. Independent tools still
 * answer beside it.
 */
internal data class FinancialAnswers(
    val paymentText: String?,
    val totalInterestText: String?,
    val schedule: List<ScheduleRow>,
    val growthText: String?,
    val simpleText: String?,
    val roiText: String?,
    val breakEvenText: String?,
    val refusal: String?,
)

/** The conventions sentence the screen states under the loan fields (D-P5-4). */
internal const val CONVENTIONS_NOTE =
    "Nominal annual rate, compounded monthly. Equal end-of-month payments; each month's " +
        "interest is rounded to cents before the principal portion is taken."

/** The refusal sentences, as constants beside the answers so screen and tests pin one copy. */
internal const val FINANCIAL_PRINCIPAL_REFUSAL = "Principal must be greater than zero"
internal const val FINANCIAL_RATE_REFUSAL = "Rate cannot be negative"
internal const val FINANCIAL_MONTHS_MIN_REFUSAL = "Term must be at least 1 month"
internal const val FINANCIAL_MONTHS_CAP_REFUSAL = "Term is capped at 1200 months"
internal const val FINANCIAL_YEARS_REFUSAL = "Years cannot be negative"
internal const val FINANCIAL_YEARS_MONTHS_REFUSAL = "Years must land on a whole month"
internal const val FINANCIAL_CONTRIBUTION_REFUSAL = "Monthly contribution cannot be negative"
internal const val FINANCIAL_COST_REFUSAL = "Cost must be greater than zero"
internal const val FINANCIAL_FIXED_REFUSAL = "Fixed costs cannot be negative"
internal const val FINANCIAL_BREAK_EVEN_REFUSAL =
    "Price must be greater than variable cost to break even"

/** The row labels, as constants beside the answers so the screen draws the same words the tests pin. */
internal const val FINANCIAL_PAYMENT_LABEL = "Monthly payment"
internal const val FINANCIAL_TOTAL_INTEREST_LABEL = "Total interest"
internal const val FINANCIAL_GROWTH_LABEL = "Compound growth"
internal const val FINANCIAL_SIMPLE_LABEL = "Simple interest"
internal const val FINANCIAL_ROI_LABEL = "ROI"
internal const val FINANCIAL_BREAK_EVEN_LABEL = "Break-even units"

/**
 * The financial tools as one function of `(state, action)` plus a live reading of the answers.
 *
 * **Stateless, like [DateTimeCore] — an `object` with no context and no container field.** No
 * engine is involved: every answer is [FinancialMath] over guarded [BigDecimal] text parsing.
 *
 * **Validation order is parse → domain → math, per tool.** A field that does not parse yet
 * withholds only its own tool's answers; a parsed field outside its domain refuses in its own
 * sentence; only then does the math run. The loan's own cap ([FinancialMath.MAX_MONTHS]) is
 * checked here, before any schedule is built, so a 1201-month term refuses with its sentence
 * instead of throwing out of the math.
 */
internal object FinancialCore {

    fun reduce(state: FinancialUiState, action: FinancialAction): FinancialUiState = when (action) {
        is FinancialAction.FocusField -> state.copy(focused = action.field)
        is FinancialAction.SetText -> when (action.field) {
            FinancialField.PRINCIPAL -> state.copy(principalText = action.text)
            FinancialField.RATE -> state.copy(rateText = action.text)
            FinancialField.MONTHS -> state.copy(monthsText = action.text)
            FinancialField.YEARS -> state.copy(yearsText = action.text)
            FinancialField.CONTRIBUTION -> state.copy(contributionText = action.text)
            FinancialField.COST -> state.copy(costText = action.text)
            FinancialField.GAIN -> state.copy(gainText = action.text)
            FinancialField.FIXED -> state.copy(fixedText = action.text)
            FinancialField.PRICE -> state.copy(priceText = action.text)
            FinancialField.VARIABLE -> state.copy(variableText = action.text)
        }
    }

    fun answers(state: FinancialUiState): FinancialAnswers {
        var refusal: String? = null
        fun refuse(sentence: String) {
            if (refusal == null) refusal = sentence
        }

        val principal = state.principalText.decimalOrNull()
        val principalOk = principal != null && principal.compareTo(BigDecimal.ZERO) > 0
        if (principal != null && !principalOk) refuse(FINANCIAL_PRINCIPAL_REFUSAL)

        val rate = state.rateText.decimalOrNull()
        val rateOk = rate != null && rate.compareTo(BigDecimal.ZERO) >= 0
        if (rate != null && !rateOk) refuse(FINANCIAL_RATE_REFUSAL)

        // -- Loan ---------------------------------------------------------------
        val months = state.monthsText.monthsOrNull()
        var paymentText: String? = null
        var totalInterestText: String? = null
        var schedule: List<ScheduleRow> = emptyList()
        if (months != null) {
            when {
                months < 1 -> refuse(FINANCIAL_MONTHS_MIN_REFUSAL)
                months > FinancialMath.MAX_MONTHS -> refuse(FINANCIAL_MONTHS_CAP_REFUSAL)
                principalOk && rateOk -> {
                    schedule = FinancialMath.amortise(principal!!, rate!!, months)
                    paymentText = NumberFormatter.format(schedule.first().payment)
                    val totalInterest = schedule.fold(BigDecimal.ZERO) { acc, row ->
                        acc.add(row.interest)
                    }
                    totalInterestText = NumberFormatter.format(FinancialMath.money(totalInterest))
                }
            }
        }

        // -- Compound growth and simple interest (principal, rate, years) -------
        val years = state.yearsText.decimalOrNull()
        val yearsOk = years != null && years.compareTo(BigDecimal.ZERO) >= 0
        if (years != null && !yearsOk) refuse(FINANCIAL_YEARS_REFUSAL)

        // A blank contribution is the tool's zero, not a half-typed field: growth is optional
        // money in, so silence would only hide an answer the inputs already fully determine.
        val contribution: BigDecimal? = if (state.contributionText.isBlank()) {
            BigDecimal.ZERO
        } else {
            state.contributionText.decimalOrNull()
        }
        val contributionOk = contribution != null && contribution.compareTo(BigDecimal.ZERO) >= 0
        if (contribution != null && !contributionOk) refuse(FINANCIAL_CONTRIBUTION_REFUSAL)

        var growthText: String? = null
        if (principalOk && rateOk && yearsOk && contributionOk) {
            val wholeMonths = years!!.multiply(BigDecimal(12))
            val landsOnMonth = try {
                wholeMonths.toBigIntegerExact()
                true
            } catch (_: ArithmeticException) {
                false
            }
            if (landsOnMonth) {
                growthText = NumberFormatter.format(
                    FinancialMath.compoundValue(principal!!, rate!!, years, contribution!!),
                )
            } else {
                refuse(FINANCIAL_YEARS_MONTHS_REFUSAL)
            }
        }

        val simpleText = if (principalOk && rateOk && yearsOk) {
            NumberFormatter.format(FinancialMath.simpleInterest(principal!!, rate!!, years!!))
        } else {
            null
        }

        // -- ROI ------------------------------------------------------------------
        val cost = state.costText.decimalOrNull()
        val costOk = cost != null && cost.compareTo(BigDecimal.ZERO) > 0
        if (cost != null && !costOk) refuse(FINANCIAL_COST_REFUSAL)
        val finalValue = state.gainText.decimalOrNull()
        val roiText = if (costOk && finalValue != null) {
            NumberFormatter.format(FinancialMath.roi(cost!!, finalValue))
        } else {
            null
        }

        // -- Break-even -----------------------------------------------------------
        val fixed = state.fixedText.decimalOrNull()
        val fixedOk = fixed != null && fixed.compareTo(BigDecimal.ZERO) >= 0
        if (fixed != null && !fixedOk) refuse(FINANCIAL_FIXED_REFUSAL)
        val price = state.priceText.decimalOrNull()
        val variable = state.variableText.decimalOrNull()
        var breakEvenText: String? = null
        if (fixedOk && price != null && variable != null) {
            val units = FinancialMath.breakEvenUnits(fixed!!, price, variable)
            if (units != null) {
                breakEvenText = NumberFormatter.format(units)
            } else {
                refuse(FINANCIAL_BREAK_EVEN_REFUSAL)
            }
        }

        return FinancialAnswers(
            paymentText = paymentText,
            totalInterestText = totalInterestText,
            schedule = schedule,
            growthText = growthText,
            simpleText = simpleText,
            roiText = roiText,
            breakEvenText = breakEvenText,
            refusal = refusal,
        )
    }

    private fun String.decimalOrNull(): BigDecimal? {
        val trimmed = trim()
        if (trimmed.isEmpty()) return null
        return try {
            BigDecimal(trimmed)
        } catch (_: NumberFormatException) {
            null
        }
    }

    /** The term as a whole month count, or `null` while it is not one yet (blank, `"12.5"`, …). */
    private fun String.monthsOrNull(): Int? {
        val value = decimalOrNull() ?: return null
        return try {
            value.toBigIntegerExact().intValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }
}
