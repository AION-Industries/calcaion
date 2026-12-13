package com.aion.calculator.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [UpdateThrottle] — when an automatic check may run, how long a snooze lasts, and when a
 * dismissed version stays dismissed.
 *
 * ## Why the throttle exists at all
 *
 * **An automatic check on every launch is a request to GitHub's API from every install, every
 * time the app opens** — the unauthenticated rate limit is shared per address, so a busy launch
 * loop spends other people's quota as well as its own. One automatic attempt per day is the
 * budget this file pins; a manual check from Settings is never throttled, because a user asking
 * is not the app nagging. That split — silent app, asking user — is the argument for the whole
 * type, and [UpdateChecker]'s KDoc carries the other half of it.
 *
 * **The boundary is asserted on both sides**: 23h59m blocked and exactly 24h allowed. Off-by-one
 * at a day boundary is invisible in any single run and is exactly what a boundary pair catches —
 * one assertion would pass under either `<` or `<=` on the wrong side.
 */
class UpdateThrottleTest {

    /**
     * `lastAttemptAt == 0` means "never attempted" — the store's own default — and the first ever
     * launch must be allowed, or no install would ever learn there is an update.
     */
    @Test
    fun `the first ever automatic check is allowed`() {
        assertTrue(UpdateThrottle.canAutoCheck(lastAttemptAt = 0L, now = NOW))
    }

    /** One minute short of a day since the last attempt: still inside the budget, still blocked. */
    @Test
    fun `an attempt 23 hours 59 minutes ago blocks the next one`() {
        val last = NOW - (DAY_MS - 60_000L)

        assertFalse(UpdateThrottle.canAutoCheck(lastAttemptAt = last, now = NOW))
    }

    /** Exactly one day later the budget has refilled — `>=`, not `>`, at the boundary. */
    @Test
    fun `an attempt exactly 24 hours ago allows the next one`() {
        assertTrue(UpdateThrottle.canAutoCheck(lastAttemptAt = NOW - DAY_MS, now = NOW))
    }

    /** An attempt at this very instant (same millisecond stamp, second launch): blocked. */
    @Test
    fun `an attempt at the same instant blocks`() {
        assertFalse(UpdateThrottle.canAutoCheck(lastAttemptAt = NOW, now = NOW))
    }

    /**
     * The clock moved backwards: `now < lastAttemptAt` would compute a negative elapsed time and
     * block auto-checks for as long as the clock stays wrong — potentially forever, if the device
     * was set forward and then corrected.
     *
     * **Allowed once, deliberately.** The caller re-stamps `lastAutoCheckAt = now`, so the wrong
     * far-future stamp is overwritten by the next attempt and the throttle resumes honestly. The
     * alternative — refusing until real time catches up with a stamp from the future — is a
     * permanent silent suppression bought with one clock correction.
     */
    @Test
    fun `a clock that moved backwards allows one check rather than blocking until the future arrives`() {
        assertTrue(UpdateThrottle.canAutoCheck(lastAttemptAt = NOW + DAY_MS, now = NOW))
    }

    /** Each snooze kind's exact endpoint, at a fixed `now` — the values [UpdateController] will write. */
    @Test
    fun `each snooze kind ends exactly its stated span after now`() {
        assertEquals(NOW + DAY_MS, UpdateThrottle.snoozeUntil(SnoozeKind.ONE_DAY, NOW))
        assertEquals(NOW + 3 * DAY_MS, UpdateThrottle.snoozeUntil(SnoozeKind.THREE_DAYS, NOW))
        assertEquals(NOW + 7 * DAY_MS, UpdateThrottle.snoozeUntil(SnoozeKind.ONE_WEEK, NOW))
    }

    /**
     * `NEXT_UPDATE` never expires on a timer: `Long.MAX_VALUE` means "not until a newer version
     * than the dismissed one exists", which [UpdateThrottle.isSuppressed] enforces by version
     * match rather than by the clock. A large finite span would eventually re-nag about the very
     * version the user refused to the end of time; `MAX_VALUE` states the intent in the value.
     */
    @Test
    fun `snoozing until the next update ends at Long_MAX_VALUE`() {
        assertEquals(Long.MAX_VALUE, UpdateThrottle.snoozeUntil(SnoozeKind.NEXT_UPDATE, NOW))
        assertEquals(
            "the next-update snooze does not depend on now at all",
            Long.MAX_VALUE,
            UpdateThrottle.snoozeUntil(SnoozeKind.NEXT_UPDATE, 0L),
        )
    }

    /**
     * Suppressed is a conjunction, and each conjunct is falsified separately below.
     *
     * **Version matches *and* `now < snoozeUntil`** — either one alone is a different feature:
     * version alone would suppress forever (that is what `NEXT_UPDATE` plus a *newer* remote
     * version is for), and time alone would suppress updates the user never dismissed. The
     * endpoint is exclusive: at `now == snoozeUntil` the snooze has expired by its own definition,
     * so the same version is offered again — asserted at equality, not only past it.
     */
    @Test
    fun `a version is suppressed only when it matches the dismissed one and the snooze has not expired`() {
        val until = NOW + DAY_MS

        assertTrue(
            "same version, snooze still running",
            UpdateThrottle.isSuppressed("1.2.0", until, "1.2.0", NOW),
        )
        assertFalse(
            "same version, but the snooze expired exactly now",
            UpdateThrottle.isSuppressed("1.2.0", until, "1.2.0", until),
        )
        assertFalse(
            "same version, long past the snooze",
            UpdateThrottle.isSuppressed("1.2.0", until, "1.2.0", until + DAY_MS),
        )
        assertFalse(
            "a newer version is not the dismissed one, however long the snooze",
            UpdateThrottle.isSuppressed("1.2.0", Long.MAX_VALUE, "1.3.0", NOW),
        )
        assertFalse(
            "nothing dismissed means nothing suppressed, even to Long_MAX_VALUE",
            UpdateThrottle.isSuppressed(null, Long.MAX_VALUE, "1.2.0", NOW),
        )
        assertFalse(
            "a zero snooze-until is already expired at any now",
            UpdateThrottle.isSuppressed("1.2.0", 0L, "1.2.0", NOW),
        )
    }

    private companion object {

        /** A fixed instant, so every boundary above is arithmetic rather than a race with the clock. */
        const val NOW: Long = 1_700_000_000_000L

        /** One day in milliseconds — the throttle's own unit, restated as a literal here on purpose. */
        const val DAY_MS: Long = 86_400_000L
    }
}
