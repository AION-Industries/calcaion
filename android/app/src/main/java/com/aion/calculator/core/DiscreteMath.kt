package com.aion.calculator.core

import java.math.BigDecimal
import java.math.BigInteger
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** One propositional formula over single-letter variables (Phase 7, spec §4). */
internal sealed interface LogicExpr {
    data class Var(val name: Char) : LogicExpr
    data class Not(val expr: LogicExpr) : LogicExpr
    data class And(val left: LogicExpr, val right: LogicExpr) : LogicExpr
    data class Or(val left: LogicExpr, val right: LogicExpr) : LogicExpr
    data class Implies(val left: LogicExpr, val right: LogicExpr) : LogicExpr
    data class Iff(val left: LogicExpr, val right: LogicExpr) : LogicExpr
}

/** The parse of a typed logic expression, judged whole: a bad symbol refuses everything. */
internal sealed interface LogicParse {
    /** Blank input is silence, not an error — the Graphing blank rule. */
    data object Blank : LogicParse

    /** The parsed expression and its variables in first-appearance order. */
    data class Ok(val expr: LogicExpr, val variables: List<Char>) : LogicParse

    /** One sentence naming what went wrong; nothing is evaluated. */
    data class Refused(val message: String) : LogicParse
}

/** The parse of a typed comma token list (sets here; graph vertices in Task 2). */
internal sealed interface TokenListParse {
    /** Blank input is silence, not an error — distinct from the entered-empty `{}`. */
    data object Blank : TokenListParse

    /** Every token, trimmed and deduplicated at first occurrence. */
    data class Ok(val values: List<String>) : TokenListParse

    /** One sentence naming what went wrong; nothing is silently skipped. */
    data class Refused(val message: String) : TokenListParse
}

/** One undirected graph edge, endpoints in entered orientation, weight exact. */
internal data class GraphEdge(val from: String, val to: String, val weight: BigDecimal)

/** A parsed undirected graph: vertices and deduplicated edges in entered order. */
internal data class ParsedGraph(val vertices: List<String>, val edges: List<GraphEdge>)

/** The parse of the typed graph fields, judged whole: a bad edge refuses everything. */
internal sealed interface GraphParse {
    /** Blank vertices input is silence, not an error — distinct from a vertices-only graph. */
    data object Blank : GraphParse

    /** The parsed graph, ready for the drawing and the algorithms. */
    data class Ok(val graph: ParsedGraph) : GraphParse

    /** One sentence naming what went wrong; nothing is computed. */
    data class Refused(val message: String) : GraphParse
}

/** A shortest path: the vertex chain from source to destination and its exact total. */
internal data class ShortestPath(val vertices: List<String>, val distance: BigDecimal)

/** A minimum spanning tree: its edges in Kruskal pick order and their exact total. */
internal data class SpanningTree(val edges: List<GraphEdge>, val totalWeight: BigDecimal)

/** The parse of a typed whole-number pair list (the CRT field), judged whole. */
internal sealed interface IntegerPairParse {
    /** Blank input is silence, not an error. */
    data object Blank : IntegerPairParse

    /** Every `(r, m)` pair parsed, in entry order. */
    data class Ok(val pairs: List<Pair<BigInteger, BigInteger>>) : IntegerPairParse

    /** One sentence naming the malformed segment as typed. */
    data class Refused(val message: String) : IntegerPairParse
}

/** The parse of a typed infix notation expression, converted both ways. */
internal sealed interface NotationParse {
    /** Blank input is silence, not an error. */
    data object Blank : NotationParse

    /** The postfix and prefix token lists of the same expression tree. */
    data class Ok(val postfix: List<String>, val prefix: List<String>) : NotationParse

    /** One sentence naming what went wrong; nothing is converted. */
    data class Refused(val message: String) : NotationParse
}

/**
 * Propositional logic and set algebra in exact, bounded form (Phase 7, spec §4–§5).
 *
 * **Two parsers' worth of care in one small core.** The logic tokenizer honours both
 * spellings (`~`/`¬`, `&`/`∧`, `|`/`∨`, `->`/`→`, `<->`/`↔`), reading the two-character
 * ASCII operators before single characters; variables are single letters A–Z/a–z normalised
 * to uppercase, and anything attached to a letter (`Px`, `P1`) refuses naming the token.
 * The recursive-descent parser implements the precedence `¬ > ∧ > ∨ > → (right-associative)
 * > ↔`, with the depth guard threaded through every level that recurses — a `¬` operand or
 * a parenthesised group nests one level deeper — so a pasted `¬¬¬…P` refuses at the cap
 * instead of overflowing the stack. Parsing runs before the token cap is judged, which is
 * what lets the depth refusal (not the token count) answer a deeply nested short-input
 * pasting; a shallow 101-symbol expression still refuses at the token cap.
 *
 * **Caps are the parse's business** (D-P7-8): at most [MAX_LOGIC_TOKENS] symbols, nesting
 * at most [MAX_EXPRESSION_DEPTH] levels, at most [MAX_LOGIC_VARIABLES] different letters
 * in one expression, and at most [MAX_SET_ELEMENTS] elements in a set *after*
 * deduplication — each past-cap value refuses in one sentence before anything computes.
 * The shared [MAX_EXPRESSION_DEPTH] also guards Task 2's notation parser.
 *
 * **Sets are plain deduplicated token lists** in first-occurrence order; every operation
 * here preserves that order, and [powerSet] enumerates in bitmask order `0..2ⁿ−1` with
 * elements in set order.
 */
internal object DiscreteMath {

    /** The logic-token cap (D-P7-8): past 100 symbols the parse refuses rather than evaluates. */
    const val MAX_LOGIC_TOKENS = 100

    /** The notation-parser token cap (D-P7-8, Task 2), named per parser at the same bound. */
    const val MAX_EXPRESSION_TOKENS = 100

    /** The shared nesting cap (D-P7-8): both parsers refuse past 50 levels deep. */
    const val MAX_EXPRESSION_DEPTH = 50

    /** The distinct-variable cap (D-P7-8), applied per expression here and to the union in the core. */
    const val MAX_LOGIC_VARIABLES = 6

    /** The set-element cap (D-P7-8), counted after deduplication. */
    const val MAX_SET_ELEMENTS = 16

    /** The sentence a past-cap logic expression is refused with, naming the cap. */
    const val LOGIC_TOKEN_CAP_REFUSAL = "At most 100 symbols are allowed in an expression"

    /** The sentence a past-depth logic (or notation) expression is refused with. */
    const val EXPRESSION_DEPTH_REFUSAL = "Expressions nest at most 50 levels deep"

    /** The sentence a past-cap variable count (or union) is refused with. */
    const val LOGIC_VARIABLES_CAP_REFUSAL = "At most 6 different letters are allowed"

    /** The sentence a past-cap set is refused with, naming the cap. */
    const val SET_CAP_REFUSAL = "At most 16 elements are allowed in a set"

    /** The sentence parentheses that do not balance are refused with. */
    const val UNBALANCED_REFUSAL = "Parentheses are unbalanced"

