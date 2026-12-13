package com.aion.calculator.core

import java.math.BigDecimal
import java.math.BigInteger

/** The discrete mathematics screen's five sections, in chip order (Task 3 draws the chips). */
internal enum class DiscreteSection {
    LOGIC, SETS, GRAPHS, MODULAR, RECURRENCES,
}

/** The modular section's four sub-tools (Task 2 answers them). */
internal enum class ModularTool {
    INVERSE, EXTENDED_GCD, CRT, DISCRETE_LOG,
}

/**
 * Which of the discrete screen's fields a tap or a typed text is aimed at: the typed
 * logic/set/graph/recurrence texts and the short keypad scalars (D-P7-2). The full list
 * is fixed in this task so Task 3's persistence needs no reshape.
 */
internal enum class DiscreteField {
    LOGIC_EXPR, LOGIC_EXPR2, SET_A, SET_B, SET_U, VERTICES, EDGES, SOURCE, DEST,
    INV_A, INV_M, GCD_A, GCD_B, CRT_PAIRS, DLOG_G, DLOG_H, DLOG_P,
    REC_ORDER, REC_SEEDS, REC_COEFFS, REC_N, INFIX,
}

/**
 * The discrete mathematics screen's whole state (Phase 7): the section and modular
 * sub-tool selections plus every field as typed text. Answers are derived on read by
 * [DiscreteCore.answers], never stored — the FinancialCore arrangement; the ViewModel
 * persists the texts and selections (D-P7-10).
 */
internal data class DiscreteUiState(
    val section: DiscreteSection = DiscreteSection.LOGIC,
    val modularTool: ModularTool = ModularTool.INVERSE,
    val logicExprText: String = "",
    val logicExpr2Text: String = "",
    val setAText: String = "",
    val setBText: String = "",
    val setUText: String = "",
    val verticesText: String = "",
    val edgesText: String = "",
    val sourceText: String = "",
    val destText: String = "",
    val invAText: String = "",
    val invMText: String = "",
    val gcdAText: String = "",
    val gcdBText: String = "",
    val crtPairsText: String = "",
    val dlogGText: String = "",
    val dlogHText: String = "",
    val dlogPText: String = "",
    val recOrderText: String = "",
    val recSeedsText: String = "",
    val recCoeffsText: String = "",
    val recNText: String = "",
    val infixText: String = "",
    val focused: DiscreteField = DiscreteField.LOGIC_EXPR,
)

/** What the discrete mathematics screen can be told, and nothing else. */
internal sealed interface DiscreteAction {
    /** Typed or keypad text for a field, taken as-is — [DiscreteCore.answers] judges it on read. */
    data class SetText(val field: DiscreteField, val text: String) : DiscreteAction

    /** A tap on a field card: focus moves there. */
    data class FocusField(val field: DiscreteField) : DiscreteAction

    /** A section chip. */
    data class SetSection(val section: DiscreteSection) : DiscreteAction

    /** A modular sub-tool chip. */
    data class SetModularTool(val tool: ModularTool) : DiscreteAction
}

/**
 * Everything the discrete screen can show: the answer rows (shared [AnswerRow]), at most
 * one refusal sentence, and — for a valid Graphs section — the parsed graph the drawing
 * card renders (Task 2). Outside Graphs [graph] is always null. Empty rows with a null
 * refusal is blank silence; empty rows with a refusal is the one-sentence refusal.
 */
internal data class DiscreteAnswers(
    val rows: List<AnswerRow>,
    val refusal: String?,
    val graph: ParsedGraph?,
)

/** The complement-row sentence while the universal set field is blank. */
internal const val DISCRETE_NO_UNIVERSAL_REFUSAL = "no universal set (U) entered"

/** The complement-row sentence when the set is not a subset of the universal set. */
internal const val DISCRETE_NOT_SUBSET_REFUSAL = "not a subset of U"

/** The power-set-row sentence past six elements of A (D-P7-8). */
internal const val DISCRETE_POWER_SET_A_REFUSAL = "P(A) needs |A| at most 6"

