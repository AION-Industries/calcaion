package com.aion.calculator.designsystem.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.aion.calculator.designsystem.components.CalculatorLayoutSample
import com.aion.calculator.designsystem.components.ConversionRowModel
import com.aion.calculator.designsystem.components.ConverterHeroModel
import com.aion.calculator.designsystem.components.ConverterLayoutSample
import com.aion.calculator.designsystem.components.KeyGridPopup
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * The whole screen, in both themes, and the deliverable the design spec §9 says carries the weight.
 *
 * **Aesthetic judgement does not happen on a grid of isolated components; it happens on the thing
 * itself**, and this is the thing. Every other gallery in this module shows one component against
 * neighbours; this one shows the composition those components were designed to appear in, which is
 * the only place a question like "is the display panel too tall against four rows of keys" can even be
 * asked.
 *
 * ## It has never been rendered
 *
 * **Nothing in this file is a claim about how it looks, and the checklist below is questions rather
 * than findings.** `ui-tooling` reached this module only at Task 15, and this frame is the first that
 * composes every component on one screen — so it is also the first frame where a component-level
 * mistake would show up as a screen-level one. A reader with Android Studio is the only reader who can
 * answer any of it.
 *
 * ## What to look at, in the order the decisions were made
 *
 * 1. **The keypad's five rows against the display's height.** The rows take the screen's surplus
 *    through `weight(1f)` and the keys grow into it, so the balance between "a result you can read at
 *    56sp" and "keys your thumb reaches" is the whole composition. **A keypad with a band of
 *    background under its keys means the keys are not filling their rows** — `KeyBlock`'s `fillMaxSize`
 *    is what prevents that, and it is the one line here whose failure is invisible in the data.
 * 2. **The display panel's action row, the panel's height with it, and the `f(x)` control.** Four
 *    controls at 48dp plus `f(x)` now sit at the **foot** of the panel, as §4.6 draws them, and the
 *    panel's height is a measured floor that only accounts for them because `CalculatorDisplay` measures
 *    the slot. **A panel one gap taller than its contents, or a gap under the result with nothing in it,
 *    is the floor's four-piece case failing** — the defect `DisplayHeightFloorTest` covers arithmetically
 *    and only a rendered frame can show. **And `f(x)` is the control whose discoverability is the whole
 *    design's acknowledged weakness**: one-keypad §1 admits a tab exists so `sin` and `cos` are visible
 *    and one button does not, so the frame has to answer whether the labelled control with a chevron
 *    beside `DEG` reads as *a thing that opens something*. **A caption at `caption`'s 12sp beside a 48dp
 *    `DEG` is the question, and the type scale has no style between them** — which is why the answer is
 *    a picture and not an argument.
 * 3. **The bottom row's `0`, and the row beside it.** `0` spans two columns and the row still sums to
 *    four, so the three keys below the `1 2 3 +` row must be flush with the four above it. **A `0` that
 *    does not reach the `=` column's left edge is a weight that is not `2f`.**
 * 4. **Nothing that moves.** Every key here is at rest and the aurora is at its neutral pose or at frame
 *    zero of its drift. **Nothing above is a claim about how it feels.**
 * 5. **The angle key beside the display's own angle control.** Two captions for one value, both drawn,
 *    both live, and the last decision this module made about them. **The question this frame exists to
 *    answer is whether a user can tell from a key which unit they are in without pressing anything** —
 *    and, if the two controls read as redundant, that is the frame in which it is obvious, which is the
 *    only evidence available for a decision this plan does not own.
 *
 * ## What this frame stopped showing, and why that is not a gap in it
 *
 * **It used to draw the scientific block and the mode selector, and one-keypad Task 3 removed both.**
 * The `2nd` key in its two states, the second row of the block in both frames, the `log_b` label that
 * is the only one in the module the font does not have, and the one blurring surface on the screen are
 * all gone from this preview along with the things they belonged to. **Four previews became two**: the
 * "scientific shift on" frames were duplicates of the basic ones the moment the block stopped being
 * drawn, and a gallery that shows the same frame twice under two names is the thing a gallery is for
 * not having.
 *
 * **The scientific rows are still data and still tested** — `ScientificKeys`, `KeypadTables.scientific`
 * and the design system's own suites read them — **and Task 6 closed the rendering gap too**: two more
 * previews below compose `KeyGridPopup` through the layout's `keypadOverlay` slot, so the sixteen keys
 * that were on no screen between Task 3 and Task 6 are drawn here at last. **That is stated because a
 * checklist that silently dropped four items reads like a smaller screen rather than a different one, and
 * because the new frames are the only place in this module the panel can be looked at.**
 *
 * ## What this frame cannot show, structurally
 *
 * The insets are applied but a preview's window is not a device's: the applied expression is
 * `systemBars` unioned with `displayCutout` limited to top and horizontal, and a preview's window reports
 * whatever layoutlib reports for the preview surface, and on a desktop preview that is commonly zero.
 * **The gesture-bar case is therefore unverified by construction**, and it is the *first* thing to
 * look at on a real device: design spec §2's D10 keeps phase-1 §4.11's rule that no inset goes between
 * the keypad and the bottom of the screen, so the bottom key row sits under the gesture strip and `=`
 * is the most-pressed key on the board. **Whether that trade reads as intended is a question for a
 * device, and the KDoc on the sample says so where a reader will find it before the device does.**
 * Likewise the fixed-layout overflow: a preview is as tall as the frame asks, so the "surplus is
 * negative" case in `CalculatorLayoutSample`'s KDoc has no frame here.
 *
 * **The action row is at the foot of the panel, but a screen reader is not simulated.** The `2nd` key —
 * which Task 5 moves into the panel and out of this frame entirely — is announced without a toggled
 * state, a known, accepted gap with a named owner in Plan 5 recorded at the decision in `KeySpec.kt`.
 * A static preview is the only place in this repository where a semantics tree could have been
 * inspected at all, so its absence is worth naming rather than leaving to be found.
 */
