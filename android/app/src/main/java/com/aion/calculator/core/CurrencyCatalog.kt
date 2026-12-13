package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import com.aion.calculator.core.engine.Unit
import com.aion.calculator.core.engine.UnitCatalog
import com.aion.calculator.core.engine.UnitCategory
import com.aion.calculator.core.engine.UnitTransform
import java.math.BigDecimal

/**
 * The converter's `id` for currency, **a slug rather than a caption**, exactly as every other
 * category's is: [UnitCategory] ids are §7.3's keys ("`name` + `id`, never the caption"), and a
 * settled conversion row keys on this string together with the source symbol.
 */
internal const val CURRENCY_CATEGORY_ID = "currency"

/**
 * The ISO date the rate table was taken at, **kept beside the rates rather than in one place only.**
 *
 * D-P5-7: a stale rate that admits its date is honest and a live-looking one is not, so the date is
 * not documentation — it is drawn on the converter screen ([CURRENCY_OFFLINE_CAPTION]) whenever
 * this category is open. The ISO form is the record; [CURRENCY_AS_OF_DISPLAY] is its drawing.
 */
internal const val CURRENCY_RATES_AS_OF = "2026-12-11"

/** [CURRENCY_RATES_AS_OF] as the screen draws it. Both are pinned by `CurrencyCatalogTest`. */
internal const val CURRENCY_AS_OF_DISPLAY = "11 Dec 2026"

/**
 * The sentence the currency category carries under the converter's header, **derived from
 * [CURRENCY_AS_OF_DISPLAY] so the drawing and the record cannot drift apart** — a second literal
 * would be a second answer to "as of when", and the two would disagree the first time the table
 * is refreshed and only one of them is edited.
 */
internal const val CURRENCY_OFFLINE_CAPTION = "Offline rates · $CURRENCY_AS_OF_DISPLAY"

/**
 * Sixteen major currencies against the US dollar, **as data in `:app` and never in the engine.**
 *
 * ## Why the table lives here and not in `UnitCatalog` (pre-flight ruling, spec over plan)
 *
 * **Phase 5's architecture constraint is that the engine's public surface does not change**, and
 * the plan's Task 7 wording put the table in `UnitCatalog` anyway. The spec is the binding
 * authority, so the table is `:app` data, [ConvertCore] merges it after the engine's own
 * categories ([CONVERTER_CATEGORIES]), and `:core:engine` gains no name. The cost is one merge
 * point and one arithmetic exception ([ConvertCore]'s currency route, whose KDoc owns the why);
 * the benefit is that a snapshot table with an as-of date — a presentation fact, not a measurement
 * definition — never widens the engine's definitional surface.
 *
 * ## Direction is the whole contract, and it is the engine's own
 *
 * **Each rate is "units of this currency per one US dollar"** — the figure a traveller reads —
 * and each unit's [UnitTransform.Scale] factor is its reciprocal, *US dollars per one unit*,
 * computed once at [ENGINE_CONTEXT]. That is the only spelling the engine's route understands:
 * `toBase` multiplies (into the USD base) and `fromBase` divides (out of it), so `100 USD → EUR`
 * is `100 / (1 / 0.92)` and `100 EUR → USD` is `100 × (1 / 0.92)`. `CurrencyCatalogTest` pins
 * both directions against the table itself, JPY included, because a rate read backwards is the
 * one error no positivity check can see.
 *
 * ## `exact = true`, **because the table literal is the definition**
 *
 * **A market rate is not exact about the world, and the as-of caption is where that is admitted**
 * — not in the display width. Within this app the stored literal *is* the definition, the same
 * sense in which `°F`'s 5/9 is an exact definition with inexact storage, so the units take
 * [Unit.EXACT_DISPLAY_SIGNIFICANT] digits and the row shows the table's arithmetic faithfully
 * rather than a ten-digit truncation of it. The rates are plausible major values as of
 * [CURRENCY_RATES_AS_OF]; no test pins them against a remembered market rate, only against the
 * table's own arithmetic.
 */
internal object CurrencyCatalog {

