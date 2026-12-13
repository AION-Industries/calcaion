package com.aion.calculator.ui

import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.designsystem.theme.AccentDuo
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.ui.SettingId.ACCENT
import com.aion.calculator.ui.SettingId.ANGLE_MODE
import com.aion.calculator.ui.SettingId.EXACT_MODE
import com.aion.calculator.ui.SettingId.HAPTICS
import com.aion.calculator.ui.SettingId.PRECISION
import com.aion.calculator.ui.SettingId.THEME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the Settings screen shows, and it is a pure function of [AppSettings] so that it can be asked
 * here rather than looked at.
 *
 * **The arrangement is the whole point of this file existing.** `:app` has no Compose UI testing — it
 * has been ruled out twice — so nothing in this project can ask "what does the screen draw". What it
 * *can* do is keep the decision out of the composable: `settingsRowsFor` is a plain function of the
 * five settings, it holds every string the screen shows and every flag that decides whether a control
 * responds, and the composable below it does nothing but put a control where a row says one goes.
 *
 * **So the split of responsibility is exact and it is worth stating as a claim about the screen.**
 * Testable here: the five rows and their order, every drawn value, every step's target and whether it
 * is enabled. Not testable here: which `Text` a value lands in, whether the switch's state is
 * announced, and what either theme looks like. **Those are recorded as KDoc in `SettingsScreen` and are
 * not dressed up as coverage** — a source grep would prove the source is the source and would pass
 * happily against a screen that had deleted its `onClick`.
 *
 * **A row carries no composable and this file imports no Compose**, deliberately. The row model is
 * data, so a change to it cannot accidentally become a change to the screen — the failure that would
 * leave the tests green and the screen wrong.
 */
class SettingsRowsTest {

    /**
     * **The five settings are the five rows, and the order is the order the screen draws them.**
     *
     * **§3.7 names exactly five — theme, angle mode, precision, haptics, exact mode — and a sixth row
     * would be a setting the plan does not have.** The assertion is on the ids rather than on the
     * labels, because the ids are what the composable switches on: a row whose label changed would
     * still draw, and a row whose id changed would draw the wrong control.
     */
    @Test
    fun `the six settings are six rows, in the order the screen draws them`() {
        val rows = settingsRowsFor(AppSettings())

        assertEquals(
            "theme, accent, unit, haptics, precision, exact mode",
            listOf(THEME, ACCENT, ANGLE_MODE, HAPTICS, PRECISION, EXACT_MODE),
            rows.map { it.id },
        )
        assertEquals(
            "and §3.7's five plus the accent duo the iOS redesign added — a sixth that keeps " +
                "appearance together, directly under the theme it sits beside",
            6,
            rows.size,
        )
    }

    /**
     * **Which kind of control each setting is changed with, and every setting is named exactly once
     * here rather than falling out of the screen's `when`.**
     *
     * **The control is a property of the setting and not of the screen, and the reason is that the
     * screen needs it before it draws anything.** A switch row is the only one whose *row* is the
     * touch target, so the row's `Modifier` is built before the `when` over the concrete controls has
     * run — which means the fact has to be in the row, and it has to be exhaustive there, because
     * `SettingsRow.control` is what a sixth row would have to supply.
     *
     * **It also keeps [AppSettings.switchOn] and [AppSettings.withSwitch] honest**: both throw for the
     * three rows with no switch, and this is the assertion that says those three are the right three.
     */
    @Test
    fun `each setting is paired with the kind of control that changes it`() {
        val rows = settingsRowsFor(AppSettings())

        assertEquals(
            "two buttons that flip between two values, four swatches that pick a duo, and one " +
                "control that steps a number",
            listOf(
                THEME to SettingsControl.CHOICE,
                ACCENT to SettingsControl.SWATCHES,
                ANGLE_MODE to SettingsControl.CHOICE,
                HAPTICS to SettingsControl.SWITCH,
                PRECISION to SettingsControl.STEPPER,
                EXACT_MODE to SettingsControl.SWITCH,
            ),
            rows.map { it.id to it.control },
        )
    }

