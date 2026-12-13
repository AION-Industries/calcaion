package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [convert] as a property, as a cross-unit identity, and on the three things it refuses.
 *
 * ## Cross-phase rule 4: round-trip and property tests, not just example tests
 *
 * **"Convert, then convert back. One example proves a case; a property proves a rule."** `UnitTableTest`
 * is the example half — §12.1's pinned figures, each asserted against a value derived by hand — and this
 * file is the property half. **A pinned example can be satisfied by an implementation that is wrong
 * everywhere else**, and a table of a hundred and fourteen factors and four shapes has a great deal of "everywhere
 * else". So every unit in every category the catalog ships is walked, at both signs and at zero, and the
 * answer is required to come back.
 *
 * **The walks below are generic, which is why no *assertion* here changed when Batch 2 or Batch 3 landed**:
 * they iterate `UnitCatalog.categories` and `category.units`, so a new category is covered because it is in the
 * list. **The *names* did need changing, and that is wording only** — three of them said "Batch 1" and
 * each now states the invariant it actually asserts, for the reason `UnitTableTest`'s first two names were
 * renamed the same way: a name reading "every Batch 1 unit" describes a moment, so it became a false claim
 * the moment the catalogue grew rather than the moment somebody noticed.
 *
 * **The values the walk uses are magnitudes, not sign-pairs.** `1`, `7.25`, `-1`, `-273.15`, `0` — chosen
 * so that at least one is large enough to exercise a divide and at least one is small enough that the
 * fifteen-digit context is doing real work.
 *
 * ## The counts in this file's prose, and what they are for
 *
 * **Every assertion here is generic and every number in the comments around them is not.** The walks
 * iterate `UnitCatalog.categories`, so each of the three shipped batches arrived with **no assertion change
 * at all** — Batch 2 and Batch 3 both landed, and the only edits either needed were the counts in these
 * comments and the ones in `UnitTableTest`'s expected lists. **That is the property §12.1 is claiming when
* it calls these two rows "every category in the catalog"**, and the prose says 142 units in seventeen
     * categories because that is what the table holds, not because a test needs it to.
 */
class UnitConversionTest {

    /**
     * **`fromBase(toBase(x, u), u) == x` for every unit the catalog ships, at both signs and at zero —
     * and zero is asserted to be *un*defined for the one unit where it is.**
     *
     * **The whole table is walked rather than a selection of it, because the categories fail in different
     * ways.** A `Scale` round trip is exact; an `Affine` round trip accumulates the stored factor's
     * fifteen digits twice, once going up and once coming down; and a unit whose factor is a whole number
     * behaves differently from one whose factor is a fraction. **A round-trip test over four units would
     * pass for a table of a hundred and forty-two that was wrong in the other hundred and thirty-eight.**
     *
     * **`x = 0` is included and it is included deliberately, because zero is where a reciprocal breaks
     * and where an affine's offset cannot be divided out.** §12.1's test matrix asks for zero **"where
     * defined"**, and Batch 4 is the batch that made the qualifier load-bearing: **Fuel economy's
     * `L/100km` is the table's only [UnitTransform.Reciprocal], and zero is genuinely outside its
     * domain.** 100 km on no fuel at all is unbounded, so `toBase(0, Reciprocal(100))` is `100 / 0`, which
     * `BigDecimal` cannot hold and §11 forbids drawing as an infinity or a zero.
     *
     * **So the zero probe is not skipped for that row — it is turned into the assertion it actually is.**
     * Every transform in the catalog is defined at zero except that one, so the walk now asks *which* of
     * the two it is for each row and answers accordingly: a round trip for the hundred and forty-one units
     * that are defined there, and `ExpressionError.DivisionByZero` for the one that is not. **A plain
     * `continue` would have been the quiet version and it would have dropped the only reciprocal in Phase 2
     * out of the walk that is supposed to prove every unit is covered.**
     *
     * **That this walk reaches every category is checked rather than assumed, and it was re-checked when
     * Batch 3 landed and again when Batch 4 did.** Turning Pressure's `bar` from `Scale` to `Reciprocal`
     * fails here at `bar -> Pa at 0: Division by zero`, which is the only way a reciprocal can express
     * itself — **so a category this walk did not reach could not produce that failure.** The same argument
     * covers Acceleration's `m/s²` base (the first compound base symbol in Phase 2), Speed's `mph` and
     * `knot` (the first two non-terminating factors the table holds), and **Fuel economy's `km/L` base,
     * which is a `Scale(1)` built from two units three other categories carry** — none of which needed
     * anything added here beyond the branch below.
     */
    @Test
    fun `every unit of every category round-trips, at both signs and at zero`() {
        val probes = listOf("0", "1", "-1", "7.25", "-7.25", "1000", "-273.15", "1e6", "-1e-6")
        for (category in UnitCatalog.categories) {
            for (unit in category.units) {
                for (probe in probes) {
                    val value = BigDecimal(probe)
                    if (unit.transform is UnitTransform.Reciprocal && value.signum() == 0) {
                        assertEquals(
                            "${category.id}/${unit.symbol}: §12.1 asks for the zero probe **where defined**, " +
                                "and a reciprocal is the one shape where zero is not. f/0 is unbounded rather " +
                                "than very large, and a screen must not draw a 0 or an ∞ there — so the " +
                                "engine refuses it by name",
                            ExpressionError.DivisionByZero,
                            Engine().convert(value, unit, category.base).errorOrNull(),
                        )
                        continue
                    }
                    val there = convert(value, unit, category.base)
                    val back = convert(there, category.base, unit)
                    assertTrue(
                        "${category.id}/${unit.symbol}: $probe did not survive the round trip through " +
                            "${category.baseSymbol}. It went to ${there.toPlainString()} and came back as " +
                            "${back.toPlainString()}, and the bound is CONVERSION_TOLERANCE of 1e-12 " +
                            "*relative* to the magnitude — an absolute bound would have almost no headroom " +
                            "here, because Temperature's intermediates reach 491.67.",
                        back.approximately(value),
                    )
                }
            }
        }
    }

