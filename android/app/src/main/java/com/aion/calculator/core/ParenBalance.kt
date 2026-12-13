package com.aion.calculator.core

/**
 * How many `(` the user has opened and not yet closed, **as of the cursor**.
 *
 * This one integer is the entire ghost-parenthesis feature. §5.1's rule is that the same count is
 * simultaneously the number of `)` to draw after the caret and the number to append before the
 * expression is handed to the engine:
 *
 * ```
 * display:  expression[0, cursor) + "|" + ")" * n + expression[cursor, end)
 * evaluate: expression[0, cursor) + ")"  * n + expression[cursor, end)
 * ```
 *
 * One count, two uses, and they cannot disagree because there is only one of them. Nothing stores
 * a ghost: no list of positions, no "was this auto-closed" flag. **That is the whole design**, and
 * it is why a deleted `(` takes its ghost with it for free — the ghost was never anywhere except in
 * this number.
 *
 * The scan is only over `expression[0, cursor)`. A `(` the user has scrolled past on the right is
 * not the cursor's problem, and counting it would make the caret jump as the user moves left.
 *
 * The cursor is clamped rather than trusted. It comes from a `TextField`'s `TextRange` and from
 * arithmetic on two strings, and `String.substring` throws rather than saturating — so an
 * out-of-range cursor is a crash in a function whose whole job is to be called on every keystroke.
 */
internal fun unclosedOpenParens(expression: String, cursor: Int): Int {
    val end = cursor.coerceIn(0, expression.length)
    var open = 0
    for (index in 0 until end) {
        when (expression[index]) {
            '(' -> open++
            ')' -> if (open > 0) open--
        }
    }
    return open
}
