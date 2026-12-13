package com.aion.calculator.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.aion.calculator.designsystem.flat.FlatSurface
import com.aion.calculator.designsystem.glass.rememberPressFraction
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/** One character, so the measurement is one line; never the caller's value. See [converterHeroFloorPx]. */
private const val HERO_PROBE = "0"

/**
 * Where a promoted unit label starts, as a fraction of its own size, **and a named constant because a
 * composable may not name a number.**
 *
 * **0.9 rather than 0.8, and the reason is what a scale on a *label* has to say.** A scale that starts
 * small and grows says *this arrived from further away*; a scale that barely moves says *this changed*.
 * The label is a unit's identity and the change to it is a promotion, so it wants the first reading —
 * **but only a little of it**, because the label is two lines of text rather than one glyph, and a label
 * that travels reads as the whole hero moving, which is precisely what design spec §8.1 forbids beside
 * it. **0.9 is the number that carries "promoted" without anything moving anywhere.**
 */
internal const val UNIT_PROMOTE_INITIAL_SCALE = 0.9f

/**
 * The floor a hero's height is held at: its own result line, or §5.4's key floor, whichever is taller.
 *
 * ## Why this is a new function rather than [resultHeightFloor], and the arithmetic is the reason
 *
 * **`resultHeightFloor` is the calculator's *display panel*, and its four terms are three pieces of
 * chrome this screen does not have.** It sums the *action row*, the *expression line* — at §4.10's 48dp
 * touch target rather than at its 20sp line — and `2 × sectionGap`. Applied to a converter hero that is a
 * **163dp** floor where design spec §7.2 budgets **72dp**, **and §7.2's arithmetic is load-bearing: it
 * is the number that leaves the unit list nine rows instead of three, which is the whole of D11's case
 * for putting the keypad in a sheet.** A floor that made the fixed chrome 91dp taller than the spec
 * budgeted would quietly undo the decision it was cited in support of.
 *
 * ## Why [AionSpacing.keyHeight] is the second term and not a 48dp of its own
 *
 * **The hero is the screen's touch target and §4.10's floor applies to it exactly as it applies to a
 * key** — and [AionSpacing.keyHeight] is the token this module states that floor with, already 54dp and
 * already held by `ControlsTest`. **A second 48 written here would be a second copy of Android's
 * minimum**, which is the "a floor nothing can fail on" shape `IconGlassButton`'s KDoc refuses.
 *
 * ## Both terms are measured or tokenised, and that is what makes this floor an *identity*
 *
 * **The floor equals the content at the chosen step, so the shrink ladder cannot eat the number** — the
 * same identity `resultHeightFloor`'s KDoc spends a page proving, reached here by the two terms that suit
 * a hero rather than by a panel's four. At the largest step the 56sp line measures about 67dp and wins;
 * at the 28sp step it measures about 34dp and loses to the 54dp key floor, **so the floor stops moving
 * below the top step** — which is what "the hero is a touch target" means, and it is why the ladder is
 * read here as a *width* fit rather than as a height budget.
 *
 * ## `converterHeroTest` holds both ends of that, and it is the only pure thing about a hero
 *
 * **Everything else in `ConverterHero` needs a composition** — a `TextMeasurer`, a `LocalDensity`, an
 * `onSizeChanged` — **so this function is what a JVM suite can reach at all**, and its two terms are
 * exactly the two questions a reader would ask of a floor: does it hold the figure, and is it still a
 * touch target when the figure is small.
 */
internal fun converterHeroFloorPx(resultLinePx: Int, keyFloorPx: Int): Int = maxOf(resultLinePx, keyFloorPx)

