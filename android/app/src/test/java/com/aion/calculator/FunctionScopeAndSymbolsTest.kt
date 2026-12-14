package com.aion.calculator

import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.Edit
import com.aion.calculator.core.displayExpression
import com.aion.calculator.core.insertKeyFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * The three monitor defects a person reported on a device, held against the core and the keypad.
 *
 * **The scope defect, in the person's own arithmetic:** `1+√5/2` answered `1+√(5/2)`, because the
 * ghost bracket was derived at the caret and the caret sits at the end of the line, so everything
 * typed after a function's first argument stayed inside that function. **The ghost now closes an
 * unclosed function call after its argument's first value** — after the last argument's, for the
 * two-argument calls — while a bracket the user opened themselves still closes at the caret, and
 * an explicit `)` still extends a call over as many terms as the user typed inside it. The third
 * case below is the one that separates the two rules: `sin(30+15` previews as `sin(30)+15`, and
 * the same typing followed by `)` is `sin(45)` again.
 *
 * **The symbol defect is the same file's other half:** the monitor spelled `sqrt(`, `square(`,
 * `factorial(`, `pow(10,` and `abs(` where the keys themselves are drawn `√`, `x²`, `!`, `10ˣ` and
 * `|x|`. The model now carries the glyphs those keys are drawn with — `√(` opens a call the
 * tokenizer reads as `sqrt`, `²` and `!` are the engine's own postfix operators, `10^` is the
 * power operator with no bracket to capture anything, and `|` is the pipe the parser already
 * reads as an absolute value — so the resting line, the history row and the clipboard all show
 * what the finger pressed, and what they show still parses, which is what a history row needs.
 * `arcsin(` and `log_b(` are the letter-spelling half of the same rule: the monitor now spells
 * the caption the key carries rather than the engine's shorter name for it.
 *
 * **Oracles are sequences rather than literals where a number is involved:** each scope case is
 * compared against the same arithmetic typed with the bracket closed by hand, so the assertion is
 * "the ghosted reading and the explicit reading are one reading" and not a fifteen-digit string
 * nobody can re-derive by eye.
 */
class FunctionScopeAndSymbolsTest : ReducerFixture() {

    // ---- the scope: an unclosed call takes its first value and no more -------------------------

    @Test
    fun `one plus the root of five over two divides the root, not the five`() {
        // **The reported case itself.** Typed as a finger types it — `1`, `+`, `√`, `5`, `÷`, `2` —
        // and read against the same arithmetic with the bracket closed by hand. Before the fix the
        // ghost sat at the caret, past the `2`, and the line meant `1+√(5/2)`.
        val owner = type(
            CalculatorKey.DIGIT_1, CalculatorKey.ADD, CalculatorKey.SQUARE_ROOT,
            CalculatorKey.DIGIT_5, CalculatorKey.DIVIDE, CalculatorKey.DIGIT_2,
        )
        assertEquals("1+√(5)/2", owner.displayExpression())
        val explicit = type(
            CalculatorKey.DIGIT_1, CalculatorKey.ADD, CalculatorKey.SQUARE_ROOT,
            CalculatorKey.DIGIT_5, CalculatorKey.CLOSE_PAREN, CalculatorKey.DIVIDE, CalculatorKey.DIGIT_2,
        )
        assertEquals("the ghosted reading must equal the bracket-closed reading", explicit.preview, owner.preview)
        assertNotEquals(
            "and it must not be the captured reading `1+√(5/2)`",
            equals(type(
                CalculatorKey.DIGIT_1, CalculatorKey.ADD, CalculatorKey.SQUARE_ROOT,
                CalculatorKey.DIGIT_5, CalculatorKey.DIVIDE, CalculatorKey.DIGIT_2, CalculatorKey.CLOSE_PAREN,
            )).state.result,
            equals(owner).state.result,
        )
        // The history row is the same string, glyphs and all — it is a record of what was on the
        // monitor, and it still parses, because `√(` is a call to the function the engine calls `sqrt`.
        assertEquals("1+√(5)/2", equals(owner).committed?.expression)
    }

