package com.aion.calculator.history

import androidx.room.withTransaction
import com.aion.calculator.core.SettledConversion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * How long the converter's field must be idle before its row is written, **and why this constant is here
 * and not in `AionMotion`.**
 *
 * ## Why it is **not** a token
 *
 **`AionMotionTest` governs `TweenSpec` durations and the 450ms ceiling, and a debounce delay is not one.**
 * Putting 700ms into the motion table would make `AionMotionTest`'s ceiling table assert a number that
 * animates nothing, **and would invite somebody to animate it** — a duration-shaped token for a non-animation
 * is precisely what a token layer should not hold. The rule is the same one `AionMotion`'s own KDoc states:
 * nothing in a component may name a duration, **and the corollary here is that nothing in a *token* may name a
 * delay.**
 *
 * ## 700ms, and the arithmetic behind it
 *
 **It is longer than any plausible gap between two keystrokes and shorter than a pause.** A fast typist
 * sustains 6–8 digits a second, so consecutive keystrokes are 125–170 ms apart; **a 700 ms idle is therefore
 * four to five keystrokes of nothing**, which no human produces mid-number. **And 700 ms is short enough
 * that the row lands before the user has looked away** — a history that updates a second after they stop
 * typing reads as immediate, and one that updates after they have moved on does not.
 *
 **It is not 1000ms and not 500ms.** 1000 would leave a visibly stale history after a pause; **500 is only
 * three keystrokes and would fire mid-number on a slow typist**, writing `1`, then `12`, then `123` as
 * three *writes* to the same row — **which `upsertConversion` would collapse anyway, and which would
 * therefore cost three Room transactions to arrive at one row.** The delay is about transactions, not about
 * correctness.
 *
 ## The debounce is a `LaunchedEffect` in [com.aion.calculator.ui.ConvertScreen] and not a `Job` here
 *
 **This store holds no scope, so it cannot debounce on its own** — and the alternative, a `Job` cancelled
 * and restarted by a `MutableStateFlow`, would put a coroutine in a class whose one virtue is that
 * `upsertConversion` is reachable from a JVM suite. **`LaunchedEffect(pending)` restarts when `pending`
 * changes, so the delay *is* the debounce and it is interruptible by construction** — and the composition
 * owns the subscription, exactly as `CalculatorScreen`'s commit collector owns its own.
 *
 * **[settled] does not go through here at all**, and that is the half that matters: a row whose identity
 * pair has ended is written **immediately**, because the next field belongs to a different row and a debounce
 * would have nothing left to attach it to.
 */
internal const val CONVERSION_SETTLE_DELAY_MS = 700L

/**
 * §9's converter table, as a writer — **and it is four statements of KDoc and two of code.**
 *
 * ## Why the store is so much smaller than [HistoryStore]
 *
 **The calculator's store owns the duplicate-rejection *policy* because the core cannot**: `accepts` is a
 * pure function the JVM suite drives, and the transaction around the insert and the eviction is what makes
 * the cap a property of the database rather than of the screen. **The converter has neither problem.**
 * `upsertConversion` *is* the whole of the identity and eviction rule, the key *is* the identity so a repeat
 * write replaces by construction, **and there is no duplicate to reject** — §9.1's rule is "one row per
 * settled conversion", not "one row per distinct conversion", so re-typing the same number updates the row
 * rather than refusing it.
 *
 **So this class is a `Flow`, an `upsert` and a transaction, and it says so rather than pretending to be
 * more.** The one thing the transaction is for is the *ordering* guarantee: a settled row and a debounced row
 * arriving together must not interleave, and `withTransaction` is what serialises them.
 */
internal class ConversionStore(private val db: HistoryDatabase) {

    /**
     * The converter's rows, newest first and capped, and the screen's only read.
     *
     * **[ConversionRow.SHOWN] is supplied here and not written into the query**, so the number the read asks
     * for and the number the constant states are the same value by construction — the arrangement
     * [HistoryStore.recent] already uses.
     *
     * **[map] over `recent` is not needed and is deliberately absent.** A `Flow<List<ConversionRow>>` has
     * nothing to convert, and `recordedBy`'s KDoc is the file that explains why this package's other flow
     * *does* need a `map`: there the consumer is a `suspend` write. **Here it is a read, so there is no
     * second value downstream that a mis-built collector could treat as something else and write twice.**
     */
    fun recent(): Flow<List<ConversionRow>> = db.conversions().recent(ConversionRow.SHOWN)

    /**
     * One settled row, written.
     *
     * **A transaction for a single `upsert`, and the transaction is the point rather than the ceremony.**
     * `HistoryStore.record`'s transaction wraps two statements that must not be observable apart — the
     * insert and the eviction — **and this one wraps one statement, so what the transaction buys is that
     * two writes issued in the same frame cannot interleave with one another.** A settled row (a source-unit
     * change) and a debounced row (the user pausing) can absolutely be in flight together, **and without the
     * transaction the older one could land last and read as newer.**
     *
     * **[settled] is taken as a [SettledConversion] and converted here rather than by the caller**, so this
     * is the only place the row's `updatedAt` is stamped — **and a caller that supplied its own clock would
     * be a second source of truth for "when", which is the refusal `HistoryRow.of`'s KDoc makes for the same
     * reason.**
     */
    suspend fun record(settled: SettledConversion, updatedAt: Long = System.currentTimeMillis()) {
        db.withTransaction {
            db.conversions().upsert(ConversionRow.of(settled, updatedAt))
        }
    }

    companion object {
        /**
         * **One store per process, on the same database as [HistoryStore], and that is forced.**
         *
         * **Room's own KDoc forbids two `RoomDatabase` instances opening one file**, and the converter's rows
         * live in `history`'s database because there is one schema version and one migration — **so this
         * store takes the [HistoryDatabase] rather than opening its own, and [HistoryStore.create] is what
         * builds it.** A second database would mean a second version counter, a second migration, and a
         * second `fallbackToDestructiveMigration` to get wrong.
         *
         * **Built in [HistoryStore.create] and not in a `lazy` on `AionApplication`,** for the reason that
         * store's own KDoc gives: **a `RoomDatabase` opens a SQLite file, and a process that is only warming
         * the app should not pay for one.** The converter is what asks for it, by being composed.
         */
        fun over(db: HistoryDatabase): ConversionStore = ConversionStore(db)
    }
}