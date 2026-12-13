package com.aion.calculator.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * §4.10's 48dp floor, applied to the expression line because it is a control and this is its size.
 *
 * **A `clickable` carries no minimum of its own, and that is the whole of the reason this exists.**
 * `Button` and `IconButton` grow to 48dp because Material3's own layout does it for them;
 * `Modifier.clickable` applies none, so a `Text` with a `clickable` on it is exactly as tall as its
 * one line — **about 24dp at `AionTypeScale.expression`'s 20sp, which is half the floor.** The
 * affordance that starts editing was therefore a strip half the height of every other control on the
 * screen: the icon controls are [AION_ICON_BUTTON_SIZE], the keys are [AionSpacing.keyHeight], and the
 * one control a thumb lands on to *reach* the keypad was the shortest thing here.
 *
 * **The same number as the caller's editor, on purpose, and the reason is that editor.** A caller
 * that swaps [expressionSlot] supplies its own widget — `:app` puts an inline caret line there, which
 * is deliberately *not* a text field so that nothing on the screen can raise the IME — and the panel's
 * height floor is computed here from *this* line. **A floor that disagreed with the editor's own
 * minimum would make the panel jump the moment the user tapped the line**, which is ruling 6's
 * "nothing may move under a finger" arriving through a touch-target fix.
 *
 * **This is `public` rather than `internal` for exactly that reason, and the copy it deletes was the
 * second source of truth.** `:app` cannot read an `internal` declaration out of this module, so the
 * editor that replaces this line used to declare its own `48.dp` and the two modules agreed *by
 * comment* — and a drift between them is not a compile error, it is the panel jumping on the tap that
 * opens the editor. **One number, one declaration, and a disagreement is now a build failure.**
 * [ControlsTest] holds the two uses on this side together.
 *
 * **It is the height and not a width.** The line is `fillMaxWidth`, so it is already the panel's full
 * width and the width axis cannot constrain it; the same is true of the keys, whose width arithmetic
 * `ControlsTest` does carry.
 */
val AION_EXPRESSION_TOUCH_TARGET: Dp = 48.dp

/**
 * Where the incoming line starts its scale when the expression line and the editor trade
 * places: **0.98**.
 *
 * Near enough to one that a right-aligned line does not appear to slide — the swap is between
 * two rows of the same height in the same slot, and what changes is which widget is drawn, not
 * where the row sits. The scale is there so the change is *seen* to happen rather than inferred
 * from the caret appearing; at 0.98 it is felt before it is measured. Named rather than inline
 * for the reason every other scale in this module is: a figure nobody can pin is a figure that
 * drifts.
 */
internal const val EXPRESSION_SWAP_INITIAL_SCALE = 0.98f

