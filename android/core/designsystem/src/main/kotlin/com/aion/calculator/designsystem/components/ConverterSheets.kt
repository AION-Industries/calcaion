package com.aion.calculator.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import kotlinx.coroutines.launch

/**
 * How far a converter sheet travels up from below on its way in, and on its way out.
 *
 * **24dp rather than [KeyGridPopup]'s 12, and the arithmetic is the difference between the two
 * surfaces.** `AION_PANEL_TRAVEL`'s own KDoc measures 12dp as a third of one key gap on a 240dp panel
 * arriving *over* something: a popover that slides a little reads as an arrival because it starts inside
 * the region it is heading for. **A sheet comes from off-screen, and a sheet whose travel is a third of a
 * key gap looks like a sheet that was already there and merely brightened.** 24dp is
 * [AionSpacing.sectionGap] — **a token, so the travel is the same vertical rhythm the screen's own gaps
 * use** — and it sits inside the 10–15px band the external guidance asks for once that band is restated
 * in dp on a 3× device, which is the conversion `ErrorShake`'s KDoc performs and gets the same answer from.
 *
 * **It is a measurement in the component and not a token in `AionMotion`**, because it is not a duration —
 * the same split `AION_PANEL_TRAVEL` and `ERROR_SHAKE_AMPLITUDE` make, and the same reason
 * `AionMotionTest`'s no-literal scan is about *durations*.
 */
internal val AION_SHEET_TRAVEL: Dp = 24.dp

/**
 * The sheet's drawn state at one point in its transition: how opaque it is, and how far below its rest
 * position it still is.
 *
 * ## [travel] and [fade] are two fractions because §8.3 asks for two tokens
 *
 * **The design spec's motion table says the category sheet reuses "`sheet` + `panelFade`" and adds none** —
 * a [AionMotion.sheet] spring for the movement and a [AionMotion.panelFade] 180ms tween for the alpha,
 * **and they are two separate tokens because they are two separate perceptions**: a position settles and
 * an opacity crosses. **Driving both from one fraction would have had to pick one spec for the pair, and
 * `animateFloatAsState` takes exactly one** — the constraint `pressTighten`/`pressRelease` are two tokens
 * for, arrived at three times in this module.
 *
 * ## Reduced motion withdraws the travel and keeps the alpha, and that ordering is the requirement
 *
 * **The alpha is [fade] whatever the flag says**, so a user who has asked for less motion gets a fully
 * drawn sheet; only the *movement* is withdrawn. **Reading the flag the other way — gating the pair —
 * would leave that user tapping the source hero and getting nothing at all**, which is the failure
 * `rememberPressFraction`'s KDoc names for a press and the reason it answers with `snap()` rather than a
 * constant.
 *
 * ## Both fractions are clamped rather than trusted, for `panelPresentation`'s reason
 *
 * **They are driven by `Animatable`s and a fraction a hair past 1 would put a fully-arrived sheet *above*
 * its rest position** — which reads as a bounce no easing here asks for. Both ends clamp, and the floor on
 * the travel is the same one: a fraction below zero would put an off-screen sheet further off it.
 *
 * ## The offset is zero under reduced motion even though the transition is already instant, and the
 * duplication is deliberate
 *
 * **The caller passes `snap()` when motion is off, so neither fraction takes an intermediate value and the
 * travel is never on screen anyway — so this arm is not what delivers the requirement. It is what *keeps*
 * it**, for a caller that drives the fractions itself. The guarantee is in the value that computes the
 * drawing, not in a spec one call site happens to choose — `KeyGridPopup`'s own paragraph, and the reason
 * `panelPresentation` says the same thing about `AION_PANEL_TRAVEL`.
 */
internal fun sheetPresentation(travel: Float, fade: Float, motion: Boolean): SheetPresentation =
    SheetPresentation(
        alpha = fade.coerceIn(0f, 1f),
        offsetY = if (motion) {
            AION_SHEET_TRAVEL * (1f - travel.coerceIn(0f, 1f))
        } else {
            0.dp
        },
    )

/**
 * The sheet's [SheetPresentation], as **both halves moving together and neither derived from the other** —
 * the same argument `PanelPresentation` makes for itself, and a cross-fade plus a travel are one answer
 * in one value rather than two numbers a caller could mix.
 */
internal data class SheetPresentation(
    /** `0f` invisible, `1f` fully drawn. Never outside `0f..1f`. */
    val alpha: Float,
    /** How far *below* its rest position it still is: [AION_SHEET_TRAVEL] before it arrives, `0.dp` once it has. */
    val offsetY: Dp,
)

