package com.aion.calculator.history

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.aion.calculator.core.SettledConversion

/**
 * One settled conversion as the table stores it: `categoryId`, `fromUnitSymbol`, `expression`, `preview`,
 * `previewTruncated`, `updatedAt`.
 *
 * ## A second entity and **not** new columns on [HistoryRow], and §9 gives the three reasons
 *
 1. **Identity differs.** This row is keyed on a **composite** — the `(categoryId, fromUnitSymbol)` pair
 *    §9.1 fixes — while `HistoryRow` is keyed on an autoincrement `Long`. **A composite key is the whole
 *    of "one row per settled conversion, not per keypress":** typing `1`, `1.2`, `12` writes to the *same*
 *    row, and that is a fact the schema can enforce rather than something the writer has to remember.
 * 2. **Behaviour differs.** A conversion row is **replaced in place** while the user is still editing that
 *    conversion; a calculation row is **appended**. One table holding both would need a nullable key or a
 *    discriminator, **and either of those is a branch in every query.**
 * 3. **The calculator's hot query should not carry nullable converter columns.** The history list reads the
 *    newest 200 calculation rows on every keystroke anywhere in the app, **and seven nullable columns it
 *    never reads are seven columns every one of those rows pays for.**
 *
 * ## The two type rulings, and they are the ones `HistoryRow` already made
 *
 - **[updatedAt] is `Long` epoch millis and not a `LocalDateTime`,** for `HistoryRow`'s stated reason: a
 *  `LocalDateTime` column needs a `TypeConverter`, a second thing to get right and to test, **and — worse for
 *  a history — a value with no zone in it.** Storage is epoch and display is local, and the conversion
 *  happens at the display edge and nowhere else.
 - **[updatedAt] and not `createdAt`, and the name is the whole of the difference.** A calculation row is
 *  written once so the two are the same instant; **a conversion row is replaced every time the user pauses,
 *  so its timestamp is an update** — and a column named `createdAt` that moves is a lie a reader has to
 *  un-learn. **§9.1's own replacement rule is what forces this rename**, which is the interesting part: the
 *  naming is a consequence of the behaviour and not a preference.
 *
 * ## [LIMIT] is 10 000 and [SHOWN] is 200, and they are two different numbers for two different reasons
 *
 **O5's ruling, restated: "10 000 stored, 200 shown, searchable, configurable."** **[SHOWN] is what
 * [ConversionDao.recent] asks for and [LIMIT] is what [upsertConversion] keeps**, **and they are two
 * constants rather than one because they answer two questions**: how much the database holds and how much a
 * screen draws. **One number would mean a history that showed 10 000 rows or a table that kept 200**, and
 * §9.3's argument for a large cap is precisely that the list is meant to be searched rather than scrolled.
 *
 **The cap is not configurable yet, and that is I5 recorded rather than forgotten.** [LIMIT] is a `const val`
 * on the entity, which is where `HistoryRow.LIMIT` puts its own, **so making it configurable is a change to
 * one number and its reader rather than a migration.**
 */
@Entity(tableName = ConversionRow.TABLE, primaryKeys = [ConversionRow.CATEGORY, ConversionRow.FROM_UNIT])
internal data class ConversionRow(
    /** The category's own `id` — a slug, never a caption. The identity pair's first half. */
    @ColumnInfo(name = ConversionRow.CATEGORY)
    val categoryId: String,

    /**
     * The source unit's `symbol`, **and a symbol rather than an id because the engine's `Unit` has none.**
     *
     * **`Unit` is a value and not a lookup key by design**, which is what lets `m` (metre) and `min` (minute)
     * coexist without a namespace. **So the only handle a row can hold is the symbol**, and it is unambiguous
     * *within a category* — which is exactly the scope this key has, **because the first half of the key is
     * the category.** I2's alias worry is therefore answered by the composite key rather than by a
     * disambiguating id the data model does not have.
     */
    @ColumnInfo(name = ConversionRow.FROM_UNIT)
    val fromUnitSymbol: String,

    /** What the user had in the field, with the source unit's symbol: `1000 km`. */
    @ColumnInfo(name = ConversionRow.EXPRESSION)
    val expression: String,

    /** The bounded result, with the target unit's symbol. See `previewTruncated` for the bound. */
    @ColumnInfo(name = ConversionRow.PREVIEW)
    val preview: String,

    /**
     * Whether [preview] was cut to fit its bound, **stored rather than re-derived.**
     *
     * **§9.3: "A row whose preview was truncated is marked as such in the sheet. Nothing pretends to be
     * whole."** **Re-deriving it from `preview.length` on read would work today and be wrong the day the
     * bound moves**, and it would be wrong silently — a preview that happened to land exactly on the bound
     * would read as truncated and one a character short would not.
     */
    @ColumnInfo(name = ConversionRow.PREVIEW_TRUNCATED)
    val previewTruncated: Boolean,

    /** Epoch millis of the last write to this row, and it moves every time the row is replaced. */
    @ColumnInfo(name = ConversionRow.UPDATED_AT)
    val updatedAt: Long,
) {
    companion object {
        /** The table's name, and the one place it is written. */
        const val TABLE = "conversions"

        /** O5's ruling: 10 000 stored. See the class KDoc for why it is not the same number as [SHOWN]. */
        const val LIMIT = 10_000

        /** O5's ruling: 200 shown, the rest searched for. See the class KDoc. */
        const val SHOWN = 200

        /** The column names, named once because two entities' worth of queries quote them. */
        const val CATEGORY = "categoryId"
        const val FROM_UNIT = "fromUnitSymbol"
        const val EXPRESSION = "expression"
        const val PREVIEW = "preview"
        const val PREVIEW_TRUNCATED = "previewTruncated"
        const val UPDATED_AT = "updatedAt"
    }
}

