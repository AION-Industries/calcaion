package com.aion.calculator.update

import android.content.Context
import android.content.ContextWrapper
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [UpdateController] over a fake [ReleaseTransport], an in-memory [UpdateStateStore] and a fake
 * [ApkInstaller] — the state machine the user touches, asserted at the seam where it changes
 * state, writes the store, downloads, verifies and hands off.
 *
 * ## Why the fakes mirror the production wiring
 *
 * **One fake transport is handed to both the [UpdateChecker] and the controller**, exactly as the
 * app root wires the real one: the checker reads latest-release JSON through it (`fetchLatestJson`)
 * and the controller downloads the APK and sidecar through it (`downloadTo`/`fetchText`). A
 * controller tested over a *separate* fake source and fake transport could pass while the wiring
 * that shares one transport between checker and downloader was broken — and sharing is the
 * production shape, so sharing is what is tested.
 *
 * **The fake transport downloads the three bytes `"abc"`** and, by default, serves the sidecar
 * that hashes to them — computed with the production [sha256Hex] rather than restated as a hex
 * literal, so a change to the hashing cannot silently turn the happy path into a mismatch (or
 * the mismatch test into a pass). The wrong-hash sidecar is the hash of *different* bytes: still
 * 64 hex characters, still parseable, so the failure under test is the comparison, never the
 * sidecar parser.
 *
 * ## The stub context, and why it is safe here
 *
 * **[ContextWrapper]`(null)`, copied from `RoomOnJvmTest`'s measured reason**: this module has no
 * mocking library and a hand-written [Context] subclass would be a hundred-method platform fake.
 * The wrapper is safe because nothing on the path under test dereferences the context — the
 * controller only passes it through to the [ApkInstaller] seam, and the fake installer records
 * the call without touching it. What is asserted is the controller's decisions, never Android's
 * answers.
 *
 * **[updatesDir] is a fresh [Files.createTempDirectory] per test**, because several assertions
 * are about the downloaded file's existence or deletion, and a shared directory would let one
 * test's leftover file satisfy — or break — another's.
 */
class UpdateControllerTest {

    /** A manual check that finds a newer release offers it: state and held release together. */
    @Test
    fun `a manual check with a newer release moves to Available holding the release`() = runBlocking {
        val controller = controllerWith(FakeTransport(json = WITH_SIDECAR), FakeStore(), FakeInstaller())

        controller.checkNow()

        assertEquals(UpdateUiState.Available, controller.state)
        assertEquals("1.2.0", controller.availableRelease?.version)
        assertNull(controller.failure)
    }

    /**
     * A manual check against the running version is `UpToDate` — the state the About status line
     * speaks ("You are up to date."), with no release held for the dialog to show.
     */
    @Test
    fun `a manual check at the running version is UpToDate with nothing held`() = runBlocking {
        val controller = controllerWith(
            FakeTransport(json = WITH_SIDECAR),
            FakeStore(),
            FakeInstaller(),
            currentVersion = "1.2.0",
        )

        controller.checkNow()

        assertEquals(UpdateUiState.UpToDate, controller.state)
        assertNull(controller.availableRelease)
    }

    /**
     * A manual check whose fetch fails is `Failed` **with no release held** — the half of the
     * dialog ruling this file can pin: a check failure lands in the same `Failed` state as a
     * download failure, and only the held release tells them apart, so the controller must not
     * leave a release behind for a failed check to be mistaken for a failed download.
     *
     * **`RATE_LIMITED` is chosen, not `NO_CONNECTION`**: the claim is that the thrown reason
     * survives into `failure` unchanged, and a specific reason catches a blanket mapping.
     */
    @Test
    fun `a manual check whose fetch fails is Failed with its reason and no release held`() = runBlocking {
        val controller = controllerWith(
            FakeTransport(latestFailure = UpdateFetchException(FailureReason.RATE_LIMITED)),
            FakeStore(),
            FakeInstaller(),
        )

        controller.checkNow()

        assertEquals(UpdateUiState.Failed, controller.state)
        assertEquals(FailureReason.RATE_LIMITED, controller.failure)
        assertNull(controller.availableRelease)
    }

