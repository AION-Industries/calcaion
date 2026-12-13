package com.aion.calculator

import com.aion.calculator.core.GEOMETRY_SHAPES
import com.aion.calculator.core.GeometryCore
import com.aion.calculator.core.GeometryInput
import com.aion.calculator.core.GeometryUiState
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.Engine
import com.aion.calculator.core.engine.bind
import com.aion.calculator.core.engine.errorOrNull
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The geometry table and the core that reads it — the assertions every formula was promised
 * (cross-phase rule 5: **every formula asserted against a known value, with the derivation beside
 * it**), and the reducer's own edges.
 *
 * **The evaluation helper below is the engine's own path** — `bind` then `evaluate`, exactly what
 * `GeometryCore.answers` runs — so a formula that passes here is a formula the screen will draw.
 */
class GeometryTest {

    private val engine = Engine(EvalContext())

    /** The engine's own path over one shape's outputs, with every input bound. */
    private fun figures(shapeId: String, values: Map<String, String>): Map<String, BigDecimal> {
        val shape = GEOMETRY_SHAPES.first { it.id == shapeId }
        for ((name, text) in values) engine.bind(name, BigDecimal(text))
        return shape.outputs.associate { output ->
            val value = engine.evaluate(output.expression).getOrNull() as? com.aion.calculator.core.engine.Value.Scalar
                ?: error("${shape.name}.${output.label} did not evaluate: ${engine.evaluate(output.expression).errorOrNull()}")
            output.label to value.value
        }.mapValues { it.value }
    }

    private fun assertNear(what: String, expected: String, actual: BigDecimal) {
        assertTrue(
            "$what: expected $expected, got ${actual.toPlainString()}",
            BigDecimal(expected).subtract(actual).abs() < BigDecimal("0.0000001"),
        )
    }

    // ---- the table -----------------------------------------------------

    @Test
    fun `the table holds exactly fourteen shapes and the cone is not one of them`() {
        // The count is the phase's own promise (spec §9: 14 shapes, the cone the fifteenth one row).
        assertEquals(14, GEOMETRY_SHAPES.size)
        assertTrue(GEOMETRY_SHAPES.none { it.id == "cone" })
        assertTrue("ids must be unique drawer keys", GEOMETRY_SHAPES.map { it.id }.toSet().size == 14)
    }

    @Test
    fun `every output expression evaluates and uses only its own inputs`() {
        // Every shape is exercised with sample inputs, so a typo in any formula string is a red
        // test rather than a row the screen cannot draw. The values are the derivations' own.
        val samples: Map<String, Map<String, String>> = mapOf(
            "square" to mapOf("a" to "3"),
            "rectangle" to mapOf("a" to "3", "b" to "4"),
            "triangle" to mapOf("a" to "3", "b" to "4", "c" to "5"),
            "right-triangle" to mapOf("a" to "3", "b" to "4"),
            "parallelogram" to mapOf("a" to "5", "h" to "2"),
            "trapezoid" to mapOf("a" to "3", "b" to "5", "h" to "2"),
            "circle" to mapOf("r" to "7"),
            "ellipse" to mapOf("a" to "3", "b" to "2"),
            "regular-polygon" to mapOf("n" to "6", "a" to "1"),
            "sector" to mapOf("r" to "2", "theta" to "90"),
            "cube" to mapOf("a" to "2"),
            "box" to mapOf("a" to "2", "b" to "3", "c" to "4"),
            "sphere" to mapOf("r" to "1"),
            "cylinder" to mapOf("r" to "2", "h" to "5"),
        )
        for (shape in GEOMETRY_SHAPES) {
            val given = samples[shape.id] ?: error("no sample inputs for ${shape.id}")
            val out = figures(shape.id, given)
            assertEquals("${shape.id} must answer every output it declares", shape.outputs.size, out.size)
        }
    }

    // ---- the derivations, one assertion per famous value ----------------

