package com.aion.calculator.ui

import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.settings.AppSettings

/**
 * Which of §3.7's five settings a row is for, and what the screen draws for each.
 *
 * ## Why the row set is a function rather than a composable's own body
 *
 **`:app` has no Compose UI testing — it has been ruled out twice — so nothing in this project can ask
 * "what does the screen draw".** What it *can* do is refuse to put the answer in the composable:
 * [settingsRowsFor] is a plain function of the five settings, it holds every string the screen shows
 * and every flag that decides whether a control responds, and `SettingsScreen` below does nothing but
 * put a control where a row says one goes. **`SettingsRowsTest` therefore holds the row set without a
 * composition, and what it cannot hold is written down in `SettingsScreen`'s KDoc as a separate kind of
 * claim rather than passed off as the first.**
 *
 * **A row is a label, a control and nothing else**, and the type carries exactly those three plus the
 * steps — so a row cannot grow a summary line, a footnote or a second control without this file
 * changing, which is what stops the screen growing one.
 *
 * **Nothing here imports Compose**, deliberately and not for tidiness: a row model that could reach a
 * composable could be changed by a change to the screen's layout, and the tests would then be asserting
 * the screen's own output back at itself.
 */
internal enum class SettingId {
    /** Dark or light. The design system owns the control; this row names the value. */
    THEME,

    /** Which accent duo the whole app is tinted with. Beside [THEME], because the two are read together. */
    ACCENT,

    /** Degrees or radians — the one setting that is also a key on the calculator. */
    ANGLE_MODE,

    /** A tick on every key press. */
    HAPTICS,

    /** A count of significant digits, stepped one at a time. */
    PRECISION,

    /** Whether to trim at all. */
    EXACT_MODE,
}

/**
 * One pressable step of a row, and only the precision row has any.
 *
 * **[target] is an absolute value and not a delta**, because a target is what the control will *write*
 * and a delta is only how it got there: a control computing `precision + 2` and one computing
 * `precision - 1` both move by one from any given digit count, and only the second is what a user means
 * by one.
 *
 * **[enabled] is false only at the ends of the engine's range, and that is a real case rather than a
 * contrived one**: `AppSettings.init` refuses a precision outside `1..MAX_DISPLAY_DIGITS`, so one
 * digit is a value a user can hold and cannot go below. **A step that stayed live at the floor would
 * write an `AppSettings` its own constructor throws on**, which is a crash on the press rather than a
 * control that declines — and a control that declines is what §4.10's "disabled must look disabled and
 * not respond" is actually asking for.
 */
internal data class SettingsStep(
    /** The glyph drawn on the button. */
    val label: String,
    /**
     * The control's accessible name, and it is the *action* per §4.10 — a screen reader user has the
     * name and not the glyph, so a step named "significant digits" would say what it is rather than
     * what pressing it does.
     */
    val name: String,
    /** The precision this step writes. Always within `1..MAX_DISPLAY_DIGITS`. */
    val target: Int,
    /** Whether this step responds. False at a bound, and the screen must also *look* disabled. */
    val enabled: Boolean,
)

/**
 * Which kind of control a row's setting is changed with, and it is a property of the *setting* rather
 * than of the screen that draws it.
 *
 * **Three kinds and no fourth, and the reason they are named rather than left to the composable is
 * that the screen needs one of them before it draws anything.** A switch row is the only one whose
 * *row* is the touch target, because a row of text with a switch at the end of it is a row of
 * hard-to-hit text — and that has to be known when the row's `Modifier` is built, which is before any
 * `when` over the concrete controls. **A boolean on [SettingsRow] would have said the same thing and
 * would have had nowhere to be exhaustive**: `SettingsRowsTest` reads all three of these against all
 * five rows, so a sixth row arriving without a control is a red test rather than an empty space.
 */
internal enum class SettingsControl {
    /** A two-state row whose whole row toggles: haptics and exact mode. */
    SWITCH,

    /** A button that moves between the two values of a setting: theme and angle mode. */
    CHOICE,

    /** Two buttons that move a numeric setting: precision. */
    STEPPER,

    /** One swatch per value of a setting: the accent duo. Each swatch is its own touch target. */
    SWATCHES,
}

/**
 * One setting, as the screen shows it: a label, the value as drawn, and the control that changes it.
 *
 * **[value] is the setting and never the name of the control**, which is §4.6's rule and a usability
 * one: a control captioned with its own name cannot be read without pressing it, and pressing it
 * changes it. So the angle row reads "Degrees" rather than "DEG/RAD", and the precision row reads a
 * count of digits rather than the word "precision".
 *
 * **[steps] is empty for four of the five rows**, and `SettingsRowsTest` asserts that emptiness rather
 * than leaving it to review: a second row with two buttons in it is a row that has become something
 * else, and this is the cheap place to notice.
 */