/**
 * One hero's three drawn values, **as strings and nothing else.**
 *
 * ## Why this is a data class in the design system rather than three parameters, or a `Unit`
 *
 * **`:core:designsystem` has no dependency on `:core:engine`** — that is the project's C10, and it is
 * what keeps the engine testable on the JVM in milliseconds. A hero holding a `Unit` would put the
 * engine's data model in the design system's signatures, **which is a dependency from `:core:designsystem`
 * to `:core:engine` wearing a data class's clothes**, and every downstream module inherits it.
 *
 * **So `:app` owns the `Unit` and maps it here** — the direction spec §5.1 states: "`:app` cannot reach
 * these as `internal` — `:core:designsystem` has no dependency on `:core:engine`, so the converter's own
 * components take `String` and primitives, and it is `:app` that holds the `Unit`." **The engine's `Unit`
 * deliberately has no `id`** — a unit is a value and not a lookup key, which is what makes `m`-is-metre
 * and `min`-is-minute representable without a namespace — **so a design-system component cannot ask for
 * one by name, and every field here is a drawn string instead.**
 *
 * **[description] is the action and never the glyph**, for §4.10's reason and because the two heroes are
 * otherwise two identical-looking figures: a screen-reader user needs "the value you type, in kilometres"
 * rather than "1 000", because the number alone does not say which of the two heroes they are on.
 */
data class ConverterHeroModel(
    /** The formatted figure, exactly as the app's one number-to-string path produced it. */
    val value: String,
    /** What a user reads beside the number: `km`, `°C`, `gal (US)`. */
    val symbol: String,
    /** The spelled-out name, under the symbol: `kilometre`, `degree Celsius`. */
    val name: String,
    /** The control's accessible name — the action, not the glyph and not the number. */
    val description: String,
)

