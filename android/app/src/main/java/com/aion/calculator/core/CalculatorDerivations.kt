package com.aion.calculator.core

import com.aion.calculator.core.engine.ExpressionError

/**
 * The two derivations the reducer is built from, and the one error `=` reports for input the parser
 * cannot follow.
 *
 * **These were at the foot of `CalculatorCore.kt`, which was 524 lines after Task 6 and over the
 * project's 500 cap.** The split is by responsibility and the code already had the seam:
 * `CalculatorDerivationTest` is a third file whose own KDoc says *"`CalculatorCoreTest` is what the
 * *actions* do, `CalculatorCommitTest` is what `=` does, and this is what the two derivations do"* — and a
 * production file that answers the same question beside its test is where those three belong.
 *
 * **Nothing here is a reduction and nothing here touches the engine.** [withExpression] sets the text and
 * the caret and derives nothing; [displayExpression] builds the string the engine is handed. Both are
 * `CalculatorUiState` extensions in the same package, so moving them here changed no import and no
 * signature — which is the check a move like this needs.
 *
 * **[EXPRESSION_TOO_DEEP] is here for the third reason rather than the two obvious ones.** It is a value
 * the core hands to [CalculatorUiState.error], so it is the core's; it is a *sentence a user reads*, so it
 * is the only place in this package where prose about what a person sees is written next to the code that
 * produces it; and it names a limit of `:core:engine`, which this module does not own. **Its KDoc carries
 * the whole argument for why the message is a `Domain` and not a `Syntax`, and it is unchanged.**
 *//**
 * What `=` reports for an expression nested deeper than the parser can follow: `this expression is
 * undefined for nested too deeply to evaluate`.
 *
 * **A real [ExpressionError] and not a bare string, for the same reason [RESULT_TOO_WIDE] is one and
 * with the same consequence**: `Task 10` renders `ExpressionError.message` on the result line, so an
 * error invented here as text would be a second error channel that nothing downstream has to handle —
 * a screen switching on the type, a test matching on it, a message existing only where it was
 * written. `core/` is not this module's to change, so the kind had to be chosen from the six the
 * engine publishes.
 *
 * **[ExpressionError.Domain], and it is the one kind that is true here.** This is the same shape the
 * engine uses for a value that is computable and representable but outside what the operation will do
 * — `Domain("gcd", "an argument too large to reduce")`, `Domain("mod", …)` — and a bracketed `1`
 * nested two thousand deep is precisely that: perfectly well-formed, and outside what this parser will
 * follow. `function` is `this expression` because that is the thing being refused; the value has no
 * outcome *as a number*.
 *
 * **Not [ExpressionError.Syntax], which would be a lie.** There is no position to point at and nothing
 * about the nesting is malformed — the brackets all match, and the engine says so right up until it
 * runs out of stack. "Expected a value at position 1" would blame the user's first character for a
 * limit they cannot see.
 *
 * **The reason string is the message, so it is pinned by a test.** `Domain`'s own contract is
 * `"$function is undefined for $reason"`, so this sentence is what a user reads on screen.
 */
internal val EXPRESSION_TOO_DEEP =
    ExpressionError.Domain("this expression", "nested too deeply to evaluate")

/**
 * The caret, clamped, and the one derived-field clear a text change implies.
 *
 * **[error] is cleared and [result] is not.** An error is a response to a `=`, and the user has just
 * typed something else, so it no longer describes anything on screen. **The committed result is not a
 * response to the text** — it is the answer to the last `=`, and it stays until another `=`.
 */
internal fun CalculatorUiState.withExpression(text: String, cursor: Int): CalculatorUiState = copy(
    expression = text,
    cursor = clampCursor(text, cursor),
    error = null,
)

/**
 * The string the engine is given, which is not the string on screen: the derived brackets from design
 * §5.1 are inserted at the caret.
 *
 * **This is the only place [unclosedOpenParens] is used outside its own test**, and it is why a
 * half-typed `sin(4` evaluates at all instead of reporting a syntax error. **It is scoped to the
 * caret**, so the same string at cursor 0 evaluates as itself and fails — which is the half-open scan
 * doing its job rather than a bug at the boundary.
 */
internal fun CalculatorUiState.displayExpression(): String {
    val closers = ")".repeat(unclosedOpenParens(expression, cursor))
    val at = clampCursor(expression, cursor)
    return expression.substring(0, at) + closers + expression.substring(at)
}
