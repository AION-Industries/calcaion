package com.aion.calculator

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two facts Part C's screens wire up and **no JVM suite in this module can execute**, read out of
 * the source instead.
 *
 * ## Why this file exists, and it is a gap rather than a convenience
 *
 * **`:app` has no Compose UI testing — ruled out twice — so two questions have no runtime answer here:**
 * what list `DrawerSheet` iterates, and what `CalculatorScreen`'s commit collector collects into. **Both
 * were open holes, and the second one was found by the mutation that matters: deleting
 * `CalculatorScreen`'s `LaunchedEffect` collector turned 198 of 198 tests green.** A subscription
 * nothing asserts is not a seam; it is a line.
 *
 * **So the honest split is three pieces, and this file is the third.** [com.aion.calculator.history.recordedBy]
 * is production code and `HistoryCommitTest` drives it end to end with a recording sink;
 * [com.aion.calculator.navigation.visibleTools] is a pure function and `ToolDestinationTest` reads it;
 * **and the two expressions that bind each of them to a real object — `history::record`, and the drawer
 * reading the filtered list — live in composables this suite cannot compose.** This file holds those two,
 * and it is a weaker kind of claim than either of the other two, which is why it is alone in a file
 * rather than folded into either suite.
 *
 * ## What this is not, stated once and plainly
 *
 * **It proves the source says what it says. It does not prove a device draws it.** No test here claims
 * otherwise, and this file's existence is not an argument that Compose UI testing should be revisited —
 * the composition this needs is one call in each of two files, and the cost of the alternative is a
 * dependency this project has declined twice for reasons recorded in the plan. **A comment would have
 * been the alternative, and it is read by whoever happens to be there and enforced by nobody**; a
 * failing test at least stops the build and can say what the contract is.
 *
 * ## Comment lines are dropped, and that is the whole reason this is not a plain grep
 *
 * **Both of these files are more prose than code**, and `CalculatorScreen`'s KDoc spends a section
 * discussing its commit collector by name — including, before this round, a paragraph asserting that the
 * collector's body could not be wrong. **A search that did not drop comments would find that prose and
 * pass on the strength of it**, which is the precise failure `SourceCode.codeOf` in `:core:designsystem`
 * was written to prevent and the reason the filter below is not optional tidying.
 *
 * **And one-keypad Task 6 added a second reason, which is sharper.** `CalculatorScreen.kt` grew a whole
 * section of KDoc explaining the `f(x)` panel's placement, its flag, and why "closes on selection" was
 * read narrowly — **so a grep over that file without the filter would satisfy almost any claim about the
 * panel from the prose alone**, including claims it is careful to say are *not* provable here. The fourth
 * test below is the one that would have been easiest to get wrong for exactly that reason.
 */
class ScreenWiringTest {

    /**
     * **The calculator's commits are handed to the store, and this is the line that says so.**
     *
     * **Two needles on one line rather than one needle in a file**, because either alone is satisfiable
     * by the wrong thing: `recordedBy(` alone is satisfied by a call that collects into nothing, and
     * `history::record` alone by a call that never runs. **Requiring both in the same statement is the
     * narrowest claim that still means "a `=` reaches the database".**
     *
     * **The mutation is the one from the ruling round and it is the whole reason for this file**: delete
     * the `LaunchedEffect` in `CalculatorScreen`, or swap `history::record` for a sink that drops the
     * commit, and this goes red. Before this file existed, both left the suite green — measured, not
     * assumed.
     */
    @Test
    fun `the calculator screen collects its commits into the history store`() {
        val line = codeOf("ui/CalculatorScreen.kt").lineContainingAll("recordedBy(", "history::record")
        assertTrue(
            "CalculatorScreen must collect viewModel.committed through recordedBy(history::record) — a " +
                "commit that is never handed to the store is a `=` the history silently lost, and the " +
                "collector is the only place that can happen. No line in the file says both.",
            line != null,
        )
    }

    /**
     * **The tab bar draws the five tabs, and tab switching pops to the graph start.**
     *
     * **The drawer this test used to read is gone**, replaced by the floating tab bar — so the claim
     * moved with it: the bar iterates [com.aion.calculator.navigation.AppTab.entries] (five places,
     * never the eight-tool inventory), and `MainActivity`'s tab navigation uses the standard
     * `popUpTo` start destination with save/restore state. **The mutation is the same shape as the
     * drawer's**: point the bar at `toolDestinations()` — or drop the `popUpTo` — and every value
     * test could still pass while the switcher showed the roadmap or grew a stack per tap. This is
     * the only assertion that can see which list the composable iterates and how navigation pops.
     */
    @Test
    fun `the tab bar draws five tabs rather than all eight tools, and switching pops to the start`() {
        val code = codeOf("ui/TabBar.kt")
        assertTrue(
            "TabBar.kt must iterate AppTab.entries — the five places in the bar, never the eight-tool " +
                "inventory, and this is the only assertion that can see which list the composable iterates.",
            code.lineContainingAll("AppTab.entries.forEach") != null,
        )
        assertTrue(
            "and it must not iterate the tool inventory anywhere: a bar drawn from toolDestinations() " +
                "would show reserved tools the ruling hides from every switcher.",
            code.lineContainingAll("toolDestinations().forEach") == null &&
                code.lineContainingAll("visibleTools().forEach") == null,
        )
        val main = codeOf("MainActivity.kt")
        assertTrue(
            "MainActivity must navigate tabs with popUpTo the start destination — without it, every " +
                "tab tap pushes another copy and system back walks through tabs instead of leaving them.",
            main.lineContainingAll("popUpTo(navController.graph.startDestinationId)") != null,
        )
        assertTrue(
            "and it must not wrap the graph in a drawer any more: ModalNavigationDrawer/DrawerState " +
                "returning would mean two switchers answering \"where does this go\".",
            !main.contains("ModalNavigationDrawer") && !main.contains("DrawerState") &&
                !main.contains("rememberDrawerState"),
        )
    }

    /**
     * **Matte revision: no screen covers the aurora with the full-cover matte sheet, and neither
     * sheet paints a colour of its own.**
     *
     * The accent background must show on every screen now, so the old contract — More and Settings
     * painting `bgMatte` over the whole column — is inverted: neither file may paint that token as
     * a full-cover background again. The second leg stands as it was: neither file constructs a
     * `Color(` of its own, because the design system publishes the colours and `:app` asks for them.
     */
    @Test
    fun `no sheet covers the aurora with the matte token, and neither paints a colour of its own`() {
        for (path in matteSheets) {
            val code = codeOf(path)
            assertTrue(
                "$path must not paint a full-cover bgMatte background — in the matte revision the " +
                    "accent aurora shows behind the content instead of a sheet covering it.",
                code.lineContainingAll(".background(AionTheme.colors.bgMatte)") == null,
            )
            assertTrue(
                "$path must not construct a Color of its own — a sheet that grew its own fill would read " +
                    "as a near-miss of the matte token in both themes and pass every contrast figure in " +
                    "the design system. Publish it on the palette instead.",
                code.lineContainingAll("Color(") == null,
            )
        }
    }

