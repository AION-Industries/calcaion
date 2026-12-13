package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import com.aion.calculator.core.engine.ExpressionError
import com.aion.calculator.core.engine.Value
import java.math.BigDecimal
import kotlin.math.abs

/**
 * The engine's plain rendering of a value — the form [Tokenizer] can read back — and, when that form is
 * too wide to be a line, the refusal that says so.
 *
 * **A number the calculator commits goes onto the line as editable text, and editable text is not the
 * same thing as display text.** That is the whole reason this file exists. [NumberFormatter] is the
 * right rendering for a *label* and the wrong one for the *expression*, because the expression is not
 * a label: [com.aion.calculator.designsystem.components.CalculatorDisplay] draws it verbatim, §7.2
 * swaps it into a real `TextField`, and every keystroke on that field comes back through
 * [CalculatorAction.ReplaceExpression] to be evaluated again. **So the string has to survive a round
 * trip through the tokenizer, and [NumberFormatter]'s output does not.** Measured, both ways:
 *
 * - `999+999=` wrote `1,998`, and `Tokenizer` accepts `,` only as a call-argument separator
 *   ([Tokenizer.kt:74], consumed only by `Parser.parseCall`) — its own KDoc names `,` as a rejected
 *   decimal separator. The next `=` reported `Syntax(2, "end of expression")` and the only way out was
 *   `AC`, so **every result of four or more integer digits left the calculator unable to continue.**
 * - `2^70=` wrote `1.18059162071741E21`, and `Tokenizer.appendExponent` reads `E[+-]?digits` — so one
 *   more digit made `1.18059162071741E215`, which previews as *that* number: wrong, displayed, and
 *   with no error anywhere. `KeyInsert.kt` already names a wrong parse as the worst failure available
 *   here, and that is what an exponent that the user did not type looks like.
 *
 * **The plain form is also what makes "type a digit after a committed answer" mean one thing.**
 * `KeyInsert`'s continuation term extends the literal for a digit after an ASCII digit, so `1998` then
 * `5` is the number 19985 — the same convention as typing it. Nothing has to be special-cased,
 * because the number on the line *is* a literal. `0.0000001` then `5` is `0.00000015` for the same
 * reason, where the display form's `1E-7` would have become `1E-75`.
 *
 * **The two renderings are not competing answers to one question, and this file does not replace
 * [NumberFormatter] anywhere.** `preview` and [CommittedResult.result] keep it, because those *are*
 * the display: the history row records what the user saw, and the result line keeps its grouping and
 * its exponent band. This is the same seam [CalculatorUiState.displayExpression] already draws — "the
 * string the engine is given, which is not the string on screen" — and it is that seam's second
 * application.
 *
 * **Past the bound this refuses, and it does not fall back to the display form.** That was the wrong
 * trade, and it was the wrong trade *by this project's own standard*, which is written down twice in
 * these files: `KeyInsert.kt` calls a wrong parse the worst failure mode available here, and the whole
 * of design §5.3 exists to keep a *visible* red expression rather than a silent wrong value. A fallback
 * is also a second, narrower instance of the defect this file was written to remove: `1E2147483648=`
 * wrote `1E2147483648`, typing `5` extended the mantissa to `1E21474836485`, and that previewed as
 * itself — **a wrong number, displayed, with no error** — for exactly the inputs too large to notice
 * it. **So a commit whose plain form is too wide is refused with [RESULT_TOO_WIDE], the same way any
 * other refused `=` is refused.** The number being computable does not make an unreadable line
 * acceptable, and the user who asked for it is told the truth, which the silent version never did.
 *
 * **A sealed result rather than a `String`, and rather than an exception.** A `String` cannot say
 * "refused", and the two things it could do instead are both worse: returning a substitute string is
 * the bug, and throwing would need a throwable this module cannot name — the engine's own
 * `EngineException` is `internal` to `:core:engine`, which is precisely why the published
 * `errorOrNull` exists. [CalculatorCore.commit] gets a value it can branch on and reads it once.
 */
internal sealed interface EditableLine {

    /** The plain form, which [Tokenizer] reads back and a digit extends. */
    data class Plain(val text: String) : EditableLine

    /**
     * The plain form is past the bound, so there is no line to write.
     *
     * **No payload, because nothing reads one.** The reason is the same for every value that lands
     * here and [RESULT_TOO_WIDE] carries it; a `width` field would be decoration, and this codebase
     * deletes branches no test can tell from their absence.
     */
    data object TooWide : EditableLine
}

