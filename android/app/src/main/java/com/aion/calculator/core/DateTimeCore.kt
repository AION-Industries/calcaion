package com.aion.calculator.core

import com.aion.calculator.designsystem.components.KeySpec
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.util.Locale

/** Which of the date-and-time screen's three fields the keypad or the keyboard is aimed at. */
internal enum class DateTimeField { FIRST, SECOND, WORKDAYS }

/**
 * The date-and-time screen's whole state (Phase 4): two date texts in strict ISO shape, the
 * working-day shift as typed text, and the focused field. Answers are derived on read by
 * [DateTimeCore.answers], never stored.
 */
internal data class DateTimeUiState(
    val firstText: String = "",
    val secondText: String = "",
    val workdaysText: String = "0",
    val focused: DateTimeField = DateTimeField.FIRST,
)

/** What the date-and-time screen can be told, and nothing else. */
internal sealed interface DateTimeAction {
    /** A tap on a field card: focus moves there (dates are typed; the shift is edited by keypad). */
    data class FocusField(val field: DateTimeField) : DateTimeAction

    /** Typed or pasted text for a field, taken as-is — [DateTimeMath.parseDate] judges it on read. */
    data class SetText(val field: DateTimeField, val text: String) : DateTimeAction

    /** The Today chip: replaces [field]'s text with [date]'s ISO form, and nothing else. */
    data class SetToday(val field: DateTimeField, val date: LocalDate) : DateTimeAction

    /** One digit key, editing the WORKDAYS field only — the keypad never edits a date text. */
    data class Digit(val text: String) : DateTimeAction

    data object ToggleSign : DateTimeAction
    data object Backspace : DateTimeAction

    /** `AC`: clears the WORKDAYS field (the only field the keypad edits). */
    data object ClearField : DateTimeAction
}

/**
 * Every row the screen can show, as a display string or `null`.
 *
 * **[refusal] is set exactly when the first date does not parse in strict ISO shape — or when the
 * workday shift is beyond [DateTimeMath.MAX_WORKING_SHIFT]** — and everything else unanswered is
 * simply `null` beside an unset refusal: an empty second date withholds age and days-between, an
 * empty shift withholds the shifted date, and neither is a refusal, because the user is still
 * typing.
 */
internal data class DateTimeAnswers(
    val age: String?,
    val daysBetween: String?,
    val shifted: String?,
    val isoWeek: String?,
    val dayOfYear: String?,
    val refusal: String?,
)

/** The row labels, as constants beside the answers so the screen draws the same words the tests pin. */
internal const val DT_AGE_LABEL = "Age"
internal const val DT_DAYS_BETWEEN_LABEL = "Days between"
internal const val DT_SHIFTED_LABEL = "Working-day shift"
internal const val DT_ISO_WEEK_LABEL = "ISO week"
internal const val DT_DAY_OF_YEAR_LABEL = "Day of year"

/**
 * Pure `java.time` date arithmetic for the date-and-time tool (Phase 4, D-P4-6).
 *
 * **ISO text in, strict.** [parseDate] reads `yyyy-MM-dd` with a STRICT resolver, so `2026-02-30`
 * is `null` and never rolled over to February 28 — the SMART default would invent that date, and
 * an invented date is worse than no answer. No timezone, no DST, no holidays, no locale formatter
 * anywhere in this file: a date is a calendar day, and weekends are Saturday/Sunday, stated on
 * screen as exactly that.
 */
internal object DateTimeMath {

    /** The largest working-day shift the screen answers; beyond it the shift row refuses. */
    const val MAX_WORKING_SHIFT = 36_500L

