package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.ExpressionError
import com.aion.calculator.core.engine.Unit
import com.aion.calculator.core.engine.UnitCatalog
import com.aion.calculator.core.engine.UnitCategory
import com.aion.calculator.core.engine.UnitTransform
import com.aion.calculator.core.engine.Value
import com.aion.calculator.core.engine.approximately
import com.aion.calculator.core.engine.convert
import com.aion.calculator.core.engine.errorOrNull
import java.math.BigDecimal

/**
 * One converted figure, **as the three strings a row draws and nothing else.**
 *
 * ## Why the *number* is not here
 *
 **The rows are formatted once, in [ConvertCore.recompute], and this class is what comes out of it.** That is
 * the same arrangement `CommittedResult` and `CalculatorUiState.result` already have in this module — the
 * state's job is to carry the string the display draws, **because a `BigDecimal` cannot survive a rotation
 * and re-formatting on read would let a row disagree with the screen it came from.** §10 adds the reason it
 * is formatted *there*: a row is formatted at **its own unit's** `displaySignificant`, so the count is a
 * property of the unit and not of the state or of the screen.
 *
 * **[EMPTY] is a real value and not a `null`, and its `value` is the empty string rather than `"0"`.**
 * A row that failed must **not** draw a zero: `0 m` is a claim about the world and `0` here would be a
 * claim about nothing, **which is the WinForms "1 mg displayed as 0" defect arriving through the error
 * path.** A blank cell is not a false number; a `0` is.
 */
internal data class ConvertedUnit(
    /** What a user reads: `km`, `°C`, `gal (US)`. */
    val symbol: String,
    /** The spelled-out name beneath it: `kilometre`, `gallon (US)`. */
    val name: String,
    /** The figure at this unit's own `displaySignificant`, or `""` when the conversion failed. */
    val value: String,
) {
    companion object {
        /**
         * The row a failed conversion draws, **and it is one shared instance so seventeen of them are
         * seventeen references to one value rather than seventeen allocations of the same emptiness.**
         */
        val EMPTY = ConvertedUnit(symbol = "", name = "", value = "")
    }

    /**
     * This row with no figure on it, **and it keeps its symbol and its name.**
     *
     * **The identity is the half a failure must not take away.** A blank row reading `km` is a statement
     * about *which unit did not convert*; **a row reading nothing at all is a rendering bug**, and a list of
     * seventeen anonymous blanks is a list a user cannot read at all.
     */
    fun withoutValue(): ConvertedUnit = if (value.isEmpty()) this else copy(value = "")
}

/**
 * What the screen knows, **and every field of it is either what the user did or what the engine answered.**
 *
 * ## Nothing here is a view type
 *
 **No design-system model is held**, because `CalculatorUiState`'s seven fields are the same kind of thing
 * and its KDoc rules out a field that duplicates something derivable. **[ConvertScreen] maps this to
 * `ConverterHeroModel` and `ConversionRowModel` at the display edge**, which is where every other mapping in
 * this app happens.
 *
 ## The two counters exist only so the screen can key an **infrequent** transition, and this is why they
 are counters rather than flags
 *
 **[swapTick] and [promoteTick]** are bumped by the two events §8.3 animates — a swap and a unit promotion —
 **and by nothing else.** `AnimatedContent` compares its target state by equality, so a `Boolean` flag would
 animate on the first `true` and on no subsequent one; **a counter gives every event its own transition and
 makes a second swap animate while the first is still running**, which is §8.2's interruptibility arriving
 * for free rather than being written.
 *
 **They are the only fields here that are not a fact about the conversion**, and that is honest: they are a
 * fact about *what the user just did*, which is not derivable from the values themselves — `1000 km` before
 * and `1000 km` after a swap-and-back is the same state and a different pair of events.
 *
 ## [pending] is the row still being edited, and it is `null` while nothing has been typed
 *
 **§9.1 makes "one row per settled conversion, not per keypress" a rule rather than a gesture, and [pending]
 * is that rule's whole mechanism.** It carries the row the current field describes; the screen debounces it
 * and writes it once the user stops typing; **[settled] carries a row that must be written *now*** because
 * the identity pair it was keyed on has ended. **Two fields rather than one because they are two different
 * things** — one is "still being edited" and one is "finished", and a single nullable field could not say
 * both without a flag beside it.
 *
 ## [error] is the engine's own error, and §11's five rows are all it can ever be
 *
 **Non-numeric input is refused by [ConvertInput] at the key** rather than becoming an error string beside a
 * value, **and a `0` source in Fuel economy is [ExpressionError.DivisionByZero] and never an `∞`** — which
 * is C8 and is unreachable in Batch 1 because the only reciprocal category is Batch 4. `UnitMismatch` is
 * reachable: [ConvertCore] resolves units through [UnitCategory.unit], so a symbol the current category does
 * not contain is a real answer rather than a claim.
 */