    /**
     * An automatic check against a snoozed version **stays `Idle`** — the launch path is silent
     * unless there is something to offer. The checker's fetch did happen (the throttle allowed it
     * and the snooze demoted the result), which is the point: silence is the controller's
     * rendering decision over a faithful result, not a check that never ran.
     */
    @Test
    fun `a snoozed automatic check stays Idle and holds nothing`() = runBlocking {
        val store = FakeStore(dismissedVersion = "1.2.0", snoozeUntil = NOW + DAY_MS)
        val transport = FakeTransport(json = WITH_SIDECAR)
        val controller = controllerWith(transport, store, FakeInstaller())

        controller.autoCheck(now = NOW)

        assertEquals(UpdateUiState.Idle, controller.state)
        assertNull(controller.availableRelease)
        assertNull(controller.failure)
        assertEquals("the checker fetched, then the snooze demoted its Available", 1, transport.latestCalls)
    }

    /**
     * An automatic check that finds a newer, unsnoozed release **is** visible — `Available` is
     * the one automatic outcome allowed to leave `Idle`, because it is the outcome the whole
     * launch-time check exists to surface.
     */
    @Test
    fun `an automatic check with a newer release becomes Available`() = runBlocking {
        val controller = controllerWith(FakeTransport(json = WITH_SIDECAR), FakeStore(), FakeInstaller())

        controller.autoCheck(now = NOW)

        assertEquals(UpdateUiState.Available, controller.state)
        assertEquals("1.2.0", controller.availableRelease?.version)
    }

    /**
     * An automatic check that fails is silent: `Idle`, and no recorded failure either. A launch
     * nobody asked about must not leave an error lying around for the next surface to speak —
     * the user learns about a failed *manual* check from the About line, and about a failed
     * automatic one never, because they never asked.
     */
    @Test
    fun `a failed automatic check stays Idle and records nothing`() = runBlocking {
        val controller = controllerWith(
            FakeTransport(latestFailure = UpdateFetchException(FailureReason.NO_CONNECTION)),
            FakeStore(),
            FakeInstaller(),
        )

        controller.autoCheck(now = NOW)

        assertEquals(UpdateUiState.Idle, controller.state)
        assertNull(controller.failure)
        assertNull(controller.availableRelease)
    }

    /**
     * Snoozing writes **exactly** the dismissed version and the computed instant, then clears the
     * offer: the store values are asserted as values (not merely "changed"), because the throttle
     * arithmetic reads them back verbatim on the next launch — a snooze that wrote the tag
     * (`"v1.2.0"`) instead of the version, or an instant computed from the wrong `now`, would
     * re-offer the refused version while looking, in every looser assertion, like a snooze that
     * worked.
     */
    @Test
    fun `snoozing three days writes the exact store values and clears the offer`() = runBlocking {
        val store = FakeStore()
        val controller = controllerWith(FakeTransport(json = WITH_SIDECAR), store, FakeInstaller())
        controller.checkNow()

        controller.snooze(SnoozeKind.THREE_DAYS, now = NOW)

        assertEquals("1.2.0", store.dismissedVersion)
        assertEquals(NOW + 3 * DAY_MS, store.snoozeUntil)
        assertEquals(UpdateUiState.Idle, controller.state)
        assertNull(controller.availableRelease)
    }

    /**
     * The happy path end to end: the installer receives **the exact destination file** — the file
     * in `updatesDir` under the asset's own name, holding the downloaded bytes — the sidecar was
     * fetched from the release's own sidecar URL, and the controller returns to `Idle` with the
     * offer consumed. A stale file pre-placed at the destination proves the download replaces
     * rather than appends, and that its presence does not confuse the hand-off.
     */
    @Test
    fun `a verified download hands the exact destination file to the installer and returns to Idle`() =
        runBlocking {
            val updatesDir = freshUpdatesDir()
            val transport = FakeTransport(json = WITH_SIDECAR)
            val installer = FakeInstaller()
            val controller = controllerWith(transport, FakeStore(), installer, updatesDir = updatesDir)
            controller.checkNow()
            val dest = File(updatesDir, APK_NAME)
            dest.writeBytes("stale".toByteArray())

            controller.downloadAndInstall(stubContext())

            assertEquals(listOf(dest), installer.installedFiles)
            assertEquals(PAYLOAD_TEXT, dest.readText())
            assertEquals(listOf(APK_URL), transport.downloadUrls)
            assertEquals(listOf(SIDECAR_URL), transport.sidecarUrls)
            assertEquals(UpdateUiState.Idle, controller.state)
            assertNull(controller.availableRelease)
            assertNull(controller.downloadProgress)
        }

