package com.aion.calculator.history

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.CalculatorMode
import com.aion.calculator.core.CommittedResult
import com.aion.calculator.ui.CalculatorViewModel
import com.aion.calculator.viewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * `=` to a history row, driven through the ViewModel, **and the buffer that decides whether the `=`
 * arrives at all.**
 *
 * ## What "end to end" can mean here, and the part that stops at the door
 *
 * **The chain this file walks is real and is walked through the app's own seams**: the `InsertKey`
 * actions go into [CalculatorViewModel.onAction], the ViewModel's core hands back a
 * [CommittedResult], the ViewModel publishes it on [CalculatorViewModel.committed], the production
 * consumer [recordedBy] hands it to a sink, and the row is built by the production [HistoryRow.of]. **The
 * one step not walked is the SQL**, because `record` needs a database and `RoomOnJvmTest` measures why —
 * so what is asserted here is "the row that would have been inserted has these values", and the insert,
 * the eviction and the transaction are KDoc-guarded.
 *
 * **The two fixtures are the two halves of the seam, and the split is the point.** [recording]
 * subscribes to the ViewModel and does its own `collect`, so the first four tests hold the *queue*.
 * [recorded] collects through [recordedBy] — the function the screen calls — so the last two hold the
 * *path to the writer*. **A delete-it-and-see mutation is what found that the first four were not
 * enough: with only those, removing `CalculatorScreen`'s collector left every test green**, because a
 * queue with no subscriber still holds twenty commits for whoever collects next. `ScreenWiringTest` is
 * the third piece and holds the one binding a JVM suite cannot execute.
 *
 * **[viewModel] is the same fixture the rotation tests use**, so the ViewModel under test is a real one
 * reached the way Compose reaches it: a real `SavedStateHandle` off a real registry, not
 * `SavedStateHandle()`. **A hand-built ViewModel would be the "compiles, passes, and proves nothing"
 * shape `SavedStateHost`'s KDoc opens with.**
 */
class HistoryCommitTest {

    /**
     * **The row, end to end, with the values the user saw.**
     *
     * **`999+999` and `1,998` are the case that makes this able to fail.** The plain form is on the line
     * and the grouped form is the answer, and a row that re-derived either one would disagree with the
     * screen — `1,998` cannot be tokenized, and `CalculatorCommitTest` holds that the line is the plain
     * form precisely so the next keystroke works. **A history row is a record of the display, so both
     * strings here are the display's own.**
     */
    @Test
    fun `pressing equals produces a history row carrying what the user saw`() = recording { commits, vm ->
        press(
            vm,
            CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9,
            CalculatorKey.ADD,
            CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9,
        )
        press(vm, CalculatorKey.EQUALS)

        val row = HistoryRow.of(withTimeout(TIMEOUT) { commits.receive() }, FIXED)
        assertEquals("the expression as it was understood", "999+999", row.expression)
        assertEquals("the answer in the display's own form, regrouped", "1,998", row.result)
        assertEquals("and the mode it was computed in", CalculatorMode.BASIC.name, row.mode)
        assertEquals("the instant the store was given", FIXED, row.createdAt)
    }

    /**
     * **A keystroke writes no row, which is the totality claim on the seam and not a detail of it.**
     *
     * **Checked by absence with a timeout rather than by a count**, because a count of zero after the
     * keys would also be satisfied by a collector that was never subscribed — **and a collector that was
     * never subscribed is the exact failure `viewModel`'s fixture exists to make impossible.** The `=`
     * at the end is the control: it produces a row, so the absence before it is about the keys.
     */
    @Test
    fun `typing writes nothing, and the equals that follows proves the collector was listening`() =
        recording { commits, vm ->
            press(vm, CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3)
            nothingWaiting(commits)

            press(vm, CalculatorKey.EQUALS)
            val commit = withTimeout(TIMEOUT) { commits.receive() }
            assertEquals("2+3", commit.expression)
            assertEquals("5", commit.result)
        }