/**
 * One row of a picker: **what it is, and what it is called** — and never the other way round.
 *
 * ## [id] is the identity and [name] is the caption, and that is §7.3's rule rather than a style choice
 *
 * **`onPick` hands back [id] and the sheet draws [name].** A picker that handed back its caption would make
 * the caption a key, and the roadmap's defect ledger has the row: *"Theme dispatched on `btn.Text`, so
 * restyling changed behaviour."* **So [caption] is optional and carries no identity at all** — it is the
 * extra line under the name (a unit's symbol beside its spelled-out name), and two entries could ship the
 * same caption without either of them being unnameable.
 *
 * ## Both searchable fields are identity fields, and that is what the search matches on
 *
 * **§7.3 says the category sheet "matches on category name, case-insensitively", and open item I2 says
 * "match on `id` and `name`, never `symbol`".** **Those two agree here and it is worth saying why.**
 * A category's `id` is a lower-case ASCII slug of its name (`length` for `Length`), so matching it adds no
 * capability and matches no prose. A **unit**'s id *is* its symbol, and matching it is what makes typing
 * `km` find kilometre — **which is not a violation of I2's rule but its whole point**, because
 * `UnitCategory.init` refuses two units in one category sharing a symbol, and the grouped unit
 * sheet's ids carry their category (`length|km`), **so the symbol is unambiguous exactly where it
 * is matched: inside the group that owns it.** The ambiguity I2 names — `m` is metre and minute and
 * mile in some locales — is *between* categories, and a bare symbol matched across groups could
 * hit the wrong one, which is why no caller hands this sheet a bare symbol as an id.
 */
data class PickerItem(
    /** The identity, handed back on selection. Never displayed, and never derived from a caption. */
    val id: String,
    /** The spelled-out name, which is what the sheet draws and what the search matches. */
    val name: String,
    /** An optional second line. Drawn, never matched, and never handed back. */
    val caption: String? = null,
) {
    init {
        // The structural half, and it is [KeySpec]'s rule restated: an entry with no identity cannot be
        // selected and one with no name cannot be read. **The rule that the caption must not *be* the
        // identity is deliberately not here**, because that is a decision about §7.3 rather than a
        // structural impossibility — a test over the whole inventory catches it, for the reason
        // `KeySpec`'s KDoc gives at length.
        require(id.isNotBlank()) { "a picker row with a blank identity cannot be selected" }
        require(name.isNotBlank()) { "the picker row '$id' has no name to draw" }
    }
}

/**
 * One category of the grouped unit sheet: **its name first, its units underneath on a tap.**
 *
 * ## Why the sheet opens on these and not on every unit
 *
 * **A flat list of every unit in every category is three hundred rows of trivia.** The user on a
 * device asked for the roots first — the categories — with a category's units revealed beneath it
 * when tapped, and this type is that request as data: the caller hands the sheet
 * `List<PickerGroup>` instead of one flattened `List<PickerItem>`, and the sheet draws a header
 * per group and a group member's rows only while the group stands open (see
 * [pickerExpandedGroupIds]).
 *
 * **The identity rule is [PickerItem]'s, restated for the header:** [id] is never drawn and never
 * derived from [name] or [caption], a blank [id] cannot be tapped open and a blank [name] cannot
 * be read. [caption] is the same optional second line as a row's — for a category it carries the
 * unit count — and it is drawn under the name and never matched by the search.
 */
data class PickerGroup(
    /** The identity, tapped to open the group. Never displayed. */
    val id: String,
    /** The category name, which is what the header draws and what the search matches. */
    val name: String,
    /** An optional second line under the name. Drawn, never matched, and never handed back. */
    val caption: String? = null,
    /** The units under this category, in the order the sheet draws them. */
    val items: List<PickerItem>,
) {
    init {
        require(id.isNotBlank()) { "a picker group with a blank identity cannot be opened" }
        require(name.isNotBlank()) { "the picker group '$id' has no name to draw" }
    }
}

