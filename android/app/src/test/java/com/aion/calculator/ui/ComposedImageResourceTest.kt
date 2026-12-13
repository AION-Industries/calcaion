package com.aion.calculator.ui

import java.io.File
import java.nio.file.Files
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Every image a composable draws by resource id names a resource Compose can actually load.
 *
 * ## The crash this exists for, in one paragraph
 *
 * **`AppWordmark` called `painterResource(R.mipmap.ic_launcher)` and the process died on the first
 * composed frame.** That id is not a raster on any device this app supports: `minSdk = 26`, so
 * `mipmap-anydpi-v26/ic_launcher.xml` is the winning config everywhere, its root tag is
 * `<adaptive-icon>`, and `PainterResources.android.kt` branches on the file extension — every `.xml`
 * goes to `loadVectorResource`, which throws `IllegalArgumentException` for a root tag that is not
 * `<vector>`. Its own KDoc says API-based xml Drawables are not supported here, and an
 * `<adaptive-icon>` is exactly that.
 *
 * ## Why this is a test and not a fix, which is the point
 *
 * **The suite was looking the other way.** `TextFaceWiringTest` — added by the very commit that shipped
 * the crash — walks every `Text(` in this module and found two real defects on its first run.
 * `AppWordmark`'s fault is an `Image`, not a `Text`, so a walk of `Text(` cannot see it. **This is the
 * fifth recorded instance in this project of a check that passed for the wrong reason, and the variant
 * here is the sharpest one: the guard that was added by the breaking commit walked every site except
 * the breaking one.** So the guard is this file, and it walks the other kind of site.
 *
 * ## What this is not, stated because "it greps the source" is the obvious objection
 *
 * **This is not a grep for the string `painterResource`.** A grep cannot see which resource a call
 * resolves to, **and that resolution is the entire defect**: the source reads `R.mipmap.ic_launcher`
 * and looks like a picture, which is why the commit that wrote it also wrote a report asserting it was
 * a raster, and why that report contradicted an earlier one in the same file. **So the assertion here
 * is about files, not tokens.** The walk *finds* the call sites; then, for each one, this test resolves
 * the reference the way the build resolves it — every config of the named resource is read off disk
 * under `res/`, and each `.xml` config's root element is **parsed**, not pattern-matched — and the
 * failure it raises names a directory, a file and a root tag. **Give this test a token and no resource
 * table and it asserts nothing; give it the table and drop the tokens and it still finds the defect.**
 *
 * ## Why every config is inspected rather than one resolved winner
 *
 * **Because a winner cannot be named without a device density, and a crash guard that needs a device is
 * not a guard.** `anydpi` outranks every density bucket, so `anydpi-v26` wins everywhere here — but a
 * resource carrying only `-hdpi`/`-xhdpi`/`-xxxhdpi` configs has a different winner on every phone,
 * and which one wins is a fact about hardware no JVM suite can reach. **So the rule is deliberately the
 * stricter one: every config of the resource a composable draws must be directly drawable.** The price
 * is that this is stricter than `aapt2` — a config no device could ever match is still judged — and the
 * direction of that error is the safe one for this defect. The benefit is the larger half: **the check
 * needs no `minSdk`, no density, no `-vN` reasoning and no platform, so it cannot be defeated by
 * editing `build.gradle.kts` or by shipping another bucket.**
 *
 * ## The launcher's own references are the deliberate counter-case, and they are asserted here too
 *
 * **An `<adaptive-icon>` is right for `android:icon` and wrong for `painterResource`, and the second
 * test is what holds the first.** A "fix" that replaced the launcher's adaptive set with a flat PNG
 * would pass the test above, remove the monochrome layer and every themed icon on API 26+, and break the
 * one thing the icon set is for. **So the adaptive XML, the round variant and `<monochrome>` are pinned
 * as present, and the in-app mark is a second resource beside them rather than a replacement for one.**
 *
 * ## What this cannot establish, and it is the larger half of the claim
 *
 * **That the app opens, and that the mark renders.** Both are device facts, and this file holds a
 * precondition that decides a branch in Compose's own source. Nothing here composes anything: `:app`
 * has no `ui-test` and no Robolectric, and `:core:designsystem` has neither.
 */
class ComposedImageResourceTest {

