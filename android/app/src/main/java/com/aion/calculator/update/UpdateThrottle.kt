package com.aion.calculator.update

import android.content.Context
import android.content.SharedPreferences

/**
 * How long a dismissed update stays dismissed, and the four spans the dialog offers for it.
 *
 * **The span is the user's choice, offered at the moment they dismiss** — the dialog's "Later"
 * button lists these four, and this enum is the list. [NEXT_UPDATE] is the honest form of "stop
 * asking me about this version": it never expires on a timer, and [UpdateThrottle.isSuppressed]
 * ends it by *version* (a newer release than the dismissed one is offered) rather than by clock.
 * A finite span under the same label would eventually re-nag about the very version refused, and
 * the arithmetic in [UpdateThrottle.snoozeUntil] states that intent by returning `Long.MAX_VALUE`
 * rather than merely being large.
 */
enum class SnoozeKind {
    /** Remind again tomorrow — one day from the dismissal instant. */
    ONE_DAY,

    /** Remind again in three days. */
    THREE_DAYS,

    /** Remind again in one week. */
    ONE_WEEK,

    /**
     * Do not remind about this version again; remind only when a newer one is published.
     *
     * Encoded as `Long.MAX_VALUE` (see [UpdateThrottle.snoozeUntil]) and ended by the version
     * match in [UpdateThrottle.isSuppressed], never by the clock reaching it.
     */
    NEXT_UPDATE,
}

/**
 * The throttle and snooze arithmetic: when an automatic check may run, and when a dismissed
 * version stays dismissed.
 *
 * ## Why a daily budget for automatic checks
 *
 * **An automatic check on every launch is a request to GitHub's API from every install on every
 * open**, against an unauthenticated rate limit shared per address — an app that checked hourly
 * would spend other people's quota too. One automatic attempt per day is the budget. A manual
 * check is never throttled (that split lives in `UpdateChecker`, which simply does not consult
 * this object on the manual path), because a user asking is not the app nagging: the throttle
 * exists to quiet the app, not to refuse the user.
 *
 * ## The three ways [canAutoCheck] says yes
 *
 * - **`lastAttemptAt == 0`** — the store's never-attempted default. The first launch must be
 *   allowed, or no install would ever learn of an update.
 * - **`now - lastAttemptAt >= 1 day`** — the budget refilled. `>=`, asserted at exactly 24h in
 *   `UpdateThrottleTest`, because `<` vs `<=` at a day boundary is invisible in any single run.
 * - **`now < lastAttemptAt`** — the clock moved backwards. Elapsed time is then negative and a
 *   naive check would block automatic updates until real time caught up with a stamp from the
 *   future — potentially forever after one clock correction. Allowing the check once is safe
 *   because the caller re-stamps to `now`, overwriting the wrong future stamp; the alternative
 *   is a permanent silent suppression bought with a single clock change.
 *
 * ## Suppression is a conjunction
 *
 * **[isSuppressed] requires the version to match *and* `now < snoozeUntil`.** Either half alone
 * is a different (wrong) feature: version alone would suppress forever — which is what
 * `NEXT_UPDATE` is for, ended by a *newer* version not matching — and time alone would suppress
 * releases the user never dismissed. The version test is exact string equality against the stored
 * dismissal, which [ReleaseInfo.version] and the store's writer both produce in the same stripped
 * form, so equality is identity of the dismissed release rather than a numeric-equivalence
 * judgement this function would otherwise have to invent. The endpoint is exclusive: at
 * `now == snoozeUntil` the snooze has expired by its own definition and the same version is
 * offered again.
 *
 * **Pure functions of the three stored values, taking `now` as an argument** — never reading a
 * clock of their own — so every boundary above is testable arithmetic and exactly one caller
 * (the controller) decides what "now" is.
 */
object UpdateThrottle {

    /** One day in milliseconds: the automatic-check budget and the snooze unit are the same span. */
    private const val DAY_MS: Long = 86_400_000L