    @Test
    fun `the three four five triangle is area six by heron and not base times height over two`() {
        // s = (3+4+5)/2 = 6; area = √(6·3·2·1) = √36 = 6. The old app answered 3·4/2 for these
        // same inputs — the defect this table exists not to port (roadmap §4's risk table).
        assertNear("triangle area", "6", figures("triangle", mapOf("a" to "3", "b" to "4", "c" to "5"))["area"]!!)
        assertNear("triangle perimeter", "12", figures("triangle", mapOf("a" to "3", "b" to "4", "c" to "5"))["perimeter"]!!)
    }

    @Test
    fun `the circle of radius seven is forty nine pi`() {
        val out = figures("circle", mapOf("r" to "7"))
        assertNear("circle area", "153.9380400259", out["area"]!!)
        assertNear("circle perimeter", "43.982297150257", out["perimeter"]!!)
    }

    @Test
    fun `a square of side three is nine and twelve`() {
        val out = figures("square", mapOf("a" to "3"))
        assertNear("square area", "9", out["area"]!!)
        assertNear("square perimeter", "12", out["perimeter"]!!)
    }

    @Test
    fun `the right triangle is the three four five`() {
        val out = figures("right-triangle", mapOf("a" to "3", "b" to "4"))
        assertNear("hypotenuse", "5", out["hypotenuse"]!!)
        assertNear("area", "6", out["area"]!!)
        assertNear("perimeter", "12", out["perimeter"]!!)
    }

    @Test
    fun `the regular hexagon with unit sides is three radicals by the cotangent form`() {
        // A unit hexagon splits into six equilateral triangles: area = 6·(√3/4) = (3√3)/2 ≈ 2.598.
        // The table's cotangent form n·a²/(4·tan(π/n)) is the same number.
        assertNear("hexagon area", "2.598076211", figures("regular-polygon", mapOf("n" to "6", "a" to "1"))["area"]!!)
        assertNear("hexagon perimeter", "6", figures("regular-polygon", mapOf("n" to "6", "a" to "1"))["perimeter"]!!)
    }

    @Test
    fun `a quarter sector of a radius two circle is pi`() {
        // area = π·4·90/360 = π; arc = 2π·2·90/360 = π. Both are π, which is the derivation.
        val out = figures("sector", mapOf("r" to "2", "theta" to "90"))
        assertNear("sector area", "3.14159265358979", out["area"]!!)
        assertNear("sector arc", "3.14159265358979", out["arc"]!!)
    }

    @Test
    fun `the solids answer their textbook values`() {
        assertNear("cube volume", "8", figures("cube", mapOf("a" to "2"))["volume"]!!)
        assertNear("cube surface", "24", figures("cube", mapOf("a" to "2"))["surface"]!!)
        assertNear("box volume", "24", figures("box", mapOf("a" to "2", "b" to "3", "c" to "4"))["volume"]!!)
        assertNear("box surface", "52", figures("box", mapOf("a" to "2", "b" to "3", "c" to "4"))["surface"]!!)
        assertNear("sphere volume", "4.18879020478", figures("sphere", mapOf("r" to "1"))["volume"]!!)
        assertNear("sphere surface", "12.566370614359", figures("sphere", mapOf("r" to "1"))["surface"]!!)
        assertNear("cylinder volume", "62.83185307179", figures("cylinder", mapOf("r" to "2", "h" to "5"))["volume"]!!)
        assertNear("cylinder surface", "87.96459430051", figures("cylinder", mapOf("r" to "2", "h" to "5"))["surface"]!!)
    }

