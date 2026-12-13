package com.aion.calculator.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * How far the panel travels on its way in, and on its way out.
 *
 * **12dp, and the motion guidance's own "10-15px" is why it is not 10 or 15.** That band is written
 * in *pixels* at nominal density, while a `Dp` is density-independent — the same objection
 * [ErrorShake]'s 8dp records and answers for the error shake, and it answers identically here: on a
 * 3x device 12dp is 36px, comfortably inside a band a reader would apply to a much larger movement.
 * **The two figures are not comparable as written, and the one that is comparable is the design's.**
 *
 * **12 rather than the shake's 8 because the two things are different sizes.** A shake is a
 * correction to something already in place and reads at 8dp because the eye is already on it; this is
 * an arrival, and at 8dp on a panel 240dp tall the travel would be a third of one key's gap — a shift
 * too small to read as motion at all, which is the defect the plan's own "moves a short distance"
 * is guarding against rather than asking for.
 *
 * **It is a `val` and not a literal in the layer because nothing in a composable may name a
 * measurement.** That rule is what makes the table in `AionMotion` auditable at all; this number is
 * the same kind of value and it lives beside the panel rather than inside `AionMotion` because no
 * other component animates it.
 */
internal val AION_PANEL_TRAVEL: Dp = 12.dp

/**
 * The panel's drawn state at one point in its transition: how opaque it is, and how far it is from
 * where it rests.
 *
 * **Two properties, and that is the guidance's own "polished" threshold rather than a number reached
 * by stopping.** Design spec Ruling 4 asks for a short travel and a fade and says a third would be
 * noise for something this small. A scale would be the obvious third: it is the treatment every press
 * in this module already has, and putting it on a panel that arrives over sixteen keys would make the
 * same gesture mean two different things at two sizes.
 *
 * **Both halves move together and neither is derived from the other,** so the two properties are one
 * answer in one value rather than two numbers a caller could mix.
 */
internal data class PanelPresentation(
    /** `0f` off the screen, `1f` fully arrived. Never outside `0f..1f`. */
    val alpha: Float,
    /** The distance from rest: [AION_PANEL_TRAVEL] before the panel arrives, `0.dp` once it has. */
    val offset: Dp,
)

/**
 * The panel's [PanelPresentation] at [progress] — a `0f..1f` fraction where `1f` is fully arrived.
 *
 * **A pure function, and it is a function because this is the only half of the panel's motion a JVM
 * test in this module can reach.** There is no `ui-test` here and none may be added, so the animation
 * itself is a device; but *which* value means arrived, *which* means travelling, and what reduced
 * motion does to each are three numbers, and a pure function is where a decision becomes a value
 * somebody can assert rather than a line somebody has to notice. `KeyGridPopupTest` reads all three.
 *
 * **The reduced-motion half removes the travel and not the alpha, and that is the requirement §4.3
 * states and the easiest one in this task to implement backwards.** `alpha` is [progress] whatever the
 * flag says, so a user who has asked for less motion gets a fully drawn panel and a fully drawn scrim;
 * only the *movement* is withdrawn. **Reading the flag the other way — gating the pair — would leave a
 * reduced-motion user pressing `f(x)` and getting nothing at all,** which is the failure
 * `rememberPressFraction`'s KDoc names for the press treatment and the reason it answers with `snap()`
 * rather than a constant.
 *
 * **The offset is zero under reduced motion even though the transition is already instant, and the
 * duplication is deliberate.** `KeyGridPopup` passes `snap()` when motion is off, which means [progress]
 * never takes an intermediate value and the travel is never on screen anyway — so this arm is not what
 * delivers the requirement. **It is what keeps it true**, for a caller that drives [progress] itself:
 * the guarantee is in the value that computes the drawing, not in a spec one call site happens to
 * choose, and a test can read it there.
 *
 * **[progress] is clamped rather than trusted, for the reason `pressFillFor` clamps.** It is driven by
 * an `Animatable` a spec governs, and `1f - progress` extrapolates rather than saturates — an
 * overshoot would fling the panel past its rest position on the far side instead of stopping there.
 * Both ends clamp: a fraction below zero would put a panel that is already off the screen further off
 * it, and a fraction above one would put a fully-arrived panel above its rest position, which reads as
 * a bounce that no easing here asks for.
 */
internal fun panelPresentation(progress: Float, motion: Boolean): PanelPresentation {
    val arrived = progress.coerceIn(0f, 1f)
    return PanelPresentation(
        alpha = arrived,
        offset = if (motion) AION_PANEL_TRAVEL * (1f - arrived) else 0.dp,
    )
}

