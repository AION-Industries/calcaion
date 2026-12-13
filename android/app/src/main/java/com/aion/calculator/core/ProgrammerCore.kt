package com.aion.calculator.core

import com.aion.calculator.core.engine.Base
import com.aion.calculator.core.engine.BitWidth
import com.aion.calculator.core.engine.ProgrammerMath
import java.math.BigInteger

/** Which of the programmer screen's two fields the keypad is editing. */
internal enum class ProgrammerField { ENTRY, OPERAND }

/** The programmer operations, named by what they compute and never dispatched on a caption. */
internal enum class ProgrammerOp { AND, OR, XOR, NOT, SHL, SHR_LOGICAL, SHR_ARITHMETIC }

/**
 * The programmer screen's whole state (Phase 4).
 *
 * [width] is in the state rather than a setting because it changes what every value *means*:
 * `0xFF` at 8 bits and at 64 bits are different numbers, and the screen states the width beside the
 * grid rather than letting a stored preference decide silently. [entryBase] is the base the entry
 * field is typed in; the operand is always decimal (below), and the grid shows all four bases at once.
 */
internal data class ProgrammerUiState(
    val entryText: String = "0",
    val operandText: String = "",
    val entryBase: Base = Base.DECIMAL,
    val width: BitWidth = BitWidth.W32,
    val focused: ProgrammerField = ProgrammerField.ENTRY,
    val refusal: String? = null,
)

/** The five readings of the entry's bits, as the grid draws them. */
internal data class BaseGrid(
    val hex: String,
    val octal: String,
    val decimalSigned: String,
    val decimalUnsigned: String,
    val binary: String,
)

/** What the programmer screen can be told, and nothing else — [GeometryAction]'s shape restated. */
internal sealed interface ProgrammerAction {
    /** A tap on the entry or operand card: the keypad sheet opens over that field. */
    data class FocusField(val field: ProgrammerField) : ProgrammerAction

    /** One digit key (`0`–`9`, `A`–`F`), appended to the focused field if the field's base reads it. */
    data class Digit(val text: String) : ProgrammerAction

    data object Backspace : ProgrammerAction

    /** `AC`: clears the focused field (`0` for the entry, empty for the operand). */
    data object ClearEntry : ProgrammerAction

    data object ToggleSign : ProgrammerAction
    data class SetBase(val base: Base) : ProgrammerAction
    data class SetWidth(val width: BitWidth) : ProgrammerAction
    data class ApplyOp(val op: ProgrammerOp) : ProgrammerAction
}

/**
 * The programmer tool as one function of `(state, action)` (Phase 4).
 *
 * **No arithmetic here is this file's.** Every operation is [ProgrammerMath]'s exact-width `BigInteger`
 * work; this core owns only the text the user typed, which base it is read in, and the writing-back of
 * a result into the entry in that same base. A result therefore re-enters the entry exactly as a typed
 * value would, and the grid is a pure reading of the entry text — changing the width re-masks the bits
 * the next reading sees without rewriting a character the user typed.
 *
 * **The operand is always decimal.** It is a mask or a shift count, and a mask typed in hex would be
 * read back through the entry's base with no on-screen way to say which — so the operand parses in
 * decimal always, and a hex mask is typed as its decimal value (`255`, not `FF`). The digit check
 * follows the same rule: the operand field refuses `A`–`F` because it cannot read them.
 *
 * **Refusals are values.** A binary operation with no operand, or an entry that does not parse in its
 * base, sets [ProgrammerUiState.refusal] and leaves the entry untouched — the screen shows the sentence
 * where the keypad's answer would have been, and nothing is lost.
 */
internal class ProgrammerCore {

    /** The five-row grid for the entry's bits, or `null` exactly when the entry does not parse. */
    fun grid(state: ProgrammerUiState): BaseGrid? {
        val bits = ProgrammerMath.parse(state.entryText, state.entryBase, state.width) ?: return null
        return BaseGrid(
            hex = ProgrammerMath.formatUnsigned(bits, state.width, Base.HEX),
            octal = ProgrammerMath.formatUnsigned(bits, state.width, Base.OCTAL),
            decimalSigned = ProgrammerMath.signed(bits, state.width).toString(),
            decimalUnsigned = ProgrammerMath.unsigned(bits, state.width).toString(),
            binary = ProgrammerMath.formatUnsigned(bits, state.width, Base.BINARY),
        )
    }

    fun reduce(state: ProgrammerUiState, action: ProgrammerAction): ProgrammerUiState = when (action) {
        is ProgrammerAction.FocusField -> state.copy(focused = action.field, refusal = null)
        is ProgrammerAction.Digit -> state.withFocused { current ->
            appendDigit(current.text, action.text, current.base)
        }
        ProgrammerAction.Backspace -> state.withFocused { current ->
            val edited = current.text.dropLast(1)
            if (current.field == ProgrammerField.ENTRY && (edited.isEmpty() || edited == "-")) "0" else edited
        }
        ProgrammerAction.ClearEntry -> state.withFocused { current ->
            if (current.field == ProgrammerField.ENTRY) "0" else ""
        }
        ProgrammerAction.ToggleSign -> state.withFocused { current ->
            val toggled = if (current.text.startsWith("-")) {
                current.text.drop(1).ifEmpty { if (current.field == ProgrammerField.ENTRY) "0" else "" }
            } else {
                "-" + current.text
            }
            toggled
        }
        is ProgrammerAction.SetBase -> state.copy(entryBase = action.base, refusal = null)
        is ProgrammerAction.SetWidth -> state.copy(width = action.width, refusal = null)
        is ProgrammerAction.ApplyOp -> applyOp(state, action.op)
    }

