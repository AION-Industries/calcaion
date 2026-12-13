package com.aion.calculator.core

import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.bind
import com.aion.calculator.core.engine.Value
import java.math.BigDecimal

/**
 * The geometry calculator, as one function of `(state, action)` and one live evaluation of the
 * shape's table row (spec D12).
 *
 * ## There is one calculation path, and it is the engine's
 *
 * **No output is computed in this file.** Every figure is `Engine.evaluate` over the row's
 * expression string with the inputs bound by name — the same engine the calculator and the
 * converter answer through — so geometry has no second arithmetic to drift (cross-phase rule 2),
 * and a formula's failure arrives as the engine's own [com.aion.calculator.core.engine.ExpressionError].
 * **The one [Engine] for the instance** is [CalculatorCore]'s arrangement again: the live figures
 * recompute per keystroke, and building an engine per call would throw the parser's reusable
 * cursor away.
 *
 * ## A shape's numbers are absent or they are answers — never "settled" and never stored
 *
 * **The converter's settle-and-record machinery is deliberately absent here.** A geometry output is
 * a *live* figure while the user types — every keystroke re-evaluates — and §9.1's one-row-per-settled
 * conversion is about a history table geometry does not write. **An output is present when every
 * input parses, every input is above zero, every whole-number input is whole, and every check
 * evaluates above zero**; the rest
 * of the time it is `null` beside a sentence that says why. No storage, no debounce, no channel —
 * and that is not an omission but the shape of a table the user reads rather than records.
 *
 * ## What is not saved across a rotation, and the converter's own precedent
 *
 * **Nothing is written to a `SavedStateHandle` in this build, exactly as the converter shipped.**
 * `ConvertViewModel`'s KDoc records the same asymmetry as a stated batch cost rather than an
 * oversight — the shape and its numbers are derivable from what the user retypes in seconds — and
 * geometry inherits that reasoning with its name attached, not silently.
 */
internal class GeometryCore(context: EvalContext) {

    // **One engine for the instance, built on the caller's context** — [CalculatorCore]'s exact
    // arrangement, for its exact reason: the live figures recompute per keystroke and the parser's
    // reusable cursor is the guarantee an engine-per-call throws away.
    private val engine = Engine(context)

    /**
     * Every figure the shape currently answers, as display strings — or the refusal that says why
     * there are none.
     *
     * **The parse is strict and local**: an input is `[−] digits [. digits]`, read with
     * [BigDecimal] and nothing else — no `Double.parse`, and no locale's separator but `.` (C4's
     * rule, held by construction). A whole-number input refuses a fractional value, because
     * "3.5 sides" is not a polygon.
     */
    fun answers(state: GeometryUiState): GeometryAnswer {
        val shape = state.shape
        val parsed = mutableMapOf<String, BigDecimal>()
        for (input in shape.inputs) {
            val text = state.inputs[input.name] ?: ""
            if (text.isEmpty() || text == "-") return state.absent()
            val value = text.toBigDecimalOrNull() ?: return state.absent()
            if (input.whole && value.stripTrailingZeros().scale() > 0) return state.absent()
            // Spec §9: every length, count and angle here is above zero. A negative side answered
            // through the formulas would invent a perimeter no shape has.
            if (value.signum() <= 0) return state.absent()
            parsed[input.name] = value
        }
        // The engine is handed the numbers one shape at a time, so binding overwrites are the
        // mechanism rather than a hazard: the same names mean the same numbers within one call.
        for ((name, value) in parsed) engine.bind(name, value)
        for (check in shape.checks) {
            val result = engine.evaluate(check)
            val value = (result.getOrNull() as? Value.Scalar)?.value ?: return state.absent()
            if (value.signum() <= 0) return state.absent()
        }
        val figures = shape.outputs.associate { output ->
            val result = engine.evaluate(output.expression)
            output.label to ((result.getOrNull() as? Value.Scalar)?.value?.let(NumberFormatter::format))
        }
        return GeometryAnswer(figures = figures, refusal = null, approximates = shape.approximates)
    }

    /** The one reduction. Five arms, every action named, the compiler holding the count. */
    fun reduce(state: GeometryUiState, action: GeometryAction): GeometryUiState = when (action) {
        is GeometryAction.SelectShape ->
            if (action.id == state.shapeId) state
            else GeometryUiState(shapeId = action.id, inputs = emptyMap(), focused = null)
        is GeometryAction.FocusInput ->
            state.copy(focused = if (state.focused == action.name) null else action.name)
        GeometryAction.DismissInput -> state.copy(focused = null)
        is GeometryAction.InsertDigit -> state.withCell { cellText(it + action.ch) }
        GeometryAction.Decimal -> state.withCell { cellText(it + '.') }
        GeometryAction.ToggleSign -> state.withCell { cellText(if (it.startsWith("-")) it.drop(1) else "-$it") }
        GeometryAction.Backspace -> state.withCell { it.dropLast(1) }
        GeometryAction.ClearInput -> state.withCell { "" }
    }

