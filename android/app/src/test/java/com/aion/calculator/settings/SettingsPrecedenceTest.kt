package com.aion.calculator.settings

import androidx.datastore.preferences.core.emptyPreferences
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.designsystem.theme.ThemeMode
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two tiers, which one wins, and the first frame.
 *
 * ## What these tests reach, and the one thing they cannot
 *
 * **Everything here is a pure function of two values, which is the whole reason the decisions were put
 * where they are.** [initialState] merges the rotation tier with the restart tier; [frameFor] decides
 * what a frame may draw before the settings have been read.
 *
 * **What cannot be reached from a JVM suite is "what the screen drew".** `CalculatorScreen`'s own KDoc
 * records why — Compose UI testing is ruled out twice in this project — and the same reasoning applies
 * here. **So the last test is a claim about the sequence of decisions, not about a rendered frame**, and
 * it says so in its own KDoc. It goes red if the gate is removed, if the merge reads the angle off the
 * handle, or if either tier grows a fourth place to disagree about.
 */
class SettingsPrecedenceTest {

    /**
     * **The ruling, in one state: settings win where they overlap, and the work in progress survives
     * everywhere else.**
     *
     * **The fixture has every field of both tiers non-default, and the two tiers disagree about the
     * angle** — which is the only shape in which "which wins" is a question at all. **The angle is the
     * only field that appears in both**, so the first assertion is the ruling and the other four are its
     * other half: `expression`, `cursor`, `result` and `mode` live only in the handle, and a merge that
     * let the settings tier overwrite the whole state would delete a half-typed line, move the caret and
     * take away the answer the user was reading.
     *
     * **Why settings win, in one sentence: a rotation is not a request to change a preference.** A
     * deliberate choice must not be undone by the user turning their phone, and the handle's copy is not
     * a preference — it is what was true when the process was last saved, which the restart tier knows
     * and the rotation tier does not.
     *
     * **And the assertion this test lost in one-keypad Task 6, because the brief asked for it to be
     * reported rather than absorbed.** It used to read `assertTrue("nor the shift they were holding",
     * state.secondActive)` over a fixture that latched the shift, and `RotationTier` carried a
     * `secondActive` field for exactly that. **Both went with the field**: the latch is `KeyGridPopup`'s
     * now, so there is nothing for the rotation tier to hold and nothing for the merged state to answer.
     * **The loss is real and it is small** — the merge still keeps every field both tiers agree about,
     * and the field that left was never one the *settings* tier could have overwritten, so the ruling this
     * test exists to pin is untouched. `RotationTier`'s KDoc is where the whole of that is recorded.
     */
    @Test
    fun `settings win over the restored handle, and the work in progress survives`() {
        val rotation = RotationTier(
            expression = "142+",
            cursor = 2,
            result = "14",
            mode = CalculatorMode.SCIENTIFIC,
            angleMode = AngleMode.DEGREES,
        )
        val stored = AppSettings(
            themeMode = ThemeMode.LIGHT,
            angleMode = AngleMode.RADIANS,
            precision = 6,
            hapticsEnabled = false,
            exactMode = true,
        )

        val state = initialState(rotation, stored)

        assertEquals("the deliberate unit wins over the restored one", AngleMode.RADIANS, state.angleMode)
        assertEquals("the line is work in progress, not a preference", "142+", state.expression)
        assertEquals("and the caret is part of the line", 2, state.cursor)
        assertEquals("and the answer they were reading is not a preference either", "14", state.result)
        assertEquals("nor is the keypad they chose", CalculatorMode.SCIENTIFIC, state.mode)
        assertNull("and no error is restored over a line they may not have got wrong", state.error)
    }

    /**
     * The control: two tiers that agree produce the ordinary default state, so the test above is
     * asserting a *disagreement* being resolved rather than a state that happens to be the default.
     *
     * **Without this, a merge that ignored both tiers and returned `CalculatorUiState()` would pass
     * every default-settings assertion in this file** — the same reason the fresh calculator case sits
     * in `CalculatorViewModelTest`.
     */
    @Test
    fun `two tiers that agree produce the ordinary default state`() {
        assertEquals(CalculatorUiState(), initialState(RotationTier(), AppSettings()))
    }

    /**
     * A rotation carrying the *same* unit as the settings, which is the common case and the one a merge
     * that acted unconditionally would get subtly wrong.
     *
     * **A merge that reduced `SetAngleMode` on every construction would be correct and worse than
     * useless**: the reduction recomputes the preview, so it clears a `RESULT_TOO_WIDE` error the user
     * was reading, for a unit they never changed. **This asserts the state rather than the absence of a
     * reduction**, which is the part that is observable here — and the difference it protects is
     * `CalculatorCore`'s own, since `SetAngleMode` is one of the four arms that recompute.
     */
    @Test
    fun `a rotation that agrees with the settings leaves the state untouched`() {
        val rotation = RotationTier(expression = "5", cursor = 1, result = "5", angleMode = AngleMode.RADIANS)

        assertEquals(
            CalculatorUiState(expression = "5", cursor = 1, result = "5", angleMode = AngleMode.RADIANS),
            initialState(rotation, AppSettings(angleMode = AngleMode.RADIANS)),
        )
    }

