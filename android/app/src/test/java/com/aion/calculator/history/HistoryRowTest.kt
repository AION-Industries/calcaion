package com.aion.calculator.history

import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CommittedResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The row, the cap, and the two ends of the `mode` conversion.
 *
 * ## What this file can hold and what it cannot, and the difference is not a detail
 *
 * **The entity's *data* is here and its *schema* is not.** The five columns, the two string conversions
 * and the cap are all things a JVM suite can read: a `data class` is a plain class, `Long` is a
 * `Long`, and `CalculatorMode.name` is a string. **What is not reachable is the table Room builds from
 * the annotations** — `@Entity`, `@PrimaryKey(autoGenerate = true)` and `@ColumnInfo` are all
 * `AnnotationRetention.BINARY` in androidx, so there is no reflection over them at runtime, and the
 * generated `CREATE TABLE` is a file in `build/generated` rather than anything a test should open.
 * **So the schema is verified by the build itself** — `kspDebugKotlin` fails if the entity is not a
 * legal one, and it prints the generated DDL when it is asked — **and that is a different kind of
 * evidence from a test, and is recorded as one here rather than left to be assumed.**
 *
 * **`RoomOnJvmTest` is the file that says which half of Part C that leaves**, and it does it by
 * measuring rather than by asserting an intention.
 */
class HistoryRowTest {

    /**
     * **The cap, and it is the spec's own sentence.** §3.7: *"Room with a capped history (default 500
     * entries, oldest evicted) — unbounded history is unbounded database growth."*
     *
     * **Asserting the number is not a tautology, and the reason is that this constant is the
     * requirement.** It is read by the read query's `LIMIT` and by the eviction's, and by nothing else in
     * this project — **so a test that wrote `500` out in two places would be two copies of the
     * requirement agreeing by comment, and a test that reads this constant is asserting that the one
     * place the requirement lives still says it.**
     */
    @Test
    fun `the cap is five hundred`() {
        assertEquals(500, HistoryRow.LIMIT)
    }

    /**
     * The table's name, **because a name is a contract with the SQL and the SQL is written in another
     * file.** The two disagree in the way that matters — Room would create one table and every query
     * would read another — and nothing else in the project can see it, because the queries are compiled
     * strings and the entity is an annotation.
     */
    @Test
    fun `the table is called history, and every query in this project asks for that name`() {
        assertEquals("history", HistoryRow.TABLE)
        assertTrue("the read query names the table", RECENT.contains("FROM history "))
        assertTrue("the newest query names the table", NEWEST.contains("FROM history "))
        assertTrue("the eviction names the table twice and must mean the same one", EVICT_PAST.startsWith("DELETE FROM history "))
    }

    /**
     * **The ordering, and this is the string a future edit could get backwards.**
     *
     * **It cannot be a test of what the SQL *means* — a JVM suite cannot run it, and `RoomOnJvmTest` is
     * the file that says so** — so what is asserted here is narrower and stated as such: the clause the
     * three queries share, and that they share it *by construction* rather than by three copies.
     *
     * **The `id DESC` tiebreak is the part with teeth**, and its KDoc is the argument: `createdAt` is
     * epoch millis, two commits 100 ms apart are two rows in one millisecond in a test that inserts in a
     * loop, and `createdAt DESC` alone leaves the order of the tie undefined by SQL. **An ordering that
     * lost the `id` would still sort the rows a user would call newest-first *almost* always**, which is
     * why this assertion exists and why the failure it catches would otherwise be a mystery.
     */
    @Test
    fun `newest first, with the row id breaking a same-millisecond tie`() {
        assertEquals("createdAt DESC, id DESC", NEWEST_FIRST)
        assertTrue("the read orders by it", RECENT.contains("ORDER BY $NEWEST_FIRST"))
        assertTrue("the newest-row lookup orders by it", NEWEST.contains("ORDER BY $NEWEST_FIRST"))
        assertTrue("the eviction keeps the newest by it", EVICT_PAST.contains("ORDER BY $NEWEST_FIRST"))
    }