/**
 * The spec the panel arrives with: **[AionMotion.panelEnter] itself**, not a rebuild of it.
 *
 * **Returned rather than written at the call site because that is the only way a JVM test can see the
 * choice**, and it is the arrangement `ErrorShake` already established with `errorShakeSpec`. The
 * alternative reads the token's `durationMillis` and builds its own `tween` — the same failure one
 * level deeper, since a component that takes a token's number and discards the rest of it has not
 * consumed the token at all, and a test pinned on the duration stays green for it. **`KeyGridPopupTest`
 * pins this identity, the easing's *direction* and the 200/140 asymmetry.**
 *
 * **The `TweenSpec<Float>` return type is load-bearing rather than incidental.** Neither `repeatable`
 * nor `infiniteRepeatable` produces a `TweenSpec`, so a loop cannot be introduced at the one place
 * this file could hide one without failing to compile. A panel that faded in and out for as long as
 * `f(x)` was open would be a defect, and this is the line that makes it a compile error.
 */
internal fun panelEnterSpec(): TweenSpec<Float> = AionMotion.panelEnter

/**
 * The spec the panel leaves with: **[AionMotion.panelExit] itself**, for every reason
 * [panelEnterSpec] gives and one more.
 *
 * **The more is that the two directions cannot be one spec.** `animateFloatAsState` takes a single
 * `animationSpec` for both directions, so a 200ms decelerating entrance and a 140ms accelerating exit
 * cannot both exist in it — which is the same constraint `pressTighten` and `pressRelease` are two
 * tokens for, and the reason this panel drives an `Animatable` and hands `animateTo` a spec per
 * direction rather than reaching for the one-call animation.
 */
internal fun panelExitSpec(): TweenSpec<Float> = AionMotion.panelExit

/**
 * The panel's nominal height for [rowCount] rows: every row at the key floor
 * ([AionSpacing.keyHeight]), the gaps between them, and the panel's own padding
 * on both ends — which is `keyGap` top and bottom, the padding the `Column`
 * below applies.
 *
 * **A cap and not a height, and the answer to a device failure.** The panel is
 * offered the keypad region's box, whose height is whatever the display leaves
 * the keypad — on the owner's phone 316dp against this figure's 318dp for four
 * rows. The panel therefore takes the smaller of the two: never taller than its
 * nominal size on a tall screen, never taller than the box it is offered on a
 * short one, and — with `growRows` sharing that height across the rows — the
 * shortage lands equally on every row instead of on the last one. See the
 * bottom-inset section of [KeyGridPopup]'s KDoc for the failure this replaces.
 * `KeyGridPopupTest` holds the arithmetic (4 × 72dp + 3 × 6dp + 2 × 6dp =
 * 318dp) against the tokens, so the figure and the tokens cannot drift apart.
 */
internal fun panelHeightFor(rowCount: Int): Dp {
    val rows = rowCount.coerceAtLeast(0)
    val gaps = (rows - 1).coerceAtLeast(0)
    return AionSpacing.keyHeight * rows + AionSpacing.keyGap * (gaps + 2)
}