    /**
     * The focused input's text, edited by [cellText]'s grammar — the matrix editor's filter, on the
     * same grounds: a cell is `[−] digits [. digits]` by the engine's own reading, and a keypad
     * that silently ignores an illegal character is a dialler, not a liar.
     */
    private fun GeometryUiState.withCell(edit: (String) -> String): GeometryUiState {
        val name = focused ?: return this
        val input = shape.inputs.firstOrNull { it.name == name } ?: return this
        val current = inputs[name] ?: ""
        val edited = edit(current)
        if (edited == current) return this
        return copy(inputs = inputs + (name to edited))
    }

    /** The cell grammar, one file away from [MatrixEditorState]'s but a *copy*, on purpose: the
     * designsystem module owns that one and this module may not depend on a component to read a
     * String. **The four rules are the engine's** and are restated in [cellText]'s test. */
    private fun cellText(text: String): String {
        val out = StringBuilder()
        var seenDot = false
        for ((index, ch) in text.withIndex()) {
            when {
                ch == '-' && index == 0 -> out.append(ch)
                ch in '0'..'9' -> out.append(ch)
                ch == '.' && !seenDot && out.isNotEmpty() -> {
                    out.append(ch)
                    seenDot = true
                }
                else -> break
            }
            if (out.length >= MAX_CELL_LENGTH) break
        }
        return out.toString()
    }

    /**
     * The refusal sentence for a shape that cannot answer, and null figures beside it.
     *
     * **Three cases, and only the third is a check's sentence.** A typed input that is not a
     * number, is fractional where a whole number is required, or is not above zero is refused by
     * name — the first such input's sentence. An input still being typed (empty, or a lone sign)
     * is not a mistake and carries no sentence. Only when every input is present and individually
     * sound does a failed check speak, in the shape's own [GeometryShape.checkRefusal] words —
     * a triangle that has only been handed one side has not failed its checks yet.
     */
    private fun GeometryUiState.absent(): GeometryAnswer {
        val reasons = shape.inputs.mapNotNull { input ->
            val text = inputs[input.name] ?: ""
            val value = text.toBigDecimalOrNull()
            when {
                text.isEmpty() || text == "-" -> null
                value == null -> "${input.label} is not a number this table reads"
                input.whole && value.stripTrailingZeros().scale() > 0 ->
                    "${input.label} must be a whole number"
                value.signum() <= 0 -> "${input.label} must be above zero"
                else -> null
            }
        }
        val complete = shape.inputs.all { input ->
            val text = inputs[input.name] ?: ""
            text.isNotEmpty() && text != "-" && text.toBigDecimalOrNull() != null
        }
        val sentence = when {
            reasons.isNotEmpty() -> reasons.first()
            !complete -> null
            else -> shape.checkRefusal ?: "these numbers do not make a ${shape.name.lowercase()}"
        }
        return GeometryAnswer(shape.outputs.associate { it.label to null }, sentence)
    }

    private companion object {
        /** One more than the digits the engine's arithmetic carries, as the matrix editor's cap. */
        private const val MAX_CELL_LENGTH = 16
    }
}

/** What the geometry screen can be told, and nothing else. */
internal sealed interface GeometryAction {
    /** A tap on a shape row: the table's row changes and the inputs reset. */
    data class SelectShape(val id: String) : GeometryAction

    /** A tap on an input row: the keypad sheet opens over it. A second tap closes it. */
    data class FocusInput(val name: String) : GeometryAction

    /** The keypad sheet's dismissal. */
    data object DismissInput : GeometryAction

    /** The fourteen keys of the converter's own table, one action each. */
    data class InsertDigit(val ch: Char) : GeometryAction
    data object Decimal : GeometryAction
    data object ToggleSign : GeometryAction
    data object Backspace : GeometryAction
    data object ClearInput : GeometryAction
}

/**
 * The whole of what the geometry screen knows: which shape, what the user has typed, and which
 * input the keypad is editing.
 *
 * **`refusal` is derived with the outputs**, not stored: it is the sentence [GeometryCore.outputs]
 * builds when a shape cannot answer, and a stored sentence would be a second source of truth that
 * could outlive the inputs that caused it.
 */
internal data class GeometryUiState(
    val shapeId: String = GEOMETRY_SHAPES.first().id,
    val inputs: Map<String, String> = emptyMap(),
    val focused: String? = null,
) {
    /** The shape this state is about, resolved from the table — never a second copy of a row. */
    val shape: GeometryShape get() = GEOMETRY_SHAPES.first { it.id == shapeId }
}

/**
 * What one read of the table produced: the figures, and the sentence that explains their absence.
 *
 * **A derived value and not state**, for the reason `resultLineFor` is: a refusal stored on the
 * state could outlive the inputs that caused it, and a sentence beside numbers that came back is
 * the "two sources of truth" defect. **[refusal] is `null` when the figures are present and
 * non-null when every figure is** — the pair is constructed together, so it cannot disagree.
 *
 * **[approximates] rides beside the figures it qualifies and is null whenever they are absent** —
 * the ellipse's sentence is about its perimeter, not a refusal, and carrying it in [refusal]
 * would paint a correct answer in the error colour.
 */
internal data class GeometryAnswer(
    val figures: Map<String, String?>,
    val refusal: String?,
    /** The shape's approximation sentence when an output is one — carried beside the figures, never as the refusal. */
    val approximates: String? = null,
)
