package com.aion.calculator

import com.aion.calculator.core.Edit
import com.aion.calculator.core.backspaceAt
import com.aion.calculator.core.clampCursor
import com.aion.calculator.core.insertAt
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpressionTextTest {

    @Test
    fun `inserting at the end appends`() {
        // The brief expected Edit("2+", 2), which is the input verbatim: an insert that changes
        // nothing, under a test named "appends". The round-trip table at the bottom of this file
        // pins that insertAt really splices, so the expected value was the typo.
        assertEquals(Edit("2+3", 3), insertAt("2+", 2, "3"))
    }

    @Test
    fun `inserting in the middle splits the string at the cursor`() {
        assertEquals(Edit("2+43", 3), insertAt("2+3", 2, "4"))
    }

    @Test
    fun `inserting an empty string changes neither the text nor the cursor`() {
        assertEquals(Edit("2+3", 2), insertAt("2+3", 2, ""))
    }

    @Test
    fun `backspace at the end removes the last character`() {
        assertEquals(Edit("2+", 2), backspaceAt("2+3", 3))
    }

    @Test
    fun `backspace in the middle removes before the cursor`() {
        assertEquals(Edit("23", 1), backspaceAt("243", 2))
    }

    @Test
    fun `backspace at zero is a no-op rather than a crash`() {
        assertEquals(Edit("", 0), backspaceAt("", 0))
        assertEquals(Edit("23", 0), backspaceAt("23", 0))
    }

    @Test
    fun `a multi-character insert advances the cursor by the whole insert`() {
        // Every scientific key inserts four or five characters. This is the only test whose failure
        // message names a multi-character insert; the zero-length-insert tests show a cursor one
        // higher without saying which rule broke. Expected value: spec 5.1's first table row —
        // pressing `sin(` on `2+` leaves `2+sin(` with the caret at 6.
        assertEquals(Edit("2+sin(", 6), insertAt("2+", 2, "sin("))
    }

    @Test
    fun `the cursor is clamped rather than trusted`() {
        assertEquals(Edit("2+3", 3), insertAt("2+3", 99, ""))
        assertEquals(Edit("2+3", 0), insertAt("2+3", -4, ""))
        // 3, not the 2 the brief said: "2+3" is three characters, and the assertion above already
        // pins the clamped cursor to 3 by passing. Clamping to length - 1 would also make insertAt
        // unable to append, which is the first test in this file.
        assertEquals(3, clampCursor("2+3", 99))
        assertEquals(0, clampCursor("2+3", -1))
        // Backspace's own clamp. Nothing else here reaches it: every other test in this file passes
        // backspaceAt an in-range cursor, so without these two lines the clamp could be deleted
        // from backspaceAt and every test in the file would still pass — and that is the keystroke
        // this function exists to keep from crashing.
        assertEquals(Edit("2+", 2), backspaceAt("2+3", 99))
        assertEquals(Edit("2+3", 0), backspaceAt("2+3", -1))
    }

    @Test
    fun `insert then backspace is the identity`() {
        val start = Edit("sin(cos(", 8)
        val afterInsert = insertAt(start.text, start.cursor, "4")
        val afterDelete = backspaceAt(afterInsert.text, afterInsert.cursor)
        assertEquals(start, afterDelete)
    }

    @Test
    fun `insert then backspace is the identity, at every cursor offset`() {
        val text = "1+sin(2"
        for (cursor in 0..text.length) {
            val expected = Edit(text.substring(0, cursor) + ")" + text.substring(cursor), cursor + 1)
            val inserted = insertAt(text, cursor, ")")
            assertEquals("insert at $cursor", expected, inserted)
            val deleted = backspaceAt(inserted.text, inserted.cursor)
            assertEquals("backspace at $cursor was not the inverse of insert", Edit(text, cursor), deleted)
        }
    }
}
