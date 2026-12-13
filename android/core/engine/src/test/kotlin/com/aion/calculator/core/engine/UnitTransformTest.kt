package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The two directions of [UnitTransform], asserted on their own.
 *
 * ## Why these are tested apart from `convert`
 *
 * **`convert` routes through both transforms and adds a category check, so an arithmetic mistake inside
 * one of them is three layers down from the assertion that would catch it.** The round-trip tests in
 * `UnitConversionTest` would catch a *reversed* affine — they would not pass — but they cannot say
 * **which** of the two directions was wrong, and §4.1's "the offset applies after the scale going up and
 * before the divide coming down" is a claim about two functions rather than about a round trip.
 *
 * **So every test below names a direction, and the affine ones are written so the *wrong* order fails.**
 * That is the whole of the `acosh` lesson applied to a new place: a property test proves a rule, and a
 * property test written symmetrically also passes for the arithmetic that inverts the rule.
 */
class UnitTransformTest {

    /** Every unit in the table, so a new one is covered by the direction tests without being listed here. */
    private val everyTransform: List<UnitTransform> =
        UnitCatalog.categories.flatMap { it.units }.map { it.transform }

    /**
     * **Every arithmetic step a conversion performs is taken at [ENGINE_CONTEXT], and this is the
     * assertion that says so.**
     *
     * `1 ÷ 3` is the probe because it is the one quotient that cannot terminate: a `BigDecimal` division
     * with no context **throws** rather than rounding, and with this module's context it rounds to
     * fifteen significant digits and no more. **So a future edit that drops the `MathContext` argument
     * from `fromBase` fails here** rather than making `fromBase` throw at the first unit row a user
     * picked — which is the failure mode a table of numbers hides completely.
     */
    @Test
    fun `a transform's arithmetic runs at the engine context and no wider`() {
        val third = UnitTransform.Scale(BigDecimal("3")).fromBase(BigDecimal.ONE)
        assertEquals(
            "1/3 is the one quotient that cannot terminate, so it is the one that shows the context is " +
                "applied: fifteen significant digits and no more, which is C3's whole rule",
            ENGINE_CONTEXT.precision,
            third.precision(),
        )
        assertTrue(
            "and 1/3 is not 0.33333333333333, which is what a truncating or narrower rounding would leave",
            third.approximately(BigDecimal("0.333333333333333")),
        )
    }

    /**
     * **A scale is `x · f` on the way up and `b / f` on the way down, and the factor is base units per
     * unit rather than the other way round.**
     *
     * **The assertions are chosen so the reciprocal factor fails both.** A foot is `0.3048` metres, so
     * one foot is `0.3048` m and one metre is `3.280839895013123…` ft: the same factor read the other way
     * round produces a *number* rather than a compile error, and it is off by a factor of 10.87.
     */
    @Test
    fun `a scale multiplies on the way to the base unit and divides on the way back`() {
        val foot = UnitTransform.Scale(BigDecimal("0.3048"))
        assertExactly("0.3048", foot.toBase(BigDecimal.ONE), "one foot, in metres")
        assertTrue(
            "one metre is 1/0.3048 feet, which is 3.280839895013123 to fifteen significant digits and not " +
                "0.3048 feet — the factor is base units per unit, and reading it the other way round is " +
                "the mistake this direction exists to catch",
            foot.fromBase(BigDecimal.ONE).approximately(BigDecimal("3.280839895013123")),
        )
    }

    /**
     * **The affine direction, which is §4.1's named risk and the roadmap's own top risk for Phase 2.**
     *
     * **Both directions are pinned on a number the wrong order cannot produce.** `0 °F` is the probe
     * because its zero sits at `−459.67 °F`, so the right answer is `459.67 × 5/9 = 255.372222…` K and the
     * wrong order — scale first, then offset — is `0 × 5/9 + 459.67 = 459.67` K. **A round-trip test would
     * also reject that, but it could not say which half was wrong; these say both.**
     */
    @Test
    fun `an affine adds the offset before the scale on the way up`() {
        val fahrenheit = UnitCatalog.categories
            .first { it.id == "temperature" }
            .unit("°F")!!
            .transform

        assertTrue(
            "0 °F is 255.372222222222 K, which is 459.67 × 5/9 — the offset applies to the value BEFORE " +
                "the scale. Applying it after would answer 459.67 K, which is 0 °C and not 0 °F.",
            fahrenheit.toBase(BigDecimal.ZERO).approximately(BigDecimal("255.372222222222")),
        )
        assertTrue(
            "and the same in the other direction: 273.15 K is 32 °F, because 273.15 ÷ 5/9 = 491.67 and " +
                "491.67 - 459.67 = 32. Subtracting the offset before the divide would answer -274.61.",
            fahrenheit.fromBase(BigDecimal("273.15")).approximately(BigDecimal("32")),
        )
    }