internal data class SettingsRow(
    val id: SettingId,
    /** The row's name, drawn at the start of it and read by a screen reader. */
    val label: String,
    /** The current value as drawn — the thing the setting is *on*, not what it is called. */
    val value: String,
    /** How this setting is changed. See [SettingsControl]. */
    val control: SettingsControl,
    /** Zero or two, and never one. See [SettingsStep]. */
    val steps: List<SettingsStep> = emptyList(),
)

/**
 * The switch a switch-row's setting is in, and it throws for the other three.
 *
 **Symmetric with [withSwitch], and the pair is two exhaustive `when`s over [SettingId] rather than one
 * function with a boolean parameter.** A single `set(id, value: Boolean)` could only write haptics and
 * exact mode, and precision is an `Int` and the other two are enums — so the "which field does this row
 * mean" question would have been answered in three places, which is one more than the number that can
 * be wrong.
 *
 **The `else` throws rather than returning a default, for the reason [SettingsRow]'s control is
 exhaustive:** a row that reached here without a switch would be a row whose control state nothing draws.
 The message names the row so the failure is not a blank line in a list.
 */
internal fun AppSettings.switchOn(id: SettingId): Boolean = when (id) {
    SettingId.HAPTICS -> hapticsEnabled
    SettingId.EXACT_MODE -> exactMode
    SettingId.THEME, SettingId.ACCENT, SettingId.ANGLE_MODE, SettingId.PRECISION ->
        error("row $id has no switch; SettingsRowsTest holds which rows do.")
}

/**
 * The change a switch row writes, and the write half of [switchOn].
 *
 **A transform and not a value, for the reason `SettingsWriter` gives**: `SettingsStore.update` is a
 read-modify-write, so a whole `AppSettings` here would put the four stale fields back into the file
 and undo whatever another screen had changed since.
 */
internal fun AppSettings.withSwitch(id: SettingId, on: Boolean): AppSettings = when (id) {
    SettingId.HAPTICS -> copy(hapticsEnabled = on)
    SettingId.EXACT_MODE -> copy(exactMode = on)
    SettingId.THEME, SettingId.ACCENT, SettingId.ANGLE_MODE, SettingId.PRECISION ->
        error("row $id has no switch; SettingsRowsTest holds which rows do.")
}

/**
 * The other value of a two-value setting, which is what a [SettingsControl.CHOICE] button writes.
 *
 **A function per enum rather than one `when (id)` in the composable, because the two directions are
 * separate facts and either can be got backwards on its own** — a button that reads the state and
 * writes it back unchanged is a control that looks right and does nothing. `settingsRowsFor` holds the
 * read direction, as the row's `value`.
 */