/** The power-set-row sentence past six elements of B (D-P7-8). */
internal const val DISCRETE_POWER_SET_B_REFUSAL = "P(B) needs |B| at most 6"

/** The Cartesian-row sentence past 256 pairs (D-P7-8). */
internal const val DISCRETE_CARTESIAN_REFUSAL = "A × B needs |A|·|B| at most 256"

/** The spanning-tree row's sentence while the graph is disconnected (D-P7-5). */
internal const val DISCRETE_MST_DISCONNECTED_REFUSAL =
    "The graph is disconnected, so no spanning tree exists"

/** The extended-gcd field sentence when a and b are both zero. */
internal const val DISCRETE_BOTH_ZERO_REFUSAL = "a and b cannot both be zero"

/** The inverse/CRT domain sentence for a modulus below 2. */
internal const val DISCRETE_M_MIN_REFUSAL = "m must be at least 2"

/** The discrete-log domain sentence for a modulus below 2. */
internal const val DISCRETE_P_MIN_REFUSAL = "p must be at least 2"

/** The discrete-log cap sentence past 10^12 (D-P7-8). */
internal const val DISCRETE_P_CAP_REFUSAL = "p is capped at 10^12"

/** The recurrence-order domain sentence below 1. */
internal const val DISCRETE_ORDER_MIN_REFUSAL = "Order must be at least 1"

/** The recurrence-order cap sentence past 10 (D-P7-8). */
internal const val DISCRETE_ORDER_CAP_REFUSAL = "Order is capped at 10"

/** The recurrence term-index domain sentence below 0. */
internal const val DISCRETE_N_MIN_REFUSAL = "n must be at least 0"

/** The recurrence term-index cap sentence past 1000 (D-P7-8). */
internal const val DISCRETE_N_CAP_REFUSAL = "n is capped at 1000"

/**
 * The discrete mathematics tools as one function of `(state, action)` plus a live reading
 * of the answers.
 *
 * **Stateless, like [FinancialCore] — an `object` with no context and no container
 * field** (the shipped Phase 6 ruling): every answer is [DiscreteMath] over guarded text
 * parsing, rendered here as plain strings (logic verdicts, set lists — nothing routes
 * through the numeric engine, D-P7-9).
 *
 * **Validation order is parse → domain → caps → rows.** A blank required field is
 * silence; a refused parse refuses its section in one sentence; only then do domain
 * checks, caps (the six-variable union cap here, the rest inside [DiscreteMath]) and
 * the rows run. The complement, power-set, Cartesian, shortest-path and spanning-tree
 * rows refuse *as rows* while every other row still answers (spec §5/§6/§9). Graphs
 * answers also carry the [ParsedGraph] for the drawing card (Task 3).
 */
internal object DiscreteCore {

    fun reduce(state: DiscreteUiState, action: DiscreteAction): DiscreteUiState = when (action) {
        is DiscreteAction.FocusField -> state.copy(focused = action.field)
        is DiscreteAction.SetSection -> state.copy(section = action.section)
        is DiscreteAction.SetModularTool -> state.copy(modularTool = action.tool)
        is DiscreteAction.SetText -> when (action.field) {
            DiscreteField.LOGIC_EXPR -> state.copy(logicExprText = action.text)
            DiscreteField.LOGIC_EXPR2 -> state.copy(logicExpr2Text = action.text)
            DiscreteField.SET_A -> state.copy(setAText = action.text)
            DiscreteField.SET_B -> state.copy(setBText = action.text)
            DiscreteField.SET_U -> state.copy(setUText = action.text)
            DiscreteField.VERTICES -> state.copy(verticesText = action.text)
            DiscreteField.EDGES -> state.copy(edgesText = action.text)
            DiscreteField.SOURCE -> state.copy(sourceText = action.text)
            DiscreteField.DEST -> state.copy(destText = action.text)
            DiscreteField.INV_A -> state.copy(invAText = action.text)
            DiscreteField.INV_M -> state.copy(invMText = action.text)
            DiscreteField.GCD_A -> state.copy(gcdAText = action.text)
            DiscreteField.GCD_B -> state.copy(gcdBText = action.text)
            DiscreteField.CRT_PAIRS -> state.copy(crtPairsText = action.text)
            DiscreteField.DLOG_G -> state.copy(dlogGText = action.text)
            DiscreteField.DLOG_H -> state.copy(dlogHText = action.text)
            DiscreteField.DLOG_P -> state.copy(dlogPText = action.text)
            DiscreteField.REC_ORDER -> state.copy(recOrderText = action.text)
            DiscreteField.REC_SEEDS -> state.copy(recSeedsText = action.text)
            DiscreteField.REC_COEFFS -> state.copy(recCoeffsText = action.text)
            DiscreteField.REC_N -> state.copy(recNText = action.text)
            DiscreteField.INFIX -> state.copy(infixText = action.text)
        }
    }