    /**
     * **The buffer, and this is the test that made the change necessary.**
     *
     * **Twenty `=` dispatched back to back, with nothing receiving until all twenty have been sent, and
     * twenty rows come out.** Part A measured the shape this replaced: a
     * `MutableSharedFlow(replay = 0, extraBufferCapacity = 1)` delivered **one** of three consecutive
     * commits against a slow collector, because the one slot was full and `tryEmit` does not wait. **The
     * burst is written so the old shape cannot pass it** — the test body never suspends while the twenty
     * are being sent, so the collector is not scheduled once in that window and the only way all twenty
     * arrive is a queue.
     *
     * **Why a history store may not drop a row, in one sentence**: the events *are* the product here,
     * and a bounded buffer converts "the user pressed `=` and nothing happened" into "the user pressed
     * `=` and the list is missing a row", with no error anywhere. **The residual of the shape that
     * replaced it is that the queue is unbounded** — bounded in practice by the 500-row cap the
     * eviction enforces, and lost entirely if the process dies before the insert, which is the answer an
     * unflushed value has always had.
     *
     * **The results are all different, and that is the other half.** `=` rewrites the line to the answer,
     * so the twenty commits are `5`, `55`, `555` and so on; a delivered value appearing twice would mean
     * the seam redelivered, and twenty distinct values is a check that does not care what they are.
     */
    @Test
    fun `twenty commits dispatched back to back all arrive, because history may not drop one`() =
        recording { commits, vm ->
            repeat(TWENTY) {
                press(vm, CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3, CalculatorKey.EQUALS)
            }

            val results = buildList {
                repeat(TWENTY) { add(withTimeout(TIMEOUT) { commits.receive() }.result) }
            }
            assertEquals("every commit arrived, and the buffer this replaced delivered one", TWENTY, results.size)
            assertEquals("the first is the first one made", "5", results.first())
            assertEquals(
                "and no commit arrived twice, which a replayed value would do",
                TWENTY,
                results.distinct().size,
            )
            nothingWaiting(commits)
        }

    /**
     * **The row the store is handed, built by the production consumer and asserted as a row.**
     *
     * **This is the test that closes the hole the ruling round found.** The four above drove their own
     * `collect` into a test-local channel, so they held the *queue* — and the screen's own consumer, the
     * one expression between a `=` and `history.record`, had no test at all: deleting it left all four
     * green. **This one drives [recordedBy], the function `CalculatorScreen` itself calls**, with a sink
     * that stands in for the store, and asserts the [HistoryRow] that arrives rather than a
     * [CommittedResult] in a test channel.
     *
     * **A recording sink and not a recording store, and that is forced rather than preferred.** A
     * `HistoryStore` needs a `HistoryDatabase` and `RoomOnJvmTest` measures that a real SQLite is
     * unreachable from this suite, **so the write itself cannot be executed here and pretending
     * otherwise would be the vacuous test this project names more than once.** The seam is therefore
     * split at [recordedBy]'s parameter: everything up to it is real production code under test, and
     * `ScreenWiringTest` holds the half that binds it to `history::record`.
     *
     * **The row is built with the production [HistoryRow.of] and a fixed instant**, so what is asserted
     * is the entity the database would receive — the same object the first test above builds, reached
     * here by the path the screen takes rather than by the test's own.
     */
    @Test
    fun `the row the store is handed arrives through the consumer the screen itself runs`() = recorded { rows, vm ->
        press(vm, CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9, CalculatorKey.ADD)
        press(vm, CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9, CalculatorKey.DIGIT_9, CalculatorKey.EQUALS)

        val row = withTimeout(TIMEOUT) { rows.receive() }
        assertEquals("carrying the plain expression the tokenizer can read back", "999+999", row.expression)
        assertEquals("and the regrouped answer the user saw", "1,998", row.result)
        assertEquals("the mode it was computed in", CalculatorMode.BASIC.name, row.mode)
        assertEquals("and the instant the store was handed it", FIXED, row.createdAt)
    }

