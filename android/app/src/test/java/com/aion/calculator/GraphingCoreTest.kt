package com.aion.calculator

import com.aion.calculator.core.GRAPHING_DOMAIN_REFUSAL
import com.aion.calculator.core.GRAPHING_EXPRESSION_REFUSAL_PREFIX
import com.aion.calculator.core.GraphingCore
import com.aion.calculator.core.GraphingMode
import com.aion.calculator.core.GraphingUiState
import com.aion.calculator.core.engine.EvalContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The graphing core against the real engine (Phase 5, Task 12): the domain defaults, the
 * inverted-domain refusal, the invalid-expression refusal carrying the engine's own message,
 * and the two-function union range. Break behaviour itself is [GraphSamplerTest]'s.
 */
class GraphingCoreTest {

    private val core = GraphingCore(EvalContext())

    @Test
    fun `blank expressions are silent and plot nothing on the default domain`() {
        val answers = core.answers(GraphingUiState())

        assertNull(answers.refusal)
        assertTrue(answers.firstPoints.isEmpty())
        assertTrue(answers.secondPoints.isEmpty())
        assertEquals(-10.0, answers.xRange.min, 0.0)
        assertEquals(10.0, answers.xRange.max, 0.0)
        assertEquals(-1.0, answers.yRange.min, 0.0)
        assertEquals(1.0, answers.yRange.max, 0.0)
    }

    @Test
    fun `x squared over the default domain samples 361 points and pads its range by ten percent`() {
        val answers = core.answers(GraphingUiState(firstText = "x^2"))

        assertNull(answers.refusal)
        assertEquals(361, answers.firstPoints.size)
        assertTrue(answers.firstPoints.none { it == null })
        assertEquals(-10.0, answers.firstPoints.first()!!.x, 0.0)
        assertEquals(100.0, answers.firstPoints.first()!!.y, 0.0)
        assertEquals(10.0, answers.firstPoints.last()!!.x, 0.0)
        // Raw y spans 0..100; ten percent each side opens it to -10..110.
        assertEquals(-10.0, answers.yRange.min, 1e-6)
        assertEquals(110.0, answers.yRange.max, 1e-6)
    }

    @Test
    fun `one over x through the engine never draws a segment across the pole`() {
        val answers = core.answers(
            GraphingUiState(firstText = "1/x", xMinText = "-2", xMaxText = "2"),
        )

        // 361 probes, plus the breaks inserted across the pole — the list only grows.
        assertTrue(answers.firstPoints.size >= 361)
        assertTrue("a break straddles the pole", answers.firstPoints.contains(null))
        for (index in 0 until answers.firstPoints.lastIndex) {
            val a = answers.firstPoints[index]
            val b = answers.firstPoints[index + 1]
            if (a != null && b != null) {
                assertTrue(
                    "a segment connects $a to $b across the pole",
                    !(a.y < 0.0 && b.y > 0.0),
                )
            }
        }
    }

    @Test
    fun `a second function widens the shared y range to the union`() {
        val answers = core.answers(GraphingUiState(firstText = "x^2", secondText = "x"))

        assertNull(answers.refusal)
        assertTrue(answers.secondPoints.isNotEmpty())
        assertTrue(answers.secondPoints.none { it == null })
        // Union of x² (0..100) and x (-10..10) is -10..100 raw; padding opens -21..111.
        assertEquals(-21.0, answers.yRange.min, 1e-6)
        assertEquals(111.0, answers.yRange.max, 1e-6)
    }

    @Test
    fun `an inverted domain refuses in one sentence and plots nothing`() {
        val answers = core.answers(
            GraphingUiState(firstText = "x^2", xMinText = "5", xMaxText = "5"),
        )

        assertEquals(GRAPHING_DOMAIN_REFUSAL, answers.refusal)
        assertTrue(answers.firstPoints.isEmpty())
    }

    @Test
    fun `parametric circle through the engine closes on itself with both axes auto-ranged`() {
        val answers = core.answers(
            GraphingUiState(
                firstText = "cos(t)",
                secondText = "sin(t)",
                xMinText = "0",
                xMaxText = "6.28318530718",
                mode = GraphingMode.PARAMETRIC,
            ),
        )

        assertNull(answers.refusal)
        assertEquals(GraphingMode.PARAMETRIC, answers.mode)
        assertEquals(361, answers.firstPoints.size)
        assertTrue(answers.firstPoints.none { it == null })
        assertTrue(answers.secondPoints.isEmpty())
        assertEquals(1.0, answers.firstPoints.first()!!.x, 1e-9)
        assertEquals(0.0, answers.firstPoints.first()!!.y, 1e-9)
        assertEquals(1.0, answers.firstPoints.last()!!.x, 1e-6)
        assertEquals(0.0, answers.firstPoints.last()!!.y, 1e-6)
        // Both coordinates span -1..1 raw; padding opens each axis to -1.2..1.2.
        assertEquals(-1.2, answers.xRange.min, 1e-6)
        assertEquals(1.2, answers.xRange.max, 1e-6)
        assertEquals(-1.2, answers.yRange.min, 1e-6)
        assertEquals(1.2, answers.yRange.max, 1e-6)
    }

    @Test
    fun `the heart preset curve parses through the engine and starts at the top notch`() {
        val answers = core.answers(
            GraphingUiState(
                firstText = "16*sin(t)^3",
                secondText = "13*cos(t)-5*cos(2*t)-2*cos(3*t)-cos(4*t)",
                xMinText = "0",
                xMaxText = "6.28318530718",
                mode = GraphingMode.PARAMETRIC,
            ),
        )

        assertNull(answers.refusal)
        assertTrue(answers.firstPoints.any { it != null })
        assertEquals(0.0, answers.firstPoints.first()!!.x, 1e-9)
        assertEquals(5.0, answers.firstPoints.first()!!.y, 1e-9)
    }

    @Test
    fun `a parametric plot with a blank y equation stays silent and empty`() {
        val answers = core.answers(
            GraphingUiState(firstText = "cos(t)", mode = GraphingMode.PARAMETRIC),
        )

        assertNull(answers.refusal)
        assertTrue(answers.firstPoints.isEmpty())
    }

    @Test
    fun `the values table decimates the stored samples to eleven rows across the domain`() {
        val answers = core.answers(GraphingUiState(firstText = "x^2", secondText = "x"))

        assertEquals(11, answers.tableRows.size)
        assertEquals(-10.0, answers.tableRows.first().x, 0.0)
        assertEquals(100.0, answers.tableRows.first().first, 0.0)
        assertEquals(-10.0, answers.tableRows.first().second!!, 0.0)
        val middle = answers.tableRows[5]
        assertTrue("middle row at x≈0: ${middle.x}", kotlin.math.abs(middle.x) < 1e-9)
        assertTrue("middle row f≈0: ${middle.first}", kotlin.math.abs(middle.first) < 1e-18)
        assertEquals(10.0, answers.tableRows.last().x, 0.0)
        assertEquals(100.0, answers.tableRows.last().first, 0.0)
    }

    @Test
    fun `an unparseable expression refuses with the engine's own message beside it`() {
        val answers = core.answers(GraphingUiState(firstText = "x^"))

        assertTrue(answers.firstPoints.isNotEmpty())
        assertTrue("every sample refused: ${answers.firstPoints}", answers.firstPoints.all { it == null })
        assertTrue(
            "refusal names the refusal: ${answers.refusal}",
            answers.refusal?.startsWith(GRAPHING_EXPRESSION_REFUSAL_PREFIX) == true,
        )
    }
}
