package com.aion.calculator.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [UpdateChecker] over a fake [LatestReleaseSource] and an in-memory [UpdateStateStore].
 *
 * ## Why the checker is worth a file of its own
 *
 * **The checker is the only place the three pure decisions meet in sequence** — fetch, parse,
 * compare — and the only place the throttle is enforced, so its tests are about the *order* of
 * operations rather than any one of them. [`autoCheck` stamps before it fetches] is the ordering
 * claim this file exists to pin: a stamp written afterwards would be lost when the fetch throws,
 * and the next launch would retry inside the throttle window the stamp was meant to enforce. The
 * fake source records the store's stamp at the moment it is called, which is what makes
 * "before" an observation rather than an assumption about the code.
 *
 * **Manual and automatic are different contracts sharing one core.** `checkNow` ignores the
 * store entirely (the user asked; the answer is never suppressed and never throttled), while
 * `autoCheck` may return `Suppressed` without the network being touched at all. Both halves are
 * asserted against the same snoozed store below, so the split cannot drift into one method
 * accidentally gaining the other's manners.
 */
class UpdateCheckerTest {

    /** A newer remote version is `Available`, carrying the parsed release whole. */
    @Test
    fun `a newer remote version is available to a manual check`() = runBlocking {
        val checker = UpdateChecker(source = FakeSource(json = FIXTURE), store = FakeStore())

        val result = checker.checkNow(currentVersion = "1.1.0")

        assertEquals("1.2.0", (result as? CheckResult.Available)?.release?.version)
        assertEquals("calcaion-1.2.0.apk", (result as? CheckResult.Available)?.release?.apkAsset?.name)
    }

    /** The remote tag equals the running version: `UpToDate`, by comparison, not by string. */
    @Test
    fun `an equal remote version is up to date`() = runBlocking {
        val checker = UpdateChecker(source = FakeSource(json = FIXTURE), store = FakeStore())

        assertEquals(CheckResult.UpToDate, checker.checkNow(currentVersion = "1.2.0"))
    }

    /** A remote older than the running build is also `UpToDate` — the comparison is `<= 0`. */
    @Test
    fun `an older remote version is up to date, never a downgrade offer`() = runBlocking {
        val checker = UpdateChecker(source = FakeSource(json = FIXTURE), store = FakeStore())

        assertEquals(CheckResult.UpToDate, checker.checkNow(currentVersion = "9.9.9"))
    }

    /**
     * A transport failure arrives as the typed [FailureReason] it was thrown with — the checker
     * maps [UpdateFetchException] and lets nothing raw escape.
     *
     * **`RATE_LIMITED` is chosen, not `NO_CONNECTION`**: the mapping claim is that the reason
     * survives the mapping unchanged, and a reason-specific assertion catches a blanket mapping
     * to one fixed reason in a way a generic "is Failed" would not.
     */
    @Test
    fun `a fetch failure is reported with its own reason`() = runBlocking {
        val checker = UpdateChecker(
            source = FakeSource(failure = UpdateFetchException(FailureReason.RATE_LIMITED)),
            store = FakeStore(),
        )

        assertEquals(
            CheckResult.Failed(FailureReason.RATE_LIMITED),
            checker.checkNow(currentVersion = "1.1.0"),
        )
    }

    /** Unparsable JSON is `Failed(MALFORMED)` — the parser's `null` given its user-facing name. */
    @Test
    fun `unparsable json is a malformed failure`() = runBlocking {
        val checker = UpdateChecker(source = FakeSource(json = "not json at all"), store = FakeStore())

        assertEquals(
            CheckResult.Failed(FailureReason.MALFORMED),
            checker.checkNow(currentVersion = "1.1.0"),
        )
    }

    /**
     * `autoCheck` stamps `lastAutoCheckAt = now` **before** fetching.
     *
     * **Observed, not inferred**: the fake source snapshots the store's stamp when it is called,
     * and the snapshot must already be `NOW`. Stamping after the fetch would leave this snapshot
     * at the initial `0` — and, worse, would leave the store unstamped entirely when the fetch
     * throws, reopening the throttle window on the very failure the stamp protects against.
     */
    @Test
    fun `an automatic check stamps the store before it fetches`() = runBlocking {
        val store = FakeStore()
        var stampSeenBySource: Long? = null
        val source = FakeSource(json = FIXTURE, onFetch = { stampSeenBySource = store.lastAutoCheckAt })
        val checker = UpdateChecker(source = source, store = store)

        val result = checker.autoCheck(currentVersion = "1.1.0", now = NOW)

        assertEquals("the source was called after the stamp, not before it", NOW, stampSeenBySource)
        assertEquals(NOW, store.lastAutoCheckAt)
        assertTrue("and the check itself still completes normally", result is CheckResult.Available)
    }

