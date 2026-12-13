package com.aion.calculator.designsystem

import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.CHIP_STRIP_HEIGHT
import com.aion.calculator.designsystem.components.ChipAction
import com.aion.calculator.designsystem.components.ScientificKeys
import com.aion.calculator.designsystem.components.scientificChips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Task 4 of the iOS redesign: the scientific chip strip above the keypad.
 *
 * The strip is a shortcut row, not a second keypad, so every chip must resolve to a
 * key that already exists in [ScientificKeys.PRIMARY_ROWS]. The angle toggle and the
 * `f(x)` panel toggle live in the display's action row below the monitor, so the
 * strip no longer duplicates either of them: it opens with the bracket keys instead.
 */
class ScientificChipStripTest {

    @Test
    fun `the strip opens with the brackets - no angle chip and no functions chip`() {
        val chips = scientificChips()
        assertEquals(
            listOf("(", ")", "sin", "cos", "tan", "ln", "log", "√", "x²", "π", "e"),
            chips.map { it.label },
        )
        assertFalse("the angle toggle is not duplicated in the strip", chips.any { it.label == "DEG" || it.label == "RAD" })
        assertFalse("the functions toggle is not duplicated in the strip", chips.any { it.label == "f(x)" })
    }

    @Test
    fun `every chip is a key that already lives in the primary scientific block`() {
        val primary = ScientificKeys.PRIMARY_ROWS.flatten()
        for (chip in scientificChips()) {
            val action = chip.action as ChipAction.Key
            assertTrue("${chip.label} must be a primary-block key", primary.contains(action.spec))
        }
    }

    @Test
    fun `the strip is 52dp tall and its captions draw at drawer-item size`() {
        assertEquals(52.dp, CHIP_STRIP_HEIGHT)
        val code = SourceCode.codeOf(SourceCode.named("ScientificChipStrip.kt"))
        assertTrue(
            "chip captions draw at AionTypeScale.drawerItem, not the 12sp caption they were lost at",
            code.contains("AionTypeScale.drawerItem"),
        )
    }

    @Test
    fun `no chip carries the panel toggle action`() {
        for (chip in scientificChips()) {
            assertTrue("${chip.label} presses a key, it does not toggle a panel", chip.action is ChipAction.Key)
        }
    }
}
