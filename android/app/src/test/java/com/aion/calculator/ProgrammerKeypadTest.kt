package com.aion.calculator

import com.aion.calculator.core.ProgrammerAction
import com.aion.calculator.core.ProgrammerOp
import com.aion.calculator.core.programmerActionFor
import com.aion.calculator.core.programmerActions
import com.aion.calculator.designsystem.components.ProgrammerTables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgrammerKeypadTest {

    private val specs = ProgrammerTables.programmer.flatten()

    private fun byLabel(label: String) = specs.single { it.label == label }

    @Test
    fun `every spec in the programmer table maps to exactly one action`() {
        assertEquals(specs.size, programmerActions().size)
        for (spec in specs) {
            assertNotNull("no action for '${spec.label}'", programmerActionFor(spec))
        }
        // The zip alignment itself: position i of the app's list answers position i of the table.
        specs.zip(programmerActions()).forEach { (spec, action) ->
            assertEquals("misaligned at '${spec.label}'", action, programmerActionFor(spec))
        }
    }

    @Test
    fun `digits and hex letters map to Digit`() {
        for (label in listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "A", "B", "E", "F")) {
            assertEquals(ProgrammerAction.Digit(label), programmerActionFor(byLabel(label)))
        }
    }

    @Test
    fun `operation captions map to their ops and editing keys to their edits`() {
        assertEquals(ProgrammerAction.ApplyOp(ProgrammerOp.AND), programmerActionFor(byLabel("AND")))
        assertEquals(ProgrammerAction.ApplyOp(ProgrammerOp.OR), programmerActionFor(byLabel("OR")))
        assertEquals(ProgrammerAction.ApplyOp(ProgrammerOp.XOR), programmerActionFor(byLabel("XOR")))
        assertEquals(ProgrammerAction.ApplyOp(ProgrammerOp.NOT), programmerActionFor(byLabel("NOT")))
        assertEquals(ProgrammerAction.ApplyOp(ProgrammerOp.SHL), programmerActionFor(byLabel("SHL")))
        assertEquals(ProgrammerAction.ApplyOp(ProgrammerOp.SHR_LOGICAL), programmerActionFor(byLabel("SHR")))
        assertEquals(ProgrammerAction.ApplyOp(ProgrammerOp.SHR_ARITHMETIC), programmerActionFor(byLabel("SAR")))
        assertEquals(ProgrammerAction.Backspace, programmerActionFor(byLabel("⌫")))
        assertEquals(ProgrammerAction.ClearEntry, programmerActionFor(byLabel("AC")))
        assertEquals(ProgrammerAction.ToggleSign, programmerActionFor(byLabel("±")))
        assertTrue(specs.none { it.label == "Done" })
    }
}
