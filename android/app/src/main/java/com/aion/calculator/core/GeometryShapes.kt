package com.aion.calculator.core


/**
 * The geometry table: **fourteen shapes as data, their formulas as expression strings** (spec D12,
 * §9) — and there is no geometry arithmetic anywhere except the engine.
 *
 * ## The table is the phase's whole point, and the old app is the reason it is shaped this way
 *
 * **The WinForms app's geometry screens were code**, and its triangle area was `base × height / 2`
 * *for three given side lengths* — wrong for every triangle that is not right-angled — because a
 * formula written in code is a formula nobody re-derives. **A row here is a string the engine
 * evaluates**, so the derivation travels with it: each row's comment carries the derivation, each
 * output is asserted against a known value in `GeometryShapesTest`, and **a fifteenth shape is one
 * row plus one test** (cross-phase rule 1). The cone is deliberately absent — it is the fifteenth,
 * and shipping fourteen of a table that grows by a row is the design working rather than a gap.
 *
 * ## The grammar, and the two rules a row must keep
 *
 * **An output expression may use an input's name and nothing else** — the engine's `bind` supplies
 * each input by name, `pi` is the engine's own constant, and a call (`sqrt`, `tan`) is the engine's.
 * **No intermediate variables**: Heron's `s` is inlined three times rather than bound, because an
 * intermediate would be a second binding channel the reducer does not have. **A check is an
 * expression that must evaluate above zero** — `a + b - c` for the triangle's third side — evaluated
 * through the same engine, so a degenerate input is refused by the same arithmetic that would
 * otherwise answer a wrong area.
 *
 * **An omitted output is omitted in the data, not hidden by code**: the parallelogram's perimeter
 * needs the side the table does not carry, and the trapezoid's needs both legs — **the rows carry
 * no perimeter rather than a formula that would guess**, which is the same honesty the engine's
 * domain refusals practise.
 */
internal data class GeometryInput(
    /** The name the engine's `bind` is called with, and the exact spelling a formula uses. */
    val name: String,
    /** The short caption the input row draws. */
    val label: String,
    /** Whether the value must be a whole number — the n-gon's `n`. */
    val whole: Boolean = false,
)

/** One answer a shape gives: what it is called, and the expression that computes it. */
internal data class GeometryOutput(
    val label: String,
    val expression: String,
)

internal data class GeometryShape(
    val id: String,
    val name: String,
    val inputs: List<GeometryInput>,
    /** Each must evaluate above zero before any output is offered; empty means the inputs' own > 0 rule suffices. */
    val checks: List<String> = emptyList(),
    /** The sentence drawn when a check fails — the shape's own words for its own degeneracy. */
    val checkRefusal: String? = null,
    /** Whether any output is an approximation, and the one sentence that says so. */
    val approximates: String? = null,
    val outputs: List<GeometryOutput>,
)