    /**
     * **One write in flight at a time, and twenty commits still all arrive.**
     *
     * **This is the property the old fixture could not show, and it is the one that matters about a
     * disk.** The four tests above collect into an *unbounded channel*, so their consumer never
     * suspends and the twenty-commit test proves only that the queue did not drop. **The production
     * consumer awaits each write before taking the next**, because `HistoryStore.record` opens a Room
     * transaction — **so a sink that suspends is the honest stand-in for the write, and against it the
     * test can assert what the screen actually does: the second row is not started until the first has
     * finished, and the queue absorbs the difference.**
     *
     * **`inFlight` is the measurement and the maximum is the assertion.** A consumer that launched a
     * write per commit would show two or more, **and that is not a slower history — it is concurrent
     * transactions on one database**, which is exactly the thing the cap is enforced to prevent. **The
     * twenty commits are dispatched with nothing awaiting between them, so the queue is doing the
     * buffering and the sink is doing the pacing**, and the twenty distinct results say none was dropped
     * or duplicated on the way.
     */
    @Test
    fun `the writer is given one commit at a time, and a slow write still loses none`() = runBlocking {
        val vm = viewModel()
        val rows = Channel<HistoryRow>(Channel.UNLIMITED)
        var inFlight = 0
        var peak = 0
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            vm.committed.recordedBy { commit ->
                inFlight++
                peak = maxOf(peak, inFlight)
                // **The write's own duration, which is why this is not the unbounded-channel fixture
                // above: nothing here can be sent without being read.**
                delay(2)
                rows.send(HistoryRow.of(commit, FIXED))
                inFlight--
            }.collect { }
        }
        try {
            repeat(TWENTY) {
                press(vm, CalculatorKey.DIGIT_2, CalculatorKey.ADD, CalculatorKey.DIGIT_3, CalculatorKey.EQUALS)
            }
            val results = buildList { repeat(TWENTY) { add(withTimeout(TIMEOUT) { rows.receive() }.result) } }
            assertEquals("every commit reached the writer", TWENTY, results.size)
            assertEquals("and none of them twice", TWENTY, results.distinct().size)
            assertEquals("one write at a time, so Room is never asked for concurrent transactions", 1, peak)
        } finally {
            collector.cancel()
        }
    }

    /**
     * The same shape as [recording], **but collecting through [recordedBy] — the function
     * `CalculatorScreen` calls — and handing back the rows rather than the commits.**
     *
     * **This is the fixture that makes the difference between the two halves of this file, and it is
     * why both exist.** [recording] subscribes to `vm.committed` and does its own `collect`, so it holds
     * the ViewModel's queue and nothing past it; **that was sufficient while the screen's consumer was
     * an inline `collect` nobody tested, and it is the reason deleting that consumer changed nothing.**
     * This one runs the production pipeline with a sink standing in for `history.record`, so a test can
     * assert what the store is handed.
     *
     * **The sink builds the row with the production [HistoryRow.of] and a fixed instant**, which is
     * `HistoryStore.record`'s own first job — the only part of it a JVM suite can reach, since the SQL
     * behind it is not. **A `delay` in the sink rather than a bare send, so the write costs something the
     * way a Room transaction does** — see the test that reads `peak`.
     *
     * **Everything about the scope, the cancellation and the undispatched start is [recording]'s**, and
     * the reasons are the same: a `collect` on a queue that never closes never returns, and a normally
     * started child would not run until the parent suspends, which would leave the first `trySend` with
     * nothing subscribed.
     */
    private fun recorded(body: suspend (Channel<HistoryRow>, CalculatorViewModel) -> Unit) =
        runBlocking {
            val rows = Channel<HistoryRow>(Channel.UNLIMITED)
            val vm = viewModel()
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                vm.committed.recordedBy { commit ->
                    delay(WRITE_MILLIS)
                    rows.send(HistoryRow.of(commit, FIXED))
                }.collect { }
            }
            try {
                body(rows, vm)
            } finally {
                collector.cancel()
            }
        }

    /** Four `InsertKey` actions, which is every route a key takes. */
    private fun press(vm: CalculatorViewModel, vararg keys: CalculatorKey) {
        keys.forEach { vm.onAction(CalculatorAction.InsertKey(it)) }
    }

    /**
     * A ViewModel, a collector subscribed to it, and a body — **and the collector is cancelled in a
     * `finally`, which is not tidiness.**
     *
     * **`runBlocking` waits for its children, and a `collect` on a queue that never closes never
     * returns.** A collector launched as a child and left running therefore hangs the test at the end of
     * its body rather than failing it, which is exactly what happened the first time this file ran: four
     * green-looking tests and a build that never finished. `CalculatorViewModelTest`'s one test on this
     * seam cancels its collector by hand for the same reason.
     *
     * **`CoroutineStart.UNDISPATCHED` and not the default, and that is arithmetic rather than taste.**
     * Inside `runBlocking` a normally-started child does not run until the parent suspends, so the first
     * `trySend` would happen with nothing subscribed and every test here would be measuring the wrong
     * thing. **Undispatched runs the body to its first suspension — the `receive` inside `collect` —
     * before this function returns**, so the subscription is live before the first `onAction`.
     *
     * **The inner [Channel] is unbounded so this collector can never become the bottleneck the buffer
     * test is about.**
     */
    private fun recording(body: suspend (Channel<CommittedResult>, CalculatorViewModel) -> Unit) =
        runBlocking {
            val commits = Channel<CommittedResult>(Channel.UNLIMITED)
            val vm = viewModel()
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                vm.committed.collect { commits.send(it) }
            }
            try {
                body(commits, vm)
            } finally {
                collector.cancel()
            }
        }

    /**
     * Fails if anything at all is waiting, **checked by a short timeout rather than by a count.**
     *
     * **A count of zero would be satisfied by a broken collector**, and every use of this is an
     * assertion of absence — so the only trustworthy form is "wait a while and see". **The wait is short
     * because it is only ever reached when the answer is already true**; a commit that was going to
     * arrive has arrived long before. **A value that does arrive is a failure and not a count**, and the
     * message names it, because "expected one more thing" without saying what it was is the least
     * useful kind of red.
     *
     * **`withTimeoutOrNull` returning `null` is the pass case and the value is the failure**, which is
     * written the long way round on purpose: the first draft was `withTimeoutOrNull { …; throw … } == null`
     * and the compiler said so — "condition is always true", because a block whose last statement throws
     * has return type `Nothing` and `Nothing?` is always null. **The compiler was right about the code
     * and the code was still correct, which is the worst kind of warning to leave in a file.**
     */
    private suspend fun nothingWaiting(commits: Channel<CommittedResult>) {
        val extra = withTimeoutOrNull(QUIET) { commits.receive() }
        if (extra != null) {
            throw AssertionError("nothing else should have been published, and ${extra.expression} was")
        }
    }

    private companion object {
        const val TIMEOUT = 5_000L
        const val QUIET = 150L
        const val TWENTY = 20
        const val FIXED = 1_726_000_000_000L

        /**
         * What a row costs to write, and **why the value does not matter so much as being non-zero.**
         *
         * **It stands in for the Room transaction [HistoryStore.record] opens**, and the test that reads
         * `peak` only needs the write to take long enough for a second commit to be waiting behind it.
         * **2 ms against 20 commits is about 40 ms of a 5-second timeout**, so the headroom is two orders
         * of magnitude and the assertion is about ordering rather than about timing.
         */
        const val WRITE_MILLIS = 2L
    }
}
