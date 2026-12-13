package com.aion.calculator.ui

import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.history.ConversionRow
import com.aion.calculator.history.HistoryRow
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The display edge: a stored instant to a readable stamp, and a stored mode name to a caption.
 *
 * ## Why this file exists rather than a line in the composable
 *
 * **`:app` has no Compose UI testing, so the two conversions a history row needs are the two pieces of
 * it that can be made testable — and they are made testable.** Storage is epoch millis; *display* is the
 * user's local time and their own locale. **The conversion is here and nowhere else**, which is the
 * rule the brief states and the one thing about a history list that can be checked without a screen.
 *
 * **The gap between the two assertions in the second test is deliberate and is not hidden**: which
 * format a stamp gets is pinned exactly, and the *rendering* of that format is a localized string a
 * machine's locale is not a phone's — so the test asserts that the two branches differ and are
 * non-blank rather than pinning English text that would only be true on this machine.
 */
class HistoryLabelsTest {

    /**
     * **A row from today is a time and a row from any other day is a date and a time, and the boundary
     * is a calendar day rather than a number of milliseconds.**
     *
     * **The two cases a threshold-in-millis implementation gets wrong are both here.** A row 200 ms
     * before midnight and a row 200 ms after it are 400 ms apart and are on different days, so any
     * "same day if within 24 hours" rule calls them the same. And a row at 23:50 today against a "now"
     * of 00:10 tomorrow is 20 minutes apart and is *not* the same day, which the sub-second case above
     * misses. **The zone is passed explicitly so the test does not depend on where it runs**, and the
     * difference between the two zones in the second case is the same point about a row written before a
     * flight and read after it.
     */
    @Test
    fun `a stamp is today or an earlier day, by the calendar and not by the clock`() {
        val utc = ZoneId.of("UTC")
        val midnight = LocalDate.of(2026, 10, 2).atStartOfDay(utc).toInstant().toEpochMilli()
        val lastNight = midnight - 200L
        val thisMorning = midnight + 200L
        val noon = midnight + 12L * 60L * 60L * 1000L

        assertEquals("two hundred milliseconds apart, either side of midnight", HistoryStamp.EARLIER, stampFor(lastNight, noon, utc))
        assertEquals("and the other side of it", HistoryStamp.TODAY, stampFor(thisMorning, noon, utc))
        assertEquals("a row from earlier today", HistoryStamp.TODAY, stampFor(noon - 60_000L, noon, utc))
        assertEquals("a row from yesterday", HistoryStamp.EARLIER, stampFor(midnight - 86_400_000L, noon, utc))

        // **The same two instants read in a zone nearly six hours ahead are a different day**, which is
        // the user's day and not the row's: one minute before UTC midnight is the previous day in UTC
        // and the same day in Kathmandu, and the row's own clock cannot be what decides that.
        val kathmandu = ZoneId.of("Asia/Kathmandu")
        assertEquals("a minute before UTC midnight is yesterday there", HistoryStamp.EARLIER, stampFor(midnight - 60_000L, midnight, utc))
        assertEquals("and the same minute is today in a zone five and three quarter hours ahead", HistoryStamp.TODAY, stampFor(midnight - 60_000L, midnight, kathmandu))
    }

    /**
     * **The two branches render differently, and neither renders nothing.**
     *
     * **Asserted as a difference and a non-blank rather than as English text**, and the reason is that
     * `ofLocalizedTime(SHORT)` follows the device: a test that asserted `14:32` would be asserting this
     * machine's locale, and a test that asserted it on a machine set to a twelve-hour locale would go
     * red for a change nobody made. **A row that drew the same string for both branches would pass a
     * count and fail a user**, and that is the only thing this assertion can see from here.
     */
    @Test
    fun `today draws a time and an earlier day draws a date with it`() {
        val utc = ZoneId.of("UTC")
        val noon = LocalDate.of(2026, 10, 2).atStartOfDay(utc).plusHours(14).plusMinutes(32).toInstant().toEpochMilli()
        val lastWeek = noon - 7L * 86_400_000L

        val today = historyTimeLabel(noon, noon, utc)
        val earlier = historyTimeLabel(lastWeek, noon, utc)

        assertTrue("today is not blank: '$today'", today.isNotBlank())
        assertTrue("and neither is an earlier day: '$earlier'", earlier.isNotBlank())
        assertNotEquals("and they are not the same string, or the date branch draws nothing", today, earlier)
    }

