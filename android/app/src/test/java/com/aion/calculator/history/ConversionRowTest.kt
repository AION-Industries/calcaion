package com.aion.calculator.history

import com.aion.calculator.core.SettledConversion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The converter's row and the whole of the identity and eviction rule, **and the reason they are in one file
 * rather than two.**
 *
 * ## What is here and what is not, and `RoomOnJvmTest` is the line between them
 *
 * **The entity's *data* and the function that decides which rows survive are both here; the table Room builds
 * from the annotations is not.** `@Entity`, `@ColumnInfo` and `@PrimaryKey` are `AnnotationRetention.BINARY` in
 * androidx, so there is nothing at runtime to reflect over — `HistoryRowTest`'s KDoc makes this point for the
 * calculator's row and it is exactly as true of this one. **The schema is verified by `kspDebugKotlin`,** which
 * fails the build if the entity is not a legal one, **and that is a different kind of evidence from a test.**
 *
 * **[upsertConversion] is here because it is a pure function, and that is §9.2's whole arrangement:** a real
 * SQLite is unreachable from `:app`'s JVM tests, so the logic that matters lives in Kotlin where a JVM suite can
 * drive it, and [ConversionDao] is a shell that hands it a row. **Every assertion in this file is therefore a
 * claim about the rule rather than about the SQL** — which is the point of the split, not a limitation of it.
 *
 * ## Why this file existed when it did, stated as the record
 *
 * **The three identity cases below are §12.2's list and they had no test at all** — the function was written,
 * KDoc'd as "a pure function a JVM suite reaches", and reached by nothing, which is the `seam that looks wired
 * and carries nothing` shape this project has refused three times. **The KDoc claims were not false; they were
 * unbacked**, and a claim about a test that does not exist is the thing `HistoryStore`'s KDoc warns about when it
 * separates the two rejections. Writing these three cases is what turns the arrangement into the fact it claims.
 */
class ConversionRowTest {

    /**
     * **The row a settled conversion becomes, with its own five fields carried across unaltered.**
     *
     * **The instant is a parameter and not a clock in the body, and the reason is the same one
     * `HistoryRow.of` gives:** a test that cannot choose an instant cannot assert an ordering, and
     * [upsertConversion]'s *whole* rule is an ordering. **The default is the clock, so the one production
     * caller passes nothing** — and the fact that the clock is the default is what this assertion protects,
     * because a mapping that stamped its own second clock would make the eviction untestable for the reason it
     * is pure.
     */
    @Test
    fun `a settled conversion becomes a row carrying its own fields and the instant it was given`() {
        val settled = settled(expression = "1000 km", preview = "621.371192237 mi")
        val row = ConversionRow.of(settled, INSTANT)

        assertEquals("the category is the slug, never a caption", "length", row.categoryId)
        assertEquals("and the pair's second half is the source symbol", "km", row.fromUnitSymbol)
        assertEquals("the expression as the user had it", "1000 km", row.expression)
        assertEquals("the bounded preview is not re-formatted on the way in", "621.371192237 mi", row.preview)
        assertFalse("and the truncation flag is stored rather than re-derived", row.previewTruncated)
        assertEquals("the instant the store was handed", INSTANT, row.updatedAt)
    }

    /**
     * **A row whose preview *was* cut keeps the mark, and that is §9.3's "nothing pretends to be whole".**
     *
     * **The alternative — re-deriving the flag from `preview.length` on read — would work today and be wrong the
     * day the bound moves**, silently: a preview landing exactly on the bound would read as truncated and one a
     * character short would not. **This assertion is about the flag surviving the mapping**, which is the half
     * that a reader of the table depends on.
     */
    @Test
    fun `a truncated preview is stored marked, and the mark is not re-derived`() {
        val row = ConversionRow.of(settled(preview = CUT_PREVIEW, previewTruncated = true), INSTANT)

        assertTrue("the flag is carried across as true", row.previewTruncated)
        assertEquals("and the cut string is stored as it arrived, ellipsis and all", CUT_PREVIEW, row.preview)
    }

    /**
     * **O5's two numbers, and they are two numbers rather than one.**
     *
     * **[SHOWN] is what [ConversionDao.recent] asks for and [LIMIT] is what [upsertConversion] keeps**, and one
     * number would mean either a list that drew 10 000 rows or a table that kept 200. **§9.3's argument for the
     * large cap is that the list is meant to be searched rather than scrolled**, which is what makes the small
     * one the honest answer to "what does a screen draw".
     *
     * **Asserting the constants is not a tautology:** they are read by the read query's `LIMIT` and by the
     * eviction's, so a test that wrote `10000` out in two places would be two copies of the requirement agreeing
     * by comment. **This asserts that the one place the requirement lives still says it.**
     */
    @Test
    fun `ten thousand are kept and two hundred are shown`() {
        assertEquals("the stored cap", 10_000, ConversionRow.LIMIT)
        assertEquals("and the cap the sheet draws", 200, ConversionRow.SHOWN)
    }

    /**
     * **The same `(categoryId, fromUnitSymbol)` is replaced, and that is §9.1's "one row per settled
     * conversion, not per keypress" as a fact about a list.**
     *
     * **Typing `1`, then `1000`, then `1000 km` is three writes and must leave one row**, and the reason it
     * does is that the key is the pair and the writer filters the old row *before* appending the new one. **A
     * writer that appended and deduplicated afterwards would have had to compare two whole rows**, and §9.1's
     * rule is about the *key*, not about equality of content: two different conversions of the same pair are the
     * same row.
     *
     * **The pair and not either half is asserted too, and that is the half with teeth.** A key on
     * `categoryId` alone would collapse Length's seventeen source units into one row; a key on `fromUnitSymbol`
     * alone would collapse `km` in Length and `km` in Speed. **Either mistake would still pass the first
     * assertion below**, so the second pair of rows is what makes this a claim about a composite key.
     */
    @Test
    fun `the same identity pair replaces its row rather than appending a second`() {
        val first = ConversionRow.of(settled(expression = "1 km"), 1L)
        val typed = ConversionRow.of(settled(expression = "1000 km"), 2L)

        val rows = upsertConversion(listOf(first), typed)

        assertEquals("three keystrokes leave one row, not three", 1, rows.size)
        assertEquals("and it is the newest write", "1000 km", rows.first().expression)

        val otherUnit = ConversionRow.of(settled(expression = "1000 mi", fromUnitSymbol = "mi"), 3L)
        val otherCategory = ConversionRow.of(settled(expression = "20 °C", categoryId = "temperature"), 4L)

        val withTheOtherUnit = upsertConversion(rows, otherUnit)
        val withTheOtherCategory = upsertConversion(withTheOtherUnit, otherCategory)

        assertEquals("a different source unit is a different row", 2, withTheOtherUnit.size)
        assertEquals(
            "and so is the same symbol in another category, which is I2's alias question and the reason the " +
                "key is a pair rather than a symbol",
            3,
            withTheOtherCategory.size,
        )
    }

    /**
     * **A different key is appended at the front, because the list is read newest-first.**
     *
     * **The order is the assertion, and it is this function's own rather than SQL's** — [ConversionDao.recent]
     * asks SQLite for `ORDER BY updatedAt DESC` and this list is what a caller holding it in memory would show.
     * **They must agree about which end is the top**, and a sort that put the newest last would be a silent
     * disagreement between the two readers of the same rule.
     *
     * **The timestamps are distinct on purpose.** Two conversions settled inside one millisecond have no defined
     * order in either reader — [ConversionDao.recent]'s KDoc records that and declines to fix it with a
     * tie-breaker — **so this test asserts the order that *is* defined and says nothing about the one that is
     * not.**
     */
    @Test
    fun `a new row is appended and the list comes back newest first`() {
        val older = ConversionRow.of(settled(expression = "1 km"), 1_000L)
        val newer = ConversionRow.of(settled(expression = "5 mi", fromUnitSymbol = "mi"), 2_000L)
        val newest = ConversionRow.of(settled(expression = "9 nm", fromUnitSymbol = "nm"), 3_000L)

        val rows = upsertConversion(listOf(older, newer), newest)

        assertEquals("three rows and no eviction at this size", 3, rows.size)
        assertEquals("newest first", listOf("9 nm", "5 mi", "1 km"), rows.map { it.expression })
    }

    /**
     * **Over the cap the *oldest* go, by time rather than by insertion order — and that distinction is the whole
     * reason the sort is before the cut.**
     *
     * **A converter row's position moves every time the user pauses**, so a table evicted by insertion order
     * would throw away the conversion somebody has been editing all afternoon while keeping four they typed once
     * **and it would do that without any row looking wrong.** The construction here is the case that separates
     * the two readings: the row written *first* carries the *earliest* instant, and the row written *last*
     * carries a middle one — so a cap of two evicts the first-written row, and keeps the middle-instant row over
     * the newest write only because the other row's instant is later still.
     *
     * **A small explicit limit is the parameter, not a second rule:** `limit` is [upsertConversion]'s third
     * argument and defaults to [ConversionRow.LIMIT], so the *rule* under test — sort newest-first, then cut
     * from the tail — is the same rule at 10 000 as at 2. **The default is asserted to be a no-op at this size
     * rather than exercised at ten thousand rows**, because a test that built 10 001 of them would be testing the
     * heap rather than the ordering.
     */
    @Test
    fun `the cap cuts the oldest by time rather than by insertion order`() {
        val firstWritten = ConversionRow.of(settled(expression = "1 km"), 1_000L)
        val laterInstant = ConversionRow.of(settled(expression = "2 mi", fromUnitSymbol = "mi"), 3_000L)
        val lastWritten = ConversionRow.of(settled(expression = "3 nm", fromUnitSymbol = "nm"), 2_000L)

        val kept = upsertConversion(listOf(firstWritten, laterInstant), lastWritten, limit = 2)

        assertEquals("two rows survive", 2, kept.size)
        assertEquals("and the first-written row is the one that went, because its instant was the earliest",
            listOf("2 mi", "3 nm"), kept.map { it.expression })
        assertEquals("the same three rows are untouched at the production cap", 3, upsertConversion(listOf(firstWritten, laterInstant), lastWritten).size)
    }

    /** A settled conversion to vary, so each test reads as one fact rather than six strings. */
    private fun settled(
        categoryId: String = "length",
        fromUnitSymbol: String = "km",
        expression: String = "1 km",
        preview: String = "0.621371192237 mi",
        previewTruncated: Boolean = false,
    ) = SettledConversion(categoryId, fromUnitSymbol, expression, preview, previewTruncated)

    private companion object {
        /** A fixed instant, so nothing here depends on the clock. */
        const val INSTANT = 1_726_000_000_000L

        /** A preview that ended mid-number, which is the only shape §9.3's mark is for. */
        const val CUT_PREVIEW = "0.00000000000003240779289 pc, 1,000.000000000000 km, 621.371192237…"
    }
}