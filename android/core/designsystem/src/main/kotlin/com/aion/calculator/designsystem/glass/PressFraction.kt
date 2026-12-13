package com.aion.calculator.designsystem.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion

/**
 * The one animated press fraction in the system, as a `0f..1f` value.
 *
 * Every pressable surface in this module reads its scale and its fill from the number this returns,
 * and there is no second implementation of it. That is the whole reason it exists as a function: the
 * press treatment was originally written inline in `CalculatorKey` and then needed on the toolbar
 * buttons, the mode segments and the display's action row, and **four copies of an `Animatable`, a
 * `LaunchedEffect` and a three-way spec choice is four places for the reduced-motion gate to be
 * forgotten in.** One function, one gate, and a surface cannot acquire a press that behaves
 * differently from its neighbour's.
 *
 * **The two directions are separate tokens and the reason is structural.** `animateFloatAsState` takes
 * one `animationSpec` for both directions, so a 170ms press and a 260ms release cannot both exist in
 * it; `animateTo` is handed the right spec per direction instead. The asymmetry is the point — a
 * release that snaps back faster than the press went down reads as a rebound rather than a surface
 * settling. `AionMotionTest` asserts the ordering rather than two independent ceilings, because a
 * future edit that inverted it would still pass a 450ms check and would be wrong.
 *
 * **Reduced motion replaces the animation and not the target**, per §6.3: `snap()` still applies the
 * value, so a user who has asked for less motion gets a surface that acknowledges a press, instantly.
 * Gating on `motionEnabled` instead — returning a constant — would leave them pressing a dead
 * rectangle, which is the opposite of what the setting is for.
 */
@Composable
internal fun rememberPressFraction(pressed: Boolean): Float {
    val motion = motionEnabled
    val press = remember { Animatable(0f) }
    LaunchedEffect(pressed) {
        val spec: AnimationSpec<Float> = when {
            !motion -> snap()
            pressed -> AionMotion.pressTighten
            else -> AionMotion.pressRelease
        }
        press.animateTo(if (pressed) 1f else 0f, spec)
    }
    return press.value
}
