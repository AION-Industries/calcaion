package com.aion.calculator

import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorKeyKind
import com.aion.calculator.core.Edit
import com.aion.calculator.core.insertKeyFor
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What one keypress does to an expression, including the `*` the grammar refuses to infer.
 *
 * **The engine has no implicit multiplication.** `Parser.parseBinary` reads
 * `val op = (peek() as? Token.Op)?.symbol ?: return left`, so a `(`, a digit or an identifier
 * directly after a primary is a syntax error and `2(3+4)` and `2sin(` both fail to parse. Every `*`
 * below is therefore one the keypad supplied and the parser never would — which is the whole reason
 * [insertKeyFor] exists.
 *
 * **Fourteen of the twenty-three are load-bearing and the other nine pin placement, measured rather
 * than claimed.** The criterion is this file's own: a test is load-bearing when it goes red when one
 * of the four terms in `needsImplicitMultiply` is removed. Each was removed in turn:
 *
 * 1. **Nothing precedes the caret — three.** `a digit after nothing just inserts`, `a function's own
 *    open paren never triggers a multiply for itself`, `no key can produce a leading multiply`.
 * 2. **The character ends a value — five.** `a digit after a multiply needs no multiply`, `a function
 *    after an operator needs no multiply`, `a function after another function's open paren needs no
 *    multiply`, `the multiply is decided at the cursor and not at the end of the string`, and
 *    `a non-ASCII digit is not a value end`.
 * 3. **The key begins an operand — four.** `an operator after a digit needs no multiply`, `a decimal
 *    point after a digit continues the number`, `a percent ends a value, so a digit after one is
 *    given a multiply`, and the per-key table.
 * 4. **It is not number continuation — three.** `a digit after a digit continues the number rather
 *    than multiplying`, `a digit after a decimal point continues the number`, and the per-key table.
 *
 * **Fourteen distinct, because the table is named by two guards.** The nine that pin placement are
 * the four `a constant after …` tests, `a digit after a constant the keypad never inserts is still
 * given a multiply`, the three `a function after …` tests, and `a postfix key after a sum opens an
 * argument list the engine will refuse`; a placement mistake is *visible* — a red expression — where
 * `2π` and `2.*7` are the two silent wrong parses this rule prevents.
 *
 * **The three tests an earlier version of this sentence named were two guards' tests and one
 * placement test, so the measurement is 14 rather than 3.** The placement tests still earn their
 * place: `a digit after a constant the keypad never inserts` pins the value-end rule as a
 * *category*, so a predicate rewritten as the two glyphs `π` and `e` fails it and nothing else does.
 */
class KeyInsertTest {

    @Test
    fun `a digit after nothing just inserts`() {
        // Nothing precedes the caret, so there is no value to multiply into, and the caret lands
        // after the one character it inserted.
        assertEquals(Edit("7", 1), insertKeyFor("", 0, CalculatorKey.DIGIT_7))
    }

    @Test
    fun `a digit after a digit continues the number rather than multiplying`() {
        // **The one case where a value-end and an operand-begin meet and the answer is still no
        // multiply**, because a digit is the only key that extends what is already there rather than
        // starting something beside it: `2` then `7` is twenty-seven, and `2*7` is fourteen. It is
        // also the case that proves the two halves of the rule are separate terms — the same previous
        // character and the same `beginsOperand()` answer give `2*π` in `a constant after a digit`.
        assertEquals(Edit("27", 2), insertKeyFor("2", 1, CalculatorKey.DIGIT_7))
    }

    @Test
    fun `a digit after a multiply needs no multiply`() {
        // A `*` is not a value end, which is the other half of the rule: after an operator there is
        // nothing to multiply into, and a second `*` would be a syntax error the user cannot see a
        // reason for.
        assertEquals(Edit("2*7", 3), insertKeyFor("2*", 2, CalculatorKey.DIGIT_7))
    }

    @Test
    fun `a constant after a digit is given a multiply`() {
        // **The silent-parse case, and the reason letters are in the rule.** `Tokenizer.scanIdent`
        // stops only at a non-identifier, so `2π` lexes as the number `2` followed by the identifier
        // `π` with no operator between them — which is not a syntax error, it is a parse the engine
        // rejects as an unknown expression rather than reporting where the user went wrong. Every
        // other mistake this rule can make is visible, and this one is not.
        assertEquals(Edit("2*π", 3), insertKeyFor("2", 1, CalculatorKey.PI))
    }

