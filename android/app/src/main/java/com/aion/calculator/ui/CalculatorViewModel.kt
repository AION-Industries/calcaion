package com.aion.calculator.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorCore
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.CommittedResult
import com.aion.calculator.core.DisplayPolicy
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.settings.RotationTier
import com.aion.calculator.settings.SettingsWriter
import com.aion.calculator.settings.displayPolicy
import com.aion.calculator.settings.initialState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The screen's state, the one writer of it, and the two things that outlive the process: the saved
 * state and the history row.
 *
 * **There is no logic here and that is the design.** Every decision about what a key does belongs to
 * [CalculatorCore.reduce], which is a pure function of `(state, action)`; this class reduces, publishes,
 * saves and emits. A second place that understood a key would be a second answer to one question, and
 * the two would disagree at exactly the moment it mattered — on a keystroke, with the user watching.
 *
 * **It starts no coroutine, and that is what lets [committed] exist at all.** A core that pushed to a
 * flow would need a scope and would stop being testable in a JVM suite, so [CalculatorCore] hands the
 * commit back inside a [com.aion.calculator.core.Reduction] and this class queues it with
 * `trySend`, which does not suspend. There is no `viewModelScope` here, nothing to cancel, and no
 * coroutine anywhere in this class for a test to have to run.
 *
 * ## The two tiers, and this file's half of which wins
 *
 * **[settings] is the restart tier and [savedState] is the rotation tier, and they are not the same
 * thing.** The handle restores when the activity is recreated and dies with the process; the settings
 * came out of a DataStore file and outlive it. **The angle unit is the one value both hold, and the
 * settings win** — a rotation is not a request to change a preference, so a user who chose radians and
 * then turned their phone gets radians back. **The expression, the caret, the committed answer and the
 * tool survive because they are the handle's alone**, and they are work in progress rather than
 * preferences. The merge is one pure call to
 * [com.aion.calculator.settings.initialState] and its rule is pinned by `SettingsPrecedenceTest`; the
 * other side of the ruling is written down in `AppSettings`'s class KDoc, and **both files saying it is
 * deliberate — one of them being wrong later is what makes the agreement worth having.**
 *
 * **What is *not* in the handle is as much of this section as what is.** One-keypad Task 6 removed the
 * `2nd` latch from both tiers in the same commit, because `KeyGridPopup` holds it as a `remember` inside
 * a panel that closes when it is dismissed — **so nothing here can restore it, and a saved-state key for
 * it would be a field in the bundle with no field to read it into.** The user's line, their answer and
 * their tool survive a rotation; a latch on a panel they may not even have open does not, and the
 * difference is the difference between the two tiers' purposes.
 *
 * **The settings arrive before this object exists rather than being collected into it.** Settings load
 * asynchronously, and the angle lives in a shared mutable `EvalContext` whose only writer is
 * [CalculatorCore.evaluate], which re-asserts the state's unit on *every* recomputation — **so a
 * settings value arriving after the calculator is on screen does not merely paint a label, it changes
 * the value the next preview computes.** `MainActivity` therefore holds the first frame until they have
 * been read, and this constructor can take them as an argument: there is no late-arrival case to handle
 * here because the screen never composed without them.
 *
 * **The saved state is five primitives, and two of them are not derivable.**
 *
 * - `expression` and `cursor` — the line, and where in it the caret is. Restoring one without the other
 *   puts the caret somewhere the user never left it.
 * - `mode` and `angleMode` — which **tool**, and which unit. **`mode` is the odd one out in two ways and
 *   both are worth reading together: nothing writes it since Task 3 deleted the segmented control, and
 *   nothing in the rotation path depends on it**, so a restore that lost it would be indistinguishable
 *   from today's. It is still written, and `CalculatorViewModelTest` still holds that a handle carrying a
 *   non-default name comes back as that name — which is the half that can fail, because a `persist` that
 *   dropped the key would leave the restore reading `null` and defaulting.
 *   **`angleMode` is the one that is load-bearing**: a restore that lost it would evaluate the user's own
 *   expression in the other unit, so `sin(30)` would preview `0.5` where they had `-0.988031624092862`,
 *   and nothing on screen would say so. It is also the one value the engine's own context holds, which is
 *   why the rule in [CalculatorCore.evaluate] is *write it from the state there, never read it off the
 *   context* — the context is right there and it is the more convenient thing to reach for. **It is also
 *   the only field the settings tier also holds, so it is read here and then deliberately overwritten.**
 * - `result` — the last committed answer. **It is not derivable, and that is the whole reason it is
 *   here.** After `2+3=` and then typing `4+` the line reads `4+` while the committed `5` is still the
 *   answer, so a restore that did not save it handed back an empty result line with the user's input
 *   intact, and the number they were reading was gone with no error and nothing to notice.
 *
 * **And the sixth key that used to be on these lines is gone, which is the count movement one-keypad Task
 * 6 had to report.** `secondActive` — the shifted row — was written here from Task 5 and is not written
 * now, because the shift is `KeyGridPopup`'s and there is no field in the state for it to be written to.
 * **`CalculatorViewModelTest`'s `the 2nd shift comes back too` was deleted rather than rewritten**: its
 * entire subject was a persistence property of a field that no longer exists, and an assertion that
 * `InsertKey(2nd)` changes nothing is a different claim that lives in `CalculatorCoreTest` instead. **A
 * bundle written by an earlier build still carries the key, and it is ignored** — `restoredRotation` does
 * not read it and `persist` no longer overwrites it, so an upgrade restores cleanly and latches nothing.
 * That is the one behaviour a real device can have that no JVM suite here asserts, and the reason the
 * test that does exist for it is the one about a stale handle below in `CalculatorViewModelTest`.
 *
 * **`preview` and `error` are not saved, and the two reasons are different.** `preview` is derived — it
 * is the value of the line as it stands, and the constructor recomputes it before any state can be read.
 * `error` is a *response* to a `=`; restoring it would put a red field over an expression the user may
 * not even remember getting wrong, so the screen comes back clean instead.
 *
 * **Enums are stored by `name` and restored by `valueOf`, with no fallback and no `runCatching`.** A name
 * `valueOf` refuses means something wrote a key this class does not own, and nothing else in the
 * app writes these keys — so it is a bug and it is thrown. **A `getOrDefault` here would be worse than
 * useless for `angleMode`**: a corrupt name would become `DEGREES`, the user's restored line would be
 * evaluated in the wrong unit, and the calculator would confidently answer a different question than
 * the one they asked. There is no cross-version concern to weigh *for the handle*, because a saved
 * bundle does not outlive the version that wrote it — **which is exactly why the settings file's own
 * projection needs the same refusal and says so there.** **The refusal is pinned by a test for both
 * enums, and it is the one place in this file where a hand-made [SavedStateHandle] is the right fixture
 * rather than a hollow one** — the value under test is what a corrupt saved value *does*, and the
 * handle is the only way to supply one. Mutating it back to `runCatching { }.getOrNull()` was measured:
 * it turned that test red and left the rest of the suite green.
 */
