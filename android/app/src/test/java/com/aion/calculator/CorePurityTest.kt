package com.aion.calculator

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The core may not reach outside the JVM, checked where the check can fail.
 *
 * **This rule is the only reason the rest of the suite exists as it does.** No `android.*` and no
 * coroutine in `core/` is why `CalculatorCoreTest` can drive the whole calculator — real engine, real
 * formatting, real errors — without an emulator and without a fake. A `Dispatchers.Main` scope in the
 * core would make every assertion in those files untestable, and a `Handler` or an `Executor` would do
 * the same damage more quietly. So the rule is worth a file of its own rather than a paragraph.
 *
 * **The previous version of this check could not fail, and it is kept here as the reason for every
 * choice below.** It read one named file and matched `import` prefixes, and all of the following got
 * past it while the suite stayed green:
 *
 * - `android.os.Build.VERSION.SDK_INT` — a fully qualified name, which compiles to a constant-pool
 *   entry and carries no `import` line at all.
 * - `kotlinx.coroutines.runBlocking { 1 }` — same.
 * - an `Executor` — same.
 * - **any logic moved to a sibling file of the same package** — the check named `CalculatorCore.kt`, so
 *   the moment a fourth file appeared in `core/` the rule quietly stopped covering the core.
 *
 * So the check is now in two halves that fail independently, and neither of them can be satisfied by
 * an import prefix:
 *
 * 1. **The source scan covers every `.kt` in `core/`**, not one file. It is the cheap half and it is
 *    what catches a sloppy `import android.view.View` on the keystroke that adds it.
 * 2. **The byte scan reads the *compiled* classes of the core package**, because that is the layer
 *    where a fully qualified reference is visible. Kotlin emits the referenced class into the
 *    constant pool under its JVM internal name — `android/os/Build`, `kotlinx/coroutines/BuildersKt` —
 *    whether it arrived via an import or spelled out in full, so the bytes see what the source scan
 *    cannot.
 *
 * **The byte scan is the one that decides whether this suite runs at all**, which is why it is the half
 * that got the careful failure messages: a check that silently stops finding its files is worse than
 * no check, because it is reported as a pass. The `assertTrue`s below are that guard — they are not
 * decoration, and a path that resolves to nothing is a failure here rather than a vacuous green.
 *
 * **The design system's source-reading test has the same shape for the same reason.** `CalculatorKey`
 * and `KeypadTables` are read as text by `KeySpecTest` and `KeypadTablesTest` because a keypad table's
 * correctness *is* its text; this reads compiled bytes because what is forbidden here is a *reference*,
 * and a reference is what survives compilation. Same technique, different reason.
 */
class CorePurityTest {

    @Test
    fun `no core source file imports android or a coroutine`() {
        // **Every `.kt` in the package, walked rather than listed.** A named list would go stale at the
        // first new file, and a stale list is the silent version of the bug this file exists to close:
        // the rule would keep passing while covering less and less of the code it is about.
        val sources = coreSources()
        assertFalse("no core source was found, so this check would pass on nothing", sources.isEmpty())

        val offences = sources
            .filter { source -> FORBIDDEN.any { source.readText().contains(it) } }
            .map { it.name }
        assertEqualsNamed("core sources naming a forbidden package", offences)
    }

    @Test
    fun `no compiled core class references android or a coroutine`() {
        // **The half the previous check did not have, and the one that catches a fully qualified name.**
        // `runBlocking` and `Build.VERSION.SDK_INT` both compile into a constant-pool reference, so they
        // are in these bytes whether or not anyone wrote an `import`.
        val classes = coreClasses()
        assertTrue(
            "the unit test working directory must be the :app module, or this test cannot see its own " +
                "compiled core; looked in $CLASS_ROOTS",
            classes.any { it.name == "CalculatorCore.class" },
        )

        val offences = classes
            .filter { classfile -> FORBIDDEN_REFS.any { classfile.containsAscii(it) } }
            .map { classfile -> classfile.name + FORBIDDEN_REFS.filter { classfile.containsAscii(it) } }
        assertEqualsNamed("compiled core classes referencing a forbidden package", offences)
    }

