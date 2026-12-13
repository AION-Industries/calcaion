package com.aion.calculator

import com.aion.calculator.core.BaseGrid
import com.aion.calculator.core.ProgrammerAction
import com.aion.calculator.core.ProgrammerCore
import com.aion.calculator.core.ProgrammerField
import com.aion.calculator.core.ProgrammerOp
import com.aion.calculator.core.ProgrammerUiState
import com.aion.calculator.core.engine.Base
import com.aion.calculator.core.engine.BitWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgrammerCoreTest {

    private val core = ProgrammerCore()

    private fun typeDigits(state: ProgrammerUiState, vararg digits: String): ProgrammerUiState =
        digits.fold(state) { s, d -> core.reduce(s, ProgrammerAction.Digit(d)) }

    private fun operand(state: ProgrammerUiState, vararg digits: String): ProgrammerUiState =
        typeDigits(core.reduce(state, ProgrammerAction.FocusField(ProgrammerField.OPERAND)), *digits)

    @Test
    fun `typing 255 at 8 bits grids in every base`() {
        var state = ProgrammerUiState(width = BitWidth.W8)
        state = typeDigits(state, "2", "5", "5")
        assertEquals("255", state.entryText)
        val grid: BaseGrid = core.grid(state) ?: error("255 must parse")
        assertEquals("FF", grid.hex)
        assertEquals("377", grid.octal)
        // Signed at 8 bits, 255's bit pattern is all ones, so the signed reading is -1.
        assertEquals("-1", grid.decimalSigned)
        assertEquals("255", grid.decimalUnsigned)
        assertEquals("11111111", grid.binary)
    }

    @Test
    fun `digits illegal in the entry base are refused by the core`() {
        var octal = ProgrammerUiState(entryBase = Base.OCTAL)
        octal = core.reduce(octal, ProgrammerAction.Digit("8"))
        assertEquals("0", octal.entryText)

        var binary = ProgrammerUiState(entryBase = Base.BINARY)
        binary = core.reduce(binary, ProgrammerAction.Digit("2"))
        assertEquals("0", binary.entryText)

        var hex = ProgrammerUiState(entryBase = Base.HEX)
        hex = core.reduce(hex, ProgrammerAction.Digit("F"))
        assertEquals("F", hex.entryText)
    }

    @Test
    fun `AND applies the operand and writes the entry back`() {
        // 12 AND 10 = 8 (1100 & 1010 = 1000), the derivation the plan pins.
        var state = ProgrammerUiState()
        state = typeDigits(state, "1", "2")
        state = operand(state, "1", "0")
        val after = core.reduce(state, ProgrammerAction.ApplyOp(ProgrammerOp.AND))
        assertEquals("8", after.entryText)
        assertNull(after.refusal)
    }

    @Test
    fun `NOT needs no operand`() {
        // NOT 0xF0 within 8 bits is 0x0F = 15.
        var state = ProgrammerUiState(width = BitWidth.W8)
        state = typeDigits(state, "2", "4", "0")
        val after = core.reduce(state, ProgrammerAction.ApplyOp(ProgrammerOp.NOT))
        assertEquals("15", after.entryText)
    }

    @Test
    fun `a binary op without an operand refuses and leaves the entry untouched`() {
        var state = ProgrammerUiState()
        state = typeDigits(state, "1", "2")
        val after = core.reduce(state, ProgrammerAction.ApplyOp(ProgrammerOp.AND))
        assertNotNull(after.refusal)
        assertEquals("12", after.entryText)
    }

    @Test
    fun `a shift takes its count as a decimal operand`() {
        // 1 SHL 7 at 8 bits puts the bit on the sign position: entry 128, signed reading -128.
        var state = ProgrammerUiState(width = BitWidth.W8)
        state = typeDigits(state, "1")
        state = operand(state, "7")
        val after = core.reduce(state, ProgrammerAction.ApplyOp(ProgrammerOp.SHL))
        assertEquals("128", after.entryText)
        assertEquals("-128", core.grid(after)?.decimalSigned)
    }

    @Test
    fun `changing the width re-masks without rewriting the typed text`() {
        // Review Focus 1: 256 typed wide, then narrowed to 8 bits — the grid reads 0, the text stays.
        var state = ProgrammerUiState()
        state = typeDigits(state, "2", "5", "6")
        val narrowed = core.reduce(state, ProgrammerAction.SetWidth(BitWidth.W8))
        assertEquals("256", narrowed.entryText)
        assertEquals("0", core.grid(narrowed)?.decimalUnsigned)
        assertEquals("0", core.grid(narrowed)?.decimalSigned)
    }

    @Test
    fun `a negated hex entry parses through the width`() {
        // -FF is -255; masked to 8 bits those are the bits of 1, so the hex row reads 01 (D-P4-3).
        var state = ProgrammerUiState(entryBase = Base.HEX, width = BitWidth.W8)
        state = typeDigits(state, "F", "F")
        state = core.reduce(state, ProgrammerAction.ToggleSign)
        assertEquals("-FF", state.entryText)
        val grid = core.grid(state) ?: error("-FF must parse")
        assertEquals("01", grid.hex)
        assertEquals("1", grid.decimalUnsigned)
        assertEquals("00000001", grid.binary)
    }

    @Test
    fun `an unparseable entry has no grid`() {
        val state = ProgrammerUiState(entryText = "-")
        assertNull(core.grid(state))
        assertTrue(core.grid(ProgrammerUiState()) != null)
    }
}
