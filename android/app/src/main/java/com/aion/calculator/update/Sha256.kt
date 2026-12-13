package com.aion.calculator.update

import java.io.File
import java.security.MessageDigest

/**
 * SHA-256 as lower-case hex, and the reading of a published checksum sidecar.
 *
 * ## Why this file exists apart from the downloader
 *
 * **Verification is the step that stands between "bytes arrived" and "bytes may be installed"**,
 * and it must be decidable without a network, a context, or an Android runtime — so the hashing
 * and sidecar parsing live here as pure functions over bytes, file and text, and the downloader
 * (a later task) is a caller of them rather than a second implementation. A hash computed inside
 * the download loop could not be asserted against the published FIPS vectors in `Sha256Test`;
 * these can, and are.
 *
 * **Lower-case hex is the one spelling, everywhere.** [sha256Hex] emits it; [parseSidecarHash]
 * normalises to it. The downloader compares the two strings, and a sidecar published or
 * transcribed in upper case must still verify — case-normalising at the parse border is what
 * stops a casing difference from deleting a perfectly good APK as an integrity failure.
 * Normalisation is stated as a property of the parse, once, rather than hoped for at each
 * comparison site.
 *
 * ## Why the file overload streams
 *
 * **An APK is megabytes; the bytes overload is for tests and small in-memory content.** The
 * [File] overload feeds the digest a buffer at a time and never holds the file in memory, and
 * `Sha256Test` pins it against the bytes overload on a payload past the buffer size — the
 * alignment where a stale-tail bug (hashing the buffer's capacity instead of the read count on
 * the final short read) would diverge. Padding the digest input with whatever the buffer held
 * last time is exactly the bug a streaming loop invites, and exactly what that comparison
 * catches.
 */

/**
 * The SHA-256 of [bytes] as lower-case hex — 64 characters, no separators.
 */
fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).toLowerHex()

/**
 * The SHA-256 of [file]'s contents, streamed. See the file KDoc for why streaming, and for the
 * buffer-tail bug the read count below is careful about: only the `read` bytes each iteration
 * are fed to the digest, never the buffer's full capacity.
 */
fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().toLowerHex()
}

/** The streaming buffer for [sha256Hex]`(file)` — `java.io`'s own default size, named once. */
private const val DEFAULT_BUFFER_SIZE: Int = 8 * 1024

/**
 * The hash in a checksum sidecar's text, lower-cased — or `null` if the text carries none.
 *
 * A sidecar is the `sha256sum` shape `"<hash>  <filename>"`: the hash is the **first
 * whitespace-delimited token**, and it must be exactly 64 hex characters. Anything else — an
 * HTML error page where the checksum should be, an empty body, a 63- or 65-character token, one
 * non-hex character — is `null`, which the downloader reads as a failed verification rather than
 * comparing against a garbage string and failing less clearly. Leading whitespace is skipped
 * (the first *token*, not the first characters), so a hand-edited or wrapped sidecar still
 * parses. Only the first token is judged: a sidecar whose hash is sound but whose filename token
 * is odd still verifies, because the filename is not what integrity turns on.
 */
fun parseSidecarHash(content: String): String? {
    val token = content.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    if (token.length != 64) return null
    if (!token.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return token.lowercase()
}

/** Lower-case hex, by nibbles — no formatter, so no locale can reshape a digit mid-hash. */
private fun ByteArray.toLowerHex(): String {
    val digits = "0123456789abcdef"
    val builder = StringBuilder(size * 2)
    for (byte in this) {
        val value = byte.toInt() and 0xFF
        builder.append(digits[value ushr 4])
        builder.append(digits[value and 0x0F])
    }
    return builder.toString()
}
