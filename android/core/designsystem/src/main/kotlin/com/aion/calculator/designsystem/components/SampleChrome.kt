package com.aion.calculator.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * Every icon-only control on the screen, as one enum, and the two subsets of it the screen composes.
 *
 * **Public because it is in [CalculatorLayoutSample]'s signature.** `:app` composes the sample, so the
 * type of the `onAction` callback has to be a type it can name; an `internal` enum in a public
 * parameter is a compile error rather than a narrower API. The subsets below stay internal, because a
 * caller receives the actions rather than choosing them.
 *
 * **One enum and not one per row, so the two rows cannot disagree about what a control is called.** A
 * control that is `HISTORY` in the toolbar and something else in the display's action row would be two
 * controls sharing a glyph, and the descriptions are the strings a screen reader says, so a
 * disagreement there is an accessibility defect rather than a naming one. The subsets below are what
 * says which is which.
 *
 * **Icon-only, and that is what keeps `f(x)` out of it.** The `f(x)` control one-keypad Task 6 added is
 * *labelled* — a caption and a chevron, because the spec's whole discoverability defence is that it says
 * what it is — and a labelled control has no glyph to put in this enum. **The three controls this screen
 * draws that are not in this enum are therefore three controls of three different kinds**, and each says
 * why where it lives: `ThemeToggle` changes the theme, the angle control is a [KeySpec] rather than a
 * key, and `f(x)` is a caption plus a chevron. **A fourth kind of control is the case to watch for here**,
 * because each one added a name of its own rather than an entry, and the cost is that a reader looking
 * for "what controls does this screen have" now has three files rather than one list.
 *
 * ## Where the glyphs come from, and the one that looks like a mistake
 *
 * **`Icons.Filled.Close` is in `androidx.compose.material:material-icons-core`, not in
 * `material-icons-extended`** — `Backspace`, `ContentCopy` and `History` are extended, and it is not.
 * The module declares only `material-icons-extended`, which depends on core, so both resolve and the
 * imports above are all from `androidx.compose.material.icons.filled` / `.automirrored.filled` with
 * nothing to distinguish which artifact they belong to. **Searching `material-icons-extended` for
 * `Close.kt` returns nothing, and that is not evidence that the icon is wrong** — it is the reason a
 * future well-meaning cleanup would delete a working glyph and break the build with a message that
 * points at this line rather than at the cleanup. Verified against the artifacts at 1.7.0:
 * `material-icons-core-android-1.7.0` carries `icons/filled/CloseKt`.
 *
 * **The drawer's `Menu` glyph left with the drawer.** The redesign replaced `ModalNavigationDrawer`
 * with a floating tab bar, so the toolbar's leading control — the button that opened it — has no
 * action to name any more and the enum entry went with it rather than lingering as unreachable code
 * behind a `when` arm no screen can reach.
 *
 * **The auto-mirrored `Backspace`, and why the other four are not mirrored.** `Backspace` is the one
 * glyph whose meaning points left, so it flips in a right-to-left layout; the rest are directionless.
 * `Icons.AutoMirrored` is the 1.7 API for that and the non-mirrored spelling of it is deprecated, so
 * using it would put a deprecation warning in a module whose build output is meant to be clean.
 */
enum class IconAction(val contentDescription: String, val glyph: ImageVector) {
    HISTORY("open the expression history", Icons.Filled.History),
    COPY("copy the expression", Icons.Filled.ContentCopy),
    CLEAR("clear the expression", Icons.Filled.Close),
    BACKSPACE("delete the last character", Icons.AutoMirrored.Filled.Backspace),
}

