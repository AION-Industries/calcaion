package com.aion.calculator.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [compareVersions] and [isValidVersion] — the two rulings every "is there an update?" decision
 * in this package is built from.
 *
 * ## Why versions are compared numerically, component by component
 *
 * **String comparison would call `1.9.9` newer than `1.10.0`**, which is the single most likely
 * wrong answer this file exists to prevent: the first double-digit minor component ships, and an
 * app comparing strings would either nag about a downgrade or stay silent about the update. The
 * `v1.10.0 > v1.9.9` case below is that bug, stated as a test.
 *
 * **Missing components are zero, so `1.0` and `1.0.0` are the same version** — asserted in both
 * directions, because a comparison that padded only its left argument would pass one direction
 * and fail the other. And a single leading `v` is tag decoration stripped before comparison, so
 * the `v` on a GitHub tag and the bare `versionName` from the package manager — the two forms
 * [UpdateChecker] actually compares — are one version, not two.
 */
class VersionCompareTest {

    @Test
    fun `missing components are zero, so 1_0 and 1_0_0 are the same version in both directions`() {
        assertEquals(0, compareVersions("1.0", "1.0.0"))
        assertEquals(0, compareVersions("1.0.0", "1.0"))
        assertEquals(0, compareVersions("1.2.0", "1.2.0"))
    }

    @Test
    fun `components compare numerically, so 1_10 is newer than 1_9`() {
        assertTrue(
            "10 > 9 as numbers, where strings would say the opposite",
            compareVersions("v1.10.0", "v1.9.9") > 0,
        )
        assertTrue(compareVersions("v1.9.9", "v1.10.0") < 0)
    }

    @Test
    fun `a later patch component is newer`() {
        assertTrue(compareVersions("2.0.1", "2.0.0") > 0)
        assertTrue(compareVersions("2.0.0", "2.0.1") < 0)
    }

    /**
     * The two spellings [UpdateChecker] meets, proven one version: the tag's `v1.2.0` and the
     * package's bare `1.2.0`.
     *
     * **Only one leading `v` is stripped** — that is the published tag shape — and the equivalence
     * is asserted against the padded form too, so the strip and the padding cannot be traded for
     * each other in a future edit without one of these going red.
     */
    @Test
    fun `one leading v is tag decoration and does not change the version`() {
        assertEquals(0, compareVersions("v1.2.0", "1.2.0"))
        assertEquals(0, compareVersions("v1.2", "1.2.0"))
        assertEquals(0, compareVersions("v1.2.0", "v1.2.0"))
    }

    /**
     * [isValidVersion] is the gate [ReleaseParser] applies to a tag before that tag may become a
     * [ReleaseInfo.version]: non-empty dot-separated all-digit components, nothing else.
     *
     * **The suffix case is the one this feature actually ships into**: a `1.0.0-alpha` tag is a
     * prerelease channel, and admitting it here would let the stable updater offer a prerelease.
     * The empty-component cases (`1..2`, trailing and leading dots) are the spellings a sloppy
     * numeric parse would wave through as zeroes; a version with a hole in it is not a version.
     * Leading zeros are digits and stay legal — `01.002` is unusual, not invalid, and refusing it
     * would be inventing a rule the contract does not state.
     */
    @Test
    fun `validity is non-empty all-digit components and nothing else`() {
        assertTrue(isValidVersion("1"))
        assertTrue(isValidVersion("1.0.0"))
        assertTrue(isValidVersion("01.002"))

        assertFalse("a prerelease suffix is not a numeric dotted version", isValidVersion("1.0.0-alpha"))
        assertFalse("empty is not a version", isValidVersion(""))
        assertFalse("a hole between dots is an empty component", isValidVersion("1..2"))
        assertFalse("a trailing dot leaves an empty final component", isValidVersion("1.2."))
        assertFalse("a leading dot leaves an empty first component", isValidVersion(".1.2"))
        assertFalse("words are not components", isValidVersion("nightly"))
        assertFalse("whitespace is not trimmed into validity", isValidVersion("1.2 "))
    }
}
