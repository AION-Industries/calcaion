package com.aion.calculator

import com.aion.calculator.core.DateTimeAction
import com.aion.calculator.core.DateTimeCore
import com.aion.calculator.core.DateTimeField
import com.aion.calculator.core.DateTimeMath
import com.aion.calculator.core.DateTimeUiState
import com.aion.calculator.core.dateTimeActionFor
import com.aion.calculator.designsystem.components.ConverterTables
import java.time.LocalDate
import java.time.Period
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DateTimeCoreTest {

    private fun date(year: Int, month: Int, day: Int): LocalDate = LocalDate.of(year, month, day)

    @Test
    fun `a leap-day birth ages twenty-five by the February before the birthday`() {
        // Review Focus 4: 2026 is not a leap year, and Period.between(2000-02-29, 2026-02-28)
        // answers 25 years, 11 months, 30 days — the 26th birthday has not been reached.
        val age = DateTimeMath.ageAt(date(2000, 2, 29), date(2026, 2, 28))
        assertEquals(Period.of(25, 11, 30), age)
        assertEquals("25 years, 11 months, 30 days", DateTimeMath.formatAge(age!!))
        // Reversed is no age at all, never a negative Period rendered as if it were one.
        assertNull(DateTimeMath.ageAt(date(2026, 2, 28), date(2000, 2, 29)))
    }

    @Test
    fun `the age rendering pluralises honestly and omits empty units`() {
        assertEquals("1 year, 1 month, 1 day", DateTimeMath.formatAge(Period.of(1, 1, 1)))
        assertEquals("2 years, 1 day", DateTimeMath.formatAge(Period.of(2, 0, 1)))
        assertEquals("26 years", DateTimeMath.formatAge(Period.of(26, 0, 0)))
        assertEquals("0 days", DateTimeMath.formatAge(Period.ZERO))
    }

    @Test
    fun `days between is signed both ways`() {
        assertEquals(364L, DateTimeMath.daysBetween(date(2026, 1, 1), date(2026, 12, 31)))
        assertEquals(-364L, DateTimeMath.daysBetween(date(2026, 12, 31), date(2026, 1, 1)))
    }

    @Test
    fun `working-day stepping skips the weekend in both directions`() {
        // 2026-01-02 is a Friday, 2026-01-03 a Saturday, 2026-01-05 a Monday.
        assertEquals(date(2026, 1, 5), DateTimeMath.addWorkingDays(date(2026, 1, 2), 1))
        assertEquals(date(2026, 1, 2), DateTimeMath.addWorkingDays(date(2026, 1, 5), -1))
        // Zero returns the date itself, even on a weekend — no step, no skip.
        assertEquals(date(2026, 1, 3), DateTimeMath.addWorkingDays(date(2026, 1, 3), 0))
        // Across the year-end: Thursday 2026-12-31 steps to Friday 2027-01-01.
        assertEquals(date(2027, 1, 1), DateTimeMath.addWorkingDays(date(2026, 12, 31), 1))
    }

    @Test
    fun `the ISO week belongs to its week-based year at the boundaries`() {
        assertEquals(2026 to 53, DateTimeMath.isoWeek(date(2027, 1, 1)))
        assertEquals(2026 to 1, DateTimeMath.isoWeek(date(2026, 1, 1)))
    }

    @Test
    fun `date parsing is strict ISO and never rolls a bad day into the month`() {
        assertNull(DateTimeMath.parseDate("2026-02-30"))
        assertNull(DateTimeMath.parseDate("2026-1-1"))
        assertEquals(date(2026, 1, 1), DateTimeMath.parseDate("2026-01-01"))
        assertEquals(date(2000, 2, 29), DateTimeMath.parseDate("2000-02-29"))
        assertNull(DateTimeMath.parseDate("2026-02-29"))
    }

    @Test
    fun `an empty first date refuses the whole card`() {
        val answers = DateTimeCore.answers(DateTimeUiState())
        assertNotNull(answers.refusal)
        assertNull(answers.age)
        assertNull(answers.daysBetween)
        assertNull(answers.shifted)
        assertNull(answers.isoWeek)
        assertNull(answers.dayOfYear)
    }

    @Test
    fun `the answers read first to second and describe the first`() {
        val answers = DateTimeCore.answers(
            DateTimeUiState(firstText = "2000-02-29", secondText = "2026-02-28", workdaysText = "1"),
        )
        assertEquals("25 years, 11 months, 30 days", answers.age)
        // 9 496 days: 26 years to 2026-02-28's eve, with the six intervening leap days.
        assertEquals("+9496", answers.daysBetween)
        // 2000-02-29 was a Tuesday; one working day on is Wednesday 2000-03-01.
        assertEquals("2000-03-01 (Wed)", answers.shifted)
        assertEquals("2000-W09", answers.isoWeek)
        assertEquals("60", answers.dayOfYear)
        assertNull(answers.refusal)
    }

    @Test
    fun `an unparseable second date leaves age and days between unanswered without refusing`() {
        val answers = DateTimeCore.answers(DateTimeUiState(firstText = "2026-01-01"))
        assertNull(answers.age)
        assertNull(answers.daysBetween)
        assertNotNull(answers.shifted)
        assertNull(answers.refusal)
    }

    @Test
    fun `workdays beyond the cap refuse the shift rather than loop`() {
        val answers = DateTimeCore.answers(
            DateTimeUiState(firstText = "2026-01-01", workdaysText = "36501"),
        )
        assertNull(answers.shifted)
        assertNotNull(answers.refusal)
        // The rest of the card still answers: the refusal is about the shift.
        assertEquals("2026-W01", answers.isoWeek)
    }

    @Test
    fun `SetToday replaces only its own field with the ISO form`() {
        val start = DateTimeUiState(firstText = "2026-01-01")
        val after = DateTimeCore.reduce(start, DateTimeAction.SetToday(DateTimeField.SECOND, date(2026, 12, 31)))
        assertEquals("2026-01-01", after.firstText)
        assertEquals("2026-12-31", after.secondText)
    }

    @Test
    fun `digits edit only the workdays field`() {
        var state = DateTimeUiState(focused = DateTimeField.FIRST)
        state = DateTimeCore.reduce(state, DateTimeAction.Digit("5"))
        assertEquals("0", state.workdaysText)
        state = DateTimeCore.reduce(state, DateTimeAction.FocusField(DateTimeField.WORKDAYS))
        state = DateTimeCore.reduce(state, DateTimeAction.Digit("7"))
        assertEquals("7", state.workdaysText)
        state = DateTimeCore.reduce(state, DateTimeAction.Backspace)
        assertEquals("", state.workdaysText)
    }

    @Test
    fun `the converter decimal spec maps to nothing for dates`() {
        val specs = ConverterTables.converter.flatten()
        assertNull(dateTimeActionFor(specs.single { it.label == "." }))
        assertEquals(DateTimeAction.Digit("5"), dateTimeActionFor(specs.single { it.label == "5" }))
        assertEquals(DateTimeAction.ToggleSign, dateTimeActionFor(specs.single { it.label == "±" }))
        assertEquals(DateTimeAction.Backspace, dateTimeActionFor(specs.single { it.label == "⌫" }))
        assertEquals(DateTimeAction.ClearField, dateTimeActionFor(specs.single { it.label == "AC" }))
    }
}