/**
 * The row a [SettledConversion] becomes, **and the whole of the mapping.**
 *
 * **[updatedAt] is a parameter and not `System.currentTimeMillis()` in the body, for `HistoryRow.of`'s
 * stated reason: every row's instant is a fact about when the user paused, and a test that cannot choose it
 * cannot assert an ordering** — it would have to assert on "whatever the clock said", which is not an
 * assertion. **The default is the clock, so the only production caller passes nothing.**
 *
 * **Nothing is reformatted on the way in.** The two strings arrive already formatted at their units' own
 * `displaySignificant`, **so a stored row cannot disagree with the screen it came from** — which is the
 * whole reason `CommittedResult.result` is a string and the same reason `HistoryRow`'s two are.
 */
internal fun ConversionRow.Companion.of(
    settled: SettledConversion,
    updatedAt: Long = System.currentTimeMillis(),
): ConversionRow = ConversionRow(
    categoryId = settled.categoryId,
    fromUnitSymbol = settled.fromUnitSymbol,
    expression = settled.expression,
    preview = settled.preview,
    previewTruncated = settled.previewTruncated,
    updatedAt = updatedAt,
)

/**
 * The rows after [settled] has been recorded, **and the whole of the identity and eviction rule.**
 *
 * ## Why this is a pure function and the DAO is a shell — §9.2 verbatim
 *
 **A real SQLite is unreachable from `:app`'s JVM tests.** `RoomOnJvmTest` *runs Room's own builder and
 * asserts that it fails*, so this is a checked fact rather than an excuse: `isReturnDefaultValues = true`
 * makes `Context.applicationContext` return `null` and there is no database to open. **Logic inside the DAO
 * would therefore be a load-bearing, untestable contract** — precisely what the roadmap exists to prevent.
 * **So the identity pair and the cap are here, where a JVM suite reaches them, and [ConversionDao] hands
 * `settled` to Room and nothing else.**
 *
 ## The three cases, and the third is the reason this is not a `map`
 *
 - **Same key: replaced.** Typing `1`, `1.2`, `12` produces **one** row, updated — which is §9.1's whole
 *   claim and the reason the key is a composite of the category and the source unit rather than a
 *   timestamp. **The replaced row keeps its position in the list**, because the list is ordered by
 *   [updatedAt] and the write carries a later one.
 * - **Different key: appended at the front,** because the list is read newest-first and a row that was just
 *   written is the newest. **Prepending rather than appending is what makes [upsertConversion] and
 *   [ConversionDao.recent] agree about which end of the table is the top** — the same failure `HistoryDao`'s
 *   `NEWEST_FIRST` constant exists to prevent, and here the order lives in the list itself rather than in
 *   SQL.
 * - **Over [LIMIT]: the oldest go.** Sorted by [updatedAt] and cut from the tail.
 *
 ## Sorting before cutting, and why a cut-then-sort would pass today
 *
 **The rows are sorted newest-first and *then* truncated, so the eviction is by time and not by insertion
 * order.** A converter row's position moves every time the user pauses, **so a table ordered by insertion
 * would evict the conversion somebody has been editing all afternoon while keeping four they typed in a
 * row once a minute** — and it would do that without any row looking wrong.
 */
internal fun upsertConversion(
    rows: List<ConversionRow>,
    settled: ConversionRow,
    limit: Int = ConversionRow.LIMIT,
): List<ConversionRow> {
    val kept = rows.filterNot { it.categoryId == settled.categoryId && it.fromUnitSymbol == settled.fromUnitSymbol }
    return (kept + settled)
        .sortedByDescending { it.updatedAt }
        .take(limit)
}