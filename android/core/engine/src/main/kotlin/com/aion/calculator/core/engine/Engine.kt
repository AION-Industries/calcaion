package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * The expression engine's public entry point.
 *
 * This is the only way `:app` should reach the engine, and this file is where the module's public
 * surface is decided. That surface is exactly, and with nothing else in it:
 *
 * - **Evaluating** — [Engine] and [bind], over the [EvalContext] and [AngleMode] that hold state
 *   between calls.
 * - **Converting** — [convert] between two [Unit]s, over the [UnitCatalog] that says which [UnitCategory]
 *   each belongs to. It is a named entry point rather than an expression for the reason in §5 of the
 *   design spec: `evaluate("value * factor")` would cost a `BigDecimal`→`String`→`BigDecimal` round trip
 *   per conversion, would put a locale decimal separator behind C4, and would report a unit overflow as a
 *   syntax error.
 * - **The result and its failures** — [Value], [ExpressionError], and [errorOrNull] to read an
 *   [ExpressionError] back out of a failed `Result`.
 * - **Arithmetic and display policy** — [ENGINE_CONTEXT], [CONVERSION_TOLERANCE] with
 *   [approximately], and [NumberFormatter].
 * - **Identity** — [EngineInfo], [engineName], [engineVersion].
 * - **Variables** — [isReservedVariableName], beside the bindings [EvalContext.bindingsSnapshot]
 *   hands out, so the variables panel (`VariablesCore` in `:app`) can refuse a constant's name
 *   without holding a copy of the tables that name lives in.
 *
 * Everything else is `internal` and stays that way: the tokenizer, the parser, the AST, the
 * function registry, the constant table, the error carrier, the `Double`-to-decimal widening, and the two
 * transform functions [convert] routes through — **which are the only things in the module that turn a
 * [UnitTransform] into arithmetic, and both are reached through [convert] alone.**
 *
 * [evaluate] never throws. A malformed expression comes back as a failed [Result], and the public
 * [ExpressionError] the UI can render is retrieved from it with [errorOrNull], with
 * [ExpressionError.Syntax.position] pointing at the offending character.
 */
class Engine(val context: EvalContext = EvalContext()) {

    private val functions = mutableMapOf<String, FunctionEntry>().also { FunctionRegistry.install(it, context) }

    fun evaluate(source: String): Result<Value> = Parser.parseSafely(source).fold(
        onSuccess = { expr -> Evaluator(functions, CONSTANTS, VALUE_CONSTANTS, context).evaluate(expr) },
        onFailure = { Result.failure(it) },
    )
}

/** Binds a value to a name, so later expressions can refer to it. */
fun Engine.bind(name: String, value: BigDecimal) = context.bind(name, value)

/**
 * Whether [name] belongs to the engine's constants (`π e φ c g i`) and so must never be a variable.
 *
 * **Beside the tables it protects, in this module, so there is exactly one copy of the list.** A binding
 * shadows a constant in `resolveVariable`, so binding `e` would silently replace Euler's number with
 * whatever the panel last typed; the variables panel asks here instead of keeping its own list to drift.
 */
fun isReservedVariableName(name: String): Boolean = name in CONSTANTS || name in VALUE_CONSTANTS