    @Test
    fun `a constant after a constant is given a multiply`() {
        // `πe` is one identifier to `scanIdent`, not two constants, so this is the same silent parse
        // as the case above reached from the other side.
        assertEquals(Edit("π*e", 3), insertKeyFor("π", 1, CalculatorKey.EULER))
    }

    @Test
    fun `a constant after a closed paren is given a multiply`() {
        // `)` is the second value end, and it is the only one that is not also a letter or a digit:
        // `(1+2)π` is a primary followed by an identifier, which `parseBinary` stops on.
        //
        // **Seven, not the eight the brief gave.** `(1+2)` is five characters and the multiply plus
        // the glyph are two, so the text is seven and the caret is five plus two — which is the same
        // `clamped + inserted.length` the brief states two paragraphs further down, applied to a
        // number the brief then got wrong. The brief claims to have corrected three of the plan's
        // cursors; this is a fourth, in the brief rather than the plan.
        assertEquals(Edit("(1+2)*π", 7), insertKeyFor("(1+2)", 5, CalculatorKey.PI))
    }

    @Test
    fun `a digit after a constant the keypad never inserts is still given a multiply`() {
        // **The constant is `φ`, U+03C6 GREEK SMALL LETTER PHI** — the third entry in the engine's
        // `CONSTANTS` table, and one the keypad has no key for: `PI` inserts `π`, `EULER` inserts
        // `e`, and no other entry in `CalculatorKey.entries` inserts a constant.
        //
        // It is the test that pins the rule as a *category*. It is non-ASCII, so it is not `π`, and
        // it is not `e`, so a predicate rewritten as the two glyphs the keypad happens to insert
        // fails here while every other test in this file still passes. It also cannot be rescued by
        // spelling out the engine's own five constants: `c` and `g` are ASCII letters and would
        // have to be listed by name, and the next constant or function name the engine grows would
        // have to be listed too. `Char.isLetter()` is one predicate that is right about every
        // identifier the tokenizer scans — **`_` excepted, and it is the exception that matters.**
        // `Tokenizer.isIdentStart` is `c.isLetter() || c == '_'`, so `_` *ends* a value here as a
        // letter would, and `Tokenizer.scanNumber` reads `[0-9_]*`, so the same `_` *extends* the
        // literal to its left: it plays both halves of the rule at once. No key among the
        // thirty-nine inserts `_`, so the rule says nothing about it today. **The day one does, this
        // rule has to grow a `_` case decided together with the number-continuation term in the same
        // commit, because `_` on its own reproduces the `2.*7` bug that `a digit after a decimal
        // point continues the number` exists to catch** — and a file whose KDoc spells out that the
        // two halves move together is exactly where someone would half-fix it.
        //
        // Note the direction: a digit follows a letter here, so the number-continuation term does
        // not apply. `φ7` is one identifier to `scanIdent`, and an identifier the engine cannot
        // resolve is an error the user can see — visible rather than silent, but an error the user
        // did not make.
        assertEquals(Edit("φ*7", 3), insertKeyFor("φ", 1, CalculatorKey.DIGIT_7))
    }

    @Test
    fun `a percent ends a value, so a digit after one is given a multiply`() {
        // **The engine's `%` is a postfix and not a binary operator**, so `2%` is a complete
        // expression and the engine evaluates it to `0.02` — measured, not argued. `Ops.PERCENT` is
        // in `Ops.POSTFIX`, `Parser.parsePostfix` takes it, and `Parser.binaryPrecedence` returns
        // `null` for it, so `parseBinary` finds no operator and stops. **That makes `%` a closer in
        // exactly the sense `)` is one**, and it is why `2%7` — the text the keypad used to compose —
        // is not percent-of at all: the `7` is left over and `Parser.parse` throws "end of
        // expression" on it. `2%*7` is the consistent answer and is `0.14`.
        assertEquals(Edit("2%*7", 4), insertKeyFor("2%", 2, CalculatorKey.DIGIT_7))
        // The letter and the call, to show the arm is about the *character* on the left and not
        // about digits in particular: `2%` then `sin(` is the same `2%*sin(` shape as `2` then `sin(`.
        assertEquals(Edit("2%*sin(", 7), insertKeyFor("2%", 2, CalculatorKey.SINE))
        // **And the arm must not fire for a key that continues a term**, or every key after a `%`
        // would be given a multiply and `2%` then `%` would be `2%*%` — which is the same class of
        // mistake as `2.*7`, in the mirror direction.
        assertEquals(Edit("2%+", 3), insertKeyFor("2%", 2, CalculatorKey.ADD))
    }