/**
 * The `f(x)` control's disclosure chevron, side by side with a 12sp caption.
 *
 * **16dp, and it is measured against [AION_FUNCTIONS_CAPTION_ALLOWANCE] rather than chosen.** The caption
 * is `AionTypeScale.caption` at 12sp, the two sit across a `keyGap`, and the pair goes inside an
 * [AION_ICON_BUTTON_SIZE] box that cannot grow: about 42dp of content in 48dp. **A chevron at the glyph size
 * every other control uses (24dp) would make that about 50dp and overflow the button**, which is why this
 * is smaller than the icons beside it rather than the same. **`LayoutSampleSurfaceTest` holds the sum
 * against the button's own side**, which is the one part of this arithmetic a JVM suite can check.
 *
 * **It is a `val` in this file rather than a token in `AionSpacing`, and it is not an oversight.** The
 * rule the module follows is that *nothing in a composable may name a measurement*, which is what makes
 * `AionMotion`'s table auditable — and this number is exactly the shape that rule refuses inline. The two
 * existing precedents say where such a figure lives: [AION_ICON_BUTTON_SIZE] beside the component that uses
 * it, and `AION_PANEL_TRAVEL` beside the panel. **A third `AionSpacing` entry for one chevron in one
 * control would be §6.1's table growing a row to hold a number one component uses.**
 */
internal val AION_CHEVRON_SIZE: Dp = 16.dp

/**
 * How much of the `f(x)` button the caption is allowed, and **it is an allowance rather than a
 * measurement.**
 *
 * **The width of a string is a text-measurement fact and this module has `junit` and no `ui-test` and may
 * not add one**, so nothing *here* can ask a font how wide the caption is. **What can be done is to read the
 * font that will draw it**, which is a font-table fact rather than a rendering one: the module bundles
 * Inter as `R.font.inter_medium` and its `hmtx` table gives the caption's advance width in font units
 * against a `head` table's units-per-em. **Measured there, `ƒ` at `AionTypeScale.caption`'s 12sp is
 * 4.97dp**, and 12dp is the allowance — a little over twice what the font says, which is the direction
 * this figure has to err in.
 *
 * **Overstating it is the safe direction and understating it is not.** A too-large allowance makes the sum
 * fail and costs a smaller chevron; a too-small one lets a caption that overflows pass, and the overflow
 * reads as a rendering bug rather than as arithmetic that did not fit. **`LayoutSampleSurfaceTest` asserts
 * `allowance + keyGap + chevron <= button`**, and `AionGlyphFontTest` reads the same `hmtx` figure out of
 * the same TTF so the allowance is held against the font rather than restated beside it.
 *
 * **It was 20dp when the caption was `f(x)`, and that figure is what made the measurement credible.**
 * `f` `(` `x` `)` come to 4.55 + 4.42 + 6.69 + 4.42 = 20.08dp at 12sp in the same table — which is the
 * "about 20dp" the old KDoc claimed, to within a hundredth of a dp, from an independent source.
 *
 * ## The second face, and the recomputation a whole-app font change forced
 *
 * **Task 5 recorded that a font change moves this allowance silently, and putting the whole app in the
 * display face is exactly such a change — so the figure was recomputed rather than kept.**
 *
 * **The caption is `ƒ` (U+0192) and Space-Gome's `cmap` has no glyph for it, so the caption is drawn
 * in Inter on the same button as the chevron beside it** — `AionDisplayFallback.displayText` splits it
 * into one run and that run is the fallback face. **So the width that matters is Inter's, measured at
 * `AionTypeScale.caption`'s 12sp in `inter_medium`: 4.97dp, which is the figure this allowance was
 * measured against in the first place, and 12dp is still above it.** The recomputation did not move
 * the number, and the reason it did not is the whole of it: **the face a gap falls back to is the face
 * this figure was measured in.**
 *
 * **What the recomputation did change is the failure mode, and `AionGlyphFontTest` holds the new one.**
 * The old assertion asked whether `caption.display` was false, which said "this figure was measured in
 * Inter" by way of a flag. **The question is now asked of the drawn string**: the caption's one code
 * point is not in the display face's coverage table, which is a fact about the font rather than about
 * a decision, so the assertion survives a caption this module did not write.
 *
 * **The bound stays one-sided on purpose.** An allowance narrower than the glyph is the defect — the
 * caption spills out of a 16dp-cornered box and reads as a rendering bug — while an allowance wider
 * than the glyph only makes the arithmetic conservative.
 */
internal val AION_FUNCTIONS_CAPTION_ALLOWANCE: Dp = 12.dp

