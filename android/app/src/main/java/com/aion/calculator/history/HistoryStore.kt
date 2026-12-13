package com.aion.calculator.history

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import com.aion.calculator.core.CommittedResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §3.7's table, as a database, and the writer that puts a row in it.
 *
 * ## The cap, in one sentence: it is enforced here, in a transaction, and nowhere else
 *
 * **The insert and the eviction are two statements inside one `withTransaction`**, so the table is
 * never observable above [HistoryRow.LIMIT] — not by this process, not by a reader arriving between
 * the two statements, and not after a process death between them. Every other way to hold a cap was
 * worse for the same reason: trimming in the UI holds only while the screen is open, and trimming
 * after a read is a race with the next write. **The cap is a property of the database and this is the
 * only code that can make it one.**
 *
 * ## The duplicate, and the ruling Part A handed to this part
 *
 * **`CalculatorCore.commit`'s KDoc left one question explicitly to Part C**: it says a repeated `=` is
 * left as it is, that suppressing it "would need the core to remember the last commit, which is extra
 * state in a core that is otherwise pure", and that "Part C owns this: it is the task that builds the
 * history, so it is the task that can say what a repeated `=` is *for*". **This is that answer: a
 * commit identical to the newest row is not recorded.** `2+3=` then `=` gives `2+3` → `5` and then
 * `5` → `5`, and the second row records no calculation — the user saw the same two numbers twice, and
 * a list capped at 500 should not spend a slot on the second time.
 *
 * **The check is in the store rather than in the core, which is the structural half of the ruling:**
 * `CalculatorCore` is a function of `(state, action)` and stays one, and nothing about a *store*
 * belongs in a pure reducer. **It is scoped to the newest row and not to any row**, so a user who
 * computes `2+3=`, then `4+5=`, then `2+3=` again gets all three — which is the difference between
 * "a repeated key" and "a history of nothing", and only the second is a defect.
 *
 * **[mode] is deliberately not part of the comparison, and the reason survived its own subject
 * changing.** The same two numbers reached with two different tools drawn over them are the same
 * calculation; the mode is a record of *which tool*, not of what was computed, and a duplicate test
 * that included it would let a user produce `2+3` twice by switching tool between the two presses.
 * **This paragraph used to say "which keypad was drawn", which was true until Task 3 and is now a
 * caption rather than the mechanism** — and the mechanism is unchanged either way, because a tool is
 * not a keypad and a tool does not change what the engine evaluated.
 *
 * **The two rejections, because "duplicate" means two different things here and they are not the same
 * claim.** [accepts] is the repeat of a *calculation* and is a pure function, so a JVM suite holds
 * it. `HistoryDao.insert`'s `OnConflictStrategy.IGNORE` is a repeat of a *primary key*, it needs the
 * database, and it is unreachable here for the reason the DAO's KDoc gives. **Reporting one as
 * "duplicate rejection" without the other would be a claim about a test that does not exist.**
 *
 * ## Where the clock comes from
 *
 * **[createdAt] is a parameter with a default rather than a `System.currentTimeMillis()` in the body,
 * and the reason is the test rather than the design.** Every row's instant is a fact about when the
 * user pressed `=`, and a test that cannot choose it cannot assert on an ordering — it would have to
 * assert on "whatever the clock said", which is not an assertion. The default is the clock, so the
 * only caller in the app is `record(commit)` and the screen passes nothing.
 */
internal class HistoryStore(private val db: HistoryDatabase) {

    /**
     * The history, newest first and capped, and the screen's only read.
     *
     * **[HistoryRow.LIMIT] is supplied here and not written into the query**, so the number the read
     * asks for and the number the eviction keeps are the same constant by construction. A `LIMIT 500`
     * in the query and a `LIMIT :keep` in the eviction would be two figures agreeing by comment.
     */
    fun recent(): Flow<List<HistoryRow>> = db.history().recent(HistoryRow.LIMIT)