    @Test
    fun `a postfix key after a sum binds to the term it follows`() {
        // **Postfixes, as the glyphs are drawn.** `2+3` then `x²` is `2+3²` — the superscript binds
        // to the `3`, which is what a superscript means — and `!` the same: `2+3!`. These keys used
        // to insert `square(`/`factorial(` and open an argument list nothing was typed into, which
        // the engine refused with an arity error the user did not cause, and the monitor spelled the
        // function's name where the glyph pressed was. `beginsOperand` answers `false` for both now,
        // for the same reason it does for `PERCENT`: they continue the term to their left.
        assertEquals(Edit("2+3²", 4), insertKeyFor("2+3", 3, CalculatorKey.POWER_TWO))
        assertEquals(Edit("2+3!", 4), insertKeyFor("2+3", 3, CalculatorKey.FACTORIAL))
    }

    @Test
    fun `a function after a digit is given a multiply`() {
        // A function call is a value of its own and follows a multiply, and the caret lands after
        // the `(` rather than after the name: the argument list is still open, which is what
        // `ParenBalance`'s ghost then counts.
        assertEquals(Edit("2*sin(", 6), insertKeyFor("2", 1, CalculatorKey.SINE))
    }

    @Test
    fun `a function after a closed paren is given a multiply`() {
        // `(1+2)√(` is a primary followed by an identifier, so `parseBinary` stops on it. Eight
        // characters, caret at eight.
        assertEquals(Edit("(1+2)*√(", 8), insertKeyFor("(1+2)", 5, CalculatorKey.SQUARE_ROOT))
    }

    @Test
    fun `an operator after a digit needs no multiply`() {
        // `beginsOperand` is `false` for an operator, so no multiply is offered — and the caret is
        // left at the end of the expression, ready for the operand the operator is waiting on.
        assertEquals(Edit("2+", 2), insertKeyFor("2", 1, CalculatorKey.ADD))
    }

    @Test
    fun `a function after an operator needs no multiply`() {
        assertEquals(Edit("2+sin(", 6), insertKeyFor("2+", 2, CalculatorKey.SINE))
    }

    @Test
    fun `a function after another function's open paren needs no multiply`() {
        // **A multiply here would be a syntax error rather than a wrong answer**, which is the reason
        // this is a test and not a comment: `(sin(*` has no primary after the `(`, so the engine
        // throws and the user is told the expression is malformed by their own last two presses.
        assertEquals(Edit("sin(cos(", 8), insertKeyFor("sin(", 4, CalculatorKey.COSINE))
    }

    @Test
    fun `the multiply is decided at the cursor and not at the end of the string`() {
        // The caret at the end of a three-character string is one character past the `4`, so the
        // character before it is `4` and the multiply goes in front of the glyph: `2*4*π`, five
        // characters, caret at five.
        assertEquals(Edit("2*4*π", 5), insertKeyFor("2*4", 3, CalculatorKey.PI))
        // **And the same expression with the caret one place to the left, which is what makes this
        // test about the cursor.** Here the character before the caret is `*`, so nothing is
        // inserted in front and the glyph lands *between* the `*` and the `4`. A rule that read the
        // end of the string instead would answer `2*4*π` to both, and the brief's own single case —
        // cursor 3 on a three-character string — is the end of the string, so it cannot tell the
        // two rules apart at all. This second assertion is the one that can.
        assertEquals(Edit("2*π4", 3), insertKeyFor("2*4", 2, CalculatorKey.PI))
    }