/**
 * The screen's chrome: the toolbar above everything, and the display's action row.
 *
 * **Two different jobs and two different sets, and the split is a decision rather than the sketch's.**
 * Phase 1 §4.6's sketch puts `⧉ ⧖` in the toolbar *and* `⧉ ⧖` again in the display's action row, which
 * is one control drawn twice on one screen. **The toolbar takes the one that is a screen-level
 * destination** — history, a list of past expressions rather than an edit of the current one, the
 * drawer's button having left this row when the tab bar replaced the drawer — **and the action row keeps the ones that act on
 * the expression in front of you.** The action row then holds three glyphs beside the angle control,
 * which is the sketch's four items with `⧖` moved up a row rather than duplicated.
 *
 * **And Task 6 added a fourth control at the leading end, which is the one this object's KDoc used to
 * be wrong about.** The action row now opens with **two** labelled controls — the angle unit and `f(x)` —
 * and then the three glyphs at the trailing end. `LayoutSampleSurfaces` counts them, and its comment
 * names the two that are not in [ACTION_ROW], which is the arrangement this paragraph exists to record.
 *
 * **Every control is an [IconGlassButton], and every one of those is the 20% `TRANSLUCENT` tier.** That
 * is a property of `IconGlassButton` rather than a choice made here, and it is why the toolbar costs
 * none of §7's 10% share: a control repeated four times over is not worth the accent tier or the solid
 * one's weight. `ThemeToggle` is itself an `IconGlassButton`, so the toolbar's three controls are three
 * of the same tier and the theme control is a peer rather than an exception.
 */
internal object SampleChrome {

    /** The toolbar's controls, leading to trailing. History only — the drawer button left with the drawer. */
    val TOOLBAR: List<IconAction> = listOf(IconAction.HISTORY)

    /**
     * The action row's glyphs, in the sketch's order with the backspace at the end.
     *
     * **The backspace is here and not on the keypad, and that is D10 and §4.8 rather than a choice.**
     * The sketch's action row is `DEG ⧉ ⧖ ×` and the bottom keypad row is `0` (span 2) · `.` · `=`,
     * which §4.8 says "has no room" — so the fifth control is D10's, placed at the end where a
     * backspace sits on every soft keyboard. Backspacing is the most-used edit on a calculator, and a
     * screen that puts it two rows from the result has not put it where the thumb is.
     */
    val ACTION_ROW: List<IconAction> = listOf(
        IconAction.COPY,
        IconAction.CLEAR,
        IconAction.BACKSPACE,
    )

    /**
     * What the `f(x)` control is captioned, and it is a literal rather than a key label.
     *
     * **The caption *is* the discoverability defence, so it is spelled out rather than derived.**
     * One-keypad Ruling 1's whole argument is that a tab exists so `sin` and `cos` are *visible* and one
     * button does not: a user who does not know to press `f(x)` never finds the scientific keys, and the
     * three mitigations the spec offers are all visual — it is labelled, it has a chevron, and it sits
     * beside `DEG` rather than buried. **A caption composed from parts could lose any of the three
     * without a line changing shape**, so the string is one constant and `LayoutSampleSurfaceTest`
     * asserts it is literally `ƒ`.
     *
     * ## `ƒ` (U+0192) and not `f(x)`, and the glyph question was checked rather than assumed
     *
     * **`f(x)` was the caption until a person reported it as not good and asked for a distinct,
     * attractive scientific symbol.** `ƒ` — LATIN SMALL LETTER F WITH HOOK — is the one: it is a
     * letterform rather than a word, it names the panel's contents in a single glyph, and it is
     * narrower than `f(x)` by 15dp at this size, which is what bought the room to keep the chevron at
     * its own size.
     *
* **"Does it render?" is a question about the font, and this module bundles the fonts.** There is one
  * face, set by `AionTypography`, and `AionGlyphFontTest` reads that one `cmap`, asking it about
  * every character this app draws. So the answer is a test and not a hope: **U+0192 is in Inter's
  * `cmap` and this caption is drawn in Inter**, and the same test covers `√`, `π`, `x²`, `x⁻¹`,
  * `±`, `−`, `×`, `÷`, `10ˣ`'s superscript and the engine banner's middle dot. **A missing-glyph box
  * on a device is therefore no longer reachable by adding an exotic caption** — it fails the build
  * instead.
  *
  * *(An earlier version of this paragraph described two faces and a per-run fallback from
  * Space-Gome into Inter. Space-Gome is deleted and the fallback went with it; that history is in
  * `AionTypography.kt`, and it belongs there rather than here, because *this* sentence is the one a
  * reader is checking when something does not draw.)*
  *
     * **What the test does not prove: how `ƒ` looks.** Coverage is a fact about a table; the shape is a
     * rendering, and this module cannot compose anything. **A control captioned in a glyph a reader cannot
     * parse is worse than one captioned in three ASCII characters**, so the mitigation is the name and
     * the chevron rather than the glyph: `FUNCTIONS_DESCRIPTION` is the action in words, and a screen
     * reader is never handed `ƒ` to say.
     *
     * **No `ScientificKeys` entry could have supplied it.** That table's first row is `2nd` `(` `)` `10ˣ`
     * — the panel's own keys — and the `f(x)` control is the thing that *opens* the panel, so it is not
     * one of them. `Icons.Filled.Functions` was the obvious alternative and is a sigma glyph rather than
     * a name, which is the "a caption must say what it does" rule failing quietly: a user who cannot
     * read the glyph learns nothing from it.
     */
    const val FUNCTIONS_LABEL: String = "ƒ"

