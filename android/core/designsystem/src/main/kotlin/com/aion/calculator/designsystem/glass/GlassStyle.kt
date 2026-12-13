package com.aion.calculator.designsystem.glass

/**
 * The three tiers of the 70/20/10 surface budget. Spec §7.
 *
 * [blursBackdrop] and [glows] exist as properties rather than as call sites so that a test can
 * assert the cheap tiers stay cheap. Twenty keys each allocating a render effect is a frame-rate
 * problem, not a styling one, and a bloom on a key that is supposed to be opaque is the same kind of
 * mistake wearing a different hat.
 */
enum class GlassStyle(val overlayAlpha: Float?, val blursBackdrop: Boolean, val glows: Boolean) {
    /**
     * 70%. `bg.raised`, no border, and nothing beyond the layer the surface already has for its
     * own `clip` — no render effect, no offscreen rasterisation, one fill.
     */
    SOLID(null, false, false),

    /** 20%. Matte revision: an opaque raised fill with a 1dp white border at 9% — no
     * translucency, no backdrop blur, no sheen. */
    TRANSLUCENT(0.06f, false, false),

    /** 10%. Matte revision: an opaque raised fill with an accent border at 34%. The tier keeps
     * its name and its border so selected states still signal by hue, but it no longer blurs
     * or glows — the app is matte now, and the accent shows in the background instead. */
    ACCENT(0.16f, false, false),
    ;

    /**
     * The alpha to actually paint. When [canBlur] is false the backdrop is never blurred, so the
     * fill carries the surface on its own and is raised — otherwise the glass collapses into
     * washed-out translucency, which spec §4.3 names as the failure.
     */
    fun effectiveOverlayAlpha(canBlur: Boolean): Float =
        overlayAlpha?.let { if (canBlur) it else it * BLURLESS_COMPENSATION } ?: 0f

    private companion object {
        /**
         * How much stronger a fill is where there is no blur to carry it. No spec numbers it, so it
         * is a constant of this file — and `GlassStyleTest` pins the value it produces, because a
         * change here would otherwise be silent on every surface on every device below API 31.
         */
        const val BLURLESS_COMPENSATION = 1.6f
    }
}