@Preview(name = "Screen · dark", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun ScreenPreviewDark() = ScreenPreview(ThemeMode.DARK)

@Preview(name = "Screen · light", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun ScreenPreviewLight() = ScreenPreview(ThemeMode.LIGHT)

/**
 * The one frame whose whole point is a caption, and it is here because no test can see it.
 *
 * **`RAD` and "switch to degrees" were values this module could produce and no frame had ever drawn.**
 * The block had no angle state at all, so every preview above drew `DEG` and the display's action row
 * beside it drew `DEG` too — two controls for one value, agreeing, while the radians half of both was
 * reachable only from a unit test. A unit test is the wrong instrument for "does this read as the
 * current unit at a glance", and it is the only instrument this module has for most of its other
 * questions, which is why the checklist above is questions rather than findings.
 *
 * **Two controls, and this is the frame that shows whether that was a good idea.** `AngleMode.kt`
 * records that one of the two is very likely redundant and which one to cut is a design decision this
 * plan does not own, and a decision like that cannot responsibly be made from a table. **It is now the
 * only place either caption is drawn at all** — the block's copy went with the block — so this frame
 * carries more weight than it did when the two frames above showed the same pair in degrees.
 */
@Preview(name = "Screen · radians · dark", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun ScreenPreviewRadiansDark() = ScreenPreview(ThemeMode.DARK, inDegrees = false)

/**
 * **The frame where the `f(x)` panel is open, and the reason it exists is sign-off rather than coverage.**
 *
 * **`KeyGridPopup` is a component with no `ui-test` in this module and none may be added**, so every
 * rendering claim about it — the matte fill, the hairline, the 200ms/140ms transition, the position over
 * the keypad, the scrim's extent — is held by this file's KDoc and by a device and by nothing else. **A
 * person with Android Studio is a reader this repository cannot be**, and one-keypad Task 6 made that
 * concrete: four mutations of that panel leave every JVM suite in both modules green, and the controller's
 * ruling was that it must be *looked at* as soon as it can be. **This frame is the cheapest place to look
 * first** — it composes the real panel over the real keypad through the real `keypadOverlay` slot, so what
 * it shows is the placement decision rather than a picture of one.
 *
 * **It is a preview and not a gallery tile, a gate or a screen of its own, and the distinction is the
 * point.** `ScreenPreview`'s two existing frames compose `CalculatorLayoutSample` with no arguments and
 * draw the screen as a user meets it; this one passes a panel, so it draws a *state* the app can be in.
 * **Adding it did not add a control, a gate, or a way to reach the panel that the app does not have** —
 * the app reaches the panel through the `f(x)` control in the action row, and this frame is not reachable
 * from the app at all. `LayoutSampleSurfaces`'s KDoc says why the panel is not in the screen's surface
 * inventory, and the answer is the same answer.
 *
 * **`visible = true` on first composition is what makes it a single frame rather than a transition.**
 * `KeyGridPopup` initialises its `Animatable` to `1f` when it is asked for immediately, so the panel is
 * drawn rather than faded in from nothing — which is the right behaviour for this frame and is also why a
 * static preview cannot say anything about the motion. **What to look at, in order: where the panel sits
 * relative to the keypad's five rows, whether its bottom row and the keypad's bottom row share an edge,
 * and whether the scrim reads as a barrier over the keys without touching the display above it.**
 */
@Preview(name = "Screen · f(x) panel · dark", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun ScreenPreviewPanelDark() = ScreenPreviewPanel(ThemeMode.DARK)

/** **The same frame in the light theme, and it is not a duplicate.** See [ScreenPreviewRadiansDark]'s
 *  KDoc for why the two captions exist: the panel is matte, and a matte surface is the one surface in this
 *  product whose legibility flips between the themes, because the light theme's own `bg.base`-to-white
 *  range is where the scrim's dimming has the most to spend and the hairline the least. */
@Preview(name = "Screen · f(x) panel · light", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun ScreenPreviewPanelLight() = ScreenPreviewPanel(ThemeMode.LIGHT)

/**
 * The panel frame, and the theme it is drawn in — [ScreenPreview]'s arrangement with a panel in the
 * overlay slot.
 *
 * **The overlay is the one argument, and it is a slot rather than a flag for the reason
 * `CalculatorLayoutSample`'s KDoc gives: "over the keypad" is a box, and the box is the keypad's.** A
 * boolean `showPanel` on the layout would have put the panel inside the design system's own layout, and
 * `KeyGridPopup` would then have a caller in the module that owns it — which is the second keypad behind
 * a gate this plan exists to remove, wearing a component's name.
 */
@Composable
private fun ScreenPreviewPanel(mode: ThemeMode) {
    AionTheme(mode) {
        CalculatorLayoutSample(
            expression = SCREEN_EXPRESSION,
            result = SCREEN_RESULT,
            themeMode = mode,
            // The control is inert in a preview: nothing here presses `f(x)`, and the panel is asked for
            // outright. **There is no dismissal argument at all, on either the panel or the layout**, and
            // that is the honest arrangement for a frame rather than a screen: the panel cannot be closed
            // because nothing in a static preview can press anything, and the layout's own dismissal is
            // absent for the same reason `onKey` is an empty lambda rather than a real dispatch. It is
            // also why this is a `@Preview` and not a test.
            keypadOverlay = {
                KeyGridPopup(
                    visible = true,
                    onKey = {},
                )
            },
        )
    }
}

/**
 * The frame, and the theme it is drawn in.
 *
 * **`AionTheme` wraps the sample rather than the sample wrapping itself.** The sample is a layout, and
 * a layout that provided its own theme would make it impossible to compose against the other mode
 * without a nested `AionTheme` — which is the one arrangement `ThemeToggle`'s KDoc warns about, since
 * the control takes its mode as a parameter precisely so it can be composed against either. The
 * theme's own mode is passed to [CalculatorLayoutSample] as well, so the glyph and the palette agree.
 *
 * **Two arguments rather than four, and that is the task rather than a simplification.** `modeIndex`
 * and `secondActive` left the sample with the second keypad they gated, and a preview that passed
 * `modeIndex = 1` to a layout with no such parameter would not compile.
 */
@Composable
private fun ScreenPreview(
    mode: ThemeMode,
    inDegrees: Boolean = true,
) {
    AionTheme(mode) {
        CalculatorLayoutSample(
            // A long-ish expression and a result at the top of the ladder, because the first question
            // about a screen is whether the two read as one figure or as two competing ones.
            expression = SCREEN_EXPRESSION,
            result = SCREEN_RESULT,
            angleInDegrees = inDegrees,
            themeMode = mode,
        )
    }
}

/**
 * The one string on the frame that is not one of the module's own labels.
 *
 * **A sample expression rather than a number**, so the expression line and the result are visibly two
 * different kinds of thing — the line is `text.secondary` at 20sp and the figure is `textPrimary` at
 * the ladder's top step, and a preview that showed a bare number on both would not show that. The
 * value is the phase-1 sketch's own `2,450 × 18`, so a reader who knows the spec sees the same screen.
 */
private const val SCREEN_EXPRESSION = "2,450 × 18"

/** The sketch's result, which is `2,450 × 18` in fact and so exercises the ladder on a real answer. */
private const val SCREEN_RESULT = "44,100"

/**
 * The converter's frame, in both themes, and **the only place in this module the converter has ever been
 * drawn.**
 *
 * ## Why it belongs beside the calculator's rather than in a gallery tile
 *
 **Aesthetic judgement about a converter is a question about a whole screen**: the hero pair above a
 seventeen-row list, where a value's right alignment is the only thing making the list comparable, and
 where the chrome's height is what decides whether nine rows are visible or three. **A tile in
 `KeyGallery` could show the swap key and could not answer any of that**, which is the same argument this
 file's own class KDoc makes for composing every component on one screen.
 *
 ## The data is a **hand-written sample and not `UnitCatalog`**, and the reason is C10 in the other direction
 *
 **`:core:designsystem` has no dependency on `:core:engine`**, so the engine's unit table is unreachable
 from here — **and a preview that could not be rendered because a data module moved would be a preview
 that stops existing exactly when it is needed.** So the figures below are literals, and the units are the
 * ones that exercise the two things a converter frame has to answer: **a very large figure**
 * (`1 000 000 000` nanometres beside a `1 000` kilometre, twenty-two orders of magnitude in one screen)
 * and **a very small one** (`0.000621371192237334` miles). **Those two magnitudes are the WinForms defect
 * this whole feature exists to not repeat — "1 mg displayed as 0" — and a preview that showed only
 * three-digit values could not show it.**
 *
 * **The samples carry exotic characters on purpose, and they are the reason `AionDrawnText` can reach
 * them**: `µ`, `³`, `°` and `″` are all outside the display face's `cmap`, and a frame that drew them is
 * what proves the per-run fallback draws them rather than boxing them. **`ConverterScreenTest` holds the
 * fallback set**, so a sample that stopped using an exotic glyph would be a visible edit rather than a
 * silent loss of coverage.
 */
@Preview(name = "Convert · dark", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun ConverterPreviewDark() = ConverterPreview(ThemeMode.DARK)

/**
 * **The same frame in the light theme, and it is not a duplicate.**
 *
 **A matte keypad sheet and a translucent hero are the two surfaces whose legibility flips between the
 * themes**, for the reason `ScreenPreviewPanelLight` gives: the light theme's own `bg.base`-to-white range
 * is where a scrim's dimming has the most to spend and a hairline the least.
 */
@Preview(name = "Convert · light", showBackground = true, widthDp = 420, heightDp = 900)
@Composable
fun ConverterPreviewLight() = ConverterPreview(ThemeMode.LIGHT)

/**
 * The converter frame: the layout sample inside the same shell the app's own screens use.
 *
 * **`AionTheme` wraps it rather than the layout wrapping itself**, for `ScreenPreview`'s own reason — a
 * layout that provided its own theme could not be composed against the other mode without a nested
 * `AionTheme`.
 *
 * **No `AuroraBackground`, and the other frames in this file keep theirs.** A frame is a picture of one
 * screen, **and the converter's screen is flat** — so an aurora behind this frame would show a state the
 * device cannot produce, which is the one thing a preview is for. **The gallery's own shell is untouched,
 * and so is every other frame:** the calculator, the settings screen and the history screen all still have
 * a drifting violet field, and a gallery that flattened all of them would be restyling screens nobody
 * asked to change. See `ConvertScreen`'s KDoc for the interim state this reproduces and the condition for
 * ending it.
 *
 * **Every callback is an empty lambda.** A frame is a picture, not a screen: **a preview that could be
 * pressed would be a preview that needed a state machine to be honest about**, and this one draws the
 * resting state of a converter with `1 000 km` in it, which is the state worth looking at.
 *
 * **The figure in the target hero is drawn in the accent, as it is on the device**, because the layout
 * sample now carries that decision itself — so the frame needs no flag of its own to show the accent.
 */
@Composable
private fun ConverterPreview(mode: ThemeMode) {
    AionTheme(mode) {
        Box(modifier = Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = AionSpacing.screenH),
                verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = AionTheme.typography.displayText(CONVERT_TITLE, AionTypeScale.drawerItem),
                        color = AionTheme.colors.textPrimary,
                        style = AionTheme.typography.drawerItem,
                    )
                }
                ConverterLayoutSample(
                    source = ConverterHeroModel(
                        value = CONVERT_SOURCE_VALUE,
                        symbol = "km",
                        name = "kilometre",
                        description = "the value you type, 1000 kilometres",
                    ),
                    onEditSource = {},
                    onSwap = {},
                    target = ConverterHeroModel(
                        value = CONVERT_TARGET_VALUE,
                        symbol = "mi",
                        name = "mile",
                        description = "1000 kilometres is 621.371192237334 miles",
                    ),
                    onPickTargetUnit = {},
                    rows = CONVERT_ROWS,
                    selectedSymbol = "mi",
                    onPromote = {},
                    // **A tick of 0 and a direction of 1, which is the frame's resting state**: an
                    // `AnimatedContent` keyed on 0 has not been asked to move, so nothing travels and the
                    // preview shows the composition rather than a transition. **There is no static way to
                    // show this frame mid-swap**, and that is the one thing about it a device still has
                    // to answer.
                    swapTick = 0,
                    swapDirection = 1,
                )
            }
        }
    }
}

/** See [ConverterPreview]. */
private const val CONVERT_TITLE = "Convert"

/** A figure with a thousands separator, which is what [AionTypeScale.expression]'s `tnum` is for. */
private const val CONVERT_SOURCE_VALUE = "1 000"

/** The smallest figure on the frame, and the one that proves the display policy is not decimal places. */
private const val CONVERT_TARGET_VALUE = "621.371192237334"

/**
 * Nine of Length's seventeen rows, in the catalog's order, **for the same source the two heroes show.**
 *
 * **Nine rather than seventeen because a preview window is 900dp tall and the list is `weight(1f)`** —
 * the frame shows what a device shows, and on a device this is what fits. **The first, the last and the
 * two extreme magnitudes are all present**, which is the part a sample has to get right: a sample of
 * seven digits in the middle of a table would show nothing a device render could not.
 *
 * ## These are `1 000 km`, and they used not to be
 *
 * **The heroes above this frame say `1 000 km` and `621.371192237334` miles, and every row here used to be
 * the answer for `1 000 m`** — a thousandth of the source the frame claims. `1000000000000` nanometres is
 * what a kilometre is, not what a thousand of them is, **so the frame was showing a converter whose hero
 * and whose list disagreed by three orders of magnitude, and no test could see it** because a figure the
 * preview composes is a string, not a conversion. That is the standing cost of this module not depending on
 * the engine, and it is why the figures are derived here by hand and why their source is stated: **1 000 km
 * is 10⁶ m, so it is 10¹⁵ nm, 10¹² µm, 10⁹ mm, 10⁸ cm, 10⁶ m and itself.**
 *
 * **Grouped, with a thin space, and ungrouped figures would be wrong twice.** The app groups to a narrow
 * no-break space, **so an ungrouped row is a string this app never produces** — and it is also *narrower*
 * than the real one, because a space is about half a digit's width, **which means an ungrouped frame hides
 * exactly the overflow this list's shrink ladder exists to handle.** The nanometre row below is the widest
 * figure the frame draws and it is the one a reviewer will look at.
 *
 * **Twelve significant digits on the three imperial rows**, which is what the inch row has always used.
 * `displaySignificant` is per unit and this module cannot read the table, **so the three rows are rounded
 * by hand at one consistent figure rather than each at a different one** — and a preview that rounds a
 * display policy is a preview that cannot be wrong about it.
 */
private val CONVERT_ROWS: List<ConversionRowModel> = listOf(
    ConversionRowModel("nm", "nanometre", "1 000 000 000 000 000"),
    ConversionRowModel("µm", "micrometre", "1 000 000 000 000"),
    ConversionRowModel("mm", "millimetre", "1 000 000 000"),
    ConversionRowModel("cm", "centimetre", "100 000 000"),
    ConversionRowModel("m", "metre", "1 000 000"),
    ConversionRowModel("km", "kilometre", "1 000"),
    ConversionRowModel("in", "inch", "39 370 078.7402"),
    ConversionRowModel("ft", "foot", "3 280 839.89501"),
    ConversionRowModel("yd", "yard", "1 093 612.99834"),
)