/**
 * The rows matching [query], **case-insensitively, on [PickerItem.id] and [PickerItem.name] and never on
 * the caption.**
 *
 * ## It is a pure function because it is the only part of a search a JVM suite can reach
 *
 * **The field, the keyboard and the list are all composition**; *which rows survive a query* is three
 * lines of `String` work, **and putting it in a function is what lets a test hold it** —
 * `ConverterScreenTest` asserts that a blank query keeps everything, that a case-mismatched query still
 * matches, and that a caption alone cannot be what matched.
 *
 * ## A blank query keeps everything, and that is the whole of the empty-query case
 *
 * **`isBlank()` rather than `isEmpty`, because a user who has typed a space has typed nothing.** The
 * distinction is one character wide and it is the difference between "no filter" and "filter for a
 * space", which on a table of ASCII ids matches nothing and shows an empty sheet for no visible reason.
 *
 * ## `contains` and not `startsWith`, and the reason is that this is a list and not a path
 *
 * **`startsWith` is the choice a file path wants** — a user typing a prefix is naming a path segment. **A
 * list of seventeen short category names and fourteen unit names is not a path**, and a prefix search
 * there hides the obvious answer: a query of `gal` would find `gallon (US)` under either rule but
 * `fluid ounce` only under `contains`, and a user who types the *part of the unit's name they remember*
 * is the normal case rather than the exceptional one.
 *
 * **`lowercase()` with no locale, and that is deliberate.** Kotlin's no-argument `lowercase()` is
 * `Locale.ROOT`, which cannot move with the device's language; a Turkish device's default locale would
 * otherwise turn `I` into `ı` and miss `inch`. **`Route.of`'s KDoc is the same argument about the same
 * method** and `ToolDestinationTest` is the measurement that established it, so this is a known quantity
 * rather than a second derivation.
 */
internal fun pickerMatches(query: String, items: List<PickerItem>): List<PickerItem> {
    if (query.isBlank()) return items
    val needle = query.trim().lowercase()
    return items.filter {
        it.id.lowercase().contains(needle) || it.name.lowercase().contains(needle)
    }
}

/**
 * The groups surviving [query], **filtered inside each group rather than across the whole sheet.**
 *
 * ## A blank query keeps the groups whole, and that is the collapsed sheet
 *
 * **With nothing typed there is no filter to apply**, so every group returns with every unit —
 * the sheet then decides which groups stand open (nothing, until tapped), and this function
 * decides only what survives the search. Splitting those two decisions is what lets
 * [pickerExpandedGroupIds] be tested on its own.
 *
 * ## A query that names the group keeps the group's whole list
 *
 * **Typing the category's name is asking for that category**, so all of its units survive rather
 * than only those whose own names happen to contain the word — `length` returns metres *and*
 * kilometres *and* inches, where filtering the units alone would return none of them. A query
 * that names no group filters each group's units with [pickerMatches], and a group with no
 * surviving unit drops out entirely. **Captions are matched nowhere**, exactly as in
 * [pickerMatches]: a group's "17 units" line is drawn and never searched.
 */
internal fun pickerGroupsMatching(query: String, groups: List<PickerGroup>): List<PickerGroup> {
    if (query.isBlank()) return groups
    val needle = query.trim().lowercase()
    return groups.mapNotNull { group ->
        val namesTheGroup =
            group.id.lowercase().contains(needle) || group.name.lowercase().contains(needle)
        val surviving = if (namesTheGroup) group.items else pickerMatches(query, group.items)
        if (surviving.isEmpty()) null else group.copy(items = surviving)
    }
}

/**
 * Which of [groups] stand open: **the tapped ones while the search box is empty, and every
 * surviving group while searching.**
 *
 * ## Nothing starts open
 *
 * **The sheet opens on category headers alone** — that is the whole point of grouping it — so an
 * untouched [expandedIds] is the empty set and every group draws closed until tapped. The caller
 * clears the set when the sheet closes, beside the query, so a reopened sheet does not remember
 * yesterday's expansion any more than it remembers yesterday's filter.
 *
 * ## Searching opens every match, because a hidden match is a failed search
 *
 * **A unit the search found but left under a closed header is indistinguishable from a unit the
 * search missed.** So while [query] is non-blank the open set is the surviving groups themselves,
 * and [expandedIds] — what the user tapped before typing — is ignored rather than intersected:
 * intersecting would let a stale tap on a filtered-out group suppress a group that survived.
 * Clearing the box falls back to the tapped set, which is still there.
 */
internal fun pickerExpandedGroupIds(
    query: String,
    groups: List<PickerGroup>,
    expandedIds: Set<String>,
): Set<String> =
    if (query.isBlank()) {
        expandedIds.intersect(groups.map { it.id }.toSet())
    } else {
        groups.map { it.id }.toSet()
    }

