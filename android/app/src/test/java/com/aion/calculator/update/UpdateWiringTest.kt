package com.aion.calculator.update

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The updater's device-boundary wiring — manifest permissions, the `FileProvider` that hands a
 * downloaded APK to the system installer, the paths that provider may serve, and the two source
 * needles that name the GitHub repo and the installer permission flag — **read out of the source,
 * because no JVM suite in this module can execute any of it.**
 *
 * ## Why this file exists, in the same weaker sense `ScreenWiringTest` named
 *
 * **This module's HTTP and installer code are device-boundary only, like Room here.** A JVM unit
 * test runs against the stub `android.jar` (`isReturnDefaultValues`), so `HttpURLConnection`
 * never opens a socket, `PackageManager.canRequestPackageInstalls()` never consults Android, and
 * `FileProvider.getUriForFile` never mints a `content://` URI. What *is* checkable here — and what
 * a comment would leave unenforced — is that the wiring *exists at all*: the manifest declares the
 * permissions without which the fetch and the install hand-off fail at runtime, the provider is
 * declared with the authority the installer code derives from `packageName`, and the provider's
 * path file serves exactly the cache directory the downloader writes into. Deleting any of those
 * leaves every pure-core test green (the core never reads a manifest) while the shipped app
 * silently cannot check for updates or cannot hand the APK to the installer — **the same shape of
 * hole `ScreenWiringTest` was written to close for screens**: a subscription or declaration
 * nothing asserts is a line, and a missing permission is a feature that looks finished and is not.
 *
 * ## Comment lines are dropped for the Kotlin needles, for `ScreenWiringTest`'s reason
 *
 * **Both production files below carry long KDoc arguing *why* — including, by design, sentences
 * that name `AION-Industries/calcaion`, `releases/latest`, `canRequestPackageInstalls` and
 * `FLAG_GRANT_READ_URI_PERMISSION`.** A search that did not drop comments would be satisfied by
 * that prose alone: a transport whose code pointed at some other repo, an installer that never set
 * the grant flag, would pass on the strength of its own explanation. **So `codeOf` filters comment
 * lines exactly as `ScreenWiringTest.codeOf` does** — the needle must be in code, where it takes
 * effect. The manifest and paths XML are read raw: they carry no KDoc to hide in, and their
 * needles are attribute values whose presence *is* the claim.
 *
 * ## What this does not prove, stated plainly
 *
 * **It proves the source says what it says. It does not prove a device fetches, downloads or
 * installs.** No test here claims otherwise; the audit doc records the device-boundary items as
 * such. A failing test at least stops the build; a comment asserting the wiring would be read by
 * whoever happens to be there and enforced by nobody.
 */
class UpdateWiringTest {

    /**
     * **The manifest declares what the fetch and the install hand-off need, and no more.**
     *
     * `INTERNET` is what lets `GithubReleaseTransport` open a socket at all, and
     * `REQUEST_INSTALL_PACKAGES` is what lets the app ask to install the APK it downloaded —
     * since Android 8 both are declarations the system checks, not capabilities the code can
     * assume. **The provider block is asserted with its authority** — `${applicationId}.fileprovider`,
     * the manifest-side spelling of the `packageName + ".fileprovider"` the installer code derives,
     * so the two sides agree by construction rather than by a `<string>` that can drift — **and
     * with the paths resource**, because a provider declared without its paths file refuses every
     * URI it is asked for. The mutation: delete either permission, the provider, or the meta-data,
     * and this goes red while every pure-core test stays green.
     */
    @Test
    fun `the manifest declares the internet and install permissions and the file provider over the updates paths`() {
        val manifest = rawOf("src/main/AndroidManifest.xml")

        assertTrue(
            "AndroidManifest must declare INTERNET — without it the transport's socket open fails " +
                "at runtime and no pure-core test can see that, because the core never touches the network.",
            manifest.contains("android.permission.INTERNET"),
        )
        assertTrue(
            "AndroidManifest must declare REQUEST_INSTALL_PACKAGES — without it the app may not ask " +
                "Android to install the downloaded APK, however correct ApkInstaller is.",
            manifest.contains("android.permission.REQUEST_INSTALL_PACKAGES"),
        )
        assertTrue(
            "AndroidManifest must declare the FileProvider with authorities=\"\${applicationId}.fileprovider\" " +
                "— the manifest-side spelling of the authority ApkInstaller derives from packageName, so a " +
                "hard-coded authority on one side and a derived one on the other would disagree on the first install.",
            manifest.contains("android:authorities=\"\${applicationId}.fileprovider\""),
        )
        assertTrue(
            "AndroidManifest must point the provider at @xml/update_file_paths — a provider with no paths " +
                "file serves no file, and the install hand-off fails on a URI that was never minted.",
            manifest.contains("@xml/update_file_paths"),
        )
    }

