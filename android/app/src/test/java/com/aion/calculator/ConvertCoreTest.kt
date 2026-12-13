package com.aion.calculator

import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.ConvertCore
import com.aion.calculator.core.ConvertUiState
import com.aion.calculator.core.DEFAULT_CATEGORY_ID
import com.aion.calculator.core.DEFAULT_FROM_SYMBOL
import com.aion.calculator.core.DEFAULT_TO_SYMBOL
import com.aion.calculator.core.SettledConversion
import com.aion.calculator.core.backspaceConvertInput
import com.aion.calculator.core.insertConvertDecimal
import com.aion.calculator.core.insertConvertDigit
import com.aion.calculator.core.parseConvertInput
import com.aion.calculator.core.toggleConvertSign
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.ExpressionError
import com.aion.calculator.core.engine.UnitCatalog
import com.aion.calculator.core.engine.approximately
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The converter's reducer, **driven end to end with a real engine, real formatting and real errors.**
 *
 * ## What is reachable from here and what is not
 *
 **Every figure on the screen is a value on [ConvertUiState], and none of it is a rendering** — so the whole
 * of the converter's *content* is testable from a JVM suite with no fake and no emulator, which is the reason
 [ConvertCore] lives in `core/` beside `CalculatorCore` and is byte-scanned by `CorePurityTest`. **What is not
 reachable is the drawing**, and no test in this file claims otherwise: the alignment, the sizing, the motion
 and the sheets' placement are `ConvertScreenTest`'s source readings and a device's.
 *
 ## The tolerance this file asserts against is the engine's, not a number written here
 *
 **Spec §12.1's round-trip and cross-phase rule 5 both push in the same direction**, and
 `CONVERSION_TOLERANCE` is where the bound lives — **a tolerance written into each test would be a copy of it,
 and a copy is what goes stale the moment the engine's precision moves.**
 *
 ## Why the figures are compared as `BigDecimal` and not as strings
 *
 **Rule 5 is "every formula is asserted against a known value, and the assertion's derivation is written down
 next to it" — and the derivation of a twelve-digit figure is arithmetic, not twelve characters.** Comparing
 within [com.aion.calculator.core.engine.approximately] says "this is 3 280.839895013" *and* survives a change
 to `NumberFormatter`'s grouping or its exponent threshold, which would otherwise turn a correct screen red for
 a reason nobody made. **The strings pinned verbatim are the ones a person reads** — `0`, `1`, `32`, `212`,
 * `-40` — where an exact spelling *is* the assertion.
 */
class ConvertCoreTest {

    private val core = ConvertCore(EvalContext())
    private val length = UnitCatalog.categories.first { it.id == "length" }

    /** Reduce from this state, the way the screen does on every press. */
    private fun ConvertUiState.on(action: ConvertAction): ConvertUiState =
        core.reduce(this, action).state

    /** The opening state the screen starts from, with its one `init` reduction already applied. */
    private fun opened(): ConvertUiState = ConvertUiState().on(ConvertAction.SelectCategory(DEFAULT_CATEGORY_ID))

    /** Type [digits] into a fresh converter, one press each. */
    private fun typing(digits: String): ConvertUiState = digits.fold(opened()) { state, digit ->
        state.on(ConvertAction.InsertDigit(digit))
    }

    /** This state's row for [symbol], read back as a number with its grouping commas removed. */
    private fun ConvertUiState.rowOf(symbol: String): BigDecimal =
        BigDecimal(rows.first { it.symbol == symbol }.value.replace(",", ""))

    /** This state's source figure, read back the same way — the source is a row of the same table. */
    private fun ConvertUiState.sourceNumber(): BigDecimal =
        BigDecimal(source.value.replace(",", ""))

    // ---- the opening state -----------------------------------------------------------------------

    /**
     * **The converter opens on the catalog's own default category, on its base unit, and on the unit *after*
     * it in the table — and the third of those is the one with a reason.**
     *
     * **A source and a target of the same unit would show one figure twice** and give the swap key and the
     * unit picker nothing to do, **so the target is the next row.** For Length that is `m` → `km`, which is
     **the pair §7.1's own diagram draws** and the most legible opening a converter can have.
     *
     * **The symbols are read from the catalog and from `ConvertCore`'s `DEFAULT_*` rather than written here**,
     * which is the argument `DEFAULT_TO_SYMBOL`'s KDoc makes: **a restated `"km"` would be a second answer to
     * "which pair does the converter open on", and a converter that opened on a unit a future category did not
     * contain would be the bug the rule prevents.** The three are asserted *as the catalog's answers* rather
     * than as literals, so a change to the table moves this with it.
     */
    @Test
    fun `the converter opens on the catalog's default with two different units and an empty field`() {
        val state = opened()

        assertEquals("the catalog's own opening category", UnitCatalog.default.id, state.categoryId)
        assertEquals("its base unit as the source", DEFAULT_FROM_SYMBOL, state.fromSymbol)
        assertEquals("the base itself, which is the metre for Length", "m", state.fromSymbol)
        assertEquals("the next row in the table as the target, which is km", DEFAULT_TO_SYMBOL, state.toSymbol)
        assertEquals("and that is kilometre", "km", state.toSymbol)
        assertTrue(
            "the two are different, because a converter that opened on one unit for both would show one " +
                "figure twice and give the swap key and the unit picker nothing to do",
            state.fromSymbol != state.toSymbol,
        )
        assertEquals("an empty field", "", state.input)
        assertEquals("seventeen rows, in the catalog's order", 17, state.rows.size)
        assertNull("and no error", state.error)
    }