    /**
     * A checksum mismatch deletes the file, never installs it, and reports
     * `Failed(INTEGRITY_FAILED)` with the release still held — held, because a download failure
     * is the `Failed` the dialog is allowed to show, and the ruling that keeps check failures
     * dialog-silent works precisely by this contrast.
     */
    @Test
    fun `a checksum mismatch deletes the file, never installs and fails integrity`() = runBlocking {
        val updatesDir = freshUpdatesDir()
        val transport = FakeTransport(json = WITH_SIDECAR, sidecarText = WRONG_SIDECAR)
        val installer = FakeInstaller()
        val controller = controllerWith(transport, FakeStore(), installer, updatesDir = updatesDir)
        controller.checkNow()
        val dest = File(updatesDir, APK_NAME)

        controller.downloadAndInstall(stubContext())

        assertEquals(UpdateUiState.Failed, controller.state)
        assertEquals(FailureReason.INTEGRITY_FAILED, controller.failure)
        assertFalse("the unverified file must not survive in the cache", dest.exists())
        assertTrue(installer.installedFiles.isEmpty())
        assertEquals("the release stays held so the failure is dialog-visible", "1.2.0", controller.availableRelease?.version)
    }

    /**
     * Without install permission the controller **downloads nothing**: the gate precedes the
     * first byte, so neither the APK URL nor the sidecar URL is ever requested, and the state is
     * the one whose dialog offers the settings screen instead.
     */
    @Test
    fun `without install permission nothing is downloaded and the state asks for permission`() = runBlocking {
        val transport = FakeTransport(json = WITH_SIDECAR)
        val installer = FakeInstaller(canInstallFlag = false)
        val controller = controllerWith(transport, FakeStore(), installer)
        controller.checkNow()

        controller.downloadAndInstall(stubContext())

        assertEquals(UpdateUiState.NeedsPermission, controller.state)
        assertTrue("no APK byte was requested", transport.downloadUrls.isEmpty())
        assertTrue("the sidecar was not fetched either", transport.sidecarUrls.isEmpty())
        assertTrue(installer.installedFiles.isEmpty())
    }

    /**
     * A release with no checksum sidecar cannot be verified, so it is refused as an integrity
     * failure **before** anything is downloaded — the check that costs no bytes must precede the
     * download that costs megabytes. The release itself was offerable (the parser accepted it);
     * only the install is refused.
     */
    @Test
    fun `a release without a sidecar fails integrity with nothing downloaded`() = runBlocking {
        val transport = FakeTransport(json = WITHOUT_SIDECAR)
        val installer = FakeInstaller()
        val controller = controllerWith(transport, FakeStore(), installer)
        controller.checkNow()
        assertEquals(UpdateUiState.Available, controller.state)

        controller.downloadAndInstall(stubContext())

        assertEquals(UpdateUiState.Failed, controller.state)
        assertEquals(FailureReason.INTEGRITY_FAILED, controller.failure)
        assertTrue(transport.downloadUrls.isEmpty())
        assertTrue(transport.sidecarUrls.isEmpty())
        assertTrue(installer.installedFiles.isEmpty())
    }