    /**
     * Records one commit, and **the whole of the write path: check, insert, evict, in one
     * transaction.**
     *
     * **The eviction is unconditional after an accepted insert and not conditional on a count.** A
     * `SELECT COUNT(*)` first would save a `DELETE` that deletes nothing on 499 of every 500 commits,
     * and would buy a second statement that has to agree with the first about what "over the cap"
     * means. **`DELETE … WHERE id NOT IN (SELECT … LIMIT 500)` on a table of 200 rows is a no-op**, and
     * it is one indexed statement rather than a count and a delete.
     *
     * **The insert's own return value is discarded, and this is the one place in the file where a
     * value is thrown away on purpose.** `HistoryDao.insert` returns `-1` for a row `IGNORE` refused,
     * which can only happen if a caller set an id — and the only caller is this function, which never
     * does. **So a `-1` here is a bug in the one place that could cause it, and a log line nobody
     * reads is the wrong size of answer to a bug like that**; the loud failure belongs in the commit
     * that caused it rather than in a row the user will never see. It is recorded here so that the
     * discard reads as a decision rather than as an oversight.
     */
    suspend fun record(commit: CommittedResult, createdAt: Long = System.currentTimeMillis()) {
        db.withTransaction {
            val dao = db.history()
            if (accepts(commit, dao.newest())) {
                dao.insert(HistoryRow.of(commit, createdAt))
                dao.evictPast(HistoryRow.LIMIT)
            }
        }
    }

    /**
     * Erases the whole history — both tables, in one transaction.
     *
     * **One transaction because a half-clear is a lie.** The calculator's rows and the converter's
     * rows are one history to the person who used them; deleting the first table and failing on the
     * second would show an empty list over a surviving second table and call the result cleared.
     * Room's rollback either commits both deletes or neither, so the store can never be observed
     * between them.
     *
     * **The orchestration goes through [clearHistoryTables]**, the same seam shape [recordedBy]
     * uses: the deletes and the transaction are parameters here and bindings there, so a JVM suite
     * drives the production ordering — both deletes inside the one transaction, a failure in the
     * second leaving the first intact — without a database it cannot build.
     */
    suspend fun clearHistory() {
        clearHistoryTables(
            clearCalculations = { db.history().deleteAll() },
            clearConversions = { db.conversions().deleteAll() },
            inTransaction = { block -> db.withTransaction { block() } },
        )
    }

    companion object {
        /**
         * **One database per process, built where the `Context` is** — `AionApplication`, beside
         * [com.aion.calculator.settings.SettingsStore] and for the same reason.
         *
         * **`AppContainer` is the obvious home and cannot be it**: it is constructed with no platform
         * argument in three places in `CalculatorViewModelTest`, and a Room database needs a
         * `Context` for its file's directory. **So the asymmetry the settings round already recorded
         * is the one that holds here too — the calculator is constructible without a platform object
         * and a database is not** — and the whole calculator stays drivable in a JVM suite with no
         * fake and no emulator, which is what 172 tests currently depend on.
         *
         * **`allowMainThreadQueries` is not set, and that is the default this part wants**: the write
         * arrives from a `=` on the main thread, and Room's transaction dispatcher moves it off
         * without the caller suspending the UI callback — which it cannot, since
         * `CalculatorViewModel.onAction` is a plain function by design.
         *
         * ## The converter's store is built **over this database**, and that is forced rather than tidy
         *
         **Room's own KDoc forbids two `RoomDatabase` instances opening one file**, and §9 puts the
         * converter's rows in the *same* database — one schema version, one migration. **So
         * [ConversionStore] is reached through [conversions] here and has no `create` of its own:** a
         * second database would mean a second version counter and a second destructive migration to
         * get wrong.
         */
        fun create(context: Context): HistoryStore = HistoryStore(
            Room.databaseBuilder(
                context.applicationContext,
                HistoryDatabase::class.java,
                DATABASE_NAME,
            )
                // **Destructive migration, declared deliberately. See [HistoryDatabase]'s KDoc for D12's
                // argument and for the condition under which this line must not survive.**
                .fallbackToDestructiveMigration()
                .build(),
        )

        /** One file, one database. See [create]. */
        private const val DATABASE_NAME = "aion_history"
    }

    /**
     * The converter's store, **built lazily over the database this object already opened.**
     *
     * **`lazy` rather than a field, and the reason is that Room opens its SQLite file when the *database*
     * is built rather than when it is queried** — so a store built eagerly would be the same cost as the
     * database, **and a process that only ever shows the calculator should not pay for one.** That is the
     * same reason `AionApplication` builds its `historyStore` lazily and the same reason it does *not* force
     * it in `onCreate`.
     *
     * **It is reached through a function and not a `val` because the value is `internal` and a JVM suite
     * cannot construct a `HistoryDatabase` to reach it** — `RoomOnJvmTest` is the measured reason. **A
     * public field would be a second reader with no reader; a function is the seam a test can name even when
     * it cannot call it.**
     */
    fun conversions(): ConversionStore = conversions

    /** The one [ConversionStore] for this database. See [conversions]. */
    private val conversions: ConversionStore by lazy { ConversionStore(db) }
}