internal data class ConvertUiState(
    /**
     * The category's own `id` — a slug, never a caption. §9.1's identity pair, first half.
     *
     * **Empty until a category is selected, and that is deliberate rather than a convenience.** An earlier
     * version defaulted this to [DEFAULT_CATEGORY_ID], which made `ConvertUiState()` a state that *claimed* a
     * category while its rows, source and target were still empty. `selectCategory` opens on the catalog's
     * answer, and it refuses to act when the category is already the one asked for — so the opening reduction
     * matched the guard, returned the state untouched, and **the converter opened with no rows at all.** That
     * reached the real screen, not only the tests: `ConvertViewModel.initial()` performs exactly this
     * reduction.
     *
     * **So an unopened converter says it has no category, and the first `SelectCategory` always differs from
     * what it finds.** A state that describes itself accurately before it has been built is worth one extra
     * dispatch; a state that lies about itself is worth none.
     */
    val categoryId: String = "",
    /** The source unit's `symbol`, which [UnitCategory.unit] resolves. §9.1's identity pair, second half. */
    val fromSymbol: String = "",
    /** The target unit's `symbol`. Not part of the identity pair — see [ConvertCore.selectTargetUnit]. */
    val toSymbol: String = "",
    /** The field as typed: an optional leading `-`, the digits, at most one `.`. See [ConvertInput]. */
    val input: String = "",
    /**
     * The field's own figure, **at the source unit's display width.**
     *
     * **It is a separate field rather than "the row whose symbol is [fromSymbol]", and the reason is that
     * the row is derived from the *conversion*, which can fail, while this cannot.** §7.1's diagram puts a
     * figure in the source hero above a figure in the target hero, **and the source one is the user's own
     * number** — so it has to be there whether or not the conversion to the target worked. **A source hero
     * that went blank because the *target* failed would be a blank where the user's own input is, which is
     * the one place a figure must never be missing.**
     *
     * **It is the identity conversion and nothing else**, formatted at [fromSymbol]'s own
     * `displaySignificant` like every other figure — so a `m` source shows twelve digits and a `pc` source
     * ten, for the reason §7.4 gives for the list.
     */
    val source: ConvertedUnit = ConvertedUnit.EMPTY,
    /** The figure in [toSymbol], at that unit's `displaySignificant`. */
    val target: ConvertedUnit = ConvertedUnit.EMPTY,
    /** Every unit of the category with the field's value in it, in the category's own order. */
    val rows: List<ConvertedUnit> = emptyList(),
    /** The engine's own reason there is no answer, or `null` for the ordinary case. */
    val error: ExpressionError? = null,
    /** How many swaps have happened. See the class KDoc. */
    val swapTick: Int = 0,
    /**
     * Which way the last swap travelled: `+1` or `-1`, alternating. See [ConvertCore.swapState].
     *
     * **The invariant is a parity, and it is the whole of what this field is:** it is `+1 × (-1)^swapTick` —
     * **`+1` after an even number of swaps, `-1` after an odd one** — because the state opens at `+1` and
     * [ConvertCore.swapState] writes `-state.swapDirection`.
     *
     * **So it is not "which way this swap went", it is "which way this swap went relative to the one before
     * it", and two swaps return it to `+1` exactly as no swaps would.** That is not a defect to be tidied away:
     * a swap is its own inverse, so there is no direction to read off one, and a field that tracked absolute
     * direction would have to know where the heroes started — which is [swapTick]'s job and this field's
     * non-job. §8.2's interruptibility is `AnimatedContent`'s, and a token reading this field is what makes two
     * consecutive swaps travel visibly apart.
     */
    val swapDirection: Int = 1,
    /** How many times a unit has been promoted into the target hero. See the class KDoc. */
    val promoteTick: Int = 0,
    /** The row the current field describes, or `null` while the field is empty. */
    val pending: SettledConversion? = null,
    /** A row that must be written **now**, because its identity pair has ended. */
    val settled: SettledConversion? = null,
)

/**
 * A settled conversion as the row stores it, **and it is a `core/` type rather than a `history/` one.**
 *
 * **The dependency direction is the reason and it is the same one `CommittedResult` already argues.** The
 * `history` package imports `core` — `HistoryRow.of` takes a `CommittedResult` — **so a `core` type that
 * named `ConversionRow` would close a cycle between two packages in the same module**, and a cycle is how a
 * second answer to one question gets written. `ConvertCore` therefore hands out the *data* and
 * `ConversionRow.of` is the one place that turns it into a row, **exactly as `HistoryRow.of(commit, …)` is
 * the one place that turns a `CommittedResult` into a history row.**
 *
 * **[expression] is the field and the source unit, and [preview] is the figure and the target unit.** Two
 * strings rather than one composed sentence, because §9.3's rule is that a row stores *the input expression*
 * plus *a bounded result preview* and a row that is re-parsed on read would be a row whose two halves came
 * from two different moments.
 *
 * **[previewTruncated] is a field and not something the reader infers**, per §9.3: *"A row whose preview was
 * truncated is marked as such in the sheet. Nothing pretends to be whole."* A preview that is quietly short
 * is a preview that lies.
 */
internal data class SettledConversion(
    val categoryId: String,
    val fromUnitSymbol: String,
    val expression: String,
    val preview: String,
    val previewTruncated: Boolean,
)

/**
 * Everything that can change the converter's state, **and the keypad's keys are not among them.**
 *
 * **A key press is not an action here; the characters it inserts are.** Design spec §4.8's rule is that
 * dispatch is on a semantic role and never on a caption, and **the whole of `ConvertScreen`'s job is
 * turning the design system's `KeySpec` into one of these before anything reads it.** `ConvertKeypad`'s
 * positional map is that translation, and `ConvertKeypadTest` pins it against the design system's own
 * table — **so a designer who moves `AC` breaks a test rather than the clear key.**
 *
 * **[Clear] and [Backspace] are here and [Equals] is not**, because §9.1 says so: the result is already on
 * screen, so a commit key would be a control that does nothing. **There is no action to settle a row
 * either**, and that is the same decision seen from the other side: settling is a rule about the identity
 * pair, not a thing a user performs.
 */
