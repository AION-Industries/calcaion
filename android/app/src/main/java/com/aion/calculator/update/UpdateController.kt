package com.aion.calculator.update

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.CancellationException

/**
 * What the update UI is showing, in the eight shapes a user can be in.
 *
 * **The manual and automatic checks land in the same states, and that sameness is deliberate:**
 * the About status line and the dialog both read this one enum, because there is one user and
 * one update to describe. The difference between the paths is in how [UpdateController] is
 * allowed to *enter* a state — automatically only into [Available] and [Idle], manually into
 * whatever the answer was — never in what a state means once entered.
 *
 * **[Failed] is shared by check failures and download failures, and the enum alone cannot tell
 * them apart.** That distinction is carried by whether a release is still held (see the
 * controller's KDoc) and is the dialog's rendering rule, stated there and enforced here: a check
 * failure clears the held release on its way into [Failed], a download failure keeps it.
 */
enum class UpdateUiState {

    /** Nothing to show. The state every silent path settles back into. */
    Idle,

    /** A manual check is in flight. Entered only by [UpdateController.checkNow] — an automatic check never flashes this on launch. */
    Checking,

    /** A manual check found nothing newer. Spoken by the About status line; the dialog renders nothing for it. */
    UpToDate,

    /** A newer release is held and offered. The one state an automatic check may visibly enter. */
    Available,

    /** The user tapped "Later" and is choosing how long to be quiet about the held release. */
    Snoozing,

    /** The held release is downloading; [UpdateController.downloadProgress] says how far, or `null` when unknown. */
    Downloading,

    /** The held release waits on the install permission before a single byte is fetched. */
    NeedsPermission,

    /** The last operation failed; [UpdateController.failure] says why, in the user's terms. */
    Failed,
}

