package com.aion.calculator.update

/**
 * The values the updater passes between its layers, and why they are shaped as they are.
 *
 * ## One release, described once
 *
 * **[ReleaseInfo] is the parsed GitHub release, reduced to exactly what an install decision
 * needs**: the tag as published, the version inside it, the notes to show the user, the one APK
 * to download and the checksum sidecar to verify it against. **It carries no parsed-JSON types and
 * no Android types**, because everything downstream — checking, comparing, downloading, the dialog
 * — reads these fields and nothing else. A field the decision does not read (the release `url`,
 * the author, the timestamps) is dropped at the parser border in `ReleaseParser.kt`, so a GitHub
 * payload change cannot leak new surface into the rest of the feature.
 *
 * **[ReleaseInfo.version] is the tag with one leading `v` stripped** (`"v1.2.0"` → `"1.2.0"`), and
 * that stripping happens exactly once, in the parser. It is the value compared against the running
 * app's `versionName`, the value written to the store when a version is dismissed, and the value
 * the dialog displays behind its own `v`. Storing the stripped form everywhere downstream is what
 * lets those three uses agree without each re-deriving the rule.
 *
 * ## Failures are typed, at this layer, on purpose
 *
 * **[FailureReason] exists so that no layer above the transport ever sees a raw `IOException` or
 * an HTTP status code.** The transport (`GithubReleaseTransport`, a later task) maps both onto
 * these six values at the moment they occur, because that is the only place both facts are in
 * focus; [UpdateChecker] then maps a thrown [UpdateFetchException] to [CheckResult.Failed] by
 * copying the reason, and the UI maps a reason to its sentence. **A reason invented at the wrong
 * layer would be a guess** — a checker that caught `IOException` itself could not tell a DNS
 * failure from a dropped connection, and would have to pick a reason to report.
 *
 * **`INTEGRITY_FAILED` is in the same enum deliberately, even though no fetch can throw it.** It
 * is the downloader's verdict — downloaded bytes whose hash did not match the sidecar — but it is
 * reported through the same [CheckResult.Failed] channel and the same user-text mapping, so the
 * UI has one failure vocabulary rather than a fetch vocabulary and a second, divergent one for
 * verification. One vocabulary is one place a new reason has to be added.
 */

/**
 * One downloadable file on a release: its published [name], where to fetch it, and how big it is.
 *
 * **[sizeBytes] is a `Long` because asset sizes are not `Int`'s problem to overflow** — an APK is
 * comfortably small today, and the field costs nothing to widen now. It is carried because the
 * downloader's progress and a truncated-download sanity check both want the published size
 * beside the file, and re-reading it from the payload later would mean keeping the payload.
 */
data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

/**
 * A parsed latest release, ready for a compare-and-maybe-install decision.
 *
 * **[apkAsset] is non-nullable because the parser refuses any payload that does not have exactly
 * one** — see `ReleaseParser`'s KDoc for why two APKs are a refusal rather than a choice. By the
 * time a [ReleaseInfo] exists, "which file do we install?" is already answered.
 *
 * **[sha256Asset] is nullable because a missing sidecar is a publishing fact, not a parsing
 * failure.** The parser's job is to report the release faithfully; the *downloader's* job is to
 * refuse a download it cannot verify, and that refusal — `Failed(INTEGRITY_FAILED)`, nothing
 * downloaded — is a later task's decision to make with the user's context in view. Folding it
 * into the parser would report a perfectly readable release as malformed.
 *
 * **[body] is the release notes exactly as published, escapes decoded, and may be empty.** GitHub
 * emits `"body": null` for a release with no notes; the parser normalises that missing-or-null
 * case to `""` rather than refusing the release, because notes are cosmetic to the install
 * decision — a release with no notes is still the release.
 */
data class ReleaseInfo(
    val tag: String,
    val version: String,
    val body: String,
    val apkAsset: ReleaseAsset,
    val sha256Asset: ReleaseAsset?,
)

/** Why an update operation failed, in the user's terms rather than the wire's. See the file KDoc. */
enum class FailureReason {
    /** No usable connection at all — the request never produced an HTTP response. */
    NO_CONNECTION,

    /** The server answered, but not with success, and not with a more specific reason below. */
    UNREACHABLE,

    /** HTTP 403/429: GitHub is rate-limiting this install. Reported, never retried in a loop. */
    RATE_LIMITED,

    /** HTTP 404: no published release where this app looks for one. */
    NOT_FOUND,

    /** Bytes arrived but could not be read as a release — the parser's refusal, named for the user. */
    MALFORMED,

    /**
     * Downloaded bytes failed verification against the published checksum.
     *
     * **Raised by the downloader, never by a fetch**, and present in this enum so the failure the
     * user reads about a deleted download comes from the same vocabulary as every other failure.
     */
    INTEGRITY_FAILED,
}

/**
 * A fetch failure that already knows its [FailureReason].
 *
 * **An `Exception` subclass rather than a return value**, because the transport's call sites are
 * deep inside `use` blocks and stream loops where returning a result type would mean threading a
 * `Result` through every line; the exception carries the one fact the checker needs — the reason —
 * and [UpdateChecker] is the single place that catches it. The message is the reason's name so a
 * log line that catches it unhandled still says which failure it was.
 */
class UpdateFetchException(val reason: FailureReason) : Exception(reason.name)

/**
 * The outcome of one update check, in the four shapes a caller has to handle.
 *
 * **A sealed result rather than a nullable release plus a throwable**, because the three
 * non-[Available] outcomes mean different things to different callers and must not be collapsible
 * into one another:
 *
 * - [UpToDate] — checked, and there is nothing newer. A manual check *shows* this; an automatic
 *   one stays silent, but the distinction is the caller's to make, not the checker's.
 * - [Suppressed] — not checked, or checked and deliberately not offered: the throttle window has
 *   not elapsed, or this exact version was dismissed and its snooze has not expired. **Kept
 *   distinct from [UpToDate] because conflating them would make the automatic path unable to tell
 *   "nothing to say" from "said nothing on purpose"**, and would let a manual check ever answer
 *   "up to date" for a release it never looked at.
 * - [Available] — a newer [ReleaseInfo], ready to be offered.
 * - [Failed] — the check could not be completed, with the reason the UI will speak.
 *
 * Exhaustiveness is the point of the sealed type: a new outcome fails to compile at every `when`
 * until each caller has decided what it means there.
 */
sealed interface CheckResult {
    /** The running version is at least the latest published one. */
    data object UpToDate : CheckResult

    /** Nothing is offered this time — throttled, or snoozed. Only automatic checks produce this. */
    data object Suppressed : CheckResult

    /** A newer release exists and is carried whole for the caller to offer. */
    data class Available(val release: ReleaseInfo) : CheckResult

    /** The check could not be completed; [reason] is the sentence the user will read. */
    data class Failed(val reason: FailureReason) : CheckResult
}
