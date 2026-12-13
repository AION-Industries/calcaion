package com.aion.calculator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.ConvertCore
import com.aion.calculator.core.ConvertUiState
import com.aion.calculator.core.SettledConversion
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The converter screen's state, the one writer of it, and the two rows that leave it.
 *
 * ## It starts no coroutine, and that is what lets [settled] be a channel at all
 *
 **A core that pushed to a flow would need a scope and would stop being drivable from a JVM suite**, so
 [ConvertCore] hands its row back *on the state* and this class queues it. **That is
 [CalculatorViewModel]'s arrangement for [committed] applied to the converter's settled row, and the two are
 the same decision**: the reducer is a pure function and the effect is somebody else's.
 *
 ## There are **two** channels, and one of them is `Unit`
 *
 **A conversion settles in two ways and they are not the same event.** [committed] carries a row whose
 identity pair has *ended* — a category switch, a source-unit change, a swap — **and the screen writes it
 immediately**, because the field that follows belongs to a different row and a delay would have nothing
 left to attach it to. **[debounced] carries the row the *current* field describes**, and the screen delays
 it by [com.aion.calculator.history.CONVERSION_SETTLE_DELAY_MS] — **which is what makes "one row per settled
 conversion, not per keypress" true without a commit gesture, and it is the whole of §9.1.**
 *
 **An `Event<SettledConversion?>` would have been one channel and a null, and the null is why not:** the
 debounced row is null whenever the field is empty, **so a null is the ordinary case on the debounced side and
 a rare case on the committed side** — and a single nullable channel could not say which. **Two channels of
 different shapes is the shape the two rules actually have.**
 *
 ## The debounce is the screen's and not this class's, and that is where the argument is
 *
 **This class holds no scope, so it cannot debounce on its own** — and a `Job` cancelled and restarted by a
 `MutableStateFlow` would put a coroutine in the one class whose virtue is that the reducer is reachable from
 a JVM suite. **The screen's `LaunchedEffect(state.debounced)` restarts when the row changes, so the delay
 * *is* the debounce and it is interruptible by construction**, and the composition owns the subscription
 * exactly as `CalculatorScreen`'s commit collector owns its own.
 *
 ## What is **not** saved across a rotation, and why that is Batch 1's accepted cost rather than an oversight
 *
 **Nothing is written to a `SavedStateHandle` in this build.** `CalculatorViewModel` persists five primitives
 and the converter persists none, **so a rotation loses the conversion in progress while keeping the
 calculator's line.** **The asymmetry is real and it is deliberate for Batch 1**: the converter's state is
 fully derivable from four values (a category id and two unit symbols plus the field), **so restoring it is a
 four-key persistence block with no design question in it** — whereas the alternative, restoring the *category*
 as a string, would reintroduce the one hazard [ConvertCore.selectSourceUnit]'s KDoc refuses, that a stored
 symbol an older table no longer lists has to be survivable. **The honest statement is that this is a gap and
 it is I-shaped work for Batch 2, not a decision the spec made.**
 */
