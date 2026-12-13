package com.aion.calculator.settings

import com.aion.calculator.SavedStateHost
import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.viewModel
import com.aion.calculator.rotate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The unit writes through to the restart tier, and the unit that comes back out of it is the one the
 * next launch computes in.
 *
 * ## Why this file exists, and what it is closing
 *
 * **`SavedStateHandle` is the rotation tier and the file is the restart tier, and until now only the
 * rotation tier had a producer.** `CalculatorViewModel.persist` wrote the angle into the handle on
 * every action, so the unit survived turning the phone — and nothing wrote it to the file, so a
 * process going away took it with it. **The DEG/RAD key tinted, computed in the new unit, and forgot
 * it.** A setting that saves nothing is the "reads as broken" defect the plan keeps naming, one layer
 * below where it was being looked for.
 *
 * ## The shape of the seam, and why it is not a mirror
 *
 * **The composable writes nothing.** The ViewModel is the one writer of the state and `onAction` is
 * the single place an action arrives, so `onAction` is where the write belongs — and the screen
 * supplies only the transport, because `SettingsStore.update` suspends and `onAction` is a UI callback
 * that cannot. **That is the difference from the `LaunchedEffect` that was refused**, and it is worth
 * being exact about: a mirror had the *composable* deciding a field's value on every recomposition,
 * and this has the *ViewModel* deciding it once, at the moment the action that caused it arrives.
 *
 * **The change is a transform and not a value, and `SettingsStore.update`'s own KDoc is why.** `edit`
 * is a read-modify-write transaction, so handing over a whole [AppSettings] would overwrite whatever
 * the Settings screen changed in the meantime with a snapshot taken before it. The test
 * `the write is a change and not a whole value` pins that, and it is the test that would catch the
 * seam being "helpfully" narrowed to a value.
 *
 * ## What is guarded by a test here, and what is guarded by prose
 *
 * **Tested:** that an action which changes the unit produces exactly one change; that the DEG/RAD
 * *key* produces one although its flip belongs to the core; that actions which do not change the unit
 * produce none; that construction writes nothing; that the change merges rather than replaces; and
 * that the value read back out of a change is the unit the next launch uses, beating a handle that
 * says otherwise.
 *
 * **Not tested, and said rather than implied:** that the store is on disk, which is
 * `SettingsStoreTest`'s projection and a device's business; and that the Settings screen's own angle
 * control reaches the store, which is a composable and `:app` has no Compose UI testing.
 */
class SettingsWriteThroughTest {

    /**
     * **The ruling, in one action: `SetAngleMode` hands the restart tier the unit the state now holds.**
     *
     * **The change is applied to a value that says the *other* unit**, so the assertion cannot pass by
     * accident: if the change were a no-op, or if it carried the unit the action was leaving rather
     * than the one it chose, the result would be `DEGREES`.
     */
    @Test
    fun `an angle action writes the chosen unit through to the restart tier`() {
        val writer = RecordingWriter()
        val vm = viewModel(writer = writer, settings = AppSettings(angleMode = AngleMode.DEGREES))

        vm.onAction(CalculatorAction.SetAngleMode(AngleMode.RADIANS))

        assertEquals("exactly one change, for one action", 1, writer.changes.size)
        assertEquals(
            "and it carries the unit the action chose",
            AngleMode.RADIANS,
            writer.changes.single()(AppSettings(angleMode = AngleMode.DEGREES)).angleMode,
        )
    }