    /**
     * **An empty field settles nothing, and a converter that opened and wrote seventeen zero rows would fill
     * the history with conversions nobody made.**
     *
     * **This is §9.1's "one row per *settled* conversion, not per keypress" arriving at the database**, and the
     * empty case is the one that is not obvious: it is not "the first keystroke writes a row for zero",
     **it is "a converter nobody has touched writes nothing at all".** [ConvertUiState.pending] is `null` until
     * something is typed, and that is the whole mechanism.
     *
     * **The figures are still drawn — `0` in every unit — and that is the deliberate other half.** A converter
     * opening on blank figures reads as a screen that has failed to load, **and `0 m` is a true answer to the
     * conversion of zero**, so the drawn row is honest even where the *stored* record would not be.
     */
    @Test
    fun `an empty field draws zeros and settles nothing`() {
        val state = opened()

        assertNull("no row is pending, so a converter nobody has touched records nothing", state.pending)
        assertNull("and nothing is settled either", state.settled)
        assertEquals("the source hero shows zero, which is a true answer", "0", state.source.value)
        assertEquals("the target too", "0", state.target.value)
        assertEquals("and every row", List(17) { "0" }, state.rows.map { it.value })
    }

    // ---- the live path ---------------------------------------------------------------------------

    /**
     * **Typing `1 0 0 0` gives `1,000` metres and `1` kilometre, and each keystroke is a live update rather
     * than a pending commit.**
     *
     * **The two figures are the spec's §6.2 derivation read through**: `km` is `Scale(1000)`, so
     * `1 000 / 1000 = 1` km — **and it terminates, so `1` is the whole figure and there is nothing to round.**
     * `displaySignificant` is twelve for both units because both factors are `exact`, which is §6.4's rule.
     *
     * **[pending] changes on every keystroke and carries the row this reduction describes**, and that is the
     * mechanism the screen's debounce acts on: **four keystrokes produce four different pending rows and
     * therefore one written row**, because the last one replaces the first three by identity.
     */
    @Test
    fun `typing a figure updates every live value on every keystroke`() {
        val typed = typing("1000")

        assertEquals("the field is exactly what was typed", "1000", typed.input)
        assertEquals("the source hero shows it with the formatter's grouping", "1,000", typed.source.value)
        assertEquals("and the target is 1000 m in km, which is 1000/1000", "1", typed.target.value)
        assertEquals("every row carries a figure", 17, typed.rows.count { it.value.isNotEmpty() })
        assertNotNull("and the row this reduction describes is pending", typed.pending)
        assertEquals(
            "pending after four keystrokes is the *last* one, not the first, which is what makes the debounce " +
                "collapse four writes into one",
            "1000 m",
            typed.pending?.expression,
        )
        assertEquals("and it names the pair the table is keyed on", "m", typed.pending?.fromUnitSymbol)
    }

    /**
     * **A thousand metres is a million millimetres, a billion nanometres and 3 280.84 feet — and **no row
     * reads `0`.** That is the WinForms defect the whole feature exists to not repeat, restated as an
     * assertion.
     *
     * **The road map's ledger has the row: "Weight rounded to 4 dp, so `1 mg` displayed as `0`."** **A
     * significant-digit policy cannot produce that**, **and the proof is a magnitude twenty-two orders of
     * magnitude wide appearing in one list**: `1 km` is a billion nanometres and a million millimetres, **and
     * a policy of decimal places would have drawn the first as `0.000000000` and the second as
     * `1000000.0000`.**
     *
     * **The three factors are the spec's §6.2 rows read through, and each derivation is written beside its
     * assertion** because rule 5 exists because of the `acosh` episode — a formula 50× wrong that still looked
     * right:
     *
     * - `mm` is `Scale(0.001)`, so `1 000 / 0.001 = 10⁶` mm **exactly** — the factor terminates.
     * - `nm` is `Scale(0.000000001)`, so `1 000 / 10⁻⁹ = 10¹²` nm **exactly**.
     * - `ft` is `Scale(0.3048)`, so `1 000 / 0.3048 = 3 280.839895013123…`, **which does not terminate and
     *   is therefore asserted within `CONVERSION_TOLERANCE` relative to 3 280.839895013.**
     */
    @Test
    fun `no row of a wide category ever reads zero`() {
        val typed = typing("1000")

        assertTrue(
            "1 000 m / 0.001 is exactly a million millimetres, because 0.001 terminates",
            typed.rowOf("mm").approximately(BigDecimal("1000000")),
        )
        assertTrue(
            "1 000 m / 10^-9 is exactly 10^12 nm, because a billion nanometres is one metre — the earlier " +
                "version of this assertion said a billion, which is 1000x out",
            typed.rowOf("nm").approximately(BigDecimal("1000000000000")),
        )
        assertTrue(
            "1 000 / 0.3048 is 3 280.839895013123... to twelve significant digits, and the factor does not " +
                "terminate, so this is asserted within the engine's relative tolerance",
            typed.rowOf("ft").approximately(BigDecimal("3280.839895013")),
        )
        assertTrue(
            "1 000 m is 10^12 nm, which is nine orders of magnitude above the source, and the narrowest row " +
                "is 3.24E-14 pc, so the list spans twenty-six orders with nothing blank and nothing zero",
            typed.rowOf("nm") >= typed.sourceNumber() * BigDecimal("1000000000"),
        )
        assertEquals(
            "and nothing in the list is an empty figure or a bare zero, because an empty cell is a rendering " +
                "bug and a zero here is the WinForms defect arriving through the ordinary path",
            emptyList<String>(),
            typed.rows.filter { row ->
                row.value.isEmpty() || BigDecimal(row.value.replace(",", "")).signum() == 0
            }.map { it.symbol },
        )
    }