    /**
     * `(symbol, name, units per one US dollar)` in the picker's order, **the one literal table.**
     *
     * [UNITS_PER_USD] and [CATEGORY]'s units are both derived from this list, so the map a test
     * reads and the factors the converter multiplies by are two views of one literal rather than
     * two tables that could disagree. Rates are strings so every value is the exact decimal it
     * spells — `BigDecimal(0.92)` would store the binary approximation of it.
     */
    private val TABLE: List<Triple<String, String, String>> = listOf(
        Triple("USD", "US dollar", "1"),
        Triple("EUR", "euro", "0.92"),
        Triple("GBP", "pound sterling", "0.79"),
        Triple("JPY", "Japanese yen", "157.50"),
        Triple("CHF", "Swiss franc", "0.88"),
        Triple("CAD", "Canadian dollar", "1.36"),
        Triple("AUD", "Australian dollar", "1.52"),
        Triple("NZD", "New Zealand dollar", "1.67"),
        Triple("CNY", "Chinese yuan", "7.24"),
        Triple("INR", "Indian rupee", "83.60"),
        Triple("KRW", "South Korean won", "1380"),
        Triple("SEK", "Swedish krona", "10.45"),
        Triple("NOK", "Norwegian krone", "10.80"),
        Triple("DKK", "Danish krone", "6.87"),
        Triple("SGD", "Singapore dollar", "1.34"),
        Triple("HKD", "Hong Kong dollar", "7.80"),
    )

    /**
     * Units of each currency per one US dollar, **in table order**, USD itself at one.
     *
     * The readable form of the table — what a reader checks a rate against — and the map
     * `CurrencyCatalogTest` derives its expectations from. Every value is positive: a rate of
     * zero would make the reciprocal factor a division by zero at table-build time rather than a
     * wrong answer at conversion time, and the test holds all sixteen to `signum() > 0`.
     */
    val UNITS_PER_USD: Map<String, BigDecimal> =
        TABLE.associate { (symbol, _, rate) -> symbol to BigDecimal(rate) }

    /**
     * The currency category as [ConvertCore] consumes it, **base USD, sixteen units, last.**
     *
     * Built from [TABLE] through [Unit.of] like every engine row, with the factor the reciprocal
     * of the rate at [ENGINE_CONTEXT] — so the category converts through the same multiply-in /
     * divide-out spellings as Length, and the only place that route is re-walked outside the
     * engine is the one [ConvertCore] documents for exactly this membership reason.
     */
    val CATEGORY: UnitCategory = UnitCategory(
        id = CURRENCY_CATEGORY_ID,
        name = "Currency",
        baseSymbol = "USD",
        units = TABLE.map { (symbol, name, rate) ->
            Unit.of(
                symbol = symbol,
                name = name,
                transform = UnitTransform.Scale(BigDecimal.ONE.divide(BigDecimal(rate), ENGINE_CONTEXT)),
                exact = true,
            )
        },
    )

    /**
     * Whether [unit] is one of this category's, **by value rather than by symbol.**
     *
     * Value equality is the engine's own membership test ([Unit]'s KDoc: a unit is never resolved
     * by name), and symbols are not unique across the whole catalog — `m` is a metre here and a
     * minute there — so a symbol-keyed answer would be a second, weaker definition of the same
     * question. [ConvertCore] asks this to decide which arithmetic path a conversion takes.
     */
    fun isCurrencyUnit(unit: Unit): Boolean = CATEGORY.units.contains(unit)
}

/**
 * Every category the converter offers, **the engine's seventeen with currency last.**
 *
 * The merge point the pre-flight ruling bought: [UnitCatalog.categories] keeps its seventeen
 * definitional categories and its `length` default untouched, and currency joins after them
 * because a snapshot rate table is a presentation addition that arrives latest, not a
 * measurement that renumbers the catalog. [ConvertCore]'s category lookups and the picker's
 * groups both read this list, so the core and the sheet cannot disagree about what exists.
 */
internal val CONVERTER_CATEGORIES: List<UnitCategory> =
    UnitCatalog.categories + CurrencyCatalog.CATEGORY