internal sealed interface ConvertAction {
    /** One digit, `'0'` to `'9'`. A `String` here would be a second way to spell the same key. */
    data class InsertDigit(val digit: Char) : ConvertAction

    /** A decimal point. Refused by [insertConvertDecimal] when the field already has one. */
    data object Decimal : ConvertAction

    /** The sign, toggled. */
    data object ToggleSign : ConvertAction

    /** The last character. */
    data object Backspace : ConvertAction

    /** The whole field, and the only destructive key in this app. */
    data object Clear : ConvertAction

    /** The two heroes exchange places and the value is preserved. See [ConvertCore.swapState]. */
    data object Swap : ConvertAction

    /** A category `id`. Refused for an id no category carries. */
    data class SelectCategory(val categoryId: String) : ConvertAction

    /** A unit `symbol` in the current category, as the source. Settles the old row. */
    data class SelectSourceUnit(val symbol: String) : ConvertAction

    /** A unit `symbol` in the current category, as the target. Promotes, and settles nothing. */
    data class SelectTargetUnit(val symbol: String) : ConvertAction
}

/**
 * What one reduction produced: the new state, and **whether the reduction settled anything.**
 *
 * **A `Boolean` and not the row, and the reason is that the row is already in the state.** Every settling
 * arm puts its [SettledConversion] on `ConvertUiState.settled` **and** reports that it did — **so a caller
 * that read the row twice could read two different things**, and one that read it once could miss it
 * entirely. **The flag is the difference between "there is a row on the state" and "there is a row the
 * caller has not written yet"**, and that is a fact about the reduction rather than about the state.
 *
 * **One flag and not a list, because no reduction settles two rows.** A category switch and a source-unit
 * switch are separate presses; a reduction that did both would be two actions in one, and the
 * [ConvertAction] arms are one action each.
 */
internal data class ConvertReduction(
    val state: ConvertUiState,
    val didSettle: Boolean = false,
)

/**
 * The converter, as one function of `(state, action)` — beside [CalculatorCore], in the same package, and
 * for the same reason.
 *
 * ## Why it is in `core/` rather than in a package of its own
 *
 **Design spec §3: it is a pure reducer with no coroutine and no Android reference, which is exactly what
 * [CorePurityTest] already byte-scans** — so it is covered by the existing three assertions and their
 * positive control with **no new test infrastructure.** A separate package would have needed a second purity
 * test checking the same three things, **and two definitions of where the core lives is two answers to it.**
 *
 ## It owns **no** conversion arithmetic, and C9 is what that means
 *
 **Every figure on the screen comes from [Engine.convert] — with one recorded exception.** This class parses the field, formats the
 * results and decides what changes when; **it never multiplies by a factor, never subtracts an offset and
 * never divides** — **because the arithmetic is the engine's and the whole of D4 is that a conversion is a
 * named entry point rather than `evaluate("value * factor")`.** A second calculation path is a second set of
 * bugs, which is cross-phase rule 2 and the reason [DisplayPolicy] is not touched here either (§10).
 *
 * **The exception is currency, and it is membership rather than arithmetic.**
 * [Engine.convert] refuses a unit outside the engine's own catalog by design — §11's
 * "unrepresentable" arriving as a runtime answer — and Phase 5's ruling keeps the offline rate
 * table in `:app` ([CurrencyCatalog]) so the engine's public surface does not change. So for
 * currency units only, [convertCurrency] re-walks the engine's own Scale route — multiply into
 * the USD base, divide out — at [ENGINE_CONTEXT]. One category, one documented place, pinned by
 * `CurrencyCatalogTest`; every other figure on this screen remains the engine's alone.
 *
 ## The engine is read, and the context is not, and that is a rule rather than an accident
 *
 **[One [Engine] for this object's lifetime, for [CalculatorCore]'s reason**: `Parser.parseSafely` resets
 its own token cursor per parse, and building an engine per keystroke would be pure cost on a path that runs
 once per unit of a category on every digit.
 *
 **The [EvalContext] is taken and then never read.** Conversion is pure arithmetic and needs no angle mode,
 **and this class deliberately never writes the context the way `CalculatorCore.evaluate` does** — **because
 * a converter does not evaluate an expression, so there is nothing in its state for a context to be stale
 * about.** The constructor takes one only because [Engine]'s constructor requires it. `UnitCatalog
 * .categoryOf` is `internal` to the engine, **so this class resolves units through [UnitCategory.unit] by
 * symbol and never needs the catalog's reverse lookup** — which is also the resolution a picker hands it.
 *
 ## Nothing here animates, and that is structural rather than a promise
 *
 **Design spec §8.1: the source hero, the target hero and all seventeen list values are written straight to
 state with no animation on any code path.** This class returns **strings** and [Int] counters; it has no
 animation API, no coroutine and no clock, **so there is no code path on which a value could be animated even
 by accident.** The two counters exist only so the screen has something to key an *infrequent*,
 user-initiated transition on — §8.2's interruptibility is `AnimatedContent`'s, not this class's.
 */
internal class ConvertCore(context: EvalContext) {

    private val engine = Engine(context)

