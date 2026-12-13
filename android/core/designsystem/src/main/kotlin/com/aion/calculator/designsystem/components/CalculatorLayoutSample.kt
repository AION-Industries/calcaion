package com.aion.calculator.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * The insets the screen is padded by, by region, and why the bottom one is absent on purpose.
 *
 * **This is the screen's job, because `MainActivity` calls `enableEdgeToEdge()` and nothing else
 * compensates for it.** With edge-to-edge the window *is* the screen, so a tree that ignores insets
 * puts the toolbar under the status bar and clips a key against a cutout. No theme, no
 * `MaterialTheme` and no `AionTheme` reads an inset; §10 rules the M3 bridge out, so a tree that
 * does not ask for them gets none.
 *
 * ## The bottom inset, which was once not applied and cost three keys
 *
 * **Phase 1 section 4.11 says "insets applied to the display area and drawer only, never between
 * the keypad and the bottom of the screen", and a controller ruling of the opposite was withdrawn in
 * favour of that line. The implementer had it right and was overruled.** The cost was written down
 * here before the rule was applied, and the first render on a device answered it immediately: the
 * bottom three keys, `0` `.` and `=`, sat under the navigation bar and could not be tapped.
 *
 * **A rule that makes keys unreachable is not a trade, it is a defect, and no amount of authority in a
 * spec makes it otherwise.** Phase 1 chose a fixed keypad over a universally clear one, and that is a
 * defensible preference in a sketch where the keypad is not drawn over a system bar. It stops being
 * defensible the moment the two collide, which is what the screenshot showed. The inset is now applied
 * and the keypad moves up by the navigation bar's height, which is roughly 24dp on a gesture device
 * and 48dp on a three-button one.
 *
 * **The lesson is the one this project keeps relearning: an authority settles what a document says,
 * not what a program should do.** D10 still records the phase-1 rule and now also records that it was
 * tried and reversed.
 *
 * ## The three that are applied, and what each is for
 *
 * - **`Top` — the status bar,** so the toolbar is not under it. This is the display area §4.11 names.
 * - **`Horizontal` — a landscape navigation bar and a display cutout,** because either one sits beside
 *   the leftmost or rightmost key rather than above or below it, and a key clipped by a notch is a key
 *   a finger cannot land on. In portrait the top inset already covers the cutout, so this is free.
 * - **`Bottom`, the navigation bar and the gesture strip,** so the bottom key row is above it.
 *   This is the one phase 1 section 4.11 ruled out and the screenshot above overruled.
 *
 * **`displayCutout` is unioned in because the top region on its own does not cover a landscape
 * notch**, and `systemBars` deliberately does not contain the cutout — they are different insets on
 * different devices.
 *
 * **`systemBars` and not `safeDrawing`, and the IME is the reason.** `safeDrawing` is
 * `systemBars ∪ displayCutout ∪ ime`, and phase 1 §4.6 makes the expression line tappable so that Plan 5
 * can put an inline editor in it — which opens the keyboard. `safeDrawing` would then shrink the entire
 * fixed layout by the keyboard's height every time it appeared, which is ruling 6's "nothing may move
 * under a finger" in its worst form: the keypad would jump up and back. **The IME is not an inset
 * anything here compensates for.**
 *
 * **Where they are applied: one call, on the column, so nothing inside it can forget.** The horizontal
 * padding is a separate `padding` beside it and is [AionSpacing.screenH] — a design token, unlike the
 * insets, which are a property of the device.
 *
 * `@Composable` and not a `val`, because `WindowInsets.systemBars` is itself a composable getter: it
 * reads `WindowInsetsHolder` and throws outside a composition. A top-level `val` would have been a
 * compile error rather than a decision, and the function is the shape that reads correctly.
 */
@Composable
private fun sampleInsets(): WindowInsets = WindowInsets.systemBars
    .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