    /**
     * **The drawer is gone, and this is the tombstone for the scrim test that guarded it.**
     *
     * **The test that stood here asserted the drawer's `scrimColor` was the published `bgScrim`
     * token rather than Material's unpublished default.** The redesign deleted the drawer, so the
     * surface that scrim dimmed no longer exists and the assertion has nothing left to guard — a
     * test kept pointing at `ui/Drawer.kt` would fail on a correct build, which is the failure mode
     * this file must not have. **What replaces it is the absence itself**: no `Drawer.kt`, and the
     * `ModalNavigationDrawer`/`DrawerState` wiring asserted absent from `MainActivity` in the tab
     * bar test above. If a drawer ever returns, both assertions go red and somebody has to decide
     * its scrim again — which is the point of a tombstone over a quiet deletion.
     */
    @Test
    fun `the drawer file left with the drawer, rather than lingering as a second switcher`() {
        assertTrue(
            "ui/Drawer.kt must not exist — the floating tab bar replaced it, and a dead drawer file " +
                "would be a second switcher one import away from returning.",
            !File(File(SOURCE_ROOT), "ui/Drawer.kt").isFile,
        )
    }

    /**
     * The `f(x)` panel opens, closes and dispatches, and **none of the three is reachable from a JVM
     * suite** — so they are read out of the source.
     *
     * ## Why this file is the right home and what it cannot do
     *
     * **One-keypad Task 6 is the first build in which `KeyGridPopup` has a caller**, and the component's
     * own KDoc says four mutations of it leave every JVM suite in either module green — the fill, the
     * hairline, the animation, the position and the inset are all rendering claims with no composition to
     * read. **This test deliberately does not cover any of them.** What it covers is the *wiring*: which
     * flag is asked for, which flag closes it, whether back is claimed, and whether a panel key reaches
     * the same dispatch a keypad key does. **Those are four claims about arguments, and `codeOf` can read
     * arguments** — the same weaker kind of claim as the three tests above it, and named as such.
     *
     * **The needles are pairs on one line rather than single names, for the reason the first test in this
     * file gives.** `visible = functionsOpen` alone would be satisfied by a `KeyGridPopup` that nobody can
     * close; `onDismiss` alone by a panel wired to nothing. **Requiring both, plus the shared flag, is
     * the narrowest claim that means "the control and the dismissal reach one another"** — and the shared
     * flag is checked by identity rather than by spelling, so a rename does not turn this red for the
     * wrong reason.
     *
     * **`onKey = onKeyPress` is the assertion worth most and is nearly free.** The panel hands back the
     * `KeySpec` it drew, the app names the `CalculatorKey` behind it, and **the one thing that would
     * make every panel key inert is a second, thinner callback** — a `KeySpec` to nowhere, or a lambda
     * that skipped the lookup. Since Task 6 the panel's keys and the keypad's share one local, so
     * `CalculatorScreen.kt` names one dispatch and one haptic for twenty keys. **A panel that opened and
     * showed fifteen dead keys would satisfy every assertion above this one.**
     *
     * **What this does not prove:** that a person can see any of it. `KeyGridPopup` has no `ui-test` in
     * `:core:designsystem` and `:app` may not add one, so the panel's placement, its scrim's extent and
     * whether it looks where a person expects are device items — and the controller's ruling on Task 6 is
     * that four such items are exactly why it had to be looked at.
     */
    @Test
    fun `the f(x) panel is asked for, closed and dismissed through one flag, and back closes it too`() {
        val code = codeOf("ui/CalculatorScreen.kt")

        assertNotNull(
            "CalculatorScreen must compose KeyGridPopup at all — the component had no caller from Task 5 " +
                "to Task 6, and '16 scientific keys are on no screen' is a gap only a caller can close.",
            code.lineContainingAll("KeyGridPopup("),
        )
        assertNotNull(
            "and its visible must be the flag the screen holds, or the panel is drawn and never asked " +
                "for. One needle rather than two on a line, because the call's arguments are on separate " +
                "lines and a pair-on-one-line assertion could not be satisfied by correct code.",
            code.lineContainingAll("visible = functionsOpen"),
        )
        assertNotNull(
            "and onDismiss must reach the same flag. A panel with no dismissal is a control that opens " +
                "and cannot be closed, which is the 'reads as broken' defect with a chevron on it. It is " +
                "the layout's parameter rather than the panel's, because the layout owns the only node a " +
                "dismissal can be pressed on without also taking every press aimed at a key underneath it.",
            code.lineContainingAll("onDismiss = { functionsOpen = false }"),
        )
        assertNotNull(
            "and Ruling 3's third closure must be wired: back while the panel is up closes it and " +
                "otherwise falls through to the nav graph. Without this the system back button leaves " +
                "the calculator with the panel still drawn over the keypad.",
            code.lineContainingAll("BackHandler(enabled = functionsOpen) { functionsOpen = false }"),
        )
        assertNotNull(
            "and the f(x) control itself must reach the flag, or the panel can only be opened by something " +
                "that does not exist. It toggles rather than only opening because the scrim covers the " +
                "keypad and not the display, so a second press is reachable.",
            // **The redesign shrank this line back**: the matrix panel left the calculator for its
            // own tab, so the mutual exclusion it carried left with it and the toggle is the plain
            // one-line flip it was before Phase 3.
            code.lineContainingAll(
                "onToggleFunctions = { functionsOpen = !functionsOpen },",
            ),
        )
        // **The panel's keys reach the one dispatch and close the panel on the same line, and the
        // keypad's reach that same dispatch.** One line rather than three in the screen, because a
        // lambda split across three could not be asserted by a pair-of-needles-on-one-line check, and
        // this file has no other way to see a composable's arguments. **The count that replaced the
        // old "two call sites" assertion is the lookup rather than the call site**, because the lookup
        // is the thing that has to be single: two call sites of one local is one dispatch, and two
        // lookups is two dispatches that can disagree about what a key means.
        assertNotNull(
            "the panel's keys must reach the same dispatch the keypad's uses and close the panel in the " +
                "same statement: two callbacks would be two paths, and Ruling 3's 'closes on selection' " +
                "would be satisfied by nothing at all",
            code.lineContainingAll("onKeyPress(spec)", "functionsOpen = false"),
        )
        assertNotNull(
            "and the keypad's keys must still reach that one dispatch",
            code.lineContainingAll("onKey = onKeyPress"),
        )
        assertEquals(
            "the screen names the key behind a drawn spec exactly once, so there is one lookup and one " +
                "haptic for all twenty keys. A panel that opened and showed fifteen keys which tinted " +
                "and computed nothing would satisfy every assertion above this one.",
            1,
            Regex("""keys\[spec\] \?: error\(""").findAll(code).count(),
        )
        assertNotNull(
            "and the panel must be offered the keypad's own box through the layout's overlay slot — " +
                "KeyGridPopup fills whatever box it is given, so 'over the keypad' is a box rather than " +
                "an offset, and the design system's own KDoc leaves exactly this to the caller.",
            code.lineContainingAll("keypadOverlay = {"),
        )
        assertEquals(
            "and the overlay slot is composed exactly once, so there is one panel on the screen rather " +
                "than a second one behind a gate",
            1,
            Regex("""KeyGridPopup\(""").findAll(code).count(),
        )
    }

