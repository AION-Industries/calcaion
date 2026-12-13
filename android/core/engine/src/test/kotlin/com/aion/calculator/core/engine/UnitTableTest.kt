package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The unit table as data: what is in it, what the rules say about it, and every number in it asserted
 * against a value derived by hand.
 *
 * ## Cross-phase rule 5, and this is the file it is kept in
 *
 * **"Every formula is asserted against a known value, and the assertion's derivation is written down next
 * to it."** The rule exists because of the `acosh` episode in Phase 1 — a formula 50× wrong that still
 * looked right — and a unit table is 142 numbers of exactly the kind that can be 50× wrong without
 * looking it. **So each pinned conversion below carries the arithmetic that produces its right-hand side,
 * and the derivation is not a comment at the bottom of the file: it is the first line of the assertion's
 * message**, so a failure says what was expected and why before it says what was found.
 *
 * ## The three rules this file holds, and each is checkable rather than merely stated
 *
 * 1. **§6.4 — `displaySignificant` is 12 for an exact unit and 10 for an inexact one**, one expression over
 *    the table. A hand-written per-row digit count is 142 opportunities to be wrong, so this walks every
 *    row and asserts the rule.
 * 2. **§6.3 — a factor carries at least [ENGINE_CONTEXT]'s significant digits**, so the table is never the
 *    thing that limits precision.
 * 3. **A category is complete enough to convert**: it carries its own base unit, and no two of its units
 *    share a symbol.
 */
class UnitTableTest {

    /**
     * **Every category this build has shipped, in §6.1's order, on §6.1's base symbols, and the base unit
     * is a row like any other.**
     *
     * **The name states an invariant rather than a batch, and it is named that way on purpose.** The first
     * version of this assertion was `Batch 1 ships Length, Temperature, Volume and Angle on the bases the
     * spec names`, which was a statement about a moment: **Batch 2 added four categories, and a test whose
     * name enumerates the shipped set has to be rewritten every time the table grows — so the first thing
     * that would fail is the name, not the table.** It states instead what is actually being asserted, which
     * survives the next three batches without an edit: the shipped categories are §6.1's, in §6.1's order,
     * each on the base unit §6.1 names for it. **The *body* of it is the part that grows, and that is
     * unavoidable: the expected list is written out rather than derived, so adding a category is an edit
     * here on purpose.** Batch 3 added Speed, Acceleration, Pressure and Force and this is the fourth time
     * the list below has grown — the twelve rows are §6.1's first three batches and the remaining five are
     * named in the design spec's own table.
     *
     * **The expected list is written out rather than derived from the table**, because a list derived from
     * the table agrees with the table by construction and would go green if a category were renamed or
     * reordered without anybody deciding. §6.1 is the authority and the count is not this file's.
     *
     * **The base symbols are the part that reads as trivia and is the part with teeth.** Seventeen rows now,
     * and the pairs beside each other are the reason [UnitCategory.id] exists: `m` is the metre and `kg`
     * the kilogram and `g` the gram and `mg` the milligram, so a symbol-keyed lookup could not hold three
     * of the four in Mass alone, let alone across seventeen categories. **Batch 3 added the sharpest pair of
     * all** — `g` is Mass's gram *and* Acceleration's standard gravity — **and Batch 4 added the second:
     * `mm` is Length's millimetre *and* Typography's base unit**, four hundred and forty-eight of nothing
     * to do with each other, the same symbol in two categories, no global uniqueness anywhere in the type.
     * **Two symbols, two categories, no global uniqueness, and that is by design**: §5.1's answer to the
     * alias problem is the [UnitCategory.id] and the value-keyed lookup, not a namespace on the symbol.
     *
     * **Batch 4's five bases are the sharpest row of the whole list, and the reason is what the picker
     * draws rather than what it computes.** `J` and `W` are the joule and the watt, `Hz` the hertz, `km/L`
     * a compound of two of the base units other categories already carry — **and `mm` is a length that
     * Length also has**, so a sheet that draws the base beside the name has to be told the two apart
     * somewhere, and the id is where it is told.
     */
    @Test
    fun `the shipped categories are the spec's, in the spec's order, each on the base unit it names`() {
        assertEquals(
            "§6.1's category list, in its order, each on the base unit it names: metre, kelvin, litre, " +
                "degree, kilogram, square metre, second, byte, metre per second, metre per second squared, " +
                "pascal, newton, joule, watt, hertz, kilometre per litre and millimetre. The base is what " +
                "every conversion passes through, so a category on the wrong base is a category whose " +
                "factors are all off by a constant — and 'km/L' is the base that keeps Fuel economy's one " +
                "reciprocal down to one row",
            listOf(
                "length", "temperature", "volume", "angle",
                "mass", "area", "time", "data",
                "speed", "acceleration", "pressure", "force",
                "energy", "power", "frequency", "fueleconomy", "typography",
            ),
            UnitCatalog.categories.map { it.id },
        )
        assertEquals(
            "and the displayed names, because the picker matches on these and a rename is a product change",
            listOf(
                "Length", "Temperature", "Volume", "Angle",
                "Mass", "Area", "Time", "Data",
                "Speed", "Acceleration", "Pressure", "Force",
                "Energy", "Power", "Frequency", "Fuel economy", "Typography",
            ),
            UnitCatalog.categories.map { it.name },
        )
        assertEquals(
            "and each base symbol, which is a separate fact from the id: 'm' is the metre here and a minute " +
                "elsewhere, 'kg' is the kilogram beside 'K' the kelvin, 's' is the second here while " +
                "'S' is nothing at all, 'g' is the gram in Mass and the standard gravity in Acceleration, " +
                "'mm' is the millimetre in Typography and a thousandth of a metre in Length, 'm/s' the " +
                "speed base is the metre over a second rather than any of the three Speed rows that read " +
                "like a symbol, and 'km/L' is Fuel economy's base built from two units three other " +
                "categories already carry — which is the alias the roadmap raises twice and the id exists " +
                "to disambiguate",
            listOf(
                "m", "K", "L", "°", "kg", "m²", "s", "B", "m/s", "m/s²", "Pa", "N",
                "J", "W", "Hz", "km/L", "mm",
            ),
            UnitCatalog.categories.map { it.baseSymbol },
        )
        for (category in UnitCatalog.categories) {
            assertTrue(
                "${category.id} names ${category.baseSymbol} as its base but does not carry it",
                category.units.any { it.symbol == category.baseSymbol },
            )
            assertEquals(
                "${category.id}'s base is a member of its own units rather than a name nothing resolves",
                category.baseSymbol,
                category.base.symbol,
            )
        }
    }

    /**
     * **Every unit this build has shipped, with §6.1's per-category counts, and now three categories tie
     * for the smallest at four units each.**
     *
     * **Like the assertion above, the name states the invariant rather than the batch**, for the same
     * reason: a name reading "Batch 1 is 41 units" is a statement about a moment, so Batch 2 made the name
     * a lie before it made the numbers a lie. **What is asserted is what survives to the last batch**:
     * the shipped total is §6.1's running total for the batches that have landed, the per-category map is
     * §6.1's own, and a category far below the seventeen §6.1 promises is still the minimum.
     *
     * **§6.1's table says 41 for the first four, 48 for the next four, 25 for Batch 3's and 28 for this
     * one, so all four are asserted** — a total of 142 with the wrong distribution would satisfy the total
     * alone. **The smallest-category claim is the load-bearing one**: it exists "to prove the layout does
     * not assume seventeen rows", and that claim only stays a claim while it is the minimum, so the
     * minimum is asserted rather than described.
     *
     * **Batch 4 changed this assertion's shape twice over, and both are facts about the five new
     * categories rather than preferences.** Fuel economy has **four** units, so a "Temperature's four and
     * Acceleration's four tie" pairing became a triple and Angle's six fell off the list of three. **The
     * tie reinforces the claim rather than weakening it**: three independent categories now sit at a
     * quarter of the width, and **Fuel economy's four carry the batch's most structurally distinct row in
     * them — the table's only `Reciprocal`, on a base (`km/L`) that is itself a compound of two units from
     * three other categories.** So a layout hard-coded to seventeen rows now has a fourth way to fail, and
     * one of the three minima is a category whose base is not a name at all.
     */
    @Test
    fun `the shipped catalog is 142 units, and three categories tie for the smallest at four each`() {
        val counts = UnitCatalog.categories.associate { it.id to it.units.size }
        assertEquals(
            "§6.1's per-category counts, 17 + 4 + 14 + 6 for the first four, 11 + 12 + 14 + 11 for the " +
                "next four, 7 + 4 + 8 + 6 for Speed, Acceleration, Pressure and Force, and 9 + 5 + 5 + 4 " +
                "+ 5 for this batch. Angle's six is not an oversight — it is small on purpose, so a layout " +
                "hard-coded to seventeen rows fails on it, and **Fuel economy's four ties Temperature's " +
                "and Acceleration's for smaller still**",
            mapOf(
                "length" to 17,
                "temperature" to 4,
                "volume" to 14,
                "angle" to 6,
                "mass" to 11,
                "area" to 12,
                "time" to 14,
                "data" to 11,
                "speed" to 7,
                "acceleration" to 4,
                "pressure" to 8,
                "force" to 6,
                "energy" to 9,
                "power" to 5,
                "frequency" to 5,
                "fueleconomy" to 4,
                "typography" to 5,
            ),
            counts,
        )
        assertEquals(
            "§6.1's running total for the batches that have landed: 41 + 48 + 25 + 28",
            142,
            UnitCatalog.categories.sumOf { it.units.size },
        )
        assertEquals(
            "and the three smallest categories, in order — **which is what Batch 4 changed, and why this " +
                "assertion is a list of three rather than a pair.** Temperature had four units and Angle " +
                "had six, so the first version of this said \"Temperature's four is the smallest, Angle's " +
                "six is next\" and was true when Angle was the runner-up. Acceleration's four tied " +
                "Temperature for the minimum in Batch 3, and **Fuel economy's four makes it a triple in " +
                "this one**, so Angle moved to fourth. The intent every one of these figures serves is the " +
                "same and it is asserted here instead — a category far below the seventeen §6.1 promises, " +
                "so a layout that computes 17 × 48dp rather than scrolling fails on one of them. All three " +
                "minimums are named so none of them stops being checked",
            listOf("temperature" to 4, "acceleration" to 4, "fueleconomy" to 4),
            UnitCatalog.categories.sortedBy { it.units.size }.take(3).map { it.id to it.units.size },
        )
        assertEquals(
            "and no symbol appears twice inside one category, because a symbol is what a user reads beside " +
                "a number and a duplicate would be two rows the picker cannot tell apart. The check is " +
                "per category rather than global because 'm' and 'min' are both legitimate in different " +
                "categories, Batch 3 added 'g' as Mass's gram and Acceleration's standard gravity, and " +
                "**this batch added 'mm' as Length's millimetre and Typography's base** — that is why " +
                "membership is asked by value",
            UnitCatalog.categories.sumOf { it.units.map(Unit::symbol).distinct().size },
            142,
        )
    }

    /**
     * **`displaySignificant` is 12 for an exact unit and 10 for an inexact one, for every row in the table.**
     *
     * **§6.4 states the rule and this walks all 142 rows against it**, which is what turns "the rule is one
     * expression over the table" from a claim into something a hand-written literal fails. **A row written
     * `Unit(...)` rather than `Unit.of(...)` can carry any digit count at all**, and this is the assertion
     * that says so.
     *
     * **The two inexact rows are `pc` and `rad`, and that is the whole of `exact = false` — across all
     * seventeen categories now.** **Batch 3's four categories added twenty-five rows and none of them was
     * inexact**, and **Batch 4's twenty-eight are all `exact = true` while *six* of their factors do not
     * terminate** (`BTU/h`, `rpm`, `point`, `pica`, `mpg (US)`, `mpg (Imp)`): **a repeating rational is
     * still an exact rational**, so those six get twelve digits while the two rows defined through π get
     * ten. **This is the single most misreadable thing about §6.4** — "the factor does not terminate" and
     * "the factor is inexact" are different statements, and only the second costs a digit.
     *
     * **A note on §6.4's own wording, because it disagrees with itself and this test follows the rule.**
     * The rule reads "`12` for a unit whose factor is `exact`, `10` for a unit whose factor is inexact"
     * and then says the second case "covers `pc`, `rad`, `′`, `″`, `°F`, `°R`". **`′`, `″`, `°F` and `°R`
     * are marked `exact` in §6.2 and `°F`'s exactness is restated as a pinned assertion in §12.1**, so
     * the enumeration and the rule cannot both hold. **The rule is what is implemented, keyed on the
     * [Unit.exact] flag**, because it is the one expression a table can be walked against, and because
     * the alternative is a hand-written set of six unit symbols — precisely the per-row literal §6.4's
     * rule exists to remove. **The visible cost is at most two digits, and only on a converted value that
     * genuinely has eleven or twelve significant figures**: `NumberFormatter` trims trailing zeros, so
     * `100 °C → 212 °F` reads `212` at either count.
     */
    @Test
    fun `every unit shows twelve digits when it is exact and ten when it is not`() {
        for (category in UnitCatalog.categories) {
            for (unit in category.units) {
                val expected = if (unit.exact) {
                    Unit.EXACT_DISPLAY_SIGNIFICANT
                } else {
                    Unit.INEXACT_DISPLAY_SIGNIFICANT
                }
                assertEquals(
                    "${category.id}/${unit.symbol}: §6.4's rule is twelve digits for an exact unit and ten " +
                        "for an inexact one, and the table is built through Unit.of so that rule is the " +
                        "only place the number is written",
                    expected,
                    unit.displaySignificant,
                )
            }
        }
        assertEquals(
            "and the two constants the rule is made of, named so a reader can see the figures rather than " +
                "infer them: twelve is well past any human need and inside MAX_DISPLAY_DIGITS (15), and ten " +
                "is two fewer because digits past the factor's own precision are noise",
            listOf(12, 10),
            listOf(Unit.EXACT_DISPLAY_SIGNIFICANT, Unit.INEXACT_DISPLAY_SIGNIFICANT),
        )
        assertTrue(
            "and both counts are inside 1..MAX_DISPLAY_DIGITS, or a unit row would format through " +
                "DisplayPolicy and be refused by its own require",
            listOf(Unit.EXACT_DISPLAY_SIGNIFICANT, Unit.INEXACT_DISPLAY_SIGNIFICANT)
                .all { it in 1..NumberFormatter.MAX_DISPLAY_DIGITS },
        )
        assertEquals(
            "the two inexact rows are pc and rad, and they are the two whose derivation is irrational: " +
                "pc = AU × 648000/π and rad = 180/π. Every other row is built from exact defining " +
                "constants, which is what Unit.exact means — see §12.1's 'exact honesty' row.",
            setOf("pc", "rad"),
            UnitCatalog.categories.flatMap { it.units }.filterNot { it.exact }.map { it.symbol }.toSet(),
        )
    }

