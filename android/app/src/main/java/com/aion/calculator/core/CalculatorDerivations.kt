package com.aion.calculator.core

import com.aion.calculator.core.engine.ExpressionError

/**
 * The two derivations the reducer is built from, and the one error `=` reports for input the parser
 * cannot follow.
 *
 * **These were at the foot of `CalculatorCore.kt`, which was 524 lines after Task 6 and over the
 * project's 500 cap.** The split is by responsibility and the code already had the seam:
 * `CalculatorDerivationTest` is a third file whose own KDoc says *"`CalculatorCoreTest` is what the
 * *actions* do, `CalculatorCommitTest` is what `=` does, and this is what the two derivations do"* — and a
 * production file that answers the same question beside its test is where those three belong.
 *
 * **Nothing here is a reduction and nothing here touches the engine.** [withExpression] sets the text and
 * the caret and derives nothing; [displayExpression] builds the string the engine is handed. Both are
 * `CalculatorUiState` extensions in the same package, so moving them here changed no import and no
 * signature — which is the check a move like this needs.
 *
 * **[EXPRESSION_TOO_DEEP] is here for the third reason rather than the two obvious ones.** It is a value
 * the core hands to [CalculatorUiState.error], so it is the core's; it is a *sentence a user reads*, so it
 * is the only place in this package where prose about what a person sees is written next to the code that
 * produces it; and it names a limit of `:core:engine`, which this module does not own. **Its KDoc carries
 * the whole argument for why the message is a `Domain` and not a `Syntax`, and it is unchanged.**
 *//**
 * What `=` reports for an expression nested deeper than the parser can follow: `this expression is
 * undefined for nested too deeply to evaluate`.
 *
 * **A real [ExpressionError] and not a bare string, for the same reason [RESULT_TOO_WIDE] is one and
 * with the same consequence**: `Task 10` renders `ExpressionError.message` on the result line, so an
 * error invented here as text would be a second error channel that nothing downstream has to handle —
 * a screen switching on the type, a test matching on it, a message existing only where it was
 * written. `core/` is not this module's to change, so the kind had to be chosen from the six the
 * engine publishes.
 *
 * **[ExpressionError.Domain], and it is the one kind that is true here.** This is the same shape the
 * engine uses for a value that is computable and representable but outside what the operation will do
 * — `Domain("gcd", "an argument too large to reduce")`, `Domain("mod", …)` — and a bracketed `1`
 * nested two thousand deep is precisely that: perfectly well-formed, and outside what this parser will
 * follow. `function` is `this expression` because that is the thing being refused; the value has no
 * outcome *as a number*.
 *
 * **Not [ExpressionError.Syntax], which would be a lie.** There is no position to point at and nothing
 * about the nesting is malformed — the brackets all match, and the engine says so right up until it
 * runs out of stack. "Expected a value at position 1" would blame the user's first character for a
 * limit they cannot see.
 *
 * **The reason string is the message, so it is pinned by a test.** `Domain`'s own contract is
 * `"$function is undefined for $reason"`, so this sentence is what a user reads on screen.
 */
internal val EXPRESSION_TOO_DEEP =
    ExpressionError.Domain("this expression", "nested too deeply to evaluate")

/**
 * The caret, clamped, and the one derived-field clear a text change implies.
 *
 * **[error] is cleared and [result] is not.** An error is a response to a `=`, and the user has just
 * typed something else, so it no longer describes anything on screen. **The committed result is not a
 * response to the text** — it is the answer to the last `=`, and it stays until another `=`.
 */
internal fun CalculatorUiState.withExpression(text: String, cursor: Int): CalculatorUiState = copy(
    expression = text,
    cursor = clampCursor(text, cursor),
    error = null,
)

/**
 * The string the engine is given, which is not the string on screen: the derived brackets from design
 * §5.1 are inserted **where each opener's own scope ends**, which is not always the caret.
 *
 * **A bracket the user opened themselves still closes at the caret**, over every term typed inside
 * it: `(2+3*4` is `(2+3*4)`. **An unclosed function call closes after its argument's first value**
 * — after the last argument's, for a two-argument call — and an unclosed `|` after its first value
 * with a pipe of its own: `1+√(5)/2`, `sin(30)+15`, `|5|/2`. The caret used to be the one place
 * every ghost landed, and since the caret sits past everything typed, `1+√5/2` ghosted to
 * `1+√(5/2)` — the ÷2 captured inside the radical. The first-value rule is what a person means when
 * they press `√`, type `5`, then press `÷`: the root is finished, the division is of the root.
 *
 * **An explicit `)` still reclaims the whole argument.** `sin(30+15` previews as `sin(30)+15`, and
 * the same typing followed by `)` is `sin(30+15)` again, because a *closed* call is not in the
 * stack below at all — the derived bracket only ever closes what the user has not closed, and how
 * far it reaches is the ghost's business alone. That is the seam the scope test holds: ghosted and
 * bracket-closed readings must agree, and neither may equal the captured one.
 *
 * **Scoped to the caret**, exactly as the count in `ParenBalance.kt` was: only `expression[0, at)`
 * is scanned, the tail after the caret is carried through untouched, and the same string at cursor
 * 0 evaluates as itself and fails — which is the half-open scan doing its job rather than a bug at
 * the boundary. A half-typed `sin(4` still evaluates through its ghost, because its first value
 * *is* `4` and its ghost lands where the caret already is.
 */