    /**
     * **The affine offset is applied after the divide on the way down, and separately from the offset's
     * placement going up.**
     *
     * The two affine assertions above are one function each; this is the *pair*, and the pair is what
     * makes a round trip work: `toBase` then `fromBase` of the same transform must return the value it
     * started with, and with the wrong order in either half it does not.
     */
    @Test
    fun `an affine round-trips through its own base value`() {
        for (unit in UnitCatalog.categories.first { it.id == "temperature" }.units) {
            val affine = unit.transform
            for (probe in listOf("0", "-40", "-273.15", "100", "491.67", "1000.5")) {
                val there = affine.toBase(BigDecimal(probe))
                assertTrue(
                    "${unit.symbol} $probe ° did not survive the trip to kelvin and back",
                    affine.fromBase(there).approximately(BigDecimal(probe)),
                )
            }
        }
    }

    /**
     * **A reciprocal of zero is [ExpressionError.DivisionByZero], in both directions and never an
     * infinity.**
     *
     * **This test was written in Batch 1 as a stand-in, and Batch 4 is the batch it was standing in for.**
     * §12.1 recorded reciprocal-at-zero as *not* a Batch 1 test, because the only reciprocal category was
     * Fuel economy and that was Batch 4 — and the reason this one existed anyway was that it cost nothing
     * and the rule is about the transform rather than about a category. The spec's paragraph says a
     * property cannot be asserted before the thing that has the property exists; **this asserted the
     * transform, which did exist, in Batch 4's stead.** **Now that Fuel economy has shipped, the row is
     * reachable and `UnitTableTest`'s `a zero in the reciprocal row is a DivisionByZero by name` asserts the
     * same rule through `convert` — which is the entry point a screen calls.** Both halves are kept: this one
     * is about the transform and its two directions, and that one is about `Result<Value>` carrying a
     * failure rather than a zero.
     *
     * **`1 km/L` → `L/100km` at a source of `0` is genuinely unbounded** — there is no fuel consumption
     * that produces an infinite distance per litre — and `BigDecimal` cannot hold the infinity `f / 0`
     * would be. So the zero is refused by name, and **the check is on the argument rather than on the
     * result**, which is what keeps it a domain failure instead of an overflow report.
     */
    @Test
    fun `a reciprocal of zero is a division by zero rather than an infinity`() {
        val reciprocal = UnitTransform.Reciprocal(BigDecimal("100"))

        for (zero in listOf(
            "to the base unit" to { reciprocal.toBase(BigDecimal.ZERO) },
            "from the base unit" to { reciprocal.fromBase(BigDecimal.ZERO) },
        )) {
            try {
                zero.second()
                fail("a reciprocal ${zero.first} at zero returned a number, so a screen would draw a 0 " +
                    "where the answer is 'there is none' — C8 says never")
            } catch (thrown: EngineException) {
                assertEquals(
                    "a reciprocal ${zero.first} at zero is DivisionByZero, by name",
                    ExpressionError.DivisionByZero,
                    thrown.error,
                )
            }
        }
    }

    /**
     * **A reciprocal inverts in both directions and is its own inverse.**
     *
     * **This was the property Batch 4's Fuel economy would lean on, pinned two batches early because it is
     * a property of `f / x` rather than of any category**: converting `x` to the reciprocal and back
     * returns `x`, and converting to the reciprocal twice returns `x² / f`. **`f = 100` and `x = 100` is the
     * pair that makes the first one readable**: `100 km/L` is `1 L/100km`, and `1 L/100km` is `100 km/L`.
     *
     * **That pair has a cost this batch made visible, and the sibling test beside it is the answer.**
     * `100 / 100 = 100 / 100`, so this probe **cannot tell `f / x` from `x / f`** — and the reciprocal test
     * immediately after it uses `x = 4` for exactly that reason. **Both are kept: one reads the inversion,
     * the other pins the direction.**
     */
    @Test
    fun `a reciprocal inverts in both directions`() {
        val reciprocal = UnitTransform.Reciprocal(BigDecimal("100"))
        assertExactly("1", reciprocal.toBase(BigDecimal("100")), "100 km/L in L/100km")
        assertExactly("100", reciprocal.fromBase(BigDecimal.ONE), "1 L/100km in km/L")
        assertTrue(
            "and the pair round-trips, because f/x and f/b are the same operation",
            reciprocal.fromBase(reciprocal.toBase(BigDecimal("42.5")))
                .approximately(BigDecimal("42.5")),
        )
    }

