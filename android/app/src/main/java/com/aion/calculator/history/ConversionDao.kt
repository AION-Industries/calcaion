package com.aion.calculator.history

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The two statements the converter's history is, **and the whole file is deliberately thin.**
 *
 * ## Why there is no logic here and §9.2 is the reason
 *
 **A real SQLite is unreachable from `:app`'s JVM tests.** `RoomOnJvmTest` *runs Room's own builder and
 * asserts that it fails* — with `isReturnDefaultValues = true`, `Context.applicationContext` is `null` and
 * there is no database to open — **so this is a checked fact rather than an excuse.** The identity pair and
 * the cap are therefore [upsertConversion], a pure function a JVM suite reaches, **and this file is a shell
 * that hands a row to Room and asks for a list back.**
 *
 **That split is what makes the difference between a contract that is tested and a contract that is
 * argued in a comment**, and `HistoryDao`'s KDoc is the precedent for the same file: the calculator's three
 * statements are *also* untestable here, **and the difference is that everything reachable in Kotlin about
 * them was pushed out of the DAO into pure functions** — `HistoryRow.of`, `accepts`, `HistoryRow.LIMIT`.
 * This file is the same decision applied to the converter.
 *
 ## [upsert] rather than `@Insert` with a conflict strategy, and the reason is the composite key
 *
 **`@Insert(onConflict = REPLACE)` would delete the existing row and insert a new one.** On a composite key
 * that is *almost* the same thing and not quite: `REPLACE` fires delete triggers and, more to the point,
 * **it makes the row's identity new**, which matters the moment anything else holds a reference to it.
 * **`@Upsert` is an update-if-present, insert-otherwise**, **which is exactly §9.1's rule — "one row per
 * `(categoryId, fromUnitSymbol)`, replaced while editing" — expressed in one word** and with no strategy
 * to get backwards.
 *
 **The eviction is not here and not in SQL, and that is the other half of §9.2.** `HistoryStore` evicts with
 * a `DELETE … WHERE id NOT IN (SELECT … LIMIT :keep)` inside the insert's transaction, **which works because
 * `history`'s primary key is an autoincrement the database can order.** **This table's key is a composite of
 * two strings and its order comes from [updatedAt],** so the eviction is [upsertConversion] slicing a sorted
 * list — **and doing it in SQL would mean a statement comparing two columns against a `LIMIT`, which is a
 * second spelling of the same rule.**
 *
 ## [recent] is a [Flow] for [HistoryDao.recent]'s reason
 *
 **The list is live, so the row a conversion settled on appears without the screen re-reading anything.**
 * And **the cap is supplied as a parameter rather than written into the query**, so the number the read asks
 * for and the number [ConversionRow.SHOWN] states are the same value by construction.
 */
@Dao
internal interface ConversionDao {

    /**
     * The converter's rows, newest first, and at most [limit] of them.
     *
     * **`ORDER BY updatedAt DESC` with no tie-breaker, and that is a deliberate difference from
     * [HistoryDao].** `history` orders by `createdAt DESC, id DESC` because two `=` presses inside one
     * millisecond leave the order *undefined by SQL*, **and a row that is written once cannot collide with
     * itself.** Here a row is replaced on every pause, **so two conversions settled in the same millisecond
     * are two different rows with equal timestamps** — and the one that came second was written second.
     *
     * **A tie-breaker would have to be the composite key itself, and that is worse**: `fromUnitSymbol`
     * sorts alphabetically, so `km` would beat `mi` regardless of which settled first, **and the list would
     * show a different order from [upsertConversion]'s** — which keeps insertion order for equal timestamps
     * because [upsertConversion] appends and sorts *stably*. **So the reader and the writer disagree at
     * exactly the tie, and no assertion could see it.** The tie is left to SQLite's own order, and the
     * honest statement is that **two conversions settled inside one millisecond have no defined order and
     * nothing in this schema can give them one without a column that records insertion.**
     */
    @Query(RECENT_CONVERSIONS)
    fun recent(limit: Int): Flow<List<ConversionRow>>

    /** One write, and it is the whole of the converter's write path. See the class KDoc. */
    @Upsert
    suspend fun upsert(row: ConversionRow)

    /**
     * Deletes every conversion row, and says how many went.
     *
     * **The second half of [HistoryStore.clearHistory]'s one transaction.** The calculator table's
     * delete alone would leave the converter's rows standing as a quieter second history — the
     * exact half-clear the transaction exists to prevent.
     */
    @Query(CLEAR_CONVERSIONS)
    suspend fun deleteAll(): Int
}

/** See [ConversionDao.recent]. Newest first, and the tie is undefined — see its KDoc for why. */
internal const val RECENT_CONVERSIONS = "SELECT * FROM " + ConversionRow.TABLE +
    " ORDER BY " + ConversionRow.UPDATED_AT + " DESC LIMIT :limit"

/** See [ConversionDao.deleteAll]. */
internal const val CLEAR_CONVERSIONS = "DELETE FROM " + ConversionRow.TABLE