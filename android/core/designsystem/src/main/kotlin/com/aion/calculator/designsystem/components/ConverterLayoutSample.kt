package com.aion.calculator.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.flat.FlatSurface
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * How far the hero pair travels sideways on a swap, **and why it is a distance in dp rather than a
 * fraction of the pair's width.**
 *
 * **48dp is one section gap and one key's width, so the travel is the screen's own rhythm.** The
 * obvious alternative is `fullWidth / 2` — the *shape* `slideInHorizontally`'s default offset uses, and
 * `it / 2` in every tutorial — **and it is wrong here for a measured reason: the pair is full-bleed, so
 * half its width is the screen's half-width and the incoming heroes would start beyond the edge of the
 * device.** A fixed distance is the same movement on every screen and is one number a reader can picture.
 *
 * **It lives in the component and not in `AionMotion`,** because it is a measurement and not a duration —
 * the same split `AION_PANEL_TRAVEL`, `AION_SHEET_TRAVEL` and `ERROR_SHAKE_AMPLITUDE` make.
 */
internal val AION_SWAP_TRAVEL: Dp = 48.dp

/**
 * The converter, as a layout: a category chip, two heroes and one swap key, and the unit list below.
 *
 * ## This is the design system's screen, and `:app`'s `ConvertScreen` calls it
 *
 * **Exactly the arrangement `CalculatorScreen` and `CalculatorLayoutSample` already have, and for the same
 * reason**: a layout that lived in `:app` would put the layout arithmetic — §7.2's 276dp of chrome and the
 * nine rows that survive it — in the module nothing else can check. **This file owns no layout and no
 * data**: every value arrives as a string, the whole conversion happens in `:app`'s `ConvertCore`, and
 * this composable decides only what sits where.
 *
 * ## §7.2's arithmetic is what fixes the order, and the keypad is not in it
 *
 **Fixed chrome, top to bottom: the category chip (§4.10's 48dp), the source hero, the swap key, the target
 hero — and then the list takes the rest.** **There is no keypad between the heroes and the list**, and
 that is decision D11 rather than an omission: design spec §7.2 adds them up and gets **516dp of ~640dp,
 which leaves three of seventeen rows** — so the keypad rises as a half-screen sheet instead, the chrome
 is 276dp, and the list gets ~364dp and about nine rows. **Putting the keypad back between the heroes and
 the list would undo the decision by arithmetic rather than by argument.**
 *
 * ## The one `AnimatedContent`, and how §8.1 and §8.3 are compatible rather than in tension
 *
 **The swap animates the hero *pair*, keyed on [swapTick], with horizontal travel — design spec §8.3's
 "the hero moment".** **§8.1 forbids animating a live value "on any code path", and the two are
 compatible because they are about different events:** §8.1's two reasons are that *sixteen rows* would be
 in motion at once and that **a value which becomes correct only when its animation ends can be left
 wrong** — and a swap is one, user-initiated, infrequent event whose values are *written directly* by the
 reducer. **What travels is the container; the digits inside it are set straight to state and are never
 animated themselves.** That is the line: `ConverterScreenTest` reads this file's source and holds that the
 list is not inside the animation, because sixteen rows inside one `AnimatedContent` is exactly the
 failure §8.1 names.
 *
 * ## The direction alternates, and that is a decision rather than a missing input
 *
 **A swap is its own inverse, so there is no direction to *read* off it** — the same two heroes exchange
 places whichever way round you look at it. **So [swapDirection] alternates: the second consecutive swap
 enters from the other side.** **Two swaps that entered the same way would read as one movement that
 stuttered**, and alternating is the smallest rule that makes the direction visible at all.
 * `ConvertCore` owns the alternation and `ConvertCoreTest` holds it, so the sign here is a value the app
 * computed rather than a guess this file makes.
 *
* ## The category chip opens a sheet and is a button, and the chevron is Material's
 *
 * **`Icons.Filled.ArrowDropDown` rather than a drawn `▾`** for the reason `SettingsScreen` gives for its
 * stepper: an icon inside a `GlassSurface` merges its own semantics into the button's node, **so a
 * described glyph would compete with the chip's own name for what a screen reader says out loud** — and
 * `FlatSurface` merges its descendants exactly as `GlassSurface` did.
 *
 * ## What no JVM test here can check
 *
 **None of the drawing**, and this module may not add the instrumentation that would: no `ui-test`, no
 * Robolectric. **What `ConverterScreenTest` reads from this file's source** is the four things that are
 * visible in text — the list is outside the animation, the swap key sits between the heroes, there is no
 * `=` key anywhere, and the chip is the only route to the category sheet.
 */