    /** The sentence an operator without an operand is refused with. */
    const val MISSING_OPERAND_REFUSAL = "An operator is missing its operand"

    /** The graph vertex cap (D-P7-8), counted after deduplication. */
    const val MAX_VERTICES = 24

    /** The graph edge cap (D-P7-8), counted after deduplication. */
    const val MAX_EDGES = 100

    /** The modular scalar magnitude cap (D-P7-8): inputs sit within ±10^18. */
    val MAX_MODULAR_MAGNITUDE: BigInteger = BigInteger("1000000000000000000")

    /** The discrete-log modulus cap (D-P7-8): baby-step/giant-step then loops at most 10^6 steps. */
    val MAX_DISCRETE_LOG_MODULUS: BigInteger = BigInteger("1000000000000")

    /** The CRT pair cap (D-P7-8). */
    const val MAX_CRT_PAIRS = 10

    /** The sentence a past-cap vertex count is refused with, naming the cap. */
    const val VERTICES_CAP_REFUSAL = "At most 24 vertices are allowed"

    /** The sentence a past-cap edge count is refused with, naming the cap. */
    const val EDGES_CAP_REFUSAL = "At most 100 edges are allowed"

    /** The sentence a past-cap CRT pair count is refused with, naming the cap. */
    const val CRT_PAIRS_CAP_REFUSAL = "At most 10 pairs are allowed"

    /** The sentence a past-cap notation expression is refused with, naming the cap. */
    const val NOTATION_TOKEN_CAP_REFUSAL = "At most 100 tokens are allowed in an expression"

    /** The spring layout's fixed iteration count (spec §6): settled, never random. */
    const val LAYOUT_ITERATIONS = 300

    // -- Logic parsing -------------------------------------------------------------

    private enum class LogicTokenKind { VAR, NOT, AND, OR, IMPLIES, IFF, LEFT_PAREN, RIGHT_PAREN }

    private data class LogicToken(val kind: LogicTokenKind, val variable: Char = ' ')

    private class Refusal(val refusalMessage: String) : Exception(refusalMessage)

    /**
     * Parses [text] as a propositional formula. Blank input is [LogicParse.Blank]; an
     * unknown symbol, a multi-letter token, unbalanced parentheses, a missing operand, or
     * a past-cap input refuses in one sentence naming the offending token or bound.
     */
    fun parseLogic(text: String): LogicParse {
        if (text.isBlank()) return LogicParse.Blank

        val tokens = ArrayList<LogicToken>()
        // LinkedHashSet: variables in first-appearance order, each exactly once.
        val variables = linkedSetOf<Char>()
        var index = 0
        while (index < text.length) {
            val c = text[index]
            when {
                c.isWhitespace() -> index++
                // The two-character ASCII operators are read before single characters.
                text.startsWith("<->", index) -> {
                    tokens.add(LogicToken(LogicTokenKind.IFF))
                    index += 3
                }
                text.startsWith("->", index) -> {
                    tokens.add(LogicToken(LogicTokenKind.IMPLIES))
                    index += 2
                }
                c == '(' -> {
                    tokens.add(LogicToken(LogicTokenKind.LEFT_PAREN))
                    index++
                }
                c == ')' -> {
                    tokens.add(LogicToken(LogicTokenKind.RIGHT_PAREN))
                    index++
                }
                c == '~' || c == '¬' -> {
                    tokens.add(LogicToken(LogicTokenKind.NOT))
                    index++
                }
                c == '&' || c == '∧' -> {
                    tokens.add(LogicToken(LogicTokenKind.AND))
                    index++
                }
                c == '|' || c == '∨' -> {
                    tokens.add(LogicToken(LogicTokenKind.OR))
                    index++
                }
                c == '→' -> {
                    tokens.add(LogicToken(LogicTokenKind.IMPLIES))
                    index++
                }
                c == '↔' -> {
                    tokens.add(LogicToken(LogicTokenKind.IFF))
                    index++
                }
                c in 'A'..'Z' || c in 'a'..'z' -> {
                    var end = index + 1
                    while (end < text.length && isAttachedToVariable(text[end])) end++
                    if (end > index + 1) {
                        val token = text.substring(index, end)
                        return LogicParse.Refused(
                            "\"$token\" is not a proposition — use single letters",
                        )
                    }
                    val variable = c.uppercaseChar()
                    tokens.add(LogicToken(LogicTokenKind.VAR, variable))
                    variables.add(variable)
                    index++
                }
                else -> return LogicParse.Refused("\"$c\" is not a logic symbol")
            }
        }

        val expr = try {
            LogicParser(tokens).parseTop()
        } catch (refusal: Refusal) {
            return LogicParse.Refused(refusal.refusalMessage)
        }
        // Caps after the shape is judged: a deeply nested pasting answers the depth
        // refusal above, while a shallow over-long expression answers the token cap here.
        if (tokens.size > MAX_LOGIC_TOKENS) return LogicParse.Refused(LOGIC_TOKEN_CAP_REFUSAL)
        if (variables.size > MAX_LOGIC_VARIABLES) {
            return LogicParse.Refused(LOGIC_VARIABLES_CAP_REFUSAL)
        }
        return LogicParse.Ok(expr, variables.toList())
    }

