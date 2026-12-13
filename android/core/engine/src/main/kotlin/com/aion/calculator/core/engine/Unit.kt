package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * How one unit becomes another, as a **sealed hierarchy with no flags**.
 *
 * ## Why sealed rather than `offset` and `reciprocal` booleans (design spec D7)
 *
 * **Two flags make a state representable that no unit in the table is in.** `offset != 0 &&
 * reciprocal == true` compiles, is constructible, and has no row anywhere in the seventeen categories —
 * and a constructible-but-meaningless state is exactly the thing a sealed hierarchy removes, because the
 * compiler then says a new shape needs a name and an argument. The codebase already uses sealed
 * hierarchies for [Value], [ExpressionError] and `:app`'s `CalculatorAction`, and this is the same
 * decision for the same reason.
 *
 * ## The three shapes, and what each says about the zero point
 *
 * - **[Scale] — the unit's zero is the base unit's zero.** `metre`, `litre`, `degree`.
 * - **[Affine] — the unit's zero is somewhere else entirely.** `°C`'s zero is 273.15 K, which is the
 *   whole reason temperature exists as a category.
 * - **[Reciprocal] — the quantity is inverted.** `L/100km` is `km/L`'s reciprocal, and no Batch-1 unit
 *   is one: the only reciprocal category is Fuel economy, which is Batch 4. **It is modelled now
 *   because Batch 1 has to prove the model handles a category whose factors are *not* all a
 *   multiplication**, and it is modelled here rather than added in Batch 4 because adding a case to a
 *   sealed hierarchy later is a breaking change to every `when` over it — this project has already
 *   accepted that churn once, for `ExpressionError`, and would rather pay it while the surface is new.
 *
 * ## Why `°R` is a [Scale] and not an [Affine] whose offset happens to be zero
 *
 * **It is the whole argument for the sealed form over the flagged one.** Rankine's zero is absolute
 * zero, so its offset is genuinely zero — **and a `Affine(factor, 0)` would be a second spelling of
 * `Scale(factor)` with nothing to say.** Under the sealed model a reader of the table *sees* which
 * units have a zero-point shift and which do not, instead of inferring it from a number that happens to
 * be zero, and a rule that can be inferred from a value is a rule that can be got wrong by writing zero
 * where a scale was meant.
 */
sealed interface UnitTransform {

    /**
     * `x · f` on the way to the base unit and `b / f` on the way back.
     *
     * **[f] is "base units per one of me", not the other way round.** It is fixed by
     * [UnitTransform.toBase] being a multiplication, and it is worth stating because the reciprocal
     * reading is the easy mistake: `metre`'s factor is `1`, `foot`'s is `0.3048` (feet are shorter), and
     * `light-year`'s is `9 460 730 472 580 800` (light-years are much longer). **A reader who has to
     * work out which way round a number goes has a table they cannot check.**
     */
    data class Scale(val factor: BigDecimal) : UnitTransform

    /**
     * `(x + o) · f` on the way up and `b / f − o` on the way back.
     *
     * **The offset applies to the value before the scale, and after the divide on the way down** — which
     * is what [toBase] and [fromBase] below spell out in full, because it is the single most likely
     * source of a wrong answer in this whole feature and the roadmap's risk table names it.
     */
    data class Affine(val factor: BigDecimal, val offset: BigDecimal) : UnitTransform

    /**
     * `f / x` on the way up and `f / b` on the way back — the two directions are the same operation,
     * which is the defining property of an inversion.
     *
     * **[f] is a positive scale on the base quantity and it is not a unit conversion at all**: converting
     * `100 km/L` to `L/100km` divides by the base value and multiplies by 100, which is why this reads
     * `f / x` rather than `x · f`. A reciprocal is the one transform whose direction is not "multiply by
     * a factor on the way up", and writing it as `Scale(1/f)` would be wrong in the second direction
     * only — the worst kind of near-miss.
     */
    data class Reciprocal(val factor: BigDecimal) : UnitTransform
}