    private val STRICT_ISO: DateTimeFormatter =
        DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT)

    /** The strict-ISO reading of [text], or `null` for anything else — including a rolled-over day. */
    fun parseDate(text: String): LocalDate? = try {
        LocalDate.parse(text, STRICT_ISO)
    } catch (_: DateTimeParseException) {
        null
    }

    /** The age of someone born on [birth] at [on], or `null` when [on] precedes [birth]. */
    fun ageAt(birth: LocalDate, on: LocalDate): Period? =
        if (on.isBefore(birth)) null else Period.between(birth, on)

    /** [b] − [a] in days, signed. */
    fun daysBetween(a: LocalDate, b: LocalDate): Long = ChronoUnit.DAYS.between(a, b)

    /**
     * [date] advanced by [days] working days (Monday–Friday), one day at a time — negatives walk
     * backwards through the same skip. `0` returns [date] itself, even on a weekend: no step was
     * asked for, so no skip is invented.
     */
    fun addWorkingDays(date: LocalDate, days: Long): LocalDate {
        if (days == 0L) return date
        val step = if (days > 0) 1L else -1L
        var remaining = kotlin.math.abs(days)
        var current = date
        while (remaining > 0) {
            current = current.plusDays(step)
            if (current.dayOfWeek != DayOfWeek.SATURDAY && current.dayOfWeek != DayOfWeek.SUNDAY) {
                remaining--
            }
        }
        return current
    }

    /** `(week-based year, week of week-based year)` — 2027-01-01 belongs to 2026's 53rd week. */
    fun isoWeek(date: LocalDate): Pair<Int, Int> = date.get(IsoFields.WEEK_BASED_YEAR) to
        date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

    fun dayOfYear(date: LocalDate): Int = date.dayOfYear

    /**
     * [period] as `"34 years, 2 months, 5 days"`, with honest pluralisation and empty units omitted.
     *
     * **Written by hand because `Period.toString` answers `P34Y2M5D`**, which is a duration encoding
     * and not a sentence a screen can show. `1 years` would be the naive-pluralisation defect the
     * tests pin against; a zero period still needs a row, so it renders `0 days`.
     */
    fun formatAge(period: Period): String {
        fun unit(value: Int, singular: String, plural: String): String? = when (value) {
            0 -> null
            1 -> "1 $singular"
            else -> "$value $plural"
        }
        val parts = listOfNotNull(
            unit(period.years, "year", "years"),
            unit(period.months, "month", "months"),
            unit(period.days, "day", "days"),
        )
        return if (parts.isEmpty()) "0 days" else parts.joinToString(", ")
    }

    /** [date] as `yyyy-MM-dd (Eee)` in English — the weekday derived from the enum, never a locale. */
    fun formatShifted(date: LocalDate): String {
        val weekday = date.dayOfWeek.name.take(3).lowercase(Locale.ROOT)
            .replaceFirstChar { it.titlecase(Locale.ROOT) }
        return "$date ($weekday)"
    }
}

/**
 * The date-and-time tool as one function of `(state, action)` plus a live reading of the answers
 * (Phase 4).
 *
 * **Age is FIRST → SECOND; the shift and the calendar rows describe FIRST.** One direction only:
 * the card reads top-to-bottom as "born/starts at FIRST, measured at SECOND", so reversing the two
 * dates does not produce a mirrored age but an unanswered one — [DateTimeMath.ageAt] is `null` when
 * SECOND precedes FIRST, and the days-between row shows the signed negative as its own answer.
 */
internal object DateTimeCore {

    /**
     * Every answer the current texts support, or the refusal that says why there are none.
     *
     * **Dates are judged strictly on read** — [DateTimeMath.parseDate] — and text that does not parse
     * is withheld rows, not an error state: the field keeps what was typed so the user can fix it.
     * Only a first date that does not parse refuses the whole card, because every row describes it.
     */
    fun answers(state: DateTimeUiState): DateTimeAnswers {
        val first = DateTimeMath.parseDate(state.firstText) ?: return DateTimeAnswers(
            age = null, daysBetween = null, shifted = null, isoWeek = null, dayOfYear = null,
            refusal = REFUSAL_FIRST,
        )
        val second = DateTimeMath.parseDate(state.secondText)
        val (weekYear, week) = DateTimeMath.isoWeek(first)
        val shift = parseShift(state.workdaysText)
        val shiftTooLarge = shift != null && kotlin.math.abs(shift) > DateTimeMath.MAX_WORKING_SHIFT
        return DateTimeAnswers(
            age = second?.let { DateTimeMath.ageAt(first, it) }?.let(DateTimeMath::formatAge),
            daysBetween = second?.let { signed(DateTimeMath.daysBetween(first, it)) },
            shifted = if (shift == null || shiftTooLarge) {
                null
            } else {
                DateTimeMath.formatShifted(DateTimeMath.addWorkingDays(first, shift))
            },
            isoWeek = "$weekYear-W${week.toString().padStart(2, '0')}",
            dayOfYear = DateTimeMath.dayOfYear(first).toString(),
            refusal = if (shiftTooLarge) REFUSAL_SHIFT else null,
        )
    }