    /**
     * **The sixteen factors that cannot be stored exactly are carried at [ENGINE_CONTEXT]'s own precision,
     * and the defect §6.3 names — `5/9` written as `0.5555555555556` — cannot survive this.**
     *
     * **The set is named rather than derived, and the reason is a limit of what the engine can see: every
     * `BigDecimal` terminates by construction.** "Terminating" in §6.3 is a fact about the *constant*
     * (`5/9` does not terminate, `0.3048` does) and the storage is a `BigDecimal`, so there is no
     * arithmetic that distinguishes the two. **So the sixteen rows whose stored digits cannot all be true
     * are named here** — which is not the per-row literal §6.4's rule exists to remove, because it is a
     * list of *which constants are irrational or repeating*, not a list of answers:
     *
     * - **`°F`'s scale and `°R`'s factor are the same number, 5/9** — the definition of the Fahrenheit
     *   interval. It appears twice because the two rows are separate units, and both are held to this.
     * - **`′` is 1/60 and `″` is 1/3600**, both non-terminating for the same reason the definition is
     *   still exact.
     * - **`pc` is `AU × 648000/π` and `rad` is `180/π`**, so no finite digit count would be exact even in
     *   principle — which is why these two are the only rows with `exact = false`.
     * - **`km/h` is 1000/3600 and `knot` is 1852/3600**, both a repeating fraction because 3600 = 2⁴ × 3² ×
     *   5² and neither numerator supplies the 3². **`mph` is `1609.344/3600` and is NOT on this list**,
     *   which is the one a reader gets wrong from the shape of the derivation alone: 1609.344 is itself
     *   terminating, so the division terminates too, at exactly `0.44704`. **The `/3600` is not what decides
     *   it — the numerator is.**
     * - **`psi` is `lbf/in²`, and both operands are exact defining constants while the quotient is not** —
     *   `4.4482216152605 / 0.00064516` is a non-terminating rational. **This is the whole of §4's `exact`
     *   field in one row**: the *definition* is exact, so `psi` is `exact = true`, and the *stored digits*
     *   are an approximation, so it belongs on this list. **A row can be on this list and be `exact`.**
     * - **`torr` is exactly 1/760 of an atmosphere**, and `101325/760` does not terminate. Its near
     *   neighbour `mmHg` is a *conventional* agreed figure and does terminate, **which is the opposite of
     *   what the two units' reputation suggests and the reason the category exists.**
     *
     * **Batch 4 added six, and the sixth is the batch's headline — so this test grew by sixty per cent in
     * one commit and its own name had to be rewritten rather than left stale.** `BTU/h`, `rpm`, `point`,
     * `pica`, `mpg (US)` and `mpg (Imp)` are all quotients of exact constants that do not come out, and
     * **all six are `exact = true`**: §6.5.3's point rather than this test's. **The two `mpg` rows are the
     * third instance of `psi`'s shape in the table and the clearest one yet** — a mile is exactly
     * 1.609344 km and the US gallon is exactly 3.785411784 L, **both fixed by international agreement,
     * while the quotient is `48000/112903` and repeats**, because 112903 = 7 × 127² supplies no 2 or 5 for
     * the denominator to cancel against. So a table that printed `3.785411784` there — the *gallon in
     * litres*, which is the number the derivation starts from — would be dimensionally wrong by a factor
     * of 8.9 and **would still round-trip perfectly**, which is why the ledger below holds the figure and
     * the relation test holds the conversion.
     *
     * **Every other factor in the seventeen categories terminates and is stored exactly**: `0.0254`,
     * `0.3048`, `1609.344`, `0.016387064`, `3.785411784`, `0.9`, `273.15`, `0.45359237`, `0.00064516`,
     * `31557600`, `0.44704`, `340.29`, `299792458`, `9.80665`, `100000`, `101325`, `4.4482216152605`,
     * `1055.05585262`, `4.184`, `735.49875`, `0.376` and the rest, and `UnitCatalog`'s KDoc carries the
     * derivation beside every one of them. **The contrast this test exists to hold is therefore "these
     * sixteen are wide, everything else is a short exact decimal"**, and it is checked from both sides so
     * that a factor added to the wrong list fails rather than going unchecked.
     *
     * **And the bound needed widening for a reason this list does not cover, which is the other half of
     * Batch 4's story.** `hp (mech)` is 745.69987158227022 — **seventeen significant digits, and every one
     * of them true**, because it is `550 × 0.3048 × 4.4482216152605`, a *product* of terminating decimals
     * rather than a quotient. So the fourteen-digit bound below now has two named exceptions rather than
     * none, and both of them are wide for the same honest reason: they are written out in full from an
     * agreed constant, or from a product of them. **See [WIDE_EXACT_FACTORS] for why the bound is about the
     * *short* rows and cannot be one number across both kinds.**
     */
    @Test
    fun `the sixteen non-terminating factors are carried at the engine's own precision`() {
        val nonTerminating: Map<String, String> = mapOf(
            "°F" to "5/9, the scale of the 180 °F interval",
            "°R" to "5/9 again, because Rankine is Fahrenheit measured from absolute zero",
            "′" to "1/60 of a degree",
            "″" to "1/3600 of a degree",
            "pc" to "AU × 648000/π, and π is irrational",
            "rad" to "180/π, and π is irrational",
            "km/h" to "1000/3600, and 3600 carries 3² that 1000 does not",
            "knot" to "1852/3600, and 1852 = 2² × 463 does not cancel 3600 either",
            "psi" to "lbf/in² = 4.4482216152605/0.00064516 — two exact constants and a repeating quotient",
            "torr" to "1/760 of a standard atmosphere, and 101325/760 repeats",
            "BTU/h" to "BTU/3600 = 1055.05585262/3600, and the IT British thermal unit does not cancel it",
            "rpm" to "1/60 of a hertz, so one revolution a minute is a sixtieth of a second's cycle",
            "point (1/72 in)" to "1/72 of the 1959 inch in millimetres, and 25.4/72 = 127/360 repeats",
            "pica (1/6 in)" to "1/6 of the 1959 inch in millimetres, and 25.4/6 = 127/30 repeats",
            "mpg (US)" to "1.609344 km / 3.785411784 L = 48000/112903, and 112903 = 7 × 127² cancels nothing",
            "mpg (Imp)" to "1.609344 km / 4.54609 L = 804672/2273045, and the Imperial gallon does not help",
        )

        for ((symbol, why) in nonTerminating) {
            // `soleUnit` rather than `unit`: **all sixteen of these symbols happen to be carried by exactly
            // one category, and this is the assertion that keeps that true.** A future category that
            // introduced a second `torr` or a second `c` would make a first-match lookup silently read the
            // wrong row, so the helper refuses instead and its message names both categories. **Batch 3 is
            // what made the distinction necessary** — `g` is now two units and the same lookup is a lie for
            // it — **and this batch is what proved it twice more, because `mm` is now two units as well**
            // and neither is on this list.
            val found = soleUnit(symbol)
            assertTrue(
                "$symbol is not in the catalog, so §6.3's precision rule cannot be checked for the factor " +
                    "that is $why",
                found != null,
            )
            val factor = factorOf(found!!.transform)
            assertTrue(
                "$symbol's factor ($why) carries ${factor.precision()} significant digits, fewer than " +
                    "ENGINE_CONTEXT's ${ENGINE_CONTEXT.precision}. §6.3: a factor narrower than the context " +
                    "silently caps every conversion that uses it, and the cap is invisible because the " +
                    "answer still looks plausible.",
                factor.precision() >= ENGINE_CONTEXT.precision,
            )
        }

        assertEquals(
            "and the sixteen rows above are all of them, so the number in this test's name is a count " +
                "rather than a figure of speech: a factor that did not terminate and was left off this " +
                "list would be caught by the bound below instead, and one that is listed twice would fail " +
                "the size check. **mph is deliberately absent** — 1609.344/3600 terminates at exactly " +
                "0.44704 — **and so is hp (mech), which is a quotient in form and a product in fact**",
            16,
            nonTerminating.size,
        )
        assertEquals(
            "and the sixteen split **two ways by what kind of non-termination they are**, because that is " +
                "the distinction §4's `exact` field is made of and it is invisible in the list above: two " +
                "are **irrational** (π in the definition) and fourteen are **repeating** (a rational whose " +
                "quotient does not terminate). **A repeating rational is an exact rational, so all " +
                "fourteen repeating rows are `exact = true`; no finite digit count would be exact for π, " +
                "so both irrational rows are `exact = false`.** This is the whole of §6.4's second branch, " +
                "and **Batch 4 is where it stops being a minority**: six of this batch's twenty-eight " +
                "factors are on the list above and not one of them is inexact",
            mapOf(
                "irrational" to setOf("pc", "rad"),
                "repeating" to setOf(
                    "°F", "°R", "′", "″", "km/h", "knot", "psi", "torr",
                    "BTU/h", "rpm", "point (1/72 in)", "pica (1/6 in)", "mpg (US)", "mpg (Imp)",
                ),
            ),
            mapOf(
                "irrational" to UnitCatalog.categories.flatMap { it.units }
                    .filterNot { it.exact }
                    .filter { it.symbol in nonTerminating }
                    .map { it.symbol }
                    .toSet(),
                "repeating" to UnitCatalog.categories.flatMap { it.units }
                    .filter { it.exact }
                    .filter { it.symbol in nonTerminating }
                    .map { it.symbol }
                    .toSet(),
            ),
        )

        // The other side of the contrast, and it is the half that keeps the list above honest: a factor
        // added to the catalog that is *not* one of the sixteen must be a short, fully-written decimal.
        // The bound is generous on purpose — `0.000000001` (the nanometre) is well inside it, and a
        // thirteenth-digit truncation of 5/9 is not.
        //
        // **The bound is fourteen, and it is a bound on the SHORT rows only — which is what Batch 4 had to
        // change, and the reason is the one row in the table that is wide *and* terminating.** `0.000000001`
        // (the nanometre) is well inside it and a thirteenth-digit truncation of 5/9 is not, so the bound
        // has teeth against exactly the defect §6.3 names. The premise is "fourteen significant digits is the
        // widest a *short* fully-written terminating decimal in this table reaches", and an earlier version
        // of this test asserted it as "the widest a fully-written terminating decimal in this table
        // reaches" — **which was false, and the light-year caught it before the pound-force did**
        // (9460730472580800 is 9.4607304725808E+15, fourteen digits) and **`hp (mech)` catches it now.**
        //
        // **`hp (mech)` is `550 × 0.3048 × 4.4482216152605 = 745.69987158227022 W`, seventeen significant
        // digits, and every one of them is true.** It is a quotient in form and a **product in fact**, and
        // the same distinction the `mph`/`km/h` pair teaches: a product of terminating decimals terminates
        // however wide the result is. **So this row is legitimately past a bound that a truncation could
        // hide in, and the bound cannot be one number across both kinds of factor** — hence
        // [WIDE_EXACT_FACTORS], which names the two terminating rows that are wide *because they are
        // written out in full from an agreed constant* rather than because they are short decimals.
        val exactlyStorable = UnitCatalog.categories
            .flatMap { it.units }
            .filterNot { it.symbol in nonTerminating }
            .filterNot { it.symbol in WIDE_EXACT_FACTORS }
        assertTrue(
            "every factor outside the two ledgers above is stored exactly, and fourteen significant digits " +
                "is the widest a *short* fully-written terminating decimal in this table reaches — the " +
                "light-year at 9.4607304725808E+15 and the pound-force's 4.4482216152605 both land on it " +
                "exactly. So a truncated non-terminating factor would land outside the named set and " +
                "outside this bound. The widest offenders would be ${
                    exactlyStorable.map { it.symbol to factorOf(it.transform).stripTrailingZeros().precision() }
                        .maxByOrNull { it.second }
                }",
            exactlyStorable.all { factorOf(it.transform).stripTrailingZeros().precision() <= 14 },
        )

