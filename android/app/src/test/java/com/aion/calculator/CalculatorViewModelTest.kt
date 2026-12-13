package com.aion.calculator

import androidx.lifecycle.SavedStateHandle
import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.CommittedResult
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.Value.Scalar
import com.aion.calculator.di.AppContainer
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.settings.SettingsWriter
import com.aion.calculator.ui.CalculatorViewModel
import java.math.BigDecimal
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ViewModel, built the way a screen builds it, and **restored through the real saved-state registry
 * rather than through a handle somebody made up**.
 *
 * **The fixture — the registry host, the extras, `viewModel`, `rotate` and the three key literals — lives
 * in `SavedStateHost.kt`, and its own KDoc is where the argument for why it is shaped that way lives.**
 * The obvious test, `CalculatorViewModel(SavedStateHandle(), core)`, compiles, passes and proves nothing:
 * it hands the ViewModel a brand-new empty handle, so it can only show that an empty map restores to an
 * empty state. **Part A's first cut of the plan did exactly that in *production*,** which is why the whole
 * restore path was dead code wearing a feature.
 *
 * **Two tests below do not take the registry route, and both are deliberate.** A corrupt saved value
 * cannot be supplied through the registry — that is the point of it — so the corrupt-enum test constructs
 * the ViewModel over a hand-made handle, and there the handle is the *subject* rather than the plumbing.
 * **And the two round-trip tests that involve the unit pass an explicit [AppSettings], because the unit is
 * the restart tier's** — see the note on `the unit comes back with it` below.
 *
 * **A rotation is modelled by handing the second generation a fresh [AppContainer] over the same host**,
 * so the engine's `EvalContext` starts in `DEGREES` and anything restored has to re-assert itself.
 *
 * **What this file cannot reach, and it is worth being exact about.** A *process death* re-creates the
 * handle from the saved `android.os.Bundle`, and that hop is not testable in this suite: `Bundle` is
 * `final` at `compileSdk 34`, so it cannot be subclassed, and with the default mockable android.jar its
 * methods throw `not mocked` — measured, and `createSavedStateHandle` cannot be reached at all without
 * `unitTests.isReturnDefaultValues`, which `app/build.gradle.kts` now sets and explains. **That setting
 * does not hide anything in the flow these tests use**: the one `Bundle` call in it is `getBundle`, and
 * `null` is the correct answer for a registry that has just restored with nothing saved. **A fake
 * `android.os.Bundle` in this source set was considered and rejected** — it would have to implement every
 * method androidx calls on it, and a platform class maintained by hand in a test directory is the kind of
 * fake this project does not keep. So the save-then-rebuild hop belongs to the androidTest row that spec
 * §8.1 already leaves open. Everything between the handle and this ViewModel — that it is the registry's,
 * that what is written to it is read back by the next generation, and that it can be saved at all — is
 * covered here.
 */
class CalculatorViewModelTest {

    // ---- what a screen gets, and what a keystroke does to it -----------------------

