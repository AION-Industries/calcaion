package com.aion.calculator.designsystem.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.aion.calculator.designsystem.glass.GlassStyle
import com.aion.calculator.designsystem.token.AionColors
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * What a key *does*, never what it says.
 *
 * The WinForms calculator this project replaced dispatched on `btn.Text`, and every theme pass that
 * rewrote a caption broke it. Role comes from the composable, so a caption is free to change and
 * `OperatorKey` and `EqualsKey` are not components at all — they are this enum with a different
 * argument.
 *
 * [glassStyle] and [labelStyle] are the two things role decides, and both are tokens rather than
 * numbers: the tier is a [GlassStyle] so the 70/20/10 budget has exactly one writer, and the label
 * is an [AionTypeScale.Style] rather than a `TextStyle` so this enum can be asserted by a JVM test
 * with no composition on the path.
 */
enum class KeyRole(val glassStyle: GlassStyle, val labelStyle: AionTypeScale.Style) {
    NUMBER(GlassStyle.SOLID, AionTypeScale.keyLabel),
    FUNCTION(GlassStyle.SOLID, AionTypeScale.keyLabelFn),
    OPERATOR(GlassStyle.TRANSLUCENT, AionTypeScale.keyLabel),
    DESTRUCTIVE(GlassStyle.SOLID, AionTypeScale.keyLabel),
    EQUALS(GlassStyle.ACCENT, AionTypeScale.keyLabel),
    ;

    /**
     * The tier this role paints in [state], which is its resting tier for two of the three states.
     *
     * **The operator is the one exception:** a held operator is the 10% tier, so its fill and its
     * border are the accent ones, which is the hue half of §4.9's selected cue. `KeyRoleTest` pins
     * that this is the *only* role that moves and `SELECTED` the *only* value that moves it.
     *
     * **This function is the tier, and it is not the whole of a selected key.** The other two of
     * §4.9's three cues — border weight and highlight brightness — are not tier decisions, because
     * [GlassStyle.SOLID] has no border of its own for a weight cue to widen. That is why a selected
     * key gets its border from `borderColourFor`, which every tier is asked about and `SOLID` is the
     * one that needs. So a `SELECTED` `SOLID` key is a cell this system can and does paint —
     * `KeyGallery` renders one per `SOLID` role — and it keeps its own tier while borrowing the accent
     * border. Keeping the tier and taking the border separately is the point: promoting four more
     * roles to `ACCENT` to reach a border would have spent the 10% share five times over.
     */
    fun glassStyleFor(state: KeyState): GlassStyle =
        if (this == OPERATOR && state == KeyState.SELECTED) GlassStyle.ACCENT else glassStyle
}

/**
 * How far a key face's top stop travels from its base colour toward white.
 *
 * The iOS redesign (task 4) retired the flat glass-tier fills on keys for a two-stop
 * vertical gradient: the top stop lightened and the bottom stop darkened, which is
 * what gives a circular key its depth without a highlight band. This constant is the
 * lighten half, and [KEY_FACE_BOTTOM_DARKEN] the darken half; [keyFaceFor] is the only
 * reader, so the face of every role is one function a JVM test can hold.
 */
internal const val KEY_FACE_TOP_LIGHTEN = 0.18f

/** How far a key face's bottom stop travels from its base colour toward black. See [KEY_FACE_TOP_LIGHTEN]. */
internal const val KEY_FACE_BOTTOM_DARKEN = 0.22f

/**
 * How far an **accent** face's top stop travels from its base colour toward black — darkened,
 * where a neutral face's top stop is lightened ([KEY_FACE_TOP_LIGHTEN]).
 *
 * **The accent gradient darkens at both stops because its label is white, and white is the
 * binding constraint.** The palette holds every duo's base fills at ≥3.0:1 under white in the
 * dark theme and ≥4.5:1 in the light one — but the key is drawn as a gradient, so the base is
 * never actually painted, and lightening the top stop 18% toward white drops Flare's `#FF4A1C`
 * to 2.83:1 and Emerald's `#0CA678` to 2.54:1, under the dark bar at the exact pixels the upper
 * glyph strokes sit on. Darkening the top stop 8% instead keeps the top-to-bottom progression
 * — and so the depth — while every duo's worst stop clears its bar with room (`KeyRoleTest`
 * measures both stops of both accent faces, in both themes).
 */
internal const val KEY_FACE_ACCENT_TOP_DARKEN = 0.08f

/**
 * How far the FUNCTION face's stops travel from the theme's colour 1
 * ([AionColors.accentPrimary]) toward white: the top stop further than the bottom,
 * so the face is a pastel tint of the accent with the depth a two-stop gradient
 * gives every other key.
 *
 * **Coloured at the owner's request, and pastel rather than the accent itself
 * because the label stays ink.** A function key is a short word (`arccosh`,
 * `sin`), ordinary text by any definition, so its glyph is held to the 4.5:1 text
 * bar on both stops — and the accent fills themselves measure far under that
 * under black in several duos. Lightening colour 1 toward white by these two
 * fractions keeps every duo in both themes comfortably clear of the bar
 * (`KeyRoleTest` measures both stops of both themes for all four duos) while the
 * hue stays unmistakably the theme's own: the f(x) panel reads as one family
 * tinted by the chosen accent instead of a row of plain grey, and it re-tints
 * itself when the user picks a different duo.
 */