/**
 * One measurement unit: how it is written, what it is called, how it becomes the category's base unit,
 * and how precisely it is shown.
 *
 * ## It is a **value** and not a lookup key, and the difference is load-bearing
 *
 * **[§11's "Unknown unit symbol — unrepresentable — `Unit` is a value, not a lookup" is the reason this
 * type has no `id` and no `companion` registry.** A `Unit` is compared, passed and stored; it is never
 * resolved *out of* a table by name. The consequence is that a unit which is not in the catalog has no
 * defined conversion — [convert] answers `ExpressionError.UnitMismatch` for it rather than falling back
 * to something plausible, and the reason it knows a unit is a category member at all is
 * `UnitCatalog.categoryOf`, which asks the catalog by **value** and not by symbol.
 *
 * **Value equality rather than symbol equality is that lookup's whole content, and it answers the alias
 * question the roadmap raises twice** ("`m` is metre and also minute and also mile in some locales",
 * and open item I2's "match on `id` and `name`, never `symbol`"). **A `Symbol`-keyed map cannot hold both
 * `m` (metre) and `min` (minute) without a namespace, and a value-keyed one can, because the two units
 * differ in every field but the string.**
 *
 * ## [exact] means "built only from exact defining constants", and that is **not** what most readers
 * assume
 *
 * **It does not mean the stored digits are exact.** The two are separate facts and this field carries
 * only the first:
 *
 * - **psi** is defined as lbf/in², both exact, so psi is *definitional* — yet the quotient is a
 *   non-terminating rational and the `BigDecimal` in the table is necessarily an approximation.
 * - **`gal (US)` is the opposite case**: 231 in³ is exact and 231 × 0.016387064 is exact too, so that one
 *   genuinely terminates.
 * - **`°F` is the clean example of the distinction.** Its *definition* is exact — 180 °F spans exactly
 *   100 °C, so the scale is exactly 5/9 and the offset is exactly 459.67 — while 5/9 does not terminate,
 *   so the stored factor is 5/9 at [ENGINE_CONTEXT]'s fifteen significant digits. **Exact definition,
 *   inexact storage.**
 *
 * **So [exact] is a statement about the definition and [displaySignificant] is a statement about the
 * storage, and the second is computed from the first by [of]** — see its own KDoc.
 */
data class Unit(
    /** What the user reads beside the number: `km`, `°C`, `gal (US)`, `′`. Never used for lookup. */
    val symbol: String,

    /** The spelled-out name: `kilometre`, `degree Celsius`. Drawn under the symbol in a unit row. */
    val name: String,

    /** How this unit becomes its category's base unit, and how the base unit becomes it. */
    val transform: UnitTransform,

    /**
     * Whether this unit is built only from exact defining constants — **and not whether the digits
     * stored in [transform] are exact**, which is a different fact; see the class KDoc.
     *
     * **`°F` is `true` and `pc` is `false`, and both answers are load-bearing.**
     * 5/9 is an exact *definition* that does not terminate, while parsec is `AU × 648000/π` and π is
     * irrational, so no finite digit count would be exact even in principle. **The field exists because
     * those two situations need different display widths and nothing else distinguishes them.**
     */
    val exact: Boolean,

    /**
     * How many significant digits a row formatted in this unit shows — **derived from [exact] by [of] and
     * asserted across the whole table by the engine's tests, never written by hand.**
     *
     * **Twelve for an exact factor, ten for an inexact one**, and both numbers are inside
     * `NumberFormatter.MAX_DISPLAY_DIGITS` (= [ENGINE_CONTEXT]'s 15), which is what lets a unit row
     * format through the app's existing `DisplayPolicy(significantDigits = this, exact = false)` with no
     * clamp and no new display type.
     *
     * **It stays a constructor property rather than becoming a computed `get()` because §4's data model
     * puts it here, and because a computed property would have quietly removed the possibility of a
     * caller disagreeing with the rule.** What makes the rule real is that the whole table is built by
     * [of] and that `UnitTableTest` walks every row asserting `displaySignificant ==
     * if (exact) 12 else 10` — so a hand-written literal fails the build rather than shipping.
     */
    val displaySignificant: Int,
) {
    init {
        require(symbol.isNotEmpty()) { "a unit with no symbol cannot be drawn" }
        require(name.isNotEmpty()) { "unit $symbol has no name to draw under its symbol" }
        require(displaySignificant in 1..NumberFormatter.MAX_DISPLAY_DIGITS) {
            "unit $symbol asks for $displaySignificant significant digits, which is outside " +
                "1..${NumberFormatter.MAX_DISPLAY_DIGITS}, the engine's own arithmetic precision"
        }
        // **The scale is positive and non-zero, and this is a contract rather than a style rule.**
        //
        // `BigDecimal.divide` throws `java.lang.ArithmeticException` on a zero divisor, and it does so
        // *below* the engine's boundary — so a row with `Scale(0)` would make `convert` throw rather than
        // return a failed `Result`, which is C1's exact prohibition and a break no JVM test would
        // otherwise catch. A negative factor is refused for the neighbouring reason: a conversion
        // multiplies magnitudes, and a factor that flips a sign is a row that cannot mean what it says.
        //
        // **A `Reciprocal` factor of zero is allowed and a `Scale`/`Affine` factor of zero is not**,
        // because the two are genuinely different: `Reciprocal(0)` divides by its argument and is defined
        // everywhere, while `Scale(0)` is a unit that is zero of its base and so cannot be inverted back.
        val usable = when (val t = transform) {
            is UnitTransform.Scale -> t.factor.signum() > 0
            is UnitTransform.Affine -> t.factor.signum() > 0
            is UnitTransform.Reciprocal -> t.factor.signum() >= 0
        }
        require(usable) { "unit $symbol has a scale of $transform, and a unit that cannot be inverted is not a unit" }
    }

    companion object {

        /**
         * Significant digits for a unit built from exact constants.
         *
         * **Every digit in such a factor is meaningful, so twelve is well past any human need and well
         * inside the fifteen the engine computes with** — and the two figures are chosen for different
         * reasons, which is why neither is derived from the other. Twelve is not "half of fifteen": it is
         * the widest count that is still comfortably inside `MAX_DISPLAY_DIGITS`, so a future raise of
         * [ENGINE_CONTEXT] does not immediately put this outside the range `DisplayPolicy` refuses.
         */
        const val EXACT_DISPLAY_SIGNIFICANT = 12

        /**
         * Significant digits for a unit built from an inexact constant, and **two fewer than the exact
         * case because digits past the factor's own precision are noise rather than information.**
         *
         * A `rad` row at twelve digits would print two digits that come from `0.017453292519943295`
         * being a truncation of an irrational rather than from the quantity. **The count is a statement
         * about the factor, not about the magnitude**, which is exactly why significant digits and not
         * decimal places: one count per unit covers every magnitude, so `1 m` in parsecs and `1 pc` in
         * metres both render at ten digits without a per-range table.
         */
        const val INEXACT_DISPLAY_SIGNIFICANT = 10

        /**
         * A unit with its [displaySignificant] computed from its [exact] flag — **and the only
         * constructor the catalog uses.**
         *
         * **Rule 7 forbids magic numbers, and a hand-tuned digit count per row is 142 opportunities to be
         * wrong.** §6.4 states the rule and this is the rule: the whole table is written through here, so
         * there is exactly one expression relating `exact` to a display width in this project, and
         * `UnitTableTest` holds every row to it.
         */
        fun of(
            symbol: String,
            name: String,
            transform: UnitTransform,
            exact: Boolean,
        ): Unit = Unit(
            symbol = symbol,
            name = name,
            transform = transform,
            exact = exact,
            displaySignificant = if (exact) EXACT_DISPLAY_SIGNIFICANT else INEXACT_DISPLAY_SIGNIFICANT,
        )
    }
}

