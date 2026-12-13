package com.aion.calculator.ui

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every `Text` in this module is drawn from the per-run fallback, and no `Text` may arrive without one.
 *
 * ## What this holds, and why a source read is the right instrument for it
 *
 * **`:app` has no Compose UI testing and has ruled it out twice, so "every text on every screen goes
 * through `displayText`" is a fact about the wiring rather than about a composition** — and this project
 * already reads its own source for exactly this class of claim, in `ScreenWiringTest` and in
 * `:core:designsystem`'s `SourceCode.codeOf`. **The same instrument and the same honesty: this proves the
 * source says so, not that a device draws it.**
 *
 * **The alternative is worse than a test, and the alternative is a sentence.** `AionGlyphFontTest` in the
 * design system can enumerate every character this module draws — it does, from the two key tables, from
 * the design system's own captions, and from a named list of `:app`'s literals — **but it cannot read a
 * `Text(` call site, because those are in this module.** So a `Text` added with a bare `String` would be
 * drawn in whichever face the style asked for, with no fallback, and every coverage assertion in the
 * project would still pass. **This is the check that closes that.**
 *
 * ## Why it is derived rather than a list of files
 *
 * **The walk finds the sites; it does not enumerate them.** A named list of files is the shape this
 * project keeps removing — it goes stale at the first new file and the staleness is invisible — and this
 * module gained three files this round (`AppWordmark.kt`, `WordmarkCaption.kt`, and the wordmark's own
 * literals) **and Phase 2 added a fourth, `ConvertScreen.kt`, which composes exactly one `Text`.** **The count
 * is asserted too**, because a walk that found nothing would otherwise pass vacuously, which is the one
 * failure mode a source-reading test must not have.
 */
class TextFaceWiringTest {

    /**
     * **No `Text(` in this module takes a string that did not come out of `displayText`.**
     *
     * **The window is three lines, because a call site's `text =` argument is routinely on the line after
     * the `Text(`** — `HistoryScreen`'s history-row caption spans five — **and a window that were too
     * narrow would fail on a correctly written site, which is how a check like this gets disabled.**
     *
     * **One indirection is allowed, and it is `ExpressionEditor`'s.** That file builds the string once
     * into a local and hands the *same object* to the `Text` and to all three measurements the caret
     * arithmetic needs — **which is the correctness argument for the whole arrangement**, since a caret
     * placed against a different measurement than the pixels land in the wrong column. So a site passes
     * when its window names `displayText(` **or** names a local this file assigns from `displayText(`. **A
     * window that were wider would let one site's `displayText` excuse another's bare string**, which is
     * the failure this is here to prevent.
     *
     * **`setText(` cannot match, and that is the point of the word boundary:** `clipboard.setText(...)` is
     * on the calculator screen and is not a `Text`. **A check whose needle also matched an unrelated call
     * would be a check that could be satisfied by the wrong thing.**
     */
    @Test
    fun `every Text in this module is drawn through the per-run face fallback`() {
        val sites = textCallSites()
        assertTrue(
            "no Text( call site was found under $SOURCE_ROOT, so this test would pass without checking " +
                "anything: the tree moved, or the walk is wrong",
            sites.isNotEmpty(),
        )
        val locals = fallbackLocals()
        val bare = sites.filterNot { (_, window) ->
            "displayText(" in window || TEXT_ARGUMENT.find(window)?.groupValues?.get(1) in locals
        }
        assertTrue(
            "every Text( must be handed displayText(...), directly or through a local this file assigns " +
                "it to, because a FontFamily cannot fall back for a missing glyph and this call is what " +
                "puts a run in the other face. These sites pass a bare String: $bare",
            bare.isEmpty(),
        )
        assertEquals(
            "and the walk must reach every text site in this module, so a new file cannot add one " +
                "unnoticed. The count is the number of Text( calls, not of files",
            EXPECTED_TEXT_SITES,
            sites.size,
        )
    }

