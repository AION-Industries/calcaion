package com.aion.calculator.designsystem

import androidx.compose.ui.graphics.Color
import com.aion.calculator.designsystem.token.AionColors

/**
 * WCAG 2.1 contrast between a foreground and an **opaque, already-composited** backdrop.
 *
 * A `Color` with an alpha has no contrast ratio on its own — the number only exists relative to a
 * backdrop. Every text token in this design system is translucent, so the foreground is composited
 * onto the backdrop before it is measured; that is the difference between measuring the design and
 * measuring a fiction.
 *
 * The backdrop is the other half of that problem and is **required** to be opaque rather than
 * composited here, because a translucent backdrop has no ratio either: it needs to know what is
 * behind it, and this function is not given a second backdrop to composite against. Reading its raw
 * channels would measure it at full opacity, which for the one translucent backdrop this palette
 * has — a light `bg.raised` under dark labels — overstates the ratio, on the very token with the
 * least room to spare. So it is rejected, and [solidKeyFace] is the way to get the surface a
 * translucent backdrop actually paints on.
 */
internal object Contrast {

    private fun linearise(channel: Int): Double {
        val s = channel / 255.0
        return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }

    private fun luminance(c: Color): Double {
        fun ch(v: Float) = (v * 255.0).toInt().coerceIn(0, 255)
        return 0.2126 * linearise(ch(c.red)) + 0.7152 * linearise(ch(c.green)) + 0.0722 * linearise(ch(c.blue))
    }

    /**
     * [fg] at [alpha] over the **opaque** [bg], as one eight-bit-quantised surface.
     *
     * **Public rather than private because the scrim's own test needs the field it darkens.**
     * `AionPaletteTest` asserts that `bg.scrim` over `bg.base` is below the backdrop in every channel,
     * and it must composite through the same arithmetic `ratio` measures with — a second copy of
     * `fg * a + bg * (1 - a)` in a test file is a second answer to "what does this scrim render as", which
     * is the objection this whole object exists against.
     */
    fun composite(fg: Color, alpha: Float, bg: Color): Color =
        Color(
            red = fg.red * alpha + bg.red * (1f - alpha),
            green = fg.green * alpha + bg.green * (1f - alpha),
            blue = fg.blue * alpha + bg.blue * (1f - alpha),
            alpha = 1f,
        )

    /**
     * The surface a `GlassStyle.SOLID` key is actually painted: `bg.raised` over `bg.base`.
     *
     * It is defined once, here, so the test and the palette's own comments reason about one
     * surface. In the dark theme `bg.raised` is already opaque and this is it unchanged; in the
     * light theme it is white @76% and the result is *lighter* than `bg.base` — which is why
     * `bg.base` is measured alongside it rather than instead of it.
     */
    fun solidKeyFace(colors: AionColors): Color = composite(colors.bgRaised, colors.bgRaised.alpha, colors.bgBase)

    fun ratio(foreground: Color, background: Color): Double {
        require(background.alpha >= 1f) {
            "backdrop alpha is ${background.alpha}, so it has no contrast ratio until it is composited " +
                "over something. Pass the composited surface, or use solidKeyFace(colors)."
        }
        val composited = composite(foreground, foreground.alpha, background)
        val l1 = luminance(composited)
        val l2 = luminance(background)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