/**
 * One hero: the live figure, the unit identity beneath it, and a press that changes no bounds.
 *
 * ## The figure does not animate, and there is no code path on which it could
 *
 * **Design spec §8.1's hard rule, and both of its reasons are load-bearing.** The converter's list
 * updates on every keystroke — three to ten times a second — and sixteen values in motion at once is the
 * whole screen shaking; and **a rapid change can interrupt an in-flight transition, so a value that only
 * becomes correct when its animation ends is a value that can be left wrong.** The second is why this is
 * a prohibition and not a preference.
 *
 * **So the figure is written straight into the style it is drawn in.** [resultStepIndex] chooses a ladder
 * step and `AionTheme.typography.resultSteps[step]` draws it, **with no `animateFloatAsState` on this
 * path** — [AionMotion.resultSize], the spring the calculator's result line uses to smooth its step down,
 * is deliberately not read here, and the spec says so by name: the converter's hero "steps through a
 * ladder without animating its size". **A step down is a discrete jump, and a jump is not an animation.**
 *
 * ## The label *does* animate, and the animated subtree is the label and nothing else
 *
 * **[unitPromote] is on the unit's identity, which is the one thing on this screen that is not a live
 * value.** Promoting `mile` to the target hero changes which unit the hero *names*, so the symbol and the
 * name cross-fade and scale while the digits beside them are written directly. **The two were designed to
 * be separable for exactly this**, and this component is the guarantee: the `AnimatedContent` below wraps
 * the two `Text`s and does not wrap the number, so §8.1 cannot be broken here by accident — only by moving
 * the number inside the animation, which `ConverterScreenTest` reads this file's source to forbid.
 *
 * ## Reduced motion removes the animation, and does not choose a shorter one
 *
 * **`EnterTransition.None togetherWith ExitTransition.None` under [motionEnabled]**, which is
 * [KeyGridPopup]'s answer and the rule `ThemeMode.kt` states: **the decision is not animating, not
 * picking another token.** A shorter cross-fade would still be a cross-fade, and a reduced-motion user
 * asking for less motion is not asking for a faster one. **The end state is still applied** — that is what
 * `None` means — so a promotion is visible; it simply is not travelled.
 *
 * ## The press tints the glass and moves nothing
 *
 * **[press] is handed to [GlassSurface] and no scale is applied to the box.** The external guidance
 * `IconGlassButton`'s KDoc consulted asks for a press to change colour, opacity or elevation *rather than
 * bounds*, and the arithmetic here is stricter than that: **the hero's box contains the figure, so a
 * scaling press would scale a live value**, and §8.1 does not distinguish between a value that animates
 * because it changed and one that animates because a finger is on it — **both are motion on a live value
 * and neither is wanted.** The tint rides the shared [rememberPressFraction], so the glass and the press
 * agree and a reduced-motion user still gets an instant acknowledgement.
 *
 * ## The shrink ladder, and it is the existing one
 *
 * **[resultStepIndex] against the hero's own measured width, over `AionTheme.typography.resultSteps`.**
 * Design spec §7.1 requires exactly this — "the existing shrink ladder (`resultStepIndex`,
 * `DisplayHeightFloor`) … No new sizing logic" — and the reason is that a second ladder is a second
 * answer to "how big may this figure be", free to disagree with the calculator's. **The walk is fed the
 * *drawn* string and not [model]'s `value`**, for `CalculatorDisplay`'s reason: `displayText` splits the
 * line into runs by which face can draw what, and fitting the ladder to the plain `String` would choose a
 * step for a width the device never draws.
 *
 * ## `fillMaxWidth` on the column, and it is what stops the ladder oscillating
 *
 * **Changing the figure's size changes its measured width, so any width the walk is fed that the figure
 * influences is a feedback loop** — the ladder would fit to a width its own previous choice had moved.
 * `CalculatorDisplay`'s KDoc names this as the reachable defect in that file and `fillMaxWidth` as the
 * thing that closes it, because `FillNode.measure` sets `minWidth = maxWidth` *before* the content is
 * measured. **The same line is here for the same reason, and deleting it is the reachable defect in this
 * one.**
 *
 * ## The width is measured rather than declared, and pays one frame for it
 *
 * **Through `onSizeChanged`, `0f` on the first composition** — which is when `onSizeChanged` cannot have
 * run, and `resultStepIndex` treats a non-positive width as "nothing to fit into" and answers the largest
 * step. **The first frame therefore draws the figure at the top of the ladder and the frame after
 * corrects it**, the same one-frame lag `CalculatorDisplay` pays. **A width written here instead would be
 * a width that is wrong on every screen that is not exactly as wide as the one it was measured on**, and a
 * hero is not full-bleed.
 *
 * ## The surface is **flat** — a fill and a hairline — and the target hero's figure is the accent
 *
 * **§7.1 calls the source hero a painted surface, and `FlatSurface` is this module's answer to that.** It
 * is a low-alpha fill with a 1dp hairline and no blur, no bloom and no top highlight, driven entirely by
 * `bg.flat.*`; **and it replaces `GlassSurface(TRANSLUCENT)` outright rather than becoming a tier**, because
 * `GlassStyle`'s table is the 70/20/10 budget over the *calculator's* screen and two of its three tiers read
 * the background through themselves, which on a screen with no aurora is a render effect spent compositing a
 * copy of a flat backdrop. `ConverterScreenTest` holds that no converter component names a glass surface.
 *
 * **[accented] is the second half of the flat converter's accent budget and it is the whole of it: the
 * figure being converted *to* is drawn in `accentPrimary`, and the source hero's is not.** The accent is
 * used in exactly two places on this screen — this figure and the list row that is the current target — and
 * a design in which the accent appeared anywhere else would be a design in which it stopped meaning
 * "this is the answer you asked for". **The parameter is a `Boolean` and not two components**, because one
 * component with a flag is one surface whose two states cannot drift apart in shape, size or padding.
 *
 * ## Why the hero keeps an outline where the design it came from drew a rule
 *
 * **The approved design draws the hero pair as centred figures on the backdrop with a hairline rule between
 * them and no card at all.** This component does not, and the reason is §4.10 rather than taste: **the hero
 * is a press target** — tap the source for the keypad, tap the target for the unit picker — **and a centred
 * figure with nothing around it does not read as something to press.** An outline is the cheapest thing
 * that says "this is a control", it costs one border draw, and it keeps the two heroes separable while the
 * swap key between them reads as reversing a relationship. **What was taken from the design is the flatness,
* the hairline and the accent; what was kept is the affordance.**
  *
  * ## The press tints the flat fill and moves nothing
  *
  * **[press] is handed to [FlatSurface] and no scale is applied to the box.** The external guidance
  * `IconGlassButton`'s KDoc consulted asks for a press to change colour, opacity or elevation *rather than
  * bounds*, and the arithmetic here is stricter than that: **the hero's box contains the figure, so a
  * scaling press would scale a live value**, and §8.1 does not distinguish between a value that animates
  * because it changed and one that animates because a finger is on it — **both are motion on a live value
  * and neither is wanted.** The tint rides the shared [rememberPressFraction], so the surface and the press
  * agree and a reduced-motion user still gets an instant acknowledgement.
  */