    /**
     * The only place the state changes.
     *
     * **Which arms recompute, and the rule behind the answers:**
     *
     * - **[InsertDigit], [Decimal], [ToggleSign], [Backspace] and [Clear] change the field**, so every
     *   figure on the screen moves. **They are the 3-to-10-updates-per-second path §8.1 is about**, and
     *   every one of them ends at [recompute].
     * - **[SelectCategory], [SelectSourceUnit] and [SelectTargetUnit] change which units are involved**, so
     *   the figures move too — and the two that change the **identity pair** (§9.1's `(categoryId,
     *   fromUnitSymbol)`) also **settle the row they were editing**, because a row is keyed on that pair and
     *   a row that is never written is a conversion the user did.
     * - **[Swap] changes both units *and* the value**, and it is the one arm that cannot simply re-point:
     *   **the WinForms defect is "reversing a conversion destroyed the source value"**, so a swap has to
     *   carry the *converted* number into the new field. See [swapState].
     *
     * **[display] is not a parameter and neither is a precision, and that is the opposite of
     * [CalculatorCore.reduce].** §10 is explicit that `DisplayPolicy` is not touched in Phase 2 and that a
     * unit row formats at `DisplayPolicy(significantDigits = unit.displaySignificant, exact = false)` — **so
     * the count comes from the unit and there is no setting for a caller to forget to pass.** The
     * calculator's precision is a setting; a converter's is a property of the unit, **and a caller who could
     * override it would be able to draw `1 m` in parsecs at zero places.**
     */
    fun reduce(state: ConvertUiState, action: ConvertAction): ConvertReduction = when (action) {
        is ConvertAction.InsertDigit ->
            Reduce(state.copy(input = insertConvertDigit(state.input, action.digit)))
        ConvertAction.Decimal -> Reduce(state.copy(input = insertConvertDecimal(state.input)))
        ConvertAction.ToggleSign -> Reduce(state.copy(input = toggleConvertSign(state.input)))
        ConvertAction.Backspace -> Reduce(state.copy(input = backspaceConvertInput(state.input)))
        ConvertAction.Clear -> Reduce(state.copy(input = ""))
        ConvertAction.Swap -> swapState(state)
        is ConvertAction.SelectCategory -> selectCategory(state, action.categoryId)
        is ConvertAction.SelectSourceUnit -> selectSourceUnit(state, action.symbol)
        is ConvertAction.SelectTargetUnit -> selectTargetUnit(state, action.symbol)
    }

    /**
     * The swap, **and the one place a value moves rather than being re-pointed.**
     *
     * **The old target's figure becomes the new field, the two units exchange places, and the field is
     * rewritten from that figure rather than kept.** That is what "reversing preserved the source" means: a
     * converter's invariant is that the *quantity* survives a swap, **and the quantity after a swap is the
     * old target's number in the old target's unit** — so `1000 km → 621.371192237334 mi`, swapped, is
     * `621.371192237334 mi → 1000 km`.
     *
     * **The field is written from the *formatted* figure and not from the raw decimal, and the reason is
     * that the field is a display.** `1000` and `1 000` are one number and the painted hero shows one of
     * them; **keeping the raw string would leave the hero and the parser reading two different spellings of
     * one figure**, which is the `CommittedResult` KDoc's failure written a second time.
     *
     * **The old row is settled and a new one begins, which §9.1 states and the identity pair decides.**
     * `(length, km)` is settled and `(length, mi)` begins — **and that is the whole reason the pair exists
     * rather than a timestamp**: without a key change there is no way to know that "the row I was editing"
     * has ended.
     *
     * **[swapTick] increments and [swapDirection] flips, and the flip is what makes the travel visible.** A
     * swap is its own inverse, so there is no direction to read off it; **alternating is the smallest rule
     * that stops two consecutive swaps reading as one movement that stuttered**, and
     * `ConverterLayoutSample`'s KDoc is the other half of that argument.
     *
     * **A swap that cannot be performed leaves the state exactly as it was**, because the reverse arm has
     * failed and there is no target figure to carry: carrying the *old source* instead would destroy the
     * number, **which is the WinForms defect itself.**
     */
    private fun swapState(state: ConvertUiState): ConvertReduction {
        val category = categoryOf(state)
        val from = unitIn(category, state.fromSymbol)
        val to = unitIn(category, state.toSymbol)
        if (from == null || to == null) return ConvertReduction(state)
        // **An empty field is refused, and the reason is that there is no quantity to preserve.** Swap exists
        // because the WinForms defect was "reversing a conversion destroyed the source value", so it has to
        // carry the *converted* number into the new field — and with nothing typed there is no number to
        // carry, so the key would move nothing and read as broken. A user who wants the other direction taps
        // the target unit instead, which is a visible change.
        if (state.input.isEmpty()) return ConvertReduction(state)
        val reverse = convert(value(state.input), from, to)
        if (reverse is Failed) return ConvertReduction(state)
        val settled = state.pending
        val next = state.copy(
            fromSymbol = state.toSymbol,
            toSymbol = state.fromSymbol,
            // **The plain decimal and not `ConvertedUnit.value`, and the difference is the whole input
            // grammar.** That field is a *display* string — grouped, and scientific above 10^21 — so writing
            // it back into the field produced `"1,000"`, which `parseConvertInput` rejects outright (it
            // admits digits, one `.` and a leading `-`, and nothing else). The symptom was a swap that
            // silently emptied the field it was supposed to fill. **What the field stores is what was typed,
            // and a displayed figure and an editable field are different things.**
            input = (reverse as Converted).decimal.stripTrailingZeros().toPlainString(),
            swapTick = state.swapTick + 1,
            swapDirection = -state.swapDirection,
        )
        return Reduce(next).settling(settled)
    }