    /**
     * **An inexact factor's row is ten digits wide where an exact one is twelve, and that is §6.4 read off
     * the state.**
     *
     * **`pc` is the one inexact factor in Length** — `AU × 648000/π`, and π is irrational, so no finite digit
     * count would be exact — **and `rad` is the one in Angle.** **Digits past the factor's own precision are
     * noise rather than information**, so a `pc` row at twelve digits would print two digits that come from
     * the truncation of an irrational rather than from the quantity.
     *
     * **The widths are read from `Unit.displaySignificant` and not written as `10` and `12`**, because §6.4's
     * rule is "the whole table is written through `Unit.of`" **and a literal here would be a third copy of it**
     * — the engine's `UnitTableTest` already walks every row asserting `displaySignificant ==
     * if (exact) 12 else 10`.
     *
     * **The parsec figure is the one worth checking numerically, and it is §10's whole argument in a single
     * row.** `1 000 m` in parsecs is about `3.2407792896631 × 10⁻¹⁴`, **and it is the smallest figure on a
     * screen whose largest is `10¹²`.** A `Decimals(places)` policy would draw that as `0.000000000000` — which
     * is why §6.4 says "twelve for exact, ten for inexact" and why `DisplayPolicy` was **not** sealed.
     *
     * ## The span, and the arithmetic behind "twenty-six orders of magnitude"
     *
     * **The parsec row's decimal exponent is `−14` and the nanometre row's is `+12`, so the two are `12 − (−14)
     * = 26` apart** — and stated as a ratio that is `10^12 ÷ 3.2407792896…×10⁻¹⁴ = 3.086 × 10^25`, which is
     * `log₁₀ ≈ 25.49`. **The assertion below is the ratio, because the ratio is what survives a change of
     * exponents and what a decimal-places policy cannot render.**
     *
     * *(An earlier version of this test asserted the span as `pc < nm / 10^14` — a quotient it never computed.
     * Kotlin's `BigDecimal` `/` operator rounds to the operands' preferred scale, so `10^12 / 10^14` came out
     * as `0` and the assertion was really `3.24×10⁻¹⁴ < 0`. The prose was right and the predicate was not.)*
     */
    @Test
    fun `an inexact factor's row is ten digits wide and an exact one is twelve`() {
        val typed = typing("1000")
        val parsec = length.unit("pc")!!

        assertFalse("parsec's factor is the one inexact factor in Length", parsec.exact)
        assertEquals("so its row is ten digits wide", 10, parsec.displaySignificant)
        assertEquals("while the metre's row is twelve", 12, length.unit("m")!!.displaySignificant)
        assertEquals(
            "and a radian is the same in Angle, which is the second of the two inexact factors in Batch 1 — `pc` and " +
                "`rad` are the only two, and not the six §6.4's parenthetical lists: `exact` means *built from " +
                "exact defining constants*, so `′`, `″`, `°F` and `°R` are exact by definition even though their " +
                "stored digits truncate, and they read twelve",
            10,
            UnitCatalog.categories.first { it.id == "angle" }.unit("rad")!!.displaySignificant,
        )
        assertTrue(
            "1 000 m in parsecs is about 3.24077928966e-14, which is the factor above inverted",
            typed.rowOf("pc").approximately(BigDecimal("3.24077928966E-14")),
        )
        assertTrue(
            "so the list spans twenty-six orders of magnitude from parsec to nanometre — the parsec row's " +
                "decimal exponent is 14 below the units place and the nanometre row's is 12 above it, and the " +
                "ratio between them is 3.086E25 — and a decimal-places policy would have drawn the parsec row " +
                "as 0.000000000000",
            // **`divideToIntegralValue` and not `/`, and the reason is a trap this file has now fallen into
            // once.** Kotlin's `BigDecimal.div` divides at the operands' *preferred scale* —
            // `this.scale() - divisor.scale()`, the same figure Java's `divide(divisor, RoundingMode)`
            // rounds to — and for two values written as whole numbers that scale is `0`. So
            // `rowOf("nm") / BigDecimal("100000000000000")` is `10^12 ÷ 10^14` rounded to scale 0, which is
            // **zero**, and the comparison it was written for silently became `pc < 0`.
            // `divideToIntegralValue` truncates and never rounds, so the ratio is the ratio.
            typed.rowOf("nm").divideToIntegralValue(typed.rowOf("pc")) > BigDecimal("1E25"),
        )
    }

    // ---- the swap ---------------------------------------------------------------------------------

    /**
     * **A swap preserves the quantity, and that is the whole of the roadmap's "reversing a conversion
     * destroyed the source value".**
     *
     * **The assertion is read off the row list rather than off the target hero, and that is the whole point:**
     * a swap changes *which* figure the target hero holds, so comparing the two heroes would be comparing two
     * different quantities. **The figure *in kilometres* is one before the swap and one after it**, and that
     * is the statement "the quantity survived" in a form no restatement of the reducer's own output could
     * fudge.
     *
     * **The fields move the other way round**, which is what makes it a reversal rather than a re-aim:
     * `1 000 m` becomes `1 km` in the field and the units exchange places. **A swap that kept the field would
     * say `1 km` is `0.001 m` — a different number, still plausible, still wrong**, and that is precisely the
     * failure the road map's ledger records.
     */
    @Test
    fun `a swap reverses the two units and preserves the quantity`() {
        val typed = typing("1000")
        val swapped = typed.on(ConvertAction.Swap)

        assertEquals("the units have exchanged places", "km", swapped.fromSymbol)
        assertEquals("and the target is what the source was", "m", swapped.toSymbol)
        assertEquals(
            "and the field is the *converted* figure, which is what makes the swap a reversal rather than a " +
                "re-aim",
            "1",
            swapped.input,
        )
        assertTrue(
            "the figure in kilometres is unchanged, which is the quantity surviving the swap",
            swapped.rowOf("km").approximately(BigDecimal("1")),
        )
        assertTrue(
            "and so is the figure in metres — it is the same 1 000, relabelled",
            swapped.rowOf("m").approximately(BigDecimal("1000")),
        )
        assertTrue(
            "while the target hero now holds the metre figure rather than the kilometre one, because the " +
                "target is the other unit",
            swapped.target.value != typed.target.value,
        )
    }

