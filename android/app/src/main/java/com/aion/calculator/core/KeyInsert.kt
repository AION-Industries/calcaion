package com.aion.calculator.core

/**
 * What pressing one key does to the expression, which is not always "insert some text".
 *
 * **The grammar has no implicit multiplication.** `Parser.parseBinary` reads
 * `val op = (peek() as? Token.Op)?.symbol ?: return left`, so a `(`, a digit or an identifier
 * placed directly after a primary is a syntax error: `2(3+4)` and `2sin(` both fail to parse. The
 * keypad therefore supplies the `*` the engine refuses to infer, and this function is the one place
 * it decides to.
 *
 * **A key that is not [CalculatorKeyKind.INSERT] returns the expression unchanged**, rather than
 * throwing or inserting nothing. The reducer switches on `kind` before it ever calls this, so the
 * branch is unreachable in the app — and totality is exactly why it is here. It is what lets
 * `KeyInsertTest` walk `CalculatorKey.entries` instead of a hand-picked list that would go stale
 * the moment a key was added.
 *
 * **The multiply is placed by looking at the character immediately before the cursor, and nowhere
 * else.** A rule that read the end of the string would put the multiply in the wrong place the
 * moment the user edited mid-string, which is the one thing a caret exists to allow. The cursor is
 * clamped through [clampCursor] rather than through a third copy of `cursor.coerceIn(0, text.length)`
 * — see `ExpressionText.kt`, which holds that rule and the one deliberate exception to it.
 *
 * **A line the engine can never read is accepted rather than prevented, and this function is where it
 * happens.** `%` on an empty line then `5` composes `%*5`; `)` on its own composes `)`. Neither can
 * evaluate, and `CalculatorCore.recompute` nulls `preview` *and* `error` on a failure, so the screen
 * shows nothing at all — no red, no preview, no hint that the line is nonsense. **It is still the
 * right outcome, for two reasons.** §5.3 already rules that an unevaluable expression while typing is
 * not an error, and refusing the keypress is the one thing the text model exists to avoid: a keypad
 * that silently drops `%` on an empty line teaches the user that keys are unreliable, and a stateful
 * "is this key legal here" table would have to duplicate the parser's grammar to be correct — a second
 * grammar, free to disagree with the first, which is the failure this file's whole `beginsOperand`
 * argument exists to prevent. The cost is a silent line the user clears with `AC`, and it is paid
 * only on inputs no one types by accident twice.
 */
internal fun insertKeyFor(expression: String, cursor: Int, key: CalculatorKey): Edit {
    val at = clampCursor(expression, cursor)
    if (key.kind != CalculatorKeyKind.INSERT) return Edit(expression, at)

    val splice = if (needsImplicitMultiply(expression, at, key)) "*${key.insert}" else key.insert
    return insertAt(expression, at, splice)
}

