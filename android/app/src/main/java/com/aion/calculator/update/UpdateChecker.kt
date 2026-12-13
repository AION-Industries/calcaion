package com.aion.calculator.update

/**
 * Where the latest-release JSON comes from, behind the one seam the checker needs.
 *
 * **The checker depends on this interface rather than on a concrete transport** so that its
 * decisions — parse, compare, throttle, stamp — are testable over a fake that returns fixture
 * text or throws a typed failure, while the real transport (a later task: an HTTP client on an
 * IO dispatcher, a device-boundary class like Room is in this module) implements the same two
 * lines of contract. The production edge is the only part of checking that cannot run here;
 * everything it feeds can.
 *
 * ## The contract, stated for the implementor
 *
 * Return the payload text, or throw [UpdateFetchException] with the reason already decided.
 * **Never throw a raw `IOException` (or an HTTP flavour of one) past this seam.** The transport
 * is the only layer that sees both the exception and the response context needed to name the
 * reason — `IOException` with no response is [FailureReason.NO_CONNECTION], 404 is
 * [FailureReason.NOT_FOUND], 403/429 is [FailureReason.RATE_LIMITED], any other non-200 is
 * [FailureReason.UNREACHABLE] — so a checker catching `IOException` itself would have to guess
 * the reason from less information than the transport held. [UpdateChecker] catching only
 * [UpdateFetchException] is what makes an unmapped failure loud (it propagates) instead of
 * mislabelled.
 */
interface LatestReleaseSource {
    /** The latest release's JSON text. Throws [UpdateFetchException] on any fetch failure. */
    suspend fun fetchLatestJson(): String
}

/**
 * The decision core of update checking: fetch, parse, compare — and, on the automatic path only,
 * throttle and snooze.
 *
 * ## Two entry points, two contracts
 *
 * **[checkNow] is the manual check (Settings → "Check for updates") and consults the store not
 * at all.** It fetches, parses (`null` → `Failed(MALFORMED)`), and compares (remote `<=`
 * running → [CheckResult.UpToDate], else [CheckResult.Available]). It never returns
 * [CheckResult.Suppressed]: a user who asks is answered, even about a version they previously
 * snoozed, because snoozing promised quiet from the *app*, not refusal of a direct question.
 * And it never stamps `lastAutoCheckAt`, because stamping is the automatic path's bookkeeping —
 * a manual check that consumed the throttle window would silently cancel the next launch's
 * automatic check as a side effect of the user once asking.
 *
 * **[autoCheck] is the launch-time check and honours the store**: throttled →
 * [CheckResult.Suppressed] without fetching; otherwise it stamps **before** fetching, then
 * behaves like [checkNow] except that an [CheckResult.Available] whose version is currently
 * snoozed ([UpdateThrottle.isSuppressed] over the stored dismissal) becomes
 * [CheckResult.Suppressed]. Every other outcome — up-to-date, failed with its reason — passes
 * through unchanged: the controller decides that only `Available` becomes visible state, and
 * this class's job is to report faithfully rather than to stay silent selectively.
 *
 * ## Why the stamp precedes the fetch
 *
 * **`store.lastAutoCheckAt = now` is written before the network is touched**, so the attempt is
 * recorded even when the fetch fails — and a failed attempt is precisely the one the throttle
 * must cover, or a flaky connection would retry on every launch all day. Stamping afterwards
 * would also race the failure path entirely: the stamp would be the line the exception skips.
 * `UpdateCheckerTest` observes the ordering through the fake source, which snapshots the store
 * at call time, rather than trusting this paragraph.
 *
 * ## What is not caught, on purpose
 *
 * **Only [UpdateFetchException] is caught, and only to copy its [FailureReason] into
 * [CheckResult.Failed].** Any other exception — a programming error, a fake's contract breach —
 * propagates. A blanket catch that manufactured a reason would turn bugs into plausible-looking
 * fetch failures, indistinguishable in the UI from a dropped connection, and undebuggable from
 * the report a user sends.
 */
class UpdateChecker(private val source: LatestReleaseSource, private val store: UpdateStateStore) {

    /**
     * The manual check: fetch, parse, compare — no store read, no store write, never suppressed.
     * See the class KDoc for why the manual path keeps its hands off the throttle state.
     */
    suspend fun checkNow(currentVersion: String): CheckResult = fetchParseCompare(currentVersion)

    /**
     * The automatic check: throttled or snoozed → [CheckResult.Suppressed]; otherwise stamp,
     * fetch, and report — with a snoozed `Available` demoted to [CheckResult.Suppressed].
     * The stamp is written before the fetch (see the class KDoc), including on the path where
     * the fetch then fails.
     */
    suspend fun autoCheck(currentVersion: String, now: Long): CheckResult {
        if (!UpdateThrottle.canAutoCheck(store.lastAutoCheckAt, now)) {
            return CheckResult.Suppressed
        }
        store.lastAutoCheckAt = now

        val result = fetchParseCompare(currentVersion)
        val available = result as? CheckResult.Available ?: return result
        return if (
            UpdateThrottle.isSuppressed(
                dismissedVersion = store.dismissedVersion,
                snoozeUntil = store.snoozeUntil,
                remoteVersion = available.release.version,
                now = now,
            )
        ) {
            CheckResult.Suppressed
        } else {
            result
        }
    }

    /**
     * The shared core of both entry points: fetch (an [UpdateFetchException] becomes
     * [CheckResult.Failed] with its reason), parse (`null` becomes `Failed(MALFORMED)`), compare
     * (remote at or behind [currentVersion] is [CheckResult.UpToDate], ahead is
     * [CheckResult.Available]). Kept private and singular so the manual and automatic paths can
     * never drift into two subtly different checks.
     */
    private suspend fun fetchParseCompare(currentVersion: String): CheckResult {
        val json = try {
            source.fetchLatestJson()
        } catch (failure: UpdateFetchException) {
            return CheckResult.Failed(failure.reason)
        }

        val release = parseLatestRelease(json) ?: return CheckResult.Failed(FailureReason.MALFORMED)

        return if (compareVersions(release.version, currentVersion) <= 0) {
            CheckResult.UpToDate
        } else {
            CheckResult.Available(release)
        }
    }
}
