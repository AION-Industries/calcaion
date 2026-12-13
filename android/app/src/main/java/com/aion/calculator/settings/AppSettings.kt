package com.aion.calculator.settings

import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.DisplayPolicy
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.designsystem.theme.AccentDuo
import com.aion.calculator.designsystem.theme.ThemeMode

/**
 * The five settings §3.7 names, their defaults, and how they combine with the rotation tier.
 *
 * ## The two tiers, which is which, and which wins
 *
 * **There are two places a user's angle unit can live and a reader must be able to tell them apart
 * without reading a plan.**
 *
 * - **`RotationTier` below — the rotation tier — is `SavedStateHandle`.** Six primitives, restored when
 *   the activity is recreated, gone when the process is. Task 8 proved a real registry-backed restore
 *   works for it. **It is not persistence and was never meant to be**, and nothing here writes to it.
 * - **[AppSettings] is the restart tier, and it is what `SettingsStore` keeps in a DataStore Preferences
 *   file.** It survives the process going away, which is the only one of the two that does.
 *
 * **[initialState] is where they meet, and it is the only function in either file that knows about
 * both.** The rule it applies, and the rule `SettingsPrecedenceTest` pins:
 *
 * - **Settings win where the two overlap.** **A rotation is not a request to change a preference.** A
 *   user who chose radians and then turned their phone has not changed their mind; a merge that let the
 *   handle win would hand back a degrees calculator with their line intact, and the two symptoms read
 *   as two unrelated bugs.
 * - **The restored expression survives, because it is work in progress rather than a preference.** The
 *   line, the caret, the last committed answer and the keypad are all the handle's alone — **nothing in
 *   §3.7's five names any of them** — so a merge that let the settings tier overwrite the whole state
 *   would delete a half-typed line and take away the number the user was reading. **The latched shift was
 *   in that list until one-keypad Task 6 and is not in it now**, because the latch is the panel's; see
 *   `RotationTier`'s own KDoc for the whole of that.
 * - **So `angleMode` is the only field the two tiers both hold, and it is the only one the ruling is
 *   about.** `themeMode` and `hapticsEnabled` are settings with no handle counterpart; the other four
 *   state fields are handle values with no setting counterpart.
 *
 * **Where the two files write their side of this down.** `CalculatorViewModel`'s class KDoc names the
 * handle as the rotation tier and points here; `SettingsStore`'s class KDoc names the store as the
 * restart tier and points back. **Two files both saying it is the point** — one of them being wrong
 * later is exactly what makes the agreement worth having.
 */
internal data class AppSettings(
    /** Dark is the designed primary, and the value `CalculatorScreen` used before settings existed. */
    val themeMode: ThemeMode = ThemeMode.DARK,
    /**
     * **The accent duo, beside [themeMode] because the two are one appearance choice read together.**
     *
     * Volt, because Volt is the duo the published base palettes are spelled in — **a first launch
     * must be the calculator the design system already describes**, so the default here and the
     * `AionPalette.dark`/`light` literals are one fact stated twice and held to each other by
     * `AionPaletteTest`, rather than a default that silently rebrands the app for anyone who never
     * opens Settings. It is a persisted setting rather than a compile-time constant because picking
     * among the four is the Settings accent row's whole job; a duo the user chose and then lost on
     * restart would be a preference that only pretends to persist.
     */
    val accentDuo: AccentDuo = AccentDuo.VOLT,
    /** Degrees, because that is what `CalculatorUiState` and `EvalContext` both start at. */
    val angleMode: AngleMode = AngleMode.DEGREES,
    /**
     * **Significant digits, not decimal places, and not a number chosen here.**
     *
     * The default is [NumberFormatter.MAX_DISPLAY_DIGITS] — `ENGINE_CONTEXT`'s own precision — so "the
     * most digits the arithmetic trusts" and "the most digits the display may be asked for" are one
     * number rather than two kept in step by hand.
     *
     * **[init] refuses a value outside the engine's range rather than clamping it.** A clamp hands back
     * a display for a setting nobody chose, silently, while the control the user set still reads the
     * value they typed — **a screen disagreeing with a control it is showing.** A `data class` cannot
     * have a body that runs per-property, so the check is on the primary constructor's `init`.
     */
    val precision: Int = NumberFormatter.MAX_DISPLAY_DIGITS,
    /**
     * **On, and the reason is behavioural rather than aesthetic.** `CalculatorScreen` fires a tick on
     * every key press with no toggle, so on is the value a user who never opened Settings already has.
     * A default of `false` would be a silent loss with nothing to indicate it.
     */
    val hapticsEnabled: Boolean = true,
    /**
     * **Off, because trimming is the published policy and exact mode is the thing that departs from
     * it.** It exists because the engine carries values with more digits than fifteen — `pi` at
     * thirty-five places, and `square`/`cube` products, which `EngineContext`'s own KDoc says multiply
     * with no context at all — and a display that rounds `square(1.000000000000001)` to `1` needs
     * somewhere to be told that `1` is not the whole answer.
     */
    val exactMode: Boolean = false,
) {
    init {
        require(precision in 1..NumberFormatter.MAX_DISPLAY_DIGITS) {
            "precision must be 1..${NumberFormatter.MAX_DISPLAY_DIGITS}, the engine's own arithmetic " +
                "precision, but was $precision"
        }
    }
}

