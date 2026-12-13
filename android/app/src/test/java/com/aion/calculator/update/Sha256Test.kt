package com.aion.calculator.update

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [sha256Hex] and [parseSidecarHash] — the integrity half of the updater, and the half that
 * decides whether a downloaded APK is the published APK.
 *
 * ## Why known-answer vectors, and where they come from
 *
 * **The expected values below are the published FIPS 180-4 examples for `"abc"` and for the empty
 * string**, restated as literals rather than computed by the code under test. A hash asserted
 * against itself would pass under any consistent mistake — wrong algorithm included. `"abc"` also
 * pins the byte encoding: the vector is over the UTF-8 bytes, so an implementation hashing the
 * platform charset would be caught here on any platform whose default is not UTF-8.
 *
 * **The file overload is asserted against the bytes overload on a payload larger than the
 * streaming buffer.** That one comparison is what proves the `File` path streams the same digest
 * the one-shot path computes — a file reader that hashed only its first buffer, or hashed the
 * buffer's full capacity including the stale tail of the final short read, would diverge there
 * and nowhere else in this file.
 */
class Sha256Test {

    /** `ba7816bf…20015ad` — the FIPS 180-4 SHA-256 of ASCII `"abc"`, in full. */
    @Test
    fun `the bytes of abc hash to the published vector`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256Hex("abc".toByteArray(Charsets.UTF_8)),
        )
    }

    /** The empty-input vector: an empty download must hash to this, and therefore never collide. */
    @Test
    fun `empty bytes hash to the published empty vector`() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            sha256Hex(ByteArray(0)),
        )
    }

    /**
     * A real file holding `"abc"` hashes to the same published vector as the bytes do.
     *
     * **A real temp file rather than a fake stream**, because the production overload reads an
     * actual downloaded APK from disk; a fake would test the fake's buffering instead. The file
     * is deleted in `finally` so a failed assertion does not leave debris behind for the next run.
     */
    @Test
    fun `a file holding abc hashes to the same published vector`() {
        val file = File.createTempFile("sha256-test", ".bin")
        try {
            file.writeBytes("abc".toByteArray(Charsets.UTF_8))

            assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                sha256Hex(file),
            )
        } finally {
            file.delete()
        }
    }

    /** An empty file is the empty vector through the streaming path — no reads at all. */
    @Test
    fun `an empty file hashes to the empty vector`() {
        val file = File.createTempFile("sha256-test-empty", ".bin")
        try {
            assertEquals(
                "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                sha256Hex(file),
            )
        } finally {
            file.delete()
        }
    }

    /**
     * Streaming and one-shot agree past the buffer size, in both directions of the comparison.
     *
     * **200 KiB of patterned bytes** crosses any plausible internal buffer several times over and
     * ends mid-buffer, which is the alignment that exposes a stale-tail bug: a reader that hashed
     * `buffer` instead of the `read` count would include leftover bytes from the previous chunk
     * in its final block and diverge from the one-shot digest exactly here.
     */
    @Test
    fun `the file overload streams the same digest the bytes overload computes, past the buffer`() {
        val bytes = ByteArray(200 * 1024) { index -> (index % 251).toByte() }
        val file = File.createTempFile("sha256-test-large", ".bin")
        try {
            file.writeBytes(bytes)

            assertEquals(sha256Hex(bytes), sha256Hex(file))
        } finally {
            file.delete()
        }
    }

    /**
     * A published sidecar is `"<hash>  <filename>"` (the `sha256sum` shape): the hash is the
     * first whitespace-delimited token, upper case in the fixture to prove the returned value is
     * normalised to lower case.
     *
     * **Normalisation is load-bearing, not cosmetic.** The downloader compares this value against
     * [sha256Hex]'s lower-case output; a sidecar published or transcribed in upper case must
     * still verify, and a mismatch would otherwise delete a perfectly good APK and report an
     * integrity failure for a casing difference.
     */
    @Test
    fun `a sidecar's first token is returned lower-cased`() {
        val sidecar = "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD  calcaion-1.2.0.apk\n"

        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            parseSidecarHash(sidecar),
        )
    }

    /** Leading whitespace precedes the token in a hand-edited or wrapped sidecar; it is not part of the hash. */
    @Test
    fun `leading whitespace before the hash is skipped`() {
        val sidecar = "  \n\tba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad calcaion-1.2.0.apk"

        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            parseSidecarHash(sidecar),
        )
    }

    /**
     * Anything whose first token is not exactly 64 hex characters is refused as `null`.
     *
     * **Each refusal is a different way a sidecar download can go wrong** — an HTML error page
     * where the checksum should be, an empty body, a truncated hash, one transposed non-hex
     * character — and `null` is what the downloader turns into `INTEGRITY_FAILED` rather than
     * into a comparison against a garbage string that would fail less clearly. The 63- and
     * 65-character cases pin "exactly 64" from both sides; a `>= 64` or substring check would
     * pass one of them.
     */
    @Test
    fun `garbage sidecars parse to null`() {
        assertNull("an error page is not a hash", parseSidecarHash("<html>404 Not Found</html>"))
        assertNull("empty content has no token", parseSidecarHash(""))
        assertNull("whitespace alone has no token", parseSidecarHash("  \n\t "))
        assertNull(
            "63 hex chars is one short of a SHA-256",
            parseSidecarHash("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015a calcaion-1.2.0.apk"),
        )
        assertNull(
            "65 hex chars is one too many",
            parseSidecarHash("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ada calcaion-1.2.0.apk"),
        )
        assertNull(
            "a non-hex character anywhere in the token refuses it",
            parseSidecarHash("ga7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad calcaion-1.2.0.apk"),
        )
    }
}