        // The one named exception, held to the claim that earns it: it is wide, and it is *exact*.
        assertEquals(
            "and the one terminating row past that bound is named rather than the bound raised, because " +
                "raising it to seventeen would let a thirteen-digit truncation of 5/9 pass and the bound " +
                "would have no teeth left. **The filter excludes the sixteen named above**, which are all " +
                "past fourteen as well and are supposed to be — a non-terminating factor is *required* to " +
                "carry fifteen or more, so including them here would assert that the ledger above was " +
                "empty. **This row is wide because it is written out in full from a product of agreed " +
                "constants, not because it is an approximation** — which is the one thing the bound is " +
                "protecting",
            setOf("hp (mech)"),
            UnitCatalog.categories
                .flatMap { it.units }
                .filterNot { it.symbol in nonTerminating }
                .filter { factorOf(it.transform).stripTrailingZeros().precision() > 14 }
                .map { it.symbol }
                .toSet(),
        )
        assertEquals(
            "**and the two rows that TIE the bound rather than passing it are named here too**, because " +
                "'two rows touch fourteen and one passes it' is a claim that goes stale silently: the " +
                "light-year at 9.4607304725808E+15 and the pound-force at 4.4482216152605 are fourteen " +
                "digits exactly, and `inHg` at 3386.388640341 and the tebibyte at 1099511627776 are the " +
                "widest of the rest at thirteen. **A fourteenth-digit truncation of the pound-force would " +
                "pass the bound above, and nothing else in this file would notice** — which is why the " +
                "number is stated rather than left to the maxByOrNull in the failure message",
            setOf("ly", "lbf"),
            UnitCatalog.categories
                .flatMap { it.units }
                .filterNot { it.symbol in nonTerminating }
                .filterNot { it.symbol in WIDE_EXACT_FACTORS }
                .filter { factorOf(it.transform).stripTrailingZeros().precision() == 14 }
                .map { it.symbol }
                .toSet(),
        )
        assertExactly(
            "745.69987158227022",
            factorOf(unitIn("power", "hp (mech)").transform),
            "**the mechanical horsepower is the widest terminating factor in the table and every one of " +
                "those seventeen digits is true**: 550 × 0.3048 m × 4.4482216152605 N = 745.69987158227022 " +
                "W exactly, and a product of terminating decimals terminates however wide it is. **This is " +
                "the row that proves the bound above is about short factors rather than all of them**",
        )
    }

    /**
     * The named unit of whichever category carries it, or `null` — **a lookup for the assertions above,
     * and deliberately not a production function.**
     *
     * **The engine deliberately has no symbol lookup** (§11: "Unknown unit symbol — unrepresentable — `Unit`
     * is a value, not a lookup"), and a test helper that walked `UnitCatalog.categories` to find a unit by
     * symbol is the one place such a walk belongs: **it is what makes these assertions name the spec's
     * figures rather than re-deriving them from a table position.**
     *
     * ## It cannot address a symbol two categories share, and Batch 3 is what proved it
     *
     * **This helper answers "whichever category carries `g` first in the list", which is Mass's gram** —
     * because Mass precedes Acceleration in §6.1's order — and a call asking for Acceleration's standard
     * gravity would silently get the gram and fail against 9.80665. **That failure is real and it is how
     * this file found the problem: every Batch 3 assertion that read `g` through this helper resolved it to
     * the gram.** The fix was in the helpers rather than in the assertions, because the ambiguity is a fact
     * about the table that Batch 3 introduced deliberately, and a test that worked around it would have
     * hidden it. [unitIn], [unitInAny] and [soleUnit] are the three ways an assertion says which row it
     * means.
     */
    private fun unit(symbol: String): Unit? =
        UnitCatalog.categories.firstNotNullOfOrNull { it.unit(symbol) }

    /**
     * The named unit of the **named** category, or a failure naming both — **the lookup for a symbol two
     * categories share.**
     *
     * **Written because Batch 3 made [unit] ambiguous for the first time.** `g` is Mass's gram and
     * Acceleration's standard gravity, and a symbol-addressed lookup can only answer one of them, so any
     * assertion that needs a particular `g` asks by category id. **This is open item I2's "match on `id`
     * and `name`, never `symbol`", asserted about the test file rather than about the app** — and it is
     * also the concrete reason a picker in `:app` must key on [UnitCategory.id]: the unit *value* is what
     * [UnitCatalog.categoryOf] answers with, so two units differing in one field but the symbol are two
     * different units with no ambiguity left anywhere downstream.
     */
    private fun unitIn(categoryId: String, symbol: String): Unit {
        val category = UnitCatalog.categories.firstOrNull { it.id == categoryId }
            ?: throw AssertionError("no category called $categoryId is in the catalog")
        return requireNotNull(category.unit(symbol)) { "$symbol is not in $categoryId, whose units are " +
            "${category.units.map { it.symbol }}" }
    }

    /**
     * The named unit of whichever of [categoryIds] carries it, or `null` — **the lookup for a ledger that
     * spans several categories and therefore cannot use [soleUnit].**
     *
     * **Batch 3's ledger needs this because its own `g` is Mass's symbol rather than Acceleration's**, and
     * so does the ten-row non-terminating list. Addressing by the set of categories the ledger covers is
     * both sufficient and honest: **it says which slice of the table the claim is about**, which is the
     * same thing [LATER_CATEGORY_IDS] and [THIRD_BATCH_CATEGORY_IDS] exist for on the coverage check.
     */
    private fun unitInAny(categoryIds: Set<String>, symbol: String): Unit? =
        UnitCatalog.categories.filter { it.id in categoryIds }.firstNotNullOfOrNull { it.unit(symbol) }

    /**
     * The **one** unit in the whole catalog carrying [symbol], or a failure naming every category that does —
     * **and the helper that refuses rather than guessing.**
     *
     * **[unit] returns the first match, which is fine for a symbol nobody else uses and a silent lie for
     * one that two categories do.** This is the assertion-shaped version: a batch whose pinned figures are
     * all globally addressable can say so, and the day a future category introduces a second `torr` or a
     * second `c`, **the failure names both categories instead of the assertions below quietly reading the
     * wrong row.** That is the same discipline `UnitCatalog`'s value-keyed lookup enforces in production,
     * expressed as a test helper because §11 says the engine deliberately has no symbol lookup at all.
     */
    private fun soleUnit(symbol: String): Unit? {
        val found = UnitCatalog.categories.mapNotNull { category -> category.unit(symbol)?.let { category } }
        if (found.size > 1) {
            throw AssertionError(
                "$symbol is carried by ${found.map { it.id }}, so it cannot be addressed by symbol alone. " +
                    "§5.1's lookup is keyed on the Unit value for exactly this reason; an assertion that " +
                    "wants one of these rows must name its category, and a batch's pinned figures should " +
                    "keep using symbols that are globally unique where they can.",
            )
        }
        return found.firstOrNull()?.unit(symbol)
    }

    /**
     * **Temperature, pinned on the three figures that are not derivable by eye.**
     *
     * `0 °C = 32 °F` and `100 °C = 212 °F` are the definition; **`-40 °C = -40 °F` is the one that proves
     * the affine is right rather than merely close**, because it is the single point where the two scales
     * cross: it is the fixed point of `x → x × 5/9 + 32`, so an implementation that scaled without the
     * offset, or offset in the wrong place, would still produce `32` and `212` for the first two and
     * **would be wrong at `-40` by 17.78 degrees**. The WinForms app's `-40 °F` was the classic symptom
     * of exactly that.
     *
     * **Each is within [CONVERSION_TOLERANCE] and none is exact, and the reason is the stored factor.**
     * Fahrenheit's scale is exactly 5/9 by definition and `0.555555555555556` in storage, so every
     * Fahrenheit answer carries about one unit in the last place of the engine's fifteen digits. **The
     * deviation is bounded by the relative tolerance rather than asserted away**, which is the difference
     * between a test that pins the arithmetic and one that pins a rounding mode.
     */
    @Test
    fun `0 C is 32 F, 100 C is 212 F, and -40 C is -40 F`() {
        assertTrue(
            "0 °C = 32 °F, because 0 K = 32 °F exactly and 273.15 ÷ 5/9 = 491.67 with the offset taken off " +
                "to leave 32. The stored 5/9 is fifteen digits, so the answer is that figure to within " +
                "CONVERSION_TOLERANCE rather than bit for bit.",
            convert("0", "°C", "°F").approximately(BigDecimal("32")),
        )
        assertTrue(
            "100 °C = 212 °F, which is the defining statement of the scale: 180 °F spans 100 °C, so " +
                "373.15 K ÷ 5/9 = 673.67 and 673.67 - 459.67 = 214 is wrong by 2 — the right subtraction " +
                "leaves 212.",
            convert("100", "°C", "°F").approximately(BigDecimal("212")),
        )
        assertTrue(
            "-40 °C = -40 °F, and this is the assertion the other two cannot replace: -40 is the fixed " +
                "point of the Fahrenheit affine, so a converter that scaled without the offset, or put it " +
                "in the wrong place, still passes the two above and is 17.78 degrees wrong here",
            convert("-40", "°C", "°F").approximately(BigDecimal("-40")),
        )
        assertTrue(
            "and the crossing point is genuinely fixed rather than approximately so: 233.15 K is the base " +
                "value both sides of it share, and 233.15 ÷ 5/9 - 459.67 is -40 to within the tolerance",
            convert("-40", "°F", "°C").approximately(BigDecimal("-40")),
        )
    }

    /**
     * **Length, pinned *exactly* on three factors, which is possible only because all of them terminate.**
     *
     * **`1 ft = 0.3048 m` exactly, `1 mi = 1609.344 m` exactly, `1 nmi = 1852 m` exactly.** The word
     * "exactly" is the point and it is the reason this assertion can use [assertExactly] where
     * Temperature's cannot: `0.3048` is four terminating digits and `1609.344` is seven, so the product is
     * exact at the engine's fifteen digits and no rounding occurs anywhere on the way.
     *
     * **This is the direct contrast with the truncated `3.78541` gallon of the WinForms app this project
     * replaces**, which is not a rounding but a straight loss of four digits — and it is why
     * [assertExactly] compares with `compareTo` rather than `equals`: a `BigDecimal` that came back as
     * `0.30480` is the same number and would fail an `assertEquals`.
     */
    @Test
    fun `one foot is 0_3048 metres, one mile is 1609_344, and one nautical mile is 1852`() {
        assertExactly(
            "0.3048",
            convert("1", "ft", "m"),
            "1 ft in m, exactly — the 1959 international foot is defined as 0.3048 m and both digits " +
                "terminate",
        )
        assertExactly(
            "1609.344",
            convert("1", "mi", "m"),
            "1 mi in m, exactly — 5280 ft = 5280 × 0.3048 = 1609.344, and the product terminates",
        )
        assertExactly(
            "1852",
            convert("1", "nmi", "m"),
            "1 nmi in m, exactly — 1852 m is fixed by international agreement rather than derived, which " +
                "is why it is an integer at all",
        )
    }

    /**
     * **Volume, pinned on the gallon, and the two halves of its definition.**
     *
     * **`1 gal (US) = 231 in³`, because the US liquid gallon *is* 231 cubic inches** — a definition, not a
     * measurement, and the reason this category's factors all terminate. **`1 gal (US) = 3.785411784 L`
     * exactly** is the same fact as `231 × 0.016387064`, and both are asserted because the WinForms app's
     * `3.78541` is the truncation this row exists to replace: a truncated factor is not a rounding, it is
     * four digits gone, and it happened under an *unlabelled* gallon in a table that also had an Imperial
     * one. **D8 removes the second failure by removing the ambiguity.**
     */
    @Test
    fun `one US gallon is 231 cubic inches and 3_785411784 litres`() {
        assertExactly(
            "231",
            convert("1", "gal (US)", "in³"),
            "1 gal (US) in in³, exactly — the US liquid gallon is defined as 231 cubic inches, and 231 × " +
                "0.016387064 = 3.785411784 L is a terminating product because the inch is exact",
        )
        assertExactly(
            "3.785411784",
            convert("1", "gal (US)", "L"),
            "1 gal (US) in L, exactly — and NOT 3.78541, which is the WinForms app's truncated factor. A " +
                "truncation is not a rounding; it drops four digits outright",
        )
        assertExactly(
            "28.316846592",
            convert("1", "ft³", "L"),
            "1 ft³ in L, exactly — 1728 in³ (a foot is twelve inches on each axis) and 1728 × 0.016387064 " +
                "= 28.316846592",
        )
        assertTrue(
            "and the US label is on every tablespoon-shaped row, because D8's whole cost is that an " +
                "unlabelled gallon is ambiguous: tsp, tbsp, floz, cup, pint, quart and gal all carry (US) " +
                "and no imperial row exists in this table",
            UnitCatalog.categories.first { it.id == "volume" }.units
                .filter { it.symbol.endsWith("(US)") }
                .map { it.symbol }
                .containsAll(
                    listOf("tsp (US)", "tbsp (US)", "floz (US)", "cup (US)", "pint (US)", "quart (US)", "gal (US)"),
                ),
        )
    }

    /**
     * **Angle, pinned on the three figures that are cheap to get wrong, and on the spec's own radian
     * figure.**
     *
     * **`1 turn = 360°`** is the definition of a turn. **`100 grad = 90°`** is `90/100 × 100`: a right
     * angle is 100 gradians and 90 degrees, so a gradian is 0.9 of a degree — which is the only reason the
     * degree and not the gradian is this category's base, since `0.9` terminates and `π/200` does not.
     *
     * **`1 rad` within tolerance of `57.29577951 °`** is the assertion that catches the one defect in the
     * design spec's own table, and it is written to the spec's *ten significant digits* because that is
     * all the figure carries. **With a base of the degree, a radian's factor must be degrees per radian
     * — `180/π = 57.29577951308232…` — and the spec's table prints `π/180 = 0.017453292519943295`, which
     * is the factor for the *other* direction.** A converter built on that literal would answer
     * `1 rad = 0.017453292519943295 °`, wrong by a factor of 32.7, and the spec's own pinned figure here
     * is what says so.
     */
    @Test
    fun `one turn is 360 degrees, 100 gradians is 90, and one radian is the spec's 57_29577951`() {
        assertExactly(
            "360",
            convert("1", "turn", "°"),
            "1 turn in degrees, exactly — a turn is a complete revolution and a revolution is 360° by " +
                "definition, which is what makes it a Scale rather than something derived",
        )
        assertExactly(
            "90",
            convert("100", "grad", "°"),
            "100 grad in degrees, exactly — a right angle is 100 gradians and 90 degrees, so 90/100 = 0.9 " +
                "and 100 × 0.9 = 90 terminates",
        )

        val radian = convert("1", "rad", "°")
        assertEquals(
            "one radian in degrees, to the ten significant digits the spec's own pinned figure carries. " +
                "57.29577951 is 180/π to ten places; asserting more would be asserting a precision the " +
                "spec's number does not have",
            BigDecimal("57.29577951"),
            radian.round(java.math.MathContext(10, java.math.RoundingMode.HALF_UP)),
        )
        assertTrue(
            "and to fifteen, against the true 180/π = 57.29577951308232… rather than against the spec's " +
                "ten digits: this is an independent value, so a table that had multiplied by π/180 would " +
                "be 32.7 times too small and fail by 1700× the tolerance",
            radian.approximately(BigDecimal("57.2957795130823")),
        )
    }

    /**
     * **Every factor Mass, Area, Time and Data carry, asserted against the number its own definition
     * gives — forty-eight written-out figures, each with its arithmetic in the failure message.**
     *
     * ## Why this is a factor ledger and not forty-eight conversions
     *
     * **The conversion test below catches a factor that is wrong *relative to another one in the same
     * category*; this one catches a factor that is wrong on its own.** Those are different defects and
     * neither subsumes the other: `nanosecond` is pinned by no conversion below and no cross-category
     * relation, so a `0.00000001` where `0.000000001` belongs would round-trip perfectly, compose
     * perfectly with every neighbour, and be wrong by ten. **A property test cannot find that, because the
     * property is satisfied by a consistently wrong table** — which is the whole of rule 4's half-truth and
     * the reason rule 5 exists beside it.
     *
     * **The figures are written out rather than derived from the table**, for the reason every expected list
     * in this file is: a ledger derived from the table agrees with the table by construction. **Only the
     * *symbol coverage* is derived** — from the four categories' own unit lists, so that a factor added to
     * the table without a claim here fails rather than escaping the ledger. That derivation checks
     * completeness and nothing else, which is the one thing a derived expectation is good for.
     *
     * ## Why these forty-eight are all `exact`, and that is a fact rather than a hope
     *
     * **Every derivation below is built from a constant that is exact and terminating**, so every one of
     * these factors terminates and none of them is defined through π. **Which is the claim the non-terminating
     * factors test does not make**: that test names the rows whose stored digits cannot all be true, and
     * **Batch 2 added no entry to it**, so §6.3's precision bound and §6.4's `10`-versus-`12` split were both
     * untouched by Batch 2.
     *
     * **Correction of record: Batch 2 was right and Batch 3 changed the world around it.** The next sentence
     * used to be "**A seventh entry there is the signal that one of the derivations below is wrong**", written
     * when the list held six. **Batch 3 added four of its own — `km/h`, `knot`, `psi` and `torr` — so the list
     * holds ten, the assertion was renamed and extended, and a thirteenth entry is now the signal instead.**
     * What did *not* change is the conclusion this paragraph draws: **none of these forty-eight factors
     * terminates and none of them is defined through π, and all forty-eight are still `exact = true`** — the
     * assertion beneath this loop says so for every row. **The proof that the signal still means what it
     * means is that all four of Batch 3's new entries are `exact = true` too**, which is §6.5.2's point
     * rather than this test's: a repeating rational is an exact rational.
     */
    @Test
    fun `every factor Mass, Area, Time and Data carry is the number its own definition gives`() {
        for (claim in LATER_FACTORS) {
            // **Scoped to Batch 2's four categories, and Batch 3 is what forced that.** Every symbol in
            // this ledger was globally unique when it was written; Batch 3 added Acceleration's `g` — the
            // standard gravity — beside Mass's gram, so `soleUnit` now refuses `g` by name and the message
            // says which two categories carry it. **The catalog is not wrong: a symbol is not a key**, which
            // is §5.1's whole argument, so the lookup is scoped by the categories this ledger covers
            // rather than by the symbol. Nothing else in this ledger changed.
            val found = unitInAny(LATER_CATEGORY_IDS, claim.symbol)
            assertTrue(
                "${claim.symbol} is in the ledger below but is not in the catalog, so the factor the ledger " +
                    "holds for it is checked against nothing. A symbol mistyped here would otherwise pass " +
                    "silently and the ledger would grow a row that asserts nothing.",
                found != null,
            )
            assertExactly(
                claim.factor,
                factorOf(found!!.transform),
                "${claim.symbol}, whose factor is ${claim.derivation}",
            )
            assertTrue(
                "${claim.symbol} carries exact = false, and every derivation below is a terminating decimal " +
                    "built from a constant fixed by definition — mass from the 1959 pound, area from the " +
                    "exact inch, time from the SI second and the Julian year, data from 8 bit to the byte. " +
                    "An inexact row here would mean the derivation above is wrong, not that the rule in " +
                    "§6.4 needs a seventh case.",
                found.exact,
            )
        }

        assertEquals(
            "and the ledger covers every symbol the four categories carry and no others — a factor added to " +
                "the table without a written figure beside its derivation would escape the only assertion " +
                "that could catch it, and a figure here for a symbol the table dropped would be a claim " +
                "about nothing",
            LATER_FACTORS.map { it.symbol }.toSet(),
            UnitCatalog.categories
                .filter { it.id in LATER_CATEGORY_IDS }
                .flatMap { it.units }
                .map { it.symbol }
                .toSet(),
        )
        assertEquals(
            "and §6.1's 48 for these four categories, so a category that quietly lost a row cannot satisfy " +
                "the ledger above by losing its factor too",
            48,
            LATER_FACTORS.size,
        )
    }

    /**
     * **The relations between the new units that a wrong factor would break, each pinned exactly.**
     *
     * **These are the figures §12.1 asks for, and they are the ones worth writing by hand** because each
     * is a *relationship the reader already believes*: a stone is fourteen pounds, a short ton is two
     * thousand of them, a grain is one seven-thousandth of a pound, an acre is 43 560 square feet, a
     * fortnight is a fortnight, a kibibyte is 1024 bytes and a kilobyte is 1000, and eight bits are a
     * byte. **A table that transposed `oz` and `lb` or that read the kibibyte as 1000 would pass every
     * other test in this file**, because both the round trip and the base routing are satisfied by a
     * consistently wrong factor — and a user would be told a kibibyte is a kilobyte.
     *
     * **Every one of them is asserted *exactly*, not within [CONVERSION_TOLERANCE], and the word is the
     * assertion.** All forty-eight factors terminate and each relation below is an exact quotient of two
     * terminating decimals, so nothing on any of these paths rounds: `1 st` to `lb` is 6.35029318 ÷
     * 0.45359237, which is 14 and not 14.000000000000001. **A tolerance here would hide exactly the defect
     * this test exists for.**
     */
    @Test
    fun `the Batch 2 relations a wrong factor would break, and each of them exactly`() {
        assertExactly(
            "0.45359237",
            convert("1", "lb", "kg"),
            "1 lb in kg, exactly — 0.45359237 kg is the pound by international agreement of 1959, and " +
                "§6.3 lets a terminating factor be stored exactly",
        )
        assertExactly(
            "14",
            convert("1", "st", "lb"),
            "1 st in lb, exactly — a stone is fourteen pounds by definition, so 14 × 0.45359237 = " +
                "6.35029318 is the factor and the division back is exact",
        )
        assertExactly(
            "2000",
            convert("1", "ton (US)", "lb"),
            "1 ton (US) in lb, exactly — the short ton is two thousand pounds by definition, so " +
                "2000 × 0.45359237 = 907.18474, and a table that answered 1000 or 907.1847 would be off " +
                "by a factor a user cannot see",
        )
        assertExactly(
            "2240",
            convert("1", "ton (Imp)", "lb"),
            "1 ton (Imp) in lb, exactly — the long ton is 2240 pounds, so 2240 × 0.45359237 = 1016.0469088. " +
                "Both tons stay in the table with explicit labels, which is what D10's reasoning applied to " +
                "mpg (UK) means here: the label is present, so the ambiguity is not",
        )
        assertExactly(
            "1",
            convert("7000", "gr", "lb"),
            "7000 gr in lb, exactly — a grain is the pound divided by 7000, and 0.45359237 / 7000 = " +
                "0.00006479891 terminates. A grain is 64.79891 mg, so this is the row that would catch " +
                "the common 65 mg approximation",
        )
        assertExactly(
            "200",
            convert("1", "carat", "mg"),
            "1 carat in mg, exactly — the metric carat is 200 mg by definition, and 200 mg is 0.0002 kg. " +
                "The non-metric carat is 0.2 g and is NOT this row; 'carat (metric)' in the name is what " +
                "says which",
        )
        assertExactly(
            "16",
            convert("1", "lb", "oz"),
            "1 lb in oz, exactly — the avoirdupois ounce is one sixteenth of the pound, so " +
                "0.45359237 / 16 = 0.028349523125",
        )
        assertExactly(
            "1000",
            convert("1", "t", "kg"),
            "1 t in kg, exactly — the SI tonne is a thousand kilograms and is neither ton. That is the " +
                "whole reason this category carries all three, labelled",
        )
        assertExactly(
            "0.00064516",
            convert("1", "in²", "m²"),
            "1 in² in m², exactly — a square inch is 6.4516 cm² because the inch is exactly 0.0254 m and " +
                "0.0254² = 0.00064516. Exact because the inch is exact; a category whose area units derived " +
                "from a rounded inch would not be",
        )
        assertExactly(
            "43560",
            convert("1", "acre", "ft²"),
            "1 acre in ft², exactly — 43 560 = 66 × 660 feet, the surveyor's chain and furlock, which is " +
                "where the figure comes from; 43560 × 0.09290304 = 4046.8564224 and both ends terminate",
        )
        assertExactly(
            "100",
            convert("1", "ha", "a"),
            "1 ha in a, exactly — the hectare is 10 000 m² and the are is 100 m², so the hectare is a " +
                "hundred ares and NOT the are squared, which is a relation a reader will assume and then " +
                "get wrong. The two factors are 100² and 100, so the rows are one square apart in factor, " +
                "and that is a coincidence of the metric prefix rather than a definition of either unit",
        )
        assertExactly(
            "31557600",
            convert("1", "yr", "s"),
            "1 yr in s, exactly — 31 557 600 = 365.25 × 86400, the Julian year, and it is the same figure " +
                "Length's light-year is built from (c × one Julian year), so the two categories agree by " +
                "construction rather than by coincidence. 365 or 365.2425 would both be wrong here and " +
                "both would look plausible",
        )
        assertExactly(
            "30",
            convert("1", "mo", "d"),
            "1 mo in d, exactly — thirty days, and the name says so. A calendar month is not a fixed " +
                "number of seconds and this table does not pretend it is: 2592000 s is 30 d, not 'a month'",
        )
        assertExactly(
            "14",
            convert("1", "fortnight", "d"),
            "1 fortnight in d, exactly — fourteen days, which is the word",
        )
        assertExactly(
            "7",
            convert("1", "wk", "d"),
            "1 wk in d, exactly — seven days, and the row above is twice it",
        )
        assertExactly(
            "10",
            convert("1", "century", "decade"),
            "1 century in decades, exactly — ten, not a hundred: a decade here is ten Julian years and a " +
                "century is a hundred of them. Every row of this category from `yr` up is a whole number " +
                "of Julian years, which is what makes `decade`, `century` and `millennium` exact multiples " +
                "rather than three more approximations of 'a long time'",
        )
        assertExactly(
            "1024",
            convert("1", "KiB", "B"),
            "1 KiB in B, exactly — 1024, and this is the figure the whole Data category exists to be " +
                "distinguished from",
        )
        assertExactly(
            "1000",
            convert("1", "kB", "B"),
            "1 kB in B, exactly — 1000, beside the kibibyte's 1024 in the table and two rows above in this " +
                "file. **A converter that answered 1000 for a kibibyte would be wrong by 2.4% on every value " +
                "a user typed**, which is invisible in a demo and wrong in every disk size",
        )
        assertExactly(
            "1",
            convert("8", "bit", "B"),
            "8 bit in B, exactly — the byte is eight bits, so the bit's factor is 0.125 against a base " +
                "that is the byte and not the bit",
        )
    }

    /**
     * **Every factor Speed, Acceleration, Pressure and Force carry, asserted against the number its own
     * definition gives — twenty-five written-out figures, each with its arithmetic in the failure message.**
     *
     * ## Why this is a second ledger and not an extension of the first
     *
     * **Each batch ships one ledger and one test that reads it, and Batch 2's is untouched by this batch.**
     * That is a deliberate choice over appending twenty-five rows to [LATER_FACTORS]: a ledger that grows
     * without limit is a ledger whose failure message has to name which half of it failed, and a batch's
     * pinned figures are only reviewable side by side when the batch's are together. **The existing
     * `every factor Mass, Area, Time and Data carry…` test therefore still asserts what it asserted** —
     * its coverage check derives its symbols from [LATER_CATEGORY_IDS], which is still those four
     * categories, and it is green for the same reason it was green before this batch.
     *
     * ## Why these twenty-five are all `exact`, and that is a fact rather than a hope
     *
     * **Every derivation below is built from constants that are exact by agreement**, so each factor is
     * *definitional* — **and four of them (`km/h`, `knot`, `psi`, `torr`) are quotients that do not
     * terminate.** Those two sentences are not in tension and §4's `exact` field is the reason: "built only
     * from exact defining constants" is a claim about the definition, and a repeating rational is an exact
     * rational. **`psi` is the load-bearing row** — lbf = 4.4482216152605 N and in² = 0.00064516 m² are both
     * fixed by agreement, so the *definition* is exact, while the *quotient* repeats, so the stored
     * `BigDecimal` is an approximation. **"Built only from exact defining constants" is not "the stored
     * digits are exact"**, and this batch is where a reader meets the difference for the first time in a
     * unit that is not defined through π.
     *
     * **`mach` is `exact = true` and this is the row a later session is most likely to "correct".** 340.29
     * m/s is the ICAO standard atmosphere at sea level and 15 °C — an *agreed* value, exactly like `bar` and
     * `atm`, and not a physical constant it happens to coincide with. **An `exact = false` here would mean
     * "derived through π", and it is not derived through anything.**
     */
    @Test
    fun `every factor Speed, Acceleration, Pressure and Force carry is the number its own definition gives`() {
        for (claim in THIRD_BATCH_FACTORS) {
            // **`unitInAny` rather than `unit`, and this ledger is the reason Batch 3 needed the three
            // helpers.** Its `g` is Acceleration's standard gravity, which is the *second* `g` in §6.1's
            // order — so a first-match symbol lookup resolves it to Mass's gram, and the ledger's own
            // assertion (`expected 9.80665 exactly, but the engine answered 0.001`) is how this file found
            // that. **The catalog is not wrong and the test is not wrong: a symbol is not a key**, which is
            // §5.1's whole argument, and the ledger is scoped by the four categories it covers.
            val found = unitInAny(THIRD_BATCH_CATEGORY_IDS, claim.symbol)
            assertTrue(
                "${claim.symbol} is in the ledger below but is not in the catalog, so the factor the ledger " +
                    "holds for it is checked against nothing. A symbol mistyped here would otherwise pass " +
                    "silently and the ledger would grow a row that asserts nothing.",
                found != null,
            )
            assertExactly(
                claim.factor,
                factorOf(found!!.transform),
                "${claim.symbol}, whose factor is ${claim.derivation}",
            )
            assertTrue(
                "${claim.symbol} carries exact = false. Every derivation in the ledger below is a quotient " +
                    "of constants fixed by agreement — speed from the 1959 foot, the agreed nautical mile " +
                    "and the 1983 speed of light, acceleration from the standard gravity and the CGS " +
                    "galileo, pressure from the agreed atmosphere and the agreed bar, force from the agreed " +
                    "pound-force and the CGS dyne — so every one of them is definitional. **Four of the " +
                    "factors do not terminate and all four are still exact**: `exact` is a statement about " +
                    "the definition, and a repeating rational is an exact rational. An inexact row here " +
                    "would mean one of the derivations above reached for π, which none of them does",
                found.exact,
            )
        }

        assertEquals(
            "and the ledger covers every symbol the four categories carry and no others — a factor added to " +
                "the table without a written figure beside its derivation would escape the only assertion " +
                "that could catch it, and a figure here for a symbol the table dropped would be a claim " +
                "about nothing. **This check is also what proves the four new categories are in " +
                "`UnitCatalog.categories` at all**: the expected side is written out and the actual side is " +
                "derived from the catalog, so a category that was never added to the list compares an empty " +
                "set of twenty-five against twenty-five and fails",
            THIRD_BATCH_FACTORS.map { it.symbol }.toSet(),
            UnitCatalog.categories
                .filter { it.id in THIRD_BATCH_CATEGORY_IDS }
                .flatMap { it.units }
                .map { it.symbol }
                .toSet(),
        )
        assertEquals(
            "and §6.1's 25 for these four categories, so a category that quietly lost a row cannot satisfy " +
                "the ledger above by losing its factor too",
            25,
            THIRD_BATCH_FACTORS.size,
        )
        assertEquals(
            "and the two ledgers together are §6.1's 73 for the eight categories Batch 2 and Batch 3 share, " +
                "**which is what says neither has quietly taken an entry from the other**",
            73,
            LATER_FACTORS.size + THIRD_BATCH_FACTORS.size,
        )
    }

    /**
     * **The relations between the new units that a wrong factor would break — and this batch splits them by
     * whether the *quotient* terminates, which is the distinction the two halves of this test exist for.**
     *
     * **Batch 2's relation test asserts every figure exactly and says why**, and that reason was "all
     * forty-eight factors terminate and each relation below is an exact quotient of two terminating
     * decimals". **Batch 3 cannot make that claim**, so this test asserts some figures with [assertExactly]
     * and some within [CONVERSION_TOLERANCE], and the split is not a matter of taste:
     *
     * - **Where every factor on the path terminates and so does the quotient, the assertion is exact** —
     *   `1 mph` in `m/s`, `1 mach` in `m/s`, `1 bar` in `kPa`, `1 lbf` in `N`, `1 poundal` in `N`. A
     *   tolerance here would hide exactly the defect this test exists for.
     * - **Where the quotient repeats, the assertion is within tolerance and the message says why** —
     *   `1 knot` in `km/h`, `1 psi` in `Pa`, `760 torr` in `Pa`, `1 g` in `ft/s²`. **A tolerance is not a
     *   loosening here: each of these factors' own relative error is below 10⁻¹⁷, six orders of magnitude
     *   under the 10⁻¹² bound, and a *wrong* factor is off by 10¹ or 10⁶ — which is the two failure modes
     *   §5.3 says the bound separates.**
     *
     * ## `psi` is the row that must not be asserted exactly, and the reason is §4's whole field
     *
     * **psi is *defined* as lbf/in², both of which are fixed by international agreement, so the definition
     * is exact and `psi` is `exact = true`.** But `4.4482216152605 / 0.00064516` is a non-terminating
     * rational, so the stored `BigDecimal` is necessarily an approximation, and **the engine's fifteen-digit
     * context then rounds it once more on the way out**: `1 psi` comes back as `6894.75729316836…`, which is
     * the sixteen-digit stored factor to within 10⁻¹⁶ — **and is not the sixteen-digit figure itself.**
     * **An `assertExactly` here would be asserting something false**, and it would fail on a table that is
     * right, which is the worst way for a test to be wrong.
     */
    @Test
    fun `every factor Energy, Power, Frequency, Fuel economy and Typography carry is the number its own definition gives`() {
        for (claim in FOURTH_BATCH_FACTORS) {
            // **`unitInAny` for the third time, and this batch's ledger is why the third helper exists.**
            // Its rows are addressable by symbol *within* these five categories — `mm` is Typography's base
            // here and Length's millimetre elsewhere, so a global symbol lookup would resolve `mm` to the
            // wrong one — and the ledger is scoped by the categories it covers rather than by the symbol.
            // **The catalog is not wrong and the ledger is not wrong: a symbol is not a key**, which is
            // §5.1's whole argument.
            val found = unitInAny(FOURTH_BATCH_CATEGORY_IDS, claim.symbol)
            assertTrue(
                "${claim.symbol} is in the ledger below but is not in the catalog, so the factor the ledger " +
                    "holds for it is checked against nothing. A symbol mistyped here would otherwise pass " +
                    "silently and the ledger would grow a row that asserts nothing.",
                found != null,
            )
            assertExactly(
                claim.factor,
                factorOf(found!!.transform),
                "${claim.symbol}, whose factor is ${claim.derivation}",
            )
            assertTrue(
                "${claim.symbol} carries exact = false. **Every derivation in the ledger below is built " +
                    "from constants fixed by agreement** — energy from the thermochemical calorie, the SI " +
                    "electronvolt and the IT British thermal unit; power from the 1959 foot, the agreed " +
                    "pound-force and the conventional standard gravity; frequency from the second; fuel " +
                    "economy from the 1959 mile and the 231 in³ US gallon; typography from the 1959 inch — " +
                    "so every one of them is definitional. **Six of these twenty-eight factors do not " +
                    "terminate and all six are still exact**: `exact` is a statement about the definition, " +
                    "and a repeating rational is an exact rational. An inexact row here would mean one of " +
                    "the derivations above reached for π, which none of them does",
                found.exact,
            )
        }

        assertEquals(
            "and the ledger covers every symbol the five categories carry and no others — a factor added to " +
                "the table without a written figure beside its derivation would escape the only assertion " +
                "that could catch it, and a figure here for a symbol the table dropped would be a claim " +
                "about nothing. **This check is also what proves the five new categories are in " +
                "`UnitCatalog.categories` at all**: the expected side is written out and the actual side is " +
                "derived from the catalog, so a category that was never added to the list compares an empty " +
                "set of twenty-eight against twenty-eight and fails",
            FOURTH_BATCH_FACTORS.map { it.symbol }.toSet(),
            UnitCatalog.categories
                .filter { it.id in FOURTH_BATCH_CATEGORY_IDS }
                .flatMap { it.units }
                .map { it.symbol }
                .toSet(),
        )
        assertEquals(
            "and §6.1's 28 for these five categories, so a category that quietly lost a row cannot satisfy " +
                "the ledger above by losing its factor too",
            28,
            FOURTH_BATCH_FACTORS.size,
        )
        assertEquals(
            "and the three ledgers together are §6.1's 101 for the nine categories Batches 2, 3 and 4 " +
                "share, **which is what says none of them has quietly taken an entry from another**",
            101,
            LATER_FACTORS.size + THIRD_BATCH_FACTORS.size + FOURTH_BATCH_FACTORS.size,
        )
        assertEquals(
            "and one of those twenty-eight rows is a `Reciprocal` rather than a `Scale`, so `factorOf` above " +
                "has now read all three shapes of the sealed hierarchy — **and the reciprocal's factor is " +
                "100 rather than 0.01, which is the next three tests' whole subject**",
            1,
            UnitCatalog.categories
                .filter { it.id in FOURTH_BATCH_CATEGORY_IDS }
                .flatMap { it.units }
                .count { it.transform is UnitTransform.Reciprocal },
        )
    }

    @Test
    fun `the Batch 4 relations a wrong factor would break, exact where the quotient terminates and within tolerance where it does not`() {
        // ---------------------------------------------------------------------------------------------
        // Energy. Nine units, and every factor here terminates — so every quotient this asserts terminates
        // too, and all nine assertions are equalities.
        // ---------------------------------------------------------------------------------------------
        assertExactly(
            "1000",
            convert("1", "kJ", "J"),
            "1 kJ in J, exactly — a decimal prefix and nothing else. The energy category needs no CGS table " +
                "of its own precisely because every row in it is a prefix or a product of terminating factors",
        )
        assertExactly(
            "4184",
            convert("1", "kcal", "J"),
            "1 kcal in J, exactly — 4.184 × 1000. **The thermochemical calorie is a joule multiplied by an " +
                "agreed number, so the kilocalorie is 4184 and terminates.** The food-label calorie and the " +
                "15 °C calorie's 4.1855 are the two figures this row's name exists to keep away",
        )
        assertExactly(
            "1000",
            convert("1", "kcal", "cal"),
            "1 kcal in cal, exactly — **a thousand of the same agreed calorie, so the two rows are related by " +
                "a factor rather than by an independent figure.** A table that read `cal` as the 15 °C " +
                "calorie's 4.1855 would answer 1000 here and satisfy this assertion, which is why the " +
                "**name** carries `(thermochemical)` and why the ledger above holds both factors",
        )
        assertExactly(
            "3600",
            convert("1", "Wh", "J"),
            "1 Wh in J, exactly — a watt is a joule a second and an hour is 3600 of them, so the product is " +
                "an integer and no digit is lost",
        )
        assertExactly(
            "3600000",
            convert("1", "kWh", "J"),
            "1 kWh in J, exactly — **so the household bill unit is an exact figure rather than a rounded " +
                "one**, which is the fact a user comparing two bills actually needs",
        )
        assertExactly(
            "1055.05585262",
            convert("1", "BTU", "J"),
            "1 BTU in J, exactly — **the IT value, 1055.05585262 J, which terminates because an agreed table " +
                "of digits is a fixed number rather than a quotient.** The ISO/31-4 value is 1055.06 J and " +
                "the old British one is 1054.35 J, and the row's `(IT)` is what says which of the three a " +
                "user is being given",
        )
        assertExactly(
            "0.0000000000000000001602176634",
            convert("1", "eV", "J"),
            "1 eV in J, exactly — **1.602176634 × 10^-19 J, and exactly because the 2019 redefinition made " +
                "it so rather than because anyone measured it to ten digits.** The electronvolt and the " +
                "joule were each defined through the other, so this is a convention with a value rather " +
                "than a measurement",
        )
        assertExactly(
            "0.0000001",
            convert("1", "erg", "J"),
            "1 erg in J, exactly — 10^-7 J, a decimal point shift. **The erg is a dyne centimetre**, so " +
                "Energy's CGS row is Force's `dyn` times Length's `cm` with nothing else to know",
        )

        // ---------------------------------------------------------------------------------------------
        // Power. Five units, and the two `hp` rows are the batch's cleanest statement of "a quotient may or
        // may not terminate, and only doing the arithmetic says which".
        // ---------------------------------------------------------------------------------------------
        assertTrue(
            "**1 hp (mech) is 745.69987158227022 W — and within tolerance rather than *exact*, which is the " +
                "surprise this row carries.** 550 × 0.3048 × 4.4482216152605 = 745.69987158227022 " +
                "terminates exactly and is stored with all seventeen digits, **but every conversion runs at " +
                "[ENGINE_CONTEXT]'s fifteen significant digits**, so the engine answers 745.699871582270 — " +
                "the true figure rounded once. **An `assertExactly` here would assert something false about " +
                "a correct table**, the same trap `psi` sets, **and the difference is that here nothing " +
                "about the *factor* is an approximation**: the factor is exact and the *answer* is rounded. " +
                "**A factor is only ever as wide as the context that uses it**, which is §5.3's rounding " +
                "floor arriving at a row whose stored digits are all true",
            convert("1", "hp (mech)", "W").approximately(BigDecimal("745.69987158227022")),
        )
        assertExactly(
            "745.69987158227022",
            factorOf(unitIn("power", "hp (mech)").transform),
            "**and the factor itself is the seventeen-digit figure, exactly** — a QUOTIENT in form and a " +
                "PRODUCT in fact (550 × the 1959 foot × the agreed pound-force), so it terminates however " +
                "wide the result is. **This is the row that made the fourteen-digit bound about short " +
                "factors rather than about all of them**, and the row above is what says the stored " +
                "seventeen digits do not survive a conversion as seventeen digits",
        )
        assertExactly(
            "735.49875",
            convert("1", "hp (metric)", "W"),
            "1 hp (metric) in W, exactly — **75 kgf × 9.80665 = 735.49875, and it is exact *because the " +
                "standard gravity is a convention*.** The two horses differ by 1.4% and the symbols say " +
                "which; a table that read either as the other would be wrong on every engine figure a user " +
                "typed",
        )
        assertTrue(
            "1 hp (mech) is 0.745699871582270 kW — 745.69987158227022/1000. **Within tolerance rather " +
                "than exact** because dividing a seventeen-digit factor by 1000 goes through " +
                "ENGINE_CONTEXT's fifteen and comes back rounded, so an `assertExactly` here would pin a " +
                "rounding mode rather than a factor. A table with either row wrong fails by 1.4% or 1000×",
            convert("1", "hp (mech)", "kW").approximately(BigDecimal("0.745699871582270")),
        )
        assertTrue(
            "1 BTU/h is 0.293071070172222 W — **and within tolerance, not exact, because this factor does " +
                "not terminate: it is Energy's `BTU` ÷ 3600 and 1055.05585262/3600 repeats.** The two rows " +
                "above in the same category are quotients that DO terminate and are asserted exactly, which " +
                "is the whole of this category's lesson: **the shape of a derivation does not say whether " +
                "its quotient terminates — only the arithmetic does**",
            convert("1", "BTU/h", "W").approximately(BigDecimal("0.293071070172222")),
        )
        assertExactly(
            "1000",
            convert("1", "kW", "W"),
            "1 kW in W, exactly — a decimal prefix and nothing else",
        )

        // ---------------------------------------------------------------------------------------------
        // Frequency. Four prefixes and one row that is not a frequency a user can convert by eye.
        // ---------------------------------------------------------------------------------------------
        assertExactly(
            "1000000000",
            convert("1", "GHz", "Hz"),
            "1 GHz in Hz, exactly — 10^9 Hz, a decimal prefix and nothing else. **Frequency is the most " +
                "prefix-shaped category in Phase 2**, which is why it is five units and four of them are rows",
        )
        assertTrue(
            "**60 rpm is one hertz exactly, and that is the entire value of the row.** 1/60 does not " +
                "terminate, so the stored factor is a seventeen-digit approximation of it, and 60 × that " +
                "lands on 1 only because ENGINE_CONTEXT rounds 0.99999999999999996 to 1.00000000000000 at " +
                "fifteen significant digits. **An `assertExactly` here would pin a rounding rather than a " +
                "definition**, which is the argument `3600 knot = 1852 m/s` already makes",
            convert("60", "rpm", "Hz").approximately(BigDecimal.ONE),
        )
        assertTrue(
            "and 1 Hz is 60 rpm, read from the other side: 1/0.016666666666666666 = 59.99999999999999964, " +
                "which the fifteen-digit context rounds to 60. **Both directions are asserted because a " +
                "factor read upside down is 60× wrong here and would still round-trip**",
            convert("1", "Hz", "rpm").approximately(BigDecimal("60")),
        )

        // ---------------------------------------------------------------------------------------------
        // Typography. Five units, and the relation a reader could get wrong from the factor alone.
        // ---------------------------------------------------------------------------------------------
        assertExactly(
            "12",
            convert("1", "cicero", "didot"),
            "1 cicero in didots, exactly — **12 × 0.376 = 4.512, so the cicero is twelve didots and the " +
                "quotient terminates.** The typography analogue of a hectare being a hundred ares rather " +
                "than the are squared: the two factors are one *multiple* apart rather than one *square* " +
                "apart, and 4.512 is 0.376 × 12 rather than 0.376² = 0.141376",
        )
        assertTrue(
            "**12 points is one pica, and this is the relation the factors alone would mislead about.** " +
                "Both factors are non-terminating (1/72 and 1/6 of the inch) and 12 × 0.35277777777777778 " +
                "comes back as 4.23333333333333 against a stored 4.2333333333333, so the answer is within " +
                "1e-15 rather than equal. **It is exact in the algebra — 12 × 127/360 = 127/30 — and inexact " +
                "in the storage, which is §4's `exact` field arriving as a choice about an assertion.** A " +
                "table with either row wrong fails by 400%",
            convert("12", "point (1/72 in)", "pica (1/6 in)").approximately(BigDecimal.ONE),
        )
        assertExactly(
            "0.376",
            convert("1", "didot", "mm"),
            "1 didot in mm, exactly — 0.376 mm, **the modern metric definition.** The historical didot is " +
                "0.37615 mm, a fourth significant figure out, and the row is not it",
        )
        assertTrue(
            "**and the two 'point's are not the same point, which is the whole reason the name carries " +
                "1/72 in.** The TeX point is 1/72.27 in = 0.3514598 mm, so a table reading one as the other " +
                "would be wrong by 0.37% on every font size a user typed — **and no per-row assertion could " +
                "catch it**, because a swapped pair satisfies each of its own figures",
            !convert("1", "point (1/72 in)", "mm").approximately(BigDecimal("0.3514598")),
        )
    }

    @Test
    fun `ten litres per 100 km is ten kilometres per litre, and not a tenth of one`() {
        val litresPerHundredKm = unitIn("fueleconomy", "L/100km")
        val kilometresPerLitre = unitIn("fueleconomy", "km/L")

        assertTrue(
            "**the row is a `Reciprocal` and not a `Scale(0.01)`, and this is the assertion that says which " +
                "shape §4.1's `f / x` actually produced.** A litre per 100 km is a hundredth of a " +
                "kilometre per litre *per 100 km*, which is not how a factor works: the quantity is inverted " +
                "rather than rescaled, so `Scale(0.01)` would answer 0.1 for a tenth of the true figure",
            litresPerHundredKm.transform is UnitTransform.Reciprocal,
        )
        assertExactly(
            "10",
            convert("10", "L/100km", "km/L"),
            "**10 L/100km is 10 km/L — the identity the base was chosen for.** 100 km on 10 L is ten " +
                "kilometres per litre, and `toBase(10, Reciprocal(100)) = 100 / 10 = 10`. **From an L/100km " +
                "base all four of this category's rows would have been reciprocals; from a km/L base exactly " +
                "one is.** That is the whole of the base choice and this is where it is checked",
        )
        assertExactly(
            "10",
            convert("10", "km/L", "L/100km"),
            "**and the same figure the other way, which is the reciprocal's own symmetry**: " +
                "`fromBase(10, Reciprocal(100)) = 100 / 10 = 10`. **A reciprocal is its own inverse in both " +
                "directions** — the two formulas are the same operation — and a reciprocal row that was " +
                "actually `Scale(0.01)` would answer 0.1 here instead of 10",
        )
        assertTrue(
            "**and it is `f / x` and not `x / f`, on a value where those two disagree by two orders of " +
                "magnitude.** 100/10 = 10 and 10/100 = 0.1, so the inverted reading produces a number rather " +
                "than an error — **a plausible, wrong one**, which is the whole failure mode this assertion " +
                "exists to close. A reader who 'simplifies' a reciprocal to `x / f` inverts the entire " +
                "category while every factor, every round trip and every display digit stays consistent",
            !convert("10", "L/100km", "km/L").approximately(BigDecimal("0.1")),
        )
        assertTrue(
            "**and the base unit really is a `Scale(1)`, not a reciprocal, even though its neighbour is " +
                "one** — which is the asymmetry that makes `km/L` the right base rather than a symmetric " +
                "choice. `every category's base unit is an exact identity` in `UnitConversionTest` holds the " +
                "Shape(1) half for all seventeen; this says why Fuel economy's is the interesting one",
            kilometresPerLitre.transform is UnitTransform.Scale,
        )
    }

    @Test
    fun `a zero in the reciprocal row is a DivisionByZero by name, and never an infinity or a zero`() {
        val litresPerHundredKm = unitIn("fueleconomy", "L/100km")
        val kilometresPerLitre = unitIn("fueleconomy", "km/L")

        assertEquals(
            "**0 L/100km has no answer in km/L, and §11 says the result is `DivisionByZero` with `∞` and a " +
                "silent `0` in the `never` column.** 100 km on no fuel at all is unbounded, so the " +
                "reciprocal at zero is genuinely not a number rather than a very large one. `UnitTransformTest` " +
                "asserts this on the transform; **this asserts it through `convert`, which is the entry point " +
                "a screen actually calls and the one that has to return a failed `Result` rather than " +
                "throw** — C1's requirement",
            ExpressionError.DivisionByZero,
            Engine().convert(BigDecimal.ZERO, litresPerHundredKm, kilometresPerLitre).errorOrNull(),
        )
        assertNull(
            "and the failed Result carries no value, so a caller that ignored the failure gets null rather " +
                "than a zero or an infinity — **which is the WinForms '1 mg displayed as 0' defect arriving " +
                "through an error path**",
            Engine().convert(BigDecimal.ZERO, litresPerHundredKm, kilometresPerLitre).getOrNull(),
        )
        assertTrue(
            "**and it is the error's own English rather than a class name**, because `message` is what the " +
                "converter screen draws beside `errorShake`. A row that drew `0` here would tell a user their " +
                "car consumes no fuel",
            Engine().convert(BigDecimal.ZERO, litresPerHundredKm, kilometresPerLitre)
                .errorOrNull()!!.message.isNotBlank(),
        )
        assertTrue(
            "**and zero is refused in BOTH directions, which is not obvious and is worth asserting.** " +
                "§4.1's two reciprocal formulas are `f / x` going up and `f / b` coming down, so `0 L/100km` " +
                "is `100 / 0` and `0 km/L` is `100 / 0` — **and `convert` always routes through the base, " +
                "so the second one fails on the way out of the `L/100km` row rather than on the way in.** " +
                "A test that only asked the first direction would leave a `fromBase` that quietly divided " +
                "by zero unchecked",
            Engine().convert(BigDecimal.ZERO, kilometresPerLitre, litresPerHundredKm).errorOrNull() ==
                ExpressionError.DivisionByZero,
        )
        assertTrue(
            "**while a non-zero value converts in both directions, so the refusal above is about zero and " +
                "not about the category** — and it is the same identity the test above pins from the other " +
                "side. 10 km/L is 10 L/100km and 0 km/L is not 0 L/100km because neither exists",
            convert("10", "km/L", "L/100km").approximately(BigDecimal("10")),
        )
    }

    @Test
    fun `mpg (US) is not mpg (Imp), and both are the mile over a gallon this table already holds`() {
        val usGallon = factorOf(unitIn("volume", "gal (US)").transform)
        val imperialGallon = BigDecimal("4.54609")
        val mileInKm = factorOf(unitIn("length", "mi").transform).divide(BigDecimal("1000"), ENGINE_CONTEXT)

        assertTrue(
            "**one mile per US gallon is 0.425143707430272 km/L — 1.609344 ÷ 3.785411784 — and the gallon " +
                "Volume already holds is the same 3.785411784, so the two categories agree by construction " +
                "rather than by two people having checked.** Within tolerance because the quotient " +
                "`48000/112903` repeats and the stored factor is a seventeen-digit approximation of it",
            convert("1", "mpg (US)", "km/L").approximately(mileInKm.divide(usGallon, ENGINE_CONTEXT)),
        )
        assertTrue(
            "**and 0.354006189934647 km/L for the Imperial gallon, which is exactly 4.54609 L by " +
                "international agreement.** The two are 20.1% apart — 1 mpg (Imp) is 1.20099 mpg (US), which " +
                "is the number every reference quotes — **and neither is a rounding of the other**, so the " +
                "labels in both the symbol and the name are the whole of the disambiguation",
            convert("1", "mpg (Imp)", "km/L").approximately(mileInKm.divide(imperialGallon, ENGINE_CONTEXT)),
        )
        assertTrue(
            "**asserted as a difference rather than as two figures, because asserting each against its own " +
                "number is green for a table that had swapped the two rows** — the same defect as " +
                "mmHg/torr, and the same reason the assertion is about the gap",
            !convert("1", "mpg (US)", "km/L").approximately(convert("1", "mpg (Imp)", "km/L")),
        )
        assertTrue(
            "**and the direction is known rather than merely non-zero: one mile per Imperial gallon is the " +
                "better figure**, because the Imperial gallon is the larger one. An assertion of |difference| " +
                "would pass on a table that had the two the wrong way round",
            convert("1", "mpg (US)", "km/L") > convert("1", "mpg (Imp)", "km/L"),
        )
        assertTrue(
            "**a round trip through the base for both mpg rows, which is what says the stored seventeen " +
                "digits are an approximation of the true quotient rather than a different quantity.** Within " +
                "tolerance rather than exact for the same reason `psi` is: both factors on the path are " +
                "non-terminating, and an `assertExactly` would be asserting something false",
            convert(convert("33.3333", "mpg (US)", "km/L").toPlainString(), "km/L", "mpg (US)")
                .approximately(BigDecimal("33.3333")),
        )
        assertTrue(
            "**and 10 km/L is 23.5214583333333 mpg (US) and 28.2480936331822 mpg (Imp)** — the pair a user " +
                "actually reads, and the figure that says the reciprocal row above is the same quantity. " +
                "Within tolerance because both mpg factors repeat",
            convert("10", "km/L", "mpg (US)").approximately(BigDecimal("23.5214583333333")) &&
                convert("10", "km/L", "mpg (Imp)").approximately(BigDecimal("28.2480936331822")),
        )
        assertTrue(
            "**which is also the cross-check on the factors themselves.** A table that had printed " +
                "`3.785411784` for `mpg (US)` — the *gallon in litres*, which is the number the derivation " +
                "reaches first — would answer 10 km/L as 2.64 mpg (US), wrong by a factor of 8.9, **and " +
                "would satisfy every round trip in the module.** This is rule 4's half-truth arriving as a " +
                "number, and it is why the ledger above holds the factor rather than only this relation",
            !convert("10", "km/L", "mpg (US)").approximately(BigDecimal("2.6417217365")),
        )
    }

    @Test
    fun `mm is Length's millimetre and Typography's base, and the category id is what tells them apart`() {
        val lengthsMillimetre = unitIn("length", "mm")
        val typingsMillimetre = unitIn("typography", "mm")

        assertTrue(
            "**the same symbol is two units in two categories — `mm` is Length's thousandth of a metre and " +
                "Typography's base — and they are different values.** 448 thousandths of a metre is about " +
                "the size of a comma and one millimetre of type is about half of it; a converter that " +
                "answered `1 mm` in one of them with the other would be off by a thousand",
            lengthsMillimetre.transform != typingsMillimetre.transform &&
                factorOf(lengthsMillimetre.transform) != factorOf(typingsMillimetre.transform),
        )
        assertExactly(
            "1",
            convert("1000", "mm", "m"),
            "1000 mm in m, exactly — **Length's millimetre is 0.001 m and it terminates**, so the identity " +
                "a user would do in their head is an equality rather than a tolerance. **It is `1000 mm` " +
                "rather than `1 mm` because one millimetre is 0.001 m, and the base of this category is " +
                "millimetres — so the same two rows of the table can be read either way round and the " +
                "direction is what changes**",
        )
        assertTrue(
            "**and the id is load-bearing for it, exactly as it is for `g`.** `soleUnit` refuses a symbol two " +
                "categories carry, and the engine's own lookup is keyed on the `Unit` value rather than the " +
                "string — so both rows coexist with no namespace and no rename, which is open item I2's " +
                "\"match on `id` and `name`, never `symbol`\" arriving as a fact about the table. **The " +
                "symbol is not a key and the second collision is the proof that this is design rather than " +
                "an oversight that happens not to bite yet**",
            runCatching { soleUnit("mm") }.exceptionOrNull() is AssertionError,
        )
        assertTrue(
            "**and both categories carry the base they name, which is what lets each be addressed by id " +
                "without ambiguity**: Length's base is `m` and Typography's is `mm`, so a value-keyed lookup " +
                "answers for either",
            UnitCatalog.categoryOf(lengthsMillimetre) != UnitCatalog.categoryOf(typingsMillimetre) &&
                unitIn("length", "m").transform is UnitTransform.Scale &&
                unitIn("typography", "mm").transform is UnitTransform.Scale,
        )
    }

    @Test
    fun `the Batch 3 relations a wrong factor would break, exact where the quotient terminates and within tolerance where it does not`() {
        // ---------------------------------------------------------------------------------------------
        // Speed. Base `m/s`. Three of the six non-base factors terminate and three do not.
        // ---------------------------------------------------------------------------------------------
        assertExactly(
            "0.44704",
            convert("1", "mph", "m/s"),
            "1 mph in m/s, exactly — **and this is the assertion the derivation's shape would mislead.** " +
                "1 mph is 1609.344/3600, and seeing /3600 a reader assumes a repeating fraction. The " +
                "division terminates at exactly 0.44704 **because 1609.344 is itself terminating**: a " +
                "quotient of two terminating decimals terminates. It is `/3600` that does not decide this, " +
                "the numerator is — which is why `mph` is not on the non-terminating list and `knot` is",
        )
        assertExactly(
            "1609.344",
            convert("3600", "mph", "m/s"),
            "3600 mph in m/s, exactly — **the pinned relation is '1 mph is 1609.344 m in 1 h'**, and this is " +
                "that fact inside the one category that can say it: an hour's worth of miles per hour, " +
                "expressed as metres per second. 3600 × 0.44704 = 1609.344 and the product of two " +
                "terminating decimals terminates, so this one *can* be an equality",
        )
        assertTrue(
            "1 mph is 1.609344 km/h, and this one needs both rows rather than one: 0.44704 / " +
                "(1000/3600) = 1.609344. **The relation is within CONVERSION_TOLERANCE rather than exact** " +
                "because the kilometre per hour stored factor is a non-terminating approximation of 1000/3600, " +
                "and a test that asserted equality here would be pinning the rounding of a repeating " +
                "rational rather than the quantity. A table with either row wrong fails by 2.4%",
            convert("1", "mph", "km/h").approximately(BigDecimal("1.609344")),
        )
        assertTrue(
            "1 knot is 1.852 km/h — 1852 m in an hour, the nautical mile an hour. Within tolerance because " +
                "**both** of the factors on this path are non-terminating (1852/3600 and 1000/3600), so " +
                "there is nothing exact to compare against; the figures' own relative errors are below 1e-17 " +
                "and a wrong factor here would be off by a factor, not by a part in 10^17",
            convert("1", "knot", "km/h").approximately(BigDecimal("1.852")),
        )
        assertTrue(
            "and 3600 knots is 1852 m/s — the same fact as an hour's worth, which is the relation a wrong " +
                "factor breaks: 3600 × 1852/3600 = 1852. **Within CONVERSION_TOLERANCE and not exact, and " +
                "the word is the assertion**: 1852/3600 repeats, so 3600 times it lands on 1852 only because " +
                "the engine's fifteen-digit context rounds 1851.9999999999999840 to 1852.000000000000. " +
                "**An `assertExactly` here would pin a rounding mode rather than a factor**",
            convert("3600", "knot", "m/s").approximately(BigDecimal("1852")),
        )
        assertTrue(
            "the speed of light is 1079252848.8 km/h — c × 3600/1000, and c = 299792458 m/s exactly since " +
                "the 1983 redefinition of the metre. Within tolerance because the kilometre per hour factor " +
                "is the repeating one; **the light-year is c × one Julian year, so this row and Length's " +
                "`ly` rest on the same constant**",
            convert("1", "c", "km/h").approximately(BigDecimal("1079252848.8")),
        )
        assertExactly(
            "340.29",
            convert("1", "mach", "m/s"),
            "1 mach in m/s, exactly — **340.29 is an agreed constant, not a computed one.** See the mach " +
                "test below for why that makes it `exact = true` while the unit it names is a property of " +
                "the medium rather than of physics alone",
        )
        assertTrue(
            "1 mach is 1225.044 km/h — 340.29 × 3.6. Within tolerance because the kilometre per hour factor " +
                "is the repeating one on this path; the product would be exact against a terminating 3.6",
            convert("1", "mach", "km/h").approximately(BigDecimal("1225.044")),
        )
        assertTrue(
            "1 ft/s is 1.09728 km/h — 0.3048 × 3.6, and both of *those* numbers are terminating. The " +
                "conversion is still within tolerance because the kilometre per hour factor on the path is " +
                "not, which is a good illustration of where the inexactness in a category sits: **not every " +
                "row in it is inexact, and not every conversion touching an inexact row is inexact in its " +
                "answer**",
            convert("1", "ft/s", "km/h").approximately(BigDecimal("1.09728")),
        )

        // ---------------------------------------------------------------------------------------------
        // Acceleration. **Every factor here terminates, so the only inexact quotients are quotients of
        // exact numbers** — and this is the category with the smallest row count and the second `g`.
        // ---------------------------------------------------------------------------------------------
        assertTrue(
            "standard gravity is 32.1740485564 ft/s² — 9.80665 / 0.3048, and **both operands terminate " +
                "while their quotient does not**, which is the one case where a terminating factor still " +
                "cannot be asserted exactly. The bounds here are 0.3048 and 9.80665, both exact, and " +
                "32.17404855643044619… repeats. A table with either factor wrong fails by a factor, not by " +
                "the 16th digit",
            convert("1", "g", "ft/s²").approximately(BigDecimal("32.1740485564")),
        )
        assertExactly(
            "980.665",
            convert("1", "g", "gal"),
            "1 g in gal, exactly — the galileo is 1 cm/s², so the standard gravity is 980.665 of them: " +
                "9.80665 / 0.01 = 980.665, and a decimal point shift terminates. **This is the cross-check " +
                "on `gal`: a galileo read as a 1/10000 factor would answer 98.0665 here**",
        )
        assertExactly(
            "1",
            convert("100", "gal", "m/s²"),
            "100 gal in m/s², exactly — **the same fact as the row above read the other way**, and it is the " +
                "definition stated on its own: a galileo is a centimetre per second squared, so a hundred " +
                "of them are one metre per second squared. 0.01 × 100 = 1 and the whole category's CGS " +
                "row needs no constant table of its own",
        )

        // ---------------------------------------------------------------------------------------------
        // Pressure. **The two rows that teach the category are `psi` (exact definition, inexact storage) and
        // the `mmHg`/`torr` pair (two different units), and both are asserted here rather than in the
        // ledger — the ledger checks a factor against its own definition, this checks it against a
        // neighbouring unit's.**
        // ---------------------------------------------------------------------------------------------
        assertExactly(
            "100",
            convert("1", "bar", "kPa"),
            "1 bar in kPa, exactly — **a bar is 10⁵ Pa by definition and is not 10⁵ of anything " +
                "atmospheric.** 100000 / 1000 = 100, both factors terminating. The nearest wrong answer is " +
                "0.986923 atm, which is a real conversion but not what a bar *is*",
        )
        assertExactly(
            "101.325",
            convert("1", "atm", "kPa"),
            "1 atm in kPa, exactly — **101 325 Pa by agreement**, so 101325 / 1000 = 101.325 and it " +
                "terminates. 1 bar is 100 kPa and 1 atm is 101.325 kPa, and **a converter that read one " +
                "atm as one bar would be wrong by 1.3% on every row of every medical and industrial figure " +
                "a user typed**",
        )
        assertTrue(
            "1 psi is 6894.757293168361 Pa, **within CONVERSION_TOLERANCE and deliberately NOT asserted " +
                "exactly — this is §4's `exact` field in one assertion.** psi is *defined* as lbf/in², and " +
                "lbf = 4.4482216152605 N and in² = 0.00064516 m² are both fixed by international agreement, " +
                "so the definition is exact and `psi` is `exact = true`. But 4.4482216152605 / 0.00064516 " +
                "is a non-terminating rational, so the stored BigDecimal is necessarily an approximation, " +
                "and the engine's fifteen-digit context rounds it once more on the way out — the answer " +
                "comes back as 6894.75729316836…, which is the sixteen-digit figure above to within 1e-16 " +
                "and **is not that figure**. An `assertExactly` here would be asserting something false, " +
                "and it would fail on a table that is right",
            convert("1", "psi", "Pa").approximately(BigDecimal("6894.757293168361")),
        )
        assertTrue(
            "an atmosphere is 14.6959487755 psi — the figure every reference quotes, and the " +
                "cross-category-independent check on psi: 101325 / 6894.757293168361. Within tolerance for " +
                "the same reason as the row above, since psi's own stored factor repeats",
            convert("1", "atm", "psi").approximately(BigDecimal("14.6959487755")),
        )
        assertTrue(
            "760 torr is 101 325 Pa — **and this relation is definitional while its stored form is not.** " +
                "A torr IS exactly 1/760 of a standard atmosphere, so 760 of them are an atmosphere, and the " +
                "definition admits no tolerance at all. What does not terminate is the stored factor " +
                "101325/760 = 133.322368421052631… , so the assertion is within CONVERSION_TOLERANCE. **It " +
                "does happen to land on 101 325 exactly at the engine's fifteen digits**, and that is not " +
                "the claim being made — an `assertExactly` here would be pinning a rounding rather than a " +
                "definition, and it would break for no reason if ENGINE_CONTEXT ever moved",
            convert("760", "torr", "Pa").approximately(BigDecimal("101325")),
        )
        assertExactly(
            "25.4",
            convert("1", "inHg", "mmHg"),
            "1 inHg in mmHg, exactly — **25.4 times the conventional millimetre of mercury**, and both " +
                "factors terminate so the quotient does: 3386.388640341 / 133.322387415 = 25.4. The " +
                "commonly quoted 3386.389 Pa for the inch of mercury is this row rounded to seven figures, " +
                "and 3386.389 is *not* the factor — it is the answer to `1 inHg` in Pa at seven digits",
        )
        assertTrue(
            "an atmosphere is 760 torr — the definition read from the other side, and exact by the same " +
                "argument as the row above: 101325 / 133.32236842105263…",
            convert("1", "atm", "torr").approximately(BigDecimal("760")),
        )

        // ---------------------------------------------------------------------------------------------
        // Force. **Every factor here terminates and so does every quotient asserted, so the whole of this
        // half is exact — which is why Force needed no entry on the non-terminating list at all.**
        // ---------------------------------------------------------------------------------------------
        assertExactly(
            "4.4482216152605",
            convert("1", "lbf", "N"),
            "1 lbf in N, exactly — **4.4482216152605 N is fixed by international agreement**, and it is " +
                "also **the constant Pressure's psi is defined through**, so the two categories agree by " +
                "construction rather than by two people having checked. **A test asserts the agreement " +
                "rather than trusting it** — see the cross-category test below, which divides psi's factor " +
                "by this row's and by Area's `in²` and asks whether the result is psi's own stored factor",
        )
        assertExactly(
            "9.80665",
            convert("1", "kgf", "N"),
            "1 kgf in N, exactly — **the weight of one kilogram under standard gravity**, and it is the " +
                "same 9.80665 Acceleration's `g` carries. So the kilogram-force and the standard gravity " +
                "rest on one number, and a table that gave one of them 9.81 would be silently wrong " +
                "everywhere",
        )
        assertExactly(
            "0.45359237",
            convert("1", "lbf", "kgf"),
            "1 lbf in kgf, exactly — **and this quotient terminates, which is a definition rather than a " +
                "coincidence.** A pound-force is by definition the force that gives one pound mass the " +
                "standard acceleration, so 0.45359237 × 9.80665 = 4.4482216152605 N **exactly**, and the " +
                "quotient back is exactly the pound's own mass in kilograms. **The pound-force is the " +
                "one unit in this batch that is defined as a product of two other rows the table already " +
                "holds**, and this assertion is the test that it still is",
        )
        assertExactly(
            "0.00001",
            convert("1", "dyn", "N"),
            "1 dyn in N, exactly — **10⁻⁵ N**, because a dyne is the CGS unit of force: a gram accelerated " +
                "at one centimetre per second squared, and 10⁻³ kg × 10⁻² m/s² = 10⁻⁵ N. The factor " +
                "terminates because both of its operands are decimal powers",
        )
        assertExactly(
            "980665",
            convert("1", "kgf", "dyn"),
            "1 kgf in dyn, exactly — 9.80665 / 0.00001, the same two rows as the dyne and the kilogram-force " +
                "above read together, and a decimal-point shift times a power of ten. **A table that read " +
                "the dyne as 10⁻⁴ would answer 98 066.5 here and every figure it ever printed would be ten " +
                "times too large**",
        )
        assertExactly(
            "0.138254954376",
            convert("1", "poundal", "N"),
            "1 poundal in N, exactly — **1 lb·ft/s² = 0.45359237 × 0.3048 = 0.138254954376 N**, and both " +
                "operands terminate so the product does. **The poundal is the FTS absolute unit of force** " +
                "and the only row in Phase 2 whose *dimension is compound* rather than a single named " +
                "quantity: a pound of mass moving a foot per second, per second. It is also the only row " +
                "whose factor is built from **two other categories' factors at once** — Mass's pound and " +
                "Length's foot — which is why it terminates when `psi`, built from one force and one area, " +
                "does not",
        )
        assertExactly(
            "1000",
            convert("1", "kN", "N"),
            "1 kN in N, exactly — a decimal prefix and nothing else",
        )
    }

    /**
     * **One millimetre of mercury is not one torr, and this asserts that they differ rather than asserting
     * each of them in isolation.**
     *
     * **This is the single most common pressure-conversion error and the category's reason for existing.**
     * `mmHg` and `torr` are two rows that look interchangeable in a picker and differ at the **seventh
     * significant figure**: 133.322387415 against 133.32236842105263, so one mmHg is 1.00000014246632 torr
     * and one torr is 0.999999857533702 mmHg. The definitions are not equal and were never meant to be:
     *
     * - **`mmHg` is a *conventional* value agreed by WHO and ISO** — 133.322387415 Pa — and it terminates,
     *   because a convention is a fixed number of digits rather than a quotient.
     * - **`torr` is *exactly* 1/760 of a standard atmosphere** — a definition, and a quotient that does not
     *   terminate.
     *
     * **And the two tests that do not exist are the two that would have let this ship.** Asserting
     * `mmHg = 133.322387415` on its own and `torr = 133.32236842105263` on its own would both be green for
     * a table that had **swapped them** — the ledger holds each figure and the ledger cannot tell you which
     * row it belongs to when both rows are in one list. **So this test asserts the difference itself**, in
     * three directions: the two are not approximately equal, the sign of the difference is known (a
     * millimetre of mercury is the *larger* pressure), and the disagreement is already visible in the one
     * conversion everybody performs.
     */
    @Test
    fun `one millimetre of mercury is not one torr, and they differ in the seventh figure`() {
        val oneMmHgInTorr = convert("1", "mmHg", "torr")
        val oneTorrInMmHg = convert("1", "torr", "mmHg")

        assertTrue(
            "1 mmHg is 1.00000014246632 torr and **that is not 1**, so the two rows are asserted to differ " +
                "rather than each being asserted against its own figure — which is the only pair of " +
                "assertions that would catch a table that had swapped them. The relative gap is 1.4e-7: " +
                "six orders of magnitude above CONVERSION_TOLERANCE and five above the factors' own " +
                "storage error, so this is not rounding noise and the bound separates it cleanly",
            !oneMmHgInTorr.approximately(BigDecimal.ONE),
        )
        assertTrue(
            "1 torr is 0.999999857533702 mmHg, which is not 1 either — asserted in both directions because " +
                "a `!approximately(ONE)` in one direction only would still pass for a table that had the " +
                "two factors' signs flipped or the difference rounded the other way",
            !oneTorrInMmHg.approximately(BigDecimal.ONE),
        )
        assertTrue(
            "and the sign is known, not merely non-zero: **a millimetre of mercury is the larger pressure**, " +
                "so 1 mmHg is more than 1 torr and 1 torr is less than 1 mmHg. The conventional mmHg " +
                "(133.322387415) exceeds the exact 1/760 atm (133.32236842105263…) by 1.9e-5 Pa, which is " +
                "why the difference has a direction and not just a size — **an assertion of |difference| " +
                "would pass on a table that had the two the wrong way round**",
            oneMmHgInTorr > BigDecimal.ONE && oneTorrInMmHg < BigDecimal.ONE,
        )
        assertTrue(
            "and it is visible in the conversion everybody actually performs: **an atmosphere is 760 torr " +
                "and 759.999891725611 mmHg**. The second figure is what makes the pair a defect rather than " +
                "a curiosity — 760 is the number on every clinical reference, and the mmHg scale reads " +
                "0.000108 lower at the seventh figure. **A converter that answered 760 for both would be " +
                "passing every isolated per-row assertion in this file**",
            convert("1", "atm", "mmHg").approximately(BigDecimal("759.999891725611")),
        )
        assertTrue(
            "and it is visible from below as well: an atmosphere is 760.000000000000 torr. **The two " +
                "readings of one atmosphere differ, and that is the whole claim**",
            convert("1", "atm", "torr").approximately(BigDecimal("760")),
        )
    }

    /**
     * **`mach` is the speed of sound at sea level and 15 °C, and it is `exact = true` — both facts load
     * bearing, and the second is the one a later session would "correct".**
     *
     * **Mach is not a length and not a ratio: it is the speed of sound, and the speed of sound depends on
     * the medium, on its temperature and on its altitude.** A table cannot carry "a speed" and call the row
     * `mach`; it can only carry the speed of sound *in a stated condition*, so the condition is in the
     * name: 340.29 m/s is the **ICAO standard atmosphere at sea level and 15 °C**, and the other
     * conventions in common use give **343** at 20 °C and **331** at 0 °C. **This is the roadmap's rule that
     * an ambiguous unit names its convention** — the same rule that puts `month (30 d)` and
     * `year (Julian, 365.25 d)` in Time and `ton (US)` in Mass — and `mach` is the first row in Phase 2
     * whose *quantity itself* is undefined without a condition rather than merely ambiguous.
     *
     * **`exact = true` because 340.29 is an *agreed* constant**, exactly like `atm` and `bar` in Pressure
     * and the 1959 foot in Length, **and not because it is a physical constant that happens to equal it.**
     * The physical constant is √(γRT) for the medium; 340.29 is what the International Civil Aviation
     * Organization's standard atmosphere declares that to be at 15 °C. **The distinction is not pedantry:
     * it decides whether the row gets twelve display digits or ten** (§6.4), and a session that "fixed"
     * this row to `exact = false` would silently drop a digit from every mach figure the app prints.
     */
    @Test
    fun `mach is the speed of sound at fifteen degrees and sea level, and 343 and 331 are not it`() {
        val mach = requireNotNull(soleUnit("mach")) { "mach is not in the catalog" }

        assertExactly(
            "340.29",
            factorOf(mach.transform),
            "**the row's own factor is 340.29, which is an agreed constant rather than a computed one** — " +
                "the ICAO standard atmosphere at sea level and 15 °C, and the same kind of number as `bar` " +
                "and `atm` in Pressure. `exact = true` below is what follows from that",
        )
        assertTrue(
            "and the name carries the convention, which is the roadmap's rule for an ambiguous unit: " +
                "**the speed of sound depends on the medium, the temperature and the altitude**, so there " +
                "is no convention-free 'mach'. The same rule put `month (30 d)` and `year (Julian, 365.25 d)` " +
                "in Time and `ton (US)` in Mass; this is the first row where the quantity itself, rather " +
                "than only its scale, needs the condition",
            mach.name.contains("ICAO") && mach.name.contains("15"),
        )
        assertTrue(
            "1 mach in m/s is 340.29 exactly — a terminating factor against a base of 1, so this is an " +
                "equality rather than a tolerance",
            convert("1", "mach", "m/s").compareTo(BigDecimal("340.29")) == 0,
        )
        assertTrue(
            "**and it is NOT 343, which is the 20 °C figure, nor 331, which is the 0 °C figure.** Those " +
                "two are the numbers a general-purpose converter reaches for and they are both wrong for " +
                "the convention this row names. A row carrying 343 would answer a user asking for the ICAO " +
                "standard atmosphere a figure 0.8% high, with nothing on screen to say which convention was " +
                "meant — **the defect D8 was written about, reached through a physics unit instead of a " +
                "gallon**",
            !convert("1", "mach", "m/s").approximately(BigDecimal("343")) &&
                !convert("1", "mach", "m/s").approximately(BigDecimal("331")),
        )
        assertTrue(
            "**and the row is `exact = true`, which is the fact a later session is most likely to " +
                "'correct'.** It is not defined through π or through any other irrational: it is a fixed " +
                "number of digits that an organisation agreed on. §6.4 then gives it twelve display digits " +
                "rather than ten, so a change here would quietly cost a digit on every mach figure the app " +
                "prints while leaving every conversion test green",
            mach.exact && mach.displaySignificant == Unit.EXACT_DISPLAY_SIGNIFICANT,
        )
    }

    /**
     * **The constants Batch 3 shares with the categories already shipped agree by construction, and this
     * asks the table rather than assuming it.**
     *
     * **A unit table is 114 independent numbers and nothing in the type stops two of them drifting apart.**
     * `psi` is defined as lbf/in², where lbf is Force's `lbf` and in² is Area's `in²` — so psi's factor is
     * **derived from two rows in two other categories**, and a table where any one of the three was
     * mistyped would still round-trip, still compose and still pass every per-row ledger, because **a wrong
     * factor is self-consistent.** The generic walks in `UnitConversionTest` cannot find it either: they
     * never cross a category, because §4.1 says a conversion is only defined within one.
     *
     * **So these two are composed here, in the test, from the table's own rows:**
     *
     * - **psi = Force's `lbf` ÷ Area's `in²`**, to within the tolerance a non-terminating quotient earns.
     *   **This is the row that proves Pressure and Force agree about the pound-force** rather than merely
     *   each holding a number that looks right.
     * - **Speed's `c` = Length's `ly` ÷ Time's `yr`**, **exactly**. `ly` is defined as c × one Julian year
     *   and `yr` is exactly 31 557 600 s, so the quotient is exactly 299792458 — **the same constant, three
     *   categories apart, dividing out to the digit.** Batch 2 recorded that `yr` and `ly` share a constant;
     *   this adds the third row built from it.
     *
     * **The two are stated with different strengths on purpose.** The light-year identity is an **equality**
     * because all three of its factors terminate and so does the quotient. The psi identity is **within
     * [CONVERSION_TOLERANCE]** because `lbf/in²` does not terminate, and asserting it exactly would assert
     * something false — **which is §4's `exact` field arriving as a choice about an assertion rather than
     * about a flag.**
     */
    @Test
    fun `the constants Batch 3 shares with the shipped categories agree by construction`() {
        val lbf = factorOf(unitIn("force", "lbf").transform)
        val squareInch = factorOf(unitIn("area", "in²").transform)
        val psi = factorOf(unitIn("pressure", "psi").transform)
        val lightYear = factorOf(unitIn("length", "ly").transform)
        val julianYear = factorOf(unitIn("time", "yr").transform)
        val light = factorOf(unitIn("speed", "c").transform)

        assertTrue(
            "**psi is defined as lbf/in²**, so Pressure's factor is Force's pound-force divided by Area's " +
                "square inch — and the table must agree with itself: 4.4482216152605 / 0.00064516 = " +
                "6894.75729316836133667267… and psi stores 6894.757293168361. **The two agree to within " +
                "1e-16, which is the stored factor's own last digit.** The assertion is within tolerance " +
                "because the quotient repeats, and exactly equal would be asserting something false — " +
                "**this is §4's `exact` field, and it is the first time it has decided an assertion rather " +
                "than a flag.** A table where `lbf`, `in²` or `psi` had drifted would fail here and pass " +
                "every other test in the module, because all three are individually self-consistent",
            psi.approximately(lbf.divide(squareInch, ENGINE_CONTEXT)),
        )
        assertExactly(
            "299792458",
            lightYear.divide(julianYear, ENGINE_CONTEXT),
            "**the speed of light is exactly Length's light-year divided by Time's Julian year**, and it is " +
                "an equality rather than a tolerance: c × 31 557 600 = 9 460 730 472 580 800 exactly, and " +
                "dividing an exact terminating product by the exact Julian year gives c back exactly. " +
                "**All three of those factors are exact by agreement** — the 1983 metre, the 2012 IAU " +
                "astronomical unit's sibling, and the Julian year — so three categories in this table rest " +
                "on one number and this assertion is what says they still do",
        )
        assertExactly(
            "299792458",
            light,
            "and the third row built from that constant is Speed's own `c`, which is the same number to " +
                "the digit rather than to a tolerance: **the speed of light was fixed at 299 792 458 m/s in " +
                "1983**, it is exact, and it is why `mach` — a speed of sound in the same air — sits beside a " +
                "row that is one fixed number, and why a reader is not left believing a Mach number is a " +
                "fraction of the speed of light",
        )
        assertTrue(
            "**and the two rows spelled `g` are different quantities, which is the alias this table accepts " +
                "by design.** Mass's `g` is the gram at 0.001 kg and Acceleration's `g` is the standard " +
                "gravity at 9.80665 m/s² — **the same symbol, two categories, four orders of magnitude " +
                "apart, and no global uniqueness anywhere in the type.** So this asserts they are *not* " +
                "equal, which is what makes the [UnitCategory.id] load-bearing rather than decorative: a " +
                "symbol-keyed lookup could not hold both, and a session that 'fixed' the collision by " +
                "renaming one would be a product change nobody decided. **The rows were looked up by " +
                "category id here rather than by symbol precisely because the symbol cannot address them**",
            !factorOf(unitIn("acceleration", "g").transform)
                .approximately(factorOf(unitIn("mass", "g").transform)),
        )
    }

    /** The scale a transform multiplies by, whichever of the three shapes it is. */
    private fun factorOf(transform: UnitTransform): BigDecimal = when (transform) {
        is UnitTransform.Scale -> transform.factor
        is UnitTransform.Affine -> transform.factor
        is UnitTransform.Reciprocal -> transform.factor
    }

    /**
 * A conversion between two named units of the category **both** of them are in, as a `BigDecimal`.
 *
 * ## Resolving by both symbols rather than by the first one, and why Batch 3 forced the change
 *
 * **The first version of this helper found the category from `from` alone** — `firstOrNull { it.unit(from)
 * != null }` — and that was unambiguous for every symbol in the table until Batch 3 added **`g` as
 * Acceleration's standard gravity beside Mass's gram.** `from = "g"` then resolved to Mass, because Mass
 * precedes Acceleration in §6.1's order, and `convert("1", "g", "ft/s²")` failed with *"`ft/s²` is not in
 * mass"* — a failure whose message was about the wrong symbol entirely.
 *
 * **The fix is here rather than at the call sites, because the ambiguity is a property of the table and
 * §4.1 already states the rule this uses: a conversion is only defined within one category, so `from` and
 * `to` have to share one.** Asking for the category that carries **both** symbols is that rule applied to
 * the lookup: it is unambiguous for every symbol in the table including the two `g` rows, it cannot be
 * confused by catalog order, and **it fails with a message naming the category it chose**, which is what the
 * caller's argument names in the failure too.
 */