    /**
     * Inside the throttle window an automatic check is `Suppressed` **without touching the
     * network**: the source's call count is the assertion, because a suppressed result that had
     * fetched anyway would spend the quota the throttle exists to save.
     */
    @Test
    fun `a throttled automatic check is suppressed without fetching`() = runBlocking {
        val store = FakeStore(lastAutoCheckAt = NOW)
        val source = FakeSource(json = FIXTURE)
        val checker = UpdateChecker(source = source, store = store)

        val result = checker.autoCheck(currentVersion = "1.1.0", now = NOW + 1_000L)

        assertEquals(CheckResult.Suppressed, result)
        assertEquals("the network was not touched", 0, source.calls)
    }

    /**
     * The snooze split, on one store: automatic checks honour a dismissed version still inside
     * its snooze; a manual check against the same store offers the same release again.
     *
     * **Snoozing is a promise about automatic behaviour only.** The user who opens Settings and
     * asks "check for updates" has un-snoozed by asking, and a manual check that answered
     * `Suppressed` would be the app refusing to answer a direct question — the mirror image of
     * the nagging the snooze exists to prevent.
     */
    @Test
    fun `a snoozed version suppresses the automatic check but not the manual one`() = runBlocking {
        val store = FakeStore(
            dismissedVersion = "1.2.0",
            snoozeUntil = NOW + DAY_MS,
        )
        val checker = UpdateChecker(source = FakeSource(json = FIXTURE), store = store)

        assertEquals(
            CheckResult.Suppressed,
            checker.autoCheck(currentVersion = "1.1.0", now = NOW),
        )
        assertTrue(
            "the manual check still offers the snoozed release",
            checker.checkNow(currentVersion = "1.1.0") is CheckResult.Available,
        )
    }

    /**
     * Once the snooze has expired, the same version is offered automatically again — the
     * conjunction's time half lapsing, as [UpdateThrottleTest] pins at the unit level and this
     * file pins end-to-end through the checker.
     */
    @Test
    fun `an expired snooze lets the automatic check offer the version again`() = runBlocking {
        val store = FakeStore(
            dismissedVersion = "1.2.0",
            snoozeUntil = NOW, // expires exactly at NOW: now < snoozeUntil is already false
        )
        val checker = UpdateChecker(source = FakeSource(json = FIXTURE), store = store)

        assertTrue(checker.autoCheck(currentVersion = "1.1.0", now = NOW) is CheckResult.Available)
    }

    /**
     * A manual check writes nothing to the store.
     *
     * **The manual path does not stamp** — stamping is the automatic path's bookkeeping, and a
     * manual check that consumed the throttle window would make the next launch's automatic
     * check silently not happen because the user once asked. Asserted on the stamp's value
     * rather than its absence of change-detection, so the claim is readable in the failure text.
     */
    @Test
    fun `a manual check does not stamp the automatic throttle`() = runBlocking {
        val store = FakeStore()
        val checker = UpdateChecker(source = FakeSource(json = FIXTURE), store = store)

        checker.checkNow(currentVersion = "1.1.0")

        assertEquals("still the never-attempted stamp", 0L, store.lastAutoCheckAt)
    }

    /**
     * In-memory [UpdateStateStore]: plain vars, because the contract under test is who writes
     * which field when — the durable [SharedPreferencesUpdateStateStore] landing in the next task
     * is that same contract over a file, tested at its own boundary.
     */
    private class FakeStore(
        override var lastAutoCheckAt: Long = 0L,
        override var dismissedVersion: String? = null,
        override var snoozeUntil: Long = 0L,
    ) : UpdateStateStore

    /**
     * A [LatestReleaseSource] that returns [json], throws [failure], counts its calls, and runs
     * [onFetch] at call time — the hook that turns "stamps before fetching" into an observation.
     */
    private class FakeSource(
        private val json: String? = null,
        private val failure: UpdateFetchException? = null,
        private val onFetch: (() -> Unit)? = null,
    ) : LatestReleaseSource {

        var calls: Int = 0
            private set

        override suspend fun fetchLatestJson(): String {
            calls++
            onFetch?.invoke()
            failure?.let { throw it }
            return checkNotNull(json) { "FakeSource was given neither json nor failure" }
        }
    }

    private companion object {

        /** A fixed instant for every stamp assertion; the throttle's day is restated as a literal. */
        const val NOW: Long = 1_700_000_000_000L
        const val DAY_MS: Long = 86_400_000L

        /** The smallest payload the parser accepts for a `1.2.0` release with both assets. */
        val FIXTURE = """
            {
              "tag_name": "v1.2.0",
              "body": "Notes.",
              "assets": [
                {"name": "calcaion-1.2.0.apk", "browser_download_url": "https://example.invalid/calcaion-1.2.0.apk", "size": 4567890},
                {"name": "calcaion-1.2.0.apk.sha256", "browser_download_url": "https://example.invalid/calcaion-1.2.0.apk.sha256", "size": 64}
              ]
            }
        """.trimIndent()
    }
}