/**
 * The rotation tier's five values, as `CalculatorViewModel`'s reader found them.
 *
 * **A separate type rather than five loose arguments to [initialState], for two reasons that are both
 * about reading it.** The call site in `CalculatorViewModel` names each saved key once, at the handle;
 * and a reader who arrives at [initialState] sees a value called `rotation` rather than four strings and
 * an `Int` with no indication which tier brought them.
 *
 * **The defaults are the fresh-calculator defaults, and that is the first-launch case rather than a
 * convenience.** A `SavedStateHandle` a user has never saved anything to is empty, so every one of
 * these falls back — and for `angleMode` the fallback is then immediately overwritten by the settings
 * tier anyway, which is [initialState]'s whole job.
 *
 * **Five primitives, and `preview` and `error` are absent on purpose.** `preview` is derived — it is
 * the value of the line as it stands, and the ViewModel's constructor reduction recomputes it before any
 * state can be read. `error` is a *response* to a `=`; restoring it would put a red field over an
 * expression the user may not even remember getting wrong. `CalculatorViewModel`'s KDoc carries the
 * full argument for each.
 *
 * **Six became five in one-keypad Task 6, and the field that left was not derivable either.**
 * `secondActive` was the latch on `2nd`'s shifted row, and the plan's first cut had left it out of this
 * tier altogether, so a rotation silently unlatched a shift key a user was still holding; Task 5 put it
 * in. **Task 6 took it back out, and the reason is that there is no longer anything in the state to
 * latch** — `KeyGridPopup` holds it, as a `remember` inside a panel that closes when it is dismissed.
 * **A rotation while the panel is open therefore brings back the primary row, and that is the accepted
 * consequence rather than a defect**: the user loses a latch and not a line, an answer or a preference,
 * and the alternative — a saved-state key for a value the state does not hold — is a field in the bundle
 * with no field to restore it into. **`SettingsPrecedenceTest`'s first test lost its `secondActive`
 * assertion when this field went, which is the test-count movement that task had to report rather than
 * absorb.**
 */
internal data class RotationTier(
    val expression: String = "",
    val cursor: Int = 0,
    val result: String? = null,
    val mode: CalculatorMode = CalculatorMode.BASIC,
    val angleMode: AngleMode = AngleMode.DEGREES,
)


/**
 * The state both tiers describe: the restart tier wins the unit, the rotation tier keeps the line.
 *
 * **[rotation] is read and then deliberately overwritten on exactly one field.** That is not an
 * oversight to be tidied away — the angle is read *because* the tier exists and a reader has to be able
 * to see that the handle had an opinion, and it is overwritten *because* a rotation must not undo a
 * deliberate change. **`SettingsPrecedenceTest` names all three pairings** (degrees/degrees,
 * radians/degrees, degrees/radians) so the rule reads as a rule rather than as an accident.
 *
 * **There is no reduction here and that is deliberate.** `CalculatorViewModel` reduces once in its own
 * constructor — `SetCursor`, which recomputes without changing anything but the caret — and
 * `CalculatorCore.evaluate` writes the state's unit into `EvalContext` immediately before every call.
 * **So merging the settings in before that reduction means the very first evaluation is already in the
 * persisted unit**, and a merge that reduced `SetAngleMode` here would be redundant work that also
 * cleared an error the user was reading.
 *
 * **Every field of [rotation] is copied out, and one-keypad Task 6 made that sentence one name shorter.**
 * The line, the caret, the answer, the tool and the unit are the handle's alone and all five survive; the
 * sixth that used to be listed here was the `2nd` latch, and `RotationTier`'s own KDoc says where it
 * went and what it costs. **A reader diffing this function against the tier above should find one name
 * fewer and no logic change at all** — which is the shape a removal should have.
 */