/**
 * A measurable quantity and its complete, self-contained set of units.
 *
 * ## [units] carries the base unit rather than the base unit being named separately
 *
 * **[baseSymbol] is the *name* of the base unit and [base] is the value it resolves to**, and the two are
 * not redundant: a category whose units list did not contain its own base could not convert anything, and
 * the `init` below turns that from a runtime surprise on first use into a failure when the table is
 * built. **The base unit is a row like any other, which is what makes "one base per category" data
 * rather than a convention** — and it is why adding a category is one `UnitCategory(...)` call and no
 * other code at all.
 *
 * ## [id] is the disambiguator, and it is never a display string
 *
 * **The roadmap raises the alias problem twice** — "`m` is metre and also minute and also mile in some
 * locales" and I2's "match on `id` and `name`, never `symbol`" — and [id] is the answer: `length`,
 * `temperature`, `volume`, `angle`. **It is a lower-case ASCII slug rather than a display name so that a
 * picker can match on it and a stored row can key on it** (§9.1's composite key is exactly this), and it
 * is deliberately *not* the name: `Length` and `length` differ by one capital, and a key that is a
 * display string is a key that changes when the app is retitled.
 */
data class UnitCategory(
    val id: String,
    val name: String,
    val baseSymbol: String,
    val units: List<Unit>,
) {
    init {
        require(units.isNotEmpty()) { "category $id has no units, so it can convert nothing" }
        require(units.any { it.symbol == baseSymbol }) {
            "category $id names $baseSymbol as its base but its units are " +
                "${units.map { it.symbol }}, and a category without its own base unit cannot convert"
        }
        require(units.map { it.symbol }.distinct().size == units.size) {
            "category $id has two units sharing a symbol: ${units.map { it.symbol }}. A symbol is what a " +
                "user reads beside a number and is never a key, so a duplicate is two rows the picker " +
                "cannot tell apart rather than an error the arithmetic will catch."
        }
    }

    /**
     * The unit every conversion in this category passes through.
     *
     * **Derived from [units] rather than stored, and the derivation is the guarantee**: there is no way
     * for the base to disagree with the list because there is no second copy of it. The `init` above has
     * already proved a unit with this symbol exists, so the `first` cannot come up empty — **which is why
     * this is not a nullable or an `error()`**, and why `UnitCategoryTest` can assert a category's base is
     * a member of its own units rather than merely that the name resolves.
     */
    val base: Unit get() = units.first { it.symbol == baseSymbol }

    /** The unit with [symbol], or `null` when this category has none — for a picker, never for arithmetic. */
    fun unit(symbol: String): Unit? = units.firstOrNull { it.symbol == symbol }
}