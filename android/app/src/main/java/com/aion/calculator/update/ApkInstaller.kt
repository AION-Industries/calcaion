package com.aion.calculator.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * The hand-off of a downloaded APK to Android's installer — and the permission question that
 * gates it — behind the seam the controller tests against.
 *
 * **An interface with one system implementation** for the same reason [ReleaseTransport] is one:
 * the controller's decisions (refuse to download what may not be installed, open the settings
 * screen when refused, hand the verified file over exactly once) are all testable over a fake
 * that records calls, while the real hand-off is a device-boundary act no JVM suite here can
 * execute. What is asserted in this module is that the wiring *exists* — see `UpdateWiringTest`,
 * which needles the permission check and the grant flag in code, comments dropped so this KDoc
 * cannot satisfy it.
 *
 * ## Why the permission is asked before the download, not after
 *
 * **The controller checks [canInstall] before downloading a single byte**, and this interface is
 * shaped for that: `canRequestPackageInstalls` is a cheap synchronous question, while an APK is
 * megabytes and a denied install permission turns a completed download into a file that may not
 * be installed. Asking first spends the user's data only on an update that can actually land;
 * asking after would make "downloaded but not installable" a state the UI must then explain.
 * The refusal path is [openUnknownSourcesSettings], which lands the user on this app's own
 * toggle rather than a global list they must then hunt through.
 *
 * ## Why there is no silent install, and never will be from here
 *
 * **Installing through `ACTION_VIEW` means the system installer shows its own confirmation, and
 * the user consenting there is the security model, not a missing feature.** A silent install
 * would need a privileged permission this app does not hold and should not seek; and an updater
 * that could install unattended would turn any compromised download source into unattended code
 * execution. The checksum verification a later task performs before this hand-off is the app's
 * half of the bargain; the system dialog is the user's.
 */
interface ApkInstaller {

    /** Whether Android will currently let this app ask to install the downloaded APK. */
    fun canInstall(context: Context): Boolean

    /** Hands [file] to the system installer, which asks the user to confirm. */
    fun install(context: Context, file: File)

    /** Opens the system screen where this app's install permission can be granted. */
    fun openUnknownSourcesSettings(context: Context)
}

/**
 * The system-backed [ApkInstaller]. Every member is a few lines of platform API; the KDoc is
 * for why those lines and not their neighbours.
 *
 * ## Why `FileProvider`, and why the grant flag travels with it
 *
 * **A downloaded APK lives in the app's cache, and the system installer is another app's process**
 * — it may not read a `file://` path in this app's sandbox (since Android 7 the platform throws
 * `FileUriExposedException` for exactly that hand-off), and the provider that mints a `content://`
 * URI for it is declared non-exported in the manifest. The grant flag is what makes that minting
 * usable: without `FLAG_GRANT_READ_URI_PERMISSION` the installer activity holds a URI it has no
 * permission to open, and the hand-off fails with a permission error that looks, from inside the
 * app, like a corrupt APK. **The authority is derived here as `packageName + ".fileprovider"`**
 * and declared in the manifest as `${applicationId}.fileprovider` — the same string by
 * construction (`applicationId` is the package name), so the two sides cannot drift the way a
 * hard-coded authority on one side and a derived one on the other eventually would. The provider
 * serves only the `updates/` cache path (see `res/xml/update_file_paths.xml`): every path a
 * provider may mint a URI for is a path some other app may be granted read access to.
 *
 * ## Why `FLAG_ACTIVITY_NEW_TASK` rides on both intents
 *
 * **These intents are started from a [Context] the caller chooses**, and the controller is built
 * over the application context — from which starting an activity with no task flag throws. From
 * an activity context the flag is a no-op. Carrying it here means the hand-off works from either
 * context the seam allows, rather than depending on which one a future caller remembers to pass.
 *
 * ## Why `canInstall` needs no version guard
 *
 * **`canRequestPackageInstalls` exists from API 26, and this app's `minSdk` is 26** — the guard
 * every sample carries for older devices would be dead code here, and dead code in a permission
 * check is how a wrong branch (say, defaulting to "allowed") hides for a release.
 */
object SystemApkInstaller : ApkInstaller {

    /** `canRequestPackageInstalls()` — no guard needed at `minSdk 26` (see the object KDoc). */
    override fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /**
     * `ACTION_VIEW` on the provider-minted URI with the APK mime type and the read grant — plus
     * the new-task flag that makes the hand-off valid from a non-activity context.
     */
    override fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /** The unknown-sources screen scoped to this package, so the toggle the user needs is the one shown. */
    override fun openUnknownSourcesSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + context.packageName),
        )
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