    @Test
    fun `an unclosed sine takes thirty and leaves the fifteen outside, until a bracket says otherwise`() {
        // **Every function, not only the root** — the sine is the case a person types over several
        // terms, so it is the one that proves the bracket the user types still wins: the ghost
        // scopes the preview, and the explicit `)` reclaims the whole argument.
        val open = type(
            CalculatorKey.SINE, CalculatorKey.DIGIT_3, CalculatorKey.DIGIT_0,
            CalculatorKey.ADD, CalculatorKey.DIGIT_1, CalculatorKey.DIGIT_5,
        )
        assertEquals("sin(30)+15", open.displayExpression())
        val closed = press(open, CalculatorKey.CLOSE_PAREN).state
        assertEquals("sin(30+15)", closed.displayExpression())
    }

    @Test
    fun `nested unclosed calls close around their own first values`() {
        // `sin(cos(30+15`: the cosine takes `30` and the sine takes the cosine, so both derived
        // brackets land after the `30` and the `15` is outside both — the same rule applied twice,
        // at one position, which is why the order of the two insertions cannot matter to the text.
        val typed = type(
            CalculatorKey.SINE, CalculatorKey.COSINE, CalculatorKey.DIGIT_3, CalculatorKey.DIGIT_0,
            CalculatorKey.ADD, CalculatorKey.DIGIT_1, CalculatorKey.DIGIT_5,
        )
        assertEquals("sin(cos(30))+15", typed.displayExpression())
    }

    @Test
    fun `a bracket the user opened still closes at the caret, over every term inside it`() {
        // **The other opener.** `(` is not a call, so it keeps the old rule whole: `(2+3*4` is
        // `(2+3*4)` and not `(2)+3*4`. The distinction the ghost now draws is between a call the
        // keypad opened and a bracket the user opened, and this is the case that holds the second.
        val typed = type(
            CalculatorKey.OPEN_PAREN, CalculatorKey.DIGIT_2, CalculatorKey.ADD,
            CalculatorKey.DIGIT_3, CalculatorKey.MULTIPLY, CalculatorKey.DIGIT_4,
        )
        assertEquals("(2+3*4)", typed.displayExpression())
    }

    @Test
    fun `a two argument call closes after its second argument's first value`() {
        // `logb(1024,2/2` — there is no comma key on this keypad, so the state is built directly,
        // the way `CalculatorDerivationTest` builds its strings. The comma is what tells the ghost
        // which value is the argument: the base `2`, and the `/2` after it is outside the call.
        val stored = CalculatorUiState(expression = "logb(1024,2/2", cursor = 13)
        assertEquals("logb(1024,2)/2", stored.displayExpression())
    }

    @Test
    fun `a grouped first value ends the call there, and an unclosed group runs to the caret`() {
        // `√((5+3)/2`: the root's first value is the closed group, so the `/2` is outside the root.
        // `√((5+3/2`: the group is still open, so the `/2` is inside the group the user opened —
        // and inside the root with it, both derived brackets at the caret.
        assertEquals(
            "√((5+3))/2",
            CalculatorUiState(expression = "√((5+3)/2", cursor = 9).displayExpression(),
        )
        assertEquals(
            "√((5+3/2))",
            CalculatorUiState(expression = "√((5+3/2", cursor = 8).displayExpression(),
        )
    }

    @Test
    fun `the absolute value takes its first value and closes with its own pipe`() {
        val typed = type(
            CalculatorKey.ABSOLUTE_VALUE, CalculatorKey.DIGIT_5,
            CalculatorKey.DIVIDE, CalculatorKey.DIGIT_2,
        )
        assertEquals("|5|/2", typed.displayExpression())
        val explicit = type(
            CalculatorKey.ABSOLUTE_VALUE, CalculatorKey.DIGIT_5, CalculatorKey.ABSOLUTE_VALUE,
            CalculatorKey.DIVIDE, CalculatorKey.DIGIT_2,
        )
        assertEquals("the derived pipe must equal the pipe closed by hand", explicit.preview, typed.preview)
    }

    // ---- the symbols: the monitor shows the glyph the key is drawn with -------------------------

