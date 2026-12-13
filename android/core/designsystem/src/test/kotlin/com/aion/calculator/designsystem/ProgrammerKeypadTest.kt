package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.PILL_KEY_HEIGHT
import com.aion.calculator.designsystem.components.PROGRAMMER_KEYPAD_HEIGHT
import com.aion.calculator.designsystem.components.ProgrammerTables
import com.aion.calculator.designsystem.components.rowWeight
import com.aion.calculator.designsystem.token.AionSpacing
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgrammerKeypadTest {

    @Test
    fun `every programmer row divides its width into four`() {
        for ((index, row) in ProgrammerTables.programmer.withIndex()) {
            assertEquals("programmer row $index divides its width into four", 4, rowWeight(row))
            assertEquals(ProgrammerTables.columns, rowWeight(row))
        }
    }

    @Test
    fun `the labels are exactly the programmer set with no repeats`() {
        val labels = ProgrammerTables.programmer.flatten().map { it.label }
        assertEquals(
            setOf(
                "AND", "OR", "XOR", "NOT",
                "SHL", "SHR", "SAR", "⌫",
                "7", "8", "9", "AC",
                "4", "5", "6", "A",
                "1", "2", "3", "B",
                "0", "±", "E", "F",
            ),
            labels.toSet(),
        )
        assertEquals("no label repeats", labels.size, labels.toSet().size)
        assertTrue("Done is sheet furniture, not a table entry", "Done" !in labels)
    }

    @Test
    fun `the keypad height derives from the pill token and the row count`() {
        val rows = ProgrammerTables.programmer.size
        assertEquals(
            PILL_KEY_HEIGHT * rows + AionSpacing.keyGap * (rows - 1),
            PROGRAMMER_KEYPAD_HEIGHT,
        )
        // 6 rows: 6 × 52 + 5 × 6 = 342.
        assertEquals(342.dp, PROGRAMMER_KEYPAD_HEIGHT)
    }
}