internal const val KEY_FACE_FUNCTION_TOP_LIGHTEN = 0.80f

/** How far the FUNCTION face's bottom stop travels from colour 1 toward white. See [KEY_FACE_FUNCTION_TOP_LIGHTEN]. */
internal const val KEY_FACE_FUNCTION_BOTTOM_LIGHTEN = 0.66f

/**
 * The corner radius a key is drawn with, as a percentage: **50, a circle.**
 *
 * A percentage rather than a dp token because a key's cell is wider than its clamped
 * height (about 80dp against 54–76dp), so a fixed radius would give an ellipse on a
 * tall phone and a stadium on a short one. Fifty percent of the smaller side is a
 * circle in a square cell and a pill in the wide `0` cell — one shape, both right.
 */
internal const val KEY_CIRCLE_PERCENT = 50

/**
 * The alpha of the shadow a key casts: **0.42**, the figure the redesign preview used
 * for the accent keys' coloured shadow. Neutral keys cast the same shadow in black;
 * only the colour differs, so depth is one number across the keypad.
 */
internal const val KEY_SHADOW_ALPHA = 0.42f

/**
 * What a key face is made of: the gradient's two stops, the label's colour, the
 * shadow it casts and the border a selected operator earns.
 *
 * A value returned by [keyFaceFor] rather than colours read at the draw site, so the
 * mapping role → face has exactly one writer and `KeyRoleTest` can pin it for every
 * role under every accent duo in both themes without composing anything.
 */
internal data class KeyFace(
    val top: Color,
    val bottom: Color,
    val label: Color,
    val shadow: Color,
    val shadowAlpha: Float,
    val border: Color?,
)

/**
 * The face a key of this role wears in [state] under [colors] — the redesign's colour
 * rule as one pure function:
 *
 * - **OPERATOR takes colour 1** ([AionColors.accentPrimary]) as a solid fill under the
 *   gradient, white label, and casts that colour as its shadow; [KeyState.SELECTED]
 *   adds the colour-1 border at [KEY_SELECTED_BORDER]'s weight.
 * - **EQUALS takes colour 2** ([AionColors.accentEquals]) the same way.
 * - **NUMBER and DESTRUCTIVE stay neutral** on [AionColors.bgRaised]; the destructive
 *   key keeps the neutral face and only its label changes, as it did under the tiers.
 * - **FUNCTION is a pastel of colour 1** ([AionColors.accentPrimary] lightened
 *   toward white, top stop further than the bottom) with an ink label and a
 *   colour-1 shadow — coloured, but light enough for ink to clear the text bar
 *   on both stops in every duo and theme. See [KEY_FACE_FUNCTION_TOP_LIGHTEN].
 *
 * White on the accent fills is held by the palette's own contract (Task 1 measured
 * every duo's colour 1 and colour 2 at ≥3.0:1 under white in dark and ≥4.5:1 in
 * light) — **and on the gradient stops actually drawn**, which is why the accent faces
 * darken at both stops rather than lightening at the top: `KeyRoleTest` measures white on
 * both stops of both accent faces at the same bars, so returning [Color.White] here
 * creates no new contrast obligation.
 */
internal fun keyFaceFor(role: KeyRole, colors: AionColors, state: KeyState = KeyState.IDLE): KeyFace {
    fun gradient(base: Color) = Pair(
        lerp(base, Color.White, KEY_FACE_TOP_LIGHTEN),
        lerp(base, Color.Black, KEY_FACE_BOTTOM_DARKEN),
    )
    fun accentGradient(base: Color) = Pair(
        lerp(base, Color.Black, KEY_FACE_ACCENT_TOP_DARKEN),
        lerp(base, Color.Black, KEY_FACE_BOTTOM_DARKEN),
    )
    return when (role) {
        KeyRole.OPERATOR -> {
            val (top, bottom) = accentGradient(colors.accentPrimary)
            KeyFace(
                top = top,
                bottom = bottom,
                label = Color.White,
                shadow = colors.accentPrimary,
                shadowAlpha = KEY_SHADOW_ALPHA,
                border = if (state == KeyState.SELECTED) colors.accentPrimary else null,
            )
        }
        KeyRole.EQUALS -> {
            val (top, bottom) = accentGradient(colors.accentEquals)
            KeyFace(
                top = top,
                bottom = bottom,
                label = Color.White,
                shadow = colors.accentEquals,
                shadowAlpha = KEY_SHADOW_ALPHA,
                border = null,
            )
        }
        KeyRole.FUNCTION -> KeyFace(
            top = lerp(colors.accentPrimary, Color.White, KEY_FACE_FUNCTION_TOP_LIGHTEN),
            bottom = lerp(colors.accentPrimary, Color.White, KEY_FACE_FUNCTION_BOTTOM_LIGHTEN),
            label = Color.Black,
            shadow = colors.accentPrimary,
            shadowAlpha = KEY_SHADOW_ALPHA,
            border = null,
        )
        KeyRole.NUMBER, KeyRole.DESTRUCTIVE -> {
            val (top, bottom) = gradient(colors.bgRaised)
            KeyFace(
                top = top,
                bottom = bottom,
                label = if (role == KeyRole.DESTRUCTIVE) colors.statusDestructive else colors.textPrimary,
                shadow = Color.Black,
                shadowAlpha = KEY_SHADOW_ALPHA,
                border = null,
            )
        }
    }
}