internal fun initialState(rotation: RotationTier, settings: AppSettings): CalculatorUiState =
    CalculatorUiState(
        expression = rotation.expression,
        cursor = rotation.cursor,
        result = rotation.result,
        mode = rotation.mode,
        // **The one field both tiers hold, and the ruling is on this line.** See the class KDoc.
        angleMode = settings.angleMode,
    )

/**
 * The two settings that decide how a number is drawn, as the core's own type.
 *
 * **A function rather than a stored field**, so that the settings tier holds no display type and the
 * mapping lives in exactly one place: a stored `DisplayPolicy` would go stale against `precision` and
 * `exactMode` the moment either changed, and would have to be a `val` computed in `init` to be right —
 * which is a second copy of the pair to keep in step with `writeFrom`, `settingsFrom` and the row
 * model, for no gain.
 *
 * **The other three settings are not here and `DisplayPolicy`'s KDoc says why**: theme, angle mode and
 * haptics do not reach a formatter, so folding them in would give a policy a field nothing reads.
 */
internal fun AppSettings.displayPolicy(): DisplayPolicy = DisplayPolicy(
    significantDigits = precision,
    exact = exactMode,
)

/**
 * What a frame of the calculator is allowed to be, given what has been read.
 *
 * **Two cases and no third, because the third case is the defect ruling 3 exists to prevent.** There is
 * no "draw it in the defaults and correct it when the file arrives" — that frame is the calculator
 * evaluating in a unit the user did not choose, and `CalculatorCore.evaluate` re-asserts the unit on
 * every recomputation, so the wrong answer is not just a wrong label.
 *
 * **[Ready] carries the settings whole rather than only the unit**, so that whatever the wait
 * frame needed to know about the app is in the value the first drawn frame was decided from. **It is
 * named for what it means rather than for which screen it leads to**, because the frame it gates is now
 * two: `MainActivity` draws either the calculator or Settings from it, and an arm called `Calculator`
 * that a Settings screen is drawn from would be a name describing one of its two uses.
 */
internal sealed interface ScreenFrame {
    /** The settings have not been read. No screen is drawn — see [frameFor]. */
    data object Waiting : ScreenFrame

    /** The settings are in hand, and a screen draws in them. */
    data class Ready(val settings: AppSettings) : ScreenFrame
}

/**
 * The frame a launch draws, and the whole of ruling 3 as a decision.
 *
 * **[null] means "not read yet" and returns [ScreenFrame.Waiting].** Settings are read from a file, on
 * another dispatcher, and `EvalContext.angleMode` is a shared mutable field with one writer, so a
 * screen that drew the calculator before the read would evaluate the user's own expression in a unit
 * they had already changed. **The cost is a blank first frame, and it is paid deliberately** — which
 * `MainActivity`'s KDoc says, along with what is drawn in its place and why a spinner is the wrong
 * answer.
 *
 * **This is a pure function and the rule it holds is testable here; whether the screen *obeys* it is
 * not.** `SettingsPrecedenceTest` can say that no decision in a launch names the restored unit, and it
 * cannot say that no frame did — that needs Compose UI testing, which this project has ruled out twice.
 * **So the wiring is argued in `MainActivity` and the decision is pinned here, and the two are recorded
 * as different kinds of claim rather than the second being passed off as the first.**
 */
internal fun frameFor(settings: AppSettings?): ScreenFrame =
    settings?.let { ScreenFrame.Ready(it) } ?: ScreenFrame.Waiting