/**
 * The category sheet: a searchable list of [PickerItem], one per measurement category.
 *
 * ## A sheet and not a horizontal scroller, and the scroller was already ruled out
 *
 * **§7.3 asks for a searchable sheet and records that this is "the draft's standing repair — not a hidden
 * horizontal scroller".** Seventeen categories behind a horizontal strip is a control nobody can predict
 * the contents of, **and it is the reason the drawer is a column.**
 *
 * ## The one `BasicTextField` in the converter's design-system components, and why it is *not* a number
 *
 * **This field takes a category name; the converter's only text input of any other kind does not exist.**
 * The source figure is a painted surface with a keypad and no field at all — design spec §7.2, and the
 * reason is C4: a locale decimal separator reaching the tokenizer is the WinForms
 * `double.TryParse("1.5", de-DE) → 15` defect, **and on a Persian or Arabic device that separator is `٫`.**
 * An OS keyboard cannot be prevented from producing it; a painted surface produces only what the app's own
 * keys produce.
 *
 * **So the two are not in tension: this field cannot type a number into anything.** It filters a list of
 * names and the answer it selects is an `id`. **What it does cost is stated rather than hidden: this
 * field raises the IME while it is focused**, which is correct for a search box and is confined to the
 * sheet. **`ConverterScreenTest` reads `ConvertScreen.kt`'s source to hold the other half** — that the
 * *number* path composes no field at all — and cannot say which keyboard any device raises.
 */