    fun answers(state: DiscreteUiState): DiscreteAnswers = when (state.section) {
        DiscreteSection.LOGIC -> logicAnswers(state)
        DiscreteSection.SETS -> setsAnswers(state)
        DiscreteSection.GRAPHS -> graphsAnswers(state)
        DiscreteSection.MODULAR -> modularAnswers(state)
        DiscreteSection.RECURRENCES -> recurrencesAnswers(state)
    }

    // -- Logic -----------------------------------------------------------------------

    /**
     * The truth-table card (spec §4): a verdict row about the main expression, the
     * variable and row counts over the **union** of both expressions' variables, one row
     * per assignment in binary order with the first-appearing variable varying slowest,
     * and — with a comparison expression — an `Equivalent` row, plus the first differing
     * assignment on `no`. A blank main expression is silence.
     */
    private fun logicAnswers(state: DiscreteUiState): DiscreteAnswers {
        val main = DiscreteMath.parseLogic(state.logicExprText)
        if (main is LogicParse.Refused) return DiscreteAnswers(emptyList(), main.message, null)
        val mainOk = main as? LogicParse.Ok ?: return DiscreteAnswers(emptyList(), null, null)

        val comparison = DiscreteMath.parseLogic(state.logicExpr2Text)
        if (comparison is LogicParse.Refused) {
            return DiscreteAnswers(emptyList(), comparison.message, null)
        }
        val comparisonOk = comparison as? LogicParse.Ok

        // First-appearance order over the union: main's variables, then any the
        // comparison expression adds. The six-variable cap binds this union (D-P7-3).
        val variables = if (comparisonOk != null) {
            (mainOk.variables + comparisonOk.variables).distinct()
        } else {
            mainOk.variables
        }
        if (variables.size > DiscreteMath.MAX_LOGIC_VARIABLES) {
            return DiscreteAnswers(emptyList(), DiscreteMath.LOGIC_VARIABLES_CAP_REFUSAL, null)
        }

        val table = DiscreteMath.truthTable(mainOk.expr, variables)
        val verdict = when {
            table.all { it.second } -> "tautology"
            table.none { it.second } -> "contradiction"
            else -> "contingent"
        }
        val rows = mutableListOf(
            AnswerRow("Verdict", verdict),
            AnswerRow("Variables", variables.size.toString()),
            AnswerRow("Rows", table.size.toString()),
        )
        for ((assignment, value) in table) {
            rows += AnswerRow(assignmentLabel(assignment, variables), value.toTF())
        }

        if (comparisonOk != null) {
            val comparisonTable = DiscreteMath.truthTable(comparisonOk.expr, variables)
            val firstDifference = table.indices.firstOrNull { index ->
                table[index].second != comparisonTable[index].second
            }
            if (firstDifference == null) {
                rows += AnswerRow("Equivalent", "yes")
            } else {
                rows += AnswerRow("Equivalent", "no")
                val assignment = table[firstDifference].first
                val label = assignmentLabel(assignment, variables) +
                    " (${table[firstDifference].second.toTF()} vs " +
                    "${comparisonTable[firstDifference].second.toTF()})"
                rows += AnswerRow("First differs at", label)
            }
        }
        return DiscreteAnswers(rows, null, null)
    }