internal val GEOMETRY_SHAPES: List<GeometryShape> = listOf(
    GeometryShape(
        id = "square", name = "Square",
        inputs = listOf(GeometryInput("a", "side")),
        outputs = listOf(
            GeometryOutput("area", "a*a"),
            GeometryOutput("perimeter", "4*a"),
        ),
    ),
    GeometryShape(
        id = "rectangle", name = "Rectangle",
        inputs = listOf(GeometryInput("a", "width"), GeometryInput("b", "height")),
        outputs = listOf(
            GeometryOutput("area", "a*b"),
            GeometryOutput("perimeter", "2*(a+b)"),
        ),
    ),
    GeometryShape(
        id = "triangle", name = "Triangle (three sides)",
        inputs = listOf(GeometryInput("a", "side a"), GeometryInput("b", "side b"), GeometryInput("c", "side c")),
        // The triangle inequality, three ways — each check is the one pair whose sum must beat the
        // third side, and all three are the difference expressions the > 0 rule reads.
        checks = listOf("a+b-c", "a+c-b", "b+c-a"),
        checkRefusal = "the sides do not make a triangle",
        outputs = listOf(
            // **Heron, inlined three times.** s = (a+b+c)/2; area = √(s(s−a)(s−b)(s−c)). The
            // 3-4-5 triangle is the assertion: s = 6, so √(6·3·2·1) = √36 = 6 — and the old app's
            // `base × height / 2` for these same inputs would have answered a number no triangle has.
            GeometryOutput("area", "sqrt(((a+b+c)/2)*(((a+b+c)/2)-a)*(((a+b+c)/2)-b)*(((a+b+c)/2)-c))"),
            GeometryOutput("perimeter", "a+b+c"),
        ),
    ),
    GeometryShape(
        id = "right-triangle", name = "Right triangle (two legs)",
        inputs = listOf(GeometryInput("a", "leg a"), GeometryInput("b", "leg b")),
        outputs = listOf(
            GeometryOutput("area", "a*b/2"),
            // The hypotenuse by Pythagoras, and the perimeter is the legs plus it.
            GeometryOutput("hypotenuse", "sqrt(a*a+b*b)"),
            GeometryOutput("perimeter", "a+b+sqrt(a*a+b*b)"),
        ),
    ),
    GeometryShape(
        id = "parallelogram", name = "Parallelogram (base and height)",
        inputs = listOf(GeometryInput("a", "base"), GeometryInput("h", "height")),
        // **No perimeter, on purpose**: the perimeter needs the slanted side, which the base and
        // the height do not determine — a row that guessed one would be the old app's defect again.
        outputs = listOf(GeometryOutput("area", "a*h")),
    ),
    GeometryShape(
        id = "trapezoid", name = "Trapezoid (parallel sides and height)",
        inputs = listOf(GeometryInput("a", "side a"), GeometryInput("b", "side b"), GeometryInput("h", "height")),
        // **No perimeter, same reason**: the two legs are unknown from these three inputs.
        outputs = listOf(GeometryOutput("area", "(a+b)/2*h")),
    ),
    GeometryShape(
        id = "circle", name = "Circle",
        inputs = listOf(GeometryInput("r", "radius")),
        outputs = listOf(
            GeometryOutput("area", "π*r*r"),
            GeometryOutput("perimeter", "2*π*r"),
        ),
    ),
    GeometryShape(
        id = "ellipse", name = "Ellipse",
        inputs = listOf(GeometryInput("a", "semi-axis a"), GeometryInput("b", "semi-axis b")),
        approximates = "the perimeter is Ramanujan's first approximation - an ellipse has no closed form",
        outputs = listOf(
            GeometryOutput("area", "π*a*b"),
            GeometryOutput(
                "perimeter",
                // Ramanujan's first approximation: π(3(a+b) − √((3a+b)(a+3b))). Exact to far more
                // digits than the display carries, but it is an approximation and the row says so.
                "π*(3*(a+b)-sqrt((3*a+b)*(a+3*b)))",
            ),
        ),
    ),
    GeometryShape(
        id = "regular-polygon", name = "Regular polygon",
        inputs = listOf(GeometryInput("n", "sides", whole = true), GeometryInput("a", "side")),
        // A polygon has at least three sides; the whole-number rule is the input's, not a check.
        checks = listOf("n-2"),
        checkRefusal = "a polygon needs at least three sides",
        outputs = listOf(
            // **Degrees, on purpose.** The engine reads trig in its context's angle mode and
            // geometry's context is the default DEGREES one, so spec §9's radian form tan(pi/n)
            // would be tan(0.52°) for a hexagon. 180/n is pi/n, written in the mode that reads it.
            GeometryOutput("area", "n*a*a/(4*tan(180/n))"),
            GeometryOutput("perimeter", "n*a"),
        ),
    ),
    GeometryShape(
        id = "sector", name = "Circular sector",
        inputs = listOf(GeometryInput("r", "radius"), GeometryInput("theta", "angle (degrees)")),
        // The angle is in degrees and must be inside one turn; 360 itself is the full circle and
        // the circle row is where that answer lives.
        checks = listOf("theta", "360-theta"),
        checkRefusal = "the angle must be inside one turn",
        outputs = listOf(
            GeometryOutput("area", "π*r*r*theta/360"),
            GeometryOutput("arc", "2*π*r*theta/360"),
        ),
    ),
    GeometryShape(
        id = "cube", name = "Cube",
        inputs = listOf(GeometryInput("a", "edge")),
        outputs = listOf(
            GeometryOutput("volume", "a*a*a"),
            GeometryOutput("surface", "6*a*a"),
        ),
    ),
    GeometryShape(
        id = "box", name = "Box",
        inputs = listOf(GeometryInput("a", "width"), GeometryInput("b", "height"), GeometryInput("c", "depth")),
        outputs = listOf(
            GeometryOutput("volume", "a*b*c"),
            GeometryOutput("surface", "2*(a*b+a*c+b*c)"),
        ),
    ),
    GeometryShape(
        id = "sphere", name = "Sphere",
        inputs = listOf(GeometryInput("r", "radius")),
        outputs = listOf(
            GeometryOutput("volume", "4/3*π*r*r*r"),
            GeometryOutput("surface", "4*π*r*r"),
        ),
    ),
    GeometryShape(
        id = "cylinder", name = "Cylinder",
        inputs = listOf(GeometryInput("r", "radius"), GeometryInput("h", "height")),
        outputs = listOf(
            GeometryOutput("volume", "π*r*r*h"),
            // Lateral plus the two caps, factored: 2πr(r + h).
            GeometryOutput("surface", "2*π*r*(r+h)"),
        ),
    ),
)