@Composable
fun ConverterCategorySheet(
    visible: Boolean,
    items: List<PickerItem>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConverterPickerSheet(
        visible = visible,
        title = CATEGORY_SHEET_TITLE,
        items = items,
        onPick = onPick,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/**
 * The unit sheet: **a searchable list of categories, each holding its units**, and the same sheet
 * shell as the category sheet with a grouped list and a different title.
 *
 * **There is one implementation and two names rather than two implementations**, and the reason is §7.3's
 * own: both sheets search a list of `name` + `id` and hand an `id` back. **A second implementation would be
 * a second place for the "match on name, never on the caption" rule to be right** — the drift this project
 * has removed from the key tables, the settings rows and the drawer.
 *
 * ## It opens on the categories, and a tap reveals that category's units
 *
 * **The device answer was a flat wall of every unit in every category**, so this sheet takes
 * `List<PickerGroup>` rather than one flattened list: it draws a header per category and the
 * category's units beneath it only while the group stands open — nothing open at first, the
 * tapped groups while the search box is empty, and every surviving group while searching. See
 * [pickerGroupsMatching] and [pickerExpandedGroupIds] for the two pure decisions behind that.
 * A unit's `id` still carries its category (`categoryId|symbol`), so picking a unit in another
 * category still hands the caller everything it needs to switch first.
 */
@Composable
fun ConverterUnitSheet(
    visible: Boolean,
    groups: List<PickerGroup>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConverterPickerSheet(
        visible = visible,
        title = UNIT_SHEET_TITLE,
        groups = groups,
        onPick = onPick,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/**
 * The keypad sheet: the converter's fourteen keys, rising from the foot of the screen.
 *
 * ## This is D11, and the layout arithmetic behind it is the design spec's §7.2
 *
 **Fixed chrome plus a four-row keypad on the screen is `36 + 48 + 72 + 48 + 72 + 240 = 516dp` of a ~640dp
 phone, which leaves about 120dp for the unit list — three of seventeen rows.** **Lifting the keypad into a
 sheet drops the screen's chrome to 276dp and gives the list ~364dp, about nine rows, and the list
 scrolls.** So this component exists rather than the keypad sitting in the layout: **a converter whose
 list showed three of seventeen rows would be a converter showing a category with three units.**
 *
 **That is why this sheet is the *keypad* and not another search sheet, and why it carries no search
 field: it filters nothing.** It reuses the same rise, the same matte surface, the same hairline and the
 same two motion tokens as [ConverterCategorySheet] — **one sheet shell with three contents rather than
 three shells**, which is the same decision `KeyBlock` made when the padding pass was deleted.
 *
 ## What it does **not** carry is a close button, and that is deliberate
 *
 **The keypad is dismissed by its own outside tap and by back, and a `✕` beside the digits would be a key
 that looks like a key and is not one.** [ConverterPickerSheet]'s own close button is right for a list
 sheet — where the list can be long and a tap outside is a gesture — and wrong for a keypad, **where the
 whole point is that the keys are the interface.** §7.2's sheet is a *half-screen* surface over a live
 list, and a press outside it is naturally read as "put that away".
 *
 ## Its height is its content, and that is what a keypad is
 *
 **Fourteen pill keys in five rows with [AionSpacing.keyGap]s between them — 5 × 52 + 4 × 6 = 284dp
 * ([CONVERTER_KEYPAD_HEIGHT]) — and
 no padding is added to make it a round number.** A sheet with a fixed height would either clip the fifth
 row on a short screen or leave a gap under the fourth on a tall one, **and the keypad is the one thing on
 this screen whose height is not negotiable: every key must be reachable at §4.10's floor.**
 */
@Composable
fun ConverterKeypadSheet(
    visible: Boolean,
    onKey: (KeySpec) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    // Phase 4: one sheet shell, several keypads. The default is the converter's own keypad, so
    // every existing caller keeps its exact behaviour; the programmer screen passes its own
    // content over the same rise, scrim and dismissal.
    keypadContent: @Composable () -> Unit = { ConverterKeypad(onKey = onKey, onDone = onDismiss) },
) {
    val colors = AionTheme.colors
    val motion = motionEnabled
    val density = LocalDensity.current
    val shape = RoundedCornerShape(AionShapes.sheet)

    val travel = remember { Animatable(if (visible) 1f else 0f) }
    val fade = remember { Animatable(if (visible) 1f else 0f) }
    var present by remember { mutableStateOf(visible) }

    LaunchedEffect(visible) {
        if (visible) {
            present = true
            launch { travel.animateTo(1f, if (motion) AionMotion.sheet else snap()) }
            launch { fade.animateTo(1f, if (motion) AionMotion.panelFade else snap()) }
        } else if (present) {
            launch { travel.animateTo(0f, if (motion) AionMotion.sheet else snap()) }
            launch { fade.animateTo(0f, if (motion) AionMotion.panelFade else snap()) }
            present = false
        }
    }

    if (!present) return

    Box(modifier = modifier) {
        // **Paint, and not a press target** — `KeyGridPopup`'s scrim argument, restated because it is the
        // defect a device reported. A scrim that handles presses would take every press aimed at a unit row
        // underneath it; the dismissal is the caller's back handler and the outside tap on the caller's box.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = fade.value.coerceIn(0f, 1f) }
                .background(colors.bgScrim)
                // **This one *is* the dismissal, and the difference from the picker sheet's scrim is the
                // point.** A keypad sheet is a *transient* surface: it holds nothing the user can lose by
                // tapping outside, so the press it takes is worth nothing and the press it swallows is a
                // unit row that did not get promoted. **The caller's box carries the dismissal instead** —
                // exactly the arrangement one-keypad Task 6 arrived at for the `f(x)` panel.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars)
                .graphicsLayer {
                    val presentation = sheetPresentation(travel.value, fade.value, motion)
                    alpha = presentation.alpha
                    translationY = with(density) { presentation.offsetY.toPx() }
                }
                .clip(shape)
                .background(colors.bgMatte)
                .border(AionShapes.matteHairline, colors.bgMatteHairline, shape)
                .padding(AionSpacing.keyGap),
            contentAlignment = Alignment.Center,
        ) {
            keypadContent()
        }
    }
}

/** See [ConverterCategorySheet]: ASCII, so it is reachable by `AionDrawnText` through its literal list. */
private const val CATEGORY_SHEET_TITLE = "Category"

/** See [ConverterUnitSheet]. */
private const val UNIT_SHEET_TITLE = "Unit"

/** The placeholder in the search field: a sentence rather than the word "Search". */
private const val SEARCH_PLACEHOLDER = "Type to filter"

/** See [ConverterPickerSheet]: a query that matches nothing says so, and it is not an error. */
private const val NOTHING_MATCHES = "Nothing matches that"

/**
 * The sheet: matte, rising from the foot of the screen, carrying a title, a search field and a list.
 *
 * ## [modifier] is the caller's box and must be a screen, and that is the placement contract
 *
 * **"From the foot" is expressed by [Alignment.BottomCenter] inside whatever box the caller offers**, so a
 * screen passes `Modifier.fillMaxSize()` and a gallery frame passes a fixed height. **This is
 * `KeyGridPopup`'s arrangement — "over the keypad is a box, and the box is the caller's" — and it is the
 * reason this file knows nothing about the converter's layout.**
 *
 * ## It rides [AionMotion.sheet] and [AionMotion.panelFade], and §8.3 says so explicitly
 *
 * **"Category sheet open/close — `sheet` + `panelFade` (existing) — reuse, not a new token."** Two
 * `Animatable`s, one per token, both launched from one effect so the movement and the opacity overlap —
 * **and `snap()` for both under [motionEnabled]**, which is what makes a reduced-motion user get a sheet
 * rather than nothing. See [sheetPresentation] for the reduced-motion rule in full.
 *
 * ## The scrim is paint, and it is `KeyGridPopup`'s argument applied here
 *
 * **[colors.bgScrim] and no `clickable`.** `KeyGridPopup`'s scrim section is the whole argument and it is
 * worth restating because it is this module's most expensive recorded defect: **a `clickable` scrim fills
 * its bounds, handles every press in them, and consumes the press it handles** — so a scrim over the unit
 * list would make every row beneath it dead, which is exactly what a device reported for the `f(x)`
 * panel. **The dismissal is therefore the close button and the caller's back handler**, and the region
 * behind the sheet stays live.
 *
 * ## It is composed for the whole exit and removed only once it is invisible
 *
 * **[present] is true from the moment it is asked for until the exit animation has finished**, so the
 * sheet fades out instead of vanishing — the difference between leaving and being deleted.
 * **Composing nothing while `visible` is false would make the exit undrawable**, which is
 * `KeyGridPopup`'s own `present` argument applied to a sheet.
 *
* ## The effect is composed **outside** the `present` gate, and that ordering is load-bearing
 *
 * **An early `return` before [LaunchedEffect] would mean a sheet asked for later was never animated** — the
 * effect would not exist to notice. **So the effect is always registered and the *drawing* is gated**, and
 * the two are separated by that order rather than by a comment.
 *
 * ## The query is cleared on close, not on open
 *
 **A search box that remembered yesterday's filter would open showing a list the user did not ask for**,
 * and the box would be full of text they have to delete before they can type. **It is cleared in the exit
 * branch**, which is the one moment the sheet is definitely closing. **The grouped sheet's expanded
 * categories are cleared with it**, for the same reason: a reopened sheet opens on its headers alone.
 *
 * ## One shell, two lists: flat for categories, grouped for units
 *
 * **[groups] null draws [items] as the flat list it always drew** — the category sheet, where a tap
 * on a row *is* the pick. **Non-null draws a header per group and that group's rows only while the
 * group stands open** — the unit sheet, where a tap on a header opens it and a tap on a unit picks.
 * One shell rather than two, because the shell is the animation, the scrim and the search field,
 * and a second shell would be a second place for each of those to be right.
 */
@Composable
private fun ConverterPickerSheet(
    visible: Boolean,
    title: String,
    items: List<PickerItem> = emptyList(),
    groups: List<PickerGroup>? = null,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    val motion = motionEnabled
    val density = LocalDensity.current
    val shape = RoundedCornerShape(AionShapes.sheet)

    val travel = remember { Animatable(if (visible) 1f else 0f) }
    val fade = remember { Animatable(if (visible) 1f else 0f) }
    var present by remember { mutableStateOf(visible) }
    var query by remember { mutableStateOf("") }
    val matches = remember(items, query) { pickerMatches(query, items) }
    // **The tapped-open groups, empty at first** — the grouped sheet opens on its category
    // headers alone, and a group joins this set when its header is tapped and leaves it on the
    // next tap. Cleared with the query when the sheet closes, so a reopened sheet starts shut.
    var expandedIds by remember { mutableStateOf(emptySet<String>()) }
    val groupMatches = remember(groups, query) { groups?.let { pickerGroupsMatching(query, it) } }
    val expandedGroupIds = pickerExpandedGroupIds(query, groupMatches.orEmpty(), expandedIds)

    LaunchedEffect(visible) {
        if (visible) {
            present = true
            // **Two launches, so the two tokens overlap.** A spring that settles in 300ms and a 180ms fade
            // run one after the other would leave the sheet invisible for its first 300ms, which reads as a
            // press that did nothing.
            launch {
                travel.animateTo(1f, if (motion) AionMotion.sheet else snap())
            }
            launch {
                fade.animateTo(1f, if (motion) AionMotion.panelFade else snap())
            }
        } else if (present) {
            launch {
                travel.animateTo(0f, if (motion) AionMotion.sheet else snap())
            }
            launch {
                fade.animateTo(0f, if (motion) AionMotion.panelFade else snap())
            }
            present = false
            query = ""
            expandedIds = emptySet()
        }
    }

    if (!present) return

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = fade.value.coerceIn(0f, 1f) }
                .background(colors.bgScrim),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // **The bottom inset only, and only on the sheet.** The screen's column already applies
                // `systemBars`, and taking them twice would leave a gesture strip's height of empty margin
                // above the sheet's content on a device that has one. `systemBars` and not `safeDrawing`,
                // for `KeyGridPopup`'s reason: a sheet that shrank when a keyboard opened would move under
                // a finger.
                .windowInsetsPadding(WindowInsets.systemBars)
                // **One layer for both properties, ahead of the clip so the rounding travels with the
                // sheet** — two chained `graphicsLayer`s would be two layers for one small surface.
                .graphicsLayer {
                    val presentation = sheetPresentation(travel.value, fade.value, motion)
                    alpha = presentation.alpha
                    translationY = with(density) { presentation.offsetY.toPx() }
                }
                .clip(shape)
                .background(colors.bgMatte)
                // The same hairline the `f(x)` panel and the drawer sheet read, and it is what draws this
                // sheet's edge at all: the fill's own step above the scrimmed field is below what a phone
                // resolves in the near-black.
                .border(AionShapes.matteHairline, colors.bgMatteHairline, shape)
                .padding(AionSpacing.keyGap),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = type.displayText(title, AionTypeScale.drawerItem),
                    color = colors.textPrimary,
                    style = type.drawerItem,
                    modifier = Modifier.weight(1f),
                )
                DismissKey(onClick = onDismiss)
            }
            ConverterSearchField(query = query, onQueryChange = { query = it })
            val nothingMatches = if (groups != null) groupMatches.isNullOrEmpty() else matches.isEmpty()
            if (nothingMatches) {
                ConverterCaption(text = NOTHING_MATCHES)
            } else {
                // **`weight(1f)` inside the sheet's own `Column`, for `HistoryScreen`'s arithmetic reason**:
                // the list is a child of a column that already holds the bar and the field, so
                // `fillMaxSize` would ask for the column's whole height *and* theirs on top, and a
                // `LazyColumn` that overflows its parent clips its last row rather than throwing.
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
                ) {
                    if (groups != null) {
                        // **Headers first, units under the open ones.** Every group draws its
                        // header; a group's units draw only while the group stands open, which
                        // is nothing at first and every survivor while searching. Header keys
                        // carry the group id under a prefix no unit id can collide with.
                        groupMatches.orEmpty().forEach { group ->
                            item(key = "group:${group.id}") {
                                PickerGroupRow(
                                    group = group,
                                    expanded = group.id in expandedGroupIds,
                                    onClick = {
                                        expandedIds = if (group.id in expandedIds) {
                                            expandedIds - group.id
                                        } else {
                                            expandedIds + group.id
                                        }
                                    },
                                )
                            }
                            if (group.id in expandedGroupIds) {
                                items(group.items, key = { it.id }) { item ->
                                    PickerRow(item = item, indented = true, onClick = { onPick(item.id) })
                                }
                            }
                        }
                    } else {
                        items(matches, key = { it.id }) { item ->
                            PickerRow(item = item, onClick = { onPick(item.id) })
                        }
                    }
                }
            }
        }
    }
}