    /**
     * A new category, **and the two unit defaults are the category's first two units.**
     *
     * **The base unit and the one after it in the table, and the reason is [DEFAULT_TO_SYMBOL]'s** — the
     * same rule the converter opens on, so a category switch lands on the pair a fresh launch would.
     *
     **Why the table's symbols and not the previous ones kept where they fall.** `km` is not a temperature
     * unit, so carrying the symbols across a category change would leave the state naming a unit the new
     * category does not contain — **and §11's "unknown unit symbol — unrepresentable" would then be the
     * only honest answer available.** Taking the *position* and reading the *symbol* gives a category switch
     * a fresh, valid pair with no branch anywhere, which is cross-phase rule 1 applied to the picker's
     * semantics rather than to a table.
     *
     **Angle is the reason the second unit is not the first again**, and it is the category §6.1 put in
     * Batch 1 for exactly this: six units, **and a converter whose source and target are the same unit gives
     * the swap key and the unit picker nothing to do.**
     *
     **The field is cleared, and this is the one thing a category switch does that a unit switch does
     * not.** `1 000 m` means nothing in Temperature, **and carrying it would open the screen with a figure
     * the user cannot account for.**
     */
    private fun selectCategory(state: ConvertUiState, categoryId: String): ConvertReduction {
        val category = CONVERTER_CATEGORIES.firstOrNull { it.id == categoryId } ?: return ConvertReduction(state)
        if (category.id == state.categoryId) return ConvertReduction(state)
        val settled = state.pending
        val next = state.copy(
            categoryId = category.id,
            fromSymbol = category.baseSymbol,
            toSymbol = category.units[(category.units.indexOf(category.base) + 1) % category.units.size].symbol,
            input = "",
            promoteTick = state.promoteTick + 1,
        )
        return Reduce(next).settling(settled)
    }

    /**
     * A new **source** unit, **and the old row is settled because the identity pair has changed.**
     *
     * **The value survives, and that is what makes the control useful.** Choosing `m` as the source while
     * `1000 km` is the field means "let me express this in metres", **not "throw 1000 away"** — so the field
     * keeps its digits and the whole screen re-derives. §9.1's "switching the source unit settles the old
     * row and begins a new one" is about the *row*, not about the *number*, and the two are separate: the
     * row is keyed on the pair and the number is the user's work.
     *
     * **A symbol this category does not contain leaves the state alone rather than throwing.** The unit
     * comes from a picker over this same category so it cannot happen through the UI; **it can happen from a
     * restored state** whose symbol an older table no longer lists, **and a converter that throws on launch
     * because of a stale string is worse than one that opens on what it can still read.**
     */
    private fun selectSourceUnit(state: ConvertUiState, symbol: String): ConvertReduction {
        val category = categoryOf(state)
        if (symbol == state.fromSymbol || unitIn(category, symbol) == null) return ConvertReduction(state)
        return Reduce(state.copy(fromSymbol = symbol)).settling(state.pending)
    }

    /**
     * A new **target** unit — a promotion from the list or a pick from the unit sheet.
     *
     * **The field does not move and no row is settled, and both absences are the point.** The target does
     * not appear in §9.1's identity pair, **so choosing it cannot end the row the user is editing** — a
     * converter that settled on every unit pick would write a row per picker press, **which is the "per
     * keypress" the spec is explicitly against.** And the value is untouched because the target is where
     * the number *goes*.
     *
     * **[promoteTick] increments because this is the event §8.3's `unitPromote` belongs to.** It fires on a
     * target change and **not on the field changing**, which is the whole of that token's reason to exist: a
     * cross-fade belongs on a hero's unit *identity*, and sixteen heroes cross-fading on every keystroke
     * would be the failure its own KDoc rules out.
     */
    private fun selectTargetUnit(state: ConvertUiState, symbol: String): ConvertReduction {
        val category = categoryOf(state)
        if (symbol == state.toSymbol || unitIn(category, symbol) == null) return ConvertReduction(state)
        return Reduce(state.copy(toSymbol = symbol, promoteTick = state.promoteTick + 1))
    }

    /**
     * Every derived field, after any change that could affect one.
     *
     * **[target] and [rows] are formatted here and nowhere else, and every one of them at **its own unit's**
     * `displaySignificant`.** That is spec §7.4 in one sentence — *"Each row's value is formatted with that
     * unit's own `displaySignificant`, not the target unit's"* — **and it is why a `pc` row shows ten digits
     * where a `m` row shows twelve**, because `pc`'s factor is `AU × 648000/π` and digits past a truncated
     * irrational are noise. §6.4 is the rule and `Unit.displaySignificant` is where it lives.
     *
     * **[error] is the *first* failure in a fixed order — the target, then the rows — because one failure has
     * to be reported once rather than seventeen times.** A list of sixteen copies of "division by zero" is not
     * an error state, **and it is also unreachable today**: the target and the rows share one source value and
     * one category, so a failure in the target is a failure in every row. **The rows go blank rather than
     * repeating the message**, and `ConvertedUnit.EMPTY`'s KDoc is why a blank is not a `0`.
     *
     * **A failure clears [pending], and that is a decision rather than an omission.** A row records what the
     * user converted; **recording one whose answer could not be computed would put an empty preview in the
     * history**, and §9.3's "nothing pretends to be whole" is better served by not recording it at all than
     * by recording a blank.
     */
    private fun recompute(state: ConvertUiState): ConvertUiState {
        val category = categoryOf(state)
        val from = unitIn(category, state.fromSymbol)
        val to = unitIn(category, state.toSymbol)
        if (from == null || to == null) {
            // **The source survives only when the source is resolvable, and the distinction is not a
            // nicety.** An unresolvable *target* still leaves the user's own number meaningful — `1 000 m`
            // is true whatever the target is — so the source hero keeps its figure. An unresolvable
            // *source* means there is no unit to render the figure *at*, and keeping the previous row would
            // leave the hero reading `1,000` beside the word "metre" while the state names `°C`: a figure
            // attributed to a unit that is no longer the one in play. **Nothing on screen should name a unit
            // the state does not hold**, so the source goes blank with everything else.
            //
            // **Unreachable through the picker, which refuses an unknown symbol — so this is the restored-
            // state path, where an older table no longer lists what a saved state names.** A converter that
            // shows a stale label is worse than one that shows none.
            return blank(
                state,
                ExpressionError.UnitMismatch(category.name, state.fromSymbol, state.toSymbol),
                if (from == null) ConvertedUnit.EMPTY else state.source,
            )
        }
        val target = convert(value(state.input), from, to)
        if (target is Failed) return blank(state, target.reason, own(state, from))
        val converted = (target as Converted).value
        return state.copy(
            source = own(state, from),
            target = converted,
            rows = category.units.map { unit -> row(state.input, from, unit) },
            pending = settledFor(state, state.input, converted.value),
            error = null,
        )
    }