    @Test
    fun `onAction publishes the new state, because the screen collects and writes nothing itself`() {
        // **The whole publishing contract, in one press.** The break this names is an `onAction` that
        // reduces into a local and forgets to publish, or publishes before reducing: the first leaves the
        // screen showing the state before the key and the second shows a state no reduction ever produced.
        // There is no other writer — the state is private and the ViewModel holds no scope a screen could
        // write through — so a state that does not change here never changes anywhere.
        val vm = viewModel()
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_2))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_3))
        assertEquals("2+3", vm.uiState.value.expression)
        assertEquals(3, vm.uiState.value.cursor)
        assertEquals("5", vm.uiState.value.preview)
    }

    @Test
    fun `equals hands back one row, and it is the same string the state shows`() {
        // **The seam for Part C, and "exactly one" is the claim.** A commit that also fired on a
        // keystroke would write history for calculations nobody asked for. **This test is also the one
        // that would have caught the flow carrying nothing**: on a `MutableSharedFlow(replay = 0)` with
        // no buffer, `tryEmit` returns false and the row is not delivered even to a subscriber that is
        // waiting for it — measured, not asserted — so the seam was as dead as the empty
        // `SavedStateHandle` one function away. **Part C replaced the shape with a
        // `Channel(UNLIMITED)`, which queues rather than drops; `HistoryCommitTest` holds that half with
        // twenty commits dispatched back to back.** The second assertion here is ruling 1's point: the
        // state and the row are one string, so the display and a history entry cannot disagree.
        runBlocking {
            val vm = viewModel()
            val seen = mutableListOf<CommittedResult>()
            // `UNDISPATCHED` so the collector is subscribed before the first press, which is the whole
            // difference between a replay buffer and a live subscriber.
            val collector = launch(start = CoroutineStart.UNDISPATCHED) { vm.committed.collect { seen += it } }
            vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_2))
            vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
            vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_3))
            vm.onAction(CalculatorAction.Equals)
            // **`yield` before cancelling, and it is not tidiness.** `trySend` hands the row to the
            // subscriber's pending continuation and returns; the collector body has not run yet, because
            // we are still inside the same synchronous block on the same thread. Cancelling there would
            // cancel the resumption and drop the row — so the test would be reporting that the seam does
            // not deliver, which is false. `yield` hands the event loop back, which runs the queued
            // resumption, which is the moment the row is really in `seen`.
            yield()
            collector.cancel()

            assertEquals("one row for one `=`, and none for the three keys", 1, seen.size)
            assertEquals(CommittedResult("2+3", "5", CalculatorMode.BASIC), seen.single())
            assertEquals("the display and the row are one string", seen.single().result, vm.uiState.value.result)
        }
    }

    @Test
    fun `a commit made while nothing is listening is queued, and a new calculator never sees it`() {
        // **This test's claim was Part A's ruling and Part C changed it, so the ruling moved rather than
        // the assertion being loosened.** It used to read "a commit with no live subscriber is dropped":
        // on a `MutableSharedFlow(replay = 0, extraBufferCapacity = 1)`, `tryEmit` with no subscriber
        // returned **true** and the value went nowhere, and this test measured that. **Part C's ruling is
        // that a history row may not be dropped, so the seam is a `Channel(UNLIMITED)` and the value is
        // queued instead** — see `CalculatorViewModel`'s KDoc for why unbounded is right for a history
        // store rather than merely what the previous report suggested.
        //
        // **Two halves, and the second is the one that keeps the old property alive.** A queued commit is
        // delivered to the *next* collector of the *same* channel, which is what a rotation is: the
        // `ViewModelStore` survives, so the same channel does, and a commit made just as the screen left
        // composition is written rather than lost. **A new `CalculatorViewModel` is a new channel and
        // sees nothing at all** — so `replay` is still `0` in the sense that mattered, which is that no
        // *fresh* calculator is handed a calculation the user made on a screen that was not on top. The
        // 100 ms is the *expected* wait, so this cannot flake slow; it fails only if a row does arrive.
        runBlocking {
            val vm = viewModel()
            vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_2))
            vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
            vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_3))
            vm.onAction(CalculatorAction.Equals)
            assertEquals("the answer is on screen whether or not anyone was listening", "5", vm.uiState.value.result)

            val late = withTimeoutOrNull(100) { vm.committed.first() }
            assertNotNull("a queued commit is delivered to the next collector, which is a rotation", late)
            assertEquals(CommittedResult("2+3", "5", CalculatorMode.BASIC), late)

            val fresh = viewModel()
            assertNull(
                "and a new calculator has a new channel, so it is handed nothing at all",
                withTimeoutOrNull(100) { fresh.committed.first() },
            )
        }
    }

    // ---- restore, through the registry ----------------------------------------------

    @Test
    fun `a calculator that has saved nothing restores to the defaults, and this is the control`() {
        // **The other half of "a changed state restores differently", and it has to be here.** Every
        // restore test in this file asserts that something came back; without this one, a `restored()`
        // that ignored the handle completely would pass all of them. **The break is a default that is
        // not the state's own** — an angle mode that starts in radians, a cursor that starts at 1 — which
        // would be a calculator that is wrong before the user has touched it.
        val vm = viewModel()
        val state = vm.uiState.value
        assertEquals("", state.expression)
        assertEquals(0, state.cursor)
        assertNull(state.preview)
        assertNull(state.result)
        assertNull(state.error)
        assertEquals(CalculatorMode.BASIC, state.mode)
        assertEquals(AngleMode.DEGREES, state.angleMode)
        // **No `secondActive` assertion, and its absence is the news.** The latch left the state in Task 6
        // because `KeyGridPopup` holds it, and the type is what now holds that. The test below says what
        // replaced the property this one used to cover.
    }

    @Test
    fun `every saved field comes back, and a rotation is invisible`() {
        // **Five fields, all at once and all non-default, because each one is a field a plan can leave
        // out.** The expression is left half-typed on purpose — `142+` evaluates to nothing, so the
        // preview is null before and after and cannot be mistaken for a restored value — and the caret is
        // parked mid-string rather than at the end, so a restore that clamped to the end is caught. The
        // whole-state equality at the end is the summary: a rotation must change *nothing* on screen.
        // **The break each field names is that field not being written to the handle**, and the last
        // break is a `restoredRotation()` that returns the defaults, which every assertion here would miss
        // and only this equality catches.
        //
        // **`radians` is passed to both generations, and this test's premise changed when settings
        // arrived.** It used to assert that the handle's `RADIANS` came back; **the unit is the restart
        // tier's now, and settings win** (`SettingsPrecedenceTest` is where the disagreement between the
        // two tiers is exercised). Passing the same value to both sides keeps what this test is actually
        // about — fields round-tripping through a real registry — and leaves the precedence where it
        // belongs. **It also means this test no longer proves the handle *persists* the unit**, which is
        // the honest consequence: the handle keeps a copy that `initialState` always overwrites.
        //
        // **And the sixth field is gone, which is the count movement Task 6 had to report.** `secondActive`
        // was driven with `ToggleSecond` and asserted to survive; both the action and the field were
        // deleted, because `KeyGridPopup` holds the latch as a `remember` inside a panel. **The test below
        // this one replaces it with something that can still fail** — a handle carrying the *old* key,
        // which is the case a real upgrade actually produces — rather than leaving the gap.
        //
        // **The tool is a fifth field here and cannot be moved by anything**, which is why the next test
        // exists at all: it drove the mode with `SelectMode`, which Task 3 deleted with the control that
        // dispatched it, so an assertion that it came back `BASIC` would pass with the key dropped from
        // `persist` entirely — **a test that cannot fail.**
        val radians = AppSettings(angleMode = AngleMode.RADIANS)
        val host = SavedStateHost()
        val vm = viewModel(host, settings = radians)
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_2))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_3))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.MULTIPLY))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_4))
        vm.onAction(CalculatorAction.Equals)
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_2))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
        vm.onAction(CalculatorAction.SetCursor(2))
        vm.onAction(CalculatorAction.SetAngleMode(AngleMode.RADIANS))

        val before = vm.uiState.value
        assertEquals("142+", before.expression)
        assertEquals(2, before.cursor)
        assertEquals("14", before.result)

        val after = rotate(host, radians).uiState.value
        assertEquals("the line the user was reading", "142+", after.expression)
        assertEquals("and the caret in the middle of it", 2, after.cursor)
        assertNull("half-typed input previews nothing, before or after", after.preview)
        assertEquals("the answer they had committed", "14", after.result)
        assertNull(after.error)
        assertEquals("the unit they chose", AngleMode.RADIANS, after.angleMode)
        assertEquals("a rotation must be invisible", before, after)
    }

    /**
     * **The tool is restored from the rotation tier, and this is the only place in the suite that can
     * fail on it.**
     *
     * **The rotation test above cannot.** Since Task 3 deleted `SelectMode`, nothing an app can do moves
     * the mode off `BASIC`, so a `persist` that stopped writing the key, or a `restoredRotation` that
     * stopped reading it, would leave the restored state looking identical — **which is the shape of an
     * assertion that cannot fail, and this project has two recorded instances of one.** The handle here
     * is the *subject* rather than the plumbing, exactly as in the corrupt-enum test below, and the only
     * way to put a non-default name under the real key is to write one.
     *
     * **A hand-made handle is the right fixture here and not in the test above, and the difference is
     * the claim.** Above, the handle is the plumbing and somebody who made it up would prove nothing
     * about a registry; here, the value under test is *what a stored name does*, and a registry that
     * validates nothing is what makes supplying one possible.
     *
     * **The break is `restoredRotation` reading `BASIC` unconditionally, or the `MODE` key renamed on one
     * side only** — the second is the drift `SavedStateHost`'s own KDoc says a rename is expected to
     * expose, and this test is where it would be exposed from the restore side.
     */
    @Test
    fun `the tool is restored from the rotation tier, which is the half nothing can reach any more`() {
        val restored = CalculatorViewModel(
            SavedStateHandle(mapOf(MODE_KEY to CalculatorMode.SCIENTIFIC.name)),
            AppContainer().core,
            SettingsWriter { },
            AppSettings(),
        )

        assertEquals(
            "the handle carried SCIENTIFIC and the state says BASIC, so the rotation tier's tool is " +
                "read by nothing and Phase 2's seam is a column nobody fills",
            CalculatorMode.SCIENTIFIC,
            restored.uiState.value.mode,
        )
    }

    /**
     * **A handle written by the Task 5 build restores cleanly and latches nothing.**
     *
     * **This is what one-keypad Task 6 put where `the 2nd shift comes back too` used to be, and it is a
     * different claim rather than a rewritten one.** That test asserted a *persistence* property of a
     * field: that a rotation brought back a latch. **The latch is `KeyGridPopup`'s now** — a `remember`
     * inside a panel that closes when it is dismissed — **so there is nothing for the rotation tier to
     * carry and the property has no subject.** Deleting it silently would have left the suite one test
     * shorter with nothing in its place, and what replaced it is a case a real upgrade produces: the saved
     * `Bundle` on a user's device still holds `com.aion.calculator.secondActive` under the key Task 5
     * wrote. `SavedStateHost`'s KDoc carries the longer argument for why that key is named there.
     *
     * **Why it has to be ignored rather than read.** `restoredRotation` does not mention the key and
     * `persist` does not overwrite it, so the stale value sits in the handle for the life of the process
     * and is never consulted. **Reading it would mean a saved value from another build's data model still
     * had a writer in this one**, which is the cross-version concern this class's KDoc refuses for the
     * handle: a `valueOf` refusal is right for an enum whose *name* is the value, and a `Boolean` whose
     * field no longer exists is not an error, it is a key nothing reads.
     *
     * **The assertion is state equality against the ordinary default, and its limit is the type's doing
     * rather than the test's**: a `restoredRotation` that *did* read the key would have to invent a field
     * to put it in and could not compile, and one that threw would fail here — but **no test here can
     * catch a future `restoredRotation` that starts reading it for some other purpose.** What this does
     * hold is the upgrade path, which is the half that reaches a device.
     */
    @Test
    fun `a saved bundle from before the latch left the state restores cleanly and latches nothing`() {
        val restored = CalculatorViewModel(
            SavedStateHandle(mapOf(THE_SHIFT_KEY_TASK_5_WROTE to true)),
            AppContainer().core,
            SettingsWriter { },
            AppSettings(),
        )

        assertEquals(
            "a handle carrying the Task 5 latch key must restore to the ordinary default state. The latch " +
                "is KeyGridPopup's now, so a saved value from a build whose data model had the field is a " +
                "key nothing reads - not a corrupt bundle, and not a reason to throw.",
            CalculatorUiState(),
            restored.uiState.value,
        )
    }

    @Test
    fun `a restored expression has its preview on the first frame, not an empty one`() {
        // **Spec §6.2's load-bearing reduction, and the failure it exists to prevent.** A user who typed
        // `2+3*4`, rotated and did not touch the screen would otherwise get the line back and *nothing
        // else* — the calculation silently gone, with no error and nothing to notice. **Nothing reduces on
        // restore by itself**, so this only holds because the ViewModel reduces once in its own
        // constructor; the break is that reduction removed, or moved after the first state is published.
        // `uiState.value` read immediately after construction *is* that first state: the constructor
        // publishes before the object can be handed to anything.
        val host = SavedStateHost()
        val vm = viewModel(host)
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_2))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_3))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.MULTIPLY))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_4))
        assertEquals("the preview before the rotation", "14", vm.uiState.value.preview)

        val restored = rotate(host).uiState.value
        assertEquals("2+3*4", restored.expression)
        assertEquals("the preview, recomputed before the first frame", "14", restored.preview)
        assertNull("and it is not an error: a restored line is not a mistake the user made", restored.error)
    }

    @Test
    fun `the unit comes back with it, and the first preview is in that unit`() {
        // **The test for the shared context, and it is the reason the second generation gets a fresh
        // container.** `AppContainer` holds one core for the app's lifetime, so the engine's
        // `EvalContext` has a mutable `angleMode` — a second holder of a value the state also carries.
        // A fresh core starts in `DEGREES`, so this is the one case where the two disagree. `sin(30)` is
        // `0.5` in degrees and `-0.988031624092862` in radians (30 radians is 4.8673 rad after four full
        // turns, and its sine is negative), and **only a restore that re-asserts the state's unit before
        // evaluating gets the second one.** The breaks are reading the unit from the context instead of
        // the state, or writing the context somewhere other than `CalculatorCore.evaluate` — the first
        // gives `0.5` here, and the second misses this reduction because it is not a toggle.
        //
        // **`radians` is passed to both generations because the unit is the restart tier's now, and this
        // is what that costs.** It used to be a restore test — the handle said `RADIANS` and the handle
        // brought it back — and it is now a *settings* test that happens to be routed through a
        // rotation. **The claim it protects is intact and is the one the fresh core threatens: the first
        // preview after a new core exists is in the unit the state carries, not the unit the context
        // started in.** Which tier supplied that unit is `SettingsPrecedenceTest`'s subject; the two
        // questions were silently the same question before there were two tiers, and separating them is
        // what made this test need an argument.
        val radians = AppSettings(angleMode = AngleMode.RADIANS)
        val host = SavedStateHost()
        val vm = viewModel(host, settings = radians)
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.SINE))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_3))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_0))
        assertEquals("the preview in radians, before the rotation", "-0.988031624092862", vm.uiState.value.preview)

        val restored = rotate(host, radians).uiState.value
        assertEquals("sin(30", restored.expression)
        assertEquals("the restored unit", AngleMode.RADIANS, restored.angleMode)
        assertEquals("and the preview is in it, not in the fresh core's degrees", "-0.988031624092862", restored.preview)
    }

    @Test
    fun `a committed answer survives, and it is the number the user was reading`() {
        // **Why `result` is a string and not the engine's value.** `2+3=` and then typing `4+` leaves the
        // expression half-typed while the committed `5` is still what the screen shows, so the answer is
        // *not* derivable from the line — which means a rotation that did not save it threw away the
        // number the user was in the middle of reading, silently, and that is the exact loss §6.2 exists
        // to prevent. The breaks are `result` left out of `persist`, `restoredRotation()` not reading it back,
        // and the constructor's reduction clearing it — the last is the subtle one, because the reduction
        // has to recompute the preview and a reduction that touched the answer would take it off screen.
        val host = SavedStateHost()
        val vm = viewModel(host)
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_2))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_3))
        vm.onAction(CalculatorAction.Equals)
        assertEquals("5", vm.uiState.value.result)
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_4))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.ADD))
        assertEquals("the user is mid-thought", "54+", vm.uiState.value.expression)
        assertEquals("and the answer is still on screen", "5", vm.uiState.value.result)

        val restored = rotate(host).uiState.value
        assertEquals("54+", restored.expression)
        assertEquals("the committed answer, after the rotation", "5", restored.result)
    }

    @Test
    fun `a Scalar is not a type the saved state can hold, which is the whole reason result is a string`() {
        // **A characterisation test of `SavedStateHandle`'s validation, and it is labelled as one because
        // that is what it is: it asserts androidx's `ACCEPTABLE_CLASSES`, and no change anywhere in `:app`
        // can turn it red.** Rewriting `persist` wholesale — every key, every type — would leave it
        // green. It is here rather than in a KDoc because the argument it supports is load-bearing for a
        // field's *type*: "we saved primitives because a primitive needs no serializer" has a second half,
        // which is that **any** value the state carries has to be one of the types a `Bundle` can carry
        // or the write is refused with "Can't put value with type …into saved state". `Value.Scalar` is a
        // data class holding a `BigDecimal`, and `BigDecimal` being `Serializable` does not make a wrapper
        // that does not implement it serializable — so a `Scalar` would be refused. **That is what makes
        // `result` a `String?` a requirement rather than a preference**, and prose is the weakest form that
        // claim can take.
        //
        // **So the key below is deliberately one of ours to *not* use.** Asserting on a saved key's *name*
        // is the rule this file otherwise follows, and a copy of our own key literal in here would be that
        // rule broken to no purpose: the name is not what is being characterised, the type check is. If
        // androidx changes what a handle will accept, this goes red and the KDoc above it is wrong, which
        // is the only way either of them is ever going to be caught.
        //
        // **The `set` operator and not the `Map` constructor, and the difference is the whole trap.** The
        // first version of this test built the handle with `SavedStateHandle(mapOf(...))` and passed
        // vacuously: that constructor is a bare `regular.putAll(initialState)` with **no validation at
        // all**, so an unsaveable value sits in a handle happily and only fails later, at save time,
        // inside the platform's `Bundle` — far from the write that caused it. **This ViewModel therefore
        // assigns through `set` and never through a map**, which is why every key in [CalculatorViewModel]
        // is written one line at a time.
        val refused = SavedStateHandle()
        assertThrows(IllegalArgumentException::class.java) {
            refused[A_KEY_THAT_IS_NOT_OURS] = Scalar(BigDecimal("5"))
        }

        // **And the second half is the one that matters for us: what this state actually holds is
        // accepted**, so nothing the ViewModel persists is at risk.
        val accepted = SavedStateHandle()
        accepted[A_KEY_THAT_IS_NOT_OURS] = "5"
        assertEquals("5", accepted.get<String>(A_KEY_THAT_IS_NOT_OURS))
    }

    @Test
    fun `a corrupt saved enum is refused rather than defaulted, and it is pinned for both of them`() {
        // **Ruling 4, and the one test in this file where a hand-made handle is the right fixture rather
        // than a hollow one.** Every other test here reaches the handle through the real registry, because
        // there the handle is the *plumbing* and one somebody made up proves nothing. **Here the handle is
        // the subject**: the value under test is what a corrupt saved name *does*, and the only way to
        // supply a corrupt saved name is to write one. The registry validating nothing is what makes the
        // fixture possible, not a gap in it.
        //
        // **The break is `runCatching { … }.getOrNull()` around either `valueOf`, and it is silent.** A
        // default for `angleMode` is `DEGREES`, and the restored line is then evaluated in the wrong unit:
        // `sin(30` would preview `0.5` where the user left `-0.988031624092862`, and nothing on screen
        // would say so — a confidently wrong answer rather than a visible error. **Measured: mutating it
        // back to `runCatching` left all 124 tests green**, which is the whole reason this test exists
        // instead of the KDoc argument it repeats.
        //
        // **`mode` is pinned as well as `angleMode`, and it is the one nobody would think of.** A wrong
        // tool is a wrong *caption* rather than a wrong number, so it reads as cosmetic and would be the
        // arm wrapped in a "harmless" fix — and it is the same `valueOf`, in the same `restored()`, one
        // line above the other, so a fix that caught one and not the other is a fix that half happened.
        // **This refusal is now the only guard the mode has on the persist side**, because nothing in
        // phase 1 writes it: the round-trip test that used to drive it with `SelectMode` had nothing left
        // to drive, and the restore side is held by the test above.
        val corruptAngle = SavedStateHandle(mapOf(ANGLE_KEY to "GRADIANS"))
        val angleFailure = assertThrows(IllegalArgumentException::class.java) {
            CalculatorViewModel(corruptAngle, AppContainer().core, SettingsWriter { }, AppSettings())
        }
        assertTrue(
            "the refusal is `valueOf`'s, and it names the enum that had no such constant",
            angleFailure.message.orEmpty().contains("AngleMode"),
        )

        assertThrows(IllegalArgumentException::class.java) {
            CalculatorViewModel(SavedStateHandle(mapOf(MODE_KEY to "PROGRAMMER")), AppContainer().core, SettingsWriter { }, AppSettings())
        }
    }

    @Test
    fun `after a rotation the screen comes back clean, with no stale error`() {
        // **Spec §6.2's rule about `error`, and it is about what the user sees rather than about where
        // the value is kept.** An error is a response to a `=`: restoring it would put a red field over an
        // expression the user may not even remember getting wrong. **What this pins is the outcome, not
        // the mechanism** — the constructor's reduction clears `error` whether or not it was saved, so
        // this would pass either way, and saying so is the point. The break is a reduction that does not
        // run, or a `restored()` that reinstates an error.
        val host = SavedStateHost()
        val vm = viewModel(host)
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_1))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIVIDE))
        vm.onAction(CalculatorAction.InsertKey(CalculatorKey.DIGIT_0))
        vm.onAction(CalculatorAction.Equals)
        assertNotNull("the precondition: `=` on 1/0 is a mistake the user made", vm.uiState.value.error)

        val restored = rotate(host).uiState.value
        assertEquals("the line the user typed", "1/0", restored.expression)
        assertNull("no stale error over a line that is now intact", restored.error)
        assertNull("and no answer claimed either", restored.result)
    }
}