/**
 * The close button: a round [AionRoundKey] at §4.10's floor carrying [DISMISS_GLYPH].
 *
 * **A glyph rather than a Material `Icon`, for the reason [SWAP_GLYPH] gives** — a character written at a
 * call site is one `AionDrawnText`'s walk cannot reach, and the walk is what holds this app's glyph
 * coverage. **`✕` is U+2715, which the display face does not carry**, so `displayText` puts that one run
 * in Inter; `ConverterScreenTest` measures which characters fall back and holds the named set.
 *
 * **It is a round key and not an [IconGlassButton] because the sheet is a rounded rectangle and this is a
 * dot in its corner** — a 16dp-cornered square there reads as a chip from another product.
 */
@Composable
private fun DismissKey(onClick: () -> Unit) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    AionRoundKey(
        contentDescription = DISMISS_DESCRIPTION,
        onClick = onClick,
    ) {
        Text(
            text = type.displayText(DISMISS_GLYPH, AionTypeScale.caption),
            color = colors.textSecondary,
            style = type.caption,
        )
    }
}

/** See [DismissKey]. */
internal const val DISMISS_DESCRIPTION = "close"

/**
 * See [DismissKey]: the glyph, and **a named constant so [AionDrawnText]'s walk reaches it** — the same
 * reason [SWAP_GLYPH] and [BACKSPACE_GLYPH] are named rather than written at a call site.
 *
 * **`×` (U+00D7) rather than `✕` (U+2715), and this one was measured the other way round.** U+2715 is in
 * `cmap` of *neither* bundled face, so it would render as a missing-glyph box on every device this app can
 * run on; **U+00D7 is in the display face itself**, so it draws in the app's own face, needs no fallback
 * run, and **costs this app's non-ASCII fallback set nothing at all.** It is also the glyph every web and
 * desktop close button uses, so nothing is given up in the exchange.
 */
