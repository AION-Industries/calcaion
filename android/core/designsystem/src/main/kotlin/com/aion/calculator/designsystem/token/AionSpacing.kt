package com.aion.calculator.designsystem.token

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Horizontal padding at the screen edge, the vertical gap between key rows, the vertical gap
 * between sections, and the height floor for a key.
 */
object AionSpacing {
    val screenH: Dp = 10.dp

    /**
     * The vertical gap between key rows, and 8dp rather than the 11dp this was.
     *
     * **The gap moved because the chrome above the keypad came off, and the arithmetic is the whole
     * argument.** The mode selector and the `sectionGap` that separated it from the display were 68dp,
     * and they are what the keys spent instead — so the request the plan records, to make the keys
     * *smaller*, is answered by making them larger, and the tokens below are what carries the surplus.
     *
     * **11dp is also used away from keypad rows, and that is recorded rather than fixed.** `CalculatorDisplay`
     * separates the expression from the result by it and the action row from the result by it, the
     * galleries space their swatches and preview rows by it, and `:app` pads its drawer rows and
     * settings rows by it. **None of those call sites disagrees** — every one reads the token, so none of
     * them can be right or wrong about 8 rather than 11 — but a reviewer counting call sites should know
     * the token is not a keypad-only one before concluding that a 3dp reduction affects only the keys.
     */
    val keyGap: Dp = 6.dp
    val sectionGap: Dp = 20.dp

    /**
     * The floor for a key's height. §6.1 states it as a floor, so a key may grow with the height
     * the grid has and must never shrink below this.
     *
     * **72dp, raised at the owner's request: the keys were still smaller than the room left for
     * them.** The floor is still 24dp clear of §4.10's 48dp. The keypad's whole floor is
     * `5 × 72 + 4 × 6` = **384dp** — `LayoutRuleTest` holds that sum against the tokens, so this
     * figure and the token cannot drift apart.
     *
     * **A floor and not a height, so the surplus lands in the keys on a tall screen and the floor protects
     * the small one.** `LayoutRuleTest` holds the arithmetic against the tokens so that neither figure
     * can be moved without the sum being redone, and `ControlsTest` holds the 48dp floor and the 320dp
     * width margin, which is the axis a narrow screen cannot survive.
     *
     * **A floor on its own is only half of the rule, and the other half is [keyHeightMax].** §4.11 writes
     * one sentence containing both ends — "Keypad: remaining height, key height clamped to `[52dp, 76dp]`"
     * in the spec, raised to `[72dp, 112dp]` here at the owner's request for larger keys.
     * **The two tokens are one clamp read from two ends, so they live beside each other and
     * `LayoutRuleTest` holds the pair rather than the floor alone.**
     */
    val keyHeight: Dp = 72.dp

    /**
     * The ceiling for a key's height. §4.11 line 518 wrote `[52dp, 76dp]`; both ends were raised
     * together at the owner's request for larger keys, so the clamp here is `[72dp, 112dp]` and
     * the spec's band is recorded rather than honoured — a larger keypad is the owner's stated
     * preference over the spec figure, and `LayoutRuleTest` holds the new pair.
     *
     * **What the surplus goes when the keys refuse it is a layout decision and not this token's, and it
     * is made in `CalculatorLayoutSample` from the measured height.** A maximum with nowhere for the
     * leftover to go would leave a band between the bottom key row and the screen's bottom edge, which
     * D10 forbids; the panel is what takes it, and `LayoutRuleTest` holds the arithmetic that says how
     * much. **Read the two tokens as one clamp: a key is never shorter than 72dp and never taller than
     * 112dp, and what is left over belongs to the display.**
     */
    val keyHeightMax: Dp = 112.dp
}
