package com.aion.calculator.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.displayExpression
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.specFor
import com.aion.calculator.designsystem.components.CalculatorLayoutSample
import com.aion.calculator.designsystem.components.IconAction
import com.aion.calculator.designsystem.components.KeyGridPopup
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.ScientificChipStrip
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.di.LocalAppContainer
import com.aion.calculator.history.HistoryStore
import com.aion.calculator.history.recordedBy
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.settings.SettingsStore
import com.aion.calculator.settings.SettingsWriter
import kotlinx.coroutines.launch

/**
 * The calculator: one state, the design system's own screen tree, and the wiring between them.
 *
 * ## What this screen owns, and what it does not
 *
 * **It owns no layout.** Every key, the display panel and the toolbar are `CalculatorLayoutSample`'s,
 * called with the values that still vary — `angleInDegrees` — and the sample draws the rows those imply.
 * **An earlier plan had this screen render each `KeySpec` into a slot, and that was wrong twice**: the
 * sample already drew the rows from the design system's own tables, and re-deriving them here would put
 * the layout arithmetic the sample's KDoc records — the 971dp both blocks used to measure, the 211dp a
 * 760dp viewport was short of it, all of it established by a render on a device — in two places, one of
 * which nothing renders. **Task 3 then removed the second block from the sample altogether, so there is
 * one set of rows and this screen contributes none of them.**
 *
 * **It owns no calculation.** Every decision about what a key does is `CalculatorCore.reduce`'s, on an
 * action; this file's whole contribution to the arithmetic is [keysFor] in `KeyLookup.kt`, which names
 * the key behind a drawn `KeySpec` so the core can be told which one was pressed.
 *
 * ## The swap, which is a correctness requirement and not a style
 *
 * **The editor and the resting line never both exist, and the reason is arithmetic.** The resting line is
 * given [CalculatorUiState.displayExpression] — the model *with* its derived closing brackets, which is
 * what the engine is handed — while the editor is given [CalculatorUiState.expression], the plain
 * characters. **`1,998` is five characters and `1998` is four**, so drawing the grouped form beside the
 * plain one would put the caret in a column the user did not tap, and a keystroke on the editor comes back
 * through `ReplaceExpression` to be re-tokenized, so a grouped string is a string the tokenizer cannot
 * read. **The slot is therefore swapped whole and `null` means "the resting line"**;
 * `CalculatorDisplay`'s own KDoc carries the same argument at greater length.
 *
 * ## The two flags this screen holds, and why neither is state
 *
 * **[editing] and [functionsOpen] are `rememberSaveable` locals and not fields of the state.** Both are
 * properties of the screen rather than of the calculation: there is nothing to restore them *from*, the
 * core has no use for them, and `CalculatorUiState`'s own KDoc rules out exactly this kind of field — a
 * ghost count or a focus flag beside the line. **Saving them rather than merely remembering them is what
 * stops a rotation cancelling an edit the user was halfway through**: `rememberSaveable` puts them in the
 * same `Bundle` as the ViewModel's five saved fields, so a rotation returns the editor and the open panel
 * along with the expression and the caret. **[themeMode] is the third value this screen shows and is not
 * one of them** — it is [AppSettings]'s, and the section below says why.
 *
 * **[functionsOpen] is Task 6's and it is the second instance of the same argument rather than a new one.**
 * The panel's visibility is a fact about what is on screen, the state has no field for it, and
 * `KeyGridPopup` asks the screen for a boolean rather than keeping one — so here is the only place it can
 * live. **It is `rememberSaveable` and not `remember` for a reason a user would notice**: a rotation that
 * closed a panel somebody had just opened is a surprise, and what *is* lost across that rotation is the
 * `2nd` latch inside it, which `KeyGridPopup`'s own KDoc records as the accepted consequence.
 *
 * ## `KeyGridPopup` is reachable, and this is the first build in which it can be
 *
 * **The component had no caller from Task 5 to here, and that was a deliberate gap rather than an
 * oversight.** One-keypad's ordering put the panel's model (Task 4), then the panel (Task 5), then the
 * control that opens it (Task 6) — and the alternative, a second keypad left on screen behind a gate
 * nothing could close, is the shape this project has spent five plans removing. **So for three tasks the
 * sixteen scientific keys were on no screen at all**, and `CalculatorLayoutSample`'s KDoc said so.
 * **What closes it here is the `f(x)` control, the flag, and the `keypadOverlay` slot this file hands
 * `KeyGridPopup` — and the slot answers the design system's own question**: `KeyGridPopup` places itself
 * at `Alignment.TopCenter` of whatever box it is given, so "over the keypad" is the caller's box to offer
 * and the box offered is the keypad's. **What cannot be checked from here is whether it looks right**,
 * which is the controller's ruling on this task: four mutations of the panel leave every JVM suite in both
 * modules green and are visibly wrong on a device.

 *
 * ## "Closes on selection", and the narrow reading was withdrawn by the person who owns the design
 *
 * **Ruling 3 says the panel "closes on selection, on an outside tap, and on back". All three are
 * implemented, and the first one used not to be.**
 *
 * **The argument against closing on selection was that the panel's keys do not select, they insert.**
 * `sin` puts `sin(` on the line, the ghost closes the bracket, and the user then has to type `3` and
 * `0`; with the keypad unreachable while the panel is up there was nowhere to type them, so closing
 * would mean `sin` dismisses the panel before its own argument exists. All but two of the panel's
 * keys take an argument, so a literal reading made the feature unusable rather than merely surprising.
 *
 * **That argument depended on the keypad being unreachable, and the keypad was unreachable because the
 * scrim was a press target.** A person testing on a device reported the whole basic calculator dead
 * while the panel was up, which is that same fact seen from the other side. **The scrim is paint now,
 * the keys under it are live, and the argument has no premise left**, so the ruling is implemented as
 * written: press `sin`, the panel closes, and `3` `0` `=` are typed on the keypad with nothing in the
 * way. **The flow the ruling was refused for is the flow it produces.**
 *
 * **What it costs is on screen and it is small: `2nd` has one press of life.** The latch is panel-local
 * and closing on selection closes it, so a shifted key is one press after the latch rather than one
 * press and a pause. **The flow is `2nd`, the shifted key, and the panel is gone**, which is what every
 * shift key on every calculator does, and it is the argument the refusal rested on that has changed
 * rather than the cost.
 *
 * **And the three reducer-guarded tests the latch lost in Task 6 do not come back, which is worth
 * saying because it was worth checking.** Two of them ("the shift changes nothing", "two presses return
 * to the start") were about the latch's value surviving inside the state; the latch is still a
 * composable local, so the reducer still cannot see it and there is nothing there to assert. **What
 * close-on-select buys instead is at the wiring level and is held there:** `ScreenWiringTest` reads the
 * panel's press and the flag off one line of this file, which is the first assertion in this project
 * that can fail when the panel stops answering a key press.
 *
 * ## The display and the keyboard, and why there is no text field left to raise one
 *
 * **The expression line is a 48dp control that swaps an editor into its place, and the editor is no
 * longer a `BasicTextField`.** Round 1 removed the `FocusRequester` and left the field, which stopped the
 * keyboard on the *first* tap and left it costing a second: a person who asked for the display to stay
 * tappable without the phone keyboard did not get that. **The fix could not be another gesture to avoid,
 * because in compose-foundation 1.7.0 the caret and the IME are the same event** —
 * `TextFieldCursor.kt:53` draws the cursor only while the field holds focus, and
 * `CoreTextField.kt:617` starts the input session whenever it does — **so the only shape in which no
 * code path can raise the keyboard is one with no text field in it.** `ExpressionEditor` is now a plain
 * line with a caret the app draws, focusable and tappable, and it takes a caret position rather than an
 * edited string. **The costs are on screen and they are stated**: there is no text editing and no
 * character selection, and `ReplaceExpression` has no production writer left until Phase 2 — the keypad
 * is the input, which is what was asked for.
 *
 * **A mode with no way out of it is a trap, so back leaves edit mode** while the editor is up, beside
 * the panel's own back handler. That is now the *only* exit besides tapping the line again, because the
 * field's `onDone` went with the keyboard that used to own it.
 *
 * ## The error line, and the one string it needed
 *
 * **`errored` is handed over as a bare flag and the string beside it is composed here**: [resultLineFor]
 * below. **The flag alone was not enough and the reason is arithmetic, not taste** — a failed commit
 * nulls both `result` and `preview`, so a screen that passed only the flag drew an empty result line, and
 * the design system's coral and shake landed on a `Text` with no glyphs in it.
 *
 * ## Haptics, which are a flag and a conditional rather than one unconditional tick
 *
 * **`View.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)` on every key press, before the
 * action is dispatched, gated on [AppSettings.hapticsEnabled]** — a per-key table would be a claim that
 * some keys deserve more than others, and nothing in phase 1 or in the platform guidance says so. **The
 * default is on, which is the value the behaviour had before settings existed**: `false` would be a
 * silent loss with no Settings screen to get them back from, and `SettingsStoreTest` pins it. **No haptic
 * token is added to `AionMotion`** — strength is a platform constant chosen by the constant's name, not a
 * duration, and a duration-shaped token for it would invite someone to animate it.
 *
 * **Haptics and reduced motion are not coupled, and the refusal is structural rather than a comment.**
 * `motionEnabled` reads `ValueAnimator.areAnimatorsEnabled()` and is not a field of [AppSettings]; no
 * branch below reads it. **One is an accessibility setting the user cannot override per-app and the other
 * is a preference they state**, so tying a haptic to `areAnimatorsEnabled` would take haptics away for
 * unrelated reasons. **The guarantee is the absent field** — adding one would be what breaks it.
 *
 * ## The two things this screen no longer holds, and where they went
 *
 * **`themeMode` is [AppSettings]'s and not a `rememberSaveable` local.** It was one, and a second source
 * of truth for a value that now survives a process death. **The toggle is a write and therefore a
 * `launch`, which costs it a frame** — and **a local optimistic update would put the two tiers back in
 * disagreement.**
 *
 * **`LocalView` and not `LocalHapticFeedback`, and that is forced by the API rather than chosen.**
 * `KEYBOARD_TAP` is a platform `Int`, while this Compose version's `HapticFeedback` takes a
 * `HapticFeedbackType` value object offering only `LongPress` and `TextHandleMove` — **neither of which
 * is a key press**, and `LongPress` would be wrong in the other direction, a long buzz on every tap. So
 * the tick goes through the `View` behind the composition. Read out of `HapticFeedbackType$Companion` at
 * compose-ui 1.7.0 rather than remembered, because "it has a `TextHandleMove` and maybe a tap" is exactly
 * the kind of answer that is wrong in whichever direction nobody checked.
 *
 * ## The two `LaunchedEffect`s and what each of them is keyed on
 *
 * **Three, and the count is load-bearing rather than incidental**, which is why they are named one by one
 * below rather than left to be read out of the calls. **There were three and the first was keyed on
 * [editing] to ask the editor for focus; it is gone, and the section above says why — and the third in
 * this file now is the pending-expression handoff from Matrix, keyed below beside the settings effect.**
 *
 * **The first is keyed on [settings] and is inbound rather than a mirror.** The Settings screen writes
 * §3.7's precision and exact mode to the store while this calculator is on screen, and `viewModel()`
 * hands back the *existing* ViewModel across that change, so without this the new values would not reach
 * the display until the process restarted, **which is the "saves a value and changes nothing" defect the
 * Settings screen exists to end.** It calls a ViewModel method rather than a field: **the composition
 * delivers and the ViewModel decides**, which is the difference from the `LaunchedEffect` mirror that was
 * refused for the DEG/RAD key and is spelled out in `CalculatorViewModel.applyDisplaySettings`.
 * **The second is the pending-expression handoff**: Matrix's *Open in Calculator* cannot ride the
 * factory, because this screen is the graph's start destination and its ViewModel is retained, so the
 * expression arrives as a parameter and is applied once through `ReplaceExpression`.
 * **The third is the commit collector below.**
 *
 * **And the two `BackHandler`s are callbacks rather than coroutines, so they are not in that count.**
 * One claims back for the panel and one for the editor; see the sections above for each.
 *
 * ## The two controls that had nowhere to go, and where they go now
 *
 * **The history control is live rather than inert while Part C did not exist, and it is not
 * special-cased in the `when` below.** There is no drawer control beside it any more: the redesign
 * replaced the drawer with the tab bar, so the toolbar's leading button left with it and switching
 * tools needs no callback from this screen. `HISTORY` asks for the history screen, a route in
 * `MainActivity`'s graph like every other destination.

 *
 * ## The commit collector, which is this screen's other half and the only coroutine that writes
 *
 * **[committed] is collected here, in a `LaunchedEffect` keyed on the store and the ViewModel, for as
 * long as this composition is alive** — and it is here rather than in the ViewModel because
 * `CalculatorViewModel` is built so that it starts no coroutine and stays drivable from a JVM suite with
 * no scope. **The composition owns the subscription and the store owns the write; the ViewModel owns
 * neither.** **Keyed on [history] rather than `Unit`, so a store handed over by a new `MainActivity`
 * gets a new collection**, and **cancelled when the screen leaves the composition, which costs nothing**:
 * `onAction` is reached only from this screen's own controls, and the ViewModel's channel queues rather
 * than drops in any case.
 *
 * **"The effect's body is a `collect` and nothing else" was true, and it was the hole.** This paragraph
 * used to end by saying the body does not format, does not check and does not branch — **so "the one
 * thing that can be wrong with it is a store that is not the one the screen is showing"** — and deleting
 * the body turned nothing red, because the claim was about the body and the defect was the *absence* of a
 * subscription, which no assertion anywhere was reaching. **A one-line effect that does nothing is not a
 * seam, and the way to find that out is to delete it and watch the suite.** The body is
 * `recordedBy(history::record)` now: the consumer is named, driven with a recording sink by
 * `HistoryCommitTest`, and bound to the real store here — with `ScreenWiringTest` holding this line.
 */