    /**
     * The field's own figure at [from]'s width, **and it cannot fail.**
     *
     * **A pure function of the field and the unit rather than a conversion**, because the identity
     * conversion would be a second way to say the same thing — and `ConvertCore`'s own KDoc records the
     * reason the engine routes base-to-base through the base rather than short-circuiting it. **Here there is
     * no *other* way to say it and no routing to make consistent**, so the honest shape is to format the
     * value once here and let the list find it among its seventeen rows.
     */
    private fun own(state: ConvertUiState, from: Unit): ConvertedUnit = ConvertedUnit(
        from.symbol,
        from.name,
        displayString(value(state.input), policyFor(from)),
    )

    /**
     * The screen's figures after a failure: **the target and every row keep their identity and lose only
     * their figure, and the reason is kept once.**
     *
     * **[withoutValue] rather than [ConvertedUnit.EMPTY] is the load-bearing call here** — see its KDoc. A
     * list of seventeen anonymous blanks is unreadable; a list of seventeen named blanks says *which* units
     * failed, which is the one thing the user could act on.
     *
     * **[source] is not blanked and [own] is a parameter rather than a call here**, because the source
     * figure is the user's own number and §7.1's diagram has it on screen whether or not anything else
     * worked. **A blank source hero would be a blank where the user's input is**, which is the one place a
     * figure must not be missing.
     */
    private fun blank(state: ConvertUiState, reason: ExpressionError, source: ConvertedUnit): ConvertUiState =
        state.copy(
            source = source,
            target = state.target.withoutValue(),
            rows = state.rows.map { it.withoutValue() },
            pending = null,
            error = reason,
        )

    /**
     * One unit's row, **formatted at that unit's own width.**
     *
     * **A failure keeps the row's identity and drops its figure**, and the reason is not repeated. See
     * [blank]: the target's failure already carries it, and seventeen identical messages would be a font
     * measurement rather than an error state.
     */
    private fun row(input: String, from: Unit, unit: Unit): ConvertedUnit {
        val outcome = convert(value(input), from, unit)
        if (outcome is Failed) return ConvertedUnit(unit.symbol, unit.name, "")
        return (outcome as Converted).value
    }

    /**
     * One conversion, **and the only arithmetic on this screen** — the engine's for its own
     * categories, [convertCurrency]'s replicated Scale route for currency (the class KDoc's
     * recorded exception says why the engine cannot be asked).
     *
     * **A value, or the engine's own reason there is none, and never a throw.** C1: `Engine.evaluate` never
     * throws and its failures are an [ExpressionError] in a failed `Result` — [convert] holds to that
     * **already**, and this reads the failure back with the published [errorOrNull] for the reason
     * `CalculatorCore.evaluate` gives: the throwable is the engine's `internal` `EngineException` and this
     * module cannot name it.
     *
     * **`approx` is carried on the success and read by nothing but the tests**, and that is deliberate: the
     * engine's relative tolerance is the one number that says whether a hand-computed expectation and this
     * answer agree, and **a tolerance written into each test is the magic-number sin `EngineContext`'s own
     * KDoc rules out.** The field is on the sealed result rather than on [ConvertedUnit] because
     * [ConvertedUnit] is a *display* value and a boolean about arithmetic has no business on one.
     *
     * **`NOT_A_SCALAR` is unreachable today and is kept anyway, for `CalculatorCore`'s stated reason**: a
     * silent wrong cast in a calculator is the worst failure mode available, and [Value] has one case now.
     */
    private fun convert(value: BigDecimal, from: Unit, to: Unit): Outcome {
        // **Currency is routed before the engine is asked, because the engine would refuse it.**
        // `Engine.convert` decides membership through `UnitCatalog.categoryOf`, and an app-only
        // unit belongs to no engine category — so asking would return `UnitMismatch` for every
        // currency pair by construction. Membership here is by value ([CurrencyCatalog.isCurrencyUnit]),
        // the engine's own test, so a hand-built unit that merely shares a symbol takes the engine
        // path and is refused there, as it should be.
        if (CurrencyCatalog.isCurrencyUnit(from) && CurrencyCatalog.isCurrencyUnit(to)) {
            return convertCurrency(value, from, to)
        }
        val outcome = engine.convert(value, from, to)
        val failure = outcome.errorOrNull()
        if (failure != null) return Failed(failure)
        val decimal = (outcome.getOrNull() as? Value.Scalar)?.value
            ?: return Failed(NOT_A_SCALAR)
        return Converted(
            ConvertedUnit(to.symbol, to.name, displayString(decimal, policyFor(to))),
            decimal.approximately(value),
            decimal,
        )
    }