internal class CalculatorViewModel(
    private val savedState: SavedStateHandle,
    private val core: CalculatorCore,
    private val writer: SettingsWriter,
    settings: AppSettings,
) : ViewModel() {

    /**
     * Built from both tiers and reduced once by the `init` below before anything can read it.
     *
     * **The settings are in [initialState] before the reduction, not after it, and the ordering is the
     * whole of why there is no wrong-unit frame to guard against.** [init] reduces `SetCursor`, which
     * recomputes the preview, and [CalculatorCore.evaluate] writes `state.angleMode` into the engine's
     * context immediately before that call — **so the first evaluation a restored calculator ever does
     * is in the persisted unit.** Merging afterwards would mean a first preview in degrees followed by a
     * recompute in radians, which is the flash ruling 3 rules out.
     */
    private val _uiState = MutableStateFlow(
        initialState(restoredRotation(), settings),
    )

    /**
     * §3.7's two display settings, as [CalculatorCore] wants them, and the only mutable field on this
     * class that is not state.
     *
     * **A `var` and not a constructor `val`, and the asymmetry with [settings] is the whole point of
     * [applyDisplaySettings].** The settings this ViewModel was *built* with cannot change while it
     * lives — `MainActivity` reads the file once per process and hands the value to the factory — but
     * the Settings screen writes to that file while this calculator is on screen, and **a calculator
     * that ignored it until the next launch is the "saves a value and changes nothing" defect this
     * part exists to close.** So this one field moves, and [applyDisplaySettings] is its only writer.
     *
     * **`DisplayPolicy.PUBLISHED` is never substituted here and `settings.displayPolicy()` is never
     * ignored**: a ViewModel built without them would draw at fifteen digits whatever the file said,
     * which is exactly the inert setting `SettingsDisplayTest` exists to make impossible.
     */
    private var display: DisplayPolicy = settings.displayPolicy()

    /** The screen's only input. */
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    /**
     * **Every commit, for Part C, queued rather than published — and the change of shape is the
     * ruling.**
     *
     * **It was a `MutableSharedFlow(replay = 0, extraBufferCapacity = 1)` and it is a
     * `Channel(UNLIMITED)`, because Part A left the choice conditional on a consumer existing and one
     * now does.** That file's KDoc named the residual exactly: with one buffer slot, *"a second `=`
     * while the collector is still busy with the first is dropped, because the one slot is full and
     * `tryEmit` will not wait"*, it measured three `=` in a row delivering one against a collector
     * that suspended 80 ms per row, and it closed with *"whether a history row may be dropped is
     * Part C's decision and not this task's"*. **This is that decision, and it is: it may not.**
     *
     * **Why unbounded is the right shape for a history store rather than merely the one the previous
     * report suggested.** A `SharedFlow`'s buffer is a *notification* buffer: it exists so a value
     * emitted with a non-suspending call is not lost to a subscriber that has not been scheduled yet,
     * and the guarantee it can offer is bounded by construction because the emitter must never block.
     * **That is the wrong trade for this consumer.** The consumer is a disk write, whose duration is
     * not bounded by anything in this class, and a history store's whole contract is *a `=` is
     * recorded* — **a bounded buffer converts "the user pressed `=` and nothing happened" into "the
     * user pressed `=` and the list is missing a row", with no error anywhere.** The alternative to an
     * unbounded queue would be a bounded one plus a suspending `send` from a scope, and that is a
     * scope: it would put a coroutine in a class whose entire reason for starting none is that
     * `CalculatorCore` cannot publish for itself, and it would make `onAction` — a UI callback that
     * cannot suspend — block or spawn.
     *
     * **So the queue is unbounded, and the residual is stated rather than hidden: nothing here bounds
     * it, and the bound is the argument instead of a number.** The producer is a human pressing `=`
     * and the consumer is one Room insert; a queue deeper than a few means inserts are falling behind
     * keystrokes by more than a second, and **the amount of memory such a queue holds is the history
     * a user has committed and not yet had written** — a `CommittedResult` is two short strings, and
     * **500 rows is the cap, so a queue that outgrew the cap would be a bug in the eviction rather than
     * a property of the channel.** When the process dies the queue dies with it, and the answer to
     * "was that row lost?" is the same as it has always been for an unflushed value: a `=` that had not
     * reached the disk when the process was killed was never durable, and §3.7's history is not a
     * journal.
     *
     * **No replay, and that half did not change.** `replay = 0` was right before and is right now:
     * history is rebuilt from storage rather than from a buffer, so a rotation must not re-deliver a
     * row and write it twice. **`Channel.receiveAsFlow()` also does not replay, and unlike a shared
     * flow it is single-consumer** — which is the right shape for one history store, and which is the
     * cost if a second collector is ever added: the two would split the commits between them rather
     * than each seeing all of them. **There is one collector, in `CalculatorScreen`, for as long as
     * the calculator is composed** — and a commit cannot happen while it is not, because
     * `onAction` is reached only from that screen's own controls, so the gap between one collection
     * ending and the next beginning has nothing to lose.
     *
     * **`trySend` and not `emit`, and the return value is still discarded.** On an `UNLIMITED` channel
     * `trySend` cannot fail for want of room, so the return value carries no information this class
     * could act on; `onAction` is a UI callback and a `send` there would be a suspend call in the
     * wrong place. **`HistoryCommitTest` holds the queueing half — twenty commits against a collector
     * that is not running all deliver twenty** — and the buffer this replaced delivered one.
     */
    private val commits = Channel<CommittedResult>(Channel.UNLIMITED)

    /**
     * Part C's seam. **A collector must be subscribed before the `=` it wants to hear about** — see
     * [commits] for what is delivered, what is queued, and why both of those are decided.
     */
    val committed: Flow<CommittedResult> = commits.receiveAsFlow()

    /**
     * **Spec §6.2's load-bearing reduction, and the reason this constructor is not just an assignment.**
     *
     * **Nothing reduces on restore by itself**, so without this a user who typed `2+3*4`, rotated and did
     * not touch the screen would get the line back and an empty result — the calculation silently gone,
     * with no error and nothing to notice. That failure mode was invisible rather than loud, which is
     * exactly why it survived being written down as a feature.
     *
     * **[SetCursor] is the reduction, chosen because it is the only action that recomputes while
     * changing nothing but the caret.** It therefore derives `preview` without touching the expression,
     * the caret, the committed answer or any of the three settings — and it clamps the restored caret on
     * the way, which is free insurance. **Anything that recomputed would do instead; what mattered was
     * `result`, which no action but `commit` may write**, so the reduction had to be one that leaves it
     * alone, and a first cut that reached for `ReplaceExpression` would have had to argue the same thing.
     */
    init {
        onAction(CalculatorAction.SetCursor(_uiState.value.cursor))
    }

/**
     * The one way in, and the one way the state changes.
     *
     * **Reduce, publish, save, write through, emit — in that order.** The state is published before it
     * is saved so a collector can never see a state that is not yet recoverable; the write through comes
     * after both because it is derived from the two of them and has nothing to say until they agree;
     * and the commit is emitted last because it is a consequence of the reduction rather than part of
     * it. **[persist] and [writeThrough] are called here and nowhere else, and that is a claim rather
     * than an accident**: every field a user can change arrives as an action, including the ones a
     * future screen will add — a caret drag, a paste, a mode chosen from a selector — so one writer
     * covers them all. A second call to either somewhere would be a second place to forget one.
     *
     * **[before] is bound before the reduction and is the reason [writeThrough] can be a comparison
     * rather than a `when` over the action.** `CalculatorAction.SetAngleMode` names the unit, but the
     * `DEG/RAD` *key* on the display's action row arrives as an `InsertKey` whose flip happens inside
     * `CalculatorCore.reduceKey` — so an action-matched write-through would cover the Settings screen's
     * unit control and leave the calculator's own button, which is the one the user is holding.
     *
     * **Main thread only, and no test can see the alternative.** `_uiState`'s `value` is thread-safe,
     * but [persist] is unsynchronized and the [SavedStateHandle]'s backing map is a plain
     * `LinkedHashMap`; measured, its `set` touches a `MutableStateFlow` only if `getStateFlow` was
     * called, which this class never does, so there is not even a main-thread assertion to trip. Two
     * concurrent calls would interleave five writes and corrupt what `restoredRotation()` reads back.
     */
    fun onAction(action: CalculatorAction) {
        val before = _uiState.value
        val reduction = core.reduce(before, action, display)
        _uiState.value = reduction.state
        persist(reduction.state)
        writeThrough(before, reduction.state)
        reduction.committed?.let { commits.trySend(it) }
    }

    /**
     * §3.7's unit leaves the process through here, and it is the only place anything is written.
     *
     * **A comparison of the two states rather than a `when` over the action, and
     * `SettingsWriteThroughTest`'s second test is why.** The unit is reachable by two different actions
     * — `SetAngleMode` from the Settings screen, and `InsertKey(ANGLE_MODE)` whose flip belongs to
     * `CalculatorCore` — and only one of them names it. **A third arrival exists and is not an action
     * at all**: `initialState` sets the state from the file, which is why a *comparison* is also what
     * keeps construction from writing the five defaults over a file it has just read.
     *
     * **The change is handed over as a transform rather than as a value**, because `SettingsStore.update`
     * is a read-modify-write transaction and a whole `AppSettings` would carry four stale fields back
     * into it — the unit would be the only one of the five to survive. `SettingsWriter`'s KDoc is the
     * longer argument.
     *
     * **Nothing else is written through, and that is a decision with a reason on both sides.** The
     * tool is not one of §3.7's five — it is a *history* column in the spec's Room table — and it
     * already survives a rotation, because [persist] writes it to the rotation tier. **The theme and
     * the other three are written from the Settings screen, which is the one place a user changes a
     * setting without the calculator hearing a keystroke about it**; routing them through here would
     * mean every screen had to route every setting, and a setting changed in one of them would silently
     * depend on which screen was on top.
     */
    private fun writeThrough(before: CalculatorUiState, after: CalculatorUiState) {
        if (after.angleMode != before.angleMode) {
            writer.write { stored -> stored.copy(angleMode = after.angleMode) }
        }
    }

    /**
     * §3.7's precision and exact mode arrived from the file while this calculator was up, so the next
     * number is drawn at the new width.
     *
     * **Called by the screen and not by this class, and the direction is worth being exact about.**
     * The value comes from the settings tier, which this ViewModel does not observe and will not: it
     * starts no coroutine, deliberately, so that [committed] can exist and so that every test in this
     * project can drive the calculator without one. **So the composition delivers the value and this
     * class decides what to do with it** — the same division as [onAction] and its write through, and
     * not the `LaunchedEffect` mirror that was refused, which had the *composable* deciding a field.
     *
     * **The redraw is [CalculatorAction.SetCursor] and the reason is that this constructor already
     * uses it for the same purpose**: it recomputes the preview while touching nothing but the caret, so
     * the line, the caret, the committed answer and the tool all survive — and it goes through
     * [onAction], so there is still one writer rather than a second path that reaches the core.
     *
     * **An unchanged policy returns without recomputing, and that guard is load-bearing rather than
     * tidy.** A recompute clears `error`, so applying a display setting that had not changed would blank
     * a `RESULT_TOO_WIDE` the user was reading — several times a second, if the screen delivered the
     * settings on every recomposition. `SettingsDisplayTest` holds this.
     *
     * **[CalculatorUiState.result] is deliberately *not* redrawn, and
     * `SettingsDisplayTest`'s fourth test states why**: it is a record of what was on screen when the
     * user pressed `=`, and the only way to produce another is to commit again, which would rewrite the
     * line they were in the middle of typing.
     */
    fun applyDisplaySettings(settings: AppSettings) {
        val next = settings.displayPolicy()
        if (next == display) {
            return
        }
        display = next
        onAction(CalculatorAction.SetCursor(_uiState.value.cursor))
    }

    /**
     * The rotation tier's five values, as the handle describes them.
     *
     * **A `RotationTier` rather than a `CalculatorUiState`, and the difference is the settings tier's
     * existence.** This function's whole output is what the handle knows; the state that the screen ends
     * up with is [initialState]'s, and it takes this value *and* the settings. Returning a state here
     * would put the merge one call too far away to be a pure function of two things.
     *
     * **Five primitives rather than one serialised object**, per spec §6.2: a primitive needs no
     * `Parcelable` and no serializer, so there is nothing in the restore path that can fail to write,
     * and each field is separately readable here. **`preview` and `error` are absent on purpose** and the
     * class KDoc says why for each, **and so is the `2nd` latch**, which the panel owns and which a
     * saved bundle written before Task 6 may still carry under its old key — `restoredRotation` simply
     * does not read it, and the value in a bundle nothing reads is not state.
     *
     * **The two `valueOf` calls are the class KDoc's refusal, and `angleMode` leaves here only to be
     * overwritten** — see the two-tiers section there. It is read because the tier exists and a reader
     * has to be able to see the handle had an opinion; it is overwritten because a rotation must not
     * undo a deliberate change.
     */
    private fun restoredRotation(): RotationTier = RotationTier(
        expression = savedState[EXPRESSION] ?: "",
        cursor = savedState[CURSOR] ?: 0,
        result = savedState[RESULT],
        mode = savedState.get<String>(MODE)?.let { CalculatorMode.valueOf(it) } ?: CalculatorMode.BASIC,
        angleMode = savedState.get<String>(ANGLE)?.let { AngleMode.valueOf(it) } ?: AngleMode.DEGREES,
    )

    /**
     * Everything that survives the process, written from the state and only from the state.
     *
     * **Five assignments rather than one map, and `SavedStateHandle`'s map constructor is the reason.**
     * That constructor is a bare `putAll` with **no validation at all** — measured — so an unsaveable
     * value can sit in a handle happily and fail much later, inside the platform's `Bundle` at save time,
     * a long way from the write that put it there. The `set` operator validates every write against the
     * types a `Bundle` can carry, and a refusal arrives at the line that caused it. The keys are private
     * constants in the companion, so nothing else in the app writes them.
     *
     * **One of the six this used to write is gone, and the reason it leaves the key alone rather than
     * clearing it is worth one sentence.** `SECOND` was this class's own constant for the `2nd` latch, and
     * a bundle written by the Task 5 build still carries the string under it. **Nothing here writes it
     * any more and nothing reads it**, so an upgraded install restores cleanly, latches nothing, and
     **carries one stale key until the activity is finished with** — which is the cheapest possible
     * outcome, and cheaper than writing `false` over it on every keystroke for the life of the process.
     */
    private fun persist(state: CalculatorUiState) {
        savedState[EXPRESSION] = state.expression
        savedState[CURSOR] = state.cursor
        savedState[RESULT] = state.result
        savedState[MODE] = state.mode.name
        savedState[ANGLE] = state.angleMode.name
    }

    companion object {

        /**
         * The factory the screen hands to `viewModel()`, and **the reason this file's restore path is
         * not dead code**.
         *
         * **`createSavedStateHandle()` reads the handle off the [androidx.lifecycle.CreationExtras] the
         * provider was given**, which is the only handle wired to the saved-state registry. An earlier
         * version of this plan passed `SavedStateHandle()` — a fresh, empty handle of its own — so
         * nothing was ever restored, the constructor's reduction always started from an empty state, and
         * the whole feature was a dead path wearing a production claim. **`createSavedStateHandle` throws
         * unless the extras carry a registry owner, a store owner and the provider's own view-model key**,
         * which is the structural reason there is no way to write the cheap version and still compile.
         *
         * **[settings] is a parameter and not a captured read, so a factory built for one settings value
         * cannot be reused for another.** `MainActivity` holds the first frame until the file has been
         * read and then remembers this factory against the settings it read — so a settings value
         * changing later does not quietly rebuild the ViewModel with different preferences underneath a
         * calculation the user is in the middle of. **The display half of that is
         * [applyDisplaySettings] rather than a rebuilt ViewModel**, because `viewModel()` returns the
         * existing instance across a settings change and a fresh one would take the user's half-typed
         * line with it.
         *
         * **`viewModelFactory { initializer { … } }` rather than an anonymous
         * [ViewModelProvider.Factory]**: the DSL is the current form, it needs no `@Suppress("UNCHECKED_CAST")`
         * and no cast to be justified, and it puts the three things the ViewModel needs next to each other
         * where a reader can see that all of them come from outside.
         */
        fun factory(
            core: CalculatorCore,
            settings: AppSettings,
            writer: SettingsWriter,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { CalculatorViewModel(createSavedStateHandle(), core, writer, settings) }
        }

        /**
         * Prefixed, because these keys share a bundle with every other `SavedStateHandle` in the process
         * and a bare `expression` is a name another ViewModel could also be using.
         *
         * **A different namespace from the settings file's keys, on purpose.** They share no store — a
         * `Bundle` and a `preferences_pb` — so there is no collision to prevent; the prefixes say which
         * tier each belongs to, and `SettingsStoreKeys` holds the restart tier's five.
         *
         * **Five keys, and the sixth constant is deleted rather than left reading `false`.** `SECOND` was
         * `com.aion.calculator.secondActive`, written by Task 5 and read by nothing since Task 6. **A
         * private constant with no reader is the parameter-with-no-reader shape in its smallest form**, and
         * keeping the string would also keep the implication that something on this side of the module
         * boundary still knows about the latch. **A bundle written by the Task 5 build still carries that
         * key**, and `CalculatorViewModelTest` holds that such a handle restores to the ordinary default
         * state rather than throwing — which is the only thing that can be asserted about a value nothing
         * reads, and asserting it is better than asserting nothing.
         */
        private const val EXPRESSION = "com.aion.calculator.expression"
        private const val CURSOR = "com.aion.calculator.cursor"
        private const val RESULT = "com.aion.calculator.result"
        private const val MODE = "com.aion.calculator.mode"
        private const val ANGLE = "com.aion.calculator.angleMode"
    }
}
