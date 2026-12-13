package com.aion.calculator.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion

/**
 * Where the incoming glyph starts its scale on a theme change: **0.8**.
 *
 * Named for the same reason `UNIT_PROMOTE_INITIAL_SCALE` is: a scale written inline at the call
 * site cannot be held against the "moves nothing" claim in this file's KDoc. The glyph is a
 * 24dp icon in a 48dp box in both states, so an entrance from four-fifths size reads as the
 * destination settling in without the button's bounds being asked to move — the layout half of
 * the claim above is the box, and this is the draw half.
 */
internal const val THEME_GLYPH_INITIAL_SCALE = 0.8f

/**
 * Dark to light, as a glass button whose name is the action it will perform.
 *
 * The name is the *destination* and not the current state: "Switch to light theme" tells a screen
 * reader what pressing it does, and the current state is what the glyph and the theme already show.
 * The one exception is §4.9's "never colour alone", which a theme control satisfies structurally:
 * the glyph is a different shape as well as a different colour, so nothing here depends on the
 * tint to say which theme is live.
 *
 * **What this component guarantees is that the swap moves nothing.** The claim this was written
 * against was that the two glyphs "have different intrinsic dimensions", and that is false:
 * `Icons.Filled.LightMode` and `Icons.Filled.DarkMode` are both 24×24 viewports with a 24×24 default
 * size, read out of the compiled vectors rather than assumed, and `ControlsTest` pins all four
 * numbers. The [Icon] is therefore 24dp in either state, centred in the same fixed
 * [AION_ICON_BUTTON_SIZE] box at the same offset, and the button's bounds are identical before and
 * after. The external UI/UX guidance this task consulted asks a state change to move colour, opacity
 * or elevation rather than bounds; here the bounds are a constant two levels down in
 * [IconGlassButton] and the *layout* half of that rule holds by measurement.
 *
 * **What it does not guarantee is equal optical weight, and the difference between those two
 * sentences is the whole finding.** Same box, different artwork: a filled sun and a crescent are
 * different amounts of ink inside the same 24dp, so centred they can still read at different weights
 * across a theme change. Nothing here corrects for it, because correcting it would mean scaling or
 * nudging one of them — a decision about the icon set rather than about this component, and one that
 * would put a per-glyph size constant into a file whose job is to hold none. **It is not measured
 * either**, and the reason is worth writing down: a `PathNode` carries an arc's endpoint and its two
 * sweep flags but not its radii, so a bounding box computed from a node list would understate a
 * crescent built from radius-9 arcs and would be a number this module had no way to trust. This
 * gallery has never been rendered, so the caveat stands as a caveat.
 *
 * [mode] is a parameter rather than [AionTheme.mode] so the control can be composed against either
 * mode — a gallery row, a screenshot, a test — without a nested theme having to provide it. Nothing
 * here reads the theme's own mode, so it is the caller's job to keep the two agreeing; a caller that
 * passed a different one would get a glyph and a spoken name that both disagree with what is on
 * screen, and that is worth catching at the call site where it is visible.
 *
 * `contentDescription = null` on the [Icon] is deliberate and not an omission: [IconGlassButton] has
 * already named the action, and an icon that repeats it makes TalkBack read the action twice.
 *
 * The two questions — which glyph, and what it is called — are [themeGlyphFor] and
 * [themeToggleLabelFor] rather than two `if`s inline, because they are the part of this control a
 * JVM test can reach and **the direction is the bug that is available here**: a toggle wired the
 * wrong way round still looks like a theme toggle and still does the right thing when pressed, and
 * nothing about the screen shows that it is describing the theme it is already in. `ControlsTest`
 * reads both branches.
 */
@Composable
fun ThemeToggle(mode: ThemeMode, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AionTheme.colors
    val motion = motionEnabled
    IconGlassButton(
        contentDescription = themeToggleLabelFor(mode),
        onClick = onToggle,
        modifier = modifier,
    ) {
        // **The glyph change is animated, and the bounds are not.** The KDoc above pins that both
        // glyphs are 24dp in the same fixed box, so a cross-fade with a small scale-in is free to
        // move the draw without touching the layout claim: the incoming sun or crescent settles
        // from [THEME_GLYPH_INITIAL_SCALE] while the outgoing one leaves faster, on the converter
        // promotion's own token — a label saying *changed* rather than a screen saying *moved*.
        // Under reduced motion both halves are `None` and the glyph swaps outright, which is the
        // `None` spelling a `transitionSpec` takes, per `PromotedUnitLabel`'s arrangement.
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                if (motion) {
                    (fadeIn(AionMotion.unitPromote) +
                        scaleIn(
                            animationSpec = AionMotion.unitPromote,
                            initialScale = THEME_GLYPH_INITIAL_SCALE,
                        )).togetherWith(fadeOut(AionMotion.panelExit))
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            label = "themeGlyph",
        ) { targetMode ->
            Icon(
                imageVector = themeGlyphFor(targetMode),
                contentDescription = null,
                tint = colors.textSecondary,
            )
        }
    }
}

/**
 * The glyph that names the theme this toggle would switch *to*.
 *
 * So dark shows a sun, and light shows a moon: the glyph is the destination, matching the name in
 * [themeToggleLabelFor]. Reading the current state off the glyph instead is the mistake, and it is
 * the one a test can catch — the two are the same direction of travel and a wrong branch breaks
 * both at once.
 *
 * Not `@Composable` and not cached: a `when` over a two-value enum, and `Icons.Filled.LightMode` is
 * a static field behind a getter.
 */
internal fun themeGlyphFor(mode: ThemeMode): ImageVector = when (mode) {
    ThemeMode.DARK -> Icons.Filled.LightMode
    ThemeMode.LIGHT -> Icons.Filled.DarkMode
}

/**
 * The name of the same destination, in words: the action rather than the glyph, per §4.10.
 *
 * A screen reader user has the name and not the glyph, so for them this string *is* the control's
 * appearance — a toggle that said "dark theme" on a dark screen would be naming the state rather
 * than the action, and pressing it would appear to do nothing.
 */
internal fun themeToggleLabelFor(mode: ThemeMode): String = when (mode) {
    ThemeMode.DARK -> "Switch to light theme"
    ThemeMode.LIGHT -> "Switch to dark theme"
}