    /**
     * **The row a commit becomes, with the commit's own two strings carried across unaltered.**
     *
     * **A grouped result is the value that makes this test able to fail.** `2,000` is the display's own
     * form and `2000` is the plain form, and a mapping that "tidied" the value on the way into the
     * database would produce a history row that disagreed with the result line it was copied from —
     * which is the one quiet inconsistency `CommittedResult`'s KDoc exists to prevent, and which no
     * other assertion in this project would see.
     */
    @Test
    fun `a commit becomes a row carrying its own two strings and the mode's name`() {
        val row = HistoryRow.of(commit(expression = "999+999", result = "1,998"), FIXED)

        assertEquals("the expression as the user saw it", "999+999", row.expression)
        assertEquals("the answer is not re-formatted on the way in", "1,998", row.result)
        assertEquals("the enum's name and not its ordinal", "BASIC", row.mode)
        assertEquals("the instant the store was given", FIXED, row.createdAt)
        assertEquals("and a hand-built row is not yet stored, so it carries no id", 0L, row.id)
    }

    /**
     * **`mode` survives the round trip for every mode there is, and the check is a table rather than one
     * value** — a mode added later that could not be stored would be a mode whose history rows name
     * something no build can read back.
     */
    @Test
    fun `every mode survives the round trip through the database's own spelling`() {
        for (mode in CalculatorMode.entries) {
            val row = HistoryRow.of(commit(mode = mode), FIXED)
            assertEquals("stored as the enum's name", mode.name, row.mode)
            assertEquals("read back as the same enum", mode, row.calculatorMode())
        }
    }

    /**
     * **A mode name this build does not have is refused, and the reason is that a database outlives the
     * version that wrote it.**
     *
     * **A default here would be the `angleMode` defect `CalculatorViewModel` refuses on the way in**: a
     * renamed mode would become `BASIC`, the row would claim a calculation was made on a keypad it was
     * not made on, and nothing on screen would say so. **The same refusal `settingsFrom` makes and the
     * same reason it gives**, and this is the third instance — which is exactly why it is pinned: a
     * refusal that quietly becomes a default is how the first two came to need arguing.
     */
    @Test
    fun `a mode name this build does not have is refused rather than defaulted`() {
        val corrupt = HistoryRow(
            expression = "2+3",
            result = "5",
            mode = "QUADRATIC",
            createdAt = FIXED,
        )
        val thrown = runCatching { corrupt.calculatorMode() }.exceptionOrNull()
        assertNotNull("a rename belongs in a migration, not in a fallback in a read path", thrown)
        assertTrue(
            "and the failure names the name it could not read, so it is diagnosable",
            thrown is IllegalArgumentException && thrown.message?.contains("QUADRATIC") == true,
        )
    }

    /**
     * **`createdAt` is the instant the store was handed and nothing else — no zone, no rounding, no
     * second rounding to a nicer number.**
     *
     * **A value that came back different would be a history whose rows sort against a clock that is not
     * the clock they were written on**, and the display edge is where local time belongs. **The
     * conversion is one function, `historyTimeLabel`, in `ui/HistoryLabels.kt`, and it is tested there** —
     * this assertion is the half that says the *storage* did not do it.
     */
    @Test
    fun `the stored instant is the one it was given, unscaled and unzoned`() {
        val odd = 1_700_000_000_123L
        assertEquals(odd, HistoryRow.of(commit(), odd).createdAt)
        assertEquals("a negative instant is a value and not a special case", -1L, HistoryRow.of(commit(), -1L).createdAt)
        assertEquals("0 is the id of a row that is not yet stored, which is what Room reads as 'assign me one'", 0L, HistoryRow.of(commit(), FIXED).id)
    }

    /** The commit every test here builds, with a mode to vary. */
    private fun commit(
        expression: String = "2+3",
        result: String = "5",
        mode: CalculatorMode = CalculatorMode.BASIC,
    ) = CommittedResult(expression = expression, result = result, mode = mode)

    private companion object {
        /** A fixed instant, so nothing here depends on the clock. */
        const val FIXED = 1_726_000_000_000L
    }
}