/**
 * The `f(x)` panel: a matte surface carrying `2nd` and the scientific functions, drawn over the
 * keypad.
 *
 * ## What it is, and what Task 4 left
 *
 * **Presentation and nothing else.** The rows, the two layers and the shift key are
 * [KeyGridPopupContent]'s, which is a model with no Compose in it precisely so that a plain JUnit test
 * could read them. **Every fact about *which* keys the panel carries is therefore already guarded, and
 * everything left here is placement and paint** — which is all that should have been left, and all that
 * could not have come earlier, because a `ui-test` is ruled out for this module.
 *
 * ## The two layers, and both of them are four keys wide and four rows tall throughout
 *
 * **The base layer is `2nd` `(` `)` `10ˣ`, `sin cos tan log`, `ln √ x² π`, `e x^y ! x⁻¹`; `2nd`
 * substitutes `2nd cot sec csc`, `sinh cosh tanh arcsin`, `arccos arctan arccot |x|`, `log_b arcsinh
 * arccosh arctanh` for all four of them.** Its first row used to be **one key short** of the four the
 * rows below it carried,
 * and that shortfall was drawn rather than papered over: `KeyBlock` was handed a declared grid width and
 * padded the short row with empty cells, so the three keys in it were exactly as wide as the twelve
 * below them. **`10ˣ` fills that cell, so the padding pass is deleted and every row of both layers is
 * four keys wide with no empty cell anywhere.**
 *
 * **The second layer was three rows where the base layer was four, so pressing `2nd` made the panel
 * a quarter shorter — under the finger that had pressed it.** It is four rows now: the base layer's own
 * shape, with `log_b` restored and the three inverse hyperbolics beside it. **What this file must
 * preserve is that every cell edge lands on the same column as the key edge underneath in both states**,
 * which is why the base layer's first row had to be filled rather than padded. **A panel of its own
 * column count would be a second grid laid over the keypad's, and the two would disagree at every
 * line** — and a panel that changed its own height when its shift key was pressed is a control that
 * moves under the finger, which is the same complaint about a different axis.
 *
 * ## Anchored to the keypad region, and to no button
 *
 * **[modifier] is the whole of the placement contract, and it is the caller's.** The panel is
 * [Alignment.TopCenter] inside whatever box the caller offers, which is how "over the keypad" is
 * expressed without this file knowing where the keypad is. **There is deliberately no anchor, no caret
 * and no arrow**: a popover tethered to a control reads as belonging to it, and the one-keypad ruling
 * is that `f(x)` opens a *panel* over the keypad rather than a bubble from a button. **A caret on a
 * widget that is not there is worse than no caret.**
 *
 * **Where it lands is a question only a device answers** — the plan names it as one of the two this
 * design could not settle — so it is left to Task 6's `modifier` rather than guessed here, and the
 * alignment inside this box is the one choice that keeps the answer cheap to change.
 *
 * **The caller must offer at least the keypad's width.** [KeyBlock]'s cells are weighted, so the keys
 * are as wide as the box is wide, and `ControlsTest`'s 48dp floor is arithmetic over a four-column
 * grid on a full-width keypad — a narrower box puts the keys below that floor. **This is the panel's
 * own reason to be as wide as the screen's content is.**
 *
 * ## The bottom inset, and why the panel must not take it again
 *
 * **There is deliberately no inset on the panel, and a device failure is the reason.** The panel
 * used to carry `windowInsetsPadding` for the bottom system bar — the right instinct on a surface
 * drawn to the screen's edge. But the panel is not offered the screen: it is offered the *keypad
 * region's* box ([CalculatorLayoutSample]'s `keypadOverlay` slot), and that box already sits above
 * the tab bar, which itself sits above the navigation-area inset `MainActivity` applies. Taking
 * the bottom inset a second time subtracted the three-button navigation height (~48dp) from a box
 * that was already clear of it — and because a `Column` measures its unweighted rows in order,
 * the first three rows took their full 72dp and the fourth was left a sliver. **The inset was
 * double-counted, and the rows it crushed paid for both copies.**
 *
 * **So the panel takes no inset of its own, and the caller owns the distance from the system
 * bars** — which is the same division `sampleInsets()` already makes for every other edge. What the
 * panel does instead is share: `growRows` divides whatever height the box offers equally across
 * the rows, capped at the nominal [panelHeightFor], so a box a few dp short of nominal makes
 * four rows a few dp shorter rather than three full rows and a broken fourth, and a box with
 * height to spare never stretches the panel past nominal either.
 *
 * ## The transition, and what is animated rather than composed
 *
 * **The panel is composed for its whole exit and removed only once it is invisible**, so it fades out
 * instead of vanishing — which is the difference between leaving and being deleted, and it is why
 * [panelExit] exists at all. **Presence is a state, not a branch**: [present] is true from the moment
 * `f(x)` is pressed until the exit animation has finished, and the fade and the travel are read from
 * an animated fraction inside `graphicsLayer`, so each frame re-runs the layer rather than the
 * composition.
 *
 * **The gate on `present` is on the panel's *contents*, and that is not the same thing as composing
 * conditionally.** Composing nothing while `visible` is false would remove the panel on the first
 * frame and make the 140ms exit undrawable, which is the opposite failure. **Composing everything
 * for ever would be worse: a fully transparent scrim covering the region is still a scrim, and it
 * draws over the keypad underneath it.** So the content lives exactly as long as the panel is
 * *invisible*, which is the only window in which drawing it and not drawing it differ. See
 * [KeyGridPopup]'s `present` for the rest.
 *
 * ## The scrim is paint, and this is the one change a device forced
 *
 * **The scrim used to carry a `clickable`, and it was the reason the whole calculator went dead.**
 * It fills this component's box, which is the caller's keypad region, so every press aimed at a key
 * underneath it was taken by the scrim instead: the press dismissed the panel and was consumed doing
 * it, and the key it was aimed at never saw it. **A `clickable` consumes the press it handles, and it
 * handles every press in its bounds.** There is no "let this one through", and no pass-through to pass
 * it through to.
 *
 * **Moving the dismissal is the only fix, and where it had to move is forced rather than chosen.**
 * Compose hit-tests a node's *children* before the node's own modifiers and stops at the first hit,
 * so the topmost thing under a finger wins. This component is offered the keypad's box as a *sibling
 * above* the `KeyBlock` ([CalculatorLayoutSample]'s `keypadOverlay` slot), **so anything in here
 * carrying a pointer-input modifier is above the keys and takes every press in the region.** That
 * includes this component's own root, which is why the dismissal could not simply move up one node
 * either. **The one node tested after the keys is their common ancestor: the caller's box.** That is
 * where [CalculatorLayoutSample]'s `onDismiss` press lives, and it is why the scrim here draws over
 * the keypad and handles nothing.
 *
 * **So all three halves of the arrangement are now true at once, and each one is somebody else's
 * node.** A key press reaches the key because the key is a child of the box carrying the press; an
 * outside press dismisses because it lands where no child claims it; and a panel key reaches the panel
 * because the panel is drawn above the keys and is therefore tested before them. **The scrim being
 * paint is what makes the first two possible at the same time:** a scrim that is also a press target
 * can only ever be one of them.
 *
 * **`onDismiss` is gone from this signature rather than kept and ignored**, and the reason is the one
 * this module keeps arriving at: a parameter nothing reads is the shape `LayoutRuleTest` calls built
 * and does nothing. **Closing on selection and on back were already the screen's decisions** (see
 * `CalculatorScreen`), and the outside tap is now the layout's, because the layout owns the only node
 * a dismissal can be pressed on.
 *
 * ## Reduced motion, and the half of it that is easy to get backwards
 *
 * **`motionEnabled = false` gives `snap()`, and the panel still appears.** That is `rememberPressFraction`'s
 * own answer and the reason it gives: §4.3 says reduced motion removes the *animation*, and a gate that
 * removed the *panel* would leave a user who has asked for less motion pressing `f(x)` and getting
 * nothing at all. **So the scrim is drawn and the panel is drawn and neither moves** — [panelPresentation]
 * zeroes the travel under the flag, and `KeyGridPopupTest` asserts that the alpha still reaches 1.
 *
 * ## What is not here, and it is the whole of this task's untested surface
 *
 * **Nothing about the rendering is verified by anything in this repository.** There is no `ui-test` in
 * this module and none may be added, so **not the matte fill, not the 1dp hairline, not the animation,
 * not the position, not the scrim, and not the inset** is confirmed by a test: there is no
 * composition to read. **The pure helpers above and in [KeyGridPopupContent] are the whole of what a
 * JVM suite can hold, and `KeyGridPopupTest` says so in its own KDoc rather than implying otherwise.**
 *
 * **No source-reading test is offered for any of it either**, though this module has the instrument
 * and two precedents for it. A grep proves the source says so and cannot prove that a device draws it,
 * and this file's requirements are all of the second kind.
 *
 * **And whether the panel reads well over a live keypad is on that same list.** The second layer is
 * four rows of four like the base layer, so pressing `2nd` swaps the keys without resizing anything,
 * and nothing in this repository can say what sixteen different captions in the same sixteen boxes
 * looks like to a person who has just pressed the shift.
 *
 * @param visible whether the panel is asked for. `false` plays the exit and then stops being drawn; it
 *   does not remove the panel on the frame it is set.
 * @param onKey called for every key pressed in the panel **except `2nd`**, by the [KeySpec] itself and
 *   never by a caption.
 */
