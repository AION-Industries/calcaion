package com.aion.calculator.designsystem.flat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import com.aion.calculator.designsystem.glass.PRESS_OVERLAY_GAIN
import com.aion.calculator.designsystem.glass.PRESS_TINT_AMOUNT
import com.aion.calculator.designsystem.glass.pressFillFor
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.token.AionShapes

/**
 * A flat surface: a low-alpha fill, a hairline edge, and the shared press. The converter's whole surface
 * vocabulary, in one place.
 *
 * ## Why a second family and not a fourth `GlassStyle`
 *
 * **`GlassStyle`'s three tiers are a *budget*, and this is not one of them.** 70% is opaque `bg.raised`,
 * 20% is white at 6% over a blurred-or-not backdrop, and 10% is the accent at 16% with a bloom. **Two of
 * those three read the background through themselves**, which is what makes them glass and what the
 * converter's redesign removed: the screen has no aurora, so there is nothing behind a panel to refract,
 * and a tier whose whole behaviour is "composite what's underneath" costs a render effect per frame to
 * composite a copy of a flat backdrop.
 *
 * **A fourth tier would have been the wrong repair for two reasons and the second is the fatal one.** It
 * would have put "flat" inside the 70/20/10 table, **which is a budget over the calculator's screen** —
 * the calculator, the settings screen, the history screen and the galleries all still spend it — and it
 * would have given `GlassStyle.blursBackdrop` and `glows` a value to answer for a surface that has neither.
 * **A separate family makes the boundary a boundary between two families of components rather than a
 * fourth entry in one screen's table**, which is the shape a reader can check: `ConverterScreenTest`
 * asserts that no converter component names a glass surface at all.
 *
 * ## What a flat surface draws, and what it deliberately does not
 *
 * **A fill and an edge, in that order, and nothing else.** No backdrop, no bloom, no top highlight. **The
 * edge is what makes the surface a surface** — on a screen with no elevation cues, a fill that steps 22
 * levels above `bg.base` and a 1dp line that lands 30 levels away are the entire depth cue, so the
 * hairline is not a nicety on top of a working edge here; it is the edge.
 *
 * **The width is [AionShapes.matteHairline] and only the colour is new**, for the reason that token's KDoc
 * gives: a hairline is a hairline whichever material it is on and this palette already states the 1dp.
 * The colour is what tells a flat edge from a matte one.
 *
 * ## The press is the glass package's own, and that is deliberate
 *
 * **[pressFillFor] is shared rather than re-expressed.** `PressFraction`'s KDoc records six copies of a
 * press treatment before this module made it one function, **and a second copy inside a second family is
 * exactly the copy that warning is about.** The two constants it reads, [PRESS_OVERLAY_GAIN] and
 * [PRESS_TINT_AMOUNT], are the module's one answer; `GlassPress.kt`'s own KDoc records that the `GlassStyle`
 * parameter this function used to take was dead — supplied by every call site and read by no body — **which
 * is what made it usable from here at all without passing a tier a flat surface does not have.**
 *
 * **The tint is still `pressTint`, and on the converter that is blue against an orange accent.** That is the
 * interim state `AionPalette`'s `accentPrimary` records: the press is the one colour the user picked by
 * name, it was not asked to change, **and a press cue that could be mistaken for a promotion into the
 * accent tier is a worse thing than one that reads as its own colour.**
 *
 * ## What no JVM test here can check
 *
 * **None of the drawing.** There is no `ui-test` in this module and none may be added, so the fill, the
 * edge and the press are KDoc-guarded and device-verified claims. **What a JVM suite can reach is that the
 * press arithmetic is the glass package's own and that a flat surface's fill is a token rather than a
 * literal**, and `ConverterScreenTest` reads the components' source for the second.
 */
@Composable
fun FlatSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AionShapes.key),
    press: Float = 0f,
    content: @Composable () -> Unit,
) {
    // **A `Box` with the content called inside it rather than handed to it as a `content =` argument.**
    // `Box`'s own parameter is `@Composable BoxScope.() -> Unit` and a `@Composable () -> Unit` is not that
    // type, so passing it through needs the body form. `GlassSurface` gets away with `content = content`
    // only because it is declared the same way; the two are the same shape and this one is spelled out.
    Box(modifier = modifier.aionFlatBody(shape, press = press)) { content() }
}

/**
 * The body of a flat surface: the fill and the hairline, in that order.
 *
 * **A separate function from [FlatSurface] rather than an inlined body**, and the reason is the same one
 * `GlassSurface` extracted `aionGlassBody` for: a component that cannot be a `Box` should not have to nest
 * one to reach the same two draws. **No component on the converter currently needs that** — the three flat
 * surfaces are the chip, the hero and the round key and all three are boxes — **so this is not in use yet,
 * and that is stated rather than pretended.**
 *
 * **`clip` before the border and not after**, which is the glass package's ordering for the same reason it
 * draws its backdrop before its body: the border is a stroke on the shape, and a shape the fill has not
 * been clipped to would show square corners where the radius is.
 *
 * [press] is the shared fraction from `rememberPressFraction` and nothing here interprets it.
 */
@Composable
internal fun Modifier.aionFlatBody(
    shape: Shape,
    press: Float = 0f,
): Modifier {
    val colors = AionTheme.colors
    val fill = pressFillFor(colors.bgFlatFill, colors.pressTint, press)
    return this
        .clip(shape)
        .background(fill)
        .border(AionShapes.matteHairline, colors.bgFlatHairline, shape)
}