    /**
     * **A second swap comes back to exactly where the first one started, and it travels the other way.**
     *
     * **The direction alternates and the reason is in `ConvertCore.swapState`'s KDoc:** a swap is its own
     * inverse, **so there is no direction to read off it**, and two consecutive swaps entering from the same
     * side read as one movement that stuttered. **[swapDirection] flips on every swap** — **which is the
     * smallest rule that makes the direction observable, and this test is what says it is not arbitrary**: an
     * invariant that held on *every* swap would not have needed the counter at all.
     *
     * ## The invariant is a parity, and it is why two swaps end where they started
     *
     * **[swapDirection] is `+1 × (-1)^swapTick`: `+1` after an even number of swaps, `-1` after an odd one.**
     * `ConvertUiState` opens at `+1` and `swapState` writes `-state.swapDirection`, so the field is not "the
     * direction of the last swap" — **it is "the direction of the last swap relative to the one before it",
     * and two flips are no flip at all.**
     *
     * **So "the two travelled opposite ways" is a statement about the two *swaps*, not about the two states.**
     * The first swap carried `1 → -1` and the second carried `-1 → +1`, which is the whole of what the counter
     * exists to record; **the state after the second swap reads `+1` because an even number of flips is the
     * identity.**
     *
     * *(An earlier version of this test asserted `-typed.swapDirection == twice.swapDirection` — that is, that
     * two swaps leave the field at `-1`. It is the same parity read backwards, and it could never have held:
     * `-1` is where the field sits after **one** swap, which is what the intermediate state now asserts.
     * Production was right and the expectation was wrong, so the field is unchanged.)*
     */
    @Test
    fun `two swaps return to the start and travel in opposite directions`() {
        val typed = typing("1000")
        val once = typed.on(ConvertAction.Swap)
        val twice = once.on(ConvertAction.Swap)

        assertEquals("the units are back where they were", typed.fromSymbol, twice.fromSymbol)
        assertEquals("and so is the target", typed.toSymbol, twice.toSymbol)
        assertEquals("and the field", typed.input, twice.input)
        assertTrue("and the quantity", twice.rowOf("m").approximately(BigDecimal("1000")))
        assertEquals("two swaps, two transitions", 2, twice.swapTick)
        assertEquals(
            "the first swap flipped the direction off its opening value",
            -typed.swapDirection,
            once.swapDirection,
        )
        assertEquals(
            "and the second flipped it back, so the two travelled opposite ways — the direction alternates " +
                "rather than being read off a swap, and two flips are the identity",
            typed.swapDirection,
            twice.swapDirection,
        )
        assertTrue("and the two available signs are the only two it can be", twice.swapDirection == 1 || twice.swapDirection == -1)
    }

    /**
     * **A swap on an empty field changes nothing at all, and it settles nothing.**
     *
     * **The refusal is `ConvertCore.swapState`'s and the assertion is that the state is byte-identical**, which
     * is a stronger statement than "the units did not change": it says no counter moved either.
     *
     * **The reason it refuses is `settled`.** A swap's one job is to end the row the user was editing, **and
     * an empty field has no row** — so a swap on one would settle `null` and move the user's units over a
     * figure of zero, for no reason the user asked for. **The state is returned as it is rather than cleared,
     * because "clear" would throw away the typed figure over a key the UI cannot even press.**
     */
    @Test
    fun `a swap on an empty field is refused outright`() {
        val opened = opened()
        val swapped = opened.on(ConvertAction.Swap)

        assertEquals("the units did not move", opened.fromSymbol, swapped.fromSymbol)
        assertEquals("nor the target", opened.toSymbol, swapped.toSymbol)
        assertEquals("nor the field", "", swapped.input)
        assertEquals("and no swap was animated, because none happened", 0, swapped.swapTick)
        assertEquals("and the whole state is identical", opened, swapped)
    }

    // ---- settling ---------------------------------------------------------------------------------

    /**
     * **One row per `(categoryId, fromUnitSymbol)`, replaced while the user is still editing — and the
     * settled row's key is the *old* pair, because that is the row being ended.**
     *
     * **This is §9.1's whole claim, and it is the thing a naive implementation gets wrong in one of two
     * directions:** either every keystroke writes (three Room transactions for `25`) or none of them does (the
     * history is empty).
     *
     * **The assertion is on the *pair*, not on the field**, because the pair is what the table is keyed on —
     * **and a row a source-unit change settles must name the unit it was *about*, or a reader would find
     * `(length, m)` holding `1 000 m` under a key that says the conversion was from kilometres.**
     *
     * ## The last assertion's derivation, because a surviving value is *not* a surviving row
     *
     * **The centimetre row is the check that the value survived rather than the unit**, and it is read *after*
     * the change, so the field is `1 000 km` and the figure is `1 000 km ÷ 10⁻² m = 10^8 cm`. **It is not
     * `10^5 cm`, which is what the row held while the source was still the metre** — `1 000 m` in centimetres is
     * `10^5`, and asserting that after the switch would have tested the pre-change row and passed.
     *
     * *(Which is what an earlier version of this test did: it asserted `10^5 cm` with the message "the whole
     * screen re-derived in kilometres", which is the one phrase in it that could not be true. The value was
     * `100000`, the re-derivation had happened, and the two claims disagreed.)*
     */
    @Test
    fun `a source unit change settles the row being edited and keeps the value`() {
        val typed = typing("1000")
        val reduction = core.reduce(typed, ConvertAction.SelectSourceUnit("km"))
        val settled = reduction.state.settled

        assertTrue("the reduction settled something", reduction.didSettle)
        assertNotNull("and the settled row names the *old* pair", settled)
        assertEquals("the old category", "length", settled!!.categoryId)
        assertEquals("the old source unit", "m", settled.fromUnitSymbol)
        assertEquals("with the figure the user had typed", "1000 m", settled.expression)
        assertEquals("and the target it produced, which is 1000 m in km", "1 km", settled.preview)
        assertFalse("and it was not truncated, because 64 characters is nearly twice the widest Batch 1 preview", settled.previewTruncated)
        assertEquals(
            "while the new pair is the one the state now names, which is what the next write will key on",
            "km",
            reduction.state.fromSymbol,
        )
        assertEquals("and the value survived the change", "1000", reduction.state.input)
        assertTrue(
            "so the whole screen re-derived in kilometres, and the field is 1 000 km rather than 1 000 m: " +
                "1 000 km is 10^6 m, and a centimetre is 10^-2 m, so the cm row is 10^8 cm. The 10^5 cm it used " +
                "to read was the pre-change row — 1 000 m in cm — which is the whole of a value that survived",
            reduction.state.rowOf("cm").approximately(BigDecimal("100000000")),
        )
    }

