package com.aion.calculator.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [parseLatestRelease] against a trimmed, real-shaped GitHub "latest release" payload.
 *
 * ## Why a fixture shaped like GitHub's, and why the failure cases are the point
 *
 * **The parser is a purpose-built extractor (see `ReleaseParser`'s KDoc for why `org.json` is not
 * used under this module's JVM tests), so its contract has to be pinned at the level of the payload
 * it will actually meet.** That payload carries more than the four fields read here, carries them
 * among other fields, and escapes its free text: the happy-path fixture below embeds an escaped
 * quote, an escaped newline, an escaped backslash and `\uXXXX` escapes in `body`, so a parser that
 * stopped at the first inner quote would fail the very first assertion rather than a later one.
 *
 * **Every refusal is asserted as `null`, and the refusals are the security-relevant half of this
 * file.** A release with no numeric tag, no APK, or two APKs is not a release this app may act on:
 * guessing which of two APKs to install, or treating `nightly` as a version, would turn a malformed
 * or hostile payload into an install prompt. The parser's answer to all of them is the same `null`,
 * which [UpdateChecker] maps to `Failed(MALFORMED)` — a refusal a user can retry, never an APK a
 * user is talked into installing.
 */
class ReleaseParserTest {

    /**
     * The happy path, asserting every field of [ReleaseInfo] and both assets whole.
     *
     * **Whole-value equality on the assets rather than field-by-field probing**, so a parser that
     * swapped `size` and something else, or read the sidecar's URL for the APK, fails here on the
     * values themselves. `checksums.txt` is in the fixture only to prove it is ignored: it is
     * neither the APK nor the sidecar, and a parser that counted every asset would see three
     * candidates where the contract sees exactly one APK.
     *
     * **The `body` assertion is the unescaping contract.** The fixture's JSON text contains `\"`,
     * `\n`, `\\`, `\u2014` and `\u00e9`; the expected value contains the characters those escapes
     * denote. A extractor that returned the raw JSON spelling would fail this one assertion and no
     * other, which is exactly the split wanted.
     */
    @Test
    fun `a real-shaped payload parses to its tag, version, body and exactly its apk and sidecar`() {
        val release = parseLatestRelease(FIXTURE)

        assertEquals("the tag as published, v prefix and all", "v1.2.0", release?.tag)
        assertEquals("the version is the tag with its one leading v stripped", "1.2.0", release?.version)
        assertEquals(
            "the body with every JSON escape decoded",
            "Fixed \"crash\" on start.\nSecond line \\ done \u2014 caf\u00e9.",
            release?.body,
        )
        assertEquals(
            "the one .apk asset, whole",
            ReleaseAsset(
                name = "calcaion-1.2.0.apk",
                downloadUrl = "https://example.invalid/calcaion-1.2.0.apk",
                sizeBytes = 4_567_890L,
            ),
            release?.apkAsset,
        )
        assertEquals(
            "the .apk.sha256 asset, whole — and checksums.txt is neither asset",
            ReleaseAsset(
                name = "calcaion-1.2.0.apk.sha256",
                downloadUrl = "https://example.invalid/calcaion-1.2.0.apk.sha256",
                sizeBytes = 64L,
            ),
            release?.sha256Asset,
        )
    }

    /**
     * A release with no sidecar asset is parseable and carries `null`, not a refusal.
     *
     * **The sidecar is optional at this layer because its absence is a different decision made
     * later** ([UpdateController] refuses to download without one and reports `INTEGRITY_FAILED`),
     * and conflating "no checksum published" with "payload could not be read" would report a
     * publishing omission as a parsing failure. What this file pins is only that the APK still
     * parses and the sidecar slot is honestly empty.
     */
    @Test
    fun `a payload without a sidecar asset parses with a null sha256 asset`() {
        val withoutSidecar = FIXTURE.replace(",\n    $SHA256_ASSET_LINE", "")

        val release = parseLatestRelease(withoutSidecar)

        assertEquals("1.2.0", release?.version)
        assertEquals("calcaion-1.2.0.apk", release?.apkAsset?.name)
        assertNull("no .apk.sha256 asset was published, so the slot is null", release?.sha256Asset)
    }

    /**
     * No `tag_name` at all: there is no version to compare, so there is no release.
     *
     * **Asserted as a whole-payload refusal rather than `version == null`** because [ReleaseInfo]
     * has no nullable version to fall back to — a release object with a guessed version is the
     * thing being refused.
     */
    @Test
    fun `a payload with no tag_name is refused`() {
        val withoutTag = FIXTURE.replace("\"tag_name\": \"v1.2.0\",", "")

        assertNull(parseLatestRelease(withoutTag))
    }

    /**
     * A tag that is not a numeric dotted version, even though it is a perfectly good tag.
     *
     * **`nightly` is the realistic case** — a moving prerelease channel published from the same
     * repository shape — and the refusal is what keeps this app off it: [compareVersions] over
     * non-numeric components has no meaning, so the tag is refused at the border rather than
     * compared meaningfully-nowhere downstream.
     */
    @Test
    fun `a non-numeric tag is refused`() {
        val nightly = FIXTURE.replace("\"tag_name\": \"v1.2.0\"", "\"tag_name\": \"nightly\"")

        assertNull(parseLatestRelease(nightly))
    }

    /**
     * Zero assets whose names end with `.apk`: nothing installable, so nothing to parse.
     *
     * **The `.apk.sha256` and `checksums.txt` assets remain in this payload on purpose.** The
     * refusal must come from the APK count being zero, not from the assets array being empty —
     * a parser that refused any payload whose first asset was not an APK would pass an
     * empty-array test while failing the real one.
     */
    @Test
    fun `a payload with no apk asset is refused`() {
        val withoutApk = FIXTURE.replace("$APK_ASSET_LINE,\n    ", "")

        assertNull(parseLatestRelease(withoutApk))
    }

    /**
     * Two `.apk` assets: the refusal, not a guess.
     *
     * **There is no rule in the payload that says which of two APKs is "the" release** — first,
     * largest and lexicographically-last are all inventions, and each invented rule installs a
     * binary nobody chose. Exactly-one is checked the way a checksum is: an ambiguity is a
     * failure to be reported (`MALFORMED` upstream), never a coin to be flipped here.
     */
    @Test
    fun `a payload with two apk assets is refused rather than guessed between`() {
        val twoApks = FIXTURE.replace(
            "$APK_ASSET_LINE,",
            "$APK_ASSET_LINE,\n    $SECOND_APK_ASSET_LINE,",
        )

        assertNull(parseLatestRelease(twoApks))
    }

    /**
     * The `.apk` suffix test is case-sensitive, so `.APK` is not an APK to this parser.
     *
     * **Pinned because the release pipeline publishes lower-case names** and a case-insensitive
     * match would let a stray `BACKUP.APK` asset become a candidate installable. The contract is
     * the literal suffix; this test is what keeps it literal.
     */
    @Test
    fun `an upper-case APK extension name does not count as the apk asset`() {
        val upperCase = FIXTURE.replace("calcaion-1.2.0.apk\"", "calcaion-1.2.0.APK\"")

        assertNull(parseLatestRelease(upperCase))
    }

    /**
     * Truncated JSON — cut mid-string inside the assets array — is refused, never half-parsed.
     *
     * **The cut is placed inside the APK asset's own name** so that a parser which recovered
     * "most of" the payload would have the tag and body already and could only fail on the
     * asset: the refusal therefore proves the incomplete asset is not salvaged into a release.
     * A truncated download is exactly the shape a dropped connection produces, and it must read
     * as `MALFORMED`, not as the release it almost was.
     */
    @Test
    fun `truncated json is refused`() {
        val cutInsideApkName = FIXTURE.indexOf("calcaion-1.2.0.apk") + 10

        assertNull(parseLatestRelease(FIXTURE.substring(0, cutInsideApkName)))
    }

    private companion object {

        /** The APK asset's line in [FIXTURE], named so the refusal cases edit the fixture by meaning. */
        const val APK_ASSET_LINE =
            """{"id": 2, "name": "calcaion-1.2.0.apk", "browser_download_url": "https://example.invalid/calcaion-1.2.0.apk", "uploader": {"login": "aion-maintainer", "id": 42}, "size": 4567890}"""

        /** A second APK asset's line, for the two-APK refusal. */
        const val SECOND_APK_ASSET_LINE =
            """{"id": 4, "name": "calcaion-1.2.0-alt.apk", "browser_download_url": "https://example.invalid/calcaion-1.2.0-alt.apk", "size": 4567891}"""

        /** The sidecar asset's line in [FIXTURE]. */
        const val SHA256_ASSET_LINE =
            """{"id": 3, "name": "calcaion-1.2.0.apk.sha256", "browser_download_url": "https://example.invalid/calcaion-1.2.0.apk.sha256", "size": 64}"""

        /**
         * A trimmed but real-shaped GitHub latest-release payload.
         *
         * **Trimmed to the fields this parser reads plus the noise it must skip** — a `url`, an
         * `id`, flags — because a fixture containing only the four read fields would pass a parser
         * that assumed they were the only fields present. The `body` carries one of every escape
         * kind the parser promises to decode (`\"`, `\n`, `\\`, `\uXXXX`), the assets are
         * ordered unrelated-first so "the first asset" cannot accidentally be the right answer,
         * and the APK asset carries the nested `uploader` object a real asset has, so a segmenter
         * that ended the asset at the nested close would lose its `size` and fail the happy path.
         */
        val FIXTURE = """
            {
              "url": "https://api.github.invalid/repos/AION-Industries/calcaion/releases/1",
              "id": 1,
              "tag_name": "v1.2.0",
              "name": "calcaion 1.2.0",
              "draft": false,
              "body": "Fixed \"crash\" on start.\nSecond line \\ done \u2014 caf\u00e9.",
              "assets": [
                {"id": 0, "name": "checksums.txt", "browser_download_url": "https://example.invalid/checksums.txt", "size": 123},
                $APK_ASSET_LINE,
                $SHA256_ASSET_LINE
              ]
            }
        """.trimIndent()
    }
}