    /**
     * A download that dies mid-stream leaves no partial behind: the fake writes two of the three
     * bytes and then throws, and the controller's deletion is what the non-existence assertion
     * observes. The reason is the transport's own, propagated unchanged.
     */
    @Test
    fun `a failed download deletes the partial and reports the transport reason`() = runBlocking {
        val updatesDir = freshUpdatesDir()
        val transport = FakeTransport(
            json = WITH_SIDECAR,
            downloadFailure = UpdateFetchException(FailureReason.UNREACHABLE),
        )
        val installer = FakeInstaller()
        val controller = controllerWith(transport, FakeStore(), installer, updatesDir = updatesDir)
        controller.checkNow()
        val dest = File(updatesDir, APK_NAME)

        controller.downloadAndInstall(stubContext())

        assertEquals(UpdateUiState.Failed, controller.state)
        assertEquals(FailureReason.UNREACHABLE, controller.failure)
        assertFalse("the partial download must not survive", dest.exists())
        assertTrue(installer.installedFiles.isEmpty())
    }

    /**
     * A sidecar fetch that fails after a complete download is not an unverifiable-but-kept file:
     * the bytes arrived whole but nothing vouches for them, so they are deleted like any other
     * unverified download, and the failure is the fetch's reason rather than the generic
     * integrity verdict — the user is told the server could not be reached, not that a file
     * they never saw was corrupt.
     */
    @Test
    fun `a failed sidecar fetch deletes the download and reports the fetch reason`() = runBlocking {
        val updatesDir = freshUpdatesDir()
        val transport = FakeTransport(
            json = WITH_SIDECAR,
            sidecarFailure = UpdateFetchException(FailureReason.NO_CONNECTION),
        )
        val installer = FakeInstaller()
        val controller = controllerWith(transport, FakeStore(), installer, updatesDir = updatesDir)
        controller.checkNow()
        val dest = File(updatesDir, APK_NAME)

        controller.downloadAndInstall(stubContext())

        assertEquals(UpdateUiState.Failed, controller.state)
        assertEquals(FailureReason.NO_CONNECTION, controller.failure)
        assertFalse("an unverified download must not survive", dest.exists())
        assertTrue(installer.installedFiles.isEmpty())
    }

    /**
     * An installer that throws after a verified download — the shape of
     * `ActivityNotFoundException` from `startActivity` when no activity can handle the install
     * intent — must not crash the download path: the verified file is deleted (the system
     * installer never opened it, so deleting loses nothing that was handed over) and the failure is
     * the explained `Failed(UNREACHABLE)` surface, with the release still held as on any
     * download failure.
     */
    @Test
    fun `an installer that throws after a verified download deletes the file and fails explained`() = runBlocking {
        val updatesDir = freshUpdatesDir()
        val installer = FakeInstaller(
            installFailure = RuntimeException("simulated ActivityNotFoundException from startActivity"),
        )
        val controller = controllerWith(
            FakeTransport(json = WITH_SIDECAR),
            FakeStore(),
            installer,
            updatesDir = updatesDir,
        )
        controller.checkNow()
        val dest = File(updatesDir, APK_NAME)

        controller.downloadAndInstall(stubContext())

        assertEquals(UpdateUiState.Failed, controller.state)
        assertEquals(FailureReason.UNREACHABLE, controller.failure)
        assertFalse("the file must be deleted even though it verified, because the installer never opened it", dest.exists())
        assertEquals("the release stays held so the failure is dialog-visible", "1.2.0", controller.availableRelease?.version)
        assertNull(controller.downloadProgress)
    }

    /**
     * A transport that reports success but writes nothing leaves `sha256Hex(dest)` to throw on
     * the vanished cache file — an exception the transport never mapped to an
     * [UpdateFetchException]. That residual must land on the same explained surface as any other
     * download failure (`Failed(UNREACHABLE)`, no file left behind), not propagate as a crash.
     */
    @Test
    fun `a download that succeeds without writing a file fails explained instead of crashing`() = runBlocking {
        val updatesDir = freshUpdatesDir()
        val transport = FakeTransport(json = WITH_SIDECAR, writeNothingOnDownload = true)
        val installer = FakeInstaller()
        val controller = controllerWith(transport, FakeStore(), installer, updatesDir = updatesDir)
        controller.checkNow()
        val dest = File(updatesDir, APK_NAME)

        controller.downloadAndInstall(stubContext())

        assertEquals(UpdateUiState.Failed, controller.state)
        assertEquals(FailureReason.UNREACHABLE, controller.failure)
        assertFalse("no file may survive a download that never landed", dest.exists())
        assertTrue(installer.installedFiles.isEmpty())
        assertNull(controller.downloadProgress)
    }

