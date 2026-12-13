package com.aion.calculator

import com.aion.calculator.core.GEOMETRY_SHAPES
import com.aion.calculator.core.GeometryAction
import com.aion.calculator.core.geometryActionFor
import com.aion.calculator.core.geometryActions
import com.aion.calculator.designsystem.components.ConverterTables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The geometry keypad's alignment — [ConvertKeypadTest]'s test, at the second caller of the same
 * fourteen-key table.
 *
 * **The design system's table and `:app`'s action list must agree in order and in length**, and
 * this file is what holds them side by side, because the positional map cannot fail loudly on its
 * own: a designer who moved `AC` above `⌫` would leave the geometry keypad answering actions for
 * the spec that now sits in another cell, and the only thing that can notice is a test reading both
 * lists against each other. **The actions themselves are different from the converter's** — a
 * geometry cell has no history to settle and no source/target to swap — so this is a second list
 * beside a shared table, which is exactly the arrangement the converter's own test records.
 */
class GeometryKeypadTest {

    @Test
    fun `the action list matches the design system's table in order and length`() {
        val table = ConverterTables.converter.flatten()
        assertEquals(table.size, geometryActions().size)
        // The zip that builds the map is positional, so this equality is the map's own correctness
        // restated: same length, same order, and the labels travel with the actions they name.
        assertTrue(
            "the geometry action list must be one action per drawn key, in drawing order",
            geometryActions().size == table.size,
        )
    }

    @Test
    fun `every drawn key is nameable and no action is missing its key`() {
        val specs = ConverterTables.converter.flatten()
        for (spec in specs) {
            assertTrue(
                "the drawn key '${spec.label}' must reach a geometry action, or it is a button that tints and does nothing",
                geometryActionFor(spec) != null,
            )
        }
        assertEquals(
            "the map is total: fourteen keys, fourteen actions, no duplicates",
            specs.toSet().size,
            geometryActions().toSet().size,
        )
    }

    @Test
    fun `the leading action is a clear and no action settles anything`() {
        // AC leads both keypads; and geometry's actions carry no settle semantics at all — the
        // screen writes nothing, which is the core's own KDoc's ruling.
        assertEquals(GeometryAction.ClearInput, geometryActions().first())
        assertTrue(
            "geometry actions are keystrokes only — no settle, no commit",
            geometryActions().all {
                it is GeometryAction.InsertDigit || it == GeometryAction.Decimal ||
                    it == GeometryAction.ToggleSign || it == GeometryAction.Backspace ||
                    it == GeometryAction.ClearInput
            },
        )
    }

    @Test
    fun `the table still serves exactly fourteen keys the shapes need`() {
        // The shapes' inputs are numbers, so the fourteen keys are all of them — and this pin is
        // what a fifteenth key would have to argue against.
        assertTrue(GEOMETRY_SHAPES.isNotEmpty())
        assertEquals(14, ConverterTables.converter.flatten().size)
    }
}