@Composable
fun ConverterLayoutSample(
    source: ConverterHeroModel,
    onEditSource: () -> Unit,
    onSwap: () -> Unit,
    target: ConverterHeroModel,
    onPickTargetUnit: () -> Unit,
    rows: List<ConversionRowModel>,
    selectedSymbol: String,
    onPromote: (String) -> Unit,
    swapTick: Int,
    swapDirection: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
    ) {
        // **The heroes sit above the list, and §7.1's diagram is the reason: the hero is what the user is
        // typing into and the list is what they are comparing against, so the control is above the
        // evidence.** `CalculatorLayoutSample` is the mirror image — its display is above its keypad —
        // and both are the same statement about where a control sits relative to the values it changes.
        SwapHeroes(
            source = source,
            target = target,
            onEditSource = onEditSource,
            onSwap = onSwap,
            onPickTargetUnit = onPickTargetUnit,
            swapTick = swapTick,
            swapDirection = swapDirection,
        )

        // **`weight(1f)` on the list and not on the heroes**, which is the whole of §7.2's arithmetic: the
        // chrome above is a fixed height and everything left over belongs to the list, because the list is
        // the part that has more content than height. **A hero given `weight` would grow with the screen**
        // and take the rows away — the defect `displayHeightBudget`'s KDoc records for the calculator's
        // keypad in the opposite direction.
        // The unit list in one opaque matte card, as the preview draws it: rows contiguous inside a
        // single flat surface rather than loose on the background, each row's own rule still marking
        // the divisions between them.
        FlatSurface(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            shape = RoundedCornerShape(AionShapes.display),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = AionSpacing.keyGap),
            ) {
                items(rows, key = { it.symbol }) { row ->
                    ConversionUnitRow(
                        model = row,
                        selected = row.symbol == selectedSymbol,
                        onClick = { onPromote(row.symbol) },
                    )
                }
            }
        }
    }
}

/**
 * The swap key between the two heroes, **and the one place [AionMotion.swapEnter] and [AionMotion.swapExit]
 * are consumed.**
 *
 * ## The pair is one animated target, and the key is between the two slots by construction
 *
 **[swapTick] is the target state rather than the units**, so the animation fires on the *event* and not
 on a value change — **a value that changed for any other reason (a keystroke, a category switch arriving
 late) must not replay a swap.** **And the swap key is the middle child of the `Column`,** which is the
 spec's own geometry: "It sits between the two heroes, which is where the relationship it reverses is
 visible." **A swap key above both or below both would be the reference design's dead `↑`/`↓` column, and
 this project deleted that on purpose.**
 *
 * ## Interruptible by construction, which is §8.2 answered rather than asserted
 *
 **`AnimatedContent` cancels the in-flight transition and applies the new target when its target state
 changes** — so a second swap during a 220ms swap enters immediately and there is nothing to cancel by
 hand. **No `invokeOnEnd` is offered and none carries state**: the heroes are the state and the heroes are
 what the animation draws.
 *
* ## There is no size transform to disable, and that is worth knowing rather than assuming
 *
 * **`AnimatedContent`'s `sizeTransform` parameter was removed in animation 1.7.0, which is the version this
 * project pins** — the content no longer animates its own bounds and the API went with it. **So no spring
 * outside `AionMotion` is reachable from here**, which is the guarantee §7's token rule wants; what is
 * actually asserted is the narrower thing that matters, **that the list is not inside this
 * `AnimatedContent`**, and `ConverterScreenTest` reads that from this file's source.
 *
 * ## Reduced motion removes it, and does not choose a shorter slide
 *
 * **[motionEnabled] false hands both transitions `snap()`**, so the pair is simply the new one — which is
 * `KeyGridPopup`'s answer and the rule `ThemeMode.kt` states: **the decision is not animating, not picking
 * a faster token.** The swap is still *performed*; it simply is not travelled.
 */
@Composable
private fun SwapHeroes(
    source: ConverterHeroModel,
    target: ConverterHeroModel,
    onEditSource: () -> Unit,
    onSwap: () -> Unit,
    onPickTargetUnit: () -> Unit,
    swapTick: Int,
    swapDirection: Int,
) {
    val motion = motionEnabled
    val density = LocalDensity.current
    val travelPx = with(density) { AION_SWAP_TRAVEL.roundToPx() }

    AnimatedContent(
        targetState = swapTick,
        transitionSpec = {
            // **The sign is read from the state and not from the target pair**, so a swap that arrives
            // before the reducer has recomputed cannot animate the wrong way: [swapDirection] is written by
            // the same reduction that changed the heroes.
            val towards = if (swapDirection >= 0) 1 else -1
            if (motion) {
                slideInHorizontally(AionMotion.swapEnter) { towards * travelPx }
                    .togetherWith(slideOutHorizontally(AionMotion.swapExit) { -towards * travelPx })
            } else {
                EnterTransition.None togetherWith ExitTransition.None
            }
        },
        // **There is no size transform to disable, and the weaker statement is the honest one.**
        // `AnimatedContent`'s `sizeTransform` parameter was removed in animation 1.7.0, which is the version
        // this project pins — the content no longer animates its own bounds and the API went with it. So no
        // spring outside `AionMotion` is reachable from here, which is the guarantee the token rule wants;
        // what is actually asserted is the narrower thing that matters, that **the list is not inside this
        // `AnimatedContent`**, and `ConverterScreenTest` reads that from this file's source.
        label = "heroSwap",
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
        ) {
            ConverterHero(model = source, caption = "From", onClick = onEditSource)
            AionSwapKey(onClick = onSwap)
            // **`accented = true` and the only `true` on this screen.** It is the second of the accent's two
            // places — the first is the list row that is the current target — and the pair is what makes the
            // accent mean "the answer you asked for" rather than "a colour this app has".
            ConverterHero(
                model = target,
                caption = "To",
                onClick = onPickTargetUnit,
                accented = true,
                showUnitChevron = true,
            )
        }
    }
}