/**
 * Whether the character before the caret ends a value that [key] may not simply be appended to.
 *
 * **The predicate is the ASCII range, `)`, a `.`, `%`, the postfix glyphs or a letter, and each of
 * the six is there for a reason found in the parser and the tokenizer rather than chosen here.**
 *
 * 1. **ASCII `'0'..'9'` and not [Char.isDigit].** `Char.isDigit` is `Character.isDigit` and is true
 *    for every Unicode `Nd` code point, and `Tokenizer`'s own KDoc refuses exactly that by name —
 *    Arabic-Indic `٣` (U+0663) would be scanned into a number literal and blow up inside
 *    `BigDecimal`. An app that classified one as ending a value while the tokenizer refused it as a
 *    number is the cross-layer divergence that paragraph exists to prevent.
 * 2. **`)`**, because a closed group is a primary and `Parser` stops on whatever follows it.
 * 3. **`.`, because `Tokenizer.scanNumber` accepts a trailing point.** It scans
 *    `[0-9_]* ('.' [0-9_]*)?`, so `2.` yields the literal `"2."`, which is neither `isEmpty()` nor
 *    `"."` and so survives its own guard on line 107 and is rewritten to `"2.0"` on line 109 — a
 *    complete `BigDecimal`. **A value can end on a decimal point and still be an unfinished number,
 *    and both halves of that sentence are load-bearing:** the `.` ends a value here, and the same
 *    `.` is what makes the digit after it a continuation rather than a new term, which is the other
 *    half of [needsImplicitMultiply]. Adding this arm without changing that term is the mistake that
 *    composes `2.*7` for `2.7`.
 * 4. **`%`, because the engine's `%` is a postfix and not a binary operator — so it *finishes* a value
 *    for the same reason `)` does.** `Ops.PERCENT` is in `Ops.POSTFIX`, `Parser.parsePostfix` takes
 *    it, and `Parser.binaryPrecedence` returns `null` for it, so `parseBinary` finds no operator and
 *    stops where it stands. `2%` is therefore a **complete expression** and the engine evaluates it
 *    to `0.02`, while `2%7` is not percent-of at all: the `7` is left over and `Parser.parse` throws
 *    "end of expression" on it. **`)` is in this rule because a closed group is a primary, and `%` is
 *    in it because a postfixed term is one** — neither begins a value, both end one — so `(1+2)` then
 *    `7` is `(1+2)*7` and `2%` then `7` is `2%*7`, which the engine evaluates to `0.14`. **This is the
 *    one arm of the five whose absence is visible rather than silent**: with no `%` here, `2` then `%`
 *    then `7` composes the text `2%7` and shows a red expression over an input the engine can
 *    already evaluate, so the arm is the keypad refusing to offer the composition rather than the
 *    keypad hiding a wrong value.
 * 5. **A letter, because the engine resolves identifiers to constants.** `Tokenizer.isIdentStart`
 *    is `c.isLetter() || c == '_'`, and every `isIdentStart` character becomes a `Token.Ident`, so
 *    `π` and `e` — and `φ` and `c` and `g`, which the keypad has no key for and the engine's
 *    `CONSTANTS` table still resolves — are values, not stray text. **This fifth case is the one
 *    that is silent when it is wrong:** `2` then `π` composes `2π`, which the tokenizer reads as the
 *    number `2` followed by the identifier `π` with no operator between them. Every other mistake
 *    this rule can make is a visible error the user can see and fix; that one is a wrong parse, or
 *    at worst an error that blames the wrong character.
 * 6. **The postfix glyphs `²`, `³` and `!`, for the same reason `%` is here.** `Ops.SQUARED` and
 *    `Ops.CUBED` are in `Ops.POSTFIX` and `!` is `Token.Bang`, which `Parser.parsePostfix` takes
 *    exactly as it takes `%` — each finishes the term it attaches to, so `5²7` would leave the `7`
 *    over after a complete primary and `5²*7` is the consistent text, just as `2%*7` is. **`|` is
 *    deliberately not in this predicate: it is the one glyph that is both an opener and a closer**,
 *    so the character alone cannot answer — `|` before the caret with an odd pipe count behind it
 *    opened an absolute value and ends nothing, and with an even count it closed one and ends a
 *    value exactly as `)` does. That half is [endsValueAt]'s, which reads the caret's own prefix
 *    rather than the character in isolation.
 *
 * **Why not derive it from the insert text**, which Task 5 already measured cannot work:
 * `insert.isNotEmpty() && !insert.endsWith("(")` **does** separate [SQUARE_ROOT] from [RECIPROCAL]
 * and [SINE] from [ADD] — those pairs are not the problem. **It is simply wrong about both members of
 * each**: it reads `√(` and `sin(` as a term already ending in a call and answers `false` where
 * the answer is `true`, and it reads `^(-1)` and `^` as the start of a value and answers `true` where
 * the answer is `false`. Measured over all fifty-one keys it is right about **nineteen** and wrong
 * about **thirty-two**; over the forty-seven that insert anything at all, **fifteen** and
 * **thirty-two**, and the forty-seven is the denominator that matters because a key with no insert
 * never reaches this rule at all. The rule needs to know two things — what the character to the left
 * *is*, and what this key *means* — and [CalculatorKey.beginsOperand] is the second of them.
 */
