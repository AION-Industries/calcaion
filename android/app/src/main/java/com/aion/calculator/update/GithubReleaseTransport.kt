package com.aion.calculator.update

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Everything the updater fetches over the network, behind the one seam its callers need.
 *
 * **Extending [LatestReleaseSource] rather than standing beside it** — because the checker's
 * `fetchLatestJson()` and the downloader's `fetchText`/`downloadTo` are the same transport seen
 * from two sides, and a caller holding a `ReleaseTransport` must be able to hand it to
 * [UpdateChecker] without an adapter. One interface, one wire implementation, no second object
 * to keep in step with the first.
 *
 * ## The failure contract, stated for the implementor
 *
 * **Every failure leaves this seam as an [UpdateFetchException] whose reason is already decided,
 * and never as a raw `IOException`.** That is the whole reason the mapping lives here and not in
 * the checker: this layer is the only one that sees both the exception and the HTTP status that
 * together name the reason — `IOException` before any response is [FailureReason.NO_CONNECTION],
 * 404 is [FailureReason.NOT_FOUND], 403/429 is [FailureReason.RATE_LIMITED], any other non-200 is
 * [FailureReason.UNREACHABLE]. A checker catching `IOException` itself would have to guess from
 * less information than the transport held, and a guessed reason becomes a wrong sentence shown
 * to the user. **[UpdateChecker] catching only [UpdateFetchException]** is what makes an
 * unmapped transport bug loud instead: it propagates out of the check rather than being
 * mislabelled as a dropped connection.
 *
 * **[onProgress] reports a fraction in `0f..1f`, or `null` when the length is unknown** — the
 * server gave no `Content-Length`, so there is no honest fraction to report and the UI shows an
 * indeterminate bar rather than a number invented from a guess. Unknown length is a state to
 * display, not an error to raise: GitHub's asset CDN answers some downloads without a length,
 * and refusing those would refuse real updates.
 */
interface ReleaseTransport : LatestReleaseSource {

    /** The text at [url] (a release payload, a checksum sidecar). Throws [UpdateFetchException]. */
    suspend fun fetchText(url: String): String

    /**
     * Streams the bytes at [url] into [dest], reporting progress fraction-or-`null` to
     * [onProgress]. On any transport failure mid-stream the partial file is deleted and
     * [UpdateFetchException] (`UNREACHABLE`) thrown — see the class that implements this for why
     * the partial must not survive.
     */
    suspend fun downloadTo(url: String, dest: File, onProgress: (Float?) -> Unit)
}