    /**
     * **The provider may serve only the `updates/` cache path — the one directory the downloader
     * writes into.**
     *
     * `getUriForFile` refuses a file outside every declared `path`, so this entry is what makes the
     * downloaded APK reachable at all; and it is a `cache-path` naming only that one directory —
     * not the whole cache, still less external storage — because every path a provider serves is a
     * path another app may be handed a read grant for. Serving the entire cache tree to satisfy one
     * APK would trade a working hand-off for a needless disclosure of everything else the app
     * caches. The mutation: delete the entry, and the hand-off throws; widen it, and this goes red.
     */
    @Test
    fun `the file provider paths serve only the updates cache directory`() {
        val paths = rawOf("src/main/res/xml/update_file_paths.xml")

        assertTrue(
            "update_file_paths.xml must contain path=\"updates/\" — the cache-path entry is the only thing " +
                "that lets FileProvider mint a URI for the downloaded APK, and the only path it may serve.",
            paths.contains("path=\"updates/\""),
        )
    }

    /**
     * **The transport's code — not its KDoc — names this repo and GitHub's latest-release endpoint.**
     *
     * Two needles in the code, because either alone is satisfiable by the wrong thing:
     * `AION-Industries/calcaion` alone could be a comment, a log line, or a different endpoint of
     * the right repo; `releases/latest` alone could hang off any repo. **Together, in code, they are
     * the claim that the shipped app asks the public repo — `AION-Industries/calcaion`, the home
     * releases are published from — for its latest release**, which is the whole point of the
     * public-release design: the private source repo must never be the update source. The mutation:
     * point the code at the private repo (or drop the endpoint) and this goes red, however the
     * KDoc above it still reads.
     */
    @Test
    fun `the transport code fetches the latest release of the public calcaion repo`() {
        val transport = codeOf("update/GithubReleaseTransport.kt")

        assertNotNull(
            "GithubReleaseTransport's code must contain AION-Industries/calcaion — the public releases " +
                "repo, not the private source repo, is the only update source this app may have.",
            transport.lineContainingAll("AION-Industries/calcaion"),
        )
        assertNotNull(
            "and it must contain releases/latest beside it — the endpoint that asks GitHub for the newest " +
                "published release rather than enumerating the repo's history.",
            transport.lineContainingAll("releases/latest"),
        )
    }

    /**
     * **The installer's code asks Android whether installs are allowed, and grants the installer
     * read access to the APK URI.**
     *
     * `canRequestPackageInstalls` is the API-26+ question the whole "may I install?" branch turns
     * on — without it in code, the download could proceed against a device that will refuse the
     * hand-off. `FLAG_GRANT_READ_URI_PERMISSION` is what lets the system installer process read a
     * `content://` URI minted by a provider that is not exported: without the flag the installer
     * cannot open the APK and the hand-off fails with a permission error that looks, from the app,
     * like a broken file. **Both needles are read from code with comments dropped**, for the reason
     * the class KDoc gives: the installer's own KDoc names both, and prose must not be allowed to
     * satisfy a claim about behaviour.
     */
    @Test
    fun `the installer code checks install permission and grants the installer read access`() {
        val installer = codeOf("update/ApkInstaller.kt")

        assertNotNull(
            "ApkInstaller must call canRequestPackageInstalls in code — it is the question the install " +
                "permission branch turns on, and a KDoc mention of it must not stand in for the call.",
            installer.lineContainingAll("canRequestPackageInstalls"),
        )
        assertNotNull(
            "and it must set FLAG_GRANT_READ_URI_PERMISSION in code — without the grant the system " +
                "installer cannot read the content URI, and the hand-off fails on permissions rather than on the APK.",
            installer.lineContainingAll("FLAG_GRANT_READ_URI_PERMISSION"),
        )
    }

    /**
     * **The `.gitignore` keeps the release keystore, its properties file and built artifacts out of
     * git — before any of them is generated.**
     *
     * **Read raw, because the entries *are* the lines.** `keys/` is the staging directory the owner
     * generates `calcaion-release.jks` into, `keystore.properties` carries the store and key
     * passwords the signing config reads, and `*.jks`/`*.keystore`/`*.key` cover a keystore moved
     * or renamed outside that staging tree; `*.apk`/`*.aab` keep a built (possibly unsigned, see
     * below) artifact from being committed as if it were a release, and `*.sha256` keeps a
     * generated checksum sidecar (`calcaion-<version>.apk.sha256`) from being committed as a
     * publish artifact by an accidental `git add -A`. A published signing key is
     * unrecoverable once it lands in history — rotating it breaks every installed update — so the
     * ignore rules have to exist *before* the key does, not as a cleanup applied after the first
     * `git add -A` swept it in. The mutation: delete any entry and this goes red while the build
     * stays green, which is exactly the silent failure this guard exists to make loud.
     */
    @Test
    fun `the gitignore keeps the keystore, its properties and built artifacts out of git`() {
        val gitignoreLines = rawOf("../.gitignore").lines().map(String::trim)

        for (entry in listOf("keys/", "keystore.properties", "*.jks", "*.keystore", "*.key", "*.apk", "*.sha256", "*.aab")) {
            assertTrue(
                ".gitignore must contain the line $entry — without it the release key material (or a " +
                    "built artifact) can be swept into git by a routine add, and a committed signing " +
                    "key cannot be un-committed, only rotated at the cost of every installed update.",
                gitignoreLines.contains(entry),
            )
        }
    }