@Composable
fun ConverterHero(
    model: ConverterHeroModel,
    caption: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accented: Boolean = false,
    showUnitChevron: Boolean = false,
) {
    val type = AionTheme.typography
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = rememberPressFraction(pressed)

    var widthPx by remember { mutableFloatStateOf(0f) }
    val drawnValue = type.displayText(model.value, AionTypeScale.result)
    // **The hero's own ladder, not [AionTheme.typography.resultSteps].** Same base style and same walk,
    // but opened one step lower — the user saw 56sp on a device and asked for less. The calculator's result
    // line keeps its own ladder; see [AionTypeScale.converterHeroSteps].
    val steps = type.converterHeroSteps
    val step = remember(drawnValue, widthPx, steps) {
        resultStepIndex(
            text = drawnValue,
            availableWidthPx = widthPx,
            measure = { text, style -> measurer.measure(text as AnnotatedString, style).size.width.toFloat() },
            steps = steps,
        )
    }
    val floorPx = with(density) {
        converterHeroFloorPx(
            resultLinePx = measurer.measure(HERO_PROBE, steps[step]).size.height,
            keyFloorPx = AionSpacing.keyHeight.roundToPx(),
        )
    }

    FlatSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AionShapes.display),
        press = press,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = with(density) { floorPx.toDp() })
                // **After the padding, so it reports the width the figure is actually given.**
                // `onSizeChanged` reports the coordinator that owns its node, and `padding` is a
                // `LayoutModifierNode` on that node rather than a node of its own — so it opens a
                // coordinator boundary and the reading below is the content area *inside* the padding.
                // Ahead of it the walk would be handed a width wider than the text has, and a long figure
                // would stay a step too large and ellipsise.
                // Vertical padding too: without it the caption and the pill sit flush on the
                // surface's edges and the clip to the rounded shape slices their glyphs.
                .padding(horizontal = AionSpacing.sectionGap, vertical = AionSpacing.keyGap)
                .onSizeChanged { widthPx = it.width.toFloat() }
                .clickable(
                    interactionSource = interaction,
                    // `indication = null`, as on every other pressable surface in this module: the press
                    // treatment is the glass tint below, and a ripple drawn after the clip would be a
                    // second, unbudgeted response on a surface that already has one.
                    indication = null,
                    enabled = onClick != null,
                    onClick = { onClick?.invoke() },
                )
                .semantics { this.contentDescription = model.description },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap / 2),
            ) {
                // The preview's hero caption - From on the source, To on the target - in the accent ink.
                Text(
                    text = AionTheme.typography.displayText(caption, AionTypeScale.caption),
                    color = AionTheme.colors.accentText,
                    style = AionTheme.typography.caption,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth(),
                )
                // **Outside the `AnimatedContent` in `PromotedUnitLabel`, and that placement is the whole
                // of §8.1's second clause.** See the function KDoc: the figure is written straight to
                // state and never depends on an animation reaching its end.
                Text(
                    text = drawnValue,
                    style = steps[step],
                    // **The accent on the target hero and nowhere else on this screen.** The source draws in
                    // `textPrimary` because it is what the user is typing rather than what they asked for,
                    // which is the same sentence each hero's accessible description already says.
                    // **The ink variant, not colour 1 itself**: dark Volt's `#3A00FF` as text measures
                    // 2.05:1 on the flat fill this hero sits on, so the target figure reads
                    // `accentText`, held at 4.5:1 by `AionPaletteTest` in every duo. See `AccentDuo`.
                    color = if (accented) AionTheme.colors.accentText else AionTheme.colors.textPrimary,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
                PromotedUnitLabel(symbol = model.symbol, name = model.name, showChevron = showUnitChevron)
            }
        }
    }
}