    /**
     * Whether an automatic check may run now, given when the last attempt was stamped.
     * See the object KDoc for the three yes-cases, backwards clock included.
     */
    fun canAutoCheck(lastAttemptAt: Long, now: Long): Boolean {
        if (lastAttemptAt == 0L) return true
        if (now < lastAttemptAt) return true
        return now - lastAttemptAt >= DAY_MS
    }

    /** The instant a snooze of [kind] taken at [now] expires. [SnoozeKind.NEXT_UPDATE] never does. */
    fun snoozeUntil(kind: SnoozeKind, now: Long): Long = when (kind) {
        SnoozeKind.ONE_DAY -> now + DAY_MS
        SnoozeKind.THREE_DAYS -> now + 3 * DAY_MS
        SnoozeKind.ONE_WEEK -> now + 7 * DAY_MS
        SnoozeKind.NEXT_UPDATE -> Long.MAX_VALUE
    }

    /**
     * Whether [remoteVersion] is the dismissed version still inside its snooze.
     *
     * [dismissedVersion] is `null` when nothing has ever been dismissed, which is never
     * suppressed — including against a [snoozeUntil] of `Long.MAX_VALUE` left over in the store.
     */
    fun isSuppressed(
        dismissedVersion: String?,
        snoozeUntil: Long,
        remoteVersion: String,
        now: Long,
    ): Boolean =
        dismissedVersion != null && dismissedVersion == remoteVersion && now < snoozeUntil
}

/**
 * The updater's durable state, as three plain values with a synchronous contract.
 *
 * **Three `var`s, read and written inline, rather than a `Flow`** — because every consumer makes
 * an immediate decision (may I check? is this version dismissed? stamp this attempt) at a moment
 * it already holds the values, and a flow would add a collection lifecycle to decisions that are
 * point-in-time. The durable implementation (the `SharedPreferences` store appended to this file
 * by a later task) satisfies the same synchronous contract with `apply()` writes; the checker and
 * controller cannot tell which backing store they hold, which is what lets this package's tests
 * drive them over an in-memory fake.
 *
 * ## The defaults are load-bearing, and mean the same thing in every implementation
 *
 * - [lastAutoCheckAt] `0` — never attempted. [UpdateThrottle.canAutoCheck] treats it as "allowed".
 * - [dismissedVersion] `null` — nothing dismissed, so nothing is ever suppressed.
 * - [snoozeUntil] `0` — no snooze running; any real `now` is past it.
 *
 * An implementation that defaults any of these differently (an empty string for the version, a
 * `-1` stamp) would quietly break the throttle's first-launch cases, which is why the meanings
 * are stated here, on the interface both implementations share.
 */
interface UpdateStateStore {
    /** When the last automatic check was attempted, stamped *before* that attempt fetched. */
    var lastAutoCheckAt: Long

    /** The version the user dismissed, in [ReleaseInfo.version] form, or `null` if none. */
    var dismissedVersion: String?

    /** When the current dismissal's snooze expires; `Long.MAX_VALUE` for "until the next update". */
    var snoozeUntil: Long
}