    /**
     * **A reciprocal is `f / x` and not `x / f`, on a value where the two readings disagree.**
     *
     * **This is the test the whole shape exists for, and it needs a value chosen against it.** `f = 100`
     * and `x = 100` — the pair the inversion test above uses, because `100 / 100 = 100 / 100 = 1` — is the
     * one value at which the two readings are **indistinguishable**, so a probe of `x = f` could not catch
     * the mistake at all. **`x = 4` is the probe: `100 / 4 = 25` and `4 / 100 = 0.04`.**
     *
     * **The inverted reading produces a number rather than an exception, which is what makes it worth a
     * test.** A reader who "simplifies" `f / x` to `x / f` inverts a whole category — in Fuel economy,
     * ten litres per 100 km would read as a tenth of a kilometre per litre — **while every factor, every
     * round trip and every display digit stays self-consistent**, because a consistently inverted table
     * satisfies every property test in the module. Only an assertion against an independently derived
     * figure catches it, which is rule 5 beside rule 4.
     */
    @Test
    fun `a reciprocal divides by the value and not the other way round`() {
        val reciprocal = UnitTransform.Reciprocal(BigDecimal("100"))

        assertExactly(
            "25",
            reciprocal.toBase(BigDecimal("4")),
            "4 L/100km is 100/4 = 25 km/L — **the factor over the value.** 100 km on 4 L is twenty-five " +
                "kilometres per litre, and a reader who inverts the formula gets 0.04 km/L, which is a " +
                "number rather than an error and is wrong by a factor of 625",
        )
        assertTrue(
            "and the inverted reading is asserted *not* to hold, because 'assert 25, therefore not 0.04' " +
                "is an inference rather than a check if 0.04 were the answer and 25 an accident of some " +
                "other arithmetic",
            !reciprocal.toBase(BigDecimal("4")).approximately(BigDecimal("0.04")),
        )
        assertExactly(
            "25",
            reciprocal.fromBase(BigDecimal("4")),
            "**and the same figure coming down**, because both directions are `f / x` — which is the " +
                "defining property of an inversion, and the reason this transform is not `Scale(1/f)` " +
                "(that would be right going up and wrong coming down, the worst kind of near-miss)",
        )
    }

    /**
     * **Exactly one shipped unit is a [UnitTransform.Reciprocal], it is `L/100km`, and it is in Fuel
     * economy — which is the whole of what Batch 4 changed about this file's claim.**
     *
     * **This test used to read `no shipped unit is reciprocal, because that category is Batch 4`,** and it
     * asserted `everyTransform.none { it is UnitTransform.Reciprocal }`. **That assertion was a statement
     * about a moment**, and the moment arrived: §6.1 puts Fuel economy in Batch 4 and §4.1 gives it the
     * table's only reciprocal, so the assertion became false by design rather than by a defect. **The name
     * and the assertion are both rewritten to state what is now true**, and the rewrite is the point — a
     * test whose name says "not yet" has to be edited the moment it becomes "yet", and this is the batch
     * where that edit happens.
     *
     * **The walk is over every category rather than over Fuel economy, so a *second* reciprocal is caught
     * rather than accommodated.** `L/100km` is reciprocal because the base is `km/L`: **from an `L/100km`
     * base all four of that category's rows would have been reciprocals, and the choice of base is the only
     * reason one is.** So the count below is one by decision rather than by arithmetic, and a future batch
     * that adds another reciprocal would have to say why the decision changed.
     *
     * **The other two shapes are still asserted present, because "no reciprocal" was never the interesting
     * claim — all three shapes being in one table is.** Temperature's affine and the hundred-and-thirty-odd
     * scales are what make this a walk over a sealed hierarchy rather than over a `when` with one arm.
     */
    @Test
    fun `exactly one shipped unit is reciprocal, and it is the litre per 100 kilometres`() {
        val reciprocals = UnitCatalog.categories
            .flatMap { category -> category.units.filter { it.transform is UnitTransform.Reciprocal } }
        assertEquals(
            "the catalog's only reciprocal is L/100km: **the base is km/L precisely so that one row is " +
                "reciprocal rather than four**, because 10 L/100km is 100/10 km/L and the direction of that " +
                "division is not a scale factor. §4.1 specifies `toBase(x, Reciprocal(f)) = f / x` and this " +
                "is the row that uses it",
            listOf("L/100km"),
            reciprocals.map { it.symbol },
        )
        assertEquals(
            "and it lives in Fuel economy, which §6.1 places in the fourth batch and which is the reason " +
                "the id is `fueleconomy` — **a lower-case ASCII slug like every other id in the table**, " +
                "because a stored conversion row keys on it (§9.1's composite key) and a key that is a " +
                "display string is a key that changes when the app is retitled",
            "fueleconomy",
            UnitCatalog.categories.first { it.units.contains(reciprocals.single()) }.id,
        )
        assertTrue(
            "**every other unit in the catalog is a scale, and Temperature is the only affine** — asserted " +
                "from both sides so that the reciprocal being present cannot quietly come at the cost of one " +
                "of the others. All three shapes of §4's sealed hierarchy are now reachable from the table, " +
                "which is what D7 was for. **The affine count is derived rather than written as a number**, " +
                "because §6.2 gives Temperature two affine rows (`°C` and `°F`) and a literal would have to " +
                "be edited by the next batch that changes them",
            reciprocals.size == 1 &&
                everyTransform.count { it is UnitTransform.Scale } ==
                everyTransform.size - reciprocals.size - everyTransform.count { it is UnitTransform.Affine } &&
                everyTransform.any { it is UnitTransform.Affine } &&
                UnitCatalog.categories.filter { it.id != "temperature" }
                    .flatMap { it.units }
                    .all { it.transform is UnitTransform.Scale || it.transform is UnitTransform.Reciprocal },
        )
    }
}