/**
 * The GitHub API transport: `HttpURLConnection` on the IO dispatcher, mapping every failure onto
 * [FailureReason] at the moment it occurs. See [ReleaseTransport]'s KDoc for the contract this
 * class fulfils; this KDoc is for the choices the contract left open.
 *
 * ## Why `HttpURLConnection` and no HTTP library
 *
 * **The transport has exactly two GETs to make and one stream to copy, and the platform client
 * does both.** Taking OkHttp (or any successor) would add a dependency, its transitive graph and
 * its own release cadence to move in step with, for connection pooling and HTTP/2 this app will
 * never use: one release check per day and one APK per update do not need a warm pool. The
 * brief for this feature allows no new dependency, and the stdlib client is not a compromise
 * here — it is the size of the job.
 *
 * ## Why the `User-Agent` is set explicitly
 *
 * **GitHub's API rejects requests with no `User-Agent`, and `HttpURLConnection`'s default is
 * liable to be empty or absent on some runtimes.** A UA-less check would be answered 403 — which
 * the mapping above would then report to the user as [FailureReason.RATE_LIMITED], a plausible
 * lie about a healthy quota. Naming the app (`calcaion-android`) costs one header and makes the
 * request attributable in GitHub's logs: if this app ever does consume quota unusually, the logs
 * say whose requests they were.
 *
 * ## Why `baseUrl` is a constructor parameter with the API as its default
 *
 * **So the endpoint is built in one place from one base, rather than a full URL literal
 * scattered per call** — and so a test or a future staging deployment can point the same code at
 * another host without editing the repo path that must never drift. The path itself,
 * `repos/AION-Industries/calcaion/releases/latest`, is the public-releases design in one string:
 * the *public* repo is the update source precisely because a private repo's releases cannot be
 * fetched unauthenticated from an installed app. See `UpdateWiringTest`, which needles both halves
 * of that path in code (comments dropped, so this paragraph cannot satisfy it).
 *
 * ## Why the partial file is deleted on a mid-stream failure
 *
 * **A truncated APK in the cache is a trap for every later task.** The downloader verifies the
 * SHA-256 sidecar before installing (a later task's job), but a partial file left behind has a
 * second failure mode: any code path that treats "the file exists in `updates/`" as "the update
 * was downloaded" would hand a corrupt package to the system installer. Deleting the partial at
 * the moment of failure makes the cache's contents mean one thing — a complete download — and
 * frees the space immediately rather than at the next cleanup nobody scheduled. The failure is
 * reported as `UNREACHABLE` whatever dropped mid-stream (a reset connection, a truncated body, a
 * full disk surfacing as `IOException`): at that point the bytes are gone either way, and the
 * user's remedy — retry the download — is the same.
 *
 * ## The timeouts, and where they apply
 *
 * **15 seconds to connect and 15 to read, on `Dispatchers.IO`.** Bounded, because an automatic
 * check that can hang indefinitely hangs the launch path that triggered it; long enough, because
 * a check is one small JSON payload on a mobile connection that may be on a slow first radio
 * wake. The IO dispatcher because `HttpURLConnection` blocks the calling thread for the whole
 * exchange — on the main dispatcher that is an ANR, and on a compute dispatcher it would occupy
 * a core sized for arithmetic.
 */