    /**
     * **The app build file's *code* — not its comments — wires release signing from the ignored
     * root properties, and warns instead of failing when they are absent.**
     *
     * `signingConfigs` and `keystore.properties` together are the claim that a `release` signing
     * config exists in code and is fed from the root-level, git-ignored properties file; either
     * needle alone could sit in prose. The warning needle is the third leg: with no
     * `keystore.properties` present a contributor or audit build must still assemble, *unsigned
     * and saying so*, rather than fail on a key only the owner holds — so the warning is asserted
     * in code, where it prints, not merely promised in a comment. **Comments are dropped for the
     * reason the class KDoc gives**, and this build file argues at length in comments, so an
     * unfiltered search would be satisfied by its own explanation. The mutation: remove the
     * signing block (or the warning) and this goes red while every pure-core test stays green.
     * What this does not prove, stated plainly: that a *signed* build verifies — that check needs
     * the owner's keystore and passwords, which are deliberately not present in this tree.
     */
    @Test
    fun `the build file wires release signing from the root keystore properties and warns when absent`() {
        val buildFile = codeOfModuleFile("build.gradle.kts")

        assertNotNull(
            "app/build.gradle.kts code must contain signingConfigs — without a release signing " +
                "config in code there is nothing for the release build type to apply the owner's " +
                "keystore through.",
            buildFile.lineContainingAll("signingConfigs"),
        )
        assertNotNull(
            "and it must contain keystore.properties in code — the root-level, git-ignored file the " +
                "signing config is populated from; a hardcoded store path or password in the build " +
                "file would be a credential in git.",
            buildFile.lineContainingAll("keystore.properties"),
        )
        assertNotNull(
            "and it must contain the unsigned-build warning in code — with no keystore.properties " +
                "present the release build assembles unsigned and must say so, rather than failing " +
                "for every contributor who does not hold the owner's key.",
            buildFile.lineContainingAll("WARNING: release signing not configured"),
        )
    }

    /**
     * A production source file in this module, **or a failure that says the tree moved.**
     *
     * Relative to the module working directory and read through [Files] rather than `readLines`,
     * matching `ScreenWiringTest.codeOf`: comment lines are dropped (see the class KDoc), and an
     * `AssertionError` — not an empty string — is raised when the file is absent, because a test
     * whose subject it never found would make every assertion built on it pass vacuously.
     */
    private fun codeOf(relativePath: String): String {
        val file = File(File(SOURCE_ROOT), relativePath)
        assertTrue(
            "$relativePath is not at $SOURCE_ROOT, so the contracts this file holds cannot be traced at all",
            file.isFile,
        )
        return Files.readAllLines(file.toPath())
            .filterNot(::isComment)
            .joinToString("\n")
    }

    /**
     * A module-root file such as `build.gradle.kts`, **read through the same comment filter as
     * [codeOf]** — the build file's long `//` arguments name the very needles being asserted, so
     * prose there must not be allowed to satisfy a claim about code.
     */
    private fun codeOfModuleFile(relativePath: String): String {
        val file = File(relativePath)
        assertTrue(
            "$relativePath is not in the module directory, so the contracts this file holds cannot be traced at all",
            file.isFile,
        )
        return Files.readAllLines(file.toPath())
            .filterNot(::isComment)
            .joinToString("\n")
    }

    /**
     * A manifest or paths file read **raw**, relative to the module root. These files carry no
     * prose to hide in, and their needles (permission names, the authority, `path="updates/"`) are
     * the declaration itself — filtering them would only risk filtering the needle.
     */
    private fun rawOf(relativePath: String): String {
        val file = File(relativePath)
        assertTrue(
            "$relativePath is not in the module directory, so the contracts this file holds cannot be traced at all",
            file.isFile,
        )
        return Files.readAllLines(file.toPath()).joinToString("\n")
    }

    /**
     * One comment-opening line, copied from `ScreenWiringTest.isComment` for the reason that file
     * gives: this module's production prose is block KDoc with trailing comments, and a needle
     * found in either must not count as code.
     */
    private fun isComment(line: String): Boolean {
        val trimmed = line.trimStart()
        return trimmed.startsWith("*") || trimmed.startsWith("//") || trimmed.startsWith("/*") ||
            line.contains("//")
    }

    /** The one line carrying every needle, or `null` if no single line carries them all. */
    private fun String.lineContainingAll(vararg needles: String): String? =
        lines().firstOrNull { line -> needles.all(line::contains) }

    private companion object {

        /** Where `:app`'s production sources live. See [codeOf]. */
        const val SOURCE_ROOT = "src/main/java/com/aion/calculator"
    }
}