    /** The focused field's text and the base it is read in, as one small record for the edits above. */
    private data class FocusedText(val field: ProgrammerField, val text: String, val base: Base)

    private fun ProgrammerUiState.withFocused(edit: (FocusedText) -> String): ProgrammerUiState {
        val current = when (focused) {
            ProgrammerField.ENTRY -> FocusedText(focused, entryText, entryBase)
            ProgrammerField.OPERAND -> FocusedText(focused, operandText, Base.DECIMAL)
        }
        val edited = edit(current)
        if (edited == current.text) return this
        return when (focused) {
            ProgrammerField.ENTRY -> copy(entryText = edited, refusal = null)
            ProgrammerField.OPERAND -> copy(operandText = edited, refusal = null)
        }
    }

    /**
     * [current] with [digit] appended, or [current] unchanged when the digit is not legal in [base].
     *
     * **An illegal digit is ignored rather than refused** — a keypad whose `8` key silently does nothing
     * in octal is a dialler, not a liar, and the geometry cells make the same choice for the same reason.
     * A leading `0` is replaced rather than grown (`0` then `5` types `5`), except `0` itself.
     */
    private fun appendDigit(current: String, digit: String, base: Base): String {
        val ch = digit.singleOrNull() ?: return current
        val value = when (ch) {
            in '0'..'9' -> ch - '0'
            in 'a'..'f' -> ch - 'a' + 10
            in 'A'..'F' -> ch - 'A' + 10
            else -> return current
        }
        if (value >= base.radix) return current
        if (current.length >= MAX_ENTRY_LENGTH) return current
        return when (current) {
            "0" -> digit
            "-0" -> "-" + digit
            else -> current + digit
        }
    }

    private fun applyOp(state: ProgrammerUiState, op: ProgrammerOp): ProgrammerUiState {
        val entryBits = ProgrammerMath.parse(state.entryText, state.entryBase, state.width)
            ?: return state.copy(refusal = REFUSAL_ENTRY)
        val result = when (op) {
            ProgrammerOp.NOT -> ProgrammerMath.bnot(entryBits, state.width)
            ProgrammerOp.SHL, ProgrammerOp.SHR_LOGICAL, ProgrammerOp.SHR_ARITHMETIC -> {
                val count = parseCount(state.operandText)
                    ?: return state.copy(refusal = REFUSAL_OPERAND)
                if (count.signum() < 0) return state.copy(refusal = REFUSAL_COUNT)
                // Saturating at the width changes no outcome: at or past it, every shift has already
                // saturated (0, or all copies of the sign bit), and ProgrammerMath answers the same.
                val shift = if (count > BigInteger.valueOf(state.width.bits.toLong())) {
                    state.width.bits
                } else {
                    count.toInt()
                }
                when (op) {
                    ProgrammerOp.SHL -> ProgrammerMath.shl(entryBits, shift, state.width)
                    ProgrammerOp.SHR_LOGICAL -> ProgrammerMath.shrLogical(entryBits, shift, state.width)
                    else -> ProgrammerMath.shrArithmetic(entryBits, shift, state.width)
                }
            }
            ProgrammerOp.AND, ProgrammerOp.OR, ProgrammerOp.XOR -> {
                val operandBits = ProgrammerMath.parse(state.operandText, Base.DECIMAL, state.width)
                    ?: return state.copy(refusal = REFUSAL_OPERAND)
                when (op) {
                    ProgrammerOp.AND -> ProgrammerMath.band(entryBits, operandBits, state.width)
                    ProgrammerOp.OR -> ProgrammerMath.bor(entryBits, operandBits, state.width)
                    else -> ProgrammerMath.bxor(entryBits, operandBits, state.width)
                }
            }
        }
        return state.copy(
            entryText = ProgrammerMath.formatEntry(result, state.width, state.entryBase),
            refusal = null,
        )
    }

    /** The operand as a raw decimal count, or `null` when it is not one yet (empty, a lone sign). */
    private fun parseCount(text: String): BigInteger? {
        if (text.isEmpty() || text == "-") return null
        return try {
            BigInteger(text)
        } catch (_: NumberFormatException) {
            null
        }
    }

    private companion object {
        /** Past this the entry is a paste, not a typing; 128 holds a 64-bit binary entry twice over. */
        const val MAX_ENTRY_LENGTH = 128

        const val REFUSAL_ENTRY = "The entry is not a number in this base"
        const val REFUSAL_OPERAND = "Enter an operand first"
        const val REFUSAL_COUNT = "A shift count cannot be negative"
    }
}