    fun reduce(state: DateTimeUiState, action: DateTimeAction): DateTimeUiState = when (action) {
        is DateTimeAction.FocusField -> state.copy(focused = action.field)
        is DateTimeAction.SetText -> when (action.field) {
            DateTimeField.FIRST -> state.copy(firstText = action.text)
            DateTimeField.SECOND -> state.copy(secondText = action.text)
            DateTimeField.WORKDAYS -> state.copy(workdaysText = action.text)
        }
        is DateTimeAction.SetToday -> when (action.field) {
            DateTimeField.FIRST -> state.copy(firstText = action.date.toString())
            DateTimeField.SECOND -> state.copy(secondText = action.date.toString())
            DateTimeField.WORKDAYS -> state
        }
        is DateTimeAction.Digit -> if (state.focused != DateTimeField.WORKDAYS) {
            state
        } else {
            state.withWorkdays { current ->
                val digit = action.text.singleOrNull() ?: return@withWorkdays current
                if (!digit.isDigit()) current else when (current) {
                    "0" -> action.text
                    "-0" -> "-" + action.text
                    else -> current + action.text
                }
            }
        }
        DateTimeAction.ToggleSign -> if (state.focused != DateTimeField.WORKDAYS) {
            state
        } else {
            state.withWorkdays { if (it.startsWith("-")) it.drop(1) else "-" + it }
        }
        DateTimeAction.Backspace -> if (state.focused != DateTimeField.WORKDAYS) {
            state
        } else {
            state.withWorkdays { it.dropLast(1) }
        }
        DateTimeAction.ClearField -> if (state.focused != DateTimeField.WORKDAYS) {
            state
        } else {
            state.withWorkdays { "" }
        }
    }

    private fun DateTimeUiState.withWorkdays(edit: (String) -> String): DateTimeUiState {
        val edited = edit(workdaysText)
        return if (edited == workdaysText) this else copy(workdaysText = edited)
    }

    /** The shift as a whole number, or `null` when it is not one yet (empty, a lone sign). */
    private fun parseShift(text: String): Long? {
        if (text.isEmpty() || text == "-") return null
        val digits = text.removePrefix("-")
        if (digits.isEmpty() || !digits.all(Char::isDigit)) return null
        return text.toLongOrNull()
    }

    /** The signed day count, with the sign shown — `+364`, `-5`, `0` — never the word "signed". */
    private fun signed(days: Long): String = if (days > 0) "+$days" else days.toString()

    private const val REFUSAL_FIRST = "Enter the first date as yyyy-MM-dd"
    private const val REFUSAL_SHIFT = "That working-day shift is too large to step"
}

/**
 * The converter keypad's [KeySpec] turned into a [DateTimeAction], through the converter's own pinned
 * dispatch — [numberTheoryActionFor]'s arrangement a second time. `.` answers `null` again: the
 * shift is a whole number of days, and the decimal key has no meaning to translate.
 */
internal fun dateTimeActionFor(spec: KeySpec): DateTimeAction? = when (val action = convertActionFor(spec)) {
    is ConvertAction.InsertDigit -> DateTimeAction.Digit(action.digit.toString())
    ConvertAction.ToggleSign -> DateTimeAction.ToggleSign
    ConvertAction.Backspace -> DateTimeAction.Backspace
    ConvertAction.Clear -> DateTimeAction.ClearField
    else -> null
}