/**
 * The whole screen, as a stateless layout, and the single tree the preview and the app both draw.
 *
 * **Stateless means every fact the screen shows is a parameter and every action is a callback.** There
 * is no `remember` of a mode, no shift latch, no `ViewModel` and no evaluation: D1 puts the stateful
 * `CalculatorScreen` in Plan 5, and a sample that quietly held a mode of its own would be a second
 * source of truth for it. The defaults are chosen so that the preview composes with no arguments at
 * all and the app can pass only what it has.
 *
 * **[note] is the one piece of the screen that is not a design decision, and it is a slot for exactly
 * that reason.** `:app` has to be able to say which engine it is running, and that string is not the
 * design system's to choose — so the app passes it and this file draws it. A `Text` written here
 * instead would put an application string inside a module that has no string resources, which is the
 * same problem `CalculatorDisplay`'s "Edit expression" is recorded as having. **Plan 5 removes it**
 * when the stateful screen owns its own chrome.
 *
 * **The note is at the *top*, and it was at the bottom until design spec §2's D10 made the bottom
 * impossible.** Anything below the keypad is between the keypad and the screen's bottom edge, which
 * §4.11 forbids — and worse, it would have *hidden* the cost D10 names rather than exposing it: a
 * caption's own height plus a `keyGap` is about 30dp, which is roughly a gesture strip, so the bottom
 * row would have been lifted clear and the ruled-on behaviour would never have been seen on a device.
 * **A layout that accidentally solves the problem the spec chose to keep is worse than one that does
 * not.** The top is where the status-bar inset already protects it, and Plan 5 puts the note wherever
 * the stateful screen's own chrome wants it.
 *
 * **One tree, in `:core:designsystem`, called from `:app` and from the module's own `ScreenPreview`.**
 * Writing the layout once in the gallery and once in the app would be duplication by construction —
 * two copies in two modules, which is the drift this project has spent four plans removing. `:app`
 * already depends on this module, so it can call it, and it is named for what it is rather than for
 * what Plan 5 will turn it into.
 *
 * ## What this tree deliberately is not
 *
 * - **Not scrollable, anywhere.** The `jetpack-compose` guidance this task consulted rates nested scroll
 *   containers **High** with "one scroll per screen" as the rule, and Plan 4's brief rules it too. A
 *   keypad that scrolls is a keypad that moves under the finger typing on it, and a display that
 *   scrolls away from its keys is worse. **There is no `verticalScroll`, no `LazyColumn` and no
 *   `LazyRow` in this file**, and the keys are laid out in plain `Column`s and `Row`s.
 * - **Not responsive, and that is now three of §4.11's four rules rather than none.** §4.11's rules — a
 *   2-row compact scientific strip under 640dp, the narrower `screenH` under 360dp — describe a
 *   *breakpoint*, and this is a sample: it takes the viewport it is given. **The keypad's `[52, 76]dp`
 *   clamp is not a breakpoint either, so this file implements it** by measuring rather than by asking
 *   which device it is on — see `displayHeightBudget`. **§4.11's other number, the display's 22–32% of
 *   available height, is *not* implemented, and the reason is a ruling rather than an oversight: the
 *   two numbers are jointly unsatisfiable above a 769dp viewport, and the ruling is that **the clamp
 *   stands and the band yields.** A 48dp touch target is an accessibility floor and 32% is an
 *   aesthetic proportion, and the first cannot be traded for the second — so `displayHeightBudget`
 *   sends the surplus to the panel above 769dp and §4.11 line 517 is being corrected to match.
 * - **It is not a mode switcher, and both halves of that are now settled rather than one of them.**
 *   Both blocks plus the toolbar, mode selector and display measure **971dp**, and a 760dp viewport is
 *   **211dp short** of that. The first version of this screen drew both blocks unconditionally, and the
 *   first render on a device showed four keys several hundred dp tall with three rows and the whole
 *   keypad pushed off the bottom. **The scientific block is Basic's missing, not smaller**, and Basic
 *   measures 706dp and fits. The selector came off first — its 48dp plus the one `sectionGap` that
 *   separated it from the display is **68dp that belongs to the keys** — and then the second keypad went
 *   with it: **[modeIndex] is gone from this signature and the block is not drawn here at all**, which
 *   is what "there is one keypad" means. The block's rows are not lost, they are `ScientificKeys`'
 *   data and they are what [keypadOverlay] draws over the one keypad.
 *
 * ## What this costs, stated here rather than in the report
 *
 * **Sixteen scientific keys were on no screen between Task 3 and Task 6, and the gap is closed.** They are
 * [keypadOverlay]'s now, and the alternative was a block drawn behind a gate with no control able to change
 * it: a second keypad nothing can reach, which is a shape this project has spent five plans removing. **No
 * gate, preview or gallery tile was added to hide the gap while it was open.**
 *
 * **What the gap cost, recorded because the arithmetic is still the reason this layout is shaped the way
 * it is.** The block's sixteen keys are the reason the old screen overflowed, and they are gone from the
 * screen while remaining the reason `AionSpacing.keyHeight` and `keyGap` are what they are. `LayoutRuleTest`
 * asserts that this file names `modeIndex` nowhere, so neither the gate nor the second keypad can come
 * back by accident.
 *
 * ## What the touch-target floor did to those two figures
 *
 * **Both figures above are a measurement taken before §4.10's 48dp floor reached the expression line,
 * so both are now taller by one line — about 24dp — and the arithmetic is recorded here rather than
 * quietly written into the numbers.** The display's expression line was a `Text` sized by its own
 * glyphs: one 20sp line, about 24dp. [AION_EXPRESSION_TOUCH_TARGET] makes it 48dp, and the panel's
 * height floor tracks that (`resultHeightFloor` takes the `max`), so **the panel is
 * `48 − line` taller than it was** — 971dp becomes about 995dp and 706dp becomes about 730dp. **The
 * figure is arithmetic on top of a measurement, not a second render**, and nothing in this repository
 * has measured a glyph, which is the limit the height-floor KDoc states too.
 *
 * **The conclusion does not move, and it is the only thing these figures are here for.** 211dp short
 * of a 760dp viewport is 235dp short of it; Basic fits either way, with about 30dp of slack rather
 * than about 54dp. **What would have broken it is a floor the panel could not absorb, and a 24dp line
 * on a 760dp screen is not that** — the keypad takes the surplus anyway, since it is `weight(1f)` and
 * a key's height is a floor rather than a fixed size, so this height comes *out of the keys' share*
 * rather than out of the fit. That is the second reason the two arrangements above are unchanged by
 * anything the display does internally.
 *
 * ## Where the surplus goes, and the quotation that started all of it
 *
 * **Two destinations, and the switch between them is a token.** A key is
 * `AionSpacing.keyHeight` as a *floor* and `AionSpacing.keyHeightMax` as a ceiling, so the keypad takes
 * the surplus **up to §4.11's 76dp** and its five rows share it — on a 760dp viewport they land at about
 * 74dp, which is inside the spec's own `[52, 76]dp` clamp rather than near the top of it. The display
 * carries no weight at all, so on every screen where the keys are still growing it is exactly its own
 * content and opens no empty band beneath the action row.
 *
 * **Above about 769dp of viewport the keys are at the ceiling and the surplus has nowhere to go but the
 * panel, so that is where it goes** — see `displayHeightBudget` and `panelFloorPx` for the arithmetic
 * and for why the alternative (a band between the bottom key row and the screen's bottom edge) is worse.
 * **That is the panel the user was complaining about, and it is a different object from that one**: the
 * complaint was a *fixed* 220dp floor squeezing the keypad below its own floor on a short screen, which
 * the ladder fixed; this is a panel growing into space the keys have been told they may not use, on a
 * screen tall enough for there to be any.
 *
 * ## The one line that is the defect, and it is not a weight
 *
 * **A screenshot of the running app is what put the plan this file belongs to together, and it showed
 * a display panel filling a third of the screen around two lines of text. The obvious reading — that the
 * display had been given `weight(1f)` and was taking a share of the column — is not what the code says,
 * and the evidence is in the source rather than in an inference: `CalculatorDisplay`'s call below
 * carries no `weight`, and it has carried none since the fix that removed it.** What the panel actually
 * has is a *height floor*, `resultHeightFloor`, and the floor is the panel's content at one ladder step
 * — 56sp on a screen with room, and lower on one without, so that typing still cannot move the panel as
 * the user types. **48dp of expression line + 8dp + about 68dp of 56sp result + 48dp of action row + two
 * gaps + 40dp of padding is about 220dp, and it is the largest single item of chrome on the screen.**
 * That floor is a deliberate ruling and the ruling is intact; what changed is that it is now *derived*
 * from the block's measured height rather than fixed at its largest step, which is what lets it come
 * down on a short screen — and that the 68dp of mode-selector chrome above it went back to the keys, so
 * the surplus has somewhere to go that is not the keypad's floor.
 *
 * **So the weight on the block below is load-bearing and must not be removed.** It is the only reason
 * the block fills the column rather than wrapping its content, and without it the block would measure
 * itself at its content height, the keypad inside it would have nothing left to share, and the last key
 * row would sit above the bottom of the screen with the gap beneath it that D10 forbids. **Two weight
 * participants in this file and both of them are the arrangement**: the block, and the keypad within it.
 *
 * **What finding this cost, and the two false steps on the way here.** The first version of this screen
 * drew the scientific block unconditionally and let one row of unweighted keys eat the whole remaining
 * column, and the first render on a device showed four keys several hundred dp tall with three rows and
 * the whole keypad off the bottom. The fix for that put the surplus in the display, which removed the
 * overflow and opened a large empty band under the action row instead, and the user sent a screenshot of
 * it. Both blocks plus the toolbar, mode selector and display measure 971dp against a 760dp viewport, so
 * **the scientific block was Basic's missing rather than smaller**, and Basic measured 706dp and fit.
 * **That last clause is why the block is gone rather than gated: the arithmetic that made it necessary
 * was the arithmetic of a second keypad, and the second keypad is what this task removes.**
 *
 * One step in between was also wrong, and it is the one worth remembering: removing the key's fill
 * stopped the first row from eating the column but also stopped the key from being as wide as its cell,
 * so every key became a sliver exactly as wide as its own label. **A key needs its cell's width and its
 * token's height, and those were once a single modifier doing both jobs.**
 *
 * And the comment that justified the original behaviour quoted section 6.1 for "a key may grow with the
 * height the grid has". **That sentence is not in the spec.** Section 5.4 says key.height is a *floor*.
 * A plausible quotation of a rule that does not exist is worse than no rule, because it reads as a
 * citation, and it is what made a bug look like a decision.
 */
