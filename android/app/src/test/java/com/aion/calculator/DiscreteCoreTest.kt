package com.aion.calculator

import com.aion.calculator.core.AnswerRow
import com.aion.calculator.core.DiscreteAction
import com.aion.calculator.core.DiscreteCore
import com.aion.calculator.core.DiscreteField
import com.aion.calculator.core.DiscreteSection
import com.aion.calculator.core.DiscreteUiState
import com.aion.calculator.core.GraphEdge
import com.aion.calculator.core.ModularTool
import com.aion.calculator.core.ParsedGraph
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscreteCoreTest {

    private fun rowValue(rows: List<AnswerRow>, label: String): String =
        rows.firstOrNull { it.label == label }?.value
            ?: error("no row labelled $label in ${rows.map { it.label }}")

    private fun hasRow(rows: List<AnswerRow>, label: String): Boolean =
        rows.any { it.label == label }

    private fun logicState(expr: String, expr2: String = "") =
        DiscreteUiState(logicExprText = expr, logicExpr2Text = expr2)

    private fun setsState(a: String = "", b: String = "", u: String = "") =
        DiscreteUiState(section = DiscreteSection.SETS, setAText = a, setBText = b, setUText = u)

    private fun graphsState(
        vertices: String = "",
        edges: String = "",
        source: String = "",
        dest: String = "",
    ) = DiscreteUiState(
        section = DiscreteSection.GRAPHS,
        verticesText = vertices,
        edgesText = edges,
        sourceText = source,
        destText = dest,
    )

    private fun modularState(
        tool: ModularTool = ModularTool.INVERSE,
        invA: String = "",
        invM: String = "",
        gcdA: String = "",
        gcdB: String = "",
        crtPairs: String = "",
        dlogG: String = "",
        dlogH: String = "",
        dlogP: String = "",
    ) = DiscreteUiState(
        section = DiscreteSection.MODULAR,
        modularTool = tool,
        invAText = invA,
        invMText = invM,
        gcdAText = gcdA,
        gcdBText = gcdB,
        crtPairsText = crtPairs,
        dlogGText = dlogG,
        dlogHText = dlogH,
        dlogPText = dlogP,
    )

    private fun recurrencesState(
        order: String = "",
        seeds: String = "",
        coeffs: String = "",
        n: String = "",
        infix: String = "",
    ) = DiscreteUiState(
        section = DiscreteSection.RECURRENCES,
        recOrderText = order,
        recSeedsText = seeds,
        recCoeffsText = coeffs,
        recNText = n,
        infixText = infix,
    )

    // -- Logic rows ------------------------------------------------------------------

    @Test
    fun `P or not P answers its verdict rows and assignment labels in order`() {
        // P=F: F ∨ T = T. P=T: T ∨ F = T. Tautology over 1 variable, 2 rows.
        val result = DiscreteCore.answers(logicState("P ∨ ¬P"))
        assertNull(result.refusal)
        assertNull(result.graph)
        assertEquals(
            listOf(
                AnswerRow("Verdict", "tautology"),
                AnswerRow("Variables", "1"),
                AnswerRow("Rows", "2"),
                AnswerRow("P = F", "T"),
                AnswerRow("P = T", "T"),
            ),
            result.rows,
        )
    }

    @Test
    fun `P and not P is a contradiction and P or Q is contingent`() {
        val contradiction = DiscreteCore.answers(logicState("P ∧ ¬P"))
        assertEquals("contradiction", rowValue(contradiction.rows, "Verdict"))
        assertEquals("F", rowValue(contradiction.rows, "P = F"))
        assertEquals("F", rowValue(contradiction.rows, "P = T"))

        // P∨Q: (F,F) F, (F,T) T, (T,F) T, (T,T) T — neither all true nor all false.
        val contingent = DiscreteCore.answers(logicState("P ∨ Q"))
        assertEquals("contingent", rowValue(contingent.rows, "Verdict"))
        assertEquals("2", rowValue(contingent.rows, "Variables"))
        assertEquals("4", rowValue(contingent.rows, "Rows"))
        assertEquals("F", rowValue(contingent.rows, "P = F, Q = F"))
        assertEquals("T", rowValue(contingent.rows, "P = F, Q = T"))
        assertEquals("T", rowValue(contingent.rows, "P = T, Q = F"))
        assertEquals("T", rowValue(contingent.rows, "P = T, Q = T"))
        // No comparison expression entered: no equivalence rows.
        assertTrue(!hasRow(contingent.rows, "Equivalent"))
        assertTrue(!hasRow(contingent.rows, "First differs at"))
    }

    @Test
    fun `the ASCII spellings answer through the core too`() {
        val result = DiscreteCore.answers(logicState("~P | P"))
        assertEquals("tautology", rowValue(result.rows, "Verdict"))
    }

    @Test
    fun `De Morgan expressions answer equivalent yes`() {
        // ¬(P∧Q) is F only at P=T, Q=T; ¬P∨¬Q is F only there too. Identical columns.
        val result = DiscreteCore.answers(logicState("¬(P ∧ Q)", "¬P ∨ ¬Q"))
        assertNull(result.refusal)
        assertEquals("contingent", rowValue(result.rows, "Verdict"))
        assertEquals("yes", rowValue(result.rows, "Equivalent"))
        assertTrue(!hasRow(result.rows, "First differs at"))
    }

    @Test
    fun `P or Q against P and Q answers no with the first differing row pinned`() {
        // (F,F): F vs F same. (F,T): P∨Q = T, P∧Q = F — the first difference.
        val result = DiscreteCore.answers(logicState("P ∨ Q", "P ∧ Q"))
        assertNull(result.refusal)
        assertEquals("no", rowValue(result.rows, "Equivalent"))
        assertEquals("P = F, Q = T (T vs F)", rowValue(result.rows, "First differs at"))
    }

    @Test
    fun `the comparison table enumerates the union of both expressions variables`() {
        // P against Q∨R: union [P,Q,R], 8 rows, P slowest. Main column is P itself.
        // First difference at (F,F,T): P = F while Q∨R = T.
        val result = DiscreteCore.answers(logicState("P", "Q ∨ R"))
        assertNull(result.refusal)
        assertEquals("3", rowValue(result.rows, "Variables"))
        assertEquals("8", rowValue(result.rows, "Rows"))
        assertEquals("F", rowValue(result.rows, "P = F, Q = F, R = F"))
        assertEquals("T", rowValue(result.rows, "P = T, Q = F, R = F"))
        assertEquals("T", rowValue(result.rows, "P = T, Q = T, R = T"))
        assertEquals("no", rowValue(result.rows, "Equivalent"))
        assertEquals("P = F, Q = F, R = T (F vs T)", rowValue(result.rows, "First differs at"))
    }

    @Test
    fun `seven variables across the union refuse before any row computes`() {
        // Each side alone is within the cap; the union A..G is seven letters.
        val result = DiscreteCore.answers(logicState("A ∨ B ∨ C ∨ D", "E ∨ F ∨ G"))
        assertEquals("At most 6 different letters are allowed", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `a refused main expression refuses the section in one sentence`() {
        val result = DiscreteCore.answers(logicState("(P ∨ Q"))
        assertEquals("Parentheses are unbalanced", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `a refused comparison expression refuses naming its symbol`() {
        val result = DiscreteCore.answers(logicState("P", "Q ⊕ R"))
        assertEquals("\"⊕\" is not a logic symbol", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `blank logic everywhere is silence`() {
        val result = DiscreteCore.answers(DiscreteUiState())
        assertTrue(result.rows.isEmpty())
        assertNull(result.refusal)
        assertNull(result.graph)
    }

    // -- Sets rows -------------------------------------------------------------------

    @Test
    fun `sets rows for A 1 2 3 B 3 4 U 1 to 5, every list by hand`() {
        val result = DiscreteCore.answers(
            setsState(a = "{1, 2, 3}", b = "{3, 4}", u = "{1, 2, 3, 4, 5}"),
        )
        assertNull(result.refusal)
        assertNull(result.graph)
        assertEquals(
            listOf(
                AnswerRow("|A|", "3"),
                AnswerRow("|B|", "2"),
                AnswerRow("A ∪ B", "{1, 2, 3, 4}"),
                AnswerRow("A ∩ B", "{3}"),
                AnswerRow("A \\ B", "{1, 2}"),
                AnswerRow("B \\ A", "{4}"),
                AnswerRow("A △ B", "{1, 2, 4}"),
                AnswerRow("A′", "{4, 5}"),
                AnswerRow("B′", "{1, 2, 5}"),
                AnswerRow("A × B", "{(1, 3), (1, 4), (2, 3), (2, 4), (3, 3), (3, 4)}"),
                AnswerRow("P(A)", "{{}, {1}, {2}, {1, 2}, {3}, {1, 3}, {2, 3}, {1, 2, 3}}"),
                AnswerRow("P(B)", "{{}, {3}, {4}, {3, 4}}"),
            ),
            result.rows,
        )
    }

    @Test
    fun `A entered and B blank is silence while B entered empty answers`() {
        val silence = DiscreteCore.answers(setsState(a = "{1, 2}"))
        assertTrue(silence.rows.isEmpty())
        assertNull(silence.refusal)

        val silenceOtherWay = DiscreteCore.answers(setsState(b = "{1, 2}"))
        assertTrue(silenceOtherWay.rows.isEmpty())
        assertNull(silenceOtherWay.refusal)

        // B = {} is the entered-empty set, not blank: every row answers.
        val result = DiscreteCore.answers(setsState(a = "{1, 2}", b = "{}"))
        assertNull(result.refusal)
        assertEquals("0", rowValue(result.rows, "|B|"))
        assertEquals("{1, 2}", rowValue(result.rows, "A ∪ B"))
        assertEquals("{}", rowValue(result.rows, "A ∩ B"))
        assertEquals("{1, 2}", rowValue(result.rows, "A \\ B"))
        assertEquals("{}", rowValue(result.rows, "B \\ A"))
        assertEquals("{1, 2}", rowValue(result.rows, "A △ B"))
        assertEquals("{}", rowValue(result.rows, "A × B"))
        assertEquals("{{}, {1}, {2}, {1, 2}}", rowValue(result.rows, "P(A)"))
        assertEquals("{{}}", rowValue(result.rows, "P(B)"))
    }

    @Test
    fun `blank U refuses only the complement rows, every other row answers`() {
        val result = DiscreteCore.answers(setsState(a = "{1, 2}", b = "{2, 3}"))
        assertNull(result.refusal)
        assertEquals("no universal set (U) entered", rowValue(result.rows, "A′"))
        assertEquals("no universal set (U) entered", rowValue(result.rows, "B′"))
        assertEquals("{1, 2, 3}", rowValue(result.rows, "A ∪ B"))
    }

    @Test
    fun `a set outside U refuses only its own complement row`() {
        // U = {1,2}: A = {1,3} is not a subset; B = {2} is, and B′ = {1} answers.
        val result = DiscreteCore.answers(setsState(a = "{1, 3}", b = "{2}", u = "{1, 2}"))
        assertNull(result.refusal)
        assertEquals("not a subset of U", rowValue(result.rows, "A′"))
        assertEquals("{1}", rowValue(result.rows, "B′"))
        assertEquals("{1, 3, 2}", rowValue(result.rows, "A ∪ B"))
    }

    @Test
    fun `an entered empty U is not a blank U`() {
        // A = B = U = {}: both sets are subsets of the empty universe, complements {}.
        val result = DiscreteCore.answers(setsState(a = "{}", b = "{}", u = "{}"))
        assertNull(result.refusal)
        assertEquals("{}", rowValue(result.rows, "A′"))
        assertEquals("{}", rowValue(result.rows, "B′"))
    }

    @Test
    fun `a power set of six answers and of seven refuses as its own row`() {
        val six = DiscreteCore.answers(setsState(a = "{1, 2, 3, 4, 5, 6}", b = "{1}"))
        assertNull(six.refusal)
        val powerA = rowValue(six.rows, "P(A)")
        assertTrue(powerA.startsWith("{{}, {1}, {2}, {1, 2},"))
        assertTrue(powerA.endsWith("{1, 2, 3, 4, 5, 6}}"))

        val seven = DiscreteCore.answers(setsState(a = "{1, 2, 3, 4, 5, 6, 7}", b = "{1}"))
        assertNull(seven.refusal)
        assertEquals("P(A) needs |A| at most 6", rowValue(seven.rows, "P(A)"))
        // Every other row still answers.
        assertEquals("7", rowValue(seven.rows, "|A|"))
        assertEquals("{{}, {1}}", rowValue(seven.rows, "P(B)"))

        val sevenB = DiscreteCore.answers(setsState(a = "{1}", b = "{1, 2, 3, 4, 5, 6, 7}"))
        assertEquals("P(B) needs |B| at most 6", rowValue(sevenB.rows, "P(B)"))
    }

    @Test
    fun `the Cartesian boundary of sixteen by sixteen still answers`() {
        // 16 × 16 = 256 pairs is exactly at the cap, so the row answers in full.
        val sixteen = (1..16).joinToString(", ")
        val result = DiscreteCore.answers(setsState(a = "{$sixteen}", b = "{$sixteen}"))
        assertNull(result.refusal)
        val cartesian = rowValue(result.rows, "A × B")
        assertTrue(cartesian.startsWith("{(1, 1), (1, 2),"))
        assertTrue(cartesian.endsWith("(16, 16)}"))
    }

    @Test
    fun `an empty element refuses the sets section naming the field`() {
        val result = DiscreteCore.answers(setsState(a = "1,,2", b = "{3}"))
        assertEquals("\"Set A\" has an empty element", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `a malformed universal set refuses the sets section naming the field`() {
        val result = DiscreteCore.answers(setsState(a = "{1}", b = "{2}", u = "1,,2"))
        assertEquals("\"Set U\" has an empty element", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `blank sets everywhere is silence`() {
        val result = DiscreteCore.answers(setsState())
        assertTrue(result.rows.isEmpty())
        assertNull(result.refusal)
        assertNull(result.graph)
    }

    // -- State and dispatch ------------------------------------------------------------

    @Test
    fun `reduce sets each field text and the focus, section and tool selections`() {
        var state = DiscreteUiState()
        state = DiscreteCore.reduce(state, DiscreteAction.SetText(DiscreteField.LOGIC_EXPR, "P ∨ Q"))
        assertEquals("P ∨ Q", state.logicExprText)
        state = DiscreteCore.reduce(state, DiscreteAction.SetText(DiscreteField.SET_U, "{1, 2}"))
        assertEquals("{1, 2}", state.setUText)
        state = DiscreteCore.reduce(state, DiscreteAction.SetText(DiscreteField.DLOG_P, "13"))
        assertEquals("13", state.dlogPText)
        state = DiscreteCore.reduce(state, DiscreteAction.SetText(DiscreteField.REC_N, "10"))
        assertEquals("10", state.recNText)
        state = DiscreteCore.reduce(state, DiscreteAction.SetText(DiscreteField.INFIX, "2 + 3"))
        assertEquals("2 + 3", state.infixText)
        state = DiscreteCore.reduce(state, DiscreteAction.FocusField(DiscreteField.INFIX))
        assertEquals(DiscreteField.INFIX, state.focused)
        state = DiscreteCore.reduce(state, DiscreteAction.SetSection(DiscreteSection.MODULAR))
        assertEquals(DiscreteSection.MODULAR, state.section)
        state = DiscreteCore.reduce(state, DiscreteAction.SetModularTool(ModularTool.CRT))
        assertEquals(ModularTool.CRT, state.modularTool)
    }

    // -- Graphs rows -------------------------------------------------------------------

    @Test
    fun `the weighted triangle plus isolate answers every graph row and carries the graph`() {
        // A-B:2, B-C:3, A-C:10: the 2+3 route beats the direct 10. D is isolated,
        // so the graph is disconnected and the tree rows refuse as one row.
        val result = DiscreteCore.answers(
            graphsState("A, B, C, D", "A-B:2, B-C:3, A-C:10", source = "A", dest = "C"),
        )
        assertNull(result.refusal)
        assertEquals(
            ParsedGraph(
                listOf("A", "B", "C", "D"),
                listOf(
                    GraphEdge("A", "B", BigDecimal("2")),
                    GraphEdge("B", "C", BigDecimal("3")),
                    GraphEdge("A", "C", BigDecimal("10")),
                ),
            ),
            result.graph,
        )
        assertEquals(
            listOf(
                AnswerRow("Vertices", "4"),
                AnswerRow("Edges", "3"),
                AnswerRow("Degree sequence", "A: 2, B: 2, C: 2, D: 0"),
                AnswerRow("Component 1", "{A, B, C}"),
                AnswerRow("Component 2", "{D}"),
                AnswerRow("Bipartite", "no"),
                AnswerRow("Shortest path", "A → B → C"),
                AnswerRow("Distance", "5"),
                AnswerRow("Minimum spanning tree", "The graph is disconnected, so no spanning tree exists"),
            ),
            result.rows,
        )
    }

    @Test
    fun `the connected weighted square answers its minimum spanning tree by hand`() {
        // Kruskal by hand: 1 (A-B), 2 (B-C), 3 (C-D) connect all four for 6;
        // the 4-cycle closer (4) and the diagonal (10) are dropped.
        val result = DiscreteCore.answers(
            graphsState("A, B, C, D", "A-B:1, B-C:2, C-D:3, D-A:4, A-C:10"),
        )
        assertNull(result.refusal)
        assertEquals("A: 3, B: 2, C: 3, D: 2", rowValue(result.rows, "Degree sequence"))
        assertEquals("{A, B, C, D}", rowValue(result.rows, "Component 1"))
        assertEquals("no", rowValue(result.rows, "Bipartite"))
        assertEquals("A-B, B-C:2, C-D:3", rowValue(result.rows, "Minimum spanning tree"))
        assertEquals("6", rowValue(result.rows, "MST weight"))
        assertTrue(!hasRow(result.rows, "Shortest path"))
    }

    @Test
    fun `an unreachable destination answers none with no distance row`() {
        val result = DiscreteCore.answers(
            graphsState("A, B, C, D", "A-B, C-D", source = "A", dest = "D"),
        )
        assertNull(result.refusal)
        assertEquals("none — \"D\" is unreachable from \"A\"", rowValue(result.rows, "Shortest path"))
        assertTrue(!hasRow(result.rows, "Distance"))
        // Every other answer remains.
        assertEquals("A: 1, B: 1, C: 1, D: 1", rowValue(result.rows, "Degree sequence"))
        assertEquals("{A, B}", rowValue(result.rows, "Component 1"))
        assertEquals("{C, D}", rowValue(result.rows, "Component 2"))
        assertEquals("yes", rowValue(result.rows, "Bipartite"))
        assertEquals(
            "The graph is disconnected, so no spanning tree exists",
            rowValue(result.rows, "Minimum spanning tree"),
        )
        assertTrue(!hasRow(result.rows, "MST weight"))
    }

    @Test
    fun `an undeclared endpoint states its reason and keeps every other row`() {
        val destResult = DiscreteCore.answers(
            graphsState("A, B", "A-B", source = "A", dest = "X"),
        )
        assertNull(destResult.refusal)
        assertEquals("none — \"X\" is not a declared vertex", rowValue(destResult.rows, "Shortest path"))
        assertTrue(!hasRow(destResult.rows, "Distance"))
        assertEquals("A: 1, B: 1", rowValue(destResult.rows, "Degree sequence"))
        assertEquals("A-B", rowValue(destResult.rows, "Minimum spanning tree"))
        assertEquals("1", rowValue(destResult.rows, "MST weight"))

        val sourceResult = DiscreteCore.answers(
            graphsState("A, B", "A-B", source = "Y", dest = "A"),
        )
        assertEquals("none — \"Y\" is not a declared vertex", rowValue(sourceResult.rows, "Shortest path"))
        assertTrue(!hasRow(sourceResult.rows, "Distance"))
    }

    @Test
    fun `an edgeless graph answers with singletons and a disconnected tree refusal`() {
        val result = DiscreteCore.answers(graphsState("A, B, C", ""))
        assertNull(result.refusal)
        assertEquals(ParsedGraph(listOf("A", "B", "C"), emptyList()), result.graph)
        assertEquals(
            listOf(
                AnswerRow("Vertices", "3"),
                AnswerRow("Edges", "0"),
                AnswerRow("Degree sequence", "A: 0, B: 0, C: 0"),
                AnswerRow("Component 1", "{A}"),
                AnswerRow("Component 2", "{B}"),
                AnswerRow("Component 3", "{C}"),
                AnswerRow("Bipartite", "yes"),
                AnswerRow("Minimum spanning tree", "The graph is disconnected, so no spanning tree exists"),
            ),
            result.rows,
        )
    }

    @Test
    fun `a refused graph refuses the section and blank vertices are silence`() {
        val refused = DiscreteCore.answers(graphsState("A, B", "A-X"))
        assertEquals("\"X\" is not a declared vertex", refused.refusal)
        assertTrue(refused.rows.isEmpty())
        assertNull(refused.graph)

        val silence = DiscreteCore.answers(graphsState("", "A-B"))
        assertTrue(silence.rows.isEmpty())
        assertNull(silence.refusal)
        assertNull(silence.graph)
    }

    // -- Modular rows ------------------------------------------------------------------

    @Test
    fun `the inverse of three mod eleven answers x and its check row`() {
        // 3·4 = 12 ≡ 1 (mod 11).
        val result = DiscreteCore.answers(modularState(invA = "3", invM = "11"))
        assertNull(result.refusal)
        assertEquals(
            listOf(AnswerRow("x", "4"), AnswerRow("a·x mod m", "1")),
            result.rows,
        )
    }

    @Test
    fun `a non coprime inverse refuses naming the gcd`() {
        // gcd(6, 9) = 3, so no x can satisfy 6x ≡ 1 (mod 9).
        val result = DiscreteCore.answers(modularState(invA = "6", invM = "9"))
        assertEquals("a and m are not coprime (gcd = 3), so no inverse exists", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `inverse scalar refusals name the text the domain and the cap`() {
        assertEquals(
            "\"1.5\" is not a whole number",
            DiscreteCore.answers(modularState(invA = "1.5", invM = "11")).refusal,
        )
        assertEquals(
            "m must be at least 2",
            DiscreteCore.answers(modularState(invA = "3", invM = "1")).refusal,
        )
        assertEquals(
            "a is capped at 10^18",
            DiscreteCore.answers(modularState(invA = "1000000000000000001", invM = "11")).refusal,
        )
    }

    @Test
    fun `extended gcd answers its coefficients and the evaluated identity`() {
        // 30·(-1) + 18·2 = -30 + 36 = 6 = gcd(30, 18).
        val result = DiscreteCore.answers(
            modularState(tool = ModularTool.EXTENDED_GCD, gcdA = "30", gcdB = "18"),
        )
        assertNull(result.refusal)
        assertEquals(
            listOf(
                AnswerRow("gcd", "6"),
                AnswerRow("x", "-1"),
                AnswerRow("y", "2"),
                AnswerRow("a·x + b·y", "6"),
            ),
            result.rows,
        )
    }

    @Test
    fun `both zero refuses the extended gcd`() {
        val result = DiscreteCore.answers(
            modularState(tool = ModularTool.EXTENDED_GCD, gcdA = "0", gcdB = "0"),
        )
        assertEquals("a and b cannot both be zero", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `crt answers the least residue and the combined modulus`() {
        // 23 ≡ 2 (mod 3), 3 (mod 5), 2 (mod 7); combined modulus 3·5·7 = 105.
        val result = DiscreteCore.answers(
            modularState(tool = ModularTool.CRT, crtPairs = "(2, 3), (3, 5), (2, 7)"),
        )
        assertNull(result.refusal)
        assertEquals(
            listOf(
                AnswerRow("x (least non-negative)", "23"),
                AnswerRow("combined modulus", "105"),
            ),
            result.rows,
        )
    }

    @Test
    fun `an inconsistent crt pair refuses naming both congruences`() {
        // x ≡ 1 (mod 4) is odd; x ≡ 2 (mod 6) is even — they disagree.
        val result = DiscreteCore.answers(
            modularState(tool = ModularTool.CRT, crtPairs = "(1, 4), (2, 6)"),
        )
        assertEquals(
            "Congruences (1 mod 4) and (2 mod 6) disagree — no solution exists",
            result.refusal,
        )
        assertTrue(result.rows.isEmpty())
        assertEquals(
            "m must be at least 2",
            DiscreteCore.answers(modularState(tool = ModularTool.CRT, crtPairs = "(1, 1)")).refusal,
        )
    }

    @Test
    fun `discrete log answers x and its check row`() {
        // 2³ = 8 (mod 13).
        val result = DiscreteCore.answers(
            modularState(tool = ModularTool.DISCRETE_LOG, dlogG = "2", dlogH = "8", dlogP = "13"),
        )
        assertNull(result.refusal)
        assertEquals(
            listOf(AnswerRow("x", "3"), AnswerRow("g^x mod p", "8")),
            result.rows,
        )
    }

    @Test
    fun `discrete log without a solution refuses in one sentence`() {
        // Powers of 2 mod 7 cycle 1, 2, 4 — 3 never occurs.
        val result = DiscreteCore.answers(
            modularState(tool = ModularTool.DISCRETE_LOG, dlogG = "2", dlogH = "3", dlogP = "7"),
        )
        assertEquals("No x satisfies g^x = h (mod p)", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `a discrete log modulus past 10 to the 12 refuses before any loop`() {
        val result = DiscreteCore.answers(
            modularState(
                tool = ModularTool.DISCRETE_LOG,
                dlogG = "2",
                dlogH = "8",
                dlogP = "1000000000001",
            ),
        )
        assertEquals("p is capped at 10^12", result.refusal)
        assertTrue(result.rows.isEmpty())
        assertEquals(
            "p must be at least 2",
            DiscreteCore.answers(
                modularState(tool = ModularTool.DISCRETE_LOG, dlogG = "2", dlogH = "8", dlogP = "1"),
            ).refusal,
        )
    }

    @Test
    fun `a blank scalar is silence for every modular sub tool`() {
        for (tool in ModularTool.values()) {
            val result = DiscreteCore.answers(modularState(tool = tool))
            assertTrue("$tool rows", result.rows.isEmpty())
            assertNull("$tool refusal", result.refusal)
        }
        // One blank partner withholds the answers too.
        val half = DiscreteCore.answers(modularState(invA = "3"))
        assertTrue(half.rows.isEmpty())
        assertNull(half.refusal)
        val halfLog = DiscreteCore.answers(
            modularState(tool = ModularTool.DISCRETE_LOG, dlogG = "2", dlogH = "8"),
        )
        assertTrue(halfLog.rows.isEmpty())
        assertNull(halfLog.refusal)
    }

    // -- Recurrences and notation rows -------------------------------------------------

    @Test
    fun `fibonacci a10 answers fifty five as its only row`() {
        // 0, 1, 1, 2, 3, 5, 8, 13, 21, 34, 55.
        val result = DiscreteCore.answers(
            recurrencesState(order = "2", seeds = "0, 1", coeffs = "1, 1", n = "10"),
        )
        assertNull(result.refusal)
        assertNull(result.graph)
        assertEquals(listOf(AnswerRow("a(10)", "55")), result.rows)
    }

    @Test
    fun `fibonacci a1000 renders all 209 digits with no exponent`() {
        val result = DiscreteCore.answers(
            recurrencesState(order = "2", seeds = "0, 1", coeffs = "1, 1", n = "1000"),
        )
        assertNull(result.refusal)
        val value = rowValue(result.rows, "a(1000)")
        assertEquals(209, value.length)
        assertTrue(!value.contains('E'))
        assertTrue(value.startsWith("43466557686937456435"))
    }

    @Test
    fun `count mismatches refuse stating expected and found`() {
        assertEquals(
            "Expected 2 seeds but found 1",
            DiscreteCore.answers(
                recurrencesState(order = "2", seeds = "0", coeffs = "1, 1", n = "10"),
            ).refusal,
        )
        assertEquals(
            "Expected 2 coefficients but found 1",
            DiscreteCore.answers(
                recurrencesState(order = "2", seeds = "0, 1", coeffs = "1", n = "10"),
            ).refusal,
        )
    }

    @Test
    fun `order and n refusals name their bounds`() {
        assertEquals(
            "Order must be at least 1",
            DiscreteCore.answers(
                recurrencesState(order = "0", seeds = "0", coeffs = "1", n = "0"),
            ).refusal,
        )
        assertEquals(
            "Order is capped at 10",
            DiscreteCore.answers(
                recurrencesState(
                    order = "11",
                    seeds = "0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0",
                    coeffs = "1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0",
                    n = "0",
                ),
            ).refusal,
        )
        assertEquals(
            "n is capped at 1000",
            DiscreteCore.answers(
                recurrencesState(order = "2", seeds = "0, 1", coeffs = "1, 1", n = "1001"),
            ).refusal,
        )
        assertEquals(
            "n must be at least 0",
            DiscreteCore.answers(
                recurrencesState(order = "2", seeds = "0, 1", coeffs = "1, 1", n = "-1"),
            ).refusal,
        )
    }

    @Test
    fun `notation answers its postfix and prefix rows`() {
        val result = DiscreteCore.answers(recurrencesState(infix = "2 + 3 * 4"))
        assertNull(result.refusal)
        assertEquals(
            listOf(
                AnswerRow("Postfix", "2 3 4 * +"),
                AnswerRow("Prefix", "+ 2 * 3 4"),
            ),
            result.rows,
        )
    }

    @Test
    fun `recurrence rows come first and notation rows append`() {
        val result = DiscreteCore.answers(
            recurrencesState(order = "2", seeds = "0, 1", coeffs = "1, 1", n = "10", infix = "-x + 1"),
        )
        assertNull(result.refusal)
        assertEquals(
            listOf(
                AnswerRow("a(10)", "55"),
                AnswerRow("Postfix", "0 x - 1 +"),
                AnswerRow("Prefix", "+ - 0 x 1"),
            ),
            result.rows,
        )
    }

    @Test
    fun `a refused notation replaces the whole recurrences card`() {
        val result = DiscreteCore.answers(
            recurrencesState(order = "2", seeds = "0, 1", coeffs = "1, 1", n = "10", infix = "foo(2)"),
        )
        assertEquals("\"foo\" is not a function", result.refusal)
        assertTrue(result.rows.isEmpty())
    }

    @Test
    fun `blank graphs modular and recurrences sections are silence`() {
        for (section in listOf(DiscreteSection.GRAPHS, DiscreteSection.MODULAR, DiscreteSection.RECURRENCES)) {
            val result = DiscreteCore.answers(DiscreteUiState(section = section))
            assertTrue("$section rows", result.rows.isEmpty())
            assertNull("$section refusal", result.refusal)
            assertNull("$section graph", result.graph)
        }
    }

    @Test
    fun `the default state is the Logic section focused on its main expression`() {
        val state = DiscreteUiState()
        assertEquals(DiscreteSection.LOGIC, state.section)
        assertEquals(ModularTool.INVERSE, state.modularTool)
        assertEquals(DiscreteField.LOGIC_EXPR, state.focused)
    }
}
