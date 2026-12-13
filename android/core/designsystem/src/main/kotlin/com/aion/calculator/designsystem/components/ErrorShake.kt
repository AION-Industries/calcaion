package com.aion.calculator.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.TweenSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionMotion.ERROR_SHAKE_CYCLES
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * How far the errored result travels either side of centre, from §4.9's Error row — "coral tint on
 * the result, 3-cycle 8dp horizontal shake, `tween(280)`". That row is §4.9 Interaction states, not
 * §4.11 Responsive behaviour, which is where later notes in this project have pointed for it.
 *
 * **8dp, and the motion guidance's ±10–15px does not argue for changing it.** That figure is a
 * nominal-density one — it is written in pixels, against a screen of unknown density — while dp is
 * density-independent, so on a 3× device this is 24px and the guidance's own band is met with room to
 * spare. The two are not comparable as written, and the figure that *is* comparable is the spec's.
 * Recorded here because a later reader who notices 8 against a 10–15 in a guide should find that
 * this was weighed rather than missed.
 */
internal val ERROR_SHAKE_AMPLITUDE: Dp = 8.dp

/**
 * The horizontal offset for a phase of the shake, in pixels.
 *
 * **[ERROR_SHAKE_CYCLES] cycles inside one sweep of the phase.** §7.3's ruling is `tween(300)` with
 * two cycles at 150ms each *and 300ms in total*, so the token's own duration is the length of the
 * whole shake and the two oscillations are carried inside that single sweep — the frequency here is
 * therefore [ERROR_SHAKE_CYCLES] per unit of phase, not one.
 *
 * That is what puts the extremes at `(2k + 1) / (4 × cycles)` — the eighths 0.125, 0.375, 0.625 and
 * 0.875 for two cycles — rather than at the quarters. At a quarter of a two-cycle wave the wave is
 * *at the centre*, not at an extreme, so the quarters pin the opposite of what a shake is: the
 * extremes are where the offset is at the amplitude, and the trace between them is
 * centre → right → centre → left → centre, twice over.
 *
 * **Both ends of the sweep are the centre, so the easing's zero derivative lands where it should.**
 * The phase leaves 0 and arrives at 1 at rest, which is what makes the shake begin from rest and
 * settle into it rather than cut.
 *
 * **[phase] is clamped, not trusted.** It is driven by an `Animatable`, and `sin` extrapolates
 * rather than saturating, so a phase a hair past 1 would throw the element out to nearly the full
 * amplitude again on the far side, after the shake had finished. Both ends are the centre, so the
 * clamp turns a mid-frame overshoot into no offset at all — see `ErrorShakeTest`.
 *
 * It is a plain function and not a `@Composable` because this module has `junit` and nothing else —
 * no `ui-test` — so a composable here is a function no JVM test can call. This is the shape Task 6's
 * `insertKeyFor` uses: the decision is pure, the caller is thin.
 */
internal fun errorShakeOffsetPx(phase: Float, amplitudePx: Float): Int {
    val t = phase.coerceIn(0f, 1f)
    // A turn per cycle, in radians, times the cycle count, so one sweep carries ERROR_SHAKE_CYCLES
    // of them. Rounded rather than truncated because `toInt` cuts toward zero, so it would shave the
    // tail off every offset on the left and keep it on the right — an asymmetric, lopsided shake. At
    // the extreme phases the sine is exactly ±1.0f in Float, so the two agree there; they differ
    // elsewhere in the sweep, and no test here distinguishes them.
    return (sin(t * ERROR_SHAKE_CYCLES * 2f * PI.toFloat()) * amplitudePx).roundToInt()
}