    /** `P = T, Q = F` — the assignment label in the table's variable order. */
    private fun assignmentLabel(assignment: Map<Char, Boolean>, variables: List<Char>): String =
        variables.joinToString(", ") { variable ->
            "$variable = ${(assignment[variable] ?: false).toTF()}"
        }

    private fun Boolean.toTF(): String = if (this) "T" else "F"

    // -- Sets ------------------------------------------------------------------------

    /**
     * The set-algebra card (spec §5): cardinalities, the five binary operations,
     * complements against U, the Cartesian product and both power sets, each in
     * first-occurrence order. Needs A and B — either blank is silence (entered `{}` is
     * not blank and answers). A refused parse of any entered field refuses the section
     * naming the field; the complement and cap rows refuse as row values instead.
     */
    private fun setsAnswers(state: DiscreteUiState): DiscreteAnswers {
        val parseA = DiscreteMath.parseTokenList(state.setAText, "Set A")
        if (parseA is TokenListParse.Refused) return refused(parseA.message)
        val parseB = DiscreteMath.parseTokenList(state.setBText, "Set B")
        if (parseB is TokenListParse.Refused) return refused(parseB.message)
        val a = (parseA as? TokenListParse.Ok)?.values ?: return DiscreteAnswers(emptyList(), null, null)
        val b = (parseB as? TokenListParse.Ok)?.values ?: return DiscreteAnswers(emptyList(), null, null)

        val parseU = DiscreteMath.parseTokenList(state.setUText, "Set U")
        if (parseU is TokenListParse.Refused) return refused(parseU.message)
        val universe = (parseU as? TokenListParse.Ok)?.values

        val rows = listOf(
            AnswerRow("|A|", a.size.toString()),
            AnswerRow("|B|", b.size.toString()),
            AnswerRow("A ∪ B", formatSet(DiscreteMath.setUnion(a, b))),
            AnswerRow("A ∩ B", formatSet(DiscreteMath.setIntersect(a, b))),
            AnswerRow("A \\ B", formatSet(DiscreteMath.setDifference(a, b))),
            AnswerRow("B \\ A", formatSet(DiscreteMath.setDifference(b, a))),
            AnswerRow("A △ B", formatSet(DiscreteMath.setSymmetricDifference(a, b))),
            AnswerRow("A′", complementValue(universe, a)),
            AnswerRow("B′", complementValue(universe, b)),
            AnswerRow("A × B", cartesianValue(a, b)),
            AnswerRow("P(A)", powerSetValue(a, DISCRETE_POWER_SET_A_REFUSAL)),
            AnswerRow("P(B)", powerSetValue(b, DISCRETE_POWER_SET_B_REFUSAL)),
        )
        return DiscreteAnswers(rows, null, null)
    }

    private fun refused(message: String): DiscreteAnswers = DiscreteAnswers(emptyList(), message, null)

    /** `{1, 2}` — the empty set is `{}`. */
    private fun formatSet(values: List<String>): String =
        values.joinToString(", ", prefix = "{", postfix = "}")

    /**
     * A complement row's value: the stated reason while U is blank or the set is not a
     * subset of it (the row refuses, the card still answers); otherwise the complement.
     */
    private fun complementValue(universe: List<String>?, set: List<String>): String {
        if (universe == null) return DISCRETE_NO_UNIVERSAL_REFUSAL
        val complement = DiscreteMath.setComplement(universe, set) ?: return DISCRETE_NOT_SUBSET_REFUSAL
        return formatSet(complement)
    }