private fun Char.endsValue(): Boolean =
    isAsciiDigit() || this == ')' || this == '.' || this == '%' || this == '²' || this == '³' ||
        this == '!' || isLetter()

/**
 * [endsValue] for the character before the caret, with the pipe's two halves told apart.
 *
 * **`|` ends a value only when it closed one.** The pipes in `expression[0, at)` are counted rather
 * than the glyph inspected, because `|5|` and `|5` end in the same character and answer oppositely:
 * after `|5|` a digit is a new term and takes the multiply (`|5|*π`), after `|` it is the absolute
 * value's first operand and takes none (`|5`, never `|*5`). The count is over the caret's prefix
 * only, for the same reason the multiply itself is: a pipe to the right of the caret is not this
 * press's business. Parity is the whole test because pipes pair in order in every line the keypad
 * can compose — an opener with no closer yet is an odd count, a closed pair an even one.
 */
private fun endsValueAt(expression: String, at: Int): Boolean {
    val previous = expression[at - 1]
    if (previous != '|') return previous.endsValue()
    return expression.substring(0, at).count { it == '|' } % 2 == 0
}

/**
 * The literal range, in one place, because [endsValue], the number-continuation term inside
 * [needsImplicitMultiply] and [insertsOneAsciiDigit] all need it and the three must agree.
 *
 * **The tokenizer's rule, `Tokenizer.kt:14-17`: "digit" is always `'0'..'9'` and never
 * [Char.isDigit].** Three call sites reading one definition is the whole point — the three answers
 * below have to be the same answer, or `٣` followed by `7` would concatenate as a number and `π`
 * followed by `7` would not.
 *
 * **The three are not equally load-bearing, and the third is the one that would drift.**
 * [endsValue] and the continuation term are two halves of one decision — adding a character to one
 * and not the other is the `2.*7` bug — so they are already held together by a comment in
 * [needsImplicitMultiply]. **[insertsOneAsciiDigit] is the odd one out, because it asks the
 * question about the *key* rather than about the text:** it is what decides whether the key at the
 * caret is a digit **at all**, so a range that drifted here would cancel the multiply for a key that
 * is not a digit, and nothing in either of the other two sites would notice.
 *
 * **It stays private to this file even though `CalculatorKey.beginsOperand` asks the same question
 * of a label.** That check spells the range out instead, and one duplicate `'0'..'9'` in the same
 * package is cheaper than a fourth call site here: this function is `private` because the three
 * predicates that call it must not drift apart silently, and widening its visibility would tie the
 * digit branch of an enum to the implicit-multiply rule for the sake of one character of syntax.
 */
private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

/**
 * Whether an explicit `*` has to be placed in front of [key].
 *
 * **Four terms, and the first three are each a `return false`.** The null check asks whether there
 * is a character before the caret at all; [endsValue] asks what that character is;
 * [CalculatorKey.beginsOperand] asks what this key means; and the return below is the one exception,
 * which asks about both. **The pair `2` then `7` and `2` then `π` is the sharpest evidence that the
 * middle two are separate**: the previous character ends a value in both and the key begins an
 * operand in both, yet the first must concatenate and the second must not.
 *
 * **`KeyInsertTest` measures all four**, by removing one guard at a time and naming the tests that
 * go red, so "this term is load-bearing" is a count of assertions rather than a claim about one.
 *
 * **A digit after a digit — or after the decimal point inside one — continues the number literal,
 * and that is the only exception.** It is not a special case about digits being digits; it is the
 * tokenizer's `scanNumber` scanning `[0-9_]* ('.' [0-9_]*)?`, whose second arm is as much part of the
 * literal as its first. So a second ASCII digit extends one literal rather than starting a new term,
 * and so does a digit after a `.` in that literal: `2.7` is one number and `2.*7` is two terms and
 * a multiply the user never pressed. **The `.` arm is not optional once [endsValue] has one, and
 * dropping it is silent in the worst way available here** — a wrong value rather than a red
 * expression — which is why `KeyInsertTest` holds `2.` then `7` for its own sake.
 *
 * A digit after `)` is not in a literal — `(1+2)7` is a primary followed by a number — and a digit
 * after a letter is not either, because `scanIdent` runs on until a character that is neither an
 * identifier start nor an ASCII digit, so `π7` is *one* unknown identifier. Two of those four
 * continue and two do not, which is why this term names the characters *inside* a literal rather
 * than asking whether the previous one ends a value: that question cannot tell them apart.
 *
 * **`DECIMAL` is deliberately not an exception.** It does not begin an operand at all
 * (`CalculatorKey.beginsOperand`), because `2.` is a number and `2*.` is not: a bare `.` after a
 * multiply scans to the single character `.`, which `Tokenizer.scanNumber` rejects at its own line
 * 107 — `if (literal.isEmpty() || literal == ".")` — before it ever reaches `BigDecimal`. A leading
 * `.` is a user error in this calculator and the honest outcome for one is a visible error, not a
 * multiply injected in front of it.
 */