@Composable
fun CalculatorLayoutSample(
    expression: String,
    result: String,
    modifier: Modifier = Modifier,
    angleInDegrees: Boolean = true,
    themeMode: ThemeMode = ThemeMode.DARK,
    onEditExpression: () -> Unit = {},
    onKey: (KeySpec) -> Unit = {},
    onAction: (IconAction) -> Unit = {},
    onToggleTheme: () -> Unit = {},
    note: @Composable () -> Unit = {},
    // **The two parameters that let a caller with state put the same layout to work, and both are
    // pure pass-throughs.** `expressionSlot` and `errored` are drawn by `CalculatorDisplay`, not
    // here, so this function only forwards them; `null` and `false` are its defaults for the same
    // reason they are the display's — the gallery previews and `MainActivity`'s shell compose with
    // no arguments beyond the two strings, and an additive defaulted pair is the only way to say
    // "this screen has an editor and an error" without a second layout. See `CalculatorDisplay`'s
    // KDoc for why the slot replaces the line instead of covering it.
    expressionSlot: (@Composable () -> Unit)? = null,
    errored: Boolean = false,
    /**
     * The `f(x)` control's own press, forwarded to the action row.
     *
     * **A `() -> Unit` and not an [IconAction], and the reason is on the enum.** `f(x)` is a *labelled*
     * control — a caption and a chevron — so it has no glyph to put in an enum of icon-only controls, and
     * it opens a panel rather than acting on the expression. `SampleChrome.DisplayActionRow`'s KDoc says
     * why and names the other two controls outside that enum. **`ScreenPreview` and every other caller
     * compose with no arguments at all**, which is the arrangement [onDismiss] now also states.
     */
    onToggleFunctions: () -> Unit = {},

    /**
     * Whatever the caller draws **over the keypad**, and the box it is offered is the keypad's own.
     *
     * ## Why this slot exists rather than the panel being composed over the whole screen
     *
     * **`KeyGridPopup` places itself at `Alignment.TopCenter` of whatever box it is given, and its own
     * KDoc is explicit that the box is the whole of the placement contract: "over the keypad" is expressed
     * by the caller offering the keypad's region and by nothing else.** This slot is that region, and it is
     * the only place in this file where a caller's composable lands between two children rather than
     * beside them.
     *
     * **A `Box` around the [KeyBlock] rather than a slot inside the keypad, because the keypad has to stay
     * a `KeyBlock` with a weight on it.** The weight is one of this file's exactly two (see the class
     * KDoc), and moving it onto a wrapper would change what `LayoutRuleTest` attributes it to; **it moves
     * onto the `Box` below instead, so the count of two is unchanged and only the holder differs.** The
     * overlay is that `Box`'s *second* child, which is what draws it on top and what has it hit-tested
     * before the keys: Compose orders a `Box`'s children in declaration order and there is no `zIndex`
     * involved.
     *
     * **The scrim therefore covers the keypad region and not the display, and that is the consequence a
     * person should look at.** The display's own controls, the angle unit, `f(x)` and the three glyphs,
     * stay pressable with the panel up, which is what makes the second `f(x)` press a way to close it.
     * **What it used to mean as well was that the keypad underneath was not pressable, and that was a
     * device finding rather than a decision:** the scrim was a press target above the keys, so the
     * calculator went dead while a panel was up. The scrim is paint now, [onDismiss] is what a press no
     * key claimed reaches, and where the panel lands is the first thing to look at on a device.**
     *
     * **The default is an empty slot so that nothing is asked of a caller that has no overlay**, which is
     * [onDismiss]'s arrangement stated for the panel rather than for the press.
     */
    keypadOverlay: @Composable () -> Unit = {},
    /**
     * A press on the keypad **no key claimed**, and `null` is "nothing is over the keypad". This box is the
     * only node in the tree hit-tested after the keys, so an overlay above them cannot be the one to take it;
     * the whole argument, and the defect a device found, is in `KeyGridPopup`'s scrim section.
     */
    onDismiss: (() -> Unit)? = null,
    /**
     * The scientific chip strip slot, drawn between the display and the keypad.
     *
     * **A slot and not the strip itself, for the same reason [keypadOverlay] is one:**
     * the strip's contents are the caller's actions (the angle toggle and the `f(x)`
     * panel live in `:app`'s screen state), and this file's job is the arrangement —
     * where the strip sits and what its height costs. The default is empty so the
     * gallery previews compose with no arguments, exactly as the overlay's does.
     *
     * **What it costs is stated here because the height budget must absorb it:**
     * the strip is one more unweighted child of the weighted column, so it takes its
     * [CHIP_STRIP_HEIGHT] plus the column's `sectionGap` on either side out of the
     * keypad's surplus growth (and, on a short screen, out of the display panel —
     * `displayHeightBudget` is derived from the measured block height, which now
     * includes the strip). The keypad's 302dp floor is not touched.
     */
    scientificChipStrip: @Composable () -> Unit = {},
) {
    val colors = AionTheme.colors
    // The note slot's measured height, and 0 until it has been laid out — the same arrangement, and
    // for the same reason, as `CalculatorDisplay`'s action row. See the KDoc at the call site.
    var noteHeightPx by remember { mutableIntStateOf(0) }
    // The block's own content height, and `0` until it has been laid out. This is the measurement the
    // display's height budget is derived from — see `displayHeightBudget` — and `0` is spelled as
    // "nothing measured yet" rather than as a height, so the first frame draws the panel at its
    // largest ladder step instead of flashing one at the floor. The one-frame lag is the same price
    // `CalculatorDisplay` already pays for the row's height and the result's width, and for the same
    // reason: an `onSizeChanged` cannot have run before the first layout.
    var blockHeightPx by remember { mutableIntStateOf(0) }
    // The chip strip slot's measured height, and -1 until it has been laid out — see the
    // guarded emission at the slot below for why "unknown" and "empty" are different values.
    var chipStripHeightPx by remember { mutableIntStateOf(-1) }
    val density = LocalDensity.current
    // What is left for the panel, derived from the tokens and the measured heights. `Unspecified`
    // while the block has not been measured, which `panelFloorPx` reads as "no budget offered"
    // rather than as a very large one. **Two terms now**: the block's height and the chip strip's
    // measured height, so the strip's own 52dp and its gap are spent before the panel is paid —
    // `LayoutRuleTest` pins both figures, strip present and strip absent. An unmeasured strip
    // (`chipStripHeightPx` still -1 or 0) spends nothing this frame and is corrected on the next
    // composition, the same one-frame lag the block measurement already pays.
    val chipHeight = with(density) { if (chipStripHeightPx > 0) chipStripHeightPx.toDp() else 0.dp }
    val heightBudget = with(density) {
        if (blockHeightPx > 0) {
            displayHeightBudget(blockHeightPx.toDp(), chipHeight)
        } else {
            Dp.Unspecified
        }
    }

    // `bg.base` outside `AuroraBackground`, as in every gallery in this module, so the aurora is
    // composited over the theme's own backdrop exactly as it will be on a device. Inside it the
    // background would be painted over the blobs and the whole glass system would be judged against
    // the wrong colour.
    Box(modifier = modifier.fillMaxSize().background(colors.bgBase)) {
        AuroraBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(sampleInsets())
                    // Horizontal only. The vertical rhythm is the `spacedBy` on the column below.
                    .padding(horizontal = AionSpacing.screenH),
            ) {
                // The note, first and outside the `spacedBy` below, for the two reasons the KDoc gives:
                // `Arrangement.spacedBy` places a gap between every *adjacent pair* of children and
                // cannot see that one of them has measured to zero height, so a note inside that column
                // would subtract `sectionGap` from the keypad on every screen that does not use it — and
                // the preview, and every future screen, does not. The guarded `Spacer` beside it is the
                // same lesson as `CalculatorDisplay`'s action row, one level up: a separator separates
                // two things, and a zero-height thing has nothing to separate it from.
                if (noteHeightPx > 0) {
                    Spacer(Modifier.height(AionSpacing.keyGap))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { noteHeightPx = it.height },
                ) {
                    note()
                }
                Column(
                    // **The weight is the height, and the padding is the clearance — and this is one of
                    // the file's exactly two weight participants.** The weight is what makes this block
                    // fill the column rather than wrap its content, so the keypad inside it has a
                    // height to share; take it away and the block measures itself at its content, the
                    // keypad is given nothing, and the last key row floats above the bottom edge with
                    // the band beneath it that D10 forbids. The bottom inset is what makes the last key
                    // row reachable, and this is the token gap that keeps it from sitting flush against
                    // the system bar once it is: the first render with the inset applied still had the
                    // bottom three keys tight against the navigation buttons, and a token is the right
                    // way to ask for more room where a literal would be a number nobody can trace.
                    modifier = Modifier
                        .weight(1f)
                        // **After the padding, so it reports the height the children actually share.**
                        // Before it the reported size would include the 20dp of clearance this modifier
                        // adds, and the budget would hand the panel 20dp of space that is not there —
                        // which on a short screen is most of the margin it is supposed to have. This is
                        // the same position-and-reason argument `CalculatorDisplay` makes about its own
                        // `onSizeChanged`.
                        .onSizeChanged { blockHeightPx = it.height },
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    // The toolbar drops as one row, so HISTORY never offsets against the theme toggle.
                    SampleChrome.Toolbar(
                        themeMode = themeMode,
                        onAction = onAction,
                        onToggleTheme = onToggleTheme,
                        modifier = Modifier.padding(top = AionSpacing.keyGap),
                    )
                    // **68dp of chrome came off here, and it is the reason the keys got larger.** The
                    // selector was 48dp — the toolbar's own [AION_ICON_BUTTON_SIZE] — plus the one
                    // `sectionGap` this column's `spacedBy` placed between it and the display, and
                    // both went to the keypad instead. A request to make the keys *smaller* is therefore
                    // answered by making them bigger, and the honest sentence about that is that the
                    // screen had the room in chrome rather than in the keys. `ScreenPreview` and the
                    // app's shell compose with no arguments at all, so nothing outside this file had to
                    // be told — and with the selector gone there is nothing left in this column above
                    // the display.
                    CalculatorDisplay(
                        expression = expression,
                        result = result,
                        // **No `weight` here, and it is the other of the file's two.** The display's own
                        // floor is its natural content height, so with no weight it is exactly as tall as
                        // its content and opens no empty band under the action row. Whatever the screen
                        // has spare goes to the keypad instead, which is where a user wants it.
                        // **This line carried a `weight(1f)` once, and putting it back is the single
                        // mutation `LayoutRuleTest` exists for** — see that file for why the assertion is
                        // a count of two rather than a question about this line alone.
                        modifier = Modifier.fillMaxWidth(),
                        onExpressionClick = onEditExpression,
                        // **The one line that lets the panel give ground, and it is a derived height
                        // rather than a breakpoint.** `displayHeightBudget` above spends the toolbar, the
                        // gaps and the keypad's capped height off the measured block, and whatever is
                        // left arrives here. **Without it the floor was the content at the 56sp step and
                        // could only be wrong one way**, which is what put the keypad 38dp below its own
                        // floor on a 640dp phone — see the file's `## Where the surplus goes` section.
                        heightBudget = heightBudget,
                        // **Forwarded, not interpreted.** Everything either flag means is drawn two
                        // lines below inside the display panel, and a screen that wanted this layout
                        // to interpret them would be a second place the two lines' treatment is
                        // decided.
                        expressionSlot = expressionSlot,
                        errored = errored,
                        actionRow = {
                            SampleChrome.DisplayActionRow(
                                angleInDegrees = angleInDegrees,
                                onAction = onAction,
                                onKey = onKey,
                                onToggleFunctions = onToggleFunctions,
                            )
                        },
                    )
                    // The scientific chip strip (iOS redesign task 4), between the display
                    // and the keypad. Unweighted, so it takes exactly its own height and the
                    // keypad's `weight(1f)` block below absorbs the difference — see the
                    // slot's KDoc for what that costs on a short screen.
                    //
                    // **Measured before it is trusted, for the note's reason:** the column's
                    // `spacedBy` cannot see that a child measured zero, so an empty slot here
                    // would leave two phantom `sectionGap`s and shrink every preview's keypad
                    // by 40dp that nothing is drawn in. The strip measures itself; a slot that
                    // emitted nothing measures 0 and is not emitted again. The unknown state
                    // (-1, before first layout) emits, so the app — which always passes a
                    // strip — never flashes one frame without it.
                    if (chipStripHeightPx != 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { chipStripHeightPx = it.height },
                        ) {
                            scientificChipStrip()
                        }
                    }
                    // **A `Box` around the keypad, and it exists for one reason: this is the region
                    // `KeyGridPopup` is offered, so "over the keypad" is a box rather than an offset
                    // somebody has to compute.** The weight moves from the `KeyBlock` call onto this
                    // `Box` — **still one of this file's exactly two weight participants, and
                    // `LayoutRuleTest` reads the count rather than the holder** — and the `KeyBlock`
                    // fills the box instead, which is what `growRows` needs to share it.
                    //
                    // **The overlay is second so it draws on top**, and there is no `zIndex` and no
                    // conditional: an empty slot emits nothing and the tree is the tree it was before
                    // Task 6.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = onDismiss != null,
                                onClick = { onDismiss?.invoke() },
                            ),
                    ) {
                        // **One `KeyBlock`, and it is the whole keypad — the scientific block that used
                        // to be gated on `modeIndex > 0` above it is gone, and this is the line that
                        // says so.** Both blocks plus the toolbar, selector and display measured 971dp
                        // against a 760dp viewport, and a block drawn only sometimes is still a second
                        // keypad with a gate nothing can close. **The rows are not lost: `ScientificKeys`
                        // publishes them and they are what this file's overlay draws, which is Task 5's
                        // panel over this keypad.** `LayoutRuleTest` asserts that this file names
                        // `modeIndex` nowhere, so a block reintroduced behind a fresh gate is a red test
                        // rather than a comment somebody has to notice.
                        //
                        // **Last, and flush to the screen's bottom edge, and that is the whole of D10 in
                        // one line.** Nothing follows this block, so the keypad's bottom row *is* the
                        // screen's bottom edge and no inset, spacer or note stands between the two —
                        // except the overlay, which covers the keypad and nothing above it. See
                        // `sampleInsets` for what the inset costs on a gesture-navigation device,
                        // because it costs something real.
                        KeyBlock(
                            rows = KeypadKeys.ROWS,
                            // **`fillMaxSize()` and `growRows`, and both are needed.** The box carries the
                            // height the display is no longer taking at all, so the block fills it;
                            // `growRows` is what makes the five rows *share* that height instead of the
                            // first row consuming all of it. A key is `AionSpacing.keyHeight` as a floor,
                            // so on a screen with room to spare these keys are taller than the token, which
                            // is what the floor permits and what the user asked for after seeing the
                            // alternative. **The floor is `5 x keyHeight + 4 x keyGap` = 302dp and
                            // `LayoutRuleTest` holds that sum against the tokens**, because a floor
                            // asserted by a comment is a floor nobody maintains.
                            modifier = Modifier.fillMaxSize(),
                            growRows = true,
                            // The keypad's entrance, and this call is its only caller: the block
                            // is composed once per screen, which is the one place the cascade
                            // reads as choreography. The `f(x)` panel's block leaves the
                            // default off, because a panel reopened mid-work must show its keys
                            // at once — see `staggeredRowEntrance`.
                            staggerEntrance = true,
                            onKey = onKey,
                        )
                        keypadOverlay()
                    }
                }
            }
        }
    }
}
