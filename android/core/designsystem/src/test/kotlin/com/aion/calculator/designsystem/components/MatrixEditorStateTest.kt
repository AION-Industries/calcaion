package com.aion.calculator.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The matrix editor's model — the whole of what a JVM suite can hold, as the panel's own KDoc
 * records — and the grammar is the part the tests are for.
 *
 * **The cell grammar is the engine's §6.1 read as a filter, and each test below is one rule of it
 * plus the two decisions the model makes at its edges**: an empty cell composes as `0`, and a
 * resize keeps the values a user already typed.
 */
class MatrixEditorStateTest {

    // ---- the cell grammar ----------------------------------------------

    @Test
    fun `a cell takes leading minus digits and one decimal point`() {
        assertEquals("-1.25", cellText("-1.25"))
        assertEquals("12.5", cellText("12.5"))
        // A minus that is not first is not in the grammar, and the first illegal character ends
        // the cell — so "1-2" is the cell "1", not an error the user has to find.
        assertEquals("1", cellText("1-2"))
    }

    @Test
    fun `a second decimal point does not change the cell`() {
        assertEquals("1.25", cellText("1.25.5"))
        // A leading point is a user error in this calculator and stays one — the same ruling
        // KeyInsert's DECIMAL entry records — so an empty cell refuses it rather than zero-filling.
        assertEquals("", cellText(".5"))
        assertEquals("0.5", cellText("0.5"))
    }

    @Test
    fun `a letter or any non numeric character ends the cell`() {
        // The tokenizer's own Unicode-Nd refusal, applied as a filter: `٣` never reaches a cell.
        assertEquals("12", cellText("12٣"))
        assertEquals("", cellText("x"))
    }

    @Test
    fun `a cell is capped at sixteen characters`() {
        val sixteen = "1234567890123456"
        assertEquals(sixteen, cellText(sixteen + "7890"))
    }

    // ---- edit, backspace, focus ----------------------------------------

    @Test
    fun `edit fills the focused cell and leaves the others alone`() {
        var state = MatrixEditorState(rows = 2, cols = 2)
        state = state.edit('1').edit('2')
        assertEquals("12", state.focusedText)
        assertEquals("", state.cells[1])
        assertEquals("", state.cells[3])
    }

    @Test
    fun `an illegal character is a keystroke that changes nothing`() {
        val state = MatrixEditorState().edit('7')
        assertSame(state, state.edit('x'))
    }

    @Test
    fun `backspace drops the last character and an empty cell stays empty`() {
        var state = MatrixEditorState().edit('7').edit('.')
        state = state.backspace()
        assertEquals("7", state.focusedText)
        val empty = MatrixEditorState()
        assertSame(empty, empty.backspace())
    }

    @Test
    fun `toggle sign adds and removes a leading minus`() {
        var state = MatrixEditorState()
        state = state.edit('5')
        assertEquals("-5", state.toggleSign().focusedText)
        assertEquals("5", state.toggleSign().toggleSign().focusedText)
        // A minus on an empty cell is the start of a negative number the user is mid-typing.
        assertEquals("-", MatrixEditorState().toggleSign().focusedText)
    }

    @Test
    fun `a tap moves the focus and an out of range tap changes nothing`() {
        var state = MatrixEditorState(rows = 2, cols = 2)
        state = state.focus(3).edit('9')
        assertEquals("9", state.cells[3])
        assertSame(state, state.focus(99))
    }

    // ---- resize ----------------------------------------------------------

    @Test
    fun `resize keeps the values a user already typed row major`() {
        var state = MatrixEditorState(rows = 2, cols = 2)
        state = state.focus(0).edit('1').focus(1).edit('2')
        state = state.resize(1, 2)
        assertEquals(1, state.rows)
        assertEquals("1", state.cells[0])
        assertEquals("2", state.cells[1])
        // And growing back gives fresh empty cells, not a reset of the ones that survived.
        val grown = state.resize(2, 2)
        assertEquals(4, grown.cells.size)
        assertEquals("1", grown.cells[0])
        assertEquals("", grown.cells[3])
    }

    @Test
    fun `resize clamps past the editor cap and past zero`() {
        // The cap is the panel's own device-geometry decision (MATRIX_EDITOR_MAX_DIMENSION); the
        // engine's 12 is headroom a pasted literal still evaluates.
        assertEquals(4, MatrixEditorState().resize(9, 1).rows)
        assertEquals(1, MatrixEditorState().resize(0, 1).rows)
    }

    @Test
    fun `focus is clamped by a shrinking resize`() {
        var state = MatrixEditorState(rows = 2, cols = 2)
        state = state.focus(3).resize(1, 1)
        assertEquals(0, state.focused)
    }

    // ---- compose ---------------------------------------------------------

    @Test
    fun `compose writes the literal the parser reads`() {
        var state = MatrixEditorState(rows = 2, cols = 2)
        state = state.focus(0).edit('1').focus(1).edit('2').focus(2).edit('3').focus(3).edit('4')
        assertEquals("[[1, 2], [3, 4]]", state.compose())
    }

    @Test
    fun `an empty cell composes as zero`() {
        var state = MatrixEditorState(rows = 2, cols = 1)
        state = state.focus(0).edit('5')
        assertEquals("[[5], [0]]", state.compose())
    }

    // **What this file deliberately does not test is whether compose() output evaluates.** The
    // designsystem module does not depend on :core:engine at all — C10 points dependencies inward
    // — so the composed literal's evaluability is pinned where the engine lives: MatrixTest holds
    // the display round-trip, and ValueCommitTest in :app drives compose()'s own output through
    // InsertText and the live preview. A test here would need a dependency the architecture
    // refuses, and the property is already held twice on the far side of the seam.
}
