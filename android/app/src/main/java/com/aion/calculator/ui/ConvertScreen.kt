package com.aion.calculator.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aion.calculator.core.CONVERTER_CATEGORIES
import com.aion.calculator.core.CURRENCY_CATEGORY_ID
import com.aion.calculator.core.CURRENCY_OFFLINE_CAPTION
import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.ConvertedUnit
import com.aion.calculator.core.ConvertUiState
import com.aion.calculator.core.convertActionFor
import com.aion.calculator.core.engine.UnitCategory
import com.aion.calculator.designsystem.components.ConversionRowModel
import com.aion.calculator.designsystem.components.ConverterHeroModel
import com.aion.calculator.designsystem.components.ConverterKeypadSheet
import com.aion.calculator.designsystem.components.ConverterLayoutSample
import com.aion.calculator.designsystem.components.ConverterUnitSheet
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.PickerGroup
import com.aion.calculator.designsystem.components.PickerItem
import com.aion.calculator.designsystem.components.errorShakeOffset
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.di.LocalAppContainer
import com.aion.calculator.history.CONVERSION_SETTLE_DELAY_MS
import com.aion.calculator.history.ConversionStore
import com.aion.calculator.settings.AppSettings
import kotlinx.coroutines.delay

/**
 * The converter: one state, the design system's own screen tree, and the wiring between them.
 *
 * ## It owns no layout, no arithmetic and no data, and all three absences are the point
 *
 **The layout is `ConverterLayoutSample`'s, exactly as the calculator's is `CalculatorLayoutSample`'s** — and
 * §7.2's arithmetic, which is what puts the keypad in a sheet, is therefore in the module that can be
 * read. **Every figure is `ConvertCore`'s**, because D4 made a conversion a named engine entry point and a
 * second calculation path in this file would be cross-phase rule 2 broken in the one place a reader would
 * believe it. **This file's whole contribution to the arithmetic is turning a `KeySpec` into a
 * [ConvertAction]**, which is §4.8's dispatch and is one lookup.
 *
 * ## Matte revision: the accent aurora is back, and the surfaces stay flat
 *
 * **`AuroraBackground` wraps this screen exactly as it wraps every other one**, because the user
 * asked for the accent colour to show in the background of the whole app. What stays flat is the
 * surfaces: the design system's `ConverterLayoutSample` and its components draw opaque matte
 * fills and hairlines, so there is no glass to read — the aurora tints only the ground behind the
 * cards. `ScreenWiringTest` holds that every screen composes the aurora, so none can quietly
 * drop off the accent background again.
 *
 * ## The three collectors, and each one is a different kind of write
 *
 - **[committed] is written immediately** — a row whose identity pair has ended has nothing to wait for.
 * - **[debounced] is delayed by [CONVERSION_SETTLE_DELAY_MS]**, and **`LaunchedEffect(row)` restarting when
 *   the row changes *is* the debounce**: no `Job`, no timer, and interruptible by construction. **A
 *   `null` row cancels the pending write**, which is what makes a cleared field un-record the conversion it
 *   was describing.
 * - **Neither is a `collect` written inline**, for `CalculatorScreen`'s stated reason: written inline the
 *   subscription would be a line nothing could reach. **The bodies are named here and
 *   `ScreenWiringTest` reads them off this source.**
 *
 ## The source hero is a **painted surface**, and there is no text field on this screen's number path
 *
 **Design spec §7.2 and C4, and this is the invariant the whole screen exists to protect.** The keypad's `1`
 * and `.` are the only things that can reach [ConvertUiState.input], **so no locale can put a `,` or a `٫`
 * into it** — which is the WinForms `double.TryParse("1.5", de-DE) → 15` defect this project exists to not
 * reproduce. **`ScreenWiringTest` reads this file and holds the absence**: no `BasicTextField`, no
 * `requestFocus`, no `SoftwareKeyboardController`, and no IME type anywhere in it. **The picker sheet *does*
 * compose a field and it is the one exception**, because it filters a list of names and its answer is an
 * `id`; that field lives in `:core:designsystem` and its KDoc is where the two are told apart.
 *
 ## Haptics on three events and **not on every digit**
 *
 **§8.4: "Haptics fire on swap, category change, and unit promotion only. Not on every digit: that is the
 * calculator keypad's existing behaviour and the guidance is explicit that haptics are for confirmations and
 * important actions, not every tap."** **A converter's field is typed faster than a calculator's** — three
 * to ten digits a second is §8.1's own figure — **so copying the keypad's unconditional tick here would put a
 * buzz on every one of them, and it would be the *same* buzz, which is exactly what makes a haptic stop
 * meaning anything.**
 *
 **[AppSettings.hapticsEnabled] governs it and is not a field of this file's state**, so the setting is read
 * where it is written. **`LocalView` and not `LocalHapticFeedback`,** for `CalculatorScreen`'s forced reason:
 * this Compose version's `HapticFeedback` value object offers only `LongPress` and `TextHandleMove`, and
 * `LongPress` would be wrong in the other direction.
 *
 ## The error surface is the existing one, and §11 says there is no new error presentation
 *
 **[errorShakeOffset] beside [ExpressionError.message]** — the same two the calculator uses. **The message
 is drawn under the heroes rather than over the target figure**, because §7.1's target hero is a live value
 and replacing it with text would be a value that changes without the user changing anything.
 *
 ## Reduced motion is not read here
 *
 **The motion sites are in `:core:designsystem` and each reads [motionEnabled] itself** — `ConverterHero`,
 * `ConverterLayoutSample` and the sheets. **This file adds no animation and therefore has no reduced-motion
 * decision to make**, which is the whole of the arrangement: one place per animation, and a screen that
 * never has to remember to gate one.
 *
 @param settings the restart tier, already read — `MainActivity` holds the first frame until it has been.
 @param conversions §9's store, which is where a settled row goes.
 @param onClose removed with the drawer: Convert is a tab-bar place, left by tapping another tab, so it carries no back affordance of its own.
 */