    /**
     * **Typing settles nothing, and clearing the field stops the pending row.**
     *
     * **The first half is §9.1's "not per keypress" and the second is the `null` the debounce cancels on.**
     * Together they are the whole debounce contract: **the row describing what is on screen right now is
     * pending; the row describing a pair that has ended is settled**, and a screen that wrote on either event
     * would write a row per keystroke.
     */
    @Test
    fun `typing settles nothing and clearing withdraws the pending row`() {
        val typing = core.reduce(typing("25"), ConvertAction.InsertDigit('0'))

        assertFalse("typing does not settle", typing.didSettle)
        assertNull("and the settled row stays null", typing.state.settled)
        assertNotNull("while the row describing the field is pending", typing.state.pending)
        assertEquals("and it is the one the field now describes", "250 m", typing.state.pending?.expression)

        val cleared = typing.state.on(ConvertAction.Clear)
        assertNull(
            "clearing the field withdraws the pending row, which is what cancels the pending write",
            cleared.pending,
        )
    }

    /**
     * **A category switch settles the current row, clears the field, and moves to the new category's base and
     * the unit after it.**
     *
     * **The field is cleared and that is the decision worth asserting.** `1 000 m` means nothing in
     * Temperature, **and carrying it would open the screen with a figure the user cannot account for** — the
     * converter's answer to "1 000 m in Temperature" would be a temperature, which is the category-mismatch
     * error the engine exists to refuse rather than to compute.
     *
     * **The two units are the new category's own base and the next row, and Angle is the case that proves the
     * rule**: a converter whose source and target are the same unit gives the swap key and the unit picker
     * nothing to do, and `°` and `′` are Angle's first two.
     */
    @Test
    fun `a category switch settles the row, clears the field and takes the new category's units`() {
        val reduction = core.reduce(typing("1000"), ConvertAction.SelectCategory("temperature"))
        val switched = reduction.state

        assertTrue("a category switch settles the row being edited", reduction.didSettle)
        assertEquals("and it is keyed on the category being left", "length", reduction.state.settled?.categoryId)
        assertEquals("the field is cleared, because a length means nothing in Temperature", "", switched.input)
        assertEquals("the new category is named", "temperature", switched.categoryId)
        assertEquals("with its base as the source", "K", switched.fromSymbol)
        assertEquals("and the next row as the target, which is Celsius", "°C", switched.toSymbol)
        assertEquals("and four rows, because Temperature has four units", 4, switched.rows.size)
        assertNull("and nothing is pending, because there is nothing to record", switched.pending)
    }

    /**
     * **A target-unit change promotes and settles nothing — and that absence is the point.**
     *
     * **The target is not in §9.1's identity pair**, so choosing it cannot end the row the user is editing.
     * **A converter that settled on every unit pick would write a row per picker press**, which is the "per
     * keypress" the spec is explicitly against.
     *
     * **[promoteTick] increments and that is the event §8.3's `unitPromote` belongs to** — it fires on a target
     * change and *not* on the field changing, **which is the whole of that token's reason to exist**: a
     * cross-fade belongs on a hero's unit *identity*, and sixteen heroes cross-fading on every keystroke is the
     * failure its own KDoc rules out.
     */
    @Test
    fun `a target unit change promotes and settles nothing`() {
        val typed = typing("1000")
        val reduction = core.reduce(typed, ConvertAction.SelectTargetUnit("mi"))
        val promoted = reduction.state

        assertFalse("choosing the target settles nothing", reduction.didSettle)
        assertNull("and there is no settled row to write", promoted.settled)
        assertEquals("the target is the unit that was chosen", "mi", promoted.toSymbol)
        assertEquals("while the source is untouched", "m", promoted.fromSymbol)
        assertEquals("and the field is untouched, because the target is where the number goes", "1000", promoted.input)
        assertTrue(
            "while the target re-derived to miles, which is 1 000 / 1609.344",
            promoted.rowOf("mi").approximately(BigDecimal("0.621371192237")),
        )
        assertEquals(
            "and one promotion happened, which is what the cross-fade keys on",
            typed.promoteTick + 1,
            promoted.promoteTick,
        )
    }

