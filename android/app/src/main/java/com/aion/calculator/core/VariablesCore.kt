package com.aion.calculator.core

import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.core.engine.isReservedVariableName
import java.math.BigDecimal

/** One row of the variables panel: a name and its value as the calculator would show it. */
internal data class VariableRow(val name: String, val valueText: String)

/**
 * The answer to a define attempt, named by what was wrong — the panel shows the sentence this
 * names, and the order the checks ran in (shape, then reserved, then value) is the order here.
 */
internal sealed interface VariableValidation {
    data object Ok : VariableValidation
    data object InvalidName : VariableValidation
    data object ReservedName : VariableValidation
    data object InvalidValue : VariableValidation
}

/**
 * The variables panel's model over the calculator's own bindings (Phase 4, D-P4-7/D-P4-8).
 *
 * **The panel defines as well as lists, because before this core nothing in the app could create a
 * binding at all** — the keypad inserts identifiers no one can set, so a list-only panel would have
 * shown an always-empty map. This core writes through [CalculatorCore] into the one context the
 * calculator's engine reads, so a name defined here is the name `x + 1` evaluates on the keypad.
 *
 * **Constant names are refused, and the refusal list lives in the engine.** A binding shadows a
 * constant in `resolveVariable`, so defining `e` would silently replace Euler's number;
 * [isReservedVariableName] is Task 3's engine-side answer, and this file holds no copy of the list
 * to drift from it.
 *
 * **Validation order is name shape, then reserved, then value** — so `e` with a nonsense value is
 * [VariableValidation.ReservedName] and `2x` with one is [VariableValidation.InvalidName]: the
 * user is told about the thing they typed first, not about a value that was never reached.
 */
internal class VariablesCore(private val core: CalculatorCore) {

    /** Every binding, sorted by name, values through [NumberFormatter] as the keypad shows them. */
    fun rows(): List<VariableRow> = core.variableBindings().entries
        .sortedBy { it.key }
        .map { (name, value) -> VariableRow(name, NumberFormatter.format(value)) }

    /**
     * Defines [name] as [valueText], or answers why not.
     *
     * **The name rule mirrors the tokenizer's** (`isIdentStart` / continue — first char a letter or
     * `_`, the rest letters, digits or `_`, the engine's own `Char.isLetter()`): a name the
     * tokenizer would split — `2x`, `a b` — could never be referenced as one identifier, so it is
     * [VariableValidation.InvalidName] here rather than a binding nothing can reach. The value is
     * one strict [BigDecimal] ([GeometryCore]'s parse rule), so `1..2` and `` refuse.
     */
    fun define(name: String, valueText: String): VariableValidation {
        if (!isValidName(name)) return VariableValidation.InvalidName
        if (isReservedVariableName(name)) return VariableValidation.ReservedName
        val value = valueText.toBigDecimalOrNull() ?: return VariableValidation.InvalidValue
        core.bindVariable(name, value)
        return VariableValidation.Ok
    }

    /** Removes [name]'s binding, answering whether there was one — [CalculatorCore.removeVariable]. */
    fun remove(name: String): Boolean = core.removeVariable(name)

    /** Drops every binding. The constants are untouched; they were never bindings. */
    fun clearAll() = core.clearVariables()

    private fun isValidName(name: String): Boolean {
        if (name.isEmpty()) return false
        if (!name.first().isLetter() && name.first() != '_') return false
        return name.drop(1).all { it.isLetter() || it.isDigit() || it == '_' }
    }
}