    /**
     * **The restored handle's unit is read, and then deliberately overwritten — and both halves of that
     * are here rather than in prose.**
     *
     * **It is read**, because the tier exists and a reader who finds `angleMode` in two places has to be
     * able to say which one the screen uses: `CalculatorViewModel`'s rotation-tier reader builds a
     * [RotationTier] from the handle, and **it is then overwritten** by [initialState].
     *
     * **The break is a merge that preferred the handle**, and it is the one this file's first test
     * exists to prevent: a user who chose radians, rotated and came back would find a degrees calculator
     * with their line intact — two symptoms that look like two bugs and are one.
     */
    @Test
    fun `the restored unit is read and then deliberately overwritten`() {
        assertEquals(
            "degrees restored against degrees stored",
            AngleMode.DEGREES,
            initialState(RotationTier(angleMode = AngleMode.DEGREES), AppSettings()).angleMode,
        )
        assertEquals(
            "radians restored against degrees stored still reads as the stored degrees",
            AngleMode.DEGREES,
            initialState(RotationTier(angleMode = AngleMode.RADIANS), AppSettings()).angleMode,
        )
        assertEquals(
            "and degrees restored against radians stored reads as the stored radians",
            AngleMode.RADIANS,
            initialState(RotationTier(angleMode = AngleMode.DEGREES), AppSettings(angleMode = AngleMode.RADIANS)).angleMode,
        )
    }

    /**
     * **Haptics default to on, and the reason is behavioural rather than aesthetic.**
     *
     * **The current behaviour fires a tick on every key press with no toggle**, so on is the value a user
     * who has never opened Settings already has. A default of `false` would be a silent loss: nothing
     * would say haptics were taken away, the calculator would simply be quieter than it was, and the only
     * way to get them back would be to find a Settings screen that does not exist yet.
     *
     * **Both ways of asking are asserted** — the value and what an empty file produces — because the
     * second is the one a first launch actually takes.
     */
    @Test
    fun `haptics are on by default, because they were on before settings existed`() {
        assertTrue("the value the app has always used", AppSettings().hapticsEnabled)
        assertTrue("and the value a file with nothing in it produces", settingsFrom(emptyPreferences()).hapticsEnabled)
    }

    /**
     * **Precision and exact mode reach the formatter as the two arguments it takes, and this is the test
     * that says the two types fit together.**
     *
     * **Nothing in `:app` passes these to the formatter yet, and that is deliberate.** §3.7's two
     * settings have no control to be changed from until the Settings screen Part C builds, and a call
     * site invented now would be a seam that looks wired and carries nothing. **So what this asserts is
     * what can be asserted now** — that an [AppSettings] read out of the store is acceptable to
     * [NumberFormatter] at its defaults, and that a non-default pair reaches it as the formatter
     * documents them.
     *
     * **The second assertion is the load-bearing one**, because it is the shape a future call site gets
     * wrong: honouring the digit count when exact mode is set produces a string that has been trimmed,
     * which reads as a formatter bug rather than a caller's.
     */
    @Test
    fun `a settings pair is acceptable to the formatter, and exact mode overrides the digit count`() {
        val pi = BigDecimal("3.14159265358979323846264338327950288")
        val defaults = AppSettings()
        val exact = AppSettings(precision = 1, exactMode = true)

        assertEquals(
            "the defaults print the published fifteen digits",
            "3.14159265358979",
            NumberFormatter.format(pi, defaults.precision, defaults.exactMode),
        )
        assertEquals(
            "exact mode prints all thirty five, whatever the digit count says",
            "3.14159265358979323846264338327950288",
            NumberFormatter.format(pi, exact.precision, exact.exactMode),
        )
    }

    /**
     * **The first frame: nothing is drawn until the settings have been read, and no frame of a launch
     * where they arrive late names the restored unit.**
     *
     * **This is ruling 3 and it is a claim about a sequence rather than about one frame.** The gate
     * exists because `EvalContext.angleMode` is a mutable field with exactly one writer, and
     * `CalculatorCore.evaluate` re-asserts the state's unit on *every* recomputation — so a settings value
     * arriving after the calculator is on screen does not merely paint a label, it **changes the value
     * the next preview computes**, and a screen that drew `DEG` first has shown the user the wrong unit
     * for a number.
     *
     * **The launch modelled is the awkward one on purpose: the handle says degrees, the file says
     * radians, and the file is read second.** The assertion is a *set* rather than a per-frame equality,
     * so it catches any frame in the launch that named a unit the user had not chosen — including one
     * from a gate that was removed, which would put `DEGREES` into the set.
     *
     * **What this is not: a rendered frame.** "The screen drew the wrong unit" needs Compose UI testing,
     * which this project has ruled out twice, so this says what can be said here — that no *decision* in
     * the launch names the restored unit — and `CalculatorScreen`'s KDoc records the rest as the first
     * item of the first task that can afford Compose UI testing. **A source grep would prove the source
     * is the source and would not notice a gate removed from the composable.**
     */
    @Test
    fun `no frame of a launch where the settings arrive late names the restored unit`() {
        val rotation = RotationTier(expression = "sin(30", cursor = 6, angleMode = AngleMode.DEGREES)
        val stored = AppSettings(angleMode = AngleMode.RADIANS)

        val beforeRead = frameFor(null)
        val afterRead = frameFor(stored)

        assertEquals(
            "and the frame before the read is the wait, not a calculator in the wrong unit",
            ScreenFrame.Waiting,
            beforeRead,
        )
        assertEquals(
            "and the first drawn frame is the calculator, already in the stored unit",
            ScreenFrame.Ready(stored),
            afterRead,
        )
        assertEquals(
            "the units drawn across the whole launch are exactly the one the user chose",
            setOf(AngleMode.RADIANS),
            listOf(beforeRead, afterRead).filterIsInstance<ScreenFrame.Ready>()
                .map { it.settings.angleMode }.toSet(),
        )
        assertEquals(
            "and the line the user was working on is intact once the unit is right",
            "sin(30",
            initialState(rotation, stored).expression,
        )
    }
}