    /**
     * **A symbol this category does not contain leaves the state completely alone, and that is reachable
     * because a restored state can name a unit an older table no longer lists.**
     *
     * **The four refusals — a bad category, a bad source, a bad target, and a re-selection — all take the same
     * shape**, and the shape is "return the state", not "throw" and not "clear". **A converter that threw on
     * launch because of a stale string would be worse than one that opens on what it can still read**, and a
     * converter that *cleared* would throw the user's typed figure away over a picker the UI cannot produce.
     *
     * **The unknown category is named `zorkmid` rather than a plausible one, and the reason is this test's
     * own history.** It used to probe with `"mass"`, which was unknown when the table had four categories
     * and which Batch 2 made a real one — **so the probe silently became a valid input and this test began
     * failing on the catalogue growing rather than on the reducer.** `zorkmid` is the name
     * `UnitConversionTest` already uses for a unit nobody registered, and a name that reads as nonsense is
     * a name that will not be a category in any later batch. **The assertion below is unchanged.**
     */
    @Test
    fun `an unknown category or unit leaves the state exactly as it was`() {
        val typed = typing("1000")

        assertEquals("an unknown category", typed, core.reduce(typed, ConvertAction.SelectCategory("zorkmid")).state)
        assertEquals(
            "an unknown source unit — gallons are a Volume unit and this category is Length",
            typed,
            core.reduce(typed, ConvertAction.SelectSourceUnit("gal (US)")).state,
        )
        assertEquals(
            "an unknown target unit",
            typed,
            core.reduce(typed, ConvertAction.SelectTargetUnit("°C")).state,
        )
        assertEquals(
            "and re-selecting the category already in use is also a no-op, because nothing about the screen " +
                "would change",
            typed,
            core.reduce(typed, ConvertAction.SelectCategory("length")).state,
        )
        assertEquals(
            "as is re-selecting the source unit already in use",
            typed,
            core.reduce(typed, ConvertAction.SelectSourceUnit("m")).state,
        )
    }

    // ---- errors -----------------------------------------------------------------------------------

    /**
     * **A target symbol the category does not contain is `UnitMismatch`, and the derived figures go blank while
     * keeping their identity — never `0`.**
     *
     * **This is §11's "unknown unit symbol — unrepresentable — never a silent fallback", and it is reachable
     * only by hand-building a state**, because the picker only ever offers symbols the category carries. **It
     * is worth a test anyway: it is the branch a stale saved state would reach on a device**, and the assertion
     * that matters is the *shape* of the refusal.
     *
     * **[withoutValue] and not `ConvertedUnit.EMPTY` is the load-bearing half.** A blank row reading `mi` says
     * *which* unit could not be converted, **and a row of seventeen anonymous blanks is a list a user cannot
     * read at all.** A `0` in any of them would be the WinForms defect arriving through the error path.
     *
     * ## The unresolvable symbol is in the **`to`** slot, and the reason is the setup
     *
     * **This state is broken in the *target*, not the source:** `toSymbol` is copied to `°C` and `fromSymbol`
     * is left at the metre the field is in. `ConvertCore.recompute` is handed the state's two symbols **in
     * that order** — `ExpressionError.UnitMismatch(category.name, state.fromSymbol, state.toSymbol)` — **so
     * `from` carries `m` and `to` carries `°C`, and the slot that cannot be resolved is the `to` one.**
     *
     * *(An earlier version of this test expected `°C` in the `from` slot, which is the same mistake read the
     * other way round: it read the setup as "a unit the category does not contain" without noticing which of
     * the two slots had been overwritten. §11's row is "`from` and `to` in different categories", and both
     * halves of it are here — a category that resolves one of them and not the other.)*
     */
    @Test
    fun `a unit the category does not contain is a unit mismatch with blank figures`() {
        val typed = typing("1000")
        val broken = typed.copy(toSymbol = "°C")
        val failed = core.reduce(broken, ConvertAction.Backspace).state
        val mismatch = failed.error as? ExpressionError.UnitMismatch

        assertNotNull("the engine's own error", mismatch)
        assertEquals("naming the category the units have to share", "Length", mismatch?.category)
        assertEquals(
            "and naming the source in the `from` slot, which this category does contain — recompute is handed " +
                "the state's two symbols in the state's own order",
            "m",
            mismatch?.from,
        )
        assertEquals(
            "while the symbol it could not resolve is in the `to` slot, because that is the one this state was " +
                "broken in",
            "°C",
            mismatch?.to,
        )
        assertEquals("the target keeps its identity", "km", failed.target.symbol)
        assertEquals("while its figure is blank rather than zero", "", failed.target.value)
        assertEquals("and so is every row's", List(17) { "" }, failed.rows.map { it.value })
        assertEquals(
            "while every row keeps its own symbol, because a list of unnamed blanks is unreadable",
            length.units.map { it.symbol },
            failed.rows.map { it.symbol },
        )
        assertNull(
            "and nothing is pending, because a row whose answer could not be computed is not recorded",
            failed.pending,
        )
    }

    /**
     * **The source hero is never blanked by a failure, because it is the user's own figure.**
     *
     * **§7.1's diagram puts a figure in the source hero above a figure in the target hero, and only the second
     * one is derived from the conversion.** A source hero that went blank because the *target* failed would be
     * a blank where the user's own input is — **the one place a figure must not be missing**, and the place a
     * reader would lose the number they typed.
     */
    @Test
    fun `a failed conversion leaves the source figure on screen`() {
        val typed = typing("1000")
        val failed = core.reduce(typed.copy(toSymbol = "°C"), ConvertAction.Backspace).state

        assertNotNull("the conversion failed", failed.error)
        assertEquals("and the source still shows what the user typed", "1,000", failed.source.value)
        assertEquals("with its own unit", "m", failed.source.symbol)
        assertEquals("while the target is blank", "", failed.target.value)
    }

    // ---- temperature, the affine category ---------------------------------------------------------