    /**
     * **The crash, as an assertion: nothing a composable draws by id resolves to an xml Compose refuses.**
     *
     * **Compose's own rule and nothing stronger than it.** `PainterResources.android.kt` accepts a
     * fully rasterized image or an `.xml` whose root tag is `vector`; it throws
     * `IllegalArgumentException` for every other xml, and its KDoc names API-based xml Drawables as
     * unsupported. This test asserts that rule over the resolved resource and stops there. **It asserts
     * nothing about which asset is *right*** — not that a PNG looks correct beside a wordmark, not that a
     * particular file should be named — because that is a judgement and this is a crash guard. A test
     * that encoded the choice would be a test that only the author could have written, and the next
     * legitimate redesign of the mark would fail it.
     */
    @Test
    fun `every resource a composable draws by id is one Compose can load`() {
        val sites = drawnResourceSites()
        assertTrue(
            "no site in this module draws a resource by id, so this test would pass without checking " +
                "anything: the tree moved, the walk is wrong, or the sites all moved to a form this " +
                "walk does not name",
            sites.isNotEmpty(),
        )
        val resRoot = File(moduleRoot(), "src/main/res")
        val offenders = ArrayList<String>()
        for ((where, type, name) in sites) {
            val configs = configsOf(resRoot, type, name)
            assertTrue(
                "$where draws R.$type.$name and no res/ directory carries a config of " +
                    "$type/$name, so the reference is either dangling or spelled in a way this resolver " +
                    "does not understand - and either way nothing was checked",
                configs.isNotEmpty(),
            )
            offenders += notDirectlyDrawable(configs).map {
                "$where draws R.$type.$name, and a device resolves $it - which " +
                    "PainterResources sends to loadVectorResource, where a root tag that is not " +
                    "<vector> throws IllegalArgumentException during composition"
            }
        }
        assertEquals(
            "every image a composable draws has to be a raster or a <vector>, because " +
                "painterResource has no other branch and no catch - and the site above is composed on " +
                "the first frame whether or not anything is visible",
            emptyList<String>(),
            offenders,
        )
    }

    /**
     * **The counter-case, held open: the launcher keeps the adaptive set, the round one, and monochrome.**
     *
     * **An `<adaptive-icon>` is the correct resource for `android:icon` and the wrong one for a
     * composable, and nothing in the test above says which is which** — it only says a composable cannot
     * draw one. Without this, the cheapest way to make the crash go away is to flatten the launcher's
     * icon set, which passes the test above and silently drops themed icons on API 26+ along with the
     * monochrome layer that produces them. **So the attributes are pinned to the same ids, each id is
     * resolved through the same table, and each resolved `<adaptive-icon>` must still carry exactly one
     * `<monochrome>` layer.** The in-app mark is a *second* asset in the drawable namespace; these two
     * lines are how that stays "second".
     */
    @Test
    fun `the launcher references still resolve to the adaptive set with its monochrome layer`() {
        val root = moduleRoot()
        val resRoot = File(root, "src/main/res")
        val application = documentOf(File(root, "src/main/AndroidManifest.xml"))
            .getElementsByTagName("application").item(0) as Element
        for ((attribute, expected) in LAUNCHER_ICON_ATTRIBUTES) {
            assertEquals(
                "android:$attribute must keep naming the adaptive mipmap it has always named - this " +
                    "task added a drawable-namespace mark for in-app use and did not move the " +
                    "launcher's own reference",
                "@$expected",
                application.getAttributeNS(ANDROID_NS, attribute),
            )
            val name = expected.substringAfter('/')
            val adaptive = configsOf(resRoot, "mipmap", name)
                .filter { "anydpi" in qualifiersOf(it) && rootTagOf(it) == ADAPTIVE_ICON }
            assertTrue(
                "mipmap/$name has no anydpi <adaptive-icon> config under $resRoot, so the launcher would " +
                    "fall back to a density raster - which is the launcher's one legal use of the very " +
                    "shape the first test forbids a composable from drawing, and losing it here would " +
                    "quietly un-do the launcher's masked icon",
                adaptive.isNotEmpty(),
            )
            assertEquals(
                "mipmap/$name must keep exactly one <monochrome> layer: it is what produces the themed " +
                    "icon on API 33+, and nothing else in this repository would notice its absence",
                1,
                documentOf(adaptive.first()).getElementsByTagName(MONOCHROME).length,
            )
        }
    }

