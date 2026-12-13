package com.aion.calculator

import com.aion.calculator.core.CalculatorCore
import com.aion.calculator.core.VariableValidation
import com.aion.calculator.core.VariablesCore
import com.aion.calculator.core.engine.EvalContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VariablesCoreTest {

    private val calculator = CalculatorCore(EvalContext())
    private val variables = VariablesCore(calculator)

    @Test
    fun `rows come back sorted by name with formatted values`() {
        assertEquals(VariableValidation.Ok, variables.define("x", "41"))
        assertEquals(VariableValidation.Ok, variables.define("Ans", "2.5"))
        assertEquals(VariableValidation.Ok, variables.define("apple", "-3"))
        val rows = variables.rows()
        assertEquals(listOf("Ans", "apple", "x"), rows.map { it.name })
        assertEquals(listOf("2.5", "-3", "41"), rows.map { it.valueText })
    }

    @Test
    fun `a constant name is refused as reserved`() {
        assertEquals(VariableValidation.ReservedName, variables.define("e", "2"))
        assertEquals(VariableValidation.ReservedName, variables.define("π", "3"))
        assertEquals(VariableValidation.ReservedName, variables.define("c", "3"))
        assertTrue(variables.rows().isEmpty())
    }

    @Test
    fun `a name the tokenizer would split is invalid`() {
        assertEquals(VariableValidation.InvalidName, variables.define("2x", "1"))
        assertEquals(VariableValidation.InvalidName, variables.define("a b", "1"))
        assertEquals(VariableValidation.InvalidName, variables.define("", "1"))
        assertEquals(VariableValidation.InvalidName, variables.define("-x", "1"))
    }

    @Test
    fun `a value that is not one decimal number is invalid`() {
        assertEquals(VariableValidation.InvalidValue, variables.define("y", "1..2"))
        assertEquals(VariableValidation.InvalidValue, variables.define("y", ""))
        assertEquals(VariableValidation.InvalidValue, variables.define("y", "-"))
        assertEquals(VariableValidation.InvalidValue, variables.define("y", "abc"))
        assertEquals(VariableValidation.Ok, variables.define("y", "4.5"))
        assertEquals(listOf("y"), variables.rows().map { it.name })
    }

    @Test
    fun `validation runs name shape, then reserved, then value`() {
        // "e" with a bad value is still ReservedName: the name is judged before the value is read.
        assertEquals(VariableValidation.ReservedName, variables.define("e", "not a number"))
        // A bad shape with a bad value is InvalidName, for the same reason.
        assertEquals(VariableValidation.InvalidName, variables.define("2x", "not a number"))
    }

    @Test
    fun `redefining a name overwrites it`() {
        variables.define("x", "1")
        variables.define("x", "2")
        assertEquals(1, variables.rows().size)
        assertEquals("2", variables.rows().single().valueText)
    }

    @Test
    fun `names are case sensitive so X and x are two rows`() {
        variables.define("X", "1")
        variables.define("x", "2")
        assertEquals(listOf("X", "x"), variables.rows().map { it.name })
    }

    @Test
    fun `removing an absent name answers false and clearAll empties`() {
        assertFalse(variables.remove("absent"))
        variables.define("x", "1")
        assertTrue(variables.remove("x"))
        assertTrue(variables.rows().isEmpty())
        variables.define("y", "2")
        variables.clearAll()
        assertTrue(variables.rows().isEmpty())
    }

    @Test
    fun `a defined variable is the one the calculator evaluates`() {
        // The panel and the calculator share one context through CalculatorCore (D-P4-7's point):
        // defining here is what makes the binding reachable from the keypad at all.
        variables.define("x", "41")
        assertEquals("41", calculator.variableBindings()["x"]?.toPlainString())
    }
}
