package com.aion.calculator.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * The three statements this project's history is, and **one of them is the cap.**
 *
 * ## Why the ordering is a constant and not written three times
 *
 * **The newest-first order appears in three queries and every one of them has to agree, because they
 * answer three halves of one question: which rows are the ones a user means by "recent".** The read
 * lists them, the duplicate check asks for the newest, and the eviction keeps the newest
 * [HistoryRow.LIMIT] and deletes the rest. An `ORDER BY` written out three times is three strings that
 * agree until someone edits one, and **the failure is silent and one-sided**: the list shows the
 * oldest first while the eviction drops the oldest, so the two disagree about which end of the table
 * is the top and the symptom is a history that scrolls backwards.
 *
 * **So [NEWEST_FIRST] is one constant and the three queries are built from it by `const` string
 * concatenation**, which the Kotlin compiler evaluates — the agreement is by construction rather than
 * by comment, and a reader who greps for `ORDER BY` finds exactly one occurrence in the file. This is
 * the answer to the failure mode the ledger already has a row for: a duplicated number that agreed by
 * comment until it did not.
 *
 * ## Why `id` breaks the tie, and why that is not a detail
 *
 * **Two commits inside the same millisecond is the normal case, not an edge one** — a `=` press and
 * the next one are 100 ms apart at human speed, and a test that inserts 600 rows in a loop puts every
 * one of them in a single millisecond. `createdAt DESC` alone would then leave the order of the tie
 * **undefined by SQL**, and undefined is not "insertion order": SQLite is free to return the rows in
 * whatever order the plan produces, so the read and the eviction could each pick a different one from
 * the same data. **`id DESC` makes the tie total, and it makes it total in the only direction that
 * matches what happened** — the later insert has the larger autoincrement id, so descending by id is
 * descending by time. A tie broken by ascending `id` would be a defensible-looking line of SQL that
 * is exactly backwards.
 *
 * ## What this file cannot be held to, and where it has to be tested
 *
 * **None of these three statements is executed by any test in this module, and the reason is measured
 * rather than guessed.** Room's only `SupportSQLiteOpenHelper.Factory` on a JVM unit-test classpath is
 * `FrameworkSQLiteOpenHelperFactory`, which needs a `Context`; `:app` sets
 * `unitTests.isReturnDefaultValues = true`, so `Context.getApplicationContext()` returns `null` and
 * there is no database to open. **`RoomOnJvmTest` runs Room's own builder and asserts that it fails,
 * so this is a checked fact and not an excuse** — and the insert, the eviction and the cap are
 * therefore **KDoc-guarded, not test-guarded**, which is a different and weaker kind of claim and is
 * recorded as one in `app/build.gradle.kts`, in the entity's KDoc and in the report.
 *
 * **What *is* reachable is everything Kotlin, and this file keeps the reachable parts reachable**: the
 * cap constant, the mode round trip, the mapping from a commit, and the two duplicate rejections'
 * *policy* — which is why [accepts] is a top-level pure function in [HistoryStore] and not a branch in
 * `record`. The parts a JVM suite can falsify are pure functions and the parts it cannot are SQL, and
 * that line is drawn at the interface rather than discovered later.
 */
@Dao
internal interface HistoryDao {

    /**
     * The history, newest first, and at most [HistoryRow.LIMIT] rows.
     *
     * **A [Flow] and not a `suspend fun` returning a list, and the reason is that this is a live
     * screen.** A history that has to be re-read by hand after every `=` is a history whose rows can
     * disagree with the database, because the list on screen and the table on disk are two answers to
     * one question and only one of them is read on every change. **The `LIMIT` is in the query rather
     * than applied afterwards**, so the screen cannot ask for more rows than the cap can hold and get
     * them.
     *
     * **Room invalidates this on any write to the table**, which includes the eviction's own delete —
     * so a commit that inserts and then trims produces one emission of the trimmed list rather than
     * an intermediate one with 501 rows in it, provided both statements are in the same transaction.
     * That is `HistoryStore.record`'s whole job.
     */
    @Query(RECENT)
    fun recent(limit: Int): Flow<List<HistoryRow>>

