package com.aion.calculator

import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.NumberTheoryAction
import com.aion.calculator.core.NumberTheoryCore
import com.aion.calculator.core.NumberTheoryField
import com.aion.calculator.core.NumberTheoryUiState
import com.aion.calculator.core.convertActionFor
import com.aion.calculator.core.numberTheoryActionFor
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.designsystem.components.ConverterTables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberTheoryCoreTest {

    private val core = NumberTheoryCore(EvalContext())

    private fun answers(a: String, b: String = "") =
        core.answers(NumberTheoryUiState(inputA = a, inputB = b))

    @Test
    fun `twelve and eighteen answer every row`() {
        val answers = answers("12", "18")
        assertEquals("No", answers.prime)
        assertEquals("13", answers.nextPrime)
        assertEquals("11", answers.previousPrime)
        // The 12th prime is 37.
        assertEquals("37", answers.nthPrime)
        assertEquals("2 × 2 × 3", answers.factors)
        assertEquals("1, 2, 3, 4, 6, 12", answers.divisors)
        assertEquals("4", answers.totient)
        assertEquals("No", answers.perfect)
        // gcd and lcm arrive through the engine — see the core's KDoc — never a reimplementation.
        assertEquals("6", answers.gcd)
        assertEquals("36", answers.lcm)
        assertNull(answers.refusal)
    }

    @Test
    fun `twenty-eight is perfect and ninety-seven is prime`() {
        assertEquals("Yes", answers("28").perfect)
        val prime = answers("97")
        assertEquals("Yes", prime.prime)
        assertEquals("89", prime.previousPrime)
    }

    @Test
    fun `two has no previous prime and that is not a refusal`() {
        // The row simply has no answer; the parse refusal is a different, named thing.
        val answers = answers("2")
        assertNull(answers.previousPrime)
        assertNull(answers.refusal)
        assertEquals("Yes", answers.prime)
    }

    @Test
    fun `zero refuses the factor answers but still answers primality`() {
        val answers = answers("0")
        assertNull(answers.factors)
        assertNull(answers.divisors)
        assertNull(answers.totient)
        assertNull(answers.perfect)
        assertEquals("No", answers.prime)
        assertNull(answers.refusal)
    }

    @Test
    fun `an empty A refuses everything`() {
        val answers = answers("")
        assertNotNull(answers.refusal)
        assertNull(answers.prime)
        assertNull(answers.factors)
        assertNull(answers.gcd)
    }

    @Test
    fun `an empty B leaves gcd and lcm unanswered while the rest stand`() {
        val answers = answers("12", "")
        assertNull(answers.gcd)
        assertNull(answers.lcm)
        assertEquals("2 × 2 × 3", answers.factors)
        assertEquals("4", answers.totient)
    }

    @Test
    fun `a negative A factors its absolute value`() {
        assertEquals("2 × 2 × 3", answers("-12").factors)
        assertEquals("1, 2, 3, 4, 6, 12", answers("-12").divisors)
    }

    @Test
    fun `one has no prime factors to list`() {
        val answers = answers("1")
        assertEquals("1", answers.factors)
        assertEquals("1", answers.divisors)
        assertEquals("1", answers.totient)
        assertEquals("No", answers.perfect)
    }

    @Test
    fun `digits edit the focused field and AC clears only it`() {
        var state = NumberTheoryUiState()
        state = core.reduce(state, NumberTheoryAction.Digit("1"))
        state = core.reduce(state, NumberTheoryAction.Digit("2"))
        assertEquals("12", state.inputA)
        state = core.reduce(state, NumberTheoryAction.FocusField(NumberTheoryField.B))
        state = core.reduce(state, NumberTheoryAction.Digit("8"))
        state = core.reduce(state, NumberTheoryAction.ClearField)
        assertEquals("", state.inputB)
        assertEquals("12", state.inputA)
        state = core.reduce(state, NumberTheoryAction.Backspace)
        assertEquals("", state.inputB)
    }

    @Test
    fun `the converter spec for the decimal point maps to nothing`() {
        // Whole numbers only: the dispatch answers null for '.', so the keypad's '.' key is inert
        // here by construction rather than by a filter in the caller.
        val specs = ConverterTables.converter.flatten()
        val dot = specs.single { it.label == "." }
        assertEquals(ConvertAction.Decimal, convertActionFor(dot))
        assertNull(numberTheoryActionFor(dot))

        for (label in listOf("0", "5", "9")) {
            assertEquals(
                NumberTheoryAction.Digit(label),
                numberTheoryActionFor(specs.single { it.label == label }),
            )
        }
        assertEquals(NumberTheoryAction.ToggleSign, numberTheoryActionFor(specs.single { it.label == "±" }))
        assertEquals(NumberTheoryAction.Backspace, numberTheoryActionFor(specs.single { it.label == "⌫" }))
        assertEquals(NumberTheoryAction.ClearField, numberTheoryActionFor(specs.single { it.label == "AC" }))
        // Every spec except '.' maps exactly once.
        val mapped = specs.mapNotNull(::numberTheoryActionFor)
        assertEquals(specs.size - 1, mapped.size)
        assertTrue(mapped.distinct().size == mapped.size)
    }
}