internal const val DISMISS_GLYPH = "×"

/**
 * One row of a picker sheet, and the press that hands an **identity** back rather than a caption.
 *
 * **The caller closes over [PickerItem.id] at the call site**, beside the row that drew it — the
 * arrangement `KeyBlock` uses, where the `KeySpec` is handed back rather than a caption, and §4.8's rule in
 * its one form that is about a *value* rather than a string. **The row's own name is announced by
 * [PickerItem.name] inside it**, so a screen reader reads "kWh" once rather than the symbol and the
 * expanded name as two separate things.
 */
@Composable
private fun PickerRow(item: PickerItem, indented: Boolean = false, onClick: () -> Unit) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AION_EXPRESSION_TOUCH_TARGET)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics { this.contentDescription = item.name },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // **Indented under its group header**: a grouped unit sits a section gap in from the
        // sheet's edge, so the header above it owns the left margin and the unit reads as
        // belonging to it. The flat list keeps the old key-gap inset.
        Column(
            modifier = Modifier.weight(1f).padding(
                start = if (indented) AionSpacing.sectionGap else AionSpacing.keyGap,
                end = AionSpacing.keyGap,
            ),
        ) {
            Text(
                text = type.displayText(item.name, AionTypeScale.drawerItem),
                color = colors.textPrimary,
                style = type.drawerItem,
            )
            if (item.caption != null) {
                Text(
                    text = type.displayText(item.caption, AionTypeScale.caption),
                    color = colors.textTertiary,
                    style = type.caption,
                )
            }
        }
    }
}

