package com.aion.calculator.history

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.aion.calculator.core.CommittedResult
import com.aion.calculator.core.CalculatorMode

/**
 * One finished calculation as the spec's table stores it: `id`, `expression`, `result`, `mode`,
 * `createdAt`. **Five columns, §3.7's five, in that order, and no sixth** — the history's only job is
 * to give a user back something they computed and threw away, and a column nothing reads is a column
 * whose next value is guessed.
 *
 * ## The four type rulings, and each is a decision with a cost
 *
 * - **[id] is Room's autoincrement [Long] and not a [UUID], and the reason is what the cap needs.**
 *   The eviction is a `DELETE … WHERE id NOT IN (SELECT id … LIMIT :keep)`, which is a statement the
 *   database can answer from an index; a text primary key would make the same statement a scan and a
 *   sort over the whole table on every `=`. **Autoincrement rather than the implicit `rowid`**, because
 *   SQLite's implicit row ids are reused after a delete of the largest row, and this table deletes its
 *   largest row every time it is full — so "the newest row" would eventually be a *reused* id and a
 *   row's identity would not be stable for as long as it is in the table.
 * - **[expression] and [result] are the two strings [CommittedResult] already carries, and that is
 *   why the formatter ran once in the core.** `CommittedResult.result` is
 *   `CalculatorUiState.result` by construction, so a history row and the result line cannot disagree.
 *   Storing a `BigDecimal` here instead would mean re-formatting on read, which is the one quiet
 *   inconsistency this class's shape exists to prevent.
 * - **[createdAt] is `Long` epoch millis, and the alternative was refused.** A `LocalDateTime` column
 *   needs a `TypeConverter`, which is a second thing to get right, a second thing to test, and — worse
 *   for a history — a value with no zone in it. **Storage is epoch and display is local, and the
 *   conversion happens at the display edge and nowhere else**: a row written in one timezone and read
 *   in another must sort by the instant, not by the wall clock, and only an instant can do that. The
 *   name is deliberately `createdAt` and not `timestamp` because nothing here stores anything but a
 *   commit time, and a column whose name leaves room for an *updated* column is a column waiting for
 *   a feature that does not exist.
 * - **[mode] is the enum's `name` as a [String], converted on read — and the column is KEPT, which is
 *   a decision this task had to make explicitly rather than default into.** `SavedStateHandle` stores
 *   `mode` and `angleMode` that way and `SettingsStore` stores five keys that way, so this is the third
 *   instance of one convention rather than a second one; an ordinal would survive a reorder of the
 *   enum's constants and a `name` would not, and the failure of an ordinal is a history row that
 *   claims a calculation was made with a tool it was not. The refusal on read is [calculatorMode]'s and
 *   is the same refusal [settingsFrom] makes, for the same reason: **a Room database outlives the version
 *   that wrote it exactly as a DataStore file does.**
 *
 * ## The `mode` column's ruling: kept, and what it means now
 *
 * **The column stays and its meaning changed, because Room has one schema version and no migration.**
 * Dropping it is free on this commit and expensive after a v1 ships — the alternative is a migration
 * nobody would remember to write — and the brief's own framing asked for an explicit choice rather than
 * an inherited one. **The choice is to keep it, with the tool's name, and here is why that is not the
 * "a column that will always hold one value is a lie" shape it looks like.**
 *
 * - **It is not always one value.** `CalculatorMode` gains a constant per tool in Phase 2 — unit
 *   conversion, matrix, geometry, graphing — and this column is the record of which of them made a
 *   calculation. The spec says so directly: a mode that names the tool "is exactly the column the
 *   history table wants".
 * - **It is already written, already read and already drawn.** `CommittedResult.mode` is copied in by
 *   [of], `calculatorMode]()` reads it, and the history list captions every row with
 *   `displayName()` — so the column has three live readers today and a fourth tool would give it a
 *   second value to distinguish. **Removing it would delete a working seam and leave Phase 2 to rebuild
 *   one.**
 * - **The honest cost, stated rather than argued away:** between this commit and Phase 2 it holds one
 *   value, so a row's caption is constant and the column costs a string per row for nothing. **That is
 *   a few hundred bytes against a capped 500-row table, and it is the cheapest half of the two-part
 *   record** — the other half is that the *type* exists at all, which is what makes the second tool a
 *   one-line addition rather than a redesign.
 *
 * **What would have justified dropping it** — and is recorded so the next reader can tell the ruling
 * was made rather than inherited — is a design in which Phase 2 replaced this table rather than added
 * to it. Nothing in the spec says that, and a migration authored deliberately by the person who renames
 * something is the shape `calculatorMode()` below already argues is where a rename belongs.
 *
 * **The caption no longer promises what the stored name means, and that is why this paragraph exists.**
 * Until Task 3 it said the mode records "which keypad was drawn"; it now records which tool, and
 * `HistoryStore`'s "not part of what makes two calculations the same one" reads the same either way
 * because a tool does not change what was computed.
 *
 * ## What the entity does not do
 *
 * **No `@Index` on [createdAt], and that is a decision rather than an oversight.** The one query that
 * could use one is the read, which is `ORDER BY createdAt DESC, id DESC LIMIT :limit` — and the index
 * that would serve it is the primary key's own. At 500 rows the sort is a bounded scan of a table
 * that fits in two pages, so an index would be a write cost paid on every `=` to save a sort nobody
 * can time. **The cap is what makes the absence of an index cheap, and the cap is
 * [LIMIT].**
 *
 * **[LIMIT] is the cap, and it is one number rather than two.** It is read by the read query's limit
 * and by the eviction's, and by nothing else — **there is no second copy of "500" in this project, and
 * a test that wants to check the cap reads this constant rather than writing the figure out**, which
 * is the whole of the answer to how two numbers in two files are kept in step. A literal in the SQL
 * would have been the other answer, and it would have been a second number that agreed by comment.
 */