    /**
     * **A tool is captioned in words, and every value has one.**
     *
     * **The forced second copy went with Task 3 and what this holds is what replaced it.** It used to
     * say: *the forced second copy is recorded in `displayName`'s KDoc, `SAMPLE_MODES` is `internal` to
     * the design system, so this is the only place `:app` can put the two words.* **That is no longer a
     * reason for anything** — `SAMPLE_MODES` was published only for the segmented control and went when
     * the control did — so the surviving claim is the one that never depended on it: **what is
     * *stored* is `CalculatorMode.name` in both the saved state and the table**, `HistoryRowTest` holds
     * that round trip, and what is asserted here is the caption, which is a cosmetic claim and is
     * checked as one.
     *
     * **The count was two until the Matrix workbench**, and it is asserted rather than left open
     * precisely so that adding a tool is a visible change here: `MATRIX` is the third value, and it
     * exists where `CONVERT` deliberately does not — a matrix result is a `CommittedResult` in the
     * calculator's own table, so the value has a writer, unlike the converter's rows which carry no
     * `mode` column at all (see `displayName`'s KDoc).
     */
    @Test
    fun `a tool is captioned with a word and not with its stored name`() {
        for (mode in CalculatorMode.entries) {
            val label = mode.displayName()
            assertTrue("$mode has a caption: '$label'", label.isNotBlank())
            assertTrue(
                "and the caption is not the stored name, or a row would read SCIENTIFIC",
                label != mode.name,
            )
        }
        assertEquals("and there are three of them", 3, CalculatorMode.entries.size)
        assertEquals("Matrix", CalculatorMode.MATRIX.displayName())
    }

    /**
     * **A matrix result round-trips through storage to its caption.**
     *
     * The workbench records a settled operation as a `CommittedResult` whose `mode` is
     * [CalculatorMode.MATRIX]; [HistoryRow.of] stores its `name`, the merge reads it back, and the
     * caption the row carries is "Matrix" — not "Basic", which is what a two-branch `displayName`
     * would have painted over it. The expression and result strings pass through untouched, because
     * a history row is a record of what the user saw.
     */
    @Test
    fun `a matrix result is captioned Matrix on the merged history`() {
        val row = HistoryRow(
            expression = "det([[1, 2], [3, 4]])",
            result = "-2",
            mode = CalculatorMode.MATRIX.name,
            createdAt = 1_700_000_000_000L,
        )

        val merged = mergeHistory(listOf(row), emptyList())

        assertEquals(1, merged.size)
        assertEquals("Matrix", merged.single().caption)
        assertEquals("det([[1, 2], [3, 4]])", merged.single().expression)
        assertEquals("-2", merged.single().result)
        assertEquals(1_700_000_000_000L, merged.single().at)
    }