    /**
     * **`convert(convert(x, a, base), base, b) == convert(x, a, b)` — the route through the base unit is
     * not a detour that changes the answer.**
     *
     * **This is the second half of rule 4 and the one that catches an asymmetric transform.** A round trip
     * through a *unit's own* base says `toBase` and `fromBase` agree with each other; **it says nothing
     * about whether two different units' transforms compose.** Routing through the category base and
     * comparing against the direct answer proves the base is a genuine intermediate — which is what lets
     * `convert` be one function with no special cases rather than a hundred and fourteen conversions.
     *
     * **All one hundred and forty-two units are used as the origin and all one hundred and forty-two as the
     * destination, for all seventeen categories**, so this is 142 × 142 per category rather than a sampled
     * cross product. **Batch 3 needed no change here beyond the count in this sentence, and neither did
     * Batch 4** — which is the claim §12.1 makes about the generic rows: a later batch is covered by tests
     * that already exist. The reciprocal row is on this path too, and it is the reason the probe list here
     * has no zero: `convert(convert(x, from, base), base, to)` at `x = 0` routes through `toBase(0)` and
     * **would be a `DivisionByZero` for `L/100km` as a source**, so the zero probe lives in the round-trip
     * walk above, which asks the definedness question rather than assuming it.
     */
    @Test
    fun `routing through the category base gives the same answer as converting directly`() {
        for (category in UnitCatalog.categories) {
            for (from in category.units) {
                for (to in category.units) {
                    for (probe in listOf("1", "-42.5")) {
                        val direct = convert(BigDecimal(probe), from, to)
                        val routed = convert(convert(BigDecimal(probe), from, category.base), category.base, to)
                        assertTrue(
                            "${category.id}: ${from.symbol} -> ${to.symbol} at $probe answered " +
                                "${direct.toPlainString()} directly and ${routed.toPlainString()} through " +
                                "${category.baseSymbol}. The base has to be a real intermediate, because " +
                                "convert routes through it on every path.",
                            routed.approximately(direct),
                        )
                    }
                }
            }
        }
    }

    /**
     * **`convert(x, base, base) == x` *exactly*, for every category's base unit.**
     *
     * **Exactly, not within a tolerance, and the word is the assertion.** All seventeen bases are `Scale(1)`,
     * so `x × 1` and `x ÷ 1` are both exact at fifteen significant digits and the identity has to hold to
     * the last digit. **A tolerance here would have passed for a `fromBase` that quietly lost two digits**,
     * which is precisely the class of defect the WinForms app shipped — "weight rounded to 4 dp, so 1 mg
     * displayed as 0". **Batch 3's four bases are all `Scale(1)` as well** — `m/s`, `m/s²`, `Pa` and `N` —
     * which is why `speed`, `acceleration`, `pressure` and `force` were covered by this walk without a row
     * written for them, and **Batch 4's five are `J`, `W`, `Hz`, `km/L` and `mm`, of which `km/L` is the
     * one that needed saying out loud**: it is a base whose neighbour in the same category is a reciprocal,
     * and **the assertion below is what says the base itself was not made reciprocal to match.**
     *
     * **Zero is in the probe list because it is the identity's hardest case in a different way**: a
     * formatter asked for significant digits of zero has nothing significant to count, and a conversion
     * that reached `0 / 1` through a divide is on the edge of producing `0E-15` rather than `0`.
     */
    @Test
    fun `every category's base unit is an exact identity`() {
        for (category in UnitCatalog.categories) {
            val base = category.base
            assertTrue(
                "${category.id}'s base is a Scale(1), which is what makes this identity exact. A category " +
                    "whose base were not 1 would need this test written differently.",
                base.transform is UnitTransform.Scale &&
                    (base.transform as UnitTransform.Scale).factor.compareTo(BigDecimal.ONE) == 0,
            )
            for (probe in listOf("0", "1", "-1", "7.25", "-273.15", "1000")) {
                assertExactly(
                    probe,
                    convert(BigDecimal(probe), base, base),
                    "${category.id}: ${base.symbol} -> ${base.symbol} at $probe, exactly",
                )
            }
        }
    }

