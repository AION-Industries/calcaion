package com.aion.calculator.update

/**
 * Version comparison, and the two rules it rests on: **numeric, not lexicographic**, and
 * **missing components are zero**.
 *
 * ## Why numeric, stated once here
 *
 * **String comparison calls `"1.9.9"` newer than `"1.10.0"`** — the first double-digit component
 * this app ever ships is where a lexicographic compare breaks, and it breaks in the worst
 * direction: silent about a real update, or offering a downgrade as an upgrade. So components are
 * compared as numbers. They are compared as *digit strings* (normalised by stripping leading
 * zeros, then by length, then lexicographically) rather than parsed to `Int`/`Long`, because a
 * version component is a count that never legitimately approaches either limit, and the string
 * compare reaches the same answer with no overflow case to reason about and no exception for a
 * component spelled with more digits than a parser accepts.
 *
 * **Missing components are zero on either side**, so `"1.0"` and `"1.0.0"` are one version. That
 * is not a courtesy: the running app's `versionName` is `"1.0.0"` while a future release may tag
 * `"v1.2"` — padding is the only rule under which those spellings compare sanely, and
 * `VersionCompareTest` asserts it in both directions because padding only the left argument is
 * the obvious broken way to write it.
 *
 * **One leading `v` is stripped before comparing.** GitHub tags carry it (`v1.2.0`); the package
 * manager's `versionName` does not (`1.2.0`). Stripping in the comparison — rather than requiring
 * every caller to pre-strip — is what makes [compareVersions] the one place the two spellings
 * are reconciled. Only one `v` is stripped: `"vv1.2.0"` is not a published tag shape, and
 * stripping repeatedly would bless it by accident.
 *
 * ## What validity means, and why it is stricter than comparison
 *
 * **[isValidVersion] is the gate [ReleaseParser] applies to a tag** before the tag may become a
 * [ReleaseInfo.version]: a non-empty string of dot-separated, all-digit components. It is
 * deliberately stricter than [compareVersions]' tolerance — no `v` prefix (that is tag decoration
 * the caller strips first), no empty component (`"1..2"`, `"1."`), no suffix (`"1.0.0-alpha"` is
 * a prerelease channel, and admitting it here would let the stable updater offer a prerelease).
 * Comparison tolerates the forms it is handed because it runs on values already gated; validity
 * is where the gate is. Keeping the two rules in one file is what stops them drifting apart
 * unnoticed — the parser's tag check and the comparison's component reading are one concept, and
 * a reader should be able to see both halves of it at once.
 *
 * **Leading zeros are valid** (`"01.002"`). They are unusual, not wrong, and a numeric compare
 * reads them as the numbers they spell. Inventing a no-leading-zero rule would refuse a release
 * the contract never said to refuse.
 */

/**
 * Whether [v] — already stripped of any tag `v` — is a numeric dotted version.
 *
 * Non-empty, dot-separated, every component non-empty and all ASCII digits. See the file KDoc
 * for why the `v` is the caller's to strip (the parser does it before calling this).
 */
fun isValidVersion(v: String): Boolean {
    if (v.isEmpty()) return false
    return v.split('.').all { component ->
        component.isNotEmpty() && component.all { it in '0'..'9' }
    }
}

/**
 * Compares two versions component-wise: negative if [a] is older, zero if they are the same
 * version, positive if [a] is newer.
 *
 * One leading `v` is stripped from each side, missing components read as zero, and components
 * compare numerically — see the file KDoc. Components that are not all digits (which a validated
 * version never has) compare as zero rather than throwing, because this function runs inside a
 * check that has already gated its remote input and should not be the place a surprising
 * `versionName` crashes the automatic path.
 */
fun compareVersions(a: String, b: String): Int {
    val left = a.removePrefix("v").split('.')
    val right = b.removePrefix("v").split('.')
    val components = maxOf(left.size, right.size)
    for (index in 0 until components) {
        val comparison = compareComponent(
            left.getOrElse(index) { "0" },
            right.getOrElse(index) { "0" },
        )
        if (comparison != 0) return comparison
    }
    return 0
}

/**
 * Numeric comparison of two single components, without parsing them to a number type.
 *
 * Leading zeros are stripped (an all-zeros component becomes `"0"`), then the longer digit
 * string is the larger number, then lexicographic order decides among equal lengths — which for
 * equal-length digit strings *is* numeric order. A component that is empty or not all digits
 * normalises to `"0"`; see [compareVersions] for why that is a deliberate reading rather than a
 * crash. The result is coerced to `-1/0/1` so callers can rely on the sign alone.
 */
private fun compareComponent(a: String, b: String): Int {
    fun normalise(component: String): String {
        if (component.isEmpty() || !component.all { it in '0'..'9' }) return "0"
        return component.trimStart('0').ifEmpty { "0" }
    }

    val left = normalise(a)
    val right = normalise(b)
    val byLength = left.length.compareTo(right.length)
    val comparison = if (byLength != 0) byLength else left.compareTo(right)
    return comparison.coerceIn(-1, 1)
}