    /**
     * **The detector, proved on fixtures this test writes itself.**
     *
     * **A guard whose failure has never been observed is an assumption about itself.** The first test
     * asserts `emptyList == offenders`, which is a shape that is also satisfied by a walk that finds
     * nothing — and this project has four recorded instances of a check that passed vacuously, one of
     * them a resolver that reported *"no mipmap/mipmap.ic_launcher resource ... so this test would pass
     * without checking anything"* rather than a false green. So the same resolver is pointed at a
     * synthetic resource table built in a temp directory, carrying the crash's exact shape and a
     * `<vector>` beside it, and it must reject the first and accept the second.
     *
     * **Self-contained on purpose: this positive control builds its own fixtures rather than pointing at
     * `res/`**, because a control that asserted something about the real launcher set would fail on a
     * perfectly legitimate icon change and would then be deleted, taking the control with it.
     */
    @Test
    fun `the resolver rejects an adaptive icon and accepts a vector, on fixtures it writes itself`() {
        val fixture = File(Files.createTempDirectory("aion-drawable-guard").toFile(), "res")
        val anydpi = File(fixture, "mipmap-anydpi-v26").apply { mkdirs() }
        File(anydpi, "probe.xml").writeText(ADAPTIVE_FIXTURE)
        File(anydpi, "probe_vector.xml").writeText(VECTOR_FIXTURE)
        File(File(fixture, "mipmap-mdpi").apply { mkdirs() }, "probe.png").createNewFile()
        val crash = configsOf(fixture, "mipmap", "probe")
        assertEquals(
            "both configs of the probe resource must be found, or the rejection below is being decided " +
                "by a walk that never saw the raster",
            2,
            crash.size,
        )
        assertEquals(
            "anydpi outranks every density bucket, so the <adaptive-icon> is the config a device " +
                "resolves and the raster below it is unreachable - and this is exactly the crash, so the " +
                "resolver must reject it",
            listOf("mipmap-anydpi-v26/probe.xml <adaptive-icon>"),
            notDirectlyDrawable(crash),
        )
        assertTrue(
            "a <vector> is what Compose's xml branch does accept, so the resolver must accept it - a " +
                "check that rejected this would be a check nobody could satisfy",
            notDirectlyDrawable(configsOf(fixture, "mipmap", "probe_vector")).isEmpty(),
        )
    }

    /**
     * Every site in this module that turns a resource id into a `Painter`, with the file and line it is on.
     *
     * **Two needles and no more, because the other two forms of image in this module cannot reach this
     * defect.** `painterResource(R…)` is the call this file is about; `painter = R.…` covers a painter
     * bound to an id without that helper and goes through the same extension branch. **`Icon(imageVector
     * = Icons.Filled.Add)` and `Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack)` are excluded on
     * purpose**: an `ImageVector` is an in-memory object built by Kotlin, there is no resource table
     * lookup and no file to mis-resolve. **And `setImageResource(…)` is excluded on purpose for the
     * opposite reason: it is an `ImageView`, not a painter, and an `ImageView` is perfectly entitled to
     * draw an `<adaptive-icon>`.** A guard wide enough to include it would fail on correct code.
     */
    private fun drawnResourceSites(): List<Triple<String, String, String>> {
        val sources = File(moduleRoot(), "src/main/java/com/aion/calculator")
        assertTrue(
            "${sources.path} is not a directory, so no call site could be walked",
            sources.isDirectory,
        )
        val found = ArrayList<Triple<String, String, String>>()
        for (file in sources.walkTopDown().filter { it.isFile && it.extension == "kt" }) {
            val lines = Files.readAllLines(file.toPath())
            lines.forEachIndexed { index, line ->
                if (isComment(line)) return@forEachIndexed
                for (match in DRAW_BY_ID.findAll(line)) {
                    found += Triple("${file.name}:${index + 1}", match.groupValues[1], match.groupValues[2])
                }
            }
        }
        return found
    }