/**
 * The line this value commits as, or [EditableLine.TooWide] when it has none.
 *
 * **The bound is checked before the render, and that order is the whole `OutOfMemoryError` defence.**
 * `Evaluator.walk` returns [Expr.Literal] *unrounded* ([Evaluator.kt:47]) and `Tokenizer.appendExponent`
 * accepts any exponent digits, so `1E2147483647=` arrives here as a perfectly valid `BigDecimal` whose
 * plain form is two billion characters. Measured on this JDK 21: `1E1000000000` spends **807 ms**
 * building a one-billion-character string, and `1E2147483647` throws `OutOfMemoryError: too large to
 * fit in a String` out of the render itself. `Evaluator.evaluate` catches `EngineException` and
 * `ArithmeticException` and deliberately nothing wider — its KDoc calls an `OutOfMemoryError` a defect
 * rather than a domain failure — so the render would escape `commit` and take the process with it.
 * **Deciding costs nothing and inflates nothing, because both fields are already on the value:**
 * `max(precision(), abs(scale()))` is the measure `DecimalMath.width()` uses, restated because it is
 * `internal` to `:core:engine` and this module may not touch `core/`. It has to take the *maximum* of
 * the two, for the reason that KDoc gives and which survives the copy: `1e100000000` is one digit with
 * a scale of a hundred million, and `precision() - scale()` would sail past any bound as a large
 * negative number.
 *
 * **Why the bound lives here and not in the engine is a real gap, and it is not a missing guard.**
 * `Evaluator` already bounds an operand with `DecimalMath.requireNarrow`, and it cannot catch
 * `1E2147483647` **for a structural reason: it bounds argument *width*, and `1E2147483647` is ten
 * characters wide**, so it passes. The problem is the exponent's *magnitude*, not the literal's
 * *width*, and no amount of widening a width bound reaches it — `2^5000` is four characters and lands
 * in the same place. This is the same family as the `asinh(1e200)` hole `logb` had to be guarded
 * against, one layer down. **Part A may not touch `core/`, so it is recorded and not fixed**: a future
 * engine plan owns it, and until then this bound is what stands between `1E2147483647=` and an
 * `OutOfMemoryError` with no catch above it.
 */
internal fun BigDecimal.toEditableLine(): EditableLine {
    val narrowed = round(ENGINE_CONTEXT).stripTrailingZeros()
    val width = maxOf(narrowed.precision().toLong(), abs(narrowed.scale().toLong()))
    return if (width > MAX_EDITABLE_WIDTH) EditableLine.TooWide else EditableLine.Plain(narrowed.toPlainString())
}

/**
 * The line a **value** commits as (Phase 3, batch 5) — the same contract extended to the siblings
 * `NumberFormatter.format(Value)` made *possible* rather than *mandatory*.
 *
 * **One rule now covers all three siblings: the answer becomes the expression, as text the
 * tokenizer reads, or the commit is refused.** D10 is what made the extension honest — the display
 * grammar mirrors the input grammar — but the *line* is still not the *display*, for the same
 * reason the scalar rule exists: a typed digit extends the literal to its left, so every part and
 * every cell is written **plain, ungrouped, and never pre-scientific**. `NumberFormatter`'s
 * scientific thresholds are a display budget; the line has its own width bound instead, and
 * `1.18059162071741E21` on a line was the wrong-number-displayed defect this file exists to refuse.
 *
 * **A `Complex` composes as the user would type it**: `1 + 1*i`, `-i`, `2*i`, `3`, with each part
 * through the same plain render the scalar arm uses. **A `Matrix` composes as its own literal** —
 * `[[1, 2], [3, 4]]`, cells plain and ungrouped, because a comma inside a cell is a row separator
 * for exactly the reason the display form gives. **The width is the sum of the parts' widths plus
 * the fixed separators**, computed before any string is built — the same order-before-render
 * defence the scalar bound carries, extended to a 12×12 whose cells could each be as wide as the
 * scalar bound admits.
 *
 * **The bound is the same [MAX_EDITABLE_WIDTH], and that is a decision rather than a coincidence
 * to keep:** a value a calculator will not put on a line is a value a calculator will not put on a
 * line, whatever its type, and one figure keeps both sentences true.
 */
internal fun Value.toEditableLine(): EditableLine = when (this) {
    is Value.Scalar -> value.toEditableLine()
    is Value.Complex -> {
        val realPart = re.toPlainNumber()
        val imaginaryPart = im.toPlainNumber()
        if (realPart.width() + imaginaryPart.width() + COMPLEX_LINE_OVERHEAD > MAX_EDITABLE_WIDTH) {
            EditableLine.TooWide
        } else {
            EditableLine.Plain(plainComplex(realPart, imaginaryPart))
        }
    }
    is Value.Matrix -> {
        val cells = cells.map { it.toPlainNumber() }
        // Every cell plus one `, ` or row bracket per separator: `cells.size * 2` covers the
        // commas and the outer/row brackets together, and it is an over-count rather than an
        // under-count — the safe direction for a bound that exists to refuse.
        val width = cells.fold(0L) { acc, cell -> acc + cell.width() } + cells.size * 2L
        if (width > MAX_EDITABLE_WIDTH) {
            EditableLine.TooWide
        } else {
            EditableLine.Plain(plainMatrix(cells, cols))
        }
    }
}