    /**
     * **The expression line composes no text field at all, and edit mode has a way out.**
     *
     * **A person reported that tapping the display raised the phone keyboard, twice: once as a first-tap
     * keyboard and once, after round 1, as a keyboard on the second tap.** The requirement they stated
     * is absolute — the display must never request the IME, at any tap count — and round 1 answered it
     * with a *gesture* rather than with an absence. **This test now holds the absence itself: there is no
     * text field in `ExpressionEditor`, so there is nothing in the composition that could ask for one.**
     *
     * ## Why a negative assertion over a list of spellings, and why the list is long
     *
     * **The fix *is* an absence, so a single absence is not enough to say it.** A `BasicTextField` can be
     * composed here under several names and a focus request under several more, and any one of them
     * reintroduces the keyboard with every other assertion in this file green. **The names are listed
     * rather than searched for as a pattern**, because `TextFieldValue` is what the model used to carry
     * and a regex for `TextField` would miss a field composed through a type alias or a helper.
     *
     * **The caret is asserted to be drawn from the model's own cursor rather than from focus**, which is
     * the half of the requirement that a "no focus request" test could never see. `CoreTextField.kt:614`
     * and `TextFieldCursor.kt:53` both gate the platform caret on `state.hasFocus`, so a field can only
     * show a caret by holding focus — **which is the whole reason there is no field here.**
     *
     * **The caret's assertions span two files, and that is where the claim moved rather than where the
     * claim changed.** The clamp out of the model and the guard against an empty line live in
     * `ExpressionCaret.kt` because that is the function a JVM test can reach — `:app` has no Compose UI
     * testing, so an inline `getBoundingBox` was untestable and threw on the first tap of every launch.
     * **What is asserted is the same claim in three parts** — the editor passes the model's cursor, the
     * function clamps it to the model's text length, and the function decides the empty line
     * arithmetically ahead of the measurement rather than catching the exception after it.
     *
     * **Both files are named rather than one**, because any of these could have been written on either
     * side of the call and each is a place the next reader would put it back.
     *
     * **The two escapes are asserted with it.** `ImeAction.Done` went with the field, so back is now the
     * way out of edit mode: one handler, and a mode nobody can leave is a trap.
     *
     * **What this does not prove:** that a device shows no keyboard. It proves no text field is composed,
     * which is a stronger and different claim — **no field, no input session, and therefore no
     * `InputMethodManager.startInput`, which is the only thing that puts the keyboard up.**
     */
    @Test
    fun `the expression line composes no text field, and edit mode has a way out`() {
        for (path in listOf("ui/CalculatorScreen.kt", "ui/ExpressionEditor.kt")) {
            val code = codeOf(path)
            for (spelling in listOf(
                "BasicTextField",
                "TextFieldValue",
                "TextFieldState",
                "BasicSecureTextField",
                "OutlinedTextField",
                "requestFocus",
                "FocusRequester",
                "SoftwareKeyboardController",
                "LocalSoftwareKeyboardController",
                "LocalTextInputService",
                "KeyboardOptions",
                "ImeAction",
            )) {
                assertTrue(
                    "$path still mentions '$spelling'. A text field is what raises the IME - it starts " +
                        "an input session the moment it takes focus - and a focus request is the other " +
                        "way to get one, so either of these is the defect a person reported against " +
                        "tapping the display.",
                    !code.contains(spelling),
                )
            }
        }
        val editor = codeOf("ui/ExpressionEditor.kt")
        val caret = codeOf("ui/ExpressionCaret.kt")
        assertNotNull(
            "and the editor must hand its own cursor to the placement function, because a field can " +
                "only show the platform caret while it holds focus, and holding focus is what raises the " +
                "IME - so the caret has to be a drawn box placed from the model",
            editor.lineContainingAll("cursor = cursor,"),
        )
        assertNotNull(
            "and the caret's offset has to come from the model's text length rather than from focus or " +
                "from whatever the platform offers, which is what ExpressionCaret clamps it to",
            caret.lineContainingAll("measureCursorRightPx(cursor.coerceIn(0, textLength))"),
        )
        assertNotNull(
            "and that same function must decide the empty line arithmetically, ahead of the call rather " +
                "than around it: getCursorRect's range includes the text length but an empty line has no " +
                "character to place a caret in, and getBoundingBox's range excluded the length, so the " +
                "first tap on a fresh line used to throw",
            caret.lineContainingAll("if (textLength == 0) 0f else"),
        )
        assertNotNull(
            "and a tap on the display must place it, so the display stays a control rather than a label",
            editor.lineContainingAll("getOffsetForPosition(position)"),
        )
        assertNotNull(
            "and it must still be focusable, because a display that cannot be reached by a screen reader " +
                "is not tappable in the sense the report asked for",
            editor.lineContainingAll(".focusable()"),
        )
        assertNotNull(
            "and it must keep the design system's own 48dp token rather than a local number: " +
                "CalculatorDisplay derives the panel's height floor from the line this replaces, so a " +
                "divergent copy makes the panel jump on the tap that opens the editor",
            editor.lineContainingAll("AION_EXPRESSION_TOUCH_TARGET"),
        )
        assertEquals(
            "and the token appears exactly twice in code - the import and the line's own floor. A third " +
                "use is either a second control borrowing a number that is not about it (the caret fills " +
                "its height instead) or a second place a local 48 could have been written, and a single " +
                "one is an import with nothing using it.",
            2,
            Regex("""AION_EXPRESSION_TOUCH_TARGET""").findAll(editor).count(),
        )
        assertTrue(
            "and the caret must not fill the editor's height: inside a BoxWithConstraints a "
                + "fillMaxHeight caret is measured against the panel's incoming constraints, so its "
                + "own height is what grew the panel over the keypad on the tap that opened edit mode "
                + "- the reported expansion. The caret is as tall as the line it sits in and no taller",
            !editor.contains(".fillMaxHeight()"),
        )
        assertNotNull(
            "and that height must come from the measured text, because the layout beside it is the "
                + "one measurement already made for the caret's own column",
            editor.lineContainingAll(".height(", "layout.size.height"),
        )
        assertNotNull(
            "and back must leave edit mode: the field's own onDone left with the keyboard, so this " +
                "handler is the only exit edit mode has",
            codeOf("ui/CalculatorScreen.kt")
                .lineContainingAll("BackHandler(enabled = editing) { editing = false }"),
        )
    }

    /**
     * The screens that must sit directly on the accent aurora in the matte revision — **no
     * full-cover `bgMatte` sheet over it**. A list rather than two hand-written assertions, so a
     * screen that grows a covering sheet is added by adding a line here and nothing else.
     */
    private val matteSheets = listOf("ui/MoreScreen.kt", "ui/SettingsScreen.kt")

    /**
     * **Every screen draws on the accent aurora now, the converter included.**
     *
     * **Matte revision:** the user asked for the accent colour to show in the background of the
     * whole app, so the converter's old exemption — flat fills over a plain base while the other
     * screens kept their aurora — is gone. The converter now composes `AuroraBackground` exactly
     * like Settings, More and Geometry, and the failure this test guards against has flipped:
     * deleting the wrapper from any one screen would quietly take that screen off the accent
     * background, and no other test in either module would notice.
     *
     * **Both halves are asserted and the second is the one that stops the drift going the other way.** A
     * test that only checked the converter would pass in a world where the aurora had been deleted
     * everywhere, which is a different decision this project has explicitly not made: the user is coming
     * back to the calculator, and removing its aurora now would be restyling three screens nobody asked to
     * change. **So each of the three must still compose one, and the list is named rather than walked
     * because it is three files and a walk would have to know where each screen gets its aurora from** —
     * **which is not this module's uniform shape.** The calculator's is inside the design system's
     * `CalculatorLayoutSample`, `:app`'s two are in `SettingsScreen` and `HistoryScreen` themselves, and
     * `MainActivity` composes two more for the reserved-tool screen and the settings splash. **Naming the
     * three is honest about that; asserting a rule this module does not have would not be.**
     *
     * **This is a source read and it is the same weaker kind of claim as the other four in this file: the
     * source says so, a device is not shown to obey it.** Nothing here says the converter *looks* flat.
     *
     * **The mutations:** delete the aurora wrapper from the converter or from `SettingsScreen`,
     * and this goes red.
     */
    @Test
    fun `every screen draws on the accent aurora, the converter included`() {
        assertTrue(
            "ui/ConvertScreen.kt must compose AuroraBackground — in the matte revision the accent " +
                "colour shows in the background of every screen, the converter included, over plain " +
                "matte surfaces rather than glass.",
            "AuroraBackground" in codeOf("ui/ConvertScreen.kt"),
        )
        for (path in listOf("ui/SettingsScreen.kt", "ui/MoreScreen.kt", "ui/HistoryScreen.kt", "ui/GeometryScreen.kt", "MainActivity.kt")) {
            assertTrue(
                "$path must still compose AuroraBackground — deleting the aurora from any screen " +
                    "would take it off the accent background the matte revision puts everywhere.",
                "AuroraBackground" in codeOf(path),
            )
        }
    }