/**
 * The result, the expression above it, an optional action row at the foot of the panel, and the two
 * dimensions the
 * ladder is allowed to move.
 *
 * **This component owns both halves of the panel's size, and neither is a caller's job.** The width:
 * the `Column` carries `fillMaxWidth`, so the panel is as wide as it is allowed to be and the ladder
 * fits a *measured* width. A screen that wants a narrower display asks for it with `width(...)`, and
 * wrap-content is not available here.
 *
 * **The height: the ladder must not move it.** It drives the result's font size across five steps, and
 * without a floor the panel's height *is* the result's height, so a display whose height changes as you
 * type pushes a keypad down under the finger that is typing. The floor is the content height at the
 * largest step — measured, and argued in [resultHeightFloor], which is a separate file because this
 * one had no room for it — so all five steps share one panel height: exactly its content at the
 * largest one, slack below the result at the other four. **[heightBudget] is the one thing that moves
 * it, and it is a measurement of the screen rather than of the text**; see its own section.
 *
 * ## [heightBudget], and the ladder's second direction
 *
 * **This is the parameter that stops the panel squeezing the keypad off a short screen, and it is a
 * height measured by the caller rather than a breakpoint typed in here.** Until it existed the floor
 * was the content at the 56sp step and nothing else — **a fixed 220dp that could only be wrong in one
 * direction**, which is why a 640dp phone put the keypad 38dp below its own floor. A caller that knows
 * how much room is left passes it; this component takes the *smallest* ladder step whose content fits
 * and stops descending at the bound below. **The 48dp expression touch target and the 48dp action row
 * are in every step's content and cannot move** — the height comes off the result and off nothing else.
 *
 * **The bound is the result's own line height, not a step number.** [resultLineFloorIndex] stops at the
 * smallest step whose line is still as tall as the expression line's touch target, so the result can
 * never become the size of the control above it. **This is a derived limit and not a tuning
 * constant**, and it is the reason the ladder cannot be used to shrink the result into a control.
 *
 * **A budget larger than the content at the largest step is surplus, and the panel takes it** — see
 * [panelFloorPx] for why the alternative is worse. **[heightBudget] is therefore a two-sided statement
 * and not a ceiling**: the panel gives ground when the keypad needs it more, and takes the surplus back
 * when `AionSpacing.keyHeightMax` has stopped the keys from taking it.
 *
 * **Both halves are floors in the same direction, the same mechanism, and for the same reason.** A
 * floor raises the incoming constraint on the node's own axis: the width half works because
 * `RowColumnMeasurePolicy.kt:296-299` returns `max(crossAxisSpace, max(crossAxisMin, …))` and the
 * height half because `:292-295` returns `max(fixedSpace + weightedSpace, mainAxisMin)`. **A value
 * that changes under the user must not change the space the user is reaching into.**
 *
 * **The available width is measured, and never declared.** The ladder's entire job is fitting a
 * string to the width available to it, and a ladder fitted to a number typed into the source is
 * fitted to a width that is wrong on every device that is not exactly that wide — and it fails the
 * way a correct-looking component fails, silently picking a step and looking finished. So the width
 * comes off the element the result text actually occupies, and nothing here is allowed to ask for a
 * width instead.
 *
 * **The panel is the 20% `TRANSLUCENT` tier, and it is the reason that tier exists.** §7's table
 * names the display panel as this tier's first user, and the budget is a hard constraint rather than
 * a guideline, so the tier is not a choice this component gets to make. It also takes no backdrop
 * and no glow, both of which are read off the tier and neither of which a caller can hand to a tier
 * that has none.
 *
 * **The panel is as wide as it is allowed to be; a caller narrows it, never sizes it.** The `Column`
 * below carries `fillMaxWidth`, so the panel takes the whole available width even when [modifier] is
 * empty, and a screen that wants less asks for it with `width(...)`. Wrap-content is not available.
 *
 * The expression line is tappable and reports through [onExpressionClick], and it is
 * [AION_EXPRESSION_TOUCH_TARGET] tall. It keeps Material's default indication, unlike a key: §4.9's
 * `indication = null` was ruled for the key's own scale-and-brighten press, and this is a different
 * affordance — an editor affordance — not a key. Plan 5 owns the editing; this function owns the
 * affordance, its size and the content description.
 *
 * **The action row is at the foot of the panel, below the result, as phase-1 §4.6 draws it — and it
 * was not always.** Plan 4's brief said "rendered above the expression line"; that was the
 * controller's invention rather than the spec's, and design spec §2's D11 withdrew it. **§4.6's
 * sketch is the binding authority and it is unambiguous**, so the row is last and the reading order
 * is expression, result, actions — which is also the order a person reads a display panel top to
 * bottom, and the order the phase-1 sketch draws.
 *
 * **The position does not touch the floor, and that is arithmetic rather than luck.** Both
 * arrangements stack the same pieces with the same `keyGap` between each adjacent pair, and
 * [resultHeightFloor] adds them up — `pieces.sum() + gapPx * (pieces.size - 1)` — so a transposition
 * that leaves the piece count and the gap count alone produces the identical number. **A floor that
 * moved when a block was moved would be a floor with a position in it, and this one has none.** What
 * the transposition does change is where the *surplus* is read from — and it does not change with the
 * transposition: a Column arranges from the top, so every child is placed at offset zero and the slack at
 * the four smaller ladder steps falls **after the last child** — at the foot of the panel, below the action
 * row. Which is where it always was, and DisplayHeightFloor.kt says so. **A transposition moves a
 * block; it does not move where the leftover space goes.**
 *
 * **The row's height is measured rather than declared, and that is forced rather than chosen.** A
 * `@Composable () -> Unit` slot cannot report whether it emitted anything, so the only answer
 * available is the height it turned out to have — `actionRowHeightPx`, written by an
 * `onSizeChanged` on the row's own box. It is `0` on the first composition, which is the three-piece
 * floor and the correct one for an empty slot, and the row's own height on the frame after, which is
 * the four-piece floor. **The one-frame lag is the price of a correct floor and it is the same price
 * the width below already pays**, for the same reason: an `onSizeChanged` cannot have run before the
 * first layout. A display that grew a gap and then removed it as the row arrived would be worse, and
 * an empty slot leaves the floor at its Task 15 value to the pixel.
 *
 * **Two tokens are used away from the KDoc that defines them, and both are deliberate.** The gap
 * between the expression and the result is `AionSpacing.keyGap`, which `AionSpacing.kt:7` calls "the
 * vertical gap between key rows" — Plan 4's brief chose it, `sectionGap` is the token whose name
 * matches the use, and the brief's value is kept so the change stays reviewable. The same gap
 * separates the action row from the result above it, because a separator is a separator and the two
 * blocks are visually one. The content description is a literal, the first user-facing string in this
 * module: `CalculatorKey` takes one as a required parameter, this function's signature was fixed by
 * Plan 4's brief, and a string the module cannot parameterise is a Plan 5 localisation problem to
 * settle there.
 *
 * ## The two slots this gained, and both of them exist for a screen that has state
 *
 * **[expressionSlot] replaces the expression line and is `null` by default, which means "draw the
 * line this file draws".** The default is what keeps every existing call site compiling unchanged —
 * `ScreenPreview`, `DisplayGallery` and the gallery's own display all pass none — and the parameter
 * is nullable rather than defaulted-to-the-line so that a caller can say *resting* as well as
 * *editing*. A `@Composable () -> Unit` defaulted to the resting line cannot be swapped back to it:
 * the caller has already overridden it, so the only way out is a second copy of that `Text` in the
 * app module, and a second copy of a `Text` is a second thing a token change can leave behind.
 * **`null` is the resting line and anything else is the caller's, which is exactly the swap an
 * inline editor needs.**
 *
 * **It replaces the line rather than sitting over it, and that is arithmetic rather than taste.**
 * The editor must be handed the *plain* model — `1998`, not `1,998` — because every keystroke on it
 * comes back through the app's `ReplaceExpression` action to be re-tokenized. A grouped digit string
 * would go straight back into the model, which is the same defect the engine's plain-form guarantee
 * exists to prevent, and the resting line's own `displayExpression()` *is* grouped. So while the
 * user is editing there is exactly one string in play and it is the model's own: the resting line is
 * not on screen to disagree with it and put the caret in a different column. `1,998` is five
 * characters and `1998` is four, and that difference is the whole argument.
 *
 * **[errored] is §4.9's Error row, and it is two effects behind one flag.** The colour becomes
 * `statusDestructive` and the line takes `errorShakeOffset`, which is what makes this file the
 * consumer `AionMotion.errorShake` had no use for until now. **Per §4.3 the coral tint is the
 * treatment that survives `motion = false`, not a substitute for it**, so the colour is deliberately
 * not inside the shake's gate: a reduced-motion user is told the expression is wrong and simply does
 * not watch it move. The shake is bounded by construction — `errorShakeSpec()` returns a
 * `TweenSpec<Float>`, which neither `repeatable` nor `infiniteRepeatable` can be — so an error shakes
 * once over the token's own 300ms and stops, rather than for as long as the error shows.
 *
 * **The treatment is on the *result*, and [result] is the only string here that can carry it — which
 * is what makes the caller's job on the other half of this contract load-bearing.** §7.3 and §4.9 put
 * the tint and the shake on the result; phase 1 §3.4.4 wants a message on the expression line too,
 * and the expression line is the one string on this panel the user has to be able to *read and fix* —
 * so the treatment deliberately does not move there. **What makes both possible is that a caller with
 * an error has to put something on the result line**, which §3.4.4's reason for wanting a message
 * records ("that string ships in the UI") and which nothing arranged before: `errored` alone tints a
 * `Text`, and on a failed commit the result is null and the preview is null, so that `Text` drew the
 * empty string. **A coral empty `Text` and a shake on an empty box are a treatment with nothing to
 * treat.** `CalculatorScreen.resultLineFor` is what turns the flag into something a user can read —
 * see its KDoc for the precedence and for what the treatment is *not* used for.
 *
 * **This component cannot do it itself, and the reason is a module boundary rather than an
 * oversight.** The message is `ExpressionError.message`, which is an `:core:engine` type; §3.2 rules
 * that this module may not import an app type, and the design system does not depend on `:core:engine`
 * at all. So `errored` stays a `Boolean` here and the string is composed by the caller, which is the
 * same arrangement the action row's caption is already on. **A `String?` parameter here would have
 * been the alternative and it would have put an error vocabulary in a module that has none** — this
 * module has no string resources either, which is why "Edit expression" below is a literal.
 */