/** The plain form of one number: the scalar arm's render, reused wherever a part or cell needs it. */
private fun BigDecimal.toPlainNumber(): java.math.BigDecimal =
    round(ENGINE_CONTEXT).stripTrailingZeros()

/** The width measure the scalar arm uses, restated for the parts-and-cells accounting above. */
private fun java.math.BigDecimal.width(): Long =
    maxOf(precision().toLong(), abs(scale().toLong()))

/**
 * The fixed characters a complex line carries beyond its two parts — the separator and the unit —
 * an over-count rather than an under-count, for the same reason the matrix bound over-counts.
 */
private const val COMPLEX_LINE_OVERHEAD = 8L

/** `re ± im*i` in plain parts, the zero and unit cases the display form names, named the same way. */
private fun plainComplex(re: java.math.BigDecimal, im: java.math.BigDecimal): String = when {
    im.signum() == 0 -> re.toPlainString()
    re.signum() == 0 && im.signum() < 0 -> "-${plainImaginary(im)}"
    re.signum() == 0 -> plainImaginary(im)
    else -> re.toPlainString() + (if (im.signum() < 0) " - " else " + ") + plainImaginary(im)
}

/** The imaginary unit of the composition: `i` for a modulus of one, `plain*i` otherwise. */
private fun plainImaginary(im: java.math.BigDecimal): String {
    val magnitude = im.abs()
    return if (magnitude.compareTo(java.math.BigDecimal.ONE) == 0) "i" else "${magnitude.toPlainString()}*i"
}

/**
 * `[[a, b], [c, d]]` in plain, ungrouped cells — the literal the parser reads, row for row. A flat
 * join would write `[1, 2, 3, 4]`, which is a different value, and that is the whole reason the
 * row shape arrives here as [cols] rather than being inferred.
 */
private fun plainMatrix(cells: List<java.math.BigDecimal>, cols: Int): String =
    cells.chunked(cols).joinToString(", ", prefix = "[", postfix = "]") { row ->
        row.joinToString(", ", prefix = "[", postfix = "]") { it.toPlainString() }
    }

/**
 * What `=` reports for a result that will not fit on a line: `= is undefined for a result too large to
 * hold in an editable line`.
 *
 * **A real [ExpressionError] and not a bare string, because Task 10 renders it and the other six kinds
 * all come from the engine.** An error this layer invents as text would be a second error channel, one
 * nothing downstream has to handle: a screen that switches on the type, a test that matches on it and
 * a message that exists only where it was written. `core/` is not this module's to change, so the kind
 * had to be chosen from the six.
 *
 * **[ExpressionError.Domain], and it is the one kind that is true here.** The module already uses it
 * for exactly this shape — a value that is computable and representable but outside what the operation
 * will do: `Domain("gcd", "an argument too large to reduce")` and `Domain("mod", …)` in `DecimalMath`,
 * and `Domain("npr", "a first argument above 1000")`. `1E2147483647` is finite, is not infinite, and
 * is not a syntax problem; it is out of the range this line can hold. `function` is `=` because that is
 * the operation being refused — the value has no outcome *as a line*.
 *
 * **Not [ExpressionError.NotFinite], which would be a lie, and the engine has already ruled on this.**
 * "Result is not finite" is false of `1E2147483647`, which is as finite as `2`. The engine refused
 * `NotFinite` for `mod(1e16, 3)` on exactly this ground — the remainder is finite and representable,
 * the *quotient* is what does not fit — and `README.md` records the same ruling for `gcd`/`lcm` and
 * `floor`/`ceil`/`round`. A wrong reason is worse than no reason, because it teaches the user a
 * falsehood about their own input.
 *
 * **The reason string is the message, so it is pinned by a test.** `Domain`'s own contract is
 * `"$function is undefined for $reason"`, so this sentence is what a user reads on screen.
 */
internal val RESULT_TOO_WIDE = ExpressionError.Domain("=", "a result too large to hold in an editable line")

/**
 * Above this width the plain form is abandoned, and the commit is refused.
 *
 * **A thousand, and the two reasons it is not something else.** It is the same figure
 * `DecimalMath.MAX_ARGUMENT_WIDTH` uses to refuse to *reduce* an operand, and it is restated rather
 * than imported for the reason above — but the shared number is not the argument, it is a coincidence
 * worth keeping: a value a calculator will not reduce is a value a calculator will not put on a line.
 * And it is nowhere near the point where a rendered string is noticeable: at the widest value this
 * bound admits, `1E1000`, `toPlainString` returns **1001 characters**, which is a line the display
 * shrinks rather than a line it cannot draw. **The comparison is `>`, not `>=`, and the boundary is
 * pinned by a test** — a value at the bound must still commit in plain form, so a later change to the
 * figure cannot quietly start refusing results it used to write.
 */
private const val MAX_EDITABLE_WIDTH = 1_000L
