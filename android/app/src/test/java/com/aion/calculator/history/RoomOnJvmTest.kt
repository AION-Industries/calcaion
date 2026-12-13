package com.aion.calculator.history

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What a JVM unit test in this module can and cannot do with a Room database, **measured rather than
 * asserted as an intention.**
 *
 * ## Why this file exists at all
 *
 * **Part C's brief lists "the entity and DAO, the cap and its eviction order" as testable, and the
 * second half of that is not true here.** Rather than write a test that constructs a database through a
 * stub and asserts nothing — which is the exact failure `SavedStateHandleStubTest` exists to record for
 * `Bundle` — this file **runs Room's own builder and records the failure**, so the gap is a checked
 * assumption rather than an excuse. **A test like this one is falsifiable in the direction that
 * matters: the day a real SQLite becomes reachable on the JVM classpath, the second test goes red and
 * says that the eviction can be tested after all.**
 *
 * ## The cause, which is a line in `app/build.gradle.kts` and not a property of Room
 *
 * **`:app` sets `unitTests.isReturnDefaultValues = true`, so every `android.jar` method body is a bare
 * `return default`.** Room's only `SupportSQLiteOpenHelper.Factory` reachable from a unit test is
 * `FrameworkSQLiteOpenHelperFactory`, which opens a file through a `Context`, and a stubbed `Context`
 * returns `null` for `getApplicationContext()`. **Robolectric would fix it and is out of scope — the
 * build file says why twice — and so is the androidTest row, which needs a device this project does not
 * have (§7.3's R2).**
 *
 * **What this costs Part C, listed rather than summarised:** the insert, the eviction, the cap holding
 * after a process death, `OnConflictStrategy.IGNORE` returning `-1`, and the transaction itself are
 * **KDoc-guarded**. Everything Kotlin about them is test-guarded — the cap constant, the ordering
 * clause, the row's contents, the duplicate policy — and the line between the two is at the DAO
 * interface, not discovered later.
 */
class RoomOnJvmTest {

    /**
     * **The flag's cost, stated as an assertion so it is checked rather than remembered.**
     *
     * **`ContextWrapper(null)` and not a subclass of `Context`, and that is measured rather than
     * preferred.** `android.content.Context` declares about a hundred abstract methods at `compileSdk
     * 34` — `javap` on the platform's `android.jar` lists them from `getAssets` to
     * `isDeviceProtectedStorage` — so a test cannot supply one without writing a hundred stubs, which is
     * exactly the hand-maintained platform fake `SavedStateHost`'s KDoc refuses to keep. **`ContextWrapper`
     * is concrete, its constructor takes a `Context`, and its method bodies are rewritten by the same
     * mockable jar that rewrites everything else's** — so a wrapper around `null` is the one `Context`
     * this suite can have, and `getApplicationContext()` returning `null` is exactly what the flag means.
     *
     * **If `isReturnDefaultValues` were ever set to `false`, this test would not quietly pass:** the call
     * would throw `Method getApplicationContext in android.content.Context not mocked`, which is the
     * behaviour the flag's own KDoc in the build file describes for `CalculatorViewModelTest`. **So the
     * assumption the other tests rest on is pinned from both sides.**
     */
    @Test
    fun `the only Context on this classpath cannot produce an application context, and that is the flag`() {
        assertNull(
            "every android.jar method is a bare `return default` under isReturnDefaultValues",
            stubContext().applicationContext,
        )
        assertNull(
            "and a database has nowhere to be put: the file's directory is null too",
            stubContext().getDatabasePath("aion_history"),
        )
    }

    /**
     * **The measurement, and it is the honest answer to "can the eviction be tested here".**
     *
     * **A build and a first query are both attempted**, because which of the two fails is a fact about
     * Room's construction order and not something to assume: the database object is constructed without
     * opening a file, and the open happens on the first statement. **Either failure is the finding**; the
     * assertion is that *something* failed, and the message names the failure's own type so a reader who
     * hits this years from now knows which half of the chain gave out.
     *
     * **What this is not: a passing test of the eviction.** Nothing about the cap, the ordering or the
     * transaction is checked here, and the file's KDoc says so four times because the temptation to read
     * a green `:app` suite as "Room is tested" is the mistake this file exists to prevent.
     */
    @Test
    fun `a real Room database cannot be opened from this suite, and the failure is recorded not hidden`() {
        val thrown = runCatching {
            runBlocking {
                Room.inMemoryDatabaseBuilder(stubContext(), HistoryDatabase::class.java)
                    .build()
                    .history()
                    .newest()
            }
        }.exceptionOrNull()

        assertNotNull(
            "a JVM suite with isReturnDefaultValues cannot open SQLite; if this is null then Room became " +
                "reachable here and the eviction, the cap and the transaction can be tested for real",
            thrown,
        )
    }

    /**
     * **A real platform class, and the only `Context` a JVM suite in this module can have.**
     *
     * **The `null` base is the point and not a bug**: `ContextWrapper` delegates every one of `Context`'s
     * methods to it, and the mockable jar has already replaced those delegations with bare
     * `return default`s, so a null base is never dereferenced — it only has to be a `Context` for the
     * constructor. **Nothing here is hand-written**, which is what separates this from the fake platform
     * class `SavedStateHost`'s KDoc refuses to keep.
     */
    private fun stubContext(): Context = ContextWrapper(null)
}