    /**
     * A currency conversion, **the engine's Scale route walked for app-only units.**
     *
     * **Multiply into the USD base, divide out, at [ENGINE_CONTEXT]** — the engine's `Scale` arm
     * character for character, because the arithmetic is not new and must not become a second
     * answer to "how does a scale convert": a currency factor *is* a scale (dollars per unit),
     * so the route is the same route and only the membership test guarding it differs. The `as?`
     * refusals keep this class's never-throws shape and are unreachable while [CurrencyCatalog]
     * builds every unit as a `Scale`, which its construction asserts rather than this function
     * assuming.
     */
    private fun convertCurrency(value: BigDecimal, from: Unit, to: Unit): Outcome {
        val fromFactor = (from.transform as? UnitTransform.Scale)?.factor ?: return Failed(NOT_A_SCALAR)
        val toFactor = (to.transform as? UnitTransform.Scale)?.factor ?: return Failed(NOT_A_SCALAR)
        val decimal = value.multiply(fromFactor, ENGINE_CONTEXT).divide(toFactor, ENGINE_CONTEXT)
        return Converted(
            ConvertedUnit(to.symbol, to.name, displayString(decimal, policyFor(to))),
            decimal.approximately(value),
            decimal,
        )
    }

    /**
     * The row the current field describes, **and `null` while the field is empty.**
     *
     * **The empty-field rule is §9.1's "one row per *settled* conversion" arriving at the database.** A
     * converter that opened and wrote seventeen zero rows for a category nobody had looked at would fill the
     * history with conversions nobody made, **and `upsertConversion`'s cap would then spend its slots on
     * them.** So `pending` is `null` until the user types, and a cleared field clears it again.
     *
     * **[expression] is the field and the source symbol with one space between them, and [preview] is the
     * figure and the target symbol** — two strings, both bounded, both from this reduction rather than
     * recomputed on read.
     */
    private fun settledFor(state: ConvertUiState, input: String, preview: String): SettledConversion? {
        if (input.isEmpty()) return null
        // **`${state.x}` and not `$state.x`, and the braces are load-bearing.** A `$` template entry is the
        // dollar sign followed by a simple identifier and nothing else, so `"$state.toSymbol"` interpolates
        // *the state itself* — calling `toString()` on a `ConvertUiState` — and then appends the literal
        // characters `.toSymbol`. Every settled row therefore carried a whole recursive state dump in place of
        // a two-character unit symbol, and it still looked like a plausible string in a failure message, which
        // is why it survived as long as it did.
        val whole = "$preview ${state.toSymbol}"
        val cut = bounded(whole)
        return SettledConversion(
            categoryId = state.categoryId,
            fromUnitSymbol = state.fromSymbol,
            expression = "$input ${state.fromSymbol}",
            preview = cut,
            previewTruncated = cut != whole,
        )
    }

    /**
     * The category [state] names, **searching [CONVERTER_CATEGORIES] so currency resolves too**,
     * and [UnitCatalog.default] is the answer when the name is unknown to both lists — a restored
     * state naming a category no table carries opens on Length rather than throwing on launch.
     */
    private fun categoryOf(state: ConvertUiState): UnitCategory =
        CONVERTER_CATEGORIES.firstOrNull { it.id == state.categoryId } ?: UnitCatalog.default

    /** The unit with [symbol] in [category], **or `null` rather than an exception.** See [selectSourceUnit]. */
    private fun unitIn(category: UnitCategory, symbol: String): Unit? = category.unit(symbol)

    /** The field's number, **with an empty field reading as zero rather than as no answer.** */
    private fun value(input: String): BigDecimal = parseConvertInput(input) ?: BigDecimal.ZERO

    /** Reduce and recompute, in one call, **and every arm of [reduce] ends here except [swapState].** */
    private fun Reduce(state: ConvertUiState): ConvertReduction = ConvertReduction(recompute(state))

    /**
     * This reduction settled a row, **and it attaches the row that was already on the state.**
     *
     * **[ConvertCore.swapState] and the two selecting arms computed that row before they built the next
     * state**, because the row is keyed on the *old* pair and the new state has moved on. **So [settling]
     * only reports the event** — it does not compute anything — **which is what keeps the "was it settled"
     * answer and the "what was settled" answer from being two derivations.**
     */
    private fun ConvertReduction.settling(row: SettledConversion?): ConvertReduction =
        if (row == null) this else ConvertReduction(state.copy(settled = row), didSettle = true)