@Composable
fun CalculatorDisplay(
    expression: String,
    result: String,
    modifier: Modifier = Modifier,
    onExpressionClick: () -> Unit = {},
    actionRow: @Composable () -> Unit = {},
    expressionSlot: (@Composable () -> Unit)? = null,
    errored: Boolean = false,
    heightBudget: Dp = Dp.Unspecified,
) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    val motion = motionEnabled
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // The height the action row turned out to have, and 0 until it has been laid out. See the KDoc:
    // this is the only way a `() -> Unit` slot can report its own size.
    var actionRowHeightPx by remember { mutableIntStateOf(0) }
    // **The whole ladder, every step measured, and this is what let the panel shrink at all.** It used
    // to be a single measurement of the largest step, which is a floor that can only be right about a
    // screen with room to spare. Six layouts are asked for and the cache holds eight, so the cost is one
    // miss per theme change and a hit after it — see `displayLadderPx`.
    val ladderPx = remember(type, density, actionRowHeightPx) {
        displayLadderPx(type, density, measurer, actionRowHeightPx)
    }
    // **The budget in pixels, and `null` when the caller offered none.** `Dp.Unspecified` is the
    // "cannot measure a height yet" case — a gallery, a preview, the frame before the layout's own
    // `onSizeChanged` has run — and it is spelled as absent rather than as a very large number,
    // because `panelFloorPx` reads a large budget as *surplus* and would hand the panel the screen.
    val budgetPx = with(density) { heightBudget.takeIf { it.isSpecified }?.roundToPx() }
    // The bound, in pixels, and the one term of the floor that is not already in the ladder. It is the
    // expression line's own touch target rather than a number written here, so the two cannot disagree
    // about what "too small to be a result" means.
    val minResultLinePx = with(density) { AION_EXPRESSION_TOUCH_TARGET.roundToPx() }
    // A function of the theme, the density, the row and the budget, and **nothing the user typed** — so
    // the panel's height still cannot move as a result is typed into it, which is the ruling this file's
    // floor exists to keep.
    val resultHeightFloorPx = remember(ladderPx, budgetPx, minResultLinePx) {
        panelFloorPx(
            contentPx = ladderPx.content,
            budgetPx = budgetPx,
            lowestStep = resultLineFloorIndex(ladderPx.resultLines, minResultLinePx),
        )
    }
    val resultHeightFloor = with(density) { resultHeightFloorPx.toDp() }

    // The width the result text actually has, measured rather than declared. It is `0f` on the first
    // composition — `onSizeChanged` cannot have run yet — and `resultStepIndex` treats a non-positive
    // width as "nothing to fit into", so the first frame draws the largest step and the walk corrects
    // it on the frame after the measurement lands. `onSizeChanged`'s own KDoc calls that a one-frame
    // lag; it is the price of a real width and a wrong one is not worth paying.
    var availableWidthPx by remember { mutableFloatStateOf(0f) }
    // Keyed on the styles as well as the text and the width, because the steps are the styles: a
    // theme that moved a step must re-walk. Today `AionTypography.of()` takes no mode and both themes
    // build the same list, so the third key cannot change this answer — it is there for the theme
    // that can, and removing it would be the same incomplete key in a new place.
    //
    // **The walk is fed the drawn string and not [result], and that is the display face arriving.**
    // `displayText` splits the line into runs by what each bundled face can draw, so a result holding
    // one character Space-Gome has no glyph for is two `TextStyle`s wide — and fitting the ladder to
    // the plain `String` would choose a step for a width the device never draws.
    val resultText = type.displayText(result, AionTypeScale.result)
    val step = remember(resultText, availableWidthPx, type.resultSteps) {
        resultStepIndex(
            text = resultText,
            availableWidthPx = availableWidthPx,
            measure = { s, st -> measurer.measure(s as AnnotatedString, st).size.width.toFloat() },
            steps = type.resultSteps,
        )
    }

    // A `Float` in sp is what the step *is*, so it is animated as that `Float` and read back as sp.
    // The intermediate sizes a spring passes through are not ladder steps and are not meant to be —
    // §6.2 fixes the steps as discrete and forbids continuous scaling, and §6.3 gives the travel to
    // the next step as a spring. A result that resized continuously would be the thing §6.2 rules out.
    val targetSizeSp = type.resultSteps[step].fontSize.value
    // Reduced motion gates the animation, not the state: `snap()` still applies the target, so a
    // reduced-motion user reads the result at the correct step and simply does not watch it travel.
    // Passing the spring unconditionally would animate for the one group §4.3 names, and this is the
    // second component to have had that defect.
    val animatedSizeSp by animateFloatAsState(
        targetValue = targetSizeSp,
        animationSpec = if (motion) AionMotion.resultSize else snap(),
        label = "resultSize",
    )

    // Matte revision, like the preview: no panel chrome — the expression and result sit
    // directly on the accent background, anchored low in their block by the height floor.
    Column(
        modifier = modifier
                // **This `fillMaxWidth` is what stops the display oscillating, and it is the only
                // thing that does.** Changing the result's font size changes its measured text width,
                // so any width the walk is fed that the result influences is a feedback loop: the
                // ladder would fit to a width its own previous choice had moved. A `Column` sizes
                // itself to its widest child, and the widest child here is the result, so a column
                // without this line hands the walk its own output.
                //
                // It closes the loop because `fillMaxWidth` raises the incoming `minWidth` to
                // `maxWidth` *before* the content is measured, rather than widening itself after the
                // fact: `FillNode.measure` sets `minWidth = maxWidth = constraints.maxWidth` and then
                // measures its child with those constraints (`Size.kt:679-701`). The `Column`'s
                // measure policy passes that `minWidth` straight through as `crossAxisMin`
                // (`Column.kt:203-219`), and `RowColumnMeasurePolicy.kt:296-299` computes
                // `max(crossAxisSpace, max(crossAxisMin, …))` — so the width is `maxWidth`
                // whatever the children measure. The panel's width, not the result's.
                //
                // **Deleting this line is the reachable defect in this file, and the two
                // `fillMaxWidth`s on the `Text`s are not a substitute for it.** They are there for a
                // different reason, given at the result below. Read in foundation-layout 1.7.0.
                .fillMaxWidth()
                // `fillMaxWidth`'s twin on the other axis, and the ruling is that the ladder must not
                // move the panel's height. Placed **before** the padding, so the floor is the
                // `Column`'s whole height including its own insets and the slack lands below the
                // result rather than inside the padded box; `heightIn` leaves the width alone either
                // way, so the `onSizeChanged` reading below is untouched by it.
                .heightIn(min = resultHeightFloor)
                // `onSizeChanged` sits **after** the padding, and that is the position that reports
                // the content area *inside* the padding — the width the result text has, which is
                // what the ladder must fit, and which is the panel's width less `2 × sectionGap`.
                // Before the padding it would report the padded node, and every step would be chosen
                // against a width `2 × sectionGap` wider than the one the text is given, so a long
                // result would stay a step too large and ellipsise.
                //
                // Read in compose-ui 1.7.0 rather than guessed, because the two positions differ in a
                // way nobody remembers: `onSizeChanged` hands out the size of the *coordinator* that
                // owns its node, and `padding` is a `LayoutModifierNode` on this same node rather
                // than a node of its own, so it opens a coordinator boundary. After the padding the
                // owning coordinator is the one running the `Column`'s own measure policy, and that
                // is the content. Before it, the nearest coordinator is the padding's own, whose
                // size is `content + 2 × sectionGap`. See `NodeCoordinator.onMeasured` and
                // `NodeChain.syncCoordinators`.
                .padding(horizontal = AionSpacing.keyGap)
                .onSizeChanged { availableWidthPx = it.width.toFloat() },
        ) {
            // **The line, or the caller's stand-in for it, and never both.** See the KDoc: `null` is
            // the resting line, a non-null slot replaces it rather than covering it, and the reason
            // it has to replace it is that an editor and a grouped display of one model put the
            // caret in different columns and feed two different strings back into the tokenizer.
            //
            // **The swap is animated, and what it animates is the draw rather than the measure.**
            // Both halves occupy the same 48dp slot — the line's own touch-target floor and the
            // editor's, which is the same figure by the token above — so a cross-fade with a
            // near-unity scale ([EXPRESSION_SWAP_INITIAL_SCALE]) cannot move the panel under the
            // finger that tapped it, which is the one thing this file's floor exists to prevent.
            // The target state is the resting/editing *fact* rather than the slot lambda itself,
            // because a lambda's identity is a new object on every recomposition and keying the
            // transition on it would restart the swap on every keystroke the editor reports.
            // Under reduced motion both halves are `None` and the swap is outright, which is the
            // `None` spelling a `transitionSpec` takes.
            val slot = expressionSlot
            AnimatedContent(
                targetState = expressionSlot == null,
                transitionSpec = {
                    if (motion) {
                        (fadeIn(AionMotion.panelFade) +
                            scaleIn(
                                animationSpec = AionMotion.panelFade,
                                initialScale = EXPRESSION_SWAP_INITIAL_SCALE,
                            )).togetherWith(fadeOut(AionMotion.panelExit))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "expressionSwap",
            ) { resting ->
                if (resting) {
                    Text(
                        text = type.displayText(expression, AionTypeScale.expression),
                        style = type.expression,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            // **The touch target, and before the `clickable` so the pressable node is the
                            // 48dp one rather than the text inside it.** `clickable` applies no minimum of
                            // its own, so without this the one control that opens the editor is a ~24dp
                            // strip — see `AION_EXPRESSION_TOUCH_TARGET`. The floor this line changes is
                            // tracked by `resultHeightFloor`, or the panel would be one line shorter than
                            // its own content.
                            .heightIn(min = AION_EXPRESSION_TOUCH_TARGET)
                            .clickable(onClick = onExpressionClick)
                            // A literal, where `CalculatorKey` takes one as a required parameter. The
                            // signature was fixed by Plan 4's brief and this module has no string resources;
                            // see the KDoc for why it is not widened here.
                            .semantics { contentDescription = "Edit expression" },
                    )
                } else {
                    slot?.invoke()
                }
            }
            // `keyGap`, not `sectionGap`: Plan 4's brief named it, and it is kept rather than quietly
            // changed so the decision stays reviewable. `AionSpacing.kt:7` calls this the gap between
            // key rows, so the token is being used outside its own definition — see the KDoc.
            Spacer(Modifier.height(AionSpacing.keyGap))
            Text(
                text = resultText,
                style = type.result.copy(fontSize = animatedSizeSp.sp),
                // **§4.9's coral, and it is outside the shake's gate on purpose.** `errorShakeOffset`
                // returns `this` untouched with motion off, so a reduced-motion user would be left
                // with a confident white number beside an expression the calculator has just refused.
                // The colour is the treatment that survives §4.3; the shake is the one it does not.
                color = if (errored) colors.statusDestructive else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                // **This one is for the end alignment, not for the width's stability.** The `Column`
                // above already pins the width, so nothing here is load-bearing for the loop and
                // deleting it would not make the display oscillate. What it buys is that the row the
                // figure sits in is the panel's full width, so `TextAlign.End` has a row to align
                // against: without it both texts are only as wide as their content and a
                // right-aligned result would be right-aligned against itself. The same call is on the
                // expression above, and there it also widens the touch target of the tap.
                //
                // **The shake is last so it moves the text and not the row.** `graphicsLayer` is a
                // draw-and-layout transform, so the layer is applied outside `fillMaxWidth` and the
                // panel's own measurement — which the result ladder is fitted to — does not move.
                modifier = Modifier
                    .fillMaxWidth()
                    .errorShakeOffset(shake = errored, motion = motion),
            )
            // The row, last in the column, as §4.6 draws it. Wrapped so it can be measured, with its
            // separator emitted only once it has been: the order is load-bearing, because the `if`
            // reads the *previous* layout's height, so the separator is one frame behind the row on
            // the way in and the row is never pressed against the result by nothing. A `Spacer` placed
            // above the `Box` unconditionally would put a `keyGap` under the result on a display with
            // no action row at all, which is a panel one gap too tall for content it does not contain.
            if (actionRowHeightPx > 0) {
                // `keyGap`, for the same reason the expression/result gap uses it: the two blocks are
                // visually one, and a separator is a separator. See the KDoc.
                Spacer(Modifier.height(AionSpacing.keyGap))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { actionRowHeightPx = it.height },
            ) {
                actionRow()
            }
    }
}
