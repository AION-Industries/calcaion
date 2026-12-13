package com.aion.calculator.core.engine

/**
 * Every failure the engine can report.
 *
 * The engine throws [EngineException] internally and converts it to one of these at the boundary,
 * so no engine exception ever reaches a caller. `message` ships in the UI, so it must be written
 * for a user, not for a log.
 */
sealed interface ExpressionError {
    val message: String

    data class Syntax(val position: Int, val expected: String) : ExpressionError {
        override val message: String get() = "Expected $expected at position ${position + 1}"
    }

    data class UnknownIdentifier(val name: String) : ExpressionError {
        override val message: String get() = "Unknown name '$name'"
    }

    /** [max] of -1, or any other negative value, means "no upper bound". */
    data class Arity(val function: String, val min: Int, val max: Int, val got: Int) : ExpressionError {
        override val message: String
            get() = when {
                max < 0 -> "$function needs at least $min argument(s), got $got"
                min == max -> "$function needs $min argument(s), got $got"
                else -> "$function needs $min..$max argument(s), got $got"
            }
    }

    data class Domain(val function: String, val reason: String) : ExpressionError {
        override val message: String get() = "$function is undefined for $reason"
    }

    data object DivisionByZero : ExpressionError {
        override val message: String get() = "Division by zero"
    }

    data object NotFinite : ExpressionError {
        override val message: String get() = "Result is not finite"
    }

    /**
     * A conversion was asked for between two units that are not both in one category.
     *
     * **A named case rather than a fold into [Domain], and the reason is the same false [convert]'s
     * existence was written to avoid.** [Domain] is `function` plus a `reason`, and its copy is written
     * for a function called with an argument outside its domain — `log` of a negative number,
     * `arcsin` of two. A unit mismatch is none of those things: **it is a request the engine cannot
     * interpret at all**, and routing it through `Domain` would have produced the sentence
     * "convert is undefined for different categories", which names a *function* this engine does not
     * have and tells the user nothing about which two units were involved.
     *
     * **[category] is the name of the category the conversion was asked to happen in**, and it is a
     * `String` rather than a `UnitCategory` for two reasons that point the same way: `ExpressionError`
     * has to be constructible from outside a conversion — a screen or a test builds one to compare
     * against — and a `UnitCategory` would drag the whole unit table into every equality check on an
     * error. **The name is what a user can read**, which is what [message] is for.
     *
     * ## What this makes the compiler do, which is the point of adding a case
     *
     * **`ExpressionError` is sealed and the codebase favours exhaustive `when` with no `else`, so a
     * seventh case turns every such `when` red until it has been given an arm.** That is expected churn
     * rather than a design problem, and it is the mechanism that makes an unhandled error type a build
     * failure instead of a silent fallthrough.
     */
    data class UnitMismatch(val category: String, val from: String, val to: String) : ExpressionError {
        override val message: String
            get() = "Cannot convert $from to $to - they are not both measured in $category"
    }
}

/**
 * Internal carrier. Nothing outside `:core:engine` can name this type, because it is `internal` —
 * so a caller can neither throw it nor `catch` it by accident, and there is no route from outside
 * the module that produces one. What actually stops it from reaching a caller is the module edge:
 * the `*Safely` wrappers catch it and return a failed `Result`, and [errorOrNull] unwraps that into
 * the public [ExpressionError]. The lexical layer is `internal` for the same reason, so a caller
 * cannot bypass those wrappers and get a raw [EngineException] instead.
 *
 * The stack trace is suppressed because this is thrown for every malformed *keystroke* while the
 * user is typing, and the trace is never read: the whole payload is [error]. A suppressed trace
 * keeps a partially-typed expression from allocating one per character.
 */
internal class EngineException(val error: ExpressionError) :
    RuntimeException(error.message, null, false, false) {
    override fun fillInStackTrace(): Throwable = this
}

/**
 * Unwraps the [ExpressionError] behind a failed `*Safely` wrapper — the `internal`
 * [Parser.parseSafely] and [Tokenizer.tokenizeSafely].
 *
 * A `kotlin.Result` carries its failure as a [Throwable], and the only [Throwable] those wrappers
 * produce is the `internal` [EngineException] — which is why this extension has to be declared
 * here, inside the module where [EngineException] is visible, and nowhere else. It is the step that
 * turns the `Result` back into the public [ExpressionError] the UI stores in `UiState.error` and
 * marks with a caret at [ExpressionError.Syntax.position]. The safe wrappers and this extension are
 * one mechanism: keep them together.
 */
fun <T> Result<T>.errorOrNull(): ExpressionError? = (exceptionOrNull() as? EngineException)?.error