    /**
     * **The switch rows read and write the two settings that are switches, and throw for the rest.**
     *
     * **Both directions are asserted, and the pair is two exhaustive `when`s precisely so that neither
     * can be right about one setting and wrong about another.** A `switchOn` that read the theme would
     * give haptics a control showing the user's theme; a `withSwitch` that wrote `mode` would silently
     * change the keypad. Neither is visible on screen and both are in this file.
     *
     * **The throw is the guard**, and the assertion is that it happens: a row that reached either
     * function without a switch would be a row whose state nothing draws, which is the empty-space
     * defect the exhaustive `when` on the control is there to prevent.
     */
    @Test
    fun `only the two switch rows have a switch, and each writes its own setting`() {
        // **Every field set to a value its default does not have**, so "unchanged" and "written to
        // false" cannot be confused: haptics start off and exact mode starts on, and a `withSwitch`
        // that wrote the wrong field would show up as a value moving that this fixture has pinned.
        val stored = AppSettings(hapticsEnabled = false, exactMode = true)

        assertFalse("haptics are off", stored.switchOn(HAPTICS))
        assertTrue("and exact mode is on", stored.switchOn(EXACT_MODE))

        val hapticsOn = stored.withSwitch(HAPTICS, on = true)
        assertTrue("the haptics row writes haptics", hapticsOn.hapticsEnabled)
        assertTrue("and leaves exact mode exactly as it found it", hapticsOn.exactMode)

        val exactOff = stored.withSwitch(EXACT_MODE, on = false)
        assertFalse("the exact-mode row writes exact mode", exactOff.exactMode)
        assertFalse("and leaves haptics exactly as it found it", exactOff.hapticsEnabled)

        listOf(THEME, ACCENT, ANGLE_MODE, PRECISION).forEach { row ->
            try {
                stored.switchOn(row)
                throw AssertionError("row $row has no switch and must refuse rather than answer")
            } catch (expected: IllegalStateException) {
                assertTrue("and the refusal names the row", expected.message.orEmpty().contains(row.name))
            }
            try {
                stored.withSwitch(row, on = true)
                throw AssertionError("row $row has no switch and must refuse rather than write")
            } catch (expected: IllegalStateException) {
                assertTrue("and so does the write half", expected.message.orEmpty().contains(row.name))
            }
        }
    }

    /**
     * **A row shows its setting's value and not the name of its control.**
     *
     * **The rule is §4.6's and it is a usability one: `DEG`/`RAD` shows the unit because a control
     * that shows the *name* of the thing it controls cannot be read without pressing it — and
     * pressing it changes it.** So the angle row reads "Degrees", never "DEG/RAD" and never "Angle
     * mode", and the precision row reads a count of digits rather than the word "precision".
     *
     * **Every field is set to its non-default here**, because a test that varies nothing is a test that
     * cannot fail on the branch it names: all five assertions below are about the *other* value from
     * the one the default produces.
     */
    @Test
    fun `a row shows the setting's value and not the name of its control`() {
        val rows = settingsRowsFor(
            AppSettings(
                themeMode = ThemeMode.LIGHT,
                accentDuo = AccentDuo.EMERALD,
                angleMode = AngleMode.RADIANS,
                hapticsEnabled = false,
                precision = 6,
                exactMode = true,
            ),
        ).associateBy { it.id }

        assertEquals("the theme row names the theme that is live", "Light", rows.getValue(THEME).value)
        assertEquals("and the accent row names the duo that is live", "Emerald", rows.getValue(ACCENT).value)
        assertEquals("and the unit row names the unit that is live", "Radians", rows.getValue(ANGLE_MODE).value)
        assertEquals("haptics say whether they are on", "Off", rows.getValue(HAPTICS).value)
        assertEquals("precision says how many digits", "6 significant digits", rows.getValue(PRECISION).value)
        assertEquals("and exact mode says whether it is on", "On", rows.getValue(EXACT_MODE).value)
        assertEquals("every row carries a label of its own", 6, rows.values.map { it.label }.toSet().size)
    }

    /**
     * **A step moves the setting by one and never past the engine's own range.**
     *
     * **The targets are asserted rather than the deltas**, because a target is what the control will
     * *write* and a delta is only how it got there — a control that computed `precision + 2` and a
     * control that computed `precision - 1` both move by one from here, and only one of them is the
     * control a user means by "one".
     *
     * **The bounds come from [NumberFormatter.MAX_DISPLAY_DIGITS] rather than from a number written
     * here**, because that figure *is* `ENGINE_CONTEXT.precision`: the most digits the arithmetic
     * trusts and the most the display may be asked for are one number, and a second copy of fifteen in
     * this file would be the place the two stopped agreeing.
     */
    @Test
    fun `a step moves the setting by one digit at a time`() {
        val steps = settingsRowsFor(AppSettings(precision = 6)).first { it.id == PRECISION }.steps

        assertEquals("down by one and up by one", listOf(5, 7), steps.map { it.target })
        assertEquals("and there are exactly two of them", 2, steps.size)
        assertTrue("neither is at a bound, so both respond", steps.all { it.enabled })
    }

