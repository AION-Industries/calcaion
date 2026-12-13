package com.aion.calculator.designsystem.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion

/**
 * Matte revision: the aurora is drawn as three soft radial blobs and nothing samples or
 * blurs it. Surfaces are opaque, so the accent colour shows in the background itself —
 * top-right and bottom-left, at preview strength — instead of being read through glass.
 */

/**
 * The three aurora blobs, drifting, registered as a Haze source so an [GlassStyle.ACCENT]
 * surface can blur them.
 *
 * **The blobs are drawn here and only here.** The sharp version is what the background shows;
 * the softened version exists only inside Haze's capture of this node, which an ACCENT surface
 * samples through [aionAuroraBackdrop]. The background itself never draws the blurred copy —
 * if it did, the surface would be blurring pixels already standing behind it and the softness
 * would be worth nothing, which is the same argument the captured-layer version made.
 *
 * The source is registered only where [canBlurBackdrop] holds. Below API 31 there is no
 * platform blur for Haze to run, and registering the source anyway would spend a capture layer
 * per frame to produce a scrim the raised fill in [GlassStyle.effectiveOverlayAlpha] already
 * stands in for. On a device that cannot blur, then, this composable is exactly what it was
 * before Haze: three sharp blobs and content over them.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val colors = AionTheme.colors
    val driftState = auroraDrift()

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                    // Read here, not in the composable body: a read above this line would make
                    // AuroraBackground depend on the animation in the *composition* phase, and the
                    // drift changes every frame — so the whole content subtree below would be
                    // recomposed at 60Hz. Read inside a draw lambda it invalidates draw only.
                    drawAurora(colors, driftState.value)
                },
        ) {
            content()
        }
}

/**
 * The drift phase as a [State], not as a `Float`, and deliberately so — see the read site above.
 *
 * [DRIFT_MIDPOINT] when the system has animation turned off, which puts the violet blob exactly on
 * its own centre and leaves blue and display 0.6% of their own radius off theirs — see
 * [DRIFT_MIDPOINT]. A reduced-motion user gets the aurora in its neutral pose, not a frame caught
 * wherever the loop happened to be when it stopped.
 */
@Composable
private fun auroraDrift(): State<Float> =
    if (motionEnabled) {
        val transition = rememberInfiniteTransition(label = "aurora")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(AionMotion.auroraDriftMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "drift",
        )
    } else {
        remember { mutableStateOf(DRIFT_MIDPOINT) }
    }

/**
 * Matte revision: a no-op. No surface samples or blurs the aurora any more; the opaque
 * fills simply sit over the blobs, and the accent colour reads in the background itself.
 * Kept as the one name the surface chain used so call sites do not change shape.
 */
@Composable
internal fun Modifier.aionAuroraBackdrop(): Modifier = this