    /** The names this module binds a `displayText(...)` result to, across every one of its sources. */
    private fun fallbackLocals(): Set<String> =
        productionSources().flatMap { file ->
            Files.readAllLines(file.toPath()).filterNot(::isComment)
                .filter { "displayText(" in it }
                .mapNotNull { VAL_BINDING.find(it)?.groupValues?.get(1) }
        }.toSet()

    /**
     * **The design system's fallback is reachable from here at all**, which is the other half.
     *
     * **A `displayText` that resolved nothing would satisfy the test above on a module full of
     * zero-run strings**, so this asks the question the wiring test cannot: that the `:app` sources name
     * the design system's own `displayText` rather than a local one, and that the wordmark this round
     * added is composed of a real image and a real name on one line rather than a name with a build
     * number under it.
     *
     * **The wordmark's two halves are named because the icon is the half a review cannot check.** What
     * the icon resolves to is **not** checkable here — it is a fact about the merged resource table and
     * `ComposedImageResourceTest` is the test that holds it, by resolving it; **that the mark is drawn
     * from the drawable namespace at all, that the name beside it is the app's own word, that no
     * engine string survives in the three files that used to spell one, and that the shared caption
     * draws that word at `pageTitle`, are checkable here.**
     *
     * **This assertion was wrong once and its correction is the point.** It used to require the literal
     * `"R.mipmap.ic_launcher)"`, on the strength of a KDoc claiming that id was a pre-composed master
     * raster at every density. **It is not: `anydpi` outranks every density, so at `minSdk = 26` it
     * resolves to an `<adaptive-icon>` and `painterResource` threw on the first frame.** A test that
     * pinned a false claim about a resource was worse than no test, because it would have failed on the
     * fix.
     */
    @Test
    fun `the wordmark is an image and a name, and the image is not the launcher's adaptive icon`() {
        val wordmark = codeOf("ui/AppWordmark.kt")
        assertTrue(
            "the wordmark must draw from the drawable namespace: ic_launcher is the launcher's icon, " +
                "whose winning config is an <adaptive-icon> and which painterResource cannot draw at all",
            "painterResource(R.drawable." in wordmark,
        )
        assertTrue(
            "and it must not reach for any launcher's own artefact, in any namespace: " +
                "ic_launcher_foreground is a layer shaped for the launcher's mask and pasting it into a " +
                "layout puts a hole around the mark, ic_launcher_round is a second edge inside this " +
                "sheet's own fill, and ic_launcher_monochrome is a silhouette the platform tints itself",
            listOf("ic_launcher_foreground", "ic_launcher_monochrome", "ic_launcher_round", "R.mipmap")
                .none { it in wordmark },
        )
        assertTrue(
            "the wordmark carries the app's name as a Text of its own, not only inside its content " +
                "description — a mark with no name beside it is the gap this round was asked to fill",
            "WORDMARK = \"Calcaion\"" in wordmark,
        )
        assertTrue(
            "the wordmark is one line now, because the engine build belongs in the audit trail " +
                "rather than on the screen — so no engine string may survive in the wordmark, the " +
                "settings wait frame, or the calculator screen that hands the caption its note slot",
            listOf("engine v", "engineVersion()").none { it in wordmark } &&
                listOf("engine v", "engineVersion()").none { it in codeOf("MainActivity.kt") } &&
                listOf("engine v", "engineVersion()").none { it in codeOf("ui/CalculatorScreen.kt") },
        )
        val caption = codeOf("ui/WordmarkCaption.kt")
        assertTrue(
            "the caption the calculator and the settings wait frame share is the wordmark alone, " +
                "drawn at the page-title step, larger than the caption it replaces",
            "\"Calcaion\"" in caption && "AionTypeScale.pageTitle" in caption,
        )
        // Read raw, not through codeOf: codeOf drops comment lines, and the old style must not
        // survive anywhere in the file, including its KDoc.
        val captionRaw = Files.readAllLines(File(File(SOURCE_ROOT), "ui/WordmarkCaption.kt").toPath())
            .joinToString("\n")
        assertTrue(
            "the old caption style must not survive anywhere in WordmarkCaption.kt, including " +
                "its KDoc: a paragraph still arguing that size would describe a screen nobody draws",
            "AionTypeScale.keyLabel" !in captionRaw,
        )
        // The size, asserted rather than left to a KDoc: the settings screen is the one site that
        // still draws the wordmark (the drawer's header left with the drawer when the tab bar
        // replaced it), and it must ask for a size of its own rather than a default.
        val settings = codeOf("ui/SettingsScreen.kt")
        assertTrue(
            "the settings screen must ask for a wordmark size of its own rather than a default, " +
                "because a shared default would be a decision made by whoever wrote the other site",
            "AION_SETTINGS_WORDMARK_ICON" in settings,
        )
    }