@Entity(tableName = HistoryRow.TABLE)
internal data class HistoryRow(
    /**
     * Room's row id, assigned on insert and never written by a caller.
     *
     * **`0` is the value a hand-built row carries, and it is deliberately not a usable id.** A caller
     * that wants a row to be *stored* never sets it; a caller that has just read one has a real id.
     * Room treats `0` as "assign me one" for an autoincrement key, so a row built for a test with
     * `0` is a row that a store would accept, which is the right reading of a default.
     */
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = HistoryRow.ID)
    val id: Long = 0L,

    /** What the user was looking at when they pressed `=` — the ghost bracket included. */
    @ColumnInfo(name = HistoryRow.EXPRESSION)
    val expression: String,

    /** The displayed answer, the same string the result line drew. */
    @ColumnInfo(name = HistoryRow.RESULT)
    val result: String,

    /** [CalculatorMode.name] — which tool. See the class KDoc for why the column is kept. */
    @ColumnInfo(name = HistoryRow.MODE)
    val mode: String,

    /** Epoch millis. See the class KDoc for why not a `LocalDateTime`. */
    @ColumnInfo(name = HistoryRow.CREATED_AT)
    val createdAt: Long,
) {
    companion object {
        /** The table's name, and the one place it is written. */
        const val TABLE = "history"

        /**
         * **The cap, and the only occurrence of the number in this project.**
         *
         * §3.7's own sentence is the reason it is a constant rather than a tuning value: *"Room with a
         * capped history (default 500 entries, oldest evicted) — unbounded history is unbounded
         * database growth."* **Five hundred rows of two short strings is a few tens of kilobytes**, so
         * the cap is not about disk pressure at all; it is about the list staying a *list* — a person
         * scrolling to the bottom of their history wants this morning, not a diary.
         *
         * **It lives on the entity because the entity is the table, and it is read by the two queries
         * that both have to agree about it**: the read's `LIMIT` and the eviction's. A constant in
         * `HistoryStore` would have been a second place to look, and a `private const val` in the DAO
         * would have been a third thing the test could not read.
         */
        const val LIMIT = 500

        /** The column names, named once because two entities' worth of queries quote them. */
        const val ID = "id"
        const val EXPRESSION = "expression"
        const val RESULT = "result"
        const val MODE = "mode"
        const val CREATED_AT = "createdAt"
    }
}

/**
 * The row a commit becomes, and the whole of the mapping.
 *
 * **[expression] and [result] are the commit's own two strings and [mode] is its `name`, with nothing
 * reformatted, re-rounded or re-derived on the way in.** That is the point of this function: a history
 * row is a *record of what the user saw*, and a value that changed between the display and the
 * database would be a history that disagrees with the screen it came from. The one thing added is
 * [createdAt], which the commit does not carry because a pure core has no clock — `CalculatorCore` may
 * not start a coroutine and may not import `android.*`, and a clock is the first thing that would
 * take both away.
 *
 * **The argument order is (commit, createdAt) and not (createdAt, commit)**, which is only a
 * convention, but it is the one that makes the two callers' shapes the same: the store and the
 * end-to-end test both have a commit in hand and a time they chose, and neither of them is reading
 * this.
 */
internal fun HistoryRow.Companion.of(commit: CommittedResult, createdAt: Long): HistoryRow = HistoryRow(
    expression = commit.expression,
    result = commit.result,
    mode = commit.mode.name,
    createdAt = createdAt,
)

/**
 * The tool this row was computed in, and **a refusal rather than a default.**
 *
 * **The same ruling as `settingsFrom`'s two `valueOf` calls, for the same reason, and the reason is
 * the one that matters: a Room database outlives the version that wrote it.** A fallback here would
 * turn a renamed mode into [CalculatorMode.BASIC] — the wrong tool's caption on a row that was made on
 * another one, with nothing on screen to say so. Throwing is the same choice the saved-state restore
 * and the settings projection both make, and `HistoryRowTest` pins it for this one too, because a
 * third refusal that is quietly a default is exactly how the other two came to need arguing.
 *
 * **This is the refusal that makes renaming `CalculatorMode`'s constants a migration rather than a
 * refactor**, which is the cost `CalculatorMode`'s own KDoc records. The alternative, had this been a
 * real problem, is a migration — and that is where a rename belongs, not a fallback in a read path. A
 * migration is a table rewrite the author of the rename writes deliberately; a fallback is applied to
 * rows nobody has looked at.
 */
internal fun HistoryRow.calculatorMode(): CalculatorMode = CalculatorMode.valueOf(mode)