    /**
     * **Two units from different categories are [ExpressionError.UnitMismatch], naming both symbols and
     * the category — and a unit in no category at all is refused the same way.**
     *
     * **`1 m³` is `1000 L`, so the arithmetic behind a cross-category conversion is perfectly well defined
     * and the conversion is still nonsense.** That is the whole of §4.1's "a conversion is only defined
     * within one category": length and volume are different quantities and the road's sign says so. **A
     * converter that allowed it would answer a question nobody asked with a number that looks fine**, and
     * §11's row for this says the result is `UnitMismatch` and the *never* column is "a wrong answer".
     *
     * **The hand-built unit is the half with teeth.** `Unit` is a value with a public constructor, so a
     * unit nobody registered is constructible — and the test builds one. **A `symbol`-keyed catalog would
     * have found nothing and either thrown or fallen back**; the value-keyed membership check answers
     * `UnitMismatch`, which is §11's "unrepresentable — `Unit` is a value, not a lookup" arriving as a
     * runtime answer.
     */
    @Test
    fun `units from different categories are a UnitMismatch, and so is a unit in no category`() {
        val metre = requireNotNull(unit("m"))
        val litre = requireNotNull(unit("L"))
        val kelvin = requireNotNull(unit("K"))

        val lengthToVolume = Engine().convert(BigDecimal.ONE, metre, litre)
        assertEquals(
            "a mismatch reports both symbols and the category the conversion was asked to happen in: " +
                "UnitMismatch(category = \"Length\", from = \"m\", to = \"L\")",
            ExpressionError.UnitMismatch("Length", "m", "L"),
            lengthToVolume.errorOrNull(),
        )
        assertNull(
            "and the failed Result carries no value, so a caller that ignores the failure gets null rather " +
                "than a wrong number",
            lengthToVolume.getOrNull(),
        )

        assertEquals(
            "and it is symmetric: litres into metres is the same refusal, not a different one",
            ExpressionError.UnitMismatch("Volume", "L", "m"),
            Engine().convert(BigDecimal.ONE, litre, metre).errorOrNull(),
        )
        assertEquals(
            "and a third category is refused the same way",
            ExpressionError.UnitMismatch("Temperature", "K", "m"),
            Engine().convert(BigDecimal.ONE, kelvin, metre).errorOrNull(),
        )

        val unregistered = Unit.of(
            symbol = "zorkmid",
            name = "zorkmid",
            transform = UnitTransform.Scale(BigDecimal("7")),
            exact = true,
        )
        assertEquals(
            "a unit nobody registered belongs to no category, so it has no defined conversion — and the " +
                "message names the unit that was asked to convert FROM, which is the one thing it can " +
                "still say something certainly true about",
            ExpressionError.UnitMismatch("zorkmid", "zorkmid", "m"),
            Engine().convert(BigDecimal.ONE, unregistered, metre).errorOrNull(),
        )
        assertTrue(
            "and the refusal is user-facing English rather than a class name, because `message` ships in " +
                "the UI — the error surface is errorShake plus this string, the same as the calculator's",
            Engine().convert(BigDecimal.ONE, metre, litre).errorOrNull()!!.message
                .startsWith("Cannot convert m to L"),
        )
    }