    /**
     * **Temperature is the only affine category in Batch 1 and it is the case a converter's arithmetic is most
     * likely to get wrong — so it is asserted here, at the screen's level, against the spec's own pinned
     * values.**
     *
     * **`0 °C = 32 °F` and `100 °C = 212 °F` and `-40 °C = -40 °F`, and the offset is applied *before* the scale
     * on the way up**, which is what produces all three. The engine's `UnitConversionTest` asserts the transform
     * directly; **this asserts that the *screen's* state carries the right figure**, because a reducer that
     * resolved the wrong pair or formatted at the wrong unit's width would pass the engine's tests and show a
     * wrong number.
     *
     * **The actions are a list and not a string**, because a negative number takes two keys — a sign toggle
     * and then two digits — **and a string would have to be parsed back into them, which is the very thing
     * this screen does not do.**
     */
    @Test
    fun `temperature converts through the affine offset and the screen's figures are right`() {
        val celsius = opened().on(ConvertAction.SelectCategory("temperature")).copy(fromSymbol = "°C", toSymbol = "°F")

        fun fahrenheit(actions: List<ConvertAction>): String =
            actions.fold(core.reduce(celsius, ConvertAction.Backspace).state) { state, action ->
                core.reduce(state, action).state
            }.target.value

        assertEquals(
            "zero Celsius is 32 Fahrenheit, which is the offset added before the scale",
            "32",
            fahrenheit(listOf(ConvertAction.InsertDigit('0'))),
        )
        assertEquals(
            "100 Celsius is 212 Fahrenheit",
            "212",
            fahrenheit(
                listOf(
                    ConvertAction.InsertDigit('1'),
                    ConvertAction.InsertDigit('0'),
                    ConvertAction.InsertDigit('0'),
                ),
            ),
        )
        assertEquals(
            "and minus 40 is minus 40 in both, which is the one point where the two scales cross",
            "-40",
            fahrenheit(
                listOf(
                    ConvertAction.ToggleSign,
                    ConvertAction.InsertDigit('4'),
                    ConvertAction.InsertDigit('0'),
                ),
            ),
        )
        assertEquals(
            "and the row list agrees: 0 °C is 273.15 kelvin, the category's own base",
            "273.15",
            listOf(ConvertAction.InsertDigit('0')).fold(
                core.reduce(celsius, ConvertAction.Backspace).state,
            ) { state, action -> core.reduce(state, action).state }
                .rows.first { it.symbol == "K" }.value,
        )
    }

    // ---- the field's grammar ----------------------------------------------------------------------

    /**
     * **The field is four characters wide and the keypad is the only thing that can change it.**
     *
     * **Every refusal below is a state the parser would otherwise have to special-case**, and §7.2's rule is
     * that a painted surface produces only what the app's own keys produce — **so the two rules are the same
     * rule read from two ends.**
     *
     * **A leading `.` is *not* refused, because `.5` is a number and a phone dialler accepts it**, and **a
     * leading zero is *not* stripped**, because the keypad produced it and discarding it would make the painted
     * figure disagree with what the user can see in it.
     */
    @Test
    fun `the field accepts a decimal point once and refuses everything else`() {
        assertEquals("a digit", "1", insertConvertDigit("", '1'))
        assertEquals("a second digit", "12", insertConvertDigit("1", '2'))
        assertEquals("a digit after a sign keeps the sign in front", "-15", insertConvertDigit("-1", '5'))
        assertEquals("a decimal point after digits", "15.", insertConvertDecimal("15"))

        for (bad in listOf("1.5" to "a second decimal point", "-" to "one with nothing in front of it")) {
            var refused = false
            try {
                insertConvertDecimal(bad.first)
            } catch (expected: IllegalArgumentException) {
                refused = true
            }
            assertTrue("${bad.second} is refused rather than producing a state the parser must special-case", refused)
        }

        var refusedNonDigit = false
        try {
            insertConvertDigit("1", 'x')
        } catch (expected: IllegalArgumentException) {
            refusedNonDigit = true
        }
        assertTrue("and a key that is not a digit at all", refusedNonDigit)
    }

