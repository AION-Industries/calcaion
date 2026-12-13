package com.aion.calculator.ui

import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.history.ConversionRow
import com.aion.calculator.history.HistoryRow
import com.aion.calculator.history.calculatorMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The two strings a history row shows besides its two numbers, and **the whole of the display edge's
 * work on a stored row.**
 *
 * ## Why these are pure functions and not code in the composable
 *
 * **`HistoryRow.createdAt` is epoch millis and the label is the user's local time, and the conversion
 * is here rather than in `MoreScreen` for the reason the drawer rows are in `ToolDestination.kt`:
 * `:app` has no Compose UI testing, so anything that can be a function is a function and is tested.**
 * **`HistoryLabelsTest` holds [stampFor] exactly and [historyTimeLabel] as far as a machine's locale
 * allows**, and the gap between those two claims is stated in the test rather than glossed.
 *
 * **The zone is a parameter and not read inside.** It defaults to [ZoneId.systemDefault], which is what
 * the app wants and what a test cannot rely on — a machine in one country and a phone in another are
 * the same code, and the difference is exactly what this file is about.
 */

/**
 * Which of a row's two time formats it gets, and **the decision the test can hold exactly.**
 *
 * **A [LocalDate] comparison and not a millisecond arithmetic one**, and the reason is a real
 * behaviour: `14:59:59.900` and `15:00:00.100` are 200 ms apart and are on different days, and a
 * difference-in-millis threshold would call them the same day. **The two dates are what the user's
 * calendar says**, which is the only thing that should decide whether a row reads as a time or as a
 * date.
 */
internal enum class HistoryStamp {
    /** Same local day: the time alone, because the date is the one thing the user already knows. */
    TODAY,

    /** Any other day, and the date is drawn with it — a list of times is a lie after midnight. */
    EARLIER,
}

/**
 * Whether [createdAt] falls on the same local day as [now].
 *
 * **Both instants go through the same zone**, and taking the zone from one of them would be a bug: a
 * row written before a flight and read after it has a different "today" from the row's own clock, and
 * the day a user sees is theirs.
 */
internal fun stampFor(
    createdAt: Long,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): HistoryStamp =
    if (localDate(createdAt, zone) == localDate(now, zone)) HistoryStamp.TODAY else HistoryStamp.EARLIER

/**
 * The stamp a row is drawn with, in the user's locale and their own zone.
 *
 * **A localized formatter and not a hand-written pattern, because a hand-written pattern would be a
 * twelve-hour clock for a user whose locale writes twenty-four and a month name for one whose locale
 * writes a number.** `ofLocalizedTime(SHORT)` and `ofLocalizedDateTime(MEDIUM, SHORT)` are the platform's
 * answers, in the platform's convention, and they follow the device rather than this file.
 *
 * **`minSdk 26` is what makes `java.time` usable here with no desugaring**, which is one of the
 * reasons that floor is where it is.
 */
internal fun historyTimeLabel(
    createdAt: Long,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val moment = Instant.ofEpochMilli(createdAt).atZone(zone)
    return when (stampFor(createdAt, now, zone)) {
        HistoryStamp.TODAY -> TIME.format(moment)
        HistoryStamp.EARLIER -> DATE_AND_TIME.format(moment)
    }
}

/**
 * One row on the merged history list, **as a value with no knowledge of which table it came from.**
 *
 * ## Why there is a merge type at all, when §9 says "a second entity"
 *
 **The two entities are separate for *storage* and merged for *display*, and those are two different
 decisions.** Separate storage is §9's whole argument — a composite key against an autoincrement, replace
 against append, and a hot query that does not carry nullable converter columns. **Merged display is what a
 person means by "my history"**, and drawing two lists under one header with a `LazyColumn` per table would
 be two lists that each claim to be the history.
 *
 **So the merge happens once, in a pure function, and the screen draws one list of [HistoryEntry].** The
 * function is pure and it is a JVM test's whole subject: `HistoryEntryTest` holds that the two sources are
 * interleaved **newest first**, that each source keeps its own order, and that a tie is resolved the same
 * way in both — **which is the one decision a merge cannot avoid and the one nobody would think to write
 * down.**
 *
 ## The instant is the merge key, and **a tie is a tie in the order the sources arrive**
 *
 **[at] is epoch millis for both kinds of row, which is the one thing they share** — and it is shared
 * *because* both entities store a `Long` for it, `createdAt` for a calculation and `updatedAt` for a
 * conversion. **Sorting on an instant rather than on the string is what makes the interleaving correct**, and
 * a conversion row's timestamp moving on every replacement is the reason the tie rule matters: **two rows
 * written in the same millisecond are the normal case for a converter** and the rare one for the calculator.
 *
 **A tie keeps calculations before conversions, and that is a stated choice rather than a default.** A
 * `sortedWith` on the instant alone is stable, **so the order would be whatever order the two sources were
 * merged in** — and a reader would see the tool's own list order change depending on which screen's rows
 * happened to be collected first. **Putting the calculation first is also the better answer**: §3.7's row
 * records a thing the user deliberately committed with `=`, and a conversion records a field they paused in.
 */