    /**
     * The single newest row, or `null` on a first launch — and `null` is a real answer rather than an
     * edge case, because the duplicate check has to ask this question before anything has been
     * written.
     *
     * **One row and not a count, a pair or a `LIMIT :n`.** The question the duplicate check asks is
     * "is this commit the same calculation as the one just recorded", and the newest row is the only
     * row the answer can be about. **It reads through [NEWEST_FIRST], so the row it returns is the
     * first row [recent] would have returned** — which is the property that makes the two agree, and
     * it is a property of the shared constant rather than of this file's care.
     */
    @Query(NEWEST)
    suspend fun newest(): HistoryRow?

    /**
     * Deletes everything outside the newest [keep] rows, and says how many went.
     *
     * **The cap is enforced here and nowhere else**, which is the ruling: a cap applied in the UI or
     * in a read path holds only while the screen is open, and a cap that a killed process can leave at
     * 5,000 rows is not a cap. `HistoryStore.record` calls it inside the same transaction as the
     * insert, so the table is never observed above the limit — not by this process, not by a reader
     * that arrives between the two statements, and not after a crash between them.
     *
     * **`keep` is a parameter and not [HistoryRow.LIMIT] spelled into the SQL, so the same statement
     * could keep 3 rows for a test and 500 for production** — the only reason to pass a number the
     * caller already has. [HistoryStore] is what supplies [HistoryRow.LIMIT].
     *
     * **The return value is the number of rows deleted, and nothing reads it.** It is there because a
     * `DELETE` that says what it did is a `DELETE` whose effect can be logged or asserted later, and a
     * `Unit`-returning statement loses that for nothing. **What is *not* here is any second pass that
     * deletes by count** — `DELETE FROM history WHERE id <= …` would need a boundary the read had to
     * agree with, and the two queries this file already shares one constant through is the whole of
     * the agreement available.
     */
    @Query(EVICT_PAST)
    suspend fun evictPast(keep: Int): Int

    /**
     * The one insert, and **`OnConflictStrategy.IGNORE` with a returned id rather than `ABORT` and a
     * throw.**
     *
     * **A `history` table has no natural key to conflict on** — the primary key is generated — so the
     * only way a row can collide is a caller that set [HistoryRow.id] itself, and the two callers are
     * this project's own. `IGNORE` is therefore a **belt-and-braces choice for a case that should not
     * occur**, and the return value is what makes it a decision rather than a shrug: **Room generates
     * `-1` for an ignored row and the fresh id for an accepted one**, so a caller can tell. `record`
     * does not check it, and the reason is in its KDoc: the only writer is `record`, which never sets
     * an id, so a `-1` would mean a bug in the one place that can cause it and the loud answer is
     * better there.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(row: HistoryRow): Long

    /**
     * Deletes every calculation row, and says how many went.
     *
     * **Called only from [HistoryStore.clearHistory], inside the same transaction as the
     * conversion table's delete** — a clear that emptied one table and not the other would leave
     * half a history behind while calling itself cleared. The statement names no row because
     * there is no partial clear in the product: the user's history is theirs to wipe whole or
     * not at all.
     */
    @Query(CLEAR_HISTORY)
    suspend fun deleteAll(): Int
}

/**
 * **Newest first, with the id breaking ties. One constant, and every ordering in this file is built
 * from it** — see the class KDoc for why this is a constant and not three copies of a clause.
 *
 * **`createdAt` first because it is the user's clock and the id is a storage detail**: the order is
 * the one a person would read, and `id DESC` is appended only to make a same-millisecond tie
 * *deterministic* rather than to express the intent.
 */
internal const val NEWEST_FIRST = "createdAt DESC, id DESC"

/** See [NEWEST_FIRST]. */
internal const val RECENT = "SELECT * FROM " + HistoryRow.TABLE + " ORDER BY " + NEWEST_FIRST + " LIMIT :limit"

/** See [newest]. */
internal const val NEWEST = "SELECT * FROM " + HistoryRow.TABLE + " ORDER BY " + NEWEST_FIRST + " LIMIT 1"

/** See [evictPast]. */
internal const val EVICT_PAST = "DELETE FROM " + HistoryRow.TABLE + " WHERE id NOT IN (SELECT id FROM " +
    HistoryRow.TABLE + " ORDER BY " + NEWEST_FIRST + " LIMIT :keep)"

/** See [HistoryDao.deleteAll]. */
internal const val CLEAR_HISTORY = "DELETE FROM " + HistoryRow.TABLE