    @Test
    fun `the root key puts its glyph on the line, and a value multiplies into it`() {
        assertEquals(Edit("√(", 2), insertKeyFor("", 0, CalculatorKey.SQUARE_ROOT))
        assertEquals(Edit("2*√(", 4), insertKeyFor("2", 1, CalculatorKey.SQUARE_ROOT))
        val typed = type(CalculatorKey.SQUARE_ROOT, CalculatorKey.DIGIT_9)
        assertEquals("√(9)", typed.displayExpression())
        assertEquals("3", typed.preview)
    }

    @Test
    fun `the square and factorial keys are postfixes on the value before them`() {
        // **Postfix, as the glyphs are drawn.** `5` then `x²` is `5²` and not `5*square(` with an
        // argument still to come, and `2+3` then `x²` squares the `3` — the term the key follows,
        // which is what a superscript means. The engine has read both glyphs as postfix operators
        // all along; the keypad was spelling them as calls.
        val squared = type(CalculatorKey.DIGIT_5, CalculatorKey.POWER_TWO)
        assertEquals("5²", squared.expression)
        assertEquals("25", squared.preview)
        val afterSum = type(CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3, CalculatorKey.POWER_TWO)
        assertEquals("2+3²", afterSum.expression)
        assertEquals("11", equals(afterSum).state.result)
        val factorial = type(CalculatorKey.DIGIT_5, CalculatorKey.FACTORIAL)
        assertEquals("5!", factorial.expression)
        assertEquals("120", equals(factorial).state.result)
    }

    @Test
    fun `the ten to the x key is a power and captures nothing`() {
        // `10^` and not `pow(10,`: with no bracket open there is nothing for a following `/2` to
        // be captured by, and the power's own precedence decides — `10^3` is the argument and
        // what follows it is outside, which is the reported defect with the bracket removed.
        val typed = type(CalculatorKey.TEN_TO_THE_X, CalculatorKey.DIGIT_3)
        assertEquals("10^3", typed.expression)
        assertEquals("10^3", typed.displayExpression())
        val explicit = type(CalculatorKey.DIGIT_1, CalculatorKey.DIGIT_0, CalculatorKey.POWER, CalculatorKey.DIGIT_3)
        assertEquals(explicit.preview, typed.preview)
    }

    @Test
    fun `the letter keys put the caption they are drawn with on the line`() {
        // The inverse keys are drawn `arcsin` and insert the engine's `asin`; `|x|` is drawn with
        // pipes and inserted `abs(`. The monitor now carries the drawn form in both cases, as it
        // already did for `sin`, `π` and `e`.
        assertEquals("arcsin(", type(CalculatorKey.ARCSINE).expression)
        assertEquals("arcsin(1)", type(CalculatorKey.ARCSINE, CalculatorKey.DIGIT_1).displayExpression())
        assertNotNull(type(CalculatorKey.ARCSINE, CalculatorKey.DIGIT_1).preview)
        assertEquals("log_b(", type(CalculatorKey.LOG_BASE).expression)
        assertEquals("|", type(CalculatorKey.ABSOLUTE_VALUE).expression)
    }

    // ---- the multiply rule across the new glyphs ----------------------------------------------

    @Test
    fun `a value after a postfix or a closed pipe is multiplied into, and after an open pipe is not`() {
        // `²` and `!` finish a value exactly as `%` does, so a digit after one continues a product
        // rather than corrupting the literal beside it. A pipe is the one glyph that is both an
        // opener and a closer, so the character alone cannot answer: `|` after nothing is an
        // opener and takes no multiply, `|` after a value closes and does.
        assertEquals(Edit("5²*7", 4), insertKeyFor("5²", 2, CalculatorKey.DIGIT_7))
        assertEquals(Edit("5!*7", 4), insertKeyFor("5!", 2, CalculatorKey.DIGIT_7))
        assertEquals(Edit("|5", 2), insertKeyFor("|", 1, CalculatorKey.DIGIT_5))
        assertEquals(Edit("|5|*π", 5), insertKeyFor("|5|", 3, CalculatorKey.PI))
    }
}