/**
 * The updater's state machine: the one object that decides what the user sees, and when.
 *
 * **The checker reports, the transport moves bytes and the installer hands off — this class
 * decides.** Every other updater type is a pure decision or a device boundary; this is the only
 * place those decisions become a visible state, which is why the transitions, and the reasons
 * for them, all live here rather than spread across the dialog and the About section.
 *
 * ## Why an automatic result other than `Available` never leaves `Idle`
 *
 * **A launch-time check is the app talking when nobody asked it anything.** If a throttled,
 * snoozed, up-to-date or failed automatic check became visible state, every launch would be
 * punctuated by a "Checking…" flash, an "up to date" nobody requested, or — worst — an error
 * line for a request the user never made, and an updater that explains itself unprompted on
 * every open teaches the user to ignore it on the one occasion it matters. So [autoCheck] maps
 * everything but `Available` back to [UpdateUiState.Idle] and records nothing: silent is not a
 * rendering afterthought here, it is the automatic contract. The manual path is the mirror
 * image: a user who opens Settings and taps "Check for updates" has asked a direct question,
 * so [checkNow] shows every answer it gets, including the disappointing ones.
 *
 * ## Why the permission gate precedes any byte of the download
 *
 * **`canInstall` is a cheap synchronous question; an APK is megabytes.** Asking after the
 * download would spend the user's data on bytes the device just refused to install, and would
 * manufacture a "downloaded but not installable" state the UI must then explain. Asking first
 * spends nothing on a refusal. The gate also precedes the missing-sidecar refusal, on purpose:
 * both checks are free, but only one of them is *actionable* — a missing permission is fixed by
 * the user in Settings, while a missing sidecar is a publishing fact they cannot fix. Checking
 * the actionable refusal first means the user who grants permission and retries then meets the
 * integrity refusal with the permission already behind them, instead of meeting the
 * unfixable one first and never learning the permission was also missing.
 *
 * ## Why a mismatched (or unverifiable) file is deleted rather than kept for a retry
 *
 * **A file sitting in `updates/` must mean one thing: a complete download of the current
 * release.** The moment unverified bytes survive a failed check, existence stops meaning that —
 * a later code path that treats "the file is there" as "the update was downloaded" would hand a
 * corrupt or wrong binary to the system installer, and a retry that reuses the bad file would
 * fail verification again with nothing changed. Keeping the file buys nothing: re-downloading
 * costs megabytes, installing the wrong bytes costs the device's trust in the app. So every
 * unverified outcome — hash mismatch, unparseable sidecar, a sidecar that could not even be
 * fetched, a download that died mid-stream — deletes the file in the same breath that reports
 * the failure. The transport already deletes its own partials mid-stream for the same reason;
 * this class deletes what the transport successfully delivered but verification refused.
 *
 * ## The `Failed` ruling: check failures are silent in the dialog, download failures are not
 *
 * **Manual-check failures and download failures share [UpdateUiState.Failed]** because the About
 * line needs one state to speak — but they must not share the *dialog*. A check failure is
 * already shown where the user asked their question (the About status line); rendering it again
 * as a modal dialog would double-surface one failure in two places, the second interrupting
 * whatever the user opens next. A download failure, by contrast, happened inside the dialog's
 * own flow, to bytes possibly already spent, and the dialog is where its explanation belongs.
 * The two are told apart by the held release — a download can only fail with a release to
 * download — so this class enforces the distinction at the source: [checkNow] clears any held
 * release before it fetches, and its `Failed` branch holds none, while every download-path
 * failure retains the release it was downloading. The dialog then renders `Failed` only while a
 * release is held, which is that same rule read from the other side.
 *
 * ## Snoozing and dismissing are different acts, and only one writes to the store
 *
 * **[snooze] is the user answering "not now, and here is when"**: it persists the dismissal so
 * the *next launch's* automatic check honours it, and it clears the held release because the
 * offer has been refused for a chosen span. **[dismiss] is the user closing a dialog** — the
 * permission dialog's Close, the acknowledgement of a failed download — and it writes nothing:
 * closing a dialog is not refusing the version, so it resets only the visible and transient
 * state (state, recorded failure, progress) and leaves the held release where it was, for a
 * later check to re-offer or replace. Conflating the two would make every dismissed dialog a
 * silent snooze the user never chose.
 *
 * ## What is caught on the download path, and why the second net is wide there
 *
 * **[UpdateFetchException] is caught first, and carries the transport's already-decided reason**
 * into [failure] — that mapping is the transport's to make and this class only relays it. **Any
 * other [Exception] on the download path is then caught too** (after rethrowing
 * [CancellationException], which is control flow, not failure): the destination is deleted and
 * the failure is mapped to [FailureReason.UNREACHABLE]. The dialog must never trap or crash over
 * an edge the transport didn't map — an installer whose `startActivity` throws
 * `ActivityNotFoundException`, or a `sha256Hex` over a cache file that vanished under a
 * success-reporting transport — because the user tapped Download and has earned a plain reason,
 * not a lost session. Install safety already holds under this wider net because install is
 * unreachable before the hash matches, so no unverified byte can slip through it; and if the
 * installer itself throws *after* a verified match, deleting `dest` is still correct because
 * the system installer never opened it — nothing was handed over, so nothing is lost by
 * removing the file. Catching broadly here does not convert programming errors into fetch
 * failures elsewhere: it is scoped to this one download-and-install sequence, where the
 * alternative to an explained failure is a crash in front of the user.
 */