/**
 * The spec the shake animates with: **[AionMotion.errorShake] itself**.
 *
 * It is returned rather than written at the call site because that is the only way a JVM test can
 * see it. The plan's version of this shake read the token's `durationMillis` and built its own
 * `tween(duration, easing = LinearEasing)` — the same failure one level deeper, since a component
 * that takes a token's number and discards the rest of it has not consumed the token at all, and a
 * test pinned on the duration would have been green for it. A one-line function is what makes the
 * choice checkable; `ErrorShakeTest` pins the identity and the easing, and a rebuild fails both.
 *
 * **The return type is what keeps the shake bounded.** It is `TweenSpec<Float>`, and neither
 * `repeatable` nor `infiniteRepeatable` produces a `TweenSpec` — they return
 * `DurationBasedAnimationSpec` and `InfiniteRepeatableSpec` — so a loop cannot be introduced at the
 * one place this file could hide one without failing to compile. An endless shake is the plan's
 * version of this and is a defect: it moves the result for as long as the error is showing, and
 * makes the token the length of one oscillation of a loop with no end.
 */
internal fun errorShakeSpec(): TweenSpec<Float> = AionMotion.errorShake

/**
 * Shakes whatever this is applied to sideways, for as long as [shake] is true.
 *
 * **This file is the consumer `AionMotion.errorShake` had never had.** Until now `errorShake` was a
 * declared token with no reader anywhere in the module, held in place only by `AionMotionTest`'s
 * check that it sits inside the 450ms ceiling — and a duration check cannot tell a token that works
 * from a token nothing draws. There is one consumer now, and a reader can verify that: [errorShakeSpec]
 * hands the token itself to the animation, and `ErrorShakeTest` pins that identity and the easing.
 *
 * **Motion is a gate on composing the animation at all, not a branch inside it.** With `motion` false
 * the transition is never created, because the alternative — running an animation and choosing a
 * constant zero out of it — recomposes every frame forever, to produce nothing, for as long as the
 * error is showing. Per §4.3 `false` means no animation and **not** no treatment: the coral tint is
 * the caller's, it is not this modifier's to apply, and it is what carries the information when
 * motion is off.
 *
 * [shake] is a gate for the same reason and for a second one: the transition is created on the way
 * into `true`, so each error gets its own `Animatable` at 0 and the shake replays from rest rather
 * than resuming wherever the last one stopped.
 *
 * The phase is read inside `graphicsLayer`'s block rather than in the body above it, so each frame
 * re-runs the layer and not the composition. No JVM test can see that choice — the whole of it is
 * in a `@Composable` — so what holds it is that [errorShakeOffsetPx] takes the phase as an argument
 * and is therefore a call made per frame, inside the lambda, rather than a value computed once.
 */
@Composable
fun Modifier.errorShakeOffset(shake: Boolean, motion: Boolean): Modifier {
    if (!shake || !motion) return this
    val phase = rememberErrorShakePhase()
    val amplitudePx = with(LocalDensity.current) { ERROR_SHAKE_AMPLITUDE.toPx() }
    return graphicsLayer { translationX = errorShakeOffsetPx(phase.value, amplitudePx).toFloat() }
}

/**
 * The shake's phase, swept 0 to 1 exactly once — and **that one sweep is the whole shake.**
 *
 * **One run of the token, not the token once per cycle.** §7.3 rules 300ms for the shake in total
 * with two cycles at 150ms each, so [AionMotion.errorShake] runs once and
 * [errorShakeOffsetPx] carries [ERROR_SHAKE_CYCLES] cycles inside the sweep. Running the token once
 * per cycle — `repeatable(animation = errorShakeSpec(), iterations = ERROR_SHAKE_CYCLES)` — makes
 * the shake 600ms, twice §7.3's total, and is redundant besides: joining two cycles at a shared
 * endpoint restarts the phase, so both halves are the same motion and the join is invisible. A
 * repeat is not what turns one sweep into two shakes here; the frequency is.
 */
@Composable
private fun rememberErrorShakePhase(): State<Float> {
    val phase = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        phase.animateTo(targetValue = 1f, animationSpec = errorShakeSpec())
    }
    return phase.asState()
}