/**
 * §3.7's one table and §9's second, **as one database with one version counter.**
 *
 * ## Version 2 and the entity list, and why the converter's rows are in *this* database
 *
 **`entities = [HistoryRow::class, ConversionRow::class]` and `version = 2`, and both halves are the same
 * decision.** Room's own KDoc forbids two `RoomDatabase` instances opening one file **and gives one version
 * counter per database**, so a second table in a second file would mean a second migration to get wrong. **One
 * database with two tables is the answer, and it is also why the converter's DAO is reached through
 * [HistoryStore.conversions] rather than from its own builder.**
 *
 ## `fallbackToDestructiveMigration()`, and **the condition under which this must be replaced**
 *
 **D12's argument, and it is an argument rather than a shrug: the app has never shipped and has never been
 * seen on a device**, so a destructive migration loses rows nobody has. `exportSchema = false` stays because
 * this project ships no `room.schemaLocation` and a schema directory that is not configured makes Room warn
 * on every build — **but that is also why the first migration will have to be written from the entity rather
 * than from a recorded shape.**
 *
 * ## Why no real migration can be *tested* here, and it is the same answer twice over
 *
 * **`MigrationTestHelper` needs `exportSchema = true` *and* a real SQLite, and neither is reachable from the
 * JVM suite.** The first is a build setting this project does not have, for the `room.schemaLocation` reason
 * above; the second is `RoomOnJvmTest`'s **measured** finding — under `isReturnDefaultValues = true` every
 * `android.jar` method body is a bare `return default`, so `Context.applicationContext` is `null` and
 * `Room.inMemoryDatabaseBuilder` fails, **which that file asserts rather than assumes.** The helper is itself an
 * `InstrumentationRegistry` helper, so it also needs an `androidTest` source set, **and this project has none** —
 * UI testing has been ruled out twice.
 *
 * **`room-testing` therefore sits in `testImplementation` and is referenced by nothing**, which is the price of
 * being ready for the suite that will use it and a deliberate one. **The consequence is §12.3's: this migration
 * is unverified by machine and rests on inspection** — so it is KDoc'd at this length rather than left as a line
 * and a shrug.
 *
 * **The condition, named exactly: the first migration beyond 2→3, or the first release, whichever comes first.**
 * At that point three things become required and none is optional:
 *
 1. **`exportSchema = true`** and a `room.schemaLocation` KSP argument, so the *shape* of version 1 and 2 is
 *    recorded rather than remembered.
 2. **A real `Migration`,** because a second destructive migration destroys a database that by then holds
 *    something a user would miss.
 3. **A `MigrationTestHelper` suite, which needs an `androidTest` source set** — `room-testing` is already in
 *    `testImplementation` and referenced by nothing, precisely because this is the suite that would use it.
 *
 **Item 3 is a change to this project's testing posture, not a Phase 2 task**, and §12.3 says so plainly:
 * the migration is unverified by machine and rests on inspection. **I3 records the same condition in the
 * spec's open-items table.**
 *
 ## Neither DAO has an `abstract fun` that is not read, and the two names are for the two tables
 *
 **`history()` and `conversions()` are named for their tables rather than one `dao()`.** A second DAO named
 `dao()` would compile, satisfy the compiler and make a query's table a fact a reader had to look up; **the
 * naming is the assertion that there are two tables and not one table with two shapes in it**, which is
 * exactly the ambiguity §9's "a second entity, not new columns" rules out.
 */
@Database(entities = [HistoryRow::class, ConversionRow::class], version = 2, exportSchema = false)
internal abstract class HistoryDatabase : RoomDatabase() {

    /** The one DAO for the calculator's table. Named for the table rather than generically. */
    abstract fun history(): HistoryDao

    /** §9's DAO, and the second one this database has. See the class KDoc for why it is not a `dao()`. */
    abstract fun conversions(): ConversionDao
}

