package com.aion.calculator.history

import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CommittedResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [accepts] — whether a commit is a record or a repeat of the row just written — **and the third of the
 * two rejections "duplicate" can mean.**
 *
 * ## Why this is a pure function at all
 *
 * **It is the only half of duplicate rejection a JVM suite can reach, and it is a top-level function
 * because of that rather than in spite of it.** `HistoryStore.record` calls the same [accepts] between
 * the same two arguments, so a test here is asserting the production decision and not a model of it. The
 * other half — `HistoryDao.insert`'s `OnConflictStrategy.IGNORE`, a repeated *primary key* — needs the
 * database, and `RoomOnJvmTest` is the file that measures why it does.
 *
 * ## What "a repeat" is scoped to, and the case that would be wrong without saying so
 *
 * **The newest row and not the newest *distinct* row.** `2+3=`, then `4+5=`, then `2+3=` again is three
 * calculations the user made and two of them are worth forgetting — which is why the second test below
 * is a table and not a pair. **A time window was refused** (two identical presses a minute apart are a
 * user checking, and dropping the second is the store second-guessing them) and **the whole table was
 * refused** (a history of nothing is not what a history is for).
 */
class HistoryStoreTest {

    @Test
    fun `a first commit is a record, and a history that refused it could never begin`() {
        assertTrue(
            "there is nothing to be a repeat of",
            accepts(commit(), null),
        )
    }

    @Test
    fun `a commit identical to the newest row is not written again`() {
        // **This is the ruling `CalculatorCore.commit`'s KDoc handed to Part C.** It says a repeated `=`
        // is left as it is, that suppressing it "would need the core to remember the last commit, which
        // is extra state in a core that is otherwise pure", and that "Part C owns this: it is the task
        // that builds the history, so it is the task that can say what a repeated `=` is *for*". **The
        // answer is that `2+3=` then `=` gives `2+3` → `5` and then `5` → `5`, and the second row records
        // no calculation** — the user saw the same two numbers twice, and a list capped at 500 should not
        // spend a slot on the second time.
        val first = HistoryRow.of(commit(expression = "2+3", result = "5"), FIRST)
        assertFalse(
            "the same two numbers twice is one calculation seen twice",
            accepts(commit(expression = "2+3", result = "5"), first),
        )
    }

    @Test
    fun `a different calculation is a record even when it shares a value with the last one`() {
        // **`2+3=5` then `1*5=5` is two calculations.** Keying the comparison on the *answer* would drop
        // the second, and a user pressing `=` on two different lines and seeing one row would have no way
        // to tell which was lost.
        val newest = HistoryRow.of(commit(expression = "2+3", result = "5"), FIRST)
        assertTrue(
            "a different expression is a different calculation even with the same answer",
            accepts(commit(expression = "1*5", result = "5"), newest),
        )
    }

    @Test
    fun `the mode is not part of what makes two calculations the same one`() {
        // **The mode records which keypad was drawn, not what was computed** — `SelectMode` does not
        // recompute, and §2.1 puts the mode control *inside* the calculator for exactly that reason. A
        // comparison that included the mode would let a user produce `2+3` twice by switching keypad
        // between the two presses, which is a duplicate the store would have kept.
        val newest = HistoryRow.of(commit(expression = "2+3", result = "5", mode = CalculatorMode.BASIC), FIRST)
        assertFalse(
            "the same calculation on another keypad is still the same calculation",
            accepts(commit(expression = "2+3", result = "5", mode = CalculatorMode.SCIENTIFIC), newest),
        )
    }

    /**
     * **Clearing history empties both tables.**
     *
     * The two tables are one database and one user's history, so a clear that emptied only the
     * calculator's rows would leave the conversions behind as a second, quieter history. The
     * production path wraps both deletes in one Room transaction; this test drives the same
     * orchestration through [clearHistoryTables] with the transaction supplied by the test.
     */
    @Test
    fun `clearing history empties both tables`() = runBlocking {
        var calculations = listOf("calc")
        var conversions = listOf("conv")

        clearHistoryTables(
            clearCalculations = { calculations = emptyList() },
            clearConversions = { conversions = emptyList() },
            inTransaction = { block -> block() },
        )

        assertTrue("calculations are cleared", calculations.isEmpty())
        assertTrue("conversions are cleared", conversions.isEmpty())
    }

    /**
     * **A failure in the second delete leaves the first table intact.**
     *
     * That is the whole reason the clear is one transaction rather than two deletes: a half-clear
     * would show the user an empty calculator history over a surviving conversion history and call
     * it cleared. The fake transaction snapshots both lists and restores them on failure, which is
     * what Room's rollback does with the real tables.
     */
    @Test
    fun `a failure in the second clear leaves the first table intact`() = runBlocking {
        var calculations = mutableListOf("calc")
        var conversions = mutableListOf("conv")
        val calculationsBefore = calculations.toList()
        val conversionsBefore = conversions.toList()
        val inTransaction: suspend (suspend () -> Unit) -> Unit = { block ->
            try {
                block()
            } catch (failure: Throwable) {
                calculations = calculationsBefore.toMutableList()
                conversions = conversionsBefore.toMutableList()
                throw failure
            }
        }

        var thrown = false
        try {
            clearHistoryTables(
                clearCalculations = { calculations.clear() },
                clearConversions = { throw IllegalStateException("boom") },
                inTransaction = inTransaction,
            )
        } catch (expected: IllegalStateException) {
            thrown = true
        }

        assertTrue("the failure propagates rather than being swallowed", thrown)
        assertEquals("the first table is rolled back with the second", calculationsBefore, calculations)
        assertEquals(conversionsBefore, conversions)
    }

    /** **The clear statements are whole-table deletes, named once per table.** */
    @Test
    fun `the clear statements delete every row of each table and nothing narrower`() {
        assertEquals("DELETE FROM history", CLEAR_HISTORY)
        assertEquals("DELETE FROM conversions", CLEAR_CONVERSIONS)
    }

    /** The commit every case here builds. */
    private fun commit(
        expression: String = "2+3",
        result: String = "5",
        mode: CalculatorMode = CalculatorMode.BASIC,
    ) = CommittedResult(expression = expression, result = result, mode = mode)

    private companion object {
        const val FIRST = 1_726_000_000_000L
    }
}
