package com.aion.calculator

import com.aion.calculator.core.DiscreteMath
import com.aion.calculator.core.GraphEdge
import com.aion.calculator.core.GraphParse
import com.aion.calculator.core.IntegerPairParse
import com.aion.calculator.core.LogicExpr
import com.aion.calculator.core.LogicParse
import com.aion.calculator.core.NotationParse
import com.aion.calculator.core.ParsedGraph
import com.aion.calculator.core.TokenListParse
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.Value
import java.math.BigDecimal
import java.math.BigInteger
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscreteMathTest {

    private fun logicOk(text: String): LogicParse.Ok =
        DiscreteMath.parseLogic(text) as? LogicParse.Ok
            ?: error("expected Ok for \"$text\" but was ${DiscreteMath.parseLogic(text)}")

    private fun logicRefused(text: String): String =
        (DiscreteMath.parseLogic(text) as? LogicParse.Refused
            ?: error("expected Refused for \"$text\"")).message

    private fun tokenOk(text: String, fieldName: String = "A"): List<String> =
        (DiscreteMath.parseTokenList(text, fieldName) as? TokenListParse.Ok
            ?: error("expected Ok token list for \"$text\"")).values

    // -- Logic known values --------------------------------------------------------

    @Test
    fun `P or not P is a tautology over its two row table, pinned row by row`() {
        // P=F: F ∨ T = T. P=T: T ∨ F = T. Both rows true, so a tautology.
        val parse = logicOk("P ∨ ¬P")
        assertEquals(listOf('P'), parse.variables)
        val table = DiscreteMath.truthTable(parse.expr, parse.variables)
        assertEquals(
            listOf(
                mapOf('P' to false) to true,
                mapOf('P' to true) to true,
            ),
            table,
        )
        assertTrue(table.all { it.second })
    }

    @Test
    fun `P and not P is a contradiction`() {
        // P=F: F ∧ T = F. P=T: T ∧ F = F. Both rows false.
        val parse = logicOk("P ∧ ¬P")
        val table = DiscreteMath.truthTable(parse.expr, parse.variables)
        assertEquals(listOf(false, false), table.map { it.second })
    }

    @Test
    fun `implication is equivalent to not P or Q, a tautology`() {
        // P→Q and ¬P∨Q agree on all four rows:
        // (F,F): T,T  (F,T): T,T  (T,F): F,F  (T,T): T,T — so the iff column is all true.
        val parse = logicOk("(P → Q) ↔ (¬P ∨ Q)")
        assertEquals(listOf('P', 'Q'), parse.variables)
        val table = DiscreteMath.truthTable(parse.expr, parse.variables)
        assertEquals(4, table.size)
        assertTrue(table.all { it.second })
    }

    @Test
    fun `not binds tighter than and`() {
        // ¬P ∧ Q must parse as (¬P) ∧ Q, not ¬(P ∧ Q).
        val parse = logicOk("¬P ∧ Q")
        assertEquals(
            LogicExpr.And(LogicExpr.Not(LogicExpr.Var('P')), LogicExpr.Var('Q')),
            parse.expr,
        )
    }

    @Test
    fun `implication is right associative`() {
        // P→Q→R parses as P→(Q→R). At P=F, Q=T, R=F the right form gives
        // F→(T→F) = F→F = T, where the left form (P→Q)→R would give T→F = F.
        val parse = logicOk("P → Q → R")
        assertEquals(
            LogicExpr.Implies(
                LogicExpr.Var('P'),
                LogicExpr.Implies(LogicExpr.Var('Q'), LogicExpr.Var('R')),
            ),
            parse.expr,
        )
        val row = DiscreteMath.evaluateLogic(
            parse.expr,
            mapOf('P' to false, 'Q' to true, 'R' to false),
        )
        assertEquals(true, row)
    }

    @Test
    fun `first appearing variable varies slowest`() {
        // Q appears first in Q ∧ P, so Q is fixed while P flips:
        // (Q,P) = (F,F) F, (F,T) F, (T,F) F, (T,T) T.
        val parse = logicOk("Q ∧ P")
        assertEquals(listOf('Q', 'P'), parse.variables)
        val table = DiscreteMath.truthTable(parse.expr, parse.variables)
        assertEquals(
            listOf(
                mapOf('Q' to false, 'P' to false),
                mapOf('Q' to false, 'P' to true),
                mapOf('Q' to true, 'P' to false),
                mapOf('Q' to true, 'P' to true),
            ),
            table.map { it.first },
        )
        assertEquals(listOf(false, false, false, true), table.map { it.second })
    }

    @Test
    fun `union of the variables of P and Q or R keeps first appearance order`() {
        // Main P contributes [P]; the comparison adds Q then R: union [P, Q, R].
        val main = logicOk("P")
        val other = logicOk("Q ∨ R")
        assertEquals(listOf('P', 'Q', 'R'), (main.variables + other.variables).distinct())
    }

    @Test
    fun `the ASCII spellings parse beside the Unicode ones`() {
        // Precedence ¬ > ∧ > ∨ > → > ↔: ((~P & Q) | R) -> S <-> T.
        val parse = logicOk("~P & Q | R -> S <-> T")
        assertEquals(listOf('P', 'Q', 'R', 'S', 'T'), parse.variables)
        assertEquals(
            LogicExpr.Iff(
                LogicExpr.Implies(
                    LogicExpr.Or(
                        LogicExpr.And(LogicExpr.Not(LogicExpr.Var('P')), LogicExpr.Var('Q')),
                        LogicExpr.Var('R'),
                    ),
                    LogicExpr.Var('S'),
                ),
                LogicExpr.Var('T'),
            ),
            parse.expr,
        )
    }

    @Test
    fun `lowercase letters normalise to uppercase variables`() {
        val parse = logicOk("p ∨ ¬p")
        assertEquals(listOf('P'), parse.variables)
        assertEquals(
            LogicExpr.Or(LogicExpr.Var('P'), LogicExpr.Not(LogicExpr.Var('P'))),
            parse.expr,
        )
    }

    @Test
    fun `evaluateLogic answers one assignment directly`() {
        // P→Q is false only at P=T, Q=F.
        val expr = logicOk("P → Q").expr
        assertEquals(true, DiscreteMath.evaluateLogic(expr, mapOf('P' to false, 'Q' to false)))
        assertEquals(true, DiscreteMath.evaluateLogic(expr, mapOf('P' to false, 'Q' to true)))
        assertEquals(false, DiscreteMath.evaluateLogic(expr, mapOf('P' to true, 'Q' to false)))
        assertEquals(true, DiscreteMath.evaluateLogic(expr, mapOf('P' to true, 'Q' to true)))
    }

    @Test
    fun `blank logic input is silence, not a refusal`() {
        assertEquals(LogicParse.Blank, DiscreteMath.parseLogic(""))
        assertEquals(LogicParse.Blank, DiscreteMath.parseLogic("   "))
    }

    // -- Logic caps and refusals ---------------------------------------------------

    @Test
    fun `one hundred and one symbols refuse at the token cap`() {
        // P followed by 50 copies of "&P" is 101 tokens (51 letters, 50 operators).
        val text = "P" + "&P".repeat(50)
        assertEquals(
            "At most 100 symbols are allowed in an expression",
            logicRefused(text),
        )
    }

    @Test
    fun `deep nesting refuses at the depth cap instead of overflowing`() {
        // 51 nested ¬( groups: the parser must refuse, never overflow the stack.
        val text = "¬(".repeat(51) + "P" + ")".repeat(51)
        assertEquals(
            "Expressions nest at most 50 levels deep",
            logicRefused(text),
        )
    }

    @Test
    fun `fifty negations still answer at the depth boundary`() {
        // 50 nested ¬ around P: exactly at the cap, and ¬ applied 50 times is P.
        val parse = logicOk("¬".repeat(50) + "P")
        val table = DiscreteMath.truthTable(parse.expr, parse.variables)
        assertEquals(listOf(false, true), table.map { it.second })
    }

    @Test
    fun `seven different letters refuse at the variable cap`() {
        assertEquals(
            "At most 6 different letters are allowed",
            logicRefused("A ∨ B ∨ C ∨ D ∨ E ∨ F ∨ G"),
        )
    }

    @Test
    fun `an unknown symbol refuses naming the symbol`() {
        assertEquals(
            "\"⊕\" is not a logic symbol",
            logicRefused("P ⊕ Q"),
        )
        assertEquals(
            "\"\$\" is not a logic symbol",
            logicRefused("P \$ Q"),
        )
    }

    @Test
    fun `unbalanced parentheses refuse in one sentence`() {
        assertEquals("Parentheses are unbalanced", logicRefused("(P ∨ Q"))
        assertEquals("Parentheses are unbalanced", logicRefused("P ∨ Q)"))
        assertEquals("Parentheses are unbalanced", logicRefused("((P ∨ Q)"))
    }

    @Test
    fun `an operator missing its operand refuses in one sentence`() {
        assertEquals("An operator is missing its operand", logicRefused("P ∧"))
        assertEquals("An operator is missing its operand", logicRefused("∧ P"))
        assertEquals("An operator is missing its operand", logicRefused("P ∧ ∨ Q"))
        assertEquals("An operator is missing its operand", logicRefused("¬"))
    }

    @Test
    fun `a multi letter token refuses naming the token, use single letters`() {
        assertEquals(
            "\"Px\" is not a proposition — use single letters",
            logicRefused("Px ∨ Q"),
        )
        assertEquals(
            "\"P1\" is not a proposition — use single letters",
            logicRefused("P1 ∨ Q"),
        )
    }

    // -- Sets known values ---------------------------------------------------------

    @Test
    fun `every set operation on A 1 2 3 and B 3 4 by hand`() {
        val a = tokenOk("{1, 2, 3}")
        val b = tokenOk("{3, 4}")
        val u = listOf("1", "2", "3", "4", "5")
        // Union keeps A then the new element of B; intersection is the shared 3.
        assertEquals(listOf("1", "2", "3", "4"), DiscreteMath.setUnion(a, b))
        assertEquals(listOf("3"), DiscreteMath.setIntersect(a, b))
        assertEquals(listOf("1", "2"), DiscreteMath.setDifference(a, b))
        assertEquals(listOf("4"), DiscreteMath.setDifference(b, a))
        // Symmetric difference: (A\B) then (B\A).
        assertEquals(listOf("1", "2", "4"), DiscreteMath.setSymmetricDifference(a, b))
        // Complements against U = 1..5.
        assertEquals(listOf("4", "5"), DiscreteMath.setComplement(u, a))
        assertEquals(listOf("1", "2", "5"), DiscreteMath.setComplement(u, b))
        assertEquals(
            listOf("1" to "3", "1" to "4", "2" to "3", "2" to "4", "3" to "3", "3" to "4"),
            DiscreteMath.cartesianProduct(a, b),
        )
        // Bitmask order 0..7 over [1,2,3]: bit i keeps element i.
        assertEquals(
            listOf(
                emptyList(),
                listOf("1"),
                listOf("2"),
                listOf("1", "2"),
                listOf("3"),
                listOf("1", "3"),
                listOf("2", "3"),
                listOf("1", "2", "3"),
            ),
            DiscreteMath.powerSet(a),
        )
    }

    @Test
    fun `power set of a two element set in bitmask order`() {
        assertEquals(
            listOf(
                emptyList(),
                listOf("1"),
                listOf("2"),
                listOf("1", "2"),
            ),
            DiscreteMath.powerSet(listOf("1", "2")),
        )
    }

    @Test
    fun `repeated elements dedupe at first occurrence`() {
        assertEquals(listOf("1", "2"), tokenOk("{1, 1, 2}"))
        assertEquals(listOf("2", "1"), tokenOk("2, 1, 2, 1"))
    }

    @Test
    fun `entered empty braces answer the empty set while blank is silence`() {
        assertEquals(TokenListParse.Ok(emptyList()), DiscreteMath.parseTokenList("{}", "A"))
        assertEquals(TokenListParse.Ok(emptyList()), DiscreteMath.parseTokenList("{ }", "A"))
        assertEquals(TokenListParse.Blank, DiscreteMath.parseTokenList("", "A"))
        assertEquals(TokenListParse.Blank, DiscreteMath.parseTokenList("   ", "A"))
    }

    @Test
    fun `an empty element refuses naming the field`() {
        assertEquals(
            TokenListParse.Refused("\"Set A\" has an empty element"),
            DiscreteMath.parseTokenList(",,", "Set A"),
        )
        assertEquals(
            TokenListParse.Refused("\"B\" has an empty element"),
            DiscreteMath.parseTokenList("1,,2", "B"),
        )
        assertEquals(
            TokenListParse.Refused("\"A\" has an empty element"),
            DiscreteMath.parseTokenList("1, 2,", "A"),
        )
    }

    @Test
    fun `complement of a set outside the universal set is null`() {
        assertNull(DiscreteMath.setComplement(listOf("1", "2"), listOf("2", "3")))
        assertEquals(
            listOf("1"),
            DiscreteMath.setComplement(listOf("1", "2"), listOf("2")),
        )
    }

    @Test
    fun `more than sixteen distinct elements refuse at the set cap`() {
        val seventeen = (1..17).joinToString(", ")
        assertEquals(
            TokenListParse.Refused("At most 16 elements are allowed in a set"),
            DiscreteMath.parseTokenList(seventeen, "A"),
        )
    }

    @Test
    fun `the set cap counts after deduplication`() {
        // 17 typed tokens but only 16 distinct: the cap bounds the set, not the typing.
        val text = (1..16).joinToString(", ") + ", 1"
        assertEquals((1..16).map { it.toString() }, tokenOk(text))
    }

    @Test
    fun `braces are optional and tokens are trimmed`() {
        assertEquals(listOf("1", "2", "3"), tokenOk("1, 2, 3"))
        assertEquals(listOf("a", "b"), tokenOk("{ a , b }"))
        assertEquals(listOf("x y", "z"), tokenOk("{x y, z}"))
    }

    // -- Graphs --------------------------------------------------------------------

    private fun graphOk(vertices: String, edges: String): ParsedGraph =
        (DiscreteMath.parseGraph(vertices, edges) as? GraphParse.Ok
            ?: error("expected Ok graph for ($vertices; $edges) but was ${DiscreteMath.parseGraph(vertices, edges)}")).graph

    private fun graphRefused(vertices: String, edges: String): String =
        (DiscreteMath.parseGraph(vertices, edges) as? GraphParse.Refused
            ?: error("expected Refused graph for ($vertices; $edges)")).message

    private fun assertDecimal(expected: String, actual: BigDecimal) {
        assertEquals("expected $expected but was $actual", 0, BigDecimal(expected).compareTo(actual))
    }

    @Test
    fun `the four cycle has all degrees two one component and is bipartite`() {
        // A-B-C-D-A: every vertex touches two edges; one ring; colours A,C / B,D.
        val graph = graphOk("A, B, C, D", "A-B, B-C, C-D, D-A")
        assertEquals(listOf("A" to 2, "B" to 2, "C" to 2, "D" to 2), DiscreteMath.degrees(graph))
        assertEquals(listOf(listOf("A", "B", "C", "D")), DiscreteMath.components(graph))
        assertTrue(DiscreteMath.isBipartite(graph))
    }

    @Test
    fun `the triangle is not bipartite`() {
        // A-B-C-A needs a third colour around the odd cycle.
        val graph = graphOk("A, B, C", "A-B, B-C, C-A")
        assertEquals(listOf("A" to 2, "B" to 2, "C" to 2), DiscreteMath.degrees(graph))
        assertEquals(listOf(listOf("A", "B", "C")), DiscreteMath.components(graph))
        assertFalse(DiscreteMath.isBipartite(graph))
    }

    @Test
    fun `a two component graph lists each component in entered order`() {
        val graph = graphOk("A, B, C, D", "A-B, C-D")
        assertEquals(listOf(listOf("A", "B"), listOf("C", "D")), DiscreteMath.components(graph))
        assertTrue(DiscreteMath.isBipartite(graph))
    }

    @Test
    fun `dijkstra takes the two plus three route over the direct ten`() {
        // A→C direct costs 10; A→B→C costs 2+3 = 5 (D is isolated here).
        val graph = graphOk("A, B, C, D", "A-B:2, B-C:3, A-C:10")
        val path = DiscreteMath.dijkstra(graph, "A", "C")
        assertEquals(listOf("A", "B", "C"), path?.vertices)
        assertDecimal("5", path!!.distance)
        assertNull(DiscreteMath.dijkstra(graph, "A", "D"))
        val home = DiscreteMath.dijkstra(graph, "A", "A")
        assertEquals(listOf("A"), home?.vertices)
        assertDecimal("0", home!!.distance)
    }

    @Test
    fun `the minimum spanning tree of the weighted square is the three lightest edges`() {
        // Square 1+2+3+4 plus diagonal 10: Kruskal keeps weights 1, 2, 3 (total 6)
        // and drops the 4-cycle closer (4) and the diagonal (10).
        val graph = graphOk("A, B, C, D", "A-B:1, B-C:2, C-D:3, D-A:4, A-C:10")
        val tree = DiscreteMath.minimumSpanningTree(graph)
        assertEquals(
            listOf(
                GraphEdge("A", "B", BigDecimal("1")),
                GraphEdge("B", "C", BigDecimal("2")),
                GraphEdge("C", "D", BigDecimal("3")),
            ),
            tree?.edges,
        )
        assertDecimal("6", tree!!.totalWeight)
        // Property: removing any tree edge, every non-tree edge crossing the cut
        // weighs at least the removed edge (else swapping would lighten the tree).
        val treeEdges = tree.edges.toSet()
        for (removed in tree.edges) {
            val cut = DiscreteMath.components(
                ParsedGraph(graph.vertices, tree.edges.filter { it != removed }),
            )
            assertEquals(2, cut.size)
            val side = cut[0].toSet()
            for (edge in graph.edges.filter { it !in treeEdges }) {
                val crosses = (edge.from in side) != (edge.to in side)
                if (crosses) {
                    assertTrue(
                        "crossing ${edge.from}-${edge.to} (${edge.weight}) < removed $removed",
                        edge.weight >= removed.weight,
                    )
                }
            }
        }
    }

    @Test
    fun `a disconnected graph has no spanning tree and a single vertex has the empty tree`() {
        assertNull(DiscreteMath.minimumSpanningTree(graphOk("A, B, C, D", "A-B, C-D")))
        val single = DiscreteMath.minimumSpanningTree(graphOk("A", ""))
        assertEquals(emptyList<GraphEdge>(), single?.edges)
        assertDecimal("0", single!!.totalWeight)
    }

    @Test
    fun `duplicate edges dedupe when identical and refuse when weights differ`() {
        val deduped = graphOk("A, B", "A-B:2, B-A:2, A-B:2")
        assertEquals(listOf(GraphEdge("A", "B", BigDecimal("2"))), deduped.edges)
        assertEquals(
            "\"A-B:3\" is entered twice with different weights",
            graphRefused("A, B", "A-B:2, A-B:3"),
        )
        assertEquals(
            "\"B-A:3\" is entered twice with different weights",
            graphRefused("A, B", "A-B:2, B-A:3"),
        )
    }

    @Test
    fun `self loops undeclared endpoints bad weights and malformed edges refuse naming the token`() {
        assertEquals("\"A-A\" is a self-loop", graphRefused("A, B", "A-A"))
        assertEquals("\"X\" is not a declared vertex", graphRefused("A, B", "A-X"))
        assertEquals("\"X\" is not a declared vertex", graphRefused("A, B", "X-A"))
        assertEquals(
            "\"A-B:0\" has a weight that is not a positive number",
            graphRefused("A, B", "A-B:0"),
        )
        assertEquals(
            "\"A-B:-1\" has a weight that is not a positive number",
            graphRefused("A, B", "A-B:-1"),
        )
        assertEquals(
            "\"A-B:x\" has a weight that is not a positive number",
            graphRefused("A, B", "A-B:x"),
        )
        assertEquals(
            "\"AB\" is not an edge (use A-B or A-B:weight)",
            graphRefused("A, B", "AB"),
        )
        assertEquals(
            "\"A-B-C\" is not an edge (use A-B or A-B:weight)",
            graphRefused("A, B, C", "A-B-C"),
        )
        assertEquals(
            "\"A-B\" cannot be a vertex name",
            graphRefused("A-B, C", ""),
        )
    }

    @Test
    fun `a vertices only graph is edgeless and blank vertices are silence`() {
        assertEquals(GraphParse.Blank, DiscreteMath.parseGraph("", "A-B"))
        val graph = graphOk("A, B", "")
        assertEquals(emptyList<GraphEdge>(), graph.edges)
        assertEquals(listOf("A" to 0, "B" to 0), DiscreteMath.degrees(graph))
        assertEquals(listOf(listOf("A"), listOf("B")), DiscreteMath.components(graph))
    }

    @Test
    fun `vertex and edge caps count after deduplication`() {
        // 24 distinct vertices answer (past the 16-element set cap); 25 refuse.
        val twentyFour = (1..24).joinToString(", ") { "V$it" }
        assertEquals(24, graphOk(twentyFour, "").vertices.size)
        val twentyFive = (1..25).joinToString(", ") { "V$it" }
        assertEquals("At most 24 vertices are allowed", graphRefused(twentyFive, ""))
        // 25 copies of one vertex dedupe to a single vertex and answer.
        assertEquals(listOf("A"), graphOk("A, ".repeat(24) + "A", "").vertices)
        // 101 copies of one edge dedupe to one edge; 101 distinct edges refuse.
        assertEquals(1, graphOk("A, B", "A-B, ".repeat(100) + "A-B").edges.size)
        val fifteen = (1..15).joinToString(", ") { "V$it" }
        val distinctEdges = mutableListOf<String>()
        for (i in 1..15) for (j in i + 1..15) distinctEdges += "V$i-V$j"
        assertEquals(
            "At most 100 edges are allowed",
            graphRefused(fifteen, distinctEdges.take(101).joinToString(", ")),
        )
    }

    // -- Layout --------------------------------------------------------------------

    private fun assertPointNear(expected: Pair<Double, Double>, actual: Pair<Double, Double>) {
        assertTrue("x: expected $expected but was $actual", abs(actual.first - expected.first) < 1e-9)
        assertTrue("y: expected $expected but was $actual", abs(actual.second - expected.second) < 1e-9)
    }

    @Test
    fun `circlePositions pins the degenerate layouts and the cardinal order`() {
        assertEquals(emptyList<Pair<Double, Double>>(), DiscreteMath.circlePositions(0))
        assertEquals(listOf(0.0 to 0.0), DiscreteMath.circlePositions(1))
        // Starting at −90° then every 90° for four points: bottom, right, top, left.
        val four = DiscreteMath.circlePositions(4)
        assertPointNear(0.0 to -1.0, four[0])
        assertPointNear(1.0 to 0.0, four[1])
        assertPointNear(0.0 to 1.0, four[2])
        assertPointNear(-1.0 to 0.0, four[3])
    }

    @Test
    fun `the spring layout settles the four cycle across its centroid inside the unit disc`() {
        val graph = graphOk("A, B, C, D", "A-B, B-C, C-D, D-A")
        val positions = DiscreteMath.layoutPositions(graph)
        assertEquals(4, positions.size)
        val centroidX = positions.map { it.first }.average()
        val centroidY = positions.map { it.second }.average()
        fun centred(index: Int) = (positions[index].first - centroidX) to (positions[index].second - centroidY)
        // Opposite vertices of the cycle land on opposite sides of the centroid.
        val (ax, ay) = centred(0)
        val (cx, cy) = centred(2)
        assertTrue("A·C dot product must be negative", ax * cx + ay * cy < 0)
        val (bx, by) = centred(1)
        val (dx, dy) = centred(3)
        assertTrue("B·D dot product must be negative", bx * dx + by * dy < 0)
        for (point in positions) {
            val radius = kotlin.math.hypot(point.first, point.second)
            assertTrue("radius $radius past the unit disc", radius <= 1.0 + 1e-9)
        }
        // Deterministic: a second call on the same graph is bit-for-bit the same.
        assertEquals(positions, DiscreteMath.layoutPositions(graph))
        // Weights are algorithm semantics, not layout: weighted cycle lays out identically.
        val weighted = graphOk("A, B, C, D", "A-B:7, B-C:1, C-D:3, D-A:2")
        assertEquals(positions, DiscreteMath.layoutPositions(weighted))
    }

    @Test
    fun `an edgeless graph and two vertex graphs keep the circle layout exactly`() {
        val edgeless = graphOk("A, B, C, D", "")
        assertEquals(DiscreteMath.circlePositions(4), DiscreteMath.layoutPositions(edgeless))
        assertEquals(
            DiscreteMath.circlePositions(2),
            DiscreteMath.layoutPositions(graphOk("A, B", "A-B")),
        )
        assertEquals(
            listOf(0.0 to 0.0),
            DiscreteMath.layoutPositions(graphOk("A", "")),
        )
    }

    // -- Modular -------------------------------------------------------------------

    @Test
    fun `inverse of three mod eleven is four and extended gcd satisfies its identity`() {
        assertEquals(BigInteger("4"), DiscreteMath.modInverse(BigInteger("3"), BigInteger("11")))
        assertNull(DiscreteMath.modInverse(BigInteger("6"), BigInteger("9")))
        val (g, x, y) = DiscreteMath.extendedGcd(BigInteger("30"), BigInteger("18"))
        assertEquals(BigInteger("6"), g)
        assertEquals(BigInteger("6"), BigInteger("30").multiply(x).add(BigInteger("18").multiply(y)))
    }

    @Test
    fun `crt solves three and eleven alike and refuses the inconsistent pair`() {
        // 23 ≡ 2 (mod 3), 3 (mod 5), 2 (mod 7), and 105 = 3·5·7.
        assertEquals(
            BigInteger("23") to BigInteger("105"),
            DiscreteMath.crt(
                listOf(
                    BigInteger("2") to BigInteger("3"),
                    BigInteger("3") to BigInteger("5"),
                    BigInteger("2") to BigInteger("7"),
                ),
            ),
        )
        // x ≡ 1 (mod 4) is odd; x ≡ 2 (mod 6) is even — no solution.
        assertNull(
            DiscreteMath.crt(listOf(BigInteger("1") to BigInteger("4"), BigInteger("2") to BigInteger("6"))),
        )
    }

    @Test
    fun `discrete log pins the known values`() {
        // 2^3 = 8 (mod 13); powers of 2 mod 7 cycle 1, 2, 4 — 3 never occurs.
        assertEquals(BigInteger("3"), DiscreteMath.discreteLog(BigInteger("2"), BigInteger("8"), BigInteger("13")))
        assertNull(DiscreteMath.discreteLog(BigInteger("2"), BigInteger("3"), BigInteger("7")))
    }

    @Test
    fun `inverse and extended gcd hold over every small enumeration`() {
        for (m in 2..50) {
            val modulus = BigInteger.valueOf(m.toLong())
            for (aInt in 1..50) {
                val a = BigInteger.valueOf(aInt.toLong())
                if (a.gcd(modulus) == BigInteger.ONE) {
                    val inverse = DiscreteMath.modInverse(a, modulus)!!
                    assertTrue("inverse in range for $aInt mod $m", inverse >= BigInteger.ZERO && inverse < modulus)
                    assertEquals(BigInteger.ONE, a.multiply(inverse).mod(modulus))
                } else {
                    assertNull(DiscreteMath.modInverse(a, modulus))
                }
                val (g, x, y) = DiscreteMath.extendedGcd(a, modulus)
                assertEquals(a.gcd(modulus), g)
                assertEquals(g, a.multiply(x).add(modulus.multiply(y)))
            }
        }
        // Negative and zero partners keep the identity with a non-negative gcd.
        for (aInt in -10..10) for (bInt in -10..10) {
            if (aInt == 0 && bInt == 0) continue
            val a = BigInteger.valueOf(aInt.toLong())
            val b = BigInteger.valueOf(bInt.toLong())
            val (g, x, y) = DiscreteMath.extendedGcd(a, b)
            assertEquals(a.gcd(b), g)
            assertEquals(g, a.multiply(x).add(b.multiply(y)))
        }
    }

    @Test
    fun `crt agrees with brute force over every small congruence pair`() {
        for (m1 in 2..12) for (m2 in 2..12) {
            val lcm = m1 * m2 / BigInteger.valueOf(m1.toLong()).gcd(BigInteger.valueOf(m2.toLong())).toInt()
            for (r1 in 0 until m1) for (r2 in 0 until m2) {
                val pairs = listOf(
                    BigInteger.valueOf(r1.toLong()) to BigInteger.valueOf(m1.toLong()),
                    BigInteger.valueOf(r2.toLong()) to BigInteger.valueOf(m2.toLong()),
                )
                val brute = (0 until lcm).firstOrNull { x -> x % m1 == r1 && x % m2 == r2 }
                val solved = DiscreteMath.crt(pairs)
                if (brute == null) {
                    assertNull("expected inconsistent for $pairs", solved)
                } else {
                    assertEquals(BigInteger.valueOf(brute.toLong()) to BigInteger.valueOf(lcm.toLong()), solved)
                }
            }
        }
    }

    @Test
    fun `discrete log agrees with brute force for every small modulus base and target`() {
        for (p in 2..50) {
            val modulus = BigInteger.valueOf(p.toLong())
            for (gInt in 0 until p) {
                val g = BigInteger.valueOf(gInt.toLong())
                for (hInt in 0 until p) {
                    val h = BigInteger.valueOf(hInt.toLong())
                    // The power sequence mod p must repeat within p steps, so the
                    // smallest solution (if any) lies among x = 0..2p.
                    var value = BigInteger.ONE.mod(modulus)
                    var brute: BigInteger? = null
                    for (x in 0..2 * p) {
                        if (value == h) {
                            brute = BigInteger.valueOf(x.toLong())
                            break
                        }
                        value = value.multiply(g).mod(modulus)
                    }
                    assertEquals("g=$gInt h=$hInt p=$p", brute, DiscreteMath.discreteLog(g, h, modulus))
                }
            }
        }
    }

    @Test
    fun `integer pairs parse in the statistics arrangement and refuse naming the segment`() {
        val ok = DiscreteMath.parseIntegerPairs("(2, 3), (3, 5)")
        assertEquals(
            IntegerPairParse.Ok(
                listOf(BigInteger("2") to BigInteger("3"), BigInteger("3") to BigInteger("5")),
            ),
            ok,
        )
        assertEquals(IntegerPairParse.Blank, DiscreteMath.parseIntegerPairs("  "))
        assertEquals(
            IntegerPairParse.Refused("\"(4)\" is not a pair of whole numbers"),
            DiscreteMath.parseIntegerPairs("(2, 3), (4)"),
        )
        assertEquals(
            IntegerPairParse.Refused("\"(1.5, 3)\" is not a pair of whole numbers"),
            DiscreteMath.parseIntegerPairs("(1.5, 3)"),
        )
        assertEquals(
            IntegerPairParse.Refused("\"2, 3\" is not a pair of whole numbers"),
            DiscreteMath.parseIntegerPairs("2, 3"),
        )
        val eleven = (1..11).joinToString(", ") { "($it, 3)" }
        assertEquals(
            IntegerPairParse.Refused("At most 10 pairs are allowed"),
            DiscreteMath.parseIntegerPairs(eleven),
        )
    }

    // -- Recurrences ---------------------------------------------------------------

    @Test
    fun `fibonacci and geometric recurrences evaluate exactly`() {
        // Fib: 0, 1, 1, 2, 3, 5, 8, 13, 21, 34, 55.
        val fib = DiscreteMath.evaluateRecurrence(
            listOf(BigDecimal("0"), BigDecimal("1")),
            listOf(BigDecimal("1"), BigDecimal("1")),
            10,
        )
        assertDecimal("55", fib)
        // Geometric: 2·3⁴ = 162.
        val geometric = DiscreteMath.evaluateRecurrence(
            listOf(BigDecimal("2")),
            listOf(BigDecimal("3")),
            4,
        )
        assertDecimal("162", geometric)
        // n inside the seeds answers the seed itself.
        assertDecimal("0", DiscreteMath.evaluateRecurrence(listOf(BigDecimal("0"), BigDecimal("1")), listOf(BigDecimal("1"), BigDecimal("1")), 0))
        assertDecimal("7", DiscreteMath.evaluateRecurrence(listOf(BigDecimal("5"), BigDecimal("7")), listOf(BigDecimal("1"), BigDecimal("1")), 1))
        // Decimal seeds stay exact: 1.5, 3.0, 6.0.
        assertDecimal("6", DiscreteMath.evaluateRecurrence(listOf(BigDecimal("1.5")), listOf(BigDecimal("2")), 2))
    }

    // -- Notation ------------------------------------------------------------------

    private fun notationOk(text: String): NotationParse.Ok =
        DiscreteMath.parseNotation(text) as? NotationParse.Ok
            ?: error("expected Ok notation for \"$text\" but was ${DiscreteMath.parseNotation(text)}")

    private fun notationRefused(text: String): String =
        (DiscreteMath.parseNotation(text) as? NotationParse.Refused
            ?: error("expected Refused notation for \"$text\"")).message

    @Test
    fun `notation converts with the engine precedence and right associative power`() {
        // 2 + 3*4: * binds tighter than +.
        val plain = notationOk("2 + 3 * 4")
        assertEquals(listOf("2", "3", "4", "*", "+"), plain.postfix)
        assertEquals(listOf("+", "2", "*", "3", "4"), plain.prefix)
        // (2+3)*4: parentheses first.
        val grouped = notationOk("(2+3)*4")
        assertEquals(listOf("2", "3", "+", "4", "*"), grouped.postfix)
        assertEquals(listOf("*", "+", "2", "3", "4"), grouped.prefix)
        // 2^(3^2), not (2^3)^2.
        val power = notationOk("2 ^ 3 ^ 2")
        assertEquals(listOf("2", "3", "2", "^", "^"), power.postfix)
        assertEquals(listOf("^", "2", "^", "3", "2"), power.prefix)
        // Unary minus desugars to 0 - operand; the name token is kept as typed.
        val negated = notationOk("-x + 1")
        assertEquals(listOf("0", "x", "-", "1", "+"), negated.postfix)
        assertEquals(listOf("+", "-", "0", "x", "1"), negated.prefix)
        // -2^2 is -(2^2) in the engine, so the desugared 0 wraps the whole power.
        assertEquals(listOf("0", "2", "2", "^", "-"), notationOk("-2 ^ 2").postfix)
    }

    @Test
    fun `notation refuses functions unbalanced input and past cap input`() {
        assertEquals(NotationParse.Blank, DiscreteMath.parseNotation("   "))
        assertEquals("\"foo\" is not a function", notationRefused("foo(2)"))
        assertEquals("Parentheses are unbalanced", notationRefused("(2 + 3"))
        assertEquals("An operator is missing its operand", notationRefused("2 +"))
        // 121 tokens (61 numbers, 60 operators) past the 100 token cap.
        assertEquals(
            "At most 100 tokens are allowed in an expression",
            notationRefused("1+".repeat(60) + "1"),
        )
        // 51 nested parentheses (and 51 unary minuses) refuse at the depth cap.
        assertEquals(
            "Expressions nest at most 50 levels deep",
            notationRefused("(".repeat(51) + "1" + ")".repeat(51)),
        )
        assertEquals(
            "Expressions nest at most 50 levels deep",
            notationRefused("-".repeat(51) + "x"),
        )
        // Exactly at the depth cap unary minuses still answer; 50 parentheses
        // would be 101 tokens, so they answer the token cap instead.
        notationOk("-".repeat(50) + "x")
        notationOk("(".repeat(49) + "1" + ")".repeat(49))
        assertEquals(
            "At most 100 tokens are allowed in an expression",
            notationRefused("(".repeat(50) + "1" + ")".repeat(50)),
        )
    }

    @Test
    fun `postfix evaluates to the engine value of the infix over a fixed list`() {
        val engine = Engine(EvalContext())
        fun evaluatePostfix(tokens: List<String>): BigDecimal {
            val stack = ArrayDeque<BigDecimal>()
            for (token in tokens) {
                when (token) {
                    "+", "-", "*", "/", "^" -> {
                        val right = stack.removeLast()
                        val left = stack.removeLast()
                        stack.addLast(
                            when (token) {
                                "+" -> left.add(right)
                                "-" -> left.subtract(right)
                                "*" -> left.multiply(right)
                                "/" -> left.divide(right)
                                else -> {
                                    val exponent = right.intValueExact()
                                    if (exponent >= 0) left.pow(exponent)
                                    else BigDecimal.ONE.divide(left.pow(-exponent))
                                }
                            },
                        )
                    }
                    else -> stack.addLast(BigDecimal(token))
                }
            }
            assertEquals(1, stack.size)
            return stack.removeLast()
        }
        val expressions = listOf(
            "2 + 3 * 4",
            "(2 + 3) * 4",
            "2 ^ 3 ^ 2",
            "10 - 4 / 2",
            "18 / 3 / 2",
            "-2 ^ 2",
            "2 * -3 + 1",
            "2 ^ -1",
            "1.5 * 4 + 2",
        )
        for (expression in expressions) {
            val engineValue = (engine.evaluate(expression).getOrNull() as? Value.Scalar)?.value
                ?: error("engine could not evaluate \"$expression\"")
            val postfixValue = evaluatePostfix(notationOk(expression).postfix)
            assertEquals(
                "postfix of \"$expression\" disagrees with the engine",
                0,
                engineValue.compareTo(postfixValue),
            )
        }
    }
}