/**
 * The commit seam's consumer, **and the whole of what happens to a `=` between the ViewModel and this
 * package.**
 *
 * ## Why this is a named function and not a `collect` written in the composable
 *
 * **Until Part C's ruling round it was `viewModel.committed.collect { history.record(it) }`, inline in
 * `CalculatorScreen`'s `LaunchedEffect`, and `HistoryCommitTest` drove its own `collect` instead. That
 * was measured and it is the reason this function exists: deleting the screen's collector turned
 * nothing red.** The reason is not that the write is untestable — it is, and `RoomOnJvmTest` says so —
 * **it is that nothing ever asserted the subscription at all**, so the one expression standing between a
 * `=` and a row had no test and no other writer.
 *
 * **There is no second path.** `history.record` has exactly one production call site in the tree, which
 * is measured rather than assumed; every other `.record(` is `DrawScope.record`. **So there was no
 * duplicate source of truth to find — there was an untested seam**, and the fix is to make the seam
 * reachable rather than to add a second assertion about a row nothing writes.
 *
 * ## What is now test-guarded, and where the line still falls
 *
 * **[record] is a parameter and not the store, and that is the whole trick.** It is
 * `suspend (CommittedResult) -> Unit` rather than a `HistoryStore`, **because a `HistoryStore` cannot be
 * built in a JVM suite** — it needs a `HistoryDatabase`, and `RoomOnJvmTest` measures that a real SQLite
 * is unreachable here. **Passing the function lets `HistoryCommitTest` drive this exact production
 * pipeline with a recording sink and assert the rows**, and `CalculatorScreen` passes `history::record`
 * and gets the database.
 *
 * **`map` rather than `onEach`, and the distinction is the element type rather than the scheduling.**
 * Both suspend on the write before taking the next commit, **and that is the property the production
 * path has and the old test fixture could not show**: its collector sent into an unbounded channel and
 * therefore never suspended, so a test proved the *queue* did not drop and said nothing about the *writer*
 * keeping up. **`map` is used because [record] returns `Unit`, so the returned flow is
 * `Flow<Unit>` and a caller has nothing to consume** — there is no second value downstream that a
 * mis-built collector could treat as the commit and write twice. **Against a sink that suspends, a test
 * can then show a commit in flight at a time and still receive every one**, which is what "a `=` is
 * recorded" actually asks of a disk write.
 *
 * **What this still cannot reach, stated rather than implied: the SQL.** The insert, the eviction, the
 * cap after a process death and `OnConflictStrategy.IGNORE` are behind the database, and
 * `RoomOnJvmTest` is the checked assumption that they are untestable from here. **The line between the
 * guarded and the KDoc'd now falls inside this function's parameter** — everything up to it is tested,
 * everything behind it is the flag's doing — **and the one expression that binds [record] to
 * [HistoryStore.record] is in a composable, which is the second half and is pinned by
 * `ScreenWiringTest`.**
 */
internal fun Flow<CommittedResult>.recordedBy(record: suspend (CommittedResult) -> Unit): Flow<Unit> =
    map { record(it) }

/**
 * Whether this commit is a record or a repeat of the row just written.
 *
 * **A `null` [newest] is a first launch and the answer is yes**, which is the case the other half
 * gets wrong by accident: a history that refused its first commit because "it is the same as the
 * empty row" would be a history that can never begin.
 *
 * **Two strings and not a hash, an equality on the whole row, or a timestamp proximity.** The
 * calculation is the expression and the answer together — a row is a pair — and anything weaker either
 * drops a real calculation or keeps a real duplicate. **A time window was rejected**: two identical
 * presses a minute apart are a user checking, and dropping the second would be the store second-
 * guessing them.
 *
 * **This is the half of duplicate rejection a JVM suite can hold, and it is a top-level pure
 * function for that reason** — the check is reachable in [record] and reachable from a test with the
 * same call, so the test is not asserting a fiction beside the production code.
 */
internal fun accepts(commit: CommittedResult, newest: HistoryRow?): Boolean =
    newest == null || newest.expression != commit.expression || newest.result != commit.result

/**
 * The clear's orchestration: **both deletes inside the one supplied transaction, in order.**
 *
 * **A named function rather than two lines in [HistoryStore.clearHistory]**, for the reason
 * [recordedBy]'s KDoc gives for its own existence: a [HistoryDatabase] cannot be built in a JVM
 * suite (`RoomOnJvmTest` measures why), so the transaction semantics a clear lives or dies by —
 * a failure in the second delete leaves the first table intact — would otherwise be prose. Here
 * the deletes and the transaction runner are parameters and the ordering is the function, so the
 * suite drives the exact production sequence with fakes and the SQL stays the only untested half,
 * named as such.
 *
 * **Calculations first, conversions second, and no other order is meaningful.** The order between
 * the two deletes is invisible inside a transaction that either commits both or rolls both back;
 * what matters is that there is no observable point between them, which is the transaction's
 * doing and this function's contract.
 */
internal suspend fun clearHistoryTables(
    clearCalculations: suspend () -> Unit,
    clearConversions: suspend () -> Unit,
    inTransaction: suspend (suspend () -> Unit) -> Unit,
) {
    inTransaction {
        clearCalculations()
        clearConversions()
    }
}