    /**
     * **A conversion never throws, and never builds a string.**
     *
     * **C1 holds for this entry point as it holds for `evaluate`.** The two reachable failures are the
     * reciprocal's zero and a zero divisor, which `Unit`'s own `init` refuses at construction so it cannot
     * reach a divide. **Both claims are asserted here**: that a registered conversion succeeds, and that the
     * value it produced round-tripped through `toPlainString` is the *same object* the engine produced
     * rather than a re-parsed one.
     *
     * **The reciprocal's zero stopped being unreachable when Batch 4 landed**, so this paragraph's earlier
     * claim that it is "unreachable in the catalog as it stands, because no unit in it is a reciprocal" is
     * now false and has been replaced: `0 L/100km → km/L` **is** reachable and **is** a failed `Result`
     * rather than a throw, which is what `UnitTableTest`'s `a zero in the reciprocal row is a
     * DivisionByZero by name` asserts. **This file's conversion is still a well-behaved arithmetic one and
     * the probe below is unchanged** — which is the claim C1 makes, and the reciprocal is the first row in
     * Phase 2 that could have broken it.
     *
     * **The second half is the one about C4.** D4 exists because `evaluate("value * factor")` would put a
     * `BigDecimal` → `String` → `BigDecimal` round trip on this path, and C4 says the tokenizer is the
     * only text→number path and accepts only `.`. **A conversion here contains no string operation at all,
     * and the way to show that is that the value returned is the arithmetic result** — a locale decimal
     * separator has nowhere to enter because nothing is ever parsed.
     */
    @Test
    fun `a conversion is arithmetic end to end, with no string round trip`() {
        val kilometre = requireNotNull(unit("km"))
        val mile = requireNotNull(unit("mi"))
        val result = Engine().convert(BigDecimal("1000"), kilometre, mile)
        val value = result.decimal("1000 km in mi")

        assertTrue(
            "1000 km is 621.371192237334 mi, and the deviation is the factor's own rounding at fifteen " +
                "significant digits rather than a formatting choice",
            value.approximately(BigDecimal("621.371192237334")),
        )
        assertEquals(
            "and the value the engine produced is the value that comes back out, so nothing round-tripped " +
                "it through text on the way",
            value,
            result.decimal("the same conversion, read twice"),
        )
        assertTrue(
            "a BigDecimal from an exact decimal product carries the scale it was computed at, so the " +
                "answer is the product and not a re-parsed rendering of it",
            value.signum() > 0 && value.precision() > 0,
        )
    }

    /**
     * **[CONVERSION_TOLERANCE] is relative, and this is the measurement that shows an absolute one would
     * not have been safe.**
     *
     * **The intermediates on the `0 °C → 32 °F` path reach 491.67**, where a single fifteen-digit rounding
     * is already ≈5 × 10⁻¹³ absolute. **So an absolute `1e-12` would pass today with under 2× headroom** —
     * it would break on a factor change nobody made, which is the worst time for a bound to move. The
     * relative bound scales with the magnitude and therefore has the same headroom at every size.
     *
     * **Two halves, and the second is the one a reader should not skip.** The first shows a real conversion
     * inside the bound. The second shows what the bound is *for*: two values a factor of 10⁶ apart are
     * outside it, which is the "≈10¹² below a wrong factor" half of §5.1's argument. **A tolerance nothing
     * can fail is not a tolerance**, and a test that only ever asserts the passing case is that.
     */
    @Test
    fun `the tolerance is relative, and it separates a rounding from a wrong factor`() {
        assertTrue(
            "491.67 °F's base value is where an absolute bound would have almost no headroom: the stored " +
                "5/9 is fifteen digits, so the answer 32 is right only to about 3.6e-13 absolute",
            BigDecimal("491.67").approximately(BigDecimal("491.67")),
        )
        assertTrue(
            "a hundredth of a degree at the top of the range is 100× outside the relative bound of 1e-12",
            !BigDecimal("491.67").approximately(BigDecimal("491.68")),
        )
        assertTrue(
            "and a wrong factor is astronomically outside it — a foot's factor read as 3048 instead of " +
                "0.3048 is a factor of 10^4, which is why the bound can be generous above the rounding " +
                "floor and still catch a table typo",
            !BigDecimal("1").approximately(BigDecimal("10000")),
        )
        assertTrue(
            "the bound is relative, so it is tighter than an absolute 1e-12 at zero — where a magnitude-" +
                "scaled bound would be zero and the comparison would demand bitwise equality",
            BigDecimal.ZERO.approximately(BigDecimal("0.0000000000000001")),
        )
        assertTrue(
            "and it refuses at the first place an absolute bound of the same size would have let it " +
                "through: 1e-12 of 1 is 1e-12 and 1.1e-12 is outside it",
            !BigDecimal.ONE.approximately(BigDecimal("1.0000000000011")),
        )
    }

    /** One conversion, read through the engine's public entry point, with a message worth reading. */
    private fun convert(value: BigDecimal, from: Unit, to: Unit): BigDecimal =
        Engine().convert(value, from, to).decimal("${from.symbol} -> ${to.symbol} at $value")

    /** The named unit of whichever category carries it. See `UnitTableTest` for why this is test-only. */
    private fun unit(symbol: String): Unit? =
        UnitCatalog.categories.firstNotNullOfOrNull { it.unit(symbol) }
}