internal fun CalculatorUiState.displayExpression(): String {
    val at = clampCursor(expression, cursor)
    val head = expression.substring(0, at)
    val ghosts = ghostClosers(head)
    if (ghosts.isEmpty()) return expression
    val byPosition = ghosts.groupBy({ it.first }, { it }).mapValues { (_, group) ->
        group.sortedByDescending { it.second }
    }
    val out = StringBuilder(expression.length + ghosts.size)
    for (position in 0..head.length) {
        byPosition[position]?.forEach { out.append(it.third) }
        if (position < head.length) out.append(head[position])
    }
    out.append(expression.substring(at))
    return out.toString()
}

/** One derived closer: where it lands in the head, how deep its opener sits, and its glyph. */
private typealias GhostCloser = Triple<Int, Int, Char>

/** The three shapes of opener a ghost can close. A matrix `[` is none of them: it never ghosts. */
private enum class GhostOpenerKind { CALL, GROUP, PIPE }

/** An opener still unclosed at the caret: its kind and the index of its opening character. */
private data class GhostOpener(val kind: GhostOpenerKind, val index: Int)

/**
 * Every derived closer for [head] — the text before the caret — as `(position, depth, glyph)`.
 *
 * **The stack pass pairs what the user already closed and keeps what they did not.** A `)` pops a
 * call or a group, a `|` pops a pipe only when a pipe is on top — pipes nest, so `||5` has two
 * openers and not none — and everything left on the stack at the caret is unclosed and owed a
 * ghost. **Depth is the stack index**, and it exists for one reason: two ghosts landing at the
 * same position must be emitted innermost first, which is the order the engine's parser meets
 * them. `sin(cos(30+15` owes both its brackets after the `30`, and only their order says which
 * text that is.
 */
private fun ghostClosers(head: String): List<GhostCloser> {
    val stack = mutableListOf<GhostOpener>()
    for (index in head.indices) {
        when (head[index]) {
            '|' -> if (stack.lastOrNull()?.kind == GhostOpenerKind.PIPE) {
                stack.removeAt(stack.lastIndex)
            } else {
                stack += GhostOpener(GhostOpenerKind.PIPE, index)
            }

            '(' -> stack += GhostOpener(
                if (isCallOpen(head, index)) GhostOpenerKind.CALL else GhostOpenerKind.GROUP,
                index,
            )

            ')' -> if (stack.lastOrNull()?.kind != GhostOpenerKind.PIPE &&
                stack.lastOrNull() != null
            ) {
                stack.removeAt(stack.lastIndex)
            }
        }
    }
    return stack.mapIndexed { depth, opener ->
        when (opener.kind) {
            GhostOpenerKind.CALL -> GhostCloser(
                firstValueEnd(head, lastArgStart(head, opener.index)),
                depth,
                ')',
            )

            GhostOpenerKind.GROUP -> GhostCloser(head.length, depth, ')')
            GhostOpenerKind.PIPE -> GhostCloser(
                firstValueEnd(head, opener.index + 1),
                depth,
                '|',
            )
        }
    }
}

/**
 * Whether the `(` at [parenIndex] opens a call rather than a group: an identifier run ends right
 * before it, and the run's first character can start an identifier.
 *
 * **The run is read backwards over letters, digits and `_`, with `√` allowed to start it** — `√` is
 * the one function name that is not a letter, and the tokenizer reads the glyph as `sqrt`. A run
 * that starts with a digit (`2(`) is a group the engine will refuse either way, and an empty run
 * (a bracket after an operator or another bracket) is the user's own `(`.
 */
private fun isCallOpen(head: String, parenIndex: Int): Boolean {
    var start = parenIndex
    while (start > 0) {
        val c = head[start - 1]
        if (c.isLetter() || c == '_' || c in '0'..'9' || c == '√') start-- else break
    }
    if (start == parenIndex) return false
    val first = head[start]
    return first.isLetter() || first == '_' || first == '√'
}

/**
 * Where the argument that begins at [openParen] + 1 *currently* begins: after its last top-level
 * comma, or right after the `(` when there is none.
 *
 * **The last argument is the one a ghost closes a two-argument call after** — `logb(1024,2/2` owes
 * its bracket after the base `2`, the second argument, and the `/2` after it is outside. Commas
 * inside a nested bracket or a matrix literal do not count, which is the whole of the depth scan.
 */