    /**
     * `dismiss()` after a failed download returns to `Idle` **without snoozing**: the store is
     * untouched (no dismissal written — closing a dialog about a failure is not refusing the
     * version), the recorded failure clears with the transient state, and the release stays held
     * — dismissing a dialog is not dismissing the version, which is [snooze]'s store-writing job.
     */
    @Test
    fun `dismiss after a failed download returns to Idle without writing the store`() = runBlocking {
        val store = FakeStore()
        val controller = controllerWith(
            FakeTransport(json = WITH_SIDECAR, sidecarText = WRONG_SIDECAR),
            store,
            FakeInstaller(),
        )
        controller.checkNow()
        controller.downloadAndInstall(stubContext())
        assertEquals(UpdateUiState.Failed, controller.state)

        controller.dismiss()

        assertEquals(UpdateUiState.Idle, controller.state)
        assertNull(controller.failure)
        assertEquals("dismissing is not snoozing: nothing was written", null, store.dismissedVersion)
        assertEquals(0L, store.snoozeUntil)
        assertEquals("the release stays held; only visibility was dismissed", "1.2.0", controller.availableRelease?.version)
    }

    /**
     * Every [FailureReason] has exactly the sentence the brief fixes — asserted verbatim, all six,
     * because these strings are the only words two different surfaces (the dialog and the About
     * status line) will ever say about a failure, and a rewording in one place must be a
     * deliberate act visible here rather than a drift nobody chose.
     */
    @Test
    fun `every failure reason has its exact user sentence`() {
        assertEquals(
            "No connection. Check your internet and try again.",
            FailureReason.NO_CONNECTION.userText(),
        )
        assertEquals(
            "The update server could not be reached. Try again later.",
            FailureReason.UNREACHABLE.userText(),
        )
        assertEquals(
            "Update checks are temporarily busy. Try again later.",
            FailureReason.RATE_LIMITED.userText(),
        )
        assertEquals(
            "No published update is available yet.",
            FailureReason.NOT_FOUND.userText(),
        )
        assertEquals(
            "The update information could not be read.",
            FailureReason.MALFORMED.userText(),
        )
        assertEquals(
            "The downloaded file failed its verification and was deleted.",
            FailureReason.INTEGRITY_FAILED.userText(),
        )
    }

    /** A controller wired the production way: one transport serving checker and downloader alike. */
    private fun controllerWith(
        transport: FakeTransport,
        store: FakeStore,
        installer: FakeInstaller,
        currentVersion: String = "1.1.0",
        updatesDir: File = freshUpdatesDir(),
    ): UpdateController = UpdateController(
        checker = UpdateChecker(source = transport, store = store),
        store = store,
        transport = transport,
        installer = installer,
        updatesDir = updatesDir,
        currentVersion = currentVersion,
    )

    /** A fresh per-test updates directory. See the class KDoc for why fresh matters. */
    private fun freshUpdatesDir(): File = Files.createTempDirectory("calcaion-updates").toFile()

    /**
     * The only [Context] this classpath can have, per `RoomOnJvmTest`: a concrete wrapper around
     * a null base, safe because the fakes on this path never dereference it.
     */
    private fun stubContext(): Context = ContextWrapper(null)

    /** In-memory [UpdateStateStore]: plain vars, the contract this file asserts writes against. */
    private class FakeStore(
        override var lastAutoCheckAt: Long = 0L,
        override var dismissedVersion: String? = null,
        override var snoozeUntil: Long = 0L,
    ) : UpdateStateStore