/**
 * The unit's identity under a hero, and **the one place on the converter screen where anything
 * animates.**
 *
 * ## The animated subtree is two `Text`s, and the figure beside them is deliberately outside it
 *
 * **Everything above this function is a live value written straight to state; the two lines below it are
 * an identity.** §8.1's rule and §8.3's table meet at exactly this line, and the meeting is what makes
 * them compatible: a cross-fade with a scale on *the unit's name* is a promotion, while the same
 * treatment on *the digits* would be sixteen values animating at once and a value that could be left
 * mid-flight when the next keystroke arrived.
 *
 * ## The target state is [symbol] and not the pair, and that is a decision with a reason
 *
 * **The symbol alone is the identity, and the name is derived from it in every category the table
 * holds** — so keying on both would fire the animation for a unit whose name is redrawn for any other
 * reason, **and a value that animates when nothing about it changed is the first step towards the rule
 * §8.1 exists to prevent.** **The symbol is also the one field guaranteed unique within a category** —
 * `UnitCategory.init` refuses two units sharing one — **so it is what can key this without a collision**,
 * which is the same reason it, rather than a caption, is what a picker hands back.
 *
 * ## There is no size transform to disable, and that is worth knowing rather than assuming
 *
 * **`AnimatedContent`'s `sizeTransform` parameter was removed in animation 1.7.0, which is the version
 * this project pins** — the content no longer animates its own bounds and the API that asked for a
 * `SizeTransform` went with it. **So the spring this section used to worry about is not reachable from
 * here at all**, and the honest statement is the weaker one: **the animated subtree is two `Text`s that
 * cross-fade and scale, and the number above them is not inside it.** That is what §8.1 needs, and it is
 * checkable from this file's source rather than from a parameter that no longer exists.
 *
 * ## Every animation here is interruptible, and it is interruptible by construction
 *
 * **`AnimatedContent` cancels the in-flight transition and applies the new target when its target state
 * changes** — which is what §8.2 asks for and the reason this uses it rather than driving an `Animatable`.
 * **No `invokeOnEnd` carries required state and none is offered at all**: the label *is* the state and
 * the label is what the animation draws, so a second promotion arriving mid-flight shows the second
 * symbol immediately rather than finishing the first.
 */
@Composable
private fun PromotedUnitLabel(
    symbol: String,
    name: String,
    showChevron: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val motion = motionEnabled
    AnimatedContent(
        targetState = symbol,
        modifier = modifier,
        transitionSpec = {
            if (motion) {
                (fadeIn(AionMotion.unitPromote) +
                    scaleIn(
                        animationSpec = AionMotion.unitPromote,
                        initialScale = UNIT_PROMOTE_INITIAL_SCALE,
                    )).togetherWith(fadeOut(AionMotion.unitPromote))
            } else {
                EnterTransition.None togetherWith ExitTransition.None
            }
        },
        label = "unitPromote",
    ) { promoted ->
        // The preview's unit pill: the unit's name on its own raised chip, with a chevron where the
        // pill is the control that picks the unit. The symbol keys the animation above; the pill
        // draws the name, which is what the preview shows, capitalised as a label rather than a word.
        val pillLabel = (if (name.isBlank()) promoted else name).replaceFirstChar { it.uppercaseChar() }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(AionShapes.pill))
                .background(AionTheme.colors.bgBase)
                .padding(horizontal = AionSpacing.keyGap, vertical = AionSpacing.keyGap / 3),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = AionTheme.typography.displayText(pillLabel, AionTypeScale.drawerItem),
                    color = AionTheme.colors.textPrimary,
                    style = AionTheme.typography.drawerItem,
                    maxLines = 1,
                )
                if (showChevron) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = AionTheme.colors.textSecondary,
                        modifier = Modifier.padding(start = AionSpacing.keyGap / 2),
                    )
                }
            }
        }
    }
}