    /** `{(1, a), (1, b)}`, or the cap sentence past 256 pairs (D-P7-8). */
    private fun cartesianValue(a: List<String>, b: List<String>): String {
        if (a.size * b.size > 256) return DISCRETE_CARTESIAN_REFUSAL
        val pairs = DiscreteMath.cartesianProduct(a, b)
        return pairs.joinToString(", ", prefix = "{", postfix = "}") { "(${it.first}, ${it.second})" }
    }

    /** The power set rendered set-by-set in bitmask order, or the cap sentence past 6 elements. */
    private fun powerSetValue(set: List<String>, capRefusal: String): String {
        if (set.size > 6) return capRefusal
        return DiscreteMath.powerSet(set).joinToString(", ", prefix = "{", postfix = "}") { formatSet(it) }
    }

    // -- Graphs ----------------------------------------------------------------------

    /**
     * The graph card (spec §6): counts, the degree sequence, one row per component,
     * bipartiteness, the Dijkstra rows when source and destination are both entered,
     * and the minimum spanning tree — the disconnected sentence as a row while every
     * other row still answers. A valid parse also carries the [ParsedGraph] for the
     * drawing. Undeclared endpoints omit the Distance row (a typo in one field must
     * not erase the degree sequence); an unreachable destination answers `none`
     * with the reason and likewise has no distance to state.
     */
    private fun graphsAnswers(state: DiscreteUiState): DiscreteAnswers {
        val parsed = DiscreteMath.parseGraph(state.verticesText, state.edgesText)
        if (parsed is GraphParse.Refused) return refused(parsed.message)
        val graph = (parsed as? GraphParse.Ok)?.graph ?: return DiscreteAnswers(emptyList(), null, null)

        val rows = mutableListOf(
            AnswerRow("Vertices", graph.vertices.size.toString()),
            AnswerRow("Edges", graph.edges.size.toString()),
            AnswerRow(
                "Degree sequence",
                DiscreteMath.degrees(graph).joinToString(", ") { "${it.first}: ${it.second}" },
            ),
        )
        DiscreteMath.components(graph).forEachIndexed { index, component ->
            rows += AnswerRow("Component ${index + 1}", formatSet(component))
        }
        rows += AnswerRow("Bipartite", if (DiscreteMath.isBipartite(graph)) "yes" else "no")

        val source = state.sourceText.trim()
        val dest = state.destText.trim()
        if (source.isNotEmpty() && dest.isNotEmpty()) {
            val undeclared = when {
                source !in graph.vertices -> source
                dest !in graph.vertices -> dest
                else -> null
            }
            if (undeclared != null) {
                rows += AnswerRow("Shortest path", "none — \"$undeclared\" is not a declared vertex")
            } else {
                val path = DiscreteMath.dijkstra(graph, source, dest)
                if (path == null) {
                    rows += AnswerRow("Shortest path", "none — \"$dest\" is unreachable from \"$source\"")
                } else {
                    rows += AnswerRow("Shortest path", path.vertices.joinToString(" → "))
                    rows += AnswerRow("Distance", plain(path.distance))
                }
            }
        }

        val tree = DiscreteMath.minimumSpanningTree(graph)
        if (tree == null) {
            rows += AnswerRow("Minimum spanning tree", DISCRETE_MST_DISCONNECTED_REFUSAL)
        } else {
            rows += AnswerRow("Minimum spanning tree", formatEdges(tree.edges))
            rows += AnswerRow("MST weight", plain(tree.totalWeight))
        }
        return DiscreteAnswers(rows, null, graph)
    }

    /**
     * `A-B, B-C:2` — endpoints as entered, the weight stated whenever it is not the
     * unweighted default 1 (the drawing card's label rule, spec §6). The empty tree
     * of a single vertex reads `{}`.
     */
    private fun formatEdges(edges: List<GraphEdge>): String {
        if (edges.isEmpty()) return "{}"
        return edges.joinToString(", ") { edge ->
            if (edge.weight.compareTo(BigDecimal.ONE) == 0) {
                "${edge.from}-${edge.to}"
            } else {
                "${edge.from}-${edge.to}:${plain(edge.weight)}"
            }
        }
    }