    /**
     * A production source file in this module, **or a failure that says the tree moved.**
     *
     * **Relative to the working directory and not to the class file**, matching `CorePurityTest`'s
     * `SOURCE_ROOT` rather than `:core:designsystem`'s walk-up: a Gradle unit test runs with the module
     * directory as its working directory, and `:app` has already decided that one definition of where its
     * sources live is enough. **Two definitions of that path would be two answers to it**, which is the
     * objection both of those files make.
     *
     * **`AssertionError` rather than an empty list, because an empty result would make every assertion
     * built on this pass vacuously** — a test whose subject it never found is a green test describing
     * nothing, which is the failure this whole file is about.
     */
    private fun codeOf(relativePath: String): String {
        val root = File(SOURCE_ROOT)
        val file = File(root, relativePath)
        assertTrue(
            "$relativePath is not at $root, so the contracts this file holds cannot be traced at all",
            file.isFile,
        )
        // **Read through [Files] rather than `readLines`, because `:app`'s sources are UTF-8 and
        // `File.readLines` decodes with the platform default.** Every needle here is ASCII so the match
        // is unaffected, but a file that failed to decode would throw, and a check that fails on the
        // charset is a check somebody will disable.
        return Files.readAllLines(file.toPath())
            .filterNot(::isComment)
            .joinToString("\n")
    }

    /**
     * One comment-opening line, and **the reason this file is not a grep.**
     *
     * **Both markers, because this module's prose is block KDoc and it is also full of trailing
     * comments** — and a line-initial filter alone would keep the trailing ones, which is where
     * `CalculatorScreen`'s discussion of its own collector lives.
     */
    private fun isComment(line: String): Boolean {
        val trimmed = line.trimStart()
        return trimmed.startsWith("*") || trimmed.startsWith("//") || trimmed.startsWith("/*") ||
            line.contains("//")
    }

    /** The one line carrying every needle, or `null` if no single line carries them all. */
    private fun String.lineContainingAll(vararg needles: String): String? =
        lines().firstOrNull { line -> needles.all(line::contains) }

    private companion object {

        /** Where `:app`'s production sources live. See [codeOf]. */
        const val SOURCE_ROOT = "src/main/java/com/aion/calculator"
    }

    /**
     * The redesign's matrix ruling, read the same way the f(x) panel's wiring is — needles off
     * single lines, because this file has no other way to see a composable's arguments.
     *
     * **Phase 3, batch 5 wired a `[ ]` panel over the calculator keypad; the redesign removed it
     * whole.** Matrix is its own tab now, so the assertions invert: the calculator must carry no
     * matrix panel, no `[ ]` flag and no cell routing — a leftover toggle over a deleted panel
     * would be the dead button §4.8 names — and the workbench must compose its grid, evaluate
     * through the one pure evaluator, record settled results under `CalculatorMode.MATRIX`, route
     * its keypad by spec, and hand its expression back to a calculator that applies it once
     * through `ReplaceExpression`. **The tombstone is asserted rather than the panel**: this test
     * exists so the removal cannot quietly half-happen.
     */
    @Test
    fun `the matrix workbench lives in its own tab and the calculator carries no matrix panel`() {
        val calculator = codeOf("ui/CalculatorScreen.kt")
        val activity = codeOf("MainActivity.kt")
        val workbench = codeOf("ui/MatrixScreen.kt")

        assertEquals(
            "the calculator must not compose the matrix editor any more — Matrix is its own tab, " +
                "and a panel left over the keypad would be a second answer to where matrices live",
            0,
            calculator.split("MatrixEditorPanel(").size - 1,
        )
        assertEquals(
            "and no matrix flag may survive it, or a control could open a panel that no longer exists",
            0,
            calculator.split("matrixOpen").size - 1,
        )
        assertNotNull(
            "the MATRIX route must land on the workbench, not on the reserved screen that " +
                "announced it — a live tab over a 'not yet' sentence is the reads-as-broken defect",
            activity.lineContainingAll("Tool.MATRIX -> MatrixScreen("),
        )
        assertNotNull(
            "the workbench must draw the extracted grid — its own cells, steppers and focus edge",
            workbench.lineContainingAll("MatrixEditorGrid("),
        )
        assertNotNull(
            "an operation press must evaluate through the one pure evaluator, never a second " +
                "expression path of the screen's own",
            workbench.lineContainingAll("evaluateMatrixOperation("),
        )
        assertNotNull(
            "a settled operation must record under CalculatorMode.MATRIX — the value's writer, " +
                "without which the caption branch would be the CONVERT shape it was refused for",
            workbench.lineContainingAll("CalculatorMode.MATRIX"),
        )
        assertNotNull(
            "the keypad must dispatch by spec identity through matrixCellActionFor, the same " +
                "positional arrangement the converter and geometry keypads use",
            workbench.lineContainingAll("matrixCellActionFor(spec)"),
        )
        assertNotNull(
            "Open in Calculator must reach the calculator as one ReplaceExpression — the one " +
                "action a handed-over line may take, applied once and then consumed",
            calculator.lineContainingAll(
                "CalculatorAction.ReplaceExpression(pendingExpression, pendingExpression.length)",
            ),
        )
        assertNotNull(
            "and the shell must hold the pending value above the graph, because the calculator " +
                "is the start destination and its retained ViewModel's factory never re-runs",
            activity.lineContainingAll("pendingCalculatorExpression"),
        )
    }

    /**
     * Phase 3, batch 6: the geometry screen's two sentences, read the same weaker way.
     *
     * **The ellipse's approximation label must reach the screen.** The core carries it in
     * `GeometryAnswer.approximates` because spec §9 row 8 requires the perimeter to be *labelled*
     * an approximation; a screen that never reads the field ships Ramanujan's formula dressed as
     * an exact answer, and every core test stays green while it does.
     *
     * **And the refusal is drawn in one place.** The same sentence painted at the foot of the
     * screen and again inside the selected row is two answers to one question on one screen.
     */
    @Test
    fun `the geometry screen draws the approximation sentence and the refusal in one place only`() {
        val code = codeOf("ui/GeometryScreen.kt")
        assertNotNull(
            "GeometryScreen must draw answers.approximates — the ellipse row carries the sentence " +
                "that its perimeter is Ramanujan's approximation (spec §9 row 8), and a core that " +
                "returns it into a screen that never reads it is a label nobody sees",
            code.lineContainingAll("answers.approximates"),
        )
        assertEquals(
            "the refusal must be drawn in one place only: a second `answers.refusal != null` " +
                "block paints the same sentence twice on one screen",
            1,
            code.split("answers.refusal !=").size - 1,
        )
    }

