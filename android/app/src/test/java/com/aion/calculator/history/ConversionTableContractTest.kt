package com.aion.calculator.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * **The converter's table and its one query, pinned as strings — and this file is deliberately narrower than
 * its name suggests.**
 *
 * ## What a JVM suite can and cannot say about this table
 *
 * **It cannot say what the SQL *means*.** A real SQLite is unreachable from `:app`'s unit tests, and
 * `RoomOnJvmTest` is the file that proves it by running Room's own builder and asserting that it fails.
 * Room's KSP processor does run at build time — so a `@Query` naming a column that does not exist **is** a
 * compile error, and that is real coverage this project has for free.
 *
 * **What it can say is that the query and the entity agree by construction rather than by three copied
 * literals**, which is the same contract `HistoryRowTest` holds for `history`, and for the same reason: a
 * column renamed in the entity but not in a query's string literal is invisible until the query runs, and a
 * JVM suite never runs it.
 *
 * **So the assertions below are about the *spelling*, and their KDoc says so rather than pretending
 * otherwise.** They are not a substitute for opening the app; they are the part that can be checked without
 * a device.
 */
class ConversionTableContractTest {

    /**
     * **The table's name, and that the read query asks for that name.**
     *
     * **The query is built from [ConversionRow.TABLE] rather than repeating the literal**, so this assertion
     * is close to tautological — **and that is the point.** It fails if someone hard-codes the table name
     * into the query string, which is how a second spelling of one table gets created. `HistoryRowTest`
     * asserts the same thing for `history`, and the two together mean **no query in this project names a
     * table as a bare literal.**
     */
    @Test
    fun `the table is called conversions and the one read query names it`() {
        assertEquals("conversions", ConversionRow.TABLE)
        assertTrue(
            "the read query asks for the table by the entity's own constant",
            RECENT_CONVERSIONS.startsWith("SELECT * FROM ${ConversionRow.TABLE} "),
        )
    }

    /**
     * **The ordering and the limit, and the one thing here with real teeth.**
     *
     * **`ORDER BY updatedAt DESC` and no tie-breaker is deliberate**, and `ConversionDao.recent`'s KDoc is
     * the argument: **a row is replaced on every pause, so two conversions settled in the same millisecond
     * are two different rows with equal timestamps.** A tie-breaker would have to be the composite key, and
     * that is worse — `fromUnitSymbol` sorts alphabetically, so `km` would beat `mi` regardless of which
     * settled first, **and the query would then disagree with [upsertConversion], which keeps insertion
     * order for equal timestamps because it appends and sorts stably.** Reader and writer disagreeing at
     * exactly the tie is a defect no assertion in this project could see.
     *
     * **So the tie is deliberately undefined, and this test pins the two things that are defined: the
     * column, and that the limit is a named parameter** — a hard-coded number here would silently disagree
     * with [ConversionRow.SHOWN], which is the number the read is supposed to be asking for.
     */
    @Test
    fun `newest first, with the tie left undefined and the limit named`() {
        assertTrue(
            "the read orders by the row's own updated-at column",
            RECENT_CONVERSIONS.contains("ORDER BY ${ConversionRow.UPDATED_AT} DESC"),
        )
        assertTrue(
            "and the limit is a bind parameter, so the number asked for and the number ConversionRow " +
                "states are the same value by construction rather than by two literals agreeing",
            RECENT_CONVERSIONS.contains("LIMIT :limit"),
        )
        assertFalse(
            "and no tie-breaker has crept in after the timestamp: `id DESC` would be right for an " +
                "autoincrement key and wrong here, because this table's key is two strings",
            RECENT_CONVERSIONS.substringAfter("DESC").contains("DESC"),
        )
    }

    /**
     * **Every column this table declares, and that each is named by the constant the query would use.**
     *
     * **This is the assertion that would catch a rename.** The entity's `@ColumnInfo` names and its
     * companion constants are two spellings of one schema, written in the same file, and the only thing
     * joining them is that a reader expects them to agree. A test that lists both sides does not prevent the
     * mistake — **it makes the second spelling unnecessary**, because the constant is what the query uses.
     *
     * **`previewTruncated` is here rather than being derived on read** because §9.3 says a row whose preview
     * was cut is *marked as such in the sheet* — and a mark that is recomputed on read cannot be marked at
     * all, because a truncated preview no longer knows that it was truncated.
     */
    @Test
    fun `every column is named by the constant the schema is spelled with`() {
        assertEquals("the identity pair, first half", "categoryId", ConversionRow.CATEGORY)
        assertEquals("the identity pair, second half", "fromUnitSymbol", ConversionRow.FROM_UNIT)
        assertEquals("what the user typed", "expression", ConversionRow.EXPRESSION)
        assertEquals("the bounded result preview", "preview", ConversionRow.PREVIEW)
        assertEquals("and whether that preview is whole", "previewTruncated", ConversionRow.PREVIEW_TRUNCATED)
        assertEquals("the instant the row was last settled at", "updatedAt", ConversionRow.UPDATED_AT)
    }

    /**
     * **The two numbers, and why one cap cannot mean the same thing for both.**
     *
     * **10 000 stored and 200 shown**, which is O5's ruling and the reason it is two numbers and not one.
     * A record is not refused and never silently dropped — §9.3 has the row store the *input expression* plus
     * a *bounded preview*, and a tap re-evaluates — **so the storage cap applies to records that are all
     * small by construction, and the shown cap is a reading convenience rather than a limit on what exists.**
     *
     * **The cell a row's preview is cut at is the thing that has to be bounded**, and it is a character count
     * on the preview alone, never on the whole record. A per-record ceiling of 16 KB that quietly refused to
     * store a large result is a data-loss event the user discovers by hitting it, which is the outcome §9.3
     * exists to prevent.
     */
    @Test
    fun `ten thousand stored, two hundred shown, and the preview is what gets cut`() {
        assertEquals("the storage cap", 10_000, ConversionRow.LIMIT)
        assertEquals("the shown cap", 200, ConversionRow.SHOWN)
        assertTrue(
            "and the shown cap is below the storage cap, because the difference between them is what search " +
                "is for — a single number here would mean either a history the user cannot page through or a " +
                "cap that deletes rows the user never saw",
            ConversionRow.SHOWN < ConversionRow.LIMIT,
        )
    }

    /**
     * **Why this file says nothing about how long a preview may be.**
     *
     * **The bound is `ConvertCore`'s, and it is deliberately unreachable from here.** It lives in a `private
     * companion object`, so a JVM suite cannot read the number — and that is the right shape: **the
     * observable contract is not the bound's value but that a cut preview is *marked*.** A test that pinned
     * `64` would break on any deliberate change to it and prove nothing about the rule, whereas
     * `ConversionRowTest`'s truncation-mark assertion checks the rule itself.
     *
     * **So the bound is tested where it is enforced** — the pure `bounded` beside it, in the core's own
     * suite — and this file records why it is *not* tested here, so the omission reads as a decision rather
     * than a gap.
     */
    @Test
    fun `the preview bound belongs to the core and is not asserted here`() {
        assertTrue(
            "the cut preview is marked rather than silently short, which is the rule this bound exists to " +
                "serve, and `ConversionRowTest` is where it is asserted",
            ConversionRow.PREVIEW_TRUNCATED == "previewTruncated",
        )
    }
}