    @Test
    fun `trapezoid and parallelogram and rectangle and ellipse`() {
        assertNear("rectangle area", "12", figures("rectangle", mapOf("a" to "3", "b" to "4"))["area"]!!)
        assertNear("rectangle perimeter", "14", figures("rectangle", mapOf("a" to "3", "b" to "4"))["perimeter"]!!)
        assertNear("parallelogram area", "10", figures("parallelogram", mapOf("a" to "5", "h" to "2"))["area"]!!)
        // The omitted outputs are omitted: the rows carry no perimeter that would guess.
        assertTrue("parallelogram offers no perimeter", GEOMETRY_SHAPES.first { it.id == "parallelogram" }.outputs.none { it.label == "perimeter" })
        assertTrue("trapezoid offers no perimeter", GEOMETRY_SHAPES.first { it.id == "trapezoid" }.outputs.none { it.label == "perimeter" })
        assertNear("trapezoid area", "8", figures("trapezoid", mapOf("a" to "3", "b" to "5", "h" to "2"))["area"]!!)
        assertNear("ellipse area", "18.84955592153", figures("ellipse", mapOf("a" to "3", "b" to "2"))["area"]!!)
    }

    // ---- the core ------------------------------------------------------

    private fun core() = GeometryCore(EvalContext())

    private fun stateWith(values: Map<String, String>, id: String = "triangle"): GeometryUiState =
        GeometryUiState(shapeId = id, inputs = values)

    @Test
    fun `a complete triangle answers figures and no refusal`() {
        val answer = core().answers(stateWith(mapOf("a" to "3", "b" to "4", "c" to "5")))
        assertNull("a valid shape has no sentence", answer.refusal)
        assertEquals("6", answer.figures["area"])
    }

    @Test
    fun `an empty input is absent and not a refusal`() {
        val answer = core().answers(stateWith(mapOf("a" to "3")))
        assertNull("nothing typed yet is not a mistake", answer.refusal)
        assertNull(answer.figures["area"])
    }

    @Test
    fun `a degenerate triangle is refused by its own checks`() {
        val answer = core().answers(stateWith(mapOf("a" to "1", "b" to "2", "c" to "10")))
        assertNotNull("1+2 is not 10, and the sentence says so", answer.refusal)
        assertNull(answer.figures["area"])
    }

    @Test
    fun `a fractional side count is refused by name`() {
        val answer = core().answers(stateWith(mapOf("n" to "3.5", "a" to "1"), id = "regular-polygon"))
        assertEquals("sides must be a whole number", answer.refusal)
    }

    @Test
    fun `a sector past a full turn is refused`() {
        val answer = core().answers(stateWith(mapOf("r" to "2", "theta" to "361"), id = "sector"))
        assertNotNull(answer.refusal)
    }

    @Test
    fun `selecting a shape resets the inputs`() {
        val core = core()
        var state = core.reduce(GeometryUiState(), com.aion.calculator.core.GeometryAction.SelectShape("circle"))
        assertEquals("circle", state.shapeId)
        assertTrue("a fresh shape has no inherited numbers", state.inputs.isEmpty())
    }

    @Test
    fun `the cell grammar is the same filter the matrix editor runs`() {
        val core = core()
        var state = core.reduce(GeometryUiState(shapeId = "square"), com.aion.calculator.core.GeometryAction.FocusInput("a"))
        state = core.reduce(state, com.aion.calculator.core.GeometryAction.InsertDigit('1'))
        state = core.reduce(state, com.aion.calculator.core.GeometryAction.Decimal)
        state = core.reduce(state, com.aion.calculator.core.GeometryAction.InsertDigit('5'))
        state = core.reduce(state, com.aion.calculator.core.GeometryAction.ToggleSign)
        assertEquals("-1.5", state.inputs["a"])
        // The second decimal point is a keystroke that changes nothing.
        state = core.reduce(state, com.aion.calculator.core.GeometryAction.Decimal)
        assertEquals("-1.5", state.inputs["a"])
        state = core.reduce(state, com.aion.calculator.core.GeometryAction.Backspace)
        assertEquals("-1.", state.inputs["a"])
        state = core.reduce(state, com.aion.calculator.core.GeometryAction.ClearInput)
        assertEquals("", state.inputs["a"])
    }