    /**
     * A [ReleaseTransport] that serves [json] (or throws [latestFailure]) as the latest release,
     * "downloads" [PAYLOAD_TEXT] into the destination while reporting progress (or writes a
     * partial and throws [downloadFailure]), and serves [sidecarText] — or the matching sidecar
     * for the payload when none is given — as the checksum (or throws [sidecarFailure]). Every
     * requested URL is recorded, because "nothing was downloaded" is an assertion about the
     * recording, not about the state alone.
     */
    private class FakeTransport(
        private val json: String? = null,
        private val latestFailure: UpdateFetchException? = null,
        private val sidecarText: String? = null,
        private val sidecarFailure: UpdateFetchException? = null,
        private val downloadFailure: UpdateFetchException? = null,
        private val writeNothingOnDownload: Boolean = false,
    ) : ReleaseTransport {

        var latestCalls: Int = 0
            private set

        val downloadUrls = mutableListOf<String>()

        val sidecarUrls = mutableListOf<String>()

        override suspend fun fetchLatestJson(): String {
            latestCalls++
            latestFailure?.let { throw it }
            return checkNotNull(json) { "FakeTransport was given neither json nor a latest failure" }
        }

        override suspend fun fetchText(url: String): String {
            sidecarUrls += url
            sidecarFailure?.let { throw it }
            return sidecarText ?: MATCHING_SIDECAR
        }

        override suspend fun downloadTo(url: String, dest: File, onProgress: (Float?) -> Unit) {
            downloadUrls += url
            val failure = downloadFailure
            if (failure != null) {
                onProgress(0.5f)
                dest.writeBytes(PAYLOAD_TEXT.toByteArray().copyOf(2))
                throw failure
            }
            if (writeNothingOnDownload) {
                onProgress(1f)
                return
            }
            onProgress(0.5f)
            dest.writeBytes(PAYLOAD_TEXT.toByteArray())
            onProgress(1f)
        }
    }

    /** An [ApkInstaller] that records hand-offs and answers `canInstall` as configured. */
    private class FakeInstaller(
        private val canInstallFlag: Boolean = true,
        private val installFailure: RuntimeException? = null,
    ) : ApkInstaller {

        val installedFiles = mutableListOf<File>()

        var settingsOpened: Int = 0
            private set

        override fun canInstall(context: Context): Boolean = canInstallFlag

        override fun install(context: Context, file: File) {
            installedFiles += file
            installFailure?.let { throw it }
        }

        override fun openUnknownSourcesSettings(context: Context) {
            settingsOpened++
        }
    }

    private companion object {

        /** A fixed instant for every stamp assertion; the throttle's day restated as a literal. */
        const val NOW: Long = 1_700_000_000_000L
        const val DAY_MS: Long = 86_400_000L

        const val APK_NAME = "calcaion-1.2.0.apk"
        const val APK_URL = "https://example.invalid/calcaion-1.2.0.apk"
        const val SIDECAR_URL = "https://example.invalid/calcaion-1.2.0.apk.sha256"

        /** The known bytes every fake download writes — three bytes, hashed by the real [sha256Hex]. */
        const val PAYLOAD_TEXT = "abc"

        /** The sidecar that verifies [PAYLOAD_TEXT], in `sha256sum` shape. */
        val MATCHING_SIDECAR: String = sha256Hex(PAYLOAD_TEXT.toByteArray()) + "  " + APK_NAME

        /** A parseable sidecar for *other* bytes — the hash is sound, the bytes are not these. */
        val WRONG_SIDECAR: String = sha256Hex("xyz".toByteArray()) + "  " + APK_NAME

        /** The smallest payload the parser accepts for a `1.2.0` release with both assets. */
        val WITH_SIDECAR = """
            {
              "tag_name": "v1.2.0",
              "body": "Release notes.",
              "assets": [
                {"name": "calcaion-1.2.0.apk", "browser_download_url": "https://example.invalid/calcaion-1.2.0.apk", "size": 3},
                {"name": "calcaion-1.2.0.apk.sha256", "browser_download_url": "https://example.invalid/calcaion-1.2.0.apk.sha256", "size": 64}
              ]
            }
        """.trimIndent()

        /** The same release with the sidecar asset missing — offerable, but not installable. */
        val WITHOUT_SIDECAR = """
            {
              "tag_name": "v1.2.0",
              "body": "Release notes.",
              "assets": [
                {"name": "calcaion-1.2.0.apk", "browser_download_url": "https://example.invalid/calcaion-1.2.0.apk", "size": 3}
              ]
            }
        """.trimIndent()
    }
}