private fun needsImplicitMultiply(expression: String, at: Int, key: CalculatorKey): Boolean {
    if (at == 0) return false
    val previous = expression[at - 1]
    // **The closing pipe takes no multiply in front of it.** `|5` then `|x|` must compose `|5|`, and
    // the value-end guard below would otherwise read the `5` as a finished term and compose `|5*|` —
    // an absolute value whose insides end in an operator. An odd pipe count before the caret is an
    // absolute value still open, so this press closes it rather than opening a new term beside it;
    // that is the same parity [endsValueAt] reads from the other side.
    if (key == CalculatorKey.ABSOLUTE_VALUE &&
        expression.substring(0, at).count { it == '|' } % 2 == 1
    ) {
        return false
    }
    if (!endsValueAt(expression, at)) return false
    if (!key.beginsOperand()) return false
    return !(key.insertsOneAsciiDigit() && (previous.isAsciiDigit() || previous == '.'))
}

/**
 * The same insertion for a **composed operand** the keypad's own keys cannot spell — the matrix
 * editor's `[[a,b],[c,d]]` today (Phase 3, batch 5).
 *
 * **One insert path, two entrances.** `insertKeyFor` reads a key's constant insert; this reads the
 * text the matrix editor composed from its grid. The multiply rule is *the same rule* rather than a
 * copy: a matrix literal opens a value the way `sqrt(` does, so a character before the caret that
 * ends a value — `2`, `)`, `.` — takes the `*` in front of the bracket, by [endsValue] and the one
 * `true` a literal answers by nature. **`endsValue` is private to this file and stays so** — the
 * new function lives beside it for the same reason [needsImplicitMultiply] does: the three
 * predicates that must agree live in one file, and a second entrance does not make a second home.
 *
 * **The text is inserted verbatim and never re-decided here.** What the editor composed is data
 * — cells are `[−] number` by the engine's own §6.1, and the editor's model enforces that before
 * this function is reached — so an insertion that re-parsed or "fixed" the text would be a second
 * grammar over data that already has one.
 */
internal fun insertTextFor(expression: String, cursor: Int, text: String): Edit {
    val at = clampCursor(expression, cursor)
    if (text.isEmpty()) return Edit(expression, at)
    val previous = if (at == 0) null else expression[at - 1]
    // A composed operand always opens a value — that is what a literal is — so the key question
    // of [needsImplicitMultiply] is answered `true` here and only the left-hand half is read.
    val splice = if (previous != null && endsValueAt(expression, at)) "*$text" else text
    return insertAt(expression, at, splice)
}

/**
 * Whether this key is one of the ten digits — **read from the insert text, which is one character
 * and one of `'0'..'9'`, rather than from the label or from a list of the ten names.**
 *
 * A list would go stale the moment a digit key were added and would have to be remembered; the
 * insert text is already the thing that reaches the tokenizer, so this asks the tokenizer's question
 * about it rather than a second question about the key. `DECIMAL` is the near miss and the reason
 * this is a range and not a length test — its insert is also one character.
 */
private fun CalculatorKey.insertsOneAsciiDigit(): Boolean = insert.length == 1 && insert[0].isAsciiDigit()