internal fun ThemeMode.other(): ThemeMode = if (this == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK

/** See [other]. */
internal fun AngleMode.other(): AngleMode = if (this == AngleMode.DEGREES) AngleMode.RADIANS else AngleMode.DEGREES

/**
 * The five rows the screen draws, in the order it draws them, and every string in them.
 *
 * **[AppSettings] in, a list of rows out, and nothing else.** The order is the screen's, the labels are
 * this project's, and the values are the settings' own — so a question about the screen's content has
 * an answer that is a value rather than a rendering, which is the whole of what `SettingsRowsTest` uses.
 *
 * **The five and only the five, because §3.7 names five.** A sixth row would be a setting the plan does
 * not have, and the one candidate that has been argued for — persisting the keypad mode alongside the
 * unit — is a *history* column in §3.7's Room table and not a setting, which `MainActivity`'s KDoc
 * records where the route is decided.
 *
 * **Precision is worded as "significant digits" and never as "decimal places"**, because it is
 * significant digits: trimming `1/3` to two decimal places gives `0.33` while trimming `1234567.5` to two
 * significant digits gives `1,200,000`, and only the second is what the word means to someone setting
 * it. `NumberFormatter`'s own KDoc makes the same distinction for the same reason.
 */
internal fun settingsRowsFor(settings: AppSettings): List<SettingsRow> = listOf(
    SettingsRow(
        id = SettingId.THEME,
        label = "Theme",
        value = if (settings.themeMode == ThemeMode.DARK) "Dark" else "Light",
        control = SettingsControl.CHOICE,
    ),
    SettingsRow(
        id = SettingId.ACCENT,
        label = "Accent",
        // **The duo's own name, read from the enum rather than spelled here**, so a fifth duo
        // arriving tomorrow names itself in its own entry and this row cannot disagree with the
        // picker beside it.
        value = settings.accentDuo.label,
        control = SettingsControl.SWATCHES,
    ),
    SettingsRow(
        id = SettingId.ANGLE_MODE,
        label = "Angle mode",
        // **Spelled out rather than abbreviated to the key's own `DEG`/`RAD`.** The screen's control
        // carries those two captions and announces "switch to radians"; the row beside it is the place
        // the unit is *named*, and a row reading "DEG" next to a button reading "DEG" would be two
        // controls claiming the same name.
        value = if (settings.angleMode == AngleMode.DEGREES) "Degrees" else "Radians",
        control = SettingsControl.CHOICE,
    ),
    SettingsRow(
        id = SettingId.HAPTICS,
        label = "Haptics",
        value = if (settings.hapticsEnabled) "On" else "Off",
        control = SettingsControl.SWITCH,
    ),
    SettingsRow(
        id = SettingId.PRECISION,
        label = "Precision",
        value = "${settings.precision} significant digits",
        control = SettingsControl.STEPPER,
        steps = precisionSteps(settings.precision),
    ),
    SettingsRow(
        id = SettingId.EXACT_MODE,
        label = "Exact mode",
        value = if (settings.exactMode) "On" else "Off",
        control = SettingsControl.SWITCH,
    ),
)

/**
 * The precision row's two steps, and the bound arithmetic is the whole of this function.
 *
 * **[enabled] is `digits > 1` and `digits < MAX_DISPLAY_DIGITS`, and both bounds are read from
 * [NumberFormatter]** rather than written here — that figure *is* `ENGINE_CONTEXT.precision`, so the most
 * digits the arithmetic trusts and the most the display may be asked for are one number, and a second
 * copy of fifteen in this file would be where the two stopped agreeing.
 *
 **Both [SettingsStep.target]s are clamped into the range as well as flagged**, and that is the second
 * half of the same rule: **a disabled step still carries the value a press would have written**, so
 * leaving it outside `1..MAX_DISPLAY_DIGITS` would put a claim in the row that `AppSettings.init`
 * refuses. The clamp makes the degenerate target the value already held, which means the *screen* no
 * longer has to be trusted not to press it.
 *
 * **[the two steps are built by one expression rather than two literals]**, so the pair cannot come out
 * in one order for one digit and the other order for another: `SettingsRowsTest` indexes them
 * positionally, and a swapped pair at either end would leave every other assertion in the file passing.
 */
private fun precisionSteps(digits: Int): List<SettingsStep> = listOf(
    SettingsStep(
        label = "−",
        name = "One fewer significant digit",
        // **Clamped rather than left as `digits - 1`, and the clamp is the point of this test being
        // able to fail.** At the floor of the range `digits - 1` is *zero* — a value
        // `AppSettings.init` refuses, and one that would crash the store's own projection the moment a
        // control wrote it. **A disabled step's target is still a claim the row makes about what the
        // control would write, and the honest one at a bound is the value the setting already holds.**
        // So the target degenerates to the current digits and pressing the button that is disabled
        // would write what is already there — a no-op the user can see rather than a crash.
        target = (digits - 1).coerceAtLeast(MINIMUM_PRECISION),
        enabled = digits > MINIMUM_PRECISION,
    ),
    SettingsStep(
        label = "+",
        name = "One more significant digit",
        // **The same clamp at the ceiling, and `SettingsRowsTest` caught its absence** — which is the
        // argument for the assertion existing rather than the KDoc: an unbounded `digits + 1` names
        // sixteen on a fifteen-digit engine, and a row that claims it can be reached is a row whose
        // guard is one removed line away from writing an `AppSettings` its own constructor throws on.
        target = (digits + 1).coerceAtMost(NumberFormatter.MAX_DISPLAY_DIGITS),
        enabled = digits < NumberFormatter.MAX_DISPLAY_DIGITS,
    ),
)

/**
 * The floor of the engine's range, named once so that the clamp and the flag cannot disagree.
 *
 **A `private const val` rather than a literal at both uses**, because `digits > 1` and
 * `coerceAtLeast(1)` are the same statement about the same bound, and a pair of them is a pair that can
 * differ. **`NumberFormatter.MAX_DISPLAY_DIGITS` is the ceiling and is read, not written** — that
 * figure is `ENGINE_CONTEXT.precision`, so writing fifteen here would be a second copy of a number
 * that exists precisely so there is only one.
 */
private const val MINIMUM_PRECISION = 1
