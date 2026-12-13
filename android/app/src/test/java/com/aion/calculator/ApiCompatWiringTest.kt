package com.aion.calculator

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The `:app` core math must not call the `java.math` members Android only gained at API 33 —
 * read out of the source, because **no JVM suite in this module can execute the difference**.
 *
 * ## Why this file exists, and what found the hole
 *
 * The final-review `:app:lintDebug` run (Task 8 of the public-release plan) reported eight
 * `NewApi` errors: `BigInteger.TWO` (four sites), `BigInteger.sqrt()` (one) and
 * `BigDecimal.sqrt(MathContext)` (three), against `minSdk 26`. On an API 26–32 device each of
 * those lines is a `NoSuchFieldError`/`NoSuchMethodError` the first time it runs — a discrete-log
 * refusal check, a baby-step table build, any standard deviation, any correlation — while the
 * owner's Galaxy A55 (API 34+) and every JVM test on JDK 21 sail through, because the host JDK
 * has had all three members since Java 9. **86482ths of "green" could not see it; lint did.**
 *
 * So the claim is needled like `ScreenWiringTest`'s: the four production files' *code* (comment
 * lines dropped, so the KDoc explaining this very rule cannot satisfy it) contains neither
 * `BigInteger.TWO` nor a `.sqrt(` call, and instead routes through the replacements in
 * `core/ExactSqrt.kt` — `BigInteger.valueOf(2)`, `sqrtFloor()` and `sqrtRounded(...)`. Deleting
 * a replacement back to the platform member turns this red while every behaviour test stays
 * green on the host JDK, which is exactly the hole it closes.
 */
class ApiCompatWiringTest {

    /** The four files lint named, relative to the `:app` production sources. */
    private val coreFiles = listOf(
        "core/DiscreteCore.kt",
        "core/DiscreteMath.kt",
        "core/StatisticsMath.kt",
        "core/ProbabilityMath.kt",
    )

    @Test
    fun `no app-core source calls the API-33 BigInteger TWO field or a platform sqrt`() {
        for (relativePath in coreFiles) {
            val code = codeOf(relativePath)
            assertFalse(
                "$relativePath must not use BigInteger.TWO — Android gained that field at API 33 " +
                    "and minSdk is 26, so the line is a NoSuchFieldError on API 26–32; use " +
                    "BigInteger.valueOf(2).",
                code.contains("BigInteger.TWO"),
            )
            assertFalse(
                "$relativePath must not call .sqrt( — BigInteger.sqrt() and " +
                    "BigDecimal.sqrt(MathContext) are API 33 on Android; use the ExactSqrt " +
                    "helpers (sqrtFloor / sqrtRounded) instead.",
                code.contains(".sqrt("),
            )
        }
    }

    @Test
    fun `the discrete refusals and root tables route through the replacements`() {
        assertTrue(
            "DiscreteCore must compare against BigInteger.valueOf(2), the pre-API-33 spelling " +
                "of the constant two.",
            codeOf("core/DiscreteCore.kt").contains("valueOf(2)"),
        )
        val discreteMath = codeOf("core/DiscreteMath.kt")
        assertTrue(
            "DiscreteMath's baby-step step must come from sqrtFloor(), the exact integer root.",
            discreteMath.contains("sqrtFloor()"),
        )
        assertTrue(
            "DiscreteMath's modulus floor must compare against BigInteger.valueOf(2).",
            discreteMath.contains("valueOf(2)"),
        )
    }

    @Test
    fun `the standard deviations and correlation route through sqrtRounded`() {
        assertTrue(
            "StatisticsMath must take its roots through sqrtRounded(ENGINE_CONTEXT).",
            codeOf("core/StatisticsMath.kt").contains("sqrtRounded("),
        )
        assertTrue(
            "ProbabilityMath must take its roots through sqrtRounded(ENGINE_CONTEXT).",
            codeOf("core/ProbabilityMath.kt").contains("sqrtRounded("),
        )
        assertTrue(
            "ExactSqrt.kt must define both helpers the call sites route through.",
            codeOf("core/ExactSqrt.kt").contains("fun BigInteger.sqrtFloor()") &&
                codeOf("core/ExactSqrt.kt").contains("fun BigDecimal.sqrtRounded("),
        )
    }

    /**
     * A production source file with comment lines dropped, or a failure that says the tree moved —
     * the `ScreenWiringTest.codeOf` shape, copied because the claim is the same shape: a needle in
     * prose is not a needle in code.
     */
    private fun codeOf(relativePath: String): String {
        val file = File(SOURCE_ROOT, relativePath)
        assertTrue(
            "$relativePath is not at $SOURCE_ROOT, so this file's contracts cannot be traced at all",
            file.isFile,
        )
        return Files.readAllLines(file.toPath())
            .filterNot(::isComment)
            .joinToString("\n")
    }

    /** One comment-opening line, copied from `ScreenWiringTest.isComment`. */
    private fun isComment(line: String): Boolean {
        val trimmed = line.trimStart()
        return trimmed.startsWith("*") || trimmed.startsWith("//") || trimmed.startsWith("/*") ||
            line.contains("//")
    }

    private companion object {

        /** Where `:app`'s production sources live. See [codeOf]. */
        const val SOURCE_ROOT = "src/main/java/com/aion/calculator"
    }
}
