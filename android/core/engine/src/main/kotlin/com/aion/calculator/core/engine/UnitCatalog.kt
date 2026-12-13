package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * Every unit this build knows, as **data**.
 *
 * ## Adding a category is one call in [categories] and nothing else
 *
 * **Cross-phase rule 1 — "data over code for anything enumerable", and this is the file that rule exists
 * for.** The WinForms app this project replaces had six converters 85% duplicated line for line; the
 * entire answer to that is that [categories] is a `List` of data values, [convert] is one function of
 * them, and there is no `if (category == LENGTH)` anywhere in the module. **Adding the twenty-first
 * category is one `UnitCategory(...)` and one line in the list** — no screen, no branch, no new test file,
 * and the seventeen categories of §6.1 are already listed by name in the design spec so the target is not
 * a guess.
 *
 * ## Batch 1 is four of seventeen, and that is a decision about what Batch 1 proves
 *
 * **Length, Temperature, Volume and Angle — 41 units — between them cover every shape the model has:**
 *
 * - **a pure scale with exact decimal factors** (Length: `in` is 0.0254 and every digit is true),
 * - **the only affine category** (Temperature, where the offset is not optional),
 * - **a reciprocal category's sibling** (Volume is all scales; Fuel economy's reciprocals are Batch 4 and
 *   the shape exists in the sealed hierarchy from this commit),
 * - **a category whose factors are all definitional** (Volume: every factor terminates, because 231 in³
 *   and 1728 in³ and 27 ft³ all do),
 * - **and a category with few enough units to prove the layout is not hard-coded to seventeen** (Angle:
 *   six).
 *
 * ## Batch 2 is four more, and they add three things Batch 1 could not
 *
 * **Mass, Area, Time and Data — 48 units — and none of them needed a change outside this file**, which is
 * the batch's real result rather than its headline. What they add to what the model has been proved on:
 *
 * - **a second category whose factors are all the square or the multiple of another category's** (Area:
 *   `ft²` is 0.09290304 because `ft` is 0.3048, and a square of a terminating decimal terminates), which is
 *   the first evidence that the table composes *across* categories rather than merely within one;
 * - **a category with no inexact factor at all** (Mass: the 1959 pound is exact, so the ounce, the stone,
 *   the grain and both tons are exact quotients of it — **§6.4's `10`-for-inexact branch still has exactly
 *   two rows in the whole table, `pc` and `rad`**);
 * - **and a category whose base is chosen for the user rather than for the arithmetic** (Data: the byte,
 *   not the bit, so `bit` is 0.125 and every decimal row is a short figure rather than an eight-digit one).
 *
 * **Every one of the 48 factors terminates, so none of them is added to the six that do not.** **A seventh
 * entry on that list was the signal that a derivation in Batch 2 was wrong, not that the rule had grown a
 * case.**
 *
 * ## Batch 3 is four more, and it is the first batch to grow both lists
 *
 * **Speed, Acceleration, Pressure and Force — 25 units — and none of them needed a change outside this
 * file**, which is again the batch's real result rather than its headline. What they add to what the model
 * has been proved on:
 *
 * - **the first four quotients of exact constants that do not terminate** — `km/h` = 1000/3600, `knot` =
 *   1852/3600, `psi` = lbf/in² and `torr` = 1/760 atm. **So the non-terminating set grows from six to ten
 *   and `UnitTableTest`'s "`the ten non-terminating factors are carried at the engine's own precision`"
 *   is renamed and extended rather than left stale.** **All four are still `exact = true`**: a repeating
 *   rational is an exact rational, so §6.4's `10`-for-inexact branch is still exactly two rows — `pc` and
 *   `rad` — and a third row there would mean one of these four had been derived through π.
 * - **the first unit whose *quantity itself* is undefined without a stated condition** (`mach`: the speed
 *   of sound depends on the medium, the temperature and the altitude), and **the first agreed-but-not-
 *   physical constant** to be marked `exact` — 340.29 is what ICAO declares at 15 °C, which is the same kind
 *   of number as `bar` and `atm` and not a physical constant it happens to equal.
 * - **the first factor built from two *other* categories' rows** (`psi` = Force's `lbf` ÷ Area's `in²`), and
 *   **the first compound dimension in Phase 2** (`poundal` = Mass's `lb` × Length's `ft`). **The first
 *   compounds of the second kind terminate and the first of the first kind does not**, which is the sharpest
 *   illustration in the table of *why* `Unit.exact` is a statement about a definition and not about a
 *   stored digit count.
* - **and the category whose two most interchangeable-looking rows must be asserted to differ**: `mmHg`
     *   (conventional, 133.322387415 Pa) is not `torr` (exactly 1/760 atm, 133.32236842105263… Pa), so an
     *   atmosphere is 760 of the second and 759.999891725611 of the first. **That is the most common pressure
     *   conversion error there is, and no per-row assertion can catch it** — a table that swapped the two rows
     *   would satisfy both of them — so the tests assert the *difference*.
     *
     * ## Batch 4 is five more, and it is the batch the model was modelled for
     *
     * **Energy, Power, Frequency, Fuel economy and Typography — 28 units — and none of them needed a change
     * outside this file**, which is the fourth time that has been the batch's real result rather than its
     * headline. What they add to what the model has been proved on:
     *
     * - **the only [UnitTransform.Reciprocal] in Phase 2, and the first time the sealed hierarchy's third
     *   shape is reachable rather than merely modelled.** Batch 1 added the case with `offset != 0 &&
     *   reciprocal == true` unrepresentable in its favour, and **three batches of pure scales and one affine
     *   proved nothing about it.** Fuel economy's `L/100km` is that case, §11's reciprocal-at-zero rule
     *   becomes reachable for the first time, and **§4.1's `f / x` is asserted rather than specified.**
     * - **a base chosen so that the reciprocal count is one rather than four.** `L/100km` is `km/L`'s
     *   inverse, so wherever the base sits the other is its reciprocal: **from an `L/100km` base all four
     *   rows here would be reciprocals, and from the `km/L` base this table carries exactly one.** That is
     *   the whole argument for the base, and it is an argument about the *count of reciprocals* rather than
     *   about a factor.
     * - **the largest batch's contribution to §6.3's non-terminating list — six rows in one commit**, which
     *   took it from ten to sixteen and **doubled its `exact = true` population**: `BTU/h`, `rpm`, `point`,
     *   `pica`, `mpg (US)` and `mpg (Imp)` all repeat and none of them is defined through π. **`mpg (US)` is
     *   the clearest instance of the `psi` shape in the table** — a mile is exactly 1.609344 km and the US
     *   gallon is exactly 3.785411784 L, both fixed by international agreement, **while the quotient is
     *   `48000/112903` and repeats.** **The number the derivation reaches first is the gallon in litres and
     *   not the factor**, so the row's comment says so in those words.
     * - **the first *terminating* factor past the fourteen-digit precision bound** (`hp (mech)`, seventeen
     *   digits, exact as a **product** of three terminating decimals) — **and therefore the first batch to
     *   need the bound re-scoped rather than raised.** §6.3's bound is about the *short* factors; a product
     *   of terminating decimals terminates however wide it is, exactly as `mph` shows a quotient of two
     *   terminating decimals terminates.
     * - **the first two rows whose names carry a definition rather than a convention in common use**
     *   (`point (1/72 in)`, against the TeX point's 1/72.27 in) — **and the roadmap's own example of the
     *   naming rule**, so the category that exists to disambiguate one word is the one §6.5's rule was
     *   written about.
     * - **and the second symbol carried by two categories** (`mm` is Length's millimetre and Typography's
     *   base), which is §5.1's value-keyed lookup paying off for the second time after `g`.
     *
     * ## Every factor's derivation is written beside it, and that is cross-phase rule 5
 *
 * **Rule 5 is "every formula is asserted against a known value, and the assertion's derivation is written
 * down next to it".** It exists because of the `acosh` episode in Phase 1 — a formula 50× wrong that still
 * looked right on screen — and it is the reason a *number* in this file is never the only thing beside it.
 * A reader who suspects a factor is wrong can check it against its definition here without running
 * anything.
 *
 * ## §6.3's precision rule, applied row by row
 *
* - **A terminating factor is stored exactly.** `0.3048` is four digits and every one of them is true.
     * - **A non-terminating factor carries at least [ENGINE_CONTEXT]'s fifteen significant digits** — this
     *   file's sixteen non-terminating rows run from fifteen (`°F`, `°R`) to seventeen — so the table is never
     *   the thing that limits precision. **`5/9` written as `0.5555555555556` would be the defect**: a
     *   thirteen-digit factor silently caps the answer below the context the whole engine is built on.
     * - **A factor may be wide *and* terminating, and §6.3's fourteen-digit bound is therefore about the
     *   short rows.** `hp (mech)` is `550 × 0.3048 × 4.4482216152605 = 745.69987158227022 W` — seventeen
     *   significant digits, every one of them true, **because a product of terminating decimals terminates
     *   however wide the result is**, the same asymmetry `mph` shows in the other direction.
 *
 * ## One deliberate departure from the design spec's table, and why
 *
 * **The spec prints `rad` with the factor `0.017453292519943295` and derives it as `π/180`. Both are
 * correct, and together they cannot both be right for a category whose base is the degree.** `π/180` is
 * *degrees per radian's inverse*: it is the number you multiply a **degree** by to get **radians**. With
 * `toBase(x, Scale(f)) = x · f` and the base declared as `°`, a radian's factor has to be **degrees per
 * radian**, which is `180/π = 57.29577951308232…`, and the spec's own pinned assertion — "`1 rad` within
 * tolerance of `57.29577951 °`" — says so in its own words, as does its own reason for choosing the degree
 * as the base ("exactly one of six factors is inexact", which is only true when `rad` is the division).
 *
 * **So this table stores `57.295779513082321` and the table's `Angle` tests pin the spec's figure.** The
 * alternative was a converter that answered `1 rad = 0.017453292519943295 °`, which is wrong by a factor
 * of 32.7 and would have failed the spec's own pinned test.
 *
 * **Batch 2 departs from the spec's table nowhere in the factors, and departs from its *names* twice**, both
 * recorded at the rows: the roadmap wrote `KB` where the SI symbol is `kB`, and the roadmap listed the
 * decimal and binary multiples without stating the multiplier, so every Data name carries it. **Every other
 * factor in all eight categories is the spec's literal verbatim.**
 *
* **Batch 3 departs from the spec's table nowhere in the factors either, and departs from its *names* three
     * times**, recorded at the rows and in §6.5.1: **`mach` carries its convention** (`mach (ICAO sea level,
     * 15 °C)`, because 343 and 331 are the other two figures in common use); **`mmHg` and `inHg` say
     * `(conventional)` while `torr` does not**, because the first two are agreed values and the third is a
     * definition — and the two are *not the same unit*; and **Acceleration's `g` is the standard gravity, which
     * is the second `g` in the table** and is left unrenamed because the alias is what [UnitCategory.id]
     * disambiguates. **All twenty-five of Batch 3's factors are the brief's literals verbatim**, each one
     * transcribed after independent verification rather than re-derived.
     *
     * **Batch 4 is the one batch that departs from its brief in a *factor*, and the departure is recorded
     * here, at the two rows, and in §6.5.3 rather than anywhere it could be mistaken for a typo.** The brief
     * gave `mpg (US)` the factor `3.785411784` and `mpg (Imp)` the factor `4.54609`, marked both "exact ✔",
     * and added that they are "the same constant Volume's `gal (US)` uses". **The *constant* is right and the
     * *factor* is wrong, and the difference is dimensional rather than numerical: 3.785411784 is the US
     * gallon in litres and 4.54609 is the Imperial gallon in litres, while the factors this table needs are
     * kilometres per litre per mile per gallon** — so 1.609344 km ÷ 3.785411784 L = **0.425143707430272…
     * km/L**, not 3.785. **Printing the gallon would say one mile per gallon is 3.785 km/L rather than
     * 0.425, wrong by a factor of 8.9, and would round-trip perfectly** — a consistently wrong factor
     * satisfies every property test in the module, which is the whole of rule 4's half-truth and the reason
     * rule 5 sits beside it. The brief's own expected conversion for the batch said `10 km/L` → `33.333…`
     * mpg (US), which is inconsistent with its own factor as well (it would be 2.642); the true figure is
     * **23.5214583333333 mpg (US)**.
     *
     * **The correction's visible cost is the shape of two lists rather than the meaning of a number**: the
     * correct factors do not terminate, so `mpg (US)` and `mpg (Imp)` **join** §6.3's non-terminating list and
     * take it from fourteen rows to sixteen — **which is why this file's factors were verified by exact
     * rational arithmetic rather than by arithmetic with a double anywhere in it.**
     *
     * **Every other factor in all seventeen categories is a brief literal verbatim.** The four departures
     * Batch 4 makes from the brief are in its *names*: **`cal` is `calorie (thermochemical)`**, `BTU` and
     * `BTU/h` are `(IT)`, `hp (mech)` and `hp (metric)` say which horse in both symbol and name, and
     * **`point` and `pica` carry their definitions** (`point (1/72 in)`, `pica (1/6 in)`) — the same rule
     * that put `mach (ICAO sea level, 15 °C)` and `mmHg (conventional)` where they are.
     */
object UnitCatalog {

    // ---------------------------------------------------------------------------------------------------
    // Length — base `m`. 17 units.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Length, base the metre, seventeen units spanning nanometre to parsec.**
     *
     * **The base is the metre rather than the foot or the inch because the metre is the one of the three
     * that the international system defines**, and every other factor in the category is derived from
     * something the metre was itself defined against. `in` is defined as exactly 2.54 cm — and 2.54 is
     * exact by international agreement, which is why `in` is `exact` and not merely "close enough".
     */
    private val LENGTH = UnitCategory(
        id = "length",
        name = "Length",
        baseSymbol = "m",
        units = listOf(
            // 10^-9 m. Exact: the nanometre is a decimal prefix on the metre and nothing else.
            Unit.of("nm", "nanometre", UnitTransform.Scale(BigDecimal("0.000000001")), exact = true),
            // 10^-6 m. Exact, same reason. `µ` is MICRO SIGN U+00B5, not GREEK SMALL LETTER MU — see the
            // KDoc on `ANGLES`' arcminute for why the ASCII-adjacent sign is the one a user expects.
            Unit.of("µm", "micrometre", UnitTransform.Scale(BigDecimal("0.000001")), exact = true),
            // 10^-3 m. Exact.
            Unit.of("mm", "millimetre", UnitTransform.Scale(BigDecimal("0.001")), exact = true),
            // 10^-2 m. Exact.
            Unit.of("cm", "centimetre", UnitTransform.Scale(BigDecimal("0.01")), exact = true),
            // The base unit itself: one metre is one metre. Stored as `Scale(1)` rather than special-cased,
            // because §6.1's rule is that the base is a row like any other.
            Unit.of("m", "metre", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // 10^3 m. Exact.
            Unit.of("km", "kilometre", UnitTransform.Scale(BigDecimal("1000")), exact = true),
            // **The inch is defined as exactly 2.54 cm**, by international agreement (1959), and 2.54 cm
            // is exactly 0.0254 m. Every digit is true and the factor terminates.
            Unit.of("in", "inch", UnitTransform.Scale(BigDecimal("0.0254")), exact = true),
            // **The foot is 0.3048 m exactly** — that is its 1959 definition too, and it is the same
            // number as 12 × 0.0254. §12.1 pins `1 ft = 0.3048 m` *exactly*, and it can, because both
            // sides terminate and the multiplication is exact at fifteen significant digits.
            Unit.of("ft", "foot", UnitTransform.Scale(BigDecimal("0.3048")), exact = true),
            // 3 ft = 3 × 0.3048 = 0.9144 m. Exact.
            Unit.of("yd", "yard", UnitTransform.Scale(BigDecimal("0.9144")), exact = true),
            // 5280 ft = 5280 × 0.3048 = 1609.344 m. Exact. §12.1 pins `1 mi = 1609.344 m` exactly.
            Unit.of("mi", "mile", UnitTransform.Scale(BigDecimal("1609.344")), exact = true),
            // **1852 m by international agreement** — a fixed number of metres rather than a derived one,
            // which is why it is `exact` and why it is *not* one hour's arc at the equator any more.
            Unit.of("nmi", "nautical mile", UnitTransform.Scale(BigDecimal("1852")), exact = true),
            // 1/1000 in = 0.001 × 0.0254 = 0.0000254 m. Exact. Also a NATO thickness unit, which is the
            // only reason anybody converts into it.
            Unit.of("mil", "mil", UnitTransform.Scale(BigDecimal("0.0000254")), exact = true),
            // 6 ft = 6 × 0.3048 = 1.8288 m. Exact, and the fathom is still used to measure depth at sea.
            Unit.of("fathom", "fathom", UnitTransform.Scale(BigDecimal("1.8288")), exact = true),
            // 660 ft = 201.168 m. Exact. Survives here only because "every category ships a complete
            // unit set" is a rule and a furlong is part of it.
            Unit.of("furlong", "furlong", UnitTransform.Scale(BigDecimal("201.168")), exact = true),
            // **149 597 870 700 m exactly** since IAU 2012 Resolution B2, which *defined* it rather than
            // measuring it — the reason this factor is exact is a decision made in 2012.
            Unit.of("AU", "astronomical unit", UnitTransform.Scale(BigDecimal("149597870700")), exact = true),
            // **c × Julian year, and both are exact**: c = 299792458 m/s since the 1983 redefinition of the
            // metre, and a Julian year is exactly 365.25 × 86400 = 31557600 s. Their product is
            // 299792458 × 31557600 = 9 460 730 472 580 800 m, exactly, with no digits dropped.
            Unit.of("ly", "light-year", UnitTransform.Scale(BigDecimal("9460730472580800")), exact = true),
            // **pc = AU × 648000/π, and π is irrational — so it does not terminate and no finite number of
            // digits would be exact.** This is the only inexact factor in Length and the reason `exact` is
            // a field rather than a comment. Seventeen significant digits of 180/π × AU per radian, held at
            // or above ENGINE_CONTEXT's fifteen so the table is not the thing limiting precision.
            Unit.of(
                "pc",
                "parsec",
                UnitTransform.Scale(BigDecimal("3.0856775814913673E16")),
                exact = false,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Temperature — base `K`. 4 units. The only affine category in Phase 2.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Temperature, base the kelvin, four units — and the only affine category in the whole of Phase 2.**
     *
     * **The base is the kelvin because it is the only unit in the category whose zero is a physical
     * constant**: absolute zero. Every other temperature unit's zero is a number somebody chose, which is
     * the whole reason they are [UnitTransform.Affine] and it is why this category is the one that will
     * find an arithmetic mistake.
     */
    private val TEMPERATURE = UnitCategory(
        id = "temperature",
        name = "Temperature",
        baseSymbol = "K",
        units = listOf(
            // The base: one kelvin is one kelvin. A `Scale`, not an `Affine` with a zero offset — see
            // `UnitTransform`'s KDoc for why that distinction is the argument for the sealed form.
            Unit.of("K", "kelvin", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **Celsius's zero is 273.15 K, defined exactly** (the triple point of water, offset by the
            // kelvin's own 1/273.16 of a degree). Its scale is 1, so the factor is 1 and only the offset
            // moves: (x + 273.15) × 1.
            Unit.of(
                "°C",
                "degree Celsius",
                UnitTransform.Affine(BigDecimal.ONE, BigDecimal("273.15")),
                exact = true,
            ),
            // **Fahrenheit's scale is exactly 5/9 by the definition that 180 °F spans 100 °C** — and 5/9
            // does not terminate, so the stored factor is 5/9 at fifteen significant digits: *exact
            // definition, inexact storage*, and the clean example of what `Unit.exact` does and does not
            // claim. The offset is 491.67 − 32 = 459.67, where 491.67 = 273.15 × 9/5 is exact.
            Unit.of(
                "°F",
                "degree Fahrenheit",
                UnitTransform.Affine(BigDecimal("0.555555555555556"), BigDecimal("459.67")),
                exact = true,
            ),
            // **Rankine's zero is absolute zero, so its offset is genuinely zero and it is honestly a
            // `Scale`** rather than an `Affine` whose offset happens to be 0. Its factor is the same 5/9 as
            // Fahrenheit's scale — Rankine *is* Fahrenheit measured from absolute zero.
            Unit.of(
                "°R",
                "degree Rankine",
                UnitTransform.Scale(BigDecimal("0.555555555555556")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Volume — base `L`. 14 units. US-only by D8.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Volume, base the litre, fourteen units — and US-only, which is decision D8.**
     *
     * **The gallon is the one unit in the whole of Phase 2 the old WinForms app got wrong**, and it got
     * it wrong twice: the factor was truncated to `3.78541` and it was unlabelled as to US or Imperial.
     * D8 removes the second failure by removing the ambiguity — `gal (US)` is the *only* gallon here, and
     * `tsp (US)`, `tbsp (US)`, `floz (US)`, `cup (US)`, `pint (US)` and `quart (US)` all carry the same
     * explicit marker. **An Imperial user is served a wrong answer rather than a right one, and the cost
     * is stated rather than hidden**: the alternative is two gallons in one table with nothing on screen
     * saying which one a user meant, which is the defect D8 exists to stop.
     *
     * **`fuel economy` keeps `mpg (UK)` and that is D10**, a consistency question rather than a duplicate:
     * US-only was chosen for units whose label was *absent*, and both mpg labels are explicit.
     *
     * **Every factor below terminates exactly**, which is not typical of conversion tables and is a
     * consequence of the base being the litre: the US gallon is defined as exactly 231 cubic inches, and
     * 231 × 0.016387064 is a terminating product. The WinForms truncation was a choice; this is not.
     */
    private val VOLUME = UnitCategory(
        id = "volume",
        name = "Volume",
        baseSymbol = "L",
        units = listOf(
            // 10^-3 L. Exact.
            Unit.of("mL", "millilitre", UnitTransform.Scale(BigDecimal("0.001")), exact = true),
            // The base unit itself. Stored as `Scale(1)`, like every base in this table.
            Unit.of("L", "litre", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // 1 m³ = 1000 L, because the metre and the litre are defined in terms of each other through
            // the cubic decimetre. Exact.
            Unit.of("m³", "cubic metre", UnitTransform.Scale(BigDecimal("1000")), exact = true),
            // 1 cm³ = 0.001 L, the other end of the same identity. Exact — and the same factor as `mL`,
            // which is correct: a cubic centimetre *is* a millilitre, and both rows are here because
            // "every category ships a complete unit set" means a user can type either.
            Unit.of("cm³", "cubic centimetre", UnitTransform.Scale(BigDecimal("0.001")), exact = true),
            // **1 in³ = 0.0254³ = 0.016387064 m³ exactly**, because 0.0254 is exact and a cube of a
            // terminating decimal terminates. This is the factor the whole category is derived from: 231
            // of these is the US gallon.
            Unit.of("in³", "cubic inch", UnitTransform.Scale(BigDecimal("0.016387064")), exact = true),
            // 1728 in³ = 28.316846592 L. Exact, and 1728 is 12³ — a foot is twelve inches on each axis.
            Unit.of("ft³", "cubic foot", UnitTransform.Scale(BigDecimal("28.316846592")), exact = true),
            // 27 ft³ = 27 × 28.316846592 = 764.554857984 L. Exact, and 27 is 3³.
            Unit.of("yd³", "cubic yard", UnitTransform.Scale(BigDecimal("764.554857984")), exact = true),
            // **floz/6**, and a US teaspoon is one-sixth of a US fluid ounce: 0.0295735295625 / 6 =
            // 0.00492892159375. Exact at every step.
            Unit.of(
                "tsp (US)",
                "teaspoon (US)",
                UnitTransform.Scale(BigDecimal("0.00492892159375")),
                exact = true,
            ),
            // **floz/2** = 0.0295735295625 / 2 = 0.01478676478125. Exact.
            Unit.of(
                "tbsp (US)",
                "tablespoon (US)",
                UnitTransform.Scale(BigDecimal("0.01478676478125")),
                exact = true,
            ),
            // **floz = gal/128**, because the US gallon is 128 US fluid ounces. And
            // 3.785411784 / 128 = 0.0295735295625 exactly, because both operands terminate and the
            // division does not need to round.
            Unit.of(
                "floz (US)",
                "fluid ounce (US)",
                UnitTransform.Scale(BigDecimal("0.0295735295625")),
                exact = true,
            ),
            // 8 floz. 8 × 0.0295735295625 = 0.2365882365. Exact.
            Unit.of(
                "cup (US)",
                "cup (US)",
                UnitTransform.Scale(BigDecimal("0.2365882365")),
                exact = true,
            ),
            // 16 floz (two cups). 16 × 0.0295735295625 = 0.473176473. Exact.
            Unit.of(
                "pint (US)",
                "pint (US)",
                UnitTransform.Scale(BigDecimal("0.473176473")),
                exact = true,
            ),
            // 32 floz (two pints, four cups). 32 × 0.0295735295625 = 0.946352946. Exact.
            Unit.of(
                "quart (US)",
                "quart (US)",
                UnitTransform.Scale(BigDecimal("0.946352946")),
                exact = true,
            ),
            // **231 in³ = 231 × 0.016387064 = 3.785411784 L exactly**, by the definition of the US liquid
            // gallon. §12.1 pins both halves of that: `1 gal (US) = 231 in³` and
            // `1 gal (US) = 3.785411784 L`. The truncated `3.78541` of the WinForms app is the number this
            // row exists to replace, and a truncation is not a rounding — it loses four digits outright.
            Unit.of(
                "gal (US)",
                "gallon (US)",
                UnitTransform.Scale(BigDecimal("3.785411784")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Angle — base `°`. 6 units. The smallest category, on purpose.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Angle, base the degree, six units — and the smallest category in Phase 2, on purpose.**
     *
     * **Six exists in Batch 1 to prove nothing in the layout assumes seventeen rows.** A `LazyColumn`
     * scrolls at six and at seventeen, but a layout that computes `17 × 48dp` as a fixed height does not,
     * and the category that catches that is the small one. §7.4's list is a `weight(1f)` `LazyColumn`
     * precisely so that Angle and Length are the same code.
     *
     * **The base is the degree rather than the radian, and the reason is about where the inaccuracy
     * lands** (§6.2: "so that exactly one of six factors is inexact; the reverse choice makes the
     * inaccuracy sit in five of six"). With the degree as the base, `°` is `Scale(1)`, `grad` is `Scale(
     * 0.9)` and `turn` is `Scale(360)` — all exact, all terminating — and only `rad` is a division. **With
     * the radian as the base every one of `° ′ ″ grad turn` would be a multiple of π and all five would be
     * inexact**, so the rounding error would be in every factor rather than in one.
     */
    private val ANGLE = UnitCategory(
        id = "angle",
        name = "Angle",
        baseSymbol = "°",
        units = listOf(
            // The base: one degree is one degree, by definition of the degree as 1/360 of a turn.
            Unit.of("°", "degree", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **1/60 degree**, because an arcminute is an arcsecond of arcseconds — sixty of them to the
            // degree. 1/60 does not terminate, so the storage is inexact while the *definition* (1/60) is
            // exact: this is the second row in this file where the two facts come apart.
            Unit.of(
                "′",
                "arcminute",
                UnitTransform.Scale(BigDecimal("0.016666666666666666")),
                exact = true,
            ),
            // **1/3600 degree**, and 1/3600 = (1/60)² — sixty arcminutes to the degree, sixty arcseconds
            // to the arcminute. Also non-terminating, also exact in definition, so the same pairing as `′`.
            Unit.of(
                "″",
                "arcsecond",
                UnitTransform.Scale(BigDecimal("0.0002777777777777778")),
                exact = true,
            ),
            // **0.9° by definition**: a right angle is 100 gradians, and a right angle is 90°, so
            // 90/100 = 0.9. Exact, and it terminates — the only reason to prefer degrees over gradians as
            // a base that `rad` alone would not give.
            Unit.of("grad", "gradian", UnitTransform.Scale(BigDecimal("0.9")), exact = true),
            // **360°, by the definition of a turn** as a complete revolution. Exact.
            Unit.of("turn", "turn", UnitTransform.Scale(BigDecimal("360")), exact = true),
            // **180/π degrees per radian**, because a radian is 180/π of a degree and π is irrational —
            // so it does not terminate and this is the one genuinely inexact factor in the category.
            //
            // **The design spec prints `0.017453292519943295` for this row and derives it as `π/180`.** That
            // number is correct, and with `toBase(x, Scale(f)) = x · f` over a category whose base is the
            // degree, it is the factor for the *other* direction: it converts degrees into radians. The
            // spec's own derivation reason — "exactly one of six factors is inexact" — only holds with
            // `180/π`, and its own pinned assertion in §12.1 is "`1 rad` within tolerance of `57.29577951 °`",
            // which is the same fact stated as a number. Seventeen significant digits are stored, one above
            // [ENGINE_CONTEXT]'s fifteen, and `AngleTest` pins the spec's figure to its own ten digits.
            Unit.of(
                "rad",
                "radian",
                UnitTransform.Scale(BigDecimal("57.295779513082321")),
                exact = false,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Mass — base `kg`. 11 units. Both tons stay, labelled.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Mass, base the kilogram, eleven units — and three different things in it are called a ton, which
     * is the reason the category exists.**
     *
     * **The SI tonne `t` is 1000 kg, the US short ton is 2000 lb, and the Imperial long ton is 2240 lb.**
     * A converter offering a row called plain `ton` answers 907 kg to a user who meant 1000 — wrong by ten
     * per cent, with nothing on screen to say which was meant, **which is the defect D8 exists to stop,
     * reached from the other side.** D8 removed the Imperial *volume* units because their labels were
     * *absent*; here every label is present, so **D10's reasoning applies instead and both tons stay.**
     * `ton (US)` and `ton (Imp)` say which one on the row the user reads, and `t` is never called a ton.
     *
     * **Every Imperial factor in this category terminates because of one constant.** The pound is exactly
     * 0.45359237 kg by international agreement of 1959, so the ounce, the stone, the grain and both tons
     * are exact quotients of terminating decimals — **which is why this is the first category in Phase 2
     * with no inexact factor at all**, and why §6.3's precision bound has nothing to say about it.
     *
     * **`st` is the ISO symbol for stone and there is no `stone` row**, which is D3: the roadmap listed one
     * unit twice under two spellings, and "85% duplicated" begins with exactly that.
     */
    private val MASS = UnitCategory(
        id = "mass",
        name = "Mass",
        baseSymbol = "kg",
        units = listOf(
            // 10^-6 kg. Exact, a decimal prefix on the metre-derived kilogram and nothing else.
            Unit.of("mg", "milligram", UnitTransform.Scale(BigDecimal("0.000001")), exact = true),
            // 10^-3 kg. Exact, same reason.
            Unit.of("g", "gram", UnitTransform.Scale(BigDecimal("0.001")), exact = true),
            // The base: one kilogram is one kilogram. `Scale(1)` like every base in this table, which is
            // why `m` is a row and so is `kg` and `g` and `mg` beside it.
            Unit.of("kg", "kilogram", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **1000 kg, and NOT either ton.** The tonne is the SI unit and it is a thousand kilograms;
            // 907.18474 and 1016.0469088 are the two tons further down this same list. A table that
            // answered 907 for a tonne would be out by 10%, so the name says tonne and the symbol is the
            // SI one.
            Unit.of("t", "tonne", UnitTransform.Scale(BigDecimal("1000")), exact = true),
            // **lb / 7000 = 0.45359237 / 7000 = 0.00006479891 kg.** A grain is a printing and pharmacy unit
            // and it is where the troy/poundweight confusion lives; this is the avoirdupois grain, 64.79891
            // mg, and it terminates because the pound does.
            Unit.of("gr", "grain", UnitTransform.Scale(BigDecimal("0.00006479891")), exact = true),
            // **200 mg by definition**, and 200 mg is 0.0002 kg. The name says *metric* on purpose: the
            // non-metric carat is 0.2 g and is not this row, and "carat" without the qualifier is the kind
            // of ambiguity D8 was written about.
            Unit.of("carat", "carat (metric)", UnitTransform.Scale(BigDecimal("0.0002")), exact = true),
            // **lb / 16**, because the avoirdupois ounce is one sixteenth of the pound:
            // 0.45359237 / 16 = 0.028349523125. Exact. **This is not the troy ounce**, which is not a
            // sixteenth of anything here.
            Unit.of("oz", "ounce", UnitTransform.Scale(BigDecimal("0.028349523125")), exact = true),
            // **0.45359237 kg exactly, by international agreement** — the 1959 redefinition of the pound,
            // and the constant every other Imperial row in this category is derived from. §12.1's pin for it
            // is `1 lb = 0.45359237 kg` and it can be an equality, because both sides terminate.
            Unit.of("lb", "pound", UnitTransform.Scale(BigDecimal("0.45359237")), exact = true),
            // **14 lb = 14 × 0.45359237 = 6.35029318**, because a stone is fourteen pounds. Exact, and it
            // is still the unit a UK body weight is written in.
            Unit.of("st", "stone", UnitTransform.Scale(BigDecimal("6.35029318")), exact = true),
            // **2000 lb = 2000 × 0.45359237 = 907.18474.** The US short ton. **It stays, labelled**, and
            // D10's reasoning is why: D8 dropped Imperial *volume* because those labels were absent, and
            // this one is not — the row says `(US)` in the symbol the picker draws.
            Unit.of(
                "ton (US)",
                "short ton",
                UnitTransform.Scale(BigDecimal("907.18474")),
                exact = true,
            ),
            // **2240 lb = 2240 × 0.45359237 = 1016.0469088.** The Imperial long ton, and it stays for the
            // same reason as the row above. Kept beside `ton (US)` rather than below the SI tonne so the
            // two that are actually confused with each other are adjacent.
            Unit.of(
                "ton (Imp)",
                "long ton",
                UnitTransform.Scale(BigDecimal("1016.0469088")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Area — base `m²`. 12 units. Every Imperial factor here is a Length factor squared.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Area, base the square metre, twelve units — and every Imperial row in it is the square of a factor
     * Length already holds.**
     *
     * **A square of a terminating decimal terminates**, so `in²`, `ft²`, `yd²` and `mi²` are exact for the
     * same reason their linear counterparts are: 0.0254² = 0.00064516 with no digit lost, and 1609.344² =
     * 2589988.110336 with none either. **There is no separate Imperial definition of a foot to square**,
     * which is why a square-metre base needs no second derivation for any of them — and why the two
     * categories agree by construction rather than by anyone having checked twice.
     *
     * **`barn` is the one row here that is not about a length anyone can hold**: 10⁻²⁸ m², the cross section
     * nuclear physics measures in. It is in the table because "every category ships a complete unit set"
     * means a user can type one, and **it is the only factor in this category written in exponent form
     * rather than digit by digit** — which is also why it is the row that would look wrong if the
     * exponent were dropped.
     *
     * **`a` and `ha` are the pair a reader gets wrong, and the KDoc beside `ha` says so in those words**:
     * a hectare is a hundred ares and not the are squared, and the fact that both factors happen to be
     * powers of ten is a property of the prefix rather than a definition.
     */
    private val AREA = UnitCategory(
        id = "area",
        name = "Area",
        baseSymbol = "m²",
        units = listOf(
            // 10^-28 m². Exact, and the only exponent-form factor in the category: the barn is a cross
            // section, and 10^-28 m² is the only way anyone writes it.
            Unit.of("barn", "barn", UnitTransform.Scale(BigDecimal("1E-28")), exact = true),
            // 10^-6 m². Exact — a decimal prefix squared, and the same number as Length's nanometre.
            Unit.of(
                "mm²",
                "square millimetre",
                UnitTransform.Scale(BigDecimal("0.000001")),
                exact = true,
            ),
            // 10^-4 m². Exact, and **not** the same number as the millimetre's: this is where "it is just
            // the prefix squared" has to be read carefully rather than assumed.
            Unit.of(
                "cm²",
                "square centimetre",
                UnitTransform.Scale(BigDecimal("0.0001")),
                exact = true,
            ),
            // The base: one square metre is one square metre. `Scale(1)` like every base in this table —
            // **and note the symbol carries U+00B2, which Space-Gome's `cmap` holds**, so unlike `µ` and
            // `′` it needs no fallback face at all.
            Unit.of("m²", "square metre", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **0.0254² = 6.4516 cm² = 0.00064516 m², exactly**, because the inch is exactly 0.0254 m. The
            // square of a terminating decimal terminates, so no digit is dropped here that was not already
            // dropped nowhere.
            Unit.of(
                "in²",
                "square inch",
                UnitTransform.Scale(BigDecimal("0.00064516")),
                exact = true,
            ),
            // 0.3048² = 0.09290304. Exact, and the Length foot's own factor squared — which is the whole
            // derivation, and it is available because the foot is exact.
            Unit.of("ft²", "square foot", UnitTransform.Scale(BigDecimal("0.09290304")), exact = true),
            // 0.9144² = 0.83612736. Exact, same reason.
            Unit.of("yd²", "square yard", UnitTransform.Scale(BigDecimal("0.83612736")), exact = true),
            // **100 m² by definition.** The are is a whole unit of land area and it is still on French and
            // German land registers; it is also the number that makes the hectare's factor below look like
            // a typo until you read the next row.
            Unit.of("a", "are", UnitTransform.Scale(BigDecimal("100")), exact = true),
            // **10 000 m² by definition, and it is a hundred ares rather than the are squared.** Both
            // factors are powers of ten — 100² and 100 — so the two are *one square apart in factor*, which
            // is the relationship a reader will assume and then get wrong. It is true by the prefix
            // (hecto = hundred, deca = ten) and not by any definition of area.
            Unit.of("ha", "hectare", UnitTransform.Scale(BigDecimal("10000")), exact = true),
            // 10^6 m². Exact.
            Unit.of(
                "km²",
                "square kilometre",
                UnitTransform.Scale(BigDecimal("1000000")),
                exact = true,
            ),
            // **43 560 ft²**, which is 66 × 660 — the surveyor's chain and furlock, and that is where the
            // figure comes from rather than from any metre. 43560 × 0.09290304 = 4046.8564224 exactly,
            // because both ends terminate. The imperial acre, and the road-marked acre of the US is the
            // same number.
            Unit.of("acre", "acre", UnitTransform.Scale(BigDecimal("4046.8564224")), exact = true),
            // **1609.344² = 2589988.110336**, the Length mile squared — 5280 feet on each axis. Exact for
            // the same reason `ft³` is in Volume: a square of a terminating decimal terminates.
            Unit.of(
                "mi²",
                "square mile",
                UnitTransform.Scale(BigDecimal("2589988.110336")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Time — base `s`. 14 units. Two names here carry a convention rather than a prefix.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Time, base the second, fourteen units — and the two rows whose names carry a convention instead of
     * a prefix are the reason this category is written the way it is.**
     *
     * **`mo` is thirty days and `yr` is the Julian year of 365.25 days, and both names say so.** A
     * calendar month is not a fixed number of seconds — it is 28, 29, 30 or 31 depending on the month and
     * the year — so the alternative to a stated convention is a unit whose factor is a lie. **A year is no
     * better**: 365, 365.25 and 365.2425 are each defensible, each is what some standard says, and each
     * differs from the others by up to three days a year. **So the table names the convention and does not
     * pretend a calendar month is a number of seconds.** Anything needing real calendar arithmetic is
     * Phase 5's date category, and this is not it.
     *
     * **31 557 600 s is the same figure Length's light-year is built from, and the two agree by
     * construction rather than by coincidence.** `ly` is defined as `c × one Julian year`, so the Julian
     * year is a length in seconds as well as a duration — **the `yr` row here and the `ly` row there are
     * the same constant, and that is worth one sentence in a table where a reader would otherwise assume
     * the agreement was luck.**
     */
    private val TIME = UnitCategory(
        id = "time",
        name = "Time",
        baseSymbol = "s",
        units = listOf(
            // 10^-9 s. Exact, a decimal prefix and nothing else.
            Unit.of("ns", "nanosecond", UnitTransform.Scale(BigDecimal("0.000000001")), exact = true),
            // 10^-6 s. Exact — and `µ` is MICRO SIGN U+00B5 and not GREEK SMALL LETTER MU, the same
            // spelling Length's `µm` uses and for the same reason.
            Unit.of("µs", "microsecond", UnitTransform.Scale(BigDecimal("0.000001")), exact = true),
            // 10^-3 s. Exact.
            Unit.of("ms", "millisecond", UnitTransform.Scale(BigDecimal("0.001")), exact = true),
            // The base: one second is one second. `Scale(1)` like every base in this table, and the SI
            // second is the one unit in the category with a physical definition of its own.
            Unit.of("s", "second", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // 60 s, and the name says sixty rather than "a minute" because a minute is the one nobody
            // disagrees about.
            Unit.of("min", "minute", UnitTransform.Scale(BigDecimal("60")), exact = true),
            // 60 min = 3600 s. Exact. The symbol is the bare `h` rather than `hr` because that is the SI
            // one, and it is a symbol the picker shows beside the name anyway.
            Unit.of("h", "hour", UnitTransform.Scale(BigDecimal("3600")), exact = true),
            // 24 h = 86400 s. Exact — **and a day here is a solar day by definition, not a calendar date**,
            // for the same reason `mo` is thirty of them.
            Unit.of("d", "day", UnitTransform.Scale(BigDecimal("86400")), exact = true),
            // 7 d = 7 × 86400 = 604800 s. Exact.
            Unit.of("wk", "week", UnitTransform.Scale(BigDecimal("604800")), exact = true),
            // **14 d = 14 × 86400 = 1209600**, which is the word. Present because "every category ships a
            // complete unit set" and a fortnight is a real unit people pay for things in.
            Unit.of(
                "fortnight",
                "fortnight",
                UnitTransform.Scale(BigDecimal("1209600")),
                exact = true,
            ),
            // **30 days, and the name says `30 d` because that is what it is.** 30 × 86400 = 2592000 s. A
            // calendar month is 28, 29, 30 or 31 days and needs a date to be a month at all, so this row is
            // the *thirty-day* month and not "a month" — which is also the roadmap's own wording, and the
            // reason this factor is defensible while a bare `month` would not be.
            Unit.of("mo", "month (30 d)", UnitTransform.Scale(BigDecimal("2592000")), exact = true),
            // **365.25 days = 31 557 600 s, the Julian year** — and the name carries the convention
            // because 365 and 365.2425 are both defensible and both wrong here. **This is the same constant
            // Length's `ly` is built from**: c × one Julian year is a light-year, so the two categories
            // agree by construction rather than by two people having checked.
            Unit.of("yr", "year (Julian, 365.25 d)", UnitTransform.Scale(BigDecimal("31557600")), exact = true),
            // 10 Julian years. Exact, and **not** ten calendar years, for the same reason `yr` is not one.
            Unit.of(
                "decade",
                "decade",
                UnitTransform.Scale(BigDecimal("315576000")),
                exact = true,
            ),
            // 100 Julian years. Exact.
            Unit.of(
                "century",
                "century",
                UnitTransform.Scale(BigDecimal("3155760000")),
                exact = true,
            ),
            // 1000 Julian years. Exact. The table stops here rather than inventing a megannum.
            Unit.of(
                "millennium",
                "millennium",
                UnitTransform.Scale(BigDecimal("31557600000")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Data — base `B`. 11 units. Decimal and binary interleaved, because that adjacency is the category.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Data, base the byte, eleven units — and the *order* of the rows is half the argument.**
     *
     * **`kB` sits directly above `KiB`, `MB` above `MiB`, and so on down the category**, because the
     * 1000-versus-1024 distinction is the entire reason this category exists and **side-by-side rows are
     * how a reader sees it without reading a caption.** A table that listed `kB MB GB TB PB` and then
     * `KiB MiB GiB TiB` states exactly the same eleven numbers and hides the only thing anybody needs
     * from them. Interleaving costs nothing, the picker walks the list in table order, and the pairs
     * arrive together on a phone.
     *
     * **The base is the byte and not the bit, which is why `bit` carries 0.125**: a byte is eight bits, so
     * the bit is an eighth of the base. **A bit-keyed table would still be correct** — every decimal factor
     * would be an eight-digit number and every conversion would agree — **so this is a presentation
     * decision, and it is made towards the unit people actually size files in**, which puts the small
     * numbers at the top of the list.
     *
     * **Two spellings are corrected from the roadmap and both corrections are about letter case.** The
     * roadmap wrote `KB` for the decimal kilobyte; **the SI symbol is `kB`** — lowercase k, uppercase B —
     * and `KB` is ambiguous with the kibibyte in precisely the way this category is about. And the roadmap
     * listed `KB…PB` and `KiB…TiB` without stating the multiplier, so **every name here states it**
     * (`kilobyte (1000 B)` immediately above `kibibyte (1024 B)`): **a row read on its own — in a search
     * result, in a picker a user has scrolled into the middle of — has to say which of the two it is.**
     */
    private val DATA = UnitCategory(
        id = "data",
        name = "Data",
        baseSymbol = "B",
        units = listOf(
            // **1/8 B**, because a byte is eight bits. Exact, and the only fractional factor in the
            // category: the base is the byte rather than the bit, so the bit is the eighth of it.
            Unit.of("bit", "bit", UnitTransform.Scale(BigDecimal("0.125")), exact = true),
            // The base: one byte is one byte. `Scale(1)` like every base in this table.
            Unit.of("B", "byte", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **1000 B**, and the SI spelling is `kB` — lowercase k, uppercase B — not the `KB` the roadmap
            // wrote, which is ambiguous with the kibibyte one row below. The name says `1000 B` so the row
            // answers for itself without the row under it.
            Unit.of(
                "kB",
                "kilobyte (1000 B)",
                UnitTransform.Scale(BigDecimal("1000")),
                exact = true,
            ),
            // **1024 B**, and this row beside the one above is the whole reason the category exists: 1024
            // is 2^10 and 1000 is 10^3, and a converter that answered 1000 for a kibibyte would be wrong
            // by 2.4% on every value a user typed.
            Unit.of(
                "KiB",
                "kibibyte (1024 B)",
                UnitTransform.Scale(BigDecimal("1024")),
                exact = true,
            ),
            // 1000² = 10^6 B. Exact, and the decimal half of the pair.
            Unit.of(
                "MB",
                "megabyte (1000² B)",
                UnitTransform.Scale(BigDecimal("1000000")),
                exact = true,
            ),
            // **1024² = 1048576 B**, which is the figure to keep away from 1000000. The exponent is written
            // out in the factor rather than as `1.048576E6` so the two rows above and below it differ only
            // in their digits — **which is the comparison the picker is there to make.**
            Unit.of(
                "MiB",
                "mebibyte (1024² B)",
                UnitTransform.Scale(BigDecimal("1048576")),
                exact = true,
            ),
            // 1000³ = 10^9 B. Exact.
            Unit.of(
                "GB",
                "gigabyte (1000³ B)",
                UnitTransform.Scale(BigDecimal("1000000000")),
                exact = true,
            ),
            // 1024³ = 1073741824 B = 2^30. Exact.
            Unit.of(
                "GiB",
                "gibibyte (1024³ B)",
                UnitTransform.Scale(BigDecimal("1073741824")),
                exact = true,
            ),
            // 1000⁴ = 10^12 B. Exact.
            Unit.of(
                "TB",
                "terabyte (1000⁴ B)",
                UnitTransform.Scale(BigDecimal("1000000000000")),
                exact = true,
            ),
            // 1024⁴ = 1099511627776 B = 2^40. Exact, and the widest factor in this category: thirteen
            // digits, comfortably inside the fourteen the precision rule allows a terminating decimal.
            Unit.of(
                "TiB",
                "tebibyte (1024⁴ B)",
                UnitTransform.Scale(BigDecimal("1099511627776")),
                exact = true,
            ),
            // 1000⁵ = 10^15 B. Exact, and **the last row**: 1024⁵ = 2^50 pebibytes is not here because a
            // calculator does not need it, and a category stops where the units stop being used.
            Unit.of(
                "PB",
                "petabyte (1000⁵ B)",
                UnitTransform.Scale(BigDecimal("1000000000000000")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Speed — base `m/s`. 7 units. Three of the six non-base factors terminate; three do not.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Speed, base the metre per second, seven units — and three of its six non-base factors are the
     * table's first quotients that do not terminate.**
     *
     * **The base is `m/s` rather than the kilometre per hour because the metre and the second are the two
     * units every other factor is derived from**, which is the same argument Length and Time make: `ft/s`
     * is Length's own `0.3048` unchanged, and `c` is the same 299 792 458 that Length's `ly` is built from.
     *
     * ## The three `/3600` rows, and the one of them that terminates
     *
     * **`km/h`, `mph` and `knot` are all a distance over 3600 seconds, and the three do not behave the
     * same way — which is the whole of what this category teaches.**
     *
     * - **`km/h` = 1000/3600 does not terminate.** 3600 = 2⁴ × 3² × 5² and 1000 supplies no 3 at all, so
     *   the quotient repeats and this row is stored at seventeen significant digits.
     * - **`knot` = 1852/3600 does not terminate** for the same reason: 1852 = 2² × 463 supplies neither the
     *   3² nor the 5².
     * - **`mph` = 1609.344/3600 terminates at exactly 0.44704, because 1609.344 is itself terminating.** A
     *   quotient of two terminating decimals terminates. **The `/3600` is not what decides this; the
     *   numerator is** — so `mph` is absent from the ten non-terminating factors while the rows above and
     *   beside it are present, and `UnitTableTest` pins that asymmetry rather than the shape of the
     *   derivation.
     *
     * ## `mach` is the load-bearing row, and its name carries the convention
     *
     * **Mach is not a length and not a ratio: it is the speed of sound, and the speed of sound depends on
     * the medium, on its temperature and on its altitude.** A table cannot carry "a speed" and call the row
     * `mach`; it can only carry the speed of sound *in a stated condition*. **340.29 m/s is the ICAO
     * standard atmosphere at sea level and 15 °C**, and the other conventions in common use give 343 at
     * 20 °C and 331 at 0 °C — **so the name says ICAO and says 15 °C**, which is the roadmap's rule that an
     * ambiguous unit names its convention and the same rule that put `month (30 d)`, `year (Julian, 365.25
     * d)` and `ton (US)` where they are. It is the first row in Phase 2 whose *quantity itself*, rather
     * than only its scale, is undefined without a condition.
     *
     * **`mach` is `exact = true` and that is the claim most likely to be "corrected" later.** 340.29 is an
     * **agreed constant** — the same kind of number as `bar` and `atm` in Pressure below and the 1959 foot
     * in Length — **not a physical constant that happens to equal it.** The physical quantity is
     * √(γRT) for the medium; 340.29 is what an organisation declared that to be at 15 °C. **The distinction
     * is not pedantry: §6.4 turns it into twelve display digits rather than ten**, so a session that
     * "fixed" this row to `exact = false` would silently drop a digit from every mach figure the app prints
     * while leaving every conversion test green. `UnitTableTest`'s mach test asserts all of it, including
     * that the row is *not* 343 and *not* 331.
     */
    private val SPEED = UnitCategory(
        id = "speed",
        name = "Speed",
        baseSymbol = "m/s",
        units = listOf(
            // The base unit itself: one metre per second is one metre per second. `Scale(1)` like every base
            // in this table, and **it is also a compound symbol** — two of this file's unit names joined by
            // a solidus — which is the second thing in Phase 2 after Temperature's offset that the model has
            // to say out loud rather than imply.
            Unit.of("m/s", "metre per second", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **1000/3600, and it does not terminate.** 3600 = 2^4 × 3^2 × 5^2 and 1000 = 2^3 × 5^3 supplies
            // no 3 at all, so the quotient repeats: 0.2777… Stored at seventeen significant digits, two above
            // ENGINE_CONTEXT's fifteen, so the table is never what limits precision.
            Unit.of(
                "km/h",
                "kilometre per hour",
                UnitTransform.Scale(BigDecimal("0.27777777777777778")),
                exact = true,
            ),
            // **1609.344/3600 — which TERMINATES, at exactly 0.44704.** The mile is 1609.344 m and that is a
            // terminating decimal, and a quotient of two terminating decimals terminates: 1609.344 ÷ 3600 =
            // 0.44704 with no digit lost. **A reader who sees "/3600" and assumes a repeating fraction is
            // wrong here and right beside it** — the numerator decides, not the divisor. This is the
            // clearest single reason the non-terminating set is named row by row in the tests rather than
            // guessed from the shape of a derivation.
            Unit.of("mph", "mile per hour", UnitTransform.Scale(BigDecimal("0.44704")), exact = true),
            // **The foot's own factor, unchanged.** A foot per second is 0.3048 m/s because the foot is
            // exactly 0.3048 m — the same constant Length already holds, so the two categories agree by
            // construction rather than by anybody checking twice.
            Unit.of("ft/s", "foot per second", UnitTransform.Scale(BigDecimal("0.3048")), exact = true),
            // **1852/3600, and it does not terminate.** 1852 = 2^2 × 463, which supplies neither the 3^2 nor
            // the 5^2 that 3600 carries. The knot is a nautical mile per hour, and the nautical mile is the
            // 1852 m Length already holds by international agreement — so the whole row is a quotient of two
            // constants this file has and one fraction that repeats.
            Unit.of(
                "knot",
                "knot",
                UnitTransform.Scale(BigDecimal("0.51444444444444444")),
                exact = true,
            ),
            // **340.29 m/s is an AGREED constant — the ICAO standard atmosphere at sea level and 15 °C.**
            // Mach is the speed of *sound*, and the speed of sound depends on the medium, its temperature and
            // its altitude, so there is no convention-free mach: 343 at 20 °C and 331 at 0 °C are the other
            // two in common use. **The name carries the condition** — the roadmap's rule for an ambiguous
            // unit — and `exact = true` because the number is agreed rather than measured, exactly as `bar`
            // and `atm` below are. **Not a physical constant it happens to equal: √(γRT) is the physical
            // one, and no finite digits would be exact for it.**
            Unit.of(
                "mach",
                "mach (ICAO sea level, 15 °C)",
                UnitTransform.Scale(BigDecimal("340.29")),
                exact = true,
            ),
            // **299 792 458 m/s exactly since the 1983 redefinition of the metre** — a fixed integer, and
            // not a measurement that was ever refined. **It is the constant Length's light-year is built
            // from** (c × one Julian year = 9460730472580800 m exactly), so Speed, Length and Time rest on
            // one number, and `UnitTableTest` divides it back out of two of them.
            Unit.of("c", "speed of light", UnitTransform.Scale(BigDecimal("299792458")), exact = true),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Acceleration — base `m/s²`. 4 units. Tied with Temperature for the smallest category.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Acceleration, base the metre per second squared, four units — and tied with Temperature for the
     * smallest category in Phase 2, which is a claim the tests assert rather than describe.**
     *
     * **Four units is not a thin category; it is the second instance of the claim Angle made at six**, and
     * it is now the *joint* minimum. §7.4's list is a `weight(1f)` `LazyColumn` precisely so a category of
     * four is the same code as a category of seventeen, and **a layout that computes `17 × 48dp` as a
     * fixed height now has two ways to fail on this one: the row count, and the base symbol** — `m/s²` is
     * a compound name built from two other units, not a word.
     *
     * ## Every factor here terminates, and that is a consequence of the base
     *
     * **Nothing in this category is derived through anything irrational**, so §6.3's non-terminating list
     * does not grow and §6.4's `10`-for-inexact branch is untouched: all four rows get twelve display
     * digits. Even `g` terminates, **because 9.80665 is a convention rather than a measurement** — and
     * that is worth one sentence, because a reader who assumes "standard gravity" means "gravity wherever
     * the reader is" is wrong by up to half a per cent.
     *
     * **`g` is also the same symbol as Mass's gram, and that collision is by design.** Two symbols, two
     * categories, no global uniqueness anywhere in the type — **the [UnitCategory.id] exists to
     * disambiguate**, alongside Length's `m`/`min`, and the engine's lookup is keyed on the `Unit` *value*
     * rather than the string, which is what lets both rows exist without a namespace. The KDoc on the row
     * says which of the two this is.
     */
    private val ACCELERATION = UnitCategory(
        id = "acceleration",
        name = "Acceleration",
        baseSymbol = "m/s²",
        units = listOf(
            // The base: one metre per second squared is one metre per second squared. `Scale(1)` like every
            // base in this table, and **the symbol carries U+00B2, which Space-Gome's cmap holds** — the
            // same code point Area's `m²` brought in, so this batch adds no character to the app's fallback.
            Unit.of("m/s²", "metre per second squared", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **The foot's own factor, unchanged — and NOT squared.** 0.3048, exactly as `ft/s` above and
            // exactly as Length's `ft`. **This is the row a reader who has just read Area gets wrong**: an
            // acceleration is a first derivative, so a foot per second *squared* is the foot's own length and
            // not 0.3048² = 0.09290304. Area squares its factors because area is a second derivative; here
            // nothing is squared at all.
            Unit.of(
                "ft/s²",
                "foot per second squared",
                UnitTransform.Scale(BigDecimal("0.3048")),
                exact = true,
            ),
            // **9.80665 m/s² exactly, the conventional standard gravity.** It is a *convention*, not the
            // local gravity at a particular place: what a barometer reads varies with latitude and altitude
            // by up to about half a per cent, and 9.80665 is the value a gravimeter is calibrated against.
            // **This row is not Mass's `g` — that is the gram** — and the fact that the same symbol means
            // two different quantities in two categories is exactly what [UnitCategory.id] disambiguates.
            // **It is also Force's `kgf`, the weight of 1 kg under it, so the two categories share one
            // constant** and a table that gave one of them 9.81 would be silently wrong everywhere.
            Unit.of("g", "standard gravity", UnitTransform.Scale(BigDecimal("9.80665")), exact = true),
            // **1 cm/s², the CGS unit of acceleration** — so the factor is a decimal point shift and
            // terminates. A hundred galilei are one m/s², which is the relation `UnitTableTest` pins, and it
            // is why this category needs no CGS constant table of its own: every CGS unit here is a power of
            // ten away from the SI one.
            Unit.of("gal", "galileo", UnitTransform.Scale(BigDecimal("0.01")), exact = true),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Pressure — base `Pa`. 8 units. Three agreed definitions, and the mmHg/torr pair.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Pressure, base the pascal, eight units — and half this category's existence is one row that must not
     * be interchangeable with another.**
     *
     * **The base is the pascal because it is one of the two units (the other being the newton) the SI
     * *defines* rather than derives**, and every other row here is either a decimal prefix on it, an agreed
     * constant in the same units, or a quotient of one of those.
     *
     * ## Three of these eight rows are agreed definitions, which is more than any category so far
     *
     * **`bar` is 10⁵ Pa by definition, `atm` is 101 325 Pa by agreement, and `psi` is *defined* as lbf/in².**
     * All three are `exact = true` and all three terminate. **`bar` is emphatically not 10⁵ of anything
     * atmospheric** — it is a declared unit, one third of an atmosphere lower than `atm` at 1.3% — and a
     * table that rounded one to the other would be wrong on every industrial and medical figure a user
     * typed.
     *
     * ## `mmHg` and `torr` are not the same unit, and that is the defect this category exists to prevent
     *
     * **Two rows in a picker that look interchangeable and differ at the seventh significant figure:
     * 133.322387415 against 133.32236842105263.** One millimetre of mercury is 1.00000014246632 torr. The
     * definitions are not equal and were never intended to be:
     *
     * - **`mmHg` is a *conventional* value agreed by WHO and ISO** — a fixed number of digits, which is why
     *   it terminates at all.
     * - **`torr` is *exactly* 1/760 of a standard atmosphere** — a quotient, and a non-terminating one.
     *
     * **The visible consequence is one conversion everybody performs: an atmosphere is 760 torr and
     * 759.999891725611 millimetres of mercury.** 760 is the number on every clinical reference, and a
     * converter that answered 760 for both would pass every per-row assertion in the file while being wrong
     * at the seventh figure. **So `UnitTableTest` asserts that the two rows *differ*** — not each against
     * its own figure, which a swapped table would also satisfy — and asserts the *direction* of the
     * difference, because a millimetre of mercury is the larger of the two pressures.
     *
     * ## `psi` is where §4's `exact` field stops being a comment
     *
     * **`psi` is `exact = true` and its factor does not terminate**, and both halves of that are the same
     * fact: psi is *defined* as lbf/in², lbf = 4.4482216152605 N and in² = 0.00064516 m² are both fixed by
     * international agreement — **so the definition is exact** — but their quotient is a non-terminating
     * rational, **so the stored `BigDecimal` is necessarily an approximation.** "Built only from exact
     * defining constants" is not "the stored digits are exact," and a test on psi therefore asserts within
     * `CONVERSION_TOLERANCE` and **must not** assert exact equality, because exact equality there would be
     * asserting something false about a correct table.
     */
    private val PRESSURE = UnitCategory(
        id = "pressure",
        name = "Pressure",
        baseSymbol = "Pa",
        units = listOf(
            // The base: one pascal is one pascal, stored as `Scale(1)` like every base in this table. The
            // pascal is the SI derived unit N/m², so it is itself defined against Force's `N`.
            Unit.of("Pa", "pascal", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // 10^3 Pa. Exact, a decimal prefix and nothing else.
            Unit.of("kPa", "kilopascal", UnitTransform.Scale(BigDecimal("1000")), exact = true),
            // **10^5 Pa by definition — and NOT 10^5 of anything atmospheric.** A bar is a declared unit:
            // 1 bar = 100 kPa and 1 atm = 101.325 kPa, so the bar is 1.3% below the atmosphere and reading
            // one as the other is the error this row's own comment exists to prevent. `kPa` above is the
            // row it is most often confused with, which is why the factor is 100000 and not 98692.6.
            Unit.of("bar", "bar", UnitTransform.Scale(BigDecimal("100000")), exact = true),
            // **101 325 Pa by agreement** — the standard atmosphere, the other declared unit here. It is 760
            // conventional mmHg and 760 torr *exactly*, but only 759.999891725611 mmHg, and that difference is
            // the mmHg/torr row's whole point rather than this row's.
            Unit.of("atm", "standard atmosphere", UnitTransform.Scale(BigDecimal("101325")), exact = true),
            // **lbf/in², and this is the row §4's `exact` field exists for.** lbf = 4.4482216152605 N (Force's
            // own row) and in² = 0.00064516 m² (Area's own row) are both fixed by international agreement, so
            // the DEFINITION is exact and this row is `exact = true`. **But 4.4482216152605 / 0.00064516 is a
            // non-terminating rational, so the stored factor is an approximation** — sixteen significant
            // digits of it — and any psi conversion is asserted within CONVERSION_TOLERANCE rather than
            // exactly. This is also the only factor in Phase 2 built from two *other categories'* rows, so a
            // drift in Force or Area would show up here and nowhere else.
            Unit.of(
                "psi",
                "pound per square inch",
                UnitTransform.Scale(BigDecimal("6894.757293168361")),
                exact = true,
            ),
            // **133.322387415 Pa is a CONVENTIONAL value agreed by WHO and ISO**, and that is precisely why
            // it terminates: a convention is a fixed number of digits rather than a quotient. **It is not a
            // torr.** The commonly quoted 133.3224 is this figure rounded to seven places, and the row below
            // is a different unit that happens to be quoted with the same seven.
            Unit.of(
                "mmHg",
                "millimetre of mercury (conventional)",
                UnitTransform.Scale(BigDecimal("133.322387415")),
                exact = true,
            ),
            // **25.4 × the conventional mmHg = 25.4 × 133.322387415 = 3386.388640341, exactly**, because both
            // factors terminate — an inch of mercury is a physical length of the same mercury column, not a
            // second independent convention. **The 3386.389 everybody quotes is this rounded to seven
            // figures, and 3386.389 is not the factor**: it is the answer to `1 inHg` in Pa at seven digits.
            Unit.of(
                "inHg",
                "inch of mercury (conventional)",
                UnitTransform.Scale(BigDecimal("3386.388640341")),
                exact = true,
            ),
            // **torr is EXACTLY 1/760 of a standard atmosphere**, so its factor is 101325/760 =
            // 133.322368421052631578… and it does not terminate — held at seventeen significant digits, two
            // above ENGINE_CONTEXT's fifteen. **This row and `mmHg` are different units whose definitions
            // are not equal**: one mmHg is 1.00000014246632 torr, and 760 torr is 101325 Pa while 760 mmHg
            // is 101324.999… **The two names saying "(conventional)" are not decoration on `mmHg` and "
            // "inHg`; they are what stops a reader treating either as a torr.**
            Unit.of(
                "torr",
                "torr",
                UnitTransform.Scale(BigDecimal("133.32236842105263")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Force — base `N`. 6 units. The only compound dimension in Phase 2.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Force, base the newton, six units — and it carries the constant Pressure's `psi` is defined
     * through, which is the first time two categories in this file are joined by an identity rather than by
     * a shared number.**
     *
     * **The base is the newton because it is one of the two units the SI *defines*** (the other being the
     * pascal, Pressure's base), so every other row here is either a prefix on it, a CGS power of ten away
     * from it, or a product/quotient of two constants this table already holds.
     *
     * ## Two rows here are defined in terms of other rows, and that is what makes them terminate
     *
     * - **`lbf` is 4.4482216152605 N exactly** by international agreement — **and it is the constant
     *   `psi` is defined through**, so Pressure and Force agree about it by construction. A table where
     *   either drifted would be internally inconsistent and **no single-category test would say so**,
     *   because a wrong factor is self-consistent; `UnitTableTest` composes `lbf ÷ in²` from the table's own
     *   rows and asks whether it comes back as `psi`.
     * - **`kgf` is 9.80665 N** — the weight of one kilogram under standard gravity, so it is
     *   Acceleration's `g` with a mass in front of it, and the two categories share that constant too.
     *
     * ## `poundal` is the only compound dimension in Phase 2
     *
     * **A poundal is 1 lb·ft/s², a pound of mass moving a foot per second per second** — so its factor is a
     * **product** of Mass's `lb` and Length's `ft`: 0.45359237 × 0.3048 = 0.138254954376 N, exactly. **That
     * is why it terminates where `psi` does not**: psi is a *quotient* of two exact constants and the
     * quotient repeats, while a poundal is a *product* of two and a product of terminating decimals
     * terminates. The FTS absolute system is dead in practice and the row is here because "every category
     * ships a complete unit set" means a user can type one.
     */
    private val FORCE = UnitCategory(
        id = "force",
        name = "Force",
        baseSymbol = "N",
        units = listOf(
            // The base: one newton is one newton, stored as `Scale(1)` like every base in this table. The
            // newton is the SI derived unit kg·m/s², and **the single-letter capital is deliberate**: it is
            // the SI symbol, it is what a row in a picker draws, and it is distinguishable from Mass's `g`
            // and Acceleration's `g` only by the category it sits in.
            Unit.of("N", "newton", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // 10^3 N. Exact, a decimal prefix and nothing else.
            Unit.of("kN", "kilonewton", UnitTransform.Scale(BigDecimal("1000")), exact = true),
            // **10^-5 N, the CGS unit of force** — a gram accelerated at one centimetre per second squared:
            // 10^-3 kg × 10^-2 m/s² = 10^-5 N. A decimal point shift, so it terminates, and a kilogram-force
            // is exactly 980 665 of them, which is the relation the tests pin.
            Unit.of("dyn", "dyne", UnitTransform.Scale(BigDecimal("0.00001")), exact = true),
            // **4.4482216152605 N exactly, by international agreement** — fourteen significant digits and the
            // widest factor this batch adds, and **the same constant Pressure's `psi` is defined through.**
            // It is also not 0.45359237: that is the pound's *mass*, and the ratio of the two is exactly the
            // standard gravity (0.45359237 × 9.80665 = 4.4482216152605), which is the definition of a
            // pound-force and the reason `1 lbf` converts to exactly 0.45359237 kgf.
            Unit.of("lbf", "pound-force", UnitTransform.Scale(BigDecimal("4.4482216152605")), exact = true),
            // **The weight of one kilogram under standard gravity = 9.80665 N**, so it is Acceleration's `g`
            // with a mass in front of it and the two categories share one constant. Both are exact because
            // the standard gravity is a convention fixed in 1901 rather than a measurement.
            Unit.of("kgf", "kilogram-force", UnitTransform.Scale(BigDecimal("9.80665")), exact = true),
            // **1 lb·ft/s² = 0.45359237 × 0.3048 = 0.138254954376 N, exactly** — the FTS absolute unit of
            // force, and **the only row in Phase 2 whose dimension is compound**: a pound of mass moving a
            // foot per second, per second. It terminates because it is a PRODUCT of two other categories'
            // terminating factors (Mass's pound and Length's foot), where `psi` is a QUOTIENT of two and so
            // repeats. The symbol is the whole word because there is no abbreviation for a unit this far out
            // of use.
            Unit.of("poundal", "poundal", UnitTransform.Scale(BigDecimal("0.138254954376")), exact = true),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Energy — base `J`. 9 units. Four of the nine are exact products of constants this table already has.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Energy, base the joule, nine units — and two of them are exact because somebody agreed a number
     * rather than because anybody measured it.**
     *
     * **The base is the joule because the SI *defines* it**, and every other row here is either a decimal
     * prefix on it, an agreed constant expressed in it, or a product/quotient of two of the above.
     *
     * ## `eV` is a definition that looks like a measurement, and that is the row worth reading
     *
     * **1 eV = 1.602176634 × 10⁻¹⁹ J exactly, since the 2019 redefinition of the SI — and the two units
     * were each defined through the other.** The joule was redefined through the electronvolt, so the
     * figure is a convention with a value rather than a number refined by experiment. **The number looks
     * like the sort of thing a laboratory improves on; it is not, and a session that "corrected" it to the
     * latest CODATA value would be wrong.** **This is the only factor in the category written out digit by
     * digit at that scale** rather than as a power of ten, because the number is what the unit *is*.
     *
     * ## The two rows that are the batch's disambiguation problem
     *
     * - **`cal` is the THERMOCHEMICAL calorie, 4.184 J by international agreement**, and the name says so.
     *   **The 15 °C calorie is 4.1855 J and the mean calorie 4.1868 J**, so a row called plain `cal` would
     *   answer a food-label question wrong by 0.05% with nothing on screen to say which convention was
     *   meant — which is the defect D8 exists to stop, reached through a unit whose *symbol* is the
     *   unambiguous part.
     * - **`BTU` is the IT (International Table) value, 1055.05585262 J**, and the name says IT. **The
     *   ISO/31-4 value is 1055.06 J and the old British thermal unit is 1054.35 J**, so there are three
     *   figures in circulation for one word and the differences are not rounding. **This row terminates, and
     *   that is what an agreed table of digits is: a fixed number rather than a quotient.**
     *
     * ## Every factor here terminates, which is a consequence of the base rather than a coincidence
     *
     * **Nothing in this category is derived through anything irrational and nothing divides anything that
     * does not cancel**, so §6.3's non-terminating list does not grow, §6.4's `10`-for-inexact branch is
     * untouched and all nine rows get twelve display digits. `kcal` is 4.184 × 1000, `kWh` is 3600 × 1000
     * and `erg` is 10⁻⁷ — **the CGS unit, and a decimal point shift, so Energy needs no CGS constant table
     * of its own any more than Acceleration did not.**
     */
    private val ENERGY = UnitCategory(
        id = "energy",
        name = "Energy",
        baseSymbol = "J",
        units = listOf(
            // The base: one joule is one joule. `Scale(1)` like every base in this table, and **the SI
            // defines the joule rather than deriving it** — N·m is its *definition in terms of* other units,
            // and the constant 1.602176634e-19 J per electronvolt below is what fixes the pair to each other.
            Unit.of("J", "joule", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // 10^3 J. Exact, a decimal prefix and nothing else.
            Unit.of("kJ", "kilojoule", UnitTransform.Scale(BigDecimal("1000")), exact = true),
            // **4.184 J, the THERMOCHEMICAL calorie, fixed by international agreement** — and the name
            // carries the word because the symbol cannot. The 15 °C calorie is 4.1855 J and the mean
            // calorie 4.1868 J, so a bare `cal` would answer a food label wrong by five parts in ten
            // thousand with nothing on screen to say which convention was meant. Terminates: an agreement
            // is a fixed number of digits, not a division.
            Unit.of(
                "cal",
                "calorie (thermochemical)",
                UnitTransform.Scale(BigDecimal("4.184")),
                exact = true,
            ),
            // **4.184 × 1000 = 4184 J exactly** — a thousand of the same agreed calorie, so it is exact for
            // the same reason and not because anybody measured a kilocalorie. This is the unit on every
            // food label, and it is why the row above it is worth naming precisely.
            Unit.of("kcal", "kilocalorie", UnitTransform.Scale(BigDecimal("4184")), exact = true),
            // 3600 J, because a watt is a joule a second and an hour is 3600 of them. Exact, and the
            // product of two integers is an integer.
            Unit.of("Wh", "watt hour", UnitTransform.Scale(BigDecimal("3600")), exact = true),
            // **3600 × 1000 = 3 600 000 J exactly**, so the household electricity unit is an exact figure
            // rather than a rounded one — which is the whole reason a user comparing two bills can read the
            // engine's answer.
            Unit.of("kWh", "kilowatt hour", UnitTransform.Scale(BigDecimal("3600000")), exact = true),
            // **1055.05585262 J, the IT (International Table) British thermal unit** — and the name says IT.
            // The ISO/31-4 value is 1055.06 J and the old British thermal unit is 1054.35 J, so three
            // figures circulate for one word and the disagreements are not rounding. **It terminates at
            // twelve digits because an agreed table of digits IS a fixed number** — the opposite of `torr`,
            // its neighbour in Pressure, which is a definition and a repeating quotient.
            Unit.of(
                "BTU",
                "British thermal unit (IT)",
                UnitTransform.Scale(BigDecimal("1055.05585262")),
                exact = true,
            ),
            // **1.602176634 × 10^-19 J EXACTLY, and that is a decision rather than a measurement.** The SI
            // fixed it in 2019 by defining the joule through the electronvolt, so this number is a
            // convention with a value — **a session that "corrected" it to the latest CODATA figure would
            // be wrong.** It is written out digit by digit rather than as a power of ten because the
            // number is what the unit is. **And it is not the figure Data's bits and bytes are not**: those
            // carry no joules at all.
            Unit.of(
                "eV",
                "electronvolt",
                UnitTransform.Scale(BigDecimal("0.0000000000000000001602176634")),
                exact = true,
            ),
            // **10^-7 J, the CGS unit of energy** — a dyne centimetre, so it is Force's `dyn` times Length's
            // `cm` and a decimal point shift. Terminates, and Energy needs no CGS constant of its own.
            Unit.of("erg", "erg", UnitTransform.Scale(BigDecimal("0.0000001")), exact = true),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Power — base `W`. 5 units. A quotient may or may not terminate, and only the arithmetic says which.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Power, base the watt, five units — and the batch's cleanest statement of a rule this table has drawn
     * twice already: a quotient may or may not terminate, and the *shape* of the derivation does not say
     * which.**
     *
     * **The base is the watt for the same reason Energy's is the joule — the SI defines it — and it is also
     * Power's own claim that Power is not Energy with a "per second" bolted on.** The two categories share
     * the watt-hour and the British thermal unit per hour, so a reader comparing a kWh bill with a furnace
     * rating has both numbers in the table and can check them against each other.
     *
     * ## Two horses, and the symbols say which — because they differ by 1.4%
     *
     * - **`hp (mech)` is 550 ft·lbf/s = 550 × 0.3048 m × 4.4482216152605 N = 745.69987158227022 W exactly.**
     *   **It is a QUOTIENT in form and a PRODUCT in fact, and it therefore TERMINATES at seventeen
     *   significant digits** — the widest terminating factor in the whole table, and the row that forced
     *   `UnitTableTest`'s fourteen-digit bound to be re-scoped to the short factors rather than raised.
     * - **`hp (metric)` is 75 kgf × 9.80665 m/s² = 735.49875 W exactly**, **and it is exact because the
     *   standard gravity is a convention** — 9.80665 is what a gravimeter is calibrated against, not what
     *   gravity is where the reader is. **Two horses, 1.4% apart, both exact, and the symbols carry which
     *   is which** — the same rule that put `ton (US)` beside `ton (Imp)` and `mpg (US)` beside `mpg (Imp)`.
     *
     * ## `BTU/h` is the quotient that does *not* terminate, one row above them
     *
     * **`BTU/h` is Energy's `BTU` ÷ 3600 = 1055.05585262/3600 = 0.29307107017222222 W, and it does not
     * terminate** — a British thermal unit does not divide by 3600 evenly. **So this category contains a
     * terminating quotient and a non-terminating one that differ only in the shape of their derivation**,
     * which is why `UnitTableTest` names the non-terminating rows one by one rather than guessing from an
     * expression. **All three of these are `exact = true`: a repeating rational is an exact rational.**
     */
    private val POWER = UnitCategory(
        id = "power",
        name = "Power",
        baseSymbol = "W",
        units = listOf(
            // The base: one watt is one watt. `Scale(1)` like every base in this table, and the SI defines
            // it — the watt is the joule per second, which is a derivation rather than a measurement.
            Unit.of("W", "watt", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // 10^3 W. Exact, a decimal prefix and nothing else.
            Unit.of("kW", "kilowatt", UnitTransform.Scale(BigDecimal("1000")), exact = true),
            // **550 ft·lbf/s = 550 × 0.3048 m × 4.4482216152605 N = 745.69987158227022 W exactly.** A
            // quotient in form and a **product in fact**, so it TERMINATES — seventeen significant digits,
            // every one of them true, and **the widest terminating factor in this file.** It is built from
            // Length's `in`, Force's `lbf` and nothing else, so a drift in either of those would show up
            // here and nowhere else. **This is the row that makes the fourteen-digit precision bound about
            // short factors rather than about all of them.**
            Unit.of(
                "hp (mech)",
                "horsepower (mechanical)",
                UnitTransform.Scale(BigDecimal("745.69987158227022")),
                exact = true,
            ),
            // **75 kgf × 9.80665 m/s² = 735.49875 W EXACTLY** — and it is exact *because the standard gravity
            // is a convention*. 9.80665 is a declared number, not what gravity is where the reader is;
            // local gravity varies by up to half a per cent with latitude and altitude. **The two horses
            // are 1.4% apart and both rows are exact, which is the point: neither is a rounding of the
            // other and the symbols say which is which.**
            Unit.of(
                "hp (metric)",
                "horsepower (metric)",
                UnitTransform.Scale(BigDecimal("735.49875")),
                exact = true,
            ),
            // **Energy's `BTU` ÷ 3600 = 1055.05585262/3600 = 0.29307107017222222 W, and it does NOT
            // terminate** — a British thermal unit does not divide by 3600 evenly. Stored at seventeen
            // significant digits, two above ENGINE_CONTEXT's fifteen, so the table is never what limits
            // precision. **`exact = true` regardless: the definition is 1 BTU per hour and the *quotient*
            // is what repeats, exactly as `psi` does.**
            Unit.of(
                "BTU/h",
                "British thermal unit per hour (IT)",
                UnitTransform.Scale(BigDecimal("0.29307107017222222")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Frequency — base `Hz`. 5 units. Four prefixes and one row that is not a frequency by eye.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Frequency, base the hertz, five units — and the most prefix-shaped category in Phase 2, with one
     * row that is none of those things.**
     *
     * **The base is the hertz because the SI defines it**, and four of the five rows are decimal prefixes
     * on it, so this category exists mostly to be *ordinary*. **The prefix run stops at the gigahertz and
     * not because a terahertz is wrong** — it is a prefix like any other — but because **a category stops
     * where the units stop being used**, the same rule that ends Data at the petabyte. A radio engineer
     * needs terahertz; a person converting a CPU clock does not, and the table serves the person.
     *
     * ## `rpm` is the one row that is not a frequency a user can convert by eye
     *
     * **A revolution per minute is 1/60 Hz, and 1/60 does not terminate.** So `rpm` is stored at seventeen
     * significant digits and it is the only non-terminating factor in the category. **What the row is
     * *for* is the identity `1 Hz = 60 rpm`, which is exact** despite the repeating decimal on both sides —
     * **and that identity is the only part a user can do in their head.** A motor's "rpm" is not something
     * anyone estimates by eye: 1500 rpm on a spindle is a number read off a nameplate, not derived. **So the
     * row's whole value is that it converts exactly, and the honest sentence about it is that nothing else
     * about it is computable by hand.**
     */
    private val FREQUENCY = UnitCategory(
        id = "frequency",
        name = "Frequency",
        baseSymbol = "Hz",
        units = listOf(
            // The base: one hertz is one cycle a second, and the SI defines it by that statement rather
            // than by any measurement of a clock. `Scale(1)` like every base in this table.
            Unit.of("Hz", "hertz", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // 10^3 Hz. Exact, a decimal prefix and nothing else.
            Unit.of("kHz", "kilohertz", UnitTransform.Scale(BigDecimal("1000")), exact = true),
            // 10^6 Hz. Exact.
            Unit.of("MHz", "megahertz", UnitTransform.Scale(BigDecimal("1000000")), exact = true),
            // 10^9 Hz. Exact, and **the last prefix**: a terahertz is a prefix like any other, and the
            // category ends here for the reason Data does — where the units stop being used.
            Unit.of("GHz", "gigahertz", UnitTransform.Scale(BigDecimal("1000000000")), exact = true),
            // **1/60 Hz, and 1/60 does not terminate** — so this is the category's one non-terminating
            // factor, stored at seventeen significant digits, two above ENGINE_CONTEXT's fifteen. **The
            // identity it exists for, 1 Hz = 60 rpm, is exact anyway.** `exact = true`: 1/60 is an exact
            // rational whose decimal expansion is not.
            Unit.of(
                "rpm",
                "revolution per minute",
                UnitTransform.Scale(BigDecimal("0.016666666666666666")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Fuel economy — base `km/L`. 4 units. The only Reciprocal in Phase 2, and the base is why there is one.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Fuel economy, base the kilometre per litre, four units — and it is the only category in Phase 2
     * containing a [UnitTransform.Reciprocal].**
     *
     * **The base is `km/L` and that is a load-bearing decision rather than a convenience, because it is
     * the whole reason this category has one reciprocal instead of four.** `L/100km` is `km/L`'s inverse,
     * so wherever the base sits the other unit is the reciprocal of it: **from a `L/100km` base all four
     * rows here would be reciprocals, and from a `km/L` base exactly one is.** That is the entire argument,
     * and `UnitTableTest` asserts the count is one rather than describing it.
     *
     * ## The reciprocal is `f / x`, and reading it as `x / f` inverts the category
     *
     * **§4.1's `toBase(x, Reciprocal(f)) = f / x` is not "the reciprocal of x, times f" and it is not a
     * `Scale` with a small factor.** Ten litres per 100 km is `100 / 10 = 10` km/L — because 100 km on 10 L
     * is ten kilometres per litre, and the *distance* is in the numerator. **A reader who "simplifies" it
     * to `x / f` gets 0.1 km/L**, which is a number rather than an error and is wrong by a hundredfold.
     * **So the row's factor is `Reciprocal(100)`, not `Scale(0.01)`**, and the difference between those two
     * is the difference between a right answer and a plausible wrong one.
     *
     * ## The two mpg rows are a quotient of two exact constants, which is `psi`'s shape for the third time
     *
     * **`mpg (US)` is 1.609344 km ÷ 3.785411784 L, and both operands are fixed by international agreement —
     * the mile is 5280 × 0.0254 m and the US gallon is 231 in³ — while the quotient is `48000/112903`, which
     * does not terminate.** So the row is `exact = true` and its stored digits are an approximation, exactly
     * as `psi` is. **The number the derivation reaches first, `3.785411784`, is the GALLON IN LITRES and not
     * the factor** — and that is worth saying in the row's own comment, because a table that printed it
     * would say one mile per gallon is 3.785 km/L rather than 0.425, wrong by a factor of 8.9, **and would
     * round-trip perfectly.** §6.5.3 is where that decision is recorded; the row is where a reader looks.
     *
     * ## Both gallons are exact, so the two mpg rows differ by a *fact* rather than a rounding
     *
     * **1 mpg (Imp) is 1.20099 mpg (US)**, a fifth more, because the Imperial gallon is the larger one.
     * D10's reasoning applies — both labels are explicit, which is why both rows stay where D8 would have
     * removed an unlabelled `gal (US)` — **and it is the same rule that keeps both tons in Mass and both
     * `mmHg`/`torr` rows apart in Pressure.**
     */
    private val FUEL_ECONOMY = UnitCategory(
        id = "fueleconomy",
        name = "Fuel economy",
        baseSymbol = "km/L",
        units = listOf(
            // The base: one kilometre per litre is one kilometre per litre. `Scale(1)` like every base in
            // this table — **and it is a compound symbol built from Length's `km` and Volume's `L`, both of
            // which are bases in their own right**, which is the fourth compound base in Phase 2 after
            // Speed's `m/s`, Acceleration's `m/s²` and Pressure's `inHg`-adjacent `psi` derivations. The
            // category's one reciprocal row is the reason the base could be anything at all.
            Unit.of("km/L", "kilometre per litre", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **1.609344 km / 3.785411784 L = 0.4251437074302720034… km/L, and it does NOT terminate.**
            // Both operands are exact — the mile is 5280 × 0.0254 m (Length) and the US gallon is 231 in³
            // (Volume) — **and 48000/112903 cancels no 2 or 5, so the quotient repeats: `psi`'s shape for
            // the third time in this table.** `exact = true` because the *definition* is exact; the stored
            // factor is seventeen digits' approximation of it.
            //
            // **The constant 3.785411784 in that derivation is the gallon in litres and NOT this factor**,
            // and the difference is 8.9×. This row and Volume's `gal (US)` therefore agree by construction
            // rather than by anybody having checked twice — which is the reason the two are in this table
            // at all rather than a single category with a gallon and a mile already inside it.
            Unit.of(
                "mpg (US)",
                "mile per US gallon",
                UnitTransform.Scale(BigDecimal("0.42514370743027200")),
                exact = true,
            ),
            // **1.609344 km / 4.54609 L = 0.3540061899346471363… km/L, also non-terminating** — the
            // Imperial gallon is exact by international agreement and the quotient still repeats. **The two
            // mpg rows are 20.1% apart and neither is a rounding of the other** (1 mpg (Imp) = 1.20099
            // mpg (US)), so the labels in both the symbol and the name are the whole of the
            // disambiguation — D10's reasoning, which keeps both rows that D8's unlabelled-gallon problem
            // would have had to choose between.
            Unit.of(
                "mpg (Imp)",
                "mile per Imperial gallon",
                UnitTransform.Scale(BigDecimal("0.35400618993464714")),
                exact = true,
            ),
            // **THE RECIPROCAL, and the only one in Phase 2: `Reciprocal(100)`, not `Scale(0.01)`.**
            // `toBase(x, Reciprocal(f)) = f / x`, so 10 L/100km is 100/10 = 10 km/L and `fromBase` is the
            // same operation coming back. **`Scale(0.01)` would answer 0.1 for the same input** — a
            // plausible, wrong number that round-trips perfectly, because a consistently inverted table
            // satisfies every property test in the module.
            //
            // **And 0 L/100km has no answer at all: 100 km on no fuel is unbounded, `f / 0` is not a
            // `BigDecimal`, and §11's error table says the result is `DivisionByZero` with an infinity and
            // a silent zero in the `never` column.** That is the first time the rule has been reachable,
            // and `UnitTableTest` asserts it through `convert`.
            Unit.of(
                "L/100km",
                "litre per 100 kilometres",
UnitTransform.Reciprocal(BigDecimal("100")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Typography — base `mm`. 5 units. The category that exists to disambiguate one word.
    // ---------------------------------------------------------------------------------------------------

    /**
     * **Typography, base the millimetre, five units — and the whole category is the answer to one question:
     * how many points is a point?**
     *
     * **The base is the millimetre because it is the unit the type is measured in**, not because it is the
     * SI one — a point is not an SI unit and the category has no prefixes at all. **And `mm` is Length's
     * unit too**, so this is the second symbol in the table carried by two categories, after `g`
     * (Mass's gram, Acceleration's standard gravity). Four orders of magnitude and two entirely different
     * quantities apart would be an exaggeration; **the point is that there is no global uniqueness anywhere
     * in the type and the [UnitCategory.id] is what disambiguates**, which is §5.1's whole argument
     * arriving as a second instance.
     *
     * ## `point` is the alias this category exists for, and the name carries the definition
     *
     * **There are two points.** The **DTP point** is 1/72 of an inch and the **TeX point** is 1/72.27 of
     * one — **0.352778 mm against 0.351460 mm, a difference of 0.37%**, which is a whole point of type at
     * twelve point and nothing at all at a hairline. **So `point` cannot be a row's name on its own**, and
     * the row is named `point (1/72 in)`: the roadmap's rule that an ambiguous unit names its definition,
     * the same rule that puts `month (30 d)`, `mach (ICAO sea level, 15 °C)` and `mmHg (conventional)`
     * where they are. **This is the roadmap's own example of the rule and it is here now.**
     *
     * ## The relations, and one of them is a reader's trap
     *
     * - **`pica` is 1/6 of an inch and a pica is exactly twelve points** — 25.4/6 against 12 × 25.4/72, and
     *   the algebra is `127/30` against `12 × 127/360`, which are the same number identically. **Both
     *   factors do not terminate, so the conversion is asserted within tolerance rather than exactly** — the
     *   relation is exact in the algebra and inexact in the storage, which is §4's `exact` field arriving
     *   as a choice about an assertion.
     * - **`cicero` is twelve didots and that terminates**, because it is a *multiple* of 0.376 rather than a
     *   division of the inch — the typography analogue of a hectare being a hundred ares rather than the
     *   are squared, and the opposite of `didot`'s being a metric convention rather than a derivation.
     * - **`didot` is 0.376 mm, the modern metric definition.** The historical didot point is 0.37615 mm and
     *   is NOT this row, which is D8's rule reached inside one unit's own history.
     */
    private val TYPOGRAPHY = UnitCategory(
        id = "typography",
        name = "Typography",
        baseSymbol = "mm",
        units = listOf(
            // The base: one millimetre is one millimetre. `Scale(1)` like every base in this table — **and
            // it is also Length's `mm` at 0.001 m, so this symbol is carried by two categories.** The id is
            // what tells them apart; the engine's lookup is keyed on the `Unit` value and not on the
            // string, which is why both rows can exist without a namespace.
            Unit.of("mm", "millimetre", UnitTransform.Scale(BigDecimal.ONE), exact = true),
            // **0.376 mm exactly, the modern metric definition of the didot point.** The historical didot
            // is 0.37615 mm and is NOT this row: D8's rule — an ambiguous unit names its convention —
            // reached inside one unit's own history rather than between two units.
            Unit.of("didot", "didot point", UnitTransform.Scale(BigDecimal("0.376")), exact = true),
            // **12 × 0.376 = 4.512 mm exactly** — the cicero is twelve didots, a *multiple* rather than a
            // division, which is why it terminates where `point` and `pica` do not. **Note it is twelve
            // times the didot and not the didot squared**: the are/hectare trap, inverted.
            Unit.of("cicero", "cicero", UnitTransform.Scale(BigDecimal("4.512")), exact = true),
            // **The DTP point: 1/72 of the 1959 inch = 25.4/72 mm = 127/360 mm, which does NOT terminate.**
            // Stored at seventeen significant digits. **The name carries the definition because there are
            // two points** — the TeX point is 1/72.27 in = 0.3514598 mm, 0.37% smaller, and a bare `point`
            // would be a whole point of type wrong at twelve point and invisible at a hairline.
            Unit.of(
                "point (1/72 in)",
                "point (1/72 in)",
                UnitTransform.Scale(BigDecimal("0.35277777777777778")),
                exact = true,
            ),
            // **1/6 of the 1959 inch = 25.4/6 mm = 127/30 mm, which does not terminate either** — and it is
            // **exactly twelve points**, which is the one relation in this category a reader could get wrong
            // from the factor alone. Both factors here are non-terminating, so the conversion between them
            // is asserted within tolerance; the identity is 12 × 127/360 = 127/30.
            Unit.of(
                "pica (1/6 in)",
                "pica (1/6 in)",
                UnitTransform.Scale(BigDecimal("4.2333333333333333")),
                exact = true,
            ),
        ),
    )

    // ---------------------------------------------------------------------------------------------------
    // Everything above is data; everything below is what reads it. The order matters and it is load-bearing.
    // ---------------------------------------------------------------------------------------------------

    /**
     * Every category this build ships, in §6.1's order. **All seventeen, 142 units — and the list has
     * grown four times without anything outside this file being touched.**
     *
     * **Declared *after* the categories above, and that ordering is not cosmetic.** A Kotlin `object`
     * initialises its properties in declaration order, so a `categories` written above `LENGTH` would read
     * fields that do not exist yet — and the failure is not a clean compile error but an
     * `UninitializedPropertyAccessException` the first time anything touched the object. **The list is
     * therefore the last thing declared that depends on the rows, and the rows are the file's subject.**
     *
     * **§6.1's order is the picker's order, so this is a product fact rather than a tidiness one**: a
     * converter's category list reads the way a settings list reads, and each batch's categories arrive
     * after the previous batch's rather than being sorted alphabetically among the first four.
     */
    val categories: List<UnitCategory> =
        listOf(
            LENGTH, TEMPERATURE, VOLUME, ANGLE,
            MASS, AREA, TIME, DATA,
            SPEED, ACCELERATION, PRESSURE, FORCE,
            ENERGY, POWER, FREQUENCY, FUEL_ECONOMY, TYPOGRAPHY,
        )

    /**
     * The category a converter opens on.
     *
     * **Length, and the choice is a presentation decision rather than a measurement** — it is the first
     * category in §6.1's table and the one with the widest span of magnitudes (nanometre to parsec,
     * twenty-two orders of magnitude), so it shows the two things a converter has to get right on the
     * first screen: that a value never reads as `0` at a small magnitude, and that it never loses its
     * exponent at a large one. **That is also the WinForms app's shipped defect in one sentence** — "weight
     * rounded to 4 dp, so 1 mg displayed as 0" — and picking the widest category first is how a converter
     * that cannot do that would be caught in its first ten seconds.
     *
     * **A `get()` rather than a `val`, so it cannot be a second copy of the list's first element** that a
     * future reorder of [categories] would leave behind.
     */
    val default: UnitCategory get() = LENGTH

    /**
     * The unit index, keyed on the unit value.
     *
     * **`internal` and not private because `convert` is in another file** — the same split as everywhere
     * else in this module: the mechanism is here, the entry point that uses it is elsewhere.
     *
     * **Built once from the table rather than searched per call**, because `convert` is called once per
     * unit of a category on every keystroke, and a linear scan of a hundred and fourteen units through a
     * `List` twice per conversion would be the one thing on this path that is not O(1).
     */
    private val BY_UNIT: Map<Unit, UnitCategory> = buildMap {
        categories.forEach { category -> category.units.forEach { put(it, category) } }
    }

    /**
     * Which category a unit belongs to, **asked by value rather than by symbol.**
     *
     * **This is the answer to the alias problem the roadmap raises twice**, and the whole reason the
     * lookup is keyed on `Unit` and not on `String`: a symbol-keyed map cannot hold both `m` (metre) and
     * `min` (minute) without a namespace, and a value-keyed one can because the two units differ in every
     * field but the string.
     *
     * **Batch 3 added the sharpest case of all: `g` is Mass's gram and Acceleration's standard gravity.**
     * Four orders of magnitude apart, the same symbol, and **no global uniqueness anywhere in the type** —
     * which is by design and not an oversight to be fixed by renaming a unit nobody asked to have renamed.
     *
     * **`null` is a real answer and not an oversight.** §11's error table calls an unknown unit symbol
     * "unrepresentable", and this is where that becomes a runtime fact rather than a claim: a `Unit`
     * nobody registered has no defined conversion, and `convert` answers [ExpressionError.UnitMismatch]
     * for it rather than falling back to something plausible.
     */
    internal fun categoryOf(unit: Unit): UnitCategory? = BY_UNIT[unit]
}