/**
 * One category header of the grouped sheet: **the name, its count, and a chevron that turns.**
 *
 * **A tap opens the group; it does not pick anything.** That is the whole difference from
 * [PickerRow], whose tap hands an identity back — here the tap hands the *sheet* an expansion to
 * remember, and the units underneath become tappable rows of their own. The chevron is
 * `ExpandMore` at [AION_CHEVRON_SIZE], turned halfway round while open, for the reason
 * `SampleChrome` gives its own: a chevron says "disclosure", a triangle only says "direction".
 * It carries no description of its own — the category name beside it is the name, stated once,
 * exactly as a row's name is — and the row is §4.10's touch floor like every other row here.
 */
@Composable
private fun PickerGroupRow(group: PickerGroup, expanded: Boolean, onClick: () -> Unit) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AION_EXPRESSION_TOUCH_TARGET)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics { this.contentDescription = group.name },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(horizontal = AionSpacing.keyGap)) {
            Text(
                text = type.displayText(group.name, AionTypeScale.drawerItem),
                color = colors.textPrimary,
                style = type.drawerItem,
            )
            if (group.caption != null) {
                Text(
                    text = type.displayText(group.caption, AionTypeScale.caption),
                    color = colors.textTertiary,
                    style = type.caption,
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier
                .padding(end = AionSpacing.keyGap)
                .size(AION_CHEVRON_SIZE)
                .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
        )
    }
}

/**
 * The search field: one line, no underline, and a cursor the theme draws.
 *
* **`BasicTextField` and not Material's `OutlinedTextField`, because of the token rule**
 *
 * **Material's two text fields bring a decoration system, a floating label and an indicator colour that a
 * sheet would then have to override to stay on `AionTheme`** — and cross-phase rule 7 is tokens only. The
 * bare field draws nothing, so this component draws nothing but the value, the placeholder and a cursor,
 * and every colour it uses is read from `AionTheme`.
 *
 * ## `KeyboardOptions` is passed explicitly, and it is load-bearing in both directions
 *
 * **`KeyboardType.Text`, so no numeric keypad is offered over a filter that matches names** — and
 * **`capitalization = None`, so the platform does not offer to capitalise a query whose matching rule is
 * case-insensitive anyway.** Leaving both to the default puts a sentence-case keyboard over a box whose
 * whole contract is that case does not matter.
 *
 * ## The cursor is the accent token and the field is one line, and both are decisions worth naming
 *
 * **`SolidColor(colors.accentText)` rather than Material's default, which is a colour this design system
 * does not publish** — the same objection `ScreenWiringTest` raises about the drawer's scrim, and the same
 * reason the argument is in `AionPalette` rather than at a call site. **`singleLine = true`**, because a
 * sheet's field wrapping onto three lines would move the list under a finger while the user is typing.
 */
@Composable
private fun ConverterSearchField(query: String, onQueryChange: (String) -> Unit) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = type.expression.copy(color = colors.textPrimary),
        // **The ink variant**: a cursor is a 2dp sliver of text-colour, and dark Volt colour 1 at
        // 2.05:1 on this field's fill would all but vanish. See `AccentDuo`.
        cursorBrush = SolidColor(colors.accentText),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            capitalization = KeyboardCapitalization.None,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AION_EXPRESSION_TOUCH_TARGET)
            .padding(horizontal = AionSpacing.keyGap)
            .semantics { this.contentDescription = SEARCH_DESCRIPTION },
        decorationBox = { inner ->
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = type.displayText(SEARCH_PLACEHOLDER, AionTypeScale.caption),
                        color = colors.textTertiary,
                        style = type.caption,
                    )
                }
                inner()
            }
        },
    )
}

/** See [ConverterSearchField]: a field is named by what it is for and not by its placeholder. */
private const val SEARCH_DESCRIPTION = "filter this list"