    /** An exact decimal in plain form — never a rounded scientific rendering (D-P7-9). */
    private fun plain(value: BigDecimal): String = value.stripTrailingZeros().toPlainString()

    // -- Modular ---------------------------------------------------------------------

    /**
     * The modular card (spec §7.1): one of the four sub-tools by [ModularTool], each
     * over its own keypad scalars. Validation is parse → domain → caps: a malformed
     * scalar refuses naming its text, blank partners withhold silently, a modulus
     * below 2 refuses its domain sentence, and magnitudes past ±10^18 (or a
     * discrete-log modulus past 10^12) refuse the cap before any loop runs. Integer
     * answers render by `toString()` — exact, never through the numeric engine.
     */
    private fun modularAnswers(state: DiscreteUiState): DiscreteAnswers = when (state.modularTool) {
        ModularTool.INVERSE -> inverseAnswers(state)
        ModularTool.EXTENDED_GCD -> extendedGcdAnswers(state)
        ModularTool.CRT -> crtAnswers(state)
        ModularTool.DISCRETE_LOG -> discreteLogAnswers(state)
    }

    private fun inverseAnswers(state: DiscreteUiState): DiscreteAnswers {
        var refusal: String? = null
        val a = state.invAText.wholeOrNull { if (refusal == null) refusal = it }
        val m = state.invMText.wholeOrNull { if (refusal == null) refusal = it }
        refusal?.let { return refused(it) }
        if (a == null || m == null) return DiscreteAnswers(emptyList(), null, null)
        if (m < BigInteger.valueOf(2)) return refused(DISCRETE_M_MIN_REFUSAL)
        if (a.pastMagnitudeCap("a") { if (refusal == null) refusal = it }) return refused(refusal!!)
        if (m.pastMagnitudeCap("m") { if (refusal == null) refusal = it }) return refused(refusal!!)

        val gcd = DiscreteMath.extendedGcd(a, m).first
        if (gcd != BigInteger.ONE) {
            return refused("a and m are not coprime (gcd = $gcd), so no inverse exists")
        }
        val x = DiscreteMath.modInverse(a, m) ?: return refused(DISCRETE_M_MIN_REFUSAL)
        val check = a.multiply(x).mod(m)
        return DiscreteAnswers(
            listOf(AnswerRow("x", x.toString()), AnswerRow("a·x mod m", check.toString())),
            null,
            null,
        )
    }

    private fun extendedGcdAnswers(state: DiscreteUiState): DiscreteAnswers {
        var refusal: String? = null
        val a = state.gcdAText.wholeOrNull { if (refusal == null) refusal = it }
        val b = state.gcdBText.wholeOrNull { if (refusal == null) refusal = it }
        refusal?.let { return refused(it) }
        if (a == null || b == null) return DiscreteAnswers(emptyList(), null, null)
        if (a.signum() == 0 && b.signum() == 0) return refused(DISCRETE_BOTH_ZERO_REFUSAL)
        if (a.pastMagnitudeCap("a") { if (refusal == null) refusal = it }) return refused(refusal!!)
        if (b.pastMagnitudeCap("b") { if (refusal == null) refusal = it }) return refused(refusal!!)

        val (gcd, x, y) = DiscreteMath.extendedGcd(a, b)
        val sum = a.multiply(x).add(b.multiply(y))
        return DiscreteAnswers(
            listOf(
                AnswerRow("gcd", gcd.toString()),
                AnswerRow("x", x.toString()),
                AnswerRow("y", y.toString()),
                AnswerRow("a·x + b·y", sum.toString()),
            ),
            null,
            null,
        )
    }