/**
 * @param settings the restart tier, already read — `MainActivity` holds the first frame until it has
 * been. @param store where a change to a setting is written: **one pair for the value the screen reads
 * and the store it writes**, rather than a second composition local. @param history §3.7's store, which
 * is what the `HISTORY` button opens and what every `=` is written to. @param onOpenHistory how it
 * asks for the list — **a callback rather than an `onNavigate: (Route) -> Unit`, because a screen
 * naming a route string it does not own is a screen with two answers to "where does this go"**, and
 * the route is a typed constant in `MainActivity`'s graph. The tool switcher this screen used to ask
 * for is the tab bar now, which needs no callback from here at all. @param pendingExpression an
 * expression handed over by Matrix's *Open in Calculator*, applied once and then reported consumed
 * through @param onPendingExpressionConsumed so it can never be applied twice.
 */
@Composable
internal fun CalculatorScreen(
    settings: AppSettings,
    store: SettingsStore,
    history: HistoryStore,
    onOpenHistory: () -> Unit,
    pendingExpression: String? = null,
    onPendingExpressionConsumed: () -> Unit = {},
) {
    // **The container is read here rather than injected, and the `LocalAppContainer` default throws
    // rather than handing out a fake** — so a screen composed without a container is a wiring mistake
    // that says so, not a calculator that quietly lost the user's work.
    val core = LocalAppContainer.current.core
    // **For the theme toggle's write, and for the ViewModel's.** Nothing else here launches from a
    // launch scope: the ViewModel starts no coroutine by design, and `onKey` is a UI callback that
    // cannot suspend. **So this scope is transport, not authorship** — see [SettingsWriter], whose
    // KDoc is the argument for why the ViewModel decides what changes and this scope carries it.
    val scope = rememberCoroutineScope()
    // **The writer is remembered against the store and the scope, and the ViewModel is not.** A
    // settings write is a transaction, so the thing doing it must outlive the call that asked for it
    // without outliving the composition that owns the scope.
    val writer = remember(store, scope) { SettingsWriter { change -> scope.launch { store.update(change) } } }
    // **The factory is remembered against the settings, and the ViewModel is not.** `viewModel()`
    // resolves through the owner, so the ViewModel survives recomposition on its own. **The settings are
    // a key as well as a value** because the factory closes over them, and a factory rebuilt for changed
    // settings while `viewModel()` returned the existing instance would be a factory nothing reads.
    val viewModel: CalculatorViewModel = viewModel(
        factory = remember(core, settings, writer) { CalculatorViewModel.factory(core, settings, writer) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    // **The angle unit is read off the state and never off the engine's context**, which is the rule
    // `AppContainer`'s KDoc states and `CalculatorCore.evaluate` exists to keep: the context is right
    // there and reading it is the convenient thing to do. **And the state carries the *settings*' unit**,
    // because `initialState` put it there before the ViewModel's first reduction.
    val inDegrees = state.angleMode == AngleMode.DEGREES
    // **Keyed on the two values the rows are a function of, so a map is rebuilt when a row changes
    // and not when a digit is typed** — the lookup is 20 entries on the keypad's own five rows and 39
    // across everything dispatchable including both shift states of the panel, and rebuilding it per
    // keystroke would be pure cost on the one path that has a 95.5 µs budget of its own. **The tool is
    // still a key** because Phase 2's first tool is the first thing whose contents could differ.
    //
    // **`secondActive` came off this key in Task 6, and the map grew to compensate.** The latch is
    // `KeyGridPopup`'s now, so this screen cannot know which of the panel's two layers is on screen and a
    // lookup built for one would leave the other's keys unnameable; `keysFor` holds both, and
    // `KeyBySpecTest`'s count went thirty-five → forty-seven with the second layer, then → fifty-one.
    val keys = remember(state.mode, inDegrees) { keysFor(inDegrees) }
    var editing by rememberSaveable { mutableStateOf(false) }
    // **The panel's visibility, and it is a `rememberSaveable` for the same reason [editing] is.**
    // See the "two flags" section of the KDoc: it is a property of what is on screen rather than of the
    // calculation, and `KeyGridPopup` asks for a boolean rather than keeping one. **Saved rather than
    // merely remembered because a rotation must not close a panel the user opened** — and the `2nd`
    // latch inside it *is* lost across that rotation, which is `KeyGridPopup`'s own recorded consequence.
    var functionsOpen by rememberSaveable { mutableStateOf(false) }

    // **One key press, for the keypad and the panel both, and the reason it is a named local rather than
    // a lambda written twice is that the two halves are not the same control.** The tick first, so it
    // cannot be forgotten on the branch that throws: a haptic that only fires when the lookup succeeds
    // tells the user whether the app is healthy, which is not what it is for. **The setting gates it and
    // the default is on** — see the haptics section for why a default of off would be a silent loss.
    // **And the `error` is the same throw in both places**: `KeyBySpecTest` holds the map total over both
    // of the panel's shift states, so a miss is a key added to one module's table without the other's.
    val onKeyPress: (KeySpec) -> Unit = { spec ->
        if (settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        val key = keys[spec] ?: error(UNKNOWN_SPEC.format(spec.label, spec.contentDescription))
        viewModel.onAction(CalculatorAction.InsertKey(key))
    }

    // **The first of the two effects, keyed on the settings so it runs once per distinct value rather
    // than per recomposition.** See the KDoc for why it calls a ViewModel method rather than a field.
    LaunchedEffect(settings) {
        viewModel.applyDisplaySettings(settings)
    }

    // **The pending expression, and the reason it cannot ride the ViewModel factory.**
    // Matrix's *Open in Calculator* sets this value in the shell and navigates here; the
    // calculator is the start destination, so its retained ViewModel already exists and a
    // factory would never re-run. **Consumed once, through the same `ReplaceExpression`
    // a text entry would dispatch**, then cleared at the source so a recomposition — or a
    // rotation back onto this screen — cannot re-apply a line the user has since edited away.
    LaunchedEffect(pendingExpression) {
        if (!pendingExpression.isNullOrEmpty()) {
            viewModel.onAction(CalculatorAction.ReplaceExpression(pendingExpression, pendingExpression.length))
            onPendingExpressionConsumed()
        }
    }

    // **The second effect, and the only coroutine in this file that writes anything.** The `committed` flow is
    // the seam Part A built and Part C is the first consumer of: a commit is a `CommittedResult` the
    // pure core hands back, and the only thing this file does with it is hand it to the store. **It is
    // here and not in the ViewModel because the ViewModel starts no coroutine by design**, so the
    // subscription belongs to something with a scope, and a composition is the one that has one for free
    // and cancels it when the screen goes away. **`recordedBy` rather than a `collect` written here, and
    // that is the fix for a hole this line had: written inline it was the single production call to
    // `history.record` in the tree and no test reached it, so deleting it turned nothing red.** Naming the
    // consumer is what lets `HistoryCommitTest` drive the same pipeline with a recording sink, and this
    // line is what binds it to the real store. `ScreenWiringTest` reads both halves out of the source.
    LaunchedEffect(history, viewModel) {
        viewModel.committed.recordedBy(history::record).collect { }
    }

    // **The fourth and fifth of this file's callbacks, and both are registrations rather than coroutines.**
    // One-keypad Ruling 3 says the panel "closes on selection, on an outside tap, and on back", and the
    // last of those is a *system* event this screen has to claim. **It is here rather than inside
    // `KeyGridPopup` because the panel does not know what back means**: in a dialog it would, and in a
    // screen over a navigation graph it is the screen's own decision. **`enabled` is the whole
    // condition**: it is what Compose publishes on the semantics node, so a screen reader is told the
    // press is handled only while the panel is up. Nothing new is scheduled, and `androidx.activity.
    // compose` is already on this module's classpath for `setContent`.
    BackHandler(enabled = functionsOpen) { functionsOpen = false }

    // **The fifth, and it is what keeps edit mode escapable now that entering it raises nothing.**
    // See "the display and the keyboard" in the KDoc: the tap that opens the editor deliberately does not
    // focus it, so the IME stays down and the field waits for a second, deliberate tap. **A mode with no
    // way out of it is a trap, and the field's own `onDone` is inside the keyboard the first tap no longer
    // opens.** Back is the platform's own answer for exactly this, and it is the same claim the panel's
    // back handler makes: while the editor is up, back leaves the editor and does not fall through to the
    // navigation graph.
    BackHandler(enabled = editing) { editing = false }

    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        CalculatorLayoutSample(
            expression = state.displayExpression(),
            // **The precedence is [resultLineFor]'s, and it is that function rather than an expression
            // written here so that a test can reach it.** See its KDoc for the order and for why each
            // step is above the one below it.
            result = resultLineFor(state),
            angleInDegrees = inDegrees,
            themeMode = settings.themeMode,
            // **No `modeIndex` and no `SelectMode` from this screen, and both are the same removal.**
            // The layout drew a mode selector until this plan's second task took 68dp of chrome off the
            // top of the screen, and this was the only producer of that action. The third task deleted
            // the component, and with it the `Int` that chose between two keypads — so
            // `CalculatorLayoutSample` now takes `angleInDegrees` and nothing else about the calculator's
            // shape. **What has gone is the control, the second keypad and the action; what has not is
            // the value** — `CalculatorMode` still names the tool in the state, the rotation tier and
            // every history row, and `CalculatorCore`'s KDoc is where the missing writer is recorded.
            onEditExpression = { editing = true },
            onKey = onKeyPress,
            onAction = { action ->
                when (action) {
                    IconAction.BACKSPACE -> viewModel.onAction(CalculatorAction.Backspace)
                    IconAction.CLEAR -> viewModel.onAction(CalculatorAction.Clear)
                    // **The displayed expression, because that is what was on screen** — brackets and
                    // all. The model is the thing being edited; the clipboard is a record of what
                    // was read.
                    IconAction.COPY -> clipboard.setText(AnnotatedString(state.displayExpression()))
                    // **Both screen-level destinations are live from Part C, and neither is special
                    // cased.** `DRAWER` opens the tool switcher and `HISTORY` opens the list, and both
                    // are routes in `MainActivity`'s graph like every other destination. The other three
                    // are the calculator's own: backspace and clear are actions the core has, and copy
                    // takes the *displayed* expression because that is what was on screen.
                    IconAction.HISTORY -> onOpenHistory()
                }
            },
            // **A write to the restart tier, and a `launch` because `SettingsStore.update` suspends.** The
            // new theme comes back through the store's flow rather than through a local, so the two tiers
            // cannot disagree. **`isSystemInDarkTheme` is not read anywhere in this file**: this is a
            // preference the user states, not a platform setting.
            onToggleTheme = {
                scope.launch {
                    store.update { current ->
                        current.copy(
                            themeMode = if (current.themeMode == ThemeMode.DARK) {
                                ThemeMode.LIGHT
                            } else {
                                ThemeMode.DARK
                            },
                        )
                    }
                }
            },
            note = { WordmarkCaption() },
            // **The `f(x)` control's press, and it toggles rather than only opening.** The scrim covers
            // the keypad region and not the display, so this row is still pressable with the panel up —
            // **which means a second press is reachable, and a control that opened and could not then be
            // closed would be the "reads as broken" defect with a chevron on it.** See the `2nd` argument
            // in `CalculatorLayoutSample`'s KDoc for where this lands on screen.
            onToggleFunctions = { functionsOpen = !functionsOpen },
            // **The scientific chip strip, wired to the actions that already exist.** Every
            // chip — brackets first, since the angle and `f(x)` controls already live in
            // the display's action row below the monitor — presses the scientific block's
            // own key through the same [onKeyPress], so its insert text is the block's and
            // cannot drift from it. Nothing here dispatches a new action.
            scientificChipStrip = {
                ScientificChipStrip(
                    onKey = onKeyPress,
                )
            },
            // **The outside tap, and it is the layout's parameter rather than the panel's.** The panel is
            // offered the keypad's box as a sibling above the keys, so anything carrying a press in there
            // takes every press aimed at a key underneath it, and the scrim that used to do exactly that
            // is now paint. `CalculatorLayoutSample`'s `onDismiss` is the one node in the tree tested after
            // the keys, which is the only place a dismissal can live that does not eat a key press. See
            // that parameter's KDoc and `KeyGridPopup`'s scrim section for the whole argument.
            onDismiss = { functionsOpen = false },
            // **The panel itself, offered the keypad's own box: Task 5's component meeting the one caller
            // it has had none of until now.** The same [onKeyPress] the keypad uses, and then the panel
            // closes, which is one dispatch for all twenty keys and one line that both reaches it and
            // answers Ruling 3's "closes on selection". **One line rather than three on purpose, because
            // `ScreenWiringTest` reads a pair of needles off a single line and a lambda split across
            // three could not be asserted at all.** **The haptic fires for these too**, because a key that
            // is silent here and ticks nowhere else would read as a different kind of control from the
            // fifteen around it.
            keypadOverlay = {
                KeyGridPopup(
                    visible = functionsOpen,
                    onKey = { spec -> onKeyPress(spec); functionsOpen = false },
                )
            },
            // **The whole swap, and `null` is the resting line.** See the KDoc: one string at a time,
            // and the one in play while editing is the plain model, because the model's own text is
            // what the tokenizer reads and `1,998` is not a number it reads. **What the editor takes now
            // is a caret, not an editing contract: it has no text field at all, so nothing here can
            // raise the IME.** See the "display and the keyboard" section above.
            expressionSlot = if (editing) {
                {
                    ExpressionEditor(
                        text = state.expression,
                        cursor = state.cursor,
                        // **A tap on the display places the caret, and `SetCursor` is the action for
                        // exactly that.** It recomputes because the ghost brackets are scoped to the
                        // caret, so moving it over a `(` legitimately changes what the expression means
                        // — which is why it is `SetCursor` and not `ReplaceExpression`: the text has not
                        // changed, so the second would be a lie about what happened.
                        onCaretMoved = { moved -> viewModel.onAction(CalculatorAction.SetCursor(moved)) },
                    )
                }
            } else {
                null
            },
            errored = state.error != null,
        )
    }
}


/**
 * The message for a spec the screen cannot name, and why this is a throw.
 *
 * **A miss must be loud, and the alternative is a key that does nothing.** The lookup happens on every
 * key press, so a miss costs nothing to detect — but a silent miss is a button the user can see, tap
 * and get nothing from, which is the "reads as broken" defect §4.8 keeps naming. `KeyBySpecTest` holds
 * the map total over both of the panel's shift states, so this is unreachable in a correctly built app;
 * it is here so that a future key added to one module's table without the
 * other's is a crash on the press that noticed, naming both strings, rather than a dead control.
 */
private const val UNKNOWN_SPEC =
    "the sample drew a key this screen cannot name: '%s' / '%s'. The app's keypad table and the " +
        "design system's drawn rows have drifted."
