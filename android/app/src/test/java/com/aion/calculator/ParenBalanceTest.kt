package com.aion.calculator

import com.aion.calculator.core.unclosedOpenParens
import org.junit.Assert.assertEquals
import org.junit.Test

class ParenBalanceTest {

    @Test
    fun `an empty expression has no unclosed parens`() {
        assertEquals(0, unclosedOpenParens("", 0))
    }

    @Test
    fun `a closed paren is not unclosed`() {
        assertEquals(0, unclosedOpenParens("2+sin(4)", 8))
    }

    @Test
    fun `a closing paren with no opening one floors at zero, because a negative count would throw`() {
        // `2)` is reachable: the ghost rule only suppresses a `)` where a ghost sits, so a user typing
        // `)` into a bare `2` stores it. Without the floor this returns -1, and `")" * n` throws.
        assertEquals(0, unclosedOpenParens("2)", 2))
    }

    @Test
    fun `a paren immediately left of the cursor is unclosed`() {
        // The cursor is 6, one past the `(` at index 5, and `[0, cursor)` is half-open. The brief
        // said 5, which would scan `2+sin` and exclude the very paren under test. The per-cursor
        // table below is the authority: it puts a `(` at index 3 counted from cursor 4. Because the
        // scan is `[0, cursor)`, a paren at index 5 needs cursor 6, and a paren sitting exactly at
        // the cursor index is not counted, which is precisely — the boundary this test used to be
        // named after.
        assertEquals(1, unclosedOpenParens("2+sin(", 6))
    }

    @Test
    fun `a paren exactly at the cursor does not count, because the scan is half-open`() {
        // The `(` is at index 5 and the cursor is 5, so `[0, 5)` is `2+sin` and the paren is outside
        // it. This is the case the test above used to be named after while asserting the opposite.
        assertEquals(0, unclosedOpenParens("2+sin(", 5))
    }

    @Test
    fun `a paren to the right of the cursor does not count`() {
        // The ghost belongs to the cursor, not to the string. A `)` the user has already
        // scrolled past on the right is not the cursor's business. The cursor is 3 rather than 0
        // so that there is real text on both sides of it: `[0, 3)` is `2+s` and the `(` at index 5
        // and the `)` at index 7 are both to the right. At cursor 0 an implementation that ignored
        // the cursor entirely would also return 0, which is the failure this name promises to catch.
        assertEquals(0, unclosedOpenParens("2+sin(4)+cos(", 3))
    }

    @Test
    fun `nested parens each count`() {
        assertEquals(2, unclosedOpenParens("sin(cos(", 8))
    }

    @Test
    fun `a paren closed before the cursor stops counting`() {
        assertEquals(0, unclosedOpenParens("(1)+", 4))
    }

    @Test
    fun `two parens closed before the cursor stop two counting`() {
        // The two-`)` version of the test above, and its count is 0 for the same reason: `(sin(4))`
        // is all inside `[0, 8)`, so both opens are matched and neither is still counting. The brief
        // said 1, which would need a third `(` in the expression that never existed here.
        assertEquals(0, unclosedOpenParens("(sin(4))+", 8))
    }

    @Test
    fun `a cursor mid-string counts only the parens to its left`() {
        // "sin(4)+cos(" is 11 characters, so a cursor of 11 is the end of the string and proved
        // nothing about being mid-string. The cursor is 7 instead: `[0, 7)` is `sin(4)+`, which holds
        // the `(` at index 3 and the `)` at index 5, so they cancel and the answer is 0 — and the
        // `(` at index 10, which the old cursor counted, is now excluded.
        assertEquals(0, unclosedOpenParens("sin(4)+cos(", 7))
    }

    @Test
    fun `a paren inside a string literal is still counted, because the grammar has no strings`() {
        // Pinning the honest answer: there is no string type in the grammar, so `(` is always a paren.
        assertEquals(1, unclosedOpenParens("\"(", 2))
    }

    @Test
    fun `a cursor past the end is clamped, not an index error`() {
        assertEquals(1, unclosedOpenParens("2+sin(", 99))
    }

    @Test
    fun `a cursor before the start is clamped to zero`() {
        assertEquals(0, unclosedOpenParens("2+sin(", -1))
    }

    @Test
    fun `every cursor position of a mixed expression is stable`() {
        // "sin(1)+cos(" is 11 characters, so cursors 0..11 and 12 expectations. The `)` at index 5
        // closes the paren at index 3, which is why the count falls back to 0 at cursor 6 and not
        // at cursor 4.
        val expression = "sin(1)+cos("
        val expected = intArrayOf(0, 0, 0, 0, 1, 1, 0, 0, 0, 0, 0, 1)
        assertEquals("the expectation table and the expression disagree in length",
            expression.length + 1, expected.size)
        for (cursor in expected.indices) {
            assertEquals("at cursor $cursor", expected[cursor], unclosedOpenParens(expression, cursor))
        }
    }
}