@Composable
fun KeyGridPopup(
    visible: Boolean,
    onKey: (KeySpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AionTheme.colors
    val motion = motionEnabled
    val density = LocalDensity.current
    val shape = RoundedCornerShape(AionShapes.sheet)

    // The transition's fraction, and 1f when the panel is visible on first composition so a panel that
    // is asked for immediately is drawn rather than faded in from nothing. `remember` keeps it across
    // recompositions, so a rotation or a theme flip mid-transition continues from where it was.
    val progress = remember { Animatable(if (visible) 1f else 0f) }

    // Whether the panel is *in the tree*, as opposed to on the screen. True from the moment `f(x)` is
    // pressed until the exit animation has finished, which is the window the fade needs. **The clause
    // that used to finish this comment is gone and the reason is worth keeping: it said a transparent
    // panel still laid out would eat the taps meant for the keypad under it.** That was true while the
    // scrim was a press target, and it was the reason this flag existed at all. The scrim is paint now
    // (see the scrim section of the KDoc), so a panel left in the tree costs a layout pass and nothing
    // else, and this flag is left doing the one job it was introduced for, which is the exit fade.
    var present by remember { mutableStateOf(visible) }

    // The panel's own shift latch, and the reason `secondActive` leaves the screen's state in Task 6:
    // `2nd` is inside this panel, the panel is transient, and a latch that outlived the surface holding
    // it would survive a rotation as a substituted row on a panel nobody is looking at.
    var secondActive by remember { mutableStateOf(false) }

    // **One effect for both directions, because `animateTo` per direction is how the asymmetry in the
    // token table reaches a screen at all** — `animateFloatAsState` would take one spec for the pair and
    // the 200ms/140ms ruling could not be expressed. The `else if` reads [present] live, off the state
    // rather than off a value captured when this effect launched, so the write two lines above cannot be
    // mistaken for it; and it is the exit branch that stops, because a panel asked to hide while it was
    // never shown has nothing to animate out.
    LaunchedEffect(visible) {
        if (visible) {
            present = true
            progress.animateTo(1f, if (motion) panelEnterSpec() else snap())
        } else if (present) {
            progress.animateTo(0f, if (motion) panelExitSpec() else snap())
            present = false
            secondActive = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // The scrim, and `bgScrim` rather than the matte family's lighter fill: a panel over the keypad
        // wants the field pushed away from it, and the matte scrim lifts the backdrop instead — 1.019:1
        // in the dark theme and 1.043:1 in the light one, where the whole `bg.base`-to-white range is
        // 1.088:1. Read `bgScrim`'s KDoc for the measurement and for what the drawer already paid.
        //
        // **Paint and nothing else, and that is the fix rather than a simplification.** A `clickable`
        // here fills the caller's keypad region and therefore takes every press aimed at a key
        // underneath it; the scrim section of this file's KDoc is the whole argument, and the short
        // form is that a node above the keys cannot be both a press target and a backdrop.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = panelPresentation(progress.value, motion).alpha }
                .background(colors.bgScrim),
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                // **Capped at nominal, and no bottom inset — see the KDoc's bottom-inset section.**
                // The cap is what stops a tall keypad box stretching the panel past the size its
                // long labels were drawn for; the offered box's own height is the tighter bound on
                // a short screen, and `growRows` shares that shortage across every row alike.
                .heightIn(max = panelHeightFor(KeyGridPopupContent.rows(secondActive).size))
                // The layer ahead of every paint below it, and one layer for both properties: the alpha
                // and the travel are one decision and two chained `graphicsLayer`s would be two layers
                // for a panel this small. Ahead of the `clip` so the rounding travels with the panel.
                .graphicsLayer {
                    val presentation = panelPresentation(progress.value, motion)
                    alpha = presentation.alpha
                    translationY = with(density) { presentation.offset.toPx() }
                }
                .clip(shape)
                .background(colors.bgMatte)
                // The hairline `AionPalette` publishes for exactly this, and it is what draws the
                // panel's edge at all: the fill's own step above the scrimmed field is 3.9 levels in the
                // dark theme, which is below what a phone resolves in the near-black. One token, and the
                // drawer sheet reads the same one.
                .border(AionShapes.matteHairline, colors.bgMatteHairline, shape)
                // `keyGap` and not `sectionGap`: this is a grid of keys, and it is laid out with the same
                // gaps the keypad is. A section gap inside a panel would put a second vertical rhythm on
                // a screen that has one.
                .padding(AionSpacing.keyGap),
        ) {
            if (present) {
                KeyBlock(
                    rows = KeyGridPopupContent.rows(secondActive),
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    // **Rows share the panel's capped height, and that sharing is the fix for the
                    // crushed fourth row.** Fixed 72dp rows measured in order take their full
                    // height first and leave the last row whatever is left; weighted rows divide
                    // the height they are given, so a box 2dp short of nominal makes four rows
                    // half a dp short rather than three rows whole and one row a sliver.
                    growRows = true,
                    // **The shift's own key, not a caption and not a rebuilt one.** `KeyBlock` reads it
                    // for both halves of the latch — the drawn indicator and the announced position —
                    // from one value, which is the arrangement `ShiftAnnouncementTest` holds.
                    shift = KeyGridPopupContent.shiftKey,
                    shiftActive = secondActive,
                    onKey = { key ->
                        // **`2nd` is swallowed and everything else is forwarded**, and that is the panel
                        // owning its own latch rather than a policy the screen has to know about: the
                        // latch lives here, so `:app` is handed the keys that insert something
                        // and is never asked to hold a state the panel will forget. Dispatch is on the
                        // key by identity — §4.8's rule, and the WinForms failure.
                        if (KeyGridPopupContent.isShift(key)) {
                            secondActive = !secondActive
                        } else {
                            onKey(key)
                        }
                    },
                )
            }
        }
    }
}