    /**
     * Task 5 of the iOS redesign: the tab bar leaves while a numeric sheet is up.
     *
     * **The bar's `visible` parameter is Task 2's seam, and this is the batch that
     * consumes it.** A bar floating beside Convert's or Geometry's keypad sheet is a
     * second answer to "what can I press right now", so the shell holds one boolean
     * above the graph and both sheet-owning screens report into it: Convert from its
     * `keypadOpen` flag, Geometry from its focused input — the same two facts that
     * already drive their sheets' `visible` arguments, so the bar cannot disagree
     * with the sheet it is hiding beside. The category and unit picker sheets do not
     * hide the bar: they are lists, not keyboards, and the plan's rule names the
     * numeric sheet only.
     */
    @Test
    fun `the tab bar hides while a numeric keypad sheet is open`() {
        val activity = codeOf("MainActivity.kt")
        val convert = codeOf("ui/ConvertScreen.kt")
        val geometry = codeOf("ui/GeometryScreen.kt")

        assertNotNull(
            "the shell must feed the bar's visibility from the sheet state it holds above " +
                "the graph — a bar that could not hide would sit beside a modal sheet",
            activity.lineContainingAll("visible = !numericSheetOpen"),
        )
        assertNotNull(
            "and both sheet screens must report into that state through the one named " +
                "callback, so neither screen invents its own way of asking for the bar",
            activity.lineContainingAll("onNumericSheetVisibilityChanged = { numericSheetOpen = it }"),
        )
        assertNotNull(
            "Convert reports from the flag that already drives its keypad sheet — a second " +
                "flag beside it would be two answers to whether the sheet is up",
            convert.lineContainingAll("onNumericSheetVisibilityChanged(keypadOpen)"),
        )
        assertNotNull(
            "Geometry reports from its focused input, the fact that already drives its " +
                "sheet — for the same reason, stated in its own file",
            geometry.lineContainingAll("onNumericSheetVisibilityChanged(state.focused != null)"),
        )
        val matrix = codeOf("ui/MatrixScreen.kt")
        assertNotNull(
            "Matrix reports from its keypad-sheet flag, the fact that already drives its " +
                "sheet — the same arrangement as Convert, stated in its own file",
            matrix.lineContainingAll("onNumericSheetVisibilityChanged(keypadOpen)"),
        )
    }

    /**
     * Task 6 of the iOS redesign: History inside More, and the wordmark on the duo's brand gradient.
     *
     * **The standalone history screen is gone.** History is the grouped list on the More hub —
     * merged through the one pure `mergeHistory`, grouped through `groupHistoryByDay`, and cleared
     * through the store's one transactional `clearHistory` behind a confirm dialog. The calculator's
     * HISTORY button opens the More tab rather than a route of its own, because there is no second
     * place for the list to live. And the in-app mark is drawn as a gradient tile bound to the
     * resolved duo's `brandA`/`brandB`, so the logo follows the accent the way the operators do.
     */
    @Test
    fun `history is its own page with day groups and a confirmed clear, and the wordmark follows the duo gradient`() {
        val history = codeOf("ui/HistoryScreen.kt")
        val activity = codeOf("MainActivity.kt")
        val wordmark = codeOf("ui/AppWordmark.kt")

        assertNotNull(
            "the history page must merge both tables through the one pure merge — a second merge " +
                "in the screen would be a second answer to which row is newest",
            history.lineContainingAll("mergeHistory(rows, conversions)"),
        )
        assertNotNull(
            "and group the merged rows by calendar day before drawing them",
            history.lineContainingAll("groupHistoryByDay(entries, now"),
        )
        assertNotNull(
            "Clear must confirm before it deletes — a one-tap wipe of both tables is a mis-tap away " +
                "from losing the user's whole history",
            history.lineContainingAll("AlertDialog("),
        )
        assertNotNull(
            "and the confirm must reach the store's transactional clear",
            history.lineContainingAll("history.clearHistory()"),
        )
        assertNotNull(
            "the shell must hand the history store to the history page — it reads the same two " +
                "flows the hub list used to",
            activity.lineContainingAll("history = history"),
        )
        assertEquals(
            "and exactly one history page is composed — two history homes would be two answers " +
                "to where the list lives",
            1,
            activity.split("HistoryScreen(").size - 1,
        )
        assertNotNull(
            "the calculator's HISTORY button must open the history page, above the calculator it came from",
            activity.lineContainingAll("onOpenHistory = { navController.navigate(Route.HISTORY)"),
        )
        assertNotNull(
            "the wordmark's tile must be painted from the resolved duo's brand pair on one line — " +
                "a gradient spelled from two tokens is what makes the logo follow the accent",
            wordmark.lineContainingAll("Brush.linearGradient(listOf(colors.brandA, colors.brandB))"),
        )
    }

    /**
     * Post-redesign review fixes (Task 7): Geometry's sheet back, and More's clear lifetime.
     *
     * **Geometry must intercept system back while its keypad sheet is up.** The sheet component
     * carries no `BackHandler` of its own — Convert supplies one per sheet — so without one here,
     * back with a focused input pops the tab graph back to Calculator while the retained
     * ViewModel keeps the input focused, and returning to Geometry restores the open sheet with
     * the tab bar hidden beside it.
     *
     * **The confirmed clear must not run in a composition-scoped coroutine.** `rememberCoroutineScope`
     * is cancelled when More leaves composition — a tab switch — so a delete launched there can
     * silently abort after the dialog has promised it happened. The shell hands More the activity's
     * `lifecycleScope`, which outlives every tab switch, and the confirm launches there.
     */
    @Test
    fun `geometry dismisses its keypad sheet on back and the history clear outlives the more screen`() {
        val geometry = codeOf("ui/GeometryScreen.kt")
        val more = codeOf("ui/HistoryScreen.kt")
        val activity = codeOf("MainActivity.kt")

        assertNotNull(
            "Geometry must intercept back while an input is focused — the fact that already " +
                "drives the sheet — or back leaves the tab with the sheet restored underneath",
            geometry.lineContainingAll("BackHandler(enabled = state.focused != null)"),
        )
        assertNotNull(
            "and that handler must dismiss the input, closing the sheet it was guarding",
            geometry.lineContainingAll("GeometryAction.DismissInput"),
        )
        assertNotNull(
            "the confirmed clear must launch in the shell-provided scope, not a composition one — " +
                "a scope cancelled by tab-switching would abort the delete the dialog just promised",
            more.lineContainingAll("clearScope.launch { history.clearHistory() }"),
        )
        assertNotNull(
            "and the shell must hand More the activity lifecycle scope, which outlives every tab switch",
            activity.lineContainingAll("clearScope = lifecycleScope"),
        )
    }