    /**
     * What a screen reader says for the `f(x)` control: **the action, and never the caption.**
     *
     * **§4.10's rule, and it is why this is not [FUNCTIONS_LABEL].** The caption read aloud is three
     * symbols and a name for nothing a user has met; "open the scientific functions" is what pressing it
     * does. The angle control beside it has the same problem for the opposite reason and its own answer:
     * `AngleMode` captions itself with the *current value* (`DEG`) because a control that shows its value
     * is the only place a user can read it. **This one shows a name, so its description has to carry the
     * verb** — and "the scientific functions" is the panel's own contents rather than a word the rest of
     * the design system uses, because nothing else on the screen has them.
     */
    const val FUNCTIONS_DESCRIPTION: String = "open the scientific functions"

    /**
     * The glyph beside [FUNCTIONS_LABEL], published as a value so a JVM test can pin it.
     *
     * **A chevron and not a filled triangle, and the assertion that holds it is the point.** Material
     * publishes `ExpandMore` (a chevron), `KeyboardArrowDown` and `ArrowDropDown` (both triangles) and
     * `ArrowDropDownCircle`, and **all four are "there is more below"** — so a reader has no way to know
     * which was chosen and a future edit could substitute any of them with no test objecting. `ExpandMore`
     * is the one whose *outline* says "this opens", which is the reading the spec's chevron requirement is
     * asking for: a triangle says "direction", a chevron says "disclosure". `LayoutSampleSurfaceTest`
     * asserts this identity, so the substitution is a red test rather than a preference nobody notices.
     *
     * **`ExpandMore` is in `material-icons-extended`, not in `material-icons-core`.** `IconAction`'s own
     * KDoc names the one core-only glyph this module uses (`Close`) because a well-meaning cleanup
     * deletes them by searching the extended artifact and breaking the build; this one is the other
     * direction of the same trap — it *is* in extended, so it resolves, and searching core for it would
     * find nothing and suggest the import is wrong. Verified against
     * `material-icons-extended-android-1.7.0.aar` at `androidx/compose/material/icons/filled/ExpandMoreKt`.
     */
    val FUNCTIONS_CHEVRON: ImageVector get() = Icons.Filled.ExpandMore