    private fun crtAnswers(state: DiscreteUiState): DiscreteAnswers {
        val parsed = DiscreteMath.parseIntegerPairs(state.crtPairsText)
        if (parsed is IntegerPairParse.Refused) return refused(parsed.message)
        val pairs = (parsed as? IntegerPairParse.Ok)?.pairs
            ?: return DiscreteAnswers(emptyList(), null, null)

        // Domain before caps, over every pair: each modulus at least 2, then each
        // remainder and modulus within the ±10^18 scalar cap.
        if (pairs.any { it.second < BigInteger.valueOf(2) }) return refused(DISCRETE_M_MIN_REFUSAL)
        var refusal: String? = null
        for ((remainder, modulus) in pairs) {
            if (remainder.pastMagnitudeCap("r") { if (refusal == null) refusal = it }) break
            if (modulus.pastMagnitudeCap("m") { if (refusal == null) refusal = it }) break
        }
        refusal?.let { return refused(it) }

        val solved = DiscreteMath.crt(pairs)
            ?: return refused(crtConflictSentence(pairs))
        return DiscreteAnswers(
            listOf(
                AnswerRow("x (least non-negative)", solved.first.toString()),
                AnswerRow("combined modulus", solved.second.toString()),
            ),
            null,
            null,
        )
    }

    /**
     * The first prefix of the entered pairs that still solves, extended by the next
     * pair, disagrees: the sentence names the accumulated congruence (the merged
     * prefix's least residue and combined modulus) and the conflicting entered pair
     * with its remainder normalized, as [DiscreteMath.crt] reads it.
     */
    private fun crtConflictSentence(pairs: List<Pair<BigInteger, BigInteger>>): String {
        for (end in 2..pairs.size) {
            val prefix = pairs.subList(0, end - 1)
            if (DiscreteMath.crt(prefix + pairs[end - 1]) == null) {
                val accumulated = DiscreteMath.crt(prefix)!!
                val conflicting = pairs[end - 1]
                val remainder = conflicting.first.mod(conflicting.second)
                return "Congruences (${accumulated.first} mod ${accumulated.second}) and " +
                    "($remainder mod ${conflicting.second}) disagree — no solution exists"
            }
        }
        return "Congruences disagree — no solution exists"
    }

    private fun discreteLogAnswers(state: DiscreteUiState): DiscreteAnswers {
        var refusal: String? = null
        val g = state.dlogGText.wholeOrNull { if (refusal == null) refusal = it }
        val h = state.dlogHText.wholeOrNull { if (refusal == null) refusal = it }
        val p = state.dlogPText.wholeOrNull { if (refusal == null) refusal = it }
        refusal?.let { return refused(it) }
        if (g == null || h == null || p == null) return DiscreteAnswers(emptyList(), null, null)
        if (p < BigInteger.valueOf(2)) return refused(DISCRETE_P_MIN_REFUSAL)
        if (g.pastMagnitudeCap("g") { if (refusal == null) refusal = it }) return refused(refusal!!)
        if (h.pastMagnitudeCap("h") { if (refusal == null) refusal = it }) return refused(refusal!!)
        if (p > DiscreteMath.MAX_DISCRETE_LOG_MODULUS) return refused(DISCRETE_P_CAP_REFUSAL)

        val x = DiscreteMath.discreteLog(g, h, p)
            ?: return refused("No x satisfies g^x = h (mod p)")
        val check = g.modPow(x, p)
        return DiscreteAnswers(
            listOf(AnswerRow("x", x.toString()), AnswerRow("g^x mod p", check.toString())),
            null,
            null,
        )
    }

    /**
     * The whole number a scalar field holds, or `null` while it is blank (silence).
     * A non-blank entry that is not a whole number refuses naming the entry as typed.
     */
    private fun String.wholeOrNull(onRefused: (String) -> Unit): BigInteger? {
        val trimmed = trim()
        if (trimmed.isEmpty()) return null
        return try {
            BigInteger(trimmed)
        } catch (_: NumberFormatException) {
            onRefused("\"$trimmed\" is not a whole number")
            null
        }
    }

    /** Whether this scalar sits past the ±10^18 magnitude cap (D-P7-8), refusing in its own name. */
    private fun BigInteger.pastMagnitudeCap(name: String, onRefused: (String) -> Unit): Boolean {
        if (abs() <= DiscreteMath.MAX_MODULAR_MAGNITUDE) return false
        onRefused("$name is capped at 10^18")
        return true
    }

