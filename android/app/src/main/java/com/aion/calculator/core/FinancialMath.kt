package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import java.math.BigDecimal
import java.math.RoundingMode

/** One month of an amortisation schedule, every amount exact to the cent. */
internal data class ScheduleRow(
    val month: Int,
    val payment: BigDecimal,
    val interest: BigDecimal,
    val principal: BigDecimal,
    val balance: BigDecimal,
)

/**
 * Bank-loan arithmetic in exact cents (Phase 5, spec §6): a nominal annual rate compounded
 * monthly, equal monthly payments, and each month's interest rounded half-up to cents **before**
 * the principal portion is taken. The screen states these conventions (D-P5-4) because they are
 * what makes the schedule reproducible — the same loan in binary floating point drifts off by
 * cents within a few years.
 *
 * Money is [BigDecimal] at scale 2, [RoundingMode.HALF_UP]; divisions go through
 * [ENGINE_CONTEXT], the engine's one rounding policy. No `Double` reaches a displayed answer.
 */
internal object FinancialMath {

    /** The loan-term cap (spec §6): past 1,200 months the core refuses rather than schedules. */
    const val MAX_MONTHS = 1200

    fun money(v: BigDecimal): BigDecimal = v.setScale(2, RoundingMode.HALF_UP)

    /**
     * The equal monthly payment for [principal] over [months] at a nominal annual
     * [annualRatePercent], rounded to cents. At a zero rate the payment is the even split.
     */
    fun monthlyPayment(principal: BigDecimal, annualRatePercent: BigDecimal, months: Int): BigDecimal {
        require(months in 1..MAX_MONTHS) { "months out of range: $months" }
        val amount = money(principal)
        val r = monthlyRate(annualRatePercent)
        if (r.compareTo(BigDecimal.ZERO) == 0) {
            return money(amount.divide(BigDecimal(months), ENGINE_CONTEXT))
        }
        // P·r·(1+r)ⁿ / ((1+r)ⁿ − 1); the power is built by repeated ENGINE_CONTEXT multiplies so
        // its precision matches every other division here instead of growing with n.
        var factor = BigDecimal.ONE
        val growth = BigDecimal.ONE.add(r)
        repeat(months) { factor = factor.multiply(growth, ENGINE_CONTEXT) }
        val numerator = amount.multiply(r, ENGINE_CONTEXT).multiply(factor, ENGINE_CONTEXT)
        return money(numerator.divide(factor.subtract(BigDecimal.ONE), ENGINE_CONTEXT))
    }

    /**
     * The full schedule: each month's interest is rounded to cents first, the principal portion
     * is the level payment minus that interest, and the final row pays balance plus interest so
     * the loan closes exactly at zero — no negative dust row, balances never below zero.
     */
    fun amortise(principal: BigDecimal, annualRatePercent: BigDecimal, months: Int): List<ScheduleRow> {
        require(months in 1..MAX_MONTHS) { "months out of range: $months" }
        val levelPayment = monthlyPayment(principal, annualRatePercent, months)
        val r = monthlyRate(annualRatePercent)
        var balance = money(principal)
        return (1..months).map { month ->
            val interest = money(balance.multiply(r, ENGINE_CONTEXT))
            val principalPortion = if (month < months) {
                levelPayment.subtract(interest)
            } else {
                balance
            }
            val payment = money(principalPortion.add(interest))
            balance = money(balance.subtract(principalPortion))
            ScheduleRow(month, payment, interest, money(principalPortion), balance)
        }
    }

    /**
     * Compound growth with a fixed monthly contribution: each month the balance grows by the
     * monthly rate, rounds to cents, then the contribution lands. [years] must land on a whole
     * month — the core refuses fractional months rather than guessing a convention.
     */
    fun compoundValue(
        principal: BigDecimal,
        annualRatePercent: BigDecimal,
        years: BigDecimal,
        monthlyContribution: BigDecimal,
    ): BigDecimal {
        val monthsDecimal = years.multiply(BigDecimal(12))
        val months = try {
            monthsDecimal.toBigIntegerExact().intValueExact()
        } catch (_: ArithmeticException) {
            throw IllegalArgumentException("years must land on a whole month: $years")
        }
        require(months >= 0) { "years out of range: $years" }
        val growth = BigDecimal.ONE.add(monthlyRate(annualRatePercent))
        val contribution = money(monthlyContribution)
        var balance = money(principal)
        repeat(months) {
            balance = money(balance.multiply(growth, ENGINE_CONTEXT)).add(contribution)
        }
        return money(balance)
    }

    /** Simple interest: `principal × rate × years`, to the cent. */
    fun simpleInterest(principal: BigDecimal, annualRatePercent: BigDecimal, years: BigDecimal): BigDecimal =
        money(
            money(principal)
                .multiply(annualRatePercent.divide(BigDecimal(100), ENGINE_CONTEXT), ENGINE_CONTEXT)
                .multiply(years, ENGINE_CONTEXT),
        )

    /** Return on investment as a percent: `(finalValue − cost) / cost × 100`. */
    fun roi(cost: BigDecimal, finalValue: BigDecimal): BigDecimal {
        require(cost.compareTo(BigDecimal.ZERO) != 0) { "cost must not be zero" }
        return finalValue.subtract(cost)
            .divide(cost, ENGINE_CONTEXT)
            .multiply(BigDecimal(100), ENGINE_CONTEXT)
    }

    /**
     * Break-even units: fixed costs over the per-unit margin (`price − variableCost`), or `null`
     * when the margin is not positive — at a non-positive margin no number of units breaks even,
     * and saying so beats dividing by zero and dressing the result as infinity.
     */
    fun breakEvenUnits(fixedCosts: BigDecimal, price: BigDecimal, variableCost: BigDecimal): BigDecimal? {
        val margin = price.subtract(variableCost)
        if (margin.compareTo(BigDecimal.ZERO) <= 0) return null
        return fixedCosts.divide(margin, ENGINE_CONTEXT)
    }

    private fun monthlyRate(annualRatePercent: BigDecimal): BigDecimal =
        annualRatePercent
            .divide(BigDecimal(100), ENGINE_CONTEXT)
            .divide(BigDecimal(12), ENGINE_CONTEXT)
}