/**
 * The durable [UpdateStateStore]: three values in their own `SharedPreferences` file.
 *
 * **This class is the device boundary appended to a pure file, and it knows it.** Everything
 * above it in this file — the throttle arithmetic and the store contract — is pure Kotlin that
 * JVM tests drive over an in-memory fake; this implementation is the one place the file touches
 * Android, and it is confined to the three accessors below. The split is deliberate rather than
 * tidy: the contract ([UpdateStateStore]) states what the defaults *mean*, and this class is
 * merely where those meanings are persisted, so appending it here keeps the meaning and its
 * storage on facing pages instead of in two files a reader must reconcile.
 *
 * ## Why `SharedPreferences` and not the DataStore this app already uses for settings
 *
 * **The contract is three synchronous `var`s, read and written inline at a decision point** —
 * "may I check?", "is this version dismissed?", "stamp this attempt" — and `SharedPreferences`
 * is the platform store that answers synchronously from its in-memory map. DataStore is a
 * `Flow`: honouring this contract over it would mean either blocking a thread on `runBlocking`
 * for every read, or caching a collected snapshot that lags the last write — a throttle stamp
 * read back stale on the very next launch decision. The settings store needed a reactive
 * surface because the UI observes it; nothing observes a throttle stamp, it is only consulted.
 * Two stores for two shapes of state, each chosen for its reader.
 *
 * ## Why `apply()` and not `commit()`
 *
 * **`apply()` updates the in-memory map synchronously and writes to disk asynchronously** —
 * which is exactly the durability these three values need. A stamp lost to a process death
 * before the flush costs one early automatic re-check (the throttle's daily budget, spent a
 * little sooner), never correctness: no snooze is *gained* by a lost write, and the worst case
 * of a lost dismissal is one re-offered dialog. `commit()` would buy stronger guarantees these
 * values do not need at the price of disk I/O on the caller's thread — which, on the
 * launch-time automatic check, is the main thread.
 *
 * ## The defaults and the stored forms are the contract's, copied exactly
 *
 * **[lastAutoCheckAt] defaults to `0`, [dismissedVersion] to `null`, [snoozeUntil] to `0`** —
 * the meanings the interface KDoc states, because [UpdateThrottle.canAutoCheck] treats `0` as
 * "never attempted, allowed" and an implementation defaulting differently would break the
 * first-launch cases the pure tests pin. **[dismissedVersion] is persisted verbatim**: the
 * writer upstream stores [ReleaseInfo.version]'s stripped form (`"1.2.0"`, no leading `v`), and
 * this store applies no transformation of its own — adding or stripping a `v` here would make
 * the stored string disagree with the `remoteVersion` [UpdateThrottle.isSuppressed] compares
 * it against, and a snoozed version would be re-offered despite the user's dismissal. A `null`
 * dismissal **removes** the key rather than writing a null value, so absence in the file is
 * absence in fact and `getString`'s `null` default is the only path back. The context is
 * reduced to `applicationContext` because a store remembered for the process's life must not
 * hold an activity hostage past its own lifetime.
 */
class SharedPreferencesUpdateStateStore(context: Context) : UpdateStateStore {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Stamped before an automatic attempt fetches; `0` (the default) means never attempted. */
    override var lastAutoCheckAt: Long
        get() = prefs.getLong(KEY_LAST_AUTO_CHECK_AT, 0L)
        set(value) {
            prefs.edit().putLong(KEY_LAST_AUTO_CHECK_AT, value).apply()
        }

    /** The dismissed version in [ReleaseInfo.version] form, persisted verbatim, or absent. */
    override var dismissedVersion: String?
        get() = prefs.getString(KEY_DISMISSED_VERSION, null)
        set(value) {
            val editor = prefs.edit()
            if (value == null) {
                editor.remove(KEY_DISMISSED_VERSION)
            } else {
                editor.putString(KEY_DISMISSED_VERSION, value)
            }
            editor.apply()
        }

    /** When the dismissal's snooze expires; `0` (the default) means no snooze is running. */
    override var snoozeUntil: Long
        get() = prefs.getLong(KEY_SNOOZE_UNTIL, 0L)
        set(value) {
            prefs.edit().putLong(KEY_SNOOZE_UNTIL, value).apply()
        }

    private companion object {

        /** This store's prefs file, named for the feature so it is findable in the app's data. */
        const val PREFS_NAME = "calcaion_updater"

        /** Key for [lastAutoCheckAt]. */
        const val KEY_LAST_AUTO_CHECK_AT = "last_auto_check_at"

        /** Key for [dismissedVersion]. */
        const val KEY_DISMISSED_VERSION = "dismissed_version"

        /** Key for [snoozeUntil]. */
        const val KEY_SNOOZE_UNTIL = "snooze_until"
    }
}