    /**
     * The toolbar: history at the start, the theme toggle at the end.
     *
     * **No height of its own, and that is the answer to the brief's standing question about a missing
     * token.** The brief asked for a finding if the toolbar needed a height no `Aion*` token holds, and
     * it does not need one: the row's height *is* the height of the three 48dp
     * [AION_ICON_BUTTON_SIZE] controls in it, all three of which are token-backed and one of which —
     * `ThemeToggle` — is itself an `IconGlassButton`. **A toolbar height written down as a fourth
     * number would be a number that could disagree with the three it is derived from**, and adding one
     * to `AionSpacing` — which is Task 11's file and the spec's own §6.1 table — would be inventing a
     * token to hold a value already implied three times over. §4.6's "toolbar 48dp" is satisfied by
     * construction rather than by a literal.
     *
     * Two groups rather than one row of three, because `Arrangement.SpaceBetween` over three children
     * would put the theme toggle in the middle. The inner rows are spaced by `AionSpacing.keyGap`, the
     * token that is the gap between adjacent controls anywhere on this screen.
     */
    @Composable
    fun Toolbar(
        themeMode: ThemeMode,
        onAction: (IconAction) -> Unit,
        onToggleTheme: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
                for (action in TOOLBAR) {
                    IconButton(action) { onAction(action) }
                }
            }
            ThemeToggle(mode = themeMode, onToggle = onToggleTheme)
        }
    }

    /**
     * The display's action row: **the two labelled controls at the start**, three glyphs at the end.
     *
     * **The angle control is a [KeySpec] in a button and not a [CalculatorKey], and the difference is
     * deliberate.** `CalculatorKey` carries a role and a tier, and this control is chrome inside a glass
     * panel rather than a key in a block: drawing it at the key's 58dp floor inside a panel whose own
     * height is a measured floor would make the panel 58dp taller for one control. It is a 48dp
     * `IconGlassButton` with a `caption` inside, and it is still a [KeySpec] so that it reaches the
     * caller's one key callback like every other control the user can press — the shape of the data
     * does not depend on where the control is drawn.
     *
     * **The label is the value, not the control's name.** See [AngleMode]: a control captioned
     * `DEG/RAD` does not say whether the calculator is in degrees, and pressing it is the only way to
     * find out — which is the one thing a control that shows the current value must not do.
     *
     * ## [f(x)], and why the leading group is two controls rather than one plus a glyph
     *
     * **A leading `Row` of two, and `f(x)` is second in it, is the whole of the placement half of the
     * spec's discoverability ruling.** §1's three mitigations are: it is labelled, it has a chevron, and
     * it sits in the action row **beside `DEG` and not buried**. **The third of those is the only one this
     * file's *shape* can express, and expressing it in the shape is the point** — a `f(x)` control
     * appended to the trailing glyph group, or dropped into the toolbar, would satisfy every assertion
     * about its label and its glyph and put it exactly where §1 says not to. So the labelled controls
     * are one group at the leading end, `DEG` first, and the glyphs are the other group. (The `[ ]`
     * matrix control that stood in this group left with the calculator's matrix panel when Matrix
     * became its own tab — a control opening a panel that no longer exists here would be the dead
     * button this row exists not to draw.)
     *
     * **Not in [ACTION_ROW], and `LayoutSampleSurfaces`'s count is what says so.** [ACTION_ROW] is the
     * list of [IconAction]s the row draws, and `f(x)` is not one: it has no glyph of its own to put in
     * that enum, it opens a panel rather than acting on the expression, and it is a labelled control. So
     * the surface inventory adds it as the one non-[IconAction] labelled control in this row — **and a
     * control that was in the list as well as drawn separately would be counted twice**, which is why the
     * list and the control are kept apart rather than one list and a comment.
     *
     * **[onToggleFunctions] toggles rather than only opening, and a control that opens but cannot be
     * closed is the defect this avoids.** The scrim covers the keypad region and not the display, so the
     * action row stays pressable with the panel up — **which means the second press is reachable, and a
     * second press that did nothing would be a button that looks broken.** Toggling is one expression and
     * it makes the trailing chevron honest in both states.
     *
     * **What the caller does with the boolean is its own business**, and `CalculatorScreen` is the only
     * one: it holds the flag, hands it to `CalculatorLayoutSample`'s `keypadOverlay`, and wires
     * `onDismiss` and back to the same flag. Nothing in this file knows the panel exists.
     */
    @Composable
    fun DisplayActionRow(
        angleInDegrees: Boolean,
        onAction: (IconAction) -> Unit,
        onKey: (KeySpec) -> Unit,
        onToggleFunctions: () -> Unit = {},
        modifier: Modifier = Modifier,
    ) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // **The leading group, and it is a group rather than three children because
            // `Arrangement.SpaceBetween` over three would put the glyphs in the middle.** Two groups is
            // what the row was before `f(x)` and it is what it stays: the labelled controls at the start,
            // the glyphs at the end, and `keyGap` — "the gap between adjacent controls anywhere on this
            // screen" — inside each group.
            Row(horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
                val angle = AngleMode.specFor(angleInDegrees)
                IconGlassButton(
                    contentDescription = angle.contentDescription,
                    onClick = { onKey(angle) },
                ) {
                    Text(
                        text = AionTheme.typography.displayText(angle.label, AionTypeScale.caption),
                        style = AionTheme.typography.caption,
                        color = AionTheme.colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
                FunctionsControl(onClick = onToggleFunctions)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
                for (action in ACTION_ROW) {
                    IconButton(action) { onAction(action) }
                }
            }
        }
    }

    /**
     * The `f(x)` control: a caption, a chevron, and one name.
     *
     * **Two children in one 48dp button, and the width arithmetic is the reason the chevron is
     * [AION_CHEVRON_SIZE] and not larger.** `IconGlassButton` is a fixed square whose content cannot grow
     * it — `.size(AION_ICON_BUTTON_SIZE)` is on the surface — and this is the only control in the module
     * whose content is two things rather than one glyph or one short caption. **`ƒ` at `AionTypeScale`'s
     * 12sp `caption` is 4.97dp of Inter**, `keyGap` is 8dp, and the chevron is [AION_CHEVRON_SIZE]:
     * **about 25dp inside 48dp** against the 42dp the `f(x)` this replaced needed.
     *
     * **That figure is read out of the font's own `hmtx` table rather than estimated, and the reading is
     * a test** — `AionGlyphFontTest` measures the same advance against the same allowance, so a caption
     * this module could not draw is a failing build rather than a caption set in a fallback face.
     * `AionTypeScale` publishes no style between `caption` at 12sp and `keyLabelFn` at 17sp, and a
     * discoverability control is the last place to spend a token this project does not have — which is
     * why the caption is the `caption` style rather than a larger one.
     *
     * **A `Row` rather than a `Column`, and the chevron beside the caption rather than above it.** The
     * disclosure glyph reads as belonging to the thing it discloses when it is on the same line and
     * trailing, and a stacked pair in a 48dp square would put the caption off-centre vertically and make
     * the two look like two controls.
     *
     * **`contentDescription` on the button and `null` on the glyph, for [IconButton]'s reason**: the button
     * has already named the action, and a described chevron inside it competes for what is said aloud.
     */
    @Composable
    private fun FunctionsControl(onClick: () -> Unit) {
        IconGlassButton(
            contentDescription = FUNCTIONS_DESCRIPTION,
            onClick = onClick,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AionTheme.typography.displayText(FUNCTIONS_LABEL, AionTypeScale.caption),
                    style = AionTheme.typography.caption,
                    color = AionTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Icon(
                    imageVector = FUNCTIONS_CHEVRON,
                    contentDescription = null,
                    tint = AionTheme.colors.textSecondary,
                    modifier = Modifier.size(AION_CHEVRON_SIZE),
                )
            }
        }
    }

    /**
     * One icon control, with the description on the button and `null` on the glyph.
     *
     * **The `null` is not an omission.** `IconGlassButton` has already named the action on the node a
     * screen reader stops on, and a described glyph inside it competes with that name for what is said
     * out loud — the same reason `ThemeToggle` passes `null` and the reason `CalculatorKey` merges
     * rather than adds. It is repeated at all four call sites in this file rather than written once
     * because a helper that took the description separately from the action would be a second place for
     * the two to disagree.
     */
    @Composable
    private fun IconButton(action: IconAction, onClick: () -> Unit) {
        IconGlassButton(
            contentDescription = action.contentDescription,
            onClick = onClick,
        ) {
            Icon(
                imageVector = action.glyph,
                contentDescription = null,
                tint = AionTheme.colors.textSecondary,
            )
        }
    }
}