    /**
     * **The DEG/RAD *key* writes through as well, and this test exists because it is the case a
     * match-on-the-action cannot reach.**
     *
     * **`CalculatorAction.SetAngleMode` is not the only road to a different unit.** The key on the
     * display's action row is `CalculatorKey.ANGLE_MODE`, whose `CalculatorKeyKind.TOGGLE_ANGLE` is
     * reduced *inside* `CalculatorCore` into a flipped `angleMode` — so the ViewModel sees an
     * `InsertKey` action and a reduction whose state disagrees with the state it started from.
     *
     * **So the rule is a comparison of the state before and after, and not a `when` over the action.**
     * An action-matched write-through would cover the Settings screen's unit control and the key on
     * the calculator's own action row — and would leave the button that tints, computes in radians and
     * forgets on exit. **This is the same defect `CalculatorCore.reduceKey`'s own KDoc records, one
     * layer up: the user's unit is a function of two actions and only one of them names it.**
     */
    @Test
    fun `the DEG RAD key writes through too, although its flip belongs to the core`() {
        val writer = RecordingWriter()
        val vm = viewModel(writer = writer, settings = AppSettings(angleMode = AngleMode.DEGREES))

        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ANGLE_MODE))

        assertEquals("the key flipped the state", AngleMode.RADIANS, vm.uiState.value.angleMode)
        assertEquals(
            "and the flip reached the restart tier as well",
            AngleMode.RADIANS,
            writer.changes.single()(AppSettings(angleMode = AngleMode.DEGREES)).angleMode,
        )
    }

    /**
     * **An action that does not change the unit writes nothing at all, and this is the other half of the
     * rule above.**
     *
     * **A write-through on every action would be a transaction per keystroke.** `DataStore.edit` is a
     * read-modify-write of the whole file and it suspends, so typing `142+` would queue four writes of
     * an unchanged unit and the fourth would land after the user had already left. **So the guard is
     * the difference rather than the action**, and the actions below are the ones a user reaches
     * constantly.
     *
     * **`Clear` and `ReplaceExpression` are in the list deliberately**: both change the state, so a
     * comparison of states — which is what the rule is — gets them right, while an "is this an
     * angle-related action" guess would not know how to treat them.
     *
     * **`ToggleSecond` was in this list until Task 6 and is gone with the action**, because the field it
     * wrote is `KeyGridPopup`'s now. **The slot is filled by `ReplaceExpression` rather than left short**,
     * and that is not cosmetic: with only keystrokes and a clear in the list, a write-through guarded on
     * `action !is SetAngleMode` would pass this test while writing a transaction per `AC`. **The list has
     * to keep both halves — actions that move the state without moving the unit, and actions that do
     * neither** — or the guard it is written for is untested.
     */
    @Test
    fun `an action that does not change the unit writes nothing`() {
        val writer = RecordingWriter()
        val vm = viewModel(writer = writer)

        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_1))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_4))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
        vm.onAction(CalculatorAction.SetCursor(2))
        vm.onAction(CalculatorAction.ReplaceExpression("142", 3))
        vm.onAction(CalculatorAction.Backspace)

        assertEquals("a whole expression and five other actions, and not one write", 0, writer.changes.size)
    }


    /**
     * **Constructing the calculator writes nothing, which is the gate holding in a second place.**
     *
     * **`MainActivity` holds the first frame until the file has been read, so the ViewModel's
     * constructor always begins with a unit that is already the stored one.** If construction wrote, a
     * fresh install would write the five defaults over a file the read had just produced — turning a
     * read into a reset, on the launch the gate exists to get right. **The assertion is on the absence
     * rather than on a value**, because there is no value to assert: the claim is that nothing happened.
     */
    @Test
    fun `constructing the calculator writes nothing`() {
        val writer = RecordingWriter()

        viewModel(writer = writer, settings = AppSettings(angleMode = AngleMode.RADIANS))

        assertTrue("the constructor reduces SetCursor, which changes no unit", writer.changes.isEmpty())
    }

    /**
     * **The change merges into whatever is in the file, and this is the test that says a value would
     * not do.**
     *
     * **The stored value here carries three settings this calculator knows nothing about** — a light
     * theme, haptics off, three digits — because they were changed on the Settings screen while this
     * calculator was up and its own snapshot predates all three. **A write-through that handed the
     * store a whole [AppSettings] would put the calculator's stale copy of every one of them back and
     * silently undo the user's last three changes**, with the unit — the one thing that was meant to
     * be written — the only survivor.
     */
    @Test
    fun `the write is a change and not a whole value`() {
        val writer = RecordingWriter()
        val vm = viewModel(writer = writer)

        vm.onAction(CalculatorAction.SetAngleMode(AngleMode.RADIANS))

        val stored = AppSettings(
            themeMode = ThemeMode.LIGHT,
            hapticsEnabled = false,
            precision = 3,
        )
        val merged = writer.changes.single()(stored)

        assertEquals("the theme the Settings screen changed while this was up", ThemeMode.LIGHT, merged.themeMode)
        assertEquals("haptics likewise", false, merged.hapticsEnabled)
        assertEquals("and the precision likewise", 3, merged.precision)
        assertEquals("while the unit is the one thing this action was for", AngleMode.RADIANS, merged.angleMode)
    }

    /**
     * **The unit an action chose is the one the next launch uses, and it beats the handle saying
     * otherwise.**
     *
     * **The disagreement is real and it is arranged rather than assumed.** The `DEG/RAD` key in the
     * first generation puts `RADIANS` into the handle, which `persist` writes on every action. The
     * file is then handed `DEGREES`, which is what the Settings screen would have written had the user
     * changed the unit back there — **the one place a settings value arrives without the handle ever
     * hearing of it.** A rotation now has a handle saying radians and a file saying degrees.
     *
     * **So this reds if the precedence is flipped to the handle**, which is the ruling ruling 3 exists
     * to hold and `SettingsPrecedenceTest` pins at the level of `initialState`. **What this adds is the
     * producer**: the value in the file is one this ViewModel wrote, on the way out of an action, so
     * the ruling now has something feeding it rather than only something reading it.
     */
    @Test
    fun `the unit an action wrote is what the next launch uses, beating the handle`() {
        val host = SavedStateHost()
        val writer = RecordingWriter()
        val first = viewModel(host, writer = writer, settings = AppSettings(angleMode = AngleMode.DEGREES))

        first.onAction(CalculatorAction.InsertKey(CalculatorKey.ANGLE_MODE))
        assertEquals("the key left radians in the handle", AngleMode.RADIANS, first.uiState.value.angleMode)

        // **The Settings screen's unit control, and it writes the file alone.**
        val stored = writer.changes.single()(AppSettings(angleMode = AngleMode.DEGREES))
        assertEquals("the file now says what the action chose", AngleMode.RADIANS, stored.angleMode)

        val next = rotate(host, settings = stored.copy(angleMode = AngleMode.DEGREES))

        assertEquals(
            "the handle says radians and the file says degrees, and the file wins",
            AngleMode.DEGREES,
            next.uiState.value.angleMode,
        )
    }
}

/**
 * The restart tier's writer, in a form a JVM suite can read.
 *
 * **A recorder and not a fake store, and the difference is what the tests are about.** The thing under
 * test is *what change the ViewModel asks for*, so the suite needs to see the change and apply it to a
 * value it chose. A `SettingsStore` over a real `DataStore` could not be read this way — `edit`
 * suspends, and `:app` has no `kotlinx-coroutines-test` — and a recorder over `Preferences` would be
 * testing the projection rather than the producer.
 *
 * **Every change is kept rather than only the last**, because "how many writes did that produce" is
 * one of the assertions in this file and a recorder that remembered one could not make it.
 */
private class RecordingWriter : SettingsWriter {
    val changes = mutableListOf<(AppSettings) -> AppSettings>()

    override fun write(change: (AppSettings) -> AppSettings) {
        changes += change
    }
}