internal data class HistoryEntry(
    /** Epoch millis, and the merge key. See the class KDoc. */
    val at: Long,
    /** What the user sees as the row's heading: `2+3` for a calculation, `1000 km` for a conversion. */
    val expression: String,
    /** The answer beside it: `5`, or `621.371192237334 mi`. */
    val result: String,
    /** The tool's caption, and the two rows' captions are already in the display edge's own vocabulary. */
    val caption: String,
)

/**
 * How many rows the merged history list draws, **and the one ceiling on one list.**
 *
 * **A display cap and not a storage cap.** The calculator table keeps [HistoryRow.LIMIT] rows and
 * the conversion table keeps far more, because each table answers its own storage question. The
 * screen, though, draws one merged list — and one list with two generous sources behind it can
 * grow to roughly 700 rows, which is a diary nobody scrolls. So the merge is cut at the newest
 * [HISTORY_DISPLAY_LIMIT] instants whichever table they came from, and nothing stored is deleted
 * to achieve it: the cap is a property of the reading, not of the tables.
 */
internal const val HISTORY_DISPLAY_LIMIT = 200

/** Which day-section a group of merged rows belongs to. */
internal enum class HistorySectionKind {
    /** The local calendar day of the group's rows is today. */
    TODAY,

    /** The local calendar day of the group's rows is yesterday. */
    YESTERDAY,

    /** Any earlier local calendar day; the section is titled with its date. */
    EARLIER,
}

/**
 * One day-section of the merged history: a title, its calendar date, and its rows in order.
 *
 * **The date travels with the title rather than being re-derived from the first row**, because the
 * title is a rendering of the date and a reader comparing the two should find one fact, not two
 * spellings of it. Rows are newest first, as [mergeHistory] left them.
 */
internal data class HistoryGroup(
    /** Which kind of day this section is. */
    val kind: HistorySectionKind,
    /** The local calendar date every row in [entries] falls on. */
    val date: LocalDate,
    /** The section's title: `Today`, `Yesterday`, or the date in the user's locale. */
    val title: String,
    /** The section's rows, newest first. */
    val entries: List<HistoryEntry>,
)

/**
 * The merged rows grouped by local calendar day, **newest day first, newest row first within it.**
 *
 * **A calendar-day comparison and not a millisecond threshold**, for the same reason [stampFor]
 * made that choice: a row 200 ms before midnight and a row 200 ms after it are 400 ms apart and
 * belong to different sections. Both the rows and [nowMillis] go through the one injected [zone],
 * so the section a flying user sees is the day their clock now says.
 *
 * The input is expected newest-first from [mergeHistory]; the grouping preserves that order
 * within each day and orders the days themselves newest first, so a shuffled input still draws
 * in reading order rather than in arrival order.
 */
internal fun groupHistoryByDay(
    rows: List<HistoryEntry>,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): List<HistoryGroup> {
    val today = localDate(nowMillis, zone)
    val yesterday = today.minusDays(1)
    return rows
        .groupBy { localDate(it.at, zone) }
        .entries
        .sortedByDescending { it.key }
        .map { (date, dayRows) ->
            val kind = when (date) {
                today -> HistorySectionKind.TODAY
                yesterday -> HistorySectionKind.YESTERDAY
                else -> HistorySectionKind.EARLIER
            }
            val title = when (kind) {
                HistorySectionKind.TODAY -> "Today"
                HistorySectionKind.YESTERDAY -> "Yesterday"
                HistorySectionKind.EARLIER -> DATE_SECTION.format(date)
            }
            HistoryGroup(kind, date, title, dayRows.sortedByDescending { it.at })
        }
}