    /**
     * Phase 4's programmer screen is live, and the flip is the same one number every tool before it
     * made — read here the way this file reads every other screen, because a phase change nobody
     * wired to a composable would leave a live destination landing on the reserved sentence.
     *
     * **The width caption is a needle of its own.** D-P4-3's whole point is that the wrap is *stated
     * on screen* — a width that silently re-masked would read as the calculator lying — so the
     * words "values wrap" must exist in the screen's source, beside the width they describe.
     */
    @Test
    fun `the programmer screen is wired into the tool arm and states the wrap on screen`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val programmer = codeOf("ui/ProgrammerScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the programmer screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("ProgrammerScreen("),
        )
        assertNotNull(
            "and PROGRAMMING must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.PROGRAMMING", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Programming entry that reaches it (D-P4-1), so a live " +
                "screen with no way in would be reachable only by a deep link",
            hub.lineContainingAll("onOpenProgramming"),
        )
        assertTrue(
            "the programmer screen must be matte like every other screen — no glass surface",
            !programmer.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !programmer.contains("Color("),
        )
        assertTrue(
            "and the width caption must state the wrap on screen (D-P4-3) — 'values wrap' beside " +
                "the selected width, so a re-masked grid never reads as a wrong answer",
            programmer.contains("values wrap"),
        )
        assertNotNull(
            "and its sheet must be the one shell with the programmer keypad as content, dispatched " +
                "through programmerActionFor — a second shell would drift from the converter's",
            programmer.lineContainingAll("keypadContent"),
        )
        assertNotNull(
            programmer.lineContainingAll("ProgrammerKeypad("),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            programmer.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * Phase 4's number-theory screen is live, and the flip is the same one number Programming's
     * was — read here the way this file reads every other screen, because its core joining
     * [com.aion.calculator.di.AppContainer] is a wiring fact no core test can see: a screen built
     * on a second context nobody owns would leak its bound `a`/`b` into a context with another
     * writer, and every core test stays green while it does.
     */
    @Test
    fun `the number theory screen is wired into the tool arm over the container's core`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val container = codeOf("di/AppContainer.kt")
        val screen = codeOf("ui/NumberTheoryScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the number-theory screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("NumberTheoryScreen("),
        )
        assertNotNull(
            "and NUMBER_THEORY must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.NUMBER_THEORY", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Number Theory entry that reaches it (D-P4-1)",
            hub.lineContainingAll("onOpenNumberTheory"),
        )
        assertNotNull(
            "and the container must own the number-theory core — the third context, built once, " +
                "so the bound a/b the core evaluates gcd/lcm through have exactly one owner",
            container.lineContainingAll("numberTheoryCore"),
        )
        assertTrue(
            "the number-theory screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and it must draw the answers the core returns — a screen that never reads them would " +
                "ship labels with nothing behind them",
            screen.lineContainingAll("answers.prime"),
        )
        assertNotNull(
            "and the refusal must be drawn from the answers, in one place",
            screen.lineContainingAll("answers.refusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * Phase 4's date-and-time screen is live, the last of the eight — read here the way this file
     * reads every other screen, because D-P4-6's no-timezone rule is a needle of its own: a date
     * is a calendar day, and a screen that reached for a zone would answer a different question
     * than the one it states.
     */
    @Test
    fun `the date and time screen is wired into the tool arm and names no timezone`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val screen = codeOf("ui/DateTimeScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the date-and-time screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("DateTimeScreen("),
        )
        assertNotNull(
            "and DATE_TIME must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.DATE_TIME", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Date & Time entry that reaches it (D-P4-1)",
            hub.lineContainingAll("onOpenDateTime"),
        )
        assertTrue(
            "the date-and-time screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertTrue(
            "and it must name no timezone (D-P4-6) — a zone would make a calendar day answer a " +
                "different question than the one the screen states",
            !screen.contains("ZoneId") && !screen.contains("TimeZone"),
        )
        assertNotNull(
            "and it must draw the answers the core returns, age first",
            screen.lineContainingAll("answers.age"),
        )
        assertNotNull(
            "and the refusal must be drawn from the answers, in one place",
            screen.lineContainingAll("answers.refusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * Phase 5's solver screen is live, the first of its four hub tools — read here the way this
     * file reads every other screen, because its core joining [com.aion.calculator.di.AppContainer]
     * is a wiring fact no core test can see: a screen built on a second context nobody owns would
     * shadow the user's own variable `x` in a context with another writer, and every core test
     * stays green while it does. **The steps are the product** (D-P5-3), so the outcome — steps
     * included — is a needle of its own.
     */
    @Test
    fun `the solver screen is wired into the tool arm over the container's core and draws its steps`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val container = codeOf("di/AppContainer.kt")
        val screen = codeOf("ui/SolverScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the solver screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("SolverScreen("),
        )
        assertNotNull(
            "and SOLVER must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.SOLVER", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Solver entry that reaches it (D-P5-5)",
            hub.lineContainingAll("onOpenSolver"),
        )
        assertNotNull(
            "and the container must own the solver core — its own context, built once, so the " +
                "bound x the core evaluates through has exactly one owner",
            container.lineContainingAll("solverCore"),
        )
        assertTrue(
            "the solver screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and it must draw the run's outcome — the iteration steps live there (D-P5-3), so a " +
                "screen that never reads it would ship a solver with the working hidden",
            screen.lineContainingAll("answers.outcome"),
        )
        assertNotNull(
            "and the refusal must be drawn from the answers, in one place",
            screen.lineContainingAll("answers.refusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * Phase 5's calculus screen is live, the second of its hub tools — read here the way this
     * file reads every other screen, because its core joining
     * [com.aion.calculator.di.AppContainer] is a wiring fact no core test can see: a screen built
     * on a second context nobody owns would leak its bound `x` into a context with another
     * writer. **Every answer states its method** (D-P6-6 in the spec's §5 numbering; Phase 5
     * D-P5-6 here), so the derivative, integral and Taylor readings are needles of their own.
     */
    @Test
    fun `the calculus screen is wired into the tool arm over the container's core and states its methods`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val container = codeOf("di/AppContainer.kt")
        val screen = codeOf("ui/CalculusScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the calculus screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("CalculusScreen("),
        )
        assertNotNull(
            "and CALCULUS must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.CALCULUS", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Calculus entry that reaches it (D-P5-5)",
            hub.lineContainingAll("onOpenCalculus"),
        )
        assertNotNull(
            "and the container must own the calculus core — its own context, built once, so the " +
                "bound x the core evaluates through has exactly one owner",
            container.lineContainingAll("calculusCore"),
        )
        assertTrue(
            "the calculus screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and it must draw the derivative the core returns, with its step beside it",
            screen.lineContainingAll("answers.derivativeText"),
        )
        assertNotNull(
            "and the integral the core returns, with its evaluation count beside it",
            screen.lineContainingAll("answers.integralText"),
        )
        assertNotNull(
            "and the Taylor line the core returns, under the note that says it is numeric",
            screen.lineContainingAll("answers.taylorText"),
        )
        assertNotNull(
            screen.lineContainingAll("CALCULUS_TAYLOR_NOTE"),
        )
        assertNotNull(
            "and the refusal must be drawn from the answers, in one place",
            screen.lineContainingAll("answers.refusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * Phase 5's financial screen is live, the third of its hub tools — read here the way this
     * file reads every other screen, because the conventions note is a needle of its own:
     * **the bank-loan conventions are stated on screen** (D-P5-4), and a screen that dropped
     * the sentence would ship exact-cent answers whose rounding nobody can reproduce.
     */
    @Test
    fun `the financial screen is wired into the tool arm and states its conventions`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val screen = codeOf("ui/FinancialScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the financial screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("FinancialScreen("),
        )
        assertNotNull(
            "and FINANCIAL must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.FINANCIAL", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Financial entry that reaches it (D-P5-5)",
            hub.lineContainingAll("onOpenFinancial"),
        )
        assertTrue(
            "the financial screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and the conventions note must be drawn under the loan fields (D-P5-4) — the " +
                "exact-cent rounding is only honest while its rule is on screen",
            screen.lineContainingAll("CONVENTIONS_NOTE"),
        )
        assertNotNull(
            "and it must draw the payment the core returns",
            screen.lineContainingAll("answers.paymentText"),
        )
        assertNotNull(
            "and the schedule the core returns, month by month",
            screen.lineContainingAll("answers.schedule"),
        )
        assertNotNull(
            "and the refusal must be drawn from the answers, in one place",
            screen.lineContainingAll("answers.refusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * Phase 5's graphing screen is live, the fourth of its hub tools — read here the way this
     * file reads every other screen, because its core joining
     * [com.aion.calculator.di.AppContainer] is a wiring fact no core test can see: a screen
     * built on a second context nobody owns would leak its bound `x` into a context with
     * another writer. **The plot is the library's, the series are the core's**, so both the
     * `CartesianPlot(` call and the ranges it is drawn over are needles of their own.
     */
    @Test
    fun `the graphing screen is wired into the tool arm over the container's core and draws the library plot`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val container = codeOf("di/AppContainer.kt")
        val screen = codeOf("ui/GraphingScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the graphing screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("GraphingScreen("),
        )
        assertNotNull(
            "and GRAPHING must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.GRAPHING", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Graphing entry that reaches it (D-P5-5)",
            hub.lineContainingAll("onOpenGraphing"),
        )
        assertNotNull(
            "and the container must own the graphing core — its own context, built once, so the " +
                "bound x the core evaluates through has exactly one owner",
            container.lineContainingAll("graphingCore"),
        )
        assertTrue(
            "the graphing screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and it must draw through the design-system library, the one place breaks are honoured",
            screen.lineContainingAll("CartesianPlot("),
        )
        assertNotNull(
            "and the x window it draws over must be the core's domain range",
            screen.lineContainingAll("answers.xRange"),
        )
        assertNotNull(
            "and the y window it draws over must be the core's auto range",
            screen.lineContainingAll("answers.yRange"),
        )
        assertNotNull(
            "and the refusal must be drawn from the answers, in one place",
            screen.lineContainingAll("answers.refusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
        assertNotNull(
            "and the parametric mode must be reachable from the screen — x(t)/y(t) is the " +
                "drawing mode that turns the plot from functions into shapes",
            screen.lineContainingAll("GraphingMode.PARAMETRIC"),
        )
        assertNotNull(
            "and the values table must be drawn from the answers' own decimated rows",
            screen.lineContainingAll("answers.tableRows"),
        )
    }

    /**
     * Phase 6's statistics screen is live, the first of its hub tools — read here the way this
     * file reads every other screen, because the convention note is a needle of its own:
     * **the Type-7 percentile convention is stated on screen** (D-P6-3), and a screen that
     * dropped the sentence would ship answers whose interpolation nobody can reproduce. Its
     * core is a stateless object like Financial's (no container field), and the typed lists
     * persist through a ViewModel's `SavedStateHandle` (D-P6-8) — both wiring facts.
     */
    @Test
    fun `the statistics screen is wired into the tool arm and states its percentile convention`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val screen = codeOf("ui/StatisticsScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the statistics screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("StatisticsScreen("),
        )
        assertNotNull(
            "and STATISTICS must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.STATISTICS", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Statistics entry that reaches it (D-P6-1)",
            hub.lineContainingAll("onOpenStatistics"),
        )
        assertTrue(
            "the statistics screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and the percentile note must be drawn between the percentile field and its answers " +
                "(D-P6-3) — the interpolation is only honest while its rule is on screen",
            screen.lineContainingAll("STATISTICS_PERCENTILE_NOTE"),
        )
        assertNotNull(
            "and it must draw the descriptive rows the core returns",
            screen.lineContainingAll("answers.descriptiveRows"),
        )
        assertNotNull(
            "and the regression rows the core returns",
            screen.lineContainingAll("answers.regressionRows"),
        )
        assertNotNull(
            "and both refusals must be drawn from the answers, in one place each",
            screen.lineContainingAll("answers.descriptiveRefusal"),
        )
        assertNotNull(
            screen.lineContainingAll("answers.regressionRefusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * Phase 6's probability screen is live, the second of its hub tools — read here the way
     * this file reads every other screen, because the accuracy note is a needle of its own:
     * **numerical answers state their accuracy on screen** (D-P6-4), and a screen that dropped
     * the sentence would dress transcendental `Double` answers as exact. Its parameters all
     * ride the keypad (the expected-value table alone is typed), so the sheet report is a
     * wiring fact here too.
     */
    @Test
    fun `the probability screen is wired into the tool arm and states its numerical accuracy`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val screen = codeOf("ui/ProbabilityScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the probability screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("ProbabilityScreen("),
        )
        assertNotNull(
            "and PROBABILITY must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.PROBABILITY", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Probability entry that reaches it (D-P6-1)",
            hub.lineContainingAll("onOpenProbability"),
        )
        assertTrue(
            "the probability screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and the accuracy note must be drawn on the results card while the answers are " +
                "numerical (D-P6-4) — a transcendental answer is only honest with its claim beside it",
            screen.lineContainingAll("PROBABILITY_NUMERICAL_NOTE"),
        )
        assertNotNull(
            "and it must draw the rows the core returns",
            screen.lineContainingAll("answers.rows"),
        )
        assertNotNull(
            "and the refusal must be drawn from the answers, in one place",
            screen.lineContainingAll("answers.refusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * Phase 7's discrete mathematics screen is live, the third of the hub's later tools —
     * read here the way this file reads every other screen: **the entered graph is drawn
     * from the core's own layout** (spec §6), not a screen-local arrangement, and the
     * type/token discipline and sheet report are wiring facts here too.
     */
    @Test
    fun `the discrete mathematics screen is wired into the tool arm and draws the entered graph`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val screen = codeOf("ui/DiscreteScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must compose the discrete mathematics screen — a live destination whose arm is " +
                "still the reserved sentence would be a row that navigates to 'not available'",
            activity.lineContainingAll("DiscreteScreen("),
        )
        assertNotNull(
            "and DISCRETE_MATHEMATICS must sit in phaseOf's PHASE_ONE arm, the one number every shipped " +
                "tool before it changed",
            destinations.lineContainingAll("Tool.DISCRETE_MATHEMATICS", "PHASE_ONE"),
        )
        assertNotNull(
            "and the hub must carry the Discrete Mathematics entry that reaches it (D-P7-1)",
            hub.lineContainingAll("onOpenDiscreteMathematics"),
        )
        assertTrue(
            "the discrete mathematics screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and the drawing must take its node positions from the core's deterministic layout — " +
                "the screen maps unit coordinates to pixels and invents no arrangement of its own",
            screen.lineContainingAll("DiscreteMath.layoutPositions"),
        )
        assertNotNull(
            "and the drawing must be drawn whenever the core carries a graph",
            screen.lineContainingAll("answers.graph"),
        )
        assertNotNull(
            "and it must draw the rows the core returns",
            screen.lineContainingAll("answers.rows"),
        )
        assertNotNull(
            "and the refusal must be drawn from the answers, in one place",
            screen.lineContainingAll("answers.refusal"),
        )
        assertNotNull(
            "and the sheet must report into the tab-bar hiding through the one named callback, " +
                "from the flag that already drives its visibility",
            screen.lineContainingAll("onNumericSheetVisibilityChanged(sheetOpen)"),
        )
    }

    /**
     * The hub's ten rows must scroll — read here because no unit test can see a clipped column.
     * Reported on the Galaxy A55 after Phase 5 shipped: the column had no scroll modifier, so
     * Financial was cut by the tab bar and Graphing and Variables sat below the fold,
     * unreachable, while every wiring needle above stayed green. A live route with no visible
     * way in is the same defect class as a row that navigates to the reserved sentence.
     */
    @Test
    fun `the hub column scrolls so every row stays reachable on a short screen`() {
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "the hub column must scroll — ten rows plus header and wordmark overflow a phone " +
                "viewport, and an unscrollable column strands the last rows off-screen",
            hub.lineContainingAll("verticalScroll("),
        )
        assertNotNull(
            "and the Graphing entry itself must be in the column the scroll carries",
            hub.lineContainingAll("GRAPHING_LABEL"),
        )
    }

    /**
     * Phase 4's variables page is a hub-style page, not a tool — read here the way this file reads
     * every other page, because its route, its tab and its row source are three wiring facts no
     * core test can see: a row built from anything but `VariablesCore.rows()` would be a second
     * list of bindings that can disagree with the engine's, constants included.
     */
    @Test
    fun `the variables page is registered over its route and builds rows only from the core`() {
        val activity = codeOf("MainActivity.kt")
        val destinations = codeOf("navigation/ToolDestination.kt")
        val tabs = codeOf("navigation/AppTab.kt")
        val screen = codeOf("ui/VariablesScreen.kt")
        val hub = codeOf("ui/MoreScreen.kt")

        assertNotNull(
            "MainActivity must register the variables page beside history's route",
            activity.lineContainingAll("Route.VARIABLES"),
        )
        assertNotNull(
            activity.lineContainingAll("VariablesScreen("),
        )
        assertNotNull(
            "and the route must be spelled in Route beside HISTORY, the one place routes are spelled",
            destinations.lineContainingAll("VARIABLES", "aion/variables"),
        )
        assertNotNull(
            "and tabForRoute must answer MORE for it — pushed above the hub, so More is what lights",
            tabs.lineContainingAll("Route.VARIABLES", "AppTab.MORE"),
        )
        assertNotNull(
            "and the hub must carry the Variables entry that reaches it",
            hub.lineContainingAll("onOpenVariables"),
        )
        assertTrue(
            "the variables screen must be matte like every other screen — no glass surface",
            !screen.contains("GlassSurface("),
        )
        assertTrue(
            "and it must not paint a raw Color either: tokens only, so a theme change reaches it",
            !screen.contains("Color("),
        )
        assertNotNull(
            "and its rows must be built only from VariablesCore.rows() — constants never appear " +
                "(D-P4-8), because they are not bindings and this is the one list that must not invent them",
            screen.lineContainingAll("core.rows()"),
        )
        assertNotNull(
            "and a define must be judged by the core's validation arms, drawn by name",
            screen.lineContainingAll("VariableValidation"),
        )
        assertTrue(
            "and the empty state must say so in words",
            screen.contains("No variables yet"),
        )
        assertTrue(
            "and each row's delete must be named for the variable it removes",
            screen.contains("Delete "),
        )
    }

    /**
     * The About section in Settings — read here the way this file reads every other screen,
     * because *where* it sits and *whether it can be scrolled to* are wiring facts no core
     * test can see: an About block composed above the rows it is about, or placed in a column
     * that cannot scroll, would be present in the source and unreachable on a short screen,
     * while every content needle in `MatteScreensTest` stayed green. **The section hosts its
     * own `UpdateDialog` over its own remembered controller**, because Settings must not learn
     * updater wiring to slot a section in — that self-containment is a wiring fact too, and
     * neither half is visible to a JVM suite that cannot compose.
     */
    @Test
    fun `settings composes the about section below its rows and the column scrolls to reach it`() {
        val settings = codeOf("ui/SettingsScreen.kt")
        val about = codeOf("ui/AboutSection.kt")

        assertNotNull(
            "Settings must compose the about section at all — a section built and never " +
                "slotted in is credit and an update check nobody can reach",
            settings.lineContainingAll("AboutSection()"),
        )
        assertTrue(
            "and it must sit below the rows it describes: after rows.forEach, not above it, " +
                "or the footer reads before the settings it is the footer to",
            settings.indexOf("rows.forEach") >= 0 &&
                settings.indexOf("rows.forEach") < settings.indexOf("AboutSection()"),
        )
        assertNotNull(
            "and the column must scroll — wordmark, five rows and an About section overflow " +
                "a phone viewport, and an unscrollable column strands the credit and the " +
                "check button below the fold",
            settings.lineContainingAll("verticalScroll"),
        )
        assertNotNull(
            "and the section must host the update dialog over its own controller — a check " +
                "that found a release with no dialog wired to the same controller would " +
                "strand the offer with nothing to accept it on",
            about.lineContainingAll("UpdateDialog(controller)"),
        )
        assertNotNull(
            "and the check button must reach the controller's manual check — a button wired " +
                "to nothing is the saves-and-changes-nothing defect in a new shape",
            about.lineContainingAll("controller.checkNow()"),
        )
    }

    /**
     * Calcaion Updater Task 6: the automatic check at the app root — read here because whether
     * the launch-time check is wired at all, and whether its dialog is hosted above the graph,
     * are wiring facts no JVM suite can compose: a root that never calls `autoCheck` leaves
     * updates to be found only by a person who opens Settings and asks, and every controller
     * and checker test stays green while it does.
     *
     * **The effect is keyed on the remembered controller, and that key is the once-per-process
     * claim**: a fresh controller identity is the only thing that re-runs it, so recompositions
     * and tab switches over the one remembered instance cannot re-ask the question launch just
     * asked — and where a process restart does re-run it, the checker's own throttle and snooze
     * (24h, inside the checker, not re-decided here) are the backstop. **The dialog is hosted
     * beside the graph inside the same `AionTheme` block**, behind the settings gate, so an
     * available release surfaces over the calculator drawn in the user's stored theme rather
     * than the system's. **This root controller is not Settings'**: About keeps its own (Task 5),
     * and the two share only the persisted prefs — merging them would thread updater wiring
     * through Settings to solve a sharing the store already provides.
     */
    @Test
    fun `the app root runs the silent auto-check once and hosts its dialog over the calculator`() {
        val activity = codeOf("MainActivity.kt")

        assertNotNull(
            "MainActivity must run the launch-time auto-check at the root — without it, updates " +
                "are found only by opening Settings and asking, and a release nobody is told " +
                "about is the same as a check that never ran",
            activity.lineContainingAll("autoCheck("),
        )
        assertNotNull(
            "and it must host the update dialog over that same controller beside the graph — " +
                "an auto-check that found a release with no dialog wired to its controller " +
                "would strand the offer with nothing to accept it on",
            activity.lineContainingAll("UpdateDialog("),
        )
        assertNotNull(
            "and the check must run from an effect keyed on the remembered controller — that " +
                "key is what makes it once per process rather than once per recomposition",
            activity.lineContainingAll("LaunchedEffect(updateController)"),
        )
    }
}