class GithubReleaseTransport(
    private val baseUrl: String = "https://api.github.com",
) : ReleaseTransport {

    /** The latest release of the public repo, as JSON text. See the class KDoc for the headers. */
    override suspend fun fetchLatestJson(): String =
        fetchTextInternal(
            url = "$baseUrl/repos/AION-Industries/calcaion/releases/latest",
            accept = ACCEPT_JSON,
        )

    /** The text at [url] — a checksum sidecar, say. No `Accept` is forced: the caller named a file, not the API. */
    override suspend fun fetchText(url: String): String = fetchTextInternal(url, accept = null)

    /**
     * Streams [url] into [dest] in 8 KiB buffers so an APK's bytes never sit whole in memory.
     * A non-200 before the first byte throws its mapped reason and creates no file; a failure
     * after that deletes the partial and throws `UNREACHABLE` (see the class KDoc).
     */
    override suspend fun downloadTo(url: String, dest: File, onProgress: (Float?) -> Unit) {
        withContext(Dispatchers.IO) {
            val connection = openConnectionOrNoConnection(url, accept = null)
            try {
                val status = responseCodeOrNoConnection(connection)
                if (status != HttpURLConnection.HTTP_OK) {
                    throw UpdateFetchException(reasonForStatus(status))
                }

                val totalBytes = connection.contentLengthLong
                dest.parentFile?.mkdirs()
                onProgress(if (totalBytes > 0L) 0f else null)
                try {
                    connection.inputStream.use { input ->
                        dest.outputStream().use { output ->
                            val buffer = ByteArray(BUFFER_SIZE_BYTES)
                            var downloadedBytes = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloadedBytes += read
                                if (totalBytes > 0L) {
                                    onProgress(
                                        (downloadedBytes.toFloat() / totalBytes).coerceAtMost(1f),
                                    )
                                }
                            }
                        }
                    }
                } catch (failure: IOException) {
                    dest.delete()
                    throw UpdateFetchException(FailureReason.UNREACHABLE)
                }
            } finally {
                connection.disconnect()
            }
        }
    }

    /** One bounded GET read whole as UTF-8 text; every failure mapped per [ReleaseTransport]. */
    private suspend fun fetchTextInternal(url: String, accept: String?): String =
        withContext(Dispatchers.IO) {
            val connection = openConnectionOrNoConnection(url, accept)
            try {
                val status = responseCodeOrNoConnection(connection)
                if (status != HttpURLConnection.HTTP_OK) {
                    throw UpdateFetchException(reasonForStatus(status))
                }
                try {
                    connection.inputStream.use { input ->
                        input.readBytes().toString(Charsets.UTF_8)
                    }
                } catch (failure: IOException) {
                    // The status line arrived but the body did not survive the trip: there *was*
                    // a response, so this is not NO_CONNECTION — the server was reached and the
                    // payload was lost, which is UNREACHABLE's meaning.
                    throw UpdateFetchException(FailureReason.UNREACHABLE)
                }
            } finally {
                connection.disconnect()
            }
        }

    /**
     * A configured GET connection, or [FailureReason.NO_CONNECTION] if even opening one fails —
     * DNS, no route, no radio: the failures that happen before a server could answer. `15s`
     * connect/read bounds and the explicit `User-Agent` are set here so no call site can forget
     * either (see the class KDoc for why the agent line exists).
     */
    private fun openConnectionOrNoConnection(url: String, accept: String?): HttpURLConnection = try {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", USER_AGENT)
        if (accept != null) {
            connection.setRequestProperty("Accept", accept)
        }
        connection
    } catch (failure: IOException) {
        throw UpdateFetchException(FailureReason.NO_CONNECTION)
    }

    /** The status line, or [FailureReason.NO_CONNECTION] if the exchange dies before one arrives. */
    private fun responseCodeOrNoConnection(connection: HttpURLConnection): Int = try {
        connection.responseCode
    } catch (failure: IOException) {
        throw UpdateFetchException(FailureReason.NO_CONNECTION)
    }

    /** The one status mapping every call shares (see [ReleaseTransport]'s KDoc). */
    private fun reasonForStatus(status: Int): FailureReason = when (status) {
        HttpURLConnection.HTTP_NOT_FOUND -> FailureReason.NOT_FOUND
        HttpURLConnection.HTTP_FORBIDDEN, STATUS_TOO_MANY_REQUESTS -> FailureReason.RATE_LIMITED
        else -> FailureReason.UNREACHABLE
    }

    private companion object {

        /** Connect and read timeouts: bounded so a check cannot hang a launch, generous for one payload. */
        const val TIMEOUT_MS = 15_000

        /** The explicit agent GitHub's API requires (see the class KDoc). */
        const val USER_AGENT = "calcaion-android"

        /** The API media type the latest-release endpoint is asked for. */
        const val ACCEPT_JSON = "application/vnd.github+json"

        /** Streaming buffer: 8 KiB copies an APK without ever holding it in memory. */
        const val BUFFER_SIZE_BYTES = 8 * 1024

        /**
         * HTTP 429 as a literal, because Android's `HttpURLConnection` carries no constant for
         * it (checked at compile time: the reference does not resolve). Named here so the one
         * `when` in [reasonForStatus] reads as statuses rather than numbers.
         */
        const val STATUS_TOO_MANY_REQUESTS = 429
    }
}

/**
 * The running app's `versionName` as the updater compares it, or `"0.0.0"` if Android reports
 * none.
 *
 * **Flag `0`, deliberately** — no `PackageManager` features beyond the plain lookup are needed,
 * because the checker compares `versionName` strings through the pure `compareVersions`, and a
 * `longVersionCode` would be a second answer to "which is newer" that the string compare already
 * gives. **The `"0.0.0"` fallback chooses the safe direction of failure**: a `null` version name
 * reaching the compare would crash the check, while `0.0.0` makes any published release read as
 * newer — the app offers an update it might not need rather than dying on a packaging fact it
 * cannot act on. A release build of this app always declares a `versionName` (see
 * `app/build.gradle.kts`), so the fallback is a guard for the exotic case, not a path.
 */
fun installedVersionName(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