/**
 * The two sources merged into one list, **newest first.**
 *
 * **The calculation rows first in the *input* and a stable sort, and the stability is what decides a tie.**
 * `List.sortedWith` is documented stable, **so with the calculations merged first a same-millisecond tie
 * resolves to the calculation** — which is the choice [HistoryEntry]'s KDoc makes, and it is *free* here
 * rather than an extra comparator clause. **A comparator that spelled out "calculation before conversion"
 * would be the same answer written twice**, and a reader comparing the two would have to check they agreed.
 *
 **No deduplication, and that is deliberate.** `HistoryStore` rejects a repeated *calculation* on the
 calculator side and `upsertConversion` replaces a repeated *conversion* on the converter side, **so each
 source has already applied its own rule and there is nothing for a merge to arbitrate.** A dedupe here would
 be a third rule applied to rows neither store knows about.
 *
 **`previewTruncated` is not carried, and the omission is stated rather than forgotten.** §9.3 says a truncated
 preview is marked *in the sheet*, and the sheet is the converter's own preview surface rather than this list
 — **the history row shows the stored preview verbatim, ellipsis and all, which is exactly the mark §9.3
 asks for.**
 */
internal fun mergeHistory(
    calculations: List<HistoryRow>,
    conversions: List<ConversionRow>,
): List<HistoryEntry> = (
    calculations.map { HistoryEntry(it.createdAt, it.expression, it.result, it.calculatorMode().displayName()) } +
        conversions.map { HistoryEntry(it.updatedAt, it.expression, it.preview, "Convert") }
    ).sortedByDescending { it.at }.take(HISTORY_DISPLAY_LIMIT)

/**
 * The tool a row is labelled with, **in words rather than in the enum's stored name.**
 *
 * **A copy of two words, and it stopped being a copy when Task 3 deleted `ModeSelector.kt`.** The
 * reason it was ever a copy is gone: `:core:designsystem` published `SAMPLE_MODES` only because the
 * segmented control drew them, and that control no longer exists, so there is nothing to copy *from*
 * and `SAMPLE_MODES` went with it. **What did not change is the storage convention and the reason for
 * the KDoc standing at all** — what is stored is [CalculatorMode.name] in both this app's saved state
 * and the history table, so a rename that changed one of these strings would leave storage correct and
 * a caption out of date, the cheap kind of drift.
 *
 * **A caption and not a filter, and the tool is not a way to re-run a calculation in phase 1.** A
 * history row that offered to re-run in another tool would be a control whose action is not defined
 * yet, and the brief's own note — that the mode control lived *inside* the calculator — stopped being
 * true when the control was deleted.
 *
 * **The caption is the tool's name and not a keypad's, and the `when` is the whole of the mapping.** It
 * has one branch per value and `CalculatorMode` grows a branch per tool, which is a change to two
 * places rather than one and `HistoryLabelsTest` is what says so.
 *
 * ## The count, and why Matrix is a value where Convert is not
 *
 **Phase 2 shipped a tool and did *not* add a [CalculatorMode] value for it**, **The reason is the entity split, and `HistoryLabels.kt`'s merge is where it shows.** A
 * conversion row carries no `mode` column at all — §9's table has `(categoryId, fromUnitSymbol)` and nothing
 * else — **so a `CalculatorMode.CONVERT` would be a value no commit can ever carry, stored in a column no
 * conversion writes.** That is the "field with no writer" `CalculatorUiState.mode`'s KDoc argues about at
 * length, and it is why the converter's caption is the literal `"Convert"` in [mergeHistory] rather than a
 * branch here.
 *
 * **Matrix is the opposite shape, and that is why it *is* a value.** A settled workbench operation records
 * a [com.aion.calculator.core.CommittedResult] in this same table — expression, result and
 * `CalculatorMode.MATRIX` — so the value has a writer and the caption above is a branch, not a literal
 * smuggled into [mergeHistory]. `HistoryLabelsTest` holds the round trip.
 *
 **What that costs is the invariant `Keypad.kt` records: "a destination is live exactly when it has a
 * `CalculatorMode` value".** It is now false for Convert, **deliberately and for the reason above** — the
 * invariant describes the *calculator's* model of tools, and a tool that has its own state class and its own
 * table is not one of them. That KDoc is the place the deviation is recorded.
 */
internal fun CalculatorMode.displayName(): String = when (this) {
    CalculatorMode.SCIENTIFIC -> "Scientific"
    CalculatorMode.MATRIX -> "Matrix"
    CalculatorMode.BASIC -> "Basic"
}

/** The local calendar day [epochMillis] falls on. */
private fun localDate(epochMillis: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

/**
 * **Held rather than built per row**, because a `DateTimeFormatter` compiles a pattern and a list of
 * 500 rows would build one 500 times to draw five hundred short strings.
 */
private val TIME: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

/** See [TIME]. */
private val DATE_AND_TIME: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

/** The dated section title for [HistorySectionKind.EARLIER], in the user's locale. See [TIME]. */
private val DATE_SECTION: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