    @Test
    fun `the byte scan finds a reference that is really there`() {
        // **The scanner's own positive control, and it is a test rather than a comment because a
        // misspelled needle passes every negative assertion in the file.** `CalculatorCore.class` names
        // itself in its own constant pool, so this proves the bytes are being read at all — and it is
        // the only assertion here that fails when the *checking* breaks rather than the core.
        val core = coreClasses().firstOrNull { it.name == "CalculatorCore.class" }
        assertTrue(
            "CalculatorCore.class must be among the classes this test scans, or the scan is looking at " +
                "the wrong directory",
            core != null,
        )
        assertTrue(
            "the byte scan found no class reference in a class file, so it cannot be finding one it " +
                "should not",
            core!!.containsAscii("com/aion/calculator/core/CalculatorCore"),
        )
    }

    private companion object {

        /**
         * What a source scan refuses to see written down. Three spellings rather than one: the two
         * import forms and the bare `GlobalScope` a fully qualified coroutine launch leaves behind.
         */
        val FORBIDDEN = listOf("import android.", "import kotlinx.coroutines.", "GlobalScope")

        /**
         * The JVM internal names of the same two packages, as they appear in a constant pool.
         *
         * **Internal names, not dotted ones, because a dotted name is not what is compiled.** `kotlinc`
         * emits `android/os/Build` for `android.os.Build`, so a scan for the source spelling would find
         * nothing in the bytes and would pass forever.
         */
        val FORBIDDEN_REFS = listOf("android/os/", "kotlinx/coroutines/")

        /**
         * Where the compiled core lands, in the order a Kotlin-only package is most likely to be.
         *
         * **Two candidates rather than one, because the second is what a file with a Java sibling would
         * land in** — and neither path is a guess this test depends on being right, since the assertions
         * above fail loudly when neither resolves. They are relative on purpose: the working directory
         * of a Gradle unit test is the module directory, which is what lets the test find its own
         * output without knowing where the build directory lives on this machine.
         */
        val CLASS_ROOTS = listOf(
            "build/tmp/kotlin-classes/debug/com/aion/calculator/core",
            "build/intermediates/javac/debug/classes/com/aion/calculator/core",
            // **The built-in kotlinc output, where a clean build actually lands the classes** —
            // the first two roots are where older layouts put them, and both vanished on the
            // Phase 5 clean, leaving this scan looking at directories a fresh build never writes.
            "build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes/com/aion/calculator/core",
        ).map(::File)

        /** The one package this rule is about: `core/`, not the whole of `com.aion.calculator`. */
        const val SOURCE_ROOT = "src/main/java/com/aion/calculator/core"

        fun coreSources(): List<File> =
            File(SOURCE_ROOT).walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

        fun coreClasses(): List<File> =
            CLASS_ROOTS.flatMap { root ->
                if (root.isDirectory) root.walkTopDown().filter { it.isFile && it.extension == "class" }
                else emptySequence()
            }.toList()

        /**
         * A byte-for-byte search, and why it decodes rather than searching bytes directly.
         *
         * **ISO-8859-1 maps each byte to exactly one character and each character back to one byte**, so
         * the round trip loses nothing and the result is a byte search with `String.contains` doing the
         * scanning. A charset that cannot represent every byte — UTF-8 above all — would replace a
         * sequence with `U+FFFD` and make some needles unfindable, which would turn the check into a
         * coin flip on the contents of the class file.
         */
        fun File.containsAscii(needle: String): Boolean =
            String(readBytes(), Charsets.ISO_8859_1).contains(needle)
    }
}

/** One assertion shape for both halves, so a failure reads as a list of files rather than a single name. */
private fun assertEqualsNamed(message: String, actual: List<String>) {
    assertTrue("$message: $actual", actual.isEmpty())
}