    /** Everything that may ride attached to a letter, making it one (refused) token. */
    private fun isAttachedToVariable(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '_'

    /**
     * Recursive descent over the precedence ladder `¬ > ∧ > ∨ > → > ↔`. `→` is
     * right-associative (collected iteratively, then folded from the right so a long
     * implication chain cannot deepen the call stack); the other binary operators are
     * left-associative loops. [depth] is the nesting level of the subexpression being
     * parsed: a `¬` operand or a parenthesised group recurses one level deeper, and
     * past [MAX_EXPRESSION_DEPTH] the parse refuses before the stack can overflow.
     */
    private class LogicParser(private val tokens: List<LogicToken>) {

        private var position = 0

        fun parseTop(): LogicExpr {
            val expr = parseIff(0)
            if (position < tokens.size) {
                if (tokens[position].kind == LogicTokenKind.RIGHT_PAREN) {
                    throw Refusal(UNBALANCED_REFUSAL)
                }
                // A second operand with no operator between the two expressions.
                throw Refusal(MISSING_OPERAND_REFUSAL)
            }
            return expr
        }

        private fun peek(): LogicToken? = tokens.getOrNull(position)

        private fun parseIff(depth: Int): LogicExpr {
            var left = parseImplies(depth)
            while (peek()?.kind == LogicTokenKind.IFF) {
                position++
                left = LogicExpr.Iff(left, parseImplies(depth))
            }
            return left
        }

        private fun parseImplies(depth: Int): LogicExpr {
            val operands = mutableListOf(parseOr(depth))
            while (peek()?.kind == LogicTokenKind.IMPLIES) {
                position++
                operands.add(parseOr(depth))
            }
            // Fold from the right: P → Q → R is P → (Q → R).
            var result = operands.last()
            for (i in operands.size - 2 downTo 0) {
                result = LogicExpr.Implies(operands[i], result)
            }
            return result
        }

        private fun parseOr(depth: Int): LogicExpr {
            var left = parseAnd(depth)
            while (peek()?.kind == LogicTokenKind.OR) {
                position++
                left = LogicExpr.Or(left, parseAnd(depth))
            }
            return left
        }

        private fun parseAnd(depth: Int): LogicExpr {
            var left = parseUnary(depth)
            while (peek()?.kind == LogicTokenKind.AND) {
                position++
                left = LogicExpr.And(left, parseUnary(depth))
            }
            return left
        }

        private fun parseUnary(depth: Int): LogicExpr {
            if (peek()?.kind == LogicTokenKind.NOT) {
                position++
                val operandDepth = depth + 1
                if (operandDepth > MAX_EXPRESSION_DEPTH) throw Refusal(EXPRESSION_DEPTH_REFUSAL)
                return LogicExpr.Not(parseUnary(operandDepth))
            }
            return parsePrimary(depth)
        }

        private fun parsePrimary(depth: Int): LogicExpr {
            val token = peek() ?: throw Refusal(MISSING_OPERAND_REFUSAL)
            return when (token.kind) {
                LogicTokenKind.VAR -> {
                    position++
                    LogicExpr.Var(token.variable)
                }
                LogicTokenKind.LEFT_PAREN -> {
                    position++
                    val innerDepth = depth + 1
                    if (innerDepth > MAX_EXPRESSION_DEPTH) {
                        throw Refusal(EXPRESSION_DEPTH_REFUSAL)
                    }
                    val expr = parseIff(innerDepth)
                    if (peek()?.kind != LogicTokenKind.RIGHT_PAREN) {
                        throw Refusal(UNBALANCED_REFUSAL)
                    }
                    position++
                    expr
                }
                else -> throw Refusal(MISSING_OPERAND_REFUSAL)
            }
        }
    }

    // -- Logic evaluation ------------------------------------------------------------

    /**
     * Evaluates [expr] under [assignment]; a variable absent from the map reads as false
     * (the truth table always supplies every variable, so this only guards direct calls).
     * Implication is `¬left ∨ right`; biconditional is equality of the two sides.
     */
    fun evaluateLogic(expr: LogicExpr, assignment: Map<Char, Boolean>): Boolean = when (expr) {
        is LogicExpr.Var -> assignment[expr.name] ?: false
        is LogicExpr.Not -> !evaluateLogic(expr.expr, assignment)
        is LogicExpr.And -> evaluateLogic(expr.left, assignment) && evaluateLogic(expr.right, assignment)
        is LogicExpr.Or -> evaluateLogic(expr.left, assignment) || evaluateLogic(expr.right, assignment)
        is LogicExpr.Implies -> !evaluateLogic(expr.left, assignment) || evaluateLogic(expr.right, assignment)
        is LogicExpr.Iff -> evaluateLogic(expr.left, assignment) == evaluateLogic(expr.right, assignment)
    }

    /**
     * The full truth table over [variables] in binary order — row 0 all false, the last
     * variable flipping every row, the first variable varying slowest. Each row pairs the
     * assignment (in [variables] order) with [expr]'s value under it.
     */
    fun truthTable(
        expr: LogicExpr,
        variables: List<Char>,
    ): List<Pair<Map<Char, Boolean>, Boolean>> {
        val rowCount = 1 shl variables.size
        return (0 until rowCount).map { row ->
            val assignment = LinkedHashMap<Char, Boolean>(variables.size)
            variables.forEachIndexed { index, variable ->
                val shift = variables.size - 1 - index
                assignment[variable] = ((row shr shift) and 1) == 1
            }
            assignment.toMap() to evaluateLogic(expr, assignment)
        }
    }

    // -- Token lists and set algebra ---------------------------------------------------

    /**
     * Parses a typed set field: comma-separated element tokens, optional surrounding
     * `{ }` on the whole field stripped, tokens trimmed and deduplicated at first
     * occurrence. `"{}"` is the entered-empty set — [TokenListParse.Ok] of no values,
     * distinct from blank silence. An empty token (`1,,2`, a trailing comma) refuses
     * naming [fieldName]; more than [maxElements] distinct elements refuse with
     * [capRefusal] (the set cap by default; the graph vertex cap passes its own).
     */
    fun parseTokenList(
        text: String,
        fieldName: String,
        maxElements: Int = MAX_SET_ELEMENTS,
        capRefusal: String = SET_CAP_REFUSAL,
    ): TokenListParse {
        if (text.isBlank()) return TokenListParse.Blank
        var body = text.trim()
        if (body.length >= 2 && body.first() == '{' && body.last() == '}') {
            body = body.substring(1, body.length - 1)
        }
        if (body.isBlank()) return TokenListParse.Ok(emptyList())
        val values = ArrayList<String>()
        val seen = LinkedHashSet<String>()
        for (raw in body.split(',')) {
            val token = raw.trim()
            if (token.isEmpty()) {
                return TokenListParse.Refused("\"$fieldName\" has an empty element")
            }
            if (seen.add(token)) values.add(token)
        }
        if (values.size > maxElements) return TokenListParse.Refused(capRefusal)
        return TokenListParse.Ok(values)
    }

    /** Every element of either set, in first-occurrence order (A first, then B's new ones). */
    fun setUnion(a: List<String>, b: List<String>): List<String> = (a + b).distinct()

    /** The elements of A that are also in B, in A's order. */
    fun setIntersect(a: List<String>, b: List<String>): List<String> {
        val inB = b.toSet()
        return a.filter { it in inB }.distinct()
    }

    /** The elements of A that are not in B, in A's order. */
    fun setDifference(a: List<String>, b: List<String>): List<String> {
        val inB = b.toSet()
        return a.filter { it !in inB }.distinct()
    }

    /** `(A \ B)` followed by `(B \ A)`, each in its own set's order. */
    fun setSymmetricDifference(a: List<String>, b: List<String>): List<String> =
        setDifference(a, b) + setDifference(b, a)

    /**
     * The complement of [a] in [universe] — the universe's elements outside A, in the
     * universe's order — or `null` iff A is not a subset of the universe, which the core
     * states as the complement row's refusal rather than guessing an answer.
     */
    fun setComplement(universe: List<String>, a: List<String>): List<String>? {
        val inUniverse = universe.toSet()
        if (a.any { it !in inUniverse }) return null
        return setDifference(universe, a)
    }

    /** Every `(x, y)` pair, A's elements outer, B's inner, each in entry order. */
    fun cartesianProduct(a: List<String>, b: List<String>): List<Pair<String, String>> =
        a.flatMap { x -> b.map { y -> x to y } }

    /**
     * The power set in bitmask order `0..2ⁿ−1`: mask bit i keeps element i, so the rows
     * run `[]`, `[a₀]`, `[a₁]`, `[a₀, a₁]`, … with elements always in set order. The
     * caller refuses past 6 elements before asking (D-P7-8), so this stays small.
     */
    fun powerSet(a: List<String>): List<List<String>> =
        (0 until (1 shl a.size)).map { mask ->
            a.filterIndexed { index, _ -> ((mask shr index) and 1) == 1 }
        }

    // -- Graphs ----------------------------------------------------------------------

    /**
     * Parses the typed graph fields: vertices are a [parseTokenList] under the
     * "Vertices" caption and their own 24 cap (blank vertices are silence; a token
     * holding `-` or `:` cannot be a vertex name, since both characters are edge
     * syntax), and edges are comma tokens `A-B` or `A-B:w` with a positive decimal
     * weight. Blank edges text is the edgeless graph. Judged whole, in this order per
     * token: shape, weight, self-loop, declared endpoints; an identical duplicate
     * edge dedupes at its first entry, the same endpoints at a different weight
     * refuse naming the token as entered. Caps count what survives deduplication.
     */
    fun parseGraph(verticesText: String, edgesText: String): GraphParse {
        val verticesParse = parseTokenList(
            verticesText,
            "Vertices",
            MAX_VERTICES,
            VERTICES_CAP_REFUSAL,
        )
        val vertices = when (verticesParse) {
            TokenListParse.Blank -> return GraphParse.Blank
            is TokenListParse.Refused -> return GraphParse.Refused(verticesParse.message)
            is TokenListParse.Ok -> verticesParse.values
        }
        for (token in vertices) {
            if ('-' in token || ':' in token) {
                return GraphParse.Refused("\"$token\" cannot be a vertex name")
            }
        }
        if (edgesText.isBlank()) return GraphParse.Ok(ParsedGraph(vertices, emptyList()))

        val declared = vertices.toSet()
        val edges = ArrayList<GraphEdge>()
        val seen = HashMap<Set<String>, GraphEdge>()
        for (rawToken in edgesText.split(',')) {
            val token = rawToken.trim()
            val endpoints = token.substringBefore(':').split('-').map { it.trim() }
            if (endpoints.size != 2 || endpoints.any { it.isEmpty() }) {
                return GraphParse.Refused("\"$token\" is not an edge (use A-B or A-B:weight)")
            }
            val from = endpoints[0]
            val to = endpoints[1]
            val weight = if (':' in token) {
                val parsed = try {
                    BigDecimal(token.substringAfter(':').trim())
                } catch (_: NumberFormatException) {
                    null
                }
                if (parsed == null || parsed <= BigDecimal.ZERO) {
                    return GraphParse.Refused("\"$token\" has a weight that is not a positive number")
                }
                parsed
            } else {
                BigDecimal.ONE
            }
            if (from == to) return GraphParse.Refused("\"$from-$to\" is a self-loop")
            if (from !in declared) return GraphParse.Refused("\"$from\" is not a declared vertex")
            if (to !in declared) return GraphParse.Refused("\"$to\" is not a declared vertex")
            val key = setOf(from, to)
            val existing = seen[key]
            if (existing != null) {
                if (existing.weight.compareTo(weight) != 0) {
                    return GraphParse.Refused("\"$token\" is entered twice with different weights")
                }
                continue
            }
            val edge = GraphEdge(from, to, weight)
            seen[key] = edge
            edges.add(edge)
        }
        if (edges.size > MAX_EDGES) return GraphParse.Refused(EDGES_CAP_REFUSAL)
        return GraphParse.Ok(ParsedGraph(vertices, edges))
    }

    private fun adjacency(graph: ParsedGraph): Map<String, List<GraphEdge>> {
        val adjacency = LinkedHashMap<String, MutableList<GraphEdge>>()
        for (vertex in graph.vertices) adjacency[vertex] = mutableListOf()
        for (edge in graph.edges) {
            adjacency[edge.from]?.add(edge)
            adjacency[edge.to]?.add(edge)
        }
        return adjacency
    }

    private fun GraphEdge.otherEnd(vertex: String): String = if (from == vertex) to else from

    /** Each vertex's degree, in entered vertex order. */
    fun degrees(graph: ParsedGraph): List<Pair<String, Int>> {
        val adjacency = adjacency(graph)
        return graph.vertices.map { vertex -> vertex to adjacency[vertex].orEmpty().size }
    }

    /**
     * The connected components by breadth-first search from the earliest unvisited
     * vertex, neighbours in entered edge order: BFS collects each component, and
     * its members are then listed in entered vertex order — the grouping is the
     * search's, the display order is the entry's.
     */
    fun components(graph: ParsedGraph): List<List<String>> {
        val adjacency = adjacency(graph)
        val visited = HashSet<String>()
        val result = ArrayList<List<String>>()
        for (start in graph.vertices) {
            if (!visited.add(start)) continue
            val queue = mutableListOf(start)
            val component = HashSet<String>()
            var head = 0
            while (head < queue.size) {
                val vertex = queue[head]
                head++
                component.add(vertex)
                for (edge in adjacency[vertex].orEmpty()) {
                    val neighbour = edge.otherEnd(vertex)
                    if (visited.add(neighbour)) queue.add(neighbour)
                }
            }
            result.add(graph.vertices.filter { it in component })
        }
        return result
    }

    /** Bipartite iff BFS two-colouring never meets an edge inside one colour class. */
    fun isBipartite(graph: ParsedGraph): Boolean {
        val adjacency = adjacency(graph)
        val colour = HashMap<String, Boolean>()
        for (start in graph.vertices) {
            if (start in colour) continue
            colour[start] = false
            val queue = mutableListOf(start)
            var head = 0
            while (head < queue.size) {
                val vertex = queue[head]
                head++
                val vertexColour = colour.getValue(vertex)
                for (edge in adjacency[vertex].orEmpty()) {
                    val neighbour = edge.otherEnd(vertex)
                    val neighbourColour = colour[neighbour]
                    if (neighbourColour == null) {
                        colour[neighbour] = !vertexColour
                        queue.add(neighbour)
                    } else if (neighbourColour == vertexColour) {
                        return false
                    }
                }
            }
        }
        return true
    }

    /**
     * Dijkstra's shortest path in the textbook array form — at most 24 vertices make
     * a priority queue unnecessary. Ties settle deterministically: the entered-first
     * unvisited vertex is settled next, neighbours relax in entered edge order, and
     * only a strictly shorter candidate replaces a predecessor. `null` when an
     * endpoint is undeclared or the destination is unreachable; source == destination
     * answers the single vertex at distance 0.
     */
    fun dijkstra(graph: ParsedGraph, source: String, dest: String): ShortestPath? {
        if (source !in graph.vertices || dest !in graph.vertices) return null
        if (source == dest) return ShortestPath(listOf(source), BigDecimal.ZERO)
        val adjacency = adjacency(graph)
        val distance = LinkedHashMap<String, BigDecimal?>()
        for (vertex in graph.vertices) distance[vertex] = null
        distance[source] = BigDecimal.ZERO
        val previous = HashMap<String, String>()
        val settled = HashSet<String>()
        repeat(graph.vertices.size) {
            var selected: String? = null
            var selectedDistance: BigDecimal? = null
            for (vertex in graph.vertices) {
                if (vertex in settled) continue
                val candidate = distance[vertex] ?: continue
                if (selectedDistance == null || candidate < selectedDistance) {
                    selected = vertex
                    selectedDistance = candidate
                }
            }
            val current = selected ?: return@repeat
            settled.add(current)
            if (current == dest) return@repeat
            val currentDistance = distance.getValue(current) ?: return@repeat
            for (edge in adjacency[current].orEmpty()) {
                val neighbour = edge.otherEnd(current)
                if (neighbour in settled) continue
                val candidate = currentDistance.add(edge.weight)
                val known = distance[neighbour]
                if (known == null || candidate < known) {
                    distance[neighbour] = candidate
                    previous[neighbour] = current
                }
            }
        }
        val total = distance[dest] ?: return null
        val path = ArrayList<String>()
        var cursor = dest
        while (cursor != source) {
            path.add(cursor)
            cursor = previous[cursor] ?: return null
        }
        path.add(source)
        path.reverse()
        return ShortestPath(path, total)
    }

    /**
     * Kruskal's minimum spanning tree over the edge list sorted by weight, ties by
     * entry order, with union-find over vertex indices. `null` iff the graph has
     * more than one component; a single vertex (or none) answers the empty tree at
     * total weight 0. The picked edges keep Kruskal's order.
     */
    fun minimumSpanningTree(graph: ParsedGraph): SpanningTree? {
        if (graph.vertices.isEmpty()) return SpanningTree(emptyList(), BigDecimal.ZERO)
        if (components(graph).size != 1) return null
        val indexOf = graph.vertices.withIndex().associate { it.value to it.index }
        val parent = IntArray(graph.vertices.size) { it }
        fun find(start: Int): Int {
            var root = start
            while (parent[root] != root) root = parent[root]
            var node = start
            while (parent[node] != node) {
                val next = parent[node]
                parent[node] = root
                node = next
            }
            return root
        }
        val ordered = graph.edges.withIndex()
            .sortedWith(compareBy<IndexedValue<GraphEdge>> { it.value.weight }.thenBy { it.index })
        val picked = ArrayList<GraphEdge>()
        var total = BigDecimal.ZERO
        for (indexed in ordered) {
            val edge = indexed.value
            val fromRoot = find(indexOf.getValue(edge.from))
            val toRoot = find(indexOf.getValue(edge.to))
            if (fromRoot != toRoot) {
                parent[toRoot] = fromRoot
                picked.add(edge)
                total = total.add(edge.weight)
            }
        }
        if (picked.size != graph.vertices.size - 1) return null
        return SpanningTree(picked, total)
    }

    /**
     * The degenerate layout and the spring layout's fixed start: vertices evenly on
     * the unit circle in entered order starting at −90°. Zero vertices is empty and
     * one vertex sits at the centre.
     */
    fun circlePositions(count: Int): List<Pair<Double, Double>> {
        if (count <= 0) return emptyList()
        if (count == 1) return listOf(0.0 to 0.0)
        return (0 until count).map { index ->
            val angle = Math.toRadians(-90.0 + 360.0 * index / count)
            cos(angle) to sin(angle)
        }
    }

    /**
     * Our own deterministic Fruchterman–Reingold spring layout (spec §6): seeded
     * from [circlePositions], a fixed [LAYOUT_ITERATIONS] iterations move every
     * vertex by edge attraction plus all-pairs repulsion, capped by a linearly
     * cooling step, then the result is centred on its centroid and scaled so the
     * farthest vertex sits at radius 1. No randomness anywhere — the same entered
     * graph settles to the same picture on every call. Vertex count ≤ 2 or an
     * edgeless graph returns the circle unchanged; edge weights never influence it.
     */
    fun layoutPositions(graph: ParsedGraph): List<Pair<Double, Double>> {
        val count = graph.vertices.size
        if (count <= 2 || graph.edges.isEmpty()) return circlePositions(count)
        val indexOf = graph.vertices.withIndex().associate { it.value to it.index }
        val edges = graph.edges.mapNotNull { edge ->
            val from = indexOf[edge.from]
            val to = indexOf[edge.to]
            if (from != null && to != null) from to to else null
        }
        val start = circlePositions(count)
        val xs = DoubleArray(count) { start[it].first }
        val ys = DoubleArray(count) { start[it].second }
        val k = sqrt(1.0 / count)
        for (iteration in 0 until LAYOUT_ITERATIONS) {
            val temperature = 0.1 * (1.0 - iteration.toDouble() / LAYOUT_ITERATIONS)
            val dispX = DoubleArray(count)
            val dispY = DoubleArray(count)
            // All-pairs repulsion: k²/d along the joining line.
            for (i in 0 until count) {
                for (j in i + 1 until count) {
                    val dx = xs[i] - xs[j]
                    val dy = ys[i] - ys[j]
                    val distance = sqrt(max(dx * dx + dy * dy, 1e-12))
                    val force = k * k / distance
                    val fx = dx / distance * force
                    val fy = dy / distance * force
                    dispX[i] += fx
                    dispY[i] += fy
                    dispX[j] -= fx
                    dispY[j] -= fy
                }
            }
            // Edge attraction: d²/k pulling the endpoints together.
            for ((from, to) in edges) {
                val dx = xs[to] - xs[from]
                val dy = ys[to] - ys[from]
                val distance = sqrt(max(dx * dx + dy * dy, 1e-12))
                val force = distance * distance / k
                val fx = dx / distance * force
                val fy = dy / distance * force
                dispX[from] += fx
                dispY[from] += fy
                dispX[to] -= fx
                dispY[to] -= fy
            }
            // Apply, capped by the cooling temperature so late steps settle.
            for (i in 0 until count) {
                val length = hypot(dispX[i], dispY[i])
                val scale = if (length > temperature && length > 0.0) temperature / length else 1.0
                xs[i] += dispX[i] * scale
                ys[i] += dispY[i] * scale
            }
        }
        // Centre on the centroid, then scale the farthest vertex to radius 1.
        val centroidX = xs.average()
        val centroidY = ys.average()
        val centredX = DoubleArray(count) { xs[it] - centroidX }
        val centredY = DoubleArray(count) { ys[it] - centroidY }
        var maxRadius = 0.0
        for (i in 0 until count) {
            val radius = hypot(centredX[i], centredY[i])
            if (radius > maxRadius) maxRadius = radius
        }
        val scale = if (maxRadius > 0.0) 1.0 / maxRadius else 1.0
        return (0 until count).map { centredX[it] * scale to centredY[it] * scale }
    }

    // -- Modular arithmetic --------------------------------------------------------

    private val INTEGER_PAIR = Regex("""\(([^()]*)\)""")

    /**
     * Parses a typed `(r, m)` pair list in the Statistics pair-list arrangement:
     * each parenthesised segment must hold exactly two whole numbers, and text
     * outside the parentheses may only be commas and whitespace. A malformed segment
     * refuses naming that segment as typed; more than [MAX_CRT_PAIRS] pairs refuse at
     * the cap. Domain checks on the moduli are the caller's (the core refuses m < 2).
     */
    fun parseIntegerPairs(text: String): IntegerPairParse {
        if (text.isBlank()) return IntegerPairParse.Blank
        val matches = INTEGER_PAIR.findAll(text).toList()
        if (matches.isEmpty()) {
            return IntegerPairParse.Refused("\"${text.trim()}\" is not a pair of whole numbers")
        }
        val leftover = INTEGER_PAIR.replace(text, " ").trim(',', ' ')
        if (leftover.isNotEmpty()) {
            return IntegerPairParse.Refused("\"${leftover.trim()}\" is not a pair of whole numbers")
        }
        if (matches.size > MAX_CRT_PAIRS) return IntegerPairParse.Refused(CRT_PAIRS_CAP_REFUSAL)
        val pairs = ArrayList<Pair<BigInteger, BigInteger>>(matches.size)
        for (match in matches) {
            val raw = match.value
            val parts = match.groupValues[1].split(',').map { it.trim() }
            val first = parts.getOrNull(0)?.wholeOrNull()
            val second = parts.getOrNull(1)?.wholeOrNull()
            if (parts.size != 2 || first == null || second == null) {
                return IntegerPairParse.Refused("\"$raw\" is not a pair of whole numbers")
            }
            pairs.add(first to second)
        }
        return IntegerPairParse.Ok(pairs)
    }

    /** `-? digits` (one leading `+` tolerated), read exactly, or `null`. */
    private fun String.wholeOrNull(): BigInteger? {
        val digits = removePrefix("-").removePrefix("+")
        if (digits.isEmpty() || !digits.all(Char::isDigit)) return null
        return try {
            BigInteger(this)
        } catch (_: NumberFormatException) {
            null
        }
    }

    /**
     * The extended Euclidean algorithm: `(g, x, y)` with `g = gcd(a, b) ≥ 0` and
     * `a·x + b·y = g`. Signs ride on the coefficients, so negative inputs keep the
     * identity. The caller guarantees a and b are not both zero.
     */
    fun extendedGcd(a: BigInteger, b: BigInteger): Triple<BigInteger, BigInteger, BigInteger> {
        var oldR = a.abs()
        var r = b.abs()
        var oldS = BigInteger.ONE
        var s = BigInteger.ZERO
        var oldT = BigInteger.ZERO
        var t = BigInteger.ONE
        while (r.signum() != 0) {
            val quotient = oldR.divide(r)
            val nextR = oldR.subtract(quotient.multiply(r))
            oldR = r
            r = nextR
            val nextS = oldS.subtract(quotient.multiply(s))
            oldS = s
            s = nextS
            val nextT = oldT.subtract(quotient.multiply(t))
            oldT = t
            t = nextT
        }
        val x = if (a.signum() < 0) oldS.negate() else oldS
        val y = if (b.signum() < 0) oldT.negate() else oldT
        return Triple(oldR, x, y)
    }

    /**
     * The modular inverse of `a` modulo `m` in `[0, m)`, from the same extended
     * Euclidean core (never `BigInteger.modInverse`); `null` iff `gcd(a, m) ≠ 1`.
     * The caller guarantees `m ≥ 2`.
     */
    fun modInverse(a: BigInteger, m: BigInteger): BigInteger? {
        if (m.signum() <= 0) return null
        val (g, x, _) = extendedGcd(a, m)
        if (g != BigInteger.ONE) return null
        return x.mod(m)
    }

    /**
     * General CRT by iterative merging — non-coprime moduli included: each step
     * merges the running congruence `x ≡ R (mod L)` with the next pair through the
     * extended gcd, refusing (`null`) exactly when the remainders disagree modulo
     * `gcd(L, m)`. Answers the least non-negative residue and the combined modulus
     * (the lcm of all moduli). Moduli must be positive; residues normalize modulo
     * their modulus.
     */
    fun crt(pairs: List<Pair<BigInteger, BigInteger>>): Pair<BigInteger, BigInteger>? {
        if (pairs.isEmpty()) return BigInteger.ZERO to BigInteger.ONE
        var result = pairs[0].first.mod(pairs[0].second)
        var combined = pairs[0].second
        if (combined.signum() <= 0) return null
        for (index in 1 until pairs.size) {
            val (rawRemainder, modulus) = pairs[index]
            if (modulus.signum() <= 0) return null
            val remainder = rawRemainder.mod(modulus)
            val (g, coefficient, _) = extendedGcd(combined, modulus)
            val difference = remainder.subtract(result)
            if (difference.mod(g) != BigInteger.ZERO) return null
            val reducedModulus = modulus.divide(g)
            val step = coefficient.multiply(difference.divide(g)).mod(reducedModulus)
            val newCombined = combined.divide(g).multiply(modulus)
            result = result.add(combined.multiply(step)).mod(newCombined)
            combined = newCombined
        }
        return result to combined
    }

    /**
     * The smallest `x ≥ 0` with `g^x ≡ h (mod p)`, by baby-step/giant-step, or
     * `null` when no such x exists. Coprime bases take the classic reduction: the
     * baby-step map keeps the smallest `j` per value and giant steps increase `i`,
     * so the first hit is the minimal `x = i·m + j`. A base sharing a factor with
     * `p` is split at its threshold: below it the powers are checked directly, and
     * from the threshold on the shared part of the modulus reads 0, leaving a
     * coprime digitalog modulo the remaining part whose solutions recur with the
     * base's multiplicative order — so the answer stays the true minimum for every
     * `g, h, p` (property-pinned against brute force for p ≤ 50). The caller caps
     * `p ≤ 10^12` before asking (D-P7-8).
     */
    fun discreteLog(g: BigInteger, h: BigInteger, p: BigInteger): BigInteger? {
        if (p < BigInteger.valueOf(2)) return null
        val gMod = g.mod(p)
        val hMod = h.mod(p)
        if (extendedGcd(gMod, p).first == BigInteger.ONE) {
            return babyStepGiantStep(gMod, hMod, p)
        }
        if (g.signum() == 0) {
            // 0^0 reads 1; every later power is 0 (mod p, p ≥ 2).
            return when {
                hMod == BigInteger.ONE.mod(p) -> BigInteger.ZERO
                hMod == BigInteger.ZERO -> BigInteger.ONE
                else -> null
            }
        }
        if (p > MAX_DISCRETE_LOG_MODULUS) return discreteLogByCycle(gMod, hMod, p)

        val pLong = p.longValueExact()
        val pFactors = factorizeLong(pLong)
        var threshold = 0L
        var sharedPart = 1L
        var coprimePart = pLong
        val coprimeFactors = LinkedHashMap<Long, Int>()
        for ((prime, exponentInP) in pFactors) {
            val exponentInG = exponentIn(g, prime)
            if (exponentInG > 0) {
                var power = 1L
                repeat(exponentInP) { power *= prime }
                sharedPart *= power
                coprimePart /= power
                val needed = ((exponentInP + exponentInG - 1) / exponentInG).toLong()
                if (needed > threshold) threshold = needed
            } else {
                coprimeFactors[prime] = exponentInP
            }
        }
        // Below the threshold, check the powers themselves (a handful of steps).
        var value = BigInteger.ONE.mod(p)
        for (x in 0 until threshold) {
            if (value == hMod) return BigInteger.valueOf(x)
            value = value.multiply(gMod).mod(p)
        }
        // From the threshold on, the shared part of g^x is 0 modulo sharedPart, so
        // the target must already read 0 there for any later x to qualify.
        if (hMod.mod(BigInteger.valueOf(sharedPart)) != BigInteger.ZERO) return null
        if (coprimePart == 1L) return BigInteger.valueOf(threshold)
        val coprimeModulus = BigInteger.valueOf(coprimePart)
        val coprimeBase = gMod.mod(coprimeModulus)
        val baseSolution = babyStepGiantStep(coprimeBase, hMod.mod(coprimeModulus), coprimeModulus)
            ?: return null
        if (baseSolution >= BigInteger.valueOf(threshold)) return baseSolution
        // Solutions modulo the coprime part recur every `order` steps; lift the
        // smallest one to the threshold.
        val order = multiplicativeOrder(coprimeBase, coprimeModulus, coprimeFactors)
        val gap = BigInteger.valueOf(threshold).subtract(baseSolution)
        val steps = gap.add(order).subtract(BigInteger.ONE).divide(order)
        return baseSolution.add(order.multiply(steps))
    }

    /**
     * Baby-step/giant-step for a coprime base: baby values `g^j` for `j < m` in a
     * map keeping the smallest `j` per value, then targets `h·g^(−i·m)` for
     * increasing `i` — the first hit is the minimal `x = i·m + j`.
     */
    private fun babyStepGiantStep(g: BigInteger, h: BigInteger, modulus: BigInteger): BigInteger? {
        if (modulus == BigInteger.ONE) return BigInteger.ZERO
        var step = modulus.sqrtFloor()
        if (step.multiply(step) < modulus) step = step.add(BigInteger.ONE)
        val stepLong = step.longValueExact()
        val baby = HashMap<BigInteger, Long>()
        var value = BigInteger.ONE.mod(modulus)
        for (j in 0 until stepLong) {
            baby.putIfAbsent(value, j)
            value = value.multiply(g).mod(modulus)
        }
        val factor = g.modPow(step, modulus)
        val inverseFactor = modInverse(factor, modulus) ?: return null
        var target = h.mod(modulus)
        for (i in 0L..stepLong) {
            val j = baby[target]
            if (j != null) {
                return BigInteger.valueOf(i).multiply(step).add(BigInteger.valueOf(j))
            }
            target = target.multiply(inverseFactor).mod(modulus)
        }
        return null
    }

    /**
     * The last-resort search for a non-coprime base past the fast path's modulus
     * range: the power sequence is deterministic, so once a value repeats no new
     * value can appear and the target is unreachable.
     */
    private fun discreteLogByCycle(gMod: BigInteger, hMod: BigInteger, p: BigInteger): BigInteger? {
        val seen = HashSet<BigInteger>()
        var value = BigInteger.ONE.mod(p)
        var x = BigInteger.ZERO
        while (seen.add(value)) {
            if (value == hMod) return x
            value = value.multiply(gMod).mod(p)
            x = x.add(BigInteger.ONE)
        }
        return null
    }

    /** The exponent of `prime` in `|value|` (value ≠ 0 at the call site). */
    private fun exponentIn(value: BigInteger, prime: Long): Int {
        var remaining = value.abs()
        val divisor = BigInteger.valueOf(prime)
        var count = 0
        while (remaining.mod(divisor) == BigInteger.ZERO) {
            count++
            remaining = remaining.divide(divisor)
        }
        return count
    }

    /** Prime factorisation by trial division; the callers keep values ≤ 10^12. */
    private fun factorizeLong(value: Long): Map<Long, Int> {
        require(value > 0) { "factorizeLong needs a positive value" }
        val factors = LinkedHashMap<Long, Int>()
        var remaining = value
        var divisor = 2L
        while (divisor <= remaining / divisor) {
            while (remaining % divisor == 0L) {
                factors[divisor] = (factors[divisor] ?: 0) + 1
                remaining /= divisor
            }
            divisor = if (divisor == 2L) 3L else divisor + 2
        }
        if (remaining > 1L) factors[remaining] = (factors[remaining] ?: 0) + 1
        return factors
    }

    /** The multiplicative order of a unit `base` modulo `modulus`, by peeling prime factors off φ(modulus). */
    private fun multiplicativeOrder(
        base: BigInteger,
        modulus: BigInteger,
        modulusFactors: Map<Long, Int>,
    ): BigInteger {
        if (modulus == BigInteger.ONE) return BigInteger.ONE
        var phi = modulus
        for ((prime, exponent) in modulusFactors) {
            val q = BigInteger.valueOf(prime)
            phi = phi.divide(q.pow(exponent))
                .multiply(q.pow(exponent - 1).multiply(q.subtract(BigInteger.ONE)))
        }
        var order = phi
        for (prime in factorizeLong(phi.longValueExact()).keys) {
            val q = BigInteger.valueOf(prime)
            while (order.mod(q) == BigInteger.ZERO &&
                base.modPow(order.divide(q), modulus) == BigInteger.ONE.mod(modulus)
            ) {
                order = order.divide(q)
            }
        }
        return order
    }

    // -- Recurrences -----------------------------------------------------------------

    /**
     * Evaluates the linear recurrence `aₙ = c₁·aₙ₋₁ + … + cₖ·aₙ₋ₖ` exactly —
     * multiplication and addition only, so no rounding exists to disclose. The
     * caller validates the counts (seeds and coefficients each hold the order,
     * 1 ≤ order ≤ 10) and `0 ≤ n ≤ 1000`; `n` inside the seeds answers the seed.
     */
    fun evaluateRecurrence(seeds: List<BigDecimal>, coeffs: List<BigDecimal>, n: Int): BigDecimal {
        require(seeds.size == coeffs.size && seeds.isNotEmpty()) { "seed/coefficient count mismatch" }
        require(n >= 0) { "term index must not be negative" }
        if (n < seeds.size) return seeds[n]
        val window = seeds.toMutableList()
        for (term in seeds.size..n) {
            var next = BigDecimal.ZERO
            for (offset in coeffs.indices) {
                val earlier = window[window.size - 1 - offset]
                next = next.add(coeffs[offset].multiply(earlier))
            }
            window.removeAt(0)
            window.add(next)
        }
        return window.last()
    }

    // -- Notation (infix → postfix/prefix) --------------------------------------------

    private enum class NotationTokenKind {
        NUMBER, NAME, PLUS, MINUS, TIMES, DIVIDE, CARET, LEFT_PAREN, RIGHT_PAREN,
    }

    private data class NotationToken(val kind: NotationTokenKind, val text: String)

    private data class NotationForms(val postfix: List<String>, val prefix: List<String>)

    /**
     * Parses a typed infix expression over decimal numbers, names
     * (`[A-Za-z_][A-Za-z0-9_]*`), `+ - * / ^` and parentheses, and converts it to
     * postfix and prefix token lists over the same tree. The grammar mirrors the
     * engine: `^` right-associative above `* /` above `+ -`, and unary minus sits
     * below power, so `-2^2` is `-(2^2)`. Unary minus desugars to `0 - operand`;
     * a name followed by `(` refuses naming the name (no functions in the display
     * grammar). The depth guard mirrors the logic parser's — a unary-minus operand
     * or a parenthesised group nests one level deeper, refusing past
     * [MAX_EXPRESSION_DEPTH] — and the token cap refuses past
     * [MAX_EXPRESSION_TOKENS] once the shape is judged.
     */
    fun parseNotation(text: String): NotationParse {
        if (text.isBlank()) return NotationParse.Blank
        val tokens = ArrayList<NotationToken>()
        var index = 0
        while (index < text.length) {
            val c = text[index]
            when {
                c.isWhitespace() -> index++
                c in '0'..'9' || (c == '.' && index + 1 < text.length && text[index + 1] in '0'..'9') -> {
                    var end = index
                    while (end < text.length && text[end] in '0'..'9') end++
                    if (end < text.length && text[end] == '.') {
                        end++
                        while (end < text.length && text[end] in '0'..'9') end++
                    }
                    tokens.add(NotationToken(NotationTokenKind.NUMBER, text.substring(index, end)))
                    index = end
                }
                c in 'A'..'Z' || c in 'a'..'z' || c == '_' -> {
                    var end = index + 1
                    while (end < text.length &&
                        (text[end] in 'A'..'Z' || text[end] in 'a'..'z' || text[end] in '0'..'9' || text[end] == '_')
                    ) {
                        end++
                    }
                    tokens.add(NotationToken(NotationTokenKind.NAME, text.substring(index, end)))
                    index = end
                }
                c == '+' -> { tokens.add(NotationToken(NotationTokenKind.PLUS, "+")); index++ }
                c == '-' -> { tokens.add(NotationToken(NotationTokenKind.MINUS, "-")); index++ }
                c == '*' -> { tokens.add(NotationToken(NotationTokenKind.TIMES, "*")); index++ }
                c == '/' -> { tokens.add(NotationToken(NotationTokenKind.DIVIDE, "/")); index++ }
                c == '^' -> { tokens.add(NotationToken(NotationTokenKind.CARET, "^")); index++ }
                c == '(' -> { tokens.add(NotationToken(NotationTokenKind.LEFT_PAREN, "(")); index++ }
                c == ')' -> { tokens.add(NotationToken(NotationTokenKind.RIGHT_PAREN, ")")); index++ }
                else -> return NotationParse.Refused("\"$c\" is not a notation symbol")
            }
        }

        val forms = try {
            NotationParser(tokens).parseTop()
        } catch (refusal: Refusal) {
            return NotationParse.Refused(refusal.refusalMessage)
        }
        if (tokens.size > MAX_EXPRESSION_TOKENS) {
            return NotationParse.Refused(NOTATION_TOKEN_CAP_REFUSAL)
        }
        return NotationParse.Ok(forms.postfix, forms.prefix)
    }

    /**
     * Recursive descent over `+ - < * / < unary < power`, mirroring the logic
     * parser's shape: additive and multiplicative operators fold in left-associative
     * loops at the same depth, unary minus recurses one level deeper (its operand
     * is a full unary/power expression, so `-2^2` wraps the power), a parenthesised
     * group recurses one level deeper, and power collects its operands iteratively
     * then folds from the right (a long `a^b^c…` chain cannot deepen the stack).
     * Forms combine directly: postfix appends the operator last, prefix first.
     */
    private class NotationParser(private val tokens: List<NotationToken>) {

        private var position = 0

        fun parseTop(): NotationForms {
            val forms = parseAddSub(0)
            if (position < tokens.size) {
                if (tokens[position].kind == NotationTokenKind.RIGHT_PAREN) {
                    throw Refusal(UNBALANCED_REFUSAL)
                }
                throw Refusal(MISSING_OPERAND_REFUSAL)
            }
            return forms
        }

        private fun peek(): NotationToken? = tokens.getOrNull(position)

        private fun combine(operator: String, left: NotationForms, right: NotationForms): NotationForms =
            NotationForms(
                postfix = left.postfix + right.postfix + operator,
                prefix = listOf(operator) + left.prefix + right.prefix,
            )

        private fun parseAddSub(depth: Int): NotationForms {
            var left = parseMulDiv(depth)
            while (peek()?.kind == NotationTokenKind.PLUS || peek()?.kind == NotationTokenKind.MINUS) {
                val operator = tokens[position].text
                position++
                left = combine(operator, left, parseMulDiv(depth))
            }
            return left
        }

        private fun parseMulDiv(depth: Int): NotationForms {
            var left = parseUnary(depth)
            while (peek()?.kind == NotationTokenKind.TIMES || peek()?.kind == NotationTokenKind.DIVIDE) {
                val operator = tokens[position].text
                position++
                left = combine(operator, left, parseUnary(depth))
            }
            return left
        }

        private fun parseUnary(depth: Int): NotationForms {
            if (peek()?.kind == NotationTokenKind.MINUS) {
                position++
                val operandDepth = depth + 1
                if (operandDepth > MAX_EXPRESSION_DEPTH) throw Refusal(EXPRESSION_DEPTH_REFUSAL)
                val operand = parseUnary(operandDepth)
                // Unary minus desugars to subtraction from the literal 0.
                return combine("-", NotationForms(listOf("0"), listOf("0")), operand)
            }
            return parsePower(depth)
        }

        private fun parsePower(depth: Int): NotationForms {
            val operands = mutableListOf(parsePrimary(depth))
            while (peek()?.kind == NotationTokenKind.CARET) {
                position++
                // A leading minus in the exponent swallows the rest of the chain
                // through parseUnary; a plain primary keeps the loop iterative.
                operands.add(
                    if (peek()?.kind == NotationTokenKind.MINUS) parseUnary(depth)
                    else parsePrimary(depth),
                )
            }
            // Fold from the right: a^b^c is a^(b^c).
            var result = operands.last()
            for (i in operands.size - 2 downTo 0) {
                result = combine("^", operands[i], result)
            }
            return result
        }

        private fun parsePrimary(depth: Int): NotationForms {
            val token = peek() ?: throw Refusal(MISSING_OPERAND_REFUSAL)
            return when (token.kind) {
                NotationTokenKind.NUMBER -> {
                    position++
                    NotationForms(listOf(token.text), listOf(token.text))
                }
                NotationTokenKind.NAME -> {
                    position++
                    if (peek()?.kind == NotationTokenKind.LEFT_PAREN) {
                        throw Refusal("\"${token.text}\" is not a function")
                    }
                    NotationForms(listOf(token.text), listOf(token.text))
                }
                NotationTokenKind.LEFT_PAREN -> {
                    position++
                    val innerDepth = depth + 1
                    if (innerDepth > MAX_EXPRESSION_DEPTH) {
                        throw Refusal(EXPRESSION_DEPTH_REFUSAL)
                    }
                    val forms = parseAddSub(innerDepth)
                    if (peek()?.kind != NotationTokenKind.RIGHT_PAREN) {
                        throw Refusal(UNBALANCED_REFUSAL)
                    }
                    position++
                    forms
                }
                else -> throw Refusal(MISSING_OPERAND_REFUSAL)
            }
        }
    }
}