    /**
     * Every config of `type/name` under a resource root — **which is the resolution, and the whole of it.**
     *
     * **Every directory whose name begins with the type, then every file in it named after the entry.**
     * `mipmap-anydpi-v26`, `mipmap-xxhdpi` and a bare `drawable` are all matched by the same two rules,
     * because that is the whole of what a resource directory name is: the type and its qualifiers.
     * **Sorted, so a failure message lists the configs in the same order every run.**
     */
    private fun configsOf(resRoot: File, type: String, name: String): List<File> {
        val found = ArrayList<File>()
        resRoot.listFiles()?.forEach { dir ->
            if (!dir.isDirectory || dir.name.substringBefore('-') != type) return@forEach
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.substringBeforeLast('.', "") == name) found += file
            }
        }
        return found.sortedBy { it.path }
    }

    /**
     * The configs Compose cannot draw, as `dir/file <root tag>` — **the message is the resolution.**
     *
     * **Compose's branch, exactly.** `PainterResources.android.kt` sends a `.xml` to
     * `loadVectorResource` and accepts it only if the root tag is `vector`; everything else that is not a
     * raster is loaded through `BitmapPainter`, so a `.png`, `.jpg` or `.webp` is fine whatever it
     * contains. **A file with an extension this function does not name is left alone on purpose** —
     * that is Compose's own behaviour, and inventing a stricter rule here would fail on an asset the
     * platform can draw.
     */
    private fun notDirectlyDrawable(configs: List<File>): List<String> =
        configs.mapNotNull { config ->
            if (!config.extension.equals("xml", ignoreCase = true)) return@mapNotNull null
            val root = rootTagOf(config)
            if (root == VECTOR) null else "${qualifiersOf(config)}/${config.name} <$root>"
        }

    /**
     * The qualifier directory a config sits in, **which is the half of the message that decides the
     * winner.**
     *
     * **Named rather than read as `parentFile?.name`, because a `null` there would print the word
     * `null` into a crash report.** A config is by construction inside a `res/<type>-<qualifiers>`
     * directory, so a missing parent is a bug in `configsOf` rather than a state to render.
     */
    private fun qualifiersOf(config: File): String =
        checkNotNull(config.parentFile) {
            "$config is not inside a res/<type>-<qualifiers> directory, so it has no qualifier"
        }.name

    /** A config's root element, **parsed rather than pattern-matched.** */
    private fun rootTagOf(file: File): String = documentOf(file).documentElement.tagName

    private fun documentOf(file: File) =
        DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(file)

    /**
     * The `:app` module directory, **located by walking up rather than from `user.dir`.**
     *
     * **Up from both this class's own location and the working directory**, because the working directory
     * is a property of however the tests were launched — Gradle sets it to the module directory today and
     * an IDE sets it to the project root, where `src/main/res` does not exist. **And an
     * `AssertionError` rather than a `null`,** because a guard that could not find the resource table
     * would have nothing to assert about and would look exactly like a green one.
     */
    private fun moduleRoot(): File {
        val starts = listOfNotNull(
            File(System.getProperty("user.dir").orEmpty()).absoluteFile,
            ComposedImageResourceTest::class.java.protectionDomain?.codeSource?.location
                ?.let { File(it.toURI()) }?.takeIf { it.isDirectory },
        )
        return starts.asSequence()
            .flatMap { start -> generateSequence(start) { parent -> parent.parentFile } }
            .firstOrNull {
                File(it, "src/main/res").isDirectory &&
                    File(it, "src/main/AndroidManifest.xml").isFile
            }
            ?: throw AssertionError(
                "no module directory carrying both src/main/res and src/main/AndroidManifest.xml above " +
                    "${starts.joinToString { it.path }}, so there is no resource table to resolve against " +
                    "and this guard would pass by finding nothing",
            )
    }

    /**
     * One comment-opening line, **because this module's prose names the very rules being enforced.**
     *
     * **Both markers and the trailing `//`, for the reason `TextFaceWiringTest` gives** — a walk that kept
     * comments would find `painterResource(R.mipmap.ic_launcher)` quoted in the KDoc of the file it is
     * checking and would then judge a file that is not code.
     */
    private fun isComment(line: String): Boolean {
        val trimmed = line.trimStart()
        return trimmed.startsWith("*") || trimmed.startsWith("//") || trimmed.startsWith("/*") ||
            line.contains("//")
    }

    private companion object {
        /**
         * A call that turns an id into a `Painter`. **The `\b` before `painter` is what keeps
         * `ColorPainter` and `rememberVectorPainter` out**, and the space before `=` is what keeps a
         * named argument `somePainter = ...` out.
         */
        val DRAW_BY_ID = Regex("""\b(?:painterResource\(|painter\s*=)\s*R\.(\w+)\.(\w+)""")

        /** The manifest attribute and the entry it must keep naming, as the launcher icon is spelled. */
        val LAUNCHER_ICON_ATTRIBUTES = listOf(
            "icon" to "mipmap/ic_launcher",
            "roundIcon" to "mipmap/ic_launcher_round",
        )

        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        const val VECTOR = "vector"
        const val ADAPTIVE_ICON = "adaptive-icon"
        const val MONOCHROME = "monochrome"

        /** The crash, verbatim in shape: the root tag Compose refuses, under the qualifier that wins. */
        val ADAPTIVE_FIXTURE =
            """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="$ANDROID_NS">
    <background android:drawable="@mipmap/probe_background" />
    <foreground android:drawable="@mipmap/probe_foreground" />
    <monochrome android:drawable="@mipmap/probe_monochrome" />
</adaptive-icon>
"""

        /** The one xml root tag `loadVectorResource` accepts, so the guard is demonstrably satisfiable. */
        val VECTOR_FIXTURE =
            """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="$ANDROID_NS"
    android:width="48dp"
    android:height="48dp"
    android:viewportWidth="48"
    android:viewportHeight="48">
    <path android:fillColor="#FF000000" android:pathData="M0,0h48v48h-48z" />
</vector>
"""
    }
}