private fun convert(value: String, from: String, to: String): BigDecimal {
    val category = UnitCatalog.categories.firstOrNull { it.unit(from) != null && it.unit(to) != null }
        ?: throw AssertionError(
            "no category carries both $from and $to, and a conversion is only defined within one category " +
                "(\u00a74.1). The catalog's categories are ${UnitCatalog.categories.map { it.id }}, and the two " +
                "symbols are carried by " +
                "${UnitCatalog.categories.filter { it.unit(from) != null || it.unit(to) != null }.map { it.id }}",
        )
    val source = requireNotNull(category.unit(from)) { "$from is not in ${category.id}" }
    val target = requireNotNull(category.unit(to)) { "$to is not in ${category.id}" }
    return Engine().convert(BigDecimal(value), source, target).decimal("$from to $to")
}

    /** The four categories the ledger below holds factors for, named so a derivation can say which. */
    private val LATER_CATEGORY_IDS = setOf("mass", "area", "time", "data")

    /**
     * One row of the factor ledger: **the symbol, the figure its definition gives, and that definition.**
     *
     * **A named type rather than a `Triple` because all three fields are read in the failure message** and
     * a failure that says "Expected <symbol1.0, factor, why>" is a failure nobody can act on. **The
     * derivation is data here rather than a comment**, which is the one place this file deviates from "the
     * derivation is a comment": rule 5 asks for the derivation to be *next to* the assertion, and a comment
     * is dropped by a formatter and unreachable from a failure message, so it is carried in the row and
     * printed on the way out.
     */
    private data class ExpectedFactor(val symbol: String, val factor: String, val derivation: String)

    /**
     * Every factor Mass, Area, Time and Data carry, in table order, with the arithmetic beside each one.
     *
     * **Written out in full and in the table's own order**, so a reader comparing this against
     * `UnitCatalog` is comparing two documents rather than reading one twice. **Every figure is checked
     * against the constant it comes from rather than against a remembered conversion**, so the assertions
     * can be read without running them — which is the point of rule 5 and the reason the `acosh` episode
     * could not happen to a number whose derivation is in the failure message.
     */
    private val LATER_FACTORS = listOf(
        // Mass, base the kilogram — 1959's pound is the constant every Imperial row here derives from.
        ExpectedFactor("mg", "0.000001", "10^-6 kg, a decimal prefix on the metre-derived kilogram"),
        ExpectedFactor("g", "0.001", "10^-3 kg, a decimal prefix and nothing else"),
        ExpectedFactor("kg", "1", "the base: one kilogram is one kilogram, stored as Scale(1) like every base"),
        ExpectedFactor(
            "t",
            "1000",
            "the SI tonne is 1000 kg. **It is not either ton** — 907.18474 and 1016.0469088 are — and " +
                "that is the disambiguation this category exists to make",
        ),
        ExpectedFactor(
            "gr",
            "0.00006479891",
            "lb / 7000, because a grain is one seven-thousandth of a pound: 0.45359237 / 7000, and both " +
                "ends terminate",
        ),
        ExpectedFactor(
            "carat",
            "0.0002",
            "200 mg by definition — the metric carat. The non-metric carat is 0.2 g and is not this row",
        ),
        ExpectedFactor("oz", "0.028349523125", "lb / 16, because the avoirdupois ounce is a sixteenth of a pound"),
        ExpectedFactor(
            "lb",
            "0.45359237",
            "the pound is 0.45359237 kg exactly, by international agreement — which is the whole reason " +
                "every Imperial row in this category terminates",
        ),
        ExpectedFactor("st", "6.35029318", "14 lb = 14 × 0.45359237, because a stone is fourteen pounds"),
        ExpectedFactor("ton (US)", "907.18474", "2000 lb = 2000 × 0.45359237, the US short ton"),
        ExpectedFactor("ton (Imp)", "1016.0469088", "2240 lb = 2240 × 0.45359237, the Imperial long ton"),

        // Area, base the square metre — every Imperial row here is the square of a Length factor, because
        // the inch is exact and a square of a terminating decimal terminates.
        ExpectedFactor("barn", "1E-28", "10^-28 m², the cross-section unit nuclear physics measures in"),
        ExpectedFactor("mm²", "0.000001", "10^-6 m², a decimal prefix squared"),
        ExpectedFactor("cm²", "0.0001", "10^-4 m², a decimal prefix squared"),
        ExpectedFactor("m²", "1", "the base: one square metre is one square metre, stored as Scale(1)"),
        ExpectedFactor(
            "in²",
            "0.00064516",
            "0.0254² = 6.4516 cm² = 0.00064516 m². Exact because the inch is exactly 0.0254 m",
        ),
        ExpectedFactor("ft²", "0.09290304", "0.3048², the Length foot's factor squared"),
        ExpectedFactor("yd²", "0.83612736", "0.9144², the Length yard's factor squared"),
        ExpectedFactor("a", "100", "the are is 100 m² by definition — a hectare is a hundred of them, not a square of one"),
        ExpectedFactor("ha", "10000", "the hectare is 10 000 m², the are raised to the second power"),
        ExpectedFactor("km²", "1000000", "10^6 m², a decimal prefix squared"),
        ExpectedFactor("acre", "4046.8564224", "43 560 ft², and 43560 × 0.09290304 = 4046.8564224 exactly"),
        ExpectedFactor("mi²", "2589988.110336", "1609.344², the Length mile's factor squared — 5280 ft on each axis"),

        // Time, base the second. The two rows that carry a convention rather than a prefix are `mo` and `yr`.
        ExpectedFactor("ns", "0.000000001", "10^-9 s, a decimal prefix and nothing else"),
        ExpectedFactor("µs", "0.000001", "10^-6 s — and `µ` is MICRO SIGN U+00B5, as in Length's `µm`"),
        ExpectedFactor("ms", "0.001", "10^-3 s"),
        ExpectedFactor("s", "1", "the base: one second is one second, stored as Scale(1)"),
        ExpectedFactor("min", "60", "60 s, and the name says sixty rather than 'a minute'"),
        ExpectedFactor("h", "3600", "60 min = 3600 s"),
        ExpectedFactor("d", "86400", "24 h = 86400 s"),
        ExpectedFactor("wk", "604800", "7 d = 7 × 86400 = 604800 s"),
        ExpectedFactor(
            "fortnight",
            "1209600",
            "14 d = 14 × 86400 = 1209600 s — which is the word",
        ),
        ExpectedFactor(
            "mo",
            "2592000",
            "**30 days, and the name says so.** A calendar month is not a fixed number of seconds and this " +
                "table does not pretend otherwise: 30 × 86400 = 2592000",
        ),
        ExpectedFactor(
            "yr",
            "31557600",
            "**365.25 days, the Julian year**, and 365 or 365.2425 would both be wrong and both would look " +
                "plausible. This is the same 31 557 600 Length's light-year is built from, so the two " +
                "categories agree by construction",
        ),
        ExpectedFactor("decade", "315576000", "10 Julian years = 10 × 31557600"),
        ExpectedFactor("century", "3155760000", "10 decades = 100 Julian years = 100 × 31557600"),
        ExpectedFactor("millennium", "31557600000", "10 centuries = 1000 Julian years = 1000 × 31557600"),

        // Data, base the byte — decimal and binary interleaved, because that adjacency is the category.
        ExpectedFactor("bit", "0.125", "8 bit = 1 B, so the bit's factor is an eighth against a base that is the byte"),
        ExpectedFactor("B", "1", "the base: one byte is one byte, stored as Scale(1)"),
        ExpectedFactor("kB", "1000", "the SI kilobyte is 1000 B — **lowercase k, uppercase B**"),
        ExpectedFactor("KiB", "1024", "the kibibyte is 1024 B, and this is the distinction the category is for"),
        ExpectedFactor("MB", "1000000", "1000² B, the decimal megabyte"),
        ExpectedFactor("MiB", "1048576", "1024² B, and 1048576 is the figure this row exists to keep apart from 1000000"),
        ExpectedFactor("GB", "1000000000", "1000³ B, the decimal gigabyte"),
        ExpectedFactor("GiB", "1073741824", "1024³ B = 2^30"),
        ExpectedFactor("TB", "1000000000000", "1000⁴ B, the decimal terabyte"),
        ExpectedFactor("TiB", "1099511627776", "1024⁴ B = 2^40"),
        ExpectedFactor("PB", "1000000000000000", "1000⁵ B, the decimal petabyte — the table stops here"),
    )

    /**
     * The four categories [THIRD_BATCH_FACTORS] holds factors for, **named apart from [LATER_CATEGORY_IDS]
     * on purpose.**
     *
     * **There are two ledgers in this file and one coverage check each, rather than one ledger of a
     * hundred and fourteen rows.** Batch 2's test derives the symbols it must cover from its own four
     * categories and asserts forty-eight of them, and **extending that derivation would have silently
     * re-scoped a test whose name and message are both about Mass, Area, Time and Data.** A ledger is
     * reviewable when a batch's pinned figures are together and the batch's derivations are in the batch's
     * order, and this is Batch 3's. **The two lists are asserted against each other by size** — seventy-
     * three in all, which is §6.1's 48 + 25 — so neither can gain a row the other quietly claims.
     */
    private val THIRD_BATCH_CATEGORY_IDS = setOf("speed", "acceleration", "pressure", "force")

    /**
     * Every factor Speed, Acceleration, Pressure and Force carry, in table order, with the arithmetic
     * beside each one — **and written out in full, for the same reason [LATER_FACTORS] is: a ledger
     * derived from the table agrees with the table by construction.**
     *
     * **Four of these twenty-five figures are the first in the table whose stored digits cannot all be
     * true, and all four are still `exact = true`** — `km/h` (1000/3600), `knot` (1852/3600), `psi`
     * (lbf/in²) and `torr` (1/760 atm). **The rows beside them carry the reason in the derivation string
     * rather than only in the KDoc**, because this string is what a failure message prints: a session that
     * found `0.27777777777777778` and could not tell whether it was a typo or a deliberate seventeen-digit
     * approximation of 5/18 would otherwise be invited to "fix" it.
     */
    private val THIRD_BATCH_FACTORS = listOf(
        // Speed, base the metre per second. The two `/3600` rows that repeat and the one that does not
        // are the three most instructive rows in the batch, so they are first after the base.
        ExpectedFactor("m/s", "1", "the base: one metre per second is one metre per second, stored as Scale(1)"),
        ExpectedFactor(
            "km/h",
            "0.27777777777777778",
            "**1000/3600, and it does not terminate** — 3600 = 2^4 × 3^2 × 5^2 and 1000 supplies no 3 at " +
                "all, so the quotient repeats and the stored factor is 5/18 at seventeen significant digits. " +
                "The point of writing seventeen rather than fifteen is §6.3: the table is never what limits " +
                "precision, ENGINE_CONTEXT is",
        ),
        ExpectedFactor(
            "mph",
            "0.44704",
            "**1609.344/3600, and it DOES terminate at exactly this figure** — because 1609.344 is itself a " +
                "terminating decimal and a quotient of two terminating decimals terminates. **The `/3600` " +
                "is not what decides it, the numerator is**, which is why this row is absent from the " +
                "ten non-terminating factors while the two rows above and below it are present",
        ),
        ExpectedFactor("ft/s", "0.3048", "the 1959 foot's own factor, unchanged — Length already holds it"),
        ExpectedFactor(
            "knot",
            "0.51444444444444444",
            "**1852/3600, and it does not terminate** for the same reason `km/h` does: 1852 = 2^2 × 463 " +
                "supplies neither the 3^2 nor the 5^2 that 3600 carries. Stored at seventeen significant " +
                "digits, above ENGINE_CONTEXT's fifteen",
        ),
        ExpectedFactor(
            "mach",
            "340.29",
            "**340.29 m/s is an AGREED constant — the ICAO standard atmosphere at sea level and 15 °C — " +
                "and not a physical constant that happens to equal it.** 343 at 20 °C and 331 at 0 °C are " +
                "the other two conventions in common use, which is why the name carries this one. " +
                "**`exact = true` follows from being agreed, exactly as `bar` and `atm` do**",
        ),
        ExpectedFactor(
            "c",
            "299792458",
            "**299 792 458 m/s exactly since the 1983 redefinition of the metre** — a fixed integer, and " +
                "the constant Length's `ly` is built from (c × one Julian year). So Speed, Length and Time " +
                "rest on one number and the cross-category test divides it back out of two of them",
        ),

        // Acceleration, base the metre per second squared. Four units, tied with Temperature for the
        // smallest category in the table.
        ExpectedFactor("m/s²", "1", "the base, and **the first compound base symbol in Phase 2**: it is a " +
            "name built from two other units rather than a single one, so a layout that measured the base as " +
            "a word has something to get wrong here"),
        ExpectedFactor(
            "ft/s²",
            "0.3048",
            "**the foot's own factor again, exactly as `ft/s` carries it** — a second derivative does not " +
                "get squared, so the foot per second squared is 0.3048 and not 0.09290304. **That contrast " +
                "with Area's `ft²` is the one thing a reader who has just read Area will get wrong**",
        ),
        ExpectedFactor(
            "g",
            "9.80665",
            "**the conventional standard gravity, 9.80665 m/s² exactly** — the acceleration a body feels " +
                "under standard gravity, and NOT the local gravity at a particular place, which is what a " +
                "barometer reads and what varies with latitude and altitude by up to half a per cent. **It " +
                "is also Force's `kgf`, which is the weight of 1 kg under it, so the two categories share " +
                "one constant and the KDoc on `g` says which symbol this is**",
        ),
        ExpectedFactor(
            "gal",
            "0.01",
            "**1 cm/s², the CGS unit of acceleration** — so the factor is a decimal point shift and " +
                "terminates. A hundred galilei are one m/s², which is the relation the tests assert, and it " +
                "is why this category needs no CGS constant table of its own",
        ),

        // Pressure, base the pascal. Three of these eight rows are agreed definitions rather than derived
        // quantities, which is the most of any category so far.
        ExpectedFactor("Pa", "1", "the base: one pascal is one pascal, stored as Scale(1)"),
        ExpectedFactor("kPa", "1000", "10^3 Pa, a decimal prefix and nothing else"),
        ExpectedFactor(
            "bar",
            "100000",
            "**10^5 Pa by definition, and it is NOT 10^5 of anything atmospheric.** 1 bar is 100 kPa and " +
                "1 atm is 101.325 kPa; a table that read the bar as a rounded atmosphere would be wrong by " +
                "1.3% on every figure a user typed, and the terminating 100000 is what the tests pin",
        ),
        ExpectedFactor(
            "atm",
            "101325",
            "**101 325 Pa by agreement**, the standard atmosphere. It is 760 conventional mmHg and 760 torr " +
                "**exactly**, but only 759.999891725611 conventional mmHg — which is the mmHg/torr difference " +
                "arriving as a conversion rather than as two rows",
        ),
        ExpectedFactor(
            "psi",
            "6894.757293168361",
            "**lbf/in² — and this is the row §4's `exact` field exists for.** lbf = 4.4482216152605 N and " +
                "in² = 0.00064516 m² are both fixed by international agreement, so the DEFINITION is exact " +
                "and `psi` is `exact = true`. But 4.4482216152605 / 0.00064516 is a non-terminating rational, " +
                "so the stored BigDecimal is necessarily an approximation at sixteen significant digits. " +
                "**'Built only from exact defining constants' is not 'the stored digits are exact'**",
        ),
        ExpectedFactor(
            "mmHg",
            "133.322387415",
            "**133.322387415 Pa is a CONVENTIONAL value agreed by WHO and ISO**, not a quotient — and that " +
                "is why it terminates where `torr` does not. The commonly quoted 133.3224 is this figure " +
                "rounded to seven places; the factor is twelve digits",
        ),
        ExpectedFactor(
            "inHg",
            "3386.388640341",
            "**25.4 × the conventional mmHg = 25.4 × 133.322387415 = 3386.388640341**, exactly, because " +
                "both factors terminate. The 3386.389 everybody quotes is this rounded to seven figures and " +
                "**is not the factor** — it is the answer to `1 inHg` in Pa at seven digits",
        ),
        ExpectedFactor(
            "torr",
            "133.32236842105263",
            "**torr is EXACTLY 1/760 of a standard atmosphere**, so its factor is 101325/760 = " +
                "133.322368421052631578… and it does not terminate. **This row and `mmHg` are different " +
                "units whose definitions are not equal** — they differ at the seventh significant figure, " +
                "one mmHg being 1.00000014246632 torr, and that is the single most common pressure " +
                "conversion error there is",
        ),

        // Force, base the newton. Six units, and the only row in Phase 2 whose dimension is compound.
        ExpectedFactor("N", "1", "the base: one newton is one newton, stored as Scale(1)"),
        ExpectedFactor("kN", "1000", "10^3 N, a decimal prefix and nothing else"),
        ExpectedFactor(
            "dyn",
            "0.00001",
            "**10^-5 N, the CGS unit of force** — a gram accelerated at one centimetre per second squared: " +
                "10^-3 kg × 10^-2 m/s² = 10^-5 N. A decimal point shift, so it terminates, and a kilogram-" +
                "force is exactly 980 665 of them",
        ),
        ExpectedFactor(
            "lbf",
            "4.4482216152605",
            "**4.4482216152605 N exactly, by international agreement** — fourteen significant digits and the " +
                "widest factor this batch adds. **It is also the constant Pressure's `psi` is defined " +
                "through**, so a table where either drifted would be internally inconsistent and no " +
                "single-category test would say so",
        ),
        ExpectedFactor(
            "kgf",
            "9.80665",
            "**the weight of one kilogram under standard gravity = 9.80665 N**, so it is Acceleration's `g` " +
                "with the mass in front of it. The two rows are the same number under two names in two " +
                "categories, and both are exact because the standard gravity is exact by convention",
        ),
        ExpectedFactor(
            "poundal",
            "0.138254954376",
            "**1 lb·ft/s² = 0.45359237 × 0.3048 = 0.138254954376 N, exactly** — the FTS absolute unit of " +
                "force, and **the only row in Phase 2 whose dimension is compound**: a pound of mass moving " +
                "a foot per second, per second. It terminates because it is a PRODUCT of two other " +
                "categories' terminating factors (Mass's pound and Length's foot), where psi is a QUOTIENT " +
                "of two and so does not",
        ),
    )

    /**
     * The one **terminating** factor in the table that carries more than fourteen significant digits, and the
     * reason it legitimately does.
     *
     * **A second named ledger rather than a raised bound, and the bound is the thing being protected.** The
     * fourteen-digit check in the non-terminating test exists to catch one defect: a non-terminating factor
     * truncated to thirteen digits, which lands outside the named non-terminating set *and* inside a
     * fourteen-digit bound. **Raise the bound to seventeen to admit `hp (mech)` and that check has no teeth
     * left** — a thirteen-digit truncation of 5/9 would pass, which is precisely the failure §6.3 was written
     * about. **So the bound stays at fourteen and the row that is wide for an honest reason is named here
     * instead.**
     *
     * **`lbf` is *not* on this list, and the distinction is worth keeping: it is fourteen, which ties the
     * bound rather than passing it.** The light-year is the other row on the bound, at
     * `9.4607304725808E+15`. **Two rows touch it and one goes past**, and the assertions above say which
     * is which so that the next batch cannot quietly add a fourth.
     *
     * **"Exact" is the whole content of the entry: `hp (mech)` is exact to every digit it carries.** It is
     * a **product** of `550`, the 1959 foot and Force's agreed pound-force — and a product of terminating
     * decimals terminates however wide the result is, which is the same asymmetry the `mph`/`km/h` pair
     * teaches in the opposite direction. **That is what separates this from the sixteen rows on the other
     * ledger**: those are wide because their true value has no finite decimal expansion, **this one is wide
     * because the exact value is a long one.**
     */
    private val WIDE_EXACT_FACTORS = setOf(
        // Power's mechanical horsepower: 550 × 0.3048 × 4.4482216152605 = 745.69987158227022 W, seventeen.
        "hp (mech)",
    )

    /**
     * The five categories [FOURTH_BATCH_FACTORS] holds factors for, **named apart from the two ledgers
     * above for the same reason they are named apart from each other.**
     *
     * **A ledger is reviewable when a batch's pinned figures are together and in the batch's own order, and
     * the three ledgers are asserted against each other by size** — seventy-three for Batches 2 and 3, then
     * twenty-eight more, which is §6.1's 73 + 28 — so none can gain a row another quietly claims.
     */
    private val FOURTH_BATCH_CATEGORY_IDS =
        setOf("energy", "power", "frequency", "fueleconomy", "typography")

    /**
     * Every factor Energy, Power, Frequency, Fuel economy and Typography carry, in table order, with the
     * arithmetic beside each one — **and written out in full, for the same reason the two ledgers above
     * are.**
     *
     * **Six of these twenty-eight factors do not terminate and all six are `exact = true`**, which is
     * §6.5.3's claim rather than this ledger's. **Two of them are the batch's whole lesson.** `mpg (US)` is
     * `1.609344 km ÷ 3.785411784 L`, and **both operands are fixed by international agreement while the
     * quotient `48000/112903` repeats** — so it is the third `psi`-shaped row in the table and the one
     * where the arithmetic is easiest to get wrong, because **the number the derivation reaches first,
     * `3.785411784`, is the *gallon in litres* rather than the factor.** Printing that would make one mile
     * per gallon read as 3.785 km/L instead of 0.425, wrong by a factor of 8.9, and **it would round-trip
     * perfectly** — which is the whole of rule 4's half-truth and why this ledger holds the figure rather
     * than only the relation.
     */
    private val FOURTH_BATCH_FACTORS = listOf(
        // Energy, base the joule. Nine units, and four of the nine are exact products of constants this
        // table already holds.
        ExpectedFactor("J", "1", "the base: one joule is one joule, stored as Scale(1)"),
        ExpectedFactor("kJ", "1000", "10^3 J, a decimal prefix and nothing else"),
        ExpectedFactor(
            "cal",
            "4.184",
            "**the THERMOCHEMICAL calorie, 4.184 J by international agreement** — and the name says which " +
                "one, because the 15 °C calorie is 4.1855 J and the mean calorie 4.1868 J. **A row called " +
                "plain `cal` would answer a food-label question wrong with nothing on screen to say so**",
        ),
        ExpectedFactor(
            "kcal",
            "4184",
            "**4.184 × 1000 = 4184 J** — the kilocalorie is a thousand of the same calorie, so it is " +
                "exact for the same reason `cal` is and not because anyone measured it",
        ),
        ExpectedFactor("Wh", "3600", "3600 J, because a watt is a joule a second and an hour is 3600 of them"),
        ExpectedFactor("kWh", "3600000", "**3 600 000 J exactly** — so the household bill unit is an exact figure"),
        ExpectedFactor(
            "BTU",
            "1055.05585262",
            "**1055.05585262 J, the IT (International Table) British thermal unit** — and the name says " +
                "IT, because the ISO/31-4 value is 1055.06 J and the old British one is 1054.35 J. **It " +
                "terminates, which is what an agreed table of digits means**",
        ),
        ExpectedFactor(
            "eV",
            "0.0000000000000000001602176634",
            "**1.602176634 × 10^-19 J exactly**, the SI value since the 2019 redefinition — **and it looks " +
                "like a measurement and is not**: the joule and the electronvolt were each *defined* through " +
                "the other, so the figure is a convention and this is the only factor in Energy written out " +
                "digit by digit at that scale",
        ),
        ExpectedFactor(
            "erg",
            "0.0000001",
            "**10^-7 J, the CGS unit of energy** — a dyne centimetre, so it is a decimal point shift and " +
                "terminates, and the CGS unit needs no constant of its own",
        ),

        // Power, base the watt. Five units, and the batch's two quotients sit either side of the boundary
        // this table keeps drawing: one terminates and one does not.
        ExpectedFactor("W", "1", "the base: one watt is one watt, stored as Scale(1)"),
        ExpectedFactor("kW", "1000", "10^3 W, a decimal prefix and nothing else"),
        ExpectedFactor(
            "hp (mech)",
            "745.69987158227022",
            "**550 ft·lbf/s = 550 × 0.3048 m × 4.4482216152605 N = 745.69987158227022 W exactly** — a " +
                "QUOTIENT in form and a PRODUCT in fact, so it **terminates at seventeen significant " +
                "digits**, the widest terminating factor in the table. **It is the row that forced the " +
                "fourteen-digit bound to be re-scoped rather than raised**",
        ),
        ExpectedFactor(
            "hp (metric)",
            "735.49875",
            "**75 kgf × 9.80665 m/s² = 735.49875 W EXACTLY** — and it is exact *because the standard gravity " +
                "is a convention*: 9.80665 is what a gravimeter is calibrated against, not what gravity is " +
                "where the reader is",
        ),
        ExpectedFactor(
            "BTU/h",
            "0.29307107017222222",
            "**BTU/3600 = 1055.05585262/3600 = 0.29307107017222222 W, and it does NOT terminate** — Energy's " +
                "`BTU` does not divide by 3600 evenly. **The three digits beside it in the same category " +
                "show the other half: `hp (mech)` and `hp (metric)` are quotients that DO terminate**",
        ),

        // Frequency, base the hertz. Five units, four of them decimal prefixes.
        ExpectedFactor("Hz", "1", "the base: one hertz is one hertz, stored as Scale(1)"),
        ExpectedFactor("kHz", "1000", "10^3 Hz, a decimal prefix and nothing else"),
        ExpectedFactor("MHz", "1000000", "10^6 Hz"),
        ExpectedFactor("GHz", "1000000000", "10^9 Hz"),
        ExpectedFactor(
            "rpm",
            "0.016666666666666666",
            "**1/60 Hz, and it does not terminate** — so this is the one non-Hz row in the category and a " +
                "motor's 'rpm' is not a frequency a user can convert by eye. **The whole value of the row " +
                "is that 1 Hz = 60 rpm exactly, which is true despite the repeating decimal**",
        ),

        // Fuel economy, base the kilometre per litre. Four units, and the only Reciprocal in Phase 2.
        ExpectedFactor("km/L", "1", "the base: one kilometre per litre is one kilometre per litre, stored as Scale(1)"),
        ExpectedFactor(
            "mpg (US)",
            "0.42514370743027200",
            "**1 mile / 1 US gallon = 1.609344 km / 3.785411784 L = 0.4251437074302720034… km/L, and it does " +
                "not terminate.** Both operands are exact — the mile is 5280 × 0.0254 m and the US gallon " +
                "is 231 in³ — **and 48000/112903 cancels no 2 or 5, so the quotient repeats: `psi`'s shape " +
                "for the third time.** **The number the derivation reaches first, 3.785411784, is the " +
                "GALLON IN LITRES and not the factor** — a table that printed it would say one mile per " +
                "gallon is 3.785 km/L, wrong by 8.9×, and would round-trip perfectly",
        ),
        ExpectedFactor(
            "mpg (Imp)",
            "0.35400618993464714",
            "**1 mile / 1 Imperial gallon = 1.609344 km / 4.54609 L = 0.3540061899346471363… km/L**, also " +
                "non-terminating, because the Imperial gallon is exact and the quotient still repeats. **The " +
                "two mpg rows are 20% apart on the number everybody quotes and neither is a rounding of " +
                "the other**, so the labels are the whole of the disambiguation",
        ),
        ExpectedFactor(
            "L/100km",
            "100",
            "**Reciprocal(100), not Scale(0.01)** — because `toBase(x, Reciprocal(f)) = f / x`, so 10 L/100km " +
                "is 100/10 = 10 km/L and the base is `km/L` precisely so that only this one row is " +
                "reciprocal. **The reciprocal is not taken of the value; reading it as `x / f` inverts the " +
                "whole category and lands on a plausible 0.1 km/L**",
        ),

        // Typography, base the millimetre. Five units, and the category that exists to disambiguate one word.
        ExpectedFactor("mm", "1", "the base: one millimetre is one millimetre, stored as Scale(1)"),
        ExpectedFactor(
            "didot",
            "0.376",
            "**0.376 mm exactly, the modern metric definition.** The historical didot point is 0.37615 mm " +
                "and is NOT this row, which is the D8 rule reached inside one unit's own history",
        ),
        ExpectedFactor(
            "cicero",
            "4.512",
            "**12 didots = 12 × 0.376 = 4.512 mm exactly** — the typographic line, and it terminates because " +
                "it is a multiple rather than a division",
        ),
        ExpectedFactor(
            "point (1/72 in)",
            "0.35277777777777778",
            "**the DTP point, 1/72 of the 1959 inch = 25.4/72 mm = 127/360 mm, which does not terminate.** " +
                "**The name carries the definition because there are two points**: the TeX point is " +
                "1/72.27 in = 0.3514598 mm, a different number for the same word",
        ),
        ExpectedFactor(
            "pica (1/6 in)",
            "4.2333333333333333",
            "**1/6 of the 1959 inch = 25.4/6 mm = 127/30 mm, which does not terminate** — and **it is " +
                "exactly twelve points**, which is the one relation in this category a reader could get " +
                "wrong from the factor alone: 12 × 127/360 = 127/30 identically",
        ),
    )
}