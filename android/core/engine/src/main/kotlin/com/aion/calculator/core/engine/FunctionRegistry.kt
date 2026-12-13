package com.aion.calculator.core.engine

import java.math.BigDecimal

/** Whether trigonometric arguments and results are degrees or radians. */
enum class AngleMode { DEGREES, RADIANS }

/**
 * State that survives between evaluations.
 *
 * The context exists so `e`, then `e^2`, then `e^3` refer to the same bindings, and so switching
 * the angle unit affects every function consistently. A variable is an ordinary name bound to a
 * value; the parser already guarantees variable names keep their case, so `X` and `x` are different
 * bindings.
 *
 * [angleMode] is a `var` and not a constructor-only choice because the spec's degree/radian toggle
 * is a *setting*, and [Engine] takes its context as a constructor parameter: a `val` would force a
 * caller to build a whole new [Engine] to switch units, silently discarding every name bound to the
 * old one. A `var` is safe because every trigonometry body reads `context.angleMode` when it is
 * called, not when the table is installed, so nothing has to be re-registered.
 */
class EvalContext(var angleMode: AngleMode = AngleMode.DEGREES) {

    private val bindings = mutableMapOf<String, BigDecimal>()

    fun bind(name: String, value: BigDecimal) {
        bindings[name] = value
    }

    fun lookup(name: String): BigDecimal? = bindings[name]

    /**
     * A copy of every binding, for the variables panel (Phase 4).
     *
     * **A copy and not the map, because the panel must never hold the context's own storage**: a
     * handed-out snapshot the caller could mutate would be a second writer the one-writer arrangement
     * exists to refuse, and a later bind here must not reach into a list already on screen. The values
     * are [BigDecimal]s, which are immutable, so copying the map is copying everything that can change.
     */
    fun bindingsSnapshot(): Map<String, BigDecimal> = bindings.toMap()

    /** Removes [name]'s binding, answering whether there was one to remove. */
    fun removeBinding(name: String): Boolean = bindings.remove(name) != null

    /** Drops every binding. The constants are untouched — they were never bindings to begin with. */
    fun clearBindings() {
        bindings.clear()
    }
}

/**
 * One callable name.
 *
 * [maxArgs] below zero means "no upper bound". [body] signals failure by throwing
 * [EngineException]; the evaluator converts that to an [ExpressionError] at the boundary, which is
 * why a function body never has to thread a `Result` through its own logic.
 *
 * **The body takes [Value]s and answers a [Value] (Phase 3, spec D9).** It was
 * `(List<BigDecimal>) -> BigDecimal` in Phase 1, and widening it here — rather than growing a
 * parallel registry for the complex and matrix families — is what keeps dispatch one path: the
 * forty-plus scalar registrations are wrapped once by [scalarBody] at registration time, so a
 * scalar function meets a non-scalar argument as `Domain("sin", "a matrix or complex value")`
 * without its own body knowing the other types exist.
 */
internal class FunctionEntry(
    val minArgs: Int,
    val maxArgs: Int,
    val doc: String,
    val body: (List<Value>) -> Value,
)

/**
 * The Phase 3 adapter: a `(List<BigDecimal>) -> BigDecimal` body becomes a
 * `(List<Value>) -> Value` body that requires every argument to be a [Value.Scalar].
 *
 * The refusal is [ExpressionError.Domain] and not a cast failure because the mathematics is the
 * thing that is undefined — `sin` of a matrix is not a representable number waiting to crash a
 * cast, it is a request outside the function's domain — and the reason string names what arrived so
 * the message reads the same whichever sibling was passed. **The name in the error is the
 * registration's own name**, so the adapter needs no per-site copy of it.
 */
internal fun scalarBody(
    name: String,
    body: (List<BigDecimal>) -> BigDecimal,
): (List<Value>) -> Value = { args ->
    Value.Scalar(body(args.map { it.scalarOrDomain(name) }))
}

/**
 * The scalar half of [Value.scalarOrDomain]: a [Value.Scalar] answers its number, anything else is
 * a [ExpressionError.Domain] carrying [name].
 */
internal fun Value.scalarOrDomain(name: String): BigDecimal = (this as? Value.Scalar)?.value
    ?: throw EngineException(ExpressionError.Domain(name, "a matrix or complex value"))

/** Throws [ExpressionError.Arity] unless the call site passed an acceptable number of arguments. */
internal fun checkArity(entry: FunctionEntry, name: String, got: Int) {
    val withinRange = got >= entry.minArgs && (entry.maxArgs < 0 || got <= entry.maxArgs)
    if (!withinRange) {
        throw EngineException(ExpressionError.Arity(name, entry.minArgs, entry.maxArgs, got))
    }
}

/**
 * The mathematical constants the spec names, keyed exactly as the user must type them.
 *
 * `π`, `e` and `φ` are **truncations** of the true values to thirty-five decimal places, and the
 * distinction is the whole point: a correctly *rounded* last digit would be a number the constant
 * exceeds, and a constant that exceeds the truth is one that reports a value nothing ever had. `π` was
 * already a truncation; `e` and `φ` were rounded up, which put them `2.24E-36` and `2.28E-36` above
 * the values they name, and the error was invisible at every place the engine shows a number —
 * [ENGINE_CONTEXT] keeps fifteen significant digits, and the error is in the thirty-fifth. Nothing in
 * the module pinned a constant's digits, only its key, so a typo in any of the five was as
 * invisible as a wrong one; `FunctionRegistryTest` now pins each against a reference computed to far
 * more digits than are kept here.
 *
 * `c` and `g` are exact by definition — the speed of light in a vacuum and standard gravity — so
 * they are written as the integers and decimal literals they are.
 */
internal val CONSTANTS: Map<String, BigDecimal> = mapOf(
    "π" to BigDecimal("3.14159265358979323846264338327950288"),
    "e" to BigDecimal("2.71828182845904523536028747135266249"),
    "φ" to BigDecimal("1.61803398874989484820458683436563811"),
    "c" to BigDecimal("299792458"),
    "g" to BigDecimal("9.80665"),
)

/**
 * The constants whose values are not real numbers — `i` today, and nothing else until a phase
 * names one (spec D1).
 *
 * **A second table beside [CONSTANTS] rather than a widening of it.** `CONSTANTS` is
 * `Map<String, BigDecimal>`, every one of its five values is exact in that type, and
 * `ConstantsTest` pins them against forty-five-digit references — widening the map's value type to
 * [Value] would put a cast in every existing reader and change the type of a table no real-valued
 * constant asked to change. `i` is `Complex(0, 1)`: exact, and impossible in the old table.
 *
 * **The user writes `i` alone or with an explicit `*`** — `3+4*i` — exactly as C7 ruled for `e`
 * (`2e3` is 2000; `2*e*3` uses the constant). `2i` is two identifiers and fails as `2e` fails,
 * which is the grammar holding still rather than a new rule.
 */
internal val VALUE_CONSTANTS: Map<String, Value> = mapOf(
    "i" to Value.Complex(BigDecimal.ZERO, BigDecimal.ONE),
)