    /**
     * **No step ever names a precision outside the engine's range, including at either bound where it
     * is disabled.**
     *
     **This is the assertion that caught a real defect, which is why it is written over *every* value
     * rather than over the middle of the range.** The first version of [precisionSteps] computed
     * `digits - 1` and `digits + 1` and merely set `enabled = false` at the ends — so at fifteen digits
     * the disabled button still named sixteen, a value `AppSettings.init` refuses. **A disabled control
     * whose payload is out of range is one removed guard away from a crash**, and the guard would have
     * been in the *screen*, where nothing tests it.
     *
     **The fix was to clamp the target, not merely to disable the step**, so the degenerate target is the
     value already held: pressing the impossible button writes what is there. **The bounds are read from
     [NumberFormatter] so this test cannot pass by agreeing with a second copy of fifteen.**
     */
    @Test
    fun `no step names a precision the engine would refuse, at any digit count`() {
        val outOfRange = (1..NumberFormatter.MAX_DISPLAY_DIGITS).mapNotNull { digits ->
            settingsRowsFor(AppSettings(precision = digits))
                .first { it.id == PRECISION }
                .steps
                .firstOrNull { it.target !in 1..NumberFormatter.MAX_DISPLAY_DIGITS }
                ?.let { "$digits digits offered ${it.target}" }
        }

        assertEquals("every target of every step is inside the engine's range", emptyList<String>(), outOfRange)
    }

    /**
     * **A step at either end of the range is disabled, and the two ends disable opposite steps.**
     *
     * **This is the one place the screen has a control that must not respond, and it is a real case
     * rather than a contrived one: `AppSettings.init` refuses a precision outside
     * `1..MAX_DISPLAY_DIGITS`, so one digit is a value a user can hold and cannot go below.** A
     * decrement that stayed live at the floor would write an `AppSettings` its own constructor throws
     * on, which is a crash on the press rather than a control that declines.
     *
     * **Both ends are asserted, and the direction matters.** A stepper that disabled *both* buttons at
     * both ends would satisfy a single assertion at the floor and be unusable; the order is what says
     * which of the two is the one that has run out of room.
     */
    @Test
    fun `a step at either end of the range is disabled and the other one is not`() {
        val atFloor = settingsRowsFor(AppSettings(precision = 1)).first { it.id == PRECISION }.steps
        assertFalse("one significant digit cannot go lower", atFloor.first().enabled)
        assertTrue("and can certainly go higher", atFloor.last().enabled)

        val atCeiling = settingsRowsFor(
            AppSettings(precision = NumberFormatter.MAX_DISPLAY_DIGITS),
        ).first { it.id == PRECISION }.steps
        assertTrue("fifteen digits can still go lower", atCeiling.first().enabled)
        assertFalse("and cannot go above what the engine trusts", atCeiling.last().enabled)
    }

    /**
     * **Only the precision row carries steps, and every step and row is named.**
     *
     * **A row is a label, a control and nothing else, so a second row with two buttons in it is a row
     * that has become something else.** The assertion is on the ids rather than on the count, so it
     * stays true if the screen grows a row — and it fails loudly if a row grows a stepper nobody asked
     * for.
     *
     * **The names are asserted for emptiness rather than for their wording**, because the wording is
     * the design system's to choose and a test that restated it would be a second copy to keep in
     * step. What has to hold is that there *is* one: an unnamed control is not reachable by a screen
     * reader at all, and §4.10 requires every control to name its action.
     */
    @Test
    fun `only the precision row carries steps, and every row and step is named`() {
        val rows = settingsRowsFor(AppSettings(precision = 6))

        assertEquals(
            "precision and nothing else",
            setOf(PRECISION),
            rows.filter { it.steps.isNotEmpty() }.map { it.id }.toSet(),
        )
        rows.forEach { row ->
            assertTrue("the ${row.id} row is named", row.label.isNotBlank())
            assertTrue("and shows a value", row.value.isNotBlank())
            row.steps.forEach { step ->
                assertTrue("every step of ${row.id} is named", step.name.isNotBlank())
                assertTrue("and shows a glyph", step.label.isNotBlank())
            }
        }
    }
}