internal class ConvertViewModel(
    private val core: ConvertCore,
) : ViewModel() {

    /**
     * The state, **reduced once in `init` so that the first frame is derived rather than empty.**
     *
     **The reduction is [ConvertAction.SelectCategory] on the opening category, and it has to be one of the
     * existing arms rather than a special "hydrate" action** — because the state it produces is
     * indistinguishable from the one a user pressing the chip would produce, **and a state that could only be
     * reached one way would be a second answer to "what does a fresh converter look like".** It costs one
     * conversion of zero across seventeen units, which §9.1's empty-field rule then declines to record.
     */
    private val _uiState = MutableStateFlow(initial())

    /** The screen's only input. */
    val uiState: StateFlow<ConvertUiState> = _uiState.asStateFlow()

    /**
     * A row that must be written **now**, because the identity pair it was keyed on has ended.
     *
     * **[Channel.UNLIMITED] for [CalculatorViewModel]'s reason, restated because the reasoning transfers
     * exactly.** A `SharedFlow`'s buffer is a *notification* buffer and its guarantee is bounded by
     * construction because the emitter must never block — **which is the wrong trade for a consumer whose
     * duration is not bounded by anything in this class.** A bounded buffer converts "the user switched
     * units and nothing was recorded" into "the history is missing a row", **with no error anywhere.**
     */
    private val settledRows = Channel<SettledConversion>(Channel.UNLIMITED)

    /** A row whose identity pair has ended, for the screen to write immediately. See the class KDoc. */
    val committed: Flow<SettledConversion> = settledRows.receiveAsFlow()

    /**
     * The row the current field describes, **or null while the field is empty.**
     *
     **A `Channel` and not a `StateFlow` of a nullable, and the reason is that the screen needs to
     * *re-observe the same value*.** A `StateFlow` collapses a re-emission of the same value, **and
     * re-emitting is exactly what a settled write must not do** — after a source-unit change the debounced
     * row for the new pair is a *different* row, so a `StateFlow` would deliver it; **but a write that has to
     * happen again because the user paused twice on the same text would be dropped by one**, and dropping a
     * pause is not an event this app can explain.
     */
    private val debouncedRows = Channel<SettledConversion?>(Channel.UNLIMITED)

    /** See [debouncedRows]. The screen delays each row by the settle delay before writing it. */
    val debounced: Flow<SettledConversion?> = debouncedRows.receiveAsFlow()

    /** The state the converter opens on, and it is the catalog's answer rather than a copy. See the class KDoc. */
    private fun initial(): ConvertUiState = core.reduce(
        ConvertUiState(),
        ConvertAction.SelectCategory(
            com.aion.calculator.core.DEFAULT_CATEGORY_ID,
        ),
    ).state

    /**
     * The one way in, and the one way the state changes.
     *
     **Reduce, publish, then emit the row — in that order, and the order is the whole of it.** The state is
     * published before either row is queued, **so a collector can never see a state whose row has already
     * been written** — a history row that arrives before the figure that produced it would be a row about
     * something the user has not seen yet.
     *
     **[didSettle] is read rather than [ConvertUiState.settled]**, and the difference is a real one: the
     * state keeps its last settled row so a recomposition can still see it, **and re-queueing it would write
     * the same row twice.** The flag says "this reduction produced a new one"; the field says what the last
     * one was.
     *
     **Main thread only, for [CalculatorViewModel.onAction]'s reason**: `_uiState`'s `value` is thread-safe
     * and this class has no other mutable state, **so two concurrent calls could interleave a reduce and a
     * publish and leave the state one action behind the channel.**
     */
    fun onAction(action: ConvertAction) {
        val reduction = core.reduce(_uiState.value, action)
        _uiState.value = reduction.state
        if (reduction.didSettle) {
            reduction.state.settled?.let { settledRows.trySend(it) }
        }
        reduction.state.pending?.let { debouncedRows.trySend(it) }
    }

    companion object {

        /**
         * The factory the screen hands to `viewModel()`, **and the reason this file's restore path is not
         * dead code by omission.**
         *
         * **`viewModelFactory { initializer { … } }` rather than an anonymous
         * [ViewModelProvider.Factory]:** the DSL is the current form, it needs no
         * `@Suppress("UNCHECKED_CAST")` and no cast to be justified, **and it puts the one thing this
         * ViewModel needs next to it where a reader can see that it comes from outside** — which is
         * [CalculatorViewModel.factory]'s arrangement, minus the `SavedStateHandle` that this class does not
         * take.
         *
         * **No `settings` parameter, and that is the honest asymmetry with the calculator's factory.** The
         * converter's figures are formatted at `unit.displaySignificant` and §10 says so, **so there is no
         * setting for this factory to close over and no way for one to be silently ignored.**
         */
        fun factory(core: ConvertCore): ViewModelProvider.Factory = viewModelFactory {
            initializer { ConvertViewModel(core) }
        }
    }
}