    @Test
    fun `a decimal point after a digit continues the number`() {
        // **`2.` is a number and `2*.` is not**, so `DECIMAL` answers `false` for `beginsOperand()`.
        // `Tokenizer.scanNumber` scans `[0-9_]* ('.' [0-9_]*)?`, and a bare `.` after a multiply
        // scans to the single character `.`, which line 107 rejects before it ever reaches
        // `BigDecimal`. The digit before the point is what makes the point legal, so a `.` continues
        // the literal to its left exactly as a digit does.
        assertEquals(Edit("2.", 2), insertKeyFor("2", 1, CalculatorKey.DECIMAL))
    }

    @Test
    fun `a digit after a decimal point continues the number`() {
        // **The case the `.` arm in `endsValue` makes, and the one it makes silently wrong if that
        // arm is added without the matching one in the continuation term.** `Tokenizer.scanNumber`
        // scans `[0-9_]* ('.' [0-9_]*)?`, so the second arm is as much part of the literal as the
        // first: `2.7` is one `BigDecimal`. A continuation term that named only ASCII digits would
        // answer `2.*7` here — a multiply the user never pressed, evaluating to fourteen.
        //
        // Nothing else in the class can see that mistake. Every other case here either has no `.` or
        // expects a multiply anyway, so `2.` followed by a digit is the one assertion that fails if
        // somebody later "simplifies" the term back to `previous.isAsciiDigit()`, which is why it is
        // a test rather than the comment above it.
        assertEquals(Edit("2.7", 3), insertKeyFor("2.", 2, CalculatorKey.DIGIT_7))
    }

    @Test
    fun `a function after a decimal point is given a multiply`() {
        // **A `.` is a value end, which is the other half of the case above and the reason it is not
        // the only one.** `scanNumber` rejects a bare `.` but accepts a trailing one — `2.` scans to
        // the literal `"2."`, which is neither empty nor `"."`, so it survives the guard and is
        // normalised to `2.0`. So `2.` is a finished number, and `2.sin(` is the same silent wrong
        // parse as `2π`: the tokenizer would read the number `2.` and then the identifier `sin`.
        assertEquals(Edit("2.*sin(", 7), insertKeyFor("2.", 2, CalculatorKey.SINE))
    }

    @Test
    fun `a constant after a decimal point is given a multiply`() {
        // The letter half of the same rule, reached from the same starting point: `2.π` is a number
        // followed by an identifier with no operator between them, and `parseBinary` stops on it.
        assertEquals(Edit("2.*π", 4), insertKeyFor("2.", 2, CalculatorKey.PI))
    }

    @Test
    fun `a function's own open paren never triggers a multiply for itself`() {
        // The multiply is a property of the character *before* the caret, and on an empty expression
        // there is no character before it — so a function opens its argument list without one.
        assertEquals(Edit("sin(", 4), insertKeyFor("", 0, CalculatorKey.SINE))
    }