    private companion object {

        /**
         * §10's policy for a unit row: **[the unit's own `displaySignificant`] and no trimming.**
         *
         * **`exact = false` for the reason `DisplayPolicy.PUBLISHED` gives its own default**: trimming is the
         * published policy and exact mode is the departure from it. **A converter has no exact mode** —
         * §10.1's input-precision propagation is deferred and recorded — **so the second field is a constant
         * here rather than a setting, and there is nothing for a caller to pass.**
         */
        fun policyFor(unit: Unit): DisplayPolicy =
            DisplayPolicy(significantDigits = unit.displaySignificant, exact = false)

        /**
         * §9.3's bound on a stored preview, **and it is a bound on the *stored* copy rather than on what is
         * drawn.**
         *
         **64 characters, and the arithmetic behind it is the widest a Batch 1 preview can be.** A figure at
         * `pc`'s ten significant digits is about 14 characters with its exponent, a grouped `km` figure at
         * twelve is about 18, **and the longest target name Batch 1 carries is `fluid ounce (US)` at 15** —
         * so `18 + 1 + 15 = 34`. **64 is nearly twice the worst case, which is the right side to err on:** a
         * bound that clipped a legitimate preview would be a history row lying about what it computed, **and
         * §9.3's rule is that a record is never refused.**
         *
         **An ellipsis, and not a plain `take`:** §9.3 says a row whose preview was truncated is *marked as
         * such*, and a preview that ends mid-number with no mark is the thing that rule exists to prevent.
         * **[previewTruncated] carries the same fact as a field** so a sheet can show it without re-measuring
         * the string.
         */
        const val PREVIEW_MAX_CHARS = 64

        /** [whole] cut to [PREVIEW_MAX_CHARS], with an ellipsis so a cut preview is visibly cut. */
        fun bounded(whole: String): String =
            if (whole.length <= PREVIEW_MAX_CHARS) whole else whole.take(PREVIEW_MAX_CHARS - 1) + "…"

        /**
         * Unreachable today; see [convert]. **Exists so a future [Value] cannot be a wrong cast**, and it is
         * the shape `CalculatorCore`'s own `NOT_A_SCALAR` takes.
         */
        val NOT_A_SCALAR = ExpressionError.Syntax(0, "a number")
    }
}

/**
 * One conversion's answer: a drawn value, or the engine's reason there is none.
 *
 * **A sealed pair rather than a nullable [ConvertedUnit]**, because `null` would say "no answer" without
 * saying why, and §11's five rows are five different reasons a screen would draw. **`[approx]` is on the
 * success arm and nowhere else** — it is a fact about arithmetic rather than about a drawing, so it has no
 * business on [ConvertedUnit].
 */
private sealed interface Outcome

/**
 * The figure, **and whether it agrees with the input to within the engine's relative tolerance.**
 *
 * **[approx] is `false` where the two are different quantities on purpose**, and that is the second case in
 * `UnitConversionTest`: `convert(x, base, base)` is the identity, so a conversion that changes the
 * magnitude does not agree with its own input and the flag says so. **It is a diagnostic for the tests and
 * never a claim the screen draws**, which is why it lives here and not on [ConvertedUnit].
 */
private data class Converted(val value: ConvertedUnit, val approx: Boolean, val decimal: BigDecimal) : Outcome

/** The engine's own reason there is no answer. C1 says it is never a throwable. */
private data class Failed(val reason: ExpressionError) : Outcome

/**
 * The converter's opening state, **and it is [UnitCatalog]'s own answer rather than a copy of it.**
 *
 * **[DEFAULT_CATEGORY_ID] reads [UnitCatalog.default] rather than writing `"length"`,** so a change to the
 * catalog's opening category moves this with it. **A restated `"length"` would be a second answer to "which
 * category does the converter open on"** — and the catalog's own KDoc gives the reason it is a `get()`
 * rather than a `val` for exactly this reason.
 *
 * **A `get()` on each and not one `val` holding the category**, so a caller that reaches two of them can
 * never see a category and a symbol that disagree: every read asks the catalog again, **which is the same
 * "a property cannot be constructed inconsistent" argument `ToolDestination.live` makes.**
 */
internal val DEFAULT_CATEGORY_ID: String get() = UnitCatalog.default.id

/** See [DEFAULT_CATEGORY_ID]: the base unit is the source, because a converter that opens on a conversion of one. */
internal val DEFAULT_FROM_SYMBOL: String get() = UnitCatalog.default.baseSymbol

/**
 * See [DEFAULT_CATEGORY_ID]: the target is the unit **after** the base in the category's own table.
 *
 * ## Why "the next one in the table" and not a named unit
 *
 **This is cross-phase rule 1 applied to the converter's opening state rather than to a table.** Writing
 * `"km"` here would mean that a category change which made `km` nonsense — Temperature — left the converter
 * naming a unit it does not contain, and **the answer to that would have to be a branch per category,
 * which is the exact shape the WinForms defect had six copies of.** Reading the table instead gives a valid
 * pair for every category in the catalog, with no edit here at all.
 *
 ## The index-plus-one rule, and the wrapping

 **The base's own index, plus one, wrapping at the end of the list.** For Length that is `m` → `km`, which is
 **the pair §7.1's own diagram draws** and the most legible opening a converter can have. For Temperature it is
 `K` → `°C`, for Angle `°` → `′`, for Volume `L` → `m³`. **`indexOf` and not `first { … }` on the symbol**, so
 the answer is the base unit's *position* rather than a second spelling of the base — and `UnitCategory.base` is
 the catalog's own `get()`, so there is no copy of `baseSymbol` to fall out of step.
 *
 **A source and a target of the same unit is the failure this avoids**, and it is worth naming because it is
 not obvious: the converter would show one figure twice, the swap key would reverse nothing, and the unit
 picker would have nothing to change. **A category with one unit would wrap onto itself**, which is the one
 input this rule does not survive — and the smallest category in Batch 1 is Angle's six.
 */
internal val DEFAULT_TO_SYMBOL: String
    get() = UnitCatalog.default.let { category ->
        val base = category.units.indexOf(category.base)
        category.units[(base + 1) % category.units.size].symbol
    }