    // -- Recurrences and notation ------------------------------------------------------

    /**
     * The recurrences card (spec §7.2–§7.3): the recurrence block above the notation
     * block on one card — `a(n)` exact in plain form, then Postfix and Prefix rows
     * when an expression is entered. A refusal in either block replaces the card in
     * one sentence (the recurrence block, being first, speaks first). Blank blocks
     * are silence for their own rows only.
     */
    private fun recurrencesAnswers(state: DiscreteUiState): DiscreteAnswers {
        val recurrence = recurrenceAnswers(state)
        if (recurrence.refusal != null) return recurrence

        val notation = DiscreteMath.parseNotation(state.infixText)
        if (notation is NotationParse.Refused) return refused(notation.message)
        val notationRows = (notation as? NotationParse.Ok)?.let { ok ->
            listOf(
                AnswerRow("Postfix", ok.postfix.joinToString(" ")),
                AnswerRow("Prefix", ok.prefix.joinToString(" ")),
            )
        }.orEmpty()

        return DiscreteAnswers(recurrence.rows + notationRows, null, null)
    }

    /**
     * Evaluates the entered recurrence after parse → domain → caps → counts. A
     * refused parse of any entered field refuses before blank-field silence (the
     * Sets arrangement); any blank required field withholds the recurrence rows.
     */
    private fun recurrenceAnswers(state: DiscreteUiState): DiscreteAnswers {
        var refusal: String? = null
        val order = state.recOrderText.wholeOrNull { if (refusal == null) refusal = it }
        val seeds = state.recSeedsText.decimalListOrNull("Seeds") { if (refusal == null) refusal = it }
        val coeffs = state.recCoeffsText.decimalListOrNull("Coefficients") { if (refusal == null) refusal = it }
        val n = state.recNText.wholeOrNull { if (refusal == null) refusal = it }
        refusal?.let { return refused(it) }
        if (order == null || seeds == null || coeffs == null || n == null) {
            return DiscreteAnswers(emptyList(), null, null)
        }
        if (order < BigInteger.ONE) return refused(DISCRETE_ORDER_MIN_REFUSAL)
        if (n.signum() < 0) return refused(DISCRETE_N_MIN_REFUSAL)
        if (order > BigInteger.TEN) return refused(DISCRETE_ORDER_CAP_REFUSAL)
        if (n > BigInteger.valueOf(1000)) return refused(DISCRETE_N_CAP_REFUSAL)

        val orderInt = order.toInt()
        if (seeds.size != orderInt) {
            return refused("Expected $orderInt seeds but found ${seeds.size}")
        }
        if (coeffs.size != orderInt) {
            return refused("Expected $orderInt coefficients but found ${coeffs.size}")
        }
        val nInt = n.toInt()
        val value = DiscreteMath.evaluateRecurrence(seeds, coeffs, nInt)
        return DiscreteAnswers(listOf(AnswerRow("a($nInt)", plain(value))), null, null)
    }

    /**
     * The decimal list a seeds/coefficients field holds, or `null` while blank
     * (silence). Duplicates are kept — Fibonacci's `1, 1` coefficients are two
     * values, not one — so this never routes through the deduplicating set lists.
     * An empty element refuses naming the field; a non-decimal token refuses naming
     * the token as typed.
     */
    private fun String.decimalListOrNull(fieldName: String, onRefused: (String) -> Unit): List<BigDecimal>? {
        if (isBlank()) return null
        val values = ArrayList<BigDecimal>()
        for (raw in split(',')) {
            val token = raw.trim()
            if (token.isEmpty()) {
                onRefused("\"$fieldName\" has an empty element")
                return null
            }
            val value = try {
                BigDecimal(token)
            } catch (_: NumberFormatException) {
                onRefused("\"$token\" is not a decimal number")
                return null
            }
            values.add(value)
        }
        return values
    }
}