class UpdateController(
    private val checker: UpdateChecker,
    private val store: UpdateStateStore,
    private val transport: ReleaseTransport,
    private val installer: ApkInstaller,
    private val updatesDir: File,
    private val currentVersion: String,
) {

    /** What the UI is showing. Read by the dialog and the About line; written only here. */
    var state by mutableStateOf(UpdateUiState.Idle)
        private set

    /**
     * The release currently on offer, or `null` when none is being offered.
     *
     * **Held across `NeedsPermission`, download `Failed` and [dismiss]** — those are pauses and
     * refusals *within* an offer, not the end of one — and cleared when the offer is refused for
     * a span ([snooze]), consumed by the installer, or replaced/cancelled by a fresh check. Its
     * presence alongside [UpdateUiState.Failed] is what marks a failure as a download failure;
     * see the class KDoc's ruling.
     */
    var availableRelease: ReleaseInfo? by mutableStateOf(null)
        private set

    /** Why the last operation failed, in the user's terms — or `null` when nothing has failed. */
    var failure: FailureReason? by mutableStateOf(null)
        private set

    /**
     * The download's fraction in `0f..1f`, or `null` when the length is unknown (or no download
     * is running). `null` is a displayable fact — indeterminate — never an error: the server
     * answering without a length is a normal outcome the UI renders as such.
     */
    var downloadProgress: Float? by mutableStateOf(null)
        private set

    /**
     * The manual check: ask, and show the answer whatever it is.
     *
     * **Any previously held release is cleared before fetching**, so that a `Failed` answer
     * cannot be mistaken for a download failure by later holding onto a release the new answer
     * never offered (see the class KDoc). `Suppressed` is impossible here by the checker's
     * contract — a manual check never consults the store — and is mapped to `Idle` defensively
     * rather than thrown: if the contract ever changes, a check the user asked for settling
     * silently is a smaller wrong than the app dying mid-Settings.
     */
    suspend fun checkNow() {
        state = UpdateUiState.Checking
        availableRelease = null
        failure = null
        downloadProgress = null
        when (val result = checker.checkNow(currentVersion)) {
            is CheckResult.Available -> {
                availableRelease = result.release
                state = UpdateUiState.Available
            }
            CheckResult.UpToDate -> {
                state = UpdateUiState.UpToDate
            }
            is CheckResult.Failed -> {
                failure = result.reason
                state = UpdateUiState.Failed
            }
            CheckResult.Suppressed -> {
                state = UpdateUiState.Idle
            }
        }
    }

    /**
     * The launch-time check: silent unless there is a release to offer.
     *
     * Delegates the throttle and snooze decisions to [UpdateChecker.autoCheck] wholesale — this
     * class renders the outcome, it does not re-decide it — and maps every outcome but
     * `Available` back to `Idle` with nothing recorded, for the class KDoc's reason: nobody
     * asked, so there is nothing to show and nothing to remember. It never enters `Checking`:
     * a flash of progress on every launch would be the app announcing a question nobody posed.
     */
    suspend fun autoCheck(now: Long) {
        when (val result = checker.autoCheck(currentVersion, now)) {
            is CheckResult.Available -> {
                availableRelease = result.release
                failure = null
                downloadProgress = null
                state = UpdateUiState.Available
            }
            else -> {
                availableRelease = null
                failure = null
                downloadProgress = null
                state = UpdateUiState.Idle
            }
        }
    }

    /**
     * The user chose how long to be quiet about the held release: persist that choice, then
     * clear the offer.
     *
     * **The version written is the held release's, verbatim** — [UpdateThrottle.isSuppressed]
     * compares it against the next remote version by exact equality in the same stripped form.
     * The write is guarded on a release actually being held: this is only reachable from the
     * snooze choices, where one always is, and the guard exists so a stray call with nothing
     * held cannot *erase* a previous dismissal by writing `null` over it.
     */
    fun snooze(kind: SnoozeKind, now: Long) {
        availableRelease?.let { release ->
            store.dismissedVersion = release.version
            store.snoozeUntil = UpdateThrottle.snoozeUntil(kind, now)
        }
        availableRelease = null
        failure = null
        downloadProgress = null
        state = UpdateUiState.Idle
    }

    /**
     * Close whatever is showing, without choosing anything: back to `Idle`, transient failure
     * and progress cleared, the held release **retained** and the store **untouched**.
     *
     * **Dismissing is not snoozing** (see the class KDoc): the permission dialog's Close and the
     * failed download's acknowledgement both land here, and neither is the user refusing the
     * version for a span — that refusal is [snooze]'s, and only [snooze] writes it.
     */
    fun dismiss() {
        failure = null
        downloadProgress = null
        state = UpdateUiState.Idle
    }

    /**
     * The dialog's "Later" tap: from `Available`, open the snooze choices instead of the offer.
     *
     * **Internal, and on the controller rather than a setter the dialog could reach**, because
     * `state` is privately settable by design — every other transition into `Snoozing` would
     * have to be a public write the dialog happens to make correctly. The two guards state the
     * transition's preconditions (an offer is showing, a release is held) so a tap that races a
     * state change is a no-op rather than a dialog rendering choices about nothing.
     */
    internal fun showSnoozeOptions() {
        if (state == UpdateUiState.Available && availableRelease != null) {
            state = UpdateUiState.Snoozing
        }
    }

    /**
     * The permission dialog's "Open settings" tap, forwarded to the installer seam.
     *
     * **On the controller so the dialog never touches the system installer itself**: the
     * installer the dialog would otherwise reach for is the one this controller was built over,
     * and routing the tap through here keeps exactly one owner of that seam. Internal for the
     * same reason as [showSnoozeOptions] — it exists for the dialog, in this module.
     */
    internal fun openUnknownSourcesSettings(context: Context) {
        installer.openUnknownSourcesSettings(context)
    }

    /**
     * Download the held release, verify it, and hand it to the system installer — in that order,
     * with each refusal before the byte it saves.
     *
     * **The order is the brief's, and each step earns its place:** no held release, nothing to
     * do. No install permission, `NeedsPermission` — before a byte (see the class KDoc). No
     * checksum sidecar on the release, `Failed(INTEGRITY_FAILED)` — publishing without a sidecar
     * means there is nothing to verify against, and unverifiable bytes are not downloaded to be
     * kept. Only then: any stale file at the destination is deleted (a previous attempt's
     * leftover must not survive into this one's verification), the state becomes `Downloading`
     * with progress reported through [downloadProgress], and on arrival the sidecar is fetched,
     * parsed and compared against the file's SHA-256 **case-insensitively** — the sidecar's
     * casing is a publishing accident, not a corruption signal, and [parseSidecarHash] already
     * normalises, so the comparison states the tolerance rather than relying on it.
     *
     * **Every unverified outcome deletes the file** (see the class KDoc): mismatch, unparseable
     * sidecar, any [UpdateFetchException] from the download or the sidecar fetch alike, and any
     * other unexpected [Exception] in the sequence (mapped to [FailureReason.UNREACHABLE] with
     * the file deleted) — the dialog must never crash over an edge the transport didn't map.
     * A verified file is handed to [ApkInstaller.install] exactly once, the offer is consumed
     * (release cleared), and the state returns to `Idle` — the system installer now owns the
     * user's decision, and this controller has nothing left to show.
     *
     * **Re-entry while `Downloading` returns immediately.** The button that launches this
     * unmounts as soon as the state changes, so the only way back in is a double-tap that lands
     * before recomposition — and two writers streaming into one destination file would corrupt
     * the very bytes verification is about to judge.
     */
    suspend fun downloadAndInstall(context: Context) {
        val release = availableRelease ?: return
        if (state == UpdateUiState.Downloading) return
        if (!installer.canInstall(context)) {
            failure = null
            downloadProgress = null
            state = UpdateUiState.NeedsPermission
            return
        }
        val sidecar = release.sha256Asset
        if (sidecar == null) {
            failure = FailureReason.INTEGRITY_FAILED
            downloadProgress = null
            state = UpdateUiState.Failed
            return
        }

        val dest = File(updatesDir, release.apkAsset.name.substringAfterLast('/'))
        if (dest.exists()) {
            dest.delete()
        }
        failure = null
        downloadProgress = null
        state = UpdateUiState.Downloading
        try {
            transport.downloadTo(release.apkAsset.downloadUrl, dest) { progress ->
                downloadProgress = progress
            }
            val expectedHash = parseSidecarHash(transport.fetchText(sidecar.downloadUrl))
            val actualHash = sha256Hex(dest)
            if (expectedHash == null || !expectedHash.equals(actualHash, ignoreCase = true)) {
                dest.delete()
                failure = FailureReason.INTEGRITY_FAILED
                downloadProgress = null
                state = UpdateUiState.Failed
                return
            }
            installer.install(context, dest)
            availableRelease = null
            failure = null
            downloadProgress = null
            state = UpdateUiState.Idle
        } catch (fetchFailure: UpdateFetchException) {
            dest.delete()
            failure = fetchFailure.reason
            downloadProgress = null
            state = UpdateUiState.Failed
        } catch (unexpected: Exception) {
            if (unexpected is CancellationException) throw unexpected
            dest.delete()
            failure = FailureReason.UNREACHABLE
            downloadProgress = null
            state = UpdateUiState.Failed
        }
    }
}

/**
 * The sentence a [FailureReason] is shown as — one vocabulary for every surface that speaks
 * about a failure.
 *
 * **Exact strings, fixed here and pinned in `UpdateControllerTest`**, because the dialog and
 * the About status line both render through this function: a rewording is therefore one
 * deliberate edit in one place, never two surfaces drifting into two explanations of the same
 * failure. The sentences say what happened and what (if anything) the user can do, in that
 * order, and nothing about HTTP statuses or exception types — those are the transport's
 * knowledge, and leaking them here would make the UI guess at causes it cannot see.
 */
internal fun FailureReason.userText(): String = when (this) {
    FailureReason.NO_CONNECTION -> "No connection. Check your internet and try again."
    FailureReason.UNREACHABLE -> "The update server could not be reached. Try again later."
    FailureReason.RATE_LIMITED -> "Update checks are temporarily busy. Try again later."
    FailureReason.NOT_FOUND -> "No published update is available yet."
    FailureReason.MALFORMED -> "The update information could not be read."
    FailureReason.INTEGRITY_FAILED -> "The downloaded file failed its verification and was deleted."
}