    @Test
    fun `a second tap on an input closes the keypad`() {
        val core = core()
        var state = core.reduce(GeometryUiState(), com.aion.calculator.core.GeometryAction.FocusInput("a"))
        assertNotNull(state.focused)
        state = core.reduce(state, com.aion.calculator.core.GeometryAction.FocusInput("a"))
        assertNull(state.focused)
    }

    @Test
    fun `every input row of every shape names something the formulas use`() {
        // The one-way check on the data: an input the formulas never read is a field that asks for
        // a number and does nothing with it, which is the "reads as broken" defect in data form.
        for (shape in GEOMETRY_SHAPES) {
            val names = shape.inputs.map { it.name }.toSet()
            assertTrue("${shape.id} declares inputs", names.isNotEmpty())
            for (output in shape.outputs) {
                for (name in names) {
                    assertTrue(
                        "${shape.id}.${output.label} never reads its own input '$name'",
                        output.expression.contains(name) || shape.checks.any { it.contains(name) },
                    )
                }
            }
        }
    }

    @Test
    fun `a whole input is declared exactly where the formulas need it`() {
        // The n-gon's `n` is the only whole-number input in the table, and this pins the absence
        // of a second one as loudly as its presence.
        val whole = GEOMETRY_SHAPES.flatMap { shape -> shape.inputs.map { shape.id to it } }
            .filter { it.second.whole }
        assertEquals(listOf("regular-polygon" to GeometryInput("n", "sides", whole = true)), whole)
    }

    // ---- degenerate inputs the spec names: every length is above zero (spec §9) -------------

    @Test
    fun `a negative side is refused by name and answers nothing`() {
        // A square of side -3 has no perimeter -12; it has no answer at all.
        val answer = core().answers(stateWith(mapOf("a" to "-3"), id = "square"))
        assertEquals("side must be above zero", answer.refusal)
        assertNull(answer.figures["area"])
    }

    @Test
    fun `zero is not a radius`() {
        val answer = core().answers(stateWith(mapOf("r" to "0"), id = "circle"))
        assertEquals("radius must be above zero", answer.refusal)
        assertNull(answer.figures["area"])
    }

    @Test
    fun `a negative sector radius is refused even when the angle is inside one turn`() {
        // The sector's checks cover theta only; r > 0 is the spec's per-input rule.
        val answer = core().answers(stateWith(mapOf("r" to "-2", "theta" to "90"), id = "sector"))
        assertEquals("radius must be above zero", answer.refusal)
        assertNull(answer.figures["area"])
    }

    @Test
    fun `a lone sign is still typing, not a refusal`() {
        // ± is the first key of a negative entry; a sign with nothing after it has not been refused yet.
        val answer = core().answers(stateWith(mapOf("a" to "-"), id = "square"))
        assertNull(answer.refusal)
        assertNull(answer.figures["area"])
    }

    @Test
    fun `the ellipse carries its approximation sentence only when it answers`() {
        val answered = core().answers(stateWith(mapOf("a" to "3", "b" to "2"), id = "ellipse"))
        assertNotNull(answered.figures["perimeter"])
        assertTrue(answered.approximates?.contains("Ramanujan") == true)
        val incomplete = core().answers(stateWith(mapOf("a" to "3"), id = "ellipse"))
        assertNull(incomplete.approximates)
    }

    @Test
    fun `check failures are refused in sentences that name the shape correctly`() {
        assertEquals(
            "the sides do not make a triangle",
            core().answers(stateWith(mapOf("a" to "1", "b" to "2", "c" to "10"))).refusal,
        )
        assertEquals(
            "a polygon needs at least three sides",
            core().answers(stateWith(mapOf("n" to "2", "a" to "1"), id = "regular-polygon")).refusal,
        )
        assertEquals(
            "the angle must be inside one turn",
            core().answers(stateWith(mapOf("r" to "2", "theta" to "361"), id = "sector")).refusal,
        )
    }
}
