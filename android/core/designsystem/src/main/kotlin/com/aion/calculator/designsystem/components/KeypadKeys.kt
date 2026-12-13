package com.aion.calculator.designsystem.components

/**
 * The keypad: phase-1 §4.6's five rows of four, and §4.8's deliberate absence of a backspace.
 *
 * **Every key here is the spec's, and the *shape* is the part that matters.** §4.8 records the bottom
 * row as `0` (span 2) · `.` · `=` and says it "has no room" for a backspace, and D10 in the phase-1
 * decisions log rules that backspace lives in the display's action row. **That is a decision somebody
 * will try to helpfully undo** — a keypad without a backspace looks broken to anyone who has not read
 * §4.8, and the natural repair is to make room. So the rows are data and `LayoutSampleTest` holds
 * them, and moving a key is a failing test rather than a reviewer's opinion.
 */
internal object KeypadKeys {

    /**
     * The five rows, in the spec's order.
     *
     * **The roles are the budget, and they are read off the tiers rather than chosen for the picture.**
     * The digits and `AC` are the 70% `SOLID` tier, the six operations are the 20% `TRANSLUCENT` tier
     * and `=` alone is the 10% `ACCENT` tier — which is exactly §7's table, and it is the reason no
     * key in this block can be given a second accent surface: §7 lists three 10% users and two of them
     * are already built.
     *
     * **`±` and `%` are [KeyRole.OPERATOR] and not a role of their own.** They are operations on the
     * expression, `KeyRole` has no unary value, and adding one would be a change to Task 14's enum that
     * Plan 4's brief does not authorise. It is a judgement and it is recorded here: an operator tier of
     * 22sp is the right weight for `±` beside `÷`, and a unary role would have wanted the scientific
     * block's 17sp, which is too small for a key in the row a thumb lands on first.
     */
    val ROWS: KeyRows = listOf(
        listOf(
            KeySpec("AC", "all clear", KeyRole.DESTRUCTIVE),
            KeySpec("±", "change sign", KeyRole.OPERATOR),
            KeySpec("%", "percent", KeyRole.OPERATOR),
            KeySpec("÷", "divide", KeyRole.OPERATOR),
        ),
        listOf(
            KeySpec("7", "seven", KeyRole.NUMBER),
            KeySpec("8", "eight", KeyRole.NUMBER),
            KeySpec("9", "nine", KeyRole.NUMBER),
            KeySpec("×", "multiply", KeyRole.OPERATOR),
        ),
        listOf(
            KeySpec("4", "four", KeyRole.NUMBER),
            KeySpec("5", "five", KeyRole.NUMBER),
            KeySpec("6", "six", KeyRole.NUMBER),
            KeySpec("−", "subtract", KeyRole.OPERATOR),
        ),
        listOf(
            KeySpec("1", "one", KeyRole.NUMBER),
            KeySpec("2", "two", KeyRole.NUMBER),
            KeySpec("3", "three", KeyRole.NUMBER),
            KeySpec("+", "add", KeyRole.OPERATOR),
        ),
        // The bottom row, and the only row in either block that is not four keys long. `0` carries
        // `columns = 2` and the row still sums to four, so the row is full rather than short.
        listOf(
            KeySpec("0", "zero", KeyRole.NUMBER, columns = 2),
            KeySpec(".", "decimal point", KeyRole.NUMBER),
            KeySpec("=", "equals", KeyRole.EQUALS),
        ),
    )

    /** The bottom row, named so a test can hold it without restating the index. */
    const val BOTTOM_ROW_INDEX = 4

    /**
     * The backspace that is not here.
     *
     * **A named string, and a test asserting the keypad does not contain it.** Writing the word into
     * the production file is what makes the assertion about *this* keypad rather than about a regex:
     * `LayoutSampleTest` walks the five rows and fails if any key's label *or* description mentions
     * it, and the failure names the key. D10 and §4.8 are the reason, and this constant is where the
     * reason is kept next to the code that could undo it.
     */
    const val BACKSPACE_LABEL = "backspace"
}