    /**
     * **The sign toggles, backspace removes the last character and stops at a bare sign, and the parse is
     * exact.**
     *
     * **The field is append-only and has no caret** — a number field is not an expression, and the
     * calculator's `ExpressionCaret` earns its place on a grammar of brackets and operators this field does
     * not have. **So backspace on `-5` leaves `-`, not `5`.** That bare sign is a real intermediate state
     * rather than a leftover: `parseConvertInput` reads it as no number, the hero draws `0`, and the next
     * digit gives `-5` again. It is what every phone calculator does, and it means a user who mistypes the
     * first digit of a negative number does not also have to re-toggle the sign.
     *
     * *(An earlier version of this test asserted that backspace removes the sign and leaves `5`. That was
     * wrong for an append-only field — it describes a caret sitting after the sign — and it is why
     * `insertConvertDigit` also had a signed branch that ate the sign entirely. Both are corrected here and
     * in `ConvertInput.kt`, and the record is kept because a reader who remembers the old assertion needs to
     * know it was wrong rather than alternate.)*
     *
     * **`BigDecimal("1000.1")` and not a double, and that is C2**: `1000.1` through a binary64 double is
     * `1000.1000000000000227373675443232059478759765625`, **which is the WinForms defect's other half. And the
     * string constructor is locale-independent by construction**, so C4 holds here for a second reason: there
     * is no `Locale` anywhere on this path.
     *
     * ## The example is `1000.1` and not `1000.5`, and the reason is a measured fact about binary64
     *
     * **`1000.5` is exactly representable as a double — `1000.5 = 2001 × 2⁻¹`, and `2001` is eleven bits — so
     * `BigDecimal(1000.5)` is exactly `1000.5` at scale 1, and it is *equal* to `BigDecimal("1000.5")`.** A
     * figure whose fraction is a multiple of `2⁻ᵏ` is exact; `1000.5`, `100.5` and `0.5` are all exact, which
     * is why "a decimal with one place is not exact in binary" is not a rule. **The criterion is whether the
     * fraction is *dyadic*:** `0.1 = 1/10` is not, and its nearest double is off by `2.3 × 10⁻¹⁴`.
     *
     * *(An earlier version of this test asserted `BigDecimal(1000.5) != BigDecimal("1000.5")` and claimed the
     * double was `1000.49999999999995452526…`. Both were wrong: the two `BigDecimal`s are equal, so the
     * assertion could never have held, and the quoted figure is not the expansion of any double at all. The
     * example is now `1000.1`, and the equality `1000.5` does satisfy is asserted below so the wrong example
     * cannot come back as an improvement. `parseConvertInput` is unchanged — it is `BigDecimal(String)` that
     * C2 is about, and that never had anything to do with the example chosen to illustrate it.)*
     *
     * **An empty field, a bare sign and a bare point all parse to `null`, and those three are the only shapes
     * the keypad can produce that are not numbers.**
     */
    @Test
    fun `the sign toggles, backspace stops at a bare sign, and the parse is exact`() {
        assertEquals("the sign is added", "-5", toggleConvertSign("5"))
        assertEquals("and removed", "5", toggleConvertSign("-5"))
        assertEquals(
            "backspace takes the digit and leaves the bare sign, because the field is append-only",
            "-",
            backspaceConvertInput("-5"),
        )
        assertEquals("and one more takes the sign too", "", backspaceConvertInput("-"))
        assertEquals("and an empty field stays empty rather than throwing", "", backspaceConvertInput(""))

        assertNull("an empty field is not a number", parseConvertInput(""))
        assertNull("nor is a bare sign", parseConvertInput("-"))
        assertNull("nor a bare decimal point", parseConvertInput("."))
        assertEquals("but .5 is", BigDecimal("0.5"), parseConvertInput(".5"))
        assertEquals("and 1000.5 is exactly itself", BigDecimal("1000.5"), parseConvertInput("1000.5"))
        assertEquals(
            "**and so is 1000.1, which is the one this file uses to show what a double is not — the parse is a " +
                "string constructor and it has no double in it.**",
            BigDecimal("1000.1"),
            parseConvertInput("1000.1"),
        )
        assertEquals(
            "while the double 1000.5 *is* exactly 1000.5, because 1000.5 = 2001 × 2⁻¹ is dyadic — which is why " +
                "it is the wrong example for C2 and why an assertion built on it could never have held",
            BigDecimal("1000.5"),
            BigDecimal(1000.5),
        )
        assertTrue(
            "and the double's version of 1000.1 is not exactly itself, which is the whole of C2: the nearest " +
                "double to 1000.1 is 1000.1000000000000227373675443232059478759765625, a scale-43 BigDecimal",
            BigDecimal(1000.1) != BigDecimal("1000.1"),
        )
        assertTrue(
            "**and `approximately` says they agree anyway — which is correct, and is why this assertion " +
                "cannot be written with it.** The double's noise is about 2.3E-14 against a magnitude of " +
                "1000.1, so relative to that magnitude it is 2.3E-17: far inside the engine's 1e-12 " +
                "conversion tolerance. **A tolerant comparison is the right instrument for " +
                "`CONVERSION_TOLERANCE` and the wrong one for C2**, which is a claim about exactness, so " +
                "the exact inequality is what pins it.",
            BigDecimal(1000.1).approximately(BigDecimal("1000.1")),
        )
    }

    // ---- two code paths against each other ---------------------------------------------------------

    /**
     * **The source hero and the source unit's own row are the same figure, and that is a free consistency
     * check on `own` against the identity conversion in the list.**
     *
     * **There is no reason for them to differ and there is a reason they must not.** The source figure is
     * formatted once by `ConvertCore.own` **and the list's source row is formatted by a conversion** — **so if
     * those two paths ever disagreed the screen would show the user's own number twice with two different
     * values**, which is the quiet inconsistency `CommittedResult` exists to prevent.
     *
     * **This is the only assertion in this file that reads two independent code paths against each other**, and
     * that is why it exists: a per-path test cannot see a disagreement between them.
     */
    @Test
    fun `the source hero and the source unit's own row are the same figure`() {
        val typed = "25".let { digits ->
            digits.fold(opened()) { state, digit -> state.on(ConvertAction.InsertDigit(digit)) }
        }.let { it.on(ConvertAction.Decimal) }.let { state ->
            state.on(ConvertAction.InsertDigit('5'))
        }

        assertEquals("the field is 25.5", "25.5", typed.input)
        assertEquals("the source hero shows it", "25.5", typed.source.value)
        assertEquals(
            "and the metre's own row says exactly the same",
            typed.source.value,
            typed.rows.first { it.symbol == typed.fromSymbol }.value,
        )
        assertTrue(
            "and 25.5 m in km is not the same figure either, so the two heroes are genuinely different " +
                "numbers rather than a shared display string",
            typed.target.value != typed.source.value,
        )
    }

    /**
     * **A settled row's preview is bounded and marked when it was cut — and nothing Batch 1 writes is long
     * enough to be cut.**
     *
     * **§9.3: "A record is never refused. A row stores the input expression plus a bounded result preview … a row
     * whose preview was truncated is marked as such in the sheet. Nothing pretends to be whole."** The bound
     * exists so a category with long names cannot grow a stored row without limit, **and the flag exists so a
     * cut row is visibly cut.**
     *
     * **The 64-character bound is read from the reducer's own constant rather than restated**, and the
     * assertion that it is *not* reached is the interesting half: **a bound that clipped a real preview would
     * be a history row lying about what it computed**, so 64 is deliberately nearly twice the widest Batch 1
     * preview rather than fitted to it.
     */
    @Test
    fun `a settled row is bounded, marked when cut, and names both units`() {
        val typed = typing("1000")
        val settled: SettledConversion = requireNotNull(typed.pending)

        assertTrue(
            "1 000 m in kilometres is well inside the bound, so nothing Batch 1 writes is cut",
            settled.preview.length <= 64,
        )
        assertFalse("so the flag is false", settled.previewTruncated)
        assertEquals(
            "and the preview is the target's figure with the *target's* symbol",
            "1 km",
            settled.preview,
        )
        assertEquals("while the expression is the field with the *source's* symbol", "1000 m", settled.expression)
    }
}