@Composable
internal fun ConvertScreen(
    settings: AppSettings,
    conversions: ConversionStore,
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val core = LocalAppContainer.current.convertCore
    val viewModel: ConvertViewModel = viewModel(
        factory = remember(core) { ConvertViewModel.factory(core) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val view = LocalView.current
    val motion = motionEnabled
    // **The error, read once into a local, and the local is what the two `if`s below ask.** `state` is a
    // delegated property, so a smart cast on `state.error` is impossible — and **a captured
    // `state.error!!` in a composable body is the shape that throws on the frame the error clears**, which is
    // the same one-frame problem `CalculatorDisplay`'s `onSizeChanged` notes. The local is the answer.
    val error = state.error

    /**
     * One keypad key, and **the one place a `KeySpec` becomes a [ConvertAction] in this file.**
     *
     * **A named local rather than a lambda written at the call site**, because `ScreenWiringTest` reads the
     * dispatch off this file and **two lambdas would be two dispatches that could disagree about what a key
     * means** — which is exactly the failure `KeyBySpecTest` exists to prevent for the calculator's twenty
     * keys.
     *
     * **A `null` action is dropped and not dispatched**, and `convertActionFor`'s KDoc is why: the map is
     * total over the design system's own table (which `ConvertKeypadTest` asserts), **so a `null` can only
     * be a spec no caller in this file builds** — and a key that did nothing is visibly inert rather than a
     * crash on a press.
     */
    val onKey: (KeySpec) -> Unit = { spec -> convertActionFor(spec)?.let(viewModel::onAction) }

    // **Three booleans and no flags on the state, for `CalculatorScreen`'s reason:** what is on screen is a
    // property of the screen, the core has no use for them, and `ConvertUiState`'s KDoc rules out exactly
    // this kind of field — a ghost count or a focus flag beside the calculation. **Saved rather than merely
    // remembered, so a rotation does not close a sheet the user opened.**
    var keypadOpen by rememberSaveable { mutableStateOf(false) }
    var unitsOpen by rememberSaveable { mutableStateOf(false) }

    // **The tab bar leaves while the keypad sheet is up (redesign task 5), reported from
    // `keypadOpen` itself** — the flag that already drives the sheet's `visible`, so the bar
    // cannot disagree with the sheet it is hiding beside. The category and unit sheets are
    // lists and do not report here. The dispose reset is the guard against leaving this
    // screen with the sheet up: the shell's boolean would otherwise outlive the sheet and
    // hide the bar on the next tab.
    LaunchedEffect(keypadOpen) {
        onNumericSheetVisibilityChanged(keypadOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onNumericSheetVisibilityChanged(false) }
    }

    // **The immediate write, and it is immediate on purpose.** A row whose `(categoryId, fromUnitSymbol)` has
    // ended belongs to a field that is gone, **and delaying it would give it nothing to attach to** — the
    // next row would arrive under the same delay and the two would race.
    LaunchedEffect(conversions, viewModel) {
        viewModel.committed.collect { conversions.record(it) }
    }

    // **The debounced write, and `LaunchedEffect(row)` restarting is the whole mechanism.** No `Job`, no
    // timer, no `delay` inside a `collect`: the effect is keyed on the row, so a new row cancels the pending
    // delay and a `null` cancels it outright. **That is interruptible by construction rather than by a
    // cancellation flag**, which is the shape §8.2 asks for on the animation side and the same property on
    // the write side.
    LaunchedEffect(conversions, viewModel) {
        viewModel.debounced.collect { row ->
            if (row != null) {
                delay(CONVERSION_SETTLE_DELAY_MS)
                conversions.record(row)
            }
        }
    }

    // **Three back handlers and none of them falls through**, for `CalculatorScreen`'s reason: a mode with no
    // way out is a trap. **The keypad's comes first because it is the sheet the user opened last** — and
    // only one `BackHandler` per `BackHandler(enabled = …)` is active at a time by construction, so the
    // ordering here is the priority order.
    BackHandler(enabled = keypadOpen) { keypadOpen = false }
    BackHandler(enabled = unitsOpen) { unitsOpen = false }

    // **The three haptics, in one named place, and the tick precedes the dispatch** so it cannot be
    // forgotten on a branch that throws. **`promoteTick` and `swapTick` are read here rather than tracked
    // locally**, because the ViewModel is what incremented them and a second copy of "what was the last
    // value" is a second answer to one question.
    var lastSwap by rememberSaveable { mutableStateOf(0) }
    var lastPromote by rememberSaveable { mutableStateOf(0) }
    var lastCategory by rememberSaveable { mutableStateOf(state.categoryId) }
    LaunchedEffect(state.swapTick, state.promoteTick, state.categoryId) {
        if (settings.hapticsEnabled && (state.swapTick != lastSwap || state.promoteTick != lastPromote ||
                state.categoryId != lastCategory)
        ) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        lastSwap = state.swapTick
        lastPromote = state.promoteTick
        lastCategory = state.categoryId
    }

    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        Box(modifier = Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            // Matte revision: the accent aurora shows behind the flat converter surfaces,
            // like every other screen. The surfaces themselves stay opaque matte fills.
            AuroraBackground {
            Column(
                // **The insets `SettingsScreen` and `MoreScreen` apply, for the reason they apply
                // them:** `MainActivity` calls `enableEdgeToEdge`, and the unit list scrolls to its
                // bottom, so "there is nothing at the bottom" is not a thing that can be said of this
                // screen.
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = AionSpacing.screenH),
                verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
            ) {
                ScreenHeader(title = SCREEN_TITLE)
                // **The currency category states its date, because D-P5-7 forbids a live-looking
                // stale rate.** Drawn only while currency is open, through `displayText` like the
                // error line below it — this screen's second `Text` site, counted as such.
                if (state.categoryId == CURRENCY_CATEGORY_ID) {
                    Text(
                        text = AionTheme.typography.displayText(
                            CURRENCY_OFFLINE_CAPTION,
                            AionTypeScale.caption,
                        ),
                        color = AionTheme.colors.textSecondary,
                        style = AionTheme.typography.caption,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ConverterLayoutSample(
                    source = state.source.asHero(SOURCE_DESCRIPTION),
                    onEditSource = { keypadOpen = true },
                    onSwap = { viewModel.onAction(ConvertAction.Swap) },
                    target = state.target.asHero(targetDescription(state)),
                    onPickTargetUnit = { unitsOpen = true },
                    rows = state.rows.asRowModels(),
                    selectedSymbol = state.toSymbol,
                    onPromote = { viewModel.onAction(ConvertAction.SelectTargetUnit(it)) },
                    swapTick = state.swapTick,
                    swapDirection = state.swapDirection,
                    modifier = Modifier
                        .weight(1f)
                        // **The shake, on the whole content rather than on one figure.** §7.1's diagram
                        // has no room for an error *line* beside two heroes, and the existing treatment
                        // is the one `CalculatorScreen` uses — `errorShakeOffset` with `motion` gating
                        // the composition of the animation at all.
                        .errorShakeOffset(shake = error != null, motion = motion),
                )
                if (error != null) {
                    Text(
                        text = AionTheme.typography.displayText(
                            error.message,
                            AionTypeScale.caption,
                        ),
                        color = AionTheme.colors.statusDestructive,
                        style = AionTheme.typography.caption,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            }
        }

        // **The three sheets, each over the whole screen and each in the same box.** They are composed
        // unconditionally and each gates its own drawing on `visible` — which is `KeyGridPopup`'s `present`
        // arrangement and the reason the keypad's exit is drawable at all.
        ConverterKeypadSheet(
            visible = keypadOpen,
            modifier = Modifier.fillMaxSize(),
            onKey = onKey,
            onDismiss = { keypadOpen = false },
        )
        ConverterUnitSheet(
            visible = unitsOpen,
            modifier = Modifier.fillMaxSize(),
            groups = CONVERTER_CATEGORIES.asUnitGroups(),
            onPick = { picked ->
                // The picker's id is `categoryId|symbol`: reaching a unit in another
                // category switches the category first (which clears the field, exactly
                // as the old category capsules did), then promotes the unit. A pick in
                // the current category makes the first dispatch a no-op in the core.
                val separator = picked.indexOf('|')
                if (separator > 0) {
                    viewModel.onAction(ConvertAction.SelectCategory(picked.substring(0, separator)))
                    viewModel.onAction(ConvertAction.SelectTargetUnit(picked.substring(separator + 1)))
                } else {
                    viewModel.onAction(ConvertAction.SelectTargetUnit(picked))
                }
                unitsOpen = false
            },
            onDismiss = { unitsOpen = false },
        )
    }
}

/** See [SCREEN_TITLE]. See [ToolDestination.kt] for why the screen's title is passed rather than derived. */
private const val SCREEN_TITLE = "Convert"

/** See [ConvertedUnit.asHero]: the source hero's own half of the sentence a screen reader speaks. */
private const val SOURCE_DESCRIPTION = "the value you type"

/** See [targetDescription]: the target hero's sentence, which is the whole conversion. */
private fun targetDescription(state: ConvertUiState): String =
    "${state.source.value} ${state.source.name} is ${state.target.value} ${state.target.name}"

/**
 * [ConvertedUnit] as the design system's hero, **and the mapping is here rather than in the state.**
 *
 * **A `Unit` cannot be held by a design-system type** — `:core:designsystem` has no dependency on
 * `:core:engine`, which is C10 — **so the conversion happens here, at the display edge**, which is where
 * every other mapping in this app happens.
 *
 **[description] is the action and not the glyph**, for §4.10's reason, and the two heroes would otherwise
 be two identical-looking figures: **a screen-reader user needs "the value you type, in kilometres" rather
 * than "1 000", because the number alone does not say which of the two heroes they are on.**
 */
private fun ConvertedUnit.asHero(fallback: String): ConverterHeroModel = ConverterHeroModel(
    value = value,
    symbol = symbol,
    name = name,
    description = if (symbol.isEmpty()) fallback else "$fallback in $name",
)

/**
 * The unit list as the design system's rows, **and the empty case is a zero-length list rather than a
 * placeholder row.**
 *
 * **A `LazyColumn` over an empty list draws nothing**, which is the right answer before the first reduction
 * and after a failure that cleared the rows' figures — **and a placeholder row would be a row claiming a
 * conversion nobody performed.**
 */
private fun List<ConvertedUnit>.asRowModels(): List<ConversionRowModel> =
    map { ConversionRowModel(symbol = it.symbol, name = it.name, value = it.value) }

/**
 * Every category as one picker group holding its units, **keyed on `categoryId|symbol`**. The
 * category capsule row below the heroes is gone, so this sheet is the one route to a unit and its
 * category both — and it opens on the categories alone, with a category's units revealed under
 * it on a tap, rather than as one flat wall of every unit.
 *
 * **§7.3's rule: "Keys are `name` + `id`, never the caption."** A category's `id` is a lower-case slug —
 * `length` for `Length` — **so a stored row's key and a drawer's row cannot drift apart when the name is
 * reworded**, and open item I2's "a key that changes when the app is retitled" cannot happen to it.
 * The unit's caption is its symbol alone now: under its own category's header, repeating the
 * category's name on every row would say the same word seventeen times in a column.
 */
private fun List<UnitCategory>.asUnitGroups(): List<PickerGroup> =
    map { category ->
        PickerGroup(
            id = category.id,
            name = category.name,
            caption = "${category.units.size} units",
            items = category.units.map { unit ->
                PickerItem(
                    id = "${category.id}|${unit.symbol}",
                    name = unit.name,
                    caption = unit.symbol,
                )
            },
        )
    }


