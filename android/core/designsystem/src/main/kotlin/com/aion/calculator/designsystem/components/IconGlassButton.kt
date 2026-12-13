package com.aion.calculator.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.glass.GlassStyle
import com.aion.calculator.designsystem.glass.GlassSurface
import com.aion.calculator.designsystem.glass.rememberPressFraction
import com.aion.calculator.designsystem.token.AionShapes

/**
 * §4.10's minimum touch target, and the side of every icon-only control in this module.
 *
 * A `val` and not a `const val`: `Dp` is an inline value class rather than a primitive, and Kotlin
 * allows neither to a constant. Same reason `glassBorderWidth` and `KEY_SELECTED_BORDER` are values.
 *
 * **48dp is Android's figure and not one shared with iOS.** The 44 that most touch-target guidance
 * quotes is the iOS minimum *in points*; there is no iOS target here, and 44dp would be below this
 * project's own floor. `internal` rather than private because three components now share it, and
 * because a floor nothing can fail on is a floor that will be edited down by whoever notices it last.
 */
internal val AION_ICON_BUTTON_SIZE: Dp = 48.dp

/**
 * A toolbar button's press scale, and it is **a separate figure from [KEY_PRESS_SCALE] on purpose.**
 *
 * The keypad's 0.96 is a 4% shrink on a surface roughly 58dp tall and 100dp wide. The same 4% on a
 * 48dp square is a proportionally larger move for a control that reads as a small target, and the
 * tier here is the 20% one, which §7 weights *below* the keypad's own. A shared constant would have
 * meant a second component's press strength was decided by the keypad's, which is the "a 48dp toolbar
 * button that shrinks to 0.96 would be a second component inventing its own" argument this file used
 * to make against having a press at all — now made properly, with a number of its own.
 */
internal const val ICON_PRESS_SCALE = 0.94f

/**
 * A 48dp glass square whose only name is a name for its action.
 *
 * [contentDescription] is **required and not defaulted**, because §4.10 requires every control to
 * name the action rather than the glyph, and a control that can only be labelled by its glyph is a
 * control that ships inaccessible. The slot is the picture and nothing else: `clickable` merges
 * descendant semantics into this node, so **anything passed to [content] must carry a `null`
 * description** — [ThemeToggle] passes `null` for exactly that reason, and a described glyph here
 * would compete with the name above it for what a screen reader says out loud.
 *
 * The box is [AION_ICON_BUTTON_SIZE] and nothing inside it can grow or shrink, so a press cannot
 * move the layout. The external UI/UX guidance this task consulted asks for a press to change
 * colour, opacity or elevation rather than bounds, and a fixed side makes that structural rather
 * than a convention somebody has to remember.
 *
 * **The two modifiers sit at two different levels, and neither is where it first reads best.**
 * [enabled] is applied to the [modifier] handed to [GlassSurface], because the surface's fill, glow,
 * border and top highlight are all drawn on *that* chain — an alpha inside the content box would
 * fade the glyph and leave the glass at full strength, which is not §4.9's "opacity 40%".
 * [clickable] is on the content box instead, because the one it used to carry — the default ripple
 * from `LocalIndication` — draws *after* the clip, and a 16dp-cornered button with a square ripple
 * over its corners is a visible defect. `CalculatorKey` puts both of its press treatments ahead of
 * its clip, and that is the opposite arrangement for a different reason: a key passes
 * `indication = null` and has no ripple to clip.
 *
 * **This button used to have no press treatment of the system's at all, and that has changed.** The
 * argument against one was that a 48dp toolbar button should not shrink to the keypad's 0.96, since
 * §4.9's scale and brighten are "the keypad's" and a second component inventing its own is how two
 * components drift apart. That argument was correct about the *number* and wrong about the
 * *absence*: a button with only a ripple is a button whose press is Compose's default rather than
 * this design system's, and a translucent ripple over a translucent fill is a wash rather than a
 * treatment. So it now takes the same treatment as a key — the shared [rememberPressFraction], the
 * same fill tint — with [ICON_PRESS_SCALE] of its own for the scale, and the ripple is gone so the
 * two do not stack. The old objection is answered by giving the component its own figure rather than
 * by leaving it out.
 *
 * The disabled treatment is §4.9's 40% through [KEY_DISABLED_ALPHA] — **the key's own constant and
 * not a second `0.4f` written here.** That figure is already pinned by `KeyRoleTest`, so a button
 * cannot drift from the keys and no new number enters the module. §4.9's other half, "glow removed",
 * is vacuous on this tier rather than omitted: only `ACCENT` declares a glow, and this is the 20%
 * tier because a control repeated in a toolbar is not worth the 10% share or the 70% one's weight.
 *
 * **The disabled *state* is published by [clickable] and not by this file.** `enabled = false` is
 * what makes `AbstractClickableNode.applySemantics` call `disabled()` and gate the pointer input
 * (`foundation/Clickable.kt` in 1.7.0), so a second copy of it here would be a second
 * implementation of a contract this module does not own — which is the same hole the thumb's alpha
 * was about.
 */
@Composable
fun IconGlassButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = rememberPressFraction(pressed)
    val travelPx = with(LocalDensity.current) { KEY_PRESS_TRAVEL.toPx() }
    GlassSurface(
        style = GlassStyle.TRANSLUCENT,
        modifier = modifier
            // Ahead of the clip and the body's four draws, which is the only place a disabled button
            // can dim its own glass. `.then` rather than an unconditional layer because an enabled
            // button needs no layer and a toolbar of them would pay for one anyway.
            .then(if (enabled) Modifier else Modifier.alpha(KEY_DISABLED_ALPHA))
            // The scale reads the same fraction as the fill tint, on the shared surface rather than
            // the content box, so the glass and the scale move as one object. Ahead of the clip, so
            // the 16dp corner scales with the button.
            .graphicsLayer {
                scaleX = 1f + (ICON_PRESS_SCALE - 1f) * press
                scaleY = 1f + (ICON_PRESS_SCALE - 1f) * press
                // The same 1dp sink a key takes ([KEY_PRESS_TRAVEL]), off the same fraction, so a
                // toolbar button goes down under the finger the way a key does rather than merely
                // shrinking in place.
                translationY = travelPx * press
            }
            .size(AION_ICON_BUTTON_SIZE),
        shape = RoundedCornerShape(AionShapes.iconButton),
        press = if (enabled) press else 0f,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interaction,
                    // `indication = null`, as on the key. This used to be Compose's own ripple and
                    // the argument for that was the one below; see the KDoc for what changed.
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                )
                .semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
