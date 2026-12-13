package com.aion.calculator.designsystem

import java.io.File
import java.nio.file.Files

/**
 * Two tests in this module assert things that are only visible in the module's **source text**, and
 * these are the helpers they share.
 *
 * **Shared rather than copied, because `productionSources()` is a definition of where this module's
 * source lives and two definitions of that are two answers to it** — the same objection this project
 * raises about a duplicated `'0'..'9'` range in `KeyInsert.kt`, and the same one `ReducerFixture`
 * answers in `:app`. `AngleStateTest` had both as private members; a second contract needed them, and
 * a second copy would have been a second walk-up-the-tree that could disagree with the first about
 * where the module is.
 *
 * ## What these helpers are for, and what they are not
 *
 * **A source-reading test exists here for exactly one reason: some facts in this module have no
 * runtime observation at all, and pretending otherwise is worse than saying so.** Reading a semantics
 * tree needs a composition; reading what a composable passes to another composable needs a composition;
 * reading where a modifier sits in a chain needs the text. A test that reads the source proves the
 * source says what it says — **it does not prove a device behaves that way**, and no KDoc in this
 * module claims it does.
 *
 * **The alternative is not "no test".** It is a comment, which is read by whoever happens to be there
 * and enforced by nobody. A failing test at least stops the build, and the failure message can say
 * what the module's own contract is. **What it cannot do is stand in for a Compose UI test, and
 * nothing here claims it does** — see `ShiftAnnouncementTest` for the split written out in full.
 */
internal object SourceCode {

    /**
     * Every production source file in this module, located by walking up from the test's own class.
     *
     * **The class file and not `user.dir`, because a working directory is a property of however the
     * tests were launched.** Gradle sets it to the module directory today; an IDE sets it to the
     * project root, from which `src/main/kotlin` does not exist and a search upwards finds nothing. The
     * class file is inside `core/designsystem/build` either way, so four levels up is the module and the
     * answer does not depend on who ran the tests. `user.dir` is tried first because when it is right
     * it is right for the obvious reason.
     *
     * **`AssertionError` rather than an empty list, because an empty result would make every assertion
     * built on it pass vacuously** — a test whose subject it never found is a green test describing
     * nothing, which is the failure mode this file exists to avoid in the first place.
     */
    fun productionSources(): List<File> {
        val workingDirectory = System.getProperty("user.dir").orEmpty()
        val starts = listOfNotNull(File(workingDirectory).absoluteFile, classDirectory())
        val main = starts.asSequence()
            .flatMap { start -> generateSequence(start) { it.parentFile } }
            .map { File(it, "src/main/kotlin") }
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError(
                "no src/main/kotlin above $workingDirectory or " +
                    "${classDirectory()} — contracts in this module are only visible in its source " +
                    "text, and a source tree that has moved should fail here rather than skip them " +
                    "silently",
            )
        return main.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    /** The named production source, or a failure that says what was searched rather than what was absent. */
    fun named(name: String): File = productionSources().firstOrNull { it.name == name }
        ?: throw AssertionError(
            "$name is not among the ${productionSources().size} production sources found, so the " +
                "contract it holds cannot be traced at all",
        )

    /** The directory this test's own class file was loaded from, or `null` if it was not from a file. */
    private fun classDirectory(): File? = SourceCode::class.java.protectionDomain
        ?.codeSource
        ?.location
        ?.let { File(it.toURI()) }
        ?.takeIf { it.isDirectory }

    /**
     * The file's code, with every line that opens a comment dropped.
     *
     * **Read through [Files] rather than `readText`, because this module's source is UTF-8 and
     * `File.readLines` decodes with the platform default.** Every string these tests look for is ASCII,
     * so the match is unaffected — but a file that failed to decode would throw, and a check that fails
     * on the charset is a check somebody will disable.
     *
     * **Comment lines are dropped rather than searched, and that is the point.** Half of this module's
     * prose is em-dashed argument about contracts that *were* open and are now closed — including,
     * before this task, a paragraph saying a gap had no owner. **A grep that did not drop comments
     * would find that paragraph and pass on the strength of it**, so the filter is what makes these
     * assertions about code rather than about the KDoc describing the code.
     */
    fun codeOf(file: File): String = Files.readAllLines(file.toPath())
        .filterNot { line ->
            val trimmed = line.trimStart()
            trimmed.startsWith("*") || trimmed.startsWith("//") || trimmed.startsWith("/*")
        }
        .joinToString("\n")
}