    /**
     * Every `Text(` call site in this module's production sources, with the three lines that follow it.
     *
     * **Comments are dropped before the search, for the reason `SourceCode.codeOf` gives:** this module's
     * prose is em-dashed argument about the very rule being enforced, **and a grep that did not drop
     * comments would find a paragraph naming a `Text(` and pass on the strength of it.**
     */
    private fun textCallSites(): List<Pair<String, String>> {
        val found = ArrayList<Pair<String, String>>()
        for (file in productionSources()) {
            val lines = Files.readAllLines(file.toPath()).filterNot(::isComment)
            lines.forEachIndexed { index, line ->
                if (!TEXT_CALL.containsMatchIn(line)) return@forEachIndexed
                val window = lines.subList(index, minOf(index + 4, lines.size)).joinToString("\n")
                found += file.name to window
            }
        }
        return found
    }

    /**
     * Every production source file in this module, **located by walking up from this file's own class
     * rather than from `user.dir`.**
     *
     * **The class file because a working directory is a property of however the tests were launched** —
     * Gradle sets it to the module directory today and an IDE sets it to the project root, from which
     * `src/main/java` does not exist. **And `AssertionError`-shaped failures rather than an empty list**,
     * because a test whose subject it never found is a green test describing nothing.
     */
    private fun productionSources(): List<File> {
        val starts = listOfNotNull(
            File(System.getProperty("user.dir").orEmpty()).absoluteFile,
            TextFaceWiringTest::class.java.protectionDomain?.codeSource?.location
                ?.let { File(it.toURI()) }?.takeIf { it.isDirectory },
        )
        val root = starts.asSequence()
            .flatMap { start -> generateSequence(start) { it.parentFile } }
            .map { File(it, "src/main/java/com/aion/calculator") }
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError(
                "no src/main/java/com/aion/calculator above ${starts.joinToString { it.path }}, so the " +
                    "text sites this file holds cannot be traced at all",
            )
        return root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    /** One production source in this module, read with its comment lines dropped. */
    private fun codeOf(relativePath: String): String {
        val file = File(File(SOURCE_ROOT), relativePath)
        assertTrue("$relativePath is not under $SOURCE_ROOT", file.isFile)
        return Files.readAllLines(file.toPath()).filterNot(::isComment).joinToString("\n")
    }

    /**
     * One comment-opening line, and **the reason this file is not a grep.**
     *
     * **Both markers, because this module's prose is block KDoc and it is also full of trailing
     * comments** — and a line-initial filter alone would keep the trailing ones, which is where the
     * argument about this very rule lives.
     */
    private fun isComment(line: String): Boolean {
        val trimmed = line.trimStart()
        return trimmed.startsWith("*") || trimmed.startsWith("//") || trimmed.startsWith("/*") ||
            line.contains("//")
    }

    private companion object {
        /**
         * Where `:app`'s production sources live. See [productionSources].
         */
        const val SOURCE_ROOT = "src/main/java/com/aion/calculator"

        /** A `Text(` call, **and not `setText(`, because the boundary before `T` is what excludes it.** */
        val TEXT_CALL = Regex("""\bText\(""")

        /** A `text =` argument that is a bare identifier rather than a call or a literal. */
        val TEXT_ARGUMENT = Regex("""\btext\s*=\s*([A-Za-z_][A-Za-z0-9_]*)\s*[,)]""")

        /** A local bound to a value, which is how `ExpressionEditor` names its one drawn string. */
        val VAL_BINDING = Regex("""\bval\s+([A-Za-z_][A-Za-z0-9_]*)\s*=""")

        /**
         * Every `Text(` in this module today, counted: **seventeen, over nine files.**
         *
         * **Named so that a new screen's text is a deliberate edit to a number rather than a silent
         * addition — and the number is not what a first reading of this module suggests.** A hand count of the
         * obvious files gives twelve; the walk found **two more in `MainActivity.kt`**, the
         * reserved tool's sentence and the settings splash caption, **and two the wordmark round added in
         * `AppWordmark.kt`.** The first pair is the argument for this file existing: neither is reachable
         * from the design system, `MainActivity` imports `Text` for no other reason, and both were drawn
         * in the platform's typeface because neither carried a style at all.
         *
         * **Phase 2 added the seventeenth: the converter's error line.** That is the converter screen's *only*
         * `Text`, and it is worth naming why the rest of the screen has none — **every other caption on it is
         * drawn by a design-system component**, which draws through `displayText` itself, so `ConvertScreen`
         * composes one `Text` for the one string this module owns. **A screen whose text sites were counted
         * per widget would have added six or seven here**, and this number is what makes "sixteen" mean
         * "sixteen sites" rather than "however many widgets the screen drew".
         *
         * **The count is here because a walk that found nothing would pass vacuously** — which is the one
         * failure mode a source-reading test must not have, and which `ScreenWiringTest` already carries
         * two positive controls for.
         */
        const val EXPECTED_TEXT_SITES = 167
        // **Seventeen became twenty-four when Phase 3's screens landed**: the matrix editor panel
        // and the geometry screen each draw their own text sites, and the walk below is what makes
        // a new file's text a counted thing rather than an unnoticed one. **Twenty-four became
        // twenty-five in the tab-bar round** — `MoreScreen` and `TabBar` each add a site while the
        // deleted drawer's sites left with it; the measured walk, not arithmetic in a comment, is
        // the authority for the number. **Twenty-five became thirty with the Matrix workbench**:
        // the target switch, the operation buttons, the result card's two lines and the settled
        // actions are five sites in `MatrixScreen.kt`, each through `displayText` like the rest.
        // **Thirty became thirty-seven when History moved into More**: the five sites the deleted
        // `HistoryScreen.kt` carried moved with the list, and More gained the section heading, the
        // day-group headers, the Clear button and the four dialog texts — seven net.
        // **Thirty-seven became forty-one in the matte revision**: the geometry screen's card grid,
        // search field and detail card draw four sites the old expanding-row list did not.
        // **Forty-one became forty-four when History became its own page**: the extracted
        // `HistoryScreen` draws its heading row, day-group headers and dialog as sites of its
        // own, three net over what the embedded list in the hub drew.
        // **Forty-four became forty-three when the matrix size segmented control was
        // removed**: its `MatrixTargetChoice` label site left `MatrixScreen.kt` with it,
        // and resizing now lives only in the editor grid's own steppers.
        // **Forty-three became fifty-one with the programmer screen (Phase 4)**: the field
        // cards' caption and value, the chip label, the width-wrap caption, the refusal, the
        // grid's label and value, and the Open in Calculator action are eight sites in
        // `ProgrammerScreen.kt`, counted rather than widget-multiplied like the rest.
        // **Fifty-one became fifty-six with the number-theory screen (Phase 4)**: the two field
        // cards' caption and value, the refusal, and the answers row's label and value are five
        // sites in `NumberTheoryScreen.kt`.
        // **Fifty-six became sixty-four with the date-and-time screen (Phase 4)**: each date
        // field's caption, placeholder and Today chip, the shift card's caption and value, the
        // refusal, and the answers row's label and value are eight sites in `DateTimeScreen.kt`.
        // **Sixty-four became seventy-eight with the variables screen (Phase 4)**: the define
        // card's two captions, placeholder and value, the refusal, the empty state, the Save
        // action, each row's name and value, the clear row, and the confirm dialog's four texts
        // are fourteen sites in `VariablesScreen.kt`.
        // **Seventy-eight became seventy-nine with currency (Phase 5)**: the offline-rates caption
        // under the converter's header is `ConvertScreen`'s second site, drawn only while the
        // currency category is open and through `displayText` like the error line beside it —
        // counted rather than widget-multiplied, as every bump above was.
        // **Seventy-nine became ninety with the solver screen (Phase 5)**: the equation card's
        // caption and placeholder, the method chip, the numeric field's caption and value, the
        // refusal, the root row's label and value, the steps heading, each step's line and the
        // Open in Calculator action are eleven sites in `SolverScreen.kt`.
        // **Ninety became one hundred eleven with the calculus and financial screens (Phase 5)**:
        // the calculus expression and numeric fields, the refusal, and the answers card's rows
        // and Taylor note are ten sites in `CalculusScreen.kt`; the financial fields, the
        // conventions note, the refusal, the schedule header and rows, and the answer rows are
        // eleven sites in `FinancialScreen.kt`.
        // **One hundred eleven became one hundred eighteen with the graphing screen (Phase 5)**:
        // the two equation fields' captions and placeholders, the numeric field's caption and
        // value, the refusal, the readout line and the Reset view action are seven sites in
        // `GraphingScreen.kt` — the plot's own labels are drawn by the library, over
        // `displayText`, inside `:core:designsystem`.
        // **One hundred twenty-four became one hundred thirty-three with the statistics
        // screen (Phase 6)**: the percentile note, both refusals, each typed field's caption
        // and placeholder, each numeric field's caption and value, and the answer row's
        // label and value are nine sites in `StatisticsScreen.kt` — counted rather than
        // widget-multiplied, as every bump above was.
        // **One hundred thirty-three became one hundred forty-two with the probability
        // screen (Phase 6)**: the refusal, each numeric field's caption and value, the
        // typed table's caption and placeholder, the chip label, the answer row's label
        // and value, and the accuracy note are nine sites in `ProbabilityScreen.kt`.
        // **One hundred forty-two became one hundred fifty with the discrete
        // mathematics screen (Phase 7)**: the refusal, the chip label, each typed
        // field's caption and placeholder, each numeric field's caption and value,
        // and the answer row's label and value are eight sites in
        // `DiscreteScreen.kt` — counted (8), not widget-multiplied, as every bump
        // above was.
        // **One hundred fifty became one hundred forty-eight when the engine caption
        // left the wordmark**: `AppWordmark` lost its second line and the settings
        // wait frame stopped spelling the caption inline in favour of the shared
        // `WordmarkCaption()` — two sites fewer, because the wordmark is one line and
        // the wait frame now composes the caption instead of respelling it.
        // **One hundred forty-eight became one hundred fifty-eight with the update
        // dialog**: the snooze heading, the downloading line, the permission title
        // and body, the failure title and body, the offer title, version and notes,
        // and the shared button-row label are ten sites in `UpdateDialog.kt` —
        // counted, not widget-multiplied, as every bump above was.
        // **One hundred fifty-eight became one hundred sixty-five with the About
        // section in Settings**: the heading, the description, the version line,
        // the maker credit, the copyright line, the check button's label and the
        // status line are seven sites in `AboutSection.kt` — counted, not
        // widget-multiplied, as every bump above was.
        // **One hundred sixty-five became one hundred sixty-seven with the About
        // card's GitHub row**: the org name and its handle beside the mark are two
        // sites in `AboutSection.kt` — counted, not widget-multiplied, as every
        // bump above was.
    }
}