    @Test
    fun `every key is total, and every key's exact text and caret are pinned against a digit`() {
        // **The table is the assertion, and it is a table of *exact* answers rather than of
        // properties.** The version this replaces asserted that the result ends with the key's own
        // insert and that the caret is at the end of the result — and **both of those survive an
        // inverted verdict**, because `2` then `÷` composes `2*/` and the string still ends with `/`
        // and the caret is still at its end. Five keys could be moved into the wrong branch of
        // `beginsOperand` and the whole suite stayed green. **An exact expected value per key is
        // what makes that flip fail**, because the flipped key's row is then a different string and
        // not merely a differently-shaped one.
        //
        // **`2` with the caret at 1 is the probe, and it is the probe that isolates the key.** The
        // character before the caret is an ASCII digit, so the value-end guard is satisfied by
        // construction and the answer is decided by the other three terms alone: whether this key
        // begins an operand, whether it is one ASCII digit, and whether anything precedes it.
        //
        // **The groups below are the three branches of [beginsOperand] itself, not three guesses
        // about them**, and every row was read off that `when` and then checked back against it.
        // Twenty-six rows get a `*` and they are exactly the twenty-six named keys [beginsOperand]
        // puts in its `true` branch: none of them inserts a single ASCII digit, so the
        // number-continuation term cannot cancel any of them. Eleven rows append plainly and are the
        // eleven keys its `false` branch
        // names that insert at all. Four rows return the expression untouched and are its other
        // four, the keys that are not `INSERT` and so never reach the rule. The ten digits are the
        // remaining ten, and they are the only rows where the continuation term is what withholds the
        // `*` — `beginsOperand` answers `true` for every one of them.
        //
        // **Two of the rows are the ones worth reading twice.** `CHANGE_SIGN` is `2*(-` rather than
        // `2(-`, and `beginsOperand` has to say `true` for it because `(-` opens a value — a `false`
        // there composes `2(-`, which `parseBinary` stops on and `parse` rejects. `RECIPROCAL` is
        // `2^(-1)` rather than `2*^(-1)`: it *binds to the term on its left*, exactly as `POWER` does.
        // **`ABSOLUTE_VALUE` is the third: an opening `|` begins a value, so after `2` the row is
        // `2*|`; the closing press is the parity guard's, exercised in `FunctionScopeAndSymbolsTest`
        // where the pipe count is odd and no multiply may precede it.**
        val expected = mapOf(
            // [beginsOperand]'s `true` branch, twenty-six keys, and every one of them gets the `*`.
            CalculatorKey.CHANGE_SIGN to Edit("2*(-", 4),
            CalculatorKey.SINE to Edit("2*sin(", 6),
            CalculatorKey.COSINE to Edit("2*cos(", 6),
            CalculatorKey.TANGENT to Edit("2*tan(", 6),
            CalculatorKey.LOG_BASE_TEN to Edit("2*log(", 6),
            CalculatorKey.NATURAL_LOG to Edit("2*ln(", 5),
            CalculatorKey.SQUARE_ROOT to Edit("2*√(", 4),
            CalculatorKey.PI to Edit("2*π", 3),
            CalculatorKey.EULER to Edit("2*e", 3),
            CalculatorKey.TEN_TO_THE_X to Edit("2*10^", 5),
            CalculatorKey.COTANGENT to Edit("2*cot(", 6),
            CalculatorKey.SECANT to Edit("2*sec(", 6),
            CalculatorKey.COSECANT to Edit("2*csc(", 6),
            CalculatorKey.SINH to Edit("2*sinh(", 7),
            CalculatorKey.COSH to Edit("2*cosh(", 7),
            CalculatorKey.TANH to Edit("2*tanh(", 7),
            CalculatorKey.ARCSINE to Edit("2*arcsin(", 9),
            CalculatorKey.ARCCOSINE to Edit("2*arccos(", 9),
            CalculatorKey.ARCTANGENT to Edit("2*arctan(", 9),
            CalculatorKey.ARCCOTANGENT to Edit("2*arccot(", 9),
            CalculatorKey.ABSOLUTE_VALUE to Edit("2*|", 3),
            // **The second layer's fourth row, and the four keys that took the implicit multiply with
            // it.** `log_b(` is the two-argument call among them and the rule has to be about the name
            // rather than the bracket, so the table is what holds that rather than the rule's prose.
            CalculatorKey.LOG_BASE to Edit("2*log_b(", 8),
            CalculatorKey.ARCSINH to Edit("2*arcsinh(", 10),
            CalculatorKey.ARCCOSH to Edit("2*arccosh(", 10),
            CalculatorKey.ARCTANH to Edit("2*arctanh(", 10),
            CalculatorKey.OPEN_PAREN to Edit("2*(", 3),
            // The ten digits: `beginsOperand` is `true` for all ten, and the continuation term is
            // what answers no, because `2` then `7` is twenty-seven and `2*7` is fourteen.
            CalculatorKey.DIGIT_0 to Edit("20", 2),
            CalculatorKey.DIGIT_1 to Edit("21", 2),
            CalculatorKey.DIGIT_2 to Edit("22", 2),
            CalculatorKey.DIGIT_3 to Edit("23", 2),
            CalculatorKey.DIGIT_4 to Edit("24", 2),
            CalculatorKey.DIGIT_5 to Edit("25", 2),
            CalculatorKey.DIGIT_6 to Edit("26", 2),
            CalculatorKey.DIGIT_7 to Edit("27", 2),
            CalculatorKey.DIGIT_8 to Edit("28", 2),
            CalculatorKey.DIGIT_9 to Edit("29", 2),
            // [beginsOperand]'s `false` branch, the eleven of its fifteen that insert at all.
            // `POWER_TWO` and `FACTORIAL` are the two that moved here: postfixes now, they append to
            // the term before them exactly as `PERCENT` does, with no multiply in front.
            CalculatorKey.POWER_TWO to Edit("2²", 2),
            CalculatorKey.FACTORIAL to Edit("2!", 2),
            CalculatorKey.DECIMAL to Edit("2.", 2),
            CalculatorKey.ADD to Edit("2+", 2),
            CalculatorKey.SUBTRACT to Edit("2-", 2),
            CalculatorKey.MULTIPLY to Edit("2*", 2),
            CalculatorKey.DIVIDE to Edit("2/", 2),
            CalculatorKey.PERCENT to Edit("2%", 2),
            CalculatorKey.POWER to Edit("2^", 2),
            CalculatorKey.RECIPROCAL to Edit("2^(-1)", 6),
            CalculatorKey.CLOSE_PAREN to Edit("2)", 2),
            // And the other four, which `insertKeyFor` returns before it looks at the text at all.
            CalculatorKey.EQUALS to Edit("2", 1),
            CalculatorKey.CLEAR to Edit("2", 1),
            CalculatorKey.ANGLE_MODE to Edit("2", 1),
            CalculatorKey.SECOND_FUNCTIONS to Edit("2", 1),
        )
        assertEquals(
            "the table must hold a row for every key and no row twice",
            CalculatorKey.entries.toSet(),
            expected.keys,
        )
        // **Collected rather than asserted one key at a time, so one failure names every key whose
        // verdict is wrong** — the mutation this catches moves six keys at once.
        val actual = CalculatorKey.entries.associateWith { insertKeyFor("2", 1, it) }
        assertEquals(
            "keys whose edit after '2' with the caret at 1 is not the one the table pins",
            emptyList<String>(),
            expected.keys.filter { expected[it] != actual[it] }.map { "$it is ${actual[it]}, pinned ${expected[it]}" },
        )
    }