private fun lastArgStart(head: String, openParen: Int): Int {
    var depthParen = 0
    var depthBracket = 0
    var lastComma = -1
    for (index in openParen + 1 until head.length) {
        when (head[index]) {
            '(' -> depthParen++
            ')' -> if (depthParen > 0) depthParen--
            '[' -> depthBracket++
            ']' -> if (depthBracket > 0) depthBracket--
            ',' -> if (depthParen == 0 && depthBracket == 0) lastComma = index
        }
    }
    return if (lastComma >= 0) lastComma + 1 else openParen + 1
}

/**
 * The index just past the first value at [start]: a unary sign's operand, a primary with its
 * postfixes, and its power if it has one — the span `Parser.parseUnary` would consume, and nothing
 * past it.
 *
 * **This is the span a ghost closes after.** The binary operators are what stop it, so `5/2` ends
 * the root's value at the `5` and `30+15` ends the sine's at the `30`, while `2^3` is one value
 * and `5!` is one value. An unclosed nested opener inside the value extends the span to wherever
 * *its* ghost lands — `sin(cos(30+15` ends the sine's first value where the cosine's ghost sits —
 * and an unclosed group extends it to the caret, because everything typed is inside the group the
 * user opened: `√((5+3/2` ghosts both brackets at the end.
 */
private fun firstValueEnd(head: String, start: Int): Int {
    var index = start
    while (index < head.length && (head[index] == '+' || head[index] == '-' || head[index] == '−')) {
        index++
    }
    index = primaryEnd(head, index)
    while (index < head.length && head[index] in "!%²³") index++
    if (index < head.length && head[index] == '^') {
        index = firstValueEnd(head, index + 1)
    }
    return index
}

/** The span of the primary at [start] — a number, a name or call, a group, a pipe, a matrix. */
private fun primaryEnd(head: String, start: Int): Int {
    if (start >= head.length) return head.length
    return when (val c = head[start]) {
        in '0'..'9', '.' -> numberEnd(head, start)
        else -> when {
            c.isLetter() || c == '_' || c == '√' -> {
                var index = start + 1
                while (index < head.length &&
                    (head[index].isLetter() || head[index] == '_' || head[index] in '0'..'9')
                ) {
                    index++
                }
                if (index < head.length && head[index] == '(') {
                    val match = matchingClose(head, index)
                    if (match >= 0) {
                        match + 1
                    } else {
                        firstValueEnd(head, lastArgStart(head, index))
                    }
                } else {
                    index
                }
            }

            c == '(' -> {
                val match = matchingClose(head, start)
                if (match >= 0) match + 1 else head.length
            }

            c == '|' -> {
                val match = matchingClose(head, start)
                if (match >= 0) match + 1 else firstValueEnd(head, start + 1)
            }

            c == '[' -> {
                val match = matchingClose(head, start)
                if (match >= 0) match + 1 else head.length
            }

            else -> start
        }
    }
}

/** The number literal at [start], exponent included only when the tokenizer would take it. */
private fun numberEnd(head: String, start: Int): Int {
    var index = start
    while (index < head.length &&
        (head[index] in '0'..'9' || head[index] == '.' || head[index] == '_')
    ) {
        index++
    }
    if (index < head.length && (head[index] == 'e' || head[index] == 'E')) {
        var probe = index + 1
        if (probe < head.length && (head[probe] == '+' || head[probe] == '-')) probe++
        if (probe < head.length && head[probe] in '0'..'9') {
            while (probe < head.length && (head[probe] in '0'..'9' || head[probe] == '_')) probe++
            index = probe
        }
    }
    return index
}

/**
 * The index of the closer matching the opener at [openIndex], or -1 when [head] holds none.
 *
 * **One generic nesting scan for all three opener shapes**, pipes included: a `|` pops a pipe on
 * top of the stack and pushes otherwise, which is what makes the pipes nest. A mismatched closer
 * (`(5]`) is skipped rather than matched — the line is malformed either way, and the ghost's only
 * job is to not make a line the engine would refuse into a different wrong line.
 */
private fun matchingClose(head: String, openIndex: Int): Int {
    val stack = mutableListOf(head[openIndex])
    var index = openIndex + 1
    while (index < head.length) {
        when (head[index]) {
            '(', '[' -> stack += head[index]
            '|' -> if (stack.last() == '|') stack.removeAt(stack.lastIndex) else stack += '|'
            ')' -> if (stack.last() == '(') stack.removeAt(stack.lastIndex)
            ']' -> if (stack.last() == '[') stack.removeAt(stack.lastIndex)
        }
        if (stack.isEmpty()) return index
        index++
    }
    return -1
}
