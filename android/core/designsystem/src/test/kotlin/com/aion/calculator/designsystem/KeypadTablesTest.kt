package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.KeypadKeys
import com.aion.calculator.designsystem.components.KeypadTables
import com.aion.calculator.designsystem.components.KeyRows
import com.aion.calculator.designsystem.components.ScientificKeys
import com.aion.calculator.designsystem.components.rowWeight
import com.aion.calculator.designsystem.components.scientificRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The contract of [KeypadTables], held here rather than only in `:app`.
 *
 * **The surface exists so the app stops reading this module by reflection, and a published table that
 * is not the table the screen draws would be worse than the reflection was.** Reflection at least
 * failed loudly on a rename; a copied table would agree with itself for ever. So what is pinned below
 * is not what the keypads *contain* — `LayoutSampleTest` holds those, as hand-written literals, and
 * repeating them here would put a second copy of the spec's rows in the suite — but that what this
 * surface publishes and what the sample draws are one and the same thing.
 */
class KeypadTablesTest {

    /**
     * The basic rows are the very list the sample draws, and they are five rows of four columns.
     *
     * **`assertSame` and not `assertEquals`, because the distinction is the whole point.** An equal
     * second list would pass, and the two would then be able to disagree without anything noticing. The
     * identity check is what makes this an accessor rather than a copy, and it is also what makes the
     * last test in this class a statement about *this module's* table rather than about a private
     * duplicate of it.
     */
    @Test
    fun `the published basic rows are the very list the sample draws`() {
        assertSame(
            "the surface must hand back the module's own table rather than a copy of it",
            KeypadKeys.ROWS,
            KeypadTables.basic,
        )
        val rows = KeypadTables.basic
        assertEquals("the keypad proper is five rows", 5, rows.size)
        for ((index, row) in rows.withIndex()) {
            assertEquals("basic row $index divides its width into four", 4, rowWeight(row))
        }
    }

    /**
     * The scientific rows are the drawn rows in *both* layers, and every row of either is four wide.
     *
     * **`assertEquals` on the rows rather than on their labels, and this is the `PI` case.**
     * `KeySpec` is a `data class`, so equality covers the `contentDescription` and the `role` as well
     * as the caption: a surface narrowed to labels alone fails here, which is the check that stops the
     * comparison in `:app` from quietly becoming the labels-only one that let a description drift.
     *
     * **Both layers, because the second one is drawn rows and not a suggestion.** `2nd` replaces the
     * whole block, so the second state's rows are the only place the substitution is visible at all —
     * **and both states are four rows of four, so the panel does not resize when `2nd` is pressed.** The
     * second layer used to be three rows, which meant a key-row vanished under the finger that pressed
     * the shift; the assertion is written as one figure for both states so that shape cannot come back.
     */
    @Test
    fun `the published scientific rows are what the sample draws, in both layers`() {
        for (secondActive in listOf(false, true)) {
            val drawn = scientificRows(secondActive)
            assertEquals(
                "the published block is not the block the panel draws with 2nd $secondActive",
                drawn,
                KeypadTables.scientific(secondActive),
            )
            assertEquals(
                "the panel draws four rows in both states, because 2nd replaces the block's contents " +
                    "rather than its height",
                4,
                drawn.size,
            )
            for ((index, row) in drawn.withIndex()) {
                assertEquals(
                    "scientific row $index divides its width into four with 2nd $secondActive",
                    4,
                    rowWeight(row),
                )
            }
        }
    }

    /**
     * The published second layer is the module's own table and is what `2nd` shows.
     *
     * **Three assertions because each can fail alone.** The identity check says the surface did not
     * invent a layer; the not-equals says the two layers are different tables, which is the assertion
     * that fails first if `2nd` were wired to show the base layer again; and the comparison of the
     * published block with the surface says the two members agree about which one `2nd` selects.
     *
     * **`shiftedRowIndex` is gone and this is what took its place.** It existed so `:app` could assert
     * that both modules shift the same *row*; there is no row any more, so what both modules hold is a
     * whole table and the equality below is the same check one level up.
     */
    @Test
    fun `the published second layer is the module's own table and is what 2nd shows`() {
        assertSame(
            "the surface must hand back the module's own second layer",
            ScientificKeys.SECOND_ROWS,
            KeypadTables.shiftRows,
        )
        assertNotEquals(
            "the two layers are the same table, so 2nd substituted nothing",
            KeypadTables.scientific(secondActive = false),
            KeypadTables.shiftRows,
        )
        assertEquals(
            "with 2nd active the block is the published second layer, and nothing else",
            KeypadTables.shiftRows,
            KeypadTables.scientific(secondActive = true),
        )
    }

    /**
     * Editing a published table cannot change what this module draws.
     *
     * **The requirement is read at its strongest, because "the returned type is `List`" is not it.**
     * The tables behind this surface are `listOf`, so the edit is refused outright for the two members
     * that hand back the module's own lists; `scientific` builds a fresh list per call, so there an
     * edit reaches only the caller's own copy. **Both outcomes are asserted the same way, by checking
     * that the module's tables still hold the keys they held before**, and that is the property worth
     * having: a sample drawing a keypad no test in this module describes is invisible to every count.
     */
    @Test
    fun `editing a published table cannot change what this module draws`() {
        val drawn: List<KeyRows> = listOf(
            KeypadKeys.ROWS,
            ScientificKeys.PRIMARY_ROWS,
            ScientificKeys.SECOND_ROWS,
        )
        val before = drawn.map { table -> table.sumOf { row -> row.size } }
        val published: List<KeyRows> = listOf(
            KeypadTables.basic,
            KeypadTables.scientific(secondActive = false),
            KeypadTables.scientific(secondActive = true),
            KeypadTables.shiftRows,
        )
        for (rows in published) {
            try {
                @Suppress("UNCHECKED_CAST")
                (rows as MutableList<Any>).clear()
            } catch (expected: UnsupportedOperationException) {
                // Refused outright, which is the better of the two outcomes, so there is nothing to read.
            }
        }
        assertEquals(
            "a published table was edited, so the sample draws a keypad no test here describes",
            before,
            drawn.map { table -> table.sumOf { row -> row.size } },
        )
    }
}