    @Test
    fun `no key can produce a leading multiply`() {
        // On an empty expression there is no character before the caret, so the rule cannot fire and
        // the result is the key's own text with the caret after it — for all fifty-one keys.
        //
        // **The literal form of this assertion — "the result does not start with `*`" — is not
        // available, and the reason is `MULTIPLY` itself: its own insert text *is* `*`, so the one
        // key that can begin an expression with a multiply is the key labelled `×`. Asserting that
        // instead would fail on exactly one key and would not be about the rule. This form says the
        // stronger thing anyway — that nothing is ever placed in front of a key's text — and it
        // walks the same fifty-one keys.
        for (key in CalculatorKey.entries) {
            val edit = insertKeyFor("", 0, key)
            if (key.kind == CalculatorKeyKind.INSERT) {
                assertEquals(
                    "$key at an empty expression must insert only its own text, and got '${edit.text}'",
                    Edit(key.insert, key.insert.length),
                    edit,
                )
            } else {
                assertEquals(
                    "$key is ${key.kind} and must return an empty expression unchanged",
                    Edit("", 0),
                    edit,
                )
            }
        }
    }

    @Test
    fun `a non-ASCII digit is not a value end`() {
        // **U+0663 ARABIC-INDIC DIGIT THREE, the character `Tokenizer`'s own KDoc names.** `Char.isDigit`
        // is `Character.isDigit` and is true for it; the tokenizer refuses it by name and refuses
        // every non-ASCII code point out of a number literal. A predicate written with `isDigit()`
        // would call this a value end, inject `*`, and hand the engine `٣*7` — which is a visible
        // syntax error rather than a wrong answer, so this is the cheap half of the ruling, but it
        // is the half where the app and the tokenizer disagree about what a digit is.
        //
        // The digit to the *left* of the caret is what has to end a value here, and it does not:
        // `٣` is not in `'0'..'9'`. So the multiply is not placed and the two characters concatenate
        // — the same answer the second test gets for `2` then `7`, arrived at by a different route,
        // because that test's exception needs an ASCII digit on both sides and this one's does not
        // need the exception at all.
        assertEquals(Edit("٣7", 2), insertKeyFor("٣", 1, CalculatorKey.DIGIT_7))
    }
}