    /**
     * **The merged list is capped at the newest 200 rows across both tables.**
     *
     * The storage caps stay where they were — 500 calculations in [HistoryRow.LIMIT] and 10,000
     * conversions in the database — but the list a person reads is one merged list, and one list
     * needs one ceiling or it can grow to roughly 700 rows. The cap is therefore applied after the
     * newest-first merge: the 200 newest instants win, whichever table they came from.
     */
    @Test
    fun `the merged history is capped at the newest two hundred rows across both tables`() {
        val base = 1_700_000_000_000L
        val calculations = (0 until 500).map { index ->
            HistoryRow(
                expression = "calc-$index",
                result = "$index",
                mode = CalculatorMode.BASIC.name,
                createdAt = base + index,
            )
        }
        val olderConversions = (0 until 200).map { index ->
            ConversionRow(
                categoryId = "length",
                fromUnitSymbol = "m$index",
                expression = "conv-$index m",
                preview = "$index ft",
                previewTruncated = false,
                updatedAt = base - 1_000L + index,
            )
        }

        val merged = mergeHistory(calculations, olderConversions)

        assertEquals(200, HISTORY_DISPLAY_LIMIT)
        assertEquals(HISTORY_DISPLAY_LIMIT, merged.size)
        assertEquals("calc-499", merged.first().expression)
        assertEquals(base + 499L, merged.first().at)
        assertEquals(base + 300L, merged.last().at)
        assertTrue("the older conversions are beyond the merged cap", merged.none { it.caption == "Convert" })

        val recentConversions = (0 until 200).map { index ->
            ConversionRow(
                categoryId = "length",
                fromUnitSymbol = "km$index",
                expression = "recent-$index km",
                preview = "$index mi",
                previewTruncated = false,
                updatedAt = base + 10_000L + index,
            )
        }
        val mixed = mergeHistory(calculations, recentConversions)

        assertEquals(HISTORY_DISPLAY_LIMIT, mixed.size)
        assertTrue("the newest conversions win the merged cap", mixed.all { it.caption == "Convert" })
        assertEquals(base + 10_199L, mixed.first().at)
        assertEquals(base + 10_000L, mixed.last().at)
    }

    /**
     * **Rows land in Today, Yesterday and dated sections, newest first inside each one.**
     *
     * The clock and zone are injected so "today" is a fixed calendar day rather than whatever day
     * the machine happens to be on. The boundary cases are the ones that matter: a row at exactly
     * local midnight is today, and a row one minute before midnight yesterday is yesterday — a
     * threshold in milliseconds would call the second one "today" for most of the following day.
     */
    @Test
    fun `rows group into today, yesterday and earlier dated sections, newest first`() {
        val utc = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 10, 3)
        fun at(date: LocalDate, hour: Int, minute: Int): Long =
            date.atTime(hour, minute).atZone(utc).toInstant().toEpochMilli()

        val now = at(today, 12, 0)
        val todayStart = HistoryEntry(at(today, 0, 0), "today-start", "1", "Basic")
        val todayNoon = HistoryEntry(at(today, 12, 0), "today-noon", "2", "Basic")
        val yesterdayLate = HistoryEntry(at(today.minusDays(1), 23, 59), "yesterday-late", "3", "Basic")
        val older = HistoryEntry(at(today.minusDays(2), 8, 0), "older", "4", "Basic")

        val groups = groupHistoryByDay(listOf(older, yesterdayLate, todayStart, todayNoon), now, utc)

        assertEquals(3, groups.size)
        assertEquals(HistorySectionKind.TODAY, groups[0].kind)
        assertEquals(today, groups[0].date)
        assertEquals("Today", groups[0].title)
        assertEquals(listOf("today-noon", "today-start"), groups[0].entries.map { it.expression })

        assertEquals(HistorySectionKind.YESTERDAY, groups[1].kind)
        assertEquals(today.minusDays(1), groups[1].date)
        assertEquals("Yesterday", groups[1].title)
        assertEquals(listOf("yesterday-late"), groups[1].entries.map { it.expression })

        assertEquals(HistorySectionKind.EARLIER, groups[2].kind)
        assertEquals(today.minusDays(2), groups[2].date)
        assertTrue("an older section carries a dated title: '${groups[2].title}'", groups[2].title.isNotBlank())
        assertTrue(groups[2].title != "Today" && groups[2].title != "Yesterday")
        assertEquals(listOf("older"), groups[2].entries.map { it.expression })

        assertTrue(
            "sections are newest first",
            groups.zipWithNext().all { (newer, olderGroup) -> newer.date.isAfter(olderGroup.date) },